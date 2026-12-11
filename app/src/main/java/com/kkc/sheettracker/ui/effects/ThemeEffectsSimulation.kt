package com.kkc.sheettracker.ui.effects

import com.kkc.sheettracker.ui.theme.KKCSleighEffect
import com.kkc.sheettracker.ui.theme.KKCSnowEffect
import com.kkc.sheettracker.ui.theme.KKCThemeEffectLimits
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** A rectangle in the overlay's pixel space (window root coordinates). Pure data, JVM-testable. */
data class EffectsRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
}

/** A clump of piled snow knocked or slid off the navbar, falling under gravity until it leaves the screen. */
class SnowChunk(var x: Float, var y: Float, var vx: Float, var vy: Float, val radius: Float)

/**
 * Particle state for a theme's snow, the snow pile on the navbar and sparkles. No Android or
 * Compose dependencies, so the falling, piling and shaking-off rules are unit-tested directly;
 * [ThemeEffectsOverlay] only steps it once per frame and draws what it holds.
 *
 * Units are pixels and seconds. [configure] must be called before [step]; it rebuilds the flakes
 * only when the snow settings or the screen size change.
 */
class ThemeEffectsSimulation(seed: Long = 7L) {
    private val random = java.util.Random(seed)

    var width = 0f
        private set
    var height = 0f
        private set
    private var density = 1f
    var snow: KKCSnowEffect? = null
        private set

    // ---- flakes (parallel arrays: cheap to step, no allocation per frame) ----
    var flakeCount = 0
        private set
    var flakeX = FloatArray(0); private set
    var flakeY = FloatArray(0); private set
    var flakeRadius = FloatArray(0); private set
    /** 0 = far (small, faint, slow) .. 1 = near. */
    var flakeDepth = FloatArray(0); private set
    var flakeActive = BooleanArray(0); private set
    private var flakeBaseX = FloatArray(0)
    private var flakeFall = FloatArray(0)
    private var flakeDrift = FloatArray(0)
    private var flakeSwayAmp = FloatArray(0)
    private var flakeSwayFreq = FloatArray(0)
    private var flakePhase = FloatArray(0)

    // ---- navbar pile ----
    /** Depth of snow in each bin, pixels, measured up from the bar's top edge in that bin. */
    var pile = FloatArray(0)
        private set
    /**
     * How far the bar's top edge sits below [pileRect]'s top in each bin: 0 along the flat top,
     * growing over the rounded ends. The snow rests on this curve and slides off it.
     */
    var pileBase = FloatArray(0)
        private set
    var pileRect: EffectsRect? = null
        private set
    /**
     * The bottom navbar's bounds on the last step, whether or not snow piles on it. Snow never
     * shows over or through it: near flakes land on it, far flakes and falling clumps pass behind
     * it (the overlay clips them out of the bar) and are dropped once fully behind it.
     */
    var barRect: EffectsRect? = null
        private set
    private var pileKey: Any? = null
    /** Snow (pixels²) that has slid past each end of the bar but not yet dropped as a clump. */
    private var shedLeft = 0f
    private var shedRight = 0f
    /** True while snow on the bar is still sliding toward a stable shape. */
    var pileSettling = false
        private set
    val chunks = ArrayList<SnowChunk>()

    // ---- sparkles ----
    var sparkleX = FloatArray(0); private set
    var sparkleY = FloatArray(0); private set
    var sparklePhase = FloatArray(0); private set

    /** Seconds of animation so far; only advances while stepping, so a stopped scene holds still. */
    var timeSec = 0f
        private set

    // ---- Christmas extras ----
    /** Snow bursts, shake flurries, the sleigh's trail and tapped bulbs' twinkles. */
    val particles = EffectsParticles(MAX_PARTICLES)
    private var flurryLeftSec = 0f
    private var flurryCarry = 0f

    private var sleigh: KKCSleighEffect? = null
    /** Seconds of running snow until the next flight; counts down only while snow falls. */
    private var sleighWaitSec = 0f
    var sleighActive = false
        private set
    /** 0..1 across the header while [sleighActive]. */
    var sleighProgress = 0f
        private set
    /** +1 flying right, -1 flying left. */
    var sleighDirection = 1f
        private set
    var sleighX = 0f
        private set
    var sleighY = 0f
        private set
    private var trailCarry = 0f

