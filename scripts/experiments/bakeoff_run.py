#!/usr/bin/env python3
"""Compact-model bake-off, 14 Dec 2026 (MEASURE ONLY; nothing ships). See docs/bakeoff-14dec2026.md.

  python3 -I scripts/experiments/bakeoff_run.py inputs  WORK            # write WORK/inputs.tsv (prepared sentences of the 3 eval sets) for A0
  python3 -I scripts/experiments/bakeoff_run.py tune    WORK            # tune ONLY on a split of the bank -> WORK/tuned.json
  python3 -I scripts/experiments/bakeoff_run.py models  WORK            # final fits on the whole bank, 5 seeds -> WORK/results.json
  python3 -I scripts/experiments/bakeoff_run.py report  WORK OUT.md     # tables (needs WORK/a0.sense.tsv and WORK/a0.pipeline.tsv from a0_dump.sh)

Training data = bank.tsv ONLY. heldout / owner_set / owner_1000 are read only to score, never to fit or tune.
"""
import sys
sys.dont_write_bytecode = True
import collections, gzip, io, json, os, platform, statistics, tempfile, time
from pathlib import Path
import numpy as np

# fasttext 0.9.3 built from source (pip install --target DIR fasttext); the PyPI wheels `fasttext-numpy2`/`fasttext-wheel` did not
# learn here (avg.loss stayed ~3.0, then "Encountered NaN"), see docs/bakeoff-14dec2026.md. Set FASTTEXT_DIR to that DIR.
if os.environ.get("FASTTEXT_DIR"):
    sys.path.insert(0, os.environ["FASTTEXT_DIR"])
sys.path.insert(0, str(Path(__file__).resolve().parent))
import bakeoff_common as C

SEEDS = [313, 314, 315, 316, 317]
MONEY = ["entry_gave", "entry_got", "to_get", "to_give"]
SIDE = {"entry_gave": "OUT", "entry_got": "IN", "collected": "IN", "to_get": "RECEIVE", "who_owes_most": "RECEIVE",
        "not_paid": "RECEIVE", "to_give": "PAY"}                       # HudhudBaseline.kt heldSide
SIDE_OPP = {"IN": "OUT", "OUT": "IN", "RECEIVE": "PAY", "PAY": "RECEIVE"}


def side_of_shown(s):                                                  # HudhudEntities.sideOfShown (HudhudEntities.kt:109-116)
    if s in ("Figure:TO_GET", "Figure:WHO_OWES_MOST", "Figure:WHO_OWES_LEAST", "Figure:NOT_PAID"):
        return "RECEIVE"
    return {"Figure:TO_GIVE": "PAY", "Collected": "IN", "PaidOut": "OUT"}.get(s)


def gold_side(ok):                                                     # HudhudBaseline.sidesOf: conflicting sides -> none
    s = {x for x in (side_of_shown(r) for r in ok) if x}
    return None if any(SIDE_OPP[x] in s for x in s) or len(s) != 1 else next(iter(s))


def eval_sets():
    held = C.load_heldout()
    sets = {"heldout": [(i, t, lab, lang) for i, (lang, lab, t) in enumerate(held)]}
    for n in ("owner_set", "owner_1000"):
        sets[n] = [(i, t, ok, None) for i, t, ok in C.load_owner(n)]
    return sets


