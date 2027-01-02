#!/usr/bin/env python3
"""The understanding model as one file for the phone and the computer (2 Jan 2027); read by MeaningModel.kt.

    python3 export.py MODEL.pt OUT.bin            the trained weights, int8 (needs the training folder, --work, never in git)
    python3 export.py --tiny OUT.bin OUT.tsv      a made-up model of a few KB and the answers this file's own reader gives (the tests' files)
    python3 export.py --check MODEL.pt OUT.bin    the trained weights in floats against the file, over a few sentences

File: "RKMEAN01", version (int), length of the rest (long), SHA-256 of the rest, the rest. All little-endian. Every weight matrix is one
signed byte a weight with one scale a row (a row = one output), symmetric; what flows through is turned to bytes on the device, a piece at a
time, from its lowest to its highest (measured on 300 sentences: first meaning as in floats 288 times, symmetric 280); biases, layer norms, heads and cards are floats.
"""
import argparse, base64, collections, glob, hashlib, io, json, os, re, struct, sys, unicodedata
import numpy as np

MAGIC, VERSION = b'RKMEAN01', 1
WORK = '/home/claude/small'
PIECES = 42100  # of the tokenizer's 250,037
POSITIONS = 112  # the longest reading: 1+48+1, 4+1, 22+1, 24+1 = 103
ACT = 'new yes no no_but change more pick again stop'.split()
TONE = 'calm angry sad happy hurry'.split()
ROLE = {'customer': 'gahak', 'supplier': 'company', 'staff': 'mulazim'}


# ---------- writing ----------

class Out(io.BytesIO):
    def int(s, *v): s.write(struct.pack(f'<{len(v)}i', *v))
    def floats(s, a): s.write(np.ascontiguousarray(a, dtype='<f4').tobytes())
    def words(s, ws):
        assert not any('\0' in w for w in ws)
        b = ''.join(w + '\0' for w in ws).encode('utf-8'); s.int(len(ws), len(b)); s.write(b)
    def int8(s, w):
        w = np.asarray(w, dtype=np.float32); sc = np.abs(w).max(1) / 127; sc[sc == 0] = 1
        s.floats(sc); s.write(np.clip(np.floor(w / sc[:, None] + .5), -127, 127).astype(np.int8).tobytes())


def pack(d, path):
    o = Out(); cfg = d['cfg']
    o.int(cfg['hidden'], cfg['heads'], cfg['ffn'], cfg['layers'], len(d['pos']))
    for f in d['fields']: o.words(f)
    o.words(ACT); o.words(TONE); o.words([x for kv in ROLE.items() for x in kv])
    o.int(len(d['table'])); o.write(np.array(d['table'], dtype=np.int8).tobytes())
    o.words(d['pieces']); o.floats(d['scores']); o.floats([d['unk']])
    o.words(list(d['letters'])); o.words(list(d['letters'].values()))
    o.int8(d['emb']); o.floats(d['pos'])
    for a in d['norm']: o.floats(a)
    for lay in d['layers']:
        for kind, *a in lay:
            o.int8(a[0]) if kind == 'm' else o.floats(a[0]); o.floats(a[1])
    for w, b in d['heads']: o.floats(w); o.floats(b)
    o.words([c for c, _ in d['cards']]); o.write(bytes(door for _, door in d['cards'])); o.floats(d['cardv'])
    for w in d['ordinary']: o.words(w)
    b = o.getvalue()
    with open(path, 'wb') as f: f.write(MAGIC + struct.pack('<iq', VERSION, len(b)) + hashlib.sha256(b).digest() + b)
    return path


# ---------- the letters' table (XLM-R's NFKC and the rest), out of sentencepiece's packed trie ----------

