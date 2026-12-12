package fr.reveil.app.domain

import fr.reveil.app.model.RingStat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Statistiques légères à partir des réveils arrêtés. Fonctions pures (testées). */
object SleepStats {
    data class Summary(val count: Int, val avgStopMinute: Int?, val totalSnoozes: Int, val avgSnoozes: Double)

    fun lastDays(stats: List<RingStat>, today: LocalDate, days: Int = 7): List<RingStat> {
        val from = today.minusDays((days - 1).toLong()).toString()
        return stats.filter { it.day >= from && it.day <= today.toString() }
    }

    fun stopMinute(s: RingStat, zone: ZoneId): Int =
        Instant.ofEpochMilli(s.stoppedAt).atZone(zone).toLocalTime().let { it.hour * 60 + it.minute }

    fun summary(list: List<RingStat>, zone: ZoneId): Summary {
        if (list.isEmpty()) return Summary(0, null, 0, 0.0)
        val total = list.sumOf { it.snoozes }
        return Summary(list.size, list.map { stopMinute(it, zone) }.average().toInt(), total, total.toDouble() / list.size)
    }
}
