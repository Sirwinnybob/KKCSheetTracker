package com.kkc.sheettracker.ui.snowball

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kkc.sheettracker.data.snowball.SnowShakeDetector
import com.kkc.sheettracker.data.snowball.SnowSplatShape
import com.kkc.sheettracker.data.snowball.SnowWipeTracker
import com.kkc.sheettracker.data.snowball.SnowballRules
import com.kkc.sheettracker.data.snowball.SnowballSplat
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/*
 * The receiving end of a snowball, drawn the same way in Hours Tracker and KKCSheetTracker (kept in
 * step with Hours Tracker's copy of this file). The look matches the mockups Winston approved on Dec 14, 2026:
 * the room dims, a big shadow grows where it will land, the ball falls in slow then fast (2.2 s),
 * a white flash and a jolt, then packed snow with spray. A few swipes, a shake, or 15 s on its own
 * clears it; then it slides off the screen.
 */

/** One hit to show: every snowball of a volley lands at once. */
@Immutable
data class SnowballHitUi(
    /** Stable id of this hit (the first snowball's id). */
    val key: String,
    /** One seed per splat, at most SnowballRules.MAX_SPLATS. */
    val seeds: List<Long>,
    /** "Tye got you!" etc. */
    val whoGotYou: String,
    /** Thrower PIN for the post-wipe "Throw snowball back" popup, or null when unavailable. */
    val returnTargetPin: String? = null,
    /** Thrower display name for the post-wipe popup. */
    val returnTargetName: String? = null
)

enum class SnowballReturnStatus { Ready, Throwing, Sent, Failed }

/** Bottom pill shown after wiping or shaking a snowball off: 5 coins, doesn't count toward daily limit. */
@Immutable
data class SnowballReturnPromptUi(
    val key: String,
    val targetPin: String,
    val targetName: String,
    val canAfford: Boolean,
    val status: SnowballReturnStatus = SnowballReturnStatus.Ready
)

private const val APPROACH_MS = 2200L
private const val FLASH_MS = 180L
private const val JOLT_MS = 300L
private const val GROW_MS = 160L
private const val SPRAY_MS = 300L
private const val LABEL_IN_MS = 300L
private const val SLIDE_OFF_MS = 700L
private const val MELT_MS = 1200L
private const val QUICK_MS = 250L
private const val RETURN_PROMPT_HOLD_MS = 8500L
private const val RETURN_RESULT_HOLD_MS = 1800L

/**
 * Wraps the app's [content] and lays the snowball over it when [hit] is set. The content keeps
 * working underneath until the snowball lands; while snow is on the screen, touches wipe it.
 * [reduceMotion] skips the approach and the jolt (low-end tablets, animations turned off).
 * [onCleared] runs once the snow is gone (`wipedOrShaken` is true when cleared by user wipe/shake).
 */
@Composable
fun SnowballLayer(
    hit: SnowballHitUi?,
    reduceMotion: Boolean,
    onCleared: (hit: SnowballHitUi, wipedOrShaken: Boolean) -> Unit,
    returnPrompt: SnowballReturnPromptUi? = null,
    onThrowBack: () -> Unit = {},
    onDismissReturn: () -> Unit = {},
    content: @Composable () -> Unit
) {
    val jolt = remember { mutableFloatStateOf(0f) }
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().graphicsLayer { translationX = jolt.floatValue }) { content() }
        if (hit != null) {
            androidx.compose.runtime.key(hit.key) {
                SnowballOverlay(hit, reduceMotion, onJolt = { jolt.floatValue = it }, onCleared = { wipedOrShaken ->
                    jolt.floatValue = 0f
                    onCleared(hit, wipedOrShaken)
                })
            }
        }
        SnowballReturnBar(
            prompt = if (hit == null) returnPrompt else null,
            reduceMotion = reduceMotion,
            onThrowBack = onThrowBack,
            onDismiss = onDismissReturn,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .safeDrawingPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 92.dp)
        )
    }
}

private enum class Phase { Incoming, Stuck, Leaving, Gone }

