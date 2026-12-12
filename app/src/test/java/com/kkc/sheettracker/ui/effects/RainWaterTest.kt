package com.kkc.sheettracker.ui.effects

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Oregon Rain's water (RainWater.kt). Same test in Hours Tracker and KKCSheetTracker. */
class RainWaterTest {

    private fun scene(): RainWater = RainWater(seed = 3).apply {
        setSize(400f, 800f, skyTop = 90f)
        setLedge("eave", 0f, 0f, 400f, 90f, 0f, eave = true)
        setLedge("week", 16f, 110f, 384f, 260f, 16f)
        setLedge("grid", 16f, 276f, 384f, 600f, 16f)
        setLedge("nav", 24f, 700f, 376f, 760f, 20f)
    }

    private fun RainWater.run(seconds: Float) {
        var t = 0f
        while (t < seconds) { step(1f / 60f); t += 1f / 60f }
    }

    @Test
    fun `drops hang under the eave from the start`() {
        val w = scene()
        assertTrue(w.hanging.count { it.ledge.eave } >= 2)
        assertTrue(w.hanging.all { it.y == 90f })
    }

    @Test
    fun `water gathers on the cards and stays calm`() {
        val w = scene()
        w.run(120f)
        assertTrue("beads ${w.beads.size}", w.beads.size in 3..60)
        assertTrue("falling ${w.falling.size}", w.falling.size <= 8)
        assertTrue(w.beads.none { it.ledge.eave })
        // Nothing moves fast: falling drops are capped and rivulets crawl.
        assertTrue(w.falling.all { it.vy <= RainNumbers.TERMINAL })
    }

    @Test
    fun `rounded corners fall away`() {
        val w = scene()
        val week = w.ledges.first { it.key == "week" }
        assertEquals(110f, week.topAt(200f)!!, 0.001f)
        assertTrue(week.topAt(17f)!! > 110f)
        assertNull(week.topAt(10f))
    }

    @Test
    fun `a drop lands on the highest card below it`() {
        val w = scene()
        val hit = w.ledgeBelow(200f, 95f, 300f)
        assertNotNull(hit)
        assertEquals("week", hit!!.first.key)
        assertNull(w.ledgeBelow(5f, 95f, 300f))
    }

    @Test
    fun `nothing lands on a card hidden under the header`() {
        val w = scene()
        w.setLedge("week", 16f, 40f, 384f, 190f, 16f)
        assertEquals("grid", w.ledgeBelow(200f, 95f, 400f)!!.first.key)
    }

    @Test
    fun `water scrolls with its card and goes with it`() {
        val w = scene()
        w.run(60f)
        val grid = w.ledges.first { it.key == "grid" }
        w.addBead(grid, 200f, 2f)
        val before = w.beads.filter { it.ledge === grid }.map { it.x }
        w.setLedge("grid", 16f, 200f, 384f, 524f, 16f)
        assertEquals(before, w.beads.filter { it.ledge === grid }.map { it.x })
        w.removeLedge("grid")
        assertFalse(w.beads.any { it.ledge === grid })
        assertFalse(w.rivulets.any { it.ledge === grid })
    }

    @Test
    fun `touching beads merge`() {
        val w = scene()
        val week = w.ledges.first { it.key == "week" }
        w.addBead(week, 200f, 1f)
        w.addBead(week, 201f, 1f)
        assertEquals(1, w.beads.count { it.ledge === week })
        assertEquals(2f, w.beads.first { it.ledge === week }.volume, 0.001f)
    }

    @Test
    fun `a heavy bead creeps to the corner and runs down the side`() {
        val w = RainWater(seed = 1, amount = 0f).apply {
            setSize(400f, 800f, skyTop = 90f)
            setLedge("card", 16f, 200f, 384f, 400f, 16f)
        }
        val card = w.ledges.first()
        w.addBead(card, 60f, 6f)
        var t = 0f
        while (w.rivulets.isEmpty() && t < 20f) { w.step(1f / 60f); t += 1f / 60f }
        assertEquals(1, w.rivulets.size)
        assertEquals(-1, w.rivulets[0].side)
        // Then it gathers under the bottom corner.
        while (w.hanging.none { it.ledge === card } && t < 40f) { w.step(1f / 60f); t += 1f / 60f }
        assertTrue(w.hanging.any { it.ledge === card })
    }

    @Test
    fun `small beads dry up`() {
        val w = RainWater(seed = 1, amount = 0f).apply {
            setSize(400f, 800f)
            setLedge("card", 16f, 200f, 384f, 400f, 16f)
        }
        w.addBead(w.ledges.first(), 200f, 1f)
        repeat(60 * 40) { w.step(1f / 60f) }
        assertTrue(w.beads.isEmpty())
    }

    @Test
    fun `a long pause never jumps the water`() {
        val w = scene()
        val before = w.time
        w.step(5f)
        assertEquals(RainNumbers.MAX_STEP, w.time - before, 0.0001f)
    }
}
