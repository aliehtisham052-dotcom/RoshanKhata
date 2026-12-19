"""A small, deterministic reader of spoken amounts (BC-1453). Python standard library only.

A derived value is compared by VALUE, not by spelling: the slot amount:5000 is a mention of a sentence that says "5000", "5,000",
"5k", "paanch hazar", "پانچ ہزار", "पाँच हज़ार" or "five thousand". A number the sentence does not say is still not a mention.

Reads: digits (any script, commas, a decimal point, a k suffix), Roman Urdu / Hindi, Urdu script, Devanagari and English number words
(ek..nau, das..99, sau, hazar, lakh, crore, saadhe X, dhai, derh, sawa, paune, aadha; one..ninety, hundred, thousand, million).
It never guesses: a token it does not know ends the number. Known limit: a word that is also a number (do, sath) is read as the number.
"""
import re
import unicodedata
from fractions import Fraction

_DIGITS = {c: str(i) for s in ("٠١٢٣٤٥٦٧٨٩", "۰۱۲۳۴۵۶۷۸۹", "०१२३४५६७८९") for i, c in enumerate(s)}
_STRIP = dict.fromkeys(list(range(0x064B, 0x0653)) + [0x0670, 0x093C, 0x0901, 0x0902, 0x200C, 0x200D, 0x200F, 0x200E])
_URDU_FIX = {"ي": "ی", "ك": "ک", "ى": "ی", "ە": "ہ"}

