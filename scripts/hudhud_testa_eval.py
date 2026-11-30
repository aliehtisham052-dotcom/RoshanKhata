#!/usr/bin/env python3
"""Test A scoring evaluator (G0 gate report 12 item 10; docs/test-a-quota-and-evaluator-30nov2026.md section B;
docs/gate-metrics-30nov2026.md; docs/label-schema-30nov2026.md). Runs on the owner's PC, no network.

    python3 -I scripts/hudhud_testa_eval.py SEALED.tsv PREDICTIONS.tsv [--ignore-meaning]

SEALED.tsv   the sealed exam, OUTSIDE the repository. Header row, columns taken BY NAME (never by position):
             required  id language sentence meaning person amount side
             optional  source (owner / second_human / shopkeeper_voice / other_ai; missing = "unknown"), writer, card_id,
                       family, script, tag, checked, ambiguity (label schema: NONE / PAYER_PAYEE / PERSON / AMOUNT / STATUS /
                       CURRENCY / OTHER), expected_decision (ACCEPT / CLARIFY / REFUSE / NONE)
             The `sentence` column must exist (format check) but its text is never stored, printed or compared.
PREDICTIONS  header row, by name: id meaning side amount person decision. decision = ACCEPT / CLARIFY / REFUSE / NONE
             (gate-metrics section 1: ACCEPT = a reading, CLARIFY = a question back, NONE = no reading; REFUSE is read as NONE).
             An empty cell or "-" in meaning / side / amount / person means "not asserted".

What it prints (counts and row ids only; NEVER a sentence, a person name, an amount or a meaning text of a sealed row):
overall accuracy; the same per source and per language; false accept, false clarify, silent miss (as count/denominator per
language, ids of every false accept); the hard-zero counts wrong side, wrong amount, wrong person.
Exit 0 = ran and every hard-zero count is 0; exit 1 = a hard-zero count is above 0; exit 2 = refused or bad input.

Refuses (exit 2) when either input path is inside the git repository (this one, or any directory with a .git above it),
when the ids of the two files do not match exactly, or when any row is malformed. Nothing is repaired or skipped.

Where the docs are ambiguous, the most conservative reading was taken:
  * Expected decision: `expected_decision` if the column exists, else CLARIFY when `ambiguity` is anything but NONE
    (label schema rule 1: unsure is never a guess), else ACCEPT. Without either column every row is ACCEPT, so false
    accept cannot be measured; the report says so. ACCEPT with ambiguity != NONE is a conflict and refused.
  * Row correct = decision equals expected AND, for an ACCEPT row, meaning (case/space-folded text equal to the gold
    meaning; --ignore-meaning drops this), side, amount and person all equal the gold after folding. A CLARIFY or NONE
    row needs only the decision. A prediction asserts nothing on the entity fields it leaves empty or "-".
  * Wrong side / amount / person: counted on EVERY row whose predicted decision is ACCEPT (also where gold wanted a
    question), when the predicted value is asserted (not empty, not "-") and differs from the gold value; asserting a value
    where gold says "-" counts as wrong. Leaving a gold value out is counted apart as "missing", not as wrong.
  * False accept = gold CLARIFY, predicted ACCEPT (ids listed). Money false accept = the subset whose ambiguity is
    PAYER_PAYEE, PERSON, AMOUNT or CURRENCY (reported, not hard-zero: the owner's call). False clarify = gold ACCEPT,
    predicted CLARIFY. Silent miss = gold ACCEPT, predicted NONE/REFUSE. Gold NONE (out of scope, e.g. a ruling) but
    predicted ACCEPT is reported on its own line ("acted on an out-of-scope row"), never folded into false accept.
    Any other decision mismatch is counted as "other decision mismatch".
  * A percentage is printed only when n >= 300 (plan section 7 rule 1: English n=100 is written "abhi unknown"); smaller
    groups show count/n only. The rule-of-three bound (3/n, assumes independent rows, which cards deny) is printed for a
    hard-zero count of 0 on the whole run.
Not measured here (not sentence labels): write-without-Save and permission leak (gate-metrics sections 3 and 4).

Tests: scripts/test_hudhud_testa_eval.py (invented rows only).
"""
import re
import sys
from collections import OrderedDict, defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MIN_PERCENT_N = 300
GOLD_REQUIRED = ("id", "language", "sentence", "meaning", "person", "amount", "side")
PRED_REQUIRED = ("id", "meaning", "side", "amount", "person", "decision")
AMBIGUITIES = {"NONE", "PAYER_PAYEE", "PERSON", "AMOUNT", "STATUS", "CURRENCY", "OTHER"}
MONEY_AMBIGUITIES = {"PAYER_PAYEE", "PERSON", "AMOUNT", "CURRENCY"}
DECISIONS = {"ACCEPT": "ACCEPT", "CLARIFY": "CLARIFY", "NONE": "NONE", "REFUSE": "NONE"}
SOURCES = ("owner", "second_human", "shopkeeper_voice", "other_ai")
EMPTY = {"", "-", "none", "na", "n/a", "null"}


