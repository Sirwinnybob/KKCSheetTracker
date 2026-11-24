package com.kkc.sheettracker.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

private data class SearchJob(val folderName: String, val boardSection: Int)

class SearchedDragMergeTest {

    @Test
    fun `drag during search keeps every job when merge runs against the full list`() {
        val all = listOf(
            SearchJob("A", 0), SearchJob("B", 0), SearchJob("P", 1),
            SearchJob("C", 0), SearchJob("D", 0), SearchJob("E", 0)
        )
        // Search shows only B and D; the drag swapped them in the full unfiltered active order.
        val activeOrder = listOf("A", "D", "C", "B", "E")

        val result = mergeActiveReorder(
            original = all,
            reorderedActiveFolderNames = activeOrder,
            boardSectionOf = { it.boardSection },
            folderNameOf = { it.folderName }
        )

        assertEquals(listOf("A", "D", "P", "C", "B", "E"), result)
        assertEquals(all.map { it.folderName }.sorted(), result.sorted())
    }
}
