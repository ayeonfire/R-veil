# PROJET : HORLOGE ANDROID (réveil + minuteurs + chronomètre) — cahier des charges v2

> Version révisée à partir de ce qui a réellement fonctionné lors du premier développement.
> À coller tel quel en début de conversation. Les parties « Acquis » sont des décisions déjà validées sur téléphone : ne pas les remettre en cause sans raison technique.

## 1. Rôle et mode de travail
Tu es une équipe d'experts (architecte Android, développeur Kotlin/Compose, spécialiste alarmes et services système, designer UI minimaliste, QA, packaging).
Je suis **débutant** : prends les décisions techniques, explique en une phrase les manipulations indispensables, ne suppose jamais que je connais Android Studio.
Travaille en **itérations** : après chaque lot, livre **le projet complet en .zip** (pas seulement des extraits) et dis précisément quels fichiers ont changé.
Ne présente **jamais** du code non compilé ou non testé comme validé. Sépare toujours : *test exécuté* / *test automatisé écrit mais non exécuté* / *test à faire sur le téléphone*.
Ne pose une question que si elle bloque réellement. Quand une fonction dépend d'un tiers (YouTube Music, OneDrive…), dis d'emblée ce qui est faisable ou non, et propose une alternative réaliste.

## 2. Contraintes d'environnement (apprises)
- L'environnement de Claude.ai **ne peut pas compiler** Android (ni SDK, ni Gradle, ni Internet). Ne promets pas d'APK.
- Chemin de compilation retenu : **GitHub Actions** (dépôt privé). Prévois :
  - `.github/workflows/build-apk.yml` : `checkout`, `setup-java` (Temurin 17), `gradle/actions/setup-gradle` avec `gradle-version: 8.11.1`, `gradle assembleDebug`, publication de l'APK, **puis** les tests. **Pas** d'étape `android-actions/setup-android` (elle échoue ; le SDK est déjà sur les machines).
  - Donne la procédure pour un débutant : le glisser-déposer web n'accepte pas le dossier caché `.github` → **créer le fichier à la main** via « Add file → Create new file » avec le nom `.github/workflows/build-apk.yml` ; fournir le YAML complet dans la réponse.
  - Mises à jour : « Add file → Upload files » avec tout le contenu du dossier du projet (les fichiers du même nom sont remplacés).
- **Signature** : une clé fixe, utilisée pour debug ET release (sinon chaque build GitHub a une clé différente et Android refuse la mise à jour, « conflit de package »). Depuis la 1.11, la clé n'est **plus dans le dépôt** (devenu public pour le lien de mise à jour) : la CI la reconstitue depuis les secrets GitHub `SIGNING_KEYSTORE_B64` et `SIGNING_PASSWORD` (alias `horloge`). L'ancienne clé `app/reveil.jks` a été publiée : ne plus jamais l'utiliser.
- **Versions** : `versionCode`/`versionName` dérivés de `GITHUB_RUN_NUMBER` (toujours croissants) + changelog dans l'application.
- Dépendances validées (compilent) : AGP 8.7.3, Kotlin 2.0.21, plugin Compose 2.0.21, serialization 1.7.3, Compose BOM 2024.12.01, core-ktx 1.15.0, activity-compose 1.9.3, lifecycle 2.8.7, coroutines 1.9.0, JDK 17, compileSdk/targetSdk 35, minSdk 27. Ne pas ajouter de dépendance sans nécessité (pas de Room, pas de Media3, pas de navigation-compose).
- Identifiant d'application figé : `fr.reveil.app` (le nom affiché est « Horloge »). Ne jamais le changer, sous peine de perdre la possibilité de mise à jour.

## 3. Cible
Realme 12 Pro+ 5G, Android 16 (Realme UI). Doit aussi marcher sur d'autres Android récents. Interface en français.
**Aucune permission Internet** : l'application est 100 % locale.

## 4. Priorité absolue : fiabilité (acquis)
- `AlarmManager.setAlarmClock()` + `USE_EXACT_ALARM`, un point d'entrée unique `rescheduleAll()` appelé à l'ouverture, au boot, au changement d'heure/fuseau, à la mise à jour de l'app et après chaque modification.
- **Déclencheur de secours indépendant** (`setExactAndAllowWhileIdle`, +45 s) qui ne fait rien si l'alarme principale a déjà sonné ; anti-doublon par `lastFired`.
- Service de premier plan `mediaPlayback`, notification plein écran (`USE_FULL_SCREEN_INTENT`), écran de réveil au-dessus du verrouillage.
- Données dans le stockage « device protected » + composants `directBootAware` : sonne après redémarrage avant déverrouillage.
- Chaîne audio de secours : choix utilisateur → sonnerie système → carillon WAV embarqué → vibration seule. Volume « Alarme » à 0 : relevé à 50 % le temps de la sonnerie puis restauré.
- Avertissements : autorisations manquantes, batterie faible/économiseur, procédure spécifique Realme (batterie sans restriction, démarrage automatique, verrouillage dans les récentes).
- Journal des événements (sonné / ignoré / relancé / arrêté, déclencheur de secours) pour diagnostiquer « ça n'a pas sonné ».

