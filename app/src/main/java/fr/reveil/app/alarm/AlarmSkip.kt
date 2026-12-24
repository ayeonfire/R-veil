package fr.reveil.app.alarm

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import fr.reveil.app.R
import fr.reveil.app.data.AutoBackup
import fr.reveil.app.data.EventLog
import fr.reveil.app.domain.Format
import fr.reveil.app.domain.NextOccurrence
import fr.reveil.app.domain.RingTarget
import fr.reveil.app.domain.UpcomingActions
import fr.reveil.app.reveil
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/** Actions sur le prochain réveil (notification, tuile, liste) : ignorer, décaler, rétablir. Seule cette sonnerie est touchée. */
object AlarmSkip {
    const val POSTPONE_MINUTES = 15
    private const val EXTRA_COUNT = "count"

    /** Retourne true si une occurrence a été sautée. */
    fun skipNext(ctx: Context, id: Int): Boolean {
        val store = ctx.reveil.store
        val before = store.data.value
        val now = ZonedDateTime.now()
        val a = before.alarms.firstOrNull { it.id == id } ?: return false
        val next = NextOccurrence.nextForAlarm(a, before, now) ?: return false
        val t = RingTarget(id, false, next.toInstant().toEpochMilli())
        return store.update { UpcomingActions.skip(it, t, now) } != before
    }

    private fun nameOf(ctx: Context, id: Int) =
        ctx.reveil.store.data.value.alarms.firstOrNull { it.id == id }?.label?.ifBlank { null } ?: "Alarme $id"

    /** Cible portée par un bouton de notification (null si l'intention est incomplète). */
    fun target(i: Intent): RingTarget? {
        val id = i.getIntExtra(AlarmScheduler.EXTRA_ID, Int.MIN_VALUE)
        val at = i.getLongExtra(AlarmScheduler.EXTRA_OCCURRENCE, 0L)
        return if (id == Int.MIN_VALUE || at == 0L) null else RingTarget(id, i.getBooleanExtra(AlarmScheduler.EXTRA_SKIP_SNOOZE, false), at)
    }

    fun put(i: Intent, t: RingTarget): Intent = i.putExtra(AlarmScheduler.EXTRA_ID, t.alarmId)
        .putExtra(AlarmScheduler.EXTRA_OCCURRENCE, t.at).putExtra(AlarmScheduler.EXTRA_SKIP_SNOOZE, t.snoozed)

    /** Ignore cette sonnerie, puis propose « Rétablir ». */
    fun skipUpcoming(ctx: Context, t: RingTarget) {
        val now = ZonedDateTime.now()
        val before = ctx.reveil.store.data.value
        val after = ctx.reveil.store.update { UpcomingActions.skip(it, t, now) }
        if (after != before) {
            EventLog.add(ctx, "Prochaine sonnerie ignorée : ${nameOf(ctx, t.alarmId)}")
            val count = before.snoozes.firstOrNull { it.alarmId == t.alarmId }?.count ?: 0
            runCatching { notifySkipped(ctx, t, count) }.onFailure { Log.w("AlarmSkip", "Notification", it) }
        }
        finish(ctx)
    }

    fun postpone(ctx: Context, t: RingTarget) {
        val now = ZonedDateTime.now()
        val before = ctx.reveil.store.data.value
        if (ctx.reveil.store.update { UpcomingActions.postpone(it, t, POSTPONE_MINUTES, now) } != before)
            EventLog.add(ctx, "Sonnerie décalée de $POSTPONE_MINUTES min : ${nameOf(ctx, t.alarmId)}")
        finish(ctx)
    }

    fun restore(ctx: Context, i: Intent) {
        ctx.getSystemService(NotificationManager::class.java).cancel(Notifications.ID_SKIPPED)
        val t = target(i) ?: return
        val now = ZonedDateTime.now()
        ctx.reveil.store.update { UpcomingActions.restore(it, t, i.getIntExtra(EXTRA_COUNT, 0), now) }
        EventLog.add(ctx, "Sonnerie rétablie : ${nameOf(ctx, t.alarmId)}")
        finish(ctx)
    }

    private fun finish(ctx: Context) {
        AlarmScheduler.rescheduleAll(ctx)
        AutoBackup.request(ctx)
    }

    private fun notifySkipped(ctx: Context, t: RingTarget, count: Int) {
        if (!Notifications.canPost(ctx)) return
        val at = Instant.ofEpochMilli(t.at).atZone(ZoneId.systemDefault())
        val undo = NextAlarmDisplay.broadcast(ctx, 24, AlarmScheduler.ACTION_RESTORE, t) { putExtra(EXTRA_COUNT, count) }
        val n = NotificationCompat.Builder(ctx, Notifications.CH_NEXT2)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setContentTitle("Réveil de ${Format.time(at)} ignoré")
            .setContentText("${Format.dayLabel(at.toLocalDate()).replaceFirstChar { it.uppercase() }} · ${nameOf(ctx, t.alarmId)}")
            .setSilent(true)
            .setAutoCancel(true)
            .setTimeoutAfter((t.at - System.currentTimeMillis()).coerceAtLeast(1_000L)) // plus rien à rétablir après l'heure
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(0, "Rétablir", undo)
            .build()
        ctx.getSystemService(NotificationManager::class.java).notify(Notifications.ID_SKIPPED, n)
    }
}
