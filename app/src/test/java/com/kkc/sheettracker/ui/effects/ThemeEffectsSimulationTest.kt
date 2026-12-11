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
        ThemeEffectsSimulation(seed = 42L).apply { configure(snow, sparkles, width, height, density = 1f) }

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
        assertTrue("snow piled up", pile.max() > 3f)
        assertTrue("never taller than maxPileDp", pile.max() <= heavySnow.maxPileDp + 0.001f)
        // The rounded ends taper: the outermost bins stay lower than the middle.
        assertTrue(pile.first() < pile[pile.size / 2])
        assertTrue(pile.last() < pile[pile.size / 2])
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
