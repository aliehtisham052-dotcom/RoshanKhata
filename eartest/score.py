#!/usr/bin/env python3
"""score.py <heard.tsv>...: what a ledger needs, from the text alone (the assistant's own reading of it: EarReadTest.kt).
sum = the exact sum stands in the heard text, as its words or as figures; name = every word of the name stands there, letter for letter
after one spelling of look-alike letters; side = the word that says who gave (ko/ne/se) and the verb's stem both stand. Strict on purpose."""
import csv, pathlib, re, sys
rows = list(csv.DictReader(open(pathlib.Path(__file__).with_name("sentences.tsv"), encoding="utf-8"), delimiter="\t"))
MAP = str.maketrans({"ي":"ی","ى":"ی","ك":"ک","ه":"ہ","ة":"ہ","ۃ":"ہ","أ":"ا","ؤ":"و", **{chr(0x6F0+i): str(i) for i in range(10)}, **{chr(0x660+i): str(i) for i in range(10)}})
def norm(t):
    t = t.translate(MAP).replace("لئے","لیے").replace("دئے","دیے").replace("دیئے","دیے").replace("کئے","کیے")
    t = re.sub(r"(?<=\d),(?=\d)", "", t); t = re.sub(r"[\u064B-\u0655\u0670\u200b-\u200f]", "", t)
    return re.sub(r"[^\w\s.]", " ", t).replace(".", " ").lower().split()
def dist(a, b):
    p = list(range(len(b) + 1))
    for i, x in enumerate(a, 1):
        q = [i]
        for j, y in enumerate(b, 1): q.append(min(q[-1] + 1, p[j] + 1, p[j-1] + (x != y)))
        p = q
    return p[-1]
def run(h, n): return any(h[i:i+len(n)] == n for i in range(len(h) - len(n) + 1))
STEM = {"دیے":("دی","دیا","دیے"),"دیا":("دی","دیا","دیے"),"دی":("دی","دیا","دیے"),"لیے":("لی","لیا","لیے"),"لی":("لی","لیا","لیے"),"کیے":("واپس",),"ہوئے":("وصول",)}
def score(path):
    H = dict(l.rstrip("\n").split("\t", 1) for l in open(path, encoding="utf-8") if not l.startswith("#") and "\t" in l)
    c = dict(w=0, W=0, e=0, C=0, n=0, sum=0, S=0, name=0, N=0, side=0, D=0, all=0, exact=0, deva=0)
    for r in rows:
        if r["id"] not in H: continue
        a, h = norm(r["text"]), norm(H[r["id"]]); c["n"] += 1; c["w"] += dist(a, h); c["W"] += len(a)
        c["e"] += dist("".join(a), "".join(h)); c["C"] += len("".join(a)); c["exact"] += a == h; c["deva"] += bool(re.search("[\u0900-\u097F]", H[r["id"]]))
        nm = not r["name"] or run(h, norm(r["name"])); sm = sd = True
        if r["name"]: c["N"] += 1; c["name"] += nm
        if r["sum"]:
            sm = run(h, norm(r["sumwords"])) or r["sum"] in h; c["S"] += 1; c["sum"] += sm
            p = a[a.index(norm(r["name"])[-1]) + 1]; sd = p in h and any(v in h for v in STEM[a[-1]]); c["D"] += 1; c["side"] += sd
            c["all"] += nm and sm and sd
    pc = lambda x, y: f"{100*x/y:.1f}% ({x}/{y})" if y else "-"
    print(f"{pathlib.Path(path).stem}: rows {c['n']} WER {100*c['w']/c['W']:.1f}% CER {100*c['e']/c['C']:.1f}% | sum {pc(c['sum'],c['S'])} | name {pc(c['name'],c['N'])} | side words {pc(c['side'],c['D'])} | all three {pc(c['all'],c['S'])} | whole sentence exact {pc(c['exact'],c['n'])} | rows with Hindi letters {c['deva']}")
def plain(ref, path):   # real speech with no shop facts: word and letter errors only
    R, H = [dict(l.rstrip("\n").split("\t", 1) for l in open(p, encoding="utf-8") if not l.startswith("#") and "\t" in l) for p in (ref, path)]
    w = W = e = C = 0
    for k in H:
        a, h = norm(R[k]), norm(H[k]); w += dist(a, h); W += len(a); e += dist("".join(a), "".join(h)); C += len("".join(a))
    print(f"{pathlib.Path(path).stem}: rows {len(H)} WER {100*w/W:.1f}% CER {100*e/C:.1f}%")
A = sys.argv[1:]
if A and A[0] == "--ref":
    for p in A[2:]: plain(A[1], p)
else:
    for p in A: score(p)
