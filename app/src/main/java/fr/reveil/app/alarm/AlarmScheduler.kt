package fr.reveil.app.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import fr.reveil.app.domain.NextOccurrence
import fr.reveil.app.model.Snooze
import fr.reveil.app.reveil
import fr.reveil.app.ui.MainActivity
import java.time.ZonedDateTime

/** Programme les alarmes via AlarmManager.setAlarmClock (non différé par le mode Doze). */
object AlarmScheduler {
    private const val TAG = "AlarmScheduler"
    const val ACTION_FIRE = "fr.reveil.app.FIRE"
    const val ACTION_SNOOZE_FIRE = "fr.reveil.app.SNOOZE_FIRE"
    const val EXTRA_ID = "id"
    const val EXTRA_OCCURRENCE = "occurrence"
    const val EXTRA_SNOOZE_COUNT = "snoozeCount"
    const val TEST_ID = -1
    private const val SNOOZE_OFFSET = 1_000_000
    private const val STALE_SNOOZE_MS = 10 * 60_000L

    private fun am(ctx: Context) = ctx.getSystemService(AlarmManager::class.java)

    fun canScheduleExact(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am(ctx).canScheduleExactAlarms()

    private fun operation(
        ctx: Context, id: Int, snooze: Boolean, flags: Int, extras: Intent.() -> Unit = {},
    ): PendingIntent? {
        val i = Intent(ctx, AlarmReceiver::class.java)
            .setAction(if (snooze) ACTION_SNOOZE_FIRE else ACTION_FIRE)
            .putExtra(EXTRA_ID, id)
            .apply(extras)
        val code = if (snooze) id + SNOOZE_OFFSET else id
        return PendingIntent.getBroadcast(ctx, code, i, flags or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun setClock(ctx: Context, triggerAt: Long, op: PendingIntent) {
        val show = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val am = am(ctx)
        try {
            if (canScheduleExact(ctx)) am.setAlarmClock(AlarmManager.AlarmClockInfo(triggerAt, show), op)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, op) // dégradé, signalé dans l'interface
        } catch (e: SecurityException) {
            Log.e(TAG, "Alarme exacte refusée, repli inexact", e)
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, op)
        }
    }

    private fun cancel(ctx: Context, id: Int, snooze: Boolean) {
        operation(ctx, id, snooze, PendingIntent.FLAG_NO_CREATE)?.let { am(ctx).cancel(it); it.cancel() }
    }

    fun cancelAlarm(ctx: Context, id: Int) {
        cancel(ctx, id, false)
        cancel(ctx, id, true)
    }

    /** Point d'entrée unique : recalcule et reprogramme tout (démarrage, boot, changement d'heure, modification…). */
    @Synchronized
    fun rescheduleAll(ctx: Context) {
        val store = ctx.reveil.store
        val now = ZonedDateTime.now()
        val nowMs = now.toInstant().toEpochMilli()
        val data = store.update { d ->
            d.copy(snoozes = d.snoozes.filter { s ->
                s.triggerAtMillis > nowMs - STALE_SNOOZE_MS &&
                    (s.alarmId == TEST_ID || d.alarms.any { it.id == s.alarmId })
            })
        }
        for (a in data.alarms) {
            val next = NextOccurrence.nextForAlarm(a, data, now)
            if (next == null) {
                cancel(ctx, a.id, false)
            } else {
                val at = next.toInstant().toEpochMilli()
                operation(ctx, a.id, false, PendingIntent.FLAG_UPDATE_CURRENT) { putExtra(EXTRA_OCCURRENCE, at) }
                    ?.let { setClock(ctx, at, it) }
            }
            if (data.snoozes.none { it.alarmId == a.id }) cancel(ctx, a.id, true)
        }
        for (s in data.snoozes) {
            val at = maxOf(s.triggerAtMillis, nowMs + 5_000)
            operation(ctx, s.alarmId, true, PendingIntent.FLAG_UPDATE_CURRENT) { putExtra(EXTRA_SNOOZE_COUNT, s.count) }
                ?.let { setClock(ctx, at, it) }
        }
        NextAlarmDisplay.refresh(ctx, data)
    }

    fun snooze(ctx: Context, alarmId: Int, newCount: Int, minutes: Int) {
        val at = System.currentTimeMillis() + minutes * 60_000L
        ctx.reveil.store.update { d ->
            d.copy(snoozes = d.snoozes.filter { it.alarmId != alarmId } + Snooze(alarmId, newCount, at))
        }
        rescheduleAll(ctx)
    }

    fun clearSnooze(ctx: Context, alarmId: Int) {
        ctx.reveil.store.update { d -> d.copy(snoozes = d.snoozes.filter { it.alarmId != alarmId }) }
        cancel(ctx, alarmId, true)
    }

    /** Réveil de test réel (même chemin qu'une vraie alarme). */
    fun scheduleTest(ctx: Context, delaySeconds: Int) {
        val at = System.currentTimeMillis() + delaySeconds * 1000L
        operation(ctx, TEST_ID, false, PendingIntent.FLAG_UPDATE_CURRENT) { putExtra(EXTRA_OCCURRENCE, at) }
            ?.let { setClock(ctx, at, it) }
    }
}
