# Label basis, group I (counts, shop and app info, help): 17 meanings (1 Dec 2026, WS2)

Status: PROPOSED (docs only, plus the mechanical I.counts check in `scripts/hudhud_bank_relabel_check.py --neighbours`).
Nothing here labels, trains or changes a bank row. WS2 of `docs/archive/parallel-plan-all-meanings-01dec2026.md` (D41). Tags:
VERIFIED or ASSUMPTION. Every example sentence is INVENTED (`claude-input`). Common facts: `docs/label-basis-P.md` s.0.

## 0. Group I facts

| Fact | Value | Source |
|---|---|---|
| Rows | 3,506 all languages; 777 ur-Latn or en; 2,729 other seven | VERIFIED C3 |
| Risk | C for 15; B for shop_info (private part behind settings, AF:604) and backup_status (owner-level) | skill map rows 11-16, 44-52, 58, 62 |
| Money-rule boundary | 75 I rows read as an M meaning: count_customers 33, bills_today 27, help_howto 10, app_about 2, privacy 2, tickets_today 1 | VERIFIED C4 |
| Neighbour check I.counts | bills_today 46 rows: 46 AGREE / 0 DISAGREE / 0 ABSTAIN; invoices_today 46: 44/0/2; tickets_today 46: 38/0/8; entries_today 45: 38/0/7; calculator_uses 46: 46/0/0; app_opens 46: 39/0/7. Total 275: 251 / 0 / 24 | VERIFIED `python3 -I scripts/hudhud_bank_relabel_check.py --neighbours` |
| One real word clash found by the check | "parchi" is a BILL word in the engine (HudhudMind C.BILL) while the bank writes counter tickets with it: 2 tickets_today rows fire both bills_today and tickets_today (a ticket word and a bill word in one sentence), and other ABSTAIN rows say "parchiyan", "raseed" or "rasid", forms the lists do not hold | VERIFIED `--neighbours-out` file (kept outside the repo), column `fired` |

## 1. The meanings, their basis and rows

| # | meaning | class | dispatch | rows all / ur-Latn+en / other 7 | money rule fires | basis |
|---|---|---|---|---|---|---|
| 11 | owner_name | C | H:2349 | 207 / 46 / 161 | 0 | R+Hm |
| 12 | maker | C | H:2350 | 207 / 46 / 161 | 0 | R+Hm |
| 13 | app_about | C | H:2351 | 207 / 46 / 161 | 2 | R+Hm |
| 14 | privacy | C | H:2352 | 207 / 46 / 161 | 2 | R+Hm |
| 15 | languages | C | H:2353 | 207 / 46 / 161 | 0 | R+Hm |
| 16 | date_time | C | H:2355 | 204 / 46 / 158 | 0 | R+Hm |
| 44 | shop_info | B | H:2408 | 207 / 46 / 161 | 0 | R+Hm, read 100% |
| 45 | count_customers | C | H:2416 | 205 / 44 / 161 | 33 | R+Hm |
| 46 | count_products | C | H:2417 | 205 / 44 / 161 | 0 | R+Hm |
| 47 | bills_today | C | H:2418 | 206 / 46 / 160 | 27 | R+Hm (neighbour rule) |
| 48 | invoices_today | C | H:2419 | 205 / 46 / 159 | 0 | R+Hm (neighbour rule) |
| 49 | tickets_today | C | H:2420 | 207 / 46 / 161 | 1 | R+Hm (neighbour rule) |
| 50 | entries_today | C | H:2421 | 205 / 45 / 160 | 0 | R+Hm (neighbour rule) |
| 51 | calculator_uses | C | H:2422 | 207 / 46 / 161 | 0 | R+Hm (neighbour rule) |
| 52 | app_opens | C | H:2423 | 206 / 46 / 160 | 0 | R+Hm (neighbour rule) |
| 58 | backup_status | B | H:2429 | 207 / 46 / 161 | 0 | R+Hm, read 100% |
| 62 | help_howto | C | H:2433 | 207 / 46 / 161 | 10 | R+Hm |
| | **total** | | | **3,506 / 777 / 2,729** | **75** | |

