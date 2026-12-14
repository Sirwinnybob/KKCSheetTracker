package com.kkc.sheettracker.ui.effects

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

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
    streak = Color(0xFFD2DEE6), water = Color(0xFFDEE9EF), deep = Color(0xFF59707F),
    shine = Color.White, trail = Color(0xFFC6D8E3)
)

/** On light cards (KKC light): darker so the water still shows. */
val RainStyleLight = RainStyle(
    streak = Color(0xFF6E8898), water = Color(0xFFDDE8EF), deep = Color(0xFF466375),
    shine = Color.White, trail = Color(0xFF6E8A9C)
)

/** Background streaks: [front] draws the near ones (over the cards), otherwise the far ones. */
fun DrawScope.drawRainStreaks(water: RainWater, style: RainStyle, front: Boolean) {
    for (s in water.streaks) {
        if (s.front != front) continue
        val head = Offset(s.x, s.y)
        val trail = Offset(-s.slope * s.length, -s.length)
        if (front) {
            drawForegroundStreak(s, head, trail, style)
        } else {
            drawLine(
                style.streak.copy(alpha = s.alpha),
                head,
                head + trail,
                strokeWidth = 1.05f + 0.4f * s.depth,
                cap = StrokeCap.Round
            )
        }
    }
}

/** A visible raindrop head with a tapered motion streak behind it. */
private fun DrawScope.drawForegroundStreak(streak: RainStreak, head: Offset, trail: Offset, style: RainStyle) {
    val near = ((streak.depth - RainNumbers.FRONT_DEPTH) / (1f - RainNumbers.FRONT_DEPTH)).coerceIn(0f, 1f)
    val width = 1.0f + 1.35f * near
    val color = style.streak
    drawLine(color.copy(alpha = streak.alpha * 0.25f), head + trail, head + trail * 0.55f, width * 0.44f, cap = StrokeCap.Round)
    drawLine(color.copy(alpha = streak.alpha * 0.55f), head + trail * 0.58f, head + trail * 0.16f, width * 0.72f, cap = StrokeCap.Round)
    drawLine(color.copy(alpha = streak.alpha * 0.95f), head + trail * 0.20f, head, width, cap = StrokeCap.Round)
    val dropRadius = width * 0.42f
    drawCircle(style.water.copy(alpha = (streak.alpha * 0.58f).coerceAtMost(0.55f)), radius = dropRadius, center = head)
    drawCircle(
        style.shine.copy(alpha = (streak.alpha * 0.72f).coerceAtMost(0.68f)),
        radius = max(0.4f, dropRadius * 0.34f),
        center = head + Offset(-dropRadius * 0.2f, -dropRadius * 0.2f)
    )
}

