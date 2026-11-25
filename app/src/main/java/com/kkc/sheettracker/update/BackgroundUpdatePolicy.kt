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
}

/** Null = go on. [ignoreWindow] is the debug trigger only. */
internal fun backgroundPreCheck(
    activityStarted: Boolean,
    selfInstallInFlight: Boolean,
    inWindow: Boolean,
    ignoreWindow: Boolean,
): BackgroundSkip? = when {
    activityStarted -> BackgroundSkip.ACTIVITY_STARTED
    selfInstallInFlight -> BackgroundSkip.INSTALL_IN_FLIGHT
    !inWindow && !ignoreWindow -> BackgroundSkip.OUTSIDE_WINDOW
    else -> null
}
