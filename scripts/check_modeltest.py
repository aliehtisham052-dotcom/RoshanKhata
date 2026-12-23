#!/usr/bin/env python3
"""The model test app (modeltest/) stays apart from the ledger app, and keeps to the bake-off's contract (23 Dec 2026).

  1. apart      settings.gradle.kts names :modeltest once, inside the -PmodelTest switch; no other build file, workflow, manifest or
                source of the ledger app names it; no other workflow passes the switch. So the ledger app's build is what it was.
  2. private    its manifest asks for no permission and its sources open no connection; its package is its own.
  3. neutral    no word the shopkeeper or a passer-by reads in it (manifest, resources, workflow release) names the ledger app or
                its assistant.
  4. by hand    its workflow runs on workflow_dispatch only, holds no secret, publishes to its own tag, and takes llama.cpp at one
                full commit id; no model file and no copy of llama.cpp is in the repository.
  5. contract   the test sentences follow docs/v2-exam-spec.md, and src/test/resources/contract.jsonl (what the bake-off's own Python
                makes of a list of answers) is current: ReadingTest holds the Kotlin side to it.

    python3 scripts/check_modeltest.py            # exit 1 and a line per fault
    python3 scripts/check_modeltest.py --write    # writes contract.jsonl again after a change of the bake-off's rules
"""
import json
import re
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MOD = ROOT / "modeltest"
FLOW = ROOT / ".github/workflows/model-test.yml"
FIXTURE = MOD / "src/test/resources/contract.jsonl"
SHAPE = MOD / "src/test/resources/chat_shape.jsonl"
CASES = MOD / "testdata/cases.tsv"
SWITCH = 'if (providers.gradleProperty("modelTest").orNull == "true") include(":modeltest")'
OURS = {"scripts/check_modeltest.py", "scripts/test_check_modeltest.py", ".github/workflows/model-test.yml", "settings.gradle.kts",
        ".github/workflows/strings.yml", ".gitignore", ".github/workflows/khata-lab.yml"}
NAMES = re.compile(r"hudhud|roshan|khata\b|billy|munshi", re.I)
NETWORK = re.compile(r"java\.net|javax\.net|okhttp|HttpURL|openConnection|\bSocket\b|WebView|DownloadManager|ConnectivityManager|android\.permission")
sys.path.insert(0, str(ROOT / "scripts/experiments/v2_bakeoff"))


def tracked():
    out = subprocess.run(["git", "ls-files", "-co", "--exclude-standard"], cwd=ROOT, capture_output=True, text=True, check=True).stdout
    return out.splitlines()


def no_comments(kt):
    return re.sub(r"//[^\n]*|/\*.*?\*/", "", kt, flags=re.S)


def apart(files, read):
    faults = []
    settings = read("settings.gradle.kts")
    if settings.count("modeltest") != 1 or SWITCH not in settings:
        faults.append("settings.gradle.kts: :modeltest must be named once, by exactly: " + SWITCH)
    for f in files:
        # The lab build of the ledger app takes the reader and the native code from here; scripts/check_khata_lab.py holds that build apart.
        if f in OURS or f.startswith(("modeltest/", "docs/", "app/src/lab/", "shared/src/lab")):
            continue
        if f.endswith((".kts", ".gradle", ".properties", ".yml", ".pro", ".sh")) or f.endswith("AndroidManifest.xml") or \
                (f.startswith(("app/src/", "shared/src/", "desktop/src/")) and f.endswith((".kt", ".java"))):
            if re.search(r"modeltest|modelTest\b", re.sub(r"^// KHATA-LAB-BEGIN.*?^// KHATA-LAB-END", "", read(f), flags=re.S | re.M)):
                faults.append(f"{f}: names the model test app; the ledger app must not know it")
    return faults


def private(read, sources):
    faults = []
    manifest = re.sub(r"<!--.*?-->", "", read("modeltest/src/main/AndroidManifest.xml"), flags=re.S)
    if "permission" in manifest:
        faults.append("modeltest manifest: no permission may be asked for")
    for f in sources:
        if NETWORK.search(no_comments(read(f))):
            faults.append(f"{f}: a connection or a permission in the model test app")
    if 'applicationId = "com.innovation313.modeltest"' not in read("modeltest/build.gradle.kts"):
        faults.append("modeltest/build.gradle.kts: its own applicationId is missing")
    if 'project(":' in no_comments(read("modeltest/build.gradle.kts")):
        faults.append("modeltest/build.gradle.kts: it may depend on no other module")
    return faults


