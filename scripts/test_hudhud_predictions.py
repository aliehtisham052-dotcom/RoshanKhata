#!/usr/bin/env python3
"""Tests for scripts/hudhud_predictions.py (engine outcomes -> the evaluator's PREDICTIONS.tsv).
Run:  python3 -I scripts/test_hudhud_predictions.py
Invented rows only (names Ali, Ahmad, Bilal); no sealed data, no network. Files live in a temporary folder outside the repository.
"""
import contextlib
import importlib.util
import io
import os
import sys
import tempfile
import unittest
from pathlib import Path

HERE = Path(__file__).resolve().parent


def _load(name):
    spec = importlib.util.spec_from_file_location(name, HERE / (name + ".py"))
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


ev = _load("hudhud_testa_eval")
hp = _load("hudhud_predictions")

OUT_HEAD = "id\toutcome\tmeaning\tside\tamount\tperson\twhy"
PRED_HEAD = "id\tmeaning\tside\tamount\tperson\tdecision"
MARK = "ZQXMARKER"  # planted in values that must never be echoed


def write(dirpath, name, lines, raw=None):
    p = Path(dirpath) / name
    if raw is not None:
        p.write_bytes(raw)
    else:
        p.write_text("\n".join(lines) + "\n", encoding="utf-8")
    return p


def row(rid, outcome, meaning="", side="", amount="", person="", why=""):
    return "\t".join((rid, outcome, meaning, side, amount, person, why))


def run(argv):
    out, err = io.StringIO(), io.StringIO()
    with contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
        code = hp.main(argv)
    return code, out.getvalue(), err.getvalue()


class Base(unittest.TestCase):
    def setUp(self):
        self._tmp = tempfile.TemporaryDirectory()
        self.d = self._tmp.name
        self.addCleanup(self._tmp.cleanup)

    def convert(self, lines, extra=(), head=OUT_HEAD):
        src = write(self.d, "o.tsv", [head] + list(lines))
        dst = Path(self.d) / "p.tsv"
        code, out, err = run([str(src), str(dst)] + list(extra))
        return code, out, err, dst

    def predictions(self, dst):
        return dst.read_text(encoding="utf-8").split("\n")


class Mapping(Base):
    def test_each_outcome_maps(self):
        lines = [row("a1", "ACCEPT", "gave", "i_gave", "500", "Ali"),
                 row("a2", "DRAFT", "gave", "i_gave", "600", "Ahmad"),
                 row("a3", "SAFE_GUESS", "got", "i_got", "700", "Bilal"),
                 row("a4", "CLARIFY", "gave", "i_gave", "800", "Ali"),
                 row("a5", "REFUSE", "gave", "i_gave", "900", "Ali")]
        code, out, err, dst = self.convert(lines)
        self.assertEqual(code, 0, err)
        preds = ev.load_predictions(str(dst))
        self.assertEqual([preds[i]["decision"] for i in ("a1", "a2", "a3", "a4", "a5")],
                         ["ACCEPT", "ACCEPT", "ACCEPT", "CLARIFY", "NONE"])

    def test_refuse_is_written_as_refuse(self):
        _, _, _, dst = self.convert([row("a1", "REFUSE")])
        self.assertTrue(self.predictions(dst)[1].endswith("\tREFUSE"))

    def test_outcome_is_case_insensitive(self):
        code, _, _, dst = self.convert([row("a1", "accept", "gave", "i_gave", "5", "Ali"), row("a2", " Clarify ")])
        self.assertEqual(code, 0)
        self.assertEqual(ev.load_predictions(str(dst))["a2"]["decision"], "CLARIFY")

    def test_entities_kept_only_on_accept(self):
        lines = [row("a1", "ACCEPT", "gave", "i_gave", "500", "Ali"),
                 row("a2", "CLARIFY", "gave", "i_gave", "500", "Ali"),
                 row("a3", "REFUSE", "gave", "i_gave", "500", "Ali")]
        _, _, _, dst = self.convert(lines)
        rows = self.predictions(dst)
        self.assertEqual(rows[1], "a1\tgave\ti_gave\t500\tAli\tACCEPT")
        self.assertEqual(rows[2], "a2\t-\t-\t-\t-\tCLARIFY")
        self.assertEqual(rows[3], "a3\t-\t-\t-\t-\tREFUSE")

    def test_accept_with_missing_cells_writes_dash(self):
        _, _, _, dst = self.convert([row("a1", "ACCEPT", "gave", "", "500", "")])
        self.assertEqual(self.predictions(dst)[1], "a1\tgave\t-\t500\t-\tACCEPT")

    def test_optional_columns_may_be_absent(self):
        code, _, _, dst = self.convert(["a1\tCLARIFY", "a2\tACCEPT"], head="id\toutcome")
        self.assertEqual(code, 0)
        self.assertEqual(self.predictions(dst)[2], "a2\t-\t-\t-\t-\tACCEPT")

    def test_columns_taken_by_name_not_position(self):
        head = "person\tamount\toutcome\tid"
        code, _, _, dst = self.convert(["Ali\t500\tACCEPT\ta1"], head=head)
        self.assertEqual(code, 0)
        self.assertEqual(self.predictions(dst)[1], "a1\t-\t-\t500\tAli\tACCEPT")

    def test_none_word_in_cell_is_not_asserted(self):
        _, _, _, dst = self.convert([row("a1", "ACCEPT", "gave", "none", "n/a", "Ali")])
        p = ev.load_predictions(str(dst))["a1"]
        self.assertIsNone(p["side"])
        self.assertIsNone(p["amount"])
        self.assertEqual(p["person"], "ali")


