import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { motion } from 'framer-motion';
import { Check, X, RotateCcw, ArrowRight, Flame, Wind, CameraOff, Video, Mic } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { Progress } from '@/components/ui/progress';
import { MascotBot } from '@/components/companion/MascotBot';
import { cn } from '@/lib/utils';
import type { ChoiceItem, OrderItem, PlayLevel, QuizItem } from '@/data/playLevels';
import {
  FILLER_WORDS,
  QUIZ_LIVES,
  QUIZ_SECONDS,
  clampScore,
  computeBreathingScore,
  computeFillerHuntScore,
  computeQuizScore,
} from '@/lib/playScoring';

interface StageProps {
  onFinish: (score: number) => void;
}

const shuffle = <T,>(items: T[]): T[] => {
  const copy = [...items];
  for (let i = copy.length - 1; i > 0; i--) {
    const j = Math.floor(Math.random() * (i + 1));
    [copy[i], copy[j]] = [copy[j], copy[i]];
  }
  return copy;
};

/* ------------------------------------------------------------------ */
/* 1. Swipe quiz — "Does this line follow the rule?"                  */
/* ------------------------------------------------------------------ */

function QuizStage({ items, onFinish }: StageProps & { items: QuizItem[] }) {
  const [index, setIndex] = useState(0);
  const [correct, setCorrect] = useState(0);
  const [picked, setPicked] = useState<boolean | 'timeout' | null>(null);
  const [streak, setStreak] = useState(0);
  const [bestStreak, setBestStreak] = useState(0);
  const [lives, setLives] = useState(QUIZ_LIVES);
  const [timeLeft, setTimeLeft] = useState(QUIZ_SECONDS);
  const [points, setPoints] = useState(0);
  const [flash, setFlash] = useState<'hit' | 'miss' | null>(null);
  const lockedRef = useRef(false);

  const item = items[index];
  const total = items.length;

  useEffect(() => { lockedRef.current = false; }, [index]);

  useEffect(() => {
    if (!item || picked !== null || lives <= 0) return;
    setTimeLeft(QUIZ_SECONDS);
    const started = Date.now();
    const t = window.setInterval(() => {
      const left = Math.max(0, QUIZ_SECONDS - (Date.now() - started) / 1000);
      setTimeLeft(left);
      if (left <= 0) window.clearInterval(t);
    }, 100);
    return () => window.clearInterval(t);
  }, [index, item, picked, lives]);

  const finishGame = useCallback((finalCorrect: number, best: number, finalPoints: number) => {
    onFinish(computeQuizScore(finalCorrect, total, best, finalPoints));
  }, [onFinish, total]);

  useEffect(() => {
    if (timeLeft <= 0 && picked === null && item && lives > 0 && !lockedRef.current) {
      lockedRef.current = true;
      setPicked('timeout');
      setFlash('miss');
      setStreak(0);
      setLives((l) => l - 1);
    }
  }, [timeLeft, picked, item, lives]);

  if (!item) return null;

  const commitPick = (value: boolean) => {
    if (picked !== null || lockedRef.current) return;
    lockedRef.current = true;
    setPicked(value);
    const isHit = value === item.answer;
    if (isHit) {
      const nextStreak = streak + 1;
      const gained = 10 + Math.min(5, nextStreak - 1) * 2 + (timeLeft > 4 ? 3 : 0);
      setCorrect((c) => c + 1);
      setStreak(nextStreak);
      setBestStreak((b) => Math.max(b, nextStreak));
      setPoints((p) => p + gained);
      setFlash('hit');
    } else {
      setStreak(0);
      setLives((l) => l - 1);
      setFlash('miss');
    }
  };

  const next = () => {
    if (index + 1 >= total || lives <= 0) {
      finishGame(correct, bestStreak, points);
      return;
    }
    setIndex((i) => i + 1);
    setPicked(null);
    setFlash(null);
  };

  const timerPct = (timeLeft / QUIZ_SECONDS) * 100;
  const timerDanger = timeLeft <= 3;
  const confidencePct = Math.round((correct / total) * 100);

  return (
    <div className="space-y-3">
      <div className="flex items-center justify-between gap-2 text-xs font-semibold">
        <span className="text-muted-foreground">Round {index + 1}/{total}</span>
        <div className="flex items-center gap-3">
          <span className={cn('flex items-center gap-1', streak >= 2 ? 'text-orange-500' : 'text-muted-foreground')}>
            <Flame className={cn('h-3.5 w-3.5', streak >= 2 && 'fill-orange-400')} />
            {streak}x
          </span>
          <span className="text-violet-600 font-bold">{points} pts</span>
          <span className="tracking-tight" aria-label={`${lives} lives`}>
            {Array.from({ length: QUIZ_LIVES }).map((_, i) => (
              <span key={i} className={i < lives ? '' : 'opacity-25'}>{'\u2764'}</span>
            ))}
          </span>
        </div>
      </div>

      <div>
        <div className="flex justify-between text-[10px] mb-1">
          <span className="font-bold text-violet-600 uppercase tracking-wide">Confidence meter</span>
          <span className="text-muted-foreground">{confidencePct}%</span>
        </div>
        <div className="h-2.5 w-full rounded-full bg-muted overflow-hidden border border-violet-200/50">
          <motion.div
            className="h-full rounded-full bg-gradient-to-r from-violet-500 to-fuchsia-500"
            animate={{ width: `${confidencePct}%` }}
            transition={{ type: 'spring', stiffness: 120, damping: 18 }}
          />
        </div>
      </div>

      <div className="h-2 w-full rounded-full bg-muted overflow-hidden">
        <motion.div
          className={cn('h-full rounded-full', timerDanger ? 'bg-rose-500' : 'bg-emerald-500')}
          animate={{ width: `${timerPct}%` }}
          transition={{ duration: 0.1, ease: 'linear' }}
        />
      </div>
      <div className="flex justify-between text-[10px] text-muted-foreground -mt-1">
        <span className={cn(timerDanger && picked === null && 'text-rose-500 font-bold animate-pulse')}>
          {picked === null ? `${Math.ceil(timeLeft)}s — decide fast!` : 'locked'}
        </span>
        <span>{correct}/{total} correct</span>
      </div>

      <div className="rounded-2xl border-2 border-violet-200/40 bg-violet-50/40 dark:bg-violet-950/10 p-4 text-center">
        <p className="text-base sm:text-lg font-semibold leading-relaxed">{item.text}</p>
        {flash && (
          <span className={cn('text-xs font-extrabold px-2 py-1 rounded-full', flash === 'hit' ? 'bg-emerald-500 text-white' : 'bg-rose-500 text-white')}>
            {flash === 'hit' ? `+${10 + Math.min(5, streak) * 2}${timeLeft > 4 ? ' speed' : ''}` : 'MISS'}
          </span>
        )}
      </div>

      {picked === null ? (
        <>
          <p className="text-center text-[11px] text-muted-foreground">Pick fast — is this a <span className="font-semibold text-emerald-600">Power move</span> or a <span className="font-semibold text-rose-500">Trap</span>?</p>
          <div className="grid grid-cols-2 gap-3">
            <Button
              variant="outline"
              className="h-14 border-rose-300 text-rose-600 hover:bg-rose-50 font-bold text-base"
              onClick={() => commitPick(false)}
            >
              <X className="h-5 w-5 mr-1.5" /> Trap
            </Button>
            <Button
              className="h-14 bg-emerald-500 hover:bg-emerald-400 text-white font-bold text-base"
              onClick={() => commitPick(true)}
            >
              <Check className="h-5 w-5 mr-1.5" /> Power move
            </Button>
          </div>
        </>
      ) : (
        <motion.div
          initial={{ opacity: 0, y: 8 }}
          animate={{ opacity: 1, y: 0 }}
          className={cn(
            'rounded-xl p-3 text-sm border',
            (picked !== 'timeout' && picked === item.answer)
              ? 'bg-emerald-500/10 border-emerald-500/40 text-emerald-700'
              : 'bg-amber-500/10 border-amber-500/40 text-amber-700'
          )}
        >
          <p className="font-bold">
            {picked === 'timeout' ? "Time's up - here's the trick" : (picked === item.answer ? 'Nice read! +points' : "Close - here's the trick")}
          </p>
          <p className="mt-0.5">{item.explain}</p>
        </motion.div>
      )}

      <Button className="w-full font-bold" onClick={next} disabled={picked === null}>
        {index + 1 >= total || (lives <= 0 && picked !== null) ? 'See your score' : 'Next card'}
        <ArrowRight className="h-4 w-4 ml-1.5" />
      </Button>
    </div>
  );
}

