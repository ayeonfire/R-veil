# Architecture

Une seule application, MVVM léger, packages `fr.reveil.app.*` :
- `model` : données sérialisables (Alarm, CalendarException, AppData…).
- `domain` : logique pure Kotlin, testable sans Android — `NextOccurrence` (planification), `FrenchHolidays`,
  `SnoozePolicy`, `VolumeRamp`, `DataValidator`, `Format`.
- `data` : `AlarmStore` (JSON atomique), `ConfigCodec` (stockage = export = import), `AudioFiles` (copie locale).
- `alarm` : `AlarmScheduler` (AlarmManager), `AlarmReceiver`, `SystemEventsReceiver`, `AlarmService` (lecture),
  `AlarmActivity` (écran de réveil), `NextAlarmDisplay`, `TimerNotifier`, `StopwatchNotifier` (notifications), `Haptics`, `Notifications`.
- `widget` : widget « prochain réveil ». `ui` : écrans Compose, ViewModel, thème.

## Décisions
- **Planification** : `setAlarmClock()` (exempt du mode Doze, icône d'alarme système). `USE_EXACT_ALARM` (réservée aux
  réveils). Une seule fonction `rescheduleAll()` appelée à l'ouverture, au boot, au changement d'heure/fuseau, à la mise
  à jour, et après chaque modification : état toujours recalculé depuis les données, jamais incrémental.
- **Déclenchement** : le récepteur démarre d'abord le service (sonnerie), puis met à jour l'état et reprogramme la
  prochaine occurrence immédiatement. Anti-doublon par `lastFired`.
- **Redémarrage avant déverrouillage** : données dans le stockage « device protected », composants `directBootAware`.
- **Audio** : `MediaPlayer` en `USAGE_ALARM` (Media3 inutile : lecture locale uniquement). Chaîne de secours :
  choix utilisateur → sonnerie système → carillon intégré (WAV embarqué) → vibration seule. Volume progressif via
  `setVolume` du lecteur (gain = niveau², approximation perceptive), sans toucher au volume système, sauf s'il vaut 0.
- **Persistance** : JSON plutôt que Room — volume de données minuscule, export/import identique au stockage,
  moins de dépendances (pas de KSP). Fichier corrompu : mis de côté, jamais écrasé silencieusement.
- **Navigation** : état local simple, sans bibliothèque de navigation.
- **Semaines paires/impaires** : ISO 8601 strict. Les années à 53 semaines (2026) enchaînent deux semaines impaires (53 puis 1).
- **Priorité des règles** : exception « forcer » > exception « ne pas sonner » > jour férié > règle de l'alarme. Exception (1.15) : une alarme « une fois » ignore les « ne pas sonner » généraux (congés, agenda), mais pas ceux qui la visent elle seule.
- **Typographie** : police système (aucune police téléchargée, fonctionne hors ligne).
- **Animations** : repli/dépli élastique des sections, pulsation de confirmation sur l'interrupteur, fondu entre écrans ;
  aucune animation sur l'écran de réveil ; désactivées si les animations système sont coupées.
