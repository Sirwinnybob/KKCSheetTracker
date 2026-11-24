package com.kkc.sheettracker.ui.jobs

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BoardGridReorderWiringTest {

    @Test
    fun adminModeDoesNotForceListView() {
        val screen = source("ui/jobs/UnifiedJobsScreen.kt").replace("\r\n", "\n")
        val start = screen.indexOf("LaunchedEffect(adminMode)")
        assertTrue(start >= 0)
        val end = screen.indexOf("}\n    }", start)
        assertTrue(end > start)
        val block = screen.substring(start, end)
        assertFalse(block, block.contains("boardView = false"))
        assertFalse(screen.contains("enabled = !adminMode"))
    }

    @Test
    fun gridViewUsesGridReorder() {
        val screen = source("ui/jobs/UnifiedJobsScreen.kt")
        assertTrue(screen.contains("rememberReorderableLazyGridState("))
        assertTrue(screen.contains("moveActiveByKey("))
        assertTrue(screen.contains("boardReorderEnabled(adminMode, query.text)"))
        val count = Regex("itemsIndexed\\(activeOrder").findAll(screen).count()
        assertTrue("expected >= 2 activeOrder item blocks, was $count", count >= 2)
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
            if (candidate.exists()) return candidate.readText()
            val direct = File(dir, "src/main/java/com/kkc/sheettracker/$relativePath")
            if (direct.exists()) return direct.readText()
            dir = dir.parentFile ?: return@repeat
        }
        error("Missing source $relativePath")
    }
}