/* ------------------------------------------------------------------ */
/* 2. Tap-to-order puzzle                                              */
/* ------------------------------------------------------------------ */

function OrderStage({ items, onFinish, prompt }: StageProps & { items: OrderItem[]; prompt?: string }) {
  const correctIds = useMemo(() => items.map((i) => i.id), [items]);
  const shuffled = useMemo(() => shuffle(items), [items]);
  const [picked, setPicked] = useState<string[]>([]);
  const [checked, setChecked] = useState(false);
  const [finalScore, setFinalScore] = useState(0);

  const tap = (id: string) => {
    if (checked || picked.includes(id)) return;
    setPicked((prev) => [...prev, id]);
  };

  const reset = () => {
    setPicked([]);
    setChecked(false);
    setFinalScore(0);
  };

  const check = () => {
    const hits = picked.reduce((acc, id, i) => acc + (id === correctIds[i] ? 1 : 0), 0);
    setFinalScore(clampScore((hits / items.length) * 100));
    setChecked(true);
  };

  return (
    <div className="space-y-4">
      <p className="text-sm text-muted-foreground text-center">
        Tap the cards in the right order. {prompt}
      </p>

      <div className="space-y-2">
        {shuffled.map((item) => {
          const position = picked.indexOf(item.id);
          const isPicked = position >= 0;
          const isCorrectPosition = checked && correctIds[position] === item.id;
          return (
            <button
              key={item.id}
              type="button"
              onClick={() => tap(item.id)}
              disabled={isPicked}
              className={cn(
                'w-full text-left rounded-xl border-2 p-3 transition-all flex items-center gap-3',
                isPicked
                  ? checked
                    ? isCorrectPosition
                      ? 'bg-emerald-500/10 border-emerald-500/50'
                      : 'bg-rose-500/10 border-rose-500/50'
                    : 'bg-muted border-emerald-500/40'
                  : 'bg-card border-border hover:border-emerald-400 hover:shadow-sm'
              )}
            >
              <span
                className={cn(
                  'w-7 h-7 rounded-full flex items-center justify-center text-xs font-bold shrink-0',
                  isPicked ? 'bg-emerald-500 text-white' : 'bg-muted text-muted-foreground'
                )}
              >
                {isPicked ? position + 1 : '·'}
              </span>
              <span>
                <span className="block text-sm font-bold">{item.label}</span>
                <span className="block text-xs text-muted-foreground">{item.hint}</span>
              </span>
            </button>
          );
        })}
      </div>

      {checked && (
        <p
          className={cn(
            'text-center text-sm font-semibold',
            finalScore >= 100 ? 'text-emerald-600' : 'text-amber-600'
          )}
        >
          {finalScore >= 100 ? 'Perfect order!' : `${finalScore}% in order — good instinct.`}
        </p>
      )}

      <div className="flex gap-2">
        {picked.length > 0 && !checked && (
          <Button variant="outline" onClick={reset} className="flex-1">
            <RotateCcw className="h-4 w-4 mr-1.5" /> Reset
          </Button>
        )}
        {!checked ? (
          <Button
            className="flex-1 bg-emerald-500 hover:bg-emerald-400 text-white font-bold"
            disabled={picked.length !== items.length}
            onClick={check}
          >
            Check order
          </Button>
        ) : (
          <Button className="flex-1" onClick={() => onFinish(finalScore)}>
            Continue <ArrowRight className="h-4 w-4 ml-1.5" />
          </Button>
        )}
      </div>
    </div>
  );
}

/* ------------------------------------------------------------------ */
/* 3. Karaoke reading                                                  */
/* ------------------------------------------------------------------ */

export const LINE_SECONDS = 6;
const LINE_DURATION_MS = LINE_SECONDS * 1000;

