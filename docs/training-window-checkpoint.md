# Training window checkpoint (plan: docs/training-window-plan-14dec2026.md section 8)

Branch `train-window`, base `origin/kmp-desktop-16` = 30609c2b (engine incl. BC-1137 fix). Worktree /tmp/wt-tw. build/ is git-ignored; files below are in /tmp/wt-tw/build/tw/.

## CHECKPOINT 0 (15 Dec 2026) - step 0 done; one figure differs (see DIFFERENCES)

Done: worktree, g0-check, self-test, hashes, baseline, seed-side, dialogue, sweep base. Not done: the owner message (Opus, step 0), no tag created.
Next: owner message (O1-O4), then step 1 (probe P). Any figure marked DIFFERS is reported to the integrator before step 1.

| Fact | Expected | Measured | File |
|---|---|---|---|
| g0-check | NOT SIGNED | NOT SIGNED (tag hudhud-g0-30nov2026 not in checkout; no tag made) | g0.txt |
| self-test | OK | OK (273 s); ledger line says "0 rows" (plan part 2 said 1 data row) | selftest.txt |
| held-out | 1118/1170 | 1118/1170 (lenient 1133) | baseline-base.md |
| owner_set | 160/200 | 160/200 | baseline-base.md |
| owner_1000 | 816/1000 | 816/1000 | baseline-base.md |
| review_d | 1047 | 1047 of 1115 (all 1047 OK rows held) | baseline-base.md |
| review_o | 1074 | 1074 of 1167 (all 1074 OK rows held) | baseline-base.md |
| wrong side/amount/person/product | 0 | 0 in every set | baseline-base.md |
| seed side, 717 gold-side rows | 6 of 15 seeds, 7 hits on 3 rows | 5 of 15 seeds (313,316,317,318,324), 6 hits on 3 rows: row 108 x4 (313,316,318,324), row 251 x1 (317), row 309 x1 (316); ensemble 0 | seedside-base.txt |
| dialogue | 94 scenarios, 246/246, wrong money 0 | 94 scenarios, 246/246, task 94/94, wrong money 0 | dialogue-base.md |
| sweep base | 10,266 lines | 10,266 lines | sweep-base.txt |

DIFFERENCES (recorded, nothing fixed): (1) seed-side headline "6 of 15 seeds, 7 hits" in plan part 2 does not match the plan's own breakdown (4+1+1 = 6 hits on 5 seeds); the measured result equals the breakdown exactly, same 3 rows, same seeds. (2) additions ledger prints "0 rows" vs plan "1 data row". (3) scripts/hudhud_cycle.sh is mode 100644 in git (not executable); run as `bash scripts/hudhud_cycle.sh`.

Sweep (section 8 runner): compiled engine + HudhudModelTest.kt + Probe2.kt (work dir build/tw/sweepwork), book "Kamran,Saleem Raza,Ali,Tahir,Aslam", corpus scripts/experiments/review_sweep/corpus.txt.

SHA-256 of the output files:
- 939516a9c36a76717ed660a305fbcff93d0050af5d58b426081c7d1b507b68de hashes-base.txt (sense.bin d79eab4bc30d9a5338dc44404001bf8be6ce5ca8500c78b11fcad9189c136b5a)
- 2fa61af2979f36f16cc8945a7a05ce33a9a1da4c3271c4c9c50e3c8b95cdc77a baseline-base.md
- 9600fb220c1ba684249c9f21b2913aece73a105c266451b5ddc0c4c8125d7943 seedside-base.txt
- 7b97c29503b3d5f5370042422e90b1509d849a030d9aa60e4bbd031a634c34be dialogue-base.md
- 6f0c5afddd12d24ef2df122bcbc6a9eeece68922eb6d8774092230d45aabb51b sweep-base.txt

- Step 1: probe P written (Sonnet, from glosses only): 231 rows (126 positive in 21 cells x6, 105 negative in 35 neighbour cells x3); leak check clean after rewriting 15 rows; scripts/experiments/class_bank/probe.tsv sha256 e08f5660..., sealed copy /tmp/tw-probe/sealed/P.tsv (dc452224...). Languages needing native check: sd, bn, ar dialect per cell.