    /** Recent taps on the string lights: bulb index and when, for [bulbBoost]. */
    private val tapBulb = IntArray(MAX_TAPS) { -1 }
    private val tapAt = FloatArray(MAX_TAPS)
    private var tapNext = 0

    /** True while anything still moves: an active flake, a falling chunk, sliding snow or an extra. */
    val hasMotion: Boolean
        get() = pileSettling || chunks.isNotEmpty() || flakeActive.any { it } ||
            particles.count > 0 || sleighActive || flurryLeftSec > 0f || anyTapGlowing()

    fun configure(snow: KKCSnowEffect?, sparkleCount: Int, widthPx: Float, heightPx: Float, density: Float) {
        val sizeChanged = widthPx != width || heightPx != height || density != this.density
        val snowChanged = snow != this.snow
        this.density = density
        if (sizeChanged || snowChanged) {
            width = widthPx
            height = heightPx
            this.snow = snow
            buildFlakes()
            if (snowChanged) clearPile()
        }
        val sparkles = sparkleCount.coerceIn(0, KKCThemeEffectLimits.MAX_SPARKLES)
        if (sizeChanged || sparkleX.size != sparkles) buildSparkles(sparkles)
    }

    /** Drops everything that moves and the pile, e.g. when the effects are switched off. */
    fun reset() {
        for (i in 0 until flakeCount) flakeActive[i] = false
        chunks.clear()
        clearPile()
        particles.clear()
        flurryLeftSec = 0f
        sleighActive = false
        tapBulb.fill(-1)
    }

    /**
     * Turns Santa's sleigh on or off. The first flight comes sooner than the usual gap, so a
     * fresh Christmas theme shows it off within a minute or so.
     */
    fun configureSleigh(sleigh: KKCSleighEffect?) {
        if (sleigh == this.sleigh) return
        this.sleigh = sleigh
        sleighActive = false
        if (sleigh != null) sleighWaitSec = sleigh.everySec * (0.3f + 0.3f * random.nextFloat())
    }

    /** A puff of snow thrown up from ([x], [y]), e.g. where a sheet was just marked complete. */
    fun burst(x: Float, y: Float, flakes: Int) {
        val n = flakes.coerceIn(0, MAX_BURST)
        repeat(n) {
            // Up and out, within about 80 degrees either side of straight up.
            val spread = (random.nextFloat() * 2f - 1f) * 0.45f * PI_F
            val a = -PI_F / 2f + spread
            val speed = (BURST_MIN_DP + random.nextFloat() * BURST_RANGE_DP) * density
            particles.add(
                EffectsParticles.Kind.PUFF,
                x + (random.nextFloat() * 2f - 1f) * 6f * density,
                y,
                cos(a) * speed,
                sin(a) * speed,
                (1.2f + random.nextFloat() * 2.4f) * density,
                1.6f + random.nextFloat() * 0.9f
            )
        }
    }

    /** A short, heavy flurry, e.g. after the tablet is shaken. A second shake extends it. */
    fun flurry(seconds: Float) {
        flurryLeftSec = max(flurryLeftSec, seconds.coerceIn(0f, 10f))
    }

    /** Bulb [index] was tapped at ([x], [y]): it flashes, the glow runs down the string, and it twinkles. */
    fun tapLight(index: Int, x: Float, y: Float) {
        if (index < 0) return
        tapBulb[tapNext] = index
        tapAt[tapNext] = timeSec
        tapNext = (tapNext + 1) % MAX_TAPS
        repeat(TWINKLES_PER_TAP) {
            val a = random.nextFloat() * 2f * PI_F
            val speed = (40f + random.nextFloat() * 60f) * density
            particles.add(
                EffectsParticles.Kind.TWINKLE, x, y,
                cos(a) * speed, sin(a) * speed,
                (2f + random.nextFloat() * 2f) * density, 0.7f + random.nextFloat() * 0.4f
            )
        }
    }

    /**
     * Extra glow (0..1) for bulb [index] from recent taps: the tapped bulb flashes at once and the
     * glow ripples outward along the string, one bulb every [TAP_RIPPLE_SEC].
     */
    fun bulbBoost(index: Int): Float {
        var best = 0f
        for (k in 0 until MAX_TAPS) {
            val bulb = tapBulb[k]
            if (bulb < 0) continue
            val since = timeSec - tapAt[k] - abs(index - bulb) * TAP_RIPPLE_SEC
            if (since < 0f || since > TAP_GLOW_SEC) continue
            val glow = 1f - since / TAP_GLOW_SEC
            val fade = 1f / (1f + abs(index - bulb) * 0.35f)
            best = max(best, glow * fade)
        }
        return best
    }

