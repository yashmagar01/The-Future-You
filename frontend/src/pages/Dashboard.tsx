import { useEffect, useMemo, useRef, useState } from "react";
import { Link } from "react-router-dom";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Progress } from "@/components/ui/progress";
import { Badge } from "@/components/ui/badge";
import { 
  TrendingUp, 
  Activity, 
  Award,
  Target,
  Zap,
  Clock,
  CheckCircle2,
  Check,
  Lock,
  Loader2,
  Flame,
  Trophy,
  BookOpen,
  GraduationCap,
  Gamepad2,
  Crown,
  Sparkles,
  ArrowRight,
  Volume2
} from "lucide-react";
import { MascotBot } from "@/components/companion/MascotBot";
import { isVoiceSupported, onGuideSpeaking, speakGuideText, stopGuideVoice } from "@/lib/guideVoice";
import Layout from "@/components/Layout";
import { useAuth } from "@/contexts/AuthContext";
import { PLAY_LEVELS, hasBadge } from "@/data/playLevels";
import { usePlay } from "@/contexts/PlayContext";
import { useStats, useWeeklyActivity, usePerformanceTrend, useRecordings, useProfile } from "@/hooks/useRecordings";
import { StatCardSkeleton, ChartSkeleton } from "@/components/LoadingSkeletons";
import {
  ChartContainer,
  ChartTooltip,
  ChartTooltipContent,
} from "@/components/ui/chart";
import { Area, AreaChart, Bar, BarChart, CartesianGrid, XAxis, YAxis } from "recharts";
import AnalysisResults, { AnalysisData, AnalysisMetrics, AdvancedMetrics } from "@/components/AnalysisResults";
import { loadLearnProgress } from "@/data/learnProgress";
import { learnLessons } from "@/data/learnLessons";

