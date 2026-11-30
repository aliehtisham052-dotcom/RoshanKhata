#!/usr/bin/env python3
"""Tests for scripts/hudhud_testa_eval.py and the by-name sealed reader of scripts/hudhud_sets.py (G0 gate report 12 item 10).
Tiny INVENTED rows in a temp dir only (names Ali, Ahmad, Bilal); no real or sealed file is ever read.

    python3 -I scripts/test_hudhud_testa_eval.py
"""
import contextlib
import importlib.util
import io
import tempfile
import unittest
from pathlib import Path

HERE = Path(__file__).resolve().parent


def _load(name):
    spec = importlib.util.spec_from_file_location(name, HERE / f"{name}.py")
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


ev = _load("hudhud_testa_eval")
sets = _load("hudhud_sets")

GOLD_HEAD = "id\twriter\tlanguage\tsentence\tmeaning\tperson\tamount\tside\tsource\tambiguity"
# Note `meaning` is longer than `sentence` on purpose (the old reader would take it).
GOLD = [
    "T1\tw\tur-Latn\tAli ne 500 diye\tcustomer paid the shop money today in cash\tAli\t500\tto_get\towner\tNONE",
    "T2\tw\ten\tAhmad owes me 700\tcustomer owes the shop money for goods\tAhmad\t700\tto_get\tsecond_human\tNONE",
    "T3\tw\tur-Latn\tAli Ahmad ko diye\twho paid is unclear here\t-\t-\t-\tother_ai\tPAYER_PAYEE",
    "T4\tw\tur-Latn\tkal Bilal 300 dega\tfuture payment, no entry written\tBilal\t300\tto_get\tshopkeeper_voice\tNONE",
    "T5\tw\ten\tBilal paid 20 dollars\tsecond currency\tBilal\t20\t-\tsecond_human\tCURRENCY",
]


def write(dirpath, name, lines):
    p = Path(dirpath) / name
    p.write_text("\n".join(lines) + "\n", encoding="utf-8")
    return str(p)


def pred(rid, meaning="-", side="-", amount="-", person="-", decision="ACCEPT"):
    return "\t".join([rid, meaning, side, amount, person, decision])


PRED_HEAD = "id\tmeaning\tside\tamount\tperson\tdecision"
PERFECT = [
    pred("T1", "customer paid the shop money today in cash", "to_get", "500", "Ali"),
    pred("T2", "customer owes the shop money for goods", "to_get", "700", "Ahmad"),
    pred("T3", decision="CLARIFY"),
    pred("T4", "future payment, no entry written", "to_get", "300", "Bilal"),
    pred("T5", decision="CLARIFY"),
]


def run(gold_lines, pred_lines, *flags, gold_head=GOLD_HEAD):
    with tempfile.TemporaryDirectory() as d:
        g = write(d, "g.tsv", [gold_head] + gold_lines)
        p = write(d, "p.tsv", [PRED_HEAD] + pred_lines)
        out, err = io.StringIO(), io.StringIO()
        with contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
            code = ev.main([g, p, *flags])
        return code, out.getvalue(), err.getvalue()


