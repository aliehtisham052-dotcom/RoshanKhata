# Compact-model bake-off, 14 Dec 2026 (Marhala 7 prep; MEASURE ONLY, nothing ships)

Question: does a compact challenger (A1 char n-gram linear models, A2 fastText) beat the shipped sense (A0: averaged perceptron over
char 3-gram pieces, words, word pairs, sound skeleton and concepts; 15-seed ensemble; sense.bin 434,933 bytes) on the same data and
splits? Branch `exp-bakeoff`, worktree `/tmp/wt-bakeoff`, from `kmp-desktop-16` at 441e5b9. Nothing outside `scripts/experiments/` and this file was edited.

## What was done

- **Training data** for every model = `shared/src/jvmSharedTest/resources/hudhud/bank.tsv` only (13,374 rows, 65 labels, 205-212 rows each).
  This is the file the sense is learnt from (`HudhudModelTest.bank()`, HudhudModelTest.kt:53-55). held-out / owner_set / owner_1000 were
  read only to score; **tuning used only an 80/20 random split of the bank** (`RandomState(20261214)`; the bank holds paraphrase families, so
  those split figures are optimistic and were used only to rank settings). No review_d / review_o, no sealed / Test A / owner-dev file was opened.
- **Text normalisation reproduced** (scripts/experiments/bakeoff_common.py): `VoiceQuestion.normalise` (VoiceQuestion.kt:343-351, MARKS 323,
  PUNCT 326, SPACES 327); `{NAME}`/`{ITEM}` -> ` qqname `/` qqitem ` (HudhudSense.placeholders, HudhudSense.kt, `NAME/ITEM` constants lines 53-55
  area); a word of digits only -> `qqnum` (HudhudSense.features). Bank labels = the first tab-separated column (HudhudSense.trainEnsemble).
  The owner lists name the tests' own people and goods (HudhudBaseline.kt:20-23: Ali Raza, Bashir Ahmad, ...; Urea, DAP, ...); these are swapped
  to qqname/qqitem the way `HudhudSense.rank` swaps the book's names. Held-out keeps its own `{NAME}`/`{ITEM}` placeholders.
