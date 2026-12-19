# G0 freeze record (30 Nov 2026)

The exact baseline a later retrain is compared against. It only adds what the manifest does not cover; it never copies
manifest rows. The manifest's 30 rows (`sense.bin` is one of them: SHA-256 `d79eab4b...c136b5a`, 434,933 bytes) are in
`docs/hudhud-data-manifest.tsv`; the recipe, seeds and ensembles are in `docs/hudhud-training-cycle.md`.

## 1. Commit and record hashes

| Item | Value |
|---|---|
| Branch / commit | `kmp-desktop-16` / `7eeb7da34c24ed6bf6ae04fd139de65f14ad46f3` (the freeze file itself is added after this commit) |
| `docs/hudhud-data-manifest.tsv` | `9c774cdce59779c56cbe59d03d919787a4a9376f94dbafdb48b7ad90688d291f` |
| `docs/hudhud-rights-register.tsv` | `9eb8bdb1fcdcb9bf4eae3a681d54d512857e4df2211e830926d1dd671556b955` (at 7eeb7da; this file changed after it by the D24 commits, so re-record with the section 5 command when G0 is signed) |
| `docs/decision-log.md` | `afa3ccd202aaa7dde0cb1d16f8ac194f3a11fe19f915e6875e76dd40e970a661` (at 7eeb7da; this file changed after it by the D24 commits, so re-record with the section 5 command when G0 is signed) |
| `scripts/hudhud_sets_overlap.tsv` (leak list, not in the manifest) | `17d3c1e77efcbf7fc75f4b48abd8a3317f121dc1e0b89b2b531279310b2efb8b` |
| All 30 `Hudhud*.kt` engine files, digest of their hash list | `9c00d98b4d3fbdff44da5e81431155c489288e69cd914a80dced963ece801a9b` |

## 2. Files that decide money side, amount, person and ACCEPT/CLARIFY

Dir `D` = `shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/`.

| File (under D) | SHA-256 | Why it is here; values in code |
|---|---|---|
| `Hudhud.kt` | `e92e0841ef99e9f52021a1e598a2a996ae9f6b0bfadc851c5869f01d6658812a` | `decide` (line 1859): when the sense may turn the rules' reading, including the side guards. `SENSE_SURE` 0.60 (1749), `SENSE_MAYBE` 0.30 (1751), `SENSE_OVERRULE` 0.95 (1757), `SENSE_FIRM_TURN` 0.99 (1763), `SENSE_CERTAIN` 0.92 (1765), `OWN_PAGE_SENSE` 0.80 (1733), `TIE_MARGIN` 0.05 (2102) |
| `HudhudSense.kt` | `e44ad4700ac748ff98f7f35797bec9f95c3e9a2be1a72a104efd08554b9a683e` | The certainty every threshold above compares: `TEMPERATURE` 0.1 (64), `EPOCHS` 12 (59), `MIN_DF` 3 (57) |
| `VoiceQuestion.kt` | `a778ff9c0f25ad6d359d32f4fcfd54862b159b09a3f935dcdd580434223d9f12` | Reads the money side from words (`payableAsked`, `payableSaid`, `sideSaid`, `shopWillPay`); `decide` never lets the sense turn these. No numeric threshold |
| `VoiceEntry.kt` | `1a02f74b6b1775a5c1fe8745359f9c1e81472e19607eb97c0f6481c3937b8fd2` | Reads the amount and the direction of a spoken entry; `AMOUNT_IS_EVERYTHING` 100.0 (527) is a score weight |
| `HudhudBareAmount.kt` | `f75824b8e651f4a434137a5738874c5cd901d2bf983defc11f1780e1c475a110` | An amount with no side or person is asked back (D15); `MAX_WORDS` 4 (49) |
| `HudhudNameBridge.kt` | `8976ef51825c9d38b30ec3243943e3f2f7844e441f4465059d8872c9aa719e49` | Matches a person or product across scripts; `MIN_LETTERS` 3 (39) |
| `HudhudCertainty.kt` | `09eccb9b7c27234e8fb3fd0dceaef336cfe9d8d12188821e0cf08435bed7ea0f` | Marks meaning, person, amount and side as SURE/ASKED/MISSING (amount is SURE only if greater than 0, line 113). Adapter only |
| `HudhudCoordinator.kt` | `85f3e3981407024d76d5f50d334e6c1707b9432bae2c5a012bd1818902480897` | `decide` (line 90) assigns ACCEPT/CLARIFY/SAFE_GUESS/REFUSE by rule, not by a number; REFUSE covers "a figure the role may not see" (line 19) |
| `AnswerGate.kt` | `1885a7c7bf20cf3ca0de0bc40a7773e3c8b159c8d314e6a067dd9e31d0f81f8b` | The one door every answer asks "who may see this?" through (its header comment): the permission-leak hard-zero gate |
| `Access.kt` | `7c6e4a8d15ca769fbce5e5d22a18bc44724faab138ea424a872c68620a64a2b7` | The role/access state that door reads (cashier under counter mode vs owner) |
| `HudhudMind.kt` | `e66bc1bfdb2062cc9904d448cddf638318dc4f7b0cddbc8e1ff72e79e5d019ee` | Holds the PAYMENT and CREDIT concepts (lines 36, 130, 147) the money side is read from |
| `Digits.kt` | `56c5b2099db8f05bf2668397d6c7fef2b53a007c9218b8d482547fc328d9b542` | `Digits.toLatin` turns every script's digits into 0-9 before the amount and date are read (`VoiceQuestion.kt:588, 615, 708`) |

