@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package fr.reveil.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import fr.reveil.app.domain.Format
import fr.reveil.app.domain.FrenchHolidays
import fr.reveil.app.domain.NextOccurrence
import fr.reveil.app.domain.allExceptions
import fr.reveil.app.domain.exceptionsFor
import fr.reveil.app.model.AppData
import fr.reveil.app.model.CalendarException
import fr.reveil.app.model.ExceptionKind
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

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

private val monthFmt = DateTimeFormatter.ofPattern("LLLL yyyy", Locale.FRENCH)

private data class ExDialog(
    val initial: CalendarException?,
    val ranges: List<Pair<LocalDate, LocalDate>>,
    val kind: ExceptionKind,
)

private fun groupRanges(days: Set<LocalDate>): List<Pair<LocalDate, LocalDate>> {
    val out = mutableListOf<Pair<LocalDate, LocalDate>>()
    for (d in days.sorted()) {
        val last = out.lastOrNull()
        if (last != null && last.second.plusDays(1) == d) out[out.size - 1] = last.first to d else out += d to d
    }
    return out
}

@Composable
fun CalendarScreen(data: AppData, vm: MainViewModel, onBack: () -> Unit) {
    var monthStr by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    val ym = YearMonth.parse(monthStr)
    var selected by remember { mutableStateOf<Set<LocalDate>>(emptySet()) }
    var rangeMode by remember { mutableStateOf(false) }
    var anchor by remember { mutableStateOf<LocalDate?>(null) }
    var focus by remember { mutableStateOf<LocalDate?>(LocalDate.now()) }
    var dialog by remember { mutableStateOf<ExDialog?>(null) }

    val first = ym.atDay(1)
    val offset = first.dayOfWeek.value - 1
    val rows = (offset + ym.lengthOfMonth() + 6) / 7
    val gridStart = first.minusDays(offset.toLong())
    val infos = remember(data, monthStr) { buildDays(data, gridStart, rows * 7).associateBy { it.date } }

    fun onDay(d: LocalDate) {
        focus = d
        if (rangeMode) {
            val a = anchor
            if (a == null) { anchor = d; selected = setOf(d) }
            else {
                val (s, e) = if (d.isBefore(a)) d to a else a to d
                selected = generateSequence(s) { it.plusDays(1) }.takeWhile { !it.isAfter(e) }.toSet()
                anchor = null
            }
        } else {
            selected = if (d in selected) selected - d else selected + d
        }
    }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Calendrier") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour") } },
        )
    }) { pad ->
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp, pad.calculateTopPadding() + 4.dp, 12.dp, pad.calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { monthStr = ym.minusMonths(1).toString() }) { Icon(Icons.Default.KeyboardArrowLeft, "Mois précédent") }
                    Text(
                        ym.format(monthFmt).replaceFirstChar { it.uppercase() }, Modifier.weight(1f),
                        textAlign = TextAlign.Center, style = MaterialTheme.typography.titleLarge,
                    )
                    IconButton(onClick = { monthStr = ym.plusMonths(1).toString() }) { Icon(Icons.Default.KeyboardArrowRight, "Mois suivant") }
                }
            }
            item {
                MonthGrid(ym, infos, selected, focus, ::onDay)
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Legend(MaterialTheme.colorScheme.tertiary, "férié")
                    Legend(MaterialTheme.colorScheme.secondary, "exception")
                    Legend(MaterialTheme.colorScheme.onSurface, "sonne")
                    Text("fond = semaine paire", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item {
                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ToggleRow("Sélection par période", rangeMode,
                            subtitle = if (rangeMode) "Touchez le premier puis le dernier jour" else "Touchez chaque jour à sélectionner") {
                            rangeMode = it; anchor = null; selected = emptySet()
                        }
                        if (selected.isEmpty()) {
                            Text("Sélectionnez un ou plusieurs jours pour créer un congé.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            Text("${selected.size} jour(s) sélectionné(s)", fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { dialog = ExDialog(null, groupRanges(selected), ExceptionKind.SKIP) }) { Text("Congé : ne pas sonner") }
                                OutlinedButton(onClick = { dialog = ExDialog(null, groupRanges(selected), ExceptionKind.FORCE) }) { Text("Forcer") }
                            }
                            TextButton(onClick = { selected = emptySet(); anchor = null }) { Text("Effacer la sélection") }
                        }
                    }
                }
            }
            focus?.let { f ->
                val info = infos[f] ?: buildDays(data, f, 1).first()
                item {
                    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(Format.dayLabel(f).replaceFirstChar { it.uppercase() } + " · semaine ${info.week} (${if (info.week % 2 == 0) "paire" else "impaire"})", fontWeight = FontWeight.SemiBold)
                            info.holiday?.let { Text("Férié : $it", color = MaterialTheme.colorScheme.tertiary) }
                            info.exceptions.forEach { Text("Exception : $it", color = MaterialTheme.colorScheme.secondary) }
                            if (info.rings.isEmpty()) Text("Aucune alarme ce jour-là", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            info.rings.forEach { Text("⏰ $it") }
                        }
                    }
                }
            }
            item { Text("Congés et exceptions", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp)) }
            if (data.exceptions.isEmpty()) item {
                Text("Aucune exception pour l'instant.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(data.exceptions, key = { "ex${it.id}" }) { e ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable {
                        dialog = ExDialog(e, emptyList(), e.kind)
                        runCatching { monthStr = YearMonth.from(LocalDate.parse(e.start)).toString() }
                    }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(describeException(e, data), style = MaterialTheme.typography.bodyMedium)
                        Text("Toucher pour modifier", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    }
                    IconButton(onClick = { vm.removeException(e.id) }) { Icon(Icons.Default.Delete, "Supprimer l'exception") }
                }
            }
        }
    }
    dialog?.let { st ->
        ExceptionDialog(data, st, onDismiss = { dialog = null }) { list ->
            if (st.initial != null) vm.updateException(list.first()) else vm.addExceptions(list)
            dialog = null; selected = emptySet(); anchor = null
        }
    }
}