export function KaraokeStage({
  phrases,
  onFinish,
  paused = false,
}: StageProps & { phrases: string[]; paused?: boolean }) {
  const [index, setIndex] = useState(0);
  const [nailed, setNailed] = useState<boolean[]>([]);
  const [lives, setLives] = useState(QUIZ_LIVES);
  const totalPhrases = phrases.length;
  const done = totalPhrases === 0 || index >= totalPhrases;
  const progress = totalPhrases === 0 ? 100 : Math.round((Math.min(index, totalPhrases) / totalPhrases) * 100);
  const nailedCount = nailed.filter(Boolean).length;
  const remainingMsRef = useRef<number>(LINE_DURATION_MS);
  const timerStartRef = useRef<number | null>(null);
  const resolvedIndexRef = useRef<number>(-1);
  const finishedRef = useRef(false);

  // Reset per-line countdown whenever the active line changes.
  useEffect(() => {
    remainingMsRef.current = LINE_DURATION_MS;
    timerStartRef.current = null;
  }, [index, totalPhrases]);

  // Each current line must be nailed within LINE_SECONDS, otherwise it is skipped.
  useEffect(() => {
    if (done || paused) return;
    const delayMs = Math.max(0, remainingMsRef.current);
    timerStartRef.current = Date.now();
    const timer = window.setTimeout(() => {
      timerStartRef.current = null;
      remainingMsRef.current = LINE_DURATION_MS;
      if (resolvedIndexRef.current === index) return;
      resolvedIndexRef.current = index;
      setNailed((prev) => [...prev, false]);
      setLives((l) => Math.max(0, l - 1));
      setIndex((i) => i + 1);
    }, delayMs);
    return () => {
      window.clearTimeout(timer);
      if (timerStartRef.current !== null) {
        const elapsed = Date.now() - timerStartRef.current;
        remainingMsRef.current = Math.max(0, delayMs - elapsed);
        timerStartRef.current = null;
      }
    };
  }, [index, done, paused, totalPhrases]);

  const next = () => {
    if (done) {
      if (finishedRef.current) return;
      finishedRef.current = true;
      const score = totalPhrases === 0 ? 0 : clampScore((nailedCount / totalPhrases) * 100);
      onFinish(score);
      return;
    }
    if (resolvedIndexRef.current === index) return;
    resolvedIndexRef.current = index;
    timerStartRef.current = null;
    remainingMsRef.current = LINE_DURATION_MS;
    setNailed((prev) => [...prev, true]);
    setIndex((i) => i + 1);
  };

  return (
    <div className="space-y-4">
      <div className="flex items-center justify-between text-xs font-semibold">
        <span className="rounded-full bg-emerald-100 text-emerald-700 px-2.5 py-1">MISSION: Clear the lines</span>
        <span className="flex items-center gap-2">
          <span className="tracking-tight" aria-label={`${lives} lives`}>
            {Array.from({ length: QUIZ_LIVES }).map((_, i) => (
              <span key={i} className={i < lives ? '' : 'opacity-25'}>{'\u2764'}</span>
            ))}
          </span>
          <span className="text-muted-foreground">{index}/{phrases.length}</span>
        </span>
      </div>

      <div>
        <div className="flex justify-between text-[10px] mb-1">
          <span className="font-bold text-emerald-600 uppercase tracking-wide">Boss HP</span>
          <span className="text-muted-foreground">{progress}% cleared</span>
        </div>
        <div className="h-2.5 w-full rounded-full bg-muted overflow-hidden border border-emerald-200/50">
          <motion.div className="h-full rounded-full bg-gradient-to-r from-emerald-500 to-teal-400"
            animate={{ width: `${progress}%` }} transition={{ type: 'spring', stiffness: 120, damping: 18 }} />
        </div>
      </div>

      <div className="max-h-[240px] overflow-y-auto pr-1 space-y-2">
        {phrases.map((line, i) => {
          const isCurrent = i === index;
          const isDone = i < index;
          const isNailed = nailed[i];
          return (
            <motion.div
              key={`${line}-${i}`}
              initial={{ opacity: 0, y: 6 }}
              animate={{ opacity: 1, y: 0 }}
              className={cn(
                'rounded-xl border-2 p-3 flex items-start gap-2 transition-all',
                isCurrent
                  ? 'border-emerald-500 bg-emerald-500/10 shadow-sm ring-1 ring-emerald-400/30'
                  : isDone
                  ? 'border-emerald-500/20 bg-emerald-500/5 opacity-75'
                  : 'border-border bg-card opacity-70'
              )}
            >
              <span
                className={cn(
                  'w-6 h-6 rounded-full flex items-center justify-center text-[11px] font-bold shrink-0',
                  isCurrent
                    ? 'bg-emerald-500 text-white'
                    : isDone
                    ? isNailed
                      ? 'bg-emerald-500/20 text-emerald-700'
                      : 'bg-rose-500/20 text-rose-700'
                    : 'bg-muted text-muted-foreground'
                )}
              >
                {isDone ? (isNailed ? '✓' : '✗') : i + 1}
              </span>
              <p className={cn('text-sm font-semibold leading-snug', isCurrent && 'text-base font-extrabold')}>
                {line}
              </p>
              {isCurrent && (
                <span className="ml-auto shrink-0 text-[10px] font-bold uppercase text-emerald-600 animate-pulse">say it!</span>
              )}
            </motion.div>
          );
        })}
      </div>

      <p className="text-center text-[11px] text-muted-foreground">
        Say each line out loud, then tap "Nailed it - next line". Each line gives you {LINE_SECONDS} seconds.
      </p>

      <Button
        className="w-full bg-emerald-500 hover:bg-emerald-400 text-white font-bold"
        onClick={next}
      >
        {done ? 'Boss cleared!' : 'Nailed it - next line'} <ArrowRight className="h-4 w-4 ml-1.5" />
      </Button>
    </div>
  );
}

/* ------------------------------------------------------------------ */
/* 4. Breathing game                                                   */
/* ------------------------------------------------------------------ */

const BREATH_STEPS = [
  { label: 'Breathe in', seconds: 4, scale: 1.22 },
  { label: 'Breathe out', seconds: 6, scale: 0.82 },
  { label: 'Breathe in', seconds: 4, scale: 1.22 },
  { label: 'Breathe out', seconds: 6, scale: 0.82 },
];
const BREATH_CUMULATIVE = [4, 10, 14, 20];
const BREATH_TOTAL = 20;

const BREATH_COACHING: Record<string, string[]> = {
  'Breathe in': [
    'Sit tall - gently lift your chest.',
    'Are your shoulders relaxed? Drop them down.',
    'Chin level. Look straight ahead.',
  ],
  'Breathe out': [
    'Let your shoulders fall. Unclench your jaw.',
    'Sit back a little - keep your spine supported.',
    'Hands relaxed. Face soft. You are safe here.',
  ],
};

