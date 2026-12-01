# G0 gate report (30 Nov 2026) - P0 task 10, docs only

## Owner summary (one page, 1 Dec 2026, evening; plain words, figures first)

**Verdict: G0 is NOT signed and NOT yet passable.** Nothing has been trained and no training data has been written; this is P0 (docs and tooling).

**Figures (all checked by running or reading, 1 Dec 2026):**
- The old engine's baseline re-runs to the same numbers: 18,026 sentences (train 13,374, held-out 1,170, owner 1,200, review 2,282); wrong side 0, wrong amount 0, wrong person 0 on the held-out set. 0 is "0 in these sets", never "never wrong".
- Known train/measured overlaps: 244 distinct (the list file has 245 rows: two greeting rows differ only in an Arabic versus Urdu letter and count once). They are known and listed, not new leaks.
- CI of commit 1b8eebb (section 17): 3,292 tests, 0 failed, 14 skipped by name (read from the CI log on 1 Dec; UNVERIFIED by the evening audit, which had no network); the static write guard (section 18): 0 violations in 57 answer files (re-run by the audit).
- Found by the evening audit and FIXED the same evening: `python3 -I scripts/hudhud_manifest.py --check` failed at head 1d3d9e8 because D40 was in docs/decisions-01dec2026.md but not in docs/decision-log.md. D40 is now in the decision log; the check passes again (exit 0, 30 data files; no manifest regeneration was needed, the data files did not change).
- Open gap found by the same audit (not yet closed): D40 says five hard zeros are counted per sentence, but `scripts/hudhud_testa_eval.py` counts only three (wrong side, wrong amount, wrong person) and prints that write and permission leak are not measured there; `docs/gate-metrics-30nov2026.md` still lists five hard zeros without the private note and the network call. Until the exporter or a named suite measures write and permission leak, they are counted by suites, not by Test A sentences. This does not change the decision (seven gates, all zero); it changes who counts what.
- e5-small on your laptop (measured 1 Dec): INT8 model 118.09 MB, tokenizer match 20 of 20 and 1,000 of 1,000, 8.2 to 8.7 ms per sentence (PC only, a phone is slower), program RAM peak 1,125 MB.

**Status of the 14 items of section 11:** PASS 8 (baseline; P0-2 freeze record; P0-4 label schema, draft; P0-5 exam design and code, sealing waits; P0-6 TradeVocab reuse; P0-8 e5 size and tokenizer, PC side; P0-9 AI terms, with gaps; P0-10 this report, unsigned). PARTIAL 2 (P0-1: laptop CPU-training time and RAM while training not yet measured; false accept / false clarify counts start with Test A). OPEN 3 (all hashes: sealed hash absent; P0-3 coverage map: C1-C18 undefined, D30 uses the area/gate map; P0-7 your 70-100 real questions have not arrived). FAIL 1, by design (rollback tag, made only at the signing commit, D29).

**What only you can do (nothing here needs you to write situations):**
1. Keep ONE offline copy of the 50-situation file (never to any AI, never into the repository). Its SHA-256 starts `68c4be6c`.
2. Three yes/no answers: DONE on 1 Dec 2026 about 21:10 (recorded as D42; all three yes). The text of the three, for the record: (a) test-a doc decision 5 (the "wrong script" side pass is a separate file); (b) D39 (a second G1 attempt uses a fresh Test A2; Claude decided it under your delegation and you may revoke it); (c) the approval of the `hudhud_pairs.py` rule.
3. Sign G0, LAST, only after Claude says its list is closed.

**Optional, any time:** your 70-100 real questions in your own way of asking (it makes the dev set and the baseline; P0-7); the reply to the Anthropic ticket, which you send yourself; deleting the two ChatGPT share links; the later laptop training-time run (P0-1, one more double-click pack Claude writes first).
**Recommended before G0:** decide whether Urdu script and Hindi script input (your voice dictation sometimes gives them) are in or out of the pilot; the plan covers Roman Urdu and English only.
**New, revocable (Claude, under your delegation of 1 Dec 06:57):** D40, the hard-zero list (docs/decisions-01dec2026.md): seven gates, five counted per sentence on Test A and R, two (private note spoken, network call) counted by named test suites at G3. Silence keeps it; say "no" and it is undone. Optional proposal: 18 coverage classes for P0-3 (docs/coverage-map-30nov2026.md section 7), only if you want C1-C18 to replace the area/gate map of D30.

**Complete task list.** Yours: items 1 to 3 above, then the optional ones. Claude's (before G0 can be closed; none needs you): the Kotlin side that writes the engine outcomes (the Python converter outcomes -> `PREDICTIONS.tsv` is DONE: `scripts/hudhud_predictions.py`, 94ebc96, 84 tests pass); (copy of D40 into docs/decision-log.md: DONE, manifest check passes); the wrong-person assertion mutation proof on a probe branch; read the CI of the latest head and re-run flakes (`TOTAL tests=0`); (register rows for the new evaluator and seal-check bug classes: DONE, BC-427..440 in 1d3d9e8, register 387 classes, all with a test); `train_time.py` (invented sentences only) for P0-1; delete the five probe branches; keep this report current. Anything sent outside, any push of a sealed or personal file, and anything paid stays yours.

---

