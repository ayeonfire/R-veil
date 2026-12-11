@file:OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package fr.reveil.app.ui

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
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
import fr.reveil.app.domain.Format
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
fun SettingsScreen(data: AppData, vm: MainViewModel, onBack: () -> Unit, onDiagnostic: () -> Unit) {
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
                AccentPicker(
                    s.accentHex, s.savedColors,
                    onPick = { hex -> vm.updateSettings { it.copy(accentHex = hex) } },
                    onSave = { hex -> vm.updateSettings { it.copy(savedColors = (it.savedColors + hex).distinct().take(12), accentHex = hex) } },
                    onDeleteSaved = { hex -> vm.updateSettings { it.copy(savedColors = it.savedColors - hex, accentHex = "") } },
                )
                RingThemePicker(s.ringTheme, fr.reveil.app.ui.theme.parseAccent(s.accentHex)) { r -> vm.updateSettings { it.copy(ringTheme = r) } }
            }
            Group("Jours fériés") {
                ChipRow(HolidayRegion.entries, s.region, { it.label }) { r -> vm.updateSettings { it.copy(region = r) } }
                Text("Calculés localement, sans Internet (Pâques et fêtes mobiles incluses).", style = MaterialTheme.typography.bodySmall)
            }
            Group("Sonnerie") {
                LabeledSlider("Arrêt automatique après (0 = jamais)", s.autoStopMinutes, 0..30, " min") { m -> vm.updateSettings { it.copy(autoStopMinutes = m) } }
                ToggleRow("Notification « prochain réveil » (≤ 24 h)", s.showNextAlarm24h,
                    subtitle = "Visible aussi écran verrouillé, avec compte à rebours système") { v -> vm.updateSettings { it.copy(showNextAlarm24h = v) } }
                LabeledSlider("Bouton « Ignorer » si le réveil est dans moins de (0 = jamais)", s.skipWindowMinutes, 0..60, " min") { m -> vm.updateSettings { it.copy(skipWindowMinutes = m) } }
                Text("« Ignorer » saute uniquement cette sonnerie (ou cette relance) ; l'alarme reprend à sa prochaine occurrence.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            BedtimeGroup(data, vm)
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
            BackupGroup(vm) { message = it }
            Group("Sauvegarde manuelle") {
                OutlinedButton(onClick = { exporter.launch("horloge-config.json") }) { Text("Exporter la configuration (Drive, stockage…)") }
                OutlinedButton(onClick = {
                    runCatching {
                        val f = java.io.File(ctx.cacheDir, "backup").apply { mkdirs() }.resolve("horloge-sauvegarde.json")
                        f.writeText(vm.exportJsonText())
                        val uri = androidx.core.content.FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
                        val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("application/json")
                            .putExtra(android.content.Intent.EXTRA_STREAM, uri)
                            .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        ctx.startActivity(android.content.Intent.createChooser(send, "Envoyer la sauvegarde vers…"))
                    }.onFailure { message = "Partage impossible : ${it.message}" }
                }) { Text("Envoyer la sauvegarde vers… (OneDrive, e-mail…)") }
                OutlinedButton(onClick = { importer.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }) { Text("Importer une configuration") }
                Text("« Envoyer vers… » ouvre la liste de partage Android : choisissez OneDrive (ou tout autre service installé). L'export contient alarmes, congés, exceptions et réglages, aucun secret. Les fichiers audio ne sont pas inclus : à re-sélectionner après import.",
                    style = MaterialTheme.typography.bodySmall)
            }
            Group("Diagnostic et nouveautés") {
                Button(onClick = onDiagnostic) { Text("Diagnostic du réveil") }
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
        ToggleRow(
            "Convertir les liens de playlist en liens de lecture", data.settings.musicConvertLink,
            subtitle = "music.youtube.com/playlist?list=ID devient …/watch?list=ID, qui lance la lecture",
        ) { v -> vm.updateSettings { it.copy(musicConvertLink = v) } }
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

@Composable
private fun BedtimeGroup(data: AppData, vm: MainViewModel) {
    val s = data.settings
    var sleep by remember(s.sleepMinutes) { mutableStateOf(s.sleepMinutes / 30f) }
    var lead by remember(s.fallAsleepMinutes) { mutableStateOf(s.fallAsleepMinutes.toFloat()) }
    fun hours(m: Int) = "${m / 60} h" + if (m % 60 > 0) " 30" else ""
    Group("Rappel du coucher") {
        ToggleRow(
            "Me prévenir de l'heure du coucher", s.bedtimeEnabled,
            subtitle = "Notification calculée à partir de votre prochain réveil",
        ) { v -> vm.updateSettings { it.copy(bedtimeEnabled = v) } }
        if (s.bedtimeEnabled) {
            Text("Sommeil souhaité : ${hours((sleep.toInt()) * 30)}", style = MaterialTheme.typography.bodyMedium)
            androidx.compose.material3.Slider(
                value = sleep, onValueChange = { sleep = it }, valueRange = 8f..20f, steps = 11,
                onValueChangeFinished = { vm.updateSettings { it.copy(sleepMinutes = sleep.toInt() * 30) } },
            )
            Text("Temps pour s'endormir : ${lead.toInt()} min", style = MaterialTheme.typography.bodyMedium)
            androidx.compose.material3.Slider(
                value = lead, onValueChange = { lead = it }, valueRange = 0f..60f, steps = 11,
                onValueChangeFinished = { vm.updateSettings { it.copy(fallAsleepMinutes = (lead.toInt() / 5) * 5) } },
            )
            Text(
                "Exemple : réveil à 06:30 → rappel à " + Format.minutes(((6 * 60 + 30 - s.sleepMinutes - s.fallAsleepMinutes) % 1440 + 1440) % 1440) + ".",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun BackupGroup(vm: MainViewModel, onMessage: (String) -> Unit) {
    val ctx = LocalContext.current
    var tick by remember { mutableStateOf(0) }
    val folder = remember(tick) { fr.reveil.app.data.AutoBackup.folder(ctx) }
    val status = remember(tick) { fr.reveil.app.data.AutoBackup.status(ctx) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching { fr.reveil.app.data.AutoBackup.setFolder(ctx, uri) }.onFailure { onMessage("Dossier refusé : ${it.message}") }
            Thread { fr.reveil.app.data.AutoBackup.backupNow(ctx) }.also { it.start(); it.join(4000) }
            tick++
        }
    }
    Group("Sauvegarde automatique") {
        Text(status, style = MaterialTheme.typography.bodyMedium)
        Button(onClick = { picker.launch(null) }) { Text(if (folder == null) "Choisir le dossier de sauvegarde" else "Changer de dossier") }
        if (folder != null) {
            OutlinedButton(onClick = {
                Thread { fr.reveil.app.data.AutoBackup.backupNow(ctx) }.also { it.start(); it.join(4000) }; tick++
            }) { Text("Sauvegarder maintenant") }
            OutlinedButton(onClick = { onMessage(vm.restoreFromBackupFolder()) }) { Text("Restaurer depuis ce dossier") }
            TextButton(onClick = { fr.reveil.app.data.AutoBackup.clear(ctx); tick++ }) { Text("Désactiver") }
        }
        Text(
            "Le fichier est mis à jour 5 secondes après chaque modification, et au moins une fois par jour. " +
                "Choisissez un dossier synchronisé (Drive, OneDrive…) pour le garder si le téléphone est perdu. " +
                "En complément, la sauvegarde Android (Google) restaure automatiquement alarmes et réglages après une réinstallation, " +
                "mais pas les fichiers audio ; ouvrez alors l'application une fois.",
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun AccentPicker(
    current: String, saved: List<String>,
    onPick: (String) -> Unit, onSave: (String) -> Unit, onDeleteSaved: (String) -> Unit,
) {
    val presets = listOf("#4A919E", "#5B6CC0", "#BED3C3", "#EBACA2", "#CE6A6B", "#E39B4D", "#8B6FC9")
    val selected = current.ifBlank { "#4A919E" }
    val hsv0 = remember(current) { FloatArray(3).also { android.graphics.Color.colorToHSV(fr.reveil.app.ui.theme.parseAccent(selected).toArgb(), it) } }
    var h by remember(current) { mutableStateOf(hsv0[0]) }
    var sat by remember(current) { mutableStateOf(hsv0[1]) }
    var v by remember(current) { mutableStateOf(hsv0[2]) }
    val mine = androidx.compose.ui.graphics.Color.hsv(h, sat.coerceIn(0f, 1f), v.coerceIn(0f, 1f))
    val mineHex = "#%06X".format(0xFFFFFF and mine.toArgb())

    Text("Couleur d'accent", style = MaterialTheme.typography.bodyMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        (presets + saved).distinct().forEach { hex ->
            val on = hex.equals(selected, true)
            androidx.compose.foundation.layout.Box(
                Modifier.size(40.dp).clip(androidx.compose.foundation.shape.CircleShape)
                    .background(fr.reveil.app.ui.theme.parseAccent(hex))
                    .border(if (on) 3.dp else 1.dp, if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline, androidx.compose.foundation.shape.CircleShape)
                    .clickable { onPick(if (hex == "#4A919E") "" else hex) },
            )
        }
    }
    if (saved.any { it.equals(selected, true) }) TextButton(onClick = { onDeleteSaved(selected) }) { Text("Supprimer cette couleur enregistrée") }

    Text("Créer une couleur", style = MaterialTheme.typography.bodyMedium)
    androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        androidx.compose.foundation.layout.Box(
            Modifier.size(48.dp).clip(androidx.compose.foundation.shape.CircleShape).background(mine)
                .border(1.dp, MaterialTheme.colorScheme.outline, androidx.compose.foundation.shape.CircleShape),
        )
        Text(mineHex, style = MaterialTheme.typography.titleSmall)
    }
    Text("Teinte", style = MaterialTheme.typography.labelMedium)
    androidx.compose.material3.Slider(value = h, onValueChange = { h = it }, valueRange = 0f..360f)
    Text("Intensité", style = MaterialTheme.typography.labelMedium)
    androidx.compose.material3.Slider(value = sat, onValueChange = { sat = it }, valueRange = 0f..1f)
    Text("Luminosité", style = MaterialTheme.typography.labelMedium)
    androidx.compose.material3.Slider(value = v, onValueChange = { v = it }, valueRange = 0.2f..1f)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { onPick(mineHex) }) { Text("Utiliser") }
        OutlinedButton(onClick = { onSave(mineHex) }) { Text("Enregistrer cette couleur") }
    }
}

/** Fonds de l'écran de réveil : vignettes cliquables + aperçu plein écran. */
@Composable
private fun RingThemePicker(current: fr.reveil.app.model.RingTheme, accent: androidx.compose.ui.graphics.Color, onPick: (fr.reveil.app.model.RingTheme) -> Unit) {
    var preview by remember { mutableStateOf(false) }
    Text("Fond de l'écran de réveil", style = MaterialTheme.typography.bodyMedium)
    androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        fr.reveil.app.model.RingTheme.entries.forEach { t ->
            val on = t == current
            androidx.compose.foundation.layout.Box(
                Modifier.weight(1f).androidx_aspect(0.62f).clip(RoundedCornerShape(16.dp))
                    .border(if (on) 3.dp else 1.dp, if (on) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                    .clickable { onPick(t) },
                contentAlignment = Alignment.Center,
            ) {
                RingBackdrop(t, accent, 0.25f, Modifier.fillMaxSize())
                Text("07:00", color = androidx.compose.ui.graphics.Color.White, fontSize = 16.sp, fontWeight = FontWeight.Light)
                Text(
                    ringThemeLabel(t), Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp),
                    color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.85f), fontSize = 11.sp,
                )
            }
        }
    }
    OutlinedButton(onClick = { preview = true }) { Text("Aperçu plein écran") }
    if (preview) RingPreviewDialog(current, accent, onPick) { preview = false }
}

@Composable
private fun RingPreviewDialog(
    initial: fr.reveil.app.model.RingTheme, accent: androidx.compose.ui.graphics.Color,
    onApply: (fr.reveil.app.model.RingTheme) -> Unit, onClose: () -> Unit,
) {
    var t by remember { mutableStateOf(initial) }
    androidx.compose.ui.window.Dialog(onDismissRequest = onClose, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
            RingBackdrop(t, accent, 0.25f, Modifier.fillMaxSize())
            Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                Text("07:30", color = androidx.compose.ui.graphics.Color.White, fontSize = 110.sp, fontWeight = FontWeight.ExtraLight)
                Text("Lundi 12 janvier", color = androidx.compose.ui.graphics.Color(0xFFBED3C3), fontSize = 20.sp)
                androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                androidx.compose.foundation.layout.Box(
                    Modifier.fillMaxWidth().height(70.dp).clip(RoundedCornerShape(26.dp)).background(androidx.compose.ui.graphics.Color(0xFFCE6A6B)),
                    contentAlignment = Alignment.Center,
                ) { Text("ARRÊTER LE RÉVEIL", color = androidx.compose.ui.graphics.Color.White, fontWeight = FontWeight.Bold) }
                androidx.compose.foundation.layout.Spacer(Modifier.height(16.dp))
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    fr.reveil.app.model.RingTheme.entries.forEach { r ->
                        androidx.compose.material3.FilterChip(selected = r == t, onClick = { t = r }, label = { Text(ringThemeLabel(r)) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onApply(t); onClose() }) { Text("Choisir ce fond") }
                    TextButton(onClick = onClose) { Text("Fermer", color = androidx.compose.ui.graphics.Color.White) }
                }
            }
        }
    }
}

private fun Modifier.androidx_aspect(ratio: Float): Modifier = this.then(Modifier.aspectRatio(ratio))
