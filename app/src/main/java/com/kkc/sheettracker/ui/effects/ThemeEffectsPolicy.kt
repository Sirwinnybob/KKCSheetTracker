package com.kkc.sheettracker.ui.effects

import com.kkc.sheettracker.data.IdlePhase
import com.kkc.sheettracker.ui.theme.KKCThemeEffects

/** What the theme effects overlay should be doing right now. */
enum class ThemeEffectsMode {
    /** Draw nothing and hold no state: switched off, low-end mode, dimmed, a 3D pane on screen, or no effects. */
    OFF,

    /** Snow falls, lights twinkle, sparkles glint, at up to [ThemeEffectsPolicy.MAX_FPS]. */
    RUNNING,

    /**
     * Nobody has touched the tablet for [ThemeEffectsPolicy.IDLE_STOP_MS]: no new snow. Flakes already
     * in the air finish falling, then the frame loop stops and the scene (lights, the navbar pile)
     * holds still, costing nothing until the next touch.
     */
    RESTING
}

/**
 * When theme animations run and how fast. Pure, so the battery rules are unit-tested.
 *
 * Effects only run on a tablet someone is using: Settings > Look and feel > Theme animations
 * turns them off for good, Low-end mode's animation switch and idle dimming turn them off, a
 * visible 3D pane turns them off (redrawing over a live WebView is costly), and two minutes
 * without a touch stops the snow until the next one.
 */
object ThemeEffectsPolicy {
    /** Snow never animates faster than this, even on a 120 Hz screen. */
    const val MAX_FPS = 60

    /** Minimum time between animation frames, from [MAX_FPS]. */
    const val FRAME_INTERVAL_MS = 1000L / MAX_FPS

    /** Two minutes with no touch or key stops the snow; the next touch starts it again. */
    const val IDLE_STOP_MS = 2 * 60 * 1000L

    /** How often the overlay rechecks idle time while resting (cheap; no frames are drawn). */
    const val IDLE_POLL_MS = 500L

    // A portrait or landscape Tab S8+ buffer is about 19 MiB. Bound the allocation
    // and let Android release it during gestures, idle rest, or low-end mode.
    fun cacheBackdrop(mode: ThemeEffectsMode, idleMs: Long, pixels: Long, lowEnd: Boolean): Boolean =
        mode == ThemeEffectsMode.RUNNING && !lowEnd &&
            idleMs in 1_500L until IDLE_STOP_MS && pixels in 1L..5_000_000L

    fun mode(
        effects: KKCThemeEffects,
        userEnabled: Boolean,
        animationsDisabled: Boolean,
        webViewShowing: Boolean,
        idlePhase: IdlePhase,
        msSinceInteraction: Long
    ): ThemeEffectsMode = when {
        effects.isEmpty -> ThemeEffectsMode.OFF
        !userEnabled -> ThemeEffectsMode.OFF
        animationsDisabled -> ThemeEffectsMode.OFF
        webViewShowing -> ThemeEffectsMode.OFF
        idlePhase != IdlePhase.ACTIVE -> ThemeEffectsMode.OFF
        msSinceInteraction >= IDLE_STOP_MS -> ThemeEffectsMode.RESTING
        else -> ThemeEffectsMode.RUNNING
    }

    /**
     * True when the frame loop must keep going: while running, or while resting until the last
     * flakes and falling snow clumps are gone.
     */
    fun needsFrames(mode: ThemeEffectsMode, sceneHasMotion: Boolean): Boolean = when (mode) {
        ThemeEffectsMode.OFF -> false
        ThemeEffectsMode.RUNNING -> true
        ThemeEffectsMode.RESTING -> sceneHasMotion
    }

    /**
     * How long to wait after a frame that started at [lastFrameNanos] before asking for the next
     * vsync at [nowNanos], so frames come no faster than [MAX_FPS]. A 120 Hz display then animates
     * every other vsync instead of every one.
     */
    fun delayBeforeNextFrameMs(lastFrameNanos: Long, nowNanos: Long): Long {
        if (lastFrameNanos <= 0L) return 0L
        val elapsedMs = (nowNanos - lastFrameNanos) / 1_000_000L
        // Ask a few ms early: the wait ends on the next vsync, never before the interval.
        return (FRAME_INTERVAL_MS - elapsedMs - VSYNC_SLACK_MS).coerceAtLeast(0L)
    }

    /** True when a vsync at [frameNanos] is soon enough after [lastFrameNanos] to skip. */
    fun tooSoon(lastFrameNanos: Long, frameNanos: Long): Boolean =
        lastFrameNanos > 0L && frameNanos - lastFrameNanos < MIN_FRAME_GAP_NANOS

    private const val VSYNC_SLACK_MS = 4L

    /** A frame is skipped when closer than this to the last one (just under 1/60 s, for vsync jitter). */
    private const val MIN_FRAME_GAP_NANOS = 15_500_000L
}
