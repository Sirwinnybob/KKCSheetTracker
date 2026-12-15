package com.kkc.sheettracker.ui.snowball

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import com.kkc.sheettracker.data.snowball.SnowballIconCode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

/*
 * Themed snowball icons: one look per theme, from the mockups Winston approved on Dec 15, 2026
 * (Hours Tracker's 15 themes, KKC's Christmas and rain themes, and the NFL team themes in each
 * team's colours). Kept in step with the other app's copy of this file.
 *
 * Every look is drawn from circles, arcs, short paths and gradients, with radial fades in place of
 * blur so older tablets draw them the same. [r] is the ball's radius; a few looks reach a little
 * past it (sparkles, a pom-pom, speed lines), so give the icon its usual 22-30 dp box and draw at
 * about 0.75 of half the box (see [drawThemedSnowballIn]).
 */

/** The look of the snowballs this person throws, set once near the top of each app. */
val LocalSnowballIcon = staticCompositionLocalOf { SnowballIconCode.Classic }

/** The themed snowball as a little picture: this person's own look unless [look] says otherwise. */
@Composable
fun ThemedSnowballIcon(modifier: Modifier = Modifier, look: SnowballIconCode = LocalSnowballIcon.current, mono: Color? = null) {
    Canvas(modifier) { drawThemedSnowballIn(look, mono = mono) }
}

/**
 * Draws [code]'s snowball filling a box of [boxSize] at [topLeft] (default: the whole DrawScope),
 * leaving room for the bits that reach past the ball.
 */
fun DrawScope.drawThemedSnowballIn(code: SnowballIconCode, a: Float = 1f, mono: Color? = null) {
    drawThemedSnowball(code, center, size.minDimension / 2f * 0.74f, a, mono)
}

/**
 * Draws [code]'s snowball centred on [c] with ball radius [r] at alpha [a]. [mono] draws the
 * look's flat one-colour version (LCARS shop blocks draw their art in black).
 */
fun DrawScope.drawThemedSnowball(code: SnowballIconCode, c: Offset, r: Float, a: Float = 1f, mono: Color? = null) {
    if (r <= 0f || a <= 0.001f) return
    if (a < 0.999f) {
        val box = Rect(c.x - r * 2f, c.y - r * 2f, c.x + r * 2f, c.y + r * 2f)
        drawIntoCanvas { it.saveLayer(box, Paint().apply { alpha = a }) }
        drawLook(code, c.x, c.y, r, mono)
        drawIntoCanvas { it.restore() }
    } else {
        drawLook(code, c.x, c.y, r, mono)
    }
}

private fun DrawScope.drawLook(code: SnowballIconCode, cx: Float, cy: Float, r: Float, mono: Color?) {
    if (mono != null) return monoBall(cx, cy, r, mono, code.style == SnowballIconCode.LCARS)
    when (code.style) {
        SnowballIconCode.SUNRISE -> sunrise(cx, cy, r)
        SnowballIconCode.SUNSET -> sunset(cx, cy, r)
        SnowballIconCode.TWILIGHT -> twilight(cx, cy, r, code.dark)
        SnowballIconCode.OCEAN -> ocean(cx, cy, r)
        SnowballIconCode.DAYBREAK -> daybreak(cx, cy, r)
        SnowballIconCode.RED -> red(cx, cy, r)
        SnowballIconCode.HACKER -> hacker(cx, cy, r, code.dark)
        SnowballIconCode.LCARS -> lcars(cx, cy, r)
        SnowballIconCode.HOLOGRAM -> hologram(cx, cy, r)
        SnowballIconCode.RETRO -> retro(cx, cy, r)
        SnowballIconCode.SILENT_NIGHT -> silentNight(cx, cy, r)
        SnowballIconCode.SWEATER -> sweater(cx, cy, r)
        SnowballIconCode.OREGON_RAIN -> oregonRain(cx, cy, r)
        SnowballIconCode.HOLLY -> holly(cx, cy, r)
        SnowballIconCode.PEPPERMINT -> peppermint(cx, cy, r)
        SnowballIconCode.WHITE_CHRISTMAS -> whiteChristmas(cx, cy, r)
        SnowballIconCode.FOOTBALL -> football(cx, cy, r, Color(code.color), Color(code.color2))
        else -> classic(cx, cy, r, Color(code.color))
    }
}

// ------------------------------------------------------------------ shared pieces

private fun hex(v: Long, alpha: Float = 1f) = Color(v).copy(alpha = alpha)

/** A filled circle with a soft edge [feather] wide (a radial fade stands in for blur). */
private fun DrawScope.soft(color: Color, alpha: Float, x: Float, y: Float, r: Float, feather: Float) {
    val outer = r + feather
    if (outer <= 0f) return
    val inner = ((r - feather) / outer).coerceIn(0f, 0.99f)
    drawCircle(
        Brush.radialGradient(
            0f to color.copy(alpha = alpha), inner to color.copy(alpha = alpha), 1f to color.copy(alpha = 0f),
            center = Offset(x, y), radius = outer
        ),
        outer, Offset(x, y)
    )
}

