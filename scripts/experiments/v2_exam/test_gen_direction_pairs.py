#!/usr/bin/env python3
"""Tests of the direction-pair generator (master plan v2, track B). Run: python3 -m unittest discover -s scripts/experiments/v2_exam"""
import random
import sys
import unittest
from collections import Counter
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import gen_direction_pairs as g  # noqa: E402

ROWS = g.generate()
BY_TEXT = {r["text"]: r for r in ROWS}


def read_tsv(path):
    lines = [l.rstrip("\n").split("\t") for l in path.read_text(encoding="utf-8").splitlines() if l.strip() and not l.startswith("#")]
    return [dict(zip(lines[0], l)) for l in lines[1:]]


class CanonicalReadings(unittest.TestCase):
    """The independent reader against sentences written by hand here (not by the templates): the roles are right."""

    CASES = [
        # roman, urdu, devanagari, frame, direction, polarity
        ("Kamran ne 500 diye", "کامران نے 500 دیے", "कामरान ने 500 दिए", "RECEIVE", "IN", "POS"),
        ("Kamran ko 500 diye", "کامران کو 500 دیے", "कामरान को 500 दिए", "GIVE", "OUT", "POS"),
        ("Kamran se 500 liye", "کامران سے 500 لیے", "कामरान से 500 लिए", "RECEIVE", "IN", "POS"),
        ("Kamran ne 500 le liye", "کامران نے 500 لے لیے", "कामरान ने 500 ले लिए", "GIVE", "OUT", "POS"),
        ("mujhe Kamran se 500 lene hain", "مجھے کامران سے 500 لینے ہیں", "मुझे कामरान से 500 लेने हैं", "TO_GET", "IN", "POS"),
        ("mujhe Kamran ko 500 dene hain", "مجھے کامران کو 500 دینے ہیں", "मुझे कामरान को 500 देने हैं", "TO_PAY", "OUT", "POS"),
        ("Kamran ne mujhe 500 dene hain", "کامران نے مجھے 500 دینے ہیں", "कामरान ने मुझे 500 देने हैं", "TO_GET", "IN", "POS"),
        ("Kamran ne mujh se 500 lene hain", "کامران نے مجھ سے 500 لینے ہیں", "कामरान ने मुझ से 500 लेने हैं", "TO_PAY", "OUT", "POS"),
        ("Kamran ne 500 nahi diye", "کامران نے 500 نہیں دیے", "कामरान ने 500 नहीं दिए", "RECEIVE", "IN", "NEG"),
        ("Kamran ko 500 mat do", "کامران کو 500 مت دو", "कामरान को 500 मत दो", "GIVE", "OUT", "NEG"),
        ("Kamran se 500 mile", "کامران سے 500 ملے", "कामरान से 500 मिले", "RECEIVE", "IN", "POS"),
    ]

    def test_roles_in_every_script(self):
        for roman, urdu, deva, frame, direction, pol in self.CASES:
            for text in (roman, urdu, deva):
                r = g.surface_read(text)
                self.assertTrue(r.valid, (text, r.reason))
                self.assertEqual((r.frame, r.direction, r.polarity), (frame, direction, pol), text)

    def test_invalid_role_combinations_are_refused(self):
        for text in ("Kamran se 500 diye", "Kamran ne 500 mile", "maine Kamran ne 500 diye", "Kamran ko 500 mile", "Kamran 500 diye"):
            self.assertFalse(g.surface_read(text).valid, text)

    def test_dative_word_order_is_flagged_ambiguous_not_guessed(self):
        r = g.surface_read("Kamran ko mujhe 500 dene hain")
        self.assertTrue(r.ambiguous)
        self.assertIsNone(r.direction)

    def test_verb_free_sentences_say_no_side(self):
        for text in ("Kamran ka 500", "Kamran ka balance kitna hai", "kya Kamran ka khata hai"):
            r = g.surface_read(text)
            self.assertIsNone(r.direction, text)
            self.assertIsNone(r.verb, text)

    def test_grammar_rejects_an_inconsistent_realisation(self):
        # ne with a giving verb says the PARTY gave: that is RECEIVE, so claiming GIVE must be vetoed
        with self.assertRaises(g.GrammarError):
            g.validate("g01", "GIVE", "POS", "Kamran ne 500 diye", "roman")
        with self.assertRaises(g.GrammarError):
            g.validate("g01", "GIVE", "POS", "Kamran ko 500 nahi diye", "roman")         # polarity differs
        with self.assertRaises(g.GrammarError):
            g.validate("g01", "GIVE", "POS", "Kamran ko 500 diyye", "roman")             # a word outside the lexicon
        with self.assertRaises(g.GrammarError):
            g.validate("b01", "PARTY_BALANCE", "POS", "Kamran ko 500 diye", "roman")     # a verb-free frame holding a verb
        with self.assertRaises(g.GrammarError):
            g.validate("g01", "GIVE", "POS", "500 diye", "roman")                        # no party name


