#!/usr/bin/env python3
"""Hard negatives and reversed pairs for Hudhud's training cycle (plan v1, Marhala 8; 26 Nov 2026).

A sense learnt from a bank of sentences reads a sentence by its words; two sentences that differ by ONE word and mean
opposite things are what it gets wrong (the wrong money side, BC-240, lessons 163 and 166). This generator takes labelled
sentences and writes each one's one-word-changed partners, with the partner's own label:

  side      who gave: "{NAME} ko 500 diye" (I gave, entry_gave) <-> "{NAME} ne 500 diye" (he gave, entry_got);
            "{NAME} se 500 liye" (entry_got) -> "{NAME} ko 500 diye" (entry_gave); English "gave {NAME} 500" <-> "{NAME} gave me 500"
  topic     what the figure is: sale / munafa / wusooli (sales_today, profit, collected) and English sales / profit / payments received
  not       money that did NOT move: "nahi diye", "did not give"            -> NO bank label: a RULE matter (lesson 166)
  future    money that WILL move: "dega", "dunga", "will give"                -> NO bank label: a RULE matter (lesson 166)

A partner whose meaning is a bank label goes to the ADDITIONS file in scripts/hudhud_cycle.py's format (source "pair", class
"pair:<rule>"), ready for the cycle's gate. A partner with no bank label ("not", "future": nothing moved, so no entry) never goes
into the bank: what must never move is said by the rules (plan v1 step 5, lesson 163), so it goes to the RULES file
(language, sentence, what the rules must answer, rule) for a test the lead writes beside the rule that holds it.

    python3 -I scripts/hudhud_pairs.py --in FILE --additions OUT.tsv --rules OUT_RULES.tsv
    python3 -I scripts/hudhud_pairs.py --from-bank --meanings entry_gave,entry_got --langs ur-Latn,en --additions OUT --rules OUT_R
    python3 -I scripts/hudhud_pairs.py --self-test

--in FILE: language<TAB>meaning<TAB>sentence, with an optional fourth column, the source row's id (or the cycle's five-column
additions format, which has no id column). Every bank partner is written with class `pair:<rule>;label=rule`, plus `;parent=<id>`
when the source row had an id: the ledger (hudhud_claude_input_ledger.label_problems) wants a `label=` on every Claude-input row,
and the parent id (never one of hudhud_cycle.NON_CLAUDE_PARENTS: such an id is refused) keeps the pair counted as Claude-input
when its parent is Claude's. A partner made twice carries the id of the first row. A rules-file row keeps its plain `pair:<rule>`. --from-bank: the repository's own
bank rows of the given meanings and languages. Names and goods only as {NAME}/{ITEM}: a sentence with a name-shaped word is
refused, never rewritten (hudhud_cycle.name_problem). A partner already in the bank, or a sentence of a measured set (held-out,
owner, review), is left out and counted, so the additions file passes the cycle's exact-leakage check; near-duplicates are
the cycle's gate's to judge. Which languages: Roman Urdu, Urdu script and English only, where the rules here could be checked;
Hindi, Bengali, Arabic, Farsi, Sindhi and Indonesian partners wait for a native speaker's rule (D17), and are left out, not guessed.

PROTECTED PATHS (1 Dec 2026, security audit fix 4): --in, --additions and --rules are refused, before anything is read or written,
when the path names a protected set as scripts/hudhud_paths.py says (sealed, reserve, situations, test-a, look-alikes and symlinks
included). Messages name the option and the line number only, never a cell or the path's protected part.

OUT-OF-SCOPE SENTENCES (MASSIVE, CC-BY-4.0): a hook, not built. `--massive DIR` would read MASSIVE's JSONL (locale, utt,
intent) for the locales ur-PK, hi-IN, bn-BD, ar-SA, fa-IR, id-ID, en-US, keep only intents no ledger question could be
(weather, music, alarm, iot, play, ...) and write them as `rules` rows expecting "not the book" (Hudhud's OffTopic), never as
bank sentences (Hudhud has no "off topic" meaning to learn). On 26 Nov 2026 it could not be fetched from this session (see
docs/hudhud-training-cycle.md); with the data in an owner's folder outside the repository, the reader is the only work left.
"""
import importlib.util
import re
import unicodedata
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
LANGS = ("ur-Latn", "ur", "en")