Left out on purpose: `HudhudAdviceRules.kt` (advice figures, its own comment says no threshold of its own); `Money.kt` (helper only).
The 30-file engine digest in section 1 also covers every `Hudhud*.kt`, but `AnswerGate.kt`, `Access.kt` and `Digits.kt` do
not start with `Hudhud`, so their hashes in this table are the only record of them besides the commit itself.

## 3. Seeds, ensembles, recipe, prune

| Setting | Value | Where |
|---|---|---|
| Base seed | 313 | `HudhudSense.kt:62` |
| Shipped seeds | 313..327 (15) | `HudhudSense.kt:175`; `docs/hudhud-recipe-25nov2026.md:109` |
| Prune | 200 (of 32,767) | `HudhudSense.kt:178` |
| Recipe | recipe 2 (default of `scripts/gen_hudhud_bank.py`), K=15; bank 13,374 lines, held-out 1,170 | `docs/hudhud-recipe-25nov2026.md:109` |
| Other ensembles for comparison | 1000.., 2000.. (15 seeds each) | `docs/hudhud-training-cycle.md:13,54` |

## 4. Baseline figures to compare against

**These are the figures of THIS commit (the 26 Nov build, `sense.bin` unchanged since 25 Nov).** The 25 Nov baseline doc
(1081/1097, owner_1000 812, review D 1046, wrong side 0/1/3/0/0) describes an older build and is NOT the baseline here;
the recipe doc's 811 is older still. `scripts/hudhud_baseline.sh --no-seeds` was re-run at 7eeb7da on 30 Nov 2026 (exit 0, 1 m 25 s, `sense.bin` sha256 d79eab4b...c136b5a) and every figure below matched exactly except the speed figures (timing varies with the machine and its load); the full output is kept outside the repo and the run is repeatable with the same command (VERIFIED by a helper run in a git-archive copy).

| Figure | Value at 7eeb7da | Source |
|---|---|---|
| Held-out strict / lenient (dev, not accuracy) | 1,080 / 1,096 of 1,170 | `docs/archive/handover-29nov2026.md:60` |
| Owner lists (dev, not accuracy) | owner_set 159/200; owner_1000 813/1000; the tests' floors are the same numbers (`SHORT_FLOOR` 159, `THOUSAND_FLOOR` 813) | handover `:58-59`; `HudhudOwnerSetTest.kt:66-67` |
| Review D / O (regression, rows held) | 1,047 and 1,074 | handover `:61-62` |
| Wrong side | 0 in held-out, owner_set, owner_1000, review D and review O; the test floors are all `0 to 0`. "0 in these sets", never "never wrong" | handover `:63`; `HudhudEntityMetricsTest.kt:299-313` |
| Wrong amount | 0 where amounts are labelled (held-out, review D, review O). owner_set and owner_1000 carry no amount labels ("-"), so nothing is measured there | `HudhudEntityMetricsTest.kt` floors; baseline-25nov `:62-66` (label columns) |
| Median read, held-out | 6.1 ms (quiet machine, not a phone). Re-measured 30 Nov at 7eeb7da on the 2-core runner: held-out 6.84 ms, all sets 6.36 ms (n=4,652) | handover `:64`; RESULT.md line 16 (outside the repo) |
| Seed noise | about +-6 held-out, +-12 owner lists | `hudhud-baseline-24nov2026.md:117` |
| Sense alone, out of fold, 13,374 rows | 87.1% right, ECE 0.0544 | `hudhud-calibration-25nov2026.md` section 1 |
| Speed, 2-core Linux runner, 25 Nov build, not a phone (older; for reference only) | median 4.93 ms, p95 9.92 ms, max 120.8 ms (4,652 questions) | baseline-25nov, reading-speed table |

## 5. Regenerate every hash

```sh
cd <repo root>   # branch kmp-desktop-16. Run from the repo root: the engine digest below includes the path prefix.
                 # Use LF line endings (git config core.autocrlf false): a CRLF checkout changes every hash.
git rev-parse HEAD
sha256sum docs/hudhud-data-manifest.tsv docs/hudhud-rights-register.tsv docs/decision-log.md scripts/hudhud_sets_overlap.tsv
D=shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data
sha256sum $D/{Hudhud,HudhudSense,VoiceQuestion,VoiceEntry,HudhudBareAmount,HudhudNameBridge,HudhudCertainty,HudhudCoordinator,HudhudMind,AnswerGate,Access,Digits}.kt
ls $D/Hudhud*.kt | xargs sha256sum | sha256sum      # engine digest (30 files)
python3 -I scripts/hudhud_manifest.py --check         # the manifest's 30 rows (sense.bin is one)
python3 -I scripts/hudhud_sets.py --check             # leak gate: 244 known overlaps, 18,026 sentences
```

