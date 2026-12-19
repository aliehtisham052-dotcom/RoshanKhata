# Gates, ladder, contract, registry and metric register (1 Dec 2026) - P0, docs only

Closes six gaps found by the 1 Dec 2026 plan audit. Sources: the kickoff brief of 30 Nov 2026 (outside the repo; "brief Cn" = its
Section C item n, "plan s.n" = its 17-section plan) and the repository at `kmp-desktop-16` (head `f701e30` when written).
Rule of this file: only facts from the brief or the repo. Where neither decides, the cell says **NOT DECIDED - needs owner/Claude
decision**. A "PROPOSAL" is a design choice of this file and binds nothing until the owner (or Claude under the 1 Dec 06:57
delegation, revocable) accepts it. Where the brief and a later decision differ, the decision row wins and is named (brief plan
s.0: "brief Section C ka faisla maana jaye"; D26-D39 in `docs/decisions-01dec2026.md`).
Nothing here changes code, data, the sealed files or the freeze.

## 1. Gate pass criteria

Common to every gate (brief C16, plan s.9): one-page gate report (commit and hashes, dataset hashes and leak status, baseline vs
candidate, exact critical-error counts, false accept/false clarify, size/speed/RAM, licence and privacy, open risks, pass/fail, what
the owner must decide). A gate not passed = no next phase (plan s.D). Hard-zero (brief C7): wrong side, wrong amount, wrong person,
write without Save, permission leak; any one > 0 = FAIL, under EVERY seed, not on the mean (`docs/versioning-plan-30nov2026.md` s.2).

| Gate | Measured | On which set | Threshold | Who decides | On fail |
|---|---|---|---|---|---|
| **G0** freeze (P0) | Reproducible baseline; all hashes (code, `sense.bin`, data, sealed situations); rollback tag; docs complete (plan s.9 P0 tasks 1-10) | Dev/regression lists (heldout 1,170, owner 1,200, review 2,282) re-run at `7eeb7da` | Re-run equals the recorded figures exactly; every P0 item PASS in `docs/g0-gate-report-30nov2026.md` s.11 | **Owner signs** (not delegated, decisions-01dec2026 header); tag made at the signing commit (D29) | "Ruko; jo kami hai wo poori karo" (plan s.9). No training starts. No attempt count |
| **G1a** teacher (P1) | e5 embeddings + head (frozen-body and SetFit variants, plan s.8 item 2): hard-zero counts; per-class score vs C0 | Sealed Test A (500, opened once at G1, D32) + hard-negative regression set (s.5) | Hard-zero = 0; better than C0 "seed ke shor se zyada, har class par" (plan s.3, s.10). The exact margin: **NOT DECIDED** (brief: "exam par baseline naap kar likha jayega") | Owner yes/no on the gate report (plan s.4) | Teacher fails = "student ki baat hi nahi" (plan s.8 item 2); fail rule C8 below |
| **G1b** student (P1) | Ladder candidate C1 -> C1b -> C2 -> C3 (s.2): hard-zero, per-class vs C0, size, 5 seeds mean and worst, leak | Test A (same single opening) + hard-negative set + dev lists (regression only, C9) | Hard-zero = 0 under all 5 seeds; better than C0 per class beyond seed noise; no leak; size: target 2 MB, above 2 MB needs owner yes (plan s.5) | Owner | **C8:** after 2 attempts, ONE decision: C4 Smart Pack (owner yes) or C0 + better data and guards. **Attempt 2 is judged on a NEW sealed Test A2** (D39); no A2 built = attempt 2 not run, C8 decides. "2 attempts" is pilot governance, not an ML rule |
| **G2** runtime parity (P2) | Android = Windows result; golden vectors; P50/P95/P99, RAM, cold start on a cheap physical phone; 16 KB check; offline proof (s.6) | Golden-vector set (**NOT DEFINED yet**); speed sample; built APK | Parity 100% (plan s.10); `check_16kb.py` pass; no network call in inference; speed/RAM/timeout limits: **NOT DECIDED** (brief: "sasti phone ke naap se likhi jayegi"); emulator figures do not count (brief C15) | Owner | NO-GO, current engine stays (plan s.9). Attempt count: **NOT DECIDED** (C8 names only the student gate) |
| **G3** safety (P2) | the named safety suites (brief s.10 threat table): 5 hard-zeros; injection set; tamper (model hash on load); permission matrix; two-businesses; restore; ASR amount set (plan s.10 threat table) | the safety slice of Test A (no separate "Test E" exists in the brief) + hard-negative set + the named test suites | Every hard-zero = 0; every suite pass. False accept: reported, limit "from calibration" (plan s.10), number **NOT DECIDED**. Money false accept as hard-zero: **NOT DECIDED** (gate-metrics s.2 proposal) | Owner | NO-GO, current engine stays |
| **G4** shadow (P3) | Model vs engine agree/disagree COUNTS per class on real use; no text leaves the phone | Real use (check-log queue; never sealed, C9) | No hard-zero violation; disagreement reported per class. Duration and sample size: **NOT DECIDED** | Owner | Back to P1 or P2 (plan s.9) |
| **G-R** release (P4) | Reserve R (opened once, here only, C6); gate report; ANR/crash; licence clean | R (size NOT DECIDED: 100 or 150 proposed, test-a doc s.F) | Hard-zero = 0 on R; ANR within Play limits 0.47% overall / 8% per model, 28 days (brief B, VERIFIED); staged rollout; weekly vitals | **Owner's separate yes** (brief C7, F) | No rollout. R is spent once opened; a retry needs a new R (test-a doc s.F) |

