package com.kkc.sheettracker.ui.effects

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh
import kotlin.random.Random

// ─────────────────────────────────────────────────────────────────────────────────────────────────
// Oregon Rain water. Plain Kotlin so the simulation can run in JVM tests.
//
// Units are dp and seconds, in the window's coordinates. Everything is slow on purpose: water
// gathers, waits, then moves.
//
// Ledges are the rounded rectangles on screen (cards, tiles inside cards, the navbar). The eave is
// the header's bottom edge (in KKC landscape, the top of the content). Water:
//   1. condenses into hanging drops under the eave,
//   2. a drop that grows heavy stretches, its neck snaps (often leaving a tiny drop behind) and it
//      falls; what stays springs back up and bounces,
//   3. it falls through air with drag (small drops fall slower), leans with the wind and rings
//      (its width swings and settles),
//   4. lands on the top edge of the first ledge below it as a bead that jiggles; a heavy drop
//      throws a droplet or two up, which land nearby,
//   5. beads merge; a heavy bead gathers speed and creeps toward the nearer end of its edge,
//   6. over the corner it becomes a rivulet that runs down the side, faster when it is heavier,
//      leaving a wet trail and now and then a small droplet that clings to the side,
//   7. under the bottom corner it hangs, slides a little inward along the underside, grows, and
//      drips onto the next ledge below (a tile, a card, the navbar),
//   8. off the last ledge it falls out of sight at the bottom of the screen.
// Near raindrops land on top edges at every level (a tile inside a card as well as the card), and
// now and then a far one does too, which keeps every edge a little wet.
//
// Water on a ledge is kept relative to that ledge, so it scrolls with its card. When a ledge goes
// away (its card scrolled out of the list, a dialog closed) its water goes with it.
// ─────────────────────────────────────────────────────────────────────────────────────────────────

/** The numbers behind the water. */
object RainNumbers {
    const val GRAVITY = 520f            // dp/s², gentle
    const val TERMINAL = 360f           // dp/s, the heaviest drops never fall faster
    const val TERMINAL_SMALL = 150f     // dp/s, the smallest drops (air drag holds them back)
    const val TERMINAL_RADIUS = 3.6f    // √volume at which a drop reaches TERMINAL
    const val DRIFT = 0.3f              // a falling drop moves sideways by wind × this per dp it falls
    const val WOBBLE = 0.18f            // a released drop rings: its width swings by this and settles
    const val WOBBLE_DAMP = 5f          // 1/s
    const val EAVE_SITES_PER_DP = 1f / 96f
    const val EAVE_GROWTH_MIN = 0.30f   // volume per second at each eave site
    const val EAVE_GROWTH_MAX = 0.64f
    const val DETACH_MIN = 7.2f         // an eave drop lets go between these volumes
    const val DETACH_MAX = 10.0f
    const val CORNER_DETACH_MIN = 3.8f  // a drop under a card's corner lets go sooner
    const val CORNER_DETACH_MAX = 5.6f
    const val MAX_DROP_VOL = 10.5f      // cap merged beads/drips so drops never balloon
    const val KEEP_AFTER_DETACH = 0.18f // fraction that stays hanging
    const val SATELLITE_MIN = 3f        // a drop at least this heavy leaves a tiny drop behind
    const val SATELLITE_DELAY = 0.07f   // s after the main drop
    const val RECOIL_DAMP = 3.2f        // 1/s: how fast the drop left hanging stops bouncing
    const val UNDERSIDE_CREEP = 2.5f    // dp/s a corner drop slides inward along the underside
    const val UNDERSIDE_MIN = 2f        // and how far past the bottom tangent it settles
    const val UNDERSIDE_MAX = 9f
    const val SLIDE_VOL = 3.5f          // a top bead starts to creep above this volume
    const val CREEP_BASE = 5f           // creep speed = base + perRadius × √volume, dp/s
    const val CREEP_PER_RADIUS = 3.2f
    const val CREEP_MAX = 16f
    const val CREEP_ACCEL = 2.5f        // 1/s: a bead gathers speed rather than jumping to it
    const val CREEP_START = 0.35f       // fraction of its creep speed a bead starts with
    const val EVAPORATE = 0.035f        // volume per second lost by a small resting bead
    const val GONE_VOL = 0.25f
    const val RIVULET_CORNER_SPEED = 7f // surface tension keeps water moving when the edge flattens
    const val RIVULET_UNDER_SPEED = 9f  // round a bottom corner it slows almost to a stop
    const val RIVULET_UNDER_GRIP = 6f   // 1/s: how quickly it slows there
    const val SAG_START = 0.62f         // where round a bottom corner a drop starts to hang (normal's y)
    const val RIVULET_MIN_SPEED = 14f   // stick-slip between these speeds on the side
    const val RIVULET_MAX_SPEED = 30f
    const val RIVULET_LIGHT = 0.72f     // a light rivulet runs at this fraction of a heavy one's speed
    const val RIVULET_LOSS = 0.06f      // volume per dp left in the trail (capped so it arrives)
    const val CLING_GAP_MIN = 12f       // dp between the droplets a rivulet leaves on the side
    const val CLING_GAP_MAX = 30f
    const val CLING_VOL_MIN = 0.3f
    const val CLING_VOL_MAX = 0.55f
    const val CLING_KEEP = 2.4f         // a rivulet lighter than this leaves nothing behind
    const val CLING_EVAPORATE = 0.04f
    const val TRAIL_LIFE = 4.0f         // seconds a wet trail point stays visible
    const val TRAIL_STEP = 3f           // dp between trail points
    const val MERGE_GAP = 1f            // beads touch when their gap is below this
    const val JIGGLE_DAMP = 4.5f        // 1/s: how fast a bead stops jiggling after a hit
    const val SPLASH_LIFE = 0.55f
    const val SPRAY_MIN = 4f            // a drop this heavy throws up droplets when it lands
    const val SPRAY_VOL = 0.45f
    const val FRONT_DEPTH = 0.64f       // streaks nearer than this draw in front of cards
    const val STREAK_PASS_THROUGH = 0.62f // fraction of near streaks that never hit any card
    const val EAVE_PASS_THROUGH = 0.45f   // fraction of eave drips that fall past all cards
    const val CORNER_PASS_THROUGH = 0.30f // fraction of corner drips that miss lower cards
    const val RAIN_DENSITY = 86f / 1_024_000f  // background streaks per dp² at amount 1
    const val RAIN_MIN_SPEED = 230f
    const val RAIN_MAX_SPEED = 310f
    const val RAIN_DROP_MIN = 0.85f
    const val RAIN_DROP_MAX = 1.45f
    const val STREAK_LAND = 0.24f       // a near streak that can land ends on a crossed top edge this often
    const val LAND_RATE = 0.00032f      // far drops landing per second per dp of top edge, × amount
    const val AMOUNT = 0.78f
    const val WIND = 0.12f
    const val MAX_STEP = 0.05f          // a long frame never jumps the water further than this
    /** Drawn radius of a drop, dp per √volume. */
    const val DRAW_SIZE = 2.32f
    /** Most drops alive at once (a safety cap; the steady state is far below it). */
    const val MAX_BEADS = 160
    const val MAX_FALLING = 60
    const val MAX_CLINGING = 90
}

