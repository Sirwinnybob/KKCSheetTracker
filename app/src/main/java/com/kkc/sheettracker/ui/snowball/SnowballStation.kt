package com.kkc.sheettracker.ui.snowball

/*
 * The Galaxy snowball: an armored battle ball of our own design (Winston picked it from the mockup
 * video on Dec 18, 2026). A plated sphere with two glowing vent bands, small window lights and a
 * tilted energy ring. When it is thrown it drifts into view, gathers energy into one glowing port,
 * then fires a fast icy snowball straight at the screen, which bursts into the usual splat.
 *
 * The same ball is the Galaxy look's icon (SnowballIcons.kt) and the flying station here.
 * Kept in step with the other app's copy of this file.
 */

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** How long the Galaxy snowball takes from first sight to impact (shared with the specialized scenes). */
internal const val STATION_APPROACH_MS = 3800L

/** Parts of the approach, as fractions of [STATION_APPROACH_MS]. */
private const val DRIFT_END = 0.36f
private const val FIRE_AT = 0.90f

private const val TILT = 0.35f
private const val TWO_PI = (2.0 * PI).toFloat()

private val Steel = Color(0xFF1C2232)
private val Vent = Color(0xFFFFB347)
private val VentCore = Color(0xFFFFE7A3)
private val Energy = Color(0xFF46B6FF)
private val EnergyPale = Color(0xFFBFE6FF)

private object StationArt {
    private val rnd = Random(17)
    /** Window lights as (latitude, longitude) pairs in radians. */
    val lights = FloatArray(70 * 2).also { a ->
        for (i in 0 until 70) {
            a[i * 2] = asin(rnd.nextFloat() * 1.8f - 0.9f)
            a[i * 2 + 1] = rnd.nextFloat() * TWO_PI
        }
    }
    /** Latitudes of the plating rings, in degrees. */
    val lats = floatArrayOf(-70f, -50f, -30f, -10f, 10f, 30f, 50f, 70f).map { it / 180f * PI.toFloat() }
}

/** Turns a point on the sphere into screen x, y (unit sphere) and depth z (> 0 faces us). */
private fun project(lat: Float, lon: Float, rot: Float, out: FloatArray) {
    val cl = cos(lat)
    val x = cl * sin(lon + rot)
    val y = sin(lat)
    val z = cl * cos(lon + rot)
    out[0] = x
    out[1] = y * cos(TILT) - z * sin(TILT)
    out[2] = y * sin(TILT) + z * cos(TILT)
}

/** Adds the part of a line along the sphere that faces us. [lat] and [lon] give point k of [n]. */
private inline fun Path.sphereLine(c: Offset, r: Float, rot: Float, n: Int, buf: FloatArray, lat: (Int) -> Float, lon: (Int) -> Float) {
    var prevVisible = false
    for (k in 0..n) {
        project(lat(k), lon(k), rot, buf)
        val x = c.x + buf[0] * r
        val y = c.y - buf[1] * r
        val visible = buf[2] > 0f
        if (visible && prevVisible) lineTo(x, y) else if (visible) moveTo(x, y)
        prevVisible = visible
    }
}

/**
 * The armored ball at [c], sphere radius [r] (the ring reaches about 1.55 r to each side).
 * [rot] turns it (radians), [time] in seconds makes the lights twinkle, [glow] 0..1 brightens the
 * ring as it charges. Small icons skip the plating lines, which would only blur at that size.
 */
