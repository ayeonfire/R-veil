package fr.reveil.app.ui.theme

import fr.reveil.app.domain.Contrast
import androidx.compose.ui.graphics.toArgb
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.lerp
import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.reveil.app.model.ThemeMode

// Palette officielle
val Navy = Color(0xFF212E53)
val Turquoise = Color(0xFF4A919E)
val SoftGreen = Color(0xFFBED3C3)
val Pink = Color(0xFFEBACA2)
val SoftRed = Color(0xFFCE6A6B)
/** Texte foncé posé sur les couleurs vives (le blanc sur turquoise n'atteint que 3,6:1). */
val Ink = opaque(Contrast.INK)

private fun opaque(rgb: Int) = Color(rgb or (0xFF shl 24))

/** Teinte ajustée pour rester lisible sur les fonds du thème, y compris avec des couleurs personnalisées. */
private fun ColorScheme.readable(c: Color, min: Double): Color =
    opaque(Contrast.readable(c.toArgb(), listOf(surfaceContainer.toArgb(), background.toArgb(), surface.toArgb()), min))

/** Texte coloré : contraste d'au moins 4,5:1. */
fun ColorScheme.textTint(c: Color): Color = readable(c, Contrast.TEXT)
/** Point, icône ou contour porteur de sens : au moins 3:1. */
fun ColorScheme.shapeTint(c: Color): Color = readable(c, Contrast.SHAPE)
/** Couleur d'accent utilisée comme texte. */
val ColorScheme.accentText: Color get() = textTint(secondary)

private val LightScheme = lightColorScheme(
    primary = Navy, onPrimary = Color.White,
    primaryContainer = SoftGreen, onPrimaryContainer = Navy,
    secondary = Turquoise, onSecondary = Ink,
    secondaryContainer = Color(0xFFD7EAEC), onSecondaryContainer = Navy,
    tertiary = Pink, onTertiary = Navy,
    tertiaryContainer = Color(0xFFF8E1DC), onTertiaryContainer = Navy,
    error = Color(0xFFB5494A), onError = Color.White,
    background = Color(0xFFF6F7F9), onBackground = Color(0xFF151B2E),
    surface = Color.White, onSurface = Color(0xFF151B2E),
    surfaceVariant = Color(0xFFECEFF3), onSurfaceVariant = Color(0xFF4F5A70),
    surfaceContainer = Color(0xFFFFFFFF), surfaceContainerHigh = Color(0xFFF0F2F5),
    outline = Color(0xFFB9C1CE), outlineVariant = Color(0xFFDDE2EA),
)

private val DarkScheme = darkColorScheme(
    primary = SoftGreen, onPrimary = Navy,
    primaryContainer = Navy, onPrimaryContainer = SoftGreen,
    secondary = Turquoise, onSecondary = Ink,
    secondaryContainer = Color(0xFF24474F), onSecondaryContainer = Color(0xFFD7EAEC),
    tertiary = Pink, onTertiary = Navy,
    tertiaryContainer = Color(0xFF5A3A36), onTertiaryContainer = Color(0xFFF8E1DC),
    error = Color(0xFFE88A8A), onError = Ink,
    background = Color(0xFF0E1424), onBackground = Color(0xFFE8ECF3),
    surface = Color(0xFF161E33), onSurface = Color(0xFFE8ECF3),
    surfaceVariant = Color(0xFF222C45), onSurfaceVariant = Color(0xFFAAB4C8),
    surfaceContainer = Color(0xFF1A2339), surfaceContainerHigh = Color(0xFF212B43),
    outline = Color(0xFF4A5674), outlineVariant = Color(0xFF2E3854),
)

private val ReveilTypography = Typography().let { t ->
    t.copy(
        displayLarge = TextStyle(fontSize = 64.sp, fontWeight = FontWeight.Light, letterSpacing = (-1.5).sp, fontFeatureSettings = "tnum"),
        displayMedium = TextStyle(fontSize = 44.sp, fontWeight = FontWeight.Light, letterSpacing = (-1).sp, fontFeatureSettings = "tnum"),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    )
}

private val ReveilShapes = Shapes(
    extraSmall = SquircleShape(12.dp),
    small = SquircleShape(12.dp),
    medium = SquircleShape(16.dp),
    large = SquircleShape(24.dp),
    extraLarge = SquircleShape(28.dp),
)

/** true si l'utilisateur a désactivé les animations dans les options système. */
val LocalReduceMotion = staticCompositionLocalOf { false }

fun Context.reduceMotion(): Boolean =
    Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

@Composable
fun isDark(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

fun parseAccent(hex: String): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex.trim())) }.getOrDefault(Turquoise)

private fun ColorScheme.withBackground(bg: Color, dark: Boolean): ColorScheme {
    val on = if (dark) Color(0xFFE8ECF3) else Color(0xFF151B2E)
    fun toward(c: Color, f: Float) = lerp(bg, c, f)
    return if (dark) copy(
        background = bg, onBackground = on, onSurface = on,
        surface = toward(Color.White, 0.04f), surfaceContainer = toward(Color.White, 0.07f),
        surfaceContainerHigh = toward(Color.White, 0.11f), surfaceContainerHighest = toward(Color.White, 0.15f),
        surfaceVariant = toward(Color.White, 0.14f), onSurfaceVariant = Color(0xFFAAB4C8),
        outline = toward(Color.White, 0.30f), outlineVariant = toward(Color.White, 0.16f),
    ) else copy(
        background = bg, onBackground = on, onSurface = on,
        surface = toward(Color.White, 0.55f), surfaceContainer = toward(Color.White, 0.75f),
        surfaceContainerHigh = toward(Color.White, 0.55f), surfaceContainerHighest = toward(Color.White, 0.40f),
        surfaceVariant = toward(Color.Black, 0.08f), onSurfaceVariant = Color(0xFF4F5A70),
        outline = toward(Color.Black, 0.30f), outlineVariant = toward(Color.Black, 0.12f),
    )
}

@Composable
fun ReveilTheme(mode: ThemeMode = ThemeMode.SYSTEM, forceDark: Boolean = false, accentHex: String = "", bgHex: String = "", content: @Composable () -> Unit) {
    val bgColor = if (forceDark || bgHex.isBlank()) null else parseAccent(bgHex)
    val dark = forceDark || (bgColor?.let { it.luminance() < 0.5f } ?: isDark(mode))
    val base0 = if (dark) DarkScheme else LightScheme
    val base = if (bgColor == null) base0 else base0.withBackground(bgColor, dark)
    val scheme = if (accentHex.isBlank()) base else {
        val accent = parseAccent(accentHex)
        base.copy(
            secondary = accent,
            onSecondary = opaque(Contrast.onColor(accent.toArgb())),
            secondaryContainer = accent.copy(alpha = if (dark) 0.28f else 0.22f).compositeOver(base.surface),
            onSecondaryContainer = base.onSurface,
        )
    }
    MaterialTheme(
        colorScheme = scheme,
        typography = ReveilTypography,
        shapes = ReveilShapes,
        content = content,
    )
}