function BreathingStage({ onFinish, showCamera, challenges }: StageProps & { showCamera?: boolean; challenges?: string[] }) {
  const videoRef = useRef<HTMLVideoElement>(null);
  const streamRef = useRef<MediaStream | null>(null);
  const [camera, setCamera] = useState<'requesting' | 'live' | 'off'>(showCamera ? 'requesting' : 'off');
  const [elapsed, setElapsed] = useState(0);
  const [taps, setTaps] = useState(0);
  const [tipIndex, setTipIndex] = useState(0);
  const [hitSteps, setHitSteps] = useState<boolean[]>([false, false, false, false]);
  const [lastHit, setLastHit] = useState<'perfect' | 'good' | 'miss' | null>(null);
  const [combo, setCombo] = useState(0);
  const [bestCombo, setBestCombo] = useState(0);
  const lastTapStepRef = useRef(-1);
  const done = elapsed >= BREATH_TOTAL;

  useEffect(() => {
    if (!showCamera) return;
    let cancelled = false;
    const start = async () => {
      try {
        const stream = await navigator.mediaDevices.getUserMedia({ video: { facingMode: 'user' }, audio: false });
        if (cancelled) { stream.getTracks().forEach((t) => t.stop()); return; }
        streamRef.current = stream;
        if (videoRef.current) { videoRef.current.srcObject = stream; await videoRef.current.play().catch(() => {}); }
        setCamera('live');
      } catch {
        if (!cancelled) setCamera('off');
      }
    };
    start();
    return () => { cancelled = true; streamRef.current?.getTracks().forEach((t) => t.stop()); streamRef.current = null; };
  }, [showCamera]);

  useEffect(() => {
    if (done) return;
    const timer = window.setInterval(() => {
      setElapsed((value) => Math.min(BREATH_TOTAL, Number((value + 0.1).toFixed(1))));
    }, 100);
    return () => window.clearInterval(timer);
  }, [done]);

  useEffect(() => {
    if (done) return;
    const timer = window.setInterval(() => setTipIndex((i) => i + 1), 2600);
    return () => window.clearInterval(timer);
  }, [done]);

  const step = Math.max(0, BREATH_CUMULATIVE.findIndex((end) => elapsed < end));
  const current = BREATH_STEPS[Math.min(step, BREATH_STEPS.length - 1)];
  const stepStart = step === 0 ? 0 : BREATH_CUMULATIVE[step - 1];
  const stepElapsed = elapsed - stepStart;
  const remaining = Math.max(0, Math.ceil(current.seconds - stepElapsed));
  const hits = hitSteps.filter(Boolean).length;
  const calmMeter = Math.round((elapsed / BREATH_TOTAL) * 60 + (hits / BREATH_STEPS.length) * 40);
  // tougher scoring: need good syncs
  const score = computeBreathingScore(hits, bestCombo);

  const tips = BREATH_COACHING[current.label] || BREATH_COACHING['Breathe in'];
  const tip = challenges && challenges.length > 0
    ? challenges[tipIndex % challenges.length]
    : tips[tipIndex % tips.length];

  const guideLine = done
    ? (hits >= 3 ? "Great work. You stayed calm and in control. That's real confidence." : "Good try. You missed some beats - replay and sync all 4 to unlock full calm power.")
    : (step === 0 ? "Step 1: Sit tall. Breathe in slowly with me. Tap when the breath changes." :
       step === 1 ? "Step 2: Breathe out slow. Drop your shoulders. Stay with the beat." :
       step === 2 ? "Step 3: Breathe in again. Keep your chin level. Don't rush." :
       "Step 4: Final breath out. Relax your face. Finish strong.");

  const onTap = () => {
    if (done) return;
    setTaps((t) => t + 1);
    const nearStart = stepElapsed <= 2.2;
    const alreadyHit = lastTapStepRef.current === step || hitSteps[step];
    if (nearStart && !alreadyHit) {
      lastTapStepRef.current = step;
      setHitSteps((prev) => { const n = [...prev]; n[step] = true; return n; });
      setLastHit('perfect');
      setCombo((c) => { const n = c + 1; setBestCombo((b) => Math.max(b, n)); return n; });
    } else if (!alreadyHit) {
      lastTapStepRef.current = step;
      setHitSteps((prev) => { const n = [...prev]; n[step] = true; return n; });
      setLastHit('good');
      setCombo((c) => { const n = c + 1; setBestCombo((b) => Math.max(b, n)); return n; });
    } else {
      setLastHit('good');
    }
    window.setTimeout(() => setLastHit(null), 700);
  };

  return (
    <div className="space-y-4 text-center">
      <div className="flex items-center justify-between gap-2 text-xs font-semibold">
        <span className="rounded-full bg-emerald-100 text-emerald-700 px-2.5 py-1">MISSION: Calm Sync</span>
        <span className="text-muted-foreground">Breath {Math.min(step + 1, 4)}/4</span>
      </div>

      {/* Guide bubble */}
      <div className="flex items-start gap-2 text-left rounded-2xl border-2 border-emerald-200 bg-emerald-50/70 dark:bg-emerald-950/20 p-3">
        <MascotBot size={48} state="calm" />
        <div>
          <p className="text-[10px] font-bold uppercase tracking-wide text-emerald-700">Saarthi (your guide)</p>
          <p className="text-sm font-medium text-foreground/90 leading-snug">{guideLine}</p>
        </div>
      </div>

      <div>
        <div className="flex justify-between text-[10px] mb-1">
          <span className="font-bold text-emerald-600 uppercase tracking-wide">Calm meter</span>
          <span className="text-muted-foreground">{calmMeter}%</span>
        </div>
        <div className="h-2.5 w-full rounded-full bg-muted overflow-hidden border border-emerald-200/50">
          <motion.div className="h-full rounded-full bg-gradient-to-r from-teal-400 to-emerald-500"
            animate={{ width: `${calmMeter}%` }} transition={{ type: 'spring', stiffness: 120, damping: 18 }} />
        </div>
      </div>

      {showCamera && (
        <div className="relative rounded-2xl overflow-hidden border-2 border-border bg-slate-900 aspect-[4/3] max-h-56 mx-auto">
          <video ref={videoRef} muted playsInline className="w-full h-full object-cover scale-x-[-1]" />
          {camera !== 'live' && (
            <div className="absolute inset-0 flex flex-col items-center justify-center text-center text-slate-300 p-4">
              {camera === 'requesting' ? (
                <p className="text-sm animate-pulse">Waking up the camera...</p>
              ) : (
                <>
                  <CameraOff className="h-7 w-7 mb-2" />
                  <p className="text-sm font-semibold">No camera - that is fine.</p>
                  <p className="text-xs text-slate-400">Follow Saarthi's coaching tips below.</p>
                </>
              )}
            </div>
          )}
          <div className="absolute top-2 left-2 rounded-full bg-black/50 px-2 py-0.5 text-[10px] font-bold text-emerald-300">
            LIVE COACH
          </div>
          <div className="absolute bottom-0 left-0 right-0 bg-gradient-to-t from-black/75 to-transparent p-3">
            <p className="text-[10px] font-bold uppercase tracking-wide text-emerald-300 mb-0.5">Real-time tip</p>
            <p className="text-xs sm:text-sm font-semibold text-white leading-snug">{tip}</p>
          </div>
        </div>
      )}

      <p className="text-sm text-muted-foreground">
        Follow the circle. <span className="font-semibold text-emerald-700">Tap when the breath changes</span> to score a sync. (Missed beats = lower score.)
      </p>

      <div className="relative h-44 flex items-center justify-center">
        <motion.div className="absolute w-36 h-36 rounded-full border-2 border-emerald-300/40"
          animate={{ scale: current.scale }} transition={{ duration: current.seconds, ease: 'easeInOut' }} />
        <motion.button
          type="button"
          onClick={onTap}
          className="relative w-28 h-28 rounded-full bg-gradient-to-br from-teal-400 to-emerald-600 text-white shadow-xl shadow-emerald-500/30 flex flex-col items-center justify-center font-bold"
          animate={{ scale: current.scale }}
          transition={{ duration: current.seconds, ease: 'easeInOut' }}
          whileTap={{ scale: 0.95 }}
        >
          <Wind className="h-6 w-6 mb-1" />
          <span className="text-[11px] uppercase tracking-wide">{done ? 'calm' : 'tap the beat'}</span>
        </motion.button>
        {lastHit && (
          <motion.div initial={{ opacity: 0, y: 10, scale: 0.8 }} animate={{ opacity: 1, y: -10, scale: 1 }}
            className={cn('absolute -top-1 text-xs font-extrabold px-2.5 py-1 rounded-full',
              lastHit === 'perfect' ? 'bg-emerald-500 text-white' : 'bg-teal-500 text-white')}>
            {lastHit === 'perfect' ? 'Perfect sync! +15' : 'Synced! +10'}
          </motion.div>
        )}
      </div>

      <div className="flex items-center justify-center gap-3">
        {BREATH_STEPS.map((_, i) => (
          <div key={i} className="flex flex-col items-center gap-1">
            <div className={cn('h-3.5 w-3.5 rounded-full border-2 transition-all',
              hitSteps[i] ? 'bg-emerald-500 border-emerald-500 scale-110' :
              i === step && !done ? 'border-emerald-500 animate-pulse bg-emerald-200' :
              'border-muted-foreground/30 bg-muted')} />
            <span className="text-[9px] text-muted-foreground">{i % 2 === 0 ? 'IN' : 'OUT'}</span>
          </div>
        ))}
        <span className="text-[10px] font-semibold text-muted-foreground ml-1">{hits}/4 synced</span>
      </div>

      <div>
        <p className="text-lg font-extrabold">{done ? (hits >= 3 ? 'Calm power unlocked' : 'Almost there - try again') : current.label}</p>
        <p className="text-xs text-muted-foreground">
          {done ? `${hits}/4 beats synced · Calm meter ${calmMeter}%` : `${remaining}s left · tap on each breath change`}
        </p>
      </div>

      {!showCamera && (
        <div className="rounded-xl border bg-emerald-500/5 px-3 py-2 text-left">
          <p className="text-[10px] font-bold uppercase tracking-wide text-emerald-700">Posture tip</p>
          <p className="text-xs text-muted-foreground mt-0.5">{tip}</p>
        </div>
      )}

      <Button
        className="w-full bg-emerald-500 hover:bg-emerald-400 text-white font-bold"
        disabled={!done}
        onClick={() => onFinish(score)}
      >
        {done ? `Claim calm power (${score} pts)` : 'Breathe with the circle...'}
      </Button>
    </div>
  );
}

