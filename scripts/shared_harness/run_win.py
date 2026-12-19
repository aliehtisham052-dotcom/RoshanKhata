#!/usr/bin/env python3
"""Windows-ready launcher for the exam baseline dump (BC-1454). Python standard library only.

It does the SAME compile and run steps as scripts/experiments/v2_bakeoff/baseline_dump.sh (which copies scripts/shared_harness/run.sh): compile the
plain-Kotlin Hudhud engine of :shared with Gradle's own Kotlin compiler, with ExamBaselineDump.kt as main, then run it on the exam file.
What differs on purpose: the classpath separator is os.pathsep (';' on Windows), there is no flock (a lock file made with exclusive create) and no
/proc; Java and Gradle's lib folder come from arguments or the environment; every command is a list of arguments, so paths with spaces need no
quoting; output is UTF-8. run.sh and the other Linux scripts are NOT touched.

    python run_win.py baseline CASES.tsv BOOK.tsv OUT.tsv [--java PATH] [--kotlin-lib DIR] [--work DIR] [--xmx 3g] [--dry-run]
    python run_win.py check [--java PATH] [--kotlin-lib DIR]       # only look for Java and the lib folder and say what was found

Environment (an argument wins over it): JAVA_HOME or JAVA (the java program), KOTLIN_LIB (Gradle 8.14's lib folder), BAKEOFF_WORK (build folder),
KOTLIN_XMX (compile memory, default 3g), HARNESS_WIN_LOCK (the lock file).
Exit codes as in baseline_dump.sh: 0 ok, 2 something missing or wrong input, 3 the code does not compile, otherwise Java's own.
"""
import argparse
import glob
import os
import re
import shutil
import subprocess
import sys
import tempfile
import time
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
MAIN = "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data"
TESTS = "shared/src/jvmSharedTest/kotlin/com/innovation313/roshankhata/data"
HELPERS = ["HudhudStages.kt", "HudhudRealPages.kt", "HudhudShown.kt", "HudhudEntities.kt", "HudhudModelTest.kt"]
BASELINE_MAIN = ROOT / "scripts" / "experiments" / "v2_bakeoff" / "ExamBaselineDump.kt"
MAIN_CLASS = "com.innovation313.roshankhata.data.ExamBaselineDump"
COMPILER_JARS = ["kotlin-compiler-embeddable-*.jar", "kotlin-stdlib-[0-9]*.jar", "kotlin-reflect-*.jar", "kotlin-script-runtime-*.jar",
                 "trove4j-*.jar", "annotations-*.jar", "kotlinx-coroutines-core-jvm-*.jar"]
RUNTIME_JARS = ["kotlin-stdlib-[0-9]*.jar", "kotlinx-coroutines-core-jvm-*.jar", "junit-4*.jar"]
HAMCREST_JAR = "hamcrest-core-*.jar"
MIN_JAVA = 17


class Stop(Exception):
    """A clear stop: the message is for the owner (Roman Urdu), the code is the exit code."""

    def __init__(self, message, code=2):
        super().__init__(message)
        self.code = code


# ---------------------------------------------------------------------------------------------------- messages (Roman Urdu)
def msg_no_java(tried):
    return ("Java nahi mili. Java 17 ya naya (JDK) lagayein (misaal Temurin 17 ya 21), phir ya to naya Command Prompt kholein jahan `java -version` chalta ho, "
            "ya `--java \"C:\\\\Program Files\\\\Eclipse Adoptium\\\\jdk-17...\\\\bin\\\\java.exe\"` likhein, ya JAVA_HOME set karein. Talash ki: " + "; ".join(tried))


def msg_old_java(found, need=MIN_JAVA):
    return f"Java ka version {found} hai; Java {need} ya naya chahiye. Naya JDK lagayein aur --java ya JAVA_HOME us ki taraf karein."


def msg_no_lib(lib, pattern=None):
    what = f" (`{pattern}` nahi mila)" if pattern else ""
    return (f"Gradle ka lib folder nahi mila ya adhoora hai: {lib or '(set nahi)'}{what}. Gradle 8.14 ka zip kholein aur us ke andar ka `lib` folder "
            "dein: `--kotlin-lib C:\\\\gradle-8.14\\\\lib` ya ek martaba `setx KOTLIN_LIB \"C:\\\\gradle-8.14\\\\lib\"` (phir naya Command Prompt).")


