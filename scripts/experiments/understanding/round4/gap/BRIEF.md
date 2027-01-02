# Writing brief: lessons for the thin places (2 Jan 2027)
A shopkeeper speaks or types to an assistant inside his shop's ledger app. Read FIELDS2.md first: it decides every field. Write what HE says.
Natural speech of many different people: old, young, hurried, half-literate, polite, rude, dialects, a few words misheard by speech recognition or badly spelt.
No two sentences from one mould: change the words, the order, the length, the verb. Never translate one scene across languages. Invented names only, no {slots}. No phone numbers.
Output: TSV, no header, 9 columns: lang, sentence, door, about, want, pick, side, not, when (values exactly as in FIELDS2.md). Real tabs, UTF-8.

## Part 1: thin kinds -> gap/<lang>.tsv
THIN.tsv lists kinds of question with too few lessons. For each kind write 1 sentence in your language (ur-Latn: 3). Vary "when" (about half with a time).
If a listed kind is nonsense or contradicts FIELDS2.md, skip it. The sentence must truly carry that meaning; label what the sentence means, not what the list wanted.

## Part 2: opposite pairs -> append to the same file
160 rows (ur-Latn: 320) = pairs of two sentences that differ by as little as possible in words but are opposite in side. Spread over:
payment in / out (most of them), balance in / out, cheque in / out, instalment in / out, promise in / out, price in (we sell) / out (costs us), sale / purchase, do in / do out.
The idea only: "Aslam ne kitne diye" payment in, "Aslam ko kitne diye" payment out. Many wants: amount, who, date, yesno, count, compare, which, list.
Also 30 rows (ur-Latn 60) of pairs opposite in "not": who paid / who did not pay, what sold / what did not sell, came / did not come.
Write the sentences yourself; do not generate them with templates or a script. Before finishing, check with a small script: 9 columns, allowed values, no duplicates; fix what fails. Save in pieces as you go.
