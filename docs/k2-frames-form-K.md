# K2 frames form, group K (goods, stock, cheques, staff, activity), 1 Dec 2026

Status: FORM, ready to fill AFTER G0 (WS3, parallel plan v2, D41). Nothing trains and nothing is generated before G0. Every
skeleton here is an INVENTED pattern written by Claude (tag `C`, claude-input, D25); labels are the owner's only. Sections 1-5 are
for the owner (no paths, no internal names); the Appendix is technical and NOT for any outside AI tool. Caps, who fills what, and
the script rules are those of docs/k2-frames-form-P.md sections 6, 7 and 8. Tags: VERIFIED / ASSUMPTION.

## 1. Hidayat (simple Roman Urdu)

Is form mein maal (cheez), stock, expiry, cheque, qist, staff ki tankhwah aur "kis ne kya likha" ke sawal hain. {GOODS} ki jagah
Claude aap ki dukaan ki qism ki cheezein bharega (khaad, beej, dawa, kapra...), {UNIT} ki jagah unit (bori, kg, botal, dabba...),
{WINDOW} ki jagah waqt (aaj, is mahine...), {N} ki jagah naam. Har row ke "Matlab" mein section 2 ka EK code likhein, ya `X`.
Agar jumla do cheezon ka ho ya saaf na ho ke kaunsi cheez, Ibham mein GOODS likhein. Aakhir mein O1-O6 apne jumle.

## 2. Codes

| Matlab code | Matlab |
|---|---|
| EXPIRY | kaunsa maal expire hone wala hai |
| KAM STOCK | kaunsi cheezein kam reh gayi hain |
| NUMBER | EK naam ka phone number |
| QEEMAT | EK cheez ki bechne ki qeemat |
| STOCK | EK cheez kitni padi hai |
| SUPPLIER | EK cheez kis se aur kis rate par aayi |
| KHARIDAR | EK cheez kis kis ne kharidi |
| BIKA | EK cheez kitni biki (kisi muddat mein) |
| CHEQUE | kitne cheque baqi hain |
| QIST | qiston wale plan kitne khule hain |
| TANKHWAH | staff ki kitni tankhwah baqi hai |
| MAAL AAYA | supplier ke bill par kya maal aaya (kisi muddat mein) |
| KIS NE LIKHA | kitab mein kis ne kya likha (kisi muddat mein) |
| KOI NAHI | in mein se koi nahi |
| PATA NAHI | khud pata nahi: Ibham OTHER (CLARIFY) |
| X | koi nahi bolta: row hata dein |

Ibham: khali, PERSON (do naam), GOODS (do cheezein, ya cheez saaf nahi), OTHER (do matlab). GOODS naya code hai (Appendix B).

## 3. Form rows (Likha: C = Claude, claude-input; O = aap)

| No | Bhasha | Likha | Frame | Jori | Matlab | Ibham |
|---|---|---|---|---|---|---|
| K1 | UR | C | kaunsa maal expire hone wala hai? | | | |
| K2 | UR | C | kaunsa maal khatam hone wala hai? | K1 | | |
| K3 | EN | C | which batches expire soon? | | | |
| K4 | UR | C | kaunsi cheezein kam reh gayi hain? | | | |
| K5 | EN | C | which items are running low? | | | |
| K6 | UR | C | {N} ka number kya hai? | | | |
| K7 | UR | C | {N} ka hisaab kya hai? | K6 | | |
| K8 | EN | C | what is the phone number of {N}? | | | |
| K9 | UR | C | {GOODS} ka rate kya hai? | | | |
| K10 | UR | C | {GOODS} ka khareed rate kya hai? | K9 | | |
| K11 | EN | C | what is the price of {GOODS}? | | | |
| K12 | UR | C | {GOODS} kitni bachi hai? | | | |
| K13 | UR | C | {GOODS} kitni biki hai? | K12 | | |
| K14 | UR | C | {GOODS} ki kitni {UNIT} padi hain? | | | |
| K15 | EN | C | how many {UNIT} of {GOODS} are left? | | | |
| K16 | UR | C | {GOODS} kis se kharidi thi? | | | |
| K17 | UR | C | {GOODS} kis ne kharidi thi? | K16 | | |
| K18 | EN | C | who supplies {GOODS} and at what rate? | | | |
| K19 | EN | C | which customers bought {GOODS}? | | | |
| K20 | UR | C | {WINDOW} {GOODS} kitni biki? | | | |
| K21 | UR | C | {WINDOW} {GOODS} ki kitni {UNIT} biki? | | | |
| K22 | EN | C | how much {GOODS} did we sell {WINDOW}? | | | |
| K23 | UR | C | kitne cheque abhi baqi hain? | | | |
| K24 | UR | C | kitne qiston wale plan abhi baqi hain? | K23 | | |
| K25 | EN | C | which cheques are still pending? | | | |
| K26 | UR | C | staff ko kitna dena hai? | | | |
| K27 | UR | C | kul kitna dena hai? | K26 | | |
| K28 | EN | C | how much salary do i still owe the staff? | | | |
| K29 | UR | C | {WINDOW} kitna maal aaya? | | | |
| K30 | UR | C | {WINDOW} kitna maal bika? | K29 | | |
| K31 | EN | C | what stock came in on bills {WINDOW}? | | | |
| K32 | UR | C | {WINDOW} kitab mein kis ne kya likha? | | | |
| K33 | EN | C | who wrote what in the book {WINDOW}? | | | |
| K34 | UR | C | {GOODS} aur {GOODS} mein se kaunsi zyada biki? | | | |
| K35 | UR | C | {GOODS} ka stock kitna hai? | | | |
| K36 | UR | C | {GOODS} ki last purchase rate kya thi? | | | |
| O1-O6 | UR/EN | O | (aap ke apne jumle: maal aur stock ke wo sawal jo aap poochte hain) | | | |

