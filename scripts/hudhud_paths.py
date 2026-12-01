#!/usr/bin/env python3
"""ONE refusal rule for paths that may hold a protected set (the sealed Test A, the reserve R): 1 Dec 2026, security audit fix 5.

    protected_path_problem(path, root=None) -> None | a short reason (never the path, never a cell)

Used by hudhud_cycle.py (the gate's --additions), hudhud_pairs.py (--in, --additions, --rules), hudhud_token_report.py (every
input and output path) and hudhud_manifest.py (data file names). It is applied ONLY to the DATA paths those tools read or write,
never to a tool's own source: the repository's scripts/ and docs/ are not data.

What is refused: a path whose components, as given, after `..` and symlinks are resolved (realpath), or as a symlink's own target
(read even when it dangles), contain one of

  sealed      substring: Sealed, SEALED, unsealed, sealed_v2, Sealed_TestA (the old rule, kept)
  reserve     substring: RESERVE, reserved, test-a-reserve (the old rule, kept)
  situations  substring: the documented file name test-a-situations-50.tsv (its own words must never pass)
  test-a      the words "test" and "a" as one name with up to three separators that are neither letters nor digits (any
              dash, U+2010-2015, `_ . + ~ ( )`, a space): test-a, test_a, Test A, test.a, TestA, `test – a`, test__a, test(a),
              at a word edge on both sides (so Test_A/, testa_rows.tsv and test-a-situations-50.tsv are refused, while
              test_hudhud_cycle.py, test_additions.tsv, latest_actions.tsv, contest-amounts.tsv and androidTest are not)
  Urdu/Hindi  the same words in Urdu and Hindi as substrings (NATIVE_WORDS: سیلڈ, सील्ड, ریزرو, रिज़र्व/रिजर्व, سیچویشن, حالات)
  8.3 names   a Windows short name whose stem is (or ends with) the first 4-6 letters of a word: RESERV~1, SITUAT~1,
              SEALED~1, TEST-A~1, UNSEAL~1

after each component is normalised for the MATCH only (the path itself is never changed or printed):
  NFKC (full-width and other compatibility forms), every format character (Cf: zero-width space/joiner/non-joiner, word joiner,
  BOM, soft hyphen, bidi marks) and every combining mark (Mn, after NFD) removed, casefold, the common Cyrillic, Greek and
  small-capital, Cherokee, Armenian and Latin-extended (ɛ, ɑ, ł, ø, ...) look-alikes mapped to Latin, and the confusable families {l, I, i, 1, |, dotless i} -> l and {o, 0} -> o
  (so seaIed with a capital i, sea1ed and the Cyrillic "sеаled" all read as sealed).

WHAT A NAME CHECK CANNOT SEE (review L3, 1 Dec 2026; a person's care, never this rule, covers these): a HARD LINK to a protected
file under an innocent name (it has no target to read: the same inode, two names); a file descriptor or pipe (/dev/fd/N,
/proc/self/fd/N, process substitution `<(cat ...)`), whose name says nothing of its source; a renamed or copied file (rows.tsv
holding the sealed rows); a path through a bind mount or a network share named otherwise; and a spelling of the words in a
script or with a look-alike not listed here. The leak checks on the CONTENT (the gate's exact and near checks against --sealed
and --reserve) are what catch those rows; this rule only stops the obvious path.

One exception, for the repository's own documentation and source: a path that resolves inside the repository's docs/ or scripts/
folder and ends in .md or .py is not refused for the test-a word alone (docs/test-a-quota-and-evaluator-30nov2026.md is a
document, not a data file); the other three words still refuse it.
"""
import os
import re
import unicodedata
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent

