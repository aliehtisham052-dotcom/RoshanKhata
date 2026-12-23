#!/usr/bin/env python3
"""The proof that a file was audited, so that it is not paid for twice (the owner, 23 Dec 2026).

docs/audit-ledger.tsv holds one row per source file: the exact content that was audited (its git blob), when, how deep, by whom, what it
guarantees and how that was proved. A file counts as audited only while its content is still the same; a changed file falls back by itself.

  python3 scripts/audit_ledger.py --status              how much is proved, changed since, or never read; the changed and unread files by size
  python3 scripts/audit_ledger.py --todo [text]         the files still to read (path holds text), biggest first
  python3 scripts/audit_ledger.py --tick FILE LEVEL WHO "guarantee" "proof" ["not proved"]
  python3 scripts/audit_ledger.py --check               fails on a broken ledger (a file that is gone, a full tick without a proof)

LEVEL: full = read whole and proved (a test run, a script, an own calculation or a real picture); named = an older audit speaks of it, no more.
"""
import datetime, pathlib, subprocess, sys
ROOT = pathlib.Path(__file__).resolve().parent.parent
LEDGER = ROOT / "docs/audit-ledger.tsv"
HEAD = ["file", "blob", "date", "level", "who", "guarantee", "proof", "not_proved"]
AREAS = ("app/src/main/", "shared/src/", "desktop/src/main/", "cloud/worker/", "web/", "supabase/")
KINDS = (".kt", ".xml", ".php", ".ts", ".js", ".html")

def git(*a): return subprocess.run(["git", *a], cwd=ROOT, capture_output=True, text=True, check=True).stdout

def sources():
    """{path: blob} of the sources as they stand in the working tree."""
    names = [n for n in git("ls-files").split("\n") if n.startswith(AREAS) and n.endswith(KINDS) and "Test/" not in n and "/res/drawable" not in n and (ROOT / n).is_file()]
    blobs = subprocess.run(["git", "hash-object", "--stdin-paths"], cwd=ROOT, input="\n".join(names), capture_output=True, text=True, check=True).stdout.split()
    return dict(zip(names, blobs))

def read():
    if not LEDGER.is_file(): return {}
    out = {}
    for line in LEDGER.read_text(encoding="utf-8").rstrip("\n").split("\n")[1:]:
        c = line.split("\t"); out[c[0]] = dict(zip(HEAD, c + [""] * (len(HEAD) - len(c))))
    return out

def write(rows):
    LEDGER.write_text("\n".join(["\t".join(HEAD)] + ["\t".join(rows[k][h].replace("\t", " ").replace("\n", " ") for h in HEAD) for k in sorted(rows)]) + "\n", encoding="utf-8")

def state(rows, src):
    """{path: 'full' | 'named' | 'changed' | 'never'}"""
    return {p: ("never" if p not in rows else "changed" if rows[p]["blob"] != b else rows[p]["level"]) for p, b in src.items()}

def lines(p): return (ROOT / p).read_text(encoding="utf-8", errors="ignore").count("\n")

def main(a):
    rows, src = read(), sources()
    if a[:1] == ["--tick"] and len(a) >= 6:
        p, level, who, guarantee, proof = a[1:6]
        if p not in src or level not in ("full", "named") or level == "full" and not (guarantee.strip() and proof.strip()):
            print("not ticked: the file must exist, and a full tick needs what it guarantees and how that was proved"); return 1
        rows[p] = dict(file=p, blob=src[p], date=datetime.date.today().isoformat(), level=level, who=who, guarantee=guarantee, proof=proof, not_proved=a[6] if len(a) > 6 else "")
        write(rows); print(f"ticked {p} ({level})"); return 0
    st = state(rows, src)
    if a[:1] == ["--check"]:
        bad = [f"{p}: no such file" for p in rows if not (ROOT / p).is_file()] + [f"{p}: a full tick without a proof" for p, r in rows.items() if r["level"] == "full" and not r["proof"].strip()]
        print("\n".join(bad) or f"audit ledger OK: {len(rows)} rows"); return int(bool(bad))
    if a[:1] == ["--todo"]:
        for p in sorted((p for p, s in st.items() if s != "full" and (len(a) < 2 or a[1] in p)), key=lambda p: -lines(p)): print(f"{lines(p)}\t{st[p]}\t{p}")
        return 0
    for s, word in (("full", "read whole and proved"), ("named", "named by an older audit, not proved here"), ("changed", "changed since it was audited"), ("never", "in no audit")):
        ps = [p for p, v in st.items() if v == s]; print(f"{len(ps):5} files {sum(map(lines, ps)):8} lines  {word}")
    return 0

if __name__ == "__main__": sys.exit(main(sys.argv[1:]))
