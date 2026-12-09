package fr.reveil.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import fr.reveil.app.ReveilApp
import fr.reveil.app.alarm.AlarmScheduler
import fr.reveil.app.alarm.AlarmService
import fr.reveil.app.data.AudioFiles
import fr.reveil.app.data.CalendarSync
import fr.reveil.app.data.ConfigCodec
import fr.reveil.app.domain.NextOccurrence
import fr.reveil.app.domain.OnceDate
import fr.reveil.app.domain.resolved
import fr.reveil.app.model.Alarm
import fr.reveil.app.model.AppData
import fr.reveil.app.model.AppSettings
import fr.reveil.app.model.CalendarException
import fr.reveil.app.model.ScheduleMode
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDate
import java.time.LocalDateTime

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val store = (app as ReveilApp).store
    val data: StateFlow<AppData> = store.data
    private val ctx get() = getApplication<Application>()

    private fun commit(t: (AppData) -> AppData) {
        store.update(t)
        AlarmScheduler.rescheduleAll(ctx)
    }

    fun newAlarm(): Alarm = Alarm(id = (data.value.alarms.maxOfOrNull { it.id } ?: 0) + 1)

    fun save(a: Alarm) {
        commit { d ->
            val list = if (d.alarms.any { it.id == a.id }) d.alarms.map { if (it.id == a.id) a else it } else d.alarms + a
            d.copy(alarms = list, snoozes = if (a.enabled) d.snoozes else d.snoozes.filter { it.alarmId != a.id })
        }
        AudioFiles.cleanup(ctx, data.value)
    }

    /** Crée la copie et retourne son identifiant. */
    fun duplicate(a: Alarm): Int {
        val copy = a.copy(id = newAlarm().id, label = (a.label.ifBlank { "Alarme" } + " (copie)").take(40), enabled = true)
        save(copy)
        return copy.id
    }

    /** Relit l'agenda en arrière-plan puis reprogramme. */
    fun refreshCalendar() {
        val c = ctx
        Thread { if (CalendarSync.refresh(c)) AlarmScheduler.rescheduleAll(c) }.start()
    }

    fun setEnabled(id: Int, enabled: Boolean) {
        val a = data.value.alarms.firstOrNull { it.id == id } ?: return
        var updated = a.copy(enabled = enabled).let { if (enabled) it.resolved() else it }
        if (enabled && a.mode == ScheduleMode.ONCE) {
            val date = a.onceDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            val stillAhead = date != null && LocalDateTime.of(date, NextOccurrence.timeOf(a.minuteOfDay)).isAfter(LocalDateTime.now())
            if (!stillAhead) updated = updated.copy(onceDate = nextDateFor(a.minuteOfDay).toString())
        }
        save(updated)
    }

    fun delete(id: Int) {
        AlarmScheduler.cancelAlarm(ctx, id)
        commit { d ->
            d.copy(
                alarms = d.alarms.filter { it.id != id },
                snoozes = d.snoozes.filter { it.alarmId != id },
                lastFired = d.lastFired - id,
                exceptions = d.exceptions.filter { it.alarmId != id },
            )
        }
        AudioFiles.cleanup(ctx, data.value)
    }

    fun addException(e: CalendarException) = commit { d -> d.copy(exceptions = d.exceptions + e) }
    fun addExceptions(l: List<CalendarException>) = commit { d -> d.copy(exceptions = d.exceptions + l) }
    fun updateException(e: CalendarException) = commit { d -> d.copy(exceptions = d.exceptions.map { if (it.id == e.id) e else it }) }
    fun removeException(id: Long) = commit { d -> d.copy(exceptions = d.exceptions.filter { it.id != id }) }
    fun updateSettings(t: (AppSettings) -> AppSettings) = commit { d -> d.copy(settings = t(d.settings)) }

    /** Enregistre puis fait sonner l'alarme immédiatement par le vrai chemin de sonnerie. */
    fun preview(a: Alarm) {
        save(a)
        AlarmService.start(ctx, a.id, 0, preview = true)
    }

    fun scheduleTest() = AlarmScheduler.scheduleTest(ctx, 60)

    fun exportTo(uri: Uri): String = runCatching {
        val out = ctx.contentResolver.openOutputStream(uri, "wt") ?: error("Destination inaccessible")
        out.use { it.write(store.exportJson().toByteArray(Charsets.UTF_8)) }
        "Configuration exportée."
    }.getOrElse { "Échec de l'export : ${it.message}" }

    fun importFrom(uri: Uri): String {
        val text = runCatching {
            val input = ctx.contentResolver.openInputStream(uri) ?: error("Fichier inaccessible")
            input.use { it.readBytes().toString(Charsets.UTF_8) }
        }.getOrElse { return "Lecture impossible : ${it.message}" }
        return ConfigCodec.decodeForImport(text).fold(
            onSuccess = { d ->
                data.value.alarms.forEach { AlarmScheduler.cancelAlarm(ctx, it.id) }
                store.replaceWithImport(d)
                AlarmScheduler.rescheduleAll(ctx)
                "Configuration importée (${d.alarms.size} alarme(s)).\nL'ancienne configuration a été conservée dans une copie de sécurité."
            },
            onFailure = { "Fichier refusé, rien n'a été modifié.\n\n${it.message}" },
        )
    }
}

fun nextDateFor(minuteOfDay: Int): LocalDate = OnceDate.next(minuteOfDay)