    private fun anyTapGlowing(): Boolean {
        for (k in 0 until MAX_TAPS) {
            // The ripple takes longer to reach far bulbs; allow for a long string.
            if (tapBulb[k] >= 0 && timeSec - tapAt[k] < TAP_GLOW_SEC + 40 * TAP_RIPPLE_SEC) return true
        }
        return false
    }

    /**
     * Advances the scene by [dtSec].
     *
     * @param falling false stops new snow: flakes already falling finish their fall and are not
     *   replaced, so the screen empties gently and [hasMotion] turns false.
     * @param navBar the bottom navbar's bounds, or null when no bar is on screen.
     * @param navKey identifies the screen the navbar belongs to; when it changes, the pile tumbles off.
     */
    fun step(dtSec: Float, falling: Boolean, navBar: EffectsRect?, navKey: Any?, header: EffectsRect? = null) {
        val dt = dtSec.coerceIn(0f, MAX_STEP_SEC)
        timeSec += dt
        val snow = snow
        barRect = navBar?.takeIf { it.width > 0f && it.height > 0f }
        updatePileOwner(navBar, navKey)
        if (snow != null) stepFlakes(dt, falling, snow)
        settlePile(dt)
        stepChunks(dt)
        stepFlurry(dt)
        stepSleigh(dt, falling, header)
        particles.step(dt, density, height) { x -> barSurfaceAt(x) }
    }

    private fun stepFlurry(dt: Float) {
        if (flurryLeftSec <= 0f || width <= 0f) return
        flurryLeftSec = max(0f, flurryLeftSec - dt)
        // About 1.5 flakes per 10 dp of width each second: a real squall on a tablet.
        flurryCarry += dt * FLURRY_PER_DP_SEC * width / density
        val wind = (snow?.wind ?: 0.2f) * WIND_DP * 2.5f * density
        while (flurryCarry >= 1f) {
            flurryCarry -= 1f
            val depth = random.nextFloat()
            val r = (snow?.sizeDp ?: 3f) * (0.5f + 0.6f * depth) * density
            particles.add(
                EffectsParticles.Kind.FLURRY,
                random.nextFloat() * width - wind * 0.5f,
                -r - random.nextFloat() * 40f * density,
                wind * (0.6f + 0.8f * random.nextFloat()),
                (150f + 160f * depth) * density,
                r,
                60f
            )
        }
    }

    private fun stepSleigh(dt: Float, falling: Boolean, header: EffectsRect?) {
        val sleigh = sleigh
        if (sleigh == null || header == null || header.width <= 0f) {
            sleighActive = false
            return
        }
        if (!sleighActive) {
            // Only counts down while the snow is running, so it never flies over a resting screen.
            if (!falling) return
            sleighWaitSec -= dt
            if (sleighWaitSec > 0f) return
            sleighActive = true
            sleighProgress = 0f
            sleighDirection = if (random.nextFloat() < 0.7f) 1f else -1f
        }
        sleighProgress += dt / SLEIGH_FLIGHT_SEC
        if (sleighProgress >= 1f) {
            sleighActive = false
            sleighWaitSec = sleigh.everySec * (0.67f + 0.66f * random.nextFloat())
            return
        }
        val margin = SLEIGH_MARGIN_DP * density
        val t = if (sleighDirection > 0f) sleighProgress else 1f - sleighProgress
        sleighX = header.left - margin + (header.width + 2f * margin) * t
        // A gentle climb and dip across the header, with a little bob. Santa's hat stays below the
        // header's top edge even on a short header.
        val arc = header.top + header.height * (0.6f - 0.18f * sin(sleighProgress * PI_F))
        sleighY = max(arc, header.top + SLEIGH_HEAD_ROOM_DP * density) + sin(timeSec * 5f) * 1.5f * density
        trailCarry += dt * TRAIL_PER_SEC
        while (trailCarry >= 1f) {
            trailCarry -= 1f
            particles.add(
                EffectsParticles.Kind.TRAIL,
                sleighX - sleighDirection * SLEIGH_TRAIL_OFFSET_DP * density + (random.nextFloat() - 0.5f) * 8f * density,
                sleighY + (random.nextFloat() - 0.5f) * 8f * density,
                -sleighDirection * (10f + random.nextFloat() * 15f) * density,
                (random.nextFloat() - 0.5f) * 10f * density,
                (1.4f + random.nextFloat() * 1.6f) * density,
                0.9f + random.nextFloat() * 0.6f
            )
        }
    }