internal fun DrawScope.drawArmoredStation(c: Offset, r: Float, rot: Float, time: Float = 0f, glow: Float = 0f, ring: Boolean = true) {
    if (r <= 0.5f) return
    val g = glow.coerceIn(0f, 1f)
    if (ring) stationRing(c, r, g, front = false)
    softDot(Energy, 0.18f + 0.2f * g, r * 1.3f, c)
    drawCircle(
        Brush.radialGradient(
            0f to Color(0xFFD5DCE8), 0.3f to Color(0xFF8792A8), 0.7f to Color(0xFF3A4358), 1f to Color(0xFF0E121C),
            center = c + Offset(-r * 0.38f, -r * 0.42f), radius = r * 1.45f
        ),
        r, c
    )
    val body = Path().apply { addOval(Rect(c, r)) }
    val buf = FloatArray(3)
    clipPath(body) {
        if (r >= 10f) {
            // Plating: rings of panels, offset band to band, so no one seam stands out.
            val plate = Path()
            val lats = StationArt.lats
            for (la in lats) plate.sphereLine(c, r, rot, 60, buf, { la }, { k -> k * TWO_PI / 60f })
            for (band in 0 until lats.size - 1) {
                val la0 = lats[band]
                val la1 = lats[band + 1]
                val step = if (kotlin.math.abs(la0) < 1f) 30 else 45
                val off = if (band % 2 == 1) 15 else 0
                var d = off
                while (d < 360 + off) {
                    val lo = d / 180f * PI.toFloat()
                    plate.sphereLine(c, r, rot, 6, buf, { k -> la0 + (la1 - la0) * k / 6f }, { lo })
                    d += step
                }
            }
            drawPath(plate, Steel.copy(alpha = 0.55f), style = Stroke(max(0.5f, r * 0.012f)))
        }
        // Two glowing vent bands, high and low (none at the middle).
        val vents = Path()
        for (la in floatArrayOf(58f, -58f)) {
            val lr = la / 180f * PI.toFloat()
            vents.sphereLine(c, r, rot, 90, buf, { lr }, { k -> k * TWO_PI / 90f })
        }
        drawPath(vents, Vent.copy(alpha = 0.35f), style = Stroke(r * 0.08f, cap = StrokeCap.Round))
        drawPath(vents, VentCore.copy(alpha = 0.95f), style = Stroke(max(0.6f, r * 0.018f), cap = StrokeCap.Round))
        // Window lights.
        val lights = StationArt.lights
        val s = max(0.5f, r * 0.018f)
        for (i in 0 until lights.size / 2) {
            project(lights[i * 2], lights[i * 2 + 1], rot, buf)
            val z = buf[2]
            if (z <= 0.1f) continue
            val p = Offset(c.x + buf[0] * r, c.y - buf[1] * r)
            val tw = 0.6f + 0.4f * sin(time * 2.3f + i)
            if (r >= 10f) softDot(Color(0xFFFFD27A), 0.3f * tw * z, s * 2.6f, p)
            drawCircle(Color(0xFFFFF2C8).copy(alpha = 0.9f * tw * z), s, p)
        }
        // Night side.
        drawCircle(
            Brush.radialGradient(
                0f to Color.Black.copy(alpha = 0.78f), 0.12f to Color.Black.copy(alpha = 0.78f), 1f to Color.Transparent,
                center = c + Offset(r * 0.6f, r * 0.55f), radius = r * 1.4f
            ),
            r, c
        )
    }
    // Lit rim.
    drawArc(
        Color(0xFFE6F0FF).copy(alpha = 0.6f), 165f, 110f, false,
        Offset(c.x - r, c.y - r), Size(r * 2f, r * 2f), style = Stroke(max(0.8f, r * 0.03f), cap = StrokeCap.Round)
    )
    if (ring) stationRing(c, r, g, front = true)
}

/** Half of the tilted energy ring: the back half goes behind the ball, the front half over it. */
private fun DrawScope.stationRing(c: Offset, r: Float, g: Float, front: Boolean) {
    rotate(-18f, c) {
        val topLeft = Offset(c.x - r * 1.55f, c.y - r * 0.36f)
        val sz = Size(r * 3.1f, r * 0.72f)
        val start = if (front) 0f else 180f
        val a = min(1f, 0.35f + 0.6f * g)
        val w = r * (0.09f + 0.12f * g)
        drawArc(Energy.copy(alpha = a * 0.35f), start, 180f, false, topLeft, sz, style = Stroke(w * 1.8f))
        drawArc(Energy.copy(alpha = a), start, 180f, false, topLeft, sz, style = Stroke(w * 0.7f))
        drawArc((if (g < 0.5f) EnergyPale else Color.White).copy(alpha = 0.9f), start, 180f, false, topLeft, sz, style = Stroke(max(0.7f, r * (0.025f + 0.02f * g))))
    }
}

