# Skill map: all 65 meanings, their risk, and a proposed training order (1 Dec 2026)

Status: PROPOSED. Nothing here is decided and nothing trains anything. It answers the owner's ask: train the offline assistant on
every data-related thing the app answers, with Claude proposing the order. Tags: VERIFIED (command or file:line given) or
ASSUMPTION. Paths: `H` = shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/Hudhud.kt, `AB` = .../AnswerBook.kt,
`AF` = .../AnswerFacts.kt, `AG` = .../AnswerGate.kt (same folder). Row counts come from the bank (shared/src/jvmSharedTest/resources/hudhud/bank.tsv).

## Parallel plan (v2), 1 Dec 2026 - read this first

The owner's direction (1 Dec 2026): cover every data-related meaning (these 65 plus `name_story` and `who_owes_least`) as one
complete plan run in PARALLEL workstreams, not one skill at a time. The full plan is
**docs/archive/parallel-plan-all-meanings-01dec2026.md** (PROPOSED). What changes here:

- **SUPERSEDED:** the "wave" column, the "Wave reasoning" list and section 3's wave table (CR-ALL-1) as a WORK ORDER. Work on
  every group starts now, in workstreams with non-overlapping file sets (docs and tooling only until G0 is signed).
- **KEPT:** every table in this file (meanings, risk, entity, gate notes, label basis, the facts of section 1, the limits of
  section 2). The waves are now six meaning GROUPS (M, P, S, K, I, T; parallel plan section 1), and section 3's entry
  conditions survive as each group's SAFETY gates before it may ship (parallel plan section 3), not as a queue.
- **Unchanged constraints:** no training or data generation before G0; D25 (Claude text input only, labels by rule or human,
  an Apache-2.0 open-weight model may only propose with a human check); D40 seven hard zeros; sealed exams by non-Claude
  writers; Anthropic scope covers the money classifier only (section 2 point 1).

## Definitions used in the table

- Area: money entries, party info, sales, stock/goods, cheques, staff, shop/app info, small talk, actions.
- Entity: P = person, G = product (goods), A = amount, D = date/window. "-" = none. Read from what the dispatch passes
  (`named`, `goodsOf`, `window`, `VoiceEntry.parse`) at H:2339-2436. VERIFIED.
- Risk class A: drafts an entry, or states which way money stands between the shop and one party (wrong side/amount/person =
  hard zero). B: a figure the code puts behind a permission gate (`AnswerGate.reports/staff/settings`, AG:24-28), so a slip could
  matter for a cashier. C: harmless info or small talk.
- Pilot = docs/archive/pilot-payment-intent-scope-01dec2026.md option A (D27, docs/decisions-01dec2026.md:14).
- Label basis without Claude as label source: R = rule from the engine (the C0 dispatch at H:2339-2436 and the relabel check
  `scripts/hudhud_bank_relabel_check.py`), Hm = a human (owner, second person, shopkeepers), R+Hm = rule proposes, human confirms.
  e5 gives embeddings only, never labels (D25 condition a, docs/decisions-30nov2026.md:11). VERIFIED for the rule; the per-meaning
  choice of R vs R+Hm is ASSUMPTION.
- Action and screen columns of docs/hudhud-label-map.tsv were joined in (script below); "gate" notes cite the code line.

## The table (65 meanings, order of the label file)

