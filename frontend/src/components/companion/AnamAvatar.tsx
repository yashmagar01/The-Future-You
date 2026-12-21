import { useCallback, useEffect, useRef, useState } from 'react';

import { RotateCcw } from 'lucide-react';
import { cn } from '@/lib/utils';
import {
  acquireAnamSession,
  anamTalk,
  attachAnamVideo,
  isAnamLive,
  onAnamReattach,
  onAnamSpeaking,
  releaseAnamSession,
  resetAnamSession,
  stopLocalVoice,
} from '@/lib/anamSession';

interface AnamAvatarProps {
  className?: string;
  /** Visual speaking hint for fallback mode. */
  isSpeaking?: boolean;
  /** Used for subtle styling differences in task mode. */
  taskMode?: boolean;
  /** Compact avatar size for message rows. */
  size?: number;
  /** Show the larger contained character card. */
  variant?: 'compact' | 'panel' | 'character';
  /** Start a real Anam session even in compact mode (Play modals). */
  live?: boolean;
  /** Exact text Ananya should speak with her synced Anam voice. */
  speakText?: string;
  /** Change this to replay the same text. */
  speakToken?: string | number;
  /** Reports whether the real Anam session is active or fallback was used. */
  onStatusChange?: (status: 'loading' | 'ready' | 'error') => void;
}

type Mode = 'idle' | 'loading' | 'ready' | 'error';

/** Expected quota/lease failures silently use the local voice — no scary message. */
function isQuietFallbackError(err: unknown): boolean {
  const message = err instanceof Error ? err.message : String(err);
  return /another tab|concurrency limit|quota|upgrade your plan|session token|temporarily unavailable/i.test(
    message,
  );
}

/**
 * Ananya - real Anam avatar (synced voice/expression) with a local-voice
 * fallback that keeps the same character on screen when the Anam plan limit
 * is reached. One Anam session is shared across every avatar in the tab.
 */
