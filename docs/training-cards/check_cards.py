#!/usr/bin/env python3
"""Checks cards.tsv and writes checks.txt.

Usage: python3 -I check_cards.py SEALED_TSV
SEALED_TSV is REQUIRED: the sealed situations file kept by the owner, which lives OUTSIDE this repository. There is no default
path, and the script refuses a path that resolves inside this repository. The sealed file's text is never printed and never
written anywhere: only its line ids and scores.
Overlap: for each card, its seed hint (and its description) against every sealed line, two measures:
  word Jaccard (lower-cased word sets) and char 3-gram Jaccard (the repo's leak-check shape, threshold 0.80).
Placeholders are filled with fixed stand-in names ({N}->ali, {N2}->ahmad, {ITEM}->khaad)
so the score is not lowered by the placeholder (conservative).
"""
import collections
import csv
import re
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
CARDS = HERE / "cards.tsv"
OUT = HERE / "checks.txt"

FORBIDDEN = ["roshan", "hudhud", "innovation", "khatabook", "okcredit", "vyapar", "digikhata", "easy khata",
             "easykhata", "creditbook", "jazzcash", "easypaisa", "billy", "munshi app"]
PHONE = re.compile(r"(\+?\d[\d\s-]{8,}\d)|(\b03\d{2}\b)")
FAMILIES = [f"F{i:02d}" for i in range(1, 11)]
# docs/hudhud-label-map.tsv ids (66, copied 5 Dec 2026) + K2's none/? + the guide Kinds OffTopic/Unknown
MAP_IDS = """who_are_you abilities how_are_you can_talk address salaam hello thanks bye praise owner_name maker app_about privacy
languages name_story date_time today_summary sales_today sales_period profit to_get to_give who_owes_most who_owes_least not_paid
expiring likely_payers collected drawer low_stock party_balance party_phone party_last_payment party_limit party_promise
party_details party_when_pays entry_gave entry_got goods_price goods_stock goods_suppliers goods_buyers goods_sold shop_info
count_customers count_products bills_today invoices_today tickets_today entries_today calculator_uses app_opens cheques_status
plans_status staff_salary deliveries activity backup_status book_summary cashbook_today returns_today help_howto act_fly
act_dance act_jump""".split()
MEANINGS = set(MAP_IDS) | {"none", "?", "OffTopic", "Unknown"}
# meanings that show shop-wide figures or other customers' balances: owner only (D46 O3, D62)
OWNER_ONLY = {"today_summary", "sales_today", "sales_period", "profit", "to_get", "to_give", "who_owes_most", "who_owes_least",
              "not_paid", "likely_payers", "collected", "drawer", "goods_sold", "cashbook_today", "staff_salary", "book_summary"}
MONEY_KINDS = {"money_statement", "voice_noise", "same_name", "correction", "staff"}
# Label-consistency exceptions a human must decide (each is listed in README 'cards needing a human label decision').
KNOWN = {
    "TC030": "waiver: CLARIFY-style offer with no ambiguity value (no map id, no ambiguity fits)",
    "TC034": "name + kal + amount, no verb: status UNSTATED and payer ? but one ambiguity cell",
    "TC038": "comparison of two named balances: schema two-person rule forces PERSON, the situation is clear (ACCEPT)",
    "TC039": "two names + amount, no verb: meaning ?, payer ?, status UNSTATED, PERSON all apply; one ambiguity cell",
    "TC085": "name + amount, no verb (D44 point 1): meaning ? and payer ? together; one ambiguity cell",
}


def norm(text):
    t = text.lower().replace("claude-input seed hint:", "")
    t = t.replace("{n2}", "ahmad").replace("{n}", "ali").replace("{item}", "khaad")
    return re.sub(r"[^\w\s]", " ", t)


def words(t):
    return set(norm(t).split())


def grams(t):
    s = " ".join(norm(t).split())
    return {s[i:i + 3] for i in range(max(0, len(s) - 2))}


def jac(a, b):
    return len(a & b) / len(a | b) if a | b else 0.0


def repo_root():
    for d in [HERE, *HERE.parents]:
        if (d / ".git").exists() or (d / "CLAUDE.md").exists():
            return d
    return HERE.parent


