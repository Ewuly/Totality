import { describe, expect, it } from 'vitest';
import { formatRemaining, isValidDuration, sessionState, type Session } from '../web/src/session';

const start = new Date('2026-12-11T14:30:00Z');
const s50: Session = { startedAt: start, durationMin: 50, startedFrom: 'web', endedAt: null };
const at = (min: number) => new Date(start.getTime() + min * 60_000);

describe('sessionState', () => {
  it('is idle without a session', () => {
    expect(sessionState(null).kind).toBe('idle');
  });

  it('is active during the session, with the right end time', () => {
    const st = sessionState(s50, at(10));
    expect(st.kind).toBe('active');
    if (st.kind !== 'active') return;
    expect(st.endsAt.toISOString()).toBe('2026-12-11T15:20:00.000Z');
    expect(st.remainingMs).toBe(40 * 60_000);
    expect(st.elapsedFraction).toBeCloseTo(0.2);
  });

  it('is idle exactly at the end and after', () => {
    expect(sessionState(s50, at(50)).kind).toBe('idle');
    expect(sessionState(s50, at(51)).kind).toBe('idle');
  });

  it('is idle once ended early', () => {
    expect(sessionState({ ...s50, endedAt: at(5) }, at(10)).kind).toBe('idle');
  });
});

describe('formatRemaining', () => {
  it('formats minutes and hours, rounding up', () => {
    expect(formatRemaining(49 * 60_000 + 4_200)).toBe('49:05');
    expect(formatRemaining(62 * 60_000 + 5_000)).toBe('1:02:05');
    expect(formatRemaining(1)).toBe('0:01');
    expect(formatRemaining(0)).toBe('0:00');
  });
});

describe('isValidDuration', () => {
  it('accepts 1..480 whole minutes only', () => {
    expect(isValidDuration(1)).toBe(true);
    expect(isValidDuration(480)).toBe(true);
    expect(isValidDuration(0)).toBe(false);
    expect(isValidDuration(481)).toBe(false);
    expect(isValidDuration(12.5)).toBe(false);
  });
});
