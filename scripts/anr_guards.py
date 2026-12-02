#!/usr/bin/env python3
"""The on-device run's ANR guards (ANR audit of 2 Dec 2026, L10 and "Tests to add" 2 and 4).

1. The monkey's ANR ratchet. scripts/device-check.sh runs the monkey with --ignore-timeouts and only counted
   "NOT RESPONDING" lines (a notice): every report, the system's included. Read on 2 Dec 2026 over five green runs,
   every one was System UI's or the launcher's on the slow emulator (1-2 a run), none the app's. So the ratchet counts
   the reports that name THIS app's package ("// NOT RESPONDING: com.innovation313...") and fails above the number in
   scripts/anr_ratchet.txt ("ours=N"); the others are counted and annotated only. Below the number it says to lower it.
2. The StrictMode / main-thread report. EveryScreenOpensTest logs one line per case under the tag AnrWatch
   (StrictModeWatch.stopAndReport): "case=<screen> | strict=<n> | kinds=<Kind:n,...> | first=<Kind@frame> | gap=<ms>ms
   at=<frames>". They are summed from the per-test logcat files AGP writes under androidTest-results (and any extra
   log given). REPORT mode: never fails.

Usage: anr_guards.py --monkey /tmp/monkey_output.txt --ratchet scripts/anr_ratchet.txt
                     [--results app/build/outputs/androidTest-results] [--log /tmp/poster3d_log.txt]
       anr_guards.py --self-test
Exit: 0 fine (or nothing to read), 1 the app's ANRs above the ratchet, 2 the ratchet file unreadable.
"""
import argparse
import os
import re
import sys
import tempfile

APP = "com.innovation313."
OURS = re.compile(r"NOT RESPONDING:\s*" + re.escape(APP))
ANY = re.compile(r"NOT RESPONDING")
LINE = re.compile(r"AnrWatch[^:]*:\s*(case=.*)$")


def esc(text):
    """An annotation's text: % and line ends as GitHub reads them."""
    return text.replace("%", "%25").replace("\r", "").replace("\n", "%0A")


def read_max(path):
    for raw in open(path, encoding="utf-8"):
        line = raw.split("#", 1)[0].strip()
        if line.startswith("ours="):
            value = int(line.split("=", 1)[1].strip())
            if value < 0:
                raise ValueError("ours below zero")
            return value
    raise ValueError("no ours= line")


def count(monkey_text):
    lines = monkey_text.splitlines()
    ours = sum(1 for l in lines if OURS.search(l))
    every = sum(1 for l in lines if ANY.search(l))
    return ours, every - ours


def ratchet(monkey_path, ratchet_path, out):
    """Returns the exit code; writes annotations to out."""
    try:
        allowed = read_max(ratchet_path)
    except (OSError, ValueError) as e:
        out.append("::error title=ANR ratchet::%s unreadable: %s" % (ratchet_path, esc(str(e))))
        return 2
    if not os.path.isfile(monkey_path):
        out.append("::notice title=ANR ratchet::the monkey did not run (no %s): nothing to hold" % monkey_path)
        return 0
    text = open(monkey_path, encoding="utf-8", errors="replace").read()
    ours, others = count(text)
    if ours > allowed:
        out.append("::error title=ANR ratchet::the monkey made %d ANR report(s) in this app, above the ratchet's %d "
                   "(scripts/anr_ratchet.txt). Find the line in the 'ANR main thread' annotations; never raise the number."
                   % (ours, allowed))
        return 1
    note = "monkey ANRs in this app: %d (ratchet %d); the system's own on the emulator: %d (counted, not failed on)" % (
        ours, allowed, others)
    if ours < allowed:
        note += ". Lower ours in scripts/anr_ratchet.txt to %d: a ratchet only goes down" % ours
    out.append("::notice title=ANR ratchet::" + esc(note))
    return 0


