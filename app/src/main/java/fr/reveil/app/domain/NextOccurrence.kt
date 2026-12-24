package fr.reveil.app.domain

import fr.reveil.app.model.Alarm
import fr.reveil.app.model.AppData
import fr.reveil.app.model.CalendarException
import fr.reveil.app.model.ExceptionKind
import fr.reveil.app.model.HolidayRegion
import fr.reveil.app.model.ScheduleMode
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.MonthDay
import java.time.ZonedDateTime
import java.time.temporal.IsoFields

/**
 * Calcul pur (sans Android) des déclenchements.
 *
 * Priorité, du plus fort au plus faible :
 *  1. Exception « forcer » (sonne même un jour férié ou hors règle, à l'heure de base)
 *  2. Exception « ne pas sonner »
 *  3. Jour férié (si l'option est active pour l'alarme)
 *  4. Règle de planification de l'alarme
 * Cas particulier : une alarme « une fois » vise un jour choisi exprès. Les « ne pas sonner » généraux (congés, agenda,
 * exceptions pour toutes les alarmes) ne la bloquent pas ; une exception qui la vise elle seule, oui.
 * Une alarme produit au plus un déclenchement par jour.
 */
object NextOccurrence {
    private const val HORIZON_DAYS = 800L

    fun isoWeek(d: LocalDate): Int = d.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)
    fun isEvenWeek(d: LocalDate): Boolean = isoWeek(d) % 2 == 0
    fun timeOf(minuteOfDay: Int): LocalTime =
        LocalTime.of((minuteOfDay / 60).coerceIn(0, 23), (minuteOfDay % 60).coerceIn(0, 59))

    private fun parseDate(s: String?): LocalDate? = s?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    private fun mondayOf(d: LocalDate): LocalDate = d.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))

    /** « Une semaine sur deux » : alternance continue à partir d'une semaine de référence. */
    fun weekIsOn(a: Alarm, d: LocalDate): Boolean {
        if (!a.everyOtherWeek) return true
        val ref = parseDate(a.weekRefDate) ?: return true
        val weeks = java.time.temporal.ChronoUnit.WEEKS.between(mondayOf(ref), mondayOf(d))
        return Math.floorMod(weeks, 2L) == 0L
    }

    fun ruleTime(a: Alarm, d: LocalDate): LocalTime? {
        val dow = d.dayOfWeek.value
        return when (a.mode) {
            ScheduleMode.ONCE -> if (parseDate(a.onceDate) == d) timeOf(a.minuteOfDay) else null
            ScheduleMode.WEEKLY -> if (dow in a.weekDays && weekIsOn(a, d)) timeOf(a.minuteOfDay) else null
            ScheduleMode.EVEN_ODD -> (if (isEvenWeek(d)) a.evenWeek else a.oddWeek)
                .firstOrNull { it.day == dow }?.let { timeOf(it.minuteOfDay) }
            ScheduleMode.DATES -> if (a.dates.any { parseDate(it) == d }) timeOf(a.minuteOfDay) else null
        }
    }

    fun covers(e: CalendarException, d: LocalDate): Boolean {
        val s = parseDate(e.start) ?: return false
        val end = parseDate(e.end) ?: s
        if (!e.yearly) return !d.isBefore(s) && !d.isAfter(end)
        val md = MonthDay.from(d)
        val ms = MonthDay.from(s)
        val me = MonthDay.from(end)
        return if (!ms.isAfter(me)) !md.isBefore(ms) && !md.isAfter(me)
        else !md.isBefore(ms) || !md.isAfter(me) // période à cheval sur le nouvel an
    }

    /** L'exception concerne-t-elle cette alarme (indépendamment de la date) ? */
    fun concerns(e: CalendarException, a: Alarm): Boolean =
        if (e.alarmId != null) e.alarmId == a.id
        else e.kind == ExceptionKind.FORCE || a.mode != ScheduleMode.ONCE

    fun occurrenceTime(
        a: Alarm, d: LocalDate, region: HolidayRegion, exceptions: List<CalendarException>,
    ): LocalTime? {
        val applicable = exceptions.filter { concerns(it, a) && covers(it, d) }
        if (applicable.any { it.kind == ExceptionKind.FORCE }) return ruleTime(a, d) ?: timeOf(a.minuteOfDay)
        if (applicable.any { it.kind == ExceptionKind.SKIP }) return null
        val t = ruleTime(a, d) ?: return null
        if (a.skipHolidays && FrenchHolidays.nameOf(d, region) != null) return null
        return t
    }

    /** Premier déclenchement strictement après [from] (sans tenir compte de « enabled »). */
    fun next(
        a: Alarm, from: ZonedDateTime, region: HolidayRegion, exceptions: List<CalendarException>,
    ): ZonedDateTime? {
        var d = from.toLocalDate()
        val last = d.plusDays(HORIZON_DAYS)
        while (!d.isAfter(last)) {
            val t = occurrenceTime(a, d, region, exceptions)
            if (t != null) {
                // ZonedDateTime.of décale automatiquement une heure inexistante (passage à l'heure d'été).
                val z = ZonedDateTime.of(d, t, from.zone)
                if (z.isAfter(from)) return z
            }
            d = d.plusDays(1)
        }
        return null
    }

    /** Prochain déclenchement réel : alarme active, et jamais avant ou sur une occurrence déjà déclenchée. */
    fun nextForAlarm(a: Alarm, data: AppData, now: ZonedDateTime): ZonedDateTime? {
        if (!a.enabled) return null
        val last = data.lastFired[a.id]
        val from = if (last != null && last > now.toInstant().toEpochMilli())
            ZonedDateTime.ofInstant(Instant.ofEpochMilli(last), now.zone) else now
        return next(a, from, data.settings.region, data.exceptionsFor(a))
    }

    /** Raison à afficher quand aucun déclenchement n'est à venir (voir [next]) : premier jour prévu mais bloqué, sinon planning épuisé. */
    fun blockedReason(a: Alarm, from: ZonedDateTime, region: HolidayRegion, exceptions: List<CalendarException>): String {
        val start = from.toLocalDate()
        for (i in 0..HORIZON_DAYS) {
            val d = start.plusDays(i)
            val t = ruleTime(a, d) ?: continue
            if (!ZonedDateTime.of(d, t, from.zone).isAfter(from)) continue
            val day = Format.shortDate(d)
            exceptions.firstOrNull { it.kind == ExceptionKind.SKIP && concerns(it, a) && covers(it, d) }
                ?.let { return "« ${it.label.ifBlank { "Exception" }} » le $day" }
            if (a.skipHolidays) FrenchHolidays.nameOf(d, region)?.let { return "jour férié ($it) le $day" }
        }
        return if (a.mode == ScheduleMode.ONCE || a.mode == ScheduleMode.DATES) "date passée" else "aucun jour prévu"
    }

    data class Upcoming(val at: ZonedDateTime, val alarmId: Int, val label: String, val snoozed: Boolean)

    fun nextOverall(data: AppData, now: ZonedDateTime): Upcoming? {
        val nowMs = now.toInstant().toEpochMilli()
        val fromAlarms = data.alarms.mapNotNull { a ->
            nextForAlarm(a, data, now)?.let { Upcoming(it, a.id, a.label, false) }
        }
        val fromSnoozes = data.snoozes.filter { it.triggerAtMillis > nowMs }.map { s ->
            Upcoming(
                ZonedDateTime.ofInstant(Instant.ofEpochMilli(s.triggerAtMillis), now.zone),
                s.alarmId, data.alarms.firstOrNull { it.id == s.alarmId }?.label ?: "", true,
            )
        }
        return (fromAlarms + fromSnoozes).minByOrNull { it.at.toInstant() }
    }
}