def letters(charsmap):
    """Every spelling the tokenizer can look up and what it becomes, so the app needs no trie and no Unicode tables of its own. It looks up
    one letter, or a letter with its marks in under six bytes, and takes the shortest spelling found: the trie's other keys are never met."""
    b = base64.b64decode(charsmap); n = struct.unpack('<I', b[:4])[0]; a = np.frombuffer(b[4:4 + n], dtype='<u4').tolist(); norm = b[4 + n:]
    off = lambda u: (u >> 10) << ((u & (1 << 9)) >> 6)
    out = {}; todo = [(off(a[0]), b'')]
    while todo:
        pos, key = todo.pop()
        for c in range(1, 256):
            p = pos ^ c
            if p >= len(a) or (a[p] & ((1 << 31) | 0xff)) != c: continue
            q = p ^ off(a[p]); k = key + bytes([c])
            if (a[p] >> 8) & 1: i = a[q] & ((1 << 31) - 1); out[k.decode('utf-8')] = norm[i:norm.index(b'\0', i)].decode('utf-8')
            todo.append((q, k))
    return {k: v for k, v in sorted(out.items()) if len(k) == 1 or len(k.encode()) < 6 and not any(k[:i] in out for i in range(1, len(k)))}


# ---------- this file's own reader: the same sums as MeaningModel.kt, so the tests have answers to hold it to ----------

class In:
    def __init__(s, path):
        b = open(path, 'rb').read(); assert b[:8] == MAGIC; v, n = struct.unpack('<iq', b[8:20]); s.b = b[52:]; s.i = 0
        assert v == VERSION and n == len(s.b) and hashlib.sha256(s.b).digest() == b[20:52]
    def take(s, n): s.i += n; return s.b[s.i - n:s.i]
    def int(s): return struct.unpack('<i', s.take(4))[0]
    def floats(s, *sh): return np.frombuffer(s.take(4 * int(np.prod(sh))), dtype='<f4').reshape(sh)
    def words(s): n, b = s.int(), s.int(); w = s.take(b).decode('utf-8').split('\0')[:-1]; assert len(w) == n; return w
    def int8(s, r, c): sc = s.floats(r); return sc, np.frombuffer(s.take(r * c), dtype=np.int8).reshape(r, c)


def softlog(x): x = x - x.max(); return x - np.log(np.exp(x).sum())


