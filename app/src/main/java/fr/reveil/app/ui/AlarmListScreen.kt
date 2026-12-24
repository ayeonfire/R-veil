@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)

package fr.reveil.app.ui

import android.widget.Toast
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.reveil.app.data.UpdateChecker
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import fr.reveil.app.ui.theme.accentText
import fr.reveil.app.ui.theme.SquircleShape
import fr.reveil.app.ui.theme.ButtonShape
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.material3.Button
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import fr.reveil.app.model.Profile
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import fr.reveil.app.alarm.NextAlarmDisplay
import fr.reveil.app.domain.BedtimePlanner
import fr.reveil.app.domain.Format
import fr.reveil.app.domain.NextOccurrence
import fr.reveil.app.domain.exceptionsFor
import fr.reveil.app.model.Alarm
import fr.reveil.app.model.AppData
import fr.reveil.app.model.ScheduleMode
import fr.reveil.app.model.SoundSource
import fr.reveil.app.ui.theme.LocalReduceMotion
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZonedDateTime

@Composable
fun AlarmListScreen(
    data: AppData,
    onOpen: (Int) -> Unit,
    onAdd: () -> Unit,
    onCalendar: () -> Unit,
    onSettings: () -> Unit,
    onToggle: (Int, Boolean) -> Unit,
    onSkipNext: (Int) -> Unit,
    onBulk: (BulkAction, Set<Int>) -> Unit,
    onBulkEdit: (Set<Int>) -> Unit,
    onDiagnostic: () -> Unit,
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
    val sorted = remember(data, now) {
        val nextMap = data.alarms.associate { it.id to NextOccurrence.nextForAlarm(it, data, now)?.toInstant() }
        data.alarms.sortedWith(
            compareBy<Alarm>({ nextMap[it.id] == null }, { nextMap[it.id] ?: Instant.MAX }, { it.minuteOfDay }),
        )
    }

    var selected by remember { mutableStateOf(setOf<Int>()) }
    val selecting = selected.isNotEmpty()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var highlight by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(highlight) { if (highlight != null) { delay(3500); highlight = null } }
    var showProfiles by remember { mutableStateOf(false) }
    var profileEdit by remember { mutableStateOf<Profile?>(null) }
    val showProfilesRow = data.profiles.isNotEmpty() || data.alarms.size > 1
    val showHint = data.alarms.isNotEmpty() && !selecting
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    BackHandler(enabled = selecting) { selected = emptySet() }
    // Les alarmes supprimées ne restent pas sélectionnées.
    LaunchedEffect(data.alarms.size) { selected = selected.filter { id -> data.alarms.any { it.id == id } }.toSet() }

    Scaffold(
        topBar = {
            if (selecting) {
                TopAppBar(
                    title = { Text("${selected.size} sélectionnée(s)") },
                    navigationIcon = { IconButton(onClick = { selected = emptySet() }) { Icon(Icons.Default.Close, "Annuler la sélection") } },
                    actions = {
                        IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Default.Delete, "Supprimer") }
                        Box {
                            TextButton(onClick = { menu = true }) { Text("Plus") }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(text = { Text("Modifier les réglages…") }, onClick = { menu = false; onBulkEdit(selected); selected = emptySet() })
                                DropdownMenuItem(text = { Text("Activer") }, onClick = { menu = false; onBulk(BulkAction.ENABLE, selected); selected = emptySet() })
                                DropdownMenuItem(text = { Text("Désactiver") }, onClick = { menu = false; onBulk(BulkAction.DISABLE, selected); selected = emptySet() })
                                DropdownMenuItem(text = { Text("Dupliquer") }, onClick = { menu = false; onBulk(BulkAction.DUPLICATE, selected); selected = emptySet() })
                                DropdownMenuItem(text = { Text("Créer un profil") }, onClick = { menu = false; profileEdit = Profile(0, "", selected.toList()); selected = emptySet() })
                                DropdownMenuItem(text = { Text("Tout sélectionner") }, onClick = { menu = false; selected = data.alarms.map { it.id }.toSet() })
                            }
                        }
                    },
                )
            } else {
                TopAppBar(
                    title = { Text("Réveil", fontWeight = FontWeight.SemiBold) },
                    actions = {
                        IconButton(onClick = onCalendar) { Icon(Icons.Default.DateRange, "Calendrier") }
                        IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, "Paramètres") }
                    },
                )
            }
        },
        bottomBar = bottomBar,
        floatingActionButton = {
            if (!selecting) ExtendedFloatingActionButton(
                text = { Text("Ajouter") },
                icon = { Icon(Icons.Default.Add, null) },
                onClick = onAdd,
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary,
            )
        },
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp,
                top = pad.calculateTopPadding() + 4.dp, bottom = pad.calculateBottomPadding() + 96.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "next") {
                NextAlarmBanner(next, now, bed) {
                    val id = next?.alarmId
                    val idx = sorted.indexOfFirst { it.id == id }
                    if (idx >= 0) {
                        highlight = id
                        val base = 1 + (if (showUpdate) 1 else 0) + (if (!perms.allGood) 1 else 0) + warnings.size + (if (showHint) 1 else 0)
                        scope.launch { listState.animateScrollToItem(base + idx) }
                    }
                }
            }
            if (showUpdate) item(key = "update") {
                UpdateCard(newVersion.orEmpty(), onLater = { UpdateChecker.later(ctx) }) {
                    if (!UpdateChecker.download(ctx)) Toast.makeText(ctx, "Aucun navigateur pour ouvrir le lien", Toast.LENGTH_LONG).show()
                }
            }
            if (!perms.allGood) item(key = "warn") {
                WarningCard(
                    "Autorisations manquantes : ${perms.missingNames().joinToString(", ")}. Le réveil pourrait être retardé ou ne pas s'afficher.",
                    listOf(
                        "Corriger" to { perms.fixIntent(ctx)?.let { SystemScreens.open(ctx, it) } ?: onSettings() },
                        "Diagnostic" to onDiagnostic,
                    ),
                )
            }
            warnings.forEachIndexed { i, w -> item(key = "bw$i") { WarningCard(w, emptyList()) } }
            if (data.alarms.isEmpty()) item(key = "empty") { EmptyState(onAdd) }
            else if (!selecting) item(key = "hint") {
                Column {
                    Text("ALARMES · ${data.alarms.size}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.accentText)
                    Text("Appui long sur une alarme : sélection multiple, suppression…", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(sorted, key = { it.id }) { a ->
                AlarmCard(
                    a, data, now, selecting = selecting, isSelected = a.id in selected,
                    onClick = { if (selecting) selected = if (a.id in selected) selected - a.id else selected + a.id else onOpen(a.id) },
                    onLongClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); selected = selected + a.id },
                    onToggle = { on -> if (!on && a.mode != ScheduleMode.ONCE) askOff = a else onToggle(a.id, on) },
                    highlighted = highlight == a.id,
                    modifier = Modifier.animateItem(),
                )
            }
            if (showProfilesRow) item(key = "profiles") { Column {
                Text("PROFILS", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.accentText, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
                val enabledIds = data.alarms.filter { it.enabled }.map { it.id }.toSet()
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    data.profiles.forEach { p ->
                        FilterChip(selected = p.alarmIds.toSet() == enabledIds, onClick = { vm.applyProfile(p.id) }, label = { Text(p.name) })
                    }
                    FilterChip(selected = false, onClick = { showProfiles = true }, label = { Text(if (data.profiles.isEmpty()) "Créer un profil…" else "Profils…") })
                }
            } }
        }
    }

    if (showProfiles) ProfilesDialog(
        data, onDismiss = { showProfiles = false },
        onApply = { vm.applyProfile(it); showProfiles = false },
        onEdit = { profileEdit = it; showProfiles = false },
        onDelete = { vm.deleteProfile(it) },
        onNew = {
            profileEdit = Profile(0, "", data.alarms.filter { it.enabled }.map { it.id }); showProfiles = false
        },
    )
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
        confirmButton = { TextButton(onClick = { onBulk(BulkAction.DELETE, selected); selected = emptySet(); confirmDelete = false }) { Text("Supprimer") } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Annuler") } },
    )

    askOff?.let { a ->
        val n = NextOccurrence.nextForAlarm(a, data, now)
        AlertDialog(
            onDismissRequest = { askOff = null },
            title = { Text("Désactiver « ${a.label.ifBlank { Format.minutes(a.minuteOfDay) }} » ?") },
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
            out += "Économiseur de batterie actif : les alarmes sonnent quand même, mais vérifiez que l'application reste « sans restriction »."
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

/** Bandeau compact (volontairement différent d'une carte d'alarme). */
@Composable
private fun NextAlarmBanner(next: NextOccurrence.Upcoming?, now: ZonedDateTime, bed: BedtimePlanner.Bedtime?, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(), shape = SquircleShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Notifications, null, Modifier.padding(end = 12.dp))
            Column(Modifier.weight(1f)) {
                if (next == null) {
                    Text("Aucun réveil programmé", style = MaterialTheme.typography.titleSmall)
                } else {
                    Text("PROCHAIN RÉVEIL", style = MaterialTheme.typography.labelSmall)
                    Text(
                        "${Format.dayLabel(next.at.toLocalDate()).replaceFirstChar { it.uppercase() }} · ${Format.time(next.at)}" +
                            (if (next.label.isNotBlank()) " · ${next.label}" else ""),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        Format.remaining(now, next.at) + (if (bed != null) "  ·  coucher ${Format.time(bed.bedAt)}" else ""),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}

/** Bandeau discret : une version plus récente est publiée. */
@Composable
private fun UpdateCard(version: String, onLater: () -> Unit, onDownload: () -> Unit) {
    Card(
        Modifier.fillMaxWidth(), shape = SquircleShape(24.dp),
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
        Modifier.fillMaxWidth(), shape = SquircleShape(24.dp),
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
private fun ProfilesDialog(
    data: AppData, onDismiss: () -> Unit, onApply: (Int) -> Unit, onEdit: (Profile) -> Unit, onDelete: (Int) -> Unit, onNew: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Profils d'alarmes") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "Un profil est un groupe d'alarmes. L'appliquer active ses alarmes et désactive toutes les autres.",
                    style = MaterialTheme.typography.bodySmall,
                )
                data.profiles.forEach { p ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(p.name, style = MaterialTheme.typography.titleSmall)
                            Text("${p.alarmIds.size} alarme(s)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { onApply(p.id) }) { Text("Appliquer") }
                        TextButton(onClick = { onEdit(p) }) { Text("Modifier") }
                        IconButton(onClick = { onDelete(p.id) }) { Icon(Icons.Default.Delete, "Supprimer le profil") }
                    }
                }
                TextButton(onClick = onNew) { Text("Nouveau profil (à partir des alarmes actives)") }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fermer") } },
    )
}

@Composable
private fun ProfileEditor(initial: Profile, data: AppData, onDismiss: () -> Unit, onSave: (Profile) -> Unit) {
    var name by remember { mutableStateOf(initial.name) }
    var ids by remember { mutableStateOf(initial.alarmIds.toSet()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id == 0) "Nouveau profil" else "Modifier le profil") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
private fun AlarmCard(
    a: Alarm, data: AppData, now: ZonedDateTime, selecting: Boolean, isSelected: Boolean,
    onClick: () -> Unit, onLongClick: () -> Unit, onToggle: (Boolean) -> Unit, highlighted: Boolean, modifier: Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val next = remember(a, data, now) { NextOccurrence.nextForAlarm(a, data, now) }
    val reduce = LocalReduceMotion.current
    var pulse by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        if (pulse) 1.03f else 1f, spring(dampingRatio = 0.45f, stiffness = 600f),
        finishedListener = { pulse = false }, label = "pulse",
    )
    val shownTime = if (a.mode == ScheduleMode.EVEN_ODD) next?.let { Format.time(it) } ?: "--:--" else Format.minutes(a.minuteOfDay)
    val tags = buildList {
        if (a.mode == ScheduleMode.EVEN_ODD) add("semaines paires / impaires")
        if (a.mode == ScheduleMode.WEEKLY && a.everyOtherWeek) add("1 semaine sur 2")
        if (a.skipHolidays) add("fériés exclus")
        when (a.sound) {
            SoundSource.FILE -> add(if (a.clipStartMs > 0 || a.clipEndMs > 0) "extrait musical" else "musique")
            SoundSource.PLAYLIST -> add("playlist")
            else -> Unit
        }
        if (data.exceptions.any { it.alarmId == a.id }) add("exceptions")
    }
    Card(
        modifier = modifier.fillMaxWidth().scale(scale).combinedClickable(onClick = onClick, onLongClick = onLongClick),
        shape = SquircleShape(28.dp),
        border = BorderStroke(if (highlighted) 3.dp else 1.dp, if (highlighted) cs.secondary else cs.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = if (isSelected || highlighted) cs.secondaryContainer else cs.surfaceContainer),
    ) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (selecting) {
                    Checkbox(checked = isSelected, onCheckedChange = null)
                    Spacer(Modifier.width(12.dp))
                }
                Column(Modifier.weight(1f).alpha(if (a.enabled) 1f else 0.5f)) {
                    Text(shownTime, style = MaterialTheme.typography.displayMedium)
                    if (a.label.isNotBlank()) Text(a.label, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (!selecting) Switch(
                    modifier = Modifier.semantics { contentDescription = "Réveil ${a.label.ifBlank { shownTime }}" },
                    checked = a.enabled,
                    onCheckedChange = { if (!reduce) pulse = true; onToggle(it) },
                    colors = SwitchDefaults.colors(checkedTrackColor = cs.secondary),
                )
            }
            Column(Modifier.alpha(if (a.enabled) 1f else 0.5f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ScheduleChips(a)
                if (tags.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    tags.forEach { Tag(it) }
                }
                data.snoozes.firstOrNull { it.alarmId == a.id && it.triggerAtMillis > now.toInstant().toEpochMilli() }?.let { s ->
                    val at = Instant.ofEpochMilli(s.triggerAtMillis).atZone(now.zone)
                    Text(
                        (if (s.count == 0) "Décalé : sonnera " else "Relance : sonnera ") + "${Format.dayLabel(at.toLocalDate())} à ${Format.time(at)}",
                        style = MaterialTheme.typography.labelLarge, color = cs.accentText,
                    )
                }
                if (a.enabled && next != null) Text(
                    "Prochain : ${Format.dayLabel(next.toLocalDate())} à ${Format.time(next)} · dans ${Format.remaining(now, next).removePrefix("Dans ")}",
                    style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant,
                )
                // Interrupteur activé mais rien de programmé : le dire clairement, avec la raison.
                if (a.enabled && next == null) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.Warning, null, Modifier.size(18.dp), tint = cs.error)
                    Text(
                        "Ne sonnera pas : " + NextOccurrence.blockedReason(a, now, data.settings.region, data.exceptionsFor(a)),
                        style = MaterialTheme.typography.labelLarge, color = cs.error,
                    )
                }
            }
        }
    }
}

@Composable
private fun ScheduleChips(a: Alarm) {
    when (a.mode) {
        ScheduleMode.WEEKLY -> DayPills(a.weekDays)
        ScheduleMode.EVEN_ODD -> DayPills((a.evenWeek + a.oddWeek).map { it.day }.toSet())
        else -> Text(scheduleSummary(a), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun DayPills(days: Set<Int>) {
    val cs = MaterialTheme.colorScheme
    Row(
        // Lecteur d'écran : les jours en toutes lettres, pas sept initiales.
        Modifier.clearAndSetSemantics { contentDescription = days.sorted().joinToString(", ") { dayName(it) } },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        listOf("L", "M", "M", "J", "V", "S", "D").forEachIndexed { i, l ->
            val on = (i + 1) in days
            Box(
                Modifier.size(26.dp).clip(CircleShape).background(if (on) cs.secondary else Color.Transparent)
                    .border(1.dp, if (on) cs.secondary else cs.outlineVariant, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Text(l, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (on) cs.onSecondary else cs.onSurfaceVariant) }
        }
    }
}

@Composable
private fun Tag(text: String) {
    Surface(shape = SquircleShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
        Text(text, Modifier.padding(horizontal = 8.dp, vertical = 3.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
