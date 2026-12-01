#!/usr/bin/env python3
"""Token-fragmentation REPORT (K2 design section 12.3, test T24).

Given a TSV of rows and a tokenizer, print how finely the tokenizer cuts the rows:

  * pieces per word (mean and p95) for all rows, by language, by clean-versus-noisy, and by both together;
  * the share of rows where an amount or a {NAME} slot splits into MIN_PIECES or more pieces
    (--min-pieces, default 4; 4 is a first guess, not a threshold).

REPORT only. The exit code never depends on a ratio. The script never prints a sentence, a word or a name from the
rows: only counts, means, p95 values and shares. Rows may later be sealed-like, so a path is refused (every input and output path: the TSV, the
tokenizer and --json) when ANY component of it, a directory or the file name, as given, after realpath, or as the
target of a symlink, names a protected set by scripts/hudhud_paths.py's one rule: `sealed`, `reserve` or `situations` as a
case-insensitive substring, or `test-a` as a name (Sealed_TestA/rows.tsv, test-a-reserve/reserve.tsv,
test-a-situations-50.tsv, Test_A/), after full-width, zero-width and look-alike letters are folded (seaIed with a capital i).

TSV columns are read by header name:
  text        required. The row's sentence.
  language    optional. One of ur-Latn, en, ur, sd, ar, fa, hi, bn, id, all (any case). Empty means group "(none)".
              Anything else is shown as "(other)", so that a sentence (even one word) put in this column by
              mistake is never echoed.
  noisy       optional. 1/true/yes = noisy, 0/false/no/empty = clean. Column absent = group "unlabelled".
  amount      optional. The amount as written in `text` (digits or number words). Looked up in `text` as a whole
              word or word sequence, ignoring case; the pieces of that span are counted.
  has_name    optional. 1 when the row carries a {NAME} slot.
  name        optional extra. The name as written in `text`; it lets the name span be found. Without it the
              literal text `{NAME}` inside `text` is the span.

Definitions (fixed here so a number can be reproduced by hand):
  * A word is a whitespace-separated piece of `text`. Each word is tokenised ALONE, without special tokens, and its
    pieces counted. "Pieces per word, mean" = total pieces / total words of the group (pooled over all words).
  * p95 = nearest rank on the per-word piece counts: sort ascending, take the value at rank ceil(0.95 * n)
    (1-based). One value: that value. Two values: the larger. No values: n/a.
  * An amount (or name) span is tokenised alone, its words added up. A row "splits" when pieces >= MIN_PIECES.
    Share = split rows / rows where the span was found. Rows where the column promised a span but it was not
    found in `text` are counted separately ("not found") and are NOT in the share's denominator.
  * Tokenising a word alone is not identical to tokenising it inside a sentence (a SentencePiece tokenizer adds
    a leading-space piece to the isolated word); the report is for comparing tokenizers, not an exact replay.

Tokenizer sources: --tokenizer chars (one piece per character), --tokenizer words (one piece per word; for fixtures),
or --tokenizer-json PATH (a Hugging Face tokenizer.json, needs the optional `tokenizers` package).

    python3 -I scripts/hudhud_token_report.py --tsv rows.tsv --tokenizer chars [--min-pieces 4] [--json out.json]
    python3 -I scripts/hudhud_token_report.py --tsv rows.tsv --tokenizer-json tokenizer.json
    python3 -I scripts/hudhud_token_report.py --self-test
"""
import argparse
import contextlib
import csv
import io
import json
import re
import sys
import importlib.util
import tempfile
from pathlib import Path


def _paths():
    spec = importlib.util.spec_from_file_location("hudhud_paths", Path(__file__).resolve().parent / "hudhud_paths.py")
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


PATHS = _paths()

LANGUAGE_LABELS = {x.lower(): x for x in ("ur-Latn", "en", "ur", "sd", "ar", "fa", "hi", "bn", "id", "all")}
NAME_SLOT = "{NAME}"
TRUE_WORDS = {"1", "true", "yes", "y"}
FALSE_WORDS = {"0", "false", "no", "n", ""}


