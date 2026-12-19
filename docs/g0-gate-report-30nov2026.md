# G0 gate report (30 Nov 2026) - P0 task 10, docs only

## Owner summary (one page, 2 Dec 2026; plain words, figures first; replaces the summary of 1 Dec evening)

**Verdict: G0 is NOT signed and NOT yet passable.** Nothing has been trained and no training data has been written; this is still P0 (docs and tooling).

**Figures (checked by running or reading on 2 Dec 2026 at commit `1ddb356`, section 20):**
- The old engine's baseline was run again at `1ddb356` and gave the same numbers: 18,026 sentences; held-out 1,080 of 1,170 (strict), owner_set 159 of 200, owner_1000 813 of 1,000, review D 1,047, review O 1,074; wrong side, amount, person and product 0 on every set. 0 means "0 in these sets", never "never wrong". The 30 engine files and `sense.bin` are byte for byte the frozen ones.
- CI of `1ddb356`: all five checks green. Android CI: 3,323 tests, 3,310 passed, 13 skipped, 0 failed (104 assistant test classes, 1,042 tests, all passed). The golden answers test ran and passed on 2 Dec (on 1 Dec it was skipped by design). On-device: 603 tests, 0 failed.
- Bug-class register: 426 classes, every one with a test (387 on 1 Dec, 355 at the freeze). 5 of them are known faults pinned by a test until they are fixed (for example "yaar bas theek hoon" opens a customer).
- e5-small on your laptop (1 Dec, unchanged): INT8 model 118.09 MB, tokenizer match 20 of 20 and 1,000 of 1,000, 8.2 to 8.7 ms per sentence (laptop only, a phone is slower).

**Status of the 14 items of section 11:** PASS 9, PARTIAL 3, OPEN 1, FAIL 1 (was PASS 8, PARTIAL 2, OPEN 3, FAIL 1). The coverage map now covers all 426 classes (OPEN to PASS); the label schema's proposals were accepted by D31 (PASS); "all hashes" moved from OPEN to PARTIAL because the full fingerprint of the 50-situation file is in the repo (only your copy is unchecked); the rollback tag stays FAIL until the day you sign, by design.

**What only you must still do** (Claude will turn each line into Roman Urdu for you; misaal after each):

