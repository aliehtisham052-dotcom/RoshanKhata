#!/usr/bin/env python3
"""check_khata_lab.py catches each planted trace of the lab in the app that goes to people. Standard library and pyyaml."""
import contextlib
import functools
import importlib.util
import io
import tempfile
import unittest
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
spec = importlib.util.spec_from_file_location("lab", ROOT / "scripts/check_khata_lab.py")
C = importlib.util.module_from_spec(spec)
spec.loader.exec_module(C)
FILES = C.tracked()
GUARD = "if " + C.SWITCH + " {"


@functools.lru_cache(maxsize=None)
def real(f):
    return (ROOT / f).read_text(encoding="utf-8", errors="replace")


def quiet(argv):
    with contextlib.redirect_stdout(io.StringIO()):
        return C.main(argv)


def change(path, old, new, n=1):
    text = real(path)
    assert old in text, (path, old)
    return lambda f: text.replace(old, new, n) if f == path else real(f)


def add(path, text):
    return lambda f: text if f == path else real(f)


class Planted(unittest.TestCase):
    def test_as_it_is(self):
        self.assertEqual(C.sources(FILES, real) + C.lab_itself(FILES, real) + C.workflows(real), [])

    def test_a_trace_in_the_app(self):
        for path, text in (("app/src/main/java/x/A.kt", "val a = LabReader"), ("app/src/main/res/values/x.xml", "<string>Qwen</string>"),
                           ("shared/src/jvmSharedMain/kotlin/x/B.kt", "HudhudLabDoor.ask()"), ("app/src/main/jniLibs/arm64-v8a/libllama.txt", "x"),
                           ("desktop/src/main/kotlin/x/C.kt", "import com.innovation313.modeltest.Rules")):
            self.assertTrue(C.sources(FILES + [path], add(path, text)), path)

    def test_the_build_file(self):
        app = "app/build.gradle.kts"
        self.assertTrue(C.sources(FILES, change(app, GUARD, "if (true) {")))
        self.assertTrue(C.sources(FILES, change(app, "// KHATA-LAB-END", 'apply(plugin = "x")\n// KHATA-LAB-END')))
        self.assertTrue(C.sources(FILES, change(app, "\ndependencies {", '\nandroid.buildTypes.create("khataLab")\ndependencies {')))
        self.assertTrue(C.sources(FILES, change("shared/build.gradle.kts", GUARD, "run {")))
        self.assertTrue(C.sources(FILES, change(".github/workflows/build.yml", "gradle assembleDev", "gradle -PkhataLab=true assembleDev")))

    def test_a_permission_a_connection_a_moved_anchor(self):
        self.assertTrue(C.lab_itself(FILES, change("app/src/lab/AndroidManifest.xml", "    <application>", '    <uses-permission android:name="x"/>\n    <application>')))
        self.assertTrue(C.lab_itself(FILES, change("app/src/lab/java/com/innovation313/roshankhata/lab/LabLog.kt", "object LabLog {", "object LabLog { val u = java.net.URL(\"x\")")))
        self.assertTrue(C.lab_itself(FILES, change("app/src/main/java/com/innovation313/roshankhata/ui/HudhudSheet.kt", "private fun stopJob(why: Int)", "private fun endJob(why: Int)")))

    def test_the_workflows(self):
        self.assertTrue(C.workflows(change(".github/workflows/build.yml", "--archive out/RoshanKhata-latest.apk --expect none", "--help")))
        self.assertTrue(C.workflows(change(".github/workflows/aab.yml", 'python3 -I scripts/check_khata_lab.py', "true python3 -I scripts/check_khata_lab.py")))
        self.assertTrue(C.workflows(change(C.FLOW, "branches: [khata-lab]", "branches: [khata-lab, main]")))
        self.assertTrue(C.workflows(change(C.FLOW, "gh release upload khata-lab", "gh release upload latest")))
        self.assertTrue(C.workflows(change(C.FLOW, "gh release upload khata-lab", "gh release upload kmp-test")))
        self.assertTrue(C.workflows(change(C.FLOW, "--prerelease --latest=false", "--latest")))
        self.assertTrue(C.workflows(change(C.FLOW, "    env:\n      GH_TOKEN: ${{ github.token }}", "    env:\n      K: ${{ secrets.RELEASE_KEY_ALIAS }}\n      GH_TOKEN: ${{ github.token }}")))
        # The sign job holds no secret now; one that comes back beside a checkout is still a fault.
        self.assertTrue(C.workflows(change(C.FLOW, "  sign:\n    needs: build\n    runs-on: ubuntu-24.04\n    timeout-minutes: 10\n    steps:\n", "  sign:\n    needs: build\n    runs-on: ubuntu-24.04\n    timeout-minutes: 10\n    env:\n      K: ${{ secrets.RELEASE_KEY_ALIAS }}\n    steps:\n      - uses: actions/checkout@v5\n")))

    def pack(self, entries):
        d = tempfile.mkdtemp()
        p = Path(d) / "a.apk"
        with zipfile.ZipFile(p, "w") as z:
            for n, b in entries.items():
                z.writestr(n, b)
        return str(p)

    def test_an_archive(self):
        clean = {"classes.dex": b"dex Lcom/innovation313/roshankhata/HomeActivity; label ma", "resources.arsc": b"app_name", "lib/arm64-v8a/libfilament-jni.so": b"\x7fELF",
                 "lib/arm64-v8a/libc++_shared.so": b"\x7fELF", "AndroidManifest.xml": "Roshan Khata".encode("utf-16-le"), "assets/hudhud/sense.bin": b"x"}
        self.assertEqual(sum(map(len, C.archive(self.pack(clean)).values())), 0)
        self.assertEqual(quiet(["--archive", self.pack(clean), "--expect", "none"]), 0)
        for n, b in (("lib/arm64-v8a/libggml-cpu-android_armv8.2_2.so", b""), ("base/lib/arm64-v8a/libllama.so", b""), ("lib/x86_64/libmodeltest.so", b""),
                     ("assets/lab/prompt.txt", b""), ("base/assets/lab/x", b""), ("assets/m.gguf", b""), ("classes2.dex", b"..Lcom/innovation313/modeltest/Rules;.."),
                     ("base/dex/classes.dex", b"HudhudLabJoin"), ("classes3.dex", b"\x09asked.tsv\x00"), ("base/resources.pb", b"lab_mode_both"),
                     ("AndroidManifest.xml", "Khata Lab".encode("utf-16-le"))):
            self.assertEqual(quiet(["--archive", self.pack({**clean, n: b}), "--expect", "none"]), 1, n)
        lab = {**clean, "lib/arm64-v8a/libllama.so": b"", "assets/lab/grammar.gbnf": b"", "classes2.dex": b"HudhudLabJoin", "resources.arsc": b"Khata Lab"}
        self.assertEqual(quiet(["--archive", self.pack(lab), "--expect", "lab"]), 0)
        self.assertEqual(quiet(["--archive", self.pack(clean), "--expect", "lab"]), 1)
        self.assertEqual(quiet(["--archive", self.pack({**lab, "lib/arm64-v8a/libllama.so": b"x\0getaddrinfo\0y"}), "--expect", "lab"]), 1)
        cpp = "modeltest/src/main/cpp/engine.cpp"
        self.assertTrue(C.lab_itself(FILES, change(cpp, "#include <chrono>", "#include <chrono>\n#include <sys/socket.h>")))


if __name__ == "__main__":
    unittest.main()
