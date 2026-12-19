#!/usr/bin/env python3
"""Rule-based relabel check of the bank's four money-direction meanings (1 Dec 2026). No AI, no network, never writes the bank.

    python3 -I scripts/hudhud_bank_relabel_check.py                    # counts only (stdout)
    python3 -I scripts/hudhud_bank_relabel_check.py --out /tmp/x.tsv   # + the DISAGREE and ABSTAIN rows, for a human to read
    python3 -I scripts/hudhud_bank_relabel_check.py --neighbours       # + the neighbour check of groups I, K, T (docs/label-basis-*.md)

Why: the bank (shared/src/jvmSharedTest/resources/hudhud/bank.tsv) was written WITH its labels by Claude (scripts/gen_hudhud_bank.py).
Decision D25 allows a bank row into the pilot student's pool only after a RULE or a human re-checks its label. This script is the
rule. Scope (docs/archive/pilot-payment-intent-scope-01dec2026.md, option A): entry_gave, entry_got, to_get, to_give, in ur-Latn and en.

Meanings (docs/hudhud-label-map.tsv, docs/hudhud-annotation-guide.md section 2), all from the SHOP's side:
  entry_gave  a fact to write: the shop handed money or goods on credit out ("Ali ko 500 diye", "Ali took 500 on credit")
  entry_got   a fact to write: the shop received money ("Ali ne 500 diye", "got 500 from Ali")
  to_get      the ask "how much will the shop get" (lena hai, receivable, customers owe me)
  to_give     the ask "how much will the shop give" (dena hai, payable, I owe)
A sentence with a figure or a {NAME} is read as an ENTRY; one with neither is read as a FIGURE ask. The rules are ordered; the first
one that fires decides (its id is printed), the others that also fire are listed as `also`. No rule fires -> ABSTAIN.

The language of a bank row is not in bank.tsv; it is looked up from the bank's own sources (shared/hudhud/<lang>.tsv and more/),
by label + sentence. A row found in no source of ur-Latn or en is counted as `other` (not checked here).

Limits (honest): keyword rules written AFTER reading these very rows, so AGREE here is optimistic and is not proof the label is
right; two wrong readings that share a keyword both AGREE. A DISAGREE or ABSTAIN is a pointer for a person, not a verdict.
"""
import argparse
import re
import sys
import unicodedata
from collections import Counter, defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
BANK = ROOT / "shared/src/jvmSharedTest/resources/hudhud/bank.tsv"
SRC = ROOT / "shared/hudhud"
LABELS = ["entry_gave", "entry_got", "to_get", "to_give"]
LANGS = ["ur-Latn", "en"]

AGREE, DISAGREE, ABSTAIN = "AGREE", "DISAGREE", "ABSTAIN"


def norm(text):
    """The rules read: lower case, {NAME} -> xname, every figure -> num, words and digits only, single spaces."""
    t = unicodedata.normalize("NFKC", text).lower()
    t = t.replace("{name}", " xname ").replace("{item}", " xitem ")
    t = re.sub(r"\d+(?:[.,]\d+)*", " num ", t)
    return " ".join(re.findall(r"[a-z0-9]+", t))


def key(text):
    """Sameness for the language lookup: whitespace folded, case folded."""
    return " ".join(unicodedata.normalize("NFKC", text).casefold().split())


# ---------------------------------------------------------------- rules
# Each rule: (id, regex on the normalised sentence, label). Ordered: the first match decides. `NAME` is the token xname.
N = r"xname"
# Roman Urdu verb families (spelling variants of the shop's phones: dia/diya/diye/dye, udhaar/udhar/udhaar).
GIVE_V = r"(?:diye|diya|dia|dye|diy|bheje|bheja|bhej diye|bhej diya)"
CREDIT = r"(?:udhaar|udhar|udhaaar|qarz|qarza|karz|baqi|baaqi)"
TAKE_V = r"(?:liya|liye|lia|li|le gaya|le gya|le gaye|lay gaya|uthaya|utha liya|uthai|uthaye)"

