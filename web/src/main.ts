import './style.css';
import { onAuthStateChanged, signInWithPopup, signOut, type User } from 'firebase/auth';
import { auth, endSessionEarly, googleProvider, isConfigured, setAllowedDomains, startSession, watchUser } from './firebase';
import { cleanDomains, normalizeDomain } from './sites';
import { LOGO_FRACTION, eclipseSvg, liveEclipseSvg, ringPath } from './eclipse';
import {
  PRESETS,
  formatClock,
  formatRemaining,
  isValidDuration,
  sessionState,
  type Session,
} from './session';

const app = document.querySelector<HTMLDivElement>('#app')!;

let user: User | null = null;
let session: Session | null = null;
let domains: string[] = [];
let chosen = 50;
let unwatch: (() => void) | null = null;
let ticker: number | undefined;
let view: 'setup' | 'signed-out' | 'idle' | 'active' | 'blocked' | null = null;

/** Browsers are sent to /blocked?site=… when a tab opens a site that is off. */
const blockedSite = location.pathname === '/blocked' ? new URLSearchParams(location.search).get('site') : null;
const isBlockPage = location.pathname === '/blocked';

const INK = 'var(--umbra)';
const CORONA = 'var(--corona)';
const TRACK = 'var(--penumbra)';

// ---------------------------------------------------------------- rendering

function logo(): string {
  return `<a class="logo" href="/" aria-label="Totality">
    ${eclipseSvg({ fraction: LOGO_FRACTION, ink: 'currentColor', label: '' })}<span>totality</span></a>`;
}

function render() {
  if (!isConfigured) return show('setup', setupView);
  if (isBlockPage) return show('blocked', blockedView);
  if (!user) return show('signed-out', signedOutView);
  const st = sessionState(session);
  if (st.kind === 'active') return show('active', activeView);
  return show('idle', idleView);
}

/** Re-render the whole view only when the screen changes; ticks update in place. */
function show(next: NonNullable<typeof view>, build: () => string) {
  document.body.dataset.view = next;
  if (view !== next) {
    view = next;
    app.innerHTML = build();
    bind();
  }
  tick();
}

function setupView(): string {
  return `<main class="center">
    ${logo()}
    <p class="lead">Firebase isn't configured yet.</p>
    <p class="muted">Copy <code>web/.env.example</code> to <code>web/.env</code> and fill in your project's web config,
    or run <code>npm run dev:emulators</code> to try it locally.</p>
  </main>`;
}

function signedOutView(): string {
  return `<main class="center">
    ${logo()}
    <h1>Everything off, everywhere, for a set time.</h1>
    <p class="lead">One tap and every screen you own goes dark, then returns.</p>
    <button class="primary" data-action="sign-in">Sign in with Google</button>
    <p class="error" role="alert"></p>
  </main>`;
}

function idleView(): string {
  const presets = PRESETS.map(
    (m) => `<button class="chip" data-preset="${m}" aria-pressed="${m === chosen}">${m} min</button>`,
  ).join('');
  return `<header class="bar">${logo()}
      <div class="account"><span class="email"></span><button class="link" data-action="sign-out">Sign out</button></div>
    </header>
    <main class="center">
      <h1>How long?</h1>
      <div class="chips" role="group" aria-label="Duration">${presets}
        <label class="chip custom"><input type="number" min="1" max="480" step="1" inputmode="numeric"
          aria-label="Custom minutes" placeholder="Other" data-custom /> min</label>
      </div>
      <button class="primary big" data-action="start"></button>
      <p class="muted" data-back></p>
      <p class="error" role="alert"></p>
    </main>
    <section class="sites" aria-labelledby="sites-title">
      <h2 id="sites-title">Sites during a session</h2>
      <p class="muted">Browsers only open these. Leave it empty for no web at all.</p>
      <ul class="site-list" data-sites></ul>
      <form class="site-add" data-site-form>
        <input type="text" inputmode="url" autocomplete="off" spellcheck="false" placeholder="docs.google.com"
          aria-label="Add a site" data-site-input />
        <button class="chip" type="submit">Add</button>
      </form>
    </section>`;
}

