#!/usr/bin/env python3
"""Separate versions of Hudhud's model, guards and parser (C11, docs/versioning-plan-30nov2026.md section 2).

    python3 -I scripts/hudhud_version_parts.py            # print  group<TAB>sha256<TAB>file_count  for every group
    python3 -I scripts/hudhud_version_parts.py --check    # fail when the list and the repository disagree

The list is docs/hudhud-version-parts.tsv (part_group, path; # comment lines allowed). A group's version is the SHA-256 over its
files in sorted path order, each as  path + NUL + content + NUL  (so renaming a file moves the id as well as editing it).
--check fails when a listed path is missing, a path is listed twice, a group name is unknown, one of the three versioned groups
(model, guards, parser) is empty, or a Hudhud*.kt / Voice*.kt / Answer*.kt / StrictWords*.kt file of a shared/src/*Main source set is in no group (a file may be in SEVERAL groups: a change to it then moves each of their ids).
Test source sets (shared/src/*Test) are not parts. --root and --list exist for the tests; nothing outside the root is read.
"""
import argparse
import hashlib
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
LIST = "docs/hudhud-version-parts.tsv"
VERSIONED = ("model", "guards", "parser")
GROUPS = VERSIONED + ("unversioned",)
SCAN_DIRS = "shared/src/*Main"
SCAN_PATTERNS = ("Hudhud*.kt", "Voice*.kt", "Answer*.kt", "StrictWords*.kt")


def read_list(list_path):
    """[(group, path)] in file order; raises ValueError on a malformed file."""
    rows, header = [], False
    for n, line in enumerate(Path(list_path).read_text(encoding="utf-8").splitlines(), 1):
        if not line.strip() or line.startswith("#"):
            continue
        cols = line.split("\t")
        if not header:
            if cols != ["part_group", "path"]:
                raise ValueError(f"{list_path}:{n}: the first line must be the header 'part_group<TAB>path'")
            header = True
            continue
        if len(cols) != 2 or not cols[0].strip() or not cols[1].strip():
            raise ValueError(f"{list_path}:{n}: expected 'part_group<TAB>path', got {line!r}")
        rows.append((cols[0].strip(), cols[1].strip()))
    if not header:
        raise ValueError(f"{list_path}: no header line")
    return rows


def group_hash(root, paths):
    h = hashlib.sha256()
    for p in sorted(paths):
        h.update(p.encode("utf-8") + b"\0" + (Path(root) / p).read_bytes() + b"\0")
    return h.hexdigest()


def scan(root):
    """Every Hudhud*.kt / Voice*.kt of a shared/src/*Main source set, as sorted repository-relative paths."""
    found = set()
    for d in Path(root).glob(SCAN_DIRS):
        for pat in SCAN_PATTERNS:
            for f in d.rglob(pat):
                if f.is_file():
                    found.add(f.relative_to(root).as_posix())
    return sorted(found)


def problems(root, rows):
    out, seen, seen_pairs = [], {}, set()
    for g, p in rows:
        if g not in GROUPS:
            out.append(f"unknown group {g!r} for {p} (allowed: {', '.join(GROUPS)})")
        if (g, p) in seen_pairs:
            out.append(f"{p} is listed twice in group {g}")
        seen_pairs.add((g, p))
        seen.setdefault(p, g)
        if not (Path(root) / p).is_file():
            out.append(f"{p} ({g}) does not exist")
    for g in VERSIONED:
        if not any(gg == g for gg, _ in rows):
            out.append(f"group {g} has no file")
    for p in scan(root):
        if p not in seen:
            out.append(f"{p} is in no group (add it to {LIST})")
    return out


def main(argv):
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--check", action="store_true", help="fail when the list and the repository disagree")
    ap.add_argument("--root", default=str(ROOT), help="repository root (tests)")
    ap.add_argument("--list", default=None, help=f"list file (default ROOT/{LIST})")
    a = ap.parse_args(argv)
    root = Path(a.root)
    try:
        rows = read_list(a.list or root / LIST)
    except (OSError, ValueError) as e:
        print(f"hudhud_version_parts: {e}", file=sys.stderr)
        return 2
    bad = problems(root, rows)
    if a.check:
        for b in bad:
            print(f"FAIL {b}")
        if bad:
            return 1
        print(f"OK: {len(rows)} files in {len({g for g, _ in rows})} groups; every Hudhud*.kt / Voice*.kt of the shared main source sets is listed")
        return 0
    if bad:
        for b in bad:
            print(f"FAIL {b}", file=sys.stderr)
        return 1
    for g in GROUPS:
        paths = [p for gg, p in rows if gg == g]
        if paths:
            print(f"{g}\t{group_hash(root, paths)}\t{len(paths)}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