fun rainRadius(volume: Float): Float = sqrt(max(0f, volume))

/** Terminal speed of a falling drop: air drag holds small drops back. */
fun rainTerminal(volume: Float): Float =
    RainNumbers.TERMINAL_SMALL + (RainNumbers.TERMINAL - RainNumbers.TERMINAL_SMALL) *
        (rainRadius(volume) / RainNumbers.TERMINAL_RADIUS).coerceIn(0f, 1f)

/** Resting on a ledge's top edge. [dx] is from the ledge's left. */
class RainBead internal constructor(val ledge: RainLedge, var dx: Float, var volume: Float, val wobble: Float) {
    val x get() = ledge.left + dx
    /** 0..1, set by a hit or a merge; it settles. */
    var jiggle = 0f; internal set
    var jigglePhase = 0f; internal set
    /** Creep speed (dp/s) and the end it creeps to (0 while it rests). */
    var speed = 0f; internal set
    var dir = 0; internal set
}

/** A small droplet a rivulet left on a ledge's side; it dries, or the next rivulet takes it along. */
class RainCling internal constructor(val ledge: RainLedge, val side: Int, val distance: Float, var volume: Float)

/** Running around either side of a ledge, with distance measured from its top tangent. */
class RainRivulet internal constructor(
    val ledge: RainLedge,
    val side: Int,
    var distance: Float,
    var volume: Float,
    var phase: Float,
    var speed: Float
) {
    /** Wet trail: (distance, time, volume) in [trail], oldest first. */
    internal val trail = ArrayList<Float>()
    val trailPoints get() = trail.size / TRAIL_STRIDE
    internal fun trailPoint(i: Int) = ledge.runoffAt(side, trail[i * TRAIL_STRIDE])
    fun trailBorn(i: Int) = trail[i * TRAIL_STRIDE + 1]
    fun trailVolume(i: Int) = trail[i * TRAIL_STRIDE + 2]
    internal val edge get() = ledge.runoffAt(side, distance)
    /** Where along the run it leaves its next clinging droplet (0 until it starts). */
    internal var nextCling = 0f

    internal companion object {
        const val TRAIL_STRIDE = 3
    }
}

