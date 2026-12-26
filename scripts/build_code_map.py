#!/usr/bin/env python3
"""Writes docs/code-map.md: the app's segments, from file names and references only.
Run from anywhere: python3 scripts/build_code_map.py   (hand notes live in NOTES below)."""
import collections, os, re, subprocess, textwrap

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
os.chdir(ROOT)

# Order matters: the first pattern that matches a file name wins.
SEGMENTS = [
 ('assistant', 'Assistant (Hudhud)', r'Hudhud|^Answer|^Voice(Entry|Question|Language)|^(StrictWords|SumWords|NotWords|PhoneHabits)|Speak|Listen'),
 ('sync', 'Sync aur backup', r'Sync|^Live(?!Test)|Backup|Restore|Snapshot|DailyCop|Drive|Relay|BookMerge|Waris|Viewer|PushWake|Wake|Merge(?!d)|Cloud|Lan(Road)?|OkLines|JdkLines|PhotoArchive|ImageReattach|BookRecovery|BookHealth|EraseAll|MovedBook|PointerMend'),
 ('cashbook', 'Cashbook, cheque, din band', r'Cash(?!ier)|Cheque|DayClose|Drawer|DayBook|ZReport'),
 ('stock', 'Stock aur products', r'Stock|Product(?!Customers)|Inventory|Expir|Fefo|Batch|Units?($|Words)|Barcode|Order(?!Paste)s?|Inspector|Register|Label|Variant|PriceTier|PriceCheck|RateList|SupplierRates|Serials|JobCard|Job(s|Draft)|Scale|ItemGroup|ItemGrid'),
 ('bill', 'Bill, invoice, counter (POS)', r'Bill|Invoice|Sale(?!sReport)|Counter|Receipt|Document|Return|Scheme|Commission|Loyalty|Shift|OrderPaste|EscPos|ThermalReceipt|Note(Document)|Payment(Method|Request|Details|Scan)|Quot|DocConvert|DocChain|SaleSaved'),
 ('reports', 'Reports', r'Report|Insight|Aging|Profit|Lapsed|Season|Zakat|Statement|PdfExport|PdfPreview|Radar|FollowUp|Reminder|TablePrint|Cashflow|CsvExport|LedgerCsv|Alerts|Automat|PaymentHabit|CashFlow'),
 ('staff', 'Staff ijazat, PIN, audit, seal', r'Access|Staff|Audit|Pin|Lock|Gate|Seal(?!Face)|Security|Privacy|PaySlip'),
 ('khata', 'Khata (gahak, udhaar, plans)', r'Khata(?!Dao|Database)|Party|Entry|Ledger|Plan|Installment|Contact|Customer|Duplicate|RecycleBin|Bin(Adapter|Kinds|Photos)|Qarz|CreditLimit|DuePicker|DueDays|MeraKhata|Notebook|Entities'),
 ('design', 'Card, poster, PDF look', r'Poster|Card|Logo|CoinFace|SealFace|Hero|Ktx|Studio|CrateFace|Graves|Template|Pdf|Branding'),
 ('core', 'Mushtarak: database, settings, zaban, UI', r'.'),
]
NAMES = {k: n for k, n, _ in SEGMENTS}
# Hand notes. Source: CLAUDE.md and the handover, not re-checked against code unless said.
NOTES = {
 'khata': 'Qarz-e-Hasna sale nahi. Opening balance (`entryKind`) sale nahi. Supplier ka "I got" Goods ya Money.',
 'bill': 'Sale khata ke upar aik document hai; void/return ulta likhte hain, mitate nahi. Invoice hi "Documents" hai.',
 'stock': 'Stock hamesha rows se jama hota hai; batch ka bacha hua sirf `Fefo` se.',
 'cashbook': 'Drawer ka qaida `DayCloseMath.drawerByTheBooks`.',
 'reports': 'Bikri ki rakam `salesTotalBetween`; har figure aik hi qaide se.',
 'sync': 'Schema badle to dono device update; `SyncSchema` aur `BackupCodec` mein column jorna lazmi.',
 'assistant': 'Sirf parhta hai, save nahi karta. Tafseel: `docs/engine-map.md`.',
 'staff': 'Naya DAO write: gate ya audit row (`scripts/check_dao_gates.py`), aur `gen_viewer_dao.py`.',
 'design': 'Desktop ki poster/invoice/card copies `scripts/gen_desktop_*.py` se banti hain; haath se na badlo.',
 'core': 'Har naya jumla 9 zubanon mein (`app/src/main/res/values*/strings.xml`, `scripts/check_strings.py`).',
}

