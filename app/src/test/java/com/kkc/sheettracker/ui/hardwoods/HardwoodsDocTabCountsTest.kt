package com.kkc.sheettracker.ui.hardwoods

import com.kkc.sheettracker.data.models.HardwoodCutlistRow
import com.kkc.sheettracker.data.models.HardwoodDocType
import com.kkc.sheettracker.data.models.HardwoodDocumentIndex
import com.kkc.sheettracker.data.models.HardwoodRowProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HardwoodsDocTabCountsTest {

    private val ff = HardwoodDocType.FACE_FRAME_CUT_LIST.name

    @Test
    fun `counts parts across batches, leaving out skipped rows and hidden materials`() {
        val docs = listOf(
            HardwoodDocumentIndex(
                docType = HardwoodDocType.FACE_FRAME_CUT_LIST,
                batchId = "b1",
                rows = listOf(
                    HardwoodCutlistRow(rowId = "a", qty = 2, material = "Hickory"),
                    HardwoodCutlistRow(rowId = "b", qty = 1, material = "Hickory"),
                    HardwoodCutlistRow(rowId = "skip", qty = 4, material = "Hickory")
                )
            ),
            HardwoodDocumentIndex(
                docType = HardwoodDocType.FACE_FRAME_CUT_LIST,
                batchId = "b2",
                rows = listOf(
                    HardwoodCutlistRow(rowId = "c", qty = 3, material = "Maple"),
                    HardwoodCutlistRow(rowId = "hidden", qty = 5, material = "Poplar")
                )
            ),
            HardwoodDocumentIndex(
                docType = HardwoodDocType.NAILER_CUT_LIST,
                rows = listOf(HardwoodCutlistRow(rowId = "n", qty = 1, material = "Maple"))
            )
        )
        val progress = mapOf(
            (ff to "a") to HardwoodRowProgress(doneCount = 5), // over-count is capped at qty
            (ff to "b") to HardwoodRowProgress(doneCount = 0),
            (ff to "skip") to HardwoodRowProgress(skipped = true),
            (ff to "c") to HardwoodRowProgress(doneCount = 1)
        )

        val counts = hardwoodsDocTabCounts(docs, progress) { _, material -> material == "Poplar" }

        assertEquals(HardwoodsTabCount(done = 3, total = 6), counts[HardwoodDocType.FACE_FRAME_CUT_LIST])
        assertEquals(HardwoodsTabCount(done = 0, total = 1), counts[HardwoodDocType.NAILER_CUT_LIST])
    }

    @Test
    fun `tab label reads progress, ticks finished lists, and stays empty with nothing to count`() {
        assertEquals("4/10", hardwoodsTabCountLabel(HardwoodsTabCount(4, 10)))
        assertEquals("✓ 2/2", hardwoodsTabCountLabel(HardwoodsTabCount(2, 2)))
        assertNull(hardwoodsTabCountLabel(HardwoodsTabCount(0, 0)))
        assertNull(hardwoodsTabCountLabel(null))
    }

    @Test
    fun `document tabs use short names`() {
        assertEquals("Face Frame", HardwoodDocType.FACE_FRAME_CUT_LIST.tabLabel())
        assertEquals("Closet Rod", HardwoodDocType.CLOSET_ROD_CUT_LIST.tabLabel())
    }
}
