package com.kkc.sheettracker.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private data class FakeJob(val folderName: String, val boardSection: Int)

class JobDragReorderTest {

    @Test
    fun `active items take the reordered names in position while pending items keep their own`() {
        val original = listOf(
            FakeJob("A", boardSection = 0),
            FakeJob("B", boardSection = 1),
            FakeJob("C", boardSection = 0),
            FakeJob("D", boardSection = 0)
        )
        // Drag reversed the active subset (A, C, D) to (D, C, A).
        val reordered = listOf("D", "C", "A")

        val result = mergeActiveReorder(
            original = original,
            reorderedActiveFolderNames = reordered,
            boardSectionOf = { it.boardSection },
            folderNameOf = { it.folderName }
        )

        assertEquals(listOf("D", "B", "C", "A"), result)
    }

    @Test
    fun `falls back to original order when reordered list has fewer entries than active items`() {
        val original = listOf(
            FakeJob("A", boardSection = 0),
            FakeJob("B", boardSection = 1),
            FakeJob("C", boardSection = 0),
            FakeJob("D", boardSection = 0)
        )
        // Desynced: only 2 active names captured for 3 active items (e.g. a job moved to
        // Pending Delivery mid-drag). Must not throw and must not misassign names.
        val stale = listOf("D", "C")

        val result = mergeActiveReorder(
            original = original,
            reorderedActiveFolderNames = stale,
            boardSectionOf = { it.boardSection },
            folderNameOf = { it.folderName }
        )

        assertEquals(listOf("A", "B", "C", "D"), result)
    }

    @Test
    fun `falls back to original order when reordered list has more entries than active items`() {
        val original = listOf(
            FakeJob("A", boardSection = 0),
            FakeJob("B", boardSection = 1)
        )
        val stale = listOf("A", "C", "D")

        val result = mergeActiveReorder(
            original = original,
            reorderedActiveFolderNames = stale,
            boardSectionOf = { it.boardSection },
            folderNameOf = { it.folderName }
        )

        assertEquals(listOf("A", "B"), result)
    }

    @Test
    fun `empty active section returns pending items untouched`() {
        val original = listOf(
            FakeJob("X", boardSection = 1),
            FakeJob("Y", boardSection = 1)
        )

        val result = mergeActiveReorder(
            original = original,
            reorderedActiveFolderNames = emptyList(),
            boardSectionOf = { it.boardSection },
            folderNameOf = { it.folderName }
        )

        assertEquals(listOf("X", "Y"), result)
    }

    @Test
    fun `moveActiveByKey moves forward`() {
        val order = mutableListOf("A", "B", "C", "D")

        val moved = moveActiveByKey(order, fromKey = "A", toKey = "C")

        assertTrue(moved)
        assertEquals(listOf("B", "C", "A", "D"), order)
    }

    @Test
    fun `moveActiveByKey moves backward`() {
        val order = mutableListOf("A", "B", "C", "D")

        val moved = moveActiveByKey(order, fromKey = "D", toKey = "B")

        assertTrue(moved)
        assertEquals(listOf("A", "D", "B", "C"), order)
    }

    @Test
    fun `moveActiveByKey ignores non-active target`() {
        val order = mutableListOf("A", "B")

        assertFalse(moveActiveByKey(order, fromKey = "A", toKey = "pinned_B"))
        assertEquals(listOf("A", "B"), order)

        assertFalse(moveActiveByKey(order, fromKey = "A", toKey = "header_job_count"))
        assertEquals(listOf("A", "B"), order)

        assertFalse(moveActiveByKey(order, fromKey = "A", toKey = "P1"))
        assertEquals(listOf("A", "B"), order)
    }

    @Test
    fun `moveActiveByKey ignores non-string keys`() {
        val order = mutableListOf("A", "B")

        assertFalse(moveActiveByKey(order, fromKey = "A", toKey = 42))
        assertEquals(listOf("A", "B"), order)
    }

    @Test
    fun `boardReorderEnabled requires admin mode and a blank query`() {
        assertTrue(boardReorderEnabled(adminMode = true, query = ""))
        assertTrue(boardReorderEnabled(adminMode = true, query = "  "))
        assertFalse(boardReorderEnabled(adminMode = true, query = "530"))
        assertFalse(boardReorderEnabled(adminMode = false, query = ""))
    }
}
