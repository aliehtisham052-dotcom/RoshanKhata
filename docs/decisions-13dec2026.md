# Decisions and findings, 13 Dec 2026 (Marhala 1 start)

Master plan: "Hudhud: mukammal execution plan" (Claude Doc, 13 Dec 2026), which builds on the Master Document of 12 Dec 2026.
IDs here are `M1-nn`, so they cannot collide with the D-numbers (D88 to D91 exist outside this branch; see M1-08).
Only invented names appear in this file.

## Owner decisions (13 Dec 2026, about 23:05, in chat, tapped yes)

| ID | Decision |
|---|---|
| M1-01 | Marhala 1 starts. No push, APK, MSI or tag without a separate yes. |
| M1-02 | Product boundary: Hudhud is an **Offline Business Copilot**. It covers business and app tasks, multi-turn talk, verified figures and suggested next steps. It is not an open-domain assistant. No cloud assistant; a local SLM is V2 only and optional. |
| M1-03 | Learning signals on the phone are **counts only**: component, guessed kind, confidence bucket, correction flag, clarification count, outcome, error category. No text, names, amounts or numbers. Kept 30 days, with a hard count cap, and the user can clear them at any time. Sharing an example needs a separate opt-in with preview and redaction. |
| M1-04 | A learnt shop word (alias) that goes unused for **6 months** asks for confirmation again before it is used. |

## Findings (measured 13 Dec 2026 on kmp-desktop-16, local head 2609195)