ENTRY_UR = [
    # entry_got first where a "from NAME" / "NAME se" marks the payer or the sender
    ("ur.got.se", rf"\b{N} (?:se|ki taraf se|ke taraf se)\b.*\b(?:mile|mila|mili|mil gaye|mil gaya|mil gae|aaye|aya|aa gaye|aa gaya|aae|wasool|wusool|liye|liya|li|le liye|le liya)\b", "entry_got"),
    ("ur.got.mujhe_se", rf"\b(?:mujhe|mjhe) {N} se\b.*\b(?:mil|mile|aaye|aa)\b", "entry_got"),
    ("ur.got.mile_after", rf"^(?:\w+ )?(?:{N} se )?(?:mile|mila|mili|aaye|wasool|wusool) num$", "entry_got"),
    ("ur.got.mile_after2", rf"\b(?:mile|mila|mili) num\b", "entry_got"),
    # entry_gave: the party TOOK goods or money on credit ("NAME ne ... udhaar liya", "NAME ... le gaya")
    ("ur.gave.party_took", rf"\b{N}\b(?: ne)?\b.*\b(?:{CREDIT})\b.*\b(?:{TAKE_V})\b", "entry_gave"),
    ("ur.gave.party_took2", rf"\b{N}\b.*\b(?:{TAKE_V})\b.*\b(?:{CREDIT})\b", "entry_gave"),
    ("ur.gave.party_legaya", rf"\b{N}\b(?: ne)?\b.*\b(?:le gaya|le gya|le gaye|lay gaya|uthaya)\b", "entry_gave"),
    # entry_gave: the shop is the doer ("NAME ko ... diye", "main ne ... diye")
    ("ur.gave.ko", rf"\b{N} ko\b.*\b(?:{GIVE_V}|de diye|de diya|de dia|de dye|{CREDIT})\b", "entry_gave"),
    ("ur.gave.ko_after", rf"\b(?:{GIVE_V}|de diye|de diya)\b.*\b{N} ko\b", "entry_gave"),
    ("ur.gave.main_ne", rf"\b(?:main ne|maine|mene|mainey|mein ne)\b.*\b(?:{GIVE_V}|de diye|de diya|{CREDIT})\b", "entry_gave"),
    ("ur.gave.write_on_account", rf"\b{N}\b.*\b(?:khate|khatay|account|naam|nam|par|pe)\b.*\b(?:{CREDIT}|charha|chadha|charhao|chadhao|likh|likho)\b", "entry_gave"),
    ("ur.gave.write_credit", rf"\b(?:{CREDIT})\b.*\b(?:likh|likho|charha|chadha|charhao|chadhao|add|dalo)\b", "entry_gave"),
    # entry_got: the party is the doer ("NAME ne ... diye / jama / wapas / adaigi"), or money simply came
    ("ur.got.ne_paid", rf"\b{N} ne\b.*\b(?:{GIVE_V}|de diye|de diya|de dia|jama|ada|adaigi|wapas|bheje|bheja|bhej|clear|kar diye|kar diya|kiye|kiya|dye)\b", "entry_got"),
    ("ur.got.de_gaya", rf"\b{N}\b.*\b(?:de gaya|de gya|de gaye|de gayi)\b", "entry_got"),
    ("ur.got.ne_bare_verb", rf"^(?!.*\bko\b).*\b{N}\b.*\b(?:{GIVE_V})\b", "entry_got"),
    ("ur.got.generic", r"\b(?:wasool|wusool|wusooli|jama karwa|jama karwaye|adaigi|wapas kar|ada kiye|ada kar|mil gaye|aa gaye)\b", "entry_got"),
]