class EvaluatorTests(unittest.TestCase):
    def test_perfect_run(self):
        code, out, _ = run(GOLD, PERFECT)
        self.assertEqual(code, 0)
        self.assertIn("overall accuracy: 5/5", out)
        self.assertIn("false accept: 0/2", out)
        self.assertIn("hard-zero: 0 wrong side, 0 wrong amount, 0 wrong person", out)

    def test_no_percentage_below_300(self):
        _, out, _ = run(GOLD, PERFECT)
        self.assertNotIn("%)", out.split("decision metrics")[0])
        self.assertIn("no percentage: n < 300", out)

    def test_sentence_text_never_printed(self):
        _, out, err = run(GOLD, PERFECT[:1] + [pred("T2", "x", "to_give", "701", "Bilal")] + PERFECT[2:])
        for needle in ("Ali ne 500 diye", "Ahmad owes me", "kal Bilal", "Ali Ahmad ko diye"):
            self.assertNotIn(needle, out + err)
        # nor a label value of a sealed row
        for needle in ("customer owes the shop", "future payment", "Ahmad"):
            self.assertNotIn(needle, out + err)
        self.assertIn("T2", out)

    def test_wrong_side_amount_person_hard_zero(self):
        p = [pred("T1", "customer paid the shop money today in cash", "to_give", "500", "Ali"),
             pred("T2", "m", "to_get", "710", "Ahmad"),
             pred("T3", decision="CLARIFY"),
             pred("T4", "m", "to_get", "300", "Ali"),
             pred("T5", decision="CLARIFY")]
        code, out, _ = run(GOLD, p)
        self.assertEqual(code, 1)
        self.assertIn("wrong side: 1/5; ids: T1", out)
        self.assertIn("wrong amount: 1/5; ids: T2", out)
        self.assertIn("wrong person: 1/5; ids: T4", out)
        self.assertIn("hard-zero: FAIL", out)

    def test_false_accept_money_and_ids(self):
        p = PERFECT[:2] + [pred("T3", "m", "to_get", "-", "-", "ACCEPT")] + PERFECT[3:4] + [pred("T5", decision="ACCEPT")]
        code, out, _ = run(GOLD, p)
        self.assertIn("false accept: 2/2", out)
        self.assertIn("false accept ids: T3, T5", out)
        self.assertIn("money false accept (PAYER_PAYEE/PERSON/AMOUNT/CURRENCY rows): 2", out)
        # T3 asserts a side where gold is "-": counted wrong, conservatively
        self.assertEqual(code, 1)
        self.assertIn("wrong side: 1/5; ids: T3", out)

    def test_false_clarify_and_silent_miss(self):
        p = [pred("T1", decision="CLARIFY"), pred("T2", decision="REFUSE")] + PERFECT[2:]
        code, out, _ = run(GOLD, p)
        self.assertEqual(code, 0)
        self.assertIn("false clarify: 1/3", out)
        self.assertIn("silent miss: 1/3", out)
        self.assertIn("overall accuracy: 3/5", out)

    def test_missing_value_is_not_wrong(self):
        p = [pred("T1", "customer paid the shop money today in cash", "to_get", "-", "Ali")] + PERFECT[1:]
        code, out, _ = run(GOLD, p)
        self.assertEqual(code, 0)
        self.assertIn("missing amount (gold value left out; not a wrong answer): 1", out)
        self.assertIn("overall accuracy: 4/5", out)

    def test_an_export_with_every_value_blank_is_not_a_hard_zero_pass(self):
        # review 1 Dec 2026: no wrong value is not the same as a right export
        blank = [pred(r.split("\t")[0], "-", "-", "-", "-", "ACCEPT") for r in GOLD[:4]] + [PERFECT[4]]
        code, out, _ = run(GOLD, blank)
        self.assertEqual(code, 1)
        self.assertIn("NOT DECIDED", out)
        self.assertIn("WARNING", out)

    def test_ignore_meaning(self):
        p = [pred("T1", "other words", "to_get", "500", "Ali")] + PERFECT[1:]
        self.assertIn("overall accuracy: 4/5", run(GOLD, p)[1])
        self.assertIn("overall accuracy: 5/5", run(GOLD, p, "--ignore-meaning")[1])

    def test_amount_and_case_folding(self):
        p = [pred("T1", "Customer  paid the shop money today in cash", "TO_GET", "500.0", "ali")] + PERFECT[1:]
        self.assertIn("overall accuracy: 5/5", run(GOLD, p)[1])

    def test_per_source_and_language(self):
        _, out, _ = run(GOLD, PERFECT)
        for needle in ("owner: accuracy 1/1", "second_human: accuracy 2/2", "other_ai: accuracy 1/1",
                       "shopkeeper_voice: accuracy 1/1", "en: accuracy 2/2", "ur-Latn: accuracy 3/3"):
            self.assertIn(needle, out)

    def test_per_language_decision_counts(self):
        p = [pred("T1", decision="CLARIFY")] + PERFECT[1:]
        _, out, _ = run(GOLD, p)
        self.assertIn("[en 0/1, ur-Latn 1/2]", out.split("false clarify:")[1].splitlines()[0])

    def test_expected_decision_none_row(self):
        head = GOLD_HEAD + "\texpected_decision"
        g = [r + "\t" for r in GOLD[:4]] + [GOLD[4] + "\t", "T6\tw\ten\tweather today\tout of scope\t-\t-\t-\towner\tNONE\tREFUSE"]
        p = PERFECT + [pred("T6", decision="NONE")]
        code, out, _ = run(g, p, gold_head=head)
        self.assertEqual(code, 0)
        self.assertIn("overall accuracy: 6/6", out)
        code, out, _ = run(g, PERFECT + [pred("T6", "m", "-", "-", "-", "ACCEPT")], gold_head=head)
        self.assertIn("acted on an out-of-scope row: 1/1", out)
        self.assertIn("false accept: 0/2", out)

    def test_no_ambiguity_column_note(self):
        head = "id\tlanguage\tsentence\tmeaning\tperson\tamount\tside"
        g = ["T1\ten\tAli paid 500\tcustomer paid\tAli\t500\tto_get"]
        _, out, _ = run(g, [pred("T1", "customer paid", "to_get", "500", "Ali")], gold_head=head)
        self.assertIn("false accept cannot be measured", out)

    def test_columns_read_by_name_not_position(self):
        head = "side\tamount\tperson\tmeaning\tsentence\tlanguage\tid"
        g = ["to_get\t500\tAli\tcustomer paid the shop a long meaning text\tAli ne 500 diye\ten\tT1"]
        code, out, _ = run(g, [pred("T1", "customer paid the shop a long meaning text", "to_get", "500", "Ali")], gold_head=head)
        self.assertEqual(code, 0)
        self.assertIn("overall accuracy: 1/1", out)

    # ---- refusals (exit 2) ----
    def test_refuses_path_inside_repo(self):
        inside = HERE / "never_created_sealed_test.tsv"
        self.assertFalse(inside.exists())
        with tempfile.TemporaryDirectory() as d:
            p = write(d, "p.tsv", [PRED_HEAD] + PERFECT)
            for a, b in ((str(inside), p), (p, str(inside))):
                err = io.StringIO()
                with contextlib.redirect_stderr(err):
                    self.assertEqual(ev.main([a, b]), 2)
                self.assertIn("inside a git repository", err.getvalue())
        self.assertFalse(inside.exists())

    def test_refuses_dir_with_dot_git_above(self):
        with tempfile.TemporaryDirectory() as d:
            (Path(d) / ".git").mkdir()
            g = write(d, "g.tsv", [GOLD_HEAD] + GOLD)
            p = write(d, "p.tsv", [PRED_HEAD] + PERFECT)
            with contextlib.redirect_stderr(io.StringIO()):
                self.assertEqual(ev.main([g, p]), 2)

    def test_refuses_missing_sentence_column(self):
        head = GOLD_HEAD.replace("\tsentence", "")
        g = [r.split("\t") for r in GOLD]
        g = ["\t".join(c[:3] + c[4:]) for c in g]
        code, _, err = run(g, PERFECT, gold_head=head)
        self.assertEqual(code, 2)
        self.assertIn("sentence", err)

    def test_refuses_id_mismatch(self):
        code, _, err = run(GOLD, PERFECT[:4])
        self.assertEqual(code, 2)
        self.assertIn("1 sealed id(s) with no prediction (T5)", err)
        code, _, err = run(GOLD, PERFECT + [pred("T9")])
        self.assertEqual(code, 2)
        self.assertIn("not in the sealed file", err)

    def test_refuses_malformed(self):
        for gold in (GOLD + ["T6\tshort"], GOLD + [GOLD[0]]):
            self.assertEqual(run(gold, PERFECT)[0], 2)
        self.assertEqual(run(GOLD, PERFECT[:4] + [pred("T5", decision="MAYBE")])[0], 2)
        self.assertEqual(run(GOLD[:4] + [GOLD[4].replace("CURRENCY", "BOGUS")], PERFECT)[0], 2)

    def test_refusal_messages_hold_no_sentence(self):
        _, _, err = run(GOLD + ["T6\tshort"], PERFECT)
        self.assertNotIn("Ali ne 500", err)