| # | meaning | area | entity | risk | gate / note (VERIFIED file:line unless marked) | pilot | label basis | wave |
|---|---|---|---|---|---|---|---|---|
| 1 | who_are_you | small talk | - | C | reply | no | R | W6 |
| 2 | abilities | small talk | - | C | help; abilities card reads reports at AB:597 | no | R | W6 |
| 3 | how_are_you | small talk | - | C | reply | no | R | W6 |
| 4 | can_talk | small talk | - | C | reply | no | R | W6 |
| 5 | address | small talk | - | C | reply (how to address him) | no | R | W6 |
| 6 | salaam | small talk | - | C | reply | no | R | W6 |
| 7 | hello | small talk | - | C | reply | no | R | W6 |
| 8 | thanks | small talk | - | C | reply | no | R | W6 |
| 9 | bye | small talk | - | C | reply | no | R | W6 |
| 10 | praise | small talk | - | C | reply | no | R | W6 |
| 11 | owner_name | shop/app info | - | C | read, About | no | R | W5 |
| 12 | maker | shop/app info | - | C | read, About | no | R | W5 |
| 13 | app_about | shop/app info | - | C | read, About | no | R | W5 |
| 14 | privacy | shop/app info | - | C | read, About | no | R | W5 |
| 15 | languages | shop/app info | - | C | read, Language | no | R | W5 |
| 16 | date_time | shop/app info | - | C | read, clock | no | R | W5 |
| 17 | today_summary | sales | - | B | money lines behind reports (AB:1075 radar) | no | R+Hm | W3 |
| 18 | sales_today | sales | D | B | figure(): cashier gets own sales only (AB:704-707) | no | R+Hm | W3 |
| 19 | sales_period | sales | D | B | period gate AB:795 / figure gate AB:706 | no | R+Hm | W3 |
| 20 | profit | sales | D | B | figure gate AB:706, F13 | no | R+Hm | W3 |
| 21 | to_get | money entries | - | A | figure gate AB:706, F02; QUESTION status (D36a) | YES | R+Hm | W1 |
| 22 | to_give | money entries | - | A | figure gate AB:706, F03 | YES | R+Hm | W1 |
| 23 | who_owes_most | party info | - | A | figure gate AB:706, F30 | no | R+Hm | W2 |
| 24 | not_paid | party info | - | A | figure gate AB:706 | no (option B) | R+Hm | W2 |
| 25 | likely_payers | party info | - | A | whenPays gate AB:996, F41 | no (option B) | R+Hm | W2 |
| 26 | collected | money entries | D | B | collected gate AF:1223, F18 | no (option B) | R+Hm | W3 |
| 27 | drawer | money entries | - | B | drawer gate AB:1262, F23 | no | R+Hm | W3 |
| 28 | expiring | stock/goods | - | B | is a Figure kind, so AB:706 gates it | no | R | W4 |
| 29 | low_stock | stock/goods | - | C | status; money parts gated in status() (AF:968) ASSUMPTION which part | no | R | W4 |
| 30 | party_balance | party info | P | A | named() AB:1187-1203 has no gate: a cashier hears it | no | R+Hm | W2 |
| 31 | party_phone | party info | P | C | personal data, not money | no | R | W4 |
| 32 | party_last_payment | party info | P | A | person facet (AF:97) | no (option B) | R+Hm | W2 |
| 33 | party_limit | party info | P | A | F04 | no | R+Hm | W2 |
| 34 | party_promise | party info | P | A | promise date and sum (ASSUMPTION on sum) | no | R+Hm | W2 |
| 35 | party_when_pays | party info | P | A | whenPays gate AB:996, F41 | no (option B) | R+Hm | W2 |
| 36 | party_details | party info | P | A | writer and doubt word gated AF:169,180; balance shown ASSUMPTION | no | R+Hm | W2 |
| 37 | entry_gave | money entries | P,A,D | A | draft; guards H:2377-2401; owner presses Save | YES | R+Hm | W1 |
| 38 | entry_got | money entries | P,A,D | A | draft; same guards | YES | R+Hm | W1 |
| 39 | goods_price | stock/goods | G | C | PRICE facet (H:2403); cost is separate and gated AF:374 | no | R | W4 |
| 40 | goods_stock | stock/goods | G | C | F31 | no | R | W4 |
| 41 | goods_suppliers | stock/goods | G | B | gate AF:388; rate hidden AF:410-413 | no | R+Hm | W4 |
| 42 | goods_buyers | stock/goods | G | C | ProductCustomers screen | no | R | W4 |
| 43 | goods_sold | stock/goods | G,D | B | gate AF:442, F50 | no | R+Hm | W4 |
| 44 | shop_info | shop/app info | - | B | private part behind settings AF:604 | no | R | W5 |
| 45 | count_customers | party info | - | C | count | no | R | W5 |
| 46 | count_products | stock/goods | - | C | count | no | R | W5 |
| 47 | bills_today | sales | D | C | count (money in a bill row gated, AF:1155) | no | R | W5 |
| 48 | invoices_today | sales | D | C | count | no | R | W5 |
| 49 | tickets_today | sales | D | C | count | no | R | W5 |
| 50 | entries_today | money entries | D | C | count | no | R | W5 |
| 51 | calculator_uses | shop/app info | D | C | count | no | R | W5 |
| 52 | app_opens | shop/app info | D | C | count | no | R | W5 |
| 53 | cheques_status | cheques | - | B | status(); money lines gated (ASSUMPTION which lines) | no | R+Hm | W4 |
| 54 | plans_status | cheques | - | B | remaining sum gated AF:1049 | no | R+Hm | W4 |
| 55 | staff_salary | staff | - | B | staff gate AF:1121 (owner only); formula GAP | no | R+Hm | W4 |
| 56 | deliveries | sales | D | B | bill sums gated AF:1155 | no | R | W4 |
| 57 | activity | money entries | D | B | activity gate AF:1169 | no | R | W4 |
| 58 | backup_status | shop/app info | - | B | owner-level (settings) per AB:1245-1250 note; ASSUMPTION it is this path | no | R | W5 |
| 59 | book_summary | money entries | - | B | get/give lines gated AF:1109-1110 | no | R+Hm | W3 |
| 60 | cashbook_today | money entries | D | B | cashbook gate AF:1333, F19 | no | R+Hm | W3 |
| 61 | returns_today | sales | D | B | F46; return figures gated in counter facts (AnswerCounterFacts.kt:268-310) ASSUMPTION same path | no | R+Hm | W3 |
| 62 | help_howto | shop/app info | - | C | help topic picked by `helpOf` (H:2433) | no | R | W5 |
| 63 | act_fly | actions | - | C | animation only | no | R | W6 |
| 64 | act_dance | actions | - | C | animation only | no | R | W6 |
| 65 | act_jump | actions | - | C | animation only | no | R | W6 |

