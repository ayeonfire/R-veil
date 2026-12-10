package fr.reveil.app.ui

object Changelog {
    data class Entry(val version: String, val date: String, val items: List<String>)

    val entries = listOf(
        Entry("1.4", "10 déc. 2026", listOf(
            "Suppression de l'accès aux notifications (jugé sensible par Google Play Protect) : le lancement de la musique utilise la touche Lecture standard.",
            "L'application devient « Horloge » : réveil + minuteurs + chronomètre (barre de navigation en bas).",
            "Minuteurs multiples qui sonnent même application fermée (même mécanisme fiable que les alarmes).",
            "Chronomètre avec tours, qui continue de tourner application fermée.",
            "Désactiver une alarme récurrente : choix entre « seulement la prochaine fois » et « désactiver complètement ».",
            "Alarmes « une semaine sur deux » : alternance continue, sans la cassure des années à 53 semaines.",
            "Calendrier : congés saisis au jour le jour (toucher, ou appui long puis glisser), filtres par couleur, jours forcés.",
            "Dupliquer une alarme reprend tout, y compris ses exceptions.",
            "Bandeau « prochain réveil » plus compact ; notification du prochain réveil visible écran verrouillé quand il sonne dans moins de 24 h.",
            "Couleurs : couleur d'accent au choix + 4 fonds pour l'écran de réveil.",
            "Fiabilité : déclencheur de secours indépendant 45 s après l'alarme principale, avertissements de batterie faible.",
        )),
        Entry("1.3", "9 déc. 2026", listOf(
            "Rappel du coucher : notification calculée à partir du prochain réveil (sommeil souhaité + temps d'endormissement), affiché aussi sur la carte « Prochain réveil ».",
            "Sauvegarde automatique de la configuration dans un dossier de votre choix, et restauration en un geste.",
            "Sauvegarde Android (Google) activée : alarmes et réglages restaurés après réinstallation.",
            "YouTube Music : liens de playlist convertis en liens de lecture, appui automatique sur Lecture (avec accès aux notifications), test complet du lancement.",
        )),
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
