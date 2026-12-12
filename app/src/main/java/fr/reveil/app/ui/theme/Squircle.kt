package fr.reveil.app.ui.theme

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/** Quart de superellipse |x|^n + |y|^n = 1, de (1, 0) à (0, 1). Fonction pure (testée). */
internal fun squircleQuarter(n: Double, steps: Int): List<Pair<Float, Float>> = (0..steps).map { i ->
    val t = i * Math.PI / 2 / steps
    cos(t).pow(2 / n).toFloat() to sin(t).pow(2 / n).toFloat()
}

private const val EXPONENT = 4.0
/** La courbe s'étend sur 1,5 × le rayon : même douceur apparente qu'un arrondi, bords plus tendus. */
private const val EXTENT = 1.5f
private val QUARTER = squircleQuarter(EXPONENT, 16)

/**
 * Squircle (superellipse) utilisable partout où Compose attend une forme à coins, y compris dans le thème Material.
 * Repli : remplacer par RoundedCornerShape avec les mêmes rayons.
 */
class SquircleShape(topStart: CornerSize, topEnd: CornerSize, bottomEnd: CornerSize, bottomStart: CornerSize) :
    CornerBasedShape(topStart, topEnd, bottomEnd, bottomStart) {

    constructor(radius: Dp) : this(CornerSize(radius), CornerSize(radius), CornerSize(radius), CornerSize(radius))

    override fun copy(topStart: CornerSize, topEnd: CornerSize, bottomEnd: CornerSize, bottomStart: CornerSize) =
        SquircleShape(topStart, topEnd, bottomEnd, bottomStart)

    override fun createOutline(
        size: Size, topStart: Float, topEnd: Float, bottomEnd: Float, bottomStart: Float, layoutDirection: LayoutDirection,
    ): Outline {
        if (topStart + topEnd + bottomEnd + bottomStart == 0f) return Outline.Rectangle(size.toRect())
        val ltr = layoutDirection == LayoutDirection.Ltr
        val half = size.minDimension / 2
        fun ext(r: Float) = (r * EXTENT).coerceAtMost(half)
        val tl = ext(if (ltr) topStart else topEnd)
        val tr = ext(if (ltr) topEnd else topStart)
        val br = ext(if (ltr) bottomEnd else bottomStart)
        val bl = ext(if (ltr) bottomStart else bottomEnd)
        val w = size.width
        val h = size.height
        val path = Path()
        var first = true
        // Sens horaire ; chaque coin parcourt le quart dans le sens qui part du bord atteint juste avant.
        fun corner(cx: Float, cy: Float, e: Float, sx: Float, sy: Float, reverse: Boolean) {
            for (i in QUARTER.indices) {
                val (u, v) = QUARTER[if (reverse) QUARTER.lastIndex - i else i]
                val x = cx + sx * e * u
                val y = cy + sy * e * v
                if (first) path.moveTo(x, y) else path.lineTo(x, y)
                first = false
            }
        }
        corner(w - tr, tr, tr, 1f, -1f, reverse = true)
        corner(w - br, h - br, br, 1f, 1f, reverse = false)
        corner(bl, h - bl, bl, -1f, 1f, reverse = true)
        corner(tl, tl, tl, -1f, -1f, reverse = false)
        path.close()
        return Outline.Generic(path)
    }

    override fun equals(other: Any?) = other is SquircleShape && topStart == other.topStart && topEnd == other.topEnd &&
        bottomEnd == other.bottomEnd && bottomStart == other.bottomStart

    override fun hashCode() = ((topStart.hashCode() * 31 + topEnd.hashCode()) * 31 + bottomEnd.hashCode()) * 31 + bottomStart.hashCode()
}

/** Boutons pleins et à contour (Material les dessine en pilule par défaut, hors thème). */
val ButtonShape = SquircleShape(16.dp)
