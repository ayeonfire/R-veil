@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package fr.reveil.app.ui

import fr.reveil.app.ui.theme.SquircleShape
import fr.reveil.app.ui.theme.ButtonShape
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import fr.reveil.app.domain.TimerActions
import fr.reveil.app.model.Ambiance
import fr.reveil.app.ui.theme.LocalAmbiance
import fr.reveil.app.ui.theme.shapeTint
import kotlin.math.pow
import fr.reveil.app.model.AppData
import fr.reveil.app.model.TimerItem
import kotlinx.coroutines.delay

// ---------------- Barre de navigation Réveil / Minuteur / Chrono ----------------

@Composable
fun ClockBottomBar(route: String, onNavigate: (String) -> Unit) {
    NavigationBar(containerColor = if (LocalAmbiance.current == Ambiance.EPUREE) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 0.dp) {
        listOf(Triple("list", "Réveil", 0), Triple("timers", "Minuteur", 1), Triple("stopwatch", "Chrono", 2), Triple("calendar", "Calendrier", 3)).forEach { (r, label, i) ->
            NavigationBarItem(selected = route == r, onClick = { onNavigate(r) }, icon = { NavIcon(i) }, label = { Text(label) })
        }
    }
}

@Composable
private fun NavIcon(kind: Int) {
    val c = LocalContentColor.current
    Canvas(Modifier.size(24.dp)) {
        val w = size.width
        val st = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        when (kind) {
            0 -> { // réveil
                drawCircle(c, radius = w * 0.34f, center = Offset(w / 2, w * 0.56f), style = st)
                drawLine(c, Offset(w / 2, w * 0.56f), Offset(w / 2, w * 0.38f), strokeWidth = st.width, cap = StrokeCap.Round)
                drawLine(c, Offset(w / 2, w * 0.56f), Offset(w * 0.62f, w * 0.64f), strokeWidth = st.width, cap = StrokeCap.Round)
                drawLine(c, Offset(w * 0.14f, w * 0.22f), Offset(w * 0.28f, w * 0.1f), strokeWidth = st.width, cap = StrokeCap.Round)
                drawLine(c, Offset(w * 0.86f, w * 0.22f), Offset(w * 0.72f, w * 0.1f), strokeWidth = st.width, cap = StrokeCap.Round)
            }
            1 -> { // sablier
                drawLine(c, Offset(w * 0.25f, w * 0.1f), Offset(w * 0.75f, w * 0.1f), strokeWidth = st.width, cap = StrokeCap.Round)
                drawLine(c, Offset(w * 0.25f, w * 0.9f), Offset(w * 0.75f, w * 0.9f), strokeWidth = st.width, cap = StrokeCap.Round)
                drawLine(c, Offset(w * 0.3f, w * 0.1f), Offset(w * 0.7f, w * 0.5f), strokeWidth = st.width, cap = StrokeCap.Round)
                drawLine(c, Offset(w * 0.7f, w * 0.1f), Offset(w * 0.3f, w * 0.5f), strokeWidth = st.width, cap = StrokeCap.Round)
                drawLine(c, Offset(w * 0.3f, w * 0.9f), Offset(w * 0.7f, w * 0.5f), strokeWidth = st.width, cap = StrokeCap.Round)
                drawLine(c, Offset(w * 0.7f, w * 0.9f), Offset(w * 0.3f, w * 0.5f), strokeWidth = st.width, cap = StrokeCap.Round)
            }
            3 -> { // calendrier
                drawRoundRect(c, topLeft = Offset(w * 0.14f, w * 0.2f), size = Size(w * 0.72f, w * 0.66f), cornerRadius = CornerRadius(w * 0.16f), style = st)
                drawLine(c, Offset(w * 0.14f, w * 0.42f), Offset(w * 0.86f, w * 0.42f), strokeWidth = st.width)
                drawLine(c, Offset(w * 0.34f, w * 0.1f), Offset(w * 0.34f, w * 0.24f), strokeWidth = st.width, cap = StrokeCap.Round)
                drawLine(c, Offset(w * 0.66f, w * 0.1f), Offset(w * 0.66f, w * 0.24f), strokeWidth = st.width, cap = StrokeCap.Round)
            }
            else -> { // chronomètre
                drawCircle(c, radius = w * 0.34f, center = Offset(w / 2, w * 0.58f), style = st)
                drawLine(c, Offset(w * 0.4f, w * 0.1f), Offset(w * 0.6f, w * 0.1f), strokeWidth = st.width, cap = StrokeCap.Round)
                drawLine(c, Offset(w / 2, w * 0.1f), Offset(w / 2, w * 0.24f), strokeWidth = st.width, cap = StrokeCap.Round)
                drawLine(c, Offset(w / 2, w * 0.58f), Offset(w * 0.66f, w * 0.42f), strokeWidth = st.width, cap = StrokeCap.Round)
            }
        }
    }
}