class GeneratedRows(unittest.TestCase):
    def test_every_row_reads_back_as_its_frame(self):
        checked = 0
        for r in ROWS:
            read = g.surface_read(r["text"])
            if r["noise_level"] == "0":     # the noise layer may spell a word off the lexicon; the clean rows may not
                self.assertEqual(read.unknown, [], r["text"])
            self.assertEqual(read.polarity, r["polarity"], r["text"])
            path = r["grammar_path"]
            if path.startswith("V:") and r["frame"] in ("GIVE", "RECEIVE", "TO_GET", "TO_PAY"):
                self.assertEqual(read.frame, r["frame"], r["text"])
                self.assertEqual(read.direction, r["direction"], r["text"])
                checked += 1
            elif path.startswith("N:"):
                self.assertIsNone(read.verb, r["text"])
        self.assertGreater(checked, 150)

    def test_roles_of_ne_ko_se_hold_in_the_whole_file(self):
        for r in ROWS:
            if r["frame"] not in ("GIVE", "RECEIVE") or not r["grammar_path"].startswith("V:"):
                continue
            marker = r["grammar_path"].split("marker=")[1].split(";")[0]
            verb = r["grammar_path"].split("verb=")[1].split(";")[0]
            if marker == "NE":
                want = "IN" if verb.startswith("VG") else "OUT"      # he gave / he took
            elif marker == "KO":
                want = "OUT"                                          # given to him
            else:
                want = "IN"                                           # from him
            self.assertEqual(r["direction"], want, r["text"])

    def test_deterministic_and_current(self):
        self.assertEqual(g.render_tsv(g.generate()), g.render_tsv(ROWS))
        self.assertEqual(g.render_tsv(ROWS), g.OUT.read_text(encoding="utf-8"), "run gen_direction_pairs.py")
        self.assertEqual(g.render_manifest(ROWS), g.MANIFEST.read_text(encoding="utf-8"), "run gen_direction_pairs.py")

    def test_labels_and_policy_columns(self):
        for r in ROWS:
            self.assertEqual(r["source"], "CODE_GENERATED")
            self.assertEqual(r["review_status"], "PENDING_HUMAN")
            self.assertIn(r["split"], ("DEV_ONLY", "REGRESSION_ONLY"))
            self.assertEqual(r["needs_native_reader"], "no" if r["script"] == "roman" else "yes")
            self.assertTrue(r["generator_version"])
        head = g.OUT.read_text(encoding="utf-8").splitlines()[0]
        self.assertEqual(head, g.DATA_USE_RULE)                      # BC-1452: the one data-use rule is the first header line
        for word in ("DEV and REGRESSION use only", "never in the sealed exam", "DEV_ONLY", "REVIEWED", "never REGRESSION_ONLY",
                     "Anthropic Support ruling of 2 Dec 2026", "docs/master-plan-v2-18dec2026.md section 5"):
            self.assertIn(word, head)
        self.assertEqual(sum(1 for line in g.OUT.read_text(encoding="utf-8").splitlines() if "DATA-USE RULE" in line), 1)
        self.assertFalse(any(s in r["split"] for r in ROWS for s in ("TRAIN", "SEALED")))

    def test_size_balance_and_stress_share(self):
        self.assertTrue(280 <= len(ROWS) <= 330, len(ROWS))
        self.assertEqual(len({r["text"] for r in ROWS}), len(ROWS))
        stress = sum(1 for r in ROWS if r["polarity"] == "NEG" or r["frame"] == "AMBIGUOUS_SIDE") / len(ROWS)
        self.assertTrue(0.25 <= stress <= 0.35, stress)
        core = [r for r in ROWS if r["frame"] in ("GIVE", "RECEIVE", "TO_GET", "TO_PAY")]
        out = sum(1 for r in core if r["direction"] == "OUT")
        inn = sum(1 for r in core if r["direction"] == "IN")
        self.assertLessEqual(abs(out - inn), 0.1 * len(core), (out, inn))
        for frame in ("GIVE", "RECEIVE", "TO_GET", "TO_PAY", "PARTY_BALANCE", "PARTY_LEDGER", "PARTY_EXISTS", "AMBIGUOUS_SIDE"):
            self.assertGreaterEqual(sum(1 for r in ROWS if r["frame"] == frame), 8, frame)
        self.assertEqual({r["script"] for r in ROWS}, {"roman", "urdu", "deva"})

    def test_many_constructions_and_each_wanted_kind_present(self):
        cids = {r["construction"].split(":")[0] for r in ROWS}
        self.assertGreaterEqual(len(cids), 100)
        tags = " ".join(r["construction"] for r in ROWS)
        for want in ("command", "question", "code_mix", "collection_framing", "word_order", "mujhe", "nahi", "prohibition", "pluperfect", "emphasis"):
            self.assertIn(want, tags)
        self.assertIn("mat", " ".join(r["text"] for r in ROWS))
        self.assertTrue(any(" na do" in r["text"] for r in ROWS))

    def test_no_real_looking_data(self):
        import re
        for r in ROWS:
            self.assertIsNone(re.search(r"\d{6,}", r["text"]), r["text"])
        self.assertTrue(all(len(n) == 3 for n in g.NAMES))


