package com.kkc.sheettracker.ui.snowball

import androidx.compose.ui.geometry.Offset
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

class SnowMotionTest {
    private val step = .001f

    private fun speed(at: Float, f: (Float) -> Float) = (f(at + step) - f(at - step)) / (2 * step)

    @Test
    fun windUpsOnlyEverGetFaster() {
        for (travel in listOf(::gathered, ::charged)) {
            var last = 0f
            for (i in 1..380) {
                val v = speed(i * .01f, travel)
                assertTrue("slowed down at ${i * .01f}s", v >= last - .02f)
                last = v
            }
            assertEquals(1f, last, .02f)
        }
    }

    @Test
    fun launchersSettleAndRecoilComesBack() {
        assertEquals(0f, settle(0f), 0f)
        assertEquals(1f, settle(1f), 0f)
        assertTrue((0..100).maxOf { settle(it / 100f) } in 1.02f..1.12f)
        assertEquals(0f, kick(0f), 0f)
        assertEquals(1f, kick(.06f), 1e-4f)
        assertTrue(kick(.38f) < .05f)
    }

    @Test
    fun springsAndWheelsCarryOnAtTheSpeedTheyHad() {
        assertEquals(6.9f, whip(step, 6.9f, 15f, 5f) / step, .1f)
        assertTrue(abs(whip(1f, 6.9f, 15f, 5f)) < .01f)
        assertEquals(14.3f, coast(step, 14.3f, 5f) / step, .1f)
        val turns = (0..100).map { coast(it / 100f, 14.3f, 5f) }
        assertEquals(turns.sorted(), turns)
    }

    @Test
    fun theMoonSwingsItsSnowballOnceRoundAndStraightAtTheViewer() {
        val fires = SnowScene.Moon.releaseMs / 1000f
        val far = 300f
        for (x in -110..110 step 10) for (y in -110..110 step 10) {
            val target = Offset(x.toFloat(), y.toFloat())
            val sling = MoonSling(target)
            fun across(t: Float) = (sling.spot(t + step).at - sling.spot(t).at) / step
            fun closing(t: Float) = (sling.spot(t + step).z - sling.spot(t).z) / step
            val end = sling.spot(3.8f)
            assertEquals(0f, (end.at - target).getDistance(), .1f)
            assertEquals(far, sling.radius(3.8f, end.scale), 5f)
            // Once round: across the front, then behind the moon, always picking up speed.
            assertTrue(sling.angle(MoonSling.ARRIVES) in -6.28f..-4.7f)
            assertTrue(sling.spot(1.6f).z > 0f)
            assertTrue(sling.spot(fires - .15f).z < 0f)
            var last = 0f
            for (i in 55..323) {
                val v = (sling.angle(i * .01f + step) - sling.angle(i * .01f)) / step
                assertTrue("slowed at ${i * .01f}s", v >= last - .05f)
                last = v
            }
            // It stops circling without a kink: the same way and speed, both across and closer.
            assertEquals(0f, (across(fires + step) - across(fires - 2 * step)).getDistance(), 40f)
            assertEquals(closing(fires - 2 * step), closing(fires + step), 25f)
            // Then only ever closer.
            for (i in 0 until 559)
                assertTrue(sling.spot(fires + (i + 1) * step).scale > sling.spot(fires + i * step).scale)
        }
    }

    @Test
    fun theSnowmansArmDoesNotJerkAtAnyPose() {
        for (key in listOf(1.26f, 1.72f, 2.05f, 2.55f, 2.88f, 3.01f, 3.15f, 3.26f, 3.4f, 3.55f)) {
            val at = pose(key)
            val before = pose(key - step)
            val after = pose(key + step)
            for (i in 1 until at.size) {
                val arriving = (at[i] - before[i]) / step
                val leaving = (after[i] - at[i]) / step
                assertEquals("channel $i at ${key}s", arriving, leaving, 25f)
            }
        }
    }
}
