#!/usr/bin/env python3
"""Which test catches this kind of mistake? (the owner, 23 Dec 2026: "keep a record of the tests, so that the same kind of mistake is found at once").

The record is docs/bug-classes.tsv, one row per kind of mistake with the test that holds it. This reads it two ways:
  python3 scripts/bug_finder.py --find "sum shown twice after sync"   the nearest known kinds, their causes and their tests
  python3 scripts/bug_finder.py --map                                 writes docs/test-map.md: each family of mistakes, its sign, its tests
  python3 scripts/bug_finder.py --check                               fails when the map is older than the register
"""
import argparse, collections, math, pathlib, re, sys
ROOT = pathlib.Path(__file__).resolve().parent.parent
TSV, MAP = ROOT / "docs/bug-classes.tsv", ROOT / "docs/test-map.md"
# family: (what one sees, words that mark it). The first that fits takes the row; the order is from the narrowest to the widest.
FAMILIES = [
    ("Same rows twice, or lost, between two devices", "sync|two devices|merge|relay|both books|uid"),
    ("Backup and restore", "backup|restore|snapshot|recycle bin|purge"),
    ("Wrong person or wrong product", "wrong person|same name|namesake|customer named|opens? .*(account|ledger|khata)|taken for a (customer|person|product|name)"),
    ("Wrong side: to give read as to get", "wrong side|to give|to get|gave|got |i owe|lena|dena"),
    ("Wrong days: today, month, time zone", "yesterday|time zone|midnight|month|last week|date|days"),
    ("Amount read or written wrongly", "amount|digits|decimal|lakh|hazar|rounding|figure"),
    ("Profit, cost, stock value", "profit|cost|margin|stock"),
    ("Cheque, plan, bill, promise", "cheque|instal|plan |bill|promise"),
    ("Somebody sees what he may not", "cashier|role|pin|helper|permission|lock|viewer"),
    ("Private data leaves or is written down", "privacy|log |phone number|token|secret|upload"),
    ("App hangs or is slow", "main thread|anr|slow|freez|hang|memory"),
    ("Crash", "crash|exception|null|overflow"),
    ("Text cut, overlapping, too small", "cut|overlap|clip|too small|large letters|150%|two lines|contrast|sank"),
    ("Right-to-left, scripts, plurals, translations", "rtl|right-to-left|urdu|hindi|arabic|plural|translat|language|locale"),
    ("Print, PDF, cards, posters", "pdf|print|invoice|poster|card|label"),
    ("The app says something untrue", "said|told|claims|untrue|says"),
    ("A page answers instead of the figure, or the reverse", "help page|page|how-to|refus|small talk|greeting"),
    ("Build, checks and release", "ci|gradle|workflow|build|gate|test "),
]

def rows():
    out = []
    for line in TSV.read_text(encoding="utf-8").split("\n")[1:]:
        c = line.split("\t")
        if len(c) >= 6 and c[0].startswith("BC-"):
            out.append(c)
    return out

def family(c):
    text = (c[2] + " " + c[3]).lower()
    if c[1] in ("sync", "backup"): return FAMILIES[0 if c[1] == "sync" else 1][0]
    if c[1] in ("build", "release"): return FAMILIES[-1][0]
    for name, marks in FAMILIES:
        if re.search(marks, text): return name
    return "Other"

def tests(c):
    return [re.sub(r"^.*/", "", t.split("::")[-1]) for t in c[5].split(" ; ") if t.strip() not in ("", "NONE", "-")]

def the_map(rs):
    fam = collections.defaultdict(list)
    for c in rs: fam[family(c)].append(c)
    out = ["# Which test catches which kind of mistake", "",
           "Made by `python3 scripts/bug_finder.py --map` from `docs/bug-classes.tsv`; do not edit by hand.",
           "For a new fault: `python3 scripts/bug_finder.py --find \"what was seen\"` names the nearest known kinds and their tests. Run those first.", "",
           f"{len(rs)} kinds of mistake, {len({t for c in rs for t in tests(c)})} tests and checks.", ""]
    for name in [f[0] for f in FAMILIES] + ["Other"]:
        cs = fam.get(name)
        if not cs: continue
        n = collections.Counter(t for c in cs for t in tests(c))
        out += [f"## {name}", "", f"{len(cs)} kinds, {sum('OPEN FAULT' in c[2][:14] for c in cs)} open. Run first:", ""]
        out += [f"- `{t}` ({k})" for t, k in sorted(n.items(), key=lambda x: (-x[1], x[0]))[:12]] + [""]
    return "\n".join(out)

def find(rs, text, top=8):
    words = lambda s: set(re.findall(r"\w{3,}", s.lower()))
    df = collections.Counter(w for c in rs for w in words(c[2] + " " + c[3]))
    want = words(text)
    score = lambda c: sum(math.log(len(rs) / df[w]) for w in want & words(c[2] + " " + c[3]))
    return [c for c in sorted(rs, key=lambda c: -score(c))[:top] if score(c) > 0]

def main():
    a = argparse.ArgumentParser(); a.add_argument("--find"); a.add_argument("--map", action="store_true"); a.add_argument("--check", action="store_true")
    a = a.parse_args(); rs = rows()
    if a.find:
        for c in find(rs, a.find): print(f"{c[0]} [{c[1]}] {c[2][:200]}\n    cause: {c[3][:200]}\n    tests: {', '.join(tests(c)) or 'none'}")
        return 0
    text = the_map(rs)
    if a.check:
        if not MAP.is_file() or MAP.read_text(encoding="utf-8") != text:
            print("docs/test-map.md is older than the register: run python3 scripts/bug_finder.py --map"); return 1
        print(f"test map OK: {len(rs)} kinds"); return 0
    MAP.write_text(text, encoding="utf-8"); print(f"wrote {MAP.relative_to(ROOT)}: {len(rs)} kinds"); return 0

if __name__ == "__main__": sys.exit(main())
