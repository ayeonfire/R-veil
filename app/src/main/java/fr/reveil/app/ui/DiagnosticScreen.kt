@file:OptIn(ExperimentalMaterial3Api::class)

package fr.reveil.app.ui

import fr.reveil.app.ui.theme.accentText
import fr.reveil.app.ui.theme.SquircleShape
import fr.reveil.app.ui.theme.ButtonShape
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.BatteryManager
import android.os.PowerManager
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import fr.reveil.app.alarm.AlarmScheduler
import fr.reveil.app.data.CalendarSync
import fr.reveil.app.domain.Format
import fr.reveil.app.domain.NextOccurrence
import fr.reveil.app.domain.exceptionsFor
import fr.reveil.app.model.AppData
import fr.reveil.app.model.SoundSource
import java.io.File
import java.text.DateFormat
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Date

private data class Check(val title: String, val ok: Boolean, val detail: String, val fixLabel: String? = null, val fix: (() -> Unit)? = null)

private fun buildChecks(ctx: Context, data: AppData, perms: PermissionState, now: ZonedDateTime, reschedule: () -> Unit): List<Check> {
    val out = mutableListOf<Check>()
    fun open(i: Intent) = { SystemScreens.open(ctx, i) }
    out += Check("Notifications", perms.notifications, if (perms.notifications) "Autorisées" else "Refusées : l'écran de réveil ne s'afficherait pas.", "Autoriser", open(SystemScreens.notifications(ctx)))
    out += Check("Alarmes exactes", perms.exactAlarms, if (perms.exactAlarms) "Autorisées" else "Non autorisées : les sonneries pourraient être décalées.", "Autoriser", open(SystemScreens.exactAlarms(ctx)))
    out += Check("Affichage plein écran", perms.fullScreen, if (perms.fullScreen) "Autorisé" else "Refusé : le réveil n'apparaîtra pas sur l'écran verrouillé.", "Autoriser", open(SystemScreens.fullScreen(ctx)))
    out += Check("Batterie sans restriction", perms.batteryUnrestricted, if (perms.batteryUnrestricted) "L'application n'est pas bridée" else "Realme peut retarder ou bloquer les alarmes.", "Régler", open(SystemScreens.battery(ctx)))

    runCatching {
        val am = ctx.getSystemService(AudioManager::class.java)
        val v = am.getStreamVolume(AudioManager.STREAM_ALARM)
        val max = am.getStreamMaxVolume(AudioManager.STREAM_ALARM)
        out += Check("Volume « Alarme » du téléphone", v > 0, "$v / $max" + if (v == 0) " : sera relevé à 50 % pendant la sonnerie" else "")
    }
    runCatching {
        val bm = ctx.getSystemService(BatteryManager::class.java)
        val level = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        val saver = ctx.getSystemService(PowerManager::class.java).isPowerSaveMode
        out += Check("Batterie", level > 15 || bm.isCharging, "$level %" + (if (bm.isCharging) " (en charge)" else "") + (if (saver) " · économiseur actif" else ""))
    }

    // Alarmes réellement enregistrées dans le système
    val enabled = data.alarms.filter { it.enabled }
    if (enabled.isEmpty()) out += Check("Alarmes programmées", true, "Aucune alarme active.")
    enabled.forEach { a ->
        val next = NextOccurrence.nextForAlarm(a, data, now)
        val name = a.label.ifBlank { Format.minutes(a.minuteOfDay) }
        if (next == null) {
            out += Check("Alarme « $name »", false, "Activée mais ne sonnera pas : " + NextOccurrence.blockedReason(a, now, data.settings.region, data.exceptionsFor(a)))
        } else {
            val reg = AlarmScheduler.isRegistered(ctx, a.id)
            val bk = AlarmScheduler.isBackupRegistered(ctx, a.id)
            out += Check(
                "Alarme « $name »", reg,
                "Prochaine : ${Format.dayLabel(next.toLocalDate())} à ${Format.time(next)}\n" +
                    (if (reg) "Enregistrée dans le système ✔" else "NON enregistrée dans le système ✘") +
                    (if (bk) " · secours ✔" else " · secours ✘"),
                if (!reg) "Reprogrammer" else null, if (!reg) reschedule else null,
            )
        }
        if (a.sound == SoundSource.FILE && (a.soundUri == null || !File(a.soundUri).exists())) {
            out += Check("Son de « $name »", false, "Fichier audio introuvable : la sonnerie du téléphone sera utilisée.")
        }
    }

    // Cohérence avec la prochaine alarme que le système affiche
    val ours = NextOccurrence.nextOverall(data, now)
    val sys = AlarmScheduler.systemNextAlarmMillis(ctx)
    if (ours != null) {
        val ourMs = ours.at.toInstant().toEpochMilli()
        val fmt = { ms: Long -> Format.dayLabel(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate()) + " à " + Format.time(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())) }
        out += when {
            sys == null -> Check("Prochaine alarme côté système", false, "Le système n'a aucune alarme enregistrée alors qu'une est prévue ${fmt(ourMs)}.", "Reprogrammer", reschedule)
            kotlin.math.abs(sys - ourMs) < 2_000 -> Check("Prochaine alarme côté système", true, "Identique à celle de l'application : ${fmt(sys)}")
            sys < ourMs -> Check("Prochaine alarme côté système", true, "Une autre alarme du téléphone sonnera avant : ${fmt(sys)}")
            else -> Check("Prochaine alarme côté système", false, "Décalage : le système annonce ${fmt(sys)} au lieu de ${fmt(ourMs)}.", "Reprogrammer", reschedule)
        }
    }
    if (data.settings.calendarSyncEnabled && !CalendarSync.hasPermission(ctx)) {
        out += Check("Agenda", false, "Synchronisation activée mais lecture de l'agenda refusée.")
    }
    return out
}

