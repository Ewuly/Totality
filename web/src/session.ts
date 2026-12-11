// Pure session logic — no Firebase imports, so it can be unit-tested and
// mirrored 1:1 in the Mac (Swift) and Android (Kotlin) clients.

export type Device = 'web' | 'mac' | 'android';

export interface Session {
  startedAt: Date;
  durationMin: number;
  startedFrom: Device;
  endedAt: Date | null;
}

export type SessionState =
  | { kind: 'idle' }
  | {
      kind: 'active';
      endsAt: Date;
      remainingMs: number;
      /** 0 at the start, 1 at the end. */
      elapsedFraction: number;
    };

export const MIN_DURATION = 1;
export const MAX_DURATION = 480;
export const PRESETS = [25, 50, 90] as const;

export function endsAt(s: Session): Date {
  return new Date(s.startedAt.getTime() + s.durationMin * 60_000);
}

export function sessionState(s: Session | null | undefined, now: Date = new Date()): SessionState {
  if (!s || s.endedAt) return { kind: 'idle' };
  const end = endsAt(s);
  const remainingMs = end.getTime() - now.getTime();
  if (remainingMs <= 0) return { kind: 'idle' };
  const total = s.durationMin * 60_000;
  const elapsedFraction = Math.min(1, Math.max(0, 1 - remainingMs / total));
  return { kind: 'active', endsAt: end, remainingMs, elapsedFraction };
}

export function isValidDuration(min: number): boolean {
  return Number.isInteger(min) && min >= MIN_DURATION && min <= MAX_DURATION;
}

/** 49:05 under an hour, 1:02:05 above. Rounds up so "0:00" only shows at the very end. */
export function formatRemaining(ms: number): string {
  const total = Math.max(0, Math.ceil(ms / 1000));
  const h = Math.floor(total / 3600);
  const m = Math.floor((total % 3600) / 60);
  const s = total % 60;
  const pad = (n: number) => String(n).padStart(2, '0');
  return h > 0 ? `${h}:${pad(m)}:${pad(s)}` : `${m}:${pad(s)}`;
}

/** "15:20" in the device's locale, 24-hour. */
export function formatClock(d: Date): string {
  return d.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', hour12: false });
}
