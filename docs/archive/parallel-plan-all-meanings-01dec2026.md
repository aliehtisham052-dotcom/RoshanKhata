# Parallel plan: all meanings at once, in workstreams (1 Dec 2026, v2)

Status: PROPOSED (docs only). Nothing here trains, generates training data, or changes code. It replaces the sequential
wave ORDER of `docs/skill-map-all-meanings-01dec2026.md` (W1..W6) with parallel workstreams; that file's tables stay and
are the meaning list this plan works from. Tags: VERIFIED (file:line or command given) or ASSUMPTION.

## 0. The owner's direction and the fixed constraints

Owner's direction (1 Dec 2026, as relayed to this session): the model is to cover everything data-related in the app, the 65
meanings plus `name_story` and `who_owes_least`, as ONE complete plan run in PARALLEL workstreams, not one skill at a time;
abundant tokens; up to 50 agents allowed; Claude picks skills and order; quality high-end. (Relayed by the main session; not
re-read from a file - ASSUMPTION that the wording is exact.)

Constraints this plan keeps (each VERIFIED in the file named):

| # | Constraint | Source |
|---|---|---|
| K1 | No training and no training-data generation before the owner signs G0; G0 is NOT signed today | `docs/g0-gate-report-30nov2026.md` lines 5, 26, 201 |
| K2 | Gates G0, G1a, G1b, G2, G3, G4, G-R with their sets and thresholds; any hard zero > 0 under any seed = FAIL | `docs/hudhud-gates-and-registry-01dec2026.md` lines 15-26 |
| K3 | D25: Claude-written sentences are INPUT examples only; labels from rules, the owner or humans; never Claude as label target; e5 embeddings only; C5 never trained on Claude text; no sealed sentence by Claude; tag every Claude sentence | `docs/decisions-30nov2026.md` line 11; `docs/ai-terms-check-30nov2026.md` lines 116-118 |
| K4 | An open-weight model may PROPOSE a label only under Apache 2.0 (e.g. Qwen3-0.6B), and a human spot-checks it; it is a proposal, never the final label | Licence: `docs/ai-terms-check-30nov2026.md` lines 37, 57 (VERIFIED). That such a proposal fits D25(a) when a human confirms is ASSUMPTION (D25 names rules, owner, humans; a model proposal is not named) |
| K5 | D40: seven hard zeros - wrong side, wrong amount, wrong person or product, write without Save, owner figure to a cashier, private note spoken at the counter, network call during a text answer | `docs/decisions-01dec2026.md` line 49 |
| K6 | Sealed exam per LANGUAGE exists in the repo design; a sealed exam per meaning GROUP is a proposal; Test A opens once at G1 (D32), a second attempt needs A2 (D39); R only at G-R | `docs/decisions-01dec2026.md` lines 19, 42; skill map section 2 point 4 |
| K7 | Anthropic: narrow non-generative classifier; the Fin chat covered a money paid/received classifier only; open-ended generation or a general assistant is prohibited; no formal written authorization | `docs/ai-terms-check-30nov2026.md` lines 94-120; `docs/evidence-anthropic-fin-chat-30nov2026.md` lines 28-29 (cited by skill map section 2 point 1) |
| K8 | The permission gate is Kotlin, per answer (AG:24-28, AB:706), not the model; `party_balance` has no gate (AB:1187-1203) | skill map rows 30 and section 2 point 6 |
| K9 | Pilot = D27 option A (entry_gave, entry_got, to_get, to_give + `transaction_status`) | `docs/decisions-01dec2026.md` line 14 |
| K10 | The label files are frozen data under the manifest (22 manifest rows name `shared/hudhud/`); `name_story` and `who_owes_least` are in the label map (rows 24, 33) but not in the nine label files | `grep -c "shared/hudhud/" docs/hudhud-data-manifest.tsv` = 22; `docs/hudhud-label-map.tsv` lines 24, 33 (VERIFIED 1 Dec) |

## 1. Meaning groups (67 meanings, six groups; replaces "waves" as the unit of work, not as an order)

