package fr.reveil.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import fr.reveil.app.model.ScheduleMode
import fr.reveil.app.reveil

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(AlarmScheduler.EXTRA_ID, Int.MIN_VALUE)
        if (id == Int.MIN_VALUE) return
        val store = context.reveil.store
        when (intent.action) {
            AlarmScheduler.ACTION_FIRE -> {
                // 1) Sonner immédiatement, 2) seulement ensuite mettre à jour l'état.
                AlarmService.start(context, id, snoozeCount = 0)
                if (id == AlarmScheduler.TEST_ID) return
                val occurrence = intent.getLongExtra(AlarmScheduler.EXTRA_OCCURRENCE, System.currentTimeMillis())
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
            AlarmScheduler.ACTION_SNOOZE_FIRE -> {
                val count = intent.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_COUNT, 1)
                AlarmService.start(context, id, count)
                store.update { d -> d.copy(snoozes = d.snoozes.filter { it.alarmId != id }) }
                AlarmScheduler.rescheduleAll(context)
            }
            else -> Log.w("AlarmReceiver", "Action inconnue ${intent.action}")
        }
    }
}

/** Redémarrage, mise à jour de l'app, changement d'heure ou de fuseau : tout est reprogrammé. */
class SystemEventsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Log.i("SystemEvents", "Reprogrammation après ${intent.action}")
        AlarmScheduler.rescheduleAll(context)
    }
}
