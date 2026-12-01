# Versioning of model, guards and parser, and the seed report (brief Section C item 11), 30 Nov 2026

DECIDED as D28 (1 Dec 2026; written 30 Nov as a proposal). Tooling built 1 Dec 2026: `scripts/hudhud_version_parts.py`, `docs/hudhud-version-parts.tsv`, the `version-*` rows of `cycle-manifest.tsv` (commit ca78815) and `scripts/hudhud_seed_report.py`. Closes the "versions and seeds" gap of `docs/g0-freeze-30nov2026.md` section 6 ("What G0 still lacks"); the sections below keep the 30 Nov reading except where a "Status 1 Dec" note says otherwise.
Brief item 11: model, guards and parser carry separate versions; every retrain runs the full regression (dev lists, hard-negative set, guard tests);
5 seeds, report mean and worst; thresholds from calibration on validation, not a fixed 0.65.

## 1. What exists today (VERIFIED, read 1 Dec 2026)
- The model file has a header: a magic number and `VERSION = 1` (`HudhudSense.kt:292-323`; a file of another version is refused). This is the file-format version, not a
  record of which data or recipe made the file. The file's identity today is its SHA-256 (`sense.bin` d79eab4b...c136b5a, 434,933 bytes; freeze record).
- Status 1 Dec: guards and the parser still carry no version number in their own files; their ids are the hashes of section 2 (`python3 -I scripts/hudhud_version_parts.py`). They are plain Kotlin files in the same shared folder (30 `Hudhud*.kt` files plus `VoiceEntry.kt`,
  `VoiceLanguage.kt`, `VoiceQuestion.kt`); the phone and desktop modules hold more guard code (the readonly guard checks 59 files).
- Seeds: the shipped recipe is a 15-seed ensemble (313..327), compared under two other 15-seed ensembles (1000.., 2000..) (freeze record section 3). The 5-seed mean-and-worst tool exists (`scripts/hudhud_seed_report.py`); no report exists because no candidate has been trained.

## 2. Scheme (proposed 30 Nov; decided D28, 1 Dec 2026)
| Part | Version id | Where recorded |
|---|---|---|
| Model | file-format version (kept) + SHA-256 of the file + recipe id + seed list | run record `cycle-manifest.tsv` (already lists commit, recipe, seeds, hashes; `docs/hudhud-training-cycle.md:116`) |
| Guards | SHA-256 over the sorted file paths and their bytes (`scripts/hudhud_version_parts.py`; a rename changes the id too; decided 1 Dec 2026, replaces "sorted SHA-256s"), plus the test-class list that passed | run record `cycle-manifest.tsv`, rows `version-guards`, `version-model`, `version-parser`, `version-unversioned` (item, "N files", sha256) |
| Parser | the same method over the parser files | same run record, row `version-parser` |
A change to one part must re-run the full regression of the other two (a model that passes against old guards is not a pass against new ones).
- **Which file belongs to which part is NOT guessed here.** Done 1 Dec 2026: the code was read once and the list file `docs/hudhud-version-parts.tsv` (path, part) written; `scripts/hudhud_version_parts.py --check` (not `hudhud_manifest.py`) fails when a new `Hudhud*.kt` / `Voice*.kt` / `Answer*.kt` / `StrictWords*.kt` file is in no part (47 files in 4 groups, exit 0).
- **Seeds for student candidates (brief):** 5 seeds, report mean AND worst on held-out, owner lists and the hard-negative set; hard-zero counts must be 0 under EVERY seed, not on the mean.
  The shipped C0 keeps its 15-seed ensemble (an ensemble is one model, not five candidates); the gate report names which of the two a figure belongs to.
- **Thresholds:** read from the calibration table on a validation split (`docs/hudhud-calibration-25nov2026.md`, `scripts/hudhud_calib_folds.py`), not constants; a threshold change is a new model version.

## 3. Rollback
The rollback tag `hudhud-g0-30nov2026` (suggested, not created) names the commit whose model, guards and parser are the baseline; the version ids above let a later run say
exactly which of the three changed. Creating the tag is the owner's decision at G0 signing.

## 4. Next (P1, no owner action)
Status 1 Dec 2026: the list file is written, the `version-*` rows are in the run record, and the 5-seed report tool exists. Still to do: call the 5-seed report from the cycle's output when the first candidate is trained.
