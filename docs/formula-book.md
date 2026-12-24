# Formula book

One row per figure the app shows or Hudhud tells: the ONE function that computes it, what it reads, its window, what it leaves out, its rounding, its gate and where it is shown. Built 24 Nov 2026 by reading the code (no run). `docs/formula-book.tsv` holds the same rows; `scripts/check_formula_book.py` checks every `path::Symbol` still exists (drift protection, not proof: lesson 125). Run in CI by `.github/workflows/strings.yml` and by `scripts/merge_gate.sh` (wired 24 Nov 2026).

Labels: VERIFIED = read in the code; INFERRED = not read directly. Gates marked 'none found' were not seen in the code read, which is not the same as none.

Conventions: isGiven=1 is +amount, isGiven=0 is -amount. Windows: [from,to) for most sums; the six cash sums are (from,to] with `DaySpans` wrappers; `entriesInRange` is inclusive BETWEEN. Working day runs 04:00 to 04:00. Paths below are under `shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/` (shortened to `data/`).

## Figures

### F01 Net balance (Home hero)
- Function: `data/PartyTotals.kt::PartyTotals.of; data/KhataDao.kt::observePartiesWithBalance`
- Reads: transactions(partyId,isGiven,amount,isDeleted); parties(isDeleted)
- Window: all time, no window
- Left out: binned entries; binned parties (SQL filter); includes OPENING and Qarz-e-Hasna rows; customers and suppliers netted together
- Rounding: none in the sum; Money epsilon when sign is read
- Gate: none found; Home eye hides it, hidden by default
- Shown on: app MainActivity.kt:883; desktop HomePane.kt:88-160; Hudhud AnswerBook.kt:687
- Confidence: SQL+function VERIFIED; exact SQL filter of observePartiesWithBalance INFERRED from the sibling partiesWithBalanceOnce

### F02 To get (you will receive)
- Function: `data/PartyTotals.kt::PartyTotals.of`
- Reads: same as F01
- Window: all time
- Left out: parties with balance <= 0 not counted
- Rounding: none; sum of positive balances (isGiven=1 is +amount)
- Gate: none found; Hudhud REPORTS
- Shown on: app MainActivity.kt:883; desktop HomePane.kt:88-160; Khata totals; Hudhud AnswerBook.kt:687-688
- Confidence: VERIFIED

### F03 To give (you will pay)
- Function: `data/PartyTotals.kt::PartyTotals.of`
- Reads: same as F01
- Window: all time
- Left out: parties with balance >= 0 not counted
- Rounding: none; sum of negative balances as a positive figure
- Gate: none found; Hudhud REPORTS
- Shown on: same as F02
- Confidence: VERIFIED

### F04 One party's balance
- Function: `data/KhataDao.kt::liveBalance`
- Reads: transactions(partyId,isGiven,amount,isDeleted=0)
- Window: all time
- Left out: binned entries; OPENING and Qarz-e-Hasna and MONEY kinds are INCLUDED
- Rounding: none (raw SUM)
- Gate: none (own screens)
- Shown on: customer page, Khata list row, receipts (ReceiptBalance)
- Confidence: VERIFIED

### F05 Running balance through one entry
- Function: `data/KhataDao.kt::balanceThrough`
- Reads: transactions(timestamp,id)
- Window: timestamp < t or (= t and id <= entryId)
- Left out: binned entries
- Rounding: none
- Gate: none
- Shown on: customer ledger column (desktop KhataCustomer.kt), receipt 'balance after'
- Confidence: VERIFIED

### F06 Binned party's balance
- Function: `data/KhataDao.kt::binnedPartyBalance`
- Reads: transactions(partyId)
- Window: all time
- Left out: entries are read as the Recycle Bin keeps them: the live ones, and the ones deleted with the customer at the same moment (BC-1273); an entry deleted before him, or cancelled with a voided ticket, is not part of what a restore gives back
- Rounding: none
- Gate: none
- Shown on: delete-forever question, delete business
- Confidence: VERIFIED 16 Dec 2026 (figure test)

### F07 Sales total
- Function: `data/KhataDao.kt::salesTotalBetween`
- Reads: transactions(isGiven=1, isCustomer and entryKind='NORMAL', or entryKind='SOLD': sold to him before he was made a supplier, BC-2624); sales(grandTotal)
- Window: [from,to)
- Left out: Qarz-e-Hasna; refunds; suppliers; OPENING; voided sales; binned entries; binned parties (D7, BC-981)
- Rounding: none in SQL; grand total includes tax and round-off
- Gate: Hudhud REPORTS
- Shown on: Insights today/month, Z report 'Sales total', 21:00 notice, Hudhud sales answers. Where it is this month's (Insights, its bars, the sale card and figure, a comparison's sales, the trend card, the sales report's Month) the window is the month start up to now (MonthWindow, D15-19, BC-1300 fixed 16 Dec 2026)
- Confidence: SQL VERIFIED (read ~3268); tax inclusion VERIFIED from grandTotal; party filter INFERRED

### F08 Sales count
- Function: `data/KhataDao.kt::salesCountBetween`
- Reads: as F07
- Window: [from,to)
- Left out: as F07
- Rounding: none
- Gate: Hudhud REPORTS
- Shown on: Insights, Hudhud count
- Confidence: INFERRED from F07's sibling

### F09 Sales report revenue
- Function: `data/SalesReport.kt::SoldLine.revenue`
- Reads: sale_items, entry_items, sales, transactions via soldLinesBetween/khataSaleRowsBetween; goods brought back on the khata (khataReturnRowsBetween) join the returns line and leave the gross (A-02, 22 Dec 2026)
- Window: [from,to) by ticket or entry day
- Left out: held tickets; voided; Qarz-e-Hasna; refunds; suppliers; OPENING; binned parties, tickets and khata rows alike (D7, BC-981, BC-1041); revenue is EX tax
- Rounding: TicketSpread largest-remainder per ticket; LineMath for khata lines. A returned line gives back its sold line's spread (BC-262), and a line returned in parts its running share rounded once (`ReturnedLine.backBefore`, D3, BC-293), so the parts add up to the line
- Gate: REPORTS (page); EXPORT for Excel
- Shown on: Sales report page/PDF/Excel (both platforms)
- Confidence: VERIFIED

### F10 Gross profit (sales report)
- Function: `data/SalesReport.kt::SalesReport.grossProfit`
- Reads: as F09 plus products.costPrice, bill_items, entry_items
- Window: as F09
- Left out: lines with unknown cost: the gross is worked out from the others and is a dash only when no line's cost is known (grossOrNull); the NET (F11) is a dash until every line's cost is known, an amount with no goods included (netOrNull, costComplete)
- Rounding: per-line revenue and its share of the ticket's round-off (BC-2902) minus qty*cost, Money.round at the end; an unpriced item on a bill its priced goods make up is free, at its cost (BC-2901)
- Gate: REPORTS
- Shown on: Sales report
- Confidence: VERIFIED

### F11 Net profit (sales report)
- Function: `data/SalesReport.kt::SalesReport.netProfit`
- Reads: F10 minus cashbookExpensesBetween minus staffPaidBetween
- Window: as F10
- Left out: counter refunds not an expense
- Rounding: Money.round
- Gate: REPORTS
- Shown on: Sales report
- Confidence: VERIFIED

### F12 Insights month and day figures
- Function: `data/Insights.kt::Insights.thisMonth`, `data/MonthWindow.kt::MonthWindow.thisMonth`, `data/MonthWindow.kt::MonthWindow.lastMonthSoFar`
- Reads: via F07
- Window: this month so far, the month start up to now [first, now + 1) (MonthWindow.thisMonth, D15-19, BC-1300 fixed 16 Dec 2026), against last month so far (MonthWindow.lastMonthSoFar); last month whole beside it; today [midnight, now + 1)
- Left out: as F07
- Rounding: percent via SaleInsights.changePercent
- Gate: none found (page); Hudhud REPORTS
- Shown on: Insights page (desktop+phone), Hudhud
- Confidence: VERIFIED (figure test); the month window one rule since 16 Dec 2026 (BC-1300, engine batch E side): an entry dated later this month is in no figure of the page until its time comes, as on the trend card

### F13 Profit (Insights, Hudhud)
- Function: `data/Profit.kt::Profit.between`, `data/Profit.kt::Profit.thisMonth`, `data/Profit.kt::Profit.lastMonth`, `data/MonthWindow.kt::MonthWindow.done`
- Reads: the khata's lines as F10 reads them (KhataSales; BC-2620), soldLinesBetween and returnedLinesBetween (every counter ticket and return, tax out; A-01, 22 Dec 2026), profitPurchaseLinesBefore, cashbookExpensesBetween, staffPaidBetween
- Window: [from,to); this month is the month start up to now [first, now + 1) and today the day so far [midnight, now + 1) (MonthWindow, D15-19, BC-1360 and BC-1361 fixed 16 Dec 2026: the page's and the cards' profit took the whole calendar month); last month whole
- Left out: Qarz-e-Hasna, refunds; walk-in 'Return' refunds not expense
- Rounding: each khata line to the coin, as F10 (BC-2620); Money.round of totals; the net (gross less expenses) only when every sale has its cost, F11's rule (ProfitReport.netOrNull, BC-3056)
- Gate: REPORTS (Hudhud)
- Shown on: Insights profit card, Hudhud profit answers
- Confidence: VERIFIED

### F14 Cost of a khata sale (Insights)
- Function: `data/Profit.kt::Profit.costFor`
- Reads: products.costPrice; bill_items (batch); purchases dated <= the sale
- Window: sale day
- Left out: none
- Rounding: unit cost times qty
- Gate: REPORTS
- Shown on: Insights profit
- Confidence: VERIFIED; since 25 Nov 2026 one rule with F15 (F57, BC-279)

### F15 Cost of a khata sale (sales report)
- Function: `data/Cost.kt::Cost.perUnit; data/SalesReport.kt::KhataSales.costRate`
- Reads: products.costPrice; weighted average of ALL purchases; last rate
- Window: each sale at its own day: only purchases dated on or before the sale count (Cost.forSale, BC-261/BC-279)
- Left out: none
- Rounding: 6 decimals per unit (L21)
- Gate: REPORTS
- Shown on: Sales report, Z report profit
- Confidence: VERIFIED 16 Dec 2026 (figure test); one rule with F14 and F57 since 25 Nov 2026

### F16 Cost of a counter ticket line
- Function: `data/CounterDraft.kt::Counter.costOf`
- Reads: products.costPrice, Cost.perUnit
- Window: at posting time
- Left out: none
- Rounding: 6 decimals stored in sale_items.costRate
- Gate: none (stored)
- Shown on: Z report profit, sales report
- Confidence: VERIFIED

### F17 Expenses (profit)
- Function: `data/KhataDao.kt::cashbookExpensesBetween; data/KhataDao.kt::staffPaidBetween`
- Reads: cashbook(isIncome=0,category), staff payments
- Window: [from,to)
- Left out: category 'Return' skipped in profit expenses; binned
- Rounding: none
- Gate: REPORTS
- Shown on: Insights, Sales report net
- Confidence: VERIFIED; differs from cashbook screen out (D9)

### F18 Money received
- Function: `data/KhataDao.kt::customerReceivedBetween`
- Reads: transactions isGiven=0 no goods: customers' NORMAL, or PAID (a customer's before he was made a supplier, BC-2900); cashbook Sale income
- Window: [from,to)
- Left out: goods returns; goods bought from a customer on a supplier bill (A-12, 22 Dec 2026); owner's own cash put in cashbook; suppliers; OPENING
- Rounding: none
- Gate: REPORTS (Hudhud)
- Shown on: Insights, 21:00 notice, Hudhud 'collected'
- Confidence: VERIFIED

### F19 Cashbook in / out (net)
- Function: `data/KhataDao.kt::observeCashIncome; data/KhataDao.kt::observeCashExpense` (the screens); `cashbookTotalBetween` is the same sum over a window, `(from,to]`
- Reads: cashbook(isIncome,amount,isDeleted)
- Window: the whole cashbook up to now, [0, now + 1) (`data/CashTotals.kt::CashTotals.soFar`, read again on a change and once a minute by `CashTotals.observe`; D15-25, BC-1414 fixed 16 Dec 2026: it added the rows dated ahead too); the assistant's whole-book card reads the same span
- Left out: binned rows only: every way of paying and every category, a walk-in's refund (category Return) included as money out
- Rounding: none
- Gate: none (own screen)
- Shown on: Cashbook screen figures: app CashbookActivity.kt observe(), desktop CashbookPane.kt FigureCards
- Confidence: VERIFIED. Rightly not F17 (D9, by design): money moved, not profit's expenses

### F20 Cash in cashbook (drawer part)
- Function: `data/KhataDao.kt::cashbookCashBetween`
- Reads: cashbook where paymentMethod cash
- Window: (from,to] via DaySpans.cashbookCashOver
- Left out: binned; non-cash
- Rounding: none
- Gate: none
- Shown on: drawer, day close
- Confidence: VERIFIED

### F21 Khata cash
- Function: `data/KhataDao.kt::khataCashBetween`
- Reads: transactions cash; customers; MONEY and PAID kinds for suppliers
- Window: (from,to] via DaySpans.khataCashOver
- Left out: suppliers' old Cash default rows; binned
- Rounding: none
- Gate: none
- Shown on: drawer, day close
- Confidence: VERIFIED

### F22 Bills and staff paid in cash
- Function: `data/KhataDao.kt::billsAndStaffCashBetween`
- Reads: supplier_bills(totalAmount,isPaidInFull=1,ledgerEntryId IS NULL,createdAt,partyId,isDeleted) paid cash; staff payments
- Window: (from,to] on createdAt (the day it was written)
- Left out: unpaid bills; bills paid another way (bank, wallet: their payment is a khata row, F85); a binned supplier's cash bills (BC-1141, fixed 15 Dec 2026, as the day book's bills paid)
- Rounding: none
- Gate: none
- Shown on: drawer (DrawerFigures.otherOut); day book bills paid in cash (DayBook.kt, KhataDao.cashBillsBetween); Z report's other cash out
- Confidence: VERIFIED 15 Dec 2026 (figure test)

### F23 Drawer by the books
- Function: `data/DayClose.kt::DayCloseMath.drawerByTheBooks`
- Reads: last day_close count + F20 + F21 + counter cash - refunds - F22
- Window: from last count (or start of working day if never counted) to now
- Left out: tickets of closed shifts follow the same rows
- Rounding: Money.round
- Gate: REPORTS for the day report
- Shown on: Home cash card, cashbook, day close, 21:00 notice, Hudhud drawer
- Confidence: VERIFIED

### F24 Day close difference
- Function: `data/DayClose.kt::DayCloseMath.difference`
- Reads: counted cash minus F23
- Window: working day
- Left out: none
- Rounding: Money epsilon decides matches / short / over
- Gate: manager PIN may be asked on save
- Shown on: Close the day dialog, Z report
- Confidence: VERIFIED

### F25 Working day rule
- Function: `data/DayClose.kt::DayCloseMath.businessDayOf`
- Reads: timestamp
- Window: 04:00 to 04:00 (DAY_ENDS_HOUR=4), found through the calendar
- Left out: none
- Rounding: none
- Gate: none
- Shown on: day close filing, bell yesterday's drawer
- Confidence: VERIFIED

### F26 Window wrappers
- Function: `data/DaySpans.kt::DaySpans`
- Reads: six cash sums
- Window: converts (from,to] sums to [from,to)
- Left out: none
- Rounding: none
- Gate: none
- Shown on: automations evening notice, Z report
- Confidence: VERIFIED

### F27 Day report lines (ZReport)
- Function: `data/ZReport.kt::ZReport.compute`
- Reads: sales, sale_payments, returns, cashbook, day_close
- Window: working day
- Left out: voids shown apart; held tickets not counted; a binned customer's tickets and returns not counted, as his khata rows are not (D7, BC-1041)
- Rounding: signs by the money contract (`Money.isNegative`/`isPositive`; the literals went, D4, BC-294)
- Gate: REPORTS
- Shown on: Z report / Day book (both platforms)
- Confidence: VERIFIED

### F28 Z report profit
- Function: `data/ZReport.kt::ZReport.profit`
- Reads: counter tickets only: counterSales (round-off in it, BC-2902) minus tax minus cost
- Window: working day
- Left out: khata sales not included (by design)
- Rounding: Money.round
- Gate: REPORTS
- Shown on: Z report, with the counter's lines, before "All sales (counter + khata)" (BC-298)
- Confidence: VERIFIED; narrower than F10 by design (D10)

### F29 Dues by age buckets
- Function: `data/Aging.kt::Aging.compute`
- Reads: LedgerLines.agingMoves
- Window: 0-30, 31-60, 61-90, 90+ calendar days (DayMath.daysBetween, BC-3065); payments clear the oldest first
- Left out: paid-now halves netted (PaymentRadar.netPairs); customers and suppliers both, in two lists: what is owed to the shop and what the shop owes (corrected 23 Dec 2026, BC-2940)
- Rounding: Money
- Gate: REPORTS
- Shown on: Dues by age (phone AgingActivity, desktop page), Hudhud aged dues
- Confidence: VERIFIED; epsilon mismatch D4

### F30 Who owes (set of owing customers)
- Function: `data/LedgerLines.kt::LedgerLines.owing`
- Reads: transactions grouped by party, 400 ids a read
- Window: all time
- Left out: a balance under half the shop's smallest coin is left out (Money.isPositive, BC-263: it was a fixed 0.005)
- Rounding: half the shop's coin (Money.halfCoin: 0.005 for Rs, 0.0005 for KWD)
- Gate: none
- Shown on: Aging, Follow-up, Radar inputs
- Confidence: VERIFIED

