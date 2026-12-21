import { useCallback, useEffect, useRef, useState } from 'react';
import { motion } from 'framer-motion';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { Button } from '@/components/ui/button';
import { Badge } from '@/components/ui/badge';
import { Progress } from '@/components/ui/progress';
import {
  ArrowRight,
  Camera,
  CameraOff,
  Download,
  Mic,
  MicOff,
  Play,
  RotateCcw,
  Shield,
  Sparkles,
  Square,
  Volume2,
  VolumeX,
} from 'lucide-react';
import { AnamAvatar } from '@/components/companion/AnamAvatar';
import { MiniGameStage } from '@/components/play/MiniGames';
import { LevelGuide } from '@/components/play/LevelGuide';
import {
  buildScoreBreakdown,
  computeStars,
  formatTaskDuration,
  getGameCameraLabel,
  getGameKindLabel,
  getLevelGuide,
  type PlayLevel,
  type ScoreBreakdown,
} from '@/data/playLevels';
import { usePlay } from '@/contexts/PlayContext';
import { useAuth } from '@/contexts/AuthContext';
import { api } from '@/lib/api';
import {
  computeRms,
  isVoiceActivity,
  resolveSpeakingSeconds,
  revokePreviousObjectUrl,
  takeFileName,
  type VoiceMeterState,
} from '@/lib/playScoring';
import { cn } from '@/lib/utils';

interface MiniGameModalProps {
  level: PlayLevel | null;
  open: boolean;
  onClose: () => void;
}

type Stage = 'intro' | 'game' | 'speak';
type RecPhase = 'idle' | 'requesting' | 'recording' | 'ready' | 'error';

const getBestVoice = () => {
  const voices = window.speechSynthesis?.getVoices() ?? [];
  return (
    voices.find((v) => /google us english/i.test(v.name)) ||
    voices.find((v) => /samantha/i.test(v.name)) ||
    voices.find((v) => /microsoft zira|microsoft aria|microsoft jenny/i.test(v.name)) ||
    voices.find((v) => v.lang === 'en-US') ||
    voices.find((v) => v.lang.startsWith('en'))
  );
};

