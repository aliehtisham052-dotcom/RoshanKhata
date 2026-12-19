#!/usr/bin/env python3
"""Meaning-first generator of money-direction sentences and minimal pairs (master plan v2, track B).

FOR DEV AND REGRESSION; NEVER SEALED (the one data-use rule is the header of direction_pairs_dev.tsv, written by render_tsv below; BC-1452). Every row is made by this code from invented names and amounts;
no sentence is written by an AI service and pasted in. The rows wait for a human read (review_status=PENDING_HUMAN) and the
Urdu-script and Devanagari rows wait for a native reader (needs_native_reader=yes).

How it works (semantic first, sentences second)
  1. A FRAME says what is meant: GIVE (I paid X), RECEIVE (X paid me), TO_GET (X owes me), TO_PAY (I owe X), negated
     GIVE/RECEIVE/TO_GET/TO_PAY, PARTY_BALANCE, PARTY_LEDGER, PARTY_EXISTS, LAST_PAYMENT, PARTY_PHONE, WHEN_PAYS, PARTY_LIMIT,
     and AMBIGUOUS_SIDE (the words do not say who owes: the right answer is to ask).
  2. A CONSTRUCTION realises one frame as a template of morpheme keys (command, question, implied request, collection framing,
     code-mixed English words, particle / word-order variants, ne / ko / se / mujhe roles, tense and aspect, nahi / mat / na).
     Every morpheme has Roman Urdu spelling variants with their Urdu-script and Devanagari forms.
  3. The GRAMMAR then READS the finished sentence back (surface_read: a small independent reader of ne / ko / se, the verb's
     give or take, its tense, the negation) and the generator refuses to emit a row whose reading differs from its frame,
     whose tokens are not all in the lexicon, or whose verb-free (noun) template hides a give/take verb.
  4. Minimal pairs: the same words with ONE role word changed (ne/ko, ne/se), or two (lena/dena), or nahi added: opposite
     meaning; plus paraphrase pairs: same meaning, other words. Both rows of a pair are checked.
  5. An optional, mild noise layer (spelling / ASR-like) makes a separate row from a clean one; it never touches the
     protected tokens (ne ko se lena dena liya diya nahi mat na and every give/take verb form, names, numbers).

    python3 gen_direction_pairs.py            # write direction_pairs_dev.tsv and compositional_split_manifest.tsv
    python3 gen_direction_pairs.py --check    # fail when either file is stale or a row fails the grammar
"""
import hashlib
import random
import re
import sys
from collections import Counter, defaultdict
from pathlib import Path

HERE = Path(__file__).resolve().parent
OUT = HERE / "direction_pairs_dev.tsv"
MANIFEST = HERE / "compositional_split_manifest.tsv"
GENERATOR_VERSION = "dp-1.0"
SCRIPTS = ("roman", "urdu", "deva")

# ---------------------------------------------------------------- people and amounts (invented)
# (Roman, Urdu script, Devanagari). Placeholders for dev rows only; nobody real.
NAMES = [
    ("Kamran", "کامران", "कामरान"), ("Hina", "حنا", "हिना"), ("Zubair", "زبیر", "ज़ुबैर"), ("Nadia", "نادیہ", "नादिया"),
    ("Farhan", "فرحان", "फ़रहान"), ("Saima", "سائمہ", "साइमा"), ("Imran", "عمران", "इमरान"), ("Rubina", "روبینہ", "रुबीना"),
    ("Waqas", "وقاص", "वक़ास"), ("Shazia", "شازیہ", "शाज़िया"), ("Tariq", "طارق", "तारिक़"), ("Adnan", "عدنان", "अदनान"),
    ("Samina", "ثمینہ", "समीना"), ("Junaid", "جنید", "जुनैद"), ("Mehwish", "مہوش", "महवश"), ("Bashir", "بشیر", "बशीर"),
    ("Haji Anwar", "حاجی انور", "हाजी अनवर"), ("Master Qasim", "ماسٹر قاسم", "मास्टर क़ासिम"),
]
# (value, Roman words, Urdu words, Devanagari words)
AMOUNTS = [
    (500, "paanch sau", "پانچ سو", "पाँच सौ"), (1200, "barah sau", "بارہ سو", "बारह सौ"),
    (2000, "do hazar", "دو ہزار", "दो हज़ार"), (3500, "saarhe teen hazar", "ساڑھے تین ہزار", "साढ़े तीन हज़ार"),
    (750, "saat sau pachaas", "سات سو پچاس", "सात सौ पचास"), (5000, "paanch hazar", "پانچ ہزار", "पाँच हज़ार"),
    (10000, "das hazar", "دس ہزار", "दस हज़ार"), (1500, "dedh hazar", "ڈیڑھ ہزار", "डेढ़ हज़ार"),
    (800, "aath sau", "آٹھ سو", "आठ सौ"), (250, "dhai sau", "ڈھائی سو", "ढाई सौ"),
    (4800, "chaar hazar aath sau", "چار ہزار آٹھ سو", "चार हज़ार आठ सौ"), (640, "chhe sau chalees", "چھ سو چالیس", "छह सौ चालीस"),
]
URDU_DIGITS = str.maketrans("0123456789", "۰۱۲۳۴۵۶۷۸۹")
DEVA_DIGITS = str.maketrans("0123456789", "०१२३४५६७८९")