- **A0 not reimplemented**: `scripts/experiments/A0Dump.kt` + `a0_dump.sh` compile the shared harness exactly as `scripts/hudhud_baseline.sh` does
  and (a) call `HudhudSense.rank(text, top = 1)` of the shipped `sense.bin` on the SAME prepared inputs the challengers get ("A0 sense only"),
  and (b) call `HudhudBaseline.pass` with a row sink ("A0 pipeline" = the figures of the baseline report: held-out 1076, owner_set 160, owner_1000 815;
  checked equal to the task's numbers).
- **Scoring**. Held-out strict: label read equals the row's label (HudhudBaseline.kt `label == h.label`). The owner lists' gold is a *reading*
  (`Parties|Person`, `Figure:TO_GET`, `Drawer`...) accepted by prefix (`o.ok.any { shown.startsWith(it) }`). That gold is made by the whole
  `Hudhud.understand` pipeline (rules, name search, dialogue), so it **cannot be reproduced exactly outside Kotlin from a bank label**. What is
  reported instead is an approximation: label -> reading by `docs/hudhud-label-map.tsv` (column `reading`), then the same prefix rule. Gold readings
  no bank label can reach (Qarz, Help:screen_..., Status:..., etc.) are always misses for every classifier: the ceiling of this approximation
  is 170 of 200 (owner_set) and 813 of 1000 (owner_1000). So the owner figures below are valid only to compare the classifiers with each other
  (A0 sense-only is on the same footing) and are NOT comparable with the A0-pipeline row.
- **Held-out inputs differ from the pipeline's**: the baseline fills `{NAME}` with real names in nine scripts and runs the rules; here the placeholder
  is kept. That is why "A0 sense only" (1099) is not "A0 pipeline" (1076). The fair comparison for a challenger is the sense-only row.
- **Seeds** 313-317. A1-LR (lbfgs) is deterministic: one fit. A1-SVM (LinearSVC, `random_state` = seed) converged to the same solution on all five
  seeds (identical predictions). fastText (`thread=1`, `seed`) varies by seed; 5 seeds each; fastText "Encountered NaN" would be recorded per seed (none in the final fits).
- **Settings after tuning on the bank split** (split accuracy): LR C=100 (0.865; C=10: 0.862), SVM C=1 (0.871; C=0.3: 0.862), fastText lr 1.0,
  epoch 25, dim 100, wordNgrams 2, minn 2, maxn 5, bucket 200,000 (0.884). Other fastText settings tried (lr 0.5, dim 50, with or without word bigrams or other
  n-gram ranges) all stopped with "Encountered NaN" (recorded in the tuning output); lr 0.25 dim 100: 0.843.
- A1 features: TF-IDF (sublinear tf, min_df 2) over char_wb 2-5-grams plus word 1-2-grams, 45,839 features. "Capped 30k" = max_features 15,000 per vectorizer (27,457 total).
- **Size** for A1 = compressed `.npz` of vocabulary text + idf (float32) + coef (float16) + intercept; the float16 weights give the same held-out predictions as float32
  (agreement 100% on all three). A2 = `save_model` bytes (raw), and the `quantize(retrain=True, qnorm=True, cutoff=50000)` `.ftz` file. A0 = sense.bin bytes.
- **Speed** is not like-for-like: A0 sense-only is JVM, one thread, warmed, 2,370 sentences; A1/A2 are Python (sklearn vectorise + predict, or fastText's C++ call),
  400 held-out sentences, one at a time, 2 shared cores. The whole A0 pipeline is about 5 ms per question (baseline report).

## Results

### Table 1 - accuracy, size, speed (right of total; strict, raw label of the classifier)

| model | held-out (of 1170) | owner_set (of 200) | owner_1000 (of 1000) | worst seed (held-out / owner_set / owner_1000) | size on disk (bytes) | ms per sentence |
|---|---|---|---|---|---|---|
| A0 pipeline = whole Hudhud.understand (harness sink rows; the baseline report's figures) | 1076 (92.0%) | 160 (80.0%) | 815 (81.5%) | one shipped model: same | 434,933 | about 5 (JVM, whole pipeline, docs/hudhud-baseline-25nov2026.md) |
| A0 sense only (shipped sense.bin, top-1 of HudhudSense.rank, same inputs and scoring as the rows below) | 1099 (93.9%) | 110 (55.0%) | 479 (47.9%) | same | 434,933 | 0.55 (JVM, warmed) |
| A1-LR (tfidf char2-5+word1-2) (1 fit, deterministic) | 1108 (94.7%) | 114 (57.0%) | 464 (46.4%) | 1108 / 114 / 464 | 4,243,869 | 1.915 (Python) |
| A1-SVM (tfidf char2-5+word1-2) (5 seeds) | 1120 (95.7%) | 107 (53.5%) | 486 (48.6%) | 1120 / 107 / 486 | 2,319,383 | 1.558 (Python) |
| A1-LR capped 30k features (1 fit, deterministic) | 1094 (93.5%) | 115 (57.5%) | 462 (46.2%) | 1094 / 115 / 462 | 2,842,432 | 2.249 (Python) |
| A2-fastText supervised (5 seeds) | mean 1102.8 (94.3%), worst 1100, best 1104 | mean 103.4 (51.7%), worst 102, best 105 | mean 429.4 (42.9%), worst 424, best 436 | 1100 / 102 / 424 | 83,091,111 | 0.020 (Python) |
| A2-fastText quantised (ftz) (5 seeds) | mean 1103.6 (94.3%), worst 1101, best 1107 | mean 104.0 (52.0%), worst 102, best 107 | mean 432.0 (43.2%), worst 430, best 435 | 1101 / 102 / 430 | 3,139,678 | 0.027 (Python) |

### Table 2 - money direction on held-out (the hard-zero slice): held-out rows of the first label that the model read as the second

| model | entry_got read entry_gave | entry_gave read entry_got | to_get read to_give | to_give read to_get | money label read as a non-money label | money rows total wrong |
|---|---|---|---|---|---|---|
| A0 pipeline | 0 | 0 | 0 | 0 | 0 | 0 of 72 |
| A0 sense only | 0 | 0 | 2 | 3 | 1 | 6 of 72 |
| A1-LR (tfidf char2-5+word1-2) | 0 | 0 | 2 | 3 | 0.0 | 5 of 72 |
| A1-SVM (tfidf char2-5+word1-2) | 0 | 0 | 1 | 2 | 0.0 | 3 of 72 |
| A1-LR capped 30k features | 0 | 0 | 2 | 2 | 0.0 | 4 of 72 |
| A2-fastText supervised | 1 | 0 | 1 | 1 | 1.0 | 4 of 72 |
| A2-fastText quantised (ftz) | 1.2 (max 2) | 0 | 1 | 1.2 (max 2) | 1.0 | 4.4 (max 5) of 72 |

Money rows in held-out: 72 (the four labels entry_got, entry_gave, to_get, to_give; 18/18/18/18 rows each).

Owner lists, wrong side (rows whose gold names one money side and the label read has the opposite side; heldSide mapping of HudhudBaseline.kt; of the rows that name a side):

| model | owner_set wrong side / side rows | owner_1000 wrong side / side rows |
|---|---|---|
| A0 sense only | 6 / 48 | 12 / 155 |
| A1-LR (tfidf char2-5+word1-2) | 6 / 48 | 11 / 155 |
| A1-SVM (tfidf char2-5+word1-2) | 5 / 48 | 10 / 155 |
| A1-LR capped 30k features | 6 / 48 | 12 / 155 |
| A2-fastText supervised | 6.2 (max 7) / 48 | 7.8 (max 9) / 155 |
| A2-fastText quantised (ftz) | 6.2 (max 7) / 48 | 7.8 (max 9) / 155 |

### Table 3 - held-out recall per label (right/total): the 10 most frequent labels of the bank, and the 4 money labels

| label (bank rows) | A0 pipeline | A0 sense | A1 LR | A1 SVM | A1 LR capped 30k features | A2 fastText supervised | A2 fastText quantised |
|---|---|---|---|---|---|---|---|
| activity (212) | 16/18 | 18/18 | 17/18 | 17/18 | 16/18 | 18/18 | 18/18 |
| abilities (207) | 13/18 | 12/18 | 12/18 | 13/18 | 12/18 | 11.2/18 | 11.2/18 |
| act_dance (207) | 16/18 | 17/18 | 17/18 | 17/18 | 18/18 | 18/18 | 18/18 |
| act_fly (207) | 16/18 | 15/18 | 18/18 | 18/18 | 17/18 | 17/18 | 17/18 |
| app_about (207) | 16/18 | 16/18 | 16/18 | 17/18 | 16/18 | 18/18 | 18/18 |
| backup_status (207) | 18/18 | 17/18 | 18/18 | 18/18 | 18/18 | 18/18 | 18/18 |
| book_summary (207) | 17/18 | 18/18 | 18/18 | 18/18 | 18/18 | 18/18 | 18/18 |
| calculator_uses (207) | 18/18 | 18/18 | 18/18 | 18/18 | 18/18 | 18/18 | 18/18 |
| collected (207) | 15/18 | 16/18 | 18/18 | 18/18 | 18/18 | 18/18 | 18/18 |
| deliveries (207) | 16/18 | 16/18 | 16/18 | 16/18 | 15/18 | 17/18 | 17/18 |
| entry_gave (207) | 18/18 | 18/18 | 18/18 | 18/18 | 18/18 | 18/18 | 18/18 |
| entry_got (207) | 18/18 | 18/18 | 18/18 | 18/18 | 18/18 | 17/18 | 16.8/18 |
| to_get (205) | 18/18 | 15/18 | 16/18 | 17/18 | 16/18 | 16/18 | 16/18 |
| to_give (206) | 18/18 | 15/18 | 15/18 | 16/18 | 16/18 | 17/18 | 16.8/18 |

### Table 4 - paired test on held-out against A0 sense-only (same rows, exact McNemar)

| challenger | right only for challenger | right only for A0 sense | two-sided p |
|---|---|---|---|
| A1-SVM (C=1.0) | 43 | 22 | 0.0125 |
| A1-LR (C=100.0) | 38 | 29 | 0.3284 |

Per-seed held-out right of 1170: A1-LR: 1108; A1-SVM: 1120,1120,1120,1120,1120; A1-LR capped 30k features: 1094; A2-fastText supervised: 1102,1104,1104,1100,1104; A2-fastText quantised: 1101,1104,1107,1102,1104


## Reading the numbers

- **Held-out, like for like (challenger vs A0 sense-only 1099/1170):** SVM +21 (p = 0.0125 paired), LR +9 (p = 0.33, not significant),
  fastText +4 (quantised +5). The A0 *pipeline* is 1076; the two are different programs on different inputs (see above).
- **Owner lists (approximate, ceiling 170 and 813):** no challenger is clearly better. owner_set: A0 110, LR 114, SVM 107, fastText about 103;
  owner_1000: A0 479, LR 464, SVM 486, fastText about 430. The seed noise of the shipped recipe alone was measured at about +-12 rows on the owner lists
  (docs/hudhud-baseline-25nov2026.md), so these differences are noise, except fastText's clearly lower owner_1000.
- **Money direction (hard zero):** the shipped pipeline reads 0 of 72 held-out money rows wrongly. Every raw classifier, A0 sense-only included, flips a few
  to_get / to_give rows (A0 sense 5 flips, LR 5, SVM 3), and fastText also reads entry_got as entry_gave (1 row in 5 seeds' mean for the plain model, up to 2 quantised).
  No challenger removes the flips; the zero comes from the rules, not from the classifier.
- **Size and speed:** the best compact linear model is 5.3 times the size of sense.bin (SVM 2.32 MB vs 0.43 MB), LR 9.8 times; fastText plain is 83 MB,
  quantised 3.14 MB. Per-sentence cost is of the same order or lower than A0 (fastText 0.02-0.03 ms), which is not the constraint.

## Caveats (stated, not hidden)

- The held-out set is written in the bank's own style (same labels and families, 18 rows per label); lexical n-gram models profit from that more than from the
  owner's real sentences, where the challengers show no gain. One bank, one held-out set: no conclusion beyond "no clear win".
- fastText from PyPI wheels `fasttext-wheel` (would not build) and `fasttext-numpy2` 0.10.4 did not learn on this data (avg.loss stayed about 3.0, then "Encountered NaN").
  The result above uses `fasttext` 0.9.3 built from source (`pip install --target /tmp/ftorig fasttext`, `FASTTEXT_DIR=/tmp/ftorig`), predicting through `m.f.predict`
  because 0.9.3's Python `predict` breaks on numpy 2. Even then dim 50 settings stopped with NaN; the reported setting did not, in any of the 5 seeds.
- Quantised fastText was re-trained for 5 epochs (`quantize(retrain=True)`), so it is a different model from the plain one, not a rounding of it.
- No ensembling, no concept features (A0's HudhudMind concepts and sound skeleton are what carry Bengali/Hindi/Arabic to the Urdu examples) and no per-language tuning
  were tried for the challengers.

## Exact commands

```
git worktree add /tmp/wt-bakeoff -b exp-bakeoff          # from /home/claude/aliehtisham052-dotcom/roshankhata, branch kmp-desktop-16
pip install --break-system-packages scikit-learn         # already present: 1.9.1
pip install --break-system-packages --target /tmp/ftorig fasttext     # 0.9.3, built from source
cd /tmp/wt-bakeoff
python3 -I scripts/experiments/bakeoff_run.py inputs /tmp/bakeoff-work
scripts/experiments/a0_dump.sh /tmp/bakeoff-work/inputs.tsv /tmp/bakeoff-work/a0 > /tmp/bakeoff-work/a0.log
export FASTTEXT_DIR=/tmp/ftorig
python3 -I scripts/experiments/bakeoff_run.py tune   /tmp/bakeoff-work
python3 -I scripts/experiments/bakeoff_run.py models /tmp/bakeoff-work
python3 -I scripts/experiments/bakeoff_run.py report /tmp/bakeoff-work /tmp/bakeoff-work/tables.md
```

## Versions and hashes

Python 3.13.18, numpy 2.5.3, scipy 1.18.1, scikit-learn 1.9.1, fasttext 0.9.3 (source build), Kotlin compiler 2.0.21 (Gradle lib), Linux x86_64, 2 CPUs shared (load average 11 at the start). Seeds 313, 314, 315, 316, 317. Bank split `RandomState(20261214)`.

| file | sha256 |
|---|---|
| app/src/main/assets/hudhud/sense.bin | d79eab4bc30d9a5338dc44404001bf8be6ce5ca8500c78b11fcad9189c136b5a |
| bank.tsv | 3c297443929b5e48cf9d3e2ee18338f3b63a8219d98326903ea982c401634684 |
| heldout.tsv | 907a9e7f51a54c14b2b2ab69b2db44bf938ff4d67a0c1813ed3f49fbe74a7dc8 |
| owner_set.tsv | 69d516471d1693aa7f9b6c6f5d03403f1d2c509f2e6648a1b0afcfcbdd0bbaac |
| owner_1000.tsv | d7eec6e762f17a2c7a676bee24de59bef92f7a6a22aa231079a575ade8551b32 |
| docs/hudhud-label-map.tsv | 8c5eb533ad84b43bbfa0d0eaca8dffa08ed9b1dbeed18a0a64018c01671575ce |
