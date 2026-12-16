#!/usr/bin/env python3
"""The Python half of Hudhud's training cycle (plan v1, "the training cycle (ten steps)", Marhala 8; 26 Nov 2026).

scripts/hudhud_cycle.sh is the one command; it calls this file for the steps that need no Java:

    python3 -I scripts/hudhud_cycle.py gate --additions F --out DIR [--next-key] [--sealed DIR] [--allow-word W ...]
        steps 3-4: the quality gate on the NEW bank sentences, then the candidate tree and bank in DIR (never the repository).
        Exit 0 ready to learn, 3 no change (nothing to learn), 1 refused (the reasons are printed and in DIR/gate.txt).
    python3 -I scripts/hudhud_cycle.py gate --leak-only --additions F --out DIR [--sealed DIR] [--reserve DIR] [--allow-word W ...]
        the LEAK CHECK ALONE, for bank and non-bank rows alike (K2 design 4b, TODO-1, test T18): columns, language, name, phone, script,
        the exact and near (3-gram, and D37's word and edit rules) checks against the held-out, owner and review sets and the --sealed
        and --reserve folders (outside the repository; ids and file:line only, never a sentence). It reads no meaning (a non-bank row's
        label is its own), builds no candidate and writes only DIR/gate-leak-only.txt. Exit 0 clean, 1 refused. A word/edit-only hit
        against a protected row with another label is REPORTED (printed), not refused (D37).
    python3 -I scripts/hudhud_cycle.py verdict --out DIR
        step 10's decision from what the Java steps wrote: SHIP (exit 0) or NO-SHIP (exit 1), every reason said; DIR/verdict.md.
    python3 -I scripts/hudhud_cycle.py apply --out DIR
        --apply's repository half: the additions into shared/hudhud/more/<lang>.tsv, their provenance into
        docs/hudhud-bank-additions.tsv, recipe 3 made the default when the run was --next-key. Refused unless DIR's verdict is SHIP
        and the repository's bank is still the one the run measured. hudhud_cycle.sh then writes bank.tsv, sense.bin, the
        overlap list and the manifest.
    python3 -I scripts/hudhud_cycle.py ledger-check
        every row of docs/hudhud-bank-additions.tsv is a line of its language's more/ file (Strings: --self-test runs it).
    python3 -I scripts/hudhud_cycle.py claude-input-count --out DIR
        how many rows of DIR/gate.json count as Claude-input (cycle-manifest.tsv records it).

THE ADDITIONS FILE (one sentence a line, `#` lines skipped):  language<TAB>meaning<TAB>sentence<TAB>source<TAB>class
  language  one of the nine (en ur ur-Latn hi bn ar fa sd id; Android's "in" is read as id)
  meaning   a label of Hudhud.kt's meaning table (the bank's own labels; hudhud_sets.py reads them from the code)
  sentence  names and goods ONLY as {NAME} and {ITEM} (the bank's rule, lesson 80); amounts may be figures
  source    claude-input (a sentence Claude wrote as an INPUT example only, D25; docs/claude-input-rows-30nov2026.md),
            checklog-class (written by Claude from the CLASS of a check-log mistake: never the owner's row, plan "Never" 5),
            synthetic (written by Claude for a class), or pair (scripts/hudhud_pairs.py's one-word-changed partner)
  class     what the sentence teaches: a BC id or a short class name; required for claude-input, checklog-class and pair.
            Optional `key=value` tokens (split on ; , or space): `label=rule|human|owner|annotation` says who set the label
            (the ledger check scripts/hudhud_claude_input_ledger.py wants one on every Claude-input row before training;
            `label=claude` is refused here: Claude's judgement is never a training target, D25 (a)); `parent=owner|human|open`
            on a pair row SAYS its parent was not written by Claude, but nothing can verify it, so it never removes the tag.
CLAUDE-INPUT (D25 e), fail-safe since 1 Dec 2026 (security audit fix 1; review M1 the same day): every row whose source does
not normalise (norm_source: NFKC, no zero-width characters, casefold, `_`/space to `-`) to a verifiably non-Claude source is
Claude-input, an unknown, misspelt or empty source included, for every protected check (the gate, the ledger
check, the counts in gate.txt, gate.json, verdict.md and cycle-manifest.tsv). Only a row that is verifiably not Claude's by the
sources table (SOURCES below: none of its four sources is a human one) could leave it, so no additions row does; a declared
non-Claude parent is counted apart as "pair (parent=<who> declared, unverified)".

THE GATE refuses (nothing is learnt until it passes):
  columns, language, meaning, source, class; an empty sentence or one with no letter of its language's script;
  a phone-shaped number that is not the invented family (hudhud_sets.phone_problem);
  a name-shaped word: a Latin word of three letters or more with a capital first letter, anywhere in the sentence (the bank
  is written in small letters; ALLOWED_WORDS, the bank's own capital words, and --allow-word pass), or any of the test books' invented names or goods in any script (they must be {NAME}/{ITEM}: a literal
  one would teach the sense the test books' own answers);
  a sentence already in the bank (it would be dropped: nothing learnt) or there with another meaning (a label conflict);
  two additions that are one sentence;
  LEAKAGE: an addition that is a held-out, owner, review (or, with --sealed, sealed-set) sentence by the bank's key, or a
  NEAR-DUPLICATE of one (hudhud_sets.near_key, Jaccard of 3-grams >= 0.80 with names, goods and numbers masked): the same
  sentence family may not sit on both sides (step 4); for a sealed sentence only its file and line are said (plan "Never" 9).
  D37's two further rules (word Jaccard >= 0.80, character edit similarity >= 0.85, hudhud_sets.leak_extra_hits: the one function
  of this gate, `--leak-only` and the Claude-input ledger) refuse only a word/edit-only hit on a HELDOUT row with the SAME meaning;
  against a heldout row with another meaning, or an owner, review, sealed or reserve row (no comparable label), it is REPORTED in
  gate.txt (id and file:line only), never refused.
Then the candidate tree (DIR/src: the first-round files and more/ with the additions appended), its bank and held-out
(DIR/res/hudhud/, gen_hudhud_bank.read with the candidate's sources), and hudhud_sets.py's whole gate run on the candidate:
every addition must be in the candidate bank and the held-out set must be the repository's, byte for byte.

THE SHIP RULE (verdict): every one of these, or NO-SHIP with each failed one said:
  1. the gate passed and the candidate bank differs from the repository's (else "no change");
  2. hard zeros: wrong money side, wrong amount, wrong person, wrong product = 0 on every set, for the candidate under the
     shipped ensemble AND both other ensembles (plan v1 hard-zero gates; lesson 163);
  3. the gain is above the seed noise under EVERY ensemble, each against the base bank learnt the same way: the owner's two
     lists together +12 rows, or held-out strict +6 (plan v1: "no retrain when the gain is inside the noise");
  4. no loss past the noise under any ensemble: held-out strict -6, each owner list -12, each review set's held rows -12
     (every row lost is listed in DIR/compare for a row-by-row decision before the floors move);
  5. the floors the tests hold today (HudhudOwnerSetTest, HudhudSenseTest), for the candidate under the shipped ensemble;
  6. the seed-safe guard tests and the byte-for-byte model test pass against the candidate bank and sense (DIR/junit.txt);
  6b. (BC-1396, 16 Dec 2026) EVERY sense-dependent shared test passes against the candidate: the whole test suite scripts/shared_harness/run.sh
     runs (jvmShared and the listed desktop Hudhud/Voice tests, ~2,000 tests), run by shared_harness/sense_suite.sh with the candidate's
     sense.bin and bank (DIR/junit.txt, which holds rule 6's three classes too). Each failing test is a NO-SHIP reason, said as class and
     method name only (never the failure message); a suite that did not run is a NO-SHIP reason; --apply writes nothing without it;
  7. the certainty table and the thresholds were derived again on the candidate (DIR/calibration.md, lesson 165). They are
     a REPORT: a changed threshold in Hudhud.decide is a code change for a person, never made by this cycle (lesson 167).
The review sets' (from w2 on also the owner lists') part of rule 4 is chosen with `verdict --review-rule w1|w2|w3` (hudhud_cycle.sh
--review-rule; default w1):
  w1 (the rule above, since 26 Nov 2026): each review set's held rows -12 under any ensemble;
  w2 (training window 2, D15-14 / D15-15, 15 Dec 2026; docs/training-window-plan-14dec2026.md "Window 2 rules"): under EVERY ensemble
     the candidate's gold-scored count of each review set is not below its base's minus the noise bound measured on today's
     own bank (hudhud_review_gold.NOISE_W2); since BC-1261 the same for the owner lists (PLAIN_NOISE_W2: owner_set -4, owner_1000
     -1; rule 4's flat -12 no longer applies to them); no lost review, owner or held-out row reads a wrong money side; and no lost
     row becomes a money reading unless today's unchanged bank, learnt again, already turned that review row into one
     (CHURN_MONEY_W2: counted in the bound, listed for a person; D15-15 names no owner or held-out row, so none is excused). The
     review files must be the measured ones (REVIEW_SHA_W2), else not judged. Every failing item is listed.
  w3 (training window 3, D15-16; "Window 3 rules (D15-16)", and from window 4 E9 of D15-20 beside it: the rules-only masked money count
     printed, and every row whose right count over the 11 base models exceeds the 11 candidate models' by 6 or more listed, a money one a
     NO-SHIP reason): bounds for all five sets measured as pairs of re-learnings of today's
     unchanged bank (NOISE_W3: against the shipped sense under 313, between two re-learnings under 1000 / 2000), churn lists for
     review, owner and held-out rows (CHURN_MONEY_W3, one list against the shipped sense, one between two re-learnings), the
     same hard zeros, and the candidate's paired mean over the ten ensembles 1000..10000 reported with its noise band
     (MEAN_BAND_W3); the shell measures those ten under w3 unless --others says otherwise. The set files must be the measured
     ones (SHA_W3).
  Either way the verdict REPORTS the review sets' gold-scored figures (scripts/hudhud_review_gold.py) beside the cycle's own.
"""
import hashlib
import importlib.util
import json
import re
import shutil
import sys
import unicodedata
from datetime import date
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
LEDGER = ROOT / "docs/hudhud-bank-additions.tsv"
LEDGER_HEAD = ["date", "cycle", "language", "meaning", "source", "class", "sentence"]
SOURCES = {"claude-input", "checklog-class", "synthetic", "pair"}
NEEDS_CLASS = {"claude-input", "checklog-class", "pair"}
# D25 (e), docs/claude-input-rows-30nov2026.md section 1: written by Claude whatever the tag says. A pair row is Claude-input too,
# whatever its `parent=` says: the parent token is typed by the row's writer and nothing verifies it (fix 1, 1 Dec 2026).
CLAUDE_SOURCES = {"claude-input", "checklog-class", "synthetic"}
# Sources that are verifiably NOT Claude's. Empty: every source of an additions file (SOURCES) is written by Claude or made from a
# Claude-written row. A row leaves the Claude-input count only through a source listed here, never through its class.
VERIFIED_NON_CLAUDE_SOURCES = set()
# The writer kinds a `parent=` may DECLARE (kept: hudhud_pairs.id_problem refuses them as row ids, the ledger reads them). A declared
# one is reported as unverified; it does not remove the Claude-input tag.
NON_CLAUDE_PARENTS = {"owner", "human", "shopkeeper", "open", "dataset", "second-person"}
# Who set a row's label; "claude"-like values are Claude's judgement used as a target, which D25 (a) forbids.
CLAUDE_LABELLERS = {"claude", "ai", "model", "llm", "assistant"}
# Words that are written with a capital inside a sentence and are no person's name. A word not here and not passed with
# --allow-word stops the gate: a capital word in the middle of a bank sentence is most often a name, and names go in as {NAME}.
ALLOWED_WORDS = {"WhatsApp", "Excel", "PDF", "SMS", "Google", "Drive", "Android", "Windows", "Rs", "Zakat", "Qarz", "Hasna",
                 "Ramzan", "Ramazan", "Eid", "Jumma", "Muharram", "January", "February", "March", "April", "May", "June",
                 "July", "August", "September", "October", "November", "December", "Monday", "Tuesday", "Wednesday",
                 "Thursday", "Friday", "Saturday", "Sunday", "I", "OK", "QR", "PIN", "GST", "VAT", "IBAN", "Kharif", "Rabi",
                 # the bank's own capital words (26 Nov 2026): the app, the assistant, forms of address, languages, Indonesian days
                 "Hudhud", "Hood", "Roshan", "Khata", "Bang", "Pak", "Kak", "Anda", "Mas", "Bro", "Bos", "Urdu", "English", "Hindi",
                 "Bengali", "Arabic", "Arab", "Sindhi", "Farsi", "Persian", "Indonesia", "Inggris", "Jawa", "Islamic", "Senin",
                 "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu", "Minggu"}
