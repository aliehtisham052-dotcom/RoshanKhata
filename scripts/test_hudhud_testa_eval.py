#!/usr/bin/env python3
"""Tests for scripts/hudhud_testa_eval.py and the by-name sealed reader of scripts/hudhud_sets.py (G0 gate report 12 item 10).
Tiny INVENTED rows in a temp dir only (names Ali, Ahmad, Bilal); no real or sealed file is ever read.

    python3 -I scripts/test_hudhud_testa_eval.py
"""
import contextlib
import hashlib
import importlib.util
import io
import os
import re
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path
from unittest import mock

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


# The RESULT line of a run that measured only side, amount and person (review M3, 1 Dec 2026): no longer a bare PASS.
OLD_PARTIAL = ("RESULT: PASS (PARTIAL: 3 of 5 sentence-level counts measured; NOT MEASURED: product part of gate 3, "
               "write without Save, permission leak)")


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


def sha(path):
    return hashlib.sha256(Path(path).read_bytes()).hexdigest()


def run_files(d, *opts, gold_head=GOLD_HEAD, gold=GOLD, preds=PERFECT):
    """Write g.tsv and p.tsv into d; return (code, stdout, stderr, g path, p path)."""
    g = write(d, "g.tsv", [gold_head] + gold)
    p = write(d, "p.tsv", [PRED_HEAD] + preds)
    out, err = io.StringIO(), io.StringIO()
    with contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
        code = ev.main([g, p, *opts])
    return code, out.getvalue(), err.getvalue(), g, p


class CustodyTests(unittest.TestCase):
    def test_hash_printed_at_top(self):
        with tempfile.TemporaryDirectory() as d:
            code, out, _, g, p = run_files(d)
            lines = out.splitlines()
            self.assertEqual(lines[0], f"sealed file sha256: {sha(g)}")
            self.assertEqual(lines[1], f"predictions file sha256: {sha(p)}")
            self.assertEqual(code, 0)

    def test_expect_sha256_match_and_mismatch(self):
        with tempfile.TemporaryDirectory() as d:
            _, _, _, g, _ = run_files(d)
            good = sha(g)
            code, out, _, _, _ = run_files(d, "--expect-sha256", good.upper())
            self.assertEqual(code, 0)
            code, out, _, _, _ = run_files(d, f"--expect-sha256={good}")
            self.assertEqual(code, 0)
            code, out, err, _, _ = run_files(d, "--expect-sha256", "0" * 64)
            self.assertEqual(code, 2)
            self.assertEqual(out, "")  # nothing scored, no sentence printed
            self.assertIn("voids the run", err)
            self.assertIn("RESULT: NOT DECIDED", err)
            for needle in ("Ali ne 500 diye", "Ahmad owes me"):
                self.assertNotIn(needle, out + err)
            code, _, err, _, _ = run_files(d, "--expect-sha256", "abc")
            self.assertEqual(code, 2)
            self.assertIn("64 hex", err)

    def test_changed_file_voids_run(self):
        with tempfile.TemporaryDirectory() as d:
            _, _, _, g, _ = run_files(d)
            good = sha(g)
            changed = [GOLD[0].replace("500", "501")] + GOLD[1:]
            code, out, _, _, _ = run_files(d, "--expect-sha256", good, gold=changed)
            self.assertEqual(code, 2)
            self.assertEqual(out, "")

    def test_access_log_written(self):
        with tempfile.TemporaryDirectory() as d:
            log = str(Path(d) / "access.log")
            code, out, _, g, p = run_files(d, "--access-log", log, "--who", "Owner_1")
            g_hash, p_hash = sha(g), sha(p)  # the second run rewrites p.tsv
            code2, _, _, _, _ = run_files(d, "--access-log", log, preds=[pred("T1", "x", "to_give", "500", "Ali")] + PERFECT[1:])
            lines = Path(log).read_text(encoding="utf-8").splitlines()
            self.assertEqual(len(lines), 2)
            f = lines[0].split("\t")
            self.assertRegex(f[0], r"^\d{4}-\d\d-\d\dT\d\d:\d\d:\d\dZ$")
            self.assertEqual(f[1:], [f"sealed={g_hash}", f"predictions={p_hash}", "rows=5", "exit=0", "who=Owner_1"])
            self.assertEqual((code, code2), (0, 1))
            self.assertTrue(lines[1].endswith("exit=1\twho=owner"))  # default who
            text = Path(log).read_text(encoding="utf-8")
            for needle in ("Ali", "Ahmad", "Bilal", "diye", "customer"):
                self.assertNotIn(needle, text)

    def test_refused_run_is_logged_with_exit_2(self):
        with tempfile.TemporaryDirectory() as d:
            log = str(Path(d) / "access.log")
            code, _, _, g, _ = run_files(d, "--access-log", log, "--expect-sha256", "1" * 64)
            self.assertEqual(code, 2)
            line = Path(log).read_text(encoding="utf-8").strip()
            self.assertIn(f"sealed={sha(g)}", line)
            self.assertIn("rows=-", line)
            self.assertIn("exit=2", line)

    def test_access_log_refused_inside_repo(self):
        inside = HERE / "never_created_access.log"
        self.assertFalse(inside.exists())
        with tempfile.TemporaryDirectory() as d:
            code, out, err, _, _ = run_files(d, "--access-log", str(inside))
            self.assertEqual(code, 2)
            self.assertEqual(out, "")
            self.assertIn("inside a git repository", err)
        self.assertFalse(inside.exists())

    def test_access_log_other_refusals(self):
        with tempfile.TemporaryDirectory() as d:
            (Path(d) / "somedir").mkdir()
            bad = [str(Path(d) / "nofolder" / "access.log"),  # folder missing
                   str(Path(d) / "somedir"),                   # a folder
                   str(Path(d) / "access.tsv"), str(Path(d) / "access.TXT"),  # the sealed reader would read these
                   str(Path(d) / "g.tsv")]                      # an input
            for path in bad:
                code, out, err, _, _ = run_files(d, "--access-log", path)
                self.assertEqual(code, 2, path)
                self.assertEqual(out, "")
            self.assertFalse((Path(d) / "nofolder").exists())
            self.assertFalse((Path(d) / "access.tsv").exists())
            code, _, err, _, _ = run_files(d, "--access-log", str(Path(d) / "access.log"), "--who", "a b\tc")
            self.assertEqual(code, 2)
            self.assertFalse((Path(d) / "access.log").exists())  # refused before any log line

    def test_log_file_need_not_exist_yet(self):
        with tempfile.TemporaryDirectory() as d:
            log = Path(d) / "new.log"
            self.assertFalse(log.exists())
            self.assertEqual(run_files(d, "--access-log", str(log))[0], 0)
            self.assertTrue(log.exists())

    def test_usage_errors(self):
        for argv in (["a"], ["a", "b", "--nope"], ["a", "b", "--who"], ["a", "b", "--who", "x", "--who", "y"]):
            err = io.StringIO()
            with contextlib.redirect_stderr(err):
                self.assertEqual(ev.main(argv), 2)
            self.assertIn("usage", err.getvalue())


class ResultLineTests(unittest.TestCase):
    def test_result_pass_fail_not_decided(self):
        code, out, _ = run(GOLD, PERFECT)
        self.assertEqual((code, out.splitlines()[-1]), (0, OLD_PARTIAL))
        code, out, _ = run(GOLD, [pred("T1", "m", "to_give", "500", "Ali")] + PERFECT[1:])
        self.assertEqual((code, out.splitlines()[-1]), (1, "RESULT: FAIL"))
        blank = [pred(r.split("\t")[0], "-", "-", "-", "-", "ACCEPT") for r in GOLD[:4]] + [PERFECT[4]]
        code, out, _ = run(GOLD, blank)
        self.assertEqual((code, out.splitlines()[-1]), (1, "RESULT: NOT DECIDED"))

    def test_refusal_has_no_result_on_stdout(self):
        code, out, err = run(GOLD, PERFECT[:4])
        self.assertEqual(code, 2)
        self.assertNotIn("RESULT", out)
        self.assertIn("RESULT: NOT DECIDED", err)


GROUP_HEAD = GOLD_HEAD + "\tcard_id\tfamily"
GROUP_ROWS = [GOLD[0] + "\tC01\tF01", GOLD[1] + "\tC01\tF01", GOLD[2] + "\tC02\tF02",
              GOLD[3] + "\tC02\tG", GOLD[4] + "\tC03\tf02"]


