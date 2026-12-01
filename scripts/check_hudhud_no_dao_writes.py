#!/usr/bin/env python3
"""Hudhud's answer layer never writes to the database: a static guard, no Gradle, standard library only.

Why this exists (independent review, 1 Dec 2026): the Kotlin test only walks the READ paths of AnswerBook and
HudhudDialogue, so a developer could add a DAO write inside either and the sentence test might not notice. This check
looks at the source instead, in seconds, on every push (scripts/check_hudhud_readonly.py is the broader sibling: it also
covers sends, raw SQL and settings; this one is the narrow, self-contained, self-tested proof of the database rule and
shares no code with it, so one cannot weaken the other).

What it does:

  1. Derives the write-capable DAO methods by itself from every `@Dao` interface (or abstract class) in the repository
     (today only shared/.../data/KhataDao.kt): a method annotated @Insert, @Update, @Delete, @Upsert or @RawQuery
     (a raw query can run anything, so it counts), or a @Query whose SQL starts with INSERT / UPDATE / DELETE / REPLACE
     (a WITH ... INSERT/UPDATE/DELETE/REPLACE INTO statement too; SQL read from "..." + "..." and from raw strings; a
     @Query whose SQL it cannot read counts as a write, the safe side), PLUS every method with a body (a `@Transaction`
     open fun, or any other) that calls a write method, followed through to the end (a wrapper of a wrapper is a write).
  2. Scans the answer layer: every Kotlin file under shared/, app/ and desktop/ (production source sets only, any
     `*Test` / `test` / `androidTest` directory is left out) whose name starts with "Hudhud" or "Answer" (AnswerBook*.kt and
     HudhudDialogue.kt among them), minus the explicit EXCLUDED list below. Comments and string literals are blanked
     first (line numbers kept), so a write named in a doc comment or in a string is not a call.
  3. Flags, by file:line and method name, every call `<anything>.<writeMethod>(` (the receiver may be a field, a
     `db.khataDao()` call, a local alias: every receiver counts, so renaming `dao` to `d` hides nothing; only the maths
     receivers Math., StrictMath., kotlin.math. are let go) and every bare `<writeMethod>(` call, except where the same
     file DECLARES a function of that name (then the bare name is its own function, not the DAO's).

Exit codes: 0 clean, 1 violation(s), 2 usage or internal problem. Output is ids only (file:line and the method name, never
a source line); an unexpected exception is named by its TYPE only.

    python3 -I scripts/check_hudhud_no_dao_writes.py            # the repository this file sits in
    python3 -I scripts/check_hudhud_no_dao_writes.py --root DIR # another tree (the self-test's temporary copies)

Self-test: python3 -I scripts/test_check_hudhud_no_dao_writes.py
"""
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent

# Source sets walked, relative to the repository root. A file counts only when it sits under one of these AND under a
# `src/<set>` directory that is not a test directory.
SCAN_MODULES = ("shared", "app", "desktop")

# The UI files that may legitimately save AFTER the owner presses Save are listed here, by repository-relative path, each
# with the reason (never by name pattern, never AnswerBook*.kt or HudhudDialogue.kt: the test pins that). Read in review.
# Found by reading every Hudhud*/Answer* production file on 1 Dec 2026: none of them calls a DAO write (the screens that
# save are not named Hudhud*/Answer*: they hold the owner's own form and call the DAO there), so the list is EMPTY, which
# is the goal. Add an entry only with the reason written here, and only for a file that is pure UI.
EXCLUDED = {
    # "path/relative/to/root.kt": "why this file may write, in one sentence",
}

# Names the DAO and a maths function can share: a call on one of these receivers is the maths.
MATH_RECEIVERS = ("StrictMath", "Math", "kotlin.math", "math")

WRITE_ANNOTATIONS = {"Insert", "Update", "Delete", "Upsert", "RawQuery"}
WRITE_SQL_FIRST = {"INSERT", "UPDATE", "DELETE", "REPLACE"}
WRITE_SQL_ANYWHERE = re.compile(
    r"\b(?:INSERT\s+(?:OR\s+\w+\s+)?INTO|UPDATE\s+(?:OR\s+\w+\s+)?\w+\s+SET|DELETE\s+FROM|REPLACE\s+INTO)\b", re.I)

# Floors, so that a moved folder or a changed DAO makes the check say so (exit 2) instead of passing on nothing.
MIN_WRITES = 50
MIN_FILES = 15


