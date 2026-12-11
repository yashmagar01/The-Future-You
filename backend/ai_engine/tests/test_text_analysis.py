import os
import sys
import unittest

sys.path.insert(0, os.path.abspath(os.path.join(os.path.dirname(__file__), "..")))
import text_analysis  # noqa: E402


class TestTextAnalysisCoherence(unittest.TestCase):
    def test_empty_and_unpunctuated_transcripts_return_explicit_notes(self):
        empty_res = text_analysis.calculate_coherence("   ")
        self.assertEqual(empty_res["flow_score"], 0.0)
        self.assertEqual(empty_res["sentence_count"], 0)
        self.assertEqual(empty_res["coherence_timeline"], [])
        self.assertIn("note", empty_res)

        unpunctuated = (
            "hello everyone today I want to share my thoughts about speaking "
            "clearly without stopping for punctuation at all"
        )
        single_res = text_analysis.calculate_coherence(unpunctuated)
        self.assertEqual(single_res["sentence_count"], 1)
        self.assertEqual(single_res["coherence_timeline"], [])
        self.assertIn("note", single_res)

    def test_sentence_segmentation_filters_tiny_fragments(self):
        # Short <=5 char fragments ("Hi.", "Ok!") are excluded by segmentation filter
        res = text_analysis.calculate_coherence("Hi. Ok! Only one substantial sentence remains here.")
        self.assertEqual(res["sentence_count"], 1)
        self.assertIn("note", res)

    def test_cohesive_repetitive_unrelated_and_progressive_archetypes(self):
        cohesive = (
            "Today I focused on project planning. "
            "Our team reviewed the engineering schedule carefully. "
            "Clear milestones kept everyone aligned on the release plan."
        )
        repetitive = (
            "I want to communicate clearly every day. "
            "I want to communicate clearly every day. "
            "I want to communicate clearly every day."
        )
        unrelated = (
            "Quarterly budgets require disciplined forecasting. "
            "Fresh garlic improves roasted vegetables nicely. "
            "Database migrations enforce strict schema constraints."
        )
        progressive = (
            "Last month customer signups dropped suddenly. "
            "We traced the friction to a slow onboarding form. "
            "Removing two unnecessary fields doubled completion within a week."
        )

        cohesive_res = text_analysis.calculate_coherence(cohesive)
        repetitive_res = text_analysis.calculate_coherence(repetitive)
        unrelated_res = text_analysis.calculate_coherence(unrelated)
        progressive_res = text_analysis.calculate_coherence(progressive)

        for name, res in (
            ("cohesive", cohesive_res),
            ("repetitive", repetitive_res),
            ("unrelated", unrelated_res),
            ("progressive", progressive_res),
        ):
            self.assertEqual(res["sentence_count"], 3, msg=f"{name} sentence_count mismatch")
            self.assertEqual(len(res["coherence_timeline"]), 2, msg=f"{name} timeline length mismatch")
            self.assertNotIn("error", res, msg=f"{name} unexpected error")

        # Cohesive topical speech scores clearly higher than completely unrelated jumps
        self.assertGreater(cohesive_res["flow_score"], unrelated_res["flow_score"])
        # Exact repetition saturates near 1.0, illustrating why cosine measures topical overlap rather than rhetoric
        self.assertGreater(repetitive_res["flow_score"], cohesive_res["flow_score"])
        self.assertGreaterEqual(repetitive_res["flow_score"], 0.99)
        # Progressive problem->cause->solution shifts concrete terms, keeping raw cosine lower than tight topical overlap
        self.assertLess(progressive_res["flow_score"], cohesive_res["flow_score"])


if __name__ == "__main__":
    unittest.main()
