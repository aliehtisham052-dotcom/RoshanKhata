#!/usr/bin/env python3
"""Tests of leakcheck.py (master plan v2, track B)."""
import importlib.util
import io
import sys
import tempfile
import unittest
from contextlib import redirect_stderr, redirect_stdout
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
sys.path.insert(0, str(HERE))
import leakcheck as lc  # noqa: E402


def write(d, name, text):
    p = Path(d) / name
    p.write_text(text, encoding="utf-8")
    return p


class Keys(unittest.TestCase):
    def test_key_equals_the_banks_own_key(self):
        spec = importlib.util.spec_from_file_location("gen_hudhud_bank", ROOT / "scripts" / "gen_hudhud_bank.py")
        gen = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(gen)
        for t in ("Kamran ka Balance?", "कि  के", "বাড়ি বাড়", "كَتَبَ", "Café!", "  what?  ", "Kamran ne 500 nahi diye"):
            self.assertEqual(lc.key_indic(t), gen.key_indic(t), t)

    def test_jaccard_and_grams(self):
        a = lc.grams(lc.key_indic("kamran ne 500 diye"))
        self.assertEqual(lc.jaccard(a, a), 1.0)
        self.assertEqual(lc.jaccard(a, lc.grams("zzzzzzzz")), 0.0)
        near = lc.jaccard(a, lc.grams(lc.key_indic("kamran ne 500 diye hain")))
        self.assertTrue(0.5 < near < 1.0, near)

    def test_skeleton_masks_names_and_numbers(self):
        self.assertEqual(lc.skeleton("{NAME} ka balance 500"), lc.skeleton("Kamran ka balance 750"))
        self.assertEqual(lc.skeleton("Kamran ne 500 diye"), lc.skeleton("Hina ne 90 diye"))
        self.assertNotEqual(lc.skeleton("Kamran ne 500 diye"), lc.skeleton("Kamran ko 500 diye"))


class Checking(unittest.TestCase):
    def setUp(self):
        self.d = tempfile.mkdtemp()
        self.bank = write(self.d, "bank.tsv", "party_balance\t{NAME} balance\nentry_got\tKamran ne 500 diye\nwho_are_you\tAre you a bot?\n")
        self.ref = lc.Reference("bank", lc.read_sentences(self.bank))

    def levels(self, text):
        report = lc.check([("c1", text)], [self.ref], 0.8)
        return {h[1] for h in report[0][2]}

    def test_exact(self):
        self.assertIn("exact", self.levels("Kamran ne 500 diye"))
        self.assertIn("exact", self.levels("  Kamran   ne 500 diye "))

    def test_normalised_but_not_exact(self):
        lv = self.levels("kamran NE 500 diye!")
        self.assertIn("normalised", lv)
        self.assertNotIn("exact", lv)

    def test_near_duplicate_by_character_5grams(self):
        self.assertIn("near", self.levels("Kamran ne 500 diyee"))
        self.assertNotIn("near", self.levels("Kamran ko 500 nahi diye"))

    def test_near_duplicate_of_a_short_sentence_one_letter_off(self):
        self.assertIn("near", self.levels("Are you a bott?"))

    def test_skeleton_overlap_is_reported_but_is_not_a_leak(self):
        lv = self.levels("Hina ne 90 diye")
        self.assertEqual(lv, {"skeleton"})
        lv = self.levels("{NAME} balance")
        self.assertIn("exact", lv)

    def test_clean_candidate_has_no_hit(self):
        self.assertEqual(self.levels("mujhe Tariq se 2000 lene hain"), set())

    def test_self_duplicates(self):
        self.assertEqual(lc.self_duplicates([("a", "Kamran ka balance"), ("b", "kamran ka BALANCE?"), ("c", "x y z")]), [("b", "a")])

    def test_urdu_and_devanagari_marks(self):
        ref = lc.Reference("r", [("x", "कामरान ने 500 दिए")])
        self.assertTrue(lc.check([("c", "कामरान ने 500 दिए")], [ref])[0][2])
        # a vowel sign is part of the letter in Devanagari: a different word is NOT a normalised match
        self.assertNotIn("normalised", {h[1] for h in lc.check([("c", "कामरान ने 500 दिये")], [ref])[0][2]})


class Files(unittest.TestCase):
    def test_column_detection_and_markdown_prompts(self):
        d = tempfile.mkdtemp()
        tsv = write(d, "c.tsv", "id\ttext\tframe\nA1\thello there\tX\nA2\tsecond one\tY\n")
        self.assertEqual([s for _, s in lc.read_sentences(tsv)], ["hello there", "second one"])
        self.assertEqual([s for _, s in lc.read_sentences(tsv, "frame")], ["X", "Y"])
        bare = write(d, "b.tsv", "label\tthird one\nlabel\tfourth one\n")
        self.assertEqual([s for _, s in lc.read_sentences(bare)], ["third one", "fourth one"])
        md = write(d, "p.md", "# title\n- \"Kamran ne 500 diye\"\n1. second prompt line\n\n")
        self.assertEqual([s for _, s in lc.read_sentences(md)], ["Kamran ne 500 diye", "second prompt line"])

    def run_main(self, *args):
        out, err = io.StringIO(), io.StringIO()
        with redirect_stdout(out), redirect_stderr(err):
            code = lc.main(list(args))
        return code, out.getvalue(), err.getvalue()

    def test_exit_codes_and_report(self):
        d = tempfile.mkdtemp()
        bank = write(d, "bank.tsv", "entry_got\tKamran ne 500 diye\n")
        prompt = write(d, "prompt.md", "- Hina ko 90 diye\n")
        clean = write(d, "clean.tsv", "id\ttext\n1\tmujhe Tariq se 2000 lene hain\n")
        leaky = write(d, "leaky.tsv", "id\ttext\n1\tkamran ne 500 diye\n2\tHina ko 90 diye\n3\tmujhe Tariq se 2000 lene hain\n")
        code, out, err = self.run_main(str(clean), "--bank", str(bank), "--pairs", str(d + "/none.tsv"), "--prompts", str(prompt))
        self.assertEqual(code, 0, err)
        code, out, err = self.run_main(str(leaky), "--bank", str(bank), "--pairs", str(d + "/none.tsv"), "--prompts", str(prompt))
        self.assertEqual(code, 1)
        self.assertIn("normalised\tbank", out)
        self.assertIn("exact\tprompt:prompt.md", out)
        self.assertIn("2 with an exact", err)
        code, _, _ = self.run_main(str(d + "/missing.tsv"), "--bank", str(bank))
        self.assertEqual(code, 2)

    def test_the_real_bank_is_fast_enough_and_finds_a_planted_copy(self):
        bank = ROOT / "shared/src/jvmSharedTest/resources/hudhud/bank.tsv"
        if not bank.exists():
            self.skipTest("no bank")
        first = bank.read_text(encoding="utf-8").splitlines()[0].split("\t", 1)[1]
        d = tempfile.mkdtemp()
        cand = write(d, "c.tsv", f"text\n{first}\n{first}s\nmujhe Tariq se 2000 lene hain nahi ye bilkul naya jumla\n")
        code, out, err = self.run_main(str(cand), "--bank", str(bank), "--pairs", str(d + "/none.tsv"))
        self.assertEqual(code, 1)
        self.assertIn("exact\tbank", out)
        self.assertIn("near\tbank", out)


if __name__ == "__main__":
    unittest.main()