# --------------------------------------------------------------------------------------------- scoring (labels -> numbers)
def score(sets, preds, reading):
    """preds: {set: [label,...]} in set order. Held-out strict = label equal; owner = reading(label) startswith an accepted prefix
    (HudhudBaseline.kt: `o.ok.any { shown.startsWith(it) }`)."""
    out = {}
    h = sets["heldout"]
    p = preds["heldout"]
    out["heldout"] = sum(p[k] == h[k][2] for k in range(len(h)))
    rec = collections.defaultdict(lambda: [0, 0])
    conf = collections.Counter()
    for k, (_, _, lab, _) in enumerate(h):
        rec[lab][1] += 1
        rec[lab][0] += p[k] == lab
        if p[k] != lab and lab in MONEY:
            conf[(lab, p[k])] += 1
    out["recall"] = {k: v for k, v in rec.items()}
    out["money_conf"] = {"%s>%s" % k: v for k, v in conf.items() if k[1] in MONEY}
    out["money_to_nonmoney"] = sum(v for k, v in conf.items() if k[1] not in MONEY)
    for n in ("owner_set", "owner_1000"):
        rows = sets[n]
        right = wrong_side = side_rows = 0
        for k, (_, _, ok, _) in enumerate(rows):
            shown = reading.get(p_ := preds[n][k], "(none)")
            right += any(shown.startswith(a) for a in ok)
            g = gold_side(ok)
            if g:
                side_rows += 1
                ps = SIDE.get(p_)
                wrong_side += ps is not None and ps == SIDE_OPP[g]
        out[n] = right
        out[n + "_side"] = [wrong_side, side_rows]
    return out


# --------------------------------------------------------------------------------------------- the models
def tfidf_union(min_df=2, max_features=None):
    from sklearn.feature_extraction.text import TfidfVectorizer
    from sklearn.pipeline import FeatureUnion
    return FeatureUnion([
        ("char", TfidfVectorizer(analyzer="char_wb", ngram_range=(2, 5), min_df=min_df, sublinear_tf=True, max_features=max_features, dtype=np.float32)),
        ("word", TfidfVectorizer(analyzer="word", ngram_range=(1, 2), min_df=min_df, sublinear_tf=True, token_pattern=r"\S+", max_features=max_features, dtype=np.float32)),
    ])


def fit_sk(kind, X, y, seed, C_, max_features=None):
    from sklearn.linear_model import LogisticRegression
    from sklearn.svm import LinearSVC
    vec = tfidf_union(max_features=max_features)
    A = vec.fit_transform(X)
    clf = LogisticRegression(C=C_, max_iter=300) if kind == "lr" else LinearSVC(C=C_, random_state=seed, max_iter=5000)
    clf.fit(A, y)
    return vec, clf


def size_sk(vec, clf):
    """Bytes of a compressed archive: vocabulary text + idf (float32) + coef (float16) + intercept (float32). float16 is the 'trivial
    quantization'; its prediction agreement with the float32 model is measured separately."""
    buf = io.BytesIO()
    vocab = []
    idf = []
    for _, v in vec.transformer_list:
        vocab += list(v.get_feature_names_out())
        idf.append(v.idf_)
    np.savez_compressed(buf, coef=clf.coef_.astype(np.float16), icpt=clf.intercept_.astype(np.float32), idf=np.concatenate(idf).astype(np.float32),
                        vocab=np.frombuffer(gzip.compress("\n".join(vocab).encode("utf8")), dtype=np.uint8), classes=np.array(clf.classes_))
    return len(buf.getvalue()), len(vocab)


def ms_per_sentence(predict_one, texts, n=400):
    for t in texts[:50]:
        predict_one(t)
    t0 = time.perf_counter()
    for t in texts[:n]:
        predict_one(t)
    return (time.perf_counter() - t0) * 1000 / min(n, len(texts))


def write_ft(path, bank):
    Path(path).write_text("".join("__label__%s %s\n" % (l, t) for l, t in bank), encoding="utf8")


def ft_fit(path, seed, p):
    import fasttext
    return fasttext.train_supervised(input=path, lr=p["lr"], epoch=p["epoch"], dim=p["dim"], wordNgrams=p["wng"], minn=p["minn"], maxn=p["maxn"],
                                     minCount=p.get("minCount", 1), loss="softmax", bucket=p.get("bucket", 200000), thread=1, seed=seed, verbose=0)


def ft_one(m, text):
    """One sentence, top-1 label. m.f.predict is the C++ call under FastText.predict (0.9.3's wrapper breaks on numpy 2 in `np.array(copy=False)`)."""
    return m.f.predict(text + "\n", 1, 0.0, "strict")[0][1][len("__label__"):]


def ft_predict(m, texts):
    return [ft_one(m, t) for t in texts]


