package fr.reveil.app.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import fr.reveil.app.domain.Format
import fr.reveil.app.domain.NextOccurrence
import fr.reveil.app.model.AppData
import fr.reveil.app.model.Snooze
import fr.reveil.app.reveil
import fr.reveil.app.ui.MainActivity
import java.time.ZonedDateTime

/** Programme les alarmes via AlarmManager.setAlarmClock (non différé par le mode Doze). */
object AlarmScheduler {
    private const val TAG = "AlarmScheduler"
    const val ACTION_FIRE = "fr.reveil.app.FIRE"
    const val ACTION_SNOOZE_FIRE = "fr.reveil.app.SNOOZE_FIRE"
    const val ACTION_BACKUP_FIRE = "fr.reveil.app.BACKUP_FIRE"
    const val ACTION_TIMER = "fr.reveil.app.TIMER"
    const val ACTION_TIMER_START = "fr.reveil.app.TIMER_START"
    const val ACTION_TIMER_PAUSE = "fr.reveil.app.TIMER_PAUSE"
    const val ACTION_TIMER_RESET = "fr.reveil.app.TIMER_RESET"
    const val ACTION_TIMER_ADD = "fr.reveil.app.TIMER_ADD"
    const val ACTION_REFRESH = "fr.reveil.app.REFRESH"
    const val ACTION_SKIP_NEXT = "fr.reveil.app.SKIP_NEXT"
    const val ACTION_POSTPONE = "fr.reveil.app.POSTPONE"
    const val ACTION_CANCEL_TEST = "fr.reveil.app.CANCEL_TEST"
    const val ACTION_MOVE = "fr.reveil.app.MOVE"
    const val ACTION_RESTORE = "fr.reveil.app.RESTORE"
    const val ACTION_SNOOZE_BACKUP = "fr.reveil.app.SNOOZE_BACKUP"
    private const val SNOOZE_BACKUP_OFFSET = 8_000_000
    const val ACTION_SUNRISE = "fr.reveil.app.SUNRISE"
    private const val SUNRISE_CODE = 7_000_000
    const val EXTRA_SKIP_SNOOZE = "skipSnooze"
    const val ACTION_SW_SIGNAL = "fr.reveil.app.SW_SIGNAL"
    const val SW_RING_ID = -900
    const val ACTION_SW_TOGGLE = "fr.reveil.app.SW_TOGGLE"
    const val ACTION_SW_LAP = "fr.reveil.app.SW_LAP"
    const val ACTION_SW_RESET = "fr.reveil.app.SW_RESET"
    private const val SW_CODE = 6_000_000
    /** Les sonneries de minuteur utilisent l'identifiant -1000 - id du minuteur. */
    const val TIMER_RING_BASE = -1000
    private const val BACKUP_OFFSET = 3_000_000
    private const val TIMER_OFFSET = 5_000_000
    private const val REFRESH_CODE = 4_000_000
    private const val BACKUP_DELAY_MS = 45_000L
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