# Noise of the seed (docs/hudhud-baseline-24nov2026.md, plan v1): the gain must pass it, a loss must stay inside it.
GAIN_OWNER, GAIN_HELD = 12, 6
LOSS = {"heldout strict": 6, "owner_set": 12, "owner_1000": 12, "review_d": 12, "review_o": 12}
HARD = ("wrong side", "wrong amount", "wrong person", "wrong product")
SETS = ("heldout", "owner_set", "owner_1000", "review_d", "review_o")
# The review sets' part of rule 4 (verdict --review-rule): w1 the -12 above (default), w2 training window 2's measured rule.
REVIEW_RULES = ("w1", "w2", "w3")
# The rules that judge the review sets, the owner lists and the held-out rows' lost rows from the cycle's rows files
# (scripts/hudhud_review_gold.py), in place of rule 4's -12: the reasons come in as [review_w2] (None = not judged).
GOLD_RULES = ("w2", "w3")
# The sets rule 4's flat loss does not judge under a gold rule (the rows files' bounds replace it).
GOLD_LOSS_SETS = {"w2": ("review_d", "review_o", "owner_set", "owner_1000"), "w3": ("review_d", "review_o", "owner_set", "owner_1000")}


def _load(name):
    spec = importlib.util.spec_from_file_location(name, ROOT / "scripts" / f"{name}.py")
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


