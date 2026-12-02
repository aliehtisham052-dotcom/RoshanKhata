#!/usr/bin/env python3
"""The leak scan's prefilter (hudhud_sets._LeakIndex, _indexed_leak_hits; 2 Dec 2026) must change NOTHING: every hit of the filtered
scan is a hit of the unfiltered one (hudhud_sets._unfiltered_leak_extra_hits, leak_hits) and the other way round, with the same
rules, the same `exact`, the same drop/report action and the same order.

Run it as   python3 -I scripts/test_hudhud_prefilter.py   (the module form `python3 -m scripts.test_hudhud_prefilter` fails: scripts
is not a package) or, with the other hudhud tests,   python3 -I -m unittest discover -s scripts -p 'test_hudhud_*.py'

What is held:
  * the real rows the repository scans (train, heldout, owner, review: the tracked files under shared/), a sample by default,
    all of them with HUDHUD_PREFILTER_FULL=1 (about five minutes: the unfiltered scan compares every pair);
  * invented fuzz sets (Urdu, Roman Urdu and ASCII words; empty, one-letter and repeated-word strings; near-copies made to land at
    the thresholds 0.79 / 0.80 for the 3-grams and the words and at 0.84 / 0.85 for the edit similarity);
  * EVERY key of the alphabet "ab " (a, b, space) of 0 to 7 characters (1,035 keys, about 1.07 M pairs) against all of them, both as
    leak_extra_hits against the unfiltered function and as _indexed_leak_hits against leak_hits (the 3-gram hits included), and the
    same with each probe direction of the index alone (the other direction's postings emptied; candidates of 0..5 characters), and crafted pairs that only the
    word probe, or only the 3-gram size test, lets through;
  * leak_hits against its indexed twin on every candidate, the 3-gram hits included (a pair that fires any rule and is skipped
    shows up there, sparse rows too), the REPORT / refuse split of the gate, and the ledger's and the gate's output byte for byte,
    with no traceback and no sentence in it.

Mutation proof (done by hand, 2 Dec 2026, in a copy of scripts/ in a temporary folder; the repository's file is never touched): 12
single mutants of the prefilter (a slack, a ceiling, a length test, the sparse rows, the gram order, both word probes, one probe
direction, the final sort, `exact`, the word prefix, the sparse test, the 3-gram size test) and 6 of them again with one probe
direction removed. The mutants this file kills, and the survivors with the reason each is equivalent (a bound wrong in ONE probe
direction is covered by the other direction on purpose, so it only shows when that direction is removed as well), are listed in the
comment block at the end of this file. Only invented strings and the repository's own committed rows are read; no sealed, reserve or
owner file."""
import importlib.util
import io
import itertools
import os
import random
import re
import shutil
import subprocess
import tempfile
import unittest
from collections import Counter, defaultdict
from contextlib import redirect_stdout
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent
FULL = os.environ.get("HUDHUD_PREFILTER_FULL") == "1"


def _load(name):
    spec = importlib.util.spec_from_file_location(name, HERE / f"{name}.py")
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


S = _load("hudhud_sets")
L = _load("hudhud_claude_input_ledger")
C = _load("hudhud_cycle")
OUT = ROOT / ("build/hudhud-prefilter-test" + os.environ.get("HUDHUD_TEST_RUN", ""))  # one folder per run (2 Dec 2026)

# ---------------------------------------------------------------------------------------------------------------------------------
# Invented words (no real name, no phone).
ROMAN = ("kal subah shaam raat dukaan bazaar paise jama udhaar hisaab kitab maal saaman mangwa dikhao likho band khula aaj parson "
         "pichle mahine sab saaf bill bijli khata baqaya wapas diya liya hai tha the ka ki ke ko ne se par mein kya kitna kaun "
         "kab kahan mera tera uska hamara unka ghar gaon sheher gaadi mazdoori fasal beej khaad dawai").split()
URDU = ("کل صبح شام رات دکان بازار پیسے جمع ادھار حساب کتاب مال سامان منگوا دکھاؤ لکھو بند کھلا آج پرسوں پچھلے مہینے سب صاف بجلی "
        "کھاتہ باقی واپس دیا لیا ہے تھا کا کی کے کو نے سے پر میں کیا کتنا کون کب کہاں میرا").split()
ENGLISH = ("total received balance stock register today yesterday morning evening shop market cash credit paid unpaid bill invoice "
           "customer supplier show me the list of all items sold this month last week please").split()
MISC = ["{NAME}", "{ITEM}", "Ali Raza", "Urea", "DAP", "500", "1,200", "12.5", "2024", "x1", "q", "a", "i", "o"]
FILLER = ["zxqv", "wkjh", "pfdg", "ngtr", "bvcx", "mlpo", "yhnj", "ujmk", "tgbv", "rfvc", "edcx", "wsza", "qazx", "plmo", "okmn"]


def sentence(rng, vocab, lo=3, hi=9):
    return " ".join(rng.choice(vocab) for _ in range(rng.randint(lo, hi)))


def substitute(rng, text, n):
    """text with n of its letters swapped for another letter (the length is kept)."""
    chars = list(text)
    spots = [i for i, c in enumerate(chars) if c.isalpha()]
    rng.shuffle(spots)
    for i in spots[:n]:
        pool = "abcdefghijklmnopqrstuvwxyz" if chars[i].isascii() else "کلمنوہیبپتٹ"
        chars[i] = rng.choice([c for c in pool if c != chars[i]])
    return "".join(chars)


