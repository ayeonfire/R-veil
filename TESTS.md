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
| 43 | Agenda du jour (tri, journées entières, résumé) | A `HomeAndDayTest` |
| 44 | Sauter / décaler depuis l'accueil, puis annuler | A `undo_restores_the_ring_after_skip_or_postpone`, `undo_keeps_a_change_made_in_between` + M |
| 45 | Afficher un agenda ne coupe aucun réveil | A `showing_a_calendar_never_silences_an_alarm` |
| 46 | Configuration 1.20 relue par la 2.0 | A `config_from_1_20_opens_with_the_new_defaults` + M : installer par-dessus, vérifier réveils et réglages |
| 47 | Calendrier : consulter sans marquer | M : toucher un jour → rien ne change ; « Congé » → l'heure disparaît ; « Normal » → elle revient |
| 48 | Calendrier : plusieurs jours | M : appui long, glisser, puis « Congé » |
| 49 | « Ma journée » | M : autoriser l'agenda, comparer avec Google Agenda, refuser l'autorisation |
| 50 | Ambiances | A `sky_is_dark_enough_for_text_at_any_hour` + M : les trois, en clair et en sombre |
| 51 | Réveil désactivé modifié puis enregistré | M : il reste désactivé |
| 52 | Glisser pour arrêter | A `slide_needs_most_of_the_track` + M : appui bref → continue de sonner ; glissement court → revient ; glissement complet → arrêt ; appui de 2 s → arrêt ; TalkBack, double appui → arrêt |
| 53 | Couleurs et choix des agendas | A `highlighted_event_matches_the_summary` + M : comparer avec Google Agenda |
| 54 | Interrupteurs : écrasement pendant le mouvement | A `switch_thumb_squashes_only_while_moving` + M : fluide, et immobile si les animations sont coupées |
| 55 | Le réveil le plus proche est en haut, même décalé ou relancé | A `closest_ring_comes_first_even_when_postponed` |
| 56 | « demain » devient « aujourd'hui » à minuit | A `day_label_is_rewritten_at_midnight` + M : régler un réveil la veille, lire la notification le matin sans ouvrir l'appli |
| 57 | Agenda sur l'écran de sonnerie | A `ring_screen_keeps_only_what_is_not_over` + M : téléphone verrouillé, événements visibles, boutons à leur place ; absent sur un minuteur ; option coupée → rien |
| 58 | « Alarme dans … » dans la notification | M : le décompte avance, repliée, dépliée et écran verrouillé, en clair et en sombre ; les trois boutons restent |
| 59 | Vérification du soir : rendez-vous trop tôt, jour muet, congés non répétés, avance puis retour | A `EveningCheckTest` + M : régler l'heure proche, créer un rendez-vous avant le réveil → notification ; « Réveil à … » → l'accueil l'affiche ; « Remettre à … » |
| 60 | Raccourcis de minuteur sur l'icône | A `icon_shortcuts_offer_four_useful_durations`, `icon_shortcut_reuses_an_idle_timer_but_never_a_named_or_running_one` + M : appui long sur l'icône → minuteur lancé, notification visible, application non ouverte |
| 61 | Test dans 1 min visible en notification | M : « Tester » → « Alarme dans 0:59 · Test » ; à la sonnerie, le vrai prochain réveil revient ; « Annuler le test » → rien ne sonne |
| 62 | Durées de l'icône au choix | A `chosen_icon_shortcuts_replace_the_automatic_ones` + M : en changer une, revenir à l'accueil du téléphone, appui long → la nouvelle durée apparaît |

## Protocole manuel rapide (Realme)
Paramètres › Faire sonner dans 1 min → verrouiller → doit afficher l'écran plein écran et sonner avec montée du volume.
Puis : alarme à +2 min app fermée (balayée des récentes) ; alarme à +3 min puis redémarrage ; mode avion + fichier local.

## Risque connu
La CI compile et exécute les tests unitaires ; rien n'est vérifié sur un téléphone tant que les scénarios M ne sont pas faits.