def msg_missing_file(path):
    return f"File nahi mili: {path}"


def msg_lock_busy(lock, waited):
    return (f"Dusra run chal raha hai ya pichla adhoora reh gaya ({waited} second intezar kiya). Agar koi run nahi chal raha to ye file mita dein aur dobara "
            f"chalayein: {lock}")


def msg_compile_failed(log):
    return f"COMPILE FAILED: code compile nahi hua. Poora log: {log}"


# ---------------------------------------------------------------------------------------------------- pure parts (unit tested on Linux)
def build_classpath(paths, sep=None):
    """Join class path entries with the separator of the machine (os.pathsep) or the one given (';' for Windows, ':' for Linux)."""
    return (os.pathsep if sep is None else sep).join(str(p) for p in paths)


def find_jar(lib, pattern):
    """The first jar in lib matching the pattern, in name order (the same as `ls "$LIB"/pattern | head -1` of the shell scripts)."""
    hits = sorted(glob.glob(os.path.join(str(lib), pattern)))
    if not hits:
        raise Stop(msg_no_lib(lib, pattern))
    return hits[0]


def classpaths(lib, sep=None):
    """(compiler classpath, runtime classpath, hamcrest jar) of Gradle's lib folder."""
    comp = build_classpath([find_jar(lib, p) for p in COMPILER_JARS], sep)
    run = [find_jar(lib, p) for p in RUNTIME_JARS]
    return comp, build_classpath(run, sep), find_jar(lib, HAMCREST_JAR)


def read_list(path):
    """deps.txt style: one path per line, # comments and blank lines skipped."""
    out = []
    for raw in Path(path).read_text(encoding="utf-8").splitlines():
        line = raw.strip()
        if line and not line.startswith("#"):
            out.append(line)
    return out


def source_files(root=ROOT, gen_w=None):
    """The files the compiler gets, in the order of baseline_dump.sh: engine (Hudhud*.kt of the shared module, then deps.txt), the stubs, the generated
    W.kt, the test helpers, then ExamBaselineDump.kt. Returns absolute path strings."""
    root = Path(root)
    engine = sorted(str(p) for p in (root / MAIN).glob("Hudhud*.kt")) + [str(root / x) for x in read_list(root / "scripts/shared_harness/deps.txt")]
    stubs = sorted(str(p) for p in (root / "scripts/shared_harness/stubs").glob("*.kt"))
    helpers = [str(root / TESTS / h) for h in HELPERS]
    return engine + stubs + ([str(gen_w)] if gen_w else []) + helpers + [str(root / "scripts/experiments/v2_bakeoff/ExamBaselineDump.kt")]


def missing_files(files):
    return [f for f in files if not os.path.isfile(f)]


def arg_file_text(files):
    """Compiler @argfile: one path per line in double quotes, forward slashes (so no backslash escaping on Windows, spaces are fine)."""
    return "".join('"' + str(f).replace("\\", "/").replace('"', '\\"') + '"\n' for f in files)


def compile_command(java, compiler_cp, runtime_cp, classes_dir, argfile, xmx="3g"):
    return [java, f"-Xmx{xmx}", "-cp", compiler_cp, "org.jetbrains.kotlin.cli.jvm.K2JVMCompiler", "-no-stdlib", "-cp", runtime_cp,
            "-d", str(classes_dir), "@" + str(argfile).replace("\\", "/")]


def run_command(java, classes_dir, resources_dir, runtime_cp, hamcrest, cases, book, out, sep=None):
    cp = build_classpath([classes_dir, resources_dir, runtime_cp, hamcrest], sep)
    return [java, "-Xmx2g", "-Dstdout.encoding=UTF-8", "-Dfile.encoding=UTF-8", "-cp", cp, MAIN_CLASS, str(cases), str(book), str(out)]


def java_major(version_text):
    """17 from 'openjdk version "17.0.9" ...', 8 from '"1.8.0_392"'; None if there is no version line (JAVA_TOOL_OPTIONS lines are ignored)."""
    m = re.search(r'version "(\d+)(?:\.(\d+))?', version_text)
    if not m:
        return None
    return int(m.group(2)) if m.group(1) == "1" and m.group(2) else int(m.group(1))


