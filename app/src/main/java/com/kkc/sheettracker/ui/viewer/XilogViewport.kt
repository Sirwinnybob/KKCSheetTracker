package com.kkc.sheettracker.ui.viewer

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.IntSize
import com.kkc.sheettracker.data.mixservice.XilogMaterialWindow
import com.kkc.sheettracker.data.mixservice.XilogPoint
import com.kkc.sheettracker.ui.components.UnitRect
import com.kkc.sheettracker.ui.components.resolveContinuousCropOverlayBounds
import com.kkc.sheettracker.ui.components.visiblePageFraction
import kotlin.math.abs

/** The same fitted sheet frame feeds the draw, touch hit test, and detail crop. */
internal class XilogViewport(
    private val width: Float,
    private val height: Float,
    private val viewport: IntSize,
    private val zoom: Float,
    pan: Offset,
    margin: Float,
) {
    val scale = (minOf((viewport.width - margin * 2) / width, (viewport.height - margin * 2) / height)
        .coerceAtLeast(0f)) * zoom
    private val center = Offset(viewport.width / 2f, viewport.height / 2f) + pan
    val panelOnScreen = Rect(center - Offset(width, height) * (scale / 2f), Size(width * scale, height * scale))

    fun panelPoint(point: Offset): XilogPoint {
        val inPanel = (point - panelOnScreen.topLeft) / scale
        return XilogPoint(inPanel.x, inPanel.y)
    }

    fun partBoundsOnScreen(part: XilogPartArea): Rect {
        val left = part.corners.minOf { it.x }
        val top = part.corners.minOf { it.y }
        return cropOnScreen(left, top, part.corners.maxOf { it.x } - left, part.corners.maxOf { it.y } - top)
    }

    fun partNumberBoundsOnScreen(part: XilogPartArea, label: Size, inset: Float): Rect? {
        val (first, second, third) = part.corners
        val across = Offset(second.x - first.x, second.y - first.y) * scale
        val down = Offset(third.x - second.x, third.y - second.y) * scale
        val screenInset = inset * zoom

        fun scaleForEdge(edge: Offset): Float {
            val length = edge.getDistance()
            if (length <= 2 * screenInset) return 0f
            // An upright label consumes space along both axes of an angled part.
            val projectedLabel = (abs(edge.x) * label.width + abs(edge.y) * label.height) / length
            return (length - 2 * screenInset) / projectedLabel
        }

        val labelScale = minOf(zoom, scaleForEdge(across), scaleForEdge(down))
        if (labelScale <= 0f) return null
        val size = label * labelScale
        val bounds = partBoundsOnScreen(part)
        val topLeft = if (minOf(abs(across.x), abs(across.y)) < .01f) {
            Offset(bounds.left + screenInset, bounds.bottom - screenInset - size.height)
        } else {
            bounds.center - Offset(size.width / 2, size.height / 2)
        }
        return Rect(topLeft, size)
    }

    fun cropOnScreen(left: Float, top: Float, width: Float, height: Float): Rect {
        val panel = panelOnScreen
        val bounds = resolveContinuousCropOverlayBounds(
            panel.left, panel.top, panel.right, panel.bottom,
            UnitRect(left / this.width, top / this.height, (left + width) / this.width, (top + height) / this.height),
        )
        return Rect(Offset(bounds.leftPx, bounds.topPx), Size(bounds.widthPx, bounds.heightPx))
    }

    fun detailWindow(baseCellSize: Float): XilogMaterialWindow? {
        if (scale <= 0f) return null
        val cellSize = 1f / scale
        if (cellSize * 1.5f >= baseCellSize) return null
        val panel = panelOnScreen
        val visible = visiblePageFraction(panel.left, panel.top, panel.right, panel.bottom,
            viewport.width.toFloat(), viewport.height.toFloat()) ?: return null
        return XilogMaterialWindow(visible.left * width, visible.top * height,
            visible.right * width, visible.bottom * height, cellSize)
    }
}
