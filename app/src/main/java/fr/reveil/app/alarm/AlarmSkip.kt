package fr.reveil.app.alarm

import android.content.Context
import fr.reveil.app.data.AutoBackup
import fr.reveil.app.data.EventLog
import fr.reveil.app.domain.NextOccurrence
import fr.reveil.app.model.CalendarException
import fr.reveil.app.model.ExceptionKind
import fr.reveil.app.model.ScheduleMode
import fr.reveil.app.reveil
import fr.reveil.app.ui.SKIP_ONCE_LABEL
import java.time.ZonedDateTime

/** « Ignorer » : saute uniquement la prochaine sonnerie ; l'alarme reprend normalement à l'occurrence suivante. */
object AlarmSkip {
    /** Retourne true si une occurrence a été sautée. Une alarme « une fois » est simplement désactivée. */
    fun skipNext(ctx: Context, id: Int): Boolean {
        val store = ctx.reveil.store
        val d0 = store.data.value
        val a = d0.alarms.firstOrNull { it.id == id } ?: return false
        val next = NextOccurrence.nextForAlarm(a, d0, ZonedDateTime.now()) ?: return false
        val day = next.toLocalDate().toString()
        store.update { d ->
            if (a.mode == ScheduleMode.ONCE) d.copy(alarms = d.alarms.map { if (it.id == id) it.copy(enabled = false) else it })
            else d.copy(exceptions = d.exceptions + CalendarException(System.currentTimeMillis(), SKIP_ONCE_LABEL, day, day, ExceptionKind.SKIP, id))
        }
        return true
    }

    /** Action du bouton de la notification : ignore la relance en attente, sinon la prochaine occurrence. */
    fun skipUpcoming(ctx: Context, id: Int, snoozed: Boolean) {
        val name = ctx.reveil.store.data.value.alarms.firstOrNull { it.id == id }?.label?.ifBlank { null } ?: "Alarme $id"
        if (snoozed) {
            AlarmScheduler.clearSnooze(ctx, id)
            EventLog.add(ctx, "Relance ignorée (notification) : $name")
        } else if (skipNext(ctx, id)) {
            EventLog.add(ctx, "Prochaine sonnerie ignorée (notification) : $name")
        }
        AlarmScheduler.rescheduleAll(ctx)
        AutoBackup.request(ctx)
    }
}
