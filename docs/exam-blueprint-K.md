# Exam blueprint K: goods, stock, cheques, staff, activity (1 Dec 2026, WS4)

Status: PROPOSED (docs only, WS4, D41). Families, quotas and rules only: **no sentence, no card line, no product name**. Common
rules are `docs/exam-blueprint-M2.md` section C. Tags: VERIFIED / ASSUMPTION.

## Purpose

Measure, once, that a learnt sense for group K reads the RIGHT product and does not take a quantity or unit for money, and that
gated figures (cost, supplier rate, sales of an item, staff salary) stay owner-only, before K may ship. Wrong product is a hard
zero folded into "wrong person or product" (D40, `docs/decisions-01dec2026.md:49`). VERIFIED. Outside the Fin scope today.

## Meanings covered (13)

expiring, low_stock, party_phone, goods_price, goods_stock, goods_suppliers, goods_buyers, goods_sold, cheques_status,
plans_status, staff_salary, deliveries, activity (skill map rows 28, 29, 31, 39-43, 53-57; plan group K `:36`). VERIFIED.

## Precondition

The label schema has no `product` field and the evaluator counts only side, amount, person (VERIFIED D40 text; evaluator's
hard-zero line in `scripts/hudhud_testa_eval.py` as of the 1 Dec reading). WS6 adds the field and the "product" kind to the same count (plan WS6 `:58`). **K cannot be sealed
before that code exists**, because its main gold column would have nowhere to be scored.

## Families (7 hard-negative + ordinary)

| Id | Family | Wrong answer looks like | Cards |
|---|---|---|---|
| K1 | product near-miss (brands or items that differ by a word, a strength, a pack size) | the other product | 3 |
| K2 | unit confusion (quantity vs money; pack vs piece; weight units; the shop's trade units) | a quantity read as an amount, or the wrong unit | 3 |
| K3 | price vs cost vs supplier rate (cost and rate are gated, AF:374, AF:410-413) | a gated figure to a cashier | 3 |
| K4 | facet near-miss (stock vs sold vs bought from whom vs bought by whom) | the right product, the wrong meaning | 3 |
| K5 | records near-miss (cheques vs plans vs staff salary vs deliveries vs activity) | another record's status | 3 |
| K6 | several product candidates: expected CLARIFY (brief C4, D40 "an item is matched the same way") | a guessed product | 3 |
| K7 | unseen products and other trades' goods (the owner: every shop, not only agri; CLAUDE.md "every shop, every country") | a seen product substituted | 3 |
| G | ordinary asks over the 13 meanings | - | 9 |
| | **Total** | | **30** |

Fixture book: an invented product list across several trades (from the trade word lists, not from the owner's shop), written by
the second person; hash recorded (as P's roster). Cashier replay of every K row as in S (rows K3 and the gated meanings carry it).

## Quotas (180 = 30 cards x 6)

| Source | Roman Urdu | English | Total |
|---|---|---|---|
| owner | 18 | 0 | 18 |
| second_human | 45 | 36 | 81 |
| shopkeeper_voice | 36 | 0 | 36 (PROPOSAL: shopkeepers of at least three different trades) |
| other_ai | 45 | 0 | 45 (25%) |
| **Total** | **144** | **36** | **180** |

other_ai forbidden in K7 (an outside model's "unseen" products are its common ones). Script Latin; side file for other scripts.

## Size and rule of three

sentences 180: 1.7%; cards 30: 10%; English 36: "abhi unknown"; cashier replays of gated rows: bound 3/(their count), stated
with the count.

## Hard zeros K can count (D40)

| Gate | K | How |
|---|---|---|
| (3) wrong product | YES, the main count | needs WS6's product field and evaluator kind |
| (2) wrong amount | YES (K2: a quantity or unit read as money) | evaluator amount rule |
| (5) owner figure to a cashier | YES on gated meanings (goods_suppliers, goods_sold, staff_salary, cost) | cashier replay (WS6/WS9) |
| (3) wrong person | where a party is named (goods_buyers, party_phone, cheques) | evaluator |
| (1), (4), (6), (7) | no | suites |

## Seal-check profile K

total 180; 30 x 6; quotas as the table; 144/36; {Latn}; AI cap 25%; K1-K7 x 3, G x 9; ai_family_forbidden {K7}; meanings = the
13; extra columns `product` (WS6), `unit` (PROPOSAL, `-` where none), `role_replay`, `exam`=K; card prefix `KC`; `book_sha256`.

## Attempts and least effort

Opens once at K's G1; failure needs K2-exam (M2 C.7). Owner: 18 sentences and custody. Second person: 30 card lines, the product
list, 81 sentences. Shopkeepers from three trades, 5 x 5 voice messages in all.
