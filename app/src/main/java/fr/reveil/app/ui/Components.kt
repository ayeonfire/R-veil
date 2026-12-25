@file:OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

package fr.reveil.app.ui

import fr.reveil.app.ui.theme.ButtonShape
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Button
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import fr.reveil.app.ui.theme.SquircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.staticCompositionLocalOf
import fr.reveil.app.model.Ambiance
import fr.reveil.app.ui.theme.LocalAmbiance
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import fr.reveil.app.domain.VolumeRamp
import fr.reveil.app.model.Alarm
import fr.reveil.app.ui.theme.LocalReduceMotion
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.roundToInt

/** Section repliable : « agrandir au lieu de remplacer ». */
@Composable
fun Section(
    title: String, summary: String = "", initiallyOpen: Boolean = false,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    var open by rememberSaveable(title) { mutableStateOf(initiallyOpen) }
    val reduce = LocalReduceMotion.current
    val rotation by animateFloatAsState(if (open) 180f else 0f, label = "chevron")
    val flat = LocalAmbiance.current == Ambiance.EPUREE
    val side = if (flat) 0.dp else 20.dp
    if (flat) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Card(
        modifier = Modifier.fillMaxWidth()
            .then(if (reduce) Modifier else Modifier.animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))),
        shape = if (flat) SquircleShape(12.dp) else SquircleShape(24.dp),
        border = if (flat) null else androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(
            containerColor = if (flat) Color.Transparent else MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Row(
            Modifier.fillMaxWidth().clickable(onClickLabel = if (open) "Replier" else "Déplier", role = Role.Button) { open = !open }.heightIn(min = 56.dp)
                .padding(horizontal = side, vertical = if (flat) 8.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Box(
                    Modifier.size(40.dp).clip(SquircleShape(12.dp)).background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center,
                ) { Icon(icon, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer) }
                androidx.compose.foundation.layout.Spacer(Modifier.width(14.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                if (summary.isNotEmpty() && !open) {
                    Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, modifier = Modifier.rotate(rotation))
        }
        if (open) {
            Column(
                Modifier.padding(start = side, end = side, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
        }
    }
}

/** Bloc de lignes : une carte, sauf dans l'ambiance Épurée où seuls des filets séparent les lignes. */
@Composable
fun Block(modifier: Modifier = Modifier, spacing: androidx.compose.ui.unit.Dp = 0.dp, content: @Composable ColumnScope.() -> Unit) {
    if (LocalAmbiance.current == Ambiance.EPUREE) {
        Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing), content = content)
    } else Card(
        modifier.fillMaxWidth(), shape = SquircleShape(24.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer, contentColor = MaterialTheme.colorScheme.onSurface),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = if (spacing > 0.dp) 16.dp else 4.dp), verticalArrangement = Arrangement.spacedBy(spacing), content = content)
    }
}

/** Pastille à la couleur de l'agenda ; le contour la garde visible quand cette couleur est proche du fond. */
@Composable
fun CalendarDot(color: Int, modifier: Modifier = Modifier) =
    Box(modifier.size(12.dp).clip(CircleShape).background(Color(color)).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape))

/** Ligne qui ouvre une page. */
@Composable
fun LinkRow(title: String, subtitle: String, divider: Boolean = true, dot: Int? = null, onClick: () -> Unit) {
    if (divider) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 64.dp).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (dot != null) CalendarDot(dot, Modifier.padding(end = 8.dp))
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Dégradé derrière les quatre onglets dans l'ambiance Aube ; null dans les autres. */
val LocalSky = staticCompositionLocalOf<List<Color>?> { null }

/** Structure commune aux quatre onglets : fond de l'ambiance, titre, barre du bas. */
@Composable
fun TabScreen(
    title: @Composable () -> Unit, actions: @Composable RowScope.() -> Unit, bottomBar: @Composable () -> Unit,
    navigationIcon: @Composable () -> Unit = {}, content: @Composable (PaddingValues) -> Unit,
) {
    val sky = LocalSky.current
    val cs = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize().then(if (sky != null) Modifier.background(Brush.verticalGradient(sky)) else Modifier.background(cs.background))) {
        Scaffold(
            containerColor = Color.Transparent, contentColor = cs.onBackground,
            topBar = {
                TopAppBar(
                    title = title, actions = actions, navigationIcon = navigationIcon,
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent, scrolledContainerColor = Color.Transparent),
                )
            },
            bottomBar = bottomBar, content = content,
        )
    }
}

@Composable
fun pageBarColors() = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background, scrolledContainerColor = MaterialTheme.colorScheme.background)

