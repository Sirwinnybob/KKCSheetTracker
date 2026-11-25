package com.kkc.sheettracker.update

import android.content.Context
import com.kkc.sheettracker.navigation.viewerRouteSegment
import org.json.JSONObject
import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate

/**
 * Where the user was (top-level tab plus concrete route) when a self-update killed the app. [reopen]
 * false (a background install) means the app is not relaunched after the update; the place is still
 * restored when the user next opens it.
 */
data class ResumeSnapshot(val fromVersionCode: Long, val tab: String, val route: String, val reopen: Boolean = true)

/**
 * The one version rule for a resume snapshot: it applies only when the installed build is newer than
 * the build that wrote it. Shared by [ResumeStore.consume] and [shouldRelaunchAfterUpdate].
 */
fun resumeAppliesAfterUpdate(snapshot: ResumeSnapshot, installedVersionCode: Long): Boolean =
    installedVersionCode > snapshot.fromVersionCode

/**
 * The snapshot to replay when the app opens. A launch that already names a destination (a tap on Hours
 * Tracker's copy of the navbar) wins: a resume file left by a background install can be hours old.
 */
fun resumeToReplay(snapshot: ResumeSnapshot?, launchedForNavDestination: Boolean): ResumeSnapshot? =
    snapshot.takeIf { !launchedForNavDestination }

/**
 * Persists a [ResumeSnapshot] across a self-update. The file never expires; staleness is prevented
 * only by [consume], which always deletes the file and returns the snapshot only when the installed
 * version is newer than the one that wrote it.
 */
class ResumeStore(private val file: File) {

    fun write(s: ResumeSnapshot) {
        val json = JSONObject()
            .put(KEY_FROM, s.fromVersionCode)
            .put(KEY_TAB, s.tab)
            .put(KEY_ROUTE, s.route)
            .put(KEY_REOPEN, s.reopen)
        file.absoluteFile.parentFile?.mkdirs()
        val tmp = File(file.absoluteFile.parentFile, file.name + ".tmp")
        val source = tmp.toPath()
        val target = file.toPath()
        try {
            tmp.writeText(json.toString())
            try {
                Files.move(source, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(source, target, StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            // Gone after a successful move; after a failed one, do not leave it behind.
            tmp.delete()
        }
    }

    fun consume(installedVersionCode: Long): ResumeSnapshot? {
        val snapshot = peek()
        file.delete()
        return snapshot?.takeIf { resumeAppliesAfterUpdate(it, installedVersionCode) }
    }

    /** Reads the snapshot without deleting the file; null when missing or unreadable. */
    fun peek(): ResumeSnapshot? {
        if (!file.exists()) return null
        return try {
            val json = JSONObject(file.readText())
            // Files written before `reopen` existed always relaunched.
            ResumeSnapshot(json.getLong(KEY_FROM), json.getString(KEY_TAB), json.getString(KEY_ROUTE), json.optBoolean(KEY_REOPEN, true))
        } catch (_: Exception) {
            null
        }
    }

    fun hasPending(): Boolean = file.exists()

    fun clear() {
        file.delete()
    }

    companion object {
        private const val FILE_NAME = "resume.json"
        private const val KEY_FROM = "fromVersionCode"
        private const val KEY_TAB = "tab"
        private const val KEY_ROUTE = "route"
        private const val KEY_REOPEN = "reopen"

        fun forContext(context: Context): ResumeStore = ResumeStore(File(context.filesDir, FILE_NAME))
    }
}

/**
 * Process-wide: a Sheet Tracker self install has written `resume.json` and is under way, so the process
 * is about to be replaced. An activity recreated in that window must not consume (delete) the file.
 * Raised with the resume file, cleared when the self install fails; the process dying ends it.
 */
object SelfInstallInFlight {
    @Volatile
    var active: Boolean = false
        private set

    fun markStarted() {
        active = true
    }

    fun clear() {
        active = false
    }
}

/**
 * Live "where am I" updated by the nav host; read by the pre-install step to build the snapshot.
 * A screen can also report arguments that changed while it was open (the sheet viewer's current page),
 * so the snapshot reopens it where the user is rather than where it was opened.
 */
object ResumeContext {
    private class Location(val tab: String, val route: String, val pattern: String?, val args: Map<String, String?>)

    /** Arguments a screen reports for [pattern]; they apply only while every [identity] value matches. */
    private class LiveArgs(val pattern: String, val identity: Map<String, String>, val overrides: Map<String, String>)

    @Volatile private var location = Location("dashboard", "dashboard", null, emptyMap())
    @Volatile private var live: LiveArgs? = null

    /** [pattern] and [args] (the entry's route arguments) let the snapshot rebuild the route with live values. */
    fun update(tab: String, route: String, pattern: String? = null, args: Map<String, String?> = emptyMap()) {
        location = Location(tab, route, pattern, args)
    }

    /**
     * Reported by the open screen whenever [overrides] change. Kept across [update] so a report made
     * before the host records the entry is not lost; [identity] stops it applying to another document.
     */
    fun reportLiveArgs(pattern: String, identity: Map<String, String>, overrides: Map<String, String>) {
        live = LiveArgs(pattern, identity, overrides)
    }

    fun snapshot(fromVersionCode: Long): ResumeSnapshot {
        val at = location
        val reported = live
        val route = if (at.pattern != null && reported != null && reported.pattern == at.pattern &&
            reported.identity.all { (name, value) -> at.args[name] == value }
        ) {
            fillRoute(at.pattern) { name -> reported.overrides[name] ?: at.args[name] } ?: at.route
        } else at.route
        return ResumeSnapshot(fromVersionCode, at.tab, route)
    }
}

private val PLACEHOLDER = Regex("\\{([^}]+)\\}")

/**
 * Turns a nav route pattern such as `viewer/{folderName}/{page}?mix={mix}` into a concrete route.
 * Path placeholders must resolve (otherwise null); query parts whose argument is null are dropped.
 * Values are URL-encoded the same way the app's own route builders do.
 */
fun fillRoute(pattern: String, argLookup: (String) -> String?): String? {
    val path = pattern.substringBefore('?')
    val query = if (pattern.contains('?')) pattern.substringAfter('?') else null

    var unresolved = false
    val filledPath = PLACEHOLDER.replace(path) { match ->
        val value = argLookup(match.groupValues[1])
        if (value == null) {
            unresolved = true
            ""
        } else {
            viewerRouteSegment(value)
        }
    }
    if (unresolved) return null
    if (query == null) return filledPath

    val keptQuery = query.split('&').mapNotNull { part ->
        val match = PLACEHOLDER.find(part) ?: return@mapNotNull part
        val value = argLookup(match.groupValues[1]) ?: return@mapNotNull null
        PLACEHOLDER.replace(part) { viewerRouteSegment(value) }
    }
    return if (keptQuery.isEmpty()) filledPath else filledPath + "?" + keptQuery.joinToString("&")
}

/**
 * Process-wide, single-consumer holder for a snapshot to replay after the post-update relaunch.
 * Mirrors [com.kkc.sheettracker.navigation.ExternalNavRequests]: a StateFlow so a snapshot posted
 * from MainActivity.onCreate is still there when the nav host composes.
 */
object ResumeRequests {
    private val _pending = MutableStateFlow<ResumeSnapshot?>(null)
    val pending: StateFlow<ResumeSnapshot?> = _pending.asStateFlow()

    fun post(s: ResumeSnapshot) {
        _pending.value = s
    }

    fun take(): ResumeSnapshot? = _pending.getAndUpdate { null }
}
