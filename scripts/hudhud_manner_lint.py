#!/usr/bin/env python3
"""Hudhud reply-manner linter (docs/hudhud-communication-skills-19dec2026.md, skills S1..S17, section 5).

Reads, without running any engine code:
  * the golden replies  app/src/test/resources/hudhud-golden/{owner,cashier,named}/*.txt  (English card text: one block per
    ask, "=== Ask(...)" then "key: value" lines; line:/label:/figure: are the words, option: are the tap chips, row: ... ask=
    are tap choices, open: is a screen offered, tookAs: marks a guessed reading);
  * the reply strings  app/src/main/res/values-b+ur+Latn/strings.xml (Roman Urdu) and values/strings.xml (English), keys
    beginning hudhud_ (the 346 knowledge-card keys hudhud_kn_* are definitions of terms, so S11 and S3 do not apply to them);
  * HudhudReply.kt, as TEXT, only to learn which asks the Track A restate table covers (S1.1).

    python3 -I scripts/hudhud_manner_lint.py                      run; strict unless scripts/hudhud_manner_baseline.tsv exists
    python3 -I scripts/hudhud_manner_lint.py --ratchet            run against the baseline (CI): fails only when a rule gets WORSE
    python3 -I scripts/hudhud_manner_lint.py --baseline           write today's failing count per rule to the baseline file
    python3 -I scripts/hudhud_manner_lint.py --strict             ignore the baseline: any HARD failure or a SOFT rule under 95%
    python3 -I scripts/hudhud_manner_lint.py --rules              print the rule table
    python3 -I scripts/hudhud_manner_lint.py --report FILE        write the gap report (counts, worst files, 3 examples + fix per rule)

Exit: 0 fine, 1 a rule failed (or got worse than the baseline), 2 an input is missing or unreadable.

BUDGETS (S3), chosen from today's distribution of 1,132 golden blocks and 650 non-knowledge Roman Urdu strings (the 95th
percentile of the plain answers, rounded up; explanation kinds get their own row because "how do I" answers are steps):

  | Budget                          | Plain answer | Explanation kind (Help, Knowledge, About, Abilities, Why, Shop, Paper) |
  |---------------------------------|--------------|-----------------------------------------------------------------------|
  | text lines (headline + support) | 3            | 8                                                                     |
  | all line characters together    | 240          | 700                                                                   |
  | longest single line             | 200          | 330                                                                   |
  | one Roman Urdu string           | 260 chars    | 260 chars                                                             |
  | tap chips (options + choice rows) | 3          | 3                                                                     |
  | greeting / thanks / chat        | 1 line, 120 characters                                                         |

SOFT rules must pass >= 95% of the replies they are checked on (SOFT_TARGET); HARD rules must pass 100%.
"""
import argparse
import html
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
GOLDEN_DIR = "app/src/test/resources/hudhud-golden"
UR_STRINGS = "app/src/main/res/values-b+ur+Latn/strings.xml"
EN_STRINGS = "app/src/main/res/values/strings.xml"
REPLY_KT = "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/HudhudReply.kt"
BASELINE = "scripts/hudhud_manner_baseline.tsv"
SOFT_TARGET = 0.95

LINES_PLAIN, LINES_EXPLAIN = 3, 8
CHARS_PLAIN, CHARS_EXPLAIN = 240, 700
LINE_PLAIN, LINE_EXPLAIN = 200, 330
STRING_CHARS = 260
MAX_CHIPS = 3
SOCIAL_LINES, SOCIAL_CHARS = 1, 120

EXPLAIN_KINDS = {"Help", "Knowledge", "About", "Abilities", "Why", "Shop", "Paper", "Automations"}
SOCIAL_KINDS = {"Hello", "Salaam", "Chat", "Thanks"}
# Replies that really change a setting of the app itself (text size, theme, voice, the name he is called by): S17 is about the
# ledger, which Hudhud never writes (check_hudhud_readonly.py), so these kinds may say "done".
SETTING_KINDS = {"Look", "LookDone", "Voice", "CallMe", "Act"}
SETTING_KEYS = re.compile(r"^hudhud_(look|voice|owner_named|call|mic|style|pron)")
# Texts that are quoted, not composed: the hoopoe story and the verses (they speak in the second person and run long).
QUOTED_KEYS = re.compile(r"^hudhud_(story|faith|verse)_")
QUOTE_SPAN = re.compile("\u201c[^\u201d]*\u201d")
# Asks whose answer is a draft form or a clock, not a reading of a name/figure/period (they echo their own values).
S1_EXEMPT = {"Entry", "Entries", "Clock", "Qarz"}

# ---------------------------------------------------------------------------------------------------------------- word lists
APOLOGY = re.compile(r"\b(sorry|apologi[sz]e|apologies|my mistake|forgive me|pardon|maaf|maazrat|maafi|afsos|shama|khed)\b", re.I)
BLAME = re.compile(
    r"\b(you (wrote|typed|entered|made a mistake|said it wrong|did it wrong|got it wrong)|your (mistake|fault|error)|wrong input|"
    r"invalid (input|entry|name)|aap ne (galat|ghalat)|(galat|ghalat) (likha|poocha|bataya|daala)|aap ki (galti|ghalti)|tum ne|"
    r"aap ne (nahi|nahin) (likha|bataya) theek)\b", re.I)
JARGON = re.compile(
    r"\b(ledger|outstanding|receivable|payable|query|queries|invalid|error|exception|null|undefined|database|parameter|input|"
    r"timeout|crash|token|cache|debug|backend|server|sql|failed|failure)\b", re.I)
