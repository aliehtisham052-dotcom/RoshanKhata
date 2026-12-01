#!/usr/bin/env python3
"""Tests of scripts/hudhud_version_parts.py (C11, 1 Dec 2026), on a tiny invented tree in a temp dir.   python3 -I scripts/test_hudhud_version_parts.py

Also holds the real repository to its own list: docs/hudhud-version-parts.tsv must pass --check."""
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


V = _load("hudhud_version_parts")
MAIN = "shared/src/jvmSharedMain/kotlin/x/"


class Tree(unittest.TestCase):
    def setUp(self):
        self._tmp = tempfile.TemporaryDirectory()
        self.root = Path(self._tmp.name)
        self.addCleanup(self._tmp.cleanup)
        self.put("app/sense.bin", b"\x00\x01model")
        self.put(MAIN + "HudhudSense.kt", "object S\n")
        self.put(MAIN + "HudhudGuard.kt", "object G\n")
        self.put(MAIN + "HudhudParse.kt", "object P\n")
        self.put(MAIN + "VoiceThing.kt", "object T\n")
        self.put("shared/src/jvmSharedTest/kotlin/x/HudhudParseTest.kt", "test\n")  # a test file is not a part
        self.rows = [("model", "app/sense.bin"), ("model", MAIN + "HudhudSense.kt"), ("guards", MAIN + "HudhudGuard.kt"),
                     ("parser", MAIN + "HudhudParse.kt"), ("unversioned", MAIN + "VoiceThing.kt")]
        self.write_list(self.rows)

    def put(self, rel, content):
        p = self.root / rel
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_bytes(content if isinstance(content, bytes) else content.encode())

    def write_list(self, rows):
        text = "# comment\n\npart_group\tpath\n" + "".join(f"{g}\t{p}\n" for g, p in rows)
        (self.root / "docs").mkdir(exist_ok=True)
        (self.root / "docs/hudhud-version-parts.tsv").write_text(text, encoding="utf-8")

    def run_main(self, *args):
        out, err = io.StringIO(), io.StringIO()
        with redirect_stdout(out), redirect_stderr(err):
            code = V.main(["--root", str(self.root), *args])
        return code, out.getvalue(), err.getvalue()


