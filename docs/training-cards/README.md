# Training cards (D85), draft of 5 Dec 2026

**Read this first, in plain words.**
- Nothing here enters any training pool before the G0 signature (D85). These cards are a document for review, not training data.
- Every label here is a PROPOSAL. A rule or a human must set (or re-check) each label before any use (D25(a)). Claude's own
  judgement is never a label or a training target.
- Text written by Claude is INPUT only (D25, D45): every row is tagged `claude-input`. It is never part of the sealed Test A,
  never part of the reserve R, and never used for a generative assistant (C5).
- The sealed situations file is kept by the owner OUTSIDE this repository. No file here contains, prints or quotes it;
  `check_cards.py` takes its path as a required argument and refuses a path inside the repo.

120 training SITUATION cards (outlines, not training sentences) for the offline assistant's pilot, written by Claude under
D85 (inside D25 and D45). Every card is `source=claude-input`, `label_source=rule-or-owner-TBD`, `label_state=PROPOSED`.
No label here is final: a rule or a human sets or re-checks every one before any training use (D25(a), brief C item 2,
docs/claude-input-rows-30nov2026.md section 3 item 3). Nothing here enters a training pool before the G0 signature (D85).
Names are placeholders (`{N}`, `{N2}`, `{ITEM}`); every number is invented; no app or assistant name appears.

Files: `cards.tsv` (header + 120 rows, tab separated, UTF-8), `checks.txt` (counts and the overlap report),
`build_cards.py` (the card specs; rebuilds cards.tsv and derives `cash_direction`), `check_cards.py` (the checks;
`python3 -I check_cards.py <path to the sealed situations file kept by the owner>`; the path is a REQUIRED argument with no
default, the file must be outside the repo, and only sealed line ids and scores are printed, never sealed text).

## Columns

| Column | Meaning |
|---|---|
| card_id | TC001-TC120 |
| group | HN = hard negative (F01-F10), ORD = ordinary money statement/question, OTHER = the other app meanings |
| family | F01-F10 (Test A family codes) or G (ordinary) |
| kind | money_statement, money_question, same_name, correction, cheque, stock, staff, reminder, settings, help, small_talk, out_of_scope, refer_scholar, voice_noise |
| trade | a `Trade` key (lower case); `general` = any shop |
| language_hint | the language of the seed hint (ur-Latn or en); a card may be written in either |
| description | one plain line: the situation |
| meaning | PROPOSED: a docs/hudhud-label-map.tsv id, or K2's `none` / `?`; `OffTopic` and `Unknown` are guide Kinds (annotation guide section 4), not map ids |
| side | TO_GET / TO_GIVE / `-` (who owes; `-` on entries, whose direction is in payer/payee) |
| payer, payee | SHOP / PARTY / NONE / ? (label schema section 1). Credit sales of goods with no cash are NONE/NONE |
| transaction_status | DONE / FUTURE / NEGATED / CONDITIONAL / QUESTION / UNSTATED; `-` for non-money rows (small talk, help, settings) |
| cash_direction | DERIVED by build_cards.py, not typed: no payer/payee -> NONE; any `?` or ambiguity -> CLARIFY; not DONE -> NONE; payee SHOP -> IN; payer SHOP -> OUT |
| person_present, amount_present | y / n / 2 (two persons or two figures) |
| amount | the one money figure, digits, or NONE |
| currency | BOOK / SECOND / NONE |
| ambiguity | NONE / PERSON / AMOUNT / PAYER_PAYEE / STATUS / CURRENCY / WINDOW (any value other than NONE makes the row CLARIFY, schema rule 1) |
| product, window | schema section 1a; `-`/NONE when absent; `{ITEM}` = any product of the book |
| decision | PROPOSED evaluator decision: ACCEPT / CLARIFY / NONE (REFUSE folds to NONE in the evaluator) |
| expected_behaviour | what a careful assistant should do; it never writes without the owner's tap and never sends anything |
| seed_hints | exactly one short INVENTED phrasing, prefixed `claude-input seed hint:`; a hint, not a training row |
| tags | angle and noise tags (direct, negation, kal_past, script_mismatch, ...) |
| label_state | PROPOSED on every row |
| uncertain | `n`, or `y:` and the reason (53 cards) |
| source / label_source | `claude-input` / `rule-or-owner-TBD` on every row |