private fun circlePath(x: Float, y: Float, r: Float) = Path().apply { addOval(Rect(x - r, y - r, x + r, y + r)) }

/** Packed lumps on the ball: (angle, distance, radius) as fractions of the ball radius. */
private val LUMPS = listOf(
    Triple(0.6f, 0.62f, 0.10f), Triple(1.9f, 0.35f, 0.08f), Triple(2.7f, 0.66f, 0.12f), Triple(3.6f, 0.22f, 0.09f),
    Triple(4.3f, 0.58f, 0.07f), Triple(5.2f, 0.44f, 0.11f), Triple(5.9f, 0.70f, 0.08f)
)

private fun DrawScope.ball(
    cx: Float, cy: Float, r: Float,
    light: Color = Color.White, mid: Color = hex(0xFFEAF2F8), shade: Color = hex(0xFFAFC3D4),
    shadow: Color = hex(0xFF55708A), shadowA: Float = 0.30f, lumps: Boolean = true,
    lightDx: Float = -0.32f, lightDy: Float = -0.36f
) {
    soft(shadow, shadowA, cx + r * 0.10f, cy + r * 0.16f, r, r * 0.10f)
    drawCircle(
        Brush.radialGradient(0f to light, 0.45f to mid, 1f to shade, center = Offset(cx + lightDx * r, cy + lightDy * r), radius = r * 1.55f),
        r, Offset(cx, cy)
    )
    if (lumps) {
        LUMPS.forEach { (ang, d, rr) ->
            val x = cx + cos(ang) * d * r
            val y = cy + sin(ang) * d * r
            drawCircle(shade.copy(alpha = 0.55f), rr * r, Offset(x + rr * r * 0.25f, y + rr * r * 0.35f))
            drawCircle(light.copy(alpha = 0.85f), rr * r * 0.75f, Offset(x - rr * r * 0.15f, y - rr * r * 0.2f))
        }
    }
    soft(Color.White, 0.9f, cx + lightDx * r * 0.9f, cy + lightDy * r * 0.9f, r * 0.16f, r * 0.05f)
}

/** Four-point twinkle. */
private fun DrawScope.sparkle(x: Float, y: Float, s: Float, color: Color, thin: Float = 0.16f) {
    val p = Path().apply {
        moveTo(x, y - s)
        quadraticTo(x + s * thin, y - s * thin, x + s, y)
        quadraticTo(x + s * thin, y + s * thin, x, y + s)
        quadraticTo(x - s * thin, y + s * thin, x - s, y)
        quadraticTo(x - s * thin, y - s * thin, x, y - s)
        close()
    }
    drawPath(p, color)
}

private fun DrawScope.flake(x: Float, y: Float, s: Float, color: Color, w: Float = max(1f, s * 0.18f)) {
    for (k in 0 until 3) {
        val ang = k * PI.toFloat() / 3f
        val dx = cos(ang) * s
        val dy = sin(ang) * s
        drawLine(color, Offset(x - dx, y - dy), Offset(x + dx, y + dy), w, StrokeCap.Round)
        for (sgn in intArrayOf(-1, 1)) {
            val bx = x + dx * 0.55f * sgn
            val by = y + dy * 0.55f * sgn
            for (t in intArrayOf(-1, 1)) {
                val aa = ang + t * PI.toFloat() / 4f + if (sgn < 0) PI.toFloat() else 0f
                drawLine(color, Offset(bx, by), Offset(bx + cos(aa) * s * 0.32f, by + sin(aa) * s * 0.32f), w, StrokeCap.Round)
            }
        }
    }
}

private fun DrawScope.streaks(cx: Float, cy: Float, r: Float, color: Color, alpha: Float) {
    for (i in 0 until 3) {
        val y = cy - r * 0.45f + i * r * 0.45f
        val x0 = cx - r * (1.25f + 0.15f * (i % 2))
        drawLine(color.copy(alpha = alpha * (1f - 0.2f * i)), Offset(x0 - r * (0.55f - 0.12f * i), y), Offset(x0, y), r * 0.11f, StrokeCap.Round)
    }
}

private fun DrawScope.sparkles(cx: Float, cy: Float, r: Float, color: Color, spots: FloatArray) {
    for (k in spots.indices step 3) sparkle(cx + spots[k] * r, cy + spots[k + 1] * r, spots[k + 2] * r, color)
}

/** Even scatter of dots over the ball (gold dust, glitter): (angle, distance 0..1, size). */
private val DUST = List(30) { i ->
    val golden = 2.39996f
    Triple(i * golden, kotlin.math.sqrt((i + 0.5f) / 30f) * 0.95f, 0.015f + 0.03f * ((i * 7) % 10) / 10f)
}

// ------------------------------------------------------------------ the looks

