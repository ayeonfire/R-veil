package fr.reveil.app.alarm

import android.app.KeyguardManager
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.reveil.app.ui.theme.ReveilTheme
import fr.reveil.app.ui.theme.SoftRed
import fr.reveil.app.ui.theme.Turquoise
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** Écran de réveil plein écran, affiché par-dessus l'écran verrouillé. Volontairement sans animation. */
class AlarmActivity : ComponentActivity() {
    private val keepOpen = mutableStateOf(false)
    private var musicLaunched = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        setContent {
            ReveilTheme(forceDark = true) {
                val st by AlarmService.state.collectAsStateWithLifecycle()
                val waiting by keepOpen
                LaunchedEffect(st, waiting) { if (st == null && !waiting) finish() }
                LaunchedEffect(st?.alarmId) {
                    val s = st
                    val url = s?.musicUrl?.trim()
                    if (s != null && s.musicAtRing && !url.isNullOrEmpty() && !musicLaunched) {
                        musicLaunched = true
                        MusicLauncher.launch(this@AlarmActivity, url)
                    }
                }
                BackHandler { /* l'alarme doit être arrêtée explicitement */ }
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    st?.let { s ->
                        RingScreen(
                            s,
                            onStop = { stop(s) },
                            onSnooze = { AlarmService.send(this@AlarmActivity, AlarmService.ACTION_SNOOZE) },
                        )
                    }
                }
            }
        }
    }

    private fun stop(s: AlarmService.RingState) {
        val url = s.musicUrl?.trim()
        val openAfter = !s.musicAtRing && !url.isNullOrEmpty()
        if (openAfter) keepOpen.value = true
        AlarmService.send(this, AlarmService.ACTION_DISMISS)
        if (openAfter && url != null) openMusic(url)
    }

    /** Ouvre la playlist APRÈS l'arrêt, une fois le téléphone déverrouillé. Jamais utilisé comme sonnerie. */
    private fun openMusic(url: String) {
        val launch = {
            if (!MusicLauncher.launch(this, url)) Toast.makeText(this, "Impossible d'ouvrir la playlist", Toast.LENGTH_LONG).show()
            keepOpen.value = false
        }
        val km = getSystemService(KeyguardManager::class.java)
        if (km.isKeyguardLocked) {
            km.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
                override fun onDismissSucceeded() { launch() }
                override fun onDismissCancelled() { keepOpen.value = false }
                override fun onDismissError() { keepOpen.value = false }
            })
        } else {
            launch()
        }
    }
}

@Composable
private fun RingScreen(state: AlarmService.RingState, onStop: () -> Unit, onSnooze: () -> Unit) {
    var now by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) { while (true) { now = LocalTime.now(); delay(1000) } }
    val haptic = LocalHapticFeedback.current
    Column(
        Modifier.fillMaxSize().systemBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        Text(
            now.format(DateTimeFormatter.ofPattern("HH:mm")),
            fontSize = 96.sp, fontWeight = FontWeight.Light, color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            state.label, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
        )
        Spacer(Modifier.weight(1.4f))
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (state.canSnooze) {
                Button(
                    onClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onSnooze() },
                    modifier = Modifier.fillMaxWidth().height(96.dp),
                    shape = RoundedCornerShape(32.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Turquoise, contentColor = androidx.compose.ui.graphics.Color.White),
                ) { Text("RELANCER DANS ${state.snoozeMinutes} MIN", fontSize = 22.sp, fontWeight = FontWeight.SemiBold) }
            }
            Button(
                onClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onStop() },
                modifier = Modifier.fillMaxWidth().height(if (state.canSnooze) 80.dp else 112.dp),
                shape = RoundedCornerShape(32.dp),
                colors = ButtonDefaults.buttonColors(containerColor = SoftRed, contentColor = androidx.compose.ui.graphics.Color.White),
            ) { Text("ARRÊTER LE RÉVEIL", fontSize = 22.sp, fontWeight = FontWeight.Bold) }
        }
    }
}
