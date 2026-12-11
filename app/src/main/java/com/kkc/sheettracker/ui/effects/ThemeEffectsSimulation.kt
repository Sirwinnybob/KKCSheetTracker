package com.kkc.sheettracker.ui.effects

import com.kkc.sheettracker.ui.theme.KKCSnowEffect
import com.kkc.sheettracker.ui.theme.KKCThemeEffectLimits
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** A rectangle in the overlay's pixel space (window root coordinates). Pure data, JVM-testable. */
data class EffectsRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
}

/** A clump of piled snow knocked off the navbar, falling under gravity until it leaves the screen. */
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
    /** Height of the pile in each bin, pixels; bins run left to right across [pileRect]. */
    var pile = FloatArray(0)
        private set
    var pileRect: EffectsRect? = null
        private set
    private var pileKey: Any? = null
    val chunks = ArrayList<SnowChunk>()

    // ---- sparkles ----
    var sparkleX = FloatArray(0); private set
    var sparkleY = FloatArray(0); private set
    var sparklePhase = FloatArray(0); private set

    /** Seconds of animation so far; only advances while stepping, so a stopped scene holds still. */
    var timeSec = 0f
        private set

    /** True while anything still moves: an active flake or a falling chunk. */
    val hasMotion: Boolean get() = chunks.isNotEmpty() || flakeActive.any { it }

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
    }

    /**
     * Advances the scene by [dtSec].
     *
     * @param falling false stops new snow: flakes already falling finish their fall and are not
     *   replaced, so the screen empties gently and [hasMotion] turns false.
     * @param navBar the bottom navbar's bounds, or null when no bar is on screen.
     * @param navKey identifies the screen the navbar belongs to; when it changes, the pile tumbles off.
     */
    fun step(dtSec: Float, falling: Boolean, navBar: EffectsRect?, navKey: Any?) {
        val dt = dtSec.coerceIn(0f, MAX_STEP_SEC)
        timeSec += dt
        val snow = snow
        updatePileOwner(navBar, navKey)
        if (snow != null) stepFlakes(dt, falling, snow)
        stepChunks(dt)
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

            if (bar != null && landsOnPile(i, prevY, bar, snow)) {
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
        pileRect = null
        pileKey = null
    }

    /** Height of the pile surface above the bar's top edge at [x]; 0 outside the bar. */
    fun pileHeightAt(x: Float): Float {
        val rect = pileRect ?: return 0f
        if (pile.isEmpty() || x < rect.left || x > rect.right) return 0f
        val bin = ((x - rect.left) / binWidth()).toInt().coerceIn(0, pile.size - 1)
        return pile[bin]
    }

    fun binWidth(): Float = PILE_BIN_DP * density

    private fun landsOnPile(i: Int, prevY: Float, bar: EffectsRect, snow: KKCSnowEffect): Boolean {
        val x = flakeX[i]
        if (x < bar.left || x > bar.right) return false
        // Far flakes read as falling behind the bar: only the nearer two thirds settle on it.
        if (flakeDepth[i] < 0.33f) return false
        val surface = bar.top - pileHeightAt(x)
        val bottomNow = flakeY[i] + flakeRadius[i]
        val bottomBefore = prevY + flakeRadius[i]
        if (bottomBefore > surface || bottomNow < surface) return false
        deposit(x, flakeRadius[i], bar, snow)
        return true
    }

    private fun deposit(x: Float, radius: Float, bar: EffectsRect, snow: KKCSnowEffect) {
        if (pile.isEmpty()) return
        val bw = binWidth()
        val center = (x - bar.left) / bw
        val spread = max(1f, radius * 2.2f / bw)
        val maxPile = snow.maxPileDp.coerceIn(0f, KKCThemeEffectLimits.MAX_PILE_DP) * density
        val volume = radius * DEPOSIT_PER_RADIUS
        val from = (center - spread).toInt().coerceAtLeast(0)
        val to = (center + spread).roundToInt().coerceAtMost(pile.size - 1)
        for (b in from..to) {
            val weight = 1f - abs(b + 0.5f - center) / (spread + 0.5f)
            if (weight <= 0f) continue
            val cap = maxPile * edgeEnvelope(bar.left + (b + 0.5f) * bw, bar)
            pile[b] = min(cap, pile[b] + volume * weight / spread)
        }
    }

    /** 0 at the bar's rounded ends rising to 1 inside them, so the pile tapers over the corners. */
    fun edgeEnvelope(x: Float, bar: EffectsRect): Float {
        val corner = NAVBAR_CORNER_DP * density
        val fromEdge = min(x - bar.left, bar.right - x)
        val t = (fromEdge / corner).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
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
            pile = FloatArray(max(1, (navBar.width / binWidth()).roundToInt()))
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
                        y = rect.top - tallest * 0.5f,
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
            if (c.y - c.radius > height) iter.remove()
        }
    }

    companion object {
        private const val TAU = 6.2831855f
        /** Longest step taken at once, so a hitch (or the first frame back) doesn't teleport flakes. */
        const val MAX_STEP_SEC = 0.05f
        const val BASE_FALL_DP = 35f
        const val NEAR_EXTRA_FALL_DP = 45f
        const val WIND_DP = 30f
        const val RESPAWN_PER_SEC = 0.5f
        const val PILE_BIN_DP = 4f
        const val DEPOSIT_PER_RADIUS = 0.9f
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
