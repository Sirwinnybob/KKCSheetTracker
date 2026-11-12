package com.kkc.sheettracker.navigation

import com.kkc.sheettracker.testutil.SourceFiles
import com.kkc.sheettracker.ui.components.NavDestination
import com.kkc.sheettracker.update.ResumeSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
            val replay = bracedBlock(host, host.indexOf("ResumeReplayEffect("))
            assertTrue("$name host checks the job folder", replay.contains("shouldReplayJobsRoute("))
            assertTrue("$name host checks under basePath", replay.contains("File(basePath,"))
        }
        val legacyReplay = bracedBlock(legacy, legacy.indexOf("ResumeReplayEffect("))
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
            bracedBlock(multi, multiEffect).contains("ResumeContext.update(")
        )
    }

    @Test
    fun resumeEffectIsKeyedOnUnitSoTakeCannotCancelAReplay() {
        val source = navigationSource("ResumeReplay.kt")
        assertTrue("effect must be keyed on Unit", source.contains("LaunchedEffect(Unit)"))
        assertTrue("effect must not be keyed on pending", !source.contains("LaunchedEffect(pending)"))
    }

    @Test
    fun bracedBlockStopsAtTheMatchingBrace() {
        val text = "before f(a) { x { \"\${y}\" } } after { z }"
        assertEquals("{ x { \"\${y}\" } }", bracedBlock(text, text.indexOf("f(")))
    }

    private fun navGraphSource(): String = navigationSource("NavGraph.kt")

    /** Reads a main-source file of the navigation package (the lookup stops at the first match). */
    private fun navigationSource(fileName: String): String =
        SourceFiles.mainSource("com/kkc/sheettracker/navigation/$fileName").readText()

    /**
     * The `{ ... }` block that opens at the first brace at or after [from], through its matching
     * closing brace, so an assertion only sees that one effect or lambda.
     */
    private fun bracedBlock(text: String, from: Int): String {
        require(from >= 0) { "anchor not found" }
        val open = text.indexOf('{', from)
        require(open >= 0) { "no block after anchor" }
        var depth = 0
        for (i in open until text.length) {
            when (text[i]) {
                '{' -> depth++
                '}' -> if (--depth == 0) return text.substring(open, i + 1)
            }
        }
        error("unbalanced block")
    }
}
