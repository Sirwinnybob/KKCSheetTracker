package com.kkc.sheettracker.ui.viewer

import com.kkc.sheettracker.data.mixorder.placedCorners
import com.kkc.sheettracker.data.mixservice.XilogPartPlace
import com.kkc.sheettracker.data.mixservice.XilogPoint
import com.kkc.sheettracker.data.mixservice.XilogSheetPart
import com.kkc.sheettracker.data.mixservice.XilogTopView
import com.kkc.sheettracker.data.models.OcrBoxMetadata
import com.kkc.sheettracker.data.models.Part
import com.kkc.sheettracker.data.models.PartOutlineRing
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * [corners] is the placement rectangle (hit test, label, popup anchor). [outline] is the part's true
 * shape when the sidecar has one; only the selection highlight draws it.
 */
internal data class XilogPartArea(
    val number: Int,
    val corners: List<XilogPoint>,
    val outline: List<XilogPoint>? = null,
) {
    val highlight: List<XilogPoint> get() = outline ?: corners
}

internal fun xilogPartAreas(
    view: XilogTopView,
    dimensions: List<Double>?,
    parts: List<Part>,
    partBoxes: Map<String, List<OcrBoxMetadata>>? = null,
    partOutlines: Map<String, List<PartOutlineRing?>?>? = null,
): List<XilogPartArea> {
    if (dimensions?.size != 2) return emptyList()
    val scale = if (view.unit == "mm") 25.4 else 1.0
    val (sheetHeight, sheetLength) = dimensions
    val tolerance = 0.01 * scale
    if (!sheetHeight.isFinite() || !sheetLength.isFinite() ||
        abs(sheetLength * scale - view.width) > tolerance || abs(sheetHeight * scale - view.height) > tolerance) {
        return emptyList()
    }
    // The program origin reflects the Cabinet Vision report's Y coordinate.
    fun toView(x: Double, y: Double): XilogPoint {
        val frontX = (x * scale).toFloat()
        val frontY = (view.height - y * scale).toFloat()
        val back = view.backFace
        return if (back == null) XilogPoint(frontX, frontY) else XilogPoint(frontX + back.shiftX, back.mirrorY - frontY)
    }
    val placed = parts.groupBy { it.number }.values.mapNotNull { matches ->
        val part = matches.singleOrNull()?.takeIf { it.number > 0 && it.width > 0.0 && it.length > 0.0 }
            ?: return@mapNotNull null
        part.placedCorners()?.let { part.number to it }
    }
    val outlines = SidecarOutlineMapper(placed, partBoxes.orEmpty(), partOutlines.orEmpty())
    return placed.mapNotNull { (number, sheetCorners) ->
        val corners = sheetCorners.map { (x, y) -> toView(x, y) }
        if (corners.any { it.x !in -tolerance..view.width + tolerance || it.y !in -tolerance..view.height + tolerance }) {
            return@mapNotNull null
        }
        XilogPartArea(number, corners, outlines.sheetOutline(number)?.map { (x, y) -> toView(x, y) })
    }
}

/** The same areas with the parts an edit moved in their new places. [places] are finishing face coordinates. */
internal fun List<XilogPartArea>.movedTo(places: List<XilogPartPlace>, view: XilogTopView): List<XilogPartArea> {
    if (places.isEmpty()) return this
    val back = view.backFace
    val known = places.associateBy { it.number }
    return mapNotNull { area ->
        val place = known[area.number] ?: return@mapNotNull area
        if (place.gone) return@mapNotNull null
        val ring = place.outline?.map { if (back == null) it else XilogPoint(it.x + back.shiftX, back.mirrorY - it.y) }
            ?: return@mapNotNull area
        val (left, right) = ring.minOf { it.x } to ring.maxOf { it.x }
        val (top, bottom) = ring.minOf { it.y } to ring.maxOf { it.y }
        XilogPartArea(area.number, listOf(XilogPoint(left, top), XilogPoint(right, top), XilogPoint(right, bottom),
            XilogPoint(left, bottom)), ring)
    }
}

/** What the CNC needs to find each part on a program of this size; empty when the sheet data does not fit it. */
internal fun xilogSheetParts(view: XilogTopView, dimensions: List<Double>?, parts: List<Part>): List<XilogSheetPart> {
    val scale = if (view.unit == "mm") 25.4 else 1.0
    return xilogPartAreas(view, dimensions, parts).mapNotNull { area ->
        val part = parts.single { it.number == area.number }
        val corners = part.placedCorners() ?: return@mapNotNull null
        // The program origin reflects the Cabinet Vision report's Y coordinate.
        val height = dimensions!![0]
        XilogSheetPart(area.number, part.name, listOf(
            listOf(corners.minOf { it.first } * scale, (height - corners.maxOf { it.second }) * scale),
            listOf(corners.maxOf { it.first } * scale, (height - corners.minOf { it.second }) * scale)))
    }
}