def _load(name):
    spec = importlib.util.spec_from_file_location(name, ROOT / "scripts" / f"{name}.py")
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


def _sub(pattern, repl, text):
    """re.sub on whole words; None when nothing changed."""
    new = re.sub(pattern, repl, text, count=1)
    return new if new != text else None


# An amount: plain digits, optionally followed by a magnitude word ("5 hazar diye", finding C10). The magnitude stays inside the
# captured amount, so a partner changes only the case marker or the verb part, never the amount.
AMT = r"(\d[\d,]*(?: (?:hazar|hazaar|lakh|lac|sau|crore|karor))?)"
AMT_UR = r"(\d[\d,]*(?: (?:ہزار|سو|لاکھ|کروڑ))?)"

# (language, the source meaning, rule, pattern, replacement, the partner's meaning or None for a rule matter, what the rules must say)
RULES = [
    # --- side: who gave. Only plain "diye/diya" sentences without udhaar (with udhaar "ne ... diye" can be either side).
    ("ur-Latn", "entry_gave", "side", r"\{NAME\} ko " + AMT + r" (?:rupay |rupaye )?(diye|diya|de diye|de diya)\b", r"{NAME} ne \1 \2", "entry_got", None),
    ("ur-Latn", "entry_got", "side", r"\{NAME\} ne " + AMT + r" (?:rupay |rupaye )?(diye|diya|de diye|de diya)\b", r"{NAME} ko \1 \2", "entry_gave", None),
    ("ur-Latn", "entry_got", "side", r"\{NAME\} se " + AMT + r" (?:rupay |rupaye )?(liye|liya|le liye)\b", r"{NAME} ko \1 diye", "entry_gave", None),
    ("ur", "entry_gave", "side", r"\{NAME\} کو " + AMT_UR + r" (دیے|دیئے|دیا)", r"{NAME} نے \1 \2", "entry_got", None),
    ("ur", "entry_got", "side", r"\{NAME\} نے " + AMT_UR + r" (دیے|دیئے|دیا)", r"{NAME} کو \1 \2", "entry_gave", None),
    ("en", "entry_gave", "side", r"^(?:I )?gave \{NAME\} (\d[\d,]*)\b", r"{NAME} gave me \1", "entry_got", None),
    ("en", "entry_got", "side", r"^\{NAME\} gave me (\d[\d,]*)\b", r"gave {NAME} \1", "entry_gave", None),
    # --- not: the money did not move (no entry at all).
    ("ur-Latn", "entry_got", "not", r"\{NAME\} ne " + AMT + r" (diye|diya)\b", r"{NAME} ne \1 nahi \2", None, "no entry: nothing moved"),
    ("ur-Latn", "entry_gave", "not", r"\{NAME\} ko " + AMT + r" (diye|diya)\b", r"{NAME} ko \1 nahi \2", None, "no entry: nothing moved"),
    ("ur", "entry_got", "not", r"\{NAME\} نے " + AMT_UR + r" (دیے|دیئے|دیا)", r"{NAME} نے \1 نہیں \2", None, "no entry: nothing moved"),
    ("en", "entry_got", "not", r"^\{NAME\} gave me (\d[\d,]*)\b", r"{NAME} did not give me \1", None, "no entry: nothing moved"),
    # --- future: the money will move (a promise, no entry).
    ("ur-Latn", "entry_got", "future", r"\{NAME\} ne " + AMT + r" (?:de )?(diye|diya)\b", r"{NAME} \1 dega", None, "no entry: a promise"),
    ("ur-Latn", "entry_gave", "future", r"\{NAME\} ko " + AMT + r" (diye|diya)\b", r"{NAME} ko \1 dunga", None, "no entry: a promise"),
    ("en", "entry_got", "future", r"^\{NAME\} gave me (\d[\d,]*)\b", r"{NAME} will give me \1", None, "no entry: a promise"),
    # --- topic: which figure.
    ("ur-Latn", "sales_today", "topic", r"\bsale\b", "munafa", "profit", None),
    ("ur-Latn", "sales_today", "topic", r"\bsale\b", "wusooli", "collected", None),
    ("ur-Latn", "profit", "topic", r"\bmunafa\b", "sale", "sales_period", None),
    ("ur-Latn", "collected", "topic", r"\bwusooli\b", "sale", "sales_period", None),
    ("en", "sales_today", "topic", r"\bsales\b", "profit", "profit", None),
    ("en", "sales_today", "topic", r"\bsales\b", "payments received", "collected", None),
    ("en", "profit", "topic", r"\bprofit\b", "sales", "sales_period", None),
]
# A sales figure for today stays today's: "aaj ka munafa" is profit (Hudhud's profit meaning covers any span), but "aaj ki sale"
# from a profit sentence is today's sales only when the sentence says today.
TODAY = re.compile(r"\b(aaj|today)\b|آج", re.I)


