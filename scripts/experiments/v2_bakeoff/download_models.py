#!/usr/bin/env python3
"""The ONLY step of the pack that touches the network, and only when the owner runs it by hand. Standard library only.

    python3 -I download_models.py SET            # prints EXACTLY which URLs it will fetch, then waits for the owner to type yes
    python3 -I download_models.py quantize       # no network: makes Qwen3-0.6B-Q4_K_M.gguf from the official Q8_0 with llama-quantize

SET is one of
    qwen-q4km-unsloth   Qwen3-0.6B-Q4_K_M.gguf (about 397 MB) from the unsloth repo: a third-party file, apache-2.0 on its page
    qwen35-iq4xs-unsloth Qwen3.5-0.8B-IQ4_XS.gguf (about 493 MB; the standard Q4_K_M of that repo is 533 MB, over the 500 MB cap) from the unsloth repo, apache-2.0 on its page
    qwen-q8-official    Qwen3-0.6B-Q8_0.gguf (639 MB) from the official Qwen repo; then `quantize` makes the Q4_K_M here
    distilbert          distilbert/distilbert-base-multilingual-cased (config, weights, tokenizer files), apache-2.0
    llama-cpp           the Windows CPU build of llama.cpp (llama-quantize, llama-server): two questions (release list, then the zip)
    custom --repo ID --file NAME [--file NAME ...] [--dest DIR]     any other file of a Hugging Face repo you name yourself
Nothing else is fetched. No account, no token, no cookie, no personal data is sent: only the URL and a generic User-Agent.
Every file is checked after download (size and SHA-256 are written to models/download_log.tsv); a licence line is read from the
downloaded README.md / LICENSE (v2b_common.licence_line), never from memory.
"""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))   # run with python -I: the pack's own folder is added on purpose
import argparse
import json
import re
import shutil
import subprocess
import sys
import time
import urllib.request
import zipfile
from pathlib import Path

from v2b_common import PACK, file_size, licence_line, load_config, sha256_file

UA = "model-download/1.0"
HF = "https://huggingface.co"
SETS = {
    "qwen-q4km-unsloth": {"dest": "models/Qwen3-0.6B-GGUF-unsloth", "approx_mb": 397, "files": [
        f"{HF}/unsloth/Qwen3-0.6B-GGUF/resolve/main/Qwen3-0.6B-Q4_K_M.gguf", f"{HF}/unsloth/Qwen3-0.6B-GGUF/resolve/main/README.md"]},
    "qwen35-iq4xs-unsloth": {"dest": "models/Qwen3.5-0.8B-GGUF-unsloth", "approx_mb": 493, "files": [
        f"{HF}/unsloth/Qwen3.5-0.8B-GGUF/resolve/main/Qwen3.5-0.8B-IQ4_XS.gguf", f"{HF}/unsloth/Qwen3.5-0.8B-GGUF/resolve/main/README.md"]},
    "qwen-q8-official": {"dest": "models/Qwen3-0.6B-GGUF", "approx_mb": 639, "files": [
        f"{HF}/Qwen/Qwen3-0.6B-GGUF/resolve/main/Qwen3-0.6B-Q8_0.gguf", f"{HF}/Qwen/Qwen3-0.6B-GGUF/resolve/main/LICENSE",
        f"{HF}/Qwen/Qwen3-0.6B-GGUF/resolve/main/README.md"]},
    "distilbert": {"dest": "models/distilbert-base-multilingual-cased", "approx_mb": 560, "files": [
        f"{HF}/distilbert/distilbert-base-multilingual-cased/resolve/main/{n}" for n in
        ("config.json", "model.safetensors", "tokenizer.json", "tokenizer_config.json", "vocab.txt", "README.md")]},
}
LLAMA_API = "https://api.github.com/repos/ggml-org/llama.cpp/releases/latest"
BAD_ASSET = re.compile(r"cuda|vulkan|hip|sycl|opencl|arm64|aarch64|cudart|kompute|openvino", re.I)


