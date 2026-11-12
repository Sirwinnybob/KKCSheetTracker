package com.kkc.sheettracker.ui.viewer

import com.kkc.sheettracker.testutil.SourceFiles
import org.junit.Assert.assertTrue
import org.junit.Test

/** Source-text checks: markup saves are ordered on one writer and survive leaving the viewer. */
class MarkupSaveWiringTest {

    private fun source(name: String) = SourceFiles.mainSource("com/kkc/sheettracker/ui/viewer/$name").readText()

    @Test
    fun sheetViewerSaveIsOrderedAndNotCancelledWhenTheScreenLeaves() {
        val viewer = source("SheetViewerScreen.kt")
        val start = viewer.indexOf("fun persistCurrentPageMarkup()")
        assertTrue(start >= 0)
        val body = viewer.substring(start, viewer.indexOf("fun normalizeRoomFolder(", start))
        assertTrue("enqueued in call order", body.contains("scope.launch(start = CoroutineStart.UNDISPATCHED)"))
        assertTrue("single writer, not cancelled with the composition", body.contains("withContext(markupSaveDispatcher + NonCancellable)"))
        assertTrue("a failed write must not crash the viewer", body.contains("runCatching {"))
    }

    @Test
    fun referenceViewerSaveStaysOrderedAndNonCancellable() {
        val viewer = source("UnifiedReferenceViewer.kt")
        assertTrue(viewer.contains("withContext(markupSaveDispatcher + NonCancellable)"))
    }
}
