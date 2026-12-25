package fr.reveil.app.ui

import fr.reveil.app.domain.BulkEdit
import android.app.Application
import android.app.NotificationManager
import fr.reveil.app.alarm.AlarmSkip
import fr.reveil.app.alarm.Notifications
import fr.reveil.app.data.EventLog
import fr.reveil.app.domain.RingTarget
import fr.reveil.app.domain.UpcomingActions
import fr.reveil.app.domain.withDayState
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import fr.reveil.app.ReveilApp
import fr.reveil.app.alarm.AlarmScheduler
import fr.reveil.app.alarm.AlarmService
import fr.reveil.app.data.AudioFiles
import fr.reveil.app.data.AutoBackup
import fr.reveil.app.data.CalendarSync
import fr.reveil.app.data.ConfigCodec
import fr.reveil.app.domain.NextOccurrence
import fr.reveil.app.domain.OnceDate
import fr.reveil.app.domain.TimerActions
import fr.reveil.app.domain.resolved
import fr.reveil.app.model.Alarm
import fr.reveil.app.model.AppData
import fr.reveil.app.model.AppSettings
import fr.reveil.app.domain.SKIP_ONCE_LABEL
import fr.reveil.app.model.Profile
import fr.reveil.app.alarm.StopwatchOps
import fr.reveil.app.model.ExceptionKind
import fr.reveil.app.model.Stopwatch
import fr.reveil.app.model.TimerItem
import java.time.ZonedDateTime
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
        store.update { d ->
            val today = LocalDate.now().toString()
            t(d).let { n -> n.copy(exceptions = n.exceptions.filterNot { it.label == SKIP_ONCE_LABEL && it.end < today }) }
        }
        AlarmScheduler.rescheduleAll(ctx)
        AutoBackup.request(ctx)
    }

    fun newAlarm(): Alarm =
        (data.value.settings.alarmTemplate ?: Alarm(id = 0)).copy(id = (data.value.alarms.maxOfOrNull { it.id } ?: 0) + 1)

    /** Modèle des nouvelles alarmes : tout sauf le nom et les dates propres à l'alarme ; null = réglages d'origine. */
    fun setAlarmTemplate(a: Alarm?) = updateSettings {
        it.copy(alarmTemplate = a?.copy(id = 0, label = "", enabled = true, onceDate = null, dates = emptyList(), weekRefDate = null))
    }

    fun save(a: Alarm) {
        commit { d ->
            val list = if (d.alarms.any { it.id == a.id }) d.alarms.map { if (it.id == a.id) a else it } else d.alarms + a
            d.copy(alarms = list, snoozes = if (a.enabled) d.snoozes else d.snoozes.filter { it.alarmId != a.id })
        }
        AudioFiles.cleanup(ctx, data.value)
    }

    /** Crée la copie et retourne son identifiant. */
    fun duplicate(a: Alarm): Int {
        val newId = newAlarm().id
        val copy = a.copy(id = newId, label = (a.label.ifBlank { "Alarme" } + " (copie)").take(40), enabled = true)
        // La copie reprend TOUT : réglages, fichier audio, et exceptions propres à l'alarme d'origine.
        val now = System.currentTimeMillis()
        val dupEx = data.value.exceptions.filter { it.alarmId == a.id && it.label != SKIP_ONCE_LABEL }
            .mapIndexed { i, e -> e.copy(id = now + i, alarmId = newId) }
        if (dupEx.isNotEmpty()) commit { d -> d.copy(exceptions = d.exceptions + dupEx) }
        save(copy)
        return newId
    }

    /** Ne pas sonner uniquement à la prochaine occurrence ; l'alarme reste active ensuite. */
    fun skipNext(id: Int) { if (fr.reveil.app.alarm.AlarmSkip.skipNext(ctx, id)) marksChanged() }

    // ----- Jours marqués dans le calendrier (congés / jours forcés), au jour le jour -----
    /** Congé, jour forcé ou retour aux règles normales, pour un ou plusieurs jours. */
    fun setDayState(dates: Collection<LocalDate>, kind: ExceptionKind?) = commit { it.withDayState(dates, kind) }

    // ----- Accueil : sauter ou décaler le prochain réveil, avec annulation -----
    private var beforeAction: AppData? = null

    fun skipUpcoming(t: RingTarget) { beforeAction = data.value; AlarmSkip.skipUpcoming(ctx, t) }
    fun postponeUpcoming(t: RingTarget) { beforeAction = data.value; AlarmSkip.postpone(ctx, t) }

    fun undoUpcoming(alarmId: Int) {
        val before = beforeAction ?: return
        beforeAction = null
        ctx.getSystemService(NotificationManager::class.java).cancel(Notifications.ID_SKIPPED)
        commit { UpcomingActions.undo(it, before, alarmId) }
        EventLog.add(ctx, "Action annulée depuis l'accueil")
    }

    fun marksChanged() {
        AlarmScheduler.rescheduleAll(ctx)
        AutoBackup.request(ctx)
    }

    fun clearMarks(kind: ExceptionKind) {
        store.update { d -> d.copy(marks = d.marks.filterNot { it.kind == kind }) }
        marksChanged()
    }

    // ----- Minuteurs -----
    private fun updateTimers(t: (AppData) -> AppData) {
        store.update(t)
        AlarmScheduler.rescheduleAll(ctx)
    }

    fun timerAdd(ms: Long, label: String, start: Boolean) {
        val id = (data.value.timers.maxOfOrNull { it.id } ?: 0) + 1
        store.update { d -> d.copy(timers = d.timers + TimerItem(id, label.trim().take(40), ms)) }
        if (start) timerStart(id) else AlarmScheduler.rescheduleAll(ctx)
    }

    fun timerStart(id: Int) = updateTimers { TimerActions.start(it, id, System.currentTimeMillis()) }
    fun timerPause(id: Int) = updateTimers { TimerActions.pause(it, id, System.currentTimeMillis()) }
    fun timerReset(id: Int) = updateTimers { TimerActions.reset(it, id) }
    fun timerAddMinute(id: Int) = updateTimers { TimerActions.addMinute(it, id) }

    fun timerDelete(id: Int) {
        store.update { d -> d.copy(timers = d.timers.filterNot { it.id == id }) }
        AlarmScheduler.rescheduleAll(ctx)
    }

    // ----- Chronomètre (basé sur l'heure réelle : continue de tourner application fermée) -----
    fun exportJsonText(): String = store.exportJson()

    fun bulk(action: BulkAction, ids: Set<Int>) {
        when (action) {
            BulkAction.ENABLE -> ids.forEach { setEnabled(it, true) }
            BulkAction.DISABLE -> ids.forEach { setEnabled(it, false) }
            BulkAction.DUPLICATE -> ids.forEach { id -> data.value.alarms.firstOrNull { it.id == id }?.let { duplicate(it) } }
            BulkAction.DELETE -> ids.forEach { delete(it) }
        }
    }

    /** Recopie sur les alarmes [ids] les sections changées entre [base] et [edited]. */
    fun bulkEdit(ids: Set<Int>, base: Alarm, edited: Alarm) {
        commit { d -> d.copy(alarms = d.alarms.map { if (it.id in ids) BulkEdit.apply(it, base, edited) else it }) }
        AudioFiles.cleanup(ctx, data.value)
    }

    fun swToggle() = StopwatchOps.toggle(ctx)
    fun swLap() = StopwatchOps.lap(ctx)
    fun swReset() = StopwatchOps.reset(ctx)

    // ----- Profils : groupes d'alarmes activés d'un coup -----
    fun newProfileId() = (data.value.profiles.maxOfOrNull { it.id } ?: 0) + 1

    fun applyProfile(id: Int) {
        val p = data.value.profiles.firstOrNull { it.id == id } ?: return
        commit { d ->
            val alarms = d.alarms.map { a ->
                val on = a.id in p.alarmIds
                if (on == a.enabled) a else a.copy(enabled = on).let { if (on) it.resolved() else it }
            }
            d.copy(alarms = alarms, snoozes = d.snoozes.filter { s -> s.alarmId == AlarmScheduler.TEST_ID || alarms.any { it.id == s.alarmId && it.enabled } })
        }
    }

    fun saveProfile(p: Profile) = commit { d ->
        d.copy(profiles = if (d.profiles.any { it.id == p.id }) d.profiles.map { if (it.id == p.id) p else it } else d.profiles + p)
    }

    fun deleteProfile(id: Int) = commit { d -> d.copy(profiles = d.profiles.filterNot { it.id == id }) }

    // ----- Diagnostic -----
    /** Tests du Diagnostic : réglages d'origine. */
    fun scheduleTestIn(seconds: Int) {
        updateSettings { it.copy(testAlarm = null) }
        AlarmScheduler.scheduleTest(ctx, seconds)
    }

    /** Test depuis une alarme : ses réglages en cours (même non enregistrés), par le vrai chemin, dans 1 minute. */
    fun testAlarmIn1Min(a: Alarm) {
        updateSettings { it.copy(testAlarm = a.copy(id = AlarmScheduler.TEST_ID)) }
        AlarmScheduler.scheduleTest(ctx, 60)
    }
    fun rescheduleNow() = AlarmScheduler.rescheduleAll(ctx)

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
                profiles = d.profiles.map { it.copy(alarmIds = it.alarmIds - id) },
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
        return importText(text)
    }

    fun restoreFromBackupFolder(): String {
        val text = AutoBackup.read(ctx) ?: return "Aucune sauvegarde trouvée dans le dossier choisi."
        return importText(text)
    }

    private fun importText(text: String): String {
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

enum class BulkAction { ENABLE, DISABLE, DUPLICATE, DELETE }
