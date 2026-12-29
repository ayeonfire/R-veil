package fr.reveil.app.domain

import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

object Format {
    private val timeF = DateTimeFormatter.ofPattern("HH:mm")
    private val dayF = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRENCH)
    private val shortF = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.FRENCH)
    private val dayNames = listOf("lun.", "mar.", "mer.", "jeu.", "ven.", "sam.", "dim.")

    fun time(z: ZonedDateTime): String = z.format(timeF)
    fun minutes(m: Int): String = "%02d:%02d".format(m / 60, m % 60)
    fun shortDate(d: LocalDate): String = d.format(shortF)
    /** « Vendredi 25 décembre » */
    fun fullDay(d: LocalDate): String = d.format(dayF).replaceFirstChar { it.uppercase() }
    fun mmss(ms: Long): String = "%d:%02d".format(ms / 60000, (ms / 1000) % 60)

    fun dayLabel(d: LocalDate, today: LocalDate = LocalDate.now()): String = when (d) {
        today -> "aujourd'hui"
        today.plusDays(1) -> "demain"
        else -> d.format(dayF)
    }

    /** Prochain minuit où [dayLabel] change pour une sonnerie à [at] (« demain », puis « aujourd'hui ») ; null si plus rien ne change avant. */
    fun nextLabelChange(at: ZonedDateTime, now: ZonedDateTime): ZonedDateTime? = at.toLocalDate().let { d ->
        listOf(d.minusDays(1), d).map { it.atStartOfDay(at.zone) }.firstOrNull { it.isAfter(now) && it.isBefore(at) }
    }

    fun remaining(from: ZonedDateTime, to: ZonedDateTime): String {
        val mins = Duration.between(from, to).toMinutes().coerceAtLeast(0)
        val d = mins / 1440
        val h = (mins % 1440) / 60
        val m = mins % 60
        return buildString {
            append("Dans ")
            if (d > 0) append("$d j ")
            if (h > 0) append("$h h ")
            if (d == 0L) append("$m min") // au-delà d'un jour, les minutes n'apportent rien
        }.trim()
    }

    fun days(set: Set<Int>): String = when (set) {
        (1..7).toSet() -> "Tous les jours"
        (1..5).toSet() -> "Du lundi au vendredi"
        setOf(6, 7) -> "Week-end"
        else -> set.sorted().joinToString(" ") { dayNames[it - 1] }
    }
}