| Group | Meanings (row # of the skill map) | Count | Risk mix | In Fin scope today |
|---|---|---|---|---|
| M money direction (pilot) | 21, 22, 37, 38 + `transaction_status` field | 4 | A | yes (D27) |
| P party reads | 23, 24, 25, 30, 32, 33, 34, 35, 36 + `who_owes_least` | 10 | A | no |
| S shop money figures | 17, 18, 19, 20, 26, 27, 59, 60, 61 | 9 | B | no |
| K goods, stock, cheques, staff, activity | 28, 29, 31, 39, 40, 41, 42, 43, 53, 54, 55, 56, 57 | 13 | B/C | no |
| I counts, shop/app info, help | 11-16, 44-52, 58, 62 | 17 | B/C | no |
| T small talk, actions | 1-10, 63, 64, 65 + `name_story` | 14 | C | no |

Total 4 + 10 + 9 + 13 + 17 + 14 = 67 (VERIFIED by count against the skill map rows; the 65 + 2 extra).
Group T stays rule-only by default (recommendation, section 7 risk R4); its workstream only writes the decision and the
rule tests, unless the owner says otherwise.

## 2. Workstreams that run AT THE SAME TIME from now (docs and tooling only until G0)

Rule for every workstream before G0: specs, rules, tests and tools on INVENTED fixtures only (the precedent:
`docs/g0-gate-report-30nov2026.md` section 15); no sentence that could become training or exam data is written; no network;
no sealed or personal file opened. Owner file sets never overlap; files shared by everyone belong to the integrator (WS0).

| WS | Name | Owns (only these files; new files unless marked "existing") | Produces before G0 | Produces after G0 |
|---|---|---|---|---|
| WS0 | Integrator (main session) | existing: `docs/decision-log.md`, `docs/decisions-*.md`, the bug-class register and `scripts/check_bug_classes.py`, `scripts/hudhud_cycle.sh` wiring, `docs/hudhud-data-manifest.tsv`, `CLAUDE.md`, this file, the skill map | merges each WS's proposed register rows and wiring; one commit per WS; owner question list | same |
| WS1 | Front-door kind decision | `docs/frontdoor-kind-spec.md`, `scripts/hudhud_frontdoor_stress.py` + `scripts/test_hudhud_frontdoor_stress.py`, `docs/frontdoor-stress-blueprint.md` | the spec of the first decision every sentence meets (data question / entry draft / app-info / small talk / out of scope / casual talk carrying a data ask / CLARIFY), its failure kinds, and a stress-set blueprint (families: chatty openers, mixed Urdu-English, filler words, two asks in one, typo and ASR noise, polite indirect asks); tool tested on invented fixtures | the stress set itself written by humans (owner, second person, shopkeepers), never Claude, sealed like an exam (it measures the owner's complaint) |
| WS2 | Label-basis rules per group | existing `scripts/hudhud_bank_relabel_check.py` + its test; new `docs/label-basis-{P,S,K,I,T}.md` | for each meaning: R, R+Hm or R+OW (open-weight Apache-2.0 proposal + human spot check, K4), the rule text from the C0 dispatch (H:2339-2436), the human check size (proposal: 100% for class A, a stated sample for B/C), the disagreement rule (human wins, row goes to CLARIFY or out) | the relabel run per group on the bank's rows; human spot-check sheets for the owner |
| WS3 | K2 generator frames per group | existing `scripts/hudhud_k2_generate.py`, `scripts/hudhud_k2_noise.py` and their tests, `docs/hudhud-k2-lexicon.tsv`; new `docs/k2-frames-form-{P,S,K,I}.md` | frame FORMS per group (slots: NAME, AMOUNT, GOODS from TradeVocab, WINDOW, UNIT), per-group caps (D36: min(60, 5% of cell)), new slot kinds (date window, product), the noise allow-list extended for the new groups' label-flipping words, fixture tests | the frames are filled by owner + Claude together (D31(3)), every Claude row tagged `claude-input`, then generated only through `hudhud_cycle.sh` |
| WS4 | Exam blueprints per group | `docs/exam-blueprint-{M2,P,S,K,I}.md` (no sentences) | per group: families (e.g. P: wrong-person, wrong-side, two-people, nickname; S: window, cashier role; K: product near-miss, unit), quotas per language, hard-negative families, custodian, writers (non-Claude), size proposal; leak rules D26/D37 apply against all protected sets | human writers write; owner seals (hash before use, D32 custody) |
| WS5 | Entity and guard tests | new Kotlin tests only: `shared/src/desktopTest/.../HudhudGroupGuardsTest.kt`, `.../HudhudPartyBalanceGateTest.kt`, `.../HudhudWindowEntityTest.kt` (names proposed) | tests that pin today's guard decisions per group (person, product, window, amount; CLARIFY on several candidates), a test per gated meaning that a cashier gets "owner only", a test documenting that `party_balance` is ungated (passes today; flips if the owner gates it). Cannot compile here (section 7) | CI compile and planted-bug proof (one bug per run, lesson in g0 report s.18) after the owner's push yes |
| WS6 | Product field and hard-zero counting | existing `docs/label-schema-30nov2026.md`, `docs/gate-metrics-30nov2026.md`, `scripts/hudhud_testa_eval.py` + test, `scripts/hudhud_predictions.py` + test | schema amendment: `product` and `window` fields (D40 says a product label is a code change, line 49); evaluator counts kind "product" in the same wrong-person-or-product count with row ids; brings gate-metrics in line with D40 (seven, the known gap, g0 report line 12); tests on fixtures | runs on real exports |
| WS7 | Per-field thresholds | existing `scripts/hudhud_calibrate.sh`, `scripts/hudhud_calib_folds.py`; new `docs/thresholds-per-field.md` | method: one threshold per field (meaning, side, person, product, window, amount) from calibration folds; the CLARIFY band; false-accept limit proposal per risk class (A stricter than B, B than C); today thresholds are constants (g0 report s.10 item 5) | calibration on dev folds only (never sealed) |
| WS8 | Phone token and speed budget | existing `scripts/hudhud_token_report.py`, `scripts/hudhud_speed_sample.py`; new `docs/phone-budget-all-meanings.md` | budget for a 67-way head vs the 5-way pilot: size, P50/P95/P99, RAM, cold start; inputs known: e5 INT8 118.09 MB, laptop median 8.2-8.7 ms, RAM peak 1,125 MB (g0 report line 13, PC only); the phone figure is missing; a one-click phone pack spec that reads no personal file | the owner's phone run; G2 limits proposed from it |
| WS9 | Evaluation harness per group | new `scripts/hudhud_group_eval.py` + test, `docs/exam-blueprint-schema.tsv` (the machine format WS4 fills) | per-group, per-language, per-family scores; the seven hard zeros split into sentence-level (5) and suite (2) per D40; side-by-side vs C0; 5-seed mean and worst; frozen-prediction export before any opening (gates doc R1) | runs at G1 per group |
| WS10 | Scope and rights | new `docs/scope-request-all-meanings-draft.md`, `docs/cr-all-2.md`; existing `docs/hudhud-rights-register.tsv` (rows for new groups only) | a draft reply for the Anthropic ticket the OWNER sends himself (describes "an AI chatbot inside a business ledger app", no names, K7 wording: non-generative classifier over 67 fixed meanings, Claude text as input examples, labels by rules/humans); per-group accept-risk wording per D25(d) as the fallback; CR-ALL-2 text | register rows when data starts |
| WS11 | Casual-talk evidence | new `docs/casual-talk-gap.md` | reads `docs/frontdoor-audit-01dec2026.md` IF it exists (it does not on 1 Dec, VERIFIED by `ls`); otherwise lists from the code which casual forms C0 drops (read only); feeds WS1 | maps the owner's real complaints (names removed) to WS1 families |

Model work per group therefore runs across workstreams at once: e.g. group P gets its label basis (WS2), frames (WS3),
blueprint (WS4), guard tests (WS5), harness rows (WS9) and scope text (WS10) in the same days. No group waits for another
group's training.

## 3. Gate order = SAFETY order (what must be green before a group may SHIP), not work order

Work runs in parallel (section 2). Shipping a group's learnt sense (the model answers it instead of C0) needs, in this order:

| Step | Must be green | Applies to |
|---|---|---|
| S0 | G0 signed by the owner (global, once) | all |
| S1 | Scope: inside Fin scope (M only) or the owner's written answer from Anthropic, or the owner's per-group accept-risk in writing (D25 d style) | P, S, K, I (T only if the owner wants it learnt) |
| S2 | Label basis: the group's relabel run done, human spot check passed, 0 rows labelled by Claude's judgement | each group |
| S3 | Group exam sealed: human-written, leak-checked (D26, D37) against every protected set, SHA-256 recorded before use | each group |
| S4 | G1a/G1b on that group: the five sentence-level hard zeros = 0 under all 5 seeds; better than C0 per class beyond seed noise; product held by entity metrics (D40) | each group |
| S5 | G2: Android = Windows on golden vectors; inside the phone budget (WS8); no network | the build carrying the group |
| S6 | G3: suites green - permission matrix for every class B meaning; `party_balance` decided by the owner (gate it or accept ungated) before P ships; private-note and network suites 0 | each group |
| S7 | G4 shadow: disagreement counts per class on real use, no hard-zero violation | each group |
| S8 | G-R: R opened once, the owner's separate yes | the release |

Safety ORDER between groups (recommendation): M can ship first because it alone is in scope today (K7, K9); P only after M
has passed G1 (P is class A and needs the person guard proven again); S, K, I may ship in any order once their own S1-S7 are
green; T stays rule-only unless the owner decides. A group that is not green stays on C0 - C0 keeps answering every meaning
(skill map CR-ALL-1 text, still valid).

Attempt accounting (ASSUMPTION, extends gates-doc R1 and D39): each sealed group exam opens once; all candidates are frozen
and exported before the opening; a failed group needs a fresh exam (as A2) - it does not reopen the same one.

## 4. What the owner gives (least effort first)

| # | Item | Effort | Blocks |
|---|---|---|---|
| O1 | Say yes/no to CR-ALL-2 (this plan replaces the waves; per-group gates) | read-and-yes | the plan |
| O2 | Sign G0 when Claude says its list is closed (already pending: g0 report lines 17-20) | read-and-sign | all training and data |
| O3 | party_balance for a cashier: gate it or keep ungated | yes/no | P shipping (S6) |
| O4 | Group T: rule-only (recommended) or learnt | yes/no | T |
| O5 | Bring `name_story`, `who_owes_least` into the label files (after G0, a data change) | yes/no | P, T |
| O6 | Send the prepared scope message on the Anthropic ticket himself, or sign the per-group accept-risk line | copy-paste and send, or one line per group | S1 for P, S, K, I |
| O7 | Push yes for the Kotlin tests (CI compile, planted-bug proof) | yes | WS5 |
| O8 | One phone run of the budget pack (double-click / install, reads no personal file) | about 15 minutes, ASSUMPTION | WS8, G2 |
| O9 | Optional, high value: 20-30 real casual asks that went wrong, names removed, in his own words | 30 minutes | WS1, WS11 |
| O10 | Human writers for the sealed exams per group (owner, a second person, shopkeepers) and custody | the largest real effort; cannot be done by Claude (K3) | S3 for each group |
| O11 | Spot-check sheets for class A labels (P), proposed by rule or an Apache-2.0 model | a sheet per group, yes/no per row | S2 for P |

## 5. Dependency graph (text)

```
WS11 casual evidence ──> WS1 front-door spec ──> (after G0) human stress set ──> measured at G1 for every group
WS6 schema product/window ──> WS3 frames (slots) ──> (after G0) K2 rows per group
                          └──> WS9 harness counts ──> G1 per group
WS4 blueprints ──(format from WS9 schema)──> (after G0) human exam writing ──> seal (O10) ──> G1 per group
WS2 label basis ──> (after G0) relabel run + spot check (O11) ──> training pool per group
WS7 thresholds ──> needs WS6 fields ──> calibration (after G0, dev folds) ──> G1/G3
WS8 budget ──> O8 phone run ──> G2 limits
WS5 guard tests ──> O7 push ──> CI proof ──> G3
WS10 scope ──> O6 ──> S1 per group
O2 (G0 signature) gates every "(after G0)" arrow above.
```
Independent today (no input needed from another WS): WS1, WS2, WS4, WS5, WS6, WS8, WS10, WS11. Waiting on a format only:
WS3 (WS6 slot names), WS7 (WS6 fields), WS9 <-> WS4 (WS9 owns the schema; WS4 fills it).

## 6. Agents per workstream (models; no Haiku; Fable only with the owner's yes)

| WS | Builders (concurrent) | Model | Why |
|---|---|---|---|
| WS1 | 2 (spec; tool) | Opus spec, Sonnet tool | the owner's complaint; judgement-heavy |
| WS2 | 5 (one per group P, S, K, I, T) | Opus | label basis is the D25 line; mistakes are hard zeros |
| WS3 | 2 (forms; generator code) | Sonnet | mechanical once WS6 names the slots |
| WS4 | 5 (one per group) | Opus | exam families decide what is measured |
| WS5 | 3 (party, goods/window, permission) | Sonnet | Kotlin tests from known code lines |
| WS6 | 1 | Opus | schema and evaluator are shared by every gate |
| WS7 | 1 | Sonnet | method doc and fold tool |
| WS8 | 1 | Sonnet | budget arithmetic and the pack spec |
| WS9 | 2 (harness; schema) | Sonnet | code with fixture tests |
| WS10 | 1 | Opus | outside-facing wording; no names |
| WS11 | 1 | Sonnet | read-only code survey |
| Reviewers | 1 independent Opus per WS (11), never the builder's own session | Opus | see below |

Peak about 24 builders + 11 reviewers = 35, under the owner's 50 (ASSUMPTION that more would not help: there are only
about 24 non-overlapping file sets; more agents on one file set means conflicts).

What each independent Opus reviewer checks (read-only, invented fixtures, no network):
1. File set: the diff touches only its WS's files (section 2); anything else is a FAIL.
2. D25: no label comes from Claude's judgement; every Claude-written sentence path tags `claude-input`; no sealed or exam
   sentence written by Claude; no C5 path.
3. D40: each of the seven hard zeros is either counted (sentence-level) or named to a suite; product counted with person.
4. K1: nothing generates training rows or trains before G0; fixtures are invented and marked.
5. Gates: every claim tagged VERIFIED (file:line or command re-run) or ASSUMPTION; figures re-run.
6. Privacy and outside text: no real name, number, khata row; no app or assistant name in text meant for outsiders.
7. Tests: each new guard or rule has a test shown to fail with the bug planted (one bug per run).
8. Leak: blueprint families and frames cannot reproduce a protected sentence (D26, D37 rules applied to fixtures).
Findings fixed by severity (critical first), each with a register row proposed to WS0.

## 7. Risks and the honest limit

| # | Risk or limit | Tag |
|---|---|---|
| R1 | Training and every data run wait for G0; G0 is not signed and still has owner items (e5 SHA-256, training-time run, 70-100 real questions) | VERIFIED g0 report lines 5, 15-26 |
| R2 | The sandbox cannot compile Kotlin, so WS5 tests are unproven until the owner allows a push and CI runs them | ASSUMPTION (stated by the main session; CLAUDE.md says the schema folder is written by CI, "no local Gradle") |
| R3 | Scope: only the money classifier was described to Anthropic; P, S, K, I, T are outside the Fin answer; there is no formal written authorization for any part | VERIFIED ai-terms-check lines 94-98; skill map s.2 point 1 |
| R4 | Group T (small talk, "who are you") makes the model look more like an assistant, the prohibited side of K7; recommendation: rule-only | ASSUMPTION (Claude's reading, not legal advice) |
| R5 | The owner's real-use complaint: casual talk is not understood. The measured lists (held-out, owner, review) were built around meanings, not the front door; no list scores casual phrasing, so a green G1 can still feel broken in use. WS1 + WS11 + the human stress set are the answer; no doc `docs/frontdoor-audit-01dec2026.md` exists yet | the gap: ASSUMPTION; the missing file: VERIFIED (`ls`, 1 Dec) |
| R6 | Human writing load: five group exams plus a stress set, each by non-Claude writers, is the slowest part and sets the real calendar | ASSUMPTION |
| R7 | A 67-way head may cost more size and time than the pilot; no phone figure exists | VERIFIED (g0 report s.8: phone figures missing) |
| R8 | Label files are frozen under the manifest; adding two meanings or a product/window field is a data and code change after G0 | VERIFIED manifest count; D40 line 49 |
| R9 | `party_balance` is ungated for a cashier; learning P widens how often it is answered | VERIFIED skill map row 30 (AB:1187-1203) |
| R10 | Rule of three: a zero on N sentences is not "never" (about 0.6% upper bound at 500) | VERIFIED master plan line 44 |
| R11 | An open-weight model's proposals can carry its own errors; a human check is mandatory and class A needs 100% check (proposal) | ASSUMPTION |
