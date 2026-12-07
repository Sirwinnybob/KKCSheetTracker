package com.kkc.sheettracker.ui.viewer

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.kkc.sheettracker.data.cvjob.CvMaterialTexture
import com.kkc.sheettracker.data.mixservice.XilogStock
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

internal class XilogSurfaceMapping(
    private val acrossSpan: Float,
    private val alongSpan: Float,
    val repeat: Boolean,
    private val acrossOrigin: Float? = null,
) {
    fun imageMatrix(width: Int, height: Int): FloatArray {
        val acrossScale = acrossSpan / width
        val alongScale = alongSpan / height
        return if (acrossOrigin != null) {
            floatArrayOf(0f, alongScale, 0f, -acrossScale, 0f, acrossOrigin, 0f, 0f, 1f)
        } else {
            floatArrayOf(acrossScale, 0f, 0f, 0f, alongScale, 0f, 0f, 0f, 1f)
        }
    }
}

/** Match the door renderer's convention of image Y along the grain, here along the sheet's long edge. */
internal fun sheetSurfaceMapping(
    sheetWidth: Float,
    sheetHeight: Float,
    repeatAcross: Float?,
    repeatAlong: Float?,
): XilogSurfaceMapping {
    val landscape = sheetWidth > sheetHeight
    val repeat = repeatAcross != null && repeatAlong != null
    return XilogSurfaceMapping(
        acrossSpan = if (repeat) repeatAcross else minOf(sheetWidth, sheetHeight),
        alongSpan = if (repeat) repeatAlong else maxOf(sheetWidth, sheetHeight),
        repeat = repeat,
        acrossOrigin = sheetHeight.takeIf { landscape },
    )
}

internal class XilogSurfaceImage(private val bitmap: Bitmap, private val texture: CvMaterialTexture) {
    val cutFloor = xilogContrastingCutFloor(meanTextureLuminance(bitmap))

    fun paint(sheetWidth: Float, sheetHeight: Float, unit: String): Paint {
        val unitsPerInch = if (unit == "mm") 25.4f else 1f
        val mapping = sheetSurfaceMapping(
            sheetWidth, sheetHeight,
            texture.worldWidthInches?.takeIf { texture.tile }?.toFloat()?.times(unitsPerInch),
            texture.worldHeightInches?.takeIf { texture.tile }?.toFloat()?.times(unitsPerInch),
        )
        val mode = if (mapping.repeat) Shader.TileMode.REPEAT else Shader.TileMode.CLAMP
        val shader = BitmapShader(bitmap, mode, mode)
        shader.setLocalMatrix(Matrix().apply { setValues(mapping.imageMatrix(bitmap.width, bitmap.height)) })
        return Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { this.shader = shader }
    }
}

private fun meanTextureLuminance(bitmap: Bitmap): Float {
    val samples = 12
    var total = 0f
    for (row in 0 until samples) {
        for (column in 0 until samples) {
            val x = (column * 2 + 1) * bitmap.width / (samples * 2)
            val y = (row * 2 + 1) * bitmap.height / (samples * 2)
            total += xilogLuminance(bitmap.getPixel(x, y))
        }
    }
    return total / (samples * samples)
}

internal fun xilogLuminance(rgb: Int): Float {
    fun linear(shift: Int): Float {
        val value = channel(rgb, shift) / 255f
        return if (value <= .04045f) value / 12.92f else ((value + .055f) / 1.055f).pow(2.4f)
    }
    return .2126f * linear(16) + .7152f * linear(8) + .0722f * linear(0)
}

internal fun xilogContrastingCutFloor(surfaceLuminance: Float): Int {
    val darkPlywood = 0x51341e
    val lightPlywood = 0xe4c694
    fun contrast(color: Int): Float {
        val luminance = xilogLuminance(color)
        return (maxOf(surfaceLuminance, luminance) + .05f) / (minOf(surfaceLuminance, luminance) + .05f)
    }
    return if (contrast(darkPlywood) >= contrast(lightPlywood)) darkPlywood else lightPlywood
}