def parse(line):
    """One AnrWatch line as a dict, or None."""
    m = LINE.search(line)
    if not m:
        return None
    parts = [p.strip() for p in m.group(1).split(" | ")]
    row = {"case": "", "strict": 0, "kinds": {}, "first": "-", "gap": None, "at": "-"}
    for p in parts:
        if p.startswith("case="):
            row["case"] = p[5:]
        elif p.startswith("strict="):
            row["strict"] = int(re.sub(r"\D", "", p) or 0)
        elif p.startswith("kinds="):
            for kv in filter(None, p[6:].split(",")):
                k, _, v = kv.partition(":")
                row["kinds"][k] = row["kinds"].get(k, 0) + int(v or 0)
        elif p.startswith("first="):
            row["first"] = p[6:]
        elif p.startswith("gap="):
            g = re.match(r"gap=(\d+)ms(?:\s+at=(.*))?", p)
            if g:
                row["gap"] = int(g.group(1))
                row["at"] = (g.group(2) or "-").strip()
    return row if row["case"] else None


def gather(results_dir, extra_logs):
    """Every AnrWatch line, one per case (the newest wins when a case's line appears in two files)."""
    rows = {}
    paths = []
    if results_dir and os.path.isdir(results_dir):
        for root, _, files in os.walk(results_dir):
            paths += [os.path.join(root, f) for f in files if f.endswith(".txt") or f.endswith(".log")]
    paths += [p for p in (extra_logs or []) if p and os.path.isfile(p)]
    for path in sorted(paths):
        for line in open(path, encoding="utf-8", errors="replace"):
            if "AnrWatch" not in line:
                continue
            row = parse(line.rstrip("\n"))
            if row:
                rows[row["case"]] = row
    return list(rows.values())


def report(rows, out):
    if not rows:
        out.append("::notice title=StrictMode on every screen (report mode)::no AnrWatch lines found "
                   "(EveryScreenOpensTest did not run, or its per-test logcat was not kept)")
        return
    with_app = [r for r in rows if r["strict"] > 0]
    kinds = {}
    frames = {}
    for r in with_app:
        for k, v in r["kinds"].items():
            kinds[k] = kinds.get(k, 0) + v
        frames[r["first"]] = frames.get(r["first"], 0) + 1
    body = ["%d cases watched; %d with the app's own disk/network/slow calls on the main thread (report mode, "
            "nothing failed on)" % (len(rows), len(with_app))]
    if kinds:
        body.append("by kind: " + ", ".join("%s %d" % kv for kv in sorted(kinds.items(), key=lambda kv: -kv[1])))
    for f, n in sorted(frames.items(), key=lambda kv: -kv[1])[:6]:
        body.append("first app frame %s: %d case(s)" % (f, n))
    out.append("::notice title=StrictMode on every screen (report mode)::" + esc("\n".join(body)))
    gaps = sorted((r for r in rows if r["gap"] is not None), key=lambda r: -r["gap"])[:6]
    if gaps:
        out.append("::notice title=Main thread's longest silence per screen (open, turn, back; report mode)::" + esc(
            "\n".join("%d ms  %s  at %s" % (r["gap"], r["case"], r["at"]) for r in gaps)))


def main(argv):
    ap = argparse.ArgumentParser()
    ap.add_argument("--monkey")
    ap.add_argument("--ratchet")
    ap.add_argument("--results")
    ap.add_argument("--log", action="append")
    ap.add_argument("--self-test", action="store_true")
    a = ap.parse_args(argv)
    if a.self_test:
        return self_test()
    if not a.monkey or not a.ratchet:
        ap.error("--monkey and --ratchet are needed")
    out = []
    code = ratchet(a.monkey, a.ratchet, out)
    try:
        report(gather(a.results, a.log), out)
    except Exception as e:  # the report never turns a run red
        out.append("::notice title=StrictMode on every screen (report mode)::could not be read: " + esc(str(e)))
    print("\n".join(out))
    return code