/* ------------------------------------------------------------------ */
/* 5. Live posture hold                                                */
/* ------------------------------------------------------------------ */

const CHECKPOINT_SECONDS = 8;

function PostureHoldStage({ onFinish, challenges }: StageProps & { challenges: string[] }) {
  const cues = challenges.length > 0 ? challenges : ['Sit tall', 'Shoulders relaxed', 'Chin level', 'Feet planted'];
  const videoRef = useRef<HTMLVideoElement>(null);
  const streamRef = useRef<MediaStream | null>(null);
  const [camera, setCamera] = useState<'requesting' | 'live' | 'off'>('requesting');
  const [active, setActive] = useState(0);
  const [progress, setProgress] = useState(0);
  const [holding, setHolding] = useState(false);
  const [done, setDone] = useState<number[]>([]);
  const [finishedAll, setFinishedAll] = useState(false);

  useEffect(() => {
    let cancelled = false;
    const start = async () => {
      try {
        const stream = await navigator.mediaDevices.getUserMedia({ video: { facingMode: 'user' }, audio: false });
        if (cancelled) {
          stream.getTracks().forEach((t) => t.stop());
          return;
        }
        streamRef.current = stream;
        if (videoRef.current) {
          videoRef.current.srcObject = stream;
          await videoRef.current.play().catch(() => {});
        }
        setCamera('live');
      } catch {
        if (!cancelled) setCamera('off');
      }
    };
    start();
    return () => {
      cancelled = true;
      streamRef.current?.getTracks().forEach((t) => t.stop());
      streamRef.current = null;
    };
  }, []);

  useEffect(() => {
    if (!holding || finishedAll) return;
    const timer = window.setInterval(() => {
      setProgress((value) => Math.min(CHECKPOINT_SECONDS, Number((value + 0.1).toFixed(1))));
    }, 100);
    return () => window.clearInterval(timer);
  }, [holding, finishedAll]);

  // Finish the current 8-second checkpoint, then unlock the next cue.
  useEffect(() => {
    if (!holding || finishedAll || progress < CHECKPOINT_SECONDS) return;
    setHolding(false);
    setDone((prev) => (prev.includes(active) ? prev : [...prev, active]));
    setProgress(0);
    if (active + 1 >= cues.length) {
      setFinishedAll(true);
    } else {
      setActive(active + 1);
    }
  }, [progress, holding, finishedAll, active, cues.length]);

  const score = clampScore((done.length / cues.length) * 100);
  const currentCue = finishedAll ? 'All checkpoints done' : cues[active];

  return (
    <div className="space-y-4">
      <div className="relative rounded-2xl overflow-hidden border-2 border-border bg-slate-900 aspect-video">
        <video ref={videoRef} muted playsInline className="w-full h-full object-cover scale-x-[-1]" />
        {camera !== 'live' && (
          <div className="absolute inset-0 flex flex-col items-center justify-center text-center text-slate-300 p-4">
            {camera === 'requesting' ? (
              <p className="text-sm animate-pulse">Waking up the camera…</p>
            ) : (
              <>
                <CameraOff className="h-7 w-7 mb-2" />
                <p className="text-sm font-semibold">No camera — that is fine.</p>
                <p className="text-xs text-slate-400">Hold each cue and use the meter below.</p>
              </>
            )}
          </div>
        )}
        {/* Tall meter overlay */}
        <div className="absolute bottom-0 left-0 right-0 bg-gradient-to-t from-black/70 to-transparent p-3">
          <div className="flex items-center justify-between text-[11px] font-bold text-white mb-1">
            <span className="flex items-center gap-1">
              <Video className="h-3 w-3" /> Checkpoint {Math.min(done.length + 1, cues.length)} of {cues.length}
            </span>
            <span>{progress.toFixed(1)}s / {CHECKPOINT_SECONDS}s</span>
          </div>
          <Progress value={(progress / CHECKPOINT_SECONDS) * 100} className="h-2 bg-white/20" />
        </div>
      </div>

      <div className="flex items-start justify-center gap-2 text-left rounded-2xl border-2 border-emerald-200 bg-emerald-50/70 p-3">
        <MascotBot size={48} state="listening" />
        <div className="space-y-0.5">
          <p className="text-[10px] font-bold uppercase tracking-wide text-emerald-700">
            Saarthi (your guide)
          </p>
          <p className="text-[10px] font-bold uppercase tracking-wide text-emerald-700">
            {finishedAll ? 'Hold complete' : `Checkpoint ${active + 1} of ${cues.length}`}
          </p>
        <p className="text-sm font-bold text-foreground/90">{currentCue}</p>
        <p className="text-xs text-muted-foreground">
          One cue at a time. Hold each for {CHECKPOINT_SECONDS} seconds and keep breathing.
        </p>
        {!finishedAll && (
          <div className="mt-2 rounded-lg border bg-emerald-500/5 px-3 py-2 text-left">
            <p className="text-[10px] font-bold uppercase tracking-wide text-emerald-700">Live coach tip</p>
            <p className="text-xs text-muted-foreground mt-0.5">
              {active === 0 && 'Are you sitting straight? Lift your chest a little and sit tall.'}
              {active === 1 && 'Shoulders creeping up? Roll them back and let them drop.'}
              {active === 2 && 'Is your chin up or down? Keep it level and relax your face.'}
              {active === 3 && 'Feet on the floor? Keep hands visible and stay relaxed.'}
              {active > 3 && 'Keep breathing. Small adjustments make a big difference.'}
            </p>
          </div>
        )}
        </div>
      </div>

      <ol className="rounded-xl border bg-muted/40 p-3 space-y-1.5">
        {cues.map((cue, index) => {
          const isDone = done.includes(index);
          const isCurrent = index === active && !finishedAll;
          return (
            <li
              key={cue}
              className={cn(
                'flex items-start gap-2 rounded-lg px-2 py-1.5 text-xs',
                isDone && 'bg-emerald-500/10 text-emerald-700',
                isCurrent && 'bg-background ring-1 ring-emerald-500/40'
              )}
            >
              <span
                className={cn(
                  'mt-0.5 flex h-5 w-5 shrink-0 items-center justify-center rounded-full text-[10px] font-bold',
                  isDone
                    ? 'bg-emerald-500 text-white'
                    : isCurrent
                      ? 'bg-emerald-500/15 text-emerald-700'
                      : 'bg-muted text-muted-foreground'
                )}
              >
                {isDone ? '✓' : index + 1}
              </span>
              <span className="leading-snug">{cue}</span>
            </li>
          );
        })}
      </ol>

      {!finishedAll ? (
        <div className="flex gap-2">
          <Button
            className="flex-1 bg-emerald-500 hover:bg-emerald-400 text-white font-bold"
            onClick={() => setHolding((h) => !h)}
          >
            {holding
              ? 'Pause checkpoint'
              : progress > 0
                ? `Resume checkpoint ${active + 1}`
                : `Start checkpoint ${active + 1}`}
          </Button>
          <Button
            variant="outline"
            disabled={done.length === 0}
            onClick={() => {
              setHolding(false);
              onFinish(score);
            }}
          >
            Finish ({score})
          </Button>
        </div>
      ) : (
        <Button
          className="w-full bg-emerald-500 hover:bg-emerald-400 text-white font-bold"
          onClick={() => onFinish(100)}
        >
          All {cues.length} checkpoints done — continue <ArrowRight className="h-4 w-4 ml-1.5" />
        </Button>
      )}
    </div>
  );
}

