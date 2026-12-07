package com.kkc.sheettracker.ui.viewer

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class XilogSurfacePatternTest {
    @Test fun textureGrainFollowsTheLongEdgeOfLandscapeAndPortraitStock() {
        val landscape = sheetSurfaceMapping(96f, 48f, null, null)
        val portrait = sheetSurfaceMapping(48f, 96f, null, null)

        assertFalse(landscape.repeat)
        assertFalse(portrait.repeat)
        assertArrayEquals(floatArrayOf(0f, 48f, 0f, -24f, 0f, 48f, 0f, 0f, 1f), landscape.imageMatrix(2, 2), 0f)
        assertArrayEquals(floatArrayOf(24f, 0f, 0f, 0f, 48f, 0f, 0f, 0f, 1f), portrait.imageMatrix(2, 2), 0f)
    }

    @Test fun rotatingTheGrainRotatesThePhysicalRepeatDimensionsWithIt() {
        val landscape = sheetSurfaceMapping(96f, 48f, 10f, 20f)

        assertTrue(landscape.repeat)
        assertArrayEquals(floatArrayOf(0f, 10f, 0f, -5f, 0f, 48f, 0f, 0f, 1f), landscape.imageMatrix(2, 2), 0f)
    }
}