def edit_ops(rng, text, n):
    """text with n single-letter edits (substitute, insert or delete), the length moving by up to n."""
    chars = list(text)
    for _ in range(n):
        if not chars:
            break
        i = rng.randrange(len(chars))
        op = rng.choice("sid")
        if op == "s":
            chars[i] = rng.choice("abcdefghijklmnopqrstuvwxyz")
        elif op == "i":
            chars.insert(i, rng.choice("abcdefghijklmnopqrstuvwxyz"))
        else:
            del chars[i]
    return "".join(chars)


def swap_words(rng, text, a):
    """text with a of its words replaced by words nothing else has (the word Jaccard falls to (n - a) / (n + a))."""
    words = text.split()
    for i in rng.sample(range(len(words)), min(a, len(words))):
        words[i] = rng.choice(FILLER) + str(rng.randrange(10 ** 6))
    return " ".join(words)


def gram_jaccard(a, b):
    ga, gb = S._leak_prep(a)[1], S._leak_prep(b)[1]
    return len(ga & gb) / len(ga | gb)


def word_jaccard(a, b):
    wa, wb = S._leak_prep(a)[2], S._leak_prep(b)[2]
    return len(wa & wb) / len(wa | wb)


def edit_similarity(a, b):
    longer = max(len(a), len(b))
    return 1 - S._edit_distance_within(a, b, longer) / longer


def near_threshold_variants(rng, text):
    """Copies of [text] whose 3-gram Jaccard, word Jaccard or edit similarity lands next to 0.80 / 0.85 (both sides of it)."""
    out = []
    k = S.near_key(text)
    if len(k) < 6:
        return out
    # a few letters changed one by one: keep what lands near the thresholds
    chars = list(text)
    spots = [i for i, c in enumerate(chars) if c.isalpha()]
    rng.shuffle(spots)
    for i in spots[:12]:
        chars[i] = rng.choice([c for c in "abcdefghijklmnopqrstuvwxyz" if c != chars[i]]) if chars[i].isascii() else "ک"
        v = "".join(chars)
        kv = S.near_key(v)
        if kv and (0.77 <= gram_jaccard(k, kv) <= 0.83 or 0.82 <= edit_similarity(k, kv) <= 0.88):
            out.append(v)
    # exactly the edit limit and one more (similarity 0.85 and just under)
    limit = 3 * len(k) // 20
    for n in (limit, limit + 1):
        if 0 < n <= len(spots):
            out.append(substitute(rng, text, n))
    # word Jaccard near 0.8: n words, a swapped
    n = len(text.split())
    for a in (1, 2, 3):
        if a < n:
            out.append(swap_words(rng, text, a))
    return out


def boundary_pairs(rng, vocab):
    """(protected, candidate) pairs whose word Jaccard is (n - a) / (n + a) for the sizes that straddle 4/5: 4 + 1 (exactly 0.8),
    9 and 1 (0.8), 17 and 2 (15/19 = 0.789), 14 and 1, 24 and 3 (0.78), 19 and 2 (0.81), 29 and 3 ..."""
    out = []
    for n, a in ((4, 1), (9, 1), (9, 2), (14, 1), (14, 2), (17, 2), (17, 1), (19, 2), (24, 3), (24, 2), (29, 3), (29, 2), (5, 1)):
        for _ in range(4):
            words = [rng.choice(vocab) for _ in range(n)]
            words = list(dict.fromkeys(words))
            while len(words) < n:
                words.append(rng.choice(FILLER) + str(rng.randrange(10 ** 4)))
            base = " ".join(words)
            out.append((base, swap_words(rng, base, a)))
            if n == 4:
                out.append((base, base + " " + rng.choice(FILLER) + "9"))          # 4 words against 5: all four shared
    return out


def fuzz_set(seed, n_protected, n_cands, vocab, lo=3, hi=9, long_share=0.15):
    """(protected texts, candidate texts, pairs made on purpose): invented, with near-copies at the thresholds, degenerate strings
    and exact copies."""
    rng = random.Random(seed)
    prot = []
    while len(prot) < n_protected:
        if rng.random() < long_share:
            prot.append(sentence(rng, vocab, 14, 24))      # long: the word Jaccard can sit at 15/19, 16/20, 17/21 ...
        else:
            prot.append(sentence(rng, vocab, lo, hi))
    degenerate = ["", " ", "a", "ab", "q", "aaaaaaaaaaaaaaaaaaaa", "aaaaaaaaaaaaaaaaaaab", "ab ab ab ab ab ab ab ab", "kya kya kya kya kya kya",
                  "a b c d e f g h", "a b c d", "a b c d e", "1 2 3 4 5", "{NAME}", "{NAME} {ITEM}", "abababababababababab",
                  "abababababababababac", "x" * 200, "x" * 199 + "y", "kal subah    dukaan\tband hai", "کل​صبح دکان بند ہے",
                  "AB ab Ab aB", "ab, ab; ab. ab!", "q q q q q q q q q q q q"]
    prot += degenerate
    cands = []
    pairs = []
    for base, variant in boundary_pairs(rng, vocab):
        prot.append(base)
        cands.append(variant)
        pairs.append((variant, base))
    while len(cands) < n_cands:
        base = rng.choice(prot)
        mode = rng.random()
        if mode < 0.10:
            cands.append(base)                                           # an exact copy
        elif mode < 0.30:
            cands.append(substitute(rng, base, rng.randint(1, 6)))
        elif mode < 0.45:
            cands.append(edit_ops(rng, base, rng.randint(1, 5)))
        elif mode < 0.55:
            cands.append(" ".join(reversed(base.split())) or base)       # reordered: the word rule only
        elif mode < 0.75:
            made = near_threshold_variants(rng, base)
            cands += made
            pairs += [(v, base) for v in made]
        elif mode < 0.80:
            cands.append(base.upper() + " ")
        elif mode < 0.90:
            cands.append(sentence(rng, vocab, lo, hi))
        else:
            cands.append(swap_words(rng, base, rng.randint(1, 3)))
    cands += degenerate
    cands += [d + "x" for d in degenerate] + [d[:-1] for d in degenerate if d]
    return prot, cands, pairs


