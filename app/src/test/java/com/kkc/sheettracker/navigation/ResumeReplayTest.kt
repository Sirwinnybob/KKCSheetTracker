package com.kkc.sheettracker.navigation

import com.kkc.sheettracker.ui.components.NavDestination
import com.kkc.sheettracker.update.ResumeSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ResumeReplayTest {
    private val visible = listOf(NavDestination.JOBS, NavDestination.TIMECARD, NavDestination.SUPPLY)

    private fun snap(tab: String) = ResumeSnapshot(1L, tab, tab)

    @Test
    fun visibleTabIsResolved() {
        assertEquals(TopLevelTab.JOBS, resolveResumeTab(snap("jobs"), visible))
        assertEquals(TopLevelTab.SUPPLY, resolveResumeTab(snap("supply"), visible))
    }

    @Test
    fun hoursIsNeverAReplayTarget() {
        assertNull(resolveResumeTab(snap("hours"), NavDestination.entries))
    }

    @Test
    fun hiddenTabIsSkipped() {
        assertNull(resolveResumeTab(snap("dashboard"), visible))
    }

    @Test
    fun searchAndSettingsAreResolvedEvenThoughNotInBottomBar() {
        assertEquals(TopLevelTab.SETTINGS, resolveResumeTab(snap("settings"), visible))
        assertEquals(TopLevelTab.SEARCH, resolveResumeTab(snap("search"), visible))
    }

    @Test
    fun unknownTabIsSkipped() {
        assertNull(resolveResumeTab(snap("bogus"), visible))
    }
}