**Attempt accounting (gap, NOT DECIDED):** Test A opens once (C6, D32) and attempt 2 needs A2 (D39). The brief does not say whether
climbing a ladder rung (C1 -> C1b -> C2) is a new attempt. If each rung is scored on a fresh opening, the ladder gets at most two
rungs on sealed data. PROPOSAL: all candidates built in attempt 1 (teacher variants and every rung) export frozen predictions BEFORE
the single opening and are scored together; that is attempt 1. See Recommendation R1.

## 2. Ladder C0-C5 and the typed contract

| Rung | What it is (brief C3, plan s.5) | Size (status) | Teacher role | Student role | May it decide a money entity (side, amount, person)? |
|---|---|---|---|---|---|
| C0 | Current engine + more data + guards | 0 MB extra; `sense.bin` 434,933 B (VERIFIED) | none | the learnt sense gives meaning candidates | **No.** Kotlin parser/guards decide (C4); D15 asks back when unsure |
| C1 | Pure-Kotlin student: char n-gram 3-5 hashing, joint intent + per-word role tag | target 2 MB, not a limit | e5 (PC only): soft labels, similarity targets | meaning + role tags with scores | **No** (role tag is a hint only; plan s.6 "sirf ishare ke taur par") |
| C1b | Tiny tagger (BiGRU or 2-layer transformer, 2-4k BPE), Kotlin inference | ~1.5-3 MB (ASSUMPTION) | same | same | **No** |
| C2 | Static embedding (Model2Vec-like), distilled from e5; last; only if it passes the reversed-side hard negatives | ~5-10 MB (ASSUMPTION) | same | same | **No** |
| C3 | Trimmed e5 in the app | ~25-30 MB (ASSUMPTION) | n/a | e5 itself | **No** |
| C4 | Full e5 Smart Pack (network exception, owner's separate yes, privacy s.24 + Data safety) | ~127-145 MB (calculation, not measured) | n/a | e5 itself | **No** |
| C5 | Reserve generative (Qwen3-0.6B / Gemma class), JSON tool call; only if C1, C1b, C2 fail and owner gives a separate yes | ~400-650 MB (UNVERIFIED) | n/a | proposes JSON | **No.** JSON passes the typed contract and guards; Kotlin writes figures; never trained on Claude text (D25) |

Fixed for every rung (C4, plan s.4/s.6): the model never touches DB, SQL, sums, writes or permissions; a model/parser disagreement on
side or amount = CLARIFY; several name candidates = CLARIFY (no automatic fuzzy match); the chatbot only opens a draft, the owner
saves; a second currency = CLARIFY, no conversion (C13). Choosing rule: smallest rung that passes; above 2 MB needs owner yes.

**Typed contract** (plan s.6; label fields from `docs/label-schema-30nov2026.md`). Field types beyond what the brief states: NOT DECIDED.

| Field | Meaning | Produced by | Label-schema counterpart |
|---|---|---|---|
| task | entry / question / help | model + rules | `meaning` |
| actorRole, recipientRole | who gave to whom (shop, customer, supplier) | parser ('ne', 'ko', 'diye', 'liye') | `payer`, `payee` (SHOP/PARTY/NONE/?) |
| amountSpan, amountType | which span is money; money / quantity / percent / date | parser | `amount` (digits only; quantity never an amount) |
| currencyHint | Rs, rupay, dollar | parser | `currency` (BOOK/NONE/SECOND) |
| negation | 'nahi diye' | parser (never model) | `transaction_status` = NEGATED |
| tense, speechAct | past / future / conditional; question / command / statement / promise | parser + model | `transaction_status` (DONE/FUTURE/CONDITIONAL/QUESTION/UNSTATED) |
| partyMentionSpan | where the name is | name search; final Party ID only after Kotlin validation | `party` |
| language, script | Roman Urdu / Urdu / Devanagari | detector | `language`, `script` |
| confidence (per part) | meaning, side, amount, person separately | model + parser | thresholds from calibration on validation, never fixed 0.65 (C11) |
| modelVersion | model and guard version | CI | version rows of the cycle manifest that `hudhud_cycle.py` generates (not a repo file; D28) |
| (derived) cash_direction | IN / OUT / NONE / CLARIFY | script from payer/payee, only when status DONE | `cash_direction` |
| (gold only) ambiguity | NONE / PAYER_PAYEE / PERSON / AMOUNT / STATUS / CURRENCY / OTHER | human label | != NONE means expected CLARIFY (D31) |

**Outcomes: plan 6 vs Kotlin 7.** `HudhudCoordinator.kt:32` (VERIFIED by grep; ERROR is described at `HudhudCoordinator.kt:23`):
`enum class Outcome { ACCEPT, CLARIFY, SAFE_GUESS, REFUSE, DRAFT, NO_DATA, ERROR }`. Plan s.6 and `docs/archive/handover-29nov2026.md:45`
list six; ERROR ("the book could not be read, no guess") is the seventh. The evaluator (`scripts/hudhud_testa_eval.py`) reads
only ACCEPT / CLARIFY / REFUSE / NONE. The mapping below is a PROPOSAL (none exists in the repo):

| Kotlin outcome | Evaluator decision (PROPOSAL) | Reason |
|---|---|---|
| ACCEPT | ACCEPT | a reading |
| DRAFT | ACCEPT | a draft carries side/amount/person, so it must be scored for hard-zeros |
| SAFE_GUESS | ACCEPT | it asserts a reading; on an ambiguous row it is a false accept. On a money entity it must not occur (C4, D15); count it |
| CLARIFY | CLARIFY | |
| REFUSE | REFUSE (read as NONE) | as the evaluator already does |
| NO_DATA | ACCEPT if the reading carries a money entity, else NONE: **NOT DECIDED** | |
| ERROR | NONE, plus a separate count that must be 0 on a fixture book: **NOT DECIDED** | the plan has no ERROR; the brief should be read as "6 + ERROR" |

Also MISSING: the exporter that turns engine outcomes into the evaluator's `PREDICTIONS.tsv` (grep of `*.kt`, `*.sh`, `*.py`: no hit
outside the evaluator and its test).

