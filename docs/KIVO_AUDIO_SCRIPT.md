# Kivo Audio Script

This is the authoritative catalog of every bundled Kivo voice clip and sound effect in the
Android app (`future-you-android/app/src/main/assets/audio/`).

Kivo never uses on-device speech synthesis at runtime. Every spoken line plays from a bundled
mono MP3 through one reused Media3 `ExoPlayer`; every sound effect plays from a bundled mono
Ogg Vorbis file through `SoundPool`. A missing asset is a silent no-op (no crash, no toast, no
synthetic fallback). Voice and SFX respect the shared Mute/Unmute state.

## Audio conventions

- **Voice:** mono, 44.1 kHz, 64 kbps MP3, loudness normalized to −16 LUFS.
- **SFX:** mono, 44.1 kHz, Ogg Vorbis (quality 6).
- **Target length:** 1–5 seconds for new voice clips. The six onboarding clips and three
  feedback clips meet this target. The 18 level task clips are reused from the existing web
  clips (`frontend/public/audio/levels/`) and run 8–13 seconds, so the task stays audible long
  enough to read along.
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
| `reality_check.mp3` | `reality_check` | 1–5 s | 4.99 s | "Can I ask you something honest? Knowing the answer isn't enough when hesitation takes the mic." | Calm, serious, honest; a gentle but direct wake-up call with no mockery. |
| `disappointed.mp3` | `missed_opportunities` | 1–5 s | 4.90 s | "Think about it. How many times did you stay silent while an opportunity slipped past?" | Disappointed but caring; reflective, a little lower and slower, inviting honest self-recognition rather than shame. |
| `empathy.mp3` | `comforting_hope` | 1–5 s | 4.80 s | "Hey, it's not your fault. Nobody ever taught us how to practice speaking." | Soft, empathetic, reassuring; a warm exhale that removes blame and offers relief. |
| `excited.mp3` | `excited_pathway`, `meet_future_you` | 1–5 s | 4.78 s | "Now imagine stepping up, calm and clear. Your voice can open doors." | Bright, upbeat, motivating; growing energy and a sense of possibility. |
| `commit.mp3` | `completion` | 1–5 s | 4.49 s | "Your plan is ready. Let's begin, one brave step at a time." | Encouraging and committed; steady, confident, celebratory without being loud. |

---

## 2. Play level task voice

Folder: `assets/audio/play/levels/`

`levelN.mp3` plays automatically when a Play session opens, can be replayed or stopped with the
speaker button next to the level goal, and is reused as the listening prompt in the
`listening_quiz` mission. These are the existing bundled clips (originally authored for the web
Play levels); the spoken lines below are the exact lines baked into the current files and match
`frontend/public/audio/levels/README.md`. They are longer than the 1–5 s target for new voice
clips by design: each clip carries the full task brief.

