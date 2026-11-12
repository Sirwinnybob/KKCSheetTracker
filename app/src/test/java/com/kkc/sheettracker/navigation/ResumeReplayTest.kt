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

    private val jobPatterns = listOf(
        "jobs",
        "job/{folderName}",
        "assembly/job/{folderName}",
        "viewer/{folderName}/{page}?mix={mix}",
        "manage_code/{folderName}?material={material}&machine={machine}",
        "settings",
    )

    @Test
    fun folderNameIsExtractedAndDecodedFromAConcreteJobsRoute() {
        assertEquals("530a Smith", resumeJobFolder("job/530a%20Smith", jobPatterns))
        assertEquals("530a Smith", resumeJobFolder("assembly/job/530a%20Smith", jobPatterns))
        assertEquals("A+B", resumeJobFolder("viewer/A%2BB/3?mix=2", jobPatterns))
        assertEquals("612", resumeJobFolder("manage_code/612?material=MDF", jobPatterns))
    }

    @Test
    fun routesWithoutAFolderNameYieldNull() {
        assertNull(resumeJobFolder("jobs", jobPatterns))
        assertNull(resumeJobFolder("unknown/route", jobPatterns))
    }

    @Test
    fun replayOfAJobRouteNeedsTheJobFolderToStillExist() {
        val existing = setOf("612")
        assertTrue(shouldReplayJobsRoute("job/612", jobPatterns) { it in existing })
        assertEquals(false, shouldReplayJobsRoute("job/999", jobPatterns) { it in existing })
        assertTrue("no folder in the route: replay as is", shouldReplayJobsRoute("jobs", jobPatterns) { false })
    }

    @Test
    fun bothHostsCheckTheJobFolderAndLegacyWaitsForItsGraph() {
        val source = navGraphSource()
        val multiStart = source.indexOf("private fun MultiBackStackNavigation(")
        val legacyStart = source.indexOf("private fun LegacySingleStackNavigation(")
        val legacyEnd = source.indexOf("private fun HoursTabHost(")
        val multi = source.substring(multiStart, legacyStart)
        val legacy = source.substring(legacyStart, legacyEnd)
        for ((name, host) in listOf("multi" to multi, "legacy" to legacy)) {
            val replay = host.substring(host.indexOf("ResumeReplayEffect("))
            assertTrue("$name host checks the job folder", replay.substring(0, 2500).contains("shouldReplayJobsRoute("))
            assertTrue("$name host checks under basePath", replay.substring(0, 2500).contains("File(basePath,"))
        }
        val legacyReplay = legacy.substring(legacy.indexOf("ResumeReplayEffect("))
        val wait = legacyReplay.indexOf("snapshotFlow { backStackEntry }.first { it != null }")
        val navigate = legacyReplay.indexOf("navController.navigate(")
        assertTrue("legacy replay waits for its NavHost graph before navigating", wait in 0 until navigate)
        assertTrue("legacy wait is bounded", legacyReplay.substring(0, wait).contains("withTimeoutOrNull("))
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

    @Test
    fun resumeEffectIsKeyedOnUnitSoTakeCannotCancelAReplay() {
        var dir = File(System.getProperty("user.dir") ?: ".").absoluteFile
        var text: String? = null
        repeat(6) {
            listOf("app/src/main", "src/main").map { File(dir, "$it/java/com/kkc/sheettracker/navigation/ResumeReplay.kt") }
                .firstOrNull { it.exists() }?.let { text = it.readText() }
            dir = dir.parentFile ?: dir
        }
        val source = text ?: error("ResumeReplay.kt not found")
        assertTrue("effect must be keyed on Unit", source.contains("LaunchedEffect(Unit)"))
        assertTrue("effect must not be keyed on pending", !source.contains("LaunchedEffect(pending)"))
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
