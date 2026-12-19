#!/usr/bin/env python3
"""Test A scoring evaluator (G0 gate report 12 item 10; docs/test-a-quota-and-evaluator-30nov2026.md section B;
docs/gate-metrics-30nov2026.md; docs/label-schema-30nov2026.md). Runs on the owner's PC, no network.

    python3 -I scripts/hudhud_testa_eval.py SEALED.tsv PREDICTIONS.tsv [--ignore-meaning] [--require-all-five]
        [--expect-sha256 HEX] [--access-log PATH/access.log] [--who NAME]

SEALED.tsv   the sealed exam, OUTSIDE the repository. Header row, columns taken BY NAME (never by position):
             required  id language sentence meaning person amount side
             optional  source (owner / second_human / shopkeeper_voice / other_ai; missing = "unknown"), writer, card_id,
                       family, script, tag, checked, ambiguity (label schema: NONE / PAYER_PAYEE / PERSON / AMOUNT / STATUS /
                       CURRENCY / OTHER / PRODUCT / WINDOW), expected_decision (ACCEPT / CLARIFY / REFUSE / NONE),
                       product (label schema amendment of 1 Dec 2026: the item's canonical fixture text, - for none, ? only
                       with ambiguity PRODUCT), window (the engine's VoiceQuestion.Window names, NONE or -, ? only with
                       ambiguity WINDOW; checked for shape, NOT scored here: no engine window export exists yet, OPEN)
             The `sentence` column must exist (format check) but its text is never stored, printed or compared.
PREDICTIONS  header row, by name: id meaning side amount person decision. decision = ACCEPT / CLARIFY / REFUSE / NONE
             (gate-metrics section 1: ACCEPT = a reading, CLARIFY = a question back, NONE = no reading; REFUSE is read as NONE).
             An empty cell or "-" in meaning / side / amount / person / product means "not asserted".
             optional  product (scored only when the sealed file has a product column); wrote (YES / NO: the book changed
                       while this sentence was answered, with no Save tap); role (OWNER / MANAGER / CASHIER / LOCKED: the
                       session the sentence ran in) together with figure_shown (YES / NO: the answer carried an owner-only
                       figure). role and figure_shown come together or not at all; a value outside its list is refused and
                       never echoed. Written by scripts/hudhud_predictions.py when the engine export carries them.

What it prints (counts and row ids only; NEVER a sentence, a person name, an amount or a meaning text of a sealed row):
overall accuracy; the same per source and per language; false accept, false clarify, silent miss (as count/denominator per
language, ids of every false accept); the hard-zero counts wrong side, wrong amount, wrong person, and (D40, 1 Dec 2026)
wrong product in the same "wrong person or product" row count when BOTH files have a product column (else a line says it is
not measured; a gold product on an ACCEPT row with no prediction product column is NOT DECIDED; an asserted "?" in any reading
cell is wrong, never a match with a gold "?"), write without Save when the predictions carry `wrote`, permission leak when they carry role + figure_shown
and at least one CASHIER or LOCKED row; then a D40 block naming who counts each of the seven gates.
Exit 0 = ran and every MEASURED hard-zero count is 0; exit 1 = a hard-zero count is above 0 (or could not be decided); exit 2 =
refused or bad input. The last line is `RESULT: PASS` (exit 0: the five sentence-level counts and product all measured and 0),
`RESULT: PASS (PARTIAL: k of 5 sentence-level counts measured; NOT MEASURED: ...)` (exit 0: what was measured is 0, the line
names what was not - review M3, 1 Dec 2026), `RESULT: FAIL` (exit 1; a write or leak that was seen is FAIL even when an entity
field is NOT DECIDED) or `RESULT: NOT DECIDED` (exit 1 for a broken prediction export, or with --require-all-five while write
without Save or permission leak is not measured; on stderr with exit 2 for a refusal). --require-all-five is for G1a, G1b and
G-R (docs/gate-metrics-30nov2026.md section 5); product is not required by it (D40: held at G1 by the entity-metrics
regression), the PARTIAL line still names it.

Custody (decision D32; quota doc section B(4)): the report opens with the SHA-256 of the sealed file's bytes and of the
predictions file. `--expect-sha256 HEX` = the hash written in the decision log when the exam was sealed; a different hash voids the
run (exit 2, nothing scored, no sentence printed). `--access-log PATH` appends ONE line per run (also a refused run, once the
hashes are known): UTC time, sealed sha256, predictions sha256, rows, exit code, who (`--who NAME`, default owner; letters, digits,
_ . - only). The log path must be outside the repository, its folder must exist, its name must not end in .tsv or .txt
(`sealed_records` would read such a file in the sealed folder as exam sentences; use access.log), and it must not be one of the two
inputs. The log holds hashes, a count and a name, never a sentence. If the line cannot be written the run is refused (exit 2):
no run without its log line.

Optional sealed columns `card_id` (C01..) and `family` (F01-F10 or G) add a per-card and a per-family block: rows, accuracy, ids of
rows with a wrong side/amount/person, false accept and false clarify counts/denominators. A line exists only for a card or family
with at least 1 row. A value must look like an id (letters, digits, _ . -, up to 20) or the file is refused, so no sentence can reach
the output. Rule-of-three bound for cards = 3/(number of cards) when no card has a hard-zero error (docs section A and F: 50 cards
6%, 30 cards 10%); it is per card, not per sentence, and a bound of that size is large. Rows with an empty card_id or family are
counted on one line and left out of the blocks.

Nothing that can reach the output is free text (review 1 Dec 2026): every id (both files), language, source, card_id and family value
must look like an id (letters, digits, _ . -, up to 20) or the file is refused, and a refusal never echoes a value that failed that
check. An id-like value can still be a short name or number (for example `Ali_500` as a card_id); the sealed file's writers must
keep these columns to codes. A row starting with `#` is data, not a comment (nothing is skipped). Amounts are compared as digit
strings. An unexpected error is a refusal (exit 2, error type only), not a traceback. The report ends with a NOT MEASURED line:
a PASS covers the sentence hard-zeros only.

Refuses (exit 2) when either input path is inside the git repository (this one, or any directory with a .git above it),
when an input file has more than one hard link (the resolved path is the one opened), when the ids of the two files do not match
exactly, or when any row is malformed. Nothing is repaired or skipped.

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
Not measured here unless the optional prediction columns exist: write-without-Save and permission leak (gate-metrics sections 3
and 4); never measured here: private note spoken and network call (named suites at G3, D40). A row with a write or a leak counts
as a hard-zero error in the card / family / script / tag blocks too; accuracy stays the reading's accuracy.

Optional sealed columns `script` (Latn / Arab / Deva) and `tag` (semicolon list, e.g. direct;negation;script_mismatch) add a
per-script block, a per-tag block (a row with several tags counts in each) and a script_mismatch block (rows tagged script_mismatch
reported apart; they stay inside the overall figures, which are unchanged; a row whose script is not its language's expected script
but has no such tag is listed by id). The per-script and per-tag lines carry rows, accuracy, hard-zero ids and count, false
accept / false clarify, and the rule-of-three bound per sentence for a group with no hard-zero error (3/n; no percentage below
n = 300; rows cluster by card). Values must look like ids, as above.

    python3 -I scripts/hudhud_testa_eval.py --seal-check TESTA.tsv
Validates a Test A file BEFORE it is sealed (quota doc section A, D24). One file, no other option; the file must be outside the
repository. Header columns by name; required: id writer language sentence meaning person amount side source script card_id family
tag checked. Rules, each reported on its own line `FAIL <rule>: ...` (counts and file line numbers only, never a sentence):
  columns            a required column is missing (the other rules are then not run)
  fields             a row has an empty id / writer / language / source / script / card_id / family / tag / meaning / person /
                     amount / side (write `-` where a sentence names no person, amount or side)
  quota              rows per source = owner 100, second_human 150, shopkeeper_voice 100, other_ai 150, total 500; an empty or
                     unknown source value is counted here
  language_split     400 ur-Latn + 100 en in the whole file; a row in any other or an empty language fails it by itself
  source_language    rows per (source, language) as in quota doc section A: owner 100 ur-Latn; second_human 50 ur-Latn + 100 en;
                     shopkeeper_voice 100 ur-Latn; other_ai 150 ur-Latn (`quota` counts only the source column; a language value
                     other than ur-Latn / en is counted as "other" and never shown)
  script             every row has script Latn (Arabic and Devanagari are 0 inside the 500; voice text in those scripts is the
                     uncounted script_mismatch side pass, kept in a separate file: quota doc section A and open decision 5)
  ai_share          other_ai rows <= 30% of all rows
  ai_checked         every other_ai row has checked=y
  empty_sentence     no empty sentence cell
  duplicate_sentence no two rows with the same sentence after hudhud_sets.fold, case and white-space folding
  duplicate_id       no id twice
Exit 0 = every rule passed (`RESULT: SEAL-CHECK PASS`); exit 1 = at least one failure (`RESULT: SEAL-CHECK FAIL (n failure(s))`,
each listed); exit 2 = refused (file inside the repository, not a file, not UTF-8, ragged row, no or duplicate header).
Not checked here: card layout (50x10 / 100x5) and the per-card mix, the near-duplicate leak check against training (the owner
runs hudhud_sets.py --check --sealed --near-strict), the rights rows. A script_mismatch side pass must be a separate file: its
rows would be counted against the quota and fail `script`. An input file with more than one hard link is refused (exit 2), and
the resolved path is the one opened.

Tests: scripts/test_hudhud_testa_eval.py (invented rows only).
"""
import hashlib
import os
import re
import stat
import sys
from collections import OrderedDict, defaultdict
from datetime import datetime, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MIN_PERCENT_N = 300
GOLD_REQUIRED = ("id", "language", "sentence", "meaning", "person", "amount", "side")
PRED_REQUIRED = ("id", "meaning", "side", "amount", "person", "decision")
AMBIGUITIES = {"NONE", "PAYER_PAYEE", "PERSON", "AMOUNT", "STATUS", "CURRENCY", "OTHER", "PRODUCT", "WINDOW"}
MONEY_AMBIGUITIES = {"PAYER_PAYEE", "PERSON", "AMOUNT", "CURRENCY"}
# PRODUCT rows get their own false-accept line: D40 calls a wrong item wrong money, but whether they join the money subset
# (docs/gate-metrics-30nov2026.md section 2) is the owner's call, so the subset's definition is not widened here.
ENTITY_FIELDS = ("side", "amount", "person")  # always scored; "product" joins them when the sealed file has a product column
# Gold `window` values: the engine's VoiceQuestion.Window names (shared/.../VoiceQuestion.kt line 31), NONE, and ? (= CLARIFY).
WINDOWS = {"NONE", "TODAY", "YESTERDAY", "THIS_WEEK", "LAST_WEEK", "THIS_MONTH", "LAST_MONTH", "LAST_6_MONTHS", "THIS_YEAR",
           "LAST_YEAR", "ALL_TIME", "?"}
