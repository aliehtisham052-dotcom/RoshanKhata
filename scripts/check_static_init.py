#!/usr/bin/env python3
"""The static initializer of no compiled class comes near the JVM's 64 KB method limit (10 Dec 2026, BC-926).

A Kotlin `object` builds every eager `val` in one method, its static initializer (`<clinit>`, shown by javap as `static {};`).
The JVM refuses a method over 65535 bytes of code: past that the engine no longer compiles, and on the way there every word
list added is one step closer. Hudhud's stood at offset 64101 (1.4 KB left) before its word tables became `by lazy`.

    python3 scripts/check_static_init.py [--classes DIR ...] [--limit N]   fail when any class's static initializer ends past
                                                                          N (default 60000) bytes of code
    python3 scripts/check_static_init.py --self-test                     the reader and the limit, on planted javap output

With no --classes it reads the shared harness's last compile (build/shared-harness/classes); scripts/shared_harness/run.sh
runs it on every compile, before the tests. It needs javap (a JDK) only when it reads classes.
"""
import os
import re
import shutil
import subprocess
import sys

LIMIT = 60000
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DEFAULT_DIRS = [os.path.join(ROOT, "build", "shared-harness", "classes")]
OFFSET = re.compile(r"^\s*(\d+):")


def clinit_end(javap_text):
    """The offset of the last instruction of the static initializer in javap -c output, or None when the class has none."""
    inside = False
    last = None
    for line in javap_text.splitlines():
        if line.strip() == "static {};":
            inside = True
            continue
        if inside:
            m = OFFSET.match(line)
            if m:
                last = int(m.group(1))
            elif line.strip() and not line.strip().startswith(("Code:", "//")) and last is not None and not line.startswith("      "):
                break
    return last


def javap_bin():
    home = os.environ.get("JAVA_HOME")
    if home and os.path.exists(os.path.join(home, "bin", "javap")):
        return os.path.join(home, "bin", "javap")
    return shutil.which("javap")


def check(dirs, limit):
    jp = javap_bin()
    if not jp:
        print("check_static_init: no javap (install a JDK or set JAVA_HOME)")
        return 2
    files = []
    for d in dirs:
        if not os.path.isdir(d):
            print(f"check_static_init: no compiled classes at {d} (run scripts/shared_harness/run.sh first, or give --classes)")
            return 2
        for base, _, names in os.walk(d):
            # A static initializer of more than the limit needs a class file at least that big: only those are read.
            files += [os.path.join(base, n) for n in names if n.endswith(".class") and os.path.getsize(os.path.join(base, n)) > limit]
    worst = []
    bad = []
    for f in sorted(files):
        out = subprocess.run([jp, "-c", "-p", f], capture_output=True, text=True, encoding="utf-8", errors="replace")
        if out.returncode != 0:
            print(f"check_static_init: javap failed on {f}: {out.stderr.strip()[:200]}")
            return 2
        end = clinit_end(out.stdout)
        if end is None:
            continue
        worst.append((end, os.path.basename(f)))
        if end > limit:
            bad.append((end, f))
    for end, f in bad:
        print(f"FAIL: the static initializer of {f} ends at offset {end}, past {limit} (the JVM's limit is 65535): make its word "
              f"lists `by lazy` or move them to a holder object")
    worst.sort(reverse=True)
    top = ", ".join(f"{n} {e}" for e, n in worst[:3]) or "none over the size filter"
    print(f"check_static_init: {len(files)} large classes read; largest static initializers: {top}; limit {limit}")
    return 1 if bad else 0


PLANTED = """Compiled from "X.kt"
public final class X {
  public static final X INSTANCE;
  static {};
    Code:
       0: new           #2                  // class X
       3: dup
    %s
   %d: return
}
"""


def self_test():
    fails = 0
    small = PLANTED % ("", 100)
    big = PLANTED % ("", 60001)
    edge = PLANTED % ("", 60000)
    none = "public final class Y {\n  public void f();\n    Code:\n       0: return\n}\n"
    two = PLANTED % ("", 120) + "\n  public static void g();\n    Code:\n       0: nop\n   70000: return\n"
    for name, text, want in (("small", small, 100), ("past the limit", big, 60001), ("at the limit", edge, 60000),
                             ("no static initializer", none, None), ("a later method is not the initializer", two, 120)):
        got = clinit_end(text)
        if got != want:
            print(f"self-test FAIL: {name}: read {got}, want {want}")
            fails += 1
    if not (clinit_end(big) > LIMIT and not clinit_end(edge) > LIMIT):
        print("self-test FAIL: the limit does not part 60000 from 60001")
        fails += 1
    print("check_static_init self-test: " + ("OK" if not fails else f"{fails} failed"))
    return 1 if fails else 0


def main(argv):
    if "--self-test" in argv:
        return self_test()
    limit = LIMIT
    dirs = []
    i = 0
    while i < len(argv):
        if argv[i] == "--classes":
            dirs.append(argv[i + 1]); i += 2
        elif argv[i] == "--limit":
            limit = int(argv[i + 1]); i += 2
        else:
            print(f"check_static_init: unknown argument {argv[i]}"); return 2
    return check(dirs or DEFAULT_DIRS, limit)


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