| ID | Finding |
|---|---|
| M1-05 | Catalog vs schema: `shared/hudhud/catalog/catalog.tsv` has 31 `table` rows, and the Room `@Entity` tableNames number 31. The two sets are identical (none missing on either side). The Master Document's "30 tables" was a counting slip. The catalog is right. **Closed.** |
| M1-06 | The current Anthropic Usage Policy (https://www.anthropic.com/legal/aup, effective Dec 8, 2026), under "Do Not Abuse Our Platform", still lists: use outputs to train an AI model ("model scraping" or "model distillation") without prior authorization from Anthropic. The wording matches the row checked on 12 Nov 2026 in `docs/ai-terms-check-30nov2026.md`; only the effective date is new. No new support question is raised (owner's standing instruction); D25 and `docs/evidence-anthropic-fin-chat-02dec2026.md` stand as recorded. |

## From the owner's other chat (file "Hudhud_4_items_for_kmp-desktop-16_13Dec2026.txt", 13 Dec 2026, 23:15)

| ID | Finding or decision |
|---|---|
| M1-09 | **Support evidence (Marhala 0 gate item).** The written evidence exists: `docs/evidence-anthropic-fin-chat-02dec2026.md` (Fin AI Agent, conversation 215477121023973, 2 Dec 2026). Q1, a non-generative classifier with Claude-written INPUT sentences: yes. Q2, fine-tuning a generative assistant on Claude text: no. D45 records the owner's acceptance. The owner's 12 Dec statement (verbal, recorded in the Master Document section 6, not by Anthropic) is noted here as REPORTED: training this classifier is allowed because it is not a competing model, and he asked that the question not be raised again. Effect: classifier (V1) under D25 and D45; V2 generative model only on human-written or licensed data. **Marhala 0 gate item closed.** |
| M1-10 | **D88 to D91** were drafts only (branch `train-hygiene`, commit 5a3e6b5, never pushed, not in this workspace). The owner never decided them. In summary they set a stricter "clean-set rule": no Claude-written text in the shipped student's training data without Anthropic's written permission. **Not adopted.** D25, D45 and M1-09 stand. The measured question behind the draft is kept as plan item #30: a human-only vs human + Claude-input comparison. |
| M1-11 | **E5 evidence and a plan change.** The E0 to E3b pilot result (pack e5pack4, sent 10 Dec) is NOT FOUND anywhere written; whether it ran on the laptop is unconfirmed. Reported 10 Dec (run 1fa98303, 5 seeds, dev only): **frozen** e5 + linear head reached meaning 0.8634 against 0.9817 for the hash-feature run; student meaning 0.9509 mean, 0.9420 worst; status false-DONE failed on every seed. Measured 4 Dec: e5-small fine-tune on the laptop CPU at 0.535 s a step (29.9 sentences/s), projected 5.6 min an epoch for 10,000 rows, peak RAM 1013 MB. INT8 SHA-256 12EF2B9318C1B94827145149952100BD918315F79F3C43585340C127C71C0237. **Change:** a frozen e5 is dropped as a teacher, since it scored below the current features. e5 stays a candidate only as a fine-tuned teacher (E3 or E3b), and only if that result beats A0. |
| M1-12 | Other local branches exist outside this workspace, never pushed: `bc930-933` (795745e, 203ffde), `train-hygiene`, `train-status`, `train-ft`. Whether `bc930-933` equals the applied commits 84e24c8 and d5ce23b is unproven. Nothing from them is redone here until their patches arrive (one-branch-one-chat rule). |

## Owner decisions (14 Dec 2026, about 00:00, in chat, tapped yes)

| ID | Decision |
|---|---|
| M1-13 | Marhala 2 starts: tests only and local commits; no engine change, no push. The owner also asked (00:05) that the work go on step by step without stopping, with parallel agents where useful (Sonnet or Opus by task), under the same hard rules. |
| M1-14 | **H2 pass rule:** macro accuracy at least 95% **and** every kind at least 90%, each with its Wilson 95% interval; false-allow and false-block are reported apart. The sample size per kind is set before the sealed exam is opened. |
| M1-15 | **Training data order:** first measure on human-written sentences only, then add the Claude-input sentences (D25, D45) and compare; keep whichever is better on the frozen dev slice with no hard-zero regression. |
| M1-16 | **Fix policy (decision 15):** during development a fault is fixed as soon as it is found (as a class, with its test); after release, field faults are batched weekly. |

## Marhala 2 findings (14 Dec 2026)

| ID | Finding |
|---|---|
| M1-17 | Measured with `HudhudBlockedKindTest` (BC-936): **16 of 29** sentences whose kind forbids any account open one today (all 11 meaning questions; 2 business-knowledge, 1 talk and 2 off-book sentences whose words are also customer names). Five false-block controls (plain ledger requests, the polite "kya tum X ka khata dekh sakte ho" included) open the right account. "cash flow kya hota hai" is read as the cash drawer. |
| M1-18 | The phone budget pack already exists (`PhoneBudgetRun.kt`, `PhoneBudgetActivity`, `docs/phone-pack-02dec2026.md`, 2 Dec) and has never been run on a phone. It reports cold model load, P50/P95/P99, PSS and Java heap, a timeout drill, the longest main-thread gap and a TrafficStats network count. Gaps: no separate "first question after load" line, no native heap, and the network count covers the whole app, not only the text passes. Running it needs the kmp-test APK, so it waits on the owner's separate yes to push. This sandbox has no Android SDK, so Android code compiles only on CI. |

## Training decision

| ID | Decision |
|---|---|
| M1-19 | **Compact-model bake-off (14 Dec 2026, docs/bakeoff-14dec2026.md): A0 stays.** Against A0's own classifier on the same inputs (held-out 1099/1170), a char n-gram linear SVM read +21 held-out rows (exact McNemar p=0.0125) but showed no gain on the owner lists and is 5x larger (2.32 MB against 0.43 MB); logistic regression +9 (p=0.33); fastText about +4 held-out and worse on owner_1000 (3.1 MB quantised). Every raw classifier flips a few to_get/to_give rows; the pipeline's 0 wrong money sides comes from the Kotlin rules. **Decision:** no A1/A2 switch; training effort goes to rules, the gate and human data; the next model experiment is only a fine-tuned teacher (E3/E3b), and only if a measured semantic gap remains. |

## Open faults: severity and disposition (Marhala 0 item #41)

| Bug | Severity | Why | Disposition (proposed; owner decides where marked) |
|---|---|---|---|
| BC-931 ("Rafiq ko 500,600 diye" read as 500600) | **High**: wrong amount is a hard zero; Save is the only backstop | A list of two sums looks like a grouped figure | The owner decided on 12 Dec that this **asks**. Build a hold: a comma-grouped figure in an entry sentence asks "ek raqam ya do?". Move it to Marhala 2 or 3 (with the safety-net tests) instead of 6. |
| BC-877 (last invoice of one "Twin Ali Raza" may be the other man's) | **High**: wrong person shown | Invoices keep a name snapshot, not a party link | Short term (Marhala 2 or 3): when the invoice name fits more than one customer, show no last-invoice card, only "is naam ke do customer hain". Long term (5B, domain K): a nullable party link on new invoices (Room migration). **Owner decision:** schema change yes or no. |
| BC-930 ("Saleem ko 500 diye" with two Saleems drafts one entry offering both) | **High**: wrong-person draft risk | The draft path keeps every matching id | The owner decided on 12 Dec: both men shown and the owner taps to choose. Changes three existing test classes (HudhudTwoPeopleEntryTest and others) on purpose. Marhala 6, or earlier with BC-931. |
| BC-934 (safe misses: "Mila Bibi ko 700 diye", "or" as joiner, kin rule, promise tail on the mic) | **Low to medium**: nothing wrong is drafted; the owner types by hand | Deliberate over-holding | Marhala 6, one sub-case at a time, each with its own test. |

## Still open

- M1-08: The texts of D88 to D91 are not on this branch; answered by M1-10 (drafts, not adopted).
- Marhala 0 gate: the support evidence is closed (M1-09). Only the E0 to E3b pilot result remains (M1-11): ran or not, and its numbers.
- Patches of the branches in M1-12.
- Owner decisions still pending (plan section 12): H2 pass rule; human-only baseline before AI sentences; model gain threshold (+5 or +3); decision 15 (fix as found in development, weekly batches after release); 5B batch order; kinds 24 to 27 in the exam; SMEDA; repo private; sealed-test custodian; beta languages; training threshold; BC-877 schema change.

## Plan section 15.5: the shop's own words (aliases) — PROPOSALS, not decisions (14 Dec 2026, branch `alias-155`, local only)

Built as shared code with tests; **not wired to any screen**, so no shop reads differently today: with no alias given the engine
takes its old path and nothing else (the review sweep and the harness hold this; figures in the commit message).
The owner's binding decisions it rests on: M1-03 (counts only on the phone), M1-04 (six months), no model training or model
update on the phone, no bundled model, the engine never writes the ledger, learning only from an explicit confirmation.
Only invented names appear below.

### What was found first (measured on abe1db2)

- The notebook keeps a WORD note as free text (100 notes, 300 characters, in the owner's backup); it is not tied to a customer or
  product id, and the reader of a sentence does not look at it (only the notebook's own answer does).
- A word the book does not hold is not lost today: "Pappu ko 500 diye" already drafts 500 given with **no man** (the form asks
  whose). So an alias has only one thing to add: who.
- "Saleem ko 500 diye" with a Saleem Raza and a Saleem Butt asks which man (BC-930); the tapped row carries the entry for that man.
  That tap is the natural moment for the offer.

### What was built

| Part | File | What it does |
|---|---|---|
| The list and its rules | `HudhudAlias.kt` (`Alias`, `AliasBook`) | One row = the words as said (normalised), the row's id (customer or product), the row's name when confirmed, created / confirmed / last used, a confirmed flag. At most 200 aliases, 4 words, 40 characters; no digit; no PIN or card number; never the whole of a book name; never one plain word of the language; never a word the golden set reads differently with. |
| Storage | `AliasStorage`, `AliasStore` (shared); `AliasPrefs.kt` (phone: SharedPreferences `hudhud_aliases` + shop suffix); `FileAliasStorage.kt` (computer: one file) | Read, change by the rules, write back, under one lock; every failure caught. Rides in the owner's own backup under `hudhudAliases` exactly as the notebook does (not in a helper's copy, not kept by a read-only phone, deleted with its shop). |
| Engine use | `HudhudAlias.resolve`, `Hudhud.understand(..., aliases = emptyList())`, `HudhudDialogue.read(..., aliases = emptyList())` | The sentence is read as always first. Then at most one alias, said as an exact run of whole words, may say who was meant. |
| The golden gate | `HudhudAliasGate.kt`, `HudhudGolden.kt` (217 invented sentences with their kept readings) | A word becomes an alias only if every golden sentence still reads as kept with it. |
| The offer | `HudhudAlias.offerAfterTap`, `HudhudAliasWords`, five strings in all nine languages | After a which-man tap: "Yaad rakhun: 'Saleem' = Saleem Butt?" Nothing is kept unless he taps yes and the gate agrees. |

### The engine's rules (each has a test in `HudhudAliasTest`)

1. **Exact only.** The said words equal the alias's words, whole and in order. "Pappo", "Papu", "Pappus", "Pappuko" are not "Pappu".
2. **Blocked kinds ignore it.** A meaning, business-knowledge, talk, off-book, capability or about-self sentence, a sentence asked
   back for its kind, and one past the length guard keep their plain reading ("Pappu ka matlab kya hai" opens nobody).
3. **The book wins.** The whole of a book name is that name. A book name's word right beside the alias ("Pappu Butt", "Saleem
   Raza") is the book's reading. Words the book does not hold are read as if the row's own name had been said. Words several men
   share only choose among the men the reading already held, and only the confirmed one.
4. **Who, never how much.** The entries drafted with the alias must be the plain reading's entries exactly (amount, way, day,
   goods), only the man filled in; otherwise the plain reading stands. An alias alone never makes a draft.
5. **The row must still be itself.** Used only while the id is in the book under the name it was confirmed with.
6. Two aliases in one sentence, or one said twice, are not resolved (plain reading).

### Measured (14 Dec 2026, commit f5e5029 against abe1db2, this computer)

| Check | Result |
|---|---|
| Review sweep, no alias given (`scripts/experiments/review_sweep`, 4505 lines) | 0 readings changed, 0 draft changes; the two outputs are byte-identical |
| Shared harness | 197 test classes, 1825 tests, all pass (1800 before; 25 new in `HudhudAliasTest` and `HudhudAliasGateTest`) |
| Baseline (`--no-seeds`) | held-out 1076/1170, owner_set 160/200, owner_1000 816/1000, review_d 1047, review_o 1074; the "wrong" column of every entity table is 0 |
| Alias probe (`AliasProbe.kt`: 1531 corpus sentences that say "Kamran", said again with a confirmed "Pappu") | 1348 read exactly as the real name reads; 183 kept their plain reading (115 of them because the real name would draft different money than the plain reading, so rule 4 held them); 0 read as anything else |
| Golden gate, all 217 rows | 1.7 to 4.3 s a word on this computer over three runs (machine load varied); only the rows that say the word: 0.3 to 0.6 s. No phone figure exists. |

Rule 4 is strict on purpose: of the sentences the real name would draft, the alias resolves only those whose money the plain
reading already drafted the same way. The 115 held ones cost the owner a tap in the form, never a wrong entry.

### Proposals for the owner (each needs a yes before any screen uses it)

| ID | Proposal | Why it needs a decision |
|---|---|---|
| P155-1 | Wire the aliases into the phone's and the computer's assistant screens (pass `AliasStore.usable(...)` into `HudhudDialogue.read`, show "'X' taken as NAME" under the answer, mark the alias used). | It changes what a sentence reads for a shop that has confirmed a word. |
| P155-2 | With a confirmed "Saleem = Saleem Butt", "Saleem ko 500 diye" drafts for Saleem Butt **without** the which-man question. | BC-930 (12 Dec) says two men who fit are always asked. This is an exception the owner makes by his own tap; the card would always say whom it was taken as, and Save is still his. The other choice: keep asking, with the confirmed man first. |
| P155-3 | The golden gate reads all 217 sentences on every confirmation (measured on this computer: about 3 to 4 seconds; a phone will be slower and is unmeasured). It must run off the screen's thread. A quicker mode exists (only the rows that say the word; same verdict in the tests). | Which mode the phone uses, after a phone measurement. |
| P155-4 | A screen listing the aliases (see, remove one, clear all) and the six-month question ("Kya 'Pappu' ab bhi Kamran Ali hai?"). | New screen; owner-only like the notebook. |
| P155-5 | Offer an alias also when the owner picks a man for an entry whose word the book did not hold ("Pappu ko 500 diye" → he picks Kamran Ali in the form). | The form is outside the assistant; needs its own small design. |
| P155-6 | When a restore brings a copy without an alias list, keep the device's list (as the notebook is kept). Each alias is still held to the row's name at every use. | The other choice is to clear the list on every restore. |

### Not built (kept out on purpose)

- **Confirmed-example retrieval** (a confirmed whole sentence answering a later, similar one): it needs a similarity measure, and a
  similar sentence is not the same sentence; it must not be built without its own golden set and the owner's rule for what counts
  as "the same". Proposed as the next step after P155-1.
- **The error counts of M1-03** (counts only, 30 days, clearable): a separate store; nothing of it is in this change. The alias list
  keeps no count and no sentence.
- Aliases for staff; an alias inside a turn of the talk ("the other one", a name given to "whose?"); Bengali case endings joined to
  an alias ("Pappuke"): all read plainly today.

### P155-1 wired to the two screens (14 Dec 2026, branch `alias-ui`, local only)

The owner's P155-2 is **not decided**, so BC-930 is unchanged: two or more men the words fit are always asked, and nothing is
drafted until he taps one. Both screens read through one shared rule, `HudhudAliasRead.read` (HudhudAlias.kt), held by
`HudhudAliasReadTest` and BC-975:

- an alias is **taken** only where it chose nobody: the words are not the book's, and the row's own name said in their place reads
  to exactly the same thing ("Pappu ko 500 diye" drafts for the confirmed customer; the card says "'Pappu' taken as NAME");
- where it would choose among men the reading held ("Saleem ko 500 diye" with two Saleems), the which-man question stays, with
  the confirmed man as its **first row**; "Saleem ka balance" (a list of both) stays as read;
- twins of one full name are asked as before; a sentence that says no alias is read once, exactly as before.

| Item | Phone (app/) | Computer (desktop/) |
|---|---|---|
| Reading with the list | `HudhudSheet.question`: `AliasStore.usable` and `HudhudAliasRead.read` inside the answer's `Dispatchers.Default` work | `HudhudPanel.ask`: `usable` on IO, the reading on Default |
| "Taken as" line | `tvHudAlias` over the card | a line under "You asked" |
| Marked used | `AliasStore.touch` on `AppScope` (IO), at most one write a day | the same |
| Offer after a which-man tap | `hudAliasRow` (question over No / Yes) | `AliasAskRow` under the card |
| Golden gate on yes | `HudhudAliasGate.quick` (one full self-check per run of the app, then only the rows that say the word; same verdict as the full gate in the tests), on `AppScope` + `Dispatchers.Default` | the full gate (the default), on `AppScope` + `Dispatchers.Default` |
| Six-month question (M1-04) | the same row, when a sentence says a word that is due; yes confirms again, no deletes the word | the same |
| The list (P155-4) | in the notebook screen (owner-only, `NotebookActivity`), under the notes: tap to delete one (or confirm again one that is due), Clear all | a section at the foot of the panel, owner only: Delete on each, Yes on a due one, Delete all; each delete asked first |
| Who may teach | the owner only (SETTINGS), never a helper's read-only copy | the owner only (SETTINGS) |

**The computer's file:** one per business, `aliases_b<id>.txt` in the app's home folder (`DesktopDatabase.home()`: `%APPDATA%\Roshan
Khata`, else `~/.roshankhata`), beside `shop.properties` / `shop_b<id>.properties` and named as the reminders file is (`_b<id>`
for every business, Business 1 included). It is deleted with its business (`Businesses.delete`) and counted by `leftoverMax`, so a
deleted shop's number is never given out again with its words. The computer's backup does not carry it (it carries no notebook
either); a restore leaves it as it is (P155-6's "keep the device's list"), and every word is still held to its row's name at use.

**Also changed in the shared code:** `AliasStore.confirm` reads the golden set outside the store's lock (BC-977) and takes the
gate as a parameter; the card after a yes says when the list could not be written, is full, or the words already stand for
another customer (BC-976, three strings in nine languages). Still open: P155-2, P155-3 (a phone measurement of the quick gate),
P155-5, P155-6, and the computer's backup of the list.

## Owner decisions, 15 Dec 2026 (~09:32): "what Claude professionally recommends, I agree to"

The owner accepted every pending recommendation as written in the reports of 14-15 Dec. Recorded here as decisions; each is built
in its own commit with its test. Items that touch the chatbot engine (Hudhud*.kt, Voice*.kt, the knowledge atoms) wait until the
training window closes, because the engine is frozen while a retrain is measured.

| ID | Decision | When |
|---|---|---|
| D15-01 | Plan bar (BC-1052): the payment-plan progress bar rounds, never truncates (29 of 100 shows 29%) | done 15 Dec 2026 (branch d15-figures) |
| D15-02 | Plans due (F74): the chatbot counts a plan as due only when something is left to pay, as the bell does | done 15 Dec 2026 (branch d15-figures) |
| D15-03 | Supplier bills still unpaid (D14): one rule on the Bills screen, the chatbot card and the bell: what a supplier owes is laid on his newest bills first; an older bill already covered is not unpaid or due | done 15 Dec 2026 (branch d15-figures) |
| D15-04 | Binned supplier and the drawer: kept as built (BC-1141), consistent with binned customers (BC-981) | done |
| D15-05 | "How much did I pay X" (F85) keeps goods sent back, as the supplier's page; a money-only figure only if asked later | done |
| D15-06 | Cashbook over long spans: the chatbot may give the whole book's money in / out / net | done 15 Dec 2026 (batch A, BC-1180: sums only, no rows; F77) |
| D15-07 | Money by bank or online (cashbook.paymentMethod): a card for it in a later 5B batch | after window |
| D15-08 | Alias: "fasal" (and the trade's crop words) is refused as a customer's alias | done 15 Dec 2026 (batch A, BC-1181: AliasBook.cropWords, three scripts) |
| D15-09 | Knowledge cards: apply the review's wording for K104, K502, K601 (add Sales Tax Act 1990 s.7(1)), K703, K803; K803's cash/credit price example removed until a qualified Hanafi scholar answers; scholar flags stay on K504, K701, K702, K703, K803 | after window |
| D15-10 | Training data label: label=owner for the 21 class-to-kind statements (docs/archive/training-window-o1-list.md) | done |
| D15-11 | G0 rollback tag hudhud-g0-30nov2026 on a1b10657: made in the checkout; pushing it was refused by the session's network policy (HTTP 403), so the owner pushes it from his own computer if he wants it on GitHub | done (local) |
| D15-12 | Reply plan (design docs/reply-plan-design-15dec2026.md): always "aap" in every language; one light reply to a laugh, once per talk, never on money/warning/faith cards; hurry shortens only what is spoken, the card stays whole; time of day not used | after window |
| D15-13 | Shop examples (docs/shop-examples-design-15dec2026.md): the owner's two-tap confirmed examples are kept on his device as MASKED sentences (names, items, numbers replaced), owner only, 150 per business, re-asked after six months; "not understood" uses an exact match only; an example retires itself when an update reads its sentence right. Keeping masked words is a deliberate exception to M1-03 (which covers error logs only) | after window |
| D15-14 | Training window 1 closed: cycle 1 NO-SHIP (W1, W2, W4 fail; probe P +21 of 126 shows the data teaches), today's model kept. Additions w1 and probe P kept for the next window. Before the next window: fix BC-1150 (a stock rule takes a money question once the model is unsure), and score the review sets against their gold labels with a reshuffle-noise allowance measured on today's own bank (0-6 rows seen on 15 Dec), set BEFORE any data is written | next window |
| D15-15 | Window 2 rules (measured 15 Dec on today's unchanged bank, 20 other 15-seed ensembles): review_d and review_o pass at base minus 5 under every ensemble; owner_set and owner_1000 likewise get a measured bound (re-learnings read owner_set 156-161 and owner_1000 816-823 against today's 160 and 817, so owner_set at least base minus 4, owner_1000 at least base minus 1); a lost row that becomes a wrong money side is always NO-SHIP; a lost row that becomes a money reading is NO-SHIP unless it is on the measured churn list (review_d 8, 433, 478, 885; review_o 39, 151); every lost row is read at step 8. Set before any window 2 data is written | next window |
| D15-16 | Window 2 closed (cycle 1 NO-SHIP: owner_1000:108 wrong side under ensemble 1000 is reshuffle noise, BC-1260; owner_1000 −3 under 1000; probe P +28 of 126, 14 of 21 cells; today's model kept). Before window 3: (1) engine batch D with the BC-1260 guard (a side-free sentence that the sense alone reads as a money side shows no side or asks), (2) BC-1261: the cycle applies D15-15 to the owner lists and the money-reading rule to owner and held-out rows, (3) owner-list bounds under ensembles 1000/2000 come from measured re-learning pairs (as the review bound did), an owner/held-out churn list for the money-reading rule, and a paired mean over 10 ensembles reported; then window 3 re-runs additions-w2.tsv unchanged | next window |
| D15-17 | B7 follow-ups (Claude's recommendations, accepted in advance by the owner): fix BC-1273 (bin "owes Rs X" counts entries deleted before the account) and BC-1272 (activity card reads only the newest 5,000 audit rows; count by span in SQL) in the next figures batch; BC-1274 build narrow seal/audit readers (no tokens or hashes read into memory); D18 the backup card answers the owner only, as the Backup screen is owner-only (Access.OWNER_ONLY has BACKUP); BC-1271 fix the wording of loyalty points returned by a return (no schema change) | next figures batch |
| D15-18 | Window 3 rules (w3) as measured on 20 unchanged re-learnings: (1) keep the owner_1000 pair bound at 7 under ensembles 1000/2000 (the range of 21 unchanged models; a tighter 6 would fail unchanged models); the 313 bound stays 1 and a wrong side stays a hard zero. (2) The paired mean over 10 ensembles is reported, not an automatic refusal, in window 3; a mean below its noise band on owner_set or owner_1000 must be named and answered by the Opus analysis (step 8) before any SHIP is signed, and window 3's data decides whether it becomes a hard rule. (3) A churn-list row lost in at least 9 of 10 measured ensembles (e.g. heldout 1135, lost 11 of 11 in window 2 against 6 of 20 for the unchanged bank) is not noise: the Opus analysis counts it as a loss | window 3 |
| D15-19 | The month window (BC-1300, BC-1302): one shared rule for "this month" in every reader, the month start up to now (the same as last month so far); fixed with the BC-1300 batch. Batch B8's money classes BC-1310 (one rounding rule for invoice totals: InvoiceMath everywhere), BC-1311 (a cancelled invoice is counted nowhere), BC-1312 (goods worth from rounded lines) and BC-1313 (no silent cap: count in SQL, or say "newest N" on the card) go in the next figures batch; BC-1314 (no chosen trade read the same on both platforms: no trade) with them | next figures batch |
| D15-20 | Window 3 closed (cycle 1 NO-SHIP: heldout:416 app_about read as profit under ensemble 313; calibration not run, BC-1340 fixed). The Opus reading (docs/archive/training-window-3-analysis.md) traced every real loss to the engine, not the data: the rules read a different money figure on firm ground for 94 rows the shipped model gets right, hidden only by a sense at >= 0.99, so every retrain re-rolls them; per-class ablation found no data cause. Classes BC-1341..1349 registered; BC-1341, 1342, 1343, 1344 and 1348 are money faults in the shipped app. Window 4: engine batch E fixes BC-1341..1348 in the rules and decide only (never the sense's features), each with rules-only invented tests; E9 makes the verdict print the rules-only masked money count and every row whose right count drops by 6 or more over the 11 ensembles; the cycle re-runs additions-w2.tsv unchanged under w3, with calibration read. Acceptance set before the run: W1-W8 as amended by w3; heldout:416 and 1135 right under all 11 ensembles and by the rules alone; no consistent loss (a drop of 6 or more: money = NO-SHIP; non-money = NO-SHIP unless ablation shows no single class brings it back); masked count below 94; probe P gates unchanged. Batch E ships in the next app build whatever window 4 decides (live money faults). "X ka kya faida": the app or the assistant named = about the app / abilities; a screen or feature named = that screen's help; the shop's own money asked ("is mahine kya faida hua") = profit; anything else = no figure, never profit | window 4 |
| D15-21 | BC-1281, who a prophet was ("Hazrat X kaun the"): the assistant is a business assistant and gives no religious facts of its own; it answers politely that this is for scholars and books, with no "who are you" reading; with Sulaiman (alaihis salam) it may also offer the hoopoe story card already shipped (BC-1202) as a chip. Reason: a wrong word about a prophet is a Shariah risk; a qualified scholar is the right source | engine batch E |
| D15-22 | Knowledge cards K5 (73 drafts, docs/knowledge-candidates-16dec2026.*): (1) the checker learns a lowercase "tax" flag beside "scholar"; (2) foreign sources (BDC, business.gov.au, extension services, universities) are accepted for general business principles at their tier, with Pakistani sources required for law, tax, cheques and Islamic terms; (3) K512's promise ("this app adds no late charge to a due") checked against the code on 16 Dec 2026: no late charge, penalty or surcharge exists in shared/app Kotlin; (4) K505/K506 (bad debt, write-off) stay draft until Pakistan's tax treatment is checked; K611 (Tier-1 retailer) is re-checked against FBR's current notice before release; (5) the 10 SCHOLAR cards and the Zakat deduction gap (BC-1390, from K707) wait for a qualified Hanafi scholar; (6) the cards go into atoms.tsv and the 9 string files after training window 4 (non-English wording needs native readers) | Marhala 5 |
| D15-23 | The owner's answers (16 Dec 2026, ~10:50): (1) the W5 boundary notes (spec section 1) are approved, so W5 rows without a firm rules agreement may carry label=owner; (2) the SHIP model may go into the final APK without Test A (O4) and the owner-dev leak check (O3) first — the owner reviews after; if Test A later shows a fault, the previous model is restored; (3) the five rights rows for MASSIVE, CLINC150, Banking77, HWU64 (style only) are added; (4) K512's promise is firm: the app adds no late charge to a due, now or later | final APK |
| D15-24 | Training window 4 (engine batch E + BC-1393, additions-w2 unchanged, rule w3): the cycle said SHIP twice (held-out paired mean +9.5, owner and review sets inside noise, no consistent loss, masked money count 83 < 94, wrong side 0 on the measured sets). It was applied with the owner's yes (D15-23) and then the full shared harness was run as the cycle's own last line asks: 21 of 1999 tests failed with the new sense, among them money-side safety tests (HudhudSafetyPairsTest: "Tahir ke 500 aaye" and "Tahir ke 500 gaye" read on the same side; HudhudBatchATest stuck money under a shuffle; third-person payments; the noun beside a doer). So window 4 is NO-SHIP after all and the apply was reverted before any commit (bank 13,374 rows and sense.bin 434,933 bytes kept). Classes: BC-1396 (the cycle verdict runs 11 seed-safe tests, not the sense-dependent suite) and BC-1397 (the 21 rule gaps that only the shipped sense covers). heldout:1135 rules-only reading stays BC-1395. The final APK ships the current model with every engine and figures fix; training continues in the next window once BC-1396/1397 are fixed | NO-SHIP (reverted) |
| D15-25 | Every RUNNING span of what was done ends at now (the owner's delegation, the coordinator's recommendation, as D15-19 for the month): this week, the last six months, this year and the whole book read [first, now + 1) on the assistant's cards (MonthWindow.done / soFar), and the Khata Report's running windows (today, this week, this month, all; phone and computer) read up to the moment they are read (MonthWindow.doneUpTo), worked out on each read; a span that is over stays whole; what is DUE (cheques, invoices, plans, bills, dues), attendance and the staff's pay keep their calendar spans; the owner's own picked days stay whole. Fixed with BC-1410 (16 Dec 2026, batch G figures); the Cashbook screen's book-wide totals and the whole-book cashbook card that mirrors them (F19) are BC-1414 | done 16 Dec 2026 (batch G figures) |
| D15-26 | Training window 5 (additions-w2 765 + additions-w5 10,889 rows, rule w3, sealed checked, full sense suite in the cycle): NO-SHIP, the repository untouched. Wrong side 1 under every one of the 11 ensembles (review_o 618 to get read as to give; base 0), owner_set 160 -> 154, review_d 1047 -> 1037, review_o 1074 -> 1067, owner_1000 821 -> 819, 56 sense-dependent tests failed with the candidate. The losses are one pattern: sales read as profit, to get read as to give (BC-1432). The app keeps the shipped sense; the 20 HC classes (BC-1113..1132) and BC-1250 stay OPEN for the next window, which must first find by per-class ablation which additions blur these meanings. The batch I mind words (7 words) were reverted rather than relearning the sense the same day (BC-1349 keeps those rows open). |
| D15-27 | Track E's gold change (19 Dec 2026): the 'whom to remind / what to order / how was the month' rules moved the accepted reading of 12 frozen rows (owner_set 3 and owner_1000 3 took `\|Remind` with nothing removed; review_d 2 and review_o 3 moved to Remind / Reorder; 1 review_o MISS row became OK as Remind, so review_o has 1075 OK rows), and the hash pins REVIEW_SHA_W2 / SHA_W3 said 'measure the noise again first'. The noise of the unchanged bank (bank.tsv 3c297443, 13,374 lines) was measured again the same way (scripts/experiments/hudhud_review_noise.sh, ensembles 1000..20000, seeds 313..327; ensemble 313 learnt again equals sense.bin; then `hudhud_review_gold.py noise` and `pairs`) with Track E's engine on the changed files. Shipped counts 15 Dec -> 19 Dec: owner_set 160 -> 161, owner_1000 817 -> 818, held-out 1118 -> 1120, review_d 1047 -> 1047, review_o 1074 -> 1075 (none lower). Worst loss of a re-learning against the shipped sense: owner_set 4 -> 4, owner_1000 1 -> 0, held-out 5 -> 4, review_d 5 -> 5, review_o 5 -> 4; worst loss between two re-learnings: 5 -> 5, 7 -> 5, 6 -> 4, 5 -> 5, 5 -> 4; paired-mean p2.5 -1.5 / -1.5 / -0.9 / -1.0 / -1.0 against the bands 1.5 / 1.8 / 1.4 / 1.0 / 1.2; wrong side 0 of 420 ordered pairs in all five sets. Churn rows (rows that became a money reading): identical in owner_set, owner_1000, review_d, review_o; held-out shrank to rows 559 and 601 (the 15 Dec list stays as the envelope). Nothing grew, so the thresholds (NOISE_W2, PLAIN_NOISE_W2, NOISE_W3, MEAN_BAND_W3, churn lists) are NOT changed (a tighter bound is for the next window, decided before its data); only the five file hashes are re-pinned: owner_set 24dbf22c, owner_1000 7a371caf, review_d e8676e49, review_o 547ff929 (held-out 907a9e7f unchanged). Rows are named by file:line only; no sentence is printed. |
