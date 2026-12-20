#!/usr/bin/env python3
"""One run of the laptop bake-off: checks the exam, runs the three contenders on the SAME exam files, prints one table and the
GO / NO-GO of master plan v2 section 6. Standard library only (the contenders import their own heavy libraries, each in its own process,
so each peak RAM is its own).

    python3 -I run_all.py --exam MY_EXAM.tsv [--exam MORE.tsv] [--only baseline,qwen,qwen35,encoder] [--config config.json] [--dry-run]

Reads only the files named on the command line (or paths.exam_files / paths.private_train_dir of the config) and the repository's own
bank, label map and sense.bin. Sends nothing out. Writes only to out_dir: predictions (readings, no sentence), results.json and
report.txt (counts and case ids only).

Exam cases whose split is DEV were used to set thresholds, so the gate is counted on the others (SEALED and OWNER160); the DEV cases are
shown in a second table for information. A case with an empty split counts in the gate set.
"""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))   # run with python -I: the pack's own folder is added on purpose
import argparse
import json
import shutil
import subprocess
import time
from pathlib import Path

import gate as G
import score as S
from v2b_common import (BANK, DEV_PAIRS, PACK, import_exam_tool, load_cases, load_config, read_meta, read_predictions, sha256_file)

CONTENDERS = ("baseline", "qwen", "qwen35", "encoder")
PRIVACY = """
Privacy: this run reads ONLY the exam file(s) you name and the repository's own bank, label map and sense.bin.
It sends nothing out (no telemetry, no network; only download_models.py touches the network, by hand, after your yes).
Results are counts and case ids. No sentence is printed or saved by this run.
"""


def out_path(cfg, rel):
    p = Path(rel)
    return p if p.is_absolute() else PACK / p


def check_exam(files, expected_hashes, force):
    """Hash, validate and leak-check the exam. Prints counts and ids only. Returns True if the run may go on."""
    ok = True
    for i, f in enumerate(files):
        h = sha256_file(f)
        want = expected_hashes[i] if i < len(expected_hashes) else ""
        print(f"exam file {i + 1}: sha256 {h}")
        if want and want != h:
            print("  STOP: this is not the file whose hash was written down; the run is void (docs/v2-exam-spec.md section 5).")
            ok = False
    if not ok:
        return False
    cases = load_cases(files)
    v = import_exam_tool("validate_exam_cases")
    try:
        rows = [r for f in files for r in v.read(f)]
    except ValueError as e:
        print(f"STOP: {e}")
        return False
    problems = v.check(rows)
    print(f"exam cases: {len(cases)}; spec problems: {len(problems)}")
    for who, what in problems[:30]:
        print(f"  {who}\t{what}")
    lk = import_exam_tool("leakcheck")
    refs = [lk.Reference("bank", lk.read_sentences(BANK)), lk.Reference("pairs", lk.read_sentences(DEV_PAIRS))]
    hits = [(o, [h for h in hs if h[1] in ("exact", "normalised", "near")]) for o, _, hs in lk.check([(c["id"], c["text"]) for c in cases], refs)]
    hits = [(o, hs) for o, hs in hits if hs]
    print(f"exam cases that equal or nearly equal a bank or dev-pair sentence: {len(hits)}")
    for o, hs in hits[:30]:
        print(f"  {o}\t{hs[0][0]}\t{hs[0][1]}")
    if (problems or hits) and not force:
        print("STOP: fix the file first (or run with --force to see the numbers anyway; such a run does not count for the gate).")
        return False
    return True


RUN_WIN = PACK.parents[1] / "shared_harness" / "run_win.py"


def find_bash():
    """Git Bash on Windows (WSL's bash.exe in System32 would not do); else the first bash on PATH."""
    if os.name == "nt":
        for base in (os.environ.get("ProgramFiles"), os.environ.get("ProgramFiles(x86)"), os.environ.get("LOCALAPPDATA")):
            for sub in ("Git/bin/bash.exe", "Programs/Git/bin/bash.exe"):
                if base and (Path(base) / sub).exists():
                    return str(Path(base) / sub)
        return None
    return shutil.which("bash")