def main():
    if len(sys.argv) != 2:
        print("usage: python3 -I check_cards.py SEALED_TSV  (the owner's sealed situations file, kept outside the repo)",
              file=sys.stderr)
        return 2
    sealed_path = Path(sys.argv[1]).expanduser().resolve()
    root = repo_root().resolve()
    if sealed_path == root or root in sealed_path.parents:
        print("refused: the sealed file must live outside the repository", file=sys.stderr)
        return 2
    if not sealed_path.is_file():
        print("refused: the sealed file path is not a file", file=sys.stderr)
        return 2
    sealed = []
    for line in sealed_path.read_text(encoding="utf-8").splitlines():
        if not line.strip():
            continue
        sid, text = line.split("\t", 1) if "\t" in line else ("?", line)
        sealed.append((sid.strip(), text))

    rows = list(csv.DictReader(CARDS.open(encoding="utf-8"), delimiter="\t", quoting=csv.QUOTE_NONE))
    out = []
    fail = []
    ids = [r["card_id"] for r in rows]
    out.append("checks.txt is written by check_cards.py; the change history is README.md, section Review log.")
    out.append(f"rows: {len(rows)}; unique ids: {len(set(ids))}")
    if len(rows) != 120 or len(set(ids)) != 120:
        fail.append("row or id count is not 120")
    for col in ("source", "label_source", "label_state"):
        vals = collections.Counter(r[col] for r in rows)
        out.append(f"{col}: {dict(vals)}")
    if any(r["source"] != "claude-input" or r["label_source"] != "rule-or-owner-TBD" or r["label_state"] != "PROPOSED"
           for r in rows):
        fail.append("a row lacks claude-input / rule-or-owner-TBD / PROPOSED")

    # forbidden words and phone-like numbers, every cell
    bad_words, bad_phone = [], []
    for r in rows:
        blob = " ".join(r.values()).lower()
        for w in FORBIDDEN:
            if w in blob:
                bad_words.append((r["card_id"], w))
        for v in r.values():
            if PHONE.search(v):
                bad_phone.append((r["card_id"], PHONE.search(v).group(0)))
    out.append(f"forbidden words found: {bad_words or 'none'} (checked: {', '.join(FORBIDDEN)})")
    out.append(f"phone-like digit runs (10+ digits or 03xx): {bad_phone or 'none'}")
    if bad_words or bad_phone:
        fail.append("forbidden word or phone-like number")
    longest = max((len(m) for r in rows for v in r.values() for m in re.findall(r"\d+", v)), default=0)
    out.append(f"longest digit run in any cell: {longest}")

    # counts
    for col in ("group", "family", "kind", "meaning", "trade", "language_hint", "transaction_status", "decision",
                "ambiguity", "cash_direction", "currency"):
        c = collections.Counter(r[col] for r in rows)
        out.append(f"\ncount by {col} ({len(c)} values):")
        for k, v in sorted(c.items(), key=lambda kv: (-kv[1], kv[0])):
            out.append(f"  {k}\t{v}")
    fam = collections.Counter(r["family"] for r in rows)
    missing = [f for f in FAMILIES if fam[f] == 0]
    out.append(f"\nfamilies F01-F10 all present: {'yes' if not missing else 'NO, missing ' + ','.join(missing)}")
    if missing:
        fail.append("missing family")
    unsure = [r["card_id"] for r in rows if r["uncertain"].startswith("y")]
    out.append(f"cards marked uncertain: {len(unsure)}")
    seeds = sum(1 for r in rows if r["seed_hints"] != "-")
    out.append(f"cards with a seed hint: {seeds} (each marked 'claude-input seed hint', at most 1 per card)")

    # label consistency (label schema section 1, K2 design section 3, D36a, D46); KNOWN = left for a human decision
    problems = []
    for r in rows:
        cid, m, amb, dec, st = r["card_id"], r["meaning"], r["ambiguity"], r["decision"], r["transaction_status"]
        pr, pe, exp = r["payer"], r["payee"], r["expected_behaviour"].lower()
        if m not in MEANINGS:
            problems.append((cid, f"meaning '{m}' is not a label-map id or none/?/OffTopic/Unknown"))
        if amb != "NONE" and dec != "CLARIFY":
            problems.append((cid, "ambiguity set but decision is not CLARIFY (schema rule 1)"))
        if dec == "CLARIFY" and amb == "NONE":
            problems.append((cid, "decision CLARIFY with no ambiguity"))
        if m in ("entry_gave", "entry_got") and st != "DONE":
            problems.append((cid, "entry meaning with a status other than DONE"))
        if m in ("entry_gave", "entry_got") and dec == "NONE":
            problems.append((cid, "entry meaning with decision NONE"))
        if (pr, pe) in (("SHOP", "SHOP"), ("PARTY", "PARTY")) or (pr == "?") != (pe == "?"):
            problems.append((cid, "payer/payee not mirrored"))
        if m == "entry_gave" and pr not in ("SHOP", "NONE", "?"):
            problems.append((cid, "entry_gave with payer PARTY (direction error)"))
        if m == "entry_got" and pr not in ("PARTY", "NONE", "?"):
            problems.append((cid, "entry_got with payer SHOP (direction error)"))
        if pr == "?" and amb != "PAYER_PAYEE":
            problems.append((cid, "payer '?' without ambiguity PAYER_PAYEE (K2 section 3)"))
        if st == "UNSTATED" and amb != "STATUS":
            problems.append((cid, "status UNSTATED without ambiguity STATUS (schema)"))
        if amb == "STATUS" and st != "UNSTATED":
            problems.append((cid, "ambiguity STATUS with a stated status"))
        if m == "?" and amb != "OTHER":
            problems.append((cid, "meaning '?' without ambiguity OTHER (K2 section 3)"))
        if (r["currency"] == "SECOND") != (amb == "CURRENCY"):
            problems.append((cid, "currency SECOND and ambiguity CURRENCY do not go together"))
        if m in ("to_get", "to_give") and st != "QUESTION":
            problems.append((cid, "to_get/to_give on a statement (D36a: an owing statement is none + FUTURE)"))
        if dec == "ACCEPT" and m in ("entry_gave", "entry_got") and "tap" not in exp:
            problems.append((cid, "an entry ACCEPT whose behaviour does not wait for the owner's tap"))
        if m in OWNER_ONLY and "owner only" not in exp:
            problems.append((cid, f"{m} shows shop figures but the behaviour does not say owner only (D46)"))
        if any(w in exp for w in ("saves it", "save it", "writes it", "sends it", "marks it")):
            problems.append((cid, "behaviour may write or send without the owner"))
    new = [(c, p) for c, p in problems if c not in KNOWN]
    out.append(f"\nlabel-consistency problems: {len(problems)} ({len(problems) - len(new)} KNOWN, left for a human decision)")
    for c, p in problems:
        out.append(f"  {c}\t{'KNOWN' if c in KNOWN else 'NEW'}\t{p}")
    if new:
        fail.append(f"{len(new)} label-consistency problem(s) not in KNOWN")
    done = [r for r in rows if r["transaction_status"] == "DONE" and r["kind"] in MONEY_KINDS]
    cd = collections.Counter(r["cash_direction"] for r in done)
    out.append(f"DONE money cards: {len(done)}; cash_direction among them: {dict(sorted(cd.items()))}")
    if cd["OUT"] < 18:
        fail.append("fewer than 18 DONE money cards with cash OUT")

    # overlap with the sealed 50
    best = []
    for r in rows:
        for field in ("seed_hints", "description"):
            text = r[field]
            if text == "-":
                continue
            ws, gs = words(text), grams(text)
            for sid, stext in sealed:
                best.append((jac(ws, words(stext)), jac(gs, grams(stext)), r["card_id"], field, sid))
    by_word = sorted(best, reverse=True)[:10]
    by_gram = sorted(best, key=lambda x: (x[1], x[0]), reverse=True)[:10]
    out.append(f"\nsealed lines read: {len(sealed)} (text not printed)")
    out.append("top 10 by word Jaccard (card, field, sealed line id, word J, 3-gram J):")
    for wj, gj, cid, field, sid in by_word:
        out.append(f"  {cid}\t{field}\tsealed#{sid}\t{wj:.3f}\t{gj:.3f}")
    out.append("top 10 by char 3-gram Jaccard:")
    for wj, gj, cid, field, sid in by_gram:
        out.append(f"  {cid}\t{field}\tsealed#{sid}\t{wj:.3f}\t{gj:.3f}")
    mw, mg = by_word[0][0], by_gram[0][1]
    out.append(f"MAX word Jaccard = {mw:.3f}; MAX char 3-gram Jaccard = {mg:.3f}; leak threshold 0.80")
    if mg >= 0.80 or mw >= 0.80:
        fail.append("overlap at or above 0.80")

    out.append("\nRESULT: " + ("PASS" if not fail else "FAIL: " + "; ".join(fail)))
    OUT.write_text("\n".join(out) + "\n", encoding="utf-8")
    print("\n".join(out[-30:]))
    return 1 if fail else 0


if __name__ == "__main__":
    sys.exit(main())
