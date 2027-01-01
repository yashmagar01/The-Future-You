# Kivo Audio Script

This is the authoritative catalog of every bundled Kivo voice clip and sound effect in the
Android app (`future-you-android/app/src/main/assets/audio/`).

Kivo never uses on-device speech synthesis at runtime. Every spoken line plays from a bundled
mono clip (WAV, MP3, or Ogg) through one reused Media3 `ExoPlayer`; every sound effect plays
from a bundled mono Ogg Vorbis file through `SoundPool`. A missing asset is a silent no-op
(no crash, no toast, no synthetic fallback). Voice and SFX respect the shared Mute/Unmute state.

## Audio conventions

- **Voice:** mono, 44.1 kHz; WAV/MP3/Ogg all supported by the resolver. MP3 narration is
  typically 64 kbps, loudness normalized to −16 LUFS.
- **SFX:** mono, 44.1 kHz, Ogg Vorbis (quality 6).
- **Target length:** 1–5 seconds for new voice clips. The onboarding and feedback clips meet
  this target; level task briefs may run longer so the task stays audible while reading along.
- **Level clips are mapped explicitly:** each level's `voiceAssetPath` in
  `shared-content/play/levels.json` points at its own semantic file
  (`audio/play/levels/kivo_level_NN.wav`). The app never derives a clip from the level number
  positionally and never plays the legacy `levelN.mp3` files (their topics belonged to the
  pre-reorder catalog — e.g. old `level4.mp3` was the 7 Cs brief). Missing semantic clips
  stay silent until the matching `kivo_level_NN` file is dropped into `assets/audio/play/levels/`.
- **Timing columns:** "Target" is the authoring target; "Actual" is the measured duration of
  the file currently bundled in the APK.

---

## 1. Onboarding voice

Folder: `assets/audio/onboarding/`

Each onboarding slide beat plays its matching clip automatically when the slide opens (unless
muted). Tapping the speaker pill replays the active beat; tapping the mute toggle flips the
shared mute state. The `excited.mp3` clip is shared by two consecutive beats.

| File | Beat(s) | Target | Actual | Exact spoken line | Emotional tone direction |
| --- | --- | --- | --- | --- | --- |
| `welcome.mp3` | `welcome` | 1–5 s | 4.42 s | "Welcome to The Future You. Your ideas deserve a voice people remember." | Warm, open, inviting; a friendly greeting that makes the listener feel expected and valued. |
| `kivo_onboarding_reality_check.wav` | `reality_check` | 1–5 s | — | "Can I ask you something honest? Knowing the answer isn't enough when hesitation takes the mic." | Calm, serious, honest; a gentle but direct wake-up call with no mockery. |
| `kivo_onboarding_disappointed.wav` | `missed_opportunities` | 1–5 s | — | "Think about it. How many times did you stay silent while an opportunity slipped past?" | Disappointed but caring; reflective, a little lower and slower, inviting honest self-recognition rather than shame. |
| `empathy.mp3` | `comforting_hope` | 1–5 s | 4.80 s | "Hey, it's not your fault. Nobody ever taught us how to practice speaking." | Soft, empathetic, reassuring; a warm exhale that removes blame and offers relief. |
| `excited.mp3` | `excited_pathway`, `meet_future_you` | 1–5 s | 4.78 s | "Now imagine stepping up, calm and clear. Your voice can open doors." | Bright, upbeat, motivating; growing energy and a sense of possibility. |
| `commit.mp3` | `completion` | 1–5 s | 4.49 s | "Your plan is ready. Let's begin, one brave step at a time." | Encouraging and committed; steady, confident, celebratory without being loud. |

---

## 2. Play level task voice

Folder: `assets/audio/play/levels/`

Each level's clip is declared explicitly by `voiceAssetPath` in
`shared-content/play/levels.json` (synced to the Android assets copy). It plays automatically
when a Play session opens, can be replayed or stopped with the speaker button next to the level
goal, and is reused as the listening prompt in the `listening_quiz` mission.

**Do not reintroduce positional `levelN.mp3` files.** Those clips were authored for the previous
web catalog order; after the 18-level re-order their topics no longer line up with level numbers
(for example the old `level3.mp3` was a tongue-twister brief and the old `level4.mp3` was the
7 Cs brief). The old files were removed from the Android assets and `LevelVoiceResolver`
hard-blocks any path matching `level<digits>.(mp3|wav|ogg)`.

Naming convention for new clips: `kivo_level_NN.wav` (two-digit level number). The resolver
also accepts `.mp3`/`.ogg` siblings and tries extension variants of the catalog path. If the
file is not bundled yet, the level stays silent — it never borrows another level's clip and
never falls back to text-to-speech.

