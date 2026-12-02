"""BC-635: every desktopTest Hudhud*/Voice* file is either run by the shared harness or excluded with a reason.

A harness run that left out two desktopTest files was read as green, and CI's :shared:desktopTest then failed (d7b632f,
3 Dec 2026). scripts/shared_harness/run.sh refuses an unlisted file; this test holds the committed lists to the tree.
"""
import pathlib
import subprocess
import unittest

ROOT = pathlib.Path(__file__).resolve().parent.parent
H = ROOT / "scripts/shared_harness"
DESK = "shared/src/desktopTest/kotlin/com/innovation313/roshankhata/data/"


def listed():
    run = {l.strip() for l in (H / "desktop_tests.txt").read_text().splitlines() if l.strip() and not l.startswith("#")}
    out = {l.split("\t")[0] for l in (H / "desktop_tests_excluded.txt").read_text().splitlines()
           if l.strip() and not l.startswith("#")}
    return run, out


class SharedHarnessLists(unittest.TestCase):
    def test_every_desktop_hudhud_file_is_run_or_excluded(self):
        files = subprocess.run(["git", "ls-files", DESK], cwd=ROOT, capture_output=True, text=True).stdout.split()
        run, out = listed()
        for f in files:
            name = f.rsplit("/", 1)[1]
            if name.startswith(("Hudhud", "Voice")) and name.endswith(".kt"):
                self.assertTrue(f in run or name in out, f"{f} is neither run by the harness nor excluded")

    def test_no_file_is_both_run_and_excluded(self):
        run, out = listed()
        self.assertFalse({r.rsplit("/", 1)[1] for r in run} & out)

    def test_every_run_file_exists(self):
        run, _ = listed()
        for r in run:
            self.assertTrue((ROOT / r).is_file(), r)


if __name__ == "__main__":
    unittest.main()
