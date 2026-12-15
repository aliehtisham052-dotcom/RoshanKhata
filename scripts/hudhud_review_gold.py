#!/usr/bin/env python3
"""Review sets D and O scored against each row's GOLD reading, beside the cycle's "same as shipped" figure (training window 2
prep, D15-14; 15 Dec 2026).

What the files hold (shared/src/jvmSharedTest/resources/hudhud/review_d.tsv, review_o.tsv): language, status (OK = the reviewer
judged the reading right; MISS/GUESS/NOW = not yet), sentence, the sentence before it or empty, and ONE reading column
(HudhudShown). On an OK row that column is the reviewed right answer: the GOLD. A MISS row has no gold (its column is the wrong
reading it had) and is never scored. HudhudBaseline.pass counts an OK row right when the reading shown equals that column, and
writes OK rows only to the cycle's rows-<model>-<ensemble>.tsv (set, language, sentence, before, right 1/0, reading shown).

This script reads those rows files and scores them itself, against the gold column of the review file (joined by the row's
key), and separately against the shipped model's reading (rows-base-313.tsv, the "same as shipped" figure). It prints row
positions as file:line only, never a sentence.

  score --rows FILE [--shipped FILE]       gold-scored and same-as-shipped counts of one rows file
  compare --base FILE --cand FILE          rows lost and gained by gold, each lost row classed (money, wrong side, other)
  noise --rows DIR                         today's bank learnt again (scripts/experiments/hudhud_review_noise.sh): the spread
                                           of gold-scored rows lost/gained against rows-base-shipped.tsv, per set
  window2 --out CYCLE_DIR                  the window 2 review rule on a cycle's rows files (exit 0 pass, 1 fail)

The window 2 rule (docs/training-window-plan-14dec2026.md, "Window 2 rules", D15-14) is enforced by hudhud_cycle.py verdict
--review-rule w2; this module holds its numbers (NOISE_W2) and its pure check (window2_check).
"""
import hashlib
import sys
from collections import defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "shared/src/jvmSharedTest/resources/hudhud"
REVIEW_SETS = ("review_d", "review_o")

# The measured reshuffle noise of TODAY's bank (15 Dec 2026, scripts/experiments/hudhud_review_noise.sh; derivation in the plan's
# "Window 2 rules"): the most gold-scored OK rows any re-learning of the unchanged bank lost against the shipped sense, per set,
# over 20 other 15-seed ensembles. A candidate may sit this many rows under its base, never more. Set BEFORE any window 2 data.
NOISE_W2 = {"review_d": 5, "review_o": 5}
# The review rows that became a money reading under at least one of those re-learnings of the UNCHANGED bank (file line numbers):
# a money reading there is the shuffle's, not the data's, so such a row lost by a candidate is counted inside the bound and listed
# for a person, never a hard zero by itself. Any OTHER lost row that becomes a money reading, and every wrong side, stays a hard zero.
CHURN_MONEY_W2 = {"review_d": frozenset({8, 433, 478, 885}), "review_o": frozenset({39, 151})}
# The review files those line numbers belong to (sha256): another file means the list no longer names the same rows (not judged).
REVIEW_SHA_W2 = {"review_d": "4e3ab5fc73cc3720a36b1eb21d5c947bc4df43ef8107162f811722997d0f129e",
                 "review_o": "a6ce64095315add03013ce301706640389494847f34adcfb2881f10c74daadcd"}

# Readings that put a money figure in front of the owner (HudhudShown spelling). A lost row that now reads one of these (and not
# its gold) is a hard zero under the window 2 rule: a wrong figure shown is worse than a page not found. Prefixes end in ':'.
MONEY_PREFIXES = ("Period:", "Tally:", "Limit:", "Rank:", "Cheapest:")
MONEY_EXACT = {
    "Figure:TO_GET", "Figure:TO_GIVE", "Figure:NOT_PAID", "Figure:WHO_OWES_MOST", "Figure:WHO_OWES_LEAST",
    "Figure:SALES_TODAY", "Figure:SALES_MONTH", "Figure:PROFIT_MONTH",
    "Collected", "PaidOut", "Drawer", "Cashbook", "Entry", "Entries", "Moved", "Parties", "Qarz", "Counter", "Both", "Compare",
    "Person:LAST_PAYMENT", "Person:LIMIT", "Person:ENTRIES", "Person:PROMISE", "Goods:PRICE", "Goods:COST",
}
# HudhudEntities.sideOfShown, copied (one family each: what is owed, or money that moved).
SIDE_OF_SHOWN = {"Figure:TO_GET": "RECEIVE", "Figure:WHO_OWES_MOST": "RECEIVE", "Figure:WHO_OWES_LEAST": "RECEIVE",
                 "Figure:NOT_PAID": "RECEIVE", "Figure:TO_GIVE": "PAY", "Collected": "IN", "PaidOut": "OUT"}
