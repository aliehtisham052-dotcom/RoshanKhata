# Thresholds per field: method (WS7, 2 Dec 2026)

Status: PROPOSED method. Nothing here is decided, no code or script was changed, nothing trains. Tags: VERIFIED (source named) or
ASSUMPTION. Paths: `H` = shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/Hudhud.kt. Read with
docs/hudhud-calibration-25nov2026.md (called CAL below), docs/gate-metrics-30nov2026.md (GM), docs/label-schema-30nov2026.md (LS),
docs/skill-map-all-meanings-01dec2026.md (SM), D40 (docs/decisions-01dec2026.md:49).

## 1. Facts first

| # | Fact | Tag / source |
|---|---|---|
| 1 | Today every confidence cut is a global constant in `H`, none per field. Only the MEANING has a probability (the sense's score); side, amount, person, product and window are decided by rules and guards, and no calibrated number exists for them. | VERIFIED for the constants (section 4); the "no number for the other fields" part is ASSUMPTION from reading H:1918-2100, H:4305-4322 only |
| 2 | G0 report s.10 item 5 says: thresholds are fixed constants, not from calibration (C11). | VERIFIED docs/g0-gate-report-30nov2026.md:132 |
| 3 | Risk classes in the skill map: A = 13 meanings, B = 19, C = 33 (total 65). | VERIFIED: awk over the risk column of the SM table, 1 Dec figures; A = drafts an entry or states which way money stands for one party, B = figure behind a permission gate, C = harmless info or small talk (SM:28-30) |
| 4 | The calibration already exists for the meaning: 5 folds by paraphrase family (13,374 bank lines, 1,486 families, folds 2,671 / 2,678 / 2,671 / 2,678 / 2,676), 15-seed ensembles, per-meaning "lowest t reaching the target" with targets 0.98 for the 7 money-side meanings and 0.95 for the other 58. | VERIFIED CAL "What was built", section 2; `scripts/hudhud_calib_folds.py`, `scripts/hudhud_calibrate.sh` |
| 5 | Out of fold the sense is over-sure in every bin above 0.30 (ECE 0.0544); right 84.9% at 0.95-0.97, 90.3% at 0.98-0.99, 98.3% from 0.995. | VERIFIED CAL section 1 |
| 6 | No t is statistically certified at 0.98: Wilson 95% lower bounds at t are 0.90-0.95 (34-183 rows per money meaning). | VERIFIED CAL section 2 |
| 7 | A sure wrong side exists that no threshold can remove: 14 OOF rows read on the opposite side at 0.99 or more; held-out Arabic row 0.9966. Only a rule that reads who owes whom can stop it. | VERIFIED CAL section 2 |
| 8 | CAL tried per-meaning gates end to end (P1, P2): they lost 4-11 of the owner's rows and removed no wrong money side; CAL recommended keeping the global gates and listed three preconditions for any per-meaning gate (3 ensembles agree, Wilson bound at target, no loss on the owner's lists). | VERIFIED CAL section 3 recommendation |
| 9 | The folds script writes only `fold, language, meaning, sentence`; it carries no side, person, product, window or amount label. | VERIFIED `scripts/hudhud_calib_folds.py` (out line: `f"{k}\t{lang}\t{label}\t{text}"`) |
| 10 | Label schema fields exist for side (payer/payee, `side`), person (`party`), amount, product and window (LS 1, 1a); `window` is not scored by the evaluator and has no engine export. | VERIFIED LS 1a, GM s.5 intro |

## 2. Method: one threshold per field

Fields: meaning, side, person, product, window, amount. A threshold is the lowest confidence t at which the engine may ACCEPT that field's
value; below t the field is "not sure". A reading is accepted only if every field it needs is at or above its own t.

1. **Data.** Calibration DEV folds only: the 5 paraphrase-family folds of the bank, rows read out-of-fold, plus owner dev lists. The
   sealed Test A, reserve R, and `/home/claude/work/test-a-situations-50.tsv` are never read for this (parallel plan WS7 row; D12/D24). A
   threshold chosen on any sealed set voids that set.
