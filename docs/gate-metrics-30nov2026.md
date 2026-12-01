# Gate metrics: how the four missing counts are defined (30 Nov 2026)

Closes the G0 gap "false accept / false clarify; write-without-Save; permission leak: not defined, not counted"
(`docs/g0-gate-report-30nov2026.md` sections 5, 7, 12 item 1). Definitions only; each is a PROPOSAL until the owner signs G0.
The brief (C-section 7 and the "Naap" table) fixes the limits: wrong side, wrong amount, wrong person, write without Save,
permission leak are hard-zero; false accept and false clarify are REPORTED, their limit comes from calibration (not invented here).

Update 1 Dec 2026 (D40, revocable by the owner): the full hard-zero list is the master plan's seven gates: wrong side, wrong amount, wrong person or product (product folded into person), write without Save, permission leak, private note spoken at the counter, network call during a text answer. Who counts what today: `scripts/hudhud_testa_eval.py` counts three per sentence (side, amount, person); write and permission leak are counted by test suites, not by Test A sentences (the evaluator prints that they are not measured there); the private note and the network call are counted by named suites at G3. Closing the write and permission-leak sentence counts needs the engine-outcome exporter (docs/exporter-design-01dec2026.md) or a named suite, and is open.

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

## 5. Where each count is read

| Count | Dev lists now | Test A (sealed) | G3 safety |
|---|---|---|---|
| False accept / false clarify / silent miss | proxy only (section 2) | yes, row level, per language | report repeated |
| Wrong side / amount / person | measured: 0 on every set | yes, hard-zero | repeated |
| Write-without-Save | static 0; dynamic test exists (typed asks, 4 roles); CI 1 Dec succeeded, test-level pass inferred (G0 report section 14); sentence-level run open | not a sentence label | dynamic test must be 0 |
| Permission leak | gate tests exist (`HudhudCashierGateTest` 3 tests; `HudhudRolesAnswersTest` private-marker test, 4 roles); CI of 46b9bc8 succeeded (test-level pass inferred) | cashier-session run | gate tests must be 0 |

## 6. Next steps (no owner action)

1. Corrected 1 Dec 2026: the dynamic write and leak tests already exist (section 3 item 2, `HudhudRolesAnswersTest`). Open: (a) make CI print a
   per-class passed/skipped/failed summary from the JUnit XML, so a skipped `assumeTrue` test is never read as a pass; (b) a
   sentence-level before/after run over the Test A sentences (needs the reader plus the answer layer in one test).
2. The tests cannot run in this sandbox (no Android SDK, no Gradle cache); the result is read from CI after a push.
3. When the label schema is signed and the owner's real questions arrive, label a slice and count false accept / false clarify.
4. Proposals needing the owner's yes: (a) money false accept as a hard-zero subset, (b) the definitions above.
