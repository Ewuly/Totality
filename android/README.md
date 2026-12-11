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
**Ta liste** : « Still on during a session » sur l'écran d'accueil de l'app : quelques apps (Maps, musique…)
et des sites. Elle ne se modifie qu'entre deux sessions (les règles Firestore l'interdisent pendant).

### Sites web

- **Pas de site dans ta liste** : tous les navigateurs sont bloqués comme les autres apps. Pas de web.
- **Des sites dans ta liste** : Chrome (et Beta/Dev/Canary), Samsung Internet, Firefox, Edge, Brave, Vivaldi, Kiwi,
  DuckDuckGo et Opera restent ouverts, mais Totality lit leur barre d'adresse. Un site interdit est remplacé
  aussitôt par la page « Not now. » de ton site (`https://<ton-projet>.web.app/blocked`).
  Les sites autorisés s'affichent aussi en boutons sur l'écran noir.
- **Les autres navigateurs** (ceux que Totality ne sait pas lire) restent bloqués pendant les sessions.
- Les navigateurs n'apparaissent pas dans la liste d'apps : ils suivent la liste de sites.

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

- **Le nom de l'app au premier plan**, pour savoir quoi recouvrir.
- **Dans les navigateurs de la liste ci-dessus, et seulement pendant une session : le texte de la barre d'adresse**,
  pour vérifier le site. Rien d'autre n'est lu (la recherche se fait par identifiant de vue, voir `Browsers.kt`),
  et rien ne quitte le téléphone : la vérification est locale.

Totality ne lit pas le contenu des pages ni ce que tu tapes (la barre d'adresse est ignorée pendant la saisie).

## Tests

```bash
./gradlew testDebugUnitTest
```

Lance `SessionTest` et `SitesTest`, avec les mêmes cas que les tests du site et du Mac.

## Limites connues (v1)

- **Mises à jour des navigateurs** : la barre d'adresse est trouvée par son identifiant interne. Si une mise à jour
  le change, le filtrage de ce navigateur s'arrête sans prévenir jusqu'à une mise à jour de `Browsers.kt`.
- **Recherche Google dans Chrome** : quand Chrome affiche les mots cherchés au lieu de l'adresse, la page de résultats
  n'est pas bloquée. Cliquer un résultat interdit l'est.
- **Un onglet interdit déjà ouvert** reste dans la liste des onglets ; il est renvoyé vers la page « Not now. » dès qu'on y revient.
- **Le site doit être en ligne** pour la page « Not now. » (`npm run deploy`). Sinon les onglets interdits arrivent
  sur une page d'erreur de Firebase : ils restent bloqués, mais c'est moins joli.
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
  BlockerService.kt       service d'accessibilité : recouvre l'app au premier plan, vérifie le site
  Sites.kt                règle des sites autorisés, identique à web/src/sites.ts
  Browsers.kt             navigateurs filtrables et leur barre d'adresse
  DarkActivity.kt         l'écran noir lancé par le service
  MainActivity.kt         l'app : connexion, activation, accueil, liste blanche
  ui/                     écrans Compose, l'éclipse dessinée en direct, couleurs et polices de la marque
app/src/main/res/xml/accessibility_service_config.xml
app/google-services.json  ta config Firebase (non versionnée)
```
