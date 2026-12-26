import argparse
import json
import math
import os
import re
import subprocess
import sys
import wave
from collections import Counter

import numpy as np

try:
    from faster_whisper import WhisperModel
except Exception:  # pragma: no cover - allows unit tests to stub or run pure helpers
    WhisperModel = None


BUCKET_SIZE_SEC = 5.0
MIN_RELIABLE_BUCKET_SEC = 4.0
MIN_RELIABLE_BUCKETS_FOR_STD_DEV = 2
SILENCE_THRESHOLD_RMS = 500.0
SPEECH_ACTIVE_FLOOR_DBFS = -45.0
SPEECH_ACTIVE_FLOOR_RMS = 32768.0 * (10.0 ** (SPEECH_ACTIVE_FLOOR_DBFS / 20.0))
PAUSE_MIN_DURATION_SEC = 0.4
PAUSE_SILENCE_FLOOR_DBFS = -40.0
PAUSE_SILENCE_FLOOR_RMS = 32768.0 * (10.0 ** (PAUSE_SILENCE_FLOOR_DBFS / 20.0))

AUDIO_ONLY_EXTENSIONS = {".wav", ".mp3", ".flac", ".aac", ".m4a", ".ogg", ".opus", ".wma"}

ALWAYS_FILLERS = {"um", "uh", "umm", "uhh", "uhm", "ah", "er", "erm", "hmm"}
PHRASE_FILLERS = ("you know", "sort of", "kind of", "i mean", "you see")
COMPARISON_VERBS = {
    "feel", "felt", "feels", "look", "looks", "looked", "sound", "sounds", "sounded",
    "seem", "seems", "seemed", "taste", "tastes", "smell", "smells", "act", "acts",
}
SIMILE_FOLLOWERS = {
    "a", "an", "the", "this", "that", "these", "those",
    "my", "your", "his", "her", "its", "our", "their", "him", "them", "me", "us", "to",
}
QUOTATIVE_PREV = {"i'm", "im", "he's", "she's", "they're", "we're", "it's", "was", "were", "be"}
GRAMMATICAL_DOUBLES = {"that", "had", "do", "is"}
COMMON_HYPHEN_PREFIXES = {"re", "co", "de", "un", "in", "ex", "pre", "pro", "non", "up"}


class NoAudioStreamError(RuntimeError):
    """Raised when input media contains no audio stream."""


def _is_truthy_env(name):
    return os.environ.get(name, "").strip().lower() in ("1", "true", "yes", "on")


def _is_finite_number(value):
    return (
        isinstance(value, (int, float))
        and not isinstance(value, bool)
        and math.isfinite(float(value))
    )


def rms_to_dbfs(rms):
    """Convert 16-bit signed PCM RMS amplitude (0..32768) to digital dBFS."""
    if not _is_finite_number(rms) or float(rms) <= 0.0:
        return None
    normalized = min(1.0, max(1e-6, float(rms) / 32768.0))
    return round(20.0 * math.log10(normalized), 2)


def _format_sec(value):
    if abs(value - round(value)) < 1e-2:
        return str(int(round(value)))
    return f"{value:.2f}".rstrip("0").rstrip(".")


def load_whisper_model(model_name=None, offline=None):
    """
    Initialize WhisperModel preferring locally cached files before network lookup.

    In offline mode (WHISPER_OFFLINE=true or HF_HUB_OFFLINE=true), fails explicitly
    rather than attempting to download weights.
    """
    if WhisperModel is None:
        raise RuntimeError("faster_whisper is not installed in this Python environment")

    resolved_model = model_name or os.environ.get("WHISPER_MODEL", "tiny.en")
    offline_mode = (
        offline
        if offline is not None
        else (_is_truthy_env("WHISPER_OFFLINE") or _is_truthy_env("HF_HUB_OFFLINE"))
    )
    download_root = os.environ.get("WHISPER_DOWNLOAD_ROOT") or None

    init_kwargs = {"device": "cpu", "compute_type": "int8"}
    if download_root:
        init_kwargs["download_root"] = download_root

    try:
        return WhisperModel(resolved_model, local_files_only=True, **init_kwargs)
    except Exception as local_err:
        if offline_mode:
            raise RuntimeError(
                f"Offline Whisper mode enabled and cached model '{resolved_model}' was not found locally: {local_err}"
            ) from local_err
        try:
            return WhisperModel(resolved_model, local_files_only=False, **init_kwargs)
        except Exception as online_err:
            raise RuntimeError(
                f"Failed to load Whisper model '{resolved_model}' from cache or online Hub: {online_err}"
            ) from online_err


