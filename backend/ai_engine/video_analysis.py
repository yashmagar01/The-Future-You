"""
Kinematic Video Analysis Engine for The Future You (v4.0)
Time-based sampling (~5 fps) with aspect-ratio-corrected geometry, explicit landmark
visibility gating (> 0.5), jitter-deadzoned wrist travel normalized by shoulder width
per second, plus framing, lighting, head position, occlusion observations, and
downsampled frame-level diagnostic samples.
"""

import json
import logging
import math
import sys
from collections import Counter
from typing import Any, Dict, List, Optional, Tuple

import numpy as np

try:
    import cv2
except Exception:  # pragma: no cover - optional runtime dependency
    cv2 = None

try:
    import mediapipe as mp
except Exception:  # pragma: no cover - optional runtime dependency
    mp = None

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s - %(levelname)s - %(message)s",
    stream=sys.stderr,
)

SAMPLE_INTERVAL_SEC = 0.2  # ~5 fps regardless of source camera FPS
VISIBILITY_THRESHOLD = 0.5
WRIST_JITTER_DEADZONE_SW = 0.03  # shoulder-width units
LOW_LIGHT_LUMA = 55.0
OVEREXPOSED_LUMA = 215.0

UNITS = {
    "posture_index": "ratio_0_1",
    "raw_posture_ratio": "area_over_shoulder_width_sq",
    "shoulder_alignment_score": "score_0_100",
    "gesture_activity": "shoulder_widths/s",
    "gesture_energy": "shoulder_widths",
    "face_visibility_percent": "%",
    "body_visibility_percent": "%",
    "framing_score": "score_0_100",
    "landmark_confidence": "ratio_0_1",
    "lighting_mean_luma": "luma_0_255",
}


def calculate_area(p1: Tuple[float, float], p2: Tuple[float, float], p3: Tuple[float, float]) -> float:
    """Calculates the area of a triangle given three pixel-space points (x, y)."""
    return 0.5 * abs(p1[0] * (p2[1] - p3[1]) + p2[0] * (p3[1] - p1[1]) + p3[0] * (p1[1] - p2[1]))


def classify_lighting(mean_luma: Optional[float]) -> Optional[str]:
    if mean_luma is None or not math.isfinite(mean_luma):
        return None
    if mean_luma < LOW_LIGHT_LUMA:
        return "low_light"
    if mean_luma > OVEREXPOSED_LUMA:
        return "overexposed"
    return "ok"


def _is_visible(lm: Any, threshold: float = VISIBILITY_THRESHOLD) -> bool:
    if lm is None:
        return False
    vis = getattr(lm, "visibility", None)
    if vis is None or not isinstance(vis, (int, float)) or isinstance(vis, bool) or not math.isfinite(vis):
        return False
    return float(vis) > threshold


def classify_head_position(
    nose: Any,
    l_eye: Any,
    r_eye: Any,
    width: int,
    height: int,
) -> Optional[str]:
    if not _is_visible(nose):
        return None
    if _is_visible(l_eye) and _is_visible(r_eye):
        eye_dx = abs((l_eye.x - r_eye.x) * width)
        eye_dy = abs((l_eye.y - r_eye.y) * height)
        if eye_dx > 1.0 and (eye_dy / eye_dx) > 0.2:
            return "tilted"
    offset_x = float(nose.x) - 0.5
    if offset_x < -0.18:
        return "left"
    if offset_x > 0.18:
        return "right"
    if float(nose.y) < 0.18:
        return "up"
    if float(nose.y) > 0.72:
        return "down"
    return "centered"


