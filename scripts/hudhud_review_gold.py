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
  window2 --out CYCLE_DIR                  the window 2 rule on a cycle's rows files (exit 0 pass, 1 fail): the review sets AND (BC-1261)
                                           the owner lists and held-out rows
  window3 --out CYCLE_DIR                  the window 3 rule (D15-16) on a cycle's rows files, with the paired mean over 10 ensembles,
                                           and E9 beside it
  e9 --out CYCLE_DIR                       E9 alone (D15-20, BC-1349): the rules-only masked money count and every consistent loss over
                                           the 11 ensembles (a money one refuses)
  pairs --rows DIR                         owner-list, held-out and review noise of today's bank learnt again, as PAIRS of re-learnings
                                           (window 3 derivation: docs/training-window-plan-14dec2026.md, "Window 3 rules")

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
# Re-pinned 19 Dec 2026 (D15-27): Track E's gold change (review_d 2 rows moved to Remind / Reorder, review_o 3 rows moved to Remind and
# 1 MISS row now OK as Remind) made the hashes of 15 Dec stale. The noise was MEASURED AGAIN on the changed files and the shipped bank
# (same script, ensembles 1000..20000, seeds 313..327): every bound stays at or above the new maximum, no churn row is new, so only the
# hashes move. The 15 Dec hashes were review_d 4e3ab5fc..., review_o a6ce6409...; the table is in D15-27.
# 20 Dec 2026 (D97, owner chose option A): these two (and SHA_W3) are now pin_sha() = the INPUT columns, not the whole file. The files were
# byte for byte the ones the noise was measured on (whole-file sha256 e8676e49... / 547ff929... still equal the old pins), so no noise run
# was needed: only the kind of hash changed. From now a gold change is a row in docs/gold-change-log.tsv, not a re-pin.
REVIEW_SHA_W2 = {"review_d": "7b8df4e01c951235ffab14b441eb4790ff20867710409a3689e1e1a01a3e3b82",
                 "review_o": "076fb488090c266671b761f2e2343208cb8d7ceb5b3d8b3accbfe1c999510eec"}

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


# ---------------------------------------------------------------------------------------------------------------------
# The owner lists and the held-out rows (BC-1261, 15 Dec 2026; D15-15's owner half and W4's money-reading rule outside the review
# sets). Their rows carry only the cycle's own right flag and the reading shown (no gold column in the rows file): the gold is read
# from the set's own file (owner: the answers that are right, held-out: the label), only to class a lost row.

PLAIN_SETS = ("owner_set", "owner_1000", "heldout")
ALL_SETS = PLAIN_SETS + REVIEW_SETS

# D15-15's owner half, as the decision wrote it (measured 15 Dec against the shipped sense: owner_set 156..161 against 160,
# owner_1000 816..823 against 817). Judged under EVERY ensemble the cycle measures, as the review bound is. The held-out count has
# no bound here (rule 4's -6 stays); its lost rows are judged by the money rule below.
PLAIN_NOISE_W2 = {"owner_set": 4, "owner_1000": 1}
# D15-15 names no owner or held-out churn row: under w2 EVERY lost owner or held-out row that becomes a money reading is a hard zero.
PLAIN_CHURN_W2 = {"owner_set": frozenset(), "owner_1000": frozenset(), "heldout": frozenset()}

# A held-out row's reading is a bank LABEL (Hudhud.labelOf), not a HudhudShown spelling: the labels that put a money figure in front
# of the owner, the mirror of MONEY_EXACT (a figure of what is owed, sold, earned, in the drawer or the cashbook, an entry, a party's
# money facts, a price). SIDE_OF_LABEL mirrors SIDE_OF_SHOWN for the labels.
MONEY_LABELS = {
    "to_get", "to_give", "not_paid", "who_owes_most", "who_owes_least", "sales_today", "sales_period", "profit", "collected",
    "drawer", "cashbook_today", "party_balance", "party_last_payment", "party_limit", "party_promise", "party_when_pays",
    "entry_gave", "entry_got", "goods_price",
}
SIDE_OF_LABEL = {"to_get": "RECEIVE", "who_owes_most": "RECEIVE", "who_owes_least": "RECEIVE", "not_paid": "RECEIVE",
                 "to_give": "PAY", "collected": "IN", "entry_got": "IN", "entry_gave": "OUT"}


def load_plain(res=RES):
    """set -> key -> list of (line, gold readings) for every row of the owner lists and the held-out set. Owner key: the row's id
    (HudhudBaseline writes `set, id, right, shown`); held-out key: language, label, text. Lines are the file's own, 1-based."""
    out = {}
    for s in PLAIN_SETS:
        g = defaultdict(list)
        for n, raw in enumerate((Path(res) / f"{s}.tsv").read_text(encoding="utf-8").split("\n"), 1):
            if not raw.strip() or raw.startswith("#"):
                continue
            c = raw.split("\t")
            if s == "heldout":
                if len(c) != 3:
                    raise SystemExit(f"{s}.tsv:{n}: {len(c)} columns, 3 expected")
                g[(c[0], c[1], c[2])].append((n, [c[1]]))
            else:
                if len(c) < 3:
                    raise SystemExit(f"{s}.tsv:{n}: {len(c)} columns, 3 or 4 expected")
                g[(c[0],)].append((n, c[-1].split("|")))
        out[s] = g
    return out


