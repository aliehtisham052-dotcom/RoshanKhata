# Training programme: what is done, what is pending, and who can do it (4 Dec 2026, agent T1)

Scope: every item of the offline-chatbot training programme (G0 report P0 items and critical path, parallel plan WS1-WS11,
K1/K2, the P1 pilot trainer, exporter and evaluator, the register's OPEN FAULT rows, the casual-name review's test gaps, stale
figures in the docs). Written at HEAD `b0c299e` (branch kmp-desktop-16, CI green) with the round-4 engine work (H1, H2)
uncommitted in the same tree. Every "DONE" names its commit (found with `git log -- <file>`); every figure was re-run on
4 Dec 2026 unless marked otherwise. Nothing here trains, generates data or opens a sealed, reserve or Test A file.

States: DONE (commit), DONE-T1 (fixed in this round, uncommitted, the lead commits), PARTIAL, NOT STARTED, BLOCKED-BY-G0,
OWNER-ONLY, SUPERSEDED. Seriousness: CRIT = hard zero / leak / seal integrity; MED; LOW.

## 1. Facts first (re-run 4 Dec 2026)

| Fact | Value | How |
|---|---|---|
| Bug-class register | 549 classes, 549 with a test (G0 report still says 426) | `python3 -I scripts/check_bug_classes.py` exit 0 |
| Register rows still titled "OPEN FAULT:" with guard NONE | 5: BC-473, 474, 475, 477, 479 (the checker prints "0 open fault(s)": it counts rows with test NONE, not the title) | `grep -n "OPEN FAULT" docs/bug-classes.tsv` |
| Engine digest (30 `Hudhud*.kt`) | `9c00d98b...` at 7eeb7da and 1ddb356 (the freeze value) but **`980b75f7...` at b0c299e**: the engine is no longer the frozen one | `scripts/hudhud_freeze_check.py --check <record of 7eeb7da>` (section 4) |
| Data manifest | `9c774cdc...` at the freeze, **`31b092dc...` at b0c299e** (review_d.tsv row 191 "whose money has not come" -> Figure:NOT_PAID, 9c3fe28, D49) | same tool |
| Decisive files changed since the freeze | Hudhud.kt, VoiceQuestion.kt, VoiceEntry.kt (and the decision log, rights register, overlap list) | same tool |
| G0 rollback tag | absent (by design until the signature, D29) | `git tag -l hudhud-g0-30nov2026`; `python3 -I scripts/hudhud_g0.py` -> "G0 NOT SIGNED" |
| Python tests of the programme | evaluator 156, predictions 102, group eval 45, front-door stress 49, seed report 15, relabel 24, ledger 31, cycle 51 (49 at HEAD), trainer 99 (91 at HEAD), g0 12 (new), freeze check 13 (new), K2 generator 30 self-tests, noise 235,632 checks, token report OK | each run with `python3 -B -I` in a clean snapshot of HEAD plus T1's files |
| Cycle self-test | OK, 350 s (clean snapshot of HEAD + T1's files) | `bash scripts/hudhud_cycle.sh --self-test` |

## 2. The G0 report's items (section 11) and critical path

| Item | State | Evidence / what is left | Who | Sev |
|---|---|---|---|---|
| Reproducible baseline | PARTIAL (was PASS) | PASS at 1ddb356; the engine has moved since (digest 980b75f7). Re-run at the round-4 commit (section 5 steps) | CLAUDE (lead) after round 4 | CRIT |
| Rollback tag | FAIL until signing, by design | D29. Now also the machine sign every trainer reads (section 3, BC-691) | OWNER signs, lead tags | - |
| All hashes | PARTIAL | Freeze values are stale (section 1). New tool `scripts/hudhud_freeze_check.py` writes and checks them; record at the round-4 commit, again at signing (D29) | CLAUDE | CRIT |
| P0-1 training time on the PC | DONE (4 Dec 2026 23:15) | owner ran run_train_time.bat on the charger, no errors. Laptop: Intel Family 6 Model 142, 4 cores / 8 threads, torch 2.15.0+cpu on 4 threads. Fine-tune e5-small fp32 (21.6M trainable, batch 16, 32 tokens): median step 0.535 s, 29.9 sentences/s; projected 5.6 min per epoch for 10,000 rows, 27.9 min per epoch for 50,000 rows (projection, not a measured epoch). Head training 0.103 s per epoch. Peak RAM 1013 MB. Timing only, invented sentences, no accuracy claim. Verdict: feasible on this CPU. | - | - |
| P0-2 freeze record | PARTIAL (was PASS) | the record describes 7eeb7da; the tree is no longer it. Re-record (section 5) | CLAUDE | CRIT |
| P0-3 coverage map | PARTIAL (was PASS) | maps the 426 classes of 2 Dec (to BC-479); 123 newer (BC-480..645, plus the round-4 ids) are unmapped | CLAUDE (lead: the map doc is not in T1's lock) | LOW |
| P0-4 label schema | DONE 3021265 / D31 | - | - | - |
| P0-5 Test A and R design | DONE (design + evaluator 156 tests) | sealing waits for writers (OWNER-ONLY) | - | - |
| P0-6 TradeVocab reuse | DONE | - | - | - |
| P0-7 70-100 real questions | OWNER-ONLY | The Owner Set (cards 1-39, private file outside the repo) may serve; the owner must say so (question Q3) | OWNER | MED |
| P0-8 e5 size/parity | DONE (PC side) 5b9ea2f; INT8 SHA-256 recorded 4 Dec 2026 23:56 | model_quantized.onnx (e5work\models\e5_onnx_int8) SHA-256 = 12EF2B9318C1B94827145149952100BD918315F79F3C43585340C127C71C0237, copied by the owner from his laptop with Get-FileHash (not read from a photo) | - | - |
| P0-9 AI terms | DONE with gaps | D45 accepted Fin's answer for all groups | - | - |
| P0-10 report | PASS (unsigned) | stale since 1ddb356, brought up to date by its section 21 (T1, 4 Dec): tally PASS 6, PARTIAL 6, OPEN 1, FAIL 1 | - | - |
| False accept / write / permission counts | PARTIAL | sentence-level test in CI; Test A counts after G1; OUTCOMES exporter now EXISTS (235c76a), the report's step 12 still says "not built" | - | LOW |
| Critical path step 10 "training code: none exists" | STALE -> DONE 9a1f1d3 | trainer + 99 tests | - | - |
| Critical path step 0 "decide where the casual-name fix lands" | SUPERSEDED | it landed (809f155) and many engine commits after it; the step is now "re-record at the round-4 commit" (section 5) | CLAUDE | CRIT |

## 3. Fixed in this round by T1 (uncommitted; files are T1's lock; the lead commits)

| # | Finding | Sev | Fix | Test | Planted bugs |
|---|---|---|---|---|---|
| T1-1 | **No G0 gate in code** (C0's review): the trainer's `rows`, `train`, `predict` and the cycle's learning and `apply` could run on real data before the signature; only a docstring said "CODE ONLY" | CRIT | New `scripts/hudhud_g0.py`: G0 is signed only when the ANNOTATED tag `hudhud-g0-30nov2026` (D29) exists and its commit is HEAD or an ancestor of HEAD; any git failure, a lightweight tag, a tag on another line, a missing tag = NOT signed (fail closed). No marker file, no flag, no environment variable. Trainer: `require_g0` first thing in rows/train/predict (exit 2, nothing read or written, no sentence echoed). Cycle: `hudhud_cycle.py g0-check` (exit 2 unsigned) and `apply` refuses before any write. Tests set a module switch on their own imported copy only (`G0_FIXTURE_RUN_OK`, never an option); the one test that needs a child process imports the program and sets it there | `test_hudhud_g0.py` (12), `test_hudhud_train_pilot.py::G0Gate` (4), `test_hudhud_cycle.py::Apply` (+2) | 16/16 killed (G1-G16, driver `/home/claude/work/t1/mut_g0.py`) |
| T1-2 | `predict` could spend the one-time Test A (D32, D39) on a run calibrated LOOSER than `docs/thresholds-per-field.md` (the manifest said LOOSER; nothing refused; the fixture trains looser, so every predict test passed on a looser run) | CRIT | `thresholds_problem`: the five settings are read from their numbers (not the note's words); any one looser than the doc, a missing, doubled or unreadable line, or NaN refuses before the input is opened; nothing spent | `Units.test_the_calibration_settings_are_read_from_the_manifest`, `Predictions.test_a_run_looser_than_the_thresholds_doc_never_spends_an_exam` (also proves a run AT the doc's settings is predicted) | 8/8 killed (T1a-T1h, `/home/claude/work/t1/mut_trainer.py`) |
| T1-3 | K2 TODO "label_source per row": the sidecar had no basis column; the trainer inferred it from bucket, and trusted any `label_source` cell (a pair partner could claim `owner`) | MED | Generator writes `label_source` (`rule` for a hudhud_pairs partner, `owner` for every frame row; same fact as the class's `label=` token); trainer refuses a cell that disagrees with the row's bucket; a drift test holds the trainer's fixture to the generator's SIDECAR | generator self-test t15 (+3 asserts), `Rows.test_the_label_basis_column_agrees_with_the_rows_bucket`, `Rows.test_the_fixture_is_the_generators_sidecar` | 5/5 killed (L1-L5, `/home/claude/work/t1/mut_label_source.py`) |
| T1-4 | The G0 freeze hashes were prose: the engine, the data manifest and three decisive files moved and nothing failed (section 1) | CRIT (seal of the baseline) | New `scripts/hudhud_freeze_check.py --record FILE [--at REV]` / `--check FILE [--at REV / --worktree]`: the 19 frozen items (12 decisive files, sense.bin, manifest, rights register, decision log, overlap list, the 30-file engine digest by the freeze doc's own shell line, the file count); reads git objects of a commit (another session's uncommitted edit cannot make it pass or fail); never overwrites a record; paths and short hashes only. VERIFIED: at 7eeb7da it reproduces every hand-written value of docs/g0-freeze-30nov2026.md | `test_hudhud_freeze_check.py` (13; the real-repo test SKIPS in a shallow clone, said as such) | 9/10 killed; F6 (sub-folder files in the digest) is equivalent: both readers list only the folder's direct files |

Register rows: `/home/claude/work/t1-rows.tsv` (BC-691..694), validated with `check_bug_classes.check()` over the register plus
these rows: OK, 553 classes.

**For the lead (files outside T1's lock):**
1. `scripts/hudhud_cycle.sh` self-test loop: add `test_hudhud_g0 test_hudhud_freeze_check` to the `for t in ...` list (line 43-44),
   else CI never runs them.
2. `scripts/hudhud_cycle.sh` real run: before `step "compiling the engine..."` add
   `step "G0: the owner's signature (no learning on the real bank before it)"` and
   `python3 -I scripts/hudhud_cycle.py g0-check || { echo "stopped before learning; the repository was not touched"; exit 2; }`.
   Without it the cycle still LEARNS before G0 (only `apply` is gated in Python). Not done here: the .sh is the lead's file.
3. Same question for the other learning entry points (all `.sh`, not in T1's lock): `hudhud_learners.sh`, `hudhud_recipe.sh`,
   `hudhud_calibrate.sh` (out-of-fold learning) and `hudhud_baseline.sh` WITHOUT `--no-seeds` (re-learns ensembles). They write
   nothing of the repository (measurement only). PROPOSED (section 7, P-3): gate learners/recipe/calibrate and the seed mode of
   the baseline with the same `g0-check` line; keep `hudhud_baseline.sh --no-seeds` and `--hashes` free (they learn nothing and
   the re-record of section 5 needs them before the signature).
4. `docs/hudhud-version-parts.tsv`: the new engine file `HudhudRanks.kt` (H2, untracked) is in no version group, so
   `test_hudhud_version_parts` FAILS in the working tree (2 failures) and will fail CI when H2's file is committed. Add it to the
   `guards` group in the same commit (it computes figures an answer shows).
5. Register rows BC-473, 474, 475 still say "OPEN FAULT:" with guard NONE although 809f155 fixed them and
   `HudhudCasualNameTest` now asserts the RIGHT reading (its lines 33-34, 153-190); rewrite the three rows as fixed classes
   with their guards (Hudhud.kt `spelledLonger` / `onlyTalk` / the call-word rule). BC-477 ("Ali Raza 500" side by the sense)
   is settled by D44.1 and the side question (9c3fe28, BC-588): rewrite as fixed. BC-479 (party_balance ungated) is decided by
   D46(1) (a cashier sees only the asked customer's balance): the part "the choice card shows every candidate's balance" still
   needs an engine check by H2 before the row is closed.
6. `scripts/check_bug_classes.py` prints "0 open fault(s)" while 5 rows are titled OPEN FAULT (it counts test NONE only). LOW:
   reword to "0 rows without a test" or count the titles too.

## 4. The parallel plan's workstreams (WS1-WS11)

| WS | State | Evidence | Left |
|---|---|---|---|
| WS0 integrator | ongoing | lead | merge BC-691..694, the .sh lines above |
| WS1 front-door kind spec + stress tool | DONE 8035768, bab9fc5 | spec, blueprint F01-F18, 49 tests | the stress set itself: human writers (BLOCKED-BY-G0 + OWNER-ONLY) |
| WS2 label basis per group | DONE d1d6ac7 | label-basis-{P,S,K,I,T}.md | relabel runs + spot-check sheets after G0 |
| WS3 K2 frames per group | DONE 8de0b36, 4c05fab | forms P/S/K/I, group codes T38 | frames filled by the owner (after G0 per D38); K1 form for M (OWNER-ONLY) |
| WS4 exam blueprints | DONE 4aaf79d, 5d12392 (F) | M2, P, S, K, I, F | writers (OWNER-ONLY) |
| WS5 guard tests | DONE 31d523d (HudhudGroupGuardsTest, HudhudPartyBalanceGateTest); window entity folded into GroupGuards' Goods(window) reading; no separate HudhudWindowEntityTest | CI green | - |
| WS6 product field + hard zeros | DONE 3021265 | evaluator counts product, write, leak; `--require-all-five` | - |
| WS7 per-field thresholds | DONE 4a0a845 (doc), 9a1f1d3 (calibration code in the trainer) | + T1-2 makes the doc's values binding at predict | dev-fold calibration on real data after G0 |
| WS8 phone budget + pack | DONE 4a0a845, 2d26224 | phone pack | one phone run (OWNER-ONLY) |
| WS9 group harness | DONE bf046c5 | 45 tests | runs at G1 |
| WS10 scope | DONE 4a0a845; D45 accepted Fin's answer for all groups | - | the formal written authorization stays absent (risk, not a task) |
| WS11 casual-talk gap | DONE 4a0a845, efc4b0e | 30 rows | real complaints (O9, OWNER-ONLY, optional) |

## 5. K1, K2, pilot trainer, exporter/evaluator

| Item | State | Evidence / note |
|---|---|---|
| K2 generator + noise + token report | DONE c4da9b5, 56706c7, 3d794af, 8de0b36, 4c05fab | 30 self-tests |
| K2 group loaders P/S/K/I | DONE 8de0b36 + 4c05fab (T38) | `hudhud_k2_generate.py` line ~437, the four forms' code tables |
| K2 section 4b measured-set check inside the generator | SUPERSEDED by TODO-1 (`gate --leak-only`, c4da9b5): one function checks bank and non-bank rows; the generator never opens measured sets (T8) | K2 design s.13 |
| K2 step-6 stop rule (> 0.5% near: stop) | SUPERSEDED by a stricter rule: `gate --leak-only` exits 1 on ANY near-duplicate (hudhud_cycle.py, the leak-only branch) and the trainer refuses a report with near > 0 (C1, 9a1f1d3) | the 0.5% figure is no longer a threshold anywhere |
| K2 `label_source` per row | DONE-T1 (T1-3) | - |
| K2 either-or amount label | DONE 56706c7 (AMOUNT or OTHER, both CLARIFY, no single amount) | generator self-test "either-or rows" |
| K2 `--names literal`, K7b script-mismatch copies | NOT STARTED, LOW | K7b needs a transliteration table of protected words (Urdu-script/Devanagari scope is OWNER-ONLY, Q8) |
| K1 form (40 frames, group M) | OWNER-ONLY | `docs/k1-frames-form-01dec2026.md` |
| Pilot trainer: thresholds refusal before G1 | DONE-T1 (T1-2) | - |
| Pilot trainer: spent marker | DONE 9a1f1d3 (`~/.hudhud-spent-exams/<sha>.spent`, exclusive) | - |
| Pilot trainer: label-basis column | DONE 9a1f1d3 (M5) + DONE-T1 (T1-3 consistency) | - |
| Pilot trainer: bank rows teach only meaning + payer | DONE 9a1f1d3 (M4) | - |
| Pilot trainer: leak report bound to rows | DONE 9a1f1d3; the cycle writes `additions sha256:` (hudhud_cycle.py:385) | the pilot doc's "BLOCKED until the integrator's change" line was stale: fixed in the doc |
| Pilot trainer: G0 gate | DONE-T1 (T1-1) | - |
| Pilot trainer: SetFit variant, C1 role tagger, C1b-C3 | NOT STARTED (brief 8.2b), LOW | not needed for the first pilot run |
| Kotlin inference of the student, Android/Windows parity vectors | NOT STARTED (P2), MED for G2 | after a candidate exists |
| One-double-click .bat for the PC run | NOT STARTED | waits for the K2 run's paths (pilot doc s.5) |
| OUTCOMES exporter | DONE 235c76a | G0 report step 12 is stale |
| Evaluator: D40 five sentence-level hard zeros counted per sentence | DONE 3021265 (`--require-all-five`); the two suite counts (private note, network) belong to suites (D40) | gate-metrics in line (429417c) |
| Determinism test reads the LIVE engine files (version-part hashes in the manifest) | LOW, found by T1: `Determinism.test_same_seed_gives_identical_files` and `Resume` fail while another session edits Hudhud.kt/VoiceQuestion.kt between the two runs (seen 4 Dec 03:2x). Correct behaviour of the manifest; a false failure for the test. Run the trainer tests on a quiet tree (or a snapshot) | - |

## 6. Casual-name review test gaps (review of 809f155, `/home/claude/work/review-casual/REPORT.md`)

| Gap | State |
|---|---|
| D44.3 pinned by one phrase ("dost kitne dene hain", "yaar 500 lene hain", "ustad 500 dene hain", "ustad kitne paise dene hain", Urdu "یار کتنے پیسے لینے ہیں") | DONE 9c3fe28 (`HudhudFrontDoorF17Test`, "D44 point 3") |
| Urdu-script D44.2 greeting ("سلام رفیق", Latin and Urdu book spellings; "سلام دوست" stays talk) | DONE 9c3fe28 (same file, lines ~249-258) |
| "bas ghafoor 900" | DONE 9c3fe28 (side asked, Abdul Ghafoor only; BC-588, BC-594) and VoiceEntryTalkWordsTest |
| Voice-entry nameWords pre-fill ("yaar ahmad ko 500 diye" -> Yar Muhammad) | DONE (BC-596, VoiceEntryTalkWordsTest) |
| Review mutants that survived: R2 (cross-script whole word), R6 (soft-name retry), R8 (greetings in the casual set), R9 (onlyTalk without smallTalk), R10 (classify ignored), R11 (order ignored) | PARTIAL. The branches are still in Hudhud.kt (lines ~4358/4382, 4447, 4514, 4538 in the working tree). The review's probe found 0 changed readings on 870 sentences for R2, R6, R8, R10, R11 (likely equivalent on that probe) and 2 for R9. Kotlin tests are outside T1's lock: the proposal (how to re-run the review's mutant script after round 4 and the candidate sentences) is `docs/proposals/casual-name-mutant-pins-04dec2026.txt`, for H1 |

## 7. Stale numbers fixed in docs by T1 (4 Dec)

- `docs/g0-gate-report-30nov2026.md`: new section 21 (register 549; head b0c299e; engine digest and manifest moved; training code
  and exporter exist; the G0 gate in code; step 0 superseded); earlier sections are dated records and stay as written.
- `docs/training-pilot-code-02dec2026.md`: test count 91 -> 99; the "BLOCKED until the integrator's change" line (done);
  strings.yml installs numpy with apt, not pip; section 10 for T1-1..T1-3.
- `docs/k2-generator-design-01dec2026.md` section 13: label_source built; 4b check and step-6 rule superseded (with the reason).
- `docs/g0-freeze-30nov2026.md`: section 8, the machine record and the re-record steps.

## 8. Re-record procedure after the round-4 engine commits (PREPARED, NOT RUN)

Decision recorded earlier (STATUS PENDING / G0 report critical path step 0): the baseline and freeze hashes and the Owner Set
re-measure are re-recorded at the commit where round 4 lands. Steps, in order (the lead runs them; nothing here needs the owner):

1. Wait until H1's and H2's commits are in and their CI (all checks, read by annotations) is green. Name that commit `R4`.
   `git status --short -- shared/src/jvmSharedMain app/src/main/assets/hudhud docs/hudhud-data-manifest.tsv` must be empty.
2. Commit the version-parts row for any new engine file (HudhudRanks.kt, item 4 of section 3), then
   `python3 -I scripts/hudhud_version_parts.py --check` exit 0.
3. Baseline in a clean copy of R4 (never the shared working tree):
   `rm -rf /tmp/r4 && mkdir /tmp/r4 && git archive R4 | tar -x -C /tmp/r4 && cd /tmp/r4 && bash scripts/hudhud_baseline.sh --no-seeds > /tmp/r4-baseline.md`
   (about 9 min). Stop if wrong side, amount, person or product is above 0 on any set; otherwise note held-out strict/lenient,
   owner_set, owner_1000, review D/O beside the 1ddb356 figures (1080/1096, 159, 813, 1047, 1074). A lower floor is a regression
   to explain before going on (HudhudOwnerSetTest floors 159 / 813 also fail CI).
4. Freeze record at R4: `python3 -I scripts/hudhud_freeze_check.py --record /tmp/g0-freeze-hashes-R4.tsv --at R4`, then copy it to
   `docs/g0-freeze-hashes.tsv` in the next docs commit, and `python3 -I scripts/hudhud_freeze_check.py --check docs/g0-freeze-hashes.tsv`
   must say `RESULT: MATCHES` (the governance files' rows will differ again after any new D-row; that is expected and they are
   re-recorded at the signing commit, D29).
5. Owner Set re-measure (outside the repository, private): `/home/claude/work/owner-set/baseline/runner/run.sh R4`; write ONLY the
   counts (e.g. "57/98, 0 hard zeros" at 2ca85d5) to STATUS and the memory evidence log, never a sentence.
6. Update the G0 report's sections 1 and 11 (baseline PASS again, hashes PARTIAL -> as measured) and the freeze doc's tables from
   the record file (values copied from the file, never typed).
7. At the signing commit (after the owner's own G0 sentence): `--record` again into a NEW file (never overwrite), the lead makes
   the annotated tag `git tag -a hudhud-g0-30nov2026 -m "G0 signed by the owner, <date>"`, then `python3 -I scripts/hudhud_g0.py`
   must say `G0 SIGNED` and `--check` must say `MATCHES` at the tag. Copy manifests and the record outside the repository (D29).
   Pushing the tag needs the owner's yes; until it is in his PC checkout, the trainer there says NOT SIGNED (correct).

## 9. PROPOSED decisions (the lead records D-numbers; next free D64)

- **P-1 (G0 sign in code):** "G0 counts as signed for a program only when the annotated tag `hudhud-g0-30nov2026` exists and its
  commit is HEAD or an ancestor of HEAD (`scripts/hudhud_g0.py`); no marker file, flag or environment variable stands in for it;
  any git failure is NOT signed." Reason: one sign, already defined by D29; a file is made by mistake, a tag only on purpose.
- **P-2 (one-time exam):** "predict never spends a sealed exam on a run calibrated looser than docs/thresholds-per-field.md;
  changing the targets is a change of that doc (and its DOC_THRESHOLDS constant), reviewed, not a command-line flag."
- **P-3 (what counts as a training run before G0):** "Before G0, no program learns from the real bank or real rows: the cycle's
  learning, the learners, recipe and calibration scripts and the baseline's seed mode are gated by `hudhud_cycle.py g0-check`;
  the baseline without seeds and the hash/inventory modes stay free (they learn nothing)."
- **P-4 (freeze record):** "`docs/g0-freeze-hashes.tsv`, written by `hudhud_freeze_check.py --record`, is the machine record of
  what G0 freezes; the freeze doc's tables are copied from it."

## 10. OWNER-ONLY (exact questions; nothing of these is done by an agent)

- Q1 G0 signature: "Claude ki list band hone ke baad: 'G0 sign: haan, shuru karo' (commit ____)?" (only after section 8 steps 1-6).
- Q2 Laptop: "run_train_time.bat chala kar e5_train_results.json bhej dein?" and "sealed situations file ka fingerprint check kar
  ke 68c4be6c ... 2929e1efa likh dein?"
- Q3 P0-7: "Owner Set ke cards (1-39, aap ke apne sawal, naam badle hue) ko P0-7 ke 70-100 asli sawal maan lein, ya P0-7 open
  rahe?"
- Q4 K1 form: "40 frames (30 Roman Urdu, 10 English) apne labels ke saath bharein: Meaning / Kis ne diya / Status / Ibham / Jori."
- Q5 Test A writers: "Test A kaun likhega: aap 100 Roman Urdu; doosra shakhs 50 Roman Urdu + 100 English; 5-10 dukandaar voice;
  ek ghair-Claude AI 150 - kis kis ka naam?"
- Q6 Native reads: "hudhud_ask_entry_side aur recycle-bin ki 6 keys Sindhi, Bengali, Arabic, Farsi, Indonesian mein kisi
  native se parhwa dein?"
- Q7 O3/O4: party_balance is decided by D46(1); still open: "Group T (salaam, shukriya, 'tum kaun ho') sirf rules par rahe
  (recommendation) ya model seekhe?"
- Q8 Script scope: "Urdu script aur Devanagari mein bole/likhe jumle training ke scope mein hon (K7b), ya sirf Roman Urdu +
  English pilot?"
- Q9 Anthropic scope for P/S/K/I: answered by D45 (Fin accepted for all groups); a formal written authorization remains absent:
  "kya Anthropic se likhit tasdeeq dobara maangni hai, ya D45 kaafi hai?"
- Q10 The four PROPOSED rules of section 9: "P-1..P-4 manzoor?" (recommendation: yes to all).

## 11. Unfinished, and why

- The casual-name mutant pins (section 6): Kotlin, outside T1's lock and H1 is in Hudhud.kt now; the proposal is written.
- P0-3 coverage map rows for BC-480..645 and the round-4 ids: `docs/coverage-map-30nov2026.md` is not in T1's lock.
- The .sh wiring and the version-parts row: the lead's files (section 3).
- Nothing was trained, generated or opened from a sealed, reserve or Test A file; no git write was made.
