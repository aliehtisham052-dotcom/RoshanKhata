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
- `docs/knowledge-source-replacements.tsv`: 71 cards (65 ACTIVE): REPLACE_SOURCE 35, REWRITE_FROM_SOURCE 24, DROP 10,
  ASK_PUBLISHER 2; checks needed: PK_LAW 6, SHARIAH 5, both 4.
- BLOCKS a release that ships these atoms: (a) the 10 DROP cards and the cards whose only source is HIGH risk must be set to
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
run_release_checks.sh, rewrite its 1 register row. Verify with a manual aab.yml run on a test branch before any Play upload.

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
