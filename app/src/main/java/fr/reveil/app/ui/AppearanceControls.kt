@file:OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

package fr.reveil.app.ui

import fr.reveil.app.ui.theme.SquircleShape
import fr.reveil.app.ui.theme.ButtonShape
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.systemBars
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import fr.reveil.app.model.AppSettings
import fr.reveil.app.model.RingTheme
import fr.reveil.app.ui.theme.parseAccent

val ACCENT_PRESETS = listOf("#5B6CC0", "#BED3C3", "#EBACA2", "#CE6A6B", "#E39B4D", "#8B6FC9")
val BG_PRESETS = listOf("#FFFFFF", "#FBF7EF", "#EEF1F6", "#EAF3EE", "#FAEDEA", "#E7E9EE", "#1B2234", "#0E1424", "#10201C", "#000000")
val RING_PRESETS = listOf("#2B3B6E", "#6B4A7A", "#2A5C52", "#5A2D2D", "#1F3A5F", "#3B3B3B")

@Composable
private fun Swatch(color: Color, selected: Boolean, label: String? = null, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(color)
            .border(if (selected) 3.dp else 1.dp, if (selected) cs.onSurface else cs.outline, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (label != null) Text(label, fontSize = 11.sp, color = if (color.luminance() > 0.5f) Color.Black else Color.White)
    }
}

/**
 * Sélecteur de couleur : pastilles prédéfinies + couleurs enregistrées (le tout passe à la ligne),
 * et un créateur à trois curseurs avec enregistrement.
 */
@Composable
fun ColorPickerBlock(
    title: String, current: String, presets: List<String>, saved: List<String>, defaultHex: String?,
    onPick: (String) -> Unit, onSave: (String) -> Unit, onDeleteSaved: (String) -> Unit,
) {
    val effective = current.ifBlank { defaultHex ?: presets.first() }
    var creating by remember { mutableStateOf(false) }
    Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (defaultHex != null) Swatch(parseAccent(defaultHex), current.isBlank(), "Auto") { onPick("") }
        (presets + saved).distinct().forEach { hex ->
            Swatch(parseAccent(hex), current.isNotBlank() && hex.equals(current, true)) { onPick(hex) }
        }
    }
    HexField(current) { onPick(it) }
    if (saved.any { it.equals(current, true) }) TextButton(onClick = { onDeleteSaved(current) }) { Text("Supprimer cette couleur enregistrée") }
    TextButton(onClick = { creating = !creating }) { Text(if (creating) "Masquer le créateur de couleur" else "Créer une couleur…") }
    if (creating) {
        val hsv0 = remember(current) { FloatArray(3).also { android.graphics.Color.colorToHSV(parseAccent(effective).toArgb(), it) } }
        var h by remember(current) { mutableStateOf(hsv0[0]) }
        var sat by remember(current) { mutableStateOf(hsv0[1]) }
        var v by remember(current) { mutableStateOf(hsv0[2]) }
        val mine = Color.hsv(h, sat.coerceIn(0f, 1f), v.coerceIn(0f, 1f))
        val mineHex = "#%06X".format(0xFFFFFF and mine.toArgb())
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(48.dp).clip(CircleShape).background(mine).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape))
            Text(mineHex, style = MaterialTheme.typography.titleSmall)
        }
        Text("Teinte", style = MaterialTheme.typography.labelMedium)
        Slider(value = h, onValueChange = { h = it }, valueRange = 0f..360f)
        Text("Intensité", style = MaterialTheme.typography.labelMedium)
        Slider(value = sat, onValueChange = { sat = it }, valueRange = 0f..1f)
        Text("Luminosité", style = MaterialTheme.typography.labelMedium)
        Slider(value = v, onValueChange = { v = it }, valueRange = 0f..1f)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(shape = ButtonShape, onClick = { onPick(mineHex) }) { Text("Utiliser") }
            OutlinedButton(shape = ButtonShape, onClick = { onSave(mineHex) }) { Text("Enregistrer cette couleur") }
        }
    }
}

/** « #RRGGBB » ou « RRGGBB » -> « #RRGGBB » en majuscules ; null si invalide. Fonction pure (testée). */
fun normalizeHex(input: String): String? {
    val h = input.trim().removePrefix("#")
    return if (h.length == 6 && h.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) "#" + h.uppercase() else null
}