# --------------------------------------------------------------------------------------------- stages
def stage_inputs(work):
    Path(work).mkdir(parents=True, exist_ok=True)
    s = eval_sets()
    with open(Path(work) / "inputs.tsv", "w", encoding="utf8") as f:
        for n, rows in s.items():
            for i, t, *_ in rows:
                f.write("%s\t%s\t%s\n" % (n, i, t))
    print("inputs:", {k: len(v) for k, v in s.items()}, "->", Path(work) / "inputs.tsv")


def bank_split():
    bank = C.load_bank()
    rng = np.random.RandomState(20261214)
    idx = rng.permutation(len(bank))
    cut = int(len(bank) * 0.8)
    tr, va = [bank[i] for i in idx[:cut]], [bank[i] for i in idx[cut:]]
    return tr, va


def stage_tune(work):
    """Tune ONLY on a stratified-by-chance 80/20 split of the bank (the bank has paraphrase families, so this is optimistic; used to rank settings, not to report)."""
    tr, va = bank_split()
    Xt, yt, Xv, yv = [t for _, t in tr], [l for l, _ in tr], [t for _, t in va], [l for l, _ in va]
    res = {}
    for kind, grid in (("lr", [10, 100]), ("svm", [0.3, 1.0])):
        for c in grid:
            t0 = time.time()
            vec, clf = fit_sk(kind, Xt, yt, 313, c)
            acc = float(np.mean(clf.predict(vec.transform(Xv)) == np.array(yv)))
            res["%s_C%s" % (kind, c)] = acc
            print(kind, c, round(acc, 4), "%.0fs" % (time.time() - t0), flush=True)
    d = Path(work); d.mkdir(parents=True, exist_ok=True)
    tf = d / "ft_train_split.txt"; write_ft(tf, tr)
    for name, p in {"ft_a": dict(lr=0.5, epoch=25, dim=50, wng=2, minn=2, maxn=5),
                    "ft_b": dict(lr=1.0, epoch=25, dim=100, wng=2, minn=2, maxn=5),
                    "ft_c": dict(lr=0.5, epoch=25, dim=50, wng=1, minn=2, maxn=5),
                    "ft_d": dict(lr=0.5, epoch=25, dim=50, wng=2, minn=3, maxn=6),
                    "ft_e": dict(lr=0.25, epoch=25, dim=100, wng=2, minn=2, maxn=5)}.items():
        t0 = time.time()
        try:
            m = ft_fit(str(tf), 313, p)
        except RuntimeError as e:          # fastText's "Encountered NaN" (learning rate too high for this data): recorded, not hidden
            res[name] = -1.0; res[name + "_params"] = p; res[name + "_error"] = str(e); print(name, "FAILED", e, flush=True); continue
        acc = float(np.mean(np.array(ft_predict(m, Xv)) == np.array(yv)))
        res[name] = acc; res[name + "_params"] = p
        print(name, round(acc, 4), "%.0fs" % (time.time() - t0), flush=True)
    best = {}
    for kind in ("lr", "svm"):
        k = max((k for k in res if k.startswith(kind + "_C")), key=lambda k: res[k]); best[kind] = float(k.split("_C")[1])
    kf = max((k for k in res if k.startswith("ft_") and k[3:].isalpha() and len(k) == 4), key=lambda k: res[k]); best["ft"] = res[kf + "_params"]; best["ft_name"] = kf
    json.dump({"scores": res, "best": best, "split": "80/20 random of bank, RandomState(20261214)", "n_train": len(tr), "n_val": len(va)}, open(d / "tuned.json", "w"), indent=1)
    print("best", best)


