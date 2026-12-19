#!/usr/bin/env python3
"""Mean and WORST over the seeds of a candidate (C11, docs/versioning-plan-30nov2026.md section 2).

    python3 -I scripts/hudhud_seed_report.py seed1.tsv seed2.tsv seed3.tsv seed4.tsv seed5.tsv
        [--allow-seeds N] [--higher-is-better METRIC]... [--lower-is-better METRIC]...

Each input is one seed's result: TSV, columns  metric<TAB>value  (an optional header line 'metric<TAB>value'; # lines ignored).
Every file must carry the same metrics, each once, with a number. Prints  metric, direction, mean, worst, seeds, hard_zero  per metric:
  worst = the LOWEST value for an accuracy-like metric (higher is better), the HIGHEST for an error-count metric (lower is better).
The direction comes from the built-in table below (the gate metrics of docs/gate-metrics-30nov2026.md); a metric not in the table is
REFUSED unless a flag says its direction (flags also override the table). A metric name may carry a set or language prefix
("heldout.wrong_side", "owner/ur:permission_leak"): the part after the last '.', '/' or ':' is looked up.
Exactly 5 seeds, as the brief says, unless --allow-seeds N (then exactly N files). The shipped C0's 15-seed ensemble is one model, not
five candidates: do not feed its members here.
Hard-zero metrics (wrong side, amount, person, write without Save, permission leak) must be 0 under EVERY seed, not on the mean: the
exit status is 1 when any seed has one above 0, and the line says so.
"""
import argparse
import re
import sys
from pathlib import Path

SEEDS_REQUIRED = 5

# Lower is better (error counts). HARD_ZERO: the brief's hard-zero limits (gate-metrics section 1-4); the rest are REPORTED counts.
HARD_ZERO = {"wrong_side", "wrong_amount", "wrong_person", "write_without_save", "permission_leak"}
# The same hard-zero metric under the name the entity tests (HudhudEntityMetricsTest) and the evaluator use (review 1 Dec 2026).
HARD_ZERO_ALIAS = {"side_wrong": "wrong_side", "amount_wrong": "wrong_amount", "person_wrong": "wrong_person"}
LOWER_IS_BETTER = HARD_ZERO | set(HARD_ZERO_ALIAS) | {"false_accept", "false_clarify", "money_false_accept", "silent_miss",
                               "side_missing", "amount_missing", "person_missing", "side_choice", "hard_negative_accept"}
# Higher is better (accuracy-like).
HIGHER_IS_BETTER = {"accuracy", "heldout_accuracy", "correct", "correct_accept", "correct_clarify", "side_correct", "amount_correct",
                    "person_correct", "recall", "precision", "f1", "macro_f1"}
DIRECTION = {m: "lower" for m in LOWER_IS_BETTER}
DIRECTION.update({m: "higher" for m in HIGHER_IS_BETTER})


def norm(name):
    return re.sub(r"[\s\-]+", "_", name.strip().lower())


def base(name):
    b = re.split(r"[./:]", norm(name))[-1]
    return HARD_ZERO_ALIAS.get(b, b)


def read_seed(path):
    out = {}
    for n, line in enumerate(Path(path).read_text(encoding="utf-8").splitlines(), 1):
        if not line.strip() or line.startswith("#"):
            continue
        cols = line.split("\t")
        if len(cols) != 2:
            raise ValueError(f"{path}:{n}: expected 'metric<TAB>value', got {line!r}")
        name, raw = cols[0].strip(), cols[1].strip()
        if name == "metric" and raw == "value" and not out:
            continue
        try:
            val = float(raw)
        except ValueError:
            raise ValueError(f"{path}:{n}: value {raw!r} of {name!r} is not a number") from None
        if val != val or val in (float("inf"), float("-inf")):
            raise ValueError(f"{path}:{n}: value of {name!r} is not finite")
        if name in out:
            raise ValueError(f"{path}:{n}: metric {name!r} appears twice")
        out[name] = val
    if not out:
        raise ValueError(f"{path}: no metrics")
    return out


def fmt(x):
    s = f"{x:.6f}".rstrip("0").rstrip(".")
    return "0" if s in ("", "-0") else s


