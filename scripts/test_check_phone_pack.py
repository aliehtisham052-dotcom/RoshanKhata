#!/usr/bin/env python3
"""Self-test of scripts/check_phone_pack.py (2 Dec 2026). Each test plants one way the phone test pack could reach the Play
bundle in a temp COPY of the files the check reads and shows the check catches it; the real tree passes.

    python3 -I scripts/test_check_phone_pack.py
"""
import importlib.util
import pathlib
import shutil
import tempfile
import unittest
import zipfile

HERE = pathlib.Path(__file__).resolve().parent
ROOT = HERE.parent
spec = importlib.util.spec_from_file_location("chk_phone_pack", HERE / "check_phone_pack.py")
chk = importlib.util.module_from_spec(spec)
spec.loader.exec_module(chk)

COPIED = [chk.GRADLE, chk.ABOUT, chk.MAIN_MANIFEST, chk.AAB_YML, chk.BUILD_YML, chk.PACK_MANIFEST,
          "app/src/devtools/java/com/innovation313/roshankhata/devtools/PhoneBudgetActivity.kt",
          "app/src/devtools/java/com/innovation313/roshankhata/devtools/PhonePackParts.kt"]


class PhonePackCheckTest(unittest.TestCase):

    def setUp(self):
        self.tmp = pathlib.Path(tempfile.mkdtemp())
        for rel in COPIED:
            (self.tmp / rel).parent.mkdir(parents=True, exist_ok=True)
            shutil.copy(ROOT / rel, self.tmp / rel)

    def tearDown(self):
        shutil.rmtree(self.tmp)

    def edit(self, rel, old, new):
        p = self.tmp / rel
        text = p.read_text(encoding="utf-8")
        self.assertIn(old, text, "the plant's anchor is gone from %s" % rel)
        p.write_text(text.replace(old, new, 1), encoding="utf-8")

    def faults(self):
        return chk.source_faults(self.tmp)

    def test_real_tree_and_copy_are_clean(self):
        self.assertEqual([], chk.source_faults(ROOT))
        self.assertEqual([], self.faults())

    def test_release_in_the_loop(self):
        self.edit(chk.GRADLE, 'listOf("dev", "debug")', 'listOf("dev", "debug", "release")')
        self.assertTrue(any("exactly dev and debug" in f for f in self.faults()))

    def test_main_in_the_loop(self):
        self.edit(chk.GRADLE, 'listOf("dev", "debug")', 'listOf("main")')
        self.assertTrue(any("exactly dev and debug" in f for f in self.faults()))

    def test_folder_added_to_main_elsewhere(self):
        self.edit(chk.GRADLE, "    buildFeatures {",
                  '    sourceSets.getByName("main").java.srcDir("src/devtools/java")\n\n    buildFeatures {')
        self.assertTrue(any("outside the dev/debug loop" in f or "main or release" in f for f in self.faults()))

    def test_release_turns_dev_tools_on(self):
        self.edit(chk.GRADLE, "            isMinifyEnabled = true",
                  '            isMinifyEnabled = true\n            buildConfigField("boolean", "DEV_TOOLS", "true")')
        self.assertTrue(any("release build type turns DEV_TOOLS on" in f for f in self.faults()))

    def test_main_manifest_declares_the_screen(self):
        self.edit(chk.MAIN_MANIFEST, "</application>",
                  '    <activity android:name="com.innovation313.roshankhata.devtools.PhoneBudgetActivity" />\n    </application>')
        self.assertTrue(any("declares the pack's screen" in f for f in self.faults()))

    def test_main_code_imports_the_pack(self):
        p = self.tmp / "app/src/main/java/com/innovation313/roshankhata/Planted.kt"
        p.write_text("package com.innovation313.roshankhata\n\nimport com.innovation313.roshankhata.devtools.CurrentEngine\n",
                     encoding="utf-8")
        f = self.faults()
        self.assertTrue(any("imports the pack's package" in x for x in f), f)

    def test_shared_code_names_a_pack_class(self):
        p = self.tmp / "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/Planted.kt"
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text("package com.innovation313.roshankhata.data\n\nval x = PhoneProbe::class\n", encoding="utf-8")
        self.assertTrue(any("refers to PhoneProbe" in x for x in self.faults()))

    def test_about_opens_the_screen_by_class(self):
        self.edit(chk.ABOUT, "startActivity(Intent().setClassName(this, PHONE_PACK))",
                  "startActivity(Intent(this, com.innovation313.roshankhata.devtools.PhoneBudgetActivity::class.java))")
        self.assertTrue(any(chk.ABOUT in f for f in self.faults()))

    def test_about_door_without_dev_tools(self):
        self.edit(chk.ABOUT, "if (!BuildConfig.DEV_TOOLS) null else", "if (false) null else")
        self.assertTrue(any("behind `if (!BuildConfig.DEV_TOOLS) null`" in f for f in self.faults()))

    def test_pack_file_outside_its_folder(self):
        p = self.tmp / "app/src/main/java/com/innovation313/roshankhata/PhoneProbe.kt"
        p.write_text("package com.innovation313.roshankhata\n", encoding="utf-8")
        self.assertTrue(any("a pack file outside" in f for f in self.faults()))

    def test_pack_manifest_asks_a_permission_or_exports(self):
        self.edit(chk.PACK_MANIFEST, "    <application>",
                  '    <uses-permission android:name="android.permission.INTERNET" />\n    <application>')
        self.assertTrue(any("asks for a permission" in f for f in self.faults()))
        self.edit(chk.PACK_MANIFEST, 'android:exported="false"', 'android:exported="true"')
        self.assertTrue(any("must not be exported" in f for f in self.faults()))

    def test_bundle_step_removed(self):
        self.edit(chk.AAB_YML, '--expect absent', '--expect present')
        self.assertTrue(any("inside the Play bundle" in f for f in self.faults()))
        self.edit(chk.BUILD_YML, '--expect present', '--expect absent')
        self.assertTrue(any("dev APK carries the pack" in f for f in self.faults()))

    # The bundle mode, on made-up archives.
    def archive(self, entries):
        p = self.tmp / "x.aab"
        with zipfile.ZipFile(p, "w") as z:
            for name, data in entries.items():
                z.writestr(name, data)
        return str(p)

    def test_bundle_marks(self):
        clean = self.archive({"base/manifest/AndroidManifest.xml": b"\x00activity\x00MainActivity", "base/dex/classes.dex": b"dex\n035"})
        self.assertEqual([], chk.bundle_faults(clean, "absent"))
        self.assertEqual(2, len(chk.bundle_faults(clean, "present")))
        utf16 = self.archive({"AndroidManifest.xml": "com.x.devtools.PhoneBudgetActivity".encode("utf-16-le"),
                              "classes2.dex": b"..phone-budget-run.txt..PHONE BUDGET RUN ("})
        self.assertEqual(3, len(chk.bundle_faults(utf16, "absent")))
        self.assertEqual([], chk.bundle_faults(utf16, "present"))
        loop_only = self.archive({"base/dex/classes.dex": b"PHONE BUDGET RUN v1"})
        self.assertEqual(1, len(chk.bundle_faults(loop_only, "absent")), "the shared loop alone in the bundle is a fault too")


if __name__ == "__main__":
    unittest.main(verbosity=1)