def stage_models(work):
    d = Path(work)
    tuned = json.load(open(d / "tuned.json"))["best"]
    bank = C.load_bank()
    Xb, yb = [t for _, t in bank], [l for l, _ in bank]
    sets = eval_sets()
    reading = C.load_label_reading()
    texts = {n: [r[1] for r in rows] for n, rows in sets.items()}
    results = {"seeds": SEEDS, "tuned": tuned, "variants": {}}

    def run_sk(name, kind, c, seeds, max_features=None):
        per = []
        for s in seeds:
            vec, clf = fit_sk(kind, Xb, yb, s, c, max_features)
            preds = {n: list(clf.predict(vec.transform(texts[n]))) for n in texts}
            sc = score(sets, preds, reading); sc["seed"] = s
            per.append(sc); print(name, s, sc["heldout"], sc["owner_set"], sc["owner_1000"], flush=True)
        size, nv = size_sk(vec, clf)
        # float16 round trip agreement on the held-out set (last seed's model)
        c16 = clf.coef_.astype(np.float16).astype(np.float32)
        Ah = vec.transform(texts["heldout"]); full = clf.predict(Ah)
        sc16 = Ah @ c16.T + clf.intercept_; agree = float(np.mean(clf.classes_[np.argmax(sc16, axis=1)] == full))
        one = lambda t: clf.predict(vec.transform([t]))
        ms = ms_per_sentence(one, texts["heldout"])
        results["variants"][name] = dict(kind=kind, C=c, max_features=max_features, per_seed=per, size_bytes_f16_npz=size, n_features=nv,
                                         f16_agree_heldout=agree, ms_per_sentence=ms, deterministic=(kind == "lr"))
    run_sk("A1-LR (tfidf char2-5+word1-2)", "lr", tuned["lr"], [SEEDS[0]])          # lbfgs is deterministic: one fit
    run_sk("A1-SVM (tfidf char2-5+word1-2)", "svm", tuned["svm"], SEEDS)
    run_sk("A1-LR capped 30k features", "lr", tuned["lr"], [SEEDS[0]], max_features=15000)   # per vectorizer -> <= 30k total
    # A2 fastText
    p = tuned["ft"]
    tf = d / "ft_train_full.txt"; write_ft(tf, bank)
    per = []; per_q = []
    nan_seeds = []
    for s in SEEDS:
        try:
            m = ft_fit(str(tf), s, p)
        except RuntimeError:
            nan_seeds.append(s); print("A2", s, "NaN", flush=True); continue
        preds = {n: ft_predict(m, texts[n]) for n in texts}
        sc = score(sets, preds, reading); sc["seed"] = s; per.append(sc); print("A2", s, sc["heldout"], sc["owner_set"], sc["owner_1000"], flush=True)
    mp = d / "ft.bin"; m.save_model(str(mp)); fsize = mp.stat().st_size
    ms = ms_per_sentence(lambda t: ft_one(m, t), texts["heldout"])
    results["variants"]["A2-fastText supervised"] = dict(kind="fasttext", params=p, per_seed=per, size_bytes_f16_npz=None, size_bytes_bin=fsize, ms_per_sentence=ms, deterministic=False, nan_seeds=nan_seeds)
    # quantised fastText (trivial: m.quantize with retrain), seeds' last model only for size/ms; accuracy over all seeds
    qper = []
    for s in SEEDS:
        if s in nan_seeds:
            continue
        m = ft_fit(str(tf), s, p)
        m.quantize(input=str(tf), qnorm=True, retrain=True, cutoff=50000, epoch=5, lr=0.1, thread=1, verbose=0)
        preds = {n: ft_predict(m, texts[n]) for n in texts}
        sc = score(sets, preds, reading); sc["seed"] = s; qper.append(sc); print("A2q", s, sc["heldout"], sc["owner_set"], sc["owner_1000"], flush=True)
    qp = d / "ft.ftz"; m.save_model(str(qp))
    results["variants"]["A2-fastText quantised (ftz)"] = dict(kind="fasttext-quant", params=p, per_seed=qper, size_bytes_bin=qp.stat().st_size,
                                                              ms_per_sentence=ms_per_sentence(lambda t: ft_one(m, t), texts["heldout"]), deterministic=False)
    results["meta"] = dict(python=platform.python_version(), numpy=np.__version__, platform=platform.platform(), cpus=os.cpu_count())
    import sklearn, scipy
    results["meta"].update(sklearn=sklearn.__version__, scipy=scipy.__version__)
    try:
        from importlib.metadata import version
        results["meta"]["fasttext"] = version("fasttext")
    except Exception:
        pass
    results["data"] = {p.name: C.sha256(p) for p in sorted(C.RES.glob("*.tsv")) if p.name in ("bank.tsv", "heldout.tsv", "owner_set.tsv", "owner_1000.tsv")}
    results["data"]["docs/hudhud-label-map.tsv"] = C.sha256(C.ROOT / "docs/hudhud-label-map.tsv")
    json.dump(results, open(d / "results.json", "w"), indent=1)


