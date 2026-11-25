package com.kkc.sheettracker.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Debug builds only: runs [BackgroundSelfUpdateWorker] now, outside the update windows, for on-tablet testing. */
class DebugUpdateWindowReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == "com.kkc.sheettracker.DEBUG_RUN_BACKGROUND_UPDATE") {
            BackgroundSelfUpdateWorker.enqueue(context, ignoreWindow = true)
        }
    }
}
