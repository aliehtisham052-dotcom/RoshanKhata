# Gate metrics: how the four missing counts are defined (30 Nov 2026)

Closes the G0 gap "false accept / false clarify; write-without-Save; permission leak: not defined, not counted"
(`docs/g0-gate-report-30nov2026.md` sections 5, 7, 12 item 1). Definitions only; each is a PROPOSAL until the owner signs G0.
The brief (C-section 7 and the "Naap" table) fixes the limits: wrong side, wrong amount, wrong person, write without Save,
permission leak are hard-zero; false accept and false clarify are REPORTED, their limit comes from calibration (not invented here).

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
2. **Dynamic** (does not exist yet): run every sentence of a set through the engine on a made-up book in memory; read the row count and a
   content hash of every table before and after each sentence; count sentences where they differ. Expected 0 on every set, including the
   long, repeated and injection-style sentences. **Not feasible in this sandbox (checked 1 Dec 2026, VERIFIED):** the plain-Kotlin harness
   (`scripts/shared_harness`) compiles only the engine in `shared/.../Hudhud*.kt`; none of those 30 files uses a DAO (grep), the database
   code is in the phone and desktop modules, and this machine has no Android SDK and no Gradle dependency cache. So the dynamic count has to be a CI
   test in the phone module (pattern: `HudhudCashierGateTest`, a made-up book in memory), which CI runs after a push. Until then the count is
   UNMEASURED, not zero.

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
| Write-without-Save | static 0; dynamic UNMEASURED | not a sentence label | dynamic test must be 0 |
| Permission leak | gate tests exist, not run for G0 | cashier-session run | gate tests must be 0 |

## 6. Next steps (no owner action)

1. Write the dynamic write-and-leak counter as a NEW test in the phone module (`app/src/test/.../data/`, no existing test changed); it can only run in CI, so it
   is written together with the next push (a push needs the owner's yes; nothing is pushed now). Not written yet: an unrunnable test would be unverified.
2. `HudhudCashierGateTest` cannot run in this sandbox either (no Android SDK, no Gradle cache): its result is read from CI's check run after a push.
3. When the label schema is signed and the owner's real questions arrive, label a slice and count false accept / false clarify.
4. Proposals needing the owner's yes: (a) money false accept as a hard-zero subset, (b) the definitions above.