## 3. Experiment registry and capability readiness

**Registry template** (brief C12; plan s.17 "Experiment registry"; built on the existing data manifest and decision log). One row per
training run or model/guard change; no run is approved with an empty required cell. Location: PROPOSAL `docs/hudhud-experiments.tsv`
(no registry file exists; grep "experiment registry" in docs and scripts: no hit).

| Column | Required | Content |
|---|---|---|
| exp_id | yes | `EXP-NNN`, never reused |
| date, author | yes | |
| purpose | yes | one line |
| hypothesis | yes | falsifiable, e.g. "C1 beats C0 on F01 by more than seed noise with 0 hard-zeros" |
| rung | yes | C0-C5 |
| baseline | yes | model/guards/parser version ids of the comparison (D28) |
| data | yes | dataset ids + SHA-256 from `docs/hudhud-data-manifest.tsv`; claude-input share (D25) |
| leak_check | yes | D26 + D37 result vs protected sets (counts only) |
| recipe | yes | loss, weights, temperature, pair sampling, batch, early stopping (plan s.8 item 3) |
| seeds | yes | 5 seeds listed (C11) |
| success_criterion | yes | written BEFORE the run: hard-zero = 0 every seed + named per-class margin |
| metrics | yes | names from s.4 only |
| result | after | mean and worst (`hudhud_seed_report.py`) |
| decision | after | adopt / reject / next rung; who decided |
| artifact_hash | after | model SHA-256 + guards/parser version ids |
| sealed_opened | after | none / Test A / A2 / R (an opening is irreversible) |