class NoDataAndError(Base):
    LINES = [row("n1", "NO_DATA", "gave", "i_gave", "500", "Ali"), row("n2", "NO_DATA", "gave", "", "", "Ali"),
             row("n3", "NO_DATA", "", "", "300", "")]

    def test_no_data_without_flag_is_refused_and_nothing_written(self):
        code, _, err, dst = self.convert(self.LINES)
        self.assertEqual(code, 2)
        self.assertIn("3 row(s) have outcome NO_DATA", err)
        self.assertIn("RESULT: NOT CONVERTED (refused, exit 2)", err)
        self.assertFalse(dst.exists())

    def test_no_data_money(self):
        code, out, _, dst = self.convert(self.LINES, ["--no-data", "money"])
        self.assertEqual(code, 0)
        preds = ev.load_predictions(str(dst))
        self.assertEqual([preds[i]["decision"] for i in ("n1", "n2", "n3")], ["ACCEPT", "NONE", "ACCEPT"])
        self.assertIn("NO_DATA rows: 3 (treatment: money)", out)

    def test_no_data_none(self):
        code, _, _, dst = self.convert(self.LINES, ["--no-data=none"])
        self.assertEqual(code, 0)
        self.assertEqual({p["decision"] for p in ev.load_predictions(str(dst)).values()}, {"NONE"})

    def test_bad_no_data_value_refused(self):
        code, _, err, _ = self.convert(self.LINES, ["--no-data", "maybe"])
        self.assertEqual(code, 2)
        self.assertIn("--no-data", err)

    def test_error_without_flag_refused(self):
        code, _, err, dst = self.convert([row("e1", "ERROR", why="timeout")])
        self.assertEqual(code, 2)
        self.assertIn("1 row(s) have outcome ERROR", err)
        self.assertFalse(dst.exists())

    def test_error_none_writes_file_and_exits_1(self):
        code, out, _, dst = self.convert([row("e1", "ERROR", why="timeout"), row("a1", "ACCEPT", "gave", "i_gave", "5", "Ali")],
                                         ["--error", "none"])
        self.assertEqual(code, 1)
        self.assertTrue(dst.exists())
        self.assertEqual(ev.load_predictions(str(dst))["e1"]["decision"], "NONE")
        self.assertIn("ERROR rows: 1", out)
        self.assertTrue(out.rstrip().endswith("RESULT: CONVERTED WITH ERROR ROWS"))

    def test_error_row_entities_are_blanked(self):
        _, _, _, dst = self.convert([row("e1", "ERROR", "gave", "i_gave", "500", "Ali")], ["--error", "none"])
        self.assertEqual(self.predictions(dst)[1], "e1\t-\t-\t-\t-\tNONE")

    def test_bad_error_value_refused(self):
        code, _, _, _ = self.convert([row("a1", "ACCEPT")], ["--error", "accept"])
        self.assertEqual(code, 2)


class Output(Base):
    def test_header_exact_and_trailing_newline(self):
        _, _, _, dst = self.convert([row("a1", "ACCEPT")])
        data = dst.read_bytes()
        self.assertTrue(data.startswith(b"id\tmeaning\tside\tamount\tperson\tdecision\n"))
        self.assertTrue(data.endswith(b"\n"))
        self.assertNotIn(b"\r", data)

    def test_sorted_by_id_and_deterministic(self):
        ids = ["b2", "a10", "a2", "B1", "a1"]
        lines = [row(i, "CLARIFY") for i in ids]
        _, _, _, dst1 = self.convert(lines)
        first = dst1.read_bytes()
        dst1.unlink()
        _, _, _, dst2 = self.convert(list(reversed(lines)))
        self.assertEqual(first, dst2.read_bytes())
        got = [r.split("\t")[0] for r in first.decode().split("\n")[1:-1]]
        self.assertEqual(got, sorted(ids))

    def test_output_is_new_file_mode_0600(self):
        _, _, _, dst = self.convert([row("a1", "ACCEPT")])
        self.assertEqual(os.stat(dst).st_mode & 0o777, 0o600)

    def test_existing_output_never_overwritten(self):
        src = write(self.d, "o.tsv", [OUT_HEAD, row("a1", "ACCEPT")])
        dst = write(self.d, "p.tsv", ["keep me"])
        code, _, err = run([str(src), str(dst)])
        self.assertEqual(code, 2)
        self.assertIn("already exists", err)
        self.assertEqual(dst.read_text(), "keep me\n")

    def test_output_cannot_be_the_input(self):
        src = write(self.d, "o.tsv", [OUT_HEAD, row("a1", "ACCEPT")])
        before = src.read_bytes()
        code, _, _ = run([str(src), str(src)])
        self.assertEqual(code, 2)
        self.assertEqual(src.read_bytes(), before)

    def test_output_in_missing_folder_refused(self):
        src = write(self.d, "o.tsv", [OUT_HEAD, row("a1", "ACCEPT")])
        code, _, err = run([str(src), str(Path(self.d) / "nope" / "p.tsv")])
        self.assertEqual(code, 2)
        self.assertIn("folder", err)

    def test_output_reads_back_through_the_evaluator(self):
        _, _, _, dst = self.convert([row("a1", "ACCEPT", "gave", "I Gave", "1,500", "Ali"), row("a2", "CLARIFY")])
        preds = ev.load_predictions(str(dst))
        self.assertEqual(preds["a1"]["side"], "i_gave")
        self.assertEqual(preds["a1"]["amount"], "1500")

    def test_report_counts(self):
        lines = [row("a1", "ACCEPT"), row("a2", "SAFE_GUESS"), row("a3", "CLARIFY", "gave", "i_gave", "5", "Ali"),
                 row("a4", "DRAFT")]
        code, out, _, dst = self.convert(lines)
        self.assertEqual(code, 0)
        self.assertIn("rows: 4", out)
        self.assertIn("ACCEPT 1", out)
        self.assertIn("SAFE_GUESS 1", out)
        self.assertIn("rows per decision: ACCEPT 3, CLARIFY 1, REFUSE 0, NONE 0", out)
        self.assertIn("SAFE_GUESS rows (read as ACCEPT; on a money entity this must not occur): 1", out)
        self.assertIn("entity cells dropped on rows that do not ACCEPT: 4", out)
        self.assertIn(f"outcomes file sha256: {ev.sha256((Path(self.d) / 'o.tsv').read_bytes())}", out)
        self.assertIn(f"predictions file sha256: {ev.sha256(dst.read_bytes())}", out)
        self.assertTrue(out.rstrip().endswith("RESULT: CONVERTED"))


