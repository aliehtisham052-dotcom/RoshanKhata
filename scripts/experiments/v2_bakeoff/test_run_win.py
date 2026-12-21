"""Unit tests of the pure parts of scripts/shared_harness/run_win.py (BC-1454), on Linux. What only the owner's Windows laptop can verify:
a real compile and run with his Java and his Gradle lib folder, the ';' separator on his machine, a path with spaces on his drive."""
import importlib.util
import os
import re
import shutil
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
spec = importlib.util.spec_from_file_location("run_win", ROOT / "scripts" / "shared_harness" / "run_win.py")
W = importlib.util.module_from_spec(spec)
spec.loader.exec_module(W)


def fake_lib(d, names):
    for n in names:
        Path(d, n).write_text("x")


ALL_JARS = ["kotlin-compiler-embeddable-2.0.21.jar", "kotlin-stdlib-2.0.21.jar", "kotlin-reflect-2.0.21.jar", "kotlin-script-runtime-2.0.21.jar",
            "trove4j-1.0.jar", "annotations-24.jar", "kotlinx-coroutines-core-jvm-1.6.4.jar", "junit-4.13.2.jar", "hamcrest-core-1.3.jar",
            "ant-junit-1.10.jar", "error_prone_annotations-2.jar", "kotlin-stdlib-jdk8-1.jar"]


class ClasspathTests(unittest.TestCase):
    def test_separator_is_a_parameter(self):
        self.assertEqual(W.build_classpath(["a", "b", "c"], ";"), "a;b;c")
        self.assertEqual(W.build_classpath(["a", "b"], ":"), "a:b")
        self.assertEqual(W.build_classpath(["a", "b"]), os.pathsep.join(["a", "b"]))
        self.assertEqual(W.build_classpath([Path("C:/Program Files/x.jar"), "d.jar"], ";"), str(Path("C:/Program Files/x.jar")) + ";d.jar")   # Windows spells the Path with backslashes

    def test_jars_found_like_ls_head_1(self):
        with tempfile.TemporaryDirectory() as d:
            fake_lib(d, ALL_JARS)
            self.assertTrue(W.find_jar(d, "kotlin-stdlib-[0-9]*.jar").endswith("kotlin-stdlib-2.0.21.jar"))      # not -jdk8-
            self.assertTrue(W.find_jar(d, "annotations-*.jar").endswith("annotations-24.jar"))                   # not error_prone_annotations
            self.assertTrue(W.find_jar(d, "junit-4*.jar").endswith("junit-4.13.2.jar"))                          # not ant-junit
            comp, run, ham = W.classpaths(d, ";")
            self.assertEqual(len(comp.split(";")), 7)
            self.assertEqual(len(run.split(";")), 3)
            self.assertTrue(ham.endswith("hamcrest-core-1.3.jar"))

    def test_missing_jar_is_a_clear_roman_urdu_stop(self):
        with tempfile.TemporaryDirectory() as d:
            fake_lib(d, ALL_JARS[1:])
            with self.assertRaises(W.Stop) as cm:
                W.classpaths(d)
            self.assertEqual(cm.exception.code, 2)
            self.assertIn("kotlin-compiler-embeddable-*.jar", str(cm.exception))
            self.assertIn("Gradle 8.14", str(cm.exception))
            self.assertIn("KOTLIN_LIB", str(cm.exception))

    def test_jar_patterns_are_the_ones_of_the_shell_script(self):
        sh = (HERE / "baseline_dump.sh").read_text(encoding="utf-8")
        quoted = re.findall(r"\$\(jar '([^']+)'\)", sh)
        self.assertEqual(quoted, W.COMPILER_JARS + W.RUNTIME_JARS + [W.HAMCREST_JAR])