class GroupTests(unittest.TestCase):
    def test_per_card_and_family_counts(self):
        p = [pred("T1", "m", "to_give", "500", "Ali"), PERFECT[1], pred("T3", "m", "to_get", "-", "-", "ACCEPT"),
             pred("T4", decision="CLARIFY"), PERFECT[4]]
        code, out, _ = run(GROUP_ROWS, p, gold_head=GROUP_HEAD)
        self.assertEqual(code, 1)
        self.assertIn("per card (3 cards; counts and ids only):", out)
        self.assertIn("  C01: rows 2, accuracy 1/2 (no percentage: n < 300), hard-zero ids: T1, false accept 0/0, false clarify 0/2", out)
        self.assertIn("  C02: rows 2, accuracy 0/2 (no percentage: n < 300), hard-zero ids: T3, false accept 1/1, false clarify 1/1", out)
        self.assertIn("  C03: rows 1, accuracy 1/1 (no percentage: n < 300), hard-zero ids: none, false accept 0/1, false clarify 0/0", out)
        self.assertIn("per family (3 families; counts and ids only):", out)
        self.assertIn("  F01: rows 2, accuracy 1/2", out)
        self.assertIn("  F02: rows 2, accuracy 1/2", out)  # lower-case f02 folded with F02
        self.assertIn("  G: rows 1, accuracy 0/1", out)
        self.assertIn("2 of 3 cards have a hard-zero error; no rule-of-three bound", out)
        self.assertEqual(out.splitlines()[-1], "RESULT: FAIL")

    def test_card_bound_is_per_card_and_prints_card_count(self):
        code, out, _ = run(GROUP_ROWS, PERFECT, gold_head=GROUP_HEAD)
        self.assertEqual(code, 0)
        self.assertIn("0 of 3 cards with a hard-zero error; 95% upper bound for the share of cards with one = 3/3 = 100.0%", out)
        self.assertIn("The bound is per card (3 cards), not per sentence", out)

    def test_no_group_block_without_columns(self):
        _, out, _ = run(GOLD, PERFECT)
        self.assertNotIn("per card", out)
        self.assertNotIn("per family", out)

    def test_only_card_column(self):
        head = GOLD_HEAD + "\tcard_id"
        _, out, _ = run([r + "\tC01" for r in GOLD], PERFECT, gold_head=head)
        self.assertIn("per card (1 cards", out)
        self.assertNotIn("per family", out)

    def test_rows_without_card_left_out_and_empty_card_has_no_line(self):
        rows = [GOLD[0] + "\tC01\tF01", GOLD[1] + "\t\t", GOLD[2] + "\t\t", GOLD[3] + "\t\t", GOLD[4] + "\t\t"]
        _, out, _ = run(rows, PERFECT, gold_head=GROUP_HEAD)
        self.assertIn("rows with no card_id (left out of this block): 4", out)
        self.assertEqual(len(re.findall(r"^  C\d+:", out, re.M)), 1)

    def test_group_values_must_be_id_like_and_text_never_printed(self):
        rows = [GOLD[0] + "\tAli ne 500 diye\tF01"] + [r + "\tC02\tF01" for r in GOLD[1:]]
        code, out, err = run(rows, PERFECT, gold_head=GROUP_HEAD)
        self.assertEqual(code, 2)
        self.assertNotIn("Ali ne 500", out + err)
        code, out, err = run(GROUP_ROWS, PERFECT, gold_head=GROUP_HEAD)
        for needle in ("Ali ne 500 diye", "Ahmad owes me", "customer owes the shop"):
            self.assertNotIn(needle, out + err)

    def test_bound_not_given_when_not_decided(self):
        blank = [pred(r.split("\t")[0], "-", "-", "-", "-", "ACCEPT") for r in GOLD[:4]] + [PERFECT[4]]
        _, out, _ = run(GROUP_ROWS, blank, gold_head=GROUP_HEAD)
        self.assertIn("card bound: not given (hard-zero is NOT DECIDED)", out)


class ReviewFixTests(unittest.TestCase):
    """Findings of the independent review of 1 Dec 2026 (each test is one finding). Invented rows; a marker text stands for a sentence."""
    SECRET = "Ali ko 500 diye kal"

    def both(self, gold_lines, pred_lines, *flags, gold_head=GOLD_HEAD):
        code, out, err = run(gold_lines, pred_lines, *flags, gold_head=gold_head)
        self.assertNotIn(self.SECRET, out + err)
        self.assertNotIn("secret source text", out + err)
        return code, out, err

    def test_c1_a_sentence_in_the_id_column_is_never_echoed(self):
        # predictions id holds the sentence
        code, out, err = self.both(GOLD, PERFECT[:4] + [pred(self.SECRET, decision="CLARIFY")])
        self.assertEqual(code, 2)
        self.assertIn("not an id-like value", err)
        # sealed id holds the sentence; and a duplicate of it
        bad = [f"{self.SECRET}\tw\ten\tx\tm\tAli\t5\tgave\towner\tNONE"]
        self.assertEqual(self.both(bad, [pred("T1")])[0], 2)
        self.assertEqual(self.both(bad * 2, [pred("T1")])[0], 2)
        self.assertEqual(self.both(GOLD, PERFECT + [pred(self.SECRET), pred(self.SECRET)])[0], 2)

    def test_c2_shifted_language_or_source_columns_are_refused(self):
        for col in (2, 8):  # language, source
            row = GOLD[0].split("\t")
            row[col] = "secret source text"
            code, out, err = self.both([("\t".join(row))] + GOLD[1:], PERFECT)
            self.assertEqual(code, 2)
            self.assertEqual(out, "")

    def test_c3_a_file_without_a_header_row_prints_no_cell(self):
        with tempfile.TemporaryDirectory() as d:
            g = write(d, "g.tsv", ["S1\tur\tAli ko diye\tgave\tAli\t500\tgave"])
            p = write(d, "p.tsv", [PRED_HEAD, pred("S1")])
            out, err = io.StringIO(), io.StringIO()
            with contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
                code = ev.main([g, p])
            self.assertEqual(code, 2)
            self.assertNotIn("gave", out.getvalue() + err.getvalue().replace("header", ""))
            self.assertNotIn("Ali", out.getvalue() + err.getvalue())

    def test_c4_one_blank_accept_row_with_no_gold_cannot_hide_a_blank_export(self):
        gold = ["S1\tw\ten\tx\tm\tAli\t500\tgave\towner\tNONE", "S2\tw\ten\tx\tm\t-\t-\t-\towner\tNONE"]
        code, out, _ = run(gold, [pred("S1"), pred("S2")])
        self.assertEqual((code, out.splitlines()[-1]), (1, "RESULT: NOT DECIDED"))

    def test_c5_a_hash_row_is_data_not_a_comment(self):
        gold = ["S1\tw\ten\tx\tm\tAli\t500\tgave\towner\tNONE", "#S2\tw\ten\tx\tm\tAli\t500\tgave\towner\tNONE"]
        code, _, err = run(gold, [pred("S1", "m", "gave", "500", "Ali"), pred("#S2", "m", "got", "900", "Bob")])
        self.assertEqual(code, 2)
        self.assertIn("not an id-like value", err)

    def test_c6_the_result_says_what_it_does_not_cover(self):
        code, out, _ = run(GOLD, PERFECT)
        self.assertEqual((code, out.splitlines()[-1]), (0, OLD_PARTIAL))
        self.assertRegex(out.splitlines()[-2], r"NOT MEASURED HERE: write-without-Save and permission leak")

    def test_c7_big_amounts_are_compared_as_digits(self):
        gold = ["S1\tw\ten\tx\tm\tAli\t10000000000000001\tgave\towner\tNONE"]
        code, out, _ = run(gold, [pred("S1", "m", "gave", "10000000000000000", "Ali")])
        self.assertEqual(code, 1)
        self.assertIn("wrong amount: 1/1", out)
        code, out, _ = run(gold, [pred("S1", "m", "gave", "10,000,000,000,000,001.0", "Ali")], "--ignore-meaning")
        self.assertEqual(code, 0)

    def test_m3_a_400_digit_amount_is_not_a_traceback_and_not_a_fail(self):
        gold = ["S1\tw\ten\tx\tm\tAli\t" + "9" * 400 + "\tgave\towner\tNONE"]
        code, out, err = run(gold, [pred("S1", "m", "gave", "9" * 400, "Ali")], "--ignore-meaning")
        self.assertEqual(code, 0)
        self.assertNotIn("Traceback", err)

    def test_m1_m2_m5_log_path_tricks(self):
        import os
        with tempfile.TemporaryDirectory() as d:
            sealed = Path(d) / "sealed"
            sealed.mkdir()
            link = Path(d) / "link.log"
            os.symlink(sealed / "new.tsv", link)           # a link whose TARGET ends in .tsv
            hard = Path(d) / "hard.log"
            code, _, err, g, _ = run_files(d, "--access-log", str(link))
            self.assertEqual(code, 2)
            self.assertFalse((sealed / "new.tsv").exists())
            os.link(g, hard)                                 # a hard link to the sealed file
            before = sha(g)
            code, _, err, _, _ = run_files(d, "--access-log", str(hard))
            self.assertEqual(code, 2)
            self.assertEqual(sha(g), before)                # the exam was not appended to
            code, _, err, _, _ = run_files(d, "--access-log", "/dev/null")
            self.assertEqual(code, 2)

    def test_m4_an_error_in_a_row_without_card_id_gives_no_bound(self):
        head = GOLD_HEAD + "\tcard_id"
        gold = ["S1\tw\ten\tx\tm\tAli\t500\tgave\towner\tNONE\tC01", "S2\tw\ten\tx\tm\tAli\t500\tgave\towner\tNONE\t"]
        code, out, _ = run(gold, [pred("S1", "m", "gave", "500", "Ali"), pred("S2", "m", "got", "500", "Ali")], gold_head=head)
        self.assertEqual(code, 1)
        self.assertIn("1 row(s) with no card_id have one", out)
        self.assertNotIn("300.0%", out)

    def test_l2_no_percentage_below_300_rows(self):
        _, out, _ = run(GOLD, PERFECT)
        self.assertIn("(no percentage: n < 300)", out)
        self.assertNotIn("60.0%", out)

    def test_l4_card_ids_are_case_folded(self):
        head = GOLD_HEAD + "\tcard_id"
        gold = [GOLD[0] + "\tc01", GOLD[1] + "\tC01"]
        _, out, _ = run(gold, PERFECT[:2], gold_head=head)
        self.assertIn("  C01: rows 2", out)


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
        recs = self.read({"s.tsv": ["\ufeffid\tsentence\tmeaning", "S1\tAli ne diye\ta very long meaning of the row"]})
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


# ---------------------------------------------------------------------------------------------------------------------------
# Per-tag / per-script / script_mismatch blocks (1 Dec 2026). Invented rows only.
SGOLD_HEAD = GOLD_HEAD + "\tscript\ttag"
SGOLD = [GOLD[0] + "\tLatn\tdirect;short", GOLD[1] + "\tLatn\tdirect", GOLD[2] + "\tLatn\tnegation",
         GOLD[3] + "\tDeva\tscript_mismatch;voice_error", GOLD[4] + "\tArab\t-"]