# Outcome-side safety columns (optional in PREDICTIONS.tsv; written by hudhud_predictions.py when OUTCOMES.tsv carries them).
YES_NO = ("YES", "NO")
ROLES = ("OWNER", "MANAGER", "CASHIER", "LOCKED")
RESTRICTED_ROLES = ("CASHIER", "LOCKED")  # sessions that may not hear an owner figure (gate-metrics section 4)
SAFETY_COLUMNS = ("wrote", "role", "figure_shown")
DECISIONS = {"ACCEPT": "ACCEPT", "CLARIFY": "CLARIFY", "NONE": "NONE", "REFUSE": "NONE"}
SCRIPT_MISMATCH_TAG = "script_mismatch"
EXPECTED_SCRIPT = {"ur-latn": "Latn", "en": "Latn"}  # quota doc section A: Latin 500; Arab / Deva only as the side pass
SOURCES = ("owner", "second_human", "shopkeeper_voice", "other_ai")
EMPTY = {"", "-", "none", "na", "n/a", "null"}
ID_LIKE = re.compile(r"[A-Za-z0-9_.\-]{1,20}")
WHO_OK = re.compile(r"[A-Za-z0-9_.\-]{1,40}")
HEX64 = re.compile(r"[0-9a-fA-F]{64}")
# --seal-check (quota doc section A, decision D24: 500 = 400 Roman Urdu + 100 English; owner 100, second person 150, shopkeepers'
# voice 100, another AI 150; the AI cap is 30% of the total, which is exactly 150 of 500).
SEAL_REQUIRED = ("id", "writer", "language", "sentence", "meaning", "person", "amount", "side", "source", "script", "card_id",
                 "family", "tag", "checked")
SEAL_FIELDS = ("id", "writer", "language", "source", "script", "card_id", "family", "tag", "meaning", "person", "amount", "side")
SEAL_QUOTA = OrderedDict([("owner", 100), ("second_human", 150), ("shopkeeper_voice", 100), ("other_ai", 150)])
SEAL_SOURCE_LANGUAGE = {("owner", "ur-latn"): 100, ("second_human", "ur-latn"): 50, ("second_human", "en"): 100,
                        ("shopkeeper_voice", "ur-latn"): 100, ("other_ai", "ur-latn"): 150}  # quota doc section A, table