class MinimalPairs(unittest.TestCase):
    def pairs(self):
        by = {}
        for r in ROWS:
            if r["pair_id"]:
                by.setdefault(r["pair_id"], []).append(r)
        return by

    def test_every_pair_is_two_rows_one_script_a_and_b(self):
        pairs = self.pairs()
        self.assertGreaterEqual(len(pairs), 25)
        for pid, rr in pairs.items():
            self.assertEqual(sorted(x["pair_role"] for x in rr), ["A", "B"], pid)
            self.assertEqual(len({x["script"] for x in rr}), 1, pid)
            self.assertEqual(len({x["party"] for x in rr}), 1, pid)
            self.assertEqual(len({x["split"] for x in rr}), 1, f"{pid}: a pair stays on one side of the split")

    def test_contrast_pairs_really_opposite_and_paraphrases_really_equal(self):
        kinds = Counter()
        for pid, rr in self.pairs().items():
            a, b = sorted(rr, key=lambda x: x["pair_role"])
            ma, mb = g.surface_read(a["text"]), g.surface_read(b["text"])
            kind, relation = a["pair_kind"].split(":")
            kinds[kind] += 1
            if relation == "CONTRAST":
                flipped_side = ma.direction and mb.direction and ma.direction != mb.direction and ma.polarity == mb.polarity
                flipped_polarity = ma.polarity != mb.polarity and ma.frame == mb.frame
                self.assertTrue(flipped_side or flipped_polarity, (a["text"], b["text"]))
                self.assertNotEqual((a["direction"], a["polarity"]), (b["direction"], b["polarity"]), pid)
            else:
                self.assertEqual((ma.frame, ma.polarity), (mb.frame, mb.polarity), (a["text"], b["text"]))
        for needed in ("NE_KO", "NE_SE", "LENA_DENA", "NAHI_RECEIVE", "NAHI_GIVE"):
            self.assertGreaterEqual(kinds[needed], 2, needed)

    def test_contrast_pairs_differ_only_in_the_role_words(self):
        limit = {"NE_KO": 2, "NE_SE": 2, "NE_KO_PAY": 2, "NAHI_RECEIVE": 1, "NAHI_GIVE": 1, "NAHI_ARRIVE": 1, "NAHI_QUESTION": 1,
                 "LENA_DENA": 4, "LENA_DENA_ELIDED": 4, "LENA_DENA_NE": 5}
        for pid, rr in self.pairs().items():
            a, b = sorted(rr, key=lambda x: x["pair_role"])
            kind = a["pair_kind"].split(":")[0]
            if kind in limit:
                self.assertLessEqual(g.word_diff(a["text"], b["text"]), limit[kind], (kind, a["text"], b["text"]))

    def test_ne_ko_pair_swaps_exactly_the_marker(self):
        for pid, rr in self.pairs().items():
            a, b = sorted(rr, key=lambda x: x["pair_role"])
            if a["pair_kind"].startswith("NE_KO:"):
                wa, wb = a["text"].strip("?؟").split(), b["text"].strip("?؟").split()
                diff = [(x, y) for x, y in zip(wa, wb) if x != y]
                self.assertEqual(len(wa), len(wb))
                self.assertEqual(len(diff), 1, (a["text"], b["text"]))
                self.assertIn(diff[0][0], ("ne", "نے", "ने"))
                self.assertIn(diff[0][1], ("ko", "کو", "को"))

    def test_nahi_pair_adds_only_the_negation(self):
        for pid, rr in self.pairs().items():
            a, b = sorted(rr, key=lambda x: x["pair_role"])
            if a["pair_kind"].startswith("NAHI_"):
                pos, neg = (a, b) if a["polarity"] == "POS" else (b, a)
                extra = Counter(neg["text"].replace("?", "").split()) - Counter(pos["text"].replace("?", "").split())
                self.assertEqual(sum(extra.values()), 1, (pos["text"], neg["text"]))
                self.assertTrue(set(extra) & {"nahi", "nahin", "نہیں", "नहीं"}, extra)


