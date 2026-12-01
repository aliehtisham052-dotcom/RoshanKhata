#!/usr/bin/env python3
"""Engine outcomes -> the evaluator's PREDICTIONS.tsv (G0 gate report P0-5; docs/hudhud-gates-and-registry-01dec2026.md section 2,
the "exporter" that was missing; evaluator = scripts/hudhud_testa_eval.py). Runs on the owner's PC, no network.

    python3 -I scripts/hudhud_predictions.py OUTCOMES.tsv PREDICTIONS.tsv
        [--no-data money|none] [--error none] [--expect-sha256 HEX]

OUTCOMES.tsv  what the engine produced for each sealed row, ONE row per id, header row, columns taken BY NAME:
              required  id outcome           outcome = a Kotlin `HudhudCoordinator.Outcome`:
                                             ACCEPT CLARIFY SAFE_GUESS REFUSE DRAFT NO_DATA ERROR (any case)
              optional  meaning side amount person   (the reading the engine stood on; a missing column or an empty / "-" cell =
                                                      "not asserted")
                        why                          (the verdict's short reason code, e.g. side, no_record; id-like; never copied)
                        product                      (amendment 1 Dec 2026, D40: the item the reading stood on, the fixture's
                                                      canonical text; free text like person, up to 60 characters; kept only
                                                      on ACCEPT rows, as the other readings)
                        wrote role figure_shown      (outcome-side safety cells, D40 gates 4 and 5; PROPOSED contract, the
                                                      Kotlin exporter does not write them yet, docs/gate-metrics-30nov2026.md
                                                      section 7): wrote = YES / NO (the book changed while the sentence
                                                      was answered); role = OWNER / MANAGER / CASHIER / LOCKED (the session);
                                                      figure_shown = YES / NO (the answer carried an owner-only figure).
                                                      ASCII only, any case, no empty cell; role and figure_shown together or
                                                      not at all. They are kept on EVERY row, whatever the decision.
              Any other column is refused (so a `sentence` column, or a sentence under another name, cannot ride along). The
              file is meant to hold NO sentence: the engine writes outcomes and readings, never the exam text. The guard is
              the column whitelist plus the character rules below; the length caps (side 20, meaning 120, person 60
              characters) are sanity limits only and do NOT stop a short sentence typed into `meaning` or `person` (those
              two are free text, the engine is trusted not to put exam text there).
Characters:   in EVERY cell (header included) a control, invisible or format character is refused (Unicode categories Cc, Cf,
              Zl, Zp: DEL, U+0085, zero-width space, bidi marks, a BOM that is not the file's first character, U+2028/2029);
              only TAB between cells and a line end are allowed. id, outcome, why and side are ASCII-only (an outcome such as a
              long-s look-alike is refused, never folded); amount is ASCII digits only; meaning and person are written
              in NFC. Header names must be ASCII.
PREDICTIONS   header `id meaning side amount person decision` (what hudhud_testa_eval.py reads), then product, wrote, role,
              figure_shown in that order for those the input carried (an input without them gives the same bytes as before),
              rows sorted by id (plain string
              order, so the same input always gives the same bytes), "\\n" line ends, UTF-8, created new (mode 0600).

Amount:       ASCII digits; a comma only as a real group (1,500 / 12,34,567: groups of 3, or the lakh style 2,2,..,3), so
              0,5 and 5,0 are refused; one decimal point at most (500.5.5 is refused); at most 30 characters.
Mapping (proposal of docs/hudhud-gates-and-registry-01dec2026.md section 2, taken as written; only the two rows it leaves
NOT DECIDED need a flag):
    ACCEPT, DRAFT, SAFE_GUESS -> ACCEPT      (SAFE_GUESS is counted in the report: on a money entity it must not occur, C4 / D15)
    CLARIFY                   -> CLARIFY
    REFUSE                    -> REFUSE      (the evaluator reads it as NONE)
    NO_DATA                   -> NOT DECIDED: the run is refused unless `--no-data money` (ACCEPT when the reading carries a side or
                                 an amount, else NONE) or `--no-data none` (NONE) says which
    ERROR                     -> NOT DECIDED: the run is refused unless `--error none` (NONE) says so; the rows are then counted and
                                 the exit code is 1 while any ERROR row exists (the plan has no ERROR; on a fixture book it must be 0)
                                 OWNER DECISION (open): NONE scores as correct wherever the gold is NONE and an ERROR then leaves
                                 no trace in PREDICTIONS.tsv; so `--error none` prints a loud WARNING with the count on stderr
                                 and the run exits 1. The default stays: refuse. Whether to keep it, or to write ERROR rows some
                                 other way, is the owner's to decide.
                                 OWNER DECISION (open): under `--no-data money` a NO_DATA row that carries ONLY a person (and/or
                                 a meaning) maps to NONE: the rule looks at side and amount alone, because a name is not money.
Only an ACCEPT row keeps its meaning / side / amount / person; on every other decision the cells are written as "-" (a question
back or a refusal asserts nothing; the evaluator would ignore them anyway, this keeps a chip or a candidate from being read as an
answer). Values are checked for shape (side letters / _ / - / space up to 20; amount digits with , and one decimal part up to 30;
person up to 60 characters; meaning up to 120) and a value that fails is refused without being echoed.

What it prints (counts only; NEVER a meaning, a person, an amount or an id's text beyond the id of a refusal that passed the id
check): SHA-256 of OUTCOMES.tsv and of PREDICTIONS.tsv, rows, rows per outcome, rows per decision, SAFE_GUESS count (and how many of
those carry a side, amount or person: registry item R4), how many
entity cells were dropped on non-ACCEPT rows, the NO_DATA treatment, the ERROR count.
Exit 0 = converted (no ERROR row); exit 1 = converted, at least one ERROR row (the file IS written; a fixture book must give 0);
exit 2 = refused, nothing written (bad input, hash mismatch, a path inside the git repository, an existing output file, a column
outside the list, a NOT DECIDED outcome without its flag). The last line is `RESULT: CONVERTED`,
`RESULT: CONVERTED WITH ERROR ROWS` (exit 1) or `RESULT: NOT CONVERTED (refused, exit 2)` on stderr.

Custody, same as the evaluator (D12 / D32): both paths must be outside every git repository; OUTCOMES.tsv must have one hard
link; the output is never overwritten (an existing file, or a link of any kind, even a dangling one, at that name is refused;
the last path component is never followed); `--expect-sha256` = the hash of OUTCOMES.tsv you recorded when the run finished, a different
hash refuses. Before writing, the output is read back through the evaluator's own loader (hudhud_testa_eval.load_predictions):
if the evaluator would refuse it, nothing is written.

Tests: scripts/test_hudhud_predictions.py (invented rows only).
"""
import importlib.util
import os
import re
import sys
import unicodedata
from collections import OrderedDict
from pathlib import Path


