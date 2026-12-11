package fr.reveil.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import fr.reveil.app.model.RingTheme
import fr.reveil.app.ui.theme.Navy

fun ringGradient(theme: RingTheme): List<Color> = when (theme) {
    RingTheme.NIGHT -> listOf(Color(0xFF2B3B6E), Navy, Color(0xFF0B1020))
    RingTheme.DAWN -> listOf(Color(0xFF6B4A7A), Color(0xFF3A2B52), Color(0xFF1A1226))
    RingTheme.FOREST -> listOf(Color(0xFF2A5C52), Color(0xFF173A34), Color(0xFF08181A))
    RingTheme.BLACK -> listOf(Color.Black, Color.Black, Color.Black)
}

fun ringThemeLabel(t: RingTheme) = when (t) {
    RingTheme.NIGHT -> "Nuit"
    RingTheme.DAWN -> "Aube"
    RingTheme.FOREST -> "Forêt"
    RingTheme.BLACK -> "Noir (OLED)"
}

/** Fond de l'écran de réveil, partagé avec les aperçus des Paramètres. */
@Composable
fun RingBackdrop(theme: RingTheme, accent: Color, glow: Float, modifier: Modifier = Modifier) {
    Box(modifier.background(Brush.verticalGradient(ringGradient(theme)))) {
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height * 0.30f)
            drawCircle(
                brush = Brush.radialGradient(listOf(accent.copy(alpha = glow), Color.Transparent), center = c, radius = size.width * 0.95f),
                radius = size.width * 0.95f, center = c,
            )
        }
    }
}