/** Standard / KKC default: the packed ball mid-throw, the theme accent in its speed lines. */
private fun DrawScope.classic(cx: Float, cy: Float, r: Float, accent: Color) {
    streaks(cx, cy, r, accent, 0.75f)
    ball(cx, cy, r)
    for ((dx, dy, rr) in listOf(Triple(-1.12f, 0.55f, 0.09f), Triple(-1.38f, 0.05f, 0.07f), Triple(-1.0f, -0.72f, 0.06f))) {
        drawCircle(hex(0xFFE9F1F7), rr * r, Offset(cx + dx * r, cy + dy * r))
    }
}

/** Sunrise: warm sun peeking up behind the ball. */
private fun DrawScope.sunrise(cx: Float, cy: Float, r: Float) {
    val sx = cx + r * 0.62f
    val sy = cy - r * 0.55f
    for (i in 0 until 9) {
        val ang = Math.toRadians(-160.0 + i * 20).toFloat()
        drawLine(hex(0xFFFFB347), Offset(sx + cos(ang) * r * 0.62f, sy + sin(ang) * r * 0.62f),
            Offset(sx + cos(ang) * r * 0.92f, sy + sin(ang) * r * 0.92f), r * 0.09f, StrokeCap.Round)
    }
    drawCircle(Brush.radialGradient(0f to hex(0xFFFFE08A), 1f to hex(0xFFFF8C00), center = Offset(sx, sy), radius = r * 0.5f), r * 0.5f, Offset(sx, sy))
    ball(cx - r * 0.08f, cy + r * 0.08f, r * 0.9f, light = hex(0xFFFFFDF6), mid = hex(0xFFFFEEDC), shade = hex(0xFFE9B48C),
        shadow = hex(0xFFB8682A), lightDx = 0.30f, lightDy = -0.38f)
    soft(hex(0xFFFFC78A), 0.35f, cx + r * 0.2f, cy - r * 0.2f, r * 0.3f, r * 0.2f)
}

/** Sunset: dusky ball with a hot pink / orange rim and embers. */
private fun DrawScope.sunset(cx: Float, cy: Float, r: Float) {
    soft(Color.Black, 0.45f, cx + r * 0.1f, cy + r * 0.16f, r, r * 0.12f)
    drawCircle(Brush.radialGradient(0f to Color.White, 0.5f to hex(0xFFF1DCE8), 1f to hex(0xFF9C6A92),
        center = Offset(cx - r * 0.35f, cy + r * 0.1f), radius = r * 1.5f), r, Offset(cx, cy))
    val crescent = Path().apply { op(circlePath(cx, cy, r), circlePath(cx - r * 0.16f, cy + r * 0.08f, r), PathOperation.Difference) }
    drawPath(crescent, Brush.linearGradient(0f to hex(0xFFFF9E5E), 1f to hex(0xFFE91E63), start = Offset(cx, cy - r), end = Offset(cx + r, cy + r)))
    sparkles(cx, cy, r, hex(0xFFFFB38A), floatArrayOf(1.05f, -0.95f, 0.22f, 1.32f, -0.35f, 0.13f, -0.95f, -0.9f, 0.12f))
}

/** Twilight / Midnight: lavender ball, crescent moon, stars. */
private fun DrawScope.twilight(cx: Float, cy: Float, r: Float, dark: Boolean) {
    ball(cx, cy, r, mid = hex(0xFFEFE6FB), shade = hex(if (dark) 0xFF7A5EA8 else 0xFFA98BD1), shadow = hex(0xFF3A2466), shadowA = 0.45f)
    val mx = cx + r * 0.62f
    val my = cy - r * 0.66f
    val moon = Path().apply { op(circlePath(mx, my, r * 0.34f), circlePath(mx + r * 0.15f, my - r * 0.1f, r * 0.29f), PathOperation.Difference) }
    soft(hex(0xFFFFE9A8), 0.35f, mx, my, r * 0.34f, r * 0.12f)
    drawPath(moon, hex(0xFFFFE9A8))
    sparkles(cx, cy, r, hex(if (dark) 0xFFE7D6FF else 0xFFC9A6F0), floatArrayOf(-1.02f, -0.78f, 0.2f, 1.15f, 0.35f, 0.14f, -0.75f, 1.0f, 0.11f))
}

