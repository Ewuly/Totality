import { describe, expect, it } from 'vitest';
import {
  blockPageHosts,
  blockPageUrl,
  cleanDomains,
  isAllowedHost,
  isAllowedUrl,
  normalizeDomain,
} from '../web/src/sites';

// The same cases live in android/app/src/test/.../SitesTest.kt and
// mac/TotalityTests/SitesTests.swift. Change all three together.

describe('normalizeDomain', () => {
  it.each([
    ['youtube.com', 'youtube.com'],
    ['  YouTube.COM ', 'youtube.com'],
    ['https://www.youtube.com/watch?v=1', 'youtube.com'],
    ['http://docs.google.com:443/document/d/x', 'docs.google.com'],
    ['m.youtube.com/', 'm.youtube.com'],
    ['*.reddit.com', 'reddit.com'],
    ['example.com.', 'example.com'],
    ['user:pw@example.com', 'example.com'],
    ['news.ycombinator.com#top', 'news.ycombinator.com'],
  ])('%s → %s', (input, out) => {
    expect(normalizeDomain(input)).toBe(out);
  });

  it.each(['', 'localhost', 'cats and dogs', 'search terms', 'chrome://newtab', '-bad-.com', 'a..b'])(
    'rejects %j',
    (input) => {
      expect(normalizeDomain(input)).toBeNull();
    },
  );
});

describe('isAllowedHost', () => {
  const list = ['google.com', 'notion.so', 'docs.github.com'];

  it('allows a listed domain and its subdomains', () => {
    expect(isAllowedHost('google.com', list)).toBe(true);
    expect(isAllowedHost('www.google.com', list)).toBe(true);
    expect(isAllowedHost('docs.google.com', list)).toBe(true);
    expect(isAllowedHost('www.notion.so', list)).toBe(true);
  });

  it('does not allow a parent or a look-alike', () => {
    expect(isAllowedHost('github.com', list)).toBe(false);
    expect(isAllowedHost('notgoogle.com', list)).toBe(false);
    expect(isAllowedHost('google.com.evil.io', list)).toBe(false);
  });

  it('blocks everything with an empty list, except Google sign-in', () => {
    expect(isAllowedHost('youtube.com', [])).toBe(false);
    expect(isAllowedHost('accounts.google.com', [])).toBe(true);
  });

  it('rejects things that are not hosts', () => {
    expect(isAllowedHost('cats', list)).toBe(false);
  });
});

describe('isAllowedUrl', () => {
  it('checks web pages by host', () => {
    expect(isAllowedUrl('https://docs.google.com/x', ['google.com'])).toBe(true);
    expect(isAllowedUrl('https://www.youtube.com/', ['google.com'])).toBe(false);
    expect(isAllowedUrl('HTTP://YOUTUBE.COM', [])).toBe(false);
  });

  it("lets the browser's own pages through", () => {
    for (const u of ['about:blank', 'chrome://newtab/', 'favorites://', 'file:///Users/me/a.html', '']) {
      expect(isAllowedUrl(u, [])).toBe(true);
    }
  });
});

describe('cleanDomains', () => {
  it('normalizes, dedupes and sorts', () => {
    expect(cleanDomains(['https://www.Notion.so/x', 'notion.so', 'cats', 'docs.google.com'])).toEqual([
      'docs.google.com',
      'notion.so',
    ]);
  });
});

describe('block page', () => {
  it('lives on the Firebase Hosting site', () => {
    expect(blockPageUrl('my-proj', 'youtube.com')).toBe('https://my-proj.web.app/blocked?site=youtube.com');
    expect(isAllowedHost('my-proj.web.app', blockPageHosts('my-proj'))).toBe(true);
  });
});
