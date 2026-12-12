package com.kkc.sheettracker.ui.effects

import kotlin.math.hypot

/**
 * Where the string lights' wire and bulbs sit under the header. Shared by the drawing and by
 * tap-to-twinkle so a tap finds exactly the bulb that's drawn. Pure Kotlin, unit-tested.
 */
object StringLightsLayout {
    const val BULBS_PER_SWAG = 3f
    const val SAG_DP = 10f
    const val BULB_W_DP = 6.5f
    const val BULB_H_DP = 10f
    const val CAP_DP = 3f
    /** How far from a bulb's center a tap still counts, so the small bulbs are easy to hit. */
    const val TAP_SLOP_DP = 22f

    /** The wire's y at [x]: hanging in swags of [BULBS_PER_SWAG] bulbs from the header's bottom edge. */
    fun wireY(x: Float, header: EffectsRect, spacingPx: Float, density: Float): Float {
        val swag = spacingPx * BULBS_PER_SWAG
        val y0 = header.bottom - 1f * density
        val u = (((x - header.left) % swag) + swag) % swag / swag
        return y0 + SAG_DP * density * 4f * u * (1f - u)
    }

    fun bulbCount(header: EffectsRect, spacingPx: Float): Int {
        if (spacingPx <= 0f || header.width <= 0f) return 0
        var n = 0
        var x = header.left + spacingPx / 2f
        while (x < header.right) {
            n++
            x += spacingPx
        }
        return n
    }

    fun bulbX(index: Int, header: EffectsRect, spacingPx: Float): Float = header.left + spacingPx / 2f + index * spacingPx

    /** The center of bulb [index]'s glass. */
    fun bulbCenterY(index: Int, header: EffectsRect, spacingPx: Float, density: Float): Float =
        wireY(bulbX(index, header, spacingPx), header, spacingPx, density) + (CAP_DP + BULB_H_DP / 2f) * density

    /** The bulb a tap at ([x], [y]) lands on, or -1. */
    fun bulbAt(x: Float, y: Float, header: EffectsRect, spacingPx: Float, density: Float): Int {
        val n = bulbCount(header, spacingPx)
        if (n == 0) return -1
        val nearest = ((x - header.left - spacingPx / 2f) / spacingPx).let { kotlin.math.round(it).toInt() }.coerceIn(0, n - 1)
        val dx = x - bulbX(nearest, header, spacingPx)
        val dy = y - bulbCenterY(nearest, header, spacingPx, density)
        return if (hypot(dx, dy) <= TAP_SLOP_DP * density) nearest else -1
    }
}
