"""Evaluate captured RAG outputs. This program does not generate chatbot answers."""
from __future__ import annotations
import argparse
import asyncio
import hashlib
import importlib.metadata
import json
import math
import os
from datetime import datetime, timezone
from pathlib import Path

os.environ.setdefault("RAGAS_DO_NOT_TRACK", "true")
ROOT = Path(__file__).resolve().parent


def read_jsonl(path):
    rows = []
    for number, line in enumerate(Path(path).read_text(encoding="utf-8-sig").splitlines(), 1):
        if line.strip():
            try:
                rows.append(json.loads(line))
            except json.JSONDecodeError as error:
                raise ValueError(f"Invalid JSON on line {number}") from error
    return rows


def load_cases(path, corpus_path):
    corpus = json.loads(Path(corpus_path).read_text(encoding="utf-8-sig"))
    by_id = {doc["source_id"]: doc for doc in corpus}
    if len(by_id) != len(corpus):
        raise ValueError("Duplicate corpus source IDs")
    rows = read_jsonl(path)
    seen = set()
    for row in rows:
        for field in ("id", "user_input", "reference", "query_type"):
            if not isinstance(row.get(field), str) or not row[field].strip():
                raise ValueError(f"Missing text field: {field}")
        if row["id"] in seen:
            raise ValueError("Duplicate case ID")
        seen.add(row["id"])
        if type(row.get("should_abstain")) is not bool:
            raise ValueError("should_abstain must be boolean")
        ids = row.get("expected_source_ids")
        if not isinstance(ids, list) or any(sid not in by_id for sid in ids):
            raise ValueError("Unknown expected source ID")
        if not row["should_abstain"] and not ids:
            raise ValueError("Answerable cases need expected source IDs")
        if any(by_id[sid]["type"] != row["query_type"] for sid in ids):
            raise ValueError("Expected source type differs from question type")
    if not rows:
        raise ValueError("Empty case set")
    return rows


def load_captures(path, cases):
    rows = read_jsonl(path)
    captures = {}
    known = {row["id"]: row for row in cases}
    for row in rows:
        if row.get("id") not in known or row["id"] in captures:
            raise ValueError("Unknown or duplicate capture ID")
        if row.get("origin") not in ("spring_ai_capture", "manual_capture"):
            raise ValueError("Use real captured outputs, not synthetic/example answers")
        for field in ("response", "generation_model", "embedding_model", "captured_at"):
            if not isinstance(row.get(field), str) or not row[field].strip():
                raise ValueError(f"Missing capture field: {field}")
        texts = row.get("retrieved_contexts")
        ids = row.get("retrieved_source_ids")
        if not isinstance(texts, list) or not isinstance(ids, list) or len(texts) != len(ids):
            raise ValueError("Retrieved contexts and IDs must be matching lists")
        if any(not isinstance(text, str) or not text.strip() for text in texts):
            raise ValueError("Retrieved contexts must contain actual nonempty text")
        if any(not isinstance(sid, str) or not sid.strip() for sid in ids):
            raise ValueError("Retrieved source IDs must be strings")
        if any(text.startswith("<") and text.endswith(">") for text in texts + [row["response"]]):
            raise ValueError("Replace placeholders with actual captured outputs")
        elapsed = row.get("total_latency_ms")
        if elapsed is not None and (type(elapsed) not in (int, float) or elapsed < 0 or not math.isfinite(elapsed)):
            raise ValueError("Latency must be finite nonnegative milliseconds")
        captures[row["id"]] = row
    return captures


async def score_case(case, captured, scorers):
    contexts = captured["retrieved_contexts"]
    expected = set(case["expected_source_ids"])
    row = {"id": case["id"], "query_type": case["query_type"],
           "origin": captured["origin"], "generation_model": captured["generation_model"],
           "embedding_model": captured["embedding_model"],
           "captured_at": captured["captured_at"],
           "total_latency_ms": captured.get("total_latency_ms"),
           "retrieved_source_ids": captured["retrieved_source_ids"],
           "hit_at_retrieved_k": int(bool(expected.intersection(captured["retrieved_source_ids"]))) if expected else None,
           "faithfulness": None, "context_precision": None, "errors": []}
    if case["should_abstain"]:
        row["status"] = "manual_abstention_review_required"
        return row
    if not contexts:
        row["status"] = "retrieval_empty"
        return row
    arguments = {
        "faithfulness": {"user_input": case["user_input"], "response": captured["response"], "retrieved_contexts": contexts},
        "context_precision": {"user_input": case["user_input"], "reference": case["reference"], "retrieved_contexts": contexts}}
    for name, scorer in scorers.items():
        try:
            result = await asyncio.wait_for(scorer.ascore(**arguments[name]), timeout=120)
            value = float(result.value)
            if not math.isfinite(value) or not 0 <= value <= 1:
                raise ValueError("Undefined metric")
            row[name] = value
        except Exception as error:
            # Do not serialize provider exception text: it can contain input data or credentials.
            row["errors"].append({"metric": name, "error_type": type(error).__name__})
    row["status"] = "scored" if not row["errors"] else "evaluation_error"
    return row