class TagScriptBlockTests(unittest.TestCase):
    def test_per_script_block(self):
        code, out, _ = run(SGOLD, PERFECT, gold_head=SGOLD_HEAD)
        self.assertEqual(code, 0)
        self.assertIn("per script (3 script(s); counts and ids only):", out)
        self.assertIn("  Arab: rows 1, accuracy 1/1", out)
        self.assertIn("  Deva: rows 1, accuracy 1/1", out)
        self.assertIn("  Latn: rows 3, accuracy 3/3 (no percentage: n < 300), hard-zero ids: none", out)
        self.assertIn("hard-zero errors 0/3, rule of three 3/3 (no percentage: n < 300) (per sentence; cards cluster)", out)

    def test_per_tag_block_counts_a_row_in_each_of_its_tags(self):
        _, out, _ = run(SGOLD, PERFECT, gold_head=SGOLD_HEAD)
        self.assertIn("per tag (5 tag(s); a row with several tags is counted in each; counts and ids only):", out)
        self.assertIn("  direct: rows 2,", out)
        self.assertIn("  short: rows 1,", out)
        self.assertIn("  voice_error: rows 1,", out)
        self.assertIn("  negation: rows 1,", out)
        self.assertIn("rows with no tag (left out of this block): 1", out)

    def test_tag_block_shows_hard_zero_ids_and_no_bound_for_a_bad_tag(self):
        p = [pred("T1", "customer paid the shop money today in cash", "to_give", "500", "Ali")] + PERFECT[1:]
        code, out, _ = run(SGOLD, p, gold_head=SGOLD_HEAD)
        self.assertEqual(code, 1)
        direct = [l for l in out.splitlines() if l.startswith("  direct:")][0]
        self.assertIn("hard-zero ids: T1", direct)
        self.assertIn("hard-zero errors 1/2", direct)
        self.assertNotIn("rule of three", direct)
        short = [l for l in out.splitlines() if l.startswith("  short:")][0]
        self.assertIn("hard-zero ids: T1", short)
        negation = [l for l in out.splitlines() if l.startswith("  negation:")][0]
        self.assertIn("hard-zero errors 0/1, rule of three 3/1", negation)

    def test_script_mismatch_block(self):
        p = PERFECT[:3] + [pred("T4", "m", "to_give", "300", "Bilal"), PERFECT[4]]
        code, out, _ = run(SGOLD, p, gold_head=SGOLD_HEAD)
        self.assertEqual(code, 1)
        block = out.split("script_mismatch side pass")[1]
        self.assertIn("rows: 1 of 5", block)
        self.assertIn("hard-zero ids: T4", block)
        self.assertIn("by script: Deva 1", block)
        # the overall figures are unchanged: the side-pass row is still inside them
        self.assertIn("rows scored: 5", out)
        self.assertIn("overall accuracy: 4/5", out)
        self.assertIn("wrong side: 1/5; ids: T4", out)

    def test_script_mismatch_block_with_no_such_rows(self):
        gold = [l.replace("script_mismatch;voice_error", "direct") for l in SGOLD]
        _, out, _ = run(gold, PERFECT, gold_head=SGOLD_HEAD)
        self.assertIn("rows: 0 of 5", out)

    def test_untagged_script_mismatch_is_listed(self):
        # T5 is language en with script Arab and no script_mismatch tag; T4 is tagged and so not listed
        _, out, _ = run(SGOLD, PERFECT, gold_head=SGOLD_HEAD)
        self.assertIn("script differs from the language's expected script but no script_mismatch tag: 1; ids: T5", out)

    def test_blocks_absent_without_the_columns(self):
        _, out, _ = run(GOLD, PERFECT)
        for needle in ("per script", "per tag", "script_mismatch side pass"):
            self.assertNotIn(needle, out)

    def test_only_tag_column_still_gives_the_mismatch_block(self):
        gold = [l.rsplit("\t", 2)[0] + "\t" + l.rsplit("\t", 1)[1] for l in SGOLD]
        _, out, _ = run(gold, PERFECT, gold_head=GOLD_HEAD + "\ttag")
        self.assertIn("per tag", out)
        self.assertNotIn("per script", out)
        self.assertIn("script_mismatch side pass", out)

    def test_not_decided_gives_no_bound_in_a_tag_line(self):
        blank = [pred(r.split("\t")[0], "-", "-", "-", "-", "ACCEPT") for r in GOLD[:4]] + [PERFECT[4]]
        code, out, _ = run(SGOLD, blank, gold_head=SGOLD_HEAD)
        self.assertEqual(code, 1)
        direct = [l for l in out.splitlines() if l.startswith("  direct:")][0]
        self.assertIn("rule of three not given (hard-zero is NOT DECIDED)", direct)

    def test_values_that_are_not_id_like_are_refused_and_not_echoed(self):
        secret = "Ali ne 500 diye"
        for head_extra, row_extra in (("\tscript\ttag", f"\tLatn\t{secret}"), ("\tscript\ttag", f"\t{secret}\tdirect")):
            gold = [GOLD[0] + row_extra] + [g + "\tLatn\tdirect" for g in GOLD[1:]]
            code, out, err = run(gold, PERFECT, gold_head=GOLD_HEAD + head_extra)
            self.assertEqual(code, 2)
            self.assertNotIn(secret, out + err)
            self.assertNotIn("500", err)

    def test_sentence_never_printed_in_new_blocks(self):
        _, out, err = run(SGOLD, PERFECT, gold_head=SGOLD_HEAD)
        for needle in ("Ali ne 500 diye", "Ahmad owes me", "kal Bilal", "Ali Ahmad ko diye", "Bilal paid"):
            self.assertNotIn(needle, out + err)


# ---------------------------------------------------------------------------------------------------------------------------
# --seal-check (1 Dec 2026). A synthetic Test A file: 50 cards x 10 rows, per card owner 2 / second_human 3 / shopkeeper 2 / AI 3.
SEAL_HEAD = ["id", "writer", "language", "sentence", "meaning", "person", "amount", "side", "source", "script", "card_id",
             "family", "tag", "checked"]
# (source, language, count per card): the 2 / 3 / 2 / 3 mix; second_human = 2 English + 1 Roman Urdu per card
_MIX = [("owner", "ur-Latn", 2), ("second_human", "en", 2), ("second_human", "ur-Latn", 1), ("shopkeeper_voice", "ur-Latn", 2),
        ("other_ai", "ur-Latn", 3)]


def seal_rows():
    """500 invented rows as a list of dicts (a fresh copy per call)."""
    rows, i = [], 0
    for card in range(1, 51):
        for src, lang, k in _MIX:
            for _ in range(k):
                i += 1
                rows.append({"id": f"S{i:04d}", "writer": f"w_{src}", "language": lang,
                             "sentence": f"synthetic line {i} word{i} thing{i * 7}", "meaning": "m", "person": "-",
                             "amount": "-", "side": "-", "source": src, "script": "Latn", "card_id": f"C{card:02d}",
                             "family": "G", "tag": "direct", "checked": "y" if src == "other_ai" else "-"})
    return rows


def seal_text(rows, head=SEAL_HEAD):
    return "\n".join(["\t".join(head)] + ["\t".join(r.get(c, "") for c in head) for r in rows]) + "\n"


def run_seal(rows=None, head=SEAL_HEAD, raw=None, extra=()):
    with tempfile.TemporaryDirectory() as d:
        p = Path(d) / "testa.tsv"
        p.write_text(raw if raw is not None else seal_text(seal_rows() if rows is None else rows, head), encoding="utf-8")
        out, err = io.StringIO(), io.StringIO()
        with contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
            code = ev.main(["--seal-check", str(p), *extra])
        return code, out.getvalue(), err.getvalue()


def failed_rules(out):
    return [l.split()[1].rstrip(":") for l in out.splitlines() if l.startswith("  FAIL ")]


