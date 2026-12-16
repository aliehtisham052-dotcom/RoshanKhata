#!/usr/bin/env python3
"""Checks docs/knowledge-candidates-16dec2026.tsv (Marhala 5, K5 cards) with the same field rules as scripts/check_knowledge_atoms.py.

    python3 scripts/check_knowledge_candidates.py [path-to-candidates.tsv]     # exit 1 on any problem

The validation of one row (`check_row`) is copied from check_knowledge_atoms.check(): id and module, formula ids in
docs/formula-book.tsv, sources / addresses / tiers that pair up, https, tiers 1 to 5 and not all 5, no AI named, REFUSED_HOSTS (OpenStax),
date read a real day and not after today, reviewed_by never empty, the lifecycle (source present, status one of four, a DRAFT may be
"pending", a REVIEWED or ACTIVE row needs a person and a day). Differences from the atoms table, all deliberate:
  - title / definition / example / exception hold the WORDS (the atoms table holds string keys, made when a card goes in), so the
    locale-key check is replaced by text checks;
  - the flag may also be TAX and SCHOLAR is written in capitals (the atoms checker knows only "scholar": it must learn "TAX" before
    a TAX card goes in);
  - the id must be free in atoms.tsv, and the ids must not repeat inside the candidates;
  - Marhala 5 content rules: a definition is at most two sentences; no tax rate in module 6; no pesticide or medicine dose in any card; no
    app or assistant name; a card that touches riba, interest, a late charge, Zakat, a pledge, a guarantee or murabaha must be flagged SCHOLAR;
    module 6 cards are flagged TAX and module 7 cards SCHOLAR; a worked example holds a figure (except the tax words, which may say none).
"""
import csv
import datetime
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(Path(__file__).resolve().parent))
import check_knowledge_atoms as atoms  # noqa: E402  (the shipped checker: columns, statuses, AI words, refused hosts)

CANDIDATES = ROOT / "docs/knowledge-candidates-16dec2026.tsv"
FLAGS = ["-", "SCHOLAR", "TAX"]
SHARIAH_WORDS = re.compile(r"riba|interest|late charge|late fee|zakat|nisab|pledge|rahn|guarant|kafil|kafalah|murabaha|qarz|hanafi|scholar", re.I)
RATE_WORDS = re.compile(r"\d\s*(%|percent|per cent)|\brate of\b.*\btax\b|\btax rate", re.I)
DOSE_WORDS = re.compile(r"\b\d+(\.\d+)?\s*(mg|ml|g|gm|gram|grams|kg|litre|litres|l|cc|tablet|tablets|capsule|capsules)\b\s*(per|/|a|each)\s*(acre|kanal|hectare|litre|day|dose|tank|bag)|\bdose\b|\bdosage\b", re.I)
NAMES = re.compile(r"hudhud|roshan\s*khata|billy", re.I)
SENTENCE_END = re.compile(r"(?<=[.!?])\s+(?=[A-Z0-9'\"(])")


def sentences(text):
    return [s for s in SENTENCE_END.split(text.strip()) if s]


