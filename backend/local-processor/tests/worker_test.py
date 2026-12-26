import json
import math
import os
import subprocess
import sys
import tempfile
import types
import unittest
import wave
from unittest import mock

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

    class _FakeInfo:
        def __init__(self, language="en", language_probability=0.98):
            self.language = language
            self.language_probability = language_probability

    class _FakeWhisperModel:
        scripted_segments = None
        scripted_info = None
        last_transcribe_kwargs = None

        def __init__(self, *args, **kwargs):
            pass

        def transcribe(self, *args, **kwargs):
            _FakeWhisperModel.last_transcribe_kwargs = dict(kwargs)
            info = _FakeInfo() if _FakeWhisperModel.scripted_info is None else _FakeWhisperModel.scripted_info
            if _FakeWhisperModel.scripted_segments is not None:
                return _FakeWhisperModel.scripted_segments, info
            seg = _FakeSegment(
                "Hello world testing",
                [
                    _FakeWord("Hello", 0.5, 1.0),
                    _FakeWord("world", 1.2, 1.8),
                    _FakeWord("testing", 6.0, 6.5),
                ],
            )
            return [seg], info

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
        if hasattr(worker_whisper.WhisperModel, "scripted_info"):
            worker_whisper.WhisperModel.scripted_info = None
        if hasattr(worker_whisper.WhisperModel, "last_transcribe_kwargs"):
            worker_whisper.WhisperModel.last_transcribe_kwargs = None

    def test_timeline_covers_full_audio_duration_and_emits_word_timestamps(self):
        fd, wav_path = tempfile.mkstemp(suffix=".wav")
        os.close(fd)
        try:
            _write_sine_wav(wav_path, 10)
            res = worker_whisper.analyze_audio(wav_path, "")

            self.assertEqual(res["schema_version"], "3.0")
            self.assertAlmostEqual(res["duration"], 10.0, places=2)
            self.assertEqual(len(res["timeline"]), 2)
            self.assertEqual(res["timeline"][0]["time"], "0-5s")
            self.assertEqual(res["timeline"][1]["time"], "5-10s")
            self.assertEqual(len(res["word_timestamps"]), 3)
            self.assertEqual(res["word_timestamps"][0]["word"], "Hello")
            # True RMS of sine amplitude 4000 is ~2828.43 -> ~-21.28 dBFS
            self.assertAlmostEqual(res["average_rms"], 4000 / math.sqrt(2), delta=25.0)
            self.assertIsNotNone(res["rms_dbfs"])
            self.assertIsNotNone(res["speech_rms_dbfs"])
            # Inter-word gap between 1.8 and 6.0 is 4.2s (>= 0.4s)
            self.assertEqual(res["pause_count"], 1)
            self.assertAlmostEqual(res["max_pause_duration_seconds"], 4.2, places=2)
            self.assertAlmostEqual(res["pause_ratio_percent"], 42.0, places=1)
            # Language metadata captured & no filler-primed initial_prompt
            if hasattr(worker_whisper.WhisperModel, "last_transcribe_kwargs"):
                self.assertNotIn("initial_prompt", worker_whisper.WhisperModel.last_transcribe_kwargs)
                self.assertEqual(res["language"], "en")
                self.assertAlmostEqual(res["language_probability"], 0.98, places=2)
            # No .mp4 alongside temp wav -> posture unavailable instead of fake 0.5
            self.assertFalse(res["posture_available"])
            self.assertIsNone(res["posture_score"])
            self.assertIsNone(res["body_visibility_ratio"])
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
            # Bucket label reflects actual end (0.6s), not padded 5s
            self.assertEqual(short_res["timeline"][0]["time"], "0-0.6s")
            self.assertFalse(short_res["timeline"][0]["wpm_reliable"])
            self.assertIsNone(short_res["timeline"][0]["wpm"])
            self.assertFalse(short_res["pace_variance_available"])
            self.assertIsNone(short_res["wpm_std_dev"])
            self.assertEqual(short_res["reliable_wpm_bucket_count"], 0)
            # Word timestamps clamped to actual audio duration (0.6s)
            for wt in short_res["word_timestamps"]:
                self.assertGreaterEqual(wt["start"], 0.0)
                self.assertLessEqual(wt["end"], 0.6)
                self.assertLessEqual(wt["start"], wt["end"])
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
                self.assertEqual(empty_res["filler_token_count"], 0)
                self.assertIsNone(empty_res["rms_dbfs"])
                self.assertIsNone(empty_res["speech_rms_dbfs"])
                self.assertIsNone(empty_res["pause_ratio_percent"])
                self.assertFalse(empty_res["posture_available"])

                seg = sys.modules["faster_whisper"]._FakeSegment(
                    "Um, I feel like this is, actually, clear, you know, and and steady",
                    [],
                ) if hasattr(sys.modules["faster_whisper"], "_FakeSegment") else None
                if seg is not None:
                    worker_whisper.WhisperModel.scripted_segments = [seg]
                    filler_res = worker_whisper.analyze_audio(wav_path, "")
                    self.assertIn("um", filler_res["filler_words_detected"])
                    self.assertIn("actually", filler_res["filler_words_detected"])
                    self.assertIn("you know", filler_res["filler_words_detected"])
                    self.assertNotIn("like", filler_res["filler_words_detected"])
                    # um(1) + actually(1) + you know(2) = 4 tokens
                    self.assertEqual(filler_res["filler_count"], 3)
                    self.assertEqual(filler_res["filler_token_count"], 4)
                    self.assertEqual(filler_res["stutter_count"], 1)
        finally:
            if os.path.exists(wav_path):
                os.unlink(wav_path)

    def test_filler_word_boundaries_and_inverted_defaults(self):
        # Substring false-positive protection & clean natural usage
        c0, t0, list0 = worker_whisper.detect_fillers(
            "I meant what I said, you seemed calm, and that is a kind offer. "
            "I like coding, I actually enjoy this, and basically it works."
        )
        self.assertEqual((c0, t0, list0), (0, 0, []))

        # Genuine filler contexts + new always fillers (ah, uhm) + phrase token counting
        c1, t1, list1 = worker_whisper.detect_fillers(
            "Ah, uhm, I was, like, nervous. Actually, I'm like ready. Basically, you know, I mean it."
        )
        self.assertIn("ah", list1)
        self.assertIn("uhm", list1)
        self.assertIn("actually", list1)
        self.assertIn("basically", list1)
        self.assertIn("you know", list1)
        self.assertIn("i mean", list1)
        self.assertEqual(list1.count("like"), 2)
        self.assertEqual(c1, 8)
        # 6 single-word fillers + 2 two-word phrases = 10 tokens
        self.assertEqual(t1, 10)

        # Simile / comparison remains non-filler
        c2, _, list2 = worker_whisper.detect_fillers("He was like a mentor. She looks like her mom.")
        self.assertEqual(c2, 0)
        self.assertEqual(list2, [])

    def test_stutter_detection_variants_and_grammatical_double_exclusions(self):
        cnt, events = worker_whisper.detect_stutters(
            "I, I think the-the door and  and b-b-but wait. "
            "I know that that works and she had had enough and we do do fine and it is is ok. "
            "Let us re-read the co-op handbook."
        )
        texts = [e["text"].lower() for e in events]
        self.assertEqual(cnt, 4)
        self.assertIn("i, i", texts)
        self.assertIn("the-the", texts)
        self.assertIn("and  and", texts)
        self.assertIn("b-b-but", texts)
        self.assertNotIn("that that", texts)
        self.assertNotIn("had had", texts)
        self.assertNotIn("do do", texts)
        self.assertNotIn("is is", texts)
        self.assertNotIn("re-read", texts)
        self.assertNotIn("co-op", texts)

    def test_quiet_recording_preserves_transcribed_bucket_wpm_and_exact_tail_label(self):
        words = [
            {"word": "quiet", "start": 0.5 + i * 0.4, "end": 0.7 + i * 0.4}
            for i in range(10)
        ] + [
            {"word": "tail", "start": 5.2, "end": 5.4},
        ]
        timeline = [{"time": i * 0.25, "rms": 180.0} for i in range(23)]
        agg, std_dev, rel_cnt = worker_whisper.compute_wpm_timeline_and_std_dev(
            words, timeline, audio_duration=5.53
        )
        # Bucket 0 has quiet RMS (<500) BUT 10 real transcribed words -> must NOT be zeroed!
        self.assertEqual(agg[0]["time"], "0-5s")
        self.assertEqual(agg[0]["wpm"], 120)
        self.assertTrue(agg[0]["wpm_reliable"])
        # Trailing 0.53s bucket has exact label "5-5.53s" and wpm=None
        self.assertEqual(agg[1]["time"], "5-5.53s")
        self.assertIsNone(agg[1]["wpm"])
        self.assertFalse(agg[1]["wpm_reliable"])
        self.assertEqual(rel_cnt, 1)
        self.assertIsNone(std_dev)

    def test_partial_tail_pace_boundary_durations_and_genuine_pauses(self):
        def _build_synthetic_words_and_timeline(duration_sec, words_per_sec, muted_buckets=()):
            step = 1.0 / words_per_sec
            words = []
            t = 0.25
            while t < duration_sec - 0.15:
                end_t = min(duration_sec, t + 0.15)
                mid_bucket = int(((t + end_t) / 2.0) // 5.0)
                if mid_bucket not in muted_buckets:
                    words.append({"word": "word", "start": t, "end": end_t})
                t += step

            timeline = []
            cur = 0.0
            while cur < duration_sec:
                b_idx = int(cur // 5.0)
                rms = 50.0 if b_idx in muted_buckets else 3200.0
                timeline.append({"time": cur, "rms": rms})
                cur += 0.25
            return words, timeline

        for short_dur, expected_buckets, expected_reliable in ((3.0, 1, 0), (5.0, 1, 1), (8.9, 2, 1)):
            for label, wps in (("slow", 1.6), ("normal", 2.4), ("fast", 3.4)):
                words, timeline = _build_synthetic_words_and_timeline(short_dur, wps)
                agg, std_dev, reliable_cnt = worker_whisper.compute_wpm_timeline_and_std_dev(
                    words, timeline, short_dur
                )
                self.assertEqual(len(agg), expected_buckets, msg=f"{label} bucket count mismatch at {short_dur}s")
                self.assertEqual(reliable_cnt, expected_reliable, msg=f"{label} reliable count mismatch at {short_dur}s")
                self.assertIsNone(std_dev, msg=f"{label} std_dev must be None for {short_dur}s (< 2 reliable buckets)")
                if short_dur in (3.0, 8.9):
                    self.assertIsNone(agg[-1]["wpm"])
                    self.assertFalse(agg[-1]["wpm_reliable"])
                    self.assertEqual(agg[-1]["wpm_unavailable_reason"], "insufficient_window_duration")

        even_words = [
            {"word": "w", "start": 0.2 + i * 0.45, "end": 0.35 + i * 0.45} for i in range(10)
        ] + [
            {"word": "w", "start": 5.2 + i * 0.45, "end": 5.35 + i * 0.45} for i in range(8)
        ]
        _, tl_9s = _build_synthetic_words_and_timeline(9.0, 2.0)
        agg_9s, std_9s, rel_9s = worker_whisper.compute_wpm_timeline_and_std_dev(even_words, tl_9s, 9.0)
        self.assertEqual(rel_9s, 2)
        self.assertEqual(std_9s, 0.0)
        self.assertTrue(agg_9s[0]["wpm_reliable"])
        self.assertTrue(agg_9s[1]["wpm_reliable"])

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
                self.assertLessEqual(std_m, 15.0)

                unmuted_words, unmuted_tl = _build_synthetic_words_and_timeline(duration_sec, wps)
                agg_u, std_u, _ = worker_whisper.compute_wpm_timeline_and_std_dev(
                    unmuted_words, unmuted_tl, duration_sec
                )
                self.assertIsNone(agg_u[-1]["wpm"])
                self.assertFalse(agg_u[-1]["wpm_reliable"])
                self.assertLessEqual(std_u, 15.0)

        for duration_sec, expected_len in ((9.9, 2), (10.0, 2), (14.9, 3), (15.0, 3)):
            words, timeline = _build_synthetic_words_and_timeline(duration_sec, 2.4)
            agg, std_dev, rel_cnt = worker_whisper.compute_wpm_timeline_and_std_dev(words, timeline, duration_sec)
            self.assertEqual(len(agg), expected_len)
            self.assertEqual(rel_cnt, expected_len)
            self.assertLessEqual(std_dev, 12.0)

        paused_words, paused_timeline = _build_synthetic_words_and_timeline(15.0, 2.4, muted_buckets=(1,))
        paused_agg, paused_std, paused_rel = worker_whisper.compute_wpm_timeline_and_std_dev(
            paused_words, paused_timeline, 15.0
        )
        self.assertEqual(paused_agg[1]["wpm"], 0)
        self.assertEqual(paused_rel, 3)
        self.assertGreater(paused_std, 40.0)

    def test_keep_wav_flag_and_no_audio_stream_graceful_json(self):
        fd_in, fake_mp4 = tempfile.mkstemp(suffix=".mp4")
        os.close(fd_in)
        keep_dir = tempfile.mkdtemp()
        keep_wav = os.path.join(keep_dir, "kept.wav")
        try:
            # 1. --keep-wav keeps extracted WAV and emits extracted_wav_path
            def _fake_extract(video_path, audio_path):
                _write_sine_wav(audio_path, 2.0)

            buf_stdout = []
            with (
                mock.patch.object(worker_whisper, "probe_media_streams", return_value={"has_audio": True, "has_video": False, "duration": 2.0, "probe_error": None}),
                mock.patch.object(worker_whisper, "extract_audio", side_effect=_fake_extract),
                mock.patch("builtins.print", side_effect=lambda *a, **k: buf_stdout.append(a[0]) if k.get("file") is None else None),
            ):
                worker_whisper.main([fake_mp4, "rec-keep", "--keep-wav", keep_wav])

            self.assertTrue(os.path.exists(keep_wav))
            payload = json.loads(buf_stdout[-1])
            self.assertEqual(payload["extracted_wav_path"], keep_wav)
            self.assertEqual(payload["recording_id"], "rec-keep")

            # 2. No audio stream emits structured JSON instead of crashing
            buf_stdout.clear()
            with (
                mock.patch.object(worker_whisper, "probe_media_streams", return_value={"has_audio": False, "has_video": False, "duration": 4.0, "probe_error": None}),
                mock.patch("builtins.print", side_effect=lambda *a, **k: buf_stdout.append(a[0]) if k.get("file") is None else None),
            ):
                worker_whisper.main([fake_mp4, "rec-no-audio", "--keep-wav", keep_wav])

            no_audio_payload = json.loads(buf_stdout[-1])
            self.assertFalse(no_audio_payload["audio_available"])
            self.assertEqual(no_audio_payload["transcript"], "")
            self.assertIsNone(no_audio_payload["extracted_wav_path"])
            self.assertIn("audio", no_audio_payload["unavailable_reasons"])
        finally:
            if os.path.exists(fake_mp4):
                os.unlink(fake_mp4)
            if os.path.exists(keep_wav):
                os.unlink(keep_wav)
            if os.path.isdir(keep_dir):
                os.rmdir(keep_dir)

    def test_whisper_model_loading_cached_offline_and_online_paths(self):
        orig_model = worker_whisper.WhisperModel
        orig_offline = os.environ.get("WHISPER_OFFLINE")
        orig_hf = os.environ.get("HF_HUB_OFFLINE")
        calls = []

        try:
            class _CachedHit:
                def __init__(self, model_name, **kwargs):
                    calls.append((model_name, kwargs.get("local_files_only")))

            worker_whisper.WhisperModel = _CachedHit
            os.environ.pop("WHISPER_OFFLINE", None)
            os.environ.pop("HF_HUB_OFFLINE", None)
            m = worker_whisper.load_whisper_model("tiny.en")
            self.assertIsInstance(m, _CachedHit)
            self.assertEqual(calls, [("tiny.en", True)])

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