def labelled(texts, seed, labels=("l1", "l2", "", None)):
    rng = random.Random(seed)
    return [(t, rng.choice(labels)) for t in texts]


def as_protected(rows, tag):
    return [(t, lab, f"{tag}:{i}") for i, (t, lab) in enumerate(rows)]


def as_candidates(rows, tag):
    return [(f"{tag}{i}", t, lab) for i, (t, lab) in enumerate(rows)]


# ---------------------------------------------------------------------------------------------------------------------------------
class Fuzz(unittest.TestCase):
    """Invented strings: the filtered scan equals the unfiltered one, hit for hit."""

    @classmethod
    def setUpClass(cls):
        words = ROMAN + URDU + ENGLISH + MISC
        cls.sets = {
            "mixed": fuzz_set(7, 1000, 1400, words),
            "templated": fuzz_set(11, 350, 550, ROMAN[:14] + ["{NAME}", "a"], 2, 7, 0.3),    # few words: hits everywhere
            "urdu": fuzz_set(5, 200, 300, URDU, 2, 8),
            "ascii": fuzz_set(3, 200, 300, ENGLISH + ["a", "i", "x"], 2, 10),
        }

    def test_the_fuzz_sets_are_big_and_sit_at_the_thresholds(self):
        n = sum(len(p) + len(c) for p, c, _ in self.sets.values())
        self.assertGreaterEqual(len(self.sets["mixed"][0]) + len(self.sets["mixed"][1]), 2000)
        self.assertGreaterEqual(n, 4000)
        # near-copies at the thresholds really are in the sets (a test that never reaches 0.79 / 0.80 / 0.84 / 0.85 proves nothing)
        seen = {"gram79": 0, "gram80": 0, "word79": 0, "word80": 0, "edit84": 0, "edit85": 0}
        for prot, cands, pairs in self.sets.values():
            for c, b in pairs:
                ck, bk = S.near_key(c), S.near_key(b)
                if not ck or not bk:
                    continue
                g, w = gram_jaccard(ck, bk), word_jaccard(ck, bk)
                longer = max(len(ck), len(bk))
                limit = 3 * longer // 20
                d = S._edit_distance_within(ck, bk, limit + 1)           # limit + 1 means "more than the limit"
                seen["gram79"] += 0.785 <= g < 0.8
                seen["gram80"] += 0.8 <= g < 0.815
                seen["word79"] += 0.78 <= w < 0.8
                seen["word80"] += 0.8 <= w < 0.82
                seen["edit85"] += d <= limit and d == limit              # exactly the edit limit: similarity just over 0.85
                seen["edit84"] += d == limit + 1                         # one over: just under
        for name, count in seen.items():
            self.assertGreaterEqual(count, 5, f"the fuzz has too few pairs at {name}: {seen}")

    def test_every_candidate_gets_the_same_hits_as_leak_hits_including_the_3_gram_ones(self):
        for name, (prot_t, cand_t, _) in self.sets.items():
            protected = as_protected(labelled(prot_t, 1), "p")
            index = S._LeakIndex([S._nk(t) for t, _, _ in protected])
            hit_rules = set()
            for cid, text, lab in as_candidates(labelled(cand_t, 2), "c"):
                want = S.leak_hits(text, lab, protected)
                got = S._indexed_leak_hits(text, lab, protected, index)
                self.assertEqual(got, want, f"{name} {cid}")
                hit_rules.update(tuple(h["rules"]) for h in want)
            # the set exercised every kind of hit, so equality is not vacuous
            if name in ("mixed", "templated"):
                for rules in (("char3", "word", "edit"), ("char3", "edit"), ("char3", "word"), ("word",), ("edit",)):
                    self.assertIn(rules, hit_rules, f"{name}: no hit of kind {rules}: {sorted(hit_rules)}")

    def test_leak_extra_hits_equals_the_unfiltered_function(self):
        for name in ("mixed", "templated"):
            prot_t, cand_t, _ = self.sets[name]
            protected = as_protected(labelled(prot_t, 3), "p")
            cands = as_candidates(labelled(cand_t[:500], 4), "c")
            want = S._unfiltered_leak_extra_hits(iter(cands), iter(protected))
            got = S.leak_extra_hits(iter(cands), iter(protected))       # iterators: nothing may be read twice
            self.assertEqual(got, want, name)
            self.assertGreater(len(want), 50, name)
            self.assertEqual({h["action"] for h in want}, {"drop", "report"}, name)        # both the refusal and the report
            self.assertTrue(all("char3" not in h["rules"] for h in got))
            self.assertTrue(all(set(h) == {"source_id", "rules", "exact", "action", "candidate_id"} for h in got))   # ids only

    def test_repeated_calls_and_the_label_rule(self):
        prot_t, cand_t, _ = self.sets["templated"]
        protected = as_protected(labelled(prot_t[:150], 5), "p")
        cands = as_candidates(labelled(cand_t[:150], 6), "c")
        first = S.leak_extra_hits(cands, protected)
        self.assertEqual(S.leak_extra_hits(cands, protected), first)           # a list may be passed twice
        # a protected row with no comparable label can only be reported (never dropped) by a word/edit-only hit
        none = [(t, None, i) for t, _, i in protected]
        self.assertEqual({h["action"] for h in S.leak_extra_hits(cands, none)}, {"report"})
        self.assertEqual(S.leak_extra_hits(cands, none), S._unfiltered_leak_extra_hits(cands, none))
        self.assertEqual(S.leak_extra_hits([], protected), [])
        self.assertEqual(S.leak_extra_hits(cands, []), [])


