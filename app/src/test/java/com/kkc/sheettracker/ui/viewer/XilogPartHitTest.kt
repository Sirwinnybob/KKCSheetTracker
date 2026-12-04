package com.kkc.sheettracker.ui.viewer

import com.kkc.sheettracker.data.mixservice.XilogPoint
import com.kkc.sheettracker.data.mixservice.XilogBackFace
import com.kkc.sheettracker.data.mixservice.XilogTopView
import com.kkc.sheettracker.data.models.Part
import com.kkc.sheettracker.data.models.SheetPlacement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class XilogPartHitTest {
    @Test fun firstFaceUsesTrimOffsetAndReflectsFinishingSide() {
        val front = XilogTopView(10f, 8f, "in", emptyList(), 0)
        val back = front.copy(backFace = XilogBackFace(0.25f, 7.75f))
        val part = Part(number = 11, width = 2.0, length = 1.0, sheetPlacement = SheetPlacement(3.0, 1.0))
        val bounds = xilogPartAreas(back, listOf(8.0, 10.0), listOf(part))
        assertEquals(11, hitXilogPart(bounds, XilogPoint(4f, 1f)))
        assertNull(hitXilogPart(bounds, XilogPoint(4f, 6.5f)))
    }

    @Test fun rotatedCvPlacementMapsToMachineYAndMillimeters() {
        val view = XilogTopView(254f, 203.2f, "mm", emptyList(), 0)
        val part = Part(number = 7, width = 2.0, length = 3.0, sheetPlacement = SheetPlacement(5.0, 1.0, 90.0))
        val areas = xilogPartAreas(view, listOf(8.0, 10.0), listOf(part))
        assertEquals(7, hitXilogPart(areas, XilogPoint(76.2f, 152.4f)))
        assertNull(hitXilogPart(areas, XilogPoint(76.2f, 50.8f)))
        assertTrue(xilogPartAreas(view, listOf(10.0, 8.0), listOf(part)).isEmpty())
    }

    @Test fun cutoutTapUsesPolygonAndRefusesDuplicateMatches() {
        val view = XilogTopView(10f, 8f, "in", emptyList(), 0)
        val part = Part(number = 8, width = 2.0, length = 2.0, sheetPlacement = SheetPlacement(4.0, 2.0, 45.0))
        val point = XilogPoint(4f, 5f)
        val areas = xilogPartAreas(view, listOf(8.0, 10.0), listOf(part))
        assertEquals(8, hitXilogPart(areas, point))
        assertNull(hitXilogPart(areas, XilogPoint(2.65f, 5.95f)))
        val duplicate = xilogPartAreas(view, listOf(8.0, 10.0), listOf(part, part.copy(number = 9)))
        assertNull(hitXilogPart(duplicate, point))
    }
}
