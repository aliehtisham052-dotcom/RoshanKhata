#!/usr/bin/env python3
"""Leak checker (master plan v2, track B): is a candidate sentence already in the bank, in the dev pairs, or in a prompt example?

Run it before ANY case enters an exam or a prompt. A candidate is compared with every reference sentence three ways:

  exact       the same text after trimming and collapsing spaces (case kept)
  normalised  the same key_indic (gen_hudhud_bank's key: no case, no marks or punctuation; Devanagari/Bengali vowel signs kept)
  skeleton    the same text after names, items and numbers are masked (so "<name> ka balance" and "<other name> ka balance"
              meet); reported as a SHAPE overlap, not a leak, unless --fail-skeleton is given
  near        the Jaccard of the character 5-gram sets of the two keys is at least --near (default 0.80)

    python3 leakcheck.py CANDIDATE.tsv [--col text] [--bank PATH] [--pairs PATH] [--prompts PATH ...] [--near 0.8] [--report OUT.tsv]

CANDIDATE: a tsv with a header row naming the sentence column (--col, default: the first of text, sentence, utterance) or, with
no header, the LAST column; or a .md/.txt file (each non-empty line, bullets and quotes stripped, is a candidate).
--bank defaults to the bank file, --pairs to scripts/experiments/v2_exam/direction_pairs_dev.tsv, --prompts to nothing.
Exit 0: no exact, normalised or near hit. Exit 1: at least one (the report lists them). Exit 2: usage or file problem.
Standard library only; the n-gram index keeps a 13k-row bank times a few hundred candidates fast.
"""
import argparse
import difflib
import re
import sys
import unicodedata
from collections import defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
DEFAULT_BANK = ROOT / "shared/src/jvmSharedTest/resources/hudhud/bank.tsv"
DEFAULT_PAIRS = ROOT / "scripts/experiments/v2_exam/direction_pairs_dev.tsv"
TEXT_COLS = ("text", "sentence", "utterance")
NGRAM = 5
PLACEHOLDER = re.compile(r"\{[A-Za-z_]+\}")
DIGITS = re.compile(r"[0-9\u0966-\u096F\u06F0-\u06F9\u0660-\u0669]+")
# Names of the invented people of the dev pairs (any script) are masked in the skeleton; the generator's list is the one source.
_NAMES = None


def invented_names():
    global _NAMES
    if _NAMES is None:
        try:
            sys.path.insert(0, str(Path(__file__).resolve().parent))
            import gen_direction_pairs as g
            _NAMES = {w for trio in g.NAMES for w in trio}
        except Exception:
            _NAMES = set()
    return _NAMES


def collapse(text):
    return " ".join(text.split())


def key_indic(text):
    """The same key as scripts/gen_hudhud_bank.py key_indic (a test holds the two equal)."""
    t = unicodedata.normalize("NFD", text.lower())
    t = "".join(c for c in t if unicodedata.category(c)[0] not in "MP" or (unicodedata.category(c)[0] == "M" and 0x0900 <= ord(c) <= 0x09FF))
    return " ".join(t.split())


def skeleton(text):
    t = PLACEHOLDER.sub(" NAME ", text)
    names = invented_names()
    toks = [("NAME" if w in names else w) for w in collapse(t).split()]
    return key_indic(DIGITS.sub("0", " ".join(toks)))


def grams(key, n=NGRAM):
    s = f" {key} "
    if len(s) <= n:
        return {s}
    return {s[i:i + n] for i in range(len(s) - n + 1)}


def jaccard(a, b):
    if not a or not b:
        return 0.0
    return len(a & b) / len(a | b)


def clean_line(raw):
    s = raw.strip()
    s = re.sub(r"^(?:[-*+>]|\d+[.)])\s+", "", s)
    s = s.strip().strip("`\"'\u201c\u201d")
    return s.strip()


def read_sentences(path, col=None):
    """[(origin, sentence)] of a file. tsv: header-named column or last column; md/txt: one candidate per non-empty line."""
    path = Path(path)
    out = []
    lines = path.read_text(encoding="utf-8").splitlines()
    if path.suffix.lower() in (".md", ".txt"):
        for i, raw in enumerate(lines, 1):
            s = clean_line(raw)
            if s and not s.startswith("#"):
                out.append((f"{path.name}:{i}", s))
        return out
    rows = [(i, raw.split("\t")) for i, raw in enumerate(lines, 1) if raw.strip() and not raw.startswith("#")]
    if not rows:
        return out
    header = [c.strip().lower() for c in rows[0][1]]
    wanted = [col.lower()] if col else list(TEXT_COLS)
    idx = next((header.index(w) for w in wanted if w in header), None)
    if idx is not None:
        rows = rows[1:]
    for i, cols in rows:
        k = idx if idx is not None else len(cols) - 1
        if k < len(cols) and cols[k].strip():
            out.append((f"{path.name}:{i}", collapse(cols[k])))
    return out


