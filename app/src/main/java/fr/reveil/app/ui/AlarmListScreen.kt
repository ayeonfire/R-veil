@file:OptIn(ExperimentalFoundationApi::class)

package fr.reveil.app.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.reveil.app.alarm.AlarmSkip
import fr.reveil.app.alarm.NextAlarmDisplay
import fr.reveil.app.data.UpdateChecker
import fr.reveil.app.domain.BedtimePlanner
import fr.reveil.app.domain.DayAgenda
import fr.reveil.app.domain.Format
import fr.reveil.app.domain.NextOccurrence
import fr.reveil.app.domain.RingTarget
import fr.reveil.app.domain.exceptionsFor
import fr.reveil.app.domain.silentReason
import fr.reveil.app.model.Alarm
import fr.reveil.app.model.Ambiance
import fr.reveil.app.model.AppData
import fr.reveil.app.model.Profile
import fr.reveil.app.model.ScheduleMode
import fr.reveil.app.model.SoundSource
import fr.reveil.app.ui.theme.ButtonShape
import fr.reveil.app.ui.theme.LocalAmbiance
import fr.reveil.app.ui.theme.SquircleShape
import fr.reveil.app.ui.theme.accentText
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZonedDateTime

/** Action faite depuis l'accueil et encore annulable. */
private data class Undo(val alarmId: Int, val text: String, val until: Long)

