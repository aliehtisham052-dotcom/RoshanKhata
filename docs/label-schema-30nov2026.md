# Label schema for the money-direction pilot, the 5 kinds of data, and an "if unsure" checklist (30 Nov 2026)

Delta only. Read first and NOT repeated here: `docs/hudhud-annotation-guide.md` (invented names, side wording, "kal", GUESS/MISS),
`docs/hudhud-label-map.tsv` (meaning labels such as `entry_gave`, `entry_got`, `to_get`, `to_give`),
`docs/test-a-quota-and-evaluator-30nov2026.md` (50 cards x 10 sentences; columns `id writer language sentence meaning person amount side`
+ `card_id family script source tag checked`). This file adds no exam sentence. The examples below are labelling illustrations
only; they must never be copied into any card, dev list or sealed set. Names: Ali, Ahmad, Bilal only.

## 1. Label schema (new fields)

**One rule against double labelling:** `party` and `amount` are the existing `person` and `amount` columns (same cell, no second
copy). `cash_direction` is derived from `payer`/`payee` by a script, not typed. `meaning` and `side` keep their guide values.
Only `payer`, `payee`, `transaction_status`, `currency` and `ambiguity` are typed by hand.

| Field | Allowed values | Definition (one line) | Maps onto existing columns | Examples (illustration only) |
|---|---|---|---|---|
| payer | SHOP / PARTY / NONE / ? | Who hands the money over in the sentence | `meaning`: entry_gave means payer=SHOP; entry_got means payer=PARTY. Questions with no payer: NONE. A future, negated or conditional payment keeps who would pay (its `transaction_status` says it did not happen; reviewer's fix, ASSUMPTION, so hard-negative family 3 keeps its side). `?` forces ambiguity | "Ali ko 500 diye" -> SHOP. "Ahmad ne 700 diye" -> PARTY |
| payee | SHOP / PARTY / NONE / ? | Who receives the money | Mirror of payer (never SHOP and SHOP; never PARTY and PARTY) | "Bilal ko 300 diye" -> PARTY. "Ali ne 200 diye" -> SHOP |
| party | the invented name as written, or NONE | The one other person in the sentence | = `person` column (no new cell). Two persons in a sentence -> ambiguity=PERSON, even when it names who paid: one `party` cell cannot hold two, and payer/payee may not both be PARTY (reviewer's fix of a contradiction; the owner decides whether family F08 "Ali ne Ahmad ko diye" gets another expected answer) | "Ahmad ne 700 diye" -> Ahmad. "paise lene hain" -> NONE |
| amount | digits only, one money figure, or NONE | The money moved or asked about; a quantity (bags, kg) is never an amount | = `amount` column. Two different money figures with no clear paid one -> ambiguity=AMOUNT | "Bilal ne 1500 diye" -> 1500. "Ali ko 3 bori di" -> NONE |
| cash_direction | IN / OUT / NONE / CLARIFY | Whether cash moved into or out of the shop's hands | Derived, only when `transaction_status`=DONE: payee=SHOP -> IN; payer=SHOP -> OUT; no payer/payee or any other status -> NONE; any `?` or ambiguity -> CLARIFY. Different from `side` (TO_GET/TO_GIVE = who owes, not who paid) | "Ali ne 500 diye" -> IN. "Ahmad ko kitna dena hai" -> NONE (side=TO_GIVE) |
| transaction_status | DONE / FUTURE / NEGATED / CONDITIONAL / QUESTION / UNSTATED | Did the payment really happen, as the sentence states it | New. Only DONE can lead to a draft entry (`meaning` entry_gave/entry_got). All other values: no entry written; `meaning` is the ask or the refusal. UNSTATED -> ambiguity=STATUS | "Ali kal 500 dega" -> FUTURE. "Bilal ne paise nahi diye" -> NEGATED. "agar Ahmad de to" -> CONDITIONAL |
| currency | BOOK / NONE / SECOND | BOOK = the one currency of the book (one currency per book). NONE = no amount | New. A currency other than the book's named in the sentence (dollar, riyal; exam books taken as rupee books, ASSUMPTION) -> SECOND -> ambiguity=CURRENCY -> CLARIFY. No conversion, ever | "Ali ko 500 diye" -> BOOK. "Ahmad ne 20 dollar diye" -> SECOND |
| ambiguity | NONE / PAYER_PAYEE / PERSON / AMOUNT / STATUS / CURRENCY / OTHER | The one reason a careful shopkeeper could not say what to write | New. Any value other than NONE makes the row a CLARIFY case: the expected answer is a question back, never a guess | "Ali Ahmad ko diye" (who gave?) -> PAYER_PAYEE. "Bilal ne 500 ya 700 diye" -> AMOUNT |

**Rules (all hard):**
1. Unsure = mark `ambiguity`, row becomes CLARIFY. It is never labelled with the likelier reading and never `GUESS`.
   D15 (decided) covers side, amount and person; brief C13 (decided) covers a second currency. **Proposal, needs owner's yes:**
   STATUS and OTHER as CLARIFY, and the change to guide section 3 (a no-verb "kal" row is labelled the likelier reading and
   marked `GUESS`) for `transaction_status`. Guide section 7 is the grading scale of Hudhud's answers (OK/GUESS/MISS/NOW),
   not a labelling rule, and is not changed; on a CLARIFY row a "Taken as" (GUESS) answer is not OK (ASSUMPTION, from D15).
2. Tense and negation live only in `transaction_status`: a future, negated, conditional or asked payment writes no entry.
3. One currency per book. A second currency in one sentence is CLARIFY; no rate, no conversion.
4. Write what the sentence states, not what the book would expect. "X ne ... diye" = X paid (guide section 2, unchanged).
5. Two annotators who differ on any of these fields turn the row into `ambiguity=OTHER` until the owner reviews it (then the
   agreed value, or CLARIFY); the row is not averaged. On sealed rows both annotators are people, never Claude or any AI (D12/D24).

## 2. The 5 kinds of data

| Kind | Who writes | Where it lives | Labels needed | When used | Leak rule |
|---|---|---|---|---|---|
| Training cards (about 100-150 situation outlines) | Not decided (plan section 7 names no author). **Proposal, needs owner's yes:** owner and Claude together, invented names only; brief C10 bars Claude-written training sentences until Anthropic answers, and whether a Claude-written outline counts is the owner's call | In the repo | All fields of section 1 plus the existing columns, per card | Training and rules work | Different situations (cards) from the sealed cards. Not a split by the Test A `family` code: F01-F10 are hard-negative types that training also needs (plan section 8 item 4). A sentence near a sealed one is refused by the leak check |
| Dev set (owner's 70-100 real questions with invented names, plus the older dev lists) | Owner; older lists already in the repo | In the repo (`shared/src/jvmSharedTest/resources/hudhud/`) | Existing columns; section 1 fields on the money-direction rows | Tuning and regression only | Never quoted as accuracy; never mixed into sealed or R |
| Sealed Test A (500 sentences) | Four sources of the quota sheet (owner, second human, shopkeeper voice, non-Claude AI with human check) | OUTSIDE the repo; SHA-256 written in the decision log; owner is custodian | Existing 8 columns + the Test A columns. **Proposal, needs owner's yes:** the section 1 fields on the pilot rows (they change the column list approved with D24) | Opened once, at a gate. Brief C6 implies G1 (R is the one never opened at G1); the committed sealed guide line 4 and `docs/work-status.tsv` H8 still say the release gate (Marhala 4): owner to reconcile | Never uploaded to any AI; nothing fixed by looking at it; changed hash voids the run |
| Reserve R (small separate set for release) | Second human and owner (ASSUMPTION) | OUTSIDE the repo, apart from Test A | Same as Test A | Release check | Never opened at G1. Test A doc section B item 5 was corrected on 30 Nov 2026 to match brief C6 and plan section 7: an opened sentence is spent (dev use only, never re-sealed) and R is written afresh, never holding an opened sentence |
| Check-log queue (real-use questions, shadow mode) | The owner, by using the phone | On the phone; the owner's shared copy is read on his own PC outside the repo by `scripts/hudhud_checklog.py` (names and numbers masked) | None up front; later only the class of a mistake | After real use, to find mistake classes | Only the class of a mistake reaches Claude or the repo, never a row, name or number (annotation guide section 1); development data, never sealed |

## 3. "If unsure" checklist (annotators)

1. Cannot say who gave and who got? Set `payer`/`payee` to `?` and `ambiguity=PAYER_PAYEE`. Do not guess.
2. Not sure it happened (future, "if", "not", a question)? Set `transaction_status`; no entry is written.
3. Two persons, two amounts or two currencies and no clear one? Mark the matching `ambiguity`; the row is CLARIFY.
4. Your second reading is as good as the first? That is ambiguity, not a choice: never pick one and tag it GUESS.
5. Real name, real number or a sentence from a real book in your head? Stop, invent a new one, and tell the owner.