def run_cmd(args, label):
    t0 = time.time()
    print(f"\n--- {label} ---", flush=True)
    r = subprocess.run([sys.executable, "-X", "utf8", "-I"] + args)
    print(f"--- {label}: exit {r.returncode}, {time.time() - t0:.0f} s ---", flush=True)
    return r.returncode == 0


def run_baseline(cfg, exam, out, config_args):
    dump = out_path(cfg, cfg["baseline"]["dump_file"])
    py = str(PACK / "contender_baseline.py")
    if not dump.exists():
        if not run_cmd([py, "inputs", *[x for e in exam for x in ("--exam", e)], "--out-dir", str(out)], "baseline: inputs"):
            return None
        win = [sys.executable, "-X", "utf8", "-I", str(RUN_WIN), "baseline", str(out / "baseline_cases.tsv"), str(out / "baseline_book.tsv"), str(dump)]
        if os.name == "nt":                                           # Windows: the Python launcher (BC-1454), no Git Bash needed
            print("running the Kotlin harness with run_win.py (first compile takes a minute or two)...", flush=True)
            r = subprocess.run(win)
            if r.returncode != 0:
                print(f"baseline: the Kotlin harness failed (exit {r.returncode}); the message above says what is missing. Fix it and run this again, or run it by hand:\n  "
                      + subprocess.list2cmdline(win))
                return None
            return finish_baseline(py, exam, dump, out, config_args)
        bash, java = find_bash(), shutil.which("java")
        sh = PACK / "baseline_dump.sh"
        posix = lambda p: Path(p).as_posix()                        # Git Bash wants C:/Users/..., not C:\\Users\\...
        manual = f'bash "{posix(sh)}" "{posix(out / "baseline_cases.tsv")}" "{posix(out / "baseline_book.tsv")}" "{posix(dump)}"'
        if bash and java:
            print("running the Kotlin harness (first compile takes a minute or two)...", flush=True)
            r = subprocess.run([bash, posix(sh), posix(out / "baseline_cases.tsv"), posix(out / "baseline_book.tsv"), posix(dump)])
            if r.returncode != 0:
                print(f"baseline: the Kotlin harness failed (exit {r.returncode}). Run it by hand and then run this again:\n  {manual}")
                return None
        else:
            print("baseline: Java or bash was not found on this machine. Run this on a machine that has them, then copy the dump file to "
                  f"{dump} and run again:\n  {manual}")
            return None
    return finish_baseline(py, exam, dump, out, config_args)


def finish_baseline(py, exam, dump, out, config_args):
    pred = out / "pred_baseline.tsv"
    ok = run_cmd([py, "convert", *[x for e in exam for x in ("--exam", e)], "--dump", str(dump), "--out", str(pred), *config_args], "baseline: convert")
    return pred if ok else None


def run_qwen(cfg, exam, out, config_args, dry, section="qwen"):
    pred = out / f"pred_{section}.tsv"
    args = [str(PACK / "contender_qwen.py"), "predict", *[x for e in exam for x in ("--exam", e)], "--out", str(pred), *config_args]
    if section != "qwen":
        args += ["--section", section]
    if dry:
        args += ["--backend", "fake"]
    label = "untrained Qwen3-0.6B" if section == "qwen" else "untrained Qwen3.5-0.8B"
    return pred if run_cmd(args, f"{section} ({label})" + (" [FAKE backend, dry run]" if dry else "")) else None