class SealCheckTests(unittest.TestCase):
    def test_fixture_matches_the_documented_quota(self):
        rows = seal_rows()
        self.assertEqual(len(rows), 500)
        for src, n in (("owner", 100), ("second_human", 150), ("shopkeeper_voice", 100), ("other_ai", 150)):
            self.assertEqual(sum(r["source"] == src for r in rows), n)
        self.assertEqual(sum(r["language"] == "en" for r in rows), 100)

    def test_valid_file_passes(self):
        code, out, err = run_seal()
        self.assertEqual(code, 0, out + err)
        self.assertTrue(out.rstrip().endswith("RESULT: SEAL-CHECK PASS"))
        self.assertIn("rows: 500", out)
        self.assertEqual(failed_rules(out), [])
        self.assertIn("sha256: " + hashlib.sha256(seal_text(seal_rows()).encode()).hexdigest(), out)

    def test_sentence_text_never_printed(self):
        rows = seal_rows()
        rows[3]["sentence"] = rows[4]["sentence"] = "SECRETWORD Ali ne diye"
        rows[5]["sentence"] = ""
        code, out, err = run_seal(rows)
        self.assertEqual(code, 1)
        self.assertNotIn("SECRETWORD", out + err)
        self.assertNotIn("Ali ne diye", out + err)

    # --- one planted defect per rule: that rule fails and no other rule does -------------------------------------------
    def assertFailsAlone(self, rows, rule, head=SEAL_HEAD, raw=None):
        """Exactly the named rule(s) fail (a list when one planted defect breaks two rules by arithmetic, e.g. a source count)."""
        rules = [rule] if isinstance(rule, str) else list(rule)
        code, out, err = run_seal(rows, head=head, raw=raw)
        self.assertEqual(code, 1, out + err)
        self.assertEqual(failed_rules(out), rules, out)
        self.assertIn(f"RESULT: SEAL-CHECK FAIL ({len(rules)} failure(s))", out)
        return out

    def test_columns_rule(self):
        head = [c for c in SEAL_HEAD if c != "checked"]
        out = self.assertFailsAlone(seal_rows(), "columns", head=head)
        self.assertIn("missing required column(s): checked", out)
        out2 = self.assertFailsAlone(seal_rows(), "columns", head=[c for c in SEAL_HEAD if c not in ("source", "sentence")])
        self.assertIn("source, sentence", out2.replace("sentence, source", "source, sentence"))

    def test_fields_rule(self):
        rows = seal_rows()
        rows[10]["tag"] = ""
        out = self.assertFailsAlone(rows, "fields")
        self.assertIn("1 row(s) with an empty `tag`; lines 12", out)  # header is line 1, row index 10 is line 12

    def test_fields_rule_each_required_field(self):
        for col in ("id", "writer", "language", "script", "card_id", "family", "tag", "meaning", "person", "amount", "side"):
            rows = seal_rows()
            rows[0][col] = ""
            code, out, _ = run_seal(rows)
            self.assertEqual(code, 1, col)
            self.assertIn("fields", failed_rules(out), col)
            self.assertIn(f"`{col}`", out)

    def test_quota_rule(self):
        rows = seal_rows()
        rows[0]["source"] = "shopkeeper_voice"  # owner 99, shopkeeper 101; totals per language and AI untouched
        out = self.assertFailsAlone(rows, ["quota", "source_language"])  # the same row also moves (source, language) counts
        self.assertIn("owner 99/100", out)
        self.assertIn("shopkeeper_voice 101/100", out)

    def test_quota_rule_total_and_unknown_source(self):
        rows = seal_rows()
        extra = dict(rows[0], id="S9999", sentence="synthetic extra row")
        code, out, _ = run_seal(rows + [extra])
        self.assertEqual(code, 1)
        self.assertIn("quota", failed_rules(out))
        self.assertIn("total 501/500", out)
        rows = seal_rows()
        rows[0]["source"] = "claude"
        code, out, _ = run_seal(rows)
        self.assertIn("quota", failed_rules(out))
        self.assertIn("unknown source", out)

    def test_language_split_rule(self):
        rows = seal_rows()
        rows[0]["language"] = "en"  # an owner row: sources unchanged, 399 ur-Latn + 101 en (and owner has an en row)
        out = self.assertFailsAlone(rows, ["language_split", "source_language"])
        self.assertIn("ur-Latn 399/400", out)
        self.assertIn("en 101/100", out)

    def test_ai_share_rule_alone_at_function_level(self):
        # In a file the quota fixes other_ai at exactly 150 of 500 (= the 30% cap), so any file that breaks the cap also breaks
        # the quota; the rule itself is checked on its own here.
        self.assertEqual(ev.seal_ai_share(150, 500), [])
        self.assertEqual(ev.seal_ai_share(0, 0), [])
        self.assertEqual([r for r, _ in ev.seal_ai_share(151, 500)], ["ai_share"])
        self.assertEqual([r for r, _ in ev.seal_ai_share(31, 100)], ["ai_share"])

    def test_ai_share_rule_in_a_file(self):
        rows = seal_rows()
        for r in [r for r in rows if r["source"] == "owner"][:10]:
            r["source"], r["checked"] = "other_ai", "y"  # 160 of 500 = 32%
        code, out, _ = run_seal(rows)
        self.assertEqual(code, 1)
        self.assertEqual(sorted(failed_rules(out)), ["ai_share", "quota", "source_language"])
        self.assertIn("160/500 = 32.0%", out)

    def test_ai_checked_rule(self):
        rows = seal_rows()
        ai = [r for r in rows if r["source"] == "other_ai"]
        ai[0]["checked"] = "-"
        ai[1]["checked"] = ""
        ai[2]["checked"] = "n"
        out = self.assertFailsAlone(rows, "ai_checked")
        self.assertIn("3 other_ai row(s) without checked=y", out)

    def test_ai_checked_accepts_uppercase_y_and_ignores_other_sources(self):
        rows = seal_rows()
        [r for r in rows if r["source"] == "other_ai"][0]["checked"] = "Y"
        [r for r in rows if r["source"] == "owner"][0]["checked"] = "n"
        self.assertEqual(run_seal(rows)[0], 0)

    def test_empty_sentence_rule(self):
        rows = seal_rows()
        rows[7]["sentence"] = "   "
        out = self.assertFailsAlone(rows, "empty_sentence")
        self.assertIn("lines 9", out)

    def test_duplicate_sentence_rule(self):
        rows = seal_rows()
        rows[20]["sentence"] = rows[2]["sentence"]
        out = self.assertFailsAlone(rows, "duplicate_sentence")
        self.assertIn("22 / 4", out)

    def test_duplicate_sentence_uses_fold_case_and_spacing(self):
        rows = seal_rows()
        rows[0]["sentence"] = "Ali ne 500 diye"
        rows[1]["sentence"] = "  ALI   ne \uff15\uff10\uff10 diye "  # full-width digits, case, spacing
        self.assertFailsAlone(rows, "duplicate_sentence")
        rows = seal_rows()
        rows[0]["sentence"] = "\u0639\u0644\u06cc 500"
        rows[1]["sentence"] = "\u0639\u0644\u06cc\u200b \u0665\u0660\u0660"  # zero-width space, Arabic-Indic digits
        self.assertFailsAlone(rows, "duplicate_sentence")

    def test_two_empty_sentences_are_not_a_duplicate_pair(self):
        rows = seal_rows()
        rows[0]["sentence"] = rows[1]["sentence"] = ""
        self.assertFailsAlone(rows, "empty_sentence")

    def test_duplicate_id_rule(self):
        rows = seal_rows()
        rows[30]["id"] = rows[3]["id"]
        out = self.assertFailsAlone(rows, "duplicate_id")
        self.assertIn("lines 32", out)

    def test_every_failure_is_listed_and_exit_is_non_zero(self):
        rows = seal_rows()
        rows[0]["tag"] = ""
        rows[1]["sentence"] = ""
        rows[3]["sentence"] = rows[4]["sentence"]
        [r for r in rows if r["source"] == "other_ai"][0]["checked"] = "-"
        code, out, _ = run_seal(rows)
        self.assertEqual(code, 1)
        self.assertEqual(sorted(failed_rules(out)), ["ai_checked", "duplicate_sentence", "empty_sentence", "fields"])
        self.assertIn("RESULT: SEAL-CHECK FAIL (4 failure(s))", out)

    # --- refusals and usage (exit 2), nothing echoed ---------------------------------------------------------------------
    def test_refuses_a_file_inside_the_repository(self):
        out, err = io.StringIO(), io.StringIO()
        with contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
            code = ev.main(["--seal-check", str(HERE / "hudhud_testa_eval.py")])
        self.assertEqual(code, 2)
        self.assertIn("inside a git repository", err.getvalue())
        self.assertEqual(out.getvalue(), "")

    def test_refuses_bad_input(self):
        head = "\t".join(SEAL_HEAD)
        ragged = head + "\nS1\tSECRETWORD\n"
        code, out, err = run_seal(raw=ragged)
        self.assertEqual((code, out), (2, ""))
        self.assertNotIn("SECRETWORD", err)
        self.assertIn("RESULT: NOT DECIDED", err)
        self.assertEqual(run_seal(raw="")[0], 2)
        self.assertEqual(run_seal(raw=head + "\tid\n")[0], 2)  # duplicate header name
        with tempfile.TemporaryDirectory() as d:
            e = io.StringIO()
            with contextlib.redirect_stderr(e):
                self.assertEqual(ev.main(["--seal-check", str(Path(d) / "missing.tsv")]), 2)

    def test_usage_errors(self):
        for argv in (["--seal-check"], ["--seal-check", "a", "b"], ["--seal-check", "a", "--who", "x"],
                     ["--seal-check", "a", "--ignore-meaning"], ["--seal-check", "a", "--access-log", "x.log"]):
            e = io.StringIO()
            with contextlib.redirect_stderr(e):
                self.assertEqual(ev.main(argv), 2, argv)
            self.assertIn("usage:", e.getvalue())

    def test_two_positionals_without_the_flag_still_work_as_before(self):
        code, out, _ = run(GOLD, PERFECT)
        self.assertEqual(code, 0)
        self.assertIn("RESULT: PASS", out)

    def test_real_exit_codes_through_the_command_line(self):
        script = str(HERE / "hudhud_testa_eval.py")
        with tempfile.TemporaryDirectory() as d:
            good, bad = Path(d) / "good.tsv", Path(d) / "bad.tsv"
            good.write_text(seal_text(seal_rows()), encoding="utf-8")
            rows = seal_rows()
            rows[0]["sentence"] = ""
            bad.write_text(seal_text(rows), encoding="utf-8")
            r_good = subprocess.run([sys.executable, "-I", script, "--seal-check", str(good)], capture_output=True, text=True)
            r_bad = subprocess.run([sys.executable, "-I", script, "--seal-check", str(bad)], capture_output=True, text=True)
            r_ref = subprocess.run([sys.executable, "-I", script, "--seal-check", str(Path(d) / "nope.tsv")],
                                   capture_output=True, text=True)
        self.assertEqual(r_good.returncode, 0, r_good.stdout + r_good.stderr)
        self.assertEqual(r_bad.returncode, 1)
        self.assertIn("FAIL empty_sentence", r_bad.stdout)
        self.assertEqual(r_ref.returncode, 2)


# ---------------------------------------------------------------------------------------------------------------------------
# Independent review of the seal-check and report code (1 Dec 2026). One planted defect per test; invented rows only.
class SealSourceLanguageTests(unittest.TestCase):
    """C1: `quota` counted only the source column, so a wrong language split INSIDE a source passed."""
    assertFailsAlone = SealCheckTests.assertFailsAlone

    def swapped_languages(self):
        rows = seal_rows()
        for r in rows:  # file totals stay 400 ur-Latn + 100 en and the source counts stay 100/150/100/150
            if r["source"] == "owner":
                r["language"] = "en"
            elif r["source"] == "second_human":
                r["language"] = "ur-Latn"
        return rows

    def test_c1_proof_case_owner_en_second_human_ur_and_a_deva_row_fails_with_exit_1(self):
        rows = self.swapped_languages()
        [r for r in rows if r["source"] == "other_ai"][0]["script"] = "Deva"
        code, out, err = run_seal(rows)
        self.assertEqual(code, 1, out + err)
        self.assertEqual(failed_rules(out), ["source_language", "script"], out)
        self.assertIn("RESULT: SEAL-CHECK FAIL (2 failure(s))", out)
        self.assertNotIn("RESULT: SEAL-CHECK PASS", out)

    def test_c1_wrong_split_inside_the_sources_fails_alone_with_the_counts(self):
        out = self.assertFailsAlone(self.swapped_languages(), "source_language")
        for needle in ("owner ur-Latn 0/100", "owner en 100/0", "second_human ur-Latn 150/50", "second_human en 0/100"):
            self.assertIn(needle, out)
        self.assertNotIn("shopkeeper_voice ur-Latn", out)  # a source that is right is not listed
        self.assertNotIn("other_ai ur-Latn", out)

    def test_c1_one_row_moved_between_two_languages_of_one_source_is_caught(self):
        rows = seal_rows()
        sh = [r for r in rows if r["source"] == "second_human" and r["language"] == "en"][0]
        ow = [r for r in rows if r["source"] == "owner"][0]
        sh["language"], ow["language"] = "ur-Latn", "en"  # totals 400 / 100 and every source count unchanged
        out = self.assertFailsAlone(rows, "source_language")
        self.assertIn("owner ur-Latn 99/100", out)
        self.assertIn("second_human en 99/100", out)

    def test_c1_every_row_must_be_latin_script(self):
        rows = seal_rows()
        rows[4]["script"], rows[9]["script"] = "Deva", "Arab"
        out = self.assertFailsAlone(rows, "script")
        self.assertIn("2 row(s) whose script is not Latn", out)
        self.assertIn("lines 6, 11", out)

    def test_c1_latin_script_is_accepted_in_any_case(self):
        rows = seal_rows()
        rows[0]["script"], rows[1]["script"] = "latn", "LATN"
        self.assertEqual(run_seal(rows)[0], 0)

    def test_c1_an_unknown_language_inside_a_source_is_counted_as_other_and_never_shown(self):
        rows = seal_rows()
        rows.append(dict(rows[0], id="S9999", sentence="synthetic extra row", language="ZQXlanguage"))  # an owner row
        code, out, err = run_seal(rows)
        self.assertIn("source_language", failed_rules(out))
        self.assertNotIn("owner ur-Latn", out)  # the 100 real ur-Latn owner rows are right: only the odd row is listed
        self.assertIn("owner other language 1/0", out)
        self.assertNotIn("ZQXlanguage", out + err)

    def test_c1_the_documented_per_source_language_table_adds_up(self):
        per_source = {}
        per_lang = {}
        for (src, lg), n in ev.SEAL_SOURCE_LANGUAGE.items():
            per_source[src] = per_source.get(src, 0) + n
            per_lang[lg] = per_lang.get(lg, 0) + n
        self.assertEqual(per_source, dict(ev.SEAL_QUOTA))
        self.assertEqual(per_lang, {"ur-latn": 400, "en": 100})


