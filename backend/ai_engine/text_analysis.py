"""
Semantic Coherence & Discourse Metrics Engine for The Future You (v3.0)
Computes adjacent-sentence topical similarity (cosine similarity in [-1, 1]),
lexical diversity (type-token ratio), sentence statistics, and optional
prompt-response relevance. Never fabricates 1.0 for single-sentence input or
0.0 on empty/error paths.
"""

import json
import logging
import math
import os
import re
import sys
from typing import Any, Dict, List, Optional

import numpy as np

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s - %(levelname)s - %(message)s",
    stream=sys.stderr,
)

DEFAULT_MODEL_NAME = "all-MiniLM-L6-v2"
COHERENCE_METRIC_NOTE = (
    "flow_score is mean adjacent-sentence cosine similarity ([-1, 1]), "
    "reflecting topical similarity rather than proven logical flow."
)

_NON_TERMINAL_ABBREVIATIONS = (
    "Mr.", "Mrs.", "Ms.", "Dr.", "Prof.", "Jr.", "Sr.", "St.",
    "vs.", "e.g.", "i.e.",
)
_OPTIONAL_TERMINAL_ABBREVIATIONS = (
    "etc.", "a.m.", "p.m.", "U.S.", "U.K.",
)

_model = None
_model_name_loaded: Optional[str] = None


def _is_truthy_env(name: str) -> bool:
    return os.environ.get(name, "").strip().lower() in ("1", "true", "yes", "on")


def get_model(model_name: Optional[str] = None, offline: Optional[bool] = None):
    """Lazy-load SentenceTransformer preferring local cache and honoring offline flags."""
    global _model, _model_name_loaded
    resolved_model = model_name or os.environ.get("SENTENCE_TRANSFORMER_MODEL", DEFAULT_MODEL_NAME).strip() or DEFAULT_MODEL_NAME
    offline_mode = (
        offline
        if offline is not None
        else (_is_truthy_env("WHISPER_OFFLINE") or _is_truthy_env("HF_HUB_OFFLINE"))
    )

    if _model is not None and _model_name_loaded == resolved_model:
        return _model

    logging.info("Loading SentenceTransformer model (%s)...", resolved_model)
    from sentence_transformers import SentenceTransformer

    try:
        loaded = SentenceTransformer(resolved_model, local_files_only=True)
    except Exception as local_err:
        if offline_mode:
            raise RuntimeError(
                f"Offline mode enabled and SentenceTransformer model '{resolved_model}' was not cached locally: {local_err}"
            ) from local_err
        loaded = SentenceTransformer(resolved_model)

    _model = loaded
    _model_name_loaded = resolved_model
    logging.info("SentenceTransformer model loaded successfully.")
    return _model


def split_sentences(text: str) -> List[str]:
    """
    Split transcript into sentences while preserving common abbreviations
    and decimal numbers, and retaining short valid sentences (e.g., 'I agree.').
    """
    if not text or not text.strip():
        return []

    protected = text.strip()
    sentinel = "\x00DOT\x00"
    for abbr in _NON_TERMINAL_ABBREVIATIONS:
        pattern = re.compile(re.escape(abbr), re.IGNORECASE)
        protected = pattern.sub(lambda m: m.group(0).replace(".", sentinel), protected)
    for abbr in _OPTIONAL_TERMINAL_ABBREVIATIONS:
        pattern = re.compile(re.escape(abbr), re.IGNORECASE)

        def _protect_optional(match, src=protected):
            token = match.group(0)
            after = src[match.end() :]
            # If followed by whitespace + uppercase word, allow the final period to split sentences
            if re.match(r"^\s+[A-Z]", after):
                return token[:-1].replace(".", sentinel) + "."
            return token.replace(".", sentinel)

        protected = pattern.sub(_protect_optional, protected)
    # Protect decimal numbers such as 3.14
    protected = re.sub(r"(\d)\.(\d)", rf"\1{sentinel}\2", protected)

    raw_parts = re.split(r"(?<=[.!?])\s+", protected)
    sentences: List[str] = []
    for part in raw_parts:
        restored = part.replace(sentinel, ".").strip()
        if restored and re.search(r"[A-Za-z0-9]", restored):
            sentences.append(restored)
    return sentences


def _extract_words(text: str) -> List[str]:
    return re.findall(r"[A-Za-z0-9']+", text.lower())


def cosine_similarity(vec1, vec2) -> Optional[float]:
    """Calculate cosine similarity in [-1, 1]; returns None when a vector has zero norm."""
    v1 = np.asarray(vec1, dtype=np.float64)
    v2 = np.asarray(vec2, dtype=np.float64)
    norm1 = float(np.linalg.norm(v1))
    norm2 = float(np.linalg.norm(v2))
    if norm1 == 0.0 or norm2 == 0.0 or not math.isfinite(norm1) or not math.isfinite(norm2):
        return None
    sim = float(np.dot(v1, v2) / (norm1 * norm2))
    if not math.isfinite(sim):
        return None
    return max(-1.0, min(1.0, sim))