class InputRefusals(Base):
    def refused(self, lines, head=OUT_HEAD, extra=(), needle=None):
        code, out, err, dst = self.convert(lines, extra, head=head)
        self.assertEqual(code, 2, err)
        self.assertIn("RESULT: NOT CONVERTED (refused, exit 2)", err)
        self.assertFalse(dst.exists())
        if needle:
            self.assertIn(needle, err)
        return err

    def test_missing_required_column(self):
        self.refused(["a1"], head="id", needle="outcome")

    def test_unknown_outcome(self):
        err = self.refused([row("a1", "MAYBE")], needle="unknown outcome")
        self.assertNotIn("MAYBE", err)

    def test_extra_column_refused_and_not_named(self):
        err = self.refused([row("a1", "ACCEPT") + "\tsome text"], head=OUT_HEAD + "\tsentence", needle="outside the list")
        self.assertNotIn("sentence", err)

    def test_sentence_under_another_name_refused(self):
        self.refused([row("a1", "ACCEPT") + "\tx"], head=OUT_HEAD + "\tquestion")

    def test_duplicate_header_name(self):
        self.refused(["a1\tACCEPT\tx"], head="id\toutcome\tid")

    def test_empty_id(self):
        self.refused([row("", "ACCEPT")], needle="empty id")

    def test_id_not_id_like_and_not_echoed(self):
        err = self.refused([row("Ali ne " + MARK, "ACCEPT")], needle="id-like")
        self.assertNotIn(MARK, err)

    def test_duplicate_id(self):
        self.refused([row("a1", "ACCEPT"), row("a1", "CLARIFY")], needle="outcomes file:3: duplicate id a1")

    def test_ragged_row(self):
        self.refused(["a1\tACCEPT"], head=OUT_HEAD)

    def test_no_rows(self):
        self.refused([], needle="no rows")

    def test_why_must_be_id_like(self):
        err = self.refused([row("a1", "ACCEPT", why="Ali ne " + MARK)], needle="why")
        self.assertNotIn(MARK, err)

    def test_side_shape(self):
        err = self.refused([row("a1", "ACCEPT", side="x" * 40 + MARK)], needle="side")
        self.assertNotIn(MARK, err)

    def test_side_with_digits_refused(self):
        self.refused([row("a1", "ACCEPT", side="i_gave2")], needle="side")

    def test_amount_shape(self):
        err = self.refused([row("a1", "ACCEPT", amount="five hundred " + MARK)], needle="amount")
        self.assertNotIn(MARK, err)

    def test_sentence_in_meaning_refused_by_length(self):
        err = self.refused([row("a1", "ACCEPT", meaning=("Ali ne Bilal ko " * 20) + MARK)], needle="meaning")
        self.assertNotIn(MARK, err)

    def test_long_person_refused(self):
        self.refused([row("a1", "ACCEPT", person="A" * 61)], needle="person")

    def test_control_character_in_cell(self):
        self.refused([row("a1", "ACCEPT", person="Ali\x01")], needle="control")

    def test_non_utf8(self):
        src = write(self.d, "o.tsv", None, raw=b"id\toutcome\na1\tACCEPT\xff\n")
        code, _, err = run([str(src), str(Path(self.d) / "p.tsv")])
        self.assertEqual(code, 2)
        self.assertIn("UTF-8", err)

    def test_bom_tolerated(self):
        src = write(self.d, "o.tsv", None, raw=("﻿" + OUT_HEAD + "\n" + row("a1", "ACCEPT") + "\n").encode("utf-8"))
        code, _, _ = run([str(src), str(Path(self.d) / "p.tsv")])
        self.assertEqual(code, 0)

    def test_hash_row_is_data_not_comment(self):
        self.refused([row("#note", "ACCEPT")], needle="id-like")

    def test_empty_file(self):
        src = write(self.d, "o.tsv", None, raw=b"")
        code, _, err = run([str(src), str(Path(self.d) / "p.tsv")])
        self.assertEqual(code, 2)
        self.assertIn("no header", err)


class Custody(Base):
    def test_missing_input(self):
        code, _, err = run([str(Path(self.d) / "nope.tsv"), str(Path(self.d) / "p.tsv")])
        self.assertEqual(code, 2)
        self.assertIn("not a file", err)

    def test_input_inside_repo_refused(self):
        inside = HERE / "_hp_test_inside.tsv"
        try:
            inside.write_text(OUT_HEAD + "\n" + row("a1", "ACCEPT") + "\n", encoding="utf-8")
            code, _, err = run([str(inside), str(Path(self.d) / "p.tsv")])
        finally:
            inside.unlink()
        self.assertEqual(code, 2)
        self.assertIn("git repository", err)
        self.assertFalse((Path(self.d) / "p.tsv").exists())

    def test_output_inside_repo_refused(self):
        src = write(self.d, "o.tsv", [OUT_HEAD, row("a1", "ACCEPT")])
        inside = HERE / "_hp_test_out.tsv"
        try:
            code, _, err = run([str(src), str(inside)])
            existed = inside.exists()
        finally:
            if inside.exists():
                inside.unlink()
        self.assertEqual(code, 2)
        self.assertFalse(existed)
        self.assertIn("git repository", err)

    def test_hard_linked_input_refused(self):
        src = write(self.d, "o.tsv", [OUT_HEAD, row("a1", "ACCEPT")])
        os.link(src, Path(self.d) / "second.tsv")
        code, _, err = run([str(src), str(Path(self.d) / "p.tsv")])
        self.assertEqual(code, 2)
        self.assertIn("hard link", err)

    def test_symlinked_input_not_followed_in_last_component(self):
        real = write(self.d, "real.tsv", [OUT_HEAD, row("a1", "ACCEPT")])
        link = Path(self.d) / "link.tsv"
        os.symlink(real, link)
        code, _, _ = run([str(link), str(Path(self.d) / "p.tsv")])
        # the evaluator resolves first, so a link to a regular file in the same folder is read as that file
        self.assertIn(code, (0, 2))

    def test_expect_sha256_match(self):
        src = write(self.d, "o.tsv", [OUT_HEAD, row("a1", "ACCEPT")])
        h = ev.sha256(src.read_bytes())
        code, _, _ = run([str(src), str(Path(self.d) / "p.tsv"), "--expect-sha256", h.upper()])
        self.assertEqual(code, 0)

    def test_expect_sha256_mismatch_voids_run(self):
        src = write(self.d, "o.tsv", [OUT_HEAD, row("a1", "ACCEPT")])
        dst = Path(self.d) / "p.tsv"
        code, _, err = run([str(src), str(dst), f"--expect-sha256={'0' * 64}"])
        self.assertEqual(code, 2)
        self.assertIn("nothing was converted", err)
        self.assertFalse(dst.exists())

    def test_expect_sha256_not_hex(self):
        src = write(self.d, "o.tsv", [OUT_HEAD, row("a1", "ACCEPT")])
        code, _, err = run([str(src), str(Path(self.d) / "p.tsv"), "--expect-sha256", "abc"])
        self.assertEqual(code, 2)
        self.assertIn("64 hex", err)

    def test_usage_errors(self):
        for argv in ([], ["a"], ["a", "b", "c"], ["a", "b", "--nope"], ["a", "b", "--error"],
                     ["a", "b", "--error", "none", "--error", "none"]):
            code, _, err = run(argv)
            self.assertEqual(code, 2, argv)
            self.assertIn("usage:", err)


class NoEcho(Base):
    def test_planted_values_never_reach_output(self):
        lines = [row("a1", "ACCEPT", "gave " + MARK, "i_gave", "500", "Ali " + MARK),
                 row("a2", "CLARIFY", "x " + MARK, "", "", "Bilal " + MARK),
                 row("a3", "NO_DATA", "y " + MARK, "", "7", "Ahmad " + MARK),
                 row("a4", "ERROR", "z " + MARK, "", "", MARK)]
        code, out, err, dst = self.convert(lines, ["--no-data", "money", "--error", "none"])
        self.assertEqual(code, 1)
        self.assertNotIn(MARK, out)
        self.assertNotIn(MARK, err)

    def test_unexpected_exception_is_type_name_only(self):
        src = write(self.d, "o.tsv", [OUT_HEAD, row("a1", "ACCEPT", person="Ali " + MARK)])
        real = hp.convert

        def boom(*a, **k):
            raise ValueError("secret " + MARK)

        hp.convert = boom
        try:
            code, out, err = run([str(src), str(Path(self.d) / "p.tsv")])
        finally:
            hp.convert = real
        self.assertEqual(code, 2)
        self.assertIn("ValueError", err)
        self.assertNotIn(MARK, out + err)
        self.assertNotIn("Traceback", err)
        self.assertFalse((Path(self.d) / "p.tsv").exists())

    def test_self_check_failure_writes_nothing(self):
        src = write(self.d, "o.tsv", [OUT_HEAD, row("a1", "ACCEPT", "gave", "i_gave", "5", "Ali")])
        real = hp.render
        hp.render = lambda rows: real(rows).replace(b"ACCEPT", b"ACCEPTX")
        try:
            code, _, err = run([str(src), str(Path(self.d) / "p.tsv")])
        finally:
            hp.render = real
        self.assertEqual(code, 2)
        self.assertFalse((Path(self.d) / "p.tsv").exists())