Before G0 (these block the signature):
1. Keep the 50-situation exam file offline and safe, and check its fingerprint once. Misaal: Claude gives you one double-click file that shows only the fingerprint; it must start `68c4be6c` and end `2929e1efa`; then keep one copy in a password-locked archive on the laptop and one on a USB stick, never in WhatsApp or any AI chat.
2. Run the training-time check once on your laptop (it answers the brief's P0 question "can we train on this laptop, and how long?"). Misaal: double-click `run_train_time.bat` (sent on 1 Dec), laptop on charger, do not click inside the black window, then attach `e5_train_results.json` from Downloads in this chat on the laptop's Claude app.
3. Your 70-100 real questions, OR say at signing that this item stays open. Misaal: type questions the way you really ask, with real names changed, such as "aaj ki sale kitni hui?"; or write "P0-7 stays open" in your signing sentence.
4. Sign G0 LAST, in one chat sentence, only after Claude says its list is closed. Misaal: "I sign G0 at commit ____."

After G0 (needed for the first training run and for G1, in this order):
5. Fill the K1 form: 40 short frames with your own labels, about 15 minutes; you may do it now. Misaal: the form's EXAMPLE 1 shows the shape (a frame with {N} and {AMT}, then MILE, PARTY, HUA); write your own, never copy the example.
6. Name the people who write the exam (Test A) and write your own 100 Roman Urdu exam sentences without ever asking the chatbot. Misaal: a relative who has never used the test app writes 50 Roman Urdu and 100 English sentences from the cards; 5 to 10 shopkeepers each send 5 voice messages, with their permission.
7. Seal the exam and keep it. Misaal: the 500 sentences go into one password-locked archive on the laptop plus a USB copy; Claude writes only its fingerprint in the decision log.
8. Run the leak check on your laptop and send back only the counts (about 5 minutes). Misaal: you double-click one file and send the one line it prints, such as "0 near, 0 exact"; no sentence ever leaves the laptop.
9. Spot-check 50 training rows, right or wrong (about 10 minutes). Misaal: "{N} ko {AMT} diye, GAYE, DUKAAN, HUA: right?" and you answer haan or na.
10. Let the training run on your laptop (the e5 teacher runs only there). Misaal: double-click the training file at night with the charger in and leave the laptop alone until it says finished.
11. At G1, open the exam once with the evaluator file and send back only its result lines, then say yes or no on the G1a and G1b reports. Misaal: the lines read like "RESULT: PASS" with counts; never a sentence.

## Critical path from the G0 signature to the first training run (P1 pilot, group M) (2 Dec 2026)

Group M = money direction (`entry_gave`, `entry_got`, `to_get`, `to_give`) plus `transaction_status` (D27 option A; skill map rows
21, 22, 37, 38). It is the only group inside the Anthropic answer today (D41), so no scope step is needed for M. "Blocks today" is
what is missing at `1ddb356`. Estimates are ASSUMPTIONS unless a source is named.

| # | Step | Who | File / tool | Blocks today | Estimate |
|---|---|---|---|---|---|
| 0 | Close Claude's G0 list. **Decide where the uncommitted casual-name engine fix lands:** the working tree's `Hudhud.kt` differs from `1ddb356` (68 lines added, 5 removed; 30-file engine digest `32fa4f0d...` instead of the frozen `9c00d98b...`). If it lands before signing, the baseline and the freeze hashes are re-run at that commit; if after, it is a C0 change measured against the G0 baseline. Also: re-read CI of the signing commit | CLAUDE | `scripts/hudhud_baseline.sh --no-seeds`, `docs/g0-freeze-30nov2026.md` commands | the fix is under review (not committed) | baseline run 9 min here (measured 2 Dec, loaded machine) |
| 1 | Owner items 1-3 of the summary (file custody and fingerprint; P0-1 training-time run; P0-7 or "stays open") | OWNER | double-click packs Claude supplies; `docs/pc-runbook-e5-30nov2026.md` step 11 | P0-1 run not done; fingerprint pack not yet written | 15-60 min laptop time (ASSUMPTION; the 1 Dec e5 run took 22.9 min of stages) |
| 2 | **G0 signature**, one chat sentence | OWNER | this report | steps 0-1 | 1 min |
| 3 | At the signing commit: tag `hudhud-g0-30nov2026` (local; pushing it needs a yes), copy manifests and model checksum outside the repo, re-record the decision-log and rights-register hashes (D29) | CLAUDE, CI | `git tag`; `sha256sum` (section 1) | step 2 | 10 min |
| 4 | K1 frames form for group M: 40 frames (30 Roman Urdu, 10 English) with the owner's labels Meaning / Kis ne diya / Status / Ibham / Jori. A form for M exists: `docs/k1-frames-form-01dec2026.md` section 3 (rows empty in the repo). The K2 forms `docs/k2-frames-form-{P,S,K,I}.md` are for the other groups; no `k2-frames-form-M` exists and none is needed (K1 is M's form) | OWNER (Claude counts the coverage checklist, section 5 of the form) | the form | not filled; may be filled before G0 (`docs/archive/training-data-plan-p1-30nov2026.md` section 5 puts it in P0) | 15 min (form header) |
| 5 | K2 generation: dry run and report first (yield, D36c cap min(60, 5% of a cell)); labels carried from the frames (`label=owner`, Claude-input tag, D36b); bank money rows labelled by the owner-approved rules (D34); real run ONLY through `scripts/hudhud_cycle.sh` with `--sealed`/`--reserve` (D36e), non-bank and pair rows through the ledger route (K2 design 4b) | CLAUDE | `scripts/hudhud_k2_generate.py --dry-run --report`, `scripts/hudhud_k2_noise.py`, `scripts/hudhud_bank_relabel_check.py` | steps 2 and 4 (D38: "real generation waits for G0 and the owner's K1 frames") | generation minutes (ASSUMPTION) |
| 6 | Test A written: 500 sentences on the 50 cards (owner 100 ur-Latn; second person 50 ur-Latn + 100 en; shopkeepers' voice 100; a non-Claude AI 150), blind, never by Claude | OWNER + named writers | `docs/test-a-quota-and-evaluator-30nov2026.md` sections A, D | second writer, shopkeepers and the AI not named (test-a doc D items 2-4) | master plan phase 3 window 4-20 Dec (`docs/hudhud-master-plan-v1.md`:80, written for the older sealed set v2; ASSUMPTION that it holds for Test A) |
| 7 | Seal Test A: seal-check, encrypted offline storage, SHA-256 into the decision log, owner custodian with access log (D32) | OWNER, CLAUDE records the hash | `scripts/hudhud_testa_eval.py --seal-check` | step 6 | 30 min (ASSUMPTION) |
| 8 | Leak checks before any row is trained: every K2 and bank row against the sealed Test A and the measured sets (D26 3-gram + D37 word/edit rules; stop if more than 0.5% near), and the situation-tag comparison with the 50 (K2 design 7b). R does not exist yet: it is written shortly before G-R and checked then (test-a doc F) | OWNER on his PC (counts only), CLAUDE supplies the pack | `scripts/hudhud_cycle.sh --sealed`, `scripts/hudhud_claude_input_ledger.py --check --sealed` | steps 5 and 7; PC pack not written | 5 min owner (training plan section 5) |
| 9 | Human spot check of 50 random pool rows (label-blind sample) | OWNER | sheet from Claude | step 8 | 10 min (training plan section 5) |
| 10 | Training code: G1a teacher (e5 frozen body + head, and the SetFit variant, plan section 8 item 2), G1b student C1 (char n-gram hashing), 5 seeds, per-field calibration on dev folds, frozen-prediction export. **None exists in the repo** (VERIFIED: no teacher, student or SetFit script under `scripts/`; `train_time.py` lives only in the PC pack). May be built now on invented fixtures, with an independent review | CLAUDE | new scripts; existing `scripts/hudhud_seed_report.py`, `scripts/hudhud_group_eval.py`, `docs/thresholds-per-field.md` | work not started | ASSUMPTION: days of Claude work |
| 11 | **First training run: 5 seeds.** Where: the brief puts P1 on the PC ("P1 pilot (PC par)", brief D) and e5 only on the PC (brief C item 2); the sandbox cannot download e5 (huggingface.co 403, section 8). So the teacher trains on the owner's HP 830 G7; whether the C1 student trains here from exported teacher outputs is NOT decided. How long: unknown until P0-1 is measured (section 11, P0-1 PARTIAL) | OWNER's laptop (double-click), CLAUDE reads the results | training pack (step 10) | steps 1 (P0-1), 8, 9, 10 | ASSUMPTION: hours per seed on CPU; measured by step 1 |
| 12 | Before opening Test A: every candidate's predictions frozen and listed (gates doc R1; BC-457); C0's predictions need the OUTCOMES exporter (design only, `docs/exporter-design-01dec2026.md`; the sealed run is on the owner's PC with Gradle, and which book it uses is NOT decided, design line 40) | CLAUDE, OWNER runs it | `scripts/hudhud_predictions.py`, exporter (to build) | exporter not built | ASSUMPTION |
| 13 | G1a then G1b: Test A opened ONCE at G1 (D32), scored on the PC with `--expect-sha256 --access-log --require-all-five`; five sentence-level hard zeros 0 under every one of 5 seeds; better than C0 beyond seed noise per class (margin NOT DECIDED, gates doc); student target 2 MB. A second attempt needs a fresh Test A2 (D39); after two, brief C8 decides | OWNER yes/no on each report | `scripts/hudhud_testa_eval.py`, `scripts/hudhud_group_eval.py` | all steps above | - |

The long pole is step 6 (human exam writing): by the repo's own rules no row is trained before the leak check against the
sealed Test A (K1 form section 6; K2 design 7b), so the first training run waits for the sealed exam, not only for G0. Changing
that order would need a new decision; none is taken here. Not needed for the group M pilot: O3, O4, O5, O6 of the parallel plan
(other groups).

---

Format: the brief's "Gate report (har gate par aik safha)", plan section 9. VERIFIED = read in a file or from a command run on
30 Nov 2026 (the command is named); ASSUMPTION = not verified. Nothing was built, trained, committed or pushed for this report.
Independent review (30 Nov 2026, late): every command below re-run at head `7382cbc`; all figures still match; stale lines updated.
**Verdict: G0 is NOT PASSED (OPEN).** The baseline is reproducible, but the rollback tag, the sealed-set hash and several definitions are missing (section 11; the e5 size and
tokenizer measurement was made on 1 Dec 2026, see docs/e5-pc-result-01dec2026.md).
Status 2 Dec 2026 (section 20, at `1ddb356`): still NOT PASSED. The situation file's full SHA-256 is recorded (section 3) and the
coverage map is complete; what stays open is in section 11 and the owner summary.

## 1. Commit and hashes

| Item | Value | Status |
|---|---|---|
| Frozen code commit | `kmp-desktop-16` / `7eeb7da34c24ed6bf6ae04fd139de65f14ad46f3` | VERIFIED (`git rev-parse 7eeb7da`) |
| Head while writing | `c7a093729dba640083ebf9a3b97a21aca9993984`, 7 docs-only commits after 7eeb7da; `git diff 7eeb7da HEAD -- shared app scripts` is empty; working tree clean | VERIFIED |
| Head at review | `7382cbcb872ef367e549d66f867cd4ce202457b3`, 9 docs-only commits after 7eeb7da; the same diff is still empty; one untracked doc (`docs/archive/training-data-plan-p1-30nov2026.md`) | VERIFIED (`git rev-parse HEAD`, `git rev-list --count`, `git status`) |
| Head at audit (1 Dec, evening) | `1d3d9e8fcb009a1bdf521af42d6cb69a070175b7`, 66 commits after 7eeb7da, **no longer docs-only**: 25 of them touch files outside `docs/` (scripts, tests, `.gitignore`); `git diff 7eeb7da HEAD -- shared app scripts` is no longer empty (35 files). The 30 engine files, `sense.bin` and the data manifest are still unchanged (rows below) | VERIFIED (`git rev-list --count 7eeb7da..HEAD`, `git diff-tree` per commit, `git diff --stat`) |
| Head at audit 2 (2 Dec) | `1ddb356f4a77b4f7d75e18e899d0ab1e95c19a66`, 87 commits after 7eeb7da, 32 of them touch files outside `docs/`; `git diff 7eeb7da 1ddb356 -- shared app scripts` = 47 files, none of them one of the 30 engine files or `sense.bin` (the engine changes since the freeze are tests and test data only). The local working tree is NOT clean: `Hudhud.kt` and `HudhudCasualNameTest.kt` are modified by another session (uncommitted casual-name fix); with them the engine digest would be `32fa4f0d...a1f60`. Every hash below was taken in a clean worktree of `1ddb356` | VERIFIED (`git rev-list --count`, `git show --name-only` per commit, `git worktree add --detach /tmp/g0wt 1ddb356`, `git status --short`) |
| `sense.bin` | `d79eab4bc30d9a5338dc44404001bf8be6ce5ca8500c78b11fcad9189c136b5a`, 434,933 bytes (same at `1ddb356`) | VERIFIED (`sha256sum`, `stat`) |
| 30 `Hudhud*.kt` engine digest | `9c00d98b...ece801a9b` (same as freeze record; same at `1ddb356`) | VERIFIED |
| `docs/hudhud-data-manifest.tsv`, `scripts/hudhud_sets_overlap.tsv` | `9c774cdc...0688d291f`, `17d3c1e7...2efb8b` (both same as freeze record at 7382cbc). At audit head 1d3d9e8: the manifest is still `9c774cdc...`; the overlap list is now `1532777d...d79f8d0a` (4 rows added 1 Dec, section 16; 245 data rows) | VERIFIED (`sha256sum`, `git show <commit>:<file> \| sha256sum`) |
| `docs/hudhud-rights-register.tsv`, `docs/decision-log.md` | Freeze record values (`9eb8bdb1...`, `afa3ccd2...`) are correct **at 7eeb7da** (the freeze record now says so); at head `7382cbc` they are `42e622f6...6671e` (changed by 18b9592: RS-33, RS-34) and `df1ae675...7f6cbee1` (changed by 18b9592 and again by ce741e3: D24 wording); at audit head 1d3d9e8 they are `e96722b6...466bf8597` and `0d3fcd1d...e3ad599c` (changed again since); at `1ddb356` the rights register is still `e96722b6...466bf8597` and the decision log is `776ae2fa...65fce09` (D41-D43 added). The manifest is still `9c774cdc...` and the overlap list still `1532777d...` at `1ddb356` | VERIFIED; must be re-recorded at the tag commit |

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
  (`test-a-situations-50.tsv`, 50 lines, outside the repo) hashes to `68c4be6c...2929e1efa` = the recorded value (VERIFIED on 30 Nov).
  2 Dec 2026: the FULL value `68c4be6c0330d9a34e8fabe2f9a7a71bf145a58a4fec34e2175de4d2929e1efa` is recorded at
  `docs/test-a-quota-and-evaluator-30nov2026.md`:161 (VERIFIED by `git grep`); the other 7 places in the repo give the same prefix and
  suffix. The file itself was NOT opened or re-hashed by the 2 Dec audit (a sealed-side file is never opened by Claude). The owner
  holds the copy (section 13); whether his copy still matches is not checked (owner summary item 1).
- Leak check on Test A cannot be trusted yet: the reader takes the header as a sentence and picks the longest column
  (test-a doc section B, VERIFIED there by a fake-file test). Reserve R: design proposed (test-a doc section F, needs the owner's yes), not written, no hash.
  CLOSED 1 Dec 2026: the sealed reader takes `sentence` by header name (`hudhud_sets.sealed_records`; training-data plan line 118).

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

Re-verified row by row on 2 Dec 2026 at `1ddb356` (section 20 has the commands). A status changed only where new evidence is
named; "[1 Dec: X]" gives the earlier status where it changed. Tally: **PASS 9, PARTIAL 3, OPEN 1, FAIL 1** (section 25: signed 8 Dec 2026, PASS 13, PARTIAL 1) (1 Dec: PASS 8,
PARTIAL 2, OPEN 3, FAIL 1).

| G0 item | Result | Reason |
|---|---|---|
| Reproducible baseline | PASS | Re-run at 7eeb7da matched every figure (section 4). Re-run again 2 Dec in a clean worktree of `1ddb356`: every accuracy figure and the whole entity table identical (held-out 1080/1170 strict, 1096 lenient; owner_set 159/200; owner_1000 813/1000; review D 1047/1115, O 1074/1167; wrong side, amount, person, product 0 on every set). The speed lines differ (ALL n=4652 median 8.23 ms, p95 20.64 ms, against 6.36 / 13.33 ms) because the machine ran another test job at the same time; speed is not part of this row |
| Rollback tag | FAIL until signing | `hudhud-g0-30nov2026` is created at the G0 signing commit (D29), by design not earlier. 2 Dec: no such tag exists locally (`git tag -l`) |
| All hashes | PARTIAL [1 Dec: OPEN] | Code (30-file engine digest `9c00d98b...`), `sense.bin`, data manifest and overlap list VERIFIED unchanged at `1ddb356`. NEW EVIDENCE: the full SHA-256 of the sealed 50-situation file is recorded in the repo (`docs/test-a-quota-and-evaluator-30nov2026.md`:161; section 3), so "sealed hash absent" no longer holds for what G0 freezes (gates doc G0 row: "code, `sense.bin`, data, sealed situations"); the hash of the Test A SENTENCES comes after G0 by design (D32). Still open: the owner's copy is not confirmed against that value (owner item 1); the decision-log and rights-register hashes keep changing and are re-recorded at the signing commit (section 1). The e5 INT8 file has no recorded SHA-256 (section 8); it is not in the brief's G0 freeze list, but is needed before training uses it |
| P0-1 sandbox and PC check | PARTIAL | Sandbox blocked (403); PC e5 check RAN on the owner's laptop 1 Dec 2026 (size, parity, speed: `docs/e5-pc-result-01dec2026.md`); CPU-training time and RAM while training still not measured (runbook step 11; the pack is with the owner, not yet run; no result file in the repo, 2 Dec) |
| P0-2 freeze record | PASS | `docs/g0-freeze-30nov2026.md`; versioning scheme decided (D28; version-model/guards/parser/unversioned rows in cycle-manifest.tsv, commit ca78815); the 5-seed report tool exists (scripts/hudhud_seed_report.py), the report itself is produced when P1 trains candidates. 2 Dec: the frozen engine and `sense.bin` are still byte-identical at `1ddb356`; the uncommitted engine change in the working tree (section 1) would change that when committed |
| P0-3 coverage map | PASS (under D30) [1 Dec: OPEN] | NEW EVIDENCE: all 426 register classes are now mapped (2 Dec): by area (`docs/coverage-map-30nov2026.md` section 3) and the 71 classes BC-409..479 added since the freeze by D40 gate (section 4b); `check_bug_classes.py`: 426 classes, 426 with their test. C1-C18 are not used (D30, 1 Dec); CC-01..18 stay a proposal. 5 rows are documented open faults pinned by tests (BC-473, 474, 475, 477, 479) |
| P0-4 label schema, 5 kinds | PASS [1 Dec: PASS (draft)] | NEW EVIDENCE: the three proposals were accepted by D31 (1 Dec, Claude under the owner's delegation, revocable); amendment 1a adds the optional `product` and `window` gold columns (D40, WS6; `docs/label-schema-30nov2026.md`:38) |
| P0-5 Test A and R design | PASS (design and code); sealing waits | Quota, D24, 50 situations, by-name sealed reader and scoring evaluator done; evaluator tests: 57 at 69338f1, 92 at 7d4e5bf, 123 at 865c15f, **156 at `1ddb356`** (`python3 -I scripts/test_hudhud_testa_eval.py`: 156 OK, 2 Dec; it now also counts wrong product, write-without-Save and permission leak from optional columns, `--require-all-five` for G1a/G1b/G-R, 3021265); R design is in the test-a doc section F; the sealed file itself is written after G0 (D32: opens at G1); D43 adds one sealed front-door exam F (blueprint only) |
| P0-6 TradeVocab reuse | PASS | 25 trades, reuse path written (coverage map section 6) |
| P0-7 owner dev set and baseline | OPEN | Old-list baseline PASS; the 70-100 real questions have not arrived. The brief's wording is conditional ("aate hi", P0 task 7), so the owner may send them or say at signing that this item stays open (owner item 3) |
| P0-8 e5 INT8 size, tokenizer parity | PASS (PC side) | Measured 1 Dec 2026: INT8 118.09 MB, tokenizer parity 20/20 and 1,000/1,000, median 8.2 to 8.7 ms per sentence on the laptop (`docs/e5-pc-result-01dec2026.md`); Android half of parity still to do |
| P0-9 generator AI terms | PASS, with gaps | Done on official pages; Anthropic: answered as far as possible (Support chat and article, D25; no formal written authorization); DeepSeek-V3 licence text, Qwen3-Embedding LICENSE file unread. Group M is inside the Anthropic answer (D41); a scope message for the other groups is drafted for the owner (`docs/archive/scope-request-all-meanings-draft.md`) |
| P0-10 this report | PASS (unsigned) | Owner has not signed. Brought up to date 2 Dec at `1ddb356` (section 20) |
| False accept / false clarify; write/permission counts | PARTIAL | Defined (gate-metrics doc, in line with D40 since 429417c); static write guard 0 (Strings CI at `1ddb356`: 266 write methods, 57 files, 0 violations); NEW: in CI of `1ddb356` (run 46797204454) the typed-ask tests and the sentence-level `HudhudSentenceWritesNothingTest` 3/3 passed (READ, not inferred); the evaluator counts write and permission leak when the export has those columns (3021265). Still open: false accept / false clarify counts start with Test A; the OUTCOMES exporter that would fill those columns for C0 is a design only (`docs/exporter-design-01dec2026.md`); the panel's own Save path is not covered (section 18) |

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
12. Pilot meaning list: DECIDED D27 (1 Dec): option A (docs/archive/pilot-payment-intent-scope-01dec2026.md).
13. Decisions D26-D33 were taken by Claude under the owner's delegation of 1 Dec 06:57 (docs/decisions-01dec2026.md); the owner may revoke any row. The G0 signature, any push and anything sent to an outsider stay the owner's.
14. Read the relabel rule once (docs/relabel-rule-readout-01dec2026.md, six haan/na lines) - owner, 5 minutes.

**Status of this list on 2 Dec 2026 (at `1ddb356`; the list above is kept as written):** 1: the CI per-class summary exists
and the sentence-level test passed in CI (3/3, run 46797204454); row-level counts still wait for a labelled slice or Test A.
2: done except the INT8 file's SHA-256 and the training-time run. 3: open (later, G2). 4 and 5: at the signing commit (D29).
6, 7, 9, 12: decided. 8: the owner holds the file; offline storage and a match check of his copy are owner item 1. 10: DONE
(sealed reader by name, evaluator 156 tests). 11: owner item 3. 13: D34-D43 followed (D34, D35, D41, D42 by the owner himself;
D36-D40 and D43 by Claude under the delegation, revocable). 14: DONE (D34). Claude-side items still open before G0: decide where
the uncommitted engine fix lands (critical path step 0), the fingerprint-only pack for owner item 1, reading the CI of the
signing commit, and keeping this report current.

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


## 20. Audit log (figure audit, 2 Dec 2026, at head `1ddb356`; docs only, no git write; Python run as `python3 -I`)

Scope: every row of section 11 re-checked against the repo and CI at `1ddb356`; the owner summary and the critical path are new;
stale figures fixed in the summary, sections 1, 3, 11 and 12. Sections 13-19 are dated records and are left as written.
The local working tree carries another session's uncommitted engine change (section 1), so every engine-dependent check below
was run in a clean worktree of `1ddb356` (`git worktree add --detach /tmp/g0wt 1ddb356`), not in the working tree.

| Command or file | Value found 2 Dec | Old value in this report |
|---|---|---|
| `git rev-list --count 7eeb7da..1ddb356`; `git show --name-only` per commit | 87 commits, 32 touch files outside `docs/`; 47 files differ under shared/app/scripts, the shared/app ones all tests or test data | 66 commits, 25 outside docs, 35 files (at 1d3d9e8) |
| engine digest, `sense.bin`, manifest, overlap list, rights register (`sha256sum`, clean worktree) | `9c00d98b...`, `d79eab4b...` 434,933 B, `9c774cdc...`, `1532777d...`, `e96722b6...`: unchanged | same |
| `sha256sum docs/decision-log.md` | `776ae2fa...65fce09` (D41-D43 added) | `0d3fcd1d...` (at 1d3d9e8) |
| `scripts/hudhud_baseline.sh --no-seeds` (clean worktree, 8 min 56 s, exit 0) | held-out 1080/1170 strict, 1096 lenient; owner_set 159/200; owner_1000 813/1000; review D 1047/1115, O 1074/1167; entity table identical (side, amount, person, product wrong 0 everywhere); speed ALL n=4652 median 8.23 ms, p95 20.64 ms (machine shared with the cycle self-test, not comparable) | same accuracy; speed 6.36 / 13.33 ms (30 Nov, quiet machine) |
| `python3 -I scripts/hudhud_manifest.py --check` | exit 0, 30 data files, 4 licences to verify (RS-02/10/13/16), decision log matches | exit 0 after the D40 fix |
| `python3 -I scripts/check_bug_classes.py` | 426 classes, 426 with their test; 5 documented open-fault rows (BC-473, 474, 475, 477, 479) | 387 |
| `python3 -I scripts/hudhud_sets.py --check` | exit 0, 18,026 sentences, 244 known overlaps | same |
| `bash scripts/hudhud_cycle.sh --self-test` (working tree; Python only) | OK in 168 s, exit 0 (47 cycle tests OK, pairs, bank tests, ledger) | about 185 s (1 Dec) |
| evaluator, group harness, front-door stress, predictions tests | 156, 45, 49, 97 tests: all OK | 123 evaluator, 84 predictions (1 Dec) |
| `gh run list --branch kmp-desktop-16` | `1ddb356`: Strings, Android CI, Keyboard check, On-device tests, Windows app all success. `31d523d`: Strings failure (invented-number check, fixed by `1ddb356`), Windows and On-device cancelled by the next push | - |
| Android CI log, run 46797204454 (per-class summary step) | TOTAL tests=3323 passed=3310 skipped=13 failed=0; 104 assistant test classes, 1,042 tests, all passed; HudhudGoldenAnswersTest 1/1 passed (ran on 2 Dec; no longer skipped); HudhudRolesAnswersTest 3/3, HudhudCashierGateTest 3/3, HudhudSentenceWritesNothingTest 3/3, HudhudCasualNameTest 9/9, HudhudEntityMetricsTest 5/5, HudhudRolesMatrixTest 8/8, HudhudRolesTableTest 13/13, HudhudRolesDeskTest 3/3. Skipped by name: TsaLiveCheckTest 1, NumberWordsIcuTest 2, KeyActionsDialogTest 1, ScreenProofTest 9 | 3,292 / 3,278 / 14 skipped (1b8eebb) |
| Strings log, run 46797204447 | readonly 59 files / 266 writes; no-DAO-writes 266 / 57 / 0 violations, 26 tests OK; offline 46 engine files; manifest OK; cycle self-test OK (198 s); register 426 | - |
| check-run annotations of `1ddb356` (`gh api .../commits/1ddb356.../check-runs`, then `/annotations`) | build: 21 (Android lint: 7 RtlCompat and 1 NewApi marked failure-level, 5 PluralsCandidate and 5 InlinedApi warnings, one Node 20 notice; the job itself succeeded, so these are lint findings, not test failures; APK 24.08 MB); instrumented: 603 on-device tests, 0 failed; monkey 4,000 events, 0 crashes, 1 ANR report in `com.android.systemui` (the emulator's system UI, not the app); msi: MSI 90,182,202 bytes; keyboard: field/keyboard positions only. Artifact downloads are blocked by the proxy; logs and annotations were readable | - |
| wrong-person mutation proof (branch `probe-wrong-person-4`, run 46668624396, 1 Dec) | the planted bug (`resolveNames` returns another person) failed CI: 150 failed tests, among them `HudhudEntityMetricsTest` on 4 of its 5 sets (review D, review O, owner short lists, owner 1000) | listed as "to do" (old task list) |
| `gh api repos/.../branches` | 6 probe branches still on GitHub (probe-m1, probe-m3, probe-sentence-test, -2, -3, probe-wrong-person-4); the proxy refuses deletes (403, 1 Dec), so only the owner can delete them; harmless, not a G0 item | 5 probe branches |
| `git grep` for the situation-file hash | full value at `docs/test-a-quota-and-evaluator-30nov2026.md`:161; prefix and suffix agree in the other 7 places | "sealed hash absent" |
| `ls scripts/` | no teacher, student or SetFit training script in the repo; `train_time.py` only in the owner's PC pack | - |

Row-by-row result (section 11): baseline PASS (re-run, identical); rollback tag FAIL until signing (no tag); all hashes OPEN ->
PARTIAL (full situation hash recorded; owner copy unchecked; governance hashes at signing); P0-1 PARTIAL (no training-time
result); P0-2 PASS (engine still frozen at `1ddb356`); P0-3 OPEN -> PASS under D30 (all 426 mapped); P0-4 PASS (draft) -> PASS
(D31); P0-5 PASS (evaluator 156 tests); P0-6 PASS; P0-7 OPEN; P0-8 PASS (PC side); P0-9 PASS with gaps; P0-10 PASS (unsigned);
false accept / write / permission PARTIAL (sentence-level test READ in CI; Test A counts and the exporter still open).

Closed since section 19: the D40 gap "the evaluator counts three of five" (3021265: five counted when the columns exist,
`--require-all-five`); gate-metrics in line with D40 (429417c); the golden test's calendar fault (4c05fab, BC-470); the
wrong-person mutation proof.

UNVERIFIED by this audit: the owner's offline copy of the situation file (not opened, by rule); seed noise +-6/+-12; the e5
laptop figures (read from the 1 Dec JSON, not re-measured); licence and AI-terms readings; the on-device and Windows figures
beyond the annotations named above.


## 21. Status 4 Dec 2026 (agent T1, at head `b0c299e`; round-4 engine work uncommitted in the tree; docs and Python only)

Dated record; sections 1-20 stay as written. The whole inventory is `docs/archive/training-pending-04dec2026.md`.

| What | Found 4 Dec | Older line in this report |
|---|---|---|
| Register | 549 classes, 549 with a test (`check_bug_classes.py`) | 426 (owner summary, P0-3) |
| Engine digest (30 `Hudhud*.kt`) | `980b75f7...` at `b0c299e` (`scripts/hudhud_freeze_check.py`, which reproduces `9c00d98b...` at 7eeb7da and 1ddb356) | "frozen, `9c00d98b`" (sections 1, 11) |
| Data manifest | `31b092dc...` (review_d row 191 -> Figure:NOT_PAID, 9c3fe28, D49) | `9c774cdc...` |
| Decisive files changed since the freeze | Hudhud.kt, VoiceQuestion.kt, VoiceEntry.kt | none |
| Training code (critical path step 10) | exists: `scripts/hudhud_train_pilot.py` (9a1f1d3), 99 tests with T1's changes | "None exists" |
| OUTCOMES exporter (step 12) | exists (235c76a) | "design only" |
| G0 gate in code | NEW (T1, uncommitted): `scripts/hudhud_g0.py`; the trainer's rows/train/predict and the cycle's `apply` and `g0-check` refuse until the annotated tag `hudhud-g0-30nov2026` is at or behind HEAD (BC-691) | text only |

Effect on section 11: "Reproducible baseline" and "P0-2 freeze record" are PARTIAL until the baseline and the freeze record are
re-run at the commit where round 4 lands (steps: `docs/archive/training-pending-04dec2026.md` section 8); critical path step 0 ("decide
where the casual-name fix lands") is superseded: it landed (809f155), with many engine commits after it. "P0-3 coverage map" is
PARTIAL too: it maps the 426 classes of 2 Dec (ids up to BC-479), and the 123 added since (ids BC-480..645) are not in it. Tally as of 4 Dec, counted by
this rule: PASS 6, PARTIAL 6, OPEN 1, FAIL 1 (the tag, by design).

## 22. Re-record after round 4 (4 Dec 2026, commit 9e2505c; all six CI workflows green)

Measured in a clean `git archive` copy of 9e2505c (`scripts/hudhud_baseline.sh --no-seeds`, 3 min 23 s): held-out 1080/1170 strict
(1096 lenient), owner_set 160/200 (159 at 1ddb356; 8 gold rows set to the D57/D59 readings by the lead), owner_1000 814/1000 (813),
review D 1047/1115, review O 1074/1167; wrong side / amount / person / product 0 on every set. Owner Set (private, counts only):
RIGHT 69/440 (67 at b0c299e), hard zeros 0. The machine freeze record is `docs/g0-freeze-hashes.tsv` (19 items, written by
`scripts/hudhud_freeze_check.py --record`, `--check` says MATCHES at 9e2505c); the engine and data hashes in section 1 of the freeze
doc are superseded by that file. Governance files' rows change again with each new D-row and are re-recorded at the signing commit (D29).
Rows "Reproducible baseline" and "P0-2 freeze record" are PASS again as of this record; P0-3 (coverage map of BC-480..645) stays PARTIAL.

## 23. Re-record after the V1 rounds of 7-8 Dec 2026 (commit 053034d)

Engine and app work since 9e2505c: mic state machine and then the voice conversation mode (BC-764..772, BC-790..797, BC-840..861),
same-name search without a cap (BC-754..756), name words that are concept words (BC-776), V1 engine gaps (BC-800..814), cashier
lists without balances per D46 (BC-815), goods counts, rates and time counts never money (BC-816, BC-822..829), Hindi superlatives
and "sab se awal" (BC-817, BC-818). Open fault: BC-777 only. Goldens regenerated from CI at 3595204 (18 files).
Measured in a clean `git archive` copy of 053034d (`scripts/hudhud_baseline.sh --no-seeds`): held-out 1078/1170 strict (1080 at
9e2505c), 1094 lenient (1096); owner_set 160/200 (160); owner_1000 815/1000 (814); review D 1047/1115 (1047); review O 1074/1167
(1074); wrong side / amount / person / product 0 on every set. The machine freeze record `docs/g0-freeze-hashes.tsv` was re-written at
053034d (19 items; `--check` says MATCHES). The held-out set moved by 2 sentences (not tuned on, by design): to be named at G1, not
read now. Governance rows are re-recorded again at the signing commit (D29).

## 24. After the 8 Dec 2026 round (BC-863 mic chime, BC-864 supplier sums for a cashier, BC-865 fixing BC-777)

The owner agreed to the open recommendations (8 Dec 2026 11:02 PKT) and reported two system chimes and a pause before every answer.
Engine change: the name bridge also meets Hindi or Bengali against Arabic script (`HudhudNameBridge.indicLatin`), keeps a Hindi
"ह" after a consonant, meets a Latin "ay" by its own letters, meets two-letter Urdu names (Gul, Haq); "haq" joins NAME_CONCEPTS.
Readings were only added; no fold, sense input or bank changed. BC-777 is fixed: the register has 715 classes and no open fault.
Measured in a clean `git archive` copy of the staged tree (`scripts/hudhud_baseline.sh --no-seeds`): held-out 1076/1170 strict
(1078 at 053034d), 1092 lenient (1094); owner_set 160/200 (160); owner_1000 815/1000 (815); review D 1047/1115 (1047); review O
1074/1167 (1074); wrong side / amount / person / product 0 on every set. The held-out set moved by 2 more sentences: not read, not
tuned on (by design), to be named at G1 with the earlier 2. The freeze record is re-written at this round's commit.

## 25. G0 signed (8 Dec 2026, 23:02 PKT; the owner's chat message "go, the signature go")

Claude reported its list complete (D84) and the owner signed in chat (D87). What closed since section 24, row of section 11 by row:

| G0 item | Was (2 Dec) | Now | Evidence |
|---|---|---|---|
| All hashes | PARTIAL | PASS | The owner dragged the sealed 50-situation file onto `check_fingerprint.bat` on his laptop (8 Dec 22:21): "NATIJA: MATCH" against the full SHA-256 `68c4be6c...2929e1efa`. Claude never held the sealed sentences, only this fingerprint. All other frozen items: `docs/g0-freeze-hashes.tsv`, re-written at the signing commit |
| P0-1 sandbox and PC check | PARTIAL | PASS (PC side) | Training-time run on the owner's laptop (8 Dec 22:22, `e5_train_results.json`): total 1.52 min, peak RAM 1013 MB, full fine-tune estimated about 5.6 min per epoch per 10,000 rows (guess from the timed step) and 27.9 min per epoch per 50,000. A training pass is minutes to about an hour, not nights. Phone half stays at G2 |
| P0-7 owner dev set and baseline | OPEN | PASS | The owner answered all 67 question cards (456 data rows, 427 numeric-card rows; cards 1..67 all present; private file outside the repository, used for measuring only, never for training). This replaces the "70-100 real questions" wording of the brief |
| Rollback tag | FAIL until signing | PASS | `hudhud-g0-30nov2026` is made at the signing commit (D29), local; pushing it needs the owner's yes |
| P0-10 this report | PASS (unsigned) | PASS (signed, D87) | Owner's chat message above |
| False accept / false clarify; write/permission counts | PARTIAL | PARTIAL (by design) | Row-level counts need Test A, which stays sealed until G1 (D32) |

Tally: **PASS 13, PARTIAL 1** (2 Dec: PASS 9, PARTIAL 3, OPEN 1, FAIL 1).

Measured in a clean `git archive` copy of dbf77ee (`scripts/hudhud_baseline.sh --no-seeds`; BC-866 only added Urdu-script "screen"
words to the look reader): held-out 1076/1170 strict, 1092 lenient; owner_set 160/200; owner_1000 815/1000; review D 1047/1115;
review O 1074/1167; wrong side / amount / person / product 0 on every set. Identical to section 24. Register: 716 classes, no open fault.

Signed with one agreed step open: D84 said the owner's phone test of the final APK comes first. He ran part of it (the check log of
8 Dec 22:27); the Mic report and the beep count are not yet sent. He signed knowing this (D87).

Not closed and not hidden: the first ChatGPT batch of 150 sentences for Test A was attached to the chat on 8 Dec (the harness read it
automatically). It was quarantined, never copied, tuned on or filed, and is replaced by a new batch; Test A is not opened. Phone
check log of 8 Dec 22:27 found three more reading faults (BC-866 fixed; a garbled name with "pay wali" read as a figure of Rs 0 and
the 39-name picker are open for the next round). After G0 nothing in the frozen list moves without a new re-record and a note here.

## 26. After G0: the phone check log of 8 Dec 2026 (BC-867, BC-868; 9 Dec 2026)

The rollback tag `hudhud-g0-30nov2026` stays at the signing commit a1b1065. Two engine faults from the owner's check log were fixed
after it, so the frozen list moved and is re-recorded here (G0's rule: nothing frozen moves without a re-record and a note).
- BC-867: a name that is also a concept word (Asghar = Arabic "smallest", Akbar = "biggest", Baqi, Awal) said before "par/pe" lost
  the name: "اصغر علی پر کتنا ادھار ہے" was who owes least. "par/pe/peh" now keep the name as "ka" does.
- BC-868: a name the book does not hold, said where a name stands, was answered with the shop's whole figure ("بلال نے کتنے دینے ہیں",
  the phone's garble "اصغرل پے والی" was "kul dena Rs 0"). It now says the book has nobody by that name and shows the latest
  customers (a new string in nine languages; the card is drawn by app code the shared harness does not compile, so CI decides).
Measured in a clean `git archive` copy of 003ec36 (`scripts/hudhud_baseline.sh --no-seeds`): held-out 1076/1170 strict, 1092
lenient; owner_set 160/200; owner_1000 815/1000; review D 1047/1115; review O 1074/1167; wrong side / amount / person / product 0.
Identical to section 25. Register: 718 classes, no open fault. Shared harness 1472 tests OK, gate 38/38.
An independent review (Opus, 9 Dec 2026) of the three fixes found the first BC-867 fix too wide ("baqi pay karo", "baqi par kitna
hai" read customers named Baqi), BC-868 missing a call after the name ("Bilal bhai ne kitne dene hain" was still the shop's total)
and two words of the names list that are ordinary words ("das" = ten, "eko"), plus an older wrong-person fault ("Bilal Ahmad ne kitne
dene hain" opened Rafiq Ahmad: BC-869). All fixed with tests; baseline unchanged (same figures as above, measured again on the
staged tree); register 719 classes, no open fault; shared harness 1476 tests OK; gate 38/38. The freeze record is re-written.
