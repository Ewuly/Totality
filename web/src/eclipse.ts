// The Totality mark, drawn live: a black moon inside its corona ring.
// The ring always ends at 12 o'clock and reaches back as time passes, so the gap
// right after 12 is the time left. At 5/6 elapsed this is exactly the logo.
// Geometry matches the logo (100×100 grid, ring 50→38, moon r=28).

const C = 50;
const R_OUT = 50;
const R_IN = 38;

function point(r: number, turn: number): string {
  const a = turn * 2 * Math.PI;
  return `${(C + r * Math.sin(a)).toFixed(2)} ${(C - r * Math.cos(a)).toFixed(2)}`;
}

/** Annular sector ending at 12 o'clock, `fraction` of a full turn long (0..1). */
export function ringPath(fraction: number): string {
  const f = Math.min(1, Math.max(0, fraction));
  if (f <= 0) return '';
  if (f >= 0.9999) {
    return `M50 0 A50 50 0 1 1 49.99 0 Z M50 ${C - R_IN} A${R_IN} ${R_IN} 0 1 0 50.01 ${C - R_IN} Z`;
  }
  const start = 1 - f;
  const large = f > 0.5 ? 1 : 0;
  return [
    `M${point(R_OUT, start)}`,
    `A${R_OUT} ${R_OUT} 0 ${large} 1 ${point(R_OUT, 1)}`,
    `L${point(R_IN, 1)}`,
    `A${R_IN} ${R_IN} 0 ${large} 0 ${point(R_IN, start)}`,
    'Z',
  ].join(' ');
}

/** The static logo: ring open for the last sixth of the turn. */
export const LOGO_FRACTION = 5 / 6;

export function eclipseSvg(opts: { fraction: number; ink: string; label: string }): string {
  return `<svg viewBox="0 0 100 100" role="img" aria-label="${opts.label}">
    <path class="ring" fill-rule="evenodd" fill="${opts.ink}" d="${ringPath(opts.fraction)}"/>
    <circle cx="50" cy="50" r="28" fill="${opts.ink}"/>
  </svg>`;
}

/**
 * The session screen: a real eclipse on a black sky. The moon is black and
 * only shows through the corona around it; the corona fills as time passes.
 */
export function liveEclipseSvg(opts: { sky: string; corona: string; track: string }): string {
  return `<svg viewBox="-12 -12 124 124" aria-hidden="true" overflow="visible">
    <path fill-rule="evenodd" fill="${opts.track}" d="${ringPath(1)}"/>
    <path class="ring" fill-rule="evenodd" fill="${opts.corona}" d="${ringPath(0)}"/>
    <circle cx="50" cy="50" r="38.5" fill="${opts.sky}"/>
  </svg>`;
}
