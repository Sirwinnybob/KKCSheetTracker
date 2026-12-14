package com.kkc.sheettracker.ui.effects

import com.kkc.sheettracker.ui.theme.KKCSkyStarsEffect
import com.kkc.sheettracker.ui.theme.KKCSnowCapsEffect
import com.kkc.sheettracker.ui.theme.KKCThemeEffectLimits
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Silent Night's still and slow pieces: the snow caps on the cards, the twinkling sky stars, the
 * icicles under the header and the guiding star's twinkle. Plain Kotlin (no Android or Compose),
 * so the shapes and timing are unit-tested; `NightSkyDrawing.kt` draws what this holds.
 *
 * Units are pixels and seconds, like [ThemeEffectsSimulation]. The look follows Hours Tracker's
 * Silent Night and the KKC mockups (`make_kkc_silent.py`).
 */
class NightSky(seed: Long = 7L) {
    private val seed = seed

    /** 0 (bare cards) .. 1 (full caps). Grows only while snow falls; a reset clears it. */
    var capFill = 0f
        private set

    var starX = FloatArray(0); private set
    var starY = FloatArray(0); private set
    /** Star size in pixels (the dot is 0.8 of this, the glint up to 3.2 times). */
    var starSize = FloatArray(0); private set
    var starPhase = FloatArray(0); private set
    /** 1..3 twinkles per [TWINKLE_LOOP_SEC]. */
    var starRate = IntArray(0); private set

    private var starsKey: List<Any>? = null

    /**
     * Places the stars for a screen of [widthPx] x [heightPx]: [KKCSkyStarsEffect.count] on a 10"
     * portrait tablet (800 x 1280 dp), scaled to this screen's area, spread from [topPx] down to
     * 80% of the height. Only rebuilt when something changes, so they don't jump between frames.
     */
    fun configureStars(stars: KKCSkyStarsEffect?, widthPx: Float, heightPx: Float, topPx: Float, density: Float) {
        val key = listOf(stars?.count ?: 0, widthPx, heightPx, topPx, density)
        if (key == starsKey) return
        starsKey = key
        val n = if (stars == null) 0 else starCount(stars.count, widthPx / density, heightPx / density)
        val random = java.util.Random(seed)
        val bottom = max(topPx + 1f, heightPx * STAR_FIELD_BOTTOM)
        starX = FloatArray(n) { random.nextFloat() * widthPx }
        starY = FloatArray(n) { topPx + random.nextFloat() * (bottom - topPx) }
        starSize = FloatArray(n) { (0.6f + random.nextFloat()) * density }
        starPhase = FloatArray(n) { random.nextFloat() }
        starRate = IntArray(n) { 1 + random.nextInt(3) }
    }

    /**
     * Advances the caps by [dtSec]. They build only while [falling] snow is running; without snow in
     * the theme ([snowing] false) they show full straight away, since nothing would ever fill them.
     */
    fun step(dtSec: Float, falling: Boolean, snowing: Boolean, caps: KKCSnowCapsEffect?) {
        if (caps == null) {
            capFill = 0f
            return
        }
        if (!snowing) {
            capFill = 1f
            return
        }
        if (falling) capFill = min(1f, capFill + dtSec.coerceIn(0f, 0.1f) / caps.fillSec)
    }

    /** Back to bare cards, as when the effects stop (dimmed, a 3D pane, switched off). */
    fun reset() {
        capFill = 0f
    }