def summarize(rows):
    summary = {"captured_cases": len(rows),
               "answerable_cases": sum(r["status"] != "manual_abstention_review_required" for r in rows),
               "manual_review_cases": sum(r["status"] == "manual_abstention_review_required" for r in rows),
               "empty_retrieval_cases": sum(r["status"] == "retrieval_empty" for r in rows),
               "evaluation_error_cases": sum(bool(r["errors"]) for r in rows)}
    for name in ("faithfulness", "context_precision", "hit_at_retrieved_k"):
        values = [r[name] for r in rows if r[name] is not None]
        summary[name] = {"mean": sum(values) / len(values) if values else None, "count": len(values)}
    return summary


def fingerprint(path):
    return hashlib.sha256(Path(path).read_bytes()).hexdigest()


async def evaluate(args, cases, captures):
    from dotenv import load_dotenv
    if args.env_file:
        load_dotenv(args.env_file, override=False)
    if not os.environ.get("OPENAI_API_KEY"):
        raise ValueError("OPENAI_API_KEY is required; keep it in a local ignored .env file")
    if not 1 <= args.limit <= 10:
        raise ValueError("limit must be 1..10 for this small evaluation")
    selected = cases[:args.limit]
    if any(row["id"] not in captures for row in selected):
        raise ValueError("Selected cases are missing actual chatbot captures")
    output = Path(args.output)
    output.mkdir(parents=True, exist_ok=False)
    from openai import AsyncOpenAI
    from ragas.llms import llm_factory
    from ragas.metrics.collections import Faithfulness, ContextPrecision
    metadata = {"started_at": datetime.now(timezone.utc).isoformat(),
                "evaluator_model": args.model, "ragas": importlib.metadata.version("ragas"),
                "cases_sha256": fingerprint(args.cases), "corpus_sha256": fingerprint(args.corpus),
                "captures_sha256": fingerprint(args.responses),
                "reference_status": "draft_pending_user_review", "evaluation_type": "small_development_set",
                "limitation": "Scores are LLM judgments, not proof of factual correctness or full-catalog quality"}
    (output / "metadata.json").write_text(json.dumps(metadata, ensure_ascii=False, indent=2), encoding="utf-8")
    rows = []
    async with AsyncOpenAI(max_retries=1, timeout=45) as client:
        llm = llm_factory(args.model, client=client, temperature=0)
        scorers = {"faithfulness": Faithfulness(llm=llm), "context_precision": ContextPrecision(llm=llm)}
        for case in selected:
            row = await score_case(case, captures[case["id"]], scorers)
            rows.append(row)
            (output / "results.json").write_text(json.dumps(rows, ensure_ascii=False, indent=2, allow_nan=False), encoding="utf-8")
            print(f"{case['id']}: {row['status']}")
    summary = summarize(rows)
    (output / "summary.json").write_text(json.dumps(summary, ensure_ascii=False, indent=2, allow_nan=False), encoding="utf-8")
    print(json.dumps(summary, ensure_ascii=False, indent=2))
    return 1 if summary["evaluation_error_cases"] else 0


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--cases", type=Path, default=ROOT / "data/cases.jsonl")
    parser.add_argument("--corpus", type=Path, default=ROOT / "data/corpus.json")
    parser.add_argument("--responses", type=Path)
    parser.add_argument("--validate-only", action="store_true")
    parser.add_argument("--env-file", type=Path)
    parser.add_argument("--model", default="gpt-4o-mini")
    parser.add_argument("--limit", type=int, default=10)
    parser.add_argument("--output", type=Path)
    args = parser.parse_args()
    try:
        cases = load_cases(args.cases, args.corpus)
        captures = load_captures(args.responses, cases) if args.responses else {}
        if args.validate_only:
            print(f"Validated {len(cases)} cases; {len(captures)} captured outputs. No API calls.")
            return 0
        if not args.responses or not args.output:
            raise ValueError("Evaluation requires --responses and a new --output directory")
        return asyncio.run(evaluate(args, cases, captures))
    except (ValueError, OSError) as error:
        print(f"Cannot evaluate: {error}")
        return 2


if __name__ == "__main__":
    raise SystemExit(main())