class Edges(unittest.TestCase):
    """Hand-made pairs on the thresholds, each equal to leak_rules and found by the index."""

    def check(self, a, b):
        prot = [(b, "x", "p0")]
        idx = S._LeakIndex([S._nk(b)])
        got = S._indexed_leak_hits(a, "x", prot, idx)
        self.assertEqual(got, S.leak_hits(a, "x", prot), (a, b))
        return got

    def test_word_jaccard_exactly_four_fifths_with_the_smallest_sizes(self):
        got = self.check("a b c d", "a b c d e")                          # 4 / 5 words
        self.assertEqual([h["rules"] for h in got], [["word"]])
        self.assertEqual(self.check("a b c d e", "a b c d")[0]["rules"], ["word"])
        self.assertEqual(self.check("a b c d", "a b c e f"), [])          # 3 / 6
        self.check("k1 k2 k3 k4 k5 k6 k7 k8 k9", "k1 k2 k3 k4 k5 k6 k7 k8 z")      # 8 / 10 words

    def test_edit_exactly_at_the_limit_and_one_over(self):
        base = "abcdefghijklmnopqrst"           # 20 letters: limit 3
        at = "abXdeYghijklmnoZqrst"
        over = "abXdeYghijklmnoZqrsW"
        self.assertEqual([h["rules"] for h in self.check(at, base)], [["edit"]])
        self.assertEqual(self.check(over, base), [])

    def test_equal_empty_and_sparse_keys(self):
        self.assertEqual(self.check("kal subah", "kal subah")[0]["rules"], ["char3", "word", "edit"])
        self.assertEqual(self.check("", "kal subah"), [])
        self.assertEqual(self.check("kal subah", ""), [])
        for a, b in (("abababababababababab", "abababababababababac"), ("aaaaaaaaaaaaaaaaaaaa", "aaaaaaaaaaaaaaaaaaab"),
                     ("x" * 200, "x" * 199 + "y"), ("q q q q q q q q q q q q", "q q q q q q q q q q q")):
            self.check(a, b)
            self.check(b, a)

    def test_identical_protected_keys_each_give_a_hit_in_the_protected_order(self):
        prot = [("kal subah dukaan band", "a", "p0"), ("zzz", None, "p1"), ("kal subah dukaan band", "b", "p2"),
                ("KAL subah dukaan band", None, "p3")]
        idx = S._LeakIndex([S._nk(t) for t, _, _ in prot])
        got = S._indexed_leak_hits("kal subah dukaan band", "b", prot, idx)
        self.assertEqual(got, S.leak_hits("kal subah dukaan band", "b", prot))
        self.assertEqual([h["source_id"] for h in got], ["p0", "p2", "p3"])