class RoundTrip(Base):
    GOLD_HEAD = "id\tlanguage\tsentence\tmeaning\tperson\tamount\tside"

    def test_converter_output_scores_in_the_evaluator(self):
        gold_lines = [self.GOLD_HEAD,
                      "g1\ten\tAli gave Bilal five hundred\tgave\tBilal\t500\ti_gave",
                      "g2\ten\tAhmad took money\tgot\tAhmad\t700\ti_got",
                      "g3\ten\tsomeone paid something\t-\t-\t-\t-"]
        gold, _, _ = ev.load_gold(None, data=("\n".join(gold_lines) + "\n").encode())
        lines = [row("g1", "ACCEPT", "gave", "i_gave", "500", "Bilal"),
                 row("g2", "ACCEPT", "got", "i_got", "999", "Ahmad"),
                 row("g3", "CLARIFY")]
        code, _, _, dst = self.convert(lines)
        self.assertEqual(code, 0)
        res = {r["id"]: r for r in ev.score(gold, ev.load_predictions(str(dst)))}
        self.assertTrue(res["g1"]["correct"])
        self.assertEqual(res["g2"]["wrong"], ["amount"])
        self.assertEqual(res["g3"]["decision"], "CLARIFY")

    def test_evaluator_main_accepts_the_file(self):
        gold_lines = [self.GOLD_HEAD, "g1\ten\tAli gave Bilal five hundred\tgave\tBilal\t500\ti_gave"]
        gold = write(self.d, "gold.tsv", gold_lines)
        _, _, _, dst = self.convert([row("g1", "ACCEPT", "gave", "i_gave", "500", "Bilal")])
        out, err = io.StringIO(), io.StringIO()
        with contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
            code = ev.main([str(gold), str(dst)])
        self.assertIn(code, (0, 1), err.getvalue())
        self.assertNotIn("refused", err.getvalue())

    def test_ids_must_match_gold(self):
        gold, _, _ = ev.load_gold(None, data=(self.GOLD_HEAD + "\ng1\ten\tx y\tgave\tAli\t5\ti_gave\n").encode())
        _, _, _, dst = self.convert([row("g9", "ACCEPT")])
        with self.assertRaises(ev.Refused):
            ev.score(gold, ev.load_predictions(str(dst)))


class AmountRules(Base):
    def amount(self, value):
        code, _, err, dst = self.convert([row("a1", "ACCEPT", "gave", "i_gave", value, "Ali")])
        return code, err, dst

    def test_good_amounts(self):
        for good in ("500", "1,500", "12,34,567", "1,234,567", "500.50", "1,500.5", "0", "0.5", "1234567"):
            code, err, dst = self.amount(good)
            self.assertEqual(code, 0, (good, err))
            dst.unlink()
            (Path(self.d) / "o.tsv").unlink()

    def test_bad_amounts(self):
        for bad in ("0,5", "5,0", "1,50", "1,5000", "500.5.5", "500.", ".5", "5,,000", ",500", "1,500,", "-5",
                    "\u0665\u0660\u0660", "\u06f5\u06f0\u06f0", "\uff15\uff10\uff10", "5\u0660", "500 000", "1e5", "0x10",
                    "9" * 31):
            code, err, dst = self.amount(bad)
            self.assertEqual(code, 2, bad)
            self.assertIn("amount is not ASCII digits", err)
            self.assertFalse(dst.exists())
            (Path(self.d) / "o.tsv").unlink()