/** Hanging under a ledge's bottom edge (or under the eave). [dx] is from the ledge's left. */
class RainHanging internal constructor(val ledge: RainLedge, var dx: Float, var volume: Float, val growth: Float, var limit: Float, var sway: Float) {
    val x get() = ledge.left + dx
    val y get() = ledge.bottom
    /** Where it formed; a corner drop slides from there to [settle]. */
    internal var home = dx
    internal var settle = dx
    /** 0..1 right after a drop let go: what stays springs up and bounces. */
    var recoil = 0f; internal set
    internal var recoilPhase = 0f
    /** How far the bulb hangs: 1 at rest; the spring after a release moves it. */
    val stretch get() = 1f - 0.45f * recoil * cos(recoilPhase)
    internal val bulbX get() = x + sin(sway) * 0.4f
    internal val bulbY get() = y + hangingBulbOffset(volume) * stretch
}

internal fun drawnRainRadius(volume: Float) = rainRadius(volume) * RainNumbers.DRAW_SIZE
internal fun hangingRadius(volume: Float) = drawnRainRadius(volume) * 0.9f
internal fun hangingBulbOffset(volume: Float) = hangingRadius(volume) * (1.05f + 0.033f * volume)

class RainFalling internal constructor(
    x: Float,
    var y: Float,
    val volume: Float,
    var vy: Float,
    private val launchRadius: Float,
    /** A tiny drop (left at a pinch-off or thrown up by a splash): it makes no splash. */
    val small: Boolean = false,
    /** Falls in front of the card plane without landing on any ledge. */
    val passesThrough: Boolean = false
) {
    var x = x; internal set
    /** Sideways speed of a thrown droplet (dp/s); the wind's lean comes on top. */
    var vx = 0f; internal set
    internal var age = 0f
    internal var landed = false
    val terminal = rainTerminal(volume)
    private val shapeProgress get() = (age / 0.12f).coerceIn(0f, 1f)
    private val radius get() = drawnRainRadius(volume) * 0.85f
    /** The ring after release: positive widens and shortens the drop, negative the other way. */
    internal val ring get() = RainNumbers.WOBBLE * exp(-age * RainNumbers.WOBBLE_DAMP) *
        sin(age * 26f / sqrt(max(1f, radius)))
    internal val radiusX get() = (launchRadius + (radius * 0.9f - launchRadius) * shapeProgress) * (1f + ring)
    internal val radiusY get() =
        (launchRadius + (radius * (1f + min(1.4f, max(0f, vy) / 260f)) - launchRadius) * shapeProgress) * (1f - ring)
}

class RainSplash internal constructor(val x: Float, val y: Float, val size: Float) {
    var age = 0f; internal set
    /** Three spray bits: sideways (-1..1) and how high (0.6..1). */
    val bits = FloatArray(6)
}

class RainStreak internal constructor() {
    var x = 0f; internal set
    var y = 0f; internal set
    var depth = 0f; internal set
    var speed = 0f; internal set
    var length = 0f; internal set
    var alpha = 0f; internal set
    internal var windResponse = 1f
    internal var slope = 0f
    /** True when this raindrop streaks all the way down without landing on any card. */
    var passesThrough = false; internal set
    /** Near streaks are drawn in front of the cards (and may land on them), the rest behind. */
    val front get() = depth > RainNumbers.FRONT_DEPTH
}

/** A tiny drop due to fall from [hanging] at [at] (the thread left when the neck snapped). */
private class RainSatellite(val hanging: RainHanging, val at: Float)

/**
 * One step of a fall with quadratic air drag, dv/dt = g (1 − v²/vt²), solved exactly so the drop
 * moves the same at any frame rate. Returns the new speed and the distance fallen.
 */
internal fun rainFallStep(vy: Float, terminal: Float, dt: Float): Pair<Float, Float> {
    val g = RainNumbers.GRAVITY.toDouble()
    val vt = terminal.toDouble()
    val v0 = (vy / terminal).toDouble().coerceIn(-0.995, 0.99999)
    val u0 = 0.5 * ln((1 + v0) / (1 - v0))
    val u1 = u0 + g * dt / vt
    fun lnCosh(u: Double): Double { val a = abs(u); return a + ln(1 + exp(-2 * a)) - ln(2.0) }
    return (vt * tanh(u1)).toFloat() to (vt * vt / g * (lnCosh(u1) - lnCosh(u0))).toFloat()
}

/**
 * Tracks active page scrolling (either a finger drag past touch slop or fling/list inertia
 * translating card ledges) so all rain drawing and stepping pause and hide until [SETTLE_MS] after
 * scrolling comes to rest.
 */
