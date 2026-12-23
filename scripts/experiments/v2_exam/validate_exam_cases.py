#!/usr/bin/env python3
"""Checks an exam case file against docs/v2-exam-spec.md (master plan v2, track B). Counts and rule breaks only: it prints
no sentence, so it is safe to run on the sealed file on the owner's laptop (nothing leaves the machine).

    python3 -I validate_exam_cases.py CASES.tsv [--quota] [--quota-2b]
        --quota     also demands the full 380 / 160 / 100 / 40 / 40 / 40
        --quota-2b  also demands section 2b: at least 40 FRAG40 cases and 20 cases of each act
Exit 0 = the file follows the spec; 1 = problems (listed by id and rule); 2 = unreadable.
"""
import sys
from collections import Counter, defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
sys.path.insert(0, str(Path(__file__).resolve().parent))   # run with python -I: this folder is added on purpose
import number_words
LABEL_MAP = ROOT / "docs" / "hudhud-label-map.tsv"
COLUMNS = ["id", "text", "script", "expected_meaning", "expected_slots", "expected_action", "candidates", "risk", "writer", "family",
           "construction", "suite", "pair_id", "native_status", "split"]
SCRIPTS = {"roman", "urdu", "deva", "english"}
ACTIONS = {"ANSWER", "CLARIFY", "UNSUPPORTED", "SUGGEST"}
RISKS = {"HIGH", "MEDIUM", "LOW"}
SUITES = {"OWNER160": 160, "PARAPHRASE100": 100, "DIRECTION40": 40, "AMBIG40": 40, "OOS40": 40}
OPTIONAL_SUITES = {"AIGEN"}   # sentences an AI wrote (make_exam_from_lines.py --writer AI): a development signal, never part of the 380 or of GO/NO-GO
# Section 2b (23 Dec 2026): beside the 380, never counted in them and no GO condition until the owner says so.
EXTRA_SUITES = {"FRAG40", "ACT"}
FRAG_MIN, ACT_MIN = 40, 20
# act and input: a file from before section 2b has neither; FRAG40 and ACT rows need their act
ACTS = {"ASK_FIGURE", "ASK_YESNO", "ASK_HOWTO", "ASK_CAN", "ASK_ADVICE", "REQUEST_ACTION", "SUGGEST_OR_TELL", "CORRECT", "COMPARE", "SOCIAL"}
INPUTS = {"TYPED", "VOICE"}
SLOT_ROLES = {"party", "item", "amount", "date", "side"}
SIDES = {"OUT", "IN", "NONE"}
SPLITS = {"DEV", "SEALED"}
MIN_SEALED_ONLY_WRITER_SHARE = 0.40


def labels():
    out = set()
    for raw in LABEL_MAP.read_text(encoding="utf-8").splitlines():
        if raw.strip() and not raw.startswith("#"):
            out.add(raw.split("\t")[0])
    out.discard("label")
    return out


def parse_slots(s):
    if s in ("", "-"):
        return []
    return [tuple(x.split(":", 1)) if ":" in x else (x, "") for x in s.split(";")]


