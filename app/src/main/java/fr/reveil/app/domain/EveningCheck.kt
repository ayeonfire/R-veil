package fr.reveil.app.domain

import fr.reveil.app.model.AppData
import java.time.Instant
import java.time.LocalDate
import java.time.ZonedDateTime

/**
 * Vérification du soir (pure) : le lendemain, un rendez-vous tombe-t-il trop tôt, ou un réveil prévu restera-t-il muet ?
 * Elle prévient seulement : elle ne modifie jamais un réveil.
 */
object EveningCheck {
    /** Bouton « Réveil à 07:00 » : avancer [target] de [minutes]. */
    data class Advance(val target: RingTarget, val minutes: Int, val label: String)
    data class Notice(val title: String, val text: String, val advance: Advance? = null)
    /** [told] : raison du silence déjà annoncée, à conserver pour ne pas la répéter chaque soir pendant des congés. */
    data class Result(val notice: Notice?, val told: String)

    private const val NIGHT_END = 3 // avant 3 h, c'est la fin de la soirée, pas un rendez-vous du matin
    private const val WAKE_END = 14 // un réveil plus tardif n'est pas celui du matin
    private const val EARLY = 10 // sans réveil prévu, seul un rendez-vous avant 10 h mérite une alerte

    /** Sonneries réelles de ce jour, reports compris, de la plus proche à la plus lointaine. */
    private fun rings(d: AppData, day: LocalDate, now: ZonedDateTime): List<Pair<RingTarget, ZonedDateTime>> {
        val eve = day.atStartOfDay(now.zone).minusSeconds(1)
        val alarms = d.alarms.mapNotNull { a -> NextOccurrence.nextForAlarm(a, d, eve)?.let { RingTarget(a.id, false, it.ms()) to it } }
        val late = d.snoozes.map { RingTarget(it.alarmId, true, it.triggerAtMillis) to Instant.ofEpochMilli(it.triggerAtMillis).atZone(now.zone) }
        return (alarms + late).filter { it.second.toLocalDate() == day }.sortedBy { it.first.at }
    }

    private fun ZonedDateTime.ms() = toInstant().toEpochMilli()

    fun check(d: AppData, events: List<DayEvent>, now: ZonedDateTime): Result {
        val day = now.toLocalDate().plusDays(1)
        val first = events.filter { !it.allDay }.map { it to Instant.ofEpochMilli(it.beginMs).atZone(now.zone) }
            .filter { it.second.toLocalDate() == day && it.second.hour >= NIGHT_END }.minByOrNull { it.first.beginMs }
        val what = first?.let { "${Format.time(it.second)} ${it.first.title}" }
        val all = rings(d, day, now)
        val reason = if (all.isEmpty()) silentReason(d, day) else null
        val told = when { all.isNotEmpty() -> ""; reason != null -> reason; else -> d.silentTold }
        val wake = all.firstOrNull { it.second.hour < WAKE_END }

        if (wake != null) {
            if (first == null) return Result(null, told)
            val need = first.second.minusMinutes(d.settings.prepMinutes.toLong())
            if (!wake.second.isAfter(need)) return Result(null, told)
            val gap = (first.first.beginMs - wake.first.at) / 60_000
            val minutes = ((wake.first.at - need.ms()) / 60_000).toInt()
            return Result(Notice(
                "Demain, réveil trop tard ?",
                "$what, " + if (gap <= 0) "mais le réveil sonne à ${Format.time(wake.second)}."
                else "et le réveil sonne à ${Format.time(wake.second)}, $gap min avant.",
                if (need.isAfter(now) && need.toLocalDate() == day) Advance(wake.first, minutes, "Réveil à ${Format.time(need)}") else null,
            ), told)
        }
        // Un réveil sauté à la main est toujours rappelé ; un congé ou un férié ne l'est que le premier soir.
        if (reason != null && (reason != d.silentTold || reason == "réveil sauté"))
            return Result(Notice("Pas de réveil demain", reason.replaceFirstChar { it.uppercase() } + "." + if (what != null) " Premier rendez-vous : $what." else ""), told)
        if (first != null && first.second.hour < EARLY) return Result(Notice("Demain, aucun réveil", "$what, et aucun réveil n'est prévu le matin."), told)
        return Result(null, told)
    }

    /** Prochaine vérification, à l'heure choisie. */
    fun next(minuteOfDay: Int, now: ZonedDateTime): ZonedDateTime {
        val t = NextOccurrence.timeOf(minuteOfDay)
        return now.toLocalDate().atTime(t).atZone(now.zone).takeIf { it.isAfter(now) } ?: now.toLocalDate().plusDays(1).atTime(t).atZone(now.zone)
    }
}
