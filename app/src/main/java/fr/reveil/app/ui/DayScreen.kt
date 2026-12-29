package fr.reveil.app.ui

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.reveil.app.data.CalendarSync
import fr.reveil.app.data.DayEventsReader
import fr.reveil.app.domain.DayAgenda
import fr.reveil.app.domain.DayEvent
import fr.reveil.app.domain.Format
import fr.reveil.app.domain.NextOccurrence
import fr.reveil.app.domain.exceptionsFor
import fr.reveil.app.domain.silentReason
import fr.reveil.app.model.AppData
import fr.reveil.app.ui.theme.ButtonShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

/** Événements d'un jour : [granted] = lecture autorisée, [events] = null pendant la lecture. */
data class DayState(val granted: Boolean, val events: List<DayEvent>?)

/** Relus à chaque retour dans l'application (synchronisation, autorisation accordée entre-temps). */
@Composable
fun rememberDayEvents(data: AppData, day: LocalDate, tick: Int = 0): DayState {
    val ctx = LocalContext.current.applicationContext
    val resume = rememberOnResumeCounter()
    val granted = remember(resume, tick) { CalendarSync.hasPermission(ctx) }
    var events by remember(day) { mutableStateOf<List<DayEvent>?>(null) }
    LaunchedEffect(day, resume, tick, granted, data.settings.dayCalendars) {
        if (granted) events = withContext(Dispatchers.IO) { DayEventsReader.read(ctx, day, data.settings.dayCalendars) }
    }
    return DayState(granted, events)
}

/** Heures et noms des réveils actifs qui sonneront ce jour-là. */
fun ringsOn(data: AppData, day: LocalDate): List<String> = data.alarms.filter { it.enabled }.mapNotNull { a ->
    NextOccurrence.occurrenceTime(a, day, data.settings.region, data.exceptionsFor(a))
        ?.let { t -> "%02d:%02d %s".format(t.hour, t.minute, a.label.ifBlank { "Réveil" }) }
}.sorted()