def compute_framing_score(
    nose: Any,
    l_shoulder: Any,
    r_shoulder: Any,
    width: int,
    height: int,
) -> Optional[float]:
    if not (_is_visible(nose) and _is_visible(l_shoulder) and _is_visible(r_shoulder)):
        return None
    if width <= 0 or height <= 0:
        return None

    x_dev = abs(float(nose.x) - 0.5)
    # Ideal nose y roughly 0.22..0.52 of frame height
    y_val = float(nose.y)
    if 0.22 <= y_val <= 0.52:
        y_penalty = 0.0
    else:
        y_penalty = min(1.0, min(abs(y_val - 0.22), abs(y_val - 0.52)) / 0.30)
    x_penalty = min(1.0, max(0.0, (x_dev - 0.08) / 0.32))

    sw_px = math.hypot((l_shoulder.x - r_shoulder.x) * width, (l_shoulder.y - r_shoulder.y) * height)
    sw_ratio = sw_px / float(width)
    # Ideal shoulder width occupies roughly 22%..65% of frame width
    if 0.22 <= sw_ratio <= 0.65:
        size_penalty = 0.0
    elif sw_ratio < 0.22:
        size_penalty = min(1.0, (0.22 - sw_ratio) / 0.18)
    else:
        size_penalty = min(1.0, (sw_ratio - 0.65) / 0.30)

    score = 100.0 * (1.0 - (0.40 * x_penalty + 0.35 * y_penalty + 0.25 * size_penalty))
    return round(max(0.0, min(100.0, score)), 2)


def extract_frame_metrics(
    landmarks: Any,
    width: int,
    height: int,
    landmark_ids: Dict[str, int],
    prev_wrists: Optional[Dict[str, Optional[Tuple[float, float]]]] = None,
    dt_sec: Optional[float] = None,
) -> Dict[str, Any]:
    """
    Pure per-frame metric extraction with aspect-ratio-corrected coordinates and
    strict visibility > 0.5 gating for nose, shoulders, and wrists.
    """
    nose = landmarks[landmark_ids["NOSE"]]
    l_shoulder = landmarks[landmark_ids["LEFT_SHOULDER"]]
    r_shoulder = landmarks[landmark_ids["RIGHT_SHOULDER"]]
    l_wrist = landmarks[landmark_ids["LEFT_WRIST"]]
    r_wrist = landmarks[landmark_ids["RIGHT_WRIST"]]
    l_eye = landmarks[landmark_ids["LEFT_EYE"]] if "LEFT_EYE" in landmark_ids else None
    r_eye = landmarks[landmark_ids["RIGHT_EYE"]] if "RIGHT_EYE" in landmark_ids else None

    face_visible = _is_visible(nose)
    body_visible = _is_visible(nose) and _is_visible(l_shoulder) and _is_visible(r_shoulder)

    vis_vals = [
        float(getattr(lm, "visibility"))
        for lm in (nose, l_shoulder, r_shoulder)
        if isinstance(getattr(lm, "visibility", None), (int, float))
        and not isinstance(getattr(lm, "visibility", None), bool)
        and math.isfinite(getattr(lm, "visibility"))
    ]
    landmark_confidence = (sum(vis_vals) / len(vis_vals)) if vis_vals else None

    head_position = classify_head_position(nose, l_eye, r_eye, width, height) if face_visible else None

    raw_posture_ratio: Optional[float] = None
    shoulder_alignment_score: Optional[float] = None
    framing_score: Optional[float] = None
    shoulder_width_px: Optional[float] = None

    if body_visible and width > 0 and height > 0:
        nose_px = (float(nose.x) * width, float(nose.y) * height)
        l_sh_px = (float(l_shoulder.x) * width, float(l_shoulder.y) * height)
        r_sh_px = (float(r_shoulder.x) * width, float(r_shoulder.y) * height)

        dx_px = l_sh_px[0] - r_sh_px[0]
        dy_px = l_sh_px[1] - r_sh_px[1]
        shoulder_width_px = math.hypot(dx_px, dy_px)
        if shoulder_width_px > 1e-6:
            area_px = calculate_area(nose_px, l_sh_px, r_sh_px)
            raw_posture_ratio = area_px / (shoulder_width_px ** 2)
            sin_tilt = abs(dy_px) / shoulder_width_px
            shoulder_alignment_score = round(
                max(0.0, min(100.0, (1.0 - sin_tilt / 0.20) * 100.0)),
                2,
            )
        framing_score = compute_framing_score(nose, l_shoulder, r_shoulder, width, height)

    curr_wrists: Dict[str, Optional[Tuple[float, float]]] = {
        "left": (float(l_wrist.x) * width, float(l_wrist.y) * height)
        if (_is_visible(l_wrist) and width > 0 and height > 0)
        else None,
        "right": (float(r_wrist.x) * width, float(r_wrist.y) * height)
        if (_is_visible(r_wrist) and width > 0 and height > 0)
        else None,
    }

    wrist_travel_sw: Optional[float] = None
    wrist_velocity_sw_per_sec: Optional[float] = None
    if (
        prev_wrists is not None
        and shoulder_width_px is not None
        and shoulder_width_px > 1e-6
    ):
        measured_travel = 0.0
        any_wrist_pair = False
        for side in ("left", "right"):
            prev_pt = prev_wrists.get(side)
            curr_pt = curr_wrists.get(side)
            if prev_pt is not None and curr_pt is not None:
                any_wrist_pair = True
                dist_px = math.hypot(curr_pt[0] - prev_pt[0], curr_pt[1] - prev_pt[1])
                dist_sw = dist_px / shoulder_width_px
                if dist_sw >= WRIST_JITTER_DEADZONE_SW:
                    measured_travel += dist_sw
        if any_wrist_pair:
            wrist_travel_sw = measured_travel
            if dt_sec is not None and dt_sec > 0.0:
                wrist_velocity_sw_per_sec = measured_travel / dt_sec

    return {
        "face_visible": face_visible,
        "body_visible": body_visible,
        "raw_posture_ratio": raw_posture_ratio,
        "shoulder_alignment_score": shoulder_alignment_score,
        "framing_score": framing_score,
        "head_position": head_position,
        "landmark_confidence": landmark_confidence,
        "curr_wrists": curr_wrists,
        "wrist_travel_sw": wrist_travel_sw,
        "wrist_velocity_sw_per_sec": wrist_velocity_sw_per_sec,
    }