/** Isle / Ocean: the ball riding a curling wave of sea foam. */
private fun DrawScope.ocean(cx: Float, cy: Float, r: Float) {
    ball(cx + r * 0.05f, cy - r * 0.18f, r * 0.86f, mid = hex(0xFFE8FAF8), shade = hex(0xFF8FD3CB), shadow = hex(0xFF0A5A55))
    fun Path.crest() {
        moveTo(cx - r * 1.25f, cy + r * 0.55f)
        cubicTo(cx - r * 0.7f, cy + r * 0.2f, cx - r * 0.15f, cy + r * 0.75f, cx + r * 0.35f, cy + r * 0.45f)
        cubicTo(cx + r * 0.75f, cy + r * 0.2f, cx + r * 1.15f, cy + r * 0.25f, cx + r * 1.25f, cy + r * 0.62f)
    }
    val wave = Path().apply { crest(); lineTo(cx + r * 1.25f, cy + r * 1.08f); lineTo(cx - r * 1.25f, cy + r * 1.08f); close() }
    val lip = Path().apply { crest() }
    val clip = Path().apply { addOval(Rect(cx - r * 1.3f, cy - r * 1.6f, cx + r * 1.3f, cy + r * 1.12f)) }
    clipPath(clip) {
        drawPath(wave, Brush.linearGradient(0f to hex(0xFF1DD3B8), 1f to hex(0xFF00897B), start = Offset(cx, cy + r * 0.3f), end = Offset(cx, cy + r * 1.1f)))
        drawPath(lip, Color.White, style = Stroke(r * 0.13f, cap = StrokeCap.Round))
    }
    for ((dx, dy, rr) in listOf(Triple(0.95f, 0.12f, 0.08f), Triple(1.15f, -0.05f, 0.05f), Triple(-1.05f, 0.25f, 0.06f))) {
        drawCircle(hex(0xFFE0FFFA), rr * r, Offset(cx + dx * r, cy + dy * r))
    }
}

/** Daybreak: gold-dusted ball with a gilded glint and gold sparkles. */
private fun DrawScope.daybreak(cx: Float, cy: Float, r: Float) {
    ball(cx, cy, r, mid = hex(0xFFFBF3E0), shade = hex(0xFFD9C08A), shadow = hex(0xFF7A6020), shadowA = 0.35f)
    clipPath(circlePath(cx, cy, r)) {
        DUST.take(26).forEach { (ang, d, s) -> drawCircle(hex(0xFFD4AF37, 0.85f), (s + 0.01f) * r, Offset(cx + cos(ang) * d * r, cy + sin(ang) * d * r)) }
    }
    drawArc(hex(0xFFE8C55A), 200f, 95f, false, Offset(cx - r * 1.18f, cy - r * 1.18f), Size(r * 2.36f, r * 2.36f), style = Stroke(r * 0.07f, cap = StrokeCap.Round))
    sparkles(cx, cy, r, hex(0xFFE3B92F), floatArrayOf(0.95f, -0.95f, 0.26f, -1.1f, 0.75f, 0.15f, 1.2f, 0.55f, 0.11f))
}

/** Red: a hardball snowball with red double stitching and red speed lines. */
private fun DrawScope.red(cx: Float, cy: Float, r: Float) {
    streaks(cx, cy, r, hex(0xFFCC0000), 0.85f)
    ball(cx, cy, r, mid = hex(0xFFF4ECEC), shade = hex(0xFFC7AAAA), shadow = hex(0xFF3A0A0A), shadowA = 0.45f)
    for (side in intArrayOf(-1, 1)) {
        val p0 = Offset(cx + side * r * 0.55f, cy - r * 0.82f)
        val p1 = Offset(cx + side * r * 0.15f, cy - r * 0.35f)
        val p2 = Offset(cx + side * r * 0.15f, cy + r * 0.35f)
        val p3 = Offset(cx + side * r * 0.55f, cy + r * 0.82f)
        drawPath(Path().apply { moveTo(p0.x, p0.y); cubicTo(p1.x, p1.y, p2.x, p2.y, p3.x, p3.y) }, hex(0xFFCC0000), style = Stroke(r * 0.05f, cap = StrokeCap.Round))
        for (i in 1..8) {
            val t = i / 9f
            val pos = cubicPoint(p0, p1, p2, p3, t)
            val tan = cubicTangent(p0, p1, p2, p3, t)
            val len = hypot(tan.x, tan.y).takeIf { it > 0f } ?: 1f
            val ax = tan.x / len
            val ay = tan.y / len
            val nx = -ay
            val ny = ax
            for (s2 in intArrayOf(-1, 1)) {
                drawLine(hex(0xFFE11D1D), Offset(pos.x + nx * s2 * r * 0.03f, pos.y + ny * s2 * r * 0.03f),
                    Offset(pos.x + nx * s2 * r * 0.13f - ax * r * 0.06f, pos.y + ny * s2 * r * 0.13f - ay * r * 0.06f), r * 0.045f, StrokeCap.Round)
            }
        }
    }
}

internal fun cubicPoint(p0: Offset, p1: Offset, p2: Offset, p3: Offset, t: Float): Offset {
    val u = 1 - t
    return p0 * (u * u * u) + p1 * (3 * u * u * t) + p2 * (3 * u * t * t) + p3 * (t * t * t)
}

internal fun cubicTangent(p0: Offset, p1: Offset, p2: Offset, p3: Offset, t: Float): Offset {
    val u = 1 - t
    return (p1 - p0) * (3 * u * u) + (p2 - p1) * (6 * u * t) + (p3 - p2) * (3 * t * t)
}

