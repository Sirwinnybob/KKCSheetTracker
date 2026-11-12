package com.kkc.sheettracker.update

import org.json.JSONObject

enum class UpdateUrgency { GENERAL, EMERGENCY }

/**
 * One `stable` entry of the update feed's `manifest.json`, as written by `tools\publish_app_update.ps1`.
 * [minRequiredVersionCode] is 0 for entries without the publisher's `update` marker (legacy entries).
 */
internal data class FeedEntry(
    val packageName: String,
    val versionCode: Long,
    val minRequiredVersionCode: Long,
    val sha256: String,
    val apkFile: String,
)

private const val STABLE_CHANNEL = "stable"
private const val UPDATE_MARKER = "update"

/**
 * Parses the feed manifest into `stable` entries keyed by package name. The file arrives via
 * Syncthing, so it may be empty, partially written or BOM-prefixed; an unreadable file yields an
 * empty map. One malformed app entry is skipped on its own; the other entries still count.
 */
internal fun parseFeedManifest(text: String): Map<String, FeedEntry> {
    val apps = try {
        JSONObject(text.removePrefix("\uFEFF").trim()).getJSONArray("apps")
    } catch (_: Exception) {
        return emptyMap()
    }
    val entries = LinkedHashMap<String, FeedEntry>()
    for (i in 0 until apps.length()) {
        try {
            val app = apps.getJSONObject(i)
            if (app.getString("rolloutChannel") != STABLE_CHANNEL) continue
            val entry = FeedEntry(
                packageName = app.getString("packageName"),
                versionCode = app.getLong("versionCode"),
                // Only entries with the publisher's `update` marker carry a meaningful floor; legacy
                // entries wrote minRequiredVersionCode == versionCode and must classify General.
                minRequiredVersionCode = if (app.has(UPDATE_MARKER)) app.getLong("minRequiredVersionCode") else 0L,
                sha256 = app.getString("sha256"),
                apkFile = app.getString("apkFile"),
            )
            entries[entry.packageName] = entry
        } catch (_: Exception) {
            // Skip only this entry.
        }
    }
    return entries
}

/**
 * Null when the APK is not newer than the installed build. EMERGENCY when the installed build is
 * below the manifest's `minRequiredVersionCode`; otherwise (including no manifest entry) GENERAL.
 *
 * The floor is per package, not per APK: when [entry]'s `versionCode` differs from [apkVersionCode]
 * (e.g. the manifest synced ahead of or behind the APK file), the entry's `minRequiredVersionCode`
 * still drives urgency. A tablet below the package's floor must catch up with whatever newer APK it has.
 */
internal fun classifyUpdate(installedVersionCode: Long, apkVersionCode: Long, entry: FeedEntry?): UpdateUrgency? {
    if (apkVersionCode <= installedVersionCode) return null
    if (entry != null && installedVersionCode < entry.minRequiredVersionCode) return UpdateUrgency.EMERGENCY
    return UpdateUrgency.GENERAL
}

internal enum class ApkVerdict { OK, UNVERIFIED, CORRUPT }

/**
 * OK when the APK matches the manifest entry's version and hash; UNVERIFIED when there is no entry
 * or the versions differ (the hash is not computed); CORRUPT when versions match but hashes differ.
 */
internal fun verifyApk(apkSha256: () -> String, apkVersionCode: Long, entry: FeedEntry?): ApkVerdict {
    if (entry == null || entry.versionCode != apkVersionCode) return ApkVerdict.UNVERIFIED
    return if (apkSha256().equals(entry.sha256, ignoreCase = true)) ApkVerdict.OK else ApkVerdict.CORRUPT
}