LECTURE = re.compile(
    r"\b(please note|note that|be careful|make sure|you should|you must|are you sure|it is important|it's important|remember to|"
    r"always remember|i recommend you|i would advise|keep in mind|don't forget|do not forget|warning|disclaimer|as an ai|"
    r"yaad rakhein|khayal rakhein|khayal rahe|dhyan rahe|dhyan rakhein|aap ko chahiye|zaroori hai ke|kya aap yaqeen se|"
    r"kya aap waqai|ehtiyat|hoshiyar|you ought to)\b", re.I)
PITCH_OPEN = re.compile(
    r"^\s*(welcome|hello\b|hi\b|i am hudhud|i'm hudhud|i can help|ask me anything|note\b|please note|warning|caution|careful|"
    r"be careful|remember|did you know|by the way|last time|earlier|previously|as i said|as before|in the past|"
    r"khush aamdeed|main hudhud hoon|aap kuch bhi|yaad rakhein|khayal rakhein|dhyan rahe|pichli baar|pichhli baar|pehle bhi|"
    r"khabardar|ehtiyat)", re.I)
VAGUE_WELCOME = re.compile(r"(ask me anything|kuch bhi poochein|kuch bhi pooch|koi bhi sawal|anything you like|jo marzi poochein)", re.I)
OPEN_PLEA = re.compile(r"\b(kya aap bata sakte hain|can you tell me|could you tell me|please tell me more|aur batayein)\b", re.I)
HEDGE = re.compile(r"\b(maybe|perhaps|probably|roughly|approximately|approx|i think|might be|shayad|lagbhag|taqreeban|andaza|andaaza)\b", re.I)
FORECAST = re.compile(
    r"\b(forecast|projected|projection|expected|estimate[sd]?|will (last|run out|come|pay|likely)|likely to|by the end of the (week|month)|"
    r"chalega|chalegi|lagbhag|taqreeban|aayinda|agle (hafte|mahine|din)|kaun dega|kab dega)\b", re.I)
ESTIMATE_WORD = re.compile(r"\b(andaza|andaaza|estimate[sd]?|approximately|roughly|about|around)\b", re.I)
GUESS_WORD = re.compile(r"\b(shayad|samjha|taken as|looks like|i think)\b", re.I)
INFORMAL = re.compile(r"\b(tum|tu|tera|tumhara|tumhein|tujhe|tujh|teri|tumhari|tumhare)\b", re.I)
EMOJI = re.compile("[\U0001F300-\U0001FAFF\u2600-\u27BF\u2B50\u2B55\uFE0F\U0001F1E6-\U0001F1FF]")
UNSAYABLE = re.compile("[\u2192\u2190\u2191\u2193\u2022\u00F7\u00D7\u2248\u2265\u2264\u25B8\u25B2\u25BC\u2605\u2606]")
ARABIC_SCRIPT = re.compile("[\u0600-\u06FF\u0750-\u077F]")
CLAIM = re.compile(
    r"\b(i|i've|i have)\s+(saved|sent|added|recorded|deleted|removed|updated|created|reminded|posted|logged|marked|booked)\b|"
    r"\b(has|have) been (saved|sent|added|recorded|deleted|removed|updated|created)\b|"
    r"\b(reminder|message|statement|entry) (sent|set|saved|added)\b|\bdone[.!]|"
    r"\b(bhej diya|bhej di|kar diya|kar di|save kar diya|save kar di|yaad dila diya|yaad dila di|likh diya|likh di|add kar diya|"
    r"add kar di|jama kar diya|jama kar di|darj kar diya|darj kar di|mita diya|mita di|set kar diya|set kar di)\b", re.I)
NEGATION = re.compile(r"\b(nahi|nahin|not|never|nothing|no one|na)\b", re.I)
REFUSAL_OPEN = re.compile(r"^\s*(i'm sorry|i am sorry|sorry|i can only|i can't|i cannot|maaf kijiye|maazrat)", re.I)
PROMISES_CHIPS = re.compile(r"\b(are below|neeche (hain|di gayi|dekh))\b", re.I)
ALTERNATIVE_WORD = re.compile(r"(neeche|chunein|chun lein|poochein|kahein|khol|tap|below|ask|try|calculator|one tap)", re.I)
NAME_PLACEHOLDER = re.compile(r"%\d\$s")


# --------------------------------------------------------------------------------------------------------------------- model
class Reply:
    """One reply as the person would read it. texts: (line number, text) of the words a user reads (not speech/speechHidden,
    which only repeat them). chips: tap choices that answer back (options + choice rows). open: a screen is offered."""

    def __init__(self, src, file, line, kind, lang, texts=(), chips=0, open_=False, figure=None, money=False, took=False,
                 names=(), key=None, head="", refusal=None, choice=False, role="", speech=(), first=()):
        self.src, self.file, self.line, self.kind, self.lang = src, file, line, kind, lang
        self.texts, self.chips, self.open, self.figure, self.money = list(texts), chips, open_, figure, money
        self.took, self.names, self.key, self.head, self.choice, self.role = took, list(names), key, head, choice, role
        self.refusal = refusal
        self.first = list(first)  # what the card shows before "Details" (empty: all of texts)
        self.speech = list(speech)  # the words the voice says (golden speech: lines), where they differ from what is shown

    @property
    def body(self):
        return " ".join(t for _, t in self.texts)

    def where(self, n=None):
        return "%s:%d" % (self.file, n or self.line)