/** Hacker: a pixel-grid ball in terminal green, binary crumbs and a scanline. */
private fun DrawScope.hacker(cx: Float, cy: Float, r: Float, dark: Boolean) {
    val g = hex(if (dark) 0xFF00FF41 else 0xFF00AA00)
    val cell = r / 6f
    for (iy in -7..7) for (ix in -7..7) {
        val d = hypot(ix.toFloat(), iy.toFloat()) / 6.4f
        if (d > 1f) continue
        val edge = d >= 0.86f
        val shade = 1f - max(0f, (ix + iy) / 12f)
        val alpha = if (edge) 1f else (0.25f + 0.75f * shade) * 0.9f
        val sz = cell * if (edge) 0.92f else 0.78f
        drawRect(g.copy(alpha = alpha.coerceIn(0f, 1f)), Offset(cx + ix * cell - sz / 2, cy + iy * cell - sz / 2), Size(sz, sz))
    }
    drawRect(hex(0xFFB6FFC8, 0.8f), Offset(cx - r * 1.05f, cy - r * 0.12f), Size(r * 2.1f, cell * 0.35f))
    // binary crumbs, drawn as tiny pixel glyphs: 1, 0, 1
    val gl = g.copy(alpha = 0.8f)
    val u = r * 0.07f
    fun one(x: Float, y: Float) { drawRect(gl, Offset(x + u, y), Size(u, u * 5)); drawRect(gl, Offset(x, y + u * 0.6f), Size(u, u)) }
    fun zero(x: Float, y: Float) { drawRect(gl, Offset(x, y), Size(u * 3, u * 5), style = Stroke(u)) }
    one(cx - r * 1.62f, cy - r * 0.9f)
    zero(cx - r * 1.62f, cy + r * 0.2f)
    one(cx + r * 1.2f, cy + r * 0.8f)
}

/** LCARS: flat cream disc wrapped in segmented panel-coloured arcs, plus an elbow tab. */
private fun DrawScope.lcars(cx: Float, cy: Float, r: Float) {
    val cols = listOf(hex(0xFFFF9966), hex(0xFFCC99CC), hex(0xFF9999FF), hex(0xFFFFCC66))
    drawCircle(hex(0xFFF2E6D8), r * 0.62f, Offset(cx, cy))
    drawCircle(Color.White, r * 0.18f, Offset(cx - r * 0.2f, cy - r * 0.2f))
    lcarsBands(cx, cy, r, cols)
}

private fun DrawScope.lcarsBands(cx: Float, cy: Float, r: Float, cols: List<Color>) {
    val spans = listOf(195f to 70f, 272f to 58f, 337f to 40f, 20f to 85f, 112f to 75f)
    spans.forEachIndexed { i, (a0, sw) ->
        drawArc(cols[i % cols.size], a0, sw, false, Offset(cx - r * 0.86f, cy - r * 0.86f), Size(r * 1.72f, r * 1.72f), style = Stroke(r * 0.26f, cap = StrokeCap.Butt))
    }
    drawRect(cols[2 % cols.size], Offset(cx + r * 0.78f, cy - r * 1.12f), Size(r * 0.44f, r * 0.2f))
}

/** One flat colour (LCARS shop blocks draw their art in black on the block's colour). */
private fun DrawScope.monoBall(cx: Float, cy: Float, r: Float, color: Color, lcarsShape: Boolean) {
    if (lcarsShape) {
        drawCircle(color, r * 0.62f, Offset(cx, cy))
        lcarsBands(cx, cy, r, listOf(color))
    } else {
        drawCircle(color, r, Offset(cx, cy))
    }
}

/** Star Wars: a flickering blue hologram ball over a little projector. */
private fun DrawScope.hologram(cx: Float, cy: Float, r: Float) {
    val beam = Path().apply {
        moveTo(cx - r * 0.12f, cy + r * 1.28f); lineTo(cx + r * 0.12f, cy + r * 1.28f)
        lineTo(cx + r * 0.95f, cy + r * 0.2f); lineTo(cx - r * 0.95f, cy + r * 0.2f); close()
    }
    drawPath(beam, Brush.linearGradient(0f to hex(0xFF7FD8FF), 1f to hex(0xFF7FD8FF, 0f), start = Offset(cx, cy + r * 1.28f), end = Offset(cx, cy + r * 0.2f)))
    soft(hex(0xFF5BC8FF), 0.35f, cx, cy - r * 0.05f, r * 0.85f, r * 0.2f)
    val bc = Offset(cx, cy - r * 0.05f)
    drawCircle(Brush.radialGradient(0f to hex(0xFFE8FBFF), 0.5f to hex(0xFF8EDCFF), 1f to hex(0xFF2E7FBF), center = Offset(cx - r * 0.3f, cy - r * 0.35f), radius = r * 1.3f), r * 0.88f, bc)
    clipPath(circlePath(bc.x, bc.y, r * 0.88f)) {
        var y = cy - r
        while (y < cy + r) {
            drawRect(hex(0xFF0B2A44, 0.28f), Offset(cx - r, y), Size(r * 2, r * 0.05f))
            y += r * 0.14f
        }
        drawRect(hex(0xFFE8FBFF, 0.55f), Offset(cx - r, cy + r * 0.05f), Size(r * 2, r * 0.08f))
    }
    drawCircle(hex(0xFFFFE81F), r * 0.2f, Offset(cx, cy + r * 1.3f))
    drawCircle(hex(0xFFFFF8B0), r * 0.1f, Offset(cx, cy + r * 1.3f))
}