    companion object {
        /** One full twinkle cycle of the slowest stars, seconds. */
        const val TWINKLE_LOOP_SEC = 8f
        /** Stars stay above this fraction of the screen height, over the hills. */
        const val STAR_FIELD_BOTTOM = 0.8f
        /** A star's dimmest point, of full brightness. */
        const val STAR_LOW = 0.05f
        /** Brighter than this, a star shows a four-point glint as well as its dot. */
        const val GLINT_ABOVE = 0.55f

        /** Stars for a screen of [widthDp] x [heightDp]: [count] on 800 x 1280 dp, scaled to its area. */
        fun starCount(count: Int, widthDp: Float, heightDp: Float): Int {
            if (count <= 0 || widthDp <= 0f || heightDp <= 0f) return 0
            val scaled = count * (widthDp * heightDp) / (800f * 1280f)
            return scaled.roundToInt().coerceIn(0, KKCThemeEffectLimits.MAX_STARS)
        }

        /** How bright star [phase] / [rate] is at [timeSec], [STAR_LOW]..1. */
        fun starBrightness(timeSec: Float, phase: Float, rate: Int): Float =
            twinkle(timeSec, phase, rate, STAR_LOW)

        /** The guiding star's glow, 0.75..1: a slow, steady pulse. */
        fun guidingBrightness(timeSec: Float): Float = twinkle(timeSec, 0.1f, 1, 0.75f)

        /** The guiding star's gentle sway, in degrees. */
        fun guidingSwayDegrees(timeSec: Float): Float =
            8f * sin(2f * PI.toFloat() * timeSec / TWINKLE_LOOP_SEC)

        private fun twinkle(timeSec: Float, phase: Float, rate: Int, low: Float): Float {
            val wave = 0.5f + 0.5f * sin(2f * PI.toFloat() * (rate * timeSec / TWINKLE_LOOP_SEC + phase))
            return low + (1f - low) * wave
        }

        /**
         * One card's snow cap along its top edge, as a closed outline in dp relative to the card's
         * top-left corner (x right, y down, so the drift rises to negative y). [widthDp] is the
         * card's width; [heightDp] is the tallest drift. The drift starts and ends a few dp in from
         * the corners and hangs 4 to 8 dp down over the card's edge, like Hours Tracker's caps.
         *
         * Returned as quadratic segments: a start point, then (control, end) pairs along the top
         * from left to right, round the right end, and back along the underside.
         */
        fun capShape(cardKey: Int, widthDp: Float, heightDp: Float): CapShape {
            val random = java.util.Random(cardKey.toLong() * 7919L + 17L)
            fun between(a: Float, b: Float) = a + random.nextFloat() * (b - a)
            val depth = heightDp / 8f // the mockup's bumps are 3 to 8 dp at full depth
            val left = min(6f, widthDp / 4f)
            val right = widthDp - left
            val segments = ArrayList<Float>()
            var x = left
            val start = floatArrayOf(left, 4f)
            while (x < right - 0.5f) {
                val next = min(right, x + between(26f, 60f))
                segments += (x + next) / 2f
                segments += -between(3f, 8f) * depth
                segments += next
                segments += between(-1f, 2f)
                x = next
            }
            // Round the right end and hang down over the edge.
            val endX = max(left, widthDp - 4f)
            segments += widthDp + 2f; segments += 4f; segments += endX; segments += 8f
            var back = endX
            segments += back; segments += 5f; segments += back; segments += 5f // straight step down
            while (back > left + 4f) {
                val next = max(left + 2f, back - between(18f, 46f))
                segments += (back + next) / 2f
                segments += between(6f, 10f)
                segments += next
                segments += 4f
                back = next
            }
            return CapShape(start, segments.toFloatArray())
        }

        /**
         * The icicles along an edge [widthDp] long, left to right, as (x, width, length) triples in
         * dp. Each is 4 to 8 dp wide and between a third and all of [maxLengthDp] long, 7 to 20 dp
         * apart. The same edge always gets the same icicles, so they don't jump between frames.
         */
        fun icicles(widthDp: Float, maxLengthDp: Float, seed: Int = 4): FloatArray {
            if (widthDp <= 0f || maxLengthDp <= 0f) return FloatArray(0)
            val random = java.util.Random(seed.toLong())
            fun between(a: Float, b: Float) = a + random.nextFloat() * (b - a)
            val out = ArrayList<Float>()
            var x = 0f
            val shortest = maxLengthDp * 0.3f
            while (x < widthDp) {
                val length = between(shortest, maxLengthDp)
                val width = between(4f, 8f)
                out += x; out += min(width, widthDp - x); out += length
                x += between(7f, 20f)
            }
            return out.toFloatArray()
        }
    }
}

/**
 * A snow cap's outline (see [NightSky.capShape]): [start] is the first point, and [quads] holds
 * (controlX, controlY, endX, endY) for each quadratic segment after it. Units are dp.
 */
class CapShape(val start: FloatArray, val quads: FloatArray) {
    val segmentCount: Int get() = quads.size / 4

    /** The highest point the drift reaches (most negative y), in dp. */
    val topDp: Float
        get() {
            var top = start[1]
            var i = 0
            while (i < quads.size) {
                top = min(top, (quads[i + 3] + quads[i + 1]) / 2f) // a quad never rises past its control's midpoint
                top = min(top, quads[i + 3])
                i += 4
            }
            return top
        }
}
