package com.kkc.sheettracker.ui.snowball

import com.kkc.sheettracker.testutil.SourceFiles
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test

class SnowballWiringTest {
    @Test
    fun snowballsLandOverTheWholeAppButNotInViewOnlyMode() {
        val main = SourceFiles.mainSource("com/kkc/sheettracker/MainActivity.kt").readText()
        val host = main.indexOf("SnowballHost(")
        val nav = main.indexOf("AppNavigation(", startIndex = host.coerceAtLeast(0))
        assertTrue("MainActivity must wrap AppNavigation in SnowballHost", host >= 0 && nav > host)
        assertTrue(
            "View-only tablets must not land snowballs",
            main.contains("employeeName = if (isViewOnlyMode) \"\" else employeeName")
        )
    }

    @Test
    fun theHostOnlyLooksWhileTheTabletIsAwakeAndHonoursLowEndAnimations() {
        val host = SourceFiles.mainSource("com/kkc/sheettracker/ui/snowball/SnowballHost.kt").readText()
        assertTrue(host.contains("idlePhase == IdlePhase.ACTIVE"))
        assertTrue(host.contains("currentState.isAtLeast(Lifecycle.State.RESUMED)"))
        assertTrue(host.contains("LocalLowEndMode.current.animationsDisabled"))
    }
    @Test
    fun snowballsStartOnTouchAndAreRecordedOnlyAfterClearing() {
        val host = SourceFiles.mainSource("com/kkc/sheettracker/ui/snowball/SnowballHost.kt").readText()
        val overlay = SourceFiles.mainSource("com/kkc/sheettracker/ui/snowball/SnowballOverlay.kt").readText()
        val touch = host.indexOf("awaitFirstDown(")
        val land = host.indexOf("land(decision.volley)")
        val clear = host.indexOf("onCleared = { cleared")
        val receipt = host.indexOf("box.markLanded(")
        assertTrue(touch >= 0 && land > touch && clear > land && receipt > clear)
        assertFalse(host.contains("justOpened"))
        assertFalse(overlay.contains("AUTO_MELT_MS"))
    }
}
