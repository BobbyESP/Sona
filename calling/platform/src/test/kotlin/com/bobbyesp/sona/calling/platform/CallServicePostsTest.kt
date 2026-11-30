/*
 * Copyright (C) 2026  Gabriel Fontán (BobbyESP)
 */
package com.bobbyesp.sona.calling.platform

import com.bobbyesp.sona.calling.domain.Call
import com.bobbyesp.sona.calling.domain.CallForeground
import com.bobbyesp.sona.calling.domain.CallState
import com.bobbyesp.sona.calling.domain.EndReason
import com.bobbyesp.sona.core.model.CallId
import com.bobbyesp.sona.core.model.SipAddress
import com.bobbyesp.sona.sip.api.CallDirection
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Posting a ringing call again can stop its ringtone: when the service posts, and starts. */
class CallServicePostsTest {
    private val ringing =
        PostedCall(CallId("1"), ringing = true, microphone = false, camera = false)
    private val ongoing = ringing.copy(ringing = false, microphone = true)
    private val live = CallForeground.Calls(microphone = false)

    @Test
    fun `a ringing call is posted once`() {
        assertTrue(mustPost(null, ringing))
        assertFalse(mustPost(ringing, ringing.copy()))
    }

    @Test
    fun `another ringing call is posted`() {
        assertTrue(mustPost(ringing, ringing.copy(id = CallId("2"))))
    }

    @Test
    fun `a call ringing during another one is posted`() {
        assertTrue(mustPost(ongoing, ringing.copy(id = CallId("2"), microphone = true)))
    }

    @Test
    fun `new foreground types are asked for while ringing`() {
        assertTrue(mustPost(ringing, ringing.copy(microphone = true)))
        assertTrue(mustPost(ringing, ringing.copy(camera = true)))
    }

    @Test
    fun `a call that stops ringing is posted at once, and then every time`() {
        assertTrue(mustPost(ringing, ringing.copy(ringing = false)))
        assertTrue(mustPost(ongoing, ongoing.copy()))
    }

    @Test
    fun `the service starts with a live call, even before the list has it`() {
        assertTrue(callServiceRuns(running = false, live, emptyList()))
        assertTrue(callServiceRuns(running = false, live, listOf(call(CallState.Incoming))))
    }

    @Test
    fun `it runs on while an ended call is shown, so the next one does not start it again`() {
        val ended = call(CallState.Ended(EndReason.Missed))
        assertTrue(callServiceRuns(running = true, CallForeground.None, listOf(ended)))
        assertTrue(callServiceRuns(running = true, live, listOf(ended, call(CallState.Incoming))))
    }

    @Test
    fun `it stops with the last call, and an ended one alone never starts it`() {
        val ended = call(CallState.Ended(EndReason.Missed))
        assertFalse(callServiceRuns(running = true, CallForeground.None, emptyList()))
        assertFalse(callServiceRuns(running = false, CallForeground.None, listOf(ended)))
    }

    private fun call(state: CallState) =
        Call(
            id = CallId("1"),
            account = null,
            direction = CallDirection.Incoming,
            remote = SipAddress("101", "lab.local"),
            remoteName = null,
            state = state,
        )
}