function blockedView(): string {
  const site = blockedSite ? normalizeDomain(blockedSite) ?? blockedSite : 'This site';
  return `<main class="center blocked">
    ${logo()}
    <h1>Not now.</h1>
    <p class="lead"><strong>${escapeHtml(site)}</strong> is off until your session ends.</p>
    <p class="muted" data-until></p>
    <ul class="site-list links" data-sites></ul>
  </main>`;
}

function escapeHtml(s: string): string {
  return s.replace(/[&<>"']/g, (c) => `&#${c.charCodeAt(0)};`);
}

/** The allowed sites: removable chips on the home view, plain links on the block page. */
function renderSites() {
  const list = app.querySelector<HTMLUListElement>('[data-sites]');
  if (!list) return;
  if (view === 'blocked') {
    list.innerHTML = domains
      .map((d) => `<li><a href="https://${escapeHtml(d)}/">${escapeHtml(d)}</a></li>`)
      .join('');
    return;
  }
  list.innerHTML = domains.length
    ? domains
        .map(
          (d) => `<li class="chip site">${escapeHtml(d)}<button type="button" class="remove" data-remove="${escapeHtml(d)}"
            aria-label="Remove ${escapeHtml(d)}">×</button></li>`,
        )
        .join('')
    : '<li class="muted empty">No sites. The web is off during a session.</li>';
  list.querySelectorAll<HTMLButtonElement>('[data-remove]').forEach((b) =>
    b.addEventListener('click', () => saveDomains(domains.filter((d) => d !== b.dataset.remove))),
  );
}

function saveDomains(next: string[]) {
  if (!user) return;
  setAllowedDomains(user.uid, cleanDomains(next)).catch(showError);
}

function activeView(): string {
  return `<main class="center session">
    <div class="eclipse" aria-hidden="true">${liveEclipseSvg({ sky: INK, corona: CORONA, track: TRACK })}</div>
    <p class="timer" data-remaining aria-live="off"></p>
    <p class="muted" data-until></p>
    <button class="hold" data-action="end"><span class="fill"></span><span class="label">Hold to end early</span></button>
    <p class="error" role="alert"></p>
  </main>`;
}

/** Per-second updates without rebuilding the DOM. */
function tick() {
  const st = sessionState(session);
  if (view === 'blocked') {
    setText(
      '[data-until]',
      st.kind === 'active'
        ? `Back at ${formatClock(st.endsAt)}.${domains.length ? ' Still on:' : ''}`
        : user
          ? 'Your session is over. You can go back to this page.'
          : '',
    );
    return;
  }
  if (view === 'active' && st.kind !== 'active') return render();
  if (view !== 'active' && st.kind === 'active' && user) return render();

  if (st.kind === 'active') {
    const remaining = formatRemaining(st.remainingMs);
    setText('[data-remaining]', remaining);
    setText('[data-until]', `Everything off. Back at ${formatClock(st.endsAt)}.`);
    app.querySelector('.eclipse .ring')?.setAttribute('d', ringPath(st.elapsedFraction));
    document.title = `${remaining} · Totality`;
  } else {
    document.title = 'Totality';
    if (view === 'idle') {
      setText('.email', user?.email ?? '');
      setText('[data-action="start"]', isValidDuration(chosen) ? `Start · ${chosen} min` : 'Pick 1 to 480 min');
      setText('[data-back]', isValidDuration(chosen) ? `Back at ${formatClock(new Date(Date.now() + chosen * 60_000))}.` : '');
      const btn = app.querySelector<HTMLButtonElement>('[data-action="start"]');
      if (btn) btn.disabled = !isValidDuration(chosen);
    }
  }
}

function setText(sel: string, text: string) {
  const el = app.querySelector(sel);
  if (el && el.textContent !== text) el.textContent = text;
}

function showError(e: unknown) {
  const msg = e instanceof Error ? e.message : String(e);
  setText('.error', msg.replace(/^Firebase:\s*/, ''));
}

// ---------------------------------------------------------------- events

function bind() {
  app.querySelector('[data-action="sign-in"]')?.addEventListener('click', () => {
    signInWithPopup(auth, googleProvider).catch(showError);
  });
  app.querySelector('[data-action="sign-out"]')?.addEventListener('click', () => {
    signOut(auth).catch(showError);
  });

  app.querySelectorAll<HTMLButtonElement>('[data-preset]').forEach((b) =>
    b.addEventListener('click', () => {
      chosen = Number(b.dataset.preset);
      app.querySelectorAll('[data-preset]').forEach((x) => x.setAttribute('aria-pressed', String(x === b)));
      const custom = app.querySelector<HTMLInputElement>('[data-custom]');
      if (custom) custom.value = '';
      tick();
    }),
  );
  app.querySelector<HTMLInputElement>('[data-custom]')?.addEventListener('input', (e) => {
    const v = (e.target as HTMLInputElement).value;
    if (v === '') return;
    chosen = Number(v);
    app.querySelectorAll('[data-preset]').forEach((x) => x.setAttribute('aria-pressed', 'false'));
    tick();
  });

  app.querySelector<HTMLButtonElement>('[data-action="start"]')?.addEventListener('click', async (e) => {
    const btn = e.currentTarget as HTMLButtonElement;
    if (!user || !isValidDuration(chosen)) return;
    btn.disabled = true;
    try {
      await startSession(user.uid, chosen);
    } catch (err) {
      showError(err);
      btn.disabled = false;
    }
  });

  const hold = app.querySelector<HTMLButtonElement>('[data-action="end"]');
  if (hold) bindHold(hold);

  app.querySelector<HTMLFormElement>('[data-site-form]')?.addEventListener('submit', (e) => {
    e.preventDefault();
    const input = app.querySelector<HTMLInputElement>('[data-site-input]')!;
    const d = normalizeDomain(input.value);
    if (!d) return setText('.error', `"${input.value.trim()}" isn't a site. Try something like docs.google.com.`);
    setText('.error', '');
    input.value = '';
    saveDomains([...domains, d]);
  });
  renderSites();
}

/** Ending early takes a deliberate 3-second press: friction, not a wall. */
function bindHold(btn: HTMLButtonElement) {
  const HOLD_MS = 3000;
  let timer: number | undefined;
  const cancel = () => {
    clearTimeout(timer);
    btn.classList.remove('holding');
  };
  const begin = (e: Event) => {
    e.preventDefault();
    btn.classList.add('holding');
    timer = window.setTimeout(async () => {
      btn.classList.remove('holding');
      if (!user) return;
      try {
        await endSessionEarly(user.uid);
      } catch (err) {
        showError(err);
      }
    }, HOLD_MS);
  };
  btn.addEventListener('pointerdown', begin);
  btn.addEventListener('keydown', (e) => {
    if ((e.key === ' ' || e.key === 'Enter') && !e.repeat) begin(e);
  });
  ['pointerup', 'pointerleave', 'pointercancel', 'keyup', 'blur'].forEach((t) => btn.addEventListener(t, cancel));
}

// ---------------------------------------------------------------- wiring

onAuthStateChanged(auth, (u) => {
  user = u;
  unwatch?.();
  unwatch = null;
  session = null;
  domains = [];
  if (u) {
    unwatch = watchUser(
      u.uid,
      (d) => {
        session = d.session;
        domains = d.domains;
        render();
        renderSites();
      },
      showError,
    );
  }
  render();
});

ticker = window.setInterval(tick, 1000);
window.addEventListener('beforeunload', () => clearInterval(ticker));
render();
