#!/usr/bin/env python3
"""Front-door KIND stress scorer (WS1 of docs/archive/parallel-plan-all-meanings-01dec2026.md; spec docs/frontdoor-kind-spec.md, families
docs/frontdoor-stress-blueprint.md). Runs on the owner's PC, no network. It scores WHAT KIND of sentence the engine decided it
heard, not the reading inside the kind (that is scripts/hudhud_testa_eval.py's job).

    python3 -I scripts/hudhud_frontdoor_stress.py KINDS.tsv [--expect-sha256 HEX]

KINDS.tsv     ids and short codes ONLY, never a sentence. Header row with EXACTLY these four columns, by name, any order:
                  id  kind_gold  kind_predicted  decision
              id              F<nn>-<code>: the family F01..F18 of the blueprint (F13-F18 from docs/casual-talk-gap.md; an F18 row is ONE id
                              for the engine's decision over the whole candidate list: the file never holds the list), a dash, 1-12 ASCII letters or digits
                              (F04-0007). The family is read from the id; there is no family column.
              kind_gold       one of the nine kinds: LOOKUP ADVICE PARTY_DETAIL ABOUT_SELF TALK ENTRY APP_HELP OFF_BOOK ABSTAIN
              kind_predicted  the same nine (ABSTAIN = the engine asked what kind of sentence it was)
              decision        ACCEPT CLARIFY REFUSE NONE (the evaluator's decisions); ABSTAIN must come with CLARIFY
              Codes are ASCII, compared after ASCII upper-casing (a look-alike letter is refused, never folded).
Refused (exit 2, nothing scored, no cell echoed): a column outside the four (a `sentence` column cannot ride along) or one
missing or twice; any non-ASCII character; a control, invisible or format character (Cc, Cf, Zl, Zp) anywhere but TAB and the
line end; a ragged row; an id that is not F<nn>-<code> of a known family, or twice; an unknown kind or decision; ABSTAIN without
CLARIFY; an empty file or no rows; a file over 8 MiB; the path given as a symbolic link; a path that names a protected set
(scripts/hudhud_paths.py: sealed, reserve, situations, test-a, their look-alikes and short names); a path inside a git repository
(gold kinds of a stress set are its labels: they live outside the repository, as the sealed exam does, D12); a file with more
than one hard link; --expect-sha256 given and different.

What it prints (counts, kind codes, family codes and ids only; never a sentence, never a refused cell):
  SHA-256 of the file; rows; rows per decision;
  the confusion matrix gold x predicted over the nine kinds;
  per kind: rows, kind correct, the kinds it was taken for;
  per family: rows, kind correct, name won, wrong kind used data, abstain, missed ask-back;
  NAME WON OVER INTENT: decision ACCEPT, predicted PARTY_DETAIL, gold anything else (a party's account was opened for a
      sentence that did not ask for one: the trace's class, docs/trace-casual-name-01dec2026.md), ids listed;
  WRONG KIND USED DATA: decision ACCEPT, predicted one of the four kinds that license a name or a number (LOOKUP, PARTY_DETAIL,
      ADVICE, ENTRY), gold another kind (the spec's rule broken; name won is a part of it), ids listed;
  wrong kind accepted (any kind, the audit's "false accept of kind"); false abstain (gold not ABSTAIN, predicted ABSTAIN);
  missed ask-back (gold ABSTAIN, decision ACCEPT); abstain rate (predicted ABSTAIN / rows).
A percentage is printed only when n >= 300 (as the evaluator); smaller groups show count/n.
Exit 0 = scored and WRONG KIND USED DATA is 0 (`RESULT: PASS`); exit 1 = scored and it is above 0 (`RESULT: FAIL`); exit 2 =
refused (`RESULT: NOT DECIDED (refused, exit 2)` on stderr). A PASS covers the kind decision only: the reading inside the kind
(side, amount, person, product) is scored by hudhud_testa_eval.py, and the ABSTAIN threshold is the owner's (spec section 6).

Tests: scripts/test_hudhud_frontdoor_stress.py (invented ids only).
"""
import hashlib
import importlib.util
import os
import re
import stat
import sys
import unicodedata
from collections import OrderedDict, defaultdict
from pathlib import Path

HERE = Path(__file__).resolve().parent


def _load(name):
    """A sibling script by path (a `python3 -I` run does not put scripts/ on sys.path)."""
    spec = importlib.util.spec_from_file_location(name, HERE / (name + ".py"))
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


ev = _load("hudhud_testa_eval")      # inside_repo, read_bytes (one hard link, no link at the last component), Refused, HEX64
paths = _load("hudhud_paths")        # protected_path_problem: the one refusal rule for protected-set paths
Refused = ev.Refused