def read_plain_rows(path):
    """set -> key -> list of (right flag, shown) for the owner and held-out rows of a cycle rows file (review rows skipped)."""
    out = {s: defaultdict(list) for s in PLAIN_SETS}
    for raw in Path(path).read_text(encoding="utf-8").split("\n"):
        if not raw:
            continue
        c = raw.split("\t")
        if c[0] == "heldout":
            if len(c) != 6:
                raise SystemExit(f"{Path(path).name}: a heldout row with {len(c)} fields, 6 expected")
            out["heldout"][(c[1], c[2], c[3])].append((c[4] == "1", c[5]))
        elif c[0] in ("owner_set", "owner_1000"):
            if len(c) != 4:
                raise SystemExit(f"{Path(path).name}: a {c[0]} row with {len(c)} fields, 4 expected")
            out[c[0]][(c[1],)].append((c[2] == "1", c[3]))
    return out


def join_plain(gold, rows, what="rows"):
    """set -> list of (line, gold readings, shown, right flag), one per row of the file; every row must be in the rows file."""
    out = {}
    for s in PLAIN_SETS:
        res = []
        for key, golds in gold[s].items():
            got = rows[s].get(key, [])
            if len(got) != len(golds):
                raise SystemExit(f"{what}: {s}.tsv:{golds[0][0]} has {len(got)} reading(s) in the rows file, {len(golds)} expected")
            for (line, g), (flag, shown) in zip(sorted(golds, key=lambda x: x[0]), sorted(got, key=lambda x: x[1])):
                res.append((line, g, shown, flag))
        extra = sum(len(v) for k, v in rows[s].items() if k not in gold[s])
        if extra:
            raise SystemExit(f"{what}: {extra} {s} row(s) in the rows file are not rows of {s}.tsv (the set moved?)")
        out[s] = sorted(res, key=lambda x: x[0])
    return out


def plain_lost_class(s, gold, shown):
    """The class of an owner or held-out row right before and wrong now: 'wrong side' and 'money' are hard (unless a money row is on
    the churn list), 'other' is read by a person."""
    if s == "heldout":
        money, side, gsides = shown in MONEY_LABELS, SIDE_OF_LABEL.get(shown), {SIDE_OF_LABEL[g] for g in gold if g in SIDE_OF_LABEL}
    else:
        money, side, gsides = is_money(shown), SIDE_OF_SHOWN.get(shown), {SIDE_OF_SHOWN[g] for g in gold if g in SIDE_OF_SHOWN}
    if side and gsides and side not in gsides and OPPOSITE[side] in gsides:
        return "wrong side"
    return "money" if money else "other"


def score_plain(joined):
    """set -> rows the cycle's own flag counts right (the figure figures.tsv holds), and the rows scored."""
    return {s: {"n": sum(1 for *_, f in rows if f), "ok": len(rows)} for s, rows in joined.items()}


def compare_plain(base, cand):
    """set -> (lost, gained): lost = right in [base], not in [cand]: (line, gold text, shown now, class); gained = the reverse."""
    out = {}
    for s in PLAIN_SETS:
        b = {line: f for line, _, _, f in base[s]}
        lost, gained = [], []
        for line, g, sh, f in cand[s]:
            if b.get(line) and not f:
                lost.append((line, "|".join(g), sh, plain_lost_class(s, g, sh)))
            elif b.get(line) is False and f:
                gained.append((line, "|".join(g), sh))
        out[s] = (lost, gained)
    return out


def _short(gold_text):
    """An owner row's answer list for a reason line: the first two answers and how many more (file:line is what names the row)."""
    parts = gold_text.split("|")
    return "|".join(parts[:2]) + (f"|+{len(parts) - 2} more" if len(parts) > 2 else "")


def plain_check(base_n, cand_n, lost, bounds, ensemble, churn):
    """Reasons the owner / held-out part of a rule fails under one ensemble ([] = passes). Pure. [bounds] set -> rows the candidate
    may sit under its base (a set without a bound has no count rule here); no lost row reads a wrong side; no lost row becomes a
    money reading unless it is on [churn] (set -> lines): those count inside the bound and are listed for a person."""
    reasons = []
    for s in PLAIN_SETS:
        n = bounds.get(s)
        b, c = base_n[s]["n"], cand_n[s]["n"]
        if n is not None and c < b - n:
            reasons.append(f"{s} under ensemble {ensemble}: right {b} -> {c} ({c - b:+d}), more than the measured bound -{n}")
        for line, g, sh, cls in lost[s][0]:
            if cls == "wrong side" or (cls == "money" and line not in churn.get(s, ())):
                reasons.append(f"{s}.tsv:{line} under ensemble {ensemble}: a lost row is now a {cls} reading ({_short(g)} -> {sh}; hard zero)")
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
        print(f"{s}.tsv inputs sha256 {pin_sha(RES / f'{s}.tsv')}  whole file {file_sha(RES / f'{s}.tsv')}")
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
    """sha256 of the whole file (inputs AND gold). Since D97 (20 Dec 2026, owner chose option A) this is logged in
    docs/gold-change-log.tsv, not pinned: a gold change is a logged row, no longer a re-pin."""
    return hashlib.sha256(Path(path).read_bytes()).hexdigest()


# D97 option A (owner's yes, 20 Dec 2026): the pins hold the INPUT columns of each frozen set (the sentences, the sentence before
# one, the language or id, with each row's own line number so the churn lists still name the same rows) and NOT the gold (status /
# right answers / shown reading). A wrong gold can then be corrected without re-measuring the noise, but only as a logged change:
# docs/gold-change-log.tsv (test_the_gold_change_log_names_every_file_as_it_is). Columns kept: file layouts as read in the sets' headers.
INPUT_COLS = {"heldout": (0, 2), "owner_set": (0, 1), "owner_1000": (0, 1, 2), "review_d": (0, 2, 3), "review_o": (0, 2, 3)}


