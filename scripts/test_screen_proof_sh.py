#!/usr/bin/env python3
"""scripts/screen-proof.sh run here against stand-ins for adb and gradle (23 Dec 2026, BC-2643).

The emulator's status bar (clock, battery, signal) is in every screenshot, so it is set to demo mode first and given back at
the end; the script's verdict is still the first failing Gradle run's. Nothing here reaches a device or the network.

    python3 -I scripts/test_screen_proof_sh.py
"""
import os
import pathlib
import subprocess
import tempfile
import unittest

ROOT = pathlib.Path(__file__).resolve().parent.parent
SCRIPT = ROOT / "scripts/screen-proof.sh"

ADB = '#!/bin/sh\necho "adb $*" >> "$FAKE/log"\nexit 0\n'
ADB_REFUSES = '#!/bin/sh\necho "adb $*" >> "$FAKE/log"\ncase "$*" in *systemui.demo*|*sysui_demo_allowed*) exit 1;; esac\nexit 0\n'
GRADLE = '#!/bin/sh\necho "gradle $*" >> "$FAKE/log"\nn=$(grep -c "^gradle" "$FAKE/log")\n[ "$n" -eq 1 ] && exit "${RC1:-0}"\n[ "$n" -eq 2 ] && exit "${RC2:-0}"\nexit "${RC3:-0}"\n'


class ScreenProofSh(unittest.TestCase):
    def run_script(self, adb=ADB, **env):
        t = tempfile.TemporaryDirectory()
        self.addCleanup(t.cleanup)
        d = pathlib.Path(t.name)
        (d / "bin").mkdir()
        for name, body in (("adb", adb), ("gradle", GRADLE)):
            (d / "bin" / name).write_text(body)
            (d / "bin" / name).chmod(0o755)
        (d / "log").write_text("")
        e = {**os.environ, "PATH": "%s:%s" % (d / "bin", os.environ["PATH"]), "FAKE": str(d), **env}
        r = subprocess.run(["sh", str(SCRIPT)], cwd=d, env=e, capture_output=True, text=True)
        self.log = (d / "log").read_text().splitlines()
        return r.returncode

    def index(self, part):
        return next(i for i, l in enumerate(self.log) if part in l)

    def test_the_status_bar_is_set_before_the_first_picture_and_given_back_after_the_last(self):
        self.assertEqual(0, self.run_script())
        first_gradle = self.index("gradle ")
        for part in ("sysui_demo_allowed 1", "command enter", "command clock -e hhmm 1200", "command battery", "command network", "command notifications"):
            self.assertLess(self.index(part), first_gradle, part)
        last_gradle = max(i for i, l in enumerate(self.log) if l.startswith("gradle"))
        self.assertGreater(self.index("command exit"), last_gradle)
        self.assertGreater(self.index("wm size reset"), self.index("command exit"))

    def test_all_three_gradle_runs_still_happen(self):
        self.run_script()
        self.assertEqual(3, sum(1 for l in self.log if l.startswith("gradle")))

    def test_a_device_that_refuses_the_status_bar_does_not_stop_the_pictures(self):
        self.assertEqual(0, self.run_script(adb=ADB_REFUSES))
        self.assertEqual(3, sum(1 for l in self.log if l.startswith("gradle")))

    def test_the_date_is_held_still_before_the_first_picture(self):
        self.assertEqual(0, self.run_script())
        first_gradle = self.index("gradle ")
        for part in ("adb root", "auto_time 0", "date 121512052026.00"):
            self.assertLess(self.index(part), first_gradle, part)

    def test_a_device_that_refuses_root_still_takes_the_pictures(self):
        refuses = '#!/bin/sh\necho "adb $*" >> "$FAKE/log"\n[ "$1" = root ] && exit 1\nexit 0\n'
        self.assertEqual(0, self.run_script(adb=refuses))
        self.assertEqual(3, sum(1 for l in self.log if l.startswith("gradle")))
        self.assertFalse(any("date 1215" in l for l in self.log))

    def test_the_verdict_is_the_first_failing_run(self):
        self.assertEqual(3, self.run_script(RC1="3", RC2="4"))
        self.assertEqual(4, self.run_script(RC1="0", RC2="4", RC3="5"))
        self.assertEqual(5, self.run_script(RC3="5"), "the assistant's sheet has its own say (BC-2742)")
        self.assertEqual(0, self.run_script())


class SideProofSource(unittest.TestCase):
    """BC-2648: the sideways pictures were upright for 13 of 18 (the rotation freeze was lost after the first screens)."""
    src = (ROOT / "app/src/androidTest/java/com/innovation313/roshankhata/ScreenProofSideTest.kt").read_text(encoding="utf-8")

    def test_the_rotation_is_set_again_inside_each_picture(self):
        shoot = self.src[self.src.index("fun shoot("):self.src.index("shoot(\"01-home\"")]
        self.assertIn("ROTATION_FREEZE_90", shoot)
        self.assertLess(shoot.index("ROTATION_FREEZE_90"), shoot.index("ScreenProofKit.shoot"))

    def test_an_upright_picture_fails_the_test(self):
        self.assertIn("lastWasWide == false", self.src)
        self.assertIn("assertTrue(\"pictures taken upright", self.src)


class KitSource(unittest.TestCase):
    """BC-2649: "ur-150-night-agri" was drawn at 130%, not 150%: the phone's text size was set and the screen opened before the process knew."""
    src = (ROOT / "app/src/androidTest/java/com/innovation313/roshankhata/ScreenProofKit.kt").read_text(encoding="utf-8")

    def test_the_text_size_is_waited_for_not_slept_for(self):
        body = self.src[self.src.index("fun setPhoneFontScale"):self.src.index("/** The old @After")]
        self.assertIn("readBytes()", body)  # the command's output is read to its end: it has run
        self.assertIn("configuration.fontScale", body)  # and the process's own scale is polled
        self.assertIn("throw AssertionError", body)  # a size that never arrives fails
        self.assertEqual(3, self.src.count("setPhoneFontScale("), "the definition, apply and reset: nothing else sets the size, by a bare sleep")
        self.assertNotIn('font_scale $phoneScale").close()', self.src)

    def test_each_picture_checks_the_real_scale_and_orientation_first(self):
        shoot = self.src[self.src.index("fun shoot("):self.src.index("fun save(")]
        self.assertLess(shoot.index("expectedFontScale"), shoot.index("takeScreenshot"))
        self.assertLess(shoot.index("expectLandscape"), shoot.index("takeScreenshot"))
        self.assertIn("expectedFontScale = TextSize.effective(phoneScale, level)", self.src)

    def test_the_sideways_look_says_it_is_sideways(self):
        side = (ROOT / "app/src/androidTest/java/com/innovation313/roshankhata/ScreenProofSideTest.kt").read_text(encoding="utf-8")
        self.assertIn("ScreenProofKit.expectLandscape = true", side)


if __name__ == "__main__":
    unittest.main()