    // ------------------------------------------------------------------------------------------

    private fun buildFlakes() {
        val snow = snow
        val count = if (snow == null || width <= 0f || height <= 0f) 0 else flakeCountFor(snow, width / density, height / density)
        flakeCount = count
        flakeX = FloatArray(count); flakeY = FloatArray(count); flakeRadius = FloatArray(count)
        flakeDepth = FloatArray(count); flakeActive = BooleanArray(count); flakeBaseX = FloatArray(count)
        flakeFall = FloatArray(count); flakeDrift = FloatArray(count); flakeSwayAmp = FloatArray(count)
        flakeSwayFreq = FloatArray(count); flakePhase = FloatArray(count)
        if (snow == null) return
        for (i in 0 until count) {
            val depth = random.nextFloat()
            flakeDepth[i] = depth
            flakeRadius[i] = snow.sizeDp * (0.45f + 0.55f * depth) * density
            flakeFall[i] = (BASE_FALL_DP + NEAR_EXTRA_FALL_DP * depth) * snow.speed * density
            flakeDrift[i] = snow.wind * WIND_DP * (0.5f + depth) * density
            flakeSwayAmp[i] = (6f + 8f * random.nextFloat()) * density
            flakeSwayFreq[i] = 0.25f + 0.35f * random.nextFloat()
            flakePhase[i] = random.nextFloat() * TAU
            // Start spread over the whole screen, so a fresh scene doesn't begin with an empty band.
            flakeBaseX[i] = random.nextFloat() * width
            flakeY[i] = random.nextFloat() * height
            flakeX[i] = flakeBaseX[i]
            flakeActive[i] = true
        }
    }

    private fun buildSparkles(count: Int) {
        val n = if (width <= 0f || height <= 0f) 0 else count.coerceIn(0, KKCThemeEffectLimits.MAX_SPARKLES)
        sparkleX = FloatArray(n) { 16f * density + random.nextFloat() * (width - 32f * density) }
        sparkleY = FloatArray(n) { 80f * density + random.nextFloat() * max(1f, height - 170f * density) }
        sparklePhase = FloatArray(n) { random.nextFloat() }
    }

    private fun stepFlakes(dt: Float, falling: Boolean, snow: KKCSnowEffect) {
        val bar = pileRect.takeIf { snow.pileOnNavBar }
        for (i in 0 until flakeCount) {
            if (!flakeActive[i]) {
                // Asleep: wake it above the top edge, staggered so snow returns as a trickle.
                if (falling && random.nextFloat() < dt * RESPAWN_PER_SEC) respawn(i, aboveScreen = true)
                continue
            }
            val prevY = flakeY[i]
            flakeY[i] += flakeFall[i] * dt
            flakeBaseX[i] = wrapX(flakeBaseX[i] + flakeDrift[i] * dt)
            flakeX[i] = wrapX(flakeBaseX[i] + sin(timeSec * flakeSwayFreq[i] * TAU + flakePhase[i]) * flakeSwayAmp[i])

            if (bar != null && landsOnPile(i, prevY, bar)) {
                if (falling) respawn(i, aboveScreen = true) else flakeActive[i] = false
                continue
            }
            // Anything else that reaches the bar has gone behind it: retire it once it's fully
            // hidden, so it never comes out underneath as if it fell through.
            val surface = barSurfaceAt(flakeX[i])
            if (surface != null && flakeY[i] - flakeRadius[i] > surface) {
                if (falling) respawn(i, aboveScreen = true) else flakeActive[i] = false
                continue
            }
            if (flakeY[i] - flakeRadius[i] > height) {
                if (falling) respawn(i, aboveScreen = false) else flakeActive[i] = false
            }
        }
    }

    private fun respawn(i: Int, aboveScreen: Boolean) {
        flakeBaseX[i] = random.nextFloat() * width
        flakeX[i] = flakeBaseX[i]
        flakeY[i] = if (aboveScreen) -flakeRadius[i] - random.nextFloat() * height * 0.25f else -flakeRadius[i]
        flakeActive[i] = true
    }

