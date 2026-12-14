package com.kkc.sheettracker.ui.snowball

/*
 * How the snowball flies in before it splats (the 2.2 s approach). Each snowball gets one of these
 * from its seed (SnowFlight.forSeed): Winston picked them from rendered previews on Dec 14, 2026.
 * All three share the dim and the landing shadow; the splat after impact is the same for all.
 * Kept in step with the other app's copy of this file.
 */

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

private val Ice = Color(0xFFBFE6FF)
private val IceDeep = Color(0xFF6FB8F0)

/** A fixed 0..1 number for particle [i]; no allocation, so it is cheap to call every frame. */
private fun hash(i: Int, salt: Int): Float {
    var x = i * 374761393 + salt * 668265263
    x = (x xor (x ushr 13)) * 1274126177
    x = x xor (x ushr 16)
    return (x ushr 8) / 16777216f
}

/** Dim and the growing landing shadow, the same as the shipped approach. */
private fun DrawScope.backdrop(cx: Float, cy: Float, u: Float, density: Float, dim: Float = 0.28f) {
    drawRect(Night.copy(alpha = dim * ease(u / 0.35f)))
    val sr = (40f + 420f * u.pow(1.6f)) * density
    val sc = Offset(cx, cy + 30f * density)
    val a = 0.10f + 0.45f * u.pow(1.4f)
    scale(1f, 0.82f, sc) {
        drawCircle(
            Brush.radialGradient(0f to Night.copy(alpha = a), 0.55f to Night.copy(alpha = a * 0.75f), 1f to Night.copy(alpha = 0f), center = sc, radius = sr * 1.15f),
            radius = sr * 1.15f, center = sc
        )
    }
}

private fun radius(k: Float, density: Float) = (10f + 330f * k) * density

// 1. Spinning fastball: a hard, fast spin, speed lines, and chunks of snow flung off the rim.
internal fun DrawScope.drawFastball(cx: Float, cy: Float, u: Float, density: Float) {
    backdrop(cx, cy, u, density)
    val kOf = { uu: Float -> uu.coerceIn(0f, 1f).pow(2.6f) }
    val rotOf = { uu: Float -> 1500f * kOf(uu) + 540f * uu }
    val k = kOf(u)
    val c = ballPos(cx, cy, k, density)
    val r = radius(k, density)
    // Speed lines streaming back from the ball.
    val back = ballPos(cx, cy, kOf(u - 0.06f), density)
    val dir = (c - back).let { d -> val l = d.getDistance(); if (l < 0.01f) Offset(-0.5f, 1f) else d / l }
    val perp = Offset(-dir.y, dir.x)
    for (i in 0 until 9) {
        val off = (hash(i, 1) - 0.5f) * 1.6f * r
        val len = (0.8f + hash(i, 2) * 1.6f) * r * (0.4f + 0.6f * u)
        val flick = ((u * 9f + hash(i, 3)) % 1f)
        val start = c + perp * off - dir * (r * 0.7f + flick * r * 0.6f)
        val la = (1f - flick) * min(1f, u * 4f)
        val w = (3f + 5f * k) * density
        drawLine(Color(0xFF5E7A92).copy(alpha = 0.35f * la), start, start - dir * len, strokeWidth = w * 1.8f, cap = StrokeCap.Round)
        drawLine(Color.White.copy(alpha = 0.9f * la), start, start - dir * len, strokeWidth = w, cap = StrokeCap.Round)
    }
    // Afterimages: faint copies a moment behind, for a motion blur.
    for (g in 3 downTo 1) {
        val ug = u - g * 0.025f
        if (ug <= 0f) continue
        val kg = kOf(ug)
        val cg = ballPos(cx, cy, kg, density)
        val rg = radius(kg, density)
        drawCircle(Brush.radialGradient(0f to Color.White.copy(alpha = 0.30f / g), 0.8f to Color(0xFFC9D8E5).copy(alpha = 0.22f / g), 1f to Color.Transparent, center = cg, radius = rg), rg, cg)
    }
    flungChunks(cx, cy, u, density, kOf, rotOf, count = 26, life = 0.22f)
    drawBigSnowball(c, r, rotOf(u))
}

/** Snow chunks that leave the rim along the spin and fade; positions are worked out from their birth, so every frame agrees. */
private fun DrawScope.flungChunks(
    cx: Float, cy: Float, u: Float, density: Float,
    kOf: (Float) -> Float, rotOf: (Float) -> Float, count: Int, life: Float, fall: Float = 0f
) {
    for (i in 0 until count) {
        val born = 0.08f + 0.86f * i / count + hash(i, 5) * 0.02f
        val age = (u - born) / life
        if (age < 0f || age > 1f) continue
        val kb = kOf(born)
        val cb = ballPos(cx, cy, kb, density)
        val rb = radius(kb, density)
        val a = hash(i, 6) * 2f * PI.toFloat() + rotOf(born) / 180f * PI.toFloat()
        val rim = Offset(cos(a), sin(a))
        val tangent = Offset(-rim.y, rim.x)
        val speed = rb * (1.2f + hash(i, 7) * 1.4f)
        val p = cb + rim * rb * 0.95f + (tangent * 0.8f + rim * 0.6f) * speed * age + Offset(0f, fall * rb * age * age)
        val size = rb * (0.05f + hash(i, 8) * 0.07f) * (1f + age * 0.6f)
        val alpha = 0.9f * (1f - age)
        drawSnowballIcon(p, size * 1.6f, alpha)
    }
}

