#!/usr/bin/env python3
"""Reads the built test APK: no permission, its own package, every native library it needs, no model inside. check_apk.py APK AAPT2"""
import re
import subprocess
import sys
import zipfile

NEED = {"arm64-v8a": ["libmodeltest.so", "libllama.so", "libggml.so", "libggml-base.so", "libc++_shared.so", "libggml-cpu-android_armv8.2_2.so", "libggml-cpu-android_armv8.0_1.so"],
        "x86_64": ["libmodeltest.so", "libllama.so", "libggml.so", "libggml-base.so", "libc++_shared.so", "libggml-cpu-x64.so"]}
ASSETS = ["prompt.txt", "prompt_before.txt", "prompt_after.txt", "grammar.gbnf", "labels.tsv", "cases.tsv", "book.tsv", "pages.tsv", "sense.bin", "made_of.txt", "max_tokens.txt",
          "llama.cpp-LICENSE.txt"]


def faults(names, badging):
    out = [f"missing lib/{abi}/{l}" for abi, libs in NEED.items() for l in libs if f"lib/{abi}/{l}" not in names]
    out += [f"missing assets/{a}" for a in ASSETS if f"assets/{a}" not in names]
    out += [f"a model file inside: {n}" for n in names if n.endswith(".gguf")]
    if not re.search(r"^package: name='com\.innovation313\.modeltest'", badging, re.M):
        out.append("the package is not com.innovation313.modeltest")
    out += ["a permission is asked for: " + p for p in re.findall(r"^uses-permission[^:]*: (.*)$", badging, re.M)]
    return out


if __name__ == "__main__":
    with zipfile.ZipFile(sys.argv[1]) as z:
        found = faults(set(z.namelist()), subprocess.run([sys.argv[2], "dump", "badging", sys.argv[1]], capture_output=True, text=True, check=True).stdout)
    for x in found:
        print("::error::" + x)
    print(f"{sys.argv[1]}: {len(found)} faults")
    sys.exit(1 if found else 0)