export function MiniGameModal({ level, open, onClose }: MiniGameModalProps) {
  const { recordLevelResult, submitPlayScoreWithRetry } = usePlay();
  const { user } = useAuth();

  const [stage, setStage] = useState<Stage>('intro');
  const [mechanicScore, setMechanicScore] = useState<number | null>(null);
  const [isBotSpeaking, setIsBotSpeaking] = useState(false);
  const [replayToken, setReplayToken] = useState(0);
  const [anamStatus, setAnamStatus] = useState<'loading' | 'ready' | 'error'>('loading');
  const anamReady = anamStatus === 'ready';

  const [recPhase, setRecPhase] = useState<RecPhase>('idle');
  const [seconds, setSeconds] = useState(0);
  const [playbackUrl, setPlaybackUrl] = useState<string | null>(null);
  const [mediaError, setMediaError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [coveredChallenges, setCoveredChallenges] = useState<number[]>([]);
  const [voiceDetected, setVoiceDetected] = useState(false);
  const [voiceSeconds, setVoiceSeconds] = useState(0);
  const [voiceMeterState, setVoiceMeterState] = useState<VoiceMeterState>('idle');
  const [playbackMime, setPlaybackMime] = useState('');
  const [takeSource, setTakeSource] = useState<'none' | 'recording' | 'upload'>('none');

  const videoRef = useRef<HTMLVideoElement>(null);
  const streamRef = useRef<MediaStream | null>(null);
  const recorderRef = useRef<MediaRecorder | null>(null);
  const chunksRef = useRef<Blob[]>([]);
  const timerRef = useRef<number | null>(null);
  const startedAtRef = useRef(0);
  const finalSecondsRef = useRef(0);
  const voiceSecondsRef = useRef(0);
  const voiceMeterRanRef = useRef(false);
  const audioCtxRef = useRef<AudioContext | null>(null);
  const analyserRef = useRef<AnalyserNode | null>(null);
  const rafRef = useRef<number | null>(null);
  const mountedRef = useRef(true);
  const submittedRef = useRef(false);

  const game = level?.game;
  const wantsVideo = game?.camera === 'record';

  const stopTracks = useCallback(() => {
    streamRef.current?.getTracks().forEach((track) => track.stop());
    streamRef.current = null;
    if (videoRef.current) videoRef.current.srcObject = null;
  }, []);

  const clearTimer = useCallback(() => {
    if (timerRef.current !== null) {
      window.clearInterval(timerRef.current);
      timerRef.current = null;
    }
  }, []);

  const stopVoiceMeter = useCallback(() => {
    if (rafRef.current !== null) {
      cancelAnimationFrame(rafRef.current);
      rafRef.current = null;
    }
    if (audioCtxRef.current) {
      audioCtxRef.current.close().catch(() => {});
      audioCtxRef.current = null;
    }
    analyserRef.current = null;
  }, []);

  const cleanupMedia = useCallback(() => {
    clearTimer();
    stopVoiceMeter();
    try {
      if (recorderRef.current && recorderRef.current.state !== 'inactive') {
        recorderRef.current.stop();
      }
    } catch {
      /* already stopped */
    }
    recorderRef.current = null;
    stopTracks();
    if (typeof window !== 'undefined' && window.speechSynthesis) window.speechSynthesis.cancel();
  }, [clearTimer, stopTracks, stopVoiceMeter]);

  // Reset everything whenever a new level opens.
  useEffect(() => {
    if (!open) {
      cleanupMedia();
      return;
    }
    setStage('intro');
    setMechanicScore(null);
    setRecPhase('idle');
    setSeconds(0);
    setVoiceSeconds(0);
    voiceSecondsRef.current = 0;
    voiceMeterRanRef.current = false;
    setVoiceDetected(false);
    setVoiceMeterState('idle');
    setPlaybackMime('');
    setTakeSource('none');
    setMediaError(null);
    setSubmitting(false);
    setCoveredChallenges([]);
    submittedRef.current = false;
    setPlaybackUrl((prev) => {
      revokePreviousObjectUrl(prev);
      return null;
    });
  }, [open, level?.id, cleanupMedia]);

  useEffect(() => {
    mountedRef.current = true;
    return () => {
      mountedRef.current = false;
      cleanupMedia();
    };
  }, [cleanupMedia]);

  // Ananya speaks the intro task (browser TTS fallback only when Anam avatar is not active).
  useEffect(() => {
    if (!open || stage !== 'intro' || !level || typeof window === 'undefined' || !window.speechSynthesis) return;
    if (anamStatus !== 'error') {
      window.speechSynthesis.cancel();
      setIsBotSpeaking(false);
      return;
    }
    const guide = getLevelGuide(level);
    const plan = guide.steps.map((step, index) => `Step ${index + 1}: ${step}`).join(' ');
    const text = `${level.game.label}. ${guide.confidence}. Here is the plan. ${plan}`;
    const speak = () => {
      window.speechSynthesis.cancel();
      const utterance = new SpeechSynthesisUtterance(text);
      utterance.rate = 0.98;
      utterance.pitch = 1.12;
      utterance.volume = 1;
      const voice = getBestVoice();
      if (voice) utterance.voice = voice;
      utterance.onstart = () => setIsBotSpeaking(true);
      utterance.onend = () => setIsBotSpeaking(false);
      utterance.onerror = () => setIsBotSpeaking(false);
      window.speechSynthesis.speak(utterance);
    };
    if (window.speechSynthesis.getVoices().length === 0) {
      const handler = () => {
        speak();
        window.speechSynthesis.removeEventListener('voiceschanged', handler);
      };
      window.speechSynthesis.addEventListener('voiceschanged', handler);
      return () => window.speechSynthesis.removeEventListener('voiceschanged', handler);
    }
    speak();
    return () => {
      window.speechSynthesis.cancel();
      setIsBotSpeaking(false);
    };
  }, [open, stage, level?.id, replayToken, anamStatus]);

  // Ananya reads the speaking prompt when the record step opens (fallback only when Anam avatar is not active).
  useEffect(() => {
    if (!open || stage !== 'speak' || !game || typeof window === 'undefined' || !window.speechSynthesis) return;
    const text = game.prompt ?? level?.task.instruction ?? '';
    if (!text) return;
    if (anamStatus !== 'error') {
      window.speechSynthesis.cancel();
      setIsBotSpeaking(false);
      return;
    }
    window.speechSynthesis.cancel();
    const utterance = new SpeechSynthesisUtterance(text);
    utterance.rate = 0.98;
    utterance.pitch = 1.12;
    utterance.volume = 1;
    const voice = getBestVoice();
    if (voice) utterance.voice = voice;
    utterance.onstart = () => setIsBotSpeaking(true);
    utterance.onend = () => setIsBotSpeaking(false);
    utterance.onerror = () => setIsBotSpeaking(false);
    window.speechSynthesis.speak(utterance);
    return () => {
      window.speechSynthesis.cancel();
      setIsBotSpeaking(false);
    };
  }, [open, stage, game, level?.id, anamStatus]);

  const targetSeconds = Math.min(
    120,
    Math.max(8, game?.speakSeconds || level?.task.durationSec || 20)
  );
  const maxSeconds = targetSeconds + 5;

  const startVoiceMeter = (stream: MediaStream) => {
    const Ctx =
      window.AudioContext ||
      (window as typeof window & { webkitAudioContext?: typeof AudioContext }).webkitAudioContext;
    if (!Ctx) {
      voiceMeterRanRef.current = false;
      setVoiceMeterState('unavailable');
      return;
    }
    try {
      const ctx = new Ctx();
      // Browsers may create the context suspended until the click gesture is
      // processed; resume it so the analyser actually receives samples. If it
      // cannot resume we mark detection unavailable instead of guessing.
      if (ctx.state === 'suspended') {
        ctx.resume().catch(() => {
          voiceMeterRanRef.current = false;
          setVoiceMeterState('unavailable');
        });
      }
      const source = ctx.createMediaStreamSource(stream);
      const analyser = ctx.createAnalyser();
      analyser.fftSize = 512;
      source.connect(analyser);
      audioCtxRef.current = ctx;
      analyserRef.current = analyser;
      voiceMeterRanRef.current = true;
      setVoiceMeterState('active');
      const data = new Uint8Array(analyser.frequencyBinCount);
      let last = performance.now();
      const tick = () => {
        const a = analyserRef.current;
        if (!a) return;
        a.getByteTimeDomainData(data);
        const speaking = isVoiceActivity(computeRms(data));
        setVoiceDetected(speaking);
        const now = performance.now();
        const dt = (now - last) / 1000;
        last = now;
        if (speaking) {
          voiceSecondsRef.current = Math.min(maxSeconds, voiceSecondsRef.current + dt);
          // update UI at ~5Hz
          setVoiceSeconds((prev) => {
            const next = voiceSecondsRef.current;
            return Math.abs(next - prev) >= 0.2 ? next : prev;
          });
        }
        rafRef.current = requestAnimationFrame(tick);
      };
      rafRef.current = requestAnimationFrame(tick);
    } catch {
      voiceMeterRanRef.current = false;
      setVoiceMeterState('unavailable');
    }
  };

  const startRecording = async () => {
    if (!game) return;
    setMediaError(null);
    setRecPhase('requesting');
    try {
      const constraints: MediaStreamConstraints = wantsVideo
        ? { video: { facingMode: 'user' }, audio: true }
        : { audio: true };
      const stream = await navigator.mediaDevices.getUserMedia(constraints);
      streamRef.current = stream;
      if (wantsVideo && videoRef.current) {
        videoRef.current.srcObject = stream;
        await videoRef.current.play().catch(() => {});
      }

      const candidates = wantsVideo
        ? ['video/webm;codecs=vp9,opus', 'video/webm;codecs=vp8,opus', 'video/webm']
        : ['audio/webm;codecs=opus', 'audio/webm', 'audio/mp4'];
      const mimeType = candidates.find((type) => MediaRecorder.isTypeSupported(type));
      const recorder = new MediaRecorder(stream, mimeType ? { mimeType } : undefined);
      chunksRef.current = [];
      recorder.ondataavailable = (event) => {
        if (event.data.size > 0) chunksRef.current.push(event.data);
      };
      recorder.onstop = () => {
        const blob = new Blob(chunksRef.current, { type: recorder.mimeType || 'audio/webm' });
        const url = URL.createObjectURL(blob);
        finalSecondsRef.current = Math.max(0, Math.min(maxSeconds, (Date.now() - startedAtRef.current) / 1000));
        stopTracks();
        stopVoiceMeter();
        if (!mountedRef.current) {
          URL.revokeObjectURL(url);
          return;
        }
        setSeconds(finalSecondsRef.current);
        setVoiceSeconds(voiceSecondsRef.current);
        setPlaybackMime(recorder.mimeType || (wantsVideo ? 'video/webm' : 'audio/webm'));
        setTakeSource('recording');
        setPlaybackUrl((prev) => {
          revokePreviousObjectUrl(prev);
          return url;
        });
        setRecPhase('ready');
      };
      recorder.start(200);
      recorderRef.current = recorder;
      startedAtRef.current = Date.now();
      setSeconds(0);
      setVoiceSeconds(0);
      voiceSecondsRef.current = 0;
      voiceMeterRanRef.current = false;
      setVoiceDetected(false);
      setVoiceMeterState('idle');
      setPlaybackMime('');
      setRecPhase('recording');
      startVoiceMeter(stream);

      clearTimer();
      timerRef.current = window.setInterval(() => {
        const elapsed = (Date.now() - startedAtRef.current) / 1000;
        setSeconds(elapsed);
        if (elapsed >= maxSeconds) stopRecording();
      }, 100);
    } catch {
      stopTracks();
      setRecPhase('error');
      setMediaError(
        wantsVideo
          ? 'Camera or microphone is blocked. You can still finish with your warm-up score.'
          : 'Microphone is blocked. You can still finish with your warm-up score.'
      );
    }
  };

  const stopRecording = () => {
    clearTimer();
    try {
      if (recorderRef.current && recorderRef.current.state !== 'inactive') {
        recorderRef.current.stop();
      }
    } catch {
      /* ignore */
    }
  };

  const handleUploadedTake = (file: File) => {
    setMediaError(null);
    const url = URL.createObjectURL(file);
    setPlaybackUrl((prev) => {
      revokePreviousObjectUrl(prev);
      return url;
    });
    setPlaybackMime(file.type || (wantsVideo ? 'video/webm' : 'audio/webm'));
    setTakeSource('upload');
    setRecPhase('ready');
    // Read the real length so uploaded takes score honestly.
    const probe = document.createElement(wantsVideo ? 'video' : 'audio');
    probe.preload = 'metadata';
    probe.onloadedmetadata = () => {
      const duration = Number.isFinite(probe.duration) ? probe.duration : targetSeconds;
      finalSecondsRef.current = Math.min(maxSeconds, duration || targetSeconds);
      setSeconds(finalSecondsRef.current);
    };
    probe.src = url;
  };

  const calculateBreakdown = (opts?: { skipSpeaking?: boolean }): ScoreBreakdown => {
    if (!level) {
      return { total: 0, parts: [] };
    }
    const rawSeconds = finalSecondsRef.current || seconds;
    // Only seconds with detected voice count. If detection never started, this
    // is 0 rather than a silent-duration fallback (see resolveSpeakingSeconds).
    const speakingSeconds = resolveSpeakingSeconds({
      needsMic: !!game?.needsMic,
      meterState: voiceMeterState,
      detectedSeconds: voiceSecondsRef.current,
      capturedSeconds: rawSeconds,
    });
    return buildScoreBreakdown({
      level,
      warmup: mechanicScore ?? 0,
      seconds: opts?.skipSpeaking ? 0 : speakingSeconds,
      covered: opts?.skipSpeaking ? 0 : coveredChallenges.length,
    });
  };

  const submitScore = async (score: number, breakdown?: ScoreBreakdown) => {
    if (!level || submitting || submittedRef.current) return;
    submittedRef.current = true;
    setSubmitting(true);
    const safeScore = Math.max(0, Math.min(100, Math.round(score)));
    const stars = computeStars(safeScore, level);
    const sessionId = `minigame-${level.id}-${Date.now()}`;

    try {
      if (user?.id) {
        const displayName =
          (user.user_metadata?.full_name as string | undefined)?.trim() ||
          (user.user_metadata?.name as string | undefined)?.trim() ||
          user.email?.split('@')[0];
        await submitPlayScoreWithRetry({
          userId: user.id,
          levelId: level.id,
          score: safeScore,
          stars,
          xp: level.xpReward,
          sessionId,
          displayName,
        });
      }
    } finally {
      recordLevelResult(
        level.id,
        safeScore,
        sessionId,
        breakdown
      );
      cleanupMedia();
      setSubmitting(false);
      onClose();
    }
  };

  const handleGameFinish = (score: number) => {
    if (!level || !game) return;
    const needsCapture = game.needsMic || game.camera === 'record';
    if (!needsCapture) {
      const accuracy = buildScoreBreakdown({ level, warmup: score, seconds: 0, covered: 0 });
      submitScore(accuracy.total, accuracy);
      return;
    }
    setMechanicScore(score);
    setStage('speak');
  };

  const downloadTake = () => {
    if (!playbackUrl || !level) return;
    const link = document.createElement('a');
    link.href = playbackUrl;
    link.download = takeFileName(level.level, playbackMime);
    document.body.appendChild(link);
    link.click();
    link.remove();
  };

  if (!level || !game) {
    return (
      <Dialog open={open} onOpenChange={(o) => { if (!o) onClose(); }}>
        <DialogContent className="sm:max-w-md" />
      </Dialog>
    );
  }

  const guide = getLevelGuide(level);
  const breakdown = calculateBreakdown();
  const liveScore = breakdown.total;
  const hasSpeakRound = !!game?.needsMic || game?.camera === 'record';
  const stepNumber = stage === 'intro' ? 1 : stage === 'game' ? 2 : 3;
  const stepLabel =
    stage === 'intro'
      ? 'Your plan'
      : stage === 'game'
        ? 'Warm-up game'
        : game?.needsMic
          ? 'Speak & score'
          : 'Record & score';

  const anamSpeech =
    stage === 'intro'
      ? `Level ${level.level}. ${level.title}. ${guide.confidence}. ${guide.steps.map((step, index) => `Step ${index + 1}: ${step}`).join(' ')} ${level.task.instruction}`
      : stage === 'game'
        ? `Now play ${game.label}. ${game.summary}`
        : game.prompt ?? level.task.instruction ?? '';

  return (
    <Dialog
      open={open}
      onOpenChange={(o) => {
        if (!o) {
          cleanupMedia();
          onClose();
        }
      }}
    >
      <DialogContent className="sm:max-w-lg max-h-[92vh] overflow-y-auto">
        <DialogHeader className="text-center sm:text-center">
          <div className="mx-auto flex items-center justify-center gap-3">
            <AnamAvatar
              isSpeaking={isBotSpeaking}
              taskMode
              live
              size={64}
              speakText={anamSpeech}
              speakToken={`${stage}:${replayToken}`}
              onStatusChange={setAnamStatus}
            />
            <div className="text-left">
              <DialogTitle className="text-lg leading-tight">
                {stage === 'intro' ? `Level ${level.level}: ${level.title}` : game.label}
              </DialogTitle>
              <DialogDescription className="text-left">
                {stage === 'intro'
                  ? guide.confidence
                  : stage === 'game'
                    ? game.summary
                    : 'Now say it out loud — the words and checklist stay on screen.'}
              </DialogDescription>
            </div>
          </div>
        </DialogHeader>

        {/* Step tracker — always show where the player is. */}
        <div className="flex items-center gap-2">
          {[1, 2, 3].map((n) => (
            <div key={n} className="flex flex-1 items-center gap-1.5">
              <span
                className={cn(
                  'flex h-5 w-5 shrink-0 items-center justify-center rounded-full text-[10px] font-bold',
                  n < stepNumber
                    ? 'bg-emerald-500 text-white'
                    : n === stepNumber
                      ? 'bg-emerald-500/15 text-emerald-700 ring-2 ring-emerald-500/40'
                      : 'bg-muted text-muted-foreground'
                )}
              >
                {n < stepNumber ? '✓' : n}
              </span>
              <span
                className={cn(
                  'text-[10px] font-semibold leading-tight',
                  n === stepNumber ? 'text-foreground' : 'text-muted-foreground'
                )}
              >
                {n === 1 ? 'Plan' : n === 2 ? 'Warm-up' : hasSpeakRound ? 'Speak' : 'Score'}
              </span>
              {n < 3 && <span className="h-px flex-1 bg-border" />}
            </div>
          ))}
        </div>
        <p className="text-center text-[10px] font-bold uppercase tracking-wide text-emerald-700">
          Step {stepNumber} of 3 · {stepLabel}
        </p>

        {/* ---------------- INTRO ---------------- */}
        {stage === 'intro' && (
          <div className="space-y-4">
            <div className="rounded-2xl border-2 border-emerald-500/30 bg-emerald-500/5 p-4 text-center">
              <div className="flex items-center justify-center gap-2 text-xs font-bold uppercase tracking-wide text-emerald-600">
                <Sparkles className="h-3.5 w-3.5" />
                {game.label}
              </div>
              <p className="mt-2 text-sm text-foreground/90 leading-relaxed">“{level.task.instruction}”</p>
              <div className="mt-3 flex flex-wrap gap-1.5 justify-center">
                <Badge variant="outline">{getGameKindLabel(game.kind)}</Badge>
                <Badge variant="outline">{getGameCameraLabel(game)}</Badge>
                {game.challenges && game.challenges.length > 0 && (
                  <Badge variant="outline">{game.challenges.length} challenges</Badge>
                )}
                {game.needsMic && <Badge variant="outline">~{formatTaskDuration(targetSeconds)} speaking</Badge>}
              </div>
            </div>

            <LevelGuide level={level} />

            <p className="flex items-center justify-center gap-1.5 text-xs font-semibold text-emerald-600">
              <Shield className="h-3.5 w-3.5" />
              {game.camera === 'record'
                ? 'Recorded in your browser. Nothing is uploaded.'
                : game.camera === 'live'
                ? 'Camera stays live for the game and is never recorded.'
                : 'Mic only — no camera needed.'}
            </p>

            <div className="flex flex-col gap-2">
              <Button
                className="w-full bg-emerald-500 hover:bg-emerald-400 text-white font-bold"
                onClick={() => {
                  window.speechSynthesis?.cancel();
                  setIsBotSpeaking(false);
                  setStage('game');
                }}
              >
                <Play className="h-4 w-4 mr-2" /> Play: {game.label}
              </Button>
              <Button
                variant="ghost"
                size="sm"
                onClick={() => setReplayToken((n) => n + 1)}
                className="text-xs"
              >
                {isBotSpeaking ? <Volume2 className="h-3.5 w-3.5 mr-1.5" /> : <VolumeX className="h-3.5 w-3.5 mr-1.5" />}
                {anamReady ? 'Ananya is live — replay' : isBotSpeaking ? 'Ananya is speaking…' : 'Hear Ananya again'}
              </Button>
            </div>
          </div>
        )}

        {/* ---------------- GAME ---------------- */}
        {stage === 'game' && (
          <div className="space-y-4">
            <div className="rounded-2xl border border-emerald-500/25 bg-emerald-500/5 p-3">
              <p className="text-[10px] font-bold uppercase tracking-wide text-emerald-700">Ananya's warm-up</p>
              <p className="mt-0.5 text-sm text-foreground/90 leading-relaxed">{game.summary}</p>
              <p className="mt-1 text-xs font-semibold text-emerald-700">
                Your job: {stage === 'game' ? guide.steps[0] : ''}
              </p>
            </div>
            <MiniGameStage level={level} onFinish={handleGameFinish} />
          </div>
        )}

        {/* ---------------- SPEAK ---------------- */}
        {stage === 'speak' && (
          <div className="space-y-4">
            <div className="rounded-2xl border-2 border-emerald-500/30 bg-emerald-500/5 p-4 text-center">
              <p className="text-sm font-bold text-foreground/90">Your turn, out loud</p>
              <p className="mt-1 text-sm text-muted-foreground">{game.prompt ?? level.task.instruction}</p>
              <p className="mt-2 text-xs font-semibold text-emerald-700">
                {game.needsMic
                  ? `Speak for up to ${formatTaskDuration(targetSeconds)}. Speaking points count only when your voice is detected — stay quiet and you won't get them.`
                  : `Record for up to ${formatTaskDuration(targetSeconds)}. Your take is saved for you to review.`}
              </p>
            </div>

            <div className="rounded-2xl border border-amber-500/30 bg-amber-500/5 p-3">
              <p className="text-[10px] font-bold uppercase tracking-wide text-amber-700">Example — say it like this</p>
              <p className="mt-1 text-sm italic leading-relaxed text-foreground/80">{guide.example}</p>
            </div>

            {game.challenges && game.challenges.length > 0 && (
              <div className="rounded-2xl border bg-card p-3">
                <div className="flex items-center justify-between gap-2">
                  <p className="text-[11px] font-bold uppercase tracking-wide text-muted-foreground">
                    Sub-missions — do each one, then tick it
                  </p>
                  <span className="text-[11px] font-bold text-emerald-600">
                    {coveredChallenges.length}/{game.challenges.length} · {Math.round((coveredChallenges.length / game.challenges.length) * 20)}/20 pts
                  </span>
                </div>
                <ul className="mt-2 space-y-1">
                  {game.challenges.map((challenge, index) => {
                    const done = coveredChallenges.includes(index);
                    return (
                      <li key={challenge}>
                        <button
                          type="button"
                          onClick={() =>
                            setCoveredChallenges((prev) =>
                              prev.includes(index) ? prev.filter((n) => n !== index) : [...prev, index]
                            )
                          }
                          className={cn(
                            'flex w-full items-start gap-2 rounded-lg px-2 py-1.5 text-left text-sm transition',
                            done ? 'bg-emerald-500/10 text-emerald-700' : 'hover:bg-muted'
                          )}
                        >
                          <span
                            className={cn(
                              'mt-0.5 flex h-5 w-5 shrink-0 items-center justify-center rounded-full text-[10px] font-bold',
                              done ? 'bg-emerald-500 text-white' : 'bg-muted text-muted-foreground'
                            )}
                          >
                            {done ? '✓' : index + 1}
                          </span>
                          <span className={cn('leading-snug', done && 'line-through decoration-emerald-500/40')}>
                            {challenge}
                          </span>
                        </button>
                      </li>
                    );
                  })}
                </ul>
                <p className="mt-2 text-[10px] text-muted-foreground">
                  Each sub-mission you complete adds to your score. Do it for real — that's how confidence builds.
                </p>
              </div>
            )}

            {/* Words stay visible while the user records, so nothing has to be memorised. */}
            {game.phrases && game.phrases.length > 0 && (
              <div className="rounded-2xl border bg-card p-3">
                <p className="text-[11px] font-bold uppercase tracking-wide text-muted-foreground">
                  Read from here — this stays on screen while you record
                </p>
                <ol className="mt-1.5 max-h-[170px] overflow-y-auto space-y-1.5 text-sm">
                  {game.phrases.map((line, index) => (
                    <li key={line} className="flex gap-2">
                      <span className="font-bold text-emerald-600 shrink-0">{index + 1}</span>
                      <span className="leading-snug">{line}</span>
                    </li>
                  ))}
                </ol>
              </div>
            )}

            {game.order && game.order.length > 0 && (
              <div className="flex flex-wrap gap-1.5 justify-center">
                {game.order.map((step, index) => (
                  <Badge variant="outline" key={step.id}>
                    {index + 1}. {step.label}
                  </Badge>
                ))}
              </div>
            )}

            {wantsVideo && (
              <div className="relative rounded-2xl overflow-hidden border bg-slate-900 aspect-video">
                <video ref={videoRef} muted playsInline className="w-full h-full object-cover scale-x-[-1]" />
                {recPhase !== 'recording' && (
                  <div className="absolute inset-0 flex flex-col items-center justify-center text-slate-300 bg-slate-900/60">
                    <Camera className="h-7 w-7 mb-1" />
                    <p className="text-xs font-semibold">Camera preview appears when you record</p>
                  </div>
                )}
              </div>
            )}

            {recPhase === 'recording' ? (
              <div className="space-y-3">
                <div className="flex items-center justify-between text-sm font-bold">
                  <span className="flex items-center gap-1.5 text-rose-500">
                    <span className="w-2.5 h-2.5 rounded-full bg-rose-500 animate-pulse" /> Recording
                  </span>
                  <span>{seconds.toFixed(1)}s / {targetSeconds}s</span>
                </div>
                {game.needsMic ? (
                  voiceMeterState === 'unavailable' ? (
                    <div className="flex items-center gap-1.5 rounded-lg bg-amber-500/10 px-3 py-2 text-xs font-semibold text-amber-700">
                      <MicOff className="h-3.5 w-3.5" />
                      Voice detection unavailable here — speaking-time points stay off for this take.
                    </div>
                  ) : (
                    <div className={cn('flex items-center justify-between rounded-lg px-3 py-2 text-xs font-semibold', voiceDetected ? 'bg-emerald-500/10 text-emerald-700' : 'bg-amber-500/10 text-amber-700')}>
                      <span className="flex items-center gap-1.5">
                        <Mic className={cn('h-3.5 w-3.5', voiceDetected ? 'text-emerald-600' : 'text-amber-600')} />
                        {voiceDetected ? 'Voice detected — keep going!' : "I can't hear you — speak louder"}
                      </span>
                      <span>Speaking: {Math.floor(voiceSeconds)}s</span>
                    </div>
                  )
                ) : (
                  <div className="flex items-center justify-between rounded-lg px-3 py-2 text-xs font-semibold bg-violet-500/10 text-violet-700">
                    <span className="flex items-center gap-1.5">
                      <Camera className="h-3.5 w-3.5 text-violet-600" />
                      Recording your take — keep going!
                    </span>
                    <span>{Math.floor(seconds)}s</span>
                  </div>
                )}
                <Progress value={Math.min(100, (seconds / targetSeconds) * 100)} className="h-2" />
                <div className="flex items-end justify-center gap-1 h-10">
                  {Array.from({ length: 16 }).map((_, i) => (
                    <motion.span
                      key={i}
                      className="w-1.5 rounded-full bg-emerald-500"
                      animate={{ height: [6, 8 + ((i * 7) % 26), 6] }}
                      transition={{ duration: 0.5 + (i % 5) * 0.08, repeat: Infinity, ease: 'easeInOut', delay: i * 0.03 }}
                    />
                  ))}
                </div>
                <Button
                  variant="outline"
                  className="w-full border-rose-300 text-rose-600 font-bold"
                  onClick={stopRecording}
                >
                  <Square className="h-4 w-4 mr-2" /> Stop & keep this take
                </Button>
              </div>
            ) : recPhase === 'ready' && playbackUrl ? (
              <div className="space-y-3">
                <div className="rounded-xl border bg-card p-3">
                  {wantsVideo ? (
                    <video src={playbackUrl} controls playsInline className="w-full rounded-lg" />
                  ) : (
                    <audio src={playbackUrl} controls className="w-full" />
                  )}
                </div>
                <div className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-violet-200 bg-violet-50/60 p-2.5 text-[11px] text-violet-800">
                  <span className="flex items-center gap-1.5">
                    <Shield className="h-3.5 w-3.5 shrink-0 text-violet-600" />
                    Your take stays in this browser tab only. Download it to keep it — otherwise it is discarded when you finish.
                  </span>
                  <Button variant="outline" size="sm" className="h-7 border-violet-300 text-violet-700" onClick={downloadTake}>
                    <Download className="h-3.5 w-3.5 mr-1" /> Download take
                  </Button>
                </div>
                <div className="rounded-2xl border bg-muted/40 p-3">
                  <div className="flex items-center justify-between">
                    <p className="text-[10px] font-bold uppercase tracking-wide text-muted-foreground">
                      How this score was built
                    </p>
                    <span className="text-lg font-extrabold text-emerald-600">{liveScore}/100</span>
                  </div>
                  {game.needsMic &&
                    (voiceMeterState === 'active' && takeSource !== 'upload' ? (
                      <p className={cn('mt-1 text-[10px] font-semibold', voiceSecondsRef.current >= 3 ? 'text-emerald-600' : 'text-amber-600')}>
                        Voice detected: {Math.floor(voiceSecondsRef.current)}s of speaking (only this counts toward speaking points).
                      </p>
                    ) : (
                      <p className="mt-1 text-[10px] font-semibold text-amber-600">
                        {takeSource === 'upload'
                          ? 'Uploaded takes have no live voice detection, so speaking-time points stay at 0. Warm-up and checklist still count.'
                          : 'Voice detection was unavailable, so speaking-time points stay at 0. Warm-up and checklist still count.'}
                      </p>
                    ))}
                  <ul className="mt-1.5 space-y-1">
                    {breakdown.parts.map((part) => (
                      <li key={part.label} className="flex items-start justify-between gap-3 text-xs">
                        <span>
                          <span className="font-semibold text-foreground/90">{part.label}</span>
                          <span className="block text-[10px] text-muted-foreground">{part.detail}</span>
                        </span>
                        <span className="shrink-0 font-bold tabular-nums">
                          {part.points}/{part.max}
                        </span>
                      </li>
                    ))}
                  </ul>
                </div>
                <div className="flex gap-2">
                  <Button
                    variant="outline"
                    className="flex-1"
                    onClick={() => {
                      revokePreviousObjectUrl(playbackUrl);
                      setPlaybackUrl(null);
                      setRecPhase('idle');
                      setSeconds(0);
                      setVoiceSeconds(0);
                      voiceSecondsRef.current = 0;
                      voiceMeterRanRef.current = false;
                      setVoiceMeterState('idle');
                      setPlaybackMime('');
                      setTakeSource('none');
                      setVoiceDetected(false);
                    }}
                  >
                    <RotateCcw className="h-4 w-4 mr-1.5" /> Redo
                  </Button>
                  <Button
                    className="flex-1 bg-emerald-500 hover:bg-emerald-400 text-white font-bold"
                    disabled={submitting}
                    onClick={() => submitScore(liveScore, breakdown)}
                  >
                    <Sparkles className="h-4 w-4 mr-1.5" /> Use this take
                  </Button>
                </div>
                <p className="text-center text-xs text-muted-foreground">
                  Pass is {level.unlockAfterScore}+ - do the sub-missions and {game.needsMic ? 'speak clearly' : 'record your take'} to raise your score.
                </p>
              </div>
            ) : (
              <div className="space-y-3">
                <div className="rounded-xl border bg-muted/40 p-2.5 text-left">
                  <div className="flex items-center justify-between text-xs font-bold">
                    <span className="text-muted-foreground">Score so far</span>
                    <span className="text-emerald-600">{liveScore}/100</span>
                  </div>
                  <div className="mt-1 flex flex-wrap gap-x-3 gap-y-0.5 text-[10px] text-muted-foreground">
                    {breakdown.parts.map((part) => (
                      <span key={part.label}>
                        {part.label}: <b className="text-foreground/80">{part.points}/{part.max}</b>
                      </span>
                    ))}
                  </div>
                  <p className="mt-1 text-[10px] text-muted-foreground">
                    {game.needsMic
                      ? `Speak clearly for up to ${formatTaskDuration(targetSeconds)}. Only time when your voice is detected counts.`
                      : `Record for up to ${formatTaskDuration(targetSeconds)} to earn the full time points.`}
                  </p>
                  {game.needsMic && (
                    <p className="mt-1 text-[10px] text-muted-foreground">
                      If this browser blocks audio analysis, speaking-time points stay at 0 instead of guessing from silence.
                    </p>
                  )}
                </div>

                {mediaError && (
                  <div className="rounded-xl border border-amber-500/40 bg-amber-500/10 p-3 text-xs text-amber-700">
                    {mediaError}
                  </div>
                )}
                <Button
                  className={cn(
                    'w-full h-14 font-bold text-white',
                    wantsVideo ? 'bg-violet-500 hover:bg-violet-400' : 'bg-emerald-500 hover:bg-emerald-400'
                  )}
                  onClick={startRecording}
                  disabled={recPhase === 'requesting' || submitting}
                >
                  {recPhase === 'requesting' ? (
                    <>Waiting for permission…</>
                  ) : wantsVideo ? (
                    <><Camera className="h-5 w-5 mr-2" /> Start camera take</>
                  ) : (
                    <><Mic className="h-5 w-5 mr-2" /> Start mic take</>
                  )}
                </Button>
                <div className="flex items-center justify-center gap-3 text-[11px] text-muted-foreground">
                  <label className="cursor-pointer underline underline-offset-2 hover:text-foreground">
                    Upload a take instead
                    <input
                      type="file"
                      accept={wantsVideo ? 'video/*' : 'audio/*,video/*'}
                      className="hidden"
                      onChange={(event) => {
                        const file = event.target.files?.[0];
                        if (file) handleUploadedTake(file);
                        event.currentTarget.value = '';
                      }}
                    />
                  </label>
                  <span>·</span>
                  <button
                    type="button"
                    className="underline underline-offset-2 hover:text-foreground"
                    disabled={submitting}
                    onClick={() => {
                      const skip = calculateBreakdown({ skipSpeaking: true });
                      submitScore(skip.total, skip);
                    }}
                    title="Keeps only your warm-up points — speak to earn the rest."
                  >
                    Skip (warm-up only)
                  </button>
                </div>
                <p className="flex items-center justify-center gap-1 text-[10px] text-muted-foreground">
                  <Shield className="h-3 w-3 text-emerald-500" /> Everything stays in your browser
                </p>
              </div>
            )}

            <Button
              variant="ghost"
              size="sm"
              className="w-full text-xs"
              onClick={() => {
                cleanupMedia();
                revokePreviousObjectUrl(playbackUrl);
                setPlaybackUrl(null);
                setRecPhase('idle');
                setTakeSource('none');
                setVoiceMeterState('idle');
                setStage('game');
              }}
            >
              Back to the warm-up
            </Button>
          </div>
        )}

        <p className="text-center text-[10px] text-muted-foreground flex items-center justify-center gap-1">
          {wantsVideo ? <Camera className="h-3 w-3" /> : <MicOff className="h-3 w-3" />}
          {getGameCameraLabel(game)} · instant practice score
        </p>
      </DialogContent>
    </Dialog>
  );
}