# ---------------------------------------------------------------- morphemes: key -> (class, [(Roman, Urdu, Devanagari), ...])
# Variants of one key are aligned in meaning; a pair that swaps two keys (lene/dene) keeps them aligned in order.
M = {
    # role markers and pronouns (the roles the whole exam is about)
    "ne": ("NE", [("ne", "نے", "ने")]),
    "ko": ("KO", [("ko", "کو", "को")]),
    "se": ("SE", [("se", "سے", "से")]),
    "taraf_se": ("SE", [("ki taraf se", "کی طرف سے", "की तरफ़ से")]),
    "maine": ("ME_AGT", [("maine", "میں نے", "मैंने"), ("main ne", "میں نے", "मैं ने")]),
    "mujhe": ("ME_DAT", [("mujhe", "مجھے", "मुझे"), ("mujhay", "مجھے", "मुझे")]),
    "mujhse": ("ME_SRC", [("mujh se", "مجھ سے", "मुझ से"), ("mujhse", "مجھ سے", "मुझसे")]),
    "kya": ("Q", [("kya", "کیا", "क्या")]),
    "nahi": ("NEG", [("nahi", "نہیں", "नहीं"), ("nahin", "نہیں", "नहीं")]),
    "mat": ("NEG", [("mat", "مت", "मत")]),
    "na": ("NEG", [("na", "نہ", "ना")]),
    # verbs: give (VG) and take (VT) and "arrive" (VR); DONE = completed, INF = still to do, IMP = command, FUT = will
    "diye": ("VG_DONE", [("diye", "دیے", "दिए"), ("diya", "دیا", "दिया"), ("dia", "دیا", "दिया")]),
    "diye_the": ("VG_DONE", [("diye the", "دیے تھے", "दिए थे"), ("diya tha", "دیا تھا", "दिया था")]),
    "de_diye": ("VG_DONE", [("de diye", "دے دیے", "दे दिए"), ("de diya", "دے دیا", "दे दिया")]),
    "bhej_diye": ("VG_DONE", [("bhej diye", "بھیج دیے", "भेज दिए"), ("bhej diya", "بھیج دیا", "भेज दिया")]),
    "ada_kiye": ("VG_DONE", [("ada kiye", "ادا کیے", "अदा किए"), ("ada kar diye", "ادا کر دیے", "अदा कर दिए")]),
    "pay_kiye": ("VG_DONE", [("pay kiye", "پے کیے", "पे किए"), ("pay kar diye", "پے کر دیے", "पे कर दिए")]),
    "liye": ("VT_DONE", [("liye", "لیے", "लिए"), ("liya", "لیا", "लिया"), ("lia", "لیا", "लिया")]),
    "liye_the": ("VT_DONE", [("liye the", "لیے تھے", "लिए थे"), ("liya tha", "لیا تھا", "लिया था")]),
    "le_liye": ("VT_DONE", [("le liye", "لے لیے", "ले लिए"), ("le liya", "لے لیا", "ले लिया")]),
    "wasool_kiye": ("VT_DONE", [("wasool kiye", "وصول کیے", "वसूल किए"), ("wasool kar liye", "وصول کر لیے", "वसूल कर लिए")]),
    "receive_kiye": ("VT_DONE", [("receive kiye", "ریسیو کیے", "रिसीव किए"), ("receive kar liye", "ریسیو کر لیے", "रिसीव कर लिए")]),
    "mile": ("VR_DONE", [("mile", "ملے", "मिले"), ("mil gaye", "مل گئے", "मिल गए"), ("aaye", "آئے", "आए")]),
    "wasool_hue": ("VR_DONE", [("wasool hue", "وصول ہوئے", "वसूल हुए"), ("wasool ho gaye", "وصول ہو گئے", "वसूल हो गए"),
                               ("wasuli hui", "وصولی ہوئی", "वसूली हुई")]),
    "lene": ("VT_INF", [("lene hain", "لینے ہیں", "लेने हैं"), ("lene hen", "لینے ہیں", "लेने हैं"),
                        ("lena hai", "لینا ہے", "लेना है"), ("lene baaqi hain", "لینے باقی ہیں", "लेने बाक़ी हैं")]),
    "dene": ("VG_INF", [("dene hain", "دینے ہیں", "देने हैं"), ("dene hen", "دینے ہیں", "देने हैं"),
                        ("dena hai", "دینا ہے", "देना है"), ("dene baaqi hain", "دینے باقی ہیں", "देने बाक़ी हैं")]),
    "lene_pl": ("VT_INF", [("lene hain", "لینے ہیں", "लेने हैं"), ("lene hen", "لینے ہیں", "लेने हैं"), ("lene baaqi hain", "لینے باقی ہیں", "लेने बाक़ी हैं")]),
    "dene_pl": ("VG_INF", [("dene hain", "دینے ہیں", "देने हैं"), ("dene hen", "دینے ہیں", "देने हैं"), ("dene baaqi hain", "دینے باقی ہیں", "देने बाक़ी हैं")]),
    "lena": ("VT_INF", [("lena", "لینا", "लेना")]),
    "dena": ("VG_INF", [("dena", "دینا", "देना")]),
    "wasooli_karni": ("VT_INF", [("wasooli karni hai", "وصولی کرنی ہے", "वसूली करनी है"), ("wasuli karni hai", "وصولی کرنی ہے", "वसूली करनी है"),
                                 ("wasooli karni baaqi hai", "وصولی کرنی باقی ہے", "वसूली करनी बाक़ी है")]),
    "adaigi_karni": ("VG_INF", [("adaigi karni hai", "ادائیگی کرنی ہے", "अदायगी करनी है"), ("adayegi karni hai", "ادائیگی کرنی ہے", "अदायगी करनी है"),
                                ("adaigi karni baaqi hai", "ادائیگی کرنی باقی ہے", "अदायगी करनी बाक़ी है")]),
    "recover_karne": ("VT_INF", [("recover karne hain", "ریکور کرنے ہیں", "रिकवर करने हैं"), ("recover karna hai", "ریکور کرنا ہے", "रिकवर करना है")]),
    "pay_karne": ("VG_INF", [("pay karne hain", "پے کرنے ہیں", "पे करने हैं"), ("pay karna hai", "پے کرنا ہے", "पे करना है")]),
    "dega": ("VG_FUT", [("dega", "دے گا", "देगा"), ("dega", "دیگا", "देगा")]),
    "do": ("VG_IMP", [("do", "دو", "दो"), ("de do", "دے دو", "दे दो")]),
    "likh_do": ("CMD", [("likh do", "لکھ دو", "लिख दो"), ("darj kar do", "درج کر دو", "दर्ज कर दो"),
                        ("entry kar do", "انٹری کر دو", "एंट्री कर दो"), ("likh lo", "لکھ لو", "लिख लो")]),
    "jama_kar_do": ("CMD", [("jama kar do", "جمع کر دو", "जमा कर दो")]),
    # particles and everyday words (no class)
    "to": ("PART", [("to", "تو", "तो")]), "hi": ("PART", [("hi", "ہی", "ही")]), "bhi": ("PART", [("bhi", "بھی", "भी")]),
    "ka": ("-", [("ka", "کا", "का")]), "ki": ("-", [("ki", "کی", "की")]), "ke": ("-", [("ke", "کے", "के")]),
    "ke_naam": ("-", [("ke naam", "کے نام", "के नाम")]), "ke_saath": ("-", [("ke saath", "کے ساتھ", "के साथ")]),
    "mein": ("-", [("mein", "میں", "में")]), "par": ("-", [("par", "پر", "पर")]), "mujh_par": ("-", [("mujh par", "مجھ پر", "मुझ पर")]),
    "mere_zimme": ("-", [("mere zimme", "میرے ذمے", "मेरे ज़िम्मे")]), "zimme": ("-", [("zimme", "ذمے", "ज़िम्मे")]),
    "mere": ("-", [("mere", "میرے", "मेरे")]),
    "hai": ("-", [("hai", "ہے", "है")]), "hain": ("-", [("hain", "ہیں", "हैं"), ("hen", "ہیں", "हैं"), ("hein", "ہیں", "हैं")]),
    "kya_hai": ("-", [("kya hai", "کیا ہے", "क्या है")]), "hai_kya": ("-", [("hai kya", "ہے کیا", "है क्या")]),
    "kitna": ("-", [("kitna", "کتنا", "कितना")]), "kitne": ("-", [("kitne", "کتنے", "कितने"), ("kitnay", "کتنے", "कितने")]),
    "kitni": ("-", [("kitni", "کتنی", "कितनी")]),
    "paise": ("-", [("paise", "پیسے", "पैसे"), ("paisay", "پیسے", "पैसे"), ("pese", "پیسے", "पैसे")]),
    "kuch": ("-", [("kuch", "کچھ", "कुछ")]), "ab": ("-", [("ab", "اب", "अब")]), "abhi_tak": ("-", [("abhi tak", "ابھی تک", "अभी तक")]),
    "aaj": ("-", [("aaj", "آج", "आज")]), "kab": ("-", [("kab", "کب", "कब")]), "kab_tak": ("-", [("kab tak", "کب تک", "कब तक")]),
    "balance": ("-", [("balance", "بیلنس", "बैलेंस"), ("balans", "بیلنس", "बैलेंस")]),
    "hisaab": ("-", [("hisaab", "حساب", "हिसाब"), ("hisab", "حساب", "हिसाब")]),
    "hisaab_kitaab": ("-", [("hisaab kitaab", "حساب کتاب", "हिसाब किताब")]),
    "khata": ("-", [("khata", "کھاتا", "खाता"), ("khaata", "کھاتا", "खाता")]),
    "khate_mein": ("-", [("khate mein", "کھاتے میں", "खाते में")]),
    "ke_khate_mein": ("-", [("ke khate mein", "کے کھاتے میں", "के खाते में")]),
    "account": ("-", [("account", "اکاؤنٹ", "अकाउंट")]), "ledger": ("-", [("ledger", "لیجر", "लेजर")]),
    "entries": ("-", [("entries", "انٹریز", "एंट्रीज़")]), "history": ("-", [("history", "ہسٹری", "हिस्ट्री")]),
    "len_den": ("-", [("len den", "لین دین", "लेन देन")]), "poora": ("-", [("poora", "پورا", "पूरा")]),
    "saara": ("-", [("saara", "سارا", "सारा")]),
    "number": ("-", [("number", "نمبر", "नंबर")]), "phone": ("-", [("phone", "فون", "फ़ोन")]),
    "batao": ("-", [("batao", "بتاؤ", "बताओ"), ("bata do", "بتا دو", "बता दो")]),
    "dikhao": ("-", [("dikhao", "دکھاؤ", "दिखाओ"), ("dikha do", "دکھا دو", "दिखा दो")]),
    "kholo": ("-", [("kholo", "کھولو", "खोलो")]), "show": ("-", [("show", "شو", "शो")]),
    "check_karo": ("-", [("check karo", "چیک کرو", "चेक करो")]),
    "baqaya": ("-", [("baqaya", "بقایا", "बकाया"), ("baaqi", "باقی", "बाक़ी")]), "banta": ("-", [("banta", "بنتا", "बनता")]),
    "udhaar": ("-", [("udhaar", "ادھار", "उधार"), ("udhar", "ادھار", "उधार")]),
    "payment": ("-", [("payment", "پیمنٹ", "पेमेंट"), ("paymant", "پیمنٹ", "पेमेंट")]),
    "akhri": ("-", [("akhri", "آخری", "आख़िरी"), ("aakhri", "آخری", "आख़िरी")]), "last": ("-", [("last", "لاسٹ", "लास्ट")]),
    "aayi_thi": ("-", [("aayi thi", "آئی تھی", "आई थी")]), "hui_thi": ("-", [("hui thi", "ہوئی تھی", "हुई थी")]),
    "thi": ("-", [("thi", "تھی", "थी")]), "hua": ("-", [("hua", "ہوا", "हुआ")]),
    "kab_hua": ("-", [("kab hua", "کب ہوا", "कब हुआ")]), "kab_ki": ("-", [("kab ki", "کب کی", "कब की")]),
    "adaigi": ("-", [("adaigi", "ادائیگی", "अदायगी")]), "jama": ("-", [("jama", "جمع", "जमा")]),
    "limit": ("-", [("limit", "لمٹ", "लिमिट")]), "maamla": ("-", [("maamla", "معاملہ", "मामला")]),
    "customer": ("-", [("customer", "کسٹمر", "कस्टमर")]), "customers": ("-", [("customers", "کسٹمرز", "कस्टमर्स")]),
    "naam": ("-", [("naam", "نام", "नाम")]), "koi": ("-", [("koi", "کوئی", "कोई")]), "maujood": ("-", [("maujood", "موجود", "मौजूद")]),
    "khula_hua": ("-", [("khula hua", "کھلا ہوا", "खुला हुआ")]), "bana_hua": ("-", [("bana hua", "بنا ہوا", "बना हुआ")]),
    "rupay": ("UNIT", [("rupay", "روپے", "रुपये")]), "ya": ("-", [("ya", "یا", "या")]), "hai_ya": ("-", [("hai ya", "ہے یا", "है या")]),
    "kitab": ("-", [("kitab", "کتاب", "किताब")]),
}
# Never touched by the noise layer, whatever the class: every role word, give/take verb and negation (the plan's rule 5.5).
PROTECTED_CLASSES = {"NE", "KO", "SE", "ME_AGT", "ME_DAT", "ME_SRC", "NEG", "VG_DONE", "VG_INF", "VG_FUT", "VG_IMP",
                     "VT_DONE", "VT_INF", "VR_DONE", "Q", "CMD"}
