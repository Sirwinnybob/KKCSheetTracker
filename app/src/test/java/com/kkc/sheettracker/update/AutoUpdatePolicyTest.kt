package com.kkc.sheettracker.update

import com.kkc.sheettracker.data.IdleActivityTracker
import com.kkc.sheettracker.data.IdlePhase
import com.kkc.sheettracker.data.IdlePowerSaveConfig
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoUpdatePolicyTest {

    private fun snapshot(
        phase: IdlePhase = IdlePhase.ACTIVE,
        idleSaveEnabled: Boolean = true,
        msSinceInteraction: Long = 0L,
    ) = IdleSnapshot(phase, idleSaveEnabled, msSinceInteraction)

    @Test
    fun emergencyInstallsWhileActive() {
        assertTrue(shouldInstallNow(UpdateUrgency.EMERGENCY, snapshot(IdlePhase.ACTIVE)))
    }

    @Test
    fun generalWaitsWhileActive() {
        assertFalse(shouldInstallNow(UpdateUrgency.GENERAL, snapshot(IdlePhase.ACTIVE)))
    }

    @Test
    fun generalInstallsWhenDimmed() {
        assertTrue(shouldInstallNow(UpdateUrgency.GENERAL, snapshot(IdlePhase.DIMMED)))
    }

    @Test
    fun generalInstallsWhenSyncPaused() {
        assertTrue(shouldInstallNow(UpdateUrgency.GENERAL, snapshot(IdlePhase.SYNC_PAUSED)))
    }

    @Test
    fun disabledIdleSaveUsesFiveMinuteFallback() {
        val justUnder = snapshot(idleSaveEnabled = false, msSinceInteraction = 299_000L)
        val atLimit = snapshot(idleSaveEnabled = false, msSinceInteraction = 300_000L)
        assertEquals(300_000L, IDLE_FALLBACK_MS)
        assertFalse(shouldInstallNow(UpdateUrgency.GENERAL, justUnder))
        assertTrue(shouldInstallNow(UpdateUrgency.GENERAL, atLimit))
    }

    @Test
    fun enabledIdleSaveIgnoresFallbackTimer() {
        val longQuietButActive = snapshot(IdlePhase.ACTIVE, idleSaveEnabled = true, msSinceInteraction = 900_000L)
        assertFalse(isIdleForUpdate(longQuietButActive))
    }

    @Test
    fun nullBatchNeverInstalls() {
        assertFalse(shouldInstallNow(null, snapshot(IdlePhase.SYNC_PAUSED, msSinceInteraction = 999_999L)))
    }

    @Test
    fun batchUrgencyPrefersEmergencyThenGeneralThenNull() {
        assertEquals(
            UpdateUrgency.EMERGENCY,
            batchUrgency(listOf(UpdateUrgency.GENERAL, UpdateUrgency.EMERGENCY)),
        )
        assertEquals(UpdateUrgency.GENERAL, batchUrgency(listOf(UpdateUrgency.GENERAL)))
        assertNull(batchUrgency(emptyList()))
    }

    @Test
    fun guardAllowsOnlyOneStartUntilFinished() {
        val guard = InstallInFlightGuard()
        assertTrue(guard.tryStart())
        assertFalse(guard.tryStart())
        guard.finish()
        assertTrue(guard.tryStart())
    }

    @Test
    fun guardLetsExactlyOneOfManyConcurrentStartsWin() {
        val guard = InstallInFlightGuard()
        val threads = 16
        val ready = java.util.concurrent.CountDownLatch(threads)
        val go = java.util.concurrent.CountDownLatch(1)
        val wins = java.util.concurrent.atomic.AtomicInteger(0)
        val pool = java.util.concurrent.Executors.newFixedThreadPool(threads)
        try {
            val futures = (1..threads).map {
                pool.submit {
                    ready.countDown()
                    go.await()
                    if (guard.tryStart()) wins.incrementAndGet()
                }
            }
            assertTrue(ready.await(5, java.util.concurrent.TimeUnit.SECONDS))
            go.countDown()
            futures.forEach { it.get(5, java.util.concurrent.TimeUnit.SECONDS) }
        } finally {
            pool.shutdownNow()
        }
        assertEquals(1, wins.get())
    }

    @Test
    fun trackerMsSinceInteractionAdvancesAndResets() {
        var now = 1_000L
        val tracker = IdleActivityTracker(
            config = MutableStateFlow(IdlePowerSaveConfig()),
            nowMs = { now },
        )
        assertEquals(0L, tracker.msSinceInteraction())
        now = 8_500L
        assertEquals(7_500L, tracker.msSinceInteraction())
        tracker.reset()
        assertEquals(0L, tracker.msSinceInteraction())
        now = 9_000L
        assertEquals(500L, tracker.msSinceInteraction())
    }

    // ── Auto run state machine ──

    @Test
    fun successContinuesWhileStepsRemain() {
        assertEquals(AutoRunNext.NEXT_STEP, nextAutoStepAfter(AutoStepResult.SUCCESS, isSelf = false, hasNext = true))
        assertEquals(AutoRunNext.END, nextAutoStepAfter(AutoStepResult.SUCCESS, isSelf = false, hasNext = false))
        assertEquals(AutoRunNext.END, nextAutoStepAfter(AutoStepResult.SUCCESS, isSelf = true, hasNext = false))
    }

    @Test
    fun failedExternalStepIsSkippedSoSheetTrackerStillInstalls() {
        assertEquals(AutoRunNext.NEXT_STEP, nextAutoStepAfter(AutoStepResult.FAILED, isSelf = false, hasNext = true))
        assertEquals(AutoRunNext.END, nextAutoStepAfter(AutoStepResult.FAILED, isSelf = false, hasNext = false))
    }

    @Test
    fun failedSelfStepEndsTheRun() {
        assertEquals(AutoRunNext.END, nextAutoStepAfter(AutoStepResult.FAILED, isSelf = true, hasNext = true))
        assertEquals(AutoRunNext.END, nextAutoStepAfter(AutoStepResult.FAILED, isSelf = true, hasNext = false))
    }

    @Test
    fun generalSelfStepNeedsACleanFlushAndAFreshIdleTablet() {
        val idle = snapshot(phase = IdlePhase.DIMMED)
        assertTrue(mayInstallSelfStep(UpdateUrgency.GENERAL, emptyList(), idle))
        assertFalse("flush failed", mayInstallSelfStep(UpdateUrgency.GENERAL, listOf("pdf-markup"), idle))
        assertFalse("user came back", mayInstallSelfStep(UpdateUrgency.GENERAL, emptyList(), snapshot(phase = IdlePhase.ACTIVE)))
        assertFalse("no snapshot available", mayInstallSelfStep(UpdateUrgency.GENERAL, emptyList(), null))
        assertFalse(
            "idle save off and touched recently",
            mayInstallSelfStep(UpdateUrgency.GENERAL, emptyList(), snapshot(idleSaveEnabled = false, msSinceInteraction = 1_000L))
        )
    }

    @Test
    fun nothingRecordedAllowsAutoInstall() {
        assertTrue(shouldRetryAfterFailure(null, candidateVersionCode = 5, nowMs = 0L, retryIntervalMs = UPDATE_RESCAN_INTERVAL_MS))
    }

    @Test
    fun failedVersionIsBlockedUntilTheRetryIntervalPasses() {
        val failed = FailedAutoInstall(versionCode = 5, atElapsedMs = 1_000L)
        assertFalse("right after the failure", shouldRetryAfterFailure(failed, 5, 1_000L, UPDATE_RESCAN_INTERVAL_MS))
        assertFalse("one ms short", shouldRetryAfterFailure(failed, 5, 1_000L + UPDATE_RESCAN_INTERVAL_MS - 1, UPDATE_RESCAN_INTERVAL_MS))
        assertTrue("interval passed", shouldRetryAfterFailure(failed, 5, 1_000L + UPDATE_RESCAN_INTERVAL_MS, UPDATE_RESCAN_INTERVAL_MS))
    }

    @Test
    fun newerVersionIsAllowedImmediatelyAfterAFailure() {
        val failed = FailedAutoInstall(versionCode = 5, atElapsedMs = 1_000L)
        assertTrue(shouldRetryAfterFailure(failed, 6, 1_000L, UPDATE_RESCAN_INTERVAL_MS))
    }

    @Test
    fun toastOnlyOnTheFirstFailurePerVersion() {
        assertTrue(isFirstAutoFailure(null, 5))
        assertFalse(isFirstAutoFailure(FailedAutoInstall(5, 0L), 5))
        assertTrue(isFirstAutoFailure(FailedAutoInstall(5, 0L), 6))
    }

    @Test
    fun retryIntervalIsTheTwentyMinuteScanInterval() {
        assertEquals(20 * 60 * 1000L, UPDATE_RESCAN_INTERVAL_MS)
    }

    // ── Auto run decisions extracted from UpdateManager ──

    @Test
    fun tickStartsOnlyWhenNothingElseHoldsTheTablet() {
        assertTrue(mayStartAutoRun(false, false, false, nowMs = 10_000L, manualHoldUntilMs = 5_000L))
        assertFalse("manual Update All active", mayStartAutoRun(true, false, false, 10_000L, 0L))
        assertFalse("auto run active", mayStartAutoRun(false, true, false, 10_000L, 0L))
        assertFalse("waiting for the next scan", mayStartAutoRun(false, false, true, 10_000L, 0L))
        assertFalse("manual install hold", mayStartAutoRun(false, false, false, 10_000L, 10_001L))
    }

    @Test
    fun generalRunIsPostponedWhenAFlushFailed() {
        assertEquals(PrepareOutcome.POSTPONE, prepareOutcome(UpdateUrgency.GENERAL, listOf("pdf-markup"), verifiedSteps = 2))
        assertEquals(PrepareOutcome.POSTPONE, prepareOutcome(UpdateUrgency.GENERAL, listOf("pdf-markup"), verifiedSteps = 0))
    }

    @Test
    fun emergencyRunContinuesDespiteAFailedFlush() {
        assertEquals(PrepareOutcome.INSTALL, prepareOutcome(UpdateUrgency.EMERGENCY, listOf("clock-in"), verifiedSteps = 1))
    }

    @Test
    fun runWithNothingVerifiedEnds() {
        assertEquals(PrepareOutcome.NOTHING_TO_INSTALL, prepareOutcome(UpdateUrgency.GENERAL, emptyList(), verifiedSteps = 0))
        assertEquals(PrepareOutcome.NOTHING_TO_INSTALL, prepareOutcome(UpdateUrgency.EMERGENCY, listOf("x"), verifiedSteps = 0))
        assertEquals(PrepareOutcome.INSTALL, prepareOutcome(UpdateUrgency.GENERAL, emptyList(), verifiedSteps = 1))
    }

    @Test
    fun resultCountsOnlyForTheCurrentStepsSession() {
        val pkg = "com.example.timecard"
        assertTrue(isResultForCurrentAutoStep(pkg, currentSessionId = 7, resultPackage = pkg, resultSessionId = 7))
        assertFalse("late result of an earlier session", isResultForCurrentAutoStep(pkg, 7, pkg, 6))
        assertFalse("session not created yet", isResultForCurrentAutoStep(pkg, null, pkg, 6))
        assertFalse("another package", isResultForCurrentAutoStep(pkg, 7, "com.kkc.vnccast", 7))
        assertFalse("no current step", isResultForCurrentAutoStep(null, null, pkg, 7))
        assertTrue("unknown result session falls back to the package", isResultForCurrentAutoStep(pkg, 7, pkg, NO_SESSION_ID))
    }

    @Test
    fun staleManualRunIsDroppedOnlyOnceInstallsAreAllowed() {
        assertTrue(isStaleManualRun(launched = false, installStarting = false, stepCheckRunning = false, launchOnResume = false, canInstall = true))
        assertFalse("still blocked on the permission", isStaleManualRun(false, false, false, false, canInstall = false))
        assertFalse("installer opened", isStaleManualRun(true, false, false, false, true))
        assertFalse("install copying after the permission was granted", isStaleManualRun(false, true, false, false, true))
        assertFalse("confirming the step", isStaleManualRun(false, false, true, false, true))
        assertFalse(
            "next step waits for the activity to resume",
            isStaleManualRun(launched = false, installStarting = false, stepCheckRunning = false, launchOnResume = true, canInstall = true),
        )
    }

    @Test
    fun nonInteractiveInstallAdoptsOnlyItsOwnCommittedActiveSession() {
        val pkg = "com.kkc.sheettracker"
        val sessions = listOf(ExistingSession(4, pkg, active = false), ExistingSession(3, pkg, active = true))
        assertEquals(SessionConflict.InProgress(3), sessionConflictFor(pkg, sessions, interactive = false, committedByThisProcess = setOf(3)))
        assertEquals(
            "unknown ACTIVE session is not adopted; the inactive leftover is still abandoned",
            SessionConflict.Stale(listOf(4)),
            sessionConflictFor(pkg, sessions, interactive = false, committedByThisProcess = emptySet()),
        )
        assertEquals(
            SessionConflict.None,
            sessionConflictFor(pkg, listOf(ExistingSession(3, pkg, active = true)), interactive = false, committedByThisProcess = setOf(9)),
        )
    }

    @Test
    fun interactiveInstallNeverAdopts() {
        val pkg = "com.kkc.sheettracker"
        assertEquals(
            "a fresh session gives a fresh confirm dialog",
            SessionConflict.None,
            sessionConflictFor(pkg, listOf(ExistingSession(3, pkg, active = true)), interactive = true, committedByThisProcess = setOf(3)),
        )
        assertEquals(
            SessionConflict.Stale(listOf(4)),
            sessionConflictFor(
                pkg,
                listOf(ExistingSession(4, pkg, active = false), ExistingSession(3, pkg, active = true)),
                interactive = true,
                committedByThisProcess = setOf(3),
            ),
        )
    }

    @Test
    fun sessionsOfOtherPackagesAreIgnored() {
        val pkg = "com.kkc.sheettracker"
        assertEquals(SessionConflict.None, sessionConflictFor(pkg, emptyList(), interactive = false, committedByThisProcess = emptySet()))
        assertEquals(
            SessionConflict.None,
            sessionConflictFor(
                pkg,
                listOf(ExistingSession(1, "com.example.timecard", active = true), ExistingSession(2, null, active = false)),
                interactive = false,
                committedByThisProcess = setOf(1),
            ),
        )
        assertEquals(
            SessionConflict.Stale(listOf(4, 5)),
            sessionConflictFor(
                pkg,
                listOf(ExistingSession(4, pkg, active = false), ExistingSession(5, pkg, active = false)),
                interactive = false,
                committedByThisProcess = setOf(4),
            ),
        )
    }

    @Test
    fun installSessionRegistryTracksCommittedAndAbandonedIds() {
        InstallSessions.clearForTest()
        InstallSessions.noteCommitted(41)
        assertTrue(41 in InstallSessions.committedIds())
        assertFalse(InstallSessions.wasAbandoned(41))
        InstallSessions.noteAbandoned(41)
        assertTrue(InstallSessions.wasAbandoned(41))
        assertFalse("an abandoned session is never adopted", 41 in InstallSessions.committedIds())
        InstallSessions.clearForTest()
    }

    @Test
    fun emergencySelfStepInstallsEvenWhenBusyOrFlushFailed() {
        assertTrue(mayInstallSelfStep(UpdateUrgency.EMERGENCY, listOf("clock-in"), snapshot(phase = IdlePhase.ACTIVE)))
        assertTrue(mayInstallSelfStep(UpdateUrgency.EMERGENCY, emptyList(), null))
    }
}
