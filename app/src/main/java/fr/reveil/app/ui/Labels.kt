package fr.reveil.app.ui

import fr.reveil.app.domain.Format
import fr.reveil.app.model.AfterLastSnooze
import fr.reveil.app.model.Alarm
import fr.reveil.app.model.AppData
import fr.reveil.app.model.CalendarException
import fr.reveil.app.model.ExceptionKind
import fr.reveil.app.model.RampCurve
import fr.reveil.app.model.ScheduleMode
import fr.reveil.app.model.SoundSource
import fr.reveil.app.model.ThemeMode
import fr.reveil.app.model.VibrationMode
import fr.reveil.app.model.VibrationPattern
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale

fun ScheduleMode.label() = when (this) {
    ScheduleMode.ONCE -> "Une fois"
    ScheduleMode.WEEKLY -> "Jours de la semaine"
    ScheduleMode.EVEN_ODD -> "Semaines paires / impaires"
    ScheduleMode.DATES -> "Dates précises"
}

fun SoundSource.label() = when (this) {
    SoundSource.SYSTEM -> "Sonnerie du téléphone"
    SoundSource.BUNDLED -> "Carillon intégré"
    SoundSource.FILE -> "Fichier audio"
    SoundSource.PLAYLIST -> "Playlist"
}

fun RampCurve.label() = when (this) {
    RampCurve.LINEAR -> "Linéaire"
    RampCurve.SOFT -> "Douce"
    RampCurve.ACCELERATED -> "Accélérée"
    RampCurve.CUSTOM -> "Personnalisée"
}

fun AfterLastSnooze.label() = when (this) {
    AfterLastSnooze.AUTO_STOP -> "Arrêt automatique possible"
    AfterLastSnooze.KEEP_RINGING -> "Sonne jusqu'à l'arrêt manuel"
}

fun VibrationMode.label() = when (this) {
    VibrationMode.OFF -> "Désactivée"
    VibrationMode.ON -> "Activée"
    VibrationMode.SYNC -> "Suit le volume"
}

fun VibrationPattern.label() = when (this) {
    VibrationPattern.STANDARD -> "Classique"
    VibrationPattern.PULSE -> "Impulsions"
    VibrationPattern.HEARTBEAT -> "Battement"
    VibrationPattern.LONG -> "Longue"
}

fun fr.reveil.app.model.CalendarMode.label() = when (this) {
    fr.reveil.app.model.CalendarMode.IGNORE -> "Ignoré"
    fr.reveil.app.model.CalendarMode.KEYWORDS -> "Mots-clés"
    fr.reveil.app.model.CalendarMode.ALL -> "Tous les événements"
}

fun fr.reveil.app.model.Ambiance.label() = when (this) {
    fr.reveil.app.model.Ambiance.EPUREE -> "Épurée"
    fr.reveil.app.model.Ambiance.AUBE -> "Aube"
    fr.reveil.app.model.Ambiance.CLASSIQUE -> "Classique"
}

fun ThemeMode.label() = when (this) {
    ThemeMode.SYSTEM -> "Automatique"
    ThemeMode.LIGHT -> "Clair"
    ThemeMode.DARK -> "Sombre"
}

fun ExceptionKind.label() = when (this) {
    ExceptionKind.SKIP -> "Ne pas sonner"
    ExceptionKind.FORCE -> "Forcer la sonnerie"
}

fun dayName(d: Int): String =
    DayOfWeek.of(d).getDisplayName(java.time.format.TextStyle.FULL, Locale.FRENCH).replaceFirstChar { it.uppercase() }

fun scheduleSummary(a: Alarm): String = when (a.mode) {
    ScheduleMode.ONCE -> "Une fois" + (a.onceDate?.let { runCatching { " · " + Format.shortDate(LocalDate.parse(it)) }.getOrDefault("") } ?: "")
    ScheduleMode.WEEKLY -> Format.days(a.weekDays) + if (a.everyOtherWeek) " · 1 semaine sur 2" else ""
    ScheduleMode.EVEN_ODD -> "Semaines paires / impaires"
    ScheduleMode.DATES -> "${a.dates.size} date(s) précise(s)"
}

/** Règle d'un réveil en une ligne, heures comprises : « 05:45 semaines paires, 06:30 impaires ». */
fun alarmLine(a: Alarm): String {
    fun times(l: List<fr.reveil.app.model.DayTime>) = l.map { Format.minutes(it.minuteOfDay) }.distinct().joinToString(" / ")
    return when (a.mode) {
        ScheduleMode.EVEN_ODD -> listOfNotNull(
            a.evenWeek.takeIf { it.isNotEmpty() }?.let { "${times(it)} semaines paires" },
            a.oddWeek.takeIf { it.isNotEmpty() }?.let { "${times(it)} impaires" },
        ).joinToString(", ")
        ScheduleMode.ONCE -> Format.minutes(a.minuteOfDay) + (a.onceDate?.let { runCatching { ", " + Format.shortDate(LocalDate.parse(it)) }.getOrNull() } ?: "")
        ScheduleMode.WEEKLY -> "${Format.minutes(a.minuteOfDay)}, ${Format.days(a.weekDays).replaceFirstChar { it.lowercase() }}" + if (a.everyOtherWeek) ", 1 semaine sur 2" else ""
        ScheduleMode.DATES -> "${Format.minutes(a.minuteOfDay)}, " + when (a.dates.size) {
            0 -> "aucune date"
            1 -> runCatching { Format.shortDate(LocalDate.parse(a.dates.first())) }.getOrDefault("1 date")
            else -> "${a.dates.size} dates choisies"
        }
    }
}

fun describeException(e: CalendarException, data: AppData): String {
    val dates = runCatching {
        val s = LocalDate.parse(e.start); val en = LocalDate.parse(e.end)
        if (s == en) Format.shortDate(s) else "${Format.shortDate(s)} → ${Format.shortDate(en)}"
    }.getOrDefault("${e.start} → ${e.end}")
    val target = e.alarmId?.let { id -> data.alarms.firstOrNull { it.id == id }?.label?.ifBlank { "Alarme $id" } ?: "Alarme supprimée" }
        ?: "Toutes les alarmes"
    return listOfNotNull(
        e.label.ifBlank { null }, e.kind.label(), dates, target, if (e.yearly) "chaque année" else null,
    ).joinToString(" · ")
}