Format: the brief's "Gate report (har gate par aik safha)", plan section 9. VERIFIED = read in a file or from a command run on
30 Nov 2026 (the command is named); ASSUMPTION = not verified. Nothing was built, trained, committed or pushed for this report.
Independent review (30 Nov 2026, late): every command below re-run at head `7382cbc`; all figures still match; stale lines updated.
**Verdict: G0 is NOT PASSED (OPEN).** The baseline is reproducible, but the rollback tag, the sealed-set hash and several definitions are missing (section 11; the e5 size and
tokenizer measurement was made on 1 Dec 2026, see docs/e5-pc-result-01dec2026.md).

## 1. Commit and hashes

| Item | Value | Status |
|---|---|---|
| Frozen code commit | `kmp-desktop-16` / `7eeb7da34c24ed6bf6ae04fd139de65f14ad46f3` | VERIFIED (`git rev-parse 7eeb7da`) |
| Head while writing | `c7a093729dba640083ebf9a3b97a21aca9993984`, 7 docs-only commits after 7eeb7da; `git diff 7eeb7da HEAD -- shared app scripts` is empty; working tree clean | VERIFIED |
| Head at review | `7382cbcb872ef367e549d66f867cd4ce202457b3`, 9 docs-only commits after 7eeb7da; the same diff is still empty; one untracked doc (`docs/training-data-plan-p1-30nov2026.md`) | VERIFIED (`git rev-parse HEAD`, `git rev-list --count`, `git status`) |
| Head at audit (1 Dec, evening) | `1d3d9e8fcb009a1bdf521af42d6cb69a070175b7`, 66 commits after 7eeb7da, **no longer docs-only**: 25 of them touch files outside `docs/` (scripts, tests, `.gitignore`); `git diff 7eeb7da HEAD -- shared app scripts` is no longer empty (35 files). The 30 engine files, `sense.bin` and the data manifest are still unchanged (rows below) | VERIFIED (`git rev-list --count 7eeb7da..HEAD`, `git diff-tree` per commit, `git diff --stat`) |
| `sense.bin` | `d79eab4bc30d9a5338dc44404001bf8be6ce5ca8500c78b11fcad9189c136b5a`, 434,933 bytes | VERIFIED (`sha256sum`, `stat`) |
| 30 `Hudhud*.kt` engine digest | `9c00d98b...ece801a9b` (same as freeze record) | VERIFIED |
| `docs/hudhud-data-manifest.tsv`, `scripts/hudhud_sets_overlap.tsv` | `9c774cdc...0688d291f`, `17d3c1e7...2efb8b` (both same as freeze record at 7382cbc). At audit head 1d3d9e8: the manifest is still `9c774cdc...`; the overlap list is now `1532777d...d79f8d0a` (4 rows added 1 Dec, section 16; 245 data rows) | VERIFIED (`sha256sum`, `git show <commit>:<file> \| sha256sum`) |
| `docs/hudhud-rights-register.tsv`, `docs/decision-log.md` | Freeze record values (`9eb8bdb1...`, `afa3ccd2...`) are correct **at 7eeb7da** (the freeze record now says so); at head `7382cbc` they are `42e622f6...6671e` (changed by 18b9592: RS-33, RS-34) and `df1ae675...7f6cbee1` (changed by 18b9592 and again by ce741e3: D24 wording); at audit head 1d3d9e8 they are `e96722b6...466bf8597` and `0d3fcd1d...e3ad599c` (changed again since) | VERIFIED; must be re-recorded at the tag commit |

## 2. Candidate model version

None. No candidate (C1 to C5) has been built or trained. Separate versions for model, guards and parser (brief C11) do not exist yet; a scheme is proposed in docs/versioning-plan-30nov2026.md.

## 3. Dataset hashes and leak status

- `python3 -I scripts/hudhud_manifest.py --check`: exit 0, "30 data files listed and current" (VERIFIED, run 30 Nov). **Audit re-run at 1d3d9e8: exit 1, FAIL** - D40 was missing from docs/decision-log.md (a governance-log gap, not a data change). FIXED in the next commit: exit 0 again.
- `python3 -I scripts/hudhud_sets.py --check` (read-only form): exit 0, "18026 sentences (heldout 1170, owner 1200, review 2282,
  train 13374); 244 known train overlaps" (VERIFIED, re-run 1 Dec at head 5b9ea2f and again by the audit at 1d3d9e8, exit 0, same figures; it said 241 on 30 Nov at 7eeb7da). These are known and listed,
  not new leaks. Why 244 and not 245: `scripts/hudhud_sets_overlap.tsv` has 245 data rows (250 lines minus 5 `#` lines; 3 heldout,
  20 owner_1000, 5 owner_set, 115 review_d, 102 review_o), but the gate keys each row after the look-alike fold, and two review_o rows
  (lines 181 and 183: the greeting with an Arabic yeh and the same greeting with an Urdu yeh) fold to one key, so it counts 244 (review_o 101).
  The 4 rows added on 1 Dec (section 16) took the list from 241 rows to 245; one of the four duplicates an existing key after the fold. Harmless to the gate;
  the file's owner may drop one of the two rows at the next bank change (nothing is added or removed by hand, per the file's own header).
- Sealed Test A: **no hash** - no sentence is written yet (Marhala 3, 4-20 Dec). The 50 exam situations file
  (`test-a-situations-50.tsv`, 50 lines, outside the repo) hashes to `68c4be6c...2929e1efa` = the recorded value (VERIFIED).