// ---------------- Minuteurs ----------------

fun fmtHms(ms: Long): String {
    val s = (ms + 999) / 1000
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%02d:%02d".format(m, sec)
}

@Composable
fun TimerScreen(data: AppData, vm: MainViewModel, onSettings: () -> Unit, bottomBar: @Composable () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val anyRunning = data.timers.any { it.running }
    LaunchedEffect(anyRunning) {
        while (anyRunning) { now = System.currentTimeMillis(); delay(200) }
        now = System.currentTimeMillis()
    }
    var adding by remember { mutableStateOf(false) }
    var editQuick by remember { mutableStateOf(false) }
    var addQuick by remember { mutableStateOf(false) }
    TabScreen(
        title = { Text("Minuteur", fontWeight = FontWeight.SemiBold) },
        actions = { IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, "Paramètres") } }, bottomBar = bottomBar,
    ) { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Ce qui tourne d'abord, le plus proche de la fin en premier.
            items(data.timers.sortedWith(compareBy({ !it.running }, { it.endsAt }, { it.id })), key = { it.id }) { t -> TimerCard(t, now, vm) }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Nouveau minuteur", Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { editQuick = !editQuick }) { Text(if (editQuick) "Terminé" else "Modifier les durées") }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    data.settings.quickTimers.forEach { sec ->
                        DurationTile(fmtQuick(sec) + if (editQuick) "  ×" else "", if (editQuick) "Retirer ${fmtQuick(sec)}" else "Lancer ${fmtQuick(sec)}", false) {
                            if (editQuick) vm.updateSettings { s -> s.copy(quickTimers = s.quickTimers - sec) }
                            else vm.timerAdd(sec * 1000L, "", true)
                        }
                    }
                    if (editQuick) DurationTile("Ajouter", "Ajouter une durée", true) { addQuick = true }
                    else DurationTile("Autre", "Choisir une autre durée", true) { adding = true }
                }
                if (editQuick) Text("Touchez une durée pour la retirer, ou ajoutez la vôtre.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item {
                val s = data.settings
                val chosen = TimerActions.shortcuts(s.quickTimers, s.iconTimers)
                Section("Minuteurs sur l'icône", chosen.joinToString(", ") { fmtQuick(it) }.ifEmpty { "Aucun" }) { IconTimers(s.quickTimers, chosen, vm) }
            }
            item {
                Section("Sonnerie des minuteurs", data.settings.timerSound.name ?: "Sonnerie d'alarme du téléphone") {
                    SoundChoiceEditor(data.settings.timerSound) { c -> vm.updateSettings { it.copy(timerSound = c) } }
                }
            }
        }
    }
    if (adding) NewTimerDialog(onDismiss = { adding = false }) { ms, label -> vm.timerAdd(ms, label, true); adding = false }
    if (addQuick) DurationDialog(onDismiss = { addQuick = false }) { sec ->
        vm.updateSettings { s -> s.copy(quickTimers = (s.quickTimers + sec).distinct().sorted()) }
        addQuick = false
    }
}

fun fmtQuick(sec: Int): String = when {
    sec % 3600 == 0 -> "${sec / 3600} h"
    sec % 60 == 0 -> "${sec / 60} min"
    sec > 60 -> "${sec / 60} min ${sec % 60} s"
    else -> "$sec s"
}

/** Choix des durées proposées en appui long sur l'icône de l'application. */
@Composable
private fun IconTimers(quick: List<Int>, chosen: List<Int>, vm: MainViewModel) {
    var adding by remember { mutableStateOf(false) }
    val full = chosen.size >= TimerActions.MAX_SHORTCUTS
    fun set(l: List<Int>) = vm.updateSettings { it.copy(iconTimers = l.distinct().sorted()) }
    Text(
        "Appui long sur l'icône de l'application pour les lancer. ${TimerActions.MAX_SHORTCUTS} au maximum" + if (full) " : retirez-en une pour en choisir une autre." else ".",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        (quick + chosen).distinct().sorted().forEach { sec ->
            val on = sec in chosen
            FilterChip(selected = on, enabled = on || !full, onClick = { set(if (on) chosen - sec else chosen + sec) }, label = { Text(fmtQuick(sec)) })
        }
    }
    OutlinedButton(shape = ButtonShape, enabled = !full, onClick = { adding = true }) { Text("Autre durée") }
    if (adding) DurationDialog(onDismiss = { adding = false }) { set(chosen + it); adding = false }
}

