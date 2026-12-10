package fr.reveil.app

import fr.reveil.app.data.ConfigCodec
import fr.reveil.app.domain.DataValidator
import fr.reveil.app.domain.SnoozePolicy
import fr.reveil.app.domain.VolumeRamp
import fr.reveil.app.model.*
import org.junit.Assert.*
import org.junit.Test

class PoliciesTest {
    @Test fun snooze_limit_and_sequence() {
        val a = Alarm(1, minuteOfDay = 6 * 60 + 30, snoozeMinutes = 10, snoozeMax = 3)
        assertTrue(SnoozePolicy.canSnooze(a, 0)); assertTrue(SnoozePolicy.canSnooze(a, 2))
        assertFalse(SnoozePolicy.canSnooze(a, 3))
        assertEquals(listOf(390, 400, 410, 420), SnoozePolicy.ringTimes(a)) // 06:30 06:40 06:50 07:00
    }

    @Test fun snooze_disabled() {
        assertFalse(SnoozePolicy.canSnooze(Alarm(1, snoozeEnabled = false), 0))
        assertEquals(listOf(420), SnoozePolicy.ringTimes(Alarm(1, snoozeEnabled = false)))
    }

    @Test fun keep_ringing_blocks_auto_stop_after_last() {
        val a = Alarm(1, snoozeMax = 1, afterLastSnooze = AfterLastSnooze.KEEP_RINGING)
        assertTrue(SnoozePolicy.autoStopAllowed(a, 0))
        assertFalse(SnoozePolicy.autoStopAllowed(a, 1))
        assertTrue(SnoozePolicy.autoStopAllowed(a.copy(afterLastSnooze = AfterLastSnooze.AUTO_STOP), 1))
    }

    @Test fun volume_ramp_linear() {
        val a = Alarm(1, volumeStart = 20, volumeEnd = 100, rampSeconds = 45, curve = RampCurve.LINEAR)
        assertEquals(0.2f, VolumeRamp.level(a, 0), 0.001f)
        assertEquals(0.6f, VolumeRamp.level(a, 22_500), 0.001f)
        assertEquals(1.0f, VolumeRamp.level(a, 45_000), 0.001f)
        assertEquals(1.0f, VolumeRamp.level(a, 999_999), 0.001f)
    }

    @Test fun volume_ramp_shapes_and_zero_duration() {
        val soft = Alarm(1, volumeStart = 0, volumeEnd = 100, rampSeconds = 10, curve = RampCurve.SOFT)
        assertEquals(0.5f, VolumeRamp.level(soft, 5_000), 0.001f)
        val acc = soft.copy(curve = RampCurve.ACCELERATED)
        assertTrue(VolumeRamp.level(acc, 5_000) < 0.2f)
        assertEquals(1f, VolumeRamp.level(soft.copy(rampSeconds = 0), 0), 0.001f)
    }

    @Test fun default_alarm_is_valid() {
        assertTrue(DataValidator.validateAlarm(Alarm(1)).isEmpty())
    }

    @Test fun validator_catches_problems() {
        assertFalse(DataValidator.validateAlarm(Alarm(1, minuteOfDay = 2000)).isEmpty())
        assertFalse(DataValidator.validateAlarm(Alarm(1, weekDays = emptySet())).isEmpty())
        assertFalse(DataValidator.validateAlarm(Alarm(1, mode = ScheduleMode.ONCE, onceDate = "pas-une-date")).isEmpty())
        assertFalse(DataValidator.validateAlarm(Alarm(1, clipStartMs = 5000, clipEndMs = 3000)).isEmpty())
        assertFalse(DataValidator.validate(AppData(alarms = listOf(Alarm(1), Alarm(1)))).isEmpty())
        val badEx = CalendarException(1, "x", "2026-12-10", "2026-12-01")
        assertFalse(DataValidator.validate(AppData(exceptions = listOf(badEx))).isEmpty())
    }

    @Test fun export_import_roundtrip() {
        val d = AppData(alarms = listOf(Alarm(1, label = "Travail", evenWeek = listOf(DayTime(1, 390)))),
            exceptions = listOf(CalendarException(5, "Congés", "2026-12-14", "2026-12-18")))
        val back = ConfigCodec.decodeForImport(ConfigCodec.encode(d)).getOrThrow()
        assertEquals(d.alarms, back.alarms); assertEquals(d.exceptions, back.exceptions)
    }

    @Test fun import_rejects_garbage_and_invalid_data() {
        assertTrue(ConfigCodec.decodeForImport("ceci n'est pas du json").isFailure)
        assertTrue(ConfigCodec.decodeForImport("").isFailure)
        val invalid = ConfigCodec.encode(AppData(alarms = listOf(Alarm(1, minuteOfDay = 5000))))
        assertTrue(ConfigCodec.decodeForImport(invalid).isFailure)
        val future = ConfigCodec.encode(AppData(version = 99))
        assertTrue(ConfigCodec.decodeForImport(future).isFailure)
    }

