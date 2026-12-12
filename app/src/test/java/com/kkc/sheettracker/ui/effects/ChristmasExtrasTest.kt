package com.kkc.sheettracker.ui.effects

import com.kkc.sheettracker.ui.theme.KKCCountdownEffect
import com.kkc.sheettracker.ui.theme.KKCSleighEffect
import com.kkc.sheettracker.ui.theme.KKCSnowEffect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

/** Santa's sleigh, the countdown tag, the finish burst, tap-a-light and shake-for-a-flurry. */
class ChristmasExtrasTest {

    private val width = 800f
    private val height = 1280f
    private val header = EffectsRect(left = 0f, top = 0f, right = 800f, bottom = 120f)
    private val bar = EffectsRect(left = 16f, top = 1180f, right = 784f, bottom = 1250f)

    private fun sim(snow: KKCSnowEffect? = KKCSnowEffect()) =
        ThemeEffectsSimulation(seed = 11L).apply { configure(snow, 0, this@ChristmasExtrasTest.width, this@ChristmasExtrasTest.height, density = 1f) }

    private fun ThemeEffectsSimulation.run(seconds: Float, falling: Boolean = true, each: () -> Unit = {}) {
        var t = 0f
        while (t < seconds) {
            step(0.05f, falling, bar, "dashboard", header)
            each()
            t += 0.05f
        }
    }

    // ---- countdown ----

    @Test
    fun countdownCountsSleepsAndSaysMerryChristmasOnTheDay() {
        val c = KKCCountdownEffect()
        assertEquals("24 sleeps till Christmas", christmasCountdownLabel(LocalDate.of(2026, 12, 1), c))
        assertEquals("14 sleeps till Christmas", christmasCountdownLabel(LocalDate.of(2026, 12, 11), c))
        assertEquals("1 sleep till Christmas", christmasCountdownLabel(LocalDate.of(2026, 12, 24), c))
        assertEquals("Merry Christmas!", christmasCountdownLabel(LocalDate.of(2026, 12, 25), c))
    }

    @Test
    fun countdownIsHiddenOutsideItsDays() {
        val c = KKCCountdownEffect(fromDay = 10)
        assertNull(christmasCountdownLabel(LocalDate.of(2026, 12, 9), c))
        assertEquals("15 sleeps till Christmas", christmasCountdownLabel(LocalDate.of(2026, 12, 10), c))
        assertNull(christmasCountdownLabel(LocalDate.of(2026, 12, 26), c))
        assertNull(christmasCountdownLabel(LocalDate.of(2026, 11, 30), c))
        assertNull(christmasCountdownLabel(LocalDate.of(2027, 7, 4), c))
    }

    @Test
    fun countdownNeverSaysHolidays() {
        val c = KKCCountdownEffect()
        for (day in 1..31) {
            val label = christmasCountdownLabel(LocalDate.of(2026, 12, day), c) ?: continue
            assertTrue(label, label.contains("Christmas"))
            assertFalse(label, label.lowercase().contains("holiday"))
        }
    }

    @Test
    fun theTagChangesOverAtMidnight() {
        assertEquals(60_000L, msUntilNextMidnight(LocalDateTime.of(2026, 12, 24, 23, 59)))
        assertEquals(1_000L, msUntilNextMidnight(LocalDateTime.of(2026, 12, 24, 23, 59, 59, 999_000_000)))
    }

    // ---- particles ----

    @Test
    fun particlePoolIsCappedAndEmptiesWhenEverythingExpires() {
        val p = EffectsParticles(capacity = 5)
        repeat(5) { assertTrue(p.add(EffectsParticles.Kind.TWINKLE, 100f, 100f, 0f, 0f, 2f, 0.5f)) }
        assertFalse("full pool adds nothing", p.add(EffectsParticles.Kind.TWINKLE, 100f, 100f, 0f, 0f, 2f, 0.5f))
        assertEquals(5, p.count)
        assertEquals(1f, p.alpha(0), 0.0001f)
        repeat(20) { p.step(0.05f, 1f, height) { null } }
        assertEquals(0, p.count)
    }