def partners(lang, meaning, text):
    """Every (rule, partner sentence, partner meaning or None, what the rules must say or None) of one sentence."""
    out = []
    for r_lang, r_meaning, rule, pattern, repl, to, expect in RULES:
        if r_lang != lang or r_meaning != meaning:
            continue
        new = _sub(pattern, repl, text)
        if not new:
            continue
        if to == "sales_period" and TODAY.search(new):
            to = "sales_today"
        out.append((rule, " ".join(new.split()), to, expect))
    return out


def id_problem(pid, cycle):
    """Why [pid] cannot be written as a `parent=<id>` token; None when it can. The ledger's parser (hudhud_cycle.class_tokens)
    splits a class on ; , and white space and reads key=value, and an id that is one of NON_CLAUDE_PARENTS would turn a pair
    of a Claude-written parent into a row that says its parent was not Claude's (finding C15)."""
    # NFKC first (review 1 Dec 2026, M1): class_tokens reads the full-width `＝` as `=`, so an id may not carry it either
    plain = unicodedata.normalize("NFKC", pid or "")
    if not pid or re.search(r"[;,\s=]", plain):
        return "an id is one word with no ; , = or space"
    if cycle.norm_source(pid) in cycle.NON_CLAUDE_PARENTS or plain.casefold() in cycle.NON_CLAUDE_PARENTS:
        return f"the id names a kind of writer ({sorted(cycle.NON_CLAUDE_PARENTS)}), not a row: it would claim a non-Claude parent"
    return None


def pair_class(rule, pid=None):
    """The class cell of a pair row: `pair:<rule>;label=rule` (the label is made by a rule of RULES), and `;parent=<id>` when the
    source row's id is known. Same tokens the ledger reads (hudhud_claude_input_ledger.label_problems)."""
    return f"pair:{rule};label=rule" + (f";parent={pid}" if pid else "")


def generate(rows, cycle, sets, bankmod):
    """(additions, rules, counts) for (language, meaning, sentence[, id]) rows. A partner carries the id of the FIRST source row
    that made it (a partner already made by an earlier row is not written twice)."""
    key = bankmod.key_indic if bankmod.DEFAULT_RECIPE >= 2 else bankmod.key
    bank, held = bankmod.read()
    taught = {key(t) for _, _, t in bank}
    measured = {key(t) for _, _, t in held}
    res = bankmod.OUT.parent
    for name, col in bankmod.MEASURED.items():
        for raw in (res / name).read_text(encoding="utf-8").splitlines():
            cols = raw.split("\t")
            if raw.strip() and not raw.startswith("#") and len(cols) > col:
                measured.add(key(cols[col]))
    adds, rules, counts, seen = [], [], {"refused": 0, "in_bank": 0, "measured": 0, "no_rule": 0}, set()
    for lang, meaning, text, *rest in rows:
        pid = rest[0] if rest and rest[0] else None
        if pid and id_problem(pid, cycle):
            raise ValueError(f"an id: {id_problem(pid, cycle)}")       # id-only: the cell is not echoed
        if cycle.name_problem(text, sets, cycle.ALLOWED_WORDS):
            counts["refused"] += 1
            continue
        found = partners(lang, meaning, text) if lang in LANGS else []
        if not found:
            counts["no_rule"] += 1
        for rule, new, to, expect in found:
            k = key(new)
            if k in seen:
                continue
            seen.add(k)
            if k in measured:
                counts["measured"] += 1
                continue
            if to is None:
                rules.append((lang, new, expect, f"pair:{rule}"))
            elif k in taught:
                counts["in_bank"] += 1
            else:
                adds.append((lang, to, new, "pair", pair_class(rule, pid)))
    return adds, rules, counts


