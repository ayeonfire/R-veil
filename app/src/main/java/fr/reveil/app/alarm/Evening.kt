package fr.reveil.app.alarm

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import fr.reveil.app.R
import fr.reveil.app.data.AutoBackup
import fr.reveil.app.data.CalendarSync
import fr.reveil.app.data.DayEventsReader
import fr.reveil.app.data.EventLog
import fr.reveil.app.domain.EveningCheck
import fr.reveil.app.domain.Format
import fr.reveil.app.domain.RingTarget
import fr.reveil.app.domain.UpcomingActions
import fr.reveil.app.model.AppData
import fr.reveil.app.reveil
import fr.reveil.app.ui.MainActivity
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.concurrent.thread

/** Vérification du soir : déclencheur séparé de ceux des réveils, une fois par jour. */
object Evening {
    private const val CODE = 9_000_000
    private const val EXTRA_MINUTES = "minutes"

    fun schedule(ctx: Context, data: AppData, now: ZonedDateTime) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(ctx, CODE, Intent(ctx, EveningReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        if (!data.settings.eveningCheck) { am.cancel(pi); return }
        val at = EveningCheck.next(data.settings.eveningMinute, now).toInstant().toEpochMilli()
        try {
            if (AlarmScheduler.canScheduleExact(ctx)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    /** Lit l'agenda : à appeler hors du fil principal. */
    fun run(ctx: Context) {
        CalendarSync.refresh(ctx)
        val now = ZonedDateTime.now()
        val data = ctx.reveil.store.data.value
        if (!data.settings.eveningCheck || !Notifications.canPost(ctx)) return
        val r = EveningCheck.check(data, DayEventsReader.read(ctx, now.toLocalDate().plusDays(1), data.settings.dayCalendars), now)
        ctx.reveil.store.update { it.copy(silentTold = r.told) }
        val n = r.notice
        if (n == null) { cancel(ctx); return }
        val noon = now.toLocalDate().plusDays(1).atTime(12, 0).atZone(now.zone).toInstant().toEpochMilli()
        val a = n.advance
        post(ctx, n.title, n.text, a?.label, a?.target, -(a?.minutes ?: 0), noon - System.currentTimeMillis())
    }

    /** Bouton de la notification : déplace cette seule sonnerie (minutes négatives = plus tôt), puis propose l'inverse. */
    fun move(ctx: Context, i: Intent) {
        val t = AlarmSkip.target(i) ?: return
        val minutes = i.getIntExtra(EXTRA_MINUTES, 0)
        val now = ZonedDateTime.now()
        val at = t.at + minutes * 60_000L
        val before = ctx.reveil.store.data.value
        // Bouton touché trop tard : ne jamais programmer une heure passée, elle sonnerait aussitôt.
        val after = if (minutes == 0 || at <= now.toInstant().toEpochMilli()) before
        else ctx.reveil.store.update { UpcomingActions.postpone(it, t, minutes, now) }
        if (after == before) { post(ctx, "Réveil non modifié", "Il a changé entre-temps, ou l'heure est passée. Vérifiez-le dans l'application."); return }
        AlarmScheduler.rescheduleAll(ctx)
        AutoBackup.request(ctx)
        val time = hour(at)
        EventLog.add(ctx, "Sonnerie déplacée à $time")
        if (minutes > 0) { cancel(ctx); return }
        val moved = RingTarget(t.alarmId, after.snoozes.any { it.alarmId == t.alarmId && it.triggerAtMillis == at }, at)
        post(ctx, "Réveil avancé à $time", "Cette fois seulement.", "Remettre à ${hour(t.at)}", moved, -minutes, at - System.currentTimeMillis())
    }

    private fun hour(ms: Long) = Format.time(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()))

    private fun cancel(ctx: Context) = ctx.getSystemService(NotificationManager::class.java).cancel(Notifications.ID_EVENING)

    private fun post(
        ctx: Context, title: String, text: String, button: String? = null, target: RingTarget? = null, minutes: Int = 0, timeout: Long = 12 * 3600_000L,
    ) {
        if (!Notifications.canPost(ctx)) return
        val open = PendingIntent.getActivity(
            ctx, 31, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val b = NotificationCompat.Builder(ctx, Notifications.CH_EVENING)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setContentTitle(title).setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true).setOnlyAlertOnce(true)
            .setTimeoutAfter(timeout.coerceAtLeast(60_000L))
            .setContentIntent(open)
        if (button != null && target != null) {
            val pi = NextAlarmDisplay.broadcast(ctx, 25, AlarmScheduler.ACTION_MOVE, target) { putExtra(EXTRA_MINUTES, minutes) }
            b.addAction(NotificationCompat.Action.Builder(0, button, pi).setAuthenticationRequired(true).build())
        }
        ctx.getSystemService(NotificationManager::class.java).notify(Notifications.ID_EVENING, b.build())
    }
}

class EveningReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val ctx = context.applicationContext
        thread {
            try {
                runCatching { Evening.run(ctx) }.onFailure { Log.w("Evening", "Vérification du soir impossible", it) }
                AlarmScheduler.rescheduleAll(ctx) // programme la vérification suivante
            } finally {
                pending.finish()
            }
        }
    }
}