@Composable
fun AlarmListScreen(
    data: AppData,
    onOpen: (Int) -> Unit,
    onAdd: () -> Unit,
    onSettings: () -> Unit,
    onDay: () -> Unit,
    onTimers: () -> Unit,
    onToggle: (Int, Boolean) -> Unit,
    onSkipNext: (Int) -> Unit,
    onBulk: (BulkAction, Set<Int>) -> Unit,
    onBulkEdit: (Set<Int>) -> Unit,
    onReliability: () -> Unit,
    vm: MainViewModel,
    bottomBar: @Composable () -> Unit,
) {
    NotificationPermissionRequest()
    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val resume = rememberOnResumeCounter()
    var now by remember { mutableStateOf(ZonedDateTime.now()) }
    LaunchedEffect(resume) { while (true) { now = ZonedDateTime.now(); delay(20_000) } }
    val perms = remember(resume) { ctx.permissionState() }
    val next = remember(data, now) { NextOccurrence.nextOverall(data, now) }
    val bed = remember(data, now) { BedtimePlanner.next(data, now) }
    val warnings = remember(resume, next) { ctx.batteryWarnings(next, now) }
    var askOff by remember { mutableStateOf<Alarm?>(null) }
    val newVersion by UpdateChecker.available.collectAsStateWithLifecycle()
    LaunchedEffect(resume, data.settings.updateCheck) { if (data.settings.updateCheck) UpdateChecker.onOpen(ctx) }
    val showUpdate = data.settings.updateCheck && newVersion != null

    // Du réveil le plus proche (en haut) au plus lointain (en bas) ; les alarmes sans prochaine sonnerie à la fin.
    val nextMap = remember(data, now) { data.alarms.associate { it.id to NextOccurrence.nextForAlarm(it, data, now)?.toInstant() } }
    val sorted = remember(data, nextMap) {
        data.alarms.sortedWith(
            compareBy<Alarm>({ nextMap[it.id] == null }, { nextMap[it.id] ?: Instant.MAX }, { it.minuteOfDay }),
        )
    }
    val blocked = data.alarms.count { it.enabled && nextMap[it.id] == null }

    var selected by remember { mutableStateOf(setOf<Int>()) }
    var selecting by remember { mutableStateOf(false) }
    fun endSelection() { selecting = false; selected = emptySet() }
    var profileEdit by remember { mutableStateOf<Profile?>(null) }
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var undo by remember { mutableStateOf<Undo?>(null) }
    BackHandler(enabled = selecting) { endSelection() }
    // Les alarmes supprimées ne restent pas sélectionnées.
    LaunchedEffect(data.alarms.size) { selected = selected.filter { id -> data.alarms.any { it.id == id } }.toSet() }

    val ready = perms.allGood && blocked == 0
    TabScreen(
        title = {
            if (selecting) Text("${selected.size} sélectionnée(s)")
            else Row(
                Modifier.clip(SquircleShape(12.dp)).clickable(role = Role.Button, onClickLabel = "Ouvrir Fiabilité", onClick = onReliability).heightIn(min = 48.dp).padding(end = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val color = if (ready) linkColor() else if (LocalAmbiance.current == Ambiance.AUBE) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.error
                Icon(if (ready) Icons.Default.Check else Icons.Default.Warning, null, Modifier.size(20.dp), tint = color)
                Text(
                    if (!ready) "À vérifier" else if (next == null) "Aucun réveil actif" else "Prêt à sonner",
                    style = MaterialTheme.typography.titleMedium, color = color,
                )
            }
        },
        navigationIcon = { if (selecting) IconButton(onClick = { endSelection() }) { Icon(Icons.Default.Close, "Annuler la sélection") } },
        actions = {
            if (selecting) {
                val any = selected.isNotEmpty()
                IconButton(enabled = any, onClick = { confirmDelete = true }) { Icon(Icons.Default.Delete, "Supprimer") }
                Box {
                    TextButton(onClick = { menu = true }) { Text("Plus", color = linkColor()) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Modifier les réglages…") }, enabled = any, onClick = { menu = false; onBulkEdit(selected); endSelection() })
                        DropdownMenuItem(text = { Text("Activer") }, enabled = any, onClick = { menu = false; onBulk(BulkAction.ENABLE, selected); endSelection() })
                        DropdownMenuItem(text = { Text("Désactiver") }, enabled = any, onClick = { menu = false; onBulk(BulkAction.DISABLE, selected); endSelection() })
                        DropdownMenuItem(text = { Text("Dupliquer") }, enabled = any, onClick = { menu = false; onBulk(BulkAction.DUPLICATE, selected); endSelection() })
                        DropdownMenuItem(text = { Text("Créer un profil") }, enabled = any, onClick = { menu = false; profileEdit = Profile(0, "", selected.toList()); endSelection() })
                        DropdownMenuItem(text = { Text("Tout sélectionner") }, onClick = { menu = false; selected = data.alarms.map { it.id }.toSet() })
                    }
                }
            } else IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, "Paramètres") }
        },
        bottomBar = bottomBar,
    ) { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
        ) {
            if (showUpdate) item(key = "update") {
                UpdateCard(newVersion.orEmpty(), onLater = { UpdateChecker.later(ctx) }) {
                    if (!UpdateChecker.download(ctx)) Toast.makeText(ctx, "Aucun navigateur pour ouvrir le lien", Toast.LENGTH_LONG).show()
                }
            }
            if (!perms.allGood) item(key = "warn") {
                WarningCard(
                    "Autorisations manquantes : ${perms.missingNames().joinToString(", ")}. Le réveil pourrait être retardé ou ne pas s'afficher.",
                    listOf(
                        "Corriger" to { perms.fixIntent(ctx)?.let { SystemScreens.open(ctx, it) } ?: onReliability() },
                        "Voir tout" to onReliability,
                    ),
                )
            }
            warnings.forEachIndexed { i, w -> item(key = "bw$i") { WarningCard(w, emptyList()) } }

            if (!selecting) {
                item(key = "next") {
                    val nowMs = now.toInstant().toEpochMilli()
                    NextHero(
                        data, next, now, bed, undo?.takeIf { it.until > nowMs },
                        onOpen = { next?.let { n -> if (data.alarms.any { it.id == n.alarmId }) onOpen(n.alarmId) } },
                        onSkip = {
                            next?.let { n ->
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                vm.skipUpcoming(RingTarget(n.alarmId, n.snoozed, n.at.toInstant().toEpochMilli()))
                                undo = Undo(n.alarmId, "Réveil de ${Format.time(n.at)} sauté", n.at.toInstant().toEpochMilli())
                            }
                        },
                        onPostpone = {
                            next?.let { n ->
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                vm.postponeUpcoming(RingTarget(n.alarmId, n.snoozed, n.at.toInstant().toEpochMilli()))
                                undo = Undo(n.alarmId, "Réveil de ${Format.time(n.at)} décalé de ${AlarmSkip.POSTPONE_MINUTES} min", n.at.toInstant().toEpochMilli())
                            }
                        },
                        onUndo = { undo?.let { vm.undoUpcoming(it.alarmId) }; undo = null },
                    )
                }
                if (data.settings.showDayOnHome) item(key = "day") { DayRow(data, onDay) }
                item(key = "timers") {
                    QuickTimers(data.settings.quickTimers, onStart = { vm.timerAdd(it * 1000L, "", true); onTimers() }, onOther = onTimers)
                }
            }

            if (data.alarms.isEmpty()) item(key = "empty") { EmptyState(onAdd) }
            else item(key = "head") {
                Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Mes réveils", Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                    if (!selecting) {
                        TextButton(onClick = { selecting = true }) { Text("Sélectionner", color = linkColor()) }
                        TextButton(onClick = onAdd) { Text("Ajouter", color = linkColor()) }
                    }
                }
            }
            itemsIndexed(sorted, key = { _, a -> a.id }) { i, a ->
                AlarmRow(
                    a, data, now, first = i == 0, blocked = a.enabled && nextMap[a.id] == null, selecting = selecting, isSelected = a.id in selected,
                    onClick = { if (selecting) selected = if (a.id in selected) selected - a.id else selected + a.id else onOpen(a.id) },
                    onLongClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); selecting = true; selected = selected + a.id },
                    onToggle = { on -> if (!on && a.mode != ScheduleMode.ONCE) askOff = a else onToggle(a.id, on) },
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }

    profileEdit?.let { p ->
        ProfileEditor(p, data, onDismiss = { profileEdit = null }) { saved ->
            vm.saveProfile(if (saved.id == 0) saved.copy(id = vm.newProfileId()) else saved)
            profileEdit = null
        }
    }

    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Supprimer ${selected.size} alarme(s) ?") },
        text = { Text("Cette action est définitive (vous pouvez restaurer une sauvegarde).") },
        confirmButton = { TextButton(onClick = { onBulk(BulkAction.DELETE, selected); endSelection(); confirmDelete = false }) { Text("Supprimer", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Annuler") } },
    )

    askOff?.let { a ->
        val n = NextOccurrence.nextForAlarm(a, data, now)
        AlertDialog(
            onDismissRequest = { askOff = null },
            title = { Text("Désactiver « ${a.label.ifBlank { Format.minutes(a.minuteOfDay) }} » ?") },
            text = {
                Text(
                    (n?.let { "Prochaine sonnerie : ${Format.dayLabel(it.toLocalDate())} à ${Format.time(it)}.\n\n" } ?: "") +
                        "Voulez-vous la sauter une seule fois, ou la désactiver complètement ?",
                )
            },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(onClick = { onSkipNext(a.id); askOff = null }) { Text("Seulement la prochaine fois") }
                    TextButton(onClick = { onToggle(a.id, false); askOff = null }) { Text("Désactiver complètement") }
                }
            },
            dismissButton = { TextButton(onClick = { askOff = null }) { Text("Annuler") } },
        )
    }
}

