"""
Unit tests for backend/ai_engine v3.0 modules.
Runs completely offline without downloading ML weights or requiring MediaPipe/librosa.
"""

import math
import os
import sys
import tempfile
import unittest
from types import SimpleNamespace
from unittest import mock

import numpy as np

AI_ENGINE_DIR = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
if AI_ENGINE_DIR not in sys.path:
    sys.path.insert(0, AI_ENGINE_DIR)

import audio_analysis  # noqa: E402
import companion  # noqa: E402
import fusion  # noqa: E402
import main as ai_main  # noqa: E402
import text_analysis  # noqa: E402
import video_analysis  # noqa: E402


class TestAudioAnalysisV3(unittest.TestCase):
    def test_clap_does_not_turn_speech_into_silence_and_silent_returns_none(self):
        sr = 16000
        t = np.linspace(0, 3.0, sr * 3, endpoint=False)
        # Speech-level sine (~-20 dBFS) for 1s, silence for 1s, speech for 1s + single loud clap spike
        y = np.zeros_like(t)
        y[:sr] = 0.1 * np.sin(2 * math.pi * 220 * t[:sr])
        y[2 * sr :] = 0.1 * np.sin(2 * math.pi * 220 * t[2 * sr :])
        y[sr // 2] = 0.99  # single-sample clap

        res = audio_analysis.compute_pause_and_energy_metrics(y, sr)
        self.assertIsNotNone(res["rms_dbfs"])
        self.assertIsNotNone(res["speech_rms_dbfs"])
        self.assertEqual(res["pause_count"], 1)
        self.assertAlmostEqual(res["pause_ratio_percent"], 33.3, delta=5.0)
        self.assertAlmostEqual(res["avg_pause_duration_sec"], 1.0, delta=0.15)

        silent = audio_analysis.compute_pause_and_energy_metrics(np.zeros(sr * 2), sr)
        self.assertIsNone(silent["rms_dbfs"])
        self.assertIsNone(silent["speech_rms_dbfs"])
        self.assertIsNone(silent["pause_ratio_percent"])
        self.assertIn("energy", silent["unavailable_reasons"])
        self.assertIn("pauses", silent["unavailable_reasons"])

    def test_unvoiced_pitch_and_hnr_sentinel_filtered_to_none(self):
        times = np.array([0.1, 0.2, 0.7, 1.1, 1.2])
        f0_all_zero = np.zeros_like(times)
        hnr_noise = np.array([-200.0, -35.0, -20.0, np.nan])
        res_empty = audio_analysis.extract_pitch_and_hnr_metrics(times, f0_all_zero, hnr_noise, 1.5)
        self.assertIsNone(res_empty["pitch_mean_hz"])
        self.assertIsNone(res_empty["pitch_std_hz"])
        self.assertIsNone(res_empty["hnr_db"])
        self.assertEqual(res_empty["pitch_timeline_hz"], [None, None, None])
        self.assertIn("pitch", res_empty["unavailable_reasons"])
        self.assertIn("hnr", res_empty["unavailable_reasons"])

        f0_mixed = np.array([150.0, 170.0, 0.0, 200.0, 220.0])
        hnr_mixed = np.array([-200.0, -25.0, 12.0, 18.0])
        res = audio_analysis.extract_pitch_and_hnr_metrics(times, f0_mixed, hnr_mixed, 1.5)
        self.assertAlmostEqual(res["pitch_mean_hz"], 185.0, places=2)
        self.assertAlmostEqual(res["pitch_median_hz"], 185.0, places=2)
        self.assertGreater(res["pitch_std_hz"], 0.0)
        self.assertAlmostEqual(res["pitch_range_hz"], 70.0, places=2)
        # 0.5-1.0s bin is unvoiced -> must be None, NOT 0
        self.assertEqual(res["pitch_timeline_hz"], [160.0, None, 210.0])
        # -200 and -25 excluded -> mean(12, 18) = 15.0
        self.assertAlmostEqual(res["hnr_db"], 15.0, places=2)


class TestVideoAnalysisV3(unittest.TestCase):
    def _lm(self, x, y, visibility=0.95):
        return SimpleNamespace(x=x, y=y, visibility=visibility)

    def test_aspect_ratio_geometry_visibility_gating_and_wrist_deadzone(self):
        ids = {
            "NOSE": 0,
            "LEFT_EYE": 1,
            "RIGHT_EYE": 2,
            "LEFT_SHOULDER": 3,
            "RIGHT_SHOULDER": 4,
            "LEFT_WRIST": 5,
            "RIGHT_WRIST": 6,
        }
        lms = [
            self._lm(0.5, 0.30, 0.95),  # NOSE
            self._lm(0.47, 0.27, 0.95),  # LEFT_EYE
            self._lm(0.53, 0.27, 0.95),  # RIGHT_EYE
            self._lm(0.35, 0.50, 0.95),  # LEFT_SHOULDER
            self._lm(0.65, 0.50, 0.95),  # RIGHT_SHOULDER
            self._lm(0.35, 0.70, 0.95),  # LEFT_WRIST
            self._lm(0.65, 0.70, 0.95),  # RIGHT_WRIST
        ]
        m1 = video_analysis.extract_frame_metrics(lms, width=1920, height=1080, landmark_ids=ids)
        self.assertTrue(m1["body_visible"])
        self.assertTrue(m1["face_visible"])
        self.assertEqual(m1["head_position"], "centered")
        self.assertAlmostEqual(m1["shoulder_alignment_score"], 100.0, places=1)
        self.assertGreater(m1["framing_score"], 90.0)

        # Tiny jitter (< 0.03 shoulder widths) -> 0 travel
        lms_jitter = list(lms)
        lms_jitter[5] = self._lm(0.352, 0.70, 0.95)
        m2 = video_analysis.extract_frame_metrics(
            lms_jitter, width=1920, height=1080, landmark_ids=ids,
            prev_wrists=m1["curr_wrists"], dt_sec=0.2,
        )
        self.assertEqual(m2["wrist_travel_sw"], 0.0)
        self.assertEqual(m2["wrist_velocity_sw_per_sec"], 0.0)

        # Real movement: move left wrist by 0.30 of width = 1.0 shoulder width in 0.5s -> 2.0 sw/s
        lms_move = list(lms)
        lms_move[5] = self._lm(0.65, 0.70, 0.95)
        m3 = video_analysis.extract_frame_metrics(
            lms_move, width=1920, height=1080, landmark_ids=ids,
            prev_wrists=m1["curr_wrists"], dt_sec=0.5,
        )
        self.assertAlmostEqual(m3["wrist_travel_sw"], 1.0, places=2)
        self.assertAlmostEqual(m3["wrist_velocity_sw_per_sec"], 2.0, places=2)

        # Low visibility shoulder -> body_visible must be False
        lms_hidden = list(lms)
        lms_hidden[3] = self._lm(0.35, 0.50, 0.25)
        m4 = video_analysis.extract_frame_metrics(lms_hidden, width=1920, height=1080, landmark_ids=ids)
        self.assertFalse(m4["body_visible"])
        self.assertIsNone(m4["raw_posture_ratio"])
        self.assertIsNone(m4["shoulder_alignment_score"])

    def test_lighting_classification(self):
        self.assertEqual(video_analysis.classify_lighting(30.0), "low_light")
        self.assertEqual(video_analysis.classify_lighting(128.0), "ok")
        self.assertEqual(video_analysis.classify_lighting(240.0), "overexposed")
        self.assertIsNone(video_analysis.classify_lighting(None))


class TestTextAnalysisV3(unittest.TestCase):
    def test_sentence_splitting_preserves_abbreviations_and_short_sentences(self):
        text = "Dr. Smith arrived at 9 a.m. I agree. We used e.g. clear charts, i.e. 3.14 ratio."
        sentences = text_analysis.split_sentences(text)
        self.assertEqual(len(sentences), 3)
        self.assertEqual(sentences[0], "Dr. Smith arrived at 9 a.m.")
        self.assertEqual(sentences[1], "I agree.")
        self.assertIn("3.14", sentences[2])

    def test_single_sentence_and_empty_never_fabricate_one_or_zero(self):
        empty = text_analysis.calculate_coherence("")
        self.assertIsNone(empty["flow_score"])
        self.assertEqual(empty["sentence_count"], 0)
        self.assertIn("unavailable_reason", empty)

        single = text_analysis.calculate_coherence("Only one clear sentence here.")
        self.assertIsNone(single["flow_score"])
        self.assertEqual(single["sentence_count"], 1)
        self.assertAlmostEqual(single["avg_sentence_length_words"], 5.0, places=2)
        self.assertAlmostEqual(single["lexical_diversity_ttr"], 1.0, places=4)
        self.assertIn("unavailable_reason", single)

    def test_multi_sentence_and_prompt_relevance_with_mocked_model(self):
        class _FakeEncoder:
            def encode(self, items):
                # Deterministic unit vectors
                vectors = []
                for idx, _ in enumerate(items):
                    vec = np.array([1.0, 0.2 * idx], dtype=np.float64)
                    vectors.append(vec)
                return vectors

        with mock.patch.object(text_analysis, "get_model", return_value=_FakeEncoder()):
            res = text_analysis.calculate_coherence(
                "I stayed calm. I spoke clearly. The team nodded.",
                prompt="Describe a moment you led clearly.",
            )
            self.assertIsNotNone(res["flow_score"])
            self.assertEqual(len(res["coherence_timeline"]), 2)
            self.assertEqual(res["sentence_count"], 3)
            self.assertIsNotNone(res["response_relevance"])
            self.assertIn("topical similarity", res["coherence_metric_note"].lower())

        # Model error -> flow_score=None, never 0.0
        with mock.patch.object(text_analysis, "get_model", side_effect=RuntimeError("offline miss")):
            err = text_analysis.calculate_coherence("First sentence. Second sentence.", prompt="Prompt")
            self.assertIsNone(err["flow_score"])
            self.assertIsNone(err["response_relevance"])
            self.assertIn("error", err)

    def test_zero_norm_cosine_returns_none(self):
        self.assertIsNone(text_analysis.cosine_similarity([0.0, 0.0], [1.0, 0.0]))


class TestFusionV3(unittest.TestCase):
    def test_no_fake_emotion_or_pitch_penalty_and_availability_gating(self):
        # Single valid signal -> None (ignores bool, None, NaN, Inf)
        insufficient = fusion.analyze_fusion({
            "pitch_std_hz": True,
            "hnr_db": float("nan"),
            "text_sentiment": float("inf"),
            "posture_index": 0.8,
        })
        self.assertIsNone(insufficient["multimodal_consistency"])
        self.assertNotIn("authenticity_warning", insufficient)
        self.assertIn("unavailable_reason", insufficient)

        # Higher pitch variation maps upward as expressiveness, NOT inverted stability penalty
        res = fusion.analyze_fusion({
            "pitch_std_hz": 45.0,
            "hnr_db": 22.0,
            "text_sentiment": 80.0,
            "posture_index": 0.8,
        })
        self.assertNotIn("authenticity_warning", res)
        self.assertNotIn("pitch_stability", res["normalized_scores"])
        self.assertAlmostEqual(res["normalized_scores"]["pitch_expressiveness"], 0.75, places=4)
        self.assertIsNotNone(res["multimodal_consistency"])
        self.assertEqual(res["modality_coverage_percent"], 100.0)
        self.assertTrue(res["experimental"])
        self.assertNotIn("fake emotion", res["observation_note"].lower())


class TestMainOrchestratorV3(unittest.TestCase):
    def test_reuses_audio_wav_without_deleting_it_and_cleans_up_on_ffmpeg_fail(self):
        fd_v, fake_video = tempfile.mkstemp(suffix=".mp4")
        fd_w, fake_wav = tempfile.mkstemp(suffix=".wav")
        os.close(fd_v)
        os.close(fd_w)
        try:
            with (
                mock.patch.object(ai_main, "extract_audio") as mock_extract,
                mock.patch.object(ai_main, "analyze_audio", return_value={
                    "audio_available": True, "pitch_std_hz": 22.0, "hnr_db": 18.0, "unavailable_reasons": {}
                }),
                mock.patch.object(ai_main, "analyze_video", return_value={
                    "video_available": True, "posture_index": 0.75, "frames_processed": 10, "unavailable_reasons": {}
                }),
                mock.patch.object(ai_main, "calculate_coherence", return_value={
                    "flow_score": 0.65, "coherence_timeline": [0.65], "sentence_count": 2, "response_relevance": 0.72
                }) as mock_coh,
            ):
                res = ai_main.run_analysis(
                    video_path=fake_video,
                    transcript="First point. Second point.",
                    text_sentiment=True,  # bool must be ignored!
                    audio_wav_path=fake_wav,
                    prompt="Explain your goal.",
                )
                mock_extract.assert_not_called()
                mock_coh.assert_called_once_with("First point. Second point.", prompt="Explain your goal.")
                self.assertTrue(os.path.exists(fake_wav))
                self.assertEqual(res["schema_version"], "3.0")
                self.assertFalse(res["fusion"]["available_modalities"]["text"])
                self.assertIsNotNone(res["fusion"]["multimodal_consistency"])

            # FFmpeg failure must delete temp WAV file
            created_paths = []
            real_mkstemp = tempfile.mkstemp

            def _track_mkstemp(*args, **kwargs):
                fd, p = real_mkstemp(*args, **kwargs)
                created_paths.append(p)
                return fd, p

            with (
                mock.patch.object(ai_main.tempfile, "mkstemp", side_effect=_track_mkstemp),
                mock.patch.object(ai_main.subprocess, "run", return_value=SimpleNamespace(returncode=1, stderr="boom")),
            ):
                out = ai_main.extract_audio(fake_video)
                self.assertIsNone(out)
                self.assertEqual(len(created_paths), 1)
                self.assertFalse(os.path.exists(created_paths[0]))
        finally:
            for p in (fake_video, fake_wav):
                if os.path.exists(p):
                    os.unlink(p)


class TestCompanionV3(unittest.TestCase):
    def test_no_fabricated_defaults_and_utc_timestamp(self):
        empty = companion.calculate_reflection_readiness()
        self.assertIsNone(empty["readiness_index"])
        for val in empty["metrics_breakdown"].values():
            self.assertIsNone(val)
        self.assertEqual(empty["strengths"], [])
        self.assertEqual(empty["coaching_tips"], [])
        self.assertTrue(empty["generated_at"].endswith("+00:00"))

        partial = companion.calculate_reflection_readiness(
            vocal_metrics={"clarityScore": 80},
            kinematic_metrics={"confidence_score": True},  # bool ignored
            coherence_score=None,
            habit_completion_rate=80,
        )
        self.assertAlmostEqual(partial["readiness_index"], 80.0, places=1)
        self.assertIsNone(partial["metrics_breakdown"]["presence_confidence"])
        self.assertIsNone(partial["metrics_breakdown"]["discourse_coherence"])


if __name__ == "__main__":
    unittest.main()