    private fun generic(ctx: Context, action: String, code: Int, flags: Int, extras: Intent.() -> Unit = {}): PendingIntent? =
        PendingIntent.getBroadcast(
            ctx, code, Intent(ctx, AlarmReceiver::class.java).setAction(action).apply(extras), flags or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun cancelGeneric(ctx: Context, action: String, code: Int) {
        generic(ctx, action, code, PendingIntent.FLAG_NO_CREATE)?.let { am(ctx).cancel(it); it.cancel() }
    }

    /** Mécanisme indépendant (setExactAndAllowWhileIdle) qui sert de secours à setAlarmClock. */
    private fun setBackup(ctx: Context, at: Long, op: PendingIntent) {
        val am = am(ctx)
        try {
            if (canScheduleExact(ctx)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, op)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, op)
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, op)
        }
    }

    /** Diagnostic : l'alarme est-elle bien enregistrée auprès du système ? */
    fun isRegistered(ctx: Context, id: Int): Boolean = operation(ctx, id, false, PendingIntent.FLAG_NO_CREATE) != null
    fun isBackupRegistered(ctx: Context, id: Int): Boolean = generic(ctx, ACTION_BACKUP_FIRE, BACKUP_OFFSET + id, PendingIntent.FLAG_NO_CREATE) != null
    fun systemNextAlarmMillis(ctx: Context): Long? = am(ctx).nextAlarmClock?.triggerTime

    fun timerRingId(timerId: Int) = TIMER_RING_BASE - timerId
    fun isTimerRing(id: Int) = id <= TIMER_RING_BASE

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
                // Secours : si l'alarme principale n'a pas sonné 45 s plus tard, ce second déclencheur prend le relais.
                generic(ctx, ACTION_BACKUP_FIRE, BACKUP_OFFSET + a.id, PendingIntent.FLAG_UPDATE_CURRENT) {
                    putExtra(EXTRA_ID, a.id); putExtra(EXTRA_OCCURRENCE, at)
                }?.let { setBackup(ctx, at + BACKUP_DELAY_MS, it) }
            }
            if (next == null) cancelGeneric(ctx, ACTION_BACKUP_FIRE, BACKUP_OFFSET + a.id)
            if (data.snoozes.none { it.alarmId == a.id }) {
                cancel(ctx, a.id, true)
                cancelGeneric(ctx, ACTION_SNOOZE_BACKUP, SNOOZE_BACKUP_OFFSET + a.id)
            }
        }
        for (s in data.snoozes) {
            val at = maxOf(s.triggerAtMillis, nowMs + 5_000)
            operation(ctx, s.alarmId, true, PendingIntent.FLAG_UPDATE_CURRENT) { putExtra(EXTRA_SNOOZE_COUNT, s.count) }
                ?.let { setClock(ctx, at, it) }
            // Même secours que l'alarme principale : une sonnerie décalée doit être aussi fiable.
            generic(ctx, ACTION_SNOOZE_BACKUP, SNOOZE_BACKUP_OFFSET + s.alarmId, PendingIntent.FLAG_UPDATE_CURRENT) {
                putExtra(EXTRA_ID, s.alarmId); putExtra(EXTRA_SNOOZE_COUNT, s.count)
            }?.let { setBackup(ctx, at + BACKUP_DELAY_MS, it) }
        }
        rescheduleTimers(ctx, data, nowMs)
        rescheduleStopwatch(ctx, data, nowMs)
        runCatching { BedtimeScheduler.schedule(ctx, data, now) }
        runCatching { Evening.schedule(ctx, data, now) }
        scheduleRefresh(ctx, data, now)
        runCatching { scheduleSunrise(ctx, data, now) }
        runCatching { StopwatchNotifier.refresh(ctx, data) }
        runCatching { TimerNotifier.refresh(ctx, data) }
        NextAlarmDisplay.refresh(ctx, data)
    }

    private fun rescheduleTimers(ctx: Context, data: AppData, nowMs: Long) {
        for (t in data.timers) {
            val code = TIMER_OFFSET + t.id
            if (!t.running || t.endsAt <= 0L || t.endsAt < nowMs - 10 * 60_000L) { cancelGeneric(ctx, ACTION_TIMER, code); continue }
            val at = maxOf(t.endsAt, nowMs + 3_000)
            generic(ctx, ACTION_TIMER, code, PendingIntent.FLAG_UPDATE_CURRENT) { putExtra(EXTRA_ID, t.id) }?.let { setClock(ctx, at, it) }
        }
    }

    /** Signal sonore du chronomètre (une fois à une durée donnée, ou répété), tant qu'il tourne. */
    private fun rescheduleStopwatch(ctx: Context, data: AppData, nowMs: Long) {
        val s = data.settings
        val sw = data.stopwatch
        if (sw.startedAt <= 0 || s.swSignalSeconds <= 0) { cancelGeneric(ctx, ACTION_SW_SIGNAL, SW_CODE); return }
        val elapsed = sw.accumMs + (nowMs - sw.startedAt)
        val step = s.swSignalSeconds * 1000L
        val nextElapsed = when {
            s.swSignalRepeat -> (elapsed / step + 1) * step
            elapsed < step -> step
            else -> { cancelGeneric(ctx, ACTION_SW_SIGNAL, SW_CODE); return }
        }
        generic(ctx, ACTION_SW_SIGNAL, SW_CODE, PendingIntent.FLAG_UPDATE_CURRENT)?.let { setBackup(ctx, nowMs + (nextElapsed - elapsed), it) }
    }

    /**
     * Notification et widget « prochain réveil » : apparition 24 h avant l'alarme, puis réécriture à minuit,
     * sinon « demain » resterait affiché le jour même.
     */
    private fun scheduleRefresh(ctx: Context, data: AppData, now: ZonedDateTime) {
        val next = NextOccurrence.nextOverall(data, now)?.at
        val nowMs = now.toInstant().toEpochMilli()
        val at = next?.let { n ->
            listOfNotNull(n.toInstant().toEpochMilli() - 24 * 3600_000L, Format.nextLabelChange(n, now)?.toInstant()?.toEpochMilli())
                .filter { it > nowMs }.minOrNull()
        }
        if (at == null) { cancelGeneric(ctx, ACTION_REFRESH, REFRESH_CODE); return }
        generic(ctx, ACTION_REFRESH, REFRESH_CODE, PendingIntent.FLAG_UPDATE_CURRENT)?.let { setBackup(ctx, at + 1_000, it) }
    }

    /** Lever de soleil : déclencheur séparé, X min avant le prochain réveil (jamais avant une relance). */
    private fun scheduleSunrise(ctx: Context, data: AppData, now: ZonedDateTime) {
        val minutes = data.settings.sunriseMinutes
        val at = NextOccurrence.nextOverall(data, now)?.takeIf { !it.snoozed }?.at?.toInstant()?.toEpochMilli()
        val start = at?.minus(minutes * 60_000L)
        if (minutes <= 0 || at == null || start == null || start <= now.toInstant().toEpochMilli()) {
            cancelGeneric(ctx, ACTION_SUNRISE, SUNRISE_CODE); return
        }
        generic(ctx, ACTION_SUNRISE, SUNRISE_CODE, PendingIntent.FLAG_UPDATE_CURRENT) { putExtra(EXTRA_OCCURRENCE, at) }
            ?.let { setBackup(ctx, start, it) }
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
        showTest(ctx, at)
    }

    fun cancelTest(ctx: Context) {
        cancel(ctx, TEST_ID, false)
        showTest(ctx, 0)
    }

    /** Affichage seulement : un échec ici ne doit pas empêcher le test de sonner. */
    fun showTest(ctx: Context, at: Long) {
        runCatching { NextAlarmDisplay.refresh(ctx, ctx.reveil.store.update { it.copy(testAt = at) }) }
    }
}