def probe_media_streams(media_path):
    """
    Inspect audio/video streams via ffprobe so audio-only files skip cv2/mediapipe
    and video-only files degrade gracefully instead of failing hard.
    """
    cmd = [
        "ffprobe",
        "-v", "quiet",
        "-print_format", "json",
        "-show_streams",
        "-show_format",
        media_path,
    ]
    try:
        proc = subprocess.run(cmd, capture_output=True, text=True, check=False)
        if proc.returncode != 0 or not proc.stdout:
            return {
                "has_audio": None,
                "has_video": None,
                "duration": None,
                "probe_error": (proc.stderr or f"ffprobe exited with {proc.returncode}").strip(),
            }
        info = json.loads(proc.stdout)
        streams = info.get("streams") or []
        has_audio = any(s.get("codec_type") == "audio" for s in streams)
        has_video = any(
            s.get("codec_type") == "video" and not (s.get("disposition") or {}).get("attached_pic")
            for s in streams
        )
        video_stream = next(
            (s for s in streams if s.get("codec_type") == "video" and not (s.get("disposition") or {}).get("attached_pic")),
            None,
        )
        audio_stream = next((s for s in streams if s.get("codec_type") == "audio"), None)
        fps = None
        if video_stream:
            rfr = video_stream.get("avg_frame_rate") or video_stream.get("r_frame_rate") or ""
            if isinstance(rfr, str) and "/" in rfr:
                num_s, den_s = rfr.split("/", 1)
                try:
                    num_v, den_v = float(num_s), float(den_s)
                    if den_v > 0 and num_v > 0:
                        fps = round(num_v / den_v, 2)
                except ValueError:
                    pass
        bit_rate_raw = (info.get("format") or {}).get("bit_rate")
        try:
            bit_rate_bps = int(bit_rate_raw) if bit_rate_raw is not None else None
        except (TypeError, ValueError):
            bit_rate_bps = None
        sample_rate_raw = audio_stream.get("sample_rate") if audio_stream else None
        try:
            audio_sample_rate_hz = int(sample_rate_raw) if sample_rate_raw is not None else None
        except (TypeError, ValueError):
            audio_sample_rate_hz = None
        media_info = {
            "has_video_stream": has_video,
            "has_audio_stream": has_audio,
            "video_codec": video_stream.get("codec_name") if video_stream else None,
            "audio_codec": audio_stream.get("codec_name") if audio_stream else None,
            "width": video_stream.get("width") if video_stream else None,
            "height": video_stream.get("height") if video_stream else None,
            "frame_rate": fps,
            "audio_sample_rate_hz": audio_sample_rate_hz,
            "audio_channel_count": audio_stream.get("channels") if audio_stream else None,
            "bit_rate_bps": bit_rate_bps,
        }
        duration = None
        fmt_dur = (info.get("format") or {}).get("duration")
        if fmt_dur is not None:
            try:
                parsed = float(fmt_dur)
                if math.isfinite(parsed) and parsed >= 0:
                    duration = parsed
            except (TypeError, ValueError):
                pass
        if duration is None:
            for s in streams:
                s_dur = s.get("duration")
                if s_dur is not None:
                    try:
                        parsed = float(s_dur)
                        if math.isfinite(parsed) and parsed >= 0:
                            duration = parsed
                            break
                    except (TypeError, ValueError):
                        pass
        return {
            "has_audio": has_audio,
            "has_video": has_video,
            "duration": duration,
            "media_info": media_info,
            "probe_error": None,
        }
    except FileNotFoundError:
        return {
            "has_audio": None,
            "has_video": None,
            "duration": None,
            "probe_error": "ffprobe not found",
        }
    except Exception as e:
        return {
            "has_audio": None,
            "has_video": None,
            "duration": None,
            "probe_error": str(e),
        }


def _tokenize_with_punct(text):
    tokens = []
    for match in re.finditer(r"\S+", text or ""):
        raw = match.group(0)
        start, end = match.span()
        leading_match = re.match(r"^[^\w]+", raw)
        trailing_match = re.search(r"[^\w]+$", raw)
        leading = leading_match.group(0) if leading_match else ""
        trailing = trailing_match.group(0) if trailing_match else ""
        clean = re.sub(r"^[^\w]+|[^\w]+$", "", raw).lower()
        tokens.append({
            "raw": raw,
            "clean": clean,
            "leading": leading,
            "trailing": trailing,
            "start": start,
            "end": end,
            "has_pause_after": any(ch in trailing for ch in (",", ";", ":", "—", "…")) or ".." in trailing or "--" in trailing,
            "ends_sentence": any(ch in trailing for ch in (".", "!", "?")) and ".." not in trailing,
        })
    return tokens


def detect_fillers(transcript):
    """
    Context-aware filler detector.
    - Word-boundary regex for all phrase fillers (no substring false positives).
    - Inverted default for 'like', 'actually', and 'basically' (False unless genuine filler context).
    - Returns filler occurrence count, filler_token_count (actual words for WPM subtraction), and list.
    """
    if not transcript or not transcript.strip():
        return 0, 0, []

    matched_spans = []
    filler_words_detected = []
    filler_token_count = 0

    for phrase in PHRASE_FILLERS:
        pattern = re.compile(
            r"\b" + r"\s+".join(re.escape(part) for part in phrase.split()) + r"\b",
            re.IGNORECASE,
        )
        for m in pattern.finditer(transcript):
            span = m.span()
            if any(not (span[1] <= s[0] or span[0] >= s[1]) for s in matched_spans):
                continue
            matched_spans.append(span)
            filler_words_detected.append(phrase)
            filler_token_count += len(phrase.split())

    tokens = _tokenize_with_punct(transcript)

    def _in_phrase_span(tok):
        return any(not (tok["end"] <= s[0] or tok["start"] >= s[1]) for s in matched_spans)

    def _is_like_filler(idx):
        tok = tokens[idx]
        prev_tok = tokens[idx - 1] if idx > 0 else None
        next_tok = tokens[idx + 1] if idx < len(tokens) - 1 else None
        prev_clean = prev_tok["clean"] if prev_tok else ""
        next_clean = next_tok["clean"] if next_tok else ""
        prev_has_pause = bool(prev_tok and prev_tok["has_pause_after"])
        prev_ends_sentence = prev_tok is None or prev_tok["ends_sentence"]
        curr_has_comma = tok["has_pause_after"]

        # Repeated: "like like"
        if prev_clean == "like" or next_clean == "like":
            return True
        # Adjacent to hesitation/always-filler
        if prev_clean in ALWAYS_FILLERS or next_clean in ALWAYS_FILLERS:
            return True
        # Sentence-initial "Like, ..."
        if prev_ends_sentence and curr_has_comma:
            return True
        # Set off by pauses: "It was, like, really good"
        if prev_has_pause and curr_has_comma:
            return True
        # Discourse comma after non-verb/non-subject word: "So like, we left"
        if curr_has_comma and prev_clean in {"so", "and", "but", "well", "okay", "ok", "yeah", "was", "were", "i'm", "im"}:
            return True
        # Quotative / casual filler: "I'm like totally ready", "She was like so confused"
        if prev_clean in QUOTATIVE_PREV and next_clean and next_clean not in SIMILE_FOLLOWERS:
            # Exclude bare comparison ending like "I was like her" or "It is like a..."
            if next_clean not in COMPARISON_VERBS and (curr_has_comma or prev_clean in {"i'm", "im", "he's", "she's", "they're", "we're", "was", "were"}):
                return True
        # Explicit comparison verbs / similes / default -> False
        if prev_clean in COMPARISON_VERBS or next_clean in SIMILE_FOLLOWERS:
            return False
        return False

    def _is_actually_or_basically_filler(idx, target_word):
        tok = tokens[idx]
        prev_tok = tokens[idx - 1] if idx > 0 else None
        next_tok = tokens[idx + 1] if idx < len(tokens) - 1 else None
        prev_clean = prev_tok["clean"] if prev_tok else ""
        next_clean = next_tok["clean"] if next_tok else ""
        prev_has_pause = bool(prev_tok and prev_tok["has_pause_after"])
        prev_ends_sentence = prev_tok is None or prev_tok["ends_sentence"]
        curr_has_comma = tok["has_pause_after"]

        if prev_clean == target_word or next_clean == target_word:
            return True
        if prev_clean in ALWAYS_FILLERS or next_clean in ALWAYS_FILLERS:
            return True
        if prev_ends_sentence and curr_has_comma:
            return True
        if prev_has_pause and curr_has_comma:
            return True
        if prev_has_pause and (tok["ends_sentence"] or idx == len(tokens) - 1):
            return True
        return False

    for idx, tok in enumerate(tokens):
        if _in_phrase_span(tok):
            continue
        clean_word = tok["clean"]
        if clean_word in ALWAYS_FILLERS:
            filler_words_detected.append(clean_word)
            filler_token_count += 1
        elif clean_word == "like" and _is_like_filler(idx):
            filler_words_detected.append("like")
            filler_token_count += 1
        elif clean_word == "actually" and _is_actually_or_basically_filler(idx, "actually"):
            filler_words_detected.append("actually")
            filler_token_count += 1
        elif clean_word == "basically" and _is_actually_or_basically_filler(idx, "basically"):
            filler_words_detected.append("basically")
            filler_token_count += 1

    return len(filler_words_detected), filler_token_count, filler_words_detected