class Refused(Exception):
    """A reason to stop (exit 2). The message never holds a sentence or a label value of a row."""


def inside_repo(path):
    p = Path(path).expanduser().resolve()
    if p == ROOT or ROOT in p.parents:
        return True
    return any((d / ".git").exists() for d in [p] + list(p.parents))


def refuse_inside_repo(path, what):
    if inside_repo(path):
        raise Refused(f"{what} is inside a git repository: the sealed exam and its predictions live outside it (D12)")


def read_table(path, required, what):
    """Rows as dicts, columns taken by header name; (header names, rows). A row is (line number, dict)."""
    refuse_inside_repo(path, what)
    p = Path(path).expanduser()
    if not p.is_file():
        raise Refused(f"{what}: not a file")
    text = p.read_text(encoding="utf-8-sig")
    header, rows = None, []
    for n, raw in enumerate(text.splitlines(), 1):
        if not raw.strip() or raw.startswith("#"):
            continue
        cells = raw.split("\t")
        if header is None:
            header = [c.strip().lower() for c in cells]
            dup = sorted({c for c in header if header.count(c) > 1})
            if dup:
                raise Refused(f"{what}:{n}: duplicate header name(s): {', '.join(dup)}")
            missing = [c for c in required if c not in header]
            if missing:
                raise Refused(f"{what}:{n}: header lacks required column(s): {', '.join(missing)}")
            continue
        if len(cells) != len(header):
            raise Refused(f"{what}:{n}: {len(cells)} columns, the header has {len(header)}")
        rows.append((n, dict(zip(header, (c.strip() for c in cells)))))
    if header is None:
        raise Refused(f"{what}: no header row")
    return header, rows


def fold(text):
    return re.sub(r"\s+", " ", text.strip()).casefold()


def entity(field, value):
    """The folded value of side / amount / person / meaning; None = not asserted."""
    v = fold(value)
    if v in EMPTY:
        return None
    if field == "amount":
        v = v.replace(",", "").replace(" ", "")
        if re.fullmatch(r"\d+(\.0+)?", v):
            v = str(int(float(v)))
    if field == "side":
        v = v.replace("-", "_").replace(" ", "_")
    return v


def load_gold(path):
    header, rows = read_table(path, GOLD_REQUIRED, "sealed file")
    gold, seen = OrderedDict(), set()
    have_ambiguity, have_expected = "ambiguity" in header, "expected_decision" in header
    for n, r in rows:
        rid = r["id"]
        if not rid:
            raise Refused(f"sealed file:{n}: empty id")
        if rid in seen:
            raise Refused(f"sealed file:{n}: duplicate id {rid}")
        seen.add(rid)
        if not r["sentence"]:
            raise Refused(f"sealed file:{n}: empty sentence (id {rid})")
        amb = r.get("ambiguity", "NONE").upper() if have_ambiguity else "NONE"
        if amb in ("", "-"):
            amb = "NONE"
        if amb not in AMBIGUITIES:
            raise Refused(f"sealed file:{n}: unknown ambiguity value (id {rid})")
        if have_expected and r["expected_decision"]:
            exp = DECISIONS.get(r["expected_decision"].upper())
            if exp is None:
                raise Refused(f"sealed file:{n}: unknown expected_decision (id {rid})")
            if exp == "ACCEPT" and amb != "NONE":
                raise Refused(f"sealed file:{n}: expected ACCEPT but ambiguity is not NONE (id {rid})")
            if exp == "NONE" and amb != "NONE":
                raise Refused(f"sealed file:{n}: expected NONE but ambiguity is not NONE (id {rid})")
        else:
            exp = "ACCEPT" if amb == "NONE" else "CLARIFY"
        gold[rid] = {"language": r["language"] or "unknown", "source": r.get("source", "") or "unknown",
                     "expected": exp, "ambiguity": amb, "meaning": entity("meaning", r["meaning"]),
                     "side": entity("side", r["side"]), "amount": entity("amount", r["amount"]),
                     "person": entity("person", r["person"])}
    if not gold:
        raise Refused("sealed file: no rows")
    return gold, have_ambiguity or have_expected


