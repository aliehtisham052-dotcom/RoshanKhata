#!/usr/bin/env python3
"""The review-sweep no-flip guard as one command (BC-1570 a; the pieces were BC-947's, run by hand until now).

`scripts/experiments/review_sweep/corpus.txt` holds ~10,000 invented sentences. Probe2 reads each one with the engine (rules and the shipped
sense, no pages) and prints its reading. `baseline.txt.gz` beside the corpus is that output at the last accepted engine. This script:

  1. fingerprints what decides the readings: the engine files and stubs of scripts/shared_harness/run.sh, sense.bin, the corpus, Probe2.kt
     and the model reader. When the fingerprint is the baseline's (`baseline.sha`), nothing can have moved: it says so and stops (about 1 s).
  2. otherwise compiles the engine alone and runs Probe2 over the corpus (about 4-6 minutes, two cores), then compares with the baseline
     through cmp.py's rule: a changed money DRAFT (side, amount or men of an Entry) is listed and FAILS.
  3. `--update` records the new output and fingerprint as the baseline: run it only after reading every DRAFT line and meaning each one,
     and say so in the commit message.

    python3 scripts/review_sweep_check.py            check (exit 0 same or no draft changed, 1 a draft changed, 2 cannot run)
    python3 scripts/review_sweep_check.py --update   accept the current readings as the baseline
    python3 scripts/review_sweep_check.py --force    compare even when the fingerprint is the baseline's

Environment: KOTLIN_LIB (default /opt/gradle/lib), SWEEP_WORK (default /tmp/rk-review-sweep). No network. Standard library only.
"""
import gzip
import hashlib
import os
import pathlib
import re
import subprocess
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
SWEEP = ROOT / "scripts/experiments/review_sweep"
BASELINE = SWEEP / "baseline.txt.gz"
SHA = SWEEP / "baseline.sha"
HARNESS = ROOT / "scripts/shared_harness"
TESTS = ROOT / "shared/src/jvmSharedTest/kotlin/com/innovation313/roshankhata/data"
SENSE_DIR = ROOT / "shared/src/jvmSharedTest/resources"
SENSE_BIN = ROOT / "app/src/main/assets/hudhud/sense.bin"
DEFAULT_BOOK = "Kamran,Ali Raza,Bashir Ahmad,Tariq Butt,Naeem Khan,Saleem Bhai"
DRAFT = re.compile(r"Entry\((\d+),(GAVE|GOT),(\[[^\]]*\])")


def engine_files():
    out = subprocess.run(["bash", str(HARNESS / "run.sh"), "--print-engine"], cwd=ROOT, capture_output=True, text=True, check=True).stdout
    files = [ROOT / l for l in out.split() if l.strip()]
    files += sorted((HARNESS / "stubs").glob("*.kt"))
    return files


def inputs():
    """Every file whose bytes decide a reading, in a fixed order."""
    files = engine_files() + [TESTS / "HudhudModelTest.kt", SWEEP / "Probe2.kt", SWEEP / "corpus.txt", HARNESS / "gen_w.py"]
    if not SENSE_BIN.is_file():
        sys.exit(f"{SENSE_BIN} is missing: Probe2 refuses to run without the shipped sense")
    files.append(SENSE_BIN)
    return files


def fingerprint():
    h = hashlib.sha256()
    for f in inputs():
        h.update(str(f.relative_to(ROOT)).encode() + b"\0" + f.read_bytes() + b"\0")
    return h.hexdigest()


def jar(lib, pattern):
    found = sorted(pathlib.Path(lib).glob(pattern))
    if not found:
        sys.exit(f"no {pattern} in {lib} (set KOTLIN_LIB to Gradle's lib folder)")
    return str(found[0])