def detect_stutters(transcript):
    """
    Detect word repetitions across punctuation/multi-space/hyphens ('I, I', 'the-the',
    'and  and') and partial-word hyphenated stutters ('b-b-but', 'th-this'), excluding
    grammatical doubles ('that that', 'had had', 'do do', 'is is') without pause/hyphen
    and common prefixes ('re-read', 'co-op').
    """
    if not transcript or not transcript.strip():
        return 0, []

    events = []
    matched_spans = []

    def _overlaps(span):
        return any(not (span[1] <= s[0] or span[0] >= s[1]) for s in matched_spans)

    # 1. Partial-word hyphenated stutters: "b-b-but", "i-i-i", "b-but", "th-this"
    partial_pattern = re.compile(
        r"\b([A-Za-z]{1,3})(?:-\1){1,3}(?:-[A-Za-z]+)?\b|\b([A-Za-z]{1,2})-([A-Za-z]{2,})\b",
        re.IGNORECASE,
    )
    for m in partial_pattern.finditer(transcript):
        span = m.span()
        text = m.group(0)
        if m.group(1) is not None:
            matched_spans.append(span)
            events.append({"text": text, "type": "partial_repeat", "normalized": m.group(1).lower()})
        else:
            prefix = m.group(2).lower()
            rest = m.group(3).lower()
            if prefix in COMMON_HYPHEN_PREFIXES:
                continue
            if rest.startswith(prefix) and len(rest) > len(prefix):
                matched_spans.append(span)
                events.append({"text": text, "type": "partial_repeat", "normalized": prefix})

    # 2. Full-word repetitions separated by whitespace, commas, semicolons, ellipsis, or hyphens
    repeat_pattern = re.compile(
        r"\b([A-Za-z]+)((?:(?:\s*[,;:\-—]+\s*|\s*\.{2,}\s*|\s+)\1\b)+)",
        re.IGNORECASE,
    )
    for m in repeat_pattern.finditer(transcript):
        span = m.span()
        if _overlaps(span):
            continue
        word_norm = m.group(1).lower()
        rest_segment = m.group(2)
        has_pause_or_hyphen = bool(re.search(r"[,;:\-—]|\.{2,}", rest_segment))
        if word_norm in GRAMMATICAL_DOUBLES and not has_pause_or_hyphen:
            continue
        matched_spans.append(span)
        events.append({"text": m.group(0), "type": "word_repeat", "normalized": word_norm})

    return len(events), events


def sanitize_word_timestamps(raw_words, audio_duration):
    """Validate and clamp word timestamps into [0, audio_duration] with start <= end."""
    cleaned = []
    max_dur = float(audio_duration) if (_is_finite_number(audio_duration) and audio_duration > 0) else None
    for w in raw_words or []:
        word_text = str(w.get("word", "") if isinstance(w, dict) else getattr(w, "word", "")).strip()
        if not word_text:
            continue
        raw_start = w.get("start") if isinstance(w, dict) else getattr(w, "start", None)
        raw_end = w.get("end") if isinstance(w, dict) else getattr(w, "end", None)
        if not (_is_finite_number(raw_start) and _is_finite_number(raw_end)):
            continue
        start = float(raw_start)
        end = float(raw_end)
        if end < start:
            start, end = end, start
        start = max(0.0, start)
        end = max(start, end)
        if max_dur is not None:
            start = min(start, max_dur)
            end = min(end, max_dur)
        cleaned.append({
            "word": word_text,
            "start": round(start, 3),
            "end": round(end, 3),
        })
    return cleaned


def compute_pause_metrics(
    all_words,
    timeline_entries,
    audio_duration,
    chunk_duration=0.25,
    pause_threshold_sec=PAUSE_MIN_DURATION_SEC,
):
    """
    Compute pause_count, pause_ratio_percent, avg_pause_duration_seconds, and
    max_pause_duration_seconds from inter-word gaps (>= 0.4s) when >= 2 words exist,
    falling back to audio energy silence runs when words are absent.
    """
    if not _is_finite_number(audio_duration) or float(audio_duration) <= 0.0:
        return {
            "pause_count": None,
            "pause_ratio_percent": None,
            "avg_pause_duration_seconds": None,
            "max_pause_duration_seconds": None,
        }

    dur = float(audio_duration)
    pause_durations = []

    if all_words and len(all_words) >= 2:
        sorted_words = sorted(all_words, key=lambda w: (w["start"], w["end"]))
        prev_end = sorted_words[0]["end"]
        for w in sorted_words[1:]:
            gap = w["start"] - prev_end
            if gap >= pause_threshold_sec:
                pause_durations.append(gap)
            if w["end"] > prev_end:
                prev_end = w["end"]
    elif timeline_entries:
        has_speech_energy = any(float(e.get("rms", 0.0)) >= PAUSE_SILENCE_FLOOR_RMS for e in timeline_entries)
        if not has_speech_energy:
            return {
                "pause_count": None,
                "pause_ratio_percent": None,
                "avg_pause_duration_seconds": None,
                "max_pause_duration_seconds": None,
            }
        run_sec = 0.0
        for e in timeline_entries:
            if float(e.get("rms", 0.0)) < PAUSE_SILENCE_FLOOR_RMS:
                run_sec += chunk_duration
            else:
                if run_sec >= pause_threshold_sec:
                    pause_durations.append(run_sec)
                run_sec = 0.0
        if run_sec >= pause_threshold_sec:
            pause_durations.append(run_sec)
    else:
        return {
            "pause_count": None,
            "pause_ratio_percent": None,
            "avg_pause_duration_seconds": None,
            "max_pause_duration_seconds": None,
        }

    total_pause = sum(pause_durations)
    count = len(pause_durations)
    return {
        "pause_count": count,
        "pause_ratio_percent": round(min(100.0, max(0.0, (total_pause / dur) * 100.0)), 2),
        "avg_pause_duration_seconds": round(total_pause / count, 3) if count > 0 else 0.0,
        "max_pause_duration_seconds": round(max(pause_durations), 3) if count > 0 else 0.0,
    }


