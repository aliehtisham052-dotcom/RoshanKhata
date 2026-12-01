# Training-data plan for P1: wide, open, rights-clean, sealed-exam-safe (30 Nov 2026)

Docs only (P0): no data generated, nothing committed or pushed. Scope of the gate is unchanged (brief C1: Roman Urdu + English,
money direction and payment intent). What is new is the WIDTH of the training data (owner's direction of 30 Nov 2026, recorded
in `docs/test-a-quota-and-evaluator-30nov2026.md` section E). Product names are not used: "the app" and "the chatbot" only.
The repo's script and file paths below still carry an internal name: strip them before any part of this file goes to an outside AI.
Tags: **[V: source]** = VERIFIED (read on that page or in the repo on 30 Nov 2026); **[A]** = ASSUMPTION (a design choice
or an estimate, not measured). Research pages are used for ideas and categories only unless the row says the licence allows copying.

## 0. Facts first (repo, 30 Nov 2026)

| Fact | Figure | Tag |
|---|---|---|
| Training bank | 13,374 rows, 2 columns (`meaning<TAB>sentence`), 65 meanings, 1,469-1,495 rows per language | [V: repo, `hudhud_sets.py --jsonl`] |
| Money-direction rows in the bank (entry_gave, entry_got, to_get, to_give) | ur-Latn 90, en 92 (22-23 per meaning per language; 825 in all 9 languages) | [V: repo, re-counted 30 Nov by review: the train split of `hudhud_sets.py --jsonl` (language from the file name) = bank.tsv rows] |
| Who wrote the bank | Claude, both rounds (rights row RS-02, verdict RESTRICTED) | [V: docs/hudhud-data-manifest.tsv, rights register RS-02] |
| Other sets | heldout 1,170; owner 1,200; review 2,282 (dev and regression only) | [V: repo] |
| Trades, countries | 25 `Trade` values; 38 `ShopCountry` values (incl. OTHER); no Philippines | [V: Trade.kt, ShopCountry.kt] |
| Near-duplicate key in code | character 3-grams, Jaccard >= 0.80, names/goods/numbers masked (the plan text says 5-grams) | [V: scripts/hudhud_sets.py:405-463] |

Meaning: the pilot cells today hold about 90 sentences per language, all from one AI writer whose terms are RESTRICTED. The
pilot needs a new, wider and rights-clean pool; it cannot be grown by more of the same.

## 1. Taxonomy found (task, angle, trade, country, noise) with sources

**1a. Tasks shopkeepers record or ask about** (from public help pages, app listings, studies; categories only, no text copied):

