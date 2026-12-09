@file:OptIn(ExperimentalMaterial3Api::class)

package fr.reveil.app.ui

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.items
import fr.reveil.app.alarm.MusicLauncher
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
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
import fr.reveil.app.data.CalendarSync
import fr.reveil.app.model.CalendarMode
import kotlinx.coroutines.delay
import androidx.compose.runtime.LaunchedEffect
import java.text.DateFormat
import java.util.Date
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import fr.reveil.app.BuildConfig
import fr.reveil.app.model.AppData
import fr.reveil.app.model.HolidayRegion
import fr.reveil.app.model.ThemeMode

@Composable
fun SettingsScreen(data: AppData, vm: MainViewModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val resume = rememberOnResumeCounter()
    val perms = remember(resume) { ctx.permissionState() }
    var message by remember { mutableStateOf<String?>(null) }
    var showChangelog by remember { mutableStateOf(false) }
    var showLog by remember { mutableStateOf(false) }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) message = vm.exportTo(uri)
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) message = vm.importFrom(uri)
    }
    val s = data.settings

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Paramètres") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour") } },
        )
    }) { pad ->
        Column(
            Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Group("Apparence") {
                ChipRow(ThemeMode.entries, s.theme, { it.label() }) { t -> vm.updateSettings { it.copy(theme = t) } }
            }
            Group("Jours fériés") {
                ChipRow(HolidayRegion.entries, s.region, { it.label }) { r -> vm.updateSettings { it.copy(region = r) } }
                Text("Calculés localement, sans Internet (Pâques et fêtes mobiles incluses).", style = MaterialTheme.typography.bodySmall)
            }
            Group("Sonnerie") {
                LabeledSlider("Arrêt automatique après (0 = jamais)", s.autoStopMinutes, 0..30, " min") { m -> vm.updateSettings { it.copy(autoStopMinutes = m) } }
                ToggleRow("Notification « prochain réveil »", s.showNextAlarmNotification,
                    subtitle = "Discrète, avec compte à rebours géré par le système") { v -> vm.updateSettings { it.copy(showNextAlarmNotification = v) } }
            }
            CalendarGroup(data, vm)
            MusicGroup(data, vm)
            Group("Autorisations") {
                PermRow("Notifications", perms.notifications, "Indispensables à l'affichage du réveil.") { SystemScreens.open(ctx, SystemScreens.notifications(ctx)) }
                if (Build.VERSION.SDK_INT in 31..32) PermRow("Alarmes exactes", perms.exactAlarms, "Pour sonner à la seconde près.") { SystemScreens.open(ctx, SystemScreens.exactAlarms(ctx)) }
                if (Build.VERSION.SDK_INT >= 34) PermRow("Affichage plein écran", perms.fullScreen, "Pour afficher le réveil sur l'écran verrouillé.") { SystemScreens.open(ctx, SystemScreens.fullScreen(ctx)) }
                PermRow("Batterie sans restriction", perms.batteryUnrestricted, "Recommandé, surtout sur Realme.") { SystemScreens.open(ctx, SystemScreens.battery(ctx)) }
                OutlinedButton(onClick = { SystemScreens.open(ctx, SystemScreens.appDetails(ctx)) }) { Text("Ouvrir les réglages de l'application") }
                Text(
                    "Realme (Realme UI) : dans les réglages de l'application, ouvrez « Utilisation de la batterie » puis choisissez " +
                        "« Autoriser l'activité en arrière-plan » / « Sans restriction ». Activez « Démarrage automatique » " +
                        "(Paramètres › Applications › Gestion des applications › Réveil). Autorisez toutes les notifications, " +
                        "y compris sur l'écran de verrouillage. Dans la vue des applications récentes, verrouillez Réveil (icône cadenas). " +
                        "Les intitulés exacts varient selon la version.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Group("Tester") {
                Button(onClick = {
                    vm.scheduleTest()
                    message = "Un réveil de test sonnera dans 1 minute. Verrouillez le téléphone et patientez."
                }) { Text("Faire sonner dans 1 minute") }
            }
            Group("Sauvegarde") {
                OutlinedButton(onClick = { exporter.launch("reveil-config.json") }) { Text("Exporter la configuration") }
                OutlinedButton(onClick = { importer.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }) { Text("Importer une configuration") }
                Text("L'export contient alarmes, exceptions et réglages, aucun secret. Les fichiers audio ne sont pas inclus : à re-sélectionner après import.",
                    style = MaterialTheme.typography.bodySmall)
            }
            Group("Nouveautés et diagnostic") {
                OutlinedButton(onClick = { showChangelog = true }) { Text("Journal des modifications") }
                OutlinedButton(onClick = { showLog = true }) { Text("Journal des sonneries") }
                Text("Le journal des sonneries indique, pour chaque alarme, si elle a sonné, été ignorée (agenda), relancée ou arrêtée : utile si une alarme n'a pas sonné.", style = MaterialTheme.typography.bodySmall)
            }
            Group("À propos") { Text("Réveil ${BuildConfig.VERSION_NAME} · données stockées uniquement sur ce téléphone") }
        }
    }
    if (showChangelog) AlertDialog(
        onDismissRequest = { showChangelog = false },
        title = { Text("Journal des modifications") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Changelog.entries.forEach { e ->
                    Text("Version ${e.version} · ${e.date}", style = MaterialTheme.typography.titleSmall)
                    e.items.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                }
            }
        },
        confirmButton = { TextButton(onClick = { showChangelog = false }) { Text("Fermer") } },
    )
    if (showLog) AlertDialog(
        onDismissRequest = { showLog = false },
        title = { Text("Journal des sonneries") },
        text = {
            val fmt = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.MEDIUM)
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (data.log.isEmpty()) Text("Aucun événement enregistré.")
                data.log.forEach { Text("${fmt.format(Date(it.at))}\n${it.text}", style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = { TextButton(onClick = { showLog = false }) { Text("Fermer") } },
    )
    message?.let { m ->
        AlertDialog(onDismissRequest = { message = null }, confirmButton = { TextButton(onClick = { message = null }) { Text("OK") } }, text = { Text(m) })
    }
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
        }
    }
}

