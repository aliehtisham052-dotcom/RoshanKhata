#!/usr/bin/env python3
"""The one-tap phone test pack is in the dev and debug APKs and never in the Play bundle (2 Dec 2026, docs/phone-pack-02dec2026.md).

The pack's screen (app/src/devtools: PhoneBudgetActivity, PhoneProbe, CurrentEngine and its own manifest entry) is a tool for
the owner's test APK. The Play bundle is the release build type, so the pack must never be compiled into it. Two modes:

  python3 scripts/check_phone_pack.py
      the SOURCE check (the Strings job): it fails when
        1. app/build.gradle.kts adds app/src/devtools to any source set other than exactly dev and debug (release or main
           would put the pack in the Play bundle), or names the folder outside that one loop;
        2. a pack file (PhoneBudgetActivity, PhoneProbe, CurrentEngine) exists outside app/src/devtools, or the pack's
           package is imported or referred to by class from the production code (app/src/main, app/src/release, shared's
           main source sets, desktop/src/main; tests may name the files);
           About may name the screen only as the one string constant PHONE_PACK, behind `if (!BuildConfig.DEV_TOOLS) null`;
        3. the release build type or defaultConfig turns DEV_TOOLS on;
        4. the main or a release manifest declares the pack's activity, or the pack's own manifest asks for a permission,
           exports the screen, or is missing;
        5. aab.yml does not look inside the bundle it builds (the --bundle step below, with --expect absent), or build.yml
           does not look inside the dev APK (--expect present).

  python3 scripts/check_phone_pack.py --bundle FILE.aab|FILE.apk --expect absent|present
      the BUILD check (aab.yml after bundleRelease: absent; build.yml after assembleDev: present): reads the archive's
      manifest and dex files for three marks — the activity's name (manifest), the cache file's name phone-budget-run.txt
      (the screen's code) and the report's first words PHONE BUDGET RUN (the shared loop, kept only where the screen
      reaches it; R8 drops it from release). "absent" fails on any of them; "present" fails when the manifest entry or the
      screen's mark is missing.

Drift protection, not proof (lesson 125): the source check reads names, not Gradle's resolved model; the bundle check is
the proof, and it runs only where CI builds the bundle. Exit 0 when clean, 1 with a line per fault, 2 on a usage problem.
"""
import pathlib
import re
import sys
import zipfile

ROOT = pathlib.Path(__file__).resolve().parent.parent
GRADLE = "app/build.gradle.kts"
PACK_DIR = "app/src/devtools"
PACK_MANIFEST = "app/src/devtools/AndroidManifest.xml"
PACK_PACKAGE = "com.innovation313.roshankhata.devtools"
PACK_FILES = ("PhoneBudgetActivity", "PhoneProbe", "CurrentEngine")
ABOUT = "app/src/main/java/com/innovation313/roshankhata/AboutActivity.kt"
MAIN_MANIFEST = "app/src/main/AndroidManifest.xml"
OUTSIDE = ("app/src/main", "app/src/release", "shared/src/commonMain", "shared/src/jvmSharedMain", "shared/src/androidMain",
           "shared/src/desktopMain", "desktop/src/main")
AAB_YML = ".github/workflows/aab.yml"
BUILD_YML = ".github/workflows/build.yml"

ACTIVITY_MARK = "PhoneBudgetActivity"
FILE_MARK = "phone-budget-run.txt"
REPORT_MARK = "PHONE BUDGET RUN"


def read(root, rel):
    p = root / rel
    return p.read_text(encoding="utf-8") if p.is_file() else None


def code_only(text):
    """Kotlin/Gradle text without comment lines (a comment may name the folder or the screen)."""
    out = []
    for line in text.splitlines():
        t = line.strip()
        if t.startswith("//") or t.startswith("*") or t.startswith("/*"):
            continue
        out.append(line.split(" // ")[0])
    return "\n".join(out)


