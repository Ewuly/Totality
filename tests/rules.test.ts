// Firestore security rules, run against the local emulator (npm test).
import { readFileSync } from 'node:fs';
import { afterAll, beforeAll, beforeEach, describe, it } from 'vitest';
import {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment,
  type RulesTestEnvironment,
} from '@firebase/rules-unit-testing';
import { Timestamp, deleteDoc, doc, getDoc, serverTimestamp, setDoc, updateDoc } from 'firebase/firestore';

let env: RulesTestEnvironment;

beforeAll(async () => {
  env = await initializeTestEnvironment({
    projectId: 'demo-totality',
    firestore: { rules: readFileSync('firestore.rules', 'utf8') },
  });
});
afterAll(() => env.cleanup());
beforeEach(() => env.clearFirestore());

const alice = () => env.authenticatedContext('alice').firestore();
const fresh = (durationMin = 50) => ({
  session: { startedAt: serverTimestamp(), durationMin, startedFrom: 'web', endedAt: null },
});

/** Seed a session that started `minAgo` minutes ago, bypassing the rules. */
async function seed(minAgo: number, durationMin = 50) {
  await env.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(doc(ctx.firestore(), 'users/alice'), {
      session: {
        startedAt: Timestamp.fromMillis(Date.now() - minAgo * 60_000),
        durationMin,
        startedFrom: 'mac',
        endedAt: null,
      },
      allow: { domains: ['docs.google.com'] },
    });
  });
}

describe('ownership', () => {
  it('lets a user read and start a session on their own doc', async () => {
    await assertSucceeds(setDoc(doc(alice(), 'users/alice'), fresh()));
    await assertSucceeds(getDoc(doc(alice(), 'users/alice')));
  });

  it('blocks other users and signed-out visitors', async () => {
    const bob = env.authenticatedContext('bob').firestore();
    const anon = env.unauthenticatedContext().firestore();
    await assertFails(getDoc(doc(bob, 'users/alice')));
    await assertFails(setDoc(doc(bob, 'users/alice'), fresh()));
    await assertFails(getDoc(doc(anon, 'users/alice')));
  });
});

describe('starting a session', () => {
  it('requires the server clock', async () => {
    const forged = { session: { ...fresh().session, startedAt: Timestamp.fromMillis(Date.now() - 3_600_000) } };
    await assertFails(setDoc(doc(alice(), 'users/alice'), forged));
  });

  it('rejects bad durations, devices and extra fields', async () => {
    await assertFails(setDoc(doc(alice(), 'users/alice'), fresh(0)));
    await assertFails(setDoc(doc(alice(), 'users/alice'), fresh(481)));
    await assertFails(setDoc(doc(alice(), 'users/alice'), fresh(12.5)));
    await assertFails(
      setDoc(doc(alice(), 'users/alice'), { session: { ...fresh().session, startedFrom: 'ipad' } }),
    );
    await assertFails(setDoc(doc(alice(), 'users/alice'), { ...fresh(), admin: true }));
  });

  it('allows a new session once the previous one is over', async () => {
    await seed(60, 50);
    await assertSucceeds(setDoc(doc(alice(), 'users/alice'), fresh(25), { merge: true }));
  });
});

describe('during a session', () => {
  beforeEach(() => seed(10, 50));

  it('forbids restarting with a shorter session', async () => {
    await assertFails(setDoc(doc(alice(), 'users/alice'), fresh(1), { merge: true }));
  });

  it('forbids changing the duration or the allow-list', async () => {
    await assertFails(updateDoc(doc(alice(), 'users/alice'), { 'session.durationMin': 11 }));
    await assertFails(updateDoc(doc(alice(), 'users/alice'), { 'allow.domains': ['youtube.com'] }));
  });

  it('forbids deleting the document', async () => {
    await assertFails(deleteDoc(doc(alice(), 'users/alice')));
  });

  it('allows ending early, stamped with the server clock only', async () => {
    await assertFails(
      updateDoc(doc(alice(), 'users/alice'), { 'session.endedAt': Timestamp.fromMillis(Date.now()) }),
    );
    await assertSucceeds(updateDoc(doc(alice(), 'users/alice'), { 'session.endedAt': serverTimestamp() }));
  });
});

describe('between sessions', () => {
  it('allows editing the allow-list', async () => {
    await seed(60, 50);
    await assertSucceeds(
      updateDoc(doc(alice(), 'users/alice'), { 'allow.androidPackages': ['com.google.android.dialer'] }),
    );
  });
});