def compute_wpm_timeline_and_std_dev(
    all_words,
    timeline_entries,
    audio_duration,
    bucket_size=BUCKET_SIZE_SEC,
    min_reliable_bucket_sec=MIN_RELIABLE_BUCKET_SEC,
    silence_threshold=SILENCE_THRESHOLD_RMS,
):
    """
    Aggregate per-window RMS/posture/WPM and compute WPM variability.

    - Bucket labels reflect actual [start, actual_end]s rather than rounding partial tails.
    - Quiet recordings where Whisper actually transcribed words are NOT zeroed out.
    - Unmuted or voiced partial buckets (< 4.0s) report wpm=None, wpm_reliable=False.
    - Genuine silent buckets (avg_rms < silence_threshold AND 0 transcribed words) emit wpm=0.
    - wpm_std_dev requires >= 2 reliable buckets; otherwise returns None.
    """
    num_buckets = int(math.ceil(audio_duration / bucket_size)) if audio_duration > 0 else 1
    wpm_buckets = [0] * num_buckets

    for w in all_words or []:
        mid = (w["start"] + w["end"]) / 2.0
        b_idx = int(mid / bucket_size)
        if 0 <= b_idx < num_buckets:
            wpm_buckets[b_idx] += 1

    aggregated_timeline = []
    reliable_wpm_series = []

    for b_idx in range(num_buckets):
        current_bucket_start = b_idx * bucket_size
        bucket_end = current_bucket_start + bucket_size
        actual_end = min(audio_duration, bucket_end) if audio_duration > 0 else bucket_end
        actual_duration = max(0.0, actual_end - current_bucket_start) if audio_duration > 0 else 0.0

        bucket_entries = [
            e for e in (timeline_entries or []) if current_bucket_start <= e["time"] < bucket_end
        ]
        if not bucket_entries:
            continue

        avg_rms_bucket = sum(e["rms"] for e in bucket_entries) / len(bucket_entries)
        postures = [e.get("posture", "Unknown") for e in bucket_entries]
        most_common_posture = max(set(postures), key=postures.count) if postures else "Unknown"

        word_count_bucket = wpm_buckets[b_idx]
        is_muted = avg_rms_bucket < silence_threshold and word_count_bucket == 0
        is_reliable = actual_duration >= min_reliable_bucket_sec

        if is_muted:
            current_wpm = 0
        elif is_reliable and actual_duration > 0:
            current_wpm = round(word_count_bucket * (60.0 / actual_duration))
        else:
            current_wpm = None

        if is_reliable:
            reliable_wpm_series.append(current_wpm)

        entry = {
            "time": f"{_format_sec(current_bucket_start)}-{_format_sec(actual_end)}s",
            "duration_seconds": round(actual_duration, 2),
            "rms": avg_rms_bucket,
            "rms_dbfs": rms_to_dbfs(avg_rms_bucket),
            "posture": most_common_posture,
            "wpm": current_wpm,
            "wpm_reliable": is_reliable,
        }
        if current_wpm is None:
            entry["wpm_unavailable_reason"] = "insufficient_window_duration"

        aggregated_timeline.append(entry)

    reliable_bucket_count = len(reliable_wpm_series)
    wpm_std_dev = (
        float(np.std(reliable_wpm_series))
        if reliable_bucket_count >= MIN_RELIABLE_BUCKETS_FOR_STD_DEV
        else None
    )
    return aggregated_timeline, wpm_std_dev, reliable_bucket_count


def extract_audio(video_path, audio_path):
    """Extracts 16kHz mono 16-bit PCM WAV audio from media using ffmpeg."""
    parent = os.path.dirname(os.path.abspath(audio_path))
    if parent:
        os.makedirs(parent, exist_ok=True)
    command = [
        "ffmpeg",
        "-i", video_path,
        "-ac", "1",
        "-ar", "16000",
        "-vn",
        "-acodec", "pcm_s16le",
        "-y",
        audio_path,
    ]
    proc = subprocess.run(command, capture_output=True, text=True, check=False)
    if proc.returncode != 0:
        stderr_lower = (proc.stderr or "").lower()
        if (
            "does not contain any stream" in stderr_lower
            or "matches no streams" in stderr_lower
            or "output file #0 does not contain any stream" in stderr_lower
        ):
            raise NoAudioStreamError("No audio stream found in media")
        raise RuntimeError(f"FFmpeg audio extraction failed: {(proc.stderr or '').strip()[:400]}")


def _classify_head_pos(nose, l_eye, r_eye, width, height):
    if l_eye is not None and r_eye is not None and l_eye.visibility > 0.5 and r_eye.visibility > 0.5:
        eye_dx = abs((l_eye.x - r_eye.x) * width)
        eye_dy = abs((l_eye.y - r_eye.y) * height)
        if eye_dx > 1.0 and (eye_dy / eye_dx) > 0.2:
            return "tilted"
    offset_x = nose.x - 0.5
    if offset_x < -0.18:
        return "left"
    if offset_x > 0.18:
        return "right"
    if nose.y < 0.18:
        return "up"
    if nose.y > 0.72:
        return "down"
    return "centered"