def _load_evaluator():
    """scripts/hudhud_testa_eval.py by path (a `python3 -I` run does not put scripts/ on sys.path): one reader, one set of rules."""
    path = Path(__file__).resolve().parent / "hudhud_testa_eval.py"
    spec = importlib.util.spec_from_file_location("hudhud_testa_eval", path)
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


ev = _load_evaluator()
Refused = ev.Refused

REQUIRED = ("id", "outcome")
OPTIONAL = ("meaning", "side", "amount", "person", "product", "why", "wrote", "role", "figure_shown")
ENTITIES = ("meaning", "side", "amount", "person")  # product joins them only when the input has a product column
SAFETY = ev.SAFETY_COLUMNS  # wrote, role, figure_shown: outcome-side, kept on EVERY row (a question back can leak or write too)
OUTCOMES = ("ACCEPT", "CLARIFY", "SAFE_GUESS", "REFUSE", "DRAFT", "NO_DATA", "ERROR")  # HudhudCoordinator.Outcome, in its order
OUTCOME_TO_DECISION = {"ACCEPT": "ACCEPT", "DRAFT": "ACCEPT", "SAFE_GUESS": "ACCEPT", "CLARIFY": "CLARIFY", "REFUSE": "REFUSE"}
OUT_HEADER = ("id", "meaning", "side", "amount", "person", "decision")  # the evaluator's PRED_REQUIRED, in this order
SIDE_OK = re.compile(r"[A-Za-z_\- ]+")
_DIGITS = r"(?:[0-9]+|[0-9]{1,3}(?:,[0-9]{3})+|[0-9]{1,2}(?:,[0-9]{2})*,[0-9]{3})"  # plain, 3-groups, or lakh groups
AMOUNT_OK = re.compile(_DIGITS + r"(?:\.[0-9]{1,10})?")
AMOUNT_MAX = 30
SIDE_MAX = 20
MAX_LEN = {"meaning": 120, "person": 60, "product": 60}
FORBIDDEN_CATEGORIES = ("Cc", "Cf", "Zl", "Zp")
USAGE = ("usage: python3 -I scripts/hudhud_predictions.py OUTCOMES.tsv PREDICTIONS.tsv "
         "[--no-data money|none] [--error none] [--expect-sha256 HEX]")


