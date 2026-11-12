package com.kkc.sheettracker.update

import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import com.kkc.sheettracker.logging.AppLog

private const val OVERLAY_PROMPT_INTERVAL_MS = 86_400_000L

/** Ask when the permission is missing and we have never asked, or last asked at least a day ago. */
fun shouldAskOverlayPermission(canDraw: Boolean, lastAskedAtMs: Long?, nowMs: Long): Boolean {
    if (canDraw) return false
    return lastAskedAtMs == null || nowMs - lastAskedAtMs >= OVERLAY_PROMPT_INTERVAL_MS
}

/**
 * One-time (then at most daily) request for "Appear on top", which lets [AppUpdatedReceiver] reopen the
 * app after a self-update. Never blocks updates: dismissing for any reason counts as "Not now".
 */
class OverlayPermissionPrompt(private val activity: Activity) {

    private var dialog: Dialog? = null

    /** Shows the dialog when due; no-op if one is already showing or [blocked] (onboarding on top). */
    fun maybeShow(blocked: Boolean = false) {
        if (blocked || dialog?.isShowing == true || activity.isFinishing || activity.isDestroyed) return
        val prefs = activity.getSharedPreferences(PREFS_NAME, Activity.MODE_PRIVATE)
        val lastAsked = if (prefs.contains(KEY_LAST_ASKED)) prefs.getLong(KEY_LAST_ASKED, 0L) else null
        val now = System.currentTimeMillis()
        if (!shouldAskOverlayPermission(Settings.canDrawOverlays(activity), lastAsked, now)) return

        prefs.edit().putLong(KEY_LAST_ASKED, now).apply()
        dialog = AlertDialog.Builder(activity)
            .setTitle("Reopen after updates")
            .setMessage(
                "Allow \"Appear on top\" so Sheet Tracker can reopen itself after an automatic update " +
                    "and put you back where you were."
            )
            .setPositiveButton("Open settings") { _, _ -> openSettings() }
            .setNegativeButton("Not now", null)
            .show()
    }

    /** Call from onDestroy so the dialog does not leak the activity. */
    fun dismiss() {
        dialog?.dismiss()
        dialog = null
    }

    private fun openSettings() {
        try {
            activity.startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${activity.packageName}"))
            )
        } catch (e: ActivityNotFoundException) {
            AppLog.w(TAG, "Overlay permission settings screen not available: ${e.message}")
        }
    }

    private companion object {
        const val TAG = "OverlayPermissionPrompt"
        const val PREFS_NAME = "UpdateManagerPrefs"
        const val KEY_LAST_ASKED = "overlay_prompt_last_asked"
    }
}