/** Saisie directe d'un code couleur : appliqué dès qu'il est complet et valide. */
@Composable
private fun HexField(current: String, onValid: (String) -> Unit) {
    var text by remember(current) { mutableStateOf(current) }
    val valid = normalizeHex(text)
    OutlinedTextField(
        value = text,
        onValueChange = { v -> text = v.take(7); normalizeHex(text)?.let { if (!it.equals(current, true)) onValid(it) } },
        label = { Text("Code hexadécimal") },
        placeholder = { Text("#4A919E") },
        isError = text.isNotBlank() && valid == null,
        supportingText = { if (text.isNotBlank() && valid == null) Text("6 chiffres ou lettres A à F, ex. #4A919E") },
        leadingIcon = { Box(Modifier.size(24.dp).clip(SquircleShape(6.dp)).background(parseAccent(valid ?: current))) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Fonds de l'écran de réveil : vignettes cliquables, couleur perso, aperçu plein écran. */
@Composable
fun RingThemePicker(s: AppSettings, vm: MainViewModel) {
    val accent = parseAccent(s.accentHex)
    var preview by remember { mutableStateOf(false) }
    Text("Fond de l'écran de réveil", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        RingTheme.entries.forEach { t ->
            val on = t == s.ringTheme
            Box(
                Modifier.weight(1f).aspectRatio(0.62f).clip(SquircleShape(16.dp))
                    .border(if (on) 3.dp else 1.dp, if (on) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline, SquircleShape(16.dp))
                    .clickable { vm.updateSettings { it.copy(ringTheme = t) } },
                contentAlignment = Alignment.Center,
            ) {
                RingBackdrop(t, accent, 0.25f, Modifier.fillMaxSize(), s.ringColorHex)
                Text("07:00", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Light)
                Text(
                    ringThemeLabel(t), Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp),
                    color = Color.White.copy(alpha = 0.85f), fontSize = 10.sp,
                )
            }
        }
    }
    if (s.ringTheme == RingTheme.CUSTOM) {
        ColorPickerBlock(
            "Couleur du fond du réveil", s.ringColorHex, RING_PRESETS, s.savedColors, null,
            onPick = { hex -> vm.updateSettings { it.copy(ringColorHex = hex) } },
            onSave = { hex -> vm.updateSettings { it.copy(savedColors = (it.savedColors + hex).distinct().take(12), ringColorHex = hex) } },
            onDeleteSaved = { hex -> vm.updateSettings { it.copy(savedColors = it.savedColors - hex) } },
        )
    }
    OutlinedButton(shape = ButtonShape, onClick = { preview = true }) { Text("Aperçu plein écran") }
    // Lues ici (fenêtre de l'activité) : la fenêtre du dialogue ne reçoit pas les marges des barres système.
    val bars = WindowInsets.systemBars.asPaddingValues()
    if (preview) RingPreviewDialog(s, accent, vm, bars) { preview = false }
}

@Composable
private fun RingPreviewDialog(s: AppSettings, accent: Color, vm: MainViewModel, bars: PaddingValues, onClose: () -> Unit) {
    var t by remember { mutableStateOf(s.ringTheme) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize()) {
            RingBackdrop(t, accent, 0.25f, Modifier.fillMaxSize(), s.ringColorHex)
            // Les boutons passaient sous la barre de navigation : on réserve la place des barres système.
            Column(Modifier.fillMaxSize().padding(bars).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.weight(1f))
                Text("07:30", color = Color.White, fontSize = 110.sp, fontWeight = FontWeight.ExtraLight)
                Text("Lundi 12 janvier", color = Color(0xFFBED3C3), fontSize = 20.sp)
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier.fillMaxWidth().height(70.dp).clip(SquircleShape(24.dp)).background(Color(0xFFCE6A6B)),
                    contentAlignment = Alignment.Center,
                ) { Text("ARRÊTER LE RÉVEIL", color = Color.White, fontWeight = FontWeight.Bold) }
                Spacer(Modifier.height(16.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RingTheme.entries.forEach { r -> FilterChip(selected = r == t, onClick = { t = r }, label = { Text(ringThemeLabel(r)) }) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(shape = ButtonShape, onClick = { vm.updateSettings { it.copy(ringTheme = t) }; onClose() }) { Text("Choisir ce fond") }
                    TextButton(onClick = onClose) { Text("Fermer", color = Color.White) }
                }
            }
        }
    }
}