/* ------------------------------------------------------------------ */
/* 6. Filler hunt                                                      */
/* ------------------------------------------------------------------ */

function FillerHuntStage({ text, onFinish }: StageProps & { text: string }) {
  const words = useMemo(() => text.split(/\s+/).filter(Boolean), [text]);
  const fillerIndexes = useMemo(
    () =>
      new Set(
        words
          .map((word, index) => ({ word: word.replace(/[^a-z]/gi, '').toLowerCase(), index }))
          .filter(({ word }) => FILLER_WORDS.has(word))
          .map(({ index }) => index)
      ),
    [words]
  );
  const [tapped, setTapped] = useState<Record<number, boolean>>({});
  const [seconds, setSeconds] = useState(20);
  const [finished, setFinished] = useState(false);
  const finishedRef = useRef(false);

  const finish = useCallback(
    (extra: Record<number, boolean> = {}) => {
      if (finishedRef.current) return;
      finishedRef.current = true;
      const merged = { ...tapped, ...extra };
      const found = [...fillerIndexes].filter((i) => merged[i]).length;
      const wrong = Object.entries(merged).filter(
        ([index, hit]) => hit && !fillerIndexes.has(Number(index))
      ).length;
      setFinished(true);
      onFinish(computeFillerHuntScore(found, fillerIndexes.size, wrong));
    },
    [fillerIndexes, onFinish, tapped]
  );

  useEffect(() => {
    if (finished) return;
    const timer = window.setInterval(() => {
      setSeconds((value) => {
        if (value <= 1) {
          window.clearInterval(timer);
          finish();
          return 0;
        }
        return value - 1;
      });
    }, 1000);
    return () => window.clearInterval(timer);
  }, [finished, finish]);

  const tapWord = (index: number) => {
    if (finished) return;
    setTapped((prev) => ({ ...prev, [index]: true }));
  };

  return (
    <div className="space-y-4">
      <div className="flex items-center justify-between text-xs font-semibold text-muted-foreground">
        <span className="flex items-center gap-1"><Flame className="h-3.5 w-3.5 text-orange-500" /> Find every filler</span>
        <span className={seconds <= 5 ? 'text-rose-500 font-bold' : ''}>{seconds}s left</span>
      </div>
      <Progress value={(seconds / 20) * 100} className="h-2" />

      <div className="rounded-2xl border bg-card p-4 flex flex-wrap gap-1.5">
        {words.map((word, index) => {
          const isTapped = tapped[index];
          const isFiller = fillerIndexes.has(index);
          return (
            <button
              key={`${word}-${index}`}
              type="button"
              onClick={() => tapWord(index)}
              className={cn(
                'rounded-lg px-2 py-1 text-sm font-medium transition-all',
                isTapped
                  ? isFiller
                    ? 'bg-emerald-500 text-white'
                    : 'bg-rose-500 text-white'
                  : 'bg-muted hover:bg-emerald-500/20'
              )}
            >
              {word}
            </button>
          );
        })}
      </div>

      <p className="text-xs text-muted-foreground text-center">
        Tap <b>um</b>, <b>uh</b>, <b>like</b>, <b>you know</b>… then we will re-say it clean.
      </p>

      <Button className="w-full" onClick={() => finish()} disabled={finished}>
        {finished ? 'Scored' : 'I found them all'}
      </Button>
    </div>
  );
}

