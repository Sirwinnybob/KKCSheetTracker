package com.kkc.sheettracker.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import com.kkc.sheettracker.logging.AppLog

/**
 * Receives callbacks from [PackageInstaller] sessions committed by [UpdateManager].
 *
 * Dispatches status updates to the registered [PackageInstallCallback]. If user confirmation
 * is required (e.g. before Sheet Tracker is the installer of record), the inner confirmation
 * intent from [Intent.EXTRA_INTENT] is launched as a new task.
 */
class PackageInstallReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "PackageInstallReceiver"
        const val ACTION_INSTALL_STATUS = "com.kkc.sheettracker.ACTION_INSTALL_STATUS"
        const val EXTRA_TARGET_PACKAGE_NAME = "com.kkc.sheettracker.EXTRA_TARGET_PACKAGE_NAME"
        /** True on sessions committed by the background update worker (no activity to show a confirm dialog). */
        const val EXTRA_BACKGROUND = "com.kkc.sheettracker.EXTRA_BACKGROUND"

        @Volatile
        var callback: PackageInstallCallback? = null
    }

    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, Int.MIN_VALUE)
        val targetPackage = intent.getStringExtra(EXTRA_TARGET_PACKAGE_NAME)
            ?: intent.getStringExtra(PackageInstaller.EXTRA_PACKAGE_NAME)
            ?: ""
        val statusMessage = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: ""
        val sessionId = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, NO_SESSION_ID)

        AppLog.d(TAG, "Install callback: status=$status ($statusMessage), package=$targetPackage, session=$sessionId")

        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                if (intent.getBooleanExtra(EXTRA_BACKGROUND, false)) {
                    // Background update: never pop the system confirm dialog over whatever app is in front.
                    AppLog.w(TAG, "Background install of $targetPackage needs user confirmation; abandoning session $sessionId")
                    try {
                        context.packageManager.packageInstaller.abandonSession(sessionId)
                    } catch (e: Exception) {
                        AppLog.w(TAG, "Failed to abandon session $sessionId: ${e.message}")
                    }
                    SelfInstallInFlight.clear()
                    ResumeStore.forContext(context).clear()
                    BackgroundSelfUpdateWorker.logBackgroundFailure(context, "needs user confirmation")
                    return
                }
                val confirmationIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }

                if (confirmationIntent != null) {
                    confirmationIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    try {
                        context.startActivity(confirmationIntent)
                        callback?.onUserActionRequired(targetPackage, confirmationIntent, sessionId)
                    } catch (e: Exception) {
                        AppLog.e(TAG, "Failed to start user action confirmation intent for $targetPackage", e)
                        callback?.onInstallFailed(targetPackage, "Failed to launch installer UI: ${e.message}", sessionId)
                    }
                } else {
                    AppLog.e(TAG, "STATUS_PENDING_USER_ACTION received without EXTRA_INTENT for $targetPackage")
                    callback?.onInstallFailed(targetPackage, "Missing confirmation intent", sessionId)
                }
            }

            PackageInstaller.STATUS_SUCCESS -> {
                AppLog.d(TAG, "Install succeeded for $targetPackage")
                callback?.onInstallSuccess(targetPackage, sessionId)
            }

            else -> {
                val reason = if (statusMessage.isNotBlank()) statusMessage else "Status code $status"
                AppLog.w(TAG, "Install failed for $targetPackage: $reason")
                if (intent.getBooleanExtra(EXTRA_BACKGROUND, false)) {
                    // The process survived, so no relaunch will consume the resume file.
                    SelfInstallInFlight.clear()
                    ResumeStore.forContext(context).clear()
                    BackgroundSelfUpdateWorker.logBackgroundFailure(context, reason)
                }
                callback?.onInstallFailed(targetPackage, reason, sessionId)
            }
        }
    }
}

/**
 * Listener for PackageInstaller status events, implemented by [UpdateManager]. [sessionId] is the
 * PackageInstaller session the status belongs to ([NO_SESSION_ID] when the broadcast carries none).
 */
interface PackageInstallCallback {
    fun onUserActionRequired(packageName: String, intent: Intent, sessionId: Int)
    fun onInstallSuccess(packageName: String, sessionId: Int)
    fun onInstallFailed(packageName: String, message: String, sessionId: Int)
}