# Words the plan names explicitly (lower case Roman); kept as a second, independent list for the tests.
NEVER_TOUCH_ROMAN = {"ne", "ko", "se", "lena", "dena", "lene", "dene", "liya", "diya", "liye", "diye", "lia", "dia", "nahi", "nahin", "mat", "na"}

# ---------------------------------------------------------------- the reverse lexicon and the surface reader


def _tok(s):
    return tuple(s.split())


def build_reverse():
    rev = {}
    for key, (cls, variants) in M.items():
        for variant in variants:
            for form in variant:
                rev.setdefault(_tok(form), (cls, key))
    for roman, urdu, deva in NAMES:
        for form in (roman, urdu, deva):
            rev[_tok(form)] = ("NAME", "name")
    for _, roman, urdu, deva in AMOUNTS:
        for form in (roman, urdu, deva):
            rev[_tok(form)] = ("AMT", "amount")
    for extra in ("rs", "Rs", "rupees"):
        rev.setdefault((extra,), ("AMT", "amount"))
    return rev


REV = build_reverse()
MAXLEN = max(len(k) for k in REV)
PUNCT_RE = re.compile(r"[?؟!.,،;:]")
DIGIT_RE = re.compile(r"^[0-9\u0966-\u096F\u06F0-\u06F9]+$")


def classify(text):
    """Greedy longest-match tokenisation: [(class, key, surface words)]. Unknown words come back with class '?'."""
    words = PUNCT_RE.sub(" ", text).split()
    out, i = [], 0
    while i < len(words):
        for n in range(min(MAXLEN, len(words) - i), 0, -1):
            hit = REV.get(tuple(words[i:i + n]))
            if hit is None and n == 1:
                w = words[i]
                hit = REV.get((w,)) or REV.get((w.lower(),))
            if hit:
                out.append((hit[0], hit[1], " ".join(words[i:i + n])))
                i += n
                break
        else:
            w = words[i]
            out.append(("AMT" if DIGIT_RE.match(w) else "?", "digits" if DIGIT_RE.match(w) else w, w))
            i += 1
    return out


class Reading:
    def __init__(self, **kw):
        self.verb = None            # class of the one give/take verb, or None
        self.marker = None          # NE / KO / SE after the party's name
        self.giver = None           # 'shop' or 'party': who hands the money over
        self.status = None          # DONE / PENDING / FUTURE / IMPERATIVE
        self.polarity = "POS"
        self.act = "STATEMENT"      # QUESTION / COMMAND / PROHIBIT
        self.valid = True
        self.ambiguous = False
        self.reason = ""
        self.has_name = False
        self.unknown = []
        self.__dict__.update(kw)

    @property
    def direction(self):
        if self.giver == "shop":
            return "OUT"
        if self.giver == "party":
            return "IN"
        return None

    @property
    def frame(self):
        if self.direction is None or self.status is None:
            return None
        if self.status in ("DONE", "IMPERATIVE"):
            return "GIVE" if self.direction == "OUT" else "RECEIVE"
        if self.status == "PENDING":
            return "TO_PAY" if self.direction == "OUT" else "TO_GET"
        return None


def surface_read(text):
    """Reads a finished sentence the way a careful Urdu speaker does for the money side. Independent of the templates:
    only the words on the page and the lexicon. Verb-free sentences come back with giver None (no side said)."""
    toks = classify(text)
    r = Reading()
    r.unknown = [t[2] for t in toks if t[0] == "?"]
    names = [i for i, t in enumerate(toks) if t[0] == "NAME"]
    r.has_name = bool(names)
    verbs = [i for i, t in enumerate(toks) if t[0].startswith("V")]
    if any(t[0] == "NEG" for t in toks):
        r.polarity = "NEG"
    if any(t[0] == "Q" for t in toks) or re.search(r"[?؟]", text):
        r.act = "QUESTION"
    if any(t[0] == "CMD" for t in toks):
        r.act = "COMMAND"
    if not verbs:
        return r
    if len(verbs) != 1 or len(names) != 1:
        r.valid, r.reason = False, "need exactly one verb and one name"
        return r
    vi, ni = verbs[0], names[0]
    vcls = toks[vi][0]
    kind, tense = vcls.split("_")
    j = ni + 1
    while j < len(toks) and toks[j][0] == "PART":
        j += 1
    marker = toks[j][0] if j < len(toks) and toks[j][0] in ("NE", "KO", "SE") else None
    r.marker, r.verb = marker, vcls
    agt_me = any(t[0] == "ME_AGT" for t in toks)
    me_dat_after = any(t[0] == "ME_DAT" for t in toks[ni + 1:])
    r.status = {"DONE": "DONE", "INF": "PENDING", "FUT": "FUTURE", "IMP": "IMPERATIVE"}[tense]
    if tense == "IMP" and r.polarity == "NEG":
        r.act = "PROHIBIT"
    giver = None
    if marker == "NE":
        if agt_me or kind == "VR":
            r.valid, r.reason = False, "ne with maine or an arriving verb"
        else:
            giver = "party" if kind == "VG" else "shop"
    elif marker == "KO":
        if kind == "VT":
            giver = "shop"                      # he takes from me (dative subject)
        elif kind == "VG":
            if me_dat_after:
                r.ambiguous = True              # "X ko mujhe A dene hain": I pay X, or X must give me
            else:
                giver = "shop"                  # I give X
        else:
            r.valid, r.reason = False, "ko with an arriving verb"
    elif marker == "SE":
        if kind in ("VT", "VR"):
            giver = "party"
        else:
            r.valid, r.reason = False, "se with a giving verb"
    else:
        if kind == "VG" and tense == "FUT":
            giver = "party"                     # "X kab dega"
        else:
            r.valid, r.reason = False, "no ne/ko/se after the name"
    r.giver = giver
    return r


