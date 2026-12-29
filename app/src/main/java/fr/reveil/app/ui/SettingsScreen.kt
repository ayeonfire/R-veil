@file:OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package fr.reveil.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.reveil.app.domain.NextOccurrence
import fr.reveil.app.domain.exceptionsFor
import fr.reveil.app.model.Ambiance
import fr.reveil.app.model.Profile
import fr.reveil.app.ui.theme.Pink
import fr.reveil.app.ui.theme.Turquoise
import fr.reveil.app.ui.theme.shapeTint
import fr.reveil.app.ui.theme.skyColors
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import fr.reveil.app.data.UpdateChecker
import fr.reveil.app.domain.SleepStats
import fr.reveil.app.ui.theme.SquircleShape
import fr.reveil.app.ui.theme.ButtonShape
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.height
import fr.reveil.app.alarm.MusicLauncher
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import fr.reveil.app.model.ThemeMode

/** Pages des paramètres (le nom sert de route). */
object SettingsPage {
    const val HUB = "settings"
    const val RELIABILITY = "settings/fiabilite"
    const val SOUNDS = "settings/sons"
    const val LOOK = "settings/apparence"
    const val SLEEP = "settings/sommeil"
    const val BACKUP = "settings/sauvegarde"
    const val ABOUT = "settings/version"
}

