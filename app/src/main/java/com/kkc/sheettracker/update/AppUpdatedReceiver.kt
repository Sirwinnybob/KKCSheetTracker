package com.kkc.sheettracker.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.kkc.sheettracker.MainActivity
import com.kkc.sheettracker.logging.AppLog

/**
 * After a self-update the system kills the app and does not reopen it. When a resume snapshot is
 * waiting, reopen [MainActivity]; MainActivity consumes the snapshot itself. Starting an activity from
 * the background is only allowed while the app holds SYSTEM_ALERT_WINDOW.
 */
class AppUpdatedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        try {
            if (!ResumeStore.forContext(context).hasPending()) return
            if (!Settings.canDrawOverlays(context)) {
                AppLog.w(TAG, "Updated, but 'Appear on top' is not granted; not reopening")
                return
            }
            context.startActivity(
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (t: Throwable) {
            AppLog.e(TAG, "Could not reopen after update", t)
        }
    }

    private companion object {
        const val TAG = "AppUpdatedReceiver"
    }
}