    private fun wrapX(x: Float): Float = if (width <= 0f) x else ((x % width) + width) % width

    // ---- pile ------------------------------------------------------------------------------------

    private fun clearPile() {
        pile = FloatArray(0)
        pileBase = FloatArray(0)
        pileRect = null
        pileKey = null
        shedLeft = 0f
        shedRight = 0f
        pileSettling = false
    }

    /** Depth of snow at [x]; 0 outside the bar. */
    fun pileHeightAt(x: Float): Float {
        val b = binAt(x) ?: return 0f
        return pile[b]
    }

    private fun binAt(x: Float): Int? {
        val rect = pileRect ?: return null
        if (pile.isEmpty() || x < rect.left || x > rect.right) return null
        return ((x - rect.left) / binWidth()).toInt().coerceIn(0, pile.size - 1)
    }

    /** Width of one pile bin: the bar's width split evenly into bins about [PILE_BIN_DP] wide. */
    fun binWidth(): Float {
        val rect = pileRect ?: return PILE_BIN_DP * density
        return if (pile.isEmpty()) PILE_BIN_DP * density else rect.width / pile.size
    }

    /**
     * How far below [bar]'s top the bar's own top edge is at [x]: 0 on the flat middle, then
     * following the rounded ends (a quarter circle of [NAVBAR_CORNER_DP], clamped to half the bar's
     * height, matching the bar's RoundedCornerShape).
     */
    fun barDrop(x: Float, bar: EffectsRect): Float {
        val r = min(NAVBAR_CORNER_DP * density, bar.height / 2f).coerceAtLeast(0f)
        val fromEdge = min(x - bar.left, bar.right - x).coerceAtLeast(0f)
        if (r <= 0f || fromEdge >= r) return 0f
        val d = r - fromEdge
        return r - sqrt(max(0f, r * r - d * d))
    }

    /**
     * Where snow meets the bar at [x]: the bar's top edge (curving down over its rounded ends) less
     * any piled snow, in pixels from the top of the screen. Null when [x] is beside the bar or no
     * bar is on screen.
     */
    fun barSurfaceAt(x: Float): Float? {
        val bar = barRect ?: return null
        if (x < bar.left || x > bar.right) return null
        val b = binAt(x)
        val piled = if (b != null) pile[b] else 0f
        return bar.top + barDrop(x, bar) - piled
    }

    private fun landsOnPile(i: Int, prevY: Float, bar: EffectsRect): Boolean {
        val b = binAt(flakeX[i]) ?: return false
        // Far flakes read as falling behind the bar: only the nearer two thirds settle on it.
        if (flakeDepth[i] < 0.33f) return false
        val surface = bar.top + pileBase[b] - pile[b]
        val bottomNow = flakeY[i] + flakeRadius[i]
        val bottomBefore = prevY + flakeRadius[i]
        if (bottomBefore > surface || bottomNow < surface) return false
        deposit(b, flakeRadius[i])
        return true
    }

    /**
     * One flake's worth of snow: a little packed snow (much less than the flake looks), as a small
     * soft mound centred on the bin it hit. Build-up is slow on purpose: a light dusting after a
     * minute or two, a full drift only after several minutes of steady snow.
     */
    private fun deposit(bin: Int, radius: Float) {
        val snow = snow ?: return
        val maxPile = snow.maxPileDp.coerceIn(0f, KKCThemeEffectLimits.MAX_PILE_DP) * density
        val depth = DEPOSIT_AREA_PER_R2 * radius * radius / binWidth()
        for (k in -1..1) {
            val b = bin + k
            if (b < 0 || b >= pile.size) continue
            val share = if (k == 0) 0.5f else 0.25f
            pile[b] = min(maxPile, pile[b] + depth * share)
        }
        pileSettling = true
    }

