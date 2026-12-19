#!/usr/bin/env python3
"""Reply plan data checks (docs/reply-plan-design-15dec2026.md, hard rules R1-R9, data side only; step 1, 15 Dec 2026).

    python3 scripts/check_reply_plan.py           # check (Strings CI); exit 1 on any problem
    python3 scripts/check_reply_plan.py --write   # write HudhudReplyWords.kt from signals.tsv, then check

Checks the DATA the reply plan ships, without any engine code:
  signals  shared/hudhud/reply/signals.tsv: columns, nine languages x nine signals (seven moods, two act cues) all present, no empty/duplicate/tabbed word;
           a word may carry one marker ('=' its own language only, '^' the sentence's first word only); the table the app ships
           (shared/.../data/HudhudReplyWords.kt) is exactly what --write makes of the TSV (build step 2, 15 Dec 2026).
  strings  the eight hudhud_reply_* keys (exactly that set, R4) in all nine locales: placeholders only %1$s and only in ji_named,
           no digit / currency sign / % / book name (R3), no flattery stem (R4), no tum/tu/tera form (R5).
  respect  R5 over EVERY hudhud_* string of every locale (an old slip is caught too).
  scenarios scripts/experiments/reply/scenarios.tsv: 51 scenarios, nine languages, known plans/keys/speak values, the BC-1170 rows
           R-G1..R-G3, every lead/tail key one of the approved strings, invented book names only.
R1, R2, R6, R7, R8 need the engine and are the tests of build step 3 (HudhudReplyInvarianceTest etc.); here the scenario file is only
checked to carry the expectations they will read (same=y on every played row, plan=PLAIN on DRAFT/REFUSE/reverent/NO_DATA rows).
"""
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "app/src/main/res"
LOCALES = {"en": "values", "ur": "values-ur", "ur-Latn": "values-b+ur+Latn", "hi": "values-hi", "sd": "values-sd",
           "bn": "values-bn", "ar": "values-ar", "fa": "values-fa", "in": "values-in"}
KEYS = ["ji", "ji_named", "light", "sorry", "same", "other_way", "guide", "detail_open"]
APPROVED = {"hudhud_reply_" + k for k in KEYS}
TAIL_LEAD_OK = APPROVED | {"hudhud_chat_thanks"}
SIGNALS = ["HURRY", "CASUAL", "ANNOYED", "JOKE", "THANKS", "CONFUSED", "DETAIL", "CAN", "OPINION"]
PLANS = {"PLAIN", "BRIEF", "WARM", "LIGHT", "CALM", "SAME_AGAIN", "GUIDE", "DETAIL", "-"}
SPEAK = {"FULL", "FIRST", "FIGURE", "LEAD_ONLY"}
BOOK = {"Danish", "Tahir", "Kamran", "Faisal", "Saleem Raza", "Saleem Butt", "Urea", "DAP"}
BOOK_WORDS = ["Danish", "Tahir", "Kamran", "Faisal", "Saleem", "Urea", "DAP", "دانش", "طاہر", "کامران", "فیصل", "सलीम", "दानिश"]
FLATTERY = ["zabardast sawal", "great question", "aap bohat", "aap boht", "बहुत अच्छा सवाल", "good question", "excellent question",
            "عمدہ سوال", "بہت اچھا سوال", "سؤال رائع", "سوال عالی", "pertanyaan bagus", "ভালো প্রশ্ন", "اهم سوال", "wah", "kamaal"]
# Casual / disrespectful second-person forms that no reply string may use (R5). Whole tokens only.
TUM = {
    "en": [], "ur-Latn": ["tum", "tu", "tera", "teri", "tere", "tumhara", "tumhari", "tumhare", "tujhe", "tumhein", "oye"],
    "ur": ["تم", "تیرا", "تیری", "تمہارا", "تمہاری", "تمہیں", "تجھے", "اوئے"],
    "hi": ["तुम", "तू", "तेरा", "तेरी", "तुम्हारा", "तुम्हारी", "तुझे", "तुम्हें", "ओए"],
    "sd": ["تون", "تنهنجو", "توکي", "اڙي"],
    "bn": ["তুমি", "তুই", "তোমার", "তোর", "তোমাকে", "তোকে"],
    "ar": [],  # the casual 2nd person is the issue only in dialect; neutral formal Arabic has no tum form
    "fa": ["تو", "تورا", "ترا", "تو را", "تو رو", "توی"],
    "in": ["kamu", "lu", "loe", "elo", "gue", "gw", "lo"],
}
errs = []
warns = []
KNOWN_OLD_SLIPS = set()  # (locale, key) pairs of an R5 finding on a string older than the reply plan: reported as a warning, never an error. Empty since BC-1207 was fixed (15 Dec 2026).
def bad(msg): errs.append(msg)
def toks(s): return re.findall(r"[^\W\d_]+(?:[’'][^\W\d_]+)?", s, re.UNICODE)