Totals: A 13 (4 in pilot), B 19, C 33. Waves: W1 4, W2 9, W3 9, W4 13, W5 17, W6 13 = 65. VERIFIED with the `awk` line in
section 1 (re-run after writing this file).

### Wave reasoning (one line each) - SUPERSEDED as a work order by "Parallel plan (v2)" above; kept as the risk reasoning per group

- W1 (pilot, decided D27): money direction is where a wrong label is a hard zero; tightest fit to the scope asked of Anthropic.
- W2 (class A reads about one party): next highest harm (wrong person or wrong side is said aloud, and `party_balance` has no gate);
  most of it is the already-analysed option B list; needs the person entity, which the Kotlin guards already decide.
- W3 (class B shop money figures): high daily value; leak risk is held by Kotlin gates whatever the label (see section 2, point 6),
  so a wrong label costs a wrong answer, not a leak; needs date windows.
- W4 (goods, stock, cheques, plans, staff, activity): needs the product entity and many facets; mixed B/C; less frequent.
- W5 (counts, shop and app info, help): class C; rules already answer them; low risk, low gain.
- W6 (small talk and animations): class C; no data; trained last or left to rules (no need for a learnt model at all, ASSUMPTION).

## 1. Facts and counts found (each re-run on 1 Dec 2026)

| Fact | Value | Command (run from the repo root; scripts with `python3 -I`) |
|---|---|---|
| Distinct meanings in ur-Latn.tsv | 65, each with exactly 10 rows | `cut -f1 shared/hudhud/ur-Latn.tsv \| sort \| uniq -c \| awk '{print $1}' \| sort \| uniq -c` -> `65 10` |
| Same 65 in all 9 language files | 9 files, identical label set, 650 rows each | `for f in shared/hudhud/*.tsv; do cut -f1 $f \| sort -u \| md5sum; done \| sort \| uniq -c` -> one hash, count 9 |
| Every meaning is dispatched in the engine | 65 of 65 in H; dispatch block H:2339-2436 | `grep -rlw "\"<label>\"" shared/src` per label (all list Hudhud.kt) |
| Engine/label map knows 2 more | `name_story` (H:2354), `who_owes_least` (H:2363); label map has 67 rows | join script below: "in map not tsv" |
| Bank size | 13,374 rows, 65 labels, 198-212 per label; pilot four = 207, 207, 205, 206 | join script below |
| Action mix (label map) | read 47, reply 9, help 4, act 3, draft 2 | join script below |
| Only 2 meanings write (draft) | entry_gave, entry_got (H:2377) | label map `action` column; H:2377 |
| Gate calls | AB 17, AF 6 (+ local `reports()` wrappers), AnswerCounterFacts 1, AnswerRecordFacts 2 | `grep -rn "AnswerGate\.\(reports\|staff\|settings\|ownSalesOnly\|atCounter\)()" shared/src --include=*.kt \| grep -v Test` |
| Every Figure kind passes one gate | AB:704-707 before any kind is answered | `sed -n 698,730p AB` |

Join script (kept outside the repo, at /tmp/skmap/j.py; read-only, no network): reads the label file, the bank's first column and
docs/hudhud-label-map.tsv, and prints per meaning: bank rows, action, figure, screen, formula; then the totals above. Run as
`python3 -I /tmp/skmap/j.py <repo root>`. Re-count of waves/risk: `awk -F'|' '$2~/^ [0-9]+ $/{r[$6]++;w[$10]++} END{for(k in r)print k,r[k];for(k in w)print k,w[k]}' docs/skill-map-all-meanings-01dec2026.md`.

## 2. What limits scaling beyond the pilot (from the repo's own records)

