package com.kkc.sheettracker.ui.viewer

import com.kkc.sheettracker.data.mixservice.XilogBackFace
import com.kkc.sheettracker.data.mixservice.XilogTopView
import com.kkc.sheettracker.data.models.OcrBoxMetadata
import com.kkc.sheettracker.data.models.Part
import com.kkc.sheettracker.data.models.SheetPlacement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** Geometry from job 743 "TEST - 1_2 Baltic Birch" sheet 1 (S2M sidecar, 2550 px diagram). */
class XilogPartOutlineTest {
    private val view = XilogTopView(96f, 48f, "in", emptyList(), 0)
    private val parts = listOf(
        Part(number = 1, width = 3.9882, length = 21.0, sheetPlacement = SheetPlacement(0.25, 47.75, 270.0)),
        Part(number = 17, width = 9.4882, length = 17.375, sheetPlacement = SheetPlacement(75.0808, 47.75, 270.0)),
        Part(number = 26, width = 9.5, length = 17.375, sheetPlacement = SheetPlacement(76.9557, 24.6928, 270.0)),
    )
    private val boxes = mapOf(
        "1" to listOf(OcrBoxMetadata(15, 895, 289, 947), OcrBoxMetadata(1289, 327, 1563, 379)),
        "17" to listOf(OcrBoxMetadata(992, 823, 1219, 947), OcrBoxMetadata(2266, 327, 2493, 451)),
        "26" to listOf(OcrBoxMetadata(1016, 522, 1243, 646), OcrBoxMetadata(2290, 628, 2517, 752)),
    )
    // Drawer back with two slide notches; the back view is drawn mirrored top-to-bottom.
    private val front17 = ring(1019 to 823, 1185 to 823, 1185 to 830, 1206 to 830, 1206 to 823, 1212 to 823,
        1212 to 947, 992 to 947, 992 to 823, 998 to 823, 998 to 830, 1019 to 830, 1019 to 823)
    private val back17 = ring(2293 to 451, 2459 to 451, 2459 to 444, 2480 to 444, 2480 to 451, 2486 to 451,
        2486 to 327, 2266 to 327, 2266 to 451, 2272 to 451, 2272 to 444, 2293 to 444, 2293 to 451)

    private fun ring(vararg points: Pair<Int, Int>) = points.map { (x, y) -> listOf<Int?>(x, y) }

    @Test fun notchedPartHighlightsItsOutlineInsideThePlacementRectangle() {
        val area = xilogPartAreas(view, listOf(48.0, 96.0), parts, boxes, mapOf("17" to listOf(front17, back17)))
            .single { it.number == 17 }
        assertNotNull(area.outline)
        val outline = area.outline!!
        assertEquals(12, outline.size)
        // Notch floors sit 7 px (~0.27") into the part from its machine-top edge (sheet y 38.26).
        val notchFloor = 48f - (38.2618f + 7f / 124f * 9.4882f).toFloat()
        assertEquals(notchFloor, outline[2].y, 0.01f)
        assertEquals(48f - 38.2618f, outline[0].y, 0.01f)
        // The outline stays within the rectangle that hit testing uses.
        val minX = area.corners.minOf { it.x }
        val maxX = area.corners.maxOf { it.x }
        outline.forEach { assertEquals(true, it.x in minX - 0.001f..maxX + 0.001f) }
        assertEquals(minX, outline.minOf { it.x }, 0.001f)
        assertEquals(4, area.corners.size)
    }

    @Test fun mirroredBackViewMapsToTheSameSheetShape() {
        val fromFront = xilogPartAreas(view, listOf(48.0, 96.0), parts, boxes, mapOf("17" to listOf(front17)))
            .single { it.number == 17 }.outline!!
        val fromBack = xilogPartAreas(view, listOf(48.0, 96.0), parts, boxes, mapOf("17" to listOf(null, back17)))
            .single { it.number == 17 }.outline!!
        fromFront.zip(fromBack).forEach { (a, b) ->
            assertEquals(a.x, b.x, 0.01f)
            assertEquals(a.y, b.y, 0.01f)
        }
    }

    @Test fun backFaceProgramMirrorsTheOutlineLikeTheRectangle() {
        val back = view.copy(backFace = XilogBackFace(0.25f, 47.75f))
        val front = xilogPartAreas(view, listOf(48.0, 96.0), parts, boxes, mapOf("17" to listOf(front17)))
            .single { it.number == 17 }.outline!!
        val mirrored = xilogPartAreas(back, listOf(48.0, 96.0), parts, boxes, mapOf("17" to listOf(front17)))
            .single { it.number == 17 }.outline!!
        front.zip(mirrored).forEach { (a, b) ->
            assertEquals(a.x + 0.25f, b.x, 0.001f)
            assertEquals(47.75f - a.y, b.y, 0.001f)
        }
    }

    @Test fun withoutOutlinesOrUnresolvableViewsTheRectangleIsKept() {
        assertNull(xilogPartAreas(view, listOf(48.0, 96.0), parts, boxes, null).single { it.number == 17 }.outline)
        // One part alone cannot tell which way the diagram's axes run.
        val single = xilogPartAreas(view, listOf(48.0, 96.0), parts.filter { it.number == 17 }, boxes,
            mapOf("17" to listOf(front17))).single()
        assertNull(single.outline)
        assertEquals(single.corners, single.highlight)
    }
}
