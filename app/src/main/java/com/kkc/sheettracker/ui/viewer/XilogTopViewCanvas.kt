package com.kkc.sheettracker.ui.viewer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.IntOffset
import com.kkc.sheettracker.data.mixservice.XilogMaterialWindow
import com.kkc.sheettracker.data.mixservice.XilogPoint
import com.kkc.sheettracker.data.mixservice.XilogShape
import com.kkc.sheettracker.data.mixservice.XilogStock
import com.kkc.sheettracker.data.mixservice.XilogTopView
import com.kkc.sheettracker.data.models.Part
import com.kkc.sheettracker.ui.theme.LocalKKCIsDarkTheme
import com.kkc.sheettracker.ui.theme.LocalKKCStatusColors
import com.kkc.sheettracker.ui.components.CONTINUOUS_MAX_ZOOM
import com.kkc.sheettracker.ui.components.CONTINUOUS_MIN_ZOOM
import com.kkc.sheettracker.ui.components.computeFlingStep
import com.kkc.sheettracker.ui.components.computeZoomPan
import com.kkc.sheettracker.ui.components.maxCrossAxisPan
import com.kkc.sheettracker.ui.components.pdfGestureFrame
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal data class XilogStockImage(val stock: XilogStock, val image: ImageBitmap)

@Composable
internal fun XilogTopViewCanvas(
    view: XilogTopView,
    program: String,
    fit: Int,
    texture: ImageBitmap?,
    detail: XilogStockImage?,
    showPaths: Boolean,
    parts: List<XilogPartArea>,
    selectedPart: Part?,
    onPartTap: ((Int) -> Unit)?,
    onDetail: (XilogMaterialWindow?) -> Unit,
) {
    var zoom by remember(program, fit) { mutableFloatStateOf(1f) }
    var pan by remember(program, fit) { mutableStateOf(Offset.Zero) }
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    val partTap by rememberUpdatedState(onPartTap)
    val partInfoHazeState = remember { HazeState() }
    val detailRequest by rememberUpdatedState(onDetail)
    val margin = with(LocalDensity.current) { 16.dp.toPx() }
    fun frame() = XilogViewport(view.width, view.height, viewport, zoom, pan, margin)
    val gestureScope = rememberCoroutineScope()
    var fling by remember { mutableStateOf<Job?>(null) }
    var interacting by remember(program, fit) { mutableStateOf(false) }
    fun clamp(offset: Offset, scale: Float): Offset {
        val x = maxCrossAxisPan(viewport.width.toFloat(), scale)
        val y = maxCrossAxisPan(viewport.height.toFloat(), scale)
        return Offset(offset.x.coerceIn(-x, x), offset.y.coerceIn(-y, y))
    }
    LaunchedEffect(program, fit, viewport) {
        fling?.cancel()
        interacting = false
        pan = clamp(pan, zoom)
    }
    LaunchedEffect(program, viewport, zoom, pan, texture, interacting) {
        if (texture == null || zoom <= 1f) {
            detailRequest(null)
        } else if (!interacting) {
            delay(180)
            detailRequest(view.stock?.let { frame().detailWindow(it.cellSize) })
        }
    }
    val dark = LocalKKCIsDarkTheme.current
    val outline = MaterialTheme.colorScheme.outline
    val panel = MaterialTheme.colorScheme.surface
    val fallbackCut = MaterialTheme.colorScheme.onSurface
    val fallbackBore = MaterialTheme.colorScheme.primary
    val textMeasurer = rememberTextMeasurer()
    val partNumbers = remember(parts, textMeasurer) {
        val style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold)
        parts.map { it to textMeasurer.measure(it.number.toString(), style, softWrap = false) }
    }
    val numberInk = if (dark) Color.White else Color.Black
    val numberHalo = if (dark) Color.Black else Color.White
    val drawing = remember(view.geometry, dark, fallbackCut, fallbackBore) {
        TopViewPaths(view.geometry, dark, fallbackCut, fallbackBore)
    }
    val selectedArea = remember(parts, selectedPart?.number) {
        parts.firstOrNull { it.number == selectedPart?.number }
    }
    val selection = remember(selectedArea) {
        selectedArea?.let { part ->
            Path().apply {
                moveTo(part.corners.first().x, part.corners.first().y)
                part.corners.drop(1).forEach { lineTo(it.x, it.y) }
                close()
            }
        }
    }
    val status = LocalKKCStatusColors.current
    Box(Modifier.fillMaxSize().clipToBounds().onSizeChanged { viewport = it }) {
        Canvas(
            Modifier.fillMaxSize()
                .hazeSource(partInfoHazeState)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .semantics {
                    contentDescription = if (texture != null) "Machined material top view" else "Top view of CNC toolpaths"
                    if (detail != null) stateDescription = "High-resolution material detail"
                }
                .pointerInput(program, view.width, view.height, parts, fit) {
                    awaitEachGesture {
                        val first = awaitFirstDown(requireUnconsumed = false)
                        fling?.cancel()
                        val tracker = VelocityTracker()
                        tracker.addPosition(first.uptimeMillis, first.position)
                        var multiTouch = false
                        var movement = 0f
                        interacting = true
                        try {
                            do {
                                val event = awaitPointerEvent()
                                val (factor, shift, centroid) = event.pdfGestureFrame()
                                movement += abs(shift.x) + abs(shift.y)
                                if (event.changes.size > 1) multiTouch = true
                                event.changes.firstOrNull { it.id == first.id && it.pressed }
                                    ?.let { tracker.addPosition(it.uptimeMillis, it.position) }
                                val next = computeZoomPan(zoom, pan.x, pan.y, factor, shift, centroid, size.width, size.height,
                                    CONTINUOUS_MIN_ZOOM, CONTINUOUS_MAX_ZOOM)
                                zoom = next.zoom
                                pan = clamp(Offset(next.panX, next.panY), zoom)
                                event.changes.forEach { it.consume() }
                            } while (event.changes.any { it.pressed })
                        } finally {
                            interacting = false
                        }
                        if (!multiTouch && movement <= viewConfiguration.touchSlop) {
                            val frame = frame()
                            if (frame.scale > 0f) {
                                hitXilogPart(parts, frame.panelPoint(first.position))?.let { partTap?.invoke(it) }
                            }
                        } else if (!multiTouch && zoom > 1.02f) {
                            val velocity = tracker.calculateVelocity()
                            if (abs(velocity.x) > 100f || abs(velocity.y) > 100f) {
                                fling = gestureScope.launch {
                                    var vx = velocity.x
                                    var vy = velocity.y
                                    var previous = withFrameNanos { it }
                                    interacting = true
                                    try {
                                        while (abs(vx) > 10f || abs(vy) > 10f) {
                                            withFrameNanos { frame ->
                                                val dt = ((frame - previous) / 1e9f).coerceIn(.001f, .05f)
                                                previous = frame
                                                val x = computeFlingStep(vx, dt, friction = 5f)
                                                val y = computeFlingStep(vy, dt, friction = 5f)
                                                val next = clamp(pan + Offset(x.delta, y.delta), zoom)
                                                vx = if (next.x == pan.x) 0f else x.nextVelocity
                                                vy = if (next.y == pan.y) 0f else y.nextVelocity
                                                pan = next
                                            }
                                        }
                                    } finally {
                                        interacting = false
                                    }
                                }
                            }
                        }
                    }
                },
        ) {
            val frame = frame()
            val scale = frame.scale
            if (scale <= 0f) return@Canvas
            val panelBounds = frame.panelOnScreen
            val corner = panelBounds.topLeft
            val panelSize = panelBounds.size
            val stock = view.stock
            if (texture != null && stock != null) {
                clipRect(corner.x, corner.y, corner.x + panelSize.width, corner.y + panelSize.height) {
                    fun stockBounds(layer: XilogStock) = frame.cropOnScreen(layer.origin.x, layer.origin.y,
                        layer.columns * layer.cellSize, layer.rows * layer.cellSize)
                    fun drawStock(bounds: Rect, bitmap: ImageBitmap, quality: FilterQuality) {
                        val left = bounds.left.roundToInt()
                        val top = bounds.top.roundToInt()
                        drawImage(bitmap, dstOffset = IntOffset(left, top),
                            dstSize = IntSize((bounds.right.roundToInt() - left).coerceAtLeast(1),
                                (bounds.bottom.roundToInt() - top).coerceAtLeast(1)), filterQuality = quality)
                    }
                    val baseBounds = stockBounds(stock)
                    if (detail != null) {
                        val bounds = stockBounds(detail.stock)
                        clipRect(bounds.left.roundToInt().toFloat(), bounds.top.roundToInt().toFloat(),
                            bounds.right.roundToInt().toFloat(), bounds.bottom.roundToInt().toFloat(),
                            clipOp = ClipOp.Difference) { drawStock(baseBounds, texture, FilterQuality.Low) }
                        drawStock(bounds, detail.image, FilterQuality.None)
                    } else drawStock(baseBounds, texture, FilterQuality.Low)
                }
            } else {
                drawRect(panel, corner, panelSize)
            }
            drawRect(outline, corner, panelSize, style = Stroke(width = 1.dp.toPx()))
            withTransform({
                translate(corner.x, corner.y)
                scale(scale, scale, Offset.Zero)
            }) {
                if (showPaths) {
                    drawing.fills.forEach { (color, path) -> drawPath(path, color) }
                    val stroke = Stroke(width = 1.25.dp.toPx() / scale)
                    drawing.strokes.forEach { (color, path) -> drawPath(path, color, style = stroke) }
                }
                selection?.let {
                    drawPath(it, status.skip.copy(alpha = .4f))
                    drawPath(it, status.bad, style = Stroke(width = 2.dp.toPx() / scale))
                }
            }
            if (showPaths) drawing.centers.forEach { (point, color) ->
                drawCircle(color, radius = 1.5.dp.toPx(), center = corner + point * scale)
            }

            val screen = Rect(Offset.Zero, size)
            val inset = 2.dp.toPx()
            val haloStroke = Stroke(width = 1.5.dp.toPx(), join = StrokeJoin.Round)
            for ((part, text) in partNumbers) {
                val textSize = Size(text.size.width.toFloat(), text.size.height.toFloat())
                val bounds = frame.partNumberBoundsOnScreen(part, textSize, inset) ?: continue
                if (!screen.overlaps(bounds) || bounds.height < 8.sp.toPx()) continue
                val textScale = bounds.width / textSize.width
                withTransform({ scale(textScale, textScale, bounds.topLeft) }) {
                    drawText(text, color = numberHalo, topLeft = bounds.topLeft, drawStyle = haloStroke)
                    drawText(text, color = numberInk, topLeft = bounds.topLeft, drawStyle = Fill)
                }
            }
        }
        if (selectedPart != null && viewport != IntSize.Zero) {
            val frame = frame()
            SheetPartInfoPopup(
                part = selectedPart,
                anchor = selectedArea?.let(frame::partBoundsOnScreen),
                occupied = parts.map(frame::partBoundsOnScreen),
                viewport = viewport,
                hazeState = partInfoHazeState,
            )
        }
    }
}

