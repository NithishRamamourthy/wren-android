// Changed for Wren from Buddy 3.1.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
package dev.nithish.wren;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

/**
 * The token agents outside Wren use (Settings, Phone tools in your own sessions) was replaced: by the user's tap, or by
 * Wren because another app had its port for a while (McpServer.replaceTokens). Agents in a terminal need the command
 * again; the Remote Control sessions are started anew with it; paired computers and Wren's chats have tokens of their own.
 */
final class ServerKey {
    private static final String CHANNEL = "server";

    private ServerKey() {
    }

    /** The user's "New key". */
    static void renew(Context c) {
        WrenCore core = WrenCore.get();
        if (core != null) core.newServerToken();
        else Prefs.newToken(c);
        boolean claude = RemoteSession.running(), codex = CodexRemote.running();
        if (claude) RemoteSession.stop();
        if (codex) CodexRemote.stop();
        if (claude || codex) restartRemotes(c);
    }

    /** Those of the Remote Control sessions that are switched on, started where they don't run. */
    static void restartRemotes(Context c) {
        WrenCore core = WrenCore.get();
        if (core != null) core.remotesAgain();
    }

    /** Wren replaced it by itself: what the user has to do for it. */
    static void tell(Context c) {
        try {
            NotificationManager m = c.getSystemService(NotificationManager.class);
            m.createNotificationChannel(new NotificationChannel(CHANNEL, c.getString(R.string.check_server), NotificationManager.IMPORTANCE_DEFAULT));
            String text = c.getString(R.string.server_key_changed);
            m.notify(CHANNEL, 1, new Notification.Builder(c, CHANNEL)
                    .setSmallIcon(R.drawable.ic_launcher_monochrome)
                    .setContentTitle(c.getString(R.string.check_server))
                    .setContentText(text)
                    .setStyle(new Notification.BigTextStyle().bigText(text))
                    .setContentIntent(PendingIntent.getActivity(c, 0, new Intent(c, SetupActivity.class).putExtra("page", "tools"), PendingIntent.FLAG_IMMUTABLE))
                    .setAutoCancel(true)
                    .build());
        } catch (Exception e) { // (no notifications: the terminal's agent says that its key is refused)
            android.util.Log.w("Wren", "server key notice", e);
        }
    }
}
