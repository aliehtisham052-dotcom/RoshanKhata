#!/usr/bin/env python3
"""Check that every function named in docs/engine-map.md still exists in its file.

Reads the '### File.kt' sections and their table rows (| `name` | line | ...) and greps the
file for a declaration of that name. Exits 1 with the missing names otherwise.
Not wired into CI on purpose.
"""
import os, re, sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DATA = os.path.join(ROOT, "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data")
MAP = os.path.join(ROOT, "docs/engine-map.md")

section = None
wanted = {}
for line in open(MAP, encoding="utf8"):
    m = re.match(r"###\s+(\S+\.kt)\b", line)
    if m:
        section = m.group(1)
        continue
    m = re.match(r"\|\s*`([A-Za-z_]\w*)`\s*\|", line)
    if m and section:
        wanted.setdefault(section, []).append(m.group(1))

missing, total = [], 0
for fname, names in wanted.items():
    path = os.path.join(DATA, fname)
    if not os.path.exists(path):
        missing.append("%s (file missing)" % fname)
        continue
    text = open(path, encoding="utf8").read()
    for n in names:
        total += 1
        pat = r"\b(?:fun|object|class|interface|val|var)\s+(?:<[^>]*>\s*)?(?:[\w.<>?]+\.)?%s\b" % re.escape(n)
        if not re.search(pat, text):
            missing.append("%s: %s" % (fname, n))

if missing:
    print("engine-map.md names not found (%d of %d):" % (len(missing), total))
    print("\n".join(missing))
    sys.exit(1)
print("engine-map ok: %d names in %d files" % (total, len(wanted)))
