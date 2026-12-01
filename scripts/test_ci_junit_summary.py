#!/usr/bin/env python3
"""Tests of ci_junit_summary.py, the per-class JUnit table the build workflow prints (1 Dec 2026):
python3 -I scripts/test_ci_junit_summary.py     (temp dirs only; nothing is written inside the repo)"""
import contextlib
import importlib.util
import io
import os
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

SCRIPT = Path(__file__).resolve().parent / "ci_junit_summary.py"
if os.environ.get("CI_JUNIT_SCRIPT_UNDER_TEST"):  # lets a mutation proof point the same tests at a planted-bug copy
    SCRIPT = Path(os.environ["CI_JUNIT_SCRIPT_UNDER_TEST"])
spec = importlib.util.spec_from_file_location("cjs", SCRIPT)
cjs = importlib.util.module_from_spec(spec)
spec.loader.exec_module(cjs)


def case(cls, name, kind=None):
    inner = {"failure": '<failure message="x">boom</failure>', "error": "<error>boom</error>",
             "skipped": "<skipped/>", None: ""}[kind]
    return '<testcase classname="%s" name="%s">%s</testcase>' % (cls, name, inner)


def suite(*cases):
    return '<?xml version="1.0"?><testsuite tests="%d">%s</testsuite>' % (len(cases), "".join(cases))


class Base(unittest.TestCase):
    def setUp(self):
        self._tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self._tmp.cleanup)
        self._old = os.getcwd()
        os.chdir(self._tmp.name)  # the module column is the first component of the (relative) dir argument
        self.addCleanup(os.chdir, self._old)

    def write(self, rel_dir, fname, text):
        os.makedirs(rel_dir, exist_ok=True)
        Path(rel_dir, fname).write_text(text, encoding="utf-8")

    def run_main(self, args, env=None):
        out = io.StringIO()
        with contextlib.redirect_stdout(out):
            rc = cjs.main(args, env if env is not None else {})
        return rc, out.getvalue()


