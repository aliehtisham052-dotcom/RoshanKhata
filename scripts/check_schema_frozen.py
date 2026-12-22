#!/usr/bin/env python3
"""A database version that left the machine never changes again (RK-029, 22 Dec 2026).

Room names every version by an identity hash. An entity edited without raising KHATA_DB_VERSION gives a new book that
passes every test, and an app that will not open on each phone already at that version. Room writes the schema it built
into app/schemas on every build, so after a build this compares that folder with what git holds:

  - the file of the current version is checked in;
  - no checked-in file was changed by the build (or by hand).

    python3 -I scripts/check_schema_frozen.py            # after a Gradle build; without one it checks what is checked in
    python3 -I scripts/check_schema_frozen.py --self-test

When it fails, the built file is printed as gzip + base64 between markers, so a new version's file can be checked in from
the log. A change to a version that phones already have is answered with a new version, never with the new file.
"""
import base64
import gzip
import json
import pathlib
import re
import subprocess
import sys
import tempfile

ROOT = pathlib.Path(__file__).resolve().parent.parent
FOLDER = "app/schemas/com.innovation313.roshankhata.data.KhataDatabase"
VERSION_IN = "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/KhataDatabase.kt"


def git(root, *args):
    return subprocess.run(["git", *args], cwd=root, capture_output=True)


def faults_of(root):
    """([faults], [files to print])"""
    m = re.search(r"\bKHATA_DB_VERSION\s*=\s*(\d+)", (root / VERSION_IN).read_text(encoding="utf-8"))
    if not m:
        return ["KHATA_DB_VERSION is not in " + VERSION_IN], []
    now = "%s/%s.json" % (FOLDER, m.group(1))
    kept = git(root, "ls-files", "--", FOLDER).stdout.decode().split()
    faults, show = [], []
    if now not in kept:
        faults.append("%s is not checked in: phones at version %s have no record to be compared with" % (now, m.group(1)))
        show.append(now)
    for rel in kept:
        held = git(root, "show", "HEAD:" + rel)
        here = root / rel
        if not here.is_file():
            faults.append(rel + " is gone from the folder")
            continue
        text = here.read_bytes()
        try:
            says = json.loads(text)["database"]["version"]
        except (ValueError, KeyError, TypeError):
            says = None
        if str(says) != here.stem:
            faults.append("%s says version %r" % (rel, says))
        if held.returncode == 0 and held.stdout.replace(b"\r\n", b"\n") != text.replace(b"\r\n", b"\n"):
            faults.append("%s was changed: a book already at version %s would not open. Raise KHATA_DB_VERSION and "
                          "write a migration instead" % (rel, here.stem))
            show.append(rel)
    return faults, [s for s in show if (root / s).is_file()]


def self_test():
    with tempfile.TemporaryDirectory() as d:
        root = pathlib.Path(d)

        def write(rel, text):
            (root / rel).parent.mkdir(parents=True, exist_ok=True)
            (root / rel).write_text(text)

        def commit():
            git(root, "add", "-A")
            r = git(root, "-c", "user.name=t", "-c", "user.email=t@example.invalid", "-c", "commit.gpgsign=false", "commit", "-qm", "x")
            assert r.returncode == 0, r.stderr

        def schema(v, identity):
            return json.dumps({"database": {"version": v, "identityHash": identity}})

        git(root, "init", "-q")
        write(VERSION_IN, "const val KHATA_DB_VERSION = 7\n")
        write(FOLDER + "/7.json", schema(7, "aa"))
        commit()
        assert faults_of(root) == ([], [])
        write(FOLDER + "/7.json", schema(7, "bb"))           # an entity edited, the version not raised
        assert "was changed" in faults_of(root)[0][0] and faults_of(root)[1]
        write(FOLDER + "/7.json", schema(7, "aa"))
        write(VERSION_IN, "const val KHATA_DB_VERSION = 8\n")  # raised, its file built but not checked in
        write(FOLDER + "/8.json", schema(8, "cc"))
        assert len(faults_of(root)[0]) == 1 and faults_of(root)[1] == [FOLDER + "/8.json"]
        write(FOLDER + "/8.json", schema(7, "cc"))            # a copy under the wrong name
        commit()
        assert "says version 7" in faults_of(root)[0][0]
    print("schema frozen self-test: OK")


def main(argv):
    if argv == ["--self-test"]:
        self_test()
        return 0
    faults, show = faults_of(ROOT)
    for f in faults:
        print("::error title=Room schema::" + f)
    for rel in show:
        data = base64.b64encode(gzip.compress((ROOT / rel).read_bytes(), mtime=0)).decode()
        print("RK-SCHEMA-BEGIN " + rel)
        for i in range(0, len(data), 100):
            print(data[i:i + 100])
        print("RK-SCHEMA-END")
    if not faults:
        print("schema frozen: the current version is checked in and no checked-in version changed")
    return 1 if faults else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