/**
 * Maps the sidecar's pixel-space outlines (drawn on the sheet diagram image) into Cabinet Vision sheet
 * inches. Each view ring is fitted into its own part's placement rectangle via that part's `partBoxes`
 * entry (the same rectangle in pixels). Axis directions come from all parts in that view, because the
 * back-side view is drawn mirrored; a view whose directions cannot be told keeps the rectangle.
 */
private class SidecarOutlineMapper(
    placed: List<Pair<Int, List<Pair<Double, Double>>>>,
    private val boxes: Map<String, List<OcrBoxMetadata>>,
    private val rings: Map<String, List<PartOutlineRing?>?>,
) {
    private class Bounds(val minX: Double, val minY: Double, val maxX: Double, val maxY: Double) {
        val width get() = maxX - minX
        val height get() = maxY - minY
        val centerX get() = (minX + maxX) / 2
        val centerY get() = (minY + maxY) / 2
    }

    private val footprints = placed.associate { (number, corners) ->
        number to Bounds(corners.minOf { it.first }, corners.minOf { it.second },
            corners.maxOf { it.first }, corners.maxOf { it.second })
    }
    private val directions = (0..1).map { view -> axisDirections(view) }

    fun sheetOutline(number: Int): List<Pair<Double, Double>>? {
        if (rings.isEmpty()) return null
        val footprint = footprints[number] ?: return null
        val key = number.toString()
        for (view in 0..1) {
            val (dirX, dirY) = directions[view] ?: continue
            val box = boxes[key]?.getOrNull(view)?.takeIf { it.right > it.left && it.bottom > it.top } ?: continue
            val ring = rings[key]?.getOrNull(view)?.pixelPolygon() ?: continue
            val boxW = (box.right - box.left).toDouble()
            val boxH = (box.bottom - box.top).toDouble()
            return ring.map { (px, py) ->
                val u = ((px - box.left) / boxW).coerceIn(0.0, 1.0)
                val v = ((py - box.top) / boxH).coerceIn(0.0, 1.0)
                val x = if (dirX > 0) footprint.minX + u * footprint.width else footprint.maxX - u * footprint.width
                val y = if (dirY > 0) footprint.minY + v * footprint.height else footprint.maxY - v * footprint.height
                x to y
            }
        }
        return null
    }

    /** +1/-1 per axis when pixel centres track sheet centres in that view, else null. */
    private fun axisDirections(view: Int): Pair<Int, Int>? {
        val pairs = footprints.mapNotNull { (number, footprint) ->
            val box = boxes[number.toString()]?.getOrNull(view) ?: return@mapNotNull null
            footprint to box
        }
        if (pairs.size < 2) return null
        val dirX = direction(pairs.map { (f, b) -> f.centerX to (b.left + b.right) / 2.0 }) ?: return null
        val dirY = direction(pairs.map { (f, b) -> f.centerY to (b.top + b.bottom) / 2.0 }) ?: return null
        return dirX to dirY
    }

    private fun direction(samples: List<Pair<Double, Double>>): Int? {
        val meanA = samples.sumOf { it.first } / samples.size
        val meanB = samples.sumOf { it.second } / samples.size
        var cov = 0.0
        var varA = 0.0
        var varB = 0.0
        for ((a, b) in samples) {
            cov += (a - meanA) * (b - meanB)
            varA += (a - meanA) * (a - meanA)
            varB += (b - meanB) * (b - meanB)
        }
        if (varA <= 0.0 || varB <= 0.0) return null
        val correlation = cov / sqrt(varA * varB)
        return when {
            correlation >= MIN_CORRELATION -> 1
            correlation <= -MIN_CORRELATION -> -1
            else -> null
        }
    }

    private fun PartOutlineRing.pixelPolygon(): List<Pair<Double, Double>>? {
        val vertices = map { pair ->
            if (pair?.size != 2) return null
            (pair[0]?.toDouble() ?: return null) to (pair[1]?.toDouble() ?: return null)
        }
        val polygon = if (vertices.size > 1 && vertices.first() == vertices.last()) vertices.dropLast(1) else vertices
        return polygon.takeIf { it.size >= 3 }
    }

    private companion object {
        const val MIN_CORRELATION = 0.98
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