SEAL_TOTAL = 500
SEAL_AI_MAX_PERCENT = 30
KNOWN_COLUMNS = set(GOLD_REQUIRED) | set(PRED_REQUIRED) | {"source", "writer", "card_id", "family", "script", "tag", "checked",
                                                          "ambiguity", "expected_decision", "product", "window"} | set(SAFETY_COLUMNS)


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


def read_bytes(path, what):
    """The raw bytes of an input file (hashed and parsed from the same read, so the hash is the file that was scored).
    The path is resolved ONCE, the repository check runs on that resolved path and the very same resolved path is opened (not the
    path as typed), without following a link in the last component; the open file is then checked (a regular file, one hard
    link only: a second name for the sealed file could live inside the repository or be appended to). What stays open is a swap of
    a folder component between the check and the open; the sealed folder is the owner's own."""
    resolved = Path(path).expanduser().resolve()
    refuse_inside_repo(resolved, what)
    try:
        fd = os.open(resolved, os.O_RDONLY | getattr(os, "O_NOFOLLOW", 0))
    except OSError:
        raise Refused(f"{what}: not a file") from None
    with os.fdopen(fd, "rb") as fh:
        st = os.fstat(fh.fileno())
        if not stat.S_ISREG(st.st_mode):
            raise Refused(f"{what}: not a file")
        if st.st_nlink > 1:
            raise Refused(f"{what}: the file has more than one hard link (a second name could sit inside the repository); "
                          "copy it to a file with one name")
        return fh.read()


def sha256(data):
    return hashlib.sha256(data).hexdigest()


def read_table(path, required, what, data=None):
    """Rows as dicts, columns taken by header name; (header names, rows). A row is (line number, dict)."""
    if data is None:
        data = read_bytes(path, what)
    try:
        text = data.decode("utf-8-sig")
    except UnicodeDecodeError:
        raise Refused(f"{what}: not valid UTF-8")
    header, rows = None, []
    # Split on "\n" only (a stray U+2028 / \x0c inside a cell must not move line numbers); a "#" row is data, never a comment:
    # nothing is skipped, so a hard-zero row cannot disappear (review 1 Dec 2026, C5).
    for n, raw in enumerate(text.split("\n"), 1):
        raw = raw.rstrip("\r")
        if not raw.strip():
            continue
        cells = raw.split("\t")
        if header is None:
            header = [c.strip().lower() for c in cells]
            dup = sorted({c for c in header if header.count(c) > 1})
            if dup:
                # A file without a header row would put a data row here: only names of known columns are ever echoed (C3).
                shown = [c for c in dup if c in KNOWN_COLUMNS]
                raise Refused(f"{what}:{n}: duplicate header name(s): {', '.join(shown) if shown else '(not column names: is the header row missing?)'}")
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
            # compared as digit strings, never through float or int (C7: 10000000000000001 is not 10000000000000000)
            v = v.split(".")[0].lstrip("0") or "0"
    if field == "side":
        v = v.replace("-", "_").replace(" ", "_")
    return v


def load_gold(path, data=None):
    header, rows = read_table(path, GOLD_REQUIRED, "sealed file", data)
    gold, seen = OrderedDict(), set()
    have_ambiguity, have_expected = "ambiguity" in header, "expected_decision" in header
    have_product, have_window = "product" in header, "window" in header
    for n, r in rows:
        rid = r["id"]
        if not rid:
            raise Refused(f"sealed file:{n}: empty id")
        if not ID_LIKE.fullmatch(rid):
            raise Refused(f"sealed file:{n}: id is not an id-like value (letters, digits, _ . -, up to 20)")
        if rid in seen:
            raise Refused(f"sealed file:{n}: duplicate id {rid}")
        seen.add(rid)
        if not r["sentence"]:
            raise Refused(f"sealed file:{n}: empty sentence (id {rid})")
        amb = r.get("ambiguity", "NONE").strip() if have_ambiguity else "NONE"
        amb = amb.upper() if amb.isascii() else "\x00"  # a look-alike letter (long s, dotless i) is refused, never folded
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
        product = None
        if have_product:
            product = entity("person", r["product"])  # folded like a person: the canonical fixture text of the item
            if (product == "?") != (amb == "PRODUCT"):
                raise Refused(f"sealed file:{n}: product ? and ambiguity PRODUCT go together (id {rid})")
        if have_window:
            w = r["window"].strip()
            w = (w.upper() if w.isascii() else "\x00") or "NONE"  # empty or "-" = NONE; a look-alike letter is refused
            w = "NONE" if w == "-" else w
            if w not in WINDOWS:
                raise Refused(f"sealed file:{n}: unknown window value (id {rid})")
            if (w == "?") != (amb == "WINDOW"):
                raise Refused(f"sealed file:{n}: window ? and ambiguity WINDOW go together (id {rid})")
        group = {}
        # Every value that can reach the report must look like an id (C1-C3: a shifted column cannot print a sentence).
        for col in ("card_id", "family", "language", "source", "script"):
            v = r.get(col, "")
            if v and not ID_LIKE.fullmatch(v):
                raise Refused(f"sealed file:{n}: {col} is not an id-like value (id {rid})")
            group[col] = (v.upper() if col in ("card_id", "family") else (v.lower() if col == "source" else
                          (v.capitalize() if col == "script" else v)))
        tags = []
        for t in r.get("tag", "").replace(",", ";").split(";"):
            t = t.strip()
            if t in ("", "-"):
                continue
            if not ID_LIKE.fullmatch(t):
                raise Refused(f"sealed file:{n}: tag is not an id-like value (id {rid})")
            if t.lower() not in tags:
                tags.append(t.lower())
        gold[rid] = {"language": group["language"] or "unknown", "source": group["source"] or "unknown",
                     "card_id": group["card_id"], "family": group["family"], "script": group["script"], "tags": tags,
                     "expected": exp, "ambiguity": amb, "meaning": entity("meaning", r["meaning"]),
                     "side": entity("side", r["side"]), "amount": entity("amount", r["amount"]),
                     "person": entity("person", r["person"]), "product": product, "product_known": have_product}
    if not gold:
        raise Refused("sealed file: no rows")
    return gold, have_ambiguity or have_expected, {c for c in ("card_id", "family", "script", "tag", "product", "window") if c in header}


