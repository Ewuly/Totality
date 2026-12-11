# Totality

> One tap and every screen you own goes dark, then returns.

Site web + app Mac + app Android, synchronisés par un compte Google.
Une session lancée sur n'importe quel appareil coupe tous les autres jusqu'à la fin du minuteur.

| Étape | Contenu | État |
|---|---|---|
| 1 | Firebase (connexion Google, session partagée, règles) + site web | ✅ |
| 2 | App Mac (barre de menu) : écoute la session, écran noir ou apps masquées → [`mac/README.md`](mac/README.md) | ✅ écrite, à compiler |
| 3 | App Android (APK) : écoute la session, écran noir sur toute app non autorisée → [`android/README.md`](android/README.md) | ✅ compilée et testée |
| 4 | Sites web : pendant une session, les navigateurs n'ouvrent que les sites de ta liste (Mac, Android, page « bloqué » sur le site) | ✅ Android compilé, Mac écrit, à compiler |

```
firestore.rules      règles de sécurité : le cœur de la synchro, testées
firebase.json        config Firebase (hosting, émulateurs)
tests/               tests de la logique de session et des règles
web/                 site web (Vite + TypeScript, sans framework)
mac/                 app Mac (SwiftUI, barre de menu) — voir mac/README.md
android/             app Android (Kotlin, Compose, APK) — voir android/README.md
  src/session.ts     logique pure de session, à reproduire en Swift et Kotlin
  src/sites.ts       règle des sites autorisés (même logique en Swift et Kotlin)
  src/firebase.ts    connexion Google + lecture/écriture de la session
  src/eclipse.ts     le logo, dessiné en direct comme minuteur
  src/main.ts        interface
docs/screens/        captures
```

## Mise en route (une fois, ~10 min)

1. **Créer le projet** sur <https://console.firebase.google.com> (offre gratuite « Spark »).
2. **Authentication → Sign-in method → Google → Activer.**
3. **Firestore Database → Créer** (mode production, région `europe-west`).
4. **Paramètres du projet → Vos applications → Web (`</>`)** : copie la config dans `web/.env`
   (modèle dans `web/.env.example`).
5. Installer et relier le projet :

   ```bash
   npm install && npm --prefix web install
   npx firebase login
   npx firebase use --add      # choisis ton projet
   npx firebase deploy --only firestore:rules
   ```

6. Lancer le site : `npm --prefix web run dev` → <http://localhost:5173>
   (`localhost` est autorisé par défaut pour la connexion Google).
7. Mettre en ligne : `npm run deploy` → `https://<ton-projet>.web.app`.

### Sans compte Firebase (tout en local)

```bash
npm run emulators                    # terminal 1
npm --prefix web run dev:emulators   # terminal 2
```

### Tests

```bash
npm test   # logique de session + règles Firestore dans l'émulateur (Java requis)
```

## Modèle de données (pour les apps Mac et Android)

Un document par utilisateur : `users/{uid}`

```js
{
  session: {
    startedAt:   Timestamp,   // horloge du serveur (serverTimestamp()), jamais celle de l'appareil
    durationMin: 1..480,
    startedFrom: "web" | "mac" | "android",
    endedAt:     Timestamp | null   // rempli seulement en cas d'arrêt anticipé
  },
  allow: {                         // ce qui reste utilisable pendant une session
    domains:         ["docs.google.com"],
    androidPackages: ["com.google.android.dialer"],
    macBundleIds:    ["com.apple.Notes"]
  }
}
```

**Sites pendant une session** : un navigateur n'ouvre que les sites de `allow.domains`
(un domaine autorise aussi ses sous-domaines : `google.com` couvre `docs.google.com`).
Liste vide = pas de web du tout. Les onglets interdits sont envoyés vers `/blocked` sur ton site,
qui doit donc être en ligne (`npm run deploy`). La liste se règle sur le site, le Mac ou le téléphone,
uniquement entre deux sessions. Le filtrage regarde l'adresse de la page, pas le DNS : un site autorisé
peut charger ses images et scripts depuis d'autres domaines sans casser.

**Session active** = `endedAt == null` et `maintenant < startedAt + durationMin`.
Chaque appareil écoute ce document en temps réel et calcule l'état lui-même
(voir `web/src/session.ts`). Il n'a donc pas besoin d'être prévenu de la fin :
il la connaît dès le début.

**Ce que les règles garantissent** (testé dans `tests/rules.test.ts`) :

- chacun ne lit et n'écrit que son propre document ;
- une session démarre avec l'horloge du serveur : impossible d'antidater une session pour qu'elle soit déjà finie ;
- **pendant une session, seul « arrêter maintenant » est permis** : on ne peut ni la raccourcir,
  ni en relancer une plus courte, ni toucher à la liste blanche, ni supprimer le document.

**Mode strict** : pour interdire aussi l'arrêt anticipé, remplace `isEndEarly()` par `false`
dans `firestore.rules`, puis redéploie les règles. Il faudra aussi retirer le bouton « Hold to end early ».

## Notes

- Sur le site, l'arrêt anticipé demande un appui maintenu 3 s : de la friction, pas un mur.
- La connexion par popup Google a besoin d'accéder à `apis.google.com`. Pour les tests automatisés,
  `window.__signInForTests()` existe uniquement en dev avec les émulateurs, et il est retiré du build de production.
