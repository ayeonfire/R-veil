package fr.reveil.app.domain

import kotlin.math.pow
import kotlin.math.roundToInt

/** Contraste WCAG (pur, testé). Couleurs au format 0xAARRGGBB ou 0xRRGGBB ; l'opacité est ignorée. */
object Contrast {
    const val TEXT = 4.5
    const val SHAPE = 3.0
    const val INK = 0x0E1424
    private const val WHITE = 0xFFFFFF

    private fun channels(c: Int) = intArrayOf(c shr 16 and 0xFF, c shr 8 and 0xFF, c and 0xFF)

    fun luminance(c: Int): Double {
        val (r, g, b) = channels(c).map { val v = it / 255.0; if (v <= 0.03928) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4) }
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    fun ratio(a: Int, b: Int): Double {
        val x = luminance(a) + 0.05
        val y = luminance(b) + 0.05
        return maxOf(x, y) / minOf(x, y)
    }

    /** Encre foncée ou blanc : le plus lisible sur ce fond. */
    fun onColor(fill: Int): Int = if (ratio(INK, fill) >= ratio(WHITE, fill)) INK else WHITE

    /** [color] éclaircie ou assombrie juste assez pour atteindre [min] sur tous les fonds ; inchangée si elle convient déjà. */
    fun readable(color: Int, backgrounds: List<Int>, min: Double = TEXT): Int {
        val target = channels(onColor(backgrounds.first()))
        val from = channels(color)
        for (step in 0..20) {
            val mixed = from.indices.fold(0) { acc, i -> (acc shl 8) or (from[i] + (target[i] - from[i]) * step / 20.0).roundToInt() }
            if (backgrounds.all { ratio(mixed, it) >= min }) return mixed
        }
        return onColor(backgrounds.first())
    }
}
