package dev.nithish.wren;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.RemoteViews;

/** Wren's home-screen widget: Talk starts listening, Stop ends the chats that are working, the text opens Wren. */
public final class StartWidget extends AppWidgetProvider {
    private static final String STOP = "dev.nithish.wren.widget.STOP";
    /** What the widget shows now, so a chat's every message doesn't redraw it. */
    private static Boolean shown;

    @Override
    public void onReceive(Context c, Intent in) {
        // (Android's launcher sends the widget's broadcasts, so this receiver is exported: another app could send STOP too,
        // which only ends work, never starts any)
        if (STOP.equals(in.getAction())) {
            ChatHub.get(c).stopAll();
            refresh(c, true);
            return;
        }
        super.onReceive(c, in);
    }

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        m.updateAppWidget(ids, views(c));
    }

    /** Follows the chats: called once, when Wren's core starts. */
    static void follow(Context c) {
        ChatHub.get(c).addListener(new ChatHub.Listener() {
            @Override
            public void onChatsChanged() {
                refresh(c, false);
            }

            @Override
            public void onMessage(Sessions.Session ses, Sessions.Msg msg) {
                refresh(c, false);
            }
        });
        new Handler(Looper.getMainLooper()).post(() -> refresh(c, true));
    }

    private static void refresh(Context c, boolean always) {
        boolean on = StartTile.working(c);
        if (!always && shown != null && shown == on) return;
        shown = on;
        StartTile.refresh(c);
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        if (m == null) return;
        int[] ids = m.getAppWidgetIds(new ComponentName(c, StartWidget.class));
        if (ids.length > 0) m.updateAppWidget(ids, views(c));
    }

    private static RemoteViews views(Context c) {
        boolean on = StartTile.working(c);
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_start);
        v.setTextViewText(R.id.widget_status, c.getString(on ? R.string.wren_widget_working
                : Prefs.onboarded(c) ? R.string.wren_widget_ready : R.string.wren_widget_setup));
        int flags = PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT;
        v.setOnClickPendingIntent(R.id.widget_talk, PendingIntent.getActivity(c, 41, StartTile.talk(c), flags));
        v.setOnClickPendingIntent(R.id.widget_status, PendingIntent.getActivity(c, 42,
                new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), flags));
        v.setOnClickPendingIntent(R.id.widget_stop, PendingIntent.getBroadcast(c, 43,
                new Intent(c, StartWidget.class).setAction(STOP), flags));
        v.setViewVisibility(R.id.widget_stop, on ? View.VISIBLE : View.GONE);
        return v;
    }
}