1. Scope asked of Anthropic = a money paid/received classifier only. The Fin chat (AI agent, not a formal authorization)
   covers that; "the bank's other 61 meanings ... stay in C0 unless the full scope is put to Anthropic on this ticket".
   VERIFIED docs/evidence-anthropic-fin-chat-30nov2026.md:28-29. W2-W6 are outside that scope today.
2. Permitted shape: a narrow, non-generative classifier; open-ended generation or a general assistant would be prohibited.
   VERIFIED evidence doc:18-25; docs/ai-terms-check-30nov2026.md:112-118. A 65-way intent classifier is still a classifier
   (ASSUMPTION: Claude's reading, not legal advice), but small talk (W6) and "who are you" make it look more like an assistant,
   which is one more reason to leave W6 to rules.
3. D25: Claude-written sentences are INPUT examples only; labels are never Claude's judgement; labels come from rules or humans;
   the generative reserve C5 is never trained on Claude text; no sealed sentence is written by Claude. VERIFIED
   docs/decisions-30nov2026.md:11; ai-terms-check:117-118. The bank's labels were written by Claude, so each wave's rows need the
   relabel check (rule or human) first. VERIFIED pilot doc section 4.
4. Sealed exam: Test A is 500 sentences, 50 cards x 10, families F01-F10, opened once at G1 (D24, D32, D39). VERIFIED
   docs/test-a-quota-and-evaluator-30nov2026.md:4, 31, 115. Its families are money-direction families, so they cannot measure
   W2-W6. Section E (lines 124-135) gives one sealed exam per LANGUAGE; a sealed exam per SKILL GROUP (one per wave) is this
   document's proposal, not in the repo (ASSUMPTION). Each needs non-Claude writers and a custodian.
5. Seven hard zeros (D40, docs/decisions-01dec2026.md:49): wrong side, wrong amount, wrong person or product, a write without
   Save, owner's figure to a cashier, private note spoken at the counter (D2), network call during a text answer. W2 touches
   person; W4 touches product, which the label schema has no field for (D40 text), so W4 needs a schema change first.
6. The permission gate is in Kotlin, per answer, not in the model (AG:24-28; AB:706). A wrong label sends a question to another
   answer that still asks the gate, so a mislabel alone should not leak (ASSUMPTION: true for every path listed above; not
   proved for `party_balance`, which is ungated by design).

## 3. Proposal: change request wording for the owner (PROPOSED, not decided)

SUPERSEDED (1 Dec 2026) as a sequence by CR-ALL-2 in docs/archive/parallel-plan-all-meanings-01dec2026.md: the "step by step, in
waves" and "Each wave starts only when" wording below no longer orders the work; the table's right column is read as the
safety conditions a group must meet before it SHIPS.

> CR-ALL-1 (PROPOSED). The offline assistant's learnt sense is widened, step by step, from the pilot's 4 money meanings to all
> 65 meanings of the label files, in waves W1-W6 as in this document. Each wave starts only when its entry conditions below are
> met and the owner says yes to that wave. The C0 rules keep answering every meaning not yet passed. The model stays a
> narrow non-generative classifier; the Kotlin guards and gates keep deciding entities, Save and permissions.

| Wave | Meanings | Must be true before it starts |
|---|---|---|
| W1 | 4 + transaction_status | G0 items (relabel check, register), Test A sealed; already the plan (D27) |
| W2 | 9 party/payment reads | W1 passed G1; wider scope put to Anthropic on ticket 215477091632376 (or the owner accepts the risk in writing as in D25 d); relabel check on these rows; a sealed W2 exam by non-Claude writers with wrong-person and wrong-side families |
| W3 | 9 shop money figures | W2 passed; date-window labels decided (window is an entity, not in the label schema; ASSUMPTION it must be added); sealed W3 exam; gate test that a cashier gets "owner only" for each |
| W4 | 13 goods/stock/cheques/staff | product field added to the label schema and evaluator (D40 says this is a code change); sealed W4 exam |
| W5 | 17 counts and info | sealed W5 exam (can be small); proof the learnt sense beats the rules here, else skip |
| W6 | 13 small talk and animations | owner decides whether to train at all; Anthropic scope question as in W2 |

## 4. Open questions for the owner

1. Accept CR-ALL-1 as a direction (yes/no), or keep the learnt sense to money only?
2. Put the full 65-meaning scope to Anthropic on the same ticket before W2, or accept the D25-style risk per wave?
3. One sealed exam per wave (proposal), or one larger mixed exam? Who writes each (owner, second person, shopkeepers)?
4. Should `party_balance` stay ungated for a cashier (it is today, AB:1187-1203)? It is the only class A read with no gate.
5. Should W6 (small talk, animations) ever be learnt, or stay rule-only?
6. Bring `name_story` and `who_owes_least` (engine knows them, label files do not) into the label files, or retire them?
