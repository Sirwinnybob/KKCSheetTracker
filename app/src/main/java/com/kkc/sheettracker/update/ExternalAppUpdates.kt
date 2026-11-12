package com.kkc.sheettracker.update

internal fun hasPendingUpdateNotification(
    hasSelfUpdate: Boolean,
    externalOffers: List<ExternalAppUpdate>
): Boolean = hasSelfUpdate || externalOffers.any { it.isInstalled }

/**
 * Scan results split into [updates] for apps already on the tablet and [available] companion apps
 * that aren't installed. Only [updates] count as pending (notification dot, chips, Update All).
 */
internal data class ExternalOffers(
    val updates: List<ExternalAppUpdate>,
    val available: List<ExternalAppUpdate>,
)

internal fun splitExternalOffers(offers: List<ExternalAppUpdate>): ExternalOffers {
    val (updates, available) = offers.partition { it.isInstalled }
    return ExternalOffers(updates, available)
}

/**
 * A version of -1 means absent; null means the installed version could not be determined.
 * [feedEntryFor] gives the feed manifest entry for a package (null: no manifest, unverified, General).
 * A candidate whose SHA-256 contradicts its entry is dropped; [sha256Of] is called only for a
 * candidate whose version matches the entry. Without a [sha256Of] the hash reads as "" (fail closed:
 * a candidate whose version matches its entry is treated as corrupt and dropped, never thrown on).
 */
internal fun findExternalAppUpdates(
    apps: List<ExternalApp>,
    installedVersionFor: (String) -> Long?,
    apkInfosFor: (String) -> List<ApkInfo>,
    installedVersionNameFor: (String) -> String? = { null },
    feedEntryFor: (String) -> FeedEntry? = { null },
    sha256Of: (java.io.File) -> String = { "" },
): List<ExternalAppUpdate> = apps.mapNotNull { app ->
    val installedVersion = installedVersionFor(app.packageName) ?: return@mapNotNull null
    val entry = feedEntryFor(app.packageName)
    val newest = apkInfosFor(app.packageName)
        .filter { it.packageName == app.packageName && it.versionCode > installedVersion }
        .filter { verifyApk({ sha256Of(it.file) }, it.versionCode, entry) != ApkVerdict.CORRUPT }
        .maxWithOrNull(compareBy<ApkInfo> { it.versionCode }.thenBy { it.file.lastModified() })
        ?: return@mapNotNull null
    val isInstalled = installedVersion != -1L
    ExternalAppUpdate(
        app.packageName, app.appName, newest.file, newest.versionCode, newest.versionName,
        isInstalled = isInstalled,
        installedVersionName = if (isInstalled) installedVersionNameFor(app.packageName) else null,
        urgency = if (isInstalled) {
            classifyUpdate(installedVersion, newest.versionCode, entry) ?: UpdateUrgency.GENERAL
        } else {
            UpdateUrgency.GENERAL
        },
    )
}