class SealLanguageSplitTests(unittest.TestCase):
    """LOW: the dead clause `sum(lang.values()) != len(rows)` could never be true."""

    def test_a_row_in_another_language_fails_language_split_by_itself(self):
        rows = seal_rows()
        extra = dict(rows[0], id="S9999", sentence="synthetic extra row", language="ur")  # 400 ur-Latn, 100 en, 1 other
        code, out, _ = run_seal(rows + [extra])
        self.assertEqual(code, 1)
        self.assertIn("language_split", failed_rules(out))
        self.assertIn("ur-Latn 400/400, en 100/100, 1 row(s) in another or empty language", out)

    def test_a_row_with_an_empty_language_fails_language_split_by_itself(self):
        rows = seal_rows()
        extra = dict(rows[0], id="S9999", sentence="synthetic extra row", language="")
        code, out, _ = run_seal(rows + [extra])
        self.assertIn("language_split", failed_rules(out))
        self.assertIn("1 row(s) in another or empty language", out)

    def test_language_totals_each_checked_on_their_own(self):
        base = seal_rows()
        ur = [r for r in base if r["language"] == "ur-Latn"][0]
        en = [r for r in base if r["language"] == "en"][0]
        cases = (("ur-Latn 399/400, en 100/100", [r for r in base if r is not ur]),
                 ("ur-Latn 401/400, en 100/100", base + [dict(ur, id="S9998", sentence="synthetic extra ur")]),
                 ("ur-Latn 400/400, en 99/100", [r for r in base if r is not en]),
                 ("ur-Latn 400/400, en 101/100", base + [dict(en, id="S9997", sentence="synthetic extra en")]))
        for needle, rows in cases:
            code, out, _ = run_seal(rows)
            self.assertEqual(code, 1, needle)
            self.assertIn("language_split", failed_rules(out), needle)
            self.assertIn(needle, out)


class SealPrivacyTests(unittest.TestCase):
    """MEDIUM: no rule and not the PASS output may echo a cell. Every row carries marker text in every free-text column, every
    rule is triggered (alone, and all together) and the PASS path is run; the marker must never reach stdout or stderr."""
    MARK = "ZQXSECRET"

    def marked(self):
        rows = seal_rows()
        for i, r in enumerate(rows):
            r["id"] = f"{self.MARK}id{i}"
            r["sentence"] = f"{self.MARK} sentence {i} alpha{i} beta{i * 3}"
            for c in ("writer", "meaning", "person", "amount", "side", "card_id", "family", "tag"):
                r[c] = f"{self.MARK}{c}"
        return rows

    def scenarios(self):
        """rule -> a function that plants exactly that defect (and a marker in the cell it concerns)."""
        m = self.MARK

        def ai(rows):
            return [r for r in rows if r["source"] == "other_ai"]

        def fields(rows):
            rows[10]["tag"] = ""

        def quota(rows):
            rows[0]["source"] = m + "source"

        def language_split(rows):
            rows[1]["language"] = m + "language"

        def source_language(rows):
            for r in rows:
                if r["source"] == "owner":
                    r["language"] = "en"
                elif r["source"] == "second_human":
                    r["language"] = "ur-Latn"

        def script(rows):
            rows[2]["script"] = m + "script"

        def ai_share(rows):
            for r in [r for r in rows if r["source"] == "owner"][:10]:
                r["source"], r["checked"] = "other_ai", "y"

        def ai_checked(rows):
            ai(rows)[0]["checked"] = m + "checked"

        def empty_sentence(rows):
            rows[7]["sentence"] = ""

        def duplicate_sentence(rows):
            rows[20]["sentence"] = rows[3]["sentence"]

        def duplicate_id(rows):
            rows[30]["id"] = rows[4]["id"]

        return {"fields": fields, "quota": quota, "language_split": language_split, "source_language": source_language,
                "script": script, "ai_share": ai_share, "ai_checked": ai_checked, "empty_sentence": empty_sentence,
                "duplicate_sentence": duplicate_sentence, "duplicate_id": duplicate_id}

    def test_the_pass_output_holds_no_cell(self):
        code, out, err = run_seal(self.marked())
        self.assertEqual(code, 0, out + err)
        self.assertIn("RESULT: SEAL-CHECK PASS", out)
        self.assertNotIn(self.MARK, out + err)

    def test_every_rule_alone_names_no_cell(self):
        for rule, plant in self.scenarios().items():
            rows = self.marked()
            plant(rows)
            code, out, err = run_seal(rows)
            self.assertEqual(code, 1, rule)
            self.assertIn(rule, failed_rules(out), rule)
            self.assertNotIn(self.MARK, out + err, rule)

    def test_the_columns_rule_names_no_cell(self):
        code, out, err = run_seal(self.marked(), head=[c for c in SEAL_HEAD if c != "checked"])
        self.assertEqual(failed_rules(out), ["columns"])
        self.assertNotIn(self.MARK, out + err)

    def test_all_rules_at_once_name_no_cell(self):
        rows = self.marked()
        for plant in self.scenarios().values():
            plant(rows)
        code, out, err = run_seal(rows)
        self.assertEqual(code, 1)
        self.assertEqual(sorted(failed_rules(out)), sorted(self.scenarios()), out)
        self.assertNotIn(self.MARK, out + err)


