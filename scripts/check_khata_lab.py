#!/usr/bin/env python3
"""The app that goes to people holds nothing of Khata Lab, the owner's own test build with a language model (23 Dec 2026).

    python3 scripts/check_khata_lab.py                                   # the sources (strings.yml, every push)
    python3 scripts/check_khata_lab.py --archive APP.apk --expect none   # a built APK or bundle (build.yml, aab.yml): any trace fails it
    python3 scripts/check_khata_lab.py --archive LAB.apk --expect lab    # the lab's own APK: every kind of trace is there, so this
                                                                         # check can see each of them (khata-lab.yml)
Sources:
  1. no source, resource, manifest or asset of the app, the shared code or the computer's app names the lab, the model or its library;
  2. app/build.gradle.kts and shared/build.gradle.kts name it only between KHATA-LAB-BEGIN and -END, where everything stands in one
     `if` on -PkhataLab=true, and only khata-lab.yml passes that switch;
  3. the lab's manifest asks for no permission and its code opens no connection; the hooks still fit the assistant's sheet;
  4. both release workflows run the archive check on what they built; khata-lab.yml runs by hand or on a push to the branch
     khata-lab, keeps the key in a job of its own, and touches only its own prerelease.
Archive: class and file names, the text in the code, resources and manifest, the native libraries and the assets.
"""
import importlib.util
import re
import subprocess
import sys
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
# Case as written: HudhudModelTest and HudhudLabelMapTest are the engine's own tests.
TRACE = re.compile(r"[Kk]hata[ _-]?Lab\b|KHATA-LAB|khataLab|khata_lab|HudhudLab(Door|Join|List|Explain|Test)|Lab(Reader|Strip|Activity|Mode|Log|Book)\b|modeltest|[Ll]lama\b|llama\.|libllama|ggml|\.gguf|\b[Qq]wen")
SWITCH = '((project.findProperty("khataLab") as String?) == "true")'
NORMAL = ("app/src/", "shared/src/", "desktop/")
LAB_ONLY = ("app/src/lab/", "shared/src/lab/", "shared/src/labTest/")
NETWORK = re.compile(r"sys/socket|getaddrinfo|curl_|java\.net|javax\.net|okhttp|HttpURL|openConnection|\bSocket\b|WebView|DownloadManager|android\.permission")
FLOW = ".github/workflows/khata-lab.yml"
# What each kind of trace looks like inside an APK or a bundle. Class names may be shortened by R8; the texts and names below are not.
LIBS = re.compile(r"(^|/)lib(modeltest|llama|ggml[^/]*)\.so$")
FILES = re.compile(r"(^|/)assets/lab/|\.gguf$|(^|/)grammar\.gbnf$")
CODE = [b"com/innovation313/modeltest", b"com/innovation313/roshankhata/lab/", b"HudhudLabDoor", b"HudhudLabJoin", b"lab-model", b"asked.tsv", b"answer_without_meaning"]
WORDS = [b"Khata Lab", b"lab_mode_both", b"lab_s_ready", b"LabActivity"]


def tracked():
    return subprocess.run(["git", "ls-files", "-co", "--exclude-standard"], cwd=ROOT, capture_output=True, text=True, check=True).stdout.splitlines()


def guarded(path, text):
    """The text outside the lab's marks, and what is wrong with the block inside them."""
    parts = re.split(r"^// KHATA-LAB-(?:BEGIN|END)[^\n]*\n?", text, flags=re.M)
    if len(parts) != 3:
        return text, [f"{path}: the lab's block must stand once between KHATA-LAB-BEGIN and KHATA-LAB-END"]
    lines = [l for l in parts[1].splitlines() if l.strip() and not l.startswith("//")]
    whole = lines and lines[0] == f"if {SWITCH} {{" and lines[-1] == "}" and all(l.startswith(" ") for l in lines[1:-1])
    return parts[0] + parts[2], [] if whole else [f"{path}: everything between the lab's marks must stand in one `if {SWITCH}`"]


def sources(files, read):
    faults = []
    for f in files:
        if f.startswith(LAB_ONLY) or not f.startswith(NORMAL) or f.endswith((".gradle.kts", ".webp", ".png", ".glb", ".ttf", ".otf", ".jar", ".ico")):
            continue
        if TRACE.search(f) or TRACE.search(read(f)):
            faults.append(f"{f}: names the lab or its model; the app that goes to people must hold nothing of it")
    for g in ("app/build.gradle.kts", "shared/build.gradle.kts"):
        rest, bad = guarded(g, read(g))
        faults += bad
        if TRACE.search(rest):
            faults.append(f"{g}: names the lab outside its guarded block")
    for f in files:
        if f.endswith((".kts", ".properties")) and f not in ("app/build.gradle.kts", "shared/build.gradle.kts", "modeltest/build.gradle.kts") and "khataLab" in read(f):
            faults.append(f"{f}: names the lab's switch")
        if f.startswith(".github/workflows/") and f != FLOW and "-PkhataLab" in read(f):
            faults.append(f"{f}: only khata-lab.yml may pass the lab's switch")
    return faults