    /**
     * Lets the snow slide into a natural shape: wherever the snow surface between two bins is
     * steeper than [REPOSE_SLOPE] (the flat top, or the bar curving away at its rounded ends),
     * some of the higher bin's snow slides into the lower one. Snow in the outermost bins slides off
     * the ends and gathers until it is enough to drop as a small clump.
     *
     * Stops (and [pileSettling] turns false) once nothing is steeper than the slope allows, so a
     * resting scene holds still.
     */
    private fun settlePile(dt: Float) {
        val rect = pileRect
        if (rect == null || pile.isEmpty() || dt <= 0f) {
            pileSettling = false
            return
        }
        val bw = binWidth()
        val frac = min(0.5f, SETTLE_PER_SEC * dt)
        val limit = REPOSE_SLOPE * bw
        val eps = SETTLE_EPS_DP * density
        var moved = false
        for (b in 0 until pile.size - 1) {
            // Positive when bin b's snow surface is higher than bin b+1's (y grows downward).
            val leftHigher = (pileBase[b + 1] - pile[b + 1]) - (pileBase[b] - pile[b])
            if (leftHigher > limit + eps && pile[b] > 0f) {
                val m = min(pile[b], (leftHigher - limit) * 0.5f * frac)
                pile[b] -= m
                pile[b + 1] += m
                moved = true
            } else if (-leftHigher > limit + eps && pile[b + 1] > 0f) {
                val m = min(pile[b + 1], (-leftHigher - limit) * 0.5f * frac)
                pile[b + 1] -= m
                pile[b] += m
                moved = true
            }
        }
        // Past each end the bar falls away, so snow in the end bins always slides off.
        val last = pile.size - 1
        if (pile[0] > eps) {
            val m = pile[0] * frac
            pile[0] -= m
            shedLeft += m * bw
            moved = true
        }
        if (pile[last] > eps) {
            val m = pile[last] * frac
            pile[last] -= m
            shedRight += m * bw
            moved = true
        }
        val clumpArea = SHED_CLUMP_AREA_DP2 * density * density
        if (shedLeft >= clumpArea) {
            dropShedClump(rect, shedLeft, outward = -1f)
            shedLeft = 0f
        }
        if (shedRight >= clumpArea) {
            dropShedClump(rect, shedRight, outward = 1f)
            shedRight = 0f
        }
        pileSettling = moved
    }

    private fun dropShedClump(rect: EffectsRect, area: Float, outward: Float) {
        val radius = max(1.2f * density, sqrt(area / PI_F))
        val r = min(NAVBAR_CORNER_DP * density, rect.height / 2f)
        val edgeX = if (outward < 0f) rect.left else rect.right
        chunks += SnowChunk(
            x = edgeX + outward * radius * 0.5f,
            y = rect.top + r * 0.6f,
            vx = outward * (SHED_SIDE_MIN_DP + random.nextFloat() * SHED_SIDE_RANGE_DP) * density,
            vy = random.nextFloat() * SHED_DROP_DP * density,
            radius = radius
        )
    }

    private fun updatePileOwner(navBar: EffectsRect?, navKey: Any?) {
        val snow = snow
        val current = pileRect
        val moved = current != null && (navBar == null ||
            abs(navBar.top - current.top) > MOVE_TOLERANCE_DP * density ||
            abs(navBar.width - current.width) > MOVE_TOLERANCE_DP * density)
        val newScreen = current != null && navKey != pileKey
        if (moved || newScreen) shakeOff()
        if (snow == null || !snow.pileOnNavBar || navBar == null || navBar.width <= 0f) {
            if (pileRect != null) clearPile()
            return
        }
        if (pileRect == null) {
            pileRect = navBar
            pileKey = navKey
            val bins = max(1, (navBar.width / (PILE_BIN_DP * density)).roundToInt())
            pile = FloatArray(bins)
            val bw = navBar.width / bins
            pileBase = FloatArray(bins) { barDrop(navBar.left + (it + 0.5f) * bw, navBar) }
        } else {
            // Same screen, same size: follow sub-tolerance nudges without dropping the snow.
            pileRect = navBar
        }
    }

    /** Knocks the whole pile off the bar as falling clumps. */
    fun shakeOff() {
        val rect = pileRect
        if (rect != null && pile.isNotEmpty()) {
            val bw = binWidth()
            var b = 0
            while (b < pile.size) {
                // One clump per few bins, sized from the tallest bin it covers.
                var tallest = 0f
                val end = min(pile.size, b + CHUNK_BINS)
                for (k in b until end) tallest = max(tallest, pile[k])
                if (tallest > MIN_CHUNK_DP * density) {
                    val x = rect.left + (b + (end - b) / 2f) * bw
                    chunks += SnowChunk(
                        x = x,
                        y = rect.top + pileBase[b] - tallest * 0.5f,
                        vx = (random.nextFloat() * 2f - 1f) * CHUNK_SIDE_DP * density,
                        vy = -(CHUNK_POP_MIN_DP + random.nextFloat() * CHUNK_POP_RANGE_DP) * density,
                        radius = max(tallest * 0.6f, 1.5f * density)
                    )
                }
                b = end
            }
        }
        clearPile()
    }

