#!/usr/bin/env python3
"""Contender 3: a SMALL FINE-TUNED ENCODER (multilingual DistilBERT or MuRIL class; the model id is a config value) with a hashed char
n-gram branch and four heads: meaning, direction, polarity, action. CPU only. A closed-set classifier of the existing meanings, NOT a
general assistant (see encoder_data.BANNER, which is printed and must be answered before training).

    python3 -I contender_encoder.py train     --exam EXAM.tsv [...] [--yes]       # trains on the bank + the private folder (+ reviewed code-made rows)
    python3 -I contender_encoder.py calibrate --exam EXAM.tsv [...]               # thresholds from DEV rows ONLY -> out/encoder_thresholds.json
    python3 -I contender_encoder.py predict   --exam EXAM.tsv [...] --out PRED    # one sentence at a time, thresholds frozen
    python3 -I contender_encoder.py all       --exam EXAM.tsv [...] --out PRED [--yes]

Data rules enforced here (counts are printed, sentences never are):
  * training text = the bank + the owner's own sentences (config paths.private_train_dir) + code-made DEV_ONLY rows only if config
    encoder.use_code_made_pairs_for_training is true AND their review_status is allowed; REGRESSION_ONLY rows are never read for training.
  * constructions listed in config, and constructions that appear only in SEALED exam cases, are held out of training.
  * any training sentence that equals or nearly equals an exam sentence (leakcheck) is dropped before training.
  * thresholds are set on DEV exam cases and un-trained code-made DEV rows only; the sealed rows are only scored.
torch and transformers are imported lazily and run offline (HF_HUB_OFFLINE=1): the model folder must already hold the files.
"""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))   # run with python -I: the pack's own folder is added on purpose
import argparse
import hashlib
import json
import os
import random
import re
import sys
import time
from pathlib import Path

from v2b_common import (MEANING_SIDE, PACK, file_size, label_names, licence_line, load_cases, load_config, make_prediction, peak_ram_bytes,
                        side_of, sha256_file, write_meta, write_predictions)
import encoder_data as ED

DIGITS = re.compile(r"[0-9\u0660-\u0669\u06F0-\u06F9\u0966-\u096F]+")


def resolve(rel):
    p = Path(rel)
    return p if p.is_absolute() else PACK / p


def _torch():
    os.environ.setdefault("HF_HUB_OFFLINE", "1")
    os.environ.setdefault("TRANSFORMERS_OFFLINE", "1")
    import torch
    return torch


# ---------------------------------------------------------------------------------------------------------------- the network
def build_net(model_dir, n_meaning, ecfg):
    torch = _torch()
    from transformers import AutoModel
    nn = torch.nn

    class Net(nn.Module):
        def __init__(self):
            super().__init__()
            self.enc = AutoModel.from_pretrained(str(model_dir), local_files_only=True)
            h = self.enc.config.hidden_size
            self.char = nn.EmbeddingBag(ecfg["char_buckets"], ecfg["char_dim"], mode="mean")
            z = h + ecfg["char_dim"]
            self.drop = nn.Dropout(0.1)
            self.meaning = nn.Linear(z, n_meaning)
            self.direction = nn.Linear(z, len(ED.DIRECTIONS))
            self.polarity = nn.Linear(z, len(ED.POLARITY))
            self.action = nn.Linear(z, len(ED.ACTION_HEAD))

        def forward(self, input_ids, attention_mask, char_ids, char_offsets):
            cls = self.enc(input_ids=input_ids, attention_mask=attention_mask).last_hidden_state[:, 0]
            z = self.drop(torch.cat([cls, self.char(char_ids, char_offsets)], dim=1))
            return {"meaning": self.meaning(z), "direction": self.direction(z), "polarity": self.polarity(z), "action": self.action(z)}

    return Net()


def make_batch(tok, texts, ecfg):
    torch = _torch()
    enc = tok(texts, padding=True, truncation=True, max_length=ecfg["max_len"], return_tensors="pt")
    lists = [ED.char_ngram_ids(t, ecfg["char_buckets"], *ecfg["char_ngram"]) for t in texts]
    offsets, pos = [], 0
    for l in lists:
        offsets.append(pos)
        pos += len(l)
    flat = torch.tensor([i for l in lists for i in l], dtype=torch.long)
    return enc["input_ids"], enc["attention_mask"], flat, torch.tensor(offsets, dtype=torch.long)