/** Page ouverte par-dessus un onglet : titre, retour, contenu défilant. */
@Composable
fun SubPage(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) = Scaffold(topBar = {
    TopAppBar(
        title = { Text(title, fontWeight = FontWeight.SemiBold) },
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour") } },
        colors = pageBarColors(),
    )
}) { pad ->
    Column(
        Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp), content = content,
    )
}

/** Groupe titré d'une page de réglages. */
@Composable
fun Group(title: String, content: @Composable ColumnScope.() -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
    Block(spacing = 12.dp, content = content)
}

/** Action principale d'un écran : toujours la couleur d'accent choisie dans les paramètres. */
@Composable
fun AccentButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) = Button(
    onClick = onClick, modifier = modifier, enabled = enabled, shape = ButtonShape,
    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary, contentColor = MaterialTheme.colorScheme.onSecondary),
    content = content,
)

/** Confirmation avant une suppression. */
@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, onDismiss: () -> Unit, onConfirm: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = { Text(text) },
    confirmButton = { TextButton(onClick = { onDismiss(); onConfirm() }) { Text(confirm, color = MaterialTheme.colorScheme.error) } },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
)

@Composable
fun <T> ChipRow(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        options.forEach { o ->
            FilterChip(selected = o == selected, onClick = { onSelect(o) }, label = { Text(label(o)) })
        }
    }
}

@Composable
fun ToggleRow(title: String, checked: Boolean, subtitle: String? = null, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        androidx.compose.foundation.layout.Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = null, colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.secondary, checkedThumbColor = MaterialTheme.colorScheme.surface))
    }
}

@Composable
fun LabeledSlider(label: String, value: Int, range: IntRange, unit: String, onChange: (Int) -> Unit) {
    Column {
        Row {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Text("$value$unit", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.roundToInt()) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
        )
    }
}

private val dayLetters = listOf("L", "M", "M", "J", "V", "S", "D")

@Composable
fun DaySelector(selected: Set<Int>, onChange: (Set<Int>) -> Unit) {
    Row(Modifier.fillMaxWidth()) {
        (1..7).forEach { d ->
            val on = d in selected
            val bg by animateColorAsState(
                if (on) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surfaceVariant, label = "day",
            )
            Box(
                Modifier.weight(1f).heightIn(min = 48.dp).clip(SquircleShape(16.dp))
                    .toggleable(on, role = Role.Checkbox) { onChange(if (on) selected - d else selected + d) }
                    .semantics { contentDescription = dayName(d) },
                contentAlignment = Alignment.Center,
            ) {
              Box(Modifier.padding(3.dp).aspectRatio(1f).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
                Text(
                    dayLetters[d - 1], fontWeight = FontWeight.SemiBold,
                    color = if (on) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
        }
    }
}

@Composable
fun TimeDialog(initialMinute: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    val st = rememberTimePickerState(initialHour = initialMinute / 60, initialMinute = initialMinute % 60, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = { onConfirm(st.hour * 60 + st.minute); onDismiss() }) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
        text = { TimePicker(state = st) },
    )
}

fun Long.utcMillisToDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()
fun LocalDate.toUtcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

@Composable
fun DateDialog(initial: LocalDate?, onDismiss: () -> Unit, onConfirm: (LocalDate) -> Unit) {
    val st = rememberDatePickerState(initialSelectedDateMillis = (initial ?: LocalDate.now()).toUtcMillis())
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { st.selectedDateMillis?.let { onConfirm(it.utcMillisToDate()) }; onDismiss() }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    ) { DatePicker(state = st) }
}

/** Prévisualisation de la courbe de volume. */
@Composable
fun CurvePreview(a: Alarm, modifier: Modifier = Modifier) {
    val line = MaterialTheme.colorScheme.secondary
    val grid = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier.semantics { contentDescription = "Courbe : ${a.volumeStart} % à ${a.volumeEnd} % en ${a.rampSeconds} secondes" }) {
        val w = size.width
        val h = size.height
        drawLine(grid, Offset(0f, h), Offset(w, h), strokeWidth = 2f)
        drawLine(grid, Offset(0f, 0f), Offset(0f, h), strokeWidth = 2f)
        val path = Path()
        val n = 60
        for (i in 0..n) {
            val x = i / n.toFloat()
            val v = VolumeRamp.level(a, (x * a.rampSeconds * 1000).toLong())
            val px = x * w
            val py = h - v * h
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        drawPath(path, line, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
    }
}

/** Compteur incrémenté à chaque retour au premier plan (pour relire l'état des autorisations). */
@Composable
fun rememberOnResumeCounter(): Int {
    val owner = LocalLifecycleOwner.current
    var n by remember { mutableIntStateOf(0) }
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) n++ }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    return n
}