def load_strings(loc):
    out = {}
    for el in ET.parse(RES / LOCALES[loc] / "strings.xml").getroot().iter("string"):
        out[el.get("name")] = "".join(el.itertext())
    return out

# ---- signals
sig = ROOT / "shared/hudhud/reply/signals.tsv"
KT = ROOT / "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/HudhudReplyWords.kt"
seen = set(); cnt = {}; table = {}
for n, line in enumerate(sig.read_text(encoding="utf-8").splitlines(), 1):
    if not line.strip() or line.startswith("#"): continue
    c = line.split("\t")
    if len(c) != 3: bad(f"signals.tsv:{n}: want lang, signal, word (3 columns)"); continue
    lang, s, w = c
    if lang not in LOCALES: bad(f"signals.tsv:{n}: unknown language {lang}")
    if s not in SIGNALS: bad(f"signals.tsv:{n}: unknown signal {s}")
    bare = w[1:] if w[:1] in ("=", "^") else w
    if not bare.strip() or w != w.strip() or bare != bare.strip() or bare[:1] in ("=", "^"): bad(f"signals.tsv:{n}: empty or padded word, or two markers")
    if bare != bare.lower(): bad(f"signals.tsv:{n}: '{w}' is not lower case")
    if any(ch in bare for ch in '"\\$'): bad(f"signals.tsv:{n}: '{w}' holds a quote, a backslash or a dollar")
    if (lang, s, bare) in seen: bad(f"signals.tsv:{n}: duplicate {lang} {s} {bare}")
    seen.add((lang, s, bare)); cnt[(lang, s)] = cnt.get((lang, s), 0) + 1
    table.setdefault((lang, s), []).append(w)


def kt_string(x):
    return '"' + x.replace("\\", "\\\\").replace('"', '\\"').replace("$", "\\$") + '"'


def render():
    out = ["// GENERATED by scripts/check_reply_plan.py --write from shared/hudhud/reply/signals.tsv. Do not edit: change the TSV and",
           "// run the script; Strings CI fails when this table and the TSV differ.",
           "package com.innovation313.roshankhata.data", "",
           "/**",
           " * The reply plan's mood words ([HudhudReply.signals]), by language and signal, as signals.tsv holds them: a word with '=' in",
           " * front counts only in a sentence of its own language, one with '^' only as the sentence's first word. Words the owner may",
           " * SAY; none is ever copied into a reply.",
           " */",
           "internal object HudhudReplyWords {",
           "    /** \"language SIGNAL\" to its words, in the TSV's order. */",
           "    val TABLE: List<Pair<String, List<String>>> = listOf("]
    keys = list(table.keys())
    for i, (lang, s) in enumerate(keys):
        words = ", ".join(kt_string(w) for w in table[(lang, s)])
        out.append(f"        {kt_string(lang + ' ' + s)} to listOf({words})" + ("," if i < len(keys) - 1 else ""))
    out += ["    )", "}", ""]
    return "\n".join(out)


if "--write" in sys.argv[1:]:
    KT.write_text(render(), encoding="utf-8")
if not KT.is_file() or KT.read_text(encoding="utf-8") != render():
    bad(f"{KT.relative_to(ROOT)} is not what --write makes of signals.tsv (run: python3 scripts/check_reply_plan.py --write)")
for l in LOCALES:
    for s in SIGNALS:
        if cnt.get((l, s), 0) < 3: bad(f"signals.tsv: {l} {s} has {cnt.get((l, s), 0)} words (want at least 3)")

# ---- strings
allstr = {l: load_strings(l) for l in LOCALES}
for l, d in allstr.items():
    keys = {k for k in d if k.startswith("hudhud_reply_")}
    if keys != APPROVED: bad(f"{l}: hudhud_reply_* keys differ from the approved list: extra {sorted(keys - APPROVED)} missing {sorted(APPROVED - keys)}")
    for k in sorted(keys & APPROVED):
        v = d[k]
        w0 = v.replace("%1$s", "")
        if re.search(r"\d", w0): bad(f"{l} {k}: holds a digit")
        if re.search(r"[$€£¥₹]|Rs\b|PKR|روپ|रु", w0): bad(f"{l} {k}: holds a currency sign or word")
        rest = v.replace("%1$s", "")
        if "%" in rest: bad(f"{l} {k}: holds a % other than %1$s")
        if "%1$s" in v and k != "hudhud_reply_ji_named": bad(f"{l} {k}: %1$s only belongs in ji_named")
        if k == "hudhud_reply_ji_named" and v.count("%1$s") != 1: bad(f"{l} {k}: must hold %1$s once")
        for b in BOOK_WORDS:
            if b in v: bad(f"{l} {k}: holds a book name {b}")
        low = v.lower()
        for f in FLATTERY:
            if (f.lower() in low) if " " in f else (f.lower() in toks(low)): bad(f"{l} {k}: flattery stem '{f}'")
        if len(v) > 140: bad(f"{l} {k}: longer than 140 characters (a lead/tail is one short line)")
        if not v.strip(): bad(f"{l} {k}: empty")