def _arg(argv, name, default=None):
    return argv[argv.index(name) + 1] if name in argv and argv.index(name) + 1 < len(argv) else default


def _args(argv, name):
    return [argv[i + 1] for i, a in enumerate(argv) if a == name and i + 1 < len(argv)]


def _plain_cell(text):
    """NFKC (full-width `＝` and letters to plain ones), every format character (Cf: zero-width space/joiners, word joiner, BOM,
    soft hyphen, bidi marks) removed, casefold. Used for the MATCH only: a cell is never rewritten or printed."""
    t = unicodedata.normalize("NFKC", text if isinstance(text, str) else "")
    return "".join(c for c in t if unicodedata.category(c) != "Cf").casefold()


def norm_source(source):
    """A source cell as it is COMPARED (review 1 Dec 2026, M1): _plain_cell, `_` and white space runs to `-`, leading and
    trailing punctuation stripped. So `Pair`, `PAIR`, `claude_input`, `Claude-input`, `claude input` and `synthetic` with a
    zero-width character read as the sources they spell."""
    t = re.sub(r"[\s_]+", "-", _plain_cell(source).strip())
    return re.sub(r"^[\W_]+|[\W_]+$", "", t)


def class_tokens(cls):
    """`key=value` tokens of a class cell as {key: value} (keys and values lower case); other words are ignored, but a bare
    `parent` (any case) is read as {"parent": ""} (it still asserts a parent). Read after _plain_cell, so `Parent=Owner`,
    `parent =owner`, `parent= owner` and the full-width `parent＝owner` all parse (review 1 Dec 2026, M1)."""
    out = {}
    t = re.sub(r"\s*=\s*", "=", _plain_cell(cls))
    for tok in re.split(r"[;,\s]+", t):
        if "=" in tok:
            k, _, v = tok.partition("=")
            if k.strip():
                out[k.strip()] = v.strip()
        elif tok == "parent":
            out.setdefault("parent", "")
    return out


def is_claude_input(source, cls=""):
    """True when a row counts as Claude-input for every protected check (D25 e). FAIL-SAFE (review 1 Dec 2026, M1): only a
    source that normalises (norm_source) to one of VERIFIED_NON_CLAUDE_SOURCES is not; every other source, an unknown one, a
    misspelt one (`Pair`, `claude_input`, `owner`) and an empty one included, IS Claude-input, whatever its class says. The
    set is empty, so every additions row is Claude-input. [cls] is kept for the callers; it can never remove the tag."""
    return norm_source(source) not in VERIFIED_NON_CLAUDE_SOURCES


def declared_parent(cls):
    """The non-Claude writer a row's class DECLARES as its parent (unverified), or None."""
    parent = class_tokens(cls).get("parent")
    return parent if parent in NON_CLAUDE_PARENTS else None


def claude_input_summary(rows):
    """Counts for the gate report and the cycle manifest. [rows] are (n, lang, meaning, text, source, class) tuples."""
    by_source, by_meaning, total = {}, {}, 0
    for _, _, meaning, _, source, cls in rows:
        if is_claude_input(source, cls):
            total += 1
            # The label is made from known words only: an unknown source cell is never echoed (L1, 1 Dec 2026).
            src = norm_source(source) if norm_source(source) in SOURCES else "unknown source"
            if src == "pair" or declared_parent(cls):
                label = (f"{src} (parent={declared_parent(cls)} declared, unverified)" if declared_parent(cls)
                         else "pair (Claude parent)")
            else:
                label = src
            by_source[label] = by_source.get(label, 0) + 1
            by_meaning[meaning] = by_meaning.get(meaning, 0) + 1
    return {"total": total, "of": len(rows), "by_source": dict(sorted(by_source.items())),
            "by_meaning": dict(sorted(by_meaning.items()))}


def claude_input_line(summary):
    src = ", ".join(f"{k} {v}" for k, v in summary["by_source"].items()) or "none"
    return f"Claude-input rows: {summary['total']} of {summary['of']} ({src})"


def protected_line(sealed, reserve):
    """What the leak check was run against; a protected set not given is said as NOT CHECKED (fix 2, 1 Dec 2026)."""
    said = [f"{kind} {'checked' if folder else 'NOT CHECKED (no --' + kind + ' folder given)'}"
            for kind, folder in (("sealed", sealed), ("reserve", reserve))]
    return "protected sets: " + "; ".join(said)


def sha(path):
    return hashlib.sha256(Path(path).read_bytes()).hexdigest()


# ---------------------------------------------------------------------------------------------------------------
# Step 3-4: the gate.

def read_additions(path, problems):
    """(line, language, meaning, sentence, source, class) of every addition; malformed lines go to [problems]."""
    rows = []
    sets = _load("hudhud_sets")
    for n, raw in enumerate(Path(path).read_text(encoding="utf-8").splitlines(), 1):
        if not raw.strip() or raw.lstrip().startswith("#"):
            continue
        cols = raw.split("\t")
        where = f"additions:{n}"
        if len(cols) != 5:
            problems.append(f"{where}: {len(cols)} columns, expected 5 (language, meaning, sentence, source, class)")
            continue
        lang, meaning, text, source, cls = (c.strip() for c in cols)
        lang = sets.ALIASES.get(lang, lang)
        text = " ".join(text.split())
        if lang not in sets.LANGUAGES:
            # A cell is never echoed (a sentence put in the wrong column would be printed): the column name and line only.
            problems.append(f"{where}: the language column is not one of the nine")
        if source not in SOURCES:
            problems.append(f"{where}: the source column is not one of {sorted(SOURCES)}")
        if source in NEEDS_CLASS and not cls:
            problems.append(f"{where}: a {source} sentence names the class it teaches (a BC id or a class name)")
        if class_tokens(cls).get("label") in CLAUDE_LABELLERS:
            problems.append(f"{where}: the class's label= names Claude (or ai, model, llm, assistant): a label set by Claude is "
                            f"never a training target (D25 a): set it by a rule or a human (label=rule|human|owner|annotation)")
        rows.append((n, lang, meaning, text, source, cls))
    return rows


