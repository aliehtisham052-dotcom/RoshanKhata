#!/usr/bin/env python3
"""Turns a plain list of spoken sentences into exam case rows (docs/v2-exam-spec.md), for the owner's laptop.

    python3 -I make_exam_from_lines.py LINES.txt --writer OWNER --input VOICE --out exam_owner.tsv [--names NAMES.txt] [--ask]
    python3 -I make_exam_from_lines.py LINES.txt --writer AI --input TYPED --out exam_ai.tsv

LINES.txt: one sentence per line, written `F23 | sentence`. The code is a card code of docs/v2-exam-families.tsv (F01 .. F40); a card
that stands for several meanings needs a letter (`F16a | ...`, `F16b | ...`). A line with no letter on such a card is asked about with
--ask (a terminal question on the owner's own screen) or listed by line number. Blank lines and lines starting with # are skipped.

What it fills (nothing is guessed that the sentence does not say):
  expected_meaning, risk, side, act     from the card (docs/v2-exam-families.tsv)
  script                                roman / urdu / deva, counted from the letters of the sentence
  expected_slots                        amount (number_words, only when the sentence says exactly one number), party (a name from the
                                        names list, exactly as written, only when exactly one is found), side for the two entry cards
  writer OWNER -> suite OWNER160, no split.   writer AI -> suite AIGEN, split DEV (a development signal, never part of GO/NO-GO).

It prints counts and line numbers only, never a sentence, so its output is safe to photograph. Standard library only.
Exit 0 = file written; 1 = lines need attention (the file is still written for the lines that were fine); 2 = usage or file problem.
"""
import argparse
import re
import sys
from collections import Counter
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import number_words

ROOT = HERE.parents[2]
FAMILIES = ROOT / "docs" / "v2-exam-families.tsv"
COLUMNS = ["id", "text", "script", "expected_meaning", "expected_slots", "expected_action", "candidates", "risk", "writer", "family",
           "construction", "suite", "pair_id", "native_status", "split", "act", "input"]
DEFAULT_NAMES = ["Kamran", "Hina", "Sana", "Bilal", "Rubina", "Adeel", "Nimra", "Ali", "Ahmed", "Usman", "Zainab", "Fatima", "Imran",
                 "Saima", "Asad", "Farhan", "Maryam", "Tariq", "Naveed", "Shazia", "Sadia", "Rafiq", "Nazia", "Sidra",
                 # the same names as people write them in Urdu and in Devanagari
                 "کامران", "حنا", "بلال", "سدرہ", "رفیق", "نازیہ", "عدیل", "ثنا", "रफीक", "बिलाल", "हिना", "सादिया", "सदिया",
                 "कामरान", "अदील", "नाज़िया", "रुबीना"]


def read_families(path=FAMILIES):
    """code -> dict(meaning, risk, side, act, note); a card with letters also gets the bare code -> list of its letters."""
    fam, letters = {}, {}
    for raw in Path(path).read_text(encoding="utf-8").splitlines():
        if not raw.strip() or raw.startswith("#"):
            continue
        p = raw.split("\t")
        if p[0] == "code":
            continue
        fam[p[0]] = {"meaning": p[1], "risk": p[2], "side": p[3], "act": p[4], "note": p[5] if len(p) > 5 else ""}
        m = re.fullmatch(r"(F\d\d)([a-z])", p[0])
        if m:
            letters.setdefault(m.group(1), []).append(m.group(2))
    return fam, letters


def script_of(text):
    c = Counter()
    for ch in text:
        o = ord(ch)
        if 0x0600 <= o <= 0x06FF or 0x0750 <= o <= 0x077F or 0xFB50 <= o <= 0xFDFF or 0xFE70 <= o <= 0xFEFF:
            c["urdu"] += 1
        elif 0x0900 <= o <= 0x097F:
            c["deva"] += 1
        elif ch.isalpha():
            c["roman"] += 1
    return c.most_common(1)[0][0] if c else "roman"


def split_line(raw):
    """('F23', 'a' or '', 'sentence') or None for a skipped line; raises ValueError for a malformed one."""
    s = raw.strip().lstrip("\ufeff")
    if not s or s.startswith("#"):
        return None
    if "|" not in s:
        raise ValueError("no '|' between the card code and the sentence")
    code, text = [x.strip() for x in s.split("|", 1)]
    m = re.fullmatch(r"(F\d\d)([a-z]?)", code, re.IGNORECASE)
    if not m or not text:
        raise ValueError("card code must look like F23 or F16a, and the sentence must not be empty")
    return m.group(1).upper(), m.group(2).lower(), text


