package com.kkc.sheettracker.navigation

import com.kkc.sheettracker.ui.components.NavDestination
import com.kkc.sheettracker.update.ResumeSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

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

    @Test
    fun resumeCaptureIsKeyedOnTheBackStackEntryInBothHosts() {
        val source = navGraphSource()
        val multiStart = source.indexOf("private fun MultiBackStackNavigation(")
        val legacyStart = source.indexOf("private fun LegacySingleStackNavigation(")
        val legacyEnd = source.indexOf("private fun HoursTabHost(")
        assertTrue(multiStart >= 0 && legacyStart > multiStart && legacyEnd > legacyStart)
        val multi = source.substring(multiStart, legacyStart)
        val legacy = source.substring(legacyStart, legacyEnd)

        // Legacy: currentRoute is a route pattern, so the effect must also key on the entry id.
        val legacyKey = Regex("LaunchedEffect\\(([^)]*)\\)\\s*\\{\\s*val resumeEntry = backStackEntry").find(legacy)
        assertNotNull("legacy resume capture effect not found", legacyKey)
        assertTrue(
            "legacy resume capture must be keyed on backStackEntry?.id",
            legacyKey!!.groupValues[1].contains("backStackEntry?.id")
        )
        // Multi: keyed on the Jobs back-stack entry itself.
        val multiEffect = multi.indexOf("LaunchedEffect(selectedTab, jobsBackStack)")
        assertTrue("multi capture effect must stay keyed on jobsBackStack", multiEffect >= 0)
        assertTrue(
            "multi resume capture must live in the jobsBackStack-keyed effect",
            multi.indexOf("ResumeContext.update", multiEffect) in multiEffect..(multiEffect + 3000)
        )
    }

    private fun navGraphSource(): String {
        var dir = File(System.getProperty("user.dir") ?: ".").absoluteFile
        repeat(6) {
            val candidate = File(dir, "app/src/main/java/com/kkc/sheettracker/navigation/NavGraph.kt")
            if (candidate.exists()) return candidate.readText()
            val direct = File(dir, "src/main/java/com/kkc/sheettracker/navigation/NavGraph.kt")
            if (direct.exists()) return direct.readText()
            dir = dir.parentFile ?: return@repeat
        }
        error("NavGraph.kt not found")
    }
}