class Reference:
    """One set of reference sentences with its three lookups."""

    def __init__(self, name, sentences):
        self.name = name
        self.items = list(sentences)
        self.exact, self.norm, self.skel = defaultdict(list), defaultdict(list), defaultdict(list)
        self.index = defaultdict(list)
        self.keys, self.grams = [], []
        for i, (origin, s) in enumerate(self.items):
            self.exact[collapse(s)].append(i)
            k = key_indic(s)
            self.keys.append(k)
            self.norm[k].append(i)
            self.skel[skeleton(s)].append(i)
            g = grams(k)
            self.grams.append(g)
            for x in g:
                self.index[x].append(i)

    def near(self, key, threshold):
        """(best score, reference index) of the closest reference at or above [threshold], else (best score, None).
        The score is the Jaccard of the character 5-gram sets; for a SHORT key (30 characters or less, where one letter moves
        many 5-grams) it is also the difflib similarity when that is at least 0.9."""
        g = grams(key)
        hits = defaultdict(int)
        for x in g:
            for i in self.index.get(x, ()):
                hits[i] += 1
        best = (0.0, None)
        short = len(key) <= 30
        for i, shared in sorted(hits.items(), key=lambda kv: -kv[1])[:400]:
            if not short and shared / max(len(g), len(self.grams[i])) < threshold:
                continue    # Jaccard <= shared / max(set sizes): cannot reach the threshold
            j = jaccard(g, self.grams[i])
            if short and len(self.keys[i]) <= 40:
                ratio = difflib.SequenceMatcher(None, key, self.keys[i]).ratio()
                if ratio >= 0.9:
                    j = max(j, ratio)
            if j > best[0]:
                best = (j, i)
        return best if best[0] >= threshold else (best[0], None)


def check(candidates, references, near=0.80):
    """For each candidate (origin, text): list of hit dicts (reference, level, ref_origin, score). Levels: exact, normalised, near, skeleton."""
    report = []
    for origin, text in candidates:
        hits = []
        key = key_indic(text)
        sk = skeleton(text)
        for ref in references:
            if collapse(text) in ref.exact:
                hits.append((ref.name, "exact", ref.items[ref.exact[collapse(text)][0]][0], 1.0))
            elif key in ref.norm:
                hits.append((ref.name, "normalised", ref.items[ref.norm[key][0]][0], 1.0))
            else:
                score, i = ref.near(key, near)
                if i is not None:
                    hits.append((ref.name, "near", ref.items[i][0], round(score, 3)))
                elif sk in ref.skel:
                    hits.append((ref.name, "skeleton", ref.items[ref.skel[sk][0]][0], 1.0))
        report.append((origin, text, hits))
    return report


def self_duplicates(candidates):
    """Candidates that repeat an earlier candidate (normalised): [(origin, earlier origin)]."""
    seen, dup = {}, []
    for origin, text in candidates:
        k = key_indic(text)
        if k in seen:
            dup.append((origin, seen[k]))
        else:
            seen[k] = origin
    return dup


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[1])
    ap.add_argument("candidate")
    ap.add_argument("--col")
    ap.add_argument("--bank", default=str(DEFAULT_BANK))
    ap.add_argument("--pairs", default=str(DEFAULT_PAIRS))
    ap.add_argument("--prompts", nargs="*", default=[])
    ap.add_argument("--near", type=float, default=0.80)
    ap.add_argument("--report")
    ap.add_argument("--fail-skeleton", action="store_true", help="a shape overlap also fails the run")
    ap.add_argument("--skip-self", action="store_true", help="the candidate file is the pairs file itself: do not compare it with itself")
    a = ap.parse_args(argv)
    try:
        cands = read_sentences(a.candidate, a.col)
        refs = []
        if Path(a.bank).exists():
            refs.append(Reference("bank", read_sentences(a.bank)))
        if Path(a.pairs).exists() and not (a.skip_self or Path(a.pairs).resolve() == Path(a.candidate).resolve()):
            refs.append(Reference("pairs", read_sentences(a.pairs)))
        for p in a.prompts:
            refs.append(Reference(f"prompt:{Path(p).name}", read_sentences(p)))
    except (OSError, UnicodeDecodeError) as e:
        print(f"leakcheck: {e}", file=sys.stderr)
        return 2
    if not cands:
        print("leakcheck: the candidate file has no sentence", file=sys.stderr)
        return 2
    report = check(cands, refs, a.near)
    dups = self_duplicates(cands)
    bad_levels = {"exact", "normalised", "near"} | ({"skeleton"} if a.fail_skeleton else set())
    lines = ["candidate\tlevel\treference\treference_origin\tscore\ttext"]
    n_bad = n_skel = 0
    for origin, text, hits in report:
        flagged = [h for h in hits if h[1] in bad_levels]
        n_bad += bool(flagged)
        n_skel += any(h[1] == "skeleton" for h in hits)
        for ref, level, rorigin, score in hits:
            lines.append(f"{origin}\t{level}\t{ref}\t{rorigin}\t{score}\t{text}")
    for origin, earlier in dups:
        lines.append(f"{origin}\tself_duplicate\tcandidate\t{earlier}\t1.0\t")
    body = "\n".join(lines) + "\n"
    if a.report:
        Path(a.report).write_text(body, encoding="utf-8")
    else:
        print(body, end="")
    print(f"leakcheck: {len(cands)} candidates, {n_bad} with an exact/normalised/near hit, {n_skel} with a shape (skeleton) overlap, "
          f"{len(dups)} repeated inside the file; references: {', '.join(f'{r.name}={len(r.items)}' for r in refs)}", file=sys.stderr)
    return 1 if (n_bad or dups) else 0


if __name__ == "__main__":
    sys.exit(main())
