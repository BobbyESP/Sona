/*
 * Copyright (C) 2026  Gabriel Fontán (BobbyESP)
 */
package com.bobbyesp.sona.calling.platform

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.bobbyesp.sona.accounts.domain.AccountsRepository
import com.bobbyesp.sona.calling.domain.Call
import com.bobbyesp.sona.calling.domain.CallCoordinator
import com.bobbyesp.sona.calling.domain.CallForeground
import com.bobbyesp.sona.calling.domain.CallState
import com.bobbyesp.sona.core.model.AccountId
import com.bobbyesp.sona.core.model.CallId
import com.bobbyesp.sona.core.model.settings.CallSettings
import com.bobbyesp.sona.core.model.settings.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

private const val TAG = "SonaServices"

/**
 * The foreground service of calls in progress, as Telecom requires from Android 14: started when a
 * call begins, with its `CallStyle` notification, and stopped when none is left. It shows the call
 * that matters most: one ringing, else one active, else the latest.
 *
 * Its type is `phoneCall`, plus `microphone` once a call was dialed or answered, plus `camera`
 * while one is in use. Android may refuse the last two: the call goes on without them
 * (docs/calling.md).
 *
 * **A ringing call is posted once** ([mustPost]): posting it again can stop its ringtone. So the
 * first post is complete, with the account's name, and the calls are followed only after it.
 */
class CallService : LifecycleService(), KoinComponent {
    private val coordinator: CallCoordinator by inject()
    private val services: ServiceController by inject()
    private val notifications: CallNotifications by inject()

    private var shownId: Int? = null
    private var posted: PostedCall? = null
    private var following = false

    override fun onCreate() {
        super.onCreate()
        notifications.ensureChannels()
    }

    /** Every start must be answered with a notification, so this one is always posted. */
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        update(
            coordinator.calls.value,
            coordinator.foreground.value,
            services.labels.value,
            required = true,
        )
        if (!following) {
            following = true
            lifecycleScope.launch {
                combine(coordinator.calls, coordinator.foreground, services.labels, ::Triple)
                    .collect { (calls, foreground, labels) ->
                        update(calls, foreground, labels, required = false)
                    }
            }
        }
        return START_NOT_STICKY
    }

    private fun update(
        calls: List<Call>,
        foreground: CallForeground,
        labels: Map<AccountId, String>,
        required: Boolean,
    ) {
        val call = calls.mostImportant()
        if (call == null) {
            stop()
            return
        }
        val uses = foreground as? CallForeground.Calls
        val next =
            PostedCall(
                id = call.id,
                ringing = call.state == CallState.Incoming,
                microphone = uses?.microphone == true,
                camera = uses?.camera == true,
            )
        if (!required && !mustPost(posted, next)) return
        show(call, call.account?.let { labels[it] }, next.microphone, next.camera)
        posted = next
    }

    private fun show(call: Call, accountLabel: String?, microphone: Boolean, camera: Boolean) {
        val (id, notification) = notifications.forCall(call, accountLabel)
        val withMicrophone = microphone && granted(Manifest.permission.RECORD_AUDIO)
        val withCamera = camera && granted(Manifest.permission.CAMERA)
        // What Android refuses is dropped, the camera first: the voice matters more.
        val attempts =
            listOf(withMicrophone to withCamera, withMicrophone to false, false to false).distinct()
        for ((index, attempt) in attempts.withIndex()) {
            val (mic, cam) = attempt
            try {
                ServiceCompat.startForeground(this, id, notification, types(mic, cam))
                break
            } catch (error: Exception) {
                if (index == attempts.lastIndex) throw error
                Log.w(TAG, "Foreground with microphone $mic, camera $cam refused", error)
            }
        }
        shownId?.takeIf { it != id }?.let(notifications::cancel)
        shownId = id
    }

    private fun granted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    private fun stop() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        shownId?.let(notifications::cancel)
        shownId = null
        posted = null
        stopSelf()
    }

    private fun types(microphone: Boolean, camera: Boolean): Int {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return 0
        var types = ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL
        if (microphone) types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        if (camera) types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
        return types
    }

    private fun List<Call>.mostImportant(): Call? =
        firstOrNull { it.state == CallState.Incoming }
            ?: firstOrNull { it.state == CallState.Active }
            ?: lastOrNull { !it.isOver }
            ?: lastOrNull()
}

/** What [CallService] last posted of a call, as far as posting it again goes. */
internal data class PostedCall(
    val id: CallId,
    val ringing: Boolean,
    val microphone: Boolean,
    val camera: Boolean,
)

/**
 * Whether [next] has to be posted after [last]. A call that goes on ringing is not, whatever else
 * changes of it (its audio routes do, as soon as Telecom has it): Android mutes an app that alerts
 * again within a second, and a muted update of an insistent notification **stops the ringtone and
 * the vibration it was playing**. `setOnlyAlertOnce` mutes updates too, and so stops them the same
 * way. Only other foreground types, which take a new `startForeground`, are worth that risk.
 */
internal fun mustPost(last: PostedCall?, next: PostedCall): Boolean = !next.ringing || next != last

/**
 * Whether [CallService] is to run: from the first live call until none is left in [calls], an ended
 * one still shown included, as the service itself does. A call arriving while the last one is shown
 * ending must not start it again: a start has to be answered with a post, which could stop the
 * ringtone ([mustPost]).
 */
internal fun callServiceRuns(
    running: Boolean,
    foreground: CallForeground,
    calls: List<Call>,
): Boolean = foreground != CallForeground.None || (running && calls.isNotEmpty())

