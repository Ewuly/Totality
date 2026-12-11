# Totality pour Android

App Android 8 ou plus, à installer en APK (sans Play Store). Elle écoute ta session Firebase.
Dès qu'une session démarre, depuis le téléphone, le Mac ou le site, **tout le téléphone passe au noir**
jusqu'à la fin du minuteur.

| Accueil | Session |
|---|---|
| ![](../docs/screens/android-idle.png) | ![](../docs/screens/android-session.png) |

## Ce qu'elle fait pendant une session

Toute app non autorisée, **écran d'accueil compris**, est recouverte à l'instant par l'écran noir :
l'éclipse, le temps restant, et les quelques apps encore permises.

**Toujours utilisables** : le téléphone (bouton « Phone » sur l'écran noir), les appels d'urgence, le clavier,
le volet de notifications et les dialogues système.
**Ta liste** : « Still on during a session » sur l'écran d'accueil de l'app. Par exemple Maps ou une app de musique.
Cette liste ne se modifie qu'entre deux sessions (les règles Firestore l'interdisent pendant).

Les Réglages d'Android sont bloqués eux aussi : on ne peut pas couper Totality en cours de session.

**Arrêt anticipé** : appui maintenu 3 s sur « Hold to end early ». La session s'arrête alors sur tous les appareils.

**Toujours une sortie** :
- la session se termine seule à l'heure prévue, même hors ligne, puisque l'heure de fin est connue dès le départ ;
- les appels, y compris d'urgence, passent toujours ;
- en dernier recours, le **mode sans échec** d'Android (appui long sur « Éteindre ») démarre sans aucune app tierce.

## Installation (une fois)

Il te faut : **Android Studio** (ou JDK 17+ et le SDK Android avec la plateforme 37.1),
le projet Firebase de l'étape 1, et ton téléphone.

### 1. Ajouter Android dans Firebase

1. Récupère l'empreinte SHA-1 de ta clé de debug :

   ```bash
   cd android
   ./gradlew signingReport
   ```

   Copie la ligne `SHA1` de la variante `debug`. Les builds release sont signés avec la même clé,
   donc une seule empreinte suffit.

2. Console Firebase → ⚙️ Paramètres du projet → **Ajouter une application → Android**.
   - Nom du package : **`app.totality`**
   - Certificat SHA-1 : la valeur ci-dessus (**obligatoire** pour la connexion Google)
3. Télécharge **`google-services.json`** et place-le dans `android/app/`.

   > La connexion Google doit déjà être activée (Authentication → Sign-in method), sinon le fichier
   > n'a pas d'identifiant OAuth « web » et la connexion échoue. Dans ce cas, active-la puis retélécharge le fichier.

### 2. Compiler l'APK

```bash
./gradlew assembleRelease
```

L'APK est dans `app/build/outputs/apk/release/app-release.apk`. Tu peux aussi ouvrir le dossier `android/`
dans Android Studio et faire ▶︎ Run, téléphone branché.

### 3. L'installer sur le téléphone

Câble USB avec le débogage USB activé :

```bash
adb install -r app/build/outputs/apk/release/app-release.apk
```

Sinon, envoie-toi l'APK (Drive, mail…), ouvre-le sur le téléphone et autorise l'installation
d'« applications inconnues » pour l'app qui l'ouvre.

### 4. Premier lancement

1. **Sign in with Google**, avec le même compte que sur le site et le Mac.
2. **Open Accessibility** → *Applications installées* (ou *Applications téléchargées*) → **Totality** → activer.

   > **Android 13 et plus** : pour une app installée hors Play Store, l'interrupteur est grisé
   > (« paramètre restreint »). Reviens dans Totality → **Open App info** → menu **⋮** en haut à droite →
   > **Autoriser les paramètres restreints**, puis réessaie. Sur certaines versions, le menu ⋮ n'apparaît
   > qu'après une première tentative d'activation.

3. *Xiaomi, Huawei, Oppo…* : Infos de l'app → Batterie → **Sans restriction**, pour que le système ne coupe pas le service.

C'est tout. Le service d'accessibilité reste actif en permanence, redémarre avec le téléphone
et reçoit les sessions lancées ailleurs sans notification push.

## Ce que voit l'accessibilité

Uniquement **le nom de l'app au premier plan** (`typeWindowStateChanged`, sans accès au contenu des fenêtres :
`canRetrieveWindowContent="false"`). Totality ne lit ni l'écran ni ce que tu tapes.

## Tests

```bash
./gradlew testDebugUnitTest
```

Lance `SessionTest`, qui contient les mêmes cas que les tests de la logique de session du site et du Mac.

## Limites connues (v1)

- **Les sites web** ne sont pas filtrés à part (prévu à l'étape 4). Les navigateurs sont bloqués comme les
  autres apps ; si tu en autorises un, tous les sites y restent accessibles.
- **Les notifications** des apps bloquées s'affichent encore. Toucher une notification ouvre l'app,
  qui est aussitôt recouverte.
- **Délai** : une session lancée depuis un autre appareil pendant que le téléphone dort (Doze)
  arrive au réveil de l'écran, en général en une ou deux secondes.
- **Le volet de réglages rapides** reste accessible, puisque c'est une partie du système.

## Fichiers

```
app/src/main/java/app/totality/
  Session.kt              logique pure, identique à web/src/session.ts
  Store.kt                Firebase : connexion Google, écoute et écriture de la session
  Policy.kt               ce qui reste utilisable pendant une session
  BlockerService.kt       service d'accessibilité : recouvre l'app au premier plan
  DarkActivity.kt         l'écran noir lancé par le service
  MainActivity.kt         l'app : connexion, activation, accueil, liste blanche
  ui/                     écrans Compose, l'éclipse dessinée en direct, couleurs et polices de la marque
app/src/main/res/xml/accessibility_service_config.xml
app/google-services.json  ta config Firebase (non versionnée)
```
