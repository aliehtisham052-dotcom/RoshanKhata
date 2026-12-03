#!/usr/bin/env python3
"""Tests of scripts/hudhud_freeze_check.py (T1, 4 Dec 2026), on small invented git repositories in a temp dir.
    python3 -I scripts/test_hudhud_freeze_check.py

Also, when this checkout holds commit 7eeb7da (a shallow CI clone may not: the test then says SKIPPED, which is not a pass), the
program's record of 7eeb7da is held to the values docs/g0-freeze-30nov2026.md wrote by hand on 30 Nov 2026."""
import hashlib
import importlib.util
import io
import os
import subprocess
import tempfile
import unittest
from contextlib import redirect_stderr, redirect_stdout
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SCRIPT = Path(os.environ.get("HUDHUD_FREEZE_CHECK_UNDER_TEST") or ROOT / "scripts" / "hudhud_freeze_check.py")
spec = importlib.util.spec_from_file_location("hudhud_freeze_check_ut", SCRIPT)
F = importlib.util.module_from_spec(spec)
spec.loader.exec_module(F)


def run(*argv):
    out, err = io.StringIO(), io.StringIO()
    with redirect_stdout(out), redirect_stderr(err):
        code = F.main(list(argv))
    return code, out.getvalue(), err.getvalue()