/** Retro (Win95): 14x14 pixel art, dithered shading, hard outline, a navy drag trail. */
internal val RETRO_ART = listOf(
    "....KKKKKK....",
    "..KKWWWWWWKK..",
    ".KWWWWWWWWLLK.",
    ".KWWHWWWWWLLK.",
    "KWWHHWWWWWWLLK",
    "KWWWWWWWLWWLLK",
    "KWWWWWWWWWLLLK",
    "KWLWWWWWWLLLBK",
    "KWWWWWWWLLLLBK",
    "KLWWWWWLLLLBBK",
    ".KLLWWLLLLBBK.",
    ".KLLLLLLLBBBK.",
    "..KKBBBBBBKK..",
    "....KKKKKK....",
)

internal fun retroPixel(ch: Char, i: Int, j: Int): Long? = when (ch) {
    'K' -> 0xFF000000
    'W' -> 0xFFFFFFFF
    'H' -> 0xFFE0F0FF
    'L' -> if ((i + j) % 2 == 0) 0xFFFFFFFF else 0xFFC0C0C0
    'B' -> if ((i + j) % 2 == 0) 0xFFC0C0C0 else 0xFF808080
    else -> null
}

private fun DrawScope.retro(cx: Float, cy: Float, r: Float) {
    val n = RETRO_ART.size
    val px = 2.3f * r / n
    val x0 = cx - px * n / 2
    val y0 = cy - px * n / 2
    RETRO_ART.forEachIndexed { j, row ->
        row.forEachIndexed { i, ch ->
            val c = retroPixel(ch, i, j) ?: return@forEachIndexed
            drawRect(Color(c), Offset(x0 + i * px, y0 + j * px), Size(px + 0.5f, px + 0.5f))
        }
    }
    for (k in 0 until 3) drawRect(hex(0xFF000080), Offset(x0 - px * (3 + k * 2), y0 + px * (4 + k * 3)), Size(px * 2, px))
}

/** Silent Night: moonlit ball with an ice-blue rim, a gold guiding star and falling flakes. */
private fun DrawScope.silentNight(cx: Float, cy: Float, r: Float) {
    soft(hex(0xFFBFE3FF), 0.25f, cx, cy, r * 0.95f, r * 0.25f)
    ball(cx, cy, r, mid = hex(0xFFE3EEFB), shade = hex(0xFF6E84B8), shadow = hex(0xFF000818), shadowA = 0.5f, lightDx = 0.35f, lightDy = -0.4f)
    drawCircle(hex(0xFFBFE3FF, 0.8f), r * 0.96f, Offset(cx, cy), style = Stroke(r * 0.07f))
    sparkle(cx + r * 0.88f, cy - r * 0.92f, r * 0.36f, hex(0xFFE8C873))
    drawCircle(hex(0xFFFFF6D6), r * 0.09f, Offset(cx + r * 0.88f, cy - r * 0.92f))
    for ((dx, dy, s) in listOf(Triple(-1.12f, -0.6f, 0.15f), Triple(-0.85f, 1.05f, 0.12f), Triple(1.15f, 0.7f, 0.1f))) {
        flake(cx + dx * r, cy + dy * r, s * r, hex(0xFFDDEBFF), r * 0.035f)
    }
}

/** Christmas Sweater: a hand-knit ball with a red and green band, a snowflake and a pom-pom. */
private fun DrawScope.sweater(cx: Float, cy: Float, r: Float) {
    soft(hex(0xFF4A1010), 0.35f, cx + r * 0.1f, cy + r * 0.16f, r, r * 0.1f)
    drawCircle(hex(0xFFF5EBDA), r, Offset(cx, cy))
    clipPath(circlePath(cx, cy, r)) {
        val sw = r * 0.18f
        val v = Path()
        val stroke = Stroke(sw * 0.32f, cap = StrokeCap.Round)
        var row = 0
        var y = cy - r
        while (y < cy + r + sw) {
            val band = kotlin.math.abs(y - cy) < r * 0.3f
            val col = when {
                band && row % 3 == 0 -> hex(0xFF1E6B3A)
                band -> hex(0xFFC62828)
                else -> hex(0xFFEADCC4)
            }
            var x = cx - r - sw + (row % 2) * sw / 2
            while (x < cx + r + sw) {
                v.reset(); v.moveTo(x, y); v.lineTo(x + sw / 2, y + sw * 0.75f); v.lineTo(x + sw, y)
                drawPath(v, col, style = stroke)
                x += sw
            }
            y += sw * 0.62f
            row++
        }
        flake(cx, cy, r * 0.22f, Color.White, r * 0.06f)
        drawCircle(Brush.radialGradient(0f to Color.Transparent, 0.7f to Color.Black.copy(alpha = 0.05f), 1f to hex(0xFF3A1A10, 0.35f),
            center = Offset(cx - r * 0.35f, cy - r * 0.4f), radius = r * 1.5f), r, Offset(cx, cy))
    }
    val px = cx + r * 0.05f
    val py = cy - r * 1.0f
    drawCircle(hex(0xFFC62828), r * 0.26f, Offset(px, py))
    for (k in 0 until 10) {
        val ang = k * 0.63f + 0.3f
        drawCircle(hex(0xFFE04848), r * 0.07f, Offset(px + cos(ang) * r * 0.2f, py + sin(ang) * r * 0.2f))
    }
}

