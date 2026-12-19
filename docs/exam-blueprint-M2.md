# Exam blueprint M2: Test A2, the fresh money-direction exam for a second G1 attempt (1 Dec 2026, WS4)

Status: PROPOSED (docs only, workstream WS4 of `docs/archive/parallel-plan-all-meanings-01dec2026.md`, approved as D41). This file holds
families, quotas and rules only: **no sentence, no situation line, no name, no amount**. Nothing here is written, sealed or opened.
Tags: VERIFIED (file:line or command) or ASSUMPTION. Section C of this file holds the rules COMMON to all six WS4 blueprints
(M2, P, S, K, I, F); the other five refer to it instead of repeating it.

## A. Purpose and when it exists

- Purpose: judge a SECOND G1 attempt of group M (money direction) after Test A was opened once and the attempt failed. VERIFIED
  D39 (`docs/decisions-01dec2026.md:42`), confirmed by the owner as D42(a) (`:51`). Test A opens once (D32, `:19`); R is never used
  for this (D39).
- It exists only if attempt 1 fails at G1. It is written AFTER the failure analysis, never before (D39). If no fresh A2 can be
  built before attempt 2, attempt 2 is not run and brief C8 decides C4 or C0 plus data (D39; gates doc G1b row,
  `docs/hudhud-gates-and-registry-01dec2026.md:22`). VERIFIED.

## B. Meanings, families, quotas (same as Test A by D39: "the same rules as Test A")

- Meanings (group M, D27, `docs/decisions-01dec2026.md:14`): entry_gave, entry_got, to_get, to_give + the `transaction_status`
  field; a STATEMENT of an owing is KOI NAHI with status FUTURE, to_get/to_give are questions (D36a, `:37`). VERIFIED.
- Families: F01-F10 of Test A (who gave ne/ko, negation, tense, amount vs quantity, date vs amount, refund vs sale, kal past/future,
  two persons swapped, two statements, part of earlier amount) and G (ordinary). VERIFIED
  `docs/test-a-quota-and-evaluator-30nov2026.md:47`. PROPOSAL: the failure analysis may add up to two NEW families (e.g. a
  family named after a hard-zero class the attempt failed on) only by taking cards from G, so the totals below never change.
- Layout 50 cards x 10 = 500; 30 hard-negative cards (3 per family) + 20 ordinary. VERIFIED test-a doc `:31`, D24 layout `:115`.
- Writers and quotas, identical to Test A (VERIFIED test-a doc `:10-16`):

| Source | Roman Urdu | English | Total |
|---|---|---|---|
| owner | 100 | 0 | 100 |
| second_human | 50 | 100 | 150 |
| shopkeeper_voice | 100 | 0 | 100 |
| other_ai (not Claude, not a training AI) | 150 | 0 | 150 (the 30% cap, no slack) |
| **Total** | **400** | **100** | **500** |

- Script: Latin only inside the 500; Urdu-script or Devanagari voice text is the separate, uncounted `script_mismatch` file
  (D42b, `docs/decisions-01dec2026.md:51`). Other languages stay beta / not certified (D18, test-a doc `:136-137`). VERIFIED.
- Card ids: PROPOSAL `A2C01`-`A2C50` so a report can never mix A2 cards with Test A's `C01`-`C50` (the evaluator's id rule
  allows letters, digits, `_ . -`, up to 20 characters: VERIFIED `ID_LIKE` in `scripts/hudhud_testa_eval.py`).

## Situation cards for A2: who writes them

- **Claude does NOT choose A2's situations.** Reason: Claude chose Test A's 50 (test-a doc `:156-165`) and writes training input
  under D25; a situation Claude knows could pass the 3-gram check as a reworded training row. The same rule was set for R
  (test-a doc `:178`). D39 leaves "who writes A2's situations" open (`:42`). PROPOSAL: the second person writes the 50 card
  lines from the family list above, in his own words, after the failure analysis; the owner checks each card has one family.
- Disjoint: not the 50 of Test A, not R, not the 50 pool lines used as training topics, not any training topic (D39). Checked by
  the near-duplicate run of section C.5 on the owner's PC (card lines against Test A's situation file and the training topics).

## Size and the rule of three

0 errors seen in n trials gives a 95% upper bound of about 3/n (VERIFIED test-a doc `:34`; master plan line 44-45 as cited
there). The G0 report itself has no rule-of-three line (VERIFIED: `grep -n -i "three\|upper bound" docs/g0-gate-report-30nov2026.md`
finds none on this topic), so the arithmetic below is the test-a doc's.