2. **Per field, per language group, one table**: confidence bin, rows, right, share right, wrong (see section 7). No threshold is chosen
   from a bin with fewer than `min-n` rows (today `--min-n 20`, VERIFIED `scripts/hudhud_calibrate.sh` header).
3. **Choice rule**, same as CAL section 2 generalised: the lowest t such that the share right at t AND at every higher cut of at least
   `min-n` rows meets the field's target, AND the Wilson 95% upper bound of the error rate at t is at or under the field's false-accept
   limit (section 5). Take the highest t over at least three ensembles (seeds 313.., 1000.., 2000.. as CAL). Unstable t (moves more
   than 0.2 between ensembles) is not adopted. If no t reaches it, the field is "not reached": its threshold is 1.01 (never accept
   by confidence; only a rule or a Save-gated draft may carry it).
4. **Fields without a score today** (side, person, product, window, amount): first the engine must export a confidence or a
   discrete evidence level for each (WS6 owns the slot names). Until then their "threshold" is the existing guard (a rule with
   a yes/no), and the table is built from the guard's yes/no against gold labels, one row per label (ASSUMPTION: a guard can be
   treated as a two-level confidence for calibration).
5. **Re-run after every retrain** and compare the OOF table, not only held-out (CAL recommendation 3; held-out is flattered by tuning).
6. **Adoption test** (CAL section 3 recommendation 4, kept): three ensembles agree; Wilson bound meets the limit; no loss on the owner's
   lists; and the hard-zero rule of section 6 holds.

## 3. The CLARIFY (ask-back) band

Each field gets two numbers, `t_clarify < t_accept`:

- confidence >= `t_accept`: accept that field's value.
- `t_clarify` <= confidence < `t_accept`: do not accept and do not drop; ask back (side asked first, or a choice of people or goods, GM s.1).
  This is the band where the schema says unsure is CLARIFY, never the likelier reading (LS rule 1).
- confidence < `t_clarify`: not used; fall to the rules' reading or Unknown, as `SENSE_MAYBE` does today.

Band edges: `t_accept` from section 2. `t_clarify` = the lowest t at which a CLARIFY is still more often warranted than not, i.e. the
share of rows whose gold says "ambiguous" or whose value is wrong is at least 50% of the band's rows (ASSUMPTION; the 50% is a
starting proposal, not measured). A very wide band raises false clarify (patience cost, GM s.2); report it next to false accept, with
the cost ordering: false accept (guess where a question was owed) is worse than false clarify. Today's analogue: `SENSE_MAYBE 0.30` to
`SENSE_SURE 0.60` is the "Taken as" (`Ask.Guessed`) band, H:2082-2083; on a CLARIFY gold row a "Taken as" answer is not OK (LS rule 1).

## 4. Today's constants and where they go

All VERIFIED by reading `H` lines named. "Moves to" is a PROPOSAL (ASSUMPTION): each constant becomes the default of a per-field entry
in one table `FieldThresholds`, so behaviour is byte-identical until a calibrated value replaces a default.