OPPOSITE = {"RECEIVE": "PAY", "PAY": "RECEIVE", "IN": "OUT", "OUT": "IN"}


def is_money(shown):
    return shown in MONEY_EXACT or shown.startswith(MONEY_PREFIXES)


def wrong_side(gold, shown):
    g, s = SIDE_OF_SHOWN.get(gold), SIDE_OF_SHOWN.get(shown)
    return g is not None and s is not None and OPPOSITE[g] == s


def lost_class(gold, shown):
    """The class of a row right before and wrong now: 'wrong side' and 'money' are hard; 'money lost' (a money gold now read as no
    money figure) and 'other' are read by a person."""
    if wrong_side(gold, shown):
        return "wrong side"
    if is_money(shown):
        return "money"
    if is_money(gold):
        return "money lost"
    return "other"


HARD = ("wrong side", "money")


def load_gold(res=RES):
    """set -> key -> list of (line, gold) for the OK rows; key = language, sentence, before (as HudhudBaseline's sink writes it).
    Also set -> (ok rows, rows without gold). Lines are the file's own, 1-based, comments counted."""
    gold, counts = {}, {}
    for s in REVIEW_SETS:
        g, ok, miss = defaultdict(list), 0, 0
        for n, raw in enumerate((res / f"{s}.tsv").read_text(encoding="utf-8").split("\n"), 1):
            if not raw.strip() or raw.startswith("#"):
                continue
            c = raw.split("\t")
            if len(c) < 5:
                raise SystemExit(f"{s}.tsv:{n}: {len(c)} columns, 5 expected")
            if c[1] != "OK":
                miss += 1
                continue
            ok += 1
            prev = c[3] if c[3].strip() else ""
            g[(c[0], c[2], prev)].append((n, c[4]))
        gold[s], counts[s] = g, (ok, miss)
    return gold, counts


def read_rows(path):
    """set -> key -> list of (right flag, shown) for the review rows of a cycle rows file (other sets skipped)."""
    out = {s: defaultdict(list) for s in REVIEW_SETS}
    for raw in Path(path).read_text(encoding="utf-8").split("\n"):
        if not raw:
            continue
        c = raw.split("\t")
        if c[0] not in REVIEW_SETS:
            continue
        if len(c) != 6:
            raise SystemExit(f"{Path(path).name}: a {c[0]} row with {len(c)} fields, 6 expected")
        out[c[0]][(c[1], c[2], c[3])].append((c[4] == "1", c[5]))
    return out


def join(gold, rows, what="rows"):
    """set -> list of (line, gold, shown, cycle's right flag), one per OK row; every OK row must be in the rows file once."""
    out = {}
    for s in REVIEW_SETS:
        res = []
        for key, golds in gold[s].items():
            got = rows[s].get(key, [])
            if len(got) != len(golds):
                raise SystemExit(f"{what}: {s}.tsv:{golds[0][0]} has {len(got)} reading(s) in the rows file, {len(golds)} expected")
            for (line, g), (flag, shown) in zip(sorted(golds), sorted(got, key=lambda x: x[1])):
                res.append((line, g, shown, flag))
        extra = sum(len(v) for k, v in rows[s].items() if k not in gold[s])
        if extra:
            raise SystemExit(f"{what}: {extra} {s} row(s) in the rows file are not OK rows of {s}.tsv (the set moved?)")
        out[s] = sorted(res)
    return out


def score(joined, shipped=None):
    """set -> dict: gold (shown == gold), flag (the cycle's own right column), same (shown == the shipped model's reading, when
    [shipped] is given), ok (rows scored)."""
    out = {}
    for s, rows in joined.items():
        d = {"ok": len(rows), "gold": sum(1 for _, g, sh, _ in rows if sh == g), "flag": sum(1 for *_, f in rows if f)}
        if shipped is not None:
            ref = {line: sh for line, _, sh, _ in shipped[s]}
            d["same"] = sum(1 for line, _, sh, _ in rows if ref.get(line) == sh)
        out[s] = d
    return out


def compare(base, cand):
    """set -> (lost, gained): lost = gold-right in [base], not in [cand]: (line, gold, shown now, class); gained = the reverse."""
    out = {}
    for s in REVIEW_SETS:
        b = {line: sh == g for line, g, sh, _ in base[s]}
        lost, gained = [], []
        for line, g, sh, _ in cand[s]:
            if b.get(line) and sh != g:
                lost.append((line, g, sh, lost_class(g, sh)))
            elif b.get(line) is False and sh == g:
                gained.append((line, g, sh))
        out[s] = (lost, gained)
    return out


