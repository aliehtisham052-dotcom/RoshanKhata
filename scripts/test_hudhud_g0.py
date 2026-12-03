#!/usr/bin/env python3
"""Tests of scripts/hudhud_g0.py (T1, 4 Dec 2026): G0 counts as signed only with the annotated rollback tag at or behind HEAD,
and every failure to ask git is NOT signed. Small invented git repositories in a temp dir.   python3 -I scripts/test_hudhud_g0.py"""
import importlib.util
import io
import os
import subprocess
import tempfile
import unittest
from contextlib import redirect_stdout
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SCRIPT = Path(os.environ.get("HUDHUD_G0_UNDER_TEST") or ROOT / "scripts" / "hudhud_g0.py")
spec = importlib.util.spec_from_file_location("hudhud_g0_ut", SCRIPT)
G = importlib.util.module_from_spec(spec)
spec.loader.exec_module(G)


class Repo(unittest.TestCase):
    def setUp(self):
        self._tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self._tmp.cleanup)
        self.root = Path(self._tmp.name) / "r"
        self.root.mkdir()
        for a in (["init", "-q"], ["config", "user.email", "t@example.invalid"], ["config", "user.name", "t"]):
            self.git(*a)
        self.commit("one")

    def git(self, *a):
        return subprocess.run(["git", "-C", str(self.root), *a], check=True, capture_output=True).stdout.decode().strip()

    def commit(self, msg):
        (self.root / "f.txt").write_text(msg)
        self.git("add", "-A")
        self.git("commit", "-q", "-m", msg)
        return self.git("rev-parse", "HEAD")

    def test_no_tag_is_not_signed(self):
        why = G.g0_problem(self.root)
        self.assertIsNotNone(why)
        self.assertIn("not in this checkout", why)

    def test_an_annotated_tag_at_head_is_signed(self):
        self.git("tag", "-a", G.TAG, "-m", "G0 signed by the owner")
        self.assertIsNone(G.g0_problem(self.root))

    def test_a_later_commit_keeps_the_signature(self):
        self.git("tag", "-a", G.TAG, "-m", "signed")
        self.commit("two")
        self.assertIsNone(G.g0_problem(self.root))

    def test_a_lightweight_tag_is_not_a_signature(self):
        self.git("tag", G.TAG)
        why = G.g0_problem(self.root)
        self.assertIsNotNone(why)
        self.assertIn("annotated", why)

    def test_code_from_before_the_signature_cannot_claim_it(self):
        first = self.git("rev-parse", "HEAD")
        self.commit("two")
        self.git("tag", "-a", G.TAG, "-m", "signed")
        self.git("checkout", "-q", first)
        why = G.g0_problem(self.root)
        self.assertIsNotNone(why)
        self.assertIn("not at or after", why)

    def test_a_tag_on_another_branch_is_not_a_signature(self):
        base = self.git("rev-parse", "HEAD")
        self.git("checkout", "-q", "-b", "side")
        self.commit("side")
        self.git("tag", "-a", G.TAG, "-m", "signed on a side branch")
        self.git("checkout", "-q", base)
        self.commit("main line")
        self.assertIsNotNone(G.g0_problem(self.root))

    def test_another_tag_name_is_not_a_signature(self):
        self.git("tag", "-a", G.TAG + "-draft", "-m", "x")
        self.git("tag", "-a", "hudhud-g0", "-m", "x")
        self.assertIsNotNone(G.g0_problem(self.root))

    def test_a_folder_that_is_not_a_checkout_fails_closed(self):
        why = G.g0_problem(Path(self._tmp.name) / "nothing-here")
        self.assertIsNotNone(why)

    def test_no_git_at_all_fails_closed(self):
        real = os.environ.get("PATH", "")
        os.environ["PATH"] = str(Path(self._tmp.name) / "empty-bin")
        try:
            why = G.g0_problem(self.root)
        finally:
            os.environ["PATH"] = real
        self.assertIsNotNone(why)
        self.assertIn("fail closed", why)

    def test_any_other_git_answer_fails_closed(self):
        """merge-base --is-ancestor answers 0 (yes) or 1 (no); anything else (128: a broken object store) is NOT signed."""
        self.git("tag", "-a", G.TAG, "-m", "signed")
        real = G._git

        def broken(root, *args):
            r = real(root, *args)
            if args[0] == "merge-base":
                return subprocess.CompletedProcess(r.args, 128, b"", b"")
            return r
        G._git = broken
        try:
            why = G.g0_problem(self.root)
        finally:
            G._git = real
        self.assertIsNotNone(why)
        self.assertIn("fail closed", why)

    def test_main_exit_codes(self):
        real = G.ROOT
        try:
            G.ROOT = self.root
            with redirect_stdout(io.StringIO()) as out:
                self.assertEqual(G.main([]), 2)
            self.assertIn("G0 NOT SIGNED", out.getvalue())
            self.git("tag", "-a", G.TAG, "-m", "signed")
            with redirect_stdout(io.StringIO()) as out:
                self.assertEqual(G.main([]), 0)
            self.assertEqual(out.getvalue().strip(), "G0 SIGNED")
        finally:
            G.ROOT = real


class RealRepository(unittest.TestCase):
    def test_this_checkout_is_unsigned_while_the_tag_is_absent(self):
        r = subprocess.run(["git", "-C", str(ROOT), "cat-file", "-t", f"refs/tags/{G.TAG}"], capture_output=True)
        if r.returncode == 0:
            self.skipTest("the G0 tag exists in this checkout: the signed case is tested on the temporary repositories")
        self.assertIsNotNone(G.g0_problem(ROOT), "no tag, so G0 must read as NOT signed")


if __name__ == "__main__":
    unittest.main(verbosity=1)
