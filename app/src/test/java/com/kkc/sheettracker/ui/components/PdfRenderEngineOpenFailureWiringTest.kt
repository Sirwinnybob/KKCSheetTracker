package com.kkc.sheettracker.ui.components

import com.kkc.sheettracker.testutil.SourceFiles
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Field crash 2026-11-02 (SM-T738U-1220, assembly viewer, job 614): PdfRenderer threw
 * "file not in PDF format or corrupted" (a half-synced PDF) from a crop-tile coroutine and the
 * IOException took down the app. Every render path must treat an unopenable PDF as "no bitmap".
 */
class PdfRenderEngineOpenFailureWiringTest {
    private val source = SourceFiles.mainSource("com/kkc/sheettracker/ui/components/ReferencePdfPane.kt").readText()

    @Test
    fun `render paths never call the throwing opener directly`() {
        assertFalse(
            "use ensureRendererOrNullLocked() in render paths",
            source.contains("val localRenderer = ensureRendererLocked()")
        )
        assertTrue(source.contains("fun ensureRendererOrNullLocked()"))
    }

    @Test
    fun `failed open closes the file descriptor`() {
        val opener = source.substringAfter("private fun ensureRendererLocked()").substringBefore("\n    }\n")
        assertTrue("fd must be closed when PdfRenderer() throws", opener.contains("openedFd.close()"))
    }
}
