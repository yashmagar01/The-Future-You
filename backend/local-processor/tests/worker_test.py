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
        def __init__(self, *args, **kwargs):
            pass

        def transcribe(self, *args, **kwargs):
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


class TestWorkerWhisper(unittest.TestCase):
    def test_timeline_covers_full_audio_duration_and_emits_word_timestamps(self):
        fd, wav_path = tempfile.mkstemp(suffix=".wav")
        os.close(fd)
        try:
            sample_rate = 16000
            duration_sec = 10
            t = np.linspace(0, duration_sec, sample_rate * duration_sec, endpoint=False)
            pcm = (np.sin(2 * math.pi * 440 * t) * 4000).astype(np.int16)

            with wave.open(wav_path, "wb") as wf:
                wf.setnchannels(1)
                wf.setsampwidth(2)
                wf.setframerate(sample_rate)
                wf.writeframes(pcm.tobytes())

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


if __name__ == "__main__":
    unittest.main()
