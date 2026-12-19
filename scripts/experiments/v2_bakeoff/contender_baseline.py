#!/usr/bin/env python3
"""Contender 1: BASELINE = the shipped engine (rules + sense.bin perceptron). It is NOT reimplemented: the Kotlin harness reads the
exam sentences (baseline_dump.sh + ExamBaselineDump.kt, the same compile method as scripts/experiments/a0_dump.sh) and this file
converts its readings into the common prediction file. Standard library only.

  step 1  python3 -I contender_baseline.py inputs  --exam EXAM.tsv [--exam MORE.tsv] --out-dir OUT      -> OUT/baseline_cases.tsv, OUT/baseline_book.tsv
  step 2  baseline_dump.sh (Linux) or baseline_dump.bat / scripts/shared_harness/run_win.py (Windows) OUT/baseline_cases.tsv OUT/baseline_book.tsv OUT/baseline_dump.tsv          (Kotlin; needs Java 17+ and Gradle's lib folder)
  step 3  python3 -I contender_baseline.py convert --exam EXAM.tsv [--exam MORE.tsv] --dump OUT/baseline_dump.tsv --out OUT/pred_baseline.tsv

The shop book given to the engine holds every party and item mentioned in the exam's expected_slots (one shared book, as a real shop's
book would hold its customers). Mapping of what the engine did to an action:
  DidYouMean / Unsure:* / NeedName     -> CLARIFY      (the app asks first)
  Unknown                              -> UNSUPPORTED  (the app says it did not understand)
  Guessed:<x>                          -> ANSWER with the low `guessed_confidence` (the app answers and says "Samjha: ...")
  anything else                        -> ANSWER with `answer_confidence`
An amount is written into the slots only if the sentence says that number, in digits or in words (compared by value, BC-1453); an engine
amount the sentence does not say is left out, never counted as invented.
"""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))   # run with python -I: the pack's own folder is added on purpose
import argparse
import sys
from pathlib import Path

from v2b_common import (ROOT, ascii_digits, file_size, format_slots, load_cases, load_config, make_prediction, mention_in_text, read_tsv,
                        write_meta, write_predictions, write_tsv)

SENSE_BIN = ROOT / "app" / "src" / "main" / "assets" / "hudhud" / "sense.bin"


def make_inputs(cases):
    """(rows for cases.tsv, rows for book.tsv). Book ids: parties 1.., items 101.. ; each distinct mention once."""
    parties, items = [], []
    for c in cases:
        for role, v in c["_slots"]:
            if role == "party" and v not in parties:
                parties.append(v)
            if role == "item" and v not in items:
                items.append(v)
    book = [{"kind": "party", "id": i + 1, "name": p} for i, p in enumerate(parties)]
    book += [{"kind": "item", "id": 101 + i, "name": p} for i, p in enumerate(items)]
    return [{"id": c["id"], "text": c["text"]} for c in cases], book


def convert(cases, dump_rows, cfg):
    """Prediction rows (dicts) from the Kotlin dump rows; a case with no dump row gets no prediction (the scorer counts it missing)."""
    b = cfg["baseline"]
    _, book = make_inputs(cases)
    names = {str(r["id"]): r["name"] for r in book if r["kind"] == "party"}
    dump = {r["id"]: r for r in dump_rows}
    preds = []
    for c in cases:
        r = dump.get(c["id"])
        if r is None:
            continue
        kind = r["kind"]
        guessed = kind.startswith("Guessed:")
        inner = kind.split(":", 1)[1] if guessed else kind
        if inner == "DidYouMean" or r["shown"].startswith("Unsure:") or inner == "NeedName":
            action, conf = "CLARIFY", 0.0
        elif inner == "Unknown":
            action, conf = "UNSUPPORTED", 0.0
        else:
            action, conf = "ANSWER", (b["guessed_confidence"] if guessed else b["answer_confidence"])
        slots = []
        for pid in [x for x in r["party_ids"].split(",") if x]:
            if pid in names:
                slots.append(("party", names[pid]))
        if r["amount"] and mention_in_text(r["amount"], c["text"], "amount"):
            slots.append(("amount", r["amount"]))
        slots.append(("side", r["side"] or "NONE"))
        meaning = r["label"] if r["label"] else "-"
        preds.append(make_prediction(c["id"], meaning, slots, action, conf, r["ms"], 1, inner))
    return preds


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    sub = ap.add_subparsers(dest="cmd", required=True)
    a1 = sub.add_parser("inputs")
    a1.add_argument("--exam", action="append", required=True)
    a1.add_argument("--out-dir", required=True)
    a2 = sub.add_parser("convert")
    a2.add_argument("--exam", action="append", required=True)
    a2.add_argument("--dump", required=True)
    a2.add_argument("--out", required=True)
    a2.add_argument("--config")
    a = ap.parse_args(argv)
    cases = load_cases(a.exam)
    if a.cmd == "inputs":
        out = Path(a.out_dir)
        cs, book = make_inputs(cases)
        write_tsv(out / "baseline_cases.tsv", ["id", "text"], cs)
        write_tsv(out / "baseline_book.tsv", ["kind", "id", "name"], book)
        # the book file has no header for the Kotlin reader: rewrite without it
        lines = (out / "baseline_book.tsv").read_text(encoding="utf-8").splitlines()[1:]
        (out / "baseline_book.tsv").write_text("\n".join(lines) + "\n", encoding="utf-8")
        print(f"baseline inputs: {len(cs)} sentences, {len(book)} book names -> {out}")
        return 0
    cfg = load_config(a.config)
    rows = read_tsv(a.dump, required=("id", "shown", "label", "kind", "side", "amount", "party_ids", "ms"))
    preds = convert(cases, rows, cfg)
    write_predictions(a.out, preds)
    write_meta(a.out, {"model_file": str(SENSE_BIN), "model_size_bytes": file_size(SENSE_BIN) if SENSE_BIN.exists() else None,
                       "licence": "the project's own file (no third-party model)", "peak_ram_bytes": None,
                       "load_seconds": None, "versions": {"engine": "shipped HudhudSense + rules, read through ExamBaselineDump.kt"},
                       "notes": "JVM harness: peak RAM not measured; latency is the whole engine per sentence (rules + sense), warmed, in the JVM"})
    print(f"baseline predictions: {len(preds)} of {len(cases)} sentences -> {a.out}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
