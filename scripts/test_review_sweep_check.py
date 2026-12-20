#!/usr/bin/env python3
"""Tests of the review sweep guard's comparison (BC-1570 a): a changed money draft fails, a did-you-mean does not, other changes are
counted, and a different corpus size is refused. No compile, no engine: made-up readings only. Run: python3 -I scripts/test_review_sweep_check.py"""
import importlib.util
import pathlib
import unittest

HERE = pathlib.Path(__file__).resolve().parent
spec = importlib.util.spec_from_file_location("rsc", HERE / "review_sweep_check.py")
rsc = importlib.util.module_from_spec(spec)
spec.loader.exec_module(rsc)


class CompareTest(unittest.TestCase):
    def test_a_changed_amount_or_side_is_a_draft_change(self):
        base = [("Kamran ko 500 diye", "Entry(500,GAVE,[1])")]
        for new in ("Entry(5000,GAVE,[1])", "Entry(500,GOT,[1])", "Entry(500,GAVE,[2])"):
            changed, bad, lines = rsc.compare(base, [("Kamran ko 500 diye", new)])
            self.assertEqual((changed, len(bad)), (1, 1), new)
            self.assertTrue(lines[0].startswith("DRAFT"))

    def test_the_same_reading_is_no_change(self):
        pair = [("a", "Entry(500,GAVE,[1])"), ("b", "Abilities")]
        self.assertEqual(rsc.compare(pair, list(pair))[:2], (0, []))

    def test_a_reading_that_is_not_a_money_draft_is_counted_not_failed(self):
        changed, bad, _ = rsc.compare([("a", "Abilities")], [("a", "Help(x)")])
        self.assertEqual((changed, bad), (1, []))

    def test_a_did_you_mean_is_not_a_changed_draft(self):
        changed, bad, _ = rsc.compare([("a", "Entry(500,GAVE,[1])")], [("a", "DYM:true{Entry(500,GAVE,[1]) | Entry(500,GAVE,[2])}")])
        self.assertEqual((changed, bad), (1, []))

    def test_a_draft_that_became_no_draft_is_not_a_draft_change(self):
        # cmp.py's rule: only a NEW draft that differs counts; losing a draft shows as an ordinary change (the harness holds the floors).
        changed, bad, _ = rsc.compare([("a", "Entry(500,GAVE,[1])")], [("a", "Abilities")])
        self.assertEqual((changed, bad), (1, []))

    def test_a_corpus_of_another_size_is_refused(self):
        with self.assertRaises(SystemExit):
            rsc.compare([("a", "x")], [("a", "x"), ("b", "y")])


class FilesTest(unittest.TestCase):
    def test_the_baseline_and_its_fingerprint_are_committed_together(self):
        self.assertTrue(rsc.BASELINE.is_file())
        self.assertEqual(len(rsc.SHA.read_text().strip()), 64)

    def test_the_corpus_and_the_probe_are_inputs_of_the_fingerprint(self):
        names = {f.name for f in rsc.inputs()}
        for n in ("corpus.txt", "Probe2.kt", "HudhudModelTest.kt", "Hudhud.kt", "sense.bin"):
            self.assertIn(n, names)


if __name__ == "__main__":
    unittest.main()
