#!/usr/bin/env python3
"""Learns the first stage from MindDump's features and writes the file HudhudUtterance.decode reads.
usage: train.py <feat.txt> <taught.txt> <model.bin> [--c 4] [--min 2] ; linear, multinomial; calibrated on pattern groups it did not see."""
import gzip, hashlib, io, struct, sys, time
import numpy as np, scipy.sparse as sp
from sklearn.linear_model import LogisticRegression
from collections import Counter
feat, taught, out = sys.argv[1:4]
opt = lambda n, d: float(sys.argv[sys.argv.index(n) + 1]) if n in sys.argv else d
C, MIN, MAXF = opt("--c", 4.0), int(opt("--min", 2)), int(opt("--max", 24000))
def load(p):
    g, y, lang, copy, X = [], [], [], [], []
    for line in open(p, encoding="utf-8"):
        a = line.rstrip("\n").split("\t")
        g.append(a[0]); y.append(a[1]); lang.append(a[2]); copy.append(int(a[3])); X.append([(int(i), float(v)) for i, v in (t.split(":") for t in a[4].split(" ") if t)])
    return g, y, lang, copy, X
g, y, lang, copy, X = load(feat)
labels = sorted(set(y)); at = {l: i for i, l in enumerate(labels)}; Y = np.array([at[v] for v in y])
def matrix(X, idx):
    r, c, v = [], [], []
    for k, row in enumerate(X):
        for i, w in row:
            j = idx.get(i)
            if j is not None: r.append(k); c.append(j); v.append(w)
    M = sp.csr_matrix((v, (r, c)), shape=(len(X), len(idx)), dtype=np.float32)
    n = np.sqrt(M.multiply(M).sum(1)).A1; n[n == 0] = 1
    return sp.diags(1 / n).dot(M).tocsr().astype(np.float32)
groups = {}
for k, gr in enumerate(g): groups.setdefault(gr, set())
df = {}
for gr, row in zip(g, X):
    for i, _ in row: df.setdefault(i, set()).add(gr)
idx = {i: n for n, i in enumerate(sorted(i for i, s in df.items() if len(s) >= MIN))}
print("rows", len(y), "features", len(idx), "labels", len(labels), flush=True)
M = matrix(X, idx)
dev = np.array([int(hashlib.sha256(v.encode()).hexdigest(), 16) % 7 == 0 for v in g]); cp = np.array(copy)
n = Counter(y); W = np.array([(1000.0 / n[v]) ** 0.6 * (0.5 if c else 1.0) for v, c in zip(y, copy)])
# The open sets are phone and home commands in English and Roman Hindi: they teach "outside", but must not own every sentence of those languages.
OPEN = opt("--open", 0.25); W *= np.array([OPEN if v[:2] in ("c:", "h:", "m:") else 1.0 for v in g])
fit = lambda m: LogisticRegression(C=C, max_iter=250, tol=1e-3).fit(M[m], Y[m], sample_weight=W[m])
kinds = [l.split(".")[0] for l in labels]; K = sorted(set(kinds)); KM = np.array([[k == q for q in K] for k in kinds], float); KY = np.array([K.index(v.split(".")[0]) for v in y])
def soft(S, T): Z = S / T; Z = Z - Z.max(1, keepdims=True); E = np.exp(Z); return E / E.sum(1, keepdims=True)
t0 = time.time(); m = fit(~dev); d = dev & (cp == 0); S = m.decision_function(M[d])
best = min(np.arange(0.3, 3.01, 0.05), key=lambda T: -np.log(np.maximum((soft(S, T) @ KM)[np.arange(d.sum()), KY[d]], 1e-9)).mean())
P = soft(S, best) @ KM; pk = P.argmax(1); ok = pk == KY[d]
print(f"dev (unseen patterns) {d.sum()} rows, kind right {ok.mean():.3f}, shade right {(S.argmax(1) == Y[d]).mean():.3f}, heat {best:.2f}, {time.time() - t0:.0f}s")
gd = np.array(g)[d]; pat = np.char.startswith(gd.astype(str), "p:"); print(f"  own patterns only: {pat.sum()} rows, kind right {ok[pat].mean():.3f}")
for th in (.5, .6, .7, .8, .9, .95): a = P.max(1) >= th; print(f"  at {th}: speaks {a.mean():.3f}, wrong when it speaks {1 - ok[a].mean():.3f}")
for q in K: a = KY[d] == K.index(q); print(f"  {q}: {a.sum()} rows, right {ok[a].mean():.3f}, taken for", Counter(K[x] for x in pk[a & ~ok]).most_common(3))
if "--show" in sys.argv:
    R = [l.rstrip("\n").split("\t") for l in open(sys.argv[sys.argv.index("--show") + 1], encoding="utf-8")]; o = [k for k in range(len(y)) if copy[k] == 0]; dd = [n for n, k in enumerate(o) if dev[k]]; seen = set()
    for n, j in enumerate(dd):
        if not ok[n] and R[j][0] not in seen: seen.add(R[j][0]); print("   ", R[j][1], "->", K[pk[n]], round(P[n].max(), 2), "|", R[j][3])
if "--dev" in sys.argv: sys.exit()
m = fit(np.ones(len(y), bool)); A = m.coef_; b = m.intercept_
strong = np.sort(np.argsort(-np.abs(A).max(0))[:MAXF])
ids = np.array(sorted(idx, key=idx.get))[strong]; A = A[:, strong]; scale = np.abs(A).max() / 127
q = np.rint(A / scale).astype(np.int8)
S2 = M[:, strong] @ (q.T * scale) + b; print("cut and rounded: training kinds unchanged", ((soft(S2, best) @ KM).argmax(1) == (soft(M @ m.coef_.T + b, best) @ KM).argmax(1)).mean())
f = io.BytesIO(); w = lambda s, *v: f.write(struct.pack(">" + s, *v))
w("i", 0x524B4B31); w("H", len(labels))
for l in labels: e = l.encode(); w("H", len(e)); f.write(e)
w("ff", best, scale); w(f"{len(b)}f", *b)
tt = sorted(int(x) for x in open(taught)); w("i", len(tt)); w(f"{len(tt)}i", *tt); w("i", len(ids)); w(f"{len(ids)}i", *[int(i) for i in ids]); f.write(q.T.astype(np.int8).tobytes())
z = gzip.compress(f.getvalue(), 9, mtime=0); open(out, "wb").write(z); print("file", len(z), "bytes; in memory about", len(f.getvalue()))
