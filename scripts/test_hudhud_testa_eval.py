#!/usr/bin/env python3
"""Tests for scripts/hudhud_testa_eval.py and the by-name sealed reader of scripts/hudhud_sets.py (G0 gate report 12 item 10).
Tiny INVENTED rows in a temp dir only (names Ali, Ahmad, Bilal); no real or sealed file is ever read.

    python3 -I scripts/test_hudhud_testa_eval.py
"""
import contextlib
import hashlib
import importlib.util
import io
import re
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
        self.assertEqual((code, out.splitlines()[-1]), (0, "RESULT: PASS"))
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
        self.assertEqual((code, out.splitlines()[-1]), (0, "RESULT: PASS"))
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


if __name__ == "__main__":
    unittest.main()