def check_row(d, formula_ids, taken_ids, today):
    """One candidate row (a dict by column) against the atoms checker's rules; returns a list of problems."""
    out = []
    aid = d["id"]
    if not re.fullmatch(r"K\d{3}", aid) or aid in taken_ids:
        out.append(f"{aid}: malformed, repeated, or already an id in atoms.tsv")
    if not d["module"].isdigit() or not (1 <= int(d["module"]) <= 8) or aid[1:2] != d["module"]:
        out.append(f"{aid}: module {d['module']!r} is not 1 to 8 or not the id's hundreds")
    for col in ("title", "definition", "example", "exception"):
        v = d[col].strip()
        if not v or v == "-":
            out.append(f"{aid}: {col} is empty (a candidate carries its words)")
        elif v.startswith("hudhud_kn_"):
            out.append(f"{aid}: {col} is a string key; candidates carry the words")
        elif "\t" in v or "\n" in v or " | " in v:
            out.append(f"{aid}: {col} holds a tab, a newline or ' | '")
    if d["formula_id"] != "-":
        for fid in d["formula_id"].split(";"):
            if fid.strip() not in formula_ids:
                out.append(f"{aid}: formula {fid.strip()!r} is not in docs/formula-book.tsv")
    names = [x.strip() for x in d["source"].split(" | ")]
    urls = [x.strip() for x in d["source_url"].split(" | ")]
    tiers = [x.strip() for x in d["source_tier"].split(" | ")]
    if not (len(names) == len(urls) == len(tiers)) or not names[0]:
        out.append(f"{aid}: sources, addresses and tiers do not pair up")
    for u in urls:
        if not u.startswith("https://"):
            out.append(f"{aid}: source address {u!r} is not https")
        host = re.sub(r"^https://([^/:]+).*$", r"\1", u).lower()
        for refused, why in atoms.REFUSED_HOSTS.items():
            if host == refused or host.endswith("." + refused):
                out.append(f"{aid}: source {u!r} is on {refused}, which may not be cited: {why}")
    good = [t for t in tiers if t in ("1", "2", "3", "4", "5")]
    if len(good) != len(tiers):
        out.append(f"{aid}: a source tier is not 1 to 5 ({d['source_tier']!r})")
    elif all(t == "5" for t in tiers):
        out.append(f"{aid}: every source is tier 5 (a blog or a forum never stands alone)")
    elif all(t == "4" for t in tiers) and d["flag"] != "SCHOLAR":
        out.append(f"{aid}: only tier 4 sources, so the card needs the SCHOLAR flag (a fatwa or a publisher is not enough alone)")
    for col in ("source", "source_url", "reviewed_by"):
        if atoms.AI_WORDS.search(d[col]):
            out.append(f"{aid}: an AI named in {col} ({d[col]!r}); an AI is never a source or a reviewer")
    try:
        day = datetime.date.fromisoformat(d["date_read"])
        if day > today:
            out.append(f"{aid}: date read {day} is after today")
    except ValueError:
        out.append(f"{aid}: date read {d['date_read']!r} is not YYYY-MM-DD")
    if not d["reviewed_by"].strip():
        out.append(f"{aid}: reviewed_by is empty (write 'pending' until a person has reviewed it)")
    if d["reviewed_by"] != "pending":
        out.append(f"{aid}: a candidate is reviewed_by 'pending'")
    if d["status"] != "DRAFT":
        out.append(f"{aid}: a candidate is DRAFT (status {d['status']!r})")
    if d["review_date"] != "-":
        out.append(f"{aid}: a candidate has review_date '-'")
    # the lifecycle rule of the atoms checker, run on the row as it is (a DRAFT passes; flags are checked below)
    probe = dict(d, flag="-")
    out += atoms.lifecycle(aid, probe, today)
    if d["flag"] not in FLAGS:
        out.append(f"{aid}: flag {d['flag']!r} is not one of {' / '.join(FLAGS)}")
    # Marhala 5 content rules
    if len(sentences(d["definition"])) > 2:
        out.append(f"{aid}: the definition has {len(sentences(d['definition']))} sentences (two at most)")
    if len(d["definition"]) > 340:
        out.append(f"{aid}: the definition is {len(d['definition'])} characters (340 at most)")
    whole = " ".join(d[c] for c in ("concept", "title", "definition", "example", "exception"))
    if NAMES.search(whole):
        out.append(f"{aid}: names the app or the assistant")
    if DOSE_WORDS.search(whole):
        out.append(f"{aid}: reads like a dose of a pesticide or a medicine")
    if d["module"] == "6":
        if d["flag"] != "TAX":
            out.append(f"{aid}: a module 6 card is flagged TAX")
        if RATE_WORDS.search(whole):
            out.append(f"{aid}: a tax rate in a module 6 card (words only, never a rate)")
        if "verify" not in d["exception"].lower():
            out.append(f"{aid}: a module 6 exception says to verify with the FBR")
    elif d["flag"] == "TAX" and "tax" not in whole.lower():
        out.append(f"{aid}: flagged TAX but has no tax word")
    if d["module"] == "7" and d["flag"] != "SCHOLAR":
        out.append(f"{aid}: a module 7 (Zakat) card is flagged SCHOLAR")
    if SHARIAH_WORDS.search(whole) and d["flag"] != "SCHOLAR":
        out.append(f"{aid}: touches riba, Zakat or a ruling but is not flagged SCHOLAR")
    if d["flag"] == "SCHOLAR" and not re.search(r"scholar", d["exception"] + d["definition"], re.I):
        out.append(f"{aid}: flagged SCHOLAR but no line sends the question to a scholar")
    if d["module"] != "6" and not re.search(r"\d", d["example"]):
        out.append(f"{aid}: the example has no figure")
    return out