@Composable
fun DayScreen(data: AppData, vm: MainViewModel, initial: LocalDate, onBack: () -> Unit, onNoRing: () -> Unit) {
    val ctx = LocalContext.current
    var dayStr by rememberSaveable { mutableStateOf(initial.toString()) }
    val day = LocalDate.parse(dayStr)
    var tick by remember { mutableStateOf(0) }
    var denied by remember { mutableStateOf(false) }
    val state = rememberDayEvents(data, day, tick)
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> denied = !ok; tick++; if (ok) vm.refreshCalendar() }
    val zone = ZoneId.systemDefault()
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    fun noApp() = Toast.makeText(ctx, "Aucune application d'agenda installée", Toast.LENGTH_LONG).show()

    SubPage("Ma journée", onBack) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(Format.fullDay(day), style = MaterialTheme.typography.headlineSmall)
                val rings = remember(data, day) { ringsOn(data, day) }
                Text(
                    if (rings.isNotEmpty()) "Réveil : " + rings.joinToString(", ")
                    else silentReason(data, day)?.let { "Aucun réveil : $it" } ?: "Aucun réveil",
                    style = MaterialTheme.typography.bodyMedium, color = muted,
                )
            }
            IconButton(onClick = { dayStr = day.minusDays(1).toString() }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Jour précédent") }
            IconButton(onClick = { dayStr = day.plusDays(1).toString() }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Jour suivant") }
        }

        if (!state.granted) Block(spacing = 12.dp) {
            Text("Autorisez la lecture de l'agenda pour voir vos événements ici. Ils restent sur ce téléphone.", style = MaterialTheme.typography.bodyLarge)
            if (denied) {
                Text("Android n'a pas accordé l'accès. Vous pouvez l'activer dans les autorisations de l'application, rubrique Agenda.", style = MaterialTheme.typography.bodyMedium, color = muted)
                OutlinedButton(shape = ButtonShape, onClick = { SystemScreens.open(ctx, SystemScreens.appDetails(ctx)) }) { Text("Ouvrir les réglages de l'application") }
            } else AccentButton(onClick = { ask.launch(Manifest.permission.READ_CALENDAR) }) { Text("Autoriser la lecture de l'agenda") }
        } else {
            val events = state.events
            if (events != null) Block {
                if (events.isEmpty()) Text("Rien dans l'agenda ce jour-là.", Modifier.padding(vertical = 12.dp), style = MaterialTheme.typography.bodyLarge)
                events.forEachIndexed { i, e ->
                    if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    EventRow(e, day, zone) { if (!DayEventsReader.openEvent(ctx, e)) noApp() }
                }
            }
            OutlinedButton(shape = ButtonShape, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), onClick = { if (!DayEventsReader.openDay(ctx, day)) noApp() }) {
                Text("Ouvrir dans l'agenda")
            }
        }

        Group("Affichage") {
            ToggleRow("Sur l'accueil", data.settings.showDayOnHome, subtitle = "Le prochain événement, sous le réveil") { v ->
                vm.updateSettings { it.copy(showDayOnHome = v) }
            }
            ToggleRow("Quand le réveil sonne", data.settings.showDayOnRing, subtitle = "Visible aussi téléphone verrouillé") { v ->
                vm.updateSettings { it.copy(showDayOnRing = v) }
            }
            if (state.granted) {
                val calendars = remember(tick) { CalendarSync.listCalendars(ctx) }
                val shown = data.settings.dayCalendars ?: calendars.filter { it.visible }.map { it.id }.toSet()
                Section("Agendas affichés", calendars.filter { it.id in shown }.joinToString(", ") { it.name }.ifEmpty { "Aucun" }) {
                    calendars.groupBy { it.account }.forEach { (account, list) ->
                        Text(account, style = MaterialTheme.typography.labelLarge, color = muted)
                        list.forEach { c -> CalendarChoice(c, c.id in shown) { on -> vm.updateSettings { it.copy(dayCalendars = if (on) shown + c.id else shown - c.id) } } }
                    }
                    Text(
                        if (calendars.isEmpty()) "Aucun agenda sur ce téléphone."
                        else "Un agenda manque ? Dans Google Agenda, ouvrez Paramètres, touchez son nom et activez la synchronisation.",
                        style = MaterialTheme.typography.bodySmall, color = muted,
                    )
                }
            }
            LinkRow("Agendas qui coupent les réveils", "Un choix séparé, dans Jours sans réveil", onClick = onNoRing)
        }
    }
}

@Composable
private fun CalendarChoice(c: CalendarSync.CalendarInfo, on: Boolean, onChange: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().toggleable(on, role = Role.Checkbox, onValueChange = onChange).heightIn(min = 48.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
) {
    CalendarDot(c.color)
    Text(c.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
    Checkbox(checked = on, onCheckedChange = null)
}

@Composable
private fun EventRow(e: DayEvent, day: LocalDate, zone: ZoneId, onClick: () -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    fun at(ms: Long): String {
        val d = java.time.Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
        return DayAgenda.time(ms, zone) + if (d == day) "" else " (${Format.shortDate(d)})"
    }
    Row(
        Modifier.fillMaxWidth().clickable(onClickLabel = "Ouvrir dans l'agenda", onClick = onClick).heightIn(min = 56.dp).padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        val started = !e.allDay && java.time.Instant.ofEpochMilli(e.beginMs).atZone(zone).toLocalDate().isBefore(day)
        Text(
            when { e.allDay -> "Jour"; started -> "Suite"; else -> DayAgenda.time(e.beginMs, zone) },
            Modifier.width(56.dp), fontSize = 17.sp, fontWeight = FontWeight.Medium,
        )
        Column(Modifier.weight(1f)) {
            Text(e.title, fontSize = 17.sp, fontWeight = FontWeight.Medium)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CalendarDot(e.color)
                Text(
                    listOf(if (e.allDay) "Toute la journée" else "Jusqu'à ${at(e.endMs)}", e.calendar).filter { it.isNotBlank() }.joinToString(", "),
                    style = MaterialTheme.typography.bodyMedium, color = muted,
                )
            }
        }
    }
}
