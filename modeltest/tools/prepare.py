#!/usr/bin/env python3
"""Makes what the model test app takes from the rest of the repository, so nothing is written twice (run by its build.gradle.kts).

    python3 modeltest/tools/prepare.py OUT
    python3 modeltest/tools/prepare.py --lab OUT      # only the prompt, the grammar and the meanings, under OUT/lab (Khata Lab's assets)

OUT/kotlin  the current engine's own source files: the same list scripts/experiments/v2_bakeoff/baseline_dump.sh compiles (every
            Hudhud*.kt, scripts/shared_harness/deps.txt, the harness's three stand-ins, the word names) and two helpers of its tests
            that name a reading. Copies, never edited: a change in the engine is in the next build of the test app.
OUT/assets  the engine's learnt file (sense.bin) and help pages; the bake-off's prompt and grammar, made by its own v2b_prompt.py and
            v2b_model_io.py; the invented test sentences and the invented book made from them.
Standard library only; reads the repository, writes only under OUT.
"""
import hashlib
import json
import re
import shutil
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
PACK = ROOT / "scripts/experiments/v2_bakeoff"
HARNESS = ROOT / "scripts/shared_harness"
MAIN = ROOT / "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data"
TESTS = ROOT / "shared/src/jvmSharedTest/kotlin/com/innovation313/roshankhata/data"
CASES = ROOT / "modeltest/testdata/cases.tsv"
PAGE_FOLDERS = ("values-b+ur+Latn", "values", "values-ur")      # ExamBaselineDump.kt: the pages of a Roman Urdu phone
SENTENCE_MARK = "@@SENTENCE@@"
sys.path.insert(0, str(PACK))


def engine_files():
    deps = [ROOT / l.strip() for l in (HARNESS / "deps.txt").read_text(encoding="utf-8").splitlines() if l.strip() and not l.startswith("#")]
    return sorted(MAIN.glob("Hudhud*.kt")) + deps + sorted((HARNESS / "stubs").glob("*.kt")) + [TESTS / "HudhudShown.kt", TESTS / "HudhudEntities.kt"]


def pages():
    """key, title, body of every help page, its words joined over PAGE_FOLDERS as HudhudRealPages.topics joins them."""
    tongues = []
    for folder in PAGE_FOLDERS:
        text = (ROOT / f"app/src/main/res/{folder}/strings.xml").read_text(encoding="utf-8")
        d = {}
        for name, s in re.findall(r'<string name="([^"]+)"[^>]*>(.*?)</string>', text, re.S):
            s = s.replace("\\'", "'").replace('\\"', '"').replace("&amp;", "&")
            d[name] = re.sub(r"<[^>]+>", "", s).replace("\\n", " ")
        tongues.append(d)
    out = []
    for l in (ROOT / "shared/src/jvmSharedTest/resources/hudhud/pages.tsv").read_text(encoding="utf-8").splitlines():
        if l.strip() and not l.startswith("#"):
            key, title, body = l.split("\t")
            out.append((key, *(" ".join(t.get(n, "") for t in tongues) for n in (title, body))))
    return out


def prompt_parts():
    """(the text every question shares, what stands before the sentence, what stands after it) of the bake-off's own prompt."""
    from v2b_prompt import build_messages, check_no_forbidden, load_examples, to_qwen_prompt
    whole = to_qwen_prompt(build_messages(load_examples()), SENTENCE_MARK)
    if check_no_forbidden(whole):
        raise SystemExit("the prompt names the app or the assistant; fix v2b_prompt.sanitise")
    head, tail = whole.split(SENTENCE_MARK)
    turn = "<|im_start|>user\n"
    if not head.endswith(turn):
        raise SystemExit("the bake-off's prompt changed its shape: prepare.py must be read again")
    return head[:-len(turn)], turn, tail


