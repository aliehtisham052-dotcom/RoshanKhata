# Round 4, 1 Jan 2027: one reader for meaning, talk, tone, which page / idea / kind of talk, and the shop's own sayings
Wired to no screen. All sentences, the exam and its marking are AI-written; no native speaker and no real shopkeeper checked them.
Small trials: two subjects hidden from training went from 11.0% to 49.8% of 400 (200 steps) by their written meaning alone; for subjects that are taught, cards gave nothing (411 against 415 of 500).
Training: 22,508 rows (3,659 new singles for 210 cards, 1,198 new turns of talks), e5-small started from round 3, whole vocabulary kept, 2,800 steps.
Sealed exam 4 (300 singles, 200 turns, 60 sayings; rule and exam hashed before): singles 222/300 (74.0%), within three 258; turns 126/200 (63.0%); all 348/500 = 69.6%. Money side wrong 13. NOT the 95% asked for.
Same singles without asking WHICH page or idea: round 3 230/300, round 4 261/300; questions of the book 117 and 125 of 150.
Pages and ideas: first 90 of 130, in the first three 105; never taught with a sentence 13 of 32.
Turns when the app itself remembers what it offered (not part of the sealed rule): 137/200. Weak: pick 5/14, no_but 23/46.
Tone 466/500 (calm is most of them). Learning a saying after one yes (alike >= 0.85): reworded 18 -> 81 of 120, 1 of 300 other questions pulled wrong.
Not measured: phone form and size, speed on a phone, together with the shipped engine.

## Checks before any round 5 (1 Jan 2027)
- Why round 4 fell: own lessons book 97.5% / cards 85.8% / turns 99.0%; new exam rows 83% / - / 63%. It memorised; variety was too small (1,198 dialogues).
- Reader size, left frozen, one linear layer, 3,671 lessons, subject right of 300: e5-small 177, e5-base 189, e5-large 210. A bigger teacher helps; it does not reach 95% alone.
- Phone form, int8, cloud CPU one thread: whole vocabulary 118.3 MB / +162 MB RAM / 3.3 ms; 38,316 pieces 37.0 MB / +73 MB / 3.4 ms. 10 of 300 exam sentences lose a piece with the small one.
- Sources opened: PRESTO (CC BY 4.0; hi 36,020, en 47,806 train rows; 19,096 corrections, 2,673 cancels), Hinglish-TOP (Apache 2.0; 10,896), MASSIVE (CC BY 4.0), Roman-Urdu pairs (about 6 of 18 sampled were faulty). Aya dropped (654 Urdu, essay prompts).
- Gate for round 5: turns on exam 4 from 63% to at least 80% and book questions not lower, else no full training.

## Gate for round 5, run 2 Jan 2027: NOT passed
Two equal trainings of 900 steps from round 4; the second with 40% talk built on how real people correct and cancel (real.py).
- Without: singles 220/300 (three 264), turns 125/200, all 345. With: 222 (260), turns 137, all 359 (71.8%). Act right 168 -> 180. Gate was 160 turns.
- Causes read from every mistake: 20 of 78 wrong singles are the 17 pages held back on purpose; 17 have the money side wrong; 196 of 539 kinds of question have under 5 sentences; payment in 1,150 rows, out 175; in a turn the model must rebuild the whole meaning though one part changed.
- Next: teach all pages, fill the thin kinds and opposite sides, model names only what changed, bigger teacher, one training that stops itself at a quarter (singles under 80%, turns under 75%).

## Three things tested apart, 2 Jan 2027
- Earlier meaning added to the new turn's odds (keep.py): 137 -> 139 of 200, weight tuned on the other half. Dropped. The app remembering its own offer: 142.
- e5-large with linear heads on 15,891 lessons, mixed with ours (mix.py): exam 4 book+do 136 -> 129..136 of 170, exam 3 337 -> 331..338 of 384. Dropped.
- 5,369 sentences for thin kinds and opposite sides (gap/, written by Sonnet; probe of 360 written apart by Opus), 900 steps: probe 260 -> 285, side wrong 56 -> 42; bar was 289, so just missed. Nothing else fell (exam 4 singles 222 -> 224, turns 137 -> 134, exam 3 450 -> 447).
- Straight answers on exam 3 at sure >= 0.8: 370 of 500, 7 wrong, 0 side wrong (model "real"; exam already seen, cut chosen afterwards).

## Last training (r8.py, 32,417 rows, 3,600 steps from gap.pt): stopped at the quarter look, 2 Jan 2027
Rule fixed before: singles >= 240/300 and turns >= 150/200 on exam 4. Got 236 and 142 (before: 224 and 134), all 358 -> 378, pages taught for the first time 11 -> 22 of 32, probe 285 -> 281, side wrong 42 -> 43. Under the bar, so stopped; checkpoint at step 800 kept. Exam 5 (600, sealed, hashed) not touched. Its second reader agreed on all 600, which is unusually high; both are the same kind of model, so it is weak proof.