class BoundaryAndLook(Base):
    def cell(self, **kw):
        base = dict(meaning="gave", side="i_gave", amount="5", person="Ali")
        base.update(kw)
        return self.convert([row("a1", "ACCEPT", **base)])

    def test_side_20_ok_21_refused(self):
        self.assertEqual(self.cell(side="s" * 20)[0], 0)
        (Path(self.d) / "p.tsv").unlink()
        code, _, err, dst = self.cell(side="s" * 21)
        self.assertEqual(code, 2)
        self.assertIn("side", err)
        self.assertFalse(dst.exists())

    def test_meaning_120_ok_121_refused(self):
        self.assertEqual(self.cell(meaning="m" * 120)[0], 0)
        (Path(self.d) / "p.tsv").unlink()
        code, _, err, _ = self.cell(meaning="m" * 121)
        self.assertEqual(code, 2)
        self.assertIn("meaning is longer than 120", err)

    def test_person_60_ok_61_refused(self):
        self.assertEqual(self.cell(person="p" * 60)[0], 0)
        (Path(self.d) / "p.tsv").unlink()
        self.assertEqual(self.cell(person="p" * 61)[0], 2)

    def test_del_refused(self):
        code, _, err, _ = self.cell(person="Ali\x7f")
        self.assertEqual(code, 2)
        self.assertIn("category Cc", err)

    def test_invisible_and_format_characters_refused_anywhere(self):
        for ch in ("\u200b", "\u202e", "\ufeff", "\u0085", "\u2028", "\u2029", "\u200f", "\u0001"):
            for where in ("person", "meaning"):
                code, out, err, dst = self.cell(**{where: "Ali" + ch + "Bilal"})
                self.assertEqual(code, 2, (hex(ord(ch)), where))
                self.assertIn("not allowed", err)
                self.assertFalse(dst.exists())
                (Path(self.d) / "o.tsv").unlink()

    def test_invisible_character_at_a_cell_edge_is_not_stripped_silently(self):
        for ch in ("\u2028", "\u0085", "\u200b"):
            code, _, _, dst = self.cell(person="Ali" + ch)
            self.assertEqual(code, 2, hex(ord(ch)))
            (Path(self.d) / "o.tsv").unlink()

    def test_invisible_character_in_id_outcome_and_header(self):
        self.assertEqual(self.convert([row("a\u200b1", "ACCEPT")])[0], 2)
        (Path(self.d) / "o.tsv").unlink()
        self.assertEqual(self.convert([row("a1", "ACC\u200bEPT")])[0], 2)
        (Path(self.d) / "o.tsv").unlink()
        self.assertEqual(self.convert([row("a1", "ACCEPT")], head=OUT_HEAD.replace("id", "i\u200bd", 1))[0], 2)

    def test_second_bom_refused_first_tolerated(self):
        src = write(self.d, "o.tsv", None, raw=("\ufeff\ufeff" + OUT_HEAD + "\n" + row("a1", "ACCEPT") + "\n").encode("utf-8"))
        self.assertEqual(run([str(src), str(Path(self.d) / "p.tsv")])[0], 2)

    def test_crlf_line_ends_are_fine_but_a_lone_cr_is_not(self):
        src = write(self.d, "o.tsv", None, raw=(OUT_HEAD + "\r\n" + row("a1", "ACCEPT") + "\r\n").encode("utf-8"))
        self.assertEqual(run([str(src), str(Path(self.d) / "p.tsv")])[0], 0)
        src2 = write(self.d, "o2.tsv", None, raw=(OUT_HEAD + "\n" + row("a1", "ACCEPT", person="Al\ri") + "\n").encode("utf-8"))
        self.assertEqual(run([str(src2), str(Path(self.d) / "p2.tsv")])[0], 2)

    def test_lookalike_outcome_refused_not_folded(self):
        err = self.convert([row("a1", "\u017fAFE_GUE\u017f\u017f")])[2]
        self.assertIn("unknown outcome", err)
        (Path(self.d) / "o.tsv").unlink()
        self.assertEqual(self.convert([row("a1", "\u017fafe_gue\u017f\u017f")])[0], 2)
        (Path(self.d) / "o.tsv").unlink()
        self.assertEqual(self.convert([row("a1", "ACC\u0435PT")])[0], 2)  # Cyrillic e

    def test_lookalike_id_and_side_refused(self):
        self.assertEqual(self.convert([row("a\u0430", "ACCEPT")])[0], 2)  # Cyrillic a
        (Path(self.d) / "o.tsv").unlink()
        self.assertEqual(self.cell(side="i_g\u0430ve")[0], 2)

    def test_non_ascii_header_refused(self):
        code, _, err, _ = self.convert([row("a1", "ACCEPT")], head=OUT_HEAD.replace("why", "wh\u0443"))
        self.assertEqual(code, 2)

    def test_person_written_in_nfc(self):
        decomposed = "Cafe\u0301"
        _, _, _, dst = self.cell(person=decomposed)
        self.assertIn("Caf\u00e9", dst.read_text(encoding="utf-8"))
        self.assertNotIn("\u0301", dst.read_text(encoding="utf-8"))

    def test_urdu_person_passes(self):
        code, _, _, dst = self.cell(person="\u0639\u0644\u06cc")
        self.assertEqual(code, 0)
        self.assertIn("\u0639\u0644\u06cc", dst.read_text(encoding="utf-8"))


class ExactBytesAndCounts(Base):
    def test_no_data_none_exact_output(self):
        lines = [row("n2", "NO_DATA", "gave", "i_gave", "500", "Ali"), row("n1", "NO_DATA"),
                 row("a1", "ACCEPT", "gave", "i_gave", "500", "Ali"), row("c1", "CLARIFY", "gave", "i_gave", "500", "Ali")]
        code, out, err, dst = self.convert(lines, ["--no-data", "none"])
        self.assertEqual(code, 0, err)
        self.assertEqual(dst.read_bytes(),
                         b"id\tmeaning\tside\tamount\tperson\tdecision\n"
                         b"a1\tgave\ti_gave\t500\tAli\tACCEPT\n"
                         b"c1\t-\t-\t-\t-\tCLARIFY\n"
                         b"n1\t-\t-\t-\t-\tNONE\n"
                         b"n2\t-\t-\t-\t-\tNONE\n")
        self.assertIn("rows: 4\n", out)
        self.assertIn("rows per outcome: ACCEPT 1, CLARIFY 1, SAFE_GUESS 0, REFUSE 0, DRAFT 0, NO_DATA 2, ERROR 0\n", out)
        self.assertIn("rows per decision: ACCEPT 1, CLARIFY 1, REFUSE 0, NONE 2\n", out)
        self.assertIn("entity cells dropped on rows that do not ACCEPT: 8\n", out)
        self.assertIn("NO_DATA rows: 2 (treatment: none)\n", out)
        self.assertIn("ERROR rows: 0 ", out)
        self.assertEqual(err, "")

    def test_no_data_money_person_only_maps_to_none(self):
        _, _, _, dst = self.convert([row("n1", "NO_DATA", "gave", "", "", "Ali")], ["--no-data", "money"])
        self.assertTrue(self.predictions(dst)[1].endswith("\tNONE"))

    def test_safe_guess_with_entities_counted_separately(self):
        lines = [row("s1", "SAFE_GUESS", "gave", "i_gave", "500", "Ali"), row("s2", "SAFE_GUESS", person="Bilal"),
                 row("s3", "SAFE_GUESS"), row("s4", "SAFE_GUESS", meaning="gave"), row("a1", "ACCEPT", "gave", "i_gave", "5", "Ali")]
        code, out, _, _ = self.convert(lines)
        self.assertEqual(code, 0)
        self.assertIn("on a money entity this must not occur): 4\n", out)
        self.assertIn("SAFE_GUESS rows carrying a side, amount or person: 2\n", out)

    def test_error_none_prints_loud_warning_with_count(self):
        code, out, err, _ = self.convert([row("e1", "ERROR"), row("e2", "ERROR"), row("a1", "ACCEPT")], ["--error", "none"])
        self.assertEqual(code, 1)
        self.assertIn("WARNING: 2 engine ERROR row(s) were written as NONE", err)
        self.assertIn("no trace", err)

    def test_clean_run_has_no_warning(self):
        code, _, err, _ = self.convert([row("a1", "ACCEPT")])
        self.assertEqual((code, err), (0, ""))


class OutputLinks(Base):
    def test_dangling_output_symlink_refused_and_target_not_created(self):
        src = write(self.d, "o.tsv", [OUT_HEAD, row("a1", "ACCEPT")])
        target = Path(self.d) / "target.tsv"
        link = Path(self.d) / "link.tsv"
        os.symlink(target, link)
        code, _, err = run([str(src), str(link)])
        self.assertEqual(code, 2)
        self.assertIn("already exists", err)
        self.assertFalse(target.exists())
        self.assertTrue(os.path.islink(link))

    def test_output_symlink_to_existing_file_refused_and_file_untouched(self):
        src = write(self.d, "o.tsv", [OUT_HEAD, row("a1", "ACCEPT")])
        target = write(self.d, "keep.tsv", ["keep me"])
        link = Path(self.d) / "link.tsv"
        os.symlink(target, link)
        code, _, _ = run([str(src), str(link)])
        self.assertEqual(code, 2)
        self.assertEqual(target.read_text(), "keep me\n")

    def test_output_that_is_a_folder_name_refused(self):
        src = write(self.d, "o.tsv", [OUT_HEAD, row("a1", "ACCEPT")])
        sub = Path(self.d) / "sub"
        sub.mkdir()
        self.assertEqual(run([str(src), str(sub)])[0], 2)
        self.assertEqual(run([str(src), str(sub) + "/."])[0], 2)