// 3. Curveball: spirals in around the target, leaving a curling, glittering trail.
internal fun DrawScope.drawCurveball(cx: Float, cy: Float, u: Float, density: Float) {
    backdrop(cx, cy, u, density)
    val kOf = { uu: Float -> uu.coerceIn(0f, 1f).pow(2.3f) }
    val posOf = { uu: Float ->
        val q = uu.coerceIn(0f, 1f)
        val left = 1f - q
        val ang = -PI.toFloat() * 0.3f + left * 2.6f * PI.toFloat()
        val rad = min(size.width, size.height) * 0.42f * left.pow(1.1f)
        Offset(cx + cos(ang) * rad, cy + sin(ang) * rad * 0.85f)
    }
    // Ribbon trail.
    val steps = 40
    for (j in steps downTo 1) {
        val uu = u - j * 0.012f
        if (uu <= 0f) continue
        val p = posOf(uu)
        val w = radius(kOf(uu), density) * 0.55f * (1f - j / steps.toFloat())
        drawCircle(
            Brush.radialGradient(
                0f to Color.White.copy(alpha = 0.55f * (1f - j / steps.toFloat())),
                0.7f to Color(0xFFC7DAEA).copy(alpha = 0.45f * (1f - j / steps.toFloat())),
                1f to Color.Transparent, center = p, radius = max(w, 1f)
            ),
            max(w, 1f), p
        )
    }
    // Glitter: four-point twinkles along the path.
    for (i in 0 until 22) {
        val at = u - hash(i, 11) * 0.45f
        if (at <= 0f) continue
        val p = posOf(at) + Offset((hash(i, 12) - 0.5f), (hash(i, 13) - 0.5f)) * radius(kOf(at), density) * 1.4f
        val tw = 0.5f + 0.5f * sin(u * 40f + i)
        val sz = (4f + 8f * hash(i, 14)) * density * (0.6f + kOf(at) * 2f)
        twinkle(p, sz, 0.9f * tw * (1f - (u - at) / 0.45f))
    }
    val k = kOf(u)
    drawBigSnowball(posOf(u), radius(k, density), 900f * u)
}

private fun DrawScope.twinkle(p: Offset, size: Float, alpha: Float) {
    if (alpha <= 0f) return
    val a = alpha.coerceIn(0f, 1f)
    drawCircle(Brush.radialGradient(listOf(Color(0xFF2F4B63).copy(alpha = 0.25f * a), Color.Transparent), p, size * 1.2f), size * 1.2f, p)
    val col = Color(0xFFEAF6FF).copy(alpha = a)
    drawLine(col, p - Offset(size, 0f), p + Offset(size, 0f), strokeWidth = size * 0.18f, cap = StrokeCap.Round)
    drawLine(col, p - Offset(0f, size), p + Offset(0f, size), strokeWidth = size * 0.18f, cap = StrokeCap.Round)
    drawCircle(col, size * 0.22f, p)
    drawCircle(Color(0xFF7CC4F5).copy(alpha = a), size * 0.12f, p)
}

// 4. Frost comet: an icy glow and a long frosty tail; it stretches with speed just before it hits.
internal fun DrawScope.drawFrostComet(cx: Float, cy: Float, u: Float, density: Float) {
    backdrop(cx, cy, u, density, dim = 0.36f)
    val kOf = { uu: Float -> uu.coerceIn(0f, 1f).pow(2.6f) }
    val posOf = { kk: Float -> Offset(cx - size.width * 0.55f * (1f - kk), cy - (cy + 140f * density) * (1f - kk).pow(1.3f)) }
    val k = kOf(u)
    val c = posOf(k)
    val r = radius(k, density)
    // Tail: a run of fading icy puffs back along the path.
    for (j in 24 downTo 1) {
        val kk = kOf(u - j * 0.018f)
        val p = posOf(kk)
        val tr = radius(kk, density) * (1.1f - j / 30f)
        val a = 0.45f * (1f - j / 24f) * min(1f, u * 3f)
        if (tr > 0f && a > 0f) drawCircle(Brush.radialGradient(listOf(Ice.copy(alpha = a), IceDeep.copy(alpha = a * 0.4f), Color.Transparent), p, tr * 1.4f), tr * 1.4f, p)
    }
    // Ice crystals shed from the tail.
    for (i in 0 until 24) {
        val at = u - hash(i, 15) * 0.4f
        if (at <= 0f) continue
        val p = posOf(kOf(at)) + Offset(hash(i, 16) - 0.5f, hash(i, 17) - 0.5f) * radius(kOf(at), density) * 1.6f
        twinkle(p, (3f + 6f * hash(i, 18)) * density * (0.6f + kOf(at) * 2.5f), 0.8f * (1f - (u - at) / 0.4f))
    }
    // Glow halo.
    drawCircle(Brush.radialGradient(listOf(Ice.copy(alpha = 0.45f), Ice.copy(alpha = 0f)), c, r * 1.7f), r * 1.7f, c)
    // Air ring just before impact.
    if (u > 0.82f) {
        val q = (u - 0.82f) / 0.18f
        drawCircle(Color.White.copy(alpha = 0.35f * (1f - q)), r * (1.1f + q * 0.8f), c, style = Stroke(width = 3f * density * (1f - q) + 1f))
    }
    val prev = posOf(kOf(u - 0.03f))
    val ang = atan2(c.y - prev.y, c.x - prev.x) * 180f / PI.toFloat()
    val stretch = 0.22f * ((u - 0.7f) / 0.3f).coerceIn(0f, 1f)
    withTransform({ rotate(ang, c); scale(1f + stretch, 1f - stretch * 0.5f, c) }) {
        drawBigSnowball(c, r, 600f * u - ang)
    }
}
