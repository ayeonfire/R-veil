package fr.reveil.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import fr.reveil.app.domain.Format
import fr.reveil.app.domain.SKIP_ONCE_LABEL
import fr.reveil.app.model.AppData
import fr.reveil.app.model.CalendarException
import fr.reveil.app.model.ExceptionKind
import fr.reveil.app.model.HolidayRegion
import fr.reveil.app.ui.theme.ButtonShape
import java.time.LocalDate

fun daysBetween(a: LocalDate, b: LocalDate): List<LocalDate> {
    val (s, e) = if (b.isBefore(a)) b to a else a to b
    return generateSequence(s) { it.plusDays(1) }.takeWhile { !it.isAfter(e) }.toList()
}

private fun ranges(days: Collection<LocalDate>): String {
    val out = mutableListOf<Pair<LocalDate, LocalDate>>()
    for (d in days.sorted()) {
        val last = out.lastOrNull()
        if (last != null && last.second.plusDays(1) == d) out[out.size - 1] = last.first to d else out += d to d
    }
    return out.joinToString(" ; ") { (s, e) -> if (s == e) Format.shortDate(s) else "${Format.shortDate(s)} → ${Format.shortDate(e)}" }
}

/** Tout ce qui peut empêcher (ou forcer) une sonnerie, dans l'ordre de priorité appliqué par NextOccurrence. */
@Composable
fun NoRingScreen(data: AppData, vm: MainViewModel, onBack: () -> Unit) {
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<CalendarException?>(null) }
    var creating by remember { mutableStateOf(false) }
    var clear by remember { mutableStateOf<ExceptionKind?>(null) }
    val leave = data.marks.filter { it.kind == ExceptionKind.SKIP }.map { LocalDate.parse(it.date) }
    val force = data.marks.filter { it.kind == ExceptionKind.FORCE }.map { LocalDate.parse(it.date) }
    val s = data.settings
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    SubPage("Jours sans réveil", onBack) {
        Text("Tout ce qui peut empêcher un réveil de sonner est ici. En cas de conflit, un jour forcé l'emporte sur tout le reste.", style = MaterialTheme.typography.bodyMedium, color = muted)
        AccentButton(onClick = { adding = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Ajouter une période de congé") }
        Column(verticalArrangement = Arrangement.spacedBy(if (fr.reveil.app.ui.theme.LocalAmbiance.current == fr.reveil.app.model.Ambiance.EPUREE) 0.dp else 12.dp)) {
            Section("Jours forcés", if (force.isEmpty()) "Aucun" else "${force.size} jour(s) : ${ranges(force)}") {
                Text("Les réveils sonnent ces jours-là, même en congé ou un jour férié. Un jour se force depuis le calendrier.", style = MaterialTheme.typography.bodyMedium)
                if (force.isNotEmpty()) {
                    Text(ranges(force), style = MaterialTheme.typography.bodyMedium, color = muted)
                    TextButton(onClick = { clear = ExceptionKind.FORCE }) { Text("Effacer les jours forcés") }
                }
            }
            Section("Congés", if (leave.isEmpty()) "Aucun" else "${leave.size} jour(s) : ${ranges(leave)}") {
                Text("Aucun réveil ces jours-là, sauf les réveils « Une fois ».", style = MaterialTheme.typography.bodyMedium)
                if (leave.isNotEmpty()) {
                    Text(ranges(leave), style = MaterialTheme.typography.bodyMedium, color = muted)
                    TextButton(onClick = { clear = ExceptionKind.SKIP }) { Text("Effacer tous les congés") }
                }
            }
            Section("Agenda du téléphone", if (s.calendarSyncEnabled) "${data.calendarSkips.size} jour(s) sans réveil trouvés" else "Non utilisé") { CalendarSkipSettings(data, vm) }
            Section("Jours fériés", s.region.label) {
                ChipRow(HolidayRegion.entries, s.region, { it.label }) { r -> vm.updateSettings { it.copy(region = r) } }
                val following = data.alarms.count { it.skipHolidays }
                Text(
                    "Calculés sur le téléphone, sans Internet. Chaque réveil choisit de les suivre ou non, dans sa section Exceptions : " +
                        "$following sur ${data.alarms.size} les suivent.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            val advanced = data.exceptions.filter { it.label != SKIP_ONCE_LABEL }
            Section("Exceptions avancées", if (advanced.isEmpty()) "Aucune" else "${advanced.size} : par réveil, périodes, chaque année") {
                Text("Pour les cas particuliers : exception limitée à un réveil, période répétée chaque année…", style = MaterialTheme.typography.bodyMedium)
                advanced.forEach { e ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { editing = e }, modifier = Modifier.weight(1f)) {
                            Text(describeException(e, data), Modifier.fillMaxWidth(), textAlign = TextAlign.Start, style = MaterialTheme.typography.bodyMedium)
                        }
                        IconButton(onClick = { vm.removeException(e.id) }) { Icon(Icons.Default.Delete, "Supprimer l'exception") }
                    }
                }
                OutlinedButton(shape = ButtonShape, onClick = { creating = true }) { Text("Ajouter une exception") }
            }
            val skipped = data.exceptions.filter { it.label == SKIP_ONCE_LABEL }
            if (skipped.isNotEmpty()) Section("Réveils sautés une fois", "${skipped.size} à venir") {
                skipped.forEach { e ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(describeException(e, data), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = { vm.removeException(e.id) }) { Text("Rétablir") }
                    }
                }
            }
        }
    }

    if (adding) PeriodDialog(onDismiss = { adding = false }) { a, b -> vm.setDayState(daysBetween(a, b), ExceptionKind.SKIP); adding = false }
    if (editing != null || creating) ExceptionDialog(data, editing, LocalDate.now(), onDismiss = { editing = null; creating = false }) { e ->
        if (editing != null) vm.updateException(e) else vm.addException(e)
        editing = null; creating = false
    }
    clear?.let { k ->
        val skip = k == ExceptionKind.SKIP
        ConfirmDialog(
            if (skip) "Effacer tous les congés ?" else "Effacer les jours forcés ?",
            if (skip) "${leave.size} jour(s) : les réveils sonneront de nouveau à ces dates." else "${force.size} jour(s) reprendront les règles habituelles.",
            "Effacer", onDismiss = { clear = null },
        ) { vm.clearMarks(k) }
    }
}

