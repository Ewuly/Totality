// Which websites stay reachable during a session. Pure logic, mirrored in
// android/.../Sites.kt and mac/Totality/Sites.swift (same cases in their tests).
//
// The rule, on every device: during a session a browser only shows the sites in
// allow.domains. An empty list means no web at all. A domain also allows its
// subdomains: "google.com" allows "docs.google.com", not the other way round.

/** Reachable in every session, so allowed Google sites can still sign you in. */
export const ALWAYS_ALLOWED = ['accounts.google.com'];

const LABEL = '[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?';
const DOMAIN = new RegExp(`^(?=.{1,253}$)${LABEL}(?:\\.${LABEL})+$`);

/**
 * "https://www.YouTube.com/watch?v=1" → "youtube.com". Accepts what people type
 * or what a browser's address bar shows. Null if it isn't a domain.
 */
export function normalizeDomain(input: string): string | null {
  let s = input.trim().toLowerCase();
  s = s.replace(/^[a-z][a-z0-9+.-]*:\/\//, ''); // scheme
  s = s.split(/[/?#]/, 1)[0]; // path, query, fragment
  s = s.replace(/^[^@]*@/, ''); // user:password@
  s = s.replace(/:\d*$/, ''); // port
  s = s.replace(/\.$/, ''); // trailing dot
  s = s.replace(/^\*\./, '').replace(/^www\./, '');
  return DOMAIN.test(s) ? s : null;
}

/** True if [host] is one of [domains] or a subdomain of one. Both sides are normalized. */
export function isAllowedHost(host: string, domains: readonly string[]): boolean {
  const h = normalizeDomain(host);
  if (!h) return false;
  return [...domains, ...ALWAYS_ALLOWED].some((d) => {
    const n = normalizeDomain(d);
    return n !== null && (h === n || h.endsWith(`.${n}`));
  });
}

/**
 * A full URL from a browser tab. Only web pages are checked: the browser's own
 * pages (new tab, settings, about:blank, files) always pass.
 */
export function isAllowedUrl(url: string, domains: readonly string[]): boolean {
  const m = /^(https?):\/\/([^/?#]*)/i.exec(url.trim());
  if (!m) return true;
  return isAllowedHost(m[2], domains);
}

/** Cleans a user-edited list: normalized, no duplicates, sorted, at most 200. */
export function cleanDomains(inputs: readonly string[]): string[] {
  const out = new Set<string>();
  for (const i of inputs) {
    const d = normalizeDomain(i);
    if (d) out.add(d);
  }
  return [...out].sort().slice(0, 200);
}

/** Where a blocked tab is sent: this website's /blocked page. */
export function blockPageUrl(projectId: string, host: string): string {
  return `https://${projectId}.web.app/blocked?site=${encodeURIComponent(host)}`;
}

/** The block page itself must never be blocked. */
export function blockPageHosts(projectId: string): string[] {
  return [`${projectId}.web.app`, `${projectId}.firebaseapp.com`];
}
