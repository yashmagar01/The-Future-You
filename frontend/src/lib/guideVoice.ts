/**
 * Local voice manager for the Future You guide.
 * Uses browser SpeechSynthesis only (no external avatar/voice service).
 * Guarantees no overlapping utterances.
 */

let currentUtterance: SpeechSynthesisUtterance | null = null;
let speakingCount = 0;
const listeners = new Set<(speaking: boolean) => void>();

function notify(speaking: boolean) {
  listeners.forEach((l) => l(speaking));
}

function getVoicesSafe(): SpeechSynthesisVoice[] {
  if (typeof window === 'undefined' || !window.speechSynthesis) return [];
  return window.speechSynthesis.getVoices();
}

async function ensureVoices(): Promise<SpeechSynthesisVoice[]> {
  const existing = getVoicesSafe();
  if (existing.length > 0) return existing;
  if (typeof window === 'undefined' || !window.speechSynthesis) return [];
  return new Promise((resolve) => {
    let done = false;
    const finish = () => {
      if (done) return;
      done = true;
      window.speechSynthesis.removeEventListener('voiceschanged', finish);
      resolve(getVoicesSafe());
    };
    window.speechSynthesis.addEventListener('voiceschanged', finish);
    setTimeout(finish, 800);
  });
}

const FEMALE_VOICE_PATTERN =
  /aria|jenny|zira|samantha|victoria|karen|moira|tessa|ana|libby|michelle|allison|ava|susan|google uk english female|female|sara|hazel|linda|kathy|nora/i;

// Saarthi is a friendly young bot guide: a light, slightly masculine voice
// (soft/young male voices first, neutral next, female only as a fallback).
const LIGHT_MASCULINE_VOICE_PATTERN =
  /microsoft guy|microsoft ryan|microsoft daniel|microsoft christopher|microsoft alex|guy|ryan|daniel|christopher|alex|oliver/i;
const MASCULINE_VOICE_PATTERN =
  /david|mark|george|eric|fred|thomas|nicholas|james|william|robert|michael|male|reed|rocko|sky|stanley|tony|walter/i;

function pickVoice(voices: SpeechSynthesisVoice[]): SpeechSynthesisVoice | undefined {
  const en = voices.filter((v) => /^en/i.test(v.lang));
  const pool = en.length ? en : voices;
  const feminine = pool.filter((v) => FEMALE_VOICE_PATTERN.test(v.name));
  const nonFeminine = pool.filter((v) => !FEMALE_VOICE_PATTERN.test(v.name));
  return (
    nonFeminine.find((v) => LIGHT_MASCULINE_VOICE_PATTERN.test(v.name)) ||
    nonFeminine.find((v) => /google us english|google us|natural/i.test(v.name)) ||
    nonFeminine.find((v) => MASCULINE_VOICE_PATTERN.test(v.name)) ||
    nonFeminine[0] ||
    feminine[0] ||
    pool[0]
  );
}

export function isVoiceSupported(): boolean {
  return typeof window !== 'undefined' && 'speechSynthesis' in window && 'SpeechSynthesisUtterance' in window;
}

export function onGuideSpeaking(listener: (speaking: boolean) => void): () => void {
  listeners.add(listener);
  return () => listeners.delete(listener);
}

export function stopGuideVoice(): void {
  if (typeof window === 'undefined' || !window.speechSynthesis) return;
  window.speechSynthesis.cancel();
  currentUtterance = null;
  if (speakingCount !== 0) {
    speakingCount = 0;
    notify(false);
  }
}

export async function speakGuideText(text: string): Promise<void> {
  if (!isVoiceSupported()) return;
  const clean = text.replace(/[*_`#]/g, '').replace(/\s+/g, ' ').trim();
  if (!clean) return;

  stopGuideVoice();
  const voices = await ensureVoices();
  const utterance = new SpeechSynthesisUtterance(clean);
  currentUtterance = utterance;
  const voice = pickVoice(voices);
  if (voice) utterance.voice = voice;
  utterance.rate = 0.98;
  utterance.pitch = 1.07;
  utterance.volume = 1;

  return new Promise<void>((resolve) => {
    const finish = () => {
      if (currentUtterance === utterance) currentUtterance = null;
      speakingCount = Math.max(0, speakingCount - 1);
      if (speakingCount === 0) notify(false);
      resolve();
    };
    utterance.onstart = () => {
      speakingCount += 1;
      notify(true);
    };
    utterance.onend = finish;
    utterance.onerror = finish;
    window.speechSynthesis.speak(utterance);
  });
}