/** Oregon Rain: a slushy, rain-wet ball beaded with drops, dripping, rain falling past. */
private fun DrawScope.oregonRain(cx: Float, cy: Float, r: Float) {
    soft(Color.Black, 0.45f, cx + r * 0.1f, cy + r * 0.16f, r, r * 0.12f)
    drawCircle(Brush.radialGradient(0f to hex(0xFFF3F7F8), 0.5f to hex(0xFFC7D3D9), 1f to hex(0xFF6E8290), center = Offset(cx - r * 0.3f, cy - r * 0.35f), radius = r * 1.6f), r, Offset(cx, cy))
    clipPath(circlePath(cx, cy, r)) {
        drawOval(Brush.radialGradient(0f to Color.White.copy(alpha = 0.55f), 0.7f to Color.White.copy(alpha = 0.4f), 1f to Color.White.copy(alpha = 0f),
            center = Offset(cx - r * 0.25f, cy - r * 0.65f), radius = r * 0.5f), Offset(cx - r * 0.75f, cy - r * 0.85f), Size(r, r * 0.4f))
    }
    for ((dx, dy, rr) in listOf(Triple(0.35f, -0.2f, 0.13f), Triple(-0.3f, 0.35f, 0.1f), Triple(0.55f, 0.45f, 0.08f), Triple(-0.55f, -0.15f, 0.07f))) {
        val x = cx + dx * r
        val y = cy + dy * r
        val d = rr * r
        drawCircle(hex(0xFF3A4E5C, 0.7f), d, Offset(x + d * 0.2f, y + d * 0.3f))
        drawCircle(Brush.radialGradient(0f to Color.White, 1f to hex(0xFF8FB4CC), center = Offset(x - d * 0.3f, y - d * 0.3f), radius = d * 1.3f), d, Offset(x, y))
        drawCircle(Color.White, d * 0.3f, Offset(x - d * 0.35f, y - d * 0.35f))
    }
    val bx = cx + r * 0.12f
    val by = cy + r * 0.97f
    val drip = Path().apply {
        moveTo(bx - r * 0.1f, by - r * 0.04f); quadraticTo(bx, by + r * 0.05f, bx, by + r * 0.18f)
        addOval(Rect(bx - r * 0.1f, by + r * 0.16f, bx + r * 0.1f, by + r * 0.36f))
    }
    drawPath(drip, hex(0xFF8FB8D6))
    drawCircle(Color.White, r * 0.03f, Offset(bx - r * 0.03f, by + r * 0.23f))
    for ((dx, dy) in listOf(-1.25f to -1.0f, -1.05f to -0.2f, 1.2f to -0.85f, 1.05f to 0.25f)) {
        drawLine(hex(0xFFA9C9E0, 0.85f), Offset(cx + dx * r, cy + dy * r), Offset(cx + dx * r - r * 0.1f, cy + dy * r + r * 0.38f), r * 0.05f, StrokeCap.Round)
    }
}

/** KKC Christmas Classic: the ball with a holly sprig on top. */
private fun DrawScope.holly(cx: Float, cy: Float, r: Float) {
    ball(cx, cy + r * 0.05f, r * 0.95f)
    val hx = cx + r * 0.1f
    val hy = cy - r * 0.72f
    val len = r * 0.62f
    val w = r * 0.24f
    val leaf = Path().apply {
        moveTo(hx, hy)
        cubicTo(hx + len * 0.25f, hy - w, hx + len * 0.45f, hy - w * 0.3f, hx + len * 0.55f, hy - w * 0.95f)
        cubicTo(hx + len * 0.7f, hy - w * 0.4f, hx + len * 0.85f, hy - w * 0.85f, hx + len, hy)
        cubicTo(hx + len * 0.85f, hy + w * 0.85f, hx + len * 0.7f, hy + w * 0.4f, hx + len * 0.55f, hy + w * 0.95f)
        cubicTo(hx + len * 0.45f, hy + w * 0.3f, hx + len * 0.25f, hy + w, hx, hy)
        close()
    }
    for (ang in floatArrayOf(-150f, -30f)) {
        rotate(ang, Offset(hx, hy)) {
            drawPath(leaf, Brush.linearGradient(0f to hex(0xFF2E8B4E), 1f to hex(0xFF145A2C), start = Offset(hx, hy - w), end = Offset(hx, hy + w)))
            drawLine(hex(0xFF7CC08F), Offset(hx + r * 0.04f, hy), Offset(hx + len * 0.9f, hy), r * 0.03f, StrokeCap.Round)
        }
    }
    for ((dx, dy) in listOf(-0.1f to 0.05f, 0.1f to 0.07f, 0.0f to -0.1f)) {
        val x = hx + dx * r
        val y = hy + dy * r
        drawCircle(hex(0xFFB3122E), r * 0.12f, Offset(x, y))
        drawCircle(hex(0xFFFFB3BE), r * 0.035f, Offset(x - r * 0.04f, y - r * 0.04f))
    }
}

