package com.kkc.sheettracker.ui.effects

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

// ─────────────────────────────────────────────────────────────────────────────────────────────────
// Draws Oregon Rain's water (RainWater.kt). The same file lives in Hours Tracker and KKCSheetTracker
// (only the package line differs). Call it scaled so one unit is one dp, in window coordinates.
// Clear water: a dark rim on top, light caught at the bottom, one bright glint.
// ─────────────────────────────────────────────────────────────────────────────────────────────────

class RainStyle(
    val streak: Color,
    val water: Color,
    val deep: Color,
    val shine: Color,
    val shade: Color,
    val trail: Color
)

/** On dark glass (Hours Tracker, KKC dark). */
val RainStyleDark = RainStyle(
    streak = Color(0xFFC9D6DE), water = Color(0xFFD8E4EA), deep = Color(0xFF5D7280),
    shine = Color.White, shade = Color(0xFF0B1014), trail = Color(0xFFBFD0DA)
)

/** On light cards (KKC light): darker so the water still shows. */
val RainStyleLight = RainStyle(
    streak = Color(0xFF7F95A3), water = Color(0xFFE3ECF1), deep = Color(0xFF4E6A7C),
    shine = Color.White, shade = Color(0xFF2F3E48), trail = Color(0xFF7E98A8)
)

private fun drawnRadius(volume: Float) = rainRadius(volume) * RainNumbers.DRAW_SIZE

/** Background streaks: [front] draws the near ones (over the cards), otherwise the far ones. */
fun DrawScope.drawRainStreaks(water: RainWater, style: RainStyle, front: Boolean) {
    for (s in water.streaks) {
        if (s.front != front) continue
        val dx = water.wind * s.length
        drawLine(
            style.streak.copy(alpha = (s.alpha * if (front) 1.3f else 1f).coerceAtMost(1f)),
            Offset(s.x, s.y), Offset(s.x - dx, s.y - s.length),
            strokeWidth = 1f, cap = StrokeCap.Round
        )
    }
}

/** Beads, rivulets, hanging and falling drops and splashes. [path] is reused between frames. */
fun DrawScope.drawRainWater(water: RainWater, style: RainStyle, path: Path) {
    for (r in water.rivulets) drawRivulet(r, water.time, style)
    for (b in water.beads) {
        val y = b.ledge.topAt(b.x) ?: continue
        drawBeadOnEdge(b.x, y, b.volume, style)
    }
    for (h in water.hanging) if (h.volume > 0.4f) drawHanging(h.x, h.y, h.volume, h.sway, style, path)
    for (f in water.falling) drawFalling(f, style)
    for (s in water.splashes) drawSplash(s, style)
}

private fun DrawScope.drawDropBody(cx: Float, cy: Float, rx: Float, ry: Float, style: RainStyle) {
    // Soft shadow just below and right.
    drawOval(style.shade.copy(alpha = 0.16f), Offset(cx - rx + 0.6f, cy - ry + 1.1f), Size(rx * 2f, ry * 2f))
    drawOval(
        Brush.radialGradient(
            0f to style.water.copy(alpha = 0.12f),
            0.55f to style.water.copy(alpha = 0.30f),
            1f to style.deep.copy(alpha = 0.55f),
            center = Offset(cx, cy + ry * 0.35f),
            radius = max(rx, ry) * 1.15f
        ),
        Offset(cx - rx, cy - ry), Size(rx * 2f, ry * 2f)
    )
    val ix = rx * 0.18f
    val iy = ry * 0.18f
    drawArc(
        style.shine.copy(alpha = 0.45f), 30f, 120f, false,
        Offset(cx - rx + ix, cy - ry + iy), Size((rx - ix) * 2f, (ry - iy) * 2f),
        style = Stroke(width = max(0.5f, rx * 0.16f))
    )
    drawOval(style.shine.copy(alpha = 0.9f), Offset(cx - rx * 0.55f, cy - ry * 0.62f), Size(rx * 0.42f, ry * 0.34f))
}