private class TopViewPaths(geometry: List<XilogShape>, dark: Boolean, cut: Color, bore: Color) {
    val strokes = mutableMapOf<Color, Path>()
    val fills = mutableMapOf<Color, Path>()
    val centers = mutableListOf<Pair<Offset, Color>>()

    init {
        geometry.forEach { shape ->
            val style = shape.style
            val color = style?.let { Color((0xff shl 24) or if (dark) it.dark else it.light) }
                ?: if (shape is XilogShape.Bore) bore else cut
            val path = strokes.getOrPut(color) { Path() }
            when (shape) {
                is XilogShape.Line -> {
                    path.moveTo(shape.from.x, shape.from.y)
                    path.lineTo(shape.to.x, shape.to.y)
                }
                is XilogShape.Arc -> {
                    val delta = shape.from.offset() - shape.center.offset()
                    val rect = Rect(shape.center.offset(), delta.getDistance())
                    val sweep = Math.toDegrees(shape.sweep.toDouble()).toFloat()
                    val start = Math.toDegrees(atan2(delta.y, delta.x).toDouble()).toFloat()
                    if (abs(sweep) >= 359.999f) path.addOval(rect)
                    else path.arcTo(rect, start, sweep, forceMoveTo = true)
                }
                is XilogShape.Bore -> {
                    centers.add(shape.at.offset() to color)
                    if (shape.diameter > 0f) {
                        val rect = Rect(shape.at.offset(), shape.diameter / 2f)
                        val fill = if (style?.through == true) {
                            (if (dark) Color(0xff120e08) else Color(0xff5c3205)).copy(alpha = .85f)
                        } else color.copy(alpha = .22f)
                        fills.getOrPut(fill) { Path() }.addOval(rect)
                        path.addOval(rect)
                    }
                }
            }
        }
    }
}

private fun XilogPoint.offset() = Offset(x, y)
