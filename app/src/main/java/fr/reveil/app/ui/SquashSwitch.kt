package fr.reveil.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import fr.reveil.app.domain.Squash
import fr.reveil.app.ui.theme.LocalReduceMotion
import fr.reveil.app.ui.theme.SquircleShape
import fr.reveil.app.ui.theme.shapeTint

private val TRACK = SquircleShape(13.dp)
private val THUMB = SquircleShape(10.dp)

/**
 * Interrupteur squircle dont le curseur s'écrase pendant le trajet. [onChange] null = la ligne qui le contient gère l'appui.
 * Sans animation si le téléphone les a réduites.
 */
@Composable
fun SquashSwitch(checked: Boolean, onChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val progress by animateFloatAsState(
        if (checked) 1f else 0f,
        if (LocalReduceMotion.current) snap() else spring(dampingRatio = 0.75f, stiffness = 380f), label = "interrupteur",
    )
    val on = cs.shapeTint(cs.secondary)
    val off = cs.surfaceVariant
    val thumbOn = cs.surface
    val thumbOff = cs.outline
    val source = remember { MutableInteractionSource() }
    Canvas(
        modifier
            .then(
                if (onChange == null) Modifier
                else Modifier.minimumInteractiveComponentSize().toggleable(checked, source, indication = null, role = Role.Switch, onValueChange = onChange),
            )
            .size(width = 52.dp, height = 32.dp),
    ) {
        val p = progress.coerceIn(0f, 1f)
        drawOutline(TRACK.createOutline(size, layoutDirection, this), lerp(off, on, p))
        val line = 1.5.dp.toPx()
        // Contour à l'arrêt : l'interrupteur reste visible sur un fond clair.
        if (p < 1f) translate(line / 2, line / 2) {
            drawOutline(TRACK.createOutline(Size(size.width - line, size.height - line), layoutDirection, this), thumbOff.copy(alpha = 1f - p), style = Stroke(line))
        }
        val base = 22.dp.toPx()
        val (sx, sy) = Squash.scale(progress)
        val thumb = Size(base * sx, base * sy)
        val pad = 5.dp.toPx()
        // Le centre avance de bout en bout ; un léger dépassement du ressort reste dans le rail.
        val center = pad + base / 2 + (size.width - 2 * pad - base) * progress.coerceIn(-0.08f, 1.08f)
        translate(center - thumb.width / 2, (size.height - thumb.height) / 2) {
            drawOutline(THUMB.createOutline(thumb, layoutDirection, this), lerp(thumbOff, thumbOn, p))
        }
    }
}
