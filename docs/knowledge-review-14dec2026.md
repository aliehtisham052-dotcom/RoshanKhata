# Knowledge card review (Marhala 5, step 1), 14-15 Dec 2026

Scope: the 30 atoms in `shared/hudhud/knowledge/atoms.tsv` (all still `reviewed_by = pending`), each read against its cited source
on 14-15 Dec 2026. Review only: no card text and no code was changed (engine frozen for the training window). OpenStax is not
proposed anywhere (refused source, owner 26 Nov). Verdicts: CORRECT / FIX / SOURCE-WEAK. Every worked example was recomputed.

## Counts

CORRECT 25, SOURCE-WEAK 5 (K104, K502, K601, K703, K803), FIX 0. Scholar flags 5 (K504, K701, K702, K703, K803).
No arithmetic error was found in any example.

## Table

| Card | Verdict | Source read (14-15 Dec) | Finding | Example check |
|---|---|---|---|---|
| K101 receivable | CORRECT | BDC glossary, accounts receivable | "money a company is owed by customers for products and services provided". Card adds "cash given on credit" (app widening). | n/a |
| K102 payable | CORRECT | BDC glossary, accounts payable | "money a company owes its suppliers for goods and services". | n/a |
| K103 net balance | CORRECT | both BDC pages | net = get - give is the app's own figure (F01); BDC defines only the two parts. | n/a |
| K104 credit concentration | SOURCE-WEAK | OCC handbook v3.0 (Sep 2026) | OCC measures concentration against tier 1 capital + ACL (obligations > 25%), not "largest customer / total receivable". Idea supported, the card's formula (F65) is the app's own. | n/a |
| K201 margin | CORRECT | eCampusOntario 1.3 | ROM_S = M/S x 100 ("list profit margin"). | ok |
| K202 markup | CORRECT | eCampusOntario 1.3 | ROM_C = M/C x 100. | ok |
| K203 margin vs markup | CORRECT | eCampusOntario 1.3 | both formulas as above. | ok |
| K204 contribution per unit | CORRECT | Missouri G648; UMD page | Missouri: break-even units = fixed / (price - variable per unit). UMD page does not define contributive margin nor "fixed costs first": second source weak, first sufficient. | n/a |
| K205 break-even units | CORRECT | Missouri G648 | formula matches. | 18000/80 = 225 ok |
| K206 discount and markup | CORRECT | eCampusOntario 1.5, 1.3 | markdown d = D/S on the selling price. Page does not state the general rule "markup on cost, discount on price"; source supports the markdown base only. | 800x1.25=1000; 1000x0.75=750; 200/1000=20% ok |
| K301 cash and profit | CORRECT | Nebraska SBDC; SBA manage-your-finances | Nebraska: a profitable firm can run out of cash. SBA supports only accrual (sale recorded when complete) vs cash (recorded when paid), not the cash-vs-profit point. | 1000-800=200 ok |
| K302 cash cycle | CORRECT | Touro, Corporate Finance, cash conversion cycle | CCC = ICP + ACP - PPP; the page's example is exactly 40 + 36 - 32 = 44. Page uses a 360-day year and value-based days. | 44 ok |
| K303 credit sales and cash | CORRECT | Nebraska SBDC; WA SBDC | WA: "offering credit increases your risk of being paid late, or not at all"; invoice regularly for cash flow; keep customer terms shorter than supplier terms. | 50,000-30,000=20,000 ok (assumes no earlier dues collected that month) |
| K401 stock cover | CORRECT | Touro (ICP); NCSU safety stock | Touro: days of inventory = inventory/COGS x 360; card's units / units-per-day is the same idea in units. NCSU does not discuss stock cover (second source weak for this card). | 120/4=30 ok |
| K402 reorder point | CORRECT | NCSU safety stock | text: ROP = demand during lead time (constant case); safety stock = extra against uncertainty in demand or lead time. | 10x5=50 ok |
| K403 dead stock | CORRECT | BDC inventory page | supports marking down and asking the supplier to take stock back. "Buy no more" is only implied; 90-day report is the app's own rule. | n/a |
| K404 FIFO and FEFO | CORRECT | WHO e-Manual | "FEFO/FIFO: First-Expiry-First-Out for dated items; First-In-First-Out for non-dated items." | n/a |
| K501 credit limit | CORRECT | WA SBDC | "tell the customer the credit limit" and "do not allow customers to exceed their credit limit". | 18,000+5,000=23,000 > 20,000 ok |
| K502 ageing of dues | SOURCE-WEAK | WA State Auditor sao.wa.gov/node/2332 | Supports only 30-day buckets (Current 1-30, 31-60, 61-90, Over 90; the page has no "0 to 30" label). Does NOT say older debt is harder to collect, nor that payments apply to the oldest debt first. | 6,000+4,000=10,000 ok |
| K503 tone of reminder | CORRECT | Business Victoria | friendly first reminder, escalating, final notice, include payment options, "preserve your business relationship". "Gentle to plain to serious" is the app's own. | n/a |
| K504 Qarz-e-Hasna | CORRECT, SCHOLAR | SBP Islamic banking glossary | Entry is "Qard (loan of fungible objects)"; term Qard-e-Hasan not used. "A loan given as a help, charity or advance"; the same or similar amount is paid back; repayment obligatory; contrasted with riba. "Nothing added" is implied, not stated. | 5,000 owed, sales unchanged ok |
| K601 sales tax | SOURCE-WEAK | FBR Sales Tax Basics | page defines sales tax, input tax, output tax only; the set-off and "pay the difference" sentence is not on it. | n/a |
| K602 withholding tax | CORRECT | FBR withholding page | "advance payment of tax deducted at the time of economic activities", withholding agents, final discharge for some sections and adjustable for others. | n/a |
| K603 tax inside/on top | CORRECT | GOV.UK VAT prices; FBR | GOV.UK: invoice shows VAT separately; inclusive/exclusive method (UK, so a foreign jurisdiction; no rate in the card). FBR page does not cover inclusive/exclusive. | n/a |
| K701 nisab | CORRECT, SCHOLAR | Darul Ifta Deoband 78605 | gold 87.48 g (87 g 480 mg), silver 612.36 g, 2.5%: exact match. Tier 4 source (fatwa site). | n/a |
| K702 Qarz-e-Hasna on Zakat page | CORRECT, SCHOLAR | Darul Iftaa Zambia 134651; SBP | "In principle, Zakaat is payable on debts receivable"; a loan is a strong debt; the creditor owns it. Term Qard-e-Hasan not used. | 10,000 ok |
| K703 doubtful debts on Zakat page | SOURCE-WEAK, SCHOLAR | Darul Iftaa Zambia 134651 | page does not discuss leaving out "doubtful" debts as a default; it only says that for a debt without evidence, past-year Zakat is not due once collected. The default is the app's design. | 8,000-2,000=6,000 ok |
| K801 packs and units | CORRECT | GOV.UK unit pricing | unit price per kg/litre/item; bigger packs are not always cheaper (600 ml 95p = 15.8p/100 ml < 1 L at 20p < 1.5 L at 23.3p). "One unit per product, say how many per pack" is the app's practice. | 1200/12=100; 2280/24=95 ok |
| K802 batch and expiry | CORRECT | WHO e-Manual | stock recorded "by PO, item code, batch and expiry"; batches and expiry tracked; FEFO. Page does not define batch/lot. | n/a |
| K803 price list, cash and credit price | SOURCE-WEAK, SCHOLAR | GOV.UK unit pricing | page says nothing about price lists or cash vs credit prices. | n/a |

