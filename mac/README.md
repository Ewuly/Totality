# Totality pour Mac

App de barre de menu (macOS 13 ou plus). Elle écoute ta session Firebase. Dès qu'une session démarre,
depuis le Mac, le téléphone ou le site, le Mac passe en mode éclipse jusqu'à la fin du minuteur.

## Ce qu'elle fait pendant une session

| Tes listes d'apps et de sites autorisés | Effet |
|---|---|
| **toutes les deux vides** (par défaut) | **Le Mac devient noir** : une fenêtre noire couvre tous les écrans, avec l'éclipse et le temps restant. Le Dock et la barre de menu sont masqués, et ⌘⇥ est désactivé. |
| **au moins une app ou un site** | L'écran reste utilisable pour ces apps. Les autres apps déjà ouvertes sont **masquées** (pas quittées : rien de non enregistré n'est perdu), et celles qu'on ouvre pendant la session sont **quittées** aussitôt. Les navigateurs n'ouvrent que les sites autorisés (voir plus bas). |

Toujours autorisés : Totality, le Finder et FaceTime (les appels).

## Sites web

**La règle, la même sur le Mac, le téléphone et le site** : pendant une session, un navigateur n'ouvre
que les sites de ta liste. Liste vide = pas de web du tout. Un domaine autorise aussi ses sous-domaines :
`google.com` autorise `docs.google.com`, mais pas l'inverse. La page de connexion Google
(`accounts.google.com`) reste toujours ouverte, pour que les sites Google autorisés puissent te connecter.

La liste se règle dans **Settings… → Allowed sites** (ou sur le téléphone : c'est la même liste), entre deux sessions.

**Comment** : chaque seconde, Totality demande à chaque navigateur ouvert l'adresse de tous ses onglets
(par AppleScript). Un onglet sur un site non autorisé est envoyé vers la page « bloqué » du site web :
`https://<ton-projet>.web.app/blocked`. **Le site doit donc être en ligne** (`npm run deploy` à la racine),
sinon l'onglet tombe sur une page d'erreur de Firebase (il est bloqué quand même).

**Navigateurs vérifiés** : Safari, Chrome (et ses versions Beta, Dev, Canary), Brave, Edge, Vivaldi et Arc.
Ils restent utilisables pendant une session si tu as autorisé au moins un site, ou si tu les as ajoutés
à tes apps autorisées. Totality ne lance jamais un navigateur qui n'est pas ouvert.

**Navigateurs non vérifiables** (Firefox, Orion, Zen… : toute app qui ouvre des pages web et n'est pas
dans la liste ci-dessus) : **bloqués pendant les sessions**, même si tu les as autorisés.

**Autorisation** : à la première session, macOS demande, pour chaque navigateur ouvert,
« Totality souhaite contrôler Safari » → **OK**. Si tu as refusé, Totality l'affiche en rouge ; tu peux
réactiver l'accès dans Réglages Système → Confidentialité et sécurité → **Automatisation** → Totality.
Sans cette autorisation, les onglets de ce navigateur ne sont pas vérifiés.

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

`⌘U` dans Xcode lance `TotalityTests`, qui contient les mêmes cas que les tests du site
(logique de session et règle des sites).

## Limites connues (v1)

- **Sites : jusqu'à ~1 s de délai.** Une page non autorisée peut s'afficher brièvement avant d'être
  remplacée par la page « bloqué ».
- **Fenêtres privées** : celles de Chrome, Brave, Edge et Vivaldi sont des onglets comme les autres,
  donc vérifiées. Pour Safari, non vérifié : selon la version, Apple peut cacher les onglets privés
  aux scripts. Si c'est le cas chez toi, ils passent au travers.
- **Arc** : son dictionnaire AppleScript diffère un peu de celui de Chrome. La lecture des adresses
  devrait marcher ; la redirection des onglets n'a pas pu être testée.
- **Les apps web hors navigateur** (Slack, Discord…) sont des apps : elles suivent ta liste d'apps, pas celle des sites.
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
  Blocker.swift        masque / quitte les apps non autorisées (et les navigateurs non vérifiables)
  SiteGuard.swift      vérifie les onglets des navigateurs, redirige les sites non autorisés
  Sites.swift          règle des sites autorisés, identique à web/src/sites.ts
  DarkOverlay.swift    l'écran noir sur tous les écrans
  Eclipse.swift        le logo dessiné en direct (même géométrie que le site)
  Views.swift          menu, connexion, réglages
  Windows.swift        fenêtre de réglages + délégué (bloque ⌘Q pendant une session)
TotalityTests/         tests de Session.swift et Sites.swift
```
