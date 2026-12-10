@file:OptIn(ExperimentalMaterial3Api::class)

package fr.reveil.app.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import fr.reveil.app.alarm.NextAlarmDisplay
import fr.reveil.app.domain.BedtimePlanner
import fr.reveil.app.domain.Format
import fr.reveil.app.domain.NextOccurrence
import fr.reveil.app.model.Alarm
import fr.reveil.app.model.AppData
import fr.reveil.app.model.ScheduleMode
import fr.reveil.app.model.SoundSource
import fr.reveil.app.ui.theme.LocalReduceMotion
import kotlinx.coroutines.delay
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
    bottomBar: @Composable () -> Unit,
) {
    NotificationPermissionRequest()
    val ctx = LocalContext.current
    val resume = rememberOnResumeCounter()
    var now by remember { mutableStateOf(ZonedDateTime.now()) }
    LaunchedEffect(resume) { while (true) { now = ZonedDateTime.now(); delay(20_000) } }
    val perms = remember(resume) { ctx.permissionState() }
    val next = remember(data, now) { NextOccurrence.nextOverall(data, now) }
    val bed = remember(data, now) { BedtimePlanner.next(data, now) }
    val warnings = remember(resume, next) { ctx.batteryWarnings(next, now) }
    var askOff by remember { mutableStateOf<Alarm?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Réveil", fontWeight = FontWeight.SemiBold) },
                actions = {
                    IconButton(onClick = onCalendar) { Icon(Icons.Default.DateRange, "Calendrier") }
                    IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, "Paramètres") }
                },
            )
        },
        bottomBar = bottomBar,
        floatingActionButton = {
            ExtendedFloatingActionButton(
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
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp,
                top = pad.calculateTopPadding() + 4.dp, bottom = pad.calculateBottomPadding() + 96.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "next") { NextAlarmBanner(next, now, bed) }
            if (!perms.allGood) item(key = "warn") { WarningCard("Des autorisations manquent : le réveil pourrait ne pas s'afficher ou être retardé.", "Corriger", onSettings) }
            warnings.forEachIndexed { i, w -> item(key = "bw$i") { WarningCard(w, null, {}) } }
            if (data.alarms.isEmpty()) item(key = "empty") {
                Text(
                    "Aucune alarme pour l'instant.\nTouchez « Ajouter » pour créer votre premier réveil.",
                    Modifier.fillMaxWidth().padding(32.dp), textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(data.alarms.sortedWith(compareBy({ !it.enabled }, { it.minuteOfDay })), key = { it.id }) { a ->
                AlarmCard(
                    a, data, now, onClick = { onOpen(a.id) },
                    onToggle = { on -> if (!on && a.mode != ScheduleMode.ONCE) askOff = a else onToggle(a.id, on) },
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }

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
private fun NextAlarmBanner(next: NextOccurrence.Upcoming?, now: ZonedDateTime, bed: BedtimePlanner.Bedtime?) {
    Surface(
        Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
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

@Composable
private fun WarningCard(text: String, action: String?, onFix: () -> Unit) {
    Card(
        Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Warning, null)
            Spacer(Modifier.width(12.dp))
            Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            if (action != null) TextButton(onClick = onFix) { Text(action) }
        }
    }
}

@Composable
private fun AlarmCard(
    a: Alarm, data: AppData, now: ZonedDateTime, onClick: () -> Unit, onToggle: (Boolean) -> Unit, modifier: Modifier,
) {
    val next = remember(a, data, now) { NextOccurrence.nextForAlarm(a, data, now) }
    val reduce = LocalReduceMotion.current
    var pulse by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        if (pulse) 1.03f else 1f, spring(dampingRatio = 0.45f, stiffness = 600f),
        finishedListener = { pulse = false }, label = "pulse",
    )
    val shownTime = if (a.mode == ScheduleMode.EVEN_ODD) next?.let { Format.time(it) } ?: "--:--" else Format.minutes(a.minuteOfDay)
    val badges = buildList {
        if (a.mode == ScheduleMode.EVEN_ODD) add("pair/impair")
        if (a.skipHolidays) add("fériés exclus")
        if (a.sound == SoundSource.FILE) add(if (a.clipStartMs > 0 || a.clipEndMs > 0) "extrait musical" else "musique")
        if (data.exceptions.any { it.alarmId == a.id }) add("exceptions")
    }
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().scale(scale),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).alpha(if (a.enabled) 1f else 0.5f)) {
                Text(shownTime, style = MaterialTheme.typography.displayMedium)
                if (a.label.isNotBlank()) Text(a.label, style = MaterialTheme.typography.titleMedium)
                Text(scheduleSummary(a), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (badges.isNotEmpty()) Text(badges.joinToString(" · "), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                if (a.enabled) Text(
                    next?.let { "Prochain : ${Format.dayLabel(it.toLocalDate())} à ${Format.time(it)}" } ?: "Aucun déclenchement à venir",
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = a.enabled,
                onCheckedChange = { if (!reduce) pulse = true; onToggle(it) },
                colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.secondary),
            )
        }
    }
}
