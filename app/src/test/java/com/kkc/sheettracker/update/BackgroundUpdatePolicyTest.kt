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
    fun windowAlreadyHandledSkips() {
        assertEquals(
            BackgroundSkip.WINDOW_HANDLED,
            backgroundPreCheck(activityStarted = false, selfInstallInFlight = false, inWindow = true, ignoreWindow = false, windowHandled = true),
        )
        assertNull("debug trigger ignores windows", backgroundPreCheck(activityStarted = false, selfInstallInFlight = false, inWindow = true, ignoreWindow = true, windowHandled = true))
    }

    @Test
    fun ignoreWindowProceeds() {
        assertNull(backgroundPreCheck(activityStarted = false, selfInstallInFlight = false, inWindow = false, ignoreWindow = true))
    }

    @Test
    fun guardReportsHeld() {
        val guard = InstallInFlightGuard()
        assertEquals(false, guard.held)
        guard.tryStart()
        assertEquals(true, guard.held)
        guard.finish()
        assertEquals(false, guard.held)
    }

    @Test
    fun clockInRestartsOnlyWhenNotRelaunchingAndClockedIn() {
        assertEquals(true, shouldRestartClockInAfterUpdate(relaunching = false, clockedIn = true))
        assertEquals(false, shouldRestartClockInAfterUpdate(relaunching = true, clockedIn = true))
        assertEquals(false, shouldRestartClockInAfterUpdate(relaunching = false, clockedIn = false))
    }

    @Test
    fun backgroundResultActions() {
        assertEquals(BackgroundResultAction.LOG_SUCCESS, backgroundResultAction(android.content.pm.PackageInstaller.STATUS_SUCCESS, wasAbandoned = false))
        assertEquals(BackgroundResultAction.ABANDON_AND_FAIL, backgroundResultAction(android.content.pm.PackageInstaller.STATUS_PENDING_USER_ACTION, wasAbandoned = false))
        assertEquals("late ABORTED of our own abandon", BackgroundResultAction.IGNORE, backgroundResultAction(android.content.pm.PackageInstaller.STATUS_FAILURE_ABORTED, wasAbandoned = true))
        assertEquals(BackgroundResultAction.FAIL, backgroundResultAction(android.content.pm.PackageInstaller.STATUS_FAILURE_INVALID, wasAbandoned = false))
    }

    @Test
    fun urgencyExtraParses() {
        assertEquals(UpdateUrgency.EMERGENCY, urgencyFromExtra("EMERGENCY"))
        assertEquals(UpdateUrgency.GENERAL, urgencyFromExtra("GENERAL"))
        assertNull(urgencyFromExtra(null))
        assertNull(urgencyFromExtra("nonsense"))
    }

    @Test
    fun versionCodeExtraParses() {
        assertEquals(90212L, versionCodeFromExtra(90212L))
        assertNull(versionCodeFromExtra(-1L))
    }

    @Test
    fun inWindowProceeds() {
        assertNull(backgroundPreCheck(activityStarted = false, selfInstallInFlight = false, inWindow = true, ignoreWindow = false))
    }
}