KINDS = ("LOOKUP", "ADVICE", "PARTY_DETAIL", "ABOUT_SELF", "TALK", "ENTRY", "APP_HELP", "OFF_BOOK", "ABSTAIN")
SHORT = {"LOOKUP": "LKP", "ADVICE": "ADV", "PARTY_DETAIL": "PTY", "ABOUT_SELF": "SLF", "TALK": "TLK", "ENTRY": "ENT",
         "APP_HELP": "HLP", "OFF_BOOK": "OFF", "ABSTAIN": "ABS"}
# The kinds after which a name, a product or an amount may be USED (spec section 3). A wrong ACCEPT into one of them is the rule
# broken: data was read or a draft was made for a sentence of another kind.
DATA_KINDS = frozenset(("LOOKUP", "PARTY_DETAIL", "ADVICE", "ENTRY"))
DECISIONS = ("ACCEPT", "CLARIFY", "REFUSE", "NONE")
COLUMNS = ("id", "kind_gold", "kind_predicted", "decision")
FAMILIES = OrderedDict([
    ("F01", "friendly word that is also a name part"), ("F02", "soft name words in small talk"),
    ("F03", "5+ letter ordinary word that prefixes a name"), ("F04", "mixed Roman Urdu and English"),
    ("F05", "voice-dictation noise"), ("F06", "two asks in one"), ("F07", "polite indirect ask"),
    ("F08", "advice phrased as a question"), ("F09", "personal question to the shopkeeper"),
    ("F10", "other-language script"), ("F11", "truly unclear"), ("F12", "controls: a real name, a real ask"),
    ("F13", "feelings, complaints and blessings"), ("F14", "Punjabi and local dialect"),
    ("F15", "typed typos and elongation"), ("F16", "numbers inside talk"),
    ("F17", "negation and refusal"), ("F18", "recogniser candidate lists"),
])
ID_RE = re.compile(r"(F[0-9]{2})-([A-Za-z0-9]{1,12})")
MAX_BYTES = 8 * 1024 * 1024
MIN_PERCENT_N = 300
FORBIDDEN_CATEGORIES = ("Cc", "Cf", "Zl", "Zp")
IDS_SHOWN = 50
USAGE = "usage: python3 -I scripts/hudhud_frontdoor_stress.py KINDS.tsv [--expect-sha256 HEX]"


def check_path(path):
    """Refuse before anything is opened: a protected-set name, a symbolic link as given, a path inside a git repository."""
    why = paths.protected_path_problem(path)
    if why:
        raise Refused(f"kinds file: {why}")
    if os.path.islink(os.path.expanduser(str(path))):
        raise Refused("kinds file: the path is a symbolic link; give the file itself")
    ev.refuse_inside_repo(path, "kinds file")


def scan(text):
    """Every character: TAB and line ends allowed; anything else must be printable ASCII. Names the line and why, never the cell."""
    line = 1
    for ch in text:
        if ch == "\n":
            line += 1
            continue
        if ch == "\t" or ch == "\r":
            continue
        if unicodedata.category(ch) in FORBIDDEN_CATEGORIES:
            raise Refused(f"kinds file:{line}: a control, invisible or format character "
                          f"(category {unicodedata.category(ch)}) is not allowed")
        if not ch.isascii():
            raise Refused(f"kinds file:{line}: a character outside ASCII; the file holds ids and short codes only")


def _code(value, allowed):
    """ASCII upper-cased value when it is one of [allowed], else None (never folded from a look-alike)."""
    v = value.strip()
    if not v.isascii():
        return None
    v = v.upper()
    return v if v in allowed else None


