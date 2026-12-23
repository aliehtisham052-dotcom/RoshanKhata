#!/usr/bin/env python3
"""Writes docs/bank-provenance.tsv: where each row of the bank came from, from EXISTING evidence only (master plan v2, track B).

The sidecar holds no sentence, only: bank_line, row_hash, label, source_pool, first_commit, notes. It never edits the bank.

Evidence used (nothing is guessed; what these do not settle stays UNKNOWN):
  1. scripts/gen_hudhud_bank.py builds the bank ONLY from shared/hudhud/<lang>.tsv (round 1) and shared/hudhud/more/<lang>.tsv
     (round 2); this script re-derives the bank with the same function (recipe 2) and refuses to run when it differs from bank.tsv.
     The generator writes no sentence of its own, so no row is GENERATOR_SCRIPT.
  2. gen_hudhud_bank.py's header says the round 1 sentences were "written by Claude Fable on the owner's yes", and
     docs/hudhud-rights-register.tsv RS-02 names "the bank's two rounds" as Claude outputs written in this project's sessions.
     A row whose sentence was in those source files when they were added (commit 40311afd) is AI_AGENT_POOL.
  3. A row whose sentence was added to a source file by a LATER commit (8381c45d, five rows) has no authorship record: UNKNOWN.
  4. The pools of docs/archive/w5-class-bank (additions-w1/w2/w5, w5-pool-G1..G3, w5-pool-OWNERAI) were compared with the bank
     by gen_hudhud_bank.key_indic: no sentence of any of them is in the bank, so none of them is a source of a bank row.
  5. No file of the repository records an owner-written line inside the bank: no row is OWNER.
  6. scripts/hudhud_sets_overlap.tsv lists train sentences that are also a measured-set sentence; such a row gets the note
     also_in=<set>. (Its source pool stays that of the file it came from.)

    python3 scripts/experiments/v2_exam/make_bank_provenance.py            # write docs/bank-provenance.tsv
    python3 scripts/experiments/v2_exam/make_bank_provenance.py --check    # fail if it is stale
"""
import hashlib
import importlib.util
import subprocess
import sys
from collections import Counter, defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
OUT = ROOT / "docs" / "bank-provenance.tsv"
BANK_REL = "shared/src/jvmSharedTest/resources/hudhud/bank.tsv"
OVERLAP = ROOT / "scripts" / "hudhud_sets_overlap.tsv"
POOLS = ["additions-w1.tsv", "additions-w2.tsv", "additions-w5.tsv", "w5-pool-G1.tsv", "w5-pool-G2.tsv", "w5-pool-G3.tsv",
         "w5-pool-OWNERAI.tsv"]
FIRST_ROUND_COMMIT = "40311afd"  # the commit that added shared/hudhud/*.tsv and shared/hudhud/more/*.tsv and the bank
HEADER = ["bank_line", "row_hash", "label", "source_pool", "first_commit", "notes"]


def load_gen():
    spec = importlib.util.spec_from_file_location("gen_hudhud_bank", ROOT / "scripts" / "gen_hudhud_bank.py")
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


def git(*args):
    return subprocess.run(["git", "-C", str(ROOT), *args], check=True, capture_output=True, text=True).stdout


def row_hash(label, text):
    return hashlib.sha256(f"{label}\t{text}".encode("utf-8")).hexdigest()[:16]


def tracked_rows(gen):
    """The bank as gen_hudhud_bank.read(2) builds it, with where each row came from: (lang, round, source file, line, label, text)."""
    same = gen.key_indic
    held, firsts = [], []
    for lang in gen.LANGS:
        path = gen.SRC / f"{lang}.tsv"
        if not path.exists():
            continue
        seen = {}
        for n, label, text in gen.numbered_lines_of(path):
            i = seen.get(label, 0)
            seen[label] = i + 1
            (held if i in gen.HELD_OUT else firsts).append((lang, 1, path, n, label, text))
    held_keys = {same(r[5]) for r in held}
    bank = [r for r in firsts if same(r[5]) not in held_keys]
    taken = held_keys | {same(r[5]) for r in bank}
    for lang in gen.LANGS:
        path = gen.MORE / f"{lang}.tsv"
        if not path.exists():
            continue
        for n, label, text in gen.numbered_lines_of(path):
            k = same(text)
            if k in taken:
                continue
            taken.add(k)
            bank.append((lang, 2, path, n, label, text))
    return bank


def history_counts():
    """[(commit, Counter of (label, sentence))] of bank.tsv at each commit that touched it, oldest first."""
    # Eight letters, always: "%h" grows with the repository (it became nine on 23 Dec 2026 and the file read as stale).
    commits = [c[:8] for c in git("log", "--reverse", "--format=%H", "--", BANK_REL).split()]
    out = []
    for c in commits:
        c1 = Counter()
        for raw in git("show", f"{c}:{BANK_REL}").splitlines():
            label, _, text = raw.partition("\t")
            c1[(label.strip(), " ".join(text.split()))] += 1
        out.append((c, c1))
    return out


def source_sentences_at(gen, commit):
    """Set of key_indic(sentence) of every source file (round 1 and 2, all languages) as it was at [commit]."""
    keys = set()
    for lang in gen.LANGS:
        for folder in ("shared/hudhud", "shared/hudhud/more"):
            rel = f"{folder}/{lang}.tsv"
            try:
                text = git("show", f"{commit}:{rel}")
            except subprocess.CalledProcessError:
                continue
            for raw in text.splitlines():
                if raw.strip():
                    keys.add(gen.key_indic(raw.partition("\t")[2]))
    return keys