def pin_sha(path):
    """sha256 of the input columns of a frozen set (see INPUT_COLS): a changed sentence, a moved or added row, a changed line
    number moves it; a changed right answer does not. The set is named by the file's stem."""
    path = Path(path)
    cols = INPUT_COLS[path.stem]
    h = hashlib.sha256()
    for n, raw in enumerate(path.read_text(encoding="utf-8").split("\n"), 1):
        if not raw.strip() or raw.startswith("#"):
            continue
        c = raw.split("\t")
        h.update((str(n) + "\t" + "\t".join(c[i] if i < len(c) else "" for i in cols) + "\n").encode("utf-8"))
    return h.hexdigest()


def cycle_ensembles(out):
    """The ensembles a cycle folder has candidate rows for, the shipped 313 first."""
    return sorted({f.stem.split("-")[-1] for f in Path(out).glob("rows-candidate-*.tsv")}, key=lambda e: (e != "313", int(e)))


def _load_pair(out, e, gold, pgold, reasons, rule):
    """(base, cand) joined rows of one ensemble, both the review and the plain sets; None (and a reason) when a file is missing."""
    bf, cf = Path(out) / f"rows-base-{e}.tsv", Path(out) / f"rows-candidate-{e}.tsv"
    if not bf.exists():
        reasons.append(f"rows-base-{e}.tsv is missing: the {rule} rule cannot be judged under ensemble {e}")
        return None
    return ((join(gold, read_rows(bf), "base"), join_plain(pgold, read_plain_rows(bf), "base")),
            (join(gold, read_rows(cf), "candidate"), join_plain(pgold, read_plain_rows(cf), "candidate")))


def _report_lines(e, bs, cs, cmp_, pbs, pcs, pcmp, noise, pnoise, churn, pchurn):
    rows = []
    for s in PLAIN_SETS:
        hard = sum(1 for x in pcmp[s][0] if x[3] in HARD)
        known = sum(1 for x in pcmp[s][0] if x[3] == "money" and x[0] in pchurn.get(s, ()))
        rows.append(f"| {e} | {s} | {pbs[s]['n']} -> {pcs[s]['n']} ({pcs[s]['n'] - pbs[s]['n']:+d}) | "
                    f"-{len(pcmp[s][0])}/+{len(pcmp[s][1])} | {hard} ({known} on the churn list) | {pnoise.get(s, '-')} |")
    for s in REVIEW_SETS:
        hard = sum(1 for x in cmp_[s][0] if x[3] in HARD)
        known = sum(1 for x in cmp_[s][0] if x[3] == "money" and x[0] in churn.get(s, ()))
        rows.append(f"| {e} | {s} | {bs[s]['gold']} -> {cs[s]['gold']} ({cs[s]['gold'] - bs[s]['gold']:+d}) | "
                    f"-{len(cmp_[s][0])}/+{len(cmp_[s][1])} | {hard} ({known} on the churn list) | {noise.get(s)} |")
    return rows


def window2_for_cycle(out, noise=None, res=RES, churn=None, shas=None, plain_noise=None, plain_churn=None):
    """(reasons, report lines) of the window 2 rule on a cycle's DIR, every ensemble with both rows files: the review sets (gold-scored,
    NOISE_W2, CHURN_MONEY_W2) AND, since BC-1261, the owner lists and held-out rows (D15-15's owner bounds PLAIN_NOISE_W2, and the money
    reading hard zero with no churn row). Every failing item is listed."""
    noise = NOISE_W2 if noise is None else noise
    churn = CHURN_MONEY_W2 if churn is None else churn
    shas = REVIEW_SHA_W2 if shas is None else shas
    pnoise = PLAIN_NOISE_W2 if plain_noise is None else plain_noise
    pchurn = PLAIN_CHURN_W2 if plain_churn is None else plain_churn
    out = Path(out)
    gold, _ = load_gold(res)
    pgold = load_plain(res)
    reasons, report = [], []
    for s in REVIEW_SETS:
        if shas.get(s) != pin_sha(Path(res) / f"{s}.tsv"):
            reasons.append(f"{s}.tsv inputs are not the ones the noise was measured on (REVIEW_SHA_W2): measure the noise again first")
    ens = cycle_ensembles(out)
    if not ens:
        return ["no rows-candidate-*.tsv in the run: the window 2 review rule cannot be judged"], report
    for e in ens:
        pair = _load_pair(out, e, gold, pgold, reasons, "window 2")
        if pair is None:
            continue
        (b, pb), (c, pc) = pair
        bs, cs, cmp_ = score(b), score(c), compare(b, c)
        pbs, pcs, pcmp = score_plain(pb), score_plain(pc), compare_plain(pb, pc)
        report += _report_lines(e, bs, cs, cmp_, pbs, pcs, pcmp, noise, pnoise, churn, pchurn)
        reasons += window2_check(bs, cs, cmp_, noise, e, churn)
        reasons += plain_check(pbs, pcs, pcmp, pnoise, e, pchurn)
    return reasons, report


# The window 3 numbers (D15-16): derived in docs/training-window-plan-14dec2026.md, "Window 3 rules (D15-16)"; filled below from
# `hudhud_review_gold.py pairs` run on the measured re-learnings. Thresholds may not change between cycles (plan part 6).
W3_JUDGED = ("313", "1000", "2000")      # the ensembles whose per-ensemble rules are enforced; the others feed the paired mean only
# Measured 15 Dec 2026 on today's unchanged bank (bank.tsv 3c297443..., 13374 lines) learnt again under the 20 other 15-seed
# ensembles 1000..20000 and read with the shipped reader (scripts/experiments/hudhud_review_noise.sh, then
# `hudhud_review_gold.py pairs`). "313" = a candidate under the shipped ensemble against the shipped sense: the largest loss any of the
# 20 re-learnings showed against it (D15-15's 4 and 1, review 5 and 5, held-out 5). "pair" = a candidate against its base learnt the
# same way (ensembles 1000 / 2000): the largest loss between any two of the 21 re-learnings (210 unordered pairs; the range).
NOISE_W3 = {"313": {"owner_set": 4, "owner_1000": 1, "heldout": 5, "review_d": 5, "review_o": 5},
            "pair": {"owner_set": 5, "owner_1000": 7, "heldout": 6, "review_d": 5, "review_o": 5}}
