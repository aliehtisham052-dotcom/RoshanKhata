#!/usr/bin/env python3
"""The Claude-input ledger check (D25 conditions a-e; docs/claude-input-rows-30nov2026.md sections 2-4; 30 Nov 2026).

A Claude-input row is a training sentence written by Claude: every row whose source is not verifiably someone else's
(hudhud_cycle.is_claude_input, fail-safe: claude-input, checklog-class, synthetic, pair, and any unknown or misspelt source).
A source that is not exactly one of hudhud_cycle.SOURCES is also REFUSED by --check and --list-claude-input (row number only).
D25 allows such rows as INPUT examples only. This file holds the
three conditions that can be tested, and the way out if Anthropic's answer or terms change (the stopping rule, section 4).

    python3 -I scripts/hudhud_claude_input_ledger.py --check --additions F [--manifest cycle-manifest.tsv]
            [--sealed PATH ...] [--reserve PATH ...] [--generative PATH ...] [--include-bank] [--allow-no-protected]
        1. no Claude-input row is a sentence of the sealed Test A (--sealed), the reserve R (--reserve) or a ladder rung C5
           generative training file (--generative): the bank's own exact key or a 3-gram Jaccard >= 0.80 (hudhud_sets.near_key,
           NEAR_JACCARD, imported, not copied) REFUSES; D37's two further rules (word Jaccard >= 0.80, character edit similarity
           >= 0.85: hudhud_sets.leak_extra_hits, the one function the cycle's gate uses too) are REPORTED, not refused, because a
           protected row has no comparable meaning label (only a 3-gram hit refuses); and no row of those files carries a Claude
           source (claude-input, checklog-class, synthetic, pair, or the old bank's tags) in any column;
        2. every Claude-input row says who set its label: class has `label=rule|human|owner|annotation`; `label=claude` (or
           ai, model, llm) or no `label=` at all is refused: Claude's judgement is never a training target (D25 a);
        3. with --manifest: the additions file is the one the cycle manifest lists (sha256), so the rows checked are the rows learnt.
        Exit 0 clean, 1 a violation, 2 a usage fault. --include-bank also treats the repository's bank.tsv (the 13,374-row bank,
        rights row RS-02, Claude-written) as Claude-input for check 1.
    python3 -I scripts/hudhud_claude_input_ledger.py --list-claude-input --additions F [--show-text]
        the Claude-input rows of F (line, language, meaning, source, class; the sentence only with --show-text) and counts.
    python3 -I scripts/hudhud_claude_input_ledger.py --remove-claude-input --additions F --out NEW
        writes NEW without the Claude-input rows (every other line byte for byte, comments and the header kept). F is never
        changed and an existing NEW is never overwritten: retrain the student from NEW (the stopping rule, section 4).

F is the cycle's additions file (language, meaning, sentence, source, class) or the repository's ledger
docs/hudhud-bank-additions.tsv (date, cycle, language, meaning, source, class, sentence); the layout is read from the width.

THE SEALED, RESERVE AND GENERATIVE FILES are read ONLY from the paths given on the command line (a file, or a folder searched
with its sub-folders for *.tsv, *.csv and *.txt in any case: hudhud_sets.protected_files, the --sealed rule), never by default,
must lie OUTSIDE the repository (D12, D18), and none of their sentences is ever printed: a finding names the file (its path
inside the folder given), the line number and the Jaccard only. Discovery FAILS CLOSED: another kind of file in a folder (but
*.log), a file that is not UTF-8 text, or a path with no sentence stops the run (exit 2). A kind that was not given at all is
said on its own line, "NOT CHECKED: <kind>" (the exit code is not changed by it). A repetition of one SITUATION (not one sentence)
is not caught by these sentence checks; that stays the owner's comparison of the situation tags on his PC (doc section 5).
"""
import hashlib
import importlib.util
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
# Source words that mark Claude's text (or the old Claude-written bank) when they appear in a column of a protected file.
BANK_TAGS = {"bank", "old-bank", "rs-02", "rs02", "bank-rs02", "bank-rs-02"}
LABEL_OK = {"rule", "human", "owner", "annotation"}
KINDS = ("sealed", "reserve", "generative")


def _load(name):
    spec = importlib.util.spec_from_file_location(name, ROOT / "scripts" / f"{name}.py")
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