export function AnamAvatar({
  className,
  isSpeaking = false,
  taskMode = false,
  size = 72,
  variant = 'compact',
  live = false,
  speakText = '',
  speakToken = 0,
  onStatusChange,
}: AnamAvatarProps) {
  const shouldBeLive = variant === 'panel' || variant === 'character' || live;
  const [status, setStatus] = useState<'loading' | 'ready' | 'error'>(shouldBeLive ? 'loading' : 'ready');
  const [audioBlocked, setAudioBlocked] = useState(false);
  const [liveSpeaking, setLiveSpeaking] = useState(false);
  const [localSpeaking, setLocalSpeaking] = useState(false);
  const [localPulse, setLocalPulse] = useState(false);
  const [retryToken, setRetryToken] = useState(0);

  const videoIdRef = useRef(`anam-ananya-${Math.random().toString(36).slice(2)}`);
  const speakTextRef = useRef(speakText);
  const speakTokenRef = useRef(speakToken);
  const lastSpokenRef = useRef<string | null>(null);
  const speakingRef = useRef(false);
  const speechTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const modeRef = useRef<Mode>(shouldBeLive ? 'loading' : 'idle');
  const mountedRef = useRef(true);

  useEffect(() => {
    mountedRef.current = true;
    return () => {
      mountedRef.current = false;
      if (speechTimerRef.current) clearTimeout(speechTimerRef.current);
      if (shouldBeLive) stopLocalVoice();
    };
  }, [shouldBeLive]);

  useEffect(() => {
    speakTextRef.current = speakText;
  }, [speakText]);

  useEffect(() => {
    speakTokenRef.current = speakToken;
  }, [speakToken]);

  useEffect(() => {
    onStatusChange?.(status);
  }, [status, onStatusChange]);

  // Local browser voice is ONLY used when no Anam session exists at all —
  // never while Anam is speaking. Prefer a female English voice so the
  // fallback does not sound like a different, masculine character.
  const speakFallback = useCallback(async (text: string) => {
    if (typeof window === 'undefined' || !window.speechSynthesis) return;
    // Global guard: once any real Anam session exists, browser TTS stays off
    // so its masculine fallback voice can never overlap Ananya's synced voice.
    if (isAnamLive()) return;
    const clean = text.trim();
    if (!clean) return;

    stopLocalVoice();
    let voices = window.speechSynthesis.getVoices();
    if (voices.length === 0) {
      await new Promise<void>((resolve) => {
        let done = false;
        const finish = () => {
          if (done) return;
          done = true;
          window.speechSynthesis.removeEventListener('voiceschanged', finish);
          resolve();
        };
        window.speechSynthesis.addEventListener('voiceschanged', finish);
        setTimeout(finish, 800);
      });
      voices = window.speechSynthesis.getVoices();
    }

    const utterance = new SpeechSynthesisUtterance(clean);
    const femaleVoice = voices.find(
      (v) => /^en/i.test(v.lang) && /zira|samantha|female|karen|moira|tessa|fiona|serena|allison|susan|linda|victoria|aria|jenny/i.test(v.name),
    );
    const englishVoice = voices.find((v) => /^en/i.test(v.lang));
    const chosen = femaleVoice || englishVoice;
    if (chosen) utterance.voice = chosen;
    utterance.rate = 0.98;
    utterance.pitch = femaleVoice ? 1.05 : 1.15;
    utterance.onstart = () => {
      if (mountedRef.current) setLocalSpeaking(true);
    };
    // Word boundaries drive a small waveform so the guide still looks active.
    utterance.onboundary = () => {
      if (mountedRef.current) setLocalPulse((pulse) => !pulse);
    };
    const finish = () => {
      if (!mountedRef.current) return;
      setLocalSpeaking(false);
      setLocalPulse(false);
    };
    utterance.onend = finish;
    utterance.onerror = finish;
    window.speechSynthesis.speak(utterance);
  }, []);

  const speak = useCallback(
    async (text: string) => {
      if (modeRef.current === 'idle' || speakingRef.current) return;
      const clean = text.trim();
      if (!clean) return;
      const key = String(speakTokenRef.current);
      if (lastSpokenRef.current === key) return;

      speakingRef.current = true;
      lastSpokenRef.current = key;
      try {
        if (modeRef.current === 'ready') {
          // talk() only QUEUES the utterance — it resolves before Ananya has
          // finished speaking. Keep the speaking cue alive until Anam's
          // endOfSpeech event arrives (with a safety timeout), otherwise the
          // lipsync animation dies instantly and she looks lifeless.
          setLiveSpeaking(true);
          if (speechTimerRef.current) clearTimeout(speechTimerRef.current);
          speechTimerRef.current = setTimeout(() => {
            if (mountedRef.current) setLiveSpeaking(false);
          }, 15_000);
          await anamTalk(clean);
        } else {
          await speakFallback(clean);
        }
      } catch (err) {
        if (!isQuietFallbackError(err)) console.error('Ananya live voice failed:', err);
        if (modeRef.current === 'ready') {
          // talk() can fail after Anam has already started audio. Tear the
          // stream down immediately so no second voice can play over it.
          resetAnamSession();
          modeRef.current = 'error';
          if (mountedRef.current) setStatus('error');
          // Do NOT fall back to browser TTS here. Anam audio may already be
          // playing; starting TTS would put two voices on top of each other.
        }
      } finally {
        speakingRef.current = false;
      }
    },
    [speakFallback],
  );

  // Subscribe to the single shared Anam session's speech events. Anam's
  // endOfSpeech event — not talk() resolving — is what ends the speaking cue.
  useEffect(() => {
    if (!shouldBeLive) return;
    return onAnamSpeaking((speaking: boolean) => {
      if (!speaking && speechTimerRef.current) {
        clearTimeout(speechTimerRef.current);
        speechTimerRef.current = null;
      }
      setLiveSpeaking(speaking);
    });
  }, [shouldBeLive]);

  // If another avatar (e.g. a modal) unmounts, reclaim the single video stream.
  useEffect(() => {
    if (!shouldBeLive || status !== 'ready') return;
    return onAnamReattach(() => {
      void attachAnamVideo(videoIdRef.current).catch(() => undefined);
    });
  }, [shouldBeLive, status]);

  useEffect(() => {
    if (!shouldBeLive) return;

    let cancelled = false;
    let acquired = false;

    async function start() {
      setStatus('loading');
      modeRef.current = 'loading';
      try {
        await acquireAnamSession();
        acquired = true;
        if (cancelled) {
          releaseAnamSession();
          acquired = false;
          return;
        }

        await attachAnamVideo(videoIdRef.current);
        if (cancelled) return;

        const el = document.getElementById(videoIdRef.current) as HTMLVideoElement | null;
        if (el) {
          el.muted = false;
          el.volume = 1;
          try {
            await el.play();
            setAudioBlocked(false);
          } catch {
            setAudioBlocked(true);
          }
        }

        modeRef.current = 'ready';
        setStatus('ready');
        await speak(speakTextRef.current);
      } catch (err) {
        if (cancelled) return;
        if (acquired) {
          releaseAnamSession();
          acquired = false;
        }
        modeRef.current = 'error';
        if (!isQuietFallbackError(err)) console.error('Ananya avatar failed to start:', err);
        setStatus('error');
      }
    }

    start();

    return () => {
      cancelled = true;
      if (acquired) releaseAnamSession();
      if (speechTimerRef.current) clearTimeout(speechTimerRef.current);
      stopLocalVoice();
      setLocalSpeaking(false);
      setLocalPulse(false);
    };
  }, [shouldBeLive, speak, retryToken]);

  // Free the single Anam slot when this tab goes background, and reclaim the
  // live guide as soon as it becomes the tab the user is looking at. Without
  // this, stale tabs keep sessions alive and push the active tab onto the
  // local fallback voice.
  useEffect(() => {
    if (!shouldBeLive) return;
    const onVisibility = () => {
      if (document.visibilityState === 'hidden') {
        resetAnamSession();
        stopLocalVoice();
        setLiveSpeaking(false);
        return;
      }
      lastSpokenRef.current = null;
      setRetryToken((token) => token + 1);
    };
    document.addEventListener('visibilitychange', onVisibility);
    return () => document.removeEventListener('visibilitychange', onVisibility);
  }, [shouldBeLive]);

  useEffect(() => {
    if (!shouldBeLive || status === 'loading') return;
    void speak(speakTextRef.current);
  }, [status, shouldBeLive, speakToken, speak]);

  const enableAudio = useCallback(async () => {
    const el = document.getElementById(videoIdRef.current) as HTMLVideoElement | null;
    if (!el) return;
    el.muted = false;
    el.volume = 1;
    try {
      await el.play();
      setAudioBlocked(false);
    } catch {
      setAudioBlocked(true);
    }
  }, []);

  const retryLive = useCallback(() => {
    resetAnamSession();
    lastSpokenRef.current = null;
    setRetryToken((token) => token + 1);
  }, []);

  const streamVideo = (rounded: boolean, transparent = false) => (
    <video
      id={videoIdRef.current}
      autoPlay
      playsInline
      className={cn(
        'h-full w-full object-cover object-top',
        transparent ? 'bg-transparent' : 'bg-[#EAF3EE]',
        rounded && 'rounded-full',
      )}
    />
  );

  const idleVideo = (rounded: boolean) => (
    <video
      src="/avatars/ananya-idle.mp4"
      autoPlay
      muted
      loop
      playsInline
      preload="auto"
      className={cn('h-full w-full bg-[#EAF3EE] object-cover object-top', rounded && 'rounded-full')}
    />
  );

  const localWave = (compact: boolean) =>
    localSpeaking ? (
      <span
        className={cn(
          'z-10 flex items-end gap-0.5 rounded-full border border-white/70 bg-white/90 px-2.5 py-1.5 shadow-sm',
          compact ? 'absolute bottom-1 left-1' : 'absolute bottom-4 left-4',
        )}
        aria-label="Ananya is speaking"
      >
        {[0, 1, 2, 3, 4].map((bar) => (
          <span
            key={bar}
            className={cn(
              'w-0.5 rounded-full bg-[#0F7D63] transition-all',
              localPulse ? 'h-3 animate-pulse' : 'h-1.5',
            )}
            style={{ animationDelay: `${bar * 90}ms` }}
          />
        ))}
      </span>
    ) : null;

  const soundButton = (compact: boolean) =>
    audioBlocked && shouldBeLive && status === 'ready' ? (
      <button
        type="button"
        onClick={enableAudio}
        className={cn(
          'z-10 rounded-full border border-[#BFD7CB] bg-white/95 font-bold text-[#0F7D63] shadow-sm',
          compact ? 'absolute inset-x-1 bottom-1 px-1 py-0.5 text-[9px]' : 'absolute bottom-4 left-1/2 -translate-x-1/2 px-3 py-1.5 text-[11px]',
        )}
      >
        Enable sound
      </button>
    ) : null;

  const usingLiveVideo = shouldBeLive && status !== 'error';

  // Floating character: no card, no square frame. Ananya's 3:2 idle clip is
  // always playing underneath the live stream, and a soft mask floats her into
  // the page so she reads as a living character instead of a boxed still image.
  if (variant === 'character') {
    return (
      <div
        className={cn(
          'ananya-character',
          (liveSpeaking || localSpeaking) && 'ananya-character--speaking',
          className,
        )}
        aria-label="Ananya, your animated guide"
      >
        <div className="ananya-character-glow" aria-hidden="true" />
        <div className="ananya-character-stage">
          <div className="ananya-character-float">
            <div className="ananya-character-media">
              <div className="absolute inset-0">{idleVideo(false)}</div>
              {usingLiveVideo && (
                <div className="absolute inset-0">{streamVideo(false, true)}</div>
              )}
            </div>
            {(liveSpeaking || localSpeaking) && (
              <>
                <span className="ananya-character-ring" aria-hidden="true" />
                <span className="ananya-character-ring ananya-character-ring--delay" aria-hidden="true" />
              </>
            )}
          </div>
          <div className="ananya-character-ground" aria-hidden="true" />
        </div>

        <div className="ananya-character-name">
          <span
            className={cn(
              'ananya-character-dot',
              status === 'ready' && 'ananya-character-dot--live',
              status === 'error' && 'ananya-character-dot--local',
            )}
            aria-hidden="true"
          />
          <span className="font-semibold text-[#103B30]">Ananya</span>
          <span className="ananya-character-status">
            {status === 'loading' ? 'Connecting' : status === 'ready' ? 'Live guide' : 'Local voice'}
          </span>
          {localSpeaking && (
            <span className="ml-0.5 flex items-end gap-0.5" aria-label="Ananya is speaking">
              {[0, 1, 2, 3].map((bar) => (
                <span
                  key={bar}
                  className={cn(
                    'w-0.5 rounded-full bg-[#0F7D63] transition-all',
                    localPulse ? 'h-2.5' : 'h-1',
                  )}
                  style={{ animationDelay: `${bar * 90}ms` }}
                />
              ))}
            </span>
          )}
        </div>

        {(liveSpeaking || localSpeaking || isSpeaking) && (
          <span className="ananya-character-speaking">Speaking…</span>
        )}
        {status === 'loading' && <span className="ananya-character-hint">Waking up Ananya…</span>}
        {audioBlocked && shouldBeLive && status === 'ready' && (
          <button type="button" onClick={enableAudio} className="ananya-character-sound">
            Enable sound
          </button>
        )}
        {status === 'error' && (
          <button
            type="button"
            onClick={retryLive}
            title="Retry live guide"
            aria-label="Retry live guide"
            className="ananya-character-retry"
          >
            <RotateCcw className="h-3.5 w-3.5" />
          </button>
        )}
      </div>
    );
  }

  if (variant === 'panel') {
    return (
      <div
        className={cn(
          'relative overflow-hidden rounded-2xl border border-[#BFD7CB] bg-[#F6FBF8] shadow-[0_10px_28px_-18px_rgba(15,125,99,0.45)]',
          className,
        )}
      >
        <div className="flex items-center justify-between border-b border-[#D7E7DF] px-4 py-3">
          <div>
            <p className="text-[11px] font-bold uppercase tracking-[0.12em] text-[#0F7D63]">Your guide</p>
            <p className="mt-0.5 text-sm font-semibold text-[#103B30]">Ananya</p>
          </div>
          <span
            className={cn(
              'rounded-full border px-2.5 py-1 text-[11px] font-medium',
              status === 'ready'
                ? 'border-[#B9DACC] bg-[#ECF7F2] text-[#0F7D63]'
                : 'border-[#CFE0D7] bg-white text-[#4A7568]',
            )}
          >
            {status === 'loading' ? 'Connecting...' : status === 'ready' ? 'Live' : 'Local voice'}
          </span>
        </div>
        <div className="relative bg-[#EAF3EE]">
          <div className="relative mx-auto aspect-[3/4] w-full max-w-[360px]">
            {usingLiveVideo ? streamVideo(false) : idleVideo(false)}
            <div className="pointer-events-none absolute inset-0 bg-gradient-to-t from-[#EAF3EE]/30 via-transparent to-transparent" />
            {(liveSpeaking || localSpeaking || isSpeaking) && (
              <span className="absolute bottom-4 right-4 rounded-full border border-white/70 bg-white/90 px-3 py-1.5 text-[11px] font-semibold text-[#0F7D63] shadow-sm">
                Speaking
              </span>
            )}
            {localWave(false)}
            {status === 'loading' && (
              <div className="absolute inset-x-0 bottom-4 flex justify-center">
                <span className="rounded-full border border-white/70 bg-white/90 px-3 py-1.5 text-[11px] font-semibold text-[#0F7D63] shadow-sm">
                  Connecting to Ananya...
                </span>
              </div>
            )}
            {status === 'error' && (
              <button
                type="button"
                onClick={retryLive}
                title="Retry live guide"
                aria-label="Retry live guide"
                className="absolute bottom-3 right-3 z-10 rounded-full border border-[#BFD7CB] bg-white/95 p-1.5 text-[#0F7D63] shadow-sm hover:bg-[#F3F8F6]"
              >
                <RotateCcw className="h-3.5 w-3.5" />
              </button>
            )}
            {soundButton(false)}
          </div>
        </div>
      </div>
    );
  }

  // Compact avatar. `live` keeps it small while using the real synced Anam session.
  return (
    <div
      className={cn(
        'relative shrink-0 overflow-hidden rounded-full border-2 bg-[#EAF3EE]',
        status === 'ready' || isSpeaking || liveSpeaking || localSpeaking
          ? 'border-[#0F7D63] shadow-[0_0_0_4px_rgba(15,125,99,0.10)]'
          : 'border-[#BFD7CB]',
        className,
      )}
      style={{ width: size, height: size }}
      aria-label="Ananya avatar"
    >
      {usingLiveVideo ? streamVideo(true) : idleVideo(true)}
      {status === 'loading' && (
        <span className="pointer-events-none absolute inset-0 flex items-center justify-center bg-[#EAF3EE]/40">
          <span className="h-4 w-4 animate-pulse rounded-full bg-[#0F7D63]/60" />
        </span>
      )}
      {(isSpeaking || liveSpeaking || localSpeaking) && (
        <span className="pointer-events-none absolute bottom-0.5 right-0.5 flex h-4 w-4 items-center justify-center rounded-full bg-[#0F7D63] text-white ring-2 ring-white">
          <span className="h-1.5 w-1.5 animate-pulse rounded-full bg-white" />
        </span>
      )}
      {localWave(true)}
      {soundButton(true)}
    </div>
  );
}
