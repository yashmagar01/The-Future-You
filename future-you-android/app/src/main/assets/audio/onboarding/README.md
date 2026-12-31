# Onboarding voice clips

Kivo's onboarding narration lives here as pre-rendered, bundled clips. The app reads the
catalog paths in `presentation/onboarding/OnboardingBeat.kt` and plays them through the shared
`KivoAudioManager`; a missing file is a silent no-op (no crash and no synthesized fallback).

Full script, exact spoken lines, durations, and tone directions: `docs/KIVO_AUDIO_SCRIPT.md`.

| File | Beat(s) | Vibe |
| --- | --- | --- |
| `welcome.mp3` | Welcome | Warm, inviting |
| `reality_check.mp3` | Reality check | Calm, honest, steady |
| `disappointed.mp3` | Missed opportunities | Disappointed but caring, reflective |
| `empathy.mp3` | Comforting hope | Soft, empathetic, reassuring |
| `excited.mp3` | Excited pathway, Meet your Future You | Bright, motivational |
| `commit.mp3` | Your plan is ready | Encouraging, committed |

Format: **mono**, 44.1 kHz, 64 kbps MP3, normalized around −16 LUFS, 1–5 seconds each.
