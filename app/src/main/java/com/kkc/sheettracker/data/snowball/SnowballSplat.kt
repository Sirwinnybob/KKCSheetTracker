package com.kkc.sheettracker.data.snowball

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** A circle of snow, in dp. */
data class SnowBlob(val x: Float, val y: Float, val r: Float)

/** A clump of flung snow, in dp; [angle] is the direction it flew in (radians). */
data class SnowClump(val x: Float, val y: Float, val r: Float, val angle: Float)

/** The shape of one splat: a lumpy blob with streaks, plus spray flung around it. */
data class SnowSplatShape(
    val cx: Float,
    val cy: Float,
    /** Rough radius of the main blob. */
    val radius: Float,
    val blobs: List<SnowBlob>,
    val spray: List<SnowClump>
)

/**
 * Small LCG so every device (and the mockup renderer) gets the same numbers for a seed.
 * Mirrors Rng in the mockup's splat.py.
 */
class SnowRng(seed: Long) {
    private var s = (seed xor 0x5DEECE66DL) and MASK

    fun next(): Double {
        s = (s * 0x5DEECE66DL + 0xBL) and MASK
        return (s ushr 17).toDouble() / (1L shl 31).toDouble()
    }

    fun range(a: Double, b: Double) = a + (b - a) * next()

    private companion object {
        const val MASK = (1L shl 48) - 1
    }
}

object SnowballSplat {
    /**
     * The splat for [seed] on a [w] x [h] dp screen. [slot] spreads several splats of one volley
     * over the screen (0 = the first, centred as usual).
     */
    fun make(seed: Long, w: Float, h: Float, slot: Int = 0): SnowSplatShape {
        val r = SnowRng(seed)
        val m = min(w, h).toDouble()
        var cx = w * r.range(0.30, 0.70)
        var cy = h * r.range(0.30, 0.62)
        // Extra splats of a volley sit around the screen instead of piling on one spot, and are a
        // bit smaller so the screen stays usable after one quick wipe.
        val scale = if (slot == 0) 1.0 else 0.72
        if (slot > 0) {
            val spots = listOf(0.25 to 0.28, 0.75 to 0.30, 0.28 to 0.72, 0.72 to 0.74)
            val (fx, fy) = spots[(slot - 1) % spots.size]
            cx = w * (fx + r.range(-0.06, 0.06))
            cy = h * (fy + r.range(-0.05, 0.05))
        }
        val big = m * 0.30 * scale
        val blobs = ArrayList<SnowBlob>(1 + 22 + 40 + 11 * 9)
        blobs += SnowBlob(cx.toFloat(), cy.toFloat(), (big * 0.72).toFloat())
        val lobes = 22
        for (i in 0 until lobes) {
            val a = i.toDouble() / lobes * 2 * PI + r.range(-0.12, 0.12)
            val d = big * r.range(0.45, 0.78)
            blobs += SnowBlob((cx + cos(a) * d).toFloat(), (cy + sin(a) * d).toFloat(), (big * r.range(0.30, 0.55)).toFloat())
        }
        // Lumpy rim: small lobes all round the edge so it reads as packed snow, not a disc.
        for (i in 0 until 40) {
            val a = i / 40.0 * 2 * PI + r.range(-0.08, 0.08)
            val d = big * r.range(0.92, 1.12)
            blobs += SnowBlob((cx + cos(a) * d).toFloat(), (cy + sin(a) * d).toFloat(), (big * r.range(0.08, 0.18)).toFloat())
        }
        // Streaks: rows of shrinking circles flung outwards.
        for (i in 0 until 11) {
            val a = r.range(0.0, 2 * PI)
            val length = big * r.range(1.0, 1.9)
            val width = big * r.range(0.14, 0.24)
            val steps = 9
            for (k in 0 until steps) {
                val t = k.toDouble() / (steps - 1)
                val d = big * 0.6 + length * t
                blobs += SnowBlob((cx + cos(a) * d).toFloat(), (cy + sin(a) * d).toFloat(), (width * (1 - 0.75 * t)).toFloat())
            }
        }
        val spray = ArrayList<SnowClump>(38)
        for (i in 0 until 38) {
            val a = r.range(0.0, 2 * PI)
            val d = big * r.range(1.2, 3.6)
            val x = (cx + cos(a) * d).coerceIn(0.0, w.toDouble())
            val y = (cy + sin(a) * d).coerceIn(0.0, h.toDouble())
            spray += SnowClump(x.toFloat(), y.toFloat(), (r.range(7.0, 30.0) * scale).toFloat(), a.toFloat())
        }
        return SnowSplatShape(cx.toFloat(), cy.toFloat(), big.toFloat(), blobs, spray)
    }
}