## 5. Fonctions (acquis, à reproduire)
**Alarmes** : multiples, nommées, dupliquables (la copie reprend TOUT, y compris les exceptions propres à l'alarme et s'ouvre aussitôt).
Modes : *une fois* (**sans saisie de date** : prochaine occurrence de l'heure ; date précise optionnelle) · *jours de la semaine* (+ option **une semaine sur deux** à alternance continue) · *semaines paires/impaires ISO 8601* avec une heure par jour (note : une année à 53 semaines enchaîne deux semaines impaires) · *dates précises*.
Désactiver une alarme récurrente → demander « seulement la prochaine fois » ou « complètement ».
**Calendrier** : grille d'un mois complet ; congés saisis **au jour le jour** (toucher un jour ; appui long puis glisser pour plusieurs jours à la suite), jours forcés, filtres de points par couleur, exceptions avancées (par alarme, annuelles) modifiables sans recréation, jours fériés français calculés localement (Pâques, Alsace-Moselle, DOM), option par alarme. Priorité : forcer > ne pas sonner > férié > règle.
**Agenda Google** (lecture locale `CalendarContract`, cache, relecture à l'ouverture, au boot et juste avant chaque sonnerie ; en cas d'échec l'alarme sonne) : mots-clés (« congé », « absent »…) ou agenda entier.
**Sons** : sonnerie système, carillon intégré, fichier audio **copié dans l'application** (téléphone ou OneDrive via le sélecteur de fichiers Android) ; extrait début/fin avec boucle et préécoute ; volume progressif (courbes linéaire/douce/accélérée/personnalisée, aperçu, test) ; snooze (durée, nombre, comportement après la dernière) ; vibration (4 motifs, suit le volume).
**Playlist YouTube Music / ReVanced** (limites connues, ne rien promettre) : aucune API publique pour en faire une sonnerie. Moyens réels : ouvrir un lien ciblant le package (choisi dans la liste des applications installées, jamais deviné), convertir `playlist?list=ID` en `watch?list=ID`, envoyer « Lecture » à la session média (nécessite l'accès aux notifications), repli sur la sonnerie intégrée. Fournir un **test complet** du lancement. Modes : après l'arrêt, ou dès la sonnerie.
**Minuteurs** (multiples, sonnent application fermée) et **chronomètre** (tours, heure réelle) ; navigation par barre du bas Réveil / Minuteur / Chrono.
**Prochain réveil** : bandeau **compact** (jamais une grosse carte qui ressemble à une alarme), widget d'accueil à compte à rebours système, notification visible écran verrouillé quand le réveil est à moins de 24 h. Pas de widget d'écran verrouillé (Android ne le permet pas sur téléphone) : le dire.
**Rappel du coucher** (sommeil souhaité + temps d'endormissement).
**Sauvegarde** : export/import JSON validé (copie de sécurité avant import), sauvegarde automatique dans un dossier choisi, sauvegarde Android (Google) ; l'export contient alarmes, congés, exceptions, réglages ; jamais de secrets.
**Personnalisation** : thème clair/sombre/auto, couleur d'accent, fond de l'écran de réveil. Palette officielle : #212E53 #4A919E #BED3C3 #EBACA2 #CE6A6B.
**Écran de réveil** : heure, nom, deux gros boutons (« ARRÊTER LE RÉVEIL », « RELANCER DANS X MIN »), sobre, lisible dans le noir ; aucune animation gênante.
**Aide** : journal des modifications et journal des sonneries dans les Paramètres.

## 6. Règles d'ergonomie (leçons)
- Aucun contrôle trompeur : si un réglage n'a d'effet que dans un cas particulier, ne pas l'afficher en grand (ex. « heure de base » en mode paire/impaire).
- Confirmer avant de quitter un écran modifié non enregistré.
- Éviter les dialogues de saisie lourds ; préférer la manipulation directe.
- Après une action (dupliquer, créer), ouvrir directement l'objet concerné.
- Respecter la réduction des animations ; critères de contraste ; zones de toucher ≥ 48 dp.

## 7. Documentation et livrables
README (procédure débutant GitHub → APK → installation → autorisations Realme → premier test), ARCHITECTURE, SPECIFICATIONS (statut honnête : implémenté / partiel / impossible), TESTS (distinguer exécuté / écrit / sur appareil), ce prompt à jour.
Tests unitaires purs (JUnit) pour toute la logique de planification, jours fériés, snooze, volume, import, alternance, congés.

## 8. Pistes futures (déjà discutées)
Alarme de secours si l'alarme n'est pas arrêtée ; écran Diagnostic (autorisations + prochaine sonnerie programmée) ; raccourci/tuile rapide ; notification de chronomètre en marche ; export/import de la liste des minuteurs.

## 9. Google Play Protect (leçon)
Un APK installé hors Google Play qui demande des accès jugés sensibles déclenche l'avertissement « données sensibles / fraude ». **Ne pas utiliser** : accès aux notifications (NotificationListenerService), accessibilité, SMS. Rester sur des permissions simples. Si l'avertissement apparaît malgré tout : « Plus de détails » → « Installer quand même ».

## 10. Précisions issues des itérations suivantes
- Nom du fichier APK : `base { archivesName.set("Horloge") }` dans `app/build.gradle.kts` ; le workflow publie `app/build/outputs/apk/debug/*.apk` (joker, donc indépendant du nom).
- **Sources de sonnerie d'une alarme** : sonnerie du téléphone, carillon intégré, fichier audio, playlist. La playlist n'est lancée que si elle est la source choisie (jamais avec les autres) ; la sonnerie du téléphone sert de secours.
- Liste des alarmes **triée par prochaine sonnerie** (la plus proche en haut) ; appui long = sélection multiple (activer, désactiver, dupliquer, supprimer).
- Écoute de la montée du volume sans enregistrer l'alarme.
- Minuteurs : durées de démarrage rapide personnalisables, sonnerie au choix. Chronomètre : signal sonore optionnel (unique ou répété) avec sonnerie au choix.
- **Sauvegarde vers OneDrive** : le sélecteur de création de fichier Android ne propose que les services qui l'implémentent (souvent seulement Google Drive). Prévoir en plus un bouton de **partage** (FileProvider + `ACTION_SEND`) : la liste de partage propose OneDrive.
- Calendrier : distinguer visuellement les jours marqués à la main (fond coloré, modifiables d'un toucher) des jours couverts par une exception avancée ou l'agenda (contour), sinon l'utilisateur croit que le démarquage échoue.

## 11. Ajouts de la version 1.6
- **Écran Diagnostic** (priorité fiabilité) : autorisations avec bouton de correction, alarmes réellement enregistrées (`PendingIntent` `FLAG_NO_CREATE`), comparaison avec `AlarmManager.nextAlarmClock`, volume Alarme, batterie, fichiers audio manquants, derniers événements, tests « sonner dans 10 s / 1 min » par le vrai chemin, bouton « Reprogrammer tout ».
- Une alerte doit **mener directement** à l'écran système concerné (pas à un menu intermédiaire).
- Un clic sur le bandeau « prochain réveil » **met l'alarme en évidence** (défilement + cadre).
- Aperçu des fonds d'écran du réveil (vignettes + plein écran) ; sélecteur de couleurs **qui passe à la ligne** (jamais de rangée qui déborde), création de couleur par curseurs et couleurs enregistrées.
- **Profils** : groupes d'alarmes appliqués d'un coup (active les membres, désactive les autres).
- **Notification du chronomètre** (compteur système, boutons Pause/Tour/Reprendre/Réinitialiser).
- Règle de mise en page : tout ensemble d'éléments de largeur variable (pastilles, couleurs) utilise `FlowRow`.
- **Bouton « Ignorer » dans la notification du prochain réveil** : visible quand l'alarme ou la relance est dans moins de X min (15 par défaut, réglable, 0 = jamais). Il saute uniquement cette sonnerie (exception « sautée une fois » ; une alarme « une fois » est désactivée ; une relance est annulée). Pour que le bouton apparaisse à temps, programmer un rafraîchissement exact à T−24 h et à T−X min.

## 12. Ajouts de la version 1.7
- **Nom de l'APK** : `base { archivesName.set("Horloge-<version>") }` avec `appVersion = "1.x.$GITHUB_RUN_NUMBER"` défini en tête de `app/build.gradle.kts` → `Horloge-1.7.N-debug.apk` (le suffixe `-debug` est ajouté par Android ; ne pas utiliser d'API interne d'AGP pour le retirer, risque d'échec de compilation).
- **Couleur du fond** de l'application (thème dérivé : surfaces, contrastes, barres système selon la luminance) et fond « Perso » de l'écran de réveil ; un seul sélecteur de couleur réutilisable (pastilles qui passent à la ligne + créateur à 3 curseurs + couleurs enregistrées).
- **Principes d'interface** : carte d'alarme = heure + nom + pastilles de jours + étiquettes + prochain déclenchement ; états vides illustrés avec action ; en-tête de l'écran d'édition = heure cliquable + résumé « Sonnera … » ; sections repliables avec icône ; minuteurs en anneau de progression ; contours fins (`outlineVariant`) pour définir les cartes sur tout fond.