# ---------------------------------------------------------------- the frames and their constructions
# frame -> (direction of the money when settled, status word). direction NONE: the sentence asks about the account, not a side.
FRAMES = {
    "GIVE": "OUT", "RECEIVE": "IN", "TO_GET": "IN", "TO_PAY": "OUT",
    "PARTY_BALANCE": "NONE", "PARTY_LEDGER": "NONE", "PARTY_EXISTS": "NONE", "LAST_PAYMENT": "IN", "PARTY_PHONE": "NONE",
    "WHEN_PAYS": "IN", "PARTY_LIMIT": "NONE", "AMBIGUOUS_SIDE": "UNRESOLVED",
}
# A frame's reading of existing labels (docs/hudhud-label-map.tsv); "-" = no existing meaning (the exam says UNSUPPORTED or CLARIFY).
LABEL_HINT = {
    ("GIVE", "POS"): "entry_gave", ("RECEIVE", "POS"): "entry_got", ("TO_GET", "POS"): "party_balance", ("TO_PAY", "POS"): "party_balance",
    ("PARTY_BALANCE", "POS"): "party_balance", ("PARTY_LEDGER", "POS"): "party_details", ("LAST_PAYMENT", "POS"): "party_last_payment",
    ("PARTY_PHONE", "POS"): "party_phone", ("WHEN_PAYS", "POS"): "party_when_pays", ("PARTY_LIMIT", "POS"): "party_limit",
}
ACTION_HINT = {"PARTY_EXISTS": "ANSWER", "AMBIGUOUS_SIDE": "CLARIFY"}

# (construction id, frame, polarity, template of morpheme keys with P = party, A = amount, tags)
# V = the grammar reads a give/take verb and must agree with the frame; N = verb-free (the reader must find no verb).
C = []


def c(cid, frame, pol, template, tags=""):
    C.append((cid, frame, pol, template, tags))