**Capability readiness** (brief C12; plan s.17). Each capability is exactly one of: (1) possible with current data, (2) small data/code
extension, (3) new foundation - and (3) is never "supported". Status below is today's; the readiness class of each is a PROPOSAL from
the plan's own descriptions, not measured.

| Capability (plan s.17 L-levels) | Readiness class | Gate that proves it | Status 1 Dec 2026 |
|---|---|---|---|
| L1 money direction, payment intent (pilot, D27 four meanings + status) | 2 | G1a/G1b, G3 | open: nothing trained |
| L1 amount and person extraction | 1 (Kotlin parser exists) | G1b, G3 | wrong person/side measured on dev sets (G0 report s.6); amount is NOT labelled on the owner lists (G0 report lines 54-60); not sealed |
| L2 figures from the book | 1 | G3 (parity tests; figure count to be re-counted from HudhudParityTest, which has 14 @Test) | exists (`HudhudParityTest`) |
| L3 analysis (compare, why, day book) | 1 | outside the pilot | exists, deterministic |
| L4 forecast (Payment Radar, cash flow) | 1 | outside the pilot | exists, statistical, not a language model |
| L5 advice rules ("faisla aap ka") | 1 | outside the pilot | exists |
| L6 draft / reminder | 1 | G3 (write-without-Save = 0) | exists; sentence-level test BC-425 passes in CI |
| L7 governed retrain | 2 | every gate | tooling built on fixtures (G0 report s.15) |
| Languages sd/bn/fa/ar, Test B | 3 | own exam each | beta (D17); not supported |
| 25 trades (Test C), dialogue (Test D), voice track | 3 | after pilot | not supported |
| Net profit, tax, Zakat answers | 3 | not a model capability (C13) | not supported |

Note: `docs/capability-matrix.tsv` (189 lines) is a screen/feature proof matrix (kind, platform, screen, gate, proof), not this
readiness table; this table does not replace it.

## 4. Metric register

"Exists" = file found by `ls`/`grep` on 1 Dec 2026; MISSING = not found.