# Look-alikes of Latin letters (after casefold, so lower case only): Cyrillic, Greek, IPA small capitals.
_LOOKALIKES = {
    "а": "a", "е": "e", "ё": "e", "о": "o", "р": "p", "с": "c", "ѕ": "s", "і": "i", "ї": "i", "ј": "j", "ԁ": "d",
    "х": "x", "у": "y", "к": "k", "т": "t", "ӏ": "l", "ѵ": "v", "ԛ": "q", "ԝ": "w", "һ": "h", "ɩ": "i", "ʟ": "l",
    "α": "a", "ε": "e", "ο": "o", "ρ": "p", "τ": "t", "ι": "i", "κ": "k", "ν": "v", "υ": "u", "χ": "x", "ϲ": "c",
    "ᴀ": "a", "ᴅ": "d", "ᴇ": "e", "ɪ": "i", "ᴏ": "o", "ʀ": "r", "ꜱ": "s", "ᴛ": "t", "ᴜ": "u", "ᴠ": "v", "ɴ": "n",
    # review L3 (1 Dec 2026): more small capitals, Greek, Armenian and the common Latin-extended look-alikes (epsilon, alpha,
    # script g, barred and hooked letters: NFKC and NFD leave these, so they were read as other letters)
    "ʙ": "b", "ᴄ": "c", "ꜰ": "f", "ɢ": "g", "ʜ": "h", "ᴊ": "j", "ᴋ": "k", "ᴍ": "m", "ᴘ": "p", "ᴡ": "w", "ʏ": "y", "ᴢ": "z",
    "η": "n", "ϳ": "j", "օ": "o", "ս": "u", "հ": "h", "ո": "n", "ց": "g", "զ": "q",
    "ɛ": "e", "ǝ": "e", "ə": "e", "ɘ": "e", "ɇ": "e", "ɑ": "a", "ɐ": "a", "ɒ": "a", "ⱥ": "a", "ƀ": "b", "ɓ": "b",
    "ƈ": "c", "ȼ": "c", "ɕ": "c", "ɔ": "c", "đ": "d", "ɗ": "d", "ɖ": "d", "ɡ": "g", "ħ": "h", "ɦ": "h", "ɨ": "i", "ȷ": "j",
    "ɉ": "j", "ƙ": "k", "ł": "l", "ƚ": "l", "ɫ": "l", "ɭ": "l", "ɱ": "m", "ɲ": "n", "ɳ": "n", "ƞ": "n", "ŋ": "n",
    "ø": "o", "ɵ": "o", "ƥ": "p", "ʠ": "q", "ɋ": "q", "ɾ": "r", "ɼ": "r", "ɽ": "r", "ʂ": "s", "ȿ": "s", "ŧ": "t",
    "ƭ": "t", "ʈ": "t", "ʉ": "u", "ʋ": "v", "ʌ": "v", "ⱳ": "w", "ƴ": "y", "ɏ": "y", "ƶ": "z", "ȥ": "z", "ʐ": "z",
    # the Arabic-script letters the Urdu spellings below are written with in other keyboards
    "ي": "ی", "ى": "ی", "ك": "ک", "ه": "ہ",
}
# Cherokee capitals that look like Latin letters (casefold turns the small Cherokee letters INTO these capitals; the small ones,
# U+AB70.., are mapped too in case a text skips casefold). Review L3, 1 Dec 2026.
_CHEROKEE = {"Ꭰ": "d", "Ꭱ": "r", "Ꭲ": "t", "Ꭵ": "i", "Ꭹ": "y", "Ꭺ": "a", "Ꭻ": "j", "Ꭼ": "e", "Ꮃ": "w", "Ꮇ": "m", "Ꮋ": "h",
             "Ꮐ": "g", "Ꮒ": "h", "Ꮓ": "z", "Ꮟ": "b", "Ꮢ": "r", "Ꮤ": "w", "Ꮥ": "s", "Ꮩ": "v", "Ꮪ": "s", "Ꮮ": "l", "Ꮯ": "c",
             "Ꮲ": "p", "Ꮶ": "k", "Ᏼ": "b"}
_LOOKALIKES.update(_CHEROKEE)
_LOOKALIKES.update({chr(ord(c) - 0x13A0 + 0xAB70): v for c, v in _CHEROKEE.items() if ord(c) < 0x13F0})
# The confusable families, for the match of the three words only: {l, i, 1, |, dotless i, ...} -> l, {o, 0} -> o.
_FAMILIES = {"i": "l", "1": "l", "|": "l", "ı": "l", "ǀ": "l", "ℓ": "l", "!": "l", "0": "o"}
_PLAIN = str.maketrans(_LOOKALIKES)
_FOLDED = str.maketrans({**_LOOKALIKES, **{k: (_FAMILIES.get(v, v)) for k, v in _LOOKALIKES.items()}, **_FAMILIES})
WORDS = ("sealed", "reserve", "situations")
# The same words in Urdu and Hindi (review L3, 1 Dec 2026), refused as substrings after the same normalisation (the Devanagari
# nukta and virama are combining marks and are dropped, so रिज़र्व and रिजर्व are one). Urdu "حالات" (conditions, situations)
# is refused too: no path of the repository (git ls-files) carries it.
NATIVE_WORDS = (("sealed", "سیلڈ"), ("sealed", "सील्ड"), ("reserve", "ریزرو"), ("reserve", "रिज़र्व"), ("reserve", "रिजर्व"),
                ("situations", "سیچویشن"), ("situations", "حالات"))
