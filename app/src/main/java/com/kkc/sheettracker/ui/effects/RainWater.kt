package com.kkc.sheettracker.ui.effects

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

// ─────────────────────────────────────────────────────────────────────────────────────────────────
// Oregon Rain water. Plain Kotlin so the simulation can run in JVM tests.
//
// Units are dp and seconds, in the window's coordinates. Everything is slow on purpose: water
// gathers, waits, then moves.
//
// Ledges are the rounded rectangles on screen (cards, the navbar). The eave is the header's bottom
// edge (in KKC landscape, the top of the content). Water:
//   1. condenses into hanging drops under the eave,
//   2. a drop that grows heavy lets go and falls,
//   3. lands on the top edge of the first ledge below it as a bead (with a small ring),
//   4. beads merge; a heavy bead creeps toward the nearer end of its edge,
//   5. over the corner it becomes a rivulet that runs down the side, leaving a wet trail,
//   6. under the bottom corner it hangs again, grows, and drips onto the next ledge,
//   7. off the last ledge it falls out of sight at the bottom of the screen.
// A few of the background raindrops also land on top edges, which keeps every edge a little wet.
//
// Water on a ledge is kept relative to that ledge, so it scrolls with its card. When a ledge goes
// away (its card scrolled out of the list, a dialog closed) its water goes with it.
// Reference model and mockups: rain_sim.py in the Oregon Rain mockup source.
// ─────────────────────────────────────────────────────────────────────────────────────────────────

/** The numbers behind the water. */
object RainNumbers {
    const val GRAVITY = 520f            // dp/s², gentle
    const val TERMINAL = 360f           // dp/s, falling drops never go faster
    const val EAVE_SITES_PER_DP = 1f / 110f
    const val EAVE_GROWTH_MIN = 0.28f   // volume per second at each eave site
    const val EAVE_GROWTH_MAX = 0.6f
    const val DETACH_MIN = 9f           // an eave drop lets go between these volumes
    const val DETACH_MAX = 13f
    const val CORNER_DETACH_MIN = 4.5f  // a drop under a card's corner lets go sooner
    const val CORNER_DETACH_MAX = 7f
    const val KEEP_AFTER_DETACH = 0.18f // fraction that stays hanging
    const val SLIDE_VOL = 4.2f          // a top bead starts to creep above this volume
    const val CREEP_BASE = 5f           // creep speed = base + perRadius × √volume, dp/s
    const val CREEP_PER_RADIUS = 3.2f
    const val CREEP_MAX = 16f
    const val EVAPORATE = 0.035f        // volume per second lost by a small resting bead
    const val GONE_VOL = 0.25f
    const val RIVULET_CORNER_SPEED = 7f // surface tension keeps water moving when the edge flattens
    const val RIVULET_MIN_SPEED = 14f   // stick-slip between these speeds on the side
    const val RIVULET_MAX_SPEED = 30f
    const val RIVULET_LOSS = 0.06f      // volume per dp left in the trail (capped so it arrives)
    const val TRAIL_LIFE = 3.5f         // seconds a wet trail point stays visible
    const val TRAIL_STEP = 3f           // dp between trail points
    const val MERGE_GAP = 1f            // beads touch when their gap is below this
    const val SPLASH_LIFE = 0.55f
    const val RAIN_DENSITY = 70f / 1_024_000f  // background streaks per dp² at amount 1
    const val RAIN_MIN_SPEED = 230f
    const val RAIN_MAX_SPEED = 310f
    const val RAIN_DROP_MIN = 0.9f
    const val RAIN_DROP_MAX = 1.6f
    const val LAND_RATE = 0.0009f       // background drops landing per second per dp of top edge, × amount
    const val AMOUNT = 0.6f
    const val WIND = 0.12f
    const val MAX_STEP = 0.05f          // a long frame never jumps the water further than this
    /** Drawn radius of a drop, dp per √volume. */
    const val DRAW_SIZE = 2.2f
    /** Most drops alive at once (a safety cap; the steady state is far below it). */
    const val MAX_BEADS = 160
    const val MAX_FALLING = 60
}

fun rainRadius(volume: Float): Float = sqrt(max(0f, volume))

/** Resting on a ledge's top edge. [dx] is from the ledge's left. */
class RainBead internal constructor(val ledge: RainLedge, var dx: Float, var volume: Float, val wobble: Float) {
    val x get() = ledge.left + dx
}

