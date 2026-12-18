package dev.nithish.wren

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** The Stop button on Wren's notification. */
class StopReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Session.init(context)
        Session.stop("Stopped")
    }
}