def run(path=CANDIDATES):
    problems = []
    with open(path, encoding="utf-8", newline="") as f:
        lines = [l for l in f.read().splitlines() if l.strip()]
    head = lines[0].split("\t")
    data = [l.split("\t") for l in lines[1:]]
    if head != atoms.COLUMNS:
        return ["candidates: the header is not the atoms.tsv header"], 0, {}
    with open(atoms.FORMULAS, encoding="utf-8", newline="") as f:
        formula_ids = {r[0] for r in csv.reader(f, delimiter="\t")}
    _, existing = atoms.rows()
    taken = {r[0] for r in existing}
    seen = set()
    today = datetime.date.today()
    per_module = {}
    for r in data:
        if len(r) != len(atoms.COLUMNS):
            problems.append(f"candidates: {len(r)} columns in a row starting {r[0]!r}")
            continue
        d = dict(zip(atoms.COLUMNS, r))
        problems += check_row(d, formula_ids, taken | seen, today)
        seen.add(d["id"])
        per_module[d["module"]] = per_module.get(d["module"], 0) + 1
    # ids are contiguous per module, counting on from the existing cards
    for m in sorted(per_module):
        ids = sorted(int(r[0][1:]) for r in data if r[1] == m)
        existing_top = max([int(x[0][1:]) for x in existing if x[1] == m] or [int(m) * 100])
        want = list(range(existing_top + 1, existing_top + 1 + len(ids)))
        if ids != want:
            problems.append(f"module {m}: ids {ids[:3]}... are not the next free ones {want[:3]}...")
    return problems, len(data), per_module


def self_test():
    """Plant each fault in a copy of a good row and prove it is caught with its own words."""
    with open(CANDIDATES, encoding="utf-8", newline="") as f:
        lines = [l for l in f.read().splitlines() if l.strip()]
    rows_ = [dict(zip(atoms.COLUMNS, l.split("\t"))) for l in lines[1:]]
    good = next(r for r in rows_ if r["id"] == "K207")
    tax = next(r for r in rows_ if r["module"] == "6")
    zak = next(r for r in rows_ if r["module"] == "7")
    with open(atoms.FORMULAS, encoding="utf-8", newline="") as f:
        fids = {r[0] for r in csv.reader(f, delimiter="\t")}
    today = datetime.date.today()
    cases = [
        ("an id already in atoms.tsv", good, {"id": "K101", "module": "1"}, "already an id"),
        ("module not the id's hundreds", good, {"module": "3"}, "not the id's hundreds"),
        ("a formula not in the book", good, {"formula_id": "F999"}, "not in docs/formula-book.tsv"),
        ("an http source", good, {"source_url": "http://example.org/x"}, "is not https"),
        ("an OpenStax source", good, {"source_url": "https://openstax.org/books/x"}, "may not be cited"),
        ("every source tier 5", good, {"source_tier": "5"}, "every source is tier 5"),
        ("an AI as source", good, {"source": "ChatGPT summary"}, "an AI named in source"),
        ("a date read in the future", good, {"date_read": "2999-01-01"}, "is after today"),
        ("status ACTIVE on a candidate", good, {"status": "ACTIVE"}, "is DRAFT"),
        ("a definition of three sentences", good, {"definition": "One is here. Two is here. Three is here."}, "sentences"),
        ("a dose of a medicine", good, {"example": "Give 5 ml per acre of it, 100 sold."}, "dose"),
        ("the assistant named", good, {"example": "Ask Hudhud about 100 bags."}, "names the app"),
        ("an example with no figure", good, {"example": "No numbers here at all."}, "no figure"),
        ("a Zakat word without SCHOLAR", good, {"definition": "Zakat is due on this. It is so."}, "not flagged SCHOLAR"),
        ("a tax rate in module 6", tax, {"example": "A bill carries 17 percent tax."}, "tax rate"),
        ("a tax card not flagged TAX", tax, {"flag": "-"}, "flagged TAX"),
        ("a Zakat card not flagged SCHOLAR", zak, {"flag": "-"}, "flagged SCHOLAR"),
        ("a flag nobody knows", good, {"flag": "mufti"}, "is not one of"),
    ]
    bad = 0
    for what, base, change, words in cases:
        found = check_row(dict(base, **change), fids, {"K101"} if "K101" in change.values() else set(), today)
        ok = any(words in p for p in found)
        bad += 0 if ok else 1
        print(("ok   " if ok else "FAIL ") + what + ("" if ok else f" -> {found}"))
    clean = check_row(good, fids, set(), today)
    if clean:
        bad += 1
        print("FAIL the good row raises problems:", clean)
    print(f"{len(cases)} planted cases, {bad} not caught")
    return 1 if bad else 0


def main():
    if "--self-test" in sys.argv[1:]:
        return self_test()
    path = Path(sys.argv[-1]) if len(sys.argv) > 1 and not sys.argv[-1].startswith("--") else CANDIDATES
    problems, n, per_module = run(path)
    for p in problems:
        print("FAIL", p)
    print(f"{n} candidate cards checked, {len(problems)} problems; per module " + ", ".join(f"{m}:{c}" for m, c in sorted(per_module.items())))
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