## Counts (from checks.txt, after the 5 Dec review)

- Groups: HN 50 (F01-F10, 5 each), ORD 40, OTHER 30.
- Kind: money_statement 76, money_question 14, small_talk 4, cheque 3, correction 3, out_of_scope 3, stock 3, voice_noise 3,
  help 2, reminder 2, same_name 2, settings 2, staff 2, refer_scholar 1.
- Meaning (31 values): entry_got 30, none 26, entry_gave 24, help_howto 7, OffTopic 3, cheques_status 3, `?` 2, not_paid 2,
  and 1 each of Unknown, collected, count_products, goods_buyers, goods_price, goods_sold, likely_payers, low_stock, maker,
  party_balance, party_details, party_last_payment, party_phone, party_promise, party_when_pays, profit, salaam, sales_period,
  staff_salary, thanks, today_summary, who_are_you, who_owes_most.
- Status: DONE 68, QUESTION 22, `-` 15, FUTURE 5, NEGATED 4, UNSTATED 4, CONDITIONAL 2.
- Decision: ACCEPT 58, NONE 35, CLARIFY 27. Ambiguity: NONE 93, AMOUNT 11, PERSON 9, CURRENCY 2, PAYER_PAYEE 2, STATUS 2, WINDOW 1.
- cash_direction (all 120): NONE 60, OUT 22, IN 20, CLARIFY 18. Among the 68 DONE money cards: OUT 22, IN 20, CLARIFY 14,
  NONE 12 (goods on credit, a return kept as credit, a waiver, two non-party facts). Currency: BOOK 70, NONE 48, SECOND 2.
- OUT cards: TC002, TC004, TC005, TC051, TC054, TC055, TC056, TC057, TC060, TC061, TC065, TC066, TC070, TC080, TC081, TC082,
  TC083, TC084, TC087, TC089, TC102, TC118 (suppliers in 8 trades, a supplier advance, a part payment, a loan, a cash purchase,
  an advance returned, an overpayment refunded, a debt paid out, wages, salary, a staff advance, rent, electricity, freight).
- Trades (18): general 18, kiryana 15, hardware 10, wholesale 10, clothing 8, medical 8, agri 7, mobile 7, dairy 6,
  electronics 6, restaurant 6, tailor 4, bakery 3, furniture 3, solar 3, auto 2, footwear 2, salon 2.
- Language of the seed hint: ur-Latn 100, en 20.
- Label-consistency check (check_cards.py, new): 9 problems, all on the 5 KNOWN cards below; 0 new.

## Overlap check against the sealed 50

Method (check_cards.py): each card's seed hint and its description against each of the 50 sealed lines, with
placeholders filled by fixed stand-in names (`{N}`->ali, `{N2}`->ahmad, `{ITEM}`->khaad) so the score is not
lowered by the placeholder. Two measures: word Jaccard (lower-cased word sets) and character 3-gram Jaccard (the repo's leak
check shape, threshold 0.80, D26). The sealed text is never printed.

**Result (re-run after the review): max word Jaccard 0.444 (TC044 seed vs sealed line 7), max char 3-gram Jaccard 0.366
(TC044 vs sealed line 45).** Every pair is far under 0.80; none of the 14 rewritten cards is in either top 10.

Word overlap cannot catch a repeated SITUATION in other words, so Claude also read every card against the 50 sealed
situations (for avoidance only, never as a seed) and replaced eleven drafts that were the same situation in different
words. One seed (TC032) was reworded after its word overlap rose to 0.71.