def kind_of(head):
    m = re.match(r"(\w+)", head)
    k = m.group(1) if m else "?"
    if k == "Now":  # the wrapper around a reading: its inner ask decides the kind
        m2 = re.search(r"ask=(\w+)", head)
        return m2.group(1) if m2 else k
    return k


def parse_golden(root):
    out, base = [], pathlib.Path(root) / GOLDEN_DIR
    if not base.is_dir():
        return None
    for f in sorted(base.glob("*/*.txt")):
        role = f.parent.name
        rel = f.relative_to(root).as_posix()
        cur = None
        for i, raw in enumerate(f.read_text(encoding="utf-8").split("\n"), 1):
            if raw.startswith("=== "):
                cur = {"head": raw[4:], "ln": i, "kv": []}
                out.append((rel, role, cur))
            elif cur is not None and ": " in raw:
                k, v = raw.split(": ", 1)
                cur["kv"].append((k, v, i))
    return [golden_reply(rel, role, b) for rel, role, b in out]


def golden_reply(rel, role, b):
    kv = b["kv"]
    get = lambda k: [(v, n) for kk, v, n in kv if kk == k]
    kind0 = kind_of(b["head"])
    # a Help card's label is the question the user would ask ("I deleted a customer by mistake."), not Hudhud's words
    texts = [(n, v) for kk, v, n in kv if kk == "line" or (kk == "label" and kind0 != "Help")]
    # "shown:" is written by the golden test from HudhudShort, the app's own rule: the budgets (S3) are of what is shown first.
    first = [(n, v) for kk, v, n in kv if kk == "shown" or (kk == "label" and kind0 != "Help")] if get("shown") else texts
    rows = get("row")
    choice_rows = [r for r, _ in rows if "ask=" in r]
    names = [r.split(" | ")[1] for r, _ in rows if r.startswith("party=") and len(r.split(" | ")) > 1]
    said = re.search(r"said=([^,)]+)", b["head"])
    if said:
        names.append(said.group(1).strip())
    figure = get("figure")[0][0] if get("figure") else None
    kind = kind_of(b["head"])
    refusal = None
    if kind == "Unknown" or (kind == "OffTopic" and "why=SUM" not in b["head"]) or (kind == "DidYouMean" and "options=[]" in b["head"]):
        refusal = True
    # An apology to a man who scolded him refuses nothing, and a page to tap under it would be out of place (23 Dec 2026).
    elif texts and REFUSAL_OPEN.match(texts[0][1]) and not figure and "talk=SCOLD" not in b["head"]:
        refusal = True
    r = Reply("golden", rel, b["ln"], kind, "en", texts, chips=len(get("option")) + len(choice_rows),
              open_=bool(get("open") or get("openParty")), figure=figure, money=bool(get("money")), took=bool(get("tookAs")),
              names=names, head=b["head"], first=first, refusal=refusal, speech=[(n, v) for v, n in get("speech")], choice=len(choice_rows) >= 2 and not figure, role=role)
    return r


def unescape(s):
    s = html.unescape(s)
    return s.replace("\\'", "'").replace('\\"', '"').replace("\\n", " ").replace("\\@", "@").replace("\\?", "?")


def parse_strings(root, rel, lang):
    p = pathlib.Path(root) / rel
    if not p.is_file():
        return None
    text = p.read_text(encoding="utf-8")
    out = []
    for m in re.finditer(r'<string name="(hudhud_[a-z0-9_]+)"[^>]*>(.*?)</string>', text, re.S):
        key, val = m.group(1), unescape(re.sub(r"<[^>]+>", "", m.group(2))).strip()
        line = text.count("\n", 0, m.start()) + 1
        out.append(Reply("string", rel, line, "kn" if key.startswith("hudhud_kn_") else "string", lang, [(line, val)], key=key,
                         refusal=True if re.search(r"hudhud_(off_topic|unknown|unsure|cannot|no_answer)", key) else None))
    return out


def restate_coverage(root):
    """The ask classes the Track A restate table covers: the `is Hudhud.Ask.X` branches of understood() and TOPICS."""
    p = pathlib.Path(root) / REPLY_KT
    if not p.is_file():
        return None
    t = p.read_text(encoding="utf-8")
    a = t.find("fun understood(")
    b = t.find("val TOPICS", a)
    c = t.find(")\n", t.find("listOf(", b))
    cover = set(re.findall(r"is Hudhud\.Ask\.(\w+)", t[a:b])) | set(re.findall(r"Hudhud\.Ask\.(\w+)::class", t[b:c + 1]))
    cover.discard("Now")
    return cover


# -------------------------------------------------------------------------------------------------------------------- rules
def _golden(r):
    return r.src == "golden"


def _answerish(r):
    return _golden(r) and r.kind not in EXPLAIN_KINDS | SOCIAL_KINDS | SETTING_KINDS


def _ur_string(r):
    return r.src == "string" and r.lang == "ur-Latn" and r.kind != "kn"


def _any_text(r):
    return bool(r.texts)


def c_s1_1(r, ctx):
    cover = ctx.get("restate")
    if cover is None or not _golden(r) or r.took or r.choice or r.kind in EXPLAIN_KINDS | SOCIAL_KINDS | SETTING_KINDS:
        return "skip"
    reads = bool(r.figure or r.money or r.names)
    if not reads or r.refusal or r.kind in S1_EXEMPT | {"Unknown", "OffTopic", "DidYouMean", "Guessed", "NeedName", "NeedGoods", "Counter"}:
        return "skip"
    if r.kind in cover:
        return None
    return [(r.line, "answer reads a name/figure/period but its ask '%s' has no restate template (HudhudReply.understood)" % r.kind)]


