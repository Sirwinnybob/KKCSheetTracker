package com.kkc.sheettracker.ui.dashboard

import android.graphics.Bitmap
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.kkc.sheettracker.data.JobRepository
import com.kkc.sheettracker.data.cnc.*
import com.kkc.sheettracker.data.models.*
import com.kkc.sheettracker.ui.components.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CncLiveDashboardTest {
    @get:Rule val compose = createComposeRule()
    @get:Rule val jobs = TemporaryFolder(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir)
    private val ref = CncSheetRef("709 - BRAD TAYLOR", "709 - 19mm Pre_Finished.pdf", 11)
    private val item = DashboardRecentMaterialItem(ref.jobFolderName, "709", "19mm", ref.pdfFilename,
        "fp1", 6, 6, 1L, StatusCounts(total = 11, complete = 5))
    private val projection = CncAppStateProjection(
        CncProgramIndex(thumbnailsBySheet = mapOf(ref to "11.png")),
        mapOf(JobMaterialKey(ref.jobFolderName, ref.pdfFilename) to item))
    @Test fun loadedRowOpensLoadedSheetAndClearsBackToOrdinaryRecents() {
        val marks = mutableStateOf(CncSheetMarks(CncLoadedMark.Matched(ref, "R82010BN", true)))
        var openedLoaded: CncSheetRef? = null
        var openedMachine: String? = null
        var openedRecent: CncSheetRef? = null
        val repository = JobRepository(jobs.root)
        // Give the loaded card a local sidecar so it never tries the CNC code-preview fallback.
        val thumbnail = jobs.newFolder(ref.jobFolderName, "CNC").resolve("11.png")
        val bitmap = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        try {
            thumbnail.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        } finally {
            bitmap.recycle()
        }
        compose.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalLowEndMode provides LowEndModeFlags(true, false, false, false, false)) {
                    CncRecentMaterialsSection(listOf(item), true, repository,
                        onOpenSheet = { job, pdf, page -> openedRecent = CncSheetRef(job, pdf, page) },
                        cncProjection = projection, cncMarks = listOf("Red SCM" to marks.value),
                        onOpenLoadedSheet = { job, pdf, page, machineId ->
                            openedLoaded = CncSheetRef(job, pdf, page)
                            openedMachine = machineId
                        })
                }
            }
        }
        compose.onNodeWithText("RED SCM \u00b7 ON CNC").assertIsDisplayed()
        compose.onNodeWithText("Working now").assertIsDisplayed()
        compose.onNodeWithText("1 material").assertIsDisplayed()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithContentDescription("Recent material preview").fetchSemanticsNodes().size == 1
        }
        val before = compose.onNodeWithTag("cnc-status-dot", useUnmergedTree = true).captureToImage()
        compose.mainClock.advanceTimeBy(1_000)
        val after = compose.onNodeWithTag("cnc-status-dot", useUnmergedTree = true).captureToImage()
        val a = before.toPixelMap(); val b = after.toPixelMap()
        assertEquals(a[a.width / 2, a.height / 2], b[b.width / 2, b.height / 2])
        compose.onNodeWithText("RED SCM \u00b7 ON CNC").performClick()
        compose.runOnIdle {
            assertEquals(ref, openedLoaded)
            assertEquals(CncMachines.scm.id, openedMachine)
            assertNull(openedRecent)
        }
        compose.runOnIdle { marks.value = CncSheetMarks() }
        compose.onNodeWithText("RED SCM \u00b7 ON CNC").assertDoesNotExist()
        compose.onNodeWithText("${ref.jobFolderName} • Next sheet 6").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(ref.copy(page = 6), openedRecent) }
    }
    @Test fun unknownFilenameHasNoClickActionOrProgress() {
        val repository = JobRepository(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir)
        compose.setContent { MaterialTheme {
            CncRecentMaterialsSection(emptyList(), true, repository, onOpenSheet = { _, _, _ -> error("Unknown clicked") },
                cncMarks = listOf("Blue SCM" to CncSheetMarks(CncLoadedMark.Unmatched("UNKNOWN_FILE", false))))
        } }
        compose.onNodeWithText("Blue SCM \u00b7 UNKNOWN_FILE").assertHasNoClickAction()
        compose.onNodeWithText("Loaded · idle").assertExists()
        compose.onNodeWithText("Nothing is in progress right now.").assertDoesNotExist()
        compose.onAllNodes(hasText("complete", substring = true)).assertCountEquals(0)
    }
}