ENTRY_EN = [
    # entry_got: the party pays or sends; or the shop got / received / collected from the party
    ("en.got.name_paid", rf"\b{N} (?:has |had |just |also )?(?:paid|payed|deposited|cleared|returned|repaid|settled|sent|transferred|gave back|paid back|gave me|gave|pays|brought back)\b", "entry_got"),
    ("en.got.got_from", rf"\b(?:got|get|received|recieved|recvd|collected|collect|took|take|taken|receive|recd)\b.*\bfrom {N}\b", "entry_got"),
    ("en.got.payment_came", rf"\bpayment\b.*\b(?:came|coming|from|received)\b.*\b{N}\b", "entry_got"),
    ("en.got.received_ahead", rf"\b(?:received|recieved|collected)\b.*\b{N}\b", "entry_got"),
    ("en.got.paid_me", r"\b(?:paid|gave|returned|sent) me\b", "entry_got"),
    ("en.got.write_paid", rf"\bwrite (?:that )?{N} (?:paid|gave)\b", "entry_got"),
    # entry_gave: the party took on credit, or the shop gave / lent / sold
    ("en.gave.name_took", rf"\b{N} (?:has |had |just |also )?(?:took|taken|borrowed|tuk|bought|purchased|got|have taken)\b", "entry_gave"),
    ("en.gave.i_gave", r"\b(?:i|we) (?:gave|lent|lend|loaned|sold|handed|sent)\b", "entry_gave"),
    ("en.gave.gave_name", rf"\b(?:gave|given|lent|lend|loaned|sold|handed|sent|give)\b.*\b{N}\b", "entry_gave"),
    ("en.gave.on_account", rf"\b(?:put|add|write|note|enter)\b.*\bon {N} s (?:account|khata|book)\b", "entry_gave"),
    ("en.gave.write_credit", rf"\b(?:write|add|put|note|enter|mark)\b.*\b(?:udhaar|udhar|credit|on credit|loan|baqi)\b", "entry_gave"),
    ("en.gave.credit_to_name", rf"\b(?:udhaar|udhar|credit)\b.*\b(?:on|to|for) {N}\b", "entry_gave"),
]

# FIGURE asks (no figure, no name in the sentence). The counter-party and the verb decide who owes whom.
FIGURE = [
    # "others ne dena hai mujhe" / "X owe me": others owe the shop
    ("fig.get.ne_dena_mujhe", r"\bne\b.*\b(?:dena|dene|deni|dene hain|dena hai)\b.*\b(?:mujhe|mjhe|mujhko)\b", "to_get"),
    ("fig.get.owe_me", r"\b(?:owe|owes|owing)\b.*\bme\b|\bme\b.*\b(?:owe|owes)\b|\bowed to me\b|\bowe us\b", "to_get"),
    ("fig.get.pay_me", r"\b(?:pay|pays|paying|give|gives|return|returns) me\b|\bto pay me\b|\bme to (?:pay|give)\b", "to_get"),
    ("fig.give.i_owe", r"\bi owe\b|\bowe (?:to )?(?:others|suppliers|people|them|the)\b|\bwe owe\b|\bmoney is on me\b|\bon me\b|\b(?:mujh par|mujh pe|mere upar|mere sar par)\b", "to_give"),
    ("fig.get.words", r"\b(?:lena|lene|lenay|milne|milna|wasool|wusool|wusooli|wasooli|receivable|recievable|receive|to get|to take|to collect|to come|will get|will receive|outstanding|stuck|phansa|phansi|phaila|phaili|bahar|wapas aana|aana hai|aane|baqaya lena|credit given|customer balances|customers balances|money outside|have to get|to recover)\b", "to_get"),
    ("fig.give.words", r"\b(?:dena|dene|deni|payable|payble|paybal|adaigi karni|adaigi|zimme|zime|zimma|upar|liabilities|liability|debt|debts|qarza|qarz|to give|to pay|have to pay|must pay|must give|have to give|have to return|to return|pay people|pay to)\b", "to_give"),
]

OTHER_FIG_UR_GET = r"\b(?:customers|customer|gahak|gahakon|logon se|market mein|market se|people from)\b"
OTHER_FIG_UR_GIVE = r"\b(?:suppliers|supplier|companies|dealers|vendors)\b"
# A last, weaker pass for figure asks that only name the counter-party ("total udhaar market mein", "sab gahakon ka udhaar kitna hai").
FIGURE_WEAK = [
    ("fig.get.party_weak", rf"{OTHER_FIG_UR_GET}", "to_get"),
    ("fig.give.party_weak", rf"{OTHER_FIG_UR_GIVE}", "to_give"),
]

# transaction_status cues (docs/label-schema-30nov2026.md): an ENTRY row that is not a DONE fact. A pointer, never a label change.
# Roman Urdu "do" is the imperative ("likh do"), so the question words differ by language.
STATUS_CUES = [
    ("question", {"ur-Latn": r"\b(?:kya|kab|kaun|kitna|kitne|kitni)\b",
                  "en": r"\b(?:how much|did|does|is|are|was|what|who|when|why|do you)\b"}),
    ("negated", {"ur-Latn": r"\b(?:nahi|nahin|nhi|nai)\b", "en": r"\b(?:not|never|didn t|dont|don t|didnt|won t|wont)\b"}),
    ("conditional", {"ur-Latn": r"\b(?:agar)\b", "en": r"\b(?:if|unless|should|would|could)\b"}),
    ("future", {"ur-Latn": r"\b(?:dega|degi|denge|dunga|dungi|lega|legi|lenge|lunga|lungi|karega|karegi|karenge|karunga)\b",
                "en": r"\b(?:will|going to|shall|tomorrow)\b"}),
]


