package com.kkc.sheettracker.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import com.kkc.sheettracker.logging.AppLog
import java.io.File

/** Result of [commitSilentInstall]. */
internal sealed class CommitOutcome {
    /** A new session was committed; its result arrives at [PackageInstallReceiver]. */
    data class Committed(val sessionId: Int) : CommitOutcome()
    /** Unattended only: a session this process committed for the package is still pending; wait for it. */
    data class AlreadyPending(val sessionId: Int) : CommitOutcome()
    data class Failed(val message: String) : CommitOutcome()
}

private const val TAG = "UpdateManager"

/**
 * The Context-only core of an install, shared by [UpdateManager] and [BackgroundSelfUpdateWorker].
 * Blocking: call off the main thread. Checks for an unfinished session of the package, copies the APK
 * into the cache, re-checks the copy's SHA-256 against the feed manifest, and commits a
 * `USER_ACTION_NOT_REQUIRED` session whose status goes to [PackageInstallReceiver] ([background] is
 * carried as [PackageInstallReceiver.EXTRA_BACKGROUND]). [onSessionCreated] gets the session id as soon
 * as it exists (also for [CommitOutcome.AlreadyPending]).
 */
internal fun commitSilentInstall(
    context: Context,
    feed: SelfUpdateFeed,
    apkFile: File,
    targetPackage: String?,
    interactive: Boolean,
    background: Boolean,
    onSessionCreated: (Int) -> Unit,
    /** Carried in the status broadcast so a background failure is logged with its urgency. */
    urgency: UpdateUrgency? = null,
): CommitOutcome {
    val packageInstaller = context.packageManager.packageInstaller
    // An activity recreated mid-install may try the same package again: never run two sessions for it.
    if (targetPackage != null) {
        val existing = try {
            packageInstaller.mySessions.map { ExistingSession(it.sessionId, it.appPackageName, it.isActive) }
        } catch (e: Exception) {
            AppLog.w(TAG, "Could not list install sessions: ${e.message}")
            emptyList()
        }
        val conflict = sessionConflictFor(
            targetPackage, existing,
            interactive = interactive,
            committedByThisProcess = InstallSessions.committedIds(),
        )
        when (conflict) {
            is SessionConflict.InProgress -> {
                // Unattended only: wait for the session this process committed instead of starting a second one.
                AppLog.w(TAG, "Install of $targetPackage already pending in own session ${conflict.sessionId}; waiting for it")
                onSessionCreated(conflict.sessionId)
                return CommitOutcome.AlreadyPending(conflict.sessionId)
            }
            is SessionConflict.Stale -> conflict.sessionIds.forEach { id ->
                try {
                    packageInstaller.abandonSession(id)
                    AppLog.w(TAG, "Abandoned leftover install session $id for $targetPackage")
                } catch (e: Exception) {
                    AppLog.w(TAG, "Failed to abandon leftover session $id: ${e.message}")
                }
            }
            SessionConflict.None -> Unit
        }
    }
    val cacheDir = context.cacheDir
    // Named per source file (not a fixed "update.apk") so that installing two APKs back
    // to back — e.g. Update All installing Hours Tracker then Sheet Tracker — can't have
    // the second copy clobber the first's cached file before its async install intent
    // has read it.
    val updateApk = File(cacheDir, "update_${apkFile.name}")
    return try {
        AppLog.d(TAG, "Preparing update APK: ${apkFile.absolutePath}")
        if (updateApk.exists()) {
            updateApk.delete()
        }
        apkFile.copyTo(updateApk, overwrite = true)
        AppLog.d(TAG, "Copied update APK to cache: ${updateApk.absolutePath} (size: ${updateApk.length()})")

        val detectedPackage = targetPackage
            ?: feed.apkInfo(updateApk)?.packageName
            ?: context.packageName

        // Verify the bytes that are actually installed (the cache copy), not only the feed file.
        val copyVersion = feed.apkInfo(updateApk)?.versionCode
        val entry = feed.readManifest(apkFile.parentFile)[detectedPackage]
        if (copyVersion != null &&
            verifyApk({ feed.computeSha256(updateApk) }, copyVersion, entry) == ApkVerdict.CORRUPT
        ) {
            AppLog.w(TAG, "Refusing ${apkFile.name}: cached copy SHA-256 does not match the manifest")
            updateApk.delete()
            throw java.io.IOException("APK copy does not match the manifest SHA-256")
        }

        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
        }

        val sessionId = packageInstaller.createSession(params)
        onSessionCreated(sessionId)
        var committed = false
        val session = packageInstaller.openSession(sessionId)
        try {
            updateApk.inputStream().use { input ->
                session.openWrite("package", 0, updateApk.length()).use { output ->
                    input.copyTo(output)
                    session.fsync(output)
                }
            }

            val broadcastIntent = Intent(context, PackageInstallReceiver::class.java).apply {
                action = PackageInstallReceiver.ACTION_INSTALL_STATUS
                putExtra(PackageInstaller.EXTRA_SESSION_ID, sessionId)
                putExtra(PackageInstallReceiver.EXTRA_TARGET_PACKAGE_NAME, detectedPackage)
                putExtra(PackageInstallReceiver.EXTRA_BACKGROUND, background)
                putExtra(PackageInstallReceiver.EXTRA_VERSION_CODE, copyVersion ?: -1L)
                urgency?.let { putExtra(PackageInstallReceiver.EXTRA_URGENCY, it.name) }
            }
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val pendingIntent = PendingIntent.getBroadcast(context, sessionId, broadcastIntent, flags)

            session.commit(pendingIntent.intentSender)
            committed = true
            InstallSessions.noteCommitted(sessionId)
            AppLog.d(TAG, "Committed PackageInstaller session $sessionId for $detectedPackage")
        } finally {
            session.close()
            if (!committed) {
                try {
                    packageInstaller.abandonSession(sessionId)
                } catch (e: Exception) {
                    AppLog.w(TAG, "Failed to abandon session $sessionId: ${e.message}")
                }
            }
        }
        CommitOutcome.Committed(sessionId)
    } catch (e: Exception) {
        AppLog.e(TAG, "Install failed", e)
        CommitOutcome.Failed(e.message ?: e.javaClass.simpleName)
    }
}
