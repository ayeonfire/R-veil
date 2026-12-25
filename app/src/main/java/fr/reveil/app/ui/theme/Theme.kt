package fr.reveil.app.ui.theme

import fr.reveil.app.R
import fr.reveil.app.domain.Contrast
import fr.reveil.app.domain.Sky
import fr.reveil.app.model.Ambiance
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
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

private val DawnScheme = DarkScheme.copy(
    primary = Pink, onPrimary = Ink,
    secondary = Pink, onSecondary = Ink,
    secondaryContainer = Color(0xFF4A3A5A), onSecondaryContainer = Color.White,
    background = Color(0xFF151B38), onBackground = Color.White,
    surface = Color(0xFF1D2244), onSurface = Color.White,
    surfaceVariant = Color(0xFF3A3A62), onSurfaceVariant = Color(0xFFD3D8E8),
    surfaceContainer = Color(0xFF211F42), surfaceContainerHigh = Color(0xFF2A2850), surfaceContainerHighest = Color(0xFF35335E),
    outline = Color(0xFF8A89A8), outlineVariant = Color(0xFF55527A),
)

private val ReveilTypography = Typography().let { t ->
    t.copy(
        displayLarge = TextStyle(fontSize = 64.sp, fontWeight = FontWeight.Light, letterSpacing = (-1.5).sp, fontFeatureSettings = "tnum"),
        displayMedium = TextStyle(fontSize = 44.sp, fontWeight = FontWeight.Light, letterSpacing = (-1).sp, fontFeatureSettings = "tnum"),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    )
}

private val Figtree = FontFamily(
    Font(R.font.figtree_light, FontWeight.Light), Font(R.font.figtree_regular, FontWeight.Normal),
    Font(R.font.figtree_medium, FontWeight.Medium), Font(R.font.figtree_semibold, FontWeight.SemiBold),
)

private val FigtreeTypography = ReveilTypography.let { t ->
    fun f(s: TextStyle) = s.copy(fontFamily = Figtree)
    t.copy(
        displayLarge = f(t.displayLarge), displayMedium = f(t.displayMedium), displaySmall = f(t.displaySmall),
        headlineLarge = f(t.headlineLarge), headlineMedium = f(t.headlineMedium), headlineSmall = f(t.headlineSmall),
        titleLarge = f(t.titleLarge), titleMedium = f(t.titleMedium), titleSmall = f(t.titleSmall),
        bodyLarge = f(t.bodyLarge), bodyMedium = f(t.bodyMedium), bodySmall = f(t.bodySmall),
        labelLarge = f(t.labelLarge), labelMedium = f(t.labelMedium), labelSmall = f(t.labelSmall),
    )
}

/** Ambiance choisie dans Apparence. */
val LocalAmbiance = staticCompositionLocalOf { Ambiance.EPUREE }

/** Dégradé du ciel (ambiance Aube), selon l'heure du prochain réveil. */
fun skyColors(minuteOfDay: Int?): List<Color> = Sky.stops(minuteOfDay).map { opaque(it) }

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
fun ReveilTheme(
    mode: ThemeMode = ThemeMode.SYSTEM, forceDark: Boolean = false, accentHex: String = "", bgHex: String = "",
    ambiance: Ambiance = Ambiance.EPUREE, content: @Composable () -> Unit,
) {
    val dawn = !forceDark && ambiance == Ambiance.AUBE
    val bgColor = if (forceDark || dawn || bgHex.isBlank()) null else parseAccent(bgHex)
    val dark = forceDark || dawn || (bgColor?.let { it.luminance() < 0.5f } ?: isDark(mode))
    val base0 = if (dawn) DawnScheme else if (dark) DarkScheme else LightScheme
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
        // L'écran de sonnerie (forceDark) garde la police du système : rien à charger au moment de réveiller.
        typography = if (forceDark) ReveilTypography else FigtreeTypography,
        shapes = ReveilShapes,
    ) { CompositionLocalProvider(LocalAmbiance provides ambiance, content = content) }
}