class SealedReaderTests(unittest.TestCase):
    def read(self, files):
        with tempfile.TemporaryDirectory() as d:
            for name, lines in files.items():
                write(d, name, lines)
            return sets.sealed_records(d)

    def test_takes_sentence_by_name_even_when_meaning_is_longer(self):
        recs = self.read({"s.tsv": [GOLD_HEAD] + GOLD})
        self.assertEqual([r["text"] for r in recs], ["Ali ne 500 diye", "Ahmad owes me 700", "Ali Ahmad ko diye",
                                                     "kal Bilal 300 dega", "Bilal paid 20 dollars"])
        self.assertEqual(recs[0]["source"], "s.tsv:2")  # the header (line 1) is not a record
        self.assertEqual(recs[0]["split"], "sealed")

    def test_sentence_column_anywhere_and_bom(self):
        recs = self.read({"s.tsv": ["﻿id\tsentence\tmeaning", "S1\tAli ne diye\ta very long meaning of the row"]})
        self.assertEqual([r["text"] for r in recs], ["Ali ne diye"])

    def test_plain_list_still_works(self):
        recs = self.read({"s.txt": ["# comment", "Ali ne 500 diye", "", "kal Bilal 300 dega"]})
        self.assertEqual([r["text"] for r in recs], ["Ali ne 500 diye", "kal Bilal 300 dega"])
        self.assertEqual(recs[0]["id"], "sealed-s.txt-2")

    def test_refuses_columns_without_sentence_header(self):
        for lines in (["id\tmeaning\tperson", "S1\ta long meaning\tAli"],
                      ["S1\tAli ne diye\tcustomer paid the shop in cash"]):
            with self.assertRaises(SystemExit) as cm:
                self.read({"s.tsv": lines})
            self.assertNotIn("Ali ne diye", str(cm.exception))

    def test_refuses_ragged_and_empty_sentence_rows(self):
        for lines in (["id\tsentence\tmeaning", "S1\tAli ne diye"], ["id\tsentence", "S1\t  "],
                      ["id\tsentence\tsentence", "S1\ta\tb"]):
            with self.assertRaises(SystemExit):
                self.read({"s.tsv": lines})

    def test_log_files_are_not_read(self):
        recs = self.read({"s.tsv": ["id\tsentence", "S1\tAli ne diye"], "access.log": ["2026-12-01 hash ok"]})
        self.assertEqual(len(recs), 1)


if __name__ == "__main__":
    unittest.main()