    @Test
    fun burstSnowNeverGoesThroughTheNavBar() {
        val p = EffectsParticles(capacity = 10)
        p.add(EffectsParticles.Kind.FLURRY, 400f, 1100f, 0f, 200f, 3f, 60f)
        p.add(EffectsParticles.Kind.FLURRY, 5f, 1100f, 0f, 200f, 3f, 60f)
        repeat(10) { p.step(0.05f, 1f, height) { x -> if (x in bar.left..bar.right) bar.top else null } }
        assertEquals("the one over the bar stops at it, the one beside it keeps falling", 1, p.count)
        assertTrue(p.x[0] < bar.left)
    }

    // ---- string lights layout ----

    @Test
    fun aTapFindsTheBulbThatIsDrawnThere() {
        val spacing = 40f
        val n = StringLightsLayout.bulbCount(header, spacing)
        assertEquals(20, n)
        for (i in listOf(0, 7, n - 1)) {
            val x = StringLightsLayout.bulbX(i, header, spacing)
            val y = StringLightsLayout.bulbCenterY(i, header, spacing, 1f)
            assertEquals(i, StringLightsLayout.bulbAt(x, y, header, spacing, 1f))
            assertEquals("a near miss still counts", i, StringLightsLayout.bulbAt(x + 8f, y - 6f, header, spacing, 1f))
        }
        assertEquals("the header's title isn't a bulb", -1, StringLightsLayout.bulbAt(400f, 40f, header, spacing, 1f))
        assertEquals("the page below isn't a bulb", -1, StringLightsLayout.bulbAt(400f, 400f, header, spacing, 1f))
    }

    @Test
    fun bulbsHangFromTheWireInSwags() {
        val spacing = 40f
        val ends = StringLightsLayout.wireY(header.left, header, spacing, 1f)
        val middle = StringLightsLayout.wireY(header.left + spacing * 1.5f, header, spacing, 1f)
        assertEquals(header.bottom - 1f, ends, 0.001f)
        assertEquals(ends + StringLightsLayout.SAG_DP, middle, 0.001f)
    }

    // ---- shake ----

    @Test
    fun aRealShakeCountsOnce() {
        val d = ShakeDetector()
        val hard = 9.81f + 16f
        assertFalse(d.onReading(hard, 0f, 0f, 0L))
        assertFalse(d.onReading(-hard, 0f, 0f, 200L))
        assertTrue(d.onReading(hard, 0f, 0f, 400L))
        assertFalse("cooling down", d.onReading(hard, 0f, 0f, 600L))
        assertFalse(d.onReading(-hard, 0f, 0f, 800L))
        assertFalse(d.onReading(hard, 0f, 0f, 1000L))
    }

    @Test
    fun bumpsAndCarryingDoNotCount() {
        val d = ShakeDetector()
        // Resting on the bench.
        repeat(100) { assertFalse(d.onReading(0f, 0f, 9.81f, it * 20L)) }
        // A bump: one sharp jolt that rings for a few readings.
        val jolt = 9.81f + 15f
        for (t in 3000L..3060L step 20L) assertFalse(d.onReading(jolt, 0f, 0f, t))
        // Carried across the shop: lively, but under a real shake.
        repeat(200) { assertFalse(d.onReading(4f, 3f, 9.81f + 5f, 5000L + it * 20L)) }
        // Jolts too far apart.
        assertFalse(d.onReading(jolt, 0f, 0f, 10_000L))
        assertFalse(d.onReading(jolt, 0f, 0f, 11_000L))
        assertFalse(d.onReading(jolt, 0f, 0f, 12_000L))
    }

    // ---- simulation: burst, flurry, tap, sleigh ----

    @Test
    fun aFinishedSheetThrowsUpSnowThatSettlesAway() {
        val s = sim(snow = null)
        s.burst(400f, 900f, 36)
        assertEquals(36, s.particles.count)
        assertTrue(s.hasMotion)
        var highest = 900f
        s.run(0.4f) { for (i in 0 until s.particles.count) highest = minOf(highest, s.particles.y[i]) }
        assertTrue("it goes up first: $highest", highest < 860f)
        s.run(4f)
        assertEquals(0, s.particles.count)
        assertFalse(s.hasMotion)
    }