class RainScrollGuard {
    var dragging = false
        private set
    private var lastMotionMs = 0L
    private var active = false

    val isScrolling: Boolean
        get() = active

    fun setDragging(dragging: Boolean, nowMs: Long): Boolean {
        if (dragging) {
            this.dragging = true
            lastMotionMs = nowMs
            active = true
        } else if (this.dragging) {
            this.dragging = false
            lastMotionMs = nowMs
        }
        return active
    }

    fun onLedgeMoved(
        oldLeft: Float,
        oldTop: Float,
        oldWidth: Float,
        oldHeight: Float,
        newLeft: Float,
        newTop: Float,
        newWidth: Float,
        newHeight: Float,
        minShift: Float,
        sizeTolerance: Float,
        nowMs: Long
    ): Boolean {
        val sameSize = abs(oldWidth - newWidth) <= sizeTolerance && abs(oldHeight - newHeight) <= sizeTolerance
        val shifted = abs(oldLeft - newLeft) >= minShift || abs(oldTop - newTop) >= minShift
        if (sameSize && shifted) {
            lastMotionMs = nowMs
            active = true
        }
        return active
    }

    fun remainingSettleMs(nowMs: Long): Long {
        if (!active) return 0L
        if (dragging) return SETTLE_MS
        val elapsed = (nowMs - lastMotionMs).coerceAtLeast(0L)
        val remaining = SETTLE_MS - elapsed
        if (remaining <= 0L) {
            active = false
            return 0L
        }
        return remaining
    }

    fun reset() {
        dragging = false
        lastMotionMs = 0L
        active = false
    }

    companion object {
        const val SETTLE_MS = 280L
    }
}

class RainWater(seed: Int = 7, val amount: Float = RainNumbers.AMOUNT, val wind: Float = RainNumbers.WIND) {
    private val rnd = Random(seed)
    var time = 0f; private set
    var width = 0f; private set
    var height = 0f; private set
    /** Background streaks start above this line (the header's bottom). */
    var skyTop = 0f; private set

    private val ledgeMap = LinkedHashMap<Any, RainLedge>()
    val ledges: Collection<RainLedge> get() = ledgeMap.values
    val beads = ArrayList<RainBead>()
    val rivulets = ArrayList<RainRivulet>()
    val clinging = ArrayList<RainCling>()
    val hanging = ArrayList<RainHanging>()
    val falling = ArrayList<RainFalling>()
    val splashes = ArrayList<RainSplash>()
    val streaks = ArrayList<RainStreak>()
    private val satellites = ArrayList<RainSatellite>()
    private var eaveWidth = -1f

    private fun between(a: Float, b: Float) = a + (b - a) * rnd.nextFloat()

    /** The window size in dp. Rebuilds the background streaks when it changes. */
    fun setSize(width: Float, height: Float, skyTop: Float = 0f) {
        this.skyTop = skyTop
        if (width == this.width && height == this.height) return
        this.width = width
        this.height = height
        streaks.clear()
        val count = (RainNumbers.RAIN_DENSITY * width * height * amount).toInt().coerceAtMost(400)
        repeat(count) { streaks.add(RainStreak().also { resetStreak(it, first = true) }) }
    }

    private fun resetStreak(s: RainStreak, first: Boolean) {
        s.depth = rnd.nextFloat()
        s.x = between(-60f, width + 20f)
        s.y = if (first) between(skyTop, max(skyTop + 1f, height)) else between(skyTop - 120f, skyTop - 10f)
        s.speed = RainNumbers.RAIN_MIN_SPEED + (RainNumbers.RAIN_MAX_SPEED - RainNumbers.RAIN_MIN_SPEED) * s.depth
        s.length = 14f + 19f * s.depth
        s.alpha = 0.13f + 0.20f * s.depth
        s.windResponse = 1f
        s.passesThrough = true
        if (s.front) {
            s.speed *= between(1.14f, 1.44f)
            // The streak represents a fast raindrop and its motion trail across the glass.
            s.length = s.speed * between(0.055f, 0.11f)
            s.alpha = (0.22f + 0.23f * s.depth) * between(0.78f, 1f)
            s.windResponse = between(0.84f, 1.16f)
            s.passesThrough = rnd.nextFloat() < RainNumbers.STREAK_PASS_THROUGH
        }
        s.slope = wind * s.windResponse
    }

