# Onboarding voice clips

Noor's onboarding narration lives here. The app reads the catalog paths in
`presentation/onboarding/OnboardingBeat.kt`; any missing file is a silent no-op (and the
"Tap to hear" pill falls back to on-device TTS until the clip exists).

Drop compressed clips with these exact file names:

| File | Beat | Suggested vibe |
| --- | --- | --- |
| `01-welcome.ogg` | Welcome | warm, inviting |
| `02-reality-check.ogg` | Reality check | calm, honest, steady |
| `03-cost-of-silence.ogg` | Cost of silence | low, reflective |
| `04-not-your-fault.ogg` | It's not your fault | warm, comforting |
| `05-imagine.ogg` | Imagine stepping up | bright, motivational |
| `06-meet-future-you.ogg` | Meet The Future You | friendly welcome |
| `07-your-plan.ogg` | Plan ready | celebratory |

Format target: **mono**, 24–48 kbps Ogg/Opus (or 48–64 kbps mono MP3), 8–15 seconds each
(≈ 30–150 KB per clip), normalised around -16 LUFS. Keep the total folder under ~1 MB.
