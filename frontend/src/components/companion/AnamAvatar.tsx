import { useCallback, useEffect, useRef, useState } from 'react';

import { cn } from '@/lib/utils';
import { supabase } from '@/integrations/supabase/client';

const LOCAL_PROCESSOR_URL =
  (import.meta.env.VITE_LOCAL_PROCESSOR_URL as string) || 'http://localhost:3001';

interface AnamAvatarProps {
  className?: string;
  /** Visual speaking hint for fallback mode. */
  isSpeaking?: boolean;
  /** Used for subtle styling differences in task mode. */
  taskMode?: boolean;
  /** Compact avatar size for message rows. */
  size?: number;
  /** Show the larger contained character card. */
  variant?: 'compact' | 'panel';
  /** Start a real Anam session even in compact mode (Play modals). */
  live?: boolean;
  /** Exact text Ananya should speak with her synced Anam voice. */
  speakText?: string;
  /** Change this to replay the same text. */
  speakToken?: string | number;
  /** Reports whether the real Anam session is active or fallback was used. */
  onStatusChange?: (status: 'loading' | 'ready' | 'error') => void;
}

type AnamClient = {
  streamToVideoElement: (elementId: string) => Promise<void>;
  stopStreaming?: () => void;
  talk?: (text: string) => Promise<void>;
  addListener?: (event: string, handler: (payload: any) => void) => void | (() => void);
  removeListener?: (event: string, handler: (payload: any) => void) => void;
};

type AnamModule = {
  createClient: (sessionToken: string, options?: Record<string, unknown>) => AnamClient;
  AnamEvent?: Record<string, string>;
};

let sdkPromise: Promise<AnamModule> | null = null;

function loadAnamSdk(): Promise<AnamModule> {
  if (!sdkPromise) {
    sdkPromise = import(/* @vite-ignore */ 'https://esm.sh/@anam-ai/js-sdk').then((mod: any) => {
      if (mod?.createClient) return mod as AnamModule;
      if (mod?.default?.createClient) return mod.default as AnamModule;
      throw new Error('Anam SDK did not expose createClient');
    });
  }
  return sdkPromise;
}

async function createSessionToken(): Promise<string> {
  const { data: sessionData } = await supabase.auth.getSession();
  const accessToken = sessionData.session?.access_token;
  const res = await fetch(`${LOCAL_PROCESSOR_URL}/api/anam/session-token`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      ...(accessToken ? { Authorization: `Bearer ${accessToken}` } : {}),
    },
  });
  const data = await res.json().catch(() => ({}));
  if (!res.ok || !data?.sessionToken) {
    throw new Error(data?.error || 'Failed to create Anam session token');
  }
  return data.sessionToken as string;
}