class NoiseLayer(unittest.TestCase):
    def test_noise_rows_keep_every_protected_token_names_and_numbers(self):
        noisy = [r for r in ROWS if r["noise_level"] != "0"]
        self.assertGreaterEqual(len(noisy), 8)
        by_id = {r["id"]: r for r in ROWS}
        for r in noisy:
            parent = by_id[r["noise_parent"]]
            self.assertEqual(r["script"], "roman")
            self.assertEqual(sorted(g.protected_tokens(parent["text"])), sorted(g.protected_tokens(r["text"])), (parent["text"], r["text"]))
            self.assertEqual(r["split"], parent["split"])
            pk = g.protected_tokens(parent["text"])
            self.assertEqual([w for w in parent["text"].split() if w in pk], [w for w in r["text"].split() if w in pk])
            for token in parent["party"].split():
                self.assertIn(token, r["text"].split())
            self.assertEqual(g.surface_read(r["text"]).frame, g.surface_read(parent["text"]).frame)
            self.assertEqual(g.surface_read(r["text"]).polarity, parent["polarity"])

    def test_fuzz_noise_never_removes_a_protected_word_or_changes_the_reading(self):
        roman = [r for r in ROWS if r["script"] == "roman" and r["noise_level"] == "0"]
        rng = random.Random(7)
        made = 0
        for _ in range(3000):
            r = rng.choice(roman)
            level = rng.choice((1, 2))
            new = g.add_noise(r["text"], level, rng.randrange(10 ** 9))
            if new is None:
                continue
            made += 1
            keep = g.protected_tokens(r["text"])
            self.assertEqual([w for w in r["text"].split() if w in keep], [w for w in new.split() if w in keep], (r["text"], new))
            a, b = g.surface_read(r["text"]), g.surface_read(new)
            self.assertEqual((a.frame, a.direction, a.polarity), (b.frame, b.direction, b.polarity), (r["text"], new))
            for w in g.NEVER_TOUCH_ROMAN:
                self.assertEqual(r["text"].lower().split().count(w), new.lower().split().count(w), (w, r["text"], new))
        self.assertGreater(made, 500)

    def test_protected_set_covers_the_plans_words_and_swaps_never_touch_them(self):
        for w in g.NEVER_TOUCH_ROMAN:
            self.assertNotIn(w, g.NOISE_SWAPS)
        for cls in ("NE", "KO", "SE", "NEG", "VG_DONE", "VT_DONE", "VG_INF", "VT_INF"):
            self.assertIn(cls, g.PROTECTED_CLASSES)
        # every spelling variant of ne/ko/se/nahi/mat/na and of the give/take verbs is protected in a sentence
        for key, (cls, variants) in g.M.items():
            if cls in g.PROTECTED_CLASSES and cls not in ("Q", "CMD"):
                for roman, _, _ in variants:
                    keep = g.protected_tokens(f"Kamran {roman} 500")
                    for w in roman.split():
                        self.assertIn(w, keep, (key, roman))