/** Beads, rivulets, hanging and falling drops and splashes. [path] is reused between frames. */
fun DrawScope.drawRainWater(water: RainWater, style: RainStyle, path: Path) {
    for (r in water.rivulets) drawRivulet(r, water.time, style, path)
    for (c in water.clinging) {
        drawSurfaceDrop(c.ledge, c.side, c.distance, c.volume, motion = 0f, skew = 0f, style, path)
    }
    for (b in water.beads) {
        val side = if (b.dir != 0) b.dir else if (b.dx < b.ledge.width / 2f) -1 else 1
        val distance = b.ledge.runoffStart(b.dx, side)
        // A hit or a merge sets the bead jiggling; a creeping bead leans the way it goes.
        val shake = b.jiggle * sin(b.jigglePhase)
        val motion = (b.speed / RainNumbers.CREEP_MAX * 0.5f + abs(shake) * 0.45f).coerceIn(0f, 1f)
        drawSurfaceDrop(b.ledge, side, distance, b.volume, motion, skew = sin(b.wobble) + 0.8f * shake, style, path)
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
    // Round the bottom corner the drop stays pressed to the curve for most of the way. Only on the
    // last part, where the edge turns flat, does gravity pull it into a drop hanging straight down
    // on a short neck: one outline morphs from the one into the other. The water slows there, so
    // this takes many frames.
    val free = if (edge.normalY <= 0f) 0f else
        ((edge.normalY - RainNumbers.SAG_START) / (1f - RainNumbers.SAG_START))
            .coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }
    val profile = RainSurfaceProfile(volume, min(0f, edge.normalY), motion, skew * (1f - free))
    if (free > 0f) {
        drawSaggingDrop(ledge, side, distance, volume, profile, free, style, path)
        return
    }
    // A drop on the side shows only its outer half, so its glint sits out there too.
    val lit = profile.flatness - 0.46f + profile.wall * 0.88f
    drawShapedDrop(profile.contour, style, path, profile.flatness, lit) { along, outward ->
        val height = profile.heightAt(outward)
        val rim = ledge.surfaceAt(side, distance + along)
        Offset(rim.x + rim.normalX * height, rim.y + rim.normalY * height)
    }
    if (profile.flatness > 0f) {
        val contour = profile.contour
        val rear = ledge.surfaceAt(side, distance - contour.back * 0.82f)
        val front = ledge.surfaceAt(side, distance + contour.front * 0.82f)
        val contact = Offset(edge.x, edge.y)
        val color = style.deep.copy(alpha = 0.40f * profile.flatness)
        drawLine(color, Offset(rear.x, rear.y), contact, strokeWidth = 0.65f, cap = StrokeCap.Round)
        drawLine(color, contact, Offset(front.x, front.y), strokeWidth = 0.65f, cap = StrokeCap.Round)
    }
}

/** Points per half of a drop's outline when it is traced point by point. */
private const val HALF = 24

/**
 * One drop changing from the teardrop pressed to the curve into the drop hanging under the card.
 * Both outlines are traced with the same number of points in the same order (along the edge from
 * the back to the front, then round the outside back again), and each point moves from the one to
 * the other. Points on the edge slide along the curve, so the drop never comes off it.
 */