/** Avertissements liés à la batterie : le réveil doit pouvoir sonner même téléphone presque vide. */
private fun Context.batteryWarnings(next: NextOccurrence.Upcoming?, now: ZonedDateTime): List<String> {
    val out = mutableListOf<String>()
    runCatching {
        val bm = getSystemService(BatteryManager::class.java)
        val level = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        val hoursLeft = next?.let { java.time.Duration.between(now, it.at).toHours() } ?: 99
        if (level in 1..20 && !bm.isCharging && hoursLeft <= 14) {
            out += "Batterie à $level % : branchez le téléphone, il pourrait s'éteindre avant le réveil."
        }
        if (getSystemService(PowerManager::class.java).isPowerSaveMode && next != null) {
            out += "Économiseur de batterie actif : les alarmes sonnent quand même, mais vérifiez que l'application reste « sans restriction »."
        }
    }
    return out
}

@Composable
private fun NotificationPermissionRequest() {
    if (Build.VERSION.SDK_INT < 33) return
    val ctx = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        NextAlarmDisplay.refresh(ctx)
    }
    LaunchedEffect(Unit) {
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

/** Lien ou libellé d'action posé directement sur le fond de l'écran. */
@Composable
private fun linkColor(): Color = if (LocalAmbiance.current == Ambiance.AUBE) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.accentText

/** Prochain réveil en très grand, avec ce qui explique un jour silencieux et les deux actions courantes. */
@Composable
private fun NextHero(
    data: AppData, next: NextOccurrence.Upcoming?, now: ZonedDateTime, bed: BedtimePlanner.Bedtime?, undo: Undo?,
    onOpen: () -> Unit, onSkip: () -> Unit, onPostpone: () -> Unit, onUndo: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val boxed = LocalAmbiance.current == Ambiance.CLASSIQUE
    val muted = if (boxed) cs.onSecondaryContainer else cs.onSurfaceVariant
    Surface(
        Modifier.fillMaxWidth().padding(bottom = 12.dp), shape = if (boxed) SquircleShape(28.dp) else RectangleShape,
        color = if (boxed) cs.secondaryContainer else Color.Transparent, contentColor = if (boxed) cs.onSecondaryContainer else cs.onBackground,
    ) {
        Column(if (boxed) Modifier.padding(16.dp) else Modifier) {
            if (next == null) {
                Text("Aucun réveil programmé", Modifier.padding(vertical = 16.dp), style = MaterialTheme.typography.headlineSmall)
            } else {
                Column(Modifier.fillMaxWidth().clickable(onClickLabel = "Modifier ce réveil", onClick = onOpen)) {
                    Text(Format.dayLabel(next.at.toLocalDate()).replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.titleMedium)
                    // Taille fixe en dp : déjà très grande, elle ne doit pas déborder avec une grande police système.
                    val size = with(LocalDensity.current) { 108.dp.toSp() }
                    Text(
                        Format.time(next.at), maxLines = 1, softWrap = false,
                        style = MaterialTheme.typography.displayLarge.copy(fontSize = size, lineHeight = size, letterSpacing = (-0.04).em),
                    )
                    Text(
                        listOf(next.label, Format.remaining(now, next.at).let { if (next.label.isBlank()) it else it.replaceFirstChar { c -> c.lowercase() } })
                            .filter { it.isNotBlank() }.joinToString(", "),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    if (bed != null) Text("Coucher conseillé à ${Format.time(bed.bedAt)}", style = MaterialTheme.typography.bodyMedium, color = muted)
                }
            }
            // Aujourd'hui ou demain sans sonnerie alors qu'un réveil était prévu : dire pourquoi.
            val today = now.toLocalDate()
            listOf(today to "Aujourd'hui", today.plusDays(1) to "Demain")
                .firstNotNullOfOrNull { (d, w) -> silentReason(data, d)?.let { "$w, rien ne sonne : $it" } }
                ?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = muted) }
            if (undo != null) Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(undo.text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = onUndo) { Text("Annuler", color = if (boxed) cs.onSecondaryContainer else linkColor()) }
            }
            // Tant que l'annulation est proposée, pas de second « Sauter » : un double appui ne peut pas couper deux réveils.
            if (next != null && undo == null) Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SoftButton("Sauter ce réveil", Modifier.weight(1f), onSkip)
                SoftButton("Décaler de ${AlarmSkip.POSTPONE_MINUTES} min", Modifier.weight(1f), onPostpone)
            }
        }
    }
}