# The rows (file lines) that became a money reading in a re-learning of the unchanged bank, with how often: "313" = against the
# shipped sense, over the 20 re-learnings (for a candidate under the shipped ensemble); "pair" = between any two of the 21
# re-learnings, over the 420 ordered pairs (for 1000 / 2000). A lost row on the list counts inside the bound and is listed for a
# person; any other lost row that becomes a money reading is a hard zero.
CHURN_COUNT_W3 = {
    "313": {"owner_set": {28: 10, 29: 1, 35: 9, 180: 9}, "owner_1000": {120: 4, 133: 2, 228: 7, 437: 17, 464: 9, 616: 11},
            "heldout": {46: 3, 156: 1, 232: 1, 362: 1, 559: 5, 601: 1, 1010: 7, 1135: 6},
            "review_d": {8: 3, 433: 2, 478: 2, 885: 1}, "review_o": {39: 6, 151: 2}},
    "pair": {"owner_set": {28: 110, 29: 20, 35: 108, 102: 91, 136: 108, 180: 72},
             "owner_1000": {62: 68, 76: 84, 120: 56, 130: 90, 133: 38, 166: 108, 228: 98, 262: 20, 437: 68, 464: 90, 616: 110, 736: 68},
             "heldout": {46: 54, 156: 20, 232: 20, 362: 20, 559: 80, 601: 20, 877: 68, 1010: 98, 1024: 98, 1135: 90},
             "review_d": {8: 54, 433: 38, 478: 38, 885: 20}, "review_o": {39: 90, 151: 30}},
}
CHURN_MONEY_W3 = {k: {s: frozenset(v) for s, v in d.items()} for k, d in CHURN_COUNT_W3.items()}
# The files those line numbers and counts belong to (sha256): another file means they no longer name the same rows (not judged).
# Re-pinned 19 Dec 2026 (D15-27), same reason and same measurement as REVIEW_SHA_W2: owner_set (3 rows took |Remind) and owner_1000
# (3 rows took |Remind) changed; the held-out file did not. 15 Dec hashes: owner_set 69d51647..., owner_1000 d7eec6e7...
SHA_W3 = {"owner_set": "37c552a6a3b54d88fdbeb83423d617bc29a3407f4c3958085a115be4d03e440f",
          "owner_1000": "9be8663e8c435d8e906aba6ec2079fcc5feaa24d108b906853e75d4312a8b932",
          "heldout": "a83245df9cef8b2d9200b3c00260f325349a26fee1be1990dd0463f26d57116f",
          "review_d": REVIEW_SHA_W2["review_d"], "review_o": REVIEW_SHA_W2["review_o"]}
# The paired mean of ten (candidate minus base) differences: a mean below -x lies outside the band 97.5 % of pure reshuffles stay in
# (the 2.5th percentile of 20000 random matchings of the 20 re-learnings into ten pairs; sd of the mean 0.73 / 0.92 / 0.71 / 0.52 / 0.62).
MEAN_BAND_W3 = {"owner_set": 1.5, "owner_1000": 1.8, "heldout": 1.4, "review_d": 1.0, "review_o": 1.2}