def name_problem(text, sets, allowed):
    """Why [text] seems to carry a name or a good that should be {NAME}/{ITEM}; None when it does not. ID-ONLY (fix 3, 1 Dec 2026):
    the reason names the word's POSITION in the sentence, never the word (a cell is never echoed: the sentence may have come
    from a protected file)."""
    bare = sets.PLACEHOLDER.sub(" ", text)
    words = re.findall(r"[^\W\d_]+", bare)
    keys = [sets.key(w) for w in words]
    for w in sets._NAME_WORDS + sets._GOODS_WORDS:
        if sets.key(w) in keys:
            return f"word {keys.index(sets.key(w)) + 1} is a test book's invented name or good: write {{NAME}} or {{ITEM}}"
    for p in sets._NAME_PHRASES:
        if f" {sets.key(p)} " in f" {sets.key(bare)} ":
            return "a test book's invented name (a phrase) is in the sentence: write {NAME}"
    for i, w in enumerate(words, 1):
        latin = all("LATIN" in unicodedata.name(c, "") for c in w)
        if latin and w[0].isupper() and len(w) >= 3 and not w.isupper() and w not in allowed:
            return (f"word {i} looks like a name (a capital word; the bank is written in small letters): write {{NAME}} or "
                    f"{{ITEM}}, or pass that word with --allow-word")
    return None


def _names_protected_folder(path):
    """The reason [path] may not be read as additions (scripts/hudhud_paths.py, the one rule), or None."""
    return _load("hudhud_paths").protected_path_problem(path)


def gate(argv):
    additions = _arg(argv, "--additions")
    out = Path(_arg(argv, "--out", str(ROOT / "build/hudhud-cycle"))).resolve()
    if not additions:
        print("gate: --additions FILE (an empty file is allowed: it means no change)")
        return 2
    next_key = "--next-key" in argv
    allowed = ALLOWED_WORDS | set(_args(argv, "--allow-word"))
    sealed = _arg(argv, "--sealed")
    reserve = _arg(argv, "--reserve")
    leak_only = "--leak-only" in argv
    why = _names_protected_folder(additions)
    if why:
        # A path that names a protected folder or file is how a protected file would be fed in as additions (echoed, then
        # --apply'd into the public ledger): refused in EVERY mode (fix 3, 1 Dec 2026). The path itself is not printed.
        print(f"gate: --additions: {why}: refused; copy the rows to a file whose path has no such name")
        return 2
    if out.resolve() == ROOT or ROOT not in out.resolve().parents or "build" not in out.resolve().relative_to(ROOT).parts:
        print(f"gate: --out must be a folder under {ROOT / 'build'} (the cycle never writes the repository before --apply)")
        return 2
    sets = _load("hudhud_sets")
    bankmod = sets.BANK
    base_recipe = bankmod.DEFAULT_RECIPE
    recipe = 3 if next_key else base_recipe
    engine = sets.Engine()
    problems = []
    rows = read_additions(additions, problems)
    # L4 (review 1 Dec 2026): the exact checks use hudhud_sets.key, the FOLDED key (look-alikes, zero-width characters, other
    # scripts' digits), as the near checks do; gen_hudhud_bank.py (frozen for G0) still keys recipe 3's left-out set unfolded,
    # so its measured keys are folded here before they are compared (key(key_then(t)) == key(t), test_hudhud_leak_hardening).
    key = sets.key

    # The sets as they stand (records of the repository), for keys and near-duplicates.
    recs = sets.records(engine, problems)
    bank_meaning = {}
    for r in recs:
        if r["split"] == "train":
            bank_meaning.setdefault(key(r["text"]), r["meaning"])
    measured = {key(r["text"]): r for r in recs if r["split"] in ("heldout", "owner", "review")}
    seen = {}
    measured3 = {key(k) for k in bankmod.measured_keys()} if recipe == 3 else set()
    for n, lang, meaning, text, source, cls in rows:
        where = f"additions:{n}"
        if not text:
            problems.append(f"{where}: empty sentence")
            continue
        if meaning not in engine.meanings and not leak_only:
            problems.append(f"{where}: the meaning column is not in Hudhud.kt's meaning table")   # id-only: the cell is not echoed
        if lang in sets.SCRIPT_OF and sets.SCRIPT_OF[lang] not in sets.scripts_of(sets.PLACEHOLDER.sub("", text)):
            problems.append(f"{where}: a {lang} sentence with no {sets.SCRIPT_OF[lang]} letter")
        why = sets.phone_problem(text)
        if why:
            problems.append(f"{where}: {why}")
        why = name_problem(text, sets, allowed)
        if why:
            problems.append(f"{where}: {why}")
        k = key(text)
        if k in seen:
            problems.append(f"{where}: the same sentence as additions:{seen[k]}")
        seen.setdefault(k, n)
        if k in measured:
            m = measured[k]
            problems.append(f"{where}: LEAKAGE: it is a {m['split']} sentence ({m['source']}): a set measured is never learnt")
        elif k in bank_meaning and not leak_only:
            if bank_meaning[k] != meaning:
                problems.append(f"{where}: label conflict: the bank already has it as '{bank_meaning[k]}'")
            else:
                problems.append(f"{where}: already in the bank (it would be dropped: nothing learnt)")
        if k in measured3 and k not in measured:
            problems.append(f"{where}: LEAKAGE: a measured-set sentence (recipe 3 would leave it out)")

    # Near-duplicates of a measured sentence (the additions as the only train family).
    add_recs = [{"id": f"add-{n}", "text": t, "split": "train", "source": f"additions:{n}"}
                for n, _, _, t, _, _ in rows if t]
    others = [r for r in recs if r["split"] in ("heldout", "owner", "review")]
    for folder, kind in ((sealed, "sealed"), (reserve, "reserve")):
        if folder:
            others += [dict(r, kind=kind) for r in sets.sealed_records(folder)]
    near = 0
    for a, b, jac in sets.near_duplicates(add_recs + others):
        fam = {sets._family(a), sets._family(b)}
        if "train" not in fam:
            continue
        add, other = (a, b) if sets._family(a) == "train" else (b, a)
        near += 1
        if sets._family(other) == "sealed":
            shown = f"{other.get('kind', 'sealed')} {other['source']} (not shown: plan Never 9)"
        else:
            # M2 and fix 6 (1 Dec 2026): never the row's sentence, in --leak-only and the ordinary gate alike
            shown = f"{other['split']} {other['source']} (id and file:line only: not shown)"
        problems.append(f"{add['source']}: LEAKAGE: near-duplicate ({jac:.2f}) of {shown}: one sentence family, one set (step 4)")

    # D37's two further rules (word Jaccard, edit similarity) on the same protected sets, in the ordinary gate and in --leak-only
    # alike (hudhud_sets.leak_extra_hits is the one function; the 3-gram hits are refused above).
    # THE RULE: only a HELDOUT row has a comparable label (the bank's own meaning label), so only there can a word/edit-only
    # hit be "same label" and DROP (refuse). Against owner, review, sealed and reserve rows (label None: no comparable label)
    # a word/edit-only hit is ALWAYS 'report' (a person decides); a 3-gram (char3) hit is refused above whatever the labels.
    # Only ids and file:line are said, never a protected sentence.
    reported = []
    protected = [(r["text"], r.get("meaning") if r["split"] == "heldout" else None,
                  r["source"] if r["split"] != "sealed" else f"{r['kind']} {r['source']}") for r in others]
    for h in sets.leak_extra_hits(((n, text, meaning) for n, lang, meaning, text, source, cls in rows), protected):
        line = f"additions:{h['candidate_id']}: {'+'.join(h['rules'])} rule hit on {h['source_id']} (D37)"
        if h["action"] == "drop":
            problems.append(f"{line}: LEAKAGE: the same label, drop the row")
        else:
            reported.append(f"{line}: REPORT: another label, a person decides (not a refusal)")
    out.mkdir(parents=True, exist_ok=True)
    if leak_only:
        # Nothing of a bank run in DIR is touched: no candidate is built, only the leak result is written.
        lines = [f"leak-only: {len(rows)} sentences from {additions}; near-duplicates of measured, sealed or reserve sentences: {near}",
                 f"additions sha256: {sha(additions)}", protected_line(sealed, reserve)]
        lines += reported
        lines += problems + ([f"LEAK CHECK REFUSED: {len(problems)} problem(s)"] if problems else ["leak check clean"])
        (out / "gate-leak-only.txt").write_text("\n".join(lines) + "\n", encoding="utf-8")
        print("\n".join(lines))
        return 1 if problems else 0
    # Nothing of an earlier run may be read as this one's (lesson 131, BC-273's class).
    for p in [out / n for n in ("figures.tsv", "verdict.md", "junit.txt", "calibration.md", "calibration-summary.txt", "gate.json",
                                "sense-candidate.bin", "cycle-manifest.tsv", "compare", "res", "root")] + list(out.glob("rows-*.tsv")):
        if p.is_dir():
            shutil.rmtree(p)
        elif p.exists():
            p.unlink()
    lines = [f"additions: {len(rows)} sentences from {additions}; recipe {recipe} (base {base_recipe}); "
             f"near-duplicates of measured sentences: {near}", claude_input_line(claude_input_summary(rows)),
             protected_line(sealed, reserve)] + reported
    if problems:
        lines += problems + [f"GATE REFUSED: {len(problems)} problem(s)"]
        (out / "gate.txt").write_text("\n".join(lines) + "\n", encoding="utf-8")
        print("\n".join(lines))
        return 1

    # The candidate tree, its bank and held-out (gen_hudhud_bank's own reader, its sources moved).
    src = out / "src"
    if src.exists():
        shutil.rmtree(src)
    (src / "more").mkdir(parents=True)
    for lang in bankmod.LANGS:
        for folder, into in ((bankmod.SRC, src), (bankmod.MORE, src / "more")):
            f = folder / f"{lang}.tsv"
            if f.exists():
                shutil.copyfile(f, into / f.name)
    for _, lang, meaning, text, _, _ in rows:
        f = src / "more" / f"{lang}.tsv"
        body = f.read_text(encoding="utf-8") if f.exists() else ""
        if body and not body.endswith("\n"):
            body += "\n"
        f.write_text(body + f"{meaning}\t{text}\n", encoding="utf-8")
    bankmod.SRC, bankmod.MORE = src, src / "more"
    bank, held = bankmod.read(recipe)
    res = out / "res/hudhud"
    res.mkdir(parents=True, exist_ok=True)
    (res / "bank.tsv").write_text(bankmod.bank_text(bank), encoding="utf-8")
    (res / "heldout.tsv").write_text(bankmod.held_text(held), encoding="utf-8")
    after = []
    if (res / "heldout.tsv").read_bytes() != bankmod.HELD.read_bytes():
        after.append("the candidate's held-out set is not the repository's (an addition reached the first round?)")
    in_bank = {(l, m, t) for l, m, t in bank}
    for n, lang, meaning, text, _, _ in rows:
        if (lang, meaning, text) not in in_bank:
            after.append(f"additions:{n}: not in the candidate bank (dropped by the bank's own reader)")
    # hudhud_sets.py's whole gate on the candidate (its own module copy, sources moved). Under recipe 3 the overlap list shrinks
    # by design: "no longer overlaps" lines are what --apply's --write-overlap settles, not a fault.
    sets.BANK.SRC, sets.BANK.MORE, sets.BANK.DEFAULT_RECIPE = src, src / "more", recipe
    cprobs = []
    crecs = sets.records(engine, cprobs)
    sets.check(engine, crecs, cprobs)
    shrink = [p for p in cprobs if "no longer overlaps" in p]
    after += [p for p in cprobs if "no longer overlaps" not in p]
    if shrink and recipe != 3:
        after += shrink
    changed = (res / "bank.tsv").read_bytes() != bankmod.OUT.read_bytes()
    state = {"recipe": recipe, "base_recipe": base_recipe, "additions": len(rows), "additions_file": str(Path(additions).resolve()),
             "additions_sha": sha(additions), "changed": changed, "overlap_shrinks": len(shrink),
             "candidate_lines": len(bank), "base_lines": len(bankmod.OUT.read_text(encoding="utf-8").splitlines()),
             "base_bank_sha": sha(bankmod.OUT), "candidate_bank_sha": sha(res / "bank.tsv"),
             "claude_input": claude_input_summary(rows),
             "rows": [[n, l, m, t, s, c] for n, l, m, t, s, c in rows]}
    (out / "gate.json").write_text(json.dumps(state, ensure_ascii=False, indent=1), encoding="utf-8")
    if after:
        lines += after + [f"GATE REFUSED after building the candidate: {len(after)} problem(s)"]
        (out / "gate.txt").write_text("\n".join(lines) + "\n", encoding="utf-8")
        print("\n".join(lines))
        return 1
    lines.append(f"candidate bank: {state['candidate_lines']} lines (base {state['base_lines']}); held-out identical; "
                 f"hudhud_sets gate clean{f'; {len(shrink)} listed overlaps leave the bank (recipe 3)' if shrink else ''}")
    if not changed:
        lines.append("no change: the candidate bank is the repository's bank byte for byte")
    (out / "gate.txt").write_text("\n".join(lines) + "\n", encoding="utf-8")
    print("\n".join(lines))
    return 0 if changed else 3


