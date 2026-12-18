import { useEffect, useMemo, useState } from 'react';
import confetti from 'canvas-confetti';
import { Dialog, DialogContent, DialogHeader, DialogTitle, DialogDescription } from '@/components/ui/dialog';
import { Button } from '@/components/ui/button';
import { Award, ArrowRight, RotateCcw, Star, Trophy, Zap } from 'lucide-react';
import { usePlay, type LevelResult } from '@/contexts/PlayContext';
import { findBadge, PLAY_LEVELS, type GamificationBadge } from '@/data/playLevels';
import { analytics } from '@/lib/analytics';
import { api } from '@/lib/api';
import { useAuth } from '@/contexts/AuthContext';
import { CertificateModal } from './CertificateModal';

interface LevelCompleteModalProps {
  open: boolean;
  result: LevelResult | null;
  onClose: () => void;
  onPlayAgain: () => void;
  onNextLevel: () => void;
}

export function LevelCompleteModal({ open, result, onClose, onPlayAgain, onNextLevel }: LevelCompleteModalProps) {
  const { user } = useAuth();
  const { xpBreakdown } = usePlay();
  const [certificateOpen, setCertificateOpen] = useState(false);
  const [leaderboard, setLeaderboard] = useState<Array<{ user_id: string; name?: string; score: number; stars: number; xp: number; recorded_at?: string; demo?: boolean }>>([]);
  const [leaderboardLoading, setLeaderboardLoading] = useState(false);
  const cleared = !!result?.cleared;
  const isFinalLevel = result?.level.level === PLAY_LEVELS.length;
  const earnedBadges = useMemo(
    () => (result?.badgesEarned ?? []).map((id) => findBadge(id)).filter((b): b is GamificationBadge => !!b),
    [result?.badgesEarned]
  );

  // Score comparison: how this clear stacks against other members who completed the level.
  useEffect(() => {
    if (!open || !cleared || !result) return;
    let cancelled = false;
    const load = async () => {
      try {
        setLeaderboardLoading(true);
        const entries = await api.fetchLeaderboard(result.levelId);
        // Real members only — hide any legacy seeded/demo rows from the board.
        const realEntries = entries.filter(
          (entry) => entry.demo !== true && !String(entry.user_id || '').startsWith('demo-')
        );
        if (!cancelled) setLeaderboard(realEntries);
      } catch {
        if (!cancelled) setLeaderboard([]);
      } finally {
        if (!cancelled) setLeaderboardLoading(false);
      }
    };
    load();
    return () => { cancelled = true; };
  }, [open, cleared, result]);

  const myLeaderboardEntry = leaderboard.find((e) => user?.id && e.user_id === user.id) ?? null;
  const myLeaderboardRank = myLeaderboardEntry ? leaderboard.indexOf(myLeaderboardEntry) + 1 : 0;

  useEffect(() => {
    if (open && cleared && result && !result.alreadyClaimed) {
      const end = Date.now() + 1200;
      const frame = () => {
        confetti({
          particleCount: 90,
          spread: 70,
          startVelocity: 55,
          origin: { y: 0.6 },
          colors: ['#10B981', '#0EA5E9', '#F59E0B', '#8B5CF6'],
        });
        if (Date.now() < end) requestAnimationFrame(frame);
      };
      requestAnimationFrame(frame);
      analytics.trackPlayCompleted(result.levelId, result.level.level, result.score, result.stars).catch(() => {});
    }
  }, [open, cleared, result]);

  const handleClose = () => {
    setCertificateOpen(false);
    onClose();
  };

  return (
    <>
      <Dialog open={open && !!result && !certificateOpen} onOpenChange={(o) => { if (!o) handleClose(); }}>
        <DialogContent className="sm:max-w-md text-center">
          {result && (
            <>
              <DialogHeader className="text-center items-center gap-1">
                <div
                  className={`mx-auto w-16 h-16 rounded-full border-2 flex items-center justify-center ${
                    cleared
                      ? 'bg-emerald-500/10 border-emerald-500/40'
                      : 'bg-amber-500/10 border-amber-500/40'
                  }`}
                >
                  {cleared ? (
                    <Trophy className="h-8 w-8 text-emerald-500" />
                  ) : (
                    <SparklesIcon />
                  )}
                </div>
                <DialogTitle className="text-2xl">
                  {cleared ? `Level ${result.level.level} Complete!` : `Level ${result.level.level} Scored`}
                </DialogTitle>
                                                <DialogDescription>
                  {cleared
                    ? isFinalLevel
                      ? 'You cleared the final level. Your certificate is ready to download.'
                      : `Nice work — Level ${result.level.level} cleared. Your certificate for this level is ready.`
                    : `You need ${result.level.unlockAfterScore}+ to clear this level. Every rep counts — try again and unlock your certificate.`}
                </DialogDescription>
              </DialogHeader>

              {/* Score + stars — the hero of the screen */}
              <div className="pt-1">
                <p className={`text-6xl font-extrabold leading-none ${cleared ? 'text-primary' : 'text-amber-500'}`}>
                  {Math.round(result.score)}
                </p>
                <div className="mt-3 flex items-center justify-center gap-1.5">
                  {[1, 2, 3].map((i) => (
                    <Star
                      key={i}
                      className={`h-6 w-6 ${i <= result.stars ? 'text-amber-400 fill-amber-400' : 'text-muted-foreground/30 fill-none'}`}
                    />
                  ))}
                </div>
                <p className="mt-2 text-xs font-medium text-muted-foreground">
                  Pass benchmark {result.level.unlockAfterScore}+
                </p>
              </div>

              {/* Transparent score breakdown — no mystery marks */}
              {result.breakdown && result.breakdown.parts.length > 0 && (
                <div className="rounded-2xl border bg-muted/40 p-3 text-left">
                  <p className="text-[10px] font-bold uppercase tracking-wide text-muted-foreground">
                    How this score was earned
                  </p>
                  <ul className="mt-1.5 space-y-1">
                    {result.breakdown.parts.map((part) => (
                      <li key={part.label} className="flex items-start justify-between gap-3 text-xs">
                        <span>
                          <span className="font-semibold text-foreground/90">{part.label}</span>
                          <span className="block text-[10px] text-muted-foreground">{part.detail}</span>
                        </span>
                        <span className="shrink-0 font-bold tabular-nums">{part.points}/{part.max}</span>
                      </li>
                    ))}
                  </ul>
                  {!cleared && (
                    <p className="mt-2 text-[11px] font-medium text-amber-700">
                      Speak for the full time and tick more challenges to raise your score.
                    </p>
                  )}
                </div>
              )}

              {/* Compact badge chips + XP */}
              {cleared && (
                <div className="space-y-3">
                  {earnedBadges.length > 0 && (
                    <div className="flex flex-wrap justify-center gap-1.5">
                      {earnedBadges.map((badge) => (
                        <span
                          key={badge.id}
                          className="inline-flex items-center gap-1.5 rounded-full border border-emerald-500/30 bg-emerald-500/10 px-3 py-1 text-xs font-semibold text-emerald-700"
                        >
                          {badge.title}
                        </span>
                      ))}
                    </div>
                  )}
                  <div className="flex items-center justify-center gap-4 text-sm font-semibold text-foreground/80">
                    <span className="inline-flex items-center gap-1">
                      <Zap className="h-4 w-4 text-amber-500" />
                      +{result.xpEarned} XP
                      <span className="text-[11px] font-normal text-muted-foreground">
                        {xpBreakdown.pendingSubmissionsCount > 0 ? '(pending sync)' : '(unverified score)'}
                      </span>
                    </span>
                    {leaderboardLoading ? (
                      <span className="text-muted-foreground">Ranking…</span>
                    ) : myLeaderboardRank > 0 ? (
                      <span className="text-muted-foreground">
                        Ranked #{myLeaderboardRank}
                        {leaderboard.length > 1 ? ` of ${leaderboard.length}` : ''}
                      </span>
                    ) : null}
                  </div>

                  {/* Community score comparison list */}
                  <div className="rounded-2xl border bg-muted/40 p-3 text-left">
                    <div className="mb-2 flex items-center justify-between gap-2">
                      <p className="text-[10px] font-bold uppercase tracking-wide text-muted-foreground">
                        Community scores
                      </p>
                      {myLeaderboardRank > 0 && (
                        <span className="text-[11px] font-semibold text-primary">
                          You're #{myLeaderboardRank} of {leaderboard.length}
                        </span>
                      )}
                    </div>
                    {leaderboardLoading ? (
                      <p className="py-2 text-center text-xs text-muted-foreground">Comparing your score…</p>
                    ) : leaderboard.length > 0 ? (
                      <ol className="space-y-1">
                        {leaderboard.slice(0, 5).map((entry, index) => {
                          const isMe = !!user?.id && entry.user_id === user.id;
                          return (
                            <li
                              key={`${entry.user_id}-${index}`}
                              className={`flex items-center gap-2 rounded-lg px-2 py-1.5 text-sm ${
                                isMe ? 'bg-primary/10 ring-1 ring-primary/30' : ''
                              }`}
                            >
                              <span className="w-5 text-center text-xs font-bold text-muted-foreground">{index + 1}</span>
                              <span className="flex-1 truncate font-medium">
                                {isMe ? 'You' : entry.name || 'Member'}
                              </span>
                              <span className="tabular-nums font-bold">{entry.score}</span>
                            </li>
                          );
                        })}
                        {myLeaderboardRank > 5 && myLeaderboardEntry && (
                          <li className="flex items-center gap-2 rounded-lg bg-primary/10 px-2 py-1.5 text-sm ring-1 ring-primary/30">
                            <span className="w-5 text-center text-xs font-bold text-muted-foreground">{myLeaderboardRank}</span>
                            <span className="flex-1 truncate font-medium">You</span>
                            <span className="tabular-nums font-bold">{myLeaderboardEntry.score}</span>
                          </li>
                        )}
                      </ol>
                    ) : (
                      <p className="py-2 text-center text-xs text-muted-foreground">
                        You're the first to clear this level — your score is on the board!
                      </p>
                    )}
                  </div>
                </div>
              )}

              {result.alreadyClaimed && (
                <p className="text-xs text-muted-foreground">
                  This recording was already counted. Replays only award XP for improvement.
                </p>
              )}

              <div className="flex flex-col gap-2 pt-1">
                {cleared ? (
                  <Button
                    className="w-full bg-brand-green hover:bg-brand-green/90 text-white font-bold"
                    onClick={onNextLevel}
                    disabled={isFinalLevel}
                  >
                    {isFinalLevel ? 'Quest Complete' : 'Next Level'}
                    {!isFinalLevel && <ArrowRight className="ml-1 h-4 w-4" />}
                  </Button>
                ) : (
                  <Button className="w-full bg-brand-green hover:bg-brand-green/90 text-white font-bold" onClick={onPlayAgain}>
                    Try Again
                  </Button>
                )}

                {cleared && (
                  <Button variant="outline" className="w-full font-semibold" onClick={() => setCertificateOpen(true)}>
                    <Award className="mr-2 h-4 w-4 text-amber-500" />
                    Download Certificate
                  </Button>
                )}

                <div className="flex gap-2">
                  <Button variant="ghost" className="flex-1" onClick={onPlayAgain}>
                    <RotateCcw className="mr-1.5 h-4 w-4" />
                    Play Again
                  </Button>
                  <Button variant="ghost" className="flex-1" onClick={handleClose}>
                    Close
                  </Button>
                </div>
              </div>
            </>
          )}
        </DialogContent>
      </Dialog>

      <CertificateModal
        open={certificateOpen}
        result={result}
        rank={myLeaderboardRank}
        totalMembers={leaderboard.length}
        onClose={() => setCertificateOpen(false)}
      />
    </>
  );
}

function SparklesIcon() {
  return (
    <svg viewBox="0 0 24 24" className="h-8 w-8 text-amber-500" fill="none" stroke="currentColor" strokeWidth={2} strokeLinecap="round" strokeLinejoin="round">
      <path d="M12 3l1.9 5.1L19 10l-5.1 1.9L12 17l-1.9-5.1L5 10l5.1-1.9L12 3z" />
    </svg>
  );
}