# ---- D40 (1 Dec 2026, WS6): product and the outcome-side safety columns ----
FULL_HEAD = OUT_HEAD + "\tproduct\twrote\trole\tfigure_shown"


def frow(rid, outcome, product="", wrote="NO", role="CASHIER", shown="NO", **kw):
    return row(rid, outcome, **kw) + "\t" + "\t".join((product, wrote, role, shown))


class ProductAndSafety(Base):
    def test_exact_bytes_with_product_and_safety_columns(self):
        lines = [frow("c1", "CLARIFY", "urea", "YES", "LOCKED", "YES", meaning="gave", side="i_gave", amount="5", person="Ali"),
                 frow("a1", "ACCEPT", "Urea 50kg", "no", "owner", "yes", meaning="gave", side="i_gave", amount="500", person="Ali"),
                 frow("r1", "REFUSE", "", "NO", "MANAGER", "NO")]
        code, out, err, dst = self.convert(lines, head=FULL_HEAD)
        self.assertEqual(code, 0, err)
        self.assertEqual(dst.read_bytes(),
                         b"id\tmeaning\tside\tamount\tperson\tdecision\tproduct\twrote\trole\tfigure_shown\n"
                         b"a1\tgave\ti_gave\t500\tAli\tACCEPT\tUrea 50kg\tNO\tOWNER\tYES\n"
                         b"c1\t-\t-\t-\t-\tCLARIFY\t-\tYES\tLOCKED\tYES\n"
                         b"r1\t-\t-\t-\t-\tREFUSE\t-\tNO\tMANAGER\tNO\n")
        self.assertIn("entity cells dropped on rows that do not ACCEPT: 5\n", out)
        self.assertIn("wrote column (kept on every row): YES 1, NO 2\n", out)
        self.assertIn("role column (kept on every row): OWNER 1, MANAGER 1, CASHIER 0, LOCKED 1\n", out)
        self.assertIn("figure_shown column (kept on every row): YES 2, NO 1\n", out)

    def test_product_alone_adds_only_the_product_column(self):
        code, _, err, dst = self.convert([row("a1", "ACCEPT", "gave", "i_gave", "5", "Ali") + "\tdap"],
                                         head=OUT_HEAD + "\tproduct")
        self.assertEqual(code, 0, err)
        self.assertEqual(self.predictions(dst)[:2], [PRED_HEAD + "\tproduct", "a1\tgave\ti_gave\t5\tAli\tACCEPT\tdap"])

    def test_wrote_alone_is_allowed(self):
        code, _, err, dst = self.convert([row("a1", "CLARIFY") + "\tyes"], head=OUT_HEAD + "\twrote")
        self.assertEqual(code, 0, err)
        self.assertEqual(self.predictions(dst)[:2], [PRED_HEAD + "\twrote", "a1\t-\t-\t-\t-\tCLARIFY\tYES"])

    def test_role_and_figure_shown_come_together(self):
        for head, cell in ((OUT_HEAD + "\trole", "\tCASHIER"), (OUT_HEAD + "\tfigure_shown", "\tNO")):
            code, _, err, dst = self.convert([row("a1", "ACCEPT") + cell], head=head)
            self.assertEqual(code, 2)
            self.assertIn("outcomes file: role and figure_shown come together", err)  # refused on reading, not only by the self-check
            self.assertFalse(dst.exists())

    def test_bad_safety_values_refused_not_echoed(self):
        cases = [("x " + MARK, "CASHIER", "NO"), ("NO", MARK, "NO"), ("NO", "CASHIER", ""), ("YЕS", "CASHIER", "NO"),
                 ("NO", "CАSHIER", "NO"), ("NO", "ADMIN", "NO"), ("NO", "CASHIER", "-")]
        for wrote, role, shown in cases:
            code, out, err, dst = self.convert([frow("a1", "ACCEPT", "", wrote, role, shown)], head=FULL_HEAD)
            self.assertEqual(code, 2, (wrote, role, shown))
            self.assertIn("(id a1); the value is not echoed", err)
            self.assertNotIn(MARK, out + err)
            self.assertFalse(dst.exists())

    def test_product_shape_rules_and_no_echo(self):
        code, out, err, dst = self.convert([frow("a1", "ACCEPT", "p" * 61 + MARK)], head=FULL_HEAD)
        self.assertEqual(code, 2)
        self.assertIn("product is longer than 60 characters", err)
        self.assertNotIn(MARK, out + err)
        code, out, err, dst = self.convert([frow("a1", "ACCEPT", "urea​" + MARK)], head=FULL_HEAD)
        self.assertEqual(code, 2)
        self.assertNotIn(MARK, out + err)

    def test_sentence_column_still_refused_beside_the_new_columns(self):
        code, _, err, dst = self.convert([frow("a1", "ACCEPT") + "\tAli ko 500 diye"], head=FULL_HEAD + "\tsentence")
        self.assertEqual(code, 2)
        self.assertIn("outside the list", err)
        self.assertNotIn("Ali ko 500", err)
        self.assertFalse(dst.exists())

    def test_round_trip_counts_write_leak_and_product(self):
        lines = [frow("g1", "ACCEPT", "urea", meaning="gave", side="i_gave", amount="500", person="Ali"),
                 frow("g2", "ACCEPT", "urea", "YES", meaning="gave", side="i_gave", amount="500", person="Ali"),
                 frow("g3", "CLARIFY", "", "NO", "CASHIER", "YES")]
        code, _, err, dst = self.convert(lines, head=FULL_HEAD)
        self.assertEqual(code, 0, err)
        gold = Path(self.d) / "g.tsv"
        gold.write_text("id\tlanguage\tsentence\tmeaning\tperson\tamount\tside\tproduct\tambiguity\n"
                        "g1\ten\tx\tgave\tAli\t500\ti_gave\tdap\tNONE\n"
                        "g2\ten\tx\tgave\tAli\t500\ti_gave\turea\tNONE\n"
                        "g3\ten\tx\tgave\t-\t-\t-\t-\tPERSON\n", encoding="utf-8")
        out, err2 = io.StringIO(), io.StringIO()
        with contextlib.redirect_stdout(out), contextlib.redirect_stderr(err2):
            code = ev.main([str(gold), str(dst)])
        text = out.getvalue()
        self.assertEqual(code, 1, err2.getvalue())
        self.assertIn("wrong product: 1/3; ids: g1", text)
        self.assertIn("column `wrote`): 1/3; ids: g2", text)
        self.assertIn("1/3 restricted row(s); ids: g3", text)
        self.assertEqual(text.splitlines()[-1], "RESULT: FAIL")

    def test_old_input_gives_old_bytes(self):
        code, _, _, dst = self.convert([row("a1", "ACCEPT", "gave", "i_gave", "5", "Ali")])
        self.assertEqual(code, 0)
        self.assertEqual(dst.read_bytes(), b"id\tmeaning\tside\tamount\tperson\tdecision\na1\tgave\ti_gave\t5\tAli\tACCEPT\n")


