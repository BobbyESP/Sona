/*
 * Copyright (C) 2026  Gabriel Fontán (BobbyESP)
 */
package com.bobbyesp.sona.sip.linphone

import android.content.Context
import org.linphone.mediastream.video.capture.CaptureTextureView

/**
 * This side's camera as Linphone draws it. Its camera2 capture turns only a [CaptureTextureView] to
 * the sensor's orientation and the display's rotation, and sets its aspect; given a plain
 * `TextureView`, the sensor's buffer shows on its side. It fills the view, cropped, like the
 * picture received.
 *
 * Seen by the screen as a `TextureView`: no Linphone type leaves this module.
 */
internal class PreviewTextureView(context: Context) : CaptureTextureView(context) {
    init {
        mDisplayMode = DisplayMode.OCCUPY_ALL_SPACE
        mAlignTopRight = false
    }
}
