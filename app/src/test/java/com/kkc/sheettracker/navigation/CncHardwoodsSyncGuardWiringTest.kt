package com.kkc.sheettracker.navigation

import com.kkc.sheettracker.testutil.SourceFiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Field crash 2026-11-16 (SM-X808U-5254, CNC viewer, job 704): "close failed: EIO" while
 * HardwoodsProgressStore read a tracker ndjson inside the CNC to Hardwoods sync, launched on IO
 * with no handler, crashed the app. The sync is best-effort and must be guarded.
 */
class CncHardwoodsSyncGuardWiringTest {
    @Test
    fun `every syncCncToHardwoods launch is inside a try`() {
        val source = SourceFiles.mainSource("com/kkc/sheettracker/navigation/NavGraph.kt").readText()
        val calls = Regex("""syncCncToHardwoods\(""").findAll(source).toList()
        assertEquals("expected one call site; update this test if more are added", 1, calls.size)
        val before = source.substring(0, calls.single().range.first).takeLast(400)
        assertTrue("syncCncToHardwoods must be wrapped in try/catch", before.contains("try {"))
    }
}