## 6. What G0 still lacks

| Checklist item | Gap |
|---|---|
| Dataset hashes and leak status | Done by the manifest and the leak gate. Missing: the Test A hash (Test A replaced the sealed set v2 of D18, D24; the file is kept outside the repo, D12; its SHA-256 goes in the decision log when it is sealed, and it opens once at G1, D32; plan Marhala 3 due 4-20 Dec) |
| Baseline vs candidate | No candidate exists yet, so nothing to compare. The baseline figures in section 4 were re-measured at 7eeb7da on 30 Nov 2026 with `scripts/hudhud_baseline.sh --no-seeds` and match the 29 Nov handover exactly. Only the candidate side is missing |
| Versions and seeds (brief item 11) | Done in tooling 1 Dec 2026: model, guards and parser are three versioned parts (D28; `docs/hudhud-version-parts.tsv`, `scripts/hudhud_version_parts.py --check` OK, 47 files in 4 groups); the 5-seed mean-and-worst tool exists (`scripts/hudhud_seed_report.py`). Missing: a 5-seed report (no candidate has been trained) and thresholds derived from a calibration table (the section 2 thresholds are fixed constants) |
| Hard-zero baselines (gate G0, D30) | Static counts 0 (`check_hudhud_readonly.py`: 59 files, 266 DAO writes; `check_hudhud_no_dao_writes.py`: 57 files, 0 violations). Dynamic write-without-Save and permission-leak tests exist and passed in CI (HudhudRolesAnswersTest 3/3, HudhudCashierGateTest 3/3; sentence-level `HudhudSentenceWritesNothingTest` 3/3, BC-425; G0 report sections 17-18). Missing: a count on Test A sentences (after G1); the panel's real save path is not covered |
| Critical error counts | Shipped counts exist (section 4), but on dev data only; no sealed-set count, so "0 in 500" cannot be said |
| False accept / false clarify | Defined (`docs/gate-metrics-30nov2026.md` section 2) and countable by `scripts/hudhud_testa_eval.py` on Test A; no dev row carries an ambiguity label, so no count exists yet |
| Size and speed | Size is known (434,933 bytes). No phone p50/p95/p99 (only median/p95/max on a runner), no start time, no RAM (model card template still has [[MEASURED]] blanks) |
| Licence and privacy | `hudhud_manifest.py --check` reports 4 used sources whose licence a person must still verify: RS-02, RS-10, RS-13, RS-16. D33: the four do not block G0 (RS-02 answered by D25; RS-10, RS-13, RS-16 are not training sources). A written privacy review exists since 1 Dec 2026 (`docs/hudhud-training-data-privacy-review-01dec2026.md`) |
| Open risks | sd/bn/fa/ar have no native-speaker read (D17 "beta"); network-call test during a text answer does not exist yet (plan hard-zero table) |

## 7. Suggested rollback tag (not created)

`hudhud-g0-30nov2026`. Decided in D29 (1 Dec 2026): created at the commit where the owner signs G0 (not on the commit that holds this file), as a local annotated tag; pushing it needs his yes; at the same time the dataset manifest, cycle manifest, `sense.bin` SHA-256, training configuration and the signed G0 record are copied to a folder outside the repository. `git tag` lists no such tag on 1 Dec 2026.

## 8. The machine record (4 Dec 2026, agent T1)

`scripts/hudhud_freeze_check.py` writes the 19 frozen items of sections 1-2 (and sense.bin) to a TSV and checks a commit or the
working tree against it (exit 0 MATCHES, 1 DIFFERS naming each path, 2 refused). It reads a commit from git's own objects, so
another session's uncommitted edit cannot make it pass or fail. VERIFIED 4 Dec: `--record ... --at 7eeb7da` gives every value
of sections 1-2 above (engine digest `9c00d98b...`, the twelve files, the four record files); at `b0c299e` 8 items differ
(engine digest `980b75f7...`, Hudhud.kt, VoiceQuestion.kt, VoiceEntry.kt, the data manifest, the rights register, the decision
log, the overlap list). The tables above therefore describe 7eeb7da only. The re-record steps at the round-4 commit and at the
signing commit are in `docs/archive/training-pending-04dec2026.md` section 8; the record file will be `docs/g0-freeze-hashes.tsv`.

    python3 -I scripts/hudhud_freeze_check.py --record /tmp/g0-freeze-hashes.tsv --at <commit>   # never overwrites
    python3 -I scripts/hudhud_freeze_check.py --check docs/g0-freeze-hashes.tsv [--at <commit> | --worktree]
