# Reflections AI Human Evaluation Rubric (v1.0)

Subjective human ratings are **not** absolute ground truth. Before comparing model scores against human scores, compute inter-rater agreement (ICC or Krippendorff's alpha) across at least two independent raters.

## Rating Anchors (0–100)

| Dimension | 0–39 (Needs foundational work) | 40–69 (Developing) | 70–84 (Strong) | 85–100 (Exemplary) |
|---|---|---|---|---|
| **Clarity** | Frequently unclear, mumbled, or hard to follow. | Generally understandable with occasional slurring, ambiguity, or filler overload. | Clear articulation, minimal distracting fillers, easy to follow. | Crisp articulation, purposeful phrasing, effortless comprehension. |
| **Pacing** | Rushed (>190 WPM) or overly halting (<85 WPM) with disruptive pauses. | Slightly fast/slow or uneven cadence with noticeable hesitations. | Comfortable cadence (~120–160 WPM) with purposeful pauses. | Dynamic, deliberate pacing matched to meaning. |
| **Visual Presence & Posture** | Heavily occluded, off-center, or disengaged framing. | Visible face/shoulders with minor framing, tilt, or posture drift. | Centered, level shoulders, upright posture, stable framing. | Natural, grounded presence with expressive, controlled framing. |
| **Tone (Text Sentiment / Expression)** | Flat or mismatched to prompt intent. | Some variation; occasionally monotone or abrupt. | Warm, coherent expression aligned with prompt. | Engaging, authentic, well-modulated delivery. |
| **Overall** | Communication goal not met due to major delivery or signal issues. | Goal partially met; clear next coaching priority. | Goal met effectively with minor polish items. | Exceptionally effective, natural communication. |

## Mandatory Annotation Rules

1. **Silent / Noise-Floor Clips:** Mark `expect_audio_usable: false` and leave `transcript`, `wpm`, `pitch_mean_hz`, and `hnr_db` empty/`null`. Verify the pipeline returns `overallScore: null`, `energyScore: null`, and `audio_signal_quality: "silent"` or `"noise_floor"`.
2. **Word Timestamps:** Record `start` and `end` in seconds from the start of the media file.
3. **Fillers & Stutters:** Mark lexical fillers (`um`, `uh`, `like`, `you know`, etc.) and audible repetitions separately.
4. **Pauses:** Mark non-speech gaps ≥ 0.40s between consecutive spoken words.
5. **Posture Rating (1–5):** 1 = severely slumped/occluded, 3 = neutral/acceptable, 5 = upright, level, centered.
6. **Privacy:** Never commit personal videos, audio, or identifiable transcripts into Git. Store local media only under `backend/benchmarks/private/`.