### F31 Stock on hand
- Function: `data/Stock.kt::Stock.of`
- Reads: bill_items bought; entry_items sold; sale_items; returns; stock_adjustments
- Window: all time
- Left out: the goods of a binned entry, so a customer sent to the bin gives his khata sales' goods back to the shelf (one with counter tickets cannot be binned; corrected 23 Dec 2026, BC-2940); supplier 'I gave' counted as out
- Rounding: packs converted by Units.toBase
- Gate: none (Stock screen: STOCK_ADJUST for edits)
- Shown on: Products, Stock on hand, counter, Hudhud
- Confidence: VERIFIED

### F32 Stock value
- Function: `data/Inventory.kt::Valuation.compute`
- Reads: Stock.of times cost price else last purchase rate
- Window: as of now
- Left out: negative shelf counts as 0 (L73); no cost means no figure
- Rounding: Money.round per row
- Gate: REPORTS
- Shown on: Stock value screen, Hudhud
- Confidence: VERIFIED

### F33 Cover days
- Function: `data/StockCover.kt::StockCover.of`
- Reads: on hand / (sold last 30 days / 30)
- Window: 30 days, or the book's age if younger
- Left out: customers only (productsSoldSince)
- Rounding: floor; cap 99,999
- Gate: REPORTS (Hudhud)
- Shown on: Hudhud cover answer, low-stock order
- Confidence: VERIFIED; sold basis differs from F31 (D11)

### F34 Reorder quantity
- Function: `data/Automations.kt::Automations.reorder`
- Reads: StockCover.soldBase, products.lowStockLevel, open purchase orders
- Window: 30 days
- Left out: stock carried by unreceived orders
- Rounding: at least 1
- Gate: none
- Shown on: 10:00 notice, Order the low stock
- Confidence: VERIFIED

### F35 Zakat nisab
- Function: `data/Zakat.kt::Zakat.nisab`
- Reads: typed metal price and unit
- Window: now
- Left out: none
- Rounding: Money.round
- Gate: none found
- Shown on: Zakat screens (app ZakatActivity.kt, desktop ZakatPane.kt)
- Confidence: VERIFIED

### F36 Zakatable wealth
- Function: `data/Zakat.kt::Zakat.zakatableWealth`
- Reads: typed cash and stock, plus F38 debts, minus what the shop owes
- Window: now
- Left out: stock and cash are TYPED, not read from Valuation (D12)
- Rounding: Money.round
- Gate: none found
- Shown on: Zakat screens
- Confidence: VERIFIED

### F37 Zakat due
- Function: `data/Zakat.kt::Zakat.zakatDue`
- Reads: zakatableWealth * 2.5% if meetsNisab
- Window: now
- Left out: below nisab gives 0
- Rounding: Money.round
- Gate: none found
- Shown on: Zakat screens, Hudhud Qarz card
- Confidence: VERIFIED

### F38 Debts and Qarz-e-Hasna in Zakat
- Function: `data/Zakat.kt::Zakat.qarzOf; data/KhataDao.kt::observeZakatBalancesByParty`
- Reads: transactions isQarzeHasna, per customer
- Window: now
- Left out: Qarz-e-Hasna split out per customer
- Rounding: Money
- Gate: none found
- Shown on: Zakat screens, Hudhud Qarz
- Confidence: VERIFIED

### F39 Payment Radar pace and light
- Function: `data/PaymentRadar.kt::PaymentRadar.read`
- Reads: KhataDao.radarRows lots, FIFO
- Window: last 12 repaid lots, from 3; norm from 8 lots else 30 days, min 7
- Left out: Qarz-e-Hasna and OPENING lots left out of pace; paid-now lots under 1 hour
- Rounding: median FLOORED (D5)
- Gate: REPORTS
- Shown on: Radar chip, Follow-up, Hudhud WhenWays
- Confidence: VERIFIED

### F40 Shop's typical days
- Function: `data/PaymentRadar.kt::PaymentRadar.shopTypicalDays`
- Reads: all customers' repaid lots
- Window: norm cached 10 minutes per book
- Left out: as F39
- Rounding: floor median
- Gate: REPORTS
- Shown on: Radar reasons
- Confidence: VERIFIED

### F41 Likely payment day
- Function: `data/PaymentRadar.kt::PaymentRadar.likelyNow`
- Reads: habit day of month, else usual gap from last payment
- Window: next 4 weeks
- Left out: owing customers only
- Rounding: calendar days
- Gate: REPORTS
- Shown on: Radar, morning list, Hudhud
- Confidence: VERIFIED

### F42 Follow-up rhythm (habit)
- Function: `data/PaymentHabit.kt::PaymentHabit.of`
- Reads: customer lines
- Window: his history
- Left out: loans left out
- Rounding: median rounded half up (D5)
- Gate: none found
- Shown on: Follow-up ordering, Radar
- Confidence: VERIFIED

### F43 Invoice totals
- Function: `data/Invoice.kt::InvoiceMath.totals`
- Reads: invoice_items, discount (percent or money), tax, charge, round-off
- Window: document
- Left out: cancelled documents
- Rounding: each line to the coin, then Money.round at every step, a typed discount, charge and received amount too (L68, BC-3057)
- Gate: none (editing is gated)
- Shown on: invoice form and PDF, both platforms
- Confidence: VERIFIED

### F44 Counter ticket totals
- Function: `data/Sale.kt::SaleMath.totals`
- Reads: sale_items, discount, loyalty points, tax inside or on top, round-off
- Window: ticket
- Left out: held tickets not posted
- Rounding: LineMath per line; line tax via SaleMath.lineTaxes; MAX_QTY/MAX_RATE refused
- Gate: DISCOUNT_ANY past 5% for a cashier
- Shown on: counter, receipts
- Confidence: VERIFIED

### F45 Discount spread over lines
- Function: `data/TicketSpread.kt::TicketSpread.split`
- Reads: ticket discount
- Window: ticket
- Left out: none
- Rounding: largest remainder in the currency's decimals
- Gate: none
- Shown on: sale_items, returns, sales report
- Confidence: VERIFIED

### F46 Return total
- Function: `data/SaleReturn.kt::ReturnMath.totalFor`
- Reads: sale_return_items, sale_items paid rate
- Window: return day
- Left out: line may not return more than sold
- Rounding: paidRate per line (own tax)
- Gate: RETURN gate
- Shown on: counter returns, credit note, day report
- Confidence: VERIFIED

### F47 Loyalty points earned and value
- Function: `data/Loyalty.kt::LoyaltyRule.earned`
- Reads: sales, loyalty
- Window: ticket
- Left out: points spent subtracted (pointsSpent)
- Rounding: points to two places (LineMath.round), not whole: 1,500.50 at 2 per 100 earns 30.01; the most a ticket may spend is cut DOWN (LoyaltyRule.maxSpend, BC-3052)
- Gate: none
- Shown on: counter
- Confidence: VERIFIED

### F48 Shift drawer
- Function: `data/Shift.kt::ShiftMath.drawer; data/ShiftDrawer.kt::ShiftDrawer.sum; data/Shift.kt::ShiftMath.span`
- Reads: float + person's counter cash - refunds + khataCashBy + cashbookCashBy
- Window: shift [open, close]: the closing moment is in, as in the day's drawer (from, to] (`ShiftMath.span`, `DaySpans.through`; D8 fixed, BC-297)
- Left out: owner's rows carry no writer so stay in no shift
- Rounding: Money.round
- Gate: none found
- Shown on: Shift screen, shift close
- Confidence: VERIFIED

### F49 Cash flow outlook
- Function: `data/CashFlow.kt::CashFlow.outlook`
- Reads: promises, cheques, plans, bills
- Window: next 30 days
- Left out: items with amount <= 0.004 left out; a customer on a plan with no next day keeps his promised day (BC-3064)
- Rounding: literal 0.004
- Gate: none found
- Shown on: Cash flow page, bell gap row
- Confidence: VERIFIED

### F50 Top products / customers
- Function: `data/KhataDao.kt::topProductsBetween`, `data/KhataDao.kt::topCustomersBetween`, `data/AnswerFacts.kt::AnswerFacts.topGoods`, `data/MonthWindow.kt::MonthWindow.done`
- Reads: entry_items, sale_items, transactions
- Window: [from,to); this month is the month start up to now on Insights and on the assistant's best-goods and a product's sold cards (MonthWindow, D15-19, BC-1300 fixed 16 Dec 2026)
- Left out: binned parties, both queries alike (D7, BC-981)
- Rounding: none
- Gate: REPORTS (Hudhud)
- Shown on: Insights, Hudhud
- Confidence: VERIFIED

### F51 Sale invoice from a ticket
- Function: `data/SaleInvoice.kt::SaleInvoice.of`
- Reads: sale and lines
- Window: ticket
- Left out: none
- Rounding: as F43/F44
- Gate: none
- Shown on: A4 invoice from the counter
- Confidence: VERIFIED

### F52 Money rounding contract
- Function: `data/Money.kt::Money.round`
- Reads: currency decimals
- Window: n/a
- Left out: n/a
- Rounding: BigDecimal.valueOf, HALF_UP, epsilon 0.5/10^decimals
- Gate: n/a
- Shown on: everywhere
- Confidence: VERIFIED

### F53 What is left of a batch (lot)
- Function: `data/Fefo.kt::Fefo.lotsOf`, `data/Fefo.kt::Fefo.capByShelf`
- Reads: bill_items (qty, unit, expiryDate), entry_items, sale_items, return lines, write-offs (movements per batch), products.defaultUnit
- Window: all time to now
- Left out: a lot with nothing left; a binned party's goods are not left out (D11)
- Rounding: quantity in the product's own unit via Units.toBase, Units.roundQty 6 places; never more than the shelf (capByShelf)
- Gate: none found
- Shown on: counter, Expiry, stock register, Home chip, bell, bills banner, batch picker
- Confidence: VERIFIED

### F54 Soonest batch / expiring list
- Function: `data/Fefo.kt::Fefo.expiring`, `data/ExpiryWindow.kt::ExpiryWindow.cutoff`
- Reads: lots (F53), bill_items.expiryDate
- Window: batches with stock and a day, expiryDate <= cutoff = end of day 60 from today (calendar, not +60x24h)
- Left out: batches with no expiry day; empty lots
- Rounding: day arithmetic by DaySpans.dayStartAfter
- Gate: none found
- Shown on: Expiry page, bell row, Home chip, 10:00 automation, bills banner
- Confidence: VERIFIED

### F55 Unit contract (packs and other units)
- Function: `data/Units.kt::Units.toBase`, `data/Units.kt::Units.agree`, `data/Units.kt::Units.fromBase`
- Reads: products.defaultUnit, packUnit, pack size
- Window: n/a
- Left out: a mixed unit with no conversion gives null, never a guessed figure
- Rounding: Units.roundQty 6 places
- Gate: n/a
- Shown on: every stock, cost and line figure
- Confidence: VERIFIED

### F56 Cost of one unit of a product
- Function: `data/Cost.kt::Cost.rule`, `data/Cost.kt::Cost.average`, `data/Cost.kt::Cost.forUnit`, `data/Cost.kt::Cost.value`
- Reads: products.costPrice, purchase lines (bill_items)
- Window: cost price, else weighted average of purchases, else last rate
- Left out: a pack or other unit with no factor gives null
- Rounding: 6 decimals per unit (RATE_DECIMALS); value once to the coin by LineMath
- Gate: none
- Shown on: valuation, sales report, Insights, counter
- Confidence: VERIFIED

### F57 Cost of a khata sale line (one rule)
- Function: `data/Cost.kt::Cost.forSale`, `data/Profit.kt::Profit.costFor`
- Reads: products.costPrice, purchases dated <= the sale
- Window: as the sale's day
- Left out: a line with no product gives no cost
- Rounding: as F56
- Gate: REPORTS
- Shown on: Insights profit, sales report, Z report
- Confidence: VERIFIED

### F58 Bell: cheques due
- Function: `data/ChequesDue.kt::ChequesDue.isDue`, `data/ChequesDue.kt::ChequesDue.endOfToday`, `data/ChequesDue.kt::ChequesDue.isLate`
- Reads: cheques status and dueDate
- Window: pending with dueDate before the end of today (calendar day)
- Left out: cleared, bounced, cancelled
- Rounding: none
- Gate: none found
- Shown on: bell, Home chip, 9:00 cheque notice
- Confidence: VERIFIED

### F59 Bell: batches expiring
- Function: `data/LedgerAlerts.kt::LedgerAlerts.compute`, `data/ExpiryWindow.kt::ExpiryWindow.cutoff`
- Reads: as F54
- Window: 60 days, one cutoff on every page and in the bell
- Left out: as F54
- Rounding: count
- Gate: none found
- Shown on: bell, Home chip, automation
- Confidence: VERIFIED

### F60 Bell: low stock
- Function: `data/Inventory.kt::Valuation.isLow`, `data/LedgerAlerts.kt::LedgerAlerts.compute`
- Reads: stock on hand (F31), products.lowStockLevel
- Window: now
- Left out: shelf unknown or no level set
- Rounding: comparison on hand <= level
- Gate: none found
- Shown on: bell, Products, Order the low stock, Hudhud
- Confidence: VERIFIED

### F61 Bell: yesterday's drawer not counted
- Function: `data/LedgerAlerts.kt::LedgerAlerts.yesterdaysDrawer`, `data/DayClose.kt::DayCloseMath.businessDayOf`
- Reads: day_close, cash moved yesterday
- Window: working day [from,to)
- Left out: a day with no cash moved
- Rounding: none
- Gate: none found
- Shown on: bell
- Confidence: VERIFIED

### F62 Bell: cash-flow gap
- Function: `data/CashFlow.kt::CashFlow.outlook`, `data/LedgerAlerts.kt::LedgerAlerts.compute`
- Reads: promises, cheques, plans, bills
- Window: next 30 days
- Left out: as F49
- Rounding: as F49
- Gate: none found
- Shown on: bell
- Confidence: VERIFIED

### F63 Late payers (count)
- Function: `data/FollowUpRank.kt::FollowUpRank.lateCount`
- Reads: customers' balances, ledger lines, promised days
- Window: habit from paid lines; owing customers only
- Left out: settled customers, customers with no lines, a promised day still ahead
- Rounding: count; Money.isPositive on the balance
- Gate: none found
- Shown on: Home line, phone bell row, desktop bell row and badge (not inside LedgerAlerts)
- Confidence: VERIFIED

### F64 Season of an entry and the season book
- Function: `data/SeasonBook.kt::SeasonBook.seasonOf`, `data/SeasonBook.kt::SeasonBook.book`, `data/SeasonBook.kt::SeasonBook.summaries`
- Reads: customers' entries by day or tagged season, payments
- Window: Oct-Dec Rabi that year, Jan-Mar Rabi of the year before, Apr-Sep Kharif; window = this and the previous season
- Left out: a Qarz-e-Hasna loan and an imported OPENING balance are owed but are no season's credit (Line.seasonal); the reading starts at SeasonBook.readFrom so a credit written before the window but tagged to a shown season is that season's (E1 fixed 25 Nov 2026, BC-284)
- Rounding: money in whole paisa (Long); a payment clears the oldest credit first (FIFO); the median days after the harvest by `Median.of`, the Radar's and Follow-up's rule (D5, BC-295)
- Gate: none found
- Shown on: Seasons page, customer page season chips
- Confidence: VERIFIED