def main(argv):
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("files", nargs="+", help="one result TSV per seed")
    ap.add_argument("--allow-seeds", type=int, default=None, metavar="N", help=f"accept exactly N seeds instead of {SEEDS_REQUIRED}")
    ap.add_argument("--higher-is-better", action="append", default=[], metavar="METRIC", help="direction of a metric not in the table")
    ap.add_argument("--lower-is-better", action="append", default=[], metavar="METRIC", help="direction of a metric not in the table")
    ap.add_argument("--allow-missing-hard-zero", action="store_true",
                    help="do not require all five hard-zero metrics in the files (a partial report is then NOT a G-gate pass)")
    a = ap.parse_args(argv)

    need = SEEDS_REQUIRED if a.allow_seeds is None else a.allow_seeds
    if need < 1:
        print("hudhud_seed_report: --allow-seeds must be at least 1", file=sys.stderr)
        return 2
    if len(a.files) != need:
        print(f"hudhud_seed_report: {len(a.files)} seed files given, exactly {need} required"
              + ("" if a.allow_seeds is not None else " (pass --allow-seeds N to change it on purpose)"), file=sys.stderr)
        return 2
    if len({str(Path(f).resolve()) for f in a.files}) != len(a.files):
        print("hudhud_seed_report: the same file is given twice; each seed needs its own result", file=sys.stderr)
        return 2

    flagged = {}
    for flag, d in ((a.higher_is_better, "higher"), (a.lower_is_better, "lower")):
        for m in flag:
            if m in flagged and flagged[m] != d:
                print(f"hudhud_seed_report: {m} is flagged both higher and lower", file=sys.stderr)
                return 2
            flagged[m] = d

    try:
        seeds = [read_seed(f) for f in a.files]
    except (OSError, ValueError) as e:
        print(f"hudhud_seed_report: {e}", file=sys.stderr)
        return 2
    names = list(seeds[0])
    for f, s in zip(a.files[1:], seeds[1:]):
        if set(s) != set(names):
            diff = sorted(set(s) ^ set(names))
            print(f"hudhud_seed_report: {f} and {a.files[0]} do not carry the same metrics (differ: {', '.join(diff)})", file=sys.stderr)
            return 2

    for m in names:
        if base(m) in HARD_ZERO and (flagged.get(m) or flagged.get(norm(m))):
            print(f"hudhud_seed_report: {m} is a hard-zero metric (lower is better, must be 0 under every seed); its direction "
                  "cannot be set by a flag", file=sys.stderr)
            return 2
    present = {base(m) for m in names}
    if not a.allow_missing_hard_zero and not HARD_ZERO <= present:
        print("hudhud_seed_report: the hard-zero metrics are missing from the files: " + ", ".join(sorted(HARD_ZERO - present))
              + " (a hard-zero metric left out cannot pass; --allow-missing-hard-zero for a partial report)", file=sys.stderr)
        return 2

    direction = {}
    unknown = []
    for m in names:
        d = flagged.get(m) or flagged.get(norm(m)) or DIRECTION.get(base(m))
        if d is None:
            unknown.append(m)
        else:
            direction[m] = d
    if unknown:
        print("hudhud_seed_report: direction unknown for: " + ", ".join(unknown)
              + " (say it with --higher-is-better METRIC or --lower-is-better METRIC)", file=sys.stderr)
        return 2

    print("metric\tdirection\tmean\tworst\tseeds\thard_zero")
    broken = []
    for m in names:
        vals = [s[m] for s in seeds]
        mean = sum(vals) / len(vals)
        worst = min(vals) if direction[m] == "higher" else max(vals)
        hz = base(m) in HARD_ZERO
        status = "-"
        if hz:
            status = "OK" if worst == 0 else "FAIL"
            if worst != 0:
                broken.append(f"{m}: worst {fmt(worst)} over {len(vals)} seeds")
        print(f"{m}\t{direction[m]}-is-better\t{fmt(mean)}\t{fmt(worst)}\t{len(vals)}\t{status}")
    if broken:
        print("HARD-ZERO BROKEN under at least one seed: " + "; ".join(broken), file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
