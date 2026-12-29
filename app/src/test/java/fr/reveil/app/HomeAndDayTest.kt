package fr.reveil.app

import fr.reveil.app.data.ConfigCodec
import fr.reveil.app.domain.*
import fr.reveil.app.model.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime

class HomeAndDayTest {
    private val paris = ZoneId.of("Europe/Paris")
    private fun at(d: Int, h: Int, m: Int = 0) = ZonedDateTime.of(2026, 12, d, h, m, 0, 0, paris)
    private fun ZonedDateTime.ms() = toInstant().toEpochMilli()
    private fun utcDay(d: Int) = LocalDate.of(2026, 12, d).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    private fun ev(t: String, b: ZonedDateTime, e: ZonedDateTime) = DayEvent(1, t, b.ms(), e.ms(), false, 1, "Perso")
    private val work = Alarm(1, label = "Travail", minuteOfDay = 390, skipHolidays = true)

    @Test fun agenda_keeps_the_day_and_puts_all_day_first() {
        val noel = DayEvent(2, "Noël", utcDay(25), utcDay(26), true, 1, "Fêtes")
        val l = listOf(ev("Film", at(25, 20, 30), at(25, 22)), ev("Repas", at(25, 12, 30), at(25, 16)), noel, ev("Autre jour", at(26, 9), at(26, 10)))
        assertEquals(listOf("Noël", "Repas", "Film"), DayAgenda.on(l, LocalDate.of(2026, 12, 25), paris).map { it.title })
        assertTrue(DayAgenda.on(l, LocalDate.of(2026, 12, 24), paris).isEmpty()) // journée entière : pas de débordement sur la veille
    }

    @Test fun agenda_event_ending_at_midnight_stays_on_its_day_and_night_event_covers_both() {
        val party = ev("Soirée", at(25, 22), at(26, 0))
        assertTrue(DayAgenda.covers(party, LocalDate.of(2026, 12, 25), paris)); assertFalse(DayAgenda.covers(party, LocalDate.of(2026, 12, 26), paris))
        assertTrue(DayAgenda.covers(ev("Garde", at(25, 22), at(26, 6)), LocalDate.of(2026, 12, 26), paris))
    }

    @Test fun day_label_is_rewritten_at_midnight() {
        val ring = at(29, 9)
        assertEquals(at(28, 0), Format.nextLabelChange(ring, at(27, 20))) // devient « demain »
        assertEquals(at(29, 0), Format.nextLabelChange(ring, at(28, 9))) // devient « aujourd'hui »
        assertNull(Format.nextLabelChange(ring, at(29, 0)))
        assertNull(Format.nextLabelChange(at(29, 0), at(28, 9))) // sonne à minuit pile : rien à réécrire avant
        assertEquals("aujourd'hui", Format.dayLabel(ring.toLocalDate(), LocalDate.of(2026, 12, 29)))
    }

    @Test fun ring_screen_keeps_only_what_is_not_over() {
        val l = listOf(ev("Fini", at(29, 7), at(29, 8)), ev("En cours", at(29, 8), at(29, 10)), ev("Repas", at(29, 12), at(29, 13)))
        assertEquals(listOf("En cours", "Repas"), DayAgenda.remaining(l, at(29, 9).ms()).map { it.title })
    }

    @Test fun agenda_summary_hides_what_is_over() {
        val l = listOf(ev("Repas", at(25, 12, 30), at(25, 16)), ev("Appel", at(25, 17), at(25, 18)), ev("Film", at(25, 20, 30), at(25, 22)))
        assertEquals("12:30 Repas, puis 2 événements", DayAgenda.summary(l, at(25, 9).ms(), paris))
        assertEquals("17:00 Appel, puis 1 événement", DayAgenda.summary(l, at(25, 16, 30).ms(), paris))
        assertNull(DayAgenda.summary(l, at(25, 23).ms(), paris))
        assertEquals("12:30 Repas, puis 2 événements", DayAgenda.summary(l, null, paris))
    }

    @Test fun highlighted_event_matches_the_summary() {
        val noel = DayEvent(2, "Noël", utcDay(25), utcDay(26), true, 1, "Fêtes", 1)
        val l = listOf(noel, ev("Repas", at(25, 12, 30), at(25, 16)).copy(color = 2))
        assertEquals(2, DayAgenda.next(l, at(25, 9).ms())?.color)
        assertEquals(1, DayAgenda.next(l, at(25, 17).ms())?.color)
        assertNull(DayAgenda.next(emptyList(), null))
    }

    @Test fun slide_needs_most_of_the_track() {
        assertFalse(SlideStop.reached(0f, 800f, true)) // simple appui
        assertFalse(SlideStop.reached(400f, 800f, true)); assertTrue(SlideStop.reached(570f, 800f, true))
        assertFalse(SlideStop.reached(570f, 800f, false)); assertTrue(SlideStop.reached(750f, 800f, false))
        assertFalse(SlideStop.reached(0f, 0f, true)) // écran pas encore mesuré
    }

