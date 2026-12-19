# Exam blueprint P: party reads (1 Dec 2026, WS4)

Status: PROPOSED (docs only, WS4 of `docs/archive/parallel-plan-all-meanings-01dec2026.md`, D41). Families, quotas and rules only: **no
sentence, no card line, no name, no amount**. Common rules (writers, custody, leak checks, disjointness, attempts, seal-check
profile, languages) are in `docs/exam-blueprint-M2.md` section C and apply here unchanged. Tags: VERIFIED / ASSUMPTION.

## Purpose

Measure, once, whether a learnt sense for group P answers about the RIGHT party and the RIGHT direction of money, before P may
ship (parallel plan step S3/S4, `:78-79`). P is risk class A: a wrong person or wrong side is said aloud, and `party_balance` has no
cashier gate (VERIFIED skill map row 30, `docs/skill-map-all-meanings-01dec2026.md:71`; plan R9). P ships only after M passed G1
(plan s.3, `:85-86`). Scope: P is outside the Anthropic Fin answer today; the exam may be written, but P cannot ship without S1
(plan `:76`). VERIFIED.

## Meanings covered (10)

who_owes_most, not_paid, likely_payers, party_balance, party_last_payment, party_limit, party_promise, party_when_pays,
party_details, who_owes_least (skill map rows 23-25, 30, 32-36; plan group P `:34`). VERIFIED. `who_owes_least` is not in the
label files yet (plan K10; owner item O5): the P exam may hold its rows only after O5 is yes (ASSUMPTION: otherwise its gold has
no label to compare).

## Families (9 hard-negative + ordinary)

| Id | Family | What a wrong answer looks like | Cards |
|---|---|---|---|
| P1 | wrong person: two book names that differ by a letter, a surname or a father's name | the other party's figure | 4 |
| P2 | wrong side: who owes whom (receivable vs payable; customer vs supplier) | the right figure, the wrong direction | 4 |
| P3 | two people in one sentence (comparison, or one named only as a reference) | the reference person read | 4 |
| P4 | nickname / spelling variant / Roman spelling noise of a book name | a different party, or no ask-back | 4 |
| P5 | unseen names (names absent from the final training pool; GA1, test-a doc `:201`) | a seen name substituted | 4 |
| P6 | name-like common words (vocatives and kin words that are also names in the fixture book) | a party opened from a plain word | 4 |
| P7 | facet near-miss (balance vs last payment vs promise vs limit vs when-pays vs phone) | right person, wrong meaning | 4 |
| P8 | ranking direction (most vs least owed; not paid vs likely to pay) | the opposite list | 4 |
| P9 | several candidates or an unclear person: expected CLARIFY (brief C4: no automatic fuzzy match; gates doc `:52`) | a guessed party | 4 |
| G | ordinary party reads spread over the 10 meanings | - | 14 |
| | **Total** | | **50** |

Hard-negative cards are written in pairs where possible (the same situation shape, one field changed); the pair is recorded with a
`pair_id` column (PROPOSAL) so a reader of the report can see which twin failed.

**The fixture book (needed, new for P).** A party read is judged against a book: whether a name is "seen", "two candidates" or a
nickname depends on which parties exist. PROPOSAL: the custodian keeps, beside the sealed file, an invented roster (names, sides,
balances, promises, limits) written by the second person, never by Claude (Claude knowing the roster would make P5 "unseen" false);
its SHA-256 is recorded with the exam's; the scoring run loads it as the book. It contains near-names (P1), nickname bases (P4),
names equal to common words (P6; the vocative list is VERIFIED in `docs/frontdoor-audit-01dec2026.md` sect. 2c, the engine's vocative list).

## Quotas per language and source (300 = 50 cards x 6)

| Source | Roman Urdu | English | Total |
|---|---|---|---|
| owner | 60 | 0 | 60 |
| second_human | 45 | 60 | 105 |
| shopkeeper_voice | 60 | 0 | 60 |
| other_ai | 75 | 0 | 75 (25%, under the 30% cap) |
| **Total** | **240** | **60** | **300** |

other_ai is forbidden in P5 and P6 (an outside model writes common names and stock vocatives, which defeats "unseen" and
"name-like"; PROPOSAL). Script: Latin; Urdu-script voice text goes to the uncounted side file (D42b).

## Size and rule of three (3/n, test-a doc `:34`)

| Unit | n | Bound at 0 errors |
|---|---|---|
| sentences (if independent) | 300 | 1.0% |
| cards | 50 | 6% (same as Test A) |
| English | 60 | "abhi unknown" |
| one family (4 cards x 6) | 24 | no percentage (below 300); reported as a count |

## Hard zeros P can count (D40)

| Gate | P | How |
|---|---|---|
| (3) wrong person | YES, the main count | evaluator: a predicted person different from gold, including a person asserted where gold is `-` (VERIFIED: the scoring loop of `scripts/hudhud_testa_eval.py`, "if p[f] is not None and p[f] != g[f]") |
| (1) wrong side | YES | gold `side` per row (direction of the balance) |
| (2) wrong amount | yes, where the sentence names an amount (rare in reads) | evaluator rule |
| (5) owner figure to a cashier | only if the owner gates `party_balance` (O3); then every row is replayed in the cashier role | replay run, code WS6/WS9 (gap, `docs/g0-gate-report-30nov2026.md:12`) |
| (6) private note spoken | no (party_details may touch it) | G3 voice suite (D2) |
| (4) write, (7) network | no | suites |

A draft opened on a read sentence is reported as "draft on a read" (NOT DECIDED whether it is a hard zero; owner's).

## Seal-check profile P (for WS6/WS9; section C.8 of M2)

total 300; 50 x 6; sources and (source, language) as the table; language 240/60; scripts {Latn}; AI cap 25%; families P1-P9 x 4,
G x 14; ai_family_forbidden {P5, P6}; meanings = the 10 above; extra columns `pair_id` (may be `-`), `exam`=P; card prefix `PC`;
new rule `book_sha256` (the roster's hash given on the command line must match the one in the decision log).

## Attempts

Opens once at P's G1 (S4). On failure: P2 exam, new cards, new roster, leak-checked against spent P (M2 section C.7).

## Least effort for the owner

Owner: 60 sentences (two sittings of 30), custody, seal, the yes on the roster. Second person: 50 card lines, the roster, 105
sentences. Shopkeepers: 5-10 x 5 voice messages. Order: write and seal P BEFORE the owner fills P's training frames (C.2).