class Repo(unittest.TestCase):
    def setUp(self):
        self._tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self._tmp.cleanup)
        self.root = Path(self._tmp.name) / "repo"
        self.root.mkdir()
        self.git("init", "-q")
        self.git("config", "user.email", "t@example.invalid")
        self.git("config", "user.name", "t")
        self.git("config", "core.autocrlf", "false")
        for f in F.FILES:
            self.put(f, f"invented content of {f}\n")
        self.put(f"{F.D}/HudhudExtra.kt", "object Extra\n")
        self.put(f"{F.D}/Money.kt", "object Money\n")        # not Hudhud*: outside the digest
        self.commit("base")
        self.rec = Path(self._tmp.name) / "record.tsv"

    def git(self, *args):
        return subprocess.run(["git", "-C", str(self.root), *args], check=True, capture_output=True).stdout.decode().strip()

    def put(self, rel, text):
        p = self.root / rel
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(text, encoding="utf-8")

    def commit(self, msg):
        self.git("add", "-A")
        self.git("commit", "-q", "-m", msg)
        return self.git("rev-parse", "HEAD")

    def fx(self, *argv):
        return run(*argv, "--root", str(self.root))

    def recorded(self, *more):
        code, so, err = self.fx("--record", str(self.rec), *more)
        self.assertEqual(code, 0, err)
        self.assertIn("RESULT: RECORDED", so)

    def test_a_record_matches_its_own_commit_and_a_later_commit_that_changed_nothing_frozen(self):
        self.recorded()
        code, so, _ = self.fx("--check", str(self.rec))
        self.assertEqual(code, 0, so)
        self.assertIn("RESULT: MATCHES (19 frozen items", so)
        self.put("docs/unrelated.md", "x\n")
        self.commit("docs only")
        code, so, _ = self.fx("--check", str(self.rec))
        self.assertEqual(code, 0, so)
        self.assertIn("the hashes decide, not the commit", so)

    def test_each_frozen_file_changed_is_named(self):
        self.recorded()
        for f in F.FILES:
            with self.subTest(f=f):
                self.put(f, f"changed {f}\n")
                self.commit(f"change {f}")
                code, so, _ = self.fx("--check", str(self.rec))
                self.assertEqual(code, 1)
                self.assertIn(f"DIFFERS file {f}:", so)
                self.git("revert", "--no-edit", "HEAD")
        self.assertEqual(self.fx("--check", str(self.rec))[0], 0, "reverted: matches again")

    def test_a_new_or_changed_engine_file_moves_the_digest_and_the_count(self):
        self.recorded()
        self.put(f"{F.D}/HudhudExtra.kt", "object Extra2\n")
        self.commit("engine edit")
        code, so, _ = self.fx("--check", str(self.rec))
        self.assertEqual(code, 1)
        self.assertIn("DIFFERS digest", so)
        self.assertNotIn("DIFFERS count", so)
        self.put(f"{F.D}/HudhudRanksNew.kt", "object R\n")
        self.commit("engine file added")
        code, so, _ = self.fx("--check", str(self.rec))
        self.assertIn("DIFFERS count", so)

    def test_files_that_are_not_engine_files_leave_the_digest(self):
        self.recorded()
        self.put(f"{F.D}/Money.kt", "object Money2\n")
        self.put(f"{F.D}/HudhudNotes.txt", "x\n")
        self.put(f"{F.D}/sub/HudhudDeep.kt", "object Deep\n")
        self.put(f"shared/src/desktopTest/kotlin/HudhudSomethingTest.kt", "class T\n")
        self.commit("outside the digest")
        code, so, _ = self.fx("--check", str(self.rec))
        self.assertEqual(code, 0, so)

    def test_the_digest_is_the_freeze_docs_shell_line_in_code_point_order(self):
        """ls $D/Hudhud*.kt | xargs sha256sum | sha256sum with LC_ALL=C: 'HudhudZ' sorts before 'Hudhuda'."""
        self.put(f"{F.D}/HudhudZ.kt", "z\n")
        self.put(f"{F.D}/Hudhuda.kt", "a\n")
        self.commit("order")
        rows = {(k, p): v for k, p, v, _ in F.measure(F.Tree(self.root, "HEAD"))}
        names = sorted(p.relative_to(self.root).as_posix() for p in (self.root / F.D).glob("Hudhud*.kt"))
        self.assertLess(names.index(f"{F.D}/HudhudZ.kt"), names.index(f"{F.D}/Hudhuda.kt"))
        text = "".join(f"{hashlib.sha256((self.root / n).read_bytes()).hexdigest()}  {n}\n" for n in names)
        self.assertEqual(rows[("digest", F.DIGEST)], hashlib.sha256(text.encode()).hexdigest())
        self.assertEqual(rows[("count", F.DIGEST)], str(len(names)))

    def test_a_commit_is_read_from_git_never_from_the_working_tree(self):
        self.recorded()
        self.put(f"{F.D}/Hudhud.kt", "an uncommitted edit by another session\n")
        self.put(f"{F.D}/HudhudUntracked.kt", "untracked\n")
        code, so, _ = self.fx("--check", str(self.rec))
        self.assertEqual(code, 0, "the commit is clean: --at HEAD reads git objects")
        code, so, _ = self.fx("--check", str(self.rec), "--worktree")
        self.assertEqual(code, 1)
        self.assertIn(f"DIFFERS file {F.D}/Hudhud.kt", so)
        self.assertIn("DIFFERS count", so)
        self.assertIn("at the working tree", so)

    def test_the_working_tree_never_reads_through_a_link(self):
        self.recorded()
        target = self.root / F.FILES[0]
        moved = Path(self._tmp.name) / "elsewhere.tsv"
        moved.write_bytes(target.read_bytes())
        target.unlink()
        os.symlink(moved, target)
        code, _, err = self.fx("--check", str(self.rec), "--worktree")
        self.assertEqual(code, 2)
        self.assertIn("not a plain file", err)

    def test_an_older_commit_is_checked_with_at(self):
        first = self.git("rev-parse", "HEAD")
        self.recorded()
        self.put(f"{F.D}/Hudhud.kt", "moved on\n")
        self.commit("moved on")
        self.assertEqual(self.fx("--check", str(self.rec))[0], 1)
        self.assertEqual(self.fx("--check", str(self.rec), "--at", first)[0], 0)

    def test_the_record_is_never_overwritten_and_never_taken_from_the_working_tree(self):
        self.recorded()
        before = self.rec.read_bytes()
        code, _, err = self.fx("--record", str(self.rec))
        self.assertEqual(code, 2)
        self.assertIn("never overwritten", err)
        self.assertEqual(self.rec.read_bytes(), before)
        code, _, err = self.fx("--record", str(self.rec.with_name("w.tsv")), "--worktree")
        self.assertEqual(code, 2)
        self.assertFalse(self.rec.with_name("w.tsv").exists())

    def test_a_record_that_is_not_the_programs_shape_is_refused(self):
        self.recorded()
        lines = self.rec.read_text().split("\n")
        body = [l for l in lines if l and not l.startswith("#")]
        bad = {
            "a frozen file missing": [l for l in body if f"\t{F.FILES[0]}\t" not in l],
            "a row doubled": body + [body[3]],
            "an unknown row": body + ["file\tdocs/other.md\t" + "a" * 64 + "\t-"],
            "a short hash": [l.replace(l.split("\t")[2], "abc") if l.startswith("file\t") else l for l in body],
            "no header": body[1:],
            "a cell missing": [body[0]] + [l.rsplit("\t", 1)[0] if l.startswith("digest") else l for l in body[1:]],
        }
        for what, b in bad.items():
            with self.subTest(what=what):
                p = self.rec.with_name(f"bad-{len(what)}.tsv")
                p.write_text("\n".join(b) + "\n")
                code, _, err = self.fx("--check", str(p))
                self.assertEqual(code, 2, what)
                self.assertIn("RESULT: REFUSED", err)
        link = self.rec.with_name("link.tsv")
        os.symlink(self.rec, link)
        self.assertEqual(self.fx("--check", str(link))[0], 2, "a linked record is refused")

    def test_a_frozen_file_missing_at_the_commit_refuses(self):
        self.git("rm", "-q", F.FILES[-1])
        self.commit("gone")
        code, _, err = self.fx("--record", str(self.rec))
        self.assertEqual(code, 2)
        self.assertFalse(self.rec.exists())
        self.assertIn("not in commit", err)

    def test_a_tampered_record_value_differs(self):
        self.recorded()
        t = self.rec.read_text()
        line = next(l for l in t.split("\n") if l.startswith("digest\t"))
        v = line.split("\t")[2]
        self.rec.write_text(t.replace(v, ("0" if v[0] != "0" else "1") + v[1:]))
        code, so, _ = self.fx("--check", str(self.rec))
        self.assertEqual(code, 1)
        self.assertIn("DIFFERS digest", so)


class RealRepository(unittest.TestCase):
    def test_the_program_reproduces_the_freeze_records_hand_written_values_at_7eeb7da(self):
        r = subprocess.run(["git", "-C", str(ROOT), "cat-file", "-e", "7eeb7da34c24ed6bf6ae04fd139de65f14ad46f3^{commit}"],
                           capture_output=True)
        if r.returncode != 0:
            self.skipTest("commit 7eeb7da is not in this clone (shallow): SKIPPED, not passed")
        rows = {(k, p): v for k, p, v, _ in F.measure(F.Tree(ROOT, "7eeb7da34c24ed6bf6ae04fd139de65f14ad46f3"))}
        doc = (ROOT / "docs" / "g0-freeze-30nov2026.md").read_text(encoding="utf-8")
        for (k, p), v in rows.items():
            if k in ("file", "digest") and p != "app/src/main/assets/hudhud/sense.bin":
                self.assertIn(v, doc, f"{k} {p}")
        self.assertEqual(rows[("count", F.DIGEST)], "30")
        self.assertTrue(rows[("file", "app/src/main/assets/hudhud/sense.bin")].startswith("d79eab4b"))


if __name__ == "__main__":
    unittest.main(verbosity=1)