def tight_lengths():
    """Key lengths where the edit limit of a pair of equal length is also the largest limit any partner of that length can have: the
    filter's slack (3 limits) is then exactly the grams `limit` substitutions spoil, no gram to spare."""
    return [n for n in range(7, 160) if 3 * n // 20 >= 1 and 3 * n // 20 == 3 * (20 * n // 17) // 20]


def key_of_length(rng, n):
    words = []
    while len(" ".join(words)) < n:
        words.append(rng.choice(ROMAN))
    text = " ".join(words)[:n]
    return text[:-1] + "e" if text.endswith(" ") else text


class Adversarial(unittest.TestCase):
    """Pairs on the edit limit built so that the grams they do NOT share are the rarest ones of the index (protected rows made of the
    shared grams make those common, rows holding the unshared grams make them known and rare): a prefix one gram short, or a slack
    one edit short, misses the pair; the right bounds find it, from either side."""

    def adversarial(self, x, y):
        gx, gy = S._grams(x), S._grams(y)
        rows = [x]
        for g in gx & gy:
            if g.strip():
                rows += [f"{g.strip()} j{i}" for i in range(5)]
        for g in (gx ^ gy):
            if g.strip():
                rows.append(g.strip() + " dd")
        wx, wy = set(x.split()), set(y.split())          # the same for the words: the shared ones common, the others known and rare
        for w in wx & wy:
            rows += [f"{w} j{i}" for i in range(5)]
        for w in wx ^ wy:
            rows.append(w + " dd")
        return list(dict.fromkeys(rows))

    def pairs(self):
        rng = random.Random(21)
        lengths = tight_lengths()
        out = []
        for _ in range(400):
            n = rng.choice(lengths)
            base = key_of_length(rng, n)
            limit = 3 * n // 20
            if rng.random() < 0.6:
                spots = [i for i in range(2, n - 2) if base[i].isalpha()]
                rng.shuffle(spots)
                chosen = []
                for i in spots:
                    if all(abs(i - j) >= 3 for j in chosen):
                        chosen.append(i)
                    if len(chosen) == limit:
                        break
                chars = list(base)
                for k, i in enumerate(chosen):
                    chars[i] = "qzx"[k % 3]
                out.append(("".join(chars), base))
            else:
                out.append((base, edit_ops(rng, base, limit)))
        return out

    def test_tight_pairs_are_found_from_either_side_with_the_same_hits(self):
        fired = 0
        for x, y in self.pairs():
            kx, ky = S.near_key(x), S.near_key(y)
            if not kx or not ky:
                continue
            for a, b in ((kx, ky), (ky, kx)):
                rows = self.adversarial(a, b)
                protected = [(t, None, f"r{i}") for i, t in enumerate(rows)]
                keys = [S._nk(t) for t, _, _ in protected]
                want = S.leak_hits(b, None, protected)
                for mode, emptied in PROBE_DIRECTIONS.items():          # both probe directions, then each of them alone
                    got = S._indexed_leak_hits(b, None, protected, index_without(keys, *emptied))
                    self.assertEqual(got, want, (mode, len(a), len(b)))
                fired += any(h["source_id"] == "r0" and "edit" in h["rules"] for h in want)
        self.assertGreater(fired, 300, "the adversarial pairs did not fire the edit rule")


def small_alphabet_keys(max_len=7):
    """Every key of the alphabet "ab " (a, b, space) of 0..max_len characters, the spaces folded as near_key folds them (no leading,
    trailing or double space): 1,035 keys for max_len 7. Short enough to take every pair, rich enough to hold single words, repeated
    words, reorderings, 3-gram twins and edit twins; none of them is changed by near_key."""
    return sorted({" ".join("".join(p).split()) for n in range(max_len + 1) for p in itertools.product("ab ", repeat=n)})


def index_without(keys, *postings):
    """A _LeakIndex of [keys] whose named postings (gfull, gpre, wfull, wpre) are emptied: the index as a filter with that probe
    direction removed. The attribute must exist and be filled first, so a rename or a lookup that is never reached fails loudly."""
    index = S._LeakIndex(keys)
    for name in postings:
        assert getattr(index, name), name
        setattr(index, name, defaultdict(list))
    return index


# The probe directions of the index, as the postings to empty: the candidate's prefix in the protected rows' full postings is
# "forward" (gfull, wfull), all of the candidate's grams and words in the protected rows' prefix postings is "reverse" (gpre, wpre).
PROBE_DIRECTIONS = {"both directions": (), "forward only": ("gpre", "wpre"), "reverse only": ("gfull", "wfull")}


class SmallAlphabetExhaustive(unittest.TestCase):
    """All 1,035 keys of the alphabet "ab " (0..7 characters) as candidates against all of them as the protected list: about 1.07 M
    pairs, no sampling. Both public functions are held to their references on every candidate, and each probe direction of the
    index is held to the reference alone. The protected labels alternate between "x" and None, the candidates carry "x": both the
    drop and the report action occur."""

    @classmethod
    def setUpClass(cls):
        cls.keys = small_alphabet_keys()
        cls.protected = [(k, "x" if i % 2 else None, i) for i, k in enumerate(cls.keys)]
        cls.candidates = [(i, k, "x") for i, k in enumerate(cls.keys)]
        cls.near = [S._nk(k) for k in cls.keys]
        cls.index = S._LeakIndex(cls.near)
        cls.reference = {k: S.leak_hits(k, "x", cls.protected) for k in cls.keys}

    def test_the_set_is_complete_unfolded_and_has_every_kind_of_hit(self):
        self.assertEqual(len(self.keys), 1035)
        self.assertEqual(self.near, self.keys)                                      # near_key changes none of them
        self.assertEqual(self.keys[0], "")
        kinds = Counter(tuple(h["rules"]) for hits in self.reference.values() for h in hits)
        for rules in (("char3", "word", "edit"), ("char3", "edit"), ("char3", "word"), ("char3",), ("word",), ("edit",)):
            self.assertGreaterEqual(kinds[rules], 30, f"too few hits of kind {rules}: {dict(kinds)}")
        self.assertEqual({h["action"] for hits in self.reference.values() for h in hits}, {"drop", "report"})
        self.assertGreater(sum(kinds.values()), 15000)

    def test_indexed_leak_hits_equals_leak_hits_for_every_candidate_including_the_3_gram_hits(self):
        for k in self.keys:
            self.assertEqual(S._indexed_leak_hits(k, "x", self.protected, self.index), self.reference[k], repr(k))

    def test_leak_extra_hits_equals_the_unfiltered_function_on_every_pair(self):
        want = S._unfiltered_leak_extra_hits(iter(self.candidates), iter(self.protected))
        got = S.leak_extra_hits(iter(self.candidates), iter(self.protected))
        self.assertEqual(got, want)
        self.assertGreater(len(want), 10000)
        self.assertTrue(any(h["rules"] == ["word"] for h in want))                  # the word-only hits are in it

    def test_each_probe_direction_alone_finds_every_hit(self):
        """The forward direction (the candidate's prefix in the protected rows' full postings) and the reverse one (all of the
        candidate's grams and words in the protected rows' prefix postings) are each sufficient: with the other emptied the hits
        are still the reference's. A probe loop that is missing, or a prefix that is one item short in one direction only, cannot
        hide behind the other direction here."""
        forward = index_without(self.near, "gpre", "wpre")
        reverse = index_without(self.near, "gfull", "wfull")
        for k in (k for k in self.keys if len(k) <= 5):           # candidates of 0..5 characters, against all 1,035 protected keys
            want = self.reference[k]
            self.assertEqual(S._indexed_leak_hits(k, "x", self.protected, forward), want, ("forward only", k))
            self.assertEqual(S._indexed_leak_hits(k, "x", self.protected, reverse), want, ("reverse only", k))

    def test_emptying_both_directions_does_lose_hits(self):
        """The emptying above really bites: with no postings at all only the sparse rows and the cheap tests are left."""
        none = index_without(self.near, "gfull", "wfull", "gpre", "wpre")
        lost = sum(S._indexed_leak_hits(k, "x", self.protected, none) != self.reference[k] for k in self.keys[::7])
        self.assertGreater(lost, 20)


class CraftedProbePairs(unittest.TestCase):
    """Small hand-made cases, each found by one probe or one test only, so that removing it fails here by name."""

    # (candidate, the protected keys, the key whose word-only hit is at stake): found by the word probes only. In the one-key index
    # the 3-gram probes find every pair, so each protected list holds the rows that make the shared grams common and the word rare
    # (the minimal lists were cut down from the 1,035-key set).
    WORD_ONLY = [
        ("a a b", ["aaa a b", "b a"], "b a"),
        ("a b", ["aaa a b", "b a"], "b a"),
        ("a ab", ["ab a", "abbba a", "bbbbbab"], "ab a"),
    ]
    # 3-gram pairs with |G| 5 against 4 (exactly 4/5), a length gap above the edit limit and a word count that fails the word size
    # test: only the 3-gram size test lets them through.
    CHAR3_SIZE_ONLY = [("a aaa", "aaa aaa"), ("a aba", "aba aba"), ("a ba", "a ba b"), ("a baa", "baa baa"), ("aaa a", "aaa aaa")]

    def hits_of(self, c, keys, index=None):
        protected = [(k, None, i) for i, k in enumerate(keys)]
        index = index or S._LeakIndex([S._nk(k) for k in keys])
        return S._indexed_leak_hits(c, "x", protected, index), S.leak_hits(c, "x", protected)

    def test_a_word_only_hit_is_found_by_the_word_probes_and_by_nothing_else(self):
        for c, keys, target in self.WORD_ONLY:
            got, want = self.hits_of(c, keys)
            at = keys.index(target)
            self.assertEqual([h["rules"] for h in want if h["source_id"] == at], [["word"]], (c, target))
            self.assertEqual(got, want, (c, target))                                            # the filter finds it
            no_words, want2 = self.hits_of(c, keys, index_without(keys, "wfull", "wpre"))
            self.assertNotEqual(no_words, want2, (c, target))                                    # without the word probes it is lost
            for postings in (("wfull",), ("wpre",)):                                             # either word direction alone is enough
                alone, want3 = self.hits_of(c, keys, index_without(keys, *postings))
                self.assertEqual(alone, want3, (c, target, postings))

    # Word prefix: five words against four, the fifth the rarest word of the index, the four shared ones common. The pair is a word
    # hit (4/5); the 3-gram probes are emptied so that only the word probes can find it. A word prefix one word short (the
    # candidate's own prefix, or the protected row's) holds the rare unshared word only and loses the pair.
    P4, P5 = "kal subah dukaan band", "kal subah dukaan band hai"
    COMMON = ["kal q1", "subah q2", "dukaan q3", "band q4"]

    def only_word_hits(self, hits):
        return [h for h in hits if "word" in h["rules"]]

    def test_the_word_prefix_is_long_enough_in_each_direction(self):
        forward_rows = [self.P4, "hai z1"] + self.COMMON                        # candidate P5: its prefix must reach a shared word
        reverse_rows = [self.P5] + self.COMMON                                  # candidate P4: P5's prefix must reach a shared word
        for candidate, rows, emptied, mode in ((self.P5, forward_rows, ("gfull", "gpre", "wpre"), "forward"),
                                               (self.P4, reverse_rows, ("gfull", "gpre", "wfull"), "reverse")):
            protected = [(k, None, i) for i, k in enumerate(rows)]
            index = index_without(rows, *emptied)
            want = self.only_word_hits(S.leak_hits(candidate, "x", protected))
            self.assertEqual([h["source_id"] for h in want], [0], mode)                 # the one word hit
            self.assertEqual(self.only_word_hits(S._indexed_leak_hits(candidate, "x", protected, index)), want, mode)

    # Sparse rows: a long text of few distinct 3-grams (`e`), edited at three letters into a text with many (`c`). With only the
    # reverse probe (the protected row's prefix) the row's own bound is no promise, so the row must be always near.
    SPARSE_PAIR = ("avaacaaaauaabaaaaaaav", "aaaacaaaaaaabaaaaaaaa")

    def test_a_sparse_protected_row_is_found_by_the_reverse_probe_because_it_is_always_near(self):
        c, e = self.SPARSE_PAIR
        index = index_without([e], "gfull", "wfull")
        self.assertEqual(index.sparse, [0])                                              # e is sparse ...
        self.assertGreater(len(S._leak_prep(c)[1]), S._slack(len(c)))                  # ... and c is not
        protected = [(e, None, 0)]
        want = S.leak_hits(c, "x", protected)
        self.assertEqual([h["rules"] for h in want], [["edit"]])
        self.assertEqual(S._indexed_leak_hits(c, "x", protected, index), want)
        index.sparse = []                                                                 # the same index without the sparse list
        self.assertNotEqual(S._indexed_leak_hits(c, "x", protected, index), want)

    def test_a_3_gram_pair_at_exactly_four_fifths_of_the_gram_counts_passes_the_size_test(self):
        for x, y in self.CHAR3_SIZE_ONLY:
            for c, p in ((x, y), (y, x)):
                gc, gp = len(S._leak_prep(c)[1]), len(S._leak_prep(p)[1])
                self.assertEqual(5 * min(gc, gp), 4 * max(gc, gp), (c, p))                       # exactly 4/5
                longer = max(len(c), len(p))
                self.assertGreater(abs(len(c) - len(p)), 3 * longer // 20, (c, p))              # the edit length test fails
                wc, wp = len(S._leak_prep(c)[2]), len(S._leak_prep(p)[2])
                self.assertLess(5 * min(wc, wp), 4 * max(wc, wp), (c, p))                       # the word size test fails
                got, want = self.hits_of(c, [p])
                self.assertEqual([h["rules"] for h in want], [["char3"]], (c, p))
                self.assertEqual(got, want, (c, p))                                              # still found: by the 3-gram size test


class RealRows(unittest.TestCase):
    """The repository's own committed rows (train as candidates, heldout / owner / review as the protected rows)."""

    @classmethod
    def setUpClass(cls):
        problems = []
        recs = S.records(S.Engine(), problems)
        cls.train = [r for r in recs if r["split"] == "train"]
        cls.measured = [r for r in recs if r["split"] in ("heldout", "owner", "review")]
        cls.problems = problems

    def test_the_rows_read_are_tracked_files(self):
        if not (ROOT / ".git").exists() or shutil.which("git") is None:
            self.skipTest("not a git checkout")
        tracked = set(subprocess.run(["git", "-C", str(ROOT), "ls-files", "--", "shared/src/jvmSharedTest/resources/hudhud", "shared/hudhud"],
                                     capture_output=True, text=True, check=True).stdout.split())
        for name in ("bank.tsv", "heldout.tsv", "owner_set.tsv", "review_d.tsv", "review_o.tsv"):
            self.assertIn(f"shared/src/jvmSharedTest/resources/hudhud/{name}", tracked, name)
        self.assertGreater(len(tracked), 10)

    def test_the_real_bank_gives_the_same_hits_filtered_and_unfiltered(self):
        self.assertGreater(len(self.train), 13000)
        self.assertGreater(len(self.measured), 4000)
        rng = random.Random(2)
        if FULL:
            cand_rows, prot_rows = self.train, self.measured
        else:
            cand_rows = self.train[::15]
            prot_rows = [r for r in self.measured if r["split"] == "heldout"] + \
                        [r for r in self.measured if r["split"] == "owner"][::3] + [r for r in self.measured if r["split"] == "review"][::3]
        protected = [(r["text"], S.comparable_label(r), r["source"]) for r in prot_rows]
        cands = [(r["id"], r["text"], r["meaning"]) for r in cand_rows]
        # near-copies of protected rows, so there are real edit-only and word-only hits to lose
        planted = []
        for i, (t, lab, _) in enumerate(protected[:: max(1, len(protected) // 300)]):
            planted.append((f"edit{i}", substitute(rng, t, 2), lab))
            planted.append((f"word{i}", " ".join(reversed(t.split())) or t, lab))
            planted.append((f"swap{i}", swap_words(rng, t, 1), None))
        cands += planted
        want = S._unfiltered_leak_extra_hits(iter(cands), iter(protected))
        got = S.leak_extra_hits(iter(cands), iter(protected))
        self.assertEqual(got, want)
        self.assertGreater(len(want), 20)
        self.assertTrue({"drop", "report"} <= {h["action"] for h in want})
        self.assertTrue({"word", "edit"} <= {r for h in want for r in h["rules"]})

    def test_the_whole_real_bank_against_the_measured_rows_agrees_on_a_sample_of_candidates_with_leak_hits(self):
        protected = [(r["text"], S.comparable_label(r), r["source"]) for r in self.measured]
        index = S._LeakIndex([S._nk(t) for t, _, _ in protected])
        for r in self.train[:: 120 if not FULL else 7]:
            self.assertEqual(S._indexed_leak_hits(r["text"], r["meaning"], protected, index),
                             S.leak_hits(r["text"], r["meaning"], protected), r["id"])


# ---------------------------------------------------------------------------------------------------------------------------------
class Outputs(unittest.TestCase):
    """The ledger's and the gate's output, byte for byte, with the prefilter and with the unfiltered function behind them."""

    @classmethod
    def setUpClass(cls):
        cls.tmp = Path(tempfile.mkdtemp())          # outside the repository
        recs = S.records(S.Engine(), [])
        cls.recs = recs
        rng = random.Random(9)
        bank = [r for r in recs if r["split"] == "train"]
        held = [r for r in recs if r["split"] == "heldout"]
        # a protected file (plain list): edited, reordered and 3-gram-near copies of bank rows, and unrelated invented rows
        rows = []
        for r in bank[:: len(bank) // 60]:
            rows.append(substitute(rng, r["text"], 2))
        for r in bank[7:: len(bank) // 40]:
            rows.append(" ".join(reversed(r["text"].split())))
        for r in bank[3:: len(bank) // 20]:
            rows.append(r["text"] + " x")
        rows += [sentence(rng, ROMAN) for _ in range(40)]
        cls.rows = [t for t in rows if t.strip() and "\t" not in t]
        (cls.tmp / "prot.txt").write_text("\n".join(cls.rows) + "\n", encoding="utf-8")
        cls.held = held

    @classmethod
    def tearDownClass(cls):
        shutil.rmtree(cls.tmp, ignore_errors=True)
        shutil.rmtree(OUT, ignore_errors=True)

    @staticmethod
    def reference_sets():
        mod = _load("hudhud_sets")
        mod.leak_extra_hits = mod._unfiltered_leak_extra_hits
        return mod

    def ledger(self, sets_module):
        add = self.tmp / "add.tsv"
        add.write_text("ur-Latn\tentry_got\t" + self.rows[3] + "\tclaude-input\tsituation=s1;label=human\n", encoding="utf-8")
        old = L._sets
        L._sets = lambda: sets_module
        try:
            buf = io.StringIO()
            with redirect_stdout(buf):
                rc = L.check(["--check", "--additions", str(add), "--sealed", str(self.tmp / "prot.txt"), "--include-bank"])
        finally:
            L._sets = old
        return rc, buf.getvalue()

    def test_the_ledger_with_include_bank_prints_the_same_bytes(self):
        rc1, said1 = self.ledger(_load("hudhud_sets"))
        rc2, said2 = self.ledger(self.reference_sets())
        self.assertEqual((rc1, said1), (rc2, said2))
        self.assertIn("rule hit (D37)", said1)
        self.assertIn("REPORT", said1)
        self.assertNotIn("Traceback", said1)
        for t in self.rows:                                    # id-only: no protected sentence in the output
            if len(t) > 10:
                self.assertNotIn(t, said1)
        self.assertRegex(said1, r"sealed prot\.txt:\d+: (word|edit|word\+edit) rule hit \(D37\) on Claude-input bank:\d+ \(sentence not shown\)")

    def gate(self, patch):
        OUT.mkdir(parents=True, exist_ok=True)
        add = OUT / "additions.tsv"
        lines = []
        for i, r in enumerate(self.held[::25][:40]):
            t = r["text"]
            variant = substitute(random.Random(i), t, 1) if i % 3 == 0 else (" ".join(reversed(t.split())) if i % 3 == 1 else t + " zz")
            lines.append(f"{r['language']}\t{r['meaning'] if i % 2 == 0 else 'other_label'}\t{variant}\tsynthetic\tk2:test;label=owner")
        add.write_text("\n".join(lines) + "\n", encoding="utf-8")
        (self.tmp / "gate_prot").mkdir(exist_ok=True)
        (self.tmp / "gate_prot/g.txt").write_text("\n".join(self.rows[:80]) + "\n", encoding="utf-8")
        old = C._load
        C._load = patch(old)
        try:
            buf = io.StringIO()
            with redirect_stdout(buf):
                rc = C.gate(["--additions", str(add), "--out", str(OUT / "run"), "--leak-only", "--sealed", str(self.tmp / "gate_prot")])
        finally:
            C._load = old
        filed = (OUT / "run/gate-leak-only.txt").read_text(encoding="utf-8")
        return rc, buf.getvalue(), filed

    def test_the_gate_leak_only_refuses_and_reports_the_same_rows_with_the_same_bytes(self):
        def keep(old):
            return old

        def reference(old):
            def load(name):
                mod = old(name)
                if name == "hudhud_sets":
                    mod.leak_extra_hits = mod._unfiltered_leak_extra_hits
                return mod
            return load

        a = self.gate(keep)
        b = self.gate(reference)
        self.assertEqual(a, b)
        rc, said, filed = a
        self.assertEqual(said.strip(), filed.strip())
        self.assertEqual(rc, 1)
        self.assertIn("LEAKAGE: the same label, drop the row", said)       # refused: a heldout row with the same label
        self.assertIn("REPORT: another label, a person decides", said)     # reported: another label (not a refusal)
        self.assertNotIn("Traceback", said)
        for r in self.held[::25][:40]:
            self.assertNotIn(r["text"], said)


if __name__ == "__main__":
    unittest.main(verbosity=1)


# ---------------------------------------------------------------------------------------------------------------------------------
# MUTATION RECORD (2 Dec 2026). Each mutant is one edit of a COPY of scripts/hudhud_sets.py in a temporary folder (the repository's
# file is never touched); SmallAlphabetExhaustive, CraftedProbePairs, Adversarial and Edges were run from the copy. 18 mutants, 18
# killed, no survivor:
#   A  slack of a key by its own length (not the partner's longest)   killed: Adversarial (the probe directions alone)
#   B  char3 `need` one too large (prefix one gram short)             killed: SmallAlphabetExhaustive.each_probe_direction_alone
#   C  edit length test strict (<)                                    killed: SmallAlphabetExhaustive (indexed == leak_hits; extra hits)
#   D  the sparse rows not always near                                killed: CraftedProbePairs.sparse_protected_row
#   E  gram order not the filter's fixed order                        killed: CraftedProbePairs (word-only pair; sparse pair)
#   F  BOTH word probes removed                                       killed: five tests (exhaustive x3, direction, word crafted x2)
#   G  the reverse probe direction removed (gpre, wpre)               killed: direction test, word crafted pair, Adversarial
#   H  the final sort of the hits removed                             killed: SmallAlphabetExhaustive (indexed == leak_hits)
#   I  `exact` always True                                            killed: SmallAlphabetExhaustive and the older tests
#   J  word `need` one too large (word prefix one word short)         killed: CraftedProbePairs.word_prefix_is_long_enough
#   K  sparse only when need_e < 0 (not < 1)                          killed: CraftedProbePairs.sparse_protected_row (index.sparse)
#   L  char3 size test strict (>)                                     killed: SmallAlphabetExhaustive (indexed == leak_hits), 3-gram size pair
#   G+A, G+B, G+D, G+J, G+K, G+L  (the reverse direction removed as well)  killed: all six, each by its own test as well as by G's
# Six of these (A, B, D, J, K and G itself) change NO output of the real index, because each probe direction is sufficient alone by
# design (see the comment above `_slack` in hudhud_sets.py): the other direction covers a bound that is wrong in one. They are killed
# here because the tests empty one direction's postings on a test-owned index (index_without) and hold the rest to leak_hits. K is
# killed by the assertion on `index.sparse` only: its output is the same as the original's, since a row with need_e == 0 then gets
# the whole gram list as its prefix, and any edit hit shares at least one gram (an edit of d <= limit < l / 3 letters touches at
# most 3 * d of the l 3-gram windows of the text, so some window is untouched and is a 3-gram of both texts). The mutants this file
# does NOT try: a change that only costs time (a looser bound, a larger prefix) cannot change an output and is not a defect.
