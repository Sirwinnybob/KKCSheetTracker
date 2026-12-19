package com.kkc.sheettracker.ui.effects

import com.kkc.sheettracker.data.IdlePhase
import com.kkc.sheettracker.ui.theme.KKCSnowEffect
import com.kkc.sheettracker.ui.theme.KKCThemeEffects
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeEffectsPolicyTest {

    @Test fun animatedBackdropIsBufferedOnlyBetweenGesturesOnSupportedScreens() {
        fun cache(ms: Long, pixels: Long = 1752L * 2800, lowEnd: Boolean = false,
                  mode: ThemeEffectsMode = ThemeEffectsMode.RUNNING) =
            ThemeEffectsPolicy.cacheBackdrop(mode, ms, pixels, lowEnd)
        assertTrue(cache(1500))
        assertFalse(cache(1499))
        assertFalse(cache(2000, lowEnd = true))
        assertFalse(cache(2000, pixels = 8_000_000))
        assertFalse(cache(2000, mode = ThemeEffectsMode.OFF))
        assertFalse(cache(2000, mode = ThemeEffectsMode.RESTING))
        assertFalse(cache(ThemeEffectsPolicy.IDLE_STOP_MS))
    }

    private val snow = KKCThemeEffects(snow = KKCSnowEffect())

    private fun mode(
        effects: KKCThemeEffects = snow,
        userEnabled: Boolean = true,
        animationsDisabled: Boolean = false,
        webViewShowing: Boolean = false,
        idlePhase: IdlePhase = IdlePhase.ACTIVE,
        msSinceInteraction: Long = 1_000L
    ) = ThemeEffectsPolicy.mode(effects, userEnabled, animationsDisabled, webViewShowing, idlePhase, msSinceInteraction)

    @Test
    fun runsOnAnActiveTabletWithASnowTheme() {
        assertEquals(ThemeEffectsMode.RUNNING, mode())
    }

    @Test
    fun offWithoutEffectsOrWhenSwitchedOffOrLowEndOrDimmedOrUnderA3dPane() {
        assertEquals(ThemeEffectsMode.OFF, mode(effects = KKCThemeEffects.None))
        assertEquals(ThemeEffectsMode.OFF, mode(userEnabled = false))
        assertEquals(ThemeEffectsMode.OFF, mode(animationsDisabled = true))
        assertEquals(ThemeEffectsMode.OFF, mode(webViewShowing = true))
        assertEquals(ThemeEffectsMode.OFF, mode(idlePhase = IdlePhase.DIMMED))
        assertEquals(ThemeEffectsMode.OFF, mode(idlePhase = IdlePhase.SYNC_PAUSED))
    }

    @Test
    fun snowStopsAfterTwoMinutesWithoutATouch() {
        assertEquals(2 * 60 * 1000L, ThemeEffectsPolicy.IDLE_STOP_MS)
        assertEquals(ThemeEffectsMode.RUNNING, mode(msSinceInteraction = ThemeEffectsPolicy.IDLE_STOP_MS - 1))
        assertEquals(ThemeEffectsMode.RESTING, mode(msSinceInteraction = ThemeEffectsPolicy.IDLE_STOP_MS))
    }

    @Test
    fun restingKeepsFramesOnlyUntilTheLastFlakeLands() {
        assertTrue(ThemeEffectsPolicy.needsFrames(ThemeEffectsMode.RUNNING, sceneHasMotion = false))
        assertTrue(ThemeEffectsPolicy.needsFrames(ThemeEffectsMode.RESTING, sceneHasMotion = true))
        assertFalse(ThemeEffectsPolicy.needsFrames(ThemeEffectsMode.RESTING, sceneHasMotion = false))
        assertFalse(ThemeEffectsPolicy.needsFrames(ThemeEffectsMode.OFF, sceneHasMotion = true))
    }

    @Test
    fun framesAreCappedAtSixtyPerSecond() {
        assertEquals(60, ThemeEffectsPolicy.MAX_FPS)
        val ms = 1_000_000L
        // A 120 Hz vsync 8.3 ms after the last frame is skipped; a 60 Hz one is not.
        assertTrue(ThemeEffectsPolicy.tooSoon(lastFrameNanos = 1_000 * ms, frameNanos = 1_000 * ms + 8_333_333L))
        assertFalse(ThemeEffectsPolicy.tooSoon(lastFrameNanos = 1_000 * ms, frameNanos = 1_000 * ms + 16_666_667L))
        assertFalse("the first frame always draws", ThemeEffectsPolicy.tooSoon(lastFrameNanos = 0L, frameNanos = 5 * ms))
    }

    @Test
    fun theLoopSleepsBetweenFramesInsteadOfSpinning() {
        val ms = 1_000_000L
        assertEquals(0L, ThemeEffectsPolicy.delayBeforeNextFrameMs(0L, 100 * ms))
        val wait = ThemeEffectsPolicy.delayBeforeNextFrameMs(lastFrameNanos = 100 * ms, nowNanos = 101 * ms)
        assertTrue("waits most of the 16 ms interval", wait in 8L..16L)
        assertEquals(0L, ThemeEffectsPolicy.delayBeforeNextFrameMs(lastFrameNanos = 100 * ms, nowNanos = 130 * ms))
    }

    @Test
    fun tenSecondsOf120HzVsyncsDrawAtMostSixtyFramesASecond() {
        var last = 0L
        var drawn = 0
        val vsync = 8_333_333L
        var now = vsync
        val end = 10_000_000_000L
        while (now <= end) {
            if (!ThemeEffectsPolicy.tooSoon(last, now)) {
                last = now
                drawn++
            }
            now += vsync
        }
        assertTrue("drew $drawn frames in 10 s", drawn in 590..601)
    }
}
