package com.kkc.sheettracker.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BackgroundUpdatePolicyTest {

    @Test
    fun activityStartedWins() {
        assertEquals(BackgroundSkip.ACTIVITY_STARTED, backgroundPreCheck(activityStarted = true, selfInstallInFlight = true, inWindow = false, ignoreWindow = false))
    }

    @Test
    fun inFlightSkips() {
        assertEquals(BackgroundSkip.INSTALL_IN_FLIGHT, backgroundPreCheck(activityStarted = false, selfInstallInFlight = true, inWindow = true, ignoreWindow = false))
    }

    @Test
    fun outsideWindowSkips() {
        assertEquals(BackgroundSkip.OUTSIDE_WINDOW, backgroundPreCheck(activityStarted = false, selfInstallInFlight = false, inWindow = false, ignoreWindow = false))
    }

    @Test
    fun ignoreWindowProceeds() {
        assertNull(backgroundPreCheck(activityStarted = false, selfInstallInFlight = false, inWindow = false, ignoreWindow = true))
    }

    @Test
    fun inWindowProceeds() {
        assertNull(backgroundPreCheck(activityStarted = false, selfInstallInFlight = false, inWindow = true, ignoreWindow = false))
    }
}