def slots_for(text, fam, names):
    out = []
    nums = [v for v in number_words.numbers_in_text(text) if v.denominator == 1]
    digits = re.findall(r"(?<![\w.,])\d[\d,]*(?![\w])", text)
    if len(digits) == 1:
        # written with digits: the one digit number is the amount ("laga do" must not read as the number two)
        out.append(f"amount:{int(digits[0].replace(',', ''))}")
    elif not digits:
        allv = [int(v) for v in number_words.numbers_in_text(text) if v.denominator == 1]
        if len(allv) == 2 and 2 in allv and max(allv) >= 10:
            # "paanch sau rupay ... laga do": the lone "do" is the verb (give/put), not a second number
            allv.remove(2)
        if len(allv) == 1:
            out.append(f"amount:{allv[0]}")
    found = []
    for n in names:
        m = re.search(r"(?<![\w])" + re.escape(n) + r"(?![\w])", text, re.IGNORECASE)
        if m:
            found.append(m.group(0))
    if len(set(x.lower() for x in found)) == 1:
        out.insert(0, f"party:{found[0]}")
    if fam["side"] in ("OUT", "IN"):
        out.append(f"side:{fam['side']}")
    return ";".join(out) if out else "-"


def convert(lines, writer, how, families, letters, names, ask=None):
    """Returns (rows, problems, stats). problems = [(line_number, reason)]; ask(line_no, code, options) -> a letter, or None."""
    rows, problems, seen = [], [], set()
    stats = Counter()
    owner = writer == "OWNER"
    prefix = "OW" if owner else "AI"
    for n, raw in enumerate(lines, 1):
        try:
            got = split_line(raw)
        except ValueError as e:
            problems.append((n, str(e)))
            continue
        if got is None:
            continue
        code, letter, text = got
        if code not in {c[:3] for c in families}:
            problems.append((n, f"card {code} does not exist (F01 .. F40)"))
            continue
        needs = letters.get(code)
        if needs and not letter:
            letter = ask(n, code, needs) if ask else None
            if not letter:
                problems.append((n, f"card {code} stands for several meanings: write {code}{needs[0]} .. {code}{needs[-1]}"))
                continue
        key = code + letter
        if key not in families:
            problems.append((n, f"{key} is not a card code of docs/v2-exam-families.tsv"))
            continue
        if text in seen:
            stats["duplicate_dropped"] += 1
            continue
        seen.add(text)
        fam = families[key]
        script = script_of(text)
        slots = slots_for(text, fam, names)
        if code in ("F23", "F24", "F25", "F26", "F28", "F29", "F30") and "party:" not in slots:
            stats["no_party_slot"] += 1
        if code in ("F29", "F30") and "amount:" not in slots:
            stats["no_amount_slot"] += 1
        stats[script] += 1
        rows.append({
            "id": f"{prefix}-{len(rows) + 1:03d}", "text": text, "script": script, "expected_meaning": fam["meaning"],
            "expected_slots": slots, "expected_action": "ANSWER", "candidates": "-", "risk": fam["risk"],
            "writer": "OWNER" if owner else "AI", "family": code, "construction": "-",
            "suite": "OWNER160" if owner else "AIGEN", "pair_id": "-",
            "native_status": "PENDING" if script in ("urdu", "deva") else "-", "split": "" if owner else "DEV",
            "act": fam["act"], "input": how})
    return rows, problems, stats


def write_tsv(rows, path):
    lines = ["\t".join(COLUMNS)] + ["\t".join(r[c] for c in COLUMNS) for r in rows]
    Path(path).write_text("\n".join(lines) + "\n", encoding="utf-8")


def main(argv):
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("lines")
    ap.add_argument("--writer", choices=["OWNER", "AI"], required=True)
    ap.add_argument("--input", choices=["TYPED", "VOICE"], required=True, dest="how")
    ap.add_argument("--out", required=True)
    ap.add_argument("--names", help="a text file with one invented name per line, added to the built-in list")
    ap.add_argument("--ask", action="store_true", help="ask on the terminal which meaning a letter-less line has")
    a = ap.parse_args(argv)
    try:
        lines = Path(a.lines).read_text(encoding="utf-8").splitlines()
        families, letters = read_families()
        names = list(DEFAULT_NAMES)
        if a.names:
            names += [x.strip() for x in Path(a.names).read_text(encoding="utf-8").splitlines() if x.strip()]
    except (OSError, UnicodeDecodeError) as e:
        print(f"make_exam_from_lines: {e}", file=sys.stderr)
        return 2
    texts = {}
    for n, raw in enumerate(lines, 1):
        try:
            g = split_line(raw)
        except ValueError:
            g = None
        if g:
            texts[n] = g[2]

    def ask(n, code, options):
        print(f"line {n} (card {code}): which meaning? one of " + ", ".join(f"{code}{o}={families[code + o]['note']}" for o in options))
        print(f"  sentence: {texts.get(n, '')}")
        ans = input("  letter: ").strip().lower()
        return ans if ans in options else None

    rows, problems, stats = convert(lines, a.writer, a.how, families, letters, names, ask if a.ask else None)
    write_tsv(rows, a.out)
    print(f"{len(rows)} cases written; scripts {dict((k, stats[k]) for k in ('roman', 'urdu', 'deva') if stats[k])}; "
          f"no party slot {stats['no_party_slot']}, no amount slot {stats['no_amount_slot']}, duplicates dropped {stats['duplicate_dropped']}")
    for n, why in problems:
        print(f"line {n}: {why}")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