/**
 * Ananya - real Anam avatar (synced voice/expression) with no-login local video fallback.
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
  const shouldBeLive = variant === 'panel' || live;
  const [status, setStatus] = useState<'loading' | 'ready' | 'error'>(shouldBeLive ? 'loading' : 'ready');
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [audioBlocked, setAudioBlocked] = useState(false);
  const [liveSpeaking, setLiveSpeaking] = useState(false);
  const videoIdRef = useRef(`anam-ananya-${Math.random().toString(36).slice(2)}`);
  const clientRef = useRef<AnamClient | null>(null);
  const speakTextRef = useRef(speakText);
  const speakTokenRef = useRef(speakToken);
  const lastSpokenRef = useRef<string | null>(null);
  const personaSpeechHandlerRef = useRef<((payload: any) => void) | null>(null);
  const personaSpeechCancelRef = useRef<(() => void) | null>(null);
  const speechEventNameRef = useRef('MESSAGE_STREAM_EVENT_RECEIVED');

  useEffect(() => {
    speakTextRef.current = speakText;
  }, [speakText]);

  useEffect(() => {
    speakTokenRef.current = speakToken;
  }, [speakToken]);

  useEffect(() => {
    onStatusChange?.(status);
  }, [status, onStatusChange]);

  const speak = useCallback(async (text: string) => {
    const client = clientRef.current;
    const clean = text.trim();
    if (!client?.talk || !clean) return;
    // The token identifies the utterance. Text can keep changing while a chat reply
    // streams, but Ananya should speak only once when the reply is complete.
    const key = String(speakTokenRef.current);
    if (lastSpokenRef.current === key) return;
    lastSpokenRef.current = key;
    setLiveSpeaking(true);
    try {
      await client.talk(clean);
    } catch (err) {
      setLiveSpeaking(false);
      console.error('Ananya talk failed:', err);
    }
  }, []);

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

  useEffect(() => {
    if (!shouldBeLive) return;

    let cancelled = false;

    async function start() {
      try {
        setStatus('loading');
        setErrorMessage(null);
        const [sdk, sessionToken] = await Promise.all([loadAnamSdk(), createSessionToken()]);
        if (cancelled) return;

        const client = sdk.createClient(sessionToken, { disableInputAudio: true });
        clientRef.current = client;

        const eventName = sdk.AnamEvent?.MESSAGE_STREAM_EVENT_RECEIVED || 'MESSAGE_STREAM_EVENT_RECEIVED';
        speechEventNameRef.current = eventName;
        if (typeof client.addListener === 'function') {
          const handler = (payload: any) => {
            if (payload?.role !== 'persona') return;
            if (payload.endOfSpeech) setLiveSpeaking(false);
            else if (payload.content) setLiveSpeaking(true);
          };
          personaSpeechHandlerRef.current = handler;
          const listenerCancel = client.addListener(eventName, handler);
          if (typeof listenerCancel === 'function') personaSpeechCancelRef.current = listenerCancel as () => void;
        }

        await client.streamToVideoElement(videoIdRef.current);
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

        setStatus('ready');
        await speak(speakTextRef.current);
      } catch (err) {
        if (cancelled) return;
        console.error('Ananya avatar failed to start:', err);
        setErrorMessage(err instanceof Error ? err.message : 'Could not start Ananya');
        setStatus('error');
      }
    }

    start();

    return () => {
      cancelled = true;
      const cancelListener = personaSpeechCancelRef.current;
      const handler = personaSpeechHandlerRef.current;
      if (typeof cancelListener === 'function') {
        cancelListener();
      } else if (typeof handler === 'function' && clientRef.current?.removeListener) {
        clientRef.current.removeListener(speechEventNameRef.current, handler as any);
      }
      try {
        clientRef.current?.stopStreaming?.();
      } catch {
        // ignore cleanup errors
      }
      personaSpeechHandlerRef.current = null;
      personaSpeechCancelRef.current = null;
      clientRef.current = null;
      lastSpokenRef.current = null;
    };
  }, [shouldBeLive, speak]);

  useEffect(() => {
    if (status === 'ready' && shouldBeLive) void speak(speakTextRef.current);
  }, [status, shouldBeLive, speakToken, speak]);

  const streamVideo = (rounded: boolean) => (
    <video
      id={videoIdRef.current}
      autoPlay
      playsInline
      className={cn('h-full w-full bg-[#EAF3EE] object-cover object-top', rounded && 'rounded-full')}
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

  const soundButton = (compact: boolean) =>
    audioBlocked && shouldBeLive ? (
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
            {status === 'loading' ? 'Connecting...' : status === 'ready' ? 'Live' : 'Offline preview'}
          </span>
        </div>
        <div className="relative bg-[#EAF3EE]">
          <div className="relative mx-auto aspect-[3/4] w-full max-w-[360px]">
            {status === 'error' ? idleVideo(false) : streamVideo(false)}
            <div className="pointer-events-none absolute inset-0 bg-gradient-to-t from-[#EAF3EE]/30 via-transparent to-transparent" />
            {(liveSpeaking || isSpeaking) && status === 'ready' && (
              <span className="absolute bottom-4 right-4 rounded-full border border-white/70 bg-white/90 px-3 py-1.5 text-[11px] font-semibold text-[#0F7D63] shadow-sm">
                Speaking
              </span>
            )}
            {status === 'loading' && (
              <div className="absolute inset-x-0 bottom-4 flex justify-center">
                <span className="rounded-full border border-white/70 bg-white/90 px-3 py-1.5 text-[11px] font-semibold text-[#0F7D63] shadow-sm">
                  Connecting to Ananya...
                </span>
              </div>
            )}
            {status === 'error' && (
              <div className="absolute inset-x-3 bottom-3 rounded-xl border border-[#E7D8D8] bg-white/95 px-3 py-2 text-[11px] text-[#7A4B4B] shadow-sm">
                {errorMessage || 'Live avatar unavailable. Showing preview.'}
              </div>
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
        status === 'ready' || isSpeaking || liveSpeaking
          ? 'border-[#0F7D63] shadow-[0_0_0_4px_rgba(15,125,99,0.10)]'
          : 'border-[#BFD7CB]',
        className,
      )}
      style={{ width: size, height: size }}
      aria-label="Ananya avatar"
    >
      {shouldBeLive ? (status === 'error' ? idleVideo(true) : streamVideo(true)) : idleVideo(true)}
      {status === 'loading' && (
        <span className="pointer-events-none absolute inset-0 flex items-center justify-center bg-[#EAF3EE]/40">
          <span className="h-4 w-4 animate-pulse rounded-full bg-[#0F7D63]/60" />
        </span>
      )}
      {(isSpeaking || liveSpeaking) && status === 'ready' && (
        <span className="pointer-events-none absolute bottom-0.5 right-0.5 flex h-4 w-4 items-center justify-center rounded-full bg-[#0F7D63] text-white ring-2 ring-white">
          <span className="h-1.5 w-1.5 animate-pulse rounded-full bg-white" />
        </span>
      )}
      {soundButton(true)}
    </div>
  );
}