def _compute_framing_score(nose, left_shoulder, right_shoulder, width, height):
    x_dev = abs(nose.x - 0.5)
    x_penalty = min(1.0, max(0.0, (x_dev - 0.08) / 0.32))
    if 0.22 <= nose.y <= 0.52:
        y_penalty = 0.0
    else:
        y_penalty = min(1.0, min(abs(nose.y - 0.22), abs(nose.y - 0.52)) / 0.30)
    sw_px = math.hypot((left_shoulder.x - right_shoulder.x) * width, (left_shoulder.y - right_shoulder.y) * height)
    sw_ratio = sw_px / float(width) if width > 0 else 0.0
    if 0.22 <= sw_ratio <= 0.65:
        size_penalty = 0.0
    elif sw_ratio < 0.22:
        size_penalty = min(1.0, (0.22 - sw_ratio) / 0.18)
    else:
        size_penalty = min(1.0, (sw_ratio - 0.65) / 0.30)
    return max(0.0, min(1.0, 1.0 - (0.40 * x_penalty + 0.35 * y_penalty + 0.25 * size_penalty)))


def _default_video_fields():
    return {
        "posture_available": False,
        "posture_score": None,
        "body_visibility_ratio": None,
        "face_visibility_ratio": None,
        "average_shoulder_slope": None,
        "average_centering_offset": None,
        "average_posture_ratio": None,
        "head_position": None,
        "framing_score": None,
        "landmark_confidence": None,
        "lighting_mean_luma": None,
        "lighting_warning": None,
        "occlusion_warning": None,
        "total_sampled_frames": 0,
        "visible_body_frames": 0,
        "visible_face_frames": 0,
        "video_error": None,
    }


def analyze_video_posture(video_path, timeline=None, has_video_stream=None):
    """
    Phase 1 posture and framing pass at ~1 fps (including fractional trailing second).
    Separates body_visibility_ratio from posture_score (computed over visible frames only).
    Skips importing cv2/mediapipe when media has no video stream.
    """
    out = _default_video_fields()
    if not video_path or not os.path.exists(video_path):
        return out

    ext = os.path.splitext(video_path)[1].lower()
    if has_video_stream is False:
        return out
    if has_video_stream is None and ext in AUDIO_ONLY_EXTENSIONS:
        return out

    try:
        import cv2
        import mediapipe as mp
    except Exception as dep_err:
        msg = f"Posture analysis skipped (dependency missing): {dep_err}"
        print(msg, file=sys.stderr)
        out["video_error"] = msg
        return out

    cap = None
    try:
        mp_pose = mp.solutions.pose
        cap = cv2.VideoCapture(video_path)
        if not cap.isOpened():
            out["video_error"] = f"Could not open video file: {video_path}"
            return out

        total_sampled_frames = 0
        visible_body_frames = 0
        visible_face_frames = 0
        scores = []
        shoulder_slopes = []
        centering_offsets = []
        posture_ratios = []
        framing_scores = []
        landmark_confs = []
        head_positions = []
        luma_values = []

        def _process_frame(pose_estimator, frame_bgr, time_sec):
            nonlocal total_sampled_frames, visible_body_frames, visible_face_frames
            height, width = frame_bgr.shape[:2]
            if height > 640 and width > 0:
                scale = 640.0 / height
                frame_bgr = cv2.resize(frame_bgr, (max(1, int(width * scale)), 640))
                height, width = frame_bgr.shape[:2]

            gray = cv2.cvtColor(frame_bgr, cv2.COLOR_BGR2GRAY)
            luma_values.append(float(np.mean(gray)))
            total_sampled_frames += 1

            results = pose_estimator.process(cv2.cvtColor(frame_bgr, cv2.COLOR_BGR2RGB))
            frame_posture = "No Detection"
            if results.pose_landmarks:
                landmarks = results.pose_landmarks.landmark
                nose = landmarks[mp_pose.PoseLandmark.NOSE]
                left_shoulder = landmarks[mp_pose.PoseLandmark.LEFT_SHOULDER]
                right_shoulder = landmarks[mp_pose.PoseLandmark.RIGHT_SHOULDER]
                l_eye = landmarks[mp_pose.PoseLandmark.LEFT_EYE]
                r_eye = landmarks[mp_pose.PoseLandmark.RIGHT_EYE]

                landmark_confs.append(
                    (float(nose.visibility) + float(left_shoulder.visibility) + float(right_shoulder.visibility)) / 3.0
                )

                if nose.visibility > 0.5:
                    visible_face_frames += 1
                    head_positions.append(_classify_head_pos(nose, l_eye, r_eye, width, height))

                if nose.visibility > 0.5 and left_shoulder.visibility > 0.5 and right_shoulder.visibility > 0.5:
                    visible_body_frames += 1
                    dx_px = (left_shoulder.x - right_shoulder.x) * width
                    dy_px = (left_shoulder.y - right_shoulder.y) * height
                    shoulder_width_px = math.hypot(dx_px, dy_px)
                    shoulder_mid_y_px = ((left_shoulder.y + right_shoulder.y) / 2.0) * height
                    neck_length_px = abs(nose.y * height - shoulder_mid_y_px)

                    posture_ratio = (neck_length_px / shoulder_width_px) if shoulder_width_px > 1e-6 else 0.0
                    shoulder_tilt = (abs(dy_px) / shoulder_width_px) if shoulder_width_px > 1e-6 else 0.0

                    if posture_ratio > 0.50:
                        frame_score = 1.0
                        frame_posture = "Regal"
                    elif posture_ratio >= 0.35:
                        frame_score = 0.85
                        frame_posture = "Good"
                    else:
                        frame_score = 0.40
                        frame_posture = "Slouch"

                    if shoulder_tilt > 0.12:
                        frame_score -= 0.1

                    frame_score = max(0.0, min(1.0, frame_score))
                    scores.append(frame_score)
                    shoulder_slopes.append(shoulder_tilt)
                    posture_ratios.append(posture_ratio)
                    centering_offsets.append(abs(nose.x - 0.5))
                    framing_scores.append(_compute_framing_score(nose, left_shoulder, right_shoulder, width, height))
                else:
                    frame_posture = "Not Visible"

            if timeline is not None:
                start_time = time_sec
                end_time = time_sec + 1.0
                for entry in timeline:
                    if start_time <= entry["time"] < end_time:
                        entry["posture"] = frame_posture

        with mp_pose.Pose(static_image_mode=True, min_detection_confidence=0.5) as pose:
            frame_count = int(cap.get(cv2.CAP_PROP_FRAME_COUNT) or 0)
            fps_raw = cap.get(cv2.CAP_PROP_FPS) or 0.0
            fps = float(fps_raw) if (fps_raw and math.isfinite(fps_raw) and fps_raw > 0.0) else 0.0
            vid_duration = (frame_count / fps) if (frame_count > 0 and fps > 0) else 0.0

            if vid_duration >= 1.0:
                last_sec = int(math.floor(vid_duration))
                sample_times = [
                    t for t in range(0, last_sec + 1)
                    if t == 0 or (vid_duration - t) >= 0.05
                ]
                print(f"Starting posture analysis for {round(vid_duration, 2)}s of video ({len(sample_times)} samples)...", file=sys.stderr)
                for sec in sample_times:
                    cap.set(cv2.CAP_PROP_POS_MSEC, sec * 1000)
                    ret, frame = cap.read()
                    if not ret:
                        break
                    _process_frame(pose, frame, float(sec))
            else:
                next_sample_sec = 0.0
                frame_idx = 0
                assumed_fps = fps if fps > 0.0 else 30.0
                while True:
                    ret, frame = cap.read()
                    if not ret:
                        break
                    pos_msec = cap.get(cv2.CAP_PROP_POS_MSEC)
                    cur_sec = (pos_msec / 1000.0) if (pos_msec and pos_msec > 0.0) else (frame_idx / assumed_fps)
                    if cur_sec >= next_sample_sec:
                        _process_frame(pose, frame, next_sample_sec)
                        next_sample_sec = math.floor(cur_sec) + 1.0
                    frame_idx += 1

        out["total_sampled_frames"] = total_sampled_frames
        out["visible_body_frames"] = visible_body_frames
        out["visible_face_frames"] = visible_face_frames

        if total_sampled_frames > 0:
            body_vis = visible_body_frames / float(total_sampled_frames)
            face_vis = visible_face_frames / float(total_sampled_frames)
            out["body_visibility_ratio"] = round(body_vis, 4)
            out["face_visibility_ratio"] = round(face_vis, 4)
            out["occlusion_warning"] = body_vis < 0.5
        if luma_values:
            mean_luma = float(np.mean(luma_values))
            out["lighting_mean_luma"] = round(mean_luma, 2)
            out["lighting_warning"] = (
                "low_light" if mean_luma < 55.0 else ("overexposed" if mean_luma > 215.0 else "ok")
            )
        if landmark_confs:
            out["landmark_confidence"] = round(float(np.mean(landmark_confs)), 4)
        if head_positions:
            out["head_position"] = Counter(head_positions).most_common(1)[0][0]
        if scores:
            out["posture_available"] = True
            out["posture_score"] = round(float(np.mean(scores)), 4)
        if shoulder_slopes:
            out["average_shoulder_slope"] = round(float(np.mean(shoulder_slopes)), 4)
        if centering_offsets:
            out["average_centering_offset"] = round(float(np.mean(centering_offsets)), 4)
        if posture_ratios:
            out["average_posture_ratio"] = round(float(np.mean(posture_ratios)), 4)
        if framing_scores:
            out["framing_score"] = round(float(np.mean(framing_scores)), 4)
    except Exception as e:
        msg = f"Posture analysis failed: {e}"
        print(msg, file=sys.stderr)
        out["video_error"] = msg
    finally:
        if cap is not None:
            try:
                cap.release()
            except Exception:
                pass

    return out


