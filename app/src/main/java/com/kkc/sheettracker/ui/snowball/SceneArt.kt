package com.kkc.sheettracker.ui.snowball

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.PathParser
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.*

internal const val TURN = 6.2831853f
internal val frost = Color(0xFFefffff)
internal val amber = Color(0xFFffcc54)
internal val ink = Color(0xFF281632)
internal val panels =
    listOf(Color(0xFFff9966), Color(0xFFcc99cc), Color(0xFF9999ff), Color(0xFFffcc66))

internal fun unit(x: Float) = x.coerceIn(0f, 1f)

internal fun smooth(x: Float) = unit(x).let { it * it * (3 - 2 * it) }

private val samples = FloatArray(320) { (abs(sin(it * 434.7 + 9) * 3177) % 1).toFloat() }

internal fun noise(i: Int) = samples[i.mod(samples.size)]

internal fun polar(angle: Float, r: Float) = Offset(cos(angle) * r, sin(angle) * r)

// Only literal outlines are cached. Animated geometry is computed in the current DrawScope.
// Both are safe to use while a waiting snowball rehearses off the main thread (ScenePictures.kt).
private val outlines = ConcurrentHashMap<String, Path>()
private val letterings =
    ThreadLocal.withInitial { Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD } }

/**
 * Local coordinates match the 320 by 480 design, with the origin at the launcher. [pictures] holds
 * the parts already drawn once; without it everything is drawn live.
 */
internal class SceneArt(val scope: DrawScope, val t: Float, val pictures: ScenePictures? = null) {
    val charge = unit((t - 1.32f) / 2.1f)
    val gather = smooth((t - 1f) / 2.15f)
    val canvas
        get() = scope.drawContext.canvas

    inline fun at(
        x: Float = 0f,
        y: Float = 0f,
        angle: Float = 0f,
        sx: Float = 1f,
        sy: Float = sx,
        block: () -> Unit,
    ) {
        canvas.save()
        canvas.translate(x, y)
        if (angle != 0f) canvas.rotate(angle * 360f / TURN)
        if (sx != 1f || sy != 1f) canvas.scale(sx, sy)
        block()
        canvas.restore()
    }

    fun dot(x: Float, y: Float, r: Float, color: Color) = scope.drawCircle(color, r, Offset(x, y))

    fun oval(x: Float, y: Float, w: Float, h: Float, color: Color) =
        scope.drawOval(color, Offset(x - w, y - h), Size(2 * w, 2 * h))

    fun oval(x: Float, y: Float, w: Float, h: Float, fill: Brush) =
        scope.drawOval(fill, Offset(x - w, y - h), Size(2 * w, 2 * h))

    fun box(x: Float, y: Float, w: Float, h: Float, color: Color, r: Float = 0f) =
        scope.drawRoundRect(color, Offset(x, y), Size(w, h), CornerRadius(r))

    fun line(x: Float, y: Float, x2: Float, y2: Float, color: Color, width: Float = 2f) =
        scope.drawLine(color, Offset(x, y), Offset(x2, y2), width, StrokeCap.Round)

    fun ring(r: Float, start: Float, sweep: Float, color: Color, width: Float) =
        scope.drawArc(
            color,
            start * 360f / TURN,
            sweep * 360f / TURN,
            false,
            Offset(-r, -r),
            Size(r * 2, r * 2),
            style = Stroke(width),
        )

    fun glow(x: Float, y: Float, r: Float, color: Color) {
        if (r > 0f)
            scope.drawCircle(
                Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), Offset(x, y), r),
                r,
                Offset(x, y),
            )
    }

    fun gradient(
        top: Float,
        bottom: Float,
        first: Color,
        second: Color,
        third: Color? = null,
        fourth: Color? = null,
    ) = Brush.verticalGradient(listOfNotNull(first, second, third, fourth), top, bottom)

    fun path(data: String, color: Color) = scope.drawPath(outline(data), color)

    fun path(data: String, brush: Brush) = scope.drawPath(outline(data), brush)

    private fun outline(data: String) =
        outlines.getOrPut(data) { PathParser().parsePathString(data).toPath() }

    fun star(x: Float, y: Float, radius: Float, color: Color) =
        at(x, y, sx = radius) {
            path("M0 -1L.21 -.2L.8 0L.21 .2L0 1L-.21 .2L-.8 0L-.21 -.2Z", color)
        }

    fun text(value: String, x: Float, y: Float, size: Float, color: Color) {
        val lettering = letterings.get()!!
        lettering.textSize = size
        lettering.color = color.toArgb()
        canvas.nativeCanvas.drawText(value, x, y, lettering)
    }

    fun snow(x: Float, y: Float, radius: Float, angle: Float = 0f) {
        if (radius > 10f && pictures != null) pictures.drawBall(this, x, y, radius, angle)
        else if (radius > 10f) scope.drawBigSnowballBody(Offset(x, y), radius, angle * 360f / TURN)
        else dot(x, y, radius, frost)
    }
}
