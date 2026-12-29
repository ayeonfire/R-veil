package fr.reveil.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import fr.reveil.app.data.CalendarSync
import fr.reveil.app.data.EventLog
import fr.reveil.app.domain.NextOccurrence
import fr.reveil.app.domain.exceptionsFor
import fr.reveil.app.model.ScheduleMode
import fr.reveil.app.reveil
import java.time.Instant
import java.time.ZoneId

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val store = context.reveil.store
        if (intent.action == AlarmScheduler.ACTION_SUNRISE) {
            runCatching { SunriseActivity.notify(context, intent.getLongExtra(AlarmScheduler.EXTRA_OCCURRENCE, 0L)) }
            return
        }
        if (intent.action == AlarmScheduler.ACTION_REFRESH) { AlarmScheduler.rescheduleAll(context); return } // met à jour la notification et programme le prochain rafraîchissement
        if (intent.action == AlarmScheduler.ACTION_SKIP_NEXT) {
            AlarmSkip.target(intent)?.let { AlarmSkip.skipUpcoming(context, it) }
            return
        }
        if (intent.action == AlarmScheduler.ACTION_POSTPONE) { AlarmSkip.target(intent)?.let { AlarmSkip.postpone(context, it) }; return }
        if (intent.action == AlarmScheduler.ACTION_CANCEL_TEST) { AlarmScheduler.cancelTest(context); return }
        if (intent.action == AlarmScheduler.ACTION_MOVE) { Evening.move(context, intent); return }
        if (intent.action == AlarmScheduler.ACTION_RESTORE) { AlarmSkip.restore(context, intent); return }
        when (intent.action) {
            AlarmScheduler.ACTION_SW_TOGGLE -> { StopwatchOps.toggle(context); return }
            AlarmScheduler.ACTION_SW_LAP -> { StopwatchOps.lap(context); return }
            AlarmScheduler.ACTION_SW_RESET -> { StopwatchOps.reset(context); return }
        }
        if (intent.action == AlarmScheduler.ACTION_SW_SIGNAL) {
            AlarmService.start(context, AlarmScheduler.SW_RING_ID, 0)
            AlarmScheduler.rescheduleAll(context) // programme le signal suivant s'il est répété
            return
        }
        val id = intent.getIntExtra(AlarmScheduler.EXTRA_ID, Int.MIN_VALUE)
        if (id == Int.MIN_VALUE) return
        if (TimerNotifier.handle(context, intent.action, id)) return
        when (intent.action) {
            AlarmScheduler.ACTION_TIMER -> {
                val t = store.data.value.timers.firstOrNull { it.id == id }
                AlarmService.start(context, AlarmScheduler.timerRingId(id), 0)
                store.update { d -> d.copy(timers = d.timers.map { if (it.id == id) it.copy(running = false, endsAt = 0, pausedMs = 0) else it }) }
                EventLog.add(context, "Minuteur terminé : ${t?.label?.ifBlank { null } ?: "minuteur $id"}")
                runCatching { TimerNotifier.refresh(context) } // la sonnerie, déjà lancée, a sa propre notification
            }
            AlarmScheduler.ACTION_FIRE, AlarmScheduler.ACTION_BACKUP_FIRE -> {
                val occurrence = intent.getLongExtra(AlarmScheduler.EXTRA_OCCURRENCE, System.currentTimeMillis())
                val backup = intent.action == AlarmScheduler.ACTION_BACKUP_FIRE
                // Le déclencheur de secours ne fait rien si l'alarme principale a déjà sonné.
                if (backup && (store.data.value.lastFired[id] ?: 0L) >= occurrence) return
                // Dernière vérification de l'agenda (congé ajouté tardivement). En cas de doute : on sonne.
                val skip = id != AlarmScheduler.TEST_ID && skippedByCalendar(context, id, occurrence)
                if (!skip) AlarmService.start(context, id, snoozeCount = 0)
                if (id == AlarmScheduler.TEST_ID) { AlarmScheduler.showTest(context, 0); return }
                val name = store.data.value.alarms.firstOrNull { it.id == id }?.label?.ifBlank { null } ?: "Alarme $id"
                EventLog.add(context, if (skip) "Ignorée (agenda) : $name" else (if (backup) "Sonnerie (déclencheur de secours) : $name" else "Sonnerie : $name"))
                store.update { d ->
                    d.copy(
                        lastFired = d.lastFired + (id to occurrence),
                        alarms = d.alarms.map {
                            if (it.id == id && it.mode == ScheduleMode.ONCE) it.copy(enabled = false) else it
                        },
                        snoozes = d.snoozes.filter { it.alarmId != id },
                    )
                }
                AlarmScheduler.rescheduleAll(context)
            }
            AlarmScheduler.ACTION_SNOOZE_FIRE, AlarmScheduler.ACTION_SNOOZE_BACKUP -> {
                // Secours : rien à faire si la relance a déjà sonné (elle est alors retirée des données) ou a été repoussée.
                if (intent.action == AlarmScheduler.ACTION_SNOOZE_BACKUP &&
                    store.data.value.snoozes.none { it.alarmId == id && it.triggerAtMillis <= System.currentTimeMillis() }) return
                val count = intent.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_COUNT, 1)
                AlarmService.start(context, id, count)
                EventLog.add(context, if (count == 0) "Sonnerie décalée qui sonne" else "Relance qui sonne (n°$count)")
                store.update { d -> d.copy(snoozes = d.snoozes.filter { it.alarmId != id }) }
                AlarmScheduler.rescheduleAll(context)
            }
            else -> Log.w("AlarmReceiver", "Action inconnue ${intent.action}")
        }
    }

    private fun skippedByCalendar(ctx: Context, id: Int, occurrence: Long): Boolean = try {
        if (!ctx.reveil.store.data.value.settings.calendarSyncEnabled) false
        else {
            CalendarSync.refresh(ctx)
            val data = ctx.reveil.store.data.value
            val a = data.alarms.firstOrNull { it.id == id }
            if (a == null || !a.followCalendar) false
            else {
                val date = Instant.ofEpochMilli(occurrence).atZone(ZoneId.systemDefault()).toLocalDate()
                NextOccurrence.occurrenceTime(a, date, data.settings.region, data.exceptionsFor(a)) == null
            }
        }
    } catch (e: Exception) {
        Log.w("AlarmReceiver", "Vérification agenda impossible, l'alarme sonne", e)
        false
    }
}

/** Redémarrage, mise à jour de l'app, changement d'heure ou de fuseau : tout est reprogrammé. */
class SystemEventsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Log.i("SystemEvents", "Reprogrammation après ${intent.action}")
        runCatching { CalendarSync.refresh(context) }
        EventLog.add(context, "Reprogrammation : ${intent.action?.substringAfterLast('.')}")
        AlarmScheduler.rescheduleAll(context)
    }
}