# value -> spellings. Roman spellings are compared after _roman_key (lower case, doubled letters collapsed).
SMALL = {
    1: "ek|एक|ایک", 2: "do|दो|دو", 3: "teen|tin|तीन|تین", 4: "char|चार|چار", 5: "paanch|panch|पांच|पाँच|پانچ", 6: "chhe|che|chah|chha|छह|छः|छे|چھ",
    7: "saat|सात|سات", 8: "aath|आठ|آٹھ", 9: "nau|नौ|نو", 10: "das|दस|دس", 11: "gyarah|gyara|ग्यारह|گیارہ", 12: "barah|बारह|بارہ",
    13: "terah|तेरह|تیرہ", 14: "chaudah|चौदह|چودہ", 15: "pandrah|pandra|पंद्रह|पन्द्रह|پندرہ", 16: "solah|सोलह|سولہ", 17: "satrah|सत्रह|سترہ",
    18: "atharah|अठारह|اٹھارہ", 19: "unnees|unnis|उन्नीस|انیس", 20: "bees|bis|बीस|بیس", 21: "ikkees|ikkis|इक्कीस|اکیس",
    22: "baees|baais|बाईस|بائیس", 23: "teis|tees3|teyees|तेईस|تئیس", 24: "chaubees|चौबीस|چوبیس", 25: "pachees|pachchees|pachis|पच्चीस|پچیس",
    26: "chhabbees|chhabbis|छब्बीस|چھبیس", 27: "sattaees|sattais|सत्ताईस|ستائیس", 28: "atthaees|athais|अट्ठाईस|اٹھائیس",
    29: "untees|unattees|unatis|उनतीस|انتیس", 30: "tees|tis|तीस|تیس", 31: "iktees|ikattees|इकतीस|اکتیس", 32: "battees|battis|बत्तीस|بتیس",
    33: "taintees|tentees|तैंतीस|تینتیس", 34: "chauntees|चौंतीस|چونتیس", 35: "paintees|pantees|पैंतीस|پینتیس", 36: "chhattees|chhattis|छत्तीस|چھتیس",
    37: "saintees|sentees|सैंतीस|سینتیس", 38: "adtees|artees|अड़तीस|اڑتیس", 39: "untaalees|untalis|उनतालीस|انتالیس",
    40: "chaalees|chalis|चालीस|چالیس", 41: "iktaalees|iktalis|इकतालीस|اکتالیس", 42: "bayaalees|byalis|बयालीस|بیالیس",
    43: "taintaalees|tentalis|तैंतालीस|تینتالیس", 44: "chauvaalees|chawalis|चौवालीस|चौंतालीस|چوالیس", 45: "paintaalees|pentalis|पैंतालीस|پینتالیس",
    46: "chhiyaalees|chiyalis|छियालीस|چھیالیس", 47: "saintaalees|sentalis|सैंतालीस|سینتالیس", 48: "adtaalees|artalis|अड़तालीस|اڑتالیس",
    49: "unchaas|unanchas|उनचास|انچاس", 50: "pachaas|pachas|पचास|پچاس", 51: "ikyaavan|ikawan|इक्यावन|اکاون", 52: "baavan|bawan|बावन|باون",
    53: "tirpan|tirepan|तिरपन|ترپن", 54: "chauvan|chauwan|chawan|चौवन|چون", 55: "pachpan|पचपन|پچپن", 56: "chhappan|छप्पन|چھپن",
    57: "sattaavan|satawan|सत्तावन|ستاون", 58: "atthaavan|athawan|अट्ठावन|اٹھاون", 59: "unsath|unsat3|उनसठ|انسٹھ", 60: "saath3|साठ|ساٹھ",
    61: "iksath|eksath|इकसठ|اکسٹھ", 62: "baasath|basath|बासठ|باسٹھ", 63: "tirsath|tresath|तिरसठ|تریسٹھ", 64: "chaunsath|चौंसठ|چونسٹھ",
    65: "painsath|paintsath|पैंसठ|پینسٹھ", 66: "chhiyaasath|chiyasath|छियासठ|چھیاسٹھ", 67: "sarsath|sadsath|सड़सठ|سڑسٹھ", 68: "adsath|अड़सठ|اڑسٹھ",
    69: "unhattar|उनहत्तर|انہتر", 70: "sattar|satar|सत्तर|ستر", 71: "ikhattar|इकहत्तर|اکہتر", 72: "bahattar|बहत्तर|بہتر", 73: "tihattar|तिहत्तर|تہتر",
    74: "chauhattar|चौहत्तर|چوہتر", 75: "pachhattar|pachattar|पचहत्तर|پچھتر", 76: "chhihattar|chihattar|छिहत्तर|چھہتر",
    77: "satattar|sathattar|सतहत्तर|ستتر", 78: "athhattar|athattar|अठहत्तर|اٹھہتر", 79: "unyaasi|unaasi|unasi|उनासी|اناسی", 80: "assi|asi|अस्सी|اسی",
    81: "ikyaasi|इक्यासी|اکیاسی", 82: "bayaasi|बयासी|بیاسی", 83: "tiraasi|तिरासी|تراسی", 84: "chauraasi|चौरासी|چوراسی", 85: "pachaasi|पचासी|پچاسی",
    86: "chhiyaasi|छियासी|چھیاسی", 87: "sattaasi|सत्तासी|ستاسی", 88: "atthaasi|अट्ठासी|اٹھاسی", 89: "navaasi|nawasi|नवासी|نواسی",
    90: "nabbe|navve|नब्बे|نوے", 91: "ikyaanve|इक्यानवे|اکانوے", 92: "baanve|बानवे|بانوے", 93: "tiraanve|तिरानवे|ترانوے",
    94: "chauraanve|चौरानवे|چورانوے", 95: "pachaanve|पचानवे|پچانوے", 96: "chhiyaanve|छियानवे|چھیانوے", 97: "sattaanve|सत्तानवे|ستانوے",
    98: "atthaanve|अट्ठानवे|اٹھانوے", 99: "ninyaanve|ninanwe|निन्यानवे|ننانوے",
}
# "tees3", "unsat3", "saath3" are placeholders that are dropped below: Roman 23 and 60 would collide with 30 and with the word "with".
MULTIPLIER = {"sau": 100, "sao": 100, "सौ": 100, "سو": 100,
              "hazar": 1000, "hajar": 1000, "हज़ार": 1000, "हजार": 1000, "ہزار": 1000,
              "lakh": 10**5, "lac": 10**5, "lakhs": 10**5, "लाख": 10**5, "لاکھ": 10**5,
              "crore": 10**7, "karor": 10**7, "karod": 10**7, "crores": 10**7, "करोड़": 10**7, "करोड": 10**7, "کروڑ": 10**7}