@Composable
private fun DurationTile(label: String, spoken: String, accent: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(
        Modifier.widthIn(min = 76.dp).heightIn(min = 56.dp).clip(SquircleShape(18.dp)).background(if (accent) cs.secondary else cs.surfaceVariant)
            .clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = spoken }.padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = if (accent) cs.onSecondary else cs.onSurface, fontWeight = FontWeight.Medium, fontSize = 16.sp) }
}

/** Contour superelliptique parcouru dans le sens horaire depuis le haut : l'anneau du minuteur reprend la forme de l'appli. */
private fun squircleRing(size: Size, inset: Float): Path {
    val rx = size.width / 2 - inset
    val ry = size.height / 2 - inset
    return Path().apply {
        for (i in 0..240) {
            val t = -Math.PI / 2 + 2 * Math.PI * i / 240
            val c = kotlin.math.cos(t)
            val s = kotlin.math.sin(t)
            val x = size.width / 2 + rx * (kotlin.math.sign(c) * kotlin.math.abs(c).pow(0.6)).toFloat()
            val y = size.height / 2 + ry * (kotlin.math.sign(s) * kotlin.math.abs(s).pow(0.6)).toFloat()
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
    }
}

@Composable
private fun DurationDialog(onDismiss: () -> Unit, onCreate: (Int) -> Unit) {
    var m by remember { mutableStateOf("2") }
    var s by remember { mutableStateOf("0") }
    fun n(x: String) = x.filter { it.isDigit() }.take(3).toIntOrNull() ?: 0
    val sec = n(m) * 60 + n(s)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nouvelle durée rapide") },
        text = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(m, { m = it.filter { c -> c.isDigit() }.take(3) }, label = { Text("min") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                OutlinedTextField(s, { s = it.filter { c -> c.isDigit() }.take(2) }, label = { Text("s") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
            }
        },
        confirmButton = { TextButton(enabled = sec > 0, onClick = { onCreate(sec) }) { Text("Ajouter") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}

@Composable
private fun TimerCard(t: TimerItem, now: Long, vm: MainViewModel) {
    val remaining = when {
        t.running -> (t.endsAt - now).coerceAtLeast(0)
        t.pausedMs > 0 -> t.pausedMs
        else -> t.durationMs
    }
    val fraction = if (t.durationMs <= 0) 0f else (remaining.toFloat() / t.durationMs).coerceIn(0f, 1f)
    val cs = MaterialTheme.colorScheme
    val track = cs.surfaceVariant
    var confirmDelete by remember { mutableStateOf(false) }
    if (confirmDelete) ConfirmDialog(
        "Supprimer ce minuteur ?", "Il reste ${fmtHms(remaining)} : il ne sonnera pas.", "Supprimer", onDismiss = { confirmDelete = false },
    ) { vm.timerDelete(t.id) }
    val arc = if (t.running) cs.shapeTint(cs.secondary) else cs.outline
    Card(
        Modifier.fillMaxWidth(), shape = SquircleShape(28.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, cs.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = cs.surfaceContainer),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(Modifier.size(116.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val sw = 9.dp.toPx()
                    val ring = squircleRing(size, sw / 2)
                    drawPath(ring, track, style = Stroke(sw))
                    val measure = PathMeasure().apply { setPath(ring, false) }
                    val left = Path().also { measure.getSegment(0f, measure.length * fraction, it, true) }
                    drawPath(left, arc, style = Stroke(sw, cap = StrokeCap.Round))
                }
                Text(fmtHms(remaining), style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(t.label.ifBlank { "Minuteur de ${fmtHms(t.durationMs)}" }, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    IconButton(onClick = { if (t.running || t.pausedMs > 0) confirmDelete = true else vm.timerDelete(t.id) }) { Icon(Icons.Default.Delete, "Supprimer le minuteur") }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (t.running) {
                        AccentButton(onClick = { vm.timerPause(t.id) }) { Text("Pause") }
                        OutlinedButton(shape = ButtonShape, onClick = { vm.timerAddMinute(t.id) }) { Text("+1 min") }
                    } else {
                        AccentButton(onClick = { vm.timerStart(t.id) }) { Text(if (t.pausedMs > 0) "Reprendre" else "Démarrer") }
                    }
                    if (t.running || t.pausedMs > 0) OutlinedButton(shape = ButtonShape, onClick = { vm.timerReset(t.id) }) { Text("Réinitialiser") }
                }
            }
        }
    }
}

@Composable
private fun NewTimerDialog(onDismiss: () -> Unit, onCreate: (Long, String) -> Unit) {
    var h by remember { mutableStateOf("0") }
    var m by remember { mutableStateOf("10") }
    var s by remember { mutableStateOf("0") }
    var label by remember { mutableStateOf("") }
    fun n(x: String) = x.filter { it.isDigit() }.take(2).toLongOrNull() ?: 0L
    val ms = (n(h) * 3600 + n(m) * 60 + n(s)) * 1000
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nouveau minuteur") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(Triple("h", h, { v: String -> h = v }), Triple("min", m, { v: String -> m = v }), Triple("s", s, { v: String -> s = v })).forEach { (u, v, set) ->
                        OutlinedTextField(
                            v, { set(it.filter { c -> c.isDigit() }.take(2)) }, label = { Text(u) }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f),
                        )
                    }
                }
                OutlinedTextField(label, { label = it.take(40) }, label = { Text("Nom (optionnel)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton(enabled = ms > 0, onClick = { onCreate(ms, label) }) { Text("Démarrer") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}

// ---------------- Chronomètre ----------------

fun fmtSw(ms: Long): String {
    val h = ms / 3_600_000
    val m = (ms / 60_000) % 60
    val s = (ms / 1000) % 60
    val cs = (ms % 1000) / 10
    return if (h > 0) "%d:%02d:%02d,%02d".format(h, m, s, cs) else "%02d:%02d,%02d".format(m, s, cs)
}

@Composable
fun StopwatchScreen(data: AppData, vm: MainViewModel, onSettings: () -> Unit, bottomBar: @Composable () -> Unit) {
    val sw = data.stopwatch
    val running = sw.startedAt > 0
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(running) {
        while (running) { now = System.currentTimeMillis(); delay(33) }
        now = System.currentTimeMillis()
    }
    val elapsed = sw.accumMs + if (running) (now - sw.startedAt).coerceAtLeast(0) else 0
    TabScreen(
        title = { Text("Chrono", fontWeight = FontWeight.SemiBold) },
        actions = { IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, "Paramètres") } }, bottomBar = bottomBar,
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                fmtSw(elapsed), Modifier.padding(vertical = 36.dp),
                style = TextStyle(fontSize = 62.sp, fontWeight = FontWeight.Light, fontFeatureSettings = "tnum"),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedButton(
                    onClick = { if (running) vm.swLap() else vm.swReset() },
                    enabled = running || elapsed > 0,
                    modifier = Modifier.weight(1f).height(64.dp), shape = SquircleShape(24.dp),
                ) { Text(if (running) "Tour" else "Réinitialiser", fontSize = 18.sp) }
                Button(
                    onClick = { vm.swToggle() },
                    modifier = Modifier.weight(1f).height(64.dp), shape = SquircleShape(24.dp),
                    colors = if (running) ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError)
                    else ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary, contentColor = MaterialTheme.colorScheme.onSecondary),
                ) { Text(if (running) "Pause" else if (elapsed > 0) "Reprendre" else "Démarrer", fontSize = 18.sp) }
            }
            LazyColumn(Modifier.fillMaxWidth().padding(top = 24.dp)) {
                item {
                    val st = data.settings
                    Section("Signal sonore", if (st.swSignalSeconds > 0) "après ${fmtQuick(st.swSignalSeconds)}" + (if (st.swSignalRepeat) ", répété" else "") else "désactivé") {
                        ToggleRow("Émettre un signal pendant le chrono", st.swSignalSeconds > 0) { on ->
                            vm.updateSettings { it.copy(swSignalSeconds = if (on) 300 else 0) }
                        }
                        if (st.swSignalSeconds > 0) {
                            LabeledSlider("Signal après", st.swSignalSeconds / 60, 1..120, " min") { m -> vm.updateSettings { it.copy(swSignalSeconds = m * 60) } }
                            ToggleRow("Répéter à chaque intervalle", st.swSignalRepeat) { r -> vm.updateSettings { it.copy(swSignalRepeat = r) } }
                            SoundChoiceEditor(st.swSound) { c -> vm.updateSettings { it.copy(swSound = c) } }
                            Text("Le signal sonne même application fermée, tant que le chronomètre tourne.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                val laps = sw.laps
                itemsIndexed(laps.reversed()) { i, total ->
                    val idx = laps.size - i
                    val prev = if (idx >= 2) laps[idx - 2] else 0L
                    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                        Text("Tour $idx", Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("+" + fmtSw(total - prev), Modifier.weight(1.4f), style = TextStyle(fontFeatureSettings = "tnum"))
                        Text(fmtSw(total), style = TextStyle(fontFeatureSettings = "tnum"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