@Composable
private fun PermRow(title: String, ok: Boolean, detail: String, onFix: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (ok) Icons.Default.CheckCircle else Icons.Default.Warning, null,
            tint = if (ok) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!ok) TextButton(onClick = onFix) { Text("Autoriser") }
    }
}

@Composable
private fun CalendarGroup(data: AppData, vm: MainViewModel) {
    val ctx = LocalContext.current
    val s = data.settings
    var granted by remember { mutableStateOf(CalendarSync.hasPermission(ctx)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok
        if (ok) vm.refreshCalendar()
    }
    val calendars = remember(granted, s.calendarSyncEnabled) {
        if (granted && s.calendarSyncEnabled) CalendarSync.listCalendars(ctx) else emptyList()
    }
    var keywords by remember(s.calendarKeywords) { mutableStateOf(s.calendarKeywords) }
    LaunchedEffect(keywords) {
        if (keywords != s.calendarKeywords) {
            delay(800)
            vm.updateSettings { it.copy(calendarKeywords = keywords) }
            vm.refreshCalendar()
        }
    }
    Group("Agenda (Google Agenda)") {
        ToggleRow(
            "Ne pas sonner les jours marqués dans l'agenda", s.calendarSyncEnabled,
            subtitle = "Lit l'agenda synchronisé sur le téléphone, sans Internet au moment du réveil.",
        ) { on ->
            vm.updateSettings { it.copy(calendarSyncEnabled = on) }
            if (on) { if (granted) vm.refreshCalendar() else launcher.launch(android.Manifest.permission.READ_CALENDAR) }
        }
        if (!s.calendarSyncEnabled) return@Group
        if (!granted) {
            Button(onClick = { launcher.launch(android.Manifest.permission.READ_CALENDAR) }) { Text("Autoriser la lecture de l'agenda") }
            return@Group
        }
        Text("Pour chaque agenda : « Mots-clés » = seuls les événements dont le titre contient un mot ci-dessous ; " +
            "« Tous les événements » = chaque événement de cet agenda (ex. un agenda « Absent »).", style = MaterialTheme.typography.bodySmall)
        if (calendars.isEmpty()) Text("Aucun agenda trouvé. Vérifiez que Google Agenda est synchronisé.")
        calendars.forEach { c ->
            Text("${c.name} (${c.account})", style = MaterialTheme.typography.bodyMedium)
            ChipRow(CalendarMode.entries, s.calendarModes[c.id] ?: CalendarMode.IGNORE, { it.label() }) { m ->
                vm.updateSettings { it.copy(calendarModes = it.calendarModes + (c.id to m)) }
                vm.refreshCalendar()
            }
        }
        OutlinedTextField(keywords, { keywords = it }, label = { Text("Mots-clés (séparés par des virgules)") }, modifier = Modifier.fillMaxWidth())
        val synced = if (data.calendarSyncedAt > 0) DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(data.calendarSyncedAt)) else "jamais"
        Text("Dernière lecture : $synced · ${data.calendarSkips.size} jour(s) sans réveil sur 120 jours", style = MaterialTheme.typography.bodySmall)
        data.calendarSkips.take(6).forEach { Text("• ${it.date} — ${it.title}", style = MaterialTheme.typography.bodySmall) }
        OutlinedButton(onClick = { vm.refreshCalendar() }) { Text("Actualiser maintenant") }
    }
}