/** Sommaire : l'état du réveil d'abord, puis une ligne par sujet. */
@Composable
fun SettingsScreen(data: AppData, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val ctx = LocalContext.current
    val resume = rememberOnResumeCounter()
    val perms = remember(resume) { ctx.permissionState() }
    val backup = remember(resume) { fr.reveil.app.data.AutoBackup.isOn(ctx) }
    val newVersion by UpdateChecker.available.collectAsStateWithLifecycle()
    val s = data.settings
    SubPage("Paramètres", onBack) {
        val cs = MaterialTheme.colorScheme
        Card(
            onClick = { onOpen(SettingsPage.RELIABILITY) }, modifier = Modifier.fillMaxWidth(), shape = SquircleShape(28.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (perms.allGood) cs.secondaryContainer else cs.tertiaryContainer,
                contentColor = if (perms.allGood) cs.onSecondaryContainer else cs.onTertiaryContainer,
            ),
        ) {
            Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Icon(if (perms.allGood) Icons.Default.CheckCircle else Icons.Default.Warning, null)
                Column(Modifier.weight(1f)) {
                    Text(if (perms.allGood) "Autorisations en règle" else "Autorisations à corriger", style = MaterialTheme.typography.titleMedium)
                    Text(if (perms.allGood) "Le téléphone laisse Horloge sonner" else "Manque : ${perms.missingNames().joinToString(", ")}", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        Block {
            LinkRow("Fiabilité", "Autorisations, secours, tests, journal", divider = false) { onOpen(SettingsPage.RELIABILITY) }
            LinkRow("Jours sans réveil", "Fériés, congés, agenda, exceptions") { onOpen("noring") }
            LinkRow("Ma journée", if (s.showDayOnHome) "Agenda affiché sur l'accueil" else "Agenda masqué de l'accueil") { onOpen("day") }
            LinkRow("Sons et nouveaux réveils", "Modèle de réveil, YouTube Music") { onOpen(SettingsPage.SOUNDS) }
            LinkRow("Apparence", "Ambiance ${s.ambiance.label()}, couleurs, écran du réveil") { onOpen(SettingsPage.LOOK) }
            LinkRow("Sommeil et profils", "Vérification du soir, coucher, lever de soleil, profils") { onOpen(SettingsPage.SLEEP) }
            LinkRow("Sauvegarde", if (backup) "Automatique, activée" else "Automatique désactivée") { onOpen(SettingsPage.BACKUP) }
            LinkRow("Version ${BuildConfig.VERSION_NAME}", newVersion?.let { "Version $it disponible" } ?: "Nouveautés et mises à jour") { onOpen(SettingsPage.ABOUT) }
        }
    }
}

@Composable
fun SettingsSubScreen(page: String, data: AppData, vm: MainViewModel, onBack: () -> Unit, onDiagnostic: () -> Unit) {
    var message by remember { mutableStateOf<String?>(null) }
    when (page) {
        SettingsPage.RELIABILITY -> ReliabilityPage(data, vm, onBack, onDiagnostic) { message = it }
        SettingsPage.SOUNDS -> SubPage("Sons et nouveaux réveils", onBack) { TemplateGroup(data, vm); MusicGroup(data, vm) }
        SettingsPage.LOOK -> LookPage(data, vm, onBack)
        SettingsPage.SLEEP -> SubPage("Sommeil et profils", onBack) {
            EveningGroup(data, vm)
            BedtimeGroup(data, vm)
            SunriseGroup(data, vm)
            ProfilesGroup(data, vm)
            StatsGroup(data)
        }
        SettingsPage.BACKUP -> SubPage("Sauvegarde", onBack) { BackupGroup(vm) { message = it }; ManualBackupGroup(vm) { message = it } }
        SettingsPage.ABOUT -> AboutPage(data, vm, onBack) { message = it }
    }
    message?.let { m ->
        AlertDialog(onDismissRequest = { message = null }, confirmButton = { TextButton(onClick = { message = null }) { Text("OK") } }, text = { Text(m) })
    }
}

@Composable
private fun ReliabilityPage(data: AppData, vm: MainViewModel, onBack: () -> Unit, onDiagnostic: () -> Unit, onMessage: (String) -> Unit) {
    val ctx = LocalContext.current
    val resume = rememberOnResumeCounter()
    val perms = remember(resume) { ctx.permissionState() }
    var showLog by remember { mutableStateOf(false) }
    val s = data.settings
    SubPage("Fiabilité", onBack) {
        val now = remember(resume, data) { java.time.ZonedDateTime.now() }
        val blocked = remember(data, now) { data.alarms.filter { it.enabled && NextOccurrence.nextForAlarm(it, data, now) == null } }
        if (blocked.isNotEmpty()) Group("Réveils activés qui ne sonneront pas") {
            blocked.forEach { a ->
                Text(
                    "${a.label.ifBlank { Format.minutes(a.minuteOfDay) }} : " + NextOccurrence.blockedReason(a, now, s.region, data.exceptionsFor(a)),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
        Group("Autorisations du téléphone") {
            PermRow("Notifications", perms.notifications, "Indispensables à l'affichage du réveil.") { SystemScreens.open(ctx, SystemScreens.notifications(ctx)) }
            if (Build.VERSION.SDK_INT in 31..32) PermRow("Alarmes exactes", perms.exactAlarms, "Pour sonner à la seconde près.") { SystemScreens.open(ctx, SystemScreens.exactAlarms(ctx)) }
            if (Build.VERSION.SDK_INT >= 34) PermRow("Affichage plein écran", perms.fullScreen, "Pour afficher le réveil sur l'écran verrouillé.") { SystemScreens.open(ctx, SystemScreens.fullScreen(ctx)) }
            PermRow("Batterie sans restriction", perms.batteryUnrestricted, "Recommandé, surtout sur Realme.") { SystemScreens.open(ctx, SystemScreens.battery(ctx)) }
            OutlinedButton(shape = ButtonShape, onClick = { SystemScreens.open(ctx, SystemScreens.appDetails(ctx)) }) { Text("Ouvrir les réglages de l'application") }
            Text(
                "Realme (Realme UI) : dans les réglages de l'application, ouvrez « Utilisation de la batterie » puis choisissez " +
                    "« Autoriser l'activité en arrière-plan » / « Sans restriction ». Activez « Démarrage automatique » " +
                    "(Paramètres › Applications › Gestion des applications › Réveil). Autorisez toutes les notifications, " +
                    "y compris sur l'écran de verrouillage. Dans la vue des applications récentes, verrouillez Réveil (icône cadenas). " +
                    "Les intitulés exacts varient selon la version.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Group("Si vous ne réagissez pas") {
            LabeledSlider("Alarme de secours après (0 = jamais)", s.escalateMinutes, 0..15, " min") { m -> vm.updateSettings { it.copy(escalateMinutes = m) } }
            Text("Sans arrêt ni relance après ce délai : volume Alarme au maximum, sonnerie du téléphone (la playlist est coupée) et vibration forte.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LabeledSlider("Arrêt automatique après (0 = jamais)", s.autoStopMinutes, 0..30, " min") { m -> vm.updateSettings { it.copy(autoStopMinutes = m) } }
        }
        Group("Avant le réveil") {
            ToggleRow("Notification « prochain réveil » (≤ 24 h)", s.showNextAlarm24h,
                subtitle = "Visible aussi écran verrouillé, avec compte à rebours système") { v -> vm.updateSettings { it.copy(showNextAlarm24h = v) } }
            Text("Dépliez-la pour ignorer, décaler de 15 min ou modifier le réveil. « Ignorer » et « + 15 min » ne touchent que cette sonnerie.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Group("Vérifier") {
            AccentButton(modifier = Modifier.fillMaxWidth(), onClick = { vm.scheduleTestIn(60); onMessage("Un réveil de test sonnera dans 1 minute. Verrouillez le téléphone et patientez.") }) { Text("Tester : sonner dans 1 minute") }
            LinkRow("Diagnostic complet", "Alarmes enregistrées dans le système, volume, batterie", onClick = onDiagnostic)
            LinkRow("Journal des sonneries", "A sonné, ignorée, relancée ou arrêtée") { showLog = true }
        }
    }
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
}

@Composable
private fun LookPage(data: AppData, vm: MainViewModel, onBack: () -> Unit) {
    val s = data.settings
    SubPage("Apparence", onBack) {
        Group("Ambiance") {
            Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Ambiance.entries.forEach { a -> AmbianceTile(a, a == s.ambiance, Modifier.weight(1f)) { vm.updateSettings { it.copy(ambiance = a) } } }
            }
            Text(
                when (s.ambiance) {
                    Ambiance.EPUREE -> "Presque aucun cadre : l'heure prend toute la place."
                    Ambiance.AUBE -> "Le fond passe de la nuit à l'aube, au jour ou au soir selon l'heure du prochain réveil."
                    Ambiance.CLASSIQUE -> "Des cartes et un bandeau coloré, dans l'esprit de la version précédente."
                },
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Group("Couleurs") {
            if (s.ambiance == Ambiance.AUBE) Text("L'ambiance Aube choisit elle-même le thème et le fond.", style = MaterialTheme.typography.bodyMedium)
            else if (s.bgHex.isNotBlank()) Text("Le thème clair ou sombre suit la couleur de fond choisie plus bas.", style = MaterialTheme.typography.bodyMedium)
            else {
                ChipRow(ThemeMode.entries, s.theme, { it.label() }) { t -> vm.updateSettings { it.copy(theme = t) } }
            }
            ColorPickerBlock(
                "Couleur d'accent", s.accentHex, ACCENT_PRESETS, s.savedColors, defaultHex = "#4A919E",
                onPick = { hex -> vm.updateSettings { it.copy(accentHex = hex) } },
                onSave = { hex -> vm.updateSettings { it.copy(savedColors = (it.savedColors + hex).distinct().take(12), accentHex = hex) } },
                onDeleteSaved = { hex -> vm.updateSettings { it.copy(savedColors = it.savedColors - hex, accentHex = if (it.accentHex.equals(hex, true)) "" else it.accentHex) } },
            )
            if (s.ambiance != Ambiance.AUBE) {
                ColorPickerBlock(
                    "Couleur du fond de l'application", s.bgHex, BG_PRESETS, s.savedColors, defaultHex = "#F6F7F9",
                    onPick = { hex -> vm.updateSettings { it.copy(bgHex = hex) } },
                    onSave = { hex -> vm.updateSettings { it.copy(savedColors = (it.savedColors + hex).distinct().take(12), bgHex = hex) } },
                    onDeleteSaved = { hex -> vm.updateSettings { it.copy(savedColors = it.savedColors - hex, bgHex = if (it.bgHex.equals(hex, true)) "" else it.bgHex) } },
                )
            }
        }
        Group("Écran du réveil") { RingThemePicker(s, vm) }
    }
}

@Composable
private fun AmbianceTile(a: Ambiance, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val dawn = a == Ambiance.AUBE
    val ink = if (dawn) Color.White else Color(0xFF151B2E)
    val bg = if (dawn) Brush.verticalGradient(skyColors(390)) else SolidColor(if (a == Ambiance.EPUREE) Color.White else Color(0xFFE4EAEE))
    Column(modifier.selectable(on, role = Role.RadioButton, onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            Modifier.fillMaxWidth().height(130.dp).clip(SquircleShape(20.dp)).background(bg)
                .border(if (on) 3.dp else 1.dp, if (on) cs.shapeTint(cs.secondary) else cs.outline, SquircleShape(20.dp)).padding(10.dp).clearAndSetSemantics { },
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                Modifier.fillMaxWidth().clip(SquircleShape(10.dp)).background(if (a == Ambiance.CLASSIQUE) Color(0xFFD7EAEC) else Color.Transparent).padding(4.dp),
            ) {
                val size = with(LocalDensity.current) { 26.dp.toSp() }
                Text("06:30", color = ink, fontSize = size, lineHeight = size, fontWeight = FontWeight.Light, maxLines = 1, softWrap = false)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                repeat(2) { Box(Modifier.weight(1f).height(20.dp).clip(SquircleShape(7.dp)).background(if (dawn) Pink else Turquoise)) }
            }
        }
        Text(a.label(), Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.bodyMedium, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
private fun TemplateGroup(data: AppData, vm: MainViewModel) = Group("Nouveaux réveils") {
    val t = data.settings.alarmTemplate
    Text(
        if (t == null) "Réglages d'origine. Pour changer, ouvrez une alarme et touchez « Utiliser ces réglages pour les nouvelles alarmes »."
        else "Les nouvelles alarmes reprennent les réglages d'un modèle : ${Format.minutes(t.minuteOfDay)}, ${t.soundName ?: "sonnerie du téléphone"}, " +
            "volume ${t.volumeStart} → ${t.volumeEnd} %, relance ${if (t.snoozeEnabled) "${t.snoozeMinutes} min" else "désactivée"}.",
        style = MaterialTheme.typography.bodyMedium,
    )
    if (t != null) OutlinedButton(shape = ButtonShape, onClick = { vm.setAlarmTemplate(null) }) { Text("Revenir aux réglages d'origine") }
}

@Composable
private fun SunriseGroup(data: AppData, vm: MainViewModel) = Group("Lever de soleil") {
    LabeledSlider("Avant le réveil (0 = désactivé)", data.settings.sunriseMinutes, 0..30, " min") { m -> vm.updateSettings { it.copy(sunriseMinutes = m) } }
    Text("L'écran s'allume au plus faible puis s'éclaircit en couleurs chaudes jusqu'à l'heure du réveil, sans son. Touchez-le pour le fermer.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Profils : appliquer coupe tous les autres réveils, donc jamais sans confirmation. */
@Composable
private fun ProfilesGroup(data: AppData, vm: MainViewModel) {
    var edit by remember { mutableStateOf<Profile?>(null) }
    var apply by remember { mutableStateOf<Profile?>(null) }
    var delete by remember { mutableStateOf<Profile?>(null) }
    val enabled = data.alarms.filter { it.enabled }.map { it.id }.toSet()
    Group("Profils de réveils") {
        Text("Un profil est un groupe de réveils. L'appliquer active ses réveils et désactive tous les autres.", style = MaterialTheme.typography.bodyMedium)
        data.profiles.forEach { p ->
            Column {
                Text(p.name + if (p.alarmIds.toSet() == enabled) " (en cours)" else "", style = MaterialTheme.typography.titleMedium)
                Text("${p.alarmIds.size} réveil(s)", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { apply = p }) { Text("Appliquer") }
                    TextButton(onClick = { edit = p }) { Text("Modifier") }
                    TextButton(onClick = { delete = p }) { Text("Supprimer", color = MaterialTheme.colorScheme.error) }
                }
            }
        }
        OutlinedButton(shape = ButtonShape, enabled = data.alarms.isNotEmpty(), onClick = { edit = Profile(0, "", enabled.toList()) }) { Text("Nouveau profil") }
    }
    edit?.let { p ->
        ProfileEditor(p, data, onDismiss = { edit = null }) { saved ->
            vm.saveProfile(if (saved.id == 0) saved.copy(id = vm.newProfileId()) else saved)
            edit = null
        }
    }
    apply?.let { p ->
        fun names(l: List<fr.reveil.app.model.Alarm>) = l.joinToString(", ") { it.label.ifBlank { Format.minutes(it.minuteOfDay) } }.ifEmpty { "aucun" }
        val off = data.alarms.filter { it.enabled && it.id !in p.alarmIds }
        val on = data.alarms.filter { !it.enabled && it.id in p.alarmIds }
        ConfirmDialog(
            "Appliquer « ${p.name} » ?", "Seront activés : ${names(on)}.\nSeront désactivés : ${names(off)}.", "Appliquer", onDismiss = { apply = null },
        ) { vm.applyProfile(p.id) }
    }
    delete?.let { p ->
        ConfirmDialog("Supprimer le profil « ${p.name} » ?", "Ses réveils ne sont pas supprimés.", "Supprimer", onDismiss = { delete = null }) { vm.deleteProfile(p.id) }
    }
}

@Composable
private fun ManualBackupGroup(vm: MainViewModel, onMessage: (String) -> Unit) {
    val ctx = LocalContext.current
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) onMessage(vm.exportTo(uri))
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onMessage(vm.importFrom(uri))
    }
    Group("Sauvegarde manuelle") {
        OutlinedButton(shape = ButtonShape, onClick = { exporter.launch("horloge-config.json") }) { Text("Exporter la configuration (Drive, stockage…)") }
        OutlinedButton(shape = ButtonShape, onClick = {
            runCatching {
                val f = java.io.File(ctx.cacheDir, "backup").apply { mkdirs() }.resolve("horloge-sauvegarde.json")
                f.writeText(vm.exportJsonText())
                val uri = androidx.core.content.FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
                val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("application/json")
                    .putExtra(android.content.Intent.EXTRA_STREAM, uri)
                    .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                ctx.startActivity(android.content.Intent.createChooser(send, "Envoyer la sauvegarde vers…"))
            }.onFailure { onMessage("Partage impossible : ${it.message}") }
        }) { Text("Envoyer la sauvegarde vers… (OneDrive, e-mail…)") }
        OutlinedButton(shape = ButtonShape, onClick = { importer.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }) { Text("Importer une configuration") }
        Text("« Envoyer vers… » ouvre la liste de partage Android : choisissez OneDrive (ou tout autre service installé). L'export contient alarmes, congés, exceptions et réglages, aucun secret. Les fichiers audio ne sont pas inclus : à re-sélectionner après import.",
            style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun AboutPage(data: AppData, vm: MainViewModel, onBack: () -> Unit, onMessage: (String) -> Unit) {
    val ctx = LocalContext.current
    val s = data.settings
    var showChangelog by remember { mutableStateOf(false) }
    SubPage("Version", onBack) {
        Group("Version et mise à jour") {
            Text("Horloge ${BuildConfig.VERSION_NAME} · données stockées uniquement sur ce téléphone")
            val scope = rememberCoroutineScope()
            var checking by remember { mutableStateOf(false) }
            ToggleRow("Signaler les nouvelles versions", s.updateCheck,
                subtitle = "Demande le numéro de version à GitHub, au plus une fois par jour. Aucune donnée de vos réveils n'est envoyée.",
            ) { v -> vm.updateSettings { it.copy(updateCheck = v) } }
            OutlinedButton(shape = ButtonShape, enabled = !checking, onClick = {
                checking = true
                scope.launch {
                    val ok = UpdateChecker.check(ctx)
                    checking = false
                    onMessage(when {
                        !ok -> "Vérification impossible : pas de connexion, ou GitHub ne répond pas."
                        UpdateChecker.available.value != null -> "Version ${UpdateChecker.available.value} disponible : touchez « Télécharger la dernière version »."
                        else -> "Vous avez la dernière version (${BuildConfig.VERSION_NAME})."
                    })
                }
            }) { Text(if (checking) "Vérification…" else "Vérifier maintenant") }
            AccentButton(onClick = {
                if (!UpdateChecker.download(ctx)) onMessage("Aucun navigateur pour ouvrir le lien")
            }) { Text("Télécharger la dernière version (GitHub)") }
            Text("Le navigateur télécharge Horloge.apk : touchez-le pour l'installer par-dessus, vos alarmes sont conservées. " +
                "La première fois, Android demande d'autoriser le navigateur à installer des applications.",
                style = MaterialTheme.typography.bodySmall)
        }
        LinkRow("Journal des modifications", "Ce qui a changé, version par version") { showChangelog = true }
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
fun CalendarSkipSettings(data: AppData, vm: MainViewModel) {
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
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ToggleRow(
            "Ne pas sonner les jours marqués dans l'agenda", s.calendarSyncEnabled,
            subtitle = "Lit l'agenda synchronisé sur le téléphone, sans Internet au moment du réveil.",
        ) { on ->
            vm.updateSettings { it.copy(calendarSyncEnabled = on) }
            if (on) { if (granted) vm.refreshCalendar() else launcher.launch(android.Manifest.permission.READ_CALENDAR) }
        }
        if (!s.calendarSyncEnabled) return@Column
        if (!granted) {
            AccentButton(onClick = { launcher.launch(android.Manifest.permission.READ_CALENDAR) }) { Text("Autoriser la lecture de l'agenda") }
            return@Column
        }
        Text("Pour chaque agenda : « Mots-clés » = seuls les événements dont le titre contient un mot ci-dessous ; " +
            "« Tous les événements » = chaque événement de cet agenda (ex. un agenda « Absent »).", style = MaterialTheme.typography.bodySmall)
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
        OutlinedButton(shape = ButtonShape, onClick = { vm.refreshCalendar() }) { Text("Actualiser maintenant") }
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
        AccentButton(onClick = { picker = true }) { Text("Choisir dans la liste des applications") }
        ToggleRow(
            "Convertir les liens de playlist en liens de lecture", data.settings.musicConvertLink,
            subtitle = "music.youtube.com/playlist?list=ID devient …/watch?list=ID, qui lance la lecture",
        ) { v -> vm.updateSettings { it.copy(musicConvertLink = v) } }
        if (data.settings.musicPackage.isNotBlank()) {
            OutlinedButton(shape = ButtonShape, onClick = { vm.updateSettings { it.copy(musicPackage = "") } }) { Text("Revenir à la détection automatique") }
        }
        Text(
            "La liste contient les noms de package réels des applications installées sur ce téléphone : c'est la façon fiable de trouver le bon. " +
                "Dans les réglages Android de l'application, activez aussi « Ouvrir par défaut » pour les liens music.youtube.com.",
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
private fun EveningGroup(data: AppData, vm: MainViewModel) {
    val s = data.settings
    val resume = rememberOnResumeCounter()
    val ctx = LocalContext.current
    val calendar = remember(resume) { fr.reveil.app.data.CalendarSync.hasPermission(ctx) }
    Group("Vérification du soir") {
        ToggleRow(
            "Me prévenir la veille", s.eveningCheck,
            subtitle = "Rendez-vous trop tôt ou jour sans réveil. Vos réveils ne changent jamais seuls.",
        ) { v -> vm.updateSettings { it.copy(eveningCheck = v) } }
        if (s.eveningCheck) {
            Text("Heure de la vérification", style = MaterialTheme.typography.bodyMedium)
            ChipRow(listOf(18, 19, 20, 21, 22).map { it * 60 }, s.eveningMinute, { "${it / 60} h" }) { v -> vm.updateSettings { it.copy(eveningMinute = v) } }
            Text("Temps voulu entre le réveil et le premier rendez-vous", style = MaterialTheme.typography.bodyMedium)
            ChipRow(listOf(30, 45, 60, 90, 120), s.prepMinutes, { "$it min" }) { v -> vm.updateSettings { it.copy(prepMinutes = v) } }
            if (!calendar) Text("Les rendez-vous ne sont pas vérifiés : autorisez la lecture de l'agenda dans « Ma journée ».", style = MaterialTheme.typography.bodySmall)
        }
    }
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
    val on = remember(tick) { fr.reveil.app.data.AutoBackup.isOn(ctx) }
    val cloud = remember(tick) { fr.reveil.app.data.AutoBackup.file(ctx) != null }
    val cloudPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            runCatching { fr.reveil.app.data.AutoBackup.setFile(ctx, uri) }.onFailure { onMessage("Emplacement refusé : ${it.message}") }
            Thread { fr.reveil.app.data.AutoBackup.backupNow(ctx) }.also { it.start(); it.join(8000) }
            tick++
        }
    }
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
        AccentButton(onClick = { cloudPicker.launch(fr.reveil.app.data.AutoBackup.CLOUD_FILE) }) {
            Text(if (cloud) "Changer le fichier dans le cloud" else "Sauvegarder dans le cloud (Drive, OneDrive…)")
        }
        OutlinedButton(shape = ButtonShape, onClick = { picker.launch(null) }) { Text("Choisir un dossier du téléphone") }
        if (on) {
            OutlinedButton(shape = ButtonShape, onClick = {
                Thread { fr.reveil.app.data.AutoBackup.backupNow(ctx) }.also { it.start(); it.join(4000) }; tick++
            }) { Text("Sauvegarder maintenant") }
            OutlinedButton(shape = ButtonShape, onClick = { onMessage(vm.restoreFromBackupFolder()) }) { Text("Restaurer cette sauvegarde") }
            TextButton(onClick = { fr.reveil.app.data.AutoBackup.clear(ctx); tick++ }) { Text("Désactiver") }
        }
        Text(
            "Le fichier est mis à jour 5 secondes après chaque modification, et au moins une fois par jour. " +
                "Cloud : choisissez Drive ou OneDrive dans la liste (leur application doit être installée et connectée) ; " +
                "c'est elle qui envoie le fichier en ligne, le réveil n'a pas besoin d'Internet pour sonner. " +
                "En complément, la sauvegarde Android (Google) restaure automatiquement alarmes et réglages après une réinstallation, " +
                "mais pas les fichiers audio ; ouvrez alors l'application une fois.",
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

/** Statistiques de réveil des 7 derniers jours : heure réelle d'arrêt et relances. */
@Composable
private fun StatsGroup(data: AppData) {
    val zone = java.time.ZoneId.systemDefault()
    val week = remember(data.ringStats) { SleepStats.lastDays(data.ringStats, java.time.LocalDate.now()) }
    Group("Statistiques de réveil (7 jours)") {
        if (week.isEmpty()) {
            Text("Aucun réveil arrêté ces 7 derniers jours.", style = MaterialTheme.typography.bodyMedium)
            return@Group
        }
        val sum = SleepStats.summary(week, zone)
        Text(
            "Lever moyen ${sum.avgStopMinute?.let { Format.minutes(it) } ?: "—"} · " +
                "%.1f relance(s) par réveil · %d relance(s) au total".format(sum.avgSnoozes, sum.totalSnoozes),
            style = MaterialTheme.typography.bodyMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
        )
        week.forEach { st ->
            val name = data.alarms.firstOrNull { it.id == st.alarmId }?.label?.ifBlank { null } ?: "Alarme"
            Text(
                "${Format.dayLabel(java.time.LocalDate.parse(st.day))} : arrêtée à ${Format.minutes(SleepStats.stopMinute(st, zone))}" +
                    " · ${st.snoozes} relance(s) · $name",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