def c_s1_2(r, ctx):
    if not (r.src == "string" and r.lang == "ur-Latn" and r.key and r.key.startswith("hudhud_restate_")):
        return "skip"
    v = r.body
    bad = []
    if not re.match(r"^Aap\b", v):
        bad.append("a restate line must open with 'Aap' (what was understood, in the user's own words)")
    if not NAME_PLACEHOLDER.search(v):
        bad.append("a restate line must carry the resolved name/topic placeholder")
    return [(r.line, m) for m in bad] or None


def c_s2_1(r, ctx):
    if not (_answerish(r) and r.texts):
        return "skip"
    first = r.texts[0][1] if r.texts[0][1] else ""
    if PITCH_OPEN.match(first):
        return [(r.texts[0][0], "the answer opens with a pitch, warning or history: '%s'" % first[:70])]
    return None


def _budget(r):
    exp = r.kind in EXPLAIN_KINDS
    return (LINES_EXPLAIN, CHARS_EXPLAIN, LINE_EXPLAIN) if exp else (LINES_PLAIN, CHARS_PLAIN, LINE_PLAIN)


def c_s3_1(r, ctx):
    if not _golden(r) or r.kind in SOCIAL_KINDS or not r.texts:
        return "skip"
    lines = [(n, t) for n, t in (r.first or r.texts)]
    # a label is the card's headline; the budget counts the label plus the lines it carries
    nl, nc, nline = _budget(r)
    # One line over is left in place: a "Details" button that hides a single line costs what the line costs.
    if len(lines) > nl + 1:
        return [(lines[nl][0], "%d text lines, budget %d (plain answer: headline + 2 support lines; the rest behind one 'Tafseel' chip)" % (len(lines), nl))]
    return None


def c_s3_2(r, ctx):
    if not _golden(r) or r.kind in SOCIAL_KINDS or not r.texts:
        return "skip"
    nl, nc, nline = _budget(r)
    total = sum(len(t) for _, t in (r.first or r.texts))
    longest = max((r.first or r.texts), key=lambda x: len(x[1]))
    if total > nc:
        return [(r.line, "%d characters in all, budget %d" % (total, nc))]
    if len(longest[1]) > nline:
        return [(longest[0], "one line of %d characters, budget %d" % (len(longest[1]), nline))]
    return None


def c_s3_3(r, ctx):
    if not _ur_string(r):
        return "skip"
    if r.key and QUOTED_KEYS.match(r.key):
        return "skip"
    n = len(r.body)
    return [(r.line, "%s is %d characters, budget %d" % (r.key, n, STRING_CHARS))] if n > STRING_CHARS else None


def c_s3_4(r, ctx):
    if not (_golden(r) and r.kind in SOCIAL_KINDS and r.texts):
        return "skip"
    if len(r.texts) > SOCIAL_LINES or sum(len(t) for _, t in r.texts) > SOCIAL_CHARS:
        return [(r.line, "a greeting/thanks/chat answer is one short line: %d lines, %d characters" % (
            len(r.texts), sum(len(t) for _, t in r.texts)))]
    return None


def c_s4_1(r, ctx):
    if not _golden(r) or r.chips == 0:
        return "skip"
    return [(r.line, "%d tap chips, at most %d" % (r.chips, MAX_CHIPS))] if r.chips > MAX_CHIPS else None


def c_s4_2(r, ctx):
    if not (r.src == "string" and r.key and not r.key.startswith("hudhud_chip_") and r.kind != "kn"):
        return "skip"
    return [(r.line, "an open plea where chips can do it: '%s'" % OPEN_PLEA.search(r.body).group(0))] if OPEN_PLEA.search(r.body) else None


def c_s15_1(r, ctx):
    if not (_golden(r) and r.took):
        return "skip"
    return None if r.chips >= 1 else [(r.line, "a guessed reading (tookAs) shows no correction/alternate chip")]


def c_s5_1(r, ctx):
    if _golden(r) and re.search(r"facet=COVER", r.head):
        if not r.figure:
            return "skip"
        # "how long will it last": a forecast whose headline must say 'andaza'
        headline = " ".join([r.texts[0][1] if r.texts else "", r.figure or ""])
        if ESTIMATE_WORD.search(headline) or (r.texts and ESTIMATE_WORD.search(r.texts[0][1])):
            return None
        return [(r.line, "a forecast (how long the stock will last) is stated flat in its headline '%s': needs 'andaza'" % (r.figure or "").strip())]
    if not (_ur_string(r)) or not r.texts:
        return "skip"
    b = r.body
    if not FORECAST.search(b) or re.search(r"\b(estimate|andaza)", r.kind, re.I):
        return "skip"
    if r.kind in EXPLAIN_KINDS or r.key and re.search(r"(_chip_|_l_|_alias)", r.key):
        return "skip"
    return None if ESTIMATE_WORD.search(b) else [(r.line, "forecast/estimate wording without 'andaza' (or 'estimate' in English): '%s'" % FORECAST.search(b).group(0))]


def c_s5_2(r, ctx):
    if not (_golden(r) and r.figure and r.money and r.texts) or r.took or r.kind in EXPLAIN_KINDS | SOCIAL_KINDS:
        return "skip"
    if FORECAST.search(r.body):
        return "skip"
    m = HEDGE.search(r.body + " " + (r.figure or ""))
    return [(r.line, "a verified figure carries a hedge word: '%s'" % m.group(0))] if m else None