def encode_targets(examples, names):
    torch = _torch()
    idx = {n: i for i, n in enumerate(names)}
    cols = {"meaning": [], "direction": [], "polarity": [], "action": []}
    for e in examples:
        cols["meaning"].append(idx[e["meaning"]])
        cols["direction"].append(ED.DIRECTIONS.index(e["direction"]) if e.get("direction") in ED.DIRECTIONS else ED.IGNORE)
        cols["polarity"].append(ED.POLARITY.index(e["polarity"]) if e.get("polarity") in ED.POLARITY else ED.IGNORE)
        cols["action"].append(ED.ACTION_HEAD.index(e["action"]) if e.get("action") in ED.ACTION_HEAD else ED.IGNORE)
    return {k: torch.tensor(v, dtype=torch.long) for k, v in cols.items()}


# ---------------------------------------------------------------------------------------------------------------- training data
def assemble(cfg, cases):
    """(train, val, report). report holds counts and hashes only."""
    ecfg = cfg["encoder"]
    labels = label_names()
    rep = {"labels": len(labels), "sources": {}}
    train = ED.load_bank_examples(ecfg["seed"])
    if ecfg.get("max_train_rows"):                       # a quick try only (smoke tests); 0 or missing = every row
        random.Random(ecfg["seed"]).shuffle(train)
        train = train[:ecfg["max_train_rows"]]
    rep["sources"]["bank"] = len(train)
    private_dir = cfg["paths"]["private_train_dir"]
    if private_dir and not Path(private_dir).is_dir():
        raise SystemExit("paths.private_train_dir is set but is not a folder (a wrong path would silently train without your sentences): " + str(private_dir))
    priv, problems = ED.load_private_examples(private_dir, labels)
    if problems:
        raise SystemExit("private training folder: %d problem(s): %s" % (len(problems), "; ".join(f"{f}:{n} {why}" for f, n, why in problems[:10])))
    rep["sources"]["owner"] = len(priv)
    rep["private_files_sha256"] = {f.name: sha256_file(f) for f in sorted(Path(private_dir).glob("*.tsv"))} if private_dir else {}
    train += priv
    code = []
    if ecfg["use_code_made_pairs_for_training"]:
        code, total, regr = ED.load_code_made(set(ecfg["code_made_allowed_review_status"]))
        rep["code_made"] = {"rows_in_file": total, "regression_only_never_trained": regr, "trainable": len(code)}
        train += code
    else:
        rep["code_made"] = {"trainable": 0, "note": "use_code_made_pairs_for_training is false: the rows stay dev/regression only"}
    held = set(ecfg["holdout_constructions"]) | set(ED.sealed_only_constructions(cases))
    train, n_held = ED.drop_holdout(train, held)
    rep["held_out_constructions"] = {"names": len(held), "rows_dropped": n_held}
    if ecfg["drop_train_rows_matching_exam"] and cases:
        train, dropped = ED.drop_exam_overlap(train, [c["text"] for c in cases])
        rep["dropped_matching_exam"] = dropped
    tr, val = ED.split_validation(train, ecfg["val_fraction"], ecfg["seed"])
    rep["train_rows"], rep["val_rows"] = len(tr), len(val)
    counts = {a: sum(1 for e in tr if e["action"] == a) for a in ED.ACTION_HEAD}
    rep["action_counts"] = counts
    rep["action_head_active"] = sum(1 for v in counts.values() if v >= 20) >= 2
    return tr, val, rep


def confirm(yes):
    print(ED.BANNER)
    if yes:
        print("(--yes given: the owner confirmed the re-check on the command line)")
        return True
    try:
        return input("Type yes to train (anything else stops): ").strip().lower() == "yes"
    except EOFError:
        return False