@Composable
private fun Legend(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(4.dp))
        Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MonthGrid(ym: YearMonth, infos: Map<LocalDate, DayInfo>, selected: Set<LocalDate>, focus: LocalDate?, onDay: (LocalDate) -> Unit) {
    val first = ym.atDay(1)
    val offset = first.dayOfWeek.value - 1
    val rows = (offset + ym.lengthOfMonth() + 6) / 7
    val start = first.minusDays(offset.toLong())
    val today = LocalDate.now()
    Column {
        Row(Modifier.fillMaxWidth()) {
            Spacer(Modifier.width(26.dp))
            listOf("L", "M", "M", "J", "V", "S", "D").forEach {
                Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        repeat(rows) { r ->
            val weekStart = start.plusDays(r * 7L)
            val even = NextOccurrence.isEvenWeek(weekStart)
            Row(
                Modifier.fillMaxWidth().padding(vertical = 1.dp).clip(RoundedCornerShape(14.dp))
                    .background(if (even) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f) else Color.Transparent),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${NextOccurrence.isoWeek(weekStart)}", Modifier.width(26.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                (0..6).forEach { c ->
                    val d = weekStart.plusDays(c.toLong())
                    DayCell(d, YearMonth.from(d) == ym, infos[d], d in selected, d == today, d == focus, Modifier.weight(1f)) { onDay(d) }
                }
            }
        }
    }
}

@Composable
private fun DayCell(date: LocalDate, inMonth: Boolean, info: DayInfo?, selected: Boolean, today: Boolean, focused: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val dot = { c: Color -> if (selected) cs.onSecondary else c }
    Box(
        modifier.height(54.dp).padding(2.dp).clip(RoundedCornerShape(14.dp))
            .background(if (selected) cs.secondary else Color.Transparent)
            .then(if (today && !selected) Modifier.border(BorderStroke(1.5.dp, cs.secondary), RoundedCornerShape(14.dp)) else if (focused && !selected) Modifier.border(BorderStroke(1.dp, cs.outline), RoundedCornerShape(14.dp)) else Modifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                date.dayOfMonth.toString(),
                color = if (selected) cs.onSecondary else if (inMonth) cs.onSurface else cs.onSurface.copy(alpha = 0.3f),
                fontWeight = if (today) FontWeight.Bold else FontWeight.Normal,
                style = MaterialTheme.typography.bodyLarge,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.height(8.dp)) {
                if (info?.holiday != null) Box(Modifier.size(6.dp).clip(CircleShape).background(dot(cs.tertiary)))
                if (info != null && info.exceptions.isNotEmpty()) Box(Modifier.size(6.dp).clip(CircleShape).background(dot(cs.secondary)))
                if (info != null && info.rings.isNotEmpty()) Box(Modifier.size(6.dp).clip(CircleShape).background(dot(cs.onSurface)))
            }
        }
    }
}

@Composable
private fun ExceptionDialog(data: AppData, st: ExDialog, onDismiss: () -> Unit, onSave: (List<CalendarException>) -> Unit) {
    val ini = st.initial
    var label by remember { mutableStateOf(ini?.label ?: if (st.kind == ExceptionKind.FORCE) "Jour forcé" else "Congé") }
    var kind by remember { mutableStateOf(ini?.kind ?: st.kind) }
    var alarmId by remember { mutableStateOf(ini?.alarmId) }
    var yearly by remember { mutableStateOf(ini?.yearly ?: false) }
    var start by remember { mutableStateOf(ini?.let { runCatching { LocalDate.parse(it.start) }.getOrNull() } ?: LocalDate.now()) }
    var end by remember { mutableStateOf(ini?.let { runCatching { LocalDate.parse(it.end) }.getOrNull() } ?: LocalDate.now()) }
    var pick by remember { mutableStateOf(0) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (ini == null) "Nouvelle exception" else "Modifier l'exception") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(label, { label = it.take(40) }, label = { Text("Nom") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                ChipRow(ExceptionKind.entries, kind, { it.label() }) { kind = it }
                ChipRow(listOf<Int?>(null) + data.alarms.map { it.id }, alarmId,
                    { id -> if (id == null) "Toutes les alarmes" else data.alarms.firstOrNull { it.id == id }?.label?.ifBlank { "Alarme $id" } ?: "Alarme $id" }) { alarmId = it }
                if (ini != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = { pick = 1 }) { Text("Du " + Format.shortDate(start)) }
                        OutlinedButton(onClick = { pick = 2 }) { Text("au " + Format.shortDate(end)) }
                    }
                } else {
                    Text(
                        st.ranges.joinToString("\n") { (s, e) -> if (s == e) Format.shortDate(s) else "du ${Format.shortDate(s)} au ${Format.shortDate(e)}" },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                ToggleRow("Se répète chaque année", yearly) { yearly = it }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val base = System.currentTimeMillis()
                if (ini != null) onSave(listOf(ini.copy(label = label.trim(), start = start.toString(), end = end.toString(), kind = kind, alarmId = alarmId, yearly = yearly)))
                else onSave(st.ranges.mapIndexed { i, (s, e) -> CalendarException(base + i, label.trim(), s.toString(), e.toString(), kind, alarmId, yearly) })
            }) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
    if (pick == 1) DateDialog(start, { pick = 0 }) { start = it; if (end.isBefore(it)) end = it }
    if (pick == 2) DateDialog(end, { pick = 0 }) { end = if (it.isBefore(start)) start else it }
}