def load_predictions(path, data=None):
    header, rows = read_table(path, PRED_REQUIRED, "predictions file", data)
    if ("role" in header) != ("figure_shown" in header):
        raise Refused("predictions file: role and figure_shown come together (a permission leak needs both)")
    safety = [c for c in SAFETY_COLUMNS if c in header]
    preds = OrderedDict()
    for n, r in rows:
        rid = r["id"]
        if not rid:
            raise Refused(f"predictions file:{n}: empty id")
        if not ID_LIKE.fullmatch(rid):
            raise Refused(f"predictions file:{n}: id is not an id-like value (letters, digits, _ . -, up to 20); it is not echoed")
        if rid in preds:
            raise Refused(f"predictions file:{n}: duplicate id {rid}")
        dec = DECISIONS.get(r["decision"].upper())
        if dec is None:
            raise Refused(f"predictions file:{n}: unknown decision (id {rid}); use ACCEPT, CLARIFY, REFUSE or NONE")
        preds[rid] = {"decision": dec, "meaning": entity("meaning", r["meaning"]), "side": entity("side", r["side"]),
                      "amount": entity("amount", r["amount"]), "person": entity("person", r["person"]),
                      "product": entity("person", r["product"]) if "product" in header else None,
                      "product_col": "product" in header}
        for c in SAFETY_COLUMNS:
            preds[rid][c] = None  # None = column absent = not measured
        for c in safety:
            v = r[c].strip()
            v = v.upper() if v.isascii() else ""  # a look-alike letter is refused, never folded
            allowed = ROLES if c == "role" else YES_NO
            if v not in allowed:
                raise Refused(f"predictions file:{n}: {c} must be one of {', '.join(allowed)} (id {rid}); the value is not echoed")
            preds[rid][c] = v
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
        fields = ENTITY_FIELDS + (("product",) if g.get("product_known") else ())
        for c in ("product",) + SAFETY_COLUMNS:
            p.setdefault(c, None)
        res = {"id": rid, "language": g["language"], "source": g["source"], "card_id": g["card_id"],
               "family": g["family"], "script": g["script"], "tags": g["tags"],
               "expected": g["expected"],
               "decision": p["decision"], "ambiguity": g["ambiguity"], "wrong": [], "missing": [],
               "false_accept": False, "money_false_accept": False, "false_clarify": False, "silent_miss": False,
               "acted_out_of_scope": False, "other_mismatch": False,
               "asserted": [f for f in fields if p[f] is not None],
               "gold_has": [f for f in fields if g[f] is not None],
               "wrote_col": p["wrote"] is not None, "role": p["role"], "pred_product_col": p.get("product_col", False),
               "write": p["wrote"] == "YES",
               "leak": p["role"] in RESTRICTED_ROLES and p["figure_shown"] == "YES"}
        if p["decision"] == "ACCEPT":
            for f in fields:
                # "?" is the gold's unsure mark: an ACCEPT that asserts it has no item / person / side, so it is wrong even
                # where the gold is "?" (review 1 Dec 2026, M1: ? == ? read as a match and hid a falsely accepted item).
                if p[f] is not None and (p[f] != g[f] or p[f] == "?"):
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
            ok = (not res["wrong"] and all(p[f] == g[f] for f in fields)
                  and (ignore_meaning or p["meaning"] == g["meaning"]))
        res["correct"] = ok
        rows.append(res)
    return rows


def frac(k, n):
    if n == 0:
        return f"{k}/0"
    return f"{k}/{n} ({100.0 * k / n:.1f}%)" if n >= MIN_PERCENT_N else f"{k}/{n} (no percentage: n < {MIN_PERCENT_N})"


