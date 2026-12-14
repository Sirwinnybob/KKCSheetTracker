package com.kkc.sheettracker.data.snowball

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SnowballSplatTest {
    @Test
    fun `same seed gives the same splat on every device`() {
        assertEquals(SnowballSplat.make(20261214L, 800f, 1280f), SnowballSplat.make(20261214L, 800f, 1280f))
        assertNotEquals(SnowballSplat.make(1L, 800f, 1280f), SnowballSplat.make(2L, 800f, 1280f))
    }

    @Test
    fun `matches the approved mockup's numbers`() {
        // The mockup renderer (splat.py, same LCG) puts seed 20261214 on an 800 x 1280 dp screen here.
        val s = SnowballSplat.make(20261214L, 800f, 1280f)
        assertEquals(EXPECTED_CX, s.cx, 0.01f)
        assertEquals(EXPECTED_CY, s.cy, 0.01f)
        assertEquals(240f, s.radius, 0.01f)
        assertEquals(1 + 22 + 40 + 11 * 9, s.blobs.size)
        assertEquals(38, s.spray.size)
    }

    @Test
    fun `the splat lands in the middle of the screen and spray stays on it`() {
        for (seed in 0L until 200L) {
            val s = SnowballSplat.make(seed, 600f, 1000f)
            assertTrue(s.cx in 180f..420f && s.cy in 300f..620f)
            s.spray.forEach { assertTrue(it.x in 0f..600f && it.y in 0f..1000f) }
        }
    }

    @Test
    fun `extra splats of a volley spread out and are smaller`() {
        val first = SnowballSplat.make(5L, 800f, 1280f, 0)
        val second = SnowballSplat.make(5L, 800f, 1280f, 1)
        assertTrue(second.radius < first.radius)
        assertTrue(second.cx < 400f && second.cy < 500f) // top left spot
    }

    companion object {
        // Filled in from splat.py (see the test above).
        const val EXPECTED_CX = 425.1086f
        const val EXPECTED_CY = 582.6341f
    }
}
