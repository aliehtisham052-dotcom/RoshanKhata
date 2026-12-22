#!/usr/bin/env python3
"""Contender 2: UNTRAINED Qwen3-0.6B (Q4_K_M) through llama.cpp, answer forced into json by a GBNF grammar.
(Contender 2b, 20 Dec 2026: the same run with `--section qwen35` = untrained Qwen3.5-0.8B; same prompt, same grammar, same validator.)

    python3 -I contender_qwen.py predict --exam EXAM.tsv [--exam MORE.tsv] --out OUT/pred_qwen.tsv [--backend llama_cpp_python|llama_server|fake]
    python3 -I contender_qwen.py prompt-check [--exam EXAM.tsv ...]      # leak-checks the few-shot examples and prints the prompt size only

No training of any kind. The model gets the existing meanings (docs/hudhud-label-map.tsv) and a few invented examples
(prompt_examples.tsv); it proposes meaning, side, action and slot mentions; the pack validates the reply (v2b_model_io.parse_model_output).
Nothing is sent out: backend llama_cpp_python runs inside this process; backend llama_server starts llama-server on 127.0.0.1 only
(loopback, no outside connection). Heavy imports are lazy, so the unit tests need no model.
"""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))   # run with python -I: the pack's own folder is added on purpose
import argparse
import hashlib
import json
import os
import subprocess
import sys
import time
import urllib.request
from pathlib import Path

from v2b_common import (PACK, file_size, label_names, licence_line, load_cases, load_config, make_prediction, peak_ram_bytes,
                        write_meta, write_predictions)
from v2b_model_io import grammar_gbnf, parse_model_output, render_answer
from v2b_prompt import (build_messages, check_no_forbidden, leak_check_examples, load_examples, to_qwen_prompt)

STOP = ["<|im_end|>"]


def resolve(cfg, rel):
    p = Path(rel)
    return p if p.is_absolute() else PACK / p


def pick_model(cfg):
    """The first existing file of qwen.model_file (a path or a list of paths); else the first one (so the error names it)."""
    c = cfg["qwen"]["model_file"]
    paths = [resolve(cfg, x) for x in (c if isinstance(c, list) else [c])]
    return next((p for p in paths if p.exists()), paths[0])


def clean_sentence(s):
    """The sentence as the model sees it: one line, and no chat-control marks that could end a turn early."""
    return " ".join(s.replace("<|", " ").replace("|>", " ").split())


# ---------------------------------------------------------------------------------------------------------------- backends
class PythonBackend:
    """llama-cpp-python, in this process (pip install llama-cpp-python; see README for the prebuilt CPU wheel)."""
    name = "llama_cpp_python"

    def __init__(self, model_path, gbnf, n_ctx, n_threads, max_tokens):
        from llama_cpp import Llama, LlamaGrammar          # lazy: only the laptop run needs it
        self.version = __import__("llama_cpp").__version__
        self.llm = Llama(model_path=str(model_path), n_ctx=n_ctx, n_threads=(n_threads or None), verbose=False)
        self.grammar = LlamaGrammar.from_string(gbnf)
        self.max_tokens = max_tokens
        self.pid = None

    def complete(self, prompt):
        r = self.llm(prompt, grammar=self.grammar, max_tokens=self.max_tokens, temperature=0.0, stop=STOP)
        return r["choices"][0]["text"]

    def close(self):
        pass


