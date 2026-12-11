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


if __name__ == "__main__":
    unittest.main()
