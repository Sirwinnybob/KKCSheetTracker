package com.kkc.sheettracker.ui.viewer

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.IntSize
import com.kkc.sheettracker.data.mixservice.XilogPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class XilogViewportTest {
    @Test fun partNumberKeepsItsInsetAndScalesWithPanAndZoom() {
        val part = XilogPartArea(12, listOf(XilogPoint(12f, 14f), XilogPoint(25f, 14f),
            XilogPoint(25f, 20f), XilogPoint(12f, 20f)))
        val fit = XilogViewport(100f, 50f, IntSize(1000, 700), 1f, Offset.Zero, 0f)
        val zoomed = XilogViewport(100f, 50f, IntSize(1000, 700), 2f, Offset(90f, -60f), 0f)

        val fittedLabel = requireNotNull(fit.partNumberBoundsOnScreen(part, Size(20f, 20f), 2f))
        val zoomedLabel = requireNotNull(zoomed.partNumberBoundsOnScreen(part, Size(20f, 20f), 2f))
        assertEquals(122f, fittedLabel.left, .0001f)
        assertEquals(298f, fittedLabel.bottom, .0001f)
        assertEquals(-166f, zoomedLabel.left, .0001f)
        assertEquals(186f, zoomedLabel.bottom, .0001f)
        assertEquals(fittedLabel.height * 2, zoomedLabel.height, .0001f)
    }

    @Test fun uprightPartNumberFitsInsideAnAngledNarrowPart() {
        val part = XilogPartArea(7, listOf(XilogPoint(10f, 10f), XilogPoint(12f, 12f),
            XilogPoint(11f, 13f), XilogPoint(9f, 11f)))
        val fit = XilogViewport(100f, 50f, IntSize(1000, 700), 1f, Offset.Zero, 0f)

        val label = requireNotNull(fit.partNumberBoundsOnScreen(part, Size(20f, 20f), 0f))
        assertEquals(105f, label.center.x, .0001f)
        assertEquals(215f, label.center.y, .0001f)
        assertEquals(10f, label.width, .0001f)
        assertEquals(7, hitXilogPart(listOf(part), fit.panelPoint(label.center)))
    }

    @Test fun popupAnchorFollowsRotatedPartWhenPanningAndZooming() {
        val part = XilogPartArea(7, listOf(XilogPoint(12f, 16f), XilogPoint(14f, 14f),
            XilogPoint(17f, 17f), XilogPoint(15f, 19f)))
        val view = XilogViewport(100f, 50f, IntSize(1000, 700), 2f, Offset(90f, -60f), 0f)
        val bounds = view.partBoundsOnScreen(part)
        assertEquals(-170f, bounds.left, .0001f)
        assertEquals(70f, bounds.top, .0001f)
        assertEquals(-70f, bounds.right, .0001f)
        assertEquals(170f, bounds.bottom, .0001f)
    }

    @Test fun detailUsesVisiblePanelAreaAfterOffCenterZoomAndPan() {
        val view = XilogViewport(100f, 50f, IntSize(1000, 700), 2f, Offset(90f, -60f), 0f)
        assertEquals(Rect(-410f, -210f, 1590f, 790f), view.panelOnScreen)
        val window = requireNotNull(view.detailWindow(.1f))
        assertEquals(20.5f, window.left, .0001f)
        assertEquals(10.5f, window.top, .0001f)
        assertEquals(70.5f, window.right, .0001f)
        assertEquals(45.5f, window.bottom, .0001f)
        assertEquals(.05f, window.cellSize, .0001f)
        val tile = view.cropOnScreen(window.left, window.top, 50f, 35f)
        assertEquals(0f, tile.left, .0001f)
        assertEquals(0f, tile.top, .0001f)
        assertEquals(1000f, tile.right, .0001f)
        assertEquals(700f, tile.bottom, .0001f)
    }

    @Test fun detailUsesReturnedOriginAndCellExtentWithoutStretchingAtPanelEdge() {
        val view = XilogViewport(100f, 50f, IntSize(1000, 700), 2f, Offset(400f, 0f), 0f)
        assertEquals(Rect(-100f, -150f, 1900f, 850f), view.panelOnScreen)
        val tile = view.cropOnScreen(0f, 10f, 20f, 20f)
        assertEquals(-100f, tile.left, .0001f)
        assertEquals(50f, tile.top, .0001f)
        assertEquals(300f, tile.right, .0001f)
        assertEquals(450f, tile.bottom, .0001f)
        assertNull(view.detailWindow(.04f))
        assertNull(XilogViewport(100f, 50f, IntSize.Zero, 2f, Offset.Zero, 0f).detailWindow(.1f))
    }
}
