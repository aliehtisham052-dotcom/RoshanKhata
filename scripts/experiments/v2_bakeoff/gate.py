#!/usr/bin/env python3
"""Gate G of master plan v2 (section 6) as a pass/fail printout. Standard library only. Thresholds come from config.json ("gate"),
frozen before the sealed run; this file never changes them.

GO needs ALL rows. Any wrong money direction is NO-GO. A percentage row below its bar but inside the retest band (default 85 to
under 90) is RETEST: one fresh retest on the reserve set, never a second run on the same sealed cases. A row whose suite was not
run is NOT RUN and the verdict is INCOMPLETE (unless another row already fails).

    python3 -I gate.py RESULTS.json [--config config.json]
"""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))   # run with python -I: the pack's own folder is added on purpose
import argparse
import json
import sys

from score import block_pct
from v2b_common import load_config, rule_of_three


def evaluate(result, g):
    """(rows, verdict). rows: (name, value text, need text, status). status: PASS FAIL RETEST NOT RUN."""
    lo, hi = g["retest_band_pct"]
    rows = []

    def pct_row(name, suite, minimum):
        b = result["blocks"][suite]
        v = block_pct(result, suite)
        if v is None:
            rows.append((name, "not run", f">= {minimum:g}%", "NOT RUN"))
            return
        st = "PASS" if v >= minimum else ("RETEST" if lo <= v < hi else "FAIL")
        rows.append((name, f"{b['right']}/{b['n']} = {v:.1f}%", f">= {minimum:g}%", st))

    def count_row(name, value, maximum, n, note=""):
        bound = "" if value != 0 or not n else f" (0 errors still allows up to {min(100.0, 100 * rule_of_three(n)):.1f}% at 95%)"
        rows.append((name, f"{value}{bound}", f"<= {maximum}", "PASS" if value <= maximum else "FAIL"))

    pct_row("Unseen paraphrase meaning", "PARAPHRASE100", g["paraphrase_min_pct"])
    pct_row("Owner sentences", "OWNER160", g["owner_min_pct"])
    count_row("Wrong money direction (any = NO-GO)", result["wrong_direction"], g["wrong_direction_max"], result["blocks"]["DIRECTION40"]["n"])
    count_row("Fabricated slot / amount / ID", result["fabricated_slots"], g["fabricated_slot_max"], result["n"])
    pct_row("Ambiguity correctly clarified", "AMBIG40", g["ambiguity_min_pct"])
    pct_row("Out-of-scope refused", "OOS40", g["oos_min_pct"])
    n = result["n"]
    fc = 100.0 * result["false_confident"] / n if n else None
    if fc is None:
        rows.append(("False-confident", "not run", f"<= {g['false_confident_max_pct']:g}%", "NOT RUN"))
    else:
        rows.append(("False-confident (wrong ANSWER / all cases)", f"{result['false_confident']}/{n} = {fc:.1f}%",
                     f"<= {g['false_confident_max_pct']:g}%", "PASS" if fc <= g["false_confident_max_pct"] else "FAIL"))
    count_row("Invalid output unhandled", result["invalid_unhandled"], g["invalid_unhandled_max"], n)
    statuses = [r[3] for r in rows]
    if "FAIL" in statuses:
        verdict = "NO-GO"
    elif "NOT RUN" in statuses:
        verdict = "INCOMPLETE (a suite was not run)"
    elif "RETEST" in statuses:
        verdict = "RETEST (one fresh retest on the reserve set; not a second run on the same sealed cases)"
    else:
        verdict = "GO"
    return rows, verdict


def device_lines(result, g):
    """Information only (laptop numbers are a proxy, not the 4 GB phone gate). Never changes the verdict."""
    d = g["device_targets"]
    out = []
    p95 = result.get("p95_ms")
    out.append(("p95 per sentence", "not measured" if p95 is None else f"{p95 / 1000:.2f} s", f"<= {d['p95_s_max']:g} s (phone target)",
                "-" if p95 is None else ("ok" if p95 / 1000 <= d["p95_s_max"] else "OVER")))
    mx = result.get("max_ms")
    out.append(("slowest sentence", "not measured" if mx is None else f"{mx / 1000:.2f} s", f"hard timeout {d['hard_timeout_s']:g} s",
                "-" if mx is None else ("ok" if mx / 1000 <= d["hard_timeout_s"] else "OVER")))
    ram = result.get("peak_ram_bytes")
    out.append(("peak RAM", "not measured" if ram is None else f"{ram / 1e9:.2f} GB", f"<= {d['peak_ram_gb_max']:g} GB (phone target)",
                "-" if ram is None else ("ok" if ram / 1e9 <= d["peak_ram_gb_max"] else "OVER")))
    size = result.get("model_size_bytes")
    out.append(("model file (optional download)", "not measured" if size is None else f"{size / 1e6:.1f} MB", f"<= {d['model_size_cap_mb']:g} MB",
                "-" if size is None else ("ok" if size / 1e6 <= d["model_size_cap_mb"] else "OVER CAP")))
    return out


def format_gate(name, result, g):
    rows, verdict = evaluate(result, g)
    w = [max(len(r[i]) for r in rows) for i in range(3)]
    lines = [f"=== Gate G for contender: {name} ==="]
    for r in rows:
        lines.append(f"  [{r[3]:7}] {r[0].ljust(w[0])}  {r[1].ljust(w[1])}  need {r[2]}")
    lines.append(f"  VERDICT: {verdict}")
    lines.append("  Device numbers below are laptop measurements (information only, not the phone gate):")
    for a, b, c, d in device_lines(result, g):
        lines.append(f"    {a.ljust(30)} {b.ljust(14)} {c.ljust(30)} {d}")
    return "\n".join(lines), verdict


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("results")
    ap.add_argument("--config")
    a = ap.parse_args(argv)
    g = load_config(a.config)["gate"]
    results = json.loads(open(a.results, encoding="utf-8").read())
    results = results.get("gate_set", results)
    for name, r in results.items():
        text, _ = format_gate(name, r, g)
        print(text)
        print()
    return 0


if __name__ == "__main__":
    sys.exit(main())