class Reader:
    def __init__(s, path):
        f = In(path); H, s.heads, F, L, P = [f.int() for _ in range(5)]; s.H = H
        s.fields = [f.words() for _ in range(7)]; s.acts, s.tones = f.words(), f.words(); r = f.words(); s.roles = dict(zip(r[::2], r[1::2]))
        n = f.int(); s.table = np.frombuffer(f.take(6 * n), dtype=np.int8).reshape(n, 6)
        s.pieces = {w: i for i, w in enumerate(f.words())}; s.scores = f.floats(len(s.pieces)); s.unk = float(f.floats(1)[0]); s.long = max(map(len, s.pieces))
        k = f.words(); s.letters = dict(zip(k, f.words()))
        s.emb = f.int8(len(s.pieces), H); s.pos = f.floats(P, H); s.norm = f.floats(H), f.floats(H); s.layers = []
        for _ in range(L):
            m = lambda r, c: (*f.int8(r, c), f.floats(r)); ln = lambda: (f.floats(H), f.floats(H))
            s.layers.append([m(H, H), m(H, H), m(H, H), m(H, H), ln(), m(F, H), m(H, F), ln()])
        s.out = [(f.floats(len(v), H), f.floats(len(v))) for v in [*s.fields, s.acts, s.tones]]; s.q = f.floats(H, H), f.floats(H)
        s.cards = f.words(); s.doors = list(f.take(len(s.cards))); s.cardv = f.floats(len(s.cards), H); s.ordinary = f.words(), f.words(); assert f.i == len(f.b)

    def clean(s, t):
        g = []
        for ch in t:
            if g and (unicodedata.category(ch)[0] == 'M' or ch in '\u200c\u200d') and (g[-1][-1] in '\u200c\u200d' or unicodedata.category(g[-1][-1]) not in ('Cc', 'Cf', 'Zl', 'Zp')): g[-1] += ch
            else: g.append(ch)
        o = ''
        for c in g:
            hit = next((c[:i] for i in range(1, len(c) + 1) if c[:i] in s.letters), None) if len(c.encode()) < 6 else None
            o += s.letters[hit] if hit is not None else ''.join(s.letters.get(x, x) for x in c)
        while '  ' in o: o = o.replace('  ', ' ')
        return o

    def tokens(s, t):
        t = s.clean(t).replace(' ', '\u2581'); out = []
        if not t: return out
        if t[0] != '\u2581': t = '\u2581' + t
        cut = [i for i, c in enumerate(t) if c == '\u2581'] + [len(t)]
        for a, b in zip(cut, cut[1:]):
            w = t[a:b]; best = [None] * (len(w) + 1); best[0] = (0., 0, 0)
            for i in range(len(w)):
                one = False
                for j in range(i + 1, min(len(w), i + s.long) + 1):
                    p = s.pieces.get(w[i:j])
                    if p is None: continue
                    one |= j == i + 1; v = best[i][0] + float(s.scores[p])
                    if best[j] is None or v > best[j][0]: best[j] = (v, i, p)
                v = best[i][0] + s.unk
                if not one and (best[i + 1] is None or v > best[i + 1][0]): best[i + 1] = (v, i, 3)
            r = []; j = len(w)
            while j: r.append(best[j][2]); j = best[j][1]
            r.reverse(); out += [x for k, x in enumerate(r) if not (x == 3 and k and r[k - 1] == 3)]
        return out

    def ids(s, now, prev='', bot='', role=''):
        a = [0] + s.tokens('query: ' + now)[:48] + [2]; k = len(a)
        if role: a += s.tokens(s.roles[role])[:4] + [2]
        if prev: a += s.tokens(prev)[:22] + [2]
        if bot: a += s.tokens(bot)[:24] + [2]
        return a, k

    def place(s, a, k):
        def lin(m, x):
            sc, w, b = m; lo = np.minimum(x.min(1), 0); hi = np.maximum(x.max(1), 0); sx = np.where(hi > lo, (hi - lo) / 254, 1).astype(np.float32)
            z = np.floor(lo / sx + .5).astype(np.int32); q = np.clip(np.floor(x / sx[:, None] + .5).astype(np.int32) - z[:, None] - 127, -127, 127)
            total = q @ w.T.astype(np.int32) + (z + 127)[:, None] * w.astype(np.int32).sum(1)[None]
            return (total * (sx[:, None] * sc[None]) + b).astype(np.float32)
        def ln(n, x): x = x - x.mean(1, keepdims=True); return (x / np.sqrt((x * x).mean(1, keepdims=True) + 1e-12) * n[0] + n[1]).astype(np.float32)
        from scipy.special import erf
        x = ln(s.norm, s.emb[1][a] * s.emb[0][a][:, None] + s.pos[:len(a)]); d = s.H // s.heads
        cut = lambda y: y.reshape(len(a), s.heads, d).transpose(1, 0, 2)
        for q, ky, v, o, n1, f1, f2, n2 in s.layers:
            z = cut(lin(q, x)) @ cut(lin(ky, x)).transpose(0, 2, 1) / np.sqrt(d); z = np.exp(z - z.max(2, keepdims=True)); z /= z.sum(2, keepdims=True)
            x = ln(n1, x + lin(o, (z @ cut(lin(v, x))).transpose(1, 0, 2).reshape(len(a), s.H).astype(np.float32)))
            g = lin(f1, x); x = ln(n2, x + lin(f2, (g * .5 * (1 + erf(g / np.sqrt(2)))).astype(np.float32)))
        return x[:k].mean(0)

    def read(s, now, prev='', bot='', role=''):
        h = s.place(*s.ids(now, prev, bot, role)); lp = [softlog(w @ h + b) for w, b in s.out]; u = s.q[0] @ h + s.q[1]; c = s.cardv @ (u / np.linalg.norm(u))
        t = s.table; sm = sum(lp[j][t[:, j]] for j in range(6)); F = s.fields; when = F[6][int(lp[6].argmax())]; out = {}
        for i in np.argsort(-sm, kind='stable')[:16]:
            m = [F[j][t[i, j]] for j in range(6)]
            if m[0] in ('book', 'do'):
                key = (m[0], m[4]) if m[0] == 'do' else (m[0], m[1], 'rows' if m[2] in ('who', 'which', 'list') else m[2], *m[3:])
                if key not in out: out[key] = (float(sm[i]), m, when if m[0] == 'book' else 'none', '')
            else:
                ks = [q for q in range(len(c)) if s.doors[q] == t[i, 0]]
                if ks:
                    l = softlog(c[ks] / .05)
                    for q in np.argsort(-l, kind='stable')[:4]: out[(m[0], s.cards[ks[q]])] = (float(sm[i] + l[q]), m, 'none', s.cards[ks[q]])
        r = sorted(out.values(), key=lambda z: -z[0]); p = np.exp(np.array([z[0] for z in r]) - r[0][0]); p /= p.sum()
        act = s.acts[int(lp[7].argmax())] if prev or bot else 'new'
        return [(*z[1:], float(y)) for z, y in zip(r, p)][:6], act, s.tones[int(lp[8].argmax())], h / np.linalg.norm(h)