def pick_windows_cpu_asset(assets):
    """The one release asset that is the Windows x64 CPU zip, from [(name, url, size)]; None if none or more than one fits equally."""
    ok = [a for a in assets if a[0].endswith(".zip") and "win" in a[0].lower() and "x64" in a[0].lower() and not BAD_ASSET.search(a[0])]
    cpu = [a for a in ok if "cpu" in a[0].lower()] or [a for a in ok if "avx2" in a[0].lower()]
    return cpu[0] if len(cpu) == 1 else None


def ask_yes(question, yes):
    if yes:
        print(question + " yes (given on the command line)")
        return True
    try:
        return input(question + " Type yes to go on: ").strip().lower() == "yes"
    except EOFError:
        return False


def fetch(url, dest_dir, log_rows):
    dest_dir.mkdir(parents=True, exist_ok=True)
    name = url.rsplit("/", 1)[1]
    part = dest_dir / (name + ".part")
    req = urllib.request.Request(url, headers={"User-Agent": UA})
    t0, got = time.time(), 0
    with urllib.request.urlopen(req, timeout=60) as r, open(part, "wb") as f:
        final = r.geturl()
        while True:
            chunk = r.read(1 << 20)
            if not chunk:
                break
            f.write(chunk)
            got += len(chunk)
            if got % (50 << 20) < (1 << 20):
                print(f"    {name}: {got / 1e6:.0f} MB", flush=True)
    target = dest_dir / name
    part.replace(target)
    log_rows.append((url, final.split("/")[2], got, sha256_file(target), time.strftime("%Y-%m-%d %H:%M")))
    print(f"  fetched {name}: {got} bytes in {time.time() - t0:.0f} s (final host {final.split('/')[2]})")


def write_log(models_dir, rows):
    log = models_dir / "download_log.tsv"
    new = not log.exists()
    with open(log, "a", encoding="utf-8") as f:
        if new:
            f.write("url\tfinal_host\tbytes\tsha256\twhen\n")
        for r in rows:
            f.write("\t".join(str(x) for x in r) + "\n")


def download_set(name, files, dest, approx_mb, models_dir, yes):
    print(f"\nSet {name}: about {approx_mb} MB in total. These {len(files)} URLs will be fetched, and nothing else:")
    for u in files:
        print("   ", u)
    print(f"They are saved in {dest}. A download may be redirected to a file host of Hugging Face; the final host is printed.")
    if not ask_yes("Do you agree to fetch exactly these?", yes):
        print("Stopped. Nothing was fetched.")
        return 2
    rows = []
    for u in files:
        try:
            fetch(u, dest, rows)
        except Exception as e:
            print(f"  FAILED {u}: {type(e).__name__}: {e}")
            write_log(models_dir, rows)
            return 1
    write_log(models_dir, rows)
    for f in sorted(dest.iterdir()):
        if f.suffix in (".gguf", ".safetensors"):
            print(f"  file on disk: {f.name} = {file_size(f)} bytes ({file_size(f) / 1e6:.1f} MB)")
    print("  licence:", licence_line(dest))
    return 0


def download_llama(models_dir, dest, yes):
    print("\nStep 1 of 2: ask GitHub which release files exist. ONE URL will be fetched (a small json page):")
    print("   ", LLAMA_API)
    if not ask_yes("Do you agree?", yes):
        print("Stopped. Nothing was fetched.")
        return 2
    req = urllib.request.Request(LLAMA_API, headers={"User-Agent": UA, "Accept": "application/vnd.github+json"})
    with urllib.request.urlopen(req, timeout=60) as r:
        rel = json.loads(r.read().decode("utf-8"))
    assets = [(a["name"], a["browser_download_url"], a["size"]) for a in rel.get("assets", [])]
    pick = pick_windows_cpu_asset(assets)
    print(f"Release {rel.get('tag_name')}: {len(assets)} files. Windows CPU zips seen: {[a[0] for a in assets if 'win' in a[0].lower()]}")
    if pick is None:
        print("I could not pick exactly one Windows x64 CPU zip. Open https://github.com/ggml-org/llama.cpp/releases, download it by hand, unzip it into " + str(dest))
        return 1
    print(f"\nStep 2 of 2: this ONE file will be fetched ({pick[2] / 1e6:.0f} MB):\n    {pick[1]}")
    if not ask_yes("Do you agree?", yes):
        print("Stopped.")
        return 2
    rows = []
    fetch(pick[1], dest, rows)
    write_log(models_dir, rows)
    z = dest / pick[0]
    with zipfile.ZipFile(z) as zf:
        for m in zf.namelist():
            if m.startswith("/") or ".." in Path(m).parts:
                raise SystemExit("unsafe path in zip: " + m)
        zf.extractall(dest)
    print("  unzipped into", dest)
    return 0


