package fr.reveil.app.ui

object Changelog {
    data class Entry(val version: String, val date: String, val items: List<String>)

    val entries = listOf(
        Entry("1.2", "9 déc. 2026", listOf(
            "Calendrier : vue d'un mois complet, sélection de plusieurs jours ou d'une période, modification d'un congé sans le recréer.",
            "Alarme « une fois » : plus de date à saisir, la prochaine occurrence de l'heure est choisie automatiquement.",
            "Écran de réveil entièrement redessiné.",
            "Choix de l'application musicale dans la liste des applications installées + test du lien de playlist.",
            "Journal des sonneries (Paramètres) pour comprendre pourquoi une alarme a sonné ou non.",
            "Mode semaines paires/impaires : affichage des vraies heures, bouton « Même heure partout ».",
            "La notification « prochain réveil » est désactivée par défaut (utilisez le widget).",
        )),
        Entry("1.1", "9 déc. 2026", listOf(
            "Duplication d'alarme.",
            "Congés lus depuis Google Agenda (mots-clés ou agendas entiers).",
            "Playlist YouTube Music / ReVanced : ouverture après l'arrêt ou dès la sonnerie.",
            "Clé de signature fixe : les mises à jour s'installent par-dessus sans désinstaller.",
            "Confirmation avant de quitter une alarme modifiée sans l'enregistrer.",
        )),
        Entry("1.0", "8 déc. 2026", listOf(
            "Première version : alarmes multiples, semaines paires/impaires, jours fériés français, volume progressif, snooze, vibration, extraits musicaux, widget, import/export.",
        )),
    )
}