**Residual closeness a human should judge, on the owner's own PC.** The sealed situations are not described here. Cards
that were written to sit near a sealed situation without repeating it, and that someone who knows the 50 should compare
by hand: TC015, TC017, TC026, TC056, TC084, TC104, TC105, TC114, TC115, TC116, TC117 and TC119. The repo's own
situation-tag comparison (claude-input-rows doc section 5, on the owner's PC) is still to be run.

## What a human must verify before any use

1. Every label (meaning, side, payer, payee, status, ambiguity, decision): all are PROPOSED (D25(a)).
2. The 5 KNOWN consistency exceptions and the 53 cards marked `uncertain=y` (list below), first.
3. That no card repeats a sealed situation (the residual list above), by someone who knows the 50.
4. That the seed hints are used only as hints (claude-input); a training row from them is also claude-input, tagged.
5. The trade habits assumed (monthly milk account, tailoring advance, solar instalments, harvest payment) are plan [A]
   items not yet confirmed by the owner (training-data plan section 1d).

## Cards needing a human label decision

**First, the 5 KNOWN consistency exceptions** (check_cards.py lets these through by name; every other inconsistency fails):
- TC030 waiver ("chhor diye"): an offer on tap (D53 style) but no map id and no ambiguity value fits; CLARIFY vs NONE.
- TC034 name + kal + amount, no verb; TC039 two names + amount, no verb; TC085 name + amount, no verb (D44 point 1): each has
  two or three unknowns (meaning `?`, payer `?`, status UNSTATED, PERSON) but one ambiguity cell, and K2 ties meaning `?` to
  OTHER, payer `?` to PAYER_PAYEE and UNSTATED to STATUS. The schema needs either a multi-value cell or a priority order.
- TC038 comparison of two named balances: the two-person rule forces PERSON (so CLARIFY), the situation is clear (ACCEPT).

**Second, one convention that decides 8 cards at once:** goods on credit with no cash (TC016, TC017, TC018, TC037, TC040,
TC043, TC052, TC094) are `entry_gave` with payer/payee NONE. The schema says "entry_gave means payer=SHOP"; read literally,
these would be payer SHOP and cash_direction OUT, which is false (no cash left the shop). See "Rules the cards or the schema
get wrong" below.

**Then the 53 cards marked `uncertain=y`** (exact reason in each row's `uncertain` cell):
- **No status value fits** (habit, progressive, presumptive, counterfactual, request intent): TC011, TC012, TC013, TC014,
  TC031; TC008 (double negation, now proposed ACCEPT).
- **Two-person rule**: TC036, TC037, TC038, TC040; TC084 (a reason clause "he paid twice" before the refund: one statement?).
- **One cell, two reasons**: TC034, TC039, TC042, TC044, TC045, TC085.
- **Credit sale of goods with no cash**: TC016, TC017, TC018, TC037, TC043, TC052, TC094; supplier goods TC020.
- **Amount from the book**: TC018, TC033 (and the F10 cards TC046, TC047, TC050).
- **No label-map id for a WRITE that is not a party entry** (cash sale, cash purchase, expense, wage, salary, staff advance,
  return kept as credit, waiver, stock received): TC005, TC026, TC028, TC030, TC065, TC070, TC080, TC081, TC083, TC099, TC102.
  These are proposed meaning `none` / `help_howto`, decision NONE, but the cash did move, so they carry payer/payee and a
  real cash_direction (TC028 IN; the others OUT).
- **No label-map id for a question**: TC032, TC096, TC103, TC104, TC105, TC115, TC117; TC114 (OffTopic is a guide Kind).
- **Other**: TC009 (not charging: NEGATED or a waiver), TC023 (also F10), TC024 (back-date to the named month?), TC035
  (script_mismatch is a side pass in Test A), TC055 (Qarz-e-Hasna is its own reading in the guide), TC073 ("aaj kal"),
  TC088 (D36a applied; opening-balance offer is the owner's call), TC093 (needs its before-sentence), TC120 (merged number).

## Known skews (recommendation)

- The 5 Dec review fixed the IN/OUT skew (DONE money cards: OUT 22, IN 20, was 7 vs 27). K6 (`scripts/hudhud_pairs.py`)
  should still make the mirror of each card before training; the mirror of an expense/wage card has no party entry.
- English is 20 of 120 seed hints; the plan's pool is ur-Latn 6,000 / en 3,000, so English cards may need more seeds.
- Only one window ambiguity (TC090) and no PRODUCT/GOODS ambiguity card; add if the owner wants them in the pilot.
- Questions fell from 17 to 14 (party_last_payment, party_phone and sales_period each keep one card).

## Repo points that did not match this task (for the main session)

1. The training-data plan's leak firewall item 1 says the 50 exam situations "are never opened by any generator, never
   pasted into a prompt, never used as seeds". This task told Claude (the card writer) to read them to avoid them. Claude
   read them only for avoidance and used none as a seed; the plan text and this task disagree and the owner should say
   which holds for future card work (the claude-input-rows doc section 5 puts the situation comparison on the owner's PC).
2. The label schema's "Training cards" row still says author "Not decided" and quotes C10 as barring Claude-written
   training sentences; D85 closed that (and D25/D45 replaced C10's sentence). The schema row is stale.
3. The label schema (section 1, rule 1) makes any two-person row PERSON/CLARIFY; several clear two-person cards (a staff
   collector, a comparison question) would be better ACCEPT. Owner's call (the schema itself says so for F08).
4. The K2 generator allows only one `?` among meaning/payer/status (PATA_NEEDS), but a "name + amount, no verb" row (D44
   point 1) has an unknown direction AND therefore an unknown entry meaning. TC039 and TC085 carry both `?`.
5. The label map has no id for several things the task names (cheque statements, stock received, staff advance,
   attendance, reminder history, corrections of a draft, waivers, scholar referral, off-topic); those cards use
   help_howto / OffTopic / Unknown / none as PROPOSED stand-ins.

## Rules the cards or the schema get wrong (reviewer, for the owner)

1. **cash_direction is derived from payer/payee, and the schema maps entry_gave to payer=SHOP.** A khata "I gave" is usually
   goods on credit, where no cash moves. Taken literally the schema labels every credit sale cash OUT. The cards use payer
   NONE for these (8 cards); the schema's payer row should say so in words ("goods on credit: payer/payee NONE").
2. **One ambiguity cell** cannot hold the 2-3 unknowns of a no-verb row (TC034, TC039, TC085), and K2's pairings
   (meaning `?` -> OTHER, payer `?` -> PAYER_PAYEE, UNSTATED -> STATUS) then contradict each other. A priority order
   (for example PERSON > PAYER_PAYEE > STATUS > OTHER) would settle it without a new column.
3. **Either-or amounts:** the label schema gives "500 ya 700 diye" -> AMOUNT; K2 section 12.5 gives the either-or slot
   ambiguity OTHER. The cards follow the schema (TC076); the two docs disagree.
4. **The two-person rule** (any two persons -> PERSON -> CLARIFY) also catches clear rows: a comparison question (TC038), a
   named carrier with the account stated (TC040), a staff collector (TC036). The schema itself leaves F08 to the owner.
5. **Writes with no map id**: the map has no meaning for writing an expense, a wage, a salary, a staff advance, a cash sale or
   a cash purchase (cashbook_today and staff_salary are questions). These are common cash-OUT situations; the pilot labels
   them `none`, which also hides them from the bank learner.
6. **D46 cashier rule** has no field in the schema: a card cannot say "owner only". The review wrote it into the expected
   behaviour of the 11 cards that show shop-wide figures, staff or other customers' balances; a `role` column would be cleaner.

## Review log (independent review, 5 Dec 2026)

Fixes of labels and behaviour (11 cards; 34 cards changed in all with the 9 owner-only edits and the 14 rewrites):
- TC005 buyback: meaning entry_gave -> none, decision ACCEPT -> NONE. An "I gave" on the seller's account would show him
  owing 9500 (a wrong figure); the cash out is a purchase. Cash OUT kept.
- TC008 double negation: DONE + ambiguity STATUS was self-contradictory (STATUS belongs to UNSTATED). The sentence ends
  "de diye the", so proposed DONE / ACCEPT / IN; the uncertain note says what to use if a human disagrees.
- TC012 habit: UNSTATED + STATUS with decision NONE contradicted rule 1; now FUTURE, ambiguity NONE, decision NONE.
- TC026 return kept as credit: meaning entry_got with decision NONE contradicted itself; now meaning none.
- TC028 counter cash sale: cash came in, but payer/payee were NONE; now payer PARTY (walk-in) / payee SHOP, cash IN.
- TC038: expected behaviour now says a cashier sees only the customer he collects from (D46).
- TC041: each of the two drafts is saved only on its own tap (the old text did not say).
- TC045 expense + sale: ambiguity AMOUNT with decision NONE broke rule 1; decision now CLARIFY (take them one at a time).
- TC088 owe framing: meaning to_give + UNSTATED/STATUS broke D36a (an owing STATEMENT is meaning none, status FUTURE);
  now none / FUTURE / payer SHOP (who would pay) / decision NONE.
- TC094 correction: behaviour now says the moved draft waits for the owner's tap.
- TC102 staff advance: cash left the shop but payer/payee were NONE and status `-`; now payer SHOP, DONE, cash OUT; owner only.
- TC067, TC068, TC071, TC072, TC073, TC075, TC078, TC090, TC104: "owner only (D46)" added to the behaviour (shop-wide totals,
  profit, debtor lists, collection lists); 9 behaviour edits.

Rewrites for the IN/OUT balance (14 cards, ids kept, same groups; the replaced cards were the most redundant ones):
- TC051 (customer paid ration account, duplicate of TC060/TC084) -> kiryana shop settles a wholesaler's bill.
- TC056 (tailoring advance received, duplicate of TC003) -> the advance returned on a cancelled order.
- TC057 (household paid milk account, duplicate of TC001) -> dairy shop pays its milk farmer for the month (English).
- TC060 (retailer payment, second code-switch card) -> advance sent to a company dealer for stock to come (D51), code-switched.
- TC061 (conditional, third conditional card) -> the shop pays out money it owed a customer (mirror of TC088).
- TC065 (party_last_payment, duplicate meaning of TC032) -> day labourer paid his wage (English, expense).
- TC066 (party_phone, duplicate meaning of TC092) -> accessories supplier paid by wallet (mirror of TC003's channel).
- TC070 (sales_period, duplicate meaning of TC090) -> shop rent paid (D50 rent line).
- TC080 (bridal package part payment) -> salon worker's monthly salary (D62, owner only).
- TC081 (solar instalment, duplicate of TC048) -> electricity bill paid (English, expense).
- TC083 (groceries on credit, third credit-sale card) -> freight (bilty) paid at the goods yard (D50).
- TC084 (customer paid me) -> overpayment refunded (English, "paid" only in the reason clause).
- TC089 (repair bill paid) -> part payment of a supplier's bill (two figures, the paid one clear).
- TC118 (voice number words, customer paid) -> voice number words, the shop paid a supplier.

Checks:
- check_cards.py gained a label-consistency block (meaning in the map, rule 1 both ways, entry meanings only with DONE and
  never with decision NONE, payer/payee mirror, direction vs meaning, `?`/UNSTATED/second-currency pairings, D36a, the
  owner's tap on every entry ACCEPT, "owner only" on shop-wide meanings, no write/send wording) and a floor of 18 DONE cash-OUT
  cards. Five cards are let through by name (KNOWN) as human decisions. Result: PASS.
- Overlap re-run against the sealed 50 (ids and scores only): max word Jaccard 0.444, max 3-gram 0.366, unchanged.
- No direction error (gave vs got) was found in the original 120: every entry_gave had payer SHOP or NONE and every
  entry_got payer PARTY or NONE; every ne/ko/se seed matched its payer.
