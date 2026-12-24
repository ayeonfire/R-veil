@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package fr.reveil.app.ui

import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.material.icons.filled.Notifications
import fr.reveil.app.ui.theme.shapeTint
import fr.reveil.app.ui.theme.textTint
import fr.reveil.app.ui.theme.accentText
import fr.reveil.app.ui.theme.SquircleShape
import fr.reveil.app.ui.theme.ButtonShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import fr.reveil.app.domain.Format
import fr.reveil.app.domain.FrenchHolidays
import fr.reveil.app.domain.NextOccurrence
import fr.reveil.app.domain.exceptionsFor
import fr.reveil.app.model.AppData
import fr.reveil.app.model.CalendarException
import fr.reveil.app.model.ExceptionKind
import fr.reveil.app.ui.theme.SoftGreen
import fr.reveil.app.ui.theme.SoftRed
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Catégories de points affichables / masquables. */
private enum class Dot(val label: String) {
    HOLIDAY("Fériés"), LEAVE("Congés"), FORCE("Jours forcés"), AGENDA("Agenda"), RING("Sonneries")
}

@Composable
private fun Dot.color(): Color = when (this) {
    Dot.HOLIDAY -> MaterialTheme.colorScheme.shapeTint(MaterialTheme.colorScheme.tertiary)
    Dot.LEAVE -> MaterialTheme.colorScheme.shapeTint(SoftRed)
    Dot.FORCE -> MaterialTheme.colorScheme.shapeTint(SoftGreen)
    Dot.AGENDA -> MaterialTheme.colorScheme.shapeTint(MaterialTheme.colorScheme.secondary)
    Dot.RING -> MaterialTheme.colorScheme.onSurface
}

private data class DayInfo(
    val date: LocalDate,
    val week: Int,
    val holiday: String?,
    val leave: Boolean,
    val force: Boolean,
    val markLeave: Boolean,
    val markForce: Boolean,
    val agenda: List<String>,
    val labels: List<String>,
    val rings: List<String>,
)

private fun dayInfo(data: AppData, d: LocalDate): DayInfo {
    val iso = d.toString()
    val manual = data.exceptions.filter { NextOccurrence.covers(it, d) }
    val markSkip = data.marks.any { it.date == iso && it.kind == ExceptionKind.SKIP }
    val markForce = data.marks.any { it.date == iso && it.kind == ExceptionKind.FORCE }
    return DayInfo(
        date = d,
        week = NextOccurrence.isoWeek(d),
        holiday = FrenchHolidays.nameOf(d, data.settings.region),
        leave = markSkip || manual.any { it.kind == ExceptionKind.SKIP },
        force = markForce || manual.any { it.kind == ExceptionKind.FORCE },
        markLeave = markSkip,
        markForce = markForce,
        agenda = data.calendarSkips.filter { it.date == iso }.map { it.title },
        labels = manual.map { it.label.ifBlank { it.kind.label() } },
        rings = data.alarms.filter { it.enabled }.mapNotNull { a ->
            NextOccurrence.occurrenceTime(a, d, data.settings.region, data.exceptionsFor(a))
                ?.let { t -> "%02d:%02d %s".format(t.hour, t.minute, a.label.ifBlank { "Alarme" }) }
        }.sorted(),
    )
}

private val monthFmt = DateTimeFormatter.ofPattern("LLLL yyyy", Locale.FRENCH)
private val WEEK_COL = 26.dp
private val ROW_H = 56.dp

private fun cellDate(o: Offset, widthPx: Float, weekW: Float, rowH: Float, rows: Int, start: LocalDate): LocalDate? {
    if (o.x < weekW || o.x > widthPx || o.y < 0f) return null
    val cw = (widthPx - weekW) / 7f
    val c = ((o.x - weekW) / cw).toInt().coerceIn(0, 6)
    val r = (o.y / rowH).toInt()
    if (r !in 0 until rows) return null
    return start.plusDays(r * 7L + c)
}

private fun between(a: LocalDate, b: LocalDate): List<LocalDate> {
    val (s, e) = if (b.isBefore(a)) b to a else a to b
    return generateSequence(s) { it.plusDays(1) }.takeWhile { !it.isAfter(e) }.toList()
}

