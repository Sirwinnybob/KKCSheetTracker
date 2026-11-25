package com.kkc.sheettracker.update

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.util.Log
import com.kkc.sheettracker.logging.AppLog
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/** Newest valid self-update APK (or null), its urgency, and the self APKs whose SHA-256 contradicts the manifest. */
internal data class SelfUpdateCandidate(val apk: File?, val urgency: UpdateUrgency?, val corrupt: Set<File>)

/**
 * The update feed as seen from a plain [Context]: folder lookup, manifest, APK parsing and hashing.
 * Shared by [UpdateManager] (activity) and [BackgroundSelfUpdateWorker] (no activity). No UI.
 */
internal class SelfUpdateFeed(context: Context) {
    private val appContext = context.applicationContext
    private val packageManager: PackageManager = appContext.packageManager
    val selfPackageName: String = appContext.packageName

    private val apkInfoCache = ConcurrentHashMap<ApkArchiveFingerprint, ApkInfo>()
    private val sha256Cache = ConcurrentHashMap<ApkArchiveFingerprint, String>()

    val isDebugBuild: Boolean
        get() = (appContext.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0

    /**
     * Package-specific canonical feed, with a legacy fallback during tablet migration. With
     * [cleanUpCustomPath], a saved custom path that no longer exists is forgotten.
     */
    fun updateDirectory(packageName: String, debug: Boolean, cleanUpCustomPath: Boolean): File? {
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val customPath = prefs.getString(PREF_CUSTOM_UPDATE_PATH, null)
        val directory = UpdateDirectories.find(Environment.getExternalStorageDirectory(), packageName, debug, customPath)
        if (cleanUpCustomPath && customPath != null && !File(customPath).isDirectory) {
            prefs.edit().remove(PREF_CUSTOM_UPDATE_PATH).apply()
        }
        return directory
    }

    /** The feed manifest beside [packageDir] (only when its parent is the `apps` folder); empty when missing/unreadable. */
    fun readManifest(packageDir: File?): Map<String, FeedEntry> {
        val appsDir = packageDir?.parentFile?.takeIf { it.name == FEED_APPS_DIR } ?: return emptyMap()
        return try {
            val file = File(appsDir, FEED_MANIFEST_FILE)
            if (file.isFile) parseFeedManifest(file.readText()) else emptyMap()
        } catch (e: Exception) {
            AppLog.w(TAG, "Could not read feed manifest: ${e.message}")
            emptyMap()
        }
    }

    /** Lowercase hex SHA-256, cached per file fingerprint. An unreadable file yields "" (mismatch, so CORRUPT). */
    fun sha256Of(file: File): String {
        val fingerprint = ApkArchiveFingerprint.from(file)
        sha256Cache[fingerprint]?.let { return it }
        val hex = computeSha256(file)
        if (hex.isNotEmpty()) sha256Cache[fingerprint] = hex
        return hex
    }

    /** Uncached lowercase hex SHA-256; "" when the file cannot be read (a mismatch, so CORRUPT). */
    fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        try {
            file.inputStream().use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    digest.update(buffer, 0, read)
                }
            }
        } catch (e: Exception) {
            AppLog.w(TAG, "Could not hash ${file.name}: ${e.message}")
            return ""
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun apkInfo(apkFile: File): ApkInfo? {
        val fingerprint = ApkArchiveFingerprint.from(apkFile)
        apkInfoCache[fingerprint]?.let { return it }
        return try {
            val pInfo = packageManager.getPackageArchiveInfo(apkFile.absolutePath, 0)
            if (pInfo != null) {
                val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pInfo.longVersionCode
                else {
                    @Suppress("DEPRECATION")
                    pInfo.versionCode.toLong()
                }
                ApkInfo(
                    file = apkFile,
                    packageName = pInfo.packageName,
                    versionCode = code,
                    versionName = pInfo.versionName ?: ""
                ).also { apkInfoCache[fingerprint] = it }
            } else null
        } catch (e: Exception) {
            Log.e(TAG, "Error reading APK info for ${apkFile.name}", e)
            null
        }
    }

    fun selfApkInfo(apkFile: File): ApkInfo? = apkInfo(apkFile)?.takeIf { it.packageName == selfPackageName }

    /** Installed version code; -1 when not installed, null when it could not be read. */
    fun installedVersionCode(packageName: String): Long? = try {
        val pInfo = packageManager.getPackageInfo(packageName, 0)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pInfo.longVersionCode
        else {
            @Suppress("DEPRECATION")
            pInfo.versionCode.toLong()
        }
    } catch (e: PackageManager.NameNotFoundException) {
        -1L
    } catch (e: Exception) {
        Log.e(TAG, "Error checking if package $packageName is installed", e)
        null
    }

    fun installedVersionName(packageName: String): String? = try {
        packageManager.getPackageInfo(packageName, 0).versionName
    } catch (e: Exception) {
        null
    }

    /** This app's version code, -1 when it cannot be read. */
    fun currentVersionCode(): Long = installedVersionCode(selfPackageName)?.takeIf { it >= 0 } ?: -1L

    /**
     * The newest valid self-update APK in [updateDir] (or null) with its urgency. APKs whose SHA-256
     * contradicts the feed manifest are skipped and reported. No state writes.
     */
    fun newestCandidate(updateDir: File): SelfUpdateCandidate {
        if (!updateDir.exists() || !updateDir.isDirectory) return SelfUpdateCandidate(null, null, emptySet())
        val apkFiles = UpdateDirectories.apks(updateDir)
        if (apkFiles.isNullOrEmpty()) return SelfUpdateCandidate(null, null, emptySet())

        val entry = readManifest(updateDir)[selfPackageName]
        val currentVersionCode = currentVersionCode()
        val corrupt = mutableSetOf<File>()
        var newestApk: File? = null
        var newestVersionCode = -1L
        for (apk in apkFiles) {
            val apkVersion = selfApkInfo(apk)?.versionCode ?: -1L
            if (apkVersion <= currentVersionCode) continue
            if (verifyApk({ sha256Of(apk) }, apkVersion, entry) == ApkVerdict.CORRUPT) {
                AppLog.w(TAG, "Skipping ${apk.name}: SHA-256 does not match manifest")
                corrupt += apk
                continue
            }
            if (apkVersion > newestVersionCode ||
                (apkVersion == newestVersionCode &&
                    (newestApk == null || apk.lastModified() > newestApk.lastModified()))
            ) {
                newestVersionCode = apkVersion
                newestApk = apk
            }
        }
        val urgency = newestApk?.let { classifyUpdate(currentVersionCode, newestVersionCode, entry) }
        return SelfUpdateCandidate(newestApk, urgency, corrupt)
    }

    companion object {
        private const val TAG = "UpdateManager"
        const val PREFS_NAME = "UpdateManagerPrefs"
        const val PREF_CUSTOM_UPDATE_PATH = "custom_update_path"
        const val FEED_MANIFEST_FILE = "manifest.json"
        const val FEED_APPS_DIR = "apps"
    }
}
