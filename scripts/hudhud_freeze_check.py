#!/usr/bin/env python3
"""The G0 freeze hashes as a file a program can hold the tree to (T1, 4 Dec 2026).

docs/g0-freeze-30nov2026.md sections 1-2 and 5 list the hashes G0 freezes (the engine's 30 Hudhud*.kt files as one digest, the
twelve files that decide money side, amount, person and ACCEPT/CLARIFY, sense.bin, the data manifest, the rights register, the
decision log and the overlap list) and the shell lines that make them. Until now they were only text in a doc: nothing failed
when the engine moved on (it did: 9c00d98b... at 7eeb7da and 1ddb356, another digest at b0c299e). This program writes them to a
TSV and checks a tree against it, so "the recorded hashes match the tree" is a command with an exit code.

    python3 -I scripts/hudhud_freeze_check.py --record docs/g0-freeze-hashes.tsv [--at REV]   # write (never overwrites)
    python3 -I scripts/hudhud_freeze_check.py --check docs/g0-freeze-hashes.tsv [--at REV]    # compare
    python3 -I scripts/hudhud_freeze_check.py --check FILE --worktree                         # compare the files on disk

--at REV (default HEAD) reads every file from git's own objects at that commit (`git cat-file`), never the working tree, so
another session's uncommitted edit cannot make a clean commit fail or a dirty tree pass. --worktree reads the files on disk
instead (the owner's checkout on his PC). The engine digest is the freeze doc's `ls $D/Hudhud*.kt | xargs sha256sum | sha256sum`:
the lines "<sha256>  <path>" of every Hudhud*.kt directly in D, sorted by path in code-point order (= `LC_ALL=C ls`), hashed as one
text. VERIFIED 4 Dec 2026: it gives 9c00d98b4d3fbdff... at 7eeb7da and at 1ddb356, the freeze record's value.

Exit: 0 every row matches; 1 a row differs (each named by its path, with both hashes' first 12 characters); 2 refused (usage, a
record that is not this program's shape, a file missing at that commit, an output that exists). Nothing but paths, counts and
hashes is printed: none of these files holds a sentence the program would show, and it shows none.
"""
import argparse
import hashlib
import os
import re
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
D = "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data"
# docs/g0-freeze-30nov2026.md section 1 (record files) and section 2 (the twelve decisive files), plus sense.bin (the
# manifest's row; held here too so one command covers what G0 freezes).
FILES = ("docs/hudhud-data-manifest.tsv", "docs/hudhud-rights-register.tsv", "docs/decision-log.md",
         "scripts/hudhud_sets_overlap.tsv", "app/src/main/assets/hudhud/sense.bin") + tuple(
    f"{D}/{n}.kt" for n in ("Hudhud", "HudhudSense", "VoiceQuestion", "VoiceEntry", "HudhudBareAmount", "HudhudNameBridge",
                            "HudhudCertainty", "HudhudCoordinator", "HudhudMind", "AnswerGate", "Access", "Digits"))
DIGEST = f"{D}/Hudhud*.kt"
HEAD = ["kind", "path", "value", "note"]
HEX64 = re.compile(r"[0-9a-f]{64}")
HEX40 = re.compile(r"[0-9a-f]{40}")


class Refused(Exception):
    pass


def sha(data):
    return hashlib.sha256(data).hexdigest()


def git(root, *args):
    r = subprocess.run(["git", "-C", str(root), *args], capture_output=True)
    if r.returncode != 0:
        raise Refused(f"git {args[0]} failed (is {root} a git checkout, and is the commit there?)")
    return r.stdout


class Tree:
    """The files of one commit (git objects) or of the working tree (disk)."""

    def __init__(self, root, rev=None):
        self.root, self.rev = Path(root), rev
        self.commit = git(root, "rev-parse", "--verify", f"{rev or 'HEAD'}^{{commit}}").decode().strip()
        if not HEX40.fullmatch(self.commit):
            raise Refused("the commit could not be named")

    def read(self, path):
        if self.rev is None:
            p = self.root / path
            if p.is_symlink() or not p.is_file():
                raise Refused(f"{path}: not a plain file in the working tree")
            return p.read_bytes()
        try:
            return git(self.root, "cat-file", "blob", f"{self.commit}:{path}")
        except Refused:
            raise Refused(f"{path}: not in commit {self.commit[:12]}") from None

    def engine_files(self):
        if self.rev is None:
            names = [f"{D}/{p.name}" for p in (self.root / D).iterdir() if p.is_file() and not p.is_symlink()]
        else:
            names = git(self.root, "ls-tree", "--name-only", self.commit, f"{D}/").decode().split("\n")
        return sorted(n for n in names if re.fullmatch(re.escape(D) + r"/Hudhud[^/]*\.kt", n))


