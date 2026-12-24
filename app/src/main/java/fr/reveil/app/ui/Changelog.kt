package fr.reveil.app.ui

object Changelog {
    data class Entry(val version: String, val date: String, val items: List<String>)

    val entries = listOf(
        Entry("1.20", "24 déc. 2026", listOf(
            "Paramètres accessibles aussi depuis Minuteur et Chrono ; en les fermant, vous revenez au même onglet.",
        )),
        Entry("1.19", "24 déc. 2026", listOf(
            "Minuteurs : une notification par minuteur, avec le temps restant et l'heure de fin, aussi sur l'écran verrouillé.",
            "Boutons « Pause », « Reprendre », « + 1 min » et « Réinitialiser » sans ouvrir l'application.",
            "Chronomètre : sa notification s'affiche désormais aussi sur l'écran verrouillé.",
            "Toucher une de ces notifications ouvre directement le bon onglet.",
        )),
        Entry("1.18", "24 déc. 2026", listOf(
            "Un bandeau en haut de la liste signale une nouvelle version, avec « Télécharger » et « Plus tard ».",
            "Paramètres › Version et mise à jour : « Vérifier maintenant », et un interrupteur pour désactiver la vérification.",
            "Accès Internet ajouté pour ce seul usage : le réveil sonne toujours sans réseau.",
        )),
        Entry("1.17", "24 déc. 2026", listOf(
            "Lisibilité : textes colorés, boutons, alertes et points du calendrier ont un contraste suffisant, en clair, en sombre et avec vos propres couleurs.",
            "Cartes de réveil plus nettes : semaines paires / impaires en étiquette, compte à rebours sans minutes au-delà d'un jour.",
            "Confirmation avant de supprimer un réveil ou un minuteur en cours, et avant d'effacer tous les congés ou jours forcés.",
            "Boutons principaux tous à la couleur d'accent choisie.",
            "Jours de la semaine plus faciles à toucher ; calendrier, jours et interrupteurs mieux annoncés par TalkBack.",
        )),
        Entry("1.16", "24 déc. 2026", listOf(
            "Notification du prochain réveil à déplier : « Ignorer », « + 15 min » (cette sonnerie seulement) et « Modifier ».",
            "Après « Ignorer », une notification permet de rétablir le réveil jusqu'à son heure.",
            "Écran verrouillé : ces boutons demandent d'abord le déverrouillage (Android 12 et plus).",
            "Relances et sonneries décalées : déclencheur de secours, comme pour les alarmes.",
            "« Ignorer » fonctionne aussi un jour forcé.",
        )),
        Entry("1.15", "24 déc. 2026", listOf(
            "Un réveil « Une fois » sonne désormais même pendant vos congés et les absences de l'agenda.",
            "Alarme activée mais bloquée : la carte, l'écran de modification et le Diagnostic affichent « Ne sonnera pas » avec la raison.",
        )),
        Entry("1.14", "12 déc. 2026", listOf(
            "« Tester : sonner dans 1 minute » dans chaque alarme, avec ses réglages en cours (son, playlist, volume, vibration…).",
            "Alarme de secours : sans arrêt après 3 min (réglable), volume Alarme au maximum, sonnerie du téléphone et vibration forte.",
            "Tuile de réglages rapides « Prochain réveil » : l'heure d'un coup d'œil, toucher pour ignorer (avec confirmation).",
            "Statistiques de réveil sur 7 jours : heure réelle d'arrêt et relances.",
            "Option « Lever de soleil » : l'écran s'éclaircit en couleurs chaudes avant le réveil.",
        )),
        Entry("1.13", "12 déc. 2026", listOf(
            "Sélection multiple › « Modifier les réglages… » : sonnerie, volume progressif, relance, vibration et exceptions changés en une fois (seules les sections modifiées sont appliquées).",
            "Sauvegarde automatique dans le cloud : un fichier dans Google Drive ou OneDrive, mis à jour à chaque modification.",
            "Profils déplacés en bas de la liste des alarmes.",
            "Aperçu du fond de l'écran de réveil : les boutons restent au-dessus de la barre de navigation.",
        )),
        Entry("1.12", "12 déc. 2026", listOf(
            "Réglages par défaut : « Utiliser ces réglages pour les nouvelles alarmes » en bas d'une alarme ; résumé et retour aux réglages d'origine dans Paramètres.",
            "Couleurs : saisie directe d'un code hexadécimal (#RRGGBB) dans chaque sélecteur.",
            "Aperçu du fond de l'écran de réveil : les boutons du bas ne passent plus sous la barre de navigation.",
        )),
        Entry("1.11", "12 déc. 2026", listOf(
            "Playlist : option « Lecture aléatoire » (commence par un titre tiré au hasard).",
            "La playlist démarre toujours dès la sonnerie : l'option « après l'arrêt » est supprimée.",
            "L'écran de l'alarme indique quelle application lira la playlist, ou prévient si aucune n'est installée.",
            "Sécurité : nouvelle clé de signature, gardée dans les secrets GitHub (réinstallation unique nécessaire).",
        )),
        Entry("1.10", "12 déc. 2026", listOf(
            "Playlist dès la sonnerie : plus de carillon avant la musique. Le téléphone vibre et laisse 8 s à la playlist ; sans musique, la sonnerie démarre.",
            "En « Ne pas déranger », la sonnerie démarre tout de suite comme avant.",
        )),
        Entry("1.9", "12 déc. 2026", listOf(
            "Playlist : le réveil attend que YouTube Music ait fini de charger au lieu d'ouvrir aussi le lien (les deux demandes coupaient la lecture).",
            "Playlist : un changement de titre a jusqu'à 20 s avant que la sonnerie reprenne ; le journal indique ce que joue YouTube Music.",
            "Paramètres › Version et mise à jour : télécharge la dernière version publiée sur GitHub (Horloge.apk).",
        )),
        Entry("1.8", "12 déc. 2026", listOf(
            "Playlist YouTube Music / ReVanced comme sonnerie : connexion directe au lecteur (sans écran déverrouillé quand l'application l'accepte), puis lien en secours.",
            "La sonnerie du téléphone se coupe seulement quand la musique sort vraiment, et reprend si la musique s'arrête (réseau, erreur).",
            "Le volume Médias suit la montée du volume de l'alarme pendant la playlist, puis revient à sa valeur.",
            "« Tester comme au réveil » suit exactement le chemin de la sonnerie et dit ce qui a fonctionné.",
            "Nouvelle identité squircle : cartes, boutons, champs, dialogues et widget aux coins superelliptiques.",
        )),
        Entry("1.7", "10 déc. 2026", listOf(
            "Couleur du fond de l'application au choix (pastilles, créateur de couleur, couleurs enregistrées) et fond « Perso » pour l'écran de réveil.",
            "L'APK s'appelle Horloge-<version>-debug.apk (le numéro de version est dans le nom).",
            "Interface retravaillée : cartes d'alarme avec pastilles de jours et prochain déclenchement, état vide illustré, en-tête de modification de l'alarme, sections avec icônes, minuteurs en anneau.",
        )),
        Entry("1.6", "10 déc. 2026", listOf(
            "Écran Diagnostic : autorisations, alarmes réellement enregistrées dans le système, cohérence avec la prochaine alarme du téléphone, volume, batterie, derniers événements, tests en un geste (10 s ou 1 min) et reprogrammation.",
            "L'alerte d'autorisations manquantes ouvre directement l'écran système concerné (et propose le Diagnostic).",
            "Toucher le bandeau « Prochain réveil » fait défiler jusqu'à l'alarme concernée et l'entoure d'un cadre.",
            "Fonds d'écran du réveil : vignettes et aperçu plein écran (Nuit, Aube, Forêt, Noir).",
            "Couleurs d'accent : la liste passe à la ligne (plus de débordement), création d'une couleur (teinte, intensité, luminosité) et enregistrement de vos couleurs.",
            "Profils : groupes d'alarmes (ex. Semaine travaillée, Vacances) appliqués d'un geste ; création depuis une sélection ou les alarmes actives.",
            "Notification du prochain réveil : bouton « Ignorer » quand l'alarme (ou la relance) est dans moins de 15 min (réglable) ; saute uniquement cette sonnerie.",
            "Notification du chronomètre pendant qu'il tourne, avec boutons Pause / Tour / Reprendre / Réinitialiser.",
        )),
        Entry("1.5", "10 déc. 2026", listOf(
            "L'APK s'appelle désormais Horloge-debug.apk.",
            "Alarmes triées du réveil le plus proche (en haut) au plus lointain (en bas).",
            "Appui long sur une alarme : sélection multiple (activer, désactiver, dupliquer, supprimer).",
            "Sonneries : téléphone, carillon intégré, fichier audio ou playlist. La playlist n'est lancée que si « Playlist » est la source choisie.",
            "Écoute de la montée du volume sans enregistrer l'alarme.",
            "Minuteurs : durées de démarrage rapide personnalisables et sonnerie au choix.",
            "Chronomètre : signal sonore (une fois ou répété) avec sonnerie au choix, même application fermée.",
            "Sauvegarde : bouton « Envoyer vers… » compatible OneDrive (liste de partage Android).",
            "Calendrier : le fond coloré n'indique que les jours marqués à la main ; les jours couverts par une exception avancée ont un contour.",
        )),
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