# ---------- the trained model ----------

def keep(tok, work, score):
    """The pieces our nine languages use: round 4's count over open text (seen.json), every piece of the lessons, pages and names, and
    every single letter and sign of our scripts, so no word of them falls to "unknown"."""
    u = set(json.load(open(work + '/r4/seen.json'))) | {0, 1, 2, 3}
    for f in lessons(work) + [work + '/r9/goods.tsv', work + '/r9/names.tsv', work + '/r9/service/services.tsv']:
        for l in open(f, encoding='utf-8'):
            for x in l.rstrip('\n').split('\t'): u.update(tok.encode(x).ids); u.update(tok.encode(x.lower()).ids)
    for c in json.load(open(work + '/r4/cards_r9.json')).values():
        for x in [c['name'], *c['text'].values()]: u.update(tok.encode(x).ids)
    ours = lambda o: o < 0x250 or 0x600 <= o <= 0x6ff or 0x750 <= o <= 0x77f or 0x900 <= o <= 0x97f or 0x980 <= o <= 0x9ff or 0x2010 <= o <= 0x203f or o in (0x20b9, 0x2581)
    u.update(i for w, i in tok.get_vocab().items() if len(w.lstrip('\u2581')) <= 1 and all(ours(ord(c)) for c in w))
    # the room left under 40 MB goes to the commonest other pieces of our scripts
    more = sorted((i for w, i in tok.get_vocab().items() if i not in u and all(ours(ord(c)) for c in w)), key=lambda i: -score[i])
    return sorted(u | set(more[:max(0, PIECES - len(u))]))


def lessons(work):
    """The taught sentences (never an exam's): where the sentence stands is the file's own matter, so callers read whole lines."""
    u = work + '/u/v2/'
    return [f for p in (u + 'free/*.tsv', u + 'old.tsv', work + '/r7/gap/*.tsv', work + '/r9/train/*.tsv', work + '/r4/free/*.tsv', work + '/r4/dia/*.tsv',
                        work + '/r8/free/*.tsv', work + '/r8/dia/*.tsv') for f in sorted(glob.glob(p))]


def ordinary(work, known=4, asked=40):
    """The words the lessons themselves are written in (names and goods stand there as {name}, {item}), and of those the commonest. A shop's
    name that is one known word, or made only of the commonest ("cash sale"), is not covered by a taught word (MeaningReader): the model
    knows it, and the sentence may well mean the word itself."""
    c = collections.Counter()
    for f in lessons(work):
        for l in open(f, encoding='utf-8'):
            p = l.rstrip('\n').split('\t'); t = p[2] if f.endswith('old.tsv') else ' '.join(p[1:4]) if '/dia/' in f else p[1]
            c.update({w for w in re.findall(r'[\w\u0900-\u0963\u0980-\u09e3\u064b-\u065f]+', re.sub(r'\{\w+\}', ' ', t.lower())) if w[0].isalpha()})
    return [sorted(w for w, n in c.items() if n >= k) for k in (known, asked)]


def trained(pt, work):
    os.environ['HF_HUB_OFFLINE'] = '1'; here = os.getcwd(); pt = os.path.abspath(pt); os.chdir(work + '/r4'); sys.path.insert(0, work + '/r4')
    import torch, r11
    r11.CARD.clear(); r11.CARD.update(json.load(open('cards_r9.json'))); from dec import T, IX; from lib import V, H
    torch.set_num_threads(1); net = r11.build(); miss = net.load_state_dict(torch.load(pt), strict=False)
    assert not miss.unexpected_keys and all('word_emb' in k for k in miss.missing_keys), miss
    net.eval(); ks = list(r11.CARD); cm = r11.cmat(net, ks).numpy(); os.chdir(here); return net, ks, cm, r11, V, H, IX


