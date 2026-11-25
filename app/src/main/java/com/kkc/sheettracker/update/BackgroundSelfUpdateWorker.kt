package com.kkc.sheettracker.update

import android.content.Context
import android.os.Build
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.kkc.sheettracker.BuildConfig
import com.kkc.sheettracker.logging.AppLog
import com.kkc.sheettracker.perf.CpuSpikeMonitor
import java.io.File
import java.time.Instant
import java.time.ZonedDateTime

/**
 * Installs a pending Sheet Tracker update during an update window while Sheet Tracker is not on screen
 * (behind another app, screen off, or process dead). Sheet Tracker only, never companion apps. Never
 * starts an activity: the resume file says `reopen = false`, and a session that would need the user's
 * confirmation is abandoned by [PackageInstallReceiver]. Any skip or failure waits for the next window
 * (no WorkManager retries).
 */
class BackgroundSelfUpdateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        // Below Android 12 there is no USER_ACTION_NOT_REQUIRED: a background install could only fail.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            AppLog.d(TAG, "Background update skipped: needs Android 12+")
            return Result.success()
        }
        // The process-wide guard keeps this run and any in-app install run (auto or Update All) apart.
        if (!processInstallGuard.tryStart()) {
            AppLog.d(TAG, "Background update skipped: another install run is active")
            return Result.success()
        }
        try {
            run(ignoreWindow = inputData.getBoolean(KEY_IGNORE_WINDOW, false))
        } catch (t: Throwable) {
            AppLog.e(TAG, "Background update failed", t)
        } finally {
            CpuSpikeMonitor.endBackgroundWork()
            processInstallGuard.finish()
        }
        // A successful install replaces the process mid-run, so WorkManager runs this job once more on the
        // next start; that run finds nothing newer and ends.
        return Result.success()
    }

    private fun run(ignoreWindow: Boolean) {
        val context = applicationContext
        backgroundPreCheck(
            activityStarted = AppForeground.activityStarted,
            selfInstallInFlight = SelfInstallInFlight.active,
            inWindow = isInUpdateWindow(ZonedDateTime.now()),
            ignoreWindow = ignoreWindow,
            windowHandled = UpdateWindowScheduler.isCurrentWindowHandled(context),
        )?.let { skip ->
            AppLog.d(TAG, "Background update skipped: $skip")
            return
        }
        // The APK copy + hash below is real CPU; label it so spike reports don't read as foreground UI work.
        CpuSpikeMonitor.noteBackgroundWork("background-self-update")
        val feed = SelfUpdateFeed(context)
        val updateDir = feed.updateDirectory(feed.selfPackageName, feed.isDebugBuild, cleanUpCustomPath = false)
        if (updateDir == null) {
            AppLog.w(TAG, "Background update: update folder not found")
            return
        }
        val candidate = feed.newestCandidate(updateDir)
        val apk = candidate.apk
        if (apk == null) {
            AppLog.d(TAG, "Background update: nothing newer")
            // Feed read: later process starts in this window need not re-arm it.
            UpdateWindowScheduler.markCurrentWindowHandled(context)
            return
        }
        val versionCode = feed.selfApkInfo(apk)?.versionCode
        val urgency = candidate.urgency ?: UpdateUrgency.GENERAL
        val log = InstallLogWriter(context, updateDir)
        if (!context.packageManager.canRequestPackageInstalls()) {
            AppLog.w(TAG, "Background update skipped: install-unknown-apps permission not granted")
            return
        }
        // Hooks exist only if the process was alive; a fresh process has nothing unsaved.
        val flushFailed = PreInstallFlush.runAll()
        if (flushFailed.isNotEmpty()) {
            AppLog.w(TAG, "Background update postponed: flush failed for $flushFailed")
            log.write(feed.selfPackageName, "postponed", versionCode, urgency, "flush failed: ${flushFailed.joinToString()}")
            return
        }
        // The scan and flush may have taken a while: never start the install after the window closed.
        if (!ignoreWindow && currentUpdateWindowEnd(ZonedDateTime.now()) == null) {
            AppLog.d(TAG, "Background update skipped: window closed during preparation")
            return
        }
        if (AppForeground.activityStarted || SelfInstallInFlight.active) {
            AppLog.d(TAG, "Background update skipped: app opened or a self install started meanwhile")
            return
        }
        // Marked before the commit, which replaces this process: the restart must not re-arm this window, and a
        // failed attempt also waits for the next window.
        UpdateWindowScheduler.markCurrentWindowHandled(context)
        SelfInstallInFlight.markStarted()
        val resume = ResumeStore.forContext(context)
        try {
            resume.write(ResumeContext.snapshot(BuildConfig.VERSION_CODE.toLong()).copy(reopen = false))
        } catch (e: Exception) {
            AppLog.w(TAG, "Could not write resume file; installing anyway: ${e.message}")
        }
        AppLog.d(TAG, "Background update: installing ${apk.name} ($urgency)")
        val outcome = commitSilentInstall(
            context, feed, apk, feed.selfPackageName,
            interactive = false, background = true, onSessionCreated = {}, urgency = urgency,
        )
        if (outcome is CommitOutcome.Failed) {
            SelfInstallInFlight.clear()
            resume.clear()
            log.write(feed.selfPackageName, "failed", versionCode, urgency, outcome.message)
        }
        // Success replaces this process; nothing after the commit is guaranteed to run.
    }

    /** Same install-log location as [UpdateManager]: `<apps parent>/<tabletId>/install-log.ndjson`. */
    private class InstallLogWriter(private val context: Context, updateDir: File?) {
        private val appsDir = updateDir?.parentFile?.takeIf { it.name == SelfUpdateFeed.FEED_APPS_DIR }

        fun write(packageName: String, result: String, versionCode: Long?, urgency: UpdateUrgency?, error: String?) {
            val tabletId = context.getSharedPreferences(TRACKER_PREFS, Context.MODE_PRIVATE).getString("tablet_id", null)
            appendInstallLog(appsDir, tabletId, formatInstallLogLine(Instant.now().toString(), packageName, result, versionCode, urgency, error))
        }
    }

    companion object {
        private const val TAG = "BackgroundSelfUpdate"
        private const val UNIQUE_NAME = "background-self-update"
        private const val TRACKER_PREFS = "kkc_tracker"
        const val KEY_IGNORE_WINDOW = "ignoreWindow"

        fun enqueue(context: Context, ignoreWindow: Boolean = false) {
            val builder = OneTimeWorkRequestBuilder<BackgroundSelfUpdateWorker>()
                .setInputData(workDataOf(KEY_IGNORE_WINDOW to ignoreWindow))
            // Below Android 12 expedited work runs as a foreground service (needs a notification); a plain
            // job is fine there.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                builder.setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            }
            WorkManager.getInstance(context).enqueueUniqueWork(UNIQUE_NAME, ExistingWorkPolicy.KEEP, builder.build())
        }

        /**
         * Off the main thread: a background session failed after its commit (e.g. it needed the user's
         * confirmation). [onDone] always runs once the line is written or the write failed.
         */
        internal fun logBackgroundFailure(
            context: Context,
            message: String,
            versionCode: Long?,
            urgency: UpdateUrgency?,
            onDone: () -> Unit,
        ) {
            val thread = Thread {
                try {
                    val feed = SelfUpdateFeed(context)
                    val dir = feed.updateDirectory(feed.selfPackageName, feed.isDebugBuild, cleanUpCustomPath = false)
                    InstallLogWriter(context, dir).write(feed.selfPackageName, "failed", versionCode, urgency, message)
                } catch (t: Throwable) {
                    AppLog.w(TAG, "Could not write the background install failure: ${t.message}")
                } finally {
                    onDone()
                }
            }.apply { name = "InstallLog"; isDaemon = true }
            try {
                thread.start()
            } catch (t: Throwable) {
                AppLog.w(TAG, "Could not start the install-log writer: ${t.message}")
                onDone()
            }
        }
    }
}
