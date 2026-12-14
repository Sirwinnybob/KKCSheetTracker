package com.kkc.sheettracker.ui.effects

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

// ─────────────────────────────────────────────────────────────────────────────────────────────────
// Draws Oregon Rain's water in window coordinates, scaled so one unit is one dp.
// Clear water: a dark rim on top, light caught at the bottom, one bright glint.
// ─────────────────────────────────────────────────────────────────────────────────────────────────

class RainStyle(
    val streak: Color,
    val water: Color,
    val deep: Color,
    val shine: Color,
    val trail: Color
)

/** On dark glass (Hours Tracker, KKC dark). */
val RainStyleDark = RainStyle(
    streak = Color(0xFFC9D6DE), water = Color(0xFFD8E4EA), deep = Color(0xFF5D7280),
    shine = Color.White, trail = Color(0xFFBFD0DA)
)

/** On light cards (KKC light): darker so the water still shows. */
val RainStyleLight = RainStyle(
    streak = Color(0xFF7F95A3), water = Color(0xFFE3ECF1), deep = Color(0xFF4E6A7C),
    shine = Color.White, trail = Color(0xFF7E98A8)
)

/** Background streaks: [front] draws the near ones (over the cards), otherwise the far ones. */
fun DrawScope.drawRainStreaks(water: RainWater, style: RainStyle, front: Boolean) {
    for (s in water.streaks) {
        if (s.front != front) continue
        val head = Offset(s.x, s.y)
        val trail = Offset(-s.slope * s.length, -s.length)
        if (front) {
            drawForegroundStreak(s, head, trail, style.streak)
        } else {
            drawLine(
                style.streak.copy(alpha = s.alpha),
                head,
                head + trail,
                strokeWidth = 1f,
                cap = StrokeCap.Round
            )
        }
    }
}

/** A few overlapping strokes approximate a tapered trail without creating a brush for every drop. */
private fun DrawScope.drawForegroundStreak(streak: RainStreak, head: Offset, trail: Offset, color: Color) {
    val width = 0.7f + 1.8f * (streak.depth - 0.72f)
    drawLine(color.copy(alpha = streak.alpha * 0.24f), head + trail, head + trail * 0.56f, width * 0.45f)
    drawLine(color.copy(alpha = streak.alpha * 0.53f), head + trail * 0.59f, head + trail * 0.17f, width * 0.72f)
    drawLine(color.copy(alpha = streak.alpha), head + trail * 0.20f, head, width, cap = StrokeCap.Round)
}

/** Beads, rivulets, hanging and falling drops and splashes. [path] is reused between frames. */
fun DrawScope.drawRainWater(water: RainWater, style: RainStyle, path: Path) {
    for (r in water.rivulets) drawRivulet(r, water.time, style, path)
    for (b in water.beads) {
        val side = if (b.dx < b.ledge.width / 2f) -1 else 1
        val distance = b.ledge.runoffStart(b.dx, side)
        drawSurfaceDrop(b.ledge, side, distance, b.volume, motion = 0f, skew = sin(b.wobble), style, path)
    }
    for (h in water.hanging) if (h.volume > 0.4f) drawHanging(h, style, path)
    for (f in water.falling) drawFalling(f, style, path)
    for (s in water.splashes) drawSplash(s, style)
}

private fun DrawScope.drawSurfaceDrop(
    ledge: RainLedge,
    side: Int,
    distance: Float,
    volume: Float,
    motion: Float,
    skew: Float,
    style: RainStyle,
    path: Path
) {
    val edge = ledge.surfaceAt(side, distance)
    val profile = RainSurfaceProfile(volume, edge.normalY, motion, skew)
    val contour = profile.contour
    if (profile.hanging > 0f) {
        val lift = profile.heightAt(0f)
        drawLine(
            style.water.copy(alpha = 0.32f * profile.hanging),
            Offset(edge.x, edge.y),
            Offset(edge.x + edge.normalX * lift, edge.y + edge.normalY * lift),
            strokeWidth = max(0.5f, contour.width * 0.58f * profile.hanging),
            cap = StrokeCap.Round
        )
    }
    drawShapedDrop(contour, style, path, flatness = profile.flatness) { along, outward ->
        val rim = ledge.surfaceAt(side, distance + along)
        val height = profile.heightAt(outward)
        Offset(rim.x + rim.normalX * height, rim.y + rim.normalY * height)
    }
    if (profile.flatness > 0f) {
        val rear = ledge.surfaceAt(side, distance - contour.back * 0.82f)
        val front = ledge.surfaceAt(side, distance + contour.front * 0.82f)
        val contact = Offset(edge.x, edge.y)
        val color = style.deep.copy(alpha = 0.40f * profile.flatness)
        drawLine(color, Offset(rear.x, rear.y), contact, strokeWidth = 0.65f, cap = StrokeCap.Round)
        drawLine(color, contact, Offset(front.x, front.y), strokeWidth = 0.65f, cap = StrokeCap.Round)
    }
}