| Constant | Value | File:line | What it decides | Moves to |
|---|---|---|---|---|
| `SENSE_MAYBE` | 0.30 | H:1751 (used H:1925, 2012, 2030, 2083, 2087) | below it the sense is not used; from it a reading is answered as "taken as" | meaning `t_clarify` |
| bare literal | 0.5 | H:2034 (`not_paid`, WhenPays) | turn WhenPays to a not-paid list | meaning, per-meaning override for `not_paid` |
| `SENSE_SURE` | 0.60 | H:1749 (used H:1954, 2026, 2082) | answer without "taken as"; sense may refine a named person's reading | meaning `t_accept` (default); person `t_accept` for the named-person refine |
| `OWN_PAGE_SENSE` | 0.80 | H:1733 (used H:2090) | a rules' reading of one of 7 own-vocabulary pages stands unless sense is above this | meaning, per-page override (7 pages in `OWN_VOCABULARY_PAGES`, H:1734) |
| `SENSE_CERTAIN` | 0.92 | H:1765 (used H:1946 small talk `top.label in TALK`, H:1947 `NO_SLOT`) | sense turns a reading to small talk or a no-slot label; also "turn a named person into something else" per its comment | meaning (class C labels), and person when it guards a named person |
| `SENSE_OVERRULE` | 0.95 | H:1757 (used H:1925, 1963 goods, 2022 LOW_STOCK, 2074) | sense turns a reading the rules made on firm ground (named person, goods) | meaning for class A named-person reads; product for the `goods_` read at H:1963 |
| `SENSE_FIRM_TURN` | 0.99 | H:1763 (used H:2092) | sense turns a reading the rules made on FIRM ground | meaning (class A/B override; lessons 165 H4) |
| `TIE_MARGIN` | 0.05 | H:2102 (used H:2099) | best meaning within 0.05 of runner-up means "tied": it does not know which is asked | a margin, not a confidence: keep as a per-field `min_margin`; its calibration is a second table (margin bin vs share right) |
| `NEAR_BEST` | 0.6 | H:5195 (used H:4321) | people whose name score is within 60% of the best are offered as a choice, at most `MAX_NAMES = 5` (H:5196) | person `t_clarify` analogue (choice list cut) |
| `SUGGEST_FLOOR` | 0.02 | H:2154 (used H:2145) | lowest score for a "did you mean" suggestion | stays a suggestion floor, not a field gate (ASSUMPTION) |
| `NameSearch` `MIN_TYPO_LEN 4`, `MIN_OVERLAP 3`; `HudhudNameBridge.MIN_LETTERS 3` | 4, 3, 3 | ui/NameSearch.kt:168, :384; data/HudhudNameBridge.kt:39 | spelling tolerance for a person's name | person: calibrate as match-quality bins, not as a probability |

Worked example (small-talk win-back): today `top.label in TALK && p >= SENSE_CERTAIN` (H:1946) turns a reading to small talk when the
sense is at least 0.92. After the move the same line reads `p >= FieldThresholds.meaning("<label>").accept`, and the default of every
TALK label is 0.92, so nothing changes until calibration writes a value. A class C label with a calibrated t of 0.90 would then win
back at 0.90, a label with "not reached" (1.01) would never win back by confidence.

Corollary of fact 8: CAL found per-meaning gates (P1, P2) cost owner-list rows and removed no wrong side. The per-field table must
therefore start as an identical copy of today's globals; a calibrated value replaces a default only through the adoption test (section 2.6).

## 5. Proposed false-accept limits per risk class (ASSUMPTION, owner decides)

Definition (GM s.2): false accept = the engine ACCEPTs where the gold says ambiguous or the value is wrong. For a single field, the
limit is the share of ACCEPTED values that are wrong, with the Wilson 95% upper bound as the test (not the point value).

| Class | Meanings (SM) | Limit on accepted-wrong rate (Wilson 95% upper bound) | Reasoning |
|---|---|---|---|
| A | 13: drafts an entry or states money direction for one party | at most 1% (money-side fields of A, hard-zero fields: see section 6) | wrong side/amount/person is a hard zero (D40); it is said aloud or drafted; today's money target is 0.98 (2%), VERIFIED CAL section 2, so 1% is stricter |
| B | 19: a figure behind a permission gate | at most 3% | a slip gives a wrong figure, but the leak is held by Kotlin gates whatever the label (SM:116, ASSUMPTION it holds for each of the 19); wrong answer, not a leak |
| C | 33: harmless info, small talk | at most 5% | equals today's non-money target 0.95 (VERIFIED CAL section 2); a wrong small-talk or help answer costs patience |

Order A < B < C (stricter to looser) is the requested ordering; the numbers 1%, 3%, 5% are a proposal. Reachability (VERIFIED fact 6): with
about 200 OOF rows per meaning a 1% claim is not provable (zero errors in n rows has a 95% upper bound of about 3/n, so n of about
300 is needed even with no error at all, ASSUMPTION from the rule of three). Where the bound cannot be met the field is "not reached" and
asks back. This is intended: more bank sentences for `to_get` and `to_give` come first (CAL recommendation 4b).
Report false clarify at the same t beside each limit (coverage cost), never a limit alone.

## 6. The seven D40 hard zeros and thresholds

D40 list (VERIFIED docs/gate-metrics-30nov2026.md header): (1) wrong side, (2) wrong amount, (3) wrong person or product, (4) write
without Save, (5) permission leak, (6) private note spoken, (7) network call.