def window3_for_cycle(out, res=RES, noise=None, churn=None, shas=None, mean_band=None):
    """(reasons, per-ensemble report lines, paired-mean report lines) of the window 3 rule (D15-16) on a cycle's DIR.
    Judged under 313 (against the shipped sense: bound of the loss of a re-learning against the shipped model) and under 1000 / 2000
    (against the base bank learnt the same way: bound of the difference of two re-learnings): every set's count bound, no lost row a
    wrong side, no lost row a money reading unless on the churn list of that kind (CHURN_MONEY_W3["313"] or ["pair"]). The candidate's paired mean over the ten ensembles 1000..10000
    (candidate minus base) is REPORTED beside its noise band, with each ensemble's difference; a cycle that measured fewer than ten
    cannot be judged. Every failing item is listed."""
    noise = NOISE_W3 if noise is None else noise
    churn = CHURN_MONEY_W3 if churn is None else churn
    shas = SHA_W3 if shas is None else shas
    band = MEAN_BAND_W3 if mean_band is None else mean_band
    if noise is None or churn is None or shas is None or band is None:
        return ["window 3 numbers are not set (NOISE_W3, CHURN_MONEY_W3, SHA_W3, MEAN_BAND_W3): the window 3 rule cannot be judged"], [], []
    out = Path(out)
    gold, _ = load_gold(res)
    pgold = load_plain(res)
    reasons, report, mean_rows = [], [], []
    for s in ALL_SETS:
        if shas.get(s) != pin_sha(Path(res) / f"{s}.tsv"):
            reasons.append(f"{s}.tsv inputs are not the ones the window 3 noise was measured on (SHA_W3): measure the noise again first")
    ens = cycle_ensembles(out)
    if not ens:
        return reasons + ["no rows-candidate-*.tsv in the run: the window 3 rule cannot be judged"], report, mean_rows
    for e in W3_JUDGED:
        if e not in ens:
            reasons.append(f"ensemble {e} was not measured: the window 3 rule judges 313, 1000 and 2000")
            continue
        pair = _load_pair(out, e, gold, pgold, reasons, "window 3")
        if pair is None:
            continue
        (b, pb), (c, pc) = pair
        kind = "313" if e == "313" else "pair"
        bset, churn_e = noise[kind], churn[kind]
        rbounds = {s: bset[s] for s in REVIEW_SETS}
        pbounds = {s: bset[s] for s in PLAIN_SETS if bset.get(s) is not None}
        bs, cs, cmp_ = score(b), score(c), compare(b, c)
        pbs, pcs, pcmp = score_plain(pb), score_plain(pc), compare_plain(pb, pc)
        report += _report_lines(e, bs, cs, cmp_, pbs, pcs, pcmp, rbounds, pbounds, churn_e, churn_e)
        reasons += window2_check(bs, cs, cmp_, rbounds, e, churn_e)
        reasons += plain_check(pbs, pcs, pcmp, pbounds, e, churn_e)
    # the paired mean over ten ensembles: candidate minus base, per set, counted the way each set is scored; and how often a lost row
    # became a money reading across every ensemble the cycle measured (a churn row that does it under nearly all of them is the data's)
    deltas = {s: [] for s in ALL_SETS}
    seen = defaultdict(int)
    measured = 0
    missing = [str(k) for k in MEAN_ENSEMBLES if not ((out / f"rows-base-{k}.tsv").exists() and (out / f"rows-candidate-{k}.tsv").exists())]
    for e in ens:
        if e != "313" and int(e) not in MEAN_ENSEMBLES and e not in W3_JUDGED:
            continue
        pair = _load_pair(out, e, gold, pgold, [], "window 3")
        if pair is None:
            continue
        (b, pb), (c, pc) = pair
        measured += 1
        for s, (lost_rows, _) in {**compare(b, c), **compare_plain(pb, pc)}.items():
            for line, _, _, cls in lost_rows:
                if cls == "money":
                    seen[(s, line)] += 1
        if e == "313" or int(e) not in MEAN_ENSEMBLES:
            continue
        bs, cs, pbs, pcs = score(b), score(c), score_plain(pb), score_plain(pc)
        for s in REVIEW_SETS:
            deltas[s].append(cs[s]["gold"] - bs[s]["gold"])
        for s in PLAIN_SETS:
            deltas[s].append(pcs[s]["n"] - pbs[s]["n"])
    if missing:
        reasons.append(f"the paired mean needs the ten ensembles {MEAN_ENSEMBLES[0]}..{MEAN_ENSEMBLES[-1]} (candidate and base): "
                       f"{', '.join(missing)} missing (give --others {','.join(str(k) for k in MEAN_ENSEMBLES)})")
    else:
        mean_rows.append("| set | " + " | ".join(str(k) for k in MEAN_ENSEMBLES) + " | paired mean | noise band (97.5 %) | reading |")
        mean_rows.append("|---|" + "---|" * (len(MEAN_ENSEMBLES) + 3))
        for s in ALL_SETS:
            d = deltas[s]
            m = sum(d) / len(d)
            x = band.get(s)
            reading = "no band" if x is None else ("OUTSIDE the noise (a consistent cost: read at step 8)" if m < -x else "inside the noise")
            mean_rows.append(f"| {s} | " + " | ".join(f"{v:+d}" for v in d) + f" | {m:+.1f} | -{x if x is not None else '-'} | {reading} |")
        for (s, line), n in sorted(seen.items(), key=lambda kv: (-kv[1], kv[0])):
            n313, npair = CHURN_COUNT_W3["313"].get(s, {}).get(line), CHURN_COUNT_W3["pair"].get(s, {}).get(line)
            if line in churn["313"].get(s, ()):
                note = "on the churn list" + (f": the unchanged bank did it in {n313} of 20 re-learnings" if n313 else "")
            elif line in churn["pair"].get(s, ()):
                note = "on the pair churn list" + (f": the unchanged bank did it in {npair} of 420 pairs of re-learnings" if npair else "")
            else:
                note = "NOT on the churn list"
            mean_rows.append(f"- {s}.tsv:{line} was lost as a money reading under {n} of {measured} measured ensembles ({note})")
    return reasons, report, mean_rows


def cmd_window3(argv):
    reasons, report, mean_rows = window3_for_cycle(_arg(argv, "--out"))
    print("| ensemble | set | base -> candidate | lost/gained | money/wrong-side lost | bound |")
    print("|---|---|---|---|---|---|")
    print("\n".join(report))
    print()
    print("\n".join(mean_rows))
    print("window 3 rule: " + ("PASS" if not reasons else "FAIL"))
    for r in reasons:
        print(f"- {r}")
    # E9 (D15-20): printed beside the w3 rule; its money consistent losses refuse too.
    e9_reasons, e9_lines = e9_for_cycle(_arg(argv, "--out"))
    print()
    print("E9 (D15-20, BC-1349):")
    print("\n".join(e9_lines))
    for r in e9_reasons:
        print(f"- consistent loss: {r}")
    return 0 if not (reasons or e9_reasons) else 1


def cmd_window2(argv):
    reasons, report = window2_for_cycle(_arg(argv, "--out"))
    print("| ensemble | set | gold-scored base -> candidate | lost/gained | money/wrong-side lost | noise bound |")
    print("|---|---|---|---|---|---|")
    print("\n".join(report))
    print("window 2 review rule: " + ("PASS" if not reasons else "FAIL"))
    for r in reasons:
        print(f"- {r}")
    return 0 if not reasons else 1


# ---------------------------------------------------------------------------------------------------------------------
# Window 3 (D15-16): noise measured as PAIRS of re-learnings of today's unchanged bank (the cycle compares two re-learnings under
# ensemble 1000 / 2000: the base bank and the candidate bank, each learnt that way), for every judged set.

NOISE_ENSEMBLES = tuple(range(1000, 20001, 1000))      # the 20 other 15-seed ensembles of hudhud_review_noise.sh
MEAN_ENSEMBLES = tuple(range(1000, 10001, 1000))        # the ten the paired mean is taken over (window 2's step 7 used the same ten)
MEAN_DRAWS = 20000                                       # random matchings of the measured models into base / candidate halves
MEAN_SEED = 20261215


