# P1 pilot training code: teacher, student, 5 seeds, calibration, frozen predictions (2 Dec 2026)

Status: CODE ONLY, built and tested on invented fixtures. G0 is not signed: **no real data was trained, no data was generated,
no sealed, reserve or situations file was opened**. This closes the "critical path" gap of docs/g0-gate-report-30nov2026.md
(no teacher/student/5-seed training code in scripts/) for the code half; the run itself waits for G0, the K1 frames, the K2 run
and its leak gate. Tags: VERIFIED (checked here, source named) or ASSUMPTION.

Files: `scripts/hudhud_train_pilot.py` (the pipeline), `scripts/test_hudhud_train_pilot.py` (99 tests since 4 Dec, stdlib unittest + numpy,
invented rows in temporary folders). Nothing else in the repository was changed. Section 9 is the review of 2 Dec 2026 and what
was fixed after it (C1, C2, M1-M8, L1-L6); read it before section 5's commands, which it changed.

## 1. Facts first

| # | Fact | Tag |
|---|---|---|
| 1 | Python packages here: numpy 2.5.3; no torch, no transformers, no sentence-transformers. The owner's PC pack (e5env) has numpy 2.5.5, torch 2.15.0, transformers 4.57.6, onnxruntime 1.32.0 (docs/e5-pc-result-01dec2026.md line 4; memory notes). The trainer needs numpy only; the e5 teacher needs torch + transformers, read from a local folder. | VERIFIED (import here; doc line 4) |
| 2 | Tests: 99, all pass, about 70-95 s on this sandbox (`python3 -B -I scripts/test_hudhud_train_pilot.py`; 91 on 2 Dec, 8 added by section 10). | VERIFIED 4 Dec 2026, in a clean snapshot of HEAD (the version-part hashes in the manifest read the live engine files: run it on a quiet tree) |
| 3 | Planted bugs: 121 after the review fixes, one at a time in a copy of scripts/, each caught by at least one test (section 6); the first proof's 47 are in git history of this doc's draft and partly superseded. | VERIFIED, section 6 |
| 4 | Student size at the default 2^14 hash buckets: 16,384 x 24 classes x 4 bytes = 1,572,864 bytes of weights, under the 2 MB target (brief C3); the test holds the file under 2,000,000 bytes. | VERIFIED (test `test_student_fits_the_2mb_target_at_the_default_size`) |
| 5 | The real e5 model (`--features e5`) was NOT run here (no torch). Its pooling copies the pack's measured `train_time.py` (mean pooling, L2 norm, "query: " prefix). The rest of the e5 path (dense features cached as a resumable step, the `teacher-e5head-*` models, the folder's SHA-256 in each model, predict refusing another folder) runs in test `TeacherOnE5` with a stand-in embedder (`FakeE5`, no torch). | ASSUMPTION for the e5 numbers until the owner's first run; VERIFIED for the path |
| 6 | Time on the i5-10310U: not measured. On this sandbox the fixture run (182 rows, 2^10 buckets, 20 epochs, 5 seeds, 35 fits) takes about 5 s. A real run (about 10,000 rows, 2^14 buckets, 30 epochs) has not been timed anywhere. | VERIFIED for the fixture; the real time is unknown |

## 2. Design, and how it maps to the brief and the decisions

