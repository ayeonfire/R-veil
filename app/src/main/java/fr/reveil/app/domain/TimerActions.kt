package fr.reveil.app.domain

import fr.reveil.app.model.AppData
import fr.reveil.app.model.TimerItem

/** Actions (pures) sur un minuteur, partagées par l'écran et la notification. Un minuteur absent laisse les données inchangées. */
object TimerActions {
    private fun edit(d: AppData, id: Int, t: (TimerItem) -> TimerItem) = d.copy(timers = d.timers.map { if (it.id == id) t(it) else it })

    fun start(d: AppData, id: Int, now: Long): AppData = edit(d, id) { t ->
        if (t.running) t else t.copy(running = true, endsAt = now + (if (t.pausedMs > 0) t.pausedMs else t.durationMs), pausedMs = 0)
    }

    fun pause(d: AppData, id: Int, now: Long): AppData = edit(d, id) { t ->
        if (!t.running) t else t.copy(running = false, pausedMs = maxOf(1, t.endsAt - now), endsAt = 0)
    }

    fun reset(d: AppData, id: Int): AppData = edit(d, id) { it.copy(running = false, endsAt = 0, pausedMs = 0) }

    fun addMinute(d: AppData, id: Int): AppData = edit(d, id) { t ->
        when {
            t.running -> t.copy(endsAt = t.endsAt + 60_000, durationMs = t.durationMs + 60_000)
            t.pausedMs > 0 -> t.copy(pausedMs = t.pausedMs + 60_000, durationMs = t.durationMs + 60_000)
            else -> t.copy(durationMs = t.durationMs + 60_000)
        }
    }

    /** Durées proposées en appui long sur l'icône (4 au plus, limite des lanceurs) : à partir de 5 min d'abord, puis les plus courtes. */
    fun shortcuts(quick: List<Int>): List<Int> = quick.distinct().sorted().let { l -> (l.filter { it >= 300 } + l.filter { it < 300 }.reversed()).take(4).sorted() }

    /** Lance un minuteur de cette durée, en reprenant s'il existe un minuteur identique, sans nom et à l'arrêt. */
    fun quickStart(d: AppData, ms: Long, now: Long): AppData {
        d.timers.firstOrNull { it.durationMs == ms && it.label.isBlank() && !it.running && it.pausedMs == 0L }?.let { return start(d, it.id, now) }
        val id = (d.timers.maxOfOrNull { it.id } ?: 0) + 1
        return start(d.copy(timers = d.timers + TimerItem(id, "", ms)), id, now)
    }

    /** Minuteurs à afficher en notification : en marche et pas encore terminés, ou en pause. */
    fun visible(d: AppData, now: Long): List<TimerItem> = d.timers.filter { if (it.running) it.endsAt > now else it.pausedMs > 0 }
}
