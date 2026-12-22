package com.kkc.sheettracker.ui.snowball

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.abs

/** Position in the playable rectangle inset by one ball radius. */
internal data class RetroBounce(val x: Float, val y: Float, val color: Int)

internal fun retroBounce(ms: Long): RetroBounce {
    val t = ms.coerceIn(0, 3420) / 3420f
    // Three horizontal spans and two vertical spans end together in the top right.
    val x = (27 + 663 * t) / 230
    val y = (52 + 728 * t) / 390
    fun reflect(distance: Float) = 1f - abs(distance % 2f - 1f)
    return RetroBounce(reflect(x), reflect(y), minOf(4, x.toInt() + y.toInt()))
}

private val palettes = listOf(
    listOf(Color(0xFF000080), Color(0xFF9696BA), Color(0xFFC0C0C0), Color.White)
) + listOf(326f, 158f, 32f, 188f).map { hue ->
    listOf(.25f, .43f, .65f, .86f).map { Color.hsl(hue, .95f, it) }
}

internal fun DrawScope.drawRetroBounce(ms: Long, scale: Float) {
    val fade = (1f - (ms - 3420) / 165f).coerceIn(0f, 1f)
    if (fade == 0f) return
    val pixel = 6f * scale
    val radius = pixel * 7.5f
    for (trail in 4 downTo 0) {
        val ball = retroBounce(ms - trail * 43)
        val x = radius + ball.x * (size.width - 2 * radius)
        val y = radius + ball.y * (size.height - 2 * radius)
        val alpha = fade * if (trail == 0) 1f else .23f / trail
        val palette = palettes[ball.color]
        for (i in -7..7) for (j in -7..7) {
            val distance = i * i + j * j
            if (distance >= 55) continue
            val shade = when {
                distance > 39 -> 0
                i + j > 3 -> 1
                i + j > 0 -> 2
                else -> 3
            }
            drawRect(
                palette[shade], Offset(x + (i - .5f) * pixel, y + (j - .5f) * pixel),
                Size(pixel + .3f, pixel + .3f), alpha
            )
        }
    }
}