## Notes

1. Licence: eCampusOntario (K201-K203, K206) is CC BY-NC-SA 4.0. The wording is the app's own and the page is only cited, so this is a note for the owner, not a blocker.
2. Tier labels in atoms.tsv: K701 and K702/K703 second source are tier 4 (fatwa site); acceptable only with the scholar line, which they have.
3. K103, K204, K206, K401, K802: the source supports the parts or the idea; the formula or app rule is the app's own. Fine as written, because cards say "general guidance" until reviewed.
4. K303 example assumes nothing earlier was collected in that month; a clearer line could say "from this month's sales".
5. Recommendation (not done): `reviewed_by` could be set only for the CORRECT cards by the owner; the 5 SOURCE-WEAK cards stay "general guidance" until decided below.

## Cards needing the owner's decision (proposed wording, nothing applied)

- K104 (credit concentration). Keep the app's formula, but say it is the app's own and drop the claim that a regulator defines it that way. Proposed: "A big share of what customers owe may sit with one or two customers. This app shows the biggest customer's share of all dues, so you see how much depends on him." Source stays OCC for the idea only (risk grows when obligations concentrate), or move to the app's own note.
- K502 (ageing). Keep buckets (WA Auditor). Proposed: remove "The older a debt, the harder it usually is to collect" or support it with a tier 4 source: Stripe's ageing article (a 2022 analysis of 250,000 invoices found an invoice unpaid after 90 days had an 18% chance of being paid; commercial, no open licence, so use only as supplement). I found no open-licence source that states it. Mark "payments count against the oldest debt first" as this app's own rule, not the source's.
- K601 (sales tax). Add the Sales Tax Act 1990 on fbr.gov.pk (https://download1.fbr.gov.pk/Docs/20267171373418951SalesTaxAct1990updatedupto30.06.2026.pdf), section 7(1): a registered person is entitled to deduct input tax from output tax for the period. Tier 1 law. Card text can stay as is.
- K703 (doubtful debts). Proposed: "The app's Zakat page counts the money you are sure to get. By default it leaves out money you have marked doubtful, as a design choice of the app; you may switch it in. Whether doubtful money counts is for a qualified Hanafi scholar." Example unchanged.
- K803 (cash and credit price). Proposed: "A price list names each item with its unit and price. Some shops keep a cash price and a credit (udhaar) price; whether the two may differ is a question for a qualified Hanafi scholar. Keep the list dated and up to date, and give the unit with every price." This removes the unsupported "higher because the money comes later" and the source gap for it. Example "Per bag: cash 3,000, credit 3,200" should go to the scholar too (or use one price).

## Scholar flags (Shariah, no ruling given here; to a qualified Hanafi scholar)

- K504 Qarz-e-Hasna as a loan, not a sale (riba-adjacent: "nothing added").
- K701 nisab and rate on the Zakat page (which metal, what Zakat falls on).
- K702 Qarz-e-Hasna counted on the Zakat page.
- K703 doubtful debts counted or left out on the Zakat page.
- K803 a higher credit price than the cash price (price differing by payment time).

No other card touches interest, riba or Zakat. K501/K503 mention no late fee or interest.