# ---------------------------------------------------------------------------------------------------------- lexing


def lex(text, blank_strings):
    """The text with comments blanked (and string literals too when blank_strings), newlines and offsets kept.

    Handles nested block comments, raw strings, char literals and `${...}` templates (the code inside a template
    stays, the literal text around it goes)."""
    n = len(text)
    out = list(text)

    def blank(a, b):
        for k in range(a, min(b, n)):
            if out[k] != "\n":
                out[k] = " "

    def scan_string(i):
        raw = text.startswith('"""', i)
        start = seg = i
        i += 3 if raw else 1
        while i < n:
            c = text[i]
            if raw:
                if text.startswith('"""', i):
                    i += 3
                    while i < n and text[i] == '"':  # a run of quotes closes at its last three
                        i += 1
                    break
            else:
                if c == '"':
                    i += 1
                    break
                if c == "\n":  # a regular string never spans a line: stop, do not eat the file
                    break
                if c == "\\":
                    i += 2
                    continue
            if c == "$" and text.startswith("{", i + 1):
                if blank_strings:
                    blank(seg, i + 2)
                j = scan_code(i + 2, True)
                seg = j
                i = j + 1
                continue
            i += 1
        if blank_strings:
            blank(seg, i)
        return i

    def scan_code(i, in_template):
        depth = 0
        while i < n:
            c = text[i]
            if text.startswith("//", i):
                j = text.find("\n", i)
                j = n if j < 0 else j
                blank(i, j)
                i = j
            elif text.startswith("/*", i):
                j, level = i + 2, 1
                while j < n and level:
                    if text.startswith("/*", j):
                        level += 1
                        j += 2
                    elif text.startswith("*/", j):
                        level -= 1
                        j += 2
                    else:
                        j += 1
                blank(i, j)
                i = j
            elif c == '"':
                i = scan_string(i)
            elif c == "'":
                j = i + 2
                if i + 1 < n and text[i + 1] == "\\":
                    j = text.find("'", i + 2)
                    j = -1 if j < 0 or j - i > 12 else j
                    j = j + 1 if j >= 0 else -1
                elif i + 2 < n and text[i + 2] == "'":
                    j = i + 3
                else:
                    j = -1
                if j > 0:
                    if blank_strings:
                        blank(i, j)
                    i = j
                else:
                    i += 1
            elif c == "{":
                depth += 1
                i += 1
            elif c == "}":
                if in_template and depth == 0:
                    return i
                depth -= 1
                i += 1
            else:
                i += 1
        return i

    scan_code(0, False)
    return "".join(out)


def match_close(text, i, open_c, close_c):
    """Index of the bracket closing the one at text[i] (blanked text), or -1."""
    depth = 0
    for k in range(i, len(text)):
        c = text[k]
        if c == open_c:
            depth += 1
        elif c == close_c:
            depth -= 1
            if depth == 0:
                return k
    return -1


# ---------------------------------------------------------------------------------------------------- DAO writes

FUN_RE = re.compile(r"\bfun\b\s*(?:<[^>]*>\s*)?(?:[\w.<>?]+\.)?(\w+)\s*\(")
ANN_RE = re.compile(r"@(?:\w+:)?(\w+)")
DAO_RE = re.compile(r"@Dao\b[^{]*?\b(?:interface|abstract\s+class)\s+(\w+)[^{]*\{", re.S)


def sql_of(arg_text):
    """The SQL of a @Query argument: its string literals, joined in order. None when there is no literal to read."""
    pieces = re.findall(r'"""(.*?)"""|"((?:[^"\\\n]|\\.)*)"', arg_text, re.S)
    if not pieces:
        return None
    return "".join(a or b for a, b in pieces)


def is_write_sql(sql):
    if sql is None:
        return True  # unreadable: the safe side
    s = sql.strip()
    while s.startswith("--") or s.startswith("/*"):  # leading SQL comments
        s = re.sub(r"^(--[^\n]*|/\*.*?\*/)\s*", "", s, flags=re.S)
    first = re.match(r"\w+", s)
    first = first.group(0).upper() if first else ""
    if first in WRITE_SQL_FIRST:
        return True
    if first == "WITH":
        return bool(WRITE_SQL_ANYWHERE.search(s))
    return False


