package fr.reveil.app.ui

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.reveil.app.domain.SlideStop
import fr.reveil.app.ui.theme.Navy
import fr.reveil.app.ui.theme.Pink
import fr.reveil.app.ui.theme.SquircleShape
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val HEIGHT = 88.dp

/** Apparence seule, aussi utilisée par l'aperçu des fonds. */
@Composable
fun SlideTrack(modifier: Modifier = Modifier, holding: Boolean = false, offsetPx: () -> Float = { 0f }) {
    Box(modifier.fillMaxWidth().height(HEIGHT).clip(SquircleShape(28.dp)).background(Pink)) {
        Column(
            Modifier.fillMaxSize().padding(start = HEIGHT, end = 12.dp).graphicsLayer { alpha = (1f - offsetPx() / (size.width * 0.5f)).coerceIn(0f, 1f) },
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        ) {
            Text("Glisser pour arrêter", color = Navy, fontSize = 19.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(if (holding) "Continuez d'appuyer…" else "ou maintenir 2 secondes", color = Navy, fontSize = 14.sp, maxLines = 1)
        }
        Box(
            Modifier.offset { IntOffset(offsetPx().roundToInt(), 0) }.size(HEIGHT).padding(8.dp).clip(SquircleShape(22.dp)).background(Navy),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(30.dp), tint = Color.White) }
    }
}

/**
 * Arrêt du réveil : glisser, ou maintenir 2 s n'importe où sur le rail. Un simple appui ne fait rien.
 * Avec un lecteur d'écran, l'activation habituelle (double appui) arrête directement.
 */
@Composable
fun SlideToStop(onStop: () -> Unit, modifier: Modifier = Modifier) {
    val stop by rememberUpdatedState(onStop)
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val x = remember { Animatable(0f) }
    var holding by remember { mutableStateOf(false) }
    fun finish() {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        stop()
    }
    SlideTrack(
        modifier
            .systemGestureExclusion() // sinon Android prend le glissement depuis le bord pour un « Retour »
            .clearAndSetSemantics {
                contentDescription = "Arrêter le réveil"
                role = Role.Button
                onClick("Arrêter") { stop(); true }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    val travel = size.width - HEIGHT.toPx()
                    val tremor = 24.dp.toPx() // un doigt endormi bouge un peu : l'appui maintenu reste valable
                    val deadline = SystemClock.uptimeMillis() + SlideStop.HOLD_MS
                    var still = true
                    var dx = 0f
                    var stopped = false
                    holding = true
                    while (true) {
                        val left = (deadline - SystemClock.uptimeMillis()).coerceAtLeast(1L)
                        val event = if (still) withTimeoutOrNull(left) { awaitPointerEvent() } else awaitPointerEvent()
                        if (event == null) { stopped = true; finish(); break }
                        val c = event.changes.firstOrNull { it.id == down.id }
                        if (c == null || !c.pressed) break
                        c.consume()
                        if ((c.position - down.position).getDistance() > tremor) { still = false; holding = false }
                        dx = (c.position.x - down.position.x).coerceIn(0f, travel.coerceAtLeast(0f))
                        val to = dx
                        scope.launch { x.snapTo(to) }
                        if (SlideStop.reached(dx, travel, released = false)) { stopped = true; finish(); break }
                    }
                    holding = false
                    if (!stopped && SlideStop.reached(dx, travel, released = true)) finish()
                    // Toujours revenir au départ : si l'arrêt n'a pas abouti, le geste reste possible.
                    scope.launch { x.animateTo(0f) }
                }
            },
        holding = holding, offsetPx = { x.value },
    )
}
