#!/usr/bin/env python3
"""The Play bundle's DEX size and R8 scores (RK-069, 22 Dec 2026).

From 15 Feb 2027 Google Play asks at least 25% each of optimisation, shrinking and obfuscation of an app with more than
10 MB of DEX (support.google.com/googleplay/android-developer/table/12921780). The app crossed that line in December 2026.
R8 writes what it did NOT touch into the bundle (BUNDLE-METADATA/com.android.tools/r8.json, stats.no...Percentage); this
prints the DEX size and the three scores and fails under 40% on any of them, well before Play would.

    python3 -I scripts/check_r8_scores.py app-release.aab
    python3 -I scripts/check_r8_scores.py --self-test

A score that is missing or outside 0-100 fails too: R8 8.11 before 8.11.23 can overflow these figures, and a score nobody
can read is not a pass (the Android Gradle plugin 8.11.2 or later brings the mended R8).
"""
import io
import json
import sys
import zipfile

FLOOR = 40.0
LINE = 10_000_000
METADATA = "BUNDLE-METADATA/com.android.tools/r8.json"
SCORES = (("obfuscated", "noObfuscationPercentage"), ("optimised", "noOptimizationPercentage"),
          ("shrunk", "noShrinkingPercentage"))


def judge(z):
    """(what to print, [faults]) of an open .aab."""
    dex = sum(i.file_size for i in z.infolist() if i.filename.endswith(".dex"))
    said = ["DEX %.2f MB (Play's line: %.0f MB)" % (dex / 1e6, LINE / 1e6)]
    if not dex:
        return said[0], ["no .dex file in the bundle"]
    try:
        stats = json.loads(z.read(METADATA)).get("stats") or {}
    except KeyError:
        return said[0], [METADATA + " is not in the bundle: R8 did not run, or its scores cannot be read"]
    except (ValueError, AttributeError):
        return said[0], [METADATA + " is not the JSON R8 writes"]
    faults = []
    for word, key in SCORES:
        left = stats.get(key)
        if isinstance(left, bool) or not isinstance(left, (int, float)) or not 0 <= left <= 100:
            faults.append("%s: %s is %r, not a percentage" % (word, key, left))
            continue
        score = 100 - left
        said.append("%s %.1f%%" % (word, score))
        if score < FLOOR:
            faults.append("%s %.1f%% is under %.0f%%" % (word, score, FLOOR))
    return ", ".join(said), faults


def self_test():
    def bundle(stats, dex=11_000_000, metadata=True):
        b = io.BytesIO()
        with zipfile.ZipFile(b, "w", zipfile.ZIP_DEFLATED) as z:
            if dex:
                z.writestr("base/dex/classes.dex", b"\0" * dex)
            if metadata:
                z.writestr(METADATA, json.dumps({"stats": stats}))
        return zipfile.ZipFile(b)

    good = {"noObfuscationPercentage": 20.57, "noOptimizationPercentage": 21, "noShrinkingPercentage": 21.29}
    said, faults = judge(bundle(good))
    assert not faults and "79.4%" in said and "11.00 MB" in said, (said, faults)
    # Planted faults: one score low, one overflowed, one missing, no R8 file, no DEX.
    assert len(judge(bundle(dict(good, noShrinkingPercentage=61)))[1]) == 1
    assert len(judge(bundle(dict(good, noOptimizationPercentage=-212.4)))[1]) == 1
    assert len(judge(bundle({}))[1]) == 3
    assert judge(bundle(good, metadata=False))[1] and judge(bundle(good, dex=0))[1]
    print("R8 scores self-test: OK")


def main(argv):
    if argv == ["--self-test"]:
        self_test()
        return 0
    if len(argv) != 1:
        print(__doc__)
        return 2
    with zipfile.ZipFile(argv[0]) as z:
        said, faults = judge(z)
    print("::notice title=R8 on the Play bundle::" + said)
    for f in faults:
        print("::error title=R8 on the Play bundle::" + f)
    return 1 if faults else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