def c_s6_1(r, ctx):
    if not (_golden(r) and r.refusal):
        return "skip"
    if r.chips >= 1 or r.open:
        return None
    if PROMISES_CHIPS.search(r.body):  # "The nearest questions I can answer are below": the sheet adds them; the lint cannot see them
        return None
    return [(r.line, "a refusal / out-of-scope reply offers no alternative chip or screen")]


def c_s6_2(r, ctx):
    if not (r.src == "string" and r.refusal):
        return "skip"
    return None if ALTERNATIVE_WORD.search(r.body) else [(r.line, "%s refuses without pointing to an alternative" % r.key)]


def c_s6_3(r, ctx):
    if not (r.src == "string" and r.kind != "kn"):
        return "skip"
    m = VAGUE_WELCOME.search(r.body)
    return [(r.line, "vague welcome instead of concrete example questions: '%s'" % m.group(0))] if m else None


def c_s14_1(r, ctx):
    if not (_golden(r) and r.refusal):
        return "skip"
    if r.figure or r.money:
        return [(r.line, "a refusal / out-of-scope reply carries a figure (never fill a gap with a number, BC-1450)")]
    return None


def c_s14_2(r, ctx):
    if not (r.src == "string" and r.refusal):
        return "skip"
    return [(r.line, "%s (a refusal) carries a digit" % r.key)] if re.search(r"\d", r.body) else None


def c_s8_1(r, ctx):
    if not (r.texts and r.kind != "kn") or r.key and re.search(r"_chip_|_l_", r.key):
        return "skip"
    n = len(APOLOGY.findall(r.body))
    return [(r.line, "%d apology words in one reply (at most one)" % n)] if n > 1 else None


def c_s8_2(r, ctx):
    # the string table cannot say which turns follow which, so the table is checked for the pair that CAN meet:
    # the lead 'sorry' the plan puts after a miss, and the miss reply that already apologised
    if r.key != "hudhud_reply_sorry" or r.lang != "ur-Latn":
        return "skip"
    miss = ctx.get("miss_text", "")
    if APOLOGY.search(r.body) and APOLOGY.search(miss):
        return [(r.line, "lead '%s' (after a miss) apologises again; the miss reply %s already apologised: two apologies in a row" % (
            r.body, ctx.get("miss_key")))]
    return None


def c_s8_3(r, ctx):
    if not r.texts or r.kind == "kn":
        return "skip"
    m = BLAME.search(r.body)
    return [(r.line, "blames the user: '%s'" % m.group(0))] if m else None


def c_s11_1(r, ctx):
    if not _ur_string(r):
        return "skip"
    m = JARGON.search(r.body)
    return [(r.line, "jargon in a Roman Urdu reply: '%s' (use an everyday word)" % m.group(0))] if m else None


def c_s11_2(r, ctx):
    if not _ur_string(r) and not (r.src == "string" and r.lang == "ur-Latn"):
        return "skip"
    m = ARABIC_SCRIPT.search(r.body)
    return [(r.line, "Urdu/Arabic script inside a Roman Urdu reply: '%s'" % r.body[max(0, m.start() - 8):m.end() + 8])] if m else None


def c_s11_3(r, ctx):
    if not _golden(r) or not r.speech:
        return "skip"
    for n, t in r.speech:
        m = UNSAYABLE.search(t)
        if m:
            return [(n, "a symbol the voice cannot say in the speech line: '%s'" % m.group(0))]
    return None


def c_s11_4(r, ctx):
    if not _golden(r) or not (r.figure or r.money):
        return "skip"
    for n, t in r.texts + ([(r.line, r.figure)] if r.figure else []):
        for m in re.finditer(r"(?<![\d,.:/-])(\d{4,6})(?![\d,.:/-]|\s\d)", t):
            if re.fullmatch(r"(19|20)\d\d", m.group(1)) or m.group(1).startswith("0"):
                continue
            return [(n, "an amount of 4+ digits without grouping commas: '%s'" % m.group(1))]
    return None


def c_s12_1(r, ctx):
    if not r.texts or r.kind == "kn":
        return "skip"
    m = LECTURE.search(r.body)
    return [(r.line, "lecture / unrequested caveat: '%s'" % m.group(0))] if m else None


def c_s16_1(r, ctx):
    if not (_ur_string(r) or _golden(r)):
        return "skip"
    if r.key and QUOTED_KEYS.match(r.key):
        return "skip"
    m = INFORMAL.search(QUOTE_SPAN.sub(" ", r.body)) if r.lang != "en" else None
    return [(r.line, "informal address '%s' (Hudhud says 'aap')" % m.group(0))] if m else ("skip" if r.lang == "en" else None)


def c_s16_2(r, ctx):
    if not r.texts or r.kind == "kn":
        return "skip"
    m = EMOJI.search(r.body)
    return [(r.line, "emoji/pictograph in a reply: %r" % m.group(0))] if m else None


def c_s16_3(r, ctx):
    if not (_golden(r) and r.texts and r.names):
        return "skip"
    text = r.body
    worst = None
    for nm in set(n for n in r.names if len(n) >= 3 and n != "-"):
        c = len(re.findall(re.escape(nm), text))
        if c > 1 and (worst is None or c > worst[1]):
            worst = (nm, c)
    return [(r.line, "the name '%s' is used %d times in one reply (at most once)" % worst)] if worst else None