# a fraction word: (value added to the next small number, or value alone when no number follows)
FRACTION = {"saadhe": (Fraction(1, 2), None), "sadhe": (Fraction(1, 2), None), "saarhe": (Fraction(1, 2), None), "sarhe": (Fraction(1, 2), None),
            "साढे": (Fraction(1, 2), None), "ساڑھے": (Fraction(1, 2), None),
            "sawa": (Fraction(1, 4), Fraction(5, 4)), "sava": (Fraction(1, 4), Fraction(5, 4)), "सवा": (Fraction(1, 4), Fraction(5, 4)),
            "سوا": (Fraction(1, 4), Fraction(5, 4)),
            "paune": (Fraction(-1, 4), None), "paune ": (Fraction(-1, 4), None), "pone": (Fraction(-1, 4), None), "पौने": (Fraction(-1, 4), None),
            "پونے": (Fraction(-1, 4), None)}
WHOLE_FRACTION = {"dhai": Fraction(5, 2), "dhaai": Fraction(5, 2), "ढाई": Fraction(5, 2), "ڈھائی": Fraction(5, 2),
                  "derh": Fraction(3, 2), "dedh": Fraction(3, 2), "डेढ": Fraction(3, 2), "ڈیڑھ": Fraction(3, 2),
                  "aadha": Fraction(1, 2), "adha": Fraction(1, 2), "आधा": Fraction(1, 2), "آدھا": Fraction(1, 2)}
ENGLISH_UNITS = {"one": 1, "two": 2, "three": 3, "four": 4, "five": 5, "six": 6, "seven": 7, "eight": 8, "nine": 9, "ten": 10, "eleven": 11,
                 "twelve": 12, "thirteen": 13, "fourteen": 14, "fifteen": 15, "sixteen": 16, "seventeen": 17, "eighteen": 18, "nineteen": 19}
ENGLISH_TENS = {"twenty": 20, "thirty": 30, "forty": 40, "fifty": 50, "sixty": 60, "seventy": 70, "eighty": 80, "ninety": 90}
ENGLISH_MULT = {"hundred": 100, "thousand": 1000, "million": 10**6}


def _fold(word):
    w = unicodedata.normalize("NFC", word).casefold()
    w = "".join(_URDU_FIX.get(c, c) for c in w)
    return unicodedata.normalize("NFC", w.translate(_STRIP))


def _roman_key(w):
    """Roman spelling variants meet here: doubled letters collapse (aa, ee, tt ...) and a trailing h after a vowel goes."""
    return re.sub(r"(.)\1+", r"\1", w) if w.isascii() else w


def _build():
    small = {}
    for value, forms in SMALL.items():
        for f in forms.split("|"):
            if f.endswith("3") and f[:-1].isalpha():
                continue                                    # the dropped placeholders above
            small[_roman_key(_fold(f))] = value
    mult = {_roman_key(_fold(k)): v for k, v in MULTIPLIER.items()}
    frac = {_roman_key(_fold(k.strip())): v for k, v in FRACTION.items()}
    whole = {_roman_key(_fold(k)): v for k, v in WHOLE_FRACTION.items()}
    return small, mult, frac, whole


_SMALL, _MULT, _FRAC, _WHOLE = _build()
_NUMBER_RE = re.compile(r"^\d+(?:[.,]\d+)*[kK]?$")


def _tokens(text):
    """Words and numbers of a sentence: letters, marks and digits stay, everything else separates (hyphens too)."""
    t = "".join(_DIGITS.get(c, c) for c in unicodedata.normalize("NFC", text))
    out, cur = [], []
    for c in t:
        cat = unicodedata.category(c)
        if cat[0] in "LMN" or (c in ",." and cur and cur[-1].isdigit()) or ord(c) in _STRIP:
            cur.append(c)
        elif cur:
            out.append("".join(cur))
            cur = []
    if cur:
        out.append("".join(cur))
    return [w.rstrip(",.") for w in out if w.rstrip(",.")]