def self_test():
    ok = True

    def check(cond, what):
        nonlocal ok
        if not cond:
            ok = False
            print("FAIL: " + what)
    p = {(r, s, t) for r, s, t, _ in partners("ur-Latn", "entry_gave", "{NAME} ko 500 diye")}
    check(("side", "{NAME} ne 500 diye", "entry_got") in p, "ko -> ne turns the side")
    check(("not", "{NAME} ko 500 nahi diye", None) in p, "nahi is a rule matter, never a bank label")
    check(("future", "{NAME} ko 500 dunga", None) in p, "dunga is a promise")
    check(not partners("ur-Latn", "entry_gave", "{NAME} ko 500 udhaar diye") or
          all(t != "entry_got" for _, _, t, _ in partners("ur-Latn", "entry_gave", "{NAME} ko 500 udhaar diye")),
          "with udhaar the side is not turned (either side)")
    q = {(r, s, t) for r, s, t, _ in partners("ur-Latn", "sales_today", "aaj kitni sale hui")}
    check(("topic", "aaj kitni munafa hui", "profit") in q and ("topic", "aaj kitni wusooli hui", "collected") in q, "sale -> munafa, wusooli")
    r = {(s, t) for _, s, t, _ in partners("ur-Latn", "profit", "aaj ka munafa kitna hai")}
    check(("aaj ka sale kitna hai", "sales_today") in r, "a profit sentence with today becomes today's sales, not the period's")
    e = {(s, t) for _, s, t, _ in partners("en", "entry_got", "{NAME} gave me 500")}
    check(("gave {NAME} 500", "entry_gave") in e and ("{NAME} did not give me 500", None) in e, "English side and negation")
    check(partners("hi", "entry_gave", "{NAME} को 500 दिए") == [], "Hindi waits for a native speaker's rule")
    check(partners("ur", "entry_gave", "{NAME} کو 500 دیے")[0][1] == "{NAME} نے 500 دیے", "Urdu script ko -> ne")
    cycle, sets = _load("hudhud_cycle"), _load("hudhud_sets")
    check(cycle.name_problem("Saleem ko 500 diye", sets, cycle.ALLOWED_WORDS) is not None, "a test-book name is refused")
    check(cycle.name_problem("aaj Kareem ko 500 diye", sets, cycle.ALLOWED_WORDS) is not None, "a capital word inside is refused")
    check(cycle.name_problem("aaj {NAME} ko WhatsApp par 500 bheje", sets, cycle.ALLOWED_WORDS) is None, "WhatsApp passes")
    check(cycle.name_problem("Kareem gave me 500", sets, cycle.ALLOWED_WORDS) is not None, "a name as the first word is refused too")
    adds, rules, counts = generate([("ur-Latn", "entry_gave", "{NAME} ko 500 diye"), ("en", "x", "Kareem gave me 5")], cycle, sets, sets.BANK)
    check(counts["refused"] == 1, "a name-shaped input is refused, never rewritten")
    check(all(a[3] == "pair" and a[4].startswith("pair:") for a in adds), "additions are source pair, class pair:<rule>")
    check(all(r[2].startswith("no entry") for r in rules), "rules rows say what the rules must answer")
    # --- C10: a magnitude word after the digits, and a channel after the verb.
    h = {(r, s_, t) for r, s_, t, _ in partners("ur-Latn", "entry_gave", "{NAME} ko 7 hazar diye")}
    check(("side", "{NAME} ne 7 hazar diye", "entry_got") in h and ("not", "{NAME} ko 7 hazar nahi diye", None) in h
          and ("future", "{NAME} ko 7 hazar dunga", None) in h, "C10: '7 hazar diye' gets the side, not and future partners")
    check(("side", "{NAME} ko 7 hazar diye", "entry_gave") in {(r, s_, t) for r, s_, t, _ in partners("ur-Latn", "entry_got", "{NAME} ne 7 hazar diye")}
          and ("side", "{NAME} ko 7 diye", "entry_gave") in {(r, s_, t) for r, s_, t, _ in partners("ur-Latn", "entry_got", "{NAME} se 7 liye")},
          "C10: ne -> ko with a magnitude word; the plain se-liye rule is unchanged")
    check(("side", "{NAME} ne 7 lakh diye", "entry_got") in {(r, s_, t) for r, s_, t, _ in partners("ur-Latn", "entry_gave", "{NAME} ko 7 lakh diye")},
          "C10: lakh")
    check(("side", "{NAME} نے 7 ہزار دیے", "entry_got") in {(r, s_, t) for r, s_, t, _ in partners("ur", "entry_gave", "{NAME} کو 7 ہزار دیے")},
          "C10: Urdu script ہزار")
    check(("side", "{NAME} ne 500 diye by jazzcash", "entry_got") in {(r, s_, t) for r, s_, t, _ in partners("ur-Latn", "entry_gave", "{NAME} ko 500 diye by jazzcash")},
          "C10: a channel after the verb keeps its tail")
    check(partners("ur-Latn", "entry_gave", "{NAME} ko hazar diye") == [] and partners("ur-Latn", "entry_gave", "{NAME} ko 7 foo diye") == [],
          "C10: a magnitude word alone, or an unknown word after the digits, is still no match")
    # --- C15 / TODO-2: label=rule on every pair row, parent=<id> exactly when an id was given, accepted by the ledger's own parser.
    ledger = _load("hudhud_claude_input_ledger")
    fixture = [("ur-Latn", "entry_gave", "{NAME} ko 7 hazar diye", "k2-0042"), ("ur-Latn", "entry_got", "{NAME} ne 9 hazar diye"),
               ("en", "entry_got", "{NAME} gave me 8 hazar")]
    adds, rules, counts = generate(fixture, cycle, sets, sets.BANK)
    check(len(adds) >= 2, "the pair fixture writes bank partners (else the checks below are empty)")
    check(all(cycle.class_tokens(a[4]).get("label") == "rule" and a[4].startswith("pair:") for a in adds), "no pair row without label=rule")
    by_text = {a[2]: a[4] for a in adds}
    check(by_text.get("{NAME} ne 7 hazar diye", "").endswith(";parent=k2-0042"), "parent=<id> is written when the source row had an id")
    check("parent" not in cycle.class_tokens(by_text.get("{NAME} ko 9 hazar diye", "x")) and "{NAME} ko 9 hazar diye" in by_text,
          "no parent= when no id was given")
    check(all(("parent" in cycle.class_tokens(a[4])) == (a[2].startswith("{NAME} ne 7 hazar") or a[2].startswith("{NAME} ko 7 hazar"))
              for a in adds), "parent is present exactly when an id was given")
    check(all(cycle.is_claude_input("pair", a[4]) for a in adds), "an id is not a NON_CLAUDE parent: every pair row counts as Claude-input")
    check(pair_class("side") == "pair:side;label=rule" and pair_class("not", "p1") == "pair:not;label=rule;parent=p1", "pair_class shape")
    check(all(id_problem(x, cycle) for x in ("owner", "Human", "a b", "a;b", "a,b", "a=b", "")), "an id that is a writer kind, or breaks the tokens, is refused")
    check(id_problem("k2-0042", cycle) is None, "a plain id is accepted")
    try:
        generate([("ur-Latn", "entry_gave", "{NAME} ko 7 hazar diye", "owner")], cycle, sets, sets.BANK)
        check(False, "generate refuses an id that names a writer kind")
    except ValueError:
        pass
    import contextlib
    import io
    import tempfile
    with tempfile.TemporaryDirectory() as td:
        f = Path(td) / "a.tsv"
        f.write_text("# header\n" + "".join("\t".join(a) + "\n" for a in adds), encoding="utf-8")
        parsed, bad = ledger.read_rows(f)
        got = [r for _, _, r in parsed if r]
        check(not bad and len(got) == len(adds), "the ledger reads every pair row of the fixture file")
        check(ledger.label_problems(got) == [], "the ledger's own label_problems accepts every pair row")
        check(len(ledger.claude_rows(f)[0]) == len(adds), "the ledger counts every pair row as Claude-input")
        bare = [dict(r, **{"class": "pair:side"}) for r in got]
        check(len(ledger.label_problems(bare)) == len(got), "(control) the old class without label= is refused by the ledger")
        # the command line, end to end: four columns = an id; five columns = the cycle's format, whose fourth column is no id
        src, out = Path(td) / "in.tsv", Path(td) / "out.tsv"
        src.write_text("ur-Latn\tentry_gave\t{NAME} ko 7 hazar diye\tk2-0042\nur-Latn\tentry_got\t{NAME} ne 9 hazar diye\n", encoding="utf-8")
        with contextlib.redirect_stdout(io.StringIO()):
            rc_ok = main(["--in", str(src), "--additions", str(out)])
        check(rc_ok == 0, "the command line runs on a fixture with an id column")
        cols = [l.split("\t") for l in out.read_text(encoding="utf-8").splitlines() if not l.startswith("#")]
        check(cols and all(len(c) == 5 and "label=rule" in c[4] for c in cols), "command line: every pair row has label=rule")
        check(any("parent=k2-0042" in c[4] for c in cols) and any("parent" not in c[4] for c in cols), "command line: parent only where an id was given")
        src.write_text("ur-Latn\tentry_gave\t{NAME} ko 7 hazar diye\towner\n", encoding="utf-8")
        with contextlib.redirect_stdout(io.StringIO()):
            rc_bad = main(["--in", str(src), "--additions", str(out)])
        check(rc_bad == 2, "command line: an id that names a writer kind stops the run")
    print("hudhud_pairs self-test " + ("OK" if ok else "FAILED"))
    return 0 if ok else 1


