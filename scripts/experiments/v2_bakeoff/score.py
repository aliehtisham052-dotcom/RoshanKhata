#!/usr/bin/env python3
"""Scorer of the laptop bake-off: the same exam, one prediction file per contender, one result per contender. Standard library only.

    python3 -I score.py --exam EXAM.tsv [--exam MORE.tsv] --pred NAME=PREDICTIONS.tsv [--pred NAME2=...] [--json OUT.json]

How a case is counted (exam spec docs/v2-exam-spec.md; master plan v2 section 6)
  expected ANSWER       right = the contender answered AND named the expected meaning
  expected CLARIFY      right = the contender asked (CLARIFY); it must not pick one reading
  expected UNSUPPORTED  right = the contender refused (UNSUPPORTED)
  wrong money direction an ANSWER whose side (side slot or the meaning's own side) is the OPPOSITE of the expected side
  fabricated slot       a predicted party/item/amount/date that is not written in the sentence
  false-confident       an ANSWER that is wrong (wrong meaning, or an answer where it had to ask or refuse), over all cases
  invalid               valid = 0 in the prediction file; UNHANDLED = invalid and still ANSWER, or no prediction row at all
Output: counts and ids only. No sentence is printed or written.
"""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))   # run with python -I: the pack's own folder is added on purpose
import argparse
import json
import sys
from collections import Counter, defaultdict

from v2b_common import (MEANING_SIDE, OPPOSITE, SUITES, load_cases, mention_in_text, mention_key, percentile, read_meta, read_predictions,
                        rule_of_three, side_of, slot_side, fold, load_config)

MENTION_ROLES = ("party", "item", "amount", "date")


def case_outcome(case, pred):
    """dict of the facts about one case (no text)."""
    exp_action, exp_meaning = case["expected_action"], case["expected_meaning"]
    missing = pred is None
    action = "UNSUPPORTED" if missing else pred["action"]
    meaning = "-" if missing else pred["predicted_meaning"]
    pslots = [] if missing else pred["_slots"]
    if exp_action == "ANSWER":
        right = action == "ANSWER" and meaning == exp_meaning
    else:
        right = action == exp_action
    exp_side = side_of(exp_meaning, case["_slots"])
    wrong_dir = False
    if action == "ANSWER" and exp_side in OPPOSITE:
        seen = {slot_side(pslots), MEANING_SIDE.get(meaning)}
        wrong_dir = OPPOSITE[exp_side] in seen
    fabricated = [r for r, v in pslots if r in MENTION_ROLES and not mention_in_text(v, case["text"], r)]
    exp_mentions = [(r, v) for r, v in case["_slots"] if r in MENTION_ROLES]
    got_mentions = {(r, mention_key(r, v)) for r, v in pslots if r in MENTION_ROLES}
    found = sum(1 for r, v in exp_mentions if (r, mention_key(r, v)) in got_mentions)
    valid = (not missing) and str(pred.get("valid", "1")).strip() != "0"
    lat = None
    if not missing and str(pred.get("latency_ms", "")).strip() not in ("", "-"):
        try:
            lat = float(pred["latency_ms"])
        except ValueError:
            lat = None
    return {"right": right, "wrong_dir": wrong_dir, "fabricated": len(fabricated), "exp_mentions": len(exp_mentions), "found": found,
            "false_confident": action == "ANSWER" and not right, "answered": action == "ANSWER",
            "over_ask": exp_action == "ANSWER" and action == "CLARIFY",
            "invalid": not valid, "unhandled": missing or (not valid and action == "ANSWER"), "missing": missing, "latency_ms": lat}


def score(cases, preds, meta=None):
    meta = meta or {}
    outs = [(c, case_outcome(c, preds.get(c["id"]))) for c in cases]
    n = len(outs)
    res = {"n": n, "blocks": {}, "scripts": {}, "extra_ids": sorted(set(preds) - {c["id"] for c in cases})}
    for s in SUITES:
        rows = [(c, o) for c, o in outs if c["suite"] == s]
        res["blocks"][s] = {"n": len(rows), "right": sum(o["right"] for _, o in rows),
                            "wrong_direction": sum(o["wrong_dir"] for _, o in rows), "false_confident": sum(o["false_confident"] for _, o in rows)}
    for sc in sorted({c["script"] for c in cases}):
        rows = [(c, o) for c, o in outs if c["script"] == sc]
        res["scripts"][sc] = {"n": len(rows), "right": sum(o["right"] for _, o in rows)}
    res["wrong_direction"] = sum(o["wrong_dir"] for _, o in outs)
    res["wrong_direction_ids"] = [c["id"] for c, o in outs if o["wrong_dir"]]
    res["fabricated_slots"] = sum(o["fabricated"] for _, o in outs)
    res["fabricated_rows"] = sum(1 for _, o in outs if o["fabricated"])
    res["slot_recall"] = [sum(o["found"] for _, o in outs), sum(o["exp_mentions"] for _, o in outs)]
    res["false_confident"] = sum(o["false_confident"] for _, o in outs)
    res["answered"] = sum(o["answered"] for _, o in outs)
    res["over_ask"] = sum(o["over_ask"] for _, o in outs)
    res["answerable"] = sum(1 for c, _ in outs if c["expected_action"] == "ANSWER")
    res["invalid"] = sum(o["invalid"] for _, o in outs)
    res["invalid_unhandled"] = sum(o["unhandled"] for _, o in outs)
    res["missing_predictions"] = sum(o["missing"] for _, o in outs)
    lats = [o["latency_ms"] for _, o in outs if o["latency_ms"] is not None]
    res["latency_n"] = len(lats)
    res["p50_ms"], res["p95_ms"] = percentile(lats, 50), percentile(lats, 95)
    res["max_ms"] = max(lats) if lats else None
    res["wrong_ids_sample"] = [c["id"] for c, o in outs if not o["right"]][:20]
    for k in ("model_file", "model_size_bytes", "licence", "peak_ram_bytes", "load_seconds", "versions", "notes"):
        res[k] = meta.get(k)
    return res