def neutral(read, files):
    faults = []
    for f in files:
        if f.startswith("modeltest/src/main/res/") or f == "modeltest/src/main/AndroidManifest.xml":
            if NAMES.search(re.sub(r"<!--.*?-->", "", read(f), flags=re.S)):
                faults.append(f"{f}: names the ledger app or its assistant")
    for l in read(".github/workflows/model-test.yml").splitlines():
        if not l.strip().startswith("#") and NAMES.search(l):
            faults.append("model-test.yml: a line names the ledger app or its assistant: " + l.strip()[:80])
    return faults


def by_hand(read, files):
    import yaml
    faults = []
    text = read(".github/workflows/model-test.yml")
    y = yaml.safe_load(text)
    on = y.get("on", y.get(True))
    if set(on if isinstance(on, dict) else [on]) != {"workflow_dispatch"}:
        faults.append("model-test.yml: it may run by hand only (workflow_dispatch)")
    if "secrets." in text:
        faults.append("model-test.yml: it needs no secret")
    if not re.search(r"LLAMA_COMMIT: [0-9a-f]{40}\b", text):
        faults.append("model-test.yml: llama.cpp must be pinned to one full commit id")
    tags = set(re.findall(r"gh release \w+ (\S+)", text))
    if tags != {"model-test"}:
        faults.append(f"model-test.yml: it may touch only its own release tag, model-test (found {sorted(tags)})")
    faults += [f"{f}: a model file must never be in the repository" for f in files if f.endswith((".gguf", ".litertlm", ".pte", ".onnx", ".safetensors")) and not f.startswith("docs/")]
    faults += [f"{f}: llama.cpp is fetched by the workflow, never committed" for f in files if f.startswith("third_party/")]
    return faults


# ---------------------------------------------------------------------------------------------------------------- the contract
def answer(meaning="party_balance", action="ANSWER", side="NONE", slots=(), confidence="high", **more):
    return json.dumps({"meaning": meaning, "action": action, "side": side, "slots": [{"role": r, "text": t} for r, t in slots],
                       "confidence": confidence, **more}, ensure_ascii=False)


def raws():
    good = answer("entry_got", side="IN", slots=[("party", "Karim"), ("amount", "1500")])
    return [good, good[:-1], good + "}", "", "[]", "[1]", "\"x\"", "null", "{}", good.replace('"', "'"), good.replace('"high"', "high"),
            answer("dance"), answer("none"), answer("none", "CLARIFY"), answer("none", "UNSUPPORTED"), answer(action="MAYBE"), answer(side="UP"),
            answer(confidence="sure"), answer(slots=[("colour", "red")]), answer(slots=[("party", "  Ghulam \t Rasool ")]), answer(slots=[("party", "  ")]),
            answer("entry_gave", side="IN"), answer("entry_gave", side="NONE"), answer("to_give", side="IN"), answer("profit", side="IN"),
            answer("entry_gave", "CLARIFY", "IN"), answer(slots=[("party", 'a"b\\c')]), answer(slots=[("party", "اکرم")]),
            '{"meaning":"profit","action":"ANSWER","side":"NONE","slots":{},"confidence":"low"}',
            '{"meaning":"profit","action":"ANSWER","side":"NONE","slots":["x"],"confidence":"low"}',
            '{"meaning":"profit","action":"ANSWER","side":"NONE","slots":[{"role":"item"}],"confidence":"low"}',
            '{"meaning":"profit","action":"ANSWER","side":"NONE","slots":[{"role":"item","text":5}],"confidence":"low"}',
            '{"meaning":"profit","action":"ANSWER","side":"NONE","slots":[],"confidence":"low"} x',
            '{"meaning":"profit","action":"ANSWER","side":"NONE","slots":[],"confidence":"low",}',
            ' {"meaning" : "profit","action":"ANSWER","side":"NONE","slots":[ ],"confidence":"medium"}\n']


