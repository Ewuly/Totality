# Totality pour Mac

App de barre de menu (macOS 13 ou plus). Elle écoute ta session Firebase. Dès qu'une session démarre,
depuis le Mac, le téléphone ou le site, le Mac passe en mode éclipse jusqu'à la fin du minuteur.

## Ce qu'elle fait pendant une session

| Ta liste d'apps autorisées | Effet |
|---|---|
| **vide** (par défaut) | **Le Mac devient noir** : une fenêtre noire couvre tous les écrans, avec l'éclipse et le temps restant. Le Dock et la barre de menu sont masqués, et ⌘⇥ est désactivé. |
| **une ou plusieurs apps** | L'écran reste utilisable pour ces apps. Les autres apps déjà ouvertes sont **masquées** (pas quittées : rien de non enregistré n'est perdu), et celles qu'on ouvre pendant la session sont **quittées** aussitôt. |

Toujours autorisés : Totality, le Finder et FaceTime (les appels).

**Arrêt anticipé** : appui maintenu 3 s sur l'écran noir, ou menu → « End early… ».
La session s'arrête alors sur tous les appareils.

**Toujours une sortie** :
- la session se termine seule à l'heure prévue, même sans réseau, puisque l'heure de fin est connue dès le départ ;
- le bouton « Hold to end early » est affiché sur chaque écran ;
- forcer à quitter reste possible : ⌥⌘⎋, ou ⌥⇧⌘⎋ maintenu ~3 s pour forcer à quitter l'app au premier plan.

Pendant une session, ⌘Q et « Quit » ne ferment pas Totality. Déconnexion, redémarrage et extinction
passent toujours.

## Installation (une fois)

Il te faut : **Xcode 26.2 ou plus récent** (Firebase 13 l'exige), **Homebrew**, et le projet Firebase de l'étape 1.

### 1. Ajouter le Mac dans Firebase

1. Console Firebase → ⚙️ Paramètres du projet → **Ajouter une application → Apple**.
2. ID du bundle : par exemple `com.tonnom.totality`, et note-le.
3. Télécharge **`GoogleService-Info.plist`** et place-le dans `mac/Totality/`.
4. Ouvre ce fichier et copie la valeur de **`REVERSED_CLIENT_ID`**.

   > Si `CLIENT_ID` / `REVERSED_CLIENT_ID` manquent dans le fichier, vérifie que la connexion Google
   > est bien activée (Authentication → Sign-in method), puis retélécharge-le.

### 2. Config locale

```bash
cd mac
cp Config.xcconfig.example Config.xcconfig
```

Remplis les trois valeurs dans `Config.xcconfig` :

- `DEVELOPMENT_TEAM` : Xcode → Settings → Accounts → ton Apple ID → **Team ID**.
  Une « Personal Team » gratuite suffit.
- `TOTALITY_BUNDLE_ID` : le même ID de bundle qu'à l'étape 1.
- `GOOGLE_REVERSED_CLIENT_ID` : la valeur copiée à l'étape 1.

### 3. Générer le projet Xcode et lancer

```bash
brew install xcodegen
```

```bash
xcodegen
```

```bash
open Totality.xcodeproj
```

Dans Xcode : schéma **Totality** → ▶︎ Run. La première fois, Xcode télécharge Firebase et
Google Sign-In, ce qui prend quelques minutes.

L'éclipse apparaît dans la barre de menu. Clique dessus → **Sign in with Google…**, avec le même
compte que sur le site.

### 4. L'installer pour de bon

Product → Archive → Distribute App → **Custom → Copy App**, puis glisse `Totality.app` dans
`/Applications`. Tu peux aussi prendre l'app dans le dossier de build : Product → Show Build Folder in Finder.
Puis, dans la fenêtre Settings de Totality, coche **« Open Totality at login »**.

> Avec une Personal Team gratuite, le profil de signature expire au bout de quelques jours.
> Si l'app refuse un jour de se lancer, il suffit de la recompiler depuis Xcode. Le compte
> développeur payant (99 $/an) supprime ce souci.

## Tests

`⌘U` dans Xcode lance `TotalityTests`, qui contient les mêmes cas que les tests de la logique de session du site.

## Limites connues (v1)

- **Les sites web** ne sont pas encore filtrés à part (prévu à l'étape 4). En mode « Mac noir »,
  ça n'a pas d'importance. Avec une liste d'apps autorisées qui contient un navigateur, tous les sites restent
  accessibles dans ce navigateur.
- **Les notifications** des apps masquées peuvent encore s'afficher. Piste pour la v2 : activer
  automatiquement un mode Concentration via un raccourci (`shortcuts run`).
- **FaceTime en mode Mac noir** : FaceTime est autorisé, mais ses fenêtres restent sous l'écran noir,
  donc on ne peut pas décrocher un appel sur le Mac pendant une session. Ton téléphone, lui, sonne.
- **Premier plan** : depuis macOS 14, le système peut refuser de passer Totality au premier plan quand
  la session démarre depuis un autre appareil. L'écran noir couvre quand même tout, mais il faut un clic
  dessus pour que ⌘⇥ soit bloqué.
- **Le compteur dans la barre de menu** peut légèrement changer de largeur chaque seconde.
- **Contournement** : quelqu'un de déterminé peut forcer à quitter Totality. L'app ne se relance pas
  encore toute seule pendant une session (prévu : un agent `launchd` avec `KeepAlive`).

## Fichiers

```
project.yml            définition du projet (XcodeGen)
Config.xcconfig        tes identifiants (non versionné)
Totality/
  TotalityApp.swift    point d'entrée : icône de barre de menu
  AppModel.swift       état central : compte, session, minuteur, application du blocage
  Cloud.swift          Firebase : connexion Google, lecture/écriture de la session
  Session.swift        logique pure, identique à web/src/session.ts
  Blocker.swift        masque / quitte les apps non autorisées
  DarkOverlay.swift    l'écran noir sur tous les écrans
  Eclipse.swift        le logo dessiné en direct (même géométrie que le site)
  Views.swift          menu, connexion, réglages
  Windows.swift        fenêtre de réglages + délégué (bloque ⌘Q pendant une session)
TotalityTests/         tests de Session.swift
```