def java_candidates(arg=None, env=None, program_files=None, exe="java.exe"):
    """Where Java may be, in order: the argument, JAVA, JAVA_HOME/bin, PATH, then the usual Windows install folders. A list of (label, path or None)."""
    env = os.environ if env is None else env
    out = []
    if arg:
        out.append(("--java", arg))
    if env.get("JAVA"):
        out.append(("JAVA", env["JAVA"]))
    if env.get("JAVA_HOME"):
        out.append(("JAVA_HOME", os.path.join(env["JAVA_HOME"], "bin", exe)))
    out.append(("PATH", shutil.which("java")))
    for base in program_files or []:
        for sub in ("Eclipse Adoptium", "Java", "Microsoft", "Zulu", "Amazon Corretto"):
            for hit in sorted(glob.glob(os.path.join(base, sub, "*", "bin", exe)), reverse=True):
                out.append((f"{sub} folder", hit))
    return out


def find_java(arg=None, env=None, program_files=None):
    tried = []
    for label, path in java_candidates(arg, env, program_files, "java.exe" if os.name == "nt" else "java"):
        tried.append(f"{label}={path or 'nahi'}")
        if path and os.path.isfile(path):
            return path
    raise Stop(msg_no_java(tried))


def lib_candidates(arg=None, env=None, home=None):
    env = os.environ if env is None else env
    out = [x for x in (arg, env.get("KOTLIN_LIB")) if x]
    home = home or str(Path.home())
    out += ["/opt/gradle/lib", "C:/gradle-8.14/lib", "C:/gradle/lib", os.path.join(home, "gradle-8.14", "lib"), os.path.join(home, "Downloads", "gradle-8.14", "lib")]
    return out


def find_kotlin_lib(arg=None, env=None, home=None):
    """An explicit argument or KOTLIN_LIB must be right (no silent fallback); only when neither is given are the usual folders tried."""
    env = os.environ if env is None else env
    explicit = arg or env.get("KOTLIN_LIB")
    if explicit:
        if not glob.glob(os.path.join(explicit, COMPILER_JARS[0])):
            raise Stop(msg_no_lib(explicit, COMPILER_JARS[0]))
        return explicit
    for c in lib_candidates(None, {}, home):
        if glob.glob(os.path.join(c, COMPILER_JARS[0])):
            return c
    raise Stop(msg_no_lib(None))


class LockFile:
    """Runs on one machine queue one after another (what flock does in run.sh): a file made with exclusive create; removed on exit."""

    def __init__(self, path, timeout=600, poll=2.0):
        self.path, self.timeout, self.poll, self.held = str(path), timeout, poll, False

    def __enter__(self):
        waited = 0.0
        while True:
            try:
                fd = os.open(self.path, os.O_CREAT | os.O_EXCL | os.O_WRONLY)
                os.write(fd, str(os.getpid()).encode("ascii"))
                os.close(fd)
                self.held = True
                return self
            except FileExistsError:
                if waited >= self.timeout:
                    raise Stop(msg_lock_busy(self.path, int(waited)))
                time.sleep(self.poll)
                waited += self.poll

    def __exit__(self, *exc):
        if self.held:
            try:
                os.remove(self.path)
            except OSError:
                pass
            self.held = False


# ---------------------------------------------------------------------------------------------------- the run
def say(*a):
    print(*a, flush=True)


