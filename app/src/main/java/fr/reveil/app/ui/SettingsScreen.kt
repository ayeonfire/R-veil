@file:OptIn(ExperimentalMaterial3Api::class)

package fr.reveil.app.ui

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
            Group("À propos") { Text("Réveil ${BuildConfig.VERSION_NAME} · données stockées uniquement sur ce téléphone") }
        }
    }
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