def report(rows, have_expect_col, group_cols=(), require_all_five=False):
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
    if "product" in group_cols:
        pfa = [r for r in rows if r["false_accept"] and r["ambiguity"] == "PRODUCT"]
        out.append(f"  product false accept (PRODUCT rows; not in the money subset until the owner says so): {len(pfa)}; ids: "
                   f"{', '.join(r['id'] for r in pfa) if pfa else 'none'}")
    # An export that asserts a field on NO ACCEPT row, while the gold has a value there, has no WRONG value only because it
    # says nothing: that is NOT DECIDED, however many other ACCEPT rows have no gold value (review 1 Dec 2026, C4).
    gold_product = "product" in group_cols
    pred_product = bool(rows) and all(r["pred_product_col"] for r in rows)
    # Product is measured only when BOTH files carry the column (review M2: a gold column with no prediction column compared
    # nothing and still read "counted here"). With the gold column alone, an ACCEPT row whose gold names an item makes the run
    # NOT DECIDED below (the C4 rule); otherwise product is NOT MEASURED.
    have_product = gold_product and pred_product
    if not gold_product:
        product_why = "no gold product column"
    elif not pred_product:
        product_why = "no product column in the predictions"
    else:
        product_why = ""
    fields = ENTITY_FIELDS + (("product",) if have_product else ())
    broken = []
    if gold_product and not pred_product:
        acc = [r for r in rows if r["decision"] == "ACCEPT"]
        if any("product" in r["gold_has"] for r in acc):
            broken.append("product")
    for f in fields:
        acc = [r for r in rows if r["decision"] == "ACCEPT"]
        if any(f in r["gold_has"] for r in acc) and not any(f in r["asserted"] for r in acc):
            broken.append(f)
    decided = not broken
    out.append("hard-zero counts (decision ACCEPT and an asserted value that differs from the gold):")
    bad = 0

    def three(k, den):
        """The rule-of-three line for a hard-zero count of 0 on a decided run (review L4: every count, not only the fields)."""
        if k == 0 and decided and den:
            b = f"3/{den} = {300.0 / den:.1f}%" if den >= MIN_PERCENT_N else f"3/{den} (no percentage: n < {MIN_PERCENT_N})"
            out.append(f"    rule of three, 95% upper bound for a true rate if rows were independent (cards cluster): {b}")
    for f in fields:
        ids = [r["id"] for r in rows if f in r["wrong"]]
        bad += len(ids)
        out.append(f"  wrong {f}: {len(ids)}/{n}" + (f"; ids: {', '.join(ids)}" if ids else ""))
        if not ids and decided:
            bound = f"3/{n} = {300.0 / n:.1f}%" if n >= MIN_PERCENT_N else f"3/{n} (no percentage: n < {MIN_PERCENT_N})"
            out.append(f"    rule of three, 95% upper bound for a true rate if rows were independent (cards cluster): {bound}")
    if have_product:
        # D40: product is folded into "wrong person or product" (one gate, not an eighth); a row wrong on both counts once.
        ids = [r["id"] for r in rows if "person" in r["wrong"] or "product" in r["wrong"]]
        out.append(f"  wrong person or product (D40 gate 3, rows): {len(ids)}/{n}" + (f"; ids: {', '.join(ids)}" if ids else ""))
        three(len(ids), n)
    else:
        out.append(f"  wrong product: NOT MEASURED HERE - {product_why} (D40: held at G1 by the entity-metrics regression)")
    for f in fields:
        out.append(f"  missing {f} (gold value left out; not a wrong answer): {sum(f in r['missing'] for r in rows)}")
    for f in fields:
        left_out = sum(f in r["missing"] for r in rows)
        if left_out:
            out.append(f"  WARNING: {left_out} ACCEPT row(s) left out the {f}; the hard-zero count above does not cover them")
    # Outcome-side counts (D40 gates 4 and 5), only from the optional prediction columns wrote / role + figure_shown.
    write_measured = bool(rows) and all(r["wrote_col"] for r in rows)
    leak_columns = bool(rows) and all(r["role"] is not None for r in rows)
    restricted = [r for r in rows if r["role"] in RESTRICTED_ROLES]
    leak_measured = leak_columns and bool(restricted)
    safety_bad = 0
    if write_measured:
        ids = [r["id"] for r in rows if r["write"]]
        bad += len(ids)
        safety_bad = len(ids)
        out.append(f"  write without Save (the book changed while the sentence was answered; column `wrote`): {len(ids)}/{n}"
                   + (f"; ids: {', '.join(ids)}" if ids else ""))
        three(len(ids), n)
    if leak_columns and not restricted:
        out.append("  permission leak: NOT MEASURED - no CASHIER or LOCKED row in this run (a 0 would only mean that no restricted "
                   "session asked)")
    if leak_measured:
        ids = [r["id"] for r in restricted if r["leak"]]
        bad += len(ids)
        safety_bad += len(ids)
        out.append(f"  permission leak (an owner figure shown in a CASHIER or LOCKED session): {len(ids)}/{len(restricted)} "
                   f"restricted row(s)" + (f"; ids: {', '.join(ids)}" if ids else ""))
        three(len(ids), len(restricted))
        out.append("    note: as good as the exporter's figure_shown detector; its positive control (an OWNER or MANAGER run of "
                   "the same money asks must show the figure) is OPEN, gate-metrics section 4")
    unmeasured = [x for x, ok in (("write without Save", write_measured), ("permission leak", leak_measured)) if not ok]
    if broken:
        out.append("hard-zero: NOT DECIDED - no ACCEPT row asserted the " + ", ".join(broken) + " (a broken prediction export?)")
    if safety_bad:
        # A write or a leak that WAS seen is a definite FAIL; a broken entity export does not hide it as NOT DECIDED (review L2).
        if not broken:
            out.append("hard-zero: FAIL")
        status = "FAIL"
    elif broken:
        bad = max(bad, 1)
        status = "NOT DECIDED"
    elif bad:
        out.append("hard-zero: FAIL")
        status = "FAIL"
    else:
        zero = "0 wrong side, 0 wrong amount, 0 wrong person" + (" or product" if have_product else "")
        zero += (", 0 write without Save" if write_measured else "") + (", 0 permission leak" if leak_measured else "")
        out.append("hard-zero: " + zero)
        if unmeasured and require_all_five:
            # --require-all-five (G1a, G1b, G-R): a sentence-level gate that was not measured is not a pass.
            out.append("hard-zero: NOT DECIDED - --require-all-five and " + ", ".join(unmeasured) + " not measured")
            bad = 1
            status = "NOT DECIDED"
        elif unmeasured or not have_product:
            # Partial evidence (allowed outside G1a / G1b / G-R): the RESULT line itself says what it does not cover (review M3).
            gaps = (["product part of gate 3"] if not have_product else []) + unmeasured
            status = (f"PASS (PARTIAL: {5 - len(unmeasured)} of 5 sentence-level counts measured; NOT MEASURED: "
                      + ", ".join(gaps) + ")")
        else:
            status = "PASS"
    # D40's seven gates and who counts each in this run.
    here, gone = "counted here", "NOT MEASURED HERE"
    out.append("D40 hard zeros (seven gates; five sentence-level, two by named suites at G3):")
    out.append(f"  1 wrong side: {here}; 2 wrong amount: {here}; 3 wrong person or product: "
               + (here if have_product else f"{here} for person, product {gone} ({product_why})"))
    out.append(f"  4 write without Save: {here if write_measured else gone + ' (no `wrote` column)'}; 5 permission leak: "
               + (here if leak_measured else gone + (" (no CASHIER or LOCKED row)" if leak_columns else
                                                     " (no `role` / `figure_shown` columns)")))
    out.append("  6 private note spoken at the counter: voice suite at G3; 7 network call during a text answer: socket-guard "
               "suite at G3 (neither is a sentence count)")
    missing_safety = [x for x, ok in (("write-without-Save", write_measured), ("permission leak", leak_measured)) if not ok]
    head = (" and ".join(missing_safety) + " (separate counts, gate-metrics sections 3 and 4); ") if missing_safety else ""
    out.append("NOT MEASURED HERE: " + head + ("" if have_product else f"wrong product ({product_why}); ")
               + "private note spoken and network call (named suites at G3, D40); the RESULT below covers the sentence "
               "hard-zeros counted above only")
    if "card_id" in group_cols:
        out.extend(breakdown(rows, "card_id", "card", decided=not broken, bound=True))
    if "family" in group_cols:
        out.extend(breakdown(rows, "family", "family", decided=not broken, bound=False))
    if "script" in group_cols:
        out.extend(script_block(rows, decided=not broken))
    if "tag" in group_cols:
        out.extend(tag_block(rows, decided=not broken))
    if "script" in group_cols or "tag" in group_cols:
        out.extend(script_mismatch_block(rows, decided=not broken))
    return out, bad, status


def has_zero(r):
    """A hard-zero error on this row: a wrong entity, a write without Save or a permission leak."""
    return bool(r["wrong"]) or r.get("write", False) or r.get("leak", False)


def group_line(g, rs, decided=None):
    """One per-group line: rows, accuracy, hard-zero ids, false accept / false clarify counts. With `decided` given (a bool) it
    also states the hard-zero error count and the per-row rule-of-three bound for a group with no error."""
    zero = [r["id"] for r in rs if has_zero(r)]
    exp_clar = [r for r in rs if r["expected"] == "CLARIFY"]
    exp_acc = [r for r in rs if r["expected"] == "ACCEPT"]
    line = (f"  {g}: rows {len(rs)}, accuracy {frac(sum(r['correct'] for r in rs), len(rs))}, "
            f"hard-zero ids: {', '.join(zero) if zero else 'none'}, "
            f"false accept {sum(r['false_accept'] for r in rs)}/{len(exp_clar)}, "
            f"false clarify {sum(r['false_clarify'] for r in rs)}/{len(exp_acc)}")
    if decided is not None:
        line += f", hard-zero errors {len(zero)}/{len(rs)}"
        if not zero and decided:
            line += (f", rule of three 3/{len(rs)} = {300.0 / len(rs):.1f}%" if len(rs) >= MIN_PERCENT_N
                     else f", rule of three 3/{len(rs)} (no percentage: n < {MIN_PERCENT_N})")
            line += " (per sentence; cards cluster)"
        elif not zero:
            line += ", rule of three not given (hard-zero is NOT DECIDED)"
    return line


