package com.kkc.sheettracker.ui.effects

import com.kkc.sheettracker.ui.theme.KKCCountdownEffect
import com.kkc.sheettracker.ui.theme.KKCCountdownStyle
import com.kkc.sheettracker.ui.theme.KKCSkyStarsEffect
import com.kkc.sheettracker.ui.theme.KKCSnowCapsEffect
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Silent Night's caps, stars, icicles, guiding star and "nights until Christmas" wording. */
class NightSkyTest {

    @Test
    fun countdownInNightsUntilChristmas() {
        val c = KKCCountdownEffect(style = KKCCountdownStyle.NIGHTS)
        assertEquals("11 nights until Christmas", christmasCountdownLabel(LocalDate.of(2026, 12, 14), c))
        assertEquals("1 night until Christmas", christmasCountdownLabel(LocalDate.of(2026, 12, 24), c))
        assertEquals("Merry Christmas!", christmasCountdownLabel(LocalDate.of(2026, 12, 25), c))
        assertNull(christmasCountdownLabel(LocalDate.of(2026, 12, 26), c))
        for (day in 1..31) {
            val label = christmasCountdownLabel(LocalDate.of(2026, 12, day), c) ?: continue
            assertTrue(label, label.contains("Christmas"))
            assertFalse(label, label.lowercase().contains("holiday"))
        }
    }

    @Test
    fun capsBuildOnlyWhileSnowFallsAndClearOnReset() {
        val night = NightSky()
        val caps = KKCSnowCapsEffect(maxDp = 7f, fillSec = 10f)
        repeat(100) { night.step(0.05f, falling = true, snowing = true, caps = caps) } // 5 s
        assertEquals(0.5f, night.capFill, 0.01f)
        repeat(100) { night.step(0.05f, falling = false, snowing = true, caps = caps) } // resting
        assertEquals(0.5f, night.capFill, 0.01f)
        repeat(400) { night.step(0.05f, falling = true, snowing = true, caps = caps) }
        assertEquals(1f, night.capFill, 0f)
        night.reset()
        assertEquals(0f, night.capFill, 0f)
        // A huge frame gap (a stall) can't fill the caps in one go.
        night.step(30f, falling = true, snowing = true, caps = caps)
        assertTrue(night.capFill <= 0.011f)
    }

    @Test
    fun capsShowFullWithoutSnowAndNotAtAllWithoutCaps() {
        val night = NightSky()
        night.step(0.016f, falling = true, snowing = false, caps = KKCSnowCapsEffect())
        assertEquals(1f, night.capFill, 0f)
        night.step(0.016f, falling = true, snowing = true, caps = null)
        assertEquals(0f, night.capFill, 0f)
    }

    @Test
    fun aCapSpansTheCardAndRisesNoHigherThanAsked() {
        for (key in listOf(1, 42, 9999)) {
            for (width in listOf(120f, 368f, 768f)) {
                val cap = NightSky.capShape(key, width, heightDp = 7f)
                assertTrue(cap.segmentCount >= 4)
                var minX = cap.start[0]
                var maxX = cap.start[0]
                var i = 0
                while (i < cap.quads.size) {
                    minX = minOf(minX, cap.quads[i + 2]); maxX = maxOf(maxX, cap.quads[i + 2])
                    // Ends of segments never dip more than 10 dp over the card's face.
                    assertTrue(cap.quads[i + 3] <= 10f)
                    i += 4
                }
                assertTrue("starts near the left corner", minX <= 7f)
                assertTrue("reaches the right corner", maxX >= width - 6f)
                assertTrue("never wider than the card plus the rounded end", maxX <= width + 2f)
                assertTrue("drift rises above the edge", cap.topDp < 0f)
                assertTrue("but no higher than 8/8 of its height plus a bit", cap.topDp >= -7f * 1.1f)
            }
        }
        // The same card always gets the same drift; another card a different one.
        assertArrayEquals(NightSky.capShape(5, 300f, 7f).quads, NightSky.capShape(5, 300f, 7f).quads, 0f)
        assertFalse(NightSky.capShape(5, 300f, 7f).quads.contentEquals(NightSky.capShape(6, 300f, 7f).quads))
        // Shorter caps rise less.
        assertTrue(NightSky.capShape(5, 300f, 2f).topDp > NightSky.capShape(5, 300f, 7f).topDp)
    }

    @Test
    fun iciclesRunTheWholeEdgeAndStayInTheirLengths() {
        val ice = NightSky.icicles(800f, 14f)
        assertTrue(ice.size % 3 == 0)
        val count = ice.size / 3
        assertTrue("about one every 13 dp: $count", count in 40..115)
        var lastX = -1f
        for (k in 0 until count) {
            val x = ice[k * 3]; val w = ice[k * 3 + 1]; val len = ice[k * 3 + 2]
            assertTrue(x > lastX); lastX = x
            assertTrue(x + w <= 800f + 0.001f)
            assertTrue(len in 14f * 0.3f..14f)
        }
        assertTrue(lastX > 770f)
        assertArrayEquals(ice, NightSky.icicles(800f, 14f), 0f)
        assertEquals(0, NightSky.icicles(0f, 14f).size)
    }

    @Test
    fun starsScaleWithTheScreenAndStayInTheSky() {
        assertEquals(70, NightSky.starCount(70, 800f, 1280f))
        assertEquals(70, NightSky.starCount(70, 1280f, 800f))
        assertEquals(35, NightSky.starCount(70, 800f, 640f))
        assertEquals(150, NightSky.starCount(150, 4000f, 4000f))
        assertEquals(0, NightSky.starCount(0, 800f, 1280f))

        val night = NightSky()
        night.configureStars(KKCSkyStarsEffect(count = 70), 1600f, 2560f, topPx = 124f, density = 2f)
        assertEquals(70, night.starX.size)
        for (i in night.starX.indices) {
            assertTrue(night.starX[i] in 0f..1600f)
            assertTrue(night.starY[i] in 124f..2560f * NightSky.STAR_FIELD_BOTTOM)
            assertTrue(night.starRate[i] in 1..3)
        }
        val firstX = night.starX
        night.configureStars(KKCSkyStarsEffect(count = 70), 1600f, 2560f, topPx = 124f, density = 2f)
        assertTrue("unchanged settings keep the same stars", firstX === night.starX)
        night.configureStars(null, 1600f, 2560f, topPx = 124f, density = 2f)
        assertEquals(0, night.starX.size)
    }

    @Test
    fun starsTwinkleWithinTheirRangeAndTheGuidingStarBarelyDims() {
        var t = 0f
        var low = 1f
        var high = 0f
        while (t < NightSky.TWINKLE_LOOP_SEC) {
            val k = NightSky.starBrightness(t, 0.3f, 2)
            low = minOf(low, k); high = maxOf(high, k)
            val g = NightSky.guidingBrightness(t)
            assertTrue(g in 0.75f..1f)
            assertTrue(kotlin.math.abs(NightSky.guidingSwayDegrees(t)) <= 8f)
            t += 0.05f
        }
        assertTrue(low < 0.1f && low >= NightSky.STAR_LOW)
        assertTrue(high > 0.95f && high <= 1f)
    }
}
