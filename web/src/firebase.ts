import { initializeApp } from 'firebase/app';
import { GoogleAuthProvider, connectAuthEmulator, getAuth, signInWithCredential } from 'firebase/auth';
import {
  Timestamp,
  connectFirestoreEmulator,
  doc,
  getFirestore,
  onSnapshot,
  serverTimestamp,
  setDoc,
  updateDoc,
} from 'firebase/firestore';
import type { Session } from './session';

const env = import.meta.env;
export const useEmulators = env.VITE_USE_EMULATORS === 'true';

const config = useEmulators
  ? { apiKey: 'demo-key', authDomain: 'demo-totality.firebaseapp.com', projectId: 'demo-totality' }
  : {
      apiKey: env.VITE_FIREBASE_API_KEY,
      authDomain: env.VITE_FIREBASE_AUTH_DOMAIN,
      projectId: env.VITE_FIREBASE_PROJECT_ID,
      appId: env.VITE_FIREBASE_APP_ID,
    };

export const isConfigured = Boolean(config.apiKey && config.projectId);

const app = initializeApp(isConfigured ? config : { apiKey: 'missing', projectId: 'missing' });
export const auth = getAuth(app);
export const db = getFirestore(app);
export const googleProvider = new GoogleAuthProvider();

if (useEmulators) {
  connectAuthEmulator(auth, 'http://127.0.0.1:9099', { disableWarnings: true });
  connectFirestoreEmulator(db, '127.0.0.1', 8080);
}

// Dev + emulators only (stripped from production builds): sign in without the Google
// popup, for automated tests. The auth emulator accepts this unsigned fake token.
if (import.meta.env.DEV && useEmulators) {
  (window as unknown as Record<string, unknown>).__signInForTests = () =>
    signInWithCredential(
      auth,
      GoogleAuthProvider.credential(
        JSON.stringify({ sub: 'test-user', email: 'test@example.com', email_verified: true }),
      ),
    );
}

const userRef = (uid: string) => doc(db, 'users', uid);

export interface UserDoc {
  session: Session | null;
  /** Sites that stay reachable during a session (allow.domains). */
  domains: string[];
}

/** Live view of the user's document: current session and allowed sites. */
export function watchUser(uid: string, onChange: (d: UserDoc) => void, onError: (e: Error) => void): () => void {
  return onSnapshot(
    userRef(uid),
    (snap) => {
      // "estimate" fills a pending serverTimestamp() with the local clock,
      // so the countdown starts instantly instead of waiting for the server.
      const data = snap.data({ serverTimestamps: 'estimate' });
      const raw = data?.session;
      const domains = data?.allow?.domains;
      onChange({
        session: raw
          ? {
              startedAt: (raw.startedAt as Timestamp).toDate(),
              durationMin: raw.durationMin,
              startedFrom: raw.startedFrom,
              endedAt: raw.endedAt ? (raw.endedAt as Timestamp).toDate() : null,
            }
          : null,
        domains: Array.isArray(domains) ? domains.filter((d): d is string => typeof d === 'string') : [],
      });
    },
    onError,
  );
}

/** Only accepted between sessions: the rules lock the allow-list during one. */
export function setAllowedDomains(uid: string, domains: string[]) {
  return setDoc(userRef(uid), { allow: { domains } }, { merge: true });
}

export function startSession(uid: string, durationMin: number) {
  return setDoc(
    userRef(uid),
    { session: { startedAt: serverTimestamp(), durationMin, startedFrom: 'web', endedAt: null } },
    { merge: true },
  );
}

export function endSessionEarly(uid: string) {
  return updateDoc(userRef(uid), { 'session.endedAt': serverTimestamp() });
}
