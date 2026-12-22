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
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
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
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kkc.sheettracker.data.snowball.SnowShakeDetector
import com.kkc.sheettracker.data.snowball.SnowFlight
import com.kkc.sheettracker.data.snowball.SnowSplatShape
import com.kkc.sheettracker.data.snowball.SnowWipeTracker
import com.kkc.sheettracker.data.snowball.SnowballRules
import com.kkc.sheettracker.data.snowball.SnowballSplat
import com.kkc.sheettracker.data.snowball.SnowballIconCode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/*
 * Hours Tracker shares the hit format, splats and wipe behavior with KKCSheetTracker.
 * Galaxy draws its station live. Themed launchers draw directly on the same 3.8-second clock.
 * Classic and unsupported looks use the original 2.2-second flight.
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
    val returnTargetName: String? = null,
    /** The throwers' snowball looks (each once, at most 3), shown on the "got you" label. */
    val icons: List<SnowballIconCode> = listOf(SnowballIconCode.Classic),
    /** Each splat's thrower look, one per seed; it picks that splat's skin (SnowballSkins.kt). */
    val looks: List<SnowballIconCode> = emptyList()
) {
    /** The look for splat [i]; older hits without looks use the label's first look. */
    fun lookAt(i: Int): SnowballIconCode =
        looks.getOrNull(i) ?: looks.firstOrNull() ?: icons.firstOrNull() ?: SnowballIconCode.Classic
}

enum class SnowballReturnStatus { Ready, Throwing, Sent, Failed }