def _classify_audio_quality_worker(has_audio_stream, rms_dbfs, peak_dbfs, speech_rms_dbfs, clipping_ratio):
    if not has_audio_stream:
        return "no_stream"
    if rms_dbfs is None or peak_dbfs is None or peak_dbfs <= -90.0:
        return "silent"
    if peak_dbfs < -50.0 or (rms_dbfs < -55.0 and speech_rms_dbfs is None):
        return "noise_floor"
    if speech_rms_dbfs is None:
        return "low_level"
    if clipping_ratio is not None and clipping_ratio >= 0.01:
        return "clipping"
    return "usable_speech"


def analyze_audio(audio_path, model_path_unused, video_path=None, has_video_stream=None, media_info=None):
    """
    Transcribes audio using faster-whisper and computes speech, RMS (dBFS), pause,
    filler/stutter, audio signal quality, and optional video posture metrics.
    """
    model_name = os.environ.get("WHISPER_MODEL", "tiny.en")
    try:
        model = load_whisper_model(model_name=model_name)
        segments, info = model.transcribe(
            audio_path,
            beam_size=5,
            word_timestamps=True,
            vad_filter=True,
            vad_parameters=dict(min_silence_duration_ms=500),
        )

        transcript_parts = []
        raw_words = []
        for segment in segments:
            seg_text = (segment.text or "").strip()
            if seg_text:
                transcript_parts.append(seg_text)
            for word in (segment.words or []):
                raw_words.append({
                    "word": (word.word or "").strip(),
                    "start": word.start,
                    "end": word.end,
                })

        transcript = " ".join(transcript_parts).strip()
        detected_language = getattr(info, "language", None) if info is not None else None
        raw_lang_prob = getattr(info, "language_probability", None) if info is not None else None
        language_probability = (
            round(float(raw_lang_prob), 4) if _is_finite_number(raw_lang_prob) else None
        )
        print(f"Transcription successful using faster-whisper ({model_name} model)", file=sys.stderr)
    except Exception as e:
        raise RuntimeError(f"Whisper transcription failed: {e}") from e

    with wave.open(audio_path, "rb") as wf:
        if wf.getnchannels() != 1 or wf.getsampwidth() != 2 or wf.getcomptype() != "NONE":
            raise ValueError("Audio file must be WAV format mono 16-bit PCM.")

        frames = wf.getnframes()
        rate = wf.getframerate()
        audio_duration = (frames / float(rate)) if rate > 0 else 0.0

        chunk_size = 4000
        chunk_duration = (chunk_size / float(rate)) if rate > 0 else 0.25
        current_time = 0.0
        timeline = []
        total_sum_sq = 0.0
        total_samples = 0
        speech_sum_sq = 0.0
        speech_samples = 0
        peak_abs = 0
        clipped_samples = 0
        chunk_dbfs_values = []

        while True:
            data = wf.readframes(chunk_size)
            if len(data) == 0:
                break

            chunk_rms = 0.0
            samples = np.frombuffer(data, dtype=np.int16)
            if len(samples) > 0:
                f_samples = samples.astype(np.float64)
                abs_samples = np.abs(f_samples)
                chunk_peak = float(np.max(abs_samples))
                if chunk_peak > peak_abs:
                    peak_abs = chunk_peak
                clipped_samples += int(np.sum(abs_samples >= 32700.0))
                chunk_sum_sq = float(np.sum(f_samples ** 2))
                chunk_rms = math.sqrt(chunk_sum_sq / len(f_samples))
                c_dbfs = rms_to_dbfs(chunk_rms)
                chunk_dbfs_values.append(c_dbfs if c_dbfs is not None else -120.0)
                total_sum_sq += chunk_sum_sq
                total_samples += len(f_samples)
                if chunk_rms >= SPEECH_ACTIVE_FLOOR_RMS:
                    speech_sum_sq += chunk_sum_sq
                    speech_samples += len(f_samples)

            timeline.append({
                "time": current_time,
                "rms": float(chunk_rms),
            })
            current_time += chunk_duration

    true_rms = math.sqrt(total_sum_sq / total_samples) if total_samples > 0 else None
    speech_rms = math.sqrt(speech_sum_sq / speech_samples) if speech_samples > 0 else None
    rms_dbfs = rms_to_dbfs(true_rms)
    peak_dbfs = rms_to_dbfs(peak_abs) if peak_abs > 0 else None
    speech_rms_dbfs = rms_to_dbfs(speech_rms)
    noise_floor_dbfs = round(float(np.percentile(chunk_dbfs_values, 10)), 2) if chunk_dbfs_values else None
    snr_db = (
        round(float(speech_rms_dbfs - noise_floor_dbfs), 2)
        if speech_rms_dbfs is not None and noise_floor_dbfs is not None
        else None
    )
    clipping_ratio = round(float(clipped_samples) / float(total_samples), 5) if total_samples > 0 else None
    audio_signal_quality = _classify_audio_quality_worker(
        has_audio_stream=True,
        rms_dbfs=rms_dbfs,
        peak_dbfs=peak_dbfs,
        speech_rms_dbfs=speech_rms_dbfs,
        clipping_ratio=clipping_ratio,
    )
    audio_available = audio_signal_quality in ("usable_speech", "clipping", "low_level")
    audio_signal_diagnostics = {
        "has_audio_stream": True,
        "rms_dbfs": rms_dbfs,
        "peak_dbfs": peak_dbfs,
        "noise_floor_dbfs": noise_floor_dbfs,
        "speech_rms_dbfs": speech_rms_dbfs,
        "snr_db": snr_db,
        "clipping_ratio": clipping_ratio,
        "speech_duration_sec": round((speech_samples / float(rate)), 3) if rate > 0 else 0.0,
        "speech_ratio_percent": round(min(100.0, (speech_samples / float(total_samples)) * 100.0), 2) if total_samples > 0 else 0.0,
    }

    all_words = sanitize_word_timestamps(raw_words, audio_duration)
    filler_count, filler_token_count, filler_words_detected = detect_fillers(transcript)
    stutter_count, stutter_events = detect_stutters(transcript)
    pause_metrics = compute_pause_metrics(
        all_words, timeline, audio_duration, chunk_duration=chunk_duration
    )

    if video_path is None:
        base_no_ext = os.path.splitext(audio_path)[0]
        if base_no_ext.endswith("_extracted"):
            base_no_ext = base_no_ext[: -len("_extracted")]
        for candidate_ext in (".mp4", ".webm", ".mov", ".mkv"):
            candidate = base_no_ext + candidate_ext
            if os.path.exists(candidate):
                video_path = candidate
                break

    video_metrics = analyze_video_posture(
        video_path=video_path,
        timeline=timeline,
        has_video_stream=has_video_stream,
    )

    aggregated_timeline, wpm_std_dev, reliable_bucket_count = compute_wpm_timeline_and_std_dev(
        all_words, timeline, audio_duration
    )

    unavailable_reasons = {}
    if not audio_available:
        unavailable_reasons["audio"] = (
            f"Audio track contains only {audio_signal_quality.replace('_', ' ')} "
            f"({rms_dbfs} dBFS mean, {peak_dbfs} dBFS peak); no usable speech detected."
        )
    if not transcript:
        unavailable_reasons["transcript"] = "No spoken words transcribed"
    if rms_dbfs is None:
        unavailable_reasons["energy"] = "Audio signal is silent or empty"
    if speech_rms_dbfs is None:
        unavailable_reasons["speech_energy"] = "No speech-active audio chunks exceeded noise floor (-45 dBFS)"
    if pause_metrics["pause_ratio_percent"] is None:
        unavailable_reasons["pauses"] = "Insufficient speech/energy observations to measure pauses"
    if video_metrics.get("video_error"):
        unavailable_reasons["video"] = video_metrics["video_error"]
    elif not video_metrics["posture_available"] and video_path and has_video_stream is not False and os.path.splitext(video_path)[1].lower() not in AUDIO_ONLY_EXTENSIONS:
        unavailable_reasons["posture"] = "No frames had nose and both shoulders visible with confidence > 0.5"

    return {
        "schema_version": "4.0",
        "audio_available": audio_available,
        "audio_signal_quality": audio_signal_quality,
        "audio_signal_diagnostics": audio_signal_diagnostics,
        "media_info": media_info,
        "transcript": transcript,
        "language": detected_language,
        "language_probability": language_probability,
        "word_timestamps": all_words,
        "filler_count": filler_count,
        "filler_token_count": filler_token_count,
        "filler_words_detected": filler_words_detected,
        "stutter_count": stutter_count,
        "stutter_events": stutter_events,
        "posture_available": video_metrics["posture_available"],
        "posture_score": video_metrics["posture_score"],
        "body_visibility_ratio": video_metrics["body_visibility_ratio"],
        "face_visibility_ratio": video_metrics["face_visibility_ratio"],
        "average_shoulder_slope": video_metrics["average_shoulder_slope"],
        "average_centering_offset": video_metrics["average_centering_offset"],
        "average_posture_ratio": video_metrics["average_posture_ratio"],
        "head_position": video_metrics["head_position"],
        "framing_score": video_metrics["framing_score"],
        "landmark_confidence": video_metrics["landmark_confidence"],
        "lighting_mean_luma": video_metrics["lighting_mean_luma"],
        "lighting_warning": video_metrics["lighting_warning"],
        "occlusion_warning": video_metrics["occlusion_warning"],
        "total_sampled_frames": video_metrics["total_sampled_frames"],
        "visible_body_frames": video_metrics["visible_body_frames"],
        "visible_face_frames": video_metrics["visible_face_frames"],
        "video_error": video_metrics["video_error"],
        "average_rms": round(true_rms, 4) if true_rms is not None else None,
        "rms_dbfs": rms_dbfs,
        "peak_dbfs": peak_dbfs,
        "noise_floor_dbfs": noise_floor_dbfs,
        "snr_db": snr_db,
        "speech_rms": round(speech_rms, 4) if speech_rms is not None else None,
        "speech_rms_dbfs": speech_rms_dbfs,
        "pause_count": pause_metrics["pause_count"],
        "pause_ratio_percent": pause_metrics["pause_ratio_percent"],
        "avg_pause_duration_seconds": pause_metrics["avg_pause_duration_seconds"],
        "max_pause_duration_seconds": pause_metrics["max_pause_duration_seconds"],
        "wpm_std_dev": wpm_std_dev,
        "pace_variance_available": wpm_std_dev is not None,
        "reliable_wpm_bucket_count": reliable_bucket_count,
        "duration": audio_duration,
        "timeline": aggregated_timeline,
        "unavailable_reasons": unavailable_reasons,
    }


