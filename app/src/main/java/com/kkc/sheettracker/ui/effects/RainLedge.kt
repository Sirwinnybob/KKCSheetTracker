package com.kkc.sheettracker.ui.effects

import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

internal data class RainEdgePoint(
    val x: Float,
    val y: Float,
    val normalX: Float,
    val normalY: Float
)

class RainLedge internal constructor(val key: Any) {
    var left = 0f; internal set
    var top = 0f; internal set
    var right = 0f; internal set
    var bottom = 0f; internal set
    var radius = 0f; internal set
    /** The header's bottom edge: water gathers under it and drips. Nothing lands on it. */
    var eave = false; internal set
    val width get() = right - left
    private val cornerLength get() = radius * QUARTER_TURN
    private val sideLength get() = bottom - top - 2f * radius
    val runoffLength get() = 2f * cornerLength + sideLength

    /**
     * Distance along the runoff path at the bead's horizontal position. Negative distances are
     * still on the flat top. Positive distances follow the top arc from its tangent point.
     */
    internal fun runoffStart(dx: Float, side: Int): Float {
        val inset = if (side < 0) dx else width - dx
        val overhang = radius - inset
        return if (overhang <= 0f || radius == 0f) overhang
        else radius * asin((overhang / radius).coerceAtMost(1f))
    }

    /** Like [runoffAt], with tangent extensions for a drop that overlaps the top or underside. */
    internal fun surfaceAt(side: Int, distance: Float): RainEdgePoint {
        val tangentX = if (side < 0) left + radius else right - radius
        return when {
            distance < 0f -> RainEdgePoint(tangentX + side * distance, top, 0f, -1f)
            distance > runoffLength -> RainEdgePoint(
                tangentX - side * (distance - runoffLength), bottom, 0f, 1f
            )
            else -> runoffAt(side, distance)
        }
    }

    /** Walk from the top tangent, down the side, to the bottom tangent in arc-length dp. */
    internal fun runoffAt(side: Int, distance: Float): RainEdgePoint {
        val edgeX = if (side < 0) left else right
        val along = distance.coerceIn(0f, runoffLength)
        val arc = cornerLength
        val lowerCornerStart = arc + sideLength
        if (radius == 0f || along in arc..lowerCornerStart) {
            return RainEdgePoint(edgeX, top + radius + along - arc, side.toFloat(), 0f)
        }
        val upper = along < arc
        val angle = if (upper) along / radius else QUARTER_TURN + (along - lowerCornerStart) / radius
        val normalX = side * sin(angle)
        val normalY = -cos(angle)
        val centerY = if (upper) top + radius else bottom - radius
        return RainEdgePoint(
            edgeX - side * radius + radius * normalX,
            centerY + radius * normalY,
            normalX,
            normalY
        )
    }

    private companion object {
        val QUARTER_TURN = (PI / 2).toFloat()
    }

    /** Top surface y at [x] (the rounded corners fall away), or null outside the ledge. */
    fun topAt(x: Float): Float? {
        if (x < left || x > right) return null
        val inset = radius - min(x - left, right - x)
        if (inset <= 0f) return top
        return top + radius - sqrt(max(0f, radius * radius - inset * inset))
    }
}