@Composable
fun DiagnosticScreen(data: AppData, vm: MainViewModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val resume = rememberOnResumeCounter()
    var tick by remember { mutableIntStateOf(0) }
    val now = remember(resume, tick, data) { ZonedDateTime.now() }
    val perms = remember(resume, tick) { ctx.permissionState() }
    val checks = remember(resume, tick, data) { buildChecks(ctx, data, perms, now, reschedule = { vm.rescheduleNow(); tick++ }) }
    val problems = checks.count { !it.ok }
    var message by remember { mutableStateOf<String?>(null) }

    Scaffold(topBar = {
        TopAppBar(
            colors = pageBarColors(),
            title = { Text("Diagnostic") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour") } },
        )
    }) { pad ->
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, pad.calculateTopPadding() + 4.dp, 16.dp, pad.calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Card(
                    Modifier.fillMaxWidth(), shape = SquircleShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = if (problems == 0) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.tertiaryContainer),
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (problems == 0) Icons.Default.CheckCircle else Icons.Default.Warning, null)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            if (problems == 0) "Tout est en ordre : vos alarmes sont programmées."
                            else "$problems point(s) à corriger pour que le réveil soit fiable.",
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                }
            }
            item {
                Text("Tester en un geste", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.accentText)
                Text(
                    "Le test emprunte exactement le chemin d'une vraie alarme (programmation système, service, écran de réveil). " +
                        "Verrouillez le téléphone après avoir touché le bouton.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AccentButton(onClick = { vm.scheduleTestIn(10); message = "Un réveil de test sonnera dans 10 secondes." }) { Text("Sonner dans 10 s") }
                    OutlinedButton(shape = ButtonShape, onClick = { vm.scheduleTestIn(60); message = "Un réveil de test sonnera dans 1 minute." }) { Text("Dans 1 min") }
                }
                Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(shape = ButtonShape, onClick = { vm.rescheduleNow(); tick++; message = "Toutes les alarmes ont été reprogrammées." }) { Text("Reprogrammer tout") }
                    TextButton(onClick = { tick++ }) { Text("Actualiser") }
                }
            }
            item { Text("Vérifications", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.accentText) }
            checks.forEach { c ->
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        Icon(
                            if (c.ok) Icons.Default.CheckCircle else Icons.Default.Warning, null,
                            tint = if (c.ok) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(c.title, fontWeight = FontWeight.SemiBold)
                            Text(c.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (!c.ok && c.fix != null) TextButton(onClick = { c.fix.invoke() }) { Text(c.fixLabel ?: "Corriger") }
                    }
                }
            }
            item { Text("Derniers événements", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.accentText) }
            if (data.log.isEmpty()) item { Text("Aucun événement enregistré.", style = MaterialTheme.typography.bodySmall) }
            data.log.take(8).forEach { e ->
                item {
                    Text(
                        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.MEDIUM).format(Date(e.at)) + "\n" + e.text,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
    message?.let { m ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { message = null },
            confirmButton = { TextButton(onClick = { message = null }) { Text("OK") } },
            text = { Text(m) },
        )
    }
}