class ServerBackend:
    """llama-server (the official binary) on 127.0.0.1 only. The pack starts it and stops it; nothing leaves the machine."""
    name = "llama_server"

    def __init__(self, exe, model_path, gbnf, n_ctx, n_threads, max_tokens, port):
        self.gbnf, self.max_tokens, self.port = gbnf, max_tokens, port
        cmd = [str(exe), "-m", str(model_path), "--host", "127.0.0.1", "--port", str(port), "-c", str(n_ctx)]
        if n_threads:
            cmd += ["-t", str(n_threads)]
        self.proc = subprocess.Popen(cmd, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        self.pid = self.proc.pid
        self.version = "llama-server " + str(exe)
        for _ in range(240):                                  # up to ~2 minutes to load the model
            if self.proc.poll() is not None:
                raise RuntimeError("llama-server stopped while loading the model")
            try:
                with urllib.request.urlopen(f"http://127.0.0.1:{port}/health", timeout=2) as r:
                    if r.status == 200:
                        return
            except Exception:
                time.sleep(0.5)
        raise RuntimeError("llama-server did not become ready")

    def complete(self, prompt):
        body = json.dumps({"prompt": prompt, "grammar": self.gbnf, "n_predict": self.max_tokens, "temperature": 0.0,
                           "cache_prompt": True, "stop": STOP}).encode("utf-8")
        req = urllib.request.Request(f"http://127.0.0.1:{self.port}/completion", data=body, headers={"Content-Type": "application/json"})
        with urllib.request.urlopen(req, timeout=60) as r:
            return json.loads(r.read().decode("utf-8"))["content"]

    def close(self):
        self.proc.terminate()


class FakeBackend:
    """A stand-in for the model, for tests and for a dry run of the whole pipeline (marked 'fake' in the meta; its numbers mean nothing).
    It reads the last sentence of the prompt and answers by three tiny rules, and sometimes writes a broken reply on purpose."""
    name = "fake"
    pid = None
    version = "fake-1"

    def __init__(self, break_every=0):
        self.n, self.break_every = 0, break_every

    def close(self):
        pass

    def complete(self, prompt):
        self.n += 1
        sentence = prompt.rsplit("<|im_start|>user\n", 1)[1].split("<|im_end|>", 1)[0]
        if self.break_every and self.n % self.break_every == 0:
            return '{"meaning": "entry_got", "action"'                      # cut off: an invalid reply
        low = sentence.lower()
        digits = "".join(ch if ch.isdigit() else " " for ch in sentence).split()
        words = sentence.split()
        amount = [("amount", digits[0])] if digits else []
        party = [("party", words[0])] if words and not words[0].isdigit() else []
        if " ne " in f" {low} " and digits and "nahi" not in low:
            return render_answer("entry_got", "ANSWER", "IN", party + amount)
        if " ko " in f" {low} " and digits and "nahi" not in low:
            return render_answer("entry_gave", "ANSWER", "OUT", party + amount)
        if "balance" in low or "hisaab" in low:
            return render_answer("party_balance", "ANSWER", "NONE", party)
        if digits:
            return render_answer(None, "CLARIFY", "NONE", party + amount)
        return render_answer(None, "UNSUPPORTED", "NONE", [])


# ---------------------------------------------------------------------------------------------------------------- the run
def find_llama_server(folder):
    """The llama-server program under folder, or None. Only a file named exactly llama-server (.exe on Windows) counts: a recent
    llama.cpp zip also holds llama-server-impl.dll, which sorts BEFORE llama-server.exe and was wrongly picked first (found 22 Dec 2026)."""
    for p in sorted(Path(folder).rglob("llama-server*")):
        if p.is_file() and p.stem == "llama-server" and p.suffix in ("", ".exe"):
            return p
    return None


def make_backend(cfg, name, labels):
    q = cfg["qwen"]
    gbnf = grammar_gbnf(labels)
    if name == "fake":
        return FakeBackend(), gbnf
    model = pick_model(cfg)
    if not model.exists():
        raise SystemExit(f"Model file not found: {model}\nRun download_models.py (see README) and then --quantize; nothing is fetched by this script.")
    if name == "llama_cpp_python":
        return PythonBackend(model, gbnf, q["n_ctx"], q["n_threads"], q["max_tokens"]), gbnf
    if name == "llama_server":
        exe = find_llama_server(resolve(cfg, cfg["paths"]["llama_dir"]))
        if exe is None:
            raise SystemExit("llama-server not found under paths.llama_dir (see README step for the llama.cpp binaries)")
        return ServerBackend(exe, model, gbnf, q["n_ctx"], q["n_threads"], q["max_tokens"], q["server_port"]), gbnf
    raise SystemExit(f"unknown backend {name!r}")


def run(cases, backend, labels, examples, cfg, progress=True):
    """Prediction rows for all cases. Latency is the model call only, per sentence."""
    q = cfg["qwen"]
    msgs = build_messages(examples)
    bad = check_no_forbidden(" ".join(c for _, c in msgs))
    if bad:
        raise SystemExit(f"prompt contains forbidden name(s) {bad}; fix v2b_prompt.sanitise")
    backend.complete(to_qwen_prompt(msgs, "salaam alaikum"))          # warm-up: loads the shared prefix into the cache, result dropped
    preds, t_all = [], time.perf_counter()
    for i, c in enumerate(cases, 1):
        prompt = to_qwen_prompt(msgs, clean_sentence(c["text"]))
        t0 = time.perf_counter()
        try:
            raw = backend.complete(prompt)
            ms = (time.perf_counter() - t0) * 1000
            row, _ = parse_model_output(c["id"], raw, labels, q["confidence_map"], q["guard_side_conflict"], ms)
        except Exception as e:                                         # a crash on one sentence is an invalid output, never a stop
            ms = (time.perf_counter() - t0) * 1000
            row = make_prediction(c["id"], "-", (), "UNSUPPORTED", 0.0, ms, 0, "exception:" + type(e).__name__)
        preds.append(row)
        if progress and i % 25 == 0:
            print(f"  qwen: {i}/{len(cases)} sentences", flush=True)
    return preds, time.perf_counter() - t_all


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    sub = ap.add_subparsers(dest="cmd", required=True)
    p1 = sub.add_parser("predict")
    p1.add_argument("--exam", action="append", required=True)
    p1.add_argument("--out", required=True)
    p1.add_argument("--backend")
    p1.add_argument("--config")
    p1.add_argument("--section", default="qwen", help="config section of the model: qwen (Qwen3-0.6B) or qwen35 (Qwen3.5-0.8B); its keys replace those of qwen")
    p2 = sub.add_parser("prompt-check")
    p2.add_argument("--exam", action="append", default=[])
    p2.add_argument("--config")
    p2.add_argument("--section", default="qwen")
    a = ap.parse_args(argv)
    cfg = load_config(a.config)
    if a.section != "qwen":                       # a second Qwen: same pipeline and prompt, its own model file and settings
        if a.section not in cfg:
            raise SystemExit(f"config has no section {a.section!r}")
        cfg["qwen"] = {**cfg["qwen"], **{k: v for k, v in cfg[a.section].items() if not k.startswith("_")}}
    labels = label_names()
    examples = load_examples(resolve(cfg, cfg["qwen"]["examples_file"]))
    cases = load_cases(a.exam) if a.exam else []
    problems = leak_check_examples(examples, [c["text"] for c in cases])
    if problems:
        print(f"STOP: {len(problems)} prompt example(s) match the bank, the dev pairs or the exam (leakcheck):", file=sys.stderr)
        for origin, level, ref in problems:
            print(f"  {origin}\t{level}\t{ref}", file=sys.stderr)
        return 1
    msgs = build_messages(examples)
    print(f"prompt examples clean ({len(examples)} examples, {len(labels)} meanings, {len(cases)} exam sentences checked)")
    if a.cmd == "prompt-check":
        print(f"prompt prefix: {sum(len(c) for _, c in msgs)} characters; forbidden names: {check_no_forbidden(' '.join(c for _, c in msgs)) or 'none'}")
        return 0
    name = a.backend or cfg["qwen"]["backend"]
    t0 = time.perf_counter()
    backend, gbnf = make_backend(cfg, name, labels)
    load_s = time.perf_counter() - t0
    try:
        preds, run_s = run(cases, backend, labels, examples, cfg)
        ram = peak_ram_bytes(backend.pid) if backend.pid else peak_ram_bytes()
    finally:
        backend.close()
    write_predictions(a.out, preds)
    model = pick_model(cfg)
    real = name != "fake" and model.exists()
    src = resolve(cfg, cfg["qwen"]["source_file"])
    write_meta(a.out, {
        "model_file": str(model) if real else "FAKE (no model; pipeline test only)",
        "model_size_bytes": file_size(model) if real else None,
        "licence": licence_line(model) if real else "n/a (fake)",
        "peak_ram_bytes": ram, "load_seconds": round(load_s, 2), "run_seconds": round(run_s, 2),
        "versions": {"backend": name, "backend_version": getattr(backend, "version", None), "python": sys.version.split()[0]},
        "prompt_sha256": hashlib.sha256(json.dumps(msgs, ensure_ascii=False).encode("utf-8")).hexdigest(),
        "grammar_sha256": hashlib.sha256(gbnf.encode("utf-8")).hexdigest(),
        "notes": ("quantised from " + src.name + " by llama-quantize; " if real and src.exists() else "") + "untrained; confidence is the model's own word (high/medium/low), not calibrated",
    })
    print(f"qwen predictions: {len(preds)} sentences, load {load_s:.1f} s, run {run_s:.1f} s -> {a.out}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
