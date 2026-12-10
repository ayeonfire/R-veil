package fr.reveil.app.data

import fr.reveil.app.domain.DataValidator
import fr.reveil.app.model.Alarm
import fr.reveil.app.model.AppData
import kotlinx.serialization.json.Json

/** Format JSON unique : stockage interne, export et import. */
object ConfigCodec {
    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
        coerceInputValues = true
    }

    fun encode(d: AppData): String = json.encodeToString(AppData.serializer(), d)
    fun decode(text: String): AppData = json.decodeFromString(AppData.serializer(), text)
    fun encodeAlarm(a: Alarm): String = json.encodeToString(Alarm.serializer(), a)
    fun decodeAlarm(text: String): Alarm = json.decodeFromString(Alarm.serializer(), text)

    /** Décodage + validation. En cas d'échec, rien n'est modifié par l'appelant. */
    fun decodeForImport(text: String): Result<AppData> = runCatching { decode(text) }
        .mapCatching { d ->
            val errors = DataValidator.validate(d)
            require(errors.isEmpty()) { errors.joinToString("\n") }
            d.copy(snoozes = emptyList(), lastFired = emptyMap(), calendarSkips = emptyList(), calendarSyncedAt = 0, log = emptyList(), stopwatch = fr.reveil.app.model.Stopwatch(), timers = d.timers.map { it.copy(running = false, endsAt = 0, pausedMs = 0) })
        }
}
