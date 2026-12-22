package com.kkc.sheettracker.ui.effects

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import com.kkc.sheettracker.R
import com.kkc.sheettracker.perf.ThemeEffectsSignal
import com.kkc.sheettracker.ui.components.LocalIdlePhase
import com.kkc.sheettracker.ui.components.LocalLowEndMode
import com.kkc.sheettracker.ui.theme.KKCSparklesEffect
import com.kkc.sheettracker.ui.theme.KKCStringLightsEffect
import com.kkc.sheettracker.ui.theme.KKCThemeEffects
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * True while a snowball flies at the screen (SnowballHost): the snow, rain and lights hold still
 * under it, so a slow tablet spends its frames on the snowball. They stay on screen.
 */
val LocalThemeEffectsHeld = compositionLocalOf<State<Boolean>> { mutableStateOf(false) }

/**
 * Wraps the app's screens and draws the active theme's effects (snow, the navbar snow pile, string
 * lights, sparkles) in one layer on top. The layer takes no touches and has no semantics.
 *
 * With no effects, the switch off, or Low-end mode's animations off, this is just [content]: no
 * layer, no frame loop, and the header and navbar anchors are no-ops.
 *
 * @param msSinceInteraction time since the last touch or key, for the two-minute snow stop.
 */
@Composable
fun ThemeEffectsHost(
    effects: KKCThemeEffects,
    darkTheme: Boolean,
    userEnabled: Boolean,
    msSinceInteraction: () -> Long,
    content: @Composable () -> Unit
) {
    val lowEnd = LocalLowEndMode.current
    val allowed = !effects.isEmpty && userEnabled && !lowEnd.animationsDisabled
    val anchors = remember { ThemeEffectsAnchors() }
    val bufferBackdrop = remember { mutableStateOf(false) }
    // Every press anywhere, in root pixels, for tap-a-light and for placing a snow burst. Watched on
    // the way down (Initial pass) and never consumed, so buttons and lists behave exactly as before.
    val taps = remember { Channel<Offset>(capacity = 8, onBufferOverflow = BufferOverflow.DROP_OLDEST) }
    var hostOrigin by remember { mutableStateOf(Offset.Zero) }
    val watchTaps = allowed && (effects.tapLights != null || effects.finishBurst != null)
    val tapWatcher = if (allowed) {
        Modifier
            .onGloballyPositioned { hostOrigin = it.positionInRoot() }
            .pointerInput(watchTaps) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        for (change in event.changes) {
                            if (change.changedToDown()) {
                                bufferBackdrop.value = false
                                if (watchTaps) taps.trySend(hostOrigin + change.position)
                            }
                        }
                    }
                }
            }
    } else {
        Modifier
    }
    // A rain theme's water lands on cards, snow caps sit on them and sky stars keep off them, so
    // they report where they are (themeEffectsLedge).
    val collectLedges = allowed && effects.needsLedges
    SideEffect { anchors.collectLedges = collectLedges }
    val watchRainScroll = allowed && effects.rain != null
    LaunchedEffect(watchRainScroll) {
        if (!watchRainScroll) anchors.resetScroll()
    }
    val scrollWatcher = if (watchRainScroll) {
        Modifier.pointerInput(anchors) {
            val slop = viewConfiguration.touchSlop
            awaitPointerEventScope {
                var downId: PointerId? = null
                var downPos = Offset.Zero
                var gestureDragging = false
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val pressed = event.changes.filter { it.pressed }
                    if (pressed.isEmpty()) {
                        downId = null
                        gestureDragging = false
                        anchors.setPointerDragging(false)
                        continue
                    }
                    val tracked = pressed.firstOrNull { it.id == downId } ?: pressed.first().also {
                        downId = it.id
                        downPos = it.position
                        gestureDragging = false
                    }
                    if (!gestureDragging && (tracked.position - downPos).getDistance() > slop) {
                        gestureDragging = true
                    }
                    if (gestureDragging) {
                        anchors.setPointerDragging(true)
                    }
                }
            }
        }
    } else {
        Modifier
    }
    Box(modifier = Modifier.fillMaxSize().then(tapWatcher).then(scrollWatcher), propagateMinConstraints = true) {
        CompositionLocalProvider(LocalThemeEffectsAnchors provides anchors.takeIf { allowed }) {
            // Retain the screen under moving decorations. A real content invalidation
            // redraws the layer, so clocks, incoming jobs and other animations stay live.
            val backdrop = if (!allowed) Modifier else Modifier.graphicsLayer {
                compositingStrategy = if (bufferBackdrop.value) CompositingStrategy.Offscreen
                    else CompositingStrategy.Auto
            }
            Box(backdrop, propagateMinConstraints = true) { content() }
        }
        if (allowed) {
            ThemeEffectsLayer(
                effects = effects,
                darkTheme = darkTheme,
                webViewShowing = lowEnd.webViewBlurSuppressed,
                anchors = anchors,
                taps = taps,
                bufferBackdrop = bufferBackdrop,
                msSinceInteraction = msSinceInteraction
            )
        }
    }
}

