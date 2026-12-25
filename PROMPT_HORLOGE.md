# PROJET : HORLOGE ANDROID (réveil + minuteurs + chronomètre) — cahier des charges v3

> Version révisée à partir de ce qui a réellement fonctionné (v3 : itérations 1.8 à 1.12, testées sur le Realme le 12 déc. 2026).
> À coller tel quel en début de conversation. Les parties « Acquis » sont des décisions déjà validées sur téléphone : ne pas les remettre en cause sans raison technique.

## 1. Rôle et mode de travail
Tu es une équipe d'experts (architecte Android, développeur Kotlin/Compose, spécialiste alarmes et services système, designer UI minimaliste, QA, packaging).
Je suis **débutant** : prends les décisions techniques, explique en une phrase les manipulations indispensables, ne suppose jamais que je connais Android Studio.
Travaille en **itérations** : après chaque lot, livre **le projet complet en .zip** (pas seulement des extraits) et dis précisément quels fichiers ont changé.
Ne présente **jamais** du code non compilé ou non testé comme validé. Sépare toujours : *test exécuté* / *test automatisé écrit mais non exécuté* / *test à faire sur le téléphone*.
Ne pose une question que si elle bloque réellement. Quand une fonction dépend d'un tiers (YouTube Music, OneDrive…), dis d'emblée ce qui est faisable ou non, et propose une alternative réaliste.

## 2. Contraintes d'environnement (apprises)
- L'environnement de Claude **ne peut pas compiler** Android localement (ni SDK, ni dépôts Maven). Ne promets pas d'APK sans CI.
- **Mais** quand le dépôt GitHub `ayeonfire/R-veil` est relié à la session, Claude clone, pousse, lance la CI (`gh workflow run`), suit le build et lit les erreurs (`gh run view --log-failed`) : la compilation est alors **réellement vérifiée**. Méthode retenue : branche `claude/...` → build manuel sur la branche → fusion sur `main` seulement si vert. Claude ne peut ni lire/écrire les secrets GitHub, ni supprimer de branche : l'utilisateur le fait.
- Chemin de compilation retenu : **GitHub Actions**. Le dépôt est **public** (nécessaire au lien de mise à jour sans connexion). Prévois :
  - `.github/workflows/build-apk.yml` : `checkout`, `setup-java` (Temurin 17), `gradle/actions/setup-gradle` avec `gradle-version: 8.11.1`, reconstitution de la clé depuis les secrets, `gradle assembleDebug`, publication de l'APK (artifact), **puis** les tests, **puis** (sur `main` seulement) une **Release GitHub** `v<version>` contenant `Horloge.apk` (`gh release create`, `permissions: contents: write`). **Pas** d'étape `android-actions/setup-android` (elle échoue ; le SDK est déjà sur les machines).
  - Déclenchement : `push` sur `main` + `workflow_dispatch` (pour tester une branche).
  - Donne la procédure pour un débutant : le glisser-déposer web n'accepte pas le dossier caché `.github` → **créer le fichier à la main** via « Add file → Create new file » avec le nom `.github/workflows/build-apk.yml` ; fournir le YAML complet dans la réponse.
  - Mises à jour : « Add file → Upload files » avec tout le contenu du dossier du projet (les fichiers du même nom sont remplacés).
- **Signature** : une clé fixe, utilisée pour debug ET release (sinon chaque build GitHub a une clé différente et Android refuse la mise à jour, « conflit de package »). Depuis la 1.11, la clé n'est **plus dans le dépôt** (devenu public pour le lien de mise à jour) : la CI la reconstitue depuis les secrets GitHub `SIGNING_KEYSTORE_B64` et `SIGNING_PASSWORD` (alias `horloge`). L'ancienne clé `app/reveil.jks` a été publiée : ne plus jamais l'utiliser.
- **Versions** : `versionCode`/`versionName` dérivés de `GITHUB_RUN_NUMBER` (toujours croissants) + changelog dans l'application.
- Dépendances validées (compilent) : AGP 8.7.3, Kotlin 2.0.21, plugin Compose 2.0.21, serialization 1.7.3, Compose BOM 2024.12.01, core-ktx 1.15.0, activity-compose 1.9.3, lifecycle 2.8.7, coroutines 1.9.0, JDK 17, compileSdk/targetSdk 35, minSdk 27. Ne pas ajouter de dépendance sans nécessité (pas de Room, pas de Media3, pas de navigation-compose).
- Identifiant d'application figé : `fr.reveil.app` (le nom affiché est « Horloge »). Ne jamais le changer, sous peine de perdre la possibilité de mise à jour.