def real(pt, out, work):
    net, ks, cm, r11, V, H, IX = trained(pt, work); j = json.load(open(work + '/e5/tokenizer.json')); voc = j['model']['vocab']; k = keep(r11.tok, work, [v for _, v in voc])
    sd = {a: b.float().numpy() for a, b in net.state_dict().items()}; e = 'e.embeddings.'; lays = []
    for i in range(net.e.config.num_hidden_layers):
        p = f'e.encoder.layer.{i}.'; g = lambda n, m='m': (m, sd[p + n + '.weight'], sd[p + n + '.bias'])
        lays.append([g('attention.self.query'), g('attention.self.key'), g('attention.self.value'), g('attention.output.dense'), g('attention.output.LayerNorm', 'n'),
                     g('intermediate.dense'), g('output.dense'), g('output.LayerNorm', 'n')])
    c = net.e.config; doors = V['door']
    d = dict(cfg=dict(hidden=c.hidden_size, heads=c.num_attention_heads, ffn=c.intermediate_size, layers=len(lays)), fields=[V[h] for h in H], table=IX,
             pieces=[voc[i][0] for i in k], scores=[voc[i][1] for i in k], unk=min(s for _, s in voc) - 10,
             letters=letters(j['normalizer']['normalizers'][0]['precompiled_charsmap']), emb=sd[e + 'word_embeddings.weight'][k],
             pos=sd[e + 'position_embeddings.weight'][:POSITIONS] + sd[e + 'token_type_embeddings.weight'][0], norm=(sd[e + 'LayerNorm.weight'], sd[e + 'LayerNorm.bias']),
             layers=lays, heads=[(sd[n + '.weight'], sd[n + '.bias']) for n in [f'h.{i}' for i in range(7)] + ['act', 'tone', 'q']],
             cards=[(x, doors.index(r11.CARD[x]['door'])) for x in ks], cardv=cm, ordinary=ordinary(work))
    pack(d, out); print('pieces', len(k), 'letters', len(d['letters']), 'table', len(IX), 'cards', len(ks), 'ordinary words', [len(w) for w in d['ordinary']])
    print('file', os.path.getsize(out), 'bytes, sha256', hashlib.sha256(open(out, 'rb').read()).hexdigest())


# ---------- the made-up model of the tests ----------

FIELDS = [x.split() for x in ('book help do term talk outside',
    'none balance payment sale purchase stock expiry price expense cash profit cheque instalment return staff order scheme customer promise',
    'none amount quantity count date who which list rate yesno compare reason', 'none most least first last', 'none in out', 'no yes',
    'none today yesterday this_week last_week this_month last_month this_year last_year season other')]
SAID = [('urea ka stock kitna hai', '', '', ''), ('Akbar se kitna lena hai?', '', '', 'customer'), ('aur kal?', 'aaj ki sale kitni hui', 'Aaj ki sale 4,500.', ''),
        ('یوریا کا اسٹاک کتنا ہے؟', '', '', ''), ('آج کی  بکری', 'کل', '', 'staff'), ('यूरिया का रेट क्या है', '', '', ''), ('ইউরিয়ার দাম কত', '', '', 'supplier'),
        ('ＵＲＥＡ ﷼ ½ kg', '', '', ''), ('salam \U0001F600 \U0001F600', '', 'Ji?', ''), ('a\u030a\u0323 e\u0301 \u0627\u0653', '', '', ''), ('', '', '', ''),
        ('how do i back up my khata on a new phone and then look at last month\'s sale of every item that came from the same company since the first', 'x ' * 40, 'y ' * 40, 'customer')]


