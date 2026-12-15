package com.kkc.sheettracker.update

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.gson.GsonBuilder
import com.kkc.sheettracker.data.atomicWriteFile
import com.kkc.sheettracker.logging.AppLog
import java.io.File
import java.time.Instant
import java.util.concurrent.TimeUnit

/** One authoritative Sheet Tracker report per tablet, alongside its update install log. */
internal data class InstalledAppStatus(
    val packageName: String,
    val status: String,
    val versionName: String? = null,
    val versionCode: Long? = null,
)

internal data class TabletUpdateStatus(
    val schemaVersion: Int = 1,
    val tabletId: String,
    val employeeName: String?,
    val reportedAt: String,
    val apps: List<InstalledAppStatus>,
)

internal val monitoredAppPackages = listOf(
    "com.kkc.sheettracker",
    "com.example.timecard",
    "com.anandmuralidhar.assimpandroid",
    "com.kkc.vnccast",
)

internal fun isSafeTabletStatusId(value: String): Boolean =
    value.isNotBlank() && value != "." && value != ".." &&
        value.none { it == '/' || it == '\\' || it == ':' || it == '\u0000' }

/** Returns false if the synced update root is not available; never creates a Ready Jobs root. */
internal fun writeTabletUpdateStatus(baseDir: File, report: TabletUpdateStatus): Boolean {
    if (!isSafeTabletStatusId(report.tabletId)) return false
    val updateRoot = File(baseDir, ".appupdates")
    if (!updateRoot.isDirectory) return false
    val tabletDir = File(updateRoot, report.tabletId)
    if (!tabletDir.isDirectory && !tabletDir.mkdirs() && !tabletDir.isDirectory) return false
    atomicWriteFile(File(tabletDir, "tablet-status.json"), GsonBuilder().serializeNulls().create().toJson(report))
    return true
}

class TabletUpdateStatusWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        try {
            // Both periodic and immediate jobs may run together. Gather the current preferences and
            // package versions inside the same lock used to publish, so older reads cannot win.
            synchronized(reportLock) {
                val prefs = applicationContext.getSharedPreferences("kkc_tracker", Context.MODE_PRIVATE)
                val tabletId = prefs.getString("tablet_id", null) ?: return@synchronized
                val basePath = prefs.getString("base_path", null) ?: return@synchronized
                val pm = applicationContext.packageManager
                val apps = monitoredAppPackages.map { packageName ->
                    try {
                        val info = pm.getPackageInfo(packageName, 0)
                        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode
                        else @Suppress("DEPRECATION") info.versionCode.toLong()
                        InstalledAppStatus(packageName, "installed", info.versionName, code)
                    } catch (_: PackageManager.NameNotFoundException) {
                        InstalledAppStatus(packageName, "not_installed")
                    } catch (_: Exception) {
                        InstalledAppStatus(packageName, "unknown")
                    }
                }
                val report = TabletUpdateStatus(
                    tabletId = tabletId,
                    employeeName = prefs.getString("employee_name", "")?.trim()?.takeIf { it.isNotEmpty() },
                    reportedAt = Instant.now().toString(),
                    apps = apps,
                )
                writeTabletUpdateStatus(File(basePath), report)
            }
        } catch (e: Exception) {
            AppLog.w("TabletUpdateStatus", "Could not publish tablet status: ${e.message}")
        }
        // Syncthing or the folder can be offline; the next scheduled run tries again.
        return Result.success()
    }

    companion object {
        private val reportLock = Any()
        private const val PERIODIC_WORK = "tablet-update-status-periodic"
        private const val IMMEDIATE_WORK = "tablet-update-status-immediate"

        fun schedule(context: Context) {
            val work = PeriodicWorkRequestBuilder<TabletUpdateStatusWorker>(15, TimeUnit.MINUTES).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(PERIODIC_WORK, ExistingPeriodicWorkPolicy.KEEP, work)
            refresh(context)
        }

        fun refresh(context: Context) {
            val work = OneTimeWorkRequestBuilder<TabletUpdateStatusWorker>().build()
            WorkManager.getInstance(context).enqueueUniqueWork(IMMEDIATE_WORK, ExistingWorkPolicy.APPEND_OR_REPLACE, work)
        }
    }
}
