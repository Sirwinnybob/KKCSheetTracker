package com.kkc.sheettracker.perf

import android.os.SystemClock

/**
 * Tells the CPU spike monitor when a theme animation (falling snow, twinkling lights) drew a frame.
 *
 * Those frames are deliberate, capped at 60 fps and stop on their own after a couple of idle
 * minutes, so the "screen keeps redrawing while nobody touches it" detector should not report
 * them as a leak. Sustained high CPU is still reported as usual.
 */
object ThemeEffectsSignal {
    @Volatile
    private var lastFrameUptimeMs = Long.MIN_VALUE / 2

    /** Called by the theme effects overlay for each frame it animates. */
    fun noteFrame(nowUptimeMs: Long = SystemClock.uptimeMillis()) {
        lastFrameUptimeMs = nowUptimeMs
    }

    /** True when an effects frame was drawn within the last [windowMs]. */
    fun animatedWithin(windowMs: Long, nowUptimeMs: Long = SystemClock.uptimeMillis()): Boolean =
        nowUptimeMs - lastFrameUptimeMs <= windowMs
}