def figure_or_entry(norm_text):
    return "entry" if re.search(r"\b(?:xname|num)\b", norm_text) else "figure"


def rules_for(lang, kind):
    if kind == "figure":
        return FIGURE + FIGURE_WEAK
    return ENTRY_UR if lang == "ur-Latn" else ENTRY_EN


def predict(lang, sentence):
    """-> (predicted label or None, rule id or '', other labels some later rule would give, kind)"""
    t = norm(sentence)
    kind = figure_or_entry(t)
    first, rule, also = None, "", []
    for rid, rx, label in rules_for(lang, kind):
        if re.search(rx, t):
            if first is None:
                first, rule = label, rid
            elif label != first and label not in also:
                also.append(label)
    return first, rule, also, kind


def status_cues(lang, sentence):
    t = norm(sentence)
    out = [name for name, rx in STATUS_CUES if re.search(rx.get(lang, rx["en"]), t)]
    if "?" in sentence and "question" not in out:
        out.append("question")
    return out


def verdict(label, predicted):
    if predicted is None:
        return ABSTAIN
    return AGREE if predicted == label else DISAGREE


# ---------------------------------------------------------------- data
ALL_LANGS = ["en", "ur", "ur-Latn", "hi", "bn", "ar", "fa", "sd", "id"]


def read_tsv(path):
    """(label, sentence) of a `label<TAB>sentence` file."""
    return [(l, t) for _, l, t in read_rows(path)]


def read_rows(path):
    """(language or None, label, sentence). bank.tsv has two columns (language None); heldout.tsv has three, `lang label sentence`."""
    rows = []
    for raw in path.read_text(encoding="utf-8").splitlines():
        if not raw.strip() or raw.startswith("#"):
            continue
        cols = raw.split("\t")
        lang = None
        if len(cols) >= 3 and cols[0].strip() in ALL_LANGS:
            lang, cols = cols[0].strip(), cols[1:]
        label, text = cols[0].strip(), " ".join("\t".join(cols[1:]).split())
        if label and text:
            rows.append((lang, label, text))
    return rows


def language_index(src):
    """(label, key(sentence)) -> set of languages whose source files hold it (all nine are read, so a shared sentence is seen)."""
    idx = defaultdict(set)
    for path in sorted(list(src.glob("*.tsv")) + list((src / "more").glob("*.tsv"))):
        lang = path.stem
        for label, text in read_tsv(path):
            idx[(label, key(text))].add(lang)
    return idx


def check(bank_path, src):
    idx = language_index(src)
    results = []  # dicts
    other = Counter()
    for given, label, text in read_rows(bank_path):
        if label not in LABELS:
            continue
        langs = {given} if given else idx.get((label, key(text)), set())
        mine = [l for l in LANGS if l in langs]
        if not mine:
            other[label] += 1  # a language out of scope, or a row no source holds
            continue
        lang = mine[0] if len(mine) == 1 else "+".join(mine)
        pred, rule, also, kind = predict(mine[0], text)
        res = verdict(label, pred)
        row = {"lang": lang, "label": label, "pred": pred or "-", "verdict": res, "rule": rule or "-",
               "also": ",".join(also) or "-", "kind": kind, "sentence": text, "shared_lang": len(langs) > 1}
        row["cues"] = status_cues(mine[0], text) if label.startswith("entry_") else []
        results.append(row)
    return results, other


FLIP = {"entry_gave": "entry_got", "entry_got": "entry_gave", "to_get": "to_give", "to_give": "to_get"}


def flipped(results):
    """Sensitivity probe, in memory only: give every row the OPPOSITE label and see how many the rule would catch."""
    c = Counter()
    for r in results:
        c[verdict(FLIP[r["label"]], None if r["pred"] == "-" else r["pred"])] += 1
    return c


