# Chatbot pipeline review: data, training tools, tests, CI, release safety (19 Dec 2026)

READ-ONLY review (branch `v2-rv2` from `kmp-desktop-16` d1860ba1). Nothing in code, data or gates was changed. The engine's
Kotlin is reviewed by another agent and is not judged here. Every name, amount and sentence in this file is invented.
Every number below comes from a command run on this tree or from the GitHub REST API on 19 Dec 2026.

## 0. The short answer

- The pipeline is safe in its core (read-only guards, offline guard, byte-for-byte relearn of `sense.bin`, ANR ratchet 0).
- It is OVER-BUILT around a training loop that master plan v2 has stopped: about 14,500 lines of the P1 pilot (Dec 1-4) are
  still tested on every push (about 4 of the Strings job's 7 minutes) and never run for real.
- Two real release holes: the Play release workflow `aab.yml` will FAIL today (its check list drifted from strings.yml), and
  there is NO size gate (the kmp-test APK is 25.10 MB against the 24.5 MB budget).
- One measurement hole that matters for this owner: his own floors (owner_set 200, owner_1000) are 100% Latin script, while his
  phone's voice input often arrives in Devanagari. No floor and no exam suite measures voice transcripts.

## 1. Inventory (scripts/: 224 files, 6.8 MB; code 50,004 lines; data/text 39,231 lines)

Legend. CI = the workflow that runs it. "self-test" = run inside `hudhud_cycle.sh --self-test` (strings.yml). "-" = nobody
runs it (checked with `git grep` over .github, scripts, CLAUDE.md).

### 1a. Release and repo guards (not chatbot-only; listed because the chatbot depends on them)

| File | Lines | Last | Run by | Verdict |
|---|---|---|---|---|
| check_hudhud_readonly.py | 199 | 16 Nov | strings, release list | KEEP, IMPROVE (scope by file NAME only, see 5) |
| check_hudhud_no_dao_writes.py + test | 443+399 | 1 Dec | strings (67 s) | KEEP; NOT in the release list (see 4b) |
| check_hudhud_offline.py | 157 | 25 Nov | strings | KEEP (needs a written exception before track F code) |
| check_main_thread.py + test | 725+347 | 3 Dec | strings (18 s) | KEEP |
| anr_guards.py + anr_ratchet.txt (ours=0) | 241+10 | 2 Dec | instrumented, strings | KEEP |
| check_16kb.py | 93 | 8 Nov | build, aab | KEEP |
| check_phone_pack.py + test | 221+133 | 2 Dec | build, aab, strings | KEEP |
| check_static_init.py | 136 | 10 Dec | strings (self-test only) | KEEP |
| check_visibility.py | 134 | 2 Dec | build | KEEP |
| test_check_visibility.py | 66 | 2 Dec | - | IMPROVE: wire into build.yml or delete (orphan test) |
| check_bug_classes.py, merge_bug_classes.py | 145, 117 | 14-15 Dec | strings | KEEP |
| check_repo_guards.py | 417 | 15 Dec | strings | KEEP |
| check_invented_numbers.py | 108 | 7 Dec | strings | KEEP |
| check_dao_gates.py | 448 | 25 Nov | strings | KEEP |
| ci_junit_summary.py + test | 91+162 | 1 Dec | build, strings | KEEP |
| run_release_checks.sh | 66 | 26 Nov | aab | CUT after fix (duplicate of the new merge_gate.sh; broken, see 4b) |
| google_services.py | 52 | 22 Oct | 4 workflows | KEEP |

### 1b. Chatbot data and shipped-asset checks (all KEEP)

gen_hudhud_bank.py (298, `--check` in strings, 18 users), hudhud_sets.py (1,094, `--check`), hudhud_manifest.py (384),
check_label_map.py (164), hudhud_glossary.py (291), gen_hudhud_catalog.py (948), check_reply_plan.py (187),
check_knowledge_atoms.py (318, plus `--self-test`), hudhud_checklog.py + test (548+362), hudhud_speed_sample.py (50),
hudhud_model_card.py (181), gen_covering_array.py (387), shared_harness/run.sh + deps.txt + stubs + gen_w.py + patch_gates.py
(the harness and its lists, in strings), shared_harness/run_win.py (laptop pack).

### 1c. The retrain cycle (needed only if gate G fails and the engine is improved "with data"; master plan v2 s.6)

| File | Lines | Last | Run by | Verdict |
|---|---|---|---|---|
| hudhud_cycle.py / .sh | 874 / 224 | 16 Dec | strings (self-test) | KEEP frozen; SIMPLIFY its self-test list (1e) |
| hudhud_review_gold.py + test | 939+1,002 | 16 Dec | self-test | SIMPLIFY: hash pins (section 3c) |
| hudhud_pairs.py, hudhud_paths.py, hudhud_g0.py, hudhud_version_parts.py, hudhud_claude_input_ledger.py | 345, 184, 68, 116, 403 | 1-4 Dec | cycle | KEEP (cycle imports them) |
| hudhud_freeze_check.py + test | 186+227 | 4 Dec | self-test | KEEP (G0 evidence; reads g0-freeze docs) |
| hudhud_calibrate.sh, hudhud_calib_folds.py, shared_harness/HudhudCalibrate.kt | 63, 192, 515 | 26 Nov-14 Dec | manual | KEEP frozen (thresholds of the shipped sense) |
| hudhud_baseline.sh, hudhud_baseline_inventory.py, shared_harness/HudhudBaseline.kt | 49, 52, 484 | 14 Dec | manual, bake-off | KEEP (bake-off baseline reuses the compile) |
| shared_harness/sense_suite.sh, HudhudCycle.kt, HudhudSpeed.kt, speed.sh | small | Dec | cycle, instrumented | KEEP |

### 1d. Superseded by master plan v2 (no real run ever; kept alive only by self-tests)

The P1 pilot of 1-4 Dec (teacher/student e5 pilot, K2 frame generator, Test A evaluator). v2 replaced it with track C
(`scripts/experiments/v2_bakeoff/contender_encoder.py` does the encoder route; it imports none of these). Proof: `git grep` finds
each only in `hudhud_cycle.sh` (the self-test loops at lines 49-57), in each other, and in docs.

| File | Lines (+test) | Commits | Last | Verdict |
|---|---|---|---|---|
| hudhud_train_pilot.py | 1,932 + 1,638 | 2 | 4 Dec | ARCHIVE (G0-gated, "no real data was trained") |
| hudhud_k2_generate.py | 2,392 | 5 | 4 Dec | ARCHIVE (v2 s.5: no AI-written training text; code-made pairs now live in v2_exam) |
| hudhud_k2_noise.py | 860 | 3 | 1 Dec | ARCHIVE |
| hudhud_token_report.py | 620 | 3 | 1 Dec | ARCHIVE |
| hudhud_group_eval.py | 694 + 528 | 1 | 1 Dec | ARCHIVE |
| hudhud_predictions.py | 418 + 941 | 2 | 1 Dec | ARCHIVE |
| hudhud_seed_report.py | 163 + 160 | 1 | 1 Dec | ARCHIVE |
| hudhud_testa_eval.py | 1,003 + 1,705 | 5 | 1 Dec | ARCHIVE (v2 scorer is v2_bakeoff/score.py + gate.py) |
| hudhud_bank_relabel_check.py | 472 + 279 | 2 | 1 Dec | ARCHIVE |
| hudhud_frontdoor_stress.py | 334 + 422 | 2 | 2 Dec | ARCHIVE |
| Total | about 14,560 lines, 17 files | | | |

Catch: 84 rows of `docs/bug-classes.tsv` name these files in their guard/test columns (train_pilot 28, testa_eval 18,
k2_generate 10, predictions 8, group_eval 5, relabel 5, frontdoor 5, k2_noise 4, token_report 1). `check_bug_classes.py` fails
when a named file is missing, so ARCHIVE = `git mv` to `scripts/archive/p1-pilot/` plus a path rewrite of those rows in the same
commit, never a plain delete.

### 1e. Manual tools and experiments

| File / folder | Size | Last | Run by | Verdict |
|---|---|---|---|---|
| hudhud_learners.sh, shared_harness/HudhudLearners.kt | 47+453 | 14 Dec | - | ARCHIVE (learner comparison done; v2 s.7 "do not repeat") |
| hudhud_recipe.sh, shared_harness/HudhudRecipe.kt | 33+353 | 14 Dec | - | ARCHIVE (recipe 2 shipped 25 Nov) |
| hudhud_dialogue_metrics.sh, HudhudDialogueMetrics.kt | 47+51 | 14-15 Dec | - (8 min 40 s) | KEEP, IMPROVE: one line in the merge gate for engine changes |
| gen_engine_map_check.py | 42 | 14 Dec | - | DELETE or wire (no caller at all) |
| join_capability_contracts.py + test | 542+244 | 16 Dec | - | IMPROVE: add the test to the self-test list or delete both |
| k5_build_candidates.py, check_knowledge_candidates.py | 847, 223 | 16 Dec | - | KEEP as tools (track D2 inputs), no CI needed |
| experiments/review_sweep (corpus 10,266 lines, Probe2, AliasProbe, MicProbe, cmp.py) | 452 KB | 16 Dec | manual | KEEP, IMPROVE: it is the best no-flip money guard and runs nowhere automatically |
| experiments/class_bank (W1-W5 pools, QC) | 3.2 MB, 20 files | 16 Dec | - | KEEP AS OWNER'S EVIDENCE, move to `docs/archive/w5/` (rights rows RS-52..56, D15-23 approval) |
| experiments/A0Dump.kt, a0_dump.sh, bakeoff_run.py, bakeoff_common.py | 584 | 14 Dec | v2_bakeoff cites them | KEEP (bake-off 14 Dec evidence; v2b reuses SIDE table) |
| experiments/HudhudSeedSide.kt, hudhud_seed_side.sh | 272 | 14 Dec | - | ARCHIVE (seed study done, docs/seed-instability-14dec2026.md) |
| experiments/HudhudReviewNoise.kt, hudhud_review_noise.sh | 109 | 15 Dec | review_gold | KEEP while pins exist (3c) |
| experiments/dialogue, experiments/reply | 2+1 files | 14-15 Dec | jvm test, check_reply_plan | KEEP |
| experiments/v2_exam (13 files, 51 tests) | 206 KB | 19 Dec | - | KEEP; IMPROVE: its tests run in no workflow |
| experiments/v2_bakeoff (35 files, 79 tests) | 210 KB | 19 Dec | laptop | KEEP; IMPROVE: same (no CI) |
| check_khata_headers.sh, pack_khata_web.sh | 20, 10 | Nov | CLAUDE.md | out of scope (web khata), KEEP |

Verdict counts (files): KEEP about 150, SIMPLIFY 3 (cycle self-test list, review_gold pins, run_release_checks to merge_gate),
IMPROVE 8, ARCHIVE 25 (17 pilot + 8 manual/experiment), DELETE 1-3 orphans, owner's evidence 1 folder (20 files).

## 2. Docs: stale, duplicated, contradictory (153 files in docs/)

- 65 docs are named by no script and no test (list by `comm` of `ls docs` against every `docs/...` path in scripts/ and shared/).
  Most are dated evidence (11 `anr-fix-*` and 2 `anr-audit-*`, 6 `exam-blueprint-*`, 5 `label-basis-*`, 4 `k2-frames-form-*`,
  `pc-runbook-e5-30nov2026.md` 779 lines). They harm nothing but make the next session read the wrong plan.

| Problem | Files | Evidence | Fix |
|---|---|---|---|
| CONTRADICTION: D4 says "no large on-device language model" | `decision-log.md` row D4; `hudhud-master-plan-v1.md` "Never" 1 | v2 (18 Dec) and track F design an optional downloaded model; the log ends at D87 (8 Dec) and has no row for v2 or the 13 Dec D15-xx series | Owner: one new log row "D88 (18 Dec): master plan v2 amends D4: optional separate download, base app has no model"; v1 "Never 1" gets a pointer |
| CONTRADICTION: v1's ten-step cycle "bank sentences, ensemble retrained" | `hudhud-master-plan-v1.md` steps 6-8, phase table | v2 s.2: "Training of the classifier stops" | Add one line at the top of v1: "steps 6-8 and phases 3-8 paused by v2; floors and hard zeros still apply" |
| STALE dates | v1 phase table (phase 3 "4-20 Dec", phase 4 release "21-27 Dec") | today is 19 Dec; gate G not run | same top line |
| SUPERSEDED plans | `training-window-plan-14dec2026.md`, `training-window-checkpoint.md`, `training-window-o1-list.md`, `training-window-3-analysis.md`, `w5-scale-up-spec-16dec2026.md`, `parallel-plan-all-meanings-01dec2026.md`, `training-data-plan-p1-30nov2026.md`, `training-pilot-code-02dec2026.md`, `training-pending-04dec2026.md`, `handover-29nov2026.md`, `pilot-payment-intent-scope-01dec2026.md`, `k2-generator-design-01dec2026.md`, `wide-variety-plan-09dec2026.md`, `scope-request-all-meanings-draft.md` | v2 replaces them | ARCHIVE to `docs/archive/` AFTER the scripts that read them move (training-window-plan is read by `test_hudhud_review_gold.py`; parallel-plan by group_eval and frontdoor_stress) |
| DUPLICATED decision files | 8 `decisions-*.md` + `decision-log.md` | the log is the index; `hudhud_manifest.py --check` and `hudhud_freeze_check.py` read the log | KEEP all (evidence); only add the missing rows |
| DUPLICATED release list | `scripts/run_release_checks.sh` vs `scripts/merge_gate_steps.py` (09f92aae) | both run strings.yml checks; one by hand list, one by parsing | one source: aab.yml calls merge_gate |
| CLAUDE.md | 4,797 lines | every session reads it | out of scope here; a separate trim is worth it |

## 3. The data

### 3a. bank.tsv (13,374 rows, 65 labels, 2 columns, no language column)

| Measure | Value | Reading |
|---|---|---|
| Label balance | min 198 (address, salaam, hello), max 212 (activity) | flat by construction; fine |
| Exact duplicate rows | 19 (BC-1445) | harmless to the perceptron except a small weight bias; fix only with the next bank change |
| Duplicates after case/punctuation folding | 35 extra rows | same class as BC-1445; add to it |
| Same text, two labels | 0 exact; 1 after folding (`ह ल` hello vs how_are_you, a two-letter Devanagari greeting) | low |
| Bag-of-words collisions across labels | 4: `gave {NAME} 500` (entry_gave) vs `{NAME} gave 500` (entry_got); `hudhud`/`kak` (address vs hello) | the first is CORRECT and shows the money side rests on word ORDER n-grams only; keep it as a pinned contrast test |
| One-word rows | 355 (address 63, thanks 47, praise 40, hello 39) | fine for talk labels |
| Script share | Arabic letters 5,927 (44%), Latin 4,510 (34%), Bengali 1,473 (11%), Devanagari 1,464 (11%) | |
| Language share | 9 languages x about 1,495 rows each (650 first round minus 130 held out, plus 975 second round) | Roman Urdu is only about 11% of the bank; Indonesian, Bengali, Farsi and Arabic have the same weight as Roman Urdu |
| Provenance | 13,369 AI_AGENT_POOL, 5 UNKNOWN, 0 OWNER (docs/bank-provenance.tsv) | allowed for a classifier (D45 ruling); NOT for an assistant fine-tune (v2 s.5) |
| Doubtful labels | none found by the collision scan; the 4 money labels' rows read in sample are correct | a real label audit needs a native reader per script (owner item) |

### 3b. The owner and review sets

| Set | Rows | Script |
|---|---|---|
| owner_set.tsv | 200 | 100% Latin |
| owner_1000.tsv | 1,000 | 100% Latin |
| review_d.tsv | 1,115 | Latin 555, Arabic 374, Devanagari 98, Bengali 88 |
| review_o.tsv | 1,167 | Latin 586, Arabic 371, Devanagari 135, Bengali 75 |
| heldout.tsv | 1,170 | Latin 393, Arabic 519, Devanagari 130, Bengali 128 |

HOLE: the owner floors (159/200, 812/1,000) never see a Devanagari voice transcript of an Urdu sentence (for example
"जावेद को 650 दे आया", BC-1420), although that is how his phone's microphone often writes Urdu. The Devanagari rows of the
review sets are Hindi written by reviewers, not voice output.

### 3c. Hash pins and the noise machinery (what Track E needs today)

There are THREE separate pin systems:

| System | Where | What it pins | Who fails |
|---|---|---|---|
| G0 freeze | `docs/g0-freeze-hashes.tsv` (22 rows) via `hudhud_freeze_check.py --record/--check` | manifest, rights register, sense.bin and more at 263c3234 | the cycle (G0 evidence) |
| Data manifest | `docs/hudhud-data-manifest.tsv` via `hudhud_manifest.py --check` | size + sha256 of every shipped data file | strings.yml |
| Noise pins | Python constants in `scripts/hudhud_review_gold.py`: `REVIEW_SHA_W2`, `SHA_W3`, `NOISE_W2`, `NOISE_W3`, `CHURN_MONEY_W2/W3`, `MEAN_BAND_W3`, `PLAIN_NOISE_W2`; and the same numbers in the TEXT of `docs/training-window-plan-14dec2026.md` | sha256 of owner_set, owner_1000, review_d, review_o | `test_hudhud_review_gold.py` classes `Bound` and `BoundW3` -> the cycle self-test -> strings.yml |

Is it simple enough to trust? The idea is sound (a rule measured on one file must not judge another), but:
1. The pin hashes the WHOLE file, so a gold-only change (Track E moves 8 rows to Remind/Reorder) is treated like new sentences.
   The noise is a property of the sentences and the bank, not of the gold column.
2. A re-pin is NOT one command: run `scripts/experiments/hudhud_review_noise.sh` (20 ensembles x 15 seeds, the header says about
   45 s a model on 2 cores, the plan says about 40 min end to end), then `hudhud_review_gold.py pairs`, then hand-edit about 8
   constants AND the plan text (the test greps the plan for each number).
3. Under v2 no retrain is planned, so windows 2 and 3 judge a cycle that will not run.

Recommendation (one decision): keep the windows frozen, but change the pin to hash only the INPUT columns (sentence and the
sentence before it), and keep a small `gold-changes.tsv` (row, old gold, new gold, reason, decision id) that the test reads. Then
Track E's 8 gold moves need no noise run: they are logged, reviewed and the test stays green. If the owner prefers the current
pins, the honest path is the 40-minute noise run, then the hand edit; nothing else. Until one of the two is done, Track E cannot
merge without turning the Strings job red.

### 3d. Knowledge atoms and licence registers (what blocks release)

- `shared/hudhud/knowledge/atoms.tsv`: 90 atoms (89 ACTIVE, 1 DRAFT); flags: 10 tax, 5 scholar; every review is
  "claude-review" (none by a person).
- `docs/knowledge-licence-register.tsv`: 65 sources: 25 MUST_KEEP, 28 NEEDS_PERMISSION, 12 SKIP_REPLACE; risk HIGH 7.
- `docs/knowledge-source-replacements.tsv`: 71 cards (65 ACTIVE; of these 52 cite a NEEDS_PERMISSION source, 13 a SKIP_REPLACE one): REPLACE_SOURCE 35, REWRITE_FROM_SOURCE 24, DROP 10,
  ASK_PUBLISHER 2; checks needed: PK_LAW 6, SHARIAH 5, both 4.
- BLOCKS a release that ships these atoms: (a) the 6 ACTIVE cards marked DROP (4 more are already DRAFT) and the cards whose only source is HIGH risk must be set to
  DRAFT (the app shows ACTIVE only); (b) the 5 scholar-flagged cards and BC-1390 (Zakat) wait for a Hanafi scholar; (c) the 10
  tax cards need a dated Pakistani source. Cheapest safe path: ship with only MUST_KEEP-sourced, non-flagged cards ACTIVE; the
  rest DRAFT until replaced. That is a data edit of one column, guarded by `check_knowledge_atoms.py`.

## 4. CI (REST API, last 8 green runs each, minutes)

| Workflow | Green run times | Trigger | Notes |
|---|---|---|---|
| Android CI (build.yml) | 25-64 (unit tests 23 min, R8 APK 7 min, lint 2.5 min) | push main/kmp-*, PR | publishes kmp-test APK; does NOT wait for on-device tests |
| On-device tests (instrumented.yml) | 48-62 (emulator 48 min) | push main/kmp-* | `cancel-in-progress: true`: of the last 30 runs 20 cancelled, 8 green. Last green on-device commit: e45930ef, 17 commits behind head |
| Strings (strings.yml) | 5-10 (cycle self-test 237 s, no-DAO-writes 67 s, readonly 24 s) | almost every path | the real gate for chatbot data; name is misleading |
| Windows app (desktop.yml) | 13-78 | push | |
| Keyboard (keyboard.yml) | 10-14 | push | |
| Release AAB (aab.yml) | 4-6 | manual only | last run 13 Oct on main |

### 4a. Redundant or duplicated

- `check_phone_pack.py` runs in build, aab and strings (three modes: present, absent, self-test): fine, not redundant.
- `anr_guards.py --self-test` runs in strings AND instrumented: drop the instrumented copy (seconds; harmless).
- `run_release_checks.sh` (aab) and `merge_gate_steps.py` (local) both re-run strings.yml: keep ONE (merge gate).
- The cycle self-test runs 22 test files; 10 of them test only the archived pilot (1d). Removing them cuts about half of its
  237 s (estimate from file sizes; measure after the move).

### 4b. A release blocker found: aab.yml will fail today

`run_release_checks.sh` compares its hand list with `grep -oE 'python3 scripts/[a-z_0-9]+\.py( --[a-z]+)?' strings.yml`. Run
on this tree, the two differ in 4 entries (`check_reply_plan.py`, `check_phone_pack.py`, `check_knowledge_atoms.py --self`,
`merge_bug_classes.py --self`), so the script exits 1 and the signed AAB is never built. The same grep also cannot see any line
written `python3 -I scripts/...` or a second command after `&&`, so even after the list is fixed the Play gate SKIPS:
`check_hudhud_no_dao_writes.py` and its test, `patch_gates.py --check`, `test_check_main_thread.py`, `test_check_phone_pack.py`,
`anr_guards.py --self-test`, `check_static_init.py --self-test`, `check_knowledge_atoms.py --self-test`.
Cheapest fix (Claude, 1 commit): aab.yml runs `bash scripts/merge_gate.sh` (it parses every `run:` line), delete
run_release_checks.sh, rewrite its 1 register row. Verify locally first; the first real aab.yml run publishes `release-aab` and `release-test`, so it needs the owner's yes.

### 4c. What the local merge gate (agent in /tmp/wt-t2) must ALSO cover

It already runs every strings.yml `run:` line plus patch_gates and the register newline. It must also:
1. build.yml's python checks: `check_visibility.py --self-test && check_visibility.py` (seconds).
2. The shared harness full run (`scripts/shared_harness/run.sh`, about 2,060 tests) and the type check when any engine or
   `shared/hudhud/**` file changed (the strings job only checks the harness LISTS).
3. `python3 -m unittest` in `scripts/experiments/v2_exam` and `v2_bakeoff` (51 + 79 tests; no workflow runs them).
4. The review-sweep no-flip diff (`review_sweep/cmp.py`, about 2 min compile + run) when an engine file changed: a changed money
   DRAFT must be listed and accepted. This is the cheapest guard against a silent money-side flip and it runs nowhere today.
5. An APK size check when an APK is at hand (see 5).
6. A warning when the last green on-device commit is more than N commits behind (REST API, optional).

## 5. Release safety and ANR for the chatbot

| Guard | Where | Covers | Gap |
|---|---|---|---|
| Read-only (no write, send, setting) | check_hudhud_readonly.py (strings) | files named `Hudhud*` / `Answer*` | scope is by NAME: a helper named otherwise (track F's `:modelruntime`, a future `ModelBridge.kt`) is unseen. Cheapest: also scan the harness closure (deps.txt), as check_hudhud_offline.py already does |
| No DAO write | check_hudhud_no_dao_writes.py + self-test (strings) | same name scope, derived from KhataDao | same scope gap; and NOT run by the Play release gate (4b) |
| Offline answer | check_hudhud_offline.py | engine closure | track F will need one written exception (model download path only, never the answer path) |
| Main-thread waits | check_main_thread.py (static) + MainThreadWatchdog + StrictModeWatchTest (device) | blocking calls reachable from UI | fine |
| ANR on device | instrumented monkey 4,000 events, `anr_ratchet.txt ours=0`, AnrSafetyNetTest (unit) | real ANRs on an x86_64 API-30 emulator | the run is cancelled 2 of 3 times (4); no arm64, no low-RAM device, no API 24-29 |
| Every screen opens | EveryScreenOpensTest, MoreEntriesOpenTest | the chatbot sheet opens | same cancellation gap |
| Chatbot on device | HudhudOnDeviceTest, HudhudMoneyInOnDeviceTest, HudhudBusinessIsolationOnDeviceTest | answers, money-in, shop isolation | fine |
| Speed | HudhudSpeedOnDeviceTest, PhoneBudgetRun (devtools pack) | p50/p95/p99 REPORT ONLY | no budget fails a run; v2 device gates (p95 <= 8 s, peak <= 1.2 GB) are "targets, not measured" |
| Deadline | `ui/EngineDeadline.kt` (suspending timeout, replaces a stuck worker) | written for the model route | "Nothing calls it yet": fine today (rules + sense only); must be wired before any model call |
| 16 KB pages | check_16kb.py on the APK (build) and the AAB (aab) | native libs alignment | fine today (no native runtime); track F's `.so` must pass it |
| Test pack out of Play | check_phone_pack.py `--expect absent` (aab) | devtools not shipped | fine |
| Size budget 24.5 MB | build.yml prints `::notice` only | nothing fails | kmp-test APK = 25,103,024 bytes (25.10 MB) on 19 Dec; the Play APK of 8 Nov was 19,184,006. The dev APK carries the test pack, so the Play size is unknown until aab.yml runs. Cheapest guard: fail aab.yml when the universal APK built from the AAB exceeds 24.5 MB, warn in build.yml above 25.5 MB |
| Model off by default | track F design (three locks, kill switch in live.json) | future | design only; BC-1500..1502 open |

What could still crash or hang on a real phone, and the cheapest guard:
1. A real ANR on an arm64 phone that the x86_64 emulator never shows (Play vitals is the only signal). Guard: make on-device runs
   complete: `cancel-in-progress: false` for the kmp branch head, or run instrumented once per merge batch (`workflow_dispatch`
   after the lead's push). Owner: none. Claude: 1 line.
2. The first chatbot question decodes `sense.bin` (434,933 bytes) inside `HudhudSense`'s lock (lazy loader). Safe while every
   caller is off the main thread (the sheet uses Dispatchers.Default). Guard: a unit test that `HudhudSense` is never touched from a
   main-thread path (add its symbols to check_main_thread.py's watch list). Engine agent to confirm.
3. Very long input (a pasted paragraph or a voice transcript of a minute): no length cap was found in the pipeline checks. Guard:
   one test feeding 5,000 characters through `Hudhud.understand` in the harness, with a time bound. (Engine agent.)
4. A Play release built from a stale or failing gate (4b). Guard: the aab.yml fix.
5. Track F later: runtime `.so` without 16 KB alignment, OOM at load on 3-4 GB phones. Guards are in the design; they must become
   tests before the flag can be ON.

## 6. Training and evaluation plan (tracks A-F, gate G)

### 6a. Over-built

- The retrain machinery (cycle, windows 2/3, three pin systems, 20-ensemble noise) for a classifier v2 has frozen.
- The P1 pilot (1d), still tested on each push.
- 9 languages with equal bank weight while the users are Pakistani shopkeepers; Sindhi, Bengali, Farsi, Arabic and Indonesian are
  "beta" with no native reader. Not a cut (owner's choice), but no more effort should go to them before gate G.
- Gate G asks for 220 cases written by OTHER people (100 paraphrase + 40 direction + 40 ambiguous + 40 out-of-scope). That is the
  slowest item of the whole plan and depends fully on the owner finding writers.

### 6b. Holes

| Hole | Why it matters | Cheapest fix | Who |
|---|---|---|---|
| No voice-transcript suite | his mic often gives Devanagari for Urdu; owner floors are 100% Latin; the exam's `deva` rows are typed Hindi | OWNER160 is collected BY VOICE through the app's mic on his phone (the transcript is kept as the recogniser wrote it, script recorded), plus 20 n-best pairs; stays on his laptop like the rest | owner (speaking), Claude (the collection screen already exists in the field-test pack: check-log) |
| No act / fragment cases for S17 and S18 | the communication spec makes "top-3 recall >= 90% on 40 fragments" a target, but `v2-exam-spec.md` has only ANSWER / CLARIFY / UNSUPPORTED and 5 suites | add suite FRAG40 (expected_action SUGGEST, candidates = the intended question) and 20 ACT cases (greeting, thanks, correction "nahi, doosra Ali", complaint) to the spec and to `validate_exam_cases.py` | Claude (spec, validator), writers (cases) |
| Manner lint does not exist | S1-S18 acceptance says `scripts/hudhud_manner_lint.py`; the file is absent | write it before any more reply strings land; it reads goldens only, no engine change | Claude (Sonnet) |
| Latency and memory not measured | gate G device targets are unmeasured; the baseline contender records `peak_ram_bytes: None` | record p50/p95 and peak RSS for each contender on the owner's laptop run (Qwen and encoder already time per sentence); phone numbers only for the winner | Claude |
| Statistical resolution | 40 cases per suite: one miss = 2.5 points; 0 direction errors in 40 only bounds the rate at 7.5% | state every figure as k/n with the rule-of-three bound (the spec already says so); grow DIRECTION to 200 code-made + human pairs before release (plan says so) | Claude |
| No CI for v2 tools | v2_exam (51 tests) and v2_bakeoff (79 tests) run in no workflow | one strings.yml step: `python3 -m unittest discover` in both folders (standard library parts only) | Claude |
| Held branch | Track E is on `v2-e-merged`, blocked by the pins | decision of 3c | owner (one word), Claude |

### 6c. Minimal order to reach gate G

1. Owner: choose 3c (input-column pins + gold-change log, recommended). Claude merges Track E the same day.
2. Claude: fix aab.yml (4b) and add the size guard (5). Independent of G but it is the release path.
3. Claude: add FRAG40 + ACT20 + VOICE to the exam spec and validator; move the pilot to archive (7) so CI is faster.
4. Owner: speak OWNER160 into the phone (voice) and type the rest; find 3-5 writers for the 220 other cases (the Roman Urdu
   instructions are in `v2-exam-spec.md` s.8). This is the long pole: start it first, in parallel with 1-3.
5. Owner: one laptop run of the bake-off pack (`run_all.bat`), which reads only his files and sends nothing.
6. Claude: read the result against the frozen thresholds; one model route integrated behind track F's three locks, or none.

## 7. Top-ten risks for the owner

| # | Risk (what could hurt a shopkeeper or the Play release) | Cheapest fix | Who |
|---|---|---|---|
| 1 | The next Play release cannot be built: aab.yml's check list drifted (4 entries) and it skips 7 guards incl. "Hudhud never writes to the book" | aab.yml calls merge_gate.sh; delete run_release_checks.sh; first aab run with the owner's yes | Claude |
| 2 | Voice questions in Devanagari are not measured by any floor; a money-side mistake there would pass every gate | VOICE part of OWNER160 spoken into the phone; a Devanagari copy of the money-direction suite read by a native reader | owner, native reader, Claude |
| 3 | Knowledge cards with unlicensed or unreviewed sources answer in the app (52 ACTIVE cards cite NEEDS_PERMISSION sources, 13 ACTIVE cite SKIP_REPLACE sources, 6 ACTIVE are marked DROP; 5 scholar, 10 tax flags) | set them DRAFT except MUST_KEEP, non-flagged; replace later | Claude (edit), scholar (5 + BC-1390), owner (permissions) |
| 4 | On-device tests are cancelled 2 of 3 runs; a commit can reach the owner's kmp-test APK with no on-device run | no cancel on the branch head, or one dispatched run per merge batch; show the last green on-device commit in the release notes | Claude |
| 5 | APK over budget unnoticed (dev APK 25.10 MB vs 24.5 MB) | size gate in aab.yml, warning in build.yml | Claude |
| 6 | Track E stays held because of whole-file hash pins; the owner gets no remind/reorder answers | input-column pins + gold-change log (3c) | owner yes, Claude |
| 7 | A future model or helper file escapes the read-only and no-write scans (name-based scope) | scan the harness closure too | Claude (Opus, guard change) |
| 8 | A money-side flip from an engine change is not caught automatically (review sweep is manual) | review-sweep diff in the merge gate for engine changes | Claude |
| 9 | Gate G waits on 220 cases from other writers; without them no model decision, and the plan stalls | start the writers now; if not available by a date the owner sets, decide "no model" and improve rules + data (v2 s.6 already allows it) | owner |
| 10 | 20 OPEN register rows (BC-1113..1132) and BC-1432 say "data for retrain", a route v2 closed; they look open forever and hide real ones | re-route each to "rule", "gate G exam" or "accepted v1 limit", with the owner's yes for the last kind | Claude (Opus), owner |

Also open and real (no change of rank): BC-1450 (out-of-scope read as a ledger figure, medium; the OOS40 suite measures it),
BC-1446/1447 (existence question gaps, low), BC-1500..1502 (track F design, before any code).

## 8. Clean-up work order (for ONE later agent, Sonnet is enough; Opus review of step 6)

Rules: own worktree and branch from the head of `kmp-desktop-16`; one commit per step; after EVERY step run
`bash scripts/merge_gate.sh` (all strings.yml checks) and `python3 scripts/check_bug_classes.py`; stop and report if either
fails. No behaviour change, no data change, no gate loosened. `git mv` only (history kept); nothing is deleted that a register
row, a test or a doc of the v2 plan names, until that row is rewritten in the same commit. Tag the start commit
`pre-cleanup-<date>` (local) for rollback.

| Step | Do | Files | Check after |
|---|---|---|---|
| 1 | Fix the release gate: aab.yml step "Strings and generated copies" runs `bash scripts/merge_gate.sh`; `git rm scripts/run_release_checks.sh`; rewrite its 1 register row | 2 files (-66 lines) | merge gate; `check_bug_classes.py`; do NOT dispatch aab.yml yourself: it publishes the `release-aab` and `release-test` tags, so its first run needs the owner's yes |
| 2 | Archive the P1 pilot: `git mv` 10 scripts + 7 tests to `scripts/archive/p1-pilot/`; drop them from `hudhud_cycle.sh` lines 49-57; rewrite 84 register paths (`sed s#scripts/hudhud_X#scripts/archive/p1-pilot/hudhud_X#`) | 17 files, about 14,560 lines out of CI | `bash scripts/hudhud_cycle.sh --self-test` (time it: before 237 s); merge gate; `check_bug_classes.py` |
| 3 | Archive finished experiments: hudhud_learners.sh + HudhudLearners.kt, hudhud_recipe.sh + HudhudRecipe.kt, HudhudSeedSide.kt + hudhud_seed_side.sh to `scripts/archive/` | 6 files, about 1,200 lines | `scripts/shared_harness/run.sh --lists-only`; merge gate |
| 4 | Move `scripts/experiments/class_bank/` to `docs/archive/w5-class-bank/` (owner's evidence: RS-52..56, D15-23); fix the paths in rights register rows and w5 docs; README says "evidence, not a training source under v2" | 20 files, 3.2 MB | `hudhud_manifest.py --check`; merge gate |
| 5 | Orphans: wire or delete `test_check_visibility.py` (build.yml), `test_join_capability_contracts.py` (self-test list), `gen_engine_map_check.py` (delete if engine-map.md says nothing runs it) | 3-4 files | merge gate |
| 6 | Docs: one top line in `hudhud-master-plan-v1.md` (paused steps, floors still apply); move the 14 superseded plan docs of section 2 to `docs/archive/` AFTER step 2 (two of them are read only by archived scripts); `training-window-plan-14dec2026.md` STAYS while `test_hudhud_review_gold.py` greps it. Decision-log rows (D88 for v2) are written by the lead with the owner's words, not by this agent | about 15 files moved, 1 edited | merge gate; `git grep -n "docs/<moved name>"` must be empty outside docs/archive |
| 7 | CI: add `python3 -m unittest discover -s scripts/experiments/v2_exam` and `.../v2_bakeoff` (standard-library tests only) to strings.yml; remove the duplicate `anr_guards.py --self-test` from instrumented.yml | 2 workflow edits | merge gate; one push, Strings green |
| 8 | BC-1445: drop the 19 exact + 35 folded duplicate bank rows ONLY together with the next real relearn of sense.bin (HudhudModelTest relearns byte for byte); otherwise leave it | - | not in this clean-up |

Size of the clean-up: about 45 files moved or removed, about 16,000 code lines out of CI, 3.2 MB of data moved, 0 behaviour change.
Expected effect: Strings job about 2 minutes shorter (measure), one release path, a docs/ folder where only live plans sit at the top.

## 9. Items that need the owner (cannot be done by Claude)

1. One word on the pins (3c): "input-column pins + gold log" (recommended) or "re-measure the noise" (about 40 minutes).
2. Speak his OWNER160 into the phone (voice part) and find 3-5 writers for the 220 other exam cases; set a last date for them.
3. A Hanafi scholar for 5 flagged cards + BC-1390; a Pakistani tax source check for 10 tax cards; native readers for Devanagari
   and Urdu-script exam cases.
4. Agree that knowledge cards without a cleared source go DRAFT before the next release.
5. His separate yes before any APK, MSI or Play upload (unchanged).

## 10. Facts to remember (for the lead to decide whether to save)

- 19 Dec 2026: aab.yml's `run_release_checks.sh` list drifted from strings.yml (4 entries) and its grep misses `python3 -I` and
  `&&` lines; found by running its own diff on d1860ba1.
- 19 Dec 2026: kmp-test APK 25,103,024 bytes; Play "latest" APK of 8 Nov 19,184,006 bytes (REST API release assets).
- 19 Dec 2026: on-device workflow, last 30 runs: 20 cancelled, 8 green; last green e45930ef (REST API).
- 19 Dec 2026: owner_set and owner_1000 are 100% Latin script; bank Roman Urdu share about 11%.