def overlap_sets(gen):
    out = defaultdict(set)
    for raw in OVERLAP.read_text(encoding="utf-8").splitlines():
        if raw.strip() and not raw.startswith("#"):
            name, _, sent = raw.partition("\t")
            out[gen.key_indic(sent)].add(name.strip())
    return out


def pool_overlap(gen, bank_keys):
    res = {}
    base = ROOT / "docs" / "archive" / "w5-class-bank"
    for name in POOLS:
        keys = set()
        for raw in (base / name).read_text(encoding="utf-8").splitlines():
            cols = raw.split("\t")
            if len(cols) > 2:
                keys.add(gen.key_indic(cols[2]))
        res[name] = (len(keys), len(keys & bank_keys))
    return res


def build():
    gen = load_gen()
    rows = tracked_rows(gen)
    bank_lines = [r.split("\t", 1) for r in gen.OUT.read_text(encoding="utf-8").splitlines()]
    bank_pairs = [(a.strip(), " ".join(b.split())) for a, b in bank_lines]
    if [(r[4], r[5]) for r in rows] != bank_pairs:
        raise SystemExit("bank.tsv is not what gen_hudhud_bank.read(2) builds: the sidecar would be wrong; run the generator first")
    hist = history_counts()
    at_first = source_sentences_at(gen, FIRST_ROUND_COMMIT)
    overlaps = overlap_sets(gen)
    seen = Counter()
    out = []
    for i, (lang, rnd, path, n, label, text) in enumerate(rows, 1):
        seen[(label, text)] += 1
        k = seen[(label, text)]
        first = next(c for c, cnt in hist if cnt[(label, text)] >= k)
        if gen.key_indic(text) in at_first:
            pool = "AI_AGENT_POOL"
            why = f"round{rnd}"
        else:
            pool = "UNKNOWN"
            why = f"round{rnd}_line_added_after_{FIRST_ROUND_COMMIT}_authorship_not_recorded"
        notes = [f"lang={lang}", why, f"src={path.relative_to(ROOT).as_posix()}:{n}"]
        if k > 1:
            notes.append("duplicate_of_earlier_row")
        sets = sorted(overlaps.get(gen.key_indic(text), ()))
        if sets:
            notes.append("also_in=" + "+".join(sets))
        out.append([str(i), row_hash(label, text), label, pool, first, ";".join(notes)])
    bank_keys = {gen.key_indic(r[5]) for r in rows}
    return out, pool_overlap(gen, bank_keys)


def render(rows, pools):
    counts = Counter(r[3] for r in rows)
    total = len(rows)
    unk = counts.get("UNKNOWN", 0)
    lines = [
        "# Provenance sidecar of the bank (master plan v2, track B). Written by scripts/experiments/v2_exam/make_bank_provenance.py; do not edit by hand.",
        "# One line per row of shared/src/jvmSharedTest/resources/hudhud/bank.tsv, same order. No sentence is stored here, only the hash of 'label TAB sentence' (sha256, 16 hex).",
        f"# Rows: {total}. UNKNOWN: {unk} ({100 * unk / total:.2f} percent). "
        + ", ".join(f"{k}: {counts.get(k, 0)}" for k in ("GENERATOR_SCRIPT", "AI_AGENT_POOL", "OWNER")) + ".",
        "# Evidence: scripts/gen_hudhud_bank.py (assembles only; round 1 'written by Claude Fable on the owner's yes'), docs/hudhud-rights-register.tsv RS-02 (the bank's two rounds are Claude outputs), git history of the bank and of shared/hudhud.",
        "# GENERATOR_SCRIPT = 0: the generator writes no sentence. OWNER = 0: no repository file records an owner-written line in the bank.",
        f"# UNKNOWN = a sentence added to a source file after {FIRST_ROUND_COMMIT} (commit 8381c45d): the commit is by Claude but no file says who wrote the lines.",
        "# AI_AGENT_POOL here means: written by an AI in this project's sessions (the two rounds), not one of the later W5 agent pools. Pools compared with the bank (distinct sentences, in the bank):",
    ]
    for name, (n, hit) in pools.items():
        lines.append(f"#   {name}: {n}, {hit}")
    lines.append("# first_commit = the commit in which the row (counting duplicates) first stood in bank.tsv. also_in = the sentence is also in a measured set (scripts/hudhud_sets_overlap.tsv).")
    lines.append("\t".join(HEADER))
    lines += ["\t".join(r) for r in rows]
    return "\n".join(lines) + "\n"


def main():
    rows, pools = build()
    text = render(rows, pools)
    if "--check" in sys.argv:
        if not OUT.exists() or OUT.read_text(encoding="utf-8") != text:
            print("docs/bank-provenance.tsv is stale: run scripts/experiments/v2_exam/make_bank_provenance.py")
            return 1
        print(f"bank-provenance.tsv is current: {len(rows)} rows")
        return 0
    OUT.write_text(text, encoding="utf-8")
    c = Counter(r[3] for r in rows)
    print(f"wrote {OUT.relative_to(ROOT)}: {len(rows)} rows, " + ", ".join(f"{k}={v}" for k, v in sorted(c.items())))
    return 0


if __name__ == "__main__":
    sys.exit(main())