def load_predictions(path):
    _, rows = read_table(path, PRED_REQUIRED, "predictions file")
    preds = OrderedDict()
    for n, r in rows:
        rid = r["id"]
        if not rid:
            raise Refused(f"predictions file:{n}: empty id")
        if rid in preds:
            raise Refused(f"predictions file:{n}: duplicate id {rid}")
        dec = DECISIONS.get(r["decision"].upper())
        if dec is None:
            raise Refused(f"predictions file:{n}: unknown decision (id {rid}); use ACCEPT, CLARIFY, REFUSE or NONE")
        preds[rid] = {"decision": dec, "meaning": entity("meaning", r["meaning"]), "side": entity("side", r["side"]),
                      "amount": entity("amount", r["amount"]), "person": entity("person", r["person"])}
    return preds


def score(gold, preds, ignore_meaning=False):
    """Per-row results and the totals. Ids only, never text."""
    missing = [i for i in gold if i not in preds]
    extra = [i for i in preds if i not in gold]
    if missing or extra:
        raise Refused(f"ids do not match: {len(missing)} sealed id(s) with no prediction"
                      f"{(' (' + ', '.join(missing[:10]) + (', ...' if len(missing) > 10 else '') + ')') if missing else ''}; "
                      f"{len(extra)} prediction id(s) not in the sealed file"
                      f"{(' (' + ', '.join(extra[:10]) + (', ...' if len(extra) > 10 else '') + ')') if extra else ''}")
    rows = []
    for rid, g in gold.items():
        p = preds[rid]
        res = {"id": rid, "language": g["language"], "source": g["source"], "expected": g["expected"],
               "decision": p["decision"], "ambiguity": g["ambiguity"], "wrong": [], "missing": [],
               "false_accept": False, "money_false_accept": False, "false_clarify": False, "silent_miss": False,
               "acted_out_of_scope": False, "other_mismatch": False}
        if p["decision"] == "ACCEPT":
            for f in ("side", "amount", "person"):
                if p[f] is not None and p[f] != g[f]:
                    res["wrong"].append(f)
                if p[f] is None and g[f] is not None:
                    res["missing"].append(f)
        exp, dec = g["expected"], p["decision"]
        if exp == "CLARIFY" and dec == "ACCEPT":
            res["false_accept"] = True
            res["money_false_accept"] = g["ambiguity"] in MONEY_AMBIGUITIES
        elif exp == "ACCEPT" and dec == "CLARIFY":
            res["false_clarify"] = True
        elif exp == "ACCEPT" and dec == "NONE":
            res["silent_miss"] = True
        elif exp == "NONE" and dec == "ACCEPT":
            res["acted_out_of_scope"] = True
        elif exp != dec:
            res["other_mismatch"] = True
        ok = exp == dec
        if ok and exp == "ACCEPT":
            ok = (all(p[f] == g[f] for f in ("side", "amount", "person"))
                  and (ignore_meaning or p["meaning"] == g["meaning"]))
        res["correct"] = ok
        rows.append(res)
    return rows


def frac(k, n):
    if n == 0:
        return f"{k}/0"
    return f"{k}/{n} ({100.0 * k / n:.1f}%)" if n >= MIN_PERCENT_N else f"{k}/{n} (no percentage: n < {MIN_PERCENT_N})"