- Leak check on Test A cannot be trusted yet: the reader takes the header as a sentence and picks the longest column
  (test-a doc section B, VERIFIED there by a fake-file test). Reserve R: design proposed (test-a doc section F, needs the owner's yes), not written, no hash.

## 4. Existing engine (C0) vs candidate

No candidate, so baseline only. `scripts/hudhud_baseline.sh --no-seeds` at 7eeb7da (exit 0, 1 m 25 s; `/home/claude/work/baseline-run/RESULT.md`):
held-out strict 1080/1170, lenient 1096/1170; owner_set 159/200; owner_1000 813/1000; review D 1047/1115; review O 1074/1167.
All match the 29 Nov handover (VERIFIED). Pilot languages, held-out strict: en 123/130, ur-Latn 120/130. **These are dev and
regression lists, not accuracy** (brief C9); no sealed figure exists. Seed noise about +-6 held-out, +-12 owner lists
(freeze record section 4, from the 24 Nov doc; not re-run).

## 5. False accept / false clarify

**Now DEFINED (draft, owner's yes needed), not yet counted:** `docs/gate-metrics-30nov2026.md` section 2. The label schema gives the
gold (`ambiguity` != NONE means CLARIFY), but no dev row carries that label yet, so false accept cannot be counted on the dev lists;
the entity metrics give only a proxy for false clarify and silent miss (held-out side 1 choice and 4 missing of 126 rows, a
proxy at reading level, not the row-level count). The real counts start with Test A.

## 6. Wrong side / wrong amount / wrong person (baseline run, correct/wrong/choice/missing/otherwise)

| Set | Side | Amount | Person |
|---|---|---|---|
| held-out | 121/0/1/4/0 | 36/0/0/0/0 | 162/0/0/0/0 |
| owner_set | 37/0/1/5/6 | not labelled | 13/0/0/0/0 |
| owner_1000 | 125/0/3/29/63 | not labelled | 58/0/0/0/0 |
| review D | 207/0/0/0/0 | 19/0/0/0/0 | 167/0/0/0/0 |
| review O | 122/0/0/0/0 | 7/0/0/0/0 | 130/0/0/0/16 |

Wrong = 0 on every set (VERIFIED). Say "0 in these dev sets", never "never wrong". The amount is unmeasured on the owner lists.

## 7. Permission and write-safety

- `scripts/check_hudhud_readonly.py`: exit 0, "59 Hudhud files checked against 266 DAO writes: none writes, sends or reaches out;
  only HudhudLookDoor.kt changes the look" (VERIFIED, run 30 Nov). This is a static guard, not a count.
- **Definitions written** (`docs/gate-metrics-30nov2026.md` sections 3-4): static count 0 (the guard above). CORRECTED 1 Dec 2026: the
  dynamic write test and the permission-leak tests DO exist (`HudhudRolesAnswersTest`, `HudhudCashierGateTest`); this section said
  "UNMEASURED" because they had not been run or found. Their CI result is in section 14. Still no sentence-level count.

## 8. Size, RAM, speed, cold start, battery, ANR

| Item | Known | Unmeasured |
|---|---|---|
| Model size | `sense.bin` 434,933 bytes (VERIFIED). e5 on the owner's laptop, 1 Dec (AVX2 build): `model_quantized.onnx` 118,086,396 bytes (118.09 MB), `tokenizer.json` 17,082,800 bytes, `sentencepiece.bpe.model` 5,069,051 bytes (VERIFIED, read from `docs/e5-pc-results-hp-elitebook-01dec2026.json`) | the runtime's share (127-145 MB total is still a calculation); the phone (`--arm64`) build is a different file; no SHA-256 of the INT8 file was recorded (the JSON has none) |
| App size | ~22 MB, 13 Nov build (brief, old figure; not re-checked) | current build |
| Speed | 2-core Linux runner, n=4652: median 6.36 ms, p95 13.33 ms, max 189.8 ms (VERIFIED, RESULT.md) | **P99, any phone figure, the HP 830 G7** |
| RAM, cold start, battery | none | all three |
| ANR | Play limits 0.47% overall / 8% one model (brief, VERIFIED there); code audit 24 Nov: 2 CERTAIN fixed, 10 PLAUSIBLE reported, NOT TESTED on a device | the app's real Play vitals rate; a cheap-phone run |
| e5 on PC | sandbox (2 cores, 8023 MB) could not download: huggingface.co 403, no workaround (E1, VERIFIED). RUN on the owner's laptop 1 Dec (`docs/e5-pc-result-01dec2026.md`, raw JSON): one sentence at a time median 8.22 / 8.7 ms (two passes), p95 10.36 / 11.23 ms, one thread median 8.57 ms; program RAM peak 1,125.1 MB; tokenizer parity 20/20 and 1,000/1,000 (VERIFIED against the JSON) | CPU-training time and RAM while training (runbook step 11, `train_time.py` not written); any phone figure |

## 9. Licence, privacy and network review

- Manifest check: **4 used sources whose licence a person must still verify: RS-02, RS-10, RS-13, RS-16** (VERIFIED).
  RS-02 = Claude outputs in the existing bank, held-out and review sets (Anthropic Consumer Terms, section 3 competing-model
  clause). RS-10 = Quran text editions (terms not confirmed). RS-13 = outside AI reviews used as plan inputs. RS-16 = an open
  textbook under CC BY-NC-SA 4.0, used for knowledge-atom formulas (no text copied; that facts are free to restate is an ASSUMPTION).
  `docs/work-status.tsv` M12 now says the same four (fixed in ce741e3; VERIFIED).
- AI terms (`docs/ai-terms-check-30nov2026.md`, official pages read 30 Nov): usable for synthetic training text - Gemini API
  (paid; free only with synthetic text), DeepSeek API (paid per token, from a topped-up or granted balance; synthetic only; prompts may train, stored in China), DeepSeek-R1 MIT,
  Qwen3-0.6B / Qwen3-Embedding-0.6B Apache 2.0, Mistral Small 3.1 Apache 2.0, Llama 3.3 with naming conditions. Unclear: OpenAI
  consumer and API. No: Qwen2.5-3B. Anthropic: no formal written answer; Support chat and Support Center article read as allowing non-competing classifiers; owner approved CR-B (D25): Claude-written text as input examples only. Not legal advice.
- Privacy: a written privacy review now exists (docs/hudhud-training-data-privacy-review-01dec2026.md, 1 Dec); it lists 3 critical risks that the owner must act on (name check on the owner/review sets, a scan before the sealed file is hashed, a full-history name check on his PC). Network: `scripts/check_hudhud_offline.py`
  exit 0, "46 engine files, no network package, type or call" (VERIFIED, static); no runtime network test during a text answer exists.

## 10. Open risks

1. The shipped bank contains Claude outputs (RS-02): ANSWERED by the owner, D25 (30 Nov 2026, 23:59), input examples only under five conditions; the RS-02 register row is updated at G0 signing. Residual: no formal written authorization from Anthropic.
2. Claude chose the 50 exam situations (owner delegated, test-a doc section E); D24 now records this (ce741e3; VERIFIED in
   `docs/decisions-30nov2026.md` and `docs/decision-log.md`). The guard is the firewall plus the leak check, not secrecy. The file
   sits in Claude's sandbox (`/home/claude/work/`), not in the owner's custody yet.
3. Where Test A is opened: brief C6 implies G1; `docs/hudhud-sealed-set-guide.md` line 4 and work-status H8 say the release gate.
4. C1-C18 classes are named in the brief but defined nowhere (coverage map section 1); the map uses 14 areas and 7 gates instead.
5. sd/bn/fa/ar have no native read (D17 beta). Thresholds are fixed constants, not from calibration (C11). No 5-seed mean/worst report.

## 11. PASS / FAIL per G0 item

| G0 item | Result | Reason |
|---|---|---|
| Reproducible baseline | PASS | Re-run at 7eeb7da matched every figure (section 4) |
| Rollback tag | FAIL until signing | `hudhud-g0-30nov2026` is created at the G0 signing commit (D29), by design not earlier |
| All hashes | OPEN | Code and data hashes VERIFIED; sealed hash absent; 2 doc hashes changed after 7eeb7da (section 1) |
| P0-1 sandbox and PC check | PARTIAL | Sandbox blocked (403); PC e5 check RAN on the owner's laptop 1 Dec 2026 (size, parity, speed: `docs/e5-pc-result-01dec2026.md`); CPU-training time and RAM while training still not measured (runbook step 11) |
| P0-2 freeze record | PASS | `docs/g0-freeze-30nov2026.md`; versioning scheme decided (D28; version-model/guards/parser/unversioned rows in cycle-manifest.tsv, commit ca78815); the 5-seed report tool exists (scripts/hudhud_seed_report.py), the report itself is produced when P1 trains candidates |
| P0-3 coverage map C1-C18 | OPEN | 355 classes mapped to areas and gates (the map was written at 355 rows; the register now has 387, `check_bug_classes.py`, so 32 classes BC-409..440 are not yet in the map); C1-C18 undefined |
| P0-4 label schema, 5 kinds | PASS (draft) | Written; 3 proposals await the owner's yes |
| P0-5 Test A and R design | PASS (design and code); sealing waits | Quota, D24, 50 situations, by-name sealed reader and scoring evaluator (57 tests at 69338f1, independently reviewed; 92 tests at 7d4e5bf with --seal-check and per-script/per-tag blocks; 123 tests at 865c15f after that block's independent review, whose classes are BC-427..437; all 123 pass at 1d3d9e8) done; R design is in the test-a doc section F; the sealed file itself is written after G0 (D32: opens at G1) |
| P0-6 TradeVocab reuse | PASS | 25 trades, reuse path written (coverage map section 6) |
| P0-7 owner dev set and baseline | OPEN | Old-list baseline PASS; the 70-100 real questions have not arrived |
| P0-8 e5 INT8 size, tokenizer parity | PASS (PC side) | Measured 1 Dec 2026: INT8 118.09 MB, tokenizer parity 20/20 and 1,000/1,000, median 8.2 to 8.7 ms per sentence on the laptop (`docs/e5-pc-result-01dec2026.md`); Android half of parity still to do |
| P0-9 generator AI terms | PASS, with gaps | Done on official pages; Anthropic: answered as far as possible (Support chat and article, D25; no formal written authorization); DeepSeek-V3 licence text, Qwen3-Embedding LICENSE file unread |
| P0-10 this report | PASS (unsigned) | Owner has not signed |
| False accept / false clarify; write/permission counts | PARTIAL | Defined (draft, gate-metrics doc); static write guard 0; dynamic write and leak tests exist; CI of 46b9bc8 succeeded, test-level pass INFERRED not read (section 14); row-level counts start with Test A |

## 12. What is missing before G0 can be signed

1. Definitions done (gate-metrics doc); dynamic write and leak tests exist, CI succeeded (test-level pass inferred, section 14); still to do: CI per-class summary, a sentence-level run, and row-level counts once a dev slice is labelled - Claude. Owner's yes on the definitions.
2. Download e5-small, export ONNX INT8, record SHA-256 and sizes, time 1,000 invented sentences, peak RAM, tokenizer parity - owner PC (HP 830 G7). DONE 1 Dec except two parts (audit): the INT8 file's SHA-256 was not recorded (the result JSON has sizes only), and CPU-training time / RAM while training are not measured.
3. A P99 and RAM figure for the existing engine on the PC - owner PC; on the phone - owner phone (later, G2).
4. Re-record the rights-register and decision-log hashes at the tag commit - Claude. (Work-status M12: done in ce741e3.)
5. Create the rollback tag `hudhud-g0-30nov2026` (local tag; pushing it needs a yes). DECIDED D29 (1 Dec): made at the G0 signing commit, with manifests and the model checksum copied outside the repository. Still to do at signing.
6. C1-C18: DECIDED D30 (1 Dec): the area/gate map is the control; C1-C18 is not used.
7. The 4 licences (RS-02, RS-10, RS-13, RS-16): DECIDED D33 (1 Dec): none blocks G0 (RS-02 by D25; the other three are not training sources and stay on the release backlog). The existing Claude-written bank (RS-02) is ANSWERED by D25 (input examples only, pilot scope narrowed); residual risk: no formal written authorization.
8. Take custody of the 50-situation file (SHA-256 `68c4be6c...2929e1efa`) - owner. Where Test A is opened: DECIDED D32 (1 Dec): at G1 (brief C6); storage encrypted, offline, outside the repository; SHA-256 written when sealed. (D24 wording: done in ce741e3.)
9. The label-schema proposals: ACCEPTED D31 (1 Dec).
10. Fix the sealed reader (take `sentence` by name) and write the scoring evaluator - Claude (code phase, after the owner's yes).
11. The 70-100 real questions with names removed, then the dev-set baseline - owner, then Claude.
12. Pilot meaning list: DECIDED D27 (1 Dec): option A (docs/pilot-payment-intent-scope-01dec2026.md).
13. Decisions D26-D33 were taken by Claude under the owner's delegation of 1 Dec 06:57 (docs/decisions-01dec2026.md); the owner may revoke any row. The G0 signature, any push and anything sent to an outsider stay the owner's.
14. Read the relabel rule once (docs/relabel-rule-readout-01dec2026.md, six haan/na lines) - owner, 5 minutes.

## 13. Update 1 Dec 2026, 07:30 (owner present, answered four questions)

- Owner yes (D34): relabel rules 1-5 read and approved; rule 6 open, not a condition. Owner yes (D35): local commits pushed (kmp-desktop-16, 7eeb7da..51a0ca8), so the dynamic write-without-Save and permission-leak counts can now be taken from CI; the result is added here when the CI run of 51a0ca8 finishes.
- Owner holds the 50-situation file (sent 1 Dec, hash re-checked 68c4be6c...29e1efa). Custody item 8 of section 12: done, apart from his storing it offline.
- Still owner-only before G0: e5 timing on the HP EliteBook (step 1 given), the 70-100 real questions, the signature.


## 14. Update 1 Dec 2026, 09:00 (CI of 46b9bc8 read by Claude; one earlier claim corrected)

Source: GitHub Actions run 46566542548 (Android CI, branch kmp-desktop-16, commit 46b9bc8), job "build", step "Unit tests".

- VERIFIED: the Gradle task `:app:testDebugUnitTest` ran and the build ended `BUILD SUCCESSFUL in 10m 40s`; no test failure line (`::error::`) was printed. Android CI, Strings, Keyboard check and Windows app all `success`. "On-device tests" was still running (not read).
- CORRECTION of my own earlier statement: section 7 said the dynamic write-without-Save test did not exist and the permission-leak run was "UNMEASURED" (the leak tests were said to exist but not to have been run). The dynamic write test and the extra leak test do exist: `HudhudRolesAnswersTest.askingEveryKindOfQuestionWritesNothing` (4 roles: fingerprint, row count of every sync table, `audit_log`, `book_seals`, repeat-answers check) and its private-marker leak test, plus `HudhudCashierGateTest` (3 tests). I had not searched the test folder before writing "does not exist". Lesson: before saying a test or file is missing, grep the whole repo for it (logged to memory).
- INFERRED, not read: those tests ran and passed. Reason: the task succeeded, no failure was printed, and the clock-guard (`clockIsSafe`, not within 30 minutes of midnight) is true at 03:11 UTC, so `assumeTrue` should not have skipped them.
- NOT VERIFIED: per-test names, counts and skips. Gradle prints no test names on success, and the workflow prints only failures. Recommendation (Claude's task, code change, needs the owner's yes to push): add a reporting-only step that prints passed, skipped and failed counts per test class from the JUnit XML.
- Golden answers test (`HudhudGoldenAnswersTest`): on 1 Dec it is SKIPPED by design (`monthIsSafe`, first day of a month). A skipped test is not a pass. Read it again on a day that is not the 1st.
- Not covered by the dynamic test: free-text sentences (it runs typed `Hudhud.Ask` objects). A sentence-level before/after run stays open.


## 15. Update 1 Dec 2026, midday (P0 tooling state; fixtures only, nothing trained, nothing generated)

State of the local commits (5 ahead of origin, none pushed): 156e673 docs, 44c92fd CI per-class summary step, c4da9b5 K2 tooling, 3d794af noise critical fix, 56706c7 review fixes, then the register rows BC-409..416.

- BUILT AND SELF-TESTED, on invented fixtures only: K2 generator (`hudhud_k2_generate.py`, 25 self-tests, 0 skipped), noise layer (`hudhud_k2_noise.py`, 222,550 checks), token report (`hudhud_token_report.py`, 59 checks; the real tokenizer path is untested until the owner's PC), pairs label/parent rules, `gate --leak-only` (D37 rules). Unit-test scripts: 47 in `test_hudhud_cycle.py`, all green.
- REVIEWED: two independent Opus reviews (docs; tooling). One CRITICAL (ASR noise could flip a label by dropping or merging "nhi", pronouns, tense words) fixed with an allow-list and proven by a mutation; 6 medium and 5 low findings fixed.
- REGISTER: BC-409..416 added with the guard and the test that holds each (the register checks names, not behaviour; each test was proven by planting the bug in a copy).
- NOT DONE, stated plainly: the CI summary step has no repo test (it was run only on a temporary fixture); the section 4b measured-set check inside the generator, the step-6 stop rule, `--names literal` and K7b are not built; no sentence-level before/after write test exists (needs CI); test-level pass in CI stays INFERRED until the summary step has run once after a push.
- RECOMMENDATIONS: (1) push the five local commits so CI reports per-class results (needs the owner's yes); (2) keep the golden test result "SKIPPED" on a first-of-month day and re-read it on the 2nd; (3) run the e5 timing on the HP EliteBook before the signature; (4) the signature needs only the owner-side items already listed in section 12; no training or Claude-written data starts before it.


## 16. Update 1 Dec 2026, afternoon (security audit and hardening of the P0 tooling)

Local commits only (nothing pushed): ed6b00c (audit hardening), 1822586 (review fixes), then the register rows BC-412 and BC-417..423 and the wiring of every P0 test into `hudhud_cycle.sh --self-test` (the Strings workflow runs it; about 185 s).

- AUDIT (independent Opus, read-only, invented fixtures): no critical leak; 7 medium and 7 low findings. A second independent review of the fixes found 0 critical, 1 medium and 7 low; all fixed. Every fix has a test that was shown to fail with the bug planted (mutation proof). Details and the lists are in the project memory notes and the commit messages.
- WHAT IS NOW TRUE: protected-file discovery fails closed (unknown, non-UTF-8, empty or linked-folder cases are refused, a missing protected kind is printed as NOT CHECKED); one path rule (`scripts/hudhud_paths.py`) covers sealed, reserve and the situation file under look-alike, other-script, odd-separator, 8.3 and symlink spellings; any `pair` row or unknown source is Claude-input, so a declared `parent=` never removes the tag; gate, pairs, ledger and token-report messages carry ids, file:line and counts only, never a cell, digit string or traceback; the leak keys fold Arabic/Urdu look-alikes, zero-width, full-width, Cyrillic/Greek and all-script digits (pure-ASCII keys unchanged, D37 numbers unchanged: 24 / 29 / 50).
- FOUND BY THE FOLD (a fact for the baseline): 4 train/measured overlaps the old key hid (the greetings salaam, hello, bye; heldout 3 rows, review_o 1 row), the same input for the model because its reader folds those letters. They are listed in `scripts/hudhud_sets_overlap.tsv` with a dated exception note. The held-out score of 1080/1170 therefore had 3 slightly contaminated rows; the bank is not changed (G0 freeze); they go when the bank is next regenerated.
- KNOWN LIMITS, stated plainly: a name check cannot see a hard link, a /dev/fd pipe, a renamed copy or a share (listed in the helper's docstring); `gen_hudhud_bank.py` recipe 3 still uses the unfolded key (frozen for G0); the fold maps ے to ی on purpose (fails safe, merges 24 real Urdu key pairs such as ہی/ہے; pinned by a test); the Windows junction branch of the linked-folder check was not exercised here; the sentence-level write/leak test exists only as an UNVERIFIED proposal (`docs/proposals/`, never compiled); the e5 runbook v1.1 was tested with a stub, not the real model or Windows.
- RECOMMENDATIONS: (1) push the local commits (the owner's yes) so CI runs the whole P0 self-test and prints the per-class summary; (2) after the push, move the proposal test into `shared/src/desktopTest`, compile it in CI and prove it with a planted write; (3) run the e5 timing on the HP EliteBook; (4) keep the sealed set, R and the 50-situation file outside the repo and never in any AI chat; (5) the signature of G0 stays with the owner.


## 17. Update 1 Dec 2026, 13:40 (CI of 1b8eebb READ, replacing the INFERRED passes of section 14)

Source: GitHub Actions run 46604368782 (Android CI, kmp-desktop-16, commit 1b8eebb), step "Per-class test summary", now printed by `scripts/ci_junit_summary.py`. Android CI and Keyboard check: success. Strings: failed on ONE step (Claude's own fixtures used a phone number not on the invented list; fixed in the next commit). On-device tests and Windows app were still running when this was written.

- VERIFIED (read from the CI log): TOTAL tests = 3,292, passed 3,278, skipped 14, failed 0.
- VERIFIED, now READ and no longer inferred: the dynamic write-without-Save and permission-leak tests ran and passed: HudhudRolesAnswersTest 3/3 (the four roles, row counts and fingerprint, private-marker leak), HudhudCashierGateTest 3/3, HudhudRolesDeskTest (desktop) 3/3, HudhudRolesMatrixTest 8/8, HudhudRolesTableTest 13/13. So on typed `Hudhud.Ask` objects the write-without-Save count and the permission-leak count are 0 failures. They are still NOT sentence-level (see the proposal in docs/proposals/).
- Skipped (14, listed by name in the log): HudhudGoldenAnswersTest (by design on the 1st of a month: `monthIsSafe`; re-read on the 2nd), TsaLiveCheckTest, two NumberWordsIcu tests, KeyActionsDialogTest and seven ScreenProofTest cases (desktop drawing, headless). A skip is not a pass.
- Not covered by that CI step: the on-device (androidTest) results, which run in their own workflow.


## 18. Update 1 Dec 2026, 16:30 (the sentence-level test is now real and proven; guard, prefilter and exposure audit)

Local commits 6e27d64, aec4035, 9362c59 (plus the prefilter commit after its second review); CI of bf3243b (the last push) was read: Strings, Android CI, Keyboard check, Windows app and On-device tests all success.

- SENTENCE-LEVEL TEST (`shared/src/desktopTest/.../HudhudSentenceWritesNothingTest.kt`, register BC-425): free-text sentences x 5 roles, no write, no leak, entries only open a draft, access state checked after every sentence, a talk carried across a role change, full-table content hashes. CI: 3 of 3 pass (run 46624555624; whole run 3,295 tests, 0 failed). It was first built as a proposal, compiled on a throw-away branch (not `kmp-*`, so the owner's kmp-test APK was never touched), then proven with ONE planted bug per run: M1 a write inside `AnswerBook.answerOf` (run 46632838168: rows, fingerprint and table content hash all changed), M2 `AnswerGate.settings()` always true (run 46631117757), M3 the purchase-rate gate removed (run 46632864899: LEAK, a CASHIER was told the purchase rate; the first version of the test could not see this).
- WHAT THE INDEPENDENT REVIEW FOUND (Opus, before the strengthening): 2 critical (the no-write half only exercised read paths; the plain-money test could pass with zero parsed entries), 5 medium (markers missing for purchase rate, bill and margin; 4 of 8 controls; no role-change talk; access state not checked per sentence; chips and labels not in the leak text), 3 low. All fixed.
- STILL NOT COVERED: the panel's real save path (`EntryEditor`/Save lives in `:desktop`); `look`/`lookUndo` and voice; the dynamic write-without-Save count is therefore a lower bound for typed and spoken asks, not proof about the panel.
- STATIC GUARD (`scripts/check_hudhud_no_dao_writes.py`, register BC-424, wired in strings.yml): 266 write methods derived from the DAO, 57 answer-layer files scanned, 0 violations, 26 tests with a mutation proof. It duplicates in part the older `check_hudhud_readonly.py`; two independently written parsers both find 266, so both stay.
- REPO EXPOSURE AUDIT (independent Opus, read-only): 0 critical, 2 medium, 3 low. Fixed: `.gitignore` had no sealed/reserve/situation pattern and the planned excluded-situations file would have been tracked (6e27d64; data-extension patterns only, so `SealedChunks.kt` is not caught). Left as is (low): the exam blueprint (family quotas) is public without sentences; the assistant and app names sit in about 415 and 1,366 tracked files at that time (audit at 1d3d9e8: 424 and 1,371 by `git grep -l -i`; the rule applies to text sent outside, and the two outside-facing docs are clean). The clone is shallow (50 commits then; `git rev-parse --is-shallow-repository` still true at audit, 69 commits reachable), so the owner should run the full-history name check once on his PC: `git log --all --diff-filter=A --name-only --format=` and look for sealed, reserve, situation, test-a.
- PREFILTER for the pairwise leak scan (`_LeakIndex` in `scripts/hudhud_sets.py`): ledger `--include-bank` 30.9 s to 3.4 s and 26.6 s to 4.0 s, the full bank (13,374 x 4,652 pairs) 128 s to 7.4 s, output byte-identical. An independent review compared 44.2 million random and exhaustive pairs with 0 mismatch and found 0 critical; its medium finding (tests missed four unsound mutants) is being fixed before commit.
- MISTAKES BY CLAUDE (kept as lessons): (1) the static guard was built although an older one existed; grep the whole repo for an existing guard first; (2) `git commit -a` on a probe branch swept an agent's uncommitted files into it and removed them from the working tree for about ten minutes (restored; use explicit paths); (3) a combined mutation hides the others because the first assertion aborts the test, so plant one bug per run; (4) a CI plugin-download flake shows as `TOTAL tests=0` and must be rerun, not read as a result.
- RECOMMENDATIONS: (1) push the commits (the owner said yes at 13:08) after the prefilter review fixes; (2) delete the throw-away probe branches (probe-sentence-test, -2, -3, probe-m1, probe-m3); (3) re-read `HudhudGoldenAnswersTest` on 2 Dec; (4) the owner's e5 timing and the G0 signature remain the only owner-side blockers.


## 19. Audit log (independent figure audit, 1 Dec 2026, evening, at head 1d3d9e8; docs only, no git write)

Every figure and VERIFIED claim in the owner summary and sections 1-18 was re-run or re-read (about 110 figures). Python run as `python3 -I`, no network.
Section 11 tallies re-counted: 14 rows = PASS 8, PARTIAL 2, OPEN 3, FAIL 1; they match the owner summary exactly.

| Command or file | Value found | Old value in this report |
|---|---|---|
| `python3 -I scripts/hudhud_manifest.py --check` | exit 1, FAIL: D40 not in docs/decision-log.md (fixed afterwards: exit 0) | exit 0 (30 Nov) |
| `git rev-list --count 7eeb7da..HEAD`; `git diff-tree` per commit | 66 commits, 25 touch files outside `docs/`; `git diff 7eeb7da HEAD -- shared app scripts` = 35 files | "docs-only, diff empty" (true at 7382cbc: 9 docs-only, verified) |
| `sha256sum scripts/hudhud_sets_overlap.tsv` | `1532777d...d79f8d0a` at head (`17d3c1e7...` at 7eeb7da and 7382cbc, verified) | "same as freeze record" |
| `sha256sum docs/hudhud-rights-register.tsv docs/decision-log.md` | `e96722b6...`, `0d3fcd1d...` at head; `9eb8bdb1`/`afa3ccd2` at 7eeb7da and `42e622f6`/`df1ae675` at 7382cbc verified | the 7382cbc values only |
| `docs/e5-pc-results-hp-elitebook-01dec2026.json` | INT8 118,086,396 bytes; parity 20/20, 1000/1000; medians 8.22/8.7 ms; RAM peak 1,125.1 MB; no SHA-256 field | section 8: "not measured on any machine", "not yet run" |
| `git show <c>:scripts/test_hudhud_testa_eval.py \| grep -c 'def test_'`; `python3 -I scripts/test_hudhud_testa_eval.py` | 57 at 69338f1, 92 at 7d4e5bf, 123 at 865c15f; 123 OK | "92, review pending" |
| `python3 -I scripts/check_bug_classes.py` | 387 classes, 387 with their test; 355 at 7eeb7da | P0-3 "355 classes" (the map's count) |
| `python3 -I scripts/test_hudhud_predictions.py` | 84 tests OK | task list "exporter" open |
| `git grep -l -i` (assistant name / app name); `git rev-parse --is-shallow-repository` | 424 / 1,371 files; shallow, 69 commits | 415 / 1,366; 50 commits |
| unchanged, re-run and matching | sense.bin hash and 434,933 bytes; engine digest `9c00d98b...` (30 files); manifest hash; sets --check 18,026 / 244; overlap list 245 rows (3/20/5/115/102), lines 181/183 Arabic vs Urdu yeh, 241 at 7eeb7da; RESULT.md baseline and entity table and speed (n=4652, 6.36/13.33/189.8 ms); readonly 59/266; offline 46; no-DAO-writes 266/57/0 and 26 tests; cycle 47; CI summary 11; K2 generator 25; noise 222,550; token report 59; RS-02/10/13/16; 5 probe branches present | - |

UNVERIFIED (not re-checked by this audit): every CI figure (sections 14, 17, 18: 3,292 / 3,278 / 14, the per-class counts, runs 46566542548, 46604368782, 46624555624 and the mutation runs; no network); the 50-situation file's hash (the file was not opened; the recorded value `68c4be6c...2929e1efa` is the same in all 7 places it appears in the repo); seed noise +-6/+-12 (from an older doc); D37 numbers 24/29/50 and the 24 Urdu key pairs; prefilter timings and the 44.2 million pairs; app size ~22 MB; Play ANR limits; licence and AI-terms readings; "the two outside-facing docs are clean".

**D40 against the evaluator and the gate-metrics doc (no code changed):** the evaluator does NOT need a product label for the pilot. It requires gold columns `id language sentence meaning person amount side` and prediction columns `id meaning side amount person decision` (`scripts/hudhud_testa_eval.py` lines 119-120), counts only side, amount and person, and prints "hard-zero: 0 wrong side, 0 wrong amount, 0 wrong person" plus "NOT MEASURED HERE: write-without-Save and permission leak". That matches D40's fold (product held by `HudhudEntityMetricsTest`: held-out product 90/0/0/0/0 in RESULT.md). Two gaps against D40's wording: (1) D40 says five counts are "sentence-level on Test A", but the evaluator counts three; write and permission on Test A sentences need a separate run (gate-metrics section 3 still lists that run as open; `HudhudSentenceWritesNothingTest` uses its own sentences); (2) `docs/gate-metrics-30nov2026.md` (lines 5-6 and section 5) still lists five hard-zeros and "wrong person" without product, private note or network call; it predates D40 and should be brought in line when next edited. Decision row numbers D26-D40 are unique and in order; D39's row sits after two blank lines, outside its table, so it does not render as a table row.