# ---------------------------------------------------------------- paths


def refuse_if_sealed(path_text, role):
    """Raise SystemExit(2) when the path names a protected set (scripts/hudhud_paths.protected_path_problem: any component, as
    given, after realpath or as a symlink's target, read even when it dangles). The path is never printed."""
    why = PATHS.protected_path_problem(path_text)
    if why:
        raise SystemExit("REFUSED: %s path: %s." % (role, why))


# ---------------------------------------------------------------- tokenizers


class CharsTokenizer:
    name = "chars"

    def counts(self, words):
        return [len(w) for w in words]


class WordsTokenizer:
    name = "words"

    def counts(self, words):
        return [1 for _ in words]


class JsonTokenizer:
    def __init__(self, tok):
        self._tok = tok
        self.name = "tokenizer-json"

    def counts(self, words):
        if not words:
            return []
        return [len(e.ids) for e in self._tok.encode_batch(words, add_special_tokens=False)]


def import_tokenizers():
    """The optional package, or None. Kept in a function so the self-test can simulate it being absent."""
    try:
        import tokenizers  # noqa: PLC0415 (guarded optional import)
        return tokenizers
    except ImportError:
        return None


def load_tokenizer(kind, json_path):
    if json_path is not None:
        refuse_if_sealed(json_path, "tokenizer-json")
        mod = import_tokenizers()
        if mod is None:
            raise SystemExit(
                "The optional 'tokenizers' package is not installed, so --tokenizer-json cannot be used here. "
                "Install it with `pip install tokenizers` on the PC, or use --tokenizer chars / words.")
        try:
            return JsonTokenizer(mod.Tokenizer.from_file(str(json_path)))
        except Exception as exc:  # the library's own error types vary
            raise SystemExit("Could not load the tokenizer file (%s)." % type(exc).__name__)
    if kind == "chars":
        return CharsTokenizer()
    if kind == "words":
        return WordsTokenizer()
    raise SystemExit("Choose a tokenizer: --tokenizer chars, --tokenizer words or --tokenizer-json PATH.")


# ---------------------------------------------------------------- statistics