private fun DrawScope.drawSaggingDrop(
    ledge: RainLedge,
    side: Int,
    distance: Float,
    volume: Float,
    wall: RainSurfaceProfile,
    free: Float,
    style: RainStyle,
    path: Path
) {
    val edge = ledge.surfaceAt(side, distance)
    val c = wall.contour
    val r = hangingRadius(volume)
    val bulbDrop = hangingBulbOffset(volume)
    val neck = r * 0.5f
    val keep = 1f - free
    val xs = FloatArray(HALF * 2)
    val ys = FloatArray(HALF * 2)
    // On the edge: the wall drop's inner half lies on the curve; the hanging drop's neck spans
    // from neck to neck.
    for (i in 0 until HALF) {
        val t = i / HALF.toFloat()
        val wallAlong: Float
        val wallAcross: Float
        if (i < HALF / 2) {
            val u = t * 2f
            wallAlong = cubic(u, -c.back, -c.back, c.rearControl, c.bulb)
            wallAcross = cubic(u, 0f, -c.tailWidth, -c.width, -c.width)
        } else {
            val u = t * 2f - 1f
            wallAlong = cubic(u, c.bulb, c.frontControl, c.front, c.front)
            wallAcross = cubic(u, -c.width, -c.width, -c.noseWidth, 0f)
        }
        val along = wallAlong * keep + (-neck + 2f * neck * t) * free
        val height = wall.heightAt(wallAcross) * keep
        val rim = ledge.surfaceAt(side, distance + along)
        xs[i] = rim.x + rim.normalX * height
        ys[i] = rim.y + rim.normalY * height
    }
    // Round the outside: the wall drop from its nose back to its tail, the hanging drop from the
    // front of its neck down round the bulb and up to the back of it.
    for (i in 0 until HALF) {
        val t = i / HALF.toFloat()
        val wallAlong: Float
        val wallAcross: Float
        if (i < HALF / 2) {
            val u = t * 2f
            wallAlong = cubic(u, c.front, c.front, c.frontControl, c.bulb)
            wallAcross = cubic(u, 0f, c.noseWidth, c.width, c.width)
        } else {
            val u = t * 2f - 1f
            wallAlong = cubic(u, c.bulb, c.rearControl, -c.back, -c.back)
            wallAcross = cubic(u, c.width, c.width, c.tailWidth, 0f)
        }
        val height = wall.heightAt(wallAcross)
        val rim = ledge.surfaceAt(side, distance + wallAlong)
        val wallX = rim.x + rim.normalX * height
        val wallY = rim.y + rim.normalY * height
        // The hanging drop, drawn for water running toward -x (the right side) and mirrored.
        val u = t * 3f
        val hx: Float
        val hy: Float
        when {
            u < 1f -> { hx = cubic(u, -neck, -neck, -r, -r); hy = cubic(u, 0f, r * 0.4f, bulbDrop - r * 0.6f, bulbDrop) }
            u < 2f -> { hx = cubic(u - 1f, -r, -r, r, r); hy = cubic(u - 1f, bulbDrop, bulbDrop + r * 1.35f, bulbDrop + r * 1.35f, bulbDrop) }
            else -> { hx = cubic(u - 2f, r, r, neck, neck); hy = cubic(u - 2f, bulbDrop, bulbDrop - r * 0.6f, r * 0.4f, 0f) }
        }
        xs[HALF + i] = wallX * keep + (edge.x + side * hx) * free
        ys[HALF + i] = wallY * keep + (edge.y + hy) * free
    }
    // A smooth closed outline through the points' midpoints.
    val n = HALF * 2
    path.rewind()
    path.moveTo((xs[n - 1] + xs[0]) / 2f, (ys[n - 1] + ys[0]) / 2f)
    for (i in 0 until n) {
        val j = (i + 1) % n
        path.quadraticTo(xs[i], ys[i], (xs[i] + xs[j]) / 2f, (ys[i] + ys[j]) / 2f)
    }
    path.close()
    // Shading, glint and the shine along the bulb's bottom all move from the one look to the other.
    val wallCentre = wallPoint(ledge, side, distance, wall, c.bulb + c.front * 0.24f, c.width * 0.3f)
    val bulbX = edge.x
    val bulbY = edge.y + bulbDrop
    val centre = Offset(wallCentre.x * keep + bulbX * free, wallCentre.y * keep + (bulbY + r * 0.2f) * free)
    val radius = max(c.front, c.width) * 1.3f * keep + r * 1.4f * free
    drawPath(
        path,
        Brush.radialGradient(
            0f to style.water.copy(alpha = 0.13f + 0.055f * free),
            0.6f to style.water.copy(alpha = 0.39f - 0.02f * free),
            1f to style.deep.copy(alpha = 0.68f - 0.04f * free),
            center = centre,
            radius = radius
        )
    )
    drawPath(path, style.deep.copy(alpha = 0.2f), style = Stroke(width = 0.65f))
    // The shine along the bulb's bottom shows once the outline is close to the hanging drop's.
    if (free > 0.8f) {
        drawArc(
            style.shine.copy(alpha = 0.45f * (free - 0.8f) / 0.2f), 30f, 110f, false,
            Offset(bulbX - r * 0.7f, bulbY - r * 0.6f), Size(r * 1.4f, r * 1.4f),
            style = Stroke(width = max(0.5f, r * 0.15f))
        )
    }
    val lit = wall.flatness - 0.46f + wall.wall * 0.88f
    val wallGlint = wallPoint(ledge, side, distance, wall, c.bulb - c.front * 0.12f, c.width * lit)
    val wallSize = max(0.35f, c.width * 0.20f)
    val gx = wallGlint.x * keep + (bulbX - r * 0.36f) * free
    val gy = wallGlint.y * keep + (bulbY - r * 0.39f) * free
    val gw = wallSize * keep + r * 0.19f * free
    val gh = wallSize * keep + r * 0.16f * free
    drawOval(style.shine.copy(alpha = 0.82f + 0.08f * free), Offset(gx - gw, gy - gh), Size(gw * 2f, gh * 2f))
}