# ---- R5 over every hudhud_* string
for l, d in allstr.items():
    bannd = set(TUM[l])
    for k, v in d.items():
        if not k.startswith("hudhud_") or k.startswith(("hudhud_story_", "hudhud_faith_")): continue  # quoted scripture keeps its own "tum"
        for t in toks(v):
            if t in bannd or t.lower() in bannd:
                (warns if (l, k) in KNOWN_OLD_SLIPS else errs).append(f"R5 {l} {k}: casual second-person form '{t}'")

# ---- scenarios
sc = ROOT / "scripts/experiments/reply/scenarios.tsv"
ids = []; langs = {}; byid = {}
for n, line in enumerate(sc.read_text(encoding="utf-8").splitlines(), 1):
    if not line.strip() or line.startswith("#") or line.startswith("@"):
        if line.startswith("@people"):
            names = {x.strip() for x in line[8:].split(",")}
            if not names <= BOOK: bad(f"scenarios:{n}: book names not invented-and-approved: {names - BOOK}")
        continue
    c = line.split("\t")
    if len(c) < 4: bad(f"scenarios:{n}: want scenario, ctx, said, expect[, why]"); continue
    sid, ctx, said, exp = c[0], c[1], c[2], c[3]
    if sid not in byid: ids.append(sid); byid[sid] = []
    byid[sid].append((n, ctx, said, exp))
    m = re.search(r"lang=(\w+)", ctx)
    langs.setdefault(sid, m.group(1) if m else "ur-Latn")
    toksx = exp.split()
    played = any(t.startswith("plan=") for t in toksx)
    for t in toksx:
        if t.startswith("plan=") and t[5:] not in PLANS: bad(f"scenarios:{n}: unknown plan {t}")
        if t.startswith("speak=") and t[6:] not in SPEAK: bad(f"scenarios:{n}: unknown speak {t}")
        if t.startswith(("lead=", "tail=")) and t.split("=", 1)[1] not in TAIL_LEAD_OK | {"-"}: bad(f"scenarios:{n}: unknown string key in {t}")
        if t.startswith("chip=") and t[5:] not in APPROVED: bad(f"scenarios:{n}: unknown chip key {t}")
    if played and not any(t.startswith("engine=") for t in toksx) and "plan=-" not in toksx and "same=y" not in toksx:
        bad(f"scenarios:{n}: a played row must carry same=y (R1)")
    if re.search(r"entry=\d|reverent|nodata|who=cashier", ctx + " " + exp) and "plan=" in exp and "plan=PLAIN" not in exp and "plan=-" not in exp:
        bad(f"scenarios:{n}: DRAFT/REFUSE/reverent/NO_DATA rows must be plan=PLAIN (R2)")
    if re.search(r"\blead=(?!-)|\btail=(?!-)", exp) and re.search(r"entry=\S", exp) and "GAVE" in exp:
        bad(f"scenarios:{n}: a DRAFT row must carry no lead/tail (R2)")
    lead_has = re.search(r"lead=(\S+)", exp)
    if "plan=LIGHT" in exp and ("reverent" in ctx or "nodata" in ctx): bad(f"scenarios:{n}: LIGHT on reverent/NO_DATA (R7)")
if len(ids) != 51: bad(f"scenarios: {len(ids)} scenarios, want 51")
for need in ["R-G1", "R-G2", "R-G3"]:
    if need not in byid: bad(f"scenarios: BC-1170 row {need} missing")
for l in LOCALES:
    if l not in langs.values(): bad(f"scenarios: no scenario in {l}")
# the first turns of the design's 51 ids
for p in ["R-P1", "R-B1", "R-W1", "R-T1", "R-S1", "R-C1", "R-L1", "R-D1"]:
    if p not in byid: bad(f"scenarios: {p} missing")

for w in warns: print("warning (existing string, not fixed here):", w)
if errs:
    print("\n".join(errs[:60])); print(f"check_reply_plan: {len(errs)} problem(s)"); sys.exit(1)
print(f"check_reply_plan OK: signals {sum(cnt.values())} words, 9 locales x {len(KEYS)} strings, {len(ids)} scenarios in {len(set(langs.values()))} languages")