def _cycle():
    return _load("hudhud_cycle")


def _sets():
    return _load("hudhud_sets")


def sha(path):
    return hashlib.sha256(Path(path).read_bytes()).hexdigest()


# ---------------------------------------------------------------------------------------------------------------
# Reading the additions file (5 columns: the cycle's; 7 columns: the repository's ledger).

def read_rows(path):
    """(line number, raw line, row dict | None). Comment, blank and header lines have row None; they are kept as they are."""
    out, bad = [], []
    for n, raw in enumerate(Path(path).read_text(encoding="utf-8").splitlines(), 1):
        if not raw.strip() or raw.lstrip().startswith("#") or raw.split("\t")[0] == "date":
            out.append((n, raw, None))
            continue
        c = [x.strip() for x in raw.split("\t")]
        if len(c) == 5:
            row = {"language": c[0], "meaning": c[1], "text": c[2], "source": c[3], "class": c[4]}
        elif len(c) == 7:
            row = {"language": c[2], "meaning": c[3], "text": c[6], "source": c[4], "class": c[5]}
        else:
            bad.append(f"{Path(path).name}:{n}: {len(c)} columns, expected 5 (additions) or 7 (ledger)")
            out.append((n, raw, None))
            continue
        row["line"] = n
        out.append((n, raw, row))
    return out, bad


def claude_rows(path):
    """(Claude-input rows, problems). FAIL-SAFE (review 1 Dec 2026, M1): a row is Claude-input unless its source is verifiably
    not Claude's (hudhud_cycle.is_claude_input), so a misspelt or unknown source is checked like the rest; and a source that is
    not EXACTLY one of hudhud_cycle.SOURCES is a problem of its own (row number only, the cell is never echoed): --check and
    --list-claude-input refuse it (exit 1)."""
    cyc = _cycle()
    parsed, bad = read_rows(path)
    bad = list(bad) + [f"{Path(path).name}:{r['line']}: the source column is not one of {sorted(cyc.SOURCES)} (an unknown source "
                       "is refused; the row is still checked as Claude-input)"
                       for _, _, r in parsed if r and r["source"] not in cyc.SOURCES]
    return [r for _, _, r in parsed if r and cyc.is_claude_input(r["source"], r["class"])], bad


# ---------------------------------------------------------------------------------------------------------------
# Protected files (read only from the paths given).

def _files_of(path, kind="protected"):
    """[(file, shown name)] of a protected path, by hudhud_sets.protected_files (one rule with --sealed: a file, or a folder
    searched recursively for *.tsv, *.csv and *.txt in any case; another kind of file, an unreadable file or a folder with no
    such file is REFUSED, never skipped). The path must lie outside the repository."""
    p = Path(path).expanduser()
    if not p.exists():
        raise SystemExit(f"hudhud_claude_input_ledger: {path}: not found")
    if p.resolve() == ROOT or ROOT in p.resolve().parents:
        raise SystemExit("hudhud_claude_input_ledger: a sealed, reserve or generative file must be OUTSIDE the repository (D12, D18)")
    return _sets().protected_files(p, "hudhud_claude_input_ledger", f"--{kind}")


SOURCE_COLUMNS = ("source", "tag", "writer", "origin", "class")