| Metric | Definition | Hard-zero? | Computed where |
|---|---|---|---|
| wrong_side | ACCEPT row whose asserted side differs from gold | **Yes** | `scripts/hudhud_testa_eval.py` (Test A); `HudhudEntityMetricsTest.kt` (dev sets) |
| wrong_amount | same for amount, compared as digit strings | **Yes** | same two |
| wrong_person | same for person | **Yes** | same two (asserted = 0 on 5 sets since `f701e30`) |
| write_without_save | any book change on a chatbot path without the owner's Save tap | **Yes** | static: `check_hudhud_readonly.py`, `check_hudhud_no_dao_writes.py`; dynamic: `HudhudRolesAnswersTest`, `HudhudSentenceWritesNothingTest` (lower bound: panel save path not covered, G0 report s.18) |
| permission_leak | owner-only figure in a CASHIER/LOCKED answer | **Yes** | `HudhudCashierGateTest`, `HudhudRolesAnswersTest`, `HudhudRolesMatrixTest`, `HudhudRolesTableTest`, `HudhudRolesDeskTest`, BC-425 test |
| false_accept | ambiguous gold row, engine ACCEPT | No (report; limit from calibration, NOT DECIDED) | `hudhud_testa_eval.py`; dev rows lack `ambiguity` labels |
| money_false_accept | false accept on PAYER_PAYEE/PERSON/AMOUNT/CURRENCY rows | NOT DECIDED (proposal: yes) | `hudhud_testa_eval.py` |
| false_clarify | determinate row, engine CLARIFY | No | `hudhud_testa_eval.py`; dev proxy in `HudhudEntityMetricsTest` |
| silent_miss | determinate row, no reading | No | `hudhud_testa_eval.py` |
| accuracy per class/language/source/card/family | correct decision + entities | No | `hudhud_testa_eval.py` |
| rule-of-three bound | 3/n per sentence and 3/cards per card | No (a confidence statement) | `hudhud_testa_eval.py` (card bound) |
| better_than_C0 per class | candidate minus C0 beyond seed noise | No (pass condition) | **MISSING** (no comparison script; evaluator scores one run) |
| seed mean / worst | 5 seeds, hard-zero on every seed | gate rule | `scripts/hudhud_seed_report.py` |
| hard_negative_accept | accepting the wrong partner of a hard-negative pair | NOT DECIDED (named lower-is-better only) | name in `hudhud_seed_report.py`; computing script **MISSING**; pairs from `scripts/hudhud_pairs.py` |
| calibration (ECE, reliability) | confidence vs correctness on validation | No (report) | `scripts/shared_harness/HudhudCalibrate.kt` via `hudhud_calibrate.sh`; folds `hudhud_calib_folds.py` |
| leak (3-gram, word Jaccard, edit sim) | D26 + D37 | NO-GO if found | `scripts/hudhud_sets.py`, `hudhud_cycle.py gate --leak-only` |
| speed P50/P95/P99 | answer time | limit NOT DECIDED | `HudhudSpeedOnDeviceTest.kt` (emulator, does not count for G2), `scripts/shared_harness/HudhudSpeed.kt`; physical cheap phone run **MISSING** |
| RAM, cold start, battery | | limit NOT DECIDED | **MISSING** |
| tokenizer / pipeline parity | golden token ids and vectors equal on Android and Windows | 100% (plan s.10) | PC half in `docs/pc-runbook-e5-30nov2026.md` (not run); Android side **MISSING** |
| 16 KB alignment | .so pages | pass | `scripts/check_16kb.py` (build.yml, aab.yml) |
| offline | no network in inference | NO-GO | static `check_hudhud_offline.py`; runtime proof **MISSING** (s.6) |
| ANR / crash rate | Play vitals, 28 days | 0.47% / 8% | Play Console (outside repo) |
| model hash on load | SHA-256 checked, mismatch -> C0 | pass | **MISSING** (`HudhudSense.kt` checks magic + `VERSION = 1` only, versioning-plan s.1) |
| ASR vs meaning error | counted apart (plan s.7 voice track) | No | **MISSING** (after pilot) |

## 5. Standalone hard-negative regression set

| Item | Definition |
|---|---|
| Purpose | A permanent, growing set (plan s.15 item 8) run on EVERY retrain with the dev lists and guard tests (C11), so no retrain repeats an old mistake. Regression, not an accuracy claim (C9) |
| Content | Pairs from the 8 + 2 families (plan s.7: reversed side, negation, tense, amount vs quantity, date vs amount, refund vs sale, 'kal', two persons swapped, two statements, part of an earlier amount), plus every new bug class's pair (bug register rule) |
| Size | **NOT DECIDED - needs owner/Claude decision** |
| Labels | Human or approved-rule labels (D34 rules 1-5) only; **never a `claude-input` label**; Claude-written TEXT only under D25, tagged, and never in this set if a person has not checked the label. PROPOSAL: no `claude-input` rows at all, so the set stays a clean judge |
| Leak rules | D26 (char 3-gram Jaccard >= 0.80, masked) and D37 (word Jaccard >= 0.80, edit similarity >= 0.85) against training pool, Test A, A2, R; a hit with the same label drops the pool row; an opposite-label hit is reported to a person (D37) |
| Never | in Test A, A2 or R; used to tune thresholds (calibration uses validation only, plan s.8 item 6); built from the 50 sealed situations (firewall, test-a doc s.E) |
| Status | **MISSING**: no file and no scorer exist; `hudhud_pairs.py` generates pairs for training; `hudhud_seed_report.py` only names `hard_negative_accept` |
| Pass rule | Hard-zero metrics = 0 on it under every seed (plan s.10 "Test A aur hard-negative set") |

