package fr.reveil.app

import fr.reveil.app.domain.*
import fr.reveil.app.model.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class EveningCheckTest {
    private val paris = ZoneId.of("Europe/Paris")
    private fun at(d: Int, h: Int, m: Int = 0) = ZonedDateTime.of(2026, 12, d, h, m, 0, 0, paris)
    private fun ZonedDateTime.ms() = toInstant().toEpochMilli()
    private fun ev(t: String, b: ZonedDateTime, allDay: Boolean = false) = DayEvent(1, t, b.ms(), b.plusHours(1).ms(), allDay, 1, "Perso")
    private val work = Alarm(1, label = "Travail", minuteOfDay = 540, skipHolidays = true) // lun.-ven. 09:00
    private val d = AppData(alarms = listOf(work))
    private val evening = at(28, 20) // lundi soir

    @Test fun early_appointment_offers_to_advance_only_that_ring() {
        val n = EveningCheck.check(d, listOf(ev("Réunion", at(29, 14)), ev("Dentiste", at(29, 8))), evening).notice!!
        assertEquals("08:00 Dentiste, mais le réveil sonne à 09:00.", n.text)
        val a = n.advance!!
        assertEquals("Réveil à 07:00", a.label); assertEquals(120, a.minutes)
        val moved = UpcomingActions.postpone(d, a.target, -a.minutes, evening)
        assertEquals(at(29, 7), NextOccurrence.nextOverall(moved, evening)?.at?.withZoneSameInstant(paris))
        assertEquals(at(30, 9), NextOccurrence.nextForAlarm(work, moved, evening)) // le lendemain, heure habituelle
        assertNull(EveningCheck.check(moved, listOf(ev("Dentiste", at(29, 8))), evening).notice) // plus rien à signaler
        val back = UpcomingActions.postpone(moved, RingTarget(1, true, at(29, 7).ms()), a.minutes, evening)
        assertEquals(at(29, 9), NextOccurrence.nextOverall(back, evening)?.at?.withZoneSameInstant(paris))
    }

    @Test fun advancing_a_one_time_alarm_changes_its_time_and_back() {
        val once = AppData(alarms = listOf(Alarm(1, mode = ScheduleMode.ONCE, onceDate = "2026-12-29", minuteOfDay = 540)))
        val a = EveningCheck.check(once, listOf(ev("Train", at(29, 9))), evening).notice!!.advance!!
        val moved = UpcomingActions.postpone(once, a.target, -a.minutes, evening)
        assertEquals(480, moved.alarms.single().minuteOfDay); assertTrue(moved.snoozes.isEmpty())
        assertEquals(once, UpcomingActions.postpone(moved, RingTarget(1, false, at(29, 8).ms()), a.minutes, evening))
    }

    @Test fun preparation_time_counts() {
        val e = listOf(ev("Appel", at(29, 9, 30)))
        assertTrue(EveningCheck.check(d, e, evening).notice!!.text.endsWith("30 min avant."))
        assertNull(EveningCheck.check(d.copy(settings = d.settings.copy(prepMinutes = 30)), e, evening).notice)
    }

    @Test fun nothing_to_say_on_an_ordinary_day() {
        assertNull(EveningCheck.check(d, emptyList(), evening).notice)
        assertNull(EveningCheck.check(d, listOf(ev("Noël", at(29, 1), allDay = true), ev("Bar", at(29, 1)), ev("Repas", at(29, 12))), evening).notice)
        assertNull(EveningCheck.check(d, listOf(ev("Cinéma", at(26, 20))), at(25, 20)).notice) // samedi sans réveil prévu
    }

    @Test fun early_appointment_without_any_alarm() {
        assertEquals("08:00 Match, et aucun réveil n'est prévu le matin.", EveningCheck.check(d, listOf(ev("Match", at(26, 8))), at(25, 20)).notice!!.text)
    }

    @Test fun leave_is_announced_once_and_again_after_a_normal_day() {
        val off = d.withDayState(listOf(28, 29, 30, 31).map { LocalDate.of(2026, 12, it) }, ExceptionKind.SKIP)
        var s = off
        val said = (25..31).filter { day ->
            val r = EveningCheck.check(s, emptyList(), at(day, 20)); s = s.copy(silentTold = r.told); r.notice != null
        }
        assertEquals(listOf(27, 31), said) // dimanche soir (congé) ; jeudi soir (1er janvier, autre raison)
        assertEquals("", EveningCheck.check(s, emptyList(), at(31, 20).plusDays(3)).told) // lundi 4 : ça sonne, on repart de zéro
    }

    @Test fun skipped_ring_is_reminded_but_not_a_postponed_one() {
        val t = RingTarget(1, false, at(29, 9).ms())
        assertEquals("Réveil sauté.", EveningCheck.check(UpcomingActions.skip(d, t, evening), emptyList(), evening).notice!!.text)
        assertNull(EveningCheck.check(UpcomingActions.postpone(d, t, 15, evening), emptyList(), evening).notice)
    }

    @Test fun next_check_is_today_or_tomorrow() {
        assertEquals(at(28, 20), EveningCheck.next(1200, at(28, 9))); assertEquals(at(29, 20), EveningCheck.next(1200, at(28, 20)))
    }
}
