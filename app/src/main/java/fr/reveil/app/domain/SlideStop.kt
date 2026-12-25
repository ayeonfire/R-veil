package fr.reveil.app.domain

/** Règles (pures, testées) du geste « glisser pour arrêter ». */
object SlideStop {
    /** Appui maintenu de secours, si le glissement échoue (écran mouillé, doigts engourdis). */
    const val HOLD_MS = 2_000L

    /** [dx] parcouru sur [travel] : le bout du rail suffit sans lever le doigt ; au relâchement, 70 % suffisent. */
    fun reached(dx: Float, travel: Float, released: Boolean): Boolean = travel > 0f && dx >= travel * if (released) 0.7f else 0.92f
}
