package com.kkc.sheettracker.ui.viewer

import androidx.compose.ui.geometry.Offset
import com.kkc.sheettracker.data.models.OcrBoxMetadata
import com.kkc.sheettracker.data.models.PageMetadata
import com.kkc.sheettracker.data.models.PartOutlineRing
import kotlin.math.abs
import kotlin.math.sqrt

/** Tap radius around a printed part-number label, in source-image pixels at zoom 1. */
internal const val SIDECAR_LABEL_HIT_RADIUS_PX = 90f

/** Label-sized boxes around each part's printed number, from the sidecar's `ocrBoxes`. */
internal fun PageMetadata?.toSidecarDiagramBounds(): Map<Int, List<OcrBoxMetadata>> {
    val ocrBoxes = this?.ocrBoxes.orEmpty()
    if (ocrBoxes.isEmpty()) return emptyMap()
    return ocrBoxes.mapNotNull { (numText, boxes) ->
        val num = numText.toIntOrNull() ?: return@mapNotNull null
        num to boxes.take(2)
    }.toMap()
}

internal data class DiagramPartOutline(
    val bounds: OcrBoxMetadata,
    val polygon: List<Offset> = emptyList()
) {
    val area: Double = if (polygon.isEmpty()) {
        (bounds.right.toDouble() - bounds.left) * (bounds.bottom.toDouble() - bounds.top)
    } else {
        var previous = polygon.last()
        var twiceArea = 0.0
        for (vertex in polygon) {
            twiceArea += previous.x.toDouble() * vertex.y - vertex.x.toDouble() * previous.y
            previous = vertex
        }
        abs(twiceArea) / 2
    }

    fun contains(x: Float, y: Float): Boolean {
        if (!bounds.contains(x, y)) return false
        if (polygon.isEmpty()) return true
        var inside = false
        var start = polygon.last()
        for (end in polygon) {
            val dx = end.x.toDouble() - start.x
            val dy = end.y.toDouble() - start.y
            val fromX = x.toDouble() - start.x
            val fromY = y.toDouble() - start.y
            if (dx * fromY == dy * fromX &&
                x >= minOf(start.x, end.x) && x <= maxOf(start.x, end.x) &&
                y >= minOf(start.y, end.y) && y <= maxOf(start.y, end.y)
            ) return true
            if ((start.y > y) != (end.y > y) && fromX < dx * fromY / dy) inside = !inside
            start = end
        }
        return inside
    }
}

private fun PartOutlineRing.toDiagramOutline(): DiagramPartOutline? {
    val vertices = map { pair ->
        if (pair?.size != 2) return null
        Offset(pair[0]?.toFloat() ?: return null, pair[1]?.toFloat() ?: return null)
    }
    val polygon = if (vertices.isNotEmpty() && vertices.first() == vertices.last()) vertices.dropLast(1) else vertices
    if (polygon.size < 3) return null
    val bounds = OcrBoxMetadata(
        left = polygon.minOf { it.x }.toInt(),
        top = polygon.minOf { it.y }.toInt(),
        right = polygon.maxOf { it.x }.toInt(),
        bottom = polygon.maxOf { it.y }.toInt()
    )
    return DiagramPartOutline(bounds, polygon).takeIf { it.area > 0 }
}

/** Each view uses its true outline when available, otherwise its placement rectangle. */
internal fun PageMetadata?.toSidecarPartOutlines(): Map<Int, List<DiagramPartOutline>> {
    val partBoxes = this?.partBoxes.orEmpty()
    val partOutlines = this?.partOutlines.orEmpty()
    return (partBoxes.keys + partOutlines.keys).mapNotNull { numText ->
        val num = numText.toIntOrNull() ?: return@mapNotNull null
        val boxes = partBoxes[numText].orEmpty()
        val polygons = partOutlines[numText].orEmpty().take(2).map { it?.toDiagramOutline() }
        val outlines = if (polygons.any { it != null }) {
            (0 until maxOf(boxes.size, polygons.size).coerceAtMost(2)).mapNotNull { view ->
                polygons.getOrNull(view) ?: boxes.getOrNull(view)?.toDiagramOutline()
            }
        } else {
            boxes.asSequence().mapNotNull { it.toDiagramOutline() }.take(2).toList()
        }
        if (outlines.isEmpty()) null else num to outlines
    }.toMap()
}

private fun OcrBoxMetadata.toDiagramOutline(): DiagramPartOutline? =
    if (right > left && bottom > top) DiagramPartOutline(this) else null

/** True when a list row at [itemOffset] with [itemSize] sits entirely inside the viewport. */
internal fun isListItemFullyVisible(itemOffset: Int, itemSize: Int, viewportStart: Int, viewportEnd: Int): Boolean =
    itemOffset >= viewportStart && itemOffset + itemSize <= viewportEnd

internal fun OcrBoxMetadata.contains(x: Float, y: Float): Boolean =
    x >= left && x <= right && y >= top && y <= bottom

/**
 * Part under a tap at ([x], [y]) in source-image pixels. A tap inside a part outline selects that
 * part (the smallest outline wins where outlines overlap); otherwise the nearest label centre within
 * [SIDECAR_LABEL_HIT_RADIUS_PX] / [zoom] wins, which is the only path for sidecars without outlines.
 */
internal fun hitSidecarPart(
    x: Float,
    y: Float,
    outlines: Map<Int, List<DiagramPartOutline>>,
    labels: Map<Int, List<OcrBoxMetadata>>,
    zoom: Float
): Int? {
    var outlinePart: Int? = null
    var outlineArea = Double.POSITIVE_INFINITY
    for ((num, regions) in outlines) {
        for (region in regions) {
            if (region.area < outlineArea && region.contains(x, y)) {
                outlineArea = region.area
                outlinePart = num
            }
        }
    }
    if (outlinePart != null) return outlinePart

    var bestPart: Int? = null
    var bestDist = Float.MAX_VALUE
    val maxDist = SIDECAR_LABEL_HIT_RADIUS_PX / zoom
    for ((num, boxes) in labels) {
        for (box in boxes) {
            val cx = (box.left + box.right) / 2f
            val cy = (box.top + box.bottom) / 2f
            // Label snapping must not select a cutout in a view with an actual outline.
            if (outlines[num].orEmpty().any { it.polygon.isNotEmpty() && it.bounds.contains(cx, cy) }) continue
            val dist = sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy))
            if (dist < bestDist && dist < maxDist) {
                bestDist = dist
                bestPart = num
            }
        }
    }
    return bestPart
}
