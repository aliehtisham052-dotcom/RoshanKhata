# W5 scale-up spec: a +13,000-row training pool for the learnt sense (16 Dec 2026)

Branch `w5-data` from `f271466e`. Spec, QC tooling and generator prompts only: no row of the pool is written here, nothing is trained, no
`bank.tsv` or `sense.bin` changes. It BUILDS ON `docs/training-data-plan-p1-30nov2026.md` (taxonomy 1b-1d, noise rule K7, leak firewall,
stop rules), `docs/training-window-plan-14dec2026.md` (gates W1-W8, the w3 rule, leak rules part 4) and `docs/training-window-3-analysis.md`
(the loss classes BC-1341..1349 and the acceptance 6.5). Product names are not used in this file's prose or in any row: "the app" and "the
assistant". No held-out, owner, review, probe or sealed sentence was opened to write it; the only in-language text it points to is the
English glosses file `scripts/experiments/class_bank/w5-spec-glosses.tsv` (76 glosses, `gate --leak-only` clean on 16 Dec 2026), which
generators read for meaning and never copy (the QC refuses a near copy).

Tags: **[V]** measured or read on 16 Dec 2026 (command or page named); **[A]** a design choice of this spec.

## 0. Facts first

| Fact | Figure | Tag |
|---|---|---|
| Bank | 13,374 rows, 65 labels, 198..212 per label; 8 first-round + 15 `more/` rows per (language x label) cell, so about 23 per cell and ~1,486 per language | [V: brief; window plan part 2] |
| Scripts in the bank | Latin 4,430 (en, ur-Latn, id), Arabic-script 5,956 (ur, sd, ar, fa), Devanagari 1,495, Bengali 1,493 | [V: brief] |
| Held-out misses of the shipped sense by language (of 130 each) | ar 11, fa 9, id 7, bn 7, sd 5, ur-Latn 4, ur 4, hi 4, en 1 | [V: window plan part 2] |
| Owner's own lists | owner_1000 816..823 of 1000 right across re-learnings, owner_set 156..161 of 200: Roman Urdu and English are where the owner's real misses are | [V: window plan, window 3 rules table] |
| Window 3 losses | all traced to the engine (rules on firm ground that only a sense >= 0.99 overturns, 94 masked rows), none to a data row; route (i) data "near a held-out row would fit the exam, not the class" | [V: window 3 analysis 2-6] |
| Letters of the Arabic-script training rows (`shared/hudhud/more/`, 975 rows each) | ar: no پ چ ژ گ ی ک, no Urdu/Sindhi letters; fa: no ي ك; ur: no ي ك, no Sindhi letters; sd: no ی, no Urdu-only letters, 850 of 975 carry a Sindhi letter | [V: count in this session] |
| Rules-only reader on invented rows | an Arabic "how many products" row reads Status:LOW_STOCK on FIRM ground: BC-1346 is still live at `f271466e` | [V: `w5_rules_read.sh` on a scratch file] |
| Leak gate speed | 765 rows in 4 s | [V: `gate --leak-only` on additions-w2] |
| Rights register | G0-frozen (`scripts/hudhud_freeze_check.py` hashes it): new rights rows are proposed in section 5, added at merge | [V: freeze check source] |

## 1. The labels: one boundary note each

Format: **label**: what it IS / what it is NOT (-> where that goes) / nearest confusable labels. Read with 5-10 training rows of the label in
your language (`shared/hudhud/more/<lang>.tsv`, training only). A sentence that needs a meaning outside these 65 is NOT written (section 4.3).

Small talk and actions (tier C)
- **who_are_you**: the assistant's identity or name / not the owner's name (-> owner_name), not the shop's (-> shop_info) / address, owner_name.
- **abilities**: everything the assistant can do, what use it is / not how to do ONE task (-> help_howto), not what the app is (-> app_about) / help_howto, app_about.
- **how_are_you**: the assistant's well-being / not "how is my book" (-> book_summary), not "how is today going" for the shop (-> today_summary) / book_summary.
- **can_talk**: can it hear, talk, is it there / not "speak in Urdu" (a setting: not written) / hello, address.
- **address**: only a word of address or a call to the assistant, nothing asked; NEVER its name / not a greeting word (-> hello, salaam) / hello.
- **salaam**: the Islamic greeting and its replies / not hi or hello (-> hello) / hello.
- **hello**: hi, hello, hey, good morning / not the salaam (-> salaam) / salaam, address.
- **thanks**: thanks, gratitude / not praise of the work (-> praise); thanks followed by a data ask is the data ask / praise, bye.
- **bye**: farewell, see you, good night / not thanks / thanks.
- **praise**: praise of the assistant's answer or work / not thanks / thanks.
- **act_fly**, **act_dance**, **act_jump**: a request to fly / dance / hop or jump (a trick or show-off) / each other; never "goods flew off the shelf" figures of speech.