/** Action secondaire : fond discret, sans contour. */
@Composable
private fun SoftButton(text: String, modifier: Modifier, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier.heightIn(min = 48.dp).clip(ButtonShape).background(if (LocalAmbiance.current == Ambiance.CLASSIQUE) cs.surface else cs.surfaceVariant)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 8.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = cs.onSurface, fontWeight = FontWeight.Medium, fontSize = 15.sp, textAlign = TextAlign.Center) }
}

@Composable
private fun DayRow(data: AppData, onClick: () -> Unit) {
    val state = rememberDayEvents(data, java.time.LocalDate.now())
    Column {
        LinkRow(
            "Ma journée",
            when {
                !state.granted -> "Afficher ici les événements de votre agenda"
                state.events == null -> "Lecture de l'agenda…"
                else -> DayAgenda.summary(state.events, System.currentTimeMillis(), java.time.ZoneId.systemDefault()) ?: "Rien d'autre aujourd'hui"
            },
            dot = state.events?.let { DayAgenda.next(it, System.currentTimeMillis()) }?.color,
            onClick = onClick,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** Un appui lance le minuteur. Les durées sont celles choisies dans l'onglet Minuteur. */
@Composable
private fun QuickTimers(durations: List<Int>, onStart: (Int) -> Unit, onOther: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.padding(top = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Lancer un minuteur", Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = onOther) { Text("Autre durée", color = linkColor()) }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            durations.forEach { sec ->
                Box(
                    Modifier.widthIn(min = 80.dp).heightIn(min = 60.dp).clip(SquircleShape(18.dp)).background(cs.secondary)
                        .clickable(role = Role.Button, onClickLabel = "Lancer le minuteur") { onStart(sec) }.padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(fmtQuick(sec), color = cs.onSecondary, fontWeight = FontWeight.Medium, fontSize = 17.sp) }
            }
        }
    }
}

/** Bandeau discret : une version plus récente est publiée. */
@Composable
private fun UpdateCard(version: String, onLater: () -> Unit, onDownload: () -> Unit) {
    Card(
        Modifier.fillMaxWidth().padding(bottom = 12.dp), shape = SquircleShape(24.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp)) {
            Text("Version $version disponible", style = MaterialTheme.typography.titleSmall)
            Text(
                "Installez-la par-dessus : vos réveils sont conservés.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onLater) { Text("Plus tard") }
                TextButton(onClick = onDownload) { Text("Télécharger") }
            }
        }
    }
}