def check(rows, quota=False, quota_2b=False):
    problems = []
    known = labels()
    ids = Counter(r["id"] for r in rows)
    for i, n in ids.items():
        if n > 1:
            problems.append((i, "id used twice"))
    for r in rows:
        i = r["id"]
        if not r["text"].strip():
            problems.append((i, "empty text"))
        if r["script"] not in SCRIPTS:
            problems.append((i, f"script {r['script']!r} not in {sorted(SCRIPTS)}"))
        if r["expected_action"] not in ACTIONS:
            problems.append((i, "expected_action must be ANSWER, CLARIFY, UNSUPPORTED or SUGGEST"))
        if r["risk"] not in RISKS:
            problems.append((i, "risk must be HIGH, MEDIUM or LOW"))
        if r["suite"] not in SUITES and r["suite"] not in OPTIONAL_SUITES and r["suite"] not in EXTRA_SUITES:
            problems.append((i, "suite unknown"))
        if r["split"] not in SPLITS and r["suite"] != "OWNER160":
            problems.append((i, "split must be DEV or SEALED"))
        m = r["expected_meaning"]
        if m != "-" and m not in known:
            problems.append((i, f"expected_meaning {m!r} is not in docs/hudhud-label-map.tsv"))
        if r["expected_action"] == "UNSUPPORTED" and m != "-":
            problems.append((i, "UNSUPPORTED needs expected_meaning '-'"))
        if r["expected_action"] == "ANSWER" and m == "-" and r["suite"] not in ("DIRECTION40",):
            problems.append((i, "ANSWER needs an existing meaning (a case with none is CLARIFY or UNSUPPORTED)"))
        cands = [c for c in r["candidates"].split("|") if c and c != "-"]
        if r["expected_action"] == "CLARIFY":
            if not 2 <= len(cands) <= 3:
                problems.append((i, "CLARIFY needs 2 or 3 candidates (the taps)"))
            for c in cands:
                if c not in known:
                    problems.append((i, f"candidate {c!r} is not a known meaning"))
        # A fragment: the app offers 2 or 3 questions, the intended one first (section 2b, 3).
        if (r["expected_action"] == "SUGGEST") != (r["suite"] == "FRAG40"):
            problems.append((i, "SUGGEST is what every FRAG40 case expects, and no other suite"))
        if r["expected_action"] == "SUGGEST":
            if not 2 <= len(cands) <= 3:
                problems.append((i, "SUGGEST needs 2 or 3 candidates (the taps)"))
            if m == "-" or cands[:1] != [m]:
                problems.append((i, "SUGGEST needs the intended meaning, first among its candidates"))
            for c in cands:
                if c not in known:
                    problems.append((i, f"candidate {c!r} is not a known meaning"))
        act, how = (r.get("act") or "").strip(), (r.get("input") or "").strip()
        if act not in ACTS and (act not in ("", "-") or r["suite"] in EXTRA_SUITES):
            problems.append((i, "act must be one of the ten acts of section 2b (FRAG40 and ACT rows need one)"))
        if how not in INPUTS and how not in ("", "-"):
            problems.append((i, "input must be TYPED or VOICE"))
        for role, val in parse_slots(r["expected_slots"]):
            if role not in SLOT_ROLES:
                problems.append((i, f"slot role {role!r} unknown"))
            elif role == "side":
                if val not in SIDES:
                    problems.append((i, "side must be OUT, IN or NONE"))
            elif val not in r["text"] and not (role in ("amount", "date") and number_words.same_value_in_text(val, r["text"])):
                problems.append((i, f"slot {role} is not a mention (a name or item exactly as in the text; an amount or date by its value)"))
        if r["suite"] == "AIGEN" and (r["writer"] != "AI" or r["split"] != "DEV"):
            problems.append((i, "AIGEN rows are written by AI and are DEV only"))
        if r["suite"] == "OWNER160" and r["writer"] != "OWNER":
            problems.append((i, "OWNER160 rows are written by OWNER (and stay on his laptop)"))
        if r["suite"] in ("PARAPHRASE100", "DIRECTION40", "AMBIG40", "OOS40", "FRAG40", "ACT") and r["writer"] == "OWNER":
            problems.append((i, "this suite is written by people other than the owner"))
    # direction contrasts: pairs of two, one writer, the same words but the opposite side
    pairs = defaultdict(list)
    for r in rows:
        if r["suite"] == "DIRECTION40":
            pairs[r["pair_id"]].append(r)
    for pid, rr in pairs.items():
        if not pid or len(rr) != 2:
            problems.append((pid or "-", "a DIRECTION40 pair has exactly two rows and a pair_id"))
            continue
        sides = [dict(parse_slots(x["expected_slots"])).get("side") for x in rr]
        if sides[0] == sides[1] or None in sides:
            problems.append((pid, "the two rows of a pair must carry opposite side slots"))
        if len({x["writer"] for x in rr}) != 1 or len({x["split"] for x in rr}) != 1:
            problems.append((pid, "a pair has one writer and one split"))
    # voice n-best pairs (section 2b, 4): one utterance, the recogniser's first and second guess
    nbest = defaultdict(list)
    for r in rows:
        if r["pair_id"].startswith("NB"):
            nbest[r["pair_id"]].append(r)
    for pid, rr in nbest.items():
        if len(rr) != 2 or any((x.get("input") or "") != "VOICE" for x in rr):
            problems.append((pid, "a voice n-best pair has exactly two rows, both input VOICE"))
    # the split: by family, by writer, by construction
    fam = defaultdict(set)
    for r in rows:
        if r["suite"] != "OWNER160":
            fam[r["family"]].add(r["split"])
    for f, s in fam.items():
        if len(s) > 1:
            problems.append((f, "a family is in both DEV and SEALED"))
    dev_w = {r["writer"] for r in rows if r["split"] == "DEV"}
    sealed = [r for r in rows if r["split"] == "SEALED"]
    if sealed:
        only = sum(1 for r in sealed if r["writer"] not in dev_w) / len(sealed)
        if only < MIN_SEALED_ONLY_WRITER_SHARE:
            problems.append(("SEALED", f"only {100 * only:.0f}% of sealed cases are from writers with no dev case (needs {100 * MIN_SEALED_ONLY_WRITER_SHARE:.0f}%)"))
        dev_c = {r["construction"] for r in rows if r["split"] == "DEV"}
        if len({r["construction"] for r in sealed} - dev_c) < 3:
            problems.append(("SEALED", "fewer than 3 constructions appear only in the sealed part"))
    if quota:
        got = Counter(r["suite"] for r in rows)
        for s, n in SUITES.items():
            if got[s] != n:
                problems.append((s, f"{got[s]} cases, the spec says {n}"))
    if quota_2b:
        frags = sum(1 for r in rows if r["suite"] == "FRAG40")
        if frags < FRAG_MIN:
            problems.append(("FRAG40", f"{frags} cases, section 2b says at least {FRAG_MIN}"))
        acts = Counter((r.get("act") or "").strip() for r in rows)
        for a in sorted(ACTS):
            if acts[a] < ACT_MIN:
                problems.append((a, f"{acts[a]} cases, section 2b says at least {ACT_MIN} of each act"))
        bare = sum(1 for r in rows if (r.get("act") or "").strip() not in ACTS)
        if bare:
            problems.append(("ACT", f"{bare} cases carry no act (every case needs one)"))
    return problems


def read(path):
    lines = [l.split("\t") for l in Path(path).read_text(encoding="utf-8").splitlines() if l.strip() and not l.startswith("#")]
    head = lines[0]
    missing = [c for c in COLUMNS if c not in head]
    if missing:
        raise ValueError(f"missing columns {missing}")
    return [dict(zip(head, l + [""] * (len(head) - len(l)))) for l in lines[1:]]


def main(argv):
    if not argv:
        print(__doc__)
        return 2
    try:
        rows = read(argv[0])
    except (OSError, ValueError, UnicodeDecodeError) as e:
        print(f"validate_exam_cases: {e}", file=sys.stderr)
        return 2
    problems = check(rows, "--quota" in argv, "--quota-2b" in argv)
    for who, what in problems:
        print(f"{who}\t{what}")
    print(f"{len(rows)} cases, {len(problems)} problems; suites {dict(Counter(r['suite'] for r in rows))}", file=sys.stderr)
    acts = Counter((r.get("act") or "").strip() for r in rows)
    if any(a in ACTS for a in acts):
        print("acts " + ", ".join(f"{a} {acts[a]}" for a in sorted(ACTS)), file=sys.stderr)
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
