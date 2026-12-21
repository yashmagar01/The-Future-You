import { supabase } from '@/integrations/supabase/client';

const LOCAL_PROCESSOR_URL =
  (import.meta.env.VITE_LOCAL_PROCESSOR_URL as string) || 'http://localhost:3001';

type AnamClient = {
  streamToVideoElement: (elementId: string) => Promise<void>;
  stopStreaming?: () => void | Promise<void>;
  isStreaming?: () => boolean;
  talk?: (text: string) => Promise<void>;
  addListener?: (event: string, handler: (payload: any) => void) => void | (() => void);
  removeListener?: (event: string, handler: (payload: any) => void) => void;
};

type AnamModule = {
  createClient: (sessionToken: string, options?: Record<string, unknown>) => AnamClient;
  AnamEvent?: Record<string, string>;
};

/**
 * One Anam connection per browser tab, shared by every Ananya avatar.
 *
 * Previously each mounted avatar (Dashboard, CompanionChat, level intro,
 * mini-game) minted its own session token and opened its own Anam session.
 * With an open Dashboard plus a modal that was several concurrent sessions,
 * which is what produced "Concurrency limit reached, please upgrade your
 * plan". A single ref-counted session keeps the real synced voice/expression
 * while staying inside the plan's concurrency allowance.
 */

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

type SessionListener = { event: string; handler: (payload: any) => void };

type SharedSession = {
  client: AnamClient;
  eventName: string;
  cancellers: Array<() => void>;
  fallbackListeners: SessionListener[];
};

let sessionPromise: Promise<SharedSession> | null = null;
let activeSession: SharedSession | null = null;
let refCount = 0;
let teardownTimer: ReturnType<typeof setTimeout> | null = null;
let activeVideoId: string | null = null;
let attachQueue: Promise<void> = Promise.resolve();
let lastError: string | null = null;
let blockedUntil = 0;

// After a plan/quota failure, stop hammering Anam on every mount. A short
// circuit breaker keeps the UI responsive and lets a later session recover.
const BLOCK_FOR_MS = 60_000;
const TEARDOWN_GRACE_MS = 8_000;

// Only one tab may own the live Anam connection. Stale tabs used to keep
// their own sessions alive and exhaust the plan's concurrency allowance.
const OWNER_KEY = 'future-you-anam-owner';
const OWNER_LEASE_MS = 60_000;
const CLIENT_ID =
  typeof crypto !== 'undefined' && 'randomUUID' in crypto
    ? crypto.randomUUID()
    : `anam-${Math.random().toString(36).slice(2)}`;

type OwnerLease = { id: string; expiresAt: number; lastSeen: number; hidden: boolean };

// A background/stale tab must not block the tab the user is actually looking
// at. It would force the active tab onto the local (masculine) fallback voice.
const OWNER_HEARTBEAT_MS = 15_000;

function readOwner(): OwnerLease | null {
  try {
    const raw = typeof localStorage !== 'undefined' ? localStorage.getItem(OWNER_KEY) : null;
    return raw ? (JSON.parse(raw) as OwnerLease) : null;
  } catch {
    return null;
  }
}

function isActiveOtherOwner(owner: OwnerLease | null, now: number): boolean {
  return (
    !!owner &&
    owner.id !== CLIENT_ID &&
    owner.expiresAt > now &&
    !owner.hidden &&
    now - (owner.lastSeen ?? 0) < OWNER_HEARTBEAT_MS
  );
}

function writeOwnership(now: number): void {
  localStorage.setItem(
    OWNER_KEY,
    JSON.stringify({
      id: CLIENT_ID,
      expiresAt: now + OWNER_LEASE_MS,
      lastSeen: now,
      hidden: typeof document !== 'undefined' && document.hidden,
    }),
  );
}

function claimOwnership(): boolean {
  if (typeof localStorage === 'undefined') return true;
  const now = Date.now();
  if (isActiveOtherOwner(readOwner(), now)) return false;
  writeOwnership(now);
  return true;
}

function renewOwnership(): void {
  if (typeof localStorage === 'undefined') return;
  const now = Date.now();
  const owner = readOwner();
  if (isActiveOtherOwner(owner, now)) return;
  // Our own lease becomes stealable if this tab is hidden, so a focused tab
  // can take the live guide instead of falling back to browser voice.
  writeOwnership(now);
}

