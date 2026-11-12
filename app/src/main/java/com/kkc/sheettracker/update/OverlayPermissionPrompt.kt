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
 * The prompt may show only once the activity's root Compose dialogs are known ([composeDialogShowing]
 * is null until the first composition reports) and none is open, and nothing [blocked] it.
 */
fun overlayPromptAllowedNow(blocked: Boolean, composeDialogShowing: Boolean?): Boolean =
    !blocked && composeDialogShowing == false

/**
 * One-time (then at most daily) request for "Appear on top", which lets [AppUpdatedReceiver] reopen the
 * app after a self-update. Never blocks updates: dismissing for any reason counts as "Not now".
 * The daily slot is spent when the user answers (either button, Back or an outside tap), not when the
 * dialog is shown, so a dialog closed with the activity asks again next time.
 */
class OverlayPermissionPrompt(private val activity: Activity) {

    private var dialog: Dialog? = null

    /**
     * Whether an in-app Compose dialog (e.g. the Syncthing key prompt) is open in the activity root;
     * null until the first composition reports it. The activity re-calls [maybeShow] when it clears.
     */
    var composeDialogShowing: Boolean? = null

    /** Shows the dialog when due; no-op if one is already showing, [blocked] (onboarding on top) or a Compose dialog is open. */
    fun maybeShow(blocked: Boolean = false) {
        if (!overlayPromptAllowedNow(blocked, composeDialogShowing)) return
        if (dialog?.isShowing == true || activity.isFinishing || activity.isDestroyed) return
        val prefs = activity.getSharedPreferences(PREFS_NAME, Activity.MODE_PRIVATE)
        val lastAsked = if (prefs.contains(KEY_LAST_ASKED)) prefs.getLong(KEY_LAST_ASKED, 0L) else null
        val now = System.currentTimeMillis()
        if (!shouldAskOverlayPermission(Settings.canDrawOverlays(activity), lastAsked, now)) return

        dialog = AlertDialog.Builder(activity)
            .setTitle("Reopen after updates")
            .setMessage(
                "Allow \"Appear on top\" so Sheet Tracker can reopen itself after an automatic update " +
                    "and put you back where you were."
            )
            .setPositiveButton("Open settings") { _, _ ->
                markAsked()
                openSettings()
            }
            .setNegativeButton("Not now") { _, _ -> markAsked() }
            .setOnCancelListener { markAsked() }
            .show()
    }

    private fun markAsked() {
        activity.getSharedPreferences(PREFS_NAME, Activity.MODE_PRIVATE)
            .edit().putLong(KEY_LAST_ASKED, System.currentTimeMillis()).apply()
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