@Composable
private fun SnowballOverlay(
    hit: SnowballHitUi,
    reduceMotion: Boolean,
    onJolt: (Float) -> Unit,
    onCleared: (wipedOrShaken: Boolean) -> Unit
) {
    val density = LocalDensity.current.density
    val currentOnCleared by rememberUpdatedState(onCleared)
    val currentOnJolt by rememberUpdatedState(onJolt)

    var phase by remember { mutableStateOf(Phase.Incoming) }
    // ms since the overlay appeared; the snowball lands at `impactAt`.
    val impactAt = if (reduceMotion) 0L else APPROACH_MS
    var t by remember { mutableLongStateOf(0L) }
    var leaveStartedAt by remember { mutableLongStateOf(0L) }
    var melted by remember { mutableStateOf(false) }
    val wipes = remember { mutableStateListOf<List<Offset>>() }
    val liveWipe = remember { mutableStateListOf<Offset>() }

    fun leave(byMelting: Boolean) {
        if (phase == Phase.Leaving || phase == Phase.Gone) return
        melted = byMelting
        leaveStartedAt = t
        phase = Phase.Leaving
    }

    // Frame clock: runs while something moves (the approach, the landing, leaving), then rests.
    LaunchedEffect(phase) {
        val endAt = when (phase) {
            Phase.Incoming -> impactAt + maxOf(SPRAY_MS, LABEL_IN_MS, JOLT_MS) + 50
            Phase.Leaving -> leaveStartedAt + if (reduceMotion) QUICK_MS else if (melted) MELT_MS else SLIDE_OFF_MS
            else -> return@LaunchedEffect
        }
        val base = t
        val start = withFrameMillis { it }
        while (t < endAt) {
            withFrameMillis { now ->
                t = base + (now - start)
                val sinceImpact = t - impactAt
                currentOnJolt(
                    if (!reduceMotion && sinceImpact in 0 until JOLT_MS)
                        sin(sinceImpact / 1000f * 90f) * 14f * density * (1f - sinceImpact / JOLT_MS.toFloat())
                    else 0f
                )
            }
        }
        currentOnJolt(0f)
        if (phase == Phase.Incoming) phase = Phase.Stuck
        else if (phase == Phase.Leaving) { phase = Phase.Gone; currentOnCleared(!melted) }
    }

    // Melts by itself after 15 s, so it never blocks work for long.
    LaunchedEffect(phase == Phase.Stuck) {
        if (phase != Phase.Stuck) return@LaunchedEffect
        kotlinx.coroutines.delay(SnowWipeTracker.AUTO_MELT_MS)
        leave(byMelting = true)
    }

    // Shake to clear.
    val context = LocalContext.current
    DisposableEffect(phase == Phase.Stuck) {
        if (phase != Phase.Stuck) return@DisposableEffect onDispose { }
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val detector = SnowShakeDetector()
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                if (detector.onReading(e.values[0], e.values[1], e.values[2], SystemClock.uptimeMillis())) leave(byMelting = false)
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
        }
        if (sensor != null) sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
        onDispose { sm?.unregisterListener(listener) }
    }

    if (phase == Phase.Gone) return

    val sinceImpact = t - impactAt
    val landed = sinceImpact >= 0
    val leaveT = if (phase == Phase.Leaving) {
        ((t - leaveStartedAt).toFloat() / (if (reduceMotion) QUICK_MS else if (melted) MELT_MS else SLIDE_OFF_MS)).coerceIn(0f, 1f)
    } else 0f

    Box(
        Modifier
            .fillMaxSize()
            .semantics {
                contentDescription = "${hit.whoGotYou} Wipe or shake it off."
                liveRegion = LiveRegionMode.Polite
            }
            // Swallows touches while it's on screen: they wipe the snow instead of tapping the app.
            .pointerInput(hit.key) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    if (phase != Phase.Stuck) {
                        // Still flying in or already leaving: eat the touch and wait for the lift.
                        do {
                            val ev = awaitPointerEvent()
                            ev.changes.forEach { it.consume() }
                        } while (ev.changes.any { it.pressed })
                        return@awaitEachGesture
                    }
                    val tracker = trackerFor(hit.key, size.width, size.height, density)
                    tracker.start(down.position.x, down.position.y)
                    liveWipe.clear(); liveWipe.add(down.position)
                    var segDir: Offset? = null
                    var segAnchor = down.position
                    while (true) {
                        val ev = awaitPointerEvent()
                        val c = ev.changes.firstOrNull { it.id == down.id } ?: ev.changes.first()
                        c.consume()
                        if (!c.pressed) break
                        val p = c.position
                        tracker.move(p.x, p.y)
                        liveWipe.add(p)
                        // A sharp turn (zigzag) counts as the end of one swipe.
                        val v = p - segAnchor
                        if (v.getDistance() > 12f * density) {
                            val dir = v / v.getDistance()
                            val prev = segDir
                            if (prev != null && prev.x * dir.x + prev.y * dir.y < -0.2f) {
                                tracker.turn()
                                segDir = dir
                            } else if (prev == null) segDir = dir
                            segAnchor = p
                        }
                        if (tracker.cleared) break
                    }
                    tracker.end()
                    wipes.add(liveWipe.toList()); liveWipe.clear()
                    if (tracker.cleared) leave(byMelting = false)
                }
            }
    ) {
        // Approach: dim, growing shadow, the ball falling in.
        if (!landed) {
            Canvas(Modifier.fillMaxSize()) {
                val shape = splatsFor(hit, size, density).first()
                drawIncoming(shape, (t.toFloat() / APPROACH_MS).coerceIn(0f, 1f), density)
            }
        }
        if (landed) {
            val grow = if (reduceMotion) 1f else 0.55f + 0.45f * easeOut(sinceImpact / GROW_MS.toFloat())
            val spray = if (reduceMotion) 1f else sinceImpact / SPRAY_MS.toFloat()
            val fadeIn = if (reduceMotion) (sinceImpact / QUICK_MS.toFloat()).coerceIn(0f, 1f) else 1f
            val alpha = fadeIn * (1f - leaveT)
            val slidePx = if (phase == Phase.Leaving && !melted && !reduceMotion) ease(leaveT) * 380f * density else 0f
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { this.alpha = alpha.coerceIn(0f, 1f); compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithCache {
                        val shapes = splatsFor(hit, size, density)
                        val paths = pathsFor(hit, size, density)
                        val speckles = Speckles
                        val wipeStroke = Stroke(
                            width = SnowWipeTracker.WIPE_RADIUS_DP * 2 * density,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                        onDrawBehind {
                            drawFrostVeil(ease(sinceImpact / 200f), slidePx, density)
                            shapes.forEachIndexed { i, s ->
                                drawSplat(s, paths[i], grow, easeOut(spray), slidePx, speckles, density)
                            }
                            // Finger wipes clear the snow.
                            (wipes + listOf(liveWipe.toList())).forEach { pts ->
                                if (pts.size < 2) return@forEach
                                val p = Path().apply {
                                    moveTo(pts[0].x, pts[0].y)
                                    for (k in 1 until pts.size) lineTo(pts[k].x, pts[k].y)
                                }
                                drawPath(p, Color.Black, style = wipeStroke, blendMode = BlendMode.Clear)
                            }
                        }
                    }
            )
            // White flash on impact.
            if (!reduceMotion && sinceImpact < FLASH_MS) {
                Canvas(Modifier.fillMaxSize()) { drawRect(Color.White.copy(alpha = 0.85f * (1f - sinceImpact / FLASH_MS.toFloat()))) }
            }
            val labelAlpha = (sinceImpact / LABEL_IN_MS.toFloat()).coerceIn(0f, 1f) * (1f - leaveT)
            if (labelAlpha > 0.01f) {
                SnowLabel(hit.whoGotYou, Modifier.align(Alignment.TopCenter).safeDrawingPadding().padding(top = 28.dp).alpha(labelAlpha))
            }
        }
    }
}

