package com.kkc.sheettracker.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * The update-window alarm: arms the next window and starts [BackgroundSelfUpdateWorker]. Boot and
 * clock/time-zone changes only re-arm the alarm from the new local time.
 */
class UpdateWindowReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            UpdateWindowScheduler.ACTION_UPDATE_WINDOW -> {
                // Fired inside a window: the next alarm must be for a later window, not this one again. The
                // window counts as handled only once the worker has read the feed (it may skip it).
                UpdateWindowScheduler.scheduleNext(context, includeCurrent = false)
                BackgroundSelfUpdateWorker.enqueue(context)
            }
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> UpdateWindowScheduler.scheduleOnProcessStart(context)
        }
    }
}