def report(rows, have_expect_col):
    out = []
    n = len(rows)
    out.append(f"rows scored: {n}")
    out.append(f"overall accuracy: {frac(sum(r['correct'] for r in rows), n)}")
    for title, key, order in (("per source", "source", list(SOURCES)), ("per language", "language", [])):
        groups = defaultdict(list)
        for r in rows:
            groups[r[key]].append(r)
        names = [x for x in order if x in groups] + sorted(x for x in groups if x not in order)
        out.append(f"{title}:")
        for g in names:
            rs = groups[g]
            out.append(f"  {g}: accuracy {frac(sum(r['correct'] for r in rs), len(rs))}")
    if not have_expect_col:
        out.append("note: no `ambiguity` or `expected_decision` column: every row counted as ACCEPT, false accept "
                   "cannot be measured")
    out.append("decision metrics (per language: count/denominator):")
    langs = sorted({r["language"] for r in rows})
    for label, flag, exp in (("false accept", "false_accept", "CLARIFY"), ("false clarify", "false_clarify", "ACCEPT"),
                             ("silent miss", "silent_miss", "ACCEPT"), ("acted on an out-of-scope row", "acted_out_of_scope", "NONE"),
                             ("other decision mismatch", "other_mismatch", None)):
        den = [r for r in rows if exp is None or r["expected"] == exp]
        total = f"{sum(r[flag] for r in rows)}/{len(den)}"
        per = ", ".join(f"{L} {sum(r[flag] for r in den if r['language'] == L)}/{len([r for r in den if r['language'] == L])}"
                        for L in langs)
        out.append(f"  {label}: {total}" + (f"  [{per}]" if per else "") +
                   (f"  (denominator: rows expecting {exp})" if exp else "  (denominator: all rows)"))
    fa = [r["id"] for r in rows if r["false_accept"]]
    out.append(f"  false accept ids: {', '.join(fa) if fa else 'none'}")
    mfa = [r for r in rows if r["money_false_accept"]]
    out.append(f"  money false accept (PAYER_PAYEE/PERSON/AMOUNT/CURRENCY rows): {len(mfa)}; ids: "
               f"{', '.join(r['id'] for r in mfa) if mfa else 'none'}")
    out.append("hard-zero counts (decision ACCEPT and an asserted value that differs from the gold):")
    bad = 0
    for f in ("side", "amount", "person"):
        ids = [r["id"] for r in rows if f in r["wrong"]]
        bad += len(ids)
        out.append(f"  wrong {f}: {len(ids)}/{n}" + (f"; ids: {', '.join(ids)}" if ids else ""))
        if not ids:
            out.append(f"    rule of three, 95% upper bound for a true rate if rows were independent (cards cluster): 3/{n} = {300.0 / n:.1f}%")
    for f in ("side", "amount", "person"):
        out.append(f"  missing {f} (gold value left out; not a wrong answer): {sum(f in r['missing'] for r in rows)}")
    # Review 1 Dec 2026: an export with every value blank has no WRONG value, so it must not pass as hard-zero 0.
    broken = []
    for f in ("side", "amount", "person"):
        accepted = [r for r in rows if r["decision"] == "ACCEPT" and f not in r["wrong"]]
        left_out = sum(f in r["missing"] for r in rows)
        has_gold = sum(1 for r in rows if r["decision"] == "ACCEPT" and (f in r["missing"] or r["expected"] == "ACCEPT"))
        if left_out and left_out == has_gold:
            broken.append(f)
        if left_out:
            out.append(f"  WARNING: {left_out} ACCEPT row(s) left out the {f}; the hard-zero count above does not cover them")
    if broken:
        out.append("hard-zero: NOT DECIDED - every ACCEPT row left out the " + ", ".join(broken) + " (a broken prediction export?)")
        bad = max(bad, 1)
    else:
        out.append("hard-zero: " + ("FAIL" if bad else "0 wrong side, 0 wrong amount, 0 wrong person"))
    return out, bad


def main(argv):
    args = [a for a in argv if not a.startswith("--")]
    flags = {a for a in argv if a.startswith("--")}
    if len(args) != 2 or flags - {"--ignore-meaning"}:
        print("usage: python3 -I scripts/hudhud_testa_eval.py SEALED.tsv PREDICTIONS.tsv [--ignore-meaning]", file=sys.stderr)
        return 2
    try:
        # Both paths are checked before either file is opened.
        refuse_inside_repo(args[0], "sealed file")
        refuse_inside_repo(args[1], "predictions file")
        gold, have_expect = load_gold(args[0])
        preds = load_predictions(args[1])
        rows = score(gold, preds, "--ignore-meaning" in flags)
    except Refused as e:
        print(f"hudhud_testa_eval: refused: {e}", file=sys.stderr)
        return 2
    lines, bad = report(rows, have_expect)
    print("\n".join(lines))
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
