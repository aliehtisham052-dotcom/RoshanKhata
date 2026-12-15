# Dukaan ki apni misaalein (per-shop confirmed examples): design, 15 Dec 2026 — DESIGN ONLY, nothing built

Plan section 15.5, the next step after confirmed aliases (docs/decisions-13dec2026.md: "Confirmed-example retrieval … needs a
similarity measure … its own golden set and the owner's rule for what counts as 'the same'. Proposed as the next step after
P155-1"). The engine is frozen for the training window; building starts after it. Every name, sentence and amount is invented.

## 1. Faisla ek line mein (the decision in one line)

When the owner, after "did you mean…?", taps the right reading AND then says "haan, yaad rakho", the shop keeps that sentence in a
MASKED form with its meaning label; later, ONLY when the plain reading is unsure (a guess, an untapped "did you mean", a kind
question, or "not understood" with an exact match), the nearest kept example may choose the meaning among the readings the engine
already offered. It never touches money side, amount or person, never overrides a confident reading, and is shown as "taken as".

## 2. What exists and is reused (checked in the code, commit 906269e)

| Piece | Reused as | Where |
|---|---|---|
| `AliasStorage` (read/write text) + `AliasStore` pattern (one lock, every failure caught) | the same interface; a sibling `ExampleStore` | `HudhudAlias.kt` |
| Phone: prefs `hudhud_aliases` + `Businesses.suffix`, deleted with the business | the SAME prefs file, a second key `examples` | `AliasPrefs.kt` |
| Computer: `aliases_b<id>.txt` via `FileAliasStorage(businesses.aliasFile(id))` | `examples_b<id>.txt` via the same class; added to `Businesses.delete` and `leftoverMax` | `HudhudAliasDesk.kt` |
| Backup root key `hudhudAliases`, written only into the owner's own copy (`secrets = true`); a copy without it keeps the device list (P155-6) | a root key `hudhudExamples`, exactly the same rules | `BackupCodec.ALIASES_KEY` |
| Line format with `escape`/`unescape`, damaged line skipped, cap enforced in `decode` | the same helpers | `AliasBook.encode/decode` |
| Six months unused asks again (M1-04, 183 days), `sweep`, `touch` once a day | the same constants and rules | `AliasBook` |
| Owner-only teaching (`SETTINGS`, never a helper's read-only copy), offer row Yes/No under the card | the same check and the same row widget | `HudhudSheet.mayTeachWords`, `AliasAskRow` |
| Golden set 217 rows + quick mode (only rows that could change) | gate G2, with its own quick rule | `HudhudGolden`, `HudhudAliasGate.quick` |
| The sense's features: words, concepts, word pairs, sound skeleton, char 3-grams (`g:`), with kind weights | the similarity measure | `HudhudSense.features`, `kindWeight` |
| Meaning labels and `askFor(label, heard, names, …)` / `labelOf(ask)` | an example stores a LABEL; the reading is rebuilt from the new sentence | `Hudhud.askFor`, `docs/hudhud-label-map.tsv` (75 labels) |
| One screen entry for reading with the shop's words | retrieval runs there, after the alias step | `HudhudAliasRead.read` |

No new storage layer, no new backup path, no model change, no training on the phone.

## 3. The moment of learning (only an explicit owner confirmation)

1. A sentence S is read unsure: `Ask.Guessed(A)` with chips, `Ask.DidYouMean(options, unsure = null)` (first answered, others chips),
   or the kind question (`unsure = KIND`).
2. The owner taps a chip T (or says "haan" to the guess: `HudhudDialogue.yes`). T is answered as today.
3. Only if ALL hold, an offer row appears under that answer: owner (SETTINGS), not a read-only copy; `labelOf(T)` is in the
   ALLOWED set (section 5); S passes masking (section 4); no figure in S; one offer per talk; S's masked form was not declined in
   this run of the app (kept in memory only).
4. Offer (new string): "Agli dafa aise sawal ka yahi matlab samjhun? '{NAME} ka khata saaf hai kya' = balance" [Nahi] [Haan].
5. Haan → `ExampleStore.confirm` on `AppScope` + `Dispatchers.Default`: rules, gate (section 7), write. The card says the result
   (kept / full / refused / not safe / could not write), as `BC-976`'s alias messages do.

A tap alone never teaches (the binding rule in `AliasBook`: "nothing is learnt from what was merely said or tapped").

## 4. What is stored (format and caps)

One line per example, `AliasBook`'s escaping: `id|label|lang|createdAt|confirmedAt|lastUsedAt|C or U|labelTag|masked`

- `masked`: `AliasBook.normalise(S)`, then book names, staff and the shop's alias words → `{NAME}`, products → `{ITEM}`, every digit
  run and number word (AliasBook's number list) → `{NUM}`. The original sentence is NEVER stored.
- Refused (no offer): `HudhudNotebook.refuses` (PIN, card, OTP), more than 12 words or 80 characters after masking, fewer than one
  content word left (a word that is not a placeholder, not a link word like ka/ko/hai), any `{NUM}` (a figure means money).
- `label`: a label of `docs/hudhud-label-map.tsv` in the ALLOWED set. `labelTag`: the label map's version tag built into the app
  (8 hex of its SHA-256); an example whose label is gone from a release is STALE (not used, offered for removal).
- Caps: 150 examples per business (the 151st is refused, nothing old is dropped); at most 3 examples per label with sim ≥ 0.95 to
  each other (a fourth near-copy is "already known"). Size at cap ≈ 150 × 120 B ≈ 18 KB.

## 5. Where retrieval may act (hard rules; every one has a test)

| # | Rule |
|---|---|
| H1 | Only when the plain reading (aliases applied first) is `Guessed`, `DidYouMean(unsure = null or KIND)`, or `Unknown` (Unknown: exact masked match only, sim = 1.0). Never over a firm reading. |
| H2 | Never when a figure is said (`HudhudKind.figureSaid`, private today: made internal in the build), never for `DidYouMean(unsure = PERSON, AMOUNT or SIDE)`, `Entry`, `Entries`, `NeedName`, a which-man question, a sentence past the length guard. |
| H3 | ALLOWED labels only: label-map rows with action read / help / reply, MINUS every side label (`to_get`, `to_give`, `who_owes_most`, `who_owes_least`, `not_paid`, `collected`, `likely_payers`: Hudhud's `SIDE_LABELS`, `RECEIVABLE_LABELS`, `SHOP_MONEY_LABELS`), the private note, secrets, and any label whose reading `writes`. Generated into `docs/example-labels.tsv`, held by a script check. |
| H4 | Choose, never invent: the label must already be among the plain reading's options, its guess, or the sense's top 5 for S. |
| H5 | The rebuilt reading `askFor(label, heard, names, topics, language, goods)` must not `writes`, must pass `HudhudKind.admit`, and may name only people/products the name readers found in THIS sentence (or the talk's man via `pointedBack`). An example holds no id, so it can never bring a man. |
| H6 | Shown as `Ask.Guessed(reading)` with the card's "taken as" line saying it came from his earlier choice, and the plain options kept as chips. The talk treats it as a guess (`pending`), so "nahi" mends it. Role gates in `AnswerBook` apply as always. |

Money side, amount and person: hard zero by H2 + H3 + H5, and measured (section 9).

## 6. Similarity and thresholds

- Features: `HudhudSense.features(masked)` (placeholders are words of their own, so "{NAME} ka khata" matches any man's name).
- Measure: weighted cosine, `sim(A,B) = Σ_{f∈A∩B} w(f)² / √(Σ_{f∈A} w(f)² · Σ_{f∈B} w(f)²)`, `w` = the sense's `kindWeight`
  (concept, word, pair, sound, 3-gram piece). The 3-gram pieces carry spelling variants ("saaf"/"saf", "khata"/"khaata"); concepts
  carry synonyms the mind knows. No IDF (no corpus on the phone); deterministic (`StrictMath`, sorted features).
- Plus a content rule: A and B share at least one `w:` or `c:` feature of a content word (structure alone never matches).
- Use the best example E when `sim(S,E) ≥ T` AND `sim(S,E) − best sim of an example with ANOTHER label ≥ M` AND H1-H5 hold.
- Starting values T = 0.80, M = 0.10 (exact 1.0 for Unknown). Calibrated on the probe (section 9) before shipping: the lowest T with
  harm 0 and precision ≥ 98%, plus 0.03; changed only by a measured commit.

## 7. The gate (before an example becomes active)

| Gate | What | Refuses as |
|---|---|---|
| G1 self | S's masked form, names filled with `HudhudGolden.SPARE_PARTY/SPARE_GOODS`, retrieves its own label and passes H5 | Harmful |
| G2 golden | the 217 golden rows read with (kept examples + new) equal their kept readings. Quick mode: only rows with `sim ≥ T − M` to the new example (no other row can be reached or blocked by it); one full self-check per app run, as `HudhudAliasGate.quick` | Harmful (row shown) |
| G3 unsure set | NEW `HudhudGoldenUnsure`: ~150 invented sentences whose plain reading is unsure, each with its allowed outcomes (keep, or a list of labels); with the example every row ends allowed | Harmful |
| G4 money | ~80 invented money sentences (entries, side, which-man, one-or-two sums): unchanged (by H2 they cannot change; run in full in tests, skipped on the phone) | test only |
| G5 others | every kept example still retrieves its own label; if not, the owner is asked which one to keep (no silent takeover) | Clash |

## 8. ANR, privacy, life of an example

- ANR: retrieval runs inside the existing `Dispatchers.Default` reading job of `HudhudAliasRead.read` (phone `HudhudSheet`, computer
  `HudhudPane`); the list is read on IO with the aliases. Feature sets are built once per list text (cached by its hash), so a
  question costs ≤ 150 set intersections. Budget 30 ms: past it the plain reading stands. The gate runs on `AppScope` + Default;
  `touch` writes at most once a day. `PhoneBudgetRun` gets a row with 150 examples; Marhala 2's phone limit must still hold.
- Privacy: nothing leaves the device (the offline network test covers it); the masked text never goes to `HudhudCheck`'s log, the
  training bank, a report or any export except the owner's own backup; not in a helper's copy or the Waris snapshot; deleted with its
  business; listed in the owner's notebook screen (computer: the panel's owner section) beside the aliases with Delete and Clear all.
- Life: ACTIVE → UNUSED after 183 days (asked again: "Kya '…' ka matlab ab bhi balance hai?") → UNCONFIRMED until answered;
  STALE when its label left the app; RETIRED after an app update that reads its own sentence confidently as the same label (no
  longer needed; shown in the list as "ab khud samajhta hai").

## 9. Tests and measurement

Unit: `ExampleBookTest` (masking, caps, refusals, encode/decode, damaged lines, states), `ExampleRetrievalTest` (H1-H6, T, M,
content rule, exact-only for Unknown), `ExampleGateTest` (G1-G5, quick = full verdict), `ExampleStoreTest` (lock, failures caught),
`BackupCodecExamplesTest` (owner copy only; restore keeps the device list), `ExamplePrivacyTest` (no book name, no digit stored),
`ExampleBudgetTest` (150 examples × 1,000 sentences, mean < 5 ms on CI), `check_example_labels.py`.

Scenario file `scripts/experiments/examples/scenarios.tsv` (dialogue format; ctx `ex=label:masked` (one or more), `book=N`,
`who=owner|cashier`, `+Nd` days; expect `ask=`, `example=y|n`, `offer=y|n`, `entry=-`). First rows (book: Danish, Tahir, Kamran,
Saleem Raza, Saleem Butt; goods Urea, DAP; plain readings illustrative):

| id | setup | said | expect |
|---|---|---|---|
| X01 | plain Guessed, owner taps "Danish ka balance", Haan | Danish ka khata saaf hai kya | stored `{NAME} ka khata saaf hai kya` = balance (Parties) |
| X02 | X01 kept | Tahir ka khata saaf hai? | Guessed(Parties Tahir), example=y |
| X03 | X01 kept | Tahir ka khata saf hai ya nahi | example=y (3-grams carry "saf") |
| X04 | X01 kept | Tahir ka khata band kar do | plain (firm/blocked reading), example=n |
| X05 | X01 kept | Tahir ko 500 de ke khata saaf karo | figure said: plain, example=n, entry as today |
| X06 | X01 kept | Saleem ka khata saaf hai? | which-man question stays (PERSON), example=n |
| X07 | X01 kept, cashier | Tahir ka khata saaf hai? | example=y; the card is the role's as today |
| X08 | X01 kept in book 1 | (book 2) Tahir ka khata saaf hai? | example=n (per business) |
| X09 | tap "Urea ka stock", Haan | Urea ki boriyan kitni padi hain | stored `{ITEM} ki boriyan kitni padi hain` = stock |
| X10 | X09 kept | DAP ki boriyan kitni padi hain | Guessed(Goods DAP STOCK), example=y |
| X11 | tap "to collect" (side label) | kis kis se paisa aana hai | offer=n (side label never kept) |
| X12 | Unknown, tap help "sales", Haan | galla report | stored; same words later: example=y (exact) |
| X13 | X12 kept | galla report bhejo | Unknown stays (not exact), example=n |
| X14 | owner says Nahi to the offer | (same sentence again, same run) | offer=n |
| X15 | X01 kept, +184d unused | Tahir ka khata saaf hai? | example=n; the six-month question is shown |
| X16 | two examples, labels A and B, sims 0.84 / 0.79 | a sentence between them | margin < M: plain, example=n |
| X17 | S = "mera pin kya hai 4455" | — | offer=n (digits, secret) |
| X18 | S = "Danish ka" | — | offer=n (no content word) |
| X19 | en, tap "Danish's balance", Haan | is Danish's slate clean | stored; "is Tahir's slate clean" → example=y |
| X20 | hi, X19-like | ताहिर का खाता साफ़ है क्या | example=y only with a Hindi example (scripts differ; no cross-script match is claimed) |
| X21 | helper's read-only copy | any unsure sentence + tap | offer=n; restore of a helper copy brings no examples |

Probe `ExampleProbe` (report, then gate): 3 invented shops × 15 confirmations from an invented paraphrase bank (label
`claude-input`, never the owner's sets); 300 test sentences each: paraphrases read unsure, near-misses of other meanings, money
sentences. Reports gain (unsure → right), harm (anything → wrong), wrong money. Ship only when: harm 0, wrong side/amount/person/
product 0, precision of retrieved readings ≥ 98%, G2/G3 unchanged, the dialogue scenarios (94 / 246 turns) and the review sweep
byte-identical with no examples kept, harness and prepush failed=0, Opus review.

## 10. Owner questions (with the recommendation)

1. The phone keeps the MASKED sentence words (names, products and figures taken out) of a confirmed example. M1-03 ("counts only, no
   text") was decided for error logs; this is an explicit teaching like the notebook (D75). Recommend YES, owner-only, masked.
2. Two taps (the right reading, then "haan, yaad rakho") rather than learning from the reading tap alone. Recommend TWO (as aliases).
3. Cap 150 per business and the same six-month question as aliases. Recommend YES.
4. "Not understood" sentences use an example only on an exact masked match. Recommend YES.
5. An example the updated app no longer needs is retired by itself (only removes help, never adds). Recommend YES.

## 11. Build steps after the window

1. Sonnet: `docs/example-labels.tsv` + `scripts/check_example_labels.py`; offer/list/result strings (about 9 keys × 9 locales);
   `HudhudGoldenUnsure` (~150 rows) and the money set (~80 rows); `scripts/experiments/examples/scenarios.tsv`; paraphrase bank.
2. Opus: `ExampleBook` / `ExampleStore` (shared, over `AliasStorage`), masking, `HudhudExamples.retrieve` (H1-H6), the gate (G1-G5,
   quick mode); `HudhudAliasRead.read` step; backup key; computer file and business delete.
3. Opus: wire both screens (offer row after a tap, "taken as" line, list in the notebook screen / panel), off the main thread.
4. Sonnet: unit tests and the probe runner; Opus: calibrate T and M on the probe, then an independent review before any push.
5. Phone measurement (P155-3 style) of retrieval and quick gate with 150 examples before it is switched on for owners.
