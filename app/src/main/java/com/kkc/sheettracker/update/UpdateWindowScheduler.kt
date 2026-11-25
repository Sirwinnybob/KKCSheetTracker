package com.kkc.sheettracker.update

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.kkc.sheettracker.logging.AppLog
import java.time.ZonedDateTime

/**
 * Keeps one inexact alarm armed for the next update window, so a Sheet Tracker General update can
 * install during a break even when the app is not on screen. `setWindow` needs no exact-alarm
 * permission; Android fires it somewhere inside the window (windows under 10 min are stretched to 10).
 * One PendingIntent, so every call replaces the previous alarm.
 */
object UpdateWindowScheduler {
    const val ACTION_UPDATE_WINDOW = "com.kkc.sheettracker.ACTION_UPDATE_WINDOW"
    private const val TAG = "UpdateWindowScheduler"
    private const val PREFS = "update_windows"
    private const val KEY_HANDLED_WINDOW_START = "handled_window_start_ms"

    /** Every process start: arms the current window only if nothing handled it yet ([includeCurrentWindowOnStart]). */
    fun scheduleOnProcessStart(context: Context) {
        scheduleNext(context, includeCurrent = includeCurrentWindowOnStart(ZonedDateTime.now(), handledWindowStartMs(context)))
    }

    private fun handledWindowStartMs(context: Context): Long? = try {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(KEY_HANDLED_WINDOW_START, -1L).takeIf { it >= 0 }
    } catch (t: Throwable) {
        null
    }

    /** A worker already read the feed in the window open now. */
    fun isCurrentWindowHandled(context: Context): Boolean {
        val start = currentUpdateWindowStart(ZonedDateTime.now()) ?: return false
        return start.toInstant().toEpochMilli() == handledWindowStartMs(context)
    }

    /**
     * The worker read the feed in the current window (found nothing newer, or is about to commit): later
     * process starts must not re-arm it. Skips and errors before that leave it open for a retry.
     */
    fun markCurrentWindowHandled(context: Context) {
        val start = currentUpdateWindowStart(ZonedDateTime.now()) ?: return
        try {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putLong(KEY_HANDLED_WINDOW_START, start.toInstant().toEpochMilli()).apply()
        } catch (t: Throwable) {
            AppLog.w(TAG, "Could not record the handled update window: ${t.message}")
        }
    }

    /** [includeCurrent]: if a window is open now, fire for the rest of it (app start, boot, clock change). */
    fun scheduleNext(context: Context, includeCurrent: Boolean) {
        try {
            val span = upcomingUpdateWindow(ZonedDateTime.now(), includeCurrent)
            val startMs = span.start.toInstant().toEpochMilli()
            val lengthMs = (span.end.toInstant().toEpochMilli() - startMs).coerceAtLeast(60_000L)
            val alarms = context.getSystemService(AlarmManager::class.java) ?: return
            val intent = Intent(context, UpdateWindowReceiver::class.java).setAction(ACTION_UPDATE_WINDOW)
            val pending = PendingIntent.getBroadcast(
                context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            alarms.setWindow(AlarmManager.RTC_WAKEUP, startMs, lengthMs, pending)
            AppLog.d(TAG, "Next update window alarm: ${span.start} for ${lengthMs / 60_000} min")
        } catch (t: Throwable) {
            AppLog.e(TAG, "Could not schedule the update window alarm", t)
        }
    }
}
