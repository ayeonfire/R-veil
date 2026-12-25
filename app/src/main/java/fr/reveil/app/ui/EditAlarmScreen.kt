@file:OptIn(ExperimentalMaterial3Api::class)

package fr.reveil.app.ui

import fr.reveil.app.ui.theme.accentText
import fr.reveil.app.domain.BulkEdit
import fr.reveil.app.ui.theme.SquircleShape
import fr.reveil.app.ui.theme.ButtonShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Info
import android.app.Activity
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.SystemClock
import fr.reveil.app.alarm.AlarmSounds
import fr.reveil.app.domain.VolumeRamp
import android.media.RingtoneManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.IntentCompat
import fr.reveil.app.alarm.Haptics
import fr.reveil.app.data.AudioFiles
import fr.reveil.app.data.ConfigCodec
import fr.reveil.app.domain.DataValidator
import fr.reveil.app.domain.Format
import fr.reveil.app.domain.NextOccurrence
import fr.reveil.app.domain.SnoozePolicy
import fr.reveil.app.domain.exceptionsFor
import fr.reveil.app.domain.resolved
import fr.reveil.app.alarm.MusicLauncher
import android.widget.Toast
import fr.reveil.app.model.AfterLastSnooze
import fr.reveil.app.model.Alarm
import fr.reveil.app.model.AppData
import fr.reveil.app.model.DayTime
import fr.reveil.app.model.RampCurve
import fr.reveil.app.model.ScheduleMode
import fr.reveil.app.model.SoundSource
import fr.reveil.app.model.VibrationMode
import fr.reveil.app.model.VibrationPattern
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.ZonedDateTime

private val AlarmSaver = Saver<Alarm, String>(
    save = { ConfigCodec.encodeAlarm(it) },
    restore = { ConfigCodec.decodeAlarm(it) },
)

