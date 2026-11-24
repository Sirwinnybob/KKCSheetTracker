package com.kkc.sheettracker.ui.jobs

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BoardGridReorderWiringTest {

    private val screen get() = source("ui/jobs/UnifiedJobsScreen.kt")

    private fun between(text: String, from: String, to: String): String {
        val start = text.indexOf(from)
        assertTrue("missing $from", start >= 0)
        val end = text.indexOf(to, start + from.length)
        assertTrue("missing $to after $from", end > start)
        return text.substring(start, end)
    }

    @Test
    fun adminModeDoesNotForceListView() {
        val block = between(screen, "LaunchedEffect(adminMode)", "}\n    }")
        assertFalse(block, block.contains("boardView = false"))
        val toggle = between(screen, "Cycles List -> Grid", "TopBarClock()")
        assertFalse(toggle, toggle.contains("enabled = !adminMode"))
    }

    @Test
    fun gridViewUsesGridReorder() {
        val s = screen
        assertTrue(s.contains("rememberReorderableLazyGridState("))
        assertTrue(s.contains("moveActiveByKey("))
        assertTrue(s.contains("boardReorderEnabled(adminMode, query.text)"))
        val grid = between(s, "isBoardView ->", "\n                    else -> {")
        assertTrue(grid.contains("itemsIndexed(activeOrder"))
        assertTrue(grid.contains("ReorderableItem(\n                                        cardGridReorderState") ||
            grid.contains("ReorderableItem(cardGridReorderState"))
        assertTrue(grid.contains("showDragHandle = boardReorderOn"))
        assertTrue(Regex("itemsIndexed\\(activeOrder").findAll(s).count() >= 2)
    }

    @Test
    fun thumbnailViewUsesGridReorder() {
        val board = source("ui/components/JobBoardGrid.kt")
        assertTrue(board.contains("reorderState: ReorderableLazyGridState?"))
        assertTrue(board.contains("ReorderableItem("))
        assertTrue(board.contains("draggableHandle("))
        assertTrue(board.contains("showDragHandle"))
        assertTrue(board.contains("key = { \"pending_\${it.folderName}\" }"))
        val s = screen
        val thumb = between(s, "isThumbnailBoard ->", "isBoardView ->")
        assertTrue(thumb.contains("items = activeOrder.mapNotNull"))
        assertTrue(thumb.contains("showDragHandle = boardReorderOn"))
        assertTrue(thumb.contains("onDragStopped = { saveActiveOrder() }"))
        assertTrue(Regex("rememberReorderableLazyGridState\\(").findAll(s).count() >= 2)
    }

    @Test
    fun listReorderMovesByKey() {
        val s = screen
        val list = between(s, "rememberReorderableLazyListState(listState)", "val boardReorderOn")
        assertTrue(list.contains("moveActiveByKey(activeOrder, from.key, to.key)"))
        assertFalse(s.contains("dragOffset"))
    }

    @Test
    fun activeOrderKeyedOnUnfilteredActiveNames() {
        val s = screen
        assertTrue(s.contains("val allActiveFolderNames = remember(cards)"))
        assertTrue(s.contains("remember(spec.modeName, scanGeneration, allActiveFolderNames)"))
    }

    @Test
    fun pinnedFlightCopiesHideGrip() {
        val s = screen
        val flight = s.substring(s.indexOf("showDepth = false"))
        assertTrue(Regex("showDragHandle = false").findAll(flight).count() >= 1)
        val overlay = between(s, "if (standardAlpha > 0f)", "\n    }\n}")
        assertTrue(Regex("showDragHandle = false").findAll(overlay).count() >= 2)
    }

    @Test
    fun gridPinnedAndPendingCardsHideGrip() {
        val s = screen
        val pinned = between(s, "key = { _, card -> \"pinned_\${card.folderName}\" },", "item(key = \"pinned_divider\"")
        assertTrue(pinned.contains("showDragHandle = false"))
        val pending = between(s, "itemsIndexed(pendingCards, key = { _, card -> card.folderName }) { index, card ->", "                    else -> {")
        assertTrue(pending.contains("showDragHandle = false"))
    }

    @Test
    fun saveMergesAgainstAllCardsAndThumbnailHonorsLowEnd() {
        val s = screen
        val save = between(s, "val saveActiveOrder = {", "saveScope.launch")
        assertTrue(save.contains("original = cards.map"))
        assertFalse(save.contains("filteredCards"))
        assertTrue(s.contains("reorderState = if (adminMode) thumbGridReorderState else null"))
        val board = source("ui/components/JobBoardGrid.kt")
        assertTrue(board.contains("animateItemModifier = if (animationsDisabled) Modifier else Modifier.animateItem()"))
    }

    @Test
    fun cardGripGatedByShowDragHandle() {
        val card = source("ui/jobs/UnifiedJobCard.kt")
        assertTrue(card.contains("showDragHandle: Boolean = adminMode"))
        assertTrue(card.contains("adminMode && showDragHandle"))
    }

    private fun source(relativePath: String): String {
        var dir = File(System.getProperty("user.dir") ?: ".").absoluteFile
        repeat(8) {
            val candidate = File(dir, "app/src/main/java/com/kkc/sheettracker/$relativePath")
            if (candidate.exists()) return candidate.readText().replace("\r\n", "\n")
            val direct = File(dir, "src/main/java/com/kkc/sheettracker/$relativePath")
            if (direct.exists()) return direct.readText().replace("\r\n", "\n")
            dir = dir.parentFile ?: return@repeat
        }
        error("Missing source $relativePath")
    }
}
