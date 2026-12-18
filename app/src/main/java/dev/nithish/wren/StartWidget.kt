package dev.nithish.wren

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/** Home-screen widget: Talk starts listening, Stop ends the session. */
class StartWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        Session.init(context)
        manager.updateAppWidget(ids, views(context))
    }

    companion object {
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, StartWidget::class.java))
            if (ids.isNotEmpty()) manager.updateAppWidget(ids, views(context))
        }

        private fun views(context: Context): RemoteViews {
            val v = RemoteViews(context.packageName, R.layout.widget_start)
            val ready = Session.prefs.apiKey != null && Session.controlsOn
            v.setTextViewText(R.id.widget_status, when (Session.state) {
                Session.State.WORKING -> Session.status.take(60).ifEmpty { "Working" }
                Session.State.READY -> "Tap Talk for a follow-up"
                Session.State.OFF -> if (ready) "What should I do?" else "Finish setup in Wren"
            })
            val talk = Intent(context, if (ready) ListenActivity::class.java else MainActivity::class.java)
            v.setOnClickPendingIntent(R.id.widget_talk, PendingIntent.getActivity(context, 10, talk, PendingIntent.FLAG_IMMUTABLE))
            v.setOnClickPendingIntent(R.id.widget_status, PendingIntent.getActivity(context, 11, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            v.setOnClickPendingIntent(R.id.widget_stop, PendingIntent.getBroadcast(context, 12, Intent(context, StopReceiver::class.java), PendingIntent.FLAG_IMMUTABLE))
            v.setViewVisibility(R.id.widget_stop, if (Session.active) android.view.View.VISIBLE else android.view.View.GONE)
            return v
        }
    }
}