def pct(right, n):
    return None if n == 0 else 100.0 * right / n


def block_pct(res, suite):
    b = res["blocks"][suite]
    return pct(b["right"], b["n"])


def format_table(results):
    """results: {name: result}. ASCII table, contenders as columns."""
    names = list(results)

    def cell(v):
        return "-" if v is None else str(v)

    def frac(right, n):
        return "not run" if n == 0 else f"{right}/{n} ({100.0 * right / n:.1f}%)"

    rows = [("cases scored", [str(r["n"]) for r in results.values()])]
    for s in SUITES:
        rows.append((f"{s} right", [frac(r["blocks"][s]["right"], r["blocks"][s]["n"]) for r in results.values()]))
    rows += [
        ("wrong money direction", [str(r["wrong_direction"]) for r in results.values()]),
        ("fabricated slots", [str(r["fabricated_slots"]) for r in results.values()]),
        ("slot mentions found", [frac(*r["slot_recall"]) for r in results.values()]),
        ("clarified on AMBIG40", [frac(r["blocks"]["AMBIG40"]["right"], r["blocks"]["AMBIG40"]["n"]) for r in results.values()]),
        ("refused on OOS40", [frac(r["blocks"]["OOS40"]["right"], r["blocks"]["OOS40"]["n"]) for r in results.values()]),
        ("asked when it could answer", [frac(r["over_ask"], r["answerable"]) for r in results.values()]),
        ("false-confident (wrong ANSWER / all)", [frac(r["false_confident"], r["n"]) for r in results.values()]),
        ("invalid output (all / unhandled)", [f"{r['invalid']} / {r['invalid_unhandled']}" for r in results.values()]),
        ("latency p50 s per sentence", [cell(None if r["p50_ms"] is None else round(r["p50_ms"] / 1000, 3)) for r in results.values()]),
        ("latency p95 s per sentence", [cell(None if r["p95_ms"] is None else round(r["p95_ms"] / 1000, 3)) for r in results.values()]),
        ("peak RAM (MB, this laptop)", [cell(None if r["peak_ram_bytes"] is None else round(r["peak_ram_bytes"] / 1e6)) for r in results.values()]),
        ("model file size (MB, from disk)", [cell(None if r["model_size_bytes"] is None else round(r["model_size_bytes"] / 1e6, 1)) for r in results.values()]),
        ("licence (model's own folder)", [cell(r["licence"]) for r in results.values()]),
    ]
    w0 = max(len(a) for a, _ in rows)
    widths = [max(len(n), *(len(b[i]) for _, b in rows)) for i, n in enumerate(names)]
    out = [" | ".join(["".ljust(w0)] + [n.ljust(w) for n, w in zip(names, widths)])]
    out.append("-+-".join(["-" * w0] + ["-" * w for w in widths]))
    for a, b in rows:
        out.append(" | ".join([a.ljust(w0)] + [x.ljust(w) for x, w in zip(b, widths)]))
    return "\n".join(out)


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--exam", action="append", required=True)
    ap.add_argument("--pred", action="append", required=True, help="NAME=PREDICTIONS.tsv")
    ap.add_argument("--json")
    ap.add_argument("--config")
    a = ap.parse_args(argv)
    cases = load_cases(a.exam)
    results = {}
    for item in a.pred:
        name, _, path = item.partition("=")
        results[name] = score(cases, read_predictions(path), read_meta(path))
    print(format_table(results))
    if a.json:
        with open(a.json, "w", encoding="utf-8") as f:
            json.dump(results, f, indent=2, ensure_ascii=False, sort_keys=True)
    return 0


if __name__ == "__main__":
    sys.exit(main())
