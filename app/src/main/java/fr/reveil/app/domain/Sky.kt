package fr.reveil.app.domain

/** Couleurs du ciel de l'ambiance « Aube » (pur, testé) : toujours assez sombres pour du texte clair. */
object Sky {
    private val NIGHT = listOf(0x0B1024, 0x151C3C, 0x232A52)
    private val DAWN = listOf(0x121A36, 0x2A3260, 0x6E4E70, 0x7F4A58)
    private val DAY = listOf(0x14305A, 0x1F4A78, 0x2F5F80)
    private val DUSK = listOf(0x1A1B3F, 0x3B2C5E, 0x74465A)

    /** [minuteOfDay] = heure du prochain réveil ; null = aucun réveil (nuit). */
    fun stops(minuteOfDay: Int?): List<Int> = when (minuteOfDay) {
        null -> NIGHT
        in 300 until 510 -> DAWN
        in 510 until 1140 -> DAY
        in 1140 until 1320 -> DUSK
        else -> NIGHT
    }
}