def c_s17_1(r, ctx):
    if not r.texts or r.kind in SETTING_KINDS or r.kind == "kn":
        return "skip"
    if r.key and SETTING_KEYS.match(r.key):
        return "skip"
    for n, t in r.texts:
        for sent in re.split(r"(?<=[.!?])\s+", t):
            m = CLAIM.search(sent)
            if m and not NEGATION.search(sent):
                return [(n, "claims a write was done ('%s'): Hudhud only reads, it opens the screen" % m.group(0))]
    return None


class Rule:
    def __init__(self, rid, kind, skill, source, desc, fix, check):
        self.id, self.kind, self.skill, self.source, self.desc, self.fix, self.check = rid, kind, skill, source, desc, fix, check


RULES = [
    Rule("S1.1", "soft", "S1 understood-line", "spec S1; Track A restate table (HudhudReply.kt)",
         "a golden answer that reads a name/figure/period has an ask class the restate table covers",
         "add the ask class to HudhudReply.understood() / TOPICS with its chip words so the restate line is said first", c_s1_1),
    Rule("S1.2", "soft", "S1 understood-line", "spec S1; strings hudhud_restate_*",
         "each Roman Urdu restate template opens with 'Aap' and carries the name/topic placeholder",
         "rewrite the template as 'Aap %1$s ke ... pooch rahe hain.'", c_s1_2),
    Rule("S2.1", "soft", "S2 answer first", "spec S2; R7 (NN/g)",
         "the first line of an answer is not a pitch, warning or history",
         "drop the opener; the figure / yes-no goes first", c_s2_1),
    Rule("S3.1", "soft", "S3 right size", "spec S3; budgets in the script header",
         "headline + at most 2 support lines (explanation kinds 8)",
         "move the lines past the budget behind the 'Tafseel' chip", c_s3_1),
    Rule("S3.2", "soft", "S3 right size", "spec S3; budgets in the script header",
         "characters in all (240 / 700) and in one line (200 / 330)",
         "shorten the sentence; put the rest behind 'Tafseel'", c_s3_2),
    Rule("S3.3", "soft", "S3 right size", "spec S3; 95th percentile of the Roman Urdu strings",
         "one Roman Urdu reply string is at most 260 characters",
         "split the string: answer line plus a 'Tafseel' string", c_s3_3),
    Rule("S3.4", "soft", "S3/S16 right size, warm short", "spec S3, S16",
         "greeting / thanks / chat is one line of at most 120 characters",
         "cut the reply to one warm line and one chip of what is useful now", c_s3_4),
    Rule("S4.1", "soft", "S4 ask only when ambiguous", "spec S4; R2, R4",
         "at most 3 tap chips (options + choice rows)",
         "offer the 3 most useful chips; the others behind the screen the answer opens", c_s4_1),
    Rule("S4.2", "soft", "S4 ask only when ambiguous", "spec S4; R4",
         "no open plea ('kya aap bata sakte hain?') where chips can do it",
         "replace the plea with 2-3 chips of likely meanings", c_s4_2),
    Rule("S15.1", "soft", "S15 cheap correction", "spec S15; R2 (MS G9), R6",
         "a guessed reading (tookAs) shows at least one correction / alternate chip",
         "add the 'Ye nahi?' chip and the other readings as chips under every guessed reading", c_s15_1),
    Rule("S5.1", "soft", "S5 calibrated words", "spec S5; R9",
         "forecast / estimate wording carries 'andaza' (English: 'estimate')",
         "add 'andaza' to the forecast sentence", c_s5_1),
    Rule("S5.2", "soft", "S5 calibrated words", "spec S5; R9",
         "a verified figure carries no hedge word (shayad, lagbhag, maybe, about...)",
         "remove the hedge from typed figures, keep it for estimates", c_s5_2),
    Rule("S6.1", "soft", "S6 say what I can do", "spec S6, S14; R5",
         "a refusal / out-of-scope golden offers at least one alternative chip or screen",
         "add the nearest answerable question as a chip", c_s6_1),
    Rule("S6.2", "soft", "S6 say what I can do", "spec S6, S14; R5",
         "a refusal string points to an alternative (neeche, chunein, poochein...)",
         "end the refusal with the pointer to the chips", c_s6_2),
    Rule("S6.3", "soft", "S6 say what I can do", "spec S6; R7",
         "no vague welcome ('kuch bhi poochein', 'ask me anything')",
         "show 3 concrete example questions fitted to the screen", c_s6_3),
    Rule("S14.1", "hard", "S14 honest about limits", "spec S14; BC-1450",
         "a refusal / out-of-scope golden never carries a figure",
         "remove the figure; say plainly what cannot be answered", c_s14_1),
    Rule("S14.2", "soft", "S14 honest about limits", "spec S14; BC-1450",
         "a refusal string carries no digit",
         "remove the number from the refusal string", c_s14_2),
    Rule("S8.1", "hard", "S8 no apology loops", "spec S8; R5 (Google Apologies)",
         "at most one apology word per reply",
         "keep one 'maaf kijiye' and go straight to the solution", c_s8_1),
    Rule("S8.2", "hard", "S8 no apology loops", "spec S8; R5; plan lead hudhud_reply_sorry",
         "no apology in two turns in a row (the 'sorry' lead after a miss vs the miss reply)",
         "after a miss the lead is 'Ji.', never a second apology", c_s8_2),
    Rule("S8.3", "hard", "S8/S7 never blame", "spec S7, S8; R4",
         "no blame words ('aap ne galat', 'galat likha', 'your mistake')",
         "say what Hudhud did not understand, not what the user did wrong", c_s8_3),
    Rule("S11.1", "soft", "S11 plain words", "spec S11, section 4",
         "no banned jargon in a Roman Urdu reply (ledger, outstanding, receivable, query, invalid, error...)",
         "use the everyday word (hisaab, baqaya, khata)", c_s11_1),
    Rule("S11.2", "soft", "S11 same script", "spec S11; R10",
         "a Roman Urdu reply holds no Urdu/Arabic-script letters",
         "write the word in Roman Urdu", c_s11_2),
    Rule("S11.3", "soft", "S11 read aloud", "spec S11",
         "no symbol the voice cannot say (arrows, bullets, multiply/divide signs) in a golden speech line",
         "write the word ('se', 'guna', 'bhaag') or drop the symbol", c_s11_3),
    Rule("S11.4", "soft", "S11 numbers", "spec S11",
         "amounts of 4+ digits are grouped with commas",
         "format through Format.money / grouped digits", c_s11_4),
    Rule("S12.1", "soft", "S12 respect", "spec S12; R11 negative list",
         "no lecture, unrequested warning or 'are you sure' (list in the script)",
         "delete the caveat unless it changes the answer (money direction, data safety)", c_s12_1),
    Rule("S16.1", "soft", "S16 warm, short, polite", "spec S16",
         "Roman Urdu uses 'aap', never tum / tu / tera",
         "rewrite in the 'aap' form", c_s16_1),
    Rule("S16.2", "soft", "S16 warm, short", "spec S16",
         "no emoji in a reply",
         "remove the pictograph", c_s16_2),
    Rule("S16.3", "soft", "S16 warm, short", "spec S16",
         "a person's name is used at most once in a reply",
         "say the name once (the restate line), then 'unka' / 'un ka'", c_s16_3),
    Rule("S17.1", "hard", "S17 read-only act", "spec S17; check_hudhud_readonly.py",
         "no reply claims a write was done (bhej diya, kar diya, save kar diya, yaad dila diya, I saved...)",
         "say Hudhud only reads and open the screen that does it, name filled in", c_s17_1),
]


