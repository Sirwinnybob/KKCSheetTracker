package com.kkc.sheettracker.ui.effects

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import com.kkc.sheettracker.perf.ThemeEffectsSignal
import com.kkc.sheettracker.ui.components.LocalIdlePhase
import com.kkc.sheettracker.ui.components.LocalLowEndMode
import com.kkc.sheettracker.ui.theme.KKCSparklesEffect
import com.kkc.sheettracker.ui.theme.KKCStringLightsEffect
import com.kkc.sheettracker.ui.theme.KKCThemeEffects
import kotlinx.coroutines.delay
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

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
    Box(modifier = Modifier.fillMaxSize(), propagateMinConstraints = true) {
        CompositionLocalProvider(LocalThemeEffectsAnchors provides anchors.takeIf { allowed }) {
            content()
        }
        if (allowed) {
            ThemeEffectsLayer(
                effects = effects,
                darkTheme = darkTheme,
                webViewShowing = lowEnd.webViewBlurSuppressed,
                anchors = anchors,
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
    msSinceInteraction: () -> Long
) {
    val idlePhase by LocalIdlePhase.current.collectAsState()
    val density = LocalDensity.current.density
    val readIdleMs by rememberUpdatedState(msSinceInteraction)
    val sim = remember { ThemeEffectsSimulation() }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var mode by remember { mutableStateOf(ThemeEffectsMode.OFF) }
    // Bumped once per animated frame; only the Canvas's draw block reads it, so frames redraw the
    // layer without recomposing anything.
    var frame by remember { mutableLongStateOf(0L) }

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

    // Frame loop: at most 60 fps; stops entirely when nothing moves.
    LaunchedEffect(mode, effects, size, density) {
        if (mode == ThemeEffectsMode.OFF || size == IntSize.Zero) {
            sim.reset()
            frame++
            return@LaunchedEffect
        }
        sim.configure(effects.snow, effects.sparkles?.count ?: 0, size.width.toFloat(), size.height.toFloat(), density)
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
                        navKey = anchors.navKey
                    )
                    frame = now
                    ThemeEffectsSignal.noteFrame()
                }
            }
        }
        // Settled (resting, everything landed): one last draw of the still scene.
        frame++
    }

    if (mode == ThemeEffectsMode.OFF) return
    val snowColor = effects.snow?.let { if (darkTheme) it.darkColor else it.lightColor } ?: Color.White
    Canvas(modifier = Modifier.fillMaxSize().onSizeChanged { size = it }) {
        // Reading the frame counter here redraws this layer on every animated frame.
        if (frame == Long.MIN_VALUE) return@Canvas
        val t = sim.timeSec
        effects.sparkles?.let { drawSparkles(sim, it, darkTheme, t) }
        // Flakes and falling clumps pass behind the navbar, never over it.
        val bar = sim.barRect
        if (bar != null) {
            val barShape = Path().apply {
                val r = min(ThemeEffectsSimulation.NAVBAR_CORNER_DP * density, bar.height / 2f)
                addRoundRect(RoundRect(bar.left, bar.top, bar.right, bar.bottom, CornerRadius(r, r)))
            }
            clipPath(barShape, clipOp = ClipOp.Difference) {
                drawFlakes(sim, snowColor)
                drawChunks(sim, darkTheme, snowColor)
            }
        } else {
            drawFlakes(sim, snowColor)
            drawChunks(sim, darkTheme, snowColor)
        }
        drawPile(sim, darkTheme, snowColor)
        val header = anchors.header
        val lights = effects.stringLights
        if (lights != null && header != null) drawStringLights(lights, header, t, lights.twinkle)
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
private fun DrawScope.drawPile(sim: ThemeEffectsSimulation, darkTheme: Boolean, snowColor: Color) {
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
        val body = Path().apply {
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
        val outline = Path()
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
    lights: KKCStringLightsEffect,
    header: EffectsRect,
    timeSec: Float,
    twinkle: Boolean
) {
    if (lights.colors.isEmpty()) return
    val spacing = lights.spacingDp * density
    val swag = spacing * BULBS_PER_SWAG
    val sag = SAG_DP * density
    val y0 = header.bottom - 1f * density
    fun wireY(x: Float): Float {
        val u = (((x - header.left) % swag) + swag) % swag / swag
        return y0 + sag * 4f * u * (1f - u)
    }

    // Wire: sampled along the swags.
    val wire = Path().apply {
        var x = header.left
        moveTo(x, wireY(x))
        val step = 6f * density
        while (x < header.right) {
            x = min(header.right, x + step)
            lineTo(x, wireY(x))
        }
    }
    drawPath(wire, Color(0xFF26352B), style = Stroke(width = 1.6f * density))

    var index = 0
    var x = header.left + spacing / 2f
    while (x < header.right) {
        val color = lights.colors[index % lights.colors.size]
        val glow = if (twinkle) 0.55f + 0.45f * sin(timeSec * (1.6f + (index % 5) * 0.37f) + index * 2.1f) else 1f
        val top = wireY(x)
        val bulbW = 6.5f * density
        val bulbH = 10f * density
        val center = Offset(x, top + 3f * density + bulbH / 2f)
        drawCircle(color.copy(alpha = 0.28f * glow), radius = bulbH * 1.15f, center = center)
        drawRoundRect(
            color = Color(0xFF3A3F3A),
            topLeft = Offset(x - bulbW * 0.35f, top),
            size = Size(bulbW * 0.7f, 3.5f * density),
            cornerRadius = CornerRadius(1f * density)
        )
        drawOval(
            color = lerpToWhite(color, 0.15f * glow).copy(alpha = 0.75f + 0.25f * glow),
            topLeft = Offset(x - bulbW / 2f, top + 3f * density),
            size = Size(bulbW, bulbH)
        )
        drawCircle(Color.White.copy(alpha = 0.55f * glow), radius = 1.3f * density, center = center + Offset(-1.2f * density, -1.8f * density))
        index++
        x += spacing
    }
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
private const val BULBS_PER_SWAG = 3f
private const val SAG_DP = 10f
private const val SPARKLE_RATE = 0.35f
