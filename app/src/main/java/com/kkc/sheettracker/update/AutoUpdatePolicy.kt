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

/**
 * Cheap pre-checks of the auto-install tick: no manual Update All or auto run in progress, no failed or
 * postponed run waiting for the next scan, and no recent manual single-app install still in its hold.
 */
internal fun mayStartAutoRun(
    updateAllActive: Boolean,
    autoRunActive: Boolean,
    retryAfterScan: Boolean,
    nowMs: Long,
    manualHoldUntilMs: Long,
): Boolean = !updateAllActive && !autoRunActive && !retryAfterScan && nowMs >= manualHoldUntilMs

internal enum class PrepareOutcome { POSTPONE, NOTHING_TO_INSTALL, INSTALL }

/**
 * After the pre-install check and flush of an auto run. General never replaces the process while a save
 * may be unfinished, so a failed flush postpones it; Emergency continues. Nothing verified ends the run.
 */
internal fun prepareOutcome(urgency: UpdateUrgency, flushFailed: List<String>, verifiedSteps: Int): PrepareOutcome = when {
    flushFailed.isNotEmpty() && urgency != UpdateUrgency.EMERGENCY -> PrepareOutcome.POSTPONE
    verifiedSteps == 0 -> PrepareOutcome.NOTHING_TO_INSTALL
    else -> PrepareOutcome.INSTALL
}

/** PackageInstaller session id when a status broadcast carries none. */
internal const val NO_SESSION_ID = -1

/**
 * Whether an install result belongs to the current auto step: same package and the session this step
 * created. A late result from an earlier session of the same package does not count. A result without a
 * session id falls back to the package match (the previous behavior).
 */
internal fun isResultForCurrentAutoStep(
    currentPackage: String?,
    currentSessionId: Int?,
    resultPackage: String,
    resultSessionId: Int,
): Boolean {
    if (currentPackage == null || currentPackage != resultPackage) return false
    if (resultSessionId == NO_SESSION_ID) return true
    return currentSessionId != null && currentSessionId == resultSessionId
}

/**
 * A manual Update All whose installer never opened (install-permission screen left without granting) is
 * stale once installs are allowed again: nothing will ever advance it, so it must not block auto runs.
 * [installStarting] covers the copy/commit after the permission was granted, before the installer opens.
 */
internal fun isStaleManualRun(launched: Boolean, installStarting: Boolean, stepCheckRunning: Boolean, canInstall: Boolean): Boolean =
    !launched && !installStarting && !stepCheckRunning && canInstall

/** One of this app's unfinished PackageInstaller sessions ([PackageInstaller.SessionInfo] reduced). */
internal data class ExistingSession(val sessionId: Int, val appPackageName: String?, val active: Boolean)

internal sealed class SessionConflict {
    object None : SessionConflict()
    /** An earlier session for the package is still committing: do not start a second one. */
    data class InProgress(val sessionId: Int) : SessionConflict()
    /** Earlier sessions for the package that make no progress (left over): abandon them, then install. */
    data class Stale(val sessionIds: List<Int>) : SessionConflict()
}

/** What to do about this app's existing sessions for [targetPackage] before creating a new one. */
internal fun sessionConflictFor(targetPackage: String, sessions: List<ExistingSession>): SessionConflict {
    val mine = sessions.filter { it.appPackageName == targetPackage }
    mine.firstOrNull { it.active }?.let { return SessionConflict.InProgress(it.sessionId) }
    return if (mine.isEmpty()) SessionConflict.None else SessionConflict.Stale(mine.map { it.sessionId })
}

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