def quantize(cfg):
    """No network. llama-quantize SRC DST Q4_K_M (the official file is already Q8_0, so --allow-requantize is needed; a re-quantised file is a
    little worse than one made from F16: say so in the result). Prints the measured size against the owner's cap."""
    q, paths = cfg["qwen"], cfg["paths"]
    root = lambda p: Path(p) if Path(p).is_absolute() else PACK / p
    src = root(q["source_file"])
    cands = q["model_file"] if isinstance(q["model_file"], list) else [q["model_file"]]
    dst = root(cands[-1])
    exe = next(iter(sorted(root(paths["llama_dir"]).rglob("llama-quantize*"))), None)
    if not src.exists():
        raise SystemExit(f"Source file not found: {src}  (run: download_models.py qwen-q8-official)")
    if exe is None:
        raise SystemExit("llama-quantize not found under paths.llama_dir (run: download_models.py llama-cpp)")
    cmd = [str(exe), "--allow-requantize", str(src), str(dst), q["quantize_to"]]
    print("running:", " ".join(cmd))
    subprocess.run(cmd, check=True)
    size = file_size(dst)
    cap = cfg["gate"]["device_targets"]["model_size_cap_mb"] * 1e6
    verdict = "within" if size <= cap else "OVER"
    print(f"{dst.name}: {size} bytes ({size / 1e6:.1f} MB) measured from the file; the owner's cap is about {cap / 1e6:.0f} MB: {verdict} the cap.")
    log = root(paths["models_dir"]) / "quantize_log.tsv"
    with open(log, "a", encoding="utf-8") as f:
        f.write(f"{time.strftime('%Y-%m-%d %H:%M')}\t{src.name}\t{dst.name}\t{q['quantize_to']}\t{size}\t{sha256_file(dst)}\n")
    return 0


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("what", help="qwen-q4km-unsloth | qwen35-iq4xs-unsloth | qwen-q8-official | distilbert | llama-cpp | custom | quantize")
    ap.add_argument("--repo")
    ap.add_argument("--file", action="append", default=[])
    ap.add_argument("--dest")
    ap.add_argument("--yes", action="store_true", help="for tests only: skips the question. The owner does NOT use this.")
    ap.add_argument("--config")
    a = ap.parse_args(argv)
    cfg = load_config(a.config)
    models = PACK / cfg["paths"]["models_dir"] if not Path(cfg["paths"]["models_dir"]).is_absolute() else Path(cfg["paths"]["models_dir"])
    models.mkdir(parents=True, exist_ok=True)
    if a.what == "quantize":
        return quantize(cfg)
    if a.what == "llama-cpp":
        return download_llama(models, models / "llama.cpp", a.yes)
    if a.what == "custom":
        if not a.repo or not a.file:
            raise SystemExit("custom needs --repo OWNER/NAME and at least one --file NAME")
        files = [f"{HF}/{a.repo}/resolve/main/{n}" for n in a.file]
        return download_set("custom", files, Path(a.dest) if a.dest else models / a.repo.split("/")[1], "unknown", models, a.yes)
    if a.what not in SETS:
        raise SystemExit(f"unknown set {a.what!r}; choose one of {sorted(SETS)} or llama-cpp, custom, quantize")
    s = SETS[a.what]
    return download_set(a.what, s["files"], PACK / s["dest"], s["approx_mb"], models, a.yes)


if __name__ == "__main__":
    sys.exit(main())