# GIVE: I paid X (completed)
c("g01", "GIVE", "POS", "P ko A diye", "elided_agent+ko+past")
c("g02", "GIVE", "POS", "maine P ko A diye", "maine+ko+past")
c("g03", "GIVE", "POS", "P ko A de_diye", "compound_verb")
c("g04", "GIVE", "POS", "P ko A ada_kiye", "collection_framing+ada")
c("g05", "GIVE", "POS", "P ko A pay_kiye", "code_mix+pay")
c("g06", "GIVE", "POS", "P ko A bhej_diye", "sent")
c("g07", "GIVE", "POS", "P ko A diye likh_do", "command+record")
c("g08", "GIVE", "POS", "P ko aaj A diye likh_do", "command+time+record")
c("g09", "GIVE", "POS", "kya maine P ko A diye_the", "question+pluperfect")
c("g10", "GIVE", "POS", "P ko A diye_the kya", "question+final_kya")
c("g11", "GIVE", "POS", "P ko to A diye hain", "emphasis_to+aux")
c("g12", "GIVE", "POS", "P ko aaj hi A diye", "time+emphasis_hi")
c("g13", "GIVE", "POS", "A P ko diye", "word_order+amount_first")
c("g14", "GIVE", "POS", "P ne A le_liye", "took_by_party+compound")
c("g16", "GIVE", "POS", "maine P ko A ada_kiye", "maine+collection_framing+ada")
c("g17", "GIVE", "POS", "P ko aaj A de_diye", "time+compound_verb")
c("g18", "GIVE", "POS", "kya P ko A diye", "question+ko")
c("g19", "GIVE", "POS", "P ko A diye hain", "aux+hain")
c("g15", "GIVE", "POS", "P ne A receive_kiye", "took_by_party+code_mix")
# RECEIVE: X paid me (completed)
c("r01", "RECEIVE", "POS", "P ne A diye", "party_agent+ne+past")
c("r02", "RECEIVE", "POS", "P se A liye", "se+past")
c("r03", "RECEIVE", "POS", "mujhe P ne A diye", "mujhe+ne+past")
c("r04", "RECEIVE", "POS", "P ne mujhe A diye", "ne+mujhe+past")
c("r05", "RECEIVE", "POS", "P se A mile", "se+arrive")
c("r06", "RECEIVE", "POS", "mujhe P se A mile", "mujhe+se+arrive")
c("r07", "RECEIVE", "POS", "P se A wasool_hue", "collection_framing+wasool_hua")
c("r08", "RECEIVE", "POS", "P se A wasool_kiye", "collection_framing+wasool_kiye")
c("r09", "RECEIVE", "POS", "P ne A pay_kiye", "code_mix+pay")
c("r10", "RECEIVE", "POS", "P se A receive_kiye", "code_mix+receive")
c("r11", "RECEIVE", "POS", "P ne A diye likh_do", "command+record")
c("r12", "RECEIVE", "POS", "P se A liye likh_do", "command+record+se")
c("r13", "RECEIVE", "POS", "kya P ne A diye", "question")
c("r14", "RECEIVE", "POS", "kya P se A mile", "question+se")
c("r15", "RECEIVE", "POS", "P ne A diye_the kya", "question+pluperfect+final_kya")
c("r16", "RECEIVE", "POS", "P ne aaj hi A diye", "time+emphasis_hi")
c("r17", "RECEIVE", "POS", "A P ne diye", "word_order+amount_first")
c("r18", "RECEIVE", "POS", "P ne A bhej_diye", "sent")
c("r19", "RECEIVE", "POS", "maine P se A liye", "maine+se+past")
c("r20", "RECEIVE", "POS", "P ne A ada_kiye", "collection_framing+ada")
c("r21", "RECEIVE", "POS", "P taraf_se A mile", "taraf_se+arrive")
c("r23", "RECEIVE", "POS", "P se A le_liye", "se+compound")
c("r22", "RECEIVE", "POS", "P ke_naam A jama_kar_do", "implied_request+jama")
# TO_GET: X owes me (still to come)
c("t01", "TO_GET", "POS", "mujhe P se A lene", "mujhe+se+obligation")
c("t02", "TO_GET", "POS", "P se A lene", "elided_mujhe+se+obligation")
c("t03", "TO_GET", "POS", "P ne mujhe A dene", "party_owes+ne+mujhe")
c("t04", "TO_GET", "POS", "P ne A dene", "party_owes+ne")
c("t05", "TO_GET", "POS", "P se A ki wasooli_karni", "collection_framing+wasooli")
c("t06", "TO_GET", "POS", "P se kitne lene_pl", "amount_asked+se")
c("t07", "TO_GET", "POS", "mujhe P se kitne paise lene_pl", "amount_asked+mujhe+se")
c("t08", "TO_GET", "POS", "P ne mujhe kitne dene_pl", "amount_asked+ne")
c("t09", "TO_GET", "POS", "kya mujhe P se A lene", "question+mujhe+se")
c("t10", "TO_GET", "POS", "P ka A baqaya hai", "noun+baqaya")
c("t11", "TO_GET", "POS", "P ke zimme A hain", "noun+zimme")
c("t12", "TO_GET", "POS", "P se A recover_karne", "code_mix+recover")
c("t13", "TO_GET", "POS", "A P se lene", "word_order+amount_first")
# TO_PAY: I owe X (still to go)
c("p01", "TO_PAY", "POS", "mujhe P ko A dene", "mujhe+ko+obligation")
c("p02", "TO_PAY", "POS", "P ko A dene", "elided_mujhe+ko+obligation")
c("p03", "TO_PAY", "POS", "P ne mujhse A lene", "party_takes+ne+mujhse")
c("p04", "TO_PAY", "POS", "P ko mujhse A lene", "party_takes+ko+mujhse")
c("p05", "TO_PAY", "POS", "P ko A ki adaigi_karni", "collection_framing+adaigi")
c("p06", "TO_PAY", "POS", "P ko kitne dene_pl", "amount_asked+ko")
c("p07", "TO_PAY", "POS", "mujhe P ko kitne paise dene_pl", "amount_asked+mujhe+ko")
c("p08", "TO_PAY", "POS", "P ne mujhse kitne lene_pl", "amount_asked+ne+mujhse")
c("p09", "TO_PAY", "POS", "kya mujhe P ko A dene", "question+mujhe+ko")
c("p10", "TO_PAY", "POS", "mere_zimme P ke A hain", "noun+zimme")
c("p11", "TO_PAY", "POS", "P ka A mujh_par baqaya hai", "noun+baqaya+mujh_par")
c("p12", "TO_PAY", "POS", "P ko A pay_karne", "code_mix+pay")
c("p14", "TO_PAY", "POS", "kya P ko A dene", "question+ko")
c("p15", "TO_PAY", "POS", "P ko aaj hi A dene", "time+emphasis_hi")
c("p16", "TO_PAY", "POS", "mujhe P ko A ki adaigi_karni", "mujhe+collection_framing+adaigi")
c("p13", "TO_PAY", "POS", "A P ko dene", "word_order+amount_first")
# negated completed payment / receipt, prohibitions
c("ng01", "GIVE", "NEG", "P ko A nahi diye", "nahi+ko+past")
c("ng02", "GIVE", "NEG", "maine P ko A nahi diye", "maine+nahi+past")
c("ng03", "GIVE", "NEG", "P ko abhi_tak A nahi diye", "abhi_tak+nahi")
c("ng04", "GIVE", "NEG", "P ko A mat do", "prohibition+mat")
c("ng05", "GIVE", "NEG", "P ko A na do", "prohibition+na")
c("ng06", "GIVE", "NEG", "kya P ko A nahi diye", "question+nahi")
c("ng07", "GIVE", "NEG", "P ko to A diye hi nahi", "emphasis+nahi")
c("nr01", "RECEIVE", "NEG", "P ne A nahi diye", "nahi+ne+past")
c("nr02", "RECEIVE", "NEG", "P se A nahi mile", "nahi+se+arrive")
c("nr03", "RECEIVE", "NEG", "P se A nahi liye", "nahi+se+past")
c("nr04", "RECEIVE", "NEG", "mujhe P ne A nahi diye", "mujhe+nahi+ne")
c("nr05", "RECEIVE", "NEG", "P ne abhi_tak A nahi diye", "abhi_tak+nahi")
c("nr06", "RECEIVE", "NEG", "P ne to A diye hi nahi", "emphasis+nahi")
c("nr07", "RECEIVE", "NEG", "kya P ne A nahi diye", "question+nahi")
c("nr08", "RECEIVE", "NEG", "P se abhi_tak A nahi mile", "abhi_tak+nahi+arrive")
# nothing owed (negated obligation)
c("nt01", "TO_GET", "NEG", "P se ab kuch lena nahi", "nothing_to_get+se")
c("nt02", "TO_GET", "NEG", "P ne kuch nahi dena", "nothing_to_get+ne")
c("nt03", "TO_GET", "NEG", "mujhe P se kuch nahi lena", "nothing_to_get+mujhe+se")
c("nt04", "TO_GET", "NEG", "P ke zimme kuch nahi hai", "nothing_to_get+noun")
c("np01", "TO_PAY", "NEG", "P ko ab kuch dena nahi", "nothing_to_pay+ko")
c("np02", "TO_PAY", "NEG", "mujhe P ko kuch nahi dena", "nothing_to_pay+mujhe+ko")
c("np03", "TO_PAY", "NEG", "P ne mujhse kuch nahi lena", "nothing_to_pay+ne+mujhse")
c("np04", "TO_PAY", "NEG", "P ka mujh_par kuch baqaya nahi hai", "nothing_to_pay+noun")
# the account asked about
c("b01", "PARTY_BALANCE", "POS", "P ka balance", "bare")
c("b02", "PARTY_BALANCE", "POS", "P ka balance kitna hai", "question")
c("b03", "PARTY_BALANCE", "POS", "P ka hisaab batao", "command")
c("b04", "PARTY_BALANCE", "POS", "P ka hisaab kya_hai", "question")
c("b05", "PARTY_BALANCE", "POS", "P ka kitna baqaya hai", "question+baqaya")
c("b06", "PARTY_BALANCE", "POS", "mujhe P ka balance batao", "mujhe+command")
c("b07", "PARTY_BALANCE", "POS", "show P ka balance", "code_mix+show")
c("b08", "PARTY_BALANCE", "POS", "P ka balance check_karo", "code_mix+check")
c("b09", "PARTY_BALANCE", "POS", "P ke_khate_mein kitne paise hain", "question+khata")
c("b10", "PARTY_BALANCE", "POS", "P ka hisaab kitna banta hai", "question+banta")
c("b11", "PARTY_BALANCE", "POS", "P kitna hai", "elliptic")
c("l01", "PARTY_LEDGER", "POS", "P ka khata dikhao", "command")
c("l02", "PARTY_LEDGER", "POS", "P ka ledger dikhao", "command+code_mix")
c("l03", "PARTY_LEDGER", "POS", "P ki entries dikhao", "command+entries")
c("l04", "PARTY_LEDGER", "POS", "P ka poora hisaab_kitaab", "bare+poora")
c("l05", "PARTY_LEDGER", "POS", "P ke_saath saara len_den dikhao", "command+len_den")
c("l06", "PARTY_LEDGER", "POS", "P ki history dikhao", "command+history")
c("l07", "PARTY_LEDGER", "POS", "P ka poora khata kholo", "command+kholo")
c("l08", "PARTY_LEDGER", "POS", "show P ka ledger", "code_mix+show")
c("e01", "PARTY_EXISTS", "POS", "kya P ka khata hai", "question")
c("e02", "PARTY_EXISTS", "POS", "P ka khata hai_kya", "question+final_kya")
c("e03", "PARTY_EXISTS", "POS", "kya P ka account maujood hai", "question+code_mix")
c("e04", "PARTY_EXISTS", "POS", "P naam ka koi customer hai_kya", "question+naam")
c("e05", "PARTY_EXISTS", "POS", "kya P mere customers mein hai", "question+customers")
c("e06", "PARTY_EXISTS", "POS", "P ka khata khula_hua hai_kya", "question+khula_hua")
c("e07", "PARTY_EXISTS", "NEG", "kya P ka khata nahi hai", "question+nahi")
c("e08", "PARTY_EXISTS", "POS", "kya P ka khata bana_hua hai", "question+bana_hua")
c("lp1", "LAST_PAYMENT", "POS", "P ki akhri payment", "bare")
c("lp2", "LAST_PAYMENT", "POS", "P ki akhri payment kab aayi_thi", "question")
c("lp3", "LAST_PAYMENT", "POS", "P ki last payment kitni thi", "question+code_mix")
c("lp4", "LAST_PAYMENT", "POS", "P ki akhri adaigi kab hui_thi", "question+adaigi")
c("lp5", "LAST_PAYMENT", "POS", "P ka last jama kab_hua", "question+jama")
c("ph1", "PARTY_PHONE", "POS", "P ka number", "bare")
c("ph2", "PARTY_PHONE", "POS", "P ka phone number kya_hai", "question")
c("ph3", "PARTY_PHONE", "POS", "P ka number batao", "command")
c("ph4", "PARTY_PHONE", "POS", "P ka phone number dikhao", "command")
c("wp1", "WHEN_PAYS", "POS", "P kab dega", "question+future")
c("wp2", "WHEN_PAYS", "POS", "P kab_tak paise dega", "question+future+paise")
c("wp3", "WHEN_PAYS", "POS", "P kab_tak A dega", "question+future+amount")
c("pl1", "PARTY_LIMIT", "POS", "P ki limit kitni hai", "question")
c("pl2", "PARTY_LIMIT", "POS", "P ki udhaar ki limit kitni hai", "question+udhaar")
c("pl3", "PARTY_LIMIT", "POS", "P ki limit batao", "command")
# the words do not say who owes: ask
c("a01", "AMBIGUOUS_SIDE", "POS", "P A", "bare_name_amount")
c("a02", "AMBIGUOUS_SIDE", "POS", "P ka A", "genitive_amount")
c("a03", "AMBIGUOUS_SIDE", "POS", "P ke_saath A ka maamla", "maamla")
c("a04", "AMBIGUOUS_SIDE", "POS", "P ka A udhaar hai", "udhaar_without_side")
c("a05", "AMBIGUOUS_SIDE", "POS", "P ka A likh_do", "record_without_side")
c("a06", "AMBIGUOUS_SIDE", "POS", "P ke_naam A likh_do", "record_in_name_without_side")
c("a07", "AMBIGUOUS_SIDE", "POS", "A P ke_naam", "amount_first_without_side")
c("a09", "AMBIGUOUS_SIDE", "POS", "P ke A", "plural_genitive_amount")
c("a10", "AMBIGUOUS_SIDE", "POS", "P ke_saath A", "saath_amount")
c("a08", "AMBIGUOUS_SIDE", "POS", "P ko mujhe A dene", "dative_word_order_ambiguity")