    @Test
    fun aBurstIsCapped() {
        val s = sim(snow = null)
        s.burst(400f, 900f, 100_000)
        assertEquals(ThemeEffectsSimulation.MAX_BURST, s.particles.count)
    }

    @Test
    fun aShakeMakesAShortHeavyFlurryThatEnds() {
        val s = sim()
        s.run(5f)
        val before = s.particles.count
        assertEquals(0, before)
        s.flurry(4f)
        var peak = 0
        s.run(4f) { peak = maxOf(peak, s.particles.count) }
        assertTrue("a real squall: $peak", peak > 100)
        assertTrue(peak <= ThemeEffectsSimulation.MAX_PARTICLES)
        s.run(12f)
        assertEquals("all landed or gone", 0, s.particles.count)
    }

    @Test
    fun aTappedBulbFlashesAndTheFlashRunsDownTheString() {
        val s = sim(snow = null)
        s.tapLight(5, 220f, 130f)
        assertTrue(s.hasMotion)
        assertEquals(ThemeEffectsSimulation.TWINKLES_PER_TAP, s.particles.count)
        s.run(0.05f)
        assertTrue(s.bulbBoost(5) > 0.9f)
        assertEquals("the flash hasn't reached bulb 9 yet", 0f, s.bulbBoost(9), 0.0001f)
        s.run(0.4f)
        assertTrue(s.bulbBoost(9) > 0f)
        assertTrue("nearer bulbs glow more", s.bulbBoost(6) > s.bulbBoost(9))
        s.run(5f)
        assertEquals(0f, s.bulbBoost(5), 0.0001f)
        assertFalse("the scene goes still again", s.hasMotion)
    }

    @Test
    fun santaFliesAcrossTheHeaderNowAndThenWithATrail() {
        val s = sim()
        s.configureSleigh(KKCSleighEffect(everySec = 30f))
        var flights = 0
        var wasFlying = false
        var trail = false
        var minX = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        s.run(200f) {
            if (s.sleighActive) {
                minX = minOf(minX, s.sleighX)
                maxX = maxOf(maxX, s.sleighX)
                assertTrue("stays in the header band: ${s.sleighY}", s.sleighY in header.top..header.bottom)
                for (i in 0 until s.particles.count) if (s.particles.kind[i] == EffectsParticles.Kind.TRAIL) trail = true
            }
            if (s.sleighActive && !wasFlying) flights++
            wasFlying = s.sleighActive
        }
        assertTrue("every 30 s or so over 200 s: $flights", flights in 4..10)
        assertTrue("enters and leaves off screen", minX < header.left && maxX > header.right)
        assertTrue(trail)
    }

    @Test
    fun santaWaitsWhileTheSnowRests() {
        val s = sim()
        s.configureSleigh(KKCSleighEffect(everySec = 20f))
        var flew = false
        s.run(300f, falling = false) { if (s.sleighActive) flew = true }
        assertFalse("never flies over a resting screen", flew)
    }

    @Test
    fun noSleighWithoutAHeaderOrWhenTheThemeHasNone() {
        val s = sim()
        s.run(300f) { assertFalse(s.sleighActive) }
        s.configureSleigh(KKCSleighEffect(everySec = 20f))
        var t = 0f
        while (t < 300f) {
            s.step(0.05f, true, bar, "dashboard", header = null)
            assertFalse("landscape has no top header", s.sleighActive)
            t += 0.05f
        }
    }

    @Test
    fun resetClearsTheExtras() {
        val s = sim()
        s.burst(400f, 900f, 20)
        s.flurry(3f)
        s.tapLight(2, 100f, 130f)
        s.reset()
        assertEquals(0, s.particles.count)
        assertEquals(0f, s.bulbBoost(2), 0.0001f)
    }
}
