package fr.reveil.app.domain

import fr.reveil.app.model.Alarm
import fr.reveil.app.model.AppData
import fr.reveil.app.model.CalendarException

/** Exceptions issues de l'agenda (cache), converties en périodes « ne pas sonner ». */
fun AppData.calendarExceptions(): List<CalendarException> =
    calendarSkips.mapIndexed { i, s -> CalendarException(-(i + 1L), "Agenda : ${s.title}", s.date, s.date) }

fun AppData.allExceptions(): List<CalendarException> = exceptions + calendarExceptions()

/** Exceptions applicables à une alarme (l'agenda est ignoré si l'alarme ne le suit pas). */
fun AppData.exceptionsFor(a: Alarm): List<CalendarException> =
    if (a.followCalendar) allExceptions() else exceptions