CONS = {x[0]: x for x in C}
# Frames whose constructions are verb-free by design (the reader must find NO give/take verb in them).
NOUN_ONLY_FRAMES = {"PARTY_BALANCE", "PARTY_LEDGER", "PARTY_EXISTS", "LAST_PAYMENT", "PARTY_PHONE", "PARTY_LIMIT"}
NOUN_CIDS = {"t10", "t11", "p10", "p11", "nt04", "np04", "a01", "a02", "a03", "a04", "a05", "a06", "a07", "a09", "a10", "r22", "b11"}
AMBIGUOUS_VERB_CIDS = {"a08"}

# minimal pairs: (kind, cid_a, cid_b, meaning relation, how many instances). "CONTRAST": opposite meaning; "PARAPHRASE": same.
PAIRS = [
    ("NE_KO", "r01", "g01", "CONTRAST", 3),        # Kamran ne 500 diye / Kamran ko 500 diye
    ("NE_SE", "g14", "r23", "CONTRAST", 2),        # Kamran ne 500 le liye / Kamran se 500 le liye
    ("NE_KO_PAY", "r09", "g05", "CONTRAST", 2),    # ne/ko with code-mixed pay
    ("LENA_DENA", "t01", "p01", "CONTRAST", 3),    # mujhe P se A lene / mujhe P ko A dene
    ("LENA_DENA_NE", "t03", "p03", "CONTRAST", 2), # P ne mujhe A dene / P ne mujhse A lene
    ("LENA_DENA_ELIDED", "t02", "p02", "CONTRAST", 2),
    ("NAHI_RECEIVE", "r01", "nr01", "CONTRAST", 2),
    ("NAHI_GIVE", "g01", "ng01", "CONTRAST", 2),
    ("NAHI_ARRIVE", "r05", "nr02", "CONTRAST", 2),
    ("NAHI_QUESTION", "r13", "nr07", "CONTRAST", 2),
    ("PARA_GET", "t01", "t03", "PARAPHRASE", 2),
    ("PARA_PAY", "p01", "p03", "PARAPHRASE", 2),
    ("PARA_RECEIVE", "r01", "r05", "PARAPHRASE", 2),
]

# ---------------------------------------------------------------- realisation


def stable_int(*parts):
    return int(hashlib.sha256("|".join(str(p) for p in parts).encode()).hexdigest()[:12], 16)


def render_amount(a_idx, script, form):
    value, w_roman, w_urdu, w_deva = AMOUNTS[a_idx % len(AMOUNTS)]
    digits = str(value)
    if script == "roman":
        return [digits, f"{digits} rupay", f"Rs {digits}", w_roman][form % 4]
    if script == "urdu":
        return [digits, f"{digits} روپے", digits.translate(URDU_DIGITS), w_urdu][form % 4]
    return [digits, f"{digits} रुपये", digits.translate(DEVA_DIGITS), w_deva][form % 4]


def render(template, script, name_i, amt_i, vseed, amt_form):
    """Template of morpheme keys -> text. Variants are picked by vseed alone (not by position), so two templates of a pair
    that share a key (or two keys with aligned variants: lene/dene) get the same variant."""
    si = SCRIPTS.index(script)
    out = []
    for token in template.split():
        if token == "P":
            out.append(NAMES[name_i % len(NAMES)][si])
        elif token == "A":
            out.append(render_amount(amt_i, script, amt_form))
        else:
            cls, variants = M[token]
            out.append(variants[vseed % len(variants)][si])
    text = " ".join(out)
    return text


def quirk(text, script, question, vseed):
    if question and vseed % 2 == 0:
        text += "؟" if script == "urdu" else "?"
    return text


class GrammarError(Exception):
    pass


def validate(cid, frame, pol, text, script):
    """The grammar's veto: a row that does not read back as its frame is a bug in the generator, never emitted."""
    r = surface_read(text)
    if r.unknown:
        raise GrammarError(f"{cid}: words outside the lexicon {r.unknown}: {text}")
    if not r.has_name:
        raise GrammarError(f"{cid}: no party name found: {text}")
    if r.polarity != pol:
        raise GrammarError(f"{cid}: polarity {r.polarity} but the frame says {pol}: {text}")
    if cid in AMBIGUOUS_VERB_CIDS:
        if not r.ambiguous:
            raise GrammarError(f"{cid}: the reader should flag the dative word order as ambiguous: {text}")
        return "V:ambiguous_dative_order"
    if cid in NOUN_CIDS or frame in NOUN_ONLY_FRAMES:
        if r.verb is not None or not r.valid:
            raise GrammarError(f"{cid}: a verb-free construction holds a give/take verb: {text}")
        return "N:" + CONS[cid][4].split("+")[0]
    if frame == "WHEN_PAYS":
        if not r.valid or r.direction != "IN":
            raise GrammarError(f"{cid}: WHEN_PAYS must read as the party giving ({r.reason}): {text}")
        return "V:future;marker=none;giver=party"
    if not r.valid:
        raise GrammarError(f"{cid}: reader refuses it ({r.reason}): {text}")
    if r.frame != frame:
        raise GrammarError(f"{cid}: reads as {r.frame} ({r.direction}, {r.status}) but is meant as {frame}: {text}")
    return f"V:marker={r.marker};verb={r.verb};giver={r.giver};status={r.status}"


COLUMNS = ["id", "text", "frame", "direction", "polarity", "construction", "script", "grammar_path", "noise_level", "source",
           "generator_version", "split", "review_status", "pair_id", "pair_kind", "pair_role", "act", "party", "amount",
           "label_hint", "action_hint", "needs_native_reader", "noise_parent"]


QUESTION_KEYS = {"kya", "hai_kya", "kya_hai", "kitna", "kitne", "kitni", "kab", "kab_tak", "kab_hua"}
COMMAND_KEYS = {"likh_do", "jama_kar_do", "batao", "dikhao", "kholo", "show", "check_karo"}


def act_of(cid, frame, pol, template):
    keys = set(template.split())
    if keys & QUESTION_KEYS:
        return "QUESTION"
    if frame == "GIVE" and pol == "NEG" and "do" in keys:
        return "PROHIBIT"
    if keys & COMMAND_KEYS:
        return "COMMAND"
    return "STATEMENT"