def lab_itself(files, read):
    faults = []
    if "permission" in re.sub(r"<!--.*?-->", "", read("app/src/lab/AndroidManifest.xml"), flags=re.S):
        faults.append("app/src/lab/AndroidManifest.xml: the lab asks for no permission")
    for f in files:
        # The model's whole path: the lab's own code, the reader it shares with the model test, and the native layer.
        if f.startswith(("app/src/lab/", "shared/src/lab/", "modeltest/src/reader/", "modeltest/src/main/cpp/")) and f.endswith((".kt", ".cpp", ".h")) and NETWORK.search(re.sub(r"//[^\n]*|/\*.*?\*/", "", read(f), flags=re.S)):
            faults.append(f"{f}: the lab's code opens no connection")
    spec = importlib.util.spec_from_file_location("patch_sheet", ROOT / "app/src/lab/tools/patch_sheet.py")
    hooks = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(hooks)
    try:
        hooks.patched(read("app/src/main/java/" + hooks.SHEET))
    except SystemExit as e:
        faults.append(str(e))
    return faults


def workflows(read):
    import yaml
    faults = []
    for f in (".github/workflows/build.yml", ".github/workflows/aab.yml"):
        if not re.search(r"^\s*(run: )?python3 -I scripts/check_khata_lab\.py --archive \S+ --expect none", read(f), re.M):
            faults.append(f"{f}: it must read what it built with check_khata_lab.py --archive … --expect none")
    text = read(FLOW)
    y = yaml.safe_load(text)
    on = y.get("on", y.get(True))
    if not isinstance(on, dict) or set(on) != {"push", "workflow_dispatch"} or on["push"] != {"branches": ["khata-lab"]}:
        faults.append("khata-lab.yml: it may start by hand or by a push to the branch khata-lab, and by nothing else")
    # The key: in one job alone, which has no code of the repository or of a library in it.
    for name, job in y["jobs"].items():
        said = yaml.safe_dump(job)
        if "secrets." in said and (name != "sign" or "checkout" in said or "gh release" in said or "gradle" in said or "permissions" in job):
            faults.append(f"khata-lab.yml: job {name}: a secret may stand only in the sign job, with no checkout, no build and no release")
    if set(re.findall(r"secrets\.(\w+)", text)) - {"RELEASE_KEYSTORE_BASE64", "RELEASE_STORE_PASSWORD", "RELEASE_KEY_ALIAS", "RELEASE_KEY_PASSWORD"}:
        faults.append("khata-lab.yml: a secret it has no business with")
    if "--prerelease --latest=false" not in text or "softprops" in text or re.search(r"kmp-test|make_latest|tag_name", re.sub(r"#[^\n]*", "", text)):
        faults.append("khata-lab.yml: only its own prerelease, never kmp-test and never latest")
    if set(re.findall(r"gh release \w+ (\S+)", text)) != {"khata-lab"}:
        faults.append("khata-lab.yml: it may touch only its own release, khata-lab")
    if not re.search(r"LLAMA_COMMIT: [0-9a-f]{40}\b", text):
        faults.append("khata-lab.yml: llama.cpp must be pinned to one full commit id")
    return faults


SOCKETS = [b"\0socket\0", b"\0connect\0", b"\0getaddrinfo\0", b"\0sendto\0"]


def native_network(path):
    """The model's native libraries that import a network call: none may, so the model answers in flight mode and sends nothing."""
    with zipfile.ZipFile(path) as z:
        return [f"{n}: {t.strip(bytes(1)).decode()}" for n in z.namelist() if LIBS.search(n) for d in [z.read(n)] for t in SOCKETS if t in d]


def archive(path):
    """{kind: [traces]} found in an APK or a bundle."""
    found = {"library": [], "file": [], "code": [], "words": []}
    with zipfile.ZipFile(path) as z:
        for i in z.infolist():
            n = i.filename
            if LIBS.search(n):
                found["library"].append(n)
            if FILES.search(n):
                found["file"].append(n)
            if n.endswith((".dex", ".arsc", ".pb", ".xml")):
                data = z.read(i)
                for t in CODE:
                    if t in data:
                        found["code"].append(f"{n}: {t.decode()}")
                for t in WORDS:
                    if t in data or t.decode().encode("utf-16-le") in data:
                        found["words"].append(f"{n}: {t.decode()}")
    return found


def main(argv):
    if "--archive" in argv:
        path, expect = argv[argv.index("--archive") + 1], argv[argv.index("--expect") + 1]
        found = archive(path)
        if expect == "none":
            bad = [f"{k}: {x}" for k, v in found.items() for x in v]
        elif expect == "lab":
            bad = [f"no {k} of the lab found: this check is blind to it" for k, v in found.items() if not v]
            bad += ["the model's library can reach the network: " + x for x in native_network(path)]
        else:
            return 2
        for b in bad:
            print("::error::" + b)
        print(f"khata lab: {path}: expected {expect}, {len(bad)} faults")
        return 1 if bad else 0
    files = tracked()
    read = lambda f: (ROOT / f).read_text(encoding="utf-8", errors="replace")
    faults = sources(files, read) + lab_itself(files, read) + workflows(read)
    for f in faults:
        print("FAIL " + f)
    print(f"khata lab: {len(faults)} faults in the sources")
    return 1 if faults else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