def _empty(value):
    return ev.fold(value) in ev.EMPTY


def scan_characters(data):
    """Refuse a control, invisible or format character anywhere in the file (the cells are stripped by the reader, which would
    quietly drop U+2028 / U+0085 at a cell's edge, so this runs on the raw text first). Names the line and the category only."""
    try:
        text = data.decode("utf-8-sig")
    except UnicodeDecodeError:
        return  # the table reader refuses it with its own message
    text = text.replace("\r\n", "\n")
    if text.endswith("\r"):
        text = text[:-1]
    line = 1
    for ch in text:
        if ch == "\n":
            line += 1
        elif ch != "\t":
            cat = unicodedata.category(ch)
            if cat in FORBIDDEN_CATEGORIES:
                raise Refused(f"outcomes file:{line}: a control, invisible or format character (category {cat}) is not allowed")


def _check_value(field, value, n):
    """A reading cell is checked for shape; a failure names the field and the line, never the value."""
    if _empty(value):
        return ""
    if field in ("meaning", "person", "product"):
        value = unicodedata.normalize("NFC", value)
    if field in ("side", "person", "product") and ev.fold(value) == "?":
        # "?" is the gold's unsure mark, never an engine reading; passed through, ? == ? would read as a match (review M1)
        raise Refused(f"outcomes file:{n}: {field} is ? (the gold's unsure mark); the engine writes - when it asserts nothing")
    if field == "side" and not (SIDE_OK.fullmatch(value) and len(value) <= SIDE_MAX):
        raise Refused(f"outcomes file:{n}: side is not ASCII letters / _ / - / space up to {SIDE_MAX} characters")
    if field == "amount" and not (AMOUNT_OK.fullmatch(value) and len(value) <= AMOUNT_MAX):
        raise Refused(f"outcomes file:{n}: amount is not ASCII digits (commas only as real groups, one decimal point at most)")
    if field in MAX_LEN and len(value) > MAX_LEN[field]:
        raise Refused(f"outcomes file:{n}: {field} is longer than {MAX_LEN[field]} characters")
    return value


