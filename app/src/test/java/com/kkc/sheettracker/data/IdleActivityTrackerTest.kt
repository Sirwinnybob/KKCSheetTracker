package com.kkc.sheettracker.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class IdleActivityTrackerTest {

    private val config = IdlePowerSaveConfig(
        enabled = true,
        idleTimeoutSeconds = 5,
        syncthingPauseTimeoutSeconds = 30
    )

    @Test
    fun `input reset throttle passes the first event then at most once per interval`() {
        val throttle = InputResetThrottle(intervalMs = 1_000L)
        assertTrue(throttle.shouldReset(nowMs = 10_000L))
        assertEquals(false, throttle.shouldReset(nowMs = 10_500L))
        assertEquals(false, throttle.shouldReset(nowMs = 10_999L))
        assertTrue(throttle.shouldReset(nowMs = 11_000L))
        assertEquals(false, throttle.shouldReset(nowMs = 11_001L))
    }

    @Test
    fun `input reset throttle passes the first event even at clock zero`() {
        assertTrue(InputResetThrottle(intervalMs = 1_000L).shouldReset(nowMs = 0L))
    }

    @Test
    fun `main activity resets idle on keys and touch moves through the throttle`() {
        val activity = com.kkc.sheettracker.testutil.SourceFiles
            .mainSource("com/kkc/sheettracker/MainActivity.kt").readText()
        fun override(signature: String): String {
            val start = activity.indexOf(signature)
            assertTrue("missing $signature", start >= 0)
            return activity.substring(start, activity.indexOf("\n    }", start))
        }
        val touch = override("override fun dispatchTouchEvent(")
        assertTrue("perf monitor unchanged", touch.contains("CpuSpikeMonitor.noteUserInput()"))
        assertTrue("touch MOVE resets idle", touch.contains("MotionEvent.ACTION_MOVE") && touch.contains("noteThrottledInteraction()"))
        val key = override("override fun dispatchKeyEvent(")
        assertTrue("perf monitor unchanged", key.contains("CpuSpikeMonitor.noteUserInput()"))
        assertTrue("keys reset idle", key.contains("noteThrottledInteraction()"))
        val note = override("private fun noteThrottledInteraction(")
        assertTrue(note.contains("idleInputThrottle.shouldReset(") && note.contains("idleActivityTracker.reset()"))
    }

    @Test
    fun `stays active before idle timeout`() {
        assertEquals(IdlePhase.ACTIVE, computeIdlePhase(elapsedMs = 4_000L, config = config))
    }

    @Test
    fun `dims exactly at idle timeout`() {
        assertEquals(IdlePhase.DIMMED, computeIdlePhase(elapsedMs = 5_000L, config = config))
    }

    @Test
    fun `stays dimmed before syncthing pause timeout`() {
        assertEquals(IdlePhase.DIMMED, computeIdlePhase(elapsedMs = 29_000L, config = config))
    }

    @Test
    fun `pauses syncthing exactly at pause timeout`() {
        assertEquals(IdlePhase.SYNC_PAUSED, computeIdlePhase(elapsedMs = 30_000L, config = config))
    }

    @Test
    fun `disabled config always stays active regardless of elapsed time`() {
        val disabled = config.copy(enabled = false)
        assertEquals(IdlePhase.ACTIVE, computeIdlePhase(elapsedMs = 999_999L, config = disabled))
    }

    @Test
    fun `persisted idle timeouts are clamped to the safe minimum`() {
        val sanitized = sanitizeIdlePowerSaveConfig(
            IdlePowerSaveConfig(
                enabled = true,
                idleTimeoutSeconds = 0,
                syncthingPauseTimeoutSeconds = -1
            )
        )

        assertEquals(5, sanitized.idleTimeoutSeconds)
        assertEquals(5, sanitized.syncthingPauseTimeoutSeconds)
    }

    @Test
    fun `reset remains active while a concurrent tick recomputes stale idle state`() {
        val clockMs = AtomicLong(0L)
        val tracker = IdleActivityTracker(
            config = kotlinx.coroutines.flow.MutableStateFlow(config),
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
            nowMs = { clockMs.get() },
            tickMs = 0L
        )

        tracker.start()
        try {
            clockMs.set(31_000L)
            waitUntil(2_000L) { tracker.phase.value == IdlePhase.SYNC_PAUSED }

            repeat(250) {
                tracker.reset()
                assertEquals(IdlePhase.ACTIVE, tracker.phase.value)
            }
            assertTrue(tracker.phase.value == IdlePhase.ACTIVE)
        } finally {
            tracker.stop()
        }
    }

    private fun waitUntil(timeoutMs: Long, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return
            Thread.sleep(10L)
        }
        throw AssertionError("Timed out waiting for condition")
    }
}