/** Trace the same soft profile in free air or wrapped along the ledge. */
private inline fun DrawScope.drawShapedDrop(
    profile: RainDropProfile,
    style: RainStyle,
    path: Path,
    flatness: Float = 0f,
    point: (along: Float, across: Float) -> Offset
) {
    val tail = point(-profile.back, 0f)
    val nose = point(profile.front, 0f)
    val tailInside = point(-profile.back, -profile.tailWidth)
    val tailOutside = point(-profile.back, profile.tailWidth)
    val noseInside = point(profile.front, -profile.noseWidth)
    val noseOutside = point(profile.front, profile.noseWidth)
    val rearInside = point(profile.rearControl, -profile.width)
    val rearOutside = point(profile.rearControl, profile.width)
    val frontInside = point(profile.frontControl, -profile.width)
    val frontOutside = point(profile.frontControl, profile.width)
    val bulbInside = point(profile.bulb, -profile.width)
    val bulbOutside = point(profile.bulb, profile.width)
    path.rewind()
    path.moveTo(tail.x, tail.y)
    path.cubicTo(tailInside.x, tailInside.y, rearInside.x, rearInside.y, bulbInside.x, bulbInside.y)
    path.cubicTo(frontInside.x, frontInside.y, noseInside.x, noseInside.y, nose.x, nose.y)
    path.cubicTo(noseOutside.x, noseOutside.y, frontOutside.x, frontOutside.y, bulbOutside.x, bulbOutside.y)
    path.cubicTo(rearOutside.x, rearOutside.y, tailOutside.x, tailOutside.y, tail.x, tail.y)
    path.close()
    drawPath(
        path,
        Brush.radialGradient(
            0f to style.water.copy(alpha = 0.1f),
            0.6f to style.water.copy(alpha = 0.34f),
            1f to style.deep.copy(alpha = 0.62f),
            center = point(profile.bulb + profile.front * 0.24f, profile.width * 0.3f),
            radius = max(profile.front * (1f - 0.45f * flatness), profile.width) * 1.3f
        )
    )
    val glint = point(profile.bulb - profile.front * 0.12f, profile.width * (flatness - 0.46f))
    val highlightWidth = max(0.35f, profile.width * 0.20f) * (1f + 1.1f * flatness)
    val highlightHeight = max(0.35f, profile.width * 0.20f) * (1f - 0.28f * flatness)
    drawOval(
        style.shine.copy(alpha = 0.82f),
        glint - Offset(highlightWidth, highlightHeight),
        Size(highlightWidth * 2f, highlightHeight * 2f)
    )
}

private fun DrawScope.drawHanging(drop: RainHanging, style: RainStyle, path: Path) {
    val r = hangingRadius(drop.volume)
    val x = drop.x
    val y = drop.y
    val bulbX = drop.bulbX
    val bulbY = drop.bulbY
    val tension = ((drop.volume / drop.limit - 0.65f) / 0.35f).coerceIn(0f, 1f)
    val neck = max(0.45f, r * (0.5f - 0.33f * tension * tension))
    path.rewind()
    path.moveTo(x - neck, y)
    path.cubicTo(x - neck, y + r * 0.4f, bulbX - r, bulbY - r * 0.6f, bulbX - r, bulbY)
    path.cubicTo(bulbX - r, bulbY + r * 1.35f, bulbX + r, bulbY + r * 1.35f, bulbX + r, bulbY)
    path.cubicTo(bulbX + r, bulbY - r * 0.6f, x + neck, y + r * 0.4f, x + neck, y)
    path.close()
    drawPath(
        path,
        Brush.radialGradient(
            0f to style.water.copy(alpha = 0.15f),
            0.55f to style.water.copy(alpha = 0.32f),
            1f to style.deep.copy(alpha = 0.58f),
            center = Offset(bulbX, bulbY + r * 0.2f),
            radius = r * 1.4f
        )
    )
    drawArc(
        style.shine.copy(alpha = 0.45f), 30f, 110f, false,
        Offset(bulbX - r * 0.7f, bulbY - r * 0.6f), Size(r * 1.4f, r * 1.4f),
        style = Stroke(width = max(0.5f, r * 0.15f))
    )
    drawOval(style.shine.copy(alpha = 0.9f), Offset(bulbX - r * 0.55f, bulbY - r * 0.55f), Size(r * 0.38f, r * 0.32f))
}

private fun DrawScope.drawFalling(f: RainFalling, style: RainStyle, path: Path) {
    val rx = f.radiusX
    val pull = (f.vy / 210f).coerceIn(0f, 1f) * (f.age / 0.12f).coerceIn(0f, 1f)
    val profile = RainDropProfile(f.radiusY, rx, pull)
    drawShapedDrop(profile, style, path) { along, across -> Offset(f.x + across, f.y + along) }
    val tail = ((f.vy - 120f) / 120f).coerceIn(0f, 1f)
    if (tail > 0f) {
        drawLine(
            style.trail.copy(alpha = 0.18f * tail),
            Offset(f.x, f.y - profile.back),
            Offset(f.x, f.y - profile.back - min(18f, f.vy * 0.04f) * tail),
            strokeWidth = max(0.6f, rx * 0.5f), cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawRivulet(r: RainRivulet, time: Float, style: RainStyle, path: Path) {
    var previous: RainEdgePoint? = null
    for (i in 0 until r.trailPoints) {
        val point = r.trailPoint(i)
        previous?.let {
            val alpha = (1f - (time - r.trailBorn(i - 1)) / RainNumbers.TRAIL_LIFE).coerceIn(0f, 1f)
            drawLine(
                style.trail.copy(alpha = 0.42f * alpha), Offset(it.x, it.y), Offset(point.x, point.y),
                strokeWidth = 1.1f + 0.9f * alpha, cap = StrokeCap.Round
            )
        }
        previous = point
    }
    if (r.volume <= 0f) return

    val start = (r.distance / drawnRainRadius(r.volume)).coerceIn(0f, 1f)
    val motion = start * (r.speed / RainNumbers.RIVULET_MAX_SPEED).coerceIn(0f, 1f)
    drawSurfaceDrop(r.ledge, r.side, r.distance, r.volume, motion, sin(r.phase), style, path)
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
