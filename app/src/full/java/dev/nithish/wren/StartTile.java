package dev.nithish.wren;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/**
 * Wren's Quick Settings tile: a tap starts listening, as the Talk shortcut does, and stops the chats that are working.
 * On the lock screen Android asks to unlock first.
 */
public final class StartTile extends TileService {
    /** Is any chat working? (Main thread, as the chats.) */
    static boolean working(Context c) {
        for (Sessions.Session s : ChatHub.get(c).sessions.all) if (s.running) return true;
        return false;
    }

    /** Talk, or Wren itself while there is no agent to talk to. Only ShortcutActivity decides what happens then. */
    static Intent talk(Context c) {
        return new Intent(c, ShortcutActivity.class).setAction(ShortcutActivity.TALK).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    @Override
    public void onStartListening() {
        Tile t = getQsTile();
        if (t == null) return;
        boolean on = working(this);
        t.setState(on ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        t.setSubtitle(getString(on ? R.string.wren_tile_working : Prefs.onboarded(this) ? R.string.wren_tile_ready
                : R.string.wren_tile_setup));
        t.updateTile();
    }

    @Override
    public void onClick() {
        if (working(this)) { // (also on the lock screen: stopping is always safe)
            ChatHub.get(this).stopAll();
            onStartListening();
            return;
        }
        if (isLocked()) unlockAndRun(this::open);
        else open();
    }

    private void open() {
        Intent i = talk(this);
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 40, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        } else {
            startActivityAndCollapse(i);
        }
    }

    /** Has Android ask the tile's state again, when a chat starts or ends while Quick Settings is open. */
    static void refresh(Context c) {
        try {
            requestListeningState(c, new android.content.ComponentName(c, StartTile.class));
        } catch (RuntimeException ignored) { // (the tile isn't added)
        }
    }
}
