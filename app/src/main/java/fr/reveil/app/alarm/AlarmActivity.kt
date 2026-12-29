package fr.reveil.app.alarm

import fr.reveil.app.ui.theme.SquircleShape
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.UserManager
import android.view.WindowManager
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.reveil.app.ui.theme.ReveilTheme
import fr.reveil.app.data.CalendarSync
import fr.reveil.app.data.DayEventsReader
import fr.reveil.app.domain.DayAgenda
import fr.reveil.app.domain.DayEvent
import fr.reveil.app.ui.CalendarDot
import fr.reveil.app.ui.SlideToStop
import fr.reveil.app.ui.ringGradient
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale
import fr.reveil.app.ui.theme.SoftRed
import fr.reveil.app.ui.theme.Turquoise
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** Écran de réveil plein écran, affiché par-dessus l'écran verrouillé. Volontairement sans animation. */
class AlarmActivity : ComponentActivity() {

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
                LaunchedEffect(st) { if (st == null) finish() }
                BackHandler { /* l'alarme doit être arrêtée explicitement */ }
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    st?.let { s ->
                        RingScreen(
                            s, reveil.store.data.value.settings.ringTheme, reveil.store.data.value.settings.ringColorHex,
                            onStop = { stop() },
                            onSnooze = { AlarmService.send(this@AlarmActivity, AlarmService.ACTION_SNOOZE) },
                        )
                    }
                }
              }
            }
        }
    }

    private fun stop() {
        AlarmService.send(this, AlarmService.ACTION_DISMISS)
    }
}

/** Les prochains événements du jour. Lus hors du fil principal : un agenda lent ou illisible ne gêne ni le son ni les boutons. */
@Composable
private fun RingAgenda(now: LocalDateTime) {
    val ctx = LocalContext.current.applicationContext
    val day = now.toLocalDate()
    val events by produceState<List<DayEvent>?>(null, day) {
        val s = ctx.reveil.store.data.value.settings
        // Avant le premier déverrouillage, l'agenda est illisible : ne rien afficher plutôt que « Rien ».
        value = if (!s.showDayOnRing || !CalendarSync.hasPermission(ctx) || !ctx.getSystemService(UserManager::class.java).isUserUnlocked) null
        else withContext(Dispatchers.IO) { DayEventsReader.read(ctx, day, s.dayCalendars) }
    }
    val zone = ZoneId.systemDefault()
    val left = DayAgenda.remaining(events ?: return, now.atZone(zone).toInstant().toEpochMilli())
    val soft = Color.White.copy(alpha = 0.75f)
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (left.isEmpty()) Text("Rien à l'agenda aujourd'hui", Modifier.fillMaxWidth(), fontSize = 15.sp, color = soft, textAlign = TextAlign.Center)
        left.take(RING_EVENTS).forEach { e ->
            val started = Instant.ofEpochMilli(e.beginMs).atZone(zone).toLocalDate().isBefore(day)
            Row(verticalAlignment = Alignment.CenterVertically) {
                CalendarDot(e.color)
                Text(
                    when { e.allDay -> "Jour"; started -> "Suite"; else -> DayAgenda.time(e.beginMs, zone) },
                    Modifier.padding(start = 12.dp).widthIn(min = 56.dp), fontSize = 16.sp, color = soft, maxLines = 1,
                )
                Text(e.title, Modifier.weight(1f), fontSize = 16.sp, fontWeight = FontWeight.Medium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        val more = left.size - RING_EVENTS
        if (more > 0) Text("et $more autre${if (more > 1) "s" else ""}", Modifier.padding(start = 24.dp), fontSize = 14.sp, color = soft)
    }
}

private const val RING_EVENTS = 3

@Composable
private fun RingScreen(state: AlarmService.RingState, theme: fr.reveil.app.model.RingTheme, customHex: String, onStop: () -> Unit, onSnooze: () -> Unit) {
    val accent = MaterialTheme.colorScheme.secondary
    val bg = ringGradient(theme, customHex)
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
            Surface(shape = SquircleShape(12.dp), color = white.copy(alpha = 0.10f)) {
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
            // Zone souple : quelle que soit la longueur de l'agenda, les boutons gardent leur place.
            Box(Modifier.weight(1.3f).fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                if (!state.isTimer && !state.isSignal) RingAgenda(now)
            }
            if (state.canSnooze) {
                Button(
                    onClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onSnooze() },
                    modifier = Modifier.fillMaxWidth().height(92.dp),
                    shape = SquircleShape(28.dp),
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
            // Un minuteur s'arrête d'un appui ; un réveil demande un vrai geste.
            if (!state.isTimer) SlideToStop(onStop)
            else Button(
                onClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onStop() },
                modifier = Modifier.fillMaxWidth().height(if (state.canSnooze) 84.dp else 120.dp),
                shape = SquircleShape(28.dp),
                colors = ButtonDefaults.buttonColors(containerColor = SoftRed, contentColor = white),
            ) { Text("ARRÊTER", fontSize = 22.sp, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(28.dp))
        }
    }
}