@Composable
fun EditAlarmScreen(
    initial: Alarm, data: AppData, isNew: Boolean,
    onSave: (Alarm) -> Unit, onDelete: (Int) -> Unit, onBack: () -> Unit, onPreview: (Alarm) -> Unit,
    onDuplicate: (Alarm) -> Unit,
    onMakeTemplate: (Alarm) -> Unit,
    onTest: (Alarm) -> Unit,
) {
    var a by rememberSaveable(initial.id, stateSaver = AlarmSaver) { mutableStateOf(initial) }
    var showTime by remember { mutableStateOf(false) }
    var confirmExit by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val dirty = a != initial
    val eff = a.resolved() // date automatique de l'alarme « une fois »
    BackHandler(enabled = dirty) { confirmExit = true }
    val next = remember(eff, data) {
        NextOccurrence.next(eff.copy(enabled = true), ZonedDateTime.now(), data.settings.region, data.exceptionsFor(a))
    }
    val blocked = if (next != null) null else remember(eff, data) {
        "Ne sonnera pas : " + NextOccurrence.blockedReason(eff, ZonedDateTime.now(), data.settings.region, data.exceptionsFor(a))
    }
    val error = remember(eff) { DataValidator.validateAlarm(eff).firstOrNull()?.substringAfter(" : ") }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = pageBarColors(),
                title = { Text(if (isNew) "Nouvelle alarme" else "Modifier") },
                navigationIcon = { IconButton(onClick = { if (dirty) confirmExit = true else onBack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour") } },
                actions = {
                    if (!isNew) TextButton(onClick = { onDuplicate(a) }) { Text("Dupliquer") }
                    if (!isNew) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Default.Delete, "Supprimer") }
                },
            )
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Column(Modifier.navigationBarsPadding().padding(16.dp)) {
                    error?.let { Text(it.replaceFirstChar { c -> c.uppercase() }, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(bottom = 8.dp)) }
                    if (error == null && !a.enabled) Text("Réveil désactivé : il ne sonnera pas.", modifier = Modifier.padding(bottom = 8.dp))
                    if (error == null && a.enabled) blocked?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(bottom = 8.dp)) }
                    AccentButton(onClick = { onSave(eff) }, enabled = error == null,
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                    ) { Text("Enregistrer", fontSize = 17.sp) }
                }
            }
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 1. Heure et nom
            Surface(
                shape = SquircleShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (a.mode == ScheduleMode.EVEN_ODD) {
                        fun times(l: List<DayTime>) = l.map { Format.minutes(it.minuteOfDay) }.distinct().joinToString(" / ").ifEmpty { "—" }
                        Text("Semaines paires : ${times(a.evenWeek)}", style = MaterialTheme.typography.headlineSmall)
                        Text("Semaines impaires : ${times(a.oddWeek)}", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "Les heures se règlent jour par jour dans « Planification » ci-dessous.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Text(
                            Format.minutes(a.minuteOfDay),
                            style = MaterialTheme.typography.displayLarge.copy(fontSize = 76.sp),
                            modifier = Modifier.clip(SquircleShape(16.dp)).clickable { showTime = true }.padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                        Text("Touchez l'heure pour la modifier", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    OutlinedTextField(
                        value = a.label, onValueChange = { a = a.copy(label = it.take(40)) },
                        label = { Text("Nom de l'alarme") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    )
                    Surface(shape = SquircleShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                        Text(
                            if (!a.enabled) "Désactivé" else next?.let { "Sonnera ${Format.dayLabel(it.toLocalDate())} à ${Format.time(it)}" }
                                ?: (blocked ?: "Ne sonnera pas"),
                            Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }

            ToggleRow("Réveil activé", a.enabled) { a = a.copy(enabled = it) }

            Section("Planification", scheduleSummary(a), initiallyOpen = isNew || a.mode == ScheduleMode.EVEN_ODD, icon = Icons.Default.DateRange) { ScheduleEditor(a) { a = it } }
            Section("Sonnerie", a.soundName ?: "Sonnerie d'alarme du téléphone", icon = Icons.Default.Notifications) { SoundEditor(a) { a = it } }
            Section("Volume progressif", "${a.volumeStart} % → ${a.volumeEnd} % en ${a.rampSeconds} s · ${a.curve.label()}", icon = Icons.Default.PlayArrow) {
                VolumeEditor(a, { a = it }, onTest = { onPreview(eff) })
            }
            Section("Relance (snooze)", if (a.snoozeEnabled) "${a.snoozeMinutes} min, ${a.snoozeMax} fois" else "Désactivée", icon = Icons.Default.Refresh) {
                SnoozeEditor(a) { a = it }
            }
            Section("Vibration", a.vibration.label(), icon = Icons.Default.Phone) { VibrationEditor(a) { a = it } }
            Section("Exceptions", if (a.skipHolidays) "Jours fériés exclus" else "Sonne aussi les jours fériés", icon = Icons.Default.Info) {
                ExceptionsEditor(a, data) { a = it }
            }
            val ctx = LocalContext.current
            FilledTonalButton(shape = ButtonShape, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), onClick = {
                onTest(eff.copy(enabled = true))
                Toast.makeText(ctx, "Test dans 1 minute avec ces réglages : verrouillez le téléphone et patientez", Toast.LENGTH_LONG).show()
            }) { Text("Tester : sonner dans 1 minute") }
            OutlinedButton(shape = ButtonShape, modifier = Modifier.fillMaxWidth(), onClick = {
                onMakeTemplate(eff)
                Toast.makeText(ctx, "Les nouvelles alarmes reprendront ces réglages", Toast.LENGTH_SHORT).show()
            }) { Text("Utiliser ces réglages pour les nouvelles alarmes") }
        }
    }
    if (confirmDelete) ConfirmDialog(
        "Supprimer ce réveil ?", "« ${a.label.ifBlank { Format.minutes(a.minuteOfDay) }} » et ses exceptions seront supprimés.", "Supprimer",
        onDismiss = { confirmDelete = false },
    ) { onDelete(a.id) }
    if (showTime) TimeDialog(a.minuteOfDay, onDismiss = { showTime = false }) { a = a.copy(minuteOfDay = it) }
    if (confirmExit) AlertDialog(
        onDismissRequest = { confirmExit = false },
        title = { Text("Enregistrer les modifications ?") },
        text = { Text(error?.let { "Impossible d'enregistrer : $it" } ?: "Sans enregistrement, vos changements seront perdus.") },
        confirmButton = { TextButton(enabled = error == null, onClick = { confirmExit = false; onSave(eff) }) { Text("Enregistrer") } },
        dismissButton = { TextButton(onClick = { confirmExit = false; onBack() }) { Text("Abandonner") } },
    )
}

/** Modification groupée depuis la sélection multiple : seules les sections changées sont appliquées. */
@Composable
fun BulkEditScreen(ids: Set<Int>, data: AppData, onApply: (base: Alarm, edited: Alarm) -> Unit, onBack: () -> Unit) {
    val base = remember(ids) { data.alarms.first { it.id in ids } }
    var a by remember(ids) { mutableStateOf(base) }
    var confirmExit by remember { mutableStateOf(false) }
    val parts = BulkEdit.changed(base, a)
    BackHandler(enabled = parts.isNotEmpty()) { confirmExit = true }
    Scaffold(
        topBar = {
            TopAppBar(
                colors = pageBarColors(),
                title = { Text("Modifier ${ids.size} alarmes") },
                navigationIcon = { IconButton(onClick = { if (parts.isNotEmpty()) confirmExit = true else onBack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour") } },
            )
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Column(Modifier.navigationBarsPadding().padding(16.dp)) {
                    Text(
                        if (parts.isEmpty()) "Modifiez une section pour l'appliquer aux ${ids.size} alarmes."
                        else "Sera appliqué : " + parts.joinToString(", ") { it.label.lowercase() },
                        style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 8.dp),
                    )
                    AccentButton(enabled = parts.isNotEmpty(), onClick = { onApply(base, a) },
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                    ) { Text("Appliquer aux ${ids.size} alarmes", fontSize = 17.sp) }
                }
            }
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Point de départ : les réglages de « ${base.label.ifBlank { Format.minutes(base.minuteOfDay) }} ». " +
                    "Seules les sections que vous changez seront recopiées ; l'heure, les jours et le nom de chaque alarme ne bougent pas.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Section("Sonnerie", a.soundName ?: "Sonnerie d'alarme du téléphone", icon = Icons.Default.Notifications) { SoundEditor(a) { a = it } }
            Section("Volume progressif", "${a.volumeStart} % → ${a.volumeEnd} % en ${a.rampSeconds} s · ${a.curve.label()}", icon = Icons.Default.PlayArrow) {
                VolumeEditor(a, { a = it }, onTest = null)
            }
            Section("Relance (snooze)", if (a.snoozeEnabled) "${a.snoozeMinutes} min, ${a.snoozeMax} fois" else "Désactivée", icon = Icons.Default.Refresh) {
                SnoozeEditor(a) { a = it }
            }
            Section("Vibration", a.vibration.label(), icon = Icons.Default.Phone) { VibrationEditor(a) { a = it } }
            Section("Exceptions", if (a.skipHolidays) "Jours fériés exclus" else "Sonne aussi les jours fériés", icon = Icons.Default.Info) {
                ExceptionsEditor(a, data, showList = false) { a = it }
            }
        }
    }
    if (confirmExit) AlertDialog(
        onDismissRequest = { confirmExit = false },
        title = { Text("Appliquer les modifications ?") },
        text = { Text("Sans cela, vos changements seront perdus.") },
        confirmButton = { TextButton(onClick = { confirmExit = false; onApply(base, a) }) { Text("Appliquer") } },
        dismissButton = { TextButton(onClick = { confirmExit = false; onBack() }) { Text("Abandonner") } },
    )
}

private fun withMode(a: Alarm, m: ScheduleMode): Alarm = when (m) {
    ScheduleMode.ONCE -> a.copy(mode = m, onceDate = a.onceDate ?: nextDateFor(a.minuteOfDay).toString())
    ScheduleMode.WEEKLY -> a.copy(mode = m, weekDays = a.weekDays.ifEmpty { setOf(1, 2, 3, 4, 5) })
    ScheduleMode.EVEN_ODD ->
        if (a.evenWeek.isEmpty() && a.oddWeek.isEmpty()) a.copy(
            mode = m,
            evenWeek = (1..5).map { DayTime(it, a.minuteOfDay) },
            oddWeek = (1..5).map { DayTime(it, a.minuteOfDay) },
        ) else a.copy(mode = m)
    ScheduleMode.DATES -> a.copy(mode = m)
}

@Composable
private fun ScheduleEditor(a: Alarm, onChange: (Alarm) -> Unit) {
    var pickDate by remember { mutableStateOf(false) }
    ChipRow(ScheduleMode.entries, a.mode, { it.label() }) { onChange(withMode(a, it)) }
    when (a.mode) {
        ScheduleMode.ONCE -> {
            if (a.onceAuto) {
                val d = fr.reveil.app.domain.OnceDate.next(a.minuteOfDay)
                Text(
                    "Sonnera ${Format.dayLabel(d)} à ${Format.minutes(a.minuteOfDay)} (prochaine occurrence de cette heure).",
                    style = MaterialTheme.typography.bodyMedium,
                )
                TextButton(onClick = { onChange(a.copy(onceAuto = false, onceDate = d.toString())) }) { Text("Choisir une date précise") }
            } else {
                OutlinedButton(shape = ButtonShape, onClick = { pickDate = true }) {
                    Text("Date : " + (a.onceDate?.let { Format.shortDate(LocalDate.parse(it)) } ?: "à choisir"))
                }
                TextButton(onClick = { onChange(a.copy(onceAuto = true)) }) { Text("Automatique : prochaine occurrence de l'heure") }
                if (pickDate) DateDialog(a.onceDate?.let { LocalDate.parse(it) }, { pickDate = false }) {
                    onChange(a.copy(onceDate = it.toString()))
                }
            }
        }
        ScheduleMode.WEEKLY -> {
            DaySelector(a.weekDays) { onChange(a.copy(weekDays = it)) }
            val thisMonday = LocalDate.now().with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
            ToggleRow(
                "Une semaine sur deux", a.everyOtherWeek,
                subtitle = "Alternance continue, sans cassure en fin d'année",
            ) { on ->
                onChange(if (on) a.copy(everyOtherWeek = true, weekRefDate = a.weekRefDate ?: thisMonday.toString()) else a.copy(everyOtherWeek = false))
            }
            if (a.everyOtherWeek) {
                val thisOn = NextOccurrence.weekIsOn(a, LocalDate.now())
                ChipRow(listOf(true, false), thisOn, { if (it) "Cette semaine sonne" else "Cette semaine ne sonne pas" }) { on ->
                    onChange(a.copy(weekRefDate = (if (on) thisMonday else thisMonday.plusWeeks(1)).toString()))
                }
            }
        }
        ScheduleMode.EVEN_ODD -> {
            val today = LocalDate.now()
            Text(
                "Cette semaine : n° ${NextOccurrence.isoWeek(today)} (${if (NextOccurrence.isEvenWeek(today)) "paire" else "impaire"}). " +
                    "Numérotation ISO 8601 : une année de 53 semaines enchaîne deux semaines impaires (53 puis 1).",
                style = MaterialTheme.typography.bodySmall,
            )
            WeekTimes("Semaines paires", a.evenWeek) { onChange(a.copy(evenWeek = it)) }
            WeekTimes("Semaines impaires", a.oddWeek) { onChange(a.copy(oddWeek = it)) }
            var baseDialog by remember { mutableStateOf(false) }
            OutlinedButton(shape = ButtonShape, onClick = { baseDialog = true }) { Text("Heure des jours forcés : ${Format.minutes(a.minuteOfDay)}") }
            if (baseDialog) TimeDialog(a.minuteOfDay, onDismiss = { baseDialog = false }) { onChange(a.copy(minuteOfDay = it)) }
        }
        ScheduleMode.DATES -> {
            a.dates.sorted().forEach { d ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(Format.shortDate(LocalDate.parse(d)), Modifier.weight(1f))
                    IconButton(onClick = { onChange(a.copy(dates = a.dates - d)) }) { Icon(Icons.Default.Close, "Retirer") }
                }
            }
            OutlinedButton(shape = ButtonShape, onClick = { pickDate = true }) { Text("Ajouter une date") }
            if (pickDate) DateDialog(null, { pickDate = false }) {
                onChange(a.copy(dates = (a.dates + it.toString()).distinct()))
            }
        }
    }
}

@Composable
private fun WeekTimes(title: String, list: List<DayTime>, onChange: (List<DayTime>) -> Unit) {
    var editDay by remember { mutableStateOf<Int?>(null) }
    var allDialog by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.accentText)
        if (list.isNotEmpty()) TextButton(onClick = { allDialog = true }) { Text("Même heure partout") }
    }
    if (allDialog) TimeDialog(list.firstOrNull()?.minuteOfDay ?: (7 * 60), onDismiss = { allDialog = false }) { m ->
        onChange(list.map { it.copy(minuteOfDay = m) })
    }
    (1..7).forEach { d ->
        val entry = list.firstOrNull { it.day == d }
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = entry != null, onCheckedChange = { c ->
                onChange(
                    if (c) (list + DayTime(d, list.firstOrNull()?.minuteOfDay ?: (7 * 60))).sortedBy { it.day }
                    else list.filter { it.day != d },
                )
            })
            Text(dayName(d), Modifier.weight(1f))
            if (entry != null) TextButton(onClick = { editDay = d }) { Text(Format.minutes(entry.minuteOfDay), fontSize = 18.sp) }
        }
    }
    val d = editDay
    val current = d?.let { day -> list.firstOrNull { it.day == day } }
    if (d != null && current != null) {
        TimeDialog(current.minuteOfDay, onDismiss = { editDay = null }) { m ->
            onChange(list.map { if (it.day == d) it.copy(minuteOfDay = m) else it })
        }
    }
}

