#!/usr/bin/env python3
"""Self-test of scripts/check_bug_classes.py: the register must end with a newline (BC-1455, 19 Dec 2026: an appended row was
glued to the last row of a file with no final newline). Plants the fault in a temp copy and proves the check refuses it
with a clear message; the real register passes.

    python3 -I scripts/test_check_bug_classes.py
"""
import contextlib
import importlib.util
import io
import pathlib
import tempfile
import unittest

HERE = pathlib.Path(__file__).resolve().parent
ROOT = HERE.parent
spec = importlib.util.spec_from_file_location("chk_bug_classes", HERE / "check_bug_classes.py")
chk = importlib.util.module_from_spec(spec)
spec.loader.exec_module(chk)

HEADER = "\t".join(chk.COLUMNS)


def run_main_on(text):
    """(exit code, printed text) of check_bug_classes.main() on a register holding exactly `text`."""
    with tempfile.TemporaryDirectory() as tmp:
        path = pathlib.Path(tmp) / "bug-classes.tsv"
        path.write_bytes(text.encode("utf-8"))
        old = chk.REGISTER
        chk.REGISTER = path
        out = io.StringIO()
        try:
            with contextlib.redirect_stdout(out):
                code = chk.main()
        finally:
            chk.REGISTER = old
    return code, out.getvalue()


class RegisterNewlineTest(unittest.TestCase):

    def test_newline_problem_pure(self):
        self.assertIsNone(chk.newline_problem(""))
        self.assertIsNone(chk.newline_problem(HEADER + "\n"))
        self.assertIn("does not end with a newline", chk.newline_problem(HEADER))

    def test_no_final_newline_fails_with_clear_message(self):
        code, out = run_main_on(HEADER)
        self.assertEqual(code, 1)
        self.assertIn("does not end with a newline", out)
        self.assertIn("glued to the last row", out)

    def test_final_newline_passes_that_check(self):
        code, out = run_main_on(HEADER + "\n")
        self.assertEqual(code, 0, out)
        self.assertNotIn("newline", out)

    def test_an_open_fault_without_its_colon_is_refused(self):
        row = ["BC-001", "hudhud", "OPEN FAULT (22 Dec): x", "y", "NONE", "NONE", "-", "2026-12-22"]
        code, out = run_main_on(HEADER + "\n" + "\t".join(row) + "\n")
        self.assertEqual(code, 1)
        self.assertIn("with the colon", out)
        row[2] = "OPEN FAULT: (22 Dec) x"
        code, out = run_main_on(HEADER + "\n" + "\t".join(row) + "\n")
        self.assertEqual(code, 0, out)
        self.assertIn("1 titled OPEN FAULT: BC-001", out)

    def test_header_is_still_checked_after_the_newline(self):
        code, out = run_main_on("wrong\theader\n")
        self.assertEqual(code, 1)
        self.assertIn("the first line must be the header", out)

    def test_real_register_ends_with_a_newline(self):
        data = (ROOT / "docs/bug-classes.tsv").read_bytes()
        self.assertTrue(data.endswith(b"\n"))
        self.assertIsNone(chk.newline_problem(data.decode("utf-8")))


if __name__ == "__main__":
    unittest.main(verbosity=1)
