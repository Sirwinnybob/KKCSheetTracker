package com.kkc.sheettracker.ui.doorpreview

import com.kkc.sheettracker.data.cvjob.CvJobDoorPreviews
import com.kkc.sheettracker.data.cvjob.DoorPoint
import com.kkc.sheettracker.data.cvjob.DoorPreviewData
import com.kkc.sheettracker.data.cvjob.parseCvJobDoorPreviews
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Job 698 door 53723 (Skinny Shaker): 15.125 x 6.375, 1" mitered frame, 0.375 panel insets. */
class DoorMiterDrawingTest {
    private fun door(joint: String?): DoorPreviewData {
        val jointField = joint?.let { ",\"joint\":\"$it\"" }.orEmpty()
        val previews = parseCvJobDoorPreviews("""
            {"schemaVersion":2,
             "doors":[{"id":"53723","style":"Skinny Shaker","grain":false}],
             "parts":[
               {"id":"488705","width":"1.0313","length":"6.4375","material":"3/4 White Oak Rift"},
               {"id":"488706","width":"1.0313","length":"6.4375","material":"3/4 White Oak Rift"},
               {"id":"488707","width":"1.0313","length":"15.125","material":"3/4 White Oak Rift"},
               {"id":"488708","width":"1.0313","length":"15.125","material":"3/4 White Oak Rift"},
               {"id":"488709","width":"13.875","length":"5.125","material":"1/4 2s White Oak Rift"}],
             "doorGeometry":[{"doorId":"53723","construction":"fivePiece","width":"15.125","height":"6.375",
               "frame":{"leftStile":"1","rightStile":"1","topRail":"1","bottomRail":"1","tenon":"0",
                        "stileLengthAllowance":"0.0625","material":"3/4 White Oak Rift"$jointField},
               "panel":{"kind":"flat","insetX":"0.375","insetY":"0.375",
                        "opening":{"x":"1","y":"1","width":"13.125","height":"4.375"}},
               "hinges":{"side":"none","code":"N","count":0},
               "components":[
                 {"part":"488705","role":"leftStile"},{"part":"488706","role":"rightStile"},
                 {"part":"488707","role":"topRail"},{"part":"488708","role":"bottomRail"},
                 {"part":"488709","role":"panel"}],
               "checks":[]}]}
        """.trimIndent()) as CvJobDoorPreviews.Loaded
        return previews.doors.single()
    }

    private fun DoorDrawing.polys(role: DoorShapeRole) =
        shapes.filterIsInstance<DoorShape.Poly>().filter { it.role == role }.map { it.points }

    private fun p(x: Double, y: Double) = DoorPoint(x, y)

    @Test
    fun publishedMiterJointIsParsed() {
        assertTrue(door("miter").geometry.frame!!.mitered)
        assertFalse(door("stilesThrough").geometry.frame!!.mitered)
        assertFalse(door(null).geometry.frame!!.mitered)
    }

    @Test
    fun miteredFrameDrawsFullLengthMembersMeetingOnTheDiagonal() {
        val d = buildDoorDrawing(door("miter"))
        assertEquals(
            listOf(
                listOf(p(0.0, 0.0), p(1.0, 1.0), p(1.0, 5.375), p(0.0, 6.375)),
                listOf(p(15.125, 6.375), p(14.125, 5.375), p(14.125, 1.0), p(15.125, 0.0))
            ),
            d.polys(DoorShapeRole.STILE)
        )
        assertEquals(
            listOf(
                listOf(p(1.0, 5.375), p(14.125, 5.375), p(15.125, 6.375), p(0.0, 6.375)),
                listOf(p(0.0, 0.0), p(15.125, 0.0), p(14.125, 1.0), p(1.0, 1.0))
            ),
            d.polys(DoorShapeRole.RAIL)
        )
        val rects = d.shapes.filterIsInstance<DoorShape.Rect>()
        assertTrue(rects.none { it.role == DoorShapeRole.STILE || it.role == DoorShapeRole.RAIL })
        assertTrue("mitered corners have no tenons", rects.none { it.role == DoorShapeRole.TENON })
        assertEquals(1, rects.count { it.role == DoorShapeRole.PANEL })
        assertEquals(1, rects.count { it.role == DoorShapeRole.HIDDEN_PANEL_EDGE })
        assertTrue(d.warnings.isEmpty())
        assertEquals(DoorShapeRole.OUTLINE, (d.shapes.last() as DoorShape.Rect).role)
    }

    @Test
    fun rectangularDoorWithoutMiterKeepsStilesThroughDrawing() {
        val d = buildDoorDrawing(door("stilesThrough"))
        assertTrue(d.polys(DoorShapeRole.STILE).isEmpty())
        assertEquals(2, d.shapes.filterIsInstance<DoorShape.Rect>().count { it.role == DoorShapeRole.RAIL })
    }

    @Test
    fun miteredMembersAreTappableAndQuoteTheirLongPointSize() {
        val data = door("miter")
        val drawing = buildDoorDrawing(data)
        val regions = buildDoorPartRegions(data, drawing)
        assertEquals(
            listOf("leftStile", "rightStile", "topRail", "bottomRail", "panel").sorted(),
            regions.map { it.part.role }.sorted()
        )
        val topRail = regions.single { it.part.role == "topRail" }
        assertEquals(
            listOf("Cut size 1.0313 × 15.125 in", "Final size 1 × 15.125 in", "Mitered at both ends (long point)"),
            doorPartSizeLines(topRail)
        )
        val leftStile = regions.single { it.part.role == "leftStile" }
        assertEquals("Final size 1 × 6.375 in", doorPartSizeLines(leftStile)[1])
        // The frame members carry their own material, not the panel's.
        val railIndex = drawing.shapes.indexOfFirst { it is DoorShape.Poly && it.role == DoorShapeRole.RAIL }
        assertEquals("3/4 White Oak Rift", drawing.surfaceMaterials[railIndex]?.name)
    }
}
