import math
import os
import sys
import tempfile
import types
import unittest
import wave
import numpy as np

# Stub heavy optional modules if not installed in unit-test environment
if "faster_whisper" not in sys.modules:
    fw_mod = types.ModuleType("faster_whisper")

    class _FakeWord:
        def __init__(self, word, start, end):
            self.word = word
            self.start = start
            self.end = end

    class _FakeSegment:
        def __init__(self, text, words):
            self.text = text
            self.words = words

    class _FakeWhisperModel:
        scripted_segments = None

        def __init__(self, *args, **kwargs):
            pass

        def transcribe(self, *args, **kwargs):
            if _FakeWhisperModel.scripted_segments is not None:
                return _FakeWhisperModel.scripted_segments, None
            seg = _FakeSegment(
                "Hello world testing",
                [
                    _FakeWord("Hello", 0.5, 1.0),
                    _FakeWord("world", 1.2, 1.8),
                    _FakeWord("testing", 6.0, 6.5),
                ],
            )
            return [seg], None

    fw_mod.WhisperModel = _FakeWhisperModel
    sys.modules["faster_whisper"] = fw_mod

sys.path.insert(0, os.path.abspath(os.path.join(os.path.dirname(__file__), "..")))
import worker_whisper  # noqa: E402


def _write_sine_wav(path, duration_sec, amplitude=4000):
    sample_rate = 16000
    t = np.linspace(0, duration_sec, int(sample_rate * duration_sec), endpoint=False)
    pcm = (np.sin(2 * math.pi * 440 * t) * amplitude).astype(np.int16)
    with wave.open(path, "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(sample_rate)
        wf.writeframes(pcm.tobytes())


class TestWorkerWhisper(unittest.TestCase):
    def tearDown(self):
        if hasattr(worker_whisper.WhisperModel, "scripted_segments"):
            worker_whisper.WhisperModel.scripted_segments = None

    def test_timeline_covers_full_audio_duration_and_emits_word_timestamps(self):
        fd, wav_path = tempfile.mkstemp(suffix=".wav")
        os.close(fd)
        try:
            _write_sine_wav(wav_path, 10)
            res = worker_whisper.analyze_audio(wav_path, "")

            self.assertAlmostEqual(res["duration"], 10.0, places=2)
            # 10s audio with 5s buckets must produce 2 buckets ("0-5s", "5-10s"), not 1 truncated bucket
            self.assertEqual(len(res["timeline"]), 2)
            self.assertEqual(res["timeline"][0]["time"], "0-5s")
            self.assertEqual(res["timeline"][1]["time"], "5-10s")
            self.assertEqual(len(res["word_timestamps"]), 3)
            self.assertEqual(res["word_timestamps"][0]["word"], "Hello")
            # No .mp4 alongside temp wav -> posture unavailable instead of fake 0.5
            self.assertFalse(res["posture_available"])
            self.assertIsNone(res["posture_score"])
        finally:
            if os.path.exists(wav_path):
                os.unlink(wav_path)

    def test_long_recording_and_short_recording_durations(self):
        fd_long, long_wav = tempfile.mkstemp(suffix=".wav")
        fd_short, short_wav = tempfile.mkstemp(suffix=".wav")
        os.close(fd_long)
        os.close(fd_short)
        try:
            _write_sine_wav(long_wav, 65)
            long_res = worker_whisper.analyze_audio(long_wav, "")
            self.assertAlmostEqual(long_res["duration"], 65.0, places=1)
            self.assertEqual(len(long_res["timeline"]), 13)
            self.assertEqual(long_res["timeline"][-1]["time"], "60-65s")

            _write_sine_wav(short_wav, 0.6)
            short_res = worker_whisper.analyze_audio(short_wav, "")
            self.assertAlmostEqual(short_res["duration"], 0.6, places=2)
            self.assertEqual(len(short_res["timeline"]), 1)
            self.assertEqual(short_res["timeline"][0]["time"], "0-5s")
            self.assertFalse(short_res["timeline"][0]["wpm_reliable"])
            self.assertIsNone(short_res["timeline"][0]["wpm"])
            self.assertFalse(short_res["pace_variance_available"])
            self.assertIsNone(short_res["wpm_std_dev"])
            self.assertEqual(short_res["reliable_wpm_bucket_count"], 0)
        finally:
            for p in (long_wav, short_wav):
                if os.path.exists(p):
                    os.unlink(p)

    def test_empty_transcript_and_context_aware_fillers(self):
        fd, wav_path = tempfile.mkstemp(suffix=".wav")
        os.close(fd)
        try:
            _write_sine_wav(wav_path, 6, amplitude=0)
            if hasattr(worker_whisper.WhisperModel, "scripted_segments"):
                worker_whisper.WhisperModel.scripted_segments = []
                empty_res = worker_whisper.analyze_audio(wav_path, "")
                self.assertEqual(empty_res["transcript"], "")
                self.assertEqual(empty_res["word_timestamps"], [])
                self.assertEqual(empty_res["filler_count"], 0)
                self.assertFalse(empty_res["posture_available"])

                # Context-aware filler check: "feel like" is valid comparison, leading "Um" / "actually" / "you know" + stutter are counted
                seg = sys.modules["faster_whisper"]._FakeSegment(
                    "Um I feel like this is actually clear you know and and steady",
                    [],
                ) if hasattr(sys.modules["faster_whisper"], "_FakeSegment") else None
                if seg is not None:
                    worker_whisper.WhisperModel.scripted_segments = [seg]
                    filler_res = worker_whisper.analyze_audio(wav_path, "")
                    self.assertIn("um", filler_res["filler_words_detected"])
                    self.assertIn("actually", filler_res["filler_words_detected"])
                    self.assertIn("you know", filler_res["filler_words_detected"])
                    self.assertNotIn("like", filler_res["filler_words_detected"])
                    self.assertEqual(filler_res["stutter_count"], 1)
        finally:
            if os.path.exists(wav_path):
                os.unlink(wav_path)


    def test_partial_tail_pace_boundary_durations_and_genuine_pauses(self):
        def _build_synthetic_words_and_timeline(duration_sec, words_per_sec, muted_buckets=()):
            step = 1.0 / words_per_sec
            words = []
            t = 0.25
            while t < duration_sec - 0.15:
                b_idx = int(t // 5.0)
                if b_idx not in muted_buckets:
                    words.append({"word": "word", "start": t, "end": min(duration_sec, t + 0.15)})
                t += step

            timeline = []
            cur = 0.0
            while cur < duration_sec:
                b_idx = int(cur // 5.0)
                rms = 50.0 if b_idx in muted_buckets else 3200.0
                timeline.append({"time": cur, "rms": rms})
                cur += 0.25
            return words, timeline

        # Insufficient reliable observations (< 2 reliable >= 4.0s windows):
        # 3s (0 reliable), 5s (1 reliable), and 8.9s (1 reliable + 3.9s partial tail)
        # must report wpm_std_dev = None rather than fabricating zero variance.
        for short_dur, expected_buckets, expected_reliable in ((3.0, 1, 0), (5.0, 1, 1), (8.9, 2, 1)):
            for label, wps in (("slow", 1.6), ("normal", 2.4), ("fast", 3.4)):
                words, timeline = _build_synthetic_words_and_timeline(short_dur, wps)
                agg, std_dev, reliable_cnt = worker_whisper.compute_wpm_timeline_and_std_dev(
                    words, timeline, short_dur
                )
                self.assertEqual(len(agg), expected_buckets, msg=f"{label} bucket count mismatch at {short_dur}s")
                self.assertEqual(reliable_cnt, expected_reliable, msg=f"{label} reliable count mismatch at {short_dur}s")
                self.assertIsNone(std_dev, msg=f"{label} std_dev must be None for {short_dur}s (< 2 reliable buckets)")
                # Any unmuted window shorter than 4.0s must expose wpm=None rather than fabricated 5s scaling
                if short_dur in (3.0, 8.9):
                    self.assertIsNone(agg[-1]["wpm"], msg=f"Unreliable unmuted window at {short_dur}s must emit wpm=None")
                    self.assertFalse(agg[-1]["wpm_reliable"])
                    self.assertEqual(agg[-1]["wpm_unavailable_reason"], "insufficient_window_duration")

        # Minimum boundary 9.0s (5.0s + 4.0s >= 4.0s) and identical >= 2 buckets preserve genuine 0.0 variance
        even_words = [
            {"word": "w", "start": 0.2 + i * 0.45, "end": 0.35 + i * 0.45} for i in range(10)
        ] + [
            {"word": "w", "start": 5.2 + i * 0.45, "end": 5.35 + i * 0.45} for i in range(8)
        ]
        _, tl_9s = _build_synthetic_words_and_timeline(9.0, 2.0)
        agg_9s, std_9s, rel_9s = worker_whisper.compute_wpm_timeline_and_std_dev(even_words, tl_9s, 9.0)
        self.assertEqual(rel_9s, 2)
        self.assertIsNotNone(std_9s)
        self.assertEqual(std_9s, 0.0)
        self.assertTrue(agg_9s[0]["wpm_reliable"])
        self.assertTrue(agg_9s[1]["wpm_reliable"])

        # Partial trailing buckets shorter than 4.0s (10.53s -> 0.53s tail, 13.35s, 15.1s, 18.56s):
        # - when muted (avg_rms < 500), timeline wpm is 0 (genuine silence preserved)
        # - when unmuted, timeline wpm is None / unreliable (never displays 5s-scaled WPM)
        # - excluded from wpm_std_dev across slow, normal, and fast delivery
        for duration_sec in (10.1, 10.53, 13.35, 15.1, 18.56):
            tail_bucket = int(duration_sec // 5.0)
            for label, wps in (("slow", 1.6), ("normal", 2.4), ("fast", 3.4)):
                muted_words, muted_tl = _build_synthetic_words_and_timeline(
                    duration_sec, wps, muted_buckets=(tail_bucket,)
                )
                agg_m, std_m, _ = worker_whisper.compute_wpm_timeline_and_std_dev(
                    muted_words, muted_tl, duration_sec
                )
                self.assertEqual(agg_m[-1]["wpm"], 0, msg=f"{label} muted tail should stay 0 at {duration_sec}s")
                self.assertFalse(agg_m[-1]["wpm_reliable"])
                self.assertIsNotNone(std_m)
                self.assertLessEqual(std_m, 15.0, msg=f"{label} steady std_dev inflated at {duration_sec}s: {std_m}")

                unmuted_words, unmuted_tl = _build_synthetic_words_and_timeline(duration_sec, wps)
                agg_u, std_u, _ = worker_whisper.compute_wpm_timeline_and_std_dev(
                    unmuted_words, unmuted_tl, duration_sec
                )
                self.assertIsNone(agg_u[-1]["wpm"], msg=f"{label} unmuted partial tail must be None at {duration_sec}s")
                self.assertFalse(agg_u[-1]["wpm_reliable"])
                self.assertLessEqual(std_u, 15.0)

        # Substantial final buckets (9.9s -> 4.9s, 10.0s, 14.9s -> 4.9s, 15.0s) stay included & normalized
        for duration_sec, expected_len in ((9.9, 2), (10.0, 2), (14.9, 3), (15.0, 3)):
            words, timeline = _build_synthetic_words_and_timeline(duration_sec, 2.4)
            agg, std_dev, rel_cnt = worker_whisper.compute_wpm_timeline_and_std_dev(words, timeline, duration_sec)
            self.assertEqual(len(agg), expected_len)
            self.assertEqual(rel_cnt, expected_len)
            self.assertLessEqual(std_dev, 12.0, msg=f"Normalized {duration_sec}s steady variance too high: {std_dev}")

        # Genuine silent pause inside a full middle bucket (5-10s of 15.0s) must still raise std_dev
        paused_words, paused_timeline = _build_synthetic_words_and_timeline(15.0, 2.4, muted_buckets=(1,))
        paused_agg, paused_std, paused_rel = worker_whisper.compute_wpm_timeline_and_std_dev(
            paused_words, paused_timeline, 15.0
        )
        self.assertEqual(paused_agg[1]["wpm"], 0)
        self.assertEqual(paused_rel, 3)
        self.assertGreater(paused_std, 40.0)

    def test_whisper_model_loading_cached_offline_and_online_paths(self):
        orig_model = worker_whisper.WhisperModel
        orig_offline = os.environ.get("WHISPER_OFFLINE")
        orig_hf = os.environ.get("HF_HUB_OFFLINE")
        calls = []

        try:
            # 1. Cached hit: local_files_only=True succeeds without network download
            class _CachedHit:
                def __init__(self, model_name, **kwargs):
                    calls.append((model_name, kwargs.get("local_files_only")))

            worker_whisper.WhisperModel = _CachedHit
            os.environ.pop("WHISPER_OFFLINE", None)
            os.environ.pop("HF_HUB_OFFLINE", None)
            m = worker_whisper.load_whisper_model("tiny.en")
            self.assertIsInstance(m, _CachedHit)
            self.assertEqual(calls, [("tiny.en", True)])

            # 2. Offline miss: WHISPER_OFFLINE=1 fails explicitly and never attempts online download
            calls.clear()

            class _OfflineMiss:
                def __init__(self, model_name, **kwargs):
                    calls.append((model_name, kwargs.get("local_files_only")))
                    raise FileNotFoundError("not cached locally")

            worker_whisper.WhisperModel = _OfflineMiss
            os.environ["WHISPER_OFFLINE"] = "true"
            with self.assertRaises(RuntimeError) as ctx:
                worker_whisper.load_whisper_model("tiny.en")
            self.assertIn("Offline Whisper mode enabled", str(ctx.exception))
            self.assertEqual(calls, [("tiny.en", True)])

            # 3. Online fallback: local_files_only=True misses, falls back to local_files_only=False
            calls.clear()

            class _OnlineFallback:
                def __init__(self, model_name, **kwargs):
                    local_only = kwargs.get("local_files_only")
                    calls.append((model_name, local_only))
                    if local_only:
                        raise FileNotFoundError("cache miss")

            worker_whisper.WhisperModel = _OnlineFallback
            os.environ["WHISPER_OFFLINE"] = "false"
            m3 = worker_whisper.load_whisper_model("tiny.en")
            self.assertIsInstance(m3, _OnlineFallback)
            self.assertEqual(calls, [("tiny.en", True), ("tiny.en", False)])

            # 4. Total failure: offline disabled and network download fails -> explicit RuntimeError
            calls.clear()
            worker_whisper.WhisperModel = _OfflineMiss
            with self.assertRaises(RuntimeError) as ctx2:
                worker_whisper.load_whisper_model("missing-model")
            self.assertIn("missing-model", str(ctx2.exception))
            self.assertEqual(calls, [("missing-model", True), ("missing-model", False)])
        finally:
            worker_whisper.WhisperModel = orig_model
            if orig_offline is None:
                os.environ.pop("WHISPER_OFFLINE", None)
            else:
                os.environ["WHISPER_OFFLINE"] = orig_offline
            if orig_hf is None:
                os.environ.pop("HF_HUB_OFFLINE", None)
            else:
                os.environ["HF_HUB_OFFLINE"] = orig_hf


if __name__ == "__main__":
    unittest.main()
