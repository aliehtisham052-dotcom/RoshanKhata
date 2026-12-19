# K2 template generator: design (not code), 1 Dec 2026

Status: written as a DESIGN (1 Dec 2026); the tooling was built the same day on fixtures only (section 13): no training data is generated. Status notes of 1 Dec (after the build) mark the sentences of sections 0, 5 and 10b that described the code before TODO-1 to TODO-4 were done. It turns the plan's K2 row
(`docs/training-data-plan-p1-30nov2026.md` section 2: "K1 frames x invented names x amounts x TradeVocab goods x time words;
45%; <= 60 rows per frame; Claude writes the generator code only") into a buildable specification. Input form for the
frames: `docs/k1-frames-form-01dec2026.md`.
Revised 1 Dec 2026 after the independent review; it follows decision D36 a-e of `docs/decisions-01dec2026.md` (owing statements
are not to_get/to_give; K2 rows are `claude-input` with `label=owner`; cap = min(60, 5 percent of the cell); names are
`{NAME}`; the run path is `hudhud_cycle.sh`, never the bare gate).
The repo paths in this file carry an internal name: strip them before any part of it goes to an outside AI. The app's name is
not used in the text.

Tags: [V: file] = read or measured in the repo on 1 Dec 2026. [A] = assumption (a design choice or an estimate, not verified).
"TODO-n" = a code change listed in section 10b with the test that must hold it (written as "NOT made here"; TODO-1 to TODO-4 are built since 1 Dec 2026, section 13).

## 0. Facts first (checked 1 Dec 2026)

| Fact | Figure | Tag |
|---|---|---|
| Pilot pool targets | ur-Latn 6,000 rows, en 3,000 rows | [V: training-data plan section 2] (the sizes themselves are [A] there) |
| K2 limits | plan: at most 45% of the pool, at most 60 rows per frame. D36c: the cap is min(60, 5 percent of the cell) (the plan's own stop rule "one frame > 5% of a cell" wins); the 45% is read as "up to 45%, real yield from the dry run" | [V: plan section 2 and section 6; docs/decisions-01dec2026.md D36c] |
| What 40 frames can reach | 30 ur-Latn frames x 60 = at most 1,800 rows = 30% of 6,000; 10 English frames x 60 = at most 600 = 20% of 3,000 (an upper bound: the cell rule of section 2.4 only lowers it). The 45% (2,700 and 1,350) would need 45 and 23 frames | arithmetic on the two lines above |
| Cycle additions format | `language<TAB>meaning<TAB>sentence<TAB>source<TAB>class`, exactly 5 columns | [V: scripts/hudhud_cycle.py, `read_additions`] |
| Allowed sources today | `claude-input`, `checklog-class`, `synthetic`, `pair`; there is NO `owner-written` (that wording appears only in `docs/hudhud-data-manifest.tsv` rows for the dev sets) | [V: scripts/hudhud_cycle.py `SOURCES`; docs/hudhud-data-manifest.tsv lines 32-33] |
| Claude-input counting | EVERY additions row is Claude-input: `VERIFIED_NON_CLAUDE_SOURCES` is empty, so `is_claude_input` is true for any source and any class (an unknown or misspelt source included); a declared `parent=owner\|human\|shopkeeper\|open\|dataset\|second-person` (`NON_CLAUDE_PARENTS`) is only reported as unverified and never removes the tag (fix of 1 Dec 2026; before it a `pair` row with such a parent was not counted) | [V: scripts/hudhud_cycle.py `is_claude_input`, `NON_CLAUDE_PARENTS`, `class_tokens`] |
| Label basis tokens | class cell `label=rule|human|owner|annotation` accepted; `label=claude|ai|model|llm|assistant` refused by the gate; the ledger check refuses a Claude-input row with no `label=` | [V: scripts/hudhud_cycle.py `read_additions`; scripts/hudhud_claude_input_ledger.py `label_problems`] |
| Who enforces the D25 ledger | ONLY `scripts/hudhud_cycle.sh`: it runs the gate (`--sealed` goes to the gate AND the ledger), then, when the additions hold Claude-input rows, `hudhud_claude_input_ledger.py --check` with `--sealed`, `--reserve`, `--generative`; the ledger FAILS when no protected folder is given. The bare `hudhud_cycle.py gate` does NOT run the ledger and `--reserve`/`--generative` do not exist there | [V: scripts/hudhud_cycle.sh lines 33-37 and the D25 block; scripts/hudhud_claude_input_ledger.py `check`] |
| What the gate refuses besides leaks | a `meaning` that is not in the engine's meaning table (`engine.meanings`), so a row meaning KOI NAHI or CLARIFY cannot pass the gate; the ledger does NOT read the meaning column | [V: scripts/hudhud_cycle.py `gate`; scripts/hudhud_claude_input_ledger.py `read_rows`] |
| Hard-negative rows of `hudhud_pairs.py` | Status 1 Dec (TODO-2 done): `adds.append((lang, to, new, "pair", pair_class(rule, pid)))`: class is `pair:<rule>;label=rule` plus `;parent=<id>` when the source row had an id. The row is Claude-input (always) and passes the ledger's label check. Before TODO-2 the class was `pair:<rule>` with no `label=` and no `parent=`, so the ledger refused it while the bare gate let it in | [V: scripts/hudhud_pairs.py `generate`; scripts/hudhud_claude_input_ledger.py `label_problems`] |
| Sealed-set reader | fixed: `hudhud_sets.sealed_records` and the ledger's `protected_lines` both read the `sentence` column BY HEADER NAME (a file with tabs but no header with `sentence` is refused) | [V: scripts/hudhud_sets.py `sealed_records`; scripts/hudhud_claude_input_ledger.py `protected_lines`] |
| Near-duplicate rule | `near_key` (names of the 10 test-book names and 5 name phrases, test-book goods, and ALL digit runs masked) then character 3-grams, Jaccard >= 0.80 | [V: scripts/hudhud_sets.py `near_key`, `_grams`, `NEAR_JACCARD`] |
| Gate compares which pairs | only pairs from DIFFERENT families (`if fam2 == fam: continue`); two additions are compared only by exact key ("the same sentence as additions:n") | [V: scripts/hudhud_sets.py `near_duplicates`; scripts/hudhud_cycle.py `gate`] |
| Measured Jaccard on invented one-word changes (ran `near_key` and `_grams` on 6 invented pairs) | name change only (literal names) 0.54; amount digits only ("500" vs "1500", or with {NAME}) 1.00 after masking; "ne" vs "ko" 0.64; adding "nahi" 0.71; "5 hazar" vs "500" 0.68; "5k jazzcash se" vs plain 0.38 | [V: run 1 Dec 2026 with PYTHONDONTWRITEBYTECODE=1 against scripts/hudhud_sets.py] |
| Amount skeletons after masking | the 11 Roman Urdu amount forms of section 1 give 9 distinct `near_key` skeletons ("500" and "1,500" collapse; "5k" becomes `0k`); the 7 English forms give 5 ("500", "1500" and "5,000" collapse) | [V: run 1 Dec 2026, `near_key` on "{NAME} ne <form> diye" and "{NAME} paid me <form>"] |
| Name rule of the gate | a Latin word of 3+ letters with a capital first letter is refused unless in `ALLOWED_WORDS`; the 10 test-book names (Ali, Raza, Bashir, Ahmad, Tariq, Butt, Naeem, Khan, Saleem, Kamran) and the test-book goods are refused in any case. `_GOODS_WORDS` has 10 entries: 6 Latin words (Urea, DAP, Sugar, Paracetamol, Atta, Ghee) and 4 more spellings of urea in Urdu, Arabic-letter, Hindi and Bengali script; the bank writes `{NAME}` and `{ITEM}` | [V: scripts/hudhud_cycle.py `name_problem`; scripts/hudhud_sets.py `_NAME_WORDS`, `_GOODS_WORDS` (10 entries), `_NAME_PHRASES`] |
| How the engine reads names and numbers | `{NAME}`, `{ITEM}` become placeholder words and every all-digit word becomes one number token; "hazar", "lakh", "5k" stay words | [V: shared/.../data/HudhudSense.kt `placeholders`, `features`] |
| Trade goods | 25 `vocab_<trade>_starters` string arrays (English 234 items, 206 distinct lower-cased; Roman Urdu 234 items, 208 distinct) and 25 `vocab_<trade>_items` arrays (75 items in each language). Items that contain a test-book word and would be refused by the gate: starters 5 (English) and 4 (Roman Urdu); items 4 (English) and 3 (Roman Urdu) | [V: counted 1 Dec 2026 by parsing app/src/main/res/values/strings.xml and values-b+ur+Latn/strings.xml with `hudhud_sets._NAME_WORDS/_GOODS_WORDS`] |
| One-word partner rules that exist | `RULES` in `hudhud_pairs.py` match only the plain shape `{NAME} ko|ne|se (\d[\d,]*) (diye|diya|liye...)` (and English "gave {NAME} N" / "{NAME} gave me N"); "5 hazar diye" or "diye by jazzcash" do not match. Two of the side rules change TWO words ("se ... liye" -> "ko ... diye"; English reorder) | [V: scripts/hudhud_pairs.py `RULES`] |
| Rights rows | register ends at RS-34; RS-35 (K1) and RS-36 (K2) are named in the plan but not yet in the register | [V: docs/hudhud-rights-register.tsv] |
| to_get / to_give | READ questions in the bank ("how much do customers owe me in total"); an owing STATEMENT is not one of them (D36a) | [V: shared/src/jvmSharedTest/resources/hudhud/bank.tsv lines 157-163; docs/hudhud-label-map.tsv; docs/decisions-01dec2026.md D36a] |

## 1. Inputs

| Input | File (proposed) | Content | Notes |
|---|---|---|---|
| K1 frames | `docs/hudhud-k1-frames.tsv` | one row per frame, header by name: `frame_id, form_row, language, text, meaning, payer, status, ambiguity, partner_of, situation, note` with the owner's labels mapped from his Roman Urdu codes by the table in section 3 | Typed up from the owner's form without changing a label. `frame_id` = `F001..F040`; `situation` = the short name of the form row's hint (for example `owing-statement`, `ne-cash`), copied from the form, never invented. Slots in `text`: `{N}`, `{AMT}`, `{GOODS}`, `{WHEN}`, `{CH}`; a frame may name a second-currency word (dollar, riyal, dirham) next to `{AMT}` |
| K3 frames the owner approved | `docs/hudhud-k3-frames-approved.tsv` (optional) | same header as K1, `frame_id` = `G001...`, labels typed by the owner, never by the model that drafted the frame | The plan's K2 row names this input ("K3 frames the owner approved"). If the file is absent K2 runs on K1 only. Same loader, same tests, own 60-row budget per frame; its rows are Claude-input like the rest and carry their own `situation` [A: a K3 frame is model-drafted text; the owner approves and labels it] |
| Lexicon | `docs/hudhud-k2-lexicon.tsv` | one table, columns `kind, language, form, value, tense, family, source, note`; kinds: `name`, `amount`, `currency2`, `time`, `channel`, `protected`, `variant` | One file, version-controlled, so the noise layer and the generator share the same protected list. EVERY row carries `source`: `own` (written for this project) is the only value allowed in this PUBLIC file. See the Dakshina rule below |
| Invented names | kind `name` | 40 or more lower-case invented first names, none of the 10 test-book names, none a real customer's [A] | Used only if the owner later asks for `--names literal`; v1 writes `{NAME}` (section 2.2) |
| Goods | read from the repo, not copied | `vocab_<trade>_starters` and `vocab_<trade>_items` arrays of `app/src/main/res/values/strings.xml` (English) and `app/src/main/res/values-b+ur+Latn/strings.xml` (Roman Urdu); parsed with `xml.etree`. `TradeVocab.kt` reads these arrays at run time and cannot be called from Python | Lower-cased; items containing a test-book word dropped from BOTH array kinds (starters 5 en / 4 ur-Latn, items 4 en / 3 ur-Latn today); each kept with its trade key so the sidecar `trade` column is filled. Rights: RS-03 for TradeVocab words [V: plan], RS-36 for the generator |
| Amount forms | kind `amount` | form patterns with an integer value and a `family`: `digits` ("500", "1500", "1,500"), `k` ("5k"), `hazar` ("5 hazar", "paanch hazar", "dhai hazar"), `lakh` ("2 lakh", "do lakh", "sawa lakh"), `words` ("paanch sau"); English "5k", "5,000", "5 thousand", "two thousand", "2 lakh" | The value of each form is stored in the lexicon and is the only source of the sidecar `amount`; a parser round-trip test holds them equal (T9). A frame that holds a literal amount in one family (the owner's rows 23-26 and 40 write one example amount in the style they teach) is read as "`{AMT}` restricted to that family"; every other frame's `{AMT}` draws from all families of its language |
| Second currency | kind `currency2` | `dollar`, `riyal`, `dirham` (and English plurals) | Only a frame whose ambiguity is CURRENCY uses them (section 3) |
| Time words | kind `time` | `aaj subah`, `kal`, `parso`, `pichhle hafte`, `agle hafte`, `Friday`... each with `tense` = past / future / either | Past-only words go only with DONE (and NEGATED/QUESTION/CONDITIONAL), future-only with FUTURE (and the same three); `either` words ("kal", "parso") only when the frame text already holds a tense-marked verb, never alone [V: docs/hudhud-annotation-guide.md section 3 says a no-verb "kal" is a guess]. A pair whose two frames differ in the tense verb (dega / diya) takes only `either` words or none |
| Channel words | kind `channel` | jazzcash, easypaisa, bank transfer, cheque, "bank mein jama"; English "jazzcash", "easypaisa", "bank transfer", "cheque" | Wallet words [A] (plan section 1b says "wallet words [A]") |
| Variants | kind `variant` | spelling variants for the K7 noise layer (rupay/rupaye, paise/paisay/pese, par/pe, jazzcash/jazz cash, hisaab/hisab) | `source = own` only in v1 (the Dakshina rule below) |
| Excluded situations | `docs/hudhud-k2-excluded-situations.txt` (optional; git-ignored, owner-only, never committed) | one situation tag per line, TAGS ONLY, written by the owner after the comparison of section 7b | The generator drops every row whose `situation` is listed; this is the only way exam knowledge reaches K2, and it carries no sentence |
| Seed | CLI `--seed` | integer, default 20261201 [A] | Section 6 |

**Dakshina and any other share-alike or in-house-only source (D36d; `docs/k3-k4-source-check-01dec2026.md` section 2(4)).**
Dakshina is CC BY-SA 4.0. A variant table derived from it is Adapted Material and must stay out of every public repo, out of the
app and out of every training row. So: (1) `docs/hudhud-k2-lexicon.tsv` is in a public repo and holds `source = own` rows only;
(2) a Dakshina-derived variant (or a UCI-derived one) lives only in a git-ignored private file outside the repository, with its
`source` tag (`dakshina`, `uci`), read by nothing in the pipeline; (3) the loader refuses the lexicon if any row has a `source`
other than `own`, and the noise layer K7 uses only `own` variants (v1: UCI counts may rank own variants in-house, never add one);
(4) no K7 noise row, and no K2 row, is ever produced from a Dakshina-derived variant (test T19).

The generator reads ONLY: the frames file (and the optional K3 file), the lexicon, the optional excluded-situations file, and the
two `strings.xml` files. It has no argument that takes a sealed folder, an exam file or a prompt file, and it never opens a path
outside the repository checkout (test T8). This keeps the leak firewall of the plan (section 2, "Leak firewall" item 1) true by
construction. (The checks against the sealed and reserve sets are done by `hudhud_cycle.sh` and the ledger, which are given those
folders on the owner's PC: section 4.)

## 2. How a frame expands into rows

### 2.1 Steps (per frame)

1. Parse the frame text; list its slots. A frame with no slot expands to itself only (1 row).
2. For every slot, list the allowed values: amounts from the `amount` forms of the frame's language and family (section 1);
   goods from the trade lists (language-matched); times by the tense rule in section 1; channels from the `channel` kind; a
   second-currency word only for an ambiguity-CURRENCY frame. A frame whose status is CONDITIONAL or QUESTION takes time words of
   any tense only if a tense-marked verb is present.
3. Build candidate combinations (cross-product, capped at 400 candidates per frame before the filters, [A]), shuffled with the
   seeded generator (section 6).
4. Fill the text, lower-case it (the bank is written in small letters), collapse spaces.
5. Run the filters of section 4 in order (exact key, then within-frame 3-gram rule); stop at the frame's cap (section 2.4).
6. Give each surviving row its sidecar record (section 7) and its labels (section 3).
7. Pair each row with its hard-negative partner (section 5). Pair rows count inside a frame's budget (section 2.4).
8. Hand the rows to the noise layer K7 (section 6b), which may add noisy COPIES of clean rows up to its limit.
9. Split the rows into the three output buckets of section 7 (bank rows, non-bank rows, pair rows) and write the run commands.

### 2.2 Names: {NAME} (D36c)

The bank writes `{NAME}` and `{ITEM}` and the engine turns them into placeholder words before reading, and the gate refuses
capital words and test-book names [V: section 0]. So v1 writes `{NAME}` for `{N}` (the frame's goods slot becomes a real
lower-case goods word: goods words are NOT masked by the gate except the test-book ones; use `{ITEM}` when the frame wants a
masked good [A]). A literal lower-case name mode (a name from the lexicon, never a test-book name, never a capital letter) is NOT
part of v1: it would be added only if the pilot student reads raw text without masking, which is unknown until its input path is
fixed [A].
Consequence worth stating plainly: with `{NAME}` a frame gains NOTHING from names, because the 3-gram key masks names anyway
(and measured Jaccard of two rows that differ only in digits is 1.00, section 0). Variety must come from the amount FORM
(not the digits), the goods, the time word and the channel.

### 2.3 Realistic yield [A]

Let a = distinct amount skeletons that survive masking (digits collapse to one token, so only forms with a different word
shape count: measured 1 Dec 2026 on the lexicon forms of section 1, 9 in Roman Urdu and 5 in English [V: section 0]; a frame
restricted to one family, such as rows 23-26, has fewer), g = goods words used by the frame (0 if no goods slot; up to 10
sampled [A]), t = time words allowed (0-6), c = channels (0-5). A frame with only `{N}` and `{AMT}` can give at most about a
distinct rows (9 in Roman Urdu, 5 in English); a frame with goods and a time word reaches its cap easily. So the 40 frames will
not give 40 x 60; a rough planning figure is 600 to 1,200 Roman Urdu rows and 150 to 350 English rows [A], to be replaced by the
measured figure. That figure is the first thing to produce: `--dry-run --report` writes it (D36c: "up to 45 percent, real yield
from the dry run"). Whether a SECOND round of frames is needed is decided after that report, not before; if the yield is too
low the answer is more frames, not weaker de-duplication.

### 2.4 The cap (D36c: min(60, 5 percent of the cell))

- Per frame: at most 60 rows in all, counting everything that carries that `frame_id`: clean rows, hard-negative partners that
  count against it (below), and K7 noisy copies [A: the plan does not say what the 60 counts; this is the strict reading].
- Per cell: the plan's monoculture stop is "one frame > 5% of a cell" [V: plan section 6]. So a frame supplies at most
  `floor(0.05 x cell target)` rows to one cell. With the plan's section 3 targets: ur-Latn AGRI, MEDICAL, KIRYANA, WHOLESALE
  (400 rows) 20 per frame; the other 21 trades (150) 7 per frame; trade-neutral (1,250) 62, so the 60 cap applies; English
  trade cells 7 (150) and 3 (60); English trade-neutral (1,140) 57. A row's cell is its goods word's trade (sidecar `trade`), or
  trade-neutral when it has no goods word. The cell targets are constants of the generator copied from the plan [A], and a test
  compares them with the plan table (T4). The effective cap of a frame is therefore min(60, 5% of the cell) per cell and 60 in all.
- Which frame's budget a partner row uses: a partner row that comes from an OWNER partner frame (section 5, source 1) carries and
  counts against its own frame's `frame_id`; a partner made by a code rule (section 5, source 2) carries and counts against the
  frame of the row it partners (its parent). A pair is kept or dropped together: it is kept only if BOTH budgets (and both cells)
  have room, otherwise both rows are dropped and the next candidate is tried (T6).
- Pool share: `--pool-ur 6000 --pool-en 3000` give a ceiling of floor(0.45 x pool) K2 rows per language (2,700 and 1,350). The
  generator refuses to write more and prints the share it reached. With 40 frames the cap per frame is the real limit
  (section 0); the 45% is not reached.

## 3. Labels: carried, never invented

The owner's form codes map to canonical values by this table and nothing else (the loader refuses any other code):

| Form | Owner code | Canonical |
|---|---|---|
| Meaning | GAYE / MILE / LENE / DENE / KOI NAHI / PATA NAHI | `entry_gave` / `entry_got` / `to_get` / `to_give` / `none` (not one of the four) / `?` (ambiguity OTHER) |
| Kis ne diya (payer) | DUKAAN / PARTY / KOI NAHI / PATA NAHI | `SHOP` / `PARTY` / `NONE` / `?` (ambiguity PAYER_PAYEE) |
| Status | HUA / HOGA / NAHI HUA / AGAR / SAWAL / PATA NAHI | `DONE` / `FUTURE` / `NEGATED` / `CONDITIONAL` / `QUESTION` / `UNSTATED` (ambiguity STATUS) |
| Ibham (ambiguity) | blank or NONE / PERSON / CURRENCY / AMOUNT / PAYER_PAYEE | the same word (blank = `NONE`) |

- Every row copies its frame's `meaning`, `payer`, `status` and `ambiguity` byte for byte. The generator has no function that
  computes, infers or defaults any of them; a frame missing one is refused with its `frame_id` (the owner's form says PATA NAHI
  explicitly where he does not know).
- Consistency rules the loader enforces (the owner's own codes are returned, never repaired): GAYE and MILE need status HUA
  (only DONE can open an entry); LENE and DENE need status SAWAL (they are the READ questions "kitna lena / dena hai", D36a);
  a STATEMENT of an owing ("{N} se 500 lene hain", "{N} ko 500 dene hain") is meaning KOI NAHI with status HOGA; any PATA NAHI
  cell requires the matching ambiguity (STATUS, PAYER_PAYEE, OTHER) and a typed ambiguity that disagrees with a PATA NAHI cell is
  returned. A frame that is a question about ONE named person's balance ("{N} ko kitna dena hai?") is KOI NAHI + SAWAL (it is a
  party-balance question, not one of the four pilot meanings [V: docs/hudhud-annotation-guide.md section 2; docs/hudhud-label-map.tsv
  `party_balance`]).
- Ambiguity (label schema rules 1 and 3 [V: docs/label-schema-30nov2026.md]): a frame with a second currency (CURRENCY), with
  two persons (PERSON, "even when it names who paid"), with two different amounts (AMOUNT) or with an unclear payer/payee
  (PAYER_PAYEE) is a CLARIFY row: the sidecar `expected` is `CLARIFY` (the expected answer is a question back, never a guess), the
  row is a non-bank row, and the loader refuses a frame that needs one of these ambiguities but has the column blank only where it
  can see it: a second-currency word in the text with ambiguity NONE, or two `{N}` slots with ambiguity NONE (T1). Nothing is
  repaired: the frame goes back to the owner.
- Derived fields: `payee` is the mirror of `payer` [V: label schema: never SHOP and SHOP, never PARTY and PARTY]; `cash_direction`
  is derived by the label schema's own rule only when status is DONE (payee SHOP -> IN, payer SHOP -> OUT; any ambiguity ->
  CLARIFY) [V: docs/label-schema-30nov2026.md]; `currency` is `SECOND` for ambiguity CURRENCY, `NONE` for a frame with no amount
  slot, else `BOOK`; `expected` is CLARIFY for any ambiguity, else DRAFT (entry_gave/entry_got with DONE), ANSWER (to_get/to_give
  with QUESTION) or NO_ENTRY; all by one small table lookup, tested against the schema's rows, never typed.
  `party` and `amount` are SLOT VALUES the generator inserted (name or `{NAME}`, amount integer from the lexicon), mechanical,
  not judgement [A: if the owner or a reviewer prefers, these two columns can be left blank in K2].
- `payer` for non-DONE frames keeps who WOULD pay [V: label schema, payer row].
- Two output buckets by meaning (this is where the old text was wrong):
  - BANK rows (additions file, gate-able): `entry_gave` / `entry_got` with status DONE, and `to_get` / `to_give` with status
    QUESTION (the true asks of D36a: "mujhe kitna lena hai?"). Source `claude-input`, class `k2:<frame_id>;label=owner`
    (D36b; the owner typed the label, a person, D25 a).
  - NON-BANK rows (a meaning the engine's table does not hold): meaning `none` (promise, refusal, condition, a question about
    whether something happened, an owing STATEMENT with status FUTURE) and every CLARIFY frame. They are NOT bank rows (a RULES
    matter, same as `hudhud_pairs.py` "not"/"future" [V]); the gate would refuse their meaning. They are written to the
    non-bank file and leak-checked by the route of section 4b; they are never passed to `hudhud_cycle.sh`.

## 4. De-duplication and the leak run

| Step | Rule | Why | Tag |
|---|---|---|---|
| 1 exact | `key_indic(text)` equal to a row already accepted (any frame): drop; same function the gate uses when recipe >= 2 | The gate refuses "the same sentence as additions:n" | [V: hudhud_cycle.py gate] |
| 2 within one frame | drop a candidate whose `near_key` equals, or whose 3-gram Jaccard (`_grams(near_key)`) is >= 0.80 with, an already accepted row of the SAME frame, EXCEPT its own hard-negative partner (and the partner's rows) | The gate does not compare rows of one family, and masking makes digit-only variants Jaccard 1.00, so without this rule 60 rows of one frame can be one sentence 60 times | [V: gate skips same family; measured 1.00]; the rule is new design |
| 3 across frames | exact duplicates dropped (first frame in `frame_id` order keeps it); near duplicates (>= 0.80) between rows of DIFFERENT frames are reported, not dropped, unless one is a pair partner of the other (never touched) | Two owner frames may legitimately share a skeleton; the report shows it | [A] |
| 4 bank rows against the measured and protected sets | the documented run is `scripts/hudhud_cycle.sh` (below), NEVER the bare `hudhud_cycle.py gate` | Only the script enforces D25: the gate with `--sealed`, then the ledger with `--sealed --reserve --generative` | [V: hudhud_cycle.sh; D36e] |
| 5 non-bank and pair rows | the same checks as step 4, by the route of 4b | D36e: non-bank rows and pair rows pass the same gate and ledger | [V: D36e]; the route is new design |
| 6 stop rule | any pool row near a sealed sentence: drop it; more than 0.5% near: stop the generator and find the cause | Plan section 6 | [V: plan; the 0.5% is an assumption there] |

The pairwise check in step 2 is O(n^2) per frame, at most 400 candidates: milliseconds. It imports `near_key` and `_grams` from
`scripts/hudhud_sets.py` (as the ledger check does, "imported, not copied" [V: ledger docstring]) so the rule cannot drift.

Short sentences: for a 4-word frame a one-word change gives 0.38-0.71 (section 0), below 0.80, so step 2 keeps genuinely
different rows; for longer frames (8+ words) a one-word change can reach 0.80 and step 2 will thin them: expected, and reported.

**The documented run path (bank rows and pair rows), on the owner's PC:**

```
scripts/hudhud_cycle.sh --additions build/hudhud-k2/k2-additions.tsv --sealed <sealed dir> --reserve <reserve dir> [--generative <C5 training dir>] --out build/hudhud-k2/cycle
```

`--sealed` goes to the gate and the ledger; `--reserve` and `--generative` go to the ledger (`--generative` only when a ladder
rung C5 training file exists; otherwise the run record says "no C5 file yet"). All three folders are outside the repository
(D12, D18). Without them the ledger refuses (exit 2), which is the intended behaviour. The bare gate is not used for any K2 file,
not even "to look quickly": a pass of the bare gate proves nothing about D25.

### 4b. Non-bank rows: the same leak checks (D36e, test T18)

The gate refuses the meaning of a non-bank row, so the gate cannot be the run path for that file. The route, with no code change
today:
1. The generator itself, importing `hudhud_sets` (`records`, `key`, `near_duplicates`, the same functions the gate uses), checks
   every non-bank and pair row against the heldout, owner and review sets: exact key and 3-gram Jaccard >= 0.80; a hit is dropped
   and counted in the report (the stop rule of step 6 applies).
2. `python3 -I scripts/hudhud_claude_input_ledger.py --check --additions build/hudhud-k2/k2-nonbank-additions.tsv --sealed <dir>
   --reserve <dir> [--generative <dir>]` on the owner's PC: exact and near checks against the sealed, reserve and generative files
   and the label-basis check (every row has `label=owner`). The ledger reads no meaning, so it accepts the file.
3. The non-bank file is NEVER passed to `hudhud_cycle.sh` or the bare gate; a test asserts that the gate refuses it, so nobody
   mistakes a gate refusal for a leak (T18).
TODO-1 (section 10b) replaces item 1 by the gate's own code (`gate --leak-only`), so one function does the work for both files.
Until the owner has run item 2 with the three folders, no non-bank row counts as checked, and the K1 form must not say so.

## 5. Hard-negative pairing

Three sources, none of which invents a label:
1. **Owner partner frames.** In K1, a row whose `partner_of` names an earlier frame is its partner with its OWN human labels. The
   loader compares the two texts as token lists (a token is a word or a whole slot such as `{AMT}` or `{GOODS}`): they must differ
   in exactly ONE token (one word changed, one word added or removed, or one slot swapped for another slot or a word), and the slots
   they share must be the same slots. A pair that differs in more than one token, or in a slot that is not shared, is NOT repaired:
   the `partner_of` link is refused, the report lists both frame ids and the difference, and BOTH frames stay in as ordinary frames
   (no row is lost; the pair does not count toward the form's pair minimum until the owner rewrites one frame).
   For a pair the generator fills the slots the two frames share with the SAME values (same `{NAME}`, amount, goods, time word);
   a slot that exists in one frame only is the differing token (for example `{GOODS}` against `{AMT}`) and is filled from its own
   list. A pair whose two frames differ in the tense verb (dega / diya) takes only `either` time words or none (T10).
   Both rows are tagged with a shared `pair_id`.
2. **Code rules from `scripts/hudhud_pairs.py`.** For rows of the plain digit shape, the generator IMPORTS `partners()` (a pure
   function; it does not run the script's command line) and gets the ne/ko/se side flip, the "nahi" and the "dega/dunga" partners
   with their rule labels. The generator writes the partner row itself: bank partners (a bank meaning) go to the additions file with
   `source = pair`, class `pair:<rule>;label=rule;parent=<id of the K2 row it partners>`; partners with no bank label (not,
   future) go to the rules file. The `label=rule` token is true: the label is made by a rule of `RULES` that the owner read and
   approved as a kind [V: D34 for the relabel rules; the pair rules are the script's own, reviewed 26 Nov, [A] that the owner must
   confirm them as a rule family before they count as `rule`]. `parent=<id>` is accepted by `class_tokens` (a `key=value` token);
   every `pair` row counts as Claude-input whatever its `parent=` says (and an id is not one of `NON_CLAUDE_PARENTS` anyway), which is the honest count (its parent is a
   Claude-input K2 row). Two side rules of the script change two words, so the one-token rule of source 1 does not apply to code
   partners; they are listed in the report with their token distance.
   TODO-2 (section 10b) is DONE (1 Dec 2026): the script's own command line now writes `pair:<rule>;label=rule` and, when an id was given, `;parent=<id>` (`pair_class` in `scripts/hudhud_pairs.py`).
3. **No other partner is invented.** If neither exists, the row has no partner and the coverage report lists it.
Pair rules: a pair is never de-duplicated against itself (section 4); never separated by the cap; the noise layer never touches
the token in which the two differ (it is added to the row's `diff_tokens`, protected).
The pairs `hudhud_pairs.py` cannot write (amounts as words, goods vs cash, channel words, lena vs dena) are exactly the ones the
owner's `Jori` column supplies; this is why the form asks for at least 5 UR and 2 EN pairs.

## 6. Determinism and the noise layer K7

Determinism: one `random.Random` per frame seeded from `sha256(seed || frame_id)` (NOT Python's `hash()`, which changes between
runs); candidates sorted before shuffling; output sorted by (language, frame_id, row index); no set iteration order in output. Same
seed and same inputs give a byte-identical file (T3); the sha256 of each output goes into `k2-manifest.tsv`.

### 6b. Noise (K7 limits, from the plan)

| Rule | Limit | Tag |
|---|---|---|
| Share | at most 30% of rows noisy, overall and per frame; noise is added as COPIES of clean rows inside the frame's cap | [V: plan K7 row "<= 30% of rows noisy"] |
| Operations | (a) spelling variant of a non-protected word from the lexicon `variant` table, rows with `source = own` ONLY (rupay/rupaye/rupee, paise/paisay/pese, par/pe, jazzcash/jazz cash, hisaab/hisab); (b) amount form swap that keeps the VALUE (500 <-> paanch sau, 5000 <-> 5k <-> 5 hazar), checked by the lexicon value; (c) split or join of a non-protected word ("jazzcash" <-> "jazz cash", "baad mein" <-> "baadmein"). At most 2 operations per row | [A: list]; ASR evidence for split and spelling noise [V: plan section 1c] |
| NEVER touched (protected) | the case markers ne, ko, se (and Urdu-script and Devanagari equivalents); negation (nahi, nahin, na, mat; English not, no, never, n't); every tense or aspect word (diya diye di liya liye li kiya, dega degi dunga dungi denge lega lunga, hai hain tha thi the hoga hogi, lena dena lene dene milna; English gave give given paid pay will would did got owe owes received); the question mark and question words (kya, kitna, kitne, kab, kaun, did, does, how much); condition words (agar, to, if, then); who-pronouns (main, maine, mujhe, usne, unhon, I, me, he, she, they); udhaar, qarz, baqi, wasool, wusool, adaigi, jama (the relabel rules of D34 [V]); the time word and its tense; the placeholder tokens; the token(s) where a hard-negative pair differs; the digits' VALUE | [V: plan K7 "never touches ne/ko/se, nahi, tense words"]; the longer list is the design's [A] |
| Source of variants | only `source = own` variants; a variant with any other source tag (`dakshina`, `uci`) is refused by the loader and never makes a noisy row (D36d; T19) | [V: D36d; docs/k3-k4-source-check-01dec2026.md section 2(4)] |
| Script-mismatch copies (Urdu script, Devanagari) | NOT in K2 v1; a separate side set of at least 300 rows [V: plan section 4] needs its own transliteration table that maps the protected words one-to-one; named K7b, later | [A] |
| Invariance check inside the generator | after each noisy copy, replace every non-protected token by `_`; the result and the protected-token sequence, the amount value and the question mark must equal the clean parent's; else the copy is discarded | the guard behind T2 |
| Owner's own voice track (RS-43) | separate: he reads 40 invented TRAINING sentences, Whisper on his PC transcribes; those transcripts enter as K7 rows from a person, not from this generator | [V: plan K7 row] |

## 7. Output: files, columns, tags

Folder: `build/hudhud-k2/` (the cycle's own rule: outputs under `build/`, never written into the repository before apply [V:
hudhud_cycle.py gate: "--out must be a folder under build"]).

| File | Columns | Goes to |
|---|---|---|
| `k2-additions.tsv` | the cycle's five: `language, meaning, sentence, source, class` | BANK rows (section 3) and bank pair rows: `scripts/hudhud_cycle.sh --additions` (section 4), never the bare gate |
| `k2-nonbank-additions.tsv` | the same five columns; `meaning` = `none` or `clarify`; source `claude-input`, class `k2:<frame_id>;label=owner` | the ledger check and the generator's own measured-set check (section 4b); NEVER `hudhud_cycle.sh` |
| `k2-rules.tsv` | `language, sentence, what the rules must answer, rule` (the layout `hudhud_pairs.py --rules` writes) | a test the lead writes beside the rule that holds it; never the bank (lesson 166 [V: hudhud_pairs.py docstring]) |
| `k2-sidecar.tsv` | header read by name: `id, language, script, task, status, family, angle, noise, trade, country, source_kind, rights_id, frame_id, generator_version` (the plan's sidecar, section 4) plus `situation, bucket, expected, meaning, payer, payee, transaction_status, ambiguity, cash_direction, currency, party, amount, pair_id, noise_ops, seed, text_sha256`; one line per row of ALL files above | the pilot student's reader and the coverage report; `frame_id` is the family for the calibration split [V: plan section 4] |
| `k2-situations.txt` | one `situation` tag per line, unique, no sentence | the owner, for the comparison of section 7b |
| `k2-manifest.tsv` | file, rows, sha256, seed, generator_version, frames_sha256, lexicon_sha256 | `hudhud_manifest.py` style check |
| `k2-report.md` | per frame: candidates, kept, dropped by each filter, pairs (and refused links), noisy copies; per language: K2 share of the pool target; per cell: rows against the 5% cap | the owner and the coverage step |

Fixed values of the sidecar for K2 rows: `source_kind = K2` (K1 for a frame's own canonical row), `rights_id = RS-36`
(+ RS-03 when a TradeVocab word is used), `task = money_direction`, `bucket` = `bank` / `nonbank` / `pair`, `country` left empty
in v1 (per-country English currency words are K3/K5's job [A]).

**Source tags (checked in `hudhud_cycle.py`).**
- K2 rows (bank and non-bank), D36b: `source = claude-input`, `class = k2:<frame_id>;label=owner` (plus `;noise=<ops>` on a noisy
  copy and `;pair=<pair_id>` on an owner-pair row). No new tag and no code change. Reason: the sentence skeleton and labels are
  the owner's, but the goods words, name words, amount forms and the code are Claude's, so under D25 (e) the row counts as
  Claude-input and is covered by the ledger's checks [V: docs/claude-input-rows-30nov2026.md]. `label=owner` satisfies the ledger
  rule that a Claude-input row names a non-Claude label basis [V: ledger docstring check 2].
- Hard-negative rows made by a code rule (`hudhud_pairs.partners`): `source = pair`, `class = pair:<rule>;label=rule;parent=<id of
  the K2 row>`; a Claude parent (section 5).
- K1 frames themselves, if the owner wants his own 40 canonical sentences in the pool as human rows: this needs a NEW source tag
  `owner-written` added to `SOURCES` in `scripts/hudhud_cycle.py` (not in `CLAUDE_SOURCES`, class required). That is a small code
  change, NOT made here. Recommendation: do not add it in P1; frames stay frames, and only K2 rows are trained.
- The sealed and reserve firewall: the ledger check runs inside `hudhud_cycle.sh` for the bank file and by hand for the non-bank
  file, with the protected folders on the owner's PC (section 4, 4b).

Gap to state plainly: the cycle's learner has no column for `transaction_status`. For the pilot student the label travels in the
sidecar (and, as a convenience, as `status=DONE` and `payer=PARTY` tokens in the class cell, which `class_tokens` parses and
ignores). The bank-learning cycle itself only learns `meaning`.

### 7b. Situation tag and the comparison with the exam

K2 rows are Claude-input, so `docs/claude-input-rows-30nov2026.md` section 5 applies: every Claude-input row carries its
situation tag, and the tags are compared with the sealed 50 on the owner's PC (a 3-gram check cannot catch a repeated situation).
How: (1) every sidecar row has `situation` (the form hint's short name, section 1) and `k2-situations.txt` lists the distinct
tags; (2) on his PC the owner compares that list with the situation tags of the sealed 50 (tags only; no sentence leaves the
sealed folder, and the generator never reads it); (3) a tag that matches an exam situation goes into
`docs/hudhud-k2-excluded-situations.txt`, and the generator is run again; its rows of that situation are dropped; (4) the run record
(`k2-manifest.tsv` and the cycle manifest) states that the comparison was done and when. Until step 4 is on record, the K2 rows
are not trained. Note: the 40 frames come from the owner's own ideas and the form's hints, so a collision is possible (for
example "ne cash" is a common situation); that is why the comparison is a step, not an assumption.

## 8. Tests (to write with the generator; each named so the standing register can list it)

Convention: the repo's generator scripts carry `--self-test` (`hudhud_pairs.py` [V]); the K2 tests live in
`scripts/hudhud_k2_generate.py --self-test` and in `scripts/hudhud_k2_noise.py --self-test`, run by `python3 -I`.

| Id | Test |
|---|---|
| T1 loader | refuses: an unknown meaning, payer, status or ambiguity code; a blank label cell (a blank AMBIGUITY cell is valid and means NONE, but only when no PATA NAHI cell and no second-currency word and no second `{N}` slot is present); GAYE/MILE with a status other than HUA; LENE/DENE with a status other than SAWAL; an owing statement labelled LENE/DENE; a PATA NAHI cell whose matching ambiguity is not STATUS / PAYER_PAYEE / OTHER; a frame with a non-Latin letter in a ur-Latn or en row; a capital-letter word of 3+ letters; a phone-shaped number; a test-book name or good; the app's internal name; a duplicate frame text; a lexicon row whose `source` is not `own`; a `partner_of` whose texts differ by other than one token (the LINK is refused, both frames kept: section 5) |
| T2 label never changes under noise | property test over all rows and seeds 1..50: for each noisy copy, (meaning, payer, status, ambiguity) equal the parent's, the protected-token sequence equal, the amount value equal, the question mark present exactly when the parent has it, and `hudhud_pairs.partners()` gives the same set of partner labels for parent and copy where it applies |
| T3 deterministic | two runs with the same seed give byte-identical files (sha256 equal); two seeds differ; running in a different working directory or with `PYTHONHASHSEED` changed gives the same bytes |
| T4 cap | no `frame_id` has more than 60 rows in total (clean + partners + noisy); no frame has more than floor(0.05 x cell target) rows in one cell (7 for a 150-row cell, 20 for 400, 3 for an English 60-row cell); the cell targets equal the plan's section 3 table; a frame with 400 candidates stops at its cap; the pool ceiling refuses more than 45% of the stated pool; a code-rule partner counts against its parent's budget, an owner-pair row against its own |
| T5 no row equals a frame outside the cap | (a) no output row still contains an unfilled slot token (`{N}`, `{AMT}`, `{GOODS}`, `{WHEN}`, `{CH}`); (b) no output row is the frame's raw text; (c) a frame appearing twice in the input (duplicate) cannot double its cap: it is refused; (d) rows are never emitted for a frame beyond its cap even when partners and noisy copies are added last |
| T6 pairs | each pair differs in exactly one token; labels equal the two frames' own labels; both present or both absent; the pair is not removed by step 2 of section 4; no K7 operation touched the differing token; a pair that differs in two tokens is refused as a link and both frames stay; a code-rule `pair` row has a `class` starting `pair:` |
| T7 de-duplication | no exact duplicate key in `k2-additions.tsv`; no two non-partner rows of one frame with Jaccard >= 0.80; `scripts/hudhud_cycle.sh` gate step exits 0 on a fixture (run in CI on invented frames with invented `--sealed` and `--reserve` fixture folders under `build/`, and by the owner on real ones); digit-only variants of one skeleton collapse to one row |
| T8 firewall | the generator opens only: the frames file(s), the lexicon, the excluded-situations file, the two `strings.xml`, and its output folder (all `open()` calls recorded and compared); no argument and no source line reads a sealed, reserve or exam path; running with the sealed folder absent works |
| T9 amounts | every `amount` form parses to its lexicon value ("5k" = 5000, "dhai hazar" = 2500, "sawa lakh" = 125000, "paanch sau" = 500) and the sidecar `amount` equals it; a frame restricted to one family only draws that family |
| T10 time words | no past-only time word in a FUTURE frame, no future-only word in a DONE frame, no "either" word without a tense-marked verb; a pair differing in the tense verb takes only `either` words or none |
| T11 names | placeholder mode writes only `{NAME}`; no output word is a capital word the gate would refuse; no test-book name appears |
| T12 noise limits | noisy rows <= 30% overall and per frame; at most 2 operations per row; every protected word of the lexicon and of the frame's own label-bearing words present after noise |
| T13 tags | every `source` is in `hudhud_cycle.SOURCES`; every K2 row's class carries `k2:<frame_id>` and `label=owner`; `hudhud_cycle.is_claude_input` is True for all K2 additions (the count is honest); no K2 row carries `label=claude`; EVERY `pair` row (the generator's and, after TODO-2, the script's own) carries `label=rule` or `label=owner` and a `parent=<id>` that is NOT in `NON_CLAUDE_PARENTS`; `hudhud_claude_input_ledger.label_problems` returns nothing on the whole of `k2-additions.tsv` and `k2-nonbank-additions.tsv` |
| T14 carry | mutation test: change a frame's meaning, payer, status or ambiguity in the input and every one of its rows changes with it; remove one and the generator refuses |
| T15 sidecar | header by name; one sidecar line per row of additions, non-bank and rules; `frame_id`, `situation`, `bucket`, `expected`, `generator_version`, `seed`, `text_sha256` present and consistent |
| T16 goods | goods read from the two `strings.xml` files: 25 starters arrays and 25 items arrays each; items (starters AND items) with a test-book word dropped (5 + 4 en, 4 + 3 ur-Latn today); no capital letter; the trade key kept |
| T17 outsiders | no output row contains the app's internal name |
| T18 non-bank and pair leak checks | fixture with invented sentences: a non-bank row equal to a measured-set sentence, one near (>= 0.80) a fixture sealed sentence, one near a fixture reserve sentence, one clean. The route of section 4b (generator check + ledger) refuses the first three and passes the clean one; the same fixture given to the bare gate or `hudhud_cycle.sh` as a non-bank file is refused for its meaning (so a refusal is never read as a leak result); a pair row near a sealed sentence is refused; after TODO-1 the same fixture passes through `gate --leak-only` with the same verdicts |
| T19 lexicon source | the committed `docs/hudhud-k2-lexicon.tsv` has a `source` on every row and only `own`; the loader refuses a lexicon with `dakshina`, `uci` or a blank source; the noise layer given a variant with source `dakshina` produces no row from it; a grep test finds no Dakshina-derived form in any committed file (the private table is git-ignored and outside the repo) |
| T20 situation | every sidecar row has a non-empty `situation` that appears in the frames file; `k2-situations.txt` equals the distinct set; a tag in the excluded-situations file removes all its rows (and a frame whose every row is removed is reported) |
| T21 run path | the generator's printed commands and section 4 of this design use `hudhud_cycle.sh` with `--sealed` and `--reserve` for any K2 additions file; a lint finds no `hudhud_cycle.py gate --additions` line that names a K2 file in the K1, K2 or K3/K4 documents |

Regression note (owner's rule of 16 Nov and 30 Nov: every bug class and every guard goes in a standing register with its own
test): each test above is a register line `K2-T<n>` in `docs/bug-classes.tsv`, added when the script lands [A: the register's
exact format is read then].

## 9. Files and commands proposed (names only)

| Path | What |
|---|---|
| `scripts/hudhud_k2_frames.py` | reads and validates K1 (and optional K3) frames; maps the owner's Roman Urdu codes to canonical values; T1 |
| `scripts/hudhud_k2_generate.py` | expansion, caps, dedup, pairing, outputs, manifest, report, `--self-test` |
| `scripts/hudhud_k2_noise.py` | K7 operations and the invariance check; `--self-test` |
| `docs/hudhud-k1-frames.tsv` | the owner's frames typed up (rights RS-35) |
| `docs/hudhud-k3-frames-approved.tsv` | optional: K3 frames the owner approved |
| `docs/hudhud-k2-lexicon.tsv` | names, amount forms, second-currency words, time words, channels, protected words, own spelling variants (every row `source = own`) |
| `docs/hudhud-k2-excluded-situations.txt` | optional, git-ignored and owner-only: situation tags to drop, from the owner's comparison |
| `build/hudhud-k2/` | the outputs of section 7 (not committed) |

```
# 1. generate (no sealed path is given to it: the generator never reads one)
python3 -I scripts/hudhud_k2_generate.py --frames docs/hudhud-k1-frames.tsv --lexicon docs/hudhud-k2-lexicon.tsv \
    --out build/hudhud-k2 --seed 20261201 --names placeholder --pool-ur 6000 --pool-en 3000 [--dry-run] [--report]
python3 -I scripts/hudhud_k2_generate.py --self-test
# 2. on the owner's PC: bank rows and bank pair rows, the whole D25 path (gate + ledger + learn + verdict)
scripts/hudhud_cycle.sh --additions build/hudhud-k2/k2-additions.tsv --sealed <sealed dir> --reserve <reserve dir> \
    [--generative <C5 training dir>] --out build/hudhud-k2/cycle
# 3. on the owner's PC: non-bank rows (the cycle cannot take them; section 4b)
python3 -I scripts/hudhud_claude_input_ledger.py --check --additions build/hudhud-k2/k2-nonbank-additions.tsv \
    --sealed <sealed dir> --reserve <reserve dir> [--generative <C5 training dir>]
```

The bare `python3 -I scripts/hudhud_cycle.py gate ...` is not a run path for K2 (C14 below).

## 10. Contradictions and gaps found between the existing documents

| Id | Finding | Evidence | Effect |
|---|---|---|---|
| C1 | K2 cannot reach its 45% with 40 frames: 1,800 of 6,000 (30%) and 600 of 3,000 (20%) at most; the real yield is lower still (section 2.3) | arithmetic on plan section 2 | The 45% is a ceiling, not a target (D36c); other kinds fill the rest, or the owner writes more frames after the dry-run report |
| C2 | Cap 60 rows per frame versus the plan's monoculture stop "one frame > 5% of a cell": in a 150-row trade cell 5% is 7 rows | plan sections 2, 3 and 6 | Decided by D36c: min(60, 5% of the cell); section 2.4 |
| C3 | The plan says K2 multiplies frames by "invented names", but the gate refuses capitalised names and the 10 test-book names, the bank uses `{NAME}`, and the 3-gram key masks names and every digit run | scripts/hudhud_cycle.py `name_problem`, hudhud_sets.py `near_key` | Names add no variety; v1 is `{NAME}` (D36c) |
| C4 | The label schema and annotation guide give "Ali, Ahmad, Bilal" and "Ali Raza, Bashir Ahmad" as the invented names, but those are exactly the test-book names the gate refuses in training additions | docs/label-schema-30nov2026.md header; docs/hudhud-annotation-guide.md section 1; hudhud_sets.py `_NAME_WORDS` | Fine for annotating the exam and dev sets, wrong for K2 data; the lexicon excludes them |
| C5 | The brief for this work says the existing scripts accept an `owner-written` tag; they do not (only `claude-input`, `checklog-class`, `synthetic`, `pair`) | scripts/hudhud_cycle.py `SOURCES` | K2 uses `claude-input` + `label=owner` (D36b); `owner-written` would be a code change |
| C6 | The near-duplicate gate never compares two rows of the same family, and it masks every digit run; so within-pool de-duplication of K2 is not covered by the existing gate | hudhud_sets.py `near_duplicates` | Section 4 step 2 is a new rule |
| C7 | Promises, refusals, conditions, questions about whether something happened, owing statements and CLARIFY rows have no bank meaning: the cycle's gate refuses a meaning outside the engine's table | hudhud_cycle.py gate; hudhud_pairs.py docstring; pilot scope section 2 | They go to the non-bank file and the route of section 4b; the status label travels in the sidecar; the bank learner sees `meaning` only |
| C8 | `docs/label-schema-30nov2026.md` uses `side` for TO_GET / TO_GIVE (who owes) and `payer` for who pays; the plan's K1 line says "side/who paid". The form uses `payer` | label schema section 1 | None if read as `payer`; stated here so nobody mixes them |
| C9 | The label schema had no rule for the status of an owing statement ("{N} se 500 lene hain"), and the pilot scope text called `to_get` "what the shop will get" | label schema section 1; pilot scope section 2 (clarified 1 Dec 2026) | Settled by D36a: an owing statement is meaning `none`, status FUTURE; `to_get` / `to_give` are the READ questions, status QUESTION |
| C10 | The side, "not" and "future" partner rules of `hudhud_pairs.py` match only the plain digit shape (`\d[\d,]*` directly before the verb), so "5 hazar diye" or "diye by jazzcash" get no code partner | scripts/hudhud_pairs.py `RULES` | The owner's `Jori` rows are the only partners for those shapes |
| C11 | RS-35 and RS-36 appear in the plan but not in the rights register (ends at RS-34) | docs/hudhud-rights-register.tsv | Rows to be added with the frames file; no data enters before |
| C12 | Plan text says "5-gram" in places; the code and D26 say 3-gram | plan section 2 item 5; D26 | Already decided (D26): this design uses 3-gram |
| C13 | D34 rule 5 reads "lena hai / milna hai = to_get; dena hai / payable = to_give" without saying question or statement | docs/decisions-01dec2026.md D34; docs/relabel-rule-readout-01dec2026.md rule 5 | Read together with D36a: rule 5 relabels the bank's READ questions; it is not a rule for owing statements. A one-line note in the readout is the owner's to approve [A] |
| C14 | The bare `hudhud_cycle.py gate` neither runs the ledger nor takes `--reserve` / `--generative`; a K2 file that passes it has proven nothing about D25. The earlier text of this design (and of the K1 form) named it as the run path | scripts/hudhud_cycle.py `gate`; scripts/hudhud_cycle.sh | Fixed in sections 4 and 9; test T21 |
| C15 (FIXED 1 Dec 2026 by TODO-2 and the fail-safe Claude-input rule) | `hudhud_pairs.py` wrote `pair:<rule>` rows with no `label=` and no `parent=`: the ledger refused them, the bare gate let them in; and the `parent=` token names a kind of writer, so an id there counts as a Claude parent | scripts/hudhud_pairs.py `generate`; scripts/hudhud_cycle.py `is_claude_input` | Section 5 source 2; TODO-2; T13 |
| C16 | The plan's firewall item 4 still calls the sealed reader a "blocker"; it is fixed (read by header name) | plan section 2 item 4; scripts/hudhud_sets.py `sealed_records` | The plan text is out of date; a change request, not an edit here |
| C17 | A public-repo lexicon would hold variant tables; Dakshina (CC BY-SA 4.0) derived variants must stay out of public repos and training rows | docs/k3-k4-source-check-01dec2026.md section 2(4) | Section 1 Dakshina rule; T19 |
| C18 | The ledger's `parent=` and `label=` are tokens a writer types; nothing proves them | docs/claude-input-rows-30nov2026.md section 6 | Before any training run the owner (or a person he names) reads the rows that declare a non-Claude basis; K2's `label=owner` rows are the owner's own labels, but the person must still read a sample [A] |

### 10b. Code changes needed (written as NOT made; TODO-1 to TODO-4 are built since 1 Dec 2026, see section 13; each has a named test)

| Id | Change | Test that must hold it |
|---|---|---|
| TODO-1 (BUILT 1 Dec 2026, c4da9b5 + review fixes) | `scripts/hudhud_cycle.py gate --leak-only`: skip the meaning-table check and everything after the near-duplicate step; keep name, phone, script, exact and near (measured, sealed) checks; exit 0 or 1; so one function leak-checks bank and non-bank rows | K2-T18 plus a case `leak_only_refuses_near_copy` in `scripts/test_hudhud_cycle.py`; until then section 4b item 1 stands in |
| TODO-2 (BUILT 1 Dec 2026) | `scripts/hudhud_pairs.py`: `--in` reads an optional id column; every `pair` row it writes carries `class = pair:<rule>;label=rule` and, when an id was given, `;parent=<id>` | the script's own `--self-test` (a new check: no additions row without `label=`) and K2-T13 |
| TODO-3 (BUILT 1 Dec 2026) | The K2 scripts of section 9 (generator, frames loader, noise layer) and the register lines `K2-T1`..`K2-T28` | the tests of sections 8 and 12 |
| TODO-4 (BUILT 1 Dec 2026, commit 39d7c6e) | Leak rules of D37 (word Jaccard >= 0.80 and character edit similarity >= 0.85 on `near_key`) in `scripts/hudhud_sets.py` as one function used by the gate, the ledger and `gate --leak-only` (TODO-1), so the rule cannot drift between them | T22 |

## 11. What this design does NOT do

- It writes no label, ever, and trains nothing.
- It never reads the 50 exam situations, Test A, the reserve R or any prompt file; it never contacts an outside service. The only
  exam-related input is the owner's tag list of section 7b.
- Rows go to no outside AI. If a row or prompt is ever shown to one, the internal app name is stripped first (T17 checks the rows).
- Interest (sood) frames are not requested; if one arrives it is labelled as fact only and flagged, and any ruling goes to a
  qualified scholar [V: plan section 6, "Shariah" row].
- The sealed-set reader fix (the blocker of the plan's firewall item 4) is DONE in the code (section 0); the plan text still says
  "blocker" (C16). No training claim before G0 and before the run of section 4 has passed on the owner's PC.

## 12. Additions RECORDED as proposals 1 Dec 2026 (from a checked outside audit; design only, nothing built; brief C16)

Each item was checked against this repo first (grep of docs, scripts and tests: none present). Tags as above.

**12.1 Leak rules (D37).** Section 4 steps 4-6 use three rules against the protected sets, not one: char 3-gram Jaccard >= 0.80 (D26),
word-level Jaccard >= 0.80, character edit similarity >= 0.85, all on `near_key`. [V: measured 1 Dec on 273 money rows, 37,128 pairs: 24, 29 and 50 pairs;
the two new rules add 11 and 37 pairs the 3-gram misses; of the 37, about 16 are spelling-noise copies, 10 are opposite-meaning pairs (kul lena / kul dena, "{N} ko diye" / "{N} ne diye") and the rest same-meaning rewordings (independent review count).] Inside the pool (step 2) the two new rules only REPORT.
Because opposite-meaning pairs are the side-contrast hard negatives the plan needs, a hit of the TWO NEW rules drops a pool row only when its meaning label equals the protected row's label; a hit with a different label is reported to a person, not dropped (the 3-gram rule keeps D26/step 6 behaviour). The word-edit "one word different" rule was rejected (208 pairs, 190 new). Test T22.

**12.2 Raw text beside the normalised copy.** The sidecar keeps `text_raw` (the surface string exactly as written to `k2-additions.tsv`,
after the noise layer) and `text_key` (`near_key`). Nothing downstream may overwrite `text_raw`; `text_sha256` is of `text_raw`. Reason: a
normaliser bug (names, numbers, scripts) is otherwise invisible in the final file. Test T23.

**12.3 Token-fragmentation report (PC, after the tokenizer is downloaded).** For each tokenizer in use (the teacher's, the student's):
tokens per word (mean, p95) by language and clean-versus-noisy, and the share of rows where an amount or a {NAME} slot splits into 4 or more
pieces. REPORT only; no threshold is set here [A]. It also feeds the choice between a word-level and a character-level student input.
Test T24 (on a fixture tokenizer, so no download is needed).

**12.4 Baselines and ablations (P1 report, not generator tests).** A character n-gram baseline (2-5 grams with a linear classifier) on the
same split; the student must beat it per field, or the report says it did not. Noise-on versus noise-off arms (K7) to show what spelling noise buys.

**12.5 Self-correction and ambiguous amounts.** Frames may carry a `self_correction` slot ("{AMT1} nahi, {AMT2} {VERB}"): the label amount
is the LAST one, the sidecar `amount` is the last, and `amount_first` is stored for the test. A frame with an `either-or` amount slot
("{AMT1} ya {AMT2}") gets ambiguity OTHER and the expected action CLARIFY (never a pick of one number). The number-word parser abstains
on a form it cannot read with certainty (it never guesses). Tests T25 (last amount wins; labels carried) and T26 (either-or rows are
CLARIFY in the sidecar and never carry a single amount).

**12.6 Disjoint splits.** The validation split holds frames, names and amounts the training rows do not: split by `frame_id` family first, and
the {NAME} / amount pools for validation are separate lists. Without it a high validation score can be memory of a name or an amount.
Test T27 (no validation name or amount value in a training row; counts printed).

**12.7 ASR-style noise (a second K7 mode, off by default).** Dropped and merged words, swapped neighbours and number-word mishearings
built from the own lexicon (not copied from any dataset). Label and protected tokens must survive exactly as under T2 and T12. Test T28.

**12.8 Label-blind review and calibration.** Per `docs/test-a-quota-and-evaluator-30nov2026.md` GA5 and GA6: a calibration split and a
label-blind sample of 100 rows [A]. Not generator tests; listed so the P1 run sheet carries them.

Tests added to section 8's table: T22 (D37 rules flag a fixture sealed sentence and a spelling-noise copy; not an unrelated sentence; names and digits masked),
T23 (raw never changed by key folding; `text_sha256` of raw), T24 (fragmentation report on a fixture tokenizer), T25, T26, T27, T28 as above.
Register lines `K2-T22`..`K2-T28` follow the rule of section 8.

## 13. Build record, 1 Dec 2026 (code built in P0 on fixtures; no training data generated; independent review done)

Built: `scripts/hudhud_k2_generate.py` (25 self-tests, 0 skipped), `docs/hudhud-k2-lexicon.tsv` (238 invented rows, all `source=own`),
`scripts/hudhud_k2_noise.py` (222,550 checks), `scripts/hudhud_token_report.py` (59 checks), leak rules `leak_rules` / `leak_hits` in
`scripts/hudhud_sets.py`, `gate --leak-only` and `--reserve` in `scripts/hudhud_cycle.py`, label and parent on pair rows in
`scripts/hudhud_pairs.py`. TODO-1, TODO-2 and TODO-3 of section 10b are DONE; TODO-4 is built (1 Dec, commit 39d7c6e): the ordinary gate, `gate --leak-only` and the
ledger call one function, `leak_extra_hits` in `scripts/hudhud_sets.py` [independent Opus review: no critical or medium fault; 3 test gaps and a slow pairwise scan noted, fixed in the hardening pass]. Two independent Opus reviews (one per file group) found 1 critical, 9 medium and 11 low; all were fixed.
Decisions taken while building and fixing (Claude, under the delegation; the owner may revoke):
- **ASR mode (12.7) is restricted.** ASR drop, merge and swap may touch only filler and currency words (`ASR_SAFE`); negation spellings (nhi, nai),
  pronouns, tense words and "wapas" are built-in protected. Reason: the review showed ASR drop/merge could remove "nhi" and flip a label (test T28n, mutation-checked).
- **Spelling noise** also uses dropped vowels and doubled letters (not in 6b's list); `noisify(..., lang=)` keeps amount forms in the row's own language (test T7l).
- **Either-or amounts:** the loader accepts ambiguity AMOUNT (label schema) or OTHER (12.5); both mean CLARIFY and no single amount (resolves contradiction between the two documents).
- **Label consistency:** a frame with meaning GAYE must have payer DUKAAN and MILE must have PARTY, else it is returned to the owner naming the frame_id.
  CURRENCY or AMOUNT ambiguity with no matching text shape is a WARNING in `k2-report.md`, not a refusal.
- **Firewall (section 1):** every input path must resolve under the repository checkout; `--out` must resolve strictly under `build/`; outputs are never written through a symlink.
- **Run path (section 4):** besides `hudhud_cycle.sh` for bank rows, the generator prints `hudhud_cycle.py gate --leak-only ... --sealed --reserve` for the non-bank, validation and rules files
  (`k2-rules-leak.tsv` is the 5-column copy of the rules rows, because the gate refuses the 4-column file). Word and edit rules report only for a different label (D37).
- **Test ids:** the generator's new tests are T31 (noise language), T32 (path firewall), T33 (warnings, K1 source kind); T28n, T7g and T7l are noise-module tests. The `T7` gate step
  accepts a LEAKAGE finding on an invented fixture sentence as "the gate working" (the generated sentence "{NAME} ne paanch sau dirham diye" reached 0.81 against a repo review row); any other refusal still fails.
- **No-slot frames** get sidecar `source_kind` K1 (2.1); an empty frames file is refused; frames containing the assistant's name are refused (checked by hash).
Not built (and why): the section 4b measured-set check inside the generator (it would open the measured sets, against T8; `gate --leak-only` does it), the step-6 stop rule (needs the sealed set),
`--names literal`, K7b script-mismatch copies. Real first run (P1, after G0): on the owner's PC with the owner's K1 frames, the commands the generator prints.


### 13b. Status 4 Dec 2026 (agent T1)

- **label_source per row: BUILT.** The sidecar's last column `label_source` is `rule` for a hudhud_pairs partner and `owner` for
  every frame row (`label_source_of`, the same fact as the class's `label=` token); self-test t15 holds the two equal. The trainer
  refuses a cell that disagrees with the row's bucket (BC-693).
- **Section 4b measured-set check inside the generator: SUPERSEDED** by TODO-1: `gate --leak-only` checks bank and non-bank rows
  with one function, and the generator never opens the measured sets (T8).
- **Step-6 stop rule (more than 0.5% near: stop): SUPERSEDED by a stricter rule.** `gate --leak-only` exits 1 on ANY
  near-duplicate of a measured, sealed or reserve sentence, and the pilot trainer refuses a leak report whose near count is not 0
  (C1, docs/training-pilot-code-02dec2026.md section 9). The 0.5% figure is no longer a threshold anywhere.
- Still not built: `--names literal`, K7b script-mismatch copies (the Urdu-script / Devanagari scope is the owner's question).