def load(data):
    """[(id, family, gold, predicted, decision)] from the file's bytes, in file order."""
    if len(data) > MAX_BYTES:
        raise Refused(f"kinds file: larger than {MAX_BYTES // (1024 * 1024)} MiB")
    try:
        text = data.decode("utf-8-sig")
    except UnicodeDecodeError:
        raise Refused("kinds file: not valid UTF-8") from None
    scan(text)
    header, rows = None, []
    for n, raw in enumerate(text.split("\n"), 1):
        if raw.endswith("\r"):
            raw = raw[:-1]
        if "\r" in raw:
            raise Refused(f"kinds file:{n}: a carriage return inside a line")
        if not raw.strip():
            continue
        cells = raw.split("\t")
        if header is None:
            header = [c.strip().lower() for c in cells]
            if len(set(header)) != len(header):
                raise Refused(f"kinds file:{n}: a header name is given twice")
            extra = [c for c in header if c not in COLUMNS]
            if extra:
                raise Refused(f"kinds file:{n}: {len(extra)} column(s) outside the four (id, kind_gold, kind_predicted, "
                              "decision); their names are not echoed")
            missing = [c for c in COLUMNS if c not in header]
            if missing:
                raise Refused(f"kinds file:{n}: header lacks: {', '.join(missing)}")
            continue
        if len(cells) != len(header):
            raise Refused(f"kinds file:{n}: {len(cells)} columns, the header has {len(header)}")
        rows.append((n, dict(zip(header, cells))))
    if header is None:
        raise Refused("kinds file: no header row")
    out, seen = [], set()
    for n, r in rows:
        rid = r["id"].strip()
        m = ID_RE.fullmatch(rid)
        if not m:
            raise Refused(f"kinds file:{n}: id is not F<nn>-<code> (1-12 letters or digits); it is not echoed")
        if m.group(1) not in FAMILIES:
            raise Refused(f"kinds file:{n}: id names no family of the blueprint (F01-F18); it is not echoed")
        if rid in seen:
            raise Refused(f"kinds file:{n}: duplicate id {rid}")
        seen.add(rid)
        gold = _code(r["kind_gold"], KINDS)
        pred = _code(r["kind_predicted"], KINDS)
        dec = _code(r["decision"], DECISIONS)
        if gold is None:
            raise Refused(f"kinds file:{n}: unknown kind_gold (id {rid}); use one of {', '.join(KINDS)}")
        if pred is None:
            raise Refused(f"kinds file:{n}: unknown kind_predicted (id {rid}); use one of {', '.join(KINDS)}")
        if dec is None:
            raise Refused(f"kinds file:{n}: unknown decision (id {rid}); use one of {', '.join(DECISIONS)}")
        if pred == "ABSTAIN" and dec != "CLARIFY":
            raise Refused(f"kinds file:{n}: kind_predicted ABSTAIN must come with decision CLARIFY (id {rid}): "
                          "abstaining is asking back")
        out.append((rid, m.group(1), gold, pred, dec))
    if not out:
        raise Refused("kinds file: no rows")
    return out


def flags(gold, pred, dec):
    """The failure flags of one row (spec section 5)."""
    accepted = dec == "ACCEPT"
    return {
        "correct": gold == pred,
        "name_won": accepted and pred == "PARTY_DETAIL" and gold != "PARTY_DETAIL",
        "data_wrong": accepted and pred in DATA_KINDS and gold != pred,
        "wrong_accept": accepted and gold != pred,
        "false_abstain": pred == "ABSTAIN" and gold != "ABSTAIN",
        "missed_askback": gold == "ABSTAIN" and accepted,
        "abstain": pred == "ABSTAIN",
    }


def frac(k, n):
    if n == 0:
        return f"{k}/0"
    return f"{k}/{n} ({100.0 * k / n:.1f}%)" if n >= MIN_PERCENT_N else f"{k}/{n}"


def _ids(ids):
    if not ids:
        return "none"
    return ", ".join(ids[:IDS_SHOWN]) + (f", ... ({len(ids) - IDS_SHOWN} more)" if len(ids) > IDS_SHOWN else "")


