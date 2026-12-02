"""BC-575: a package a CI step needs for `python3 -I` scripts must be installed where isolated mode can see it.

`pip install numpy` on the Ubuntu runner goes to the user's site folder, which `python3 -I` ignores, so the trainer's test
said "numpy is not installed" (parity job of 3103a0b, 2 Dec 2026). The apt package lives in the system folder. This test
fails if the workflow goes back to a bare pip install for the self-test step.
"""
import pathlib
import unittest

ROOT = pathlib.Path(__file__).resolve().parent.parent


class CiIsolatedPythonPackages(unittest.TestCase):
    def test_the_cycle_self_test_step_installs_numpy_from_apt(self):
        text = (ROOT / ".github/workflows/strings.yml").read_text(encoding="utf-8")
        step = text[text.index("Hudhud training cycle self-test"):]
        step = step[: step.index("\n      #") if "\n      #" in step else len(step)]
        self.assertIn("python3-numpy", step)
        self.assertNotIn("pip install", step)


if __name__ == "__main__":
    unittest.main()