def calculate_coherence(transcript: str, prompt: Optional[str] = None) -> Dict[str, Any]:
    """
    Calculate adjacent-sentence topical similarity, lexical statistics, and optional
    response relevance against a supplied speaking prompt.
    """
    try:
        clean_transcript = (transcript or "").strip()
        clean_prompt = (prompt or "").strip() if prompt else ""

        if not clean_transcript:
            return {
                "flow_score": None,
                "coherence_timeline": [],
                "sentence_count": 0,
                "avg_sentence_length_words": None,
                "lexical_diversity_ttr": None,
                "response_relevance": None,
                "coherence_metric_note": COHERENCE_METRIC_NOTE,
                "unavailable_reason": "Empty transcript",
            }

        sentences = split_sentences(clean_transcript)
        words = _extract_words(clean_transcript)
        sentence_count = len(sentences)
        avg_sentence_len = (
            round(len(words) / float(sentence_count), 2)
            if sentence_count > 0 and words
            else None
        )
        lexical_ttr = (
            round(len(set(words)) / float(len(words)), 4)
            if words
            else None
        )

        need_flow = sentence_count >= 2
        need_relevance = bool(clean_prompt)

        flow_score: Optional[float] = None
        similarities: List[float] = []
        response_relevance: Optional[float] = None
        unavailable_reason: Optional[str] = None
        response_relevance_unavailable_reason: Optional[str] = None

        if not need_flow:
            unavailable_reason = "At least 2 sentences are required to compute adjacent-sentence similarity"

        if need_flow or need_relevance:
            try:
                model = get_model()
                if need_flow:
                    embeddings = model.encode(sentences)
                    for i in range(len(embeddings) - 1):
                        sim = cosine_similarity(embeddings[i], embeddings[i + 1])
                        if sim is not None:
                            similarities.append(round(sim, 4))
                    if similarities:
                        flow_score = round(sum(similarities) / len(similarities), 4)
                    else:
                        unavailable_reason = "Sentence embeddings produced no valid cosine similarity pairs"

                if need_relevance:
                    pair_emb = model.encode([clean_prompt, clean_transcript])
                    rel = cosine_similarity(pair_emb[0], pair_emb[1])
                    if rel is not None:
                        response_relevance = round(rel, 4)
                    else:
                        response_relevance_unavailable_reason = "Prompt or transcript embedding had zero norm"
            except Exception as model_err:
                logging.error("Error in coherence model inference: %s", model_err)
                err_result: Dict[str, Any] = {
                    "flow_score": None,
                    "coherence_timeline": [],
                    "sentence_count": sentence_count,
                    "avg_sentence_length_words": avg_sentence_len,
                    "lexical_diversity_ttr": lexical_ttr,
                    "response_relevance": None,
                    "coherence_metric_note": COHERENCE_METRIC_NOTE,
                    "error": str(model_err),
                    "unavailable_reason": f"Coherence model unavailable: {model_err}",
                }
                if need_relevance:
                    err_result["response_relevance_unavailable_reason"] = (
                        f"Coherence model unavailable: {model_err}"
                    )
                return err_result

        result: Dict[str, Any] = {
            "flow_score": flow_score,
            "coherence_timeline": similarities,
            "sentence_count": sentence_count,
            "avg_sentence_length_words": avg_sentence_len,
            "lexical_diversity_ttr": lexical_ttr,
            "response_relevance": response_relevance,
            "coherence_metric_note": COHERENCE_METRIC_NOTE,
        }
        if unavailable_reason:
            result["unavailable_reason"] = unavailable_reason
        if response_relevance_unavailable_reason:
            result["response_relevance_unavailable_reason"] = response_relevance_unavailable_reason
        return result

    except Exception as e:
        logging.error("Error in coherence analysis: %s", e)
        return {
            "flow_score": None,
            "coherence_timeline": [],
            "sentence_count": 0,
            "avg_sentence_length_words": None,
            "lexical_diversity_ttr": None,
            "response_relevance": None,
            "coherence_metric_note": COHERENCE_METRIC_NOTE,
            "error": str(e),
            "unavailable_reason": str(e),
        }


if __name__ == "__main__":
    test_transcript = (
        " ".join(sys.argv[1:])
        if len(sys.argv) > 1
        else (
            "Today I want to talk about my goals. "
            "I have been working hard on improving my communication skills. "
            "Speaking clearly is important for my career."
        )
    )
    print(json.dumps(calculate_coherence(test_transcript), indent=2))