@Composable
private fun DateRange(start: LocalDate, end: LocalDate, onChange: (LocalDate, LocalDate) -> Unit) {
    var pick by remember { mutableStateOf(0) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton(shape = ButtonShape, modifier = Modifier.weight(1f), onClick = { pick = 1 }) { Text("Du " + Format.shortDate(start)) }
        OutlinedButton(shape = ButtonShape, modifier = Modifier.weight(1f), onClick = { pick = 2 }) { Text("au " + Format.shortDate(end)) }
    }
    if (pick == 1) DateDialog(start, { pick = 0 }) { onChange(it, if (end.isBefore(it)) it else end) }
    if (pick == 2) DateDialog(end, { pick = 0 }) { onChange(start, if (it.isBefore(start)) start else it) }
}

@Composable
private fun PeriodDialog(onDismiss: () -> Unit, onSave: (LocalDate, LocalDate) -> Unit) {
    var start by remember { mutableStateOf(LocalDate.now()) }
    var end by remember { mutableStateOf(LocalDate.now()) }
    val n = java.time.temporal.ChronoUnit.DAYS.between(start, end) + 1
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Période de congé") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                DateRange(start, end) { a, b -> start = a; end = b }
                Text(if (n > 366) "Un an au maximum." else "$n jour(s) sans réveil, sauf les réveils « Une fois ».", style = MaterialTheme.typography.bodyMedium)
            }
        },
        confirmButton = { TextButton(enabled = n <= 366, onClick = { onSave(start, end) }) { Text("Ajouter") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}

@Composable
private fun ExceptionDialog(data: AppData, ini: CalendarException?, defaultDay: LocalDate, onDismiss: () -> Unit, onSave: (CalendarException) -> Unit) {
    var label by remember { mutableStateOf(ini?.label ?: "") }
    var kind by remember { mutableStateOf(ini?.kind ?: ExceptionKind.SKIP) }
    var alarmId by remember { mutableStateOf(ini?.alarmId) }
    var yearly by remember { mutableStateOf(ini?.yearly ?: false) }
    var start by remember { mutableStateOf(ini?.let { runCatching { LocalDate.parse(it.start) }.getOrNull() } ?: defaultDay) }
    var end by remember { mutableStateOf(ini?.let { runCatching { LocalDate.parse(it.end) }.getOrNull() } ?: defaultDay) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (ini == null) "Nouvelle exception" else "Modifier l'exception") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(label, { label = it.take(40) }, label = { Text("Nom") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                ChipRow(ExceptionKind.entries, kind, { it.label() }) { kind = it }
                ChipRow(listOf<Int?>(null) + data.alarms.map { it.id }, alarmId,
                    { id -> if (id == null) "Toutes les alarmes" else data.alarms.firstOrNull { it.id == id }?.label?.ifBlank { "Alarme $id" } ?: "Alarme $id" }) { alarmId = it }
                DateRange(start, end) { a, b -> start = a; end = b }
                ToggleRow("Se répète chaque année", yearly) { yearly = it }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    (ini ?: CalendarException(System.currentTimeMillis(), "", start.toString(), end.toString()))
                        .copy(label = label.trim(), start = start.toString(), end = end.toString(), kind = kind, alarmId = alarmId, yearly = yearly),
                )
            }) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}
