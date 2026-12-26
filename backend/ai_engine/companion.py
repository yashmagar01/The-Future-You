"""
Reflection & Paralinguistic Companion Engine (v3.0)
Synthesizes measured speech, posture, discourse, and habit metrics without
fabricating default baseline scores for missing inputs.
"""

from datetime import datetime, timezone
import math
from typing import Any, Dict, List, Optional


def _valid_number(value: Any) -> Optional[float]:
    if isinstance(value, (int, float)) and not isinstance(value, bool) and math.isfinite(float(value)):
        return float(value)
    return None


def _pick_metric(source: Dict[str, Any], *keys: str) -> Optional[float]:
    for key in keys:
        val = _valid_number(source.get(key))
        if val is not None:
            return val
    return None


def calculate_reflection_readiness(
    vocal_metrics: Optional[Dict[str, Any]] = None,
    kinematic_metrics: Optional[Dict[str, Any]] = None,
    coherence_score: Optional[float] = None,
    habit_completion_rate: Optional[float] = None,
) -> Dict[str, Any]:
    """
    Computes holistic communication readiness from genuinely measured signals only.
    Missing metrics stay None and readiness_index is None when no valid signals exist.
    """
    vocal = vocal_metrics if isinstance(vocal_metrics, dict) else {}
    kinematic = kinematic_metrics if isinstance(kinematic_metrics, dict) else {}

    clarity = _pick_metric(vocal, "clarity_score", "clarityScore")
    confidence = _pick_metric(kinematic, "confidence_score", "confidenceScore")
    coherence = _valid_number(coherence_score)
    habit_rate = _valid_number(habit_completion_rate)

    unavailable_reasons: Dict[str, str] = {}
    if clarity is None:
        unavailable_reasons["vocal_clarity"] = "Vocal clarity score unavailable"
    if confidence is None:
        unavailable_reasons["presence_confidence"] = "Visual posture/confidence score unavailable"
    if coherence is None:
        unavailable_reasons["discourse_coherence"] = "Discourse coherence score unavailable"
    if habit_rate is None:
        unavailable_reasons["habit_consistency"] = "Habit completion rate unavailable"

    measured = [v for v in (clarity, confidence, coherence, habit_rate) if v is not None]
    if not measured:
        readiness_index: Optional[float] = None
    elif any(v <= 0.0 for v in measured):
        readiness_index = 0.0
    else:
        log_sum = sum(math.log(c) for c in measured)
        readiness_index = round(math.exp(log_sum / len(measured)), 1)

    strengths: List[str] = []
    coaching_tips: List[str] = []

    if clarity is not None:
        if clarity >= 75:
            strengths.append("Crisp speech clarity and steady vocal delivery")
        else:
            coaching_tips.append("Focus on conscious pauses between thoughts to elevate vocal clarity.")

    if confidence is not None:
        if confidence >= 75:
            strengths.append("High presence and confident body language")
        else:
            coaching_tips.append("Anchor your posture and keep shoulders level in frame for steadier presence.")

    if coherence is not None:
        if coherence >= 75:
            strengths.append("High topical continuity across adjacent sentences")
        else:
            coaching_tips.append("Use the 'Point-Reason-Example-Point' structure for clearer transitions.")

    if habit_rate is not None:
        if habit_rate >= 75:
            strengths.append("Strong daily habit consistency building momentum")
        else:
            coaching_tips.append("Recommit to your core daily anchors to maintain grounding.")

    return {
        "schema_version": "3.0",
        "readiness_index": readiness_index,
        "metrics_breakdown": {
            "vocal_clarity": clarity,
            "presence_confidence": confidence,
            "discourse_coherence": coherence,
            "habit_consistency": habit_rate,
        },
        "unavailable_reasons": unavailable_reasons,
        "strengths": strengths,
        "coaching_tips": coaching_tips,
        "generated_at": datetime.now(timezone.utc).isoformat(),
    }


if __name__ == "__main__":
    sample = calculate_reflection_readiness(
        vocal_metrics={"clarity_score": 85},
        kinematic_metrics={"confidence_score": 80},
        coherence_score=82,
        habit_completion_rate=88,
    )
    print("Sample Reflection Readiness:", sample)