def window2_check(base_score, cand_score, lost, noise, ensemble, churn=None):
    """Reasons the window 2 review rule fails under one ensemble ([] = passes). Pure (the tests drive it with made-up rows).
    Rule: the candidate's gold-scored count is not below its base's minus the measured noise bound of the set; no lost row reads
    a wrong money side; no lost row becomes a money reading unless it is one of [churn] (set -> lines that became a money reading
    when today's unchanged bank was learnt again): those count inside the bound and are listed for a person (hard zero otherwise)."""
    churn = churn or {}
    reasons = []
    for s in REVIEW_SETS:
        n = noise.get(s)
        if n is None:
            reasons.append(f"{s}: no measured noise bound (NOISE_W2): the window 2 rule cannot be judged")
            continue
        b, c = base_score[s]["gold"], cand_score[s]["gold"]
        if c < b - n:
            reasons.append(f"{s} under ensemble {ensemble}: gold-scored {b} -> {c} ({c - b:+d}), more than the noise bound -{n}")
        hard = [x for x in lost[s][0] if x[3] == "wrong side" or (x[3] == "money" and x[0] not in churn.get(s, ()))]
        for line, g, sh, cls in hard:
            reasons.append(f"{s}.tsv:{line} under ensemble {ensemble}: a lost row is now a {cls} reading ({g} -> {sh}; hard zero)")
    return reasons


def _arg(argv, name, default=None):
    return argv[argv.index(name) + 1] if name in argv and argv.index(name) + 1 < len(argv) else default


def cmd_score(argv):
    gold, counts = load_gold()
    j = join(gold, read_rows(_arg(argv, "--rows")))
    sh = join(gold, read_rows(_arg(argv, "--shipped")), "shipped") if _arg(argv, "--shipped") else None
    for s, d in score(j, sh).items():
        same = f"; same as shipped {d['same']}" if "same" in d else ""
        print(f"{s}: gold-scored {d['gold']} of {d['ok']} OK rows (cycle's figure {d['flag']}{same}); {counts[s][1]} rows have no gold")
    return 0


def cmd_compare(argv):
    gold, _ = load_gold()
    b = join(gold, read_rows(_arg(argv, "--base")), "base")
    c = join(gold, read_rows(_arg(argv, "--cand")), "candidate")
    for s, (lost, gained) in compare(b, c).items():
        print(f"{s}: {len(lost)} lost, {len(gained)} gained")
        for line, g, sh, cls in lost:
            print(f"  lost {s}.tsv:{line} {g} -> {sh} [{cls}]")
        for line, g, sh in gained:
            print(f"  gained {s}.tsv:{line} -> {g}")
    return 0


def noise_table(gold, rows_dir):
    """The spread of today's bank learnt again: per model, per set gold-scored count, lost and gained against the shipped sense,
    lost rows by class. Returns (shipped score, list of (model, kind, score, compare))."""
    rows_dir = Path(rows_dir)
    shipped = join(gold, read_rows(rows_dir / "rows-base-shipped.tsv"), "shipped")
    base = score(shipped)
    models = []
    for f in sorted(rows_dir.glob("rows-base-*.tsv")):
        tag = f.stem[len("rows-base-"):]
        if tag == "shipped":
            continue
        kind = "ensemble" if tag.startswith("ens") else "seed" if tag.startswith("seed") else "other"
        j = join(gold, read_rows(f), tag)
        models.append((tag, kind, score(j), compare(shipped, j)))
    models.sort(key=lambda m: (m[1], int("".join(ch for ch in m[0] if ch.isdigit()) or 0)))
    return base, models