    /** Add or move a ledge (dp, window coordinates). Water on it moves with it. */
    fun setLedge(key: Any, left: Float, top: Float, right: Float, bottom: Float, radius: Float, eave: Boolean = false) {
        val ledge = ledgeMap.getOrPut(key) { RainLedge(key) }
        ledge.left = left; ledge.top = top; ledge.right = right; ledge.bottom = bottom
        ledge.radius = min(radius, min((bottom - top) / 2f, (right - left) / 2f)).coerceAtLeast(0f)
        ledge.eave = eave
        if (eave && abs(ledge.width - eaveWidth) > 1f) seedEave(ledge)
    }

    /** A ledge went away; its water goes with it. */
    fun removeLedge(key: Any) {
        val ledge = ledgeMap.remove(key) ?: return
        beads.removeAll { it.ledge === ledge }
        rivulets.removeAll { it.ledge === ledge }
        clinging.removeAll { it.ledge === ledge }
        hanging.removeAll { it.ledge === ledge }
        satellites.removeAll { it.hanging.ledge === ledge }
        if (ledge.eave) eaveWidth = -1f
    }

    fun clear() {
        ledgeMap.clear(); beads.clear(); rivulets.clear(); clinging.clear(); hanging.clear(); falling.clear()
        splashes.clear(); satellites.clear()
        eaveWidth = -1f
    }

    private fun seedEave(eave: RainLedge) {
        hanging.removeAll { it.ledge === eave }
        eaveWidth = eave.width
        val span = eave.width - 2f * eave.radius
        if (span <= 0f) return
        val n = max(2, (eave.width * RainNumbers.EAVE_SITES_PER_DP).toInt())
        for (i in 0 until n) {
            val dx = eave.radius + (i + between(0.15f, 0.85f)) * span / n
            val growth = between(RainNumbers.EAVE_GROWTH_MIN, RainNumbers.EAVE_GROWTH_MAX)
            hanging.add(RainHanging(eave, dx, between(0.5f, 6.5f), growth, detachLimit(growth), rnd.nextFloat() * 6.28f))
        }
    }

    private fun detachLimit(growth: Float) =
        if (growth > 0f) between(RainNumbers.DETACH_MIN, RainNumbers.DETACH_MAX)
        else between(RainNumbers.CORNER_DETACH_MIN, RainNumbers.CORNER_DETACH_MAX)

    /** True when water can land on this ledge (not the eave, and below the header). */
    private fun catches(l: RainLedge) = !l.eave && l.top >= skyTop - 0.5f && l.width > 4f

    /** The highest ledge whose top edge lies between [y0] and [y1] at [x]. */
    internal fun ledgeBelow(x: Float, y0: Float, y1: Float): Pair<RainLedge, Float>? {
        var best: RainLedge? = null
        var bestY = 0f
        for (l in ledgeMap.values) {
            if (!catches(l)) continue
            val ty = l.topAt(x) ?: continue
            if (y0 <= ty + 0.5f && y1 >= ty && (best == null || ty < bestY)) { best = l; bestY = ty }
        }
        return best?.let { it to bestY }
    }

    /** Water arriving on a ledge's top at [x]. It joins a bead it touches, which jiggles. */
    internal fun addBead(ledge: RainLedge, x: Float, volume: Float) {
        val dx = x - ledge.left
        for (b in beads) {
            if (b.ledge === ledge && abs(b.dx - dx) < rainRadius(b.volume) + rainRadius(volume) + RainNumbers.MERGE_GAP) {
                val combined = min(RainNumbers.MAX_DROP_VOL, b.volume + volume)
                b.dx = (b.dx * b.volume + dx * volume) / (b.volume + volume)
                b.speed *= b.volume / (b.volume + volume)
                b.jiggle = min(1f, b.jiggle + 0.9f * volume / (b.volume + volume) + 0.15f)
                b.volume = combined
                return
            }
        }
        if (beads.size >= RainNumbers.MAX_BEADS) return
        beads.add(RainBead(ledge, dx, min(RainNumbers.MAX_DROP_VOL, volume), rnd.nextFloat() * 6.28f).also { it.jiggle = 0.6f })
    }

    /** Water reaching a bottom corner (on [side]) hangs there, then slides a little inward. */
    private fun addHanging(ledge: RainLedge, dx: Float, side: Int, volume: Float) {
        for (h in hanging) {
            if (h.ledge === ledge && h.growth == 0f && abs(h.home - dx) < 1f) {
                h.volume = min(RainNumbers.MAX_DROP_VOL, h.volume + volume)
                return
            }
        }
        hanging.add(RainHanging(ledge, dx, min(RainNumbers.MAX_DROP_VOL, volume), 0f, detachLimit(0f), sway = 0f).also {
            val room = max(0f, ledge.width / 2f - ledge.radius - 2f)
            it.settle = dx - side * min(room, between(RainNumbers.UNDERSIDE_MIN, RainNumbers.UNDERSIDE_MAX))
        })
    }