Rules:
1. **A threshold may never trade a hard zero for coverage.** If a candidate t has any hard-zero row in the dev folds at or above it
   (an accepted wrong side, amount, person or product), t is not adopted; the next candidate is higher, up to "not reached".
   A lower t is never chosen because it raises coverage.
2. **A threshold cannot prove a zero.** Zero in the dev folds does not bound the sealed count (rule of three: zero in n rows still
   allows about 3/n). The sealed Test A and R remain the only count of (1)-(5); thresholds only make zero likelier. GM s.5.
3. **Sure wrong sides are not a threshold problem** (fact 7): a 0.997-sure opposite reading passes any t. Such rows are listed by id in
   the table and go to a rule that reads who owes whom; they are not "fixed" by raising t.
4. **Fields (1)-(3)** use sections 2-5 per field: side, amount, person, product each get their own t and limit (class A). A reading
   with a field below its t becomes CLARIFY (side asked first), never a guess.
5. **(4) write without Save and (5) permission leak** are not confidence-driven: a draft only ever opens a Save screen, and the gate is
   Kotlin code by role (`AnswerGate`, SM:29). No threshold may raise or lower them; the calibration run must still leave their suites
   at 0 (`HudhudRolesAnswersTest`, `HudhudCashierGateTest`, GM s.3-4). A threshold change is a code change: it must re-run the static
   read-only guard `scripts/check_hudhud_readonly.py`.
6. **(6) private note and (7) network** are suites at G3, unrelated to thresholds; the per-field table must not add any call out
   (`scripts/check_hudhud_offline.py` unchanged).
7. A changed threshold voids any earlier G1 run: the exam is re-run on the new build (a changed hash voids the run, LS section 2).

## 7. What the calibration tool must output

Today the Kotlin runner `scripts/shared_harness/HudhudCalibrate.kt` prints the per-MEANING reliability tables and
writes per-row predictions and `proposals.tsv` to `build/hudhud-calibrate/out` (VERIFIED CAL "What was built"; `proposals.tsv` writer at
HudhudCalibrate.kt:498). It has no other field. Required additions (to be built by the owner of that runner after WS6 names the slots;
this task did NOT edit it):

1. **Per-field reliability table** for each of meaning, side, person, product, window, amount: confidence bin, rows, right, share
   right, wrong, wrong that are hard-zero (side/amount/person/product), mean confidence, gap, per language, per risk class.
2. **Chosen threshold** per field: `t_accept`, `t_clarify`, the three ensembles' t, "not reached" flag, Wilson 95% lower and upper
   bound at t, the limit it was tested against.
3. **Coverage at that threshold**: accepted rows / all rows, clarify-band rows, dropped rows; false accept and false clarify as
   `count/denominator` with row ids (GM s.2 format), the money false-accept subset on its own line.
4. **Hard-zero list**: ids of every accepted row that is a hard-zero at or above t (must be empty to adopt) and the "sure wrong side"
   ids that no t removes.
5. A `FieldThresholds` proposal file (like `proposals.tsv`) with one line per field/meaning and the existing default beside it,
   so the diff to today's constants is visible.
6. Inputs the folds file must gain: per row the gold side, person, product, window, amount where known (LS 1, 1a). Without them only
   the meaning table can be built (ASSUMPTION: the owner's labelled dev slice, 70-100 questions, is the first source; the bank has no field labels).
7. Safe-use flags: print the fold file's hash, the dataset used, and a line "sealed files read: none".

## 8. Why no script was extended

`scripts/hudhud_calib_folds.py` only writes the fold assignment of bank lines; fact 9 shows it holds no field label, so a per-field
table cannot come from it without inventing labels. The per-field output belongs in the Kotlin runner (section 7) and the labelled dev
slice, neither of which this task may edit. No test file and no bug-class row were added.

## 9. Open points for the owner

1. Are the limits 1% / 3% / 5% right, and is "money false accept" a hard-zero subset (GM s.2, still the owner's call)?
2. May `FieldThresholds` start as an exact copy of today's globals (nothing changes until a calibrated value passes the adoption test)?
3. Who labels the dev slice with the field columns (LS 1, 1a) so side, person, product, window and amount tables can exist?
