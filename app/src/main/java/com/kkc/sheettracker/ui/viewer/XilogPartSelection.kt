package com.kkc.sheettracker.ui.viewer

import com.kkc.sheettracker.data.mixorder.placedCorners
import com.kkc.sheettracker.data.mixservice.XilogPoint
import com.kkc.sheettracker.data.mixservice.XilogTopView
import com.kkc.sheettracker.data.models.Part
import kotlin.math.abs

internal data class XilogPartArea(val number: Int, val corners: List<XilogPoint>)

internal fun xilogPartAreas(view: XilogTopView, dimensions: List<Double>?, parts: List<Part>): List<XilogPartArea> {
    if (dimensions?.size != 2) return emptyList()
    val scale = if (view.unit == "mm") 25.4 else 1.0
    val (sheetHeight, sheetLength) = dimensions
    val tolerance = 0.01 * scale
    if (!sheetHeight.isFinite() || !sheetLength.isFinite() ||
        abs(sheetLength * scale - view.width) > tolerance || abs(sheetHeight * scale - view.height) > tolerance) {
        return emptyList()
    }
    return parts.groupBy { it.number }.values.mapNotNull { matches ->
        val part = matches.singleOrNull()?.takeIf { it.number > 0 && it.width > 0.0 && it.length > 0.0 }
            ?: return@mapNotNull null
        // The program origin reflects the Cabinet Vision report's Y coordinate.
        val corners = part.placedCorners()?.map { (x, y) ->
            val frontX = (x * scale).toFloat()
            val frontY = (view.height - y * scale).toFloat()
            val back = view.backFace
            if (back == null) XilogPoint(frontX, frontY)
            else XilogPoint(frontX + back.shiftX, back.mirrorY - frontY)
        } ?: return@mapNotNull null
        if (corners.any { it.x !in -tolerance..view.width + tolerance || it.y !in -tolerance..view.height + tolerance }) {
            return@mapNotNull null
        }
        XilogPartArea(part.number, corners)
    }
}

internal fun hitXilogPart(areas: List<XilogPartArea>, point: XilogPoint): Int? =
    areas.filter { area ->
        // The finishing face and back face have opposite winding.
        val sides = area.corners.indices.map { index ->
            val first = area.corners[index]
            val next = area.corners[(index + 1) % area.corners.size]
            (next.x - first.x) * (point.y - first.y) - (next.y - first.y) * (point.x - first.x)
        }
        sides.all { it <= 0f } || sides.all { it >= 0f }
    }.singleOrNull()?.number