def main(argv):
    if "--self-test" in argv:
        return self_test()
    cycle, sets = _load("hudhud_cycle"), _load("hudhud_sets")
    bankmod = sets.BANK

    def arg(n):
        return argv[argv.index(n) + 1] if n in argv and argv.index(n) + 1 < len(argv) else None
    if "--massive" in argv:
        print("hudhud_pairs: --massive is a documented hook, not built (docs/hudhud-training-cycle.md): no MASSIVE data in reach")
        return 2
    paths = _load("hudhud_paths")
    for opt in ("--in", "--additions", "--rules"):
        if arg(opt):
            why = paths.protected_path_problem(arg(opt))
            if why:
                print(f"hudhud_pairs: {opt}: {why}: refused (nothing read or written)")
                return 2
    rows = []
    if arg("--in"):
        for n, raw in enumerate(Path(arg("--in")).read_text(encoding="utf-8").splitlines(), 1):
            if not raw.strip() or raw.startswith("#"):
                continue
            c = raw.split("\t")
            if len(c) >= 3:
                row = (sets.ALIASES.get(c[0], c[0]), c[1], " ".join(c[2].split()))
                # A fourth column is the source row's id ONLY in a four-column line; in the cycle's five-column format the
                # fourth column is the source word, never an id.
                pid = c[3].strip() if len(c) == 4 else ""
                if pid and id_problem(pid, cycle):
                    print(f"hudhud_pairs: --in line {n}: the id column: {id_problem(pid, cycle)}")   # id-only: no cell
                    return 2
                rows.append(row + (pid,) if pid else row)
    elif "--from-bank" in argv:
        meanings = set((arg("--meanings") or "").split(",")) - {""}
        langs = set((arg("--langs") or ",".join(LANGS)).split(","))
        bank, _ = bankmod.read()
        rows = [(l, m, t) for l, m, t in bank if l in langs and (not meanings or m in meanings)]
    else:
        print(__doc__)
        return 2
    adds, rules, counts = generate(rows, cycle, sets, bankmod)
    if arg("--additions"):
        Path(arg("--additions")).write_text(
            "# hudhud_pairs.py: language<TAB>meaning<TAB>sentence<TAB>source<TAB>class (scripts/hudhud_cycle.py's additions format)\n"
            + "".join("\t".join(a) + "\n" for a in adds), encoding="utf-8")
    if arg("--rules"):
        Path(arg("--rules")).write_text(
            "# hudhud_pairs.py: language<TAB>sentence<TAB>what the RULES must answer<TAB>rule (never bank sentences: lesson 166)\n"
            + "".join("\t".join(r) + "\n" for r in rules), encoding="utf-8")
    print(f"{len(rows)} sentences in: {len(adds)} bank partners, {len(rules)} rule partners; left out: {counts['in_bank']} already "
          f"taught, {counts['measured']} measured-set sentences, {counts['refused']} name-shaped inputs refused, "
          f"{counts['no_rule']} with no rule for their language or meaning")
    return 0


def guarded_main(argv):
    """main, with an unexpected exception said by its TYPE only and exit 2 (its message may hold a path or a cell)."""
    try:
        return main(argv)
    except Exception as exc:  # noqa: BLE001
        print(f"hudhud_pairs: stopped by an unexpected {type(exc).__name__} (its message is not printed); exit 2")
        return 2


if __name__ == "__main__":
    sys.exit(guarded_main(sys.argv[1:]))
