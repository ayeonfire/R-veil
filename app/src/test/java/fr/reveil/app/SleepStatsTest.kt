package fr.reveil.app

import fr.reveil.app.domain.SleepStats
import fr.reveil.app.model.RingStat
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class SleepStatsTest {
    private fun at(day: String, h: Int, m: Int) =
        LocalDate.parse(day).atTime(h, m).toInstant(ZoneOffset.UTC).toEpochMilli()

    @Test
    fun keepsSevenDaysAndAveragesStopTimeAndSnoozes() {
        val stats = listOf(
            RingStat("2026-12-12", 1, at("2026-12-12", 7, 0), 2),
            RingStat("2026-12-10", 1, at("2026-12-10", 7, 30), 0),
            RingStat("2026-12-01", 1, at("2026-12-01", 9, 0), 5), // hors des 7 jours
        )
        val week = SleepStats.lastDays(stats, LocalDate.parse("2026-12-12"))
        assertEquals(2, week.size)
        val s = SleepStats.summary(week, ZoneOffset.UTC)
        assertEquals(7 * 60 + 15, s.avgStopMinute)
        assertEquals(2, s.totalSnoozes)
        assertEquals(1.0, s.avgSnoozes, 1e-9)
    }
}
