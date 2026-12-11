import { useEffect, useState } from 'react';

import { useSearchParams } from 'react-router-dom';

import Layout from '@/components/Layout';

import { LevelPath } from '@/components/play/LevelPath';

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

import { Trophy, Zap, Flame, Shield, CheckCircle2, Lock, ArrowRight, Award } from 'lucide-react';

import { Progress } from '@/components/ui/progress';

import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';

import { Badge } from '@/components/ui/badge';

import { Card, CardContent, CardHeader, CardTitle, CardDescription } from '@/components/ui/card';

import { Button } from '@/components/ui/button';

import { api } from '@/lib/api';

import { useToast } from '@/hooks/use-toast';



export default function Play() {

  const { xp, badges, badgeDates, streak, playerLevel, allBadges, getStatus, progress, lastResult, clearLastResult } = usePlay();

  const { user } = useAuth();

  const { toast } = useToast();

  const [activeLevel, setActiveLevel] = useState<PlayLevel | null>(null);

  const [searchParams, setSearchParams] = useSearchParams();



  const currentLevel = getNextPlayableLevel(progress);



  // Deep link from Learn: /play?level=level-4 opens that level if it is unlocked.

  useEffect(() => {

    const levelId = searchParams.get('level');

    if (!levelId) return;

    const target = PLAY_LEVELS.find((level) => level.id === levelId);

    if (target) {

      if (getStatus(target).status === 'locked') {

        toast({

          title: 'Level locked 🔒',

          description: `Clear Level ${target.level - 1} in Play to unlock "${target.title}".`,

        });

      } else {

        setActiveLevel(target);

      }

    }

    const next = new URLSearchParams(searchParams);

    next.delete('level');

    setSearchParams(next, { replace: true });

    // Only react to the level that was passed in the URL on arrival.

    // eslint-disable-next-line react-hooks/exhaustive-deps

  }, []);



  // Community leaderboard for the current level

  const [leaderboard, setLeaderboard] = useState<Array<{ user_id: string; score: number; stars: number; xp: number; recorded_at?: string }>>([]);

  const [leaderboardLoading, setLeaderboardLoading] = useState(false);



  useEffect(() => {

    const loadLeaderboard = async () => {

      const level = getNextPlayableLevel(progress);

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

    setActiveLevel(level);

  };



  const handlePlayAgain = () => {

    const level = lastResult?.level ?? null;

    clearLastResult();

    if (level) setActiveLevel(level);

  };



  const handleNextLevel = () => {

    const nextLevel = lastResult

      ? PLAY_LEVELS.find((l) => l.level === lastResult.level.level + 1)

      : undefined;

    clearLastResult();

    if (nextLevel && getStatus(nextLevel).status !== 'locked') setActiveLevel(nextLevel);

  };



  const completedLevelsCount = PLAY_LEVELS.filter((l) => getStatus(l).status === 'completed').length;



  return (

    <Layout>

      <div className="container mx-auto px-4 py-8 max-w-6xl">

        {/* Hero Mastery Banner */}

        <div className="relative overflow-hidden rounded-3xl bg-gradient-to-br from-slate-900 via-emerald-950 to-slate-900 text-white p-6 md:p-8 mb-8 border border-emerald-500/30 shadow-xl">

          {/* Subtle background glow */}

          <div className="absolute top-0 right-0 -mr-20 -mt-20 w-80 h-80 bg-emerald-500/20 rounded-full blur-3xl pointer-events-none" />

          <div className="absolute bottom-0 left-0 -ml-20 -mb-20 w-80 h-80 bg-teal-500/10 rounded-full blur-3xl pointer-events-none" />



          <div className="relative z-10 flex flex-col lg:flex-row lg:items-center justify-between gap-6">

            <div className="space-y-3 max-w-xl">

              <div className="inline-flex items-center gap-2 px-3 py-1 rounded-full bg-emerald-500/15 border border-emerald-400/25 text-emerald-300 text-xs font-semibold uppercase tracking-wider">
                <span className="text-base">{playerLevel.currentRank.emoji}</span>
                Level {playerLevel.level} of 10 · {playerLevel.currentRank.title}
              </div>

              <h1 className="text-3xl md:text-5xl font-extrabold tracking-tight leading-tight">
                Build real confidence.
                <span className="block text-transparent bg-clip-text bg-gradient-to-r from-emerald-400 via-teal-300 to-green-300">One small win at a time.</span>
              </h1>

              <p className="text-emerald-100/75 text-sm md:text-base leading-relaxed max-w-lg">
                Short confidence workouts. Speak, get an honest score, and know exactly what to do next.
              </p>

              <div className="flex flex-wrap items-center gap-2 pt-1">
                <div className="inline-flex items-center gap-2 text-xs font-medium text-emerald-200/90 bg-white/5 rounded-full px-3 py-1.5 border border-white/10">
                  <Shield className="h-3.5 w-3.5 text-emerald-400" />
                  <span>{playerLevel.currentRank.perk}</span>
                </div>
                <div className="inline-flex items-center gap-2 text-xs font-medium text-emerald-200/80 bg-white/5 rounded-full px-3 py-1.5 border border-white/10">
                  <CheckCircle2 className="h-3.5 w-3.5 text-emerald-400" />
                  <span>Real practice. Honest score.</span>
                </div>
              </div>

            </div>



            {/* Quick Action Card */}

            <div className="bg-white/10 backdrop-blur-md rounded-2xl p-5 border border-white/15 min-w-[280px] space-y-4">

              <div className="flex items-center justify-between text-xs text-emerald-200">

                <span className="font-semibold uppercase tracking-wide">Next Rank Progress</span>

                <span className="font-mono font-bold text-white">{playerLevel.progressPercent}%</span>

              </div>



              <Progress value={playerLevel.progressPercent} className="h-2.5 bg-black/40" />



              <div className="flex items-center justify-between text-xs text-emerald-100/70">

                <span>{xp} XP earned</span>

                <span>

                  {playerLevel.nextRank

                    ? `${playerLevel.xpNeededForNextLevel} XP to ${playerLevel.nextRank.title}`

                    : 'Max Rank Achieved 👑'}

                </span>

              </div>



              <Button

                onClick={() => handleStart(currentLevel)}

                className="w-full bg-emerald-500 hover:bg-emerald-400 text-slate-950 font-bold shadow-lg shadow-emerald-500/30"

              >

                <span>Continue: Level {currentLevel.level}</span>

                <ArrowRight className="h-4 w-4 ml-1.5" />

              </Button>

            </div>

          </div>

        </div>

        {/* How it works - quiet, clear */}
        <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 mb-6">
          {[
            { step: '1', title: 'Pick a level', desc: 'Start where you are. Each level is a small confidence mission.' },
            { step: '2', title: 'Do the mission', desc: 'Play the warm-up, then speak or record your take.' },
            { step: '3', title: 'Get your score', desc: 'See what you did well and what to improve next.' },
          ].map((item) => (
            <div key={item.step} className="rounded-2xl border bg-card/70 px-4 py-4">
              <div className="flex items-start gap-3">
                <span className="flex h-7 w-7 shrink-0 items-center justify-center rounded-full bg-emerald-500/10 text-emerald-700 text-xs font-bold border border-emerald-500/20">{item.step}</span>
                <div>
                  <p className="text-sm font-semibold text-foreground">{item.title}</p>
                  <p className="text-xs text-muted-foreground mt-0.5 leading-relaxed">{item.desc}</p>
                </div>
              </div>
            </div>
          ))}
        </div>

        {/* Gamification Stats Strip */}

        <div className="grid grid-cols-2 md:grid-cols-4 gap-4 mb-8">

          <div className="rounded-2xl border bg-card p-5 shadow-sm hover:shadow-md transition-shadow">

            <div className="flex items-center gap-2 text-xs font-semibold text-muted-foreground uppercase tracking-wider">

              <Zap className="h-4 w-4 text-amber-500" /> Total XP

            </div>

            <div className="text-3xl font-extrabold mt-2 text-foreground">{xp}</div>

            <p className="text-xs text-muted-foreground mt-1">From challenges & reflections</p>

          </div>



          <div className="rounded-2xl border bg-card p-5 shadow-sm hover:shadow-md transition-shadow">

            <div className="flex items-center gap-2 text-xs font-semibold text-muted-foreground uppercase tracking-wider">

              <Flame className="h-4 w-4 text-orange-500" /> Daily Streak

            </div>

            <div className="text-3xl font-extrabold mt-2 text-foreground">

              {streak} <span className="text-base font-semibold text-muted-foreground">days</span>

            </div>

            <p className="text-xs text-muted-foreground mt-1">{getStreakMultiplierLabel(streak)}</p>

          </div>



          <div className="rounded-2xl border bg-card p-5 shadow-sm hover:shadow-md transition-shadow">

            <div className="flex items-center gap-2 text-xs font-semibold text-muted-foreground uppercase tracking-wider">

              <CheckCircle2 className="h-4 w-4 text-emerald-500" /> Levels Cleared

            </div>

            <div className="text-3xl font-extrabold mt-2 text-foreground">

              {completedLevelsCount}

              <span className="text-base font-semibold text-muted-foreground">/{PLAY_LEVELS.length}</span>

            </div>

            <p className="text-xs text-muted-foreground mt-1">Unlock next by clearing</p>

          </div>



          <div className="rounded-2xl border bg-card p-5 shadow-sm hover:shadow-md transition-shadow">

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



        {/* Tab Navigation: Quest Ladder vs 10 Mastery Ranks vs Trophy Room */}

        <Tabs defaultValue="quest" className="space-y-6">

          <div className="flex justify-center md:justify-start">

            <TabsList className="bg-muted/70 p-1 rounded-2xl">

              <TabsTrigger value="quest" className="rounded-xl px-5 py-2 font-semibold">

                🎯 Quest Ladder (18 Levels)

              </TabsTrigger>

              <TabsTrigger value="ranks" className="rounded-xl px-5 py-2 font-semibold">

                🏆 10 Confidence Ranks

              </TabsTrigger>

              <TabsTrigger value="trophies" className="rounded-xl px-5 py-2 font-semibold">

                👑 Trophy Room ({badges.length})

              </TabsTrigger>

            </TabsList>

          </div>



          {/* TAB 1: 10 Challenge Levels Path */}

          <TabsContent value="quest" className="space-y-4 animate-fade-in">

            <div className="text-center max-w-lg mx-auto mb-6">

              <h2 className="text-2xl font-bold">18-Level Confidence Quest</h2>

              <p className="text-sm text-muted-foreground mt-1">

                Every level trains one confidence skill — starting conversations, holding your ground,

                thinking on your feet. Each is a different game, and Mochi tells you exactly what to do

                before you start. Clear the benchmark to unlock the next challenge.

              </p>

            </div>

            <LevelPath onSelectLevel={setActiveLevel} />



            {/* Community Leaderboard — compare with other speakers */}

            <Card className="mt-8">

              <CardHeader>

                <CardTitle className="flex items-center gap-2 text-lg">

                  <Trophy className="h-5 w-5 text-amber-500" /> Community Leaderboard

                </CardTitle>

                <CardDescription>

                  How you stack against other members on Level {currentLevel.level}: {currentLevel.game.label}

                </CardDescription>

              </CardHeader>

              <CardContent>

                {leaderboardLoading ? (

                  <p className="text-sm text-muted-foreground py-4 text-center">Loading leaderboard…</p>

                ) : leaderboard.length === 0 ? (

                  <p className="text-sm text-muted-foreground py-4 text-center">

                    No scores yet — be the first to clear this level and claim the top spot! 🚀

                  </p>

                ) : (

                  <div className="space-y-2">

                    {leaderboard.slice(0, 5).map((entry, idx) => {

                      const isMe = user?.id && entry.user_id === user.id;

                      return (

                        <div

                          key={`${entry.user_id}-${idx}`}

                          className={`flex items-center justify-between rounded-xl px-4 py-2.5 text-sm font-medium border ${

                            isMe ? 'bg-emerald-500/10 border-emerald-500/40' : 'bg-muted/50 border-border/60'

                          }`}

                        >

                          <div className="flex items-center gap-3">

                            <span className={`font-bold w-6 ${idx < 3 ? 'text-amber-500' : 'text-muted-foreground'}`}>

                              {idx + 1}

                            </span>

                            <span className={isMe ? 'font-bold text-foreground' : 'text-foreground/90'}>

                              {isMe ? 'You' : entry.user_id.slice(0, 8)}

                            </span>

                          </div>

                          <div className="flex items-center gap-3">

                            {entry.stars > 0 && <Badge variant="outline" className="text-amber-600 border-amber-500/40">⭐ {entry.stars}</Badge>}

                            <span className="font-bold">{entry.score}</span>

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

              <h2 className="text-2xl font-bold">10 Confidence Ranks</h2>

              <p className="text-sm text-muted-foreground mt-1">

                Accumulate XP through practice and challenge clears to grow your confidence rank — not your grammar.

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

                          <div className="w-12 h-12 rounded-2xl bg-muted/80 border flex items-center justify-center text-2xl">

                            {rank.emoji}

                          </div>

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

                        ? 'border-amber-400/40 bg-gradient-to-br from-amber-500/5 via-card to-card shadow-sm'

                        : 'border-border/60 bg-muted/30 opacity-60'

                    }`}

                  >

                    <CardHeader className="pb-2">

                      <div className="flex items-start justify-between">

                        <div className="w-12 h-12 rounded-2xl bg-amber-500/10 border border-amber-500/20 flex items-center justify-center text-2xl">

                          {badge.emoji}

                        </div>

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

    </Layout>

  );

}