# test-a: "test" and "a" as one name, at a word edge on both sides (letters only count as a word's inside), with up to three
# separators that are neither letters nor digits of any script between them (review L3: `test – a`, `test__a`, `test(a)`,
# U+2010-2015 dashes, `+ ~ ( )`).
_TESTA = re.compile(r"(?<![a-z])test(?:[^\w]|_){0,3}a(?![a-z])")
# A Windows 8.3 short name (`RESERV~1`, `SITUAT~1`, `SEALED~1`, `TEST-A~1`): the long name cut to six letters, `~` and a number.
_SHORT = re.compile(r"^(?P<stem>[^~]{1,8})~\d+(?:\.[^.]*)?$")
_SHORT_WORDS = WORDS + ("testa",)


def _plain(text):
    """NFKC, no format characters (Cf) or combining marks (Mn, Me, after NFD), NFKC again, casefold, look-alikes mapped."""
    t = unicodedata.normalize("NFD", unicodedata.normalize("NFKC", text))
    t = "".join(c for c in t if unicodedata.category(c) not in ("Cf", "Mn", "Me"))
    return unicodedata.normalize("NFKC", t).casefold().translate(_PLAIN)


def skeleton(text):
    """[text] as the three words are compared: _plain, then the confusable families (l/I/i/1, o/0) folded."""
    return _plain(text).translate(_FOLDED)


_WORD_SKELETONS = tuple((w, skeleton(w)) for w in WORDS) + tuple((w, skeleton(n)) for w, n in NATIVE_WORDS)
_SHORT_SKELETONS = tuple(skeleton(w) for w in _SHORT_WORDS)


def _short_name_hit(part):
    """'short name' when [part] is an 8.3 short name whose stem is, or ends with, the first 4-6 letters of a protected word
    (RESERV~1, SITUAT~1, SEALED~1, TEST-A~1, UNSEAL~1); None otherwise. Only a component with `~<digits>` is judged."""
    m = _SHORT.match(_plain(part))
    if not m:
        return None
    stem = re.sub(r"[^\w]|_", "", skeleton(m.group("stem")))
    for sk in _SHORT_SKELETONS:
        for n in range(4, len(stem) + 1):
            if sk.startswith(stem[-n:]):
                return "short name"
    return None


def component_hit(part):
    """The protected word one path component carries ('sealed', 'reserve', 'situations', 'test-a', or 'short name' for an 8.3
    short name of one), or None."""
    s = skeleton(part)
    for word, sk in _WORD_SKELETONS:
        if sk in s:
            return word
    if _TESTA.search(_plain(part)):
        return "test-a"
    return _short_name_hit(part)


def _candidates(path):
    """The forms of [path] whose components are read: as given, absolute, realpath, and each symlink's own target."""
    p = Path(os.path.expanduser(str(path)))
    out = [p]
    try:
        out.append(Path(os.path.abspath(p)))
        out.append(Path(os.path.realpath(p)))
        # every symlink along the way (a folder link or the file itself), its target as written and resolved
        cur = Path(os.path.abspath(p))
        seen = 0
        for anc in [cur] + list(cur.parents):
            if os.path.islink(anc) and seen < 40:
                seen += 1
                target = os.readlink(anc)
                out.append(Path(target))
                out.append(Path(os.path.realpath(os.path.join(os.path.dirname(str(anc)), target))))
    except (OSError, RuntimeError, ValueError):
        pass
    return out


def _is_repo_doc_or_source(path):
    try:
        real = Path(os.path.realpath(os.path.expanduser(str(path))))
    except (OSError, ValueError):
        return False
    return real.suffix in (".md", ".py") and any(real.parent == ROOT / d or ROOT / d in real.parents for d in ("docs", "scripts"))


def protected_path_problem(path, root=None):
    """None when [path] may be read or written as data; else a short reason that names the protected word, never the path.
    [root]: a folder whose own components are not judged (the repository's location is not data); default none."""
    doc = _is_repo_doc_or_source(path)
    base = None
    if root is not None:
        try:
            base = Path(os.path.realpath(root))
        except (OSError, ValueError):
            base = None
    for cand in _candidates(path):
        parts = cand.parts
        if base is not None and cand.is_absolute():
            try:
                parts = cand.relative_to(base).parts
            except ValueError:
                pass
        for part in parts:
            hit = component_hit(part)
            if hit and not (hit in ("test-a", "short name") and doc):
                return f"a path component names a protected set ({hit}; sealed, reserve, situations and test-a are refused)"
    return None