| Level | Title | Explicit clip (`voiceAssetPath`) | Status |
| --- | --- | --- | --- |
| 1 | Square Breathing | `audio/play/levels/kivo_level_01.wav` | Bundled |
| 2 | Pen-in-Mouth Drill | `audio/play/levels/kivo_level_02.wav` | Bundled |
| 3 | Read Out Loud | `audio/play/levels/kivo_level_03.wav` | Bundled |
| 4 | Fix the Interview Outfit | `audio/play/levels/kivo_level_04.wav` | Bundled |
| 5 | Tongue Twisters | `audio/play/levels/kivo_level_05.wav` | Pending — silent until dropped in |
| 6 | Build Your Confidence | `audio/play/levels/kivo_level_06.wav` | Pending — silent until dropped in |
| 7 | The 7 Cs of Communication | `audio/play/levels/kivo_level_07.wav` | Pending — silent until dropped in |
| 8 | Starting a Conversation | `audio/play/levels/kivo_level_08.wav` | Pending — silent until dropped in |
| 9 | Eye Contact & Body Language | `audio/play/levels/kivo_level_09.wav` | Pending — silent until dropped in |
| 10 | Voice 3P — Pitch, Pace, Pause | `audio/play/levels/kivo_level_10.wav` | Pending — silent until dropped in |
| 11 | PREP — Structure Your Answer | `audio/play/levels/kivo_level_11.wav` | Pending — silent until dropped in |
| 12 | Listen Like a Pro | `audio/play/levels/kivo_level_12.wav` | Pending — silent until dropped in |
| 13 | Five Habits to Stop | `audio/play/levels/kivo_level_13.wav` | Pending — silent until dropped in |
| 14 | Clean Speech | `audio/play/levels/kivo_level_14.wav` | Pending — silent until dropped in |
| 15 | Steady Pace | `audio/play/levels/kivo_level_15.wav` | Pending — silent until dropped in |
| 16 | Storytelling & Warm Humor | `audio/play/levels/kivo_level_16.wav` | Pending — silent until dropped in |
| 17 | Calm Under Conflict & Pressure | `audio/play/levels/kivo_level_17.wav` | Pending — silent until dropped in |
| 18 | Pitch & Full Command | `audio/play/levels/kivo_level_18.wav` | Pending — silent until dropped in |

When a new clip is recorded, drop it at the matching path above; no code or JSON change is
needed as long as the filename matches the level number. Spoken scripts should be rewritten for
the current level title/task rather than recovered from the legacy web clips.

---

## 3. Play feedback voice

Folder: `assets/audio/play/feedback/`

| File | When it plays | Target | Actual | Exact spoken line | Emotional tone direction |
| --- | --- | --- | --- | --- | --- |
| `nice_job.mp3` | Positive answer/step feedback | 1–5 s | 2.90 s | "Nice job! That landed really well." | Bright, celebratory, genuine; upbeat lift on "Nice job!" with a warm smile. |
| `try_again.mp3` | Gentle retry feedback | 1–5 s | 3.31 s | "Good try. Take a breath and try that again." | Soft, patient, encouraging; zero harshness, a calming breath in the middle. |
| `level_complete.mp3` | Level finish celebration | 1–5 s | 3.38 s | "Level complete! You're getting closer to your Future You." | Proud and joyful; celebratory opening that warms into sincere encouragement. |

---

## 4. Sound effects (non-verbal)

Folder: `assets/audio/sfx/` — no spoken lines; synthetic UI and reward sounds.

| File | Trigger in the app | Target | Actual | Description / tone direction |
| --- | --- | --- | --- | --- |
| `tap_pop.ogg` | Play path: any level node tap | < 0.5 s | 0.13 s | Soft bubble pop with a tiny click; light, tactile, unobtrusive. |
| `correct_chime.ogg` | Play session: every correct answer (`onAnswer(true)`) | 0.3–1 s | 0.55 s | Bright ascending two-note bell (G5 → D6) with a shimmering overtone; clear and rewarding. |
| `wrong_soft.ogg` | Play session: every incorrect answer (`onAnswer(false)`) | 0.3–1 s | 0.46 s | Gentle low descending double tone (E♭4 → B3); soft "not quite" with no buzz or harshness. |
| `level_win.ogg` | Play session: level finish (with `sparkle.ogg` and `level_complete.mp3`) | 0.8–2 s | 1.45 s | Joyful ascending C-major arpeggio with a twinkling high tail; triumphant but warm. |
| `chest_open.ogg` | Play path: tapping an unlocked milestone chest | 0.5–1.5 s | 0.95 s | Soft wooden latch/thump with a rising sparkle reward; satisfying reveal, never jarring. |
| `sparkle.ogg` | Play path: Kivo's hop to a newly unlocked node; Play session: level finish | 0.4–1 s | 0.72 s | Airy twinkling high shimmer; magical and light. |
| `hop.ogg` | Play path: Kivo's jump toward a newly unlocked node | < 0.4 s | 0.19 s | Quick springy upward blip; bouncy and friendly. |

---

## 5. Source and regeneration notes

- The six onboarding clips and three feedback clips were rendered at build time with a neural
  voice (`en-US-AvaNeural`, style "Conversation, Copilot — Expressive, Caring, Pleasant,
  Friendly") and encoded with `ffmpeg` (`-ac 1 -ar 44100 -af loudnorm=I=-16:TP=-1.5:LRA=7 -c:a
  libmp3lame -b:a 64k`). The generation scripts were build-time tooling outside the repository;
  the app ships only the rendered files.
- The 18 level task clips are the pre-existing web clips copied into `assets/audio/play/levels/`
  unchanged. Their lines above reflect what is actually spoken in those files. If the level
  task copy in `shared-content/play/levels.json` is updated and the clips are re-recorded, update
  the level table and the actual durations here at the same time.
- The seven SFX were synthesized from pure tones/noise in Python and encoded to Ogg Vorbis
  (`libvorbis -q:a 6`, mono 44.1 kHz).
- When replacing any asset, keep the exact filename and folder shown above, keep it mono, and
  avoid adding runtime speech synthesis as a fallback.