def readings():
    """Probe2's output of the engine as it is now: the list of lines."""
    lib = os.environ.get("KOTLIN_LIB", "/opt/gradle/lib")
    work = pathlib.Path(os.environ.get("SWEEP_WORK", "/tmp/rk-review-sweep"))
    classes = work / "classes"
    subprocess.run(["rm", "-rf", str(work)], check=True)
    (work / "gen").mkdir(parents=True)
    subprocess.run([sys.executable, str(HARNESS / "gen_w.py"), str(work / "gen/W.kt")], cwd=ROOT, check=True)
    compiler = ":".join(jar(lib, p) for p in ("kotlin-compiler-embeddable-*.jar", "kotlin-stdlib-[0-9]*.jar", "kotlin-reflect-*.jar",
                                              "kotlin-script-runtime-*.jar", "trove4j-*.jar", "annotations-*.jar", "kotlinx-coroutines-core-jvm-*.jar"))
    runtime = ":".join(jar(lib, p) for p in ("kotlin-stdlib-[0-9]*.jar", "kotlinx-coroutines-core-jvm-*.jar", "junit-4*.jar", "hamcrest-core-*.jar"))
    sources = [str(f) for f in engine_files()] + [str(work / "gen/W.kt"), str(TESTS / "HudhudModelTest.kt"), str(SWEEP / "Probe2.kt")]
    done = subprocess.run(["java", "-Xmx3g", "-cp", compiler, "org.jetbrains.kotlin.cli.jvm.K2JVMCompiler", "-no-stdlib", "-cp", runtime,
                           "-d", str(classes)] + sources, cwd=ROOT, capture_output=True, text=True)
    if done.returncode != 0:
        print("\n".join(l for l in (done.stdout + done.stderr).splitlines() if "error:" in l)[:3000])
        sys.exit("the engine did not compile for the sweep")
    run = subprocess.run(["java", "-Xmx1g", "-Dstdout.encoding=UTF-8", "-cp", f"{classes}:{SENSE_DIR}:{runtime}",
                          "com.innovation313.roshankhata.data.Probe2", DEFAULT_BOOK, str(SWEEP / "corpus.txt")],
                         cwd=ROOT / "shared", capture_output=True, text=True, encoding="utf-8")
    if run.returncode != 0:
        print(run.stderr[-2000:])
        sys.exit("Probe2 did not run")
    return run.stdout.split("\n")


def pairs(lines):
    return [tuple(l.split("\t=> ", 1)) for l in lines if "\t=> " in l]


def compare(base, new):
    """(changed, drafts, draft_lines): cmp.py's rule; a DRAFT is a changed money draft that is not a did-you-mean."""
    if len(base) != len(new):
        sys.exit(f"the corpus has {len(new)} readings, the baseline {len(base)}: run --update after reading why")
    changed, bad, lines = 0, [], []
    for (s, x), (_, y) in zip(base, new):
        if x == y:
            continue
        changed += 1
        dx, dy = DRAFT.findall(x), DRAFT.findall(y)
        if dx != dy and dy and "DYM" not in y:
            bad.append(s)
            lines.append(f"DRAFT\t{s}\n\tBASE {x}\n\tNEW  {y}")
    return changed, bad, lines


def main(argv):
    update, force = "--update" in argv, "--force" in argv
    if not BASELINE.exists() or not SHA.exists():
        if not update:
            print("no baseline yet: run `python3 scripts/review_sweep_check.py --update` once and commit baseline.txt.gz and baseline.sha")
            return 2
    now = fingerprint()
    if not update and not force and SHA.exists() and SHA.read_text().strip() == now:
        print(f"review sweep: engine, sense and corpus are the baseline's ({now[:12]}); nothing can have moved")
        return 0
    lines = readings()
    if update:
        BASELINE.write_bytes(gzip.compress("\n".join(lines).encode("utf-8"), 9, mtime=0))
        SHA.write_text(now + "\n")
        print(f"review sweep: baseline written, {len(pairs(lines))} readings, fingerprint {now[:12]}")
        return 0
    base = pairs(gzip.decompress(BASELINE.read_bytes()).decode("utf-8").split("\n"))
    changed, bad, out = compare(base, pairs(lines))
    print("\n".join(out))
    print(f"review sweep: {len(pairs(lines))} readings, {changed} changed, {len(bad)} changed money drafts")
    if bad:
        print("A changed money draft must be meant. Read each DRAFT line above; when every one is intended run "
              "`python3 scripts/review_sweep_check.py --update` and name them in the commit message.")
        return 1
    if changed:
        print("Other readings changed (no money draft): read them once, then --update so the next check starts clean.")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
