import sys
import os
import json
import subprocess
import wave
import math
import numpy as np
import re
from faster_whisper import WhisperModel


BUCKET_SIZE_SEC = 5.0
MIN_RELIABLE_BUCKET_SEC = 4.0
MIN_RELIABLE_BUCKETS_FOR_STD_DEV = 2
SILENCE_THRESHOLD_RMS = 500


def _is_truthy_env(name):
    return os.environ.get(name, "").strip().lower() in ("1", "true", "yes", "on")


def load_whisper_model(model_name=None, offline=None):
    """
    Initialize WhisperModel preferring locally cached files before network lookup.

    In offline mode (WHISPER_OFFLINE=true or HF_HUB_OFFLINE=true), fails explicitly
    rather than attempting to download weights.
    """
    resolved_model = model_name or os.environ.get("WHISPER_MODEL", "tiny.en")
    offline_mode = offline if offline is not None else (_is_truthy_env("WHISPER_OFFLINE") or _is_truthy_env("HF_HUB_OFFLINE"))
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

    Trailing or short unmuted buckets (< 4.0s) are explicitly marked unavailable
    (wpm=None, wpm_reliable=False) rather than displaying 5s-normalized estimates.
    Genuine silent windows (avg_rms < silence_threshold) still emit wpm=0.
    wpm_std_dev requires at least 2 reliable buckets; otherwise returns None (unavailable)
    so insufficient observations are never confused with zero variance.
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
        actual_duration = (
            max(0.0, min(audio_duration, bucket_end) - current_bucket_start)
            if audio_duration > 0
            else 0.0
        )

        bucket_entries = [
            e for e in (timeline_entries or []) if current_bucket_start <= e["time"] < bucket_end
        ]
        if not bucket_entries:
            continue

        avg_rms_bucket = sum(e["rms"] for e in bucket_entries) / len(bucket_entries)
        postures = [e.get("posture", "Unknown") for e in bucket_entries]
        most_common_posture = max(set(postures), key=postures.count) if postures else "Unknown"

        is_muted = avg_rms_bucket < silence_threshold
        is_reliable = actual_duration >= min_reliable_bucket_sec

        if is_muted:
            current_wpm = 0
        elif is_reliable and actual_duration > 0:
            current_wpm = round(wpm_buckets[b_idx] * (60.0 / actual_duration))
        else:
            current_wpm = None

        if is_reliable:
            reliable_wpm_series.append(current_wpm)

        entry = {
            "time": f"{int(current_bucket_start)}-{int(bucket_end)}s",
            "duration_seconds": round(actual_duration, 2),
            "rms": avg_rms_bucket,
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
    """Extracts audio from video using ffmpeg."""
    command = [
        'ffmpeg',
        '-i', video_path,
        '-ac', '1',
        '-ar', '16000',
        '-vn', # No video
        '-y',  # Overwrite
        audio_path
    ]
    subprocess.run(command, check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)


def analyze_audio(audio_path, model_path_unused, video_path=None):
    """
    Transcribes audio using faster-whisper (CTranslate2 port of OpenAI Whisper)
    and performs comprehensive speech analysis.
    
    faster-whisper is a reimplementation of OpenAI's Whisper using CTranslate2,
    which is up to 4x faster than the original while using less memory.
    """
    
    # 1. Run Whisper Transcription
    model_name = os.environ.get("WHISPER_MODEL", "tiny.en")
    try:
        model = load_whisper_model(model_name=model_name)
        
        # Prompt helps Whisper recognize filler words accurately
        prompt_text = "Umm, uh, like, I mean, sort of, you know..."
        
        segments, info = model.transcribe(
            audio_path, 
            beam_size=5, 
            initial_prompt=prompt_text,
            word_timestamps=True,
            vad_filter=True,
            vad_parameters=dict(min_silence_duration_ms=500)
        )
        
        # Collect results
        transcript = ""
        all_words = []
        
        for segment in segments:
            transcript += segment.text + " "
            for word in (segment.words or []):
                all_words.append({
                    "word": word.word.strip(),
                    "start": word.start,
                    "end": word.end
                })
                
        transcript = transcript.strip()
        print(f"Transcription successful using faster-whisper ({model_name} model)", file=sys.stderr)
        
    except Exception as e:
        print(json.dumps({"error": f"Whisper transcription failed: {e}"}))
        sys.exit(1)

    # 2. Signal Processing (RMS) & Timeline Generation
    wf = wave.open(audio_path, "rb")
    if wf.getnchannels() != 1 or wf.getsampwidth() != 2 or wf.getcomptype() != "NONE":
        print(json.dumps({"error": "Audio file must be WAV format mono PCM."}))
        sys.exit(1)
        
    frames = wf.getnframes()
    rate = wf.getframerate()
    audio_duration = frames / float(rate)
    
    rms_values = []
    timeline = []
    
    chunk_size = 4000
    frame_rate = wf.getframerate()
    chunk_duration = chunk_size / float(frame_rate)
    current_time = 0.0
    
    while True:
        data = wf.readframes(chunk_size)
        if len(data) == 0:
            break
            
        chunk_rms = 0
        try:
            samples = np.frombuffer(data, dtype=np.int16)
            if len(samples) > 0:
                chunk_rms = np.sqrt(np.mean(samples.astype(np.float64)**2))
                rms_values.append(chunk_rms)
        except Exception:
            pass
            
        timeline.append({
            "time": current_time,
            "rms": float(chunk_rms)
        })
        current_time += chunk_duration
        
    wf.close()
    
    avg_rms = sum(rms_values) / len(rms_values) if rms_values else 0

    # 4. Context-Aware Filler & Stutter Analysis
    filler_count = 0
    filler_words_detected = []
    
    # Define fillers with context rules
    # Format: (word/phrase, is_always_filler, context_check_fn)
    def is_like_filler(words, idx):
        """'Like' is a filler when NOT used for comparison (like X) or simile (looks like)"""
        if idx == 0:
            return True  # Starting sentence with 'like' is usually filler
        prev_word = words[idx-1].lower() if idx > 0 else ""
        next_word = words[idx+1].lower() if idx < len(words)-1 else ""
        # Comparison patterns: "feel like", "looks like", "sounds like", "is like", "was like"
        comparison_verbs = {"feel", "felt", "feels", "look", "looks", "looked", "sound", "sounds", 
                          "seem", "seems", "seemed", "is", "was", "were", "am", "be", "been", 
                          "taste", "tastes", "smell", "smells", "act", "acts"}
        if prev_word in comparison_verbs:
            return False  # "looks like" = legitimate
        # Check for "like a" or "like the" patterns (similes)
        if next_word in {"a", "an", "the", "this", "that", "my", "your", "his", "her"}:
            return False  # "like a dog" = simile, not filler
        return True  # Default: treat as filler
    
    def is_actually_filler(words, idx):
        """'Actually' is filler when not emphasizing a correction"""
        if idx == 0:
            return True  # Starting with "actually" is often filler
        prev_word = words[idx-1].lower() if idx > 0 else ""
        # If preceded by "but", "well", "no" - it's emphasizing correction
        if prev_word in {"but", "well", "no", "not", "however"}:
            return False
        return True
    
    def is_basically_filler(words, idx):
        """'Basically' is filler unless explaining a concept"""
        next_word = words[idx+1].lower() if idx < len(words)-1 else ""
        # If followed by ",", it's likely filler
        if next_word.startswith(",") or next_word == "":
            return True
        return False  # Give benefit of doubt for explanations
    
    # Always-filler words (no context needed)
    always_fillers = {"um", "uh", "umm", "uhh", "er", "erm", "hmm"}
    
    # Phrase fillers (check as bigrams/trigrams)
    phrase_fillers = {"you know", "sort of", "kind of", "i mean", "you see"}
    
    words_list = transcript.split()
    transcript_lower = transcript.lower()
    
    # Count phrase fillers first
    for phrase in phrase_fillers:
        count = transcript_lower.count(phrase)
        filler_count += count
        if count > 0:
            filler_words_detected.extend([phrase] * count)
    
    # Count single-word fillers with context
    for idx, word in enumerate(words_list):
        clean_word = re.sub(r'[^\w\s]', '', word).lower()
        
        if clean_word in always_fillers:
            filler_count += 1
            filler_words_detected.append(clean_word)
        elif clean_word == "like" and is_like_filler(words_list, idx):
            filler_count += 1
            filler_words_detected.append("like")
        elif clean_word == "actually" and is_actually_filler(words_list, idx):
            filler_count += 1
            filler_words_detected.append("actually")
        elif clean_word == "basically" and is_basically_filler(words_list, idx):
            filler_count += 1
            filler_words_detected.append("basically")
            
    stutter_count = 0
    try:
        stutters = re.findall(r"\b(\w+)( \1\b)+", transcript, re.IGNORECASE)
        stutter_count = len(stutters)
    except Exception:
        pass

    # 5. Posture Analysis
    posture_available = False
    posture_score = None
    avg_slope = None
    avg_offset = None
    avg_posture_ratio = None
    
    # Use explicit video_path when provided; otherwise check sibling .mp4/.webm if it exists
    if video_path is None:
        base_no_ext = os.path.splitext(audio_path)[0]
        if base_no_ext.endswith("_extracted"):
            base_no_ext = base_no_ext[:-len("_extracted")]
        for candidate_ext in (".mp4", ".webm", ".mov", ".mkv"):
            candidate = base_no_ext + candidate_ext
            if os.path.exists(candidate):
                video_path = candidate
                break

    def _analyze_pose_frame(pose_estimator, mp_pose_module, frame_bgr, time_sec, scores, shoulder_slopes, centering_offsets, posture_ratios):
        height, width = frame_bgr.shape[:2]
        if height > 640:
            scale = 640 / height
            new_width = int(width * scale)
            frame_bgr = cv2.resize(frame_bgr, (new_width, 640))

        results = pose_estimator.process(cv2.cvtColor(frame_bgr, cv2.COLOR_BGR2RGB))
        frame_posture = "No Detection"
        if results.pose_landmarks:
            landmarks = results.pose_landmarks.landmark
            nose = landmarks[mp_pose_module.PoseLandmark.NOSE]
            left_shoulder = landmarks[mp_pose_module.PoseLandmark.LEFT_SHOULDER]
            right_shoulder = landmarks[mp_pose_module.PoseLandmark.RIGHT_SHOULDER]

            if (nose.visibility > 0.5 and
                left_shoulder.visibility > 0.5 and
                right_shoulder.visibility > 0.5):
                shoulder_mid_y = (left_shoulder.y + right_shoulder.y) / 2
                shoulder_width = math.sqrt((left_shoulder.x - right_shoulder.x)**2 + (left_shoulder.y - right_shoulder.y)**2)
                neck_length = abs(nose.y - shoulder_mid_y)
                posture_ratio = neck_length / shoulder_width if shoulder_width > 0 else 0
                shoulder_tilt = abs(left_shoulder.y - right_shoulder.y)

                if posture_ratio > 0.50:
                    frame_score = 1.0
                    frame_posture = "Regal"
                elif posture_ratio >= 0.35:
                    frame_score = 0.85
                    frame_posture = "Good"
                else:
                    frame_score = 0.40
                    frame_posture = "Slouch"

                if shoulder_tilt > 0.05:
                    frame_score -= 0.1

                frame_score = max(0.0, min(1.0, frame_score))
                scores.append(frame_score)
                shoulder_slopes.append(shoulder_tilt)
                posture_ratios.append(posture_ratio)
                centering_offsets.append(abs(nose.x - 0.5))
            else:
                frame_posture = "Not Visible"

        start_time = time_sec
        end_time = time_sec + 1
        for entry in timeline:
            if start_time <= entry["time"] < end_time:
                entry["posture"] = frame_posture

    if video_path and os.path.exists(video_path):
        try:
            import cv2
            import mediapipe as mp

            mp_pose = mp.solutions.pose
            cap = cv2.VideoCapture(video_path)
            if cap.isOpened():
                with mp_pose.Pose(static_image_mode=True, min_detection_confidence=0.5) as pose:
                    frame_count = int(cap.get(cv2.CAP_PROP_FRAME_COUNT) or 0)
                    fps_raw = cap.get(cv2.CAP_PROP_FPS) or 0.0
                    fps = float(fps_raw) if fps_raw and not math.isnan(fps_raw) and fps_raw > 0 else 0.0
                    vid_duration = (frame_count / fps) if (frame_count > 0 and fps > 0) else 0.0

                    scores = []
                    shoulder_slopes = []
                    centering_offsets = []
                    posture_ratios = []

                    if vid_duration >= 1.0:
                        print(f"Starting posture analysis for {int(vid_duration)} seconds of video...", file=sys.stderr)
                        for i in range(0, int(vid_duration)):
                            cap.set(cv2.CAP_PROP_POS_MSEC, i * 1000)
                            ret, frame = cap.read()
                            if not ret:
                                break
                            if i % 10 == 0:
                                print(f"Posture Analysis: {i}/{int(vid_duration)} sec...", file=sys.stderr)
                            _analyze_pose_frame(pose, mp_pose, frame, i, scores, shoulder_slopes, centering_offsets, posture_ratios)
                    else:
                        # Sequential fallback for WebM/streams lacking container duration/FPS headers
                        next_sample_sec = 0
                        frame_idx = 0
                        assumed_fps = fps if fps > 0 else 30.0
                        while True:
                            ret, frame = cap.read()
                            if not ret:
                                break
                            pos_msec = cap.get(cv2.CAP_PROP_POS_MSEC)
                            cur_sec = (pos_msec / 1000.0) if (pos_msec and pos_msec > 0) else (frame_idx / assumed_fps)
                            if cur_sec >= next_sample_sec:
                                _analyze_pose_frame(pose, mp_pose, frame, next_sample_sec, scores, shoulder_slopes, centering_offsets, posture_ratios)
                                next_sample_sec = int(cur_sec) + 1
                            frame_idx += 1

                if scores:
                    posture_available = True
                    posture_score = sum(scores) / len(scores)
                if shoulder_slopes:
                    avg_slope = sum(shoulder_slopes) / len(shoulder_slopes)
                if centering_offsets:
                    avg_offset = sum(centering_offsets) / len(centering_offsets)
                if posture_ratios:
                    avg_posture_ratio = sum(posture_ratios) / len(posture_ratios)
            cap.release()
        except Exception as e:
            if "No module named" in str(e) or "mediapipe" in str(e).lower():
                print(f"Posture analysis skipped (Dependency missing): {e}", file=sys.stderr)
            else:
                print(f"Posture analysis failed: {e}", file=sys.stderr)

    # 6. WPM & Timeline Aggregation (tail-safe availability + genuine silence preservation)
    aggregated_timeline, wpm_std_dev, reliable_bucket_count = compute_wpm_timeline_and_std_dev(
        all_words, timeline, audio_duration
    )

    return {
        "transcript": transcript,
        "word_timestamps": all_words,
        "filler_count": filler_count,
        "filler_words_detected": filler_words_detected,  # List of detected fillers
        "stutter_count": stutter_count,
        "posture_available": posture_available,
        "posture_score": posture_score,
        "average_shoulder_slope": avg_slope,
        "average_centering_offset": avg_offset,
        "average_posture_ratio": avg_posture_ratio,
        "average_rms": avg_rms,
        "wpm_std_dev": wpm_std_dev,
        "pace_variance_available": wpm_std_dev is not None,
        "reliable_wpm_bucket_count": reliable_bucket_count,
        "duration": audio_duration,
        "timeline": aggregated_timeline
    }

def main():
    if len(sys.argv) < 3:
        print(json.dumps({"error": "Usage: python worker_whisper.py <media_path> <recording_id>"}), file=sys.stderr)
        sys.exit(1)

    video_path = sys.argv[1]
    recording_id = sys.argv[2]
    
    # Distinct temp audio path so non-.mp4 inputs (.webm, .m4a, .wav) never collide
    audio_path = os.path.splitext(video_path)[0] + "_extracted.wav"
    
    try:
        extract_audio(video_path, audio_path)
        results = analyze_audio(audio_path, None, video_path=video_path)
        
        # Add metadata
        results["recording_id"] = recording_id
        results["status"] = "completed"
        
        # Output JSON to stdout
        print(json.dumps(results))
        
    except Exception as e:
        print(json.dumps({"error": str(e), "status": "failed"}), file=sys.stderr)
        sys.exit(1)
    finally:
        if os.path.exists(audio_path):
            os.remove(audio_path)

if __name__ == "__main__":
    main()
