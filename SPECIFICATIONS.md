# État des fonctionnalités (écrit, non compilé, non testé sur appareil)

| Fonction | Statut |
|---|---|
| Alarmes multiples, nom, activer/modifier/supprimer | Implémenté |
| Modes : une fois, hebdomadaire, paire/impaire ISO (heure par jour), dates précises | Implémenté |
| Jours fériés français (mobiles inclus, Alsace-Moselle, DOM), option par alarme | Implémenté |
| Congés, périodes, exclusions, récurrence annuelle, forçage ; prochaine date réelle affichée | Implémenté |
| Fiabilité : setAlarmClock, boot, heure/fuseau, plein écran, service, direct boot | Implémenté (à valider sur appareil) |
| Sources : sonnerie système, carillon intégré, fichier local (copié) | Implémenté |
| Extrait début/fin, boucle, préécoute | Implémenté |
| OneDrive | **Partiel** : via le sélecteur de fichiers Android (copie locale). Pas de Microsoft Graph. |
| YouTube Music ReVanced | **Partiel** : comme sonnerie, connexion directe au lecteur (`MediaBrowser`, API publique Android) puis lien et touche « Lecture » en repli ; la sonnerie du téléphone joue jusqu'à ce que la musique sorte vraiment et reprend si elle s'arrête. Le succès dépend de l'application musicale (non garanti, à vérifier avec « Tester comme au réveil »). La playlist démarre toujours dès la sonnerie (8 s de délai sous vibration avant la sonnerie de secours) ; lecture aléatoire en option. |
| Volume progressif (linéaire, douce, accélérée, personnalisée) + aperçu courbe + test | Implémenté |
| Snooze (durée, nombre, comportement après la dernière) | Implémenté ; B = « sonne jusqu'à l'arrêt », A = arrêt auto après le délai réglé |
| Vibration : off / on / suit le volume, 4 motifs | Implémenté. « Synchronisée » = intensité suivant le volume, pas le rythme musical |
| Écran de réveil plein écran, relance et arrêt | Implémenté |
| Prochain réveil : carte, notification à compte à rebours système, widget | Implémenté. Pas de widget d'écran verrouillé |
| Calendrier 28 jours (parité, fériés, exceptions) | Implémenté (liste, pas de grille mensuelle) |
| Thème clair/sombre/auto, palette officielle | Implémenté |
| Export/import JSON validé, sauvegarde avant import | Implémenté |
| Écran de réglages, permissions, guide Realme | Implémenté |

Hypothèses : minSdk 27, compileSdk/targetSdk 35 (fonctionne sur Android 16), APK signé en clé de débogage (usage personnel).

## Ajouts version 1.4 (Horloge)
| Fonction | Statut |
|---|---|
| Minuteurs multiples (setAlarmClock, sonnent application fermée), notification à compte à rebours (1.19) | Implémenté, à valider sur appareil |
| Chronomètre avec tours (heure réelle, continue application fermée) | Implémenté, avec notification (1.19 : aussi sur l'écran verrouillé) |
| Désactivation « prochaine occurrence seulement » ou complète | Implémenté |
| « Une semaine sur deux » à alternance continue | Implémenté |
| Congés au jour le jour (toucher / appui long + glisser), jours forcés, filtres de points | Implémenté |
| Duplication complète (réglages + exceptions propres à l'alarme) | Implémenté |
| Couleur d'accent, 4 fonds d'écran de réveil | Implémenté |
| Notification prochain réveil ≤ 24 h, visible écran verrouillé | Implémenté (dépend du réglage « écran verrouillé » de Realme UI) |
| Déclencheur de secours à +45 s, avertissements de batterie faible | Implémenté |
| Alarmes 100 % locales ; Internet (1.18) sert uniquement à lire le numéro de la dernière version | `UpdateChecker.kt`, désactivable |
| Widget d'écran verrouillé | Non faisable : non proposé par Android pour les téléphones |

## Refonte 2.0
| Fonction | Statut |
|---|---|
| Accueil : prochain réveil, sauter / décaler avec annulation, raison d'un jour silencieux (réveils seulement, les minuteurs restent dans leur onglet) | Implémenté, à valider sur appareil |
| « Ma journée » : agenda du téléphone en lecture seule (accueil, calendrier, page dédiée, écran de sonnerie en 2.2) | Implémenté, à valider sur appareil. Choix des agendas distinct de ceux qui coupent les réveils |
| Calendrier : consulter, puis Normal / Congé / Forcer sur un ou plusieurs jours | Implémenté. Les filtres de points disparaissent : l'heure du réveil remplace les points |
| Jours sans réveil réunis sur une page ; paramètres en huit lignes | Implémenté |
| Ambiances Épurée, Aube, Classique | Implémenté. Police Figtree (licence OFL, `LICENSE-Figtree.txt`), sauf sur l'écran de sonnerie |
| Glisser pour arrêter un réveil, ou maintenir 2 s ; « Arrêter » reste dans la notification | Implémenté, essayé sur téléphone simulé, à valider sur appareil |
| Vérification du soir (2.3) : rendez-vous trop tôt, jour sans réveil ; prévient sans rien modifier | Implémenté, à valider sur appareil |
| Minuteur depuis l'icône (2.3) | Implémenté, à valider sur appareil |
| Agendas affichés au choix, pastille à leur couleur | Implémenté |
| Journée affichée après l'arrêt du réveil | **À faire** |
