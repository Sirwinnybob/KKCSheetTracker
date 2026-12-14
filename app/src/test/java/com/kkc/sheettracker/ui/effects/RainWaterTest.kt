package com.kkc.sheettracker.ui.effects

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot

/** Oregon Rain's simulation, with deterministic scenes for motion and geometry. */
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
    fun `runoff stays on both rounded corners until it reaches the bottom tangent`() {
        for (side in listOf(-1, 1)) {
            val w = RainWater(seed = 1, amount = 0f).apply {
                setSize(400f, 800f)
                setLedge("card", 16f, 200f, 384f, 320f, 20f)
            }
            val card = w.ledges.single()
            val tangentX = if (side < 0) card.left + card.radius else card.right - card.radius
            val sideX = if (side < 0) card.left else card.right
            val dt = 1f / 60f
            w.addBead(card, tangentX - side * 0.1f, 8f)

            w.step(dt)

            val run = w.rivulets.single()
            assertEquals(side, run.side)
            assertTrue(abs(run.edge.x - tangentX) <= RainNumbers.CREEP_MAX * dt)
            assertEquals(card.top, run.edge.y, 0.01f)
            var previous = run.edge
            var sawTopArc = false
            var sawBottomArc = false
            repeat(60 * 20) {
                if (run.volume > 0f) {
                    w.step(dt)
                    val point = run.edge
                    val travel = hypot(point.x - previous.x, point.y - previous.y)
                    assertTrue("The visible contact must stay within one frame of travel", travel <= 0.51f)
                    assertTrue(point.y >= previous.y - 0.001f)
                    val insideSide = abs(point.x - sideX) > 0.1f
                    sawTopArc = sawTopArc || (insideSide && point.y in (card.top + 2f)..(card.top + card.radius - 2f))
                    sawBottomArc = sawBottomArc || (insideSide && point.y in (card.bottom - card.radius + 2f)..(card.bottom - 2f))
                    previous = point
                }
            }

            assertTrue(sawTopArc)
            assertTrue(sawBottomArc)
            assertEquals(0f, run.volume, 0f)
            val hanging = w.hanging.single()
            assertEquals(tangentX, hanging.x, 0.001f)
            assertEquals(card.bottom, hanging.y, 0.001f)
            assertEquals(hanging.x, run.edge.x, 0.001f)
            assertEquals(hanging.y, run.edge.y, 0.001f)
            val curvedTrail = (0 until run.trailPoints).map(run::trailPoint)
            assertTrue(curvedTrail.any { abs(it.x - sideX) > 0.1f && it.y < card.bottom - 0.1f })
        }
    }

    @Test
    fun `beads spread along the flat edge and round up as it turns`() {
        val flat = RainSurfaceProfile(volume = 7f, normalY = -1f, motion = 0.2f, skew = 0.8f)
        val turning = RainSurfaceProfile(volume = 7f, normalY = -0.65f, motion = 0.2f, skew = 0.8f)
        val side = RainSurfaceProfile(volume = 7f, normalY = 0f, motion = 0.2f, skew = 0.8f)
        val footprint = flat.contour.front + flat.contour.back

        assertEquals(0f, flat.heightAt(-flat.contour.width), 0f)
        assertEquals(0f, flat.heightAt(0f), 0f)
        assertTrue(flat.heightAt(flat.contour.width) < footprint * 0.25f)
        assertTrue(flat.contour.front > flat.contour.back)
        assertTrue(footprint > turning.contour.front + turning.contour.back)
        assertTrue(turning.contour.front > side.contour.front)
        assertTrue(turning.heightAt(0f) > flat.heightAt(0f))
        assertTrue(side.heightAt(0f) > turning.heightAt(0f))
    }

    @Test
    fun `a moving drop can straddle both ends of a ledge contour`() {
        val water = scene()
        val card = water.ledges.first { it.key == "week" }
        val radius = 5f
        val drop = RainDropProfile(front = radius, crossRadius = radius, pull = 0.8f)
        val relaxed = RainDropProfile(front = radius, crossRadius = radius, pull = 0f)

        assertEquals(relaxed.front, drop.front, 0f)
        assertTrue(drop.back > relaxed.back && drop.width < relaxed.width)
        assertTrue(drop.bulb > 0f && drop.tailWidth < drop.noseWidth)
        for (side in listOf(-1, 1)) {
            val top = card.surfaceAt(side, 0f)
            val topTail = card.surfaceAt(side, -drop.back)
            val topNose = card.surfaceAt(side, drop.front)
            assertEquals(top.y, topTail.y, 0.001f)
            assertEquals(top.x - side * drop.back, topTail.x, 0.001f)
            assertTrue(topNose.y > top.y && topNose.normalX * side > 0f)

            val bottom = card.surfaceAt(side, card.runoffLength)
            val bottomTail = card.surfaceAt(side, card.runoffLength - drop.back)
            val bottomNose = card.surfaceAt(side, card.runoffLength + drop.front)
            assertTrue(bottomTail.y < bottom.y && bottomTail.normalX * side > 0f)
            assertEquals(bottom.y, bottomNose.y, 0.001f)
            assertEquals(bottom.x - side * drop.front, bottomNose.x, 0.001f)
        }
    }

    @Test
    fun `falling drop starts at the hanging bulb and lands when its leading edge hits`() {
        val w = RainWater(seed = 1, amount = 0f).apply {
            setSize(200f, 300f)
            setLedge("source", 10f, 60f, 190f, 100f, 8f)
            setLedge("catch", 10f, 140f, 190f, 230f, 8f)
        }
        val source = w.ledges.first()
        val pinned = RainHanging(source, dx = 90f, volume = 6f, growth = 0f, limit = 6f, sway = 1.2f)
        w.hanging.add(pinned)
        val bulbX = pinned.bulbX
        val bulbY = pinned.bulbY
        val bulbRadius = hangingRadius(pinned.volume)

        w.step(1f / 60f)

        val released = w.falling.single()
        assertEquals(bulbX, released.x, 0f)
        assertEquals(bulbY, released.y, 0f)
        assertEquals(bulbRadius, released.radiusY, 0f)
        assertEquals(6f, pinned.volume + released.volume, 0.001f)

        repeat(60) {
            if (w.falling.isNotEmpty()) w.step(1f / 60f)
        }

        assertTrue(w.falling.isEmpty())
        val impact = w.splashes.single()
        assertEquals(released.x, impact.x, 0f)
        assertEquals(140f, impact.y, 0f)
        val bead = w.beads.single()
        assertEquals("catch", bead.ledge.key)
        assertTrue(abs(bead.x - impact.x) <= RainNumbers.CREEP_MAX / 60f)
        assertTrue(released.y < 140f && released.y + released.radiusY >= 140f)
    }

    @Test
    fun `falling motion agrees at 30 and 60 frames per second through terminal speed`() {
        fun fallAt(rate: Int): RainFalling {
            val w = RainWater(seed = 1, amount = 0f).apply { setSize(400f, 800f) }
            val drop = RainFalling(x = 200f, y = 100f, volume = 6f, vy = 8f, launchRadius = 4f)
            w.falling.add(drop)
            repeat(rate) { w.step(1f / rate) }
            return w.falling.single()
        }

        val atThirty = fallAt(30)
        val atSixty = fallAt(60)
        assertEquals(RainNumbers.TERMINAL, atThirty.vy, 0f)
        assertEquals(atThirty.vy, atSixty.vy, 0f)
        assertEquals(atThirty.y, atSixty.y, 0.001f)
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
    fun `foreground streaks vary their motion and follow the angle they are drawn at`() {
        val w = RainWater(seed = 3, amount = 1f, wind = 0.2f).apply { setSize(1000f, 1000f) }
        val foreground = w.streaks.filter { it.front && it.y < 900f }
        val background = w.streaks.filterNot { it.front }
        val before = foreground.map { it.x to it.y }

        w.step(1f / 60f)

        assertTrue(foreground.size > 1)
        assertTrue(foreground.maxOf { it.length } - foreground.minOf { it.length } > 4f)
        assertTrue(foreground.minOf { it.speed } > background.maxOf { it.speed })
        assertTrue(foreground.any { abs(it.slope - w.wind) > 0.01f })
        assertTrue(background.all { it.slope == w.wind })
        before.zip(foreground).forEach { (position, streak) ->
            val (oldX, oldY) = position
            val fall = streak.y - oldY
            assertTrue(fall > 0f)
            assertEquals(streak.slope * fall, streak.x - oldX, 0.001f)
        }
    }

    @Test
    fun `a long pause never jumps the water`() {
        val w = scene()
        val before = w.time
        w.step(5f)
        assertEquals(RainNumbers.MAX_STEP, w.time - before, 0.0001f)
    }
}