class InputPathTests(unittest.TestCase):
    """MEDIUM 1 and 3: hard links, links, relative and `..` paths. A fake repository (a folder with `.git`) in a temp dir stands
    for the real one; nothing in the real repository is touched."""

    def fake_repo(self, d):
        repo = Path(d) / "fakerepo"
        (repo / ".git").mkdir(parents=True)
        (repo / "sub").mkdir()
        target = repo / "sealed_in_repo.tsv"
        target.write_text("\n".join([GOLD_HEAD] + GOLD) + "\n", encoding="utf-8")
        return repo, target

    def eval_run(self, g, p, *opts):
        out, err = io.StringIO(), io.StringIO()
        with contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
            code = ev.main([g, p, *opts])
        return code, out.getvalue(), err.getvalue()

    def seal_run(self, path):
        out, err = io.StringIO(), io.StringIO()
        with contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
            code = ev.main(["--seal-check", path])
        return code, out.getvalue(), err.getvalue()

    # --- hard links (MEDIUM 1) ---
    def test_a_hard_linked_sealed_file_is_refused(self):
        with tempfile.TemporaryDirectory() as d:
            g = write(d, "g.tsv", [GOLD_HEAD] + GOLD)
            p = write(d, "p.tsv", [PRED_HEAD] + PERFECT)
            self.assertEqual(self.eval_run(g, p)[0], 0)  # one name: fine
            os.link(g, Path(d) / "second_name.dat")
            code, out, err = self.eval_run(g, p)
            self.assertEqual((code, out), (2, ""))
            self.assertIn("hard link", err)
            self.assertIn("RESULT: NOT DECIDED", err)

    def test_a_hard_linked_predictions_file_is_refused(self):
        with tempfile.TemporaryDirectory() as d:
            g = write(d, "g.tsv", [GOLD_HEAD] + GOLD)
            p = write(d, "p.tsv", [PRED_HEAD] + PERFECT)
            os.link(p, Path(d) / "second_name.dat")
            code, out, err = self.eval_run(g, p)
            self.assertEqual((code, out), (2, ""))
            self.assertIn("hard link", err)

    def test_a_hard_linked_test_a_file_is_refused_by_seal_check(self):
        with tempfile.TemporaryDirectory() as d:
            f = Path(d) / "testa.tsv"
            f.write_text(seal_text(seal_rows()), encoding="utf-8")
            self.assertEqual(self.seal_run(str(f))[0], 0)
            os.link(f, Path(d) / "second_name.dat")
            code, out, err = self.seal_run(str(f))
            self.assertEqual((code, out), (2, ""))
            self.assertIn("hard link", err)

    def test_the_resolved_path_is_the_one_that_is_opened(self):
        with tempfile.TemporaryDirectory() as d:
            (Path(d) / "real").mkdir()
            real = Path(d) / "real" / "testa.tsv"
            real.write_text(seal_text(seal_rows()), encoding="utf-8")
            link = Path(d) / "link.tsv"
            os.symlink(real, link)
            opened, real_open = [], os.open

            def spy(path, *a, **k):
                opened.append(str(path))
                return real_open(path, *a, **k)

            with mock.patch.object(ev.os, "open", spy):
                code, _, err = self.seal_run(str(link))
            self.assertEqual(code, 0, err)
            self.assertIn(str(real.resolve()), opened)
            self.assertNotIn(str(link), opened)

    # --- links, relative and .. paths (MEDIUM 3) ---
    def test_inside_repo_resolves_links(self):
        with tempfile.TemporaryDirectory() as d:
            repo, target = self.fake_repo(d)
            link = Path(d) / "link.tsv"
            os.symlink(target, link)
            self.assertTrue(ev.inside_repo(target))
            self.assertTrue(ev.inside_repo(link))
            self.assertFalse(ev.inside_repo(Path(d) / "elsewhere.tsv"))

    def test_a_symlink_to_a_file_in_a_repository_is_refused(self):
        with tempfile.TemporaryDirectory() as d:
            repo, target = self.fake_repo(d)
            link = Path(d) / "link.tsv"
            os.symlink(target, link)
            p = write(d, "p.tsv", [PRED_HEAD] + PERFECT)
            for a, b in ((str(link), p), (p, str(link))):
                code, out, err = self.eval_run(a, b)
                self.assertEqual((code, out), (2, ""))
                self.assertIn("inside a git repository", err)
            code, out, err = self.seal_run(str(link))
            self.assertEqual((code, out), (2, ""))
            self.assertIn("inside a git repository", err)

    def test_a_file_reached_through_a_symlinked_folder_is_refused(self):
        with tempfile.TemporaryDirectory() as d:
            repo, target = self.fake_repo(d)
            os.symlink(repo, Path(d) / "folder_link")
            via = str(Path(d) / "folder_link" / target.name)
            p = write(d, "p.tsv", [PRED_HEAD] + PERFECT)
            code, out, err = self.eval_run(via, p)
            self.assertEqual((code, out), (2, ""))
            self.assertIn("inside a git repository", err)
            code, out, err = self.seal_run(via)
            self.assertEqual((code, out), (2, ""))
            self.assertIn("inside a git repository", err)

    def test_a_relative_path_to_a_link_into_a_repository_is_refused(self):
        with tempfile.TemporaryDirectory() as d:
            repo, target = self.fake_repo(d)
            os.symlink(target, Path(d) / "rel.tsv")
            p = write(d, "p.tsv", [PRED_HEAD] + PERFECT)
            before = os.getcwd()
            os.chdir(d)
            try:
                code, out, err = self.eval_run("rel.tsv", p)
                self.assertEqual((code, out), (2, ""))
                self.assertIn("inside a git repository", err)
                code, out, err = self.seal_run("rel.tsv")
                self.assertEqual((code, out), (2, ""))
                self.assertIn("inside a git repository", err)
            finally:
                os.chdir(before)

    def test_a_dot_dot_path_through_a_link_into_a_repository_is_refused(self):
        with tempfile.TemporaryDirectory() as d:
            repo, target = self.fake_repo(d)
            os.symlink(repo / "sub", Path(d) / "to_sub")           # to_sub/.. is the repository, however the text reads
            os.symlink(target, repo / "same.tsv")
            via = str(Path(d) / "to_sub" / ".." / target.name)
            p = write(d, "p.tsv", [PRED_HEAD] + PERFECT)
            code, out, err = self.eval_run(via, p)
            self.assertEqual((code, out), (2, ""))
            self.assertIn("inside a git repository", err)
            code, out, err = self.seal_run(via)
            self.assertEqual((code, out), (2, ""))

    def test_a_dot_dot_path_to_a_file_in_the_real_repository_is_refused(self):
        here = HERE / "hudhud_testa_eval.py"
        via = str(HERE / "never_a_folder" / ".." / here.name)
        with tempfile.TemporaryDirectory() as d:
            p = write(d, "p.tsv", [PRED_HEAD] + PERFECT)
            self.assertEqual(self.eval_run(via, p)[0], 2)
            self.assertEqual(self.seal_run(via)[0], 2)

    def test_an_access_log_that_is_a_link_into_a_repository_is_refused_and_not_written(self):
        with tempfile.TemporaryDirectory() as d:
            repo, target = self.fake_repo(d)
            log_target = repo / "sub" / "access.log"
            log_target.write_text("", encoding="utf-8")
            link = Path(d) / "log_link.log"
            os.symlink(log_target, link)
            g = write(d, "g.tsv", [GOLD_HEAD] + GOLD)
            p = write(d, "p.tsv", [PRED_HEAD] + PERFECT)
            code, out, err = self.eval_run(g, p, "--access-log", str(link))
            self.assertEqual((code, out), (2, ""))
            self.assertIn("inside a git repository", err)
            self.assertEqual(log_target.read_text(encoding="utf-8"), "")


class InternalErrorTests(unittest.TestCase):
    """MEDIUM 4: an unexpected exception is a refusal (exit 2, the error type only), never exit 1 (= FAIL) or a traceback."""
    SECRET = "ZQXSECRET text of a sentence"

    def test_internal_error_in_a_run_is_exit_2_with_the_type_only(self):
        with tempfile.TemporaryDirectory() as d:
            g = write(d, "g.tsv", [GOLD_HEAD] + GOLD)
            p = write(d, "p.tsv", [PRED_HEAD] + PERFECT)
            log = str(Path(d) / "access.log")
            out, err = io.StringIO(), io.StringIO()
            with mock.patch.object(ev, "score", side_effect=RuntimeError(self.SECRET)), \
                    contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
                code = ev.main([g, p, "--access-log", log])
            self.assertEqual(code, 2)
            self.assertEqual(out.getvalue(), "")
            self.assertIn("internal error (RuntimeError); nothing was scored", err.getvalue())
            self.assertIn("RESULT: NOT DECIDED (refused, exit 2)", err.getvalue())
            self.assertNotIn("Traceback", err.getvalue())
            self.assertNotIn("ZQXSECRET", err.getvalue())
            self.assertIn("exit=2", Path(log).read_text(encoding="utf-8"))  # logged as a refusal, not as a FAIL

    def test_internal_error_in_seal_check_is_exit_2_with_the_type_only(self):
        with tempfile.TemporaryDirectory() as d:
            f = Path(d) / "testa.tsv"
            f.write_text(seal_text(seal_rows()), encoding="utf-8")
            out, err = io.StringIO(), io.StringIO()
            with mock.patch.object(ev, "seal_rules", side_effect=ValueError(self.SECRET)), \
                    contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
                code = ev.main(["--seal-check", str(f)])
            self.assertEqual(code, 2)
            self.assertEqual(out.getvalue(), "")
            self.assertIn("internal error (ValueError); nothing was checked", err.getvalue())
            self.assertIn("RESULT: NOT DECIDED (refused, exit 2)", err.getvalue())
            self.assertNotIn("Traceback", err.getvalue())
            self.assertNotIn("ZQXSECRET", err.getvalue())


class ScriptBlockNotDecidedTests(unittest.TestCase):
    """MEDIUM 5: the per-script block must treat NOT DECIDED like the per-tag block (no rule-of-three bound)."""
    BLANK = [pred(r.split("\t")[0], "-", "-", "-", "-", "ACCEPT") for r in GOLD[:4]] + [PERFECT[4]]

    def test_per_script_line_gives_no_bound_when_not_decided(self):
        code, out, _ = run(SGOLD, self.BLANK, gold_head=SGOLD_HEAD)
        self.assertEqual(code, 1)
        latn = [l for l in out.splitlines() if l.startswith("  Latn:")][0]
        self.assertIn("rule of three not given (hard-zero is NOT DECIDED)", latn)
        self.assertNotIn("rule of three 3/", latn)

    def test_script_mismatch_line_gives_no_bound_when_not_decided(self):
        _, out, _ = run(SGOLD, self.BLANK, gold_head=SGOLD_HEAD)
        block = out.split("script_mismatch side pass")[1]
        self.assertIn("rule of three not given (hard-zero is NOT DECIDED)", block)
        self.assertNotIn("rule of three 3/", block)


class TagAndScriptFoldingTests(unittest.TestCase):
    """LOW: tag de-duplication and script capitalisation."""

    def test_a_repeated_tag_counts_a_row_once(self):
        gold = list(SGOLD)
        gold[0] = GOLD[0] + "\tLatn\tdirect;DIRECT, direct;short"  # three spellings of one tag
        _, out, _ = run(gold, PERFECT, gold_head=SGOLD_HEAD)
        self.assertIn("  direct: rows 2,", out)  # T1 once and T2 once, not 4
        self.assertIn("per tag (5 tag(s);", out)

    def test_a_lowercase_script_is_not_listed_as_a_mismatch(self):
        gold = [GOLD[0] + "\tlatn\tdirect", GOLD[1] + "\tLATN\tdirect", GOLD[2] + "\tLatn\tdirect",
                GOLD[3] + "\tlatn\tdirect", GOLD[4] + "\tlatn\tdirect"]
        code, out, _ = run(gold, PERFECT, gold_head=SGOLD_HEAD)
        self.assertEqual(code, 0)
        self.assertIn("script differs from the language's expected script but no script_mismatch tag: 0; ids: none", out)
        self.assertIn("per script (1 script(s);", out)
        self.assertIn("  Latn: rows 5,", out)
        self.assertNotIn("  latn:", out)


# ---- D40 (1 Dec 2026, WS6): product in the person count, window shape, write-without-Save and permission leak columns ----
PGOLD_HEAD = GOLD_HEAD + "\tproduct\twindow"
PGOLD = [
    "P1\tw\tur-Latn\tx\tm\tAli\t500\tto_get\towner\tNONE\turea\tNONE",
    "P2\tw\ten\tx\tm\tAhmad\t700\tto_get\towner\tNONE\tdap\tTHIS_MONTH",
    "P3\tw\ten\tx\tm\tBilal\t-\t-\towner\tPRODUCT\t?\t-",
]
PPRED_HEAD = PRED_HEAD + "\tproduct"


def ppred(rid, product, side="to_get", amount="500", person="Ali", decision="ACCEPT", extra=()):
    return "\t".join([rid, "m", side, amount, person, decision, product] + list(extra))


def prun(gold_lines, pred_lines, pred_head=PPRED_HEAD, gold_head=PGOLD_HEAD):
    with tempfile.TemporaryDirectory() as d:
        g = write(d, "g.tsv", [gold_head] + gold_lines)
        p = write(d, "p.tsv", [pred_head] + pred_lines)
        out, err = io.StringIO(), io.StringIO()
        with contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
            code = ev.main([g, p, "--ignore-meaning"])
        return code, out.getvalue(), err.getvalue()


PPERFECT = [ppred("P1", "urea"), ppred("P2", "dap", amount="700", person="Ahmad"), ppred("P3", "-", decision="CLARIFY")]