| Task | Seen where | Tag |
|---|---|---|
| Money given / money received per customer, with date and note | Khatabook features blog | [V: https://khatabook.com/blog/khatabook-app-features] |
| Lender vs borrower chosen at entry; an unpaid sale becomes a debt automatically | BukuWarung guide | [V: https://en.dailysocial.id/post/how-to-use-shop-book] |
| Money I owe vs money owed to me; search by amount; several currencies | Arabic-market debt ledger listing | [V: https://apps.apple.com/app/id1467412520] |
| Customer AND supplier ledgers, daily cash in/out, staff pay, stock, bank balance; Urdu, Persian, Pashto, English | DigiKhata listing | [V: https://apps.apple.com/app/id1571599845] |
| Credit purchase logged, SMS to the customer with the balance; works offline | TallyKhata (Bangladesh) article | [V: https://www.tbsnews.net/feature/panorama/tallykhata-digitising-culture-buying-and-selling-credit-154465] |
| Voice-recorded transactions for non-literate traders; year-start settling of dues (Halkhata) | Daily Star, 2017 | [V: https://www.thedailystar.net/frontpage/halkhata-goes-digital-1391101] |
| Due date, payment reminder by WhatsApp/SMS, payment request link | Khatabook, Lista PH, DigiKhata | [V: Khatabook URL above; https://apps.apple.com/ph/app/lista-ph/id1580527951] |
| Sales, expenses, debts, suppliers, stock; edits not possible (users then re-enter: a correction angle) | Kippa review, Nigeria | [V: https://technext.ng/2022/04/12/kippa-app-promises-simple-bookkeeping-to-smes-but-there-are-questions/] |
| Debt and claim, cheque, loan as separate books | Iranian app titles (search results only; pages blocked by robots) | [V: search titles on cafebazaar.ir, e.g. https://cafebazaar.ir/app/ir.ghostapps.nesiye] |
| Shops sell on credit and also lend cash to families | Morocco, moul hanout | [V: https://www.moroccoworldnews.com/2025/06/215757/moroccos-moul-hanout-government-urges-shopkeepers-to-go-digital-amid-fierce-retail-competition/] |
| Advance received from a customer | POS help page | [V: https://zobaze.crunch.help/en/customer-management/how-to-record-the-advance-received-from-the-customer] |

Why it matters: credit is the core. 44% of informal microfirms keep systematic records, about three quarters in notebooks; firms
that give instalment credit are 37 points likelier to keep them [V: https://accounting.wharton.upenn.edu/wp-content/uploads/2025/10/AguilarLindRamesh.pdf].
In Nairobi about 40% of dukas track sales only by hand; app records helped recover 30% more credit sales
[V: https://nextbillion.net/digital-solutions-for-micro-retailers/]. Bangladesh grocery: $4.2B of $9.2B a year on credit
(2017, citing the World Bank) [V: Daily Star URL above].

**1b. Angles of asking (pilot cells).** F01-F10 are the hard-negative families of the plan section 7 [V: brief lines 334-345].
Added from research:

| Angle | Example shape (invented, illustration only) | Source / tag |
|---|---|---|
| Case marker decides side (ne / ko / se) | "{N} ne 500 diye" vs "{N} ko 500 diye" | plan F01 [V: brief]; repo `hudhud_pairs.py` [V] |
| Lender/borrower framing instead of gave/got | "maine {N} ko udhaar diya" | BukuWarung [V] |
| Owe framing (who owes whom) vs cash framing | "{N} ke 500 baqi hain" | Arabic app, Persian titles [V]; label schema `side` vs `cash_direction` [V: docs/label-schema-30nov2026.md] |
| Unpaid sale = credit (goods, no cash) | "{N} ko 3 bori di, paise baad mein" | BukuWarung [V]; F04 [V] |
| Channel words (wallet/bank transfer, cheque) | "jazzcash pe bhej diye", "cheque diya" | DigiKhata bank, Persian cheque books [V]; wallet words [A] |
| Advance, partial, refund | "advance liya", "{N} ne bill ka aadha de diya" | zobaze [V]; F06, F10 [V] |
| Reminder / request intent (no entry) | "{N} ko yaad dilao" | Khatabook, Lista PH [V] |
| Correction of an earlier entry | "kal wali entry ghalat thi" | Kippa review [V]; dialogue states [V: brief section 6] |
| Code-switching (English nouns, Urdu grammar) | "payment receive ho gayi" | Hinglish TOP exists for this pattern [V: https://github.com/google-research-datasets/Hinglish-TOP-Dataset]; Khatabook offers a mixed Hindi-English UI [V] |
| Short / elliptic | "{N} 500" | [A] owner to confirm |
| Second currency | "20 dollar diye" | label schema rule 3 [V] |

**1c. Noise.** Roman Urdu has no standard spelling: "zindagi" appears in 5 spellings, "mahabbat" in over 70 variants
[V: https://arxiv.org/pdf/2004.00088]; the authors of a Roman Urdu joint intent+slot study say non-standard spelling leads to poor generalisation and normalise it
(they do not measure the loss) [V: https://pmc.ncbi.nlm.nih.gov/articles/PMC8323726].
Voice: ASR writes numbers as digits or words depending on the system, and formatting can merge a list "100, 2, 1, 1" into
"10211" or split "12:25" [V: https://arxiv.org/pdf/2609.21084]; Urdu ASR errors are mostly substitutions, with word-split
errors ("ho ga" vs "hoga") and spelling variants of common words (best conversational WER about 18%)
[V: https://arxiv.org/pdf/2409.11252]; Whisper's generic normaliser deletes Indic vowel signs [V: https://arxiv.org/pdf/2409.02449]
(the repo's recipe 2 already keeps them [V: docs/hudhud-recipe-25nov2026.md]). No published study of Urdu/Hindi number-word
confusions ("paanch sau" vs "pachaas") was found: that noise type is [A] and must come from our own voice track.
Script mismatch (Roman Urdu speech returned in Devanagari or Urdu script) is a plan tag [V: brief line 332].

**1d. Trades and countries.** Trades = the 25 `Trade` values, goods and units from TradeVocab's strings (reuse, no new
ontology) [V: docs/coverage-map-30nov2026.md section 6]. Money trades AGRI, MEDICAL, KIRYANA, WHOLESALE are weighted
[V: scripts/gen_covering_array.py docstring]. Countries for English: PK, IN, BD, NG, KE, AE, SA, UK [A: chosen from
`ShopCountry` by where the researched apps operate]. Trade-specific payment habits (crop-season payment, tailoring advance,
monthly milk khata, solar instalments) are [A] until the owner confirms them (5 minutes, section 5).

## 2. Data sources by kind, quotas, producer, rights row, firewall

Pool target after de-duplication: **ur-Latn 6,000, en 3,000** rows in the pilot cells [A: sized for a learning curve at 25/50/100%;
grow only if the curve still rises]. Percentages are caps of the pool.

| Kind | What | Cap | Who produces | Rights row (new rows are proposals) | Tag |
|---|---|---|---|---|---|
| K1 Human frames | 40 short frames ("{N} ne {AMT} diye"): 30 Roman Urdu, 10 English, each with its labels | frames, not rows | Owner (typed or dictated) | RS-35 own | [A] |
| K2 Templates | K1 frames (and K3 frames the owner approved) x invented names x amounts (digits, words, hazar/lakh, "5k") x TradeVocab goods x time words | 45%; <= 60 rows per frame | Claude writes the generator code only | RS-36 own (+ RS-03 for TradeVocab words) | [A] |
| K3 Open-weight model on a PC | Qwen3-4B (Apache 2.0, 100+ languages) writes angles for name-free situation text from the TRAINING list only | 25% | Claude runs it (sandbox first, owner's PC only if needed; on 30 Nov the sandbox could not download from huggingface.co: 403) | RS-37 | licence [V: https://huggingface.co/Qwen/Qwen3-4B]; CPU speed [A] |
| K4 Public data | Hinglish TOP (Apache 2.0, LICENSE.md read 30 Nov, standard terms; ~10K human + ~170K generated; non-ledger domains): code-switch patterns and out-of-scope rows. MASSIVE (CC BY 4.0; ur-PK, hi-IN, bn-BD, ar-SA, fa-IR, id-ID, en-US; no Sindhi, no Roman Urdu): out-of-scope RULES rows. Dakshina (CC BY-SA 4.0; ur and sd included): romanisation lexicon for spelling variants only. UCI Roman Urdu (CC BY 4.0; 20,000 sentiment comments): spelling-variant counts only | 10% | Claude | RS-40 Hinglish TOP, RS-06 MASSIVE (exists), RS-41 Dakshina, RS-42 UCI | [V: GitHub URL above; https://huggingface.co/datasets/AmazonScience/massive/blob/main/README.md; https://www.github.com/google-research-datasets/dakshina; https://archive.ics.uci.edu/dataset/458/roman+urdu+data+set] |
| K5 Other AIs | Gemini API free tier (terms bar only models that compete with Gemini/AI Studio; free-tier prompts may be read by Google) and DeepSeek API (terms expressly allow training other models). DeepSeek's API is PAID (fees come from a topped-up or granted balance): use it only if a free granted balance exists, never top up; otherwise K5 = Gemini only (<= 12%) and the rest of the 20% goes to K3. Synthetic, name-free prompts only | 20%, each <= 12% | Claude prepares the name-free prompt; owner's yes per service | RS-38 DeepSeek, RS-39 Gemini | [V: docs/ai-terms-check-30nov2026.md; https://platform.deepseek.com/api-docs/quick_start/pricing] |
| K6 Hard negatives | One-word partners (ne/ko/se, nahi, dega/dunga, bori vs rupay) for every positive | inherits the parent's kind | `scripts/hudhud_pairs.py` (exists) | parent's row | [V: repo] |
| K7 Noise layer | Spelling variants, digit/word swaps, word splits, script-mismatch copies; never touches ne/ko/se, nahi, tense words (label must not change) | <= 30% of rows noisy | Claude (rules) + owner's own voice: he reads 40 invented TRAINING sentences, Whisper on the PC transcribes | RS-43 own voice + Whisper | rule [V: brief section 8 item 5]; Whisper code and weights MIT [V: https://github.com/openai/whisper] |
| Rejected | (Claude-written new sentences: relaxed by D25 on 30 Nov 2026, input examples only under five conditions; see the end of this plan); OpenAI outputs (terms unclear); ERUPD (made with GPT-3.5, GPT-3.5 Turbo Instruct and Claude Opus plus volunteers' WhatsApp chats; no licence stated); Roman Urdu navigation-query data (no dataset licence stated); RUWV-NSR (no licence stated) | 0 | - | rows marked rejected | [V: https://arxiv.org/html/2412.17562v1; PMC URL above]; RUWV-NSR [A: name and licence not found on the cited pages] |

Every research page in section 1 gets one register row "RS-44 taxonomy ideas, no text copied" listing its URL; all of them
say "all rights reserved" or state nothing [V: footers read], so no sentence is taken from them.

**Existing bank (RS-02).** UPDATED by D25 (30 Nov 2026, 23:59): the Claude-written bank MAY be in the P1 student pool as input examples under D25's five conditions (labels from rules or humans, never Claude as target; never for C5; never in the exam or R; tagged; revocable). Earlier recommendation (kept out) is withdrawn; C0 keeps it as today.
The student's OTHER bucket (not money) comes from K3, K4 and K5. Owner decides [A].

**Leak firewall (Test A, reserve R, dev sets):**
1. The 50 exam situations (chosen by Claude on the owner's word; file outside the repo, still in Claude's sandbox until the
   owner takes custody; SHA-256 `68c4be6c...2929e1efa` in the Test A doc) are never opened by any generator, never pasted into
   a prompt, never used as seeds. Generators read only the training situation list (the other 50 pool lines plus section 1)
   [V: test-a doc section E]. No example in this file may copy an exam situation (review of 30 Nov replaced one that did).
   The training situation lines were written by Claude: they are prompts only, never copied as training rows; whether
   another model's paraphrase of them counts as Claude-written under C10 is the owner's decision [A].
2. The AI that writes exam sentences must differ from every AI that writes training data (brief section 7, Test A author
   table: "Claude nahi, aur wo bhi nahi jo training data banata ho"): not K3's model and not K5's services. If K3 is Qwen3 and
   K5 is Gemini (and DeepSeek), the exam AI is another one. Owner decides (Test A open decision 3) [V: brief section 7].
3. The second human and the shopkeepers write exam text only; their sentences and voice never enter training. Check-log rows
   never do; only a mistake's class does [V: label schema section 2].
4. Every pool row passes the existing gate before training: exact and near (3-gram Jaccard >= 0.80) against heldout, owner,
   review and sealed sets (`hudhud_cycle.py gate --sealed DIR`, run by the owner on his PC) [V: docs/hudhud-training-cycle.md].
   **Closed 1 Dec 2026:** the sealed reader now takes `sentence` by header name (`hudhud_sets.sealed_records`, tests in scripts/test_hudhud_testa_eval.py);
   the gate's pass is meaningful again. (Was: the reader took the wrong column; [V: test-a doc section B].)
5. Plan says char 5-gram Jaccard (brief section 7, custody paragraph), code uses char 3-grams (`_grams`, `NEAR_JACCARD` 0.80).
   At the same 0.80 the 3-gram rule is stricter: on today's sets it flags 744 cross-set pairs vs 514 for 5-grams (train x
   heldout 94 vs 31), and every 5-gram pair is also a 3-gram pair (0 missed, 230 extra) [V: review run of 30 Nov, the code's
   `near_duplicates` with `_grams` swapped]. Keep the 3-gram rule and correct the plan text by a change request (owner's yes).

## 3. Coverage targets and the L0-L3 rule

Rule (brief line 427): L0 unsupported, L1 experimental (no right to write money), L2 beta (after native review AND its own
exam), L3 supported (named tasks only). **No language goes above L1 without its own sealed exam.** [V: brief]

| Language | Label today [A: mapped by this plan, not yet decided] | P1 training rows | Kinds | Own exam | Highest label after P1 |
|---|---|---|---|---|---|
| ur-Latn | L1 | 6,000 | K1-K7 | Test A, 400 | L2 for money direction, only if G1 passes |
| en | L1 | 3,000 | K1-K5, K7 | Test A, 100 | L1 (n < 300 is "unknown"; L2 needs >= 300 English exam sentences) [A] |
| ur (Urdu script) | L1 | 1,000 (script-mismatch copies + K3/K5) | K3, K5, K7 | none | L1 |
| hi | L1 | 600 | K3, K5, K4 | none | L1 |
| sd, ar, fa, bn | L1 (D17 "beta", AI-reviewed only) | 300 each | K3, K5 | none | L1 |
| id | L1 | 300 | K3, K5 | none | L1 |

The non-pilot rows are trained into the student only if an ablation shows the pilot cells do not drop [A]. Open question for
the owner: today's bank teaches money-entry meanings in all 9 languages [V: repo], so the engine may open money drafts in
L1 languages, which the L-rule forbids; whether L1 languages get CLARIFY-only for money is his decision [A].

| Trade group | ur-Latn rows per trade | en rows per trade | Total |
|---|---|---|---|
| AGRI, MEDICAL, KIRYANA, WHOLESALE | 400 | 150 | 1,600 / 600 |
| The other 21 trades | 150 | 60 | 3,150 / 1,260 |
| Trade-neutral | rest | rest | 1,250 / 1,140 |

English per country (PK, IN, BD, NG, KE, AE, SA, UK): >= 150 rows each, with that country's currency word as BOOK and one other
currency as SECOND (CLARIFY) [A]. Roman Urdu: >= 150 second-currency rows (riyal, dirham, dollar) [A].

## 4. Coverage check: does the wide data cover the taxonomy?

Each pool row carries a sidecar record: `id, language, script, task, status, family (F01-F10/G), angle, noise, trade, country,
source_kind, rights_id, frame_id, generator_version`. The reader copies the header-by-name pattern of `scripts/hudhud_checklog.py`
(no second reader design) [V: test-a doc section B].

Reuse, not rewrite (all exist [V: repo]):
- `scripts/hudhud_sets.py --jsonl` gives one view of every set; its `near_duplicates` gives diversity clusters.
- `scripts/hudhud_baseline_inventory.py` already imports `hudhud_sets.py` and prints counts: extend it with the sidecar columns.
- `scripts/gen_covering_array.py` makes the required language x trade x country pairs (money trades as triples): its rows are the
  cells that must not be empty.
- `scripts/hudhud_glossary.py` lists the engine's concept words per language; counting those words in the pool (a small
  addition) shows lexicon coverage.
- `scripts/hudhud_calib_folds.py` splits the bank by paraphrase family (bank position and sentence key); for the pool the same
  idea is reused with `frame_id` as the family, so one frame never sits in both training and validation.
- `scripts/hudhud_manifest.py --check` refuses data whose source id has no rights row.

Pass rules per required cell [A]: >= 30 rows; >= 3 distinct frames; >= 2 source kinds; no kind > 50% of the cell; each noise
type >= 5% of each language; script-mismatch side set >= 300 rows. Output: a count table per cell and an **empty-cell report**
(cells with 0, cells under minimum). Any empty required cell = the pool is not ready. Secondary check [A]: e5 on the PC embeds
the pool and each taxonomy angle's description; angles with no pool row within the nearest-neighbour radius are listed.

## 5. Schedule (owner time in minutes; everything else Claude alone)

| When | Owner (only he can) | Claude alone |
|---|---|---|
| P0, week of 1 Dec | 5 min: yes/no on the 6 decisions below | Taxonomy TSV, sidecar spec, rights rows RS-35 to RS-44 drafted, LICENSE file of Qwen3-4B read (Hinglish TOP's read 30 Nov: Apache 2.0) |
| P0 | 15 min: 40 frames (30 Roman Urdu, 10 English), typed or as one voice note | Generator code design; reader fix plan for the sealed check |
| P0 | 5 min: confirm or cross out the trade habits list (section 1d) | Sandbox test: Qwen3-4B speed on CPU (blocked while huggingface.co answers 403 in the sandbox, E1; then the owner's PC) |
| P1, week 1 | 5 min: read 40 invented training sentences into the phone; send the audio | K2/K3/K4/K6/K7 generation; Whisper transcripts; coverage report |
| P1, week 1 | 10 min: spot-check 50 random rows (right/wrong) | K5 prompts, only for services he approved |
| P1, week 2 | 5 min: run one leak-check command on his PC (counts only come back) | Empty-cell report, fill gaps, teacher G1a |

Total owner time: about 45 minutes over three weeks [A]. The six decisions: (1) RS-02 bank out of the student pool;
(2) K5 services (Gemini free; DeepSeek only with a free granted balance) and a different AI for the exam; (3) Dakshina ShareAlike: lexicon use only, or not at all;
(4) L1 languages CLARIFY-only for money; (5) English stays L1 unless >= 300 English exam sentences; (6) 3-gram leak rule kept.

## 6. Risks and stop rules

| Risk | Stop when | Tag |
|---|---|---|
| Rights: a source's terms change or stay unclear (Dakshina SA reach unclear; Qwen3-4B LICENSE file unread, card says Apache 2.0) | Term not re-read on the day of use, or SA applies to the model: drop that source | [V: licences above; A: SA reach] |
| Exam leak | Any pool row near a sealed sentence: drop it; > 0.5% near: stop the generator and find the cause; sealed reader not fixed: no gate | [V: test-a doc B; A: 0.5%] |
| Same AI writes training and exam | Detected: stop, rewrite that part of the pool | [V: brief section 4] |
| Template monoculture | One frame > 5% of a cell, or < 3 frames in a cell | [A] |
| Label errors | Spot check: > 1 wrong in 50 rows from one source: stop that source | [A] |
| Privacy | Any real name, phone number or khata row in the pool: stop, purge, report (gate already refuses capital words and phone shapes) | [V: training-cycle step 4] |
| Synthetic drift | Student far better on generated validation than on the owner's real dev set (gap > 15 points): stop adding synthetic rows | [A] |
| Paid route needed | Any step needs money: stop and ask (owner has no budget) | [V: owner preference] |
| Shariah | Rows naming interest (sood) are labelled as fact only; no advice; rulings go to a qualified scholar | [A: rule; brief C13 V] |
| Whole pilot | G1 fails twice: the brief's one decision (C4 Smart Pack or C0 + data and guards) | [V: brief C8] |

Reproduce the repo facts: `python3 -I scripts/hudhud_sets.py --jsonl /tmp/s.jsonl`, then count `split`, `language` and the
four money meanings; `grep -c` on the `Trade` and `ShopCountry` enums; `grep -n NEAR_JACCARD scripts/hudhud_sets.py`.

## Decisions taken by Claude under the owner's delegation (30 Nov 2026, 23:19; the owner may reverse any of them)

The plan's six yes/no questions were not put to the owner (he is short of time and told Claude to decide). Taken as follows, each
reversible, none touching the sealed exam:
1. Old bank (rights row RS-02, Claude-written, behind `sense.bin`): kept OUT of the new student's training pool. Reason: brief C10 and
   the Usage Policy sentence verified on 30 Nov 2026 (docs/ai-terms-check-30nov2026.md). The shipped engine is unchanged.
2. Which AIs write training text: Gemini free tier (invented text only, never the app name) and open-weight models run on the owner's PC
   (Qwen3-4B Apache-2.0, Mistral Small 3.1 Apache-2.0). No DeepSeek top-up (paid). The AI that writes exam sentences must differ from
   every AI that writes training text. Claude-written text stays out until written authorization exists.
3. Dakshina (CC BY-SA 4.0): not used for now (ShareAlike); revisit after a licence read.
4. L1 languages: Hudhud only asks back (CLARIFY) on money, never writes (brief label rule L1 "no right to write money").
5. English stays L1 for money unless it has at least 300 exam sentences (it has 100); this rule is an ASSUMPTION of the plan.
6. Leak rule: keep the code's char 3-gram Jaccard 0.80 (measured stricter than 5-gram: 744 pairs against 514, nothing missed). The brief's
   "char 5-gram" wording is to be corrected by a change request; no weaker rule is adopted meanwhile.
Open for the owner (not decided here): whether another model's rewording of Claude-written situation lines counts under C10; Claude-written
situation lines are used as topics only, never copied into training sentences.

## Update after D25 (30 Nov 2026, 23:59): decisions 1 and 2 above are changed
The owner approved CR-B (D25). So: (1) the 13,374-row bank returns to the student's pool as INPUT examples; **its labels were written by Claude** (`scripts/gen_hudhud_bank.py:3-4`: `label<TAB>sentence`, "written by Claude Fable on the owner's yes"), so under D25(a) and brief C item 2 a bank row enters the student's pool only after its label is re-checked by a rule or a human, meaning by meaning (P1 task; Claude's label is a suggestion, not the label), and only 182 rows (ur-Latn 90, en 92) are money-direction, so the pilot's money data still needs K1-K7 and the
owner's own lines. (2) Claude-written new sentences may be added under the same five conditions; the exam-writing AI still differs from all training AIs, and sealed Test A and R stay free of Claude text. **Scope note (Claude's conservative reading, 1 Dec 2026, from the independent review):** Fin was asked about a small money-direction classifier. The bank also holds 61 other meanings
(greetings, praise, who_are_you, app questions and so on) that Fin's reply does not clearly cover. So for the PILOT student only the money-direction meanings (entry_gave, entry_got, to_get, to_give) and the payment-intent meanings (proposed in docs/pilot-payment-intent-scope-01dec2026.md, owner to pick option A or B at G0) of the bank enter the pool; the other meanings stay in C0 only, as shipped, unless the full scope is put to Anthropic on the same ticket. This narrows how D25 is used; it does not change what the owner approved.
Everything else in the plan is unchanged.

## Update after D26-D33 (1 Dec 2026, decisions by Claude under the owner's delegation; docs/decisions-01dec2026.md)

- The plan's "5-gram" remarks (the brief's section 7 wording) are corrected by D26: the leak check is character 3-grams, Jaccard >= 0.80.
- The pilot meaning list is option A (D27): entry_gave, entry_got, to_get, to_give plus transaction_status.
- Bank rows enter the pilot pool only after a rule or a person has re-checked their label (D25 a): the owner reads
  docs/relabel-rule-readout-01dec2026.md first; until then none of them is used.
- Training cards follow D31 (owner and Claude, invented names, `claude-input` tag, situation checked against the sealed 50).