# ---------------------------------------------------------------------------------------------------------------
# Step 10: the verdict.

def read_figures(path):
    fig = {}
    if not path.exists():
        return fig
    for raw in path.read_text(encoding="utf-8").splitlines()[1:]:
        if raw.startswith("#") or not raw.strip():
            continue
        model, ens, metric, value = raw.split("\t")
        fig[(model, ens, metric)] = int(value)
    return fig


def floors():
    tests = ROOT / "shared/src/jvmSharedTest/kotlin/com/innovation313/roshankhata/data"
    owner = (tests / "HudhudOwnerSetTest.kt").read_text(encoding="utf-8")
    sense = (tests / "HudhudSenseTest.kt").read_text(encoding="utf-8")
    f = {"owner_set": int(re.search(r"SHORT_FLOOR = (\d+)", owner).group(1)),
         "owner_1000": int(re.search(r"THOUSAND_FLOOR = (\d+)", owner).group(1)),
         "heldout_pct": int(re.search(r"const val FLOOR = (\d+)", sense).group(1))}
    return f


SEED_SAFE_CLASSES = ("HudhudModelTest", "HudhudSeedSafeTest", "HudhudSeedSafeMoneyTest")
_JUNIT_FAIL = re.compile(r"^\d+\) (.*)\(([\w.$]+)\)\s*$")
_JUNIT_SUMMARY = re.compile(r"^(OK \(\d+ tests?\)|Tests run: \d+,\s+Failures: \d+)")