def train(cfg, cases, yes=False):
    torch = _torch()
    from transformers import AutoTokenizer, get_linear_schedule_with_warmup
    ecfg = cfg["encoder"]
    if not confirm(yes):
        print("Stopped: no training without the re-check.")
        return 2
    labels = label_names()
    names = labels + [ED.NONE_CLASS]
    tr, val, rep = assemble(cfg, cases)
    print("training data (counts only):", json.dumps(rep, ensure_ascii=False))
    model_dir = resolve(ecfg["model_dir"])
    if not model_dir.exists():
        raise SystemExit(f"Model folder not found: {model_dir}\nRun download_models.py (the owner's separate step) first.")
    random.seed(ecfg["seed"])
    torch.manual_seed(ecfg["seed"])
    torch.set_num_threads(ecfg["threads"] or os.cpu_count() or 2)
    tok = AutoTokenizer.from_pretrained(str(model_dir), local_files_only=True)
    net = build_net(model_dir, len(names), ecfg)
    opt = torch.optim.AdamW(net.parameters(), lr=ecfg["lr"], weight_decay=0.01)
    steps = ecfg["epochs"] * ((len(tr) + ecfg["batch_size"] - 1) // ecfg["batch_size"])
    sched = get_linear_schedule_with_warmup(opt, int(0.06 * steps), steps)
    w = {"meaning": 1.0, "direction": 0.5, "polarity": 0.3, "action": 0.3}
    ce = torch.nn.CrossEntropyLoss(ignore_index=ED.IGNORE)
    rng = random.Random(ecfg["seed"])
    t0 = time.time()
    for ep in range(ecfg["epochs"]):
        net.train()
        order = list(range(len(tr)))
        rng.shuffle(order)
        tot, nb = 0.0, 0
        for s in range(0, len(order), ecfg["batch_size"]):
            ex = [tr[i] for i in order[s:s + ecfg["batch_size"]]]
            ids, mask, cflat, coff = make_batch(tok, [e["text"] for e in ex], ecfg)
            tgt = encode_targets(ex, names)
            out = net(ids, mask, cflat, coff)
            loss = sum(w[k] * ce(out[k], tgt[k]) for k in w)
            loss.backward()
            torch.nn.utils.clip_grad_norm_(net.parameters(), 1.0)
            opt.step()
            sched.step()
            opt.zero_grad()
            tot += float(loss.detach())
            nb += 1
        acc = _val_accuracy(net, tok, val, names, ecfg) if val else None
        print(f"  epoch {ep + 1}/{ecfg['epochs']}: loss {tot / max(nb, 1):.4f}, validation meaning accuracy {acc if acc is None else round(acc, 4)} ({time.time() - t0:.0f} s)", flush=True)
    out_dir = resolve(cfg["paths"]["out_dir"]) / "encoder"
    out_dir.mkdir(parents=True, exist_ok=True)
    torch.save({"state": net.state_dict(), "names": names, "action_active": rep["action_head_active"], "model_id": ecfg["model_id"]}, out_dir / "encoder.pt")
    rep["train_seconds"] = round(time.time() - t0, 1)
    rep["encoder_pt_bytes"] = file_size(out_dir / "encoder.pt")
    if ecfg.get("export_fp16", True):
        half = {k: (v.half() if v.is_floating_point() else v) for k, v in net.state_dict().items()}
        torch.save(half, out_dir / "encoder_fp16.pt")
        rep["encoder_fp16_pt_bytes"] = file_size(out_dir / "encoder_fp16.pt")
    (out_dir / "train_report.json").write_text(json.dumps(rep, indent=2, sort_keys=True), encoding="utf-8")
    print("trained; report:", out_dir / "train_report.json")
    return 0


def _val_accuracy(net, tok, val, names, ecfg):
    torch = _torch()
    net.eval()
    right = 0
    with torch.no_grad():
        for s in range(0, len(val), 64):
            ex = val[s:s + 64]
            out = net(*make_batch(tok, [e["text"] for e in ex], ecfg))
            pred = out["meaning"].argmax(1).tolist()
            right += sum(1 for p, e in zip(pred, ex) if names[p] == e["meaning"])
    return right / len(val)


# ---------------------------------------------------------------------------------------------------------------- inference
def load_trained(cfg):
    torch = _torch()
    from transformers import AutoTokenizer
    ecfg = cfg["encoder"]
    ck = torch.load(resolve(cfg["paths"]["out_dir"]) / "encoder" / "encoder.pt", map_location="cpu")
    model_dir = resolve(ecfg["model_dir"])
    net = build_net(model_dir, len(ck["names"]), ecfg)
    net.load_state_dict(ck["state"])
    net.eval()
    torch.set_num_threads(ecfg["threads"] or os.cpu_count() or 2)
    return net, AutoTokenizer.from_pretrained(str(model_dir), local_files_only=True), ck


def probs_for(net, tok, text, ecfg):
    torch = _torch()
    with torch.no_grad():
        out = net(*make_batch(tok, [text], ecfg))
    return {k: torch.softmax(v[0], dim=-1).tolist() for k, v in out.items()}


def prediction_row(case_id, text, probs, labels, thr, action_active, latency_ms=""):
    meaning, action, side, conf = ED.decide(probs, labels, thr, action_active)
    slots = []
    nums = DIGITS.findall(text)
    if len(nums) == 1:
        slots.append(("amount", nums[0]))
    slots.append(("side", side))
    return make_prediction(case_id, meaning, slots, action, conf, latency_ms, 1, "")


def dev_items(net, tok, cfg, cases):
    """[(probs, gold)] for calibration: exam DEV cases (split DEV) and the code-made DEV rows that were not trained on. Nothing else."""
    ecfg = cfg["encoder"]
    items = []
    for c in cases:
        if c.get("split") == "DEV":
            items.append((probs_for(net, tok, c["text"], ecfg),
                          {"meaning": c["expected_meaning"], "action": c["expected_action"], "side": side_of(c["expected_meaning"], c["_slots"])}))
    trained = set()
    if ecfg["use_code_made_pairs_for_training"]:
        rows, _, _ = ED.load_code_made(set(ecfg["code_made_allowed_review_status"]))
        trained = {r["text"] for r in rows}
    for r in ED.code_made_for_dev(trained):
        items.append((probs_for(net, tok, r["text"], ecfg), {"meaning": r["meaning"], "action": r["action"], "side": r["side"]}))
    return items


def calibrate(cfg, cases):
    labels = label_names()
    net, tok, ck = load_trained(cfg)
    items = dev_items(net, tok, cfg, cases)
    n_exam_dev = sum(1 for c in cases if c.get("split") == "DEV")
    thr, stats = ED.calibrate(items, labels, ck["action_active"])
    path = resolve(cfg["encoder"]["thresholds_file"])
    h = ED.save_thresholds(path, thr, stats, {"exam_dev_cases": n_exam_dev, "code_made_dev_rows": len(items) - n_exam_dev})
    print(f"thresholds set on {len(items)} DEV rows ({n_exam_dev} exam DEV cases + {len(items) - n_exam_dev} code-made rows): {thr}")
    print(f"thresholds file sha256 (write it into the decision log BEFORE the sealed run): {h}")
    if n_exam_dev == 0:
        print("WARNING: no exam case has split DEV, so refusal and ambiguity cuts rest on code-made rows only.")
    return 0


def predict(cfg, cases, out):
    labels = label_names()
    net, tok, ck = load_trained(cfg)
    tpath = resolve(cfg["encoder"]["thresholds_file"])
    if not tpath.exists():
        raise SystemExit("No thresholds file: run `calibrate` first (thresholds are frozen before the sealed run).")
    thr = json.loads(tpath.read_text(encoding="utf-8"))["thresholds"]
    ecfg = cfg["encoder"]
    probs_for(net, tok, "salaam alaikum", ecfg)                      # warm-up, result dropped
    rows = []
    for i, c in enumerate(cases, 1):
        t0 = time.perf_counter()
        try:
            p = probs_for(net, tok, c["text"], ecfg)
            ms = (time.perf_counter() - t0) * 1000
            rows.append(prediction_row(c["id"], c["text"], p, labels, thr, ck["action_active"], ms))
        except Exception as e:
            rows.append(make_prediction(c["id"], "-", (), "UNSUPPORTED", 0.0, (time.perf_counter() - t0) * 1000, 0, "exception:" + type(e).__name__))
        if i % 50 == 0:
            print(f"  encoder: {i}/{len(cases)} sentences", flush=True)
    write_predictions(out, rows)
    ep = resolve(cfg["paths"]["out_dir"]) / "encoder" / "encoder.pt"
    mdir = resolve(ecfg["model_dir"])
    rep = json.loads((ep.parent / "train_report.json").read_text(encoding="utf-8")) if (ep.parent / "train_report.json").exists() else {}
    import transformers, torch
    write_meta(out, {"model_file": str(ep), "model_size_bytes": file_size(ep), "licence": licence_line(mdir) + " (base model: " + ecfg["model_id"] + ")",
                     "peak_ram_bytes": peak_ram_bytes(), "load_seconds": None,
                     "versions": {"torch": torch.__version__, "transformers": transformers.__version__, "python": sys.version.split()[0]},
                     "thresholds_sha256": hashlib.sha256(tpath.read_bytes()).hexdigest() if tpath.exists() else None,
                     "notes": "closed-set classifier of the existing meanings; fp16 export size %s bytes (accuracy of the fp16 file not measured); train rows %s" % (rep.get("encoder_fp16_pt_bytes"), rep.get("train_rows"))})
    print(f"encoder predictions: {len(rows)} sentences -> {out}")
    return 0


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("cmd", choices=["train", "calibrate", "predict", "all"])
    ap.add_argument("--exam", action="append", required=True)
    ap.add_argument("--out")
    ap.add_argument("--config")
    ap.add_argument("--yes", action="store_true", help="the owner has re-checked the training data rule (skips the typed question)")
    a = ap.parse_args(argv)
    cfg = load_config(a.config)
    cases = load_cases(a.exam)
    rc = 0
    if a.cmd in ("train", "all"):
        rc = train(cfg, cases, a.yes)
    if rc == 0 and a.cmd in ("calibrate", "all"):
        rc = calibrate(cfg, cases)
    if rc == 0 and a.cmd in ("predict", "all"):
        if not a.out:
            raise SystemExit("--out is needed for predict")
        rc = predict(cfg, cases, a.out)
    return rc


if __name__ == "__main__":
    sys.exit(main())