function releaseOwnership(): void {
  if (typeof localStorage === 'undefined') return;
  const owner = readOwner();
  if (owner && owner.id === CLIENT_ID) localStorage.removeItem(OWNER_KEY);
}

if (typeof window !== 'undefined') {
  window.addEventListener('pagehide', releaseOwnership);
  window.addEventListener('beforeunload', releaseOwnership);
}

let renewTimer: ReturnType<typeof setInterval> | null = null;

function startOwnershipRenewal(): void {
  if (renewTimer) return;
  renewTimer = setInterval(renewOwnership, OWNER_LEASE_MS / 3);
}

function stopOwnershipRenewal(): void {
  if (!renewTimer) return;
  clearInterval(renewTimer);
  renewTimer = null;
}

const speakingListeners = new Set<(speaking: boolean) => void>();
const reattachListeners = new Set<() => void>();
const videoListeners = new Set<(elementId: string | null) => void>();

function notifySpeaking(speaking: boolean) {
  speakingListeners.forEach((listener) => listener(speaking));
}

function notifyVideoChange(elementId: string | null) {
  videoListeners.forEach((listener) => listener(elementId));
}

function describeError(err: unknown): string {
  return err instanceof Error ? err.message : 'Could not start Ananya';
}

function addSessionListener(session: SharedSession, event: string, handler: (payload: any) => void) {
  if (typeof session.client.addListener !== 'function') return;
  const result = session.client.addListener(event, handler);
  if (typeof result === 'function') session.cancellers.push(result as () => void);
  else session.fallbackListeners.push({ event, handler });
}

function removeSessionListeners(session: SharedSession) {
  session.cancellers.forEach((cancel) => {
    try {
      cancel();
    } catch {
      // ignore
    }
  });
  session.cancellers = [];
  session.fallbackListeners.forEach(({ event, handler }) => {
    try {
      session.client.removeListener?.(event, handler);
    } catch {
      // ignore
    }
  });
  session.fallbackListeners = [];
}

async function createSession(): Promise<SharedSession> {
  const [sdk, sessionToken] = await Promise.all([loadAnamSdk(), createSessionToken()]);
  const client = sdk.createClient(sessionToken, { disableInputAudio: true });
  const session: SharedSession = {
    client,
    eventName: sdk.AnamEvent?.MESSAGE_STREAM_EVENT_RECEIVED || 'MESSAGE_STREAM_EVENT_RECEIVED',
    cancellers: [],
    fallbackListeners: [],
  };

  const speakingHandler = (payload: any) => {
    if (payload?.role !== 'persona') return;
    if (payload.endOfSpeech || payload.interrupted) notifySpeaking(false);
    else if (payload.content) notifySpeaking(true);
  };
  addSessionListener(session, session.eventName, speakingHandler);

  // A talk interruption or dropped connection must also end the lip-sync cue.
  const stopSpeaking = () => notifySpeaking(false);
  const stopEvents = [
    sdk.AnamEvent?.TALK_STREAM_INTERRUPTED || 'TALK_STREAM_INTERRUPTED',
    sdk.AnamEvent?.CONNECTION_CLOSED || 'CONNECTION_CLOSED',
  ];
  stopEvents.forEach((event) => addSessionListener(session, event, stopSpeaking));

  activeSession = session;
  blockedUntil = 0;
  lastError = null;
  attachQueue = Promise.resolve();
  startOwnershipRenewal();
  return session;
}

/** Subscribe to the shared session's persona speech state. */
export function onAnamSpeaking(listener: (speaking: boolean) => void): () => void {
  speakingListeners.add(listener);
  return () => {
    speakingListeners.delete(listener);
  };
}

/** True while a real Anam session exists — browser TTS must stay silent then. */
export function isAnamLive(): boolean {
  return !!activeSession;
}

export function getAnamVideoId(): string | null {
  return activeVideoId;
}

export function onAnamVideoChange(listener: (elementId: string | null) => void): () => void {
  videoListeners.add(listener);
  return () => {
    videoListeners.delete(listener);
  };
}

/**
 * Fired when one avatar releases its claim while others remain, so a still-
 * mounted avatar can reclaim the single video stream.
 */
export function onAnamReattach(listener: () => void): () => void {
  reattachListeners.add(listener);
  return () => {
    reattachListeners.delete(listener);
  };
}

export function isAnamBlocked(): boolean {
  return Date.now() < blockedUntil;
}

export function getAnamError(): string | null {
  return lastError;
}