// ------------------------------------------------------------------ the approach

/** Where the station parks: high up, on the other side from where the snowball lands. */
private fun DrawScope.parkSpot(cx: Float): Pair<Offset, Float> {
    val right = cx <= size.width / 2f
    return Offset(if (right) size.width * 0.70f else size.width * 0.30f, size.height * 0.24f) to (if (right) 1f else -1f)
}

/**
 * The Galaxy approach. [u] goes 0..1 over [STATION_APPROACH_MS]; the snowball lands on ([cx], [cy]).
 * 0 to 36 %: the station drifts in. 36 to 90 %: it charges up. 90 to 100 %: it fires.
 */
internal fun DrawScope.drawStationShot(cx: Float, cy: Float, u: Float, density: Float) {
    val time = u * STATION_APPROACH_MS / 1000f
    val base = min(size.width, size.height) * 0.13f
    drawRect(Night.copy(alpha = 0.5f * ease(u / 0.2f)))

    val (park, side) = parkSpot(cx)
    val start = Offset(park.x + side * size.width * 0.45f, -base * 1.8f)
    val d = easeOut(u / DRIFT_END)
    val charge = ((u - DRIFT_END) / (FIRE_AT - DRIFT_END)).coerceIn(0f, 1f)
    val fire = ((u - FIRE_AT) / (1f - FIRE_AT)).coerceIn(0f, 1f)
    val recoil = if (fire > 0f) sin(min(1f, fire * 2f) * PI.toFloat()) * base * 0.08f else 0f
    val pos = Offset(
        start.x + (park.x - start.x) * d,
        start.y + (park.y - start.y) * d + sin(time * 1.3f) * base * 0.04f - recoil
    )
    val r = base * (0.75f + 0.25f * d)
    val glow = if (fire > 0f) charge * (1f - fire) else charge
    drawArmoredStation(pos, r, 0.4f + time * 0.12f, time, glow * 0.9f)

    val emitter = pos + Offset(-r * 0.34f, r * 0.22f)
    if (charge > 0f && fire < 0.35f) drawCharge(emitter, r, charge * (1f - fire / 0.35f), time, density)
    if (fire > 0f) drawShot(emitter, Offset(cx, cy), fire, time, density)
}

/** Energy swirling into one glowing port. [c] 0..1 is how charged it is. */
private fun DrawScope.drawCharge(em: Offset, r: Float, c: Float, time: Float, density: Float) {
    softDot(Color(0xFF2A6CFF), 0.5f * c, r * 0.22f, em)
    // Sparks spiralling in.
    for (i in 0 until 46) {
        val a0 = bitHash(i, 61) * TWO_PI
        val sp = 0.7f + 0.6f * bitHash(i, 62)
        val frac = (time * 0.85f * sp + i / 46f) % 1f
        val dist = r * (0.12f + 1.5f * (1f - frac))
        val a = a0 + frac * 2.6f
        val p = em + Offset(cos(a) * dist, sin(a) * dist * 0.8f)
        val al = c * min(1f, frac * 3f) * 0.9f
        val s = (0.8f + 1.5f * frac) * density
        softDot(Color(0xFF7FD0FF), 0.35f * al, s * 3f, p)
        drawCircle(Color(0xFFE8F7FF).copy(alpha = al), s, p)
    }
    // Rings closing in on the core.
    for (j in 0 until 3) {
        val k = (time * 1.4f + j / 3f) % 1f
        val rr = r * 0.9f * (1f - k) + r * 0.05f
        drawCircle(Color(0xFF9FDCFF).copy(alpha = 0.5f * c * k), rr, em, style = Stroke((1f + 1.5f * k) * density))
    }
    // The core, pulsing as it grows.
    val pulse = 1f + 0.12f * sin(time * 22f)
    val core = (r * 0.04f + r * 0.22f * c * c) * pulse
    softDot(Color(0xFF3FA8FF), 0.45f * c, core * 3.2f, em)
    softDot(Color(0xFFBFEAFF), 0.8f * c, core * 1.6f, em)
    drawCircle(Color.White.copy(alpha = 0.95f * min(1f, c * 4f)), core, em)
}

