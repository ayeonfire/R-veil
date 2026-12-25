@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package fr.reveil.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.reveil.app.domain.DayAgenda
import fr.reveil.app.domain.Format
import fr.reveil.app.domain.FrenchHolidays
import fr.reveil.app.domain.NextOccurrence
import fr.reveil.app.domain.silentReason
import fr.reveil.app.model.AppData
import fr.reveil.app.model.ExceptionKind
import fr.reveil.app.ui.theme.ButtonShape
import fr.reveil.app.ui.theme.Ink
import fr.reveil.app.ui.theme.SoftGreen
import fr.reveil.app.ui.theme.SoftRed
import fr.reveil.app.ui.theme.SquircleShape
import fr.reveil.app.ui.theme.accentText
import fr.reveil.app.ui.theme.shapeTint
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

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
        rings = ringsOn(data, d),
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

/** Onglet Calendrier : toucher un jour le consulte ; l'état du jour ne change que par les trois boutons. */
@Composable
fun CalendarScreen(data: AppData, vm: MainViewModel, onSettings: () -> Unit, onDay: (LocalDate) -> Unit, onNoRing: () -> Unit, bottomBar: @Composable () -> Unit) {
    var monthStr by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    val ym = YearMonth.parse(monthStr)
    var fromStr by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var toStr by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    val from = LocalDate.parse(fromStr)
    val to = LocalDate.parse(toStr)
    val selection = daysBetween(from, to)

    val first = ym.atDay(1)
    val offset = first.dayOfWeek.value - 1
    val rows = (offset + ym.lengthOfMonth() + 6) / 7
    val gridStart = first.minusDays(offset.toLong())
    val infos = remember(data, monthStr) { (0 until rows * 7).map { dayInfo(data, gridStart.plusDays(it.toLong())) }.associateBy { it.date } }

    TabScreen(
        title = { Text("Calendrier", fontWeight = FontWeight.SemiBold) },
        actions = { IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, "Paramètres") } },
        bottomBar = bottomBar,
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { monthStr = ym.minusMonths(1).toString() }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Mois précédent") }
                Text(
                    ym.format(monthFmt).replaceFirstChar { it.uppercase() }, Modifier.weight(1f),
                    textAlign = TextAlign.Center, style = MaterialTheme.typography.titleLarge,
                )
                IconButton(onClick = { monthStr = ym.plusMonths(1).toString() }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Mois suivant") }
            }
            MonthGrid(
                ym, rows, gridStart, infos, selection.first(), selection.last(),
                onTap = { d -> fromStr = d.toString(); toStr = d.toString() },
                onDragTo = { d -> toStr = d.toString() },
            )
            Text(
                "L'heure sous chaque jour est celle du premier réveil. Appui long puis glissement : plusieurs jours.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SelectionPanel(data, vm, selection, onDay)
            Block { LinkRow("Toutes les règles", "Fériés, agenda, périodes, exceptions par réveil", divider = false, onClick = onNoRing) }
        }
    }
}

