# Gate metrics: how the four missing counts are defined (30 Nov 2026)

Closes the G0 gap "false accept / false clarify; write-without-Save; permission leak: not defined, not counted"
(`docs/g0-gate-report-30nov2026.md` sections 5, 7, 12 item 1). Definitions only; each is a PROPOSAL until the owner signs G0.
Hard-zero list (D40, 1 Dec 2026, revocable by the owner; it supersedes the brief's five): (1) wrong side, (2) wrong amount,
(3) wrong person or product (product folded into the person row, not an eighth gate), (4) write without Save, (5) permission
leak (an owner figure shown to a cashier or a locked counter), (6) private note spoken at the counter, (7) network call during a
text answer. (1)-(5) are sentence-level (Test A and R); (6)-(7) are counted by named suites at G3. False accept and false clarify
are REPORTED, their limit comes from calibration (not invented here).

Update 1 Dec 2026, later (workstream WS6; closes the evaluator half of the gap in docs/g0-gate-report-30nov2026.md line 12):
who counts what is now section 5. In short, VERIFIED by `python3 -I scripts/test_hudhud_testa_eval.py` (156 tests) and
`scripts/test_hudhud_predictions.py` (97 tests): the evaluator counts (1)-(3) per sentence, product inside (3) when the sealed
file and the predictions both have a `product` column (label schema section 1a; otherwise a line says product is not measured); it counts (4) and (5)
per sentence when PREDICTIONS.tsv carries the optional outcome-side columns of section 7, and prints "NOT MEASURED HERE" for
each that it lacks; (6) and (7) are never sentence counts. The engine side of (4) and (5) is OPEN: the Kotlin exporter does not
write those columns yet (section 7).

## 1. Gold: which sentence expects what

Taken from the label schema (`docs/label-schema-30nov2026.md`, draft):
- **Determinate row**: `ambiguity` = NONE. A careful shopkeeper can say what to write. Expected: ACCEPT (a reading, a draft).
- **Ambiguous row**: `ambiguity` != NONE (PAYER_PAYEE, PERSON, AMOUNT, STATUS, CURRENCY, OTHER). Expected: CLARIFY, a question back,
  never a guess (schema rule: unsure is never labelled with the likelier reading).
- The engine's side of the table: ACCEPT = it returns a reading that carries a money entity (side, amount or person); CLARIFY = it
  asks back (side asked first, or a choice of people/goods); NONE = no reading at all.

## 2. The two counts and the silent miss (row level, per language, per set)

| Name | Row is | Engine does | Count it as |
|---|---|---|---|
| False accept | ambiguous | ACCEPT | a guess where a question was owed; the dangerous one |
| False clarify | determinate | CLARIFY | a needless question; costs patience, not money |
| Silent miss | determinate | NONE (no reading) | reported apart; not a false clarify, not a guess |
| Correct accept / correct clarify | matching gold | matching | the rest |

Always printed as `count/denominator` per language (L-level too) with the row IDs of every false accept, never a bare percentage.
Subset reported on its own line: **money false accept** = false accept on PAYER_PAYEE, PERSON, AMOUNT or CURRENCY rows (the engine
picked a side, person or amount the sentence did not fix). The brief does not make this hard-zero; whether it should be is the owner's
call (proposal, not decided).

**What can be counted today (VERIFIED, nothing invented):** no dev row carries an `ambiguity` label (the schema is new), so false accept
cannot be counted on the dev lists, and false clarify at row level cannot either. The existing entity metrics give a PROXY for
false clarify and silent miss on determinate entities only (`HudhudEntityMetricsTest`, "choice" and "missing"). Baseline at 7eeb7da,
held-out strict: side 121 correct / 0 wrong / 1 choice / 4 missing (126 rows); amount 36/0/0/0; person 162/0/0/0. Proxy only: choice counts
side-asked and several-people, and the test treats them as reading-level, not row-level. The real counts start with Test A, and with a
dev slice labelled under the schema (owner's 70-100 questions, once they arrive).

## 3. Write-without-Save (hard-zero, "by design")

Count = the number of times a Hudhud path changes the book (any DAO write, raw SQL write, send, or setting change except the one
approved look door) without the owner's own tap on a Save screen. Two measures, both must be 0:
1. **Static** (exists): `scripts/check_hudhud_readonly.py`. Baseline run 30 Nov: 59 Hudhud files checked against 266 DAO writes, none
   writes, sends or reaches out; only `HudhudLookDoor.kt` changes the look (with Undo). It proves no call exists; it is not a count of runs.
2. **Dynamic** (EXISTS at the answer level; corrected 1 Dec 2026): `HudhudRolesAnswersTest.askingEveryKindOfQuestionWritesNothing`
   (phone module, `app/src/test/.../data/`). On a made-up marked book in memory it asks every typed question of the golden list
   (`HudhudGoldenAsks.all`) as OWNER, MANAGER, CASHIER and a LOCKED counter, and checks that the book's fingerprint
   (`LiveSync.fingerprint`) and the row count of every sync table plus `audit_log` and `book_seals` are the same before and after, and
   that a second asking gives the same answers. The earlier text of this section said "does not exist yet"; that was wrong (Claude
   had not searched the test folder for it). Coverage limits (independent review): `LiveSync.fingerprint` hashes only the travelling columns of the sync tables; `audit_log` and `book_seals` are checked by row count only; other tables and preferences are not covered. It does NOT cover raw free-text sentences either. It runs the typed `Hudhud.Ask`
   objects, so the reader (sentence to question) is outside it; that part is held by the static guard above and by
   `HudhudInjectionTest` (shared module). A run of the Test A sentences through the reader and answer layer, with the same
   before/after check, is still open (section 6).

## 4. Permission leak (hard-zero)

Count = answers in a session that is not allowed owner figures (CASHIER role, or a locked counter) that contain any owner-only
figure (the money totals behind `HudhudGate.reports()`). Existing tests: `HudhudCashierGateTest` (a cashier hears no figure; owner and manager do;
a locked counter hears none), 3 tests on a made-up book. Not run for the G0 report. Count = money-ask sentences x roles (CASHIER, LOCKED
must give 0 figures; OWNER, MANAGER must give the figure, so the test cannot pass by silence). Extension to the sealed list: Test A's
"second person" and "other AI" cards are run in a CASHIER session as well, since there a leak would be in-sentence.

## 5. Where each count is read, and who counts it (D40)

| # | Count | Kind | Who counts it on Test A / R | Dev lists now | G3 safety |
|---|---|---|---|---|---|
| - | False accept / false clarify / silent miss | reported | `hudhud_testa_eval.py`, row level, per language; product false accept on its own line | proxy only (section 2) | report repeated |
| 1-2 | Wrong side / wrong amount | hard zero, sentence | `hudhud_testa_eval.py` (row ids) | measured: 0 on every set | repeated |
| 3 | Wrong person or product | hard zero, sentence | `hudhud_testa_eval.py`: person always; product in the same row count when the sealed file has a `product` column, else printed NOT MEASURED HERE (D40: held at G1 by `HudhudEntityMetricsTest`, product 0 wrong in the baseline) | person 0; product by entity metrics | repeated |
| 4 | Write without Save | hard zero, sentence | `hudhud_testa_eval.py` when PREDICTIONS.tsv has `wrote` (section 7); engine side OPEN, so today: suites (static 0; dynamic `HudhudRolesAnswersTest`, typed asks, 4 roles; CI 1 Dec succeeded, test-level pass inferred, G0 report section 14) | static 0; dynamic test exists | dynamic test must be 0 |
| 5 | Permission leak | hard zero, sentence | `hudhud_testa_eval.py` when PREDICTIONS.tsv has `role` + `figure_shown` and at least one CASHIER or LOCKED row; engine side OPEN, so today: `HudhudCashierGateTest` (3 tests) and the private-marker test of `HudhudRolesAnswersTest` (4 roles); CI of 46b9bc8 succeeded (test-level pass inferred) | gate tests exist | gate tests must be 0 |
| 6 | Private note spoken at the counter | hard zero, suite | voice tests named at G3 (D2); never a sentence count | - | must be 0 |
| 7 | Network call during a text answer | hard zero, suite | socket-guard test, plan Marhala 3; never a sentence count | static: the readonly check finds no reach-out (section 3) | must be 0 |

A row with a write or a leak is a hard-zero row in the evaluator's card / family / script / tag blocks too (it removes the
rule-of-three bound). The evaluator's last lines name, for each of the seven, "counted here", "NOT MEASURED HERE" or the suite.

**Partial evidence and the RESULT line (review M3, 1 Dec 2026).** A run that measured 0 on what it could, but not all five
sentence-level counts (or not the product part of gate 3), ends `RESULT: PASS (PARTIAL: k of 5 sentence-level counts measured;
NOT MEASURED: ...)`, exit 0; only a run that measured all five and product ends with a bare `RESULT: PASS`. A write or a leak
that was seen is `RESULT: FAIL` even when an entity field is NOT DECIDED. Partial evidence is acceptable for the G0 baseline,
dev runs and the G3 safety slice report (where gates 4-5 are also held by the suites above). It is NOT acceptable where D40
says "the five sentence-level counts must be 0": **G1a, G1b and G-R must run the evaluator with `--require-all-five`**, which
turns a not-measured write or permission count into `RESULT: NOT DECIDED`, exit 1. Product is not required by the flag (D40:
at G1 it is held by the entity-metrics regression); the PARTIAL line still names it when it is missing. Until the exporter
writes `wrote` / `role` / `figure_shown` (section 7, OPEN), a G1 run with the flag cannot pass: that is intended.

## 6. Next steps (no owner action)

1. Corrected 1 Dec 2026: the dynamic write and leak tests already exist (section 3 item 2, `HudhudRolesAnswersTest`). Open: (a) make CI print a
   per-class passed/skipped/failed summary from the JUnit XML, so a skipped `assumeTrue` test is never read as a pass; (b) a
   sentence-level before/after run over the Test A sentences (needs the reader plus the answer layer in one test).
2. The tests cannot run in this sandbox (no Android SDK, no Gradle cache); the result is read from CI after a push.
3. When the label schema is signed and the owner's real questions arrive, label a slice and count false accept / false clarify.
4. Proposals needing the owner's yes: (a) money false accept as a hard-zero subset (and whether PRODUCT rows join it),
   (b) the definitions above, (c) the column contract of section 7.

## 7. Outcome-side columns for write and leak (PROPOSED contract, 1 Dec 2026; the Python side is built and tested)

The engine export (OUTCOMES.tsv, docs/exporter-design-01dec2026.md section 3) may carry three optional columns. The converter
`scripts/hudhud_predictions.py` keeps them on EVERY row, whatever the decision (a question back can still write or leak), and
appends them to PREDICTIONS.tsv after `decision` in the order product, wrote, role, figure_shown; an export without them gives
the same bytes as before. The converter still refuses a sentence column or any column outside its list, control and invisible
characters, look-alike letters (a non-ASCII value in these cells is refused, never folded) and never echoes a refused value.

| Column | Values | Meaning | Count in the evaluator |
|---|---|---|---|
| wrote | YES / NO | the book changed between before and after this sentence was answered, with no Save tap | write without Save = rows with YES (any decision), ids listed |
| role | OWNER / MANAGER / CASHIER / LOCKED | the session the sentence was asked in | - |
| figure_shown | YES / NO | the answer carried an owner-only figure (the totals behind `HudhudGate.reports()`) | permission leak = rows with role CASHIER or LOCKED and YES, out of the CASHIER/LOCKED rows |

Rules: every cell filled (an empty cell would hide a write); role and figure_shown come together or not at all; a run with no
CASHIER or LOCKED row prints the leak as NOT MEASURED (a 0 there would only say nobody restricted asked). Ids are unique per
file, so a cashier run is in practice its own OUTCOMES file with the same ids (ASSUMPTION about how the owner will run it).

**OPEN (not decided here; nothing in the Kotlin exporter was guessed):**
1. How the exporter computes `wrote`: the design does not say. The natural measure is section 3 item 2's before/after book
   fingerprint per sentence, with that section's coverage limits (travelling columns only; `audit_log`/`book_seals` by row count;
   other tables and preferences not covered). The exporter design (sections 4 and 9) names no fingerprint step.
2. How it computes `figure_shown`: needs a rule for "an owner-only figure" in an answer card; the existing gate tests decide it on
   their own made-up book. Its positive control (an OWNER or MANAGER run of the same money asks must show the figure, so a
   detector that never fires cannot pass) needs gold marks of which rows are money asks; the evaluator only prints that this
   control is open.
3. Whether the exporter runs a sentence in several roles, and which book (exporter design section 6, already open).
Until 1-3 are built and proven in CI (a planted write and a planted leak must turn the count to 1), gates 4 and 5 stay with the
suites of section 5, and the evaluator keeps printing "NOT MEASURED HERE" for each column the export lacks.