    private fun splash(x: Float, y: Float, size: Float) {
        val s = RainSplash(x, y, size)
        for (i in 0 until 3) { s.bits[i * 2] = between(-1f, 1f); s.bits[i * 2 + 1] = between(0.6f, 1f) }
        splashes.add(s)
    }

    /** Move the water on by [seconds] (capped, so a long pause never jumps it). */
    fun step(seconds: Float) {
        val dt = min(seconds, RainNumbers.MAX_STEP)
        if (dt <= 0f) return
        time += dt

        stepRain(dt)
        stepFalling(dt)
        stepHanging(dt)
        stepRivulets(dt)
        stepBeads(dt)

        val clingIt = clinging.iterator()
        while (clingIt.hasNext()) {
            val c = clingIt.next()
            c.volume -= RainNumbers.CLING_EVAPORATE * dt
            if (c.volume <= 0.12f) clingIt.remove()
        }
        val splashIt = splashes.iterator()
        while (splashIt.hasNext()) {
            val s = splashIt.next()
            s.age += dt
            if (s.age > RainNumbers.SPLASH_LIFE) splashIt.remove()
        }
    }

    /** Background rain. A near streak that crosses a top edge may end there; a far drop lands now and then. */
    private fun stepRain(dt: Float) {
        val gust = 0.1f * sin(time * 0.8f)
        for (s in streaks) {
            s.slope = if (s.front) wind * (s.windResponse + gust) else wind
            val fall = s.speed * dt
            val y0 = s.y
            s.y += fall
            s.x += s.slope * fall
            if (s.front && !s.passesThrough && s.y > skyTop) {
                val hit = ledgeBelow(s.x, y0, s.y)
                if (hit != null && rnd.nextFloat() < RainNumbers.STREAK_LAND) {
                    addBead(hit.first, s.x, between(RainNumbers.RAIN_DROP_MIN, RainNumbers.RAIN_DROP_MAX))
                    splash(s.x, hit.second, 0.55f)
                    resetStreak(s, first = false)
                    continue
                }
            }
            if (s.y - s.length > height) resetStreak(s, first = false)
        }
        var topLength = 0f
        for (l in ledgeMap.values) if (catches(l)) topLength += l.width
        if (topLength > 0f && rnd.nextFloat() < RainNumbers.LAND_RATE * topLength * amount * dt) {
            var pick = rnd.nextFloat() * topLength
            for (l in ledgeMap.values) {
                if (!catches(l)) continue
                pick -= l.width
                if (pick <= 0f) {
                    val x = between(l.left + 2f, l.right - 2f)
                    addBead(l, x, between(RainNumbers.RAIN_DROP_MIN, RainNumbers.RAIN_DROP_MAX))
                    splash(x, l.topAt(x) ?: l.top, 0.7f)
                    break
                }
            }
        }
    }

    /** Falling drops: drag, a lean with the wind, and a sweep of the visible bottom against the ledges. */
    private fun stepFalling(dt: Float) {
        val count = falling.size
        for (i in 0 until count) {
            val f = falling[i]
            val leadingEdge = if (f.age == 0f) f.y else f.y + f.radiusY
            val (vy, dy) = rainFallStep(f.vy, f.terminal, dt)
            f.vy = vy
            f.y += dy
            f.x += wind * RainNumbers.DRIFT * max(0f, dy) + f.vx * dt
            f.vx *= exp(-dt * 1.5f)
            f.age += dt
            val hit = if (dy > 0f && !f.passesThrough) ledgeBelow(f.x, leadingEdge, f.y + f.radiusY) else null
            if (hit != null) {
                land(f, hit.first, hit.second)
                f.landed = true
            }
        }
        falling.removeAll { it.landed || it.y - it.radiusY > height }
    }

    private fun land(f: RainFalling, ledge: RainLedge, y: Float) {
        if (f.small) { addBead(ledge, f.x, f.volume); return }
        var volume = f.volume * 0.92f
        // A heavy drop throws a droplet or two up; they land nearby (or fall past the edge).
        if (f.volume >= RainNumbers.SPRAY_MIN && falling.size < RainNumbers.MAX_FALLING - 2) {
            val n = if (f.volume > 8f) 2 else 1
            val first = if (rnd.nextBoolean()) 1f else -1f
            for (k in 0 until n) {
                val sign = if (k == 0) first else -first
                val v = RainNumbers.SPRAY_VOL * between(0.75f, 1.2f)
                volume -= v
                falling.add(RainFalling(f.x + sign * 2f, y - 1.5f, v, -between(45f, 85f), 0.8f, small = true).also {
                    it.vx = sign * between(18f, 40f)
                })
            }
        }
        addBead(ledge, f.x, volume)
        splash(f.x, y, min(1.6f, 0.6f + f.volume / 10f))
    }

