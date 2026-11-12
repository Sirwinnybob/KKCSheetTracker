package com.kkc.sheettracker.update

import com.kkc.sheettracker.data.IdlePhase
import java.util.concurrent.atomic.AtomicBoolean

/** With idle power-save disabled there is no DIMMED phase, so a quiet screen counts as idle after this long. */
internal const val IDLE_FALLBACK_MS = 300_000L

internal data class IdleSnapshot(
    val phase: IdlePhase,
    val idleSaveEnabled: Boolean,
    val msSinceInteraction: Long,
)

/** Idle when the tracker left ACTIVE; with idle power-save off, after [IDLE_FALLBACK_MS] without a touch. */
internal fun isIdleForUpdate(s: IdleSnapshot): Boolean =
    if (s.idleSaveEnabled) s.phase != IdlePhase.ACTIVE else s.msSinceInteraction >= IDLE_FALLBACK_MS

/** EMERGENCY if any update is an emergency, else GENERAL if any, else null (nothing to install). */
internal fun batchUrgency(urgencies: List<UpdateUrgency>): UpdateUrgency? = when {
    UpdateUrgency.EMERGENCY in urgencies -> UpdateUrgency.EMERGENCY
    UpdateUrgency.GENERAL in urgencies -> UpdateUrgency.GENERAL
    else -> null
}

/** Emergency installs regardless of activity; General waits for the tablet to be idle. */
internal fun shouldInstallNow(batch: UpdateUrgency?, idle: IdleSnapshot): Boolean = when (batch) {
    null -> false
    UpdateUrgency.EMERGENCY -> true
    UpdateUrgency.GENERAL -> isIdleForUpdate(idle)
}

internal enum class AutoStepResult { SUCCESS, FAILED }

internal enum class AutoRunNext { NEXT_STEP, END }

/**
 * What an unattended run does after a step. A failed companion app is skipped so it cannot block
 * Sheet Tracker (always last); Sheet Tracker's own failure ends the run. (Manual Update All stops on any failure.)
 */
internal fun nextAutoStepAfter(result: AutoStepResult, isSelf: Boolean, hasNext: Boolean): AutoRunNext = when {
    result == AutoStepResult.FAILED && isSelf -> AutoRunNext.END
    hasNext -> AutoRunNext.NEXT_STEP
    else -> AutoRunNext.END
}

/**
 * Gate right before the Sheet Tracker install, which replaces the process. General needs a clean
 * fresh flush and a tablet that is still idle ([idle] taken at that moment; null means unknown).
 * Emergency installs regardless.
 */
internal fun mayInstallSelfStep(batch: UpdateUrgency, flushFailed: List<String>, idle: IdleSnapshot?): Boolean =
    when (batch) {
        UpdateUrgency.EMERGENCY -> true
        UpdateUrgency.GENERAL -> flushFailed.isEmpty() && idle != null && isIdleForUpdate(idle)
    }

/** Foreground rescan interval; also the earliest retry of an auto install that failed. */
internal const val UPDATE_RESCAN_INTERVAL_MS = 20 * 60 * 1000L

/** Last failed unattended install of one package: the version tried and when (elapsedRealtime). */
internal data class FailedAutoInstall(val versionCode: Long, val atElapsedMs: Long)

/**
 * Whether an auto run may try [candidateVersionCode] again: nothing failed, a newer version
 * appeared, or [retryIntervalMs] has passed since the failure (never loop faster than the scan).
 */
internal fun shouldRetryAfterFailure(
    failed: FailedAutoInstall?,
    candidateVersionCode: Long,
    nowMs: Long,
    retryIntervalMs: Long,
): Boolean = failed == null ||
    candidateVersionCode > failed.versionCode ||
    nowMs - failed.atElapsedMs >= retryIntervalMs

/** Toast only the first time a given package version fails; later failures are only logged. */
internal fun isFirstAutoFailure(previous: FailedAutoInstall?, versionCode: Long): Boolean =
    previous == null || previous.versionCode != versionCode

/** Lets only one install attempt run at a time. */
internal class InstallInFlightGuard {
    private val inFlight = AtomicBoolean(false)

    fun tryStart(): Boolean = inFlight.compareAndSet(false, true)

    /**
     * Releases the guard unconditionally. Call it only on the path that won [tryStart] (typically in a
     * try/finally around the work that started), never from a path that lost: that would free the
     * guard while the winner is still installing.
     */
    fun finish() {
        inFlight.set(false)
    }
}