MAX_FRAME_SAMPLES = 60


def downsample_frame_samples(samples: List[Dict[str, Any]], max_samples: int = MAX_FRAME_SAMPLES) -> List[Dict[str, Any]]:
    """Evenly downsample per-frame observations while preserving first and last samples."""
    if len(samples) <= max_samples or max_samples <= 0:
        return list(samples)
    if max_samples == 1:
        return [samples[0]]
    indices = [
        round(i * (len(samples) - 1) / float(max_samples - 1))
        for i in range(max_samples)
    ]
    return [samples[idx] for idx in indices]


def _empty_error_payload(error_msg: str, total_frames: int = 0, total_sampled: int = 0) -> Dict[str, Any]:
    return {
        "video_available": False,
        "error": error_msg,
        "posture_index": None,
        "raw_posture_ratio": None,
        "shoulder_alignment_score": None,
        "gesture_activity": None,
        "gesture_energy": None,
        "face_visibility_percent": None,
        "body_visibility_percent": None,
        "head_position": None,
        "framing_score": None,
        "landmark_confidence": None,
        "lighting_mean_luma": None,
        "lighting_warning": None,
        "occlusion_warning": None,
        "frames_processed": 0,
        "total_sampled_frames": total_sampled,
        "total_frames": total_frames,
        "gesture_timeline": [],
        "sampled_frame_timestamps": [],
        "frame_samples": [],
        "units": dict(UNITS),
        "unavailable_reasons": {"video": error_msg},
    }


