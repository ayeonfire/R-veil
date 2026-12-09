package fr.reveil.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import fr.reveil.app.R
import fr.reveil.app.alarm.NextAlarmDisplay
import fr.reveil.app.domain.Format
import fr.reveil.app.domain.NextOccurrence
import fr.reveil.app.ui.MainActivity

class NextAlarmWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        NextAlarmDisplay.refresh(context)
    }

    companion object {
        fun updateAll(ctx: Context, next: NextOccurrence.Upcoming?) {
            val mgr = AppWidgetManager.getInstance(ctx) ?: return
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, NextAlarmWidget::class.java))
            if (ids.isEmpty()) return
            val v = RemoteViews(ctx.packageName, R.layout.widget_next_alarm)
            if (next == null) {
                v.setTextViewText(R.id.w_time, "--:--")
                v.setTextViewText(R.id.w_info, "Aucun réveil programmé")
                v.setViewVisibility(R.id.w_countdown, View.GONE)
            } else {
                v.setTextViewText(R.id.w_time, Format.time(next.at))
                v.setTextViewText(
                    R.id.w_info,
                    listOf(Format.dayLabel(next.at.toLocalDate()), next.label).filter { it.isNotBlank() }.joinToString(" · "),
                )
                v.setViewVisibility(R.id.w_countdown, View.VISIBLE)
                val base = SystemClock.elapsedRealtime() + (next.at.toInstant().toEpochMilli() - System.currentTimeMillis())
                v.setChronometer(R.id.w_countdown, base, "Dans %s", true)
                v.setChronometerCountDown(R.id.w_countdown, true)
            }
            val open = PendingIntent.getActivity(
                ctx, 10, Intent(ctx, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            v.setOnClickPendingIntent(R.id.w_root, open)
            mgr.updateAppWidget(ids, v)
        }
    }
}