def control(bank_path, src):
    """Rows of OTHER meanings (party_balance, collected, not_paid ...) in ur-Latn / en that a rule still gives one of the four labels.
    Not a defect of the check (those rows are never checked); it shows the rules are direction cues, not a classifier of the meaning."""
    idx = language_index(src)
    seen = fired = 0
    for given, label, text in read_rows(bank_path):
        if label in LABELS:
            continue
        langs = {given} if given else idx.get((label, key(text)), set())
        mine = [l for l in LANGS if l in langs]
        if not mine:
            continue
        seen += 1
        if predict(mine[0], text)[0]:
            fired += 1
    return seen, fired


def summarise(results, other):
    lines = []
    per = Counter((r["lang"], r["label"]) for r in results)
    ver = Counter((r["lang"], r["label"], r["verdict"]) for r in results)
    lines.append("rows per language and label, then AGREE / DISAGREE / ABSTAIN")
    for lang in LANGS:
        for label in LABELS:
            n = per[(lang, label)]
            lines.append(f"  {lang:8s} {label:11s} rows {n:4d}  AGREE {ver[(lang, label, AGREE)]:4d}  "
                         f"DISAGREE {ver[(lang, label, DISAGREE)]:4d}  ABSTAIN {ver[(lang, label, ABSTAIN)]:4d}")
    tot = Counter(r["verdict"] for r in results)
    lines.append(f"  TOTAL rows {len(results)}  AGREE {tot[AGREE]}  DISAGREE {tot[DISAGREE]}  ABSTAIN {tot[ABSTAIN]}")
    for lang in LANGS:
        sub = [r for r in results if r["lang"] == lang]
        t = Counter(r["verdict"] for r in sub)
        lines.append(f"  {lang:8s} total {len(sub):4d}  AGREE {t[AGREE]}  DISAGREE {t[DISAGREE]}  ABSTAIN {t[ABSTAIN]}")
    conf = Counter((r["label"], r["pred"]) for r in results if r["verdict"] == DISAGREE)
    lines.append("DISAGREE: bank label -> rule prediction")
    for (a, b), n in sorted(conf.items()):
        lines.append(f"  {a} -> {b}: {n}")
    shared = sum(1 for r in results if r["shared_lang"])
    lines.append(f"rows whose sentence is also in another language's source: {shared}; "
                 f"in-scope-label rows of other languages (not checked): {sum(other.values())}")
    cue = Counter(c for r in results for c in r["cues"])
    cued = sum(1 for r in results if r["cues"])
    lines.append(f"entry rows with a transaction_status cue (not a plain DONE statement?): {cued}  {dict(cue)}")
    rules = Counter(r["rule"] for r in results if r["rule"] != "-")
    lines.append("rule hits: " + ", ".join(f"{k}={v}" for k, v in sorted(rules.items())))
    fl = flipped(results)
    lines.append(f"sensitivity (labels flipped in memory, direction opposite): caught as DISAGREE {fl[DISAGREE]}, "
                 f"ABSTAIN {fl[ABSTAIN]}, missed as AGREE {fl[AGREE]} of {len(results)}")
    return "\n".join(lines)


def write_out(results, out):
    head = "verdict\tlang\tlabel\trule_predicts\trule_id\talso\tstatus_cues\tsentence"
    body = []
    for r in results:
        if r["verdict"] == AGREE:
            continue
        body.append("\t".join([r["verdict"], r["lang"], r["label"], r["pred"], r["rule"], r["also"],
                               ",".join(r["cues"]) or "-", r["sentence"]]))
    Path(out).write_text(head + "\n" + "\n".join(body) + ("\n" if body else ""), encoding="utf-8")
    return len(body)


