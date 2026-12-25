package fr.reveil.app.domain

import fr.reveil.app.model.AppData
import fr.reveil.app.model.CalendarException
import fr.reveil.app.model.ExceptionKind
import fr.reveil.app.model.ScheduleMode
import fr.reveil.app.model.Snooze
import java.time.Instant
import java.time.ZonedDateTime

const val SKIP_ONCE_LABEL = "Sautée une fois"

/** La sonnerie visée par un bouton : [at] permet d'ignorer un bouton périmé ou touché deux fois. */
data class RingTarget(val alarmId: Int, val snoozed: Boolean, val at: Long)

/** Actions (pures) sur le prochain réveil : ignorer, décaler, rétablir. Une cible périmée laisse les données inchangées. */
object UpcomingActions {
    private fun nextMillis(d: AppData, id: Int, now: ZonedDateTime): Long? =
        d.alarms.firstOrNull { it.id == id }?.let { NextOccurrence.nextForAlarm(it, d, now) }?.toInstant()?.toEpochMilli()

    fun isCurrent(d: AppData, t: RingTarget, now: ZonedDateTime): Boolean =
        t.at > now.toInstant().toEpochMilli() &&
            if (t.snoozed) d.snoozes.any { it.alarmId == t.alarmId && it.triggerAtMillis == t.at } else nextMillis(d, t.alarmId, now) == t.at

    /** Saute uniquement cette sonnerie ; une alarme « une fois » est désactivée. */
    fun skip(d: AppData, t: RingTarget, now: ZonedDateTime): AppData {
        if (!isCurrent(d, t, now)) return d
        if (t.snoozed) return d.copy(snoozes = d.snoozes.filter { it.alarmId != t.alarmId })
        if (d.alarms.first { it.id == t.alarmId }.mode == ScheduleMode.ONCE)
            return d.copy(alarms = d.alarms.map { if (it.id == t.alarmId) it.copy(enabled = false) else it })
        val day = dayOf(t, now)
        val s = d.copy(exceptions = d.exceptions + CalendarException(now.toInstant().toEpochMilli(), SKIP_ONCE_LABEL, day, day, ExceptionKind.SKIP, t.alarmId))
        // Jour forcé : « forcer » l'emporte sur l'exception ; l'occurrence est alors notée comme déjà traitée.
        return if (nextMillis(s, t.alarmId, now) == t.at) d.copy(lastFired = d.lastFired + (t.alarmId to t.at)) else s
    }

    /** Repousse uniquement cette sonnerie. « Une fois » : son heure change ; sinon, sonnerie ponctuelle (relance n° 0). */
    fun postpone(d: AppData, t: RingTarget, minutes: Int, now: ZonedDateTime): AppData {
        if (!isCurrent(d, t, now)) return d
        val at = t.at + minutes * 60_000L
        val a = d.alarms.firstOrNull { it.id == t.alarmId }
        if (!t.snoozed && a?.mode == ScheduleMode.ONCE) {
            val z = Instant.ofEpochMilli(at).atZone(now.zone)
            val moved = d.copy(alarms = d.alarms.map {
                if (it.id == a.id) it.copy(minuteOfDay = z.hour * 60 + z.minute, onceDate = z.toLocalDate().toString()) else it
            })
            if (nextMillis(moved, a.id, now) == at) return moved
        }
        val count = if (t.snoozed) d.snoozes.first { it.alarmId == t.alarmId }.count else 0
        val s = skip(d, t, now)
        return s.copy(snoozes = s.snoozes.filter { it.alarmId != t.alarmId } + Snooze(t.alarmId, count, at))
    }

    /** Annule [skip]. [count] = numéro de la relance ignorée. */
    fun restore(d: AppData, t: RingTarget, count: Int, now: ZonedDateTime): AppData {
        if (t.at <= now.toInstant().toEpochMilli()) return d
        if (t.snoozed) return d.copy(snoozes = d.snoozes.filter { it.alarmId != t.alarmId } + Snooze(t.alarmId, count, t.at))
        val day = dayOf(t, now)
        return d.copy(
            alarms = d.alarms.map { if (it.id == t.alarmId && it.mode == ScheduleMode.ONCE) it.copy(enabled = true) else it },
            exceptions = d.exceptions.filterNot { it.alarmId == t.alarmId && it.label == SKIP_ONCE_LABEL && it.start == day },
            lastFired = if (d.lastFired[t.alarmId] == t.at) d.lastFired - t.alarmId else d.lastFired,
        )
    }

    /**
     * Annule la dernière action de l'accueil (sauter ou décaler) sur l'alarme [id], d'après l'état [before].
     * Seuls les champs touchés par ces actions sont remis : une modification faite entre-temps ailleurs est conservée.
     */
    fun undo(d: AppData, before: AppData, id: Int): AppData {
        val last = before.lastFired[id]
        val old = before.alarms.firstOrNull { it.id == id }
        return d.copy(
            alarms = if (old == null || old.mode != ScheduleMode.ONCE) d.alarms else d.alarms.map {
                if (it.id == id) it.copy(enabled = old.enabled, minuteOfDay = old.minuteOfDay, onceDate = old.onceDate) else it
            },
            exceptions = d.exceptions.filterNot { it.alarmId == id && it.label == SKIP_ONCE_LABEL } +
                before.exceptions.filter { it.alarmId == id && it.label == SKIP_ONCE_LABEL },
            snoozes = d.snoozes.filter { it.alarmId != id } + before.snoozes.filter { it.alarmId == id },
            lastFired = if (last == null) d.lastFired - id else d.lastFired + (id to last),
        )
    }

    private fun dayOf(t: RingTarget, now: ZonedDateTime) = Instant.ofEpochMilli(t.at).atZone(now.zone).toLocalDate().toString()
}

/** Sonnerie décalée par l'utilisateur (relance n° 0), et non relance après une sonnerie. */
fun AppData.isPostponed(alarmId: Int): Boolean = snoozes.any { it.alarmId == alarmId && it.count == 0 }