/** KKC Candy Cane: a peppermint-swirl ball. */
private fun DrawScope.peppermint(cx: Float, cy: Float, r: Float) {
    soft(hex(0xFF3A0A10), 0.3f, cx + r * 0.1f, cy + r * 0.16f, r, r * 0.1f)
    drawCircle(Color.White, r, Offset(cx, cy))
    clipPath(circlePath(cx, cy, r)) {
        for (k in 0 until 6) {
            val a0 = k * 60.0
            val p = Path()
            p.moveTo(cx, cy)
            for (s in 0..24) {
                val u = s / 24f
                val ang = Math.toRadians(a0 + u * 90).toFloat()
                p.lineTo(cx + cos(ang) * r * 1.1f * u, cy + sin(ang) * r * 1.1f * u)
            }
            for (s in 24 downTo 0) {
                val u = s / 24f
                val ang = Math.toRadians(a0 + 26 + u * 90).toFloat()
                p.lineTo(cx + cos(ang) * r * 1.1f * u, cy + sin(ang) * r * 1.1f * u)
            }
            p.close()
            drawPath(p, hex(0xFFC8102E))
        }
        drawCircle(Brush.radialGradient(0f to Color.White.copy(alpha = 0.55f), 0.5f to Color.White.copy(alpha = 0f), 1f to hex(0xFF5A0A14, 0.35f),
            center = Offset(cx - r * 0.35f, cy - r * 0.4f), radius = r * 1.5f), r, Offset(cx, cy))
    }
    soft(Color.White, 0.9f, cx - r * 0.4f, cy - r * 0.45f, r * 0.11f, r * 0.04f)
    sparkle(cx + r * 0.95f, cy - r * 0.9f, r * 0.24f, hex(0xFF2E9E6B))
}

/** KKC White Christmas: frosted glitter ball with an ice-crystal flake. */
private fun DrawScope.whiteChristmas(cx: Float, cy: Float, r: Float) {
    soft(hex(0xFF5AAEE0), 0.25f, cx, cy, r * 0.95f, r * 0.25f)
    ball(cx, cy, r, mid = hex(0xFFEEF6FD), shade = hex(0xFF9DC3E4), shadow = hex(0xFF1D4E89), shadowA = 0.35f)
    clipPath(circlePath(cx, cy, r)) {
        DUST.forEach { (ang, d, s) -> drawCircle(hex(0xFF5AAEE0, 0.9f), s * r, Offset(cx + cos(ang + 1f) * d * r, cy + sin(ang + 1f) * d * r)) }
    }
    flake(cx + r * 0.05f, cy + r * 0.05f, r * 0.34f, hex(0xFF5AAEE0), r * 0.055f)
    sparkles(cx, cy, r, hex(0xFF9FD3F5), floatArrayOf(0.95f, -0.95f, 0.27f, -1.05f, -0.7f, 0.16f, 1.1f, 0.75f, 0.13f))
}

/** NFL team themes: a snowball banded in the team's colours, with football laces. */
private fun DrawScope.football(cx: Float, cy: Float, r: Float, primary: Color, secondary: Color) {
    ball(cx, cy, r, lumps = false)
    clipPath(circlePath(cx, cy, r)) {
        val bandH = r * 0.62f
        drawRect(primary, Offset(cx - r, cy - bandH / 2), Size(r * 2, bandH))
        drawRect(secondary, Offset(cx - r, cy - bandH / 2 - r * 0.13f), Size(r * 2, r * 0.09f))
        drawRect(secondary, Offset(cx - r, cy + bandH / 2 + r * 0.04f), Size(r * 2, r * 0.09f))
        drawCircle(Brush.radialGradient(0f to Color.White.copy(alpha = 0.25f), 0.55f to Color.White.copy(alpha = 0f), 1f to Color.Black.copy(alpha = 0.3f),
            center = Offset(cx - r * 0.35f, cy - r * 0.4f), radius = r * 1.6f), r, Offset(cx, cy))
    }
    drawLine(Color.White, Offset(cx - r * 0.42f, cy), Offset(cx + r * 0.42f, cy), r * 0.07f, StrokeCap.Round)
    for (i in -2..2) {
        val x = cx + i * r * 0.17f
        drawLine(Color.White, Offset(x, cy - r * 0.15f), Offset(x, cy + r * 0.15f), r * 0.07f, StrokeCap.Round)
    }
    soft(Color.White, 0.85f, cx - r * 0.38f, cy - r * 0.55f, r * 0.1f, r * 0.04f)
}