def tiny(out, tsv):
    r = np.random.default_rng(313); n = lambda *s: r.standard_normal(s).astype(np.float32); H, F = 24, 40
    text = ' '.join(x for s in SAID for x in s[:3]) + ' query: gahak company mulazim urea Akbar'
    ch = sorted(set(unicodedata.normalize('NFKC', text)) - {' ', '\U0001F600', '½'}); ps = ['<s>', '<pad>', '</s>', '<unk>', '\u2581'] + ch
    for w in text.split():
        w = '\u2581' + unicodedata.normalize('NFKC', w)
        for a, b in ((0, 3), (0, 4), (2, 5), (0, len(w))):
            if 1 < len(w[a:b]) <= 9 and w[a:b] not in ps and '\U0001F600' not in w: ps.append(w[a:b])
    book = [[0, a, w, p, s, x] for a in range(1, 19) for w, p, s, x in ((1, 0, 1, 0), (5, 1, 1, 0), (7, 0, 2, 1))]
    lay = lambda: [('m', n(H, H) * .3, n(H) * .1)] * 4 + [('n', 1 + n(H) * .1, n(H) * .1), ('m', n(F, H) * .3, n(F) * .1), ('m', n(H, F) * .3, n(H) * .1), ('n', 1 + n(H) * .1, n(H) * .1)]
    cv = n(9, H); cv /= np.linalg.norm(cv, axis=1, keepdims=True)
    let = {'\u212b': '\u00e5', 'e\u0301': '\u00e9', 'a\u030a': '\u00e5', '\u0627\u0653': '\u0622', '\uFDFC': '\u0631\u06cc\u0627\u0644', '½': '1\u20442', '\u00a0': ' ', '\t': ' ', '\u200b': ''}
    let.update({chr(0xFF01 + i): chr(0x21 + i) for i in range(94)})
    d = dict(cfg=dict(hidden=H, heads=2, ffn=F, layers=2), fields=FIELDS, table=book + [[d, 0, 0, 0, s, 0] for d in range(1, 6) for s in ((1, 2, 0) if d == 2 else (0,))],
             pieces=ps, scores=[0, 0, 0, 0] + [-3 - 1.37 * (i % 7) - 4 * (len(p) == 1) for i, p in enumerate(ps[4:])], unk=-25., letters=dict(sorted(let.items())),
             emb=n(len(ps), H), pos=n(POSITIONS, H) * .3, norm=(1 + n(H) * .1, n(H) * .1), layers=[lay() for _ in range(2)],
             heads=[(n(len(v), H) * .5, n(len(v)) * .1) for v in [*FIELDS, ACT, TONE]] + [(n(H, H) * .2, n(H) * .1)],
             cards=[(f'card_{i}', (1, 3, 4, 5)[i % 4]) for i in range(9)], cardv=cv, ordinary=['aaj cash hai hui ka kal khata ki kitna kitni kya lena mein milk rate sale se stock کا کتنا ہے'.split(), 'cash hai ka khata ki kitna kitni rate sale'.split()])
    pack(d, out); m = Reader(out)
    with open(tsv, 'w', encoding='utf-8', newline='\n') as f:
        f.write('# said, before, offered, role | tokens | readings (door about want pick side not when card p) | act | tone | place. Written by scripts/hudhud_model/export.py --tiny\n')
        for s in SAID:
            a, k = m.ids(*s); reads, act, tone, v = m.read(*s)
            f.write('\t'.join([*s, ' '.join(map(str, a)) + f' /{k}', ' ; '.join(' '.join([*x, w, c or '-', f'{p:.5f}']) for x, w, c, p in reads), act, tone, ' '.join(f'{x:.5f}' for x in v)]) + '\n')
    print('tiny', os.path.getsize(out), 'bytes', len(ps), 'pieces')


def check(pt, path, work):
    import torch
    net, ks, cm, r11, V, H, IX = trained(pt, work); m = Reader(path)
    for s in SAID:
        if not s[0]: continue
        with torch.no_grad(): h = net.pool1([r11.ids(*s)])[0].numpy()
        g = m.place(*m.ids(*s)); print(round(float(h @ g / np.linalg.norm(h) / np.linalg.norm(g)), 5), m.read(*s)[0][0], s[0][:40])


if __name__ == '__main__':
    a = argparse.ArgumentParser(); a.add_argument('files', nargs=2); a.add_argument('--tiny', action='store_true'); a.add_argument('--check', action='store_true'); a.add_argument('--work', default=WORK); z = a.parse_args()
    tiny(*z.files) if z.tiny else check(*z.files, z.work) if z.check else real(*z.files, z.work)
