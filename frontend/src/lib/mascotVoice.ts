// ElevenLabs voice ID used to generate the Saarthi mascot's level audio clips.
// All 18 levels use this same voice; each level has its own pre-generated MP3 in
// frontend/public/audio/levels/level<N>.mp3. No API key or TTS at runtime.
export const MASCOT_VOICE_ID = '2ysjAcICbmjFHRXt1pda';

let activeAudio: HTMLAudioElement | null = null;
let activeStop: (() => void) | null = null;

/** Stop the currently playing Saarthi clip, if any. */
export function stopMascotLevelVoice(): void {
  activeStop?.();
}

/** Play the pre-generated Saarthi voice clip for level N (1-18), if present. */
export async function playMascotLevelVoice(levelNumber: number): Promise<void> {
  stopMascotLevelVoice();

  const url = `${import.meta.env.BASE_URL}audio/levels/level${levelNumber}.mp3`;
  const audio = new Audio(url);
  activeAudio = audio;

  await new Promise<void>((resolve) => {
    const finish = () => {
      if (activeAudio === audio) activeAudio = null;
      if (activeStop === stop) activeStop = null;
      audio.removeEventListener('ended', finish);
      audio.removeEventListener('error', finish);
      resolve();
    };
    const stop = () => {
      audio.pause();
      finish();
    };
    activeStop = stop;
    audio.addEventListener('ended', finish);
    audio.addEventListener('error', finish);
    audio.play().catch(finish);
  });
}