def noise_models(rows_dir, res=RES):
    """tag ('313' = the shipped sense, else the ensemble's first seed) -> {set: {line: (right, shown, gold text, class-gold list)}}
    for every re-learning of the unchanged bank in [rows_dir] (rows-base-shipped.tsv and rows-base-ens<N>.tsv; seeds are skipped).
    Review rows are right when the reading equals their gold, owner and held-out rows by the cycle's own flag."""
    rows_dir = Path(rows_dir)
    gold, _ = load_gold(res)
    pgold = load_plain(res)
    models = {}
    for f in sorted(rows_dir.glob("rows-base-*.tsv")):
        tag = f.stem[len("rows-base-"):]
        if tag == "shipped":
            tag = "313"
        elif tag.startswith("ens"):
            tag = tag[3:]
        else:
            continue
        j = join(gold, read_rows(f), tag)
        pj = join_plain(pgold, read_plain_rows(f), tag)
        m = {}
        for s in REVIEW_SETS:
            m[s] = {line: (sh == g, sh, g, [g]) for line, g, sh, _ in j[s]}
        for s in PLAIN_SETS:
            m[s] = {line: (flag, sh, "|".join(g), g) for line, g, sh, flag in pj[s]}
        models[tag] = m
    return models


def _count(m, s):
    return sum(1 for v in m[s].values() if v[0])


def _pct(xs, q):
    """The q-quantile (0..1) of a sorted list, linear between ranks."""
    xs = sorted(xs)
    k = (len(xs) - 1) * q
    lo, hi = int(k), min(int(k) + 1, len(xs) - 1)
    return xs[lo] + (xs[hi] - xs[lo]) * (k - lo)


def _lost_money(m_from, m_to, s):
    """Lines right in [m_from] and read wrong in [m_to] as a money reading (or a wrong side): line -> class."""
    out = {}
    for line, (right, sh, g, glist) in m_to[s].items():
        if right or not m_from[s][line][0]:
            continue
        cls = lost_class(glist[0], sh) if s in REVIEW_SETS else plain_lost_class(s, glist, sh)
        if cls in HARD:
            out[line] = cls
    return out


def pair_stats(models, sets=ALL_SETS, ks=range(0, 9)):
    """Per set: the counts of every model, the differences (second minus first) over all ordered pairs, the loss against the shipped
    sense (313), the 1000 vs 2000 pair, the failure share of each loss bound, and the rows that became a money reading (or a wrong
    side) in a pair / against the shipped sense with how often. Pure (the tests drive it with made-up models)."""
    tags = sorted(models, key=lambda t: (t != "313", int(t)))
    res = {}
    for s in sets:
        cnt = {t: _count(models[t], s) for t in tags}
        diffs = [cnt[b] - cnt[a] for a in tags for b in tags if a != b]
        vs_ship = [cnt[t] - cnt["313"] for t in tags if t != "313"] if "313" in models else []
        fail = {k: sum(1 for d in diffs if d < -k) / len(diffs) for k in ks}
        pair_money, ship_money = defaultdict(int), defaultdict(int)
        wrong_side = 0
        for a in tags:
            for b in tags:
                if a == b:
                    continue
                for line, cls in _lost_money(models[a], models[b], s).items():
                    if cls == "wrong side":
                        wrong_side += 1
                    pair_money[line] += 1
                    if a == "313":
                        ship_money[line] += 1
        res[s] = {"counts": cnt, "diffs": diffs, "vs_ship": vs_ship, "fail": fail, "pair_money": dict(pair_money),
                  "ship_money": dict(ship_money), "wrong_side": wrong_side,
                  "d1000_2000": (cnt["2000"] - cnt["1000"]) if "1000" in cnt and "2000" in cnt else None}
    return res