### Resumed on his word and finished, 2 Jan 2027
- Sealed exam 5 (400 singles, 200 turns), first look: singles 350/400 = 87.5% (before this training 333), within three 390 = 97.5% (377), money side wrong 6, turns 145/200 = 72.5% (129). Marks set before: 88 / 95 / 90. Only the second was passed.
- Without training: nearest taught sentences +10..16 of 1,160 on dev, average of three saves +7, spelling normaliser +1..2. Chosen on dev: average + examples; exam 5 then 352/400 = 88.0%, within three 389. All four gained are pages and talk, so only page examples (about 6,600) need to go along, not all 29,635.
- Straight answers on exam 5: model alone, sure >= .8 and a clear page: 216 of 400, 3 wrong, 0 money side; with examples, sure >= .9: 300 of 400, 10 wrong, 2 money side. Cuts read from exam 5 itself, so still to be confirmed.
- Exam 4 377 at two thirds, 373 at the end: this size of model has levelled off.

## "Think again" (think.py, fit.py), 2 Jan 2027: a small real gain, at twice the size
The same encoder (from soup.pt) reads the sentence together with each of its own first four meanings and scores the pair; 26,798 lessons, 2,000 steps, about 87 minutes. Dev sets only (exams 3, 4, 5 and the probe, 1,560, all seen before), weight found on one half and scored on the other:
- first 1,326 -> 1,347 (85.0 -> 86.3%); exam 5 350 -> 357, exam 4 234 -> 242, exam 3 453 -> 456, probe 289 -> 292; money side wrong 64 -> 58. Looks at 400/800/1,200/1,600/2,000 steps: 1,331, 1,331, 1,339, 1,338, 1,347.
- Alone (without the first score) it is worse than the first reader (1,197). It is a second encoder: 37 MB more, past the 50 MB cap. So not shipped as it is; worth having only as a second job of the one encoder, taught in the final training.
- Read by hand: many "wrong" answers are near ones (a list where an amount was asked, who for which): the app can show both.

## 2 Jan 2027, evening: trades never taught, service words, and a harder sealed exam
| model | seen 1,560 first | side wrong | 15 trades outside the app's list (of 226) | sealed exam 6: first of 500 / within three / side / turns both of 200 |
|---|---|---|---|---|
| wide.pt | 1,322 | 65 | 178 | not marked |
| con.pt (sentence pairs loss) | 1,326 | 59 | about the same | not marked |
| all.pt (slang, records, invented words, 213 label fixes) | 1,332 | 51 | about 179 | 313 / 395 / 24 / not marked |
| svc.pt (all.pt + 1,170 service sentences) | not finished (killed for time) | - | 190 (academy 108) | 333 (66.6%) / 416 (83.2%) / 15 / 89 |

Exam 5 with the app's own Kotlin int8 reader: all.pt 351 of 400, svc.pt 353 of 400. So exam 5 was written in the lessons' own manner and flattered the model by about 20 points.
Exam 6 was labelled again by a second marker on 250 rows: 95.6% agreement, so the labels stand. Of the reader's 85 wrong there, 18 would still show the right facts, 61 are real faults:
card confusion 19, one misleading everyday word 11, service wording 10, negation 6, story before the question 4, side wrong 7. Exam 6 is now SEEN as classes: the next model needs exam 7.
What helped: an invented word as the goods, all trades' words, covering the shop's own names before reading (monthly tuition 31 to 215 of 226). What did not: the pairs loss, bfloat16 for speed (same seconds a step).
Run: r11s.py (training), ../../hudhud_model/export.py (the app's file), Main.kt + VQ.kt + score.py (marks the app's own reader; prints numbers only).

## 3 Jan 2027: the last training, and sealed exam 7. SHIPPED as app/src/main/assets/hudhud/meaning.bin
fin2.pt = svc.pt + 2,000 steps (r12.py), with 3,695 sentences written by another hand in six lots (services, misleading words, pages, negation and stories, talk turns, speech and time; every row read and its label checked here; a tenth held out) and 276 patterns where the same words send the money or the goods the other way (twin-lessons.tsv).
Exam 7 (Opus, sealed and hashed before the training ended; 90 lessons near any exam dropped), marked once each with the app's own int8 reader (score7.py):
| | everyday 250: first / within three / side | hard 250: first / within three / side | talk 100 + 100 | look-alike pairs 56, both right |
|---|---|---|---|---|
| svc.pt | 206 (82.4%) / 232 (92.8%) / 9 | 143 (57.2%) / 178 (71.2%) / 17 | 54 + 29 | 43 |
| fin2.pt | 211 (84.4%) / 236 (94.4%) / 8 | 145 (58.0%) / 184 (73.6%) / 17 | 61 + 32 | 47 |
A small gain everywhere, none of it past chance on its own except taken together. This size of model has levelled off on sentences written by models: more of them is not the way on. What shopkeepers really say, and where they tap, is.
The money's side: of 1,000 sentences above, the model was .95 sure or more of 76 and had the side wrong in none; below that the app offers both ways (BC-3965), and a sum of one way shows the other under it.
Weak still: yes, no and "more" in hard talk (0 to 1 of 13), everyday words with a second meaning ("para", "gawaya", "aata hai"), Urdu, Arabic and Hindi in the hard half.
Not done: a second marker for exam 7; real speech; speed on a real phone. Exam 7 is spent: a next model needs a new one.
