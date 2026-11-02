import asyncio
import json
import tempfile
import unittest
from pathlib import Path
from types import SimpleNamespace
import evaluate

ROOT = Path(__file__).resolve().parent


class EvaluationTest(unittest.TestCase):
    def setUp(self):
        self.cases = evaluate.load_cases(ROOT / "data/cases.jsonl", ROOT / "data/corpus.json")
        self.case = self.cases[0]
        self.capture = {"id": self.case["id"], "origin": "manual_capture",
                        "response": "actual test text", "generation_model": "test-model",
                        "embedding_model": "test-embedding", "captured_at": "2026-11-02T00:00:00Z",
                        "retrieved_source_ids": ["product:6796"], "retrieved_contexts": ["test context"]}

    def test_all_question_references_exist_and_negative_cases_are_separate(self):
        self.assertEqual(len(self.cases), 10)
        self.assertEqual(sum(c["should_abstain"] for c in self.cases), 2)

    def test_synthetic_answers_cannot_be_submitted_as_real_captures(self):
        self.capture["origin"] = "synthetic_demo"
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "responses.jsonl"
            path.write_text(json.dumps(self.capture), encoding="utf-8")
            with self.assertRaisesRegex(ValueError, "real captured"):
                evaluate.load_captures(path, self.cases)

    def test_undefined_and_failed_scores_are_not_reported_as_zero(self):
        class Undefined:
            async def ascore(self, **kwargs): return SimpleNamespace(value=float("nan"))
        class Failing:
            async def ascore(self, **kwargs): raise RuntimeError("private provider error")
        row = asyncio.run(evaluate.score_case(self.case, self.capture,
                         {"faithfulness": Undefined(), "context_precision": Failing()}))
        summary = evaluate.summarize([row])
        self.assertIsNone(summary["faithfulness"]["mean"])
        self.assertEqual(summary["faithfulness"]["count"], 0)
        self.assertEqual(summary["evaluation_error_cases"], 1)
        self.assertNotIn("private provider", json.dumps(row))
        self.assertEqual(summary["hit_at_retrieved_k"]["mean"], 1)

    def test_empty_retrieval_counts_as_miss_without_fake_judge_score(self):
        self.capture["retrieved_source_ids"] = []
        self.capture["retrieved_contexts"] = []
        row = asyncio.run(evaluate.score_case(self.case, self.capture, {}))
        self.assertEqual(row["status"], "retrieval_empty")
        self.assertEqual(row["hit_at_retrieved_k"], 0)
        self.assertIsNone(row["faithfulness"])

    def test_negative_cases_require_human_review_and_are_excluded_from_means(self):
        class MustNotRun:
            async def ascore(self, **kwargs): raise AssertionError("Must not call judge")
        negative = next(c for c in self.cases if c["should_abstain"])
        row = asyncio.run(evaluate.score_case(negative, self.capture, {"faithfulness": MustNotRun()}))
        summary = evaluate.summarize([row])
        self.assertEqual(summary["manual_review_cases"], 1)
        self.assertEqual(summary["answerable_cases"], 0)
        self.assertIsNone(summary["hit_at_retrieved_k"]["mean"])

    def test_duplicate_capture_ids_are_rejected(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "responses.jsonl"
            path.write_text((json.dumps(self.capture) + "\n") * 2, encoding="utf-8")
            with self.assertRaisesRegex(ValueError, "duplicate"):
                evaluate.load_captures(path, self.cases)


if __name__ == "__main__":
    unittest.main()
