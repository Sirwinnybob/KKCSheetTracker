package com.kkc.sheettracker.ui.snowball

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SnowballIconsTest {
    @Test
    fun retroArtIsAFullSquareOfKnownPixels() {
        assertEquals(14, RETRO_ART.size)
        RETRO_ART.forEachIndexed { j, row ->
            assertEquals("row $j", 14, row.length)
            row.forEachIndexed { i, ch ->
                if (ch == '.') assertNull(retroPixel(ch, i, j)) else assertNotNull("'$ch' at $i,$j", retroPixel(ch, i, j))
            }
        }
    }

    @Test
    fun seamCurveStartsAndEndsOnItsPoints() {
        val p0 = Offset(0f, 0f); val p1 = Offset(1f, 2f); val p2 = Offset(3f, 2f); val p3 = Offset(4f, 0f)
        assertEquals(p0, cubicPoint(p0, p1, p2, p3, 0f))
        assertEquals(p3, cubicPoint(p0, p1, p2, p3, 1f))
        // Symmetric curve: the middle sits halfway across with a flat tangent.
        assertEquals(2f, cubicPoint(p0, p1, p2, p3, 0.5f).x, 1e-4f)
        assertEquals(0f, cubicTangent(p0, p1, p2, p3, 0.5f).y, 1e-4f)
    }
}
