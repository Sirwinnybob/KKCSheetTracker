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

private const val FOLDER_ARG = "{folderName}"

/**
 * The decoded `folderName` argument of the concrete [route], found by matching its path segments
 * against the host's route [patterns] (placeholders match any segment; the pattern with the most
 * literal segments wins). Null when no pattern with a `{folderName}` matches.
 */
internal fun resumeJobFolder(route: String, patterns: Iterable<String>): String? {
    val segments = route.substringBefore('?').split('/')
    var best: Pair<Int, String>? = null
    for (pattern in patterns) {
        val parts = pattern.substringBefore('?').split('/')
        val folderIndex = parts.indexOf(FOLDER_ARG)
        if (folderIndex < 0 || parts.size != segments.size) continue
        var literals = 0
        val matches = parts.indices.all { i ->
            val part = parts[i]
            if (part.startsWith('{') && part.endsWith('}')) segments[i].isNotEmpty()
            else (part == segments[i]).also { if (it) literals++ }
        }
        if (matches && (best == null || literals > best.first)) best = literals to segments[folderIndex]
    }
    return best?.second?.let { runCatching { java.net.URLDecoder.decode(it, "UTF-8") }.getOrNull() }
}

/**
 * Spec: a replay to a job that no longer exists falls back to the tab root. True when [route] names
 * no job folder, or when [folderExists] confirms it.
 */
internal fun shouldReplayJobsRoute(route: String, patterns: Iterable<String>, folderExists: (String) -> Boolean): Boolean {
    val folder = resumeJobFolder(route, patterns) ?: return true
    return folderExists(folder)
}

/** Every route pattern in [graph], nested graphs included. */
internal fun routePatterns(graph: androidx.navigation.NavGraph): List<String> =
    graph.flatMap { node ->
        if (node is androidx.navigation.NavGraph) routePatterns(node) else listOfNotNull(node.route)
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
