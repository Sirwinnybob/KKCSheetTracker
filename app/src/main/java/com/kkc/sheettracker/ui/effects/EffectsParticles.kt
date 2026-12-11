package com.kkc.sheettracker.ui.effects

/**
 * Short-lived particles for the Christmas extras: a snow burst, a shake flurry, the sleigh's
 * sparkle trail and a tapped bulb's twinkles. A fixed-size pool of parallel arrays, so a burst
 * never allocates and a runaway can't grow past [capacity]. Pure Kotlin, unit-tested directly.
 *
 * Units are pixels and seconds, like [ThemeEffectsSimulation].
 */
class EffectsParticles(val capacity: Int) {
    enum class Kind { PUFF, FLURRY, TRAIL, TWINKLE }

    var count = 0
        private set
    val x = FloatArray(capacity)
    val y = FloatArray(capacity)
    val vx = FloatArray(capacity)
    val vy = FloatArray(capacity)
    val radius = FloatArray(capacity)
    /** Seconds alive so far, and how long it lives; [alpha] fades it out over the last part. */
    val age = FloatArray(capacity)
    val life = FloatArray(capacity)
    val kind = arrayOfNulls<Kind>(capacity)

    /** Adds one particle; false (and nothing added) when the pool is full. */
    fun add(kind: Kind, x: Float, y: Float, vx: Float, vy: Float, radius: Float, life: Float): Boolean {
        if (count >= capacity) return false
        val i = count++
        this.kind[i] = kind
        this.x[i] = x
        this.y[i] = y
        this.vx[i] = vx
        this.vy[i] = vy
        this.radius[i] = radius
        this.age[i] = 0f
        this.life[i] = life
        return true
    }

    /** 1 for most of its life, easing to 0 over the last 40%. */
    fun alpha(i: Int): Float {
        val left = 1f - age[i] / life[i]
        return (left / 0.4f).coerceIn(0f, 1f)
    }

    /**
     * Moves everything on by [dt] and drops what has expired, left the screen of [height], or
     * gone fully behind the navbar ([behindBar] says where the bar's surface is at an x, or null).
     */
    fun step(dt: Float, density: Float, height: Float, behindBar: (Float) -> Float?) {
        var i = 0
        while (i < count) {
            val k = kind[i]!!
            when (k) {
                Kind.PUFF -> {
                    // Light snow thrown up: slowed by the air, then drifting back down.
                    vx[i] *= 1f - (2.2f * dt).coerceAtMost(0.9f)
                    vy[i] += PUFF_GRAVITY_DP * density * dt
                    vy[i] = vy[i].coerceAtMost(PUFF_MAX_FALL_DP * density)
                }
                Kind.FLURRY -> Unit
                Kind.TRAIL -> vy[i] += TRAIL_SINK_DP * density * dt
                Kind.TWINKLE -> {
                    vx[i] *= 1f - (3f * dt).coerceAtMost(0.9f)
                    vy[i] *= 1f - (3f * dt).coerceAtMost(0.9f)
                }
            }
            x[i] += vx[i] * dt
            y[i] += vy[i] * dt
            age[i] += dt
            val surface = if (k == Kind.PUFF || k == Kind.FLURRY) behindBar(x[i]) else null
            val gone = age[i] >= life[i] ||
                y[i] - radius[i] > height ||
                (surface != null && vy[i] > 0f && y[i] - radius[i] > surface)
            if (gone) removeAt(i) else i++
        }
    }

    fun clear() {
        count = 0
    }

    private fun removeAt(i: Int) {
        val last = --count
        if (i == last) return
        x[i] = x[last]; y[i] = y[last]; vx[i] = vx[last]; vy[i] = vy[last]
        radius[i] = radius[last]; age[i] = age[last]; life[i] = life[last]; kind[i] = kind[last]
    }

    companion object {
        const val PUFF_GRAVITY_DP = 320f
        const val PUFF_MAX_FALL_DP = 140f
        const val TRAIL_SINK_DP = 30f
    }
}
