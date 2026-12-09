package fr.reveil.app.domain

import fr.reveil.app.model.Alarm
import fr.reveil.app.model.ScheduleMode
import java.time.LocalDate
import java.time.LocalDateTime

object OnceDate {
    /** Aujourd'hui si l'heure n'est pas encore passée, sinon demain. */
    fun next(minuteOfDay: Int, now: LocalDateTime = LocalDateTime.now()): LocalDate =
        if (now.toLocalTime().isBefore(NextOccurrence.timeOf(minuteOfDay))) now.toLocalDate() else now.toLocalDate().plusDays(1)
}

/** Résout la date d'une alarme « une fois » automatique. */
fun Alarm.resolved(now: LocalDateTime = LocalDateTime.now()): Alarm =
    if (mode == ScheduleMode.ONCE && onceAuto) copy(onceDate = OnceDate.next(minuteOfDay, now).toString()) else this