def parse_junit(text):
    """(ran, failures) of a JUnitCore output. ran = the summary line is there (a crashed or cut-off run has none); failures = [(class
    simple name, method name)] from the "N) method(class)" lines only: the failure messages under them (which can hold sentences) are
    never read (BC-1396)."""
    lines = text.splitlines()
    ran = any(_JUNIT_SUMMARY.match(l) for l in lines)
    failures = []
    for l in lines:
        m = _JUNIT_FAIL.match(l)
        if m:
            failures.append((m.group(2).rsplit(".", 1)[-1], m.group(1)))
    return ran, failures


def sense_suite_reasons(junit_text):
    """BC-1396: (junit_ok for rule 6, NO-SHIP reasons of rule 6b) from DIR/junit.txt's text (None = the file is not there). A suite that
    did not run, or ran with any failure, is never SHIP; each failure is named by class and method only."""
    if junit_text is None:
        return False, ["the sense-dependent test suite did not run against the candidate (no DIR/junit.txt; BC-1396)"]
    ran, failures = parse_junit(junit_text)
    if not ran:
        return False, ["the sense-dependent test suite did not finish against the candidate (no JUnit summary in DIR/junit.txt; BC-1396)"]
    junit_ok = not any(c in SEED_SAFE_CLASSES for c, _ in failures)
    ok_line = any(l.startswith("OK") for l in junit_text.splitlines())
    reasons = [f"sense-dependent test failed with the candidate sense: {c}.{m}" for c, m in failures]
    if not ok_line and not failures:
        reasons.append("the sense-dependent test run reports failures but none could be read (DIR/junit.txt; BC-1396)")
    return junit_ok, reasons


def decide(fig, gate_state, junit_ok, calibrated, compare=None, review_rule="w1", review_w2=None, consistent=None, sense_suite=None):
    """(ship, reasons, table lines). Pure: the self-test drives it with made-up figures. [review_rule] "w2" or "w3" replaces rule 4's
    -12 on the review sets AND the owner lists (BC-1261) with [review_w2], the reasons hudhud_review_gold.window2_for_cycle /
    window3_for_cycle gave (None = not judged: no SHIP). [consistent]: E9's reasons (hudhud_review_gold.e9_for_cycle, D15-20: a money
    row lost under 6 or more ensembles more than the base), each a NO-SHIP reason; None = E9 was not run (w1, w2).
    [sense_suite]: rule 6b's reasons (sense_suite_reasons, BC-1396), one per failing sense-dependent test or one for a suite that did not run;
    verdict always gives it (an empty list is a suite that ran clean).
    Every failing rule is listed, none stops the others."""
    if review_rule not in REVIEW_RULES:
        raise ValueError(f"review rule {review_rule!r} is not one of {REVIEW_RULES}")
    reasons, table = [], []
    if gate_state is None:
        return False, ["the gate did not pass (DIR/gate.txt)"], table
    if not gate_state.get("changed"):
        return False, ["no change: the candidate bank is the repository's bank, nothing to learn"], table
    ens = sorted({e for (m, e, _) in fig if m == "candidate"}, key=lambda e: (e != "313", e))
    if "313" not in ens or len(ens) < 3:
        reasons.append(f"the candidate was measured under {len(ens)} ensemble(s), not the shipped one and two others (lesson 163)")
    series = ["heldout strict", "heldout lenient", "owner_set", "owner_1000", "review_d", "review_o"]
    table.append("| ensemble | " + " | ".join(series) + " | wrong side | wrong amount | wrong person | wrong product |")
    table.append("|---|" + "---|" * (len(series) + 4))
    for e in ens:
        def v(model, s):
            return fig.get((model, e, s), 0)
        hard = {h: sum(v("candidate", f"{h} {s}") for s in SETS) for h in HARD}
        hard_base = {h: sum(v("base", f"{h} {s}") for s in SETS) for h in HARD}
        table.append(f"| {e} | " + " | ".join(f"{v('base', s)} -> {v('candidate', s)} ({v('candidate', s) - v('base', s):+d})" for s in series)
                     + " | " + " | ".join(f"{hard_base[h]} -> {hard[h]}" for h in HARD) + " |")
        for h in HARD:
            if hard[h]:
                where = ", ".join(f"{s} {v('candidate', f'{h} {s}')}" for s in SETS if v("candidate", f"{h} {s}"))
                reasons.append(f"hard zero: {h} is {hard[h]} under ensemble {e} ({where}; base {hard_base[h]})")
        d_owner = (v("candidate", "owner_set") + v("candidate", "owner_1000")) - (v("base", "owner_set") + v("base", "owner_1000"))
        d_held = v("candidate", "heldout strict") - v("base", "heldout strict")
        if d_owner < GAIN_OWNER and d_held < GAIN_HELD:
            reasons.append(f"gain inside the noise under ensemble {e}: owner lists {d_owner:+d} (needs +{GAIN_OWNER}), "
                           f"held-out strict {d_held:+d} (needs +{GAIN_HELD})")
        for s, n in LOSS.items():
            if review_rule in GOLD_RULES and s in GOLD_LOSS_SETS[review_rule]:
                continue    # judged by the window 2 / 3 rule below, against the measured noise of today's bank
            d = v("candidate", s) - v("base", s)
            if d < -n:
                reasons.append(f"loss past the noise under ensemble {e}: {s} {d:+d} (allowed -{n}; rows in compare/)")
    if "313" in ens:
        fl = floors()
        for s in ("owner_set", "owner_1000"):
            if fig.get(("candidate", "313", s), 0) < fl[s]:
                reasons.append(f"floor: {s} {fig.get(('candidate', '313', s), 0)} under the test's floor {fl[s]}")
        r, t = fig.get(("candidate", "313", "heldout strict"), 0), fig.get(("candidate", "313", "heldout strict total"), 0)
        if t and r * 100 < fl["heldout_pct"] * t:
            reasons.append(f"floor: held-out {r}/{t} under {fl['heldout_pct']}%")
    if review_rule in GOLD_RULES:
        label = {"w2": "window 2 review rule", "w3": "window 3 rule"}[review_rule]
        if review_w2 is None:
            reasons.append(f"{label}: not judged (no rows files to score against gold)")
        else:
            reasons += [f"{label}: {r}" for r in review_w2]
    if consistent:
        reasons += [f"consistent loss (E9, D15-20): {r}" for r in consistent]
    if not junit_ok:
        reasons.append("the seed-safe guard tests or the byte-for-byte model test failed against the candidate (DIR/junit.txt)")
    if sense_suite:
        reasons += sense_suite
    if not calibrated:
        reasons.append("the certainty table and thresholds were not derived again on the candidate (lesson 165; run without --no-calibrate)")
    return not reasons, reasons, table