/**
 * Keeps the accounts registered while the app is closed, with a quiet notification: Asterisk does
 * not push, so the only way to ring is to stay registered. Type `specialUse`, the one Android
 * allows to start on boot (docs/calling.md, Staying reachable).
 */
class KeepAliveService : LifecycleService(), KoinComponent {
    private val accounts: AccountsRepository by inject()
    private val notifications: CallNotifications by inject()

    override fun onCreate() {
        super.onCreate()
        notifications.ensureChannels()
        lifecycleScope.launch {
            accounts.accounts
                .map { all -> all.filter { it.enabled }.map { it.label } }
                .distinctUntilChanged()
                .collect { labels ->
                    this@KeepAliveService.labels = labels
                    if (labels.isNotEmpty()) show(labels)
                }
        }
    }

    private var labels: List<String> = emptyList()

    /**
     * Also when it is already running: the app starts it again as it comes back to the front, so
     * the notification is posted once more. One posted while notifications were not allowed was
     * dropped by the system, and nothing else would bring it back after the user allows them.
     */
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        show(labels)
        return START_STICKY
    }

    private fun show(labels: List<String>) {
        val type =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            else 0
        ServiceCompat.startForeground(
            this,
            CallNotifications.REACHABLE_ID,
            notifications.reachable(labels.ifEmpty { listOf("Sona") }),
            type,
        )
    }
}

/**
 * Starts and stops the services from the state of things: [CallService] while a call exists,
 * [KeepAliveService] while *Always reachable* is on and an account is enabled. Started once, in the
 * application's scope.
 */
class ServiceController(
    private val context: Context,
    private val coordinator: CallCoordinator,
    private val accounts: AccountsRepository,
    private val settings: SettingsStore,
    private val scope: CoroutineScope,
) {
    /**
     * Each account's name, ready before a call comes: a ringing call's notification is posted only
     * once, so it cannot wait for it.
     */
    internal val labels: StateFlow<Map<AccountId, String>> =
        accounts.accounts
            .map { all -> all.associate { it.id to it.label } }
            .stateIn(scope, SharingStarted.Eagerly, emptyMap())

    fun start() {
        scope.launch {
            combine(coordinator.foreground, coordinator.calls, ::Pair)
                .scan(false) { running, (foreground, calls) ->
                    callServiceRuns(running, foreground, calls)
                }
                .distinctUntilChanged()
                // CallService stops itself once the last call is gone.
                .collect { hasCalls -> if (hasCalls) startForeground(CallService::class.java) }
        }
        scope.launch {
            combine(settings.observe(CallSettings.AlwaysReachable), accounts.accounts) { on, all ->
                    on && all.any { it.enabled }
                }
                .distinctUntilChanged()
                .collect { keep ->
                    if (keep) startForeground(KeepAliveService::class.java)
                    else context.stopService(Intent(context, KeepAliveService::class.java))
                }
        }
    }

    /**
     * The app is back in front: the keep-alive notification is posted again when it should be
     * there, in case it could not be shown before (notifications allowed since).
     */
    fun refresh() {
        scope.launch {
            val keep =
                settings.observe(CallSettings.AlwaysReachable).first() &&
                    accounts.accounts.first().any { it.enabled }
            if (keep) startForeground(KeepAliveService::class.java)
        }
    }

    private fun startForeground(service: Class<*>) {
        try {
            ContextCompat.startForegroundService(context, Intent(context, service))
        } catch (error: Exception) {
            // Android 12+ refuses a foreground service started from the background without an
            // exemption: the keep-alive service is what normally provides it.
            Log.w(TAG, "Could not start ${service.simpleName}", error)
        }
    }
}

/**
 * The notification's *Decline* and *Hang up*, and Picture-in-Picture's *Mute* and *Hang up*,
 * carried out by the coordinator.
 */
class CallActionReceiver : BroadcastReceiver(), KoinComponent {
    private val coordinator: CallCoordinator by inject()

    override fun onReceive(context: Context, intent: Intent) {
        val call = intent.getStringExtra(EXTRA_CALL)?.let(::CallId) ?: return
        when (intent.action) {
            ACTION_DECLINE -> coordinator.decline(call)
            ACTION_HANG_UP -> coordinator.hangUp(call)
            ACTION_TOGGLE_MUTE -> {
                val muted = coordinator.calls.value.firstOrNull { it.id == call }?.muted ?: return
                coordinator.setMuted(call, !muted)
            }
        }
    }

    companion object {
        const val ACTION_DECLINE = "com.bobbyesp.sona.call.DECLINE"
        const val ACTION_HANG_UP = "com.bobbyesp.sona.call.HANG_UP"
        const val ACTION_TOGGLE_MUTE = "com.bobbyesp.sona.call.TOGGLE_MUTE"
        const val EXTRA_CALL = "call"

        /**
         * A broadcast of [action] on [call], for surfaces outside the notification; [request] tells
         * their pending intents apart.
         */
        fun pendingIntent(
            context: Context,
            action: String,
            call: CallId,
            request: Int,
        ): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                request,
                Intent(context, CallActionReceiver::class.java)
                    .setAction(action)
                    .putExtra(EXTRA_CALL, call.value),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
    }
}

/**
 * Exists to be woken after a restart: starting the app starts the engine and [ServiceController],
 * which starts the keep-alive service. It never starts [CallService]: Android 15 forbids a
 * `phoneCall` service from `BOOT_COMPLETED`.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
    }
}