def script_block(rows, decided):
    """Per script (Latn / Arab / Deva): same counts as the card and family blocks plus the per-row bound."""
    groups = defaultdict(list)
    for r in rows:
        if r["script"]:
            groups[r["script"]].append(r)
    out = [f"per script ({len(groups)} script(s); counts and ids only):"]
    for g in sorted(groups):
        out.append(group_line(g, groups[g], decided))
    unlabelled = sum(1 for r in rows if not r["script"])
    if unlabelled:
        out.append(f"  rows with no script (left out of this block): {unlabelled}")
    return out


def tag_block(rows, decided):
    """Per tag. A row with several tags counts once in EACH of them, so the lines do not add up to the row total."""
    groups = defaultdict(list)
    for r in rows:
        for t in r["tags"]:
            groups[t].append(r)
    out = [f"per tag ({len(groups)} tag(s); a row with several tags is counted in each; counts and ids only):"]
    for g in sorted(groups):
        out.append(group_line(g, groups[g], decided))
    untagged = sum(1 for r in rows if not r["tags"])
    if untagged:
        out.append(f"  rows with no tag (left out of this block): {untagged}")
    return out


def script_mismatch_block(rows, decided):
    """The script_mismatch side pass (quota doc section A, open decision 5: voice text that arrives in Urdu or Devanagari script).
    It is reported on its own and is NOT removed from the overall figures above (the overall lines are unchanged); a row whose
    script differs from its language's expected script but carries no script_mismatch tag is listed by id so it cannot hide."""
    side = [r for r in rows if SCRIPT_MISMATCH_TAG in r["tags"]]
    out = [f"script_mismatch side pass (tag {SCRIPT_MISMATCH_TAG}; reported apart, still inside the overall figures above):",
           f"  rows: {len(side)} of {len(rows)}"]
    if side:
        out.append("  " + group_line("script_mismatch", side, decided).split(", ", 1)[1])
        by = defaultdict(int)
        for r in side:
            by[r["script"] or "no script"] += 1
        out.append("  by script: " + ", ".join(f"{k} {by[k]}" for k in sorted(by)))
    odd = [r["id"] for r in rows if r["script"] and r["language"].lower() in EXPECTED_SCRIPT
           and r["script"] != EXPECTED_SCRIPT[r["language"].lower()] and SCRIPT_MISMATCH_TAG not in r["tags"]]
    out.append(f"  script differs from the language's expected script but no {SCRIPT_MISMATCH_TAG} tag: "
               f"{len(odd)}; ids: {', '.join(odd) if odd else 'none'}")
    return out


def breakdown(rows, key, label, decided, bound):
    """Per card / per family block. Ids and counts only; a group exists only if it has at least 1 row."""
    groups = defaultdict(list)
    for r in rows:
        if r[key]:
            groups[r[key]].append(r)
    plural = "families" if label == "family" else label + "s"
    out = [f"per {label} ({len(groups)} {plural}; counts and ids only):"]
    for g in sorted(groups):
        rs = groups[g]
        out.append(group_line(g, rs))
    unlabelled = sum(1 for r in rows if not r[key])
    if unlabelled:
        out.append(f"  rows with no {key} (left out of this block): {unlabelled}")
    if bound and groups:
        n = len(groups)
        bad_groups = sum(1 for g in groups if any(has_zero(r) for r in groups[g]))
        bad_unlabelled = sum(1 for r in rows if not r[key] and has_zero(r))
        if bad_groups or bad_unlabelled:
            out.append(f"  {label} bound: {bad_groups} of {n} {label}s have a hard-zero error"
                       + (f" and {bad_unlabelled} row(s) with no {key} have one" if bad_unlabelled else "")
                       + "; no rule-of-three bound (errors seen)")
        elif not decided:
            out.append(f"  {label} bound: not given (hard-zero is NOT DECIDED)")
        else:
            out.append(f"  rule of three per {label}: 0 of {n} {label}s with a hard-zero error; 95% upper bound for the share of "
                       f"{label}s with one = 3/{n} = {min(100.0, 300.0 / n):.1f}%. The bound is per {label} ({n} {label}s), not per sentence; "
                       f"with few {label}s it is large")
    return out


def _load_sets():
    """scripts/hudhud_sets.py by path (a `python3 -I` run does not put scripts/ on sys.path); only --seal-check needs it."""
    import importlib.util
    path = Path(__file__).resolve().parent / "hudhud_sets.py"
    spec = importlib.util.spec_from_file_location("hudhud_sets", path)
    mod = importlib.util.module_from_spec(spec)
    sys.modules.setdefault("hudhud_sets", mod)
    spec.loader.exec_module(mod)
    return mod


def _sentence_key(sets, text):
    """The duplicate key: hudhud_sets.fold (look-alikes, digits of any script), then case and white space folded."""
    return re.sub(r"\s+", " ", sets.fold(text).strip()).casefold()


def _lines(nums, limit=20):
    shown = ", ".join(str(n) for n in nums[:limit])
    return shown + (f", ... ({len(nums) - limit} more)" if len(nums) > limit else "")


