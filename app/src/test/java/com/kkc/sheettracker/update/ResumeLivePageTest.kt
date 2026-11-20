package com.kkc.sheettracker.update

import com.kkc.sheettracker.navigation.VIEWER_ROUTE_PATTERN
import com.kkc.sheettracker.navigation.reportSheetViewerResumePage
import com.kkc.sheettracker.navigation.routePlaceholderNames
import com.kkc.sheettracker.testutil.SourceFiles
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The post-update resume reopens the sheet viewer on the page that was on screen, not where it opened. */
class ResumeLivePageTest {
    private val baseArgs = mapOf(
        "folderName" to "698 - HARSHBARGER PARK GROVE",
        "pdfFilename" to "698 Sheets.pdf",
        "startPage" to "3",
        "mixName" to null,
        "mixFile" to null,
        "preferStartPage" to "false",
        "machine" to "scm"
    )

    private fun enterViewer(args: Map<String, String?> = baseArgs) {
        val route = fillRoute(VIEWER_ROUTE_PATTERN) { args[it] }!!
        ResumeContext.update("jobs", route, VIEWER_ROUTE_PATTERN, args)
    }

    @After fun reset() = ResumeContext.update("dashboard", "dashboard")

    @Test fun placeholderNamesComeFromPathAndQuery() {
        assertEquals(
            listOf("folderName", "pdfFilename", "startPage", "mixName", "mixFile", "preferStartPage", "machine"),
            routePlaceholderNames(VIEWER_ROUTE_PATTERN)
        )
    }

    @Test fun withoutAReportedPageTheRouteIsUnchanged() {
        enterViewer()
        val route = ResumeContext.snapshot(1L).route
        assertTrue(route, route.contains("/3?") && route.contains("preferStartPage=false"))
    }

    @Test fun reportedPageReplacesTheStartPageAndIsPreferred() {
        enterViewer()
        reportSheetViewerResumePage("698 - HARSHBARGER PARK GROVE", "698 Sheets.pdf", 12)
        val route = ResumeContext.snapshot(1L).route
        assertTrue(route, route.contains("/12?"))
        assertTrue(route, route.contains("preferStartPage=true"))
        assertTrue("other arguments are kept: $route", route.contains("machine=scm"))
    }

    @Test fun aPageReportedBeforeTheHostRecordsTheEntryStillApplies() {
        reportSheetViewerResumePage("698 - HARSHBARGER PARK GROVE", "698 Sheets.pdf", 7)
        enterViewer()
        assertTrue(ResumeContext.snapshot(1L).route.contains("/7?"))
    }

    @Test fun aPageFromAnotherPdfOrJobIsIgnored() {
        enterViewer()
        reportSheetViewerResumePage("698 - HARSHBARGER PARK GROVE", "Other.pdf", 12)
        assertTrue(ResumeContext.snapshot(1L).route.contains("/3?"))
        reportSheetViewerResumePage("704 - LOVEYS DEEMING", "698 Sheets.pdf", 12)
        assertTrue(ResumeContext.snapshot(1L).route.contains("/3?"))
    }

    @Test fun aPageIsIgnoredOnceTheUserLeavesTheViewer() {
        enterViewer()
        reportSheetViewerResumePage("698 - HARSHBARGER PARK GROVE", "698 Sheets.pdf", 12)
        ResumeContext.update("jobs", "job/698", "job/{folderName}", mapOf("folderName" to "698 - HARSHBARGER PARK GROVE"))
        assertEquals("job/698", ResumeContext.snapshot(1L).route)
    }

    @Test fun bothNavHostsReportTheSheetViewerPageAndRecordRoutePatterns() {
        val nav = SourceFiles.mainSource("com/kkc/sheettracker/navigation/NavGraph.kt").readText()
        assertEquals("both SheetViewerScreen call sites report their page", 2,
            Regex("onCurrentPageChanged = \\{ page -> reportSheetViewerResumePage\\(").findAll(nav).count())
        assertEquals("both ResumeContext.update sites pass the route pattern and its args", 2,
            Regex("ResumeContext\\.update\\([^\\n]*routePlaceholderNames\\(").findAll(nav).count())
    }

    @Test fun savedPdfPagesAreWrittenToDiskBeforeAnInstall() {
        val activity = SourceFiles.mainSource("com/kkc/sheettracker/MainActivity.kt").readText()
        assertTrue(activity.contains("PreInstallFlush.register(\"viewer-pages\")"))
    }
}