private fun wallPoint(
    ledge: RainLedge,
    side: Int,
    distance: Float,
    profile: RainSurfaceProfile,
    along: Float,
    outward: Float
): Offset {
    val height = profile.heightAt(outward)
    val rim = ledge.surfaceAt(side, distance + along)
    return Offset(rim.x + rim.normalX * height, rim.y + rim.normalY * height)
}

private fun cubic(t: Float, a: Float, b: Float, c: Float, d: Float): Float {
    val s = 1f - t
    return s * s * s * a + 3f * s * s * t * b + 3f * s * t * t * c + t * t * t * d
}

/** Trace the same soft profile in free air or wrapped along the ledge. */
private inline fun DrawScope.drawShapedDrop(
    profile: RainDropProfile,
    style: RainStyle,
    path: Path,
    flatness: Float = 0f,
    /** Where across the drop the glint sits, in widths (negative is the inner side). */
    lit: Float = flatness - 0.46f,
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
            0f to style.water.copy(alpha = 0.13f),
            0.6f to style.water.copy(alpha = 0.39f),
            1f to style.deep.copy(alpha = 0.68f),
            center = point(profile.bulb + profile.front * 0.24f, profile.width * 0.3f),
            radius = max(profile.front * (1f - 0.45f * flatness), profile.width) * 1.3f
        )
    )
    drawPath(path, style.deep.copy(alpha = 0.2f), style = Stroke(width = 0.65f))
    val glint = point(profile.bulb - profile.front * 0.12f, profile.width * lit)
    val highlightWidth = max(0.4f, profile.width * 0.21f) * (1f + 1.1f * flatness)
    val highlightHeight = max(0.4f, profile.width * 0.21f) * (1f - 0.28f * flatness)
    drawOval(
        style.shine.copy(alpha = 0.86f),
        glint - Offset(highlightWidth, highlightHeight),
        Size(highlightWidth * 2f, highlightHeight * 2f)
    )
}

private fun DrawScope.drawHanging(drop: RainHanging, style: RainStyle, path: Path) {
    val r = hangingRadius(drop.volume)
    val tension = ((drop.volume / drop.limit - 0.65f) / 0.35f).coerceIn(0f, 1f)
    val neck = max(0.45f, r * (0.5f - 0.33f * tension * tension))
    drawPendant(drop.x, drop.y, drop.bulbX, drop.bulbY, r, neck, style, path)
}

/** A bulb of radius [r] centred on ([bulbX], [bulbY]), hanging on a neck from ([x], [y]). */
private fun DrawScope.drawPendant(
    x: Float,
    y: Float,
    bulbX: Float,
    bulbY: Float,
    r: Float,
    neck: Float,
    style: RainStyle,
    path: Path
) {
    path.rewind()
    path.moveTo(x - neck, y)
    path.cubicTo(x - neck, y + r * 0.4f, bulbX - r, bulbY - r * 0.6f, bulbX - r, bulbY)
    path.cubicTo(bulbX - r, bulbY + r * 1.35f, bulbX + r, bulbY + r * 1.35f, bulbX + r, bulbY)
    path.cubicTo(bulbX + r, bulbY - r * 0.6f, x + neck, y + r * 0.4f, x + neck, y)
    path.close()
    drawPath(
        path,
        Brush.radialGradient(
            0f to style.water.copy(alpha = 0.185f),
            0.55f to style.water.copy(alpha = 0.37f),
            1f to style.deep.copy(alpha = 0.65f),
            center = Offset(bulbX, bulbY + r * 0.2f),
            radius = r * 1.4f
        )
    )
    drawPath(path, style.deep.copy(alpha = 0.2f), style = Stroke(width = 0.65f))
    drawArc(
        style.shine.copy(alpha = 0.45f), 30f, 110f, false,
        Offset(bulbX - r * 0.7f, bulbY - r * 0.6f), Size(r * 1.4f, r * 1.4f),
        style = Stroke(width = max(0.5f, r * 0.15f))
    )
    drawOval(style.shine.copy(alpha = 0.9f), Offset(bulbX - r * 0.55f, bulbY - r * 0.55f), Size(r * 0.38f, r * 0.32f))
}