| Piece | What the code does | Brief / decision |
|---|---|---|
| Scope | Four heads: meaning (entry_gave, entry_got, to_get, to_give, none), payer (SHOP, PARTY, NONE), status (the schema's six), ambiguity (NONE + the nine values incl. PRODUCT, WINDOW, GOODS). Any other meaning of a K2 row is taught as `none` (the owner labelled it, it is not a money-direction meaning); `?` is not taught (the ambiguity head learns it). Amount and person are never predicted. | C1, D27 (option A), D36a, label schema s.1, brief C4 (parser and name search decide amount and person) |
| Teacher (G1a) | Multinomial logistic heads on frozen multilingual-e5-small embeddings ("query: " prefix, mean pool, L2), hard labels only. The SetFit variant (b) of brief 8.2 is NOT built. | C2, section 8.1-8.2a |
| Student (G1b, rung C1) | The same heads on signed CRC32 hashing of character 3-5-grams and word 1-2-grams of `hudhud_sets.near_key` text (names, goods, numbers masked as in the leak rule). Meaning and ambiguity: 0.5 x KD (T = 2) + 0.5 x CE; payer and status: CE on the hard label only. The teacher's soft labels for a row come from 5 out-of-fold teachers that never saw it. The per-word role tagger of C1 and C1b are NOT built. | C3 (C1), 8.3 ("high-risk roles par seedhe insaani labels"), 8.4-8.5 via the inputs |
| Labels | Rule / owner / human / annotation only. A K2 row: `owner` (copied from the owner's frame), `rule` for a pair partner (bucket `pair`), or its column named exactly `label_source` (any other column that speaks of a label, annotator or basis is refused, M5). A bank row: only when the D34 relabel rules 1-5 AGREE with its label, no other rule fires, (for an entry) no future/negation/question cue fires and (for to_get/to_give) it names no person (D36a); then `rule`, and it teaches ONLY what D34 rules: the meaning and an entry's payer; status, ambiguity and a to_get/to_give payer are not taught (-1, M4). Such a row counts in the meaning and payer metrics only, never in the decision counts (`gold_unknown_rows`). Claude / an AI / unknown / empty basis is refused, twice (reader and before learning). Claude-written sentences enter as INPUT text only (tagged `claude-input`, never a label). New fact, 2 Dec 2026: Anthropic Support's AI agent (Fin, not a person) answered that Claude-written INPUT sentences for a non-generative classifier over the 67 fixed meanings are a permitted use, and that fine-tuning a generative assistant on them is not (docs/evidence-anthropic-fin-chat-02dec2026.md). Under D25(d) an AI agent's yes is a reading, not an authorization: groups other than M still need the owner's accept line (docs/cr-all-2.md s.4-5). This pilot (group M, a non-generative classifier) is inside both. Labels are still never from Claude: the code is unchanged by the answer. | D25 a, D25 d, D34, D36b |
| Custody | Protected path words (scripts/hudhud_paths.py: sealed, reserve, situations, test-a and look-alikes), measured-set names (heldout, owner_set, owner_1000, review_d, review_o), a symbolic link anywhere in the path of any file or folder given or anywhere inside a folder given (M2), a second hard link, a non-regular file, a cell naming a protected or measured set in ANY column but the two sentence columns (M6): the run is refused (exit 2) before anything is learnt. Measured-set sentences (exact `hudhud_sets.key`; each set read in its own columns, `MEASURED_COLUMNS`: heldout's third, the owner sets' second, the reviews' sentence and the sentence before it; a row of another shape is refused) and training rows that share a near_key with a DEV row are dropped and counted. A leak report from `hudhud_cycle.py gate --leak-only --additions ROWS --sealed .. --reserve ..` is required, read strictly and bound to the run's rows (C1, C2: section 9), or `--dev-only-no-leak-report`, written in the manifest as NOT VALID FOR A GATE, which predict refuses. | D12, D26, D32, D36e, D37 (content checks stay in the cycle) |
| No text out | Counts, ids and hashes only in stdout, run.log, metrics, calibration, manifest and refusals; a traceback is never shown (type only); model files hold weights and a JSON header without any text; the manifest names files, never folders. Tests plant "zqxcanary" in every sentence and scan every file and stream. | brief A6, evaluator rule |
| No network | `switch_off_network()` at start (socket connect, create_connection, getaddrinfo raise; HF offline flags); e5 read with `local_files_only`. CPU only (`CUDA_VISIBLE_DEVICES` empty, the model put on the CPU). | brief C14 |
| 5 seeds | Exactly 5 different seeds (default 313-317), each a full teacher + student; deterministic given the seed (numpy PCG64 from SeedSequence(seed, sha256 tag), float64 maths, no Python hash(), no clock). Mean and worst per metric in summary.md; metrics-<role>-seed<s>.tsv read by `scripts/hudhud_seed_report.py` (needs `--allow-missing-hard-zero`: amount, person, write and leak are not this model's). | C11, versioning plan s.2 |
| DEV split | K2 `validation` rows (the generator's frame-family split) and the bank's paraphrase groups (near_key) hashed to fold 0 of 5. FAMILIES (M7): a frame family and every row sharing a near_key with it, across files, closed transitively; a family with a DEV row keeps no training row (counted), and the out-of-fold teachers split by family. Never trained (a test holds the counts); no early stopping (DEV is never used to stop). ASSUMPTION: the transitive closure can drop more training rows than the old exact-near_key rule; the count is in run.log. | 8.6, 8.7 |
| Calibration | docs/thresholds-per-field.md sections 2-7 on DEV rows only: per field and class, the lowest t from 0.30 to 0.999 with >= min-n rows, share right >= target at t and at every higher cut, no hard-zero row at or above t, Wilson 95% upper error <= limit; per seed, final = highest, NOT REACHED (1.01) when a seed does not reach it or the seeds spread more than 0.2. Targets/limits: risk A (money meanings, payer, status, ambiguity NONE) 0.98 / 1%, `none` 0.95 / 5% (the doc's proposal; flags change them). Output: calibration-<role>.md (reliability tables pooled and per language, t_accept, t_clarify (reported only), per-seed t, coverage, false accept / false clarify as count/denominator, false-accept ids, "sure wrong" ids, "sealed files read: none") and thresholds-<role>.tsv (the FieldThresholds proposal with today's default beside it). Thresholds and coverage come from the SAME DEV rows: optimistic, said in the file. | C11, 8.6, thresholds doc s.7 items 1-5, 7 |
| Versions | Model file `models/<role>-<kind>-f1-r<recipe8>-d<data8>-s<seed>.hpl` (format 1: "HPLT", header JSON, float32 weights). Recipe = SHA-256 of the configuration including the trainer's own SHA-256; dataset = SHA-256 of (id, split, labels, basis, language, text SHA-256) of every row used. Manifest: SHA-256 of every input, leak report (with the rows SHA-256 it is bound to), the rows file, every model and output; `gate validity` (VALID / NOT VALID FOR A GATE); the calibration settings and whether they are looser than the thresholds doc (L3); the guards and parser ids of docs/hudhud-version-parts.tsv; commit; Python and numpy versions; counts; "sealed files read 0". Each model's header also holds the SHA-256 of the features it learnt from (`train_features_sha256`). train's last line is the manifest's own SHA-256: the pin predict needs (M3). A threshold change is a new thresholds file whose hash the manifest holds. | D28, versioning plan s.2 |
| Resume | Every step (5 OOF teachers, teacher, student per seed; the e5 features) writes its files atomically and a record with their SHA-256 under steps/; a rerun reuses a step only when recipe, dataset and every file hash match. A folder holding another run is refused (no mixing). A temporary file a kill left inside an atomic write is removed on the rerun. A killed and resumed run gives byte-identical files (test). | 8.9 |
| Frozen predictions | `predict` first checks the run, all of it, BEFORE the input is opened: the manifest's SHA-256 against `--expect-manifest-sha256` (the pin train prints, M3), the manifest's `gate validity` line (VALID, bound to the rows file, every leak report bound to it, M1), every model and the thresholds file against the manifest (no link, no name that leaves the run folder, M2), the names list against the run's (L2), the e5 folder against the SHA-256 kept in each e5 model. Only then it reads the input as the evaluator does (outside every git repository, one hard link, no link anywhere in its path, `--expect-sha256`), refuses an input that is one of the run's training inputs or its rows file, and SPENDS it: `~/.hudhud-spent-exams/<input sha256>.spent` is created exclusively before any prediction is made; an input already spent is refused for any run and role (D39). One call predicts both roles (`--role both`, the default). It writes PREDICTIONS-<version>.tsv per seed and role through `hudhud_predictions.py`'s own convert / render / verify-with-the-evaluator / write-new (never overwritten, mode 0600), plus OUTCOMES-<version>.tsv with `--outcomes`. It writes no feature cache and nothing into the run. | D32, D39, D43, gate-metrics s.5 and s.7 |

Found and fixed while finishing (2 Dec 2026, the resumed session): (1) the first draft took the LAST column of every
measured file as its sentence; owner_set / owner_1000 keep the owner's readings there and review_d / review_o the reading now,
so an overlap with those four sets was never dropped (the test fixtures had one column, which hid it); now `MEASURED_COLUMNS`
copies hudhud_sets.records' shapes (test `test_measured_sets_are_read_in_their_own_columns`, mutant M26). (2) predict said
the e5 folder's hash was checked and did not check it; the hash is now in each e5 model and compared (mutant M29). (3) The
Claude-label refusal was not proved apart from the unknown-basis one (mutant M06 would have lived); the test now asks for its
own words, and the last guard before learning is a function of its own with its own test (M25). (4) A kill inside an atomic
write left a `.tmp-<pid>` file in the resumed run's folder (M28). (5) predict wrote each seed's file as soon as it was made:
a name already taken at a later seed (or a failed check) left a partial set of seeds behind, and the old "never overwritten" test
passed only because the OUTCOMES write refused AFTER the PREDICTIONS file had been replaced (planted bug M44 survived). Now
`refuse_existing` checks every name first and all files are made and verified before the first is written (tests
`test_a_taken_name_refuses_before_any_seed_is_written`, the overwrite test now compares the folder byte for byte). (6) Five
guards had no test that failed without them (mutants M10, M21, M24, M32, M33 survived the first proof); each has its test now,
and seven more guards got a planted bug and a test (label conflicts M39, pilot languages M40, the seeds' spread and the highest
seed M41-M42, a bank row read two ways M46, the reserve half of the leak report M47).

## 3. Data contract

- `--k2` = `k2-sidecar.tsv` of `scripts/hudhud_k2_generate.py` (columns by name; required: id, language, meaning, payer,
  transaction_status, ambiguity, text_raw, split, bucket, source_kind; frame_family groups rows). Only ur-Latn and en rows.
- `--bank` = `label<TAB>sentence` (language looked up in shared/hudhud and more/, as the relabel check does) or
  `language<TAB>label<TAB>sentence`.
- `--names FILE` (optional, one invented name a line): replaced by {NAME} in training and at predict time, as the test books'
  names already are by near_key. Checked (M8): at least one name; each line name-shaped (Latin letters, a capital first, up to
  four words joined by a space, ' or -); no phone-like or email-like line; no duplicate. predict needs the same file (L2).
- The rows file (`rows --out-rows`): language, meaning ('?' = not taught), sentence, source (claude-input or pair), class
  (label=<basis>;row=<id>), one line per sentence key, in the order training uses. It holds sentences: outside every git
  repository or under build/, mode 0600, never overwritten. It is what the leak gate reads; the run's manifest names its SHA-256. ASSUMPTION: the exam book's invented names list is the one the exporter uses; the Kotlin side
  must mask the same way at P2 (parity is not built here).

## 4. Decision rule at predict time (ASSUMPTION, the owner may change it)

Ambiguity not NONE, or P(NONE) under its threshold: CLARIFY. Meaning under its class threshold: CLARIFY. An entry
(entry_gave / entry_got) needs status DONE at its threshold and the payer head agreeing (gave = SHOP, got = PARTY) at its
threshold, else CLARIFY (an internal disagreement asks, brief C4). to_get / to_give need status QUESTION. `none` is ACCEPT with
meaning none and no side. A NOT REACHED threshold never accepts. The side is asserted on every accepted money reading
(`--side-vocab schema`: entry_got IN, entry_gave OUT, to_get TO_GET, to_give TO_GIVE); the flag is required because the gold
side vocabulary is still OPEN (docs/exporter-design-01dec2026.md section 6). Amount and person are always `-`, so the
evaluator counts them "missing", never wrong; the five sentence-level counts at G1 still need the engine's own export for
amount, person, write and leak (gate-metrics s.5: `--require-all-five`).

## 5. The owner's command on the laptop (later, after G0; not now)

In the PC pack's Python (no new download; the model folder is the one step A made). From the repository checkout, three
steps (section 9: the leak report is bound to the exact rows, so the rows file comes first):

    %USERPROFILE%\e5work\e5env\Scripts\python.exe -I scripts\hudhud_train_pilot.py rows ^
        --out-rows build\hudhud-pilot\p1-rows.tsv ^
        --k2 build\hudhud-k2\k2-sidecar.tsv --bank shared\src\jvmSharedTest\resources\hudhud\bank.tsv
    %USERPROFILE%\e5work\e5env\Scripts\python.exe -I scripts\hudhud_cycle.py gate --leak-only ^
        --additions build\hudhud-pilot\p1-rows.tsv --sealed <sealed folder> --reserve <reserve folder> --out build\hudhud-pilot\leak
    %USERPROFILE%\e5work\e5env\Scripts\python.exe -I scripts\hudhud_train_pilot.py train ^
        --out build\hudhud-pilot\p1-try1 ^
        --k2 build\hudhud-k2\k2-sidecar.tsv --bank shared\src\jvmSharedTest\resources\hudhud\bank.tsv ^
        --leak-report build\hudhud-pilot\leak\gate-leak-only.txt ^
        --features e5 --e5-dir %USERPROFILE%\e5work\models\e5_hf

The last line train prints is `manifest sha256: <64 hex>`: it goes into the decision log (the pin). Then, once, at G1, on the
sealed file (outside the repository, its hash from the decision log):

    %USERPROFILE%\e5work\e5env\Scripts\python.exe -I scripts\hudhud_train_pilot.py predict --run build\hudhud-pilot\p1-try1 ^
        --expect-manifest-sha256 <the pin> --input <sealed folder>\testa.tsv --expect-sha256 <hash> ^
        --out-dir <a folder outside the repository> --side-vocab schema --outcomes

(both roles in one call; the exam is spent by it and never predicted again) and `scripts\hudhud_testa_eval.py` per PREDICTIONS
file (with `--require-all-five` at G1a/G1b). The integrator's change of section 8 is in `hudhud_cycle.py` (line 385 writes
`additions sha256: <hex>`). Since 4 Dec every command here also refuses until G0 is signed (section 10). A
one-double-click .bat is NOT built yet: the paths above depend on the K2 run that has not happened.

## 6. Planted bugs (mutation proof, 2 Dec 2026, after the review fixes)

Each planted bug is one edit of a COPY of `scripts/hudhud_train_pilot.py` in a copy of scripts/ in a temporary folder; the repository's own test file runs against it (`HUDHUD_TRAIN_PILOT_UNDER_TEST`), fail-fast, its classes cheapest first (all nine classes: the whole suite). The unmodified code passes all of it. Driver: /home/claude/work/review-train/mutants_fix.py; log: mutants-fix-final.log (both outside the repository). **121 planted, 121 KILLED, 0 survived**, on the final code. The first full run (mutants-fix-run2.log) left four alive, each a test gap closed before this run: C2g (a repeated verdict line was never sent), M7e (no family had two near_keys, so the root never depended on order), L6c and L6d (the damaged model headers were refused by an earlier check, never by the one planted). The first proof's 47 (before the review) and the reviewer's 18 (17 lived) are superseded: the reviewer's that still apply are X03-X18 below.

Ids: C/M/L = the review's findings; X = the reviewer's own planted bugs; K = the first proof's custody and learning checks, rewritten for this code; F1 = the features hash.

| # | Planted bug | Killed by (the first failing test, fail-fast) |
|---|---|---|
| C1a | REPORT line accepted | Custody.test_a_report_line_is_never_clean |
| C1b | REPORT only at a line's start | Custody.test_a_report_line_is_never_clean |
| C2a | binding not compared | Custody.test_a_leak_report_is_bound_to_this_runs_rows |
| C2b | count not compared | Custody.test_a_leak_report_is_bound_to_this_runs_rows |
| C2c | report without its rows line | Custody.test_a_leak_report_is_read_strictly |
| C2d | clean anywhere, not last | Custody.test_a_leak_report_is_read_strictly |
| C2e | near-duplicates count ignored | Custody.test_a_leak_report_is_read_strictly |
| C2f | head line not first | Custody.test_a_leak_report_is_read_strictly |
| C2g | extra lines allowed | Custody.test_a_leak_report_is_read_strictly |
| C2h | two protected lines allowed | Custody.test_a_leak_report_is_read_strictly |
| C2i | rows file not one line per key | Custody.test_the_rows_file_is_what_train_uses |
| C2j | rows file overwritten | Custody.test_the_rows_file_is_what_train_uses |
| C2k | rows file inside the repository | Custody.test_the_rows_file_is_what_train_uses |
| C2l | rows file readable by all | Custody.test_the_rows_file_is_what_train_uses |
| M1a | predict ignores validity | Custody.test_dev_only_run_is_marked_not_valid_and_predict_refuses_it |
| M1b | leak binding not checked | Units.test_gate_validity_reads_every_part_of_the_manifest |
| M1c | VALID prefix not required | Custody.test_dev_only_run_is_marked_not_valid_and_predict_refuses_it |
| M1d | validity not bound to the rows line | Units.test_gate_validity_reads_every_part_of_the_manifest |
| M1e | dev-only run written VALID | Custody.test_dev_only_run_is_marked_not_valid_and_predict_refuses_it |
| M1f | a spent exam re-spent | Predictions.test_an_exam_is_spent_once |
| M1g | the exam never spent | Predictions.test_an_exam_is_spent_once |
| M1h | one role per call by default | Predictions.test_round_trip_through_the_converter_and_the_evaluator |
| M2a | link in a path allowed | Custody.test_every_input_path_refuses_a_link |
| M2b | link inside a folder allowed | Custody.test_every_input_path_refuses_a_link |
| M2c | measured folder not plain | Custody.test_every_input_path_refuses_a_link |
| M2d | bank-sources folder not plain | Custody.test_every_input_path_refuses_a_link |
| M2e | e5 folder not plain | Custody.test_every_input_path_refuses_a_link |
| M2f | predict --run link allowed | Predictions.test_links_refused_at_predict |
| M2g | predict input link allowed | Predictions.test_links_refused_at_predict |
| M2h | predict out-dir link allowed | Predictions.test_links_refused_at_predict |
| M2i | manifest name shape not checked | Predictions.test_a_manifest_name_never_leaves_the_run |
| M2j | manifest '..' not checked | Predictions.test_a_manifest_name_never_leaves_the_run |
| M2k | run files read through links | Predictions.test_links_refused_at_predict |
| M3a | manifest pin ignored | Predictions.test_the_manifest_is_pinned |
| M3b | pin shape not checked | Predictions.test_the_manifest_is_pinned |
| M4a | bank status taught | Rows.test_a_bank_row_teaches_only_what_d34_rules |
| M4b | bank ambiguity taught NONE | Rows.test_a_bank_row_teaches_only_what_d34_rules |
| M4c | bank to_* payer taught NONE | Rows.test_a_bank_row_teaches_only_what_d34_rules |
| M4d | named to_* bank row kept | Rows.test_a_bank_row_teaches_only_what_d34_rules |
| M4e | untaught ambiguity read as CLARIFY gold | Units.test_gold_and_field_hard_zeros |
| M4f | untaught entry status read as ACCEPT gold | Units.test_gold_and_field_hard_zeros |
| M4g | untaught ambiguity measured | Units.test_gold_and_field_hard_zeros |
| M4h | unknown gold counted as a decision | Units.test_seed_metrics_count_every_kind |
| M4i | untaught ambiguity warrants asking back | Units.test_t_clarify_counts_only_taught_ambiguity |
| M5a | label-basis-like columns ignored | Rows.test_the_label_basis_column_is_read_by_its_exact_name_only |
| M5b | basis-like names narrowed | Rows.test_the_label_basis_column_is_read_by_its_exact_name_only |
| M6a | only the required columns scanned | Rows.test_every_column_but_the_sentence_is_a_provenance_cell |
| M6b | the sentence scanned as a tag | Rows.test_every_column_but_the_sentence_is_a_provenance_cell |
| M6c | an unknown column's name echoed | Rows.test_every_column_but_the_sentence_is_a_provenance_cell |
| M6d | 'measured' not a tag word (X01) | Units.test_tag_hit_names_every_protected_and_measured_word |
| M7a | near_key not joined into the family | Rows.test_a_training_row_next_to_a_dev_row_is_dropped |
| M7b | a DEV family's training rows kept | Rows.test_a_training_row_next_to_a_dev_row_is_dropped |
| M7c | folds by row id (X10) | Rows.test_families_join_frame_groups_and_near_keys_across_files |
| M7d | train's folds by row id | Outputs.test_out_of_fold_teachers_follow_the_families |
| M7e | family name depends on row order | Rows.test_families_join_frame_groups_and_near_keys_across_files |
| M7f | dataset id blind to the family | Rows.test_the_dataset_id_sees_every_part_of_a_row |
| M8a | phone-like name kept | Names.test_a_names_list_is_validated |
| M8b | email-like name kept | Names.test_a_names_list_is_validated |
| M8c | name shape not checked | Names.test_a_names_list_is_validated |
| M8d | duplicate name kept | Names.test_a_names_list_is_validated |
| M8e | empty list allowed | Names.test_a_names_list_is_validated |
| L1 | empty ambiguity taught as NONE | Rows.test_an_empty_ambiguity_cell_is_refused_not_taught_as_none |
| L2a | another names list at predict | Predictions.test_the_names_list_is_the_runs_own |
| L2b | no names list at predict | Predictions.test_the_names_list_is_the_runs_own |
| L3a | a target under 0.5 allowed | Custody.test_loose_or_vacuous_thresholds |
| L3b | a limit of 0.5 or more allowed | Custody.test_loose_or_vacuous_thresholds |
| L3c | looser thresholds not said | Outputs.test_the_manifest_says_valid_and_names_the_bound_rows |
| L4 | measured sets split at U+2028 | Rows.test_a_measured_line_is_split_on_newline_only |
| L5a | a missing threshold class allowed | Units.test_the_thresholds_file_is_checked |
| L5b | a duplicated threshold allowed | Units.test_the_thresholds_file_is_checked |
| L5c | a threshold under 0.30 allowed | Units.test_the_thresholds_file_is_checked |
| L6a | model size not checked | Units.test_model_file_round_trip_and_format_checks |
| L6b | a broken model header is an internal error | Units.test_model_file_round_trip_and_format_checks |
| L6c | model size not a whole number | Units.test_model_file_round_trip_and_format_checks |
| L6d | model header past its end | Units.test_model_file_round_trip_and_format_checks |
| X15 | training ignores the names list | Outputs.test_the_student_learnt_from_name_masked_features |
| F1 | header hashes the DEV features | Outputs.test_the_student_learnt_from_name_masked_features |
| X03 | to_get/to_give accepted whatever the status | Units.test_decide_every_cut_decides |
| X04 | ambiguity NONE threshold ignored | Units.test_decide_every_cut_decides |
| X05 | payer threshold ignored | Units.test_decide_every_cut_decides |
| X06 | status DONE threshold ignored | Units.test_decide_every_cut_decides |
| X07 | Wilson limit ignored | Units.test_threshold_needs_the_wilson_bound_under_the_limit |
| X08 | Wilson bound with z=1 | Units.test_threshold_needs_the_wilson_bound_under_the_limit |
| X09 | dataset id blind to labels | Rows.test_the_dataset_id_sees_every_part_of_a_row |
| X11 | last label-basis guard not called | Rows.test_the_last_guard_runs_inside_train |
| X12 | predict out-dir inside the repository | Predictions.test_input_and_output_inside_the_repository_refused |
| X13 | gold CLARIFY ignores an untaught meaning | Units.test_gold_and_field_hard_zeros |
| X14 | money false accept never counted | Units.test_seed_metrics_count_every_kind |
| X16 | payer hard zero never flagged | Units.test_gold_and_field_hard_zeros |
| X17 | status hard zero never flagged | Units.test_gold_and_field_hard_zeros |
| X18 | meaning hard zero never flagged | Units.test_gold_and_field_hard_zeros |
| K01 | protected-path rule removed | Custody.test_out_folder_with_a_protected_name_refused |
| K02 | hard-link check removed | Custody.test_second_hard_link_refused |
| K03 | unknown label basis accepted | Custody.test_claude_or_unknown_label_basis_refused |
| K04 | Claude label basis accepted at the reader | Custody.test_claude_or_unknown_label_basis_refused |
| K05 | bank DISAGREE/ABSTAIN kept | Rows.test_a_bank_row_teaches_only_what_d34_rules |
| K06 | bank status cue ignored | Rows.test_bank_rows_enter_only_when_the_d34_rules_agree |
| K07 | model hash not checked | Predictions.test_tampered_model_refused |
| K08 | resume reuses unchecked files | Resume.test_resume_after_a_kill_gives_the_same_files |
| K09 | DEV rows trained | Outputs.test_dev_rows_are_never_trained |
| K10 | network switch-off removed | Units.test_no_network_after_switch_off |
| K11 | threshold ignores a hard zero | Units.test_threshold_never_trades_a_hard_zero_for_coverage |
| K12 | measured overlap kept | Rows.test_measured_overlap_and_dev_neighbours_dropped |
| K13 | a training input predicted | Predictions.test_a_training_input_is_never_predicted_as_an_exam |
| K14 | measured-set path name allowed | Custody.test_measured_set_name_refused |
| K15 | last guard accepts Claude | Rows.test_last_label_basis_guard_before_learning |
| K16 | measured sets by their last column | Rows.test_measured_sets_are_read_in_their_own_columns |
| K17 | an internal error's message shown | Units.test_an_unexpected_error_shows_its_type_only |
| K18 | predict ignores the e5 folder's hash | TeacherOnE5.test_e5_teacher_trains_and_predict_checks_the_model_folder |
| K19 | OOF teacher sees the rows it labels | Rows.test_out_of_fold_teachers_never_see_the_rows_they_label |
| K20 | an output link followed | Units.test_an_output_name_that_is_a_link_is_never_followed |
| K21 | entry accepted with the other payer | Units.test_decide_every_cut_decides |
| K22 | --expect-sha256 ignored | Predictions.test_expected_hash_checked |
| K23 | one sentence with two labels kept | Rows.test_one_sentence_with_two_labels_is_dropped_whole |
| K24 | unstable seed spread accepted | Units.test_calibration_takes_the_highest_seed_and_refuses_an_unstable_spread |
| K25 | lowest seed's threshold taken | Units.test_calibration_takes_the_highest_seed_and_refuses_an_unstable_spread |
| K26 | student never learns from the teacher | Units.test_payer_and_status_learn_from_hard_labels_only |
| K27 | predictions overwrite a taken name | Predictions.test_a_taken_name_refuses_before_any_seed_is_written |
| K28 | bank row read two ways kept | Rows.test_bank_rows_enter_only_when_the_d34_rules_agree |
| K29 | a killed write's temporary file kept | Resume.test_resume_after_a_kill_gives_the_same_files |
| K30 | another run's folder reused | Custody.test_out_folder_of_another_run_refused |

## 7. What it does NOT do yet

- No real training, no data generation, no e5 run (fact 5). SetFit (8.2b), the C1 per-word role tagger, C1b, C2, C3 are not built.
- No Kotlin inference of the student and no Android/Windows parity golden vectors (brief C15; P2).
- The content leak rules stay in `hudhud_cycle.py`; the trainer only reads its report, strictly, bound to the rows file
  (section 9). The binding is a hash in a text file, not a signature: it stops a report made for other rows or a forgery that
  does not compute the hash, not someone who writes a matching report by hand on purpose.
- No owner's human-labelled dev slice input yet (the 70-100 questions): only K2 and bank rows.
- The decision rule (section 4) and the targets/limits (section 2) are proposals; the gold side vocabulary is OPEN.
- `t_clarify` is reported, not used: predict asks back below `t_accept`.
- CI: the test needs numpy (section 8). Without numpy the test exits 1 and says so.
- The second "never overwritten" guard, `hudhud_predictions.write_new`, is that script's own and is tested there; here the
  taken-name check comes first, so a planted bug in the write call alone cannot be seen by these tests.

## 8. For the integrator (not done here)

**Done 2 Dec 2026 (C2):** `scripts/hudhud_cycle.py` now writes the rows file's SHA-256 in
its leak-only report, as the line after the head line, e.g. in `gate()`'s `if leak_only:` branch:

        lines = [f"leak-only: {len(rows)} sentences from {additions}; near-duplicates of measured, sealed or reserve sentences: {near}",
                 f"additions sha256: {sha(additions)}", protected_line(sealed, reserve)]

(`sha` is that script's own file hash). `{len(rows)}` must stay the count of the file's sentence lines (the trainer compares it
with the rows file's line count). Without that line the trainer refuses every report: safe, and the only state today.

`scripts/hudhud_cycle.sh --self-test`: line 39 becomes

           test_hudhud_predictions test_hudhud_frontdoor_stress test_hudhud_group_eval test_hudhud_train_pilot; do

and the "Hudhud training cycle self-test" step of .github/workflows/strings.yml becomes (DONE; it installs numpy with
`sudo apt-get install -y -q python3-numpy`, not pip)
`run: pip install --quiet numpy && bash scripts/hudhud_cycle.sh --self-test` (numpy is not preinstalled for certain on the
runner; without it the test exits 1 and says so). The test adds about 80 s to the self-test.
Register rows (25, BC-550..BC-574: the first proof's 7 numbered BC-550..510, the review's 18 BC-557..528), checked with
check_bug_classes' own `check()` over docs/bug-classes.tsv plus these rows (475 classes, all with their tests):
/home/claude/work/train-bugclass-rows.tsv (outside the repository; append to docs/bug-classes.tsv at commit).

## 9. The review of 2 Dec 2026 and its fixes

An independent review ended "commit after fixes": 2 critical, 8 medium, 6 low findings, and 17 of its 18 planted bugs lived
(the fixtures used target 0.5 / limit 1.0, so most checks decided nothing). Every finding was fixed in this order, each with
its test; the reviewer's probes (P1-P10 and three more, kept outside the repository) are refused now. Tags: VERIFIED by the test
named, or ASSUMPTION.

| # | Finding | Fix | Test |
|---|---|---|---|
| C1 | A leak report with REPORT lines (a word/edit hit on a sealed or reserve row: a person decides, D37) read as clean | The report is read strictly: its head line with 0 near-duplicates, one `additions sha256:`, one `protected sets: sealed checked; reserve checked`, `leak check clean` LAST, and nothing else; a REPORT word anywhere refuses (`check_leak_report`) | Custody.test_a_report_line_is_never_clean, test_a_leak_report_is_read_strictly |
| C2 | The leak report was not tied to the rows it described (a one-line forgery passed) | `rows` writes the exact row set train uses (one pipeline, `collect_rows`; one line per key, `render_rows`); the report must carry that file's SHA-256 and count, and train re-renders and compares; the manifest names the rows SHA-256 and says VALID only then. Needs the one-line change of section 8 in hudhud_cycle.py | Custody.test_a_leak_report_is_bound_to_this_runs_rows, test_the_rows_file_is_what_train_uses; Outputs.test_the_manifest_says_valid_and_names_the_bound_rows |
| M1 | predict could spend the sealed exam on an invalid run | Validity (`gate_valid`), the pin, every file and the names are checked before the input is opened; the input is then spent (`spend`: an exclusive marker per SHA-256; re-spending is refused for any run or role); one call does both roles | Custody.test_dev_only_run_is_marked_not_valid_and_predict_refuses_it; Predictions.test_an_exam_is_spent_once; Units.test_gate_validity_reads_every_part_of_the_manifest |
| M2 | Symbolic links followed (measured, bank-sources, e5 folders, predict's run, model files, input, out-dir) and manifest names could leave the run | `link_problem` on every path given, `plain_folder` (no link inside), run files read with the custody reader, manifest names shape-checked | Custody.test_every_input_path_refuses_a_link; Predictions.test_links_refused_at_predict, test_a_manifest_name_never_leaves_the_run |
| M3 | The manifest was not pinned (model and manifest edited together passed) | `--expect-manifest-sha256` required; train prints it | Predictions.test_the_manifest_is_pinned |
| M4 | Bank rows taught status, ambiguity and a to_* payer that D34 does not rule | Not taught (-1); a to_* row naming a person is dropped (D36a); DEV metrics leave an unknown decision gold out (`gold_unknown_rows`) | Rows.test_a_bank_row_teaches_only_what_d34_rules; Units.test_an_untaught_label_teaches_nothing, test_gold_and_field_hard_zeros, test_seed_metrics_count_every_kind, test_t_clarify_counts_only_taught_ambiguity |
| M5 | The label-basis column was found by exact name only (others ignored) | Read by its exact name `label_source`; any other column speaking of a label, annotator, basis, rater, tagger or judge is refused; a duplicated name is refused (the shared table reader) | Rows.test_the_label_basis_column_is_read_by_its_exact_name_only |
| M6 | The provenance scan read 16 columns | Every column but the sentence columns (`SENTENCE_COLUMNS`: a sentence may say "reserve"); an unknown column's name is not echoed | Rows.test_every_column_but_the_sentence_is_a_provenance_cell |
| M7 | Train/DEV family leakage; out-of-fold groups per file | `families`: frame family and near_key joined across files, transitively; a DEV family keeps no training row; `oof_folds` by family | Rows.test_families_join_frame_groups_and_near_keys_across_files; Outputs.test_out_of_fold_teachers_follow_the_families |
| M8 | The names list was unchecked | `read_names`: non-empty, name-shaped, no phone-like or email-like line, no duplicate; nothing echoed | Names.test_a_names_list_is_validated |
| L1 | An empty K2 ambiguity cell was taught as NONE | Refused (the generator writes NONE or a reason) | Rows.test_an_empty_ambiguity_cell_is_refused_not_taught_as_none |
| L2 | predict ran without the run's names list or with another (probe P6) | The names file's SHA-256 must be the run's | Predictions.test_the_names_list_is_the_runs_own |
| L3 | Calibration flags without range (a limit of 1 says yes to all) | Targets 0.5-1.0, limits above 0 and below 0.5; the manifest says when a run is looser than the thresholds doc | Custody.test_loose_or_vacuous_thresholds; Outputs.test_the_manifest_says_valid_and_names_the_bound_rows |
| L4 | Measured sets split with splitlines() (U+2028 cut a sentence) | Split on "\n" only, read through the custody reader | Rows.test_a_measured_line_is_split_on_newline_only |
| L5 | The thresholds file was not validated | Every class once, each from 0.30 to 1.01 | Units.test_the_thresholds_file_is_checked |
| L6 | A damaged model file was an internal error | Header and size checked before use; each damage a refusal | Units.test_model_file_round_trip_and_format_checks |

ASSUMPTION on L1-L6: the review's own text for its six low findings was not on disk (only its probes were); the six above are
the low items read from those probes and from this code. Also found and fixed on the way: a run whose student learnt without
the names list could not be told apart (each model's header now holds `train_features_sha256`; Outputs.test_the_student_learnt_from_name_masked_features).

**Interpretation to confirm (M5), RESOLVED 4 Dec (section 10, T1-3):** the K2 generator's sidecar had no `label_source` column (scripts/hudhud_k2_generate.py
SIDECAR, VERIFIED); the basis of its rows comes from its own `bucket` / `source_kind` as before. Making the column mandatory would
refuse every sidecar the generator writes today; that is a generator change, not done here.

**Tight fixtures:** the end-to-end fixture trains with target 0.9 / limit 0.4 / min-n 4 (`TIGHT` in the test), and every unit
test of a cut sits one row or 0.01 on both sides of it; the manifest of that fixture says LOOSER than the thresholds doc, by
design (the real defaults 0.98 / 1% need about 380 right DEV rows of a class before the Wilson bound allows a threshold).

## 10. Changes of 4 Dec 2026 (agent T1; uncommitted, the lead commits; register rows BC-691..693)

| # | Change | Test | Planted bugs |
|---|---|---|---|
| T1-1 | **G0 gate in code.** `rows`, `train` and `predict` call `require_g0` first: they refuse (exit 2, nothing read or written) unless `scripts/hudhud_g0.py` says G0 is signed (the annotated tag `hudhud-g0-30nov2026` at or behind HEAD; any git failure = not signed). No option, file or environment variable skips it. The tests set `G0_FIXTURE_RUN_OK` on their own imported copy (the kill test runs a child that imports the program and sets it there) | `G0Gate` (4), `test_hudhud_g0.py` (12) | 16/16 (with the cycle's) |
| T1-2 | **A looser run never spends an exam.** predict reads the run's five calibration settings from the manifest's numbers and refuses, before the input is opened, a run looser than DOC_THRESHOLDS (a missing, doubled, unreadable or NaN line refuses too). The fixture trains looser on purpose: the tests set `LOOSER_RUNS_OK` on their copy; one test trains at the doc's settings and predicts | `Units.test_the_calibration_settings_are_read_from_the_manifest`, `Predictions.test_a_run_looser_than_the_thresholds_doc_never_spends_an_exam` | 8/8 |
| T1-3 | **label_source per row.** The generator writes it (rule / owner); a cell that disagrees with the row's bucket is refused; the fixture is held to the generator's SIDECAR | `Rows.test_the_label_basis_column_agrees_with_the_rows_bucket`, `Rows.test_the_fixture_is_the_generators_sidecar`, generator self-test t15 | 5/5 |
