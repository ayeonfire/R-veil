package fr.reveil.app.data

import android.content.Context
import android.util.AtomicFile
import android.util.Log
import fr.reveil.app.model.AppData
import fr.reveil.app.model.Stopwatch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/**
 * Persistance locale en JSON, écrite de façon atomique.
 * Stockée dans l'espace « device protected » pour que les alarmes puissent
 * être reprogrammées et sonner après un redémarrage, avant le premier déverrouillage.
 */
class AlarmStore(context: Context) {
    val dir: File = context.createDeviceProtectedStorageContext().filesDir
    private val file = AtomicFile(File(dir, FILE_NAME))
    private val _data = MutableStateFlow(load())
    val data: StateFlow<AppData> = _data.asStateFlow()

    @Synchronized
    fun update(transform: (AppData) -> AppData): AppData {
        val next = transform(_data.value)
        if (next != _data.value) write(next)
        _data.value = next
        return next
    }

    fun exportJson(): String =
        ConfigCodec.encode(_data.value.copy(snoozes = emptyList(), lastFired = emptyMap(), calendarSkips = emptyList(), calendarSyncedAt = 0, log = emptyList(), stopwatch = Stopwatch(), timers = _data.value.timers.map { it.copy(running = false, endsAt = 0, pausedMs = 0) }))

    @Synchronized
    fun replaceWithImport(imported: AppData) {
        File(dir, "reveil.avant-import.json").writeText(exportJson())
        update { imported }
    }

    private fun load(): AppData {
        val base = file.baseFile
        if (!base.exists()) return AppData()
        return try {
            ConfigCodec.decode(String(file.readFully(), Charsets.UTF_8))
        } catch (e: Exception) {
            Log.e(TAG, "Données illisibles : copie mise de côté, démarrage à vide", e)
            runCatching { base.copyTo(File(dir, "reveil.illisible-${System.currentTimeMillis()}.json"), overwrite = true) }
            AppData()
        }
    }

    private fun write(d: AppData) {
        val out = file.startWrite()
        try {
            out.write(ConfigCodec.encode(d).toByteArray(Charsets.UTF_8))
            file.finishWrite(out)
        } catch (e: Exception) {
            file.failWrite(out)
            throw e
        }
    }

    companion object {
        private const val TAG = "AlarmStore"
        private const val FILE_NAME = "reveil.json"
    }
}
