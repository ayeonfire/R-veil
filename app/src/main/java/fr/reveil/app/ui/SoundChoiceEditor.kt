@file:OptIn(ExperimentalLayoutApi::class)

package fr.reveil.app.ui

import fr.reveil.app.ui.theme.ButtonShape
import android.app.Activity
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import fr.reveil.app.alarm.AlarmSounds
import fr.reveil.app.data.AudioFiles
import fr.reveil.app.model.SoundChoice
import fr.reveil.app.model.SoundSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Choix d'un son pour les minuteurs / le chronomètre : sonnerie du téléphone, carillon intégré ou fichier audio. */
@Composable
fun SoundChoiceEditor(choice: SoundChoice, onChange: (SoundChoice) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val change by rememberUpdatedState(onChange)
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val ringtonePicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val uri = r.data?.let { IntentCompat.getParcelableExtra(it, RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java) }
        val name = uri?.let { runCatching { RingtoneManager.getRingtone(ctx, it)?.getTitle(ctx) }.getOrNull() }
        change(SoundChoice(SoundSource.SYSTEM, uri?.toString(), name ?: "Sonnerie d'alarme par défaut"))
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true; error = null
        scope.launch {
            val res = withContext(Dispatchers.IO) { runCatching { AudioFiles.import(ctx, uri) } }
            busy = false
            res.onSuccess { f -> change(SoundChoice(SoundSource.FILE, f.path, f.name)) }.onFailure { error = it.message ?: "Fichier illisible" }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ChipRow(listOf(SoundSource.SYSTEM, SoundSource.BUNDLED, SoundSource.FILE), choice.source, { it.label() }) { s ->
            when (s) {
                SoundSource.SYSTEM -> ringtonePicker.launch(
                    Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false),
                )
                SoundSource.FILE -> filePicker.launch(arrayOf("audio/*"))
                else -> onChange(SoundChoice(SoundSource.BUNDLED, null, "Carillon intégré"))
            }
        }
        Text("Sélection : ${choice.name ?: "sonnerie d'alarme du téléphone"}", style = MaterialTheme.typography.bodyMedium)
        if (choice.source == SoundSource.FILE && (choice.uri == null || !File(choice.uri).exists())) {
            Text("Fichier introuvable : la sonnerie du téléphone sera utilisée.", color = MaterialTheme.colorScheme.error)
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        SoundPreviewButton(choice)
    }
}

@Composable
private fun SoundPreviewButton(choice: SoundChoice) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    DisposableEffect(Unit) { onDispose { player?.release(); player = null } }
    OutlinedButton(shape = ButtonShape, onClick = click@{
        player?.let { it.release(); player = null; return@click }
        var mp: MediaPlayer? = null
        for (u in AlarmSounds.candidates(ctx, choice.source, choice.uri)) {
            mp = runCatching {
                MediaPlayer().apply {
                    setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
                    setDataSource(ctx, u); prepare(); start()
                }
            }.getOrNull()
            if (mp != null) break
        }
        val started = mp ?: return@click
        player = started
        scope.launch { delay(6_000); if (player === started) { started.release(); player = null } }
    }) {
        Icon(if (player != null) Icons.Default.Close else Icons.Default.PlayArrow, null)
        Spacer(Modifier.width(8.dp))
        Text(if (player != null) "Arrêter l'écoute" else "Écouter")
    }
}
