# Label basis, group K (goods, stock, cheques, staff, activity): 13 meanings (1 Dec 2026, WS2)

Status: PROPOSED (docs only, plus one mechanical check in `scripts/hudhud_bank_relabel_check.py --neighbours`). Nothing here
labels, trains or changes a bank row. WS2 of `docs/archive/parallel-plan-all-meanings-01dec2026.md` (D41). Tags: VERIFIED or
ASSUMPTION. Every example sentence is INVENTED (`claude-input`), never training or exam data. Common facts (label author,
bank size, `labelOf` H:2212-2314, dispatch H:2339-2436, D34's scope, the rule of three) are in `docs/label-basis-P.md` s.0.

## 0. Group K facts

| Fact | Value | Source |
|---|---|---|
| Rows | 2,683 all languages; 590 ur-Latn or en; 2,093 other seven | VERIFIED C3 (label-basis-P s.8) |
| Mixed risk | B: expiring, goods_suppliers, goods_sold, cheques_status, plans_status, staff_salary, deliveries, activity (8). C: low_stock, party_phone, goods_price, goods_stock, goods_buyers (5) | skill map rows 28-57 (its gate citations spot-checked 1 Dec: AG:24-28, AB:706, AF:169/180) |
| Product and person are Kotlin's | goods meanings take the product from `whoIsNamed(goods)` via `goodsOf` (H:2330-2336), party_phone the person via `person()` (H:2331, 2371); the label only picks the facet | VERIFIED H:2330-2336, 2371, 2403-2407 |
| The label schema has no product field yet | so a wrong product cannot be counted per sentence until WS6 adds it (D40 line 49) | VERIFIED skill map s.2 point 5 |
| Money-rule boundary | 56 K rows (ur-Latn/en) read as an M meaning by the money rules: goods_suppliers 15, goods_buyers 10, staff_salary 9, deliveries 8, low_stock 5, goods_price 4, party_phone 2, plans_status 2, cheques_status 1 | VERIFIED C4 |
| Neighbour check (new, mechanical) | K.pages cluster over the bank's ur-Latn/en rows: cheques_status 46 rows 43 AGREE 0 DISAGREE 3 ABSTAIN; plans_status 46/44/0/2; staff_salary 46/39/0/7 | VERIFIED `python3 -I scripts/hudhud_bank_relabel_check.py --neighbours` (1 Dec) |

## 1. The meanings, their basis and rows

| # | meaning | class | dispatch | rows all / ur-Latn+en / other 7 | money rule fires | basis |
|---|---|---|---|---|---|---|
| 28 | expiring | B | H:2365 | 207 / 46 / 161 | 0 | R+Hm |
| 29 | low_stock | C | H:2369 | 206 / 45 / 161 | 5 | R+Hm |
| 31 | party_phone | C (personal data) | H:2371 | 206 / 45 / 161 | 2 | R+Hm, read 100% |
| 39 | goods_price | C | H:2403 | 202 / 43 / 159 | 4 | R+Hm |
| 40 | goods_stock | C | H:2404 | 203 / 44 / 159 | 0 | R+Hm |
| 41 | goods_suppliers | B | H:2405 | 206 / 45 / 161 | 15 | R+Hm |
| 42 | goods_buyers | C | H:2406 | 207 / 46 / 161 | 10 | R+Hm |
| 43 | goods_sold | B | H:2407 | 207 / 46 / 161 | 0 | R+Hm |
| 53 | cheques_status | B | H:2424 | 206 / 46 / 160 | 1 | R+Hm (neighbour rule) |
| 54 | plans_status | B | H:2425 | 207 / 46 / 161 | 2 | R+Hm (neighbour rule) |
| 55 | staff_salary | B | H:2426 | 207 / 46 / 161 | 9 | R+Hm (neighbour rule) |
| 56 | deliveries | B | H:2427 | 207 / 46 / 161 | 8 | R+Hm |
| 57 | activity | B | H:2428 | 212 / 46 / 166 | 0 | R+Hm |
| | **total** | | | **2,683 / 590 / 2,093** | **56** | |

The skill map proposed plain R for expiring, low_stock, party_phone, goods_price/stock/buyers, deliveries and activity. This
doc moves all of them to R+Hm: plain R would let a Claude-written rule over Claude-written rows stand with no person at all,
which D25(a) reads as "labels from rules, the owner or humans" only once a person accepted the rule (D34 precedent). A sample
check is the least that keeps that honest (ASSUMPTION: Claude's reading of D25; the owner may accept plain R for class C,
item K-5). party_phone is read 100% although class C: it says a named person's phone number aloud (personal data, D40's
wrong-person zero is held by Kotlin, but a wrong facet still reads a number). 45 rows, small. R+OW: not chosen (as P, S).