<!-- F65-F69: Marhala 9, lane B (26 Nov 2026). The formulas are pure (no book read); sources in shared/hudhud/knowledge/atoms.tsv. -->
### F65 Concentration: the largest party's share of all money owed to the shop
- Function: `data/PriceMath.kt::PriceMath.concentration`
- Reads: parties' balances as F04 (above nought: owed to the shop)
- Window: now (the balances given)
- Left out: balances the shop owes, settled ones, non-finite; a tie keeps the first
- Rounding: share in decimal arithmetic (0..1); total positive by Money.isPositive (half the smallest coin), else none
- Gate: REPORTS (Hudhud's card, Marhala 10, 26 Nov 2026); D19: the share only, no alert or threshold yet
- Shown on: Hudhud knowledge atom K104 (explained, with its example); Hudhud's concentration card (AnswerAdvisor, Advise CONCENTRATION: the largest party with the next two, by HudhudAdviceRules.owedMost); no screen yet
- Confidence: VERIFIED (written 26 Nov 2026 with HudhudFormulaGoldenTest)

### F66 Margin %: (sale - cost) / sale x 100
- Function: `data/PriceMath.kt::PriceMath.marginPercent`
- Reads: the cost and the sale price given (a worked example: the sentence's own figures, never the book's)
- Window: none
- Left out: a sale price of nought or less (no margin); a negative or non-finite figure
- Rounding: decimal arithmetic, 16 digits; shown to 2 decimals
- Gate: none (no book figure)
- Shown on: Hudhud knowledge atoms K201, K203, K206; Hudhud's worked example (CALCULATED); Hudhud's profit why (Marhala 10: each span's margin over Profit.between's costed lines, cost = coveredRevenue - grossProfit; "sales up, margin down" when the two as shown at 2 decimals differ, HudhudAdviceRules.pricePressure)
- Confidence: VERIFIED (golden: 800 -> 1,000 is 20)

### F67 Markup %: (sale - cost) / cost x 100
- Function: `data/PriceMath.kt::PriceMath.markupPercent`
- Reads: as F66
- Window: none
- Left out: a cost of nought or less (no markup); a negative or non-finite figure
- Rounding: decimal arithmetic, 16 digits; shown to 2 decimals
- Gate: none (no book figure)
- Shown on: Hudhud knowledge atoms K202, K203, K206; Hudhud's worked example (CALCULATED)
- Confidence: VERIFIED (golden: 800 -> 1,000 is 25)

### F68 Contribution per unit: price - variable cost per unit
- Function: `data/PriceMath.kt::PriceMath.contribution`
- Reads: a price and a variable cost per unit given
- Window: none
- Left out: a negative or non-finite figure (a negative result is kept: each unit loses)
- Rounding: decimal arithmetic
- Gate: none (no book figure)
- Shown on: Hudhud knowledge atom K204
- Confidence: VERIFIED (golden: 100 - 20 is 80)

### F69 Break-even units: fixed costs / (price - variable cost per unit)
- Function: `data/PriceMath.kt::PriceMath.breakEvenUnits`
- Reads: fixed costs, price and variable cost per unit given
- Window: none
- Left out: a price not above the variable cost (never breaks even); a negative or non-finite figure
- Rounding: decimal arithmetic; whole units rounded UP (a part of a unit is not sold)
- Gate: none (no book figure)
- Shown on: Hudhud knowledge atom K205
- Confidence: VERIFIED (golden: 18,000 / 80 is 225)

<!-- F70-F78: Marhala 5B batch B4 (14 Dec 2026), domains G cheques, H instalments, F cashbook. Written from the schema and the screens; H had no formula before. -->
### F70 Cheques pending: how many, received and given sums, how many due
- Function: `data/KhataDao.kt::pendingChequesOnce`, `data/AnswerFacts.kt::cheques`
- Reads: cheques(status,isReceived,amount,dueDate,isDeleted)
- Window: all pending cheques, no window; due = dueDate before the end of today (calendar day)
- Left out: cleared, bounced, cancelled; binned cheques; a binned customer's cheques, as the Cheques screen (BC-1051, fixed 14 Dec 2026: the NULL-safe bin clause, so a row with no party is never dropped)
- Rounding: none; sums of the amounts as stored
- Gate: count for every role; the two sums behind REPORTS
- Shown on: Hudhud cheques card (AnswerFacts.kt cheques); Cheques screen pending tab: app ChequesActivity.kt, desktop ChequesPane.kt (both by observeCheques)
- Confidence: VERIFIED 14 Dec 2026 (figure test, a binned customer's cheque included: BC-1051)

### F71 Cheques by state: bounced, cleared, a party's cheques by status
- Function: `data/KhataDao.kt::observeCheques`, `data/AnswerFacts.kt::chequesIn`, `data/AnswerRecordFacts.kt::cheques`, `data/AnswerRecordFacts.kt::chequeRows`
- Reads: cheques(partyId,status,isReceived,amount,dueDate,chequeNumber,bankName,createdAt,settledAt,note,isDeleted); parties(isDeleted)
- Window: all time, no window
- Left out: binned cheques; a binned party's cheques (SQL join, as the Cheques screen); the picture (WITHHELD)
- Rounding: none; sums of the amounts as stored
- Gate: counts for every role; amounts and the note behind REPORTS
- Shown on: Hudhud bounced / cleared card and a customer's cheques card; Cheques screen list: app ChequesActivity.kt, desktop ChequesPane.kt
- Confidence: VERIFIED 14 Dec 2026 (figure test)

### F72 A cheque cleared: one khata payment, once
- Function: `data/KhataDao.kt::clearCheque`, `data/KhataDao.kt::settleCheque`
- Reads: cheques(status,settledAt,ledgerEntryId,amount,isReceived,chequeNumber); transactions(partyId,amount,isGiven,paymentMethod,paymentRef)
- Window: none: the moment it is cleared
- Left out: a pending, bounced or cancelled cheque moves no balance; a cleared cheque is never cleared twice (only a pending one clears)
- Rounding: none; the entry carries the cheque's amount as stored
- Gate: EDIT_BOOK on the screens; Who did what row in the same transaction
- Shown on: Cheques screen: app ChequesActivity.kt, desktop ChequesPane.kt; the party's balance and statement; never in the drawer (payment method cheque)
- Confidence: VERIFIED 14 Dec 2026 (figure test)

### F73 Plan progress: paid so far and what is left
- Function: `data/Installment.kt::PlanProgress.remaining`, `data/KhataDao.kt::observePlans`, `data/AnswerRecordFacts.kt::plan`, `data/Installment.kt::PlanProgress.percentOf`
- Reads: payment_plans(partyId,totalAmount,installmentAmount,nextDueDate,note,createdAt,isClosed,closedAt,isDeleted); installments(planId,amount,paidAt,note,isDeleted); parties(isDeleted)
- Window: all time, no window
- Left out: binned plans; a binned party's plans; binned instalments. Paid over the total leaves nought, never a minus
- Rounding: none in the sum; remaining = max(total - paid, 0). The row's bar (D15-01, BC-1052): PlanProgress.percentOf, paid x 100 / total in exact decimals rounded half up; 100 only when nothing is left (Money), 0 only when nothing is paid
- Gate: amounts behind REPORTS; the day and the count for every role
- Shown on: Hudhud a customer's plan card; Plans screen row (Paid x of y, Remaining z, the progress bar): app PlansActivity.kt (ui/PlanAdapter.kt), desktop RecordsPanes.kt
- Confidence: VERIFIED 14 Dec 2026 (figure test); the bar 15 Dec 2026 (PlanPercentTest: 29 of 100 shows 29, was 28). A plan is a promise: it adds nothing to the balance

### F74 Open plans: how many, how many due, total left to come
- Function: `data/Installment.kt::PlanProgress.remaining`, `data/Installment.kt::PlanProgress.isDueBefore`, `data/KhataDao.kt::openPlansOnce`, `data/AnswerFacts.kt::plans`, `data/LedgerAlerts.kt::dueCounts`
- Reads: payment_plans(isClosed,nextDueDate,totalAmount,isDeleted); installments(planId,amount,isDeleted); parties(isDeleted)
- Window: all open plans, no window; due = nextDueDate before the end of today AND something left to pay (more than half the shop's coin), the bell's rule (D15-02); a plan with no day set is never due
- Left out: closed plans; binned plans; a binned party's plans; from the due count, an open plan already paid up (D15-02)
- Rounding: none; sum of each plan's remaining
- Gate: counts for every role; the sum behind REPORTS
- Shown on: Hudhud plans card (AnswerFacts.kt plans); the bell's plan rows and the daily notice's count (LedgerAlerts.kt); Plans screen open rows: app PlansActivity.kt, desktop RecordsPanes.kt
- Confidence: VERIFIED 15 Dec 2026 (figure test). One due rule, PlanProgress.isDueBefore, for the card, the bell's rows and the daily count (D15-02, BC-1143): the card had counted an open plan already paid up as due; the bell never did. The Plans screen row's own 'overdue' label does not ask it yet (BC-1160, OPEN)

### F75 An instalment received: one khata payment, and the plan closes when paid up
- Function: `data/Installment.kt::Installment`, `data/KhataDao.kt::recordPlanPayment`
- Reads: installments(planId,amount,ledgerEntryId,paidAt,note); payment_plans(totalAmount,isClosed,closedAt); transactions(partyId,amount,isGiven,paymentMethod)
- Window: none: the moment it is received
- Left out: the plan itself moves no balance; only the instalment's own I got does
- Rounding: the plan closes when total - paid is not above half the shop's coin (Money.isPositive)
- Gate: EDIT_BOOK on the screens; Who did what row in the same transaction
- Shown on: Plans screen: app PlansActivity.kt, desktop RecordsPanes.kt; the party's balance and statement; the drawer when it came in cash
- Confidence: VERIFIED 14 Dec 2026 (figure test)

### F76 Plans completed over a span
- Function: `data/Installment.kt::PaymentPlan`, `data/KhataDao.kt::observePlans`, `data/AnswerRecordFacts.kt::plansClosed`
- Reads: payment_plans(isClosed,closedAt,partyId,totalAmount,isDeleted); parties(isDeleted)
- Window: [from,to) on closedAt when a span is said, else every closed plan
- Left out: open plans; binned plans; a binned party's plans; with a span, a closed plan with no closing day stored
- Rounding: none
- Gate: count for every role; each plan's total behind REPORTS
- Shown on: Hudhud plans completed card; Plans screen closed rows: app PlansActivity.kt, desktop RecordsPanes.kt
- Confidence: VERIFIED 14 Dec 2026 (figure test)

### F77 Cashbook over a span (Hudhud): money in, money out, net
- Function: `data/KhataDao.kt::cashbookRowsBetween`, `data/AnswerFacts.kt::cashbook`, `data/DaySpans.kt::cashbookTotalOver`, `data/KhataDao.kt::cashIncomeOnce`, `data/KhataDao.kt::cashExpenseOnce`
- Reads: cashbook(amount,isIncome,category,note,timestamp,createdBy,paymentRef,isDeleted)
- Window: [from,to) on timestamp; today when no span is said; a day, a week or a month with its rows; six months, a year or the whole book as the three sums only, no rows (D15-06, 15 Dec 2026: [from,to) sums of F26; the whole book is F19's own sums up to now, CashTotals, BC-1414 fixed 16 Dec 2026); a running span ends at now [first, now + 1) (today, this week, this month, six months, this year: D15-19, D15-25, BC-1360/1361/1410)
- Left out: binned rows only: every way of paying and every category, the counter's own Sale and Return rows included; the picture (WITHHELD)
- Rounding: none; plain sums, net = in - out
- Gate: REPORTS
- Shown on: Hudhud cashbook card (AnswerFacts.kt cashbook); Cashbook screen: app CashbookActivity.kt, desktop CashbookPane.kt (the screen's three figures are the whole book's, which Hudhud now says over the whole book, D15-06)
- Confidence: VERIFIED 14 Dec 2026 (figure test)

### F78 A closed day's count: counted, expected, difference, opening, cash in and out
- Function: `data/DayClose.kt::DayClose`, `data/DayClose.kt::DayCloseMath.expected`, `data/DayClose.kt::DayCloseMath.difference`, `data/AnswerCounterFacts.kt::dayCount`
- Reads: day_close(day,opening,cashIn,cashOut,counted,note,closedAt)
- Window: the newest close when no day is said; else the closes whose day number falls in the span, newest first
- Left out: a day never closed (said so, never a nought)
- Rounding: expected = round(opening + cashIn - cashOut); difference = round(counted - expected); Money epsilon decides matches / short / over
- Gate: REPORTS
- Shown on: Hudhud day count card (AnswerCounterFacts.kt dayCount); Close the day dialog and Day book: app CashbookActivity.kt, app DayBookActivity.kt, desktop CashbookPane.kt
- Confidence: VERIFIED 14 Dec 2026 (figure test)

<!-- F79-F86: Marhala 5B batch B5 (15 Dec 2026), domain C purchases (had only F22). Written from the schema and the screens: ordered, received, billed, paid, still owed. -->
### F79 Purchase orders: an order's status and lines (what was ordered)
- Function: `data/KhataDao.kt::observeOrders`, `data/KhataDao.kt::orderWithLines`, `data/AnswerFacts.kt::lastOrder`
- Reads: purchase_orders(orderNumber,partyId,timestamp,status,note,billId,createdBy,isDeleted); purchase_order_items(orderId,lineNo,itemName,quantity,unit,rate,isDeleted); parties(name)
- Window: no window: the newest order first (a named supplier's newest when he is named)
- Left out: binned orders and binned lines; an order is a request: it adds nothing to a bill, a balance, the drawer or the stock (only the bill it becomes does, F80). A binned supplier's order is still listed, as the Orders screen lists it (observeOrders asks no bin flag)
- Rounding: none; quantities and rates as stored
- Gate: status, number, day and goods for every role; the rates and who wrote it behind REPORTS
- Shown on: Hudhud last order card (AnswerFacts.kt lastOrder); Orders screen: app OrdersActivity.kt, desktop OrdersPane.kt, shared OrdersScreen.kt
- Confidence: VERIFIED 15 Dec 2026 (figure test)

### F80 An order received: one supplier bill, once
- Function: `data/KhataDao.kt::receiveOrder`, `data/KhataDao.kt::insertSupplierBill`
- Reads: purchase_orders(status,billId); supplier_bills(partyId,totalAmount,billDate,isPaidInFull,ledgerEntryId); bill_items(billId,productName,quantity,unit,rate,productId); transactions(partyId,amount,isGiven)
- Window: none: the moment the goods are received
- Left out: what was ordered and did not come (the bill holds what came; the order's own lines stay as ordered); an order already received or closed is never received again
- Rounding: none; the bill's total as typed
- Gate: EDIT_BOOK on the screens; Who did what row in the same transaction
- Shown on: Orders screen (Received): app OrdersActivity.kt, desktop OrdersPane.kt; Bills screen; the supplier's khata when on credit
- Confidence: VERIFIED 15 Dec 2026 (figure test)

### F81 Supplier bills over a span: how many and what they came to
- Function: `data/KhataDao.kt::observeBills`, `data/AnswerFacts.kt::count`, `data/AnswerFacts.kt::deliveries`
- Reads: supplier_bills(partyId,billNumber,totalAmount,billDate,isPaidInFull,isDeleted); parties(name,isDeleted); bill_items(productName,isDeleted)
- Window: [from,to) on billDate (the bill's own day, not the day it was typed); the count card: today when no span is said; the deliveries card: the last few bills when no span is said
- Left out: binned bills; a binned supplier's bills, as the Bills screen (SQL join on the live parties). Cash, credit or bank: every bill counts once, by its total
- Rounding: none; plain sum of the bill totals
- Gate: count for every role; the sum and each bill's total behind REPORTS
- Shown on: Hudhud bills count card and deliveries card (AnswerFacts.kt count, deliveries); Bills screen rows: app BillsActivity.kt (ui/BillAdapter.kt), desktop RecordsPanes.kt
- Confidence: VERIFIED 15 Dec 2026 (figure test). Not the purchase register's total (F86), which adds the priced lines

### F82 Top suppliers by their bills over a span
- Function: `data/AnswerFacts.kt::topSuppliers`, `data/HudhudRanks.kt::HudhudRanks.suppliers`, `data/KhataDao.kt::observeBills`
- Reads: supplier_bills(partyId,totalAmount,billDate,isPaidInFull,isDeleted); parties(name,isDeleted)
- Window: [from, min(to, now + 1)) on billDate (a bill dated ahead of now is not yet bought from); this season (rabi or kharif) when no span is said
- Left out: binned bills; a binned supplier's bills; a bill of no amount; on credit only ('udhaar'): the bills paid at once (cash or bank)
- Rounding: none; sum per supplier; ties by fewer bills, then by id
- Gate: REPORTS
- Shown on: Hudhud top suppliers card (AnswerFacts.kt topSuppliers); per supplier the Bills screen's rows: app BillsActivity.kt, desktop RecordsPanes.kt
- Confidence: VERIFIED 15 Dec 2026 (figure test). Two suppliers of one name are two rows, by id

### F83 Still owed to suppliers: one supplier's and all suppliers'
- Function: `data/KhataDao.kt::liveBalance`, `data/KhataDao.kt::partiesWithBalanceOnce`, `data/PartyTotals.kt::PartyTotals.of`, `data/AnswerFacts.kt::bills`
- Reads: transactions(partyId,isGiven,amount,isDeleted); parties(isCustomer=0,isDeleted)
- Window: all time
- Left out: binned entries; binned suppliers; a cash bill (paid at once, never owed: it writes no khata row); a bank bill nets to nought (its payment is paired); a supplier paid ahead owes nothing and is not added
- Rounding: none (raw sums); a balance within half the shop's coin of nought is nought (Money)
- Gate: REPORTS (a supplier's balance, BC-828)
- Shown on: Hudhud a supplier's balance (F04) and the bills card line 'You owe suppliers' (every live supplier); Bills screen 'You owe': app BillsActivity.kt, desktop RecordsPanes.kt (only the suppliers with a live bill: D13)
- Confidence: VERIFIED 15 Dec 2026 (figure test). The figure is the balance and did not change with D15-03; the Bills screen's rows now say what is still owed on each bill (F84), not this figure

### F84 Supplier bills still unpaid: how many, how many due
- Function: `data/BillOwed.kt::BillOwed.lay`, `data/BillOwed.kt::BillOwed.onList`, `data/AnswerFacts.kt::bills`, `data/KhataDao.kt::observeBills`, `data/CashFlow.kt::CashFlow.items`
- Reads: supplier_bills(id,isPaidInFull,ledgerEntryId,billDate,dueDate,totalAmount,isDeleted); transactions(partyId,isGiven,amount,isDeleted) as the supplier's balance; parties(isDeleted)
- Window: no window; the supplier's debt (balance below nought) laid on his credit bills newest first (bill day, then id), each taking at most its total (D15-03, D14); a bill it reaches is unpaid; due = such a bill with its dueDate before the end of today (calendar day); a bill with no due day is never due
- Left out: bills paid at once (cash or bank); an older credit bill the debt does not reach (covered: the row says Settled); a credit bill whose supplier is owed nothing now (BC-1142); binned bills; a binned supplier's bills
- Rounding: none; what is left of the debt below half the shop's coin (Money.isPositive) is nought; each bill's share is min(its total, what is left)
- Gate: count and due count for every role; each bill's share and the owed line behind REPORTS
- Shown on: Hudhud bills card (AnswerFacts.kt bills: count, due count, each row what is still owed on that bill); Bills screen row status (You owe x on this bill / overdue / Settled): app BillsActivity.kt (ui/BillAdapter.kt), desktop RecordsPanes.kt; the bell's bill rows and the cash-flow page (CashFlow.items, the debt less pending cheques written to him: those are their own cheque rows)
- Confidence: VERIFIED 15 Dec 2026 (figure test). One rule, BillOwed.lay, for the screen (both platforms), the card and the bell (D15-03, BC-1144, D14 FIXED)

### F85 One supplier over a span: what the shop paid him and what it took from him
- Function: `data/AnswerBook.kt::movedOver`, `data/LedgerLines.kt::LedgerLines.of`, `data/KhataDao.kt::ledgerPointsOf`
- Reads: transactions(partyId,isGiven,amount,timestamp,entryKind,isDeleted)
- Window: [from,to) on the entry's timestamp (a bill's khata row sits on the bill's day: onBillDay)
- Left out: the opening balance; binned entries; a cash bill (it writes no khata row; it is in the drawer, F22). INCLUDED in 'I gave': money paid by any way, goods sent back (an I gave with goods), a bank bill's paired payment; in 'I got': credit bills, a bank bill's debt, money he gave
- Rounding: none; plain sum of his rows
- Gate: REPORTS for a supplier's sums (BC-864); a cashier is told how many rows
- Shown on: Hudhud moved card (AnswerBook.kt movedOver); the supplier's page rows: app PartyDetailActivity.kt
- Confidence: VERIFIED 15 Dec 2026 (figure test)

### F86 Purchase register over a span: the bill lines and the total of the priced ones
- Function: `data/KhataDao.kt::purchaseRegister`, `data/SupplierBill.kt::PurchaseRegisterRow`
- Reads: bill_items(productName,batchNumber,expiryDate,quantity,unit,rate,isDeleted); supplier_bills(billDate,billNumber,partyId,isDeleted); parties(name,isDeleted); products(name,company,registrationNumber)
- Window: billDate in [from, to] (each caller hands the last millisecond of its window)
- Left out: binned lines; binned bills; a binned supplier's bills (BC-1141, fixed 15 Dec 2026: the NULL-safe bin clause, as the Bills screen); a line with no rate is counted apart, never totalled
- Rounding: none; quantity x rate per line, summed
- Gate: REPORTS (the register)
- Shown on: Register: app RegisterReportActivity.kt (data/RegisterReport.kt), desktop RegisterPane.kt and RegisterPrint.kt
- Confidence: VERIFIED 15 Dec 2026 (figure test). Hudhud does not read it; the bills' sum (F81) is the bill totals

<!-- F87-F94: Marhala 5B batch B6 (15 Dec 2026), domains P (Zakat page) and L (Insights, Khata Report). Written from the schema and the screens. -->
### F87 Zakat page: money customers owe, counted as certain
- Function: `data/Zakat.kt::Zakat.fromParties`, `data/KhataDao.kt::observeZakatBalancesByParty`
- Reads: transactions(partyId,isGiven,amount,isQarzeHasna,recovery,isDeleted); parties(isDeleted)
- Window: now (the whole book, no window)
- Left out: binned entries; binned parties (SQL join on the live party); Qarz-e-Hasna rows (F38) and doubtful rows (F88) are kept apart; a party whose three kinds come out nought or below is owed by the shop, not owing (F89); where a party in credit has one kind in the red, that red lowers every kind in proportion (never more is counted from him than he owes in all). Opening balances and every other kind of row are ordinary rows and count. Suppliers and customers are read alike
- Rounding: none in the sum; the screen rounds when it prints (Format.money)
- Gate: none found on the page (the phone and computer pages open for any role); Hudhud has no card for it
- Shown on: Zakat page 'Money owed to you that you expect' line: app ZakatActivity.kt (tvCertain), desktop ZakatPane.kt (certain_receivables)
- Confidence: VERIFIED 15 Dec 2026 (figure test). The app's own figure: it states no ruling (D15-09; K701-K703 stay flagged for a qualified Hanafi scholar)

### F88 Zakat page: doubtful receivables (kept out of the wealth unless the owner ticks it)
- Function: `data/Zakat.kt::Zakat.fromParties`, `data/Zakat.kt::Zakat.zakatableWealth`, `data/KhataDao.kt::observeZakatBalancesByParty`
- Reads: transactions(partyId,isGiven,amount,isQarzeHasna,recovery,isDeleted); parties(isDeleted)
- Window: now
- Left out: the rows the owner marked doubtful (recovery = 1) that are not a Qarz-e-Hasna; counted in the wealth only when 'include doubtful' is ticked (the page's own switch, off at each opening). Same per-party rule and same binned rows left out as F87
- Rounding: none in the sum; the screen rounds when it prints
- Gate: none found on the page; Hudhud has no card for it
- Shown on: Zakat page 'Doubtful' line and its tick box: app ZakatActivity.kt (tvDoubtful), desktop ZakatPane.kt (doubtful_receivables, include_doubtful)
- Confidence: VERIFIED 15 Dec 2026 (figure test). The app's own figure: it states no ruling (D15-09; K701-K703 stay flagged for a qualified Hanafi scholar): excluded by default, as the design note in Zakat.kt says

### F89 Zakat page: what the shop owes others (deducted from the wealth)
- Function: `data/Zakat.kt::Zakat.fromParties`, `data/KhataDao.kt::observeZakatBalancesByParty`
- Reads: transactions(partyId,isGiven,amount,isQarzeHasna,recovery,isDeleted); parties(isDeleted)
- Window: now
- Left out: binned entries; binned parties. A party whose three kinds add to nought or below is read as owed by the shop for the whole amount: a supplier on credit, a customer who paid ahead (his advance). A party in credit is never netted against another party's debt
- Rounding: none in the sum; the screen rounds when it prints
- Gate: none found on the page; Hudhud has no card for it
- Shown on: Zakat page 'You owe others' line: app ZakatActivity.kt (tvPayables), desktop ZakatPane.kt (you_owe_others)
- Confidence: VERIFIED 15 Dec 2026 (figure test). The app's own figure: it states no ruling (D15-09; K701-K703 stay flagged for a qualified Hanafi scholar): what counts as a deductible liability is a scholar's question

### F90 Zakat page: does the wealth reach the nisab (the verdict line)
- Function: `data/Zakat.kt::Zakat.meetsNisab`, `data/Zakat.kt::Zakat.zakatDue`, `data/Zakat.kt::Zakat.nisab`
- Reads: typed metal price and unit (not stored); F36 wealth
- Window: now
- Left out: no price typed (nisab 0) gives no verdict: 'enter the price first', and no Zakat due; wealth exactly equal to the nisab is above it; below it the due is 0. The due is 2.5% of the WHOLE wealth, not of the part above the nisab
- Rounding: none; the screen rounds when it prints
- Gate: none found on the page; the typed price, cash and stock are not stored anywhere, so Hudhud cannot say this figure from the book (a worked sum only with numbers the owner says himself)
- Shown on: Zakat result card, last line (above / below the nisab / enter the price): app ZakatActivity.kt, desktop ZakatPane.kt
- Confidence: VERIFIED 15 Dec 2026 (figure test). The app's own figure: it states no ruling (D15-09; K701-K703 stay flagged for a qualified Hanafi scholar)

### F91 Khata Report: entries, parties, gave and got over a window
- Function: `data/KhataDao.kt::entriesInRangeTotals`, `data/KhataDao.kt::entriesInRange`, `data/KhataDao.kt::entriesInRangeNewest`, `app/src/main/java/com/innovation313/roshankhata/LedgerReportActivity.kt::LedgerReportActivity`, `desktop/src/main/kotlin/com/innovation313/roshankhata/desktop/ReportPane.kt::ReportPane`
- Reads: transactions(partyId,isGiven,amount,timestamp,isDeleted); parties(isDeleted)
- Window: [from, to] on the entry's timestamp, BOTH ends in (the last millisecond of the last day is in); an open side is 0 or Long.MAX_VALUE; a running window (today, this week, this month, all) ends at the moment the report reads, worked out on each read (`MonthWindow.doneUpTo`, D15-25, BC-1410 fixed 16 Dec 2026: 'this month' on the phone and the computer had no end, so an entry dated later this month was in it); the owner's picked days are whole
- Left out: binned entries; binned parties' entries. Nothing else: every kind of live khata row counts, an opening balance, a Qarz-e-Hasna, a sale, a payment, a supplier's bill, goods sent back. So 'gave' is NOT the sales (F07) and 'got' is NOT the money received (F18)
- Rounding: none; SQL sums on the phone, the same rows added in Kotlin on the computer (equal to the paisa)
- Gate: REPORTS (the report); EXPORT for the PDF and the Excel file
- Shown on: Khata Report summary card (entries, parties, I gave, I got, the share bar): app LedgerReportActivity.kt, desktop ReportPane.kt; the PDF data/LedgerReport.kt
- Confidence: VERIFIED 15 Dec 2026 (figure test). Hudhud has no card for these four figures

### F92 Insights: sold so far today, and entries written today
- Function: `data/Insights.kt::Insights.thisMonth`, `data/KhataDao.kt::salesTotalBetween`, `data/KhataDao.kt::entryCountBetween`
- Reads: same rows as F07 for the sold figure; transactions(timestamp,isDeleted); parties(isDeleted) for the count
- Window: from today's local midnight to the moment of reading: sold, received and entries [midnight, now + 1) (BC-1413, 16 Dec 2026; entries and received read [midnight, now) before). An entry dated later today is in neither until its time comes. 'Received today' on the same card is F18
- Left out: as F07 for the sold figure; the count is every live entry of a live party (sales, payments, loans, opening balances and supplier rows alike), so it is not the number of sales
- Rounding: none; plain sums and a count
- Gate: none found (the page); Hudhud REPORTS
- Shown on: Insights page 'Given today' and 'Entries today': app InsightsActivity.kt, desktop InsightsPane.kt
- Confidence: VERIFIED 15 Dec 2026 (figure test). One day rule since 16 Dec 2026 (BC-1361, batch G figures): the assistant's today cards (today's sale and profit, the cashier's own sales, money in, the cashbook, the activity card's entries, the counter cards, returns) read the day so far [midnight, now + 1) through `MonthWindow.today` / `MonthWindow.done`, as this page's sold figure; they read the whole day [midnight, midnight) before, so a sale dated 18:00 was in 'aaj ki sale' at 10:00 and not here. 'Received today' and 'Entries today' read [midnight, now + 1) too since 16 Dec 2026 (BC-1413; they ended at now, so a row stamped at the moment of reading was in the card and not on the page)

### F93 Insights: this month against last month so far (the percent)
- Function: `data/Insights.kt::Insights.thisMonth`, `data/Insights.kt::SaleInsights.changePercent`, `data/Insights.kt::Insights.wholePercent`, `data/AnswerAdvisor.kt::AnswerAdvisor.percentWords`, `data/MonthWindow.kt::MonthWindow.thisMonth`, `data/MonthWindow.kt::MonthWindow.lastMonthSoFar`, `data/HudhudWhyAsk.kt::HudhudWhyAsk.spans`
- Reads: same rows as F07 (sales total) for three windows
- Window: ONE month rule (MonthWindow, D15-19, BC-1300 fixed 16 Dec 2026): this month = the month start up to now [first, now + 1); last month so far = last month from its first moment for as long as this month has run (now + 1 - first), never past the end of last month; no percent when last month so far is nought or less. The page (phone and computer) and the assistant's trend card read the same two spans
- Left out: an entry dated later this month (post-dated) or in a month to come is in no figure of this month until its time comes; no percent when nothing was sold last month so far (it is not shown as 'up forever')
- Rounding: as F07; the percent is rounded to the nearest whole percent, a half away from nought (12.9 reads 13, -12.9 reads -13, 12.5 reads 13): ONE rule, `Insights.wholePercent`, read by the page (phone and computer) and by Hudhud's trend card (BC-1230, owner's decision 15 Dec 2026)
- Gate: none found (the page); Hudhud REPORTS
- Shown on: Insights page 'up / down N% against last month so far': app InsightsActivity.kt, desktop InsightsPane.kt
- Confidence: VERIFIED 15 Dec 2026 (figure test); percent rule unified 15 Dec 2026 (BC-1230); the two legs one rule 16 Dec 2026 (BC-1300, engine batch E side): invented, read on 10 March 2027 at noon, sales of 1,500.25, 249.75 and 10.10 so far, 2,000.00 dated 20 March: page and trend card both 1,760.10 against 1,030.30, +71% (the page said 3,780.30 and 278% before). The month's profit beside it and every other this-month card of what was done read the same month since 16 Dec 2026 (BC-1360, batch G figures). See D15

### F94 Insights: the twelve months of sales (the bars)
- Function: `data/Insights.kt::Insights.thisMonth`, `data/KhataDao.kt::salesTotalBetween`, `data/MonthWindow.kt::MonthWindow.thisMonth`
- Reads: same rows as F07, twelve windows
- Window: the twelve calendar months ending with the month in progress, oldest first; each [first, first of next); the month in progress is this month so far [first, now + 1) (MonthWindow, D15-19, BC-1300 fixed 16 Dec 2026), so its bar is the page's month figure
- Left out: as F07: binned entries and parties, Qarz-e-Hasna, opening balances, supplier rows, voided tickets
- Rounding: none; one sales sum per month
- Gate: none found (the page); Hudhud has no card for the bars (its month cards are F07)
- Shown on: Insights page bar chart: app InsightsActivity.kt, desktop InsightsPane.kt
- Confidence: VERIFIED 15 Dec 2026 (figure test); the bar of the month in progress the month so far since 16 Dec 2026 (BC-1300). SaleInsights' doc corrected: the month in progress is last

<!-- F95-F108: Marhala 5B batch B7 (15 Dec 2026), domains I, J, M, N, O (staff, loyalty, settings, backup, bin, audit). Written from the schema and the screens. -->
### F95 Staff list: how many people, and each one's role, phone and salary
- Function: `data/AnswerRecordFacts.kt::AnswerRecordFacts.staffPerson`, `data/KhataDao.kt::staffCardsOnce`, `data/KhataDao.kt::observeStaff`, `desktop/src/main/kotlin/com/innovation313/roshankhata/desktop/StaffPane.kt::StaffPane`
- Reads: staff(name,role,phone,monthlySalary,isActive,createdAt)
- Window: now (the list as it stands)
- Left out: a removed person (isActive = 0) is off the list and the count unless he is named. The PIN's hash and salt are never selected: the reader behind the card is a narrow query that has no such column (audit T25). The card lists the first six names; the count is everyone on the list
- Rounding: none in the count; the salary is printed by Format.money
- Gate: STAFF (owner only: a manager and a cashier are told 'only the owner can see this', with no figure, no name and no secret)
- Shown on: Staff screen list: app StaffActivity.kt, desktop StaffPane.kt
- Confidence: VERIFIED 15 Dec 2026 (figure test). The card lists people in id order, the screen by name (not changed)

### F96 Staff: one person's month (earned after days away, advances, salary paid, still to pay)
- Function: `data/AnswerRecordFacts.kt::AnswerRecordFacts.staffPay`, `data/Staff.kt::Payroll.month`, `data/Staff.kt::Payroll.monthRange`, `data/KhataDao.kt::observeAttendanceBetween`, `data/KhataDao.kt::observeStaffPaymentsBetween`
- Reads: staff(name,monthlySalary,isActive); staff_attendance(staffId,status,day); staff_payments(staffId,amount,kind,timestamp,isDeleted)
- Window: the calendar month [first, first of next): this month, or last month when asked (Payroll.monthRange)
- Left out: deleted payments; marks and payments of other months; a day with no mark is a day present. Earned = salary x (days in month - absent - half of the half days) / days in month; paid leave counts as worked. Advances and salary are counted in the month they were handed over, not the month they were for. A removed person named gets 'No staff yet' (not his month: nothing prices a month without a leaving date)
- Rounding: earned rounded to the paisa (Math.round of x100, half up); advances and paid are plain sums; still to pay = earned - advances - paid, below nought is 'overpaid'
- Gate: STAFF (owner only: a manager and a cashier are told 'only the owner can see this', with no figure, no name and no secret)
- Shown on: Staff screen person card (earned / advances / paid / due): app StaffActivity.kt, desktop StaffPane.kt, both through Payroll.month
- Confidence: VERIFIED 15 Dec 2026 (figure test)

### F97 Staff: the month's salaries still to pay, all the staff
- Function: `data/AnswerFacts.kt::AnswerFacts.salaries`, `data/AnswerFacts.kt::AnswerFacts.staffMonth`, `data/Staff.kt::Payroll.month`
- Reads: staff(name,monthlySalary,isActive); staff_attendance(staffId,status,day); staff_payments(staffId,amount,kind,timestamp,isDeleted)
- Window: the calendar month: this month for 'still to pay' (salaries), this or last month for the month's list (staffMonth)
- Left out: 'still to pay' adds only the people owed more than half a coin: an overpaid person is a row and adds nothing, nobody owed is said so with no figure of nought; the month's list shows everyone, owed or not. A removed person is counted in one line ('N removed people had marks or payments'), never priced (the app keeps no leaving date)
- Rounding: each person's month by F96; the total is a plain sum of the amounts owed
- Gate: STAFF (owner only: a manager and a cashier are told 'only the owner can see this', with no figure, no name and no secret)
- Shown on: no single screen total: the sum of the due figures on the Staff screen's person cards (app StaffActivity.kt, desktop StaffPane.kt)
- Confidence: VERIFIED 15 Dec 2026 (figure test)

### F98 Staff: what was paid to the staff over a span (advances and salary)
- Function: `data/AnswerRecordFacts.kt::AnswerRecordFacts.staffPaid`, `data/KhataDao.kt::observeStaffPaymentsBetween`, `data/Staff.kt::Payroll.month`
- Reads: staff_payments(staffId,amount,kind,timestamp,isDeleted,note); staff(name)
- Window: [from, to) on the payment's own time (Hudhud.span); this month when no span is said
- Left out: deleted payments. A removed person's payments are counted (the card sums every live payment of the span; the Staff screen's person cards list active people only: D16). The day book and the drawer count every live staff payment the same way
- Rounding: none; a plain sum, advances and salary shown apart
- Gate: STAFF (owner only: a manager and a cashier are told 'only the owner can see this', with no figure, no name and no secret)
- Shown on: Staff screen payments list: app StaffActivity.kt, desktop StaffPane.kt; the day book's staff rows (F26)
- Confidence: VERIFIED 15 Dec 2026 (figure test). See D16

### F99 Staff: who was away over a span (absent, half day, paid leave)
- Function: `data/AnswerRecordFacts.kt::AnswerRecordFacts.attendance`, `data/KhataDao.kt::observeAttendanceBetween`, `data/AnswerFacts.kt::AnswerFacts.leaves`
- Reads: staff_attendance(staffId,status,day); staff(name,isActive)
- Window: [from, to) on the marked day (the local midnight Payroll.dayOf); today when no span is said
- Left out: a day with no mark is a day present (present = people on the list - absent - half - leave); a removed person is not in the count and a named removed person gets 'No staff yet' (leaves() handles him for the leave question); one person's marked days are listed newest first
- Rounding: none; counts of marks
- Gate: STAFF (owner only: a manager and a cashier are told 'only the owner can see this', with no figure, no name and no secret)
- Shown on: Staff screen attendance marks: app StaffActivity.kt, desktop StaffPane.kt
- Confidence: VERIFIED 15 Dec 2026 (figure test)

### F100 Shifts: the shifts opened over a span, who, hours, counted against the books, the difference
- Function: `data/AnswerCounterFacts.kt::AnswerCounterFacts.shifts`, `data/KhataDao.kt::shiftsBetween`, `data/Shift.kt::ShiftMath.hours`
- Reads: shifts(user,openedAt,closedAt,openingFloat,counted,expected,note)
- Window: shifts OPENED in [from, to) (Hudhud.span; this week when none is said): one opened in the last millisecond of yesterday is yesterday's
- Left out: an open shift has no count and no difference ('still open'); the owner's own shift has no writer name and is shown as the owner; 'short' lists only closed shifts whose difference is not nought, the biggest first; the card lists the first five rows, the figure is the whole count
- Rounding: the difference is the closed shift's counted - expected, kept at the close (F48); hours = closed - opened
- Gate: REPORTS (the owner and a manager; a cashier is told only the owner or a manager can see this, with no figure and no name)
- Shown on: Shift screen list: app ShiftActivity.kt
- Confidence: VERIFIED 15 Dec 2026 (figure test)

### F101 Loyalty: one customer's points left, and what he earned and spent over a span
- Function: `data/AnswerCounterFacts.kt::AnswerCounterFacts.loyalty`, `data/KhataDao.kt::loyaltyBalance`, `data/KhataDao.kt::pointMovesOfPartyBetween`, `data/KhataDao.kt::livePartyName`, `data/LoyaltyTally.kt::LoyaltyTally.ofOne`
- Reads: loyalty(partyId,saleId,points,timestamp,note,isDeleted); sale_returns(saleId,returnNumber); sales(saleNumber,status,partyId); parties(name,isDeleted)
- Window: points left = every live row of his, whatever the span; earned and spent over [from, to) (the whole book when no span is said)
- Left out: deleted rows (a voided ticket takes its earned and spent rows back). A return's rows are told apart (BC-1271, fixed 15 Dec 2026, batch F1): the earned points it takes back are 'Taken back by returns', the spent points it gives back 'Given back by returns' (each line only when not nought), never 'Spent' or 'Earned'; a return's row is one whose note is the number of a return of the same ticket. A void's floor row (no ticket, points added, its note the number of a voided ticket of his: the row that keeps him from going below nought when a ticket whose points he spent is voided) is told as 'Kept from going below zero by a voided bill', never as earned (BC-1321, fixed 15 Dec 2026, batch F2). His rows are read by his id over the span, every one of them (BC-1320, fixed 15 Dec 2026, batch F2; before, at most 5,000 rows of the whole shop were read in no order and his kept). A customer in the Recycle Bin is not named: the card says nothing for him (BC-1270, fixed 15 Dec 2026, batch F2). A merged book's rows bear the numbers their ticket and return have HERE (BC-1331, fixed 16 Dec 2026, batch F3: a renumbered ticket's or return's rows kept the old number, so they were misread and a void of the merged return gave nothing back)
- Rounding: points to two places (LineMath.round per row); the parts are exact decimal sums (LoyaltyTally.sum), and earned - spent - taken back + given back + kept by a void is his balance for the whole book; shown by Format.qty (two places unless whole). Example: earned 20.00 on A, all 20 spent on B (earning 2.00), A voided: earned 2.00, spent 20.00, kept 18.00, left 0.00
- Gate: REPORTS (the owner and a manager; a cashier is told only the owner or a manager can see this, with no figure and no name)
- Shown on: counter screen's points line for a customer (the balance): app and desktop counter, through KhataDao.loyaltyBalance; the ticket's receipt (used and earned, its own rows only: Loyalty.onReceipt through KhataDao.ownLoyaltyOfSale, phone CounterSaleActivity and computer CounterSalePane); no screen lists earned and spent over a span
- Confidence: VERIFIED 15 Dec 2026 (figure test); BC-1271 fixed the same day (batch F1); BC-1320, BC-1321 and BC-1270 fixed in batch F2; BC-1331 (merge) fixed in batch F3. See D17

### F102 Loyalty: who earned the most points over a span
- Function: `data/AnswerCounterFacts.kt::AnswerCounterFacts.loyalty`, `data/KhataDao.kt::pointMovesBetween`, `data/KhataDao.kt::livePartyName`, `data/LoyaltyTally.kt::LoyaltyTally.of`
- Reads: loyalty(partyId,saleId,points,timestamp,note,isDeleted); sale_returns(saleId,returnNumber); sales(saleNumber,status,partyId); parties(name,isDeleted)
- Window: [from, to) on the row's time; this month when no span is said
- Left out: deleted rows. More than 5,000 rows in the span is said as 'too many' rather than a partial ranking. A return's rows are not earned or spent: they are told as taken back and given back, on the card and on each row (BC-1271, fixed 15 Dec 2026, batch F1). A customer in the Recycle Bin is in no row and no figure and is named nowhere (BC-1270, fixed 15 Dec 2026, batch F2; such rows arise only from live sync or a merge, because a customer with posted tickets cannot be binned). A void's floor row is told as kept from going below zero by a voided bill, on the card and on his row, never as earned (BC-1321, fixed 15 Dec 2026, batch F2)
- Rounding: points to two places, exact decimal sums (LoyaltyTally.sum); the rows are the earned total, most first, the line beside each is what he spent and what returns took back or gave back and what a void kept
- Gate: REPORTS (the owner and a manager; a cashier is told only the owner or a manager can see this, with no figure and no name)
- Shown on: no screen ranks the points; each customer's balance is F101
- Confidence: VERIFIED 15 Dec 2026 (figure test); BC-1271 fixed the same day (batch F1); BC-1270 and BC-1321 fixed in batch F2. See D17

### F103 Schemes: what was bought towards a company scheme and the slab reached
- Function: `data/AnswerFacts.kt::AnswerFacts.schemeAnswer`, `data/KhataDao.kt::schemePurchased`, `data/Scheme.kt::SchemeMath.progress`, `data/Scheme.kt::SchemeMath.status`, `data/Scheme.kt::SchemeMath.slabs`
- Reads: schemes(name,partyId,company,startDate,endDate,measure,unit,target1,target2,target3,reward1,reward2,reward3,rewardKind,claimedAmount,claimedAt,isDeleted); supplier_bills(partyId,billDate,isDeleted); bill_items(billId,productId,quantity,rate,unit,isDeleted); products(company)
- Window: the scheme's own days [startDate, endDate], BOTH ends in
- Left out: deleted bills and deleted lines; goods of another company; a line with no rate adds nothing by value. A binned supplier's goods ARE counted (the owner's rule M45: binning a supplier does not undo the goods that came). By value: quantity x rate; by quantity: the units of the scheme's unit
- Rounding: none in the sum; the reward is the slab's percent of the value (SchemeMath) or the slab's amount
- Gate: REPORTS for targets, rewards, progress and claims; the names, the dates and the running count are told to everyone
- Shown on: Schemes screen: app SchemesActivity.kt, desktop SchemesPane.kt
- Confidence: VERIFIED 15 Dec 2026 (figure test)

### F104 Shop profile card: the shop's name, address, phone, currency, trade, and the private lines by role
- Function: `data/AnswerFacts.kt::AnswerFacts.shop`
- Reads: the Business Profile fields (not a table): name, Urdu name, address, phone, currency, trade, email, tax number, country, bank, terms, the Other shop's words, photo on statement, seal, payment on reminder, ask to share
- Window: now (the profile as it stands)
- Left out: for a manager and a cashier: the email, the tax number, the country and the bank are refused ('only the owner can see this'), and the whole-profile card leaves out those lines, the terms, the Other shop's words and the four settings, so no private number is in a line or among the secrets. The receipt header and the logo design are not members of the profile the card reads and are never told
- Rounding: none
- Gate: name, address, phone, currency, trade, the Urdu name: told to everyone (on every receipt and poster); email, tax, country, bank, terms and the four paper settings: SETTINGS (owner only)
- Shown on: Business Profile screen: app BusinessSettingsActivity.kt
- Confidence: VERIFIED 15 Dec 2026 (figure test). book_settings (the PIN hash, access keys) is never read by any card (swept with invented markers, every role)

### F105 Backup: the state of the last copy as the bell judges it
- Function: `data/AnswerBook.kt::AnswerBook.backup`, `data/AnswerBook.kt::AnswerBook.answer`, `data/AnswerGate.kt::AnswerGate.backup`, `data/AnswerFacts.kt::AnswerFacts.book`
- Reads: no table: the times of the last copy, of another phone's copy and of a failed copy are kept on the device, not in the book
- Window: now. The order is: another phone's copy later than the last good one; a failed copy later than the last good one; no copy yet; seven whole days or more since the last copy ('N days ago', the days cut down); otherwise the last copy's day
- Left out: a failed or another phone's copy at the very moment of the last good copy is not later and is not said; an empty book is still told 'No backup yet' (the bell waits for a first customer)
- Rounding: whole days cut down ((now - last) / one day, 6 days 23 hours is 6)
- Gate: BACKUP (the owner only, as the Backup screen: Access.OWNER_ONLY; D18, decided 13 Dec 2026, built 15 Dec 2026, batch F1). A manager and a cashier are told 'only the owner can see this', with no day and no state of a copy; the book card leaves its last-backup line out for them and no chip offers them the question. Home's bell is not a card and still shows the line to all. The seal note below it is owner only (F106)
- Shown on: Backup screen and Home's bell: app BackupActivity.kt, HomeAlerts
- Confidence: VERIFIED 15 Dec 2026 (figure test); owner only from 15 Dec 2026 (batch F1). See D18

### F106 Book seal: the newest seal's day and how many entries it sealed
- Function: `data/AnswerBook.kt::AnswerBook.sealNote`, `data/KhataDao.kt::latestSealHead`, `data/BookSeals.kt::SealStamp`
- Reads: book_seals(sealedAt,leafCount)
- Window: the newest seal (by id), whatever its day
- Left out: said only to the owner, and only when the book has a seal; it says what was written and when, never that anything is proved. The seal's signed tokens, its digests and its leaves are not on the card (swept with invented markers) and are not read: latestSealHead selects sealedAt and leafCount only into a SealStamp (BC-1274, fixed 15 Dec 2026, batch F1); sealing reads the whole head as latestSealHeadWithTokens
- Rounding: none; a count
- Gate: SETTINGS (owner only), as the Backup screen the seal hangs off
- Shown on: Seals screen: app SealsActivity.kt
- Confidence: VERIFIED 15 Dec 2026 (figure test)

### F107 Recycle Bin: what the bin holds, per kind, and what a binned account is worth
- Function: `data/KhataDao.kt::observeDeletedParties`, `data/KhataDao.kt::observeDeletedEntries`, `data/KhataDao.kt::observeDeletedCash`, `data/KhataDao.kt::observeDeletedCheques`, `data/KhataDao.kt::observeDeletedBills`, `data/KhataDao.kt::observeDeletedInvoices`, `data/KhataDao.kt::observeDeletedSchemes`, `data/KhataDao.kt::binnedPartyBalance`, `data/KhataDao.kt::binnedPartyEntryCount`, `data/KhataDao.kt::restoreFromBin`, `app/src/main/java/com/innovation313/roshankhata/RecycleBinActivity.kt::RecycleBinActivity`
- Reads: parties(name,isDeleted,deletedAt); transactions(partyId,amount,isGiven,isDeleted,deletedAt); sales(status,ledgerEntryId); sale_payments(saleId,ledgerEntryId); sale_returns(status,ledgerEntryId,refundEntryId); cashbook(isDeleted); cheques(partyId,isDeleted); supplier_bills(partyId,isDeleted); invoices(isDeleted); schemes(isDeleted)
- Window: now (everything in the bin; the 30-day purge is not a figure)
- Left out: customers' entries swept down with him (listed with him, not apart); a bill's own 'I owe them' row; the cheques and bills of a binned customer (they come back with him); a document that is not open or accepted cannot be binned. A scheme keeps no deletion day and never ages out. A binned account's worth and count are the entries a restore puts back on his page: the live ones, and the ones with his own deletedAt that the restore's three guards let back (a voided ticket's, payment's or return's row stays out); an entry deleted on its own before he was binned is not his worth (BC-1273, fixed 15 Dec 2026, batch F1)
- Rounding: none; counts and a plain sum
- Gate: EDIT_BOOK (the bin screen's own gate); no Hudhud card reads the bin (written, not built)
- Shown on: Recycle Bin screen: app RecycleBinActivity.kt (list and delete-forever question), desktop Main.kt bin pane (list and delete-forever question) and BinKinds.kt; both read KhataDao.binnedPartyBalance and binnedPartyEntryCount
- Confidence: VERIFIED 15 Dec 2026 (figure test); BC-1273 fixed the same day (batch F1). See D19

### F108 Audit: what the activity card counts from the log (edited, deleted, voided, by whom)
- Function: `data/AnswerFacts.kt::AnswerFacts.activity`, `data/AnswerRecordFacts.kt::AnswerRecordFacts.auditRows`, `data/KhataDao.kt::auditActionCountsBetween`, `data/KhataDao.kt::auditUsersBetween`, `data/KhataDao.kt::auditLinesBetween`, `data/KhataDao.kt::observeAudit`, `data/AuditChain.kt::AuditChain.verifyAll`
- Reads: audit_log(timestamp,user,action,refTable,refId,detail)
- Window: [from, to) on the row's time (one day for today and yesterday), counted in SQL over the whole span (BC-1272, fixed 15 Dec 2026, batch F1: it read the newest 5,000 rows only)
- Left out: sign-in, sign-out and PIN-wait rows are in no list; the card lists the five newest others of the span. Edited = entry edited, cash edited, price changed, stock adjusted; Deleted = entry, cash and customer deleted; Voided = sale and return voided. By = everyone who wrote a row of the span, the latest first. The Audit screen keeps its own list of the newest 500 rows
- Rounding: none; counts. The seal on each row (the hash) is never on a card and the card's rows are read without it (auditLinesBetween, BC-1274); the chain is verified by AuditChain.verifyAll
- Gate: REPORTS (the owner and a manager; a cashier is told only the owner or a manager can see this, with no figure and no name)
- Shown on: Audit screen: app AuditActivity.kt
- Confidence: VERIFIED 15 Dec 2026 (figure test); BC-1272 and BC-1274 fixed the same day (batch F1). See D20

<!-- F109-F125: Marhala 5B batch B8 (15 Dec 2026), domains E, K, Q (returns, invoices, trade-wise seasons). Written from the schema and the screens. -->

### F109 Returns: how many came back over a span, what they were worth and what was refunded
- Function: `data/AnswerFacts.kt::AnswerFacts.returns`, `data/KhataDao.kt::countedReturnsBetween`, `data/KhataDao.kt::returnsBetween`
- Reads: sale_returns(timestamp,status,total,refundAmount,partyId,isDeleted); parties(isDeleted)
- Window: [from, to) on the return's own time (today when no span is said); a return at the first moment of the day is in, one at the last millisecond of the day before is out
- Left out: A voided return (status not done) is in no count and no sum. A binned customer's live return is counted by no card (BC-1041, the same sync race as for tickets); a walk-in's return always counts. The counter's own list (returnsBetween) stays whole so a binned customer's return can still be opened. The card lists the newest five
- Rounding: none: the card adds the total stored on each return and the refund stored on each return; the amounts are rounded once, when the return was posted (F110)
- Gate: REPORTS for the worth, the refunded sum and the row amounts (the owner and a manager); a cashier is told only how many returns and the rows without amounts
- Shown on: Counter's returns list: app CounterSaleActivity.kt, desktop RecordsPanes.kt
- Confidence: VERIFIED 15 Dec 2026 (figure test)

### F110 A return's credit: what one returned unit was paid for, and the return's total
- Function: `data/SaleReturn.kt::ReturnMath.paidRate`, `data/SaleReturn.kt::ReturnMath.totalFor`, `data/SaleReturn.kt::ReturnMath.check`
- Reads: sale_return_items(quantity,rate,saleItemId); sale_items(rate,quantity,taxRate,taxIncluded); sales(subtotal,discountAmount,taxPercent,roundOff)
- Window: the return's day; the ticket it came from
- Left out: A line with no ticket line (no receipt) is not held to any figure. Quantity above what is left of the sold line is refused (over-sold). A return that brings back the last of the ticket credits exactly what is left of it, so the parts add up to the ticket
- Rounding: the paid rate is worked unrounded (the line's own discount, then the ticket's discount, then the line's own tax or the ticket's tax, plus the round-off in the line's share of the ticket); each return's total is rounded once to the shop's coin (LineMath.round); the return that brings back the last of the ticket takes the remainder. Example: a ticket of 3 x 100.00 less 20.00: one bag back credits 93.33, the other two bags 186.67, together 280.00 = the ticket's worth
- Gate: none in the figure; the refund checks use the half-coin zero test (D4)
- Shown on: Return form, credit note and receipt, both platforms
- Confidence: VERIFIED 15 Dec 2026 (figure test). Also proves F46

### F111 A return's effect on the customer's balance and on the cash
- Function: `data/KhataDao.kt::postReturn`, `data/KhataDao.kt::voidReturn`, `data/ReturnReceiptText.kt::ReturnReceiptText.lines`, `data/ReturnReceiptText.kt::ReturnReceiptText.cashOut`
- Reads: sale_returns(refundMethod,refundAmount,total,ledgerEntryId,refundEntryId); transactions(partyId,amount,isGiven); cashbook(amount,category)
- Window: the moment the return is posted (and the moment it is voided)
- Left out: Credited to the account = total less the refund paid out; a refund in cash or by a method writes one cashbook row (category RETURN) for exactly the refund amount; a walk-in must be refunded in full. Voiding the return takes both rows back
- Rounding: none: the two rows hold the stored amounts. Example: Shazia owed 250.25 and returns goods worth 250.25 on account: her balance is 0.00 and the cashbook has no row; refunded in cash instead: the cashbook has one row of 250.25
- Gate: the return's own gate on the form (sales and returns); no card reads this figure on its own
- Shown on: Customer balance (Home, khata), Cashbook, the return's slip
- Confidence: VERIFIED 15 Dec 2026 (figure test)

### F112 Goods that came back: quantity and worth per product
- Function: `data/AnswerCounterFacts.kt::AnswerCounterFacts.returnGoods`, `data/KhataDao.kt::returnedGoodsBetween`, `data/ReturnTallies.kt::ReturnTallies.goods`, `data/SaleReturn.kt::ReturnGoodsLine.priced`
- Reads: sale_returns(id,timestamp,status,partyId,total); sale_return_items(returnId,lineNo,itemName,quantity,unit,rate,isDeleted)
- Window: [from, to) on the return's time; read newest return first (its lines in their order) up to 3,000 lines, and the card says so when there are more
- Left out: A voided return's lines and a binned customer's return lines are left out; a deleted line is left out
- Rounding: each line is worth its own total (quantity x the paid rate stored on it, rounded to the shop's coin, SaleMath.lineTotal as the return's own rule) and the last line of a return (by its place) takes what is left of the return's total, so the lines of every return add to its total and the goods card to the returns card (BC-1312, fixed 15 Dec 2026, batch F2). Example: two single-bag returns of a 3 x 100.00 less 20.00 ticket: 93.33 + 93.33 = 186.66 on both cards (the goods card said 186.67); the last bag 93.34, three bags 280.00
- Gate: REPORTS (the owner and a manager); a cashier is told it is not for their role, with no figure
- Shown on: no screen: Hudhud's goods-returned card only
- Confidence: VERIFIED 15 Dec 2026 (figure test); BC-1312 fixed in batch F2. See D21

### F113 Why goods came back, and how they were paid back
- Function: `data/AnswerCounterFacts.kt::AnswerCounterFacts.returnReasons`, `data/AnswerCounterFacts.kt::AnswerCounterFacts.returnWays`, `data/KhataDao.kt::returnReasonsBetween`, `data/KhataDao.kt::returnWaysBetween`, `data/KhataDao.kt::returnsWhyBetween`, `data/ReturnTallies.kt::ReturnTallies.reasons`
- Reads: sale_returns(reason,refundMethod,total,refundAmount,timestamp,status)
- Window: [from, to) on the return's time; every return of the span, counted in SQL (no row limit); the rows listed are the newest five
- Left out: Voided returns and a binned customer's returns are left out (a walk-in's are kept). The counts and sums are SQL counts over the whole span (BC-1313, fixed 15 Dec 2026, batch F2; before, the newest 500 returns only and the card did not say so)
- Rounding: none; counts and the stored amounts. A reason is counted as the cashier wrote it, trimmed; spellings that differ only in case or spaces are one reason, the newest spelling shown (ReturnTallies.reasons, held equal to the old one-by-one tally by ReturnTalliesTest). Example: 501 returns of 1.00 in a span: 501 and 501.00 (was 500 and 500.00)
- Gate: REPORTS for the amounts of the ways; the counts of the reasons are open to a cashier as a count
- Shown on: no screen: Hudhud's returns reasons and ways cards only
- Confidence: VERIFIED 15 Dec 2026 (figure test); BC-1313 fixed in batch F2. See D22

### F114 Voided bills and returns: how many and what they were worth
- Function: `data/AnswerCounterFacts.kt::AnswerCounterFacts.voided`, `data/KhataDao.kt::voidedSalesCount`, `data/KhataDao.kt::voidedReturnsCount`, `data/KhataDao.kt::voidedReturnsBetween`, `data/KhataDao.kt::voidedSalesBetween`
- Reads: sale_returns(status,total,timestamp); sales(status,grandTotal,timestamp)
- Window: [from, to) on the document's own time (the moment it was voided); every voided document of the span counted in SQL (no row limit); the rows listed are the newest five
- Left out: Only voided documents; a binned customer's voided ticket or return is left out, a walk-in's kept. Counted over the whole span (BC-1313, fixed 15 Dec 2026, batch F2; before, the newest 200 of each kind)
- Rounding: none; counts and stored totals
- Gate: REPORTS for the worth and the rows (the owner and a manager); a cashier is told the count only
- Shown on: no screen: Hudhud's voided card; the Z report counts them in its own way
- Confidence: VERIFIED 15 Dec 2026 (figure test); BC-1313 fixed in batch F2

### F115 A document's total as the list shows it, against the total on the paper
- Function: `data/KhataDao.kt::observeDocPage`, `data/KhataDao.kt::observeInvoicesFrom`, `data/KhataDao.kt::observeInvoices`, `data/Invoice.kt::InvoiceWithLines.summary`, `data/Invoice.kt::InvoiceMath.totals`, `data/Invoice.kt::InvoiceMath.subtotalOf`
- Reads: invoices(discountPercent,discountAmount,taxPercent,additionalChargeAmount,isDeleted); invoice_items(quantity,rate,isDeleted)
- Window: the document; the lists read the newest documents of their page, each with its lines
- Left out: A deleted line is left out (a relation brings the binned lines of earlier edits; the row keeps the live ones, as the paper does)
- Rounding: ONE rule (BC-1310, fixed 15 Dec 2026, batch F2): every list reads each document with its lines and makes its row by InvoiceMath.totals, the editor's, the PDF's and the due card's own arithmetic, each step rounded to the shop's coin; the lines' sum is added as decimals so it does not hang on the order the lines are read in. Example: 84.25 with 18% tax: 99.42 on the paper and on the list (the old list SQL gave 99.41499999999999 and showed 99.41); 3 x 100.00 less 7.5% with 17% tax: 324.68 (was 324.67); 3 x 19.99 less 5% with 18% and 150.00 freight: 217.22 (was 217.23)
- Gate: none: the list is open to any signed-in role, as the Documents screen
- Shown on: Documents list, both platforms; the paper: invoice form and PDF
- Confidence: VERIFIED 15 Dec 2026 (figure test). Also proves F43. BC-1310 fixed in batch F2. See D23

### F116 Invoices made over a span: how many and what they add up to
- Function: `data/AnswerFacts.kt::AnswerFacts.count`, `data/KhataDao.kt::observeInvoicesFrom`, `data/KhataDao.kt::observeDocCount`, `data/Invoice.kt::InvoiceSummary.isInvoiceMade`, `data/Invoice.kt::InvoiceSummary.moneyOf`, `data/MonthWindow.kt::MonthWindow.done`
- Reads: invoices(invoiceDate,kind,status,isDeleted); invoice_items(quantity,rate)
- Window: [from, to) on the invoice's date; this month is the month start up to now (MonthWindow, D15-19, BC-1302 fixed 16 Dec 2026), the computer page's window; invoices made only: kind INVOICE and not cancelled (a quotation, order or challan is not an invoice)
- Left out: A deleted document is left out. A cancelled invoice is counted nowhere a count or total of invoices is shown (BC-1311, fixed 15 Dec 2026, batch F2): not in the card's count, its total, its rows or its 'all N', as the due card and the computer page's 'this month'. The list itself still shows it, marked cancelled. Example: Ali 2,000.00 and Noor 5,000.50 (cancelled): 1 invoice, 2,000.00 (was 2 and 7,000.50)
- Rounding: the sum of the list's own per-invoice totals, each InvoiceMath's (F115), added as decimals (InvoiceSummary.moneyOf, the computer page's own sum), shown by Format.money; whole sums print without decimals
- Gate: REPORTS for the sum (the owner and a manager); a cashier is told only how many invoices
- Shown on: Documents list: app InvoicesActivity.kt, desktop RecordsPanes.kt
- Confidence: VERIFIED 15 Dec 2026 (figure test); BC-1310 and BC-1311 fixed in batch F2; this month the month so far since 16 Dec 2026 (BC-1302). See D23, D24, D26

### F117 Invoices with money due: how many and how much is still to be received
- Function: `data/AnswerFacts.kt::AnswerFacts.invoicesDue`, `data/KhataDao.kt::invoicesWithPaymentOnce`
- Reads: invoices(receivedAmount,dueDate,status,kind,isDeleted); invoice_items(quantity,rate)
- Window: now (every open invoice, whatever its date); 'late' = a due date before today
- Left out: A cancelled invoice and a deleted one are left out. An invoice with no amount received recorded is counted separately as unrecorded, not as fully due. Documents other than invoices are left out
- Rounding: due = InvoiceMath total (rounded, F43) less the amount received; shown by Format.money. The computer's Documents page works the open document's due the same way (its total from the list, now InvoiceMath's, less received, rounded once; BC-1310, batch F2). Example: totals 4,000.00 and 3,500.47 with 3,000.00 and 1,774.00 received: 2 invoices, 2,725.47 due; 99.42 with 99.41 received: 0.01 due on the card and the page
- Gate: REPORTS for the sum (the owner and a manager); a cashier is told only how many are due
- Shown on: Documents list (the unpaid chips), both platforms
- Confidence: VERIFIED 15 Dec 2026 (figure test). See D23

### F118 The last invoice: its customer and total, with the earlier totals beside
- Function: `data/AnswerFacts.kt::AnswerFacts.lastInvoice`, `data/KhataDao.kt::observeInvoices`, `data/Invoice.kt::InvoiceSummary.isInvoiceMade`
- Reads: invoices(invoiceDate,customerName,kind,isDeleted); invoice_items(quantity,rate)
- Window: the newest invoice by date then id; the list of earlier ones is the newest few
- Left out: A deleted document is left out; a quotation or order is not an invoice; a cancelled invoice is neither the last invoice nor among the earlier totals (BC-1311, fixed 15 Dec 2026, batch F2). The customer is named only when the asker's question named him
- Rounding: the list's per-invoice total (F115, InvoiceMath since batch F2); shown by Format.money
- Gate: the Documents screen is open to every signed-in role, so the card shows the totals to a cashier too; this is the screen's own rule, not a leak (D25)
- Shown on: Documents list, both platforms
- Confidence: VERIFIED 15 Dec 2026 (figure test); BC-1310 and BC-1311 fixed in batch F2. See D23, D25

### F119 Documents page: how many of each kind, and this month's invoice money
- Function: `data/KhataDao.kt::observeDocCount`, `data/KhataDao.kt::observeDocPage`, `data/KhataDao.kt::observeInvoicesFrom`, `data/Invoice.kt::InvoiceSummary.isInvoiceMade`, `data/Invoice.kt::InvoiceSummary.monthMoney`, `data/MonthWindow.kt::MonthWindow.inThisMonth`
- Reads: invoices(kind,status,isDeleted,invoiceDate)
- Window: the count: every live document that is not cancelled; the money (the computer page): this month so far, the month start up to now (InvoiceSummary.monthMoney, MonthWindow, D15-19, BC-1302 fixed 16 Dec 2026). The phone's Documents page shows no month money
- Left out: A deleted document is in neither. 'All N' counts every kind but leaves a cancelled document out (BC-1311, fixed 15 Dec 2026, batch F2; the list still shows it, marked cancelled); the computer page's 'this month' money leaves a cancelled invoice out by the same rule (InvoiceSummary.isInvoiceMade). An invoice dated after now (later this month, or post-dated into the next) is in no month's money until its day (BC-1302 fixed 16 Dec 2026; was in it with no upper bound, D26)
- Rounding: the sum of the list's totals (F115, InvoiceMath's), added as decimals (InvoiceSummary.moneyOf)
- Gate: none: Documents screen is open to any signed-in role
- Shown on: Documents page: app InvoicesActivity.kt, desktop RecordsPanes.kt
- Confidence: VERIFIED 15 Dec 2026 (figure test); BC-1311 fixed in batch F2; the month window one rule 16 Dec 2026 (BC-1302): invented, on 10 March 2027 at noon, 1,200.50 (4 March) and 333.33 (1 March 00:00) are the month's 1,533.83; 800.00 dated 25 March and 3,000.00 dated 5 April are not (the page said 5,333.83). See D24, D26

### F120 Money received on a document made from another (a sales order's advance reaching its invoice)
- Function: `data/KhataDao.kt::convertDocument`, `data/KhataDao.kt::receivedUpChain`
- Reads: invoices(receivedAmount,sourceDocId,kind,status)
- Window: the moment of the conversion
- Left out: A converted document stays in the list as CONVERTED; only the newest in the chain carries the money. A chain is followed to its start
- Rounding: none: the stored amount is carried as typed. Example: a sales order with 5,500.55 received becomes a challan, then an invoice of 10,001.10: received 5,500.55, balance 4,500.55
- Gate: none: the Documents screen is open to any signed-in role
- Shown on: Document form and list, both platforms
- Confidence: VERIFIED 15 Dec 2026 (figure test)

### F121 Seasons page: which two seasons it shows, where it starts reading, and when each ends
- Function: `data/SeasonBook.kt::SeasonBook.window`, `data/SeasonBook.kt::SeasonBook.seasonStart`, `data/SeasonBook.kt::SeasonBook.harvestEnd`, `data/SeasonBook.kt::SeasonBook.readFrom`, `data/KhataDao.kt::seasonTagStarts`, `data/KhataDao.kt::observeSeasonLinesSince`, `data/KhataDao.kt::observeSeasonCarriedIn`
- Reads: transactions(partyId,amount,isGiven,season,timestamp,isDeleted); parties(isDeleted)
- Window: this season and the one before it; the first moment of a season is 1 October (Rabi) or 1 April (Kharif); the harvest window ends 31 May (Rabi) or 30 November (Kharif); reading starts at the window's first day, or earlier at the first credit tagged to a shown season
- Left out: A binned customer and his entries; a deleted entry; a supplier. Everything before the reading starts reaches the book only as each customer's balance carried in
- Rounding: none; whole days for the median (F64)
- Gate: open to any signed-in role (the Seasons screen is not gated); shown only to an agri shop in Pakistan or India (F124)
- Shown on: Seasons screen: app SeasonsActivity.kt, desktop SeasonsPane.kt
- Confidence: VERIFIED 15 Dec 2026 (figure test)

### F122 Seasons page: who still owes for a season, biggest first
- Function: `data/SeasonBook.kt::SeasonBook.book`, `data/SeasonBook.kt::SeasonBook.PartySeason`, `data/SeasonBook.kt::SeasonBook.summaries`
- Reads: transactions(partyId,amount,isGiven,season,timestamp,isDeleted); parties(name,isDeleted)
- Window: the shown seasons; credit is cleared by the customer's payments oldest season first
- Left out: A customer with nothing left is not on the owing list. An interest-free loan (Qarz-e-Hasna) is not a season's credit (D6). A customer who owes 0.00 after payments is out
- Rounding: none beyond the stored amounts: given, cleared and still-owed sums are added then shown by Format.money
- Gate: open to any signed-in role
- Shown on: Seasons screen: app SeasonsActivity.kt, desktop SeasonsPane.kt
- Confidence: VERIFIED 15 Dec 2026 (figure test)

### F123 The season written on a customer's entry, told by the assistant only in a shop that keeps seasons
- Function: `data/AnswerFacts.kt::AnswerFacts.person`, `data/AnswerEnv.kt::AnswerEnv.seasons`, `data/AnswerEnv.kt::AnswerEnv.seasonName`, `data/SeasonBook.kt::SeasonBook.Season`
- Reads: transactions(season,timestamp); parties(isDeleted)
- Window: the entry's own tag
- Left out: A shop that keeps no seasons (a non-agri shop, or a country without Rabi and Kharif) is never told one; an entry with no tag is told none
- Rounding: none
- Gate: the assistant's own gate: seasons() from the shop's trade and country (F124)
- Shown on: Hudhud customer card, last entry line (computer and phone)
- Confidence: VERIFIED 15 Dec 2026 (figure test)

### F124 Features only a trade shows: crop seasons, spray advice and the inspector's details
- Function: `app/src/main/java/com/innovation313/roshankhata/data/TradeFeatures.kt::TradeFeatures.seasons`, `app/src/main/java/com/innovation313/roshankhata/data/TradeFeatures.kt::TradeFeatures.inspectorReports`, `desktop/src/main/kotlin/com/innovation313/roshankhata/desktop/TradeKit.kt::TradeKit.seasons`, `desktop/src/main/kotlin/com/innovation313/roshankhata/desktop/TradeKit.kt::TradeKit.inspector`, `desktop/src/main/kotlin/com/innovation313/roshankhata/desktop/HudhudPane.kt::HudhudDeskEnv.seasons`, `data/ShopCountry.kt::ShopCountry.seasons`
- Reads: business settings: trade, country (not a table in the ledger)
- Window: now
- Left out: Crop seasons and spray advice belong to the agri shop only; seasons also need a country that farms by Rabi and Kharif (Pakistan and India only); the inspector's details belong to the agri and medical shops. A trade that was never chosen is no trade on the phone, on the computer's screens (BC-1314, fixed 15 Dec 2026, batch F2: TradeKit's gates ask the chosen trade, its words stay agri's as the phone's Trade.current; the register's style is the chosen trade's) and in the computer's assistant (BC-1330, fixed 16 Dec 2026, engine batch E side: HudhudDeskEnv.seasons in HudhudPane.kt asks the chosen trade, no season told on an entry)
- Rounding: none: yes or no
- Gate: settings (the trade is chosen by the owner)
- Shown on: Seasons section, season row on a sale, spray advice, inspector's registers: phone and computer
- Confidence: VERIFIED 15 Dec 2026 (figure test) (the two platforms' gates are held equal by a source test; the screens cannot be called from the shared tests); BC-1314 fixed in batch F2; BC-1330 fixed 16 Dec 2026 (TradeGateSourceTest, its repro no longer ignored). See D27

### F125 The season the assistant ranks over: Rabi or Kharif, from its first day to the end of today
- Function: `data/HudhudRanks.kt::HudhudRanks.season`, `data/SeasonBook.kt::SeasonBook.seasonOf`
- Reads: transactions(timestamp); sales(timestamp)
- Window: from 1 October (Oct-Mar, Rabi) or 1 April (Apr-Sep, Kharif) to the end of today
- Left out: January to March belong to the Rabi that began the October before
- Rounding: none
- Gate: as the card that uses it (best customers over the season)
- Shown on: Hudhud ranking cards (best customers and slowest payers over a season)
- Confidence: VERIFIED 15 Dec 2026 (figure test)

<!-- F126-F131: Marhala 5B batch B9 (16 Dec 2026), domains A, B and D (the customer's account and limit, the counter's day and cashiers, a product's price and cost, the stock's corrections). Written from the schema and the screens. -->

### F126 A customer's account on the assistant's card: his live entries counted by direction with their sums, his last payment and his last entry
- Function: `data/AnswerFacts.kt::AnswerFacts.person`, `data/KhataDao.kt::observeEntriesWithItems`
- Reads: transactions(partyId,amount,isGiven,timestamp,isDeleted)
- Window: all time (the page lists every live entry)
- Left out: entries in the Recycle Bin; a customer who has no payment has no last-payment figure; a supplier's sums are told only with REPORTS (the counts stay)
- Rounding: sums to the coin (the page's own list adds the same rows)
- Gate: a customer's account: everyone who may open his page; a supplier's sums: REPORTS (BC-864)
- Shown on: Customer page entry list (phone and computer); the assistant's customer card (entries, last payment, last entry)
- Confidence: VERIFIED 16 Dec 2026 (figure test)

### F127 A customer's credit limit: the limit, how much of it his balance uses, and the room left (nought when over, with the excess said)
- Function: `data/AnswerFacts.kt::AnswerFacts.limit`, `data/AnswerFacts.kt::AnswerFacts.person`, `data/CreditLimit.kt::CreditLimit.state`, `data/CreditLimit.kt::CreditLimit.usedPercent`
- Reads: parties(creditLimit,isDeleted); transactions(amount,isGiven,isDeleted)
- Window: now (his balance as it stands)
- Left out: a customer with no limit (none, or not more than half a coin: `CreditLimit.of`) has no room figure; a supplier has no limit; a balance owed to the customer (negative) uses 0%
- Rounding: room = limit - balance to the coin; the percent used two decimals half up, in decimals, and 100% only at the limit (99.99 just under, 100.01 just over: `CreditLimit.usedPercent`, BC-1370 fixed 16 Dec 2026); at the limit (within half a coin) is "at", over is more than half a coin past it (`CreditLimit.state`, D28)
- Gate: the limit and balance of a customer: everyone who may open his page
- Shown on: Customer page limit line, party list badge (near, at, over the limit: `CreditLimit.state`), the entry form's limit warning (phone and computer), the counter's PIN (`CounterDraft.creditOver`); the assistant's limit-room and account (limit) cards
- Confidence: VERIFIED 16 Dec 2026 (figure test); BC-1370 fixed and D28 decided 16 Dec 2026 (batch F3)

### F128 What each person sold over a span: the counter's tickets he rang up and the khata sales he wrote, their count and total (no name is the owner's)
- Function: `data/AnswerCounterFacts.kt::AnswerCounterFacts.byCashier`, `data/SalesReport.kt::SalesReport.cashierTotals`, `data/CashierSales.kt::CashierSales.merge`, `data/KhataDao.kt::salesByCashierBetween`, `data/KhataDao.kt::khataSaleRowsBetween`
- Reads: sales(createdBy,grandTotal,status,timestamp,isDeleted,partyId,ledgerEntryId); transactions(createdBy,amount,isGiven,isQarzeHasna,entryKind,timestamp,isDeleted); parties(isCustomer,isDeleted); sale_returns(refundEntryId)
- Window: the span asked (today when none was said); [from, to)
- Left out: voided and held tickets (status is not done); deleted tickets; tickets of a customer in the Recycle Bin; a khata entry a finished ticket stands for (the ticket counts); loans, a return's refund and opening balances (not sales, as Sales today)
- Rounding: each person's sum to the coin once (`Money.round`); a person is his name trimmed (`CashierSales.key`), none or blank is the owner
- Gate: REPORTS (a cashier is told only the owner or a manager can see it, with no figure, row or name)
- Shown on: Sales report by cashier (phone and computer); the assistant's by-cashier card (one rule, `SalesReport.cashierTotals`, BC-1371)
- Confidence: VERIFIED 16 Dec 2026 (figure test); BC-1371 fixed 16 Dec 2026 (batch F3)

### F129 The day's counter money by way of paying, what stayed on account and the day's counter total
- Function: `data/AnswerCounterFacts.kt::AnswerCounterFacts.dayFigures`, `data/ZReport.kt::ZReport.compute`
- Reads: sale_payments(method,amount); sales(grandTotal,paidTotal,status,timestamp,isDeleted)
- Window: the span asked (today when none was said); a span of more than 400 tickets is not added up on the phone
- Left out: voided and held tickets; deleted tickets; refunds (told by their own card); khata payments (they are the khata's cash, F21)
- Rounding: each sum to the coin (LineMath.round once)
- Gate: REPORTS (a cashier is told only the owner or a manager can see it)
- Shown on: Z report (day report) lines; the assistant's pay-ways, on-account, discounts and tax cards
- Confidence: VERIFIED 16 Dec 2026 (figure test)

### F130 A product's price on the card (cash, credit) beside the counter's own rate for it, and its cost on the card beside the one cost rule
- Function: `data/AnswerFacts.kt::AnswerFacts.goods`, `data/CounterDraft.kt::CounterDraft.unitRate`, `data/Inventory.kt::Valuation.compute`
- Reads: products(salePrice,creditPrice,costPrice,defaultUnit); bill_items(rate,quantity,unit,productId)
- Window: now (the product's own columns; the cost is the weighted average of every priced bill line)
- Left out: a product with no price set has no price figure; a credit price alone is shown as the price; the cost is the owner's costPrice before any bill
- Rounding: money to the coin on the card (the counter's line keeps the cost to 6 decimals)
- Gate: price: everyone; cost: REPORTS (a cashier is told only the owner or a manager can see it)
- Shown on: Product list and page (prices), the counter's line rate, the assistant's price and cost cards
- Confidence: VERIFIED 16 Dec 2026 (figure test)

### F131 The stock's own corrections of a span (live rows, newest first) and the newest stock count with its differences
- Function: `data/AnswerCounterFacts.kt::AnswerCounterFacts.stockChanges`, `data/AnswerCounterFacts.kt::AnswerCounterFacts.lastCount`, `data/KhataDao.kt::adjustmentsBetween`, `data/KhataDao.kt::lastCountRows`
- Reads: stock_adjustments(productId,timestamp,quantity,unit,reason,bookQty,countedQty,isDeleted)
- Window: this month when none was said; the newest count is all time (the rows with the newest count timestamp)
- Left out: deleted adjustments; a correction before the span is in no list but is still in the shelf (F31); a product with no difference is no row of the count
- Rounding: quantities to 6 places (Units.roundQty); no money
- Gate: REPORTS (a cashier is told only the owner or a manager can see it)
- Shown on: Products stock history, count result; the assistant's stock-changes and last-count cards
- Confidence: VERIFIED 16 Dec 2026 (figure test)

## Disagreements between two places computing one figure

Line numbers are as read on 24 Nov 2026. Examples use made-up figures. D1-D12 were read against the code again on 25 Nov 2026: each is FIXED (one figure, one rule, with its bug class and test) or BY DESIGN (two figures that answer two questions; the screen says which, or the string it needs is named). D12 stands.

- **D1 Cost of a khata sale (FIXED 25 Nov 2026, BC-279).** Cause found: Insights alone costed a line tagged to a batch at that bill line's rate (100 and 200 purchases: Insights 200, report 150). `Profit.costFor` now calls `Cost.forSale` like every other figure. Older text:  `data/Profit.kt:144-158` (Profit.costFor) takes the average of purchases dated up to the sale; `data/Cost.kt:38-43` via `data/SalesReport.kt:147-157` (KhataSales.costRate) takes the average of all purchases. Example: no cost price, 10 bought at 60 on 1 Oct, 10 at 80 on 15 Nov, sold 1 Nov: Insights cost 60, sales report cost 70. VERIFIED.
- **D2 Sales total against sales report revenue (BY DESIGN, 25 Nov 2026).** `KhataDao.salesTotalBetween` is what the customers were charged: the grand total with tax and round-off (Insights, the 21:00 notice, the Z report's "All sales (counter + khata)", Hudhud). `SoldLine.revenue` is what the shop earned: tax taken off, because that money is the government's (the sales report, P&L). Rs 1,000 plus 18% tax: 1,180 against 1,000; with no tax the two are equal to the coin (ReportsAgreeTest, ReportsAgreeSpreadTest). The sales report's word is "Revenue" beside its own Tax page; the label that would say it outright ("Revenue (without tax)") needs a new string in nine languages, NOT made here (strings.xml was not this task's to touch).
- **D3 Returned line revenue (FIXED 24 Nov 2026, BC-262; the rest 25 Nov 2026, BC-293).** A returned line reverses what its sold line was counted at after the ticket's discount (`ReturnedLines.spread`, the same `SoldLines.spread`). Left after BC-262: a line returned in parts rounded each part alone, so a line of 3 counted at 966.67 came back as 3 x 322.22 = 966.66, and a line of 299.99 as 3 x 100.00 = 300.00. Now `ReturnedLine.backBefore` (how much of the line came back in earlier returns, read by `returnedLinesBetween`/`walkInReturnedLinesBetween` in any window) and `revenue` = the running share through this return less the running share before it, each rounded once: the parts add up to the line to the paisa (322.22, 322.23, 322.22). FormulaDisagreementsTest; ReturnedPartsDesktopTest (Room, CI first).
- **D4 Zero tests (FIXED 24 Nov 2026 for dues by age, BC-263; the rest 25 Nov 2026, BC-294).** Every money zero test in these figures is the money contract, half the shop's coin (`Money.isZero/isPositive/isNegative`, `Money.halfCoin`: 0.005 Rs, 0.0005 KWD, 0.5 Rp): CashFlow's `pos` (was 0.004), the Z report's signs (0.005), the return's refund checks (0.005), the shift's reason test and its screen (0.005), the radar's own copy (`PENNY` now `Money.halfCoin`), the return's refund rows and the CSV import's opening balance in KhataDao (0.005). A dinar plan with 0.004 left is coming in; a dinar refund 0.004 over is refused; a rupiah 0.3 is nothing. FormulaDisagreementsTest. Literals still in files outside this task (SaleReceiptText, CounterDraft, Access, SupplierRates, ReminderLadder, CustomerPage, AnswerFacts, AnswerRecordFacts, CounterSaleScreen, Sale.kt's own `tolerance` which already is half a coin, KhataDao `sameDayTwin` SQL and two ticket checks): the same class, listed for the next round.
- **D5 Medians (FIXED 24 Nov 2026, BC-264; Seasons 25 Nov 2026, BC-295).** One rule, `Median.of`: the middle one, or the middle two half up, in whole days. The Radar and Follow-up already called it; the Seasons summary had a third copy, the integer mean of the middle two, which cut 3 and 4 (3.5) to 3. Half up is chosen because the figure is whole days and a day that drifts early says a customer pays sooner than he does; it is also what the owner already sees on the Radar. MedianTest, FormulaDisagreementsTest.
- **D6 Qarz-e-Hasna (BY DESIGN, M34).** The Radar's balance leaves an interest-free loan out (a loan is not credit to chase); the party balance, Aging and Home include it (it is owed). The Radar shows no balance figure, only how a customer pays and when, so no screen shows the two numbers side by side. A Rs 5,000 loan-only customer: Home to-get 5,000, no Radar reading. VERIFIED.
- **D7 Binned parties (FIXED 24 Nov 2026, BC-265; rule changed 14 Dec 2026, BC-981).** `topCustomersBetween` reads exactly `salesTotalBetween`'s rows, and both ask the party's own bin flag (`p.isDeleted = 0`). BC-265 had left the flag out on the ground that binning a customer bins his entries (`softDeleteEntriesOfParty`); live sync breaks that (an entry written on the other device before the bin arrived stays live), so every money figure read across the book now asks the flag, as the balances, the day book and the whole-ledger report always did: sales, sales count, first sale, top products and customers, profit's sale lines, money received and its split, the sales report's khata rows, the sales register, 'Not selling', given/received/entry counts, the drawer's and a cashier's khata cash. On a book where the bin cascaded nothing changes. Stock sums still keep a binned party's goods (D11, M45). The counter's own tables ask it too (BC-1041, 14 Dec 2026): a binned customer's live ticket or return (the same sync race) is counted by no figure over `sales` / `sale_returns` (the Z report through `countedSalesBetween` / `countedReturnsBetween`, the sales report's ticket lines, voids, returns, round-off, the cashiers' figures and the shift's drawer), with `partyId IS NULL OR` so a walk-in always counts; the counter's ticket LIST (`salesBetween`, `returnsBetween`) stays whole, so his ticket can still be opened or voided. TopCustomersRuleTest, BinnedPartyFiguresRuleTest, TopCustomersAgreeDesktopTest, BinnedPartyFiguresDesktopTest, BinnedPartyLiveSyncTest. BinnedPartyTicketsDesktopTest. The supplier bills too (BC-1141, 15 Dec 2026): binning a supplier never bins his bills, so the purchase register, the day book's cash bills and the drawer's cash bills now ask the NULL-safe clause, as the Bills screen always joined the live parties; stock, batches, expiry, cost and scheme purchases keep his goods (M45). AnswerFiguresPurchaseTest. VERIFIED.
- **D8 Window edges (FIXED where two figures meant to agree differed, 25 Nov 2026, BC-296, BC-297).** The rule: `[from, to)` for spans; the six cash sums `(from, to]` with the `DaySpans` `*Over` wrappers (unchanged); a stretch "up to now / up to the close" includes that moment. Fixed: the shift's drawer read `[open, until)` while the day's drawer reads `(last count, now]`, so a cash line or ticket at the closing millisecond was in the day's drawer and in no shift (`ShiftMath.span` = `[open, until]` via `DaySpans.through`); the computer's Home took "today" as midnight + 24 h, an hour off on a day the clocks change (`DaySpans.calendarDay`, the calendar's). BY DESIGN: `entriesInRange` and its two siblings read `BETWEEN` and every caller hands the last millisecond of its window (`ReportWindow`, `dayAfter - 1`, the month's `- 1`), which is `[from, to)` written another way. Same class, files not this task's: `PartyDetailActivity` (~3397), `SchemesActivity.endOfDay`, desktop `Main.kt` (~1917) still take a day as 24 h.
- **D9 Cashbook screen against profit expenses (BY DESIGN, 25 Nov 2026).** The Cashbook's Money in / out / Net (`observeCashIncome`/`observeCashExpense`, both platforms) are the whole cashbook, every way of paying and every category: money that came in and went out, a walk-in's refund included. `cashbookExpensesBetween` is profit's expenses: a refund is a return taken off the sales, not an expense, and staff pay is added. Two questions, two figures. The phone's comment that said "the month" was wrong and is corrected (the sums were always all-time). The label: the computer says `cash_income`/`cash_expense` ("Money in"/"Money out"); the phone says `cash_in`/`cash_out`, which in English ("Cash in") and Hindi ("नकद आया") say cash for every way of paying, while Urdu and Roman Urdu `cash_income`/`cash_expense` say "Aamdani"/"Kharch" (income/expense), wrong for a refund. One key on both with words that say "money" in all nine needs a strings change, NOT made here.
- **D10 Z report profit (BY DESIGN, BC-298 for its place).** The profit is the counter tickets' (`counterSales` less tax and cost; khata sales have no cost on the counter's day). It now stands with the counter's lines, before "All sales (counter + khata)" (it read as the profit of every sale under that line). Its label "Profit (sales − cost)" would say "counter" only with a new string; not made here. FormulaDisagreementsTest.
- **D11 Stock sold basis (BY DESIGN, 25 Nov 2026).** Stock on hand counts every way goods left: a supplier's "I gave" (goods sent back) and a binned party's goods (M45, the owner's rule). `productsSoldSince` (the sales report's "Not selling") and the cover days / reorder (`StockCover.soldBase`) count customers only, because they ask how fast goods SELL; goods sent back to a supplier are no sale. Different questions; no code change.
- **D12 Zakat.** Cash and stock are typed, not read from Valuation or the drawer. VERIFIED.
- **D13 What is owed to suppliers (BY DESIGN, 15 Dec 2026, batch B5).** Hudhud's bills card says 'You owe suppliers' over every live supplier (`PartyTotals.of` of the suppliers' balances, F83); the Bills screen's 'You owe' (`BillsActivity.renderStats`, desktop `RecordsPanes.kt`) adds only the suppliers that have a live bill on its list. A supplier owed from an opening balance or a plain khata 'I got', with no bill, is in the first and not the second (invented: Nadeem Traders owed 7,000.70 by opening balance, no bill: card 7,000.70 more than the screen). Two questions: what the shop owes its suppliers, and what it owes the suppliers whose bills are listed. The card's number is the whole debt; no code changed.
- **D14 Which bill is still unpaid (FIXED 15 Dec 2026, D15-03, BC-1144).** A bill keeps no balance of its own (a payment in the khata is tied to no bill). The Bills screen's row and, since BC-1142, Hudhud's bills card read a credit bill as still owed while its supplier's balance was below nought; the bell (`LedgerAlerts`, through `CashFlow.items`) laid the supplier's balance on his credit bills newest first. The owner chose the bell's rule for all three (15 Dec 2026): `BillOwed.lay` lays a supplier's debt on his credit bills newest first (bill day, then id), each taking at most its total; a bill it does not reach is covered, neither unpaid nor due. The screen (phone `BillAdapter`, computer `BillState`) and the card read it through `BillOwed.onList`; `CashFlow.items` (the bell, the cash-flow page) through `BillOwed.lay` with the debt less the cheques already written to that supplier, because those are their own cheque rows there (a pending cheque is not yet in the khata, so the screen's header and rows still count it as owed). Each owed row now says what is still owed on that bill (the screen's "You owe x", the card's row figure), not the supplier's whole debt or the bill's total. Invented: Rashid owes 1,000.00 with bills of 10,000.00 (due yesterday) and 5,000.00 (due next week): before, the screen and the card said both owed and one due (rows "You owe 1,000.00" twice; the card's rows 10,000.00 and 5,000.00); the bell none due. After, all three: one bill owed (the 5,000.00 one, 1,000.00 on it), none due; the old bill says Settled. BillOwedTest, AnswerFiguresPurchaseTest, CashFlowTest.
- **D15 One percent, two readings (FIXED 15 Dec 2026, BC-1230).** Insights cut the percent toward nought (`SaleInsights.changePercent`, 12.9 read 12) while the assistant's trend card rounded it (`AnswerAdvisor.percentWords`, +13%); the money figures beside them agreed. The owner chose ONE rule: rounded to the nearest whole percent, a half away from nought. `Insights.wholePercent` is that rule; the page (phone `InsightsActivity`, computer `InsightsPane`, both through `changePercent`) and the card read it. 1,129.00 against 1,000.00 now reads 'up 13%' and '+13%'; 871.00 against 1,000.00 reads 'down 13%' and '−13%'. The two legs, one rule too (FIXED 16 Dec 2026, engine batch E side, BC-1300; the owner's decision D15-19): this month is the month start up to now, the same as last month so far, in ONE place, `MonthWindow` (`thisMonth`, `lastMonthSoFar`, `done`). The page (phone `InsightsActivity` and computer `InsightsPane` through `Insights.thisMonth`: its figure, count, best goods and customers and the bar of the month in progress), the trend card (`HudhudWhyAsk.spans`), the month's sale card and figure, a comparison's sales, the best-goods and sold cards and the sales report's Month all read it. Invented, read on 10 March 2027 at noon: 1,500.25 on 2 March, a ticket of 249.75 and 10.10 at the moment of reading are the month so far; 2,000.00 dated 20 March is not yet: page and card 1,760.10 against 1,030.30 (last month so far), +71% (before: page 3,780.30 and 278%, card 1,760.10 and 71%). AnswerFiguresInsightsTest (three tests on the percent and the month, Room, CI first), InsightsPercentRuleTest (plain), HudhudMonthWindowTest (plain, harness). The rest of the month and the day (FIXED 16 Dec 2026, batch G figures, BC-1360 and BC-1361): the month's profit (`Profit.thisMonth(dao, now, tz)` on the page, phone and computer, and the assistant's profit card and figure) and every assistant card of what was DONE this month or today (money in, the cashbook and expenses, the activity card, entries and invoices counted, the counter cards, returns, written off and stock changes, bills that came in, buyers, plans closed, a customer's paid or took, a ranking's days, a day or month named outright that is today or this month) ask `MonthWindow.done` / `soFar`; today is the day so far, `MonthWindow.today` [midnight, now + 1), as F92's sold figure. What is DUE (cheques, invoices, plans, bills), attendance and the staff's pay keep their calendar spans. Invented, read at noon: 1 Urea (cost 600.00) sold for 1,000.00 this morning, 1 DAP (cost 1,500.00) for 2,000.00, an expense of 300.30 and a payment of 700.70 dated tonight: page and cards say profit 400.00, net 299.90, money in 250.25 (before: 900.00, 499.60, 950.95; python sqlite3 replay). AnswerFiguresInsightsTest#theMonthsProfitAndTheMonthCardsAreTheMonthSoFar (Room, CI first), HudhudMonthWindowTest (plain, harness). The other running spans too (D15-25, BC-1410 fixed 16 Dec 2026): this week, the last six months, this year and the whole book end at now on the cards (`MonthWindow.done`, `soFar`), and the Khata Report's running windows at the moment they are read (`MonthWindow.doneUpTo`); HudhudMonthWindowTest#everyRunningSpanOfWhatWasDoneEndsAtNow.
- **D16 Staff paid, one total and the person cards (BY DESIGN, 15 Dec 2026, batch B7).** The assistant's 'paid to the staff' card (F98) adds every live staff payment of the span, a removed person's too; the Staff screen's person cards list active people only, and the day book and the drawer count every live staff payment. Invented: Aslam 5,000 and Dilawar 4,000 on the list, Chaman (removed) 3,000: the card says 12,000, the screen's cards show 9,000. The money that left the drawer is the card's figure. Not changed.
- **D17 Points spent after a return (FIXED 15 Dec 2026, batch F1, BC-1271; wording only, no schema change).** A return writes a negative row that takes back the points the ticket earned, and a positive row that gives back the points spent on it. The loyalty card's 'Spent' added every negative row and 'Earned' every positive one, so the claw-back read as points the customer spent and the points given back as points earned (F101, F102). Invented: Hamid earns 20.00 on a ticket of 1,000; the whole ticket is returned; the card said 'Spent 20.00' though he spent no point; now it says Earned 20.00, Spent 0, Taken back by returns 20.00. A return's row is told by its note (the number of a return of the same ticket: KhataDao.pointMovesBetween, LoyaltyTally). The ticket's reprinted receipt read the same rows as its own (points used 29.90 for 10 spent and 19.90 taken back); it now reads the ticket's own rows (KhataDao.ownLoyaltyOfSale). The balance was always right. Still open: BC-1270 (a customer in the bin who still has live rows is named in 'who earned most', F102; its repro is an ignored test), BC-1320 (the one-customer card reads at most 5,000 rows of the span unordered), BC-1321 (a void's floor row reads as earned). AnswerFiguresLoyaltyTest (Room, CI first), LoyaltyTallyTest (plain, ran here).
- **D18 Backup told to the owner only (FIXED 15 Dec 2026, batch F1; the owner's decision of 13 Dec 2026, D15-17 row of decisions-13dec2026.md).** The backup card (F105) and the book card's last-backup line were told to a cashier and a manager; the Backup screen is the owner's (Access.OWNER_ONLY holds BACKUP). Now AnswerGate.backup() asks that permission: the owner is told the state of the last copy; a manager and a cashier get the owner-only refusal ('only the owner can see this') with no day; the book card leaves the line out for them; no chip (the usual ones, the day's, the ones after a card) offers them the question. Home's bell is not a card and still shows the line on Home. The seal line (F106) was already owner only. The roles table HudhudRolesTable.kt calls BackupStatus GATED behind its own gate BACKUP since 16 Dec 2026 (BC-1322, engine batch E side), and its tests check that no card the table calls OPEN refuses a role the whole card. AnswerFiguresSettingsTest#theBackupIsToldToTheOwnerAlone (Room, CI first), BackupOwnerOnlyRuleTest (plain, ran here).
- **D19 What a binned account is worth (FIXED 15 Dec 2026, batch F1, BC-1273).** The bin's 'owes Rs X, N entries' (F107) summed every entry of the account, including one deleted on its own before the account was binned; restoring puts back only the entries swept with him. Invented: 5,000.50 given, 1,000.00 got, a 250.00 given deleted earlier: the bin said 4,250.50 and 3 entries, the account held 4,000.50 and 2 after the restore. Now KhataDao.binnedPartyBalance and binnedPartyEntryCount read exactly the entries a restore leaves on his page (the live ones, and those with his deletedAt that the restore's own three guards let back, word for word): the bin says 4,000.50 and 2. Both screens (phone RecycleBinActivity, computer Main.kt bin pane, the list and the delete-forever question) read the two queries; no card reads the bin. AnswerFiguresBinAuditTest (Room, CI first), BinnedPartyWorthRuleTest (plain, ran here).
- **D20 Audit counts, 5,000 against 500 (FIXED 15 Dec 2026, batch F1, BC-1272).** The activity card (F108) read the newest 5,000 audit rows and then kept those of the span; every ticket and every sign-in writes a row, so on a busy counter a month's edits and deletes were not all read. Invented: three deletes and an edit on the first day of last month, then 5,100 ticket rows at its end: 'last month' counted none of them; now it counts 3 deleted and 1 edited and names who wrote them (the card is never asked over the whole book: a row-listing card's longest span is a month). The counts and the names are made in SQL over the span (KhataDao.auditActionCountsBetween, auditUsersBetween), the five rows it lists are read by span without their seal (auditLinesBetween, BC-1274). The Audit screen keeps its own newest 500, by design: it is a list to scroll, not a count. AnswerFiguresBinAuditTest (Room, CI first), NarrowAuditSealReadRuleTest (plain, ran here).
- **D21 Goods worth, one paisa (FIXED 15 Dec 2026, batch F2, BC-1312).** The goods-returned card (F112) worked its worth as quantity x the paid rate stored on each line, unrounded; each return's own total (F110, F109) is rounded once, and the last return of a ticket takes the remainder. Invented: a ticket of 3 bags at 100.00 less 20.00, two single-bag returns of the same ticket: the returns card added 186.66, the goods card said 186.67. The owner's rule (D15-19): worth from the rounded lines. Now each line is worth its own total and the last line of a return takes what is left of the return's total (`ReturnTallies.goods`): 186.66 on both cards, and the three bags 280.00. AnswerFiguresReturnsTest (Room, CI), ReturnTalliesTest (plain).
- **D22 Returns read short, without saying so (FIXED 15 Dec 2026, batch F2, BC-1313).** The reasons and ways cards (F113) read the newest 500 returns and the voided card (F114) the newest 200 of each kind; the goods card has a too-many guard and these had none. Invented: 501 returns of 1.00 in a span: the ways card said 500 and 500.00. Now each card counts in SQL over the whole span (`returnReasonsBetween`, `returnWaysBetween`, `voidedSalesCount`, `voidedReturnsCount`, as batch F1 did for the audit card) and lists the newest five as rows: 501 and 501.00. AnswerFiguresReturnsTest (Room, CI), ReturnTalliesTest (plain).
- **D23 A total on the list against the total on paper, one paisa (FIXED 15 Dec 2026, batch F2, BC-1310).** The Documents list, the invoices card and the last-invoice rows (F115, F116, F118) took a total from the list's SQL, unrounded; the editor, the PDF and the due card (F117) take it from `InvoiceMath.totals`, rounded step by step. Measured on a copy of the SQL: 84.25 with 18% tax was 99.41499999999999 on the list (shown 99.41) and 99.42 on paper; 3 x 100.00 less 7.5% with 17% tax: 324.67 and 324.68. The owner's rule (D15-19): InvoiceMath everywhere. Every list now reads each document with its lines (`InvoiceWithLines`) and makes its row by InvoiceMath; the lines' sum is added as decimals so the order they are read in cannot move it (`InvoiceMath.subtotalOf`). Phone and computer read the same readers. AnswerFiguresInvoiceTest (Room, CI), InvoiceOneRuleDesktopTest (CI), InvoiceOneRuleTest (plain).
- **D24 A cancelled invoice (FIXED 15 Dec 2026, batch F2, BC-1311).** The invoices card (F116) counted and added a cancelled invoice and the page's 'All N' counted every status (F119); the computer page's 'this month' money and the due card (F117) left a cancelled invoice out. Invented: Ali 2,000.00 and Noor 5,000.50 (cancelled): the card said 2 invoices and 7,000.50, the page's rule 1 and 2,000.00. The owner's rule (D15-19): a cancelled invoice is counted nowhere a count or total of invoices is shown. One rule now, `InvoiceSummary.isInvoiceMade` (the card, its 'all N', the activity card, the last-invoice card, the computer's month money) and `observeDocCount` leaving a cancelled document out ('All N'); the list itself still shows it, marked cancelled. AnswerFiguresInvoiceTest (Room, CI), InvoiceOneRuleTest (plain).
- **D25 Totals of earlier invoices told to a cashier (BY DESIGN, 15 Dec 2026, batch B8).** The last-invoice card (F118) lists earlier invoices with their totals to every signed-in role, because the Documents screen is open to every role (no gate in `AccessUi.SCREENS`); the invoices count card hides the money from a cashier. Two places, one rule each: the card follows its screen. Not a leak of an owner-only figure; if the owner wants the Documents totals gated, both the screen and this card change together. Not changed.
- **D26 This month's invoice money on the computer (NOT DECIDED, 15 Dec 2026, batch B8).** The computer's Documents page reads invoices from the first day of the month with no upper bound (F119), so an invoice dated after the month's end is in 'this month'; the assistant's cards read `[from, to)`. Invented: an invoice of 1,000.00 dated 3 days into next month is in the page's money and in no card for this month. No class registered: the owner has not said which side is right. Not changed.
- **D27 A trade never chosen (FIXED for the screens 15 Dec 2026, batch F2, BC-1314; the assistant's part open as BC-1330).** The phone shows seasons, spray advice and the inspector's details only when the owner chose the trade (10 Nov 2026); the computer's `TradeKit` read a book with no trade as agri. The owner's rule (D15-19): no trade on both. `TradeKit` now keeps the words' trade (`key`, agri as the phone's Trade.current) apart from the chosen one (`chosen`, null until picked), every gate and the register's style ask `chosen`. The computer's assistant (`HudhudPane.seasons`, `tradeLabel`) still reads it as agri: HudhudPane is frozen for a training run, so the fix waits (BC-1330). TradeGateSourceTest (plain; the BC-1330 repro is ignored).
- **D28 A customer at exactly his credit limit (DECIDED and FIXED 16 Dec 2026, batch F3, on the owner's delegation; found in batch B9).** The party list's badge said "over the limit" when the balance was at or beyond the limit (`PartyAdapter`: `balance >= limit`); the assistant's limit card said room 0 and no excess until the balance was more than half a coin beyond (`room < -Money.halfCoin`, F127), and the counter asked for a manager's PIN only when the account after the ticket would pass the limit by more than half a coin (`CounterDraft.creditOver`). Invented: Noor Bibi, limit 600.00, owes 600.00: the list said over the limit, the card said room 0.00 (calm). Also the account card treated a limit above 0 as a limit, the room card a limit above half a coin. The decision: at the limit is "at the limit", not over; over only when the balance is past the limit by more than half a coin; a limit is a limit when it is more than half a coin. One shared function, `CreditLimit` (`of`, `state`, `isOver`, `usedPercent`), read by the phone's party list badge (now "At limit" in gold at the limit, a new word `at_limit_badge`), the assistant's account and limit cards (phone and computer), the entry form's warning (phone `PartyDetailActivity`, computer `Main`) and the counter's PIN. The computer has no party list badge. CreditLimitRuleTest (plain, ran here), AnswerFiguresLedgerTest (Room, CI).
- **D29 Sales by cashier (FIXED 16 Dec 2026, batch F3, BC-1371).** The assistant's "Sales by cashier" card (F128) read the counter's tickets only; Sales today (F07) and the Sales report's cashier rows add the khata sales a cashier wrote. Invented: Sana's walk-in ticket 570.75 and her khata sale 1,200.00: the card said 570.75, the other two 1,770.75. Now one rule, `SalesReport.cashierTotals` (the tickets by cashier and the khata sales no finished ticket stands for, the rows the report reads, merged by `CashierSales.merge`); the report groups by the same `CashierSales.key`: 1,770.75 on all three. Still apart, by design and said here: the report's row is the goods' revenue (tax held in a price taken off) and the card's a ticket's grand total, so a taxed ticket reads differently on the two, as Sales today and the report always did. AnswerFiguresStockCostTest (Room, CI), CashierSalesRuleTest (plain, ran here).

## Not done

Gates and screens for several rows are INFERRED. F53-F64 (lots, units, cost, bell rows, seasons) were added 25 Nov 2026. Faults found by those rows and fixed: cost of a batch-tagged line (BC-279), three copies of the late-payers count (BC-280), two ends of the 60-day expiry window (BC-281), two copies of the low-stock test (BC-282). Season edge (E1), fixed 25 Nov 2026 (BC-284): the reading starts at the first credit tagged to a shown season, and a loan or an opening balance is no season's credit. The other balance queries (KhataDao ~152, 849, 1675) have no row of their own. The checker proves names exist, not that a row's text is true.

<!-- F132-F137: 22 Dec 2026 (HK), the assistant's worked prices and small sums. Written with the code, tested in HudhudPriceAskTest and AnswerSmallSumsTest. -->

### F132 to F134 A price with a percent (the sentence's own figures, never the book's)

- F132: price that keeps a margin = cost / (1 - margin). 800 at 20 percent is 1,000. None at 100 percent or more.
- F133: price a markup gives = cost x (1 + markup). 800 at 25 percent is 1,000.
- F134: price after a discount = price x (1 - discount). 1,000 less 10 percent is 900; its margin over a cost of 800 is then F66 of the two.
- "20 percent profit" may be F132 or F133: the assistant asks which, and gives no figure.

### F135 Expenses by kind over a span

The cashbook half of F17 by category, the biggest first, the kinds beyond five as "the rest". Staff pay is not in it and the card says so.

### F136 Average sale over a span

F07 / F08, to the shop's coin. No sale in the span: no figure.

### F137 One product's margin at its cash price

F66 of the product's cost (its own, else the shelf's) and its cash price, with the profit on one unit. No cost or no cash price: no figure.