    /** Hanging drops grow, stretch and let go; corner drops slide a little in along the underside. */
    private fun stepHanging(dt: Float) {
        val satIt = satellites.iterator()
        while (satIt.hasNext()) {
            val s = satIt.next()
            if (time < s.at) continue
            satIt.remove()
            val h = s.hanging
            if (h.volume < 0.6f || falling.size >= RainNumbers.MAX_FALLING || h !in hanging) continue
            val v = min(0.35f, h.volume * 0.25f)
            h.volume -= v
            falling.add(RainFalling(h.x, h.y + 1f, v, 20f, 0.7f, small = true))
        }
        val hangingIt = hanging.iterator()
        while (hangingIt.hasNext()) {
            val h = hangingIt.next()
            if (h.recoil > 0.01f) {
                h.recoil *= exp(-dt * RainNumbers.RECOIL_DAMP)
                h.recoilPhase += dt * 15f
            } else h.recoil = 0f
            if (h.growth == 0f && h.dx != h.settle) {
                val move = RainNumbers.UNDERSIDE_CREEP * dt
                h.dx = if (abs(h.settle - h.dx) <= move) h.settle else h.dx + move * (if (h.settle > h.dx) 1f else -1f)
            }
            if (h.volume < h.limit) h.volume = min(h.limit, h.volume + h.growth * dt)
            if (h.volume < h.limit || falling.size >= RainNumbers.MAX_FALLING) {
                h.sway += dt * 1.3f
                continue
            }
            val keep = h.volume * RainNumbers.KEEP_AFTER_DETACH
            val passChance = when {
                h.ledge.eave -> RainNumbers.EAVE_PASS_THROUGH
                amount > 0f -> RainNumbers.CORNER_PASS_THROUGH
                else -> 0f
            }
            val missCards = passChance > 0f && rnd.nextFloat() < passChance
            falling.add(
                RainFalling(
                    h.bulbX,
                    h.bulbY,
                    min(RainNumbers.MAX_DROP_VOL, h.volume - keep),
                    8f,
                    hangingRadius(h.volume),
                    passesThrough = missCards
                )
            )
            if (h.volume >= RainNumbers.SATELLITE_MIN) satellites.add(RainSatellite(h, time + RainNumbers.SATELLITE_DELAY))
            h.volume = keep
            h.limit = detachLimit(h.growth)
            h.recoil = 1f
            h.recoilPhase = 0f
            if (h.growth == 0f && h.volume < 0.6f) hangingIt.remove()
        }
    }