def protected_lines(kind, path):
    """(shown name, line number, text, source-ish words) of every sentence line of [path] (shown name: the file's name, or its
    path inside a folder given). Files are found by _files_of (fails closed); a path with no sentence at all is refused. Read
    BY HEADER NAME, as
    hudhud_sets.sealed_records does: a file with tabs needs a header with a `sentence` column (the header row is not a
    sentence, a duplicate or missing `sentence` column, a wrong column count or an empty sentence stops the run); the
    source-ish words come only from columns NAMED source, tag, writer, origin or class. A file with no tab at all is a plain
    list (one sentence a line, no source words); a .csv file always needs the header. Never the old 'column with most
    letters' guess (review 1 Dec 2026)."""
    out = []
    sets = _sets()
    for f, shown in _files_of(path, kind):
        names, col, started = None, None, False
        csv_file = shown.lower().endswith(".csv")
        for n, cells, raw in sets.protected_table(f, shown, "hudhud_claude_input_ledger"):
            where = f"{shown}:{n}"
            if not started:
                started = True
                head = [c.strip().lower() for c in cells]
                if "sentence" in head:
                    if head.count("sentence") > 1:
                        raise SystemExit(f"hudhud_claude_input_ledger: {where}: more than one `sentence` column in the header")
                    names, col = head, head.index("sentence")
                    continue
                if len(head) > 1 or csv_file:
                    raise SystemExit(f"hudhud_claude_input_ledger: {where}: a protected file with columns needs a header with a "
                                     "`sentence` column (read by name, never guessed by length)")
            if col is None:
                if len(cells) > 1:
                    raise SystemExit(f"hudhud_claude_input_ledger: {where}: a tab in a plain-list file (no header)")
                out.append((shown, n, raw.strip(), []))
                continue
            if len(cells) != len(names):
                raise SystemExit(f"hudhud_claude_input_ledger: {where}: {len(cells)} columns, the header has {len(names)}")
            text = cells[col].strip()
            if not text:
                raise SystemExit(f"hudhud_claude_input_ledger: {where}: empty sentence")
            others = [cells[i].strip().lower() for i, nm in enumerate(names) if nm in SOURCE_COLUMNS and i != col]
            out.append((shown, n, text, others))
    if not out:
        raise SystemExit(f"hudhud_claude_input_ledger: --{kind} {Path(path).name}: no sentence read (an empty protected file or "
                         "folder is refused: nothing would be checked)")
    return out


def source_words_problem(others, cyc):
    """Why a protected line's other columns name a Claude source; None when they do not. A pair is ALWAYS a Claude source: a
    `parent=` token is only a declaration, nothing verifies it (audit 1 Dec 2026, same fail-safe as cycle.is_claude_input)."""
    # Review 1 Dec 2026 (M1): every candidate is compared through hudhud_cycle.norm_source (NFKC, no zero-width characters,
    # casefold, `_` and spaces to `-`, edge punctuation off), so `claude_input`, `claude input`, `Claude-input.` and `PAIR` are
    # caught: each part of a cell (split on ; , | /), each word of it, and each two neighbouring words joined.
    marks = cyc.CLAUDE_SOURCES | {"pair"} | BANK_TAGS
    for c in others:
        for part in re.split(r"[;,|/]+", c):
            words = [w for w in re.split(r"\s+", part.strip()) if w]
            cands = [part] + words + [a + "-" + b for a, b in zip(words, words[1:])]
            for w in cands:
                n = cyc.norm_source(w)
                if n in marks:
                    return "pair" if n == "pair" else n
                if n.startswith("pair:") or n.startswith("pair-:"):
                    return "pair"
    return None


# ---------------------------------------------------------------------------------------------------------------
# The checks.

def label_problems(rows):
    cyc = _cycle()
    problems = []
    for r in rows:
        label = cyc.class_tokens(r["class"]).get("label")
        # id-only (L1, 1 Dec 2026): the row number, never the source or label cell
        if label is None:
            problems.append(f"additions:{r['line']}: Claude-input row with no label basis: class needs "
                            f"label=rule|human|owner|annotation (D25 a)")
        elif label in cyc.CLAUDE_LABELLERS:
            problems.append(f"additions:{r['line']}: the label names Claude (or ai, model, llm, assistant): Claude's judgement is "
                            f"never a training target (D25 a)")
        elif label not in LABEL_OK:
            problems.append(f"additions:{r['line']}: the label is not one of {sorted(LABEL_OK)}")
    return problems