class SourceTests(unittest.TestCase):
    def test_source_files_exist_and_are_in_the_shell_order(self):
        files = W.source_files(ROOT, Path("/w/gen/W.kt"))
        self.assertEqual(W.missing_files(f for f in files if not f.endswith("W.kt")), [])
        self.assertTrue(files[-1].endswith("ExamBaselineDump.kt"))
        self.assertEqual(Path(files[-2]).name, "HudhudModelTest.kt")
        i = [Path(f).name for f in files].index("W.kt")
        self.assertIn("/stubs/", files[i - 1].replace("\\", "/"))
        self.assertEqual(len(files), len(set(files)))
        helpers = [Path(f).name for f in files[i + 1:-1]]
        self.assertEqual(helpers, W.HELPERS)

    @unittest.skipUnless(shutil.which("bash"), "bash")
    def test_engine_part_equals_what_run_sh_prints(self):
        out = subprocess.run(["bash", str(ROOT / "scripts/shared_harness/run.sh"), "--print-engine"], capture_output=True, text=True, cwd=str(ROOT)).stdout.split()
        files = W.source_files(ROOT)
        mine = [os.path.relpath(f, ROOT).replace("\\", "/") for f in files[:len(out)]]
        self.assertEqual(mine, out)

    def test_read_list_skips_comments_and_blanks(self):
        with tempfile.TemporaryDirectory() as d:
            p = Path(d, "deps.txt")
            p.write_text("# c\n\na/b.kt\n  # x\nc d/e.kt \n", encoding="utf-8")
            self.assertEqual(W.read_list(p), ["a/b.kt", "c d/e.kt"])

    def test_missing_file_message(self):
        self.assertIn("File nahi mili", W.msg_missing_file("C:/x y/z.tsv"))
        self.assertEqual(W.missing_files(["/definitely/not/here.kt"]), ["/definitely/not/here.kt"])


class CommandTests(unittest.TestCase):
    def test_argfile_quotes_paths_with_spaces_and_flips_backslashes(self):
        text = W.arg_file_text(["C:\\Users\\Ali Khan\\repo\\A.kt", "/tmp/b c/D.kt"])
        self.assertEqual(text, '"C:/Users/Ali Khan/repo/A.kt"\n"/tmp/b c/D.kt"\n')

    def test_compile_and_run_commands(self):
        c = W.compile_command("C:/Java 17/bin/java.exe", "a;b", "r1;r2", Path("w/classes"), Path("w/sources.args"), "2g")
        self.assertEqual(c[:6], ["C:/Java 17/bin/java.exe", "-Xmx2g", "-cp", "a;b", "org.jetbrains.kotlin.cli.jvm.K2JVMCompiler", "-no-stdlib"])
        self.assertEqual(c[-3:], ["-d", str(Path("w/classes")), "@w/sources.args"])
        r = W.run_command("java", "cls", "res", "r1;r2", "ham.jar", "c.tsv", "b.tsv", "o.tsv", ";")
        self.assertEqual(r[r.index("-cp") + 1], "cls;res;r1;r2;ham.jar")
        self.assertIn("-Dstdout.encoding=UTF-8", r)
        self.assertIn("-Dfile.encoding=UTF-8", r)
        self.assertEqual(r[-4:], [W.MAIN_CLASS, "c.tsv", "b.tsv", "o.tsv"])
        self.assertIn('"C:/Java 17/bin/java.exe"', subprocess.list2cmdline(c))             # shown to the owner with quotes

    def test_main_class_is_the_one_the_shell_script_runs(self):
        self.assertIn(W.MAIN_CLASS, (HERE / "baseline_dump.sh").read_text(encoding="utf-8"))


