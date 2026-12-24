@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package fr.reveil.app.ui

import androidx.compose.material.icons.filled.Close
import fr.reveil.app.ui.theme.accentText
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import fr.reveil.app.model.AppData
import fr.reveil.app.model.TimerItem
import kotlinx.coroutines.delay

// ---------------- Barre de navigation Réveil / Minuteur / Chrono ----------------

@Composable
fun ClockBottomBar(route: String, onNavigate: (String) -> Unit) {
    NavigationBar {
        listOf(Triple("list", "Réveil", 0), Triple("timers", "Minuteur", 1), Triple("stopwatch", "Chrono", 2)).forEach { (r, label, i) ->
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
    Scaffold(
        topBar = { TopAppBar(title = { Text("Minuteur", fontWeight = FontWeight.SemiBold) }, actions = { IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, "Paramètres") } }) },
        bottomBar = bottomBar,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                text = { Text("Nouveau") }, icon = { Icon(Icons.Default.Add, null) }, onClick = { adding = true },
                containerColor = MaterialTheme.colorScheme.secondary, contentColor = MaterialTheme.colorScheme.onSecondary,
            )
        },
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, pad.calculateTopPadding() + 8.dp, 16.dp, pad.calculateBottomPadding() + 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Démarrage rapide", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.accentText)
                    TextButton(onClick = { editQuick = !editQuick }) { Text(if (editQuick) "Terminé" else "Personnaliser") }
                }
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    data.settings.quickTimers.forEach { sec ->
                        FilterChip(
                            selected = editQuick,
                            onClick = {
                                if (editQuick) vm.updateSettings { s -> s.copy(quickTimers = s.quickTimers - sec) }
                                else vm.timerAdd(sec * 1000L, "", true)
                            },
                            label = { Text(fmtQuick(sec)) },
                            trailingIcon = if (editQuick) ({ Icon(Icons.Default.Close, "Retirer", Modifier.size(16.dp)) }) else null,
                        )
                    }
                    if (editQuick) FilterChip(selected = false, onClick = { addQuick = true }, label = { Text("+ Ajouter") })
                }
                if (editQuick) Text("Touchez une durée pour la retirer, ou ajoutez la vôtre.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item {
                Section("Sonnerie des minuteurs", data.settings.timerSound.name ?: "Sonnerie d'alarme du téléphone") {
                    SoundChoiceEditor(data.settings.timerSound) { c -> vm.updateSettings { it.copy(timerSound = c) } }
                }
            }
            if (data.timers.isEmpty()) item {
                Text("Aucun minuteur. Touchez une durée ci-dessus ou « Nouveau ».", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(data.timers, key = { it.id }) { t -> TimerCard(t, now, vm) }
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
    val arc = if (t.running) cs.secondary else cs.outline
    Card(
        Modifier.fillMaxWidth(), shape = SquircleShape(28.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, cs.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = cs.surfaceContainer),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            androidx.compose.foundation.layout.Box(Modifier.size(116.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val sw = 9.dp.toPx()
                    val sz = Size(size.width - sw, size.height - sw)
                    val tl = Offset(sw / 2, sw / 2)
                    drawArc(track, 0f, 360f, false, topLeft = tl, size = sz, style = Stroke(sw, cap = StrokeCap.Round))
                    drawArc(arc, -90f, 360f * fraction, false, topLeft = tl, size = sz, style = Stroke(sw, cap = StrokeCap.Round))
                }
                Text(fmtHms(remaining), style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(t.label.ifBlank { "Minuteur de ${fmtHms(t.durationMs)}" }, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    IconButton(onClick = { if (t.running || t.pausedMs > 0) confirmDelete = true else vm.timerDelete(t.id) }) { Icon(Icons.Default.Delete, "Supprimer le minuteur") }
                }
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
    Scaffold(
        topBar = { TopAppBar(title = { Text("Chronomètre", fontWeight = FontWeight.SemiBold) }, actions = { IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, "Paramètres") } }) },
        bottomBar = bottomBar,
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(top = pad.calculateTopPadding(), bottom = pad.calculateBottomPadding()).padding(horizontal = 20.dp),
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