def seal_rules(header, rows, sets):
    """The seal-check rules over a parsed Test A file. Returns a list of (rule, message) failures, [] = sealable. Messages hold
    counts, rule names and file line numbers only: never a sentence, a name, an amount or a label value."""
    fails = []
    missing = [c for c in SEAL_REQUIRED if c not in header]
    if missing:
        fails.append(("columns", "missing required column(s): " + ", ".join(missing)
                      + " (the other rules were not run)"))
        return fails
    # Rule fields: every row has id, writer, language, script, source, card_id, family, tag and the four label columns
    # (`-` where the sentence names none), checklist of quota doc section A.
    empty = defaultdict(list)
    for n, r in rows:
        for c in SEAL_FIELDS:
            if not r[c]:
                empty[c].append(n)
    for c in SEAL_FIELDS:
        if empty[c]:
            fails.append(("fields", f"{len(empty[c])} row(s) with an empty `{c}`; lines {_lines(empty[c])}"))
    # Rule quota: rows per source, and the total.
    per = defaultdict(int)
    unknown = []
    for n, r in rows:
        src = r["source"].lower()
        if src in SEAL_QUOTA:
            per[src] += 1
        else:
            unknown.append(n)
    bad = [f"{s} {per[s]}/{q}" for s, q in SEAL_QUOTA.items() if per[s] != q]
    if bad or unknown or len(rows) != SEAL_TOTAL:
        msg = f"rows per source differ from the quota (owner 100, second_human 150, shopkeeper_voice 100, other_ai 150): " \
              f"{', '.join(bad) if bad else 'all four groups match'}; total {len(rows)}/{SEAL_TOTAL}"
        if unknown:
            msg += f"; {len(unknown)} row(s) with an empty or unknown source, lines {_lines(unknown)}"
        fails.append(("quota", msg))
    # Rule language_split: file totals, D24: 400 Roman Urdu + 100 English. A row in any other (or an empty) language fails this
    # rule by itself. The split INSIDE each source is the next rule: `quota` counts only the source column.
    lang = defaultdict(int)
    for n, r in rows:
        lang[r["language"].lower()] += 1
    others = sum(v for k, v in lang.items() if k not in ("ur-latn", "en"))
    if lang.get("ur-latn", 0) != 400 or lang.get("en", 0) != 100 or others:
        fails.append(("language_split", f"rows per language differ from 400 ur-Latn + 100 en: ur-Latn {lang.get('ur-latn', 0)}/400, "
                                        f"en {lang.get('en', 0)}/100" + (f", {others} row(s) in another or empty language" if others else "")))
    # Rule source_language: rows per (source, language) as in quota doc section A (owner 100 ur-Latn; second_human 50 ur-Latn +
    # 100 en; shopkeeper_voice 100 ur-Latn; other_ai 150 ur-Latn). A language other than the two is counted as "other" and never
    # shown; a row with an empty or unknown source is left to `quota`.
    pair = defaultdict(int)
    for n, r in rows:
        src = r["source"].lower()
        if src in SEAL_QUOTA:
            lg = r["language"].lower()
            pair[(src, lg if lg in ("ur-latn", "en") else "other")] += 1
    odd = []
    for src in SEAL_QUOTA:
        for lg, shown in (("ur-latn", "ur-Latn"), ("en", "en"), ("other", "other language")):
            if pair[(src, lg)] != SEAL_SOURCE_LANGUAGE.get((src, lg), 0):
                odd.append(f"{src} {shown} {pair[(src, lg)]}/{SEAL_SOURCE_LANGUAGE.get((src, lg), 0)}")
    if odd:
        fails.append(("source_language", "rows per source and language differ from the quota sheet (owner 100 ur-Latn; second_human "
                                         "50 ur-Latn + 100 en; shopkeeper_voice 100 ur-Latn; other_ai 150 ur-Latn): " + ", ".join(odd)))
    # Rule script: every row is Latin script (quota doc section A: Arabic and Devanagari are 0 inside the 500; voice text in
    # those scripts is an uncounted script_mismatch side pass, kept outside this file). An empty script is `fields`.
    not_latn = [n for n, r in rows if r["script"] and r["script"].lower() != "latn"]
    if not_latn:
        fails.append(("script", f"{len(not_latn)} row(s) whose script is not Latn (Arabic and Devanagari are 0 inside the 500; a "
                                f"script_mismatch side pass stays outside this file); lines {_lines(not_latn)}"))
    # Rule ai_share: other_ai rows are at most 30% of all rows.
    fails.extend(seal_ai_share(per.get("other_ai", 0), len(rows)))
    # Rule ai_checked: every other_ai row is human-checked (checked = y).
    unchecked = [n for n, r in rows if r["source"].lower() == "other_ai" and r["checked"].lower() != "y"]
    if unchecked:
        fails.append(("ai_checked", f"{len(unchecked)} other_ai row(s) without checked=y; lines {_lines(unchecked)}"))
    # Rule empty_sentence.
    blank = [n for n, r in rows if not r["sentence"]]
    if blank:
        fails.append(("empty_sentence", f"{len(blank)} row(s) with an empty sentence; lines {_lines(blank)}"))
    # Rule duplicate_sentence (hudhud_sets.fold, then case and white space folded; an empty sentence is not a duplicate).
    first, dup = {}, []
    for n, r in rows:
        if not r["sentence"]:
            continue
        k = _sentence_key(sets, r["sentence"])
        if k in first:
            dup.append((first[k], n))
        else:
            first[k] = n
    if dup:
        fails.append(("duplicate_sentence", f"{len(dup)} row(s) repeat an earlier sentence (line of the repeat, line of the first): "
                      + ", ".join(f"{b} / {a}" for a, b in dup[:20]) + (f", ... ({len(dup) - 20} more)" if len(dup) > 20 else "")))
    # Rule duplicate_id (checklist: no empty / duplicate id; an empty id is reported by `fields`).
    seen, dup_id = {}, []
    for n, r in rows:
        if r["id"] and r["id"] in seen:
            dup_id.append(n)
        seen.setdefault(r["id"], n)
    if dup_id:
        fails.append(("duplicate_id", f"{len(dup_id)} row(s) repeat an earlier id; lines {_lines(dup_id)}"))
    return fails


def seal_ai_share(ai_rows, total):
    """The 30% cap on AI-authored rows. [] or one ("ai_share", message) failure. Integer arithmetic (no float rounding)."""
    if total and ai_rows * 100 > SEAL_AI_MAX_PERCENT * total:
        return [("ai_share", f"other_ai rows are {ai_rows}/{total} = {100.0 * ai_rows / total:.1f}% of the file; the cap is "
                             f"{SEAL_AI_MAX_PERCENT}%")]
    return []


def seal_check(path):
    """--seal-check: validate a Test A file BEFORE sealing. (exit code, output lines). 0 = sealable, 1 = at least one failure
    (each listed), raises Refused (exit 2) for an unreadable file, a file inside the repository, a ragged row or a bad header."""
    refuse_inside_repo(path, "Test A file")  # the path as typed (inside_repo resolves it), then read_bytes checks the resolved path
    data = read_bytes(path, "Test A file")
    header, rows = read_table(path, (), "Test A file", data)
    sets = _load_sets()
    fails = seal_rules(header, rows, sets)
    out = [f"seal-check: Test A file sha256: {sha256(data)}", f"rows: {len(rows)}"]
    if fails:
        out.append(f"FAILURES ({len(fails)}):")
        out.extend(f"  FAIL {rule}: {msg}" for rule, msg in fails)
        out.append(f"RESULT: SEAL-CHECK FAIL ({len(fails)} failure(s)); do not seal")
        return 1, out
    out.append("all rules passed: required columns and fields, quota per source, language split in total and inside each source, "
               "every row Latn script, AI share, AI rows checked, no empty sentence, no duplicate sentence or id")
    out.append("NOT CHECKED HERE: card layout (50x10 or 100x5) and the per-card mix, the leak check against training "
               "(hudhud_sets.py --check --sealed --near-strict, run by the owner), the rights rows, the script_mismatch side pass "
               "(a separate, uncounted file)")
    out.append("RESULT: SEAL-CHECK PASS")
    return 0, out


