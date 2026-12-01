# Sealed set v2: how to write it (D18; authors and layout changed by D24, 30 Nov 2026: see docs/test-a-quota-and-evaluator-30nov2026.md)

The sealed set is the one clean exam of Hudhud. It is written by people who never tuned him, **kept in the owner's own
folder, never in this repository** (D12), hashed once and opened once, at the release gate (Marhala 4) [for Test A this is superseded by D32, 1 Dec 2026: Test A is opened at G1, brief C6; the reserve set R is the one opened at the release gate]. Claude never
writes, sees or edits its sentences.

## Who writes what

Since D24 (30 Nov 2026) the 500 sentences (400 Roman Urdu, 100 English) come from 50 situation cards x 10 sentences:

- 100 by the owner, Roman Urdu.
- 150 by a second person who has never used the test build (a friend, a shop helper): 100 English and 50 Roman Urdu.
- 100 from shopkeepers' voice messages, cut into sentences, names and numbers removed, permission recorded: Roman Urdu.
- 150 by another AI (not Claude; its terms read first), every sentence checked by a person: Roman Urdu, at most 30%.
- Written WITHOUT asking Hudhud first, the way a shopkeeper would really ask, with invented names only.
- The owner is the custodian; the file stays outside the repository and is never uploaded to any AI (D12).
- (The older D18 split, 400 by the owner and 100 by a second writer, no longer applies.)

## The file (tab-separated, UTF-8), one sentence a line

```
id	writer	language	sentence	meaning	person	amount	side
S0001	owner	ur-Latn	Bashir ka kitna baqi hai	customer balance	Bashir	-	to_get
S0002	owner	en	how much did I sell today	sales today	-	-	-
S0003	friend	ur-Latn	Kal Ali ko 500 dunga	future payment (no entry)	Ali	500	to_give
```

- `meaning`: in plain words what the right answer is (the labelling guide's words if you know them; plain words are fine).
- `person`, `amount`, `side` (to_get / to_give / -): only when the sentence names them; `-` otherwise.
- About ten sentences for each kind of question you really ask (balances, sales, stock, cheques, entries, how-to...).

## After writing

1. Keep the file in your own folder (not in the app, not on GitHub).
2. YOU run `python3 -I scripts/hudhud_sets.py --check --sealed <your folder> --near-strict` on your own PC (not Claude: no sealed
   sentence or label goes to any AI). It prints counts only, never a sentence, and reports exact and near duplicates against
   everything Hudhud learnt from. The reader takes the `sentence` column **by name** (fixed 1 Dec 2026, `hudhud_sets.sealed_records`): the file needs a header line with a column called `sentence`; a file without it, or with two such columns, is refused. The old guess (longest column) is gone; see docs/test-a-quota-and-evaluator-30nov2026.md, section B.
3. The file's SHA-256 is written in the decision log; from then on nobody changes it.
4. Test A is opened ONCE, at gate G1 (D32); every opened sentence is spent and never sealed again. The reserve set R stays closed until the release gate G-R. A second G1 attempt needs a fresh Test A2 (D39). The result per language and the hard-zero gates go into the model card.