def write_prompt(assets):
    from v2b_common import load_config, load_labels, label_names
    from v2b_model_io import grammar_gbnf
    from v2b_prompt import sanitise
    write = lambda name, text: (assets / name).write_bytes(text.encode("utf-8"))
    prefix, before, after = prompt_parts()
    grammar = grammar_gbnf(label_names())
    write("prompt.txt", prefix)
    # The same talk before it is put into any model's shape (ChatShape.kt): role, then text, one json pair a line.
    from v2b_prompt import build_messages, load_examples
    write("messages.jsonl", "".join(json.dumps(list(m), ensure_ascii=False) + "\n" for m in build_messages(load_examples())))
    write("prompt_before.txt", before)
    write("prompt_after.txt", after)
    write("grammar.gbnf", grammar)
    write("labels.tsv", "".join(f"{l}\t{sanitise(t)}\n" for l, t in load_labels()))
    write("max_tokens.txt", str(load_config(PACK / "config.json")["qwen"]["max_tokens"]))
    return prefix, before, after, grammar


def words(out):
    """The ordinary words of the app's own texts (Roman Urdu, Urdu, Hindi, English), one a line: the vocabulary the lab's guard over the
    model's words allows (HudhudLabExplain). A Latin word counts only where it stands in small letters, so names stay out."""
    found = set()
    for folder in ("values", "values-b+ur+Latn", "values-ur", "values-hi"):
        text = (ROOT / f"app/src/main/res/{folder}/strings.xml").read_text(encoding="utf-8")
        for s in re.findall(r"<string name=\"[^\"]+\"[^>]*>(.*?)</string>", text, re.S):
            s = re.sub(r"<[^>]+>|%\d*\$?[a-z]|\\\\[nt]|&[a-z]+;|https?://\S+", " ", s).replace("\\'", "'")
            found.update(w for w in re.findall(r"[a-z]+(?![\w'])|[\u0600-\u06ff]+|[\u0900-\u097f]+", s) if len(w) > 1)
    Path(out).write_text("\n".join(sorted(found)) + "\n", encoding="utf-8")
    print(f"khata lab: {len(found)} ordinary words")
    return 0


def lab(out):
    assets = Path(out) / "lab"
    shutil.rmtree(assets, ignore_errors=True)
    assets.mkdir(parents=True)
    words(assets / "words.txt")
    print(f"khata lab: prompt {len(write_prompt(assets)[0])} characters")
    return 0


def main(out):
    from v2b_common import load_cases
    from contender_baseline import make_inputs
    out = Path(out)
    kotlin, assets = out / "kotlin", out / "assets"
    for d in (kotlin, assets):
        shutil.rmtree(d, ignore_errors=True)
        d.mkdir(parents=True)
    names = set()
    for f in engine_files():
        if f.name in names:
            raise SystemExit(f"two engine files are called {f.name}")
        names.add(f.name)
        shutil.copyfile(f, kotlin / f.name)
    subprocess.run([sys.executable, str(HARNESS / "gen_w.py"), str(kotlin / "W.kt")], check=True, stdout=subprocess.DEVNULL)

    write = lambda name, text: (assets / name).write_bytes(text.encode("utf-8"))
    shutil.copyfile(ROOT / "app/src/main/assets/hudhud/sense.bin", assets / "sense.bin")
    write("pages.tsv", "".join("\t".join(p) + "\n" for p in pages()))
    prefix, before, after, grammar = write_prompt(assets)
    shutil.copyfile(CASES, assets / "cases.tsv")
    _, book = make_inputs(load_cases([CASES]))
    write("book.tsv", "".join(f"{b['kind']}\t{b['id']}\t{b['name']}\n" for b in book))
    write("made_of.txt", json.dumps({"prompt": hashlib.sha256((prefix + before + after).encode()).hexdigest()[:12],
                                     "grammar": hashlib.sha256(grammar.encode()).hexdigest()[:12],
                                     "engine": hashlib.sha256((assets / "sense.bin").read_bytes()).hexdigest()[:12]}))
    print(f"model test app: {len(names) + 1} engine files, prompt {len(prefix)} characters, {len(book)} invented names")
    return 0


if __name__ == "__main__":
    if len(sys.argv) == 3 and sys.argv[1] == "--words":
        sys.exit(words(sys.argv[2]))
    sys.exit(lab(sys.argv[2]) if len(sys.argv) == 3 and sys.argv[1] == "--lab" else main(sys.argv[1]) if len(sys.argv) == 2 else 2)