# -------------------------------------------------------------------------------------------------------------------- engine
def collect(root):
    golden = parse_golden(root)
    ur = parse_strings(root, UR_STRINGS, "ur-Latn")
    en = parse_strings(root, EN_STRINGS, "en")
    missing = [n for n, v in (("golden replies", golden), ("Roman Urdu strings", ur), ("English strings", en)) if v is None]
    if missing:
        return None, "missing input: " + ", ".join(missing)
    if not golden:
        return None, "no golden block found under " + GOLDEN_DIR
    ctx = {"restate": restate_coverage(root)}
    miss = next((r for r in ur if r.key == "hudhud_unknown"), None)
    if miss:
        ctx["miss_text"], ctx["miss_key"] = miss.body, miss.key
    return (golden + ur + en, ctx), None


def run_rules(replies, ctx, rules=None):
    """-> {rule id: {'checked': n, 'failed': [(reply, line, message)], 'files': {file: n}}}"""
    res = {}
    for rule in rules or RULES:
        d = res[rule.id] = {"checked": 0, "failed": [], "files": {}}
        for r in replies:
            out = rule.check(r, ctx)
            if out == "skip":
                continue
            d["checked"] += 1
            if out:
                ln, msg = out[0]
                d["failed"].append((r, ln, msg))
                d["files"][r.file] = d["files"].get(r.file, 0) + 1
    return res


def pass_rate(d):
    return 1.0 if d["checked"] == 0 else (d["checked"] - len(d["failed"])) / d["checked"]


def read_baseline(root):
    p = pathlib.Path(root) / BASELINE
    if not p.is_file():
        return None
    base = {}
    for ln in p.read_text(encoding="utf-8").splitlines():
        if not ln.strip() or ln.startswith("#"):
            continue
        k, v = ln.split("\t")
        base[k] = int(v)
    return base


def write_baseline(root, res):
    p = pathlib.Path(root) / BASELINE
    lines = ["# Hudhud manner lint ratchet (scripts/hudhud_manner_lint.py --baseline): replies failing each rule today.",
             "# A ratchet only goes down: lower a number when a fix lands, never raise it to make a run pass.",
             "# rule\tfailing replies"]
    lines += ["%s\t%d" % (rid, len(d["failed"])) for rid, d in res.items()]
    p.write_text("\n".join(lines) + "\n", encoding="utf-8")


def verdict(res, base):
    """-> (list of problem strings, list of notices). base None: strict; else the ratchet."""
    kinds = {r.id: r.kind for r in RULES}
    bad, notes = [], []
    for rid, d in res.items():
        n = len(d["failed"])
        if base is None:
            if kinds[rid] == "hard" and n:
                bad.append("%s (hard) failed on %d replies" % (rid, n))
            elif kinds[rid] == "soft" and pass_rate(d) < SOFT_TARGET:
                bad.append("%s (soft) passes %.1f%%, target %d%%" % (rid, 100 * pass_rate(d), SOFT_TARGET * 100))
        else:
            allowed = base.get(rid, 0)
            if n > allowed:
                bad.append("%s got WORSE: %d failing replies, the baseline allows %d" % (rid, n, allowed))
            elif n < allowed:
                notes.append("%s improved: %d failing, baseline %d; lower it with --baseline (a ratchet only goes down)" % (rid, n, allowed))
    return bad, notes