def self_test():
    bad = []

    def check(name, cond):
        if not cond:
            bad.append(name)

    d = tempfile.mkdtemp(prefix="anr-guards-")
    rat = os.path.join(d, "ratchet.txt")
    open(rat, "w").write("# comment ours=9\nours=1\n")
    check("read_max skips comments", read_max(rat) == 1)

    def run(monkey_text, ratchet_text="ours=1\n"):
        open(rat, "w").write(ratchet_text)
        mk = os.path.join(d, "monkey.txt")
        if monkey_text is None:
            if os.path.exists(mk):
                os.remove(mk)
        else:
            open(mk, "w").write(monkey_text)
        out = []
        return ratchet(mk, rat, out), "\n".join(out)

    sysui = "// NOT RESPONDING: com.android.systemui (pid 721)\n// NOT RESPONDING: com.google.android.apps.nexuslauncher (pid 951)\n"
    ours = "// NOT RESPONDING: com.innovation313.roshankhata.dev (pid 4242)\n"
    code, text = run(sysui)
    check("system ANRs never fail", code == 0 and "the system's own on the emulator: 2" in text)
    check("below the ratchet says lower it", "Lower ours" in text and "to 0" in text)
    code, text = run(sysui + ours)
    check("equal to the ratchet passes", code == 0 and "Lower ours" not in text)
    code, text = run(sysui + ours + ours)
    check("above the ratchet fails", code == 1 and "::error" in text and "2 ANR report(s)" in text)
    code, text = run(ours, "ours=0\n")
    check("one of ours over 0 fails", code == 1)
    code, text = run(None)
    check("no monkey output passes with a notice", code == 0 and "did not run" in text)
    code, text = run(sysui, "nothing here\n")
    check("an unreadable ratchet is an error", code == 2)
    code, text = run(sysui, "ours=-1\n")
    check("a negative ratchet is an error", code == 2)
    check("count", count(sysui + ours) == (1, 2))
    check("ANR in another package named like ours is not ours", count("// NOT RESPONDING: com.innovation3130 (pid 1)\n") == (0, 1))

    logs = os.path.join(d, "results", "connected", "debug", "emu")
    os.makedirs(logs)
    open(os.path.join(logs, "logcat-EveryScreenOpensTest-a.txt"), "w").write(
        "12-02 10:00:00.000 I/AnrWatch( 123): case=Home | strict=2 | kinds=DiskReadViolation:3,DiskWriteViolation:1 | "
        "first=DiskReadViolation@BusinessProfile.logo(BusinessProfile.kt:643) | gap=412ms at=MainActivity.onResume(MainActivity.kt:771)\n"
        "noise line\n")
    open(os.path.join(logs, "logcat-EveryScreenOpensTest-b.txt"), "w").write(
        "12-02 10:00:01.000  123  123 I AnrWatch: case=Cheques | strict=0 | kinds= | first=- | gap=90ms at=-\n")
    rows = gather(os.path.join(d, "results"), [])
    check("two cases gathered", sorted(r["case"] for r in rows) == ["Cheques", "Home"])
    home = [r for r in rows if r["case"] == "Home"][0]
    check("kinds summed", home["kinds"] == {"DiskReadViolation": 3, "DiskWriteViolation": 1})
    check("gap read", home["gap"] == 412 and home["at"].startswith("MainActivity.onResume"))
    out = []
    report(rows, out)
    joined = "\n".join(out)
    check("report counts cases", "2 cases watched; 1 with" in joined)
    check("report names the frame", "BusinessProfile.logo" in joined)
    check("report lists gaps worst first", joined.find("412 ms") < joined.find("90 ms"))
    out = []
    report([], out)
    check("no lines is a notice", "no AnrWatch lines" in out[0])

    print("anr_guards self-test: " + ("OK" if not bad else "FAILED: " + ", ".join(bad)))
    return 0 if not bad else 1


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