def p95(values):
    """Nearest rank: sorted ascending, value at 1-based rank ceil(0.95 * n). None for no values."""
    n = len(values)
    if n == 0:
        return None
    rank = -((-95 * n) // 100)  # ceil(95 * n / 100) in integers
    return sorted(values)[rank - 1]


def safe_label(raw):
    raw = (raw or "").strip()
    if raw == "":
        return "(none)"
    return LANGUAGE_LABELS.get(raw.lower(), "(other)")


def parse_noisy(raw, has_column):
    if not has_column:
        return "unlabelled"
    v = (raw or "").strip().lower()
    if v in TRUE_WORDS:
        return "noisy"
    if v in FALSE_WORDS:
        return "clean"
    return "unknown"


def find_span(text, span):
    """True when `span` occurs in `text` as whole word(s), ignoring case."""
    if not span:
        return False
    pat = r"(?<!\w)" + re.escape(span.strip()) + r"(?!\w)"
    return re.search(pat, text, re.IGNORECASE) is not None


def span_pieces(tokenizer, span):
    return sum(tokenizer.counts(span.split()))


class Group:
    def __init__(self):
        self.rows = 0
        self.words = 0
        self.pieces = 0
        self.per_word = []

    def add(self, counts):
        self.rows += 1
        self.words += len(counts)
        self.pieces += sum(counts)
        self.per_word.extend(counts)

    def summary(self):
        return {
            "rows": self.rows,
            "words": self.words,
            "pieces": self.pieces,
            "mean_pieces_per_word": (self.pieces / self.words) if self.words else None,
            "p95_pieces_per_word": p95(self.per_word),
        }


def compute_report(rows, tokenizer, min_pieces=4, columns=()):
    """rows: iterable of dicts (header name -> string). Returns a JSON-ready dict with counts and numbers only."""
    cols = set(columns) if columns else set()
    for r in rows_cols_hint(rows):
        cols |= set(r.keys())
    has_noisy = "noisy" in cols
    groups = {}

    def grp(kind, label):
        return groups.setdefault((kind, label), Group())

    n_rows = n_empty = 0
    amount = {"rows_with_amount": 0, "found": 0, "not_found": 0, "split": 0}
    name = {"rows_with_name": 0, "found": 0, "not_found": 0, "split": 0}
    any_found = any_split = 0
    for r in rows:
        text = (r.get("text") or "").strip()
        if text == "":
            n_empty += 1
            continue
        n_rows += 1
        counts = tokenizer.counts(text.split())
        lang = safe_label(r.get("language"))
        noisy = parse_noisy(r.get("noisy"), has_noisy)
        grp("all", "all").add(counts)
        grp("language", lang).add(counts)
        grp("noisy", noisy).add(counts)
        grp("language+noisy", "%s | %s" % (lang, noisy)).add(counts)

        found_here = split_here = False
        amt = (r.get("amount") or "").strip()
        if amt:
            amount["rows_with_amount"] += 1
            if find_span(text, amt):
                amount["found"] += 1
                found_here = True
                if span_pieces(tokenizer, amt) >= min_pieces:
                    amount["split"] += 1
                    split_here = True
            else:
                amount["not_found"] += 1
        nm = (r.get("name") or "").strip()
        promised = (r.get("has_name") or "").strip().lower() in TRUE_WORDS or nm != "" or NAME_SLOT in text
        if promised:
            name["rows_with_name"] += 1
            span = nm if (nm and find_span(text, nm)) else (NAME_SLOT if NAME_SLOT in text else "")
            if span:
                name["found"] += 1
                found_here = True
                if span_pieces(tokenizer, span) >= min_pieces:
                    name["split"] += 1
                    split_here = True
            else:
                name["not_found"] += 1
        if found_here:
            any_found += 1
            any_split += 1 if split_here else 0

    def share(split, found):
        return (split / found) if found else None

    amount["share"] = share(amount["split"], amount["found"])
    name["share"] = share(name["split"], name["found"])
    return {
        "tokenizer": tokenizer.name,
        "min_pieces": min_pieces,
        "rows": n_rows,
        "empty_text_rows_skipped": n_empty,
        "p95_definition": "nearest rank on per-word piece counts: value at 1-based rank ceil(0.95*n) of the sorted list",
        "groups": {
            kind: {label: g.summary() for label, g in sorted(
                ((lab, g) for (k, lab), g in groups.items() if k == kind), key=lambda t: t[0])}
            for kind in ("all", "language", "noisy", "language+noisy")
        },
        "amount": amount,
        "name": name,
        "any_span": {"found_rows": any_found, "split_rows": any_split, "share": share(any_split, any_found)},
    }


def rows_cols_hint(rows):
    """Rows come in as a list; return it unchanged (kept so column detection works on list inputs)."""
    return rows if isinstance(rows, list) else []


# ---------------------------------------------------------------- input and output


def read_tsv(path):
    refuse_if_sealed(path, "TSV")
    csv.field_size_limit(1 << 24)
    try:
        fh = open(path, "r", encoding="utf-8-sig", newline="")
    except OSError as exc:
        raise SystemExit("Could not open the TSV (%s)." % type(exc).__name__)
    with fh:
        reader = csv.DictReader(fh, delimiter="\t", quoting=csv.QUOTE_NONE)
        header = reader.fieldnames or []
        if "text" not in header:
            raise SystemExit("The TSV needs a header row with a column named 'text'.")
        rows = []
        for row in reader:
            rows.append({k: (v if v is not None else "") for k, v in row.items() if k is not None})
    return rows, header


def fmt_num(x, digits=3):
    return "n/a" if x is None else ("%.*f" % (digits, x))


def render_text(rep):
    out = []
    out.append("TOKEN FRAGMENTATION REPORT (report only; no threshold; no sentence is printed)")
    out.append("tokenizer: %s | min pieces for a split: %d | rows: %d | empty-text rows skipped: %d" % (
        rep["tokenizer"], rep["min_pieces"], rep["rows"], rep["empty_text_rows_skipped"]))
    out.append("p95: " + rep["p95_definition"])
    titles = {"all": "ALL ROWS", "language": "BY LANGUAGE", "noisy": "BY CLEAN VERSUS NOISY",
              "language+noisy": "BY LANGUAGE AND NOISE"}
    for kind in ("all", "language", "noisy", "language+noisy"):
        out.append("")
        out.append(titles[kind] + "  (pieces per word)")
        out.append("  %-28s %7s %8s %8s %6s" % ("group", "rows", "words", "mean", "p95"))
        for label, s in rep["groups"][kind].items():
            out.append("  %-28s %7d %8d %8s %6s" % (
                label, s["rows"], s["words"], fmt_num(s["mean_pieces_per_word"]),
                "n/a" if s["p95_pieces_per_word"] is None else str(s["p95_pieces_per_word"])))
    out.append("")
    out.append("SPLIT SHARE (a span of %d or more pieces)" % rep["min_pieces"])
    a, n, y = rep["amount"], rep["name"], rep["any_span"]
    out.append("  amount: %d of %d found rows split (share %s); rows with an amount column value %d, not found in text %d" % (
        a["split"], a["found"], fmt_num(a["share"]), a["rows_with_amount"], a["not_found"]))
    out.append("  {NAME}: %d of %d found rows split (share %s); rows with a name slot %d, not found in text %d" % (
        n["split"], n["found"], fmt_num(n["share"]), n["rows_with_name"], n["not_found"]))
    out.append("  either: %d of %d rows with a found span split (share %s)" % (
        y["split_rows"], y["found_rows"], fmt_num(y["share"])))
    return "\n".join(out)


def run(tsv, tokenizer_kind, tokenizer_json, min_pieces, json_out):
    if min_pieces < 1:
        raise SystemExit("--min-pieces must be 1 or more.")
    if json_out is not None:
        refuse_if_sealed(json_out, "JSON output")
    tok = load_tokenizer(tokenizer_kind, tokenizer_json)
    rows, header = read_tsv(tsv)
    rep = compute_report(rows, tok, min_pieces=min_pieces, columns=header)
    print(render_text(rep))
    if json_out is not None:
        try:
            Path(json_out).write_text(json.dumps(rep, indent=2, sort_keys=True, ensure_ascii=True) + "\n", encoding="utf-8")
        except OSError as exc:
            raise SystemExit("Could not write the JSON output (%s)." % type(exc).__name__)
        print("\nJSON written to the --json path.")
    return 0


# ---------------------------------------------------------------- self-test (T24)

FIXTURE_ROWS = [
    # text, language, noisy, amount, has_name, name
    ("zaid ne 5000 diye", "ur-Latn", "0", "5000", "1", "zaid"),
    ("{NAME} ko 250 do", "ur-Latn", "1", "250", "1", ""),
    ("paid in full", "en", "0", "", "0", ""),
    ("salam", "en", "1", "", "0", ""),
    ("qx zv", "", "0", "", "", ""),
]
FIXTURE_HEADER = ["text", "language", "noisy", "amount", "has_name", "name"]


def write_fixture(path, rows=FIXTURE_ROWS, header=FIXTURE_HEADER):
    lines = ["\t".join(header)] + ["\t".join(r) for r in rows]
    Path(path).write_text("\n".join(lines) + "\n", encoding="utf-8")


def self_test():
    failures = []

    def check(label, ok, detail=""):
        print("%s %s%s" % ("PASS" if ok else "FAIL", label, ("  " + detail) if (detail and not ok) else ""))
        if not ok:
            failures.append(label)

    def close(a, b):
        return a is not None and abs(a - b) < 1e-9

    chars, words = CharsTokenizer(), WordsTokenizer()
    fixture = [dict(zip(FIXTURE_HEADER, r)) for r in FIXTURE_ROWS]

    # p95 definition, edges
    check("p95 empty -> None", p95([]) is None)
    check("p95 one row -> that value", p95([7]) == 7)
    check("p95 two rows -> the larger", p95([9, 1]) == 9)
    check("p95 20 values 1..20 -> rank 19", p95(list(range(1, 21))) == 19)
    check("p95 21 values 1..21 -> rank 20", p95(list(range(1, 22))) == 20)
    check("p95 100 values 1..100 -> 95", p95(list(range(100, 0, -1))) == 95)
    check("p95 ignores input order", p95([3, 1, 2]) == 3)

    # hand-computed numbers, chars tokenizer (pieces per word = characters per word)
    rep = compute_report(fixture, chars, 4, FIXTURE_HEADER)
    g = rep["groups"]
    check("chars: row count", rep["rows"] == 5)
    check("chars all: 14 words, 46 pieces, mean 46/14",
          g["all"]["all"]["words"] == 14 and g["all"]["all"]["pieces"] == 46
          and close(g["all"]["all"]["mean_pieces_per_word"], 46 / 14))
    check("chars all: p95 6", g["all"]["all"]["p95_pieces_per_word"] == 6)
    check("chars ur-Latn: 8 words, 27 pieces, mean 3.375, p95 6",
          close(g["language"]["ur-Latn"]["mean_pieces_per_word"], 3.375)
          and g["language"]["ur-Latn"]["p95_pieces_per_word"] == 6)
    check("chars en: 4 words, 15 pieces, mean 3.75, p95 5",
          close(g["language"]["en"]["mean_pieces_per_word"], 3.75) and g["language"]["en"]["p95_pieces_per_word"] == 5)
    check("empty language -> group (none): 2 words, 4 pieces, mean 2.0, p95 2",
          g["language"]["(none)"]["words"] == 2 and close(g["language"]["(none)"]["mean_pieces_per_word"], 2.0)
          and g["language"]["(none)"]["p95_pieces_per_word"] == 2)
    check("noisy: 5 words, 18 pieces, mean 3.6, p95 6",
          close(g["noisy"]["noisy"]["mean_pieces_per_word"], 3.6) and g["noisy"]["noisy"]["p95_pieces_per_word"] == 6)
    check("clean: 9 words, 28 pieces",
          g["noisy"]["clean"]["words"] == 9 and close(g["noisy"]["clean"]["mean_pieces_per_word"], 28 / 9))
    check("language+noisy cell ur-Latn | noisy: 1 row, 4 words, mean 3.25, p95 6",
          g["language+noisy"]["ur-Latn | noisy"]["rows"] == 1
          and close(g["language+noisy"]["ur-Latn | noisy"]["mean_pieces_per_word"], 3.25)
          and g["language+noisy"]["ur-Latn | noisy"]["p95_pieces_per_word"] == 6)
    one = compute_report(fixture[3:4], chars, 4, FIXTURE_HEADER)["groups"]["all"]["all"]
    check("1 row (salam): mean 5.0, p95 5", close(one["mean_pieces_per_word"], 5.0) and one["p95_pieces_per_word"] == 5)
    two = compute_report(fixture[2:4], chars, 4, FIXTURE_HEADER)["groups"]["all"]["all"]
    check("2 rows (4,2,4 and 5): words 4, p95 is the max 5", two["words"] == 4 and two["p95_pieces_per_word"] == 5)
    none = compute_report([], chars, 4, FIXTURE_HEADER)["groups"]["all"]
    check("0 rows: no group, no crash", none == {})

    # 4-piece share (amount 5000 = 4, 250 = 3; name zaid = 4, {NAME} = 6)
    a, n, y = rep["amount"], rep["name"], rep["any_span"]
    check("amount share at 4: 1 of 2", a["found"] == 2 and a["split"] == 1 and close(a["share"], 0.5))
    check("name share at 4: 2 of 2", n["found"] == 2 and n["split"] == 2 and close(n["share"], 1.0))
    check("either share at 4: 2 of 2", y["found_rows"] == 2 and y["split_rows"] == 2 and close(y["share"], 1.0))
    r7 = compute_report(fixture, chars, 7, FIXTURE_HEADER)
    check("min-pieces 7: amount 0, name 0, either 0",
          r7["amount"]["split"] == 0 and r7["name"]["split"] == 0 and close(r7["any_span"]["share"], 0.0))
    r3 = compute_report(fixture, chars, 3, FIXTURE_HEADER)
    check("min-pieces 3: amount 2 of 2", r3["amount"]["split"] == 2)
    rw = compute_report(fixture, words, 4, FIXTURE_HEADER)
    check("words tokenizer: mean 1.0, p95 1, no split at 4",
          close(rw["groups"]["all"]["all"]["mean_pieces_per_word"], 1.0)
          and rw["groups"]["all"]["all"]["p95_pieces_per_word"] == 1 and rw["amount"]["split"] == 0)
    rw1 = compute_report(fixture, words, 1, FIXTURE_HEADER)
    check("words tokenizer, min-pieces 1: every found span splits", close(rw1["amount"]["share"], 1.0))
    nf = compute_report([{"text": "kuch aur", "has_name": "1", "name": "bilal", "amount": "99"}], chars, 4,
                        ["text", "has_name", "name", "amount"])
    check("span promised but not in text: counted as not found, not in the share",
          nf["name"]["not_found"] == 1 and nf["name"]["found"] == 0 and nf["name"]["share"] is None
          and nf["amount"]["not_found"] == 1)
    ci = compute_report([{"text": "Bilal ne 5000.", "name": "BILAL", "amount": "5000"}], chars, 4,
                        ["text", "name", "amount"])
    check("span match ignores case and trailing punctuation", ci["name"]["found"] == 1 and ci["amount"]["found"] == 1)
    for word in ("hello", "kharbooza", "ur_roman", "EN-x", "en "):
        one = compute_report([{"text": "x y", "language": word}], chars, 4, ["text", "language"])
        want = ["en"] if word == "en " else ["(other)"]
        check("language %r is shown as %s (allow-list only)" % (word if word == "en " else "<word>", want[0]),
              list(one["groups"]["language"]) == want)
    check("allow-listed labels pass in any case", [safe_label(x) for x in ("UR-LATN", "ur-latn", "All", "sd", "")]
          == ["ur-Latn", "ur-Latn", "all", "sd", "(none)"])
    odd = compute_report([{"text": "x y", "language": "this is a whole sentence put here by mistake"}], chars, 4,
                         ["text", "language"])
    check("a non-label language value is shown as (other)", list(odd["groups"]["language"]) == ["(other)"])
    nocol = compute_report([{"text": "ab cd"}], chars, 4, ["text"])
    check("no noisy column -> group unlabelled", list(nocol["groups"]["noisy"]) == ["unlabelled"])

    # refusal of sealed-named paths (nothing is created or opened: the check runs first)
    for label, p in (("directory sealed", "/nonexistent_t24/sealed/rows.tsv"),
                     ("directory Reserve (case)", "/nonexistent_t24/Reserve/rows.tsv"),
                     ("nested sealed", "/nonexistent_t24/a/sealed/b/rows.tsv"),
                     ("file name with sealed", "/nonexistent_t24/exam_sealed_v1.tsv"),
                     ("Sealed_TestA directory (substring)", "/nonexistent_t24/Sealed_TestA/rows.tsv"),
                     ("test-a-reserve directory (substring)", "/nonexistent_t24/test-a-reserve/reserve.tsv"),
                     ("unsealed_dir (substring)", "/nonexistent_t24/unsealed_dir/rows.tsv"),
                     ("file name RESERVE", "/nonexistent_t24/ok/MyReserve.tsv")):
        try:
            read_tsv(p)
            check("refuse TSV: " + label, False, "no refusal")
        except SystemExit as e:
            check("refuse TSV: " + label, "REFUSED" in str(e))
    for label, fn in (("json output", lambda: run("/nonexistent_t24/ok.tsv", "chars", None, 4, "/nonexistent_t24/sealed/o.json")),
                      ("tokenizer-json", lambda: load_tokenizer(None, "/nonexistent_t24/reserve/tokenizer.json"))):
        try:
            fn()
            check("refuse " + label, False, "no refusal")
        except SystemExit as e:
            check("refuse " + label, "REFUSED" in str(e))
    try:
        refuse_if_sealed("/nonexistent_t24/plain_dir/rows.tsv", "TSV")
        check("a path with no sealed/reserve component is not refused", True)
    except SystemExit:
        check("a path with no sealed/reserve component is not refused", False)

    # missing text column, missing optional package
    with tempfile.TemporaryDirectory() as td:
        bad = Path(td) / "bad.tsv"
        bad.write_text("sentence\tlanguage\nhello\ten\n", encoding="utf-8")
        try:
            read_tsv(str(bad))
            check("TSV without a text column is rejected", False)
        except SystemExit as e:
            check("TSV without a text column is rejected", "text" in str(e))

        # a symlink (even from a plain path) into a sealed-named directory is refused, for the TSV, the tokenizer and --json
        sdir = Path(td) / "Sealed_TestA"
        sdir.mkdir()
        (sdir / "rows.tsv").write_text("text\nx y\n", encoding="utf-8")
        link = Path(td) / "plain_link.tsv"
        link.symlink_to(sdir / "rows.tsv")
        for label, fn in (("TSV symlink into Sealed_TestA", lambda: read_tsv(str(link))),
                          ("tokenizer-json symlink into Sealed_TestA", lambda: load_tokenizer(None, str(link))),
                          ("--json symlink into Sealed_TestA", lambda: run(str(Path(td) / "no.tsv"), "chars", None, 4, str(link)))):
            try:
                fn()
                check("refuse " + label, False, "no refusal")
            except SystemExit as e:
                check("refuse " + label, "REFUSED" in str(e))
        dangling = Path(td) / "dangling.tsv"
        dangling.symlink_to(Path(td) / "gone-reserve" / "x.tsv")      # the target does not exist: its name still counts
        try:
            read_tsv(str(dangling))
            check("refuse dangling symlink naming reserve", False, "no refusal")
        except SystemExit as e:
            check("refuse dangling symlink naming reserve", "REFUSED" in str(e))

        global import_tokenizers
        saved = import_tokenizers
        import_tokenizers = lambda: None  # simulate the optional package being absent
        try:
            tj = Path(td) / "tokenizer.json"
            tj.write_text("{}", encoding="utf-8")
            try:
                load_tokenizer(None, str(tj))
                check("missing tokenizers package gives a clear message", False)
            except SystemExit as e:
                check("missing tokenizers package gives a clear message", "pip install tokenizers" in str(e))
        finally:
            import_tokenizers = saved

        # optional: a real tokenizer.json built in memory, only when the package is present
        mod = import_tokenizers()
        if mod is not None:
            from tokenizers import Tokenizer, models, pre_tokenizers  # noqa: PLC0415
            vocab = {"[UNK]": 0, "zai": 1, "##d": 2, "ne": 3}
            t = Tokenizer(models.WordPiece(vocab, unk_token="[UNK]"))
            t.pre_tokenizer = pre_tokenizers.Whitespace()
            tjp = Path(td) / "wp.json"
            t.save(str(tjp))
            jt = load_tokenizer(None, str(tjp))
            check("tokenizer.json: zaid -> 2 pieces, ne -> 1", jt.counts(["zaid", "ne"]) == [2, 1])
        else:
            print("SKIP tokenizer.json round trip (the optional 'tokenizers' package is not installed here)")

        # whole-program run: no sentence may appear in the printed output or the JSON file
        tsv, jout = Path(td) / "rows.tsv", Path(td) / "out.json"
        write_fixture(tsv)
        buf = io.StringIO()
        with contextlib.redirect_stdout(buf):
            code = run(str(tsv), "chars", None, 4, str(jout))
        printed = buf.getvalue()
        saved_json = jout.read_text(encoding="utf-8")
        check("run exits 0 (a ratio never fails the run)", code == 0)
        leaks = [r[0] for r in FIXTURE_ROWS if r[0] in printed or r[0] in saved_json]
        word_leaks = sorted({w for r in FIXTURE_ROWS for w in r[0].split() if len(w) > 3 and w != NAME_SLOT
                             and re.search(r"(?<![A-Za-z0-9_])" + re.escape(w) + r"(?![A-Za-z0-9_])", printed + saved_json)})
        check("no fixture sentence in the printed output or the JSON file", not leaks, str(len(leaks)) + " leaked")
        check("no fixture word (4+ chars) or name in the output", not word_leaks, str(len(word_leaks)) + " leaked")
        parsed = json.loads(saved_json)
        check("JSON output parses and carries the same row count", parsed["rows"] == 5)
        check("printed output shows the share line", "SPLIT SHARE" in printed and "share 0.500" in printed)

        # an empty-text row is skipped, not printed
        t2 = Path(td) / "rows2.tsv"
        write_fixture(t2, FIXTURE_ROWS + [("", "en", "0", "", "", "")])
        rows2, hdr2 = read_tsv(str(t2))
        rp2 = compute_report(rows2, chars, 4, hdr2)
        check("empty-text row skipped and counted", rp2["rows"] == 5 and rp2["empty_text_rows_skipped"] == 1)

    print("")
    if failures:
        print("SELF-TEST FAILED: %d of the checks failed: %s" % (len(failures), ", ".join(failures)))
        return 1
    print("SELF-TEST OK")
    return 0


def main(argv=None):
    ap = argparse.ArgumentParser(description="Token-fragmentation report (counts only; never prints a sentence).")
    ap.add_argument("--tsv", help="TSV with a header; column 'text' required")
    ap.add_argument("--tokenizer", choices=["chars", "words"], help="built-in fixture tokenizer")
    ap.add_argument("--tokenizer-json", help="Hugging Face tokenizer.json (needs the optional 'tokenizers' package)")
    ap.add_argument("--min-pieces", type=int, default=4, help="pieces at which an amount/{NAME} span counts as split (default 4, a first guess)")
    ap.add_argument("--json", dest="json_out", help="also write the report as JSON to this path")
    ap.add_argument("--self-test", action="store_true", help="run the T24 tests")
    args = ap.parse_args(argv)
    if args.self_test:
        return self_test()
    if not args.tsv:
        ap.error("--tsv is required (or use --self-test)")
    if args.tokenizer and args.tokenizer_json:
        ap.error("use only one of --tokenizer and --tokenizer-json")
    return run(args.tsv, args.tokenizer, args.tokenizer_json, args.min_pieces, args.json_out)


def guarded_main(argv=None):
    """main, with an unexpected exception said by its TYPE only and exit 2 (fix 8): its message may hold a path or a byte.
    SystemExit (the expected refusals and argparse's usage) passes unchanged."""
    try:
        return main(argv)
    except Exception as exc:  # noqa: BLE001
        print("hudhud_token_report: stopped by an unexpected %s (its message is not printed); exit 2" % type(exc).__name__)
        return 2


if __name__ == "__main__":
    sys.exit(guarded_main())