def analyze_video(video_path: str, sample_interval_sec: float = SAMPLE_INTERVAL_SEC) -> Dict[str, Any]:
    """
    Performs time-based (~5 fps) kinematic analysis on the given video file.
    """
    if cv2 is None or mp is None:
        missing = []
        if cv2 is None:
            missing.append("cv2")
        if mp is None:
            missing.append("mediapipe")
        return _empty_error_payload(f"Missing video analysis dependency: {', '.join(missing)}")

    cap = None
    try:
        cap = cv2.VideoCapture(video_path)
        if not cap.isOpened():
            return _empty_error_payload("Could not open video file")

        fps_raw = cap.get(cv2.CAP_PROP_FPS) or 0.0
        fps = float(fps_raw) if (fps_raw and math.isfinite(fps_raw) and fps_raw > 0.0) else 30.0
        mp_pose = mp.solutions.pose

        landmark_ids = {
            "NOSE": mp_pose.PoseLandmark.NOSE,
            "LEFT_SHOULDER": mp_pose.PoseLandmark.LEFT_SHOULDER,
            "RIGHT_SHOULDER": mp_pose.PoseLandmark.RIGHT_SHOULDER,
            "LEFT_WRIST": mp_pose.PoseLandmark.LEFT_WRIST,
            "RIGHT_WRIST": mp_pose.PoseLandmark.RIGHT_WRIST,
            "LEFT_EYE": mp_pose.PoseLandmark.LEFT_EYE,
            "RIGHT_EYE": mp_pose.PoseLandmark.RIGHT_EYE,
        }

        total_frames = 0
        total_sampled = 0
        visible_body_frames = 0
        visible_face_frames = 0

        torso_areas: List[float] = []
        alignment_scores: List[float] = []
        framing_scores: List[float] = []
        landmark_confs: List[float] = []
        head_positions: List[str] = []
        luma_values: List[float] = []
        wrist_velocities: List[Optional[float]] = []
        raw_frame_samples: List[Dict[str, Any]] = []
        total_gesture_energy = 0.0
        gesture_interval_count = 0

        prev_wrists: Optional[Dict[str, Optional[Tuple[float, float]]]] = None
        last_sample_sec: Optional[float] = None
        next_sample_sec = 0.0

        with mp_pose.Pose(
            static_image_mode=False,
            min_detection_confidence=0.5,
            min_tracking_confidence=0.5,
        ) as pose:
            while cap.isOpened():
                ret, frame = cap.read()
                if not ret:
                    break

                pos_msec = cap.get(cv2.CAP_PROP_POS_MSEC)
                if pos_msec is not None and math.isfinite(pos_msec) and pos_msec > 0.0:
                    cur_sec = float(pos_msec) / 1000.0
                else:
                    cur_sec = float(total_frames) / fps

                if total_sampled == 0 or cur_sec >= next_sample_sec:
                    height, width = frame.shape[:2]
                    gray = cv2.cvtColor(frame, cv2.COLOR_BGR2GRAY)
                    frame_luma = float(np.mean(gray))
                    luma_values.append(frame_luma)

                    rgb_frame = cv2.cvtColor(frame, cv2.COLOR_BGR2RGB)
                    results = pose.process(rgb_frame)
                    total_sampled += 1

                    dt_sec = (cur_sec - last_sample_sec) if (last_sample_sec is not None and cur_sec > last_sample_sec) else None
                    if results.pose_landmarks:
                        fm = extract_frame_metrics(
                            landmarks=results.pose_landmarks.landmark,
                            width=width,
                            height=height,
                            landmark_ids=landmark_ids,
                            prev_wrists=prev_wrists,
                            dt_sec=dt_sec,
                        )
                        if fm["face_visible"]:
                            visible_face_frames += 1
                        if fm["head_position"] is not None:
                            head_positions.append(fm["head_position"])
                        if fm["landmark_confidence"] is not None:
                            landmark_confs.append(fm["landmark_confidence"])

                        if fm["body_visible"]:
                            visible_body_frames += 1
                            if fm["raw_posture_ratio"] is not None:
                                torso_areas.append(fm["raw_posture_ratio"])
                            if fm["shoulder_alignment_score"] is not None:
                                alignment_scores.append(fm["shoulder_alignment_score"])
                            if fm["framing_score"] is not None:
                                framing_scores.append(fm["framing_score"])

                        if fm["wrist_travel_sw"] is not None:
                            total_gesture_energy += fm["wrist_travel_sw"]
                            gesture_interval_count += 1
                        wrist_velocities.append(fm["wrist_velocity_sw_per_sec"])
                        prev_wrists = fm["curr_wrists"]
                        raw_frame_samples.append({
                            "timestamp_sec": round(cur_sec, 3),
                            "body_visible": bool(fm["body_visible"]),
                            "face_visible": bool(fm["face_visible"]),
                            "landmark_confidence": round(float(fm["landmark_confidence"]), 4)
                            if fm["landmark_confidence"] is not None
                            else None,
                            "posture_ratio": round(float(fm["raw_posture_ratio"]), 4)
                            if fm["raw_posture_ratio"] is not None
                            else None,
                            "lighting_luma": round(frame_luma, 2),
                        })
                    else:
                        wrist_velocities.append(None)
                        prev_wrists = None
                        raw_frame_samples.append({
                            "timestamp_sec": round(cur_sec, 3),
                            "body_visible": False,
                            "face_visible": False,
                            "landmark_confidence": None,
                            "posture_ratio": None,
                            "lighting_luma": round(frame_luma, 2),
                        })

                    last_sample_sec = cur_sec
                    next_sample_sec = cur_sec + sample_interval_sec

                total_frames += 1

        if total_sampled == 0:
            return _empty_error_payload("No frames decoded from video", total_frames=total_frames)

        unavailable_reasons: Dict[str, str] = {}
        body_visibility_percent = round((visible_body_frames / total_sampled) * 100.0, 2)
        face_visibility_percent = round((visible_face_frames / total_sampled) * 100.0, 2)
        lighting_mean_luma = round(float(np.mean(luma_values)), 2) if luma_values else None
        lighting_warning = classify_lighting(lighting_mean_luma)
        occlusion_warning = (visible_body_frames / total_sampled) < 0.5

        if visible_body_frames == 0:
            unavailable_reasons["posture"] = (
                "No frames had nose and both shoulders visible with confidence > 0.5"
            )
            posture_index: Optional[float] = None
            raw_posture_ratio: Optional[float] = None
            shoulder_alignment_score: Optional[float] = None
            framing_score: Optional[float] = None
        else:
            raw_posture_ratio = round(float(np.mean(torso_areas)), 4) if torso_areas else None
            posture_index = (
                round(max(0.0, min(1.0, raw_posture_ratio / 0.45)), 4)
                if raw_posture_ratio is not None
                else None
            )
            shoulder_alignment_score = (
                round(float(np.mean(alignment_scores)), 2) if alignment_scores else None
            )
            framing_score = round(float(np.mean(framing_scores)), 2) if framing_scores else None

        head_position = Counter(head_positions).most_common(1)[0][0] if head_positions else None
        landmark_confidence = round(float(np.mean(landmark_confs)), 4) if landmark_confs else None

        valid_velocities = [v for v in wrist_velocities if v is not None and math.isfinite(v)]
        if valid_velocities:
            gesture_activity: Optional[float] = round(float(np.mean(valid_velocities)), 4)
            gesture_energy: Optional[float] = round(float(total_gesture_energy), 4)
        else:
            gesture_activity = None
            gesture_energy = None
            unavailable_reasons["gestures"] = (
                "Insufficient consecutive frames with visible wrists (visibility > 0.5)"
            )

        # Aggregate gesture velocity timeline into ~20 bins preserving None for missing bins
        gesture_timeline: List[Optional[float]] = []
        if wrist_velocities:
            window_size = max(1, int(math.ceil(len(wrist_velocities) / 20)))
            for i in range(0, len(wrist_velocities), window_size):
                window = [v for v in wrist_velocities[i : i + window_size] if v is not None]
                gesture_timeline.append(round(float(np.mean(window)), 4) if window else None)

        frame_samples = downsample_frame_samples(raw_frame_samples, MAX_FRAME_SAMPLES)
        sampled_frame_timestamps = [s["timestamp_sec"] for s in frame_samples]

        return {
            "video_available": True,
            "posture_index": posture_index,
            "raw_posture_ratio": raw_posture_ratio,
            "shoulder_alignment_score": shoulder_alignment_score,
            "gesture_activity": gesture_activity,
            "gesture_energy": gesture_energy,
            "gesture_interval_count": gesture_interval_count,
            "face_visibility_percent": face_visibility_percent,
            "body_visibility_percent": body_visibility_percent,
            "head_position": head_position,
            "framing_score": framing_score,
            "landmark_confidence": landmark_confidence,
            "lighting_mean_luma": lighting_mean_luma,
            "lighting_warning": lighting_warning,
            "occlusion_warning": occlusion_warning,
            "frames_processed": visible_body_frames,
            "visible_face_frames": visible_face_frames,
            "total_sampled_frames": total_sampled,
            "total_frames": total_frames,
            "gesture_timeline": gesture_timeline,
            "sampled_frame_timestamps": sampled_frame_timestamps,
            "frame_samples": frame_samples,
            "units": dict(UNITS),
            "unavailable_reasons": unavailable_reasons,
        }

    except Exception as e:
        logging.error("Error in video analysis: %s", e)
        return _empty_error_payload(str(e))
    finally:
        if cap is not None:
            try:
                cap.release()
            except Exception:
                pass


if __name__ == "__main__":
    if len(sys.argv) < 2:
        print(json.dumps(_empty_error_payload("No video path provided")))
        sys.exit(1)

    video_file = sys.argv[1]
    result = analyze_video(video_file)
    print(json.dumps(result))