private fun groupRanges(days: Collection<LocalDate>): List<Pair<LocalDate, LocalDate>> {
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
    var focus by remember { mutableStateOf<LocalDate?>(LocalDate.now()) }
    var kind by remember { mutableStateOf(ExceptionKind.SKIP) }
    var visible by remember { mutableStateOf(Dot.entries.toSet()) }
    var dialog by remember { mutableStateOf<CalendarException?>(null) }
    var creating by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(true) }
    var lastDrag by remember { mutableStateOf<LocalDate?>(null) }

    val first = ym.atDay(1)
    val offset = first.dayOfWeek.value - 1
    val rows = (offset + ym.lengthOfMonth() + 6) / 7
    val gridStart = first.minusDays(offset.toLong())
    val infos = remember(data, monthStr) { (0 until rows * 7).map { dayInfo(data, gridStart.plusDays(it.toLong())) }.associateBy { it.date } }

    fun hasMark(d: LocalDate) = data.marks.any { it.date == d.toString() && it.kind == kind }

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
                Text("Marquer les jours comme :", style = MaterialTheme.typography.labelLarge)
                ChipRow(listOf(ExceptionKind.SKIP, ExceptionKind.FORCE), kind, { if (it == ExceptionKind.SKIP) "Congé (ne pas sonner)" else "Jour forcé (sonner)" }) { kind = it }
                Text(
                    "Touchez un jour pour le marquer ou le démarquer. Appui long puis glissement : plusieurs jours à la suite.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            item {
                MonthGrid(
                    ym, rows, gridStart, infos, visible, focus,
                    onTap = { d -> focus = d; vm.setMarks(listOf(d), kind, !hasMark(d)) },
                    onDragStart = { d ->
                        focus = d; adding = !hasMark(d); lastDrag = d
                        vm.setMarks(listOf(d), kind, adding, reschedule = false)
                    },
                    onDragTo = { d ->
                        val l = lastDrag
                        if (l != null && d != l) { vm.setMarks(between(l, d), kind, adding, reschedule = false); lastDrag = d }
                        focus = d
                    },
                    onDragEnd = { lastDrag = null; vm.marksChanged() },
                )
            }
            item {
                Text("Afficher :", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Dot.entries.forEach { k ->
                        FilterChip(
                            selected = k in visible,
                            onClick = { visible = if (k in visible) visible - k else visible + k },
                            label = { Text(k.label) },
                            leadingIcon = { Box(Modifier.size(10.dp).clip(CircleShape).background(k.color())) },
                        )
                    }
                }
                Text("Fond coloré = jour marqué ici · contour = exception avancée · fond grisé de la ligne = semaine paire (ISO).", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item { MarksSummary(data, vm) }
            focus?.let { f ->
                val info = infos[f] ?: dayInfo(data, f)
                item {
                    Card(Modifier.fillMaxWidth(), shape = SquircleShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                Format.dayLabel(f).replaceFirstChar { it.uppercase() } + " · semaine ${info.week} (${if (info.week % 2 == 0) "paire" else "impaire"})",
                                fontWeight = FontWeight.SemiBold,
                            )
                            info.holiday?.let { Text("Férié : $it", color = MaterialTheme.colorScheme.textTint(MaterialTheme.colorScheme.tertiary)) }
                            if (info.markLeave) Text("Congé : les alarmes ne sonnent pas, sauf « Une fois » (touchez le jour pour retirer)", color = MaterialTheme.colorScheme.textTint(SoftRed))
                            if (info.markForce) Text("Jour forcé : les alarmes sonnent (touchez le jour pour retirer)", color = MaterialTheme.colorScheme.textTint(SoftGreen))
                            info.labels.forEach { Text("Exception avancée : $it (à modifier dans « Exceptions avancées » ci-dessous)", color = MaterialTheme.colorScheme.accentText) }
                            info.agenda.forEach { Text("Agenda : $it", color = MaterialTheme.colorScheme.accentText) }
                            if (info.rings.isEmpty()) Text("Aucune alarme ce jour-là", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            info.rings.forEach {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Default.Notifications, null, Modifier.size(18.dp), tint = Dot.AGENDA.color())
                                    Text(it)
                                }
                            }
                        }
                    }
                }
            }
            item {
                Section("Exceptions avancées", "${data.exceptions.size} exception(s) : par alarme, périodes, annuelles") {
                    Text(
                        "Pour les cas particuliers : exception limitée à une alarme, période répétée chaque année… Pour de simples congés, marquez les jours dans la grille.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    data.exceptions.forEach { e ->
                        Row(
                            Modifier.fillMaxWidth().clip(SquircleShape(12.dp)).padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(onClick = { dialog = e }, modifier = Modifier.weight(1f)) {
                                Text(describeException(e, data), textAlign = TextAlign.Start, style = MaterialTheme.typography.bodySmall)
                            }
                            IconButton(onClick = { vm.removeException(e.id) }) { Icon(Icons.Default.Delete, "Supprimer l'exception") }
                        }
                    }
                    OutlinedButton(shape = ButtonShape, onClick = { creating = true }) { Text("Ajouter une exception") }
                }
            }
        }
    }
    if (dialog != null || creating) {
        ExceptionDialog(data, dialog, focus ?: LocalDate.now(), onDismiss = { dialog = null; creating = false }) { e ->
            if (dialog != null) vm.updateException(e) else vm.addException(e)
            dialog = null; creating = false
        }
    }
}