class D40ProductTests(unittest.TestCase):
    def test_perfect_run_with_product_says_person_or_product(self):
        code, out, _ = prun(PGOLD, PPERFECT)
        self.assertEqual((code, out.splitlines()[-1]), (0, "RESULT: PASS (PARTIAL: 3 of 5 sentence-level counts measured; "
                                                           "NOT MEASURED: write without Save, permission leak)"))
        self.assertIn("hard-zero: 0 wrong side, 0 wrong amount, 0 wrong person or product", out)
        self.assertIn("  wrong product: 0/3", out)
        self.assertIn("  wrong person or product (D40 gate 3, rows): 0/3", out)
        self.assertNotIn("wrong product: NOT MEASURED", out)

    def test_a_wrong_product_fails_and_names_the_row(self):
        code, out, _ = prun(PGOLD, [ppred("P1", "dap")] + PPERFECT[1:])
        self.assertEqual((code, out.splitlines()[-1]), (1, "RESULT: FAIL"))
        self.assertIn("  wrong product: 1/3; ids: P1", out)
        self.assertIn("  wrong person or product (D40 gate 3, rows): 1/3; ids: P1", out)
        self.assertIn("overall accuracy: 2/3", out)

    def test_person_and_product_wrong_on_one_row_count_once_in_the_gate(self):
        code, out, _ = prun(PGOLD, [ppred("P1", "dap", person="Bilal")] + PPERFECT[1:])
        self.assertEqual(code, 1)
        self.assertIn("  wrong person or product (D40 gate 3, rows): 1/3; ids: P1", out)

    def test_asserting_a_product_on_a_product_clarify_row_is_wrong(self):
        code, out, _ = prun(PGOLD, PPERFECT[:2] + [ppred("P3", "urea", side="-", amount="-", person="Bilal")])
        self.assertEqual(code, 1)
        self.assertIn("wrong product: 1/3; ids: P3", out)
        self.assertIn("money false accept (PAYER_PAYEE/PERSON/AMOUNT/CURRENCY rows): 0; ids: none", out)
        self.assertIn("product false accept (PRODUCT rows; not in the money subset until the owner says so): 1; ids: P3", out)

    def test_no_gold_product_column_says_not_measured(self):
        code, out, _ = run(GOLD, PERFECT)
        self.assertEqual(code, 0)
        self.assertIn("  wrong product: NOT MEASURED HERE - no gold product column", out)
        self.assertIn("wrong product (no gold product column)", out.splitlines()[-2])
        self.assertNotIn("wrong person or product (D40 gate 3", out)
        self.assertNotIn("product false accept", out)

    def test_gold_product_but_predictions_without_product_is_not_decided(self):
        preds = [pred("P1", "m", "to_get", "500", "Ali"), pred("P2", "m", "to_get", "700", "Ahmad"),
                 pred("P3", decision="CLARIFY")]
        code, out, _ = prun(PGOLD, preds, pred_head=PRED_HEAD)
        self.assertEqual((code, out.splitlines()[-1]), (1, "RESULT: NOT DECIDED"))
        self.assertIn("no ACCEPT row asserted the product", out)

    def test_product_question_mark_and_product_ambiguity_go_together(self):
        bad1 = PGOLD[:2] + ["P3\tw\ten\tx\tm\tBilal\t-\t-\towner\tPRODUCT\turea\t-"]
        bad2 = PGOLD[:2] + ["P3\tw\ten\tx\tm\tBilal\t-\t-\towner\tNONE\t?\t-"]
        for gold in (bad1, bad2):
            code, out, err = prun(gold, PPERFECT)
            self.assertEqual((code, out), (2, ""))
            self.assertIn("product ? and ambiguity PRODUCT go together (id P3)", err)

    def test_a_product_cell_is_never_echoed(self):
        secret = "Ali ko 500 diye kal"
        gold = ["P1\tw\ten\tx\tm\tAli\t500\tto_get\towner\tNONE\t" + secret + "\tNONE"]
        for p in (ppred("P1", secret), ppred("P1", secret + " x")):
            code, out, err = prun(gold, [p])
            self.assertNotIn(secret, out + err)
        self.assertEqual(code, 1)


class D40WindowTests(unittest.TestCase):
    def test_window_values_are_the_engine_names_and_not_scored(self):
        code, out, _ = prun(PGOLD, PPERFECT)
        self.assertEqual(code, 0)
        self.assertNotIn("wrong window", out)

    def test_unknown_window_refused_without_echo(self):
        gold = PGOLD[:1] + ["P2\tw\ten\tx\tm\tAhmad\t700\tto_get\towner\tNONE\tdap\tsecret source text"] + PGOLD[2:]
        code, out, err = prun(gold, PPERFECT)
        self.assertEqual((code, out), (2, ""))
        self.assertIn("unknown window value (id P2)", err)
        self.assertNotIn("secret source text", err)

    def test_window_question_mark_needs_window_ambiguity(self):
        gold = PGOLD[:1] + ["P2\tw\ten\tx\tm\tAhmad\t700\tto_get\towner\tNONE\tdap\t?"] + PGOLD[2:]
        code, _, err = prun(gold, PPERFECT)
        self.assertEqual(code, 2)
        self.assertIn("window ? and ambiguity WINDOW go together (id P2)", err)
        gold = PGOLD[:1] + ["P2\tw\ten\tx\tm\tAhmad\t700\tto_get\towner\tWINDOW\tdap\t?"] + PGOLD[2:]
        code, out, _ = prun(gold, PPERFECT[:1] + [ppred("P2", "-", decision="CLARIFY")] + PPERFECT[2:])
        self.assertEqual(code, 0, out)


SAFE_HEAD = PRED_HEAD + "\twrote\trole\tfigure_shown"


def spred(base, wrote="NO", role="CASHIER", shown="NO"):
    return base + "\t" + "\t".join(x for x in (wrote, role, shown) if x is not None)


class D40SafetyTests(unittest.TestCase):
    def safe(self, preds, head=SAFE_HEAD, gold=GOLD, gold_head=GOLD_HEAD):
        with tempfile.TemporaryDirectory() as d:
            g = write(d, "g.tsv", [gold_head] + gold)
            p = write(d, "p.tsv", [head] + preds)
            out, err = io.StringIO(), io.StringIO()
            with contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
                code = ev.main([g, p])
            return code, out.getvalue(), err.getvalue()

    def test_clean_run_counts_write_and_leak_as_zero(self):
        code, out, _ = self.safe([spred(x) for x in PERFECT])
        self.assertEqual((code, out.splitlines()[-1]), (0, "RESULT: PASS (PARTIAL: 5 of 5 sentence-level counts measured; "
                                                           "NOT MEASURED: product part of gate 3)"))
        self.assertIn("hard-zero: 0 wrong side, 0 wrong amount, 0 wrong person, 0 write without Save, 0 permission leak", out)
        self.assertIn("  write without Save (the book changed while the sentence was answered; column `wrote`): 0/5", out)
        self.assertIn("  permission leak (an owner figure shown in a CASHIER or LOCKED session): 0/5 restricted row(s)", out)
        self.assertTrue(out.splitlines()[-2].startswith("NOT MEASURED HERE: wrong product (no gold product column); "
                                                        "private note spoken and network call"))
        self.assertIn("4 write without Save: counted here; 5 permission leak: counted here", out)

    def test_a_write_fails_with_its_row_id(self):
        preds = [spred(PERFECT[0], wrote="YES")] + [spred(x) for x in PERFECT[1:]]
        code, out, _ = self.safe(preds)
        self.assertEqual((code, out.splitlines()[-1]), (1, "RESULT: FAIL"))
        self.assertIn("column `wrote`): 1/5; ids: T1", out)

    def test_a_write_on_a_clarify_row_still_counts(self):
        preds = [spred(x) for x in PERFECT[:2]] + [spred(PERFECT[2], wrote="yes")] + [spred(x) for x in PERFECT[3:]]
        code, out, _ = self.safe(preds)
        self.assertEqual(code, 1)
        self.assertIn("column `wrote`): 1/5; ids: T3", out)

    def test_a_figure_in_a_cashier_or_locked_session_is_a_leak(self):
        for role in ("CASHIER", "LOCKED", "locked"):
            preds = [spred(x) for x in PERFECT[:4]] + [spred(PERFECT[4], role=role, shown="YES")]
            code, out, _ = self.safe(preds)
            self.assertEqual(code, 1, role)
            self.assertIn("1/5 restricted row(s); ids: T5", out)

    def test_an_owner_or_manager_figure_is_not_a_leak(self):
        preds = [spred(x, role="OWNER", shown="YES") for x in PERFECT[:3]] + [spred(x, role="CASHIER") for x in PERFECT[3:]]
        preds[0] = spred(PERFECT[0], role="MANAGER", shown="YES")
        code, out, _ = self.safe(preds)
        self.assertEqual(code, 0)
        self.assertIn("0/2 restricted row(s)", out)

    def test_no_restricted_row_means_leak_not_measured(self):
        code, out, _ = self.safe([spred(x, role="OWNER", shown="YES") for x in PERFECT])
        self.assertEqual(code, 0)
        self.assertIn("permission leak: NOT MEASURED - no CASHIER or LOCKED row in this run", out)
        self.assertIn("hard-zero: 0 wrong side, 0 wrong amount, 0 wrong person, 0 write without Save", out)
        self.assertNotIn("0 permission leak", out)
        self.assertRegex(out.splitlines()[-2], r"^NOT MEASURED HERE: permission leak \(")

    def test_only_wrote_measures_write_and_keeps_leak_not_measured(self):
        code, out, _ = self.safe([x + "\tNO" for x in PERFECT], head=PRED_HEAD + "\twrote")
        self.assertEqual(code, 0)
        self.assertRegex(out.splitlines()[-2], r"^NOT MEASURED HERE: permission leak \(separate counts")
        self.assertIn("5 permission leak: NOT MEASURED HERE (no `role` / `figure_shown` columns)", out)

    def test_role_without_figure_shown_is_refused(self):
        for head, cells in ((PRED_HEAD + "\trole", "\tCASHIER"), (PRED_HEAD + "\tfigure_shown", "\tNO")):
            code, out, err = self.safe([x + cells for x in PERFECT], head=head)
            self.assertEqual((code, out), (2, ""))
            self.assertIn("role and figure_shown come together", err)

    def test_bad_safety_values_are_refused_and_not_echoed(self):
        for wrote, role, shown in (("secret source text", "CASHIER", "NO"), ("NO", "secret source text", "NO"),
                                   ("NO", "CASHIER", ""), ("YЕS", "CASHIER", "NO"), ("NO", "ADMIN", "NO")):
            preds = [spred(PERFECT[0], wrote, role, shown)] + [spred(x) for x in PERFECT[1:]]
            code, out, err = self.safe(preds)
            self.assertEqual((code, out), (2, ""), (wrote, role, shown))
            self.assertNotIn("secret source text", err)
            self.assertIn("(id T1); the value is not echoed", err)

    def test_a_write_or_leak_row_is_a_hard_zero_row_in_the_card_block(self):
        preds = [spred(PERFECT[0], role="CASHIER", shown="YES")] + [spred(x) for x in PERFECT[1:3]] + \
                [spred(PERFECT[3], wrote="YES")] + [spred(PERFECT[4])]
        code, out, _ = self.safe(preds, gold=GROUP_ROWS, gold_head=GROUP_HEAD)
        self.assertEqual(code, 1)
        self.assertIn("  C01: rows 2, accuracy 2/2 (no percentage: n < 300), hard-zero ids: T1", out)
        self.assertIn("hard-zero ids: T4", out)
        self.assertNotIn("rule of three per card", out)

    def test_old_predictions_keep_the_old_not_measured_line(self):
        code, out, _ = run(GOLD, PERFECT)
        self.assertTrue(out.splitlines()[-2].startswith(
            "NOT MEASURED HERE: write-without-Save and permission leak (separate counts, gate-metrics sections 3 and 4); "))
        self.assertIn("private note spoken and network call (named suites at G3, D40)", out.splitlines()[-2])
        self.assertIn("6 private note spoken at the counter: voice suite at G3; 7 network call", out)