def firewall_problems(rows, protected, extra_claude=(), reports=None):
    """[protected]: {kind: [paths]}. [rows] are Claude-input rows (dicts); [extra_claude] more (label, text) pairs of Claude text
    (the old bank). Returns (problems, number of protected sentences read). A word-only or edit-only near copy (D37; no 3-gram
    hit) is not a problem: a protected row has no comparable meaning label, so it is appended to the list [reports] (when one is
    given) as a line naming the protected file:line and the Claude-input row, never a sentence."""
    cyc, sets = _cycle(), _sets()
    problems, read = [], 0
    claude = [(f"additions:{r['line']}", r["text"]) for r in rows] + list(extra_claude)
    recs = [{"id": f"c{i}", "text": t, "split": "train", "source": label} for i, (label, t) in enumerate(claude) if t]
    cands = [(f"additions:{r['line']}", r["text"], r.get("meaning")) for r in rows if r["text"]] + \
            [(label, t, None) for label, t in extra_claude if t]
    exact = {}
    for r in recs:
        exact.setdefault(sets.key(r["text"]), r["source"])
    for kind in KINDS:
        for path in protected.get(kind, []):
            lines = protected_lines(kind, path)
            read += len(lines)
            prot = []
            for name, n, text, others in lines:
                where = f"{kind} {name}:{n}"
                why = source_words_problem(others, cyc)
                if why:
                    problems.append(f"{where}: carries the Claude source '{why}' (a {kind} sentence is never Claude's, D25 c/b)")
                if sets.key(text) in exact:
                    problems.append(f"{where}: is the same sentence as Claude-input {exact[sets.key(text)]} (sentence not shown)")
                prot.append({"id": f"p{len(prot)}", "text": text, "split": kind, "source": where})
            for a, b, jac in sets.near_duplicates(recs + prot):
                add, other = (a, b) if a["split"] == "train" else (b, a)
                if other["split"] == "train":
                    continue
                if sets.key(add["text"]) == sets.key(other["text"]):
                    continue  # said above as the same sentence
                problems.append(f"{other['source']}: near-duplicate ({jac:.2f}) of Claude-input {add['source']} (sentence not shown)")
            # D37's word and edit rules: label None (a sealed, reserve or generative row has no comparable meaning label), so a
            # word/edit-only hit is always a report; a "drop" can only come from a same non-empty label and is refused if it does.
            for h in sets.leak_extra_hits(cands, [(p["text"], None, p["source"]) for p in prot]):
                line = (f"{h['source_id']}: {'+'.join(h['rules'])} rule hit (D37) on Claude-input {h['candidate_id']} "
                        f"(sentence not shown)")
                if h["action"] == "drop":
                    problems.append(f"{line}: refused, the same label")
                elif reports is not None:
                    reports.append(f"{line}: REPORT: no 3-gram hit and no comparable label, a person decides (not a refusal)")
    return problems, read


def manifest_problems(manifest, additions):
    """The cycle manifest lists the additions file by base name and sha256; it must be this file."""
    problems = []
    rows = [l.split("\t") for l in Path(manifest).read_text(encoding="utf-8").splitlines()[1:] if l.strip()]
    name = Path(additions).name
    listed = [r for r in rows if r[0] == name and len(r) >= 3]
    if not listed:
        problems.append(f"manifest {Path(manifest).name}: no line for {name}")
    elif listed[0][2] != sha(additions):
        problems.append(f"manifest {Path(manifest).name}: the sha256 of {name} is not the one the cycle learnt")
    return problems


def bank_claude_text():
    """The repository's bank (Claude-written, RS-02) as (label, sentence) pairs, for --include-bank."""
    p = ROOT / "shared/src/jvmSharedTest/resources/hudhud/bank.tsv"
    out = []
    for n, raw in enumerate(p.read_text(encoding="utf-8").splitlines(), 1):
        c = raw.split("\t")
        if len(c) >= 2 and raw.strip() and not raw.startswith("#"):
            out.append((f"bank:{n}", c[-1]))
    return out


# ---------------------------------------------------------------------------------------------------------------
# Command line.

def _args(argv, name):
    return [argv[i + 1] for i, a in enumerate(argv) if a == name and i + 1 < len(argv)]


def _arg(argv, name, default=None):
    v = _args(argv, name)
    return v[0] if v else default


