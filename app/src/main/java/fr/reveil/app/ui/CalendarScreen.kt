@file:OptIn(ExperimentalMaterial3Api::class)

package fr.reveil.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import fr.reveil.app.domain.Format
import fr.reveil.app.domain.FrenchHolidays
import fr.reveil.app.domain.NextOccurrence
import fr.reveil.app.domain.allExceptions
import fr.reveil.app.domain.exceptionsFor
import fr.reveil.app.model.AppData
import fr.reveil.app.model.CalendarException
import fr.reveil.app.model.ExceptionKind
import java.time.DayOfWeek
import java.time.LocalDate

data class DayInfo(
    val date: LocalDate,
    val week: Int,
    val holiday: String?,
    val exceptions: List<String>,
    val rings: List<String>,
)

fun buildDays(data: AppData, start: LocalDate, count: Int): List<DayInfo> = (0 until count).map { i ->
    val d = start.plusDays(i.toLong())
    DayInfo(
        date = d,
        week = NextOccurrence.isoWeek(d),
        holiday = FrenchHolidays.nameOf(d, data.settings.region),
        exceptions = data.allExceptions().filter { NextOccurrence.covers(it, d) }
            .map { it.label.ifBlank { it.kind.label() } + if (it.kind == ExceptionKind.FORCE) " (forcé)" else "" },
        rings = data.alarms.filter { it.enabled }.mapNotNull { a ->
            NextOccurrence.occurrenceTime(a, d, data.settings.region, data.exceptionsFor(a))
                ?.let { t -> "%02d:%02d %s".format(t.hour, t.minute, a.label.ifBlank { "Alarme" }) }
        }.sorted(),
    )
}

@Composable
fun CalendarScreen(data: AppData, vm: MainViewModel, onBack: () -> Unit) {
    var adding by remember { mutableStateOf(false) }
    val days = remember(data) { buildDays(data, LocalDate.now(), 28) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Calendrier") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour") } },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                text = { Text("Exception") }, icon = { Icon(Icons.Default.Add, null) },
                onClick = { adding = true },
                containerColor = MaterialTheme.colorScheme.secondary, contentColor = MaterialTheme.colorScheme.onSecondary,
            )
        },
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, pad.calculateTopPadding() + 8.dp, 16.dp, pad.calculateBottomPadding() + 96.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { Text("Congés, vacances et exceptions", style = MaterialTheme.typography.titleMedium) }
            if (data.exceptions.isEmpty()) item {
                Text("Aucune exception. Ajoutez une période de congé, un jour exceptionnel, ou forcez une alarme à sonner.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(data.exceptions, key = { "ex${it.id}" }) { e ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(describeException(e, data), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    IconButton(onClick = { vm.removeException(e.id) }) { Icon(Icons.Default.Delete, "Supprimer l'exception") }
                }
            }
            item { Text("28 prochains jours", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 16.dp)) }
            items(days, key = { it.date.toString() }) { day ->
                Column {
                    if (day.date.dayOfWeek == DayOfWeek.MONDAY || day.date == days.first().date) {
                        Text(
                            "Semaine ${day.week} · ${if (day.week % 2 == 0) "paire" else "impaire"}",
                            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                        )
                    }
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Text(Format.dayLabel(day.date).replaceFirstChar { it.uppercase() }, Modifier.width(140.dp), fontWeight = FontWeight.SemiBold)
                        Column(Modifier.weight(1f)) {
                            day.holiday?.let { Text("Férié : $it", color = MaterialTheme.colorScheme.tertiary) }
                            day.exceptions.forEach { Text(it, color = MaterialTheme.colorScheme.secondary) }
                            if (day.rings.isEmpty()) Text("—", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            day.rings.forEach { Text(it) }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
    if (adding) ExceptionDialog(data, onDismiss = { adding = false }) { vm.addException(it); adding = false }
}

@Composable
private fun ExceptionDialog(data: AppData, onDismiss: () -> Unit, onAdd: (CalendarException) -> Unit) {
    var label by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf(ExceptionKind.SKIP) }
    var alarmId by remember { mutableStateOf<Int?>(null) }
    var yearly by remember { mutableStateOf(false) }
    val range = rememberDateRangePickerState()
    val start = range.selectedStartDateMillis
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "Fermer") }
                    Text("Nouvelle exception", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    Button(
                        enabled = start != null,
                        onClick = {
                            val s = start!!.utcMillisToDate()
                            val e = range.selectedEndDateMillis?.utcMillisToDate() ?: s
                            onAdd(CalendarException(System.currentTimeMillis(), label.trim(), s.toString(), e.toString(), kind, alarmId, yearly))
                        },
                    ) { Text("Ajouter") }
                }
                OutlinedTextField(label, { label = it.take(40) }, label = { Text("Nom (ex. Vacances d'été)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                ChipRow(ExceptionKind.entries, kind, { it.label() }) { kind = it }
                ChipRow(listOf<Int?>(null) + data.alarms.map { it.id }, alarmId,
                    { id -> if (id == null) "Toutes les alarmes" else data.alarms.first { it.id == id }.label.ifBlank { "Alarme $id" } }) { alarmId = it }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(yearly, { yearly = it }); Text("Se répète chaque année")
                }
                DateRangePicker(state = range, modifier = Modifier.weight(1f))
            }
        }
    }
}
