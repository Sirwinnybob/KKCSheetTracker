package com.kkc.sheettracker.ui.doorpreview

import com.kkc.sheettracker.data.cvjob.*
import org.junit.Assert.*
import org.junit.Test

/**
 * Real job 680 doors the exporter now places from their door style's Build XML (CVData Door.Build):
 * cab 19 (53764) and cab 12 (53757) tall ends with one mid rail between two unequal panels, and cab 25
 * (53787), a vertical split with unequal panels. Before, these carried the check
 * "Multi-panel layout unavailable" and drew as an outline.
 */
class DoorUnequalPanelsTest {
    private fun door(id: String): DoorPreviewData {
        val text = requireNotNull(javaClass.classLoader?.getResource("cvjob/job_data_680_unequal_panels.json")).readText()
        return (parseCvJobDoorPreviews(text) as CvJobDoorPreviews.Loaded).doors.single { it.doorId == id }
    }
    private fun DoorDrawing.rects(role: DoorShapeRole) = shapes.filterIsInstance<DoorShape.Rect>()
        .filter { it.role == role }.map { it.rect }

    @Test fun cab19DrawsItsMidRailWhereCvPutsIt() {
        val d = buildDoorDrawing(door("53764").geometry)
        assertTrue(d.notes.toString(), d.notes.isEmpty())
        assertTrue(d.warnings.toString(), d.warnings.isEmpty())
        val panels = d.rects(DoorShapeRole.PANEL).sortedBy { it.y }
        assertEquals(2, panels.size)
        assertEquals(2.5625, panels[0].y, 0.00001)
        assertEquals(59.625, panels[0].height, 0.00001)
        assertEquals(66.3125, panels[1].y, 0.00001)
        assertEquals(33.375, panels[1].height, 0.00001)
        // CV's object tree: DMR spans 62.1875..66.3125.
        val mid = d.rects(DoorShapeRole.RAIL).single { it.height == 4.125 }
        assertEquals(62.1875, mid.y, 0.00001)
    }

    @Test fun cab12DrawsItsMidRailFromItsOwnStyle() {
        val d = buildDoorDrawing(door("53757").geometry)
        assertTrue(d.warnings.toString(), d.warnings.isEmpty())
        val mid = d.rects(DoorShapeRole.RAIL).single { it.height == 4.25 }
        assertEquals(82.0, mid.y, 0.00001)
        val panels = d.rects(DoorShapeRole.PANEL).sortedBy { it.y }
        assertEquals(75.9375, panels[0].height, 0.00001)
        assertEquals(16.9375, panels[1].height, 0.00001)
    }

    @Test fun cab25DrawsThreeUnequalPanelsAndTwoMidStiles() {
        val d = buildDoorDrawing(door("53787").geometry)
        assertTrue(d.warnings.toString(), d.warnings.isEmpty())
        assertEquals(3, d.rects(DoorShapeRole.PANEL).size)
        val panels = d.rects(DoorShapeRole.PANEL).sortedBy { it.x }
        assertEquals(27.6958, panels[0].width, 0.00001)
        assertEquals(27.6521, panels[1].width, 0.00001)
        assertEquals(27.6521, panels[2].width, 0.00001)
        assertEquals(4, d.rects(DoorShapeRole.STILE).size)
    }
}
