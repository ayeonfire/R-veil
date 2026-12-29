package fr.reveil.app.alarm

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.util.Log
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import fr.reveil.app.R
import fr.reveil.app.domain.Format
import fr.reveil.app.domain.NextOccurrence
import fr.reveil.app.domain.RingTarget
import fr.reveil.app.domain.isPostponed
import fr.reveil.app.model.AppData
import fr.reveil.app.reveil
import fr.reveil.app.ui.MainActivity
import fr.reveil.app.widget.NextAlarmWidget
import java.time.Instant
import java.time.ZoneId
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

    private fun updateNotification(ctx: Context, data: AppData, planned: NextOccurrence.Upcoming?) {
        // Un test en attente s'affiche comme un vrai réveil s'il sonne avant lui.
        val test = data.testAt.takeIf { it > System.currentTimeMillis() && (planned == null || it < planned.at.toInstant().toEpochMilli()) }
        val next = if (test == null) planned
        else NextOccurrence.Upcoming(Instant.ofEpochMilli(test).atZone(ZoneId.systemDefault()), AlarmScheduler.TEST_ID, "Test", false)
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
            Format.dayLabel(next.at.toLocalDate()), next.label, if (!next.snoozed) "" else if (data.isPostponed(next.alarmId)) "décalé" else "relance",
        ).filter { it.isNotBlank() }.joinToString(" · ")
        val atMs = next.at.toInstant().toEpochMilli()
        // « Alarme dans 36:29 » : décompte tenu par le système, sans réveiller l'application chaque minute.
        val body = RemoteViews(ctx.packageName, R.layout.notif_next_alarm).apply {
            setChronometer(R.id.n_countdown, SystemClock.elapsedRealtime() + atMs - System.currentTimeMillis(), "Alarme dans %s", true)
            setChronometerCountDown(R.id.n_countdown, true)
            setTextViewText(R.id.n_info, "${Format.time(next.at)} · $detail")
        }
        val b = NotificationCompat.Builder(ctx, Notifications.CH_NEXT2)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setContentTitle("Prochain réveil : ${Format.time(next.at)}")
            .setContentText(detail)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(body)
            .setCustomBigContentView(body)
            .setWhen(atMs)
            .setShowWhen(false) // le décompte est déjà dans le texte
            .setSilent(true)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(open)
        // Boutons visibles en dépliant la notification. Écran verrouillé : Android demande d'abord de déverrouiller (toucher accidentel).
        val t = RingTarget(next.alarmId, next.snoozed, atMs)
        fun action(title: String, pi: PendingIntent) =
            b.addAction(NotificationCompat.Action.Builder(0, title, pi).setAuthenticationRequired(true).build())
        if (test != null) {
            action("Annuler le test", broadcast(ctx, 26, AlarmScheduler.ACTION_CANCEL_TEST, t))
            nm.notify(Notifications.ID_NEXT, b.build()); return
        }
        action("Ignorer", broadcast(ctx, 21, AlarmScheduler.ACTION_SKIP_NEXT, t))
        action("+ ${AlarmSkip.POSTPONE_MINUTES} min", broadcast(ctx, 22, AlarmScheduler.ACTION_POSTPONE, t))
        if (data.alarms.any { it.id == next.alarmId }) action(
            "Modifier",
            PendingIntent.getActivity(
                ctx, 23, Intent(ctx, MainActivity::class.java).putExtra(MainActivity.EXTRA_EDIT, next.alarmId),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            ),
        )
        nm.notify(Notifications.ID_NEXT, b.build())
    }

    fun broadcast(ctx: Context, code: Int, action: String, t: RingTarget, extras: Intent.() -> Unit = {}): PendingIntent =
        PendingIntent.getBroadcast(
            ctx, code, AlarmSkip.put(Intent(ctx, AlarmReceiver::class.java).setAction(action), t).apply(extras),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
}
