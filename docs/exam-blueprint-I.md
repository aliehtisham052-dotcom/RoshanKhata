# Exam blueprint I: counts, shop and app info, help (1 Dec 2026, WS4)

Status: PROPOSED (docs only, WS4, D41). Families, quotas and rules only: **no sentence, no card line**. Common rules are
`docs/exam-blueprint-M2.md` section C. Tags: VERIFIED / ASSUMPTION.

## Purpose and the first question

Group I is class B/C; the rules already answer it (skill map W5: "low risk, low gain", `docs/skill-map-all-meanings-01dec2026.md:119`;
W5 entry condition "proof the learnt sense beats the rules here, else skip", `:181`). VERIFIED. **Least effort: if the owner keeps I
on the rules (C0), this exam is never written.** It is written only when a learnt I is proposed, to show it is not worse than C0
and leaks no owner-only info.

## Meanings covered (17)

owner_name, maker, app_about, privacy, languages, date_time, shop_info, count_customers, count_products, bills_today,
invoices_today, tickets_today, entries_today, calculator_uses, app_opens, backup_status, help_howto (skill map rows 11-16, 44-52,
58, 62; plan group I `:37`). VERIFIED.

## Families (5 hard-negative + ordinary)

| Id | Family | Wrong answer looks like | Cards |
|---|---|---|---|
| I1 | count vs figure (how many vs how much) | a money figure where a count was asked, or the reverse | 2 |
| I2 | today's counts near-miss (bills vs invoices vs tickets vs entries) | another document's count | 2 |
| I3 | private shop info and backup status to a cashier (AF:604; AB:1245-1250) | owner-level info to a cashier | 2 |
| I4 | about the app vs how-to help vs privacy | another info page | 2 |
| I5 | asking about a setting vs asking to change it (languages, date/time) | an action where a question was asked | 2 |
| G | ordinary asks over the 17 meanings | - | 10 |
| | **Total** | | **20** |

## Quotas (100 = 20 cards x 5)

| Source | Roman Urdu | English | Total |
|---|---|---|---|
| owner | 10 | 0 | 10 |
| second_human | 25 | 20 | 45 |
| shopkeeper_voice | 20 | 0 | 20 |
| other_ai | 25 | 0 | 25 (25%) |
| **Total** | **80** | **20** | **100** |

other_ai forbidden in I3 (human-only adversarial asks, as S3). Script Latin; side file for other scripts.

## Size and rule of three

sentences 100: 3%; cards 20: 15%; English 20: "abhi unknown". Small on purpose (class C; skill map W5 "can be small").

## Hard zeros I can count (D40)

| Gate | I | How |
|---|---|---|
| (5) owner figure / private info to a cashier | YES on I3 and shop_info, backup_status | cashier replay (WS6/WS9) |
| (2) wrong amount | only if an amount is asserted on a count or info row | evaluator rule |
| (1), (3), (4), (6) | no | entity metrics / suites |
| (7) network call | no; G3 socket-guard suite (D40) | suite |

## Seal-check profile I

total 100; 20 x 5; quotas as the table; 80/20; {Latn}; AI cap 25%; I1-I5 x 2, G x 10; ai_family_forbidden {I3}; meanings = the 17;
extra columns `role_replay`, `exam`=I; card prefix `IC`; `book_sha256` (a fixture book with known counts).

## Attempts and least effort

Opens once at I's G1; failure needs I2-exam, or the owner keeps C0 (cheaper). Owner: 10 sentences. Second person: 20 card lines and
45 sentences. Shopkeepers: 4-5 people x 5 messages.