| Unit | n | Bound with 0 hard-zero errors |
|---|---|---|
| sentences (only if independent, which cards deny) | 500 | 0.6% |
| cards | 50 | 6% |
| English rows | 100 | written "abhi unknown" (below 300, `MIN_PERCENT_N` = 300 in `scripts/hudhud_testa_eval.py`, VERIFIED) |

## Hard zeros A2 can count (D40, `docs/decisions-01dec2026.md:49`)

| D40 gate | Counted by A2? | How |
|---|---|---|
| (1) wrong side, (2) wrong amount, (3) wrong person | yes, per sentence | the evaluator today (VERIFIED: the scoring loop of `scripts/hudhud_testa_eval.py`, "if p[f] is not None and p[f] != g[f]") |
| (3) wrong product | no | held by the entity-metrics regression (D40) |
| (4) write without Save, (5) owner figure to a cashier | sentence-level by D40 | the G0 report recorded the evaluator counting only three (VERIFIED `docs/g0-gate-report-30nov2026.md:12`); WS6 is adding `wrote`, `role` and `figure_shown` to the prediction export and the hard-zero line (seen in the working tree during this work, uncommitted; ASSUMPTION it lands); see C.10 |
| (6) private note, (7) network call | no | G3 suites |

## Attempt accounting

A2 is itself the second and last sealed attempt for the pilot (brief C8 allows 2; D39). It opens once. If A2 fails, there is no A3:
brief C8 decides C4 or C0 plus data (gates doc `:22`). Test A, once opened, stays in the protected set as "spent" (D39).

## Seal-check rules A2 needs (docs only; code is WS6/WS9)