@Composable
private fun WarningCard(text: String, actions: List<Pair<String, () -> Unit>>) {
    Card(
        Modifier.fillMaxWidth().padding(bottom = 12.dp), shape = SquircleShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Warning, null)
                Spacer(Modifier.width(12.dp))
                Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            }
            if (actions.isNotEmpty()) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                actions.forEach { (label, act) -> TextButton(onClick = act) { Text(label) } }
            }
        }
    }
}

@Composable
fun ProfileEditor(initial: Profile, data: AppData, onDismiss: () -> Unit, onSave: (Profile) -> Unit) {
    var name by remember { mutableStateOf(initial.name) }
    var ids by remember { mutableStateOf(initial.alarmIds.toSet()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id == 0) "Nouveau profil" else "Modifier le profil") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedTextField(name, { name = it.take(24) }, label = { Text("Nom (ex. Semaine travaillée, Vacances)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Alarmes de ce profil :", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
                data.alarms.sortedBy { it.minuteOfDay }.forEach { a ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = a.id in ids, onCheckedChange = { ids = if (it) ids + a.id else ids - a.id })
                        Text("${Format.minutes(a.minuteOfDay)}  ${a.label}".trim(), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { onSave(initial.copy(name = name.trim(), alarmIds = ids.toList())) }) { Text("Enregistrer") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}

@Composable
private fun AlarmRow(
    a: Alarm, data: AppData, now: ZonedDateTime, first: Boolean, blocked: Boolean, selecting: Boolean, isSelected: Boolean,
    onClick: () -> Unit, onLongClick: () -> Unit, onToggle: (Boolean) -> Unit, modifier: Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val flat = LocalAmbiance.current == Ambiance.EPUREE
    val name = a.label.ifBlank { "Réveil" }
    val shape = SquircleShape(if (flat) 12.dp else 22.dp)
    val tags = buildList {
        if (a.skipHolidays) add("fériés exclus")
        when (a.sound) {
            SoundSource.FILE -> add(if (a.clipStartMs > 0 || a.clipEndMs > 0) "extrait musical" else "musique")
            SoundSource.PLAYLIST -> add("playlist")
            else -> Unit
        }
        if (data.exceptions.any { it.alarmId == a.id }) add("exceptions")
    }
    Column(modifier.fillMaxWidth()) {
        if (flat && !first) HorizontalDivider(color = cs.outlineVariant)
        Row(
            Modifier.fillMaxWidth().padding(bottom = if (flat) 0.dp else 8.dp).clip(shape)
                .background(if (isSelected) cs.secondaryContainer else if (flat) Color.Transparent else cs.surfaceContainer)
                .combinedClickable(onClick = onClick, onLongClick = onLongClick, onLongClickLabel = "Sélectionner")
                .heightIn(min = 64.dp).padding(horizontal = if (flat) 0.dp else 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selecting) {
                Checkbox(checked = isSelected, onCheckedChange = null)
                Spacer(Modifier.width(12.dp))
            }
            val ink = if (isSelected) cs.onSecondaryContainer else if (a.enabled) cs.onSurface else cs.onSurfaceVariant
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(alarmLine(a), style = MaterialTheme.typography.bodyMedium, color = if (isSelected) ink else cs.onSurfaceVariant)
                if (tags.isNotEmpty()) Text(tags.joinToString(", ").replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodySmall, color = if (isSelected) ink else cs.onSurfaceVariant)
                data.snoozes.firstOrNull { it.alarmId == a.id && it.triggerAtMillis > now.toInstant().toEpochMilli() }?.let { s ->
                    val at = Instant.ofEpochMilli(s.triggerAtMillis).atZone(now.zone)
                    Text(
                        (if (s.count == 0) "Décalé : sonnera " else "Relance : sonnera ") + "${Format.dayLabel(at.toLocalDate())} à ${Format.time(at)}",
                        style = MaterialTheme.typography.labelLarge, color = if (isSelected) ink else cs.accentText,
                    )
                }
                // Interrupteur activé mais rien de programmé : le dire clairement, avec la raison.
                if (blocked) Text(
                    "Ne sonnera pas : " + NextOccurrence.blockedReason(a, now, data.settings.region, data.exceptionsFor(a)),
                    style = MaterialTheme.typography.labelLarge, color = if (LocalAmbiance.current == Ambiance.AUBE) cs.onSurface else cs.error,
                )
            }
            if (!selecting) Switch(
                modifier = Modifier.padding(start = 12.dp).semantics { contentDescription = "Réveil ${a.label.ifBlank { alarmLine(a) }}" },
                checked = a.enabled, onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(checkedTrackColor = cs.secondary, checkedThumbColor = cs.surface),
            )
        }
    }
}

@Composable
private fun EmptyState(onAdd: () -> Unit) {
    val c = MaterialTheme.colorScheme.secondary
    Column(
        Modifier.fillMaxWidth().padding(vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Canvas(Modifier.size(96.dp)) {
            val w = 6.dp.toPx()
            val m = Offset(size.width / 2, size.height * 0.56f)
            drawCircle(c, radius = size.width * 0.36f, center = m, style = Stroke(width = w, cap = StrokeCap.Round))
            drawLine(c, m, Offset(m.x, size.height * 0.36f), w, StrokeCap.Round)
            drawLine(c, m, Offset(size.width * 0.64f, size.height * 0.66f), w, StrokeCap.Round)
            drawLine(c, Offset(size.width * 0.12f, size.height * 0.2f), Offset(size.width * 0.28f, size.height * 0.06f), w, StrokeCap.Round)
            drawLine(c, Offset(size.width * 0.88f, size.height * 0.2f), Offset(size.width * 0.72f, size.height * 0.06f), w, StrokeCap.Round)
        }
        Text("Aucune alarme", style = MaterialTheme.typography.titleLarge)
        Text(
            "Créez votre premier réveil en quelques secondes.", style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
        )
        AccentButton(onClick = onAdd) { Text("Créer un réveil") }
    }
}