const Dashboard = () => {
  const { user } = useAuth();
  const { data: profile } = useProfile();
  const { data: stats, isLoading: statsLoading } = useStats();
  const { data: weeklyData, isLoading: weeklyLoading } = useWeeklyActivity();
  const { data: performanceData, isLoading: performanceLoading } = usePerformanceTrend();
  const { data: recordings } = useRecordings();

  // --- Latest Analysis Logic ---
  const latestRecording = recordings?.[0];
  const latestFeedback = latestRecording?.feedback;

  // ponytail: memo derived objects so cards/charts skip rerender unless own data changes
  const analysisData: AnalysisData | null = useMemo(() => {
    if (!latestFeedback) return null;
    const rawInsights = (latestFeedback.key_insights ?? {}) as AnalysisMetrics & {
      transcript?: string;
    };
    return {
      overall_score: latestFeedback.overall_score ?? 0,
      metrics: {
        ...rawInsights,
        structure_score: latestFeedback.structure_score ?? rawInsights.structure_score ?? rawInsights.sentiment?.structure_score ?? undefined,
      },
      advanced_metrics: (latestFeedback.advanced_metrics ?? undefined) as AdvancedMetrics,
      strengths: latestFeedback.strengths ?? undefined,
      improvements: latestFeedback.improvements ?? undefined,
      transcript_summary: rawInsights.transcript || "No transcript available."
    };
  }, [latestFeedback]);

  const statsCards = useMemo(() => [
    {
      title: "Total recordings",
      value: stats?.totalRecordings?.toString() || "0",
      change: `${stats?.thisWeekRecordings || 0} this week`,
      icon: Activity,
      color: "text-primary"
    },
    {
      title: "Average score",
      value: stats?.averageScore?.toString() || "0",
      change: "Across all reflections",
      icon: TrendingUp,
      color: "text-accent"
    },
    {
      title: "Time invested",
      value: `${stats?.totalHours || 0}h`,
      change: "Total practice time",
      icon: Clock,
      color: "text-success"
    },
    {
      title: "This week",
      value: stats?.thisWeekRecordings?.toString() || "0",
      change: "New recordings",
      icon: Award,
      color: "text-warning"
    }
  ], [stats?.totalRecordings, stats?.averageScore, stats?.totalHours, stats?.thisWeekRecordings]);

  const progressData = useMemo(() => [
    { name: "Average score", value: stats?.averageScore || 0 },
    { name: "Weekly practice", value: Math.min(((stats?.thisWeekRecordings || 0) / 5) * 100, 100) },
    { name: "Reflection count", value: Math.min(((stats?.totalRecordings || 0) / 30) * 100, 100) }
  ], [stats?.averageScore, stats?.thisWeekRecordings, stats?.totalRecordings]);

  const recentActivity = useMemo(() => (recordings || []).slice(0, 4).map(recording => {
    const isPending = recording.status === 'processing';
    const isCompleted = recording.status === 'completed';
    
    return {
      title: recording.title || 'New Recording',
      time: new Date(recording.created_at).toLocaleDateString('en-US', { 
        month: 'short', 
        day: 'numeric' 
      }),
      status: recording.status,
      icon: isPending ? Loader2 : isCompleted ? CheckCircle2 : Target,
      color: isPending ? "text-accent" : isCompleted ? "text-success" : "text-muted-foreground",
      animated: isPending
    };
  }), [recordings]);

  // 10-Level Mastery Ranks & 18-Level Play Mode
  const { xp, streak, longestStreak, badges, allBadges, playerLevel, getStatus, streakMultiplier } = usePlay();
  const currentPlayLevel = PLAY_LEVELS.find((l) => {
    const s = getStatus(l);
    return s.status === 'available';
  }) ?? PLAY_LEVELS[PLAY_LEVELS.length - 1];

  // Saarthi introduces the current quest level using local browser speech.
  const [guideSpeaking, setGuideSpeaking] = useState(false);
  const lastExplainedLevelRef = useRef<string | null>(null);
  const guideTaskText = `Level ${currentPlayLevel.level}: ${currentPlayLevel.title}. ${currentPlayLevel.task?.instruction ?? currentPlayLevel.prompt}`;

  useEffect(() => onGuideSpeaking(setGuideSpeaking), []);
  useEffect(() => () => stopGuideVoice(), []);
  useEffect(() => {
    if (!isVoiceSupported() || lastExplainedLevelRef.current === currentPlayLevel.id) return;
    lastExplainedLevelRef.current = currentPlayLevel.id;
    void speakGuideText(guideTaskText);
  }, [currentPlayLevel.id, guideTaskText]);

  // Overall progress across Learn and Play
  const learnProgress = loadLearnProgress(user?.id ?? null);
  const learnCompleted = Object.values(learnProgress).filter((r) => r.done === true).length;
  const playCompleted = PLAY_LEVELS.filter((l) => getStatus(l).status === 'completed').length;

  const learnPercent = learnLessons.length > 0 ? Math.round((learnCompleted / learnLessons.length) * 100) : 0;
  const playPercent = PLAY_LEVELS.length > 0 ? Math.round((playCompleted / PLAY_LEVELS.length) * 100) : 0;
  const badgePercent = allBadges.length > 0 ? Math.round((badges.length / allBadges.length) * 100) : 0;
  const overallCompleted = learnCompleted + playCompleted + badges.length;
  const overallTotal = learnLessons.length + PLAY_LEVELS.length + allBadges.length;
  const overallPercent = overallTotal > 0 ? Math.round((overallCompleted / overallTotal) * 100) : 0;

  // SVG ring geometry for the overall-progress centerpiece.
  const ringRadius = 52;
  const ringCircumference = 2 * Math.PI * ringRadius;
  const ringOffset = ringCircumference * (1 - overallPercent / 100);

  const firstName = profile?.full_name?.split(' ')[0] || (user?.email ? user.email.split('@')[0] : '');

  return (
    <Layout>
      <div className="container mx-auto px-4 py-8 max-w-7xl">
        {/* Welcome hero */}
        <div className="relative mb-8 overflow-hidden rounded-2xl border border-[#BFE0D1] bg-gradient-to-br from-[#EAF7F0] via-[#F6FBF8] to-white p-6 shadow-[0_14px_34px_-18px_rgba(15,125,99,0.55),0_2px_8px_rgba(16,59,48,0.10)] md:p-8">
          <div className="pointer-events-none absolute -right-12 -top-20 h-64 w-64 rounded-full bg-[#D9F0E4] blur-3xl" />
          <div className="pointer-events-none absolute -bottom-24 left-1/3 h-52 w-52 rounded-full bg-[#E8F6EF] blur-3xl" />
          <div className="relative flex flex-col gap-5 md:flex-row md:items-center md:justify-between">
            <div className="max-w-2xl">
              <div className="mb-3 inline-flex items-center gap-2 rounded-full border border-[#BFE0D1] bg-white/80 px-3 py-1 text-xs font-semibold text-[#0F7D63]">
                <Sparkles className="h-3.5 w-3.5" /> Your growth, at a glance
              </div>
              <h1 className="text-3xl font-bold tracking-tight md:text-4xl">
                Welcome back{firstName ? `, ${firstName}` : ''}
              </h1>
              <p className="mt-2 text-muted-foreground md:text-lg">
                Small, consistent practice adds up. Here's where you are today.
              </p>
            </div>
            <div className="flex shrink-0 items-center gap-4 rounded-2xl border border-[#BFE0D1] bg-white/80 px-5 py-4 shadow-sm">
              <div className="flex h-11 w-11 items-center justify-center rounded-xl bg-[#FFF4E5]">
                <Flame className="h-6 w-6 text-warning" />
              </div>
              <div>
                <div className="text-2xl font-bold leading-none tabular-nums">
                  {streak}<span className="ml-1.5 text-sm font-medium text-muted-foreground">day streak</span>
                </div>
                <p className="mt-1 text-xs text-muted-foreground">Keep the momentum going</p>
              </div>
            </div>
          </div>
        </div>

        {/* Mastery Ranks (10) */}
        <Card className="dash-card mb-8 p-6">
          <div className="flex flex-col gap-5 lg:flex-row lg:items-center lg:justify-between">
            <div className="flex-1 space-y-4">
              <div className="flex items-start gap-3">
                <div className="flex h-11 w-11 shrink-0 items-center justify-center rounded-xl bg-[#0F7D63] text-white shadow-sm">
                  <Crown className="h-5 w-5" />
                </div>
                <div>
                  <h3 className="text-lg font-bold">Mastery Ranks (10)</h3>
                  <p className="mt-1 text-sm text-muted-foreground">
                    Ten XP thresholds unlock coaching features as you grow.
                  </p>
                </div>
              </div>
              <div className="flex flex-wrap items-center gap-2 text-xs font-semibold">
                <span className="inline-flex items-center gap-1.5 rounded-full border border-[#0F7D63]/30 bg-white px-3 py-1.5 text-[#0F7D63]">
                  Level {playerLevel.level}: {playerLevel.currentRank.title}
                </span>
                <span className="inline-flex items-center gap-1 rounded-full border border-[#BFE0D1] bg-white px-3 py-1.5">
                  <Zap className="h-3.5 w-3.5 text-warning" aria-hidden="true" /> {xp} XP
                </span>
                <span className="inline-flex items-center gap-1 rounded-full border border-[#BFE0D1] bg-white px-3 py-1.5">
                  <Flame className="h-3.5 w-3.5 text-warning" aria-hidden="true" /> {streak} day streak
                </span>
                <span className="inline-flex items-center gap-1 rounded-full border border-[#BFE0D1] bg-white px-3 py-1.5">
                  <Trophy className="h-3.5 w-3.5 text-warning" aria-hidden="true" /> {badges.length} badges
                </span>
              </div>
            </div>

            <div className="w-full max-w-sm space-y-2 rounded-xl border border-[#BFE0D1] bg-white/70 p-4">
              <div className="flex justify-between text-xs">
                <span className="font-medium text-muted-foreground">
                  Progress to level {playerLevel.nextRank ? playerLevel.nextRank.level : 10}
                </span>
                <span className="font-bold tabular-nums text-[#0F7D63]">{playerLevel.progressPercent}%</span>
              </div>
              <Progress value={playerLevel.progressPercent} className="h-2" />
              <p className="text-[11px] text-muted-foreground">
                Level {playerLevel.level} of 10 · {playerLevel.currentRank.title}
              </p>
            </div>
          </div>
        </Card>

        {/* Current Quest Level (18) */}
        <Card className="dash-card mb-8 p-6">
          <div className="flex flex-col gap-6 lg:flex-row lg:items-center">
            <div className="flex-1 space-y-3">
              <div className="inline-flex items-center gap-2 rounded-full border border-[#BFE0D1] bg-white/80 px-3 py-1 text-xs font-semibold text-[#0F7D63]">
                <Gamepad2 className="h-3.5 w-3.5" /> Current Quest Level (18)
              </div>
              <h2 className="text-2xl font-bold md:text-3xl">
                Level {currentPlayLevel.level}, {currentPlayLevel.title}
              </h2>
              <p className="max-w-2xl text-sm text-muted-foreground">
                {currentPlayLevel.tagline}
              </p>
              <div className="flex flex-wrap gap-2 pt-1 text-xs">
                <span className="rounded-full border border-[#BFE0D1] bg-white px-3 py-1.5 font-medium">
                  <Clock className="mr-1 inline h-3.5 w-3.5" /> {currentPlayLevel.durationTargetSec}s target
                </span>
                <span className="rounded-full border border-[#BFE0D1] bg-white px-3 py-1.5 font-medium">
                  <Target className="mr-1 inline h-3.5 w-3.5" /> Clear at {currentPlayLevel.unlockAfterScore}+
                </span>
              </div>
              <p className="pt-1 text-xs text-muted-foreground">
                Saarthi, your Future-You guide, will introduce this level and guide your first attempt.
              </p>
            </div>

            <div className="flex shrink-0 flex-col items-center gap-2">
              <div className="relative shrink-0 rounded-full bg-gradient-to-b from-emerald-50 to-teal-50 px-4 py-2 shadow-sm dark:from-emerald-950/40">
                <MascotBot size={160} state={guideSpeaking ? 'happy' : 'hello'} />
              </div>
              <button
                type="button"
                onClick={() => void speakGuideText(guideTaskText)}
                className="inline-flex items-center gap-1.5 text-xs font-semibold text-[#0F7D63] hover:text-emerald-800"
              >
                <Volume2 className="h-3.5 w-3.5" />
                {guideSpeaking ? 'Saarthi is speaking…' : 'Hear Saarthi'}
              </button>
            </div>

            <div className="flex min-w-[220px] flex-col gap-3 sm:flex-row lg:flex-col">
              <Button asChild className="flex-1 font-semibold">
                <Link to={`/record?level=${currentPlayLevel.id}`}>
                  Play level {currentPlayLevel.level} <ArrowRight className="ml-1 h-4 w-4" />
                </Link>
              </Button>
              <Button asChild variant="outline" className="font-semibold">
                <Link to="/play">View all 18 levels</Link>
              </Button>
            </div>
          </div>
        </Card>

        {/* Overall Progress — the single place to see every milestone */}
        <Card className="dash-card mb-8 p-6 md:p-7">
          <div className="mb-6 flex flex-wrap items-end justify-between gap-3">
            <div>
              <h2 className="text-xl font-bold">Overall Progress</h2>
              <p className="mt-1 text-sm text-muted-foreground">
                Every lesson, level, and badge you've earned — all in one place.
              </p>
            </div>
            <Badge variant="outline" className="border-[#BFE0D1] bg-white/80 text-[#0F7D63]">
              {overallCompleted} of {overallTotal} milestones
            </Badge>
          </div>

          <div className="grid gap-6 lg:grid-cols-[auto_1fr] lg:items-center">
            <div className="flex items-center justify-center">
              <div className="relative h-40 w-40">
                <svg viewBox="0 0 120 120" className="h-full w-full -rotate-90" aria-hidden="true">
                  <circle cx="60" cy="60" r={ringRadius} fill="none" stroke="#E3F1EA" strokeWidth="10" />
                  <circle
                    cx="60" cy="60" r={ringRadius} fill="none" stroke="#0F7D63" strokeWidth="10"
                    strokeLinecap="round" strokeDasharray={ringCircumference} strokeDashoffset={ringOffset}
                    className="transition-all duration-700 ease-out"
                  />
                </svg>
                <div className="absolute inset-0 flex flex-col items-center justify-center">
                  <span className="text-3xl font-bold tabular-nums">{overallPercent}%</span>
                  <span className="text-[10px] font-semibold uppercase tracking-wider text-muted-foreground">
                    complete
                  </span>
                </div>
              </div>
            </div>

            <div className="grid gap-3 sm:grid-cols-3">
              <Link to="/learn" className="dash-tile group block">
                <div className="flex items-center justify-between">
                  <div className="flex h-9 w-9 items-center justify-center rounded-lg bg-[#E8F6EF] text-[#0F7D63]">
                    <BookOpen className="h-4 w-4" />
                  </div>
                  <ArrowRight className="h-4 w-4 text-muted-foreground transition-transform group-hover:translate-x-0.5" />
                </div>
                <p className="mt-3 text-xs font-semibold text-muted-foreground">Learn lessons</p>
                <p className="mt-0.5 text-xl font-bold tabular-nums">
                  {learnCompleted}<span className="text-sm font-medium text-muted-foreground">/{learnLessons.length}</span>
                </p>
                <Progress value={learnPercent} className="mt-2 h-1.5" />
              </Link>

              <Link to="/play" className="dash-tile group block">
                <div className="flex items-center justify-between">
                  <div className="flex h-9 w-9 items-center justify-center rounded-lg bg-[#E8F6EF] text-[#0F7D63]">
                    <Gamepad2 className="h-4 w-4" />
                  </div>
                  <ArrowRight className="h-4 w-4 text-muted-foreground transition-transform group-hover:translate-x-0.5" />
                </div>
                <p className="mt-3 text-xs font-semibold text-muted-foreground">Play levels</p>
                <p className="mt-0.5 text-xl font-bold tabular-nums">
                  {playCompleted}<span className="text-sm font-medium text-muted-foreground">/{PLAY_LEVELS.length}</span>
                </p>
                <Progress value={playPercent} className="mt-2 h-1.5" />
              </Link>

              <Link to="/play#badges" className="dash-tile group block">
                <div className="flex items-center justify-between">
                  <div className="flex h-9 w-9 items-center justify-center rounded-lg bg-[#FFF4E5] text-warning">
                    <Award className="h-4 w-4" />
                  </div>
                  <ArrowRight className="h-4 w-4 text-muted-foreground transition-transform group-hover:translate-x-0.5" />
                </div>
                <p className="mt-3 text-xs font-semibold text-muted-foreground">Badges earned</p>
                <p className="mt-0.5 text-xl font-bold tabular-nums">
                  {badges.length}<span className="text-sm font-medium text-muted-foreground">/{allBadges.length}</span>
                </p>
                <Progress value={badgePercent} className="mt-2 h-1.5" />
              </Link>
            </div>
          </div>
        </Card>

        {/* Mode details */}
        <div className="mb-8 grid gap-6 md:grid-cols-2">
          <Link to="/learn" className="dash-card group block p-6">
            <div className="flex items-start justify-between">
              <div className="flex h-11 w-11 items-center justify-center rounded-xl bg-[#0F7D63] text-white shadow-sm">
                <GraduationCap className="h-5 w-5" />
              </div>
              <ArrowRight className="h-5 w-5 text-muted-foreground transition-transform group-hover:translate-x-1" />
            </div>
            <h3 className="mt-4 text-lg font-bold">Learn Mode</h3>
            <p className="mt-1 min-h-[40px] text-sm text-muted-foreground">
              Bite-sized lessons that build the foundations — structure, storytelling, tone, and more.
            </p>
            <div className="mt-4 flex items-center justify-between text-xs font-semibold">
              <span className="text-muted-foreground">{learnCompleted} of {learnLessons.length} lessons complete</span>
              <span className="tabular-nums text-[#0F7D63]">{learnPercent}%</span>
            </div>
            <Progress value={learnPercent} className="mt-2 h-2" />
          </Link>

          <Link to="/play" className="dash-card group block p-6">
            <div className="flex items-start justify-between">
              <div className="flex h-11 w-11 items-center justify-center rounded-xl bg-[#0F7D63] text-white shadow-sm">
                <Gamepad2 className="h-5 w-5" />
              </div>
              <ArrowRight className="h-5 w-5 text-muted-foreground transition-transform group-hover:translate-x-1" />
            </div>
            <h3 className="mt-4 text-lg font-bold">Play Mode</h3>
            <p className="mt-1 min-h-[40px] text-sm text-muted-foreground">
              18 quest levels with your Future-You guide by your side — earn XP, climb ranks, and collect badges.
            </p>
            <div className="mt-4 flex items-center justify-between text-xs font-semibold">
              <span className="text-muted-foreground">{playCompleted} of {PLAY_LEVELS.length} levels cleared</span>
              <span className="tabular-nums text-[#0F7D63]">{playPercent}%</span>
            </div>
            <Progress value={playPercent} className="mt-2 h-2" />
          </Link>
        </div>

        {/* First run: one clear action instead of an empty dashboard */}
        {!statsLoading && (stats?.totalRecordings || 0) === 0 && (
          <Card className="dash-card mb-8 border-dashed">
            <CardContent className="flex flex-col items-start gap-4 p-6 sm:flex-row sm:items-center sm:justify-between">
              <div>
                <h2 className="text-lg font-semibold">Nothing measured yet</h2>
                <p className="mt-1 text-sm text-muted-foreground">
                  Your first reflection gives you a baseline. It takes one short recording.
                </p>
              </div>
              <Button asChild>
                <Link to="/record">Record your first reflection</Link>
              </Button>
            </CardContent>
          </Card>
        )}

        {/* Latest Analysis Results (If Available) */}
        {analysisData && (
          <div className="mb-8 animate-slide-up">
            <div className="flex items-center justify-between mb-4">
              <h2 className="text-2xl font-bold">Latest Analysis</h2>
              <Badge variant="outline" className="text-primary border-primary/50">
                {new Date(latestRecording?.created_at || "").toLocaleDateString()}
              </Badge>
            </div>
            <Card className="dash-card">
              <CardContent className="p-6 flex items-center justify-between">
                <div>
                  <h3 className="font-semibold text-lg mb-1">{latestRecording?.title || 'Video Analysis'}</h3>
                  <p className="text-muted-foreground text-sm">
                    Recorded {new Date(latestRecording?.created_at || "").toLocaleDateString()}
                  </p>
                </div>
                <div className="flex items-center gap-6">
                  <div className="text-right hidden sm:block">
                    <div className="text-2xl font-bold text-primary">{analysisData.overall_score}</div>
                    <div className="text-xs text-muted-foreground">Overall Score</div>
                  </div>
                  <Button asChild>
                    <Link to={`/analysis/${latestRecording?.id}`}>
                      View Full Report
                    </Link>
                  </Button>
                </div>
              </CardContent>
            </Card>
          </div>
        )}

        {/* Stats Grid */}
        <div className="grid gap-6 md:grid-cols-2 lg:grid-cols-4 mb-8">
          {statsLoading ? (
            Array.from({ length: 4 }).map((_, index) => (
              <StatCardSkeleton key={index} />
            ))
          ) : (
            statsCards.map((stat, index) => {
              const Icon = stat.icon;
              return (
                <Card 
                  key={stat.title} 
                  className="dash-card"
                >
                  <CardHeader className="flex flex-row items-center justify-between pb-2">
                    <CardTitle className="text-sm font-medium text-muted-foreground">
                      {stat.title}
                    </CardTitle>
                    <Icon className={`h-5 w-5 ${stat.color}`} />
                  </CardHeader>
                  <CardContent>
                    <div className="text-3xl font-bold mb-1 tabular-nums">{stat.value}</div>
                    <p className="text-sm text-muted-foreground">{stat.change}</p>
                  </CardContent>
                </Card>
              );
            })
          )}
        </div>

        {/* Streak & Journey */}
        <div className="grid gap-6 lg:grid-cols-2 mb-8">
          {/* Streak Counter */}
          <Card className="dash-card">
            <CardHeader>
              <CardTitle className="flex items-center gap-2">
                <Flame className="h-5 w-5 text-warning" />
                Your Streak
              </CardTitle>
              <CardDescription>Keep the momentum going!</CardDescription>
            </CardHeader>
            <CardContent className="space-y-4">
              <div className="flex items-center justify-between">
                <div>
                  <p className="text-sm text-muted-foreground">Current Streak</p>
                  <div className="flex items-center gap-2 mt-1">
                    <span className="text-4xl font-bold">{streak}</span>
                    <span className="text-muted-foreground">days</span>
                    {streak > 0 && <Flame className="h-6 w-6 text-warning" />}
                  </div>
                </div>
                <div className="text-right">
                  <p className="text-sm text-muted-foreground">Longest</p>
                  <div className="flex items-center gap-2 mt-1 justify-end">
                    <Trophy className="h-5 w-5 text-warning" />
                    <span className="text-2xl font-bold text-muted-foreground">{longestStreak}</span>
                  </div>
                </div>
              </div>
              <Progress value={longestStreak > 0 ? (streak / longestStreak) * 100 : 0} className="h-2" />
              <p className="text-xs font-medium text-muted-foreground">
                              {streakMultiplier > 1
                                ? `Streak bonus active: +${Math.round((streakMultiplier - 1) * 100)}% XP on everything you earn.`
                                : 'Reach a 3-day streak for +10% XP, and 7 days for +20% XP.'}
                            </p>
            </CardContent>
          </Card>

          {/* Journey Map */}
          <Card className="dash-card">
            <CardHeader>
              <CardTitle>Your Journey</CardTitle>
              <CardDescription>Progress through the 18 quest levels</CardDescription>
            </CardHeader>
            <CardContent>
              <div className="flex items-center justify-between mb-4 overflow-x-auto pb-2">
                {PLAY_LEVELS.map((level, idx) => {
                  const status = getStatus(level);
                  const isDone = status.status === 'completed';
                  const isCurrent = status.status === 'available';
                  const isLocked = status.status === 'locked';
                  return (
                    <div key={level.id} className="flex flex-col items-center relative flex-1 min-w-[90px]">
                      <div 
                        className={`w-12 h-12 rounded-full flex items-center justify-center border-2 ${
                          isDone 
                            ? 'bg-emerald-500/10 border-emerald-500' 
                            : isLocked 
                              ? 'bg-muted border-border opacity-40'
                              : 'bg-primary/10 border-primary'
                        }`}
                      >
                        {isDone ? (
                                                  <Check className="h-5 w-5 text-emerald-600" />
                                                ) : isLocked ? (
                                                  <Lock className="h-5 w-5 text-muted-foreground" />
                                                ) : (
                                                  <Target className="h-5 w-5 text-primary" aria-hidden="true" />
                                                )}
                      </div>
                      <p className={`text-xs mt-2 font-medium ${isDone || isCurrent ? 'text-foreground' : 'text-muted-foreground'}`}>
                        L{level.level}
                      </p>
                      {idx < PLAY_LEVELS.length - 1 && (
                        <div className={`absolute top-6 left-[60%] w-full h-0.5 ${
                          getStatus(PLAY_LEVELS[idx + 1]).status !== 'locked' ? 'bg-emerald-500' : 'bg-border'
                        }`} />
                      )}
                    </div>
                  );
                })}
              </div>
              <p className="text-sm text-center text-muted-foreground">
                You're on <strong className="text-foreground">Level {currentPlayLevel.level}</strong> of {PLAY_LEVELS.length} in Play Mode!
              </p>
            </CardContent>
          </Card>
        </div>

        {/* Trophy Case Preview */}
        <Card className="dash-card mb-8">
          <CardHeader>
            <div className="flex items-center justify-between">
              <div>
                <CardTitle className="flex items-center gap-2">
                  <Trophy className="h-5 w-5 text-warning" />
                  Trophy Case
                </CardTitle>
                <CardDescription>Collect badges across quests, streaks, and mastery</CardDescription>
              </div>
              <Button asChild variant="outline" size="sm">
                <Link to="/play">View All Badges</Link>
              </Button>
            </div>
          </CardHeader>
          <CardContent>
            <div className="flex items-center justify-between mb-4">
              <p className="text-sm text-muted-foreground">
                <span className="font-bold text-foreground">{badges.length}</span> / {allBadges.length} badges unlocked
              </p>
              <Badge variant="outline" className="border-primary/50 text-primary">
                Level {playerLevel.level}: {playerLevel.currentRank.title}
              </Badge>
            </div>
            <div className="grid grid-cols-3 sm:grid-cols-5 md:grid-cols-8 gap-2">
              {allBadges.slice(0, 16).map((badge) => {
                const earned = hasBadge(badges, badge);
                return (
                  <div
                    key={badge.id}
                    className={`relative flex flex-col items-center justify-center rounded-xl border p-2 text-center shadow-sm ${earned
                      ? 'bg-white border-primary/30 dark:bg-card'
                      : 'bg-white/70 border-border opacity-60 dark:bg-card/60'
                    }`}
                    title={earned ? badge.title : 'Locked'}
                  >
                    <div className={`flex h-9 w-9 items-center justify-center rounded-full text-xs font-bold ${earned ? 'bg-primary text-primary-foreground' : 'bg-muted text-muted-foreground'}`}>
                      {badge.title.slice(0, 1)}
                    </div>
                    <p className="mt-1 text-[9px] font-semibold leading-tight line-clamp-1">{badge.title}</p>
                    {earned && <CheckCircle2 className="mt-1 h-3 w-3 text-primary" />}
                  </div>
                );
              })}
            </div>
          </CardContent>
        </Card>

        <div className="grid gap-6 lg:grid-cols-2 mb-8">
          {/* Performance Chart */}
          {performanceLoading ? (
            <ChartSkeleton />
          ) : (
            <Card className="dash-card">
              <CardHeader>
                <CardTitle>Performance Trend</CardTitle>
                <CardDescription>Your progress over the last 6 months</CardDescription>
              </CardHeader>
              <CardContent>
                <ChartContainer
                  config={{
                    score: {
                    label: "Score",
                    color: "hsl(var(--primary))",
                  },
                }}
                className="h-[250px]"
              >
                <AreaChart data={performanceData}>
                  <defs>
                    <linearGradient id="colorScore" x1="0" y1="0" x2="0" y2="1">
                      <stop offset="5%" stopColor="hsl(var(--primary))" stopOpacity={0.3}/>
                      <stop offset="95%" stopColor="hsl(var(--primary))" stopOpacity={0}/>
                    </linearGradient>
                  </defs>
                  <CartesianGrid strokeDasharray="3 3" stroke="hsl(var(--border))" />
                  <XAxis 
                    dataKey="month" 
                    stroke="hsl(var(--muted-foreground))"
                    fontSize={12}
                  />
                  <YAxis 
                    stroke="hsl(var(--muted-foreground))"
                    fontSize={12}
                  />
                  <ChartTooltip content={<ChartTooltipContent />} />
                  <Area 
                    type="monotone" 
                    dataKey="score" 
                    stroke="hsl(var(--primary))" 
                    fill="url(#colorScore)"
                    strokeWidth={2}
                  />
                </AreaChart>
              </ChartContainer>
            </CardContent>
          </Card>
          )}

          {/* Weekly Activity */}
          {weeklyLoading ? (
            <ChartSkeleton />
          ) : (
          <Card className="dash-card">
            <CardHeader>
              <CardTitle>Weekly Activity</CardTitle>
              <CardDescription>Your daily engagement this week</CardDescription>
            </CardHeader>
            <CardContent>
              <ChartContainer
                config={{
                  value: {
                    label: "Activity",
                    color: "hsl(var(--accent))",
                  },
                }}
                className="h-[250px]"
              >
                <BarChart data={weeklyData}>
                  <CartesianGrid strokeDasharray="3 3" stroke="hsl(var(--border))" />
                  <XAxis 
                    dataKey="day" 
                    stroke="hsl(var(--muted-foreground))"
                    fontSize={12}
                  />
                  <YAxis 
                    stroke="hsl(var(--muted-foreground))"
                    fontSize={12}
                  />
                  <ChartTooltip content={<ChartTooltipContent />} />
                  <Bar 
                    dataKey="value" 
                    fill="hsl(var(--accent))" 
                    radius={[8, 8, 0, 0]}
                  />
                </BarChart>
              </ChartContainer>
            </CardContent>
          </Card>
          )}
        </div>


        <div className="grid gap-6 lg:grid-cols-3 mb-8">
          {/* Progress Tracking */}
          <Card className="dash-card lg:col-span-2">
            <CardHeader>
              <CardTitle>Progress Tracking</CardTitle>
              <CardDescription>Measured against a 5-per-week and 30-total practice target</CardDescription>
            </CardHeader>
            <CardContent className="space-y-6">
              {progressData.map((item, index) => (
                <div key={item.name} className="space-y-2">
                  <div className="flex items-center justify-between text-sm">
                    <span className="font-medium">{item.name}</span>
                    <span className="text-muted-foreground">{item.value}%</span>
                  </div>
                  <Progress value={item.value} className="h-2" />
                </div>
              ))}
            </CardContent>
          </Card>

          {/* Recent Activity */}
          <Card className="dash-card">
            <CardHeader>
              <CardTitle>Recent Activity</CardTitle>
              <CardDescription>Your latest achievements</CardDescription>
            </CardHeader>
            <CardContent className="space-y-4">
              {recentActivity.length > 0 ? (
                recentActivity.map((activity, index) => {
                  const Icon = activity.icon;
                  return (
                    <div 
                      key={index} 
                      className="flex items-start gap-3 pb-4 border-b border-border/50 last:border-0 last:pb-0"
                    >
                      <div className={`p-2 rounded-lg bg-muted ${activity.color}`}>
                        <Icon className={`h-4 w-4 ${activity.animated ? 'animate-spin' : ''}`} />
                      </div>
                      <div className="flex-1 space-y-1">
                        <div className="flex items-center gap-2">
                          <p className="text-sm font-medium leading-none">
                            {activity.title}
                          </p>
                          {activity.status === 'processing' && (
                            <span className="text-xs px-1.5 py-0.5 rounded bg-accent/20 text-accent">
                              Processing
                            </span>
                          )}
                          {activity.status === 'completed' && (
                            <span className="text-xs px-1.5 py-0.5 rounded bg-success/20 text-success">
                              Ready
                            </span>
                          )}
                        </div>
                        <p className="text-xs text-muted-foreground">
                          {activity.time}
                        </p>
                      </div>
                    </div>
                  );
                })
              ) : (
                <p className="text-sm text-muted-foreground text-center py-4">
                  No recent activity yet
                </p>
              )}
            </CardContent>
          </Card>
        </div>
      </div>
    </Layout>
  );
};

export default Dashboard;
