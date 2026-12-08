package com.kkc.sheettracker.ui.viewer

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.kkc.sheettracker.data.mixservice.XilogTopView

/**
 * A copy of [panel] (the machined material of [view]'s panel, whole panel edge to edge) with the program's
 * machining lines drawn over it, the same lines the interactive top view shows. [lineWidth] is in bitmap pixels.
 */
internal fun withXilogToolpaths(
    panel: Bitmap,
    view: XilogTopView,
    dark: Boolean,
    lineWidth: Float = 2.2f,
): Bitmap {
    val output = panel.copy(Bitmap.Config.ARGB_8888, true) ?: return panel
    val scaleX = output.width / view.width
    val scaleY = output.height / view.height
    val paths = TopViewPaths(
        view.geometry, dark,
        cut = if (dark) Color.White else Color.Black,
        bore = if (dark) Color(0xFF8AB4FF) else Color(0xFF0B57D0),
        showThroughBoreFill = false,
    )
    CanvasDrawScope().draw(
        Density(1f), LayoutDirection.Ltr, Canvas(output.asImageBitmap()), Size(output.width.toFloat(), output.height.toFloat()),
    ) {
        withTransform({ scale(scaleX, scaleY, Offset.Zero) }) {
            paths.fills.forEach { (color, path) -> drawPath(path, color) }
            val stroke = Stroke(width = lineWidth / minOf(scaleX, scaleY))
            paths.strokes.forEach { (color, path) -> drawPath(path, color, style = stroke) }
        }
        paths.centers.forEach { (point, color) ->
            drawCircle(color, radius = lineWidth * .7f, center = Offset(point.x * scaleX, point.y * scaleY))
        }
    }
    return output
}