def check_gradle(root):
    faults = []
    text = read(root, GRADLE)
    if text is None:
        return ["%s is missing" % GRADLE]
    code = code_only(text)
    loops = re.findall(r"for\s*\(\s*withPack\s+in\s+listOf\(([^)]*)\)\s*\)", code)
    if len(loops) != 1:
        faults.append("%s: expected one `for (withPack in listOf(...))` loop adding %s, found %d" % (GRADLE, PACK_DIR, len(loops)))
    else:
        names = set(re.findall(r'"([^"]+)"', loops[0]))
        if names != {"dev", "debug"}:
            faults.append("%s: the pack's source sets are %s; they must be exactly dev and debug (never release or main)"
                          % (GRADLE, sorted(names)))
    lines = code.splitlines()
    loop_at = next((i for i, l in enumerate(lines) if re.search(r"for\s*\(\s*withPack\s+in", l)), None)
    for i, l in enumerate(lines):
        if "src/devtools" in l and (loop_at is None or not (loop_at < i <= loop_at + 6)):
            faults.append("%s: src/devtools is named outside the dev/debug loop: %s" % (GRADLE, l.strip()))
    if code.count("src/devtools") != 2:
        faults.append("%s: src/devtools should be named twice (java and manifest), found %d" % (GRADLE, code.count("src/devtools")))
    if re.search(r'getByName\("(main|release)"\)[^\n]*src/devtools', code):
        faults.append("%s: src/devtools is added to main or release" % GRADLE)
    # DEV_TOOLS: false in defaultConfig, never true in release
    m = re.search(r"defaultConfig\s*\{(.*?)\n    \}", code, re.S)
    if not m or 'buildConfigField("boolean", "DEV_TOOLS", "false")' not in m.group(1):
        faults.append("%s: defaultConfig must set DEV_TOOLS false" % GRADLE)
    rel = re.search(r"\n        release\s*\{(.*?)\n        \}", code, re.S)
    if rel and re.search(r'"DEV_TOOLS",\s*"true"', rel.group(1)):
        faults.append("%s: the release build type turns DEV_TOOLS on" % GRADLE)
    return faults


def check_sources(root):
    faults = []
    for p in sorted(root.rglob("*.kt")):
        rel = p.relative_to(root).as_posix()
        if "/build/" in "/" + rel:
            continue
        if p.stem in PACK_FILES and not rel.startswith(PACK_DIR + "/"):
            faults.append("%s: a pack file outside %s" % (rel, PACK_DIR))
    for base in OUTSIDE:
        d = root / base
        if not d.is_dir():
            continue
        for p in sorted(d.rglob("*.kt")):
            rel = p.relative_to(root).as_posix()
            code = code_only(p.read_text(encoding="utf-8", errors="replace"))
            if re.search(r"^\s*import\s+" + re.escape(PACK_PACKAGE), code, re.M):
                faults.append("%s imports the pack's package" % rel)
            for mark in PACK_FILES:
                if re.search(r"\b%s\b" % mark, code) and rel != ABOUT:
                    faults.append("%s refers to %s (the pack is only in the dev and debug APKs)" % (rel, mark))
            if rel == ABOUT:
                uses = re.findall(re.escape(PACK_PACKAGE) + r"\.\w+", code)
                if uses != [PACK_PACKAGE + "." + ACTIVITY_MARK] or not re.search(
                        r'const val PHONE_PACK = "%s\.%s"' % (re.escape(PACK_PACKAGE), ACTIVITY_MARK), code):
                    faults.append("%s: the pack may be named only once, as the string constant PHONE_PACK" % rel)
                if re.search(r"\b(PhoneProbe|CurrentEngine)\b|PhoneBudgetActivity::", code):
                    faults.append("%s refers to the pack's classes (open it by name only)" % rel)
                if "if (!BuildConfig.DEV_TOOLS) null else" not in code:
                    faults.append("%s: the debug tools' door must stay behind `if (!BuildConfig.DEV_TOOLS) null`" % rel)
    return faults