internal data class XilogStockImage(val stock: XilogStock, val image: ImageBitmap, val cutouts: ImageBitmap?)

internal suspend fun XilogStock.materialTexture(dark: Boolean): ImageBitmap =
    bitmap(materialPixels(dark, cutFloor = null, revealCanvas = false).colors)

internal suspend fun XilogStock.materialLayer(dark: Boolean, cutFloor: Int?): XilogStockImage {
    val pixels = materialPixels(dark, cutFloor, revealCanvas = true)
    return XilogStockImage(this, bitmap(pixels.colors), pixels.cutouts?.let { bitmap(it) })
}

private fun XilogStock.bitmap(pixels: IntArray): ImageBitmap =
    Bitmap.createBitmap(pixels, columns, rows, Bitmap.Config.ARGB_8888).asImageBitmap()

internal data class XilogMaterialPixels(val colors: IntArray, val cutouts: IntArray?)

internal suspend fun XilogStock.materialPixels(
    dark: Boolean,
    cutFloor: Int?,
    revealCanvas: Boolean,
): XilogMaterialPixels {
    val palette = palettes[if (dark) 1 else 0]
    val pixels = IntArray(columns * rows)
    var cutouts: IntArray? = null
    val floorRed = mix(channel(palette.board, 16), channel(palette.edge, 16), 0.6f)
    val floorGreen = mix(channel(palette.board, 8), channel(palette.edge, 8), 0.6f)
    val floorBlue = mix(channel(palette.board, 0), channel(palette.edge, 0), 0.6f)
    val unit = thickness / (2 * cellSize * (THROUGH - 1))
    for (row in 0 until rows) {
        currentCoroutineContext().ensureActive()
        for (column in 0 until columns) {
            val index = row * columns + column
            val depth = sample(column, row)
            if (depth == THROUGH) {
                if (revealCanvas && cutFloor != null) {
                    val mask = cutouts ?: IntArray(pixels.size).also { cutouts = it }
                    mask[index] = -1
                } else if (!revealCanvas) {
                    pixels[index] = palette.through
                }
                continue
            }
            if (depth == 0 && cutFloor != null) continue
            pixels[index] = run {
                val left = sample((column - 1).coerceAtLeast(0), row).exceptThrough(depth)
                val right = sample((column + 1).coerceAtMost(columns - 1), row).exceptThrough(depth)
                val above = sample(column, (row - 1).coerceAtLeast(0)).exceptThrough(depth)
                val below = sample(column, (row + 1).coerceAtMost(rows - 1)).exceptThrough(depth)
                val shade = hillShade((right - left) * unit, (below - above) * unit)
                if (cutFloor != null) {
                    xilogMachiningOverlay(cutFloor, isCut = true, shade = shade)
                } else {
                    val tint = if (depth == 0) 0f else 0.25f + 0.75f * sqrt(depth.toFloat() / (THROUGH - 1))
                    color(palette.board, floorRed, floorGreen, floorBlue, tint, shade)
                }
            }
        }
    }
    return XilogMaterialPixels(pixels, cutouts)
}

/** Veneer shows outside the tool sweep. Every machined pixel exposes opaque plywood. */
internal fun xilogMachiningOverlay(floor: Int, isCut: Boolean, shade: Float): Int {
    if (!isCut) return 0
    fun component(shift: Int) = (channel(floor, shift) * shade).roundToInt().coerceIn(0, 255)
    return (0xff shl 24) or
        (component(16) shl 16) or (component(8) shl 8) or component(0)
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

private fun color(face: Int, red: Int, green: Int, blue: Int, tint: Float, shade: Float): Int {
    fun shaded(shift: Int, target: Int): Int =
        (mix(channel(face, shift), target, tint) * shade).roundToInt().coerceIn(0, 255)
    return (0xff shl 24) or (shaded(16, red) shl 16) or (shaded(8, green) shl 8) or shaded(0, blue)
}
