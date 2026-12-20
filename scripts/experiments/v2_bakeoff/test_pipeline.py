"""End-to-end test of the whole pack with INVENTED data and the FAKE model: run_all (dry run) -> exam checks -> baseline convert -> qwen with the
fake backend (in its own process) -> scorer -> gate printout. Proves the plumbing, never a model's quality."""
import json
import os
import sys
import unittest
from pathlib import Path

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import run_all as R
import testkit as T
import v2b_common as C


class Pipeline(unittest.TestCase):
    def setup_files(self, d):
        exam = d / "exam.tsv"
        T.write_exam(exam)
        cfg = C.load_config()
        cfg["paths"]["out_dir"] = str(d / "out")
        cfg["baseline"]["dump_file"] = str(d / "dump.tsv")
        cfgf = d / "cfg.json"
        cfgf.write_text(json.dumps(cfg), encoding="utf-8")
        rows = ["id\tshown\tlabel\tkind\tside\tamount\tparty_ids\tms"]
        for c in T.invented_exam():                                   # a fake engine that reads every case right except one wrong side
            if c["id"] == "A1":
                rows.append("A1\tEntry\tentry_gave\tEntry\tOUT\t7300\t1\t2.0")
            elif c["expected_action"] == "ANSWER":
                rows.append(f"{c['id']}\tEntry\t{c['expected_meaning']}\tEntry\t\t\t\t2.0")
            elif c["expected_action"] == "CLARIFY":
                rows.append(f"{c['id']}\tUnsure:SIDE\t\tDidYouMean\t\t\t\t2.0")
            else:
                rows.append(f"{c['id']}\tUnknown\t\tUnknown\t\t\t\t2.0")
        (d / "dump.tsv").write_text("\n".join(rows) + "\n", encoding="utf-8")
        return exam, cfgf

    def test_dry_run_prints_table_and_gate_and_leaks_no_sentence(self):
        with T.tmpdir() as d:
            d = Path(d)
            exam, cfgf = self.setup_files(d)
            rc = R.main(["--exam", str(exam), "--config", str(cfgf), "--dry-run", "--force"])
            self.assertEqual(rc, 0)
            report = (d / "out" / "report.txt").read_text(encoding="utf-8")
            self.assertIn("baseline", report)
            self.assertIn("qwen", report)
            self.assertIn("DRY RUN", report)
            self.assertIn("VERDICT: NO-GO", report)                    # the fake engine has one wrong money side: any wrong direction is NO-GO
            self.assertIn("Not run or failed: encoder", report)
            results = json.loads((d / "out" / "results.json").read_text(encoding="utf-8"))
            self.assertEqual(results["gate_set"]["baseline"]["wrong_direction"], 1)
            self.assertEqual(results["gate_set"]["baseline"]["wrong_direction_ids"], ["A1"])
            self.assertEqual(results["dev_set"]["baseline"]["n"], 2)    # DEV cases are scored apart from the gate set
            self.assertEqual(results["gate_set"]["baseline"]["n"], 10)
            everything = report + json.dumps(results)
            for c in T.invented_exam():
                self.assertNotIn(c["text"], everything)
            self.assertTrue((d / "out" / "pred_qwen.tsv.meta.json").exists())
            self.assertIn("FAKE", C.read_meta(d / "out" / "pred_qwen.tsv")["model_file"])
            # contender 2b (20 Dec 2026): the second Qwen goes through the very same pipeline, with its own prediction file
            self.assertIn("qwen35", report)
            self.assertIn("FAKE", C.read_meta(d / "out" / "pred_qwen35.tsv")["model_file"])
            self.assertIn("qwen35", results["gate_set"])

    def test_wrong_exam_hash_voids_the_run(self):
        with T.tmpdir() as d:
            d = Path(d)
            exam, cfgf = self.setup_files(d)
            cfg = json.loads(cfgf.read_text(encoding="utf-8"))
            cfg["paths"]["exam_sha256"] = ["0" * 64]
            cfgf.write_text(json.dumps(cfg), encoding="utf-8")
            self.assertEqual(R.main(["--exam", str(exam), "--config", str(cfgf), "--dry-run", "--force"]), 3)

    def test_an_exam_sentence_found_in_the_bank_stops_the_run(self):
        bank_line = next(l.split("\t")[1] for l in C.BANK.read_text(encoding="utf-8").splitlines()[900:] if "{" not in l and len(l) > 25)
        with T.tmpdir() as d:
            d = Path(d)
            exam, cfgf = self.setup_files(d)
            cases = T.invented_exam()
            cases[2]["text"] = bank_line
            T.write_exam(exam, cases)
            self.assertEqual(R.main(["--exam", str(exam), "--config", str(cfgf), "--dry-run"]), 3)

    def test_missing_baseline_dump_gives_instructions_not_a_crash(self):
        with T.tmpdir() as d:
            d = Path(d)
            exam, cfgf = self.setup_files(d)
            (d / "dump.tsv").unlink()
            from unittest import mock
            with mock.patch.object(R.shutil, "which", return_value=None), mock.patch.object(R, "find_bash", return_value=None):
                rc = R.main(["--exam", str(exam), "--config", str(cfgf), "--dry-run", "--force", "--only", "baseline,qwen"])
            self.assertEqual(rc, 0)
            self.assertTrue((d / "out" / "baseline_book.tsv").exists())

    def test_windows_uses_the_python_launcher_not_git_bash(self):
        """BC-1454: on Windows run_all starts scripts/shared_harness/run_win.py (the real run is checked only on the owner's laptop)."""
        import types
        from unittest import mock
        with T.tmpdir() as d:
            d = Path(d)
            exam, cfgf = self.setup_files(d)
            (d / "dump.tsv").unlink()
            seen = []

            def fake_run(args, *a, **k):
                seen.append(list(args))
                return types.SimpleNamespace(returncode=0)

            fake_os = types.SimpleNamespace(name="nt", environ=R.os.environ, path=R.os.path)
            with mock.patch.object(R, "os", fake_os), mock.patch.object(R.subprocess, "run", fake_run), \
                    mock.patch.object(R, "find_bash", side_effect=AssertionError("Git Bash must not be needed on Windows")):
                R.main(["--exam", str(exam), "--config", str(cfgf), "--dry-run", "--force", "--only", "baseline"])
            launcher = [a for a in seen if any(str(x).endswith("run_win.py") for x in a)]
            self.assertEqual(len(launcher), 1, seen)
            self.assertEqual(launcher[0][launcher[0].index("baseline")], "baseline")
            self.assertTrue(str(launcher[0][-1]).endswith("dump.tsv"))


if __name__ == "__main__":
    unittest.main()