/* ------------------------------------------------------------------ */
/* 7. Say it three ways                                                */
/* ------------------------------------------------------------------ */

function SayThreeWaysStage({ emotions, onFinish }: StageProps & { emotions: string[] }) {
  const [done, setDone] = useState<string[]>([]);

  return (
    <div className="space-y-4">
      <div className="rounded-2xl bg-muted/60 border p-4 text-center">
        <p className="text-[11px] font-bold uppercase tracking-wide text-muted-foreground">The line</p>
        <p className="text-xl font-extrabold mt-1">“I’m fine, thanks for asking.”</p>
      </div>

      <div className="grid gap-2">
        {emotions.map((emotion) => {
          const isDone = done.includes(emotion);
          return (
            <button
              key={emotion}
              type="button"
              onClick={() => setDone((prev) => (prev.includes(emotion) ? prev : [...prev, emotion]))}
              className={cn(
                'rounded-xl border-2 p-3 text-left font-bold transition-all flex items-center justify-between',
                isDone ? 'bg-emerald-500/10 border-emerald-500/50 text-emerald-700' : 'bg-card border-border hover:border-emerald-400'
              )}
            >
              <span>Say it {emotion}</span>
              <span className={cn('text-xs', isDone ? 'text-emerald-600' : 'text-muted-foreground')}>
                {isDone ? '✓ said it' : 'tap when done'}
              </span>
            </button>
          );
        })}
      </div>

      <Button
        className="w-full bg-emerald-500 hover:bg-emerald-400 text-white font-bold"
        disabled={done.length < emotions.length}
        onClick={() => onFinish(100)}
      >
        {done.length < emotions.length ? `${done.length}/${emotions.length} versions done` : 'All three — continue'}
      </Button>
    </div>
  );
}

/* ------------------------------------------------------------------ */
/* 8. Pick the best line                                               */
/* ------------------------------------------------------------------ */

function PitchBuilderStage({ choices, onFinish }: StageProps & { choices: ChoiceItem[] }) {
  const [picked, setPicked] = useState<number | null>(null);
  const [revealed, setRevealed] = useState(false);
  const correctIndex = choices.findIndex((c) => c.correct);
  const isCorrect = picked === correctIndex;

  const choose = (index: number) => {
    if (picked !== null) return;
    setPicked(index);
    window.setTimeout(() => setRevealed(true), 250);
  };

  return (
    <div className="space-y-3">
      <div className="flex items-center justify-between text-xs font-semibold">
        <span className="rounded-full bg-violet-100 text-violet-700 px-2.5 py-1">MISSION: Pick the power line</span>
        <span className="text-muted-foreground">1 best answer</span>
      </div>
      <p className="text-sm text-muted-foreground text-center">Which line would actually work in real life? Choose the strongest one.</p>

      <div className="space-y-2.5">
        {choices.map((choice, index) => {
          const selected = picked === index;
          const showCorrect = picked !== null && index === correctIndex;
          const showWrong = selected && !isCorrect;
          return (
            <motion.button
              key={choice.text}
              type="button"
              disabled={picked !== null}
              onClick={() => choose(index)}
              whileTap={picked === null ? { scale: 0.98 } : undefined}
              className={cn(
                'w-full text-left rounded-xl border-2 p-3.5 text-sm font-medium transition-all relative overflow-hidden',
                selected && isCorrect && 'bg-emerald-500/10 border-emerald-500/60 shadow-sm',
                showWrong && 'bg-rose-500/10 border-rose-500/60',
                !selected && showCorrect && 'bg-emerald-500/10 border-emerald-500/60',
                picked === null && 'bg-card border-border hover:border-violet-400 hover:bg-violet-500/5'
              )}
            >
              <div className="flex items-start gap-2">
                <span className={cn('mt-0.5 inline-flex h-6 w-6 items-center justify-center rounded-full text-xs font-bold shrink-0',
                  selected && isCorrect ? 'bg-emerald-500 text-white' :
                  showWrong ? 'bg-rose-500 text-white' :
                  showCorrect ? 'bg-emerald-500 text-white' :
                  'bg-muted text-muted-foreground')}>
                  {selected && isCorrect ? '✓' : showWrong ? '✕' : showCorrect ? '✓' : String.fromCharCode(65 + index)}
                </span>
                <span>{choice.text}</span>
              </div>
            </motion.button>
          );
        })}
      </div>

      {picked !== null && (
        <motion.div initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }}
          className={cn('rounded-xl p-3 text-sm border text-center', isCorrect ? 'bg-emerald-500/10 border-emerald-500/40 text-emerald-700' : 'bg-amber-500/10 border-amber-500/40 text-amber-700')}>
          <p className="font-bold">{isCorrect ? 'Power move! +100 pts' : 'Good try — the best line is marked green.'}</p>
          <p className="text-xs mt-0.5">{isCorrect ? 'That one is clear, warm, and real. Use it.' : 'Warm and specific always beats generic or braggy.'}</p>
        </motion.div>
      )}

      <Button className="w-full font-bold" disabled={picked === null} onClick={() => onFinish(isCorrect ? 100 : 55)}>
        {isCorrect ? 'Lock it in' : 'Learn & continue'} <ArrowRight className="h-4 w-4 ml-1.5" />
      </Button>
    </div>
  );
}