private fun DrawScope.drawFalling(f: RainFalling, style: RainStyle, path: Path) {
    val rx = f.radiusX
    // The drop points along its motion: down and a little with the wind, or up for a thrown droplet.
    val vx = f.vx + f.vy.coerceAtLeast(0f) * RainNumbers.DRIFT * RainNumbers.WIND
    val speed = sqrt(vx * vx + f.vy * f.vy)
    val sx = if (speed > 1f) vx / speed else 0f
    val sy = if (speed > 1f) f.vy / speed else 1f
    val pull = (speed / 210f).coerceIn(0f, 1f) * (f.age / 0.12f).coerceIn(0f, 1f)
    val profile = RainDropProfile(f.radiusY, rx, pull)
    drawShapedDrop(profile, style, path) { along, across ->
        Offset(f.x + along * sx + across * sy, f.y + along * sy - across * sx)
    }
    val tail = ((speed - 108f) / 118f).coerceIn(0f, 1f)
    if (tail > 0f) {
        val back = profile.back + min(26f, speed * 0.062f) * tail
        drawLine(
            style.trail.copy(alpha = 0.32f * tail),
            Offset(f.x - sx * profile.back, f.y - sy * profile.back),
            Offset(f.x - sx * back, f.y - sy * back),
            strokeWidth = max(0.85f, rx * 0.58f), cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawRivulet(r: RainRivulet, time: Float, style: RainStyle, path: Path) {
    // The wet trail is one film on the outside of the edge, drawn in a few runs of steady shade (a
    // run per step would overlap at every joint and look like a string of beads). It fades and
    // narrows as it dries; a heavier run leaves a wider film.
    var runAlpha = -1f
    var runWidth = 0f
    var segments = 0
    for (i in 0 until r.trailPoints) {
        val point = r.trailPoint(i)
        val alpha = (1f - (time - r.trailBorn(i)) / RainNumbers.TRAIL_LIFE).coerceIn(0f, 1f)
        val width = (0.88f + 0.49f * rainRadius(r.trailVolume(i))) * (0.61f + 0.39f * alpha)
        val o = width * 0.45f
        val x = point.x + point.normalX * o
        val y = point.y + point.normalY * o
        if (runAlpha < 0f) {
            path.rewind(); path.moveTo(x, y)
            runAlpha = alpha; runWidth = width
            continue
        }
        path.lineTo(x, y)
        segments++
        if (abs(alpha - runAlpha) > 0.1f || abs(width - runWidth) > 0.2f) {
            drawTrailRun(path, style, runAlpha, runWidth)
            path.rewind(); path.moveTo(x, y)
            runAlpha = alpha; runWidth = width; segments = 0
        }
    }
    if (segments > 0) drawTrailRun(path, style, runAlpha, runWidth)
    if (r.volume <= 0f) return

    val start = (r.distance / drawnRainRadius(r.volume)).coerceIn(0f, 1f)
    val motion = start * (r.speed / RainNumbers.RIVULET_MAX_SPEED).coerceIn(0f, 1f)
    drawSurfaceDrop(r.ledge, r.side, r.distance, r.volume, motion, sin(r.phase), style, path)
}

private fun DrawScope.drawTrailRun(path: Path, style: RainStyle, alpha: Float, width: Float) {
    if (alpha <= 0f) return
    drawPath(path, style.trail.copy(alpha = 0.52f * alpha), style = Stroke(width, cap = StrokeCap.Butt, join = StrokeJoin.Round))
    drawPath(path, style.shine.copy(alpha = 0.11f * alpha), style = Stroke(max(0.5f, width * 0.3f), cap = StrokeCap.Butt, join = StrokeJoin.Round))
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
