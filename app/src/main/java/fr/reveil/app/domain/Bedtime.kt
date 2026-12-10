package fr.reveil.app.domain

import fr.reveil.app.model.AppData
import java.time.ZonedDateTime

object BedtimePlanner {
    data class Bedtime(val bedAt: ZonedDateTime, val wakeAt: ZonedDateTime, val label: String)

    /** Prochain coucher conseillé : réveil − durée de sommeil − temps d'endormissement. */
    fun next(data: AppData, now: ZonedDateTime): Bedtime? {
        val s = data.settings
        if (!s.bedtimeEnabled) return null
        val lead = (s.sleepMinutes + s.fallAsleepMinutes).toLong()
        val candidates = mutableListOf<Bedtime>()
        for (a in data.alarms.filter { it.enabled && it.bedtimeReminder }) {
            var occ = NextOccurrence.nextForAlarm(a, data, now)
            repeat(4) {
                val o = occ ?: return@repeat
                candidates += Bedtime(o.minusMinutes(lead), o, a.label)
                occ = NextOccurrence.next(a, o, s.region, data.exceptionsFor(a))
            }
        }
        return candidates.filter { it.bedAt.isAfter(now) }.minByOrNull { it.bedAt.toInstant() }
    }
}
