# An open model against the present assistant, 9 languages (31 Dec 2026)

`exam.tsv`: 225 invented sentences (25 a language: 20 with one right meaning, 5 of open talk). `RULES.txt`: what passes, written and hashed
(`FROZEN.txt`) before either was run. **Never learn from these sentences**; the same exam is for the next open model, in about six months.

Model: Gemma 4 E2B (Google, QAT 4-bit, 2.62 GB, unsloth's packing), untrained, llama.cpp on 2 processors, median 7.9 s a sentence.

| Part 1 (180) | en | ur-Latn | ur | hi | sd | fa | ar | bn | id | all | money side wrong (18) |
|---|---|---|---|---|---|---|---|---|---|---|---|
| Assistant (51783d9da) | 17 | 18 | 18 | 19 | 16 | 16 | 16 | 19 | 20 | 159 | 1 (BC-3945) |
| Gemma 4 E2B | 19 | 18 | 17 | 18 | 16 | 18 | 18 | 17 | 17 | 158 | 4 |

By the strict key 150 and 153. The fair key, one for both, also takes last month's profit read as a period, an item's whole card for its price,
and a sale since the morning read as a sale over a span.

Part 2 (45 of open talk, read by Claude, no native reader): Gemma 36 good (en 5, ur-Latn 3, ur 3, hi 4, sd 2, fa 4, ar 5, bn 5, id 5); in
Urdu script it took "bikri" (sales) for "bakri" (a goat). The assistant has an answer of its own for 4 of the 45.
A first run with an instruction that named Roman Urdu made it answer English in Roman Urdu; that run is not counted.

Verdict by the rules: not a teacher (87.8%, no better than the assistant, 4 wrong sides); not an assistant (Sindhi under 3 of 5).
