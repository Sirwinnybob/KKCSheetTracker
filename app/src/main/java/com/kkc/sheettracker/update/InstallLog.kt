package com.kkc.sheettracker.update

import com.kkc.sheettracker.logging.AppLog
import org.json.JSONObject
import java.io.File

private const val INSTALL_LOG_TAG = "KKC_INSTALL_LOG"
private const val INSTALL_LOG_FILE = "install-log.ndjson"
private val installLogLock = Any()

/**
 * One NDJSON line for the per-tablet install log. Keeps the existing keys (`timestamp`,
 * `packageName`, `result`, `error`) and adds `versionCode` and `urgency`; null fields are omitted.
 */
internal fun formatInstallLogLine(
    timestampIso: String,
    packageName: String,
    result: String,
    versionCode: Long?,
    urgency: UpdateUrgency?,
    error: String?,
): String {
    val json = JSONObject()
    json.put("timestamp", timestampIso)
    json.put("packageName", packageName)
    json.put("result", result)
    if (versionCode != null) json.put("versionCode", versionCode)
    if (urgency != null) json.put("urgency", urgency.name)
    if (error != null) json.put("error", error)
    return json.toString()
}

/**
 * Appends [line] to `<appsFeedDir's parent>/<tabletId>/install-log.ndjson`. Best effort: the feed
 * folder syncs over Syncthing and may be unavailable, so any failure is logged and swallowed.
 */
internal fun appendInstallLog(appsFeedDir: File?, tabletId: String?, line: String) {
    if (appsFeedDir == null || tabletId.isNullOrBlank()) return
    try {
        val parent = appsFeedDir.parentFile ?: return
        val tabletDir = File(parent, tabletId)
        synchronized(installLogLock) {
            tabletDir.mkdirs()
            File(tabletDir, INSTALL_LOG_FILE).appendText(line + "\n")
        }
    } catch (t: Throwable) {
        AppLog.w(INSTALL_LOG_TAG, "could not append install log: ${t.message}")
    }
}
