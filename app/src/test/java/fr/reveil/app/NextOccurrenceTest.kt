package fr.reveil.app

import fr.reveil.app.domain.FrenchHolidays
import fr.reveil.app.domain.NextOccurrence
import fr.reveil.app.model.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class NextOccurrenceTest {
    private val paris = ZoneId.of("Europe/Paris")
    private fun at(y: Int, m: Int, d: Int, h: Int, min: Int, zone: ZoneId = paris) = ZonedDateTime.of(y, m, d, h, min, 0, 0, zone)
    private val m0630 = 6 * 60 + 30
    private fun next(a: Alarm, from: ZonedDateTime, ex: List<CalendarException> = emptyList(), r: HolidayRegion = HolidayRegion.METROPOLE) =
        NextOccurrence.next(a, from, r, ex)
    private val allDays = (1..7).toSet()

    @Test fun once_fires_on_date_then_never() {
        val a = Alarm(1, mode = ScheduleMode.ONCE, onceDate = "2026-12-10", minuteOfDay = m0630)
        assertEquals(at(2026, 12, 10, 6, 30), next(a, at(2026, 12, 8, 12, 0)))
        assertNull(next(a, at(2026, 12, 10, 7, 0)))
    }

    @Test fun daily() {
        val a = Alarm(1, weekDays = allDays, minuteOfDay = m0630)
        assertEquals(at(2026, 12, 9, 6, 30), next(a, at(2026, 12, 8, 7, 0)))
        assertEquals(at(2026, 12, 8, 6, 30), next(a, at(2026, 12, 8, 6, 0)))
    }

    @Test fun weekly_monday_only() {
        val a = Alarm(1, weekDays = setOf(1), minuteOfDay = m0630)
        assertEquals(at(2026, 12, 14, 6, 30), next(a, at(2026, 12, 8, 12, 0))) // mardi -> lundi suivant
    }

    @Test fun even_odd_weeks() {
        val a = Alarm(1, mode = ScheduleMode.EVEN_ODD,
            evenWeek = listOf(DayTime(1, m0630)), oddWeek = listOf(DayTime(1, 7 * 60 + 15)))
        assertEquals(at(2026, 12, 14, 7, 15), next(a, at(2026, 12, 8, 12, 0)))   // semaine 51 impaire
        assertEquals(at(2026, 12, 21, 6, 30), next(a, at(2026, 12, 15, 12, 0)))  // semaine 52 paire
    }

    @Test fun iso_year_boundary_53_then_1_are_both_odd() {
        assertEquals(53, NextOccurrence.isoWeek(LocalDate.of(2026, 12, 29)))
        assertEquals(1, NextOccurrence.isoWeek(LocalDate.of(2027, 1, 4)))
        val a = Alarm(1, mode = ScheduleMode.EVEN_ODD,
            evenWeek = listOf(DayTime(1, m0630)), oddWeek = listOf(DayTime(1, 7 * 60 + 15)))
        assertEquals(at(2027, 1, 4, 7, 15), next(a, at(2026, 12, 29, 12, 0)))
    }

    @Test fun specific_dates() {
        val a = Alarm(1, mode = ScheduleMode.DATES, dates = listOf("2026-12-20", "2027-01-02"), minuteOfDay = m0630)
        assertEquals(at(2026, 12, 20, 6, 30), next(a, at(2026, 12, 8, 0, 0)))
        assertEquals(at(2027, 1, 2, 6, 30), next(a, at(2026, 12, 21, 0, 0)))
    }

    @Test fun easter_and_mobile_holidays() {
        assertEquals(LocalDate.of(2024, 3, 31), FrenchHolidays.easterSunday(2024))
        assertEquals(LocalDate.of(2026, 4, 5), FrenchHolidays.easterSunday(2026))
        assertEquals(LocalDate.of(2027, 3, 28), FrenchHolidays.easterSunday(2027))
        val h = FrenchHolidays.forYear(2026, HolidayRegion.METROPOLE)
        assertTrue(h.containsKey(LocalDate.of(2026, 4, 6)))   // lundi de Pâques
        assertTrue(h.containsKey(LocalDate.of(2026, 5, 14)))  // Ascension
        assertTrue(h.containsKey(LocalDate.of(2026, 5, 25)))  // lundi de Pentecôte
        assertEquals(11, h.size)
        val alsace = FrenchHolidays.forYear(2026, HolidayRegion.ALSACE_MOSELLE)
        assertTrue(alsace.containsKey(LocalDate.of(2026, 4, 3)))   // vendredi saint
        assertTrue(alsace.containsKey(LocalDate.of(2026, 12, 26)))
    }

    @Test fun skip_holidays_option() {
        val a = Alarm(1, weekDays = setOf(1, 2, 3, 4, 5), minuteOfDay = m0630, skipHolidays = true)
        assertEquals(at(2026, 12, 28, 6, 30), next(a, at(2026, 12, 24, 7, 0))) // 25/12 férié (vendredi)
        val b = a.copy(skipHolidays = false)
        assertEquals(at(2026, 12, 25, 6, 30), next(b, at(2026, 12, 24, 7, 0)))
    }

    @Test fun custom_skip_period() {
        val a = Alarm(1, weekDays = setOf(1, 2, 3, 4, 5), minuteOfDay = m0630)
        val ex = CalendarException(1, "Congés", "2026-12-14", "2026-12-18")
        assertEquals(at(2026, 12, 21, 6, 30), next(a, at(2026, 12, 11, 7, 0), listOf(ex)))
    }

    @Test fun force_beats_rule_and_holiday() {
        val a = Alarm(1, weekDays = setOf(1, 2, 3, 4, 5), minuteOfDay = m0630, skipHolidays = true)
        val saturday = CalendarException(1, "", "2026-12-12", "2026-12-12", ExceptionKind.FORCE)
        assertEquals(at(2026, 12, 12, 6, 30), next(a, at(2026, 12, 11, 7, 0), listOf(saturday)))
        val noel = CalendarException(2, "", "2026-12-25", "2026-12-25", ExceptionKind.FORCE)
        assertEquals(at(2026, 12, 25, 6, 30), next(a, at(2026, 12, 24, 7, 0), listOf(noel)))
    }

    @Test fun exception_targets_only_its_alarm() {
        val a = Alarm(1, weekDays = allDays, minuteOfDay = m0630)
        val ex = CalendarException(1, "", "2026-12-09", "2026-12-09", ExceptionKind.SKIP, alarmId = 2)
        assertEquals(at(2026, 12, 9, 6, 30), next(a, at(2026, 12, 8, 7, 0), listOf(ex)))
    }

    @Test fun yearly_exception_across_new_year() {
        val ex = CalendarException(1, "Fêtes", "2020-12-24", "2021-01-02", yearly = true)
        assertTrue(NextOccurrence.covers(ex, LocalDate.of(2026, 12, 31)))
        assertTrue(NextOccurrence.covers(ex, LocalDate.of(2027, 1, 1)))
        assertFalse(NextOccurrence.covers(ex, LocalDate.of(2027, 1, 5)))
    }

    @Test fun yearly_august_skip() {
        val a = Alarm(1, weekDays = setOf(1, 2, 3, 4, 5), minuteOfDay = m0630)
        val ex = CalendarException(1, "Été", "2020-08-01", "2020-08-31", yearly = true)
        assertEquals(at(2027, 9, 1, 6, 30), next(a, at(2027, 7, 30, 7, 0), listOf(ex)))
    }

    @Test fun dst_spring_forward_nonexistent_time_still_rings() {
        val a = Alarm(1, weekDays = allDays, minuteOfDay = 2 * 60 + 30)
        val n = next(a, at(2027, 3, 27, 12, 0))!!
        assertEquals(LocalDate.of(2027, 3, 28), n.toLocalDate())
        assertEquals(3, n.hour)
    }

    @Test fun timezone_change_uses_new_local_time() {
        val a = Alarm(1, weekDays = allDays, minuteOfDay = m0630)
        val ny = ZoneId.of("America/New_York")
        val n = next(a, at(2026, 12, 8, 7, 0, ny))!!
        assertEquals(ny, n.zone); assertEquals(6, n.hour); assertEquals(9, n.dayOfMonth)
    }

    @Test fun no_double_fire_after_clock_set_back() {
        val a = Alarm(1, weekDays = allDays, minuteOfDay = m0630)
        val fired = at(2026, 12, 14, 6, 30).toInstant().toEpochMilli()
        val data = AppData(alarms = listOf(a), lastFired = mapOf(1 to fired))
        assertEquals(at(2026, 12, 15, 6, 30), NextOccurrence.nextForAlarm(a, data, at(2026, 12, 14, 6, 10)))
    }

    @Test fun disabled_alarm_has_no_next() {
        val a = Alarm(1, enabled = false)
        assertNull(NextOccurrence.nextForAlarm(a, AppData(alarms = listOf(a)), at(2026, 12, 8, 7, 0)))
    }

    @Test fun several_alarms_and_snooze_next_overall() {
        val a = Alarm(1, label = "A", weekDays = allDays, minuteOfDay = 7 * 60)
        val b = Alarm(2, label = "B", weekDays = allDays, minuteOfDay = 6 * 60 + 45)
        val now = at(2026, 12, 8, 6, 0)
        val d = AppData(alarms = listOf(a, b))
        assertEquals(2, NextOccurrence.nextOverall(d, now)!!.alarmId)
        val snooze = Snooze(1, 1, at(2026, 12, 8, 6, 10).toInstant().toEpochMilli())
        val o = NextOccurrence.nextOverall(d.copy(snoozes = listOf(snooze)), now)!!
        assertEquals(1, o.alarmId); assertTrue(o.snoozed)
    }

    // Cas réel du 24/12/2026 : réveil « une fois » à 9 h resté muet car le jour était marqué en congé.
    private val once9 = Alarm(1, mode = ScheduleMode.ONCE, onceDate = "2026-12-24", minuteOfDay = 9 * 60, skipHolidays = true)
    private val eve = at(2026, 12, 23, 22, 38)

    @Test fun once_rings_during_leave_and_agenda_absence() {
        val d = AppData(alarms = listOf(once9), marks = listOf(DayMark("2026-12-24", ExceptionKind.SKIP)),
            calendarSkips = listOf(CalendarSkip("2026-12-24", "Congé")),
            exceptions = listOf(CalendarException(1, "Fêtes", "2026-12-20", "2027-01-03")))
        assertEquals(at(2026, 12, 24, 9, 0), NextOccurrence.nextForAlarm(once9, d, eve))
        val weekly = Alarm(2, weekDays = allDays, minuteOfDay = 9 * 60)
        assertEquals(at(2027, 1, 4, 9, 0), NextOccurrence.nextForAlarm(weekly, d, eve)) // les autres respectent les congés
    }

    @Test fun once_still_obeys_its_own_exception_and_holiday_option() {
        val own = CalendarException(1, "Perso", "2026-12-24", "2026-12-24", alarmId = 1)
        assertNull(next(once9, eve, listOf(own)))
        assertTrue(NextOccurrence.blockedReason(once9, eve, HolidayRegion.METROPOLE, listOf(own)).startsWith("« Perso » le "))
        val noel = once9.copy(onceDate = "2026-12-25")
        assertNull(next(noel, eve))
        assertTrue(NextOccurrence.blockedReason(noel, eve, HolidayRegion.METROPOLE, emptyList()).startsWith("jour férié (Noël) le "))
    }

    @Test fun blocked_reason_for_past_blocked_and_empty_schedules() {
        fun why(a: Alarm, ex: List<CalendarException> = emptyList()) = NextOccurrence.blockedReason(a, eve, HolidayRegion.METROPOLE, ex)
        assertEquals("date passée", why(once9.copy(onceDate = "2026-12-01")))
        assertEquals("aucun jour prévu", why(Alarm(1, weekDays = emptySet())))
        val dates = Alarm(1, mode = ScheduleMode.DATES, dates = listOf("2026-12-24"))
        assertTrue(why(dates, listOf(CalendarException(1, "Congé", "2026-12-24", "2026-12-24"))).startsWith("« Congé » le "))
    }

    @Test fun empty_weekly_never_rings() {
        assertNull(next(Alarm(1, weekDays = emptySet()), at(2026, 12, 8, 7, 0)))
    }
}
