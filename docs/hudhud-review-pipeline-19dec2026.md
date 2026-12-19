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
each only in `hudhud_cycle.sh` (the self-test loop and a `py_compile` loop at line 55), in each other, and in docs.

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
| hudhud_recipe.sh, shared_harness/HudhudRecipe.kt | 33+~600 | 14 Dec | - | ARCHIVE (recipe 2 shipped 25 Nov) |
| hudhud_dialogue_metrics.sh, HudhudDialogueMetrics.kt | 47+~80 | 14-15 Dec | - (8 min 40 s) | KEEP, IMPROVE: one line in the merge gate for engine changes |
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