class VersionParts(Tree):
    def test_check_passes_on_a_complete_list(self):
        code, out, _ = self.run_main("--check")
        self.assertEqual(code, 0, out)
        self.assertIn("OK", out)

    def test_print_has_group_sha_count(self):
        code, out, _ = self.run_main()
        self.assertEqual(code, 0)
        lines = {l.split("\t")[0]: l.split("\t") for l in out.splitlines()}
        self.assertEqual(set(lines), {"model", "guards", "parser", "unversioned"})
        self.assertEqual(lines["model"][2], "2")
        self.assertEqual(len(lines["model"][1]), 64)

    def test_editing_one_part_moves_only_its_hash(self):
        before = dict((l.split("\t")[0], l.split("\t")[1]) for l in self.run_main()[1].splitlines())
        self.put(MAIN + "HudhudGuard.kt", "object G { /* changed */ }\n")
        after = dict((l.split("\t")[0], l.split("\t")[1]) for l in self.run_main()[1].splitlines())
        self.assertNotEqual(before["guards"], after["guards"])
        for g in ("model", "parser", "unversioned"):
            self.assertEqual(before[g], after[g], g)

    def test_hash_does_not_depend_on_list_order(self):
        a = self.run_main()[1]
        self.write_list(list(reversed(self.rows)))
        self.assertEqual(a, self.run_main()[1])

    def test_a_rename_moves_the_hash(self):
        a = V.group_hash(self.root, [MAIN + "HudhudGuard.kt"])
        self.put(MAIN + "HudhudGuard2.kt", "object G\n")  # same content, other path
        b = V.group_hash(self.root, [MAIN + "HudhudGuard2.kt"])
        self.assertNotEqual(a, b)

    def test_check_fails_on_a_missing_path(self):
        self.write_list(self.rows + [("parser", MAIN + "HudhudGone.kt")])
        code, out, _ = self.run_main("--check")
        self.assertEqual(code, 1)
        self.assertIn("HudhudGone.kt (parser) does not exist", out)

    def test_check_fails_on_a_new_hudhud_file_in_no_group(self):
        self.put(MAIN + "HudhudNewGuard.kt", "object N\n")
        code, out, _ = self.run_main("--check")
        self.assertEqual(code, 1)
        self.assertIn("HudhudNewGuard.kt is in no group", out)

    def test_an_answer_or_strictwords_file_in_no_group_fails(self):
        for name in ("AnswerGate.kt", "StrictWords.kt"):
            self.put(MAIN + name, "object A\n")
            self.assertIn(name + " is in no group", self.run_main("--check")[1])

    def test_check_fails_on_a_new_voice_file_in_no_group(self):
        self.put(MAIN + "VoiceNew.kt", "object V\n")
        self.assertEqual(self.run_main("--check")[0], 1)

    def test_other_files_and_test_sets_are_not_scanned(self):
        self.put(MAIN + "Stock.kt", "object K\n")
        self.put("shared/src/jvmSharedTest/kotlin/x/HudhudOtherTest.kt", "t\n")
        self.assertEqual(self.run_main("--check")[0], 0)

    def test_check_fails_on_a_duplicate_and_an_unknown_group_and_an_empty_part(self):
        # the same file in two DIFFERENT groups is allowed (a change then moves both ids); twice in one group is not
        self.write_list(self.rows + [("guards", MAIN + "HudhudParse.kt")])
        self.assertEqual(self.run_main("--check")[0], 0)
        self.write_list(self.rows + [("parser", MAIN + "HudhudParse.kt")])
        self.assertIn("listed twice", self.run_main("--check")[1])
        self.write_list([("other", p) if g == "guards" else (g, p) for g, p in self.rows])
        out = self.run_main("--check")[1]
        self.assertIn("unknown group 'other'", out)
        self.assertIn("group guards has no file", out)

    def test_print_refuses_when_the_list_is_broken(self):
        self.put(MAIN + "HudhudNewGuard.kt", "object N\n")
        code, out, err = self.run_main()
        self.assertEqual(code, 1)
        self.assertEqual(out, "")
        self.assertIn("in no group", err)

    def test_malformed_list_is_refused(self):
        (self.root / "docs/hudhud-version-parts.tsv").write_text("model\tapp/sense.bin\n", encoding="utf-8")
        code, _, err = self.run_main("--check")
        self.assertEqual(code, 2)
        self.assertIn("header", err)
        (self.root / "docs/hudhud-version-parts.tsv").write_text("part_group\tpath\nmodel\n", encoding="utf-8")
        self.assertEqual(self.run_main("--check")[0], 2)


class RealRepository(unittest.TestCase):
    def test_the_real_list_passes_its_own_check(self):
        rows = V.read_list(ROOT / V.LIST)
        self.assertEqual(V.problems(ROOT, rows), [])
        for g in V.VERSIONED:
            self.assertTrue(any(gg == g for gg, _ in rows), g)


class CycleManifestRows(unittest.TestCase):
    """scripts/hudhud_cycle.sh writes one version-<group> row per group into cycle-manifest.tsv (columns: item, path, sha256)."""

    def test_the_shell_snippet_gives_item_files_sha256_rows(self):
        import re
        import subprocess
        src = (ROOT / "scripts" / "hudhud_cycle.sh").read_text(encoding="utf-8")
        m = re.search(r"^\s*(python3 -I scripts/hudhud_version_parts\.py \| while .*done)\s*$", src, re.M)
        self.assertIsNotNone(m, "version rows are missing from hudhud_cycle.sh")
        r = subprocess.run(["bash", "-c", m.group(1)], cwd=ROOT, capture_output=True, text=True)
        self.assertEqual(r.returncode, 0, r.stderr)
        rows = [line.split("\t") for line in r.stdout.splitlines()]
        self.assertEqual([x[0] for x in rows], ["version-model", "version-guards", "version-parser", "version-unversioned"])
        for item, files, sha in rows:
            self.assertRegex(files, r"^[0-9]+ files$", item)
            self.assertRegex(sha, r"^[0-9a-f]{64}$", item)


if __name__ == "__main__":
    unittest.main()