def check_manifests(root):
    faults = []
    main = read(root, MAIN_MANIFEST) or ""
    if ACTIVITY_MARK in main:
        faults.append("%s declares the pack's screen (it would reach the Play bundle)" % MAIN_MANIFEST)
    for p in sorted((root / "app/src").glob("release*/AndroidManifest.xml")):
        if ACTIVITY_MARK in p.read_text(encoding="utf-8"):
            faults.append("%s declares the pack's screen" % p.relative_to(root).as_posix())
    pack = read(root, PACK_MANIFEST)
    if pack is None:
        faults.append("%s is missing" % PACK_MANIFEST)
    else:
        body = re.sub(r"<!--.*?-->", "", pack, flags=re.S)
        if "uses-permission" in body:
            faults.append("%s asks for a permission (the pack must need none)" % PACK_MANIFEST)
        if 'android:exported="false"' not in body or 'android:exported="true"' in body:
            faults.append("%s: the pack's screen must not be exported" % PACK_MANIFEST)
        if ACTIVITY_MARK not in body:
            faults.append("%s does not declare %s" % (PACK_MANIFEST, ACTIVITY_MARK))
    return faults


def check_workflows(root):
    faults = []
    aab = read(root, AAB_YML) or ""
    if not re.search(r"check_phone_pack\.py --bundle \S+ --expect absent", aab):
        faults.append("%s does not look for the pack inside the Play bundle (check_phone_pack.py --bundle ... --expect absent)" % AAB_YML)
    elif aab.find("check_phone_pack.py --bundle") < aab.find("gradle bundleRelease"):
        faults.append("%s looks for the pack before the bundle is built" % AAB_YML)
    build = read(root, BUILD_YML) or ""
    if not re.search(r"check_phone_pack\.py --bundle \S+ --expect present", build):
        faults.append("%s does not check that the dev APK carries the pack (--expect present)" % BUILD_YML)
    return faults


def source_faults(root=ROOT):
    return check_gradle(root) + check_sources(root) + check_manifests(root) + check_workflows(root)


def marks_in(path):
    """Which of the three marks an .aab or .apk holds: {mark: True/False}."""
    found = {ACTIVITY_MARK: False, FILE_MARK: False, REPORT_MARK: False}
    with zipfile.ZipFile(path) as z:
        for name in z.namelist():
            manifest = name.endswith("AndroidManifest.xml")
            dex = name.endswith(".dex")
            if not (manifest or dex):
                continue
            data = z.read(name)
            for mark in found:
                if mark.encode("utf-8") in data or mark.encode("utf-16-le") in data:
                    found[mark] = True
    return found


def bundle_faults(path, expect):
    found = marks_in(path)
    if expect == "absent":
        return ["%s holds the pack's mark %r (the pack must not be in the Play build)" % (path, m) for m, f in found.items() if f]
    return ["%s lacks the pack's mark %r (the owner's test APK must carry the pack)" % (path, m)
            for m in (ACTIVITY_MARK, FILE_MARK) if not found[m]]


def main(argv):
    if len(argv) == 1:
        faults = source_faults()
        for f in faults:
            print("FAULT: " + f)
        print("phone pack: %s" % ("OK (dev and debug only, never release)" if not faults else "%d fault(s)" % len(faults)))
        return 1 if faults else 0
    if len(argv) == 5 and argv[1] == "--bundle" and argv[3] == "--expect" and argv[4] in ("absent", "present"):
        try:
            faults = bundle_faults(argv[2], argv[4])
        except (OSError, zipfile.BadZipFile) as e:
            print("FAULT: cannot read %s: %s" % (argv[2], e.__class__.__name__))
            return 2
        for f in faults:
            print("FAULT: " + f)
        print("phone pack in %s: %s" % (argv[2], "as expected (%s)" % argv[4] if not faults else "%d fault(s)" % len(faults)))
        return 1 if faults else 0
    print(__doc__.strip().splitlines()[0])
    print("usage: check_phone_pack.py | check_phone_pack.py --bundle FILE --expect absent|present")
    return 2


if __name__ == "__main__":
    sys.exit(main(sys.argv))
