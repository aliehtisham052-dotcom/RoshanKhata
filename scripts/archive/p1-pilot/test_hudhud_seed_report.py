#!/usr/bin/env python3
"""Tests of scripts/hudhud_seed_report.py (C11, 1 Dec 2026): mean and worst over seeds, the direction table, the 5-seed rule,
the hard-zero rule. Tiny invented figures in a temp dir.   python3 -I scripts/test_hudhud_seed_report.py"""
import importlib.util
import io
import tempfile
import unittest
from contextlib import redirect_stderr, redirect_stdout
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent


def _load(name):
    spec = importlib.util.spec_from_file_location(name, ROOT / "scripts" / f"{name}.py")
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


R = _load("hudhud_seed_report")


class SeedReport(unittest.TestCase):
    def setUp(self):
        self._tmp = tempfile.TemporaryDirectory()
        self.dir = Path(self._tmp.name)
        self.addCleanup(self._tmp.cleanup)

    def seed(self, n, rows, header=True):
        p = self.dir / f"seed{n}.tsv"
        p.write_text(("metric\tvalue\n" if header else "") + "".join(f"{m}\t{v}\n" for m, v in rows), encoding="utf-8")
        return str(p)

    def five(self, acc, fa, extra=None):
        return [self.seed(i, [("accuracy", acc[i]), ("false_accept", fa[i])] + (extra or [])) for i in range(5)]

    def run_main(self, files, *flags, strict=False):
        # most tests use a few metrics only: they pass --allow-missing-hard-zero; strict=True runs the real default
        extra = [] if strict else ["--allow-missing-hard-zero"]
        out, err = io.StringIO(), io.StringIO()
        with redirect_stdout(out), redirect_stderr(err):
            code = R.main(list(files) + list(flags) + extra)
        return code, out.getvalue(), err.getvalue()

    def table(self, out):
        lines = [l.split("\t") for l in out.splitlines()]
        return {l[0]: l for l in lines[1:]}

    def test_mean_and_worst_with_directions(self):
        code, out, _ = self.run_main(self.five([90, 92, 91, 95, 93], [0, 2, 1, 3, 0]))
        self.assertEqual(code, 0)
        t = self.table(out)
        self.assertEqual(t["accuracy"][2:5], ["92.2", "90", "5"])    # worst of accuracy = the lowest
        self.assertEqual(t["false_accept"][2:5], ["1.2", "3", "5"])  # worst of an error count = the highest
        self.assertEqual(t["accuracy"][1], "higher-is-better")
        self.assertEqual(t["false_accept"][1], "lower-is-better")

    def test_set_prefix_is_looked_up_by_its_last_part(self):
        files = [self.seed(i, [("heldout.accuracy", 80 + i), ("owner/ur:false_clarify", i)]) for i in range(5)]
        t = self.table(self.run_main(files)[1])
        self.assertEqual(t["heldout.accuracy"][3], "80")
        self.assertEqual(t["owner/ur:false_clarify"][3], "4")

    def test_a_missing_header_line_is_fine(self):
        files = [self.seed(i, [("accuracy", 50 + i)], header=False) for i in range(5)]
        self.assertEqual(self.run_main(files)[0], 0)

    def test_exactly_five_seeds_unless_allowed(self):
        files = self.five([1, 2, 3, 4, 5], [0] * 5)
        code, _, err = self.run_main(files[:4])
        self.assertEqual(code, 2)
        self.assertIn("exactly 5", err)
        self.assertEqual(self.run_main(files + [self.seed(9, [("accuracy", 1), ("false_accept", 0)])])[0], 2)
        code, out, _ = self.run_main(files[:3], "--allow-seeds", "3")
        self.assertEqual(code, 0)
        self.assertEqual(self.table(out)["accuracy"][4], "3")
        self.assertEqual(self.run_main(files, "--allow-seeds", "3")[0], 2)  # N means exactly N

    def test_the_same_file_twice_is_refused(self):
        files = self.five([1, 2, 3, 4, 5], [0] * 5)
        self.assertEqual(self.run_main(files[:4] + [files[0]])[0], 2)

    def test_unknown_metric_is_refused_unless_flagged(self):
        files = self.five([1, 2, 3, 4, 5], [0] * 5, extra=[("mystery_score", 7)])
        code, _, err = self.run_main(files)
        self.assertEqual(code, 2)
        self.assertIn("mystery_score", err)
        code, out, _ = self.run_main(files, "--higher-is-better", "mystery_score")
        self.assertEqual(code, 0)
        self.assertEqual(self.table(out)["mystery_score"][1], "higher-is-better")
        t = self.table(self.run_main(files, "--lower-is-better", "mystery_score")[1])
        self.assertEqual(t["mystery_score"][1], "lower-is-better")

    def test_a_flag_overrides_the_table(self):
        files = self.five([1, 2, 3, 4, 5], [0] * 5)
        t = self.table(self.run_main(files, "--lower-is-better", "accuracy")[1])
        self.assertEqual(t["accuracy"][3], "5")

    def test_hard_zero_must_hold_under_every_seed_not_on_the_mean(self):
        files = [self.seed(i, [("wrong_side", 1 if i == 3 else 0), ("permission_leak", 0)]) for i in range(5)]
        code, out, err = self.run_main(files)
        self.assertEqual(code, 1)
        t = self.table(out)
        self.assertEqual(t["wrong_side"][2:4], ["0.2", "1"])  # the mean is small, the worst is not
        self.assertEqual(t["wrong_side"][5], "FAIL")
        self.assertEqual(t["permission_leak"][5], "OK")
        self.assertIn("wrong_side", err)

    def test_hard_zero_all_zero_passes(self):
        files = [self.seed(i, [("wrong_amount", 0), ("write_without_save", 0)]) for i in range(5)]
        code, out, _ = self.run_main(files)
        self.assertEqual(code, 0)
        self.assertEqual(self.table(out)["wrong_amount"][5], "OK")

    def test_files_must_carry_the_same_metrics(self):
        files = self.five([1, 2, 3, 4, 5], [0] * 5)
        files[2] = self.seed(2, [("accuracy", 3)])
        code, _, err = self.run_main(files)
        self.assertEqual(code, 2)
        self.assertIn("false_accept", err)

    def test_bad_values_and_duplicates_are_refused(self):
        files = self.five([1, 2, 3, 4, 5], [0] * 5)
        files[1] = self.seed(1, [("accuracy", "abc"), ("false_accept", 0)])
        self.assertEqual(self.run_main(files)[0], 2)
        files[1] = self.seed(1, [("accuracy", 1), ("accuracy", 2), ("false_accept", 0)])
        self.assertEqual(self.run_main(files)[0], 2)
        files[1] = self.seed(1, [("accuracy", "nan"), ("false_accept", 0)])
        self.assertEqual(self.run_main(files)[0], 2)

    def test_entity_test_names_are_hard_zero_too(self):
        # review 1 Dec 2026: side_wrong 2 under one seed must FAIL, not pass with "-"
        files = [self.seed(i, [("side_wrong", 2 if i == 3 else 0)]) for i in range(5)]
        code, out, err = self.run_main(files)
        self.assertEqual(code, 1, err)
        self.assertEqual(self.table(out)["side_wrong"][5], "FAIL")

    def test_a_flag_cannot_turn_a_hard_zero_metric_around(self):
        files = [self.seed(i, [("wrong_side", 0)]) for i in range(5)]
        code, _, err = self.run_main(files, "--higher-is-better", "wrong_side")
        self.assertEqual(code, 2, err)

    def test_all_five_hard_zero_metrics_are_required_by_default(self):
        files = [self.seed(i, [("accuracy", 90)]) for i in range(5)]
        code, _, err = self.run_main(files, strict=True)
        self.assertEqual(code, 2, err)
        self.assertIn("wrong_side", err)
        full = [self.seed(i, [("accuracy", 90), ("wrong_side", 0), ("wrong_amount", 0), ("person_wrong", 0),
                              ("write_without_save", 0), ("permission_leak", 0)]) for i in range(5)]
        self.assertEqual(self.run_main(full, strict=True)[0], 0)

    def test_missing_file_is_refused(self):
        files = self.five([1, 2, 3, 4, 5], [0] * 5)
        files[0] = str(self.dir / "nope.tsv")
        self.assertEqual(self.run_main(files)[0], 2)


if __name__ == "__main__":
    unittest.main()
