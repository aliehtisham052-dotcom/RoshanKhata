#!/usr/bin/env python3
"""A public function must not name an internal type (BC-503).

Kotlin refuses it at compile time ("'public' function exposes its 'internal' parameter type"), but the shared JVM
harness compiles only :shared, so a break in :app is seen by CI alone: the M2 poster work (0d1a502) put
`fun upload(engine, cube: KtxCube)` on a public object while KtxCube was internal, and every build, keyboard and
instrumented job failed for a day. This reads each Gradle module's main sources, collects its internal top-level types
and fails when a `fun`/`val`/`var` signature that is not internal/private/protected, inside a top-level declaration that
is not internal/private either, names one of them in its parameters, receiver or return type.

Heuristic by lines (no Kotlin parser; only direct members, four spaces in, of a top-level class/object/interface): signatures are read up to the first `{`, `=` or end of line. A false alarm is
silenced by making the declaration internal, which is the fix the compiler asks for anyway.
Usage: check_visibility.py [--root DIR] | --self-test      Exit 0 fine, 1 exposures found.
"""
import argparse
import os
import re
import sys
import tempfile

TYPE = re.compile(r"^(?:@\w+(?:\([^)]*\))?\s+)*internal\s+(?:(?:data|sealed|enum|abstract|open|inline|value|fun|annotation)\s+)*"
                  r"(?:class|object|interface|typealias)\s+(\w+)")
TOP = re.compile(r"^(?:@\w+(?:\([^)]*\))?\s+)*((?:\w+\s+)*)(class|object|interface|fun|val|var|typealias)\b")
MEMBER = re.compile(r"^\s+((?:\w+\s+)*)(fun|val|var)\s+(?:<[^>]*>\s*)?([\w.<>?, ]*?)\s*[(:=]")
ANY_DECL = re.compile(r"^\s*(?:@\w+(?:\([^)]*\))?\s+)*(?:(?:public|private|protected|data|sealed|enum|abstract|open|inline|value|fun|annotation|inner)\s+)*"
                      r"(?:class|object|interface|typealias)\s+(\w+)")
HIDING = ("internal", "private", "protected")


def modules(root):
    for base, dirs, files in os.walk(root):
        dirs[:] = [d for d in dirs if d not in (".git", "build", ".gradle", "node_modules")]
        parts = base.replace("\\", "/").split("/")
        if "src" in parts and any(p.endswith("Main") or p == "main" for p in parts[parts.index("src") + 1:parts.index("src") + 2]):
            yield base, files


def scan(root):
    by_module = {}
    for base, files in modules(root):
        rel = os.path.relpath(base, root).replace("\\", "/")
        mod = rel.split("/src/")[0]
        for f in files:
            if f.endswith(".kt"):
                by_module.setdefault(mod, []).append(os.path.join(base, f))
    found = []
    for mod, paths in by_module.items():
        internal = set()
        other = set()
        texts = {}
        for p in paths:
            with open(p, encoding="utf-8") as fh:
                texts[p] = fh.read().split("\n")
            for line in texts[p]:
                m = TYPE.match(line)
                if m:
                    internal.add(m.group(1))
                else:
                    d = ANY_DECL.match(line)
                    if d:
                        other.add(d.group(1))
        internal -= other  # a name also declared elsewhere (nested, other visibility) is ambiguous: not guessed
        if not internal:
            continue
        pattern = re.compile(r"(?<![.\w])(" + "|".join(sorted(map(re.escape, internal))) + r")\b")
        for p, lines in texts.items():
            hidden_top = False
            top_kind = ""
            for i, line in enumerate(lines, 1):
                if line.startswith(" ") or not line.strip() or line.lstrip().startswith(("//", "*", "/*", "}")):
                    pass
                else:
                    t = TOP.match(line)
                    if t:
                        hidden_top = any(w in t.group(1).split() for w in HIDING)
                        top_kind = t.group(2)
                        sig = line
                        if not hidden_top and t.group(2) in ("fun", "val", "var"):
                            cut = re.split(r"[{=]", sig, maxsplit=1)[0]
                            if pattern.search(cut):
                                found.append((p, i, pattern.search(cut).group(1), line.strip()))
                        continue
                if hidden_top or top_kind not in ("class", "object", "interface"):
                    continue
                if len(line) - len(line.lstrip()) != 4:
                    continue  # direct members only: a nested class may be private, a local val is not a member
                m = MEMBER.match(line)
                if m and not any(w in m.group(1).split() for w in HIDING) and "override" not in m.group(1).split():
                    cut = re.split(r"\{|\s=\s", line, maxsplit=1)[0]
                    hit = pattern.search(cut)
                    if hit:
                        found.append((p, i, hit.group(1), line.strip()))
    return found


def run(root):
    found = scan(root)
    for p, i, name, text in found:
        print(f"{os.path.relpath(p, root)}:{i}: public signature names internal '{name}': {text}")
    if found:
        print(f"{len(found)} exposure(s): make the declaration internal (or the type public).")
        return 1
    print("check_visibility: no public signature names an internal type.")
    return 0


def self_test():
    with tempfile.TemporaryDirectory() as d:
        def put(name, text):
            path = os.path.join(d, "app/src/main/java/x", name)
            os.makedirs(os.path.dirname(path), exist_ok=True)
            with open(path, "w", encoding="utf-8") as fh:
                fh.write(text)
        put("Cube.kt", "package x\n\ninternal class Cube(val n: Int)\n")
        put("Bad.kt", "package x\n\nobject Bad {\n    fun up(c: Cube): Int = c.n\n}\n")
        assert [f[1] for f in scan(d)] == [4], scan(d)
        put("Bad.kt", "package x\n\nobject Bad {\n    internal fun up(c: Cube): Int = c.n\n    private fun q(c: Cube) = c\n}\n")
        assert scan(d) == [], scan(d)
        put("Bad.kt", "package x\n\ninternal object Bad {\n    fun up(c: Cube): Int = c.n\n}\n")
        assert scan(d) == [], scan(d)
        put("Bad.kt", "package x\n\nfun top(c: Cube): Int = c.n\n")
        assert [f[1] for f in scan(d)] == [3], scan(d)
        put("Bad.kt", "package x\n\nobject Bad {\n    fun read(bytes: ByteArray): Int = 1\n}\n")
        assert scan(d) == [], scan(d)
    print("check_visibility self-test OK")
    return 0


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("--root", default=".")
    ap.add_argument("--self-test", action="store_true")
    a = ap.parse_args()
    sys.exit(self_test() if a.self_test else run(a.root))