# ---------------------------------------------------------------- neighbour check (WS2, 1 Dec 2026; docs/label-basis-{I,K,T}.md)
# For a few clusters of NEIGHBOUR meanings, one page noun (or one action verb, one greeting word) decides which neighbour a row
# is. The words are copied from the ENGINE's own lists, Latin forms only (ur-Latn / en), never from the bank's rows:
#   HudhudMind.kt LEXICON C.BILL, C.INVOICE, C.TICKET, C.ENTRY, C.CALCULATOR, C.OPEN, C.CHEQUE, C.PLAN, C.STAFF, C.SALARY;
#   Hudhud.kt ACT_FLY / ACT_DANCE / ACT_JUMP (lines 2918-2922), SALAAM (4839), THANKS (4986), BYE (4999).
# Scope: only rows whose bank label is a member of the cluster; the check says which member the words point at. It is a FLIP
# DETECTOR inside the cluster (bills <-> invoices, fly <-> jump), not a classifier of the meaning: a row of another meaning is
# never checked (see neighbour_control). Exactly one member must fire, else ABSTAIN. A member marked `verb` (app_opens: "khola",
# "open") yields to a noun member that also fires ("calculator kitni baar khola" is calculator_uses). Under D25 these lists are
# still Claude-written engine data: they become a label basis only after the owner reads and accepts them (as D34 did for 1-5).
NEIGHBOURS = {
    "I.counts": [
        ("bills_today", ["bill", "bills", "bil", "parchi"], False),
        ("invoices_today", ["invoice", "invoices", "anvoice", "document", "documents"], False),
        ("tickets_today", ["ticket", "tickets", "counter", "pos", "receipt", "receipts"], False),
        ("entries_today", ["entry", "entries", "indiraj", "indraj", "len den", "lain dain", "lein dein", "lena dena",
                           "transaction", "transactions", "sauda", "saude"], False),
        ("calculator_uses", ["calculator", "calculater", "calcolator", "calc", "calculation", "calculations"], False),
        ("app_opens", ["khuli", "khula", "khola", "kholi", "khole", "khulti", "open", "opened", "opens"], True),
    ],
    "K.pages": [
        ("cheques_status", ["cheque", "cheques", "chek"], False),
        ("plans_status", ["qist", "qisht", "kist", "qistein", "qiston", "installment", "installments", "instalment",
                          "plan", "plans"], False),
        ("staff_salary", ["staff", "mulazim", "mulazmeen", "mulazmin", "worker", "workers", "employee", "employees", "naukar",
                          "karigar", "kaarigar", "salesman", "tankhwah", "tankhah", "tankha", "tankhwa", "salary", "salaries",
                          "wages"], False),
    ],
    "T.acts": [
        ("act_fly", ["fly", "urr", "udo", "uro"], False),
        ("act_dance", ["dance", "naach", "naacho", "nacho"], False),
        ("act_jump", ["hop", "jump", "uchhal", "uchlo"], False),
    ],
    "T.greet": [
        ("salaam", ["assalam", "asalam", "assalamu", "assalamualaikum", "asalamualaikum", "salam", "salaam", "aoa", "slam"], False),
        ("thanks", ["shukriya", "shukria", "shukarya", "shukriyah", "thanks", "thank you", "thank u", "thanku", "thx",
                    "jazakallah", "jazak allah", "meharbani", "mehrbani"], False),
        ("bye", ["allah hafiz", "allah hafez", "khuda hafiz", "khudahafiz", "allahhafiz", "fi amanillah", "bye", "bye bye",
                 "goodbye", "good bye", "good night", "see you", "phir milenge", "phir milte"], False),
    ],
}


def _hits(words, t):
    return any(re.search(r"\b" + re.escape(w) + r"\b", t) for w in words)


def neighbour_predict(cluster, sentence):
    """-> (predicted member or None, members that fired). Exactly one member must fire; a `verb` member yields to one noun."""
    t = norm(sentence)
    fired = [(m, verb) for m, words, verb in NEIGHBOURS[cluster] if _hits(words, t)]
    nouns = [m for m, verb in fired if not verb]
    names = [m for m, _ in fired]
    if len(fired) == 1:
        return names[0], names
    if len(nouns) == 1 and len(fired) == len(nouns) + 1:
        return nouns[0], names
    return None, names


def cluster_of(label):
    for c, members in NEIGHBOURS.items():
        if label in {m for m, _, _ in members}:
            return c
    return None


def neighbour_check(bank_path, src):
    """Bank rows (ur-Latn / en) whose label is a member of a cluster -> AGREE / DISAGREE / ABSTAIN against the cluster rule."""
    idx = language_index(src)
    out = []
    for given, label, text in read_rows(bank_path):
        c = cluster_of(label)
        if c is None:
            continue
        langs = {given} if given else idx.get((label, key(text)), set())
        mine = [l for l in LANGS if l in langs]
        if not mine:
            continue
        pred, fired = neighbour_predict(c, text)
        out.append({"cluster": c, "lang": "+".join(mine), "label": label, "pred": pred or "-", "verdict": verdict(label, pred),
                    "fired": ",".join(fired) or "-", "sentence": text})
    return out