def git(*a): return subprocess.check_output(['git', *a], text=True)
files = [f for f in git('ls-files', 'app/src', 'shared/src', 'desktop/src').split() if f.endswith(('.kt', '.java'))]
is_test = lambda f: re.search(r'/\w*[tT]est/', f) is not None
text = {f: open(f, encoding='utf-8', errors='replace').read() for f in files}
base = lambda f: os.path.basename(f).rsplit('.', 1)[0]
CORE_FIXED = {'KhataDao', 'KhataDatabase', 'KhataDatabaseAndroid', 'DesktopDatabase', 'Migrations'}

def seg_of(name):
    if name in CORE_FIXED or re.fullmatch(r'Schema\d+', name): return 'core'
    for k, _, p in SEGMENTS:
        if re.search(p, name): return k
    return 'core'

main = [f for f in files if not is_test(f)]
tests = [f for f in files if is_test(f)]
seg = {f: seg_of(base(f)) for f in main}
owner = {base(f): seg[f] for f in main}
words = {f: set(re.findall(r'\b[A-Za-z_]\w+\b', text[f])) for f in files}
for f in tests:
    n = re.sub(r'(OnDevice)?(Desktop)?Test$', '', base(f))
    s = seg_of(n)
    if s == 'core':
        c = collections.Counter(owner[w] for w in words[f] & owner.keys() if owner[w] != 'core')
        if c: s = c.most_common(1)[0][0]
    seg[f] = s

# DAO function -> tables named in its own @Query
dao_path = next(f for f in main if base(f) == 'KhataDao')
tables, q = {}, ''
for m in re.finditer(r'@Query\(\s*((?:"""[\s\S]*?"""|"(?:\\.|[^"\\])*"|\s|\+)+)|\bfun\s+(\w+)', text[dao_path]):
    if m.group(1): q = m.group(1)
    else:
        t = set(re.findall(r'\b(?:FROM|JOIN|INTO|UPDATE)\s+`?([a-z][a-z_]+)', q))
        if t: tables[m.group(2)] = t
        q = ''

def platform(f):
    if f.startswith('app/'): return 'Phone'
    if f.startswith('desktop/'): return 'Windows'
    return 'Shared'

def wrap(label, items):
    return textwrap.wrap(f'- **{label}:** ' + ', '.join(items), 150, subsequent_indent='  ',
                         break_long_words=False, break_on_hyphens=False)

sync_src = next(text[f] for f in main if base(f) == 'SyncSchema')
out = [f'# Code map (commit `{git("rev-parse", "--short=10", "HEAD").strip()}`)', '',
 'Banaya: `python3 scripts/build_code_map.py`. Segment **file ke naam se** tay hota hai, is liye koi file ghalat segment',
 'mein ho sakti hai (**verify nahi hua**). "Jura hua" aur "Tables" script ne code ke naamon se gine hain, chala kar nahi.', '',
 '## Kaise istemal karein', '',
 '1. Kaam ka segment chuno; sirf us ki files parho.', '2. "Jura hua" wale segments mein se sirf wo class dhoondo jo istemal ho (`grep -rn ClassName`).',
 '3. `python3 scripts/bug_finder.py --find "masla"`, `docs/test-map.md`; assistant ke liye `docs/engine-map.md`.',
 '4. File badle, naya feature aaye: script dobara chalao.', '',
 'Screen wali line mein: P = Phone, W = Windows, S = Shared. `?` = script ko nahi mila (**verify nahi hua**); "table nahi"',
 'ka matlab yeh nahi ke screen kuch save nahi karti (prefs ya file ho sakti hai).', '',
 'Raaste: Phone `app/src/main/java/com/innovation313/roshankhata/`, Shared `shared/src/jvmSharedMain/kotlin/` (ya java),',
 'Windows `desktop/src/main/kotlin/`. File ka poora raasta: `git ls-files | grep /Naam.kt`.', '']