def verdict(argv):
    out = Path(_arg(argv, "--out", str(ROOT / "build/hudhud-cycle"))).resolve()
    gate_state = json.loads((out / "gate.json").read_text(encoding="utf-8")) if (out / "gate.json").exists() and \
        (out / "gate.txt").exists() and "GATE REFUSED" not in (out / "gate.txt").read_text(encoding="utf-8") else None
    fig = read_figures(out / "figures.tsv")
    junit = out / "junit.txt"
    junit_ok, sense_reasons = sense_suite_reasons(junit.read_text(encoding="utf-8", errors="replace") if junit.exists() else None)
    calib = out / "calibration.md"
    calibrated = calib.exists() and "Reliability" in calib.read_text(encoding="utf-8") and \
        "equals sense.bin byte for byte" in calib.read_text(encoding="utf-8")
    rule = _arg(argv, "--review-rule", "w1")
    if rule not in REVIEW_RULES:
        print(f"--review-rule must be one of {', '.join(REVIEW_RULES)}")
        return 2
    gold_reasons, gold_report, gold_problem, mean_report = None, [], None, []
    e9_reasons, e9_report = None, []
    if any(out.glob("rows-candidate-*.tsv")):
        try:
            gold = _load("hudhud_review_gold")
            if rule == "w3":
                gold_reasons, gold_report, mean_report = gold.window3_for_cycle(out)
                # E9 (D15-20, BC-1349): the rules-only masked money count and the consistent losses, printed beside the w3 rule
                e9_reasons, e9_report = gold.e9_for_cycle(out)
            else:
                gold_reasons, gold_report = gold.window2_for_cycle(out)
        except SystemExit as exc:    # the rows and the set files do not join: said, never guessed
            gold_problem = str(exc)
    ship, reasons, table = decide(fig, gate_state, junit_ok, calibrated, review_rule=rule,
                                  review_w2=None if gold_problem else gold_reasons,
                                  consistent=None if gold_problem else e9_reasons, sense_suite=sense_reasons)
    lines = [f"# Hudhud training cycle: {'SHIP' if ship else 'NO-SHIP'}", ""]
    lines.append("Review rule: " + {
        "w1": "w1 (rule 4: each review set's held rows -12)",
        "w2": "w2 (training window 2, D15-14 and D15-15: gold-scored review sets, the owner lists' measured bounds, hard zero on lost "
              "rows that become a wrong side or a money reading, review churn list only)",
        "w3": "w3 (training window 3, D15-16: bounds measured as pairs of re-learnings for every set, churn lists for review, owner and "
              "held-out rows, hard zero on wrong sides and other money readings, paired mean over ten ensembles reported)"}[rule] + ".")
    lines.append("")
    if gate_state:
        lines.append(f"Additions: {gate_state['additions']} ({gate_state['additions_file']}, sha256 {gate_state['additions_sha'][:16]}); "
                     f"recipe {gate_state['recipe']} (shipped {gate_state['base_recipe']}); bank {gate_state['base_lines']} -> "
                     f"{gate_state['candidate_lines']} lines.")
        lines.append(claude_input_line(gate_state.get("claude_input") or {"total": 0, "of": gate_state["additions"], "by_source": {}}))
        lines.append("")
    if table:
        lines += ["Base bank -> candidate bank, each learnt the same way (313 = the shipped sense.bin against the candidate's):", ""] + table + [""]
    comp = out / "compare"
    if comp.is_dir():
        lines.append("Miss lists compared sentence by sentence (comm; DIR/compare):")
        for f in sorted(comp.glob("*.tsv")):
            n = sum(1 for l in f.read_text(encoding="utf-8").splitlines() if l.strip())
            lines.append(f"- {f.name}: {n}")
        lines.append("")
    if gold_report or gold_problem:
        lines.append("Sets scored from the rows files (review sets against each row's gold reading, owner lists and held-out rows by the "
                     "cycle's own flag; scripts/hudhud_review_gold.py; "
                     + (f"enforced: --review-rule {rule}" if rule in GOLD_RULES else "the review sets only, a report under w1") + "):")
        lines.append("")
        if gold_problem:
            lines.append(f"- not scored: {gold_problem}")
        else:
            lines += ["| ensemble | set | base -> candidate | lost/gained | money/wrong-side lost | noise bound |", "|---|---|---|---|---|---|"]
            lines += gold_report
        lines.append("")
        if mean_report:
            lines += ["Paired mean over ten ensembles, candidate minus base (D15-16; reported, read at step 8):", ""] + mean_report + [""]
        if e9_report:
            lines += ["E9 (D15-20, BC-1349): the rules-only masked money count (a report) and every consistent loss over the 11 ensembles "
                      "(a money one is NO-SHIP; any other is read at step 8):", ""] + e9_report + [""]
    calib_note = out / "calibration-summary.txt"
    if calib_note.exists():
        lines += ["Thresholds (report only, lesson 167):", "", calib_note.read_text(encoding="utf-8").strip(), ""]
    if ship:
        lines.append("SHIP: every gate holds. `scripts/hudhud_cycle.sh ... --apply` writes it; then run the harness, set the floors "
                     "from the figures above and decide every row in compare/*-lost.tsv (promote or re-class) before the push.")
    else:
        lines.append("NO-SHIP:")
        lines += [f"- {r}" for r in reasons]
    text = "\n".join(lines) + "\n"
    (out / "verdict.md").write_text(text, encoding="utf-8")
    print(text)
    return 0 if ship else 1


# ---------------------------------------------------------------------------------------------------------------
# --apply's repository half and the ledger.

def read_ledger():
    if not LEDGER.exists():
        return []
    rows = []
    for raw in LEDGER.read_text(encoding="utf-8").splitlines():
        if not raw.strip() or raw.startswith("#") or raw.split("\t")[0] == "date":
            continue
        rows.append(raw.split("\t"))
    return rows


def ledger_check(argv=None):
    bankmod = _load("gen_hudhud_bank")
    problems = []
    if not LEDGER.exists():
        problems.append(f"{LEDGER.relative_to(ROOT)} is missing")
    else:
        head = [l for l in LEDGER.read_text(encoding="utf-8").splitlines() if l.strip() and not l.startswith("#")][:1]
        if head != ["\t".join(LEDGER_HEAD)]:
            problems.append(f"{LEDGER.name}: the first line must be the header {LEDGER_HEAD}")
    cache = {}
    for i, row in enumerate(read_ledger(), 1):
        if len(row) != len(LEDGER_HEAD):
            problems.append(f"{LEDGER.name} row {i}: {len(row)} columns")
            continue
        _, _, lang, meaning, source, cls, text = row
        if source not in SOURCES:
            problems.append(f"{LEDGER.name} row {i}: the source column is not one of {sorted(SOURCES)}")   # id-only (L1)
        if lang not in bankmod.LANGS:
            problems.append(f"{LEDGER.name} row {i}: the language column is not one of the bank's languages")   # id-only (L1)
            continue
        if lang not in cache:
            f = bankmod.MORE / f"{lang}.tsv"
            cache[lang] = set(bankmod.lines_of(f)) if f.exists() else set()
        if (meaning, text) not in cache[lang]:
            # id-only (L1, 1 Dec 2026): the row number and its language, never the sentence or the meaning cell
            problems.append(f"{LEDGER.name} row {i}: its meaning and sentence are not a line of shared/hudhud/more/{lang}.tsv")
    if problems:
        print("\n".join(problems))
        return 1
    print(f"bank additions ledger OK: {len(read_ledger())} rows, each a line of its more/ file")
    return 0