def cmd_noise(argv):
    gold, _ = load_gold()
    base, models = noise_table(gold, _arg(argv, "--rows"))
    for s in REVIEW_SETS:
        print(f"{s}.tsv sha256 {file_sha(RES / f'{s}.tsv')}")
    print()
    print("# Review sets: today's bank learnt again, scored against gold (lost/gained against the shipped sense)\n")
    print("| model | " + " | ".join(f"{s} gold (lost/gained) | {s} lost by class" for s in REVIEW_SETS) + " |")
    print("|---|" + "---|---|" * len(REVIEW_SETS))
    print("| shipped | " + " | ".join(f"{base[s]['gold']} of {base[s]['ok']} | -" for s in REVIEW_SETS) + " |")
    for tag, kind, sc, cmp_ in models:
        cells = []
        for s in REVIEW_SETS:
            lost, gained = cmp_[s]
            by = defaultdict(int)
            for x in lost:
                by[x[3]] += 1
            cells.append(f"{sc[s]['gold']} (-{len(lost)}/+{len(gained)}) | " + (", ".join(f"{k} {v}" for k, v in sorted(by.items())) or "-"))
        print(f"| {tag} | " + " | ".join(cells) + " |")
    print()
    for kind in ("ensemble", "seed"):
        ms = [m for m in models if m[1] == kind]
        if not ms:
            continue
        print(f"## {kind}s ({len(ms)})")
        for s in REVIEW_SETS:
            lost = [len(m[3][s][0]) for m in ms]
            hard = [sum(1 for x in m[3][s][0] if x[3] in HARD) for m in ms]
            pair = max(abs(a[2][s]["gold"] - b[2][s]["gold"]) for a in ms for b in ms) if len(ms) > 1 else 0
            rows_ever = sorted({x[0] for m in ms for x in m[3][s][0]})
            money_rows = sorted({x[0] for m in ms for x in m[3][s][0] if x[3] == "money"})
            print(f"- {s}: lost min {min(lost)} max {max(lost)} mean {sum(lost) / len(lost):.2f}; models with a hard lost row "
                  f"{sum(1 for h in hard if h)} of {len(ms)} (rows {sum(hard)}); largest gap between two re-learnings {pair}; "
                  f"{len(rows_ever)} distinct rows ever lost; became a money reading: lines {money_rows or '-'}; "
                  f"wrong side {sum(1 for m in ms for x in m[3][s][0] if x[3] == 'wrong side')}")
        print()
    return 0


def file_sha(path):
    return hashlib.sha256(Path(path).read_bytes()).hexdigest()


def window2_for_cycle(out, noise=None, res=RES, churn=None, shas=None):
    """(reasons, report lines) of the window 2 review rule on a cycle's DIR: every ensemble with both rows files."""
    noise = NOISE_W2 if noise is None else noise
    churn = CHURN_MONEY_W2 if churn is None else churn
    shas = REVIEW_SHA_W2 if shas is None else shas
    out = Path(out)
    gold, _ = load_gold(res)
    reasons, report = [], []
    for s in REVIEW_SETS:
        if shas.get(s) != file_sha(Path(res) / f"{s}.tsv"):
            reasons.append(f"{s}.tsv is not the file the noise was measured on (REVIEW_SHA_W2): measure the noise again first")
    ens = sorted({f.stem.split("-")[-1] for f in out.glob("rows-candidate-*.tsv")}, key=lambda e: (e != "313", int(e)))
    if not ens:
        return ["no rows-candidate-*.tsv in the run: the window 2 review rule cannot be judged"], report
    for e in ens:
        bf, cf = out / f"rows-base-{e}.tsv", out / f"rows-candidate-{e}.tsv"
        if not bf.exists():
            reasons.append(f"rows-base-{e}.tsv is missing: the window 2 review rule cannot be judged under ensemble {e}")
            continue
        b, c = join(gold, read_rows(bf), "base"), join(gold, read_rows(cf), "candidate")
        bs, cs, cmp_ = score(b), score(c), compare(b, c)
        for s in REVIEW_SETS:
            hard = sum(1 for x in cmp_[s][0] if x[3] in HARD)
            known = sum(1 for x in cmp_[s][0] if x[3] == "money" and x[0] in churn.get(s, ()))
            report.append(f"| {e} | {s} | {bs[s]['gold']} -> {cs[s]['gold']} ({cs[s]['gold'] - bs[s]['gold']:+d}) | "
                          f"-{len(cmp_[s][0])}/+{len(cmp_[s][1])} | {hard} ({known} on the churn list) | {noise.get(s)} |")
        reasons += window2_check(bs, cs, cmp_, noise, e, churn)
    return reasons, report


def cmd_window2(argv):
    reasons, report = window2_for_cycle(_arg(argv, "--out"))
    print("| ensemble | set | gold-scored base -> candidate | lost/gained | money/wrong-side lost | noise bound |")
    print("|---|---|---|---|---|---|")
    print("\n".join(report))
    print("window 2 review rule: " + ("PASS" if not reasons else "FAIL"))
    for r in reasons:
        print(f"- {r}")
    return 0 if not reasons else 1


def main(argv):
    if not argv:
        print(__doc__)
        return 2
    cmd = {"score": cmd_score, "compare": cmd_compare, "noise": cmd_noise, "window2": cmd_window2}.get(argv[0])
    if cmd is None:
        print("unknown command (see the header)")
        return 2
    return cmd(argv[1:])


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