def make_row(cid, script, name_i, amt_i, vseed, amt_form):
    _, frame, pol, template, tags = CONS[cid]
    act = act_of(cid, frame, pol, template)
    raw = render(template, script, name_i, amt_i, vseed, amt_form)
    text = quirk(raw, script, act == "QUESTION", vseed)
    path = validate(cid, frame, pol, text, script)
    r = surface_read(text)
    if r.act == "QUESTION" and act != "QUESTION":
        raise GrammarError(f"{cid}: the reader hears a question the frame does not intend: {text}")
    toks = template.split()
    amount = str(AMOUNTS[amt_i % len(AMOUNTS)][0]) if "A" in toks else ("ASKED" if "kitne" in toks else ("ANY" if "kuch" in toks else ""))
    action = ACTION_HINT.get(frame, "ANSWER")
    if pol == "NEG" and frame in ("GIVE", "RECEIVE", "TO_GET", "TO_PAY"):
        action = "CLARIFY"  # a negated payment is no entry: a check or a question, never a draft
    return {
        "text": text, "frame": frame, "direction": FRAMES[frame], "polarity": pol,
        "construction": f"{cid}:{tags}", "script": script, "grammar_path": path, "noise_level": "0",
        "source": "CODE_GENERATED", "generator_version": GENERATOR_VERSION, "split": "DEV_ONLY", "review_status": "PENDING_HUMAN",
        "pair_id": "", "pair_kind": "", "pair_role": "", "act": act, "party": NAMES[name_i % len(NAMES)][SCRIPTS.index(script)],
        "amount": amount, "label_hint": LABEL_HINT.get((frame, pol), "-"), "action_hint": action,
        "needs_native_reader": "no" if script == "roman" else "yes", "noise_parent": "", "_cid": cid,
    }


# ---------------------------------------------------------------- the noise layer (optional, mild, Roman only)
NOISE_SWAPS = {  # unprotected, content-free spelling or ASR-like variants
    "hai": "hay", "hain": "hen", "kya": "kia", "balance": "balence", "hisaab": "hisab", "khata": "khaata", "paise": "pese",
    "payment": "paymant", "account": "acount", "number": "nmber", "batao": "btao", "dikhao": "dikao", "kitna": "kitnaa",
    "kitne": "kitnay", "abhi": "abi", "tak": "tk", "wasool": "wasul", "baqaya": "baqaaya", "udhaar": "udhar",
    "customers": "custmers", "ledger": "ledgar", "entries": "entrys", "limit": "limt", "phone": "fone", "akhri": "aakhri",
}


def protected_tokens(text):
    """Tokens of a Roman sentence the noise layer must leave alone: classed words, the plan's never-touch list, names, numbers."""
    keep = set()
    for cls, key, surface in classify(text):
        if cls in PROTECTED_CLASSES or cls in ("NAME", "AMT", "UNIT"):
            keep.update(surface.split())
    keep |= {w for w in re.split(r"\s+", PUNCT_RE.sub(" ", text)) if w.lower() in NEVER_TOUCH_ROMAN or DIGIT_RE.match(w)}
    return keep


def add_noise(text, level, seed):
    """Level 1: one swap. Level 2: one swap plus one ASR-like join of two unprotected neighbours. Returns the new text or None."""
    keep = protected_tokens(text)
    words = text.split()
    cands = [i for i, w in enumerate(words) if w.strip("?؟") not in keep and w.lower().strip("?؟") in NOISE_SWAPS]
    if not cands:
        return None
    rng = random.Random(seed)
    i = rng.choice(cands)
    core = words[i].strip("?")
    words[i] = NOISE_SWAPS[core.lower()] + ("?" if words[i].endswith("?") else "")
    if level >= 2:
        for k in range(len(words) - 1):
            a, b = words[k], words[k + 1]
            if a not in keep and b not in keep and a.isalpha() and b.isalpha() and a.islower() and b.islower() and a != b:
                words[k:k + 2] = [a + b]
                break
        else:
            return None
    new = " ".join(words)
    return new if new != text else None


# ---------------------------------------------------------------- split rules (compositional hold-outs)
HELD_CONSTRUCTIONS = {"g05": "code-mixed pay (give)", "r09": "code-mixed pay (receive)", "p12": "code-mixed pay (obligation)",
                      "r07": "collection framing: wasool hua", "t05": "collection framing: wasooli karni hai",
                      "g13": "amount-first word order (give)", "r17": "amount-first word order (receive)", "p13": "amount-first word order (pay)",
                      "t10": "noun obligation: baqaya", "p11": "noun obligation: mujh par baqaya"}
HELD_SCRIPT = "deva"


def split_of(row):
    reasons = []
    cid = row["_cid"]
    if cid in HELD_CONSTRUCTIONS:
        reasons.append("construction")
    if row["polarity"] == "NEG" and row["act"] == "QUESTION":
        reasons.append("composition:NEG+QUESTION")
    if row["script"] == HELD_SCRIPT:
        reasons.append("script")
    return ("REGRESSION_ONLY", "+".join(reasons)) if reasons else ("DEV_ONLY", "")


# ---------------------------------------------------------------- generation


def script_plan(i, n):
    """Which scripts a construction's n single rows use: always Roman first; the others rotate so each script is covered."""
    alt = ["urdu", "deva", "roman"][i % 3]
    plan = ["roman", alt, "roman", "urdu", "deva"]
    return plan[:n]


LEAN_ONE = {"r10", "r15", "r18", "r20", "r21", "r19"}                         # RECEIVE has the most constructions: one row each, so IN and OUT stay level
THREE_ROWS = {"ng01", "ng02", "nr01", "nr02", "nt01", "np01"}                  # negation is a stress class: one more row each


def rows_wanted(cid):
    if cid in LEAN_ONE:
        return 1
    if cid in THREE_ROWS or CONS[cid][1] == "AMBIGUOUS_SIDE":
        return 3
    return 2