def run_encoder(cfg, exam, out, config_args, yes):
    pred = out / "pred_encoder.tsv"
    args = [str(PACK / "contender_encoder.py"), "all", *[x for e in exam for x in ("--exam", e)], "--out", str(pred), *config_args]
    if yes:
        args.append("--yes")
    return pred if run_cmd(args, "encoder (fine-tuned, closed-set classifier)") else None


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--exam", action="append")
    ap.add_argument("--only", default=",".join(CONTENDERS))
    ap.add_argument("--config")
    ap.add_argument("--dry-run", action="store_true", help="fake model for contender 2 and no encoder: tests the pipeline only, numbers mean nothing")
    ap.add_argument("--yes-rechecked", action="store_true", help="you re-checked the training-data rule (skips the typed question before encoder training)")
    ap.add_argument("--force", action="store_true")
    a = ap.parse_args(argv)
    print(PRIVACY)
    cfg = load_config(a.config)
    exam = a.exam or cfg["paths"]["exam_files"]
    if not exam:
        raise SystemExit("No exam file: give --exam FILE (or set paths.exam_files in config.local.json).")
    exam = [str(Path(e)) for e in exam]
    if not check_exam(exam, cfg["paths"].get("exam_sha256", []), a.force):
        return 3
    out = out_path(cfg, cfg["paths"]["out_dir"])
    out.mkdir(parents=True, exist_ok=True)
    config_args = ["--config", a.config] if a.config else []
    want = [x.strip() for x in a.only.split(",") if x.strip()]
    preds = {}
    if "baseline" in want:
        p = run_baseline(cfg, exam, out, config_args)
        preds["baseline"] = p
    if "qwen" in want:
        preds["qwen"] = run_qwen(cfg, exam, out, config_args, a.dry_run)
    if "qwen35" in want:
        preds["qwen35"] = run_qwen(cfg, exam, out, config_args, a.dry_run, "qwen35")
    if "encoder" in want:
        if a.dry_run:
            print("\n(dry run: the encoder is not trained)")
            preds["encoder"] = None
        else:
            preds["encoder"] = run_encoder(cfg, exam, out, config_args, a.yes_rechecked)
    cases = load_cases(exam)
    gate_cases = [c for c in cases if c.get("split") != "DEV"]
    dev_cases = [c for c in cases if c.get("split") == "DEV"]
    results, dev_results = {}, {}
    for name in CONTENDERS:
        p = preds.get(name)
        if p is None or not Path(p).exists():
            continue
        pr = read_predictions(p)
        meta = read_meta(p)
        results[name] = S.score(gate_cases, pr, meta)
        if dev_cases:
            dev_results[name] = S.score(dev_cases, pr, meta)
    report = []
    if not results:
        print("\nNo contender produced predictions; nothing to score.")
        return 1
    report.append(f"Exam: {len(gate_cases)} cases in the gate set (SEALED + OWNER160 + no split); {len(dev_cases)} DEV cases used for thresholds are listed separately.")
    if a.dry_run or a.force:
        report.append("*** DRY RUN / FORCED: these numbers do not count for the gate. ***")
    report.append("\nTABLE (gate set)\n" + S.format_table(results))
    verdicts = {}
    for name, r in results.items():
        text, v = G.format_gate(name, r, cfg["gate"])
        verdicts[name] = v
        report.append("\n" + text)
    if dev_results:
        report.append("\nTABLE (DEV cases, information only; thresholds were tuned on these)\n" + S.format_table(dev_results))
    missing = [n for n in CONTENDERS if n not in results and n in want]
    if missing:
        report.append(f"\nNot run or failed: {', '.join(missing)} (see the messages above).")
    text = "\n".join(report)
    print("\n" + text)
    (out / "report.txt").write_text(text, encoding="utf-8")
    (out / "results.json").write_text(json.dumps({"gate_set": results, "dev_set": dev_results}, indent=2, ensure_ascii=False, sort_keys=True), encoding="utf-8")
    print(f"\nSaved: {out / 'report.txt'} and {out / 'results.json'} (counts and ids only: safe to show Claude).")
    return 0


if __name__ == "__main__":
    sys.exit(main())