class SplitManifest(unittest.TestCase):
    def test_held_out_constructions_composition_and_script_never_in_dev(self):
        dev = [r for r in ROWS if r["split"] == "DEV_ONLY"]
        reg = [r for r in ROWS if r["split"] == "REGRESSION_ONLY"]
        self.assertTrue(dev and reg)
        for r in dev:
            self.assertNotIn(r["construction"].split(":")[0], g.HELD_CONSTRUCTIONS)
            self.assertNotEqual(r["script"], g.HELD_SCRIPT)
            self.assertFalse(r["polarity"] == "NEG" and r["act"] == "QUESTION", r["text"])
        self.assertTrue(any(r["polarity"] == "NEG" for r in dev))
        self.assertTrue(any(r["act"] == "QUESTION" for r in dev))
        for cid in g.HELD_CONSTRUCTIONS:
            self.assertTrue(any(r["construction"].startswith(cid + ":") for r in reg), cid)
        self.assertTrue(all(r["script"] == "deva" for r in reg if r["split"] == "REGRESSION_ONLY" and "script" in r.get("_split_reason", "") and r.get("_split_reason") == "script"))

    def test_manifest_file_counts_match_the_rows(self):
        text = g.MANIFEST.read_text(encoding="utf-8")
        self.assertIn(f"total\tDEV_ONLY\tDEV_ONLY\t{sum(1 for r in ROWS if r['split'] == 'DEV_ONLY')}", text)
        self.assertIn(f"total\tREGRESSION_ONLY\tREGRESSION_ONLY\t{sum(1 for r in ROWS if r['split'] == 'REGRESSION_ONLY')}", text)


class AgainstTheBank(unittest.TestCase):
    def test_no_dev_sentence_is_in_the_bank(self):
        import leakcheck
        if not leakcheck.DEFAULT_BANK.exists():
            self.skipTest("no bank file")
        bank = leakcheck.Reference("bank", leakcheck.read_sentences(leakcheck.DEFAULT_BANK))
        cands = [(r["id"], r["text"]) for r in ROWS]
        report = leakcheck.check(cands, [bank], 0.8)
        bad = [(o, t, h) for o, t, h in report if any(x[1] in ("exact", "normalised") for x in h)]
        self.assertEqual(bad, [])


if __name__ == "__main__":
    unittest.main()