About the app and the shop (tier B unless marked A)
- **owner_name**: the name the assistant knows ME (the owner) by, "do you know who I am" / not the assistant's name (-> who_are_you), not the shop's name (-> shop_info) / who_are_you, shop_info.
- **maker**: who made, built or owns the APP or the assistant / not who wrote a record (-> activity) / app_about.
- **app_about** (A): what the app is, what it is for, its version, the benefit of USING the app / not the shop's profit, even with the benefit or gain word (-> profit), not the assistant's abilities (-> abilities) / profit (BC-1341), abilities, maker.
- **privacy**: is my data private, safe, does it go to a server, who can see it / not when it was backed up (-> backup_status) / backup_status, app_about.
- **languages**: which languages it understands or speaks / not a request to switch language (not written) / can_talk.
- **date_time**: today's date, weekday, clock time / not today's work (-> today_summary), not today's sale / today_summary.
- **shop_info**: the shop's OWN saved name, address, phone, tax number / not a customer's phone or address (-> party_phone, party_details) / party_details, owner_name.
- **backup_status**: when the last backup was made, is it done / not how to take one (-> help_howto) / help_howto, privacy.
- **help_howto**: how to do ONE task in the app (add a customer, make an invoice, take a backup, print) / not what it can do in general (-> abilities) / abilities, backup_status.

Counts (tier A unless marked B)
- **count_customers**: how many customers or suppliers there are / not how much they owe (-> to_get), not who has not paid (-> not_paid); a "report" without a counting word is not a count (BC-1347) / to_get, not_paid, today_summary.
- **count_products**: how many different products or items are listed / not the quantity of one item (-> goods_stock), not which are running low (-> low_stock); Arabic "kam" is a how-many word here (BC-1346) / goods_stock, low_stock.
- **bills_today**: a count of supplier or purchase bills in a span / not what I owe suppliers (-> to_give), not the invoices I made (-> invoices_today) / invoices_today, deliveries, to_give.
- **invoices_today**: a count of invoices (sale documents) made in a span / not the money value of the sales (-> sales_today, sales_period) (BC-1342) / tickets_today, sales_today, bills_today.
- **tickets_today**: a count of counter receipts or tickets in a span / not the counter's money total (-> sales_today) / invoices_today, sales_today.
- **entries_today**: a count of ledger entries written in a span / not what was done (-> activity), not money that came (-> collected) / activity, collected (BC-1345).
- **calculator_uses**: how many times the calculator was used, sums done on it ("add and subtract" is arithmetic, not money in) / not money collected / app_opens, collected (BC-1345).
- **app_opens**: how many times the app was opened / not the calculator (-> calculator_uses) / calculator_uses, collected (BC-1345).