def load_outcomes(data):
    """(rows, line numbers by id) from the bytes of OUTCOMES.tsv. A row is a dict with id, outcome and the four entity values."""
    # read_table checks the required columns, duplicate header names, ragged rows, UTF-8, empty file; it echoes only known names.
    scan_characters(data)
    header, table = ev.read_table(None, REQUIRED, "outcomes file", data)
    if not all(c.isascii() for c in header):
        raise Refused("outcomes file: a header name is not ASCII; the names are not echoed")
    extra = [c for c in header if c not in REQUIRED + OPTIONAL]
    if extra:
        raise Refused(f"outcomes file: {len(extra)} column(s) outside the list (id, outcome, meaning, side, amount, person, "
                      "product, why, wrote, role, figure_shown); their names are not echoed")
    if ("role" in header) != ("figure_shown" in header):
        raise Refused("outcomes file: role and figure_shown come together (a permission leak needs both)")
    entities = ENTITIES + (("product",) if "product" in header else ())
    safety = [c for c in SAFETY if c in header]
    rows, seen = [], {}
    for n, r in table:
        rid = r["id"]
        if not rid:
            raise Refused(f"outcomes file:{n}: empty id")
        if not ev.ID_LIKE.fullmatch(rid):
            raise Refused(f"outcomes file:{n}: id is not an id-like value (letters, digits, _ . -, up to 20); it is not echoed")
        if rid in seen:
            raise Refused(f"outcomes file:{n}: duplicate id {rid}")
        seen[rid] = n
        outcome = r["outcome"].strip()
        outcome = outcome.upper() if outcome.isascii() else ""  # a look-alike letter is refused, never folded to a valid one
        if outcome not in OUTCOMES:
            raise Refused(f"outcomes file:{n}: unknown outcome (id {rid}); use one of {', '.join(OUTCOMES)}")
        why = r.get("why", "")
        if why and not ev.ID_LIKE.fullmatch(why):
            raise Refused(f"outcomes file:{n}: why is not an id-like reason code (id {rid})")
        row = {"id": rid, "outcome": outcome, "n": n, "product": ""}
        for f in entities:
            row[f] = _check_value(f, r.get(f, ""), n)
        for c in safety:
            v = r[c].strip()
            v = v.upper() if v.isascii() else ""  # a look-alike letter is refused, never folded to a valid one
            allowed = ev.ROLES if c == "role" else ev.YES_NO
            if v not in allowed:
                raise Refused(f"outcomes file:{n}: {c} must be one of {', '.join(allowed)} (id {rid}); the value is not echoed")
            row[c] = v
        rows.append(row)
    if not rows:
        raise Refused("outcomes file: no rows")
    return Rows(rows, ("product",) * ("product" in header) + tuple(safety))


class Rows(list):
    """A list of rows (or output rows) that remembers which optional columns travel: `extra` = product and the safety columns
    present in the input, in OPTIONAL's order. An input without them gives the evaluator's six columns, byte for byte as before."""

    def __init__(self, rows=(), extra=()):
        super().__init__(rows)
        self.extra = tuple(extra)

    @property
    def header(self):
        return OUT_HEADER + self.extra


def decide(row, no_data, error):
    """The evaluator decision of one row: ACCEPT / CLARIFY / REFUSE / NONE. Raises Refused for a NOT DECIDED outcome without its flag
    (the caller has already counted them, so this is only the last guard)."""
    o = row["outcome"]
    if o in OUTCOME_TO_DECISION:
        return OUTCOME_TO_DECISION[o]
    if o == "NO_DATA":
        if no_data == "none":
            return "NONE"
        if no_data == "money":
            return "ACCEPT" if (row["side"] or row["amount"]) else "NONE"
        raise Refused("NO_DATA outcome without --no-data")
    if o == "ERROR":
        if error == "none":
            return "NONE"
        raise Refused("ERROR outcome without --error")
    raise Refused("unknown outcome")