def dao_methods(text):
    """(direct, bodies) from one source text: direct = {name: why} write methods by annotation or SQL; bodies = {name: blanked body}."""
    keep = lex(text, False)   # strings kept: the SQL is read from here
    blank = lex(text, True)   # strings and comments blanked: the structure is read from here (same offsets)
    direct, bodies = {}, {}
    for dm in DAO_RE.finditer(blank):
        b0 = dm.end() - 1
        b1 = match_close(blank, b0, "{", "}")
        if b1 < 0:
            continue
        body = blank[b0 + 1:b1]
        # brace depth at each offset of the interface body, so only the interface's own members count
        depth_at, d = [], 0
        for c in body:
            depth_at.append(d)
            d += (c == "{") - (c == "}")
        prev_end = 0
        for fm in FUN_RE.finditer(body):
            if depth_at[fm.start()] != 0 or fm.start() < prev_end:
                continue
            name = fm.group(1)
            p0 = fm.end() - 1
            p1 = match_close(body, p0, "(", ")")
            if p1 < 0:
                continue
            # the members' annotations sit between the previous member's end and this `fun`
            seg_a, seg_b = prev_end, fm.start()
            seg = body[seg_a:seg_b]
            write = False
            for am in ANN_RE.finditer(seg):
                ann = am.group(1)
                k = am.end()
                while k < len(seg) and seg[k] in " \t":
                    k += 1
                arg = ""
                if k < len(seg) and seg[k] == "(":
                    e = match_close(seg, k, "(", ")")
                    if e > 0:
                        arg = keep[b0 + 1 + seg_a + k:b0 + 1 + seg_a + e + 1]
                if ann in WRITE_ANNOTATIONS:
                    write = True
                elif ann == "Query" and is_write_sql(sql_of(arg)):
                    write = True
            if write:
                direct[name] = True
            # where this member ends: its `{...}` body, or the `=` of an expression body, or the signature
            j = p1 + 1
            while j < len(body) and body[j] not in "{=\n":
                j += 1
            if j < len(body) and body[j] == "{":
                e = match_close(body, j, "{", "}")
                e = len(body) - 1 if e < 0 else e
                bodies.setdefault(name, "")
                bodies[name] += " " + body[j:e + 1]
                prev_end = e + 1
            elif j < len(body) and body[j] == "=":
                nxt = FUN_RE.search(body, j)
                e = nxt.start() if nxt else len(body)
                bodies.setdefault(name, "")
                bodies[name] += " " + body[j:e]
                prev_end = j + 1
            else:
                prev_end = j
    return direct, bodies


def find_dao_files(root):
    found = []
    for mod in SCAN_MODULES + ("cloud", "store", "web"):
        base = root / mod
        if not base.is_dir():
            continue
        for p in sorted(base.rglob("*.kt")):
            if "build" in p.relative_to(root).parts:
                continue
            try:
                if re.search(r"@Dao\b", p.read_text(errors="replace")):
                    found.append(p)
            except OSError:
                continue
    return found


def write_methods(root):
    """(writes, dao_files): the set of write-capable method names over every @Dao in the tree, transitive wrappers included."""
    direct, bodies, files = {}, {}, find_dao_files(root)
    for p in files:
        d, b = dao_methods(p.read_text(errors="replace"))
        direct.update(d)
        for k, v in b.items():
            bodies[k] = bodies.get(k, "") + v
    writes = set(direct)
    changed = True
    while changed:
        changed = False
        for name, body in bodies.items():
            if name in writes:
                continue
            if any(re.search(r"(?<![\w$])" + re.escape(w) + r"\s*\(", body) for w in writes):
                writes.add(name)
                changed = True
    return writes, files


# ----------------------------------------------------------------------------------------------------- scanning


def is_test_dir(parts):
    return any(p.lower() == "test" or p.lower().endswith("test") or p.lower() == "tests" for p in parts)


def answer_layer_files(root):
    """(scanned, excluded, skipped_tests) lists of paths."""
    scanned, excluded, skipped = [], [], []
    for mod in SCAN_MODULES:
        base = root / mod
        if not base.is_dir():
            continue
        for p in sorted(base.rglob("*.kt")):
            rel = p.relative_to(root)
            if "build" in rel.parts or not (p.name.startswith("Hudhud") or p.name.startswith("Answer")):
                continue
            if is_test_dir(rel.parts[1:-1]):
                skipped.append(p)
            elif rel.as_posix() in EXCLUDED:
                excluded.append(p)
            else:
                scanned.append(p)
    return scanned, excluded, skipped