def _build_no_audio_result(video_path, recording_id, probe_info, reason):
    has_video = probe_info.get("has_video")
    video_metrics = analyze_video_posture(
        video_path=video_path,
        timeline=None,
        has_video_stream=has_video,
    )
    unavailable_reasons = {"audio": reason}
    if video_metrics.get("video_error"):
        unavailable_reasons["video"] = video_metrics["video_error"]
    elif has_video and not video_metrics["posture_available"]:
        unavailable_reasons["posture"] = "No frames had nose and both shoulders visible with confidence > 0.5"

    return {
        "schema_version": "4.0",
        "recording_id": recording_id,
        "status": "completed",
        "audio_available": False,
        "audio_signal_quality": "no_stream",
        "audio_signal_diagnostics": {
            "has_audio_stream": False,
            "rms_dbfs": None,
            "peak_dbfs": None,
            "noise_floor_dbfs": None,
            "speech_rms_dbfs": None,
            "snr_db": None,
            "clipping_ratio": None,
            "speech_duration_sec": 0.0,
            "speech_ratio_percent": 0.0,
        },
        "media_info": probe_info.get("media_info"),
        "transcript": "",
        "language": None,
        "language_probability": None,
        "word_timestamps": [],
        "filler_count": 0,
        "filler_token_count": 0,
        "filler_words_detected": [],
        "stutter_count": 0,
        "stutter_events": [],
        "posture_available": video_metrics["posture_available"],
        "posture_score": video_metrics["posture_score"],
        "body_visibility_ratio": video_metrics["body_visibility_ratio"],
        "face_visibility_ratio": video_metrics["face_visibility_ratio"],
        "average_shoulder_slope": video_metrics["average_shoulder_slope"],
        "average_centering_offset": video_metrics["average_centering_offset"],
        "average_posture_ratio": video_metrics["average_posture_ratio"],
        "head_position": video_metrics["head_position"],
        "framing_score": video_metrics["framing_score"],
        "landmark_confidence": video_metrics["landmark_confidence"],
        "lighting_mean_luma": video_metrics["lighting_mean_luma"],
        "lighting_warning": video_metrics["lighting_warning"],
        "occlusion_warning": video_metrics["occlusion_warning"],
        "total_sampled_frames": video_metrics["total_sampled_frames"],
        "visible_body_frames": video_metrics["visible_body_frames"],
        "visible_face_frames": video_metrics["visible_face_frames"],
        "video_error": video_metrics["video_error"],
        "average_rms": None,
        "rms_dbfs": None,
        "speech_rms": None,
        "speech_rms_dbfs": None,
        "pause_count": None,
        "pause_ratio_percent": None,
        "avg_pause_duration_seconds": None,
        "max_pause_duration_seconds": None,
        "wpm_std_dev": None,
        "pace_variance_available": False,
        "reliable_wpm_bucket_count": 0,
        "duration": probe_info.get("duration") or 0.0,
        "timeline": [],
        "unavailable_reasons": unavailable_reasons,
    }


