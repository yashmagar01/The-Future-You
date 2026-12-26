"""
Main Orchestrator for The Future You AI Engine (v3.0)
Entry point for Node.js to call via child_process.spawn.

Usage:
    python main.py --video ./path/to/video.mp4 [--audio-wav ./path/to/audio.wav]
                   [--transcript-file ./path/to/transcript.txt] [--sentiment 72]
                   [--prompt "Prompt text"]

Output:
    Single JSON object to stdout with schema_version "3.0"
"""

import argparse
import json
import logging
import math
import os
import subprocess
import sys
import tempfile
from typing import Any, Dict, Optional

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s - %(levelname)s - %(message)s",
    stream=sys.stderr,
)

logging.info("Initializing AI Engine v3.0 modules...")
from audio_analysis import analyze_audio
from fusion import analyze_fusion
from text_analysis import COHERENCE_METRIC_NOTE, calculate_coherence
from video_analysis import analyze_video

SCHEMA_VERSION = "4.0"

ANALYSIS_NOTES = [
    "Digital audio loudness is reported in dBFS, which depends on microphone gain and AGC (not dB SPL).",
    "HNR (dB) measures acoustic periodicity vs noise; it is not a speaker confidence score.",
    COHERENCE_METRIC_NOTE,
    "Multimodal consistency is experimental and non-diagnostic; cross-signal differences are normal.",
]


def _is_finite_number(value: Any) -> bool:
    return (
        isinstance(value, (int, float))
        and not isinstance(value, bool)
        and math.isfinite(float(value))
    )


def cleanup(file_path: Optional[str]) -> None:
    """Safely delete a temporary file."""
    try:
        if file_path and os.path.exists(file_path):
            os.unlink(file_path)
    except Exception as e:
        logging.warning("Failed to cleanup %s: %s", file_path, e)


def extract_audio(video_path: str) -> Optional[str]:
    """
    Extract 16kHz mono 16-bit PCM WAV audio from video using ffmpeg.
    Deletes the temporary WAV on any failure to avoid leaking disk files.
    """
    fd, audio_path = tempfile.mkstemp(suffix=".wav")
    os.close(fd)

    try:
        result = subprocess.run(
            [
                "ffmpeg", "-y",
                "-i", video_path,
                "-vn",
                "-ar", "16000",
                "-ac", "1",
                "-acodec", "pcm_s16le",
                audio_path,
            ],
            capture_output=True,
            text=True,
        )

        if result.returncode != 0:
            logging.error("FFmpeg error: %s", result.stderr)
            cleanup(audio_path)
            return None

        return audio_path

    except FileNotFoundError:
        logging.error("FFmpeg not found. Please install FFmpeg.")
        cleanup(audio_path)
        return None
    except Exception as e:
        logging.error("Error extracting audio: %s", e)
        cleanup(audio_path)
        return None


