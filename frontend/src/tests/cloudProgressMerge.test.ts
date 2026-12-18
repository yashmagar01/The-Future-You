import { describe, expect, it } from 'vitest';
import { mergePlayXpEvents } from '@/lib/cloudProgress';

describe('mergePlayXpEvents', () => {
  it('merges distinct offline session XP events without losing either device reward', () => {
    const merged = mergePlayXpEvents(
      { 'sess-web-1': 50 },
      { 'sess-android-1': 40 }
    );
    expect(merged).toEqual({
      'sess-web-1': 50,
      'sess-android-1': 40,
    });
    const total = Object.values(merged).reduce((sum, val) => sum + val, 0);
    expect(total).toBe(90);
  });

  it('deduplicates identical session IDs using max instead of double counting', () => {
    const merged = mergePlayXpEvents(
      { 'sess-1': 40, 'sess-bad': -10 },
      { 'sess-1': 48, 'sess-zero': 0 }
    );
    expect(merged).toEqual({ 'sess-1': 48 });
  });
});
