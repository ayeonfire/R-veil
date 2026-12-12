# Réveil — application Android native (Kotlin / Jetpack Compose)

**État honnête : le code n'a PAS encore été compilé.** L'environnement où il a été écrit n'avait ni SDK Android,
ni Gradle, ni Internet. Aucun test n'a été exécuté. Le premier build peut révéler des erreurs de compilation
à corriger (voir TESTS.md). Aucun APK n'est fourni tant qu'il n'a pas été compilé.

## Obtenir l'APK sans rien installer (GitHub Actions, gratuit, ~10 min)
1. Créez un compte sur github.com, puis **New repository** (privé, nom : `reveil`).
2. Dézippez ce projet. Sur la page du dépôt : **Add file → Upload files**, glissez **tout le contenu** du dossier
   `Reveil` (y compris le dossier caché `.github`), puis **Commit changes**.
3. Onglet **Actions** → « Compiler l'APK » → attendez la coche verte (5 à 10 minutes).
   En cas de croix rouge, ouvrez l'étape en erreur, copiez le message et renvoyez-le : il sera corrigé.
4. Ouvrez l'exécution terminée → section **Artifacts** → téléchargez `Reveil-APK` (zip contenant `app-debug.apk`).

Alternative : Android Studio (Ladybug ou plus récent) → Open → dossier du projet → Build › Build APK(s).

## Installer sur le Realme 12 Pro+
1. Copiez `app-debug.apk` sur le téléphone, ouvrez-le, autorisez « Installer des applications inconnues » pour
   l'application utilisée (Fichiers/Chrome). Si Play Protect avertit : « Installer quand même » (APK signé en débogage).
2. Ouvrez **Réveil**, acceptez les notifications.
3. **Paramètres de l'app** : validez chaque ligne rouge (Notifications, Plein écran, Batterie sans restriction).
4. Réglages Realme (intitulés variables) : Paramètres › Batterie › Réveil › *Sans restriction / autoriser l'activité en
   arrière-plan* ; Applications › Réveil › *Démarrage automatique* activé ; verrouiller l'app dans les récentes (cadenas).
5. Premier test : Paramètres › **Faire sonner dans 1 minute**, verrouillez l'écran, attendez. Puis testez une vraie alarme
   à +2 minutes, et enfin après un redémarrage du téléphone.

## Signature (secrets GitHub)
La clé qui signe l'APK n'est pas dans le dépôt. Dans GitHub : **Settings › Secrets and variables › Actions ›
New repository secret**, créez `SIGNING_PASSWORD` et `SIGNING_KEYSTORE_B64` (valeurs fournies à part, avec le fichier
`horloge-signature.jks` à conserver en lieu sûr). Sans ces secrets, la compilation de `main` s'arrête avec un message clair.
Perdre la clé = devoir désinstaller l'application pour installer la version suivante.

## Mettre à jour depuis le téléphone
Chaque compilation réussie sur `main` publie `Horloge.apk` dans **Releases** sur GitHub. Dans l'application :
Paramètres › **Version et mise à jour** › *Télécharger la dernière version* ; le navigateur télécharge l'APK,
touchez-le pour l'installer par-dessus (alarmes conservées). Le dépôt doit rester public pour que ce lien marche
sans connexion à GitHub.

## Journal des modifications
Voir Paramètres > Journal des modifications dans l’application.

## Limites connues (voir SPECIFICATIONS.md)
- YouTube Music ReVanced : aucune API publique n'en fait une sonnerie garantie. Le réveil tente une connexion directe
  au lecteur (`MediaBrowser`), puis le lien ; la sonnerie du téléphone reste active tant que la musique ne sort pas
  et reprend si elle s'arrête. Le bouton « Tester comme au réveil » indique ce que votre téléphone accepte.
- OneDrive : pas d'intégration Microsoft Graph (nécessite l'enregistrement d'une application Azure). Alternative livrée :
  le sélecteur de fichiers Android donne accès à OneDrive ; le fichier est copié localement pour sonner hors ligne.
- Aucun widget d'écran verrouillé n'est promis : notification discrète + icône d'alarme système.
