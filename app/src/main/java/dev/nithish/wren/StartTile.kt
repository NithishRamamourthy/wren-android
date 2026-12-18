package dev.nithish.wren

import android.app.PendingIntent
import android.content.Intent
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/** Quick Settings tile: tap to talk to Wren, tap again while it works to stop it. */
class StartTile : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        val tile = qsTile ?: return
        Session.init(this)
        tile.state = when {
            Session.active -> Tile.STATE_ACTIVE
            else -> Tile.STATE_INACTIVE
        }
        tile.subtitle = when (Session.state) {
            Session.State.WORKING -> "Working"
            Session.State.READY -> "Listening ready"
            Session.State.OFF -> if (Session.controlsOn) "Tap to talk" else "Set up in Wren"
        }
        tile.updateTile()
    }

    override fun onClick() {
        super.onClick()
        Session.init(this)
        if (Session.state == Session.State.WORKING) { Session.stop("Stopped"); onStartListening(); return }
        val target = if (Session.prefs.apiKey != null && Session.controlsOn) ListenActivity::class.java else MainActivity::class.java
        val pi = PendingIntent.getActivity(this, 0, Intent(this, target).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE)
        if (android.os.Build.VERSION.SDK_INT >= 34) startActivityAndCollapse(pi)
        else @Suppress("DEPRECATION") startActivityAndCollapse(Intent(this, target).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