for k, title, _ in SEGMENTS:
    mine = [f for f in main if seg[f] == k]
    if not mine: continue
    out += [f'## {title}', '']
    if k in NOTES: out += [f'Note (CLAUDE.md se, code se verify nahi hua): {NOTES[k]}', '']
    scr = [base(f) for f in mine if re.search(r'(Activity|Pane|Screen|Sheet)$', base(f))]
    for p in ('Phone', 'Windows', 'Shared'):
        items = sorted({base(f) for f in mine if platform(f) == p}, key=lambda n: (n not in scr, n))
        if items: out += wrap(f'{p} ({len(items)})', [f'**{n}**' if n in scr else n for n in items])
    used = collections.Counter()
    for f in mine:
        for w in words[f] & tables.keys(): used.update(tables[w])
    if used and k != 'core': out += wrap('Tables (DAO se)', [t for t, _ in used.most_common(10)])
    link = collections.Counter()
    for f in mine:
        for w in words[f] & owner.keys():
            if owner[w] not in (k, 'core'): link[owner[w]] += 1
    back = collections.Counter(seg[f] for f in main if seg[f] not in (k, 'core')
                               and any(owner.get(w) == k for w in words[f]))
    if k != 'core':
        out += wrap('Jura hua (yeh istemal karta hai)', [f'{a} {n}' for a, n in link.most_common()] or ['-'])
        out += wrap('Jura hua (ise istemal karte hain, files)', [f'{a} {n}' for a, n in back.most_common()] or ['-'])
    if k != 'core':
        src = '\n'.join(text[f] for f in mine)
        perms = sorted(set(re.findall(r'\bPermission\.([A-Z][A-Z_]+)', src)))
        out += wrap('Staff ijazat (code mein naam)', perms or ['koi nahi mila (verify nahi hua)'])
        tabs = sorted({t for t, _ in used.most_common(10)})
        nosync = [t for t in tabs if not re.search(rf'["\']{t}["\']', sync_src)]
        out += wrap('Sync', ['upar wali tables `SyncSchema` mein hain' if tabs and not nosync else
                             ('`SyncSchema` mein naam nahi: ' + ' '.join(nosync) if nosync else 'table nahi mili (verify nahi hua)')])
        out += wrap('Backup', ['har column ki jaanch `scripts/check_book_columns.py` (yahan nahi chalayi)'])
        lang = sum(1 for f in mine if re.search(r'R\.(string|plurals)\.|\bW[PA]?\.\w|@string/', text[f]))
        out += wrap('9 zubanein', [f'{lang} files strings istemal karti hain'])
    screens = sorted((f for f in mine if re.search(r'(Activity|Pane|Screen)$', base(f))), key=lambda f: (platform(f), base(f)))
    if screens:
        out += ['', 'Screen | data (tables) | kholne wali file | test (naam ka zikr)', '']
        for f in screens:
            n = base(f)
            tb = collections.Counter()
            for w in words[f] & tables.keys(): tb.update(tables[w])
            callers = sorted(base(g) for g in main if g != f and n in words[g])
            tst = sorted((base(g) for g in tests if n in words[g]), key=lambda x: (not x.startswith(n), x))
            cell = lambda l, m: (' '.join(l[:m]) + (f' +{len(l)-m}' if len(l) > m else '')) or '?'
            out.append(f'- `{n}` ({platform(f)[0]}) | {cell([a for a, _ in tb.most_common()], 3)} | {cell(callers, 2)} | {cell(tst, 2)}')
        out.append('')
    t = [f for f in tests if seg[f] == k]
    size = lambda f: -sum(1 for w in words[f] & owner.keys() if owner[w] == k)
    show = [base(f) for f in sorted(t, key=lambda f: (size(f), f))[:14]]
    out += wrap(f'Tests ({len(t)})', show + ([f'+{len(t) - len(show)} aur'] if len(t) > len(show) else [])) if t else ['- **Tests:** koi naam se nahi mila (verify nahi hua)']
    out.append('')

open('docs/code-map.md', 'w', encoding='utf-8').write('\n'.join(out))
print(len(out), 'lines')
for k, *_ in SEGMENTS: print(k, sum(1 for f in main if seg[f] == k), sum(1 for f in tests if seg[f] == k))