Money figures (tier A)
- **sales_today**: the money value of TODAY's sales / not a past span (-> sales_period), not profit, not payments in (-> collected) / sales_period, profit, collected, cashbook_today.
- **sales_period**: the money value of sales over a past or longer span (yesterday, week, month, a comparison) / not today (-> sales_today), not a document count (-> invoices_today) / sales_today, profit.
- **profit**: gain over cost (profit, margin, earning, the shop's benefit) in a span / not the sale amount, not the benefit of the app or of a thing (-> app_about or not written) / sales_period, sales_today, app_about (BC-1341).
- **collected**: payments customers made against dues, recovery, money that came IN from customers in a span / not the sale, not the cash in the drawer (-> drawer), not a count of times (BC-1345) / sales_today, drawer, cashbook_today.
- **drawer**: cash physically in the drawer or cash box now, counting it, closing the day / not today's cash book of in and out (-> cashbook_today) / cashbook_today, collected.
- **cashbook_today**: the cash book: money in and out, expenses, spending in a span / not the drawer's cash now, not the sale / drawer, sales_today, collected.
- **to_get**: the total ALL customers owe the shop (receivables, money out in the market) / not one person (-> party_balance), not who owes most (-> who_owes_most), not goods left (-> goods_stock) (BC-1343) / to_give, party_balance, who_owes_most.
- **to_give**: the total the shop owes (payables to suppliers and others) / not staff wages (-> staff_salary), not a bill count / to_get, staff_salary, bills_today.
- **who_owes_most**: which ONE customer carries the largest dues / not the total (-> to_get), not who bought most (not a label: not written) (BC-1344) / to_get, not_paid.
- **not_paid**: which customers are late or have not paid, a list of debtors / not how many customers (-> count_customers), not the total (-> to_get); a list of people with no debt word is not written (BC-1348) / who_owes_most, likely_payers.
- **party_balance**: one named person's balance or what is left on them / not that person's phone or details / party_details, entry_gave, entry_got.
- **entry_gave**: a STATEMENT that the shop gave money or goods on credit to {NAME} (he took) / not a question about his balance / entry_got (direction!), party_balance.
- **entry_got**: a STATEMENT that {NAME} paid or returned money to the shop (he gave) / not a question / entry_gave (direction!), party_balance.

People and payments (tier B)
- **party_phone**: one person's phone number / not the shop's phone (-> shop_info) / party_details, shop_info.
- **party_details**: one person's details: address, village, since when / not the balance / party_balance, party_phone.
- **party_last_payment**: when one person LAST paid (past) / not when he will pay / party_when_pays, party_promise.
- **party_when_pays**: when one person is EXPECTED to pay (future) / not the promised day said by him (-> party_promise) / party_promise, party_last_payment.
- **party_promise**: the day a person PROMISED to pay / party_when_pays.
- **party_limit**: one person's credit limit, how far credit can go for him / not his balance / party_balance.
- **likely_payers**: who (no name) may pay today or soon / not one named person (-> party_when_pays), not who has not paid (-> not_paid) / not_paid, party_when_pays.

Goods (tier A for goods_stock and low_stock, B otherwise)
- **goods_price**: the SELLING rate of one {ITEM} / not the buying rate (-> goods_suppliers) / goods_suppliers.
- **goods_suppliers**: the buying rate of one {ITEM}, who sells it to me, who is cheapest / not the selling rate / goods_price.
- **goods_buyers**: which customers bought one {ITEM} / not how much of it sold (-> goods_sold) / goods_sold.
- **goods_sold**: how much of one {ITEM} went out in sales / not the money sale of the shop (-> sales_*), not who bought it / goods_buyers, sales_period.
- **goods_stock** (A): how much of one {ITEM} is there or left, how long it lasts / not money left (-> to_get, party_balance) (BC-1343), not which items are low / low_stock, count_products.
- **low_stock** (A): which items are low, finishing, to be ordered (no item named) / not how many products (-> count_products) / goods_stock, expiring, count_products.
- **expiring**: which batches or items are near expiry / not low stock / low_stock.
- **deliveries**: goods that came in from suppliers in a span / not the bill count (-> bills_today), not goods customers brought back (-> returns_today) / returns_today, bills_today.
- **returns_today**: goods customers brought back in a span / not deliveries / deliveries, goods_sold.

Book status (tier A for today_summary and book_summary, B otherwise)
- **today_summary**: what needs my attention today, the day's briefing or report, what is pending or left to do today / not what was already done (-> activity), not the date / activity, date_time, book_summary.
- **book_summary**: the whole book in totals, overall position, a full report / not today only / today_summary, to_get.
- **activity**: what was written, changed or deleted, and by whom / not what is pending / today_summary, entries_today.
- **cheques_status**: cheques pending, due, bounced / plans_status.
- **plans_status**: instalment plans running or due / cheques_status, party_promise.
- **staff_salary**: wages or advances due to staff / not supplier payables (-> to_give) / to_give.

## 2. The cell grid and the targets

**Size.** +13,000 rows: every language roughly doubles (+1,250 to +1,700 against ~1,486 today). [A]

**Per language** (weights from the facts table: held-out misses and the owner's own language):

| Language | Group | Rows | Why |
|---|---|---|---|
| ur-Latn | G1 | 1,700 | the owner's own language; owner_1000 is the set with most misses |
| ar | G3 | 1,550 | most held-out misses (11) |
| fa | G3 | 1,500 | 9 misses |
| ur | G1 | 1,450 | Urdu-script users; script-mismatch from voice |
| id | G3 | 1,450 | 7 misses; Latin features shared with ur-Latn and en (window plan risk 7) |
| bn | G2 | 1,400 | 7 misses |
| sd | G1 | 1,400 | 5 misses; thin native data |
| hi | G2 | 1,300 | 4 misses |
| en | G2 | 1,250 | 1 miss |
| **Total** | | **13,000** | G1 4,550; G2 3,950; G3 4,500 |

**Per label**: three tiers, weight A 1.5, B 1.0, C 0.5 (sum 71.5 per language), largest remainder so each language sums exactly:
tier A = the 26 labels of the money figures, counts and boundary classes (section 1 marks them), tier C = the 13 small-talk and action
labels (the label basis T recommends them rule-only, so they get the least), tier B = the other 26. The exact number of every cell is in
`scripts/experiments/class_bank/w5-targets.tsv` (written by `w5_qc.py --write-targets`; its test holds the file to this rule).

| Language | tier A cell | tier B cell | tier C cell |
|---|---|---|---|
| ur-Latn | 35-36 | 24 | 12 |
| ar | 32-33 | 22 | 11 |
| fa | 31-32 | 21 | 11 |
| ur, id | 30-31 | 20 | 10 |
| bn, sd | 29 | 19-20 | 10 |
| hi | 27-28 | 18 | 9 |
| en | 26 | 17-18 | 9 |

**Registers** (every row carries exactly one `reg=`; share of each cell, rounded; whole pool in brackets):

| reg | share | pool | What it is (all languages) |
|---|---|---|---|
| plain | 20 % | 2,600 | neutral everyday wording |
| polite | 12 % | 1,560 | courtesy forms and please-words of the language, respectful pronoun |
| rushed | 14 % | 1,820 | 1 to 4 words, telegraphic, no grammar words |
| voice | 14 % | 1,820 | as a speech recogniser writes it (section 3) |
| mixed | 12 % | 1,560 | code-mixed (section 3) |
| worried | 9 % | 1,170 | anxious: money stuck, fear of loss, urgency; still one clear ask |
| rude | 9 % | 1,170 | impatient, blunt, scolding the assistant; no slur, no profanity beyond mild, no abuse of a group |
| long | 10 % | 1,300 | 15 to 40 words: context or a story, then ONE ask (the label's), which may come last |

**Form** (`form=`): `q` question, `c` command or request (imperative), `s` statement (entries, greetings, thanks, praise, bye, address).
In every cell of a data label (not tier C, not entry_*) at least 30 % `q` and 30 % `c`. entry_gave / entry_got rows are `s`; act_* are `c`.

**Weighting to the confused cells.** Inside tier A, the hard-negative minimum (section 4) puts at least 6 rows of every tier A cell on a
boundary family; in ar, fa, id and bn (the most missed languages) at least 8. A cell may not exceed its target by more than 2 rows. [A]

## 3. Register details per language (what "voice" and "mixed" mean)

| Language | voice (speech-recogniser errors) | mixed (code-mixing) |
|---|---|---|
| ur-Latn | spelling variants of one word (kitna / kitnaa / kitny), split or merged words (kit ne, hoga / ho ga), numbers as words or digits, no punctuation, a dropped short word | English business nouns in Roman Urdu grammar (sale, stock, payment, total, customer) |
| ur | split or merged words, ہ / ه and ی / ے slips the language allows, digits or number words, no punctuation | English nouns written in Urdu letters or in Latin (at most half the letters Latin) |
| sd | ڪ / ک and ي / ی slips are NOT allowed (the QC refuses them); split or merged words, number words, missing hamza | Urdu or English nouns in a Sindhi sentence |
| hi | nukta dropped (ज़ / ज), chandrabindu / anusvara swaps, English words in Devanagari spelt by sound, digits or words | English nouns in Devanagari or Latin (Hinglish), Hindi grammar |
| bn | vowel-sign variants, split or merged words, digits Bengali or ASCII | English nouns in Bengali letters or Latin, Bengali grammar |
| ar | hamza dropped (ا for أ / إ), ة written ه, ى written ي, dialect spellings (Gulf, Egyptian, Levantine), no punctuation | English or French loanwords (in Arabic letters or Latin), dialect words |
| fa | ZWNJ missing or a space for it, colloquial forms (میشه, چقده), split verbs, digits Persian or ASCII | English loanwords (in Persian letters or Latin) |
| id | merged or split words, informal clipped forms (brp, udh, gk) as speech-to-text writes them, numbers as words | English business words (report, cek, stock, profit) in Indonesian grammar |
| en | homophones a recogniser makes (sail / sale, to / two, there / their), dropped articles, run-on words, numbers as words | South Asian or Gulf trade words in English grammar (lakh, crore, udhaar, khata, riyal) |

**Noise never touches** (plan K7): the decisive word of the label (it may be misspelt only so that a person still reads it at once), the
direction markers of money (Roman Urdu ne / ko / se, their equivalents in every language), negation, tense, and the value of a number.

## 4. Hard negatives: the boundary families

**4.1 How they are written.** A family has two or more SIDES, each a bank label. A hard-negative row is a row of one side written in the SAME
frame as a row of another side, with only the decisive meaning changed; both rows carry the same `hn=HN-xx` and each counts towards its
own label's cell. The meaning of each side is the English gloss in `w5-spec-glosses.tsv` (never copied). Minimum: 6 hn rows in every tier A
cell (8 in ar, fa, id, bn), 3 in a tier B cell that is a side of a family. [A]

| Family | Sides (labels) | Decisive cue | Class it teaches |
|---|---|---|---|
| HN-01 | app_about, abilities / profit | the benefit or gain word with the app or the assistant as its object vs the shop's money over a span | BC-1341 |
| HN-02 | invoices_today, tickets_today / sales_today, sales_period | a document noun counted vs an amount word (value, total, how much money) | BC-1342 |
| HN-03 | goods_stock, low_stock, today_summary / to_get, party_balance | "left / remaining" with goods or work vs with money or a person | BC-1343 |
| HN-04 | who_owes_most / to_get / not_paid | superlative + dues + which customer vs the total vs the late list | BC-1344 |
| HN-05 | app_opens, calculator_uses, entries_today / collected | a count of times or of records vs a money amount; "add and subtract" is arithmetic | BC-1345 |
| HN-06 (ar only) | count_products / low_stock | the Arabic how-many word vs an Arabic low, finished or running-out word | BC-1346 |
| HN-07 | today_summary, book_summary / count_customers | a report or briefing request vs a counting word | BC-1347 |
| HN-08 | not_paid / count_customers / to_get | a list of people WITH a debt word vs the number of people vs the money total | BC-1348 |
| HN-09 | sales_today / profit / collected / cashbook_today / drawer | sold vs earned over cost vs paid in vs in-and-out vs cash in hand | window 3 noise rows |
| HN-10 | sales_today / sales_period | today vs any other span | label map close pair |
| HN-11 | entry_gave / entry_got / party_balance | who handed whom (the direction markers) vs a question | money side (hard zero) |
| HN-12 | to_get / to_give | owed to me vs owed by me | money side |
| HN-13 | party_last_payment / party_when_pays / party_promise / likely_payers | past vs expected vs promised vs nobody named | person facets |
| HN-14 | goods_price / goods_suppliers / goods_sold / goods_buyers | sell rate vs buy rate vs quantity sold vs who bought | goods facets |
| HN-15 | bills_today / deliveries / returns_today | bill count vs goods in vs goods back | label basis I |
| HN-16 | maker / privacy / languages / backup_status / help_howto | the about-the-app questions | label basis I |
| HN-17 | who_are_you / owner_name / shop_info / address | whose name, or only a call | label basis I/T |
| HN-18 | today_summary / activity / date_time / book_summary | pending today vs done today vs the date vs the whole book | label map close pair |
| HN-19 | abilities / help_howto | everything it can do vs how to do one task | label map close pair |
| HN-20 | goods_stock / count_products / expiring | one item's quantity vs how many products vs near expiry | |
| HN-21 | staff_salary / cheques_status / plans_status / to_give | wages vs cheques vs instalments vs supplier payables | |
| HN-22 | returns_today / goods_sold / sales_today | goods back vs one item sold vs the day's money | |

**4.2 Direction (HN-11, HN-12).** entry_gave = the SHOP handed money or goods to {NAME} (he took, he owes more); entry_got = {NAME}
handed money to the shop (he paid, he owes less). Every language marks this by case or verb (Roman Urdu: {NAME} ko diye / {NAME} le gaya =
gave; {NAME} ne diye / {NAME} se aaye = got). Every entry row is read in full at QC (section 6). A row whose direction a reader cannot
decide is not written.

**4.3 Not written (no label: the rules' business, lesson 166).** The benefit of a medicine, a crop or anything that is not the app, the
assistant or the shop's money; a list of customers with no debt word; a report of customers; who BOUGHT the most (a buyer ranking);
"speak in Urdu" (a setting); out-of-scope chat (weather, news). These go to the engine's rules (batch E's E1, E7, E8), not to data.

## 5. Public datasets and rights

Used for phrasing STYLE only (what polite, rushed, code-mixed or crowd-written asking looks like in a language); **no row of any dataset is
copied, translated or imported in W5**, because (a) almost none of their intents is one of our 65 meanings (only a date/time query and a
greeting map), and (b) the cycle's gate has no source kind for an outside dataset row (`SOURCES` = claude-input, checklog-class, synthetic,
pair; adding one is a code change for the owner's yes). [A]

| Proposed id | Dataset | Licence (read on its own page, 16 Dec 2026) | Our languages | Verdict for W5 |
|---|---|---|---|---|
| RS-06 (exists) | MASSIVE (Amazon Science) | CC BY 4.0 (https://huggingface.co/datasets/AmazonScience/massive, card) | ur-PK, hi-IN, bn-BD, ar-SA, fa-IR, id-ID, en-US; NO Sindhi, NO Roman Urdu | allowed; style reference only (its datetime_query and general_greet intents are the only near matches: date_time, hello); attribution "MASSIVE, Amazon Science, CC BY 4.0, built on SLURP" if ever imported |
| W5-RS-a | CLINC150 / oos-eval (Clinc) | CC BY 3.0 Unported (https://github.com/clinc/oos-eval, LICENSE file) | English only | allowed; style only (short crowd-written requests, banking-like intents); not imported |
| W5-RS-b | Banking77 (PolyAI) | CC BY 4.0 (https://huggingface.co/datasets/PolyAI/banking77, card) | English only | allowed; style only; its intents are a bank's, not a shop ledger's |
| W5-RS-c | HWU64 / NLU Evaluation Data | CC BY 4.0 (https://huggingface.co/datasets/nlu_evaluation_data, card) | English only | allowed; style only |
| W5-RS-d | MTOP (Facebook) | "unknown" on the card read (https://huggingface.co/datasets/mteb/MTOPIntentClassification) | en, hi among six | NOT used: licence not confirmed on a page of the dataset's own |
| RS-40 (exists) | Hinglish TOP (Google Research) | Apache 2.0 (read 30 Nov 2026, plan P1) | romanised Hindi | allowed; lexicon/style of code-mixing only, as RS-40 says |
| RS-42 (exists) | UCI Roman Urdu | CC BY 4.0 (read 30 Nov 2026) | Roman Urdu | allowed; spelling-variant style only, as RS-42 says |
| RS-41 (exists) | Dakshina | CC BY-SA 4.0 | ur, sd romanisation | NOT used (ShareAlike; plan decision 3 stands) |
| W5-RS-e | The W5 pool itself | ai-output (Claude, RS-02's terms; owner's ask of 16 Dec 2026: Claude outputs may train this non-competing specialised classifier, as the coordinator recorded) | all nine | used as INPUT examples under D25; labels need `label=rule` or `label=owner` before training (section 7) |

The proposed rows are added to `docs/hudhud-rights-register.tsv` at merge, with the freeze record updated by the owner's yes (the register is
G0-hashed); W5 adds no source to the data manifest until then.

## 6. QC protocol (`scripts/experiments/class_bank/w5_qc.py`, tests `test_w5_qc.py`)

**Automatic checks, every row** (a refused row is rewritten by its generator in a NEW frame, never nudged a word at a time towards a
protected row; window plan part 4 rule 3):
1. format: 5 columns; language one of nine and of the job's group; label one of the bank's 65; source `synthetic`; tags `W5;g=..;reg=..;form=..[;hn=..]`, no `label=`;
2. script: Latin languages only Latin letters; others at least half their letters in their own script; the measured letter rules (section 0); a Latin row that reads as another Latin language (none of its own function words, two of another's) is refused (false refusal on training rows: under 1 % for each of en, ur-Latn, id, tested);
3. privacy: only `{NAME}` / `{ITEM}`; no app or assistant name in any script; no common real first name; the cycle's own capital-word and test-book-name rule; no phone shape, no digit run of 9+;
4. duplicates: folded key and masked key (`hudhud_sets.key`, `near_key`) against bank.tsv, `additions-w*.tsv` and the pool; same key, other label = label conflict;
5. near rows (3-gram Jaccard of `near_key`): a spec gloss >= 0.80 refused; same label as a bank, additions or earlier pool row >= 0.90 refused; another label >= 0.80 goes to REVIEW unless both pool rows carry the same `hn` (a designed minimal pair);
6. the leak gate `hudhud_cycle.py gate --leak-only` (exact, 3-gram 0.80, D37 word and edit rules) against held-out, owner and review sets, and with `--sealed` / `--reserve` folders when given: refusal = refused; REPORT = REVIEW;
7. rules-only reader (`--rules`: `w5_rules_read.sh` compiles the engine with `W5RulesRead.kt`, reads only the pool file, no sense): a row the rules read on FIRM ground as another label goes to REVIEW.

**The read (Opus, never the generator).** `read-list.tsv`: every REVIEW row, every entry_gave / entry_got row, and a seeded 5 % of each
language's accepted rows spread over the labels. Verdicts `ref<TAB>OK|WRONG` go back with `--verdicts`. A WRONG row is dropped. A cell
with a WRONG row and unread rows is ESCALATE: read in full. A fully read cell with more than 3 % wrong is REJECT: all its rows out, the
generator rewrites the cell, and it is read again. A REVIEW row enters only with an OK verdict. ar, fa, sd, bn, id rows are marked "not
native-verified" (D17, D82); a native read is a release item, not a window gate. A REVIEW row that is right but read FIRM otherwise by the
rules is kept AND counted against its engine class (BC-1341..1348): the sense cannot overturn firm ground below 0.99, so such rows only pay
off after batch E.

**Outputs** (`--out`): `qc-rows.tsv`, `cells.tsv` (target, usable, short, registers, forms, hn, read, wrong, status), `read-list.tsv`,
`pool-checked.tsv`, `pool-accepted.tsv`, `summary.md`, `gate-leak-only.txt`.

**Pool ready** when: every cell has >= 90 % of its target usable and no cell is ESCALATE or REJECT; each register within 3 points of its
share per language; every tier A cell has its hn minimum; the leak gate ran clean with the probe folder as `--sealed` (window plan part 4
rule 2; the integrator runs it, no agent opens the folder) and, after the owner's yes, the owner-dev folder.

## 7. Acceptance: how the pool enters training

1. Labels (D25 a): a row the rules-only reader reads on FIRM ground as its own label gets `label=rule`; every other row gets `label=owner`
   only after the owner approves section 1's boundary notes as the labelling rule (one list in Roman Urdu, like window plan O1). Until then
   the ledger check refuses the rows, as it should.
2. Merge `pool-accepted.tsv` of G1-G3 into `build/w5/additions.tsv`; QC again on the merged file (cross-group duplicates); ledger check.
3. Training window 5 through the UNCHANGED gates: `scripts/hudhud_cycle.sh --additions build/w5/additions.tsv --review-rule w3 --sealed <probe and
   owner-dev> --out build/tw5/cycle1` (ten ensembles 1000..10000), then the window 3 analysis' acceptance 6.5 with the D15-20 consistent-loss
   rule (no row with base-right minus candidate-right >= 6 of 11; a money one is NO-SHIP), W1-W8 of the window plan. It ships ONLY on SHIP.
   At most 3 cycles; between cycles only the DATA changes (for example a cell taken out), never a threshold.
4. Run window 5 only after engine batch E is in (the rules-only masked money count below 94): a pool this size re-learns every knife-edge row
   the rules leave (window 3 Fact 1), so without batch E it would mostly measure churn, not the data. [A, recommended]
5. Also measured before SHIP (owner's standing ANR priority): `sense.bin` size and `hudhud_speed_sample.py --check` on the candidate; a sense
   that grows past the speed budget is NO-SHIP whatever the accuracy.

## 8. The three generator jobs

One fresh Sonnet agent per job (or per language of a job: then each writes `w5-pool-Gn.<lang>.tsv` and the coordinator joins them in the
language order of the prompt). The prompts are self-contained; each agent reads this spec's sections 1-4 and nothing protected.

| Job | Languages | Rows | Prompt | Output |
|---|---|---|---|---|
| G1 | ur (Urdu script), ur-Latn, sd | 4,550 | `scripts/experiments/class_bank/w5-prompts/G1.md` | `scripts/experiments/class_bank/w5-pool-G1.tsv` |
| G2 | hi, bn, en | 3,950 | `scripts/experiments/class_bank/w5-prompts/G2.md` | `scripts/experiments/class_bank/w5-pool-G2.tsv` |
| G3 | ar, fa, id | 4,500 | `scripts/experiments/class_bank/w5-prompts/G3.md` | `scripts/experiments/class_bank/w5-pool-G3.tsv` |

Firewall (plan 2 and window plan part 4): generators never open held-out, owner, review, probe, sealed or owner-dev files, the class bank's
example column, `shared/hudhud/<lang>.tsv` (the first-round files hold the held-out rows) or this repository's measured-set resources; they
read only `shared/hudhud/more/<lang>.tsv` (training rows), the targets, the glosses and this spec. A writer who has seen a protected set may
not write data (window plan rule). QC prints protected rows by file:line only.

## 9. Risks and stop rules (added to plan P1 section 6)

| Risk | Stop when |
|---|---|
| Label noise at scale | a language's 5 % sample > 3 % wrong overall: double its sample to 10 %; > 3 cells REJECT in one language: stop that language's generator and find the cause |
| Template monoculture | a cell where one frame (the same words but the decisive one) carries more than 2 rows, or fewer than 5 frames: rewrite |
| Exam fitting | any leak REPORT accepted only by Opus with the frame clearly different; > 0.5 % of a job refused for leakage: stop the job and find the cause (plan stop rule) |
| Shared Latin features (id with ur-Latn / en) | W5 per language in the cycle; an owner-list loss traced to id rows: take id out of cycle 2 |
| Size and speed | `sense.bin` or reading speed past budget: NO-SHIP |
| Privacy | any real name, phone or the product's names in a row: purge, report |
| Shariah | rows naming interest (sood / riba) state facts only, no advice; rulings to a qualified scholar (plan P1) |

## 10. For the owner (decisions, Roman Urdu message by the integrator)

1. Section 1's boundary notes as the labelling rule (`label=owner`): yes or corrections.
2. The proposed rights rows (W5-RS-a..e) into the register (it is G0-hashed: the freeze record is updated with them).
3. Window 5 after batch E (section 7 item 4): yes.

## W5 QC result (16 Dec 2026)

Run: `w5_qc.py --pool /tmp/w5all.tsv --sealed <probe folder> --rules --verdicts scripts/experiments/class_bank/w5-qc-verdicts.tsv`
(w5all.tsv = w5-pool-G1, -OWNERAI, -G2, -G3 in that order; the refs `w5all.tsv:<line>` count lines of that file). Coordinator's decision
for the owner's budget: window 5 trains on ACCEPT rows only; REVIEW rows wait; REFUSE rows are dropped.

**Read (Opus).** The QC's own seeded 5 % sample of ACCEPT rows (551) plus every ACCEPT entry_gave / entry_got row (479, money
direction read in full): 1,030 rows, 3 WRONG (0.29 %). Then the 4 cells with a wrong row were read in full (67 more rows; the few
REVIEW rows inside those cells were read only to close the cell), 1,097 verdicts in all, 48 WRONG.

| lang | sample + money read | wrong (rate) | after full cell reads | final rows (label=rule / no label yet) |
|---|---|---|---|---|
| en | 98 | 2 (2.0 %) | 130 read, 27 wrong | 1,037 (632 / 405) |
| ur | 121 | 0 | 121, 0 | 1,209 (535 / 674) |
| ur-Latn | 162 | 0 | 162, 0 | 1,590 (904 / 686) |
| hi | 102 | 0 | 128, 17 | 1,068 (588 / 480) |
| bn | 93 | 0 | 93, 0 | 1,128 (541 / 587) |
| ar | 120 | 0 | 120, 0 | 1,294 (534 / 760) |
| fa | 115 | 0 | 115, 0 | 1,194 (474 / 720) |
| sd | 106 | 1 (0.9 %) | 115, 4 | 1,180 (454 / 726) |
| id | 113 | 0 | 113, 0 | 1,189 (641 / 548) |
| all | 1,030 | 3 (0.29 %) | 1,097, 48 | 10,889 (5,303 / 5,586) |

All 479 money-direction rows: OK (no gave/got flip found).

**Cells rejected (4, dropped from window 5, not rewritten now):**
- en goods_stock (26 rows, 26 wrong) and hi goods_stock (27 rows, 17 wrong): generator G2 wrote "what is my whole stock WORTH /
  total stock value" with no item; goods_stock is how much of ONE {ITEM} is left, and stock value is none of the 65 labels. Found by
  the sample in en; a scan of every goods_stock row without {ITEM} in all nine languages then found the same class in hi only (the sd
  rows without {ITEM} name a common good such as sugar or rice and are right). Rewrite: one {ITEM} per row, quantity or "how long it lasts".
- en address (8 rows, 1 wrong: "hello hello, are you there" is can_talk) and sd hello (10 rows, 4 wrong: "hello hello, where are you /
  do you hear" is can_talk; "hello, how are you" is how_are_you): over 3 % wrong once read in full, so out by the rule.

Not read: 35 cells (en 10, ur 2, hi 8, bn 6, fa 3, sd 3, id 3) drew no row in the 5 % sample; they stay OPEN and their ACCEPT rows are in.

**additions-w5.tsv** (`scripts/experiments/class_bank/additions-w5.tsv`): 10,889 rows = `pool-accepted.tsv` after verdicts (checked
equal), format `lang<TAB>label<TAB>sentence<TAB>synthetic<TAB>W5;g=..;reg=..;form=..[;hn=..][;label=rule]`, names and goods kept as
{NAME} / {ITEM} (the cycle's rule, as in additions-w2). `label=rule` only on the 5,303 rows the rules-only reader read on FIRM ground as
their own label (section 7.1, needs no approval); the other 5,586 rows carry no label= yet: they get `label=owner` only after the owner's
yes on section 1's boundary notes (section 10 item 1); until then the ledger check refuses them, as it should.
sha256 `67e966b1fd66c89dc23f9dc3fbda9b261da537d028876f8a65e7ffa9610b377e`.
Leak gate (`hudhud_cycle.py gate --leak-only --sealed <probe folder>`): exit 0, 10,889 sentences, 0 near-duplicates, 0 REPORT lines,
"leak check clean"; reserve not checked (no folder given).

**Left for later:** the 2,293 REVIEW rows (2,158 read FIRM by the rules as another label, the rest leak-gate REPORT, "a person decides")
are kept, unread, for a later release; the 9 REFUSE rows are dropped; the 4 rejected cells wait for a rewrite. By section 6's "pool
ready" rule the pool is NOT ready (REVIEW rows unread, the 4 cells at 0 usable); window 5 goes ahead on the coordinator's ACCEPT-only
decision, still after batch E (section 7.4).
