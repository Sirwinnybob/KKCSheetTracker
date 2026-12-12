package com.kkc.sheettracker.ui.effects

import com.kkc.sheettracker.ui.theme.KKCSnowEffect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeEffectsSimulationTest {

    private val width = 800f
    private val height = 1280f
    private val bar = EffectsRect(left = 16f, top = 1180f, right = 784f, bottom = 1250f)
    private val heavySnow = KKCSnowEffect(amount = 1f, speed = 2f, wind = 0f, sizeDp = 4f, maxPileDp = 10f)

    private fun sim(snow: KKCSnowEffect? = heavySnow, sparkles: Int = 0) =
        ThemeEffectsSimulation(seed = 42L).apply { configure(snow, sparkles, this@ThemeEffectsSimulationTest.width, this@ThemeEffectsSimulationTest.height, density = 1f) }

    private fun ThemeEffectsSimulation.run(seconds: Float, falling: Boolean = true, navBar: EffectsRect? = bar, key: Any? = "dashboard") {
        var t = 0f
        while (t < seconds) {
            step(0.05f, falling, navBar, key)
            t += 0.05f
        }
    }

    @Test
    fun flakeCountFollowsAmountAndScreenSizeAndIsCapped() {
        val light = ThemeEffectsSimulation.flakeCountFor(KKCSnowEffect(amount = 0.25f), 800f, 1280f)
        val heavy = ThemeEffectsSimulation.flakeCountFor(KKCSnowEffect(amount = 1f), 800f, 1280f)
        assertTrue("more snow at a higher amount", heavy > light * 3)
        assertEquals(0, ThemeEffectsSimulation.flakeCountFor(KKCSnowEffect(amount = 0f), 800f, 1280f))
        assertEquals(ThemeEffectsSimulation.MAX_FLAKES, ThemeEffectsSimulation.flakeCountFor(KKCSnowEffect(amount = 1f), 5000f, 5000f))
    }

    @Test
    fun snowBuildsUpOnTheNavBarAndNeverPastItsLimit() {
        val s = sim()
        s.run(seconds = 120f)
        val pile = s.pile
        val middle = pile.copyOfRange(pile.size / 4, pile.size * 3 / 4)
        assertTrue("snow piled up", middle.average() > 3f)
        assertTrue("never deeper than maxPileDp on the flat top", middle.max() <= heavySnow.maxPileDp + 0.001f)
        // Snow can't stay on the rounded ends: the outermost bins stay lower than the middle.
        assertTrue(pile.first() < middle.average())
        assertTrue(pile.last() < middle.average())
    }

    @Test
    fun snowBuildsUpSlowlyNotInAFewSeconds() {
        // The theme snow most themes use, on a 10" tablet.
        val s = ThemeEffectsSimulation(seed = 42L).apply {
            configure(KKCSnowEffect(amount = 0.55f, sizeDp = 3.2f), 0, this@ThemeEffectsSimulationTest.width, this@ThemeEffectsSimulationTest.height, density = 1f)
        }
        s.run(seconds = 20f)
        val middle = s.pile.copyOfRange(s.pile.size / 4, s.pile.size * 3 / 4)
        assertTrue("only a dusting after 20 seconds, was ${middle.average()}", middle.average() < 0.5f)
        s.run(seconds = 280f)
        val later = s.pile.copyOfRange(s.pile.size / 4, s.pile.size * 3 / 4)
        assertTrue("a real drift after five minutes, was ${later.average()}", later.average() > 2f)
        assertTrue("still not full after five minutes", later.average() < 8f)
    }

    @Test
    fun theBarEdgeCurvesDownOverItsRoundedEnds() {
        val s = sim()
        s.run(seconds = 1f)
        assertEquals(0f, s.barDrop(400f, bar), 0f)
        assertEquals(0f, s.barDrop(bar.left + 20f, bar), 0.001f)
        // Right at the end, the bar's edge is a full corner radius below its top.
        assertEquals(20f, s.barDrop(bar.left, bar), 0.001f)
        assertTrue(s.barDrop(bar.left + 5f, bar) > s.barDrop(bar.left + 10f, bar))
        // A short bar is a pill: the radius is clamped to half its height, like RoundedCornerShape.
        val short = bar.copy(bottom = bar.top + 24f)
        assertEquals(12f, s.barDrop(short.right, short), 0.001f)
        // The pile rests on that curve.
        assertEquals(s.pile.size, s.pileBase.size)
        assertTrue(s.pileBase.first() > 5f)
        assertEquals(0f, s.pileBase[s.pileBase.size / 2], 0f)
    }

    @Test
    fun snowSlidesOffTheRoundedEndsAsSmallClumps() {
        val s = sim()
        var leftClumps = 0
        var rightClumps = 0
        var t = 0f
        while (t < 120f) {
            val before = s.chunks.size
            s.step(0.05f, falling = true, navBar = bar, navKey = "dashboard")
            for (c in s.chunks.drop(before)) {
                assertTrue("a slid-off clump is small", c.radius < 6f)
                if (c.x <= bar.left && c.vx < 0f) leftClumps++
                if (c.x >= bar.right && c.vx > 0f) rightClumps++
            }
            t += 0.05f
        }
        assertTrue("snow fell off the left end ($leftClumps)", leftClumps > 0)
        assertTrue("snow fell off the right end ($rightClumps)", rightClumps > 0)
    }

    @Test
    fun pileSettlesIntoASoftShapeAndThenHoldsStill() {
        val s = sim()
        s.run(seconds = 90f)
        s.run(seconds = 60f, falling = false)
        assertFalse("settling comes to a full stop", s.pileSettling)
        val bw = s.binWidth()
        for (b in 0 until s.pile.size - 1) {
            val rise = (s.pileBase[b + 1] - s.pile[b + 1]) - (s.pileBase[b] - s.pile[b])
            // Where there's snow to slide, no step is steeper than the snow can hold.
            if (s.pile[b] > 0.05f && s.pile[b + 1] > 0.05f) {
                assertTrue("bin $b too steep: $rise", kotlin.math.abs(rise) <= ThemeEffectsSimulation.REPOSE_SLOPE * bw + 0.2f)
            }
        }
    }

    /**
     * True if anything is fully hidden inside the bar or below it within its width. The small
     * margin allows for snow that settled or landed later in the same step raising the surface;
     * the next step retires such a flake.
     */
    private fun ThemeEffectsSimulation.anythingThroughTheBar(): Boolean {
        val margin = 4f
        for (i in 0 until flakeCount) {
            if (!flakeActive[i]) continue
            val surface = barSurfaceAt(flakeX[i]) ?: continue
            if (flakeY[i] - flakeRadius[i] > surface + margin) return true
        }
        for (c in chunks) {
            val surface = barSurfaceAt(c.x) ?: continue
            if (c.vy > 0f && c.y - c.radius > surface + margin) return true
        }
        return false
    }

    @Test
    fun snowNeverFallsThroughTheNavBar() {
        for (snow in listOf(heavySnow, heavySnow.copy(pileOnNavBar = false), heavySnow.copy(wind = 1f))) {
            val s = sim(snow)
            var t = 0f
            while (t < 60f) {
                // Change screens now and then so knocked-off clumps fall too.
                val key = if ((t / 15f).toInt() % 2 == 0) "dashboard" else "jobs"
                s.step(0.05f, falling = true, navBar = bar, navKey = key)
                assertFalse("snow came out under the bar at ${t}s", s.anythingThroughTheBar())
                t += 0.05f
            }
            assertEquals(bar, s.barRect)
        }
    }

    @Test
    fun snowBesideTheBarStillFallsToTheBottom() {
        val narrowBar = bar.copy(left = 300f, right = 500f)
        val s = sim(heavySnow.copy(pileOnNavBar = false))
        var sawBelow = false
        var t = 0f
        while (t < 30f) {
            s.step(0.05f, falling = true, navBar = narrowBar, navKey = "dashboard")
            for (i in 0 until s.flakeCount) {
                if (s.flakeActive[i] && s.flakeY[i] > narrowBar.bottom && s.flakeX[i] < narrowBar.left) sawBelow = true
            }
            t += 0.05f
        }
        assertTrue("snow to the side of the bar keeps falling past it", sawBelow)
        assertNull("no bar, no surface", sim().apply { step(0.05f, true, null, null) }.barSurfaceAt(400f))
    }

    @Test
    fun changingScreensKnocksThePileOffAndItFallsAway() {
        val s = sim()
        s.run(seconds = 60f, key = "dashboard")
        assertTrue(s.pile.max() > 1f)

        s.step(0.016f, falling = true, navBar = bar, navKey = "jobs")
        assertTrue("pile became falling clumps", s.chunks.isNotEmpty())
        // At most a flake or two can land in the same frame; the old pile is gone.
        assertTrue("the new screen starts with a bare bar", s.pile.max() < 1.5f)

        s.run(seconds = 3f, key = "jobs")
        assertTrue("clumps fell off the bottom of the screen", s.chunks.isEmpty())
    }

    @Test
    fun theBarMovingOrHidingAlsoShakesThePileOff() {
        val s = sim()
        s.run(seconds = 60f)
        val minimized = bar.copy(top = bar.top + 30f)
        s.step(0.016f, falling = true, navBar = minimized, navKey = "dashboard")
        assertTrue(s.chunks.isNotEmpty())

        val s2 = sim()
        s2.run(seconds = 60f)
        s2.step(0.016f, falling = true, navBar = null, navKey = null)
        assertTrue(s2.chunks.isNotEmpty())
        assertNull(s2.pileRect)
    }

    @Test
    fun aSmallNudgeOfTheBarKeepsThePile() {
        val s = sim()
        s.run(seconds = 60f)
        s.step(0.016f, falling = true, navBar = bar.copy(top = bar.top + 0.5f), navKey = "dashboard")
        assertTrue(s.chunks.isEmpty())
        assertTrue(s.pile.max() > 1f)
    }

    @Test
    fun whenSnowStopsTheSkyEmptiesAndNothingMoves() {
        val s = sim()
        s.run(seconds = 5f)
        assertTrue(s.hasMotion)

        s.run(seconds = 60f, falling = false)
        assertFalse("every flake landed or left, so the frame loop can stop", s.hasMotion)
        val pileBefore = s.pile.copyOf()
        s.run(seconds = 10f, falling = false)
        assertFalse("no new snow while stopped", s.hasMotion)
        assertTrue("the pile stays put while resting", pileBefore.contentEquals(s.pile))
    }

    @Test
    fun snowStartsAgainAfterAStop() {
        val s = sim()
        s.run(seconds = 60f, falling = false)
        assertFalse(s.hasMotion)
        s.run(seconds = 10f, falling = true)
        assertTrue(s.hasMotion)
    }

    @Test
    fun noPileWhenTheThemeTurnsItOff() {
        val s = sim(heavySnow.copy(pileOnNavBar = false))
        s.run(seconds = 60f)
        assertTrue(s.pile.isEmpty())
        assertNull(s.pileRect)
    }

    @Test
    fun resetClearsEverything() {
        val s = sim()
        s.run(seconds = 30f)
        s.reset()
        assertFalse(s.hasMotion)
        assertTrue(s.pile.isEmpty())
        assertTrue(s.chunks.isEmpty())
    }

    @Test
    fun timeOnlyAdvancesWhileStepping() {
        val s = sim(sparkles = 10)
        s.run(seconds = 1f)
        val t = s.timeSec
        assertTrue(t > 0.9f)
        s.configure(heavySnow, 10, width, height, density = 1f)
        assertEquals(t, s.timeSec, 0f)
        assertEquals(10, s.sparkleX.size)
    }

    @Test
    fun aLongHitchDoesNotTeleportFlakes() {
        val s = sim()
        val before = s.flakeY.copyOf()
        s.step(5f, falling = true, navBar = null, navKey = null)
        var maxMove = 0f
        for (i in before.indices) {
            val moved = s.flakeY[i] - before[i]
            if (moved > 0f) maxMove = maxOf(maxMove, moved)
        }
        assertTrue("a step is capped at ${ThemeEffectsSimulation.MAX_STEP_SEC}s", maxMove < 20f)
    }
}