@Composable
private fun SoundEditor(a: Alarm, onChange: (Alarm) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val current by rememberUpdatedState(a)
    val change by rememberUpdatedState(onChange)
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val ringtonePicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val uri = r.data?.let { IntentCompat.getParcelableExtra(it, RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java) }
        val name = uri?.let { runCatching { RingtoneManager.getRingtone(ctx, it)?.getTitle(ctx) }.getOrNull() }
        change(current.copy(sound = SoundSource.SYSTEM, soundUri = uri?.toString(), soundName = name ?: "Sonnerie d'alarme par défaut", clipStartMs = 0, clipEndMs = 0))
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true; error = null
        scope.launch {
            val res = withContext(Dispatchers.IO) { runCatching { AudioFiles.import(ctx, uri) } }
            busy = false
            res.onSuccess { f ->
                change(current.copy(sound = SoundSource.FILE, soundUri = f.path, soundName = f.name, clipStartMs = 0, clipEndMs = 0))
            }.onFailure { error = it.message ?: "Fichier illisible" }
        }
    }

    ChipRow(SoundSource.entries, a.sound, { it.label() }) { s ->
        when (s) {
            SoundSource.SYSTEM -> ringtonePicker.launch(
                Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Sonnerie du réveil"),
            )
            SoundSource.FILE -> filePicker.launch(arrayOf("audio/*"))
            SoundSource.BUNDLED -> onChange(a.copy(sound = SoundSource.BUNDLED, soundUri = null, soundName = "Carillon intégré", clipStartMs = 0, clipEndMs = 0))
            SoundSource.PLAYLIST -> if (a.sound != SoundSource.PLAYLIST) {
                onChange(a.copy(sound = SoundSource.PLAYLIST, soundUri = null, soundName = "Playlist YouTube Music", clipStartMs = 0, clipEndMs = 0))
            }
        }
    }

    if (a.sound == SoundSource.PLAYLIST) {
        PlaylistEditor(a, onChange)
        return
    }
    Text("Sélection : ${a.soundName ?: "sonnerie d'alarme du téléphone"}", style = MaterialTheme.typography.bodyMedium)
    val missing = a.sound == SoundSource.FILE && (a.soundUri == null || !File(a.soundUri).exists())
    if (missing) Text("Fichier introuvable : la sonnerie du téléphone sera utilisée à la place.", color = MaterialTheme.colorScheme.error)
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    if (a.sound == SoundSource.FILE) Text(
        "Le sélecteur de fichiers donne aussi accès à OneDrive si l'application OneDrive est installée. " +
            "Le fichier est copié dans l'application : il sonnera même sans connexion.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (a.sound == SoundSource.FILE && !missing && a.soundUri != null) ClipEditor(a, a.soundUri, onChange)
}

@Composable
private fun PlaylistEditor(a: Alarm, onChange: (Alarm) -> Unit) {
    val ctx = LocalContext.current
    OutlinedTextField(
        value = a.musicAppUrl ?: "",
        onValueChange = { onChange(a.copy(musicAppUrl = it.trim().ifBlank { null })) },
        label = { Text("Lien de la playlist") },
        placeholder = { Text("https://music.youtube.com/watch?v=…&list=…") },
        singleLine = true, modifier = Modifier.fillMaxWidth(),
    )
    ToggleRow("Lecture aléatoire", a.musicShuffle, subtitle = "Commence par un titre tiré au hasard dans la playlist") {
        onChange(a.copy(musicShuffle = it))
    }
    if (!a.musicAppUrl.isNullOrBlank()) OutlinedButton(shape = ButtonShape, onClick = {
        MusicLauncher.testSequence(ctx, a.musicAppUrl.trim(), a.musicShuffle) { Toast.makeText(ctx, it, Toast.LENGTH_LONG).show() }
    }) { Text("Tester comme au réveil (16 s)") }
    val pkg = remember { MusicLauncher.pickPackage(ctx) }
    Text(
        if (pkg == null) "Aucune application YouTube Music détectée : la sonnerie du téléphone sonnera à la place. " +
            "Choisissez l'application dans Paramètres › Sons et nouveaux réveils."
        else "Lue par ${MusicLauncher.labelOf(ctx, pkg) ?: pkg} (à changer dans Paramètres › Sons et nouveaux réveils).",
        style = MaterialTheme.typography.bodyMedium,
        color = if (pkg == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
    )
    Text(
        "Le téléphone vibre et laisse 8 s à la playlist pour démarrer ; sans musique, la sonnerie du téléphone prend le relais, " +
            "et elle reprend si la musique s'arrête. Le volume Médias suit la montée du volume. En « Ne pas déranger », " +
            "la sonnerie du téléphone sonne directement.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun ClipEditor(a: Alarm, path: String, onChange: (Alarm) -> Unit) {
    val duration = remember(path) { AudioFiles.duration(path) }
    if (duration <= 1000) return
    val end = if (a.clipEndMs in 1..duration) a.clipEndMs else duration
    var range by remember(path, a.clipStartMs, end) { mutableStateOf(a.clipStartMs.toFloat()..end.toFloat()) }
    Text("Extrait : ${Format.mmss(range.start.toLong())} → ${Format.mmss(range.endInclusive.toLong())} (durée totale ${Format.mmss(duration)})")
    RangeSlider(
        value = range,
        onValueChange = { range = it },
        valueRange = 0f..duration.toFloat(),
        onValueChangeFinished = {
            val s = range.start.toLong().coerceIn(0, duration - 1000)
            val e = maxOf(range.endInclusive.toLong(), s + 1000).coerceAtMost(duration)
            onChange(a.copy(clipStartMs = s, clipEndMs = if (e >= duration - 500) 0 else e))
        },
    )
    ToggleRow(
        "Répéter l'extrait en boucle", a.clipLoop,
        subtitle = if (a.clipLoop) null else "Sinon : la lecture continue jusqu'à la fin du morceau puis reprend au début de l'extrait.",
    ) { onChange(a.copy(clipLoop = it)) }
    PreviewButton(path, range.start.toLong(), range.endInclusive.toLong())
}

@Composable
private fun PreviewButton(path: String, startMs: Long, endMs: Long) {
    val scope = rememberCoroutineScope()
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    DisposableEffect(Unit) { onDispose { player?.release(); player = null } }
    OutlinedButton(shape = ButtonShape, onClick = click@{
        player?.let { it.release(); player = null; return@click }
        val mp = runCatching {
            MediaPlayer().apply { setDataSource(path); prepare(); seekTo(startMs.toInt()); start() }
        }.getOrNull() ?: return@click
        player = mp
        scope.launch {
            while (player === mp) {
                val done = runCatching { mp.currentPosition >= endMs || !mp.isPlaying }.getOrDefault(true)
                if (done) { mp.release(); if (player === mp) player = null; break }
                delay(100)
            }
        }
    }) {
        Icon(if (player != null) Icons.Default.Close else Icons.Default.PlayArrow, null)
        Spacer(Modifier.width(8.dp))
        Text(if (player != null) "Arrêter la préécoute" else "Préécouter l'extrait")
    }
}

@Composable
private fun VolumeEditor(a: Alarm, onChange: (Alarm) -> Unit, onTest: (() -> Unit)?) {
    LabeledSlider("Volume initial", a.volumeStart, 0..100, " %") { onChange(a.copy(volumeStart = it)) }
    LabeledSlider("Volume final", a.volumeEnd, 0..100, " %") { onChange(a.copy(volumeEnd = it)) }
    LabeledSlider("Durée de progression", a.rampSeconds, 0..180, " s") { onChange(a.copy(rampSeconds = it)) }
    ChipRow(RampCurve.entries, a.curve, { it.label() }) { onChange(a.copy(curve = it)) }
    if (a.curve == RampCurve.CUSTOM) {
        Text("Forme : ${if (a.customExponent < 1f) "monte vite au début" else "monte surtout à la fin"}", style = MaterialTheme.typography.bodySmall)
        Slider(value = a.customExponent, onValueChange = { onChange(a.copy(customExponent = it)) }, valueRange = 0.3f..4f)
    }
    CurvePreview(a, Modifier.fillMaxWidth().height(110.dp))
    RampPreview(a)
    Text(
        "100 % correspond au volume « Alarme » du téléphone. Le réveil ne le modifie pas, sauf s'il est à zéro : " +
            "il est alors réglé à 50 % le temps de la sonnerie.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (onTest != null) FilledTonalButton(shape = ButtonShape, onClick = onTest) {
        Icon(Icons.Default.PlayArrow, null); Spacer(Modifier.width(8.dp)); Text("Enregistrer et tester maintenant")
    }
}

@Composable
private fun SnoozeEditor(a: Alarm, onChange: (Alarm) -> Unit) {
    ToggleRow("Autoriser la relance", a.snoozeEnabled) { onChange(a.copy(snoozeEnabled = it)) }
    if (!a.snoozeEnabled) return
    LabeledSlider("Durée", a.snoozeMinutes, 1..30, " min") { onChange(a.copy(snoozeMinutes = it)) }
    LabeledSlider("Nombre de relances", a.snoozeMax, 1..10, "") { onChange(a.copy(snoozeMax = it)) }
    Text("Dernière sonnerie (bouton de relance masqué) :", style = MaterialTheme.typography.bodyMedium)
    ChipRow(AfterLastSnooze.entries, a.afterLastSnooze, { it.label() }) { onChange(a.copy(afterLastSnooze = it)) }
    Text(
        "Exemple : " + SnoozePolicy.ringTimes(a).joinToString(" → ") { Format.minutes(it) },
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.accentText,
    )
}

@Composable
private fun VibrationEditor(a: Alarm, onChange: (Alarm) -> Unit) {
    val ctx = LocalContext.current
    val hasVibrator = remember { Haptics.vibrator(ctx)?.hasVibrator() == true }
    if (!hasVibrator) { Text("Cet appareil ne dispose pas de vibreur compatible."); return }
    ChipRow(VibrationMode.entries, a.vibration, { it.label() }) { onChange(a.copy(vibration = it)) }
    if (a.vibration == VibrationMode.OFF) return
    ChipRow(VibrationPattern.entries, a.vibrationPattern, { it.label() }) {
        onChange(a.copy(vibrationPattern = it)); Haptics.preview(ctx, it)
    }
    if (a.vibration == VibrationMode.SYNC) Text(
        "L'intensité augmente avec le volume progressif (si le vibreur le permet).",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun ExceptionsEditor(a: Alarm, data: AppData, showList: Boolean = true, onChange: (Alarm) -> Unit) {
    ToggleRow(
        "Ne pas sonner les jours fériés", a.skipHolidays, subtitle = "Calendrier : ${data.settings.region.label}",
    ) { onChange(a.copy(skipHolidays = it)) }
    val once = showList && a.mode == ScheduleMode.ONCE
    if (once) Text(
        "Un réveil « Une fois » sonne même pendant vos congés et les absences de l'agenda.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (data.settings.calendarSyncEnabled && !once) ToggleRow(
        "Suivre l'agenda (congés, absences)", a.followCalendar,
        subtitle = "${data.calendarSkips.size} jour(s) sans réveil détecté(s) dans l'agenda",
    ) { onChange(a.copy(followCalendar = it)) }
    if (data.settings.bedtimeEnabled) ToggleRow(
        "Compter pour le rappel du coucher", a.bedtimeReminder,
        subtitle = "Désactivez pour une sieste ou une alarme secondaire",
    ) { onChange(a.copy(bedtimeReminder = it)) }
    if (!showList) return
    val mine = data.exceptions.filter { NextOccurrence.concerns(it, a) }
    if (mine.isEmpty()) {
        Text("Aucune exception. Congés, vacances ou jours forcés s'ajoutent depuis le Calendrier ou Paramètres › Jours sans réveil.", style = MaterialTheme.typography.bodySmall)
    } else {
        Text("Exceptions qui s'appliquent :", style = MaterialTheme.typography.bodyMedium)
        mine.forEach { Text("• " + describeException(it, data), style = MaterialTheme.typography.bodySmall) }
    }
}


/** Écoute la montée du volume sans enregistrer l'alarme ni afficher l'écran de réveil. */
@Composable
private fun RampPreview(a: Alarm) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val current by rememberUpdatedState(a)
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var job by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var level by remember { mutableStateOf(0f) }
    fun stop() {
        job?.cancel(); job = null
        player?.let { runCatching { it.stop() }; runCatching { it.release() } }
        player = null
    }
    DisposableEffect(Unit) { onDispose { stop() } }
    OutlinedButton(shape = ButtonShape, onClick = click@{
        if (player != null) { stop(); return@click }
        var mp: MediaPlayer? = null
        for (u in AlarmSounds.candidates(ctx, current.sound, current.soundUri)) {
            mp = runCatching {
                MediaPlayer().apply {
                    setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
                    setDataSource(ctx, u); isLooping = true; prepare()
                }
            }.getOrNull()
            if (mp != null) break
        }
        val started = mp
        if (started == null) { Toast.makeText(ctx, "Aucun son lisible", Toast.LENGTH_SHORT).show(); return@click }
        val from = if (current.sound == SoundSource.FILE) current.clipStartMs.toInt() else 0
        if (from > 0) started.seekTo(from)
        val g0 = VolumeRamp.playerGain(VolumeRamp.level(current, 0))
        started.setVolume(g0, g0); started.start(); player = started
        val t0 = SystemClock.elapsedRealtime()
        job = scope.launch {
            while (true) {
                val el = SystemClock.elapsedRealtime() - t0
                level = VolumeRamp.level(current, el)
                val g = VolumeRamp.playerGain(level)
                runCatching { started.setVolume(g, g) }
                if (el > current.rampSeconds * 1000L + 3000L) break
                delay(100)
            }
            stop()
        }
    }) {
        Icon(if (player != null) Icons.Default.Close else Icons.Default.PlayArrow, null)
        Spacer(Modifier.width(8.dp))
        Text(if (player != null) "Arrêter l'écoute" else "Écouter la montée du volume")
    }
    if (player != null) {
        LinearProgressIndicator(progress = { level.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
        Text("Volume : ${(level * 100).toInt()} % (durée du test : progression + 3 s)", style = MaterialTheme.typography.bodySmall)
    } else {
        Text("L'écoute utilise le volume « Alarme » actuel du téléphone.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