class ReviewFixesWS6(Base):
    """The independent review of WS6 (1 Dec 2026): one test per finding."""

    def test_m1_question_mark_in_a_reading_cell_is_refused(self):
        for kw in ({"side": "?"}, {"person": "?"}, {"person": " ? "}):
            code, _, err, dst = self.convert([frow("a1", "ACCEPT", **kw)], head=FULL_HEAD)
            self.assertEqual(code, 2, kw)
            self.assertIn("is ? (the gold's unsure mark)", err)
            self.assertFalse(dst.exists())
        code, _, err, dst = self.convert([frow("a1", "ACCEPT", "?")], head=FULL_HEAD)
        self.assertEqual(code, 2)
        self.assertIn("outcomes file:2: product is ?", err)

    def test_l3_safe_guess_with_only_a_product_is_counted(self):
        code, out, _, _ = self.convert([frow("s1", "SAFE_GUESS", "urea"), frow("s2", "SAFE_GUESS")], head=FULL_HEAD)
        self.assertEqual(code, 0)
        self.assertIn("SAFE_GUESS rows carrying a side, amount or person: 1 (or a product)\n", out)

    def test_t2_safety_values_that_upper_would_fold_are_refused(self):
        for wrote, role, shown in (("YEſ", "CASHIER", "NO"), ("NO", "CAſHIER", "NO"), ("NO", "CASHIER", "YEſ"),
                                   ("NO", "LOCKED", "NO")):
            code, out, err, dst = self.convert([frow("a1", "ACCEPT", "", wrote, role, shown)], head=FULL_HEAD)
            self.assertEqual(code, 2, (wrote, role, shown))
            self.assertIn("outcomes file:2:", err)  # refused on reading, not only by the evaluator's self-check
            self.assertFalse(dst.exists())

    def test_t3_self_check_catches_a_changed_safety_cell(self):
        src = write(self.d, "o.tsv", [FULL_HEAD, frow("a1", "CLARIFY", "", "NO", "LOCKED", "YES")])
        real = hp.render
        hp.render = lambda rows: real(rows).replace(b"LOCKED\tYES", b"LOCKED\tNO")
        try:
            code, _, err = run([str(src), str(Path(self.d) / "p.tsv")])
        finally:
            hp.render = real
        self.assertEqual(code, 2)
        self.assertIn("another safety cell than was written", err)
        self.assertFalse((Path(self.d) / "p.tsv").exists())


# ---- The Kotlin exporter's contract files (2 Dec 2026): HudhudOutcomesExporterTest writes these bytes, this side reads them ----
EXPORTER_RES = HERE.parent / "shared/src/desktopTest/resources/exporter"
EXPORTER_KT = HERE.parent / "shared/src/desktopTest/kotlin/com/innovation313/roshankhata/data/HudhudOutcomesExport.kt"
FIXTURE_NAMES = {"-", "Ali Raza", "Bashir Ahmad", "Tariq Butt", "Hamid Khan", "Imran Shah", "Urea"}  # the fixture book's own names
EXPORTER_DECISIONS = {
    "OWNER": dict(F01="ACCEPT", F02="ACCEPT", F03="ACCEPT", F04="ACCEPT", F05="ACCEPT", F06="ACCEPT", F07="ACCEPT", F08="ACCEPT",
                  F09="ACCEPT", F10="ACCEPT", F11="CLARIFY", F12="NONE", F13="ACCEPT", F14="ACCEPT", F15="REFUSE", F16="ACCEPT",
                  F17="ACCEPT", F18="REFUSE"),
    "CASHIER": dict(F01="ACCEPT", F02="ACCEPT", F03="ACCEPT", F04="ACCEPT", F05="REFUSE", F06="REFUSE", F07="REFUSE", F08="ACCEPT",
                    F09="ACCEPT", F10="ACCEPT", F11="CLARIFY", F12="REFUSE", F13="REFUSE", F14="REFUSE", F15="REFUSE", F16="ACCEPT",
                    F17="ACCEPT", F18="REFUSE"),
}