def baseline(args):
    cases, book, out = (Path(os.path.abspath(p)) for p in (args.cases, args.book, args.out))
    for f in (cases, book):
        if not f.is_file():
            raise Stop(msg_missing_file(f))
    if not out.parent.is_dir():
        raise Stop(msg_missing_file(out.parent))
    pf = [os.environ.get(k) for k in ("ProgramFiles", "ProgramFiles(x86)", "LOCALAPPDATA")]
    java = find_java(args.java, None, [p for p in pf if p])
    lib = find_kotlin_lib(args.kotlin_lib)
    comp_cp, run_cp, hamcrest = classpaths(lib)
    work = Path(args.work or os.environ.get("BAKEOFF_WORK") or os.path.join(tempfile.gettempdir(), "v2_bakeoff_kotlin"))
    xmx = args.xmx or os.environ.get("KOTLIN_XMX") or "3g"
    classes, gen, clog = work / "classes", work / "gen", work / "clog.txt"
    wkt, argfile = gen / "W.kt", work / "sources.args"
    files = source_files(ROOT, wkt)
    absent = [f for f in missing_files(files) if Path(f) != wkt]
    if absent:
        raise Stop("\n".join(msg_missing_file(f) for f in absent))
    cmd_c = compile_command(java, comp_cp, run_cp, classes, argfile, xmx)
    cmd_r = run_command(java, classes, ROOT / "shared/src/jvmSharedTest/resources", run_cp, hamcrest, cases, book, out)
    if args.dry_run:
        say("java:", java, "\nkotlin-lib:", lib, "\nwork:", work, f"\nsource files: {len(files)}")
        say("compile:", subprocess.list2cmdline(cmd_c))
        say("run:    ", subprocess.list2cmdline(cmd_r))
        return 0
    work.mkdir(parents=True, exist_ok=True)
    lock = os.environ.get("HARNESS_WIN_LOCK") or os.path.join(tempfile.gettempdir(), "harness_win.lock")
    with LockFile(lock, args.lock_timeout):
        shutil.rmtree(classes, ignore_errors=True)
        shutil.rmtree(gen, ignore_errors=True)
        r = subprocess.run([sys.executable, "-X", "utf8", str(HERE / "gen_w.py"), str(wkt)])
        if r.returncode != 0:
            raise Stop("gen_w.py nahi chala (W.kt nahi bana).", 2)
        argfile.write_text(arg_file_text(files), encoding="utf-8")
        say("compile ho raha hai (pehli baar ek do minute lagte hain)...")
        with open(clog, "w", encoding="utf-8") as log:
            r = subprocess.run(cmd_c, stdout=log, stderr=subprocess.STDOUT, cwd=str(ROOT))
        if r.returncode != 0:
            text = clog.read_text(encoding="utf-8", errors="replace")
            for line in [x for x in text.splitlines() if "error:" in x][:20]:
                say(line)
            raise Stop(msg_compile_failed(clog), 3)
        say("engine exam par chal raha hai...")
        return subprocess.run(cmd_r, cwd=str(ROOT / "shared")).returncode


def check(args):
    pf = [os.environ.get(k) for k in ("ProgramFiles", "ProgramFiles(x86)", "LOCALAPPDATA")]
    java = find_java(args.java, None, [p for p in pf if p])
    r = subprocess.run([java, "-version"], capture_output=True, text=True, encoding="utf-8", errors="replace")
    major = java_major(r.stderr + r.stdout)
    say(f"java: {java} (version {major})")
    if major is None or major < MIN_JAVA:
        raise Stop(msg_old_java(major))
    lib = find_kotlin_lib(args.kotlin_lib)
    classpaths(lib)
    say(f"kotlin-lib: {lib} (sab zaroori jar mil gaye)")
    say("OK: Java aur Gradle lib theek hain.")
    return 0


def parser():
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    sub = ap.add_subparsers(dest="cmd", required=True)
    common = argparse.ArgumentParser(add_help=False)
    common.add_argument("--java")
    common.add_argument("--kotlin-lib")
    b = sub.add_parser("baseline", parents=[common])
    b.add_argument("cases")
    b.add_argument("book")
    b.add_argument("out")
    b.add_argument("--work")
    b.add_argument("--xmx")
    b.add_argument("--lock-timeout", type=float, default=600)
    b.add_argument("--dry-run", action="store_true")
    sub.add_parser("check", parents=[common])
    return ap


def main(argv=None):
    for s in (sys.stdout, sys.stderr):
        if hasattr(s, "reconfigure"):
            s.reconfigure(encoding="utf-8", errors="replace")
    args = parser().parse_args(argv)
    try:
        return baseline(args) if args.cmd == "baseline" else check(args)
    except Stop as e:
        print(str(e), file=sys.stderr, flush=True)
        return e.code


if __name__ == "__main__":
    sys.exit(main())
