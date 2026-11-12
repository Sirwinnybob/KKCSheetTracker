package com.kkc.sheettracker.navigation

import android.os.Bundle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import com.kkc.sheettracker.logging.AppLog
import com.kkc.sheettracker.ui.components.NavDestination
import com.kkc.sheettracker.update.ResumeRequests
import com.kkc.sheettracker.update.ResumeSnapshot

private const val RESUME_TAG = "KKC_RESUME"

/** Reads a nav argument of any type (Int/Boolean args are not readable through getString). */
internal fun Bundle.routeArgumentAsString(name: String): String? =
    @Suppress("DEPRECATION") get(name)?.toString()

/**
 * The tab to restore for [snapshot], or null to skip the replay. HOURS is never a target (it
 * relaunches Hours Tracker; see [ExternalNavRequests.parse]). SEARCH and SETTINGS are not in the
 * bottom bar, so only the other tabs must be among [visible].
 */
internal fun resolveResumeTab(snapshot: ResumeSnapshot, visible: List<NavDestination>): TopLevelTab? {
    val tab = TopLevelTab.entries.firstOrNull { it.route == snapshot.tab } ?: return null
    if (tab == TopLevelTab.HOURS) return null
    if (tab == TopLevelTab.SEARCH || tab == TopLevelTab.SETTINGS) return tab
    return tab.takeIf { TopLevelTab.toDestination(it) in visible }
}

/**
 * Consumes [ResumeRequests] in a nav host after a self-update relaunch. [replay] selects the tab
 * and, for Jobs, navigates to the saved route; it must never throw (the host wraps its navigate
 * calls in runCatching and falls back to the tab root). The route is meaningful only for Jobs.
 */
@Composable
internal fun ResumeReplayEffect(
    visibleDestinations: List<NavDestination>,
    replay: suspend (tab: TopLevelTab, route: String) -> Unit
) {
    val pending by ResumeRequests.pending.collectAsState()
    val latestVisible by rememberUpdatedState(visibleDestinations)
    val latestReplay by rememberUpdatedState(replay)
    LaunchedEffect(pending) {
        if (pending == null) return@LaunchedEffect
        val snapshot = ResumeRequests.take() ?: return@LaunchedEffect
        val tab = resolveResumeTab(snapshot, latestVisible)
        if (tab == null) {
            AppLog.d(RESUME_TAG, "resume_skipped tab=${snapshot.tab}")
            return@LaunchedEffect
        }
        AppLog.d(RESUME_TAG, "resume tab=${tab.route} route=${snapshot.route}")
        latestReplay(tab, snapshot.route)
    }
}