## 4. Near-miss jori (hard negatives)

| Jori | Farq | Kyun |
|---|---|---|
| K16 / K17 | se / ne | kis SE kharidi (supplier) aur kis NE kharidi (kharidar): ek lafz, ulat jawab |
| K12 / K13 | bachi / biki | jo pada hai aur jo bik gaya |
| K9 / K10 | (khareed jora) | bechne ki qeemat aur khareed rate |
| K29 / K30 | aaya / bika | maal aaya (bill) aur maal bika (sale) |
| K1 / K2 | expire / khatam | "khatam" ka matlab stock khatam bhi ho sakta hai: ye row aap ke code par chhodi hai (OTHER bhi ho sakta hai) |
| K23 / K24 | cheque / qist | do alag cheezein |
| K26 / K27 | staff / kul | staff ki tankhwah aur group M ka "kul kitna dena hai" |
| K6 / K7 | number / hisaab | number (is group) aur hisaab (group P) |
| K14 ke andar | {UNIT} | bori aur kg alag jawab: Claude unit badal kar bharta hai, aur sirf wo unit jo us cheez ki dukaan bechti hai |

## 5. Aap ka waqt (andaza)

36 rows: 8-9 minute; O1-O6: 5-10 minute. Kul 15-20 minute (ASSUMPTION).

## Appendix (technical notes; NOT for pasting into any outside AI tool)

### A. Intended family per C row (never a label)

Meaning ids from docs/hudhud-label-map.tsv (VERIFIED). Risk mix B/C (VERIFIED skill map). D40: "wrong person or product" is a
hard zero; the label schema has no product field yet (VERIFIED D40 text) - WS6 owns that field. The {GOODS} slot value is written
to the sidecar column `goods` (VERIFIED render), the mechanical value the generator put in, never a judgement.

| Family | Intended meaning | Rows | Slots | Situation tag | Hard negative of |
|---|---|---|---|---|---|
| K-F01 | expiring | K1, K3 | - | k-expiring | K-F02 (K2 is the owner's call) |
| K-F02 | low_stock | K4, K5 | - | k-low | K-F01, K-F05 |
| K-F03 | party_phone | K6, K8 | {N} | k-phone | P party_balance (K7) |
| K-F04 | goods_price | K9, K11 | {GOODS} | k-price | K-F06 |
| K-F05 | goods_stock | K12, K14, K15, K35 | {GOODS} {UNIT} | k-stock | K-F08, K-F02 |
| K-F06 | goods_suppliers | K10, K16, K18, K36 | {GOODS} | k-suppliers | K-F07 (ne/se), K-F04 |
| K-F07 | goods_buyers | K17, K19 | {GOODS} | k-buyers | K-F06 |
| K-F08 | goods_sold | K13, K20, K21, K22 | {GOODS} {WINDOW} {UNIT} | k-sold | K-F05, K-F12 |
| K-F09 | cheques_status | K23, K25 | - | k-cheques | K-F10 |
| K-F10 | plans_status | K24 | - | k-plans | K-F09 |
| K-F11 | staff_salary | K26, K28 | - | k-salary | M to_give (K27) |
| K-F12 | deliveries | K29, K31 | {WINDOW} | k-deliveries | K-F08 |
| K-F13 | activity | K32, K33 | {WINDOW} | k-activity | I entries_today |
| K-F14 | GOODS ambiguity (two goods): CLARIFY | K34 | {GOODS} {GOODS} | k-two-goods | K-F08 |
| K-CM | code-mixed Latin | K35, K36 | {GOODS} | (own family's tag) | their families |

### B. Generator facts and gaps for K

- {GOODS} draws lower-cased TradeVocab words with their trade (VERIFIED `load_goods`; 250 en / 249 ur-Latn after the test-book
  words are dropped, T16 output 1 Dec 2026). A frame samples at most 10 goods words (VERIFIED `GOODS_PER_FRAME`). A row's cell is
  its goods word's trade, so the per-trade caps of docs/k2-frames-form-P.md section 6 bind here (7 per frame in a big-trade cell,
  3 in another trade's cell, ASSUMPTION targets).
- {UNIT} (built, T35): beside {GOODS} only a unit of that goods word's trade; in the fixture run 249 candidates were refused for a
  unit outside the trade (VERIFIED self-test output 1 Dec 2026).
- Two {GOODS} in one frame (K34) fill BOTH with the SAME value today (VERIFIED `_fill`: one combo value per slot name). A two-goods
  frame therefore needs {GOODS1}/{GOODS2} slots (like {AMT1}/{AMT2}) with a "different values" rule and a test; NOT built. Fixed
  as found (1 Dec 2026, WS3): the loader now REFUSES any slot but {N} written twice (it accepted K34 and would have written "x aur
  x"); T34 holds it (three cases: goods, span, amount) and failed with the refusal planted out. K34 stays a form row only until
  {GOODS1}/{GOODS2} exist. Proposed register row BC-WS3-4.
- The ambiguity code GOODS is a proposal to WS6; until it lands, an unclear item is written OTHER.
- `staff_salary` has a formula GAP (VERIFIED label map: "GAP:Payroll salary due has no Formula Book id"); the frame only teaches
  the meaning, not the figure.