def print_rules(out=print):
    out("%-6s %-5s %-30s %s" % ("rule", "kind", "skill", "what it checks  [source]"))
    for r in RULES:
        out("%-6s %-5s %-30s %s  [%s]" % (r.id, r.kind, r.skill[:30], r.desc, r.source))


def print_run(res, base, out=print):
    for rule in RULES:
        d = res[rule.id]
        n = len(d["failed"])
        extra = "" if base is None else "  baseline %d" % base.get(rule.id, 0)
        out("%-6s %-4s checked %5d passed %5d failed %4d (%5.1f%%)%s" % (
            rule.id, rule.kind, d["checked"], d["checked"] - n, n, 100 * pass_rate(d), extra))
        for r, ln, msg in d["failed"][:20]:
            out("    %s  %s" % (r.where(ln), msg))
        if n > 20:
            out("    ... and %d more" % (n - 20))


def clearest(d, k=3):
    """Three failing examples, from different files where possible, the shortest reply first (the clearest to read)."""
    seen, picked = set(), []
    for r, ln, msg in sorted(d["failed"], key=lambda x: (len(x[0].body), x[0].file, x[1])):
        if r.file in seen:
            continue
        seen.add(r.file)
        picked.append((r, ln, msg))
        if len(picked) == k:
            return picked
    for item in d["failed"]:
        if item not in picked and len(picked) < k:
            picked.append(item)
    return picked


def write_report(path, res, replies):
    nb = sum(1 for r in replies if r.src == "golden")
    ns = sum(1 for r in replies if r.src == "string")
    L = ["# Hudhud reply-manner gap report", "",
         "Made by `python3 -I scripts/hudhud_manner_lint.py --report docs/hudhud-manner-gap-19dec2026.md` from the spec",
         "`docs/hudhud-communication-skills-19dec2026.md` (S1..S17). It reads %d golden blocks (owner, cashier, named; English card text)" % nb,
         "and %d `hudhud_` strings (Roman Urdu and English). Rules marked HARD must pass 100%%; SOFT rules must pass %d%%." % (ns, SOFT_TARGET * 100),
         "Regenerate it after every fix; the baseline (`scripts/hudhud_manner_baseline.tsv`) is the ratchet.", "",
         "## 1. Counts per rule", "",
         "| rule | kind | skill | checked | passed | failed | pass % |", "|---|---|---|---:|---:|---:|---:|"]
    for rule in RULES:
        d = res[rule.id]
        n = len(d["failed"])
        L.append("| %s | %s | %s | %d | %d | %d | %.1f |" % (rule.id, rule.kind.upper(), rule.skill, d["checked"], d["checked"] - n, n, 100 * pass_rate(d)))
    total = {}
    for d in res.values():
        for f, n in d["files"].items():
            total[f] = total.get(f, 0) + n
    L += ["", "## 2. Worst files (replies failing any rule, counted per rule)", "", "| file | failures |", "|---|---:|"]
    for f, n in sorted(total.items(), key=lambda x: (-x[1], x[0]))[:12]:
        L.append("| `%s` | %d |" % (f, n))
    L += ["", "## 3. Per rule: three clearest failing examples and the proposed one-line fix", ""]
    for rule in RULES:
        d = res[rule.id]
        n = len(d["failed"])
        L += ["### %s (%s, %s): %d failing of %d" % (rule.id, rule.kind.upper(), rule.skill, n, d["checked"]), "",
              "Checks: %s." % rule.desc, "Proposed fix: %s." % rule.fix, ""]
        if not n:
            L += ["No failing reply today.", ""]
            continue
        for r, ln, msg in clearest(d):
            L.append("- `%s`: %s" % (r.where(ln), msg.replace("`", "'")))
        L.append("")
    p = pathlib.Path(path)
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text("\n".join(L) + "\n", encoding="utf-8")


def main(argv=None):
    ap = argparse.ArgumentParser(description="Hudhud reply-manner linter (spec S1..S17)")
    ap.add_argument("--root", default=str(ROOT))
    ap.add_argument("--rules", action="store_true", help="print the rule table")
    ap.add_argument("--report", metavar="FILE", help="write the gap report")
    ap.add_argument("--baseline", action="store_true", help="write today's failing count per rule to " + BASELINE)
    ap.add_argument("--ratchet", action="store_true", help="compare with the baseline (it must exist)")
    ap.add_argument("--strict", action="store_true", help="ignore the baseline")
    a = ap.parse_args(argv)
    if a.rules:
        print_rules()
        return 0
    got, err = collect(a.root)
    if err:
        print("hudhud manner lint: " + err)
        return 2
    replies, ctx = got
    res = run_rules(replies, ctx)
    if a.baseline:
        write_baseline(a.root, res)
        print("wrote %s: %s" % (BASELINE, ", ".join("%s=%d" % (k, len(d["failed"])) for k, d in res.items() if d["failed"])))
        return 0
    base = None if a.strict else read_baseline(a.root)
    if a.ratchet and base is None:
        print("hudhud manner lint: --ratchet needs %s (run --baseline once)" % BASELINE)
        return 2
    print_run(res, base)
    if a.report:
        write_report(pathlib.Path(a.root) / a.report if not pathlib.Path(a.report).is_absolute() else a.report, res, replies)
        print("report written: " + a.report)
    bad, notes = verdict(res, base)
    for n in notes:
        print("note: " + n)
    for b in bad:
        print("FAIL: " + b)
    print("hudhud manner lint (%s): %s" % ("ratchet" if base is not None else "strict", "FAILED" if bad else "ok"))
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main())