@Composable
private fun SnowLabel(who: String, modifier: Modifier) {
    Row(
        modifier
            .background(Color(0xD91F2A33), RoundedCornerShape(50))
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Canvas(Modifier.size(22.dp)) { drawSnowballIcon(center, size.minDimension / 2f) }
        Box(Modifier.width(10.dp))
        BasicText(
            "$who Wipe or shake it off",
            style = TextStyle(color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        )
    }
}

@Composable
private fun SnowballReturnBar(
    prompt: SnowballReturnPromptUi?,
    reduceMotion: Boolean,
    onThrowBack: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var remembered by remember { mutableStateOf(prompt) }
    if (prompt != null) remembered = prompt
    val currentOnDismiss by rememberUpdatedState(onDismiss)

    LaunchedEffect(prompt?.key, prompt?.status) {
        val active = prompt ?: return@LaunchedEffect
        val waitMs = when (active.status) {
            SnowballReturnStatus.Ready -> RETURN_PROMPT_HOLD_MS
            SnowballReturnStatus.Throwing -> return@LaunchedEffect
            SnowballReturnStatus.Sent, SnowballReturnStatus.Failed -> RETURN_RESULT_HOLD_MS
        }
        kotlinx.coroutines.delay(waitMs)
        currentOnDismiss()
    }

    AnimatedVisibility(
        visible = prompt != null,
        modifier = modifier,
        enter = if (reduceMotion) EnterTransition.None else slideInVertically(tween(240)) { it / 2 } + fadeIn(tween(200)),
        exit = if (reduceMotion) ExitTransition.None else slideOutVertically(tween(200)) { it / 2 } + fadeOut(tween(180))
    ) {
        val shown = remembered ?: return@AnimatedVisibility
        val pillShape = RoundedCornerShape(50)
        Row(
            modifier = Modifier
                .clip(pillShape)
                .background(Color(0xEE18232E), pillShape)
                .border(1.dp, Color(0x38FFFFFF), pillShape)
                .padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Canvas(Modifier.size(22.dp)) { drawSnowballIcon(center, size.minDimension / 2f) }
            when (shown.status) {
                SnowballReturnStatus.Sent -> {
                    BasicText(
                        "Snowball thrown back at ${shown.targetName}! (-${SnowballRules.RETURN_PRICE} coins)",
                        style = TextStyle(color = Color(0xFF7DD3FC), fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.padding(end = 6.dp, top = 4.dp, bottom = 4.dp)
                    )
                }
                SnowballReturnStatus.Failed -> {
                    BasicText(
                        "Couldn't throw snowball back — no coins taken",
                        style = TextStyle(color = Color(0xFFFCA5A5), fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.padding(end = 6.dp, top = 4.dp, bottom = 4.dp)
                    )
                }
                SnowballReturnStatus.Ready, SnowballReturnStatus.Throwing -> {
                    if (shown.targetName.isNotBlank() && shown.targetName != "them") {
                        BasicText(
                            "Hit ${shown.targetName} back?",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(color = Color(0xFFE2E8F0), fontSize = 14.sp, fontWeight = FontWeight.Medium),
                            modifier = Modifier.widthIn(max = 180.dp)
                        )
                    }
                    val enabled = shown.canAfford && shown.status == SnowballReturnStatus.Ready
                    val btnShape = RoundedCornerShape(50)
                    val btnBg = if (enabled) Color(0xFF38BDF8) else Color(0xFF334155)
                    val btnFg = if (enabled) Color(0xFF082032) else Color(0xFF94A3B8)
                    val btnText = if (shown.canAfford) {
                        "Throw snowball back · ${SnowballRules.RETURN_PRICE} coins"
                    } else {
                        "Throw snowball back · Need ${SnowballRules.RETURN_PRICE} coins"
                    }
                    Box(
                        modifier = Modifier
                            .clip(btnShape)
                            .background(btnBg, btnShape)
                            .clickable(enabled = enabled) { onThrowBack() }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        BasicText(
                            btnText,
                            maxLines = 1,
                            style = TextStyle(color = btnFg, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(0x22FFFFFF), CircleShape)
                            .clickable { onDismiss() },
                        contentAlignment = Alignment.Center
                    ) {
                        BasicText(
                            "✕",
                            style = TextStyle(color = Color(0xFFCBD5E1), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ shapes (cached per hit and size)

private val shapeCache = HashMap<String, List<SnowSplatShape>>()
private val pathCache = HashMap<String, List<SnowPaths>>()
private val trackerCache = HashMap<String, SnowWipeTracker>()

private fun splatsFor(hit: SnowballHitUi, size: Size, density: Float): List<SnowSplatShape> {
    val key = "${hit.key}:${size.width.toInt()}x${size.height.toInt()}"
    return shapeCache.getOrPut(key) {
        if (shapeCache.size > 8) shapeCache.clear()
        val wDp = size.width / density
        val hDp = size.height / density
        hit.seeds.ifEmpty { listOf(hit.key.hashCode().toLong()) }.mapIndexed { i, seed -> SnowballSplat.make(seed, wDp, hDp, i) }
    }
}

private fun pathsFor(hit: SnowballHitUi, size: Size, density: Float): List<SnowPaths> {
    val key = "${hit.key}:${size.width.toInt()}x${size.height.toInt()}"
    return pathCache.getOrPut(key) {
        if (pathCache.size > 8) pathCache.clear()
        splatsFor(hit, size, density).map { buildSnowPaths(it, density) }
    }
}

private fun trackerFor(key: String, w: Int, h: Int, density: Float): SnowWipeTracker =
    trackerCache.getOrPut(key) {
        if (trackerCache.size > 8) trackerCache.clear()
        SnowWipeTracker(min(w, h).toFloat(), density)
    }

private class SnowPaths(val body: Path, val spray: Path)

private fun buildSnowPaths(s: SnowSplatShape, density: Float): SnowPaths {
    val body = Path()
    s.blobs.forEach { b -> body.addOval(Rect(Offset(b.x * density, b.y * density), b.r * density)) }
    val spray = Path()
    s.spray.forEach { c ->
        val x = c.x * density; val y = c.y * density; val r = c.r * density
        spray.addOval(Rect(Offset(x, y), r))
        spray.addOval(Rect(Offset(x + r * 0.6f, y + r * 0.3f), r * 0.6f))
        spray.addOval(Rect(Offset(x - r * 0.5f, y + r * 0.45f), r * 0.5f))
    }
    return SnowPaths(body, spray)
}

/** Fixed texture dots (fraction of width, fraction of height, radius in dp). */
private val Speckles: List<Triple<Float, Float, Float>> = Random(7).let { rnd ->
    List(140) { Triple(rnd.nextFloat(), rnd.nextFloat(), 1.2f + rnd.nextFloat() * 2f) }
}

// ------------------------------------------------------------------ drawing

private val SnowWhite = Color(0xFFF4F8FC)
private val SnowShade = Color(0xFFC9D8E5)
private val SnowDeep = Color(0xFFB7CADB)
private val SnowShadow = Color(0xFF6F8BA3)
private val Night = Color(0xFF0B1620)

private fun DrawScope.drawFrostVeil(a: Float, slidePx: Float, density: Float) {
    if (a <= 0f) return
    drawRect(Color(0xFFEAF2F8).copy(alpha = 0.30f * a))
    for (i in 0 until 120) {
        val x = (i * 97.13f * density) % size.width
        val y = (i * 211.7f * density + slidePx * 0.3f) % size.height
        drawCircle(Color.White.copy(alpha = 0.55f * a), (1.6f + i % 3) * density, Offset(x, y))
    }
}

private fun DrawScope.drawSplat(
    s: SnowSplatShape,
    paths: SnowPaths,
    grow: Float,
    sprayT: Float,
    slidePx: Float,
    speckles: List<Triple<Float, Float, Float>>,
    density: Float
) {
    val c = Offset(s.cx * density, s.cy * density)
    translate(top = slidePx) {
        // Spray flies out from the impact point.
        if (sprayT > 0.05f) {
            scale(sprayT, c) {
                translate(2f * density, 5f * density) { drawPath(paths.spray, SnowShadow.copy(alpha = 0.25f)) }
                drawPath(paths.spray, SnowWhite)
                drawPath(paths.spray, SnowShade.copy(alpha = 0.35f))
            }
        }
        scale(grow, c) {
            // Soft shadow under the packed snow (two offset copies; no blur needed).
            translate(3f * density, 8f * density) { drawPath(paths.body, SnowShadow.copy(alpha = 0.22f)) }
            translate(1.5f * density, 4f * density) { drawPath(paths.body, SnowShadow.copy(alpha = 0.18f)) }
            drawPath(paths.body, SnowWhite)
            clipPath(paths.body) {
                drawRect(SnowShade.copy(alpha = 0.55f))
                // Highlight up and left, deeper shade away from the impact.
                translate(-5f * density, -7f * density) { drawPath(paths.body, Color.White.copy(alpha = 0.85f)) }
                drawRect(
                    Brush.radialGradient(
                        listOf(Color.White.copy(alpha = 0f), SnowDeep.copy(alpha = 0.55f)),
                        center = c - Offset(30f * density, 40f * density),
                        radius = s.radius * 1.6f * density
                    )
                )
                // Dents and lumps.
                val rnd = Random(s.cx.toInt() * 31 + s.cy.toInt())
                repeat(22) {
                    val a = rnd.nextFloat() * 2f * PI.toFloat()
                    val d = rnd.nextFloat() * s.radius * 0.9f * density
                    val p = c + Offset(cos(a) * d, sin(a) * d)
                    softDot(Color(0xFFA9BFD2), 0.35f, (8f + rnd.nextFloat() * 14f) * density, p + Offset(3f * density, 4f * density))
                    softDot(Color.White, 0.7f, (6f + rnd.nextFloat() * 12f) * density, p)
                }
                speckles.forEach { (fx, fy, r) ->
                    drawCircle(Color(0xFFB9CBDB).copy(alpha = 0.5f), r * density, Offset(fx * size.width, fy * size.height))
                }
            }
        }
    }
}

/** The approach: [u] goes 0..1 over the 2.2 s before impact. */
private fun DrawScope.drawIncoming(s: SnowSplatShape, u: Float, density: Float) {
    val k = u.pow(2.6f) // slow start, fast finish
    val cx = s.cx * density
    val cy = s.cy * density
    // The room dims.
    drawRect(Night.copy(alpha = 0.28f * ease(u / 0.35f)))
    // The shadow: a soft dark oval that grows and darkens as the ball gets close.
    val sr = (40f + 420f * u.pow(1.6f)) * density
    val sc = Offset(cx, cy + 30f * density)
    val shadowA = 0.10f + 0.45f * u.pow(1.4f)
    scale(1f, 0.82f, sc) {
        drawCircle(
            Brush.radialGradient(
                0f to Night.copy(alpha = shadowA),
                0.55f to Night.copy(alpha = shadowA * 0.75f),
                1f to Night.copy(alpha = 0f),
                center = sc, radius = sr * 1.15f
            ),
            radius = sr * 1.15f, center = sc
        )
    }
    // Dusty trail.
    for (j in 1 until 14) {
        val kk = (u - j * 0.025f).coerceAtLeast(0f).pow(2.6f)
        val p = ballPos(cx, cy, kk, density)
        val tr = (10f + 330f * kk) * 0.5f * density
        val a = 0.10f * (1f - j / 14f) * min(1f, u * 3f)
        if (tr > 0f && a > 0f) {
            drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = a), Color.White.copy(alpha = 0f)), p, tr * 1.3f), tr * 1.3f, p)
        }
    }
    val br = (10f + 330f * k) * density
    drawBigSnowball(ballPos(cx, cy, k, density), br, u * 220f)
}

private fun ballPos(cx: Float, cy: Float, k: Float, density: Float): Offset {
    val x = cx + 160f * density * (1f - k)
    val y = cy - (cy + 160f * density) * (1f - k).pow(1.4f)
    return Offset(x, y)
}

private object BigBall {
    // Fixed lumps and speckles, so the ball looks the same each frame and only turns.
    private val rnd = Random(3)
    val rim = List(90) { i -> Triple(i / 90f * 2f * PI.toFloat() + (rnd.nextFloat() - 0.5f) * 0.08f, 0.90f + rnd.nextFloat() * 0.06f, 0.025f + rnd.nextFloat() * 0.045f) }
    val specks = List(140) { Triple(rnd.nextFloat() * 2f * PI.toFloat(), sqrt(rnd.nextFloat()), 0.004f + rnd.nextFloat() * 0.01f) }
    val dents = List(14) { Triple(rnd.nextFloat() * 2f * PI.toFloat(), 0.1f + rnd.nextFloat() * 0.7f, 0.06f + rnd.nextFloat() * 0.08f) }
}

private fun DrawScope.drawBigSnowball(c: Offset, r: Float, rotDeg: Float) {
    val rot = rotDeg / 180f * PI.toFloat()
    val path = Path()
    path.addOval(Rect(c, r * 0.93f))
    BigBall.rim.forEach { (a, d, rr) ->
        path.addOval(Rect(c + Offset(cos(a + rot) * d * r, sin(a + rot) * d * r), r * rr))
    }
    softDot(Night, 0.35f, r * 1.08f, c + Offset(r * 0.06f, r * 0.10f))
    drawPath(
        path,
        Brush.radialGradient(
            0f to Color.White, 0.45f to Color(0xFFEEF4F9), 1f to Color(0xFFB4C7D8),
            center = c - Offset(r * 0.35f, r * 0.40f), radius = r * 1.6f
        )
    )
    clipPath(path) {
        BigBall.specks.forEach { (a, d, s) ->
            drawCircle(Color(0xFF9FB6CA).copy(alpha = 0.55f), r * s, c + Offset(cos(a + rot) * d * r, sin(a + rot) * d * r))
        }
        BigBall.dents.forEach { (a, d, s) ->
            val p = c + Offset(cos(a + rot) * d * r, sin(a + rot) * d * r)
            softDot(Color(0xFFA9BFD2), 0.40f, r * s * 1.2f, p + Offset(r * s * 0.25f, r * s * 0.3f))
            softDot(Color.White, 0.55f, r * s, p)
        }
    }
}

/** A blurred-looking dot (a radial fade instead of a blur, which older tablets can't draw). */
private fun DrawScope.softDot(color: Color, alpha: Float, radius: Float, center: Offset) {
    if (radius <= 0f) return
    drawCircle(
        Brush.radialGradient(
            0f to color.copy(alpha = alpha), 0.55f to color.copy(alpha = alpha * 0.8f), 1f to color.copy(alpha = 0f),
            center = center, radius = radius
        ),
        radius, center
    )
}

/** Small snowball, for the label and the shop. */
fun DrawScope.drawSnowballIcon(c: Offset, r: Float, a: Float = 1f) {
    drawCircle(Color(0xFF7F98AE).copy(alpha = 0.35f * a), r, c + Offset(r * 0.10f, r * 0.16f))
    drawCircle(Color(0xFFF7FBFF).copy(alpha = a), r, c)
    drawCircle(Color(0xFFD8E4EE).copy(alpha = 0.55f * a), r * 0.80f, c + Offset(r * 0.22f, r * 0.28f))
    drawCircle(Color.White.copy(alpha = a), r * 0.78f, c + Offset(-r * 0.10f, -r * 0.08f))
    listOf(Triple(-0.35f, 0.25f, 0.10f), Triple(0.30f, -0.30f, 0.08f), Triple(0.15f, 0.45f, 0.07f), Triple(-0.05f, -0.45f, 0.06f))
        .forEach { (dx, dy, rr) -> drawCircle(Color(0xFFBFD0DE).copy(alpha = 0.8f * a), r * rr, c + Offset(dx * r, dy * r)) }
}

internal fun ease(t: Float): Float { val x = t.coerceIn(0f, 1f); return x * x * (3 - 2 * x) }

internal fun easeOut(t: Float): Float { val x = t.coerceIn(0f, 1f); return 1 - (1 - x) * (1 - x) * (1 - x) }
