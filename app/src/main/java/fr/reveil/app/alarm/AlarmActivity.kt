package fr.reveil.app.alarm

import android.app.KeyguardManager
import android.content.Intent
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
import fr.reveil.app.reveil
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import fr.reveil.app.ui.theme.LocalReduceMotion
import fr.reveil.app.ui.theme.Navy
import fr.reveil.app.ui.theme.Pink
import fr.reveil.app.ui.theme.SoftGreen
import fr.reveil.app.ui.theme.reduceMotion
import java.time.LocalDateTime
import java.util.Locale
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
        enableEdgeToEdge(SystemBarStyle.dark(android.graphics.Color.TRANSPARENT), SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        setContent {
            ReveilTheme(forceDark = true, accentHex = reveil.store.data.value.settings.accentHex) {
              CompositionLocalProvider(LocalReduceMotion provides remember { reduceMotion() }) {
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
                            s, reveil.store.data.value.settings.ringTheme,
                            onStop = { stop(s) },
                            onSnooze = { AlarmService.send(this@AlarmActivity, AlarmService.ACTION_SNOOZE) },
                        )
                    }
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
private fun RingScreen(state: AlarmService.RingState, theme: fr.reveil.app.model.RingTheme, onStop: () -> Unit, onSnooze: () -> Unit) {
    val accent = MaterialTheme.colorScheme.secondary
    val bg = when (theme) {
        fr.reveil.app.model.RingTheme.NIGHT -> listOf(Color(0xFF2B3B6E), Navy, Color(0xFF0B1020))
        fr.reveil.app.model.RingTheme.DAWN -> listOf(Color(0xFF6B4A7A), Color(0xFF3A2B52), Color(0xFF1A1226))
        fr.reveil.app.model.RingTheme.FOREST -> listOf(Color(0xFF2A5C52), Color(0xFF173A34), Color(0xFF08181A))
        fr.reveil.app.model.RingTheme.BLACK -> listOf(Color.Black, Color.Black, Color.Black)
    }
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) { while (true) { now = LocalDateTime.now(); delay(1000) } }
    val haptic = LocalHapticFeedback.current
    val reduce = LocalReduceMotion.current
    val pulse by rememberInfiniteTransition(label = "glow").animateFloat(
        initialValue = 0.16f, targetValue = 0.30f,
        animationSpec = infiniteRepeatable(tween(3800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "glowAlpha",
    )
    val glow = if (reduce) 0.22f else pulse
    val white = Color.White

    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(bg)),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height * 0.30f)
            drawCircle(
                brush = Brush.radialGradient(listOf(accent.copy(alpha = glow), Color.Transparent), center = c, radius = size.width * 0.95f),
                radius = size.width * 0.95f, center = c,
            )
        }
        Column(
            Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(28.dp))
            Surface(shape = RoundedCornerShape(50), color = white.copy(alpha = 0.10f)) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Notifications, null, tint = Pink, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(state.label, color = white, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                }
            }
            Spacer(Modifier.weight(1f))
            Text(
                now.format(DateTimeFormatter.ofPattern("HH:mm")),
                style = TextStyle(fontSize = 124.sp, fontWeight = FontWeight.ExtraLight, color = white, letterSpacing = (-3).sp, fontFeatureSettings = "tnum"),
            )
            Text(
                now.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRENCH)).replaceFirstChar { it.uppercase() },
                fontSize = 20.sp, color = SoftGreen,
            )
            Spacer(Modifier.weight(1.3f))
            if (state.canSnooze) {
                Button(
                    onClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onSnooze() },
                    modifier = Modifier.fillMaxWidth().height(92.dp),
                    shape = RoundedCornerShape(30.dp),
                    border = BorderStroke(1.5.dp, white.copy(alpha = 0.45f)),
                    colors = ButtonDefaults.buttonColors(containerColor = white.copy(alpha = 0.12f), contentColor = white),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("RELANCER DANS ${state.snoozeMinutes} MIN", fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Sonnera à ${now.plusMinutes(state.snoozeMinutes.toLong()).format(DateTimeFormatter.ofPattern("HH:mm"))}" +
                                " · ${state.snoozesLeft} relance${if (state.snoozesLeft > 1) "s" else ""} restante${if (state.snoozesLeft > 1) "s" else ""}",
                            fontSize = 13.sp, color = white.copy(alpha = 0.75f),
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
            Button(
                onClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onStop() },
                modifier = Modifier.fillMaxWidth().height(if (state.canSnooze) 84.dp else 120.dp),
                shape = RoundedCornerShape(30.dp),
                colors = ButtonDefaults.buttonColors(containerColor = SoftRed, contentColor = white),
            ) { Text(if (state.isTimer) "ARRÊTER" else "ARRÊTER LE RÉVEIL", fontSize = 22.sp, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(28.dp))
        }
    }
}
