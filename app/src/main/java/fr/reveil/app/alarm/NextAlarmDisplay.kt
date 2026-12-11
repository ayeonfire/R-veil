package fr.reveil.app.alarm

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import fr.reveil.app.R
import fr.reveil.app.domain.Format
import fr.reveil.app.domain.NextOccurrence
import fr.reveil.app.model.AppData
import fr.reveil.app.reveil
import fr.reveil.app.ui.MainActivity
import fr.reveil.app.widget.NextAlarmWidget
import java.time.ZonedDateTime

/**
 * Notification discrète + widget. Le compte à rebours est un chronomètre géré par le système :
 * aucune mise à jour périodique de l'application (économe en batterie).
 */
object NextAlarmDisplay {
    fun refresh(ctx: Context, data: AppData = ctx.reveil.store.data.value) {
        val next = NextOccurrence.nextOverall(data, ZonedDateTime.now())
        runCatching { updateNotification(ctx, data, next) }.onFailure { Log.w("NextAlarm", "Notification", it) }
        runCatching { NextAlarmWidget.updateAll(ctx, next) }.onFailure { Log.w("NextAlarm", "Widget", it) }
    }

    private fun updateNotification(ctx: Context, data: AppData, next: NextOccurrence.Upcoming?) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val within24h = next != null && next.at.toInstant().toEpochMilli() - System.currentTimeMillis() <= 24 * 3600_000L
        if (next == null || !within24h || !data.settings.showNextAlarm24h || !Notifications.canPost(ctx)) {
            nm.cancel(Notifications.ID_NEXT); return
        }
        val open = PendingIntent.getActivity(
            ctx, 20, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val detail = listOf(
            Format.dayLabel(next.at.toLocalDate()), next.label, if (next.snoozed) "relance" else "",
        ).filter { it.isNotBlank() }.joinToString(" · ")
        val b = NotificationCompat.Builder(ctx, Notifications.CH_NEXT2)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setContentTitle("Prochain réveil : ${Format.time(next.at)}")
            .setContentText(detail)
            .setWhen(next.at.toInstant().toEpochMilli())
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setSilent(true)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(open)
        // Bouton « Ignorer » : seulement quand le réveil (ou la relance) est proche.
        val win = data.settings.skipWindowMinutes
        val remainingMs = next.at.toInstant().toEpochMilli() - System.currentTimeMillis()
        if (win > 0 && remainingMs <= win * 60_000L) {
            val skip = PendingIntent.getBroadcast(
                ctx, 21,
                Intent(ctx, AlarmReceiver::class.java).setAction(AlarmScheduler.ACTION_SKIP_NEXT)
                    .putExtra(AlarmScheduler.EXTRA_ID, next.alarmId).putExtra(AlarmScheduler.EXTRA_SKIP_SNOOZE, next.snoozed),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            b.addAction(0, if (next.snoozed) "Ignorer la relance" else "Ignorer cette alarme", skip)
        }
        nm.notify(Notifications.ID_NEXT, b.build())
    }
}