/* ------------------------------------------------------------------ */
/* 9. Curveball roulette                                               */
/* ------------------------------------------------------------------ */

function CurveballStage({ topics, onFinish }: StageProps & { topics: string[] }) {
  const [spinning, setSpinning] = useState(false);
  const [topic, setTopic] = useState<string | null>(null);
  const [countdown, setCountdown] = useState<number | null>(null);
  const [ready, setReady] = useState(false);
  const timers = useRef<number[]>([]);

  useEffect(() => () => timers.current.forEach((t) => window.clearInterval(t)), []);

  const spin = () => {
    if (spinning || ready) return;
    setSpinning(true);
    const shuffleTimer = window.setInterval(() => {
      setTopic(topics[Math.floor(Math.random() * topics.length)]);
    }, 90);
    timers.current.push(shuffleTimer);

    window.setTimeout(() => {
      window.clearInterval(shuffleTimer);
      const chosen = topics[Math.floor(Math.random() * topics.length)];
      setTopic(chosen);
      setSpinning(false);
      setCountdown(5);
      const counter = window.setInterval(() => {
        setCountdown((value) => {
          if (value === null) return null;
          if (value <= 1) {
            window.clearInterval(counter);
            setReady(true);
            return 0;
          }
          return value - 1;
        });
      }, 1000);
      timers.current.push(counter);
    }, 1600);
  };

  return (
    <div className="space-y-4 text-center">
      <div className="rounded-2xl border-2 border-violet-400/40 bg-gradient-to-br from-violet-500/10 via-card to-fuchsia-500/10 p-6 min-h-[120px] flex flex-col items-center justify-center">
        <p className="text-[11px] font-bold uppercase tracking-wide text-violet-500">Your curveball</p>
        <motion.p
          key={topic ?? 'idle'}
          initial={{ opacity: 0, scale: 0.9 }}
          animate={{ opacity: 1, scale: 1 }}
          className={cn('text-lg font-extrabold mt-1', spinning && 'blur-[1px]')}
        >
          {topic ?? 'Spin to get a surprise topic'}
        </motion.p>
        {countdown !== null && countdown > 0 && (
          <p className="mt-2 text-3xl font-extrabold text-violet-600">{countdown}</p>
        )}
        {ready && <p className="mt-2 text-xs font-bold text-emerald-600">Time! Answer out loud now.</p>}
      </div>

      {!ready ? (
        <Button className="w-full bg-violet-500 hover:bg-violet-400 text-white font-bold" onClick={spin} disabled={spinning}>
          {spinning ? 'Spinning…' : countdown !== null ? 'Get ready…' : 'Spin the wheel'}
        </Button>
      ) : (
        <Button className="w-full" onClick={() => onFinish(90)}>
          I answered — continue <ArrowRight className="h-4 w-4 ml-1.5" />
        </Button>
      )}
    </div>
  );
}

/* ------------------------------------------------------------------ */
/* Router                                                              */
/* ------------------------------------------------------------------ */

export function MiniGameStage({ level, onFinish }: { level: PlayLevel; onFinish: (score: number) => void }) {
  const game = level.game;
  const showMic = game.needsMic || game.camera === 'live';

  const renderStage = () => {
    switch (game.kind) {
      case 'swipe_quiz':
      case 'listening_quiz':
        return <QuizStage items={game.quiz ?? []} onFinish={onFinish} />;
      case 'drag_order':
        return <OrderStage items={game.order ?? []} onFinish={onFinish} />;
      case 'karaoke':
        return <KaraokeStage phrases={game.phrases ?? []} onFinish={onFinish} />;
      case 'breathing':
        return <BreathingStage onFinish={onFinish} showCamera={game.camera === 'live'} challenges={game.challenges} />;
      case 'posture_hold':
        return <PostureHoldStage onFinish={onFinish} challenges={game.challenges ?? []} />;
      case 'filler_hunt':
        return <FillerHuntStage text={game.fillers ?? ''} onFinish={onFinish} />;
      case 'say_three_ways':
        return <SayThreeWaysStage emotions={game.emotions ?? []} onFinish={onFinish} />;
      case 'pitch_builder':
        return <PitchBuilderStage choices={game.choices ?? []} onFinish={onFinish} />;
      case 'curveball':
        return <CurveballStage topics={game.topics ?? []} onFinish={onFinish} />;
      case 'unsupported':
      default:
        return (
          <div className="space-y-4">
            <div className="rounded-xl border border-amber-200/70 bg-amber-50/60 dark:bg-amber-950/20 p-4 space-y-2">
              <p className="text-xs font-bold uppercase tracking-wide text-amber-700 dark:text-amber-300">
                Guided Practice Mode
              </p>
              <p className="text-sm font-semibold text-foreground">{level.title}</p>
              <p className="text-sm text-muted-foreground">{game.prompt || level.prompt}</p>
              <p className="text-xs text-muted-foreground">
                This interactive mechanic requires a newer app version. Review the prompt and complete a guided practice round when ready.
              </p>
            </div>
            <Button className="w-full font-bold" onClick={() => onFinish(100)}>
              I practiced this — continue <ArrowRight className="h-4 w-4 ml-1.5" />
            </Button>
          </div>
        );
    }
  };

  const chrome = (
    <>
      {showMic && (
        <div className="flex items-center gap-2 text-xs font-semibold text-muted-foreground">
          <Mic className="h-4 w-4" />
          <span>{game.camera === 'live' ? 'Live camera on' : 'Mic ready — record your answer'}</span>
        </div>
      )}
      {game.howToPlay && (
        <div className="rounded-xl border border-violet-200/60 bg-violet-50/50 dark:bg-violet-950/20 p-3 text-sm text-muted-foreground">
          <p className="text-[10px] font-bold uppercase tracking-wide text-violet-600 mb-1">How to play</p>
          <p>{game.howToPlay}</p>
        </div>
      )}
    </>
  );

  if (!showMic && !game.howToPlay) return renderStage();

  return <div className="space-y-3">{chrome}{renderStage()}</div>;
}