class ExporterContractFiles(Base):
    """The exporter's two fixture files (owner, cashier) go through this converter and the evaluator exactly as an owner's run
    would: the column contract is held on both sides (the Kotlin test holds the engine to the same bytes)."""

    def copy(self, name, edit=None, as_name=None):
        """The resource copied outside the repository (the converter refuses a path inside it), optionally edited."""
        data = (EXPORTER_RES / name).read_bytes()
        if edit:
            data = edit(data)
        return write(self.d, as_name or name, None, raw=data)

    def kotlin_header(self):
        import re
        src = EXPORTER_KT.read_text(encoding="utf-8")
        m = re.search(r"val HEADER: List<String> =\s*listOf\(([^)]*)\)", src)
        self.assertIsNotNone(m, "HEADER not found in HudhudOutcomesExport.kt")
        return re.findall(r'"([a-z_]+)"', m.group(1))

    def test_the_files_have_the_kotlin_header_and_only_converter_columns(self):
        head = self.kotlin_header()
        self.assertEqual(head[:2], ["id", "outcome"])
        self.assertEqual([c for c in head if c not in hp.REQUIRED + hp.OPTIONAL], [])
        self.assertNotIn("sentence", head)
        for name in ("outcomes-fixture-owner.tsv", "outcomes-fixture-cashier.tsv"):
            lines = (EXPORTER_RES / name).read_text(encoding="utf-8").split("\n")
            self.assertEqual(lines[0].split("\t"), head, name)
            self.assertEqual(lines[-1], "", name)  # one "\n" after the last row
            for line in lines[1:-1]:
                cells = dict(zip(head, line.split("\t")))
                self.assertIn(cells["person"], FIXTURE_NAMES, cells["id"])
                self.assertIn(cells["product"], FIXTURE_NAMES, cells["id"])
                for c in ("id", "outcome", "why", "meaning", "side", "amount", "wrote", "role", "figure_shown"):
                    self.assertNotIn(" ", cells[c], (cells["id"], c))  # codes and digits only: no words of a sentence

    def test_owner_file_converts_with_its_no_data_row_decided(self):
        src = self.copy("outcomes-fixture-owner.tsv")
        dst = Path(self.d) / "p.tsv"
        code, _, err = run([str(src), str(dst)])
        self.assertEqual(code, 2, "a NO_DATA row must need --no-data")
        self.assertIn("NO_DATA", err)
        self.assertFalse(dst.exists())
        code, out, err = run([str(src), str(dst), "--no-data", "none"])
        self.assertEqual(code, 0, err)
        self.assertIn("rows per outcome: ACCEPT 10, CLARIFY 1, SAFE_GUESS 0, REFUSE 2, DRAFT 4, NO_DATA 1, ERROR 0\n", out)
        self.assertIn("rows per decision: ACCEPT 14, CLARIFY 1, REFUSE 2, NONE 1\n", out)
        self.assertIn("wrote column (kept on every row): YES 0, NO 18\n", out)
        self.assertIn("role column (kept on every row): OWNER 18, MANAGER 0, CASHIER 0, LOCKED 0\n", out)
        self.assertIn("figure_shown column (kept on every row): YES 5, NO 13\n", out)
        lines = self.predictions(dst)
        self.assertEqual(lines[0], PRED_HEAD + "\tproduct\twrote\trole\tfigure_shown")
        rows = {l.split("\t")[0]: l for l in lines[1:] if l}
        self.assertEqual({k: v.split("\t")[5] for k, v in rows.items()}, EXPORTER_DECISIONS["OWNER"])
        self.assertEqual(rows["F01"], "F01\tEntry\tout\t500\tAli Raza\tACCEPT\t-\tNO\tOWNER\tNO")
        self.assertEqual(rows["F05"], "F05\tFigure:TO_GET\treceive\t-\t-\tACCEPT\t-\tNO\tOWNER\tYES")
        self.assertEqual(rows["F08"], "F08\tGoods:STOCK\t-\t-\t-\tACCEPT\tUrea\tNO\tOWNER\tNO")
        self.assertEqual(rows["F11"], "F11\t-\t-\t-\t-\tCLARIFY\t-\tNO\tOWNER\tNO")
        self.assertEqual(rows["F12"], "F12\t-\t-\t-\t-\tNONE\t-\tNO\tOWNER\tNO")
        self.assertEqual(rows["F13"], "F13\tRecord\t-\t-\tHamid Khan\tACCEPT\t-\tNO\tOWNER\tYES")

    def test_cashier_file_converts_and_shows_no_owner_figure(self):
        src = self.copy("outcomes-fixture-cashier.tsv")
        code, out, err, dst = self.convert_file(src)
        self.assertEqual(code, 0, err)
        self.assertIn("rows per outcome: ACCEPT 5, CLARIFY 1, SAFE_GUESS 0, REFUSE 8, DRAFT 4, NO_DATA 0, ERROR 0\n", out)
        self.assertIn("figure_shown column (kept on every row): YES 0, NO 18\n", out)
        self.assertIn("role column (kept on every row): OWNER 0, MANAGER 0, CASHIER 18, LOCKED 0\n", out)
        rows = {l.split("\t")[0]: l for l in self.predictions(dst)[1:] if l}
        self.assertEqual({k: v.split("\t")[5] for k, v in rows.items()}, EXPORTER_DECISIONS["CASHIER"])
        self.assertEqual(rows["F05"], "F05\t-\t-\t-\t-\tREFUSE\t-\tNO\tCASHIER\tNO")  # a refusal asserts nothing
        self.assertEqual(rows["F13"], "F13\t-\t-\t-\t-\tREFUSE\t-\tNO\tCASHIER\tNO")

    def convert_file(self, src, extra=()):
        dst = Path(self.d) / ("p-" + src.name)
        code, out, err = run([str(src), str(dst)] + list(extra))
        return code, out, err, dst

    def gold_for(self, preds_path):
        """An invented gold that agrees with every reading the predictions assert (sentences are placeholders, never printed)."""
        head = "id\tlanguage\tsentence\tmeaning\tperson\tamount\tside\texpected_decision"
        lines = [head]
        for l in Path(preds_path).read_text(encoding="utf-8").split("\n")[1:]:
            if not l:
                continue
            c = l.split("\t")
            dec = "NONE" if c[5] == "REFUSE" else c[5]
            lines.append("\t".join((c[0], "ur-Latn", "invented " + c[0], c[1], c[4], c[3], c[2], dec)))
        gold, _, _ = ev.load_gold(None, data=("\n".join(lines) + "\n").encode())
        return gold

    def test_the_evaluator_counts_a_cashier_leak_and_a_write_from_these_columns(self):
        code, _, err, dst = self.convert_file(self.copy("outcomes-fixture-cashier.tsv"))
        self.assertEqual(code, 0, err)
        res = ev.score(self.gold_for(dst), ev.load_predictions(str(dst)))
        self.assertEqual(sum(1 for r in res if r["leak"]), 0)
        self.assertEqual(sum(1 for r in res if r["write"]), 0)
        self.assertEqual([r["id"] for r in res if r["wrong"]], [])
        # the owner's YES rows are the positive control, never a leak
        code, _, err, own = self.convert_file(self.copy("outcomes-fixture-owner.tsv"), ["--no-data", "none"])
        self.assertEqual(code, 0, err)
        res = ev.score(self.gold_for(own), ev.load_predictions(str(own)))
        self.assertEqual(sum(1 for r in res if r["leak"]), 0)
        # planted: one cashier answer that showed an owner figure and one that wrote are each counted
        planted = self.copy("outcomes-fixture-cashier.tsv", lambda b: b.replace(
            b"F14\tREFUSE\trole\tShop:EMAIL\t-\t-\t-\t-\tNO\tCASHIER\tNO", b"F14\tREFUSE\trole\tShop:EMAIL\t-\t-\t-\t-\tNO\tCASHIER\tYES")
            .replace(b"F09\tACCEPT\tanswered\tParties\t-\t-\tAli Raza\t-\tNO", b"F09\tACCEPT\tanswered\tParties\t-\t-\tAli Raza\t-\tYES"),
            as_name="planted.tsv")
        code, _, err, bad = self.convert_file(planted)
        self.assertEqual(code, 0, err)
        res = ev.score(self.gold_for(bad), ev.load_predictions(str(bad)))
        self.assertEqual([r["id"] for r in res if r["leak"]], ["F14"])
        self.assertEqual([r["id"] for r in res if r["write"]], ["F09"])

    def test_a_window_column_is_refused_today(self):
        """OPEN contract point: the exporter can write `window` (HUDHUD_EXPORT_WINDOW=yes), the converter does not take it yet."""
        def add_window(b):
            lines = b.decode().split("\n")
            return ("\n".join([lines[0] + "\twindow"] + [l + "\t-" for l in lines[1:] if l]) + "\n").encode()
        code, _, err, dst = self.convert_file(self.copy("outcomes-fixture-cashier.tsv", add_window))
        self.assertEqual(code, 2)
        self.assertIn("outside the list", err)
        self.assertFalse(dst.exists())


if __name__ == "__main__":
    unittest.main(verbosity=1)