| File | Level | Target | Actual | Exact spoken line | Emotional tone direction |
| --- | --- | --- | --- | --- | --- |
| `level1.mp3` | L1 · Square Breathing | 1–5 s (reused clip) | 10.11 s | "Camera on. Breathe in for 4, out for 6. Follow the live posture tips and say one calm line out loud." | Grounded, unhurried, soothing; like a breathing coach keeping the room calm. |
| `level2.mp3` | L2 · Pen-in-Mouth Drill | 1–5 s (reused clip) | 9.33 s | "Play the myth-buster: decide fast — power move or trap? Keep your streak and protect your 3 hearts." | Playful and quick; light game-show energy with a friendly challenge. |
| `level3.mp3` | L3 · Read Out Loud | 1–5 s (reused clip) | 13.17 s | "Say at least five tongue twisters out loud — slow first, then faster. The words stay on screen." | Cheerful and encouraging; clear diction, a smile in the voice, slightly brisker on "then faster". |
| `level4.mp3` | L4 · Fix the Interview Outfit | 1–5 s (reused clip) | 9.95 s | "Judge each line by the 7 Cs: clear, complete, concrete, correct, concise, considerate, courteous." | Crisp, precise, instructional; each "C" lands clearly with a confident rhythm. |
| `level5.mp3` | L5 · Tongue Twisters | 1–5 s (reused clip) | 10.76 s | "Start a conversation with a real opener and keep it warm for 60 seconds. No boring small talk." | Friendly and sociable; warm invitation with an encouraging nudge on "real opener". |
| `level6.mp3` | L6 · Build Your Confidence | 1–5 s (reused clip) | 12.75 s | "Hold each posture cue for 8 seconds — tall spine, shoulders down, chin level, feet planted." | Steady and centered; calm, upright delivery with a small pause between each cue. |
| `level7.mp3` | L7 · The 7 Cs of Communication | 1–5 s (reused clip) | 9.87 s | "Use the 3 Ps for 60 seconds: vary pitch, keep a steady pace, and pause before important words." | Expressive and musical; the voice itself demonstrates pitch variety, pace, and pause. |
| `level8.mp3` | L8 · Starting a Conversation | 1–5 s (reused clip) | 9.80 s | "Answer with PREP: Point, Reason, Example, Point. About 60 seconds." | Clear, structured, confident; deliberate beat on each PREP element. |
| `level9.mp3` | L9 · Eye Contact & Body Language | 1–5 s (reused clip) | 10.19 s | "Retell a recent conversation, echo a key phrase, and show you understood the feeling. 60 seconds." | Warm and attentive; listening, empathetic tone on "understood the feeling". |
| `level10.mp3` | L10 · Voice 3P — Pitch, Pace, Pause | 1–5 s (reused clip) | 8.52 s | "Name one habit you are dropping and the replacement behaviour you will use. 60 seconds, honest and direct." | Honest and direct; sincere, no-nonsense, supportive rather than stern. |
| `level11.mp3` | L11 · PREP — Structure Your Answer | 1–5 s (reused clip) | 7.97 s | "Explain something clearly with as few fillers as you can. Replace fillers with pauses." | Clean, brisk, and clear; an intentional calm pause after "pauses". |
| `level12.mp3` | L12 · Listen Like a Pro | 1–5 s (reused clip) | 9.87 s | "Explain something at an even pace. Pause on key points. No rushing." | Measured, even, unhurried; the pacing models the instruction. |
| `level13.mp3` | L13 · Five Habits to Stop | 1–5 s (reused clip) | 9.95 s | "Tell a personal story with a clear Conflict, the Action you took, and the Result. 90 seconds." | Engaging and narrative; warm, curious, leaning into the story arc. |
| `level14.mp3` | L14 · Clean Speech | 1–5 s (reused clip) | 11.23 s | "Tell a short story and land one light, relatable funny line. Warm, never mean. 60 seconds." | Light and playful; a warm smile in the voice, amused but kind on "never mean". |
| `level15.mp3` | L15 · Steady Pace | 1–5 s (reused clip) | 11.39 s | "Camera on. Breathe, follow the live coach tips, then deliver one clear boundary. 90 seconds." | Calm, firm, composed; steady breath and an assured finish on "clear boundary". |
| `level16.mp3` | L16 · Storytelling & Warm Humor | 1–5 s (reused clip) | 8.05 s | "Take a 3-second pause, then speak on the spot using the 3-2-1 rule. Stay calm and keep one solid point." | Reassuring and focused; a visible pause before "then speak", then steady encouragement. |
| `level17.mp3` | L17 · Calm Under Conflict & Pressure | 1–5 s (reused clip) | 8.20 s | "Deliver a short pitch in under a minute: Who, What, Why, Ask." | Crisp and upbeat; punchy, confident, businesslike with a lift on each element. |
| `level18.mp3` | L18 · Pitch & Full Command | 1–5 s (reused clip) | 11.15 s | "Give a full interview-style answer: strong opening, structured middle, confident close. 90 seconds." | Assured and polished; composed, proud, and encouraging — the send-off before the final level. |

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