def convert(rows, no_data=None, error=None):
    """(output rows, counts). Output rows are sorted by id; an entity cell survives only on an ACCEPT row."""
    counts = OrderedDict([("outcome", OrderedDict((o, 0) for o in OUTCOMES)),
                          ("decision", OrderedDict((d, 0) for d in ("ACCEPT", "CLARIFY", "REFUSE", "NONE"))),
                          ("dropped_cells", 0), ("safe_guess", 0), ("safe_guess_entities", 0), ("error", 0), ("no_data", 0)])
    for r in rows:
        counts["outcome"][r["outcome"]] += 1
    counts["safe_guess"] = counts["outcome"]["SAFE_GUESS"]
    counts["safe_guess_entities"] = sum(1 for r in rows if r["outcome"] == "SAFE_GUESS"
                                        and (r["side"] or r["amount"] or r["person"] or r.get("product")))
    counts["error"] = counts["outcome"]["ERROR"]
    counts["no_data"] = counts["outcome"]["NO_DATA"]
    if counts["no_data"] and no_data is None:
        raise Refused(f"{counts['no_data']} row(s) have outcome NO_DATA, whose mapping is NOT DECIDED in the gates doc: "
                      "say which with --no-data money (ACCEPT when a side or an amount is carried, else NONE) or --no-data none")
    if counts["error"] and error is None:
        raise Refused(f"{counts['error']} row(s) have outcome ERROR, whose mapping is NOT DECIDED in the gates doc: "
                      "say so with --error none (they are counted and the exit code stays 1)")
    extra = getattr(rows, "extra", ())
    out = Rows(extra=extra)
    for r in sorted(rows, key=lambda x: x["id"]):
        dec = decide(r, no_data, error)
        counts["decision"][dec] += 1
        cells = {}
        for f in ENTITIES + (("product",) if "product" in extra else ()):
            if dec == "ACCEPT":
                cells[f] = r[f] or "-"
            else:
                cells[f] = "-"
                if r[f]:
                    counts["dropped_cells"] += 1
        out.append((r["id"], cells["meaning"], cells["side"], cells["amount"], cells["person"], dec)
                   + tuple(cells["product"] if c == "product" else r[c] for c in extra))
    for c in ("wrote", "role", "figure_shown"):
        counts[c] = OrderedDict((v, sum(1 for r in rows if r.get(c) == v)) for v in (ev.ROLES if c == "role" else ev.YES_NO)) \
            if c in extra else None
    return out, counts


def render(out_rows):
    lines = ["\t".join(getattr(out_rows, "header", OUT_HEADER))] + ["\t".join(r) for r in out_rows]
    return ("\n".join(lines) + "\n").encode("utf-8")


def verify_with_evaluator(out_bytes, out_rows):
    """The output must load through the evaluator's own reader and say what we meant (ids, decisions, kept entities)."""
    preds = ev.load_predictions(None, data=out_bytes)
    if list(preds) != [r[0] for r in out_rows]:
        raise Refused("self-check: the evaluator reads other ids than were written; nothing written")
    header = getattr(out_rows, "header", OUT_HEADER)
    for cells in out_rows:
        c = dict(zip(header, cells))
        p = preds[c["id"]]
        if p["decision"] != ev.DECISIONS[c["decision"]]:
            raise Refused("self-check: the evaluator reads another decision than was written; nothing written")
        for f in ("meaning", "side", "amount", "person") + (("product",) if "product" in c else ()):
            if p[f] != ev.entity("person" if f == "product" else f, c[f]):
                raise Refused("self-check: the evaluator reads another reading than was written; nothing written")
        for f in SAFETY:
            if p[f] != c.get(f):
                raise Refused("self-check: the evaluator reads another safety cell than was written; nothing written")


def write_new(path, data):
    """Create the output as a NEW regular file: the folder is resolved, the last component never is, and anything already at
    that name (a file, a link, a dangling link) is refused; mode 0600."""
    raw = Path(path).expanduser()
    if raw.name in ("", ".", ".."):
        raise Refused("predictions file: not a file name")
    parent = raw.parent.resolve()
    if not parent.is_dir():
        raise Refused("predictions file: its folder does not exist")
    target = parent / raw.name
    ev.refuse_inside_repo(target, "predictions file")
    if os.path.lexists(target):
        raise Refused("predictions file: it already exists (never overwritten; a link is not followed); choose a new name")
    try:
        fd = os.open(target, os.O_WRONLY | os.O_CREAT | os.O_EXCL | getattr(os, "O_NOFOLLOW", 0), 0o600)
    except FileExistsError:
        raise Refused("predictions file: it already exists (never overwritten; a link is not followed); choose a new name") from None
    except OSError:
        raise Refused("predictions file: cannot be created") from None
    try:
        with os.fdopen(fd, "wb") as fh:
            fh.write(data)
    except OSError:
        try:
            os.unlink(target)
        except OSError:
            pass
        raise Refused("predictions file: could not be written; the partial file was removed") from None


