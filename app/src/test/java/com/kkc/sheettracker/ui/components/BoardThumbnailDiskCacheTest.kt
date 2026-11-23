package com.kkc.sheettracker.ui.components

import java.io.File
import kotlin.io.path.createTempDirectory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BoardThumbnailDiskCacheTest {

    @Test
    fun keyChangesWithSignatureWidthAndDarkFlag() {
        val base = BoardThumbnailDiskCache.key("a.pdf|10|1", 600, false)
        assertEquals(base, BoardThumbnailDiskCache.key("a.pdf|10|1", 600, false))
        assertNotEquals(base, BoardThumbnailDiskCache.key("a.pdf|11|1", 600, false))
        assertNotEquals(base, BoardThumbnailDiskCache.key("a.pdf|10|2", 600, false))
        assertNotEquals(base, BoardThumbnailDiskCache.key("a.pdf|10|1", 300, false))
        assertNotEquals(base, BoardThumbnailDiskCache.key("a.pdf|10|1", 600, true))
    }

    @Test
    fun signatureChangesWhenPdfIsRewritten() {
        val dir = createTempDirectory("thumbsig").toFile()
        try {
            val pdf = File(dir, "sheet.pdf").apply { writeText("one") }
            pdf.setLastModified(1_000_000L)
            val first = BoardThumbnailDiskCache.signature(pdf)
            pdf.writeText("longer content")
            pdf.setLastModified(2_000_000L)
            assertNotEquals(first, BoardThumbnailDiskCache.signature(pdf))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun pruneDropsOldestEntriesAndTempFiles() {
        val dir = createTempDirectory("thumbprune").toFile()
        try {
            val files = (1..5).map { i ->
                File(dir, "k$i.webp").apply {
                    writeText("x")
                    setLastModified(i * 1_000_000L)
                }
            }
            val temp = File(dir, "orphan.tmp").apply { writeText("x") }

            BoardThumbnailDiskCache(dir).prune(maxFiles = 3)

            assertFalse(files[0].exists())
            assertFalse(files[1].exists())
            assertTrue(files[2].exists())
            assertTrue(files[3].exists())
            assertTrue(files[4].exists())
            assertFalse(temp.exists())
        } finally {
            dir.deleteRecursively()
        }
    }
}