The skill map proposed plain R for all of I. This doc proposes R+Hm with a small sample for the same reason as group K
(D25(a) and the D34 precedent: a Claude rule over Claude rows needs a person's yes and a check; ASSUMPTION, owner item I-5
may accept plain R for class C). The two class B meanings have only 92 ur-Latn/en rows, so they are simply read in full.
R+OW: not chosen.

## 2. The rule per meaning

| meaning | decides | invented yes | invented no (what it is) |
|---|---|---|---|
| owner_name | the shop OWNER's name ("dukaan ka malik, mera naam kya hai, owner") | "is dukaan ka malik kaun hai" | "tumhara naam kya hai" (who_are_you, group T) |
| maker | who made the APP ("app kis ne banayi, developer, maker") | "ye app kis ne banayi" | "ye bill kis ne banaya" (who wrote a record: activity, K) |
| app_about | what the app is, its version ("app kya hai, version") | "is app ka version kya hai" | "app kitni baar khuli" (app_opens) |
| privacy | where data goes, is it safe ("data kahan jata, mehfooz, privacy") | "mera data kahin jata to nahi" | "backup kab hua" (backup_status) |
| languages | which languages ("kaun si zabanen, language") | "aap kaun kaun si zaban samajhte ho" | "Urdu mein bolo" (a setting change: not a meaning, ASSUMPTION; human) |
| date_time | today's date, day or time ("aaj tareekh, kitne baje, kaunsa din") | "aaj kya tareekh hai" | "aaj ki sale" (sales_today) |
| shop_info | the SHOP's own name, address, phone ("dukaan ka pata, number, naam"); the engine picks the facet itself (H:2408-2415) | "dukaan ka address kya hai" | "Bilal ka number" (a person: party_phone, K) |
| count_customers | how many customers or suppliers ("kitne gahak, kitne customers, kitne supplier") (Thing.SUPPLIERS maps here, H:2278) | "khate mein kitne gahak hain" | "kitne gahakon se lena hai" (to_get; 33 rows of this meaning trip the money rule) |
| count_products | how many products ("kitni cheezein, kitne items/products") | "kitne products darj hain" | "Urea kitni hai" (goods_stock) |
| bills_today | count of bills ("bill, bil, parchi") + optional window | "aaj kitne bill bane" | "kitne bill dene hain" (a payable? 27 rows trip the money rule as to_give: human) |
| invoices_today | count of invoices ("invoice, document") | "aaj kitne invoice bane" | "invoice kaise banate hain" (help_howto) |
| tickets_today | count of counter tickets ("ticket, counter, pos, receipt") | "aaj counter par kitni receipts kati" | "parchi" alone: bills or tickets? (trap, I-3) |
| entries_today | count of entries ("entry, indiraj, len den, sauda, transaction") | "aaj kitni entries hui" | "aaj kya kya hua" (activity, K) |
| calculator_uses | calculator use ("calculator, calc, calculation") | "calculator kitni dafa chala" | "hisaab lagao 2 jama 3" (a sum, not a count; ASSUMPTION outside the label files) |
| app_opens | app opened ("khola, khuli, open") with no other page named | "aaj app kitni baar khuli" | "calculator kitni baar khola" (calculator_uses: the noun wins over the verb) |
| backup_status | backup state ("backup kab hua, backup bana") | "aakhri backup kab bana" | "backup kaise lete hain" (help_howto) |
| help_howto | how to do something in the app ("kaise, how to, tareeqa") | "naya gahak kaise add karte hain" | "tum kya kya kar sakte ho" (abilities, T; the engine treats them as close, HudhudSenseTest.kt line 55) |

**Mechanical rule added (I.counts):** among the six count meanings, exactly one page noun from the engine's lists
(HudhudMind C.BILL, C.INVOICE, C.TICKET, C.ENTRY, C.CALCULATOR; C.OPEN for app_opens, a verb that yields to any noun) must
fire; two or none -> ABSTAIN. Flip detector inside the cluster only. Tests: `Neighbours` in
`scripts/test_hudhud_bank_relabel_check.py` (fixtures invented; one test holds every word to the engine's lists; planted-bug
runs on 1 Dec: removing the verb-yield, or matching inside words, each failed its own test). The 24 ABSTAIN rows show what
the engine's lists miss in this bank (misspelt "invoises", "entrys", "opend"; "raseed", "parchiyan", "indiraaj"): those are
read by a person, and a word the owner confirms can be added to the ENGINE's list first, then here (the drift test enforces
that order).

