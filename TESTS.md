# Tests

Légende : **A** = test automatisé écrit, non exécuté ici · **M** = manuel sur appareil · aucun test n'a été exécuté.

Les tests unitaires sont dans `app/src/test` et tournent dans la CI (`gradle testDebugUnitTest`, rapport en artefact).

| # | Scénario | Type |
|---|---|---|
| 1 | Alarme unique | A `once_fires_on_date_then_never` |
| 2 | Quotidienne | A `daily` |
| 3 | Hebdomadaire | A `weekly_monday_only` |
| 4-5 | Semaine paire / impaire | A `even_odd_weeks` |
| 6 | Changement d'année (53→1) | A `iso_year_boundary…` |
| 7 | Jour férié | A `easter_and_mobile_holidays`, `skip_holidays_option` |
| 8 | Exception personnalisée | A `custom_skip_period`, `force…`, `yearly…` |
| 9 | Alarmes simultanées | A `several_alarms…` + M |
| 10-11 | Modifier / supprimer | M |
| 12-13 | Snooze et limite | A `snooze_limit_and_sequence`, `keep_ringing…` + M |
| 14 | Volume progressif | A `volume_ramp_*` + M |
| 15-16 | Sonnerie absente / source indisponible | M (chaîne de secours) |
| 17 | Sans Internet | M (mode avion) |
| 18-19 | Téléphone verrouillé / app fermée | M |
| 20 | Redémarrage | M (programmer à +3 min, redémarrer) |
| 21-22 | Heure / fuseau | A `dst_…`, `timezone_…`, `no_double_fire…` + M |
| 23 | Permission refusée | M (bandeau d'alerte + écran Paramètres) |
| 24 | Économie de batterie Realme | M |
| 25 | Import invalide | A `import_rejects_garbage…` |
| 26 | Forme squircle (points sur la superellipse) | A `quarterLiesOnSuperellipseAndJoinsTheEdges` |
| 27 | Playlist comme sonnerie, téléphone **déverrouillé** | M (« Tester comme au réveil », puis alarme à +2 min) |
| 28 | Playlist comme sonnerie, téléphone **verrouillé**, écran éteint | M : la musique doit prendre le relais, sinon la sonnerie du téléphone continue |
| 29 | Playlist en mode avion | M : la sonnerie du téléphone doit reprendre ~6 s après l'arrêt de la musique |
| 30 | Playlist avec « Ne pas déranger » | M : la sonnerie du téléphone reste active |
| 31 | Volume Médias à 0 avant la playlist | M : la musique doit être audible puis le volume revenir à 0 après l'arrêt |
| 32 | Modification groupée | A `onlyChangedSectionsAreCopiedAndTimeNeverMoves` + M |
| 33 | Code hexadécimal | A `acceptsSixHexDigitsWithOrWithoutHash`, `rejectsWrongLengthOrLetters` |
| 34 | Statistiques 7 jours | A `keepsSevenDaysAndAveragesStopTimeAndSnoozes` |
| 35 | Alarme de secours | M : laisser sonner 3 min → volume maximum, sonnerie du téléphone |
| 36 | Lever de soleil (5 min) | M : écran verrouillé, l'écran s'allume 5 min avant et s'éclaircit ; le réveil sonne ensuite normalement |
| 37 | Tuile « Prochain réveil » | M : ajouter la tuile, vérifier l'heure, toucher → confirmation → ignorer |
| 38 | Test depuis une alarme | M : « Tester : sonner dans 1 minute » avec la playlist |
| 39 | Actions des minuteurs | A `TimerActionsTest` |
| 40 | Notification du minuteur | M : lancer 2 min, verrouiller → compte à rebours visible ; Pause / Reprendre / + 1 min ; à la fin, la sonnerie part et la notification disparaît |
| 41 | Notification du chronomètre | M : démarrer, verrouiller → temps visible ; Pause, Tour |
| 42 | Paramètres depuis Minuteur et Chrono | M : roue dentée, puis flèche et geste retour → même onglet |

## Protocole manuel rapide (Realme)
Paramètres › Faire sonner dans 1 min → verrouiller → doit afficher l'écran plein écran et sonner avec montée du volume.
Puis : alarme à +2 min app fermée (balayée des récentes) ; alarme à +3 min puis redémarrage ; mode avion + fichier local.

## Risque connu
La CI compile et exécute les tests unitaires ; rien n'est vérifié sur un téléphone tant que les scénarios M ne sont pas faits.
