package fr.reveil.app.domain

import fr.reveil.app.model.AfterLastSnooze
import fr.reveil.app.model.Alarm
import fr.reveil.app.model.AppData
import fr.reveil.app.model.RampCurve
import fr.reveil.app.model.ScheduleMode
import java.time.LocalDate
import kotlin.math.pow

object SnoozePolicy {
    /** [used] = nombre de relances déjà utilisées pour ce réveil. */
    fun canSnooze(a: Alarm?, used: Int): Boolean =
        a != null && a.snoozeEnabled && a.snoozeMinutes > 0 && used < a.snoozeMax

    /** L'arrêt automatique (après le délai réglé) est-il permis pour cette sonnerie ? */
    fun autoStopAllowed(a: Alarm?, used: Int): Boolean =
        canSnooze(a, used) || a?.afterLastSnooze != AfterLastSnooze.KEEP_RINGING

    /** Heures (minutes depuis minuit) de toutes les sonneries possibles, relances comprises. */
    fun ringTimes(a: Alarm): List<Int> =
        (0..(if (a.snoozeEnabled) a.snoozeMax else 0)).map { (a.minuteOfDay + it * a.snoozeMinutes) % 1440 }
}

object VolumeRamp {
    fun shape(curve: RampCurve, x: Float, exponent: Float): Float {
        val t = x.coerceIn(0f, 1f)
        return when (curve) {
            RampCurve.LINEAR -> t
            RampCurve.SOFT -> t * t * (3 - 2 * t)
            RampCurve.ACCELERATED -> t * t * t
            RampCurve.CUSTOM -> t.toDouble().pow(exponent.coerceIn(0.2f, 5f).toDouble()).toFloat()
        }
    }

    /** Niveau 0..1 après [elapsedMs] de sonnerie. */
    fun level(a: Alarm, elapsedMs: Long): Float {
        val start = a.volumeStart.coerceIn(0, 100) / 100f
        val end = a.volumeEnd.coerceIn(0, 100) / 100f
        if (a.rampSeconds <= 0) return end
        val x = elapsedMs / (a.rampSeconds * 1000f)
        return start + (end - start) * shape(a.curve, x, a.customExponent)
    }

    /** Conversion approximativement perceptive du niveau en gain du lecteur. */
    fun playerGain(level: Float): Float = (level * level).coerceIn(0f, 1f)
}

object DataValidator {
    private fun isDate(s: String?) = s != null && runCatching { LocalDate.parse(s) }.isSuccess

    fun validateAlarm(a: Alarm): List<String> {
        val e = mutableListOf<String>()
        val n = "Alarme « ${a.label.ifBlank { a.id.toString() }} »"
        if (a.minuteOfDay !in 0..1439) e += "$n : heure invalide"
        if (a.weekDays.any { it !in 1..7 }) e += "$n : jour invalide"
        when (a.mode) {
            ScheduleMode.ONCE -> if (!isDate(a.onceDate)) e += "$n : choisissez une date"
            ScheduleMode.WEEKLY -> if (a.weekDays.isEmpty()) e += "$n : choisissez au moins un jour"
            ScheduleMode.EVEN_ODD -> if (a.evenWeek.isEmpty() && a.oddWeek.isEmpty()) e += "$n : aucun jour configuré"
            ScheduleMode.DATES -> if (a.dates.isEmpty()) e += "$n : ajoutez au moins une date"
        }
        if (a.dates.any { !isDate(it) }) e += "$n : date invalide"
        if ((a.evenWeek + a.oddWeek).any { it.day !in 1..7 || it.minuteOfDay !in 0..1439 }) e += "$n : horaire pair/impair invalide"
        if (a.volumeStart !in 0..100 || a.volumeEnd !in 0..100) e += "$n : volume invalide"
        if (a.rampSeconds !in 0..600) e += "$n : durée de progression invalide"
        if (a.snoozeMinutes !in 1..60 || a.snoozeMax !in 0..20) e += "$n : relance invalide"
        if (a.clipStartMs < 0 || (a.clipEndMs in 1..a.clipStartMs)) e += "$n : extrait invalide"
        return e
    }

    fun validate(d: AppData): List<String> {
        val e = mutableListOf<String>()
        if (d.version > AppData.CURRENT_VERSION) e += "Fichier créé par une version plus récente (${d.version})"
        val ids = d.alarms.map { it.id }
        if (ids.size != ids.toSet().size) e += "Identifiants d'alarmes en double"
        d.alarms.forEach { e += validateAlarm(it) }
        d.exceptions.forEach { x ->
            if (!isDate(x.start) || !isDate(x.end)) e += "Exception « ${x.label} » : date invalide"
            else if (LocalDate.parse(x.end).isBefore(LocalDate.parse(x.start))) e += "Exception « ${x.label} » : fin avant le début"
        }
        if (d.settings.autoStopMinutes !in 0..60) e += "Réglage d'arrêt automatique invalide"
        return e
    }
}