def measure(tree):
    """[(kind, path, value, note)] for every frozen item of this tree."""
    rows = [("commit", "-", tree.commit, "the commit these hashes were taken at (a later commit may match them all)")]
    for f in FILES:
        rows.append(("file", f, sha(tree.read(f)), "-"))
    names = tree.engine_files()
    text = "".join(f"{sha(tree.read(n))}  {n}\n" for n in names)
    rows.append(("digest", DIGEST, sha(text.encode()), f"{len(names)} files, LC_ALL=C order"))
    rows.append(("count", DIGEST, str(len(names)), "-"))
    return rows


def render(rows):
    return "\n".join(["# G0 freeze hashes, written by scripts/hudhud_freeze_check.py --record; check with --check",
                      "\t".join(HEAD)] + ["\t".join(r) for r in rows]) + "\n"


def read_record(path):
    p = Path(path)
    if p.is_symlink() or not p.is_file():
        raise Refused("the record is not a plain file")
    lines = [l for l in p.read_text(encoding="utf-8").split("\n") if l.strip() and not l.startswith("#")]
    if not lines or lines[0].split("\t") != HEAD:
        raise Refused("the record's first line is not its header (kind, path, value, note)")
    rows = [tuple(l.split("\t")) for l in lines[1:]]
    if any(len(r) != 4 for r in rows):
        raise Refused("a record line has another number of cells than its header")
    want = {("commit", "-")} | {("file", f) for f in FILES} | {("digest", DIGEST), ("count", DIGEST)}
    have = [(r[0], r[1]) for r in rows]
    if sorted(have) != sorted(want):
        raise Refused("the record does not hold exactly the frozen items once each (an item missing, doubled or unknown)")
    for kind, path, value, _ in rows:
        ok = {"commit": HEX40, "file": HEX64, "digest": HEX64, "count": re.compile(r"[0-9]{1,4}")}[kind].fullmatch(value)
        if not ok:
            raise Refused(f"{path}: the recorded value is not of its kind's shape")
    return rows


def check(record_rows, now_rows):
    """The lines that differ (paths and short hashes only); the commit row is reported, never a failure by itself."""
    now = {(k, p): v for k, p, v, _ in now_rows}
    diffs, notes = [], []
    for k, p, v, _ in record_rows:
        if k == "commit":
            if v != now[(k, p)]:
                notes.append(f"recorded at {v[:12]}, checked at {now[(k, p)][:12]} (the hashes decide, not the commit)")
            continue
        if v != now[(k, p)]:
            diffs.append(f"DIFFERS {k} {p}: recorded {v[:12]}, now {now[(k, p)][:12]}")
    return diffs, notes


def main(argv):
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    g = ap.add_mutually_exclusive_group(required=True)
    g.add_argument("--record", metavar="FILE")
    g.add_argument("--check", metavar="FILE")
    w = ap.add_mutually_exclusive_group()
    w.add_argument("--at", metavar="REV")
    w.add_argument("--worktree", action="store_true")
    ap.add_argument("--root", default=str(ROOT), help=argparse.SUPPRESS)   # the tests' temporary repositories
    try:
        a = ap.parse_args(argv)
    except SystemExit as e:
        return 2 if e.code else 0
    try:
        if a.record and a.worktree:
            raise Refused("--record reads a commit, never the working tree (a record must name what it was taken from)")
        tree = Tree(a.root, None if a.worktree else (a.at or "HEAD"))
        rows = measure(tree)
        if a.record:
            out = Path(a.record)
            if os.path.lexists(out):
                raise Refused("the record file exists: it is never overwritten (write a new one, then compare)")
            out.write_text(render(rows), encoding="utf-8")
            print(f"recorded {len(rows) - 1} frozen items at {tree.commit[:12]}: {out.name}")
            print("RESULT: RECORDED")
            return 0
        diffs, notes = check(read_record(a.check), rows)
        where = "the working tree" if a.worktree else f"commit {tree.commit[:12]}"
        for line in notes + diffs:
            print(line)
        if diffs:
            print(f"RESULT: DIFFERS ({len(diffs)} of {len(rows) - 1} frozen items, at {where})")
            return 1
        print(f"RESULT: MATCHES ({len(rows) - 1} frozen items, at {where})")
        return 0
    except Refused as e:
        print(f"hudhud_freeze_check: refused: {e}", file=sys.stderr)
        print("RESULT: REFUSED (exit 2)", file=sys.stderr)
        return 2
    except Exception as e:   # never a traceback
        print(f"hudhud_freeze_check: refused: internal error ({type(e).__name__})", file=sys.stderr)
        return 2


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
