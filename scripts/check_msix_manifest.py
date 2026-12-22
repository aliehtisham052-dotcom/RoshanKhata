#!/usr/bin/env python3
"""The Store package keeps the book outside its own hidden copy (RK-068, 22 Dec 2026; the gap in review M83).

A packaged app's writes under AppData go to a private copy that uninstall deletes, unless the manifest switches that off
(desktop6:FileSystemWriteVirtualization = disabled). Windows older than build 18362 does not know the element, and because
its namespace is ignorable it says nothing. So the manifest must hold the switch, the capability it needs, and a lowest
Windows that reads it.

    python3 -I scripts/check_msix_manifest.py
    python3 -I scripts/check_msix_manifest.py --self-test
"""
import pathlib
import sys
import xml.etree.ElementTree as ET

MANIFEST = pathlib.Path(__file__).resolve().parent.parent / "desktop/msix/AppxManifest.xml"
LOWEST = (10, 0, 18362, 0)
F = "{http://schemas.microsoft.com/appx/manifest/foundation/windows10}"
D6 = "{http://schemas.microsoft.com/appx/manifest/desktop/windows10/6}"
RESCAP = "{http://schemas.microsoft.com/appx/manifest/foundation/windows10/restrictedcapabilities}"


def faults_of(text):
    root = ET.fromstring(text)
    faults = []
    if (root.findtext(F + "Properties/" + D6 + "FileSystemWriteVirtualization") or "").strip() != "disabled":
        faults.append("desktop6:FileSystemWriteVirtualization is not 'disabled': an uninstall would delete the book")
    if "unvirtualizedResources" not in [c.get("Name") for c in root.iter(RESCAP + "Capability")]:
        faults.append("the unvirtualizedResources capability is missing: Windows refuses the switch above without it")
    families = list(root.iter(F + "TargetDeviceFamily"))
    if not families:
        faults.append("no TargetDeviceFamily")
    for t in families:
        low = t.get("MinVersion", "")
        try:
            old = tuple(int(p) for p in low.split(".")) < LOWEST
        except ValueError:
            old = True
        if old:
            faults.append("MinVersion %r of %s is below %s: that Windows ignores the switch and hides the book in the "
                          "package's own copy" % (low, t.get("Name"), ".".join(map(str, LOWEST))))
    return faults


def self_test(text):
    assert not faults_of(text), faults_of(text)
    for good, bad in (("10.0.18362.0", "10.0.17763.0"), ("10.0.18362.0", "10.0"),
                      (">disabled</desktop6:FileSystemWriteVirtualization>", ">enabled</desktop6:FileSystemWriteVirtualization>"),
                      ('Name="unvirtualizedResources"', 'Name="somethingElse"')):
        assert good in text, good
        assert len(faults_of(text.replace(good, bad))) == 1, bad
    print("MSIX manifest self-test: OK")


def main(argv):
    text = MANIFEST.read_text(encoding="utf-8")
    if argv == ["--self-test"]:
        self_test(text)
        return 0
    faults = faults_of(text)
    for f in faults:
        print("FAIL desktop/msix/AppxManifest.xml: " + f)
    if not faults:
        print("MSIX manifest: the book stays in the real AppData on every Windows it installs on")
    return 1 if faults else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
