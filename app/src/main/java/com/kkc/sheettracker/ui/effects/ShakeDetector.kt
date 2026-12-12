package com.kkc.sheettracker.ui.effects

import kotlin.math.sqrt

/**
 * Turns accelerometer readings into "the tablet was shaken": [JOLTS_NEEDED] sharp jolts within
 * [WINDOW_MS], then a [COOLDOWN_MS] rest so one shake makes one flurry. A tablet set down, bumped
 * or carried doesn't count. Pure Kotlin; the overlay feeds it from the sensor only while snow runs.
 */
class ShakeDetector {
    private var firstJoltAtMs = -1L
    private var jolts = 0
    private var lastJoltAtMs = -1L
    private var lastShakeAtMs = Long.MIN_VALUE / 2

    /** Feeds one reading (m/s², gravity included); true when this reading completes a shake. */
    fun onReading(x: Float, y: Float, z: Float, nowMs: Long): Boolean {
        if (nowMs - lastShakeAtMs < COOLDOWN_MS) return false
        val beyondGravity = sqrt(x * x + y * y + z * z) - GRAVITY
        if (beyondGravity < JOLT_MS2) return false
        // One jolt lasts several readings; count it once.
        if (lastJoltAtMs >= 0 && nowMs - lastJoltAtMs < MIN_GAP_MS) return false
        if (firstJoltAtMs < 0 || nowMs - firstJoltAtMs > WINDOW_MS) {
            firstJoltAtMs = nowMs
            jolts = 0
        }
        jolts++
        lastJoltAtMs = nowMs
        if (jolts >= JOLTS_NEEDED) {
            lastShakeAtMs = nowMs
            firstJoltAtMs = -1L
            jolts = 0
            return true
        }
        return false
    }

    companion object {
        const val GRAVITY = 9.81f
        /** About 1.3 g on top of gravity: a deliberate shake, not a bump. */
        const val JOLT_MS2 = 13f
        const val JOLTS_NEEDED = 3
        const val MIN_GAP_MS = 90L
        const val WINDOW_MS = 900L
        const val COOLDOWN_MS = 3_000L
    }
}
