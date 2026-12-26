package fr.reveil.app.domain

import fr.reveil.app.model.Alarm
import fr.reveil.app.model.AppData
import fr.reveil.app.model.DayMark
import fr.reveil.app.model.ExceptionKind
import java.time.Instant
import java.time.LocalDate
import java.time.ZonedDateTime

/** Pourquoi aucun réveil ne sonne [day] alors que la planification en prévoyait un ; null si tout est normal. */
fun silentReason(d: AppData, day: LocalDate): String? {
    val on = d.alarms.filter { it.enabled }
    if (on.any { NextOccurrence.occurrenceTime(it, day, d.settings.region, d.exceptionsFor(it)) != null }) return null
    val planned = on.firstOrNull { NextOccurrence.ruleTime(it, day) != null } ?: return null
    val ex = d.exceptionsFor(planned).firstOrNull {
        it.kind == ExceptionKind.SKIP && NextOccurrence.concerns(it, planned) && NextOccurrence.covers(it, day)
    }
    if (ex != null) return if (ex.label == SKIP_ONCE_LABEL) "réveil sauté" else ex.label.ifBlank { "exception" }
    return FrenchHolidays.nameOf(day, d.settings.region)?.let { "$it, férié" }
}

/** Prochaine sonnerie réelle de cette alarme, report ou relance en attente compris ; sert au classement de l'accueil. */
fun nextRing(a: Alarm, d: AppData, now: ZonedDateTime): Instant? = listOfNotNull(
    NextOccurrence.nextForAlarm(a, d, now)?.toInstant(),
    d.snoozes.filter { it.alarmId == a.id }.map { Instant.ofEpochMilli(it.triggerAtMillis) }.filter { it.isAfter(now.toInstant()) }.minOrNull(),
).minOrNull()

/** Marque ces jours comme congé (SKIP) ou jour forcé (FORCE) ; null = retour aux règles normales. */
fun AppData.withDayState(dates: Collection<LocalDate>, kind: ExceptionKind?): AppData {
    val ds = dates.map { it.toString() }.toSet()
    val kept = marks.filterNot { it.date in ds }
    return copy(marks = if (kind == null) kept else (kept + ds.map { DayMark(it, kind) }).sortedBy { it.date })
}