def neighbour_control(bank_path, src):
    """Rows of meanings OUTSIDE every cluster (ur-Latn / en) on which some cluster rule still names a member (never checked)."""
    idx = language_index(src)
    seen = fired = 0
    for given, label, text in read_rows(bank_path):
        if cluster_of(label) is not None:
            continue
        langs = {given} if given else idx.get((label, key(text)), set())
        if not any(l in langs for l in LANGS):
            continue
        seen += 1
        if any(neighbour_predict(c, text)[0] for c in NEIGHBOURS):
            fired += 1
    return seen, fired


def neighbour_summary(rows):
    lines = ["neighbour check (one noun/verb decides inside a cluster; engine word lists, Latin forms)"]
    for c, members in NEIGHBOURS.items():
        for m, _, _ in members:
            sub = [x for x in rows if x["label"] == m]
            v = Counter(x["verdict"] for x in sub)
            lines.append(f"  {c:9s} {m:16s} rows {len(sub):4d}  AGREE {v[AGREE]:4d}  DISAGREE {v[DISAGREE]:4d}  ABSTAIN {v[ABSTAIN]:4d}")
    v = Counter(x["verdict"] for x in rows)
    lines.append(f"  NEIGHBOUR TOTAL rows {len(rows)}  AGREE {v[AGREE]}  DISAGREE {v[DISAGREE]}  ABSTAIN {v[ABSTAIN]}")
    conf = Counter((x["label"], x["pred"]) for x in rows if x["verdict"] == DISAGREE)
    for (a, b), n in sorted(conf.items()):
        lines.append(f"  DISAGREE {a} -> {b}: {n}")
    return "\n".join(lines)


def write_neighbour_out(rows, out):
    head = "verdict\tcluster\tlang\tlabel\trule_predicts\tfired\tsentence"
    body = ["\t".join([x["verdict"], x["cluster"], x["lang"], x["label"], x["pred"], x["fired"], x["sentence"]])
            for x in rows if x["verdict"] != AGREE]
    Path(out).write_text(head + "\n" + "\n".join(body) + ("\n" if body else ""), encoding="utf-8")
    return len(body)


def _outside_repo(path, flag):
    o = Path(path).expanduser().resolve()
    if o == ROOT or ROOT in o.parents:
        print(f"hudhud_bank_relabel_check: {flag} must be OUTSIDE the repository (the file carries sentence text)", file=sys.stderr)
        return False
    return True


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--bank", default=str(BANK), help="bank.tsv (read only)")
    ap.add_argument("--src", default=str(SRC), help="folder of the per-language sources (to find each row's language)")
    ap.add_argument("--out", default=None, help="write the DISAGREE and ABSTAIN rows here (with sentence text: keep it outside the repo)")
    ap.add_argument("--neighbours", action="store_true", help="also run the neighbour check (clusters I.counts, K.pages, T.acts, T.greet)")
    ap.add_argument("--neighbours-out", default=None, help="write the neighbour check's DISAGREE and ABSTAIN rows here (outside the repo)")
    a = ap.parse_args(argv)
    bank, src = Path(a.bank), Path(a.src)
    if not bank.exists() or not src.is_dir():
        print(f"hudhud_bank_relabel_check: missing {bank} or {src}", file=sys.stderr)
        return 2
    if a.out and not _outside_repo(a.out, "--out"):
        return 2
    if a.neighbours_out and not _outside_repo(a.neighbours_out, "--neighbours-out"):
        return 2
    results, other = check(bank, src)
    print(summarise(results, other))
    seen, fired = control(bank, src)
    print(f"control: rows of OTHER meanings in ur-Latn/en: {seen}; a direction rule fires on {fired} of them (never checked)")
    if a.out:
        n = write_out(results, a.out)
        print(f"wrote {n} DISAGREE/ABSTAIN rows to {a.out}")
    if a.neighbours or a.neighbours_out:
        rows = neighbour_check(bank, src)
        print(neighbour_summary(rows))
        nseen, nfired = neighbour_control(bank, src)
        print(f"neighbour control: rows of meanings outside every cluster in ur-Latn/en: {nseen}; a cluster rule names a member "
              f"on {nfired} of them (never checked)")
        if a.neighbours_out:
            n = write_neighbour_out(rows, a.neighbours_out)
            print(f"wrote {n} neighbour DISAGREE/ABSTAIN rows to {a.neighbours_out}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
