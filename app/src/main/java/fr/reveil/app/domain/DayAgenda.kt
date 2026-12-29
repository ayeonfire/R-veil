package fr.reveil.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/** Événement de l'agenda du téléphone, pour affichage seulement : il n'intervient jamais dans le calcul des réveils. */
data class DayEvent(
    val id: Long, val title: String, val beginMs: Long, val endMs: Long,
    val allDay: Boolean, val calendarId: Long, val calendar: String,
    /** Couleur de l'agenda (0xAARRGGBB). */
    val color: Int = 0xFF4A919E.toInt(),
)

/** Tri et résumé (purs) des événements d'une journée. */
object DayAgenda {
    fun covers(e: DayEvent, day: LocalDate, zone: ZoneId): Boolean {
        // Journée entière : bornes en UTC, fin exclusive.
        val z = if (e.allDay) ZoneOffset.UTC else zone
        val first = Instant.ofEpochMilli(e.beginMs).atZone(z).toLocalDate()
        val last = Instant.ofEpochMilli(maxOf(e.beginMs, e.endMs - 1)).atZone(z).toLocalDate()
        return !day.isBefore(first) && !day.isAfter(last)
    }

    /** Événements de ce jour : journées entières d'abord, puis par heure de début. */
    fun on(events: List<DayEvent>, day: LocalDate, zone: ZoneId): List<DayEvent> =
        events.filter { covers(it, day, zone) }.sortedWith(compareBy({ !it.allDay }, { it.beginMs }, { it.title }))

    fun time(ms: Long, zone: ZoneId): String = Instant.ofEpochMilli(ms).atZone(zone).let { Format.minutes(it.hour * 60 + it.minute) }

    /** Ce qui n'est pas encore terminé à [nowMs] (null = toute la journée). */
    fun remaining(dayEvents: List<DayEvent>, nowMs: Long?) = dayEvents.filter { it.allDay || nowMs == null || it.endMs > nowMs }

    /** L'événement mis en avant par [summary] : le premier à heure fixe, sinon une journée entière. */
    fun next(dayEvents: List<DayEvent>, nowMs: Long?): DayEvent? = remaining(dayEvents, nowMs).let { l -> l.firstOrNull { !it.allDay } ?: l.firstOrNull() }

    /** « 12:30 Repas, puis 2 événements ». [nowMs] masque ce qui est terminé (null = toute la journée). Null s'il ne reste rien. */
    fun summary(dayEvents: List<DayEvent>, nowMs: Long?, zone: ZoneId): String? {
        val left = remaining(dayEvents, nowMs)
        val first = next(dayEvents, nowMs) ?: return null
        val head = if (first.allDay) "${first.title}, toute la journée" else "${time(first.beginMs, zone)} ${first.title}"
        return when (val n = left.size - 1) {
            0 -> head
            1 -> "$head, puis 1 événement"
            else -> "$head, puis $n événements"
        }
    }
}
