package com.kkc.sheettracker.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayPermissionPromptTest {

    private val day = 86_400_000L

    @Test
    fun askWhenNeverAsked() {
        assertTrue(shouldAskOverlayPermission(canDraw = false, lastAskedAtMs = null, nowMs = 1_000L))
    }

    @Test
    fun noAskWhenGranted() {
        assertFalse(shouldAskOverlayPermission(canDraw = true, lastAskedAtMs = null, nowMs = 1_000L))
        assertFalse(shouldAskOverlayPermission(canDraw = true, lastAskedAtMs = 0L, nowMs = 10 * day))
    }

    @Test
    fun noAskWithinADay() {
        val asked = 5_000L
        assertFalse(shouldAskOverlayPermission(canDraw = false, lastAskedAtMs = asked, nowMs = asked + day - 1))
    }

    @Test
    fun askAfterADay() {
        val asked = 5_000L
        assertTrue(shouldAskOverlayPermission(canDraw = false, lastAskedAtMs = asked, nowMs = asked + day))
    }
}