def apply(argv):
    out = Path(_arg(argv, "--out", str(ROOT / "build/hudhud-cycle"))).resolve()
    v = out / "verdict.md"
    if not v.exists() or not v.read_text(encoding="utf-8").startswith("# Hudhud training cycle: SHIP"):
        print("apply: refused: the run's verdict is not SHIP (DIR/verdict.md)")
        return 1
    state = json.loads((out / "gate.json").read_text(encoding="utf-8"))
    bankmod = _load("gen_hudhud_bank")
    if sha(bankmod.OUT) != state["base_bank_sha"]:
        print("apply: refused: the repository's bank.tsv is not the one this run measured (it moved: run the cycle again)")
        return 1
    if _names_protected_folder(state["additions_file"]):
        # A gate.json edited by hand (or written before fix 3) never carries a protected file's rows into the public ledger.
        print("apply: refused: the run's additions file has a path naming a protected set (sealed, reserve, situations, test-a)")
        return 1
    if sha(state["additions_file"]) != state["additions_sha"]:
        print("apply: refused: the additions file changed after the run (run the cycle again)")
        return 1
    # T1 (4 Dec 2026): a learnt sense never reaches the bank or sense.bin before the owner's G0 signature (scripts/hudhud_g0.py)
    why = g0_problem()
    if why:
        print(f"apply: refused: G0 is not signed ({why}); nothing was written")
        return 1
    # BC-1396: nothing is written unless the sense-dependent suite ran clean against the candidate (read again here, not only via the verdict; the last check before the first write)
    j = out / "junit.txt"
    j_ok, j_reasons = sense_suite_reasons(j.read_text(encoding="utf-8", errors="replace") if j.exists() else None)
    if j_reasons or not j_ok:
        print("apply: refused: the sense-dependent test suite did not pass against the candidate (DIR/junit.txt, BC-1396); nothing was written")
        return 1
    today = date.today().isoformat()
    cycle = state["additions_sha"][:12]
    for n, lang, meaning, text, source, cls in state["rows"]:
        f = bankmod.MORE / f"{lang}.tsv"
        body = f.read_text(encoding="utf-8") if f.exists() else ""
        if body and not body.endswith("\n"):
            body += "\n"
        f.write_text(body + f"{meaning}\t{text}\n", encoding="utf-8")
    if not LEDGER.exists():
        LEDGER.write_text(ledger_header(), encoding="utf-8")
    with LEDGER.open("a", encoding="utf-8") as fh:
        for n, lang, meaning, text, source, cls in state["rows"]:
            fh.write("\t".join([today, cycle, lang, meaning, source, cls, text]) + "\n")
    if state["recipe"] != state["base_recipe"]:
        g = (ROOT / "scripts/gen_hudhud_bank.py")
        s = g.read_text(encoding="utf-8")
        s2 = re.sub(r"^DEFAULT_RECIPE = \d+$", f"DEFAULT_RECIPE = {state['recipe']}", s, count=1, flags=re.M)
        if s2 == s:
            print("apply: DEFAULT_RECIPE not found in gen_hudhud_bank.py")
            return 1
        g.write_text(s2, encoding="utf-8")
    print(f"apply: {len(state['rows'])} sentences added to shared/hudhud/more/ and {LEDGER.relative_to(ROOT)}"
          + (f"; DEFAULT_RECIPE is now {state['recipe']}" if state["recipe"] != state["base_recipe"] else ""))
    return 0


def ledger_header():
    return ("# Where every sentence the training cycle added to shared/hudhud/more/ came from (scripts/hudhud_cycle.sh --apply).\n"
            "# Written only by the cycle; hudhud_cycle.py ledger-check holds each row to a line of its more/ file. Sources:\n"
            "# claude-input (Claude-written input example, D25), checklog-class (from the CLASS of a check-log mistake, names invented),\n"
            "# synthetic, pair (hudhud_pairs.py). Claude-input rows can be listed and removed: hudhud_claude_input_ledger.py.\n"
            + "\t".join(LEDGER_HEAD) + "\n")


def claude_input_count(argv):
    """`claude-input-count --out DIR`: the number of Claude-input rows of DIR/gate.json (for cycle-manifest.tsv); 0 when none."""
    out = Path(_arg(argv, "--out", str(ROOT / "build/hudhud-cycle"))).resolve()
    state = out / "gate.json"
    if not state.exists():
        print("0")
        return 0
    s = json.loads(state.read_text(encoding="utf-8")).get("claude_input") or {}
    print(s.get("total", 0))
    return 0


# T1 (4 Dec 2026): True only inside the tests' own imported copy (invented fixtures); never from a command line or environment.
G0_FIXTURE_RUN_OK = False


def g0_problem():
    """None when the owner has signed G0 for this checkout (scripts/hudhud_g0.py: the annotated rollback tag at or behind HEAD)."""
    return None if G0_FIXTURE_RUN_OK else _load("hudhud_g0").g0_problem(ROOT)


def g0_check(argv):
    """`g0-check`: exit 0 when G0 is signed, else 2 with the reason. hudhud_cycle.sh calls it before it compiles and learns a
    candidate (the learning is a training run on the real bank: the owner's rule allows none before G0); --self-test never does."""
    why = g0_problem()
    if why:
        print(f"G0 NOT SIGNED: {why}. The cycle does not learn before the owner's G0 signature (its gate and leak checks still run).")
        return 2
    print("G0 SIGNED")
    return 0


def main(argv):
    if not argv:
        print(__doc__)
        return 2
    cmd, rest = argv[0], argv[1:]
    return {"gate": gate, "verdict": verdict, "apply": apply, "ledger-check": ledger_check,
            "claude-input-count": claude_input_count, "g0-check": g0_check}.get(
        cmd, lambda _: (print(f"unknown command {cmd}"), 2)[1])(rest)


def guarded_main(argv):
    """main, with an unexpected exception said by its TYPE only and exit 2 (fix 8): its message may hold a path or a byte of a
    protected file. SystemExit (the expected refusals, with their own words) passes unchanged."""
    try:
        return main(argv)
    except Exception as exc:  # noqa: BLE001 (the one place every unexpected failure is caught)
        print(f"hudhud_cycle: stopped by an unexpected {type(exc).__name__} (its message is not printed: it may hold a path or a "
              "protected byte); exit 2")
        return 2


if __name__ == "__main__":
    sys.exit(guarded_main(sys.argv[1:]))