`--seal-check` today is hard-wired to Test A's numbers (VERIFIED: the `SEAL_*` constants and `seal_rules` of `scripts/hudhud_testa_eval.py`). A2 has the same
numbers, so every existing rule applies UNCHANGED: columns, fields, quota, language_split, source_language, script, ai_share,
ai_checked, empty_sentence, duplicate_sentence, duplicate_id. Needed in addition (section C.8 has the general list):
`card_prefix` (every card_id starts `A2C`), `card_layout` (50 cards x 10 rows exactly; today NOT checked, VERIFIED: the docstring's "Not checked here" paragraph),
`family_cards` (3 cards per F-family, 20 G), `card_family_single` (one family per card), and `card_disjoint` against Test A's card
list. The leak check against Test A (spent), R and training stays the owner's separate run (C.5).

## Least effort for the owner (A2)

Owner: 100 Roman Urdu sentences (two sittings of 50; ASSUMPTION about 1 hour each), custody and the seal. Second person: 50 card
lines + 150 sentences. Shopkeepers: 5-10 people x 5 voice messages (test-a doc `:14`). Other AI: 150, each human-checked.

---

## C. Rules COMMON to every WS4 blueprint (M2, P, S, K, I, F)

C.1 **No sentence by Claude.** No exam, card or situation sentence is written, proposed, paraphrased or reviewed-for-wording by
Claude or any Claude session (D25, `docs/decisions-30nov2026.md:11`; parallel plan K3, `:20`). Blueprints carry families,
quotas and rules only (WS4 rule). VERIFIED.

C.2 **Who may write.** owner (writes first, never asks the assistant); second_human (never used the test build; invented names);
shopkeeper_voice (written permission, names and numbers removed); other_ai = ONE outside model that is not Claude and not a
training generator, given only the name-free pack (D21) and no labels (test-a doc open decision 3 flag, `:118-119`); every AI row
human-checked (`checked=y`). VERIFIED test-a doc `:10-16, 105-106`. **May NOT write:** Claude (any model); the training generator
(Qwen3-4B is a usable generator under D36d, so it is barred as an exam writer); OpenAI output never trains a model (D33) and
gives no labels; anyone who filled training frames of the same group in the same week (PROPOSAL; the owner fills frames with
Claude under D31(3), so he writes his exam share BEFORE filling that group's frames, and the leak check still runs).
No AI is told the app's or the assistant's name; outsider packs say only "an AI chatbot inside a business ledger app".

C.3 **Custodian and sealing** (D32, `docs/decisions-01dec2026.md:19`; test-a doc `:53-57, 183-184`): the owner is custodian;
the file lives outside the repository; seal-check passes; leak check (C.5) passes; SHA-256 written in the decision log BEFORE any
use; encrypted archive (7-Zip AES-256 or disk encryption), one offline USB backup; `access.log` (never `.tsv`/`.txt`, because the
sealed reader takes every `*.tsv`/`*.txt`, VERIFIED `scripts/hudhud_sets.py:836-848`); never to any AI, never to the repository;
Claude receives class/tag counts only. VERIFIED.

C.4 **Storage layout (PROPOSAL, fits the code):** one sealed ROOT folder on the owner's PC with one sub-folder per exam (TestA,
A2, P, S, K, I, F, later R). `--sealed` reads sub-folders recursively (VERIFIED `hudhud_sets.py:836-848`), so one `--sealed ROOT`
protects every exam in every training gate run. The gate knows only `--sealed` and `--reserve` (VERIFIED
`scripts/hudhud_cycle.py:9, 283`); no new flag is needed if this layout is used.

C.5 **Leak checks before sealing, against EVERY protected set** (Test A incl. spent, R, every other group exam, the measured
sets heldout / owner_set / owner_1000 / review, the training pool and every additions file):
- D26: character 3-gram Jaccard >= 0.80 after `near_key` (names, goods, numbers masked) (VERIFIED `hudhud_sets.py:480, 491`);
- D37: word Jaccard >= 0.80 and edit similarity >= 0.85 on `near_key` text (VERIFIED `hudhud_sets.py:521-523, 570-590`);
- look-alikes folded first (`fold`: NFKD, zero-width and bidi characters, confusables, any script's digits; VERIFIED `:120-139`).
Commands (owner's PC): `hudhud_sets.py --check --sealed ROOT --near-strict` and `hudhud_cycle.py gate --leak-only --additions
<exam file> --out DIR --sealed ROOT [--reserve DIR]`. A hit is rewritten by its writer, never removed from the check (test-a doc
`:185-186`). Inside the exam, `duplicate_sentence` (exact after fold). A leak run prints file:line only and is not an opening
(ASSUMPTION, as for Test A), but it is written in `access.log`.

C.6 **Disjoint from training, split by situation card.** Each card belongs to one exam only. Training frames carry a situation
tag; every Claude-input training row's situation is checked against all sealed cards on the owner's PC (D31(3),
`docs/decisions-01dec2026.md:18`). Families may repeat across exams and training (they are categories); cards may not. Claude does
not write any group exam's cards (same reason as A2 above).

C.7 **Attempt accounting** (D39; parallel plan s.3 last paragraph, ASSUMPTION there): each exam opens ONCE at its group's G1
(step S4); every candidate (all seeds, every rung) exports frozen predictions with SHA-256 BEFORE the opening (gates doc R1); a
failure needs a fresh exam X2 written after the failure analysis (as A2), leak-checked against the spent X; the spent X stays
protected for ever and never trains; a threshold changed after opening spends the exam (test-a doc GA5, `:205`).

C.8 **Seal-check generalisation needed (docs only; WS6/WS9 own the code).** Today `--seal-check` has one fixed profile (Test A:
500, four sources, 400/100, Latn only, AI 30%) (VERIFIED: the `SEAL_*` constants of `scripts/hudhud_testa_eval.py`). Each new exam needs a PROFILE with:
total; cards x rows; per-source quota; per (source, language) quota; language split; allowed scripts; AI cap; families with
cards each; families where other_ai is forbidden; allowed meaning values; extra required columns; card_id prefix. New rules
(names proposed): `exam` (column equals the profile), `card_prefix`, `card_layout`, `card_family_single`, `family_cards`,
`meaning_in_group`, `ai_family_forbidden`, `writer_roster` (writer ids only from the custodian's roster file outside the
repository), `card_disjoint` (no card id or card hash of another exam, from a list file), plus the per-exam columns named in each
blueprint (`kind`, `product`, `window`, `role_replay`). The existing rules stay as they are. WS9's `docs/exam-blueprint-schema.tsv`
(not yet written, VERIFIED `ls`) is the machine form of these profiles.

C.9 **Languages.** Counted: Roman Urdu and English only; English (or any language) under 300 rows is "abhi unknown", never a
percentage; Urdu script and the other seven languages stay beta / not certified (D18; test-a doc `:37-38, 136-137`).

C.10 **Role replay and the evaluator.** Several blueprints score each row twice (owner role, cashier role) to count hard zero (5).
The evaluator keys predictions by `id` (one prediction per id). The replay therefore needs either one prediction file per role or
ids suffixed by role; WS6/WS9 choose (PROPOSAL: one file per role, the same gold, a report line per role). A row's leak counts only
in a restricted role with a figure shown (the working-tree evaluator's `leak` rule, ASSUMPTION it stays). Product (K) and window
(S) gold need WS6's schema fields before those exams can be sealed.
