# Versioning of model, guards and parser, and the seed report (brief Section C item 11), 30 Nov 2026

PROPOSAL, docs only, no code changed. Closes the "versions and seeds (C11)" gap of `docs/g0-freeze-30nov2026.md` section 7.
Brief item 11: model, guards and parser carry separate versions; every retrain runs the full regression (dev lists, hard-negative set, guard tests);
5 seeds, report mean and worst; thresholds from calibration on validation, not a fixed 0.65.

## 1. What exists today (VERIFIED, read 1 Dec 2026)
- The model file has a header: a magic number and `VERSION = 1` (`HudhudSense.kt:292-323`; a file of another version is refused). This is the file-format version, not a
  record of which data or recipe made the file. The file's identity today is its SHA-256 (`sense.bin` d79eab4b...c136b5a, 434,933 bytes; freeze record).
- Guards and the parser carry no version. They are plain Kotlin files in the same shared folder (30 `Hudhud*.kt` files plus `VoiceEntry.kt`,
  `VoiceLanguage.kt`, `VoiceQuestion.kt`); the phone and desktop modules hold more guard code (the readonly guard checks 59 files).
- Seeds: the shipped recipe is a 15-seed ensemble (313..327), compared under two other 15-seed ensembles (1000.., 2000..) (freeze record section 3). No 5-seed mean-and-worst report exists.

## 2. Proposed scheme
| Part | Version id | Where recorded |
|---|---|---|
| Model | file-format version (kept) + SHA-256 of the file + recipe id + seed list | run record `cycle-manifest.tsv` (already lists commit, recipe, seeds, hashes; `docs/hudhud-training-cycle.md:116`) |
| Guards | SHA-256 over the sorted file paths and their bytes (`scripts/hudhud_version_parts.py`; a rename changes the id too; decided 1 Dec 2026, replaces "sorted SHA-256s"), plus the test-class list that passed | run record `cycle-manifest.tsv`, rows `version-guards`, `version-model`, `version-parser`, `version-unversioned` (item, "N files", sha256) |
| Parser | the same method over the parser files | same run record, row `version-parser` |
A change to one part must re-run the full regression of the other two (a model that passes against old guards is not a pass against new ones).
- **Which file belongs to which part is NOT guessed here.** In P1 it is fixed by reading the code once and writing a list file (`docs/hudhud-version-parts.tsv`: path, part);
  the manifest check then fails when a new `Hudhud*.kt` file is in no part.
- **Seeds for student candidates (brief):** 5 seeds, report mean AND worst on held-out, owner lists and the hard-negative set; hard-zero counts must be 0 under EVERY seed, not on the mean.
  The shipped C0 keeps its 15-seed ensemble (an ensemble is one model, not five candidates); the gate report names which of the two a figure belongs to.
- **Thresholds:** read from the calibration table on a validation split (`docs/hudhud-calibration-25nov2026.md`, `scripts/hudhud_calib_folds.py`), not constants; a threshold change is a new model version.

## 3. Rollback
The rollback tag `hudhud-g0-30nov2026` (suggested, not created) names the commit whose model, guards and parser are the baseline; the version ids above let a later run say
exactly which of the three changed. Creating the tag is the owner's decision at G0 signing.

## 4. Next (P1, no owner action)
Write `docs/hudhud-version-parts.tsv`, add the two columns to the run record, and add the 5-seed report to the cycle's output; each is a small code or doc change reviewed before use.