/**
 * Claim the shared session. Every successful caller must call
 * `releaseAnamSession()` when it unmounts.
 */
export async function acquireAnamSession(): Promise<void> {
  if (isAnamBlocked()) {
    throw new Error(lastError || 'Anam is temporarily unavailable');
  }
  if (!claimOwnership()) {
    throw new Error('Another tab is using the live Anam guide; using local voice here');
  }

  if (teardownTimer) {
    clearTimeout(teardownTimer);
    teardownTimer = null;
  }

  refCount += 1;
  try {
    if (!sessionPromise) {
      sessionPromise = createSession().catch((err) => {
        // One creation attempt serves all current claimants; clear state so a
        // later retry can start fresh once the circuit breaker cools down.
        sessionPromise = null;
        activeSession = null;
        activeVideoId = null;
        stopOwnershipRenewal();
        releaseOwnership();
        lastError = describeError(err);
        blockedUntil = Date.now() + BLOCK_FOR_MS;
        throw err;
      });
    }
    await sessionPromise;
  } catch (err) {
    refCount = Math.max(0, refCount - 1);
    throw err;
  }
}

/** Release a claim. Teardown is delayed so route/modal changes reuse the session. */
export function releaseAnamSession(): void {
  refCount = Math.max(0, refCount - 1);
  if (refCount > 0) {
    reattachListeners.forEach((listener) => listener());
    return;
  }
  if (teardownTimer) return;

  teardownTimer = setTimeout(() => {
    teardownTimer = null;
    if (refCount > 0 || !activeSession) return;
    const session = activeSession;
    removeSessionListeners(session);
    try {
      void Promise.resolve(session.client.stopStreaming?.()).catch(() => undefined);
    } catch {
      // ignore teardown errors
    }
    activeSession = null;
    sessionPromise = null;
    activeVideoId = null;
    attachQueue = Promise.resolve();
    stopOwnershipRenewal();
    releaseOwnership();
    notifySpeaking(false);
    notifyVideoChange(null);
  }, TEARDOWN_GRACE_MS);
}

/**
 * Point the single Anam stream at the currently visible avatar. The SDK throws
 * "Already streaming" if streamToVideoElement() is called twice, so switching
 * targets must stop the old stream first. Calls are serialized to avoid two
 * avatars racing during a route/modal change.
 */
export async function attachAnamVideo(elementId: string): Promise<void> {
  const run = attachQueue.then(async () => {
    const session = await sessionPromise;
    if (!session) throw new Error('Anam session is not ready');
    if (activeVideoId === elementId) return;

    if (activeVideoId || session.client.isStreaming?.()) {
      try {
        await session.client.stopStreaming?.();
      } catch {
        // If the SDK refuses to stop, the next stream call will report it.
      }
      activeVideoId = null;
      notifyVideoChange(null);
    }

    await session.client.streamToVideoElement(elementId);
    activeVideoId = elementId;
    notifyVideoChange(elementId);
  });

  attachQueue = run.catch(() => undefined);
  return run;
}

/**
 * Cancel any browser fallback voice. Called before every Anam utterance so
 * the masculine local TTS can never overlap the real Anam voice.
 */
export function stopLocalVoice(): void {
  if (typeof window !== 'undefined' && window.speechSynthesis) {
    window.speechSynthesis.cancel();
  }
}

/** Speak through the shared Anam voice with synced expression. */
export async function anamTalk(text: string): Promise<void> {
  stopLocalVoice();
  const session = await sessionPromise;
  if (!session?.client.talk) throw new Error('Anam voice is not available');
  await session.client.talk(text);
}

/** Force a fresh attempt (used by the "Retry live" control). */
export function resetAnamSession(): void {
  blockedUntil = 0;
  lastError = null;
  if (teardownTimer) {
    clearTimeout(teardownTimer);
    teardownTimer = null;
  }
  if (activeSession) {
    removeSessionListeners(activeSession);
    try {
      // Stops Anam audio immediately so a retry/fallback can never overlap it.
      void Promise.resolve(activeSession.client.stopStreaming?.()).catch(() => undefined);
    } catch {
      // ignore
    }
  }
  activeSession = null;
  sessionPromise = null;
  activeVideoId = null;
  attachQueue = Promise.resolve();
  refCount = 0;
  stopOwnershipRenewal();
  releaseOwnership();
  notifySpeaking(false);
  notifyVideoChange(null);
}