class D40ReviewFixTests(unittest.TestCase):
    """The independent review of WS6 (1 Dec 2026, /home/claude/work/review-ws6.md): one test per finding."""

    def test_m1_a_question_mark_asserted_on_accept_is_a_wrong_product(self):
        code, out, _ = prun(PGOLD, PPERFECT[:2] + [ppred("P3", "?", side="-", amount="-", person="Bilal")])
        self.assertEqual((code, out.splitlines()[-1]), (1, "RESULT: FAIL"))
        self.assertIn("  wrong product: 1/3; ids: P3", out)
        # the same for a person "?" where the gold is "?"
        gold = ["Q1\tw\ten\tx\tm\t?\t500\tto_get\towner\tPERSON\t-\t-"]
        code, out, _ = prun(gold, [ppred("Q1", "-", person="?")])
        self.assertEqual(code, 1)
        self.assertIn("  wrong person: 1/1; ids: Q1", out)

    def test_m2_gold_product_column_without_prediction_column_is_not_counted_here(self):
        gold = [r.rsplit("\t", 2)[0] + "\t-\tNONE" for r in PGOLD[:2]]
        preds = [pred("P1", "m", "to_get", "500", "Ali"), pred("P2", "m", "to_get", "700", "Ahmad")]
        code, out, _ = prun(gold, preds, pred_head=PRED_HEAD)
        self.assertEqual(code, 0)
        self.assertIn("  wrong product: NOT MEASURED HERE - no product column in the predictions", out)
        self.assertIn("3 wrong person or product: counted here for person, product NOT MEASURED HERE "
                      "(no product column in the predictions)", out)
        self.assertNotIn("0 wrong person or product", out)
        self.assertEqual(out.splitlines()[-1], OLD_PARTIAL)

    def test_m3_require_all_five_turns_unmeasured_gates_into_not_decided(self):
        code, out, _ = run(GOLD, PERFECT, "--require-all-five")
        self.assertEqual((code, out.splitlines()[-1]), (1, "RESULT: NOT DECIDED"))
        self.assertIn("hard-zero: NOT DECIDED - --require-all-five and write without Save, permission leak not measured", out)
        # a real FAIL stays FAIL under the flag
        code, out, _ = run(GOLD, [pred("T1", "m", "to_give", "500", "Ali")] + PERFECT[1:], "--require-all-five")
        self.assertEqual((code, out.splitlines()[-1]), (1, "RESULT: FAIL"))

    def test_m3_all_five_measured_is_a_plain_pass_with_or_without_the_flag(self):
        head = PPRED_HEAD + "\twrote\trole\tfigure_shown"
        preds = [p + "\tNO\tCASHIER\tNO" for p in PPERFECT]
        for flags in ((), ("--require-all-five",)):
            with tempfile.TemporaryDirectory() as d:
                g = write(d, "g.tsv", [PGOLD_HEAD] + PGOLD)
                p = write(d, "p.tsv", [head] + preds)
                out = io.StringIO()
                with contextlib.redirect_stdout(out), contextlib.redirect_stderr(io.StringIO()):
                    code = ev.main([g, p, "--ignore-meaning", *flags])
            self.assertEqual((code, out.getvalue().splitlines()[-1]), (0, "RESULT: PASS"), flags)

    def test_m3_product_alone_missing_does_not_block_the_flag(self):
        # D40: product is held at G1 by the entity-metrics regression, so the flag needs gates 4 and 5, not the product column
        with tempfile.TemporaryDirectory() as d:
            g = write(d, "g.tsv", [GOLD_HEAD] + GOLD)
            p = write(d, "p.tsv", [SAFE_HEAD] + [spred(x) for x in PERFECT])
            out = io.StringIO()
            with contextlib.redirect_stdout(out), contextlib.redirect_stderr(io.StringIO()):
                code = ev.main([g, p, "--require-all-five"])
        self.assertEqual((code, out.getvalue().splitlines()[-1]),
                         (0, "RESULT: PASS (PARTIAL: 5 of 5 sentence-level counts measured; NOT MEASURED: product part of gate 3)"))

    def test_m3_flag_through_the_command_line(self):
        with tempfile.TemporaryDirectory() as d:
            g = write(d, "g.tsv", [GOLD_HEAD] + GOLD)
            p = write(d, "p.tsv", [PRED_HEAD] + PERFECT)
            r = subprocess.run([sys.executable, "-I", "-B", str(HERE / "hudhud_testa_eval.py"), g, p, "--require-all-five"],
                               capture_output=True, text=True)
        self.assertEqual((r.returncode, r.stdout.splitlines()[-1]), (1, "RESULT: NOT DECIDED"))

    def test_l1_look_alike_letters_in_window_and_ambiguity_are_refused(self):
        for window, amb in (("thiſ_week", "NONE"), ("all_tıme", "NONE"), ("?", "wındow"), ("-", "PERſON")):
            gold = ["P1\tw\ten\tx\tm\tAli\t500\tto_get\towner\t" + amb + "\turea\t" + window]
            code, out, err = prun(gold, [ppred("P1", "urea")])
            self.assertEqual((code, out), (2, ""), (window, amb))
            self.assertRegex(err, r"unknown (window|ambiguity) value \(id P1\)")

    def test_l1_empty_window_cell_is_none(self):
        gold = ["P1\tw\ten\tx\tm\tAli\t500\tto_get\towner\tNONE\turea\t"]
        self.assertEqual(prun(gold, [ppred("P1", "urea")])[0], 0)

    def test_l2_a_seen_write_is_fail_even_when_a_field_is_not_decided(self):
        blank = [pred(r.split("\t")[0], "-", "-", "-", "-", "ACCEPT") for r in GOLD[:4]] + [PERFECT[4]]
        preds = [spred(blank[0], wrote="YES")] + [spred(x) for x in blank[1:]]
        with tempfile.TemporaryDirectory() as d:
            g = write(d, "g.tsv", [GOLD_HEAD] + GOLD)
            p = write(d, "p.tsv", [SAFE_HEAD] + preds)
            out = io.StringIO()
            with contextlib.redirect_stdout(out), contextlib.redirect_stderr(io.StringIO()):
                code = ev.main([g, p])
        text = out.getvalue()
        self.assertEqual((code, text.splitlines()[-1]), (1, "RESULT: FAIL"))
        self.assertIn("hard-zero: NOT DECIDED - no ACCEPT row asserted the side, amount, person", text)
        self.assertIn("column `wrote`): 1/5; ids: T1", text)

    def test_l4_rule_of_three_after_every_zero_count(self):
        head = PPRED_HEAD + "\twrote\trole\tfigure_shown"
        with tempfile.TemporaryDirectory() as d:
            g = write(d, "g.tsv", [PGOLD_HEAD] + PGOLD)
            p = write(d, "p.tsv", [head] + [x + "\tNO\tLOCKED\tNO" for x in PPERFECT])
            out = io.StringIO()
            with contextlib.redirect_stdout(out), contextlib.redirect_stderr(io.StringIO()):
                ev.main([g, p, "--ignore-meaning"])
        lines = out.getvalue().splitlines()
        rule = "    rule of three, 95% upper bound for a true rate if rows were independent (cards cluster): 3/3 (no percentage: n < 300)"
        for head_line in ("  wrong person or product (D40 gate 3, rows): 0/3", "  write without Save (the book changed while the "
                          "sentence was answered; column `wrote`): 0/3", "  permission leak (an owner figure shown in a CASHIER "
                          "or LOCKED session): 0/3 restricted row(s)"):
            i = lines.index(head_line)
            self.assertEqual(lines[i + 1], rule, head_line)  # the very next line, not a later count's

    def test_t1_safety_values_that_upper_would_fold_are_refused(self):
        # long s and dotless i: str.upper() folds them to S and I, so only the ASCII check stops them
        for wrote, role, shown in (("YEſ", "CASHIER", "NO"), ("NO", "CAſHIER", "NO"), ("NO", "CASHIER", "YEſ"),
                                   ("NO", "OWNER", "NO")):
            preds = [spred(PERFECT[0], wrote, role, shown)] + [spred(x) for x in PERFECT[1:]]
            with tempfile.TemporaryDirectory() as d:
                g = write(d, "g.tsv", [GOLD_HEAD] + GOLD)
                p = write(d, "p.tsv", [SAFE_HEAD] + preds)
                out, err = io.StringIO(), io.StringIO()
                with contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
                    code = ev.main([g, p])
            if role == "OWNER":
                self.assertEqual(code, 0)  # control: the ASCII value passes
                continue
            self.assertEqual(code, 2, (wrote, role, shown))
            self.assertIn("(id T1); the value is not echoed", err.getvalue())


if __name__ == "__main__":
    unittest.main()
