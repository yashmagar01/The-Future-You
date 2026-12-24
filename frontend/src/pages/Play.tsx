import { useEffect, useRef, useState } from 'react';

import { useSearchParams } from 'react-router-dom';

import Layout from '@/components/Layout';

import { LevelPath } from '@/components/play/LevelPath';
import { MascotBot } from '@/components/companion/MascotBot';
import { isVoiceSupported, onGuideSpeaking, speakGuideText, stopGuideVoice } from '@/lib/guideVoice';

import { MiniGameModal } from '@/components/play/MiniGameModal';

import { LevelCompleteModal } from '@/components/play/LevelCompleteModal';

import {

  PLAY_LEVELS,

  PLAYER_RANKS,

  getNextPlayableLevel,

  getStreakMultiplierLabel,

  hasBadge,

  type PlayLevel,

} from '@/data/playLevels';

import { usePlay } from '@/contexts/PlayContext';

import { useAuth } from '@/contexts/AuthContext';

import { Trophy, Zap, Flame, CheckCircle2, Lock, Award, Volume2 } from 'lucide-react';

import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';

import { Badge } from '@/components/ui/badge';

import { Card, CardContent, CardHeader, CardTitle, CardDescription } from '@/components/ui/card';

import { api } from '@/lib/api';

import { useToast } from '@/hooks/use-toast';