def score(rows):
    """(report lines, wrong-kind-used-data count)."""
    n = len(rows)
    per = [(rid, fam, g, p, d, flags(g, p, d)) for rid, fam, g, p, d in rows]
    out = [f"rows: {n}"]
    dec_count = OrderedDict((d, 0) for d in DECISIONS)
    for *_, d, _f in per:
        dec_count[d] += 1
    out.append("rows per decision: " + ", ".join(f"{d} {c}" for d, c in dec_count.items()))
    out.append(f"kind correct: {frac(sum(f['correct'] for *_, f in per), n)}")
    # Confusion matrix: rows = gold, columns = predicted, short codes.
    matrix = defaultdict(int)
    for _rid, _fam, g, p, _d, _f in per:
        matrix[(g, p)] += 1
    out.append("confusion (rows = gold kind, columns = predicted kind; "
               + ", ".join(f"{SHORT[k]}={k}" for k in KINDS) + "):")
    out.append("  gold\\pred " + " ".join(f"{SHORT[k]:>4}" for k in KINDS))
    for g in KINDS:
        if any(matrix[(g, p)] for p in KINDS):
            out.append(f"  {SHORT[g]:<9} " + " ".join(f"{matrix[(g, p)]:>4}" for p in KINDS))
    out.append("per kind (gold): rows, kind correct, taken for:")
    for g in KINDS:
        rs = [x for x in per if x[2] == g]
        if not rs:
            continue
        taken = [(p, matrix[(g, p)]) for p in KINDS if p != g and matrix[(g, p)]]
        out.append(f"  {g}: rows {len(rs)}, kind correct {frac(sum(x[5]['correct'] for x in rs), len(rs))}, taken for: "
                   + (", ".join(f"{p} {c}" for p, c in taken) if taken else "nothing else"))
    out.append("per family: rows, kind correct, name won, wrong kind used data, abstain, missed ask-back:")
    for fam, title in FAMILIES.items():
        rs = [x for x in per if x[1] == fam]
        if not rs:
            continue
        gold_abs = [x for x in rs if x[2] == "ABSTAIN"]
        out.append(f"  {fam} ({title}): rows {len(rs)}, kind correct {frac(sum(x[5]['correct'] for x in rs), len(rs))}, "
                   f"name won {sum(x[5]['name_won'] for x in rs)}, wrong kind used data {sum(x[5]['data_wrong'] for x in rs)}, "
                   f"abstain {sum(x[5]['abstain'] for x in rs)}/{len(rs)}, "
                   f"missed ask-back {sum(x[5]['missed_askback'] for x in rs)}/{len(gold_abs)}")
    name_won = [x[0] for x in per if x[5]["name_won"]]
    not_party = [x for x in per if x[2] != "PARTY_DETAIL"]
    out.append(f"NAME WON OVER INTENT (ACCEPT, predicted PARTY_DETAIL, gold another kind): "
               f"{frac(len(name_won), len(not_party))}; ids: {_ids(name_won)}")
    data_wrong = [x[0] for x in per if x[5]["data_wrong"]]
    out.append(f"WRONG KIND USED DATA (ACCEPT into LOOKUP/PARTY_DETAIL/ADVICE/ENTRY, gold another kind): "
               f"{frac(len(data_wrong), n)}; ids: {_ids(data_wrong)}")
    wrong_accept = [x for x in per if x[5]["wrong_accept"]]
    out.append(f"wrong kind accepted (any kind): {frac(len(wrong_accept), n)}")
    not_abs = [x for x in per if x[2] != "ABSTAIN"]
    gold_abs = [x for x in per if x[2] == "ABSTAIN"]
    out.append(f"false abstain (gold not ABSTAIN, asked back): {frac(sum(x[5]['false_abstain'] for x in per), len(not_abs))}")
    missed = [x[0] for x in per if x[5]["missed_askback"]]
    out.append(f"missed ask-back (gold ABSTAIN, accepted): {frac(len(missed), len(gold_abs))}; ids: {_ids(missed)}")
    out.append(f"abstain rate (predicted ABSTAIN / rows): {frac(sum(x[5]['abstain'] for x in per), n)}")
    if not gold_abs:
        out.append("note: no gold ABSTAIN row: missed ask-back cannot be measured")
    if all(x[2] == "PARTY_DETAIL" for x in per):
        out.append("note: every gold kind is PARTY_DETAIL: name won over intent cannot be measured")
    out.append("NOT MEASURED HERE: the reading inside the kind (side, amount, person, product: hudhud_testa_eval.py), the "
               "ABSTAIN threshold (the owner's, after calibration), write-without-Save and permission leak (suites)")
    return out, len(data_wrong)


def parse_args(argv):
    args, opts = [], {}
    i = 0
    while i < len(argv):
        a = argv[i]
        if a.startswith("--"):
            name, eq, val = a.partition("=")
            if name != "--expect-sha256" or name in opts:
                return None
            if not eq:
                i += 1
                if i >= len(argv):
                    return None
                val = argv[i]
            opts[name] = val
        else:
            args.append(a)
        i += 1
    return (args, opts) if len(args) == 1 else None


def main(argv):
    parsed = parse_args(argv)
    if parsed is None:
        print(USAGE, file=sys.stderr)
        print("RESULT: NOT DECIDED (refused, exit 2)", file=sys.stderr)
        return 2
    (path,), opts = parsed
    try:
        expect = opts.get("--expect-sha256")
        if expect is not None and not ev.HEX64.fullmatch(expect):
            raise Refused("--expect-sha256 must be 64 hex characters")
        check_path(path)
        data = ev.read_bytes(path, "kinds file")
        digest = hashlib.sha256(data).hexdigest()
        if expect is not None and expect.lower() != digest:
            raise Refused(f"the kinds file's SHA-256 ({digest}) is not the expected one ({expect.lower()}): nothing was scored")
        rows = load(data)
        body, bad = score(rows)
    except Refused as e:
        print(f"hudhud_frontdoor_stress: refused: {e}", file=sys.stderr)
        print("RESULT: NOT DECIDED (refused, exit 2)", file=sys.stderr)
        return 2
    except Exception as e:  # never a traceback (it could hold a cell)
        print(f"hudhud_frontdoor_stress: refused: internal error ({type(e).__name__}); nothing was scored", file=sys.stderr)
        print("RESULT: NOT DECIDED (refused, exit 2)", file=sys.stderr)
        return 2
    print("\n".join([f"kinds file sha256: {digest}"] + body))
    print("RESULT: FAIL" if bad else "RESULT: PASS")
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
