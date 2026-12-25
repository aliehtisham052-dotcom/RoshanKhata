#!/usr/bin/env python3
"""Do vectors that know what a word MEANS help the first stage on sentences nobody trained on? Linear reader alone, vectors alone, and both, on the
same rows. Vectors: a static multilingual model (Model2Vec family, MIT), mean of its word pieces: a table look-up, so a phone could carry it.
usage: compare.py <feat.txt> <rows.tsv> <static model> <name=feat=rows>... ; prints a table (Markdown). The rows must be in the order of the features."""
import hashlib, sys
import numpy as np, scipy.sparse as sp
from collections import Counter
from sklearn.linear_model import LogisticRegression
from model2vec import StaticModel
def feats(p): return [(a[0], a[1], int(a[3]), a[4]) for a in (l.rstrip("\n").split("\t") for l in open(p, encoding="utf-8"))]
def texts(p): return [l.rstrip("\n").split("\t")[3].replace("{NAME}", "Kamran").replace("{ITEM}", "urea") for l in open(p, encoding="utf-8")]
F = [f for f in feats(sys.argv[1]) if f[2] == 0]; X = texts(sys.argv[2]); assert len(F) == len(X), (len(F), len(X))
sets = {a.split("=")[0]: ([f for f in feats(a.split("=")[1])], texts(a.split("=")[2])) for a in sys.argv[4:]}
df = Counter(t.split(":")[0] for f in F for t in f[3].split(" ")); idx = {k: i for i, k in enumerate(sorted(k for k, n in df.items() if n > 1))}
def M(fs):
    r, c, v = [], [], []
    for n, f in enumerate(fs):
        for t in f[3].split(" "):
            k, _, w = t.partition(":")
            if k in idx: r.append(n); c.append(idx[k]); v.append(float(w))
    m = sp.csr_matrix((v, (r, c)), shape=(len(fs), len(idx)), dtype=np.float32); q = np.sqrt(m.multiply(m).sum(1)).A1; q[q == 0] = 1
    return sp.diags(1 / q).dot(m).tocsr()
model = StaticModel.from_pretrained(sys.argv[3])
def V(ts): e = np.asarray(model.encode(ts), np.float32); q = np.linalg.norm(e, axis=1, keepdims=True); q[q == 0] = 1; return sp.csr_matrix(e / q)
kind = lambda l: l.split(".")[0]
Y = [f[1] for f in F]; n = Counter(Y); W = np.array([(1000 / n[y]) ** .6 * (.25 if f[0][:2] in ("c:", "h:", "m:") else 1) for y, f in zip(Y, F)])
A = {"word pieces": lambda f, t: M(f), "vectors": lambda f, t: V(t), "both": lambda f, t: sp.hstack([M(f), V(t)]).tocsr()}
print("| reader | " + " | ".join(f"{k} ({len(v[1])})" for k, v in sets.items()) + " |\n|---|" + "---|" * len(sets))
for name, make in A.items():
    c = LogisticRegression(C=4, max_iter=300, tol=1e-3).fit(make(F, X), Y, sample_weight=W); KS = sorted({kind(l) for l in c.classes_}); K = np.array([[kind(l) == k for k in KS] for l in c.classes_], float); out = []
    for f, t in sets.values():
        P = c.predict_proba(make(f, t)) @ K; ok = np.array([KS[i].upper() == kind(g[1]).upper() for i, g in zip(P.argmax(1), f)]); s = P.max(1) >= .8
        out.append(f"{ok.mean():.1%}; at 0.8 speaks {s.mean():.0%}, wrong {1 - ok[s].mean():.1%}" if s.any() else f"{ok.mean():.1%}")
    print(f"| {name} | " + " | ".join(out) + " |", flush=True)