    @Test fun import_tolerates_unknown_fields_and_values() {
        val json = """{"version":1,"inconnu":42,"alarms":[{"id":1,"mode":"VALEUR_FUTURE","nouveau":true}]}"""
        val d = ConfigCodec.decodeForImport(json).getOrThrow()
        assertEquals(ScheduleMode.WEEKLY, d.alarms[0].mode)
    }
}

class CalendarExceptionsTest {
    private val zone = java.time.ZoneId.of("Europe/Paris")
    @Test fun calendar_skip_blocks_alarm_unless_opted_out() {
        val a = Alarm(1, weekDays = (1..7).toSet(), minuteOfDay = 390)
        val d = AppData(alarms = listOf(a), calendarSkips = listOf(CalendarSkip("2026-12-09", "Congé")))
        val now = java.time.ZonedDateTime.of(2026, 12, 8, 7, 0, 0, 0, zone)
        assertEquals(10, fr.reveil.app.domain.NextOccurrence.nextForAlarm(a, d, now)!!.dayOfMonth)
        val free = a.copy(followCalendar = false)
        assertEquals(9, fr.reveil.app.domain.NextOccurrence.nextForAlarm(free, d.copy(alarms = listOf(free)), now)!!.dayOfMonth)
    }
}

class OnceDateTest {
    private fun dt(h: Int, m: Int) = java.time.LocalDateTime.of(2026, 12, 9, h, m, 20)
    @Test fun later_today_rings_today() {
        assertEquals(java.time.LocalDate.of(2026, 12, 9), fr.reveil.app.domain.OnceDate.next(12 * 60 + 23, dt(12, 20)))
    }
    @Test fun earlier_time_rings_tomorrow() {
        assertEquals(java.time.LocalDate.of(2026, 12, 10), fr.reveil.app.domain.OnceDate.next(12 * 60 + 17, dt(12, 20)))
    }
    @Test fun same_minute_rings_tomorrow() {
        assertEquals(java.time.LocalDate.of(2026, 12, 10), fr.reveil.app.domain.OnceDate.next(12 * 60 + 20, dt(12, 20)))
    }
}

class EveryOtherWeekAndMarksTest {
    private val zone = java.time.ZoneId.of("Europe/Paris")
    private fun at(y: Int, m: Int, d: Int, h: Int, min: Int) = java.time.ZonedDateTime.of(y, m, d, h, min, 0, 0, zone)
    private fun next(a: Alarm, from: java.time.ZonedDateTime, d: AppData = AppData(alarms = listOf(a))) =
        fr.reveil.app.domain.NextOccurrence.nextForAlarm(a, d, from)

    @Test fun every_other_week_is_continuous_across_53_week_year() {
        val a = Alarm(1, weekDays = setOf(1), minuteOfDay = 390, everyOtherWeek = true, weekRefDate = "2026-12-14")
        assertEquals(at(2026, 12, 28, 6, 30), next(a, at(2026, 12, 14, 7, 0)))
        assertEquals(at(2027, 1, 11, 6, 30), next(a, at(2026, 12, 28, 7, 0))) // 4 janvier 2027 saute, 11 janvier sonne
    }

    @Test fun every_other_week_backwards_reference() {
        val a = Alarm(1, weekDays = setOf(1), minuteOfDay = 390, everyOtherWeek = true, weekRefDate = "2026-12-21")
        assertEquals(at(2026, 12, 21, 6, 30), next(a, at(2026, 12, 8, 12, 0))) // 14 décembre saute
    }

    @Test fun marked_leave_days_skip_and_forced_days_ring() {
        val a = Alarm(1, weekDays = (1..7).toSet(), minuteOfDay = 390)
        val leave = AppData(alarms = listOf(a), marks = listOf(DayMark("2026-12-09", ExceptionKind.SKIP), DayMark("2026-12-10", ExceptionKind.SKIP)))
        assertEquals(at(2026, 12, 11, 6, 30), next(a, at(2026, 12, 8, 7, 0), leave))
        val sat = Alarm(2, weekDays = setOf(1), minuteOfDay = 390)
        val forced = AppData(alarms = listOf(sat), marks = listOf(DayMark("2026-12-12", ExceptionKind.FORCE)))
        assertEquals(at(2026, 12, 12, 6, 30), next(sat, at(2026, 12, 8, 7, 0), forced))
    }

    @Test fun skip_once_exception_only_hits_its_alarm() {
        val a = Alarm(1, weekDays = (1..7).toSet(), minuteOfDay = 390)
        val b = a.copy(id = 2)
        val d = AppData(alarms = listOf(a, b), exceptions = listOf(CalendarException(1, "Sautée une fois", "2026-12-09", "2026-12-09", ExceptionKind.SKIP, alarmId = 1)))
        assertEquals(10, next(a, at(2026, 12, 8, 7, 0), d)!!.dayOfMonth)
        assertEquals(9, next(b, at(2026, 12, 8, 7, 0), d)!!.dayOfMonth)
    }
}
