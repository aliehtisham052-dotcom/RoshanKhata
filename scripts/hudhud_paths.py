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
  test-a      the words "test" and "a" as one name: test-a, test_a, Test A, test.a, TestA, at a word edge on both sides
              (so Test_A/, testa_rows.tsv and test-a-situations-50.tsv are refused, while test_hudhud_cycle.py, test_additions.tsv,
              latest_actions.tsv and contest-amounts.tsv are not)

after each component is normalised for the MATCH only (the path itself is never changed or printed):
  NFKC (full-width and other compatibility forms), every format character (Cf: zero-width space/joiner/non-joiner, word joiner,
  BOM, soft hyphen, bidi marks) and every combining mark (Mn, after NFD) removed, casefold, the common Cyrillic, Greek and
  small-capital look-alikes mapped to Latin, and the confusable families {l, I, i, 1, |, dotless i} -> l and {o, 0} -> o
  (so seaIed with a capital i, sea1ed and the Cyrillic "sеаled" all read as sealed).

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
}
# The confusable families, for the match of the three words only: {l, i, 1, |, dotless i, ...} -> l, {o, 0} -> o.
_FAMILIES = {"i": "l", "1": "l", "|": "l", "ı": "l", "ǀ": "l", "ℓ": "l", "!": "l", "0": "o"}
_PLAIN = str.maketrans(_LOOKALIKES)
_FOLDED = str.maketrans({**_LOOKALIKES, **{k: (_FAMILIES.get(v, v)) for k, v in _LOOKALIKES.items()}, **_FAMILIES})
WORDS = ("sealed", "reserve", "situations")
# test-a: "test" and "a" as one name, at a word edge on both sides (letters only count as a word's inside).
_TESTA = re.compile(r"(?<![a-z])test[-_. ]?a(?![a-z])")


def _plain(text):
    """NFKC, no format characters (Cf) or combining marks (Mn, Me, after NFD), NFKC again, casefold, look-alikes mapped."""
    t = unicodedata.normalize("NFD", unicodedata.normalize("NFKC", text))
    t = "".join(c for c in t if unicodedata.category(c) not in ("Cf", "Mn", "Me"))
    return unicodedata.normalize("NFKC", t).casefold().translate(_PLAIN)


def skeleton(text):
    """[text] as the three words are compared: _plain, then the confusable families (l/I/i/1, o/0) folded."""
    return _plain(text).translate(_FOLDED)


_WORD_SKELETONS = tuple((w, skeleton(w)) for w in WORDS)


def component_hit(part):
    """The protected word one path component carries ('sealed', 'reserve', 'situations', 'test-a'), or None."""
    s = skeleton(part)
    for word, sk in _WORD_SKELETONS:
        if sk in s:
            return word
    if _TESTA.search(_plain(part)):
        return "test-a"
    return None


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
            if hit and not (hit == "test-a" and doc):
                return f"a path component names a protected set ({hit}; sealed, reserve, situations and test-a are refused)"
    return None