/** The fired snowball rushing at the screen. [f] goes 0..1 from firing to impact. */
private fun DrawScope.drawShot(em: Offset, target: Offset, f: Float, time: Float, density: Float) {
    // Muzzle flash at the port.
    if (f < 0.5f) softDot(Color.White, 0.9f * (1f - f * 2f), min(size.width, size.height) * 0.08f, em)
    val e = f.pow(2.2f)
    val p = em + (target - em) * e
    val endR = min(size.width, size.height) * 0.22f
    val sr = 6f * density + (endR - 6f * density) * e
    // Speed lines around it.
    val la = 0.5f * min(1f, f * 3f)
    for (i in 0 until 40) {
        val a = bitHash(i, 71) * TWO_PI
        val d0 = sr * (1.1f + 0.5f * bitHash(i, 72))
        val len = (24f + 160f * e * (0.4f + 0.6f * bitHash(i, 73))) * density
        val dir = Offset(cos(a), sin(a))
        drawLine(Color(0xFFCFEAFF).copy(alpha = la), p + dir * d0, p + dir * (d0 + len), (1f + 1.5f * e) * density, StrokeCap.Round)
    }
    // Trail back toward the station.
    val tail = em + (target - em) * max(0f, e - 0.25f)
    drawLine(Color(0xFF9FDCFF).copy(alpha = 0.3f), tail, p, max(2f, sr * 0.9f), StrokeCap.Round)
    drawLine(Color(0xFF9FDCFF).copy(alpha = 0.6f), tail, p, max(2f, sr * 0.5f), StrokeCap.Round)
    softDot(Color(0xFF7FC8FF), 0.45f, sr * 1.5f, p)
    drawCircle(
        Brush.radialGradient(
            0f to Color.White, 0.55f to Color(0xFFDDEBFF), 1f to Color(0xFF8FB4E8),
            center = p + Offset(-sr * 0.3f, -sr * 0.35f), radius = sr * 1.3f
        ),
        sr, p
    )
    // Packed-snow lumps.
    for (i in 0 until 14) {
        val a = bitHash(i, 74) * TWO_PI + time
        val dd = sr * (0.2f + 0.6f * bitHash(i, 75))
        softDot(Color.White, 0.5f, sr * (0.08f + 0.1f * bitHash(i, 76)), p + Offset(cos(a) * dd, sin(a) * dd))
    }
}

/** A small rumble while the station charges, in px, for the screen jolt. 0 outside the charge. */
internal fun stationRumble(ms: Long, density: Float): Float {
    val u = ms / STATION_APPROACH_MS.toFloat()
    if (u < 0.62f || u >= FIRE_AT) return 0f
    val ramp = (u - 0.62f) / (FIRE_AT - 0.62f)
    return sin(ms / 1000f * 70f) * 2.5f * density * ramp
}

/** Light rays from the burst, for the first moments after impact. */
internal fun DrawScope.drawStationImpactRays(cx: Float, cy: Float, sinceMs: Long, density: Float) {
    val tt = sinceMs / 1000f
    if (tt < 0f || tt >= 0.7f) return
    val fade = 1f - tt / 0.7f
    val len = max(size.width, size.height) * (0.3f + 0.7f * min(1f, tt * 3f))
    val c = Offset(cx, cy)
    for (i in 0 until 24) {
        val a = bitHash(i, 81) * TWO_PI
        val w = (3f + 6f * bitHash(i, 82)) * density
        val end = c + Offset(cos(a), sin(a)) * len
        drawLine(Color(0xFFBFE6FF).copy(alpha = 0.15f * fade), c, end, w * 2.2f, StrokeCap.Round)
        drawLine(Color(0xFFBFE6FF).copy(alpha = 0.35f * fade), c, end, w, StrokeCap.Round)
    }
}