export default function Play() {

  const { xp, xpBreakdown, badges, badgeDates, streak, playerLevel, allBadges, getStatus, progress, lastResult, clearLastResult } = usePlay();

  const { user, loading: authLoading } = useAuth();

  const { toast } = useToast();

  const [activeLevel, setActiveLevel] = useState<PlayLevel | null>(null);

  const [searchParams, setSearchParams] = useSearchParams();

  const handleSelectLevel = (level: PlayLevel) => {
    if (!user) {
      toast({
        title: 'Playing as a guest',
        description: 'You can try this level locally. Sign in to save your progress.',
      });
    }
    setActiveLevel(level);
  };



  const currentLevel = getNextPlayableLevel(progress);

  // Saarthi explains the current level's task locally (browser speech, no live avatar service).
  const [guideSpeaking, setGuideSpeaking] = useState(false);
  const lastExplainedLevelRef = useRef<string | null>(null);
  const guideTaskText = currentLevel
    ? `Level ${currentLevel.level}: ${currentLevel.title}. ${currentLevel.task?.instruction ?? currentLevel.prompt}`
    : '';

  useEffect(() => onGuideSpeaking(setGuideSpeaking), []);

  useEffect(() => {
    if (!currentLevel || !guideTaskText || !isVoiceSupported()) return;
    if (lastExplainedLevelRef.current === currentLevel.id) return;
    lastExplainedLevelRef.current = currentLevel.id;
    void speakGuideText(guideTaskText);
  }, [currentLevel, guideTaskText]);

  useEffect(() => () => stopGuideVoice(), []);



  // Deep link from Learn: /play?level=level-4 opens that level if it is unlocked.
  useEffect(() => {
    if (authLoading) return;
    const levelId = searchParams.get('level');
    if (!levelId) return;

    const target = PLAY_LEVELS.find((level) => level.id === levelId);
    if (target) {
      if (getStatus(target).status === 'locked') {
        toast({
          title: 'Level locked',
          description: `Clear Level ${target.level - 1} in Play to unlock "${target.title}".`,
        });
      } else {
        if (!user) {
          toast({
            title: 'Playing as a guest',
            description: 'You can try this level locally. Sign in to save your progress.',
          });
        }
        setActiveLevel(target);
      }
    }

    const next = new URLSearchParams(searchParams);
    next.delete('level');
    setSearchParams(next, { replace: true });
  }, [authLoading, user, getStatus, searchParams, setSearchParams, toast]);



  // Community leaderboard for the current level

  const [leaderboard, setLeaderboard] = useState<Array<{ user_id: string; name?: string; score: number; stars: number; xp: number; recorded_at?: string; demo?: boolean }>>([]);

  const [leaderboardLoading, setLeaderboardLoading] = useState(false);



  useEffect(() => {

    const loadLeaderboard = async () => {

      const level = getNextPlayableLevel(progress);
      if (!level) return;

      try {

        setLeaderboardLoading(true);

        const entries = await api.fetchLeaderboard(level.id);

        // Real members only — never show seeded/demo rows.

        setLeaderboard(

          entries.filter((entry) => entry.demo !== true && !String(entry.user_id || '').startsWith('demo-'))

        );

      } catch {

        setLeaderboard([]);

      } finally {

        setLeaderboardLoading(false);

      }

    };

    loadLeaderboard();

  }, [progress]);



  const handleStart = (level: PlayLevel) => {

    handleSelectLevel(level);

  };



  const handlePlayAgain = () => {

    const level = lastResult?.level ?? null;

    clearLastResult();

    if (level) handleSelectLevel(level);

  };



  const handleNextLevel = () => {

    const nextLevel = lastResult

      ? PLAY_LEVELS.find((l) => l.level === lastResult.level.level + 1)

      : undefined;

    clearLastResult();

    if (nextLevel && getStatus(nextLevel).status !== 'locked') handleSelectLevel(nextLevel);

  };



  const completedLevelsCount = PLAY_LEVELS.filter((l) => getStatus(l).status === 'completed').length;



  return (

    <Layout>

      <div className="min-h-screen bg-[#E3EEE8] dark:bg-background">
        <div className="container mx-auto px-4 py-8 max-w-6xl">

        {/* How it works - quiet, clear */}
        <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 mb-6">
          {[
            { step: '1', title: 'Pick a level', desc: 'Start where you are. Each level is a small confidence mission.', border: 'border-emerald-100', badge: 'bg-emerald-500 text-white' },
            { step: '2', title: 'Do the mission', desc: 'Play the warm-up, then speak or record your take.', border: 'border-amber-100', badge: 'bg-amber-500 text-white' },
            { step: '3', title: 'Get your score', desc: 'See what you did well and what to improve next.', border: 'border-sky-100', badge: 'bg-sky-500 text-white' },
          ].map((item) => (
            <div key={item.step} className={`rounded-2xl border ${item.border} bg-white px-4 py-4 shadow-sm hover:shadow-md transition-shadow dark:border-border/60 dark:bg-card`}>
              <div className="flex items-start gap-3">
                <span className={`flex h-8 w-8 shrink-0 items-center justify-center rounded-xl ${item.badge} text-xs font-bold shadow-sm`}>{item.step}</span>
                <div>
                  <p className="text-sm font-semibold text-foreground flex items-center gap-1.5">{item.title}</p>
                  <p className="text-xs text-muted-foreground mt-1 leading-relaxed">{item.desc}</p>
                </div>
              </div>
            </div>
          ))}
        </div>

        {/* Gamification Stats Strip */}

        <div className="grid grid-cols-2 md:grid-cols-4 gap-4 mb-8">

          <div className="rounded-2xl border border-amber-100 bg-white p-5 shadow-sm hover:shadow-md transition-shadow dark:border-amber-900/30 dark:bg-card">

            <div className="flex items-center gap-2 text-xs font-semibold text-muted-foreground uppercase tracking-wider">

              <Zap className="h-4 w-4 text-amber-500" /> Total XP

            </div>

            <div className="text-3xl font-extrabold mt-2 text-foreground">{xp}</div>

            <p className="text-xs text-muted-foreground mt-1">From challenges & reflections</p>

          </div>



          <div className="rounded-2xl border border-[#BFE0D1] bg-[#F6FBF8] p-5 shadow-[0_14px_34px_-18px_rgba(15,125,99,0.55),0_2px_8px_rgba(16,59,48,0.10)] hover:shadow-md transition-shadow">

            <div className="flex items-center gap-2 text-xs font-semibold text-muted-foreground uppercase tracking-wider">

              <Flame className="h-4 w-4 text-orange-500" /> Daily Streak

            </div>

            <div className="text-3xl font-extrabold mt-2 text-foreground">

              {streak} <span className="text-base font-semibold text-muted-foreground">days</span>

            </div>

            <p className="text-xs text-muted-foreground mt-1">{getStreakMultiplierLabel(streak)}</p>

          </div>



          <div className="rounded-2xl border border-[#BFE0D1] bg-[#F6FBF8] p-5 shadow-[0_14px_34px_-18px_rgba(15,125,99,0.55),0_2px_8px_rgba(16,59,48,0.10)] hover:shadow-md transition-shadow">

            <div className="flex items-center gap-2 text-xs font-semibold text-muted-foreground uppercase tracking-wider">

              <CheckCircle2 className="h-4 w-4 text-emerald-500" /> Levels Cleared

            </div>

            <div className="text-3xl font-extrabold mt-2 text-foreground">

              {completedLevelsCount}

              <span className="text-base font-semibold text-muted-foreground">/{PLAY_LEVELS.length}</span>

            </div>

            <p className="text-xs text-muted-foreground mt-1">Unlock next by clearing</p>

          </div>



          <div className="rounded-2xl border border-[#BFE0D1] bg-[#F6FBF8] p-5 shadow-[0_14px_34px_-18px_rgba(15,125,99,0.55),0_2px_8px_rgba(16,59,48,0.10)] hover:shadow-md transition-shadow">

            <div className="flex items-center gap-2 text-xs font-semibold text-muted-foreground uppercase tracking-wider">

              <Trophy className="h-4 w-4 text-indigo-500" /> Badges

            </div>

            <div className="text-3xl font-extrabold mt-2 text-foreground">

              {badges.length}

              <span className="text-base font-semibold text-muted-foreground">/{allBadges.length}</span>

            </div>

            <p className="text-xs text-muted-foreground mt-1">Achievements unlocked</p>

          </div>

        </div>

        {/* Auditable XP & Verification Summary */}
        <div
          data-testid="xp-trust-breakdown"
          className="rounded-2xl border border-[#BFE0D1] bg-[#F6FBF8] px-5 py-4 mb-8 shadow-[0_14px_34px_-18px_rgba(15,125,99,0.55),0_2px_8px_rgba(16,59,48,0.10)]"
        >
          <div className="flex flex-wrap items-center justify-between gap-2 mb-3">
            <div>
              <p className="text-xs font-bold uppercase tracking-wider text-muted-foreground">
                XP Breakdown & Verification Status
              </p>
              <p className="text-xs text-muted-foreground mt-0.5">
                Local XP updates immediately offline; server-derived XP comes from canonical level rules without telemetry verification.
              </p>
            </div>
            {xpBreakdown.pendingSubmissionsCount > 0 && (
              <span className="inline-flex items-center rounded-full border border-amber-500/30 bg-amber-500/10 px-2.5 py-0.5 text-xs font-semibold text-amber-700 dark:text-amber-300">
                {xpBreakdown.pendingSubmissionsCount} pending sync
              </span>
            )}
          </div>
          {!xpBreakdown.durablePersistenceOk && (
            <p className="text-xs font-medium text-destructive mb-2">
              Browser storage failed to persist pending submissions ({xpBreakdown.queuePersistenceError || 'storage blocked'}). Keep this tab open to retry.
            </p>
          )}
          <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-5 gap-3 text-xs">
            <div className="rounded-xl border bg-white/80 px-3 py-2">
              <p className="text-muted-foreground font-medium">Historical XP</p>
              <p className="text-sm font-bold text-foreground mt-0.5">{xpBreakdown.historicalXp} XP</p>
              <p className="text-[11px] text-muted-foreground mt-0.5">Saved pre-ledger baseline</p>
            </div>
            <div className="rounded-xl border bg-white/80 px-3 py-2">
              <p className="text-muted-foreground font-medium">Local & Streak XP</p>
              <p className="text-sm font-bold text-foreground mt-0.5">{xpBreakdown.clientRecordedXp} XP</p>
              <p className="text-[11px] text-muted-foreground mt-0.5">Reflections, streaks & synced</p>
            </div>
            <div className="rounded-xl border bg-white/80 px-3 py-2">
              <p className="text-muted-foreground font-medium">Pending Offline XP</p>
              <p className="text-sm font-bold text-foreground mt-0.5">{xpBreakdown.pendingOfflineXp} XP</p>
              <p className="text-[11px] text-muted-foreground mt-0.5">
                {xpBreakdown.pendingSubmissionsCount > 0 ? 'Waiting for server ack' : 'No unacknowledged plays'}
              </p>
            </div>
            <div className="rounded-xl border bg-white/80 px-3 py-2">
              <p className="text-muted-foreground font-medium">Server-derived XP</p>
              <p className="text-sm font-bold text-foreground mt-0.5" data-testid="server-derived-xp-value">
                {xpBreakdown.serverSummaryStatus === 'loaded'
                  ? `${xpBreakdown.serverDerivedXp ?? 0} XP`
                  : xpBreakdown.serverSummaryStatus === 'unavailable'
                  ? 'Unavailable'
                  : xpBreakdown.serverSummaryStatus === 'error'
                  ? 'Sync error'
                  : user
                  ? 'Checking…'
                  : 'Sign in to view'}
              </p>
              <p className="text-[11px] text-muted-foreground mt-0.5">Canonical ledger (unverified)</p>
            </div>
            <div className="rounded-xl border bg-white/80 px-3 py-2">
              <p className="text-muted-foreground font-medium">Verified XP</p>
              <p className="text-sm font-bold text-foreground mt-0.5" data-testid="verified-xp-value">
                {xpBreakdown.verifiedXp} XP
              </p>
              <p className="text-[11px] text-muted-foreground mt-0.5">
                {xpBreakdown.verifiedXp === 0 ? 'Not yet telemetry-verified' : 'Server-verified telemetry'}
              </p>
            </div>
          </div>
        </div>



        {/* Tab Navigation: Quest Ladder vs 10 Mastery Ranks vs Trophy Room */}

        <Tabs defaultValue="quest" className="space-y-6">

          <div className="flex justify-center md:justify-start">

            <TabsList className="bg-muted/70 p-1 rounded-2xl">

              <TabsTrigger value="quest" className="rounded-xl px-5 py-2 font-semibold">

                Quest Ladder (18 Levels)

              </TabsTrigger>

              <TabsTrigger value="ranks" className="rounded-xl px-5 py-2 font-semibold">

                10 Mastery Ranks

              </TabsTrigger>

              <TabsTrigger value="trophies" className="rounded-xl px-5 py-2 font-semibold">

                Trophy Room ({badges.length})

              </TabsTrigger>

            </TabsList>

          </div>



          {/* TAB 1: 10 Challenge Levels Path */}

          <TabsContent value="quest" className="space-y-4 animate-fade-in">

            <div className="mb-8 text-center">
              <p className="text-xs font-semibold tracking-[0.14em] text-emerald-700 dark:text-emerald-300 mb-2">Your confidence path</p>
              <h2 className="text-2xl md:text-3xl font-bold tracking-tight text-foreground">One level at a time.</h2>
              <p className="text-sm text-muted-foreground mt-2 leading-relaxed">
                Each level practices a real-life moment. Saarthi guides you, you respond, and you get an honest score before moving on.
              </p>
              <div className="mt-4 flex flex-col items-center justify-center gap-4 lg:flex-row lg:items-center">
                <div className="relative shrink-0 rounded-full bg-gradient-to-b from-emerald-50 to-teal-50 px-4 py-2 shadow-sm dark:from-emerald-950/40">
                  <MascotBot size={160} state={guideSpeaking ? 'happy' : 'hello'} />
                </div>
                {currentLevel && (
                  <div className="max-w-md rounded-2xl border border-emerald-200 bg-emerald-50/90 px-4 py-3 text-left shadow-sm dark:border-emerald-800 dark:bg-emerald-950/50">
                    <p className="text-[11px] font-bold uppercase tracking-wide text-emerald-700 dark:text-emerald-300">
                      Saarthi explains Level {currentLevel.level}
                    </p>
                    <p className="mt-1 text-sm text-foreground/90 leading-snug">
                      {currentLevel.task?.instruction ?? currentLevel.prompt}
                    </p>
                    <button
                      type="button"
                      onClick={() => { lastExplainedLevelRef.current = currentLevel.id; void speakGuideText(guideTaskText); }}
                      className="mt-2 inline-flex items-center gap-1.5 text-xs font-semibold text-emerald-700 hover:text-emerald-800 dark:text-emerald-300"
                    >
                      <Volume2 className="h-3.5 w-3.5" />
                      {guideSpeaking ? 'Saarthi is speaking…' : 'Hear Saarthi again'}
                    </button>
                  </div>
                )}
              </div>
            </div>

            <LevelPath onSelectLevel={handleSelectLevel} />

            {/* Community Leaderboard - compare with other speakers */}
            <Card className="mt-8">
              <CardHeader>
                <CardTitle className="flex items-center gap-2 text-lg">
                  <Trophy className="h-5 w-5 text-amber-500" /> Community Leaderboard
                </CardTitle>
                <CardDescription>
                  {currentLevel
                    ? `How you stack against other members on Level ${currentLevel.level}: ${currentLevel.game.label}`
                    : 'Play content unavailable'}
                </CardDescription>
              </CardHeader>
              <CardContent>
                {leaderboardLoading ? (
                  <p className="text-sm text-muted-foreground py-4 text-center">Loading leaderboard.</p>
                ) : leaderboard.length === 0 ? (
                  <div className="text-sm text-muted-foreground py-4 text-center space-y-1">
                    <p>No other players on this level yet.</p>
                    <p className="text-xs">Finish this level and you'll appear here - real members only, no fake names.</p>
                  </div>
                ) : (
                  <div className="space-y-2">
                    {leaderboard.map((entry, i) => {
                      const isMe = Boolean(user?.id && entry.user_id === user.id);
                      const displayName = entry.name?.trim() || 'Speaker';
                      return (
                        <div
                          key={`${entry.user_id}-${i}`}
                          className={`flex items-center justify-between gap-3 rounded-xl border px-3 py-2.5 ${
                            isMe ? 'border-emerald-500/40 bg-emerald-500/10' : 'border-border bg-muted/20'
                          }`}
                        >
                          <div className="flex items-center gap-3 min-w-0">
                            <div className="min-w-0">
                              <p className={`text-sm font-semibold truncate ${isMe ? 'text-emerald-700 dark:text-emerald-300' : ''}`}>
                                {displayName}{isMe ? ' (you)' : ''}
                              </p>
                              <p className="text-[11px] text-muted-foreground">
                                {entry.stars} star{entry.stars === 1 ? '' : 's'} · {entry.xp} XP
                                {entry.recorded_at ? ` · ${new Date(entry.recorded_at).toLocaleDateString()}` : ''}
                              </p>
                            </div>
                          </div>
                          <div className="text-right shrink-0">
                            <div className="text-sm font-extrabold text-brand-green">{entry.score}</div>
                            <div className="text-[10px] uppercase tracking-wide text-muted-foreground">score</div>
                          </div>
                        </div>
                      );
                    })}
                  </div>
                )}
              </CardContent>
            </Card>

          </TabsContent>



          {/* TAB 2: 10 Player Mastery Ranks */}

          <TabsContent value="ranks" className="space-y-6 animate-fade-in">

            <div className="text-center max-w-lg mx-auto mb-6">

              <h2 className="text-2xl font-bold">10 Mastery Ranks</h2>

              <p className="text-sm text-muted-foreground mt-1">

                Accumulate XP through practice and challenge clears to grow your mastery rank — not your grammar.

              </p>

            </div>



            <div className="grid gap-4 md:grid-cols-2">

              {PLAYER_RANKS.map((rank) => {

                const isCurrent = playerLevel.level === rank.level;

                const isUnlocked = xp >= rank.minXp;



                return (

                  <Card

                    key={rank.level}

                    className={`relative overflow-hidden transition-all duration-300 ${

                      isCurrent

                        ? 'border-2 border-emerald-500 shadow-md bg-emerald-500/5'

                        : isUnlocked

                        ? 'border-border bg-card'

                        : 'border-border/60 bg-muted/40 opacity-70'

                    }`}

                  >

                    <CardHeader className="pb-3">

                      <div className="flex items-start justify-between">

                        <div className="flex items-center gap-3">


                          <div>

                            <div className="flex items-center gap-2">

                              <CardTitle className="text-lg">Level {rank.level}: {rank.title}</CardTitle>

                              {isCurrent && (

                                <Badge className="bg-emerald-500 hover:bg-emerald-600 text-white font-bold text-[10px]">

                                  CURRENT

                                </Badge>

                              )}

                            </div>

                            <CardDescription className="text-xs mt-0.5">

                              {rank.minXp} XP required

                            </CardDescription>

                          </div>

                        </div>



                        {isUnlocked ? (

                          <div className="text-emerald-600 bg-emerald-500/10 p-1.5 rounded-full">

                            <CheckCircle2 className="h-5 w-5" />

                          </div>

                        ) : (

                          <div className="text-muted-foreground bg-muted p-1.5 rounded-full">

                            <Lock className="h-5 w-5" />

                          </div>

                        )}

                      </div>

                    </CardHeader>

                    <CardContent className="space-y-2 text-sm">

                      <p className="text-muted-foreground">{rank.description}</p>

                      <div className="pt-2 flex items-center gap-2 text-xs font-semibold text-primary">

                        <Award className="h-4 w-4 text-emerald-500" />

                        <span>Perk: {rank.perk}</span>

                      </div>

                    </CardContent>

                  </Card>

                );

              })}

            </div>

          </TabsContent>



          {/* TAB 3: Trophy Room (Badges Showcase) */}

          <TabsContent value="trophies" className="space-y-6 animate-fade-in">

            <div className="text-center max-w-lg mx-auto mb-6">

              <h2 className="text-2xl font-bold">Trophy Case & Badges</h2>

              <p className="text-sm text-muted-foreground mt-1">

                Collect badges by clearing confidence levels, maintaining daily streaks, and achieving high scores.

              </p>

            </div>



            <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">

              {allBadges.map((badge) => {

                const isEarned = hasBadge(badges, badge);

                const unlockedAt = badgeDates[badge.id];



                return (

                  <Card

                    key={badge.id}

                    className={`relative overflow-hidden transition-all duration-300 ${

                      isEarned

                        ? 'border-amber-400/40 bg-white shadow-sm dark:bg-card'

                        : 'border-border/60 bg-muted/30 opacity-60'

                    }`}

                  >

                    <CardHeader className="pb-2">

                      <div className="flex items-start justify-between">


                        <div className="flex flex-col items-end gap-1">

                          <Badge

                            variant="outline"

                            className={`text-[10px] uppercase font-bold ${

                              badge.rarity === 'Legendary'

                                ? 'border-amber-500 text-amber-600 bg-amber-500/10'

                                : badge.rarity === 'Epic'

                                ? 'border-purple-500 text-purple-600 bg-purple-500/10'

                                : badge.rarity === 'Rare'

                                ? 'border-blue-500 text-blue-600 bg-blue-500/10'

                                : 'border-slate-300 text-slate-600'

                            }`}

                          >

                            {badge.rarity}

                          </Badge>

                          {isEarned && (

                            <span className="text-[11px] font-bold text-emerald-600 flex items-center gap-1">

                              <CheckCircle2 className="h-3 w-3" /> Unlocked

                            </span>

                          )}

                        </div>

                      </div>

                      <CardTitle className="text-base mt-2">{badge.title}</CardTitle>

                      <CardDescription className="text-xs">{badge.description}</CardDescription>

                    </CardHeader>

                    <CardContent className="text-xs space-y-2">

                      <div className="rounded-lg bg-muted/60 p-2 text-muted-foreground font-medium">

                        Target: {badge.criteria}

                      </div>

                      {isEarned && unlockedAt && (

                        <p className="text-[11px] font-semibold text-emerald-600">

                          Unlocked {new Date(unlockedAt).toLocaleDateString()}

                        </p>

                      )}

                    </CardContent>

                  </Card>

                );

              })}

            </div>

          </TabsContent>

        </Tabs>

      </div>



      <MiniGameModal

        level={activeLevel}

        open={!!activeLevel}

        onClose={() => setActiveLevel(null)}

      />



      <LevelCompleteModal

        open={!!lastResult && !activeLevel}

        result={lastResult}

        onClose={clearLastResult}

        onPlayAgain={handlePlayAgain}

        onNextLevel={handleNextLevel}

      />

      </div>
    </Layout>

  );

}