## 3. Cible
Realme 12 Pro+ 5G, Android 16 (Realme UI). Doit aussi marcher sur d'autres Android récents. Interface en français.
**Internet réservé à un seul usage** (décision de l'utilisateur, 1.18) : lire le numéro de la dernière version sur GitHub (`UpdateChecker`). Les alarmes restent 100 % locales. Le téléchargement passe par le **navigateur** (voir §13), jamais par l'application.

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
**Playlist YouTube Music / ReVanced** (**fonctionne, validé sur téléphone verrouillé en 1.10**) : voir §13 pour le mécanisme exact. En résumé : connexion `MediaBrowser` au lecteur (API publique Android, celle d'Android Auto), `playFromUri(watch?list=ID)`, la sonnerie du téléphone sert de filet de sécurité. **Un seul mode : dès la sonnerie** (le mode « après l'arrêt » a été supprimé à la demande de l'utilisateur). Lecture aléatoire en option. Fournir un **test complet** (« Tester comme au réveil ») qui suit le même chemin que la vraie sonnerie.
**Minuteurs** (multiples, sonnent application fermée) et **chronomètre** (tours, heure réelle) ; navigation par barre du bas Réveil / Minuteur / Chrono.
**Prochain réveil** : bandeau **compact** (jamais une grosse carte qui ressemble à une alarme), widget d'accueil à compte à rebours système, notification visible écran verrouillé quand le réveil est à moins de 24 h. Pas de widget d'écran verrouillé (Android ne le permet pas sur téléphone) : le dire.
**Rappel du coucher** (sommeil souhaité + temps d'endormissement).
**Sauvegarde** : export/import JSON validé (copie de sécurité avant import), sauvegarde automatique dans un dossier choisi, sauvegarde Android (Google) ; l'export contient alarmes, congés, exceptions, réglages ; jamais de secrets.
**Personnalisation** : thème clair/sombre/auto, couleur d'accent, fond de l'écran de réveil. Palette officielle : #212E53 #4A919E #BED3C3 #EBACA2 #CE6A6B.
**Écran de réveil** : heure, nom, un gros bouton « RELANCER DANS X MIN » et un rail « Glisser pour arrêter » (ou maintenir 2 s), sobre, lisible dans le noir ; aucune animation gênante.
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
Un APK installé hors Google Play qui demande des accès jugés sensibles déclenche l'avertissement « données sensibles / fraude ». **Ne pas utiliser** : accès aux notifications (NotificationListenerService), accessibilité, SMS, installation de paquets (`REQUEST_INSTALL_PACKAGES`). Rester sur des permissions simples. Le pilotage de YouTube Music par `MediaBrowser` n'exige **aucune** permission (l'ancien `MediaAccessService` a été supprimé). Si l'avertissement apparaît malgré tout : « Plus de détails » → « Installer quand même ».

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
- **Bouton « Ignorer » dans la notification du prochain réveil** : visible quand l'alarme ou la relance est dans moins de X min (remplacé en 1.16 : toujours présent en dépliant). Il saute uniquement cette sonnerie (exception « sautée une fois » ; une alarme « une fois » est désactivée ; une relance est annulée). Pour que le bouton apparaisse à temps, programmer un rafraîchissement exact à T−24 h et à T−X min.

## 12. Ajouts de la version 1.7
- **Nom de l'APK** : `base { archivesName.set("Horloge-<version>") }` avec `appVersion = "1.x.$GITHUB_RUN_NUMBER"` défini en tête de `app/build.gradle.kts` → `Horloge-1.7.N-debug.apk` (le suffixe `-debug` est ajouté par Android ; ne pas utiliser d'API interne d'AGP pour le retirer, risque d'échec de compilation).
- **Couleur du fond** de l'application (thème dérivé : surfaces, contrastes, barres système selon la luminance) et fond « Perso » de l'écran de réveil ; un seul sélecteur de couleur réutilisable (pastilles qui passent à la ligne + créateur à 3 curseurs + couleurs enregistrées).
- **Principes d'interface** : carte d'alarme = heure + nom + pastilles de jours + étiquettes + prochain déclenchement ; états vides illustrés avec action ; en-tête de l'écran d'édition = heure cliquable + résumé « Sonnera … » ; sections repliables avec icône ; minuteurs en anneau de progression ; contours fins (`outlineVariant`) pour définir les cartes sur tout fond.

## 13. Ajouts et leçons des versions 1.8 à 1.12 (12 déc. 2026)

### Playlist comme vraie sonnerie (acquis, validé sur téléphone)
- **Ce qui marche** : `MediaBrowser` (framework, sans dépendance) vers le service `android.media.browse.MediaBrowserService` du package choisi → `MediaController` → `transportControls.playFromUri("https://music.youtube.com/watch?list=ID")`. ReVanced **accepte** la connexion et lance la playlist **écran verrouillé, écran éteint**, en ~1 à 3 s. Manifeste : `<queries>` avec les deux packages YouTube Music + l'intent `android.media.browse.MediaBrowserService`.
- **Ce qui ne marche pas** écran verrouillé : ouvrir le lien (`ACTION_VIEW`) — l'activité de l'appli musicale ne démarre qu'après déverrouillage. Ne sert plus que de repli si la connexion directe est refusée.
- **Piège découvert** : envoyer une seconde demande (lien) pendant que le lecteur charge **coupe** la lecture. Toujours lire `playbackState` : en `PLAYING`/`BUFFERING`/`CONNECTING`/`SKIPPING_*`, attendre, ne rien renvoyer.
- **Déroulé de la sonnerie** : vibration immédiate ; la sonnerie du téléphone attend **8 s** (`MUSIC_GRACE_MS`) ; dès que `AudioManager.isMusicActive` (après 1 s), la musique « prend le relais » ; si elle se tait > 6 s (20 s si le lecteur dit charger), la sonnerie reprend ; « Ne pas déranger » actif → sonnerie immédiate et pas de relais (le son des médias peut y être coupé).
- Volume **Médias** piloté par la montée du volume de l'alarme (jamais 0), restauré à l'arrêt. Focus audio de l'alarme **libéré** avant de lancer la musique.
- **Lecture aléatoire** : commande `sendCustomAction("android.support.v4.media.session.action.SET_SHUFFLE_MODE", ARGUMENT_SHUFFLE_MODE=1)` (celle qu'envoie `MediaControllerCompat.setShuffleMode`) puis `skipToQueueItem` d'un élément tiré au hasard dans `controller.queue` (sinon `skipToNext`).
- **Choix de l'application** : Paramètres › Application musicale ; détection auto ReVanced puis officielle ; une appli choisie puis désinstallée → retour à la détection ; aucune appli → avertissement rouge dans l'alarme, et la sonnerie du téléphone sonne.
- **Journal** : chaque étape est écrite (« Connexion directe acceptée », « Après la demande directe : lecture · <titre> », « la musique a pris le relais », « Aléatoire : titre X sur N », « retour à la sonnerie »). C'est ce journal qui a permis de trouver la solution : toujours le demander avant de deviner.
- **Fausses pistes écartées** : l'API ReVanced (`api.revanced.app`) ne sert qu'à ReVanced Manager (patches, contributeurs) ; intégrer un lecteur YouTube dans l'appli exigerait Internet et l'extraction des flux (contraire aux conditions de YouTube, fragile, peu fiable écran éteint).

### Mise à jour depuis l'application
- Paramètres › **Version et mise à jour** › « Télécharger la dernière version (GitHub) » ouvre `https://github.com/ayeonfire/R-veil/releases/latest/download/Horloge.apk` dans le navigateur ; l'utilisateur touche le fichier pour installer par-dessus. Depuis la 1.18, l'appli signale une version plus récente (voir « Ajouts 1.18 »).

### Signature (remplace l'acquis « clé committée »)
- Le dépôt étant public, l'ancienne `app/reveil.jks` (et son mot de passe) a été exposée : **ne plus jamais l'utiliser**. Nouvelle clé (alias `horloge`, PKCS12) conservée **uniquement** dans les secrets GitHub `SIGNING_KEYSTORE_B64` (base64 du .jks) et `SIGNING_PASSWORD`, et par l'utilisateur hors ligne. La CI la décode dans `app/signing.jks` (ignoré par git). Sans secret : `main` échoue avec un message clair ; une branche compile avec une clé de test (non installable par-dessus).
- Le changement de clé a exigé **une** réinstallation (export JSON → désinstaller → installer → importer). Ne plus changer de clé.

### Identité squircle (acquis)
- `ui/theme/Squircle.kt` : `SquircleShape` **hérite de `CornerBasedShape`** (sinon impossible de l'utiliser dans `MaterialTheme.shapes`, qui n'accepte que ce type). Superellipse n = 4, courbe étendue à 1,5 × le rayon, 16 segments par coin. Rayons : 12 / 16 / 24 / 28 dp.
- Les boutons Material ne prennent **pas** leur forme dans le thème : passer `shape = ButtonShape` à chaque `Button` / `OutlinedButton` / `FilledTonalButton`.
- Widget : fond en **9-patch** squircle (`drawable-xxhdpi/widget_bg.9.png`), un drawable XML ne sait pas dessiner de superellipse.

### Réglages par défaut des nouvelles alarmes
- Bouton « Utiliser ces réglages pour les nouvelles alarmes » en bas de l'écran d'une alarme → `AppSettings.alarmTemplate`. Une nouvelle alarme reprend tout (heure, jours, son, volume, relance, vibration, playlist, options) sauf le nom et les dates précises. Paramètres › Nouvelles alarmes : résumé + « Revenir aux réglages d'origine ». Le fichier audio du modèle est protégé du nettoyage.
- Les **profils** restent distincts : ce sont des groupes d'alarmes qu'on active d'un coup (ex. « Semaine travaillée » / « Vacances »).

### Couleurs
- Tout sélecteur de couleur (accent, fond de l'appli, fond du réveil) a un champ **code hexadécimal** (`#RRGGBB` ou `RRGGBB`), appliqué dès qu'il est valide (`normalizeHex`, testé).

### Leçons techniques
- Une **seule** erreur Kotlin (import manquant `RoundedCornerShape`) suffit à bloquer tout le build : lire `gradle --stacktrace` dans le journal de la CI, les lignes `e:`.
- Un dialogue plein écran (`usePlatformDefaultWidth = false`) passe sous la barre de navigation sur Android 15+ : `decorFitsSystemWindows = false` + `Modifier.systemBarsPadding()`.
- Avant de diagnostiquer un test raté, **vérifier la version installée** (Paramètres › Journal des modifications) : un test a été fait sur l'ancienne APK.
- `kotlinx.serialization` avec `ignoreUnknownKeys = true` : on peut supprimer un champ du modèle (ex. `musicAtRing`) sans casser l'import des anciennes sauvegardes.

### Ajouts 1.13
- **Modification groupée** : sélection multiple › « Modifier les réglages… » ; écran qui part des réglages de la première alarme ; seules les sections changées (sonnerie, volume, relance, vibration, exceptions) sont recopiées (`domain/BulkEdit.kt`, testé) ; heure, jours et nom intacts.
- **Profils** affichés en bas de la liste (fonction secondaire).
- **Aperçu plein écran** : la fenêtre d'un `Dialog` Compose ne reçoit pas les marges des barres système (même avec `decorFitsSystemWindows = false`) ; les lire dans l'activité (`WindowInsets.systemBars.asPaddingValues()`) et les passer au dialogue.
- **« 100 % local »** signifie : l'alarme doit sonner sans réseau. Le cloud est permis s'il passe par une autre application.

### Ajouts 1.14
- **Test par alarme** : bouton « Tester : sonner dans 1 minute » dans chaque alarme ; ses réglages en cours (même non enregistrés) sont copiés dans `settings.testAlarm` et utilisés par l'identifiant de test (`TEST_ID`) par le vrai chemin `setAlarmClock`. Les tests du Diagnostic remettent `testAlarm` à null (réglages d'origine). Le groupe « Tester » des Paramètres est supprimé.
- **Alarme de secours** (`escalateMinutes`, 3 par défaut, 0 = jamais) : sans arrêt ni relance après le délai, volume Alarme au maximum (restauré à l'arrêt), playlist coupée, sonnerie du téléphone, vibration forte. Pas de SMS à un proche : la permission SMS déclenche l'avertissement Play Protect (§9).
- **Tuile de réglages rapides** `NextAlarmTile` : sous-titre = prochain réveil ; toucher = « Ignorer ? » avec confirmation (`showDialog`, `unlockAndRun` si verrouillé).
- **Statistiques** : `RingStat(jour, alarme, heure d'arrêt, relances)` enregistré à chaque arrêt d'une vraie alarme (60 derniers) ; Paramètres › Statistiques de réveil (7 jours) : lever moyen, relances (`domain/SleepStats.kt`, testé).
- **Lever de soleil** (option `sunriseMinutes`, 0 = désactivé) : déclencheur séparé (`setExactAndAllowWhileIdle`, code distinct) X min avant le prochain réveil (jamais avant une relance) → notification plein écran silencieuse (canal `sunrise`) → `SunriseActivity` : luminosité de la fenêtre 1 % → 100 %, fond noir → braise → crème ; se ferme au toucher, dès que le réveil sonne, ou 1 min après l'heure. Indépendant de la chaîne d'alarme.
- **OneDrive** n'apparaît pas dans la liste « créer un fichier » sur le Realme : sauvegarde cloud automatique = Google Drive ; OneDrive = « Envoyer vers… » (manuel).

### Ajouts 1.15
- **« Une fois » et congés** : une alarme « une fois » ignore les « ne pas sonner » généraux (congés, agenda, exceptions pour toutes les alarmes). Une exception qui la vise elle seule et son option « fériés exclus » restent respectées.
- **Alarme activée mais bloquée** : « Ne sonnera pas : <raison> » sur la carte, dans l'écran de modification et dans le Diagnostic (`NextOccurrence.blockedReason`, testé).

### Ajouts 1.16
- **Notification du prochain réveil dépliable** : « Ignorer », « + 15 min », « Modifier », toujours présents (le réglage « moins de X min » est supprimé). Déverrouillage exigé (`setAuthenticationRequired`, Android 12+) et « Rétablir » après « Ignorer ». Chaque bouton porte l'heure visée : un bouton périmé ou touché deux fois ne fait rien (`domain/UpcomingActions.kt`, testé).
- **Sonnerie décalée** : « une fois » → heure modifiée ; autres modes → occurrence sautée + `Snooze` n° 0. Les relances ont leur déclencheur de secours à +45 s (`ACTION_SNOOZE_BACKUP`).

### Ajouts 1.17 (revue d'interface)
Règles tirées de `nextlevelbuilder/ui-ux-pro-max-skill` (MIT ; aucun code repris) :
- **Contraste** : texte ≥ 4,5:1, points et icônes porteurs de sens ≥ 3:1. Ne jamais écrire avec `secondary`, `SoftRed`, `SoftGreen` ou `tertiary` directement : passer par `accentText`, `textTint()`, `shapeTint()` (`domain/Contrast.kt`, testé, valable aussi pour les couleurs personnalisées).
- **Action principale** : `AccentButton`. **Suppression** : `ConfirmDialog`. **Pas d'emoji** comme icône.
- **TalkBack** : `toggleable` avec un rôle pour les lignes à interrupteur ; une description par jour du calendrier.

### Ajouts 1.18
- **Nouvelle version** : à l'ouverture, au plus une fois par 24 h, lecture de `releases/latest` (API GitHub, sans clé) ; bandeau « Version X disponible » si elle est strictement plus récente (`domain/AppVersion.kt`, testé). Désactivable. Stockage séparé des alarmes, erreurs ignorées, aucun appel depuis le code du réveil. L'adresse de téléchargement est fixe.

### Ajouts 1.19
- **Notification des minuteurs** (`TimerNotifier`) : une par minuteur en marche ou en pause, compte à rebours géré par le système, boutons Pause / Reprendre / + 1 min / Réinitialiser. Actions pures dans `domain/TimerActions.kt` (testé), partagées avec l'écran.
- **Écran verrouillé** : canal `running` (importance normale, sans son) commun aux minuteurs et au chronomètre. Android interdit de relever l'importance d'un canal existant : l'ancien canal `stopwatch` est supprimé.

### Sauvegarde dans le cloud (retenu en 1.13)
- Bouton « Sauvegarder dans le cloud » : `ACTION_CREATE_DOCUMENT` (`horloge-sauvegarde.json`), l'utilisateur choisit Drive ou OneDrive dans la liste Android, accès conservé (`takePersistableUriPermission`), fichier réécrit (`"wt"`) à chaque modification. C'est l'application cloud qui l'envoie en ligne : aucune permission Internet. Si OneDrive n'apparaît pas dans la liste de création, il ne prend pas en charge ce mode : utiliser Drive ou « Envoyer vers… ».

### Sauvegarde OneDrive par l'API Microsoft Graph (étudié, non retenu)
- L'API Microsoft Graph permettrait d'écrire directement dans OneDrive, mais exige la permission Internet, une connexion Microsoft (MSAL, nouvelle dépendance) et l'inscription d'une application Azure : contraire au principe « 100 % local ». Alternatives : « Envoyer vers… » (déjà présent) ou une appli de synchronisation de dossier (ex. *Autosync for OneDrive*) pointée sur le dossier de sauvegarde automatique.