/** Bottom pill using the price and availability of the Snowball shop listing. */
@Immutable
data class SnowballReturnPromptUi(
    val key: String,
    val targetPin: String,
    val targetName: String,
    val price: Int,
    val canAfford: Boolean,
    val message: String? = null,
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
/** How far the snow slides down when it is wiped off. */
internal const val SLIDE_DISTANCE_DP = 380f
/** How long a moving splat pattern (code rain, scanlines, drips) keeps moving after impact. */
internal const val LIVE_PATTERN_MS = 6000L
private const val RETURN_PROMPT_HOLD_MS = 8500L
private const val RETURN_RESULT_HOLD_MS = 1800L

/**
 * Wraps the app's [content] and lays the snowball over it when [hit] is set. The content keeps
 * working underneath until the snowball lands; while snow is on the screen, touches wipe it.
 * [reduceMotion] skips the approach and the jolt (low-end tablets, animations turned off).
 * [onCleared] runs once the snow is gone (`wipedOrShaken` is true when cleared by user wipe/shake).
 * [upcoming] is a hit still waiting for a touch: its pictures are made now, so it plays smoothly.
 * While a ball flies in, [onFlying] is true and, with [holdContent], [content] is kept as one
 * picture under it, so the tablet mostly has just the snowball to draw. Changes still show.
 */
@Composable
fun SnowballLayer(
    hit: SnowballHitUi?,
    reduceMotion: Boolean,
    onCleared: (hit: SnowballHitUi, wipedOrShaken: Boolean) -> Unit,
    returnPrompt: SnowballReturnPromptUi? = null,
    onThrowBack: () -> Unit = {},
    onDismissReturn: () -> Unit = {},
    upcoming: SnowballHitUi? = null,
    holdContent: Boolean = true,
    onFlying: (Boolean) -> Unit = {},
    content: @Composable () -> Unit
) {
    val jolt = remember { mutableFloatStateOf(0f) }
    var flying by remember { mutableStateOf(false) }
    var screen by remember { mutableStateOf(IntSize.Zero) }
    val density = LocalDensity.current.density
    // Lighter drawing for low-end devices: whatever holds still is drawn once into pictures off the
    // main thread (SnowballBake.kt, ScenePictures.kt). The same object serves a hit while it waits
    // and after it is thrown. Until a picture is ready that part is drawn live.
    val next = hit ?: upcoming
    val pictures = remember(next, screen, density, reduceMotion) {
        if (next == null || screen.width <= 0 || screen.height <= 0) null
        else HitPictures(next, Size(screen.width.toFloat(), screen.height.toFloat()), density, reduceMotion)
    }
    LaunchedEffect(pictures, hit != null) {
        pictures?.make(splatsFor(pictures.hit, pictures.screen, density), ahead = hit == null)
    }
    Box(Modifier.fillMaxSize().onSizeChanged { screen = it }) {
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                translationX = jolt.floatValue
                compositingStrategy = if (flying && holdContent) CompositingStrategy.Offscreen else CompositingStrategy.Auto
            }
        ) { content() }
        if (hit != null) {
            androidx.compose.runtime.key(hit.key) {
                SnowballOverlay(hit, pictures, reduceMotion, onJolt = { jolt.floatValue = it }, onFlying = { flying = it; onFlying(it) }, onCleared = { wipedOrShaken ->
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
    pictures: HitPictures?,
    reduceMotion: Boolean,
    onJolt: (Float) -> Unit,
    onFlying: (Boolean) -> Unit,
    onCleared: (wipedOrShaken: Boolean) -> Unit
) {
    val density = LocalDensity.current.density
    val currentOnCleared by rememberUpdatedState(onCleared)
    val currentOnJolt by rememberUpdatedState(onJolt)
    val currentOnFlying by rememberUpdatedState(onFlying)

    var phase by remember { mutableStateOf(Phase.Incoming) }
    val flight = remember(hit.key) { SnowFlight.forSeed(hit.seeds.firstOrNull() ?: 0L) }
    // One skin per splat, from that snowball's thrower look.
    val skins = remember(hit.key) { skinsFor(hit) }
    val skinsMove = remember(skins) { skins.any { it.moves } }
    // ms since the overlay appeared; the snowball lands at `impactAt`.
    val station = remember(hit.key) { hit.lookAt(0).style == SnowballIconCode.HOLOGRAM }
    val scene = if (reduceMotion) null else SnowScene.forLook(hit.lookAt(0))
    val approachMs = if (station || scene != null) STATION_APPROACH_MS else APPROACH_MS
    val impactAt = if (reduceMotion) 0L else approachMs
    var t by remember { mutableLongStateOf(0L) }
    var leaveStartedAt by remember { mutableLongStateOf(0L) }
    var melted by remember { mutableStateOf(false) }
    val wipes = remember { mutableStateListOf<List<Offset>>() }
    val liveWipe = remember { mutableStateListOf<Offset>() }

    val inFlight = phase == Phase.Incoming && !reduceMotion
    DisposableEffect(inFlight) {
        currentOnFlying(inFlight)
        onDispose { currentOnFlying(false) }
    }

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
            // A moving pattern keeps the clock going a little longer, then it rests.
            Phase.Stuck -> if (!reduceMotion && skinsMove) impactAt + LIVE_PATTERN_MS else return@LaunchedEffect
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
                    // Galaxy: a small rumble while the armored ball charges up.
                    else if (!reduceMotion && station && sinceImpact < 0) stationRumble(t, density)
                    else 0f
                )
            }
        }
        currentOnJolt(0f)
        if (phase == Phase.Incoming) phase = Phase.Stuck
        else if (phase == Phase.Leaving) { phase = Phase.Gone; currentOnCleared(!melted) }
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

    // Until it lands only drawing reads the clock, so the flight's frames recompose nothing.
    val landed by remember(impactAt) { derivedStateOf { t >= impactAt } }
    val sinceImpact = if (landed) t - impactAt else -1L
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
            Canvas(Modifier.fillMaxSize().graphicsLayer {}) {
                val shape = splatsFor(hit, size, density).first()
                val u = (t.toFloat() / approachMs).coerceIn(0f, 1f)
                if (station) drawStationShot(shape.cx * density, shape.cy * density, u, density)
                else if (scene != null) drawSceneFlight(scene, shape, t, pictures?.scene)
                else drawIncoming(shape, u, density, flight, skins[0], hit.lookAt(0), pictures?.ball)
            }
        }
        if (landed) {
            val grow = if (reduceMotion) 1f else 0.55f + 0.45f * easeOut(sinceImpact / GROW_MS.toFloat())
            val spray = if (reduceMotion) 1f else sinceImpact / SPRAY_MS.toFloat()
            val fadeIn = if (reduceMotion) (sinceImpact / QUICK_MS.toFloat()).coerceIn(0f, 1f) else 1f
            val alpha = fadeIn * (1f - leaveT)
            val slidePx = if (phase == Phase.Leaving && !melted && !reduceMotion) ease(leaveT) * SLIDE_DISTANCE_DP * density else 0f
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { this.alpha = alpha.coerceIn(0f, 1f); compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithCache {
                        val shapes = splatsFor(hit, size, density)
                        val paths = pathsFor(hit, size, density)
                        val wipeStroke = Stroke(
                            width = SnowWipeTracker.WIPE_RADIUS_DP * 2 * density,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                        // Once the snow has grown and its spray has landed, draw it from the pictures.
                        val ready = pictures?.landed?.takeIf {
                            it.width == size.width.toInt() && it.height == size.height.toInt() &&
                                (reduceMotion || sinceImpact >= SPRAY_MS)
                        }
                        onDrawBehind {
                            drawFrostVeil(skins[0], ease(sinceImpact / 200f), slidePx, density)
                            if (ready != null) {
                                drawBakedSnow(ready, shapes, skins, slidePx, sinceImpact, density)
                            } else {
                                shapes.forEachIndexed { i, s ->
                                    drawSplat(skins.getOrElse(i) { skins[0] }, s, paths[i], grow, easeOut(spray), slidePx, sinceImpact, density)
                                }
                            }
                            if (scene != null) drawSceneMotif(scene, shapes.first(), grow, slidePx, sinceImpact)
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
            // Galaxy: light rays burst out from where it hit.
            if (!reduceMotion && station && sinceImpact < 700) {
                Canvas(Modifier.fillMaxSize()) {
                    val shape = splatsFor(hit, size, density).first()
                    drawStationImpactRays(shape.cx * density, shape.cy * density, sinceImpact, density)
                }
            }
            val labelAlpha = (sinceImpact / LABEL_IN_MS.toFloat()).coerceIn(0f, 1f) * (1f - leaveT)
            if (labelAlpha > 0.01f) {
                SnowLabel(hit.whoGotYou, hit.icons, Modifier.align(Alignment.TopCenter).safeDrawingPadding().padding(top = 28.dp).alpha(labelAlpha))
            }
        }
    }
}

@Composable
private fun SnowLabel(who: String, icons: List<SnowballIconCode>, modifier: Modifier) {
    Row(
        modifier
            .background(Color(0xD91F2A33), RoundedCornerShape(50))
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // The thrower's own snowball (their theme's look); several throwers overlap a little.
        val shown = icons.ifEmpty { listOf(SnowballIconCode.Classic) }
        Canvas(Modifier.size(width = (26 + 16 * (shown.size - 1)).dp, height = 26.dp)) {
            val r = size.height / 2f * 0.74f
            shown.forEachIndexed { i, look ->
                drawThemedSnowball(look, Offset(size.height / 2f + i * 16.dp.toPx(), size.height / 2f), r)
            }
        }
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
            // Throwing back: this person's own snowball look.
            val myLook = LocalSnowballIcon.current
            Canvas(Modifier.size(26.dp)) { drawThemedSnowballIn(myLook) }
            when (shown.status) {
                SnowballReturnStatus.Sent -> {
                    BasicText(
                        "Snowball thrown back at ${shown.targetName}!",
                        style = TextStyle(color = Color(0xFF7DD3FC), fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.padding(end = 6.dp, top = 4.dp, bottom = 4.dp)
                    )
                }
                SnowballReturnStatus.Failed -> {
                    BasicText(
                        "Couldn't throw snowball back — try again",
                        style = TextStyle(color = Color(0xFFFCA5A5), fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.padding(end = 6.dp, top = 4.dp, bottom = 4.dp)
                    )
                }
                SnowballReturnStatus.Ready, SnowballReturnStatus.Throwing -> {
                    if (shown.targetName.isNotBlank() && shown.targetName != "them") {
                        BasicText(
                            shown.message ?: "Hit ${shown.targetName} back?",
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
                    val btnText = when {
                        !shown.canAfford -> "Throw snowball back · Need ${shown.price} coins"
                        shown.price == 0 -> "Throw snowball back · Free"
                        else -> "Throw snowball back · ${shown.price} coins"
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

// The splat drawing (paths, frost veil, packed snow, themed patterns) lives in SnowballSkins.kt.

internal val Night = Color(0xFF0B1620)

/** The approach: [u] goes 0..1 over the 2.2 s before impact. */
private fun DrawScope.drawIncoming(s: SnowSplatShape, u: Float, density: Float, flight: SnowFlight, skin: SnowSkin, look: SnowballIconCode, sprite: BallSprite?) {
    val cx = s.cx * density
    val cy = s.cy * density
    when (flight) {
        SnowFlight.FASTBALL -> drawFastball(cx, cy, u, density, skin, look, sprite)
        SnowFlight.CURVEBALL -> drawCurveball(cx, cy, u, density, skin, look, sprite)
        SnowFlight.FROST_COMET -> drawFrostComet(cx, cy, u, density, skin, look, sprite)
    }
}

internal fun ballPos(cx: Float, cy: Float, k: Float, density: Float): Offset {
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

internal fun DrawScope.drawBigSnowball(c: Offset, r: Float, rotDeg: Float) {
    softDot(Night, 0.35f, r * 1.08f, c + Offset(r * 0.06f, r * 0.10f))
    drawBigSnowballBody(c, r, rotDeg)
}

/** The classic ball without its drop shadow (the ball picture in SnowballBake.kt is made from this). */
internal fun DrawScope.drawBigSnowballBody(c: Offset, r: Float, rotDeg: Float) {
    val rot = rotDeg / 180f * PI.toFloat()
    val path = Path()
    path.addOval(Rect(c, r * 0.93f))
    BigBall.rim.forEach { (a, d, rr) ->
        path.addOval(Rect(c + Offset(cos(a + rot) * d * r, sin(a + rot) * d * r), r * rr))
    }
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
internal fun DrawScope.softDot(color: Color, alpha: Float, radius: Float, center: Offset) {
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
