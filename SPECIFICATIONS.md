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
| YouTube Music ReVanced | **Partiel** : lien de playlist ouvert après l'arrêt. Impossible comme sonnerie (pas d'API publique, lancement en arrière-plan restreint par Android). |
| Volume progressif (linéaire, douce, accélérée, personnalisée) + aperçu courbe + test | Implémenté |
| Snooze (durée, nombre, comportement après la dernière) | Implémenté ; B = « sonne jusqu'à l'arrêt », A = arrêt auto après le délai réglé |
| Vibration : off / on / suit le volume, 4 motifs | Implémenté. « Synchronisée » = intensité suivant le volume, pas le rythme musical |
| Écran de réveil plein écran, 2 gros boutons | Implémenté |
| Prochain réveil : carte, notification à compte à rebours système, widget | Implémenté. Pas de widget d'écran verrouillé |
| Calendrier 28 jours (parité, fériés, exceptions) | Implémenté (liste, pas de grille mensuelle) |
| Thème clair/sombre/auto, palette officielle | Implémenté |
| Export/import JSON validé, sauvegarde avant import | Implémenté |
| Écran de réglages, permissions, guide Realme | Implémenté |

Hypothèses : minSdk 27, compileSdk/targetSdk 35 (fonctionne sur Android 16), APK signé en clé de débogage (usage personnel).