    @Test fun switch_thumb_squashes_only_while_moving() {
        for (p in listOf(0f, 1f, -0.1f, 1.1f)) { val (w, h) = Squash.scale(p); assertEquals(1f, w, 0.001f); assertEquals(1f, h, 0.001f) }
        val (w, h) = Squash.scale(0.5f)
        assertTrue(w > 1.3f && h < 0.8f)
        assertTrue(22 * w + 10 < 52) // le curseur étiré tient dans le rail
    }

    @Test fun closest_ring_comes_first_even_when_postponed() {
        val now = at(28, 0)
        val other = Alarm(2, label = "Autre", minuteOfDay = 480)
        val d = AppData(alarms = listOf(other, work))
        fun order(x: AppData) = x.alarms.sortedBy { nextRing(it, x, now) }.map { it.id }
        assertEquals(listOf(1, 2), order(d))
        val postponed = UpcomingActions.postpone(d, RingTarget(1, false, at(28, 6, 30).ms()), 15, now)
        assertEquals(at(28, 6, 45).toInstant(), nextRing(postponed.alarms.first { it.id == 1 }, postponed, now))
        assertEquals(listOf(1, 2), order(postponed))
        val skipped = UpcomingActions.skip(d, RingTarget(1, false, at(28, 6, 30).ms()), now)
        assertEquals(listOf(2, 1), order(skipped)) // sauté : l'autre passe devant
        assertNull(nextRing(work.copy(enabled = false), d, now))
    }

    @Test fun silent_day_says_why() {
        val noel = LocalDate.of(2026, 12, 25)
        val d = AppData(alarms = listOf(work))
        assertEquals("Noël, férié", silentReason(d, noel))
        assertNull(silentReason(d, LocalDate.of(2026, 12, 24))) // il sonne
        assertNull(silentReason(d, LocalDate.of(2026, 12, 26))) // samedi : rien n'était prévu
        assertNull(silentReason(d.withDayState(listOf(noel), ExceptionKind.FORCE), noel))
        assertEquals("Congé", silentReason(d.withDayState(listOf(LocalDate.of(2026, 12, 24)), ExceptionKind.SKIP), LocalDate.of(2026, 12, 24)))
    }

    @Test fun day_state_replaces_and_clears() {
        val days = listOf(LocalDate.of(2027, 1, 18), LocalDate.of(2027, 1, 19))
        val leave = AppData().withDayState(days, ExceptionKind.SKIP)
        assertEquals(2, leave.marks.size)
        val mixed = leave.withDayState(days.take(1), ExceptionKind.FORCE)
        assertEquals(listOf(ExceptionKind.FORCE, ExceptionKind.SKIP), mixed.marks.map { it.kind })
        assertTrue(mixed.withDayState(days, null).marks.isEmpty())
    }

    @Test fun undo_restores_the_ring_after_skip_or_postpone() {
        val now = at(28, 0)
        val once = Alarm(1, mode = ScheduleMode.ONCE, onceDate = "2026-12-28", minuteOfDay = 390)
        val forced = AppData(alarms = listOf(work)).withDayState(listOf(LocalDate.of(2026, 12, 28)), ExceptionKind.FORCE)
        for (d in listOf(AppData(alarms = listOf(work)), AppData(alarms = listOf(once)), forced)) {
            val t = RingTarget(1, false, at(28, 6, 30).ms())
            for (done in listOf(UpcomingActions.skip(d, t, now), UpcomingActions.postpone(d, t, 15, now))) {
                assertNotEquals(at(28, 6, 30), NextOccurrence.nextOverall(done, now)?.at)
                assertEquals(d, UpcomingActions.undo(done, d, 1))
            }
        }
    }

    @Test fun undo_keeps_a_change_made_in_between() {
        val now = at(28, 0)
        val d = AppData(alarms = listOf(work))
        val s = UpcomingActions.skip(d, RingTarget(1, false, at(28, 6, 30).ms()), now)
        val edited = s.copy(alarms = listOf(work.copy(minuteOfDay = 420)))
        assertEquals(420, UpcomingActions.undo(edited, d, 1).alarms.single().minuteOfDay)
    }

    @Test fun showing_a_calendar_never_silences_an_alarm() {
        val now = at(28, 0)
        val d = AppData(alarms = listOf(work))
        val shown = d.copy(settings = d.settings.copy(dayCalendars = setOf(1L, 2L), showDayOnHome = true))
        assertEquals(NextOccurrence.nextOverall(d, now), NextOccurrence.nextOverall(shown, now))
    }

    @Test fun config_from_1_20_opens_with_the_new_defaults() {
        val s = ConfigCodec.decode("""{"version":1,"alarms":[{"id":1}],"settings":{"accentHex":"#CE6A6B"}}""").settings
        assertEquals(Ambiance.EPUREE, s.ambiance); assertNull(s.dayCalendars); assertTrue(s.showDayOnHome); assertEquals("#CE6A6B", s.accentHex)
    }

    @Test fun sky_is_dark_enough_for_text_at_any_hour() {
        for (m in listOf<Int?>(null) + (0..1439).toList()) for (c in Sky.stops(m)) {
            assertTrue(Contrast.ratio(0xFFFFFF, c) >= Contrast.TEXT); assertTrue(Contrast.ratio(0xD3D8E8, c) >= Contrast.TEXT)
        }
    }
}