class Summary(Base):
    def test_a_counts_passed_failed_skipped_per_class(self):
        self.write("app/res", "a.xml", suite(
            case("p.FooTest", "ok1"), case("p.FooTest", "ok2"), case("p.FooTest", "bad", "failure"),
            case("p.FooTest", "err", "error"), case("p.FooTest", "skip", "skipped"),
            case("p.BarTest", "ok")))
        rc, text = self.run_main(["app/res"])
        self.assertEqual(rc, 0)
        self.assertIn("app FooTest(p) 5 2 1 2", text.splitlines())
        self.assertIn("app BarTest(p) 1 1 0 0", text.splitlines())
        self.assertIn("TOTAL tests=6 passed=3 skipped=1 failed=2", text.splitlines())
        self.assertNotIn("WARNING", text)
        self.assertNotIn("ok1", text)  # no per-test names for passes
        self.assertNotIn("bad", text.replace("failed", ""))

    def test_b_one_malformed_xml_is_reported_and_the_rest_still_counted(self):
        self.write("app/res", "a_good.xml", suite(case("p.FooTest", "t1"), case("p.FooTest", "t2")))
        self.write("app/res", "b_bad.xml", "<testsuite><testcase classname='p.X' name='n'")  # truncated
        self.write("app/res", "c_good.xml", suite(case("p.BarTest", "t3")))
        rc, text = self.run_main(["app/res"])
        self.assertEqual(rc, 0)
        self.assertIn("WARNING: could not parse b_bad.xml", text.splitlines())
        self.assertIn("app FooTest(p) 2 2 0 0", text.splitlines())
        self.assertIn("app BarTest(p) 1 1 0 0", text.splitlines())
        self.assertIn("TOTAL tests=3 passed=3 skipped=0 failed=0", text.splitlines())

    def test_c_same_short_name_in_two_packages_stays_two_rows(self):
        self.write("app/res", "a.xml", suite(case("a.pkg.SameTest", "t1"), case("b.pkg.SameTest", "t1"),
                                             case("b.pkg.SameTest", "t2")))
        _, text = self.run_main(["app/res"])
        self.assertIn("app SameTest(a.pkg) 1 1 0 0", text.splitlines())
        self.assertIn("app SameTest(b.pkg) 2 2 0 0", text.splitlines())
        self.assertEqual(len([l for l in text.splitlines() if " SameTest(" in l]), 2)

    def test_c2_same_class_in_two_modules_stays_two_rows(self):
        self.write("app/res", "a.xml", suite(case("p.T", "t1")))
        self.write("shared/res", "a.xml", suite(case("p.T", "t1")))
        _, text = self.run_main(["app/res", "shared/res"])
        self.assertIn("app T(p) 1 1 0 0", text.splitlines())
        self.assertIn("shared T(p) 1 1 0 0", text.splitlines())

    def test_d_zero_tests_prints_the_warning(self):
        self.write("app/res", "a.xml", suite())
        rc, text = self.run_main(["app/res"])
        self.assertEqual(rc, 0)
        self.assertIn("TOTAL tests=0 passed=0 skipped=0 failed=0", text.splitlines())
        self.assertTrue(any(l.startswith("WARNING: TOTAL tests is 0") for l in text.splitlines()))
        # an empty / missing directory is the same case
        _, text2 = self.run_main(["nope/res"])
        self.assertTrue(any(l.startswith("WARNING: TOTAL tests is 0") for l in text2.splitlines()))

    def test_d2_nonzero_total_has_no_zero_warning(self):
        self.write("app/res", "a.xml", suite(case("p.T", "t1")))
        _, text = self.run_main(["app/res"])
        self.assertNotIn("TOTAL tests is 0", text)

    def test_e_skipped_test_is_listed_by_name(self):
        self.write("desktop/res", "a.xml", suite(case("p.DateTest", "firstDayOfMonth", "skipped"),
                                                 case("p.DateTest", "normal")))
        _, text = self.run_main(["desktop/res"])
        lines = text.splitlines()
        self.assertIn("SKIPPED TESTS (1):", lines)
        self.assertIn("  desktop:p.DateTest.firstDayOfMonth", lines)
        self.assertNotIn("p.DateTest.normal", text)

    def test_g_markdown_goes_to_step_summary_file_when_set(self):
        self.write("app/res", "a.xml", suite(case("p.T", "t1")))
        out = str(Path(self._tmp.name) / "step.md")
        _, text = self.run_main(["app/res"], {"GITHUB_STEP_SUMMARY": out})
        md = Path(out).read_text(encoding="utf-8")
        self.assertTrue(md.startswith("## Per-class test summary\n```\n"))
        self.assertIn(text.rstrip("\n"), md)
        self.assertTrue(md.endswith("\n```\n"))


class NeverFails(Base):
    def run_cli(self, args, env_extra=None):
        env = dict(os.environ)
        env.pop("GITHUB_STEP_SUMMARY", None)
        env.update(env_extra or {})
        return subprocess.run([sys.executable, "-I", str(SCRIPT)] + args, cwd=self._tmp.name, env=env,
                              capture_output=True, text=True, timeout=60)

    def test_f_exit_code_is_zero_for_missing_dir_and_garbage_file(self):
        p = self.run_cli(["no/such/dir"])
        self.assertEqual(p.returncode, 0, p.stderr)
        self.assertIn("TOTAL tests is 0", p.stdout)
        self.write("app/res", "junk.xml", "\x00\xffnot xml at all")
        p = self.run_cli(["app/res"])
        self.assertEqual(p.returncode, 0, p.stderr)
        self.assertIn("WARNING: could not parse junk.xml", p.stdout)
        self.assertEqual(self.run_cli([]).returncode, 0)  # no arguments at all

    def test_f2_exit_code_is_zero_when_the_summary_file_cannot_be_written(self):
        self.write("app/res", "a.xml", suite(case("p.T", "t1")))
        p = self.run_cli(["app/res"], {"GITHUB_STEP_SUMMARY": str(Path(self._tmp.name) / "no" / "such" / "dir" / "s.md")})
        self.assertEqual(p.returncode, 0, p.stderr)
        self.assertIn("WARNING: summary step could not read", p.stdout)

    def test_f3_a_crash_inside_the_summary_is_swallowed_with_a_warning(self):
        def boom(_):
            raise RuntimeError("planted")
        real = cjs.summarize
        cjs.summarize = boom
        self.addCleanup(setattr, cjs, "summarize", real)
        rc, text = self.run_main(["app/res"])
        self.assertEqual(rc, 0)
        self.assertIn("WARNING: summary step could not read the test XML: RuntimeError", text)


if __name__ == "__main__":
    unittest.main()