private fun DrawScope.drawBeadOnEdge(x: Float, y: Float, volume: Float, style: RainStyle) {
    val r = drawnRadius(volume) * 0.95f
    val rx = r * 1.18f
    val ry = r * 0.92f
    clipRect(x - rx - 3f, y - ry * 2f - 3f, x + rx + 3f, y + 0.6f) {
        drawDropBody(x, y - ry * 0.72f, rx, ry, style)
    }
}

private fun DrawScope.drawHanging(x: Float, y: Float, volume: Float, sway: Float, style: RainStyle, path: Path) {
    val r = drawnRadius(volume) * 0.9f
    val stretch = 1f + 0.06f * volume
    val bulbY = y + r * 0.55f * stretch + r * 0.5f
    val neck = max(0.8f, r * 0.5f)
    val dx = sin(sway) * 0.4f
    path.rewind()
    path.moveTo(x - neck, y)
    path.cubicTo(x - neck, y + r * 0.4f, x - r + dx, bulbY - r * 0.6f, x - r + dx, bulbY)
    path.cubicTo(x - r + dx, bulbY + r * 1.35f, x + r + dx, bulbY + r * 1.35f, x + r + dx, bulbY)
    path.cubicTo(x + r + dx, bulbY - r * 0.6f, x + neck, y + r * 0.4f, x + neck, y)
    path.close()
    drawPath(
        path,
        Brush.radialGradient(
            0f to style.water.copy(alpha = 0.15f),
            0.55f to style.water.copy(alpha = 0.32f),
            1f to style.deep.copy(alpha = 0.58f),
            center = Offset(x + dx, bulbY + r * 0.2f),
            radius = r * 1.4f
        )
    )
    drawArc(
        style.shine.copy(alpha = 0.45f), 30f, 110f, false,
        Offset(x + dx - r * 0.7f, bulbY - r * 0.6f), Size(r * 1.4f, r * 1.4f),
        style = Stroke(width = max(0.5f, r * 0.15f))
    )
    drawOval(style.shine.copy(alpha = 0.9f), Offset(x + dx - r * 0.55f, bulbY - r * 0.55f), Size(r * 0.38f, r * 0.32f))
}

private fun DrawScope.drawFalling(f: RainFalling, style: RainStyle) {
    val r = drawnRadius(f.volume) * 0.85f
    val h = r * (1f + min(1.4f, f.vy / 260f))
    drawDropBody(f.x, f.y, r * 0.9f, h, style)
    if (f.vy > 120f) {
        drawLine(
            style.trail.copy(alpha = 0.18f), Offset(f.x, f.y - h), Offset(f.x, f.y - h - min(18f, f.vy * 0.04f)),
            strokeWidth = max(0.6f, r * 0.5f), cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawRivulet(r: RainRivulet, time: Float, style: RainStyle) {
    val x = r.x
    for (i in 1 until r.trailPoints) {
        val a = (1f - (time - r.trailBorn(i)) / RainNumbers.TRAIL_LIFE).coerceIn(0f, 1f)
        if (a <= 0f) continue
        drawLine(
            style.trail.copy(alpha = 0.42f * a), Offset(x, r.trailY(i - 1)), Offset(x, r.trailY(i)),
            strokeWidth = 1.1f + 0.9f * a, cap = StrokeCap.Round
        )
    }
    if (r.volume > 0f) {
        val rr = drawnRadius(r.volume) * 0.8f
        drawDropBody(x, r.y, rr * 0.85f, rr * 1.25f, style)
    }
}

private fun DrawScope.drawSplash(s: RainSplash, style: RainStyle) {
    val k = s.age / RainNumbers.SPLASH_LIFE
    val a = (1f - k).coerceAtLeast(0f).pow(1.5f)
    val w = (3f + 11f * k) * s.size
    drawOval(style.water.copy(alpha = 0.55f * a), Offset(s.x - w, s.y - w * 0.28f), Size(w * 2f, w * 0.56f), style = Stroke(0.9f))
    for (i in 0 until 3) {
        val bx = s.x + s.bits[i * 2] * w * 0.9f
        val by = s.y - (14f * s.bits[i * 2 + 1] * s.size) * k * (1f - k) * 2.2f
        drawCircle(style.water.copy(alpha = 0.75f * a), 0.9f * s.size, Offset(bx, by))
    }
}