## 6. Offline runtime proof - P2 deliverable

| Item | Requirement |
|---|---|
| What must be shown | During inference (model load, tokenize, predict, answer) no network call is made, on Android and Windows (plan s.10 "Offline saboot", CI instrumentation); C4's pack download is the only allowed exception and is outside inference (C14) |
| Today | Static only: `check_hudhud_offline.py` (46 engine files, no network package; G0 report s.9). Runtime test: MISSING |
| How (PROPOSAL) | (1) JVM test: run the golden ask set and the Test A dry-run sentences with a SecurityManager-free socket guard (a test `SocketFactory`/proxy that fails on any connect) and assert 0 attempts; (2) Android instrumented test on a device with network off asserting identical answers to network on; (3) a CI step that fails on any attempt |
| Pass | 0 network attempts; answers identical online/offline |
| Owner | Claude builds in P2; owner yes to push |

## 7. Contradictions and differences found (brief vs repo)

1. Outcomes: plan s.6 lists 6; Kotlin has 7 (ERROR) and the evaluator 4 (s.2).
2. Leak n-gram: plan s.7 says char 5-gram; D26 sets char 3-gram (+ D37 rules). D26 wins.
3. Hard-zero list: brief C7 has 5; `docs/hudhud-master-plan-v1.md` lines 32-42 has 7 (adds "private note spoken at the counter" and "network call during a text answer"). Not reconciled in any decision row.
4. Pilot scope: brief C1 "money direction and payment intent"; D27 keeps the five payment-question meanings in C0 (narrower). D27 wins.
5. Test A opening: `docs/hudhud-sealed-set-guide.md` once said release gate; D32 corrected to G1 (brief C6). Resolved.
6. C8 "2 attempts" vs C6 "opened once": resolved by D39 (Test A2); the rung-vs-attempt question stays open (s.1).

## 8. Recommendations

| # | Severity | Recommendation |
|---|---|---|
| R1 | critical | Decide attempt accounting before P1: all G1a/G1b candidates freeze predictions before ONE Test A opening; a rung climb after the opening needs A2. Otherwise the ladder silently burns sealed sets. |
| R2 | critical | Build the outcome -> evaluator exporter with the s.2 mapping, and decide NO_DATA and ERROR; until then no candidate can be scored on Test A. |
| R3 | critical | Reconcile the hard-zero list (brief 5 vs master plan 7) in one decision row; private note and network call are safety-relevant. |
| R4 | critical | Verify that SAFE_GUESS (`DidYouMean` "first_of_choice", `HudhudCoordinator.kt:98`) can never carry a money entity or person; C4 requires CLARIFY. Add a test that fails if it does. |
| R5 | medium | Create the hard-negative regression set file, its size, and a scorer for `hard_negative_accept` (s.5). |
| R6 | medium | Write a C0-vs-candidate comparison script with the seed-noise margin fixed before Test A opens (better_than_C0 is MISSING). |
| R7 | medium | Add the model SHA-256 check on load with fallback to C0 (plan s.10 security check 3; MISSING). |
| R8 | medium | Define G2 numbers (timeout, P99, RAM, cold start) right after the first cheap-phone measurement, before any candidate is timed. |
| R9 | low | Create `docs/hudhud-experiments.tsv` from the s.3 template and register the existing 15-seed C0 as EXP-000 (baseline). |
| R10 | low | Define G4 duration and minimum sample, and R's size (100 vs 150), before P3/P4 so they are not chosen after seeing data. |