def call_sites(code, names, local_funs):
    """[(offset, name)] of every DAO-write call in blanked code (see the module docstring for what counts)."""
    if not names:
        return []
    alt = "|".join(sorted((re.escape(n) for n in names), key=len, reverse=True))
    pat = re.compile(r"(?<![\w$])(" + alt + r")\s*\(")
    found = []
    for m in pat.finditer(code):
        name, start = m.group(1), m.start()
        before = code[max(0, start - 160):start]
        # a declaration `fun name(` or `fun Receiver.name(` is not a call
        if re.search(r"\bfun\s+(?:<[^>]*>\s*)?(?:[\w.<>?,\s]+\.)?$", before):
            continue
        stripped = before.rstrip()
        if stripped.endswith("."):
            recv = re.search(r"([\w.]*?)\s*\??\.$", stripped)
            recv_text = recv.group(1) if recv else ""
            if recv_text in MATH_RECEIVERS or recv_text.endswith(".math"):
                continue
            found.append((start, name))
        elif name in local_funs:
            continue  # the file's own function of that name
        else:
            found.append((start, name))
    return found


def declared_funs(code, names):
    return {n for n in names if re.search(r"\bfun\s+(?:<[^>]*>\s*)?(?:[\w.<>?,\s]+\.)?" + re.escape(n) + r"\s*\(", code)}


def scan_file(path, writes):
    """[(line, name)] violations in one file."""
    code = lex(path.read_text(errors="replace"), True)
    sites = call_sites(code, writes, declared_funs(code, writes))
    return [(code.count("\n", 0, off) + 1, name) for off, name in sites]


def run(root, min_writes=MIN_WRITES, min_files=MIN_FILES, out=print):
    """The whole check. Returns the exit code (0 clean, 1 violations, 2 problem)."""
    root = pathlib.Path(root)
    for rel in EXCLUDED:
        if pathlib.PurePosixPath(rel).name.startswith(("AnswerBook", "HudhudDialogue")):
            out(f"check_hudhud_no_dao_writes: the exclusion list holds {pathlib.PurePosixPath(rel).name}, which may never be excluded; exit 2")
            return 2
    writes, dao_files = write_methods(root)
    if not dao_files or len(writes) < min_writes:
        out(f"check_hudhud_no_dao_writes: only {len(writes)} write methods found in {len(dao_files)} DAO file(s): the DAO moved or its "
            f"shape changed, read this script; exit 2")
        return 2
    scanned, excluded, skipped = answer_layer_files(root)
    if len(scanned) < min_files:
        out(f"check_hudhud_no_dao_writes: only {len(scanned)} answer-layer files found: the folders moved, update SCAN_MODULES; exit 2")
        return 2
    names = {p.name for p in scanned}
    if "AnswerBook.kt" not in names or "HudhudDialogue.kt" not in names:
        out("check_hudhud_no_dao_writes: AnswerBook.kt or HudhudDialogue.kt is not among the scanned files; exit 2")
        return 2
    problems = []
    for p in scanned:
        for line, name in scan_file(p, writes):
            problems.append((p.relative_to(root).as_posix(), line, name))
    summary = (f"write methods found={len(writes)} files scanned={len(scanned)} files excluded={len(excluded)} "
               f"test files skipped={len(skipped)} violations={len(problems)}")
    if problems:
        out("Hudhud's answer layer must never write to the database. Calls of a DAO write (file:line method):")
        for rel, line, name in problems:
            out(f"  {rel}:{line} {name}")
        out("check_hudhud_no_dao_writes: " + summary + "; exit 1")
        return 1
    out("check_hudhud_no_dao_writes: " + summary + "; OK")
    return 0


def main(argv):
    root = ROOT
    args = list(argv)
    if args:
        if len(args) == 2 and args[0] == "--root":
            root = pathlib.Path(args[1])
        else:
            print("usage: check_hudhud_no_dao_writes.py [--root DIR]; exit 2")
            return 2
    return run(root)


def guarded_main(argv):
    """main, with an unexpected exception said by its TYPE only and exit 2 (its message may hold a path or source text)."""
    try:
        return main(argv)
    except Exception as exc:  # noqa: BLE001 (the one place every unexpected failure is caught)
        print(f"check_hudhud_no_dao_writes: stopped by an unexpected {type(exc).__name__} (its message is not printed); exit 2")
        return 2


if __name__ == "__main__":
    sys.exit(guarded_main(sys.argv[1:]))