def a0_preds(work, sets):
    """A0 sense-only top-1 and A0 pipeline per-row, read from a0_dump.sh output."""
    sense = collections.defaultdict(dict)
    for l in open(Path(work) / "a0.sense.tsv", encoding="utf8"):
        s, i, lab, _ = l.rstrip("\n").split("\t"); sense[s][int(i) if s == "heldout" else i] = lab
    preds = {n: [sense[n][r[0]] for r in rows] for n, rows in sets.items()}
    return preds


def mcnemar(a_ok, b_ok):
    """b-only right vs a-only right, exact two-sided binomial p."""
    from math import comb
    n01 = sum((not x) and y for x, y in zip(a_ok, b_ok)); n10 = sum(x and (not y) for x, y in zip(a_ok, b_ok))
    n = n01 + n10
    if n == 0:
        return n10, n01, 1.0
    k = min(n10, n01)
    p = min(1.0, 2 * sum(comb(n, i) for i in range(k + 1)) / 2 ** n)
    return n10, n01, p


def stage_report(work, out):
    d = Path(work)
    R = json.load(open(d / "results.json"))
    sets = eval_sets(); reading = C.load_label_reading()
    n = {k: len(v) for k, v in sets.items()}
    a0 = score(sets, a0_preds(work, sets), reading)
    pipe = collections.defaultdict(lambda: [0, 0]); held_pipe = []
    for l in open(d / "a0.pipeline.tsv", encoding="utf8"):
        s_, key, shown, right = l.rstrip("\n").split("\t")
        if s_ in n:
            pipe[s_][1] += 1; pipe[s_][0] += right == "true"
            if s_ == "heldout":
                held_pipe.append((key.split("|", 2)[1], shown))
    a0log = open(d / "a0.log", encoding="utf8").read()
    import re
    a0ms = float(re.search(r"([0-9.]+) ms/sentence", a0log).group(1))
    # pipeline money confusion and per-label recall from the sink rows
    pconf = collections.Counter(); prec = collections.defaultdict(lambda: [0, 0])
    for lab, shown in held_pipe:
        prec[lab][1] += 1; prec[lab][0] += shown == lab
        if lab in MONEY and shown != lab:
            pconf[(lab, shown)] += 1
    bank = C.load_bank(); freq = collections.Counter(l for l, _ in bank)
    top10 = [l for l, _ in sorted(freq.items(), key=lambda kv: (-kv[1], kv[0]))[:10]]
    V = R["variants"]
    ho_ok = [pp == r[2] for pp, r in zip(a0_preds(work, sets)["heldout"], sets["heldout"])]
    out_l = []; w = out_l.append

    def cell(var, key, total):
        v = [x[key] for x in var["per_seed"]]
        if len(set(v)) == 1:
            return "%d (%.1f%%)" % (v[0], 100 * v[0] / total)
        return "mean %.1f (%.1f%%), worst %d, best %d" % (statistics.mean(v), 100 * statistics.mean(v) / total, min(v), max(v))

    def conf_cell(var, pair):
        v = [x["money_conf"].get(pair, 0) for x in var["per_seed"]]
        return str(v[0]) if len(set(v)) == 1 else "%.1f (max %d)" % (statistics.mean(v), max(v))

    pm = lambda a, b: pconf.get((a, b), 0)
    w("### Table 1 - accuracy, size, speed (right of total; strict, raw label of the classifier)")
    w("")
    w("| model | held-out (of %d) | owner_set (of %d) | owner_1000 (of %d) | worst seed (held-out / owner_set / owner_1000) | size on disk (bytes) | ms per sentence |" % (n["heldout"], n["owner_set"], n["owner_1000"]))
    w("|---|---|---|---|---|---|---|")
    w("| A0 pipeline = whole Hudhud.understand (harness sink rows; the baseline report's figures) | %d (%.1f%%) | %d (%.1f%%) | %d (%.1f%%) | one shipped model: same | 434,933 | about 5 (JVM, whole pipeline, docs/hudhud-baseline-25nov2026.md) |" % (
        pipe["heldout"][0], 100 * pipe["heldout"][0] / n["heldout"], pipe["owner_set"][0], 100 * pipe["owner_set"][0] / n["owner_set"], pipe["owner_1000"][0], 100 * pipe["owner_1000"][0] / n["owner_1000"]))
    w("| A0 sense only (shipped sense.bin, top-1 of HudhudSense.rank, same inputs and scoring as the rows below) | %d (%.1f%%) | %d (%.1f%%) | %d (%.1f%%) | same | 434,933 | %.2f (JVM, warmed) |" % (
        a0["heldout"], 100 * a0["heldout"] / n["heldout"], a0["owner_set"], 100 * a0["owner_set"] / n["owner_set"], a0["owner_1000"], 100 * a0["owner_1000"] / n["owner_1000"], a0ms))
    for name, var in V.items():
        size = var.get("size_bytes_bin") or var.get("size_bytes_f16_npz")
        worst = " / ".join(str(min(x[k] for x in var["per_seed"])) for k in ("heldout", "owner_set", "owner_1000"))
        extra = " (%d seeds)" % len(var["per_seed"]) if len(var["per_seed"]) > 1 else " (1 fit, deterministic)"
        w("| %s%s | %s | %s | %s | %s | %s | %.3f (Python) |" % (name, extra, cell(var, "heldout", n["heldout"]), cell(var, "owner_set", n["owner_set"]),
                                                                     cell(var, "owner_1000", n["owner_1000"]), worst, format(size, ","), var["ms_per_sentence"]))
    w("")
    w("### Table 2 - money direction on held-out (the hard-zero slice): held-out rows of the first label that the model read as the second")
    w("")
    w("| model | entry_got read entry_gave | entry_gave read entry_got | to_get read to_give | to_give read to_get | money label read as a non-money label | money rows total wrong |")
    w("|---|---|---|---|---|---|---|")
    money_n = sum(1 for r in sets["heldout"] if r[2] in MONEY)
    non = sum(c for (a, b), c in pconf.items() if b not in MONEY)
    w("| A0 pipeline | %d | %d | %d | %d | %d | %d of %d |" % (pm("entry_got", "entry_gave"), pm("entry_gave", "entry_got"), pm("to_get", "to_give"), pm("to_give", "to_get"), non, sum(pconf.values()), money_n))
    w("| A0 sense only | %d | %d | %d | %d | %d | %d of %d |" % tuple([a0["money_conf"].get(k, 0) for k in ("entry_got>entry_gave", "entry_gave>entry_got", "to_get>to_give", "to_give>to_get")] + [a0["money_to_nonmoney"], sum(a0["money_conf"].values()) + a0["money_to_nonmoney"], money_n]))
    for name, var in V.items():
        tot = [sum(x["money_conf"].values()) + x["money_to_nonmoney"] for x in var["per_seed"]]
        non_ = [x["money_to_nonmoney"] for x in var["per_seed"]]
        w("| %s | %s | %s | %s | %s | %s | %s of %d |" % (name, conf_cell(var, "entry_got>entry_gave"), conf_cell(var, "entry_gave>entry_got"), conf_cell(var, "to_get>to_give"), conf_cell(var, "to_give>to_get"),
                                                             "%.1f" % statistics.mean(non_), ("%.1f (max %d)" % (statistics.mean(tot), max(tot))) if len(set(tot)) > 1 else str(tot[0]), money_n))
    w("")
    w("Money rows in held-out: %d (the four labels entry_got, entry_gave, to_get, to_give; %s rows each)." % (money_n, "/".join(str(sum(1 for r in sets["heldout"] if r[2] == m)) for m in MONEY)))
    w("")
    w("Owner lists, wrong side (rows whose gold names one money side and the label read has the opposite side; heldSide mapping of HudhudBaseline.kt; of the rows that name a side):")
    w("")
    w("| model | owner_set wrong side / side rows | owner_1000 wrong side / side rows |")
    w("|---|---|---|")
    w("| A0 sense only | %d / %d | %d / %d |" % (a0["owner_set_side"][0], a0["owner_set_side"][1], a0["owner_1000_side"][0], a0["owner_1000_side"][1]))
    for name, var in V.items():
        a = [x["owner_set_side"][0] for x in var["per_seed"]]; b = [x["owner_1000_side"][0] for x in var["per_seed"]]
        w("| %s | %s / %d | %s / %d |" % (name, ("%d" % a[0]) if len(set(a)) == 1 else "%.1f (max %d)" % (statistics.mean(a), max(a)), var["per_seed"][0]["owner_set_side"][1],
                                         ("%d" % b[0]) if len(set(b)) == 1 else "%.1f (max %d)" % (statistics.mean(b), max(b)), var["per_seed"][0]["owner_1000_side"][1]))
    w("")
    w("### Table 3 - held-out recall per label (right/total): the 10 most frequent labels of the bank, and the 4 money labels")
    w("")
    labs = top10 + [m for m in MONEY if m not in top10]
    names = ["A0 pipeline", "A0 sense"] + [k.split(" (")[0].replace("A1-", "A1 ").replace("A2-fastText", "A2 fastText") for k in V]
    w("| label (bank rows) | " + " | ".join(names) + " |")
    w("|---|" + "---|" * len(names))
    for lab in labs:
        row = ["%d/%d" % tuple(prec[lab]), "%d/%d" % tuple(a0["recall"][lab])]
        for var in V.values():
            rs = [x["recall"][lab][0] for x in var["per_seed"]]
            t = var["per_seed"][0]["recall"][lab][1]
            row.append(("%d/%d" % (rs[0], t)) if len(set(rs)) == 1 else "%.1f/%d" % (statistics.mean(rs), t))
        w("| %s (%d) | %s |" % (lab, freq[lab], " | ".join(row)))
    w("")
    # McNemar vs A0 sense-only on held-out for the two best linear models (refits: SVM 3 s, LR 20 s)
    Xb, yb = [t for _, t in bank], [l for l, _ in bank]
    Xh = [r[1] for r in sets["heldout"]]
    w("### Table 4 - paired test on held-out against A0 sense-only (same rows, exact McNemar)")
    w("")
    w("| challenger | right only for challenger | right only for A0 sense | two-sided p |")
    w("|---|---|---|---|")
    for kind, name, c in (("svm", "A1-SVM", R["tuned"]["svm"]), ("lr", "A1-LR", R["tuned"]["lr"])):
        vec, clf = fit_sk(kind, Xb, yb, SEEDS[0], c)
        ok = [pp == r[2] for pp, r in zip(clf.predict(vec.transform(Xh)), sets["heldout"])]
        n10, n01, pv = mcnemar(ho_ok, ok)
        w("| %s (C=%s) | %d | %d | %.4f |" % (name, c, n01, n10, pv))
    w("")
    meta = R["meta"]
    w("Per-seed held-out right of %d: " % n["heldout"] + "; ".join("%s: %s" % (k.split(" (")[0], ",".join(str(x["heldout"]) for x in v["per_seed"])) for k, v in V.items()))
    w("")
    Path(out).write_text("\n".join(out_l) + "\n", encoding="utf8")
    print("\n".join(out_l))


if __name__ == "__main__":
    cmd, work = sys.argv[1], sys.argv[2]
    {"inputs": stage_inputs, "tune": stage_tune, "models": stage_models}.get(cmd, lambda w: None)(work) if cmd != "report" else stage_report(work, sys.argv[3])