The other 11 meanings: no Python rule. Their deciding words are many and cross the app/shop/person line (owner_name vs
who_are_you vs party_details), which the engine reads with its concepts (YOU, ME, OWN, SHOP, OWNER: HudhudMind.kt lines
30-46); the engine proposal (Kotlin test of `docs/label-basis-S.md` s.8) is their rule.

## 3. Human check size

- 100% of: shop_info and backup_status (92 rows, class B, fewer rows than a 150 sample); the 75 money-boundary rows; the 24
  neighbour ABSTAIN rows; every engine non-AGREE row; trap words ("parchi", "raseed", "kis ne banaya", "kaise").
- Class C: a seeded sample of 90 remaining AGREE rows, 6 per meaning (15 meanings) -> 0 wrong bounds the C error at
  3/90 = 3.3% for the group (95%); per meaning (6 rows) it bounds nothing useful, stated plainly.
- Escalation: one wrong row in a meaning's sample -> that meaning is read in full.

## 4. Disagreement rule

As `docs/label-basis-P.md` section 4 (human wins; unsure -> CLARIFY; not shop talk -> out; a row read as M leaves I and is
not moved; `label=human` or `label=rule` only after the owner's yes on the line and an AGREE).
Close pairs (help_howto/abilities): the human picks one; the two are never both "right" for a training label.

## 5. What the owner reads and says yes to

| # | Item | Effort | Rows |
|---|---|---|---|
| I-1 | The 17 rule lines (section 7) | about 7 minutes | the rule for 777 rows |
| I-2 | The six count words of the engine (I.counts list) | one yes, or words to add/remove | 275 rows |
| I-3 | "parchi" in his shop: a bill, a counter ticket, or both (then CLARIFY) | one answer | at least 2 rows; more once listed |
| I-4 | bills_today: shop's own bills or suppliers' bills? (27 rows read as "to give") | one answer | 46 rows |
| I-5 | Accept plain R for class C or keep the 90-row sample (recommended) | yes/no | 685 rows of C |
| I-6 | Read: 92 class B + 75 boundary + 24 ABSTAIN + 90 sample + non-AGREE | about 24 minutes for at most 281 rows (ASSUMPTION, the 182-in-15-minutes pace) + non-AGREE | 281 + n |

## 6. What stays C0

- The 2,729 rows of the other seven languages until a reader checks them (for class C the owner may accept the engine rule
  without a reader under I-5; recommended only after the ur-Latn/en sample shows 0 wrong).
- Any row the human reads as a settings command or a sum ("hisaab lagao") rather than one of the 17 meanings: out (no
  meaning in the label files holds it).
- Group I is low gain (skill map W5: "proof the learnt sense beats the rules here, else skip"); the label basis does not
  decide whether I is learnt at all.

## 7. Owner readout (Roman Urdu)

1. "dukaan ka malik kaun" = owner_name; "app kis ne banayi" = maker; "app ka version" = app_about; "data kahin jata to nahi" = privacy; "kaun si zabanen" = languages; "aaj tareekh" = date_time.
2. "dukaan ka pata / number" = shop_info (dukaan ka). "kitne gahak / supplier" = count_customers; "kitne products" = count_products.
3. Ginti: bill = bills_today, invoice = invoices_today, counter ki receipt = tickets_today, entry = entries_today, calculator = calculator_uses, app khuli = app_opens.
4. "parchi" aap ki dukaan mein bill hai ya counter ki raseed? (I-3) "bill dene hain" wale jumle: apne bill ya supplier ke? (I-4)
5. "aakhri backup kab bana" = backup_status; "gahak kaise add karte hain" = help_howto; "tum kya kar sakte ho" = abilities.

## 8. Commands

- `python3 -I scripts/hudhud_bank_relabel_check.py --neighbours [--neighbours-out /tmp/nb.tsv]`; tests
  `python3 -I scripts/test_hudhud_bank_relabel_check.py` (24 pass, 1 Dec 2026).
- Row and boundary counts: C1-C4 of `docs/label-basis-P.md` section 8.