@Composable
private fun ThemeEffectsLayer(
    effects: KKCThemeEffects,
    darkTheme: Boolean,
    webViewShowing: Boolean,
    anchors: ThemeEffectsAnchors,
    taps: Channel<Offset>,
    bufferBackdrop: androidx.compose.runtime.MutableState<Boolean>,
    msSinceInteraction: () -> Long
) {
    val idlePhase by LocalIdlePhase.current.collectAsState()
    val density = LocalDensity.current.density
    val readIdleMs by rememberUpdatedState(msSinceInteraction)
    val sim = remember { ThemeEffectsSimulation() }
    // Rain water (Oregon Rain): kept while the theme stays, so beads survive a dim or a 3D pane.
    val rain = remember(effects.rain) { effects.rain?.let { RainScene(it) } }
    val rainBehind = remember { Path() }
    val rainShields = remember { Path() }
    val rainDrops = remember { Path() }
    // Silent Night: snow caps on the cards, sky stars, icicles and the guiding star.
    val night = remember { NightSky() }
    val nightPaths = remember(effects, density, darkTheme) { NightSkyPaths() }
    val statusTop = WindowInsets.statusBars.getTop(LocalDensity.current).toFloat()
    var size by remember { mutableStateOf(IntSize.Zero) }
    var mode by remember { mutableStateOf(ThemeEffectsMode.OFF) }
    // Bumped once per animated frame; only the Canvas's draw block reads it, so frames redraw the
    // layer without recomposing anything.
    var frame by remember { mutableLongStateOf(0L) }
    // Bumped when a tap, a finished sheet or a shake adds something that moves, so a frame loop
    // that stopped on a still scene starts again.
    var wake by remember { mutableLongStateOf(0L) }
    val currentEffects by rememberUpdatedState(effects)
    val currentMode by rememberUpdatedState(mode)
    val context = LocalContext.current
    val jingle by rememberUpdatedState(rememberJingle(context, enabled = effects.tapLights?.sound == true))

    // Taps: a tapped bulb flashes, twinkles and jingles; every tap is remembered for a burst.
    var lastTap by remember { mutableStateOf<Offset?>(null) }
    var lastTapAtMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(taps) {
        for (tap in taps) {
            lastTap = tap
            lastTapAtMs = SystemClock.uptimeMillis()
            val tapLights = currentEffects.tapLights ?: continue
            val lights = currentEffects.stringLights ?: continue
            val header = anchors.header ?: continue
            if (currentMode == ThemeEffectsMode.OFF) continue
            val spacing = lights.spacingDp * density
            val bulb = StringLightsLayout.bulbAt(tap.x, tap.y, header, spacing, density)
            if (bulb < 0) continue
            sim.tapLight(
                bulb,
                StringLightsLayout.bulbX(bulb, header, spacing),
                StringLightsLayout.bulbCenterY(bulb, header, spacing, density)
            )
            if (tapLights.sound) jingle?.play()
            wake++
        }
    }

    // A sheet marked complete throws up a puff of snow where the tap was, or over the navbar.
    LaunchedEffect(Unit) {
        ThemeEffectsEvents.events.collect { event ->
            if (event != ThemeEffectsEvent.SHEET_COMPLETED) return@collect
            val burst = currentEffects.finishBurst ?: return@collect
            if (currentMode == ThemeEffectsMode.OFF) return@collect
            val recentTap = lastTap?.takeIf { SystemClock.uptimeMillis() - lastTapAtMs < BURST_TAP_WINDOW_MS }
            val bar = anchors.navBar
            val at = recentTap
                ?: bar?.let { Offset((it.left + it.right) / 2f, it.top) }
                ?: Offset(size.width / 2f, size.height * 0.8f)
            sim.burst(at.x, at.y, burst.flakes)
            wake++
        }
    }

    // Shake for a flurry: the accelerometer is listened to only while the snow is running, so a
    // resting or switched-off scene costs no sensor power.
    val shake = effects.shakeFlurry
    if (shake != null && mode == ThemeEffectsMode.RUNNING) {
        DisposableEffect(shake, context) {
            val sensors = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val accel = sensors?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            val detector = ShakeDetector()
            val listener = object : SensorEventListener {
                override fun onSensorChanged(e: SensorEvent) {
                    if (detector.onReading(e.values[0], e.values[1], e.values[2], SystemClock.uptimeMillis())) {
                        sim.flurry(shake.seconds)
                        wake++
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            if (sensors != null && accel != null) sensors.registerListener(listener, accel, SensorManager.SENSOR_DELAY_UI)
            onDispose { sensors?.unregisterListener(listener) }
        }
    }

    // Mode: re-evaluated when the inputs change, and on a timer for the idle stop. While running it
    // sleeps until the two minutes would be up; while resting it checks twice a second for a touch.
    LaunchedEffect(effects, webViewShowing, idlePhase) {
        while (true) {
            val idleMs = readIdleMs()
            mode = ThemeEffectsPolicy.mode(
                effects = effects,
                userEnabled = true,
                animationsDisabled = false,
                webViewShowing = webViewShowing,
                idlePhase = idlePhase,
                msSinceInteraction = idleMs
            )
            val wait = if (mode == ThemeEffectsMode.RUNNING) {
                (ThemeEffectsPolicy.IDLE_STOP_MS - idleMs).coerceAtLeast(ThemeEffectsPolicy.IDLE_POLL_MS)
            } else {
                ThemeEffectsPolicy.IDLE_POLL_MS
            }
            delay(wait)
        }
    }

    val held = LocalThemeEffectsHeld.current.value
    val lowEnd = LocalLowEndMode.current.masterEnabled
    LaunchedEffect(mode, size, lowEnd, held) {
        try {
            if (mode == ThemeEffectsMode.RUNNING && !lowEnd && !held) {
                while (true) {
                    bufferBackdrop.value = ThemeEffectsPolicy.cacheBackdrop(
                        mode, readIdleMs(), size.width.toLong() * size.height, lowEnd
                    )
                    delay(ThemeEffectsPolicy.IDLE_POLL_MS)
                }
            }
        } finally {
            bufferBackdrop.value = false
        }
    }

    val rainScrolling = effects.rain != null && anchors.scrolling
    LaunchedEffect(rainScrolling) {
        if (!rainScrolling) return@LaunchedEffect
        while (true) {
            val waitMs = anchors.pollScrollSettle()
            if (waitMs <= 0L) break
            delay(waitMs)
        }
    }

    // Frame loop: at most 60 fps; stops entirely when nothing moves (or while scrolling a rain-only theme).
    LaunchedEffect(mode, effects, size, density, wake, rainScrolling, held) {
        if (mode == ThemeEffectsMode.OFF || size == IntSize.Zero) {
            sim.reset()
            night.reset()
            frame++
            return@LaunchedEffect
        }
        // Held: everything stays where it is, and carries on from there afterwards.
        if (held || (rainScrolling && effects.isRainOnly)) {
            return@LaunchedEffect
        }
        sim.configure(effects.snow, effects.sparkles?.count ?: 0, size.width.toFloat(), size.height.toFloat(), density)
        sim.configureSleigh(effects.sleigh)
        var lastFrameNanos = 0L
        while (ThemeEffectsPolicy.needsFrames(mode, sim.hasMotion)) {
            val wait = ThemeEffectsPolicy.delayBeforeNextFrameMs(lastFrameNanos, System.nanoTime())
            if (wait > 0) delay(wait)
            withFrameNanos { now ->
                if (!ThemeEffectsPolicy.tooSoon(lastFrameNanos, now)) {
                    val dt = if (lastFrameNanos == 0L) 0f else (now - lastFrameNanos) / 1_000_000_000f
                    lastFrameNanos = now
                    sim.step(
                        dtSec = dt,
                        falling = mode == ThemeEffectsMode.RUNNING,
                        navBar = anchors.navBar,
                        navKey = anchors.navKey,
                        header = anchors.header
                    )
                    night.step(
                        dtSec = dt,
                        falling = mode == ThemeEffectsMode.RUNNING,
                        snowing = effects.snow != null,
                        caps = effects.snowCaps
                    )
                    // Rain only moves while running and not scrolling; while scrolling it stops completely.
                    if (rain != null && mode == ThemeEffectsMode.RUNNING) {
                        if (!rainScrolling) {
                            rain.sync(
                                widthPx = size.width.toFloat(),
                                heightPx = size.height.toFloat(),
                                density = density,
                                header = anchors.header,
                                navBar = anchors.navBar,
                                cards = anchors.ledges
                            )
                            rain.step(dt)
                        }
                    }
                    frame = now
                    ThemeEffectsSignal.noteFrame()
                }
            }
        }
        // Settled (resting, everything landed): one last draw of the still scene.
        frame++
    }

    if (mode == ThemeEffectsMode.OFF || (rainScrolling && effects.isRainOnly)) return
    val snowColor = effects.snow?.let { if (darkTheme) it.darkColor else it.lightColor } ?: Color.White
    // Keep the animated display list independent of the screen underneath.
    Canvas(modifier = Modifier.fillMaxSize().graphicsLayer {}.onSizeChanged { size = it }) {
        // Reading the frame counter here redraws this layer on every animated frame.
        if (frame == Long.MIN_VALUE) return@Canvas
        val t = sim.timeSec
        // The Canvas's own size in px (the layer's `size` above is the IntSize state).
        val canvasSize = this.size
        val header = anchors.header
        // Sky stars sit furthest back: behind the rain, the snow and everything else.
        effects.stars?.takeIf { darkTheme || it.showInLight }?.let { stars ->
            night.configureStars(stars, canvasSize.width, canvasSize.height, header?.bottom ?: 0f, density)
            drawSkyStars(night, stars, nightPaths, anchors, sim.barRect, ThemeEffectsSimulation.NAVBAR_CORNER_DP * density, t)
        }
        if (rain != null && !rainScrolling) drawRain(rain, anchors, darkTheme, rainBehind, rainShields, rainDrops)
        // Flakes, falling clumps and sparkles pass behind the navbar and behind shielded content
        // (PDFs, cutlists, sheet viewers: see themeEffectsShield), never over them.
        val bar = sim.barRect
        val shields = anchors.shields
        val behind = if (bar == null && shields.isEmpty()) null else nightPaths.behind.apply {
            reset()
            if (bar != null) {
                val r = min(ThemeEffectsSimulation.NAVBAR_CORNER_DP * density, bar.height / 2f)
                addRoundRect(RoundRect(bar.left, bar.top, bar.right, bar.bottom, CornerRadius(r, r)))
            }
            for (s in shields) addRect(Rect(s.left, s.top, s.right, s.bottom))
        }
        if (behind != null) {
            clipPath(behind, clipOp = ClipOp.Difference) {
                effects.sparkles?.let { drawSparkles(sim, it, darkTheme, t) }
                drawFlakes(sim, snowColor)
                drawChunks(sim, darkTheme, snowColor)
                drawParticles(sim, snowColor, darkTheme)
            }
        } else {
            effects.sparkles?.let { drawSparkles(sim, it, darkTheme, t) }
            drawFlakes(sim, snowColor)
            drawChunks(sim, darkTheme, snowColor)
            drawParticles(sim, snowColor, darkTheme)
        }
        effects.snowCaps?.let {
            drawSnowCaps(night, it, anchors, nightPaths, darkTheme, top = header?.bottom ?: 0f, bottom = bar?.top ?: canvasSize.height)
        }
        drawPile(sim, darkTheme, snowColor, nightPaths)
        effects.icicles?.let { icicles ->
            val side = anchors.sideHeader
            when {
                header != null -> drawIcicles(icicles, nightPaths, header.left, header.right, header.bottom, darkTheme)
                side != null -> drawIcicles(icicles, nightPaths, side.right, canvasSize.width, side.top + statusTop, darkTheme)
            }
        }
        val guiding = effects.guidingStar
        val starAt = anchors.guidingStar
        if (guiding != null && starAt != null) {
            drawGuidingStar(guiding, Offset((starAt.left + starAt.right) / 2f, (starAt.top + starAt.bottom) / 2f), t)
        }
        val lights = effects.stringLights
        if (lights != null && header != null) drawStringLights(sim, lights, header, t, lights.twinkle, nightPaths)
        if (sim.sleighActive) drawSleigh(sim.sleighX, sim.sleighY, sim.sleighDirection, t)
    }
}

// ---- drawing ------------------------------------------------------------------------------------

private fun DrawScope.drawFlakes(sim: ThemeEffectsSimulation, color: Color) {
    for (i in 0 until sim.flakeCount) {
        if (!sim.flakeActive[i]) continue
        val depth = sim.flakeDepth[i]
        drawCircle(
            color = color.copy(alpha = color.alpha * (0.45f + 0.55f * depth)),
            radius = sim.flakeRadius[i],
            center = Offset(sim.flakeX[i], sim.flakeY[i])
        )
    }
}

/**
 * The pile is drawn white with a soft outline so it reads on both the frosted bar and the page. It
 * sits on the bar's own top edge, curving down over the rounded ends, and only the snow's top
 * surface gets the outline, so bare stretches of the bar show no line.
 */
private fun DrawScope.drawPile(sim: ThemeEffectsSimulation, darkTheme: Boolean, snowColor: Color, paths: NightSkyPaths) {
    val fill = pileFill(darkTheme)
    val edge = pileEdge(darkTheme, snowColor)
    val rect = sim.pileRect
    val pile = sim.pile
    val base = sim.pileBase
    val visible = PILE_VISIBLE_DP * density
    if (rect != null && pile.isNotEmpty() && base.size == pile.size && pile.any { it > visible }) {
        val bw = sim.binWidth()
        fun xOf(b: Int) = rect.left + (b + 0.5f) * bw
        fun topOf(b: Int) = rect.top + base[b] - pile[b]
        // Fill: along the snow's surface left to right, then back along the bar's edge.
        val body = paths.pileBody.apply {
            reset()
            moveTo(xOf(0), rect.top + base[0])
            var prevX = xOf(0)
            var prevY = rect.top + base[0]
            for (b in pile.indices) {
                val x = xOf(b)
                val y = topOf(b)
                // Smooth the steps between bins into soft mounds.
                quadraticTo(prevX, prevY, (prevX + x) / 2f, (prevY + y) / 2f)
                prevX = x
                prevY = y
            }
            lineTo(xOf(pile.size - 1), rect.top + base[pile.size - 1])
            for (b in pile.indices.reversed()) lineTo(xOf(b), rect.top + base[b] + 1f)
            close()
        }
        drawPath(body, fill)
        // Outline: only where there is snow to outline.
        // Same midpoint curve as the fill, so the line sits exactly on the snow's edge.
        val outline = paths.pileOutline.apply { reset() }
        var drawing = false
        for (b in 1 until pile.size) {
            val px = xOf(b - 1)
            val py = topOf(b - 1)
            if (pile[b] > visible || pile[b - 1] > visible) {
                if (!drawing) {
                    // Start where the fill's curve enters bin b-1: the midpoint from the bin before it.
                    if (b >= 2) outline.moveTo((xOf(b - 2) + px) / 2f, (topOf(b - 2) + py) / 2f)
                    else outline.moveTo(px, py)
                }
                outline.quadraticTo(px, py, (px + xOf(b)) / 2f, (py + topOf(b)) / 2f)
                drawing = true
            } else {
                drawing = false
            }
        }
        drawPath(outline, edge, style = Stroke(width = 1.2f * density))
    }
}

private fun pileFill(darkTheme: Boolean) = Color.White.copy(alpha = if (darkTheme) 0.96f else 1f)

private fun pileEdge(darkTheme: Boolean, snowColor: Color) =
    if (darkTheme) Color(0x33000000) else snowColor.copy(alpha = 0.9f)

/** Clumps of snow knocked or slid off the bar, drawn like the pile they came from. */
private fun DrawScope.drawChunks(sim: ThemeEffectsSimulation, darkTheme: Boolean, snowColor: Color) {
    val fill = pileFill(darkTheme)
    val edge = pileEdge(darkTheme, snowColor)
    for (c in sim.chunks) {
        drawCircle(fill, c.radius, Offset(c.x, c.y))
        drawCircle(edge, c.radius, Offset(c.x, c.y), style = Stroke(width = 1f * density))
    }
}

private fun DrawScope.drawStringLights(
    sim: ThemeEffectsSimulation,
    lights: KKCStringLightsEffect,
    header: EffectsRect,
    timeSec: Float,
    twinkle: Boolean,
    paths: NightSkyPaths
) {
    if (lights.colors.isEmpty()) return
    val spacing = lights.spacingDp * density
    fun wireY(x: Float): Float = StringLightsLayout.wireY(x, header, spacing, density)

    // Wire: sampled along the swags.
    val wire = paths.wire
    if (paths.wireHeader != header || paths.wireSpacing != spacing) {
        paths.wireHeader = header
        paths.wireSpacing = spacing
        wire.reset()
        var x = header.left
        wire.moveTo(x, wireY(x))
        val step = 6f * density
        while (x < header.right) {
            x = min(header.right, x + step)
            wire.lineTo(x, wireY(x))
        }
    }
    drawPath(wire, Color(0xFF26352B), style = Stroke(width = 1.6f * density))

    val bulbW = StringLightsLayout.BULB_W_DP * density
    val bulbH = StringLightsLayout.BULB_H_DP * density
    val cap = StringLightsLayout.CAP_DP * density
    val count = StringLightsLayout.bulbCount(header, spacing)
    for (index in 0 until count) {
        val x = StringLightsLayout.bulbX(index, header, spacing)
        val color = lights.colors[index % lights.colors.size]
        val twinkleGlow = if (twinkle) 0.55f + 0.45f * sin(timeSec * (1.6f + (index % 5) * 0.37f) + index * 2.1f) else 1f
        // A tap flashes the bulb to full and the flash runs down the string.
        val boost = sim.bulbBoost(index)
        val glow = twinkleGlow + (1f - twinkleGlow) * boost
        val top = wireY(x)
        val center = Offset(x, StringLightsLayout.bulbCenterY(index, header, spacing, density))
        drawCircle(color.copy(alpha = 0.28f * glow + 0.3f * boost), radius = bulbH * (1.15f + 0.9f * boost), center = center)
        drawRoundRect(
            color = Color(0xFF3A3F3A),
            topLeft = Offset(x - bulbW * 0.35f, top),
            size = Size(bulbW * 0.7f, 3.5f * density),
            cornerRadius = CornerRadius(1f * density)
        )
        drawOval(
            color = lerpToWhite(color, 0.15f * glow + 0.35f * boost).copy(alpha = 0.75f + 0.25f * glow),
            topLeft = Offset(x - bulbW / 2f, top + cap),
            size = Size(bulbW, bulbH)
        )
        drawCircle(Color.White.copy(alpha = 0.55f * glow), radius = 1.3f * density, center = center + Offset(-1.2f * density, -1.8f * density))
    }
}

/**
 * The extras' particles: burst and flurry snow like the falling flakes, the sleigh's trail as
 * little gold sparkles, and a tapped bulb's twinkles as small white stars.
 */
private fun DrawScope.drawParticles(sim: ThemeEffectsSimulation, snowColor: Color, darkTheme: Boolean) {
    val p = sim.particles
    val gold = if (darkTheme) Color(0xFFFFE08A) else Color(0xFFE0A100)
    for (i in 0 until p.count) {
        val a = p.alpha(i)
        val c = Offset(p.x[i], p.y[i])
        when (p.kind[i]) {
            EffectsParticles.Kind.PUFF, EffectsParticles.Kind.FLURRY ->
                drawCircle(snowColor.copy(alpha = snowColor.alpha * a), p.radius[i], c)
            EffectsParticles.Kind.TRAIL -> drawStar(c, p.radius[i] * 1.8f, gold.copy(alpha = a))
            EffectsParticles.Kind.TWINKLE -> drawStar(c, p.radius[i] * 1.6f, Color.White.copy(alpha = a))
            null -> Unit
        }
    }
}

/**
 * Santa's sleigh and reindeer, drawn from shapes facing right at ([x], [y]) (the sleigh's middle)
 * and mirrored when [direction] is -1. About 150 dp long: Dasher and friends lead, with a red-nosed
 * reindeer out front.
 */
private fun DrawScope.drawSleigh(x: Float, y: Float, direction: Float, timeSec: Float) {
    val d = density
    fun p(dx: Float, dy: Float) = Offset(x + dx * d, y + dy * d)
    scale(scaleX = direction, scaleY = 1f, pivot = Offset(x, y)) {
        val reins = Color(0xFF8D6E63)
        val deer = Color(0xFF7B5034)
        val deerDark = Color(0xFF5A3A24)
        val antler = Color(0xFFD7BFA0)
        // Reindeer: three, galloping a little out of step.
        val deerAt = floatArrayOf(40f, 72f, 104f)
        for ((k, dx) in deerAt.withIndex()) {
            val bob = sin(timeSec * 11f + k * 1.3f) * 1.5f
            val stride = sin(timeSec * 11f + k * 1.3f)
            // Reins from the sleigh's front to each harness.
            drawLine(reins, p(17f, -4f), p(dx - 6f, -3f + bob), strokeWidth = 1.1f * d)
            // Legs: front and back pairs swing opposite ways.
            for ((lx, sign) in listOf(5f to 1f, -6f to -1f)) {
                drawLine(deerDark, p(dx + lx, 2f + bob), p(dx + lx + 4f * stride * sign, 11f + bob), strokeWidth = 1.6f * d)
                drawLine(deerDark, p(dx + lx - 2f, 2f + bob), p(dx + lx - 2f - 4f * stride * sign, 10.5f + bob), strokeWidth = 1.6f * d)
            }
            drawOval(deer, topLeft = p(dx - 10f, -4f + bob), size = Size(20f * d, 8.5f * d))
            // Neck and head.
            drawLine(deer, p(dx + 7f, -1f + bob), p(dx + 11f, -8f + bob), strokeWidth = 3.4f * d)
            drawOval(deer, topLeft = p(dx + 9f, -11f + bob), size = Size(8f * d, 5f * d))
            // Antlers.
            drawLine(antler, p(dx + 11f, -11f + bob), p(dx + 8f, -17f + bob), strokeWidth = 1.1f * d)
            drawLine(antler, p(dx + 9.5f, -14f + bob), p(dx + 6f, -15f + bob), strokeWidth = 1.1f * d)
            drawLine(antler, p(dx + 13f, -11f + bob), p(dx + 14f, -17f + bob), strokeWidth = 1.1f * d)
            // The lead reindeer's nose glows red.
            if (k == deerAt.lastIndex) {
                val glow = 0.6f + 0.4f * sin(timeSec * 6f)
                drawCircle(Color(0xFFFF5252).copy(alpha = 0.35f * glow), 4.5f * d, p(dx + 17f, -8.5f + bob))
                drawCircle(Color(0xFFE53935), 1.8f * d, p(dx + 17f, -8.5f + bob))
            } else {
                drawCircle(deerDark, 1.2f * d, p(dx + 17f, -8.5f + bob))
            }
        }
        // Runner: gold, curling up at the front.
        val runner = Path().apply {
            moveTo(x - 20f * d, y + 11f * d)
            lineTo(x + 14f * d, y + 11f * d)
            quadraticTo(x + 22f * d, y + 11f * d, x + 21f * d, y + 4f * d)
        }
        drawPath(runner, Color(0xFFFFC107), style = Stroke(width = 1.8f * d))
        drawLine(Color(0xFFFFC107), p(-12f, 8f), p(-12f, 11f), strokeWidth = 1.5f * d)
        drawLine(Color(0xFFFFC107), p(8f, 8f), p(8f, 11f), strokeWidth = 1.5f * d)
        // Sack of presents behind Santa.
        drawCircle(Color(0xFF8D6E63), 6.5f * d, p(-13f, -8f))
        drawCircle(Color(0xFF2E7D32), 2.6f * d, p(-15f, -14f))
        // Santa: red coat, white trim and beard, red hat.
        drawCircle(Color(0xFFD32F2F), 6.5f * d, p(-2f, -9f))
        drawCircle(Color(0xFFFFE0C7), 3.2f * d, p(0f, -17.5f))
        drawCircle(Color.White, 2.8f * d, p(0.8f, -15f))
        val hat = Path().apply {
            moveTo(x - 3.5f * d, y - 19.5f * d)
            lineTo(x + 3.5f * d, y - 19.5f * d)
            lineTo(x - 5f * d, y - 25f * d)
            close()
        }
        drawPath(hat, Color(0xFFD32F2F))
        drawCircle(Color.White, 1.4f * d, p(-5f, -25f))
        drawLine(Color.White, p(-3.8f, -19.6f), p(3.8f, -19.6f), strokeWidth = 1.6f * d)
        // Sleigh body: red, high at the back, with a gold curl at the front.
        val body = Path().apply {
            moveTo(x - 20f * d, y - 12f * d)
            quadraticTo(x - 22f * d, y + 8f * d, x - 8f * d, y + 8f * d)
            lineTo(x + 10f * d, y + 8f * d)
            quadraticTo(x + 18f * d, y + 8f * d, x + 17f * d, y - 3f * d)
            lineTo(x + 10f * d, y - 3f * d)
            lineTo(x - 13f * d, y - 3f * d)
            quadraticTo(x - 15f * d, y - 9f * d, x - 20f * d, y - 12f * d)
            close()
        }
        drawPath(body, Color(0xFFC62828))
        drawPath(body, Color(0xFFFFC107), style = Stroke(width = 1.1f * d))
    }
}

/** A short sleigh-bell sound for tapped lights, loaded only when the theme asks for it. */
private class Jingle(private val pool: SoundPool, private val soundId: Int) {
    @Volatile var loaded = false
    fun play() {
        if (loaded) pool.play(soundId, JINGLE_VOLUME, JINGLE_VOLUME, 1, 0, 1f)
    }
}

@Composable
private fun rememberJingle(context: Context, enabled: Boolean): Jingle? {
    var jingle by remember { mutableStateOf<Jingle?>(null) }
    DisposableEffect(enabled, context) {
        if (!enabled) {
            jingle = null
            return@DisposableEffect onDispose { }
        }
        val pool = SoundPool.Builder()
            .setMaxStreams(2)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .build()
        val made = Jingle(pool, pool.load(context, R.raw.jingle, 1))
        pool.setOnLoadCompleteListener { _, _, status -> made.loaded = status == 0 }
        jingle = made
        onDispose {
            jingle = null
            pool.release()
        }
    }
    return jingle
}

private fun DrawScope.drawSparkles(sim: ThemeEffectsSimulation, sparkles: KKCSparklesEffect, darkTheme: Boolean, timeSec: Float) {
    val base = if (darkTheme) sparkles.darkColor else sparkles.lightColor
    for (i in sim.sparkleX.indices) {
        val phase = sim.sparklePhase[i]
        val wave = sin((timeSec * SPARKLE_RATE + phase) * TAU)
        if (wave <= 0f) continue
        val a = wave.toDouble().pow(3.0).toFloat()
        val r = (2.5f + 3.5f * phase) * density * (0.6f + 0.4f * a)
        val c = Offset(sim.sparkleX[i], sim.sparkleY[i])
        val color = base.copy(alpha = base.alpha * a)
        rotate(degrees = phase * 45f, pivot = c) {
            drawStar(c, r, color)
        }
    }
}

private fun DrawScope.drawStar(center: Offset, radius: Float, color: Color) {
    val inner = radius * 0.22f
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + inner, center.y - inner)
        lineTo(center.x + radius, center.y)
        lineTo(center.x + inner, center.y + inner)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - inner, center.y + inner)
        lineTo(center.x - radius, center.y)
        lineTo(center.x - inner, center.y - inner)
        close()
    }
    drawPath(path, color)
}

private fun lerpToWhite(c: Color, t: Float): Color = Color(
    red = c.red + (1f - c.red) * t,
    green = c.green + (1f - c.green) * t,
    blue = c.blue + (1f - c.blue) * t,
    alpha = c.alpha
)

private const val TAU = 6.2831855f
/** Snow thinner than this isn't drawn, so a bare bar shows no white line. */
private const val PILE_VISIBLE_DP = 0.3f
/** A finished sheet's burst comes from the tap that finished it, if that tap was this recent. */
private const val BURST_TAP_WINDOW_MS = 2_000L
private const val JINGLE_VOLUME = 0.6f
private const val SPARKLE_RATE = 0.35f