def mean_distribution(models, sets=ALL_SETS, draws=MEAN_DRAWS, seed=MEAN_SEED, n=10):
    """The paired mean of pure reshuffles: the 20 re-learnings (not the shipped 313) are matched at random into [n] pairs, each pair's
    difference is second minus first, and the mean over the [n] pairs is taken [draws] times. Returns set -> sorted list of means."""
    import random
    tags = sorted((t for t in models if t != "313"), key=int)
    n = min(n, len(tags) // 2)          # fewer than 20 re-learnings measured (a preview): fewer pairs
    rnd = random.Random(seed)
    out = {}
    for s in sets:
        cnt = {t: _count(models[t], s) for t in tags}
        means = []
        for _ in range(draws):
            pick = rnd.sample(tags, 2 * n)
            means.append(sum(cnt[pick[i + n]] - cnt[pick[i]] for i in range(n)) / n)
        out[s] = sorted(means)
    return out


def cmd_pairs(argv):
    rows_dir = _arg(argv, "--rows")
    models = noise_models(rows_dir)
    st = pair_stats(models)
    md = mean_distribution(models)
    tags = sorted(models, key=lambda t: (t != "313", int(t)))
    print(f"# Noise of today's unchanged bank learnt again, as pairs: {len(tags)} re-learnings ({', '.join(tags)}); 313 is the shipped sense\n")
    for s in ALL_SETS:
        print(f"{s}.tsv inputs sha256 {pin_sha(RES / f'{s}.tsv')}  whole file {file_sha(RES / f'{s}.tsv')}")
    print("\n## Counts per re-learning\n")
    print("| set | shipped (313) | min | max | mean | range |")
    print("|---|---|---|---|---|---|")
    for s in ALL_SETS:
        c = st[s]["counts"]
        v = [c[t] for t in tags if t != "313"]
        print(f"| {s} | {c['313']} | {min(v)} | {max(v)} | {sum(v) / len(v):.2f} | {max(c.values()) - min(c.values())} |")
    print("\n## Differences of two re-learnings (all ordered pairs: second minus first, so the table is symmetric)\n")
    print("| set | pairs | sd | p1 | p5 | median | p95 | p99 | worst loss | pairs failing -0 | -1 | -2 | -3 | -4 | -5 | -6 | -8 |")
    print("|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|")
    for s in ALL_SETS:
        d = st[s]["diffs"]
        mu = sum(d) / len(d)
        sd = (sum((x - mu) ** 2 for x in d) / len(d)) ** 0.5
        f = st[s]["fail"]
        print(f"| {s} | {len(d)} | {sd:.2f} | {_pct(d, .01):.0f} | {_pct(d, .05):.0f} | {_pct(d, .5):.0f} | {_pct(d, .95):.0f} | {_pct(d, .99):.0f} | "
              f"{min(d)} | " + " | ".join(f"{100 * f[k]:.0f}%" for k in (0, 1, 2, 3, 4, 5, 6, 8)) + " |")
    print("\n## Against the shipped sense (313): loss of each of the other re-learnings (the 313 bound of D15-15)\n")
    for s in ALL_SETS:
        v = st[s]["vs_ship"]
        print(f"- {s}: min {min(v):+d}, max {max(v):+d}, mean {sum(v) / len(v):+.2f}; worst loss {-min(v)}; "
              f"1000 vs 2000: {st[s]['d1000_2000']:+d}")
    print("\n## Rows that became a money reading (or a wrong side) when the unchanged bank was learnt again\n")
    for s in ALL_SETS:
        pm, sm = st[s]["pair_money"], st[s]["ship_money"]
        npairs = len(tags) * (len(tags) - 1)
        print(f"- {s}: wrong side in {st[s]['wrong_side']} of {npairs} ordered pairs; {len(pm)} distinct rows became a money reading in at least "
              f"one pair, {len(sm)} against the shipped sense")
        print(f"  - against the shipped sense (line: re-learnings of {len(tags) - 1}): "
              + (", ".join(f"{l}: {n}" for l, n in sorted(sm.items())) or "-"))
        print(f"  - in any pair (line: ordered pairs of {npairs}): "
              + (", ".join(f"{l}: {n}" for l, n in sorted(pm.items())) or "-"))
    print(f"\n## Paired mean over {len(MEAN_ENSEMBLES)} ensembles: {MEAN_DRAWS} random matchings of the {len(tags) - 1} other re-learnings into ten pairs\n")
    print("| set | sd of the mean | p1 | p2.5 | p5 | median | p95 | p97.5 | p99 | share of means below -1 |")
    print("|---|---|---|---|---|---|---|---|---|---|")
    for s in ALL_SETS:
        m = md[s]
        mu = sum(m) / len(m)
        sd = (sum((x - mu) ** 2 for x in m) / len(m)) ** 0.5
        below = sum(1 for x in m if x <= -1.0) / len(m)
        print(f"| {s} | {sd:.2f} | " + " | ".join(f"{_pct(m, q):+.2f}" for q in (.01, .025, .05, .5, .95, .975, .99)) + f" | {100 * below:.1f}% |")
    return 0


# ---------------------------------------------------------------------------------------------------------------------
# E9 (D15-20, BC-1349; 16 Dec 2026, engine batch E side): what the w3 rule does not see, printed beside it (training window 3 analysis,
# docs/training-window-3-analysis.md, Fact 1 and section 6.5):
#   (a) the RULES-ONLY masked money count: the rows the shipped model reads right that the rules alone (no sense, rows-rules.tsv written by
#       HudhudCycle) read as a DIFFERENT money reading; only a sense at >= 0.99 hides each of them, so every retrain re-rolls them. A REPORT
#       (window 3: 94; D15-20's acceptance 4 wants it below 94 after batch E, judged at step 8). Each row goes to DIR/masked-money.tsv
#       (file:line and readings only).
#   (b) every CONSISTENT LOSS: a row whose right count over the 11 base models (313 and 1000..10000) exceeds the 11 candidate models' by
#       CONSISTENT_DROP or more (a pure reshuffle gives 0.21 such rows). D15-20: a money one (a lost money reading or a wrong side under some
#       candidate model) is NO-SHIP, a reason of the verdict; a non-money one is listed for step 8 (NO-SHIP unless per-class ablation shows no
#       single class brings it back). --review-rule w3 keeps its own meaning: E9's one refusal is added beside it.

CONSISTENT_DROP = 6
E9_ENSEMBLES = ("313",) + tuple(str(k) for k in MEAN_ENSEMBLES)
MASKED_W3 = 94
RULES_ROWS = "rows-rules.tsv"


def row_states(path, gold, pgold, what="rows"):
    """(set, line) -> (right, reading shown, gold readings) for every row of a rows file: a review row is right when it reads its gold, an
    owner or held-out row by the cycle's own flag (the way each set is scored)."""
    st = {}
    for s, rows in join_plain(pgold, read_plain_rows(path), what).items():
        for line, g, sh, flag in rows:
            st[(s, line)] = (bool(flag), sh, list(g))
    for s, rows in join(gold, read_rows(path), what).items():
        for line, g, sh, _ in rows:
            st[(s, line)] = (sh == g, sh, [g])
    return st


def money_reading(s, shown):
    """A reading that puts a money figure in front of the owner: a bank label for the held-out set, a HudhudShown spelling elsewhere."""
    return shown in MONEY_LABELS if s == "heldout" else is_money(shown)


def wrong_class(s, gold, shown):
    """The class of a wrong reading of a row of set [s] (its gold readings [gold]): 'wrong side', 'money', 'money lost' or 'other'."""
    return lost_class(gold[0], shown) if s in REVIEW_SETS else plain_lost_class(s, gold, shown)


def masked_money(shipped, rules):
    """The rows the shipped model reads right that the rules alone read as a DIFFERENT money reading, sorted: (set, line, rules reading,
    shipped reading). Pure."""
    out = []
    for k in sorted(shipped):
        right, sh, _ = shipped[k]
        r = rules.get(k)
        if r is None:
            raise SystemExit(f"{RULES_ROWS}: {k[0]}.tsv:{k[1]} has no rules-only reading (the files do not match)")
        if right and not r[0] and money_reading(k[0], r[1]) and r[1] != sh:
            out.append((k[0], k[1], r[1], sh))
    return out


def consistent_losses(bases, cands, drop=CONSISTENT_DROP):
    """Rows whose right count over the base models exceeds the candidate models' by [drop] or more, sorted: (set, line, base right, candidate
    right, money, the candidate's wrong readings). money: under some candidate model the row is read wrong as a money reading or a wrong side
    (D15-20: NO-SHIP). [bases] and [cands] are row_states of the same ensembles. Pure."""
    out = []
    for k in sorted(bases[0]):
        b = sum(1 for m in bases if m[k][0])
        c = sum(1 for m in cands if m[k][0])
        if b - c < drop:
            continue
        wrong = [m[k][1] for m in cands if not m[k][0]]
        classes = {wrong_class(k[0], cands[0][k][2], sh) for sh in wrong}
        out.append((k[0], k[1], b, c, bool(classes & set(HARD)), sorted(set(wrong))))
    return out


def e9_for_cycle(out, res=RES, drop=CONSISTENT_DROP, masked_before=MASKED_W3):
    """(reasons, report lines) of E9 on a cycle's DIR: (a) the rules-only masked money count (rows-rules.tsv against rows-base-313.tsv; every
    row written to DIR/masked-money.tsv), (b) every consistent loss over the 11 ensembles. The reasons are the money consistent losses only
    (D15-20: NO-SHIP); everything else is a report for step 8."""
    out = Path(out)
    gold, _ = load_gold(res)
    pgold = load_plain(res)
    reasons, lines = [], []
    ship = out / "rows-base-313.tsv"
    rules = out / RULES_ROWS
    if ship.exists() and rules.exists():
        masked = masked_money(row_states(ship, gold, pgold, "base 313"), row_states(rules, gold, pgold, "rules"))
        by_set = {s: sum(1 for m in masked if m[0] == s) for s in ALL_SETS}
        readings = defaultdict(int)
        for m in masked:
            readings[m[2]] += 1
        top = ", ".join(f"{r} {n}" for r, n in sorted(readings.items(), key=lambda kv: (-kv[1], kv[0]))[:8])
        reading = "below it" if len(masked) < masked_before else "NOT below it: D15-20 acceptance 4, read at step 8"
        lines.append(f"- (a) rules-only masked money count: {len(masked)} (window 3: {masked_before}; {reading}); by set "
                     + ", ".join(f"{s} {n}" for s, n in by_set.items()) + (f"; the rules' readings: {top}" if top else "")
                     + "; rows in masked-money.tsv")
        (out / "masked-money.tsv").write_text("row\trules reading\tshipped reading\n" + "".join(
            f"{s}.tsv:{line}\t{r}\t{sh}\n" for s, line, r, sh in masked), encoding="utf-8")
    else:
        missing = ", ".join(f.name for f in (ship, rules) if not f.exists())
        lines.append(f"- (a) rules-only masked money count: not measured ({missing} missing; HudhudCycle writes {RULES_ROWS})")
    have = [e for e in E9_ENSEMBLES if (out / f"rows-base-{e}.tsv").exists() and (out / f"rows-candidate-{e}.tsv").exists()]
    if len(have) != len(E9_ENSEMBLES):
        gone = [e for e in E9_ENSEMBLES if e not in have]
        lines.append(f"- (b) consistent loss over the {len(E9_ENSEMBLES)} ensembles: not judged ({', '.join(gone)} missing; "
                     f"give --others {','.join(str(k) for k in MEAN_ENSEMBLES)})")
        return reasons, lines
    bases = [row_states(out / f"rows-base-{e}.tsv", gold, pgold, f"base {e}") for e in have]
    cands = [row_states(out / f"rows-candidate-{e}.tsv", gold, pgold, f"candidate {e}") for e in have]
    found = consistent_losses(bases, cands, drop)
    if not found:
        lines.append(f"- (b) consistent loss (base right of {len(have)} minus candidate right of {len(have)} >= {drop}): none")
    for s, line, b, c, money, wrong in found:
        said = f"{s}.tsv:{line}: right under {b} of {len(have)} base models and {c} of {len(have)} candidate models; read now as {', '.join(wrong)}"
        if money:
            lines.append(f"- (b) {said}: MONEY, NO-SHIP (D15-20)")
            reasons.append(f"{said}: a money reading or a wrong side lost under {b - c} more ensembles than the base (hard zero)")
        else:
            lines.append(f"- (b) {said}: not money, read at step 8 (NO-SHIP unless per-class ablation shows no single class brings it back)")
    return reasons, lines


def cmd_e9(argv):
    reasons, lines = e9_for_cycle(_arg(argv, "--out"))
    print("\n".join(lines))
    print("E9 consistent-loss rule: " + ("PASS" if not reasons else "FAIL"))
    for r in reasons:
        print(f"- {r}")
    return 0 if not reasons else 1


def main(argv):
    if not argv:
        print(__doc__)
        return 2
    cmd = {"score": cmd_score, "compare": cmd_compare, "noise": cmd_noise, "window2": cmd_window2, "window3": cmd_window3,
           "e9": cmd_e9, "pairs": cmd_pairs}.get(argv[0])
    if cmd is None:
        print("unknown command (see the header)")
        return 2
    return cmd(argv[1:])


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