def _emit_fatal_error(message, code="worker_error"):
    print(json.dumps({"error": str(message), "code": code, "status": "failed"}), file=sys.stderr)
    sys.exit(1)


def main(argv=None):
    parser = argparse.ArgumentParser(
        description="Speech, pause, filler, and Phase 1 posture analysis worker (v3.0)"
    )
    parser.add_argument("media_path", help="Path to input audio or video file")
    parser.add_argument("recording_id", help="Recording identifier")
    parser.add_argument(
        "--keep-wav",
        dest="keep_wav",
        default=None,
        help="Keep extracted 16kHz mono PCM WAV at this path for downstream reuse",
    )
    args = parser.parse_args(argv)

    video_path = args.media_path
    recording_id = args.recording_id
    keep_wav_path = args.keep_wav

    if not os.path.exists(video_path):
        _emit_fatal_error(f"Media file not found: {video_path}", code="file_not_found")

    audio_path = keep_wav_path if keep_wav_path else (os.path.splitext(video_path)[0] + "_extracted.wav")
    extracted_wav_created = False

    try:
        probe_info = probe_media_streams(video_path)
        if probe_info.get("has_audio") is False:
            results = _build_no_audio_result(
                video_path,
                recording_id,
                probe_info,
                reason="No audio stream found in media",
            )
            if keep_wav_path:
                results["extracted_wav_path"] = None
            print(json.dumps(results))
            return

        try:
            extract_audio(video_path, audio_path)
            extracted_wav_created = True
        except NoAudioStreamError as no_audio_err:
            results = _build_no_audio_result(
                video_path,
                recording_id,
                probe_info,
                reason=str(no_audio_err),
            )
            if keep_wav_path:
                results["extracted_wav_path"] = None
            print(json.dumps(results))
            return

        results = analyze_audio(
            audio_path,
            None,
            video_path=video_path,
            has_video_stream=probe_info.get("has_video"),
            media_info=probe_info.get("media_info"),
        )
        results["recording_id"] = recording_id
        results["status"] = "completed"
        if keep_wav_path:
            results["extracted_wav_path"] = audio_path

        print(json.dumps(results))

    except Exception as e:
        _emit_fatal_error(e, code="analysis_failed")
    finally:
        if not keep_wav_path and extracted_wav_created and os.path.exists(audio_path):
            try:
                os.remove(audio_path)
            except OSError:
                pass


if __name__ == "__main__":
    main()