@Composable
private fun MarksSummary(data: AppData, vm: MainViewModel) {
    val leave = data.marks.filter { it.kind == ExceptionKind.SKIP }.map { LocalDate.parse(it.date) }
    val force = data.marks.filter { it.kind == ExceptionKind.FORCE }.map { LocalDate.parse(it.date) }
    var clear by remember { mutableStateOf<ExceptionKind?>(null) }
    if (leave.isEmpty() && force.isEmpty()) return
    clear?.let { k ->
        val skip = k == ExceptionKind.SKIP
        ConfirmDialog(
            if (skip) "Effacer tous les congés ?" else "Effacer les jours forcés ?",
            if (skip) "${leave.size} jour(s) : les réveils sonneront de nouveau à ces dates." else "${force.size} jour(s) reprendront les règles habituelles.",
            "Effacer", onDismiss = { clear = null },
        ) { vm.clearMarks(k) }
    }
    fun txt(l: List<LocalDate>) = groupRanges(l).joinToString(" ; ") { (s, e) ->
        if (s == e) Format.shortDate(s) else "${Format.shortDate(s)} → ${Format.shortDate(e)}"
    }
    Card(Modifier.fillMaxWidth(), shape = SquircleShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (leave.isNotEmpty()) {
                Text("Congés : ${leave.size} jour(s)", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.textTint(SoftRed))
                Text(txt(leave), style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { clear = ExceptionKind.SKIP }) { Text("Effacer tous les congés") }
            }
            if (force.isNotEmpty()) {
                Text("Jours forcés : ${force.size} jour(s)", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.textTint(SoftGreen))
                Text(txt(force), style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { clear = ExceptionKind.FORCE }) { Text("Effacer les jours forcés") }
            }
        }
    }
}

