package fr.reveil.app

import fr.reveil.app.domain.*
import fr.reveil.app.model.*
import org.junit.Assert.*
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class UpcomingActionsTest {
    private fun at(d: Int, h: Int, m: Int) = ZonedDateTime.of(2026, 12, d, h, m, 0, 0, ZoneId.of("Europe/Paris"))
    private fun ZonedDateTime.ms() = toInstant().toEpochMilli()
    private val now = at(8, 22, 0)
    private val daily = Alarm(1, weekDays = (1..7).toSet(), minuteOfDay = 7 * 60)
    private val once = Alarm(1, mode = ScheduleMode.ONCE, onceDate = "2026-12-09", minuteOfDay = 7 * 60)
    private val t = RingTarget(1, false, at(9, 7, 0).ms())
    private fun next(d: AppData, n: ZonedDateTime = now) = NextOccurrence.nextOverall(d, n)?.at

    @Test fun skip_then_restore_every_kind() {
        val forced = AppData(alarms = listOf(daily), marks = listOf(DayMark("2026-12-09", ExceptionKind.FORCE)))
        for (d in listOf(AppData(alarms = listOf(daily)), forced)) {
            val s = UpcomingActions.skip(d, t, now)
            assertEquals(at(10, 7, 0), next(s))
            assertEquals(d, UpcomingActions.restore(s, t, 0, now))
        }
        val o = AppData(alarms = listOf(once))
        val s = UpcomingActions.skip(o, t, now)
        assertNull(next(s)); assertEquals(o, UpcomingActions.restore(s, t, 0, now))
    }

    @Test fun double_tap_or_stale_button_changes_nothing() {
        val s = UpcomingActions.skip(AppData(alarms = listOf(daily)), t, now)
        assertEquals(s, UpcomingActions.skip(s, t, now))
        assertEquals(s, UpcomingActions.postpone(s, t, 15, now))
        assertEquals(s, UpcomingActions.restore(s, t, 0, at(9, 7, 1))) // trop tard : inchangé
    }

    @Test fun postpone_recurring_moves_only_this_ring_and_can_repeat() {
        val p = UpcomingActions.postpone(AppData(alarms = listOf(daily)), t, 15, now)
        assertEquals(at(9, 7, 15), next(p)); assertTrue(p.isPostponed(1))
        val p2 = UpcomingActions.postpone(p, RingTarget(1, true, at(9, 7, 15).ms()), 15, now)
        assertEquals(at(9, 7, 30), next(p2))
        assertEquals(at(10, 7, 0), next(p2, at(9, 7, 31))) // l'horaire habituel revient
    }

    @Test fun postpone_once_changes_its_time_even_across_midnight() {
        val p = UpcomingActions.postpone(AppData(alarms = listOf(once)), t, 15, now)
        assertEquals(at(9, 7, 15), next(p)); assertTrue(p.snoozes.isEmpty())
        val late = AppData(alarms = listOf(once.copy(minuteOfDay = 23 * 60 + 50)))
        assertEquals(at(10, 0, 5), next(UpcomingActions.postpone(late, RingTarget(1, false, at(9, 23, 50).ms()), 15, now)))
        // Décalage qui tombe sur un férié exclu : la sonnerie est gardée quand même.
        val eve = AppData(alarms = listOf(once.copy(onceDate = "2026-12-24", minuteOfDay = 23 * 60 + 50, skipHolidays = true)))
        assertEquals(at(25, 0, 5), next(UpcomingActions.postpone(eve, RingTarget(1, false, at(24, 23, 50).ms()), 15, now)))
    }

    @Test fun skip_and_restore_a_real_snooze_keeps_its_number() {
        val d = AppData(alarms = listOf(daily), snoozes = listOf(Snooze(1, 2, at(8, 22, 10).ms())))
        val st = RingTarget(1, true, at(8, 22, 10).ms())
        val s = UpcomingActions.skip(d, st, now)
        assertTrue(s.snoozes.isEmpty()); assertEquals(d, UpcomingActions.restore(s, st, 2, now))
        assertEquals(2, UpcomingActions.postpone(d, st, 15, now).snoozes.single().count)
    }
}
