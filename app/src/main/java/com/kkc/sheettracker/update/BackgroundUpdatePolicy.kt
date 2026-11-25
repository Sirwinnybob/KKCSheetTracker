package com.kkc.sheettracker.update

/** Process-wide: [com.kkc.sheettracker.MainActivity] is started (set in onStart/onStop). */
object AppForeground {
    @Volatile
    var activityStarted: Boolean = false
}

/** Why a background update run stops before looking at the feed. */
internal enum class BackgroundSkip {
    /** Sheet Tracker is open: its own 5 s auto-install tick handles the window. */
    ACTIVITY_STARTED,
    /** A self install already wrote the resume file and is replacing the process. */
    INSTALL_IN_FLIGHT,
    /** The alarm fired late (e.g. Doze) and the window has closed: wait for the next one. */
    OUTSIDE_WINDOW,
    /** A run already read the feed in this window (an extra alarm after a process start): nothing to do. */
    WINDOW_HANDLED,
}

/** What [PackageInstallReceiver] does with a background (worker) session's status. */
internal enum class BackgroundResultAction {
    LOG_SUCCESS,
    /** Needs the user's confirmation: abandon it (never a dialog over another app) and count a failure. */
    ABANDON_AND_FAIL,
    /** The late ABORTED result of a session this process abandoned: already counted. */
    IGNORE,
    FAIL,
}

internal fun backgroundResultAction(status: Int, wasAbandoned: Boolean): BackgroundResultAction = when {
    status == android.content.pm.PackageInstaller.STATUS_SUCCESS -> BackgroundResultAction.LOG_SUCCESS
    status == android.content.pm.PackageInstaller.STATUS_PENDING_USER_ACTION -> BackgroundResultAction.ABANDON_AND_FAIL
    wasAbandoned -> BackgroundResultAction.IGNORE
    else -> BackgroundResultAction.FAIL
}

/** The urgency a background session carries in its status broadcast; null when missing or unknown. */
internal fun urgencyFromExtra(value: String?): UpdateUrgency? =
    value?.let { name -> UpdateUrgency.entries.firstOrNull { it.name == name } }

/** The version code a session carries; -1 (missing) is null. */
internal fun versionCodeFromExtra(value: Long): Long? = value.takeIf { it >= 0 }

/** Null = go on. [ignoreWindow] is the debug trigger only. */
internal fun backgroundPreCheck(
    activityStarted: Boolean,
    selfInstallInFlight: Boolean,
    inWindow: Boolean,
    ignoreWindow: Boolean,
    windowHandled: Boolean = false,
): BackgroundSkip? = when {
    activityStarted -> BackgroundSkip.ACTIVITY_STARTED
    selfInstallInFlight -> BackgroundSkip.INSTALL_IN_FLIGHT
    ignoreWindow -> null
    !inWindow -> BackgroundSkip.OUTSIDE_WINDOW
    windowHandled -> BackgroundSkip.WINDOW_HANDLED
    else -> null
}