/** Ce qui se passe le ou les jours sélectionnés, et les trois états possibles. */
@Composable
private fun SelectionPanel(data: AppData, vm: MainViewModel, days: List<LocalDate>, onDay: (LocalDate) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val day = days.first()
    val single = days.size == 1
    Card(
        Modifier.fillMaxWidth(), shape = SquircleShape(24.dp), border = BorderStroke(1.dp, cs.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = cs.surfaceContainer, contentColor = cs.onSurface),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (single) {
                val info = remember(data, day) { dayInfo(data, day) }
                Column {
                    Text(Format.fullDay(day), style = MaterialTheme.typography.titleLarge)
                    Text("Semaine ${info.week}, ${if (info.week % 2 == 0) "paire" else "impaire"}", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (info.rings.isEmpty()) Text(silentReason(data, day)?.let { "Aucun réveil : $it" } ?: "Aucun réveil ce jour-là", style = MaterialTheme.typography.bodyLarge)
                    info.rings.forEach { Text("Sonnera à $it", style = MaterialTheme.typography.bodyLarge) }
                    if (info.holiday != null && info.rings.isNotEmpty()) Text("Jour férié : ${info.holiday}", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                    info.labels.forEach { Text("Exception : $it", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant) }
                }
                val st = rememberDayEvents(data, day)
                if (st.granted) LinkRow(
                    "Agenda",
                    st.events.let { l ->
                        if (l == null) "Lecture…"
                        else DayAgenda.summary(l, if (day == LocalDate.now()) System.currentTimeMillis() else null, ZoneId.systemDefault()) ?: "Rien à venir ce jour-là"
                    },
                    dot = st.events?.let { DayAgenda.next(it, if (day == LocalDate.now()) System.currentTimeMillis() else null) }?.color,
                ) { onDay(day) }
            } else {
                Text("${days.size} jours", style = MaterialTheme.typography.titleLarge)
                Text("Du ${Format.shortDate(day)} au ${Format.shortDate(days.last())}", style = MaterialTheme.typography.bodyLarge)
            }
            val states = days.map { d -> data.marks.firstOrNull { it.date == d.toString() }?.kind }.toSet()
            Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(null to "Normal", ExceptionKind.SKIP to "Congé", ExceptionKind.FORCE to "Forcer").forEach { (k, label) ->
                    val on = states.size == 1 && states.first() == k
                    val bg = when { !on -> cs.surfaceVariant; k == null -> cs.secondary; k == ExceptionKind.SKIP -> SoftRed; else -> SoftGreen }
                    Box(
                        Modifier.weight(1f).heightIn(min = 48.dp).clip(ButtonShape).background(bg)
                            .selectable(on, role = Role.RadioButton) { vm.setDayState(days, k) },
                        contentAlignment = Alignment.Center,
                    ) { Text(label, fontWeight = FontWeight.Medium, color = when { !on -> cs.onSurface; k == null -> cs.onSecondary; else -> Ink }) }
                }
            }
            Text(
                when {
                    states.size > 1 -> "Ces jours ont des réglages différents ; un bouton les applique à tous."
                    states.first() == ExceptionKind.SKIP -> "Congé : aucun réveil, sauf « Une fois »."
                    states.first() == ExceptionKind.FORCE -> "Forcé : tous les réveils actifs sonnent, même un jour férié ou hors de leurs jours."
                    else -> "Règles habituelles de chaque réveil."
                },
                style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MonthGrid(
    ym: YearMonth, rows: Int, start: LocalDate, infos: Map<LocalDate, DayInfo>, selFrom: LocalDate, selTo: LocalDate,
    onTap: (LocalDate) -> Unit, onDragTo: (LocalDate) -> Unit,
) {
    val today = LocalDate.now()
    val tap by rememberUpdatedState(onTap)
    val dTo by rememberUpdatedState(onDragTo)
    Column {
        Row(Modifier.fillMaxWidth().clearAndSetSemantics { }) {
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
                        onDragStart = { o -> cellDate(o, size.width.toFloat(), WEEK_COL.toPx(), ROW_H.toPx(), rows, start)?.let { tap(it) } },
                        onDrag = { change, _ ->
                            change.consume()
                            cellDate(change.position, size.width.toFloat(), WEEK_COL.toPx(), ROW_H.toPx(), rows, start)?.let { dTo(it) }
                        },
                    )
                },
        ) {
            repeat(rows) { r ->
                val weekStart = start.plusDays(r * 7L)
                Row(Modifier.fillMaxWidth().height(ROW_H), verticalAlignment = Alignment.CenterVertically) {
                    Text("${NextOccurrence.isoWeek(weekStart)}", Modifier.width(WEEK_COL), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    (0..6).forEach { c ->
                        val d = weekStart.plusDays(c.toLong())
                        DayCell(d, YearMonth.from(d) == ym, infos[d], d == today, !d.isBefore(selFrom) && !d.isAfter(selTo), Modifier.weight(1f)) { tap(d) }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(date: LocalDate, inMonth: Boolean, info: DayInfo?, today: Boolean, selected: Boolean, modifier: Modifier, onTap: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    // Couleur pleine = jour marqué ici ; plus claire = effet d'une exception avancée ou de l'agenda.
    val bg = when {
        info == null -> Color.Transparent
        info.markLeave -> SoftRed.copy(alpha = 0.34f)
        info.markForce -> SoftGreen.copy(alpha = 0.45f)
        info.leave || info.agenda.isNotEmpty() -> SoftRed.copy(alpha = 0.16f)
        info.force -> SoftGreen.copy(alpha = 0.22f)
        info.holiday != null -> cs.surfaceVariant
        else -> Color.Transparent
    }
    val under = when {
        info == null -> ""
        info.rings.isNotEmpty() -> info.rings.first().take(5)
        info.leave -> "congé"
        info.agenda.isNotEmpty() -> "agenda"
        info.holiday != null -> "férié"
        else -> ""
    }
    // Le toucher est géré par la grille : le lecteur d'écran a besoin d'une description et d'une action par jour.
    val spoken = listOfNotNull(
        Format.dayLabel(date), if (info?.leave == true) "congé" else null, if (info?.force == true) "jour forcé" else null, info?.holiday,
        if (info?.rings.isNullOrEmpty()) "aucun réveil" else "réveil à " + info?.rings?.first(), if (selected) "sélectionné" else null,
    ).joinToString(", ")
    Column(
        modifier.clearAndSetSemantics { contentDescription = spoken; onClick("Consulter") { onTap(); true } }
            .height(54.dp).padding(1.5.dp).clip(SquircleShape(14.dp)).background(bg)
            .then(if (selected) Modifier.border(BorderStroke(2.dp, cs.shapeTint(cs.secondary)), SquircleShape(14.dp)) else Modifier),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        val ink = if (inMonth) cs.onSurface else cs.onSurfaceVariant
        Text(
            date.dayOfMonth.toString(), color = if (today) cs.accentText else ink,
            fontWeight = if (today) FontWeight.SemiBold else FontWeight.Medium, style = MaterialTheme.typography.bodyLarge,
        )
        Text(under, color = ink, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 1, softWrap = false)
    }
}
