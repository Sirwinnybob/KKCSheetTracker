package com.kkc.sheettracker.ui.viewer

import android.graphics.Paint as AndroidPaint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.kkc.sheettracker.data.mixservice.XilogTopView
import kotlin.math.roundToInt

internal fun DrawScope.drawXilogStock(
    frame: XilogViewport,
    view: XilogTopView,
    surfacePaint: AndroidPaint?,
    material: XilogStockImage?,
    detail: XilogStockImage?,
    panelColor: Color,
    layerPaint: Paint,
) {
    val panel = frame.panelOnScreen
    val visible = panel.intersect(Rect(Offset.Zero, size))
    if (visible.isEmpty) return
    val hasMask = material?.cutouts != null || detail?.cutouts != null

    clipRect(panel.left, panel.top, panel.right, panel.bottom) {
        drawIntoCanvas { canvas ->
            // Punch only the sheet layer so a through-cut reveals the canvas underneath it.
            if (hasMask) canvas.saveLayer(visible, layerPaint)
            try {
                if (surfacePaint != null) {
                    withTransform({
                        translate(panel.left, panel.top)
                        scale(frame.scale, frame.scale, Offset.Zero)
                    }) {
                        canvas.nativeCanvas.drawRect(0f, 0f, view.width, view.height, surfacePaint)
                    }
                } else if (material == null) {
                    drawRect(panelColor, panel.topLeft, panel.size)
                }
                if (material != null) {
                    drawStockPass(frame, material, detail, mask = false)
                    if (hasMask) drawStockPass(frame, material, detail, mask = true)
                }
            } finally {
                if (hasMask) canvas.restore()
            }
        }
    }
}

private fun DrawScope.drawStockPass(
    frame: XilogViewport,
    base: XilogStockImage,
    detail: XilogStockImage?,
    mask: Boolean,
) {
    fun bounds(layer: XilogStockImage): Rect {
        val stock = layer.stock
        return frame.cropOnScreen(
            stock.origin.x, stock.origin.y, stock.columns * stock.cellSize, stock.rows * stock.cellSize,
        )
    }
    fun draw(layer: XilogStockImage, rect: Rect, quality: FilterQuality) {
        val bitmap = (if (mask) layer.cutouts else layer.image) ?: return
        val left = rect.left.roundToInt()
        val top = rect.top.roundToInt()
        drawImage(
            bitmap, dstOffset = IntOffset(left, top),
            dstSize = IntSize((rect.right.roundToInt() - left).coerceAtLeast(1), (rect.bottom.roundToInt() - top).coerceAtLeast(1)),
            filterQuality = quality, blendMode = if (mask) BlendMode.DstOut else BlendMode.SrcOver,
        )
    }
    val baseBounds = bounds(base)
    if (detail == null) {
        draw(base, baseBounds, FilterQuality.Low)
    } else {
        val rect = bounds(detail)
        clipRect(rect.left.roundToInt().toFloat(), rect.top.roundToInt().toFloat(),
            rect.right.roundToInt().toFloat(), rect.bottom.roundToInt().toFloat(),
            clipOp = ClipOp.Difference) { draw(base, baseBounds, FilterQuality.Low) }
        draw(detail, rect, FilterQuality.None)
    }
}