## 2. The rule per meaning

| meaning | decides | invented yes | invented no (what it is) |
|---|---|---|---|
| expiring | expiry ("expiry, expire, tareekh guzar rahi, purani hone wali") | "kaunsa maal expire hone wala hai" | "kaunsa maal khatam ho raha hai" ("khatam" = running OUT: low_stock; trap word) |
| low_stock | stock running low or out, no product named ("kam, thora reh gaya, khatam, reorder") | "kis cheez ka stock kam hai" | "Urea kitni bachi hai" (a product: goods_stock) |
| party_phone | a person + number ("number, phone, mobile") | "Bilal ka number do" | "dukaan ka number" (no person: shop_info, group I) |
| goods_price | a product + selling price ("rate, qeemat, kitne ki, price") | "Urea ka rate kya hai" | "Urea kitne mein aayi thi" (purchase cost: `GoodsFacet.COST` -> goods_suppliers, H:2269; gated) |
| goods_stock | a product + how much is there ("kitni hai, bachi, stock") | "Urea kitni bori bachi hai" | "kis cheez ka stock kam hai" (no product: low_stock) |
| goods_suppliers | a product + from WHOM it came ("kis SE li, supplier, company, kahan se aati") | "Urea kis se li thi" | "Urea kis NE li" (a buyer: goods_buyers - the ne/se split of D34 rule 1, here on goods) |
| goods_buyers | a product + who bought it ("kis ne li, kis kis ne khareedi") | "Urea kis kis ne khareedi" | "Urea kis se li" (supplier) |
| goods_sold | a product + how much was sold (+ window) ("kitni biki, sold") | "is hafte Urea kitni biki" | "is hafte kitna maal bika" (no product: the dispatch turns it into the shop's sales, H:2335, and `labelOf` says sales_period) |
| cheques_status | the cheque page ("cheque, chek") | "cheque ka kya haal hai" | a cheque word inside a money entry with a figure and a person (M) |
| plans_status | instalments ("qist, kist, installment, plan") | "kitni qistein baqi hain" | "Bilal ki qist kab hai" (a person: P, ASSUMPTION the engine reads it so) |
| staff_salary | staff or pay ("staff, mulazim, naukar, worker, tankhwah, salary") | "workers ki tankhwah kitni banti hai" | "staff kitne hain" (a count: `Thing.STAFF` also maps to staff_salary, H:2280 - the same label, so not a conflict) |
| deliveries | goods sent out or delivered (+ window) ("delivery, maal bheja, pohncha") | "aaj kitni delivery hui" | "aaj maal aaya" (goods came IN: a supplier bill, ASSUMPTION; trap word "aaya") |
| activity | what happened, changed or was deleted (+ window) ("kya hua, kya badla, kis ne kya kiya, delete") | "aaj khate mein kya badla" | "aaj ka khulasa" (today_summary, close pair, HudhudSenseTest.kt line 59) |

**Mechanical rule added (K.pages, `NEIGHBOURS["K.pages"]` in the script):** among cheques_status, plans_status and
staff_salary, exactly one page noun from the engine's own lists (HudhudMind LEXICON C.CHEQUE, C.PLAN, C.STAFF + C.SALARY;
Latin forms) must appear; two or none -> ABSTAIN. It is a flip detector INSIDE the cluster only (cheques <-> plans <-> staff);
it never checks a row of another meaning (control: 26 rows of meanings outside every cluster are named by some cluster
rule, e.g. activity -> staff_salary 1, help_howto -> cheques_status 1; never checked). Tests:
`scripts/test_hudhud_bank_relabel_check.py::Neighbours` (8 tests, invented fixtures, including one that every word is in
the engine's lists). Bank result: 126 AGREE, 0 DISAGREE, 12 ABSTAIN of 138. The words came from the engine, not from the
bank's rows (unlike the money rule), so the 0 DISAGREE is less self-fulfilling; it still is Claude's list over Claude's rows,
and AGREE means "no flip inside the cluster", never "label verified".

Candidate for a later mechanical rule (not built): goods_suppliers vs goods_buyers by "`{ITEM}` kis se" vs "`{ITEM}` kis ne"
(the bank writes products as `{ITEM}`, which `norm` turns into `xitem`). Not built today because "liya/li" with "se" also
means a purchase entry (M boundary, 25 rows of the two meanings trip the money rule); it needs the owner's yes on K-2 first.

## 3. Human check size

- 100% of: rows where the engine's proposal differs from or lacks the bank label; the 56 money-boundary rows; the 12
  neighbour ABSTAIN rows; all 45 party_phone rows; every row with a trap word ("khatam", "aaya", "liya/li" with a product).
- Class B meanings (8): a seeded sample of 150 remaining AGREE rows, at least 10 per meaning -> 0 wrong bounds the error at
  3/150 = 2.0% for the B part (95%, rule of three).
- Class C meanings (4 left after party_phone): a seeded sample of 60 remaining AGREE rows, at least 10 per meaning -> 3/60 =
  5.0%.
- Escalation: one wrong row in a meaning's sample -> all its AGREE rows are read.

## 4. Disagreement rule

As `docs/label-basis-P.md` section 4: the human wins; unsure -> CLARIFY; not shop talk -> out; a row read as M leaves K and is
not moved to M; `label=human`, or `label=rule` only after the owner's yes on the rule line AND an AGREE (confirmed if sampled).
For goods rows: a product the human cannot tell from the sentence (two products, or none where one is needed) -> CLARIFY,
because the product is a hard zero (D40) once WS6 counts it.

## 5. What the owner reads and says yes to

| # | Item | Effort | Rows |
|---|---|---|---|
| K-1 | The 13 rule lines (section 7) | about 6 minutes | the rule for 590 rows |
| K-2 | "kis se li" = supplier, "kis ne li" = buyer, on goods (as D34 rule 1 on money) | one yes/no | 91 rows (45 + 46) |
| K-3 | goods_sold without a product = the shop's sales (S), as the app already does | one yes/no | part of 46 rows |
| K-4 | Trap words: "khatam" (expiry or out of stock), "maal aaya" (delivery or a bill) | two answers | unknown until listed |
| K-5 | Accept plain R (no sample) for class C, or keep the 60-row sample (recommended) | one yes/no | 178 rows of C (party_phone excluded) |
| K-6 | Read: 12 neighbour ABSTAIN + 56 boundary + 45 party_phone + 150 + 60 sample + non-AGREE | about 28 minutes for at most 323 rows (overlaps counted once) (ASSUMPTION, the 182-in-15-minutes pace) + non-AGREE | 323 + n |

## 6. What stays C0

- The 2,093 rows of the other seven languages until a reader of each language checks them.
- Any goods row whose product cannot be read from the sentence (CLARIFY or out), and every goods meaning in shipping terms
  until WS6's product field exists (D40: a product label is a code change).
- staff_salary's answer has a known formula gap (skill map row 55); the label basis does not fix that, and the meaning stays
  on C0 until the answer itself is right.

## 7. Owner readout (Roman Urdu)

1. "kaunsa maal expire hone wala hai" = expiring; "kis cheez ka stock kam hai / khatam ho raha hai" = low_stock. "khatam" aap ke haan kis matlab mein? (K-4)
2. "Urea ka rate" = goods_price; "Urea kitni bachi hai" = goods_stock; "Urea kitne mein aayi thi" = khareed ki qeemat (supplier wala, sirf owner).
3. "Urea kis se li" = supplier (goods_suppliers); "Urea kis ne li" = gahak (goods_buyers). Theek? (K-2)
4. "is hafte Urea kitni biki" = goods_sold; product ka naam na ho to dukaan ki sale. Theek? (K-3)
5. cheque = cheques_status; qist = plans_status; staff / tankhwah = staff_salary.
6. "Bilal ka number" = party_phone (gahak ka number), "dukaan ka number" = shop_info.
7. "aaj kitni delivery hui" = deliveries; "aaj khate mein kya badla" = activity.

## 8. Commands

- `python3 -I scripts/hudhud_bank_relabel_check.py --neighbours` (counts; add `--neighbours-out /tmp/nb.tsv` for the
  non-AGREE rows, refused inside the repo). Tests: `python3 -I scripts/test_hudhud_bank_relabel_check.py` (24 pass, 1 Dec).
- C1-C4 of `docs/label-basis-P.md` section 8 for the row and boundary counts. The engine proposal needs the Kotlin test
  described in `docs/label-basis-S.md` section 8.