    /** Rivulets run down the side, stick and slip, leave droplets and gather under the bottom corner. */
    private fun stepRivulets(dt: Float) {
        val stride = RainRivulet.TRAIL_STRIDE
        val rivIt = rivulets.iterator()
        while (rivIt.hasNext()) {
            val r = rivIt.next()
            // Drop trail points that have dried.
            var dry = 0
            while (dry < r.trail.size && time - r.trail[dry + 1] >= RainNumbers.TRAIL_LIFE) dry += stride
            if (dry > 0) r.trail.subList(0, dry).clear()
            if (r.volume == 0f) {
                if (r.trail.isEmpty()) rivIt.remove()
                continue
            }
            r.phase += dt * 2.1f
            val slip = 0.5f + 0.5f * sin(r.phase)
            val heavy = ((r.volume - 1.2f) / 8f).coerceIn(0f, 1f)
            val sideSpeed = (RainNumbers.RIVULET_MIN_SPEED +
                (RainNumbers.RIVULET_MAX_SPEED - RainNumbers.RIVULET_MIN_SPEED) * slip * slip) *
                (RainNumbers.RIVULET_LIGHT + (1f - RainNumbers.RIVULET_LIGHT) * heavy)
            val edge = r.edge
            // Round the bottom corner the pull along the edge fades as it turns flat, so the water
            // slows and gathers before it hangs.
            val under = edge.normalY > 0f
            val slowest = if (under) RainNumbers.RIVULET_UNDER_SPEED else RainNumbers.RIVULET_CORNER_SPEED
            val along = if (under) edge.normalX * edge.normalX else abs(edge.normalX)
            val targetSpeed = slowest + (sideSpeed - slowest) * along
            val grip = if (under && targetSpeed < r.speed) RainNumbers.RIVULET_UNDER_GRIP else 5f
            r.speed += (targetSpeed - r.speed) * (1f - exp(-dt * grip))
            val before = r.distance
            val nextDistance = min(r.ledge.runoffLength, r.distance + r.speed * dt)
            val travel = max(0f, nextDistance - r.distance)
            r.distance = nextDistance
            r.volume = max(1.2f, r.volume - RainNumbers.RIVULET_LOSS * travel * 0.15f)
            // It takes along droplets earlier rivulets left on this side...
            val reach = rainRadius(r.volume) + 1f
            val clingIt = clinging.iterator()
            while (clingIt.hasNext()) {
                val c = clingIt.next()
                if (c.ledge === r.ledge && c.side == r.side && c.distance > before && c.distance <= r.distance + reach) {
                    r.volume += c.volume
                    clingIt.remove()
                }
            }
            // ...and on the straight side now and then leaves one of its own behind.
            if (r.nextCling == 0f) r.nextCling = r.distance + between(RainNumbers.CLING_GAP_MIN, RainNumbers.CLING_GAP_MAX)
            if (abs(edge.normalX) > 0.7f && r.distance >= r.nextCling) {
                if (r.volume > RainNumbers.CLING_KEEP && clinging.size < RainNumbers.MAX_CLINGING) {
                    val v = between(RainNumbers.CLING_VOL_MIN, RainNumbers.CLING_VOL_MAX)
                    r.volume -= v
                    clinging.add(RainCling(r.ledge, r.side, max(0f, before - rainRadius(r.volume) - 1f), v))
                }
                r.nextCling = r.distance + between(RainNumbers.CLING_GAP_MIN, RainNumbers.CLING_GAP_MAX)
            }
            val atBottom = r.distance >= r.ledge.runoffLength
            if (r.trail.isEmpty() || r.distance - r.trail[r.trail.size - stride] >= RainNumbers.TRAIL_STEP || atBottom) {
                r.trail.add(r.distance)
                r.trail.add(time)
                r.trail.add(r.volume)
            }
            if (atBottom) {
                val dx = if (r.side < 0) r.ledge.radius else r.ledge.width - r.ledge.radius
                addHanging(r.ledge, dx, r.side, r.volume)
                r.volume = 0f
            }
        }
    }

    /** Beads: small ones dry up, heavy ones gather speed toward the nearer end and go over the corner. */
    private fun stepBeads(dt: Float) {
        val beadIt = beads.iterator()
        while (beadIt.hasNext()) {
            val b = beadIt.next()
            val l = b.ledge
            if (b.jiggle > 0.01f) {
                b.jiggle *= exp(-dt * RainNumbers.JIGGLE_DAMP)
                b.jigglePhase += dt * 16f
            } else b.jiggle = 0f
            if (b.volume > RainNumbers.SLIDE_VOL) {
                if (b.dir == 0) b.dir = if (b.dx < l.width / 2f) -1 else 1
                var target = min(RainNumbers.CREEP_MAX, RainNumbers.CREEP_BASE + RainNumbers.CREEP_PER_RADIUS * rainRadius(b.volume))
                target *= 0.55f + 0.45f * (0.5f + 0.5f * sin(time * 1.7f + b.wobble)) // stick-slip
                if (b.speed == 0f) b.speed = target * RainNumbers.CREEP_START
                b.speed += (target - b.speed) * (1f - exp(-dt * RainNumbers.CREEP_ACCEL))
                val distance = l.runoffStart(b.dx, b.dir) + b.speed * dt
                if (distance >= 0f) {
                    beadIt.remove()
                    rivulets.add(RainRivulet(l, b.dir, min(distance, l.runoffLength), b.volume, b.wobble, b.speed))
                } else {
                    b.dx += b.dir * b.speed * dt
                }
            } else {
                b.speed = 0f
                b.dir = 0
                b.volume -= RainNumbers.EVAPORATE * dt
                if (b.volume <= RainNumbers.GONE_VOL) beadIt.remove()
            }
        }
        // Touching beads on the same ledge become one.
        beads.sortWith(compareBy<RainBead>({ System.identityHashCode(it.ledge) }, { it.dx }))
        var i = 0
        while (i < beads.size - 1) {
            val a = beads[i]
            val c = beads[i + 1]
            if (a.ledge === c.ledge && c.dx - a.dx < rainRadius(a.volume) + rainRadius(c.volume) + RainNumbers.MERGE_GAP) {
                val total = a.volume + c.volume
                a.dx = (a.dx * a.volume + c.dx * c.volume) / total
                a.speed = (a.speed * a.volume + c.speed * c.volume) / total
                if (c.volume > a.volume) a.dir = c.dir
                a.jiggle = min(1f, max(a.jiggle, c.jiggle) + 0.35f)
                a.volume = min(RainNumbers.MAX_DROP_VOL, total)
                beads.removeAt(i + 1)
            } else i++
        }
    }
}