class FindTests(unittest.TestCase):
    def test_java_version_parse(self):
        self.assertEqual(W.java_major('Picked up JAVA_TOOL_OPTIONS: -Dx\nopenjdk version "17.0.9" 2023-10-17'), 17)
        self.assertEqual(W.java_major('java version "1.8.0_392"'), 8)
        self.assertEqual(W.java_major('openjdk version "21" 2023-09-19'), 21)
        self.assertIsNone(W.java_major("nothing"))

    def test_java_from_argument_then_env_then_path(self):
        with tempfile.TemporaryDirectory() as d:
            exe = Path(d, "bin", "java.exe" if os.name == "nt" else "java")                              # find_java looks for java.exe on Windows
            exe.parent.mkdir()
            exe.write_text("x")
            self.assertEqual(W.find_java(str(exe), {}), str(exe))
            self.assertEqual(W.find_java(None, {"JAVA": str(exe)}), str(exe))
            self.assertEqual(W.find_java(None, {"JAVA_HOME": d}), str(exe) if os.name != "nt" else str(exe))
            labels = [x[0] for x in W.java_candidates("a", {"JAVA": "b", "JAVA_HOME": "c"}, [d])]
            self.assertEqual(labels[:3], ["--java", "JAVA", "JAVA_HOME"])

    def test_no_java_is_a_clear_roman_urdu_stop(self):
        old = shutil.which
        shutil.which = lambda *_: None
        try:
            with self.assertRaises(W.Stop) as cm:
                W.find_java(None, {}, [])
        finally:
            shutil.which = old
        self.assertEqual(cm.exception.code, 2)
        self.assertIn("Java nahi mili", str(cm.exception))
        self.assertIn("--java", str(cm.exception))
        self.assertIn("JAVA_HOME", str(cm.exception))
        self.assertIn("Java 17", W.msg_old_java(8))

    def test_kotlin_lib_explicit_must_be_right_and_no_silent_fallback(self):
        with tempfile.TemporaryDirectory() as d:
            fake_lib(d, ALL_JARS)
            self.assertEqual(W.find_kotlin_lib(d, {}), d)
            self.assertEqual(W.find_kotlin_lib(None, {"KOTLIN_LIB": d}), d)
            with self.assertRaises(W.Stop) as cm:
                W.find_kotlin_lib(os.path.join(d, "nope"), {"KOTLIN_LIB": d})            # a wrong argument is not replaced by the environment
            self.assertIn("Gradle ka lib folder nahi mila", str(cm.exception))
            with self.assertRaises(W.Stop):
                W.find_kotlin_lib(None, {"KOTLIN_LIB": os.path.join(d, "nope")})

    def test_lock_is_exclusive_and_released(self):
        with tempfile.TemporaryDirectory() as d:
            lock = Path(d, "l.lock")
            with W.LockFile(lock, timeout=0):
                self.assertTrue(lock.exists())
                with self.assertRaises(W.Stop) as cm:
                    with W.LockFile(lock, timeout=0, poll=0.01):
                        pass
                self.assertIn(str(lock), str(cm.exception))
                self.assertTrue(lock.exists())                                         # the failed second run did not remove the first one's lock
            self.assertFalse(lock.exists())

    def test_dry_run_prints_the_plan_and_runs_nothing(self):
        with tempfile.TemporaryDirectory() as d:
            lib = Path(d, "gradle lib")
            lib.mkdir()
            fake_lib(lib, ALL_JARS)
            for n in ("c.tsv", "b.tsv"):
                Path(d, n).write_text("x")
            java = Path(d, "java")
            java.write_text("x")
            r = subprocess.run([sys.executable, "-I", str(ROOT / "scripts/shared_harness/run_win.py"), "baseline", str(Path(d, "c.tsv")), str(Path(d, "b.tsv")),
                                str(Path(d, "o.tsv")), "--java", str(java), "--kotlin-lib", str(lib), "--work", str(Path(d, "w")), "--dry-run"],
                               capture_output=True, text=True, encoding="utf-8")
            self.assertEqual(r.returncode, 0, r.stderr)
            self.assertIn("K2JVMCompiler", r.stdout)
            self.assertIn("ExamBaselineDump", r.stdout)
            self.assertFalse(Path(d, "w").exists())
            self.assertFalse(Path(d, "o.tsv").exists())

    def test_missing_input_exit_code_and_text(self):
        r = subprocess.run([sys.executable, "-I", str(ROOT / "scripts/shared_harness/run_win.py"), "baseline", "/no/c.tsv", "/no/b.tsv", "/no/o.tsv"],
                           capture_output=True, text=True, encoding="utf-8")
        self.assertEqual(r.returncode, 2)
        self.assertIn("File nahi mili", r.stderr)


if __name__ == "__main__":
    unittest.main()