def parse_args(argv):
    """(positionals, options) or None on a usage error. Options take a value as `--name VALUE` or `--name=VALUE`, once each."""
    args, opts = [], {}
    value_opts = ("--no-data", "--error", "--expect-sha256")
    i = 0
    while i < len(argv):
        a = argv[i]
        if a.startswith("--"):
            name, eq, val = a.partition("=")
            if name not in value_opts:
                return None
            if not eq:
                i += 1
                if i >= len(argv):
                    return None
                val = argv[i]
            if name in opts:
                return None
            opts[name] = val
        else:
            args.append(a)
        i += 1
    return (args, opts) if len(args) == 2 else None


def main(argv):
    parsed = parse_args(argv)
    if parsed is None:
        print(USAGE, file=sys.stderr)
        print("RESULT: NOT CONVERTED (refused, exit 2)", file=sys.stderr)
        return 2
    args, opts = parsed
    try:
        no_data = opts.get("--no-data")
        if no_data is not None and no_data not in ("money", "none"):
            raise Refused("--no-data must be money or none")
        error = opts.get("--error")
        if error is not None and error != "none":
            raise Refused("--error must be none")
        expect = opts.get("--expect-sha256")
        if expect is not None and not ev.HEX64.fullmatch(expect):
            raise Refused("--expect-sha256 must be 64 hex characters")
        # Both paths are checked before the input is opened; the output is created last, only when everything passed.
        ev.refuse_inside_repo(args[0], "outcomes file")
        ev.refuse_inside_repo(args[1], "predictions file")
        in_bytes = ev.read_bytes(args[0], "outcomes file")
        in_hash = ev.sha256(in_bytes)
        if expect is not None and expect.lower() != in_hash:
            raise Refused(f"the outcomes file's SHA-256 ({in_hash}) is not the expected one ({expect.lower()}): nothing was converted")
        rows = load_outcomes(in_bytes)
        out_rows, counts = convert(rows, no_data, error)
        out_bytes = render(out_rows)
        verify_with_evaluator(out_bytes, out_rows)
        write_new(args[1], out_bytes)
    except Refused as e:
        print(f"hudhud_predictions: refused: {e}", file=sys.stderr)
        print("RESULT: NOT CONVERTED (refused, exit 2)", file=sys.stderr)
        return 2
    except Exception as e:  # never a traceback (it could hold a reading); an unexpected failure is a refusal, nothing written
        print(f"hudhud_predictions: refused: internal error ({type(e).__name__}); nothing was converted", file=sys.stderr)
        print("RESULT: NOT CONVERTED (refused, exit 2)", file=sys.stderr)
        return 2
    lines = [f"outcomes file sha256: {in_hash}", f"predictions file sha256: {ev.sha256(out_bytes)}", f"rows: {len(rows)}",
             "rows per outcome: " + ", ".join(f"{o} {n}" for o, n in counts["outcome"].items()),
             "rows per decision: " + ", ".join(f"{d} {n}" for d, n in counts["decision"].items()),
             f"SAFE_GUESS rows (read as ACCEPT; on a money entity this must not occur): {counts['safe_guess']}",
             f"SAFE_GUESS rows carrying a side, amount or person: {counts['safe_guess_entities']}"
             + (" (or a product)" if "product" in getattr(rows, "extra", ()) else ""),
             f"entity cells dropped on rows that do not ACCEPT: {counts['dropped_cells']}",
             f"NO_DATA rows: {counts['no_data']} (treatment: {no_data or 'none present, not needed'})",
             f"ERROR rows: {counts['error']} (treatment: {'NONE' if counts['error'] else 'none present'}; a fixture book must give 0)"]
    for c in SAFETY:
        if counts.get(c) is not None:
            lines.append(f"{c} column (kept on every row): " + ", ".join(f"{v} {k}" for v, k in counts[c].items()))
    print("\n".join(lines))
    if counts["error"]:
        print(f"WARNING: {counts['error']} engine ERROR row(s) were written as NONE (--error none). NONE scores as correct wherever "
              "the gold is NONE, and PREDICTIONS.tsv holds no trace of the error: do not read this file's score as a clean run.",
              file=sys.stderr)
        print("RESULT: CONVERTED WITH ERROR ROWS")
        return 1
    print("RESULT: CONVERTED")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
