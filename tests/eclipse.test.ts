import { describe, expect, it } from 'vitest';
import { LOGO_FRACTION, ringPath } from '../web/src/eclipse';

describe('ringPath', () => {
  it('at 5/6 of the session draws exactly the logo ring', () => {
    // Logo: M93.30 25 A50 50 0 1 1 50 0 L50 12 A38 38 0 1 0 82.91 31 Z
    expect(ringPath(LOGO_FRACTION)).toBe(
      'M93.30 25.00 A50 50 0 1 1 50.00 0.00 L50.00 12.00 A38 38 0 1 0 82.91 31.00 Z',
    );
  });
  it('is empty at the start and a closed ring at the end', () => {
    expect(ringPath(0)).toBe('');
    expect(ringPath(1)).toContain('Z M50 12');
  });
});