@Composable
private fun MusicGroup(data: AppData, vm: MainViewModel) {
    val ctx = LocalContext.current
    var picker by remember { mutableStateOf(false) }
    val used = remember(data.settings.musicPackage) { MusicLauncher.pickPackage(ctx) }
    Group("Application musicale") {
        Text(
            if (used == null) "Aucune application YouTube Music détectée."
            else "Utilisée : ${MusicLauncher.labelOf(ctx, used) ?: used}\n$used",
            style = MaterialTheme.typography.bodyMedium,
        )
        Button(onClick = { picker = true }) { Text("Choisir dans la liste des applications") }
        if (data.settings.musicPackage.isNotBlank()) {
            OutlinedButton(onClick = { vm.updateSettings { it.copy(musicPackage = "") } }) { Text("Revenir à la détection automatique") }
        }
        Text(
            "La liste contient les noms de package réels des applications installées sur ce téléphone : c'est la façon fiable de trouver le bon. " +
                "Dans les réglages Android de l'application, activez aussi « Ouvrir par défaut » pour les liens music.youtube.com.",
            style = MaterialTheme.typography.bodySmall,
        )
    }
    if (picker) AppPickerDialog(onDismiss = { picker = false }) { pkg -> vm.updateSettings { it.copy(musicPackage = pkg) }; picker = false }
}

@Composable
private fun AppPickerDialog(onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val ctx = LocalContext.current
    val apps = remember { MusicLauncher.installedApps(ctx) }
    var q by remember { mutableStateOf("") }
    val hint = listOf("music", "musique", "revanced", "youtube")
    val list = remember(q, apps) {
        val f = apps.filter { q.isBlank() || it.label.contains(q, true) || it.pkg.contains(q, true) }
        f.sortedBy { a -> if (hint.any { a.label.contains(it, true) || a.pkg.contains(it, true) }) 0 else 1 }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choisir l'application") },
        text = {
            Column {
                OutlinedTextField(q, { q = it }, label = { Text("Rechercher (ex. music, revanced)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                androidx.compose.foundation.lazy.LazyColumn(Modifier.height(340.dp)) {
                    items(list.size) { i ->
                        val a = list[i]
                        Column(Modifier.fillMaxWidth().clickable { onPick(a.pkg) }.padding(vertical = 8.dp)) {
                            Text(a.label, style = MaterialTheme.typography.bodyLarge)
                            Text(a.pkg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}