/** Running around either side of a ledge, with distance measured from its top tangent. */
class RainRivulet internal constructor(
    val ledge: RainLedge,
    val side: Int,
    var distance: Float,
    var volume: Float,
    var phase: Float,
    var speed: Float
) {
    /** Wet trail: pairs of (distance, time) in [trail], oldest first. */
    internal val trail = ArrayList<Float>()
    val trailPoints get() = trail.size / 2
    internal fun trailPoint(i: Int) = ledge.runoffAt(side, trail[i * 2])
    fun trailBorn(i: Int) = trail[i * 2 + 1]
    internal val edge get() = ledge.runoffAt(side, distance)
}

/** Hanging under a ledge's bottom edge (or under the eave). [dx] is from the ledge's left. */
class RainHanging internal constructor(val ledge: RainLedge, var dx: Float, var volume: Float, val growth: Float, var limit: Float, var sway: Float) {
    val x get() = ledge.left + dx
    val y get() = ledge.bottom
    internal val bulbX get() = x + sin(sway) * 0.4f
    internal val bulbY get() = y + hangingBulbOffset(volume)
}

internal fun drawnRainRadius(volume: Float) = rainRadius(volume) * RainNumbers.DRAW_SIZE
internal fun hangingRadius(volume: Float) = drawnRainRadius(volume) * 0.9f
internal fun hangingBulbOffset(volume: Float) = hangingRadius(volume) * (1.05f + 0.033f * volume)