def check(argv):
    additions = _arg(argv, "--additions")
    if not additions or not Path(additions).is_file():
        print("check: --additions FILE (the cycle's additions file or docs/hudhud-bank-additions.tsv)")
        return 2
    protected = {k: _args(argv, f"--{k}") for k in KINDS}
    if "--allow-no-protected" not in argv and not any(protected.values()):
        print("check: no --sealed, --reserve or --generative path given, so the firewall cannot be checked. Give them, or pass "
              "--allow-no-protected to check only the labels and the manifest (the result then says so and is NOT a pass of D25 c)")
        return 2
    rows, problems = claude_rows(additions)
    problems = list(problems)
    problems += label_problems(rows)
    extra = bank_claude_text() if "--include-bank" in argv else []
    try:
        reports = []
        fw, read = firewall_problems(rows, protected, extra, reports)
    except SystemExit as e:
        print(e)
        return 2
    problems += fw
    manifest = _arg(argv, "--manifest")
    if manifest:
        problems += manifest_problems(manifest, additions)
    files = sum(len(v) for v in protected.values())
    # Security audit 1 Dec 2026: a run with only --sealed passed and said nothing of reserve and generative. Each kind not given is
    # named on its own line; the exit code is unchanged (--allow-no-protected and the usage rule above stay as they were).
    unchecked = [f"NOT CHECKED: {k} (no --{k} path given: no Claude-input row was compared with the {k} sentences)"
                 for k in KINDS if not protected.get(k)]
    head = (f"Claude-input rows: {len(rows)}; protected paths checked: {files} ({read} sentences read, none shown)"
            + ("; the repository bank counted as Claude-input" if extra else "")
            + ("" if files else "; NO protected file was given: the firewall was not checked"))
    if problems:
        print("\n".join([head] + unchecked + reports + problems + [f"CLAUDE-INPUT LEDGER REFUSED: {len(problems)} problem(s)"]))
        return 1
    print("\n".join([head] + unchecked + reports + ["claude-input ledger OK"]))
    return 0


def list_rows(argv):
    additions = _arg(argv, "--additions")
    if not additions or not Path(additions).is_file():
        print("--list-claude-input: --additions FILE")
        return 2
    rows, bad = claude_rows(additions)
    show = "--show-text" in argv
    cyc = _cycle()
    for r in rows:
        print("\t".join([str(r["line"]), r["language"], r["meaning"], r["source"], r["class"]] + ([r["text"]] if show else [])))
    by = {}
    for r in rows:
        src = r["source"] if r["source"] in cyc.SOURCES else "unknown source"
        by[src] = by.get(src, 0) + 1
    print(f"{len(rows)} Claude-input row(s): " + (", ".join(f"{k} {v}" for k, v in sorted(by.items())) or "none"))
    for b in bad:
        print(b)
    return 1 if bad else 0


def remove_rows(argv):
    additions, out = _arg(argv, "--additions"), _arg(argv, "--out")
    if not additions or not out or not Path(additions).is_file():
        print("--remove-claude-input: --additions FILE --out NEWFILE")
        return 2
    if Path(out).resolve() == Path(additions).resolve() or Path(out).exists():
        print(f"--remove-claude-input: {out} exists or is the input: a new file is written, nothing is overwritten")
        return 2
    cyc = _cycle()
    parsed, bad = read_rows(additions)
    if bad:
        print("\n".join(bad) + "\n--remove-claude-input: refused: a line that cannot be read is not guessed at")
        return 1
    kept, dropped = [], 0
    for n, raw, row in parsed:
        if row and cyc.is_claude_input(row["source"], row["class"]):
            dropped += 1
        else:
            kept.append(raw)
    Path(out).write_text("".join(l + "\n" for l in kept), encoding="utf-8")
    print(f"removed {dropped} Claude-input row(s); {sum(1 for _, _, r in parsed if r) - dropped} other row(s) kept; wrote {out}")
    return 0


def main(argv):
    if not argv or argv[0] in ("-h", "--help"):
        print(__doc__)
        return 2
    if "--list-claude-input" in argv:
        return list_rows(argv)
    if "--remove-claude-input" in argv:
        return remove_rows(argv)
    if "--check" in argv:
        return check(argv)
    print("one of --check, --list-claude-input, --remove-claude-input")
    return 2


def guarded_main(argv):
    """main, with an unexpected exception said by its TYPE only and exit 2 (L6, 1 Dec 2026): its message may hold a path or a
    byte of a protected file. SystemExit (the expected refusals, with their own words) passes unchanged."""
    try:
        return main(argv)
    except Exception as exc:  # noqa: BLE001 (the one place every unexpected failure is caught)
        print(f"hudhud_claude_input_ledger: stopped by an unexpected {type(exc).__name__} (its message is not printed: it may "
              "hold a path or a protected byte); exit 2")
        return 2


if __name__ == "__main__":
    sys.exit(guarded_main(sys.argv[1:]))