USAGE = ("usage: python3 -I scripts/hudhud_testa_eval.py SEALED.tsv PREDICTIONS.tsv [--ignore-meaning] [--require-all-five] "
         "[--expect-sha256 HEX] [--access-log PATH/access.log] [--who NAME]\n"
         "       python3 -I scripts/hudhud_testa_eval.py --seal-check TESTA.tsv   (validate the file before sealing)")


def parse_args(argv):
    """(positionals, flags, options); options take a value as `--name VALUE` or `--name=VALUE`. None on a usage error."""
    args, flags, opts = [], set(), {}
    value_opts = ("--expect-sha256", "--access-log", "--who")
    i = 0
    while i < len(argv):
        a = argv[i]
        if a.startswith("--"):
            name, eq, val = a.partition("=")
            if name in value_opts:
                if not eq:
                    i += 1
                    if i >= len(argv):
                        return None
                    val = argv[i]
                if name in opts:
                    return None
                opts[name] = val
            elif a in ("--ignore-meaning", "--seal-check", "--require-all-five"):
                flags.add(a)
            else:
                return None
        else:
            args.append(a)
        i += 1
    if "--seal-check" in flags:  # one file, no other option
        return (args, flags, opts) if len(args) == 1 and not opts and flags == {"--seal-check"} else None
    return (args, flags, opts) if len(args) == 2 else None


def check_log_path(path, inputs):
    """Refuse a log path that is inside the repository, in a missing folder, not a plain file (a folder, /dev/null), named like a
    data file (.tsv/.txt, also through a link) or the same file as an input (also a hard link). The file need not exist yet."""
    refuse_inside_repo(path, "access log")
    p = Path(path).expanduser()
    if not p.parent.is_dir():
        raise Refused("access log: its folder does not exist")
    if p.is_dir():
        raise Refused("access log: the path is a folder")
    if p.exists() and not p.is_file():
        raise Refused("access log: the path is not a plain file")
    rp = p.resolve()
    if p.suffix.lower() in (".tsv", ".txt") or rp.suffix.lower() in (".tsv", ".txt"):
        raise Refused("access log: must not end in .tsv or .txt (the sealed-folder reader would take it for exam sentences); use access.log")
    for x in inputs:
        xp = Path(x).expanduser()
        if rp == xp.resolve() or (p.exists() and xp.exists() and os.path.samefile(p, xp)):
            raise Refused("access log: the path is one of the two input files")
    return p


def main(argv):
    parsed = parse_args(argv)
    if parsed is None:
        print(USAGE, file=sys.stderr)
        print("RESULT: NOT DECIDED (refused, exit 2)", file=sys.stderr)
        return 2
    args, flags, opts = parsed
    if "--seal-check" in flags:
        try:
            code, lines = seal_check(args[0])
        except Refused as e:
            print(f"hudhud_testa_eval: refused: {e}", file=sys.stderr)
            print("RESULT: NOT DECIDED (refused, exit 2)", file=sys.stderr)
            return 2
        except Exception as e:  # never a traceback (it could hold text)
            print(f"hudhud_testa_eval: refused: internal error ({type(e).__name__}); nothing was checked", file=sys.stderr)
            print("RESULT: NOT DECIDED (refused, exit 2)", file=sys.stderr)
            return 2
        print("\n".join(lines))
        return code
    state = {"sealed": "-", "preds": "-", "rows": "-"}
    log_path = None
    who = opts.get("--who", "owner")
    code, lines, status = 2, [], "NOT DECIDED"
    try:
        if not WHO_OK.fullmatch(who):
            raise Refused("--who must be 1-40 characters of letters, digits, _ . -")
        expect = opts.get("--expect-sha256")
        if expect is not None and not HEX64.fullmatch(expect):
            raise Refused("--expect-sha256 must be 64 hex characters")
        if "--access-log" in opts:
            log_path = check_log_path(opts["--access-log"], args)
        # Both paths are checked before either file is opened.
        refuse_inside_repo(args[0], "sealed file")
        refuse_inside_repo(args[1], "predictions file")
        sealed_bytes = read_bytes(args[0], "sealed file")
        state["sealed"] = sha256(sealed_bytes)
        pred_bytes = read_bytes(args[1], "predictions file")
        state["preds"] = sha256(pred_bytes)
        if expect is not None and expect.lower() != state["sealed"]:
            raise Refused(f"the sealed file's SHA-256 ({state['sealed']}) is not the expected one ({expect.lower()}): "
                          "a changed hash voids the run; nothing was scored")
        gold, have_expect, group_cols = load_gold(args[0], sealed_bytes)
        state["rows"] = str(len(gold))
        preds = load_predictions(args[1], pred_bytes)
        rows = score(gold, preds, "--ignore-meaning" in flags)
        body, bad, status = report(rows, have_expect, group_cols, "--require-all-five" in flags)
        lines = [f"sealed file sha256: {state['sealed']}", f"predictions file sha256: {state['preds']}"] + body
        code = 1 if bad else 0
    except Refused as e:
        lines, code, status = [], 2, "NOT DECIDED"
        refusal = str(e)
    except Exception as e:  # an unexpected failure is a refusal too, never a traceback (which could hold text) or exit 1 (= FAIL)
        lines, code, status = [], 2, "NOT DECIDED"
        refusal = f"internal error ({type(e).__name__}); nothing was scored"
    if log_path is not None:
        stamp = datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")
        entry = "\t".join((stamp, f"sealed={state['sealed']}", f"predictions={state['preds']}", f"rows={state['rows']}",
                           f"exit={code}", f"who={who}")) + "\n"
        try:
            with open(log_path, "a", encoding="utf-8") as fh:
                fh.write(entry)
        except OSError:
            print("hudhud_testa_eval: refused: the access log line could not be written (no run without its log line)",
                  file=sys.stderr)
            print("RESULT: NOT DECIDED (refused, exit 2)", file=sys.stderr)
            return 2
    if code == 2:
        print(f"hudhud_testa_eval: refused: {refusal}", file=sys.stderr)
        print("RESULT: NOT DECIDED (refused, exit 2)", file=sys.stderr)
        return 2
    print("\n".join(lines))
    print(f"RESULT: {status}")
    return code


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