class RainFalling internal constructor(
    val x: Float,
    var y: Float,
    val volume: Float,
    var vy: Float,
    private val launchRadius: Float
) {
    internal var age = 0f
    private val shapeProgress get() = (age / 0.12f).coerceIn(0f, 1f)
    private val radius get() = drawnRainRadius(volume) * 0.85f
    internal val radiusX get() = launchRadius + (radius * 0.9f - launchRadius) * shapeProgress
    internal val radiusY get() = launchRadius + (radius * (1f + min(1.4f, vy / 260f)) - launchRadius) * shapeProgress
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
    /** Near streaks are drawn in front of the cards, the rest behind. */
    val front get() = depth > 0.72f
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
    val hanging = ArrayList<RainHanging>()
    val falling = ArrayList<RainFalling>()
    val splashes = ArrayList<RainSplash>()
    val streaks = ArrayList<RainStreak>()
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
        s.length = 10f + 14f * s.depth
        s.alpha = 0.08f + 0.16f * s.depth
        s.windResponse = 1f
        if (s.front) {
            s.speed *= between(1.12f, 1.42f)
            // The streak represents a short motion trail, so faster drops draw a longer mark.
            s.length = s.speed * between(0.035f, 0.074f)
            s.alpha *= between(0.7f, 1f)
            s.windResponse = between(0.84f, 1.16f)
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
        hanging.removeAll { it.ledge === ledge }
        if (ledge.eave) eaveWidth = -1f
    }

    fun clear() {
        ledgeMap.clear(); beads.clear(); rivulets.clear(); hanging.clear(); falling.clear(); splashes.clear()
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
            hanging.add(RainHanging(eave, dx, between(0.5f, 8f), growth, detachLimit(growth), rnd.nextFloat() * 6.28f))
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

    internal fun addBead(ledge: RainLedge, x: Float, volume: Float) {
        val dx = x - ledge.left
        for (b in beads) {
            if (b.ledge === ledge && abs(b.dx - dx) < rainRadius(b.volume) + rainRadius(volume) + RainNumbers.MERGE_GAP) {
                b.dx = (b.dx * b.volume + dx * volume) / (b.volume + volume)
                b.volume += volume
                return
            }
        }
        if (beads.size >= RainNumbers.MAX_BEADS) return
        beads.add(RainBead(ledge, dx, volume, rnd.nextFloat() * 6.28f))
    }

    private fun addHanging(ledge: RainLedge, dx: Float, volume: Float) {
        for (h in hanging) {
            if (h.ledge === ledge && abs(h.dx - dx) < rainRadius(h.volume) + 4f) { h.volume += volume; return }
        }
        hanging.add(RainHanging(ledge, dx, volume, 0f, detachLimit(0f), sway = 0f))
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

        // Background rain; now and then a drop lands on a top edge.
        val gust = 0.1f * sin(time * 0.8f)
        for (s in streaks) {
            s.slope = if (s.front) wind * (s.windResponse + gust) else wind
            val fall = s.speed * dt
            s.y += fall
            s.x += s.slope * fall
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

        // Sweep the visible bottom of each falling drop against the ledges.
        val fallingIt = falling.iterator()
        while (fallingIt.hasNext()) {
            val f = fallingIt.next()
            val leadingEdge = if (f.age == 0f) f.y else f.y + f.radiusY
            val oldSpeed = f.vy
            f.vy = min(RainNumbers.TERMINAL, oldSpeed + RainNumbers.GRAVITY * dt)
            val accelerationTime = (f.vy - oldSpeed) / RainNumbers.GRAVITY
            f.y += f.vy * dt - (f.vy - oldSpeed) * accelerationTime * 0.5f
            f.age += dt
            val hit = ledgeBelow(f.x, leadingEdge, f.y + f.radiusY)
            if (hit != null) {
                fallingIt.remove()
                addBead(hit.first, f.x, f.volume * 0.92f)
                splash(f.x, hit.second, min(1.6f, 0.6f + f.volume / 10f))
            } else if (f.y - f.radiusY > height) {
                fallingIt.remove()
            }
        }

        // Newly detached drops start at the visible bulb and advance on the next frame.
        val hangingIt = hanging.iterator()
        while (hangingIt.hasNext()) {
            val h = hangingIt.next()
            if (h.volume < h.limit) h.volume = min(h.limit, h.volume + h.growth * dt)
            if (h.volume < h.limit || falling.size >= RainNumbers.MAX_FALLING) {
                h.sway += dt * 1.3f
                continue
            }
            val keep = h.volume * RainNumbers.KEEP_AFTER_DETACH
            falling.add(RainFalling(h.bulbX, h.bulbY, h.volume - keep, 8f, hangingRadius(h.volume)))
            h.volume = keep
            h.limit = detachLimit(h.growth)
            if (h.growth == 0f && h.volume < 0.6f) hangingIt.remove()
        }

        // Rivulets run down the side, stick and slip, and gather under the bottom corner.
        val rivIt = rivulets.iterator()
        while (rivIt.hasNext()) {
            val r = rivIt.next()
            // Drop trail points that have dried.
            var dry = 0
            while (dry < r.trail.size && time - r.trail[dry + 1] >= RainNumbers.TRAIL_LIFE) dry += 2
            if (dry > 0) r.trail.subList(0, dry).clear()
            if (r.volume == 0f) {
                if (r.trail.isEmpty()) rivIt.remove()
                continue
            }
            r.phase += dt * 2.1f
            val slip = 0.5f + 0.5f * sin(r.phase)
            val sideSpeed = RainNumbers.RIVULET_MIN_SPEED +
                (RainNumbers.RIVULET_MAX_SPEED - RainNumbers.RIVULET_MIN_SPEED) * slip * slip
            val targetSpeed = RainNumbers.RIVULET_CORNER_SPEED +
                (sideSpeed - RainNumbers.RIVULET_CORNER_SPEED) * abs(r.edge.normalX)
            r.speed += (targetSpeed - r.speed) * (1f - exp(-dt * 5f))
            val nextDistance = min(r.ledge.runoffLength, r.distance + r.speed * dt)
            val travel = max(0f, nextDistance - r.distance)
            r.distance = nextDistance
            r.volume = max(1.2f, r.volume - RainNumbers.RIVULET_LOSS * travel * 0.15f)
            val atBottom = r.distance >= r.ledge.runoffLength
            if (r.trail.isEmpty() || r.distance - r.trail[r.trail.size - 2] >= RainNumbers.TRAIL_STEP || atBottom) {
                r.trail.add(r.distance)
                r.trail.add(time)
            }
            if (atBottom) {
                val dx = if (r.side < 0) r.ledge.radius else r.ledge.width - r.ledge.radius
                addHanging(r.ledge, dx, r.volume)
                r.volume = 0f
            }
        }

        // Beads: small ones dry up, heavy ones creep toward the nearer end and go over the corner.
        val beadIt = beads.iterator()
        while (beadIt.hasNext()) {
            val b = beadIt.next()
            val l = b.ledge
            if (b.volume > RainNumbers.SLIDE_VOL) {
                val dir = if (b.dx < l.width / 2f) -1 else 1
                var speed = min(RainNumbers.CREEP_MAX, RainNumbers.CREEP_BASE + RainNumbers.CREEP_PER_RADIUS * rainRadius(b.volume))
                speed *= 0.55f + 0.45f * (0.5f + 0.5f * sin(time * 1.7f + b.wobble)) // stick-slip
                val distance = l.runoffStart(b.dx, dir) + speed * dt
                if (distance >= 0f) {
                    beadIt.remove()
                    rivulets.add(RainRivulet(l, dir, min(distance, l.runoffLength), b.volume, b.wobble, speed))
                } else {
                    b.dx += dir * speed * dt
                }
            } else {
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
                a.dx = (a.dx * a.volume + c.dx * c.volume) / (a.volume + c.volume)
                a.volume += c.volume
                beads.removeAt(i + 1)
            } else i++
        }

        val splashIt = splashes.iterator()
        while (splashIt.hasNext()) {
            val s = splashIt.next()
            s.age += dt
            if (s.age > RainNumbers.SPLASH_LIFE) splashIt.remove()
        }
    }
}