@Composable
private fun MonthGrid(
    ym: YearMonth, rows: Int, start: LocalDate, infos: Map<LocalDate, DayInfo>, visible: Set<Dot>, focus: LocalDate?,
    onTap: (LocalDate) -> Unit, onDragStart: (LocalDate) -> Unit, onDragTo: (LocalDate) -> Unit, onDragEnd: () -> Unit,
) {
    val today = LocalDate.now()
    val tap by rememberUpdatedState(onTap)
    val dStart by rememberUpdatedState(onDragStart)
    val dTo by rememberUpdatedState(onDragTo)
    val dEnd by rememberUpdatedState(onDragEnd)
    Column {
        Row(Modifier.fillMaxWidth()) {
            Spacer(Modifier.width(WEEK_COL))
            listOf("L", "M", "M", "J", "V", "S", "D").forEach {
                Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Column(
            Modifier
                .pointerInput(rows, start) {
                    detectTapGestures(onTap = { o ->
                        cellDate(o, size.width.toFloat(), WEEK_COL.toPx(), ROW_H.toPx(), rows, start)?.let { tap(it) }
                    })
                }
                .pointerInput(rows, start) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { o -> cellDate(o, size.width.toFloat(), WEEK_COL.toPx(), ROW_H.toPx(), rows, start)?.let { dStart(it) } },
                        onDrag = { change, _ ->
                            change.consume()
                            cellDate(change.position, size.width.toFloat(), WEEK_COL.toPx(), ROW_H.toPx(), rows, start)?.let { dTo(it) }
                        },
                        onDragEnd = { dEnd() },
                        onDragCancel = { dEnd() },
                    )
                },
        ) {
            repeat(rows) { r ->
                val weekStart = start.plusDays(r * 7L)
                val even = NextOccurrence.isEvenWeek(weekStart)
                Row(
                    Modifier.fillMaxWidth().height(ROW_H).clip(SquircleShape(16.dp))
                        .background(if (even) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f) else Color.Transparent),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("${NextOccurrence.isoWeek(weekStart)}", Modifier.width(WEEK_COL), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    (0..6).forEach { c ->
                        val d = weekStart.plusDays(c.toLong())
                        DayCell(d, YearMonth.from(d) == ym, infos[d], visible, d == today, d == focus, Modifier.weight(1f)) { tap(d) }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(date: LocalDate, inMonth: Boolean, info: DayInfo?, visible: Set<Dot>, today: Boolean, focused: Boolean, modifier: Modifier, onTap: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val leave = info?.leave == true && Dot.LEAVE in visible
    val force = info?.force == true && Dot.FORCE in visible
    // Fond coloré = jour marqué à la main (modifiable en touchant). Contour = couvert par une exception avancée / agenda.
    val markL = info?.markLeave == true && Dot.LEAVE in visible
    val markF = info?.markForce == true && Dot.FORCE in visible
    val bg = when { markL -> SoftRed.copy(alpha = 0.30f); markF -> SoftGreen.copy(alpha = 0.40f); else -> Color.Transparent }
    val exRing = when { leave && !markL -> Dot.LEAVE.color(); force && !markF -> Dot.FORCE.color(); else -> null }
    // Le toucher est géré par la grille : le lecteur d'écran a besoin d'une description et d'une action par jour.
    val spoken = listOfNotNull(
        Format.dayLabel(date), if (leave) "congé" else null, if (force) "jour forcé" else null, info?.holiday,
        info?.rings?.size?.takeIf { it > 0 }?.let { "$it réveil(s)" },
    ).joinToString(", ")
    Box(
        modifier.clearAndSetSemantics { contentDescription = spoken; onClick("Marquer ou démarquer") { onTap(); true } }
            .height(54.dp).padding(2.dp).clip(SquircleShape(16.dp)).background(bg)
            .then(
                if (exRing != null) Modifier.border(BorderStroke(1.5.dp, exRing), SquircleShape(16.dp))
                else if (today) Modifier.border(BorderStroke(1.5.dp, cs.secondary), SquircleShape(16.dp))
                else if (focused) Modifier.border(BorderStroke(1.dp, cs.outline), SquircleShape(16.dp)) else Modifier,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                date.dayOfMonth.toString(),
                color = if (inMonth) cs.onSurface else cs.onSurface.copy(alpha = 0.3f),
                fontWeight = if (today) FontWeight.Bold else FontWeight.Normal,
                style = MaterialTheme.typography.bodyLarge,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.height(8.dp)) {
                if (info?.holiday != null && Dot.HOLIDAY in visible) Box(Modifier.size(6.dp).clip(CircleShape).background(Dot.HOLIDAY.color()))
                if (leave) Box(Modifier.size(6.dp).clip(CircleShape).background(Dot.LEAVE.color()))
                if (force) Box(Modifier.size(6.dp).clip(CircleShape).background(Dot.FORCE.color()))
                if (info != null && info.agenda.isNotEmpty() && Dot.AGENDA in visible) Box(Modifier.size(6.dp).clip(CircleShape).background(Dot.AGENDA.color()))
                if (info != null && info.rings.isNotEmpty() && Dot.RING in visible) Box(Modifier.size(6.dp).clip(CircleShape).background(cs.onSurface))
            }
        }
    }
}

@Composable
private fun ExceptionDialog(data: AppData, ini: CalendarException?, defaultDay: LocalDate, onDismiss: () -> Unit, onSave: (CalendarException) -> Unit) {
    var label by remember { mutableStateOf(ini?.label ?: "") }
    var kind by remember { mutableStateOf(ini?.kind ?: ExceptionKind.SKIP) }
    var alarmId by remember { mutableStateOf(ini?.alarmId) }
    var yearly by remember { mutableStateOf(ini?.yearly ?: false) }
    var start by remember { mutableStateOf(ini?.let { runCatching { LocalDate.parse(it.start) }.getOrNull() } ?: defaultDay) }
    var end by remember { mutableStateOf(ini?.let { runCatching { LocalDate.parse(it.end) }.getOrNull() } ?: defaultDay) }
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(shape = ButtonShape, onClick = { pick = 1 }) { Text("Du " + Format.shortDate(start)) }
                    OutlinedButton(shape = ButtonShape, onClick = { pick = 2 }) { Text("au " + Format.shortDate(end)) }
                }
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
    if (pick == 1) DateDialog(start, { pick = 0 }) { start = it; if (end.isBefore(it)) end = it }
    if (pick == 2) DateDialog(end, { pick = 0 }) { end = if (it.isBefore(start)) start else it }
}