def run_analysis(
    video_path: str,
    transcript: Optional[str] = None,
    text_sentiment: Optional[float] = None,
    audio_wav_path: Optional[str] = None,
    prompt: Optional[str] = None,
) -> Dict[str, Any]:
    """
    Run the full multimodal analysis pipeline.
    When audio_wav_path is supplied and exists, reuses it directly without invoking FFmpeg
    and does NOT delete it (the caller owns cleanup).
    """
    unavailable_reasons: Dict[str, str] = {}
    result: Dict[str, Any] = {
        "schema_version": SCHEMA_VERSION,
        "vocal": {},
        "kinematic": {},
        "coherence": {},
        "fusion": {},
        "unavailable_reasons": unavailable_reasons,
        "analysis_notes": list(ANALYSIS_NOTES),
    }

    audio_path: Optional[str] = None
    owns_audio_wav = False

    try:
        # 1. Reuse provided WAV or extract from video
        if audio_wav_path and os.path.exists(audio_wav_path):
            logging.info("Reusing pre-extracted WAV audio: %s", audio_wav_path)
            audio_path = audio_wav_path
            owns_audio_wav = False
        elif audio_wav_path:
            logging.warning("Provided --audio-wav does not exist; falling back to FFmpeg extraction: %s", audio_wav_path)
            audio_path = extract_audio(video_path)
            owns_audio_wav = audio_path is not None
        else:
            logging.info("Extracting audio from video...")
            audio_path = extract_audio(video_path)
            owns_audio_wav = audio_path is not None

        # 2. Audio/Vocal Analysis
        if audio_path and os.path.exists(audio_path):
            logging.info("Running audio analysis...")
            result["vocal"] = analyze_audio(audio_path)
            vocal_reasons = result["vocal"].get("unavailable_reasons") if isinstance(result["vocal"], dict) else None
            if isinstance(vocal_reasons, dict):
                for key, reason in vocal_reasons.items():
                    unavailable_reasons[f"vocal.{key}"] = str(reason)
            elif isinstance(result["vocal"], dict) and result["vocal"].get("error"):
                unavailable_reasons["vocal"] = str(result["vocal"]["error"])
        else:
            logging.warning("Audio extraction failed, skipping vocal analysis")
            result["vocal"] = {
                "audio_available": False,
                "error": "Audio extraction failed",
                "unavailable_reasons": {"audio": "Audio extraction failed"},
            }
            unavailable_reasons["vocal"] = "Audio extraction failed"

        # 3. Video/Kinematic Analysis
        logging.info("Running video analysis...")
        result["kinematic"] = analyze_video(video_path)
        kin_reasons = result["kinematic"].get("unavailable_reasons") if isinstance(result["kinematic"], dict) else None
        if isinstance(kin_reasons, dict):
            for key, reason in kin_reasons.items():
                unavailable_reasons[f"kinematic.{key}"] = str(reason)
        elif isinstance(result["kinematic"], dict) and result["kinematic"].get("error"):
            unavailable_reasons["kinematic"] = str(result["kinematic"]["error"])

        # 4. Text Coherence & Optional Response Relevance
        clean_transcript = (transcript or "").strip()
        if clean_transcript:
            logging.info("Running coherence analysis...")
            result["coherence"] = calculate_coherence(clean_transcript, prompt=prompt)
            if result["coherence"].get("unavailable_reason"):
                unavailable_reasons["coherence"] = str(result["coherence"]["unavailable_reason"])
            if result["coherence"].get("response_relevance_unavailable_reason"):
                unavailable_reasons["response_relevance"] = str(
                    result["coherence"]["response_relevance_unavailable_reason"]
                )
        else:
            reason = "No transcript provided for coherence analysis"
            result["coherence"] = {
                "flow_score": None,
                "coherence_timeline": [],
                "sentence_count": 0,
                "avg_sentence_length_words": None,
                "lexical_diversity_ttr": None,
                "response_relevance": None,
                "coherence_metric_note": COHERENCE_METRIC_NOTE,
                "unavailable_reason": reason,
            }
            unavailable_reasons["coherence"] = reason

        # 5. Experimental Multimodal Consistency (strictly gate vocal signals on usable audio!)
        vocal = result["vocal"] if isinstance(result.get("vocal"), dict) else {}
        vocal_quality = vocal.get("audio_signal_quality")
        vocal_usable = (
            vocal.get("audio_available") is True
            and vocal_quality not in ("no_stream", "silent", "noise_floor")
            and "error" not in vocal
        )
        kinematic = (
            result["kinematic"]
            if isinstance(result.get("kinematic"), dict) and "error" not in result["kinematic"]
            else {}
        )

        fusion_input: Dict[str, float] = {}
        if vocal_usable:
            pitch_std = vocal.get("pitch_std_hz", vocal.get("pitch_var"))
            if _is_finite_number(pitch_std):
                fusion_input["pitch_std_hz"] = float(pitch_std)

            hnr_db = vocal.get("hnr_db", vocal.get("hnr_mean"))
            if _is_finite_number(hnr_db):
                fusion_input["hnr_db"] = float(hnr_db)

        if _is_finite_number(text_sentiment) and bool(clean_transcript):
            fusion_input["text_sentiment"] = float(text_sentiment)

        frames_processed = kinematic.get("frames_processed", 0)
        posture_index = kinematic.get("posture_index")
        if (
            _is_finite_number(frames_processed)
            and float(frames_processed) > 0
            and _is_finite_number(posture_index)
        ):
            fusion_input["posture_index"] = float(posture_index)

        result["extraction_diagnostics"] = {
            "schema_version": SCHEMA_VERSION,
            "audio_signal_quality": vocal_quality or ("unknown" if vocal else "no_stream"),
            "audio_available": vocal_usable,
            "sampled_frame_count": int(frames_processed) if _is_finite_number(frames_processed) else 0,
            "models": {
                "audio": "praat-parselmouth + librosa",
                "video": "mediapipe_pose",
                "coherence": "sentence-transformers/all-MiniLM-L6-v2",
            },
        }

        logging.info("Running experimental multimodal consistency summary...")
        result["fusion"] = analyze_fusion(fusion_input)
        if result["fusion"].get("unavailable_reason"):
            unavailable_reasons["fusion"] = str(result["fusion"]["unavailable_reason"])

        logging.info("Analysis complete!")

    except Exception as e:
        logging.error("Error in analysis pipeline: %s", e)
        result["error"] = str(e)
        unavailable_reasons["pipeline"] = str(e)

    finally:
        if owns_audio_wav:
            cleanup(audio_path)

    return result


def main() -> None:
    parser = argparse.ArgumentParser(
        description="AI Engine v3.0 for The Future You - Multimodal Analysis"
    )
    parser.add_argument(
        "--video",
        required=True,
        help="Path to the video file to analyze",
    )
    parser.add_argument(
        "--audio-wav",
        default=None,
        help="Optional pre-extracted 16kHz mono PCM WAV to reuse (skips FFmpeg extraction)",
    )
    parser.add_argument(
        "--transcript",
        default="",
        help="Pre-transcribed text for coherence analysis (optional)",
    )
    parser.add_argument(
        "--transcript-file",
        help="Path to file containing transcript (overrides --transcript)",
    )
    parser.add_argument(
        "--sentiment",
        type=float,
        default=None,
        help="Text sentiment score from emotion model (0-100)",
    )
    parser.add_argument(
        "--prompt",
        default=None,
        help="Optional speaking prompt for response relevance similarity",
    )

    args = parser.parse_args()

    transcript = args.transcript
    if args.transcript_file:
        try:
            with open(args.transcript_file, "r", encoding="utf-8") as f:
                transcript = f.read()
        except Exception as e:
            logging.error("Failed to read transcript file: %s", e)

    if not os.path.exists(args.video):
        print(json.dumps({"schema_version": SCHEMA_VERSION, "error": f"Video file not found: {args.video}"}))
        sys.exit(1)

    result = run_analysis(
        video_path=args.video,
        transcript=transcript,
        text_sentiment=args.sentiment,
        audio_wav_path=args.audio_wav,
        prompt=args.prompt,
    )
    print(json.dumps(result))


if __name__ == "__main__":
    main()