def _digit_value(tok):
    """'5,000' -> 5000, '2.5' -> 5/2, '5k' -> 5000, '1,00,000' -> 100000; None if it is not a plain number."""
    k = tok[-1] in "kK"
    body = tok[:-1] if k else tok
    if not re.match(r"^\d+(?:,\d+)*(?:\.\d+)?$", body) and not re.match(r"^\d+(?:\.\d+)?$", body):
        return None
    v = Fraction(body.replace(",", ""))
    return v * 1000 if k else v


def _classify(tok):
    """('num', value) | ('small', n) | ('mult', m) | ('frac', (add, alone)) | ('whole', v) | ('tens', n) | ('emult', m) | None"""
    if tok[0].isdigit():
        if _NUMBER_RE.match(tok):
            v = _digit_value(tok)
            if v is not None:
                return ("num", v)
        return None
    w = _fold(tok)
    if w in ENGLISH_UNITS:
        return ("small", ENGLISH_UNITS[w], "en")
    if w in ENGLISH_TENS:
        return ("tens", ENGLISH_TENS[w])
    if w in ENGLISH_MULT:
        return ("mult", ENGLISH_MULT[w])
    k = _roman_key(w)
    if k in _MULT:
        return ("mult", _MULT[k])
    if k in _FRAC:
        return ("frac", _FRAC[k])
    if k in _WHOLE:
        return ("whole", _WHOLE[k])
    if k in _SMALL:
        return ("small", _SMALL[k], "ur")
    return None


def _read(tokens):
    """Every number phrase in a token list: a list of (start, end, Fraction).
    total = finished thousands/lakhs/crores, group = hundreds said so far, cur = the small number being said (None = none yet)."""
    phrases, i, n = [], 0, len(tokens)
    plain = ("small", "num", "whole", "tens")
    while i < n:
        total = group = Fraction(0)
        cur, pending, prev, j, end, best = None, None, None, i, i, None
        while j < n:
            c = _classify(tokens[j])
            if c is None:
                break
            kind = c[0]
            if kind in plain and cur is not None and prev in plain and not (kind == "small" and prev == "tens" and c[2] == "en" and c[1] < 10):
                break                                       # "do teen" is two numbers, not 5
            if kind == "frac" and cur is not None and prev in plain:
                break
            if kind == "num":
                cur = c[1] + (pending or 0)
                pending = None
            elif kind == "small":
                cur = (cur or 0) + c[1] if prev == "tens" else Fraction(c[1]) + (pending or 0)
                pending = None
            elif kind == "tens" or kind == "whole":
                cur = Fraction(c[1])
            elif kind == "frac":
                nxt = _classify(tokens[j + 1]) if j + 1 < n else None
                if nxt and nxt[0] in ("small", "num"):
                    pending = c[1][0]                       # "saadhe teen": the 1/2 joins the next number
                elif c[1][1] is not None:
                    cur = c[1][1]                           # "sawa lakh"
                else:
                    break                                   # "saadhe" alone is not a number
            else:                                           # a multiplier
                if kind == "mult" and c[1] == 100:
                    group += (cur if cur is not None else Fraction(1)) * 100
                else:
                    total += (group + (cur or 0) or Fraction(1)) * c[1]
                    group = Fraction(0)
                cur = None
            prev = kind
            j += 1
            if kind != "frac" or cur is not None:
                end, best = j, total + group + (cur or 0)
        if best is not None and end > i:
            phrases.append((i, end, best))
            i = end
        else:
            i += 1
    return phrases


def numbers_in_text(text):
    """The set of numbers (Fractions) a sentence says, in digits or in words."""
    toks = _tokens(text)
    return {v for _, _, v in _read(toks)}


def parse_amount(phrase):
    """The one number a phrase says ('paanch sau' -> 500), or None if it is not exactly one number phrase."""
    toks = _tokens(phrase)
    ph = _read(toks)
    if len(ph) == 1 and ph[0][0] == 0 and ph[0][1] == len(toks):
        return ph[0][2]
    return None


def same_value_in_text(mention, text):
    """True if the mention is a number and the sentence says that same number (in any spelling)."""
    v = parse_amount(mention)
    return v is not None and v in numbers_in_text(text)
