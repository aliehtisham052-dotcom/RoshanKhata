#!/usr/bin/env python3
"""check_modeltest.py catches each planted fault; tools/check_apk.py too. Standard library, no Android."""
import importlib.util
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent


def load(path):
    spec = importlib.util.spec_from_file_location(path.stem, path)
    m = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(m)
    return m


C = load(ROOT / "scripts/check_modeltest.py")
A = load(ROOT / "modeltest/tools/check_apk.py")
FILES = C.tracked()
SOURCES = [f for f in FILES if f.startswith(("modeltest/src/main/", "modeltest/src/reader/")) and f.endswith((".kt", ".cpp", ".h"))]


def reader(**changed):
    """The repository as it is, but for the files named (path with / as __)."""
    over = {k.replace("__", "/"): v for k, v in changed.items()}
    return lambda f: over[f] if f in over else (ROOT / f).read_text(encoding="utf-8", errors="replace")


def with_change(path, old, new):
    text = (ROOT / path).read_text(encoding="utf-8")
    assert old in text, (path, old)
    real = reader()
    return lambda f: text.replace(old, new) if f == path else real(f)


class Planted(unittest.TestCase):
    def test_the_repository_as_it_is(self):
        r = reader()
        self.assertEqual(C.apart(FILES, r) + C.private(r, SOURCES) + C.neutral(r, FILES) + C.by_hand(r, FILES), [])

    def test_a_module_always_in_the_build(self):
        self.assertTrue(C.apart(FILES, with_change("settings.gradle.kts", C.SWITCH, 'include(":modeltest")')))

    def test_the_ledger_app_depends_on_it(self):
        self.assertTrue(C.apart(FILES, with_change("app/build.gradle.kts", 'implementation(project(":shared"))',
                                                   'implementation(project(":shared"))\n    implementation(project(":modeltest"))')))

    def test_another_workflow_builds_it(self):
        self.assertTrue(C.apart(FILES, with_change(".github/workflows/build.yml", "gradle assembleDev", "gradle -PmodelTest=true assembleDev")))

    def test_a_permission_or_a_connection(self):
        m = "modeltest/src/main/AndroidManifest.xml"
        self.assertTrue(C.private(with_change(m, "    <application", '    <uses-permission android:name="android.permission.INTERNET" />\n    <application'), SOURCES))
        k = "modeltest/src/main/java/com/innovation313/modeltest/Session.kt"
        self.assertTrue(C.private(with_change(k, "class Session(", "val u = java.net.URL(\"x\")\nclass Session("), SOURCES))

    def test_a_name_that_may_not_be_shown(self):
        s = "modeltest/src/main/res/values/strings.xml"
        self.assertTrue(C.neutral(with_change(s, ">Model Test<", ">Roshan Test<"), FILES))

    def test_the_workflow_runs_by_itself_or_moves(self):
        w = ".github/workflows/model-test.yml"
        self.assertTrue(C.by_hand(with_change(w, "on:\n  workflow_dispatch:", "on:\n  push:\n  workflow_dispatch:"), FILES))
        self.assertTrue(C.by_hand(with_change(w, "LLAMA_COMMIT: 7b923e60af99239b876f33c192b736623ab573cf", "LLAMA_COMMIT: v1.2.0"), FILES))
        self.assertTrue(C.by_hand(with_change(w, "gh release upload model-test", "gh release upload kmp-test"), FILES))
        self.assertTrue(C.by_hand(reader(), FILES + ["modeltest/model.gguf"]))

    def test_an_apk(self):
        names = {f"lib/{a}/{l}" for a, ls in A.NEED.items() for l in ls} | {f"assets/{a}" for a in A.ASSETS}
        good = "package: name='com.innovation313.modeltest' versionCode='1'\nsdkVersion:'29'\n"
        self.assertEqual(A.faults(names, good), [])
        self.assertTrue(A.faults(names - {"lib/arm64-v8a/libggml-cpu-android_armv8.2_2.so"}, good))
        self.assertTrue(A.faults(names, good + "uses-permission: name='android.permission.INTERNET'\n"))
        self.assertTrue(A.faults(names | {"assets/x.gguf"}, good))
        self.assertTrue(A.faults(names, good.replace("modeltest", "other")))


if __name__ == "__main__":
    unittest.main()
