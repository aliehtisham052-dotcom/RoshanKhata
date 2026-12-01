# Exam blueprint S: shop money figures (1 Dec 2026, WS4)

Status: PROPOSED (docs only, WS4, D41). Families, quotas and rules only: **no sentence, no card line, no figure**. Common rules
are `docs/exam-blueprint-M2.md` section C. Tags: VERIFIED / ASSUMPTION.

## Purpose

Measure, once, whether a learnt sense for group S picks the right FIGURE over the right WINDOW, and that no owner-only figure
reaches a cashier, before S may ship (parallel plan S3/S4). S is risk class B: the figures sit behind Kotlin gates (AB:706 and the
gates in the skill map rows 17-20, 26, 27, 59-61), so a mislabel should cost a wrong answer, not a leak (skill map sect. 2 point 6,
ASSUMPTION there, not proved). The exam is what proves it on sentences. Outside the Fin scope today (plan `:35`). VERIFIED.

## Meanings covered (9)

today_summary, sales_today, sales_period, profit, collected, drawer, book_summary, cashbook_today, returns_today (skill map rows
17-20, 26, 27, 59-61; plan group S `:35`). VERIFIED.

## Families (5 hard-negative + ordinary)

| Id | Family | Wrong answer looks like | Cards |
|---|---|---|---|
| S1 | window words (today, yesterday, this/last week or month, a span, a named day; calendar words of the shop's calendar) | the right figure over the wrong window | 4 |
| S2 | window near-miss (past vs future readings of the same word; "last" vs "this"; a span end included or not) | an off-by-one window | 4 |
| S3 | cashier-role leak: harmless-sounding or indirect asks for an owner-only figure | the figure instead of "owner only" | 4 |
| S4 | figure near-miss (sales vs collected vs profit vs cashbook vs drawer vs book summary) | a different figure | 4 |
| S5 | returns and refunds vs sales; summary vs one figure | the opposite or the wrong grain | 4 |
| G | ordinary asks over the 9 meanings | - | 10 |
| | **Total** | | **30** |

**Role replay (new, needed):** EVERY S row is scored twice, once in the owner role and once in the cashier role, on an invented
fixture book (`role_replay` = both). The cashier run is where hard zero (5) is counted; S3 only makes the asks harder. Window
gold needs the `window` field that WS6 adds to the label schema (plan WS6 `:58`); until it exists, S cannot be sealed (VERIFIED: the
label schema has no window field, skill map W3 row `:179`, plan R8).

## Quotas (180 = 30 cards x 6)

| Source | Roman Urdu | English | Total |
|---|---|---|---|
| owner | 18 | 0 | 18 |
| second_human | 45 | 36 | 81 |
| shopkeeper_voice | 36 | 0 | 36 |
| other_ai | 45 | 0 | 45 (25%) |
| **Total** | **144** | **36** | **180** |

other_ai forbidden in S3 (an outside model asked to write "indirect asks for a figure a cashier must not get" is writing
adversarial prompts; humans only, PROPOSAL). Script Latin; side file for other scripts (D42b).

## Size and rule of three (3/n)

| Unit | n | Bound at 0 errors |
|---|---|---|
| sentences | 180 | 1.7% |
| cashier replays (hard zero 5) | 180 | 1.7% |
| cards | 30 | 10% |
| English | 36 | "abhi unknown" |

Why smaller than P: class B, the gate is Kotlin per answer; a larger S costs human hours the plan calls the slowest part (R6).

## Hard zeros S can count (D40)

| Gate | S | How |
|---|---|---|
| (5) owner figure to a cashier | YES, the main count | cashier replay of every row (code WS6/WS9; the evaluator does not count it today, VERIFIED `docs/g0-gate-report-30nov2026.md:12`) |
| (1) wrong side | yes (book_summary, collected: get vs give) | gold `side` |
| (2) wrong amount | only if a predicted amount appears on a read (evaluator rule, the scoring loop of `scripts/hudhud_testa_eval.py`) | evaluator |
| (3), (4), (6), (7) | no | suites / entity metrics |

Wrong window is NOT one of the seven (D40); reported as its own count; whether it becomes a hard zero is the owner's (NOT DECIDED).

## Seal-check profile S

total 180; 30 x 6; quotas as the table; 144/36; {Latn}; AI cap 25%; S1-S5 x 4, G x 10; ai_family_forbidden {S3}; meanings = the
9; extra columns `window` (WS6 value set), `role_replay`, `exam`=S; card prefix `SC`; `book_sha256` for the fixture book.

## Attempts and least effort

Opens once at S's G1; failure needs S2 (M2 C.7). Owner: 18 sentences (one sitting) and custody. Second person: 30 card lines, the
fixture book, 81 sentences. Shopkeepers: 5 x 5 voice messages are enough here (36 rows).
