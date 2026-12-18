import { describe, expect, it } from 'vitest';
import { computeXpTrustBreakdown } from '@/lib/playScoring';

function assertAccountingInvariants(b: ReturnType<typeof computeXpTrustBreakdown>) {
  expect(b.historicalXp).toBeGreaterThanOrEqual(0);
  expect(b.clientRecordedXp).toBeGreaterThanOrEqual(0);
  expect(b.pendingOfflineXp).toBeGreaterThanOrEqual(0);
  expect(b.historicalXp + b.clientRecordedXp + b.pendingOfflineXp).toBe(b.totalDisplayXp);

  if (b.serverSummaryStatus === 'loaded') {
    expect(b.serverDerivedXp).not.toBeNull();
    expect(b.verifiedXp).toBeLessThanOrEqual(b.serverDerivedXp!);
    expect(b.verifiedXp + b.unverifiedServerDerivedXp!).toBe(b.serverDerivedXp);
  } else {
    expect(b.serverDerivedXp).toBeNull();
    expect(b.unverifiedServerDerivedXp).toBeNull();
    expect(b.verifiedXp).toBe(0);
  }
}

describe('computeXpTrustBreakdown accounting model', () => {
  it('handles historical XP with no server ledger', () => {
    const res = computeXpTrustBreakdown({
      totalLocalXp: 120,
      legacyBaseXp: 120,
      xpEvents: {},
      pendingSubmissions: [],
      serverDerivedXp: null,
      verifiedXp: 0,
      serverSummaryStatus: 'idle',
    });
    assertAccountingInvariants(res);
    expect(res.historicalXp).toBe(120);
    expect(res.clientRecordedXp).toBe(0);
    expect(res.pendingOfflineXp).toBe(0);
  });

  it('tracks pending offline XP and drops pendingOfflineXp cleanly once accepted by server even with streak differences', () => {
    const pending = computeXpTrustBreakdown({
      totalLocalXp: 48,
      legacyBaseXp: 0,
      xpEvents: { 'sess-1': 48 },
      pendingSubmissions: [{ sessionId: 'sess-1', xp: 40 }],
      serverDerivedXp: null,
      verifiedXp: 0,
      serverSummaryStatus: 'unavailable',
    });
    assertAccountingInvariants(pending);
    expect(pending.pendingOfflineXp).toBe(48);
    expect(pending.clientRecordedXp).toBe(0);
    expect(pending.pendingSubmissionsCount).toBe(1);

    // After server commits canonical 40 XP (while local includes +20% streak = 48): no residual overlap!
    const accepted = computeXpTrustBreakdown({
      totalLocalXp: 48,
      legacyBaseXp: 0,
      xpEvents: { 'sess-1': 48 },
      pendingSubmissions: [],
      serverDerivedXp: 40,
      verifiedXp: 0,
      serverSummaryStatus: 'loaded',
    });
    assertAccountingInvariants(accepted);
    expect(accepted.pendingOfflineXp).toBe(0);
    expect(accepted.clientRecordedXp).toBe(48);
    expect(accepted.serverDerivedXp).toBe(40);
    expect(accepted.unverifiedServerDerivedXp).toBe(40);
    expect(accepted.verifiedXp).toBe(0);
  });

  it('reconciles historical XP + multiple accepted sessions + unavailable/error states cleanly', () => {
    const combined = computeXpTrustBreakdown({
      totalLocalXp: 245,
      legacyBaseXp: 100,
      xpEvents: { 'sess-1': 40, 'sess-2': 50, 'sess-3': 55 },
      pendingSubmissions: [],
      serverDerivedXp: 145,
      verifiedXp: 0,
      serverSummaryStatus: 'loaded',
    });
    assertAccountingInvariants(combined);
    expect(combined.historicalXp).toBe(100);
    expect(combined.clientRecordedXp).toBe(145);
    expect(combined.serverDerivedXp).toBe(145);

    const errored = computeXpTrustBreakdown({
      totalLocalXp: 245,
      legacyBaseXp: 100,
      xpEvents: { 'sess-1': 40, 'sess-2': 50, 'sess-3': 55 },
      pendingSubmissions: [],
      serverDerivedXp: 145, // stale input must never leak when status is error
      verifiedXp: 50,
      serverSummaryStatus: 'error',
    });
    assertAccountingInvariants(errored);
    expect(errored.serverDerivedXp).toBeNull();
    expect(errored.verifiedXp).toBe(0);
  });
});