    private fun stepChunks(dt: Float) {
        if (chunks.isEmpty()) return
        val gravity = GRAVITY_DP * density
        val iter = chunks.iterator()
        while (iter.hasNext()) {
            val c = iter.next()
            c.vy += gravity * dt
            c.x += c.vx * dt
            c.y += c.vy * dt
            if (c.y - c.radius > height) {
                iter.remove()
                continue
            }
            // Falling behind the bar: gone once fully hidden, never out the bottom of it.
            val surface = barSurfaceAt(c.x)
            if (c.vy > 0f && surface != null && c.y - c.radius > surface) iter.remove()
        }
    }

    companion object {
        private const val TAU = 6.2831855f
        private const val PI_F = 3.1415927f
        const val MAX_PARTICLES = 320
        const val MAX_BURST = 80
        const val BURST_MIN_DP = 110f
        const val BURST_RANGE_DP = 170f
        const val FLURRY_PER_DP_SEC = 0.15f
        const val MAX_TAPS = 4
        const val TWINKLES_PER_TAP = 8
        const val TAP_GLOW_SEC = 1.2f
        const val TAP_RIPPLE_SEC = 0.08f
        /** One flight across the header. */
        const val SLEIGH_FLIGHT_SEC = 7f
        /** The sleigh starts and ends this far off each side of the header (it's about 150 dp long). */
        const val SLEIGH_MARGIN_DP = 170f
        /** Sparkles come off the back of the sleigh, this far behind the point [sleighX] marks. */
        const val SLEIGH_TRAIL_OFFSET_DP = 20f
        const val TRAIL_PER_SEC = 28f
        /** From the sleigh's middle up to the bobble on Santa's hat, plus a little air. */
        const val SLEIGH_HEAD_ROOM_DP = 27f
        /** Longest step taken at once, so a hitch (or the first frame back) doesn't teleport flakes. */
        const val MAX_STEP_SEC = 0.05f
        const val BASE_FALL_DP = 35f
        const val NEAR_EXTRA_FALL_DP = 45f
        const val WIND_DP = 30f
        const val RESPAWN_PER_SEC = 0.5f
        const val PILE_BIN_DP = 3f
        /** Packed snow one landing flake leaves, in pixels² per pixel² of flake radius. */
        const val DEPOSIT_AREA_PER_R2 = 0.8f
        /** Steepest slope (rise over run) the piled snow holds before it slides. */
        const val REPOSE_SLOPE = 0.4f
        /** How quickly snow steeper than [REPOSE_SLOPE] slides, as a share per second. */
        const val SETTLE_PER_SEC = 6f
        /** Slope differences below this many dp are ignored, so settling comes to a full stop. */
        const val SETTLE_EPS_DP = 0.03f
        /** Snow (dp²) that slides off one end before it drops as a clump. */
        const val SHED_CLUMP_AREA_DP2 = 7f
        const val SHED_SIDE_MIN_DP = 12f
        const val SHED_SIDE_RANGE_DP = 18f
        const val SHED_DROP_DP = 20f
        /** The bar's corner radius in AppScaffold's MorphingNavBar (RoundedCornerShape(20.dp)). */
        const val NAVBAR_CORNER_DP = 20f
        const val MOVE_TOLERANCE_DP = 2f
        const val CHUNK_BINS = 3
        const val MIN_CHUNK_DP = 0.6f
        const val CHUNK_SIDE_DP = 45f
        const val CHUNK_POP_MIN_DP = 60f
        const val CHUNK_POP_RANGE_DP = 110f
        const val GRAVITY_DP = 1400f
        /** Flakes per million dp² of screen at amount = 1 (about 140 on a 10" portrait tablet). */
        const val FLAKES_PER_MILLION_DP2 = 115f
        const val MAX_FLAKES = 260

        fun flakeCountFor(snow: KKCSnowEffect, widthDp: Float, heightDp: Float): Int {
            val area = widthDp * heightDp / 1_000_000f
            return (snow.amount.coerceIn(0f, KKCThemeEffectLimits.MAX_SNOW_AMOUNT) * FLAKES_PER_MILLION_DP2 * area)
                .roundToInt().coerceIn(0, MAX_FLAKES)
        }
    }
}