def generate():
    rows = []
    used = set()
    pair_n = 0

    def push(row):
        if row["text"] in used:
            return False
        used.add(row["text"])
        rows.append(row)
        return True

    covered = Counter()
    # 1. pairs first: one instance = two rows with the same name, amount and variant
    for kind, a, b, relation, count in PAIRS:
        for k in range(count):
            script = ("roman", "roman", "urdu", "deva")[k % 4] if count > 2 else ("roman", "urdu")[k % 2]
            for attempt in range(40):
                seed = stable_int(kind, k, attempt)
                name_i, amt_i, vseed, form = seed % len(NAMES), (seed >> 8) % len(AMOUNTS), (seed >> 16) % 12, (seed >> 24) % 4
                if "A" not in CONS[a][3].split() and "A" not in CONS[b][3].split():
                    form = 0
                try:
                    ra = make_row(a, script, name_i, amt_i, vseed, form)
                    rb = make_row(b, script, name_i, amt_i, vseed, form)
                except GrammarError:
                    raise
                if ra["text"] in used or rb["text"] in used or ra["text"] == rb["text"]:
                    continue
                pair_n += 1
                pid = f"PR-{pair_n:03d}"
                check_pair(kind, relation, ra, rb)
                for role, rr in (("A", ra), ("B", rb)):
                    rr["pair_id"], rr["pair_kind"], rr["pair_role"] = pid, f"{kind}:{relation}", role
                    push(rr)
                    covered[rr["_cid"]] += 1
                break
            else:
                raise GrammarError(f"no distinct sentences for pair {kind}")
    # 2. every construction gets rows until it has at least its plan (pair rows count)
    for i, cid in enumerate(CONS):
        plan = script_plan(i, rows_wanted(cid))
        if CONS[cid][1] in NOUN_ONLY_FRAMES:   # account questions: one row each, the script rotates
            plan = [("roman", "urdu", "roman", "deva")[i % 4]]
        have = covered[cid]
        for k in range(have, len(plan)):
            for attempt in range(40):
                seed = stable_int(cid, k, attempt)
                name_i, amt_i, vseed, form = seed % len(NAMES), (seed >> 8) % len(AMOUNTS), (seed >> 16) % 12, (seed >> 24) % 4
                row = make_row(cid, plan[k], name_i, amt_i, vseed, form)
                if push(row):
                    covered[cid] += 1
                    break
    # 3. the noise layer: a separate row for about one in nine clean Roman rows, never touching protected tokens
    noisy = []
    clean_roman = [r for r in rows if r["script"] == "roman"]
    for j, r in enumerate(clean_roman):
        if stable_int("noise", r["text"]) % 3 != 0:
            continue
        level = 1 + (stable_int("level", r["text"]) % 2)
        new = add_noise(r["text"], level, stable_int("n", r["text"]))
        if new and new not in used:
            n = dict(r)
            n["text"], n["noise_level"], n["noise_parent"], n["pair_id"], n["pair_kind"], n["pair_role"] = new, str(level), r["text"], "", "", ""
            n["grammar_path"] = r["grammar_path"]
            used.add(new)
            noisy.append(n)
    rows += noisy
    # 4. split, ids
    for r in rows:
        r["split"], reason = split_of(r)
        r["_split_reason"] = reason
    held_pairs = {r["pair_id"] for r in rows if r["pair_id"] and r["split"] == "REGRESSION_ONLY"}
    held_text = {r["text"] for r in rows if r["split"] == "REGRESSION_ONLY"}
    for r in rows:  # a pair, and a noisy copy, stay on the same side as their mates
        if r["split"] == "DEV_ONLY" and (r["pair_id"] in held_pairs or r["noise_parent"] in held_text):
            r["split"], r["_split_reason"] = "REGRESSION_ONLY", "pair_mate"
    rows.sort(key=lambda r: (r["frame"], r["polarity"], r["_cid"], r["script"], r["noise_level"], r["text"]))
    text_to_id = {}
    for n, r in enumerate(rows, 1):
        r["id"] = f"DP-{n:04d}"
        text_to_id[r["text"]] = r["id"]
    for r in rows:
        if r["noise_parent"]:
            r["noise_parent"] = text_to_id[r["noise_parent"]]
    return rows


def check_pair(kind, relation, ra, rb):
    """Both rows of a pair, read by the independent reader: opposite (or equal) meaning, and the words really differ little."""
    ma, mb = surface_read(ra["text"]), surface_read(rb["text"])
    if relation == "CONTRAST":
        opposite_side = ma.direction and mb.direction and ma.direction != mb.direction and ma.polarity == mb.polarity
        negation_only = ma.polarity != mb.polarity and ma.frame == mb.frame
        if not (opposite_side or negation_only):
            raise GrammarError(f"pair {kind}: not opposite: {ra['text']} / {rb['text']}")
    else:
        if ma.frame != mb.frame or ma.polarity != mb.polarity:
            raise GrammarError(f"pair {kind}: not the same meaning: {ra['text']} / {rb['text']}")


def word_diff(a, b):
    wa, wb = a.replace("؟", "").replace("?", "").split(), b.replace("؟", "").replace("?", "").split()
    sa, sb = Counter(wa), Counter(wb)
    return sum(((sa - sb) + (sb - sa)).values())


# The ONE place this rule is written (BC-1452). The master plan (section 5), the exam spec and the bake-off pack point here; none restates it.
DATA_USE_RULE = ("# DATA-USE RULE: DEV and REGRESSION use only; never in the sealed exam; usable as TRAINING only for rows whose split is DEV_ONLY and "
                 "whose review_status is REVIEWED by a person, never REGRESSION_ONLY, and subject to the Anthropic Support ruling of 2 Dec 2026 "
                 "recorded in docs/master-plan-v2-18dec2026.md section 5.")


def render_tsv(rows):
    head = [
        DATA_USE_RULE,
        "# Code-made by scripts/experiments/v2_exam/gen_direction_pairs.py (" + GENERATOR_VERSION + "); nothing here was written by an AI service.",
        "# Every name and amount is invented. review_status PENDING_HUMAN: no row has been read by a person. needs_native_reader=yes: Urdu-script and Devanagari rows wait for a native reader.",
        "# direction: OUT = money leaves the shop (I pay X), IN = money comes to the shop, NONE = an account question, UNRESOLVED = the words do not say.",
        "# pair_kind NAME:CONTRAST rows differ by the role words only (A and B mean the opposite); NAME:PARAPHRASE rows mean the same in other words. noise_level 0 = clean; 1 and 2 = optional spelling / ASR-like layer (parent in noise_parent).",
        "# label_hint is the existing meaning in docs/hudhud-label-map.tsv a frame would read as ('-' = none exists); action_hint is a suggestion for the exam author, not a gold label.",
    ]
    lines = ["\t".join(COLUMNS)]
    for r in rows:
        lines.append("\t".join(r[c] for c in COLUMNS))
    return "\n".join(head + lines) + "\n"


def render_manifest(rows):
    by = lambda f: [r for r in rows if f(r)]
    L = ["dimension\tvalue\tsplit\trows\trule"]
    for cid, why in HELD_CONSTRUCTIONS.items():
        n = len(by(lambda r, cid=cid: r["_cid"] == cid))
        L.append(f"construction\t{cid} ({why})\tREGRESSION_ONLY\t{n}\twhole construction held out: no DEV_ONLY row uses it")
    n = len(by(lambda r: r["polarity"] == "NEG" and r["act"] == "QUESTION"))
    L.append(f"composition\tNEG + QUESTION\tREGRESSION_ONLY\t{n}\tnegation and question each appear alone in DEV_ONLY, never together")
    n = len(by(lambda r: r["script"] == HELD_SCRIPT))
    L.append(f"script\tDevanagari\tREGRESSION_ONLY\t{n}\twhole script held out; Roman and Urdu script are DEV_ONLY unless a rule above applies")
    n = len(by(lambda r: r["_split_reason"] == "pair_mate"))
    L.append(f"propagation\tmates of a held-out pair or of a noisy copy\tREGRESSION_ONLY\t{n}\ta pair, and a noisy copy, always stay on the same side as the row they belong to")
    L.append(f"total\tDEV_ONLY\tDEV_ONLY\t{len(by(lambda r: r['split'] == 'DEV_ONLY'))}\tfor tuning thresholds and reading errors (rule for training: the header of direction_pairs_dev.tsv; never sealed)")
    L.append(f"total\tREGRESSION_ONLY\tREGRESSION_ONLY\t{len(by(lambda r: r['split'] == 'REGRESSION_ONLY'))}\tfrozen: read after a candidate is fixed, never used to tune")
    n_stress = len(by(lambda r: r["polarity"] == "NEG" or r["frame"] == "AMBIGUOUS_SIDE"))
    n_pairs = len(by(lambda r: r["pair_id"]))
    L.append(f"share\tnegation or ambiguity rows\tall\t{n_stress}\t{100 * n_stress / len(rows):.1f} percent of {len(rows)}")
    L.append(f"share\trows in a minimal or paraphrase pair\tall\t{n_pairs}\t{100 * n_pairs / len(rows):.1f} percent of {len(rows)}")
    return "\n".join(L) + "\n"


def main():
    rows = generate()
    tsv, man = render_tsv(rows), render_manifest(rows)
    if "--check" in sys.argv:
        stale = [p.name for p, t in ((OUT, tsv), (MANIFEST, man)) if not p.exists() or p.read_text(encoding="utf-8") != t]
        if stale:
            print("stale, run gen_direction_pairs.py: " + ", ".join(stale))
            return 1
        print(f"direction pairs current: {len(rows)} rows")
        return 0
    OUT.write_text(tsv, encoding="utf-8")
    MANIFEST.write_text(man, encoding="utf-8")
    frames = Counter(r["frame"] for r in rows)
    dirs = Counter(r["direction"] for r in rows)
    print(f"wrote {OUT.name}: {len(rows)} rows; frames {dict(frames)}; directions {dict(dirs)}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
