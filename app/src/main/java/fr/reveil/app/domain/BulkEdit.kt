package fr.reveil.app.domain

import fr.reveil.app.model.Alarm

/** Modification groupée : seules les sections changées sur l'alarme modèle sont recopiées. Heure, jours et nom ne bougent jamais. */
object BulkEdit {
    enum class Part(val label: String) { SOUND("Sonnerie"), VOLUME("Volume progressif"), SNOOZE("Relance"), VIBRATION("Vibration"), EXCEPTIONS("Exceptions") }

    private fun key(a: Alarm, p: Part): List<Any?> = when (p) {
        Part.SOUND -> listOf(a.sound, a.soundUri, a.soundName, a.clipStartMs, a.clipEndMs, a.clipLoop, a.musicAppUrl, a.musicShuffle)
        Part.VOLUME -> listOf(a.volumeStart, a.volumeEnd, a.rampSeconds, a.curve, a.customExponent)
        Part.SNOOZE -> listOf(a.snoozeEnabled, a.snoozeMinutes, a.snoozeMax, a.afterLastSnooze)
        Part.VIBRATION -> listOf(a.vibration, a.vibrationPattern)
        Part.EXCEPTIONS -> listOf(a.skipHolidays, a.followCalendar, a.bedtimeReminder)
    }

    fun changed(base: Alarm, edited: Alarm): List<Part> = Part.entries.filter { key(base, it) != key(edited, it) }

    fun apply(target: Alarm, base: Alarm, edited: Alarm): Alarm = changed(base, edited).fold(target) { t, p ->
        val e = edited
        when (p) {
            Part.SOUND -> t.copy(
                sound = e.sound, soundUri = e.soundUri, soundName = e.soundName, clipStartMs = e.clipStartMs,
                clipEndMs = e.clipEndMs, clipLoop = e.clipLoop, musicAppUrl = e.musicAppUrl, musicShuffle = e.musicShuffle,
            )
            Part.VOLUME -> t.copy(volumeStart = e.volumeStart, volumeEnd = e.volumeEnd, rampSeconds = e.rampSeconds, curve = e.curve, customExponent = e.customExponent)
            Part.SNOOZE -> t.copy(snoozeEnabled = e.snoozeEnabled, snoozeMinutes = e.snoozeMinutes, snoozeMax = e.snoozeMax, afterLastSnooze = e.afterLastSnooze)
            Part.VIBRATION -> t.copy(vibration = e.vibration, vibrationPattern = e.vibrationPattern)
            Part.EXCEPTIONS -> t.copy(skipHolidays = e.skipHolidays, followCalendar = e.followCalendar, bedtimeReminder = e.bedtimeReminder)
        }
    }
}
