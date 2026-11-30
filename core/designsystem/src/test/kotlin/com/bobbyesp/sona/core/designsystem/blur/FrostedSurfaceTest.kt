/*
 * Copyright (C) 2026  Gabriel Fontán (BobbyESP)
 */
package com.bobbyesp.sona.core.designsystem.blur

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FrostedSurfaceTest {

    @Test
    fun `below full blur a surface draws its container color, nearly opaque`() {
        for (container in listOf(Color.White, Color.Black)) {
            val expected = container.copy(alpha = BlurDefaults.FallbackOpacity)
            assertEquals(expected, solidSurfaceColor(BlurLevel.Off, container))
            assertEquals(expected, solidSurfaceColor(BlurLevel.Reduced, container))
        }
    }

    @Test
    fun `at full blur the frost is all a surface draws`() =
        assertNull(solidSurfaceColor(BlurLevel.Full, Color.White))
}