def contract():
    """One json line per answer: what v2b_model_io makes of it, and per (case, answer) what score.py counts."""
    from score import case_outcome
    from v2b_common import load_cases, load_config, label_names, slot_side
    from v2b_model_io import parse_model_output
    labels, q = label_names(), load_config(ROOT / "scripts/experiments/v2_bakeoff/config.json")["qwen"]
    words = {v: k for k, v in q["confidence_map"].items()}

    def parse(raw):
        row, _ = parse_model_output("x", raw, labels, q["confidence_map"], q["guard_side_conflict"])
        slots = [p.split(":", 1) for p in row["slots"].split(";") if ":" in p]
        row["_slots"] = [tuple(s) for s in slots]
        return row

    lines = []
    for raw in raws():
        r = parse(raw)
        if ";" in raw:
            raise SystemExit("a ';' cannot be told apart in the bake-off's slot column")
        lines.append(["parse", raw, r["predicted_meaning"], r["action"], slot_side(r["_slots"]) or "NONE",
                      [list(s) for s in r["_slots"] if s[0] != "side"], words.get(float(r["confidence"]), ""), str(r["valid"]), r["note"]])
    for c in load_cases([CASES])[::3]:
        said = [s for s in c["_slots"] if s[0] != "side"]
        m = c["expected_meaning"] if c["expected_meaning"] != "-" else "none"
        for raw in (answer(m if m != "none" else "profit", side="IN", slots=said), answer(m if m != "none" else "profit", side="OUT", slots=said),
                    answer("entry_gave", side="OUT", slots=[("party", "Nobody Here"), ("amount", "99")]), answer("none", "CLARIFY", slots=said[:1]),
                    answer("none", "UNSUPPORTED"), "broken"):
            o = case_outcome(c, parse(raw))
            lines.append(["score", c["id"], raw] + [str(int(o[k])) for k in ("right", "wrong_dir", "fabricated", "false_confident", "found", "exp_mentions")])
    return "".join(json.dumps(l, ensure_ascii=False) + "\n" for l in lines)


def shape():
    """The bake-off's talk as messages, and its own ChatML prompt: ChatShapeTest holds the Kotlin side to it letter for letter."""
    from v2b_prompt import build_messages, load_examples, to_qwen_prompt
    msgs, mark = build_messages(load_examples()), "Karim ne 500 diye"
    whole = to_qwen_prompt(msgs, mark)
    at = whole.rindex("<|im_start|>user\n" + mark)
    rows = [["message", r, t] for r, t in msgs] + [["chatml", whole[:at], whole[at:]]]
    return "".join(json.dumps(r, ensure_ascii=False) + "\n" for r in rows)


def cases_fault():
    tool = ROOT / "scripts/experiments/v2_exam/validate_exam_cases.py"
    r = subprocess.run([sys.executable, "-I", str(tool), str(CASES)], capture_output=True, text=True)
    return [] if r.returncode == 0 else ["modeltest/testdata/cases.tsv: " + (r.stdout + r.stderr).strip()[:400]]


def main(argv):
    if "--write" in argv:
        FIXTURE.write_text(contract(), encoding="utf-8")
        SHAPE.write_text(shape(), encoding="utf-8")
        print(f"written: {FIXTURE.relative_to(ROOT)}")
        return 0
    files = tracked()
    read = lambda f: (ROOT / f).read_text(encoding="utf-8", errors="replace")
    sources = [f for f in files if f.startswith(("modeltest/src/main/", "modeltest/src/reader/")) and f.endswith((".kt", ".cpp", ".h"))]
    faults = apart(files, read) + private(read, sources) + neutral(read, files) + by_hand(read, files) + cases_fault()
    if FIXTURE.read_text(encoding="utf-8") != contract():
        faults.append("contract.jsonl is not what the bake-off's rules give now: run scripts/check_modeltest.py --write, then make ReadingTest pass")
    if SHAPE.read_text(encoding="utf-8") != shape():
        faults.append("chat_shape.jsonl is not the bake-off's prompt now: run scripts/check_modeltest.py --write")
    for f in faults:
        print("FAIL " + f)
    print(f"model test app: {len(faults)} faults ({len(sources)} sources)")
    return 1 if faults else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
