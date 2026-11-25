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

/**
 * Whether one pending update may join an unattended run now. Emergency: always. Sheet Tracker General
 * ([isSelf]): only inside an update window ([UpdateWindows.kt]), even while someone touches the tablet
 * (windows are break time). Companion General: the idle rule.
 */
internal fun mayAutoInstallStep(urgency: UpdateUrgency, isSelf: Boolean, idle: IdleSnapshot, inWindow: Boolean): Boolean =
    when {
        urgency == UpdateUrgency.EMERGENCY -> true
        isSelf -> inWindow
        else -> isIdleForUpdate(idle)
    }

/** True on the first call inside an update window after a call outside one (or the very first call). */
internal class WindowEntryDetector {
    private var wasInWindow = false

    fun entered(inWindow: Boolean): Boolean {
        val entered = inWindow && !wasInWindow
        wasInWindow = inWindow
        return entered
    }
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
 * Gate right before the Sheet Tracker install, which replaces the process. General needs a clean fresh
 * flush and an update window still open ([inWindow] read at that moment: companion installs before it
 * may have taken minutes). Emergency installs regardless.
 */
internal fun mayInstallSelfStep(selfUrgency: UpdateUrgency, flushFailed: List<String>, inWindow: Boolean): Boolean =
    when (selfUrgency) {
        UpdateUrgency.EMERGENCY -> true
        UpdateUrgency.GENERAL -> flushFailed.isEmpty() && inWindow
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
 * [launchOnResume] is a healthy run whose next step waits for the activity to resume (paused but started).
 */
internal fun isStaleManualRun(
    launched: Boolean,
    installStarting: Boolean,
    stepCheckRunning: Boolean,
    launchOnResume: Boolean,
    canInstall: Boolean,
): Boolean = !launched && !installStarting && !stepCheckRunning && !launchOnResume && canInstall

/** One of this app's unfinished PackageInstaller sessions ([PackageInstaller.SessionInfo] reduced). */
internal data class ExistingSession(val sessionId: Int, val appPackageName: String?, val active: Boolean)

internal sealed class SessionConflict {
    object None : SessionConflict()
    /** A session this process committed for the package is still pending: wait for it instead of a second one. */
    data class InProgress(val sessionId: Int) : SessionConflict()
    /** Earlier sessions for the package that are not active (left over): abandon them, then install. */
    data class Stale(val sessionIds: List<Int>) : SessionConflict()
}

/**
 * What to do about this app's existing sessions for [targetPackage] before creating a new one.
 * A committed session stays "active" until it finishes, including one waiting for the user's confirm
 * dialog, so adoption is narrow: only a non-[interactive] install adopts, and only an active session in
 * [committedByThisProcess]. An interactive install always gets a fresh session (and so a fresh dialog);
 * an unknown active session is left alone. Inactive leftovers for the package are abandoned.
 */
internal fun sessionConflictFor(
    targetPackage: String,
    sessions: List<ExistingSession>,
    interactive: Boolean,
    committedByThisProcess: Set<Int>,
): SessionConflict {
    val mine = sessions.filter { it.appPackageName == targetPackage }
    if (!interactive) {
        mine.firstOrNull { it.active && it.sessionId in committedByThisProcess }
            ?.let { return SessionConflict.InProgress(it.sessionId) }
    }
    val stale = mine.filter { !it.active }.map { it.sessionId }
    return if (stale.isEmpty()) SessionConflict.None else SessionConflict.Stale(stale)
}

/**
 * Process-wide record of PackageInstaller sessions: those this process committed (the only ones an
 * unattended install may adopt) and those it abandoned after a step timeout (their late results are ignored).
 */
internal object InstallSessions {
    private val committed = java.util.concurrent.ConcurrentHashMap.newKeySet<Int>()
    private val abandoned = java.util.concurrent.ConcurrentHashMap.newKeySet<Int>()

    fun noteCommitted(sessionId: Int) {
        committed += sessionId
    }

    fun noteAbandoned(sessionId: Int) {
        abandoned += sessionId
        committed -= sessionId
    }

    fun committedIds(): Set<Int> = committed.toSet()

    fun wasAbandoned(sessionId: Int): Boolean = sessionId in abandoned

    fun clearForTest() {
        committed.clear()
        abandoned.clear()
    }
}

/**
 * The one install guard of the process, shared by every [UpdateManager] (manual Update All and auto
 * runs) and [BackgroundSelfUpdateWorker], so an in-app run and a background run never overlap.
 */
internal val processInstallGuard = InstallInFlightGuard()

/** Lets only one install attempt run at a time. */
internal class InstallInFlightGuard {
    private val inFlight = AtomicBoolean(false)

    fun tryStart(): Boolean = inFlight.compareAndSet(false, true)

    val held: Boolean get() = inFlight.get()

    /**
     * Releases the guard unconditionally. Call it only on the path that won [tryStart] (typically in a
     * try/finally around the work that started), never from a path that lost: that would free the
     * guard while the winner is still installing.
     */
    fun finish() {
        inFlight.set(false)
    }
}
