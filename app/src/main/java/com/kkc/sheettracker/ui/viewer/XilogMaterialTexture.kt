package com.kkc.sheettracker.ui.viewer

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.kkc.sheettracker.data.mixservice.XilogStock
import com.kkc.sheettracker.data.mixservice.XilogStockPalette
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlin.math.roundToInt
import kotlin.math.sqrt

internal suspend fun XilogStock.materialTexture(dark: Boolean): ImageBitmap {
    val palette = palettes[if (dark) 1 else 0]
    val pixels = IntArray(columns * rows)
    val floorRed = mix(channel(palette.board, 16), channel(palette.edge, 16), 0.6f)
    val floorGreen = mix(channel(palette.board, 8), channel(palette.edge, 8), 0.6f)
    val floorBlue = mix(channel(palette.board, 0), channel(palette.edge, 0), 0.6f)
    val unit = thickness / (2 * cellSize * (THROUGH - 1))
    for (row in 0 until rows) {
        currentCoroutineContext().ensureActive()
        for (column in 0 until columns) {
            val depth = sample(column, row)
            val pixel = if (depth == THROUGH) palette.through else {
                val left = sample((column - 1).coerceAtLeast(0), row).exceptThrough(depth)
                val right = sample((column + 1).coerceAtMost(columns - 1), row).exceptThrough(depth)
                val above = sample(column, (row - 1).coerceAtLeast(0)).exceptThrough(depth)
                val below = sample(column, (row + 1).coerceAtMost(rows - 1)).exceptThrough(depth)
                val shade = hillShade((right - left) * unit, (below - above) * unit)
                val tint = if (depth == 0) 0f else 0.25f + 0.75f * sqrt(depth.toFloat() / (THROUGH - 1))
                color(palette, floorRed, floorGreen, floorBlue, tint, shade)
            }
            pixels[row * columns + column] = pixel
        }
    }
    return Bitmap.createBitmap(pixels, columns, rows, Bitmap.Config.ARGB_8888).asImageBitmap()
}

private const val THROUGH = 65535
private const val LIGHT_HORIZONTAL = -0.5416752f
private const val LIGHT_VERTICAL = 0.6427876f
private const val AMBIENT = 0.45f
private const val DIFFUSE = 0.75f

private fun Int.exceptThrough(fallback: Int) = if (this == THROUGH) fallback else this

/** Same upper-left light as the desktop viewer's top-down material layer. */
private fun hillShade(gx: Float, gy: Float): Float {
    val lambert = (gx * LIGHT_HORIZONTAL + gy * LIGHT_HORIZONTAL + LIGHT_VERTICAL) / sqrt(gx * gx + gy * gy + 1)
    return ((AMBIENT + DIFFUSE * lambert.coerceAtLeast(0f)) / (AMBIENT + DIFFUSE * LIGHT_VERTICAL))
        .coerceIn(0.4f, 1.45f)
}

private fun channel(rgb: Int, shift: Int) = (rgb ushr shift) and 0xff

private fun mix(start: Int, end: Int, amount: Float) = (start + (end - start) * amount).roundToInt()

private fun color(palette: XilogStockPalette, red: Int, green: Int, blue: Int, tint: Float, shade: Float): Int {
    fun shaded(shift: Int, target: Int): Int =
        (mix(channel(palette.board, shift), target, tint) * shade).roundToInt().coerceIn(0, 255)
    return (0xff shl 24) or (shaded(16, red) shl 16) or (shaded(8, green) shl 8) or shaded(0, blue)
}
