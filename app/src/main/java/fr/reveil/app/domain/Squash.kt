package fr.reveil.app.domain

import kotlin.math.PI
import kotlin.math.sin

/** Écrasement (pur, testé) du curseur d'un interrupteur : rond aux deux bouts, étiré et aplati à mi-course. */
object Squash {
    /** [progress] de 0 (arrêt) à 1 (marche) ; renvoie les facteurs de largeur et de hauteur. */
    fun scale(progress: Float): Pair<Float, Float> {
        val s = sin(PI * progress.coerceIn(0f, 1f)).toFloat().coerceAtLeast(0f)
        return 1f + 0.42f * s to 1f - 0.26f * s
    }
}
