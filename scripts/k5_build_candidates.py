#!/usr/bin/env python3
"""Marhala 5, knowledge cards K5 (16 Dec 2026): builds docs/knowledge-candidates-16dec2026.tsv and .md from the card list below.

Every worked example is computed here and asserted, so a wrong figure stops the build. The wording is the app's own; the sources
were opened on 16 Dec 2026 (WebFetch) and each card's "supports" line says, in other words, what the page backs. NOTHING here edits
atoms.tsv or strings.xml: the cards enter the app only after a training run.

    python3 scripts/k5_build_candidates.py        # writes the .tsv and .md next to the other docs
"""
import datetime
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT_TSV = ROOT / "docs/knowledge-candidates-16dec2026.tsv"
OUT_MD = ROOT / "docs/knowledge-candidates-16dec2026.md"
COLUMNS = ["id", "module", "concept", "title", "definition", "example", "exception", "formula_id", "source", "source_url",
           "source_tier", "date_read", "reviewed_by", "status", "review_date", "flag"]
DAY = "2026-12-16"


def n(x):
    """1,234 style; whole rupees only (every figure below is checked to be whole or says otherwise)."""
    assert abs(x - round(x)) < 1e-9, x
    return f"{int(round(x)):,}"


# source key -> (name, url, tier). Every url was opened with WebFetch on 16 Dec 2026 (some answers came from the tool's stored copy).
S = {
    "BDCG": ("Business Development Bank of Canada (BDC), Financial glossary for entrepreneurs",
             "https://bdc.ca/en/i-am/newcomer-entrepreneur/glossary", 2),
    "BDCREV": ("Business Development Bank of Canada (BDC), Glossary: revenue",
               "https://bdc.ca/en/articles-tools/entrepreneur-toolkit/templates-business-guides/glossary/revenue", 2),
    "BDCWC": ("Business Development Bank of Canada (BDC), Glossary: working capital",
              "https://www.bdc.ca/en/articles-tools/entrepreneur-toolkit/templates-business-guides/glossary/working-capital", 2),
    "BDCDEP": ("Business Development Bank of Canada (BDC), Glossary: depreciation",
               "https://www.bdc.ca/en/articles-tools/entrepreneur-toolkit/templates-business-guides/glossary/depreciation", 2),
    "MO": ("University of Missouri Extension, Break-even Pricing, Revenue and Units (G648)",
           "https://extension.missouri.edu/publications/g648", 3),
    "ECO13": ("eCampusOntario, Business and Financial Math, 1.3 Markup",
              "https://ecampusontario.pressbooks.pub/businessfinancialmath/chapter/1-3-markup/", 3),
    "ECO12": ("eCampusOntario, Business and Financial Math, 1.2 Invoices, terms of payment and cash discounts",
              "https://ecampusontario.pressbooks.pub/businessfinancialmath/chapter/1-2-invoices-terms-of-payment-and-cash-discounts/", 3),
    "ECOTD": ("eCampusOntario, Finance Math, 7.1 Trade discounts",
              "https://ecampusontario.pressbooks.pub/financemath/chapter/7-1-trade-discounts/", 3),
    "ECOCD": ("eCampusOntario, Finance Math, 7.2 Cash discounts",
              "https://ecampusontario.pressbooks.pub/financemath/chapter/7-2-cash-discounts/", 3),
    "ECODEP": ("eCampusOntario, Intermediate Financial Accounting, 10.2 Depreciation calculations",
               "https://ecampusontario.pressbooks.pub/intermediatefinancialaccounting/chapter/10-2-depreciation-calculations/", 3),
    "UREGREV": ("University of Regina open textbook, Introduction to Financial Accounting, revenue recognition and accruals",
                "https://opentextbooks.uregina.ca/introfinancialaccounting/chapter/revenue-recognition-accruals/4", 3),
    "UREGCOST": ("University of Regina open textbook, Introduction to Financial Accounting, inventory cost flow (FIFO and weighted average)",
                 "https://opentextbooks.uregina.ca/introductiontofinancialaccounting/?p=166", 3),
    "COLO": ("University of Colorado Controller, Valuing inventory",
             "https://www.colorado.edu/controller/policies/guide/ch-11-inventory/valuing-inventory", 3),
    "UNIZIN": ("Penn State open textbook (Accounting 211), 2.5 Shipping terms",
               "https://psu.pb.unizin.org/acctg211/chapter/shipping-terms/", 3),
    "OSU": ("Oklahoma State University Extension, Inventory Control for Farm Supply Cooperatives",
            "https://extension.okstate.edu:443/programs/agribusinessand-cooperative-management/site-files/docs/inventory_management_for_farm_supply_cooperatives-1.pdf", 3),
    "NCSU": ("NC State University, Supply Chain Resource Cooperative, Safety stock",
             "https://scm.ncsu.edu/scm-articles/article/safety-stock", 3),
    "WHO": ("World Health Organization, e-Manual, warehousing and inventory management policy",
            "https://emanual.who.int/p06/s06_n", 2),
    "BGSTOCK": ("business.gov.au (Australian Government), Prepare for a stocktake",
                "https://www.business.gov.au:443/products-and-services/inventory-management/prepare-for-stocktake", 2),
    "BGCASH": ("business.gov.au (Australian Government), Plan your cash flow",
               "https://business.gov.au/finance/cash-flow/guide-to-managing-cash-flow", 2),
    "BGACC": ("business.gov.au (Australian Government), Choose between cash and accrual accounting",
              "https://business.gov.au/finance/tax/choose-between-cash-and-accrual-accounting", 2),
    "BGINV": ("business.gov.au (Australian Government), How to invoice",
              "https://business.gov.au/finance/payments-and-invoicing/how-to-invoice", 2),
    "BGRCPT": ("business.gov.au (Australian Government), Receipts and proof of purchase",
               "https://business.gov.au/finance/payments-and-invoicing/receipts-and-proof-of-purchase", 2),
    "BGQUOTE": ("business.gov.au (Australian Government), Prepare quotes",
                "https://business.gov.au/legal/contracts-and-tenders/prepare-quotes", 2),
    "ATOBD": ("Australian Taxation Office, Deductions for unrecoverable income (bad debts)",
              "https://www.ato.gov.au/businesses-and-organisations/income-deductions-and-concessions/income-and-deductions-for-business/deductions/deductions-for-unrecoverable-income-bad-debts", 2),
    "WA": ("Small Business Development Corporation, Western Australia, Providing credit to customers",
           "https://www.smallbusiness.wa.gov.au/finance/providing-credit-to-customers", 2),
    "NIOS": ("National Institute of Open Schooling (India), Accountancy, chapter 8 Bank Reconciliation Statement",
             "https://digital.nios.ac.in/content/224en/ch_8.pdf", 3),
    "ACOACH": ("AccountingCoach, What is meant by owner's draws",
               "https://www.accountingcoach.com/blog/what-is-meant-by-owners-draws", 4),
    "CRA": ("Canada Revenue Agency, Business records",
            "https://www.canada.ca/en/revenue-agency/services/tax/businesses/topics/sole-proprietorships-partnerships/business-records.html", 2),
    "CRAPENNY": ("Canada Revenue Agency, GI-131 Phasing out of the penny (rounding of cash totals)",
                 "https://www.canada.ca/en/revenue-agency/services/forms-publications/publications/gi-131/phasing-penny.html", 2),
    "PSULOY": ("Penn State Extension, Using loyalty programs to attract consumers to value-added businesses",
               "https://extension.psu.edu/using-loyalty-programs-to-attract-consumers-to-value-added-businesses", 3),
    "UMDLOY": ("University of Maryland Extension, Retain more customers using loyalty programs",
               "https://extension.umd.edu/resource/retain-more-customers-using-loyalty-programs", 3),
    "ACCC": ("Australian Competition and Consumer Commission, Repair, replace, refund, cancel",
             "https://www.accc.gov.au/consumers/problem-with-a-product-or-service-you-bought/repair-replace-refund-cancel", 2),
    "GS1": ("GS1, What is a GS1 GTIN",
            "https://support.gs1.org/support/solutions/articles/43000734120-what-is-a-gs1-gtin-", 1),
    "SBPGLOSS": ("State Bank of Pakistan, Glossary on Islamic Banking",
                 "https://archive.sbp.org.pk/IB/Gloss.asp", 1),
    "NIACT": ("Negotiable Instruments Act 1881 (text on the State Bank of Pakistan site)",
              "https://www.sbp.org.pk/about/act/NegotiableAct1881.pdf", 1),
    "SBPCHQ": ("State Bank of Pakistan, BPD Circular Letter No. 22 of 2005 (reasons for returning cheques)",
               "https://www.sbp.org.pk/circulars/bpd-circular-letter-no-22-of-2005", 1),
    "FBRNTN": ("Federal Board of Revenue (FBR), Apply for NTN",
               "https://www.fbr.gov.pk/categ/apply-for-ntn/51147/30849/71148", 2),
    "FBRREG": ("Federal Board of Revenue (FBR), Register for Sales Tax (registration number)",
               "https://www.fbr.gov.pk/categ/register-sales-tax/51148/50848/101150", 2),
    "FBRWHO": ("Federal Board of Revenue (FBR), Register for Sales Tax (persons to be registered)",
               "https://www.fbr.gov.pk/categ/register-sales-tax/51148/50848/101156", 2),
    "FBRCIRC": ("Federal Board of Revenue (FBR), Sales Tax Circular No. 03 of 2019 (STRN on invoices)",
                "https://download1.fbr.gov.pk/Docs/2019891982838814SALESTAXCIRCULARNO.3OF2019--STRNINVOICE.pdf", 1),
    "STA": ("Sales Tax Act 1990 (updated to 30 Jun 2026), FBR",
            "https://download1.fbr.gov.pk/Docs/20267171373418951SalesTaxAct1990updatedupto30.06.2026.pdf", 1),
    "FBRPOS": ("Federal Board of Revenue (FBR), POS Integration, Frequently Asked Questions",
               "https://download1.fbr.gov.pk/Docs/20201201313212651FAQs-POSIntegration.pdf", 2),
    "FBRATL": ("Federal Board of Revenue (FBR), Active Taxpayer List (sales tax)",
               "https://www.fbr.gov.pk/categ/active-taxpayer-list-st/51148/50851/101164", 2),
    "FBRATL2": ("Federal Board of Revenue (FBR), Clarification: taxpayer status (Active Taxpayers List 2025)",
                "https://fbr.gov.pk/pr/clarification---taxpayer-status-will-be-deter/174350", 2),
    "ZLEIC": ("Darul Iftaa (Leicester), Zakat on business wealth and stock (IslamQA, daruliftaa 8561)",
              "https://islamqa.org/hanafi/daruliftaa/8561/zakat-on-business-wealth-stock/", 4),
    "ZLOAN": ("Darul Iftaa (Leicester), Zakat and the subtraction of loans (IslamQA, daruliftaa 8382)",
              "https://islamqa.org/hanafi/daruliftaa/8382/zakat-and-the-subtraction-of-loans/", 4),
    "ZBHAM": ("Darul Ifta Birmingham, Ruling on calculating Zakat on merchandise: cost price or market value",
              "https://daruliftabirmingham.co.uk/ruling-on-calculating-zakat-on-merchandise-cost-price-or-market-value/", 4),
    "ZYEAR": ("Darul Ifta Birmingham, Zakat: nisab at the end of the year (IslamQA 245009)",
              "https://islamqa.org/hanafi/daruliftaa-birmingham/245009/zakat-nisab-at-the-end-of-the-year/", 4),
}

TAX_LINE = ("Rates, who must register and what is exempt are set by law and change. I give no rate: please verify with the FBR (fbr.gov.pk) in Pakistan, "
            "or with your country's tax office.")   # the app's own sentence (hudhud_kn_k604_exc), so a rerun brings no old one back
SCHOLAR_LINE = "This card gives no ruling: the question is for a qualified Hanafi scholar."

CARDS = []


def card(mod, concept, title, definition, example, exception, formula, srcs, flag, supports):
    CARDS.append(dict(module=mod, concept=concept, title=title, definition=definition, example=example, exception=exception,
                      formula=formula, srcs=srcs, flag=flag, supports=supports))


# ---------------------------------------------------------------------------------------------------------------- module 1
cash, stock, dues = 40000, 300000, 60000
owns = cash + stock + dues
owed_sup, owed_bill = 120000, 10000
owes = owed_sup + owed_bill
assert (owns, owes) == (400000, 130000)
card(1, "assets and liabilities (own and owe)", "What the shop owns and owes",
     "An asset is anything of value the shop owns: cash, stock, tools, and what customers owe you. A liability is what the shop owes others, such as supplier dues, loans and unpaid bills.",
     f"Cash {n(cash)}, stock {n(stock)} and customer dues {n(dues)} make {n(owns)} owned; a supplier due of {n(owed_sup)} and a bill of {n(owed_bill)} make {n(owes)} owed.",
     "A customer's due counts as an asset only as far as he will really pay it.",
     "-", ["BDCG"], "-",
     "Page defines an asset as whatever the business owns (receivables included) and liabilities as its debts and obligations.")

equity = owns - owes
assert equity == 270000
card(1, "owner's equity (net worth of the shop)", "What is left for the owner",
     "Equity is what the shop owns minus what it owes: the part of the shop that really belongs to the owner. It grows when profit is kept in the business.",
     f"Owned {n(owns)} minus owed {n(owes)} leaves {n(equity)} for the owner.",
     "Stock is counted at cost: if some goods will not sell or some dues will not come, the real figure is lower.",
     "-", ["BDCG"], "-",
     "Page calls equity the business's net worth (owns minus owes) and retained earnings the profit kept in the business.")

profit_m, draw = 50000, 30000
assert profit_m - draw == 20000
card(1, "owner's capital and drawings", "Capital and drawings",
     "Capital is the money the owner puts into the shop; drawings are what he takes out for himself or his home. Drawings are not an expense of the shop and do not reduce its profit, but they reduce what the owner has in the business.",
     f"The month's profit is {n(profit_m)} and the owner takes {n(draw)} for home: the shop's profit stays {n(profit_m)}, and the owner's stake grows only by {n(profit_m - draw)}.",
     "This is for a one-owner shop; a person paid a wage as staff is a normal expense.",
     "-", ["ACOACH", "BDCG"], "-",
     "AccountingCoach: a sole owner's draws are not an expense and reduce owner's equity. BDC: a sole proprietor answers personally for all liabilities.")

card(1, "cash basis and accrual basis", "Written when sold or when paid",
     "On the cash basis a sale or cost is written on the day the money moves. On the accrual basis it is written on the day it happens, even if the money comes later.",
     f"Goods of {n(20000)} sold on credit on 28 January and paid on 5 February: on the accrual basis it is January's sale, on the cash basis February's.",
     "This app counts a credit sale in the profit on its sale day, and the payment in the drawer on the day it comes.",
     "F13;F23", ["BGACC"], "-",
     "Page contrasts recording income and expenses when paid (cash) with when they occur (accrual), with a sale invoiced before payment as the example.")

cost_f, scrap, yrs = 90000, 15000, 5
dep = (cost_f - scrap) / yrs
assert dep == 15000 and dep / 12 == 1250
card(1, "depreciation (simple)", "Depreciation",
     "Depreciation spreads the cost of a long-lasting item, like a freezer or a scale, over the years it will be used. It is a book figure for the item's wear, not money paid out each year.",
     f"A freezer bought for {n(cost_f)}, expected to fetch {n(scrap)} after {yrs} years: ({n(cost_f)} - {n(scrap)}) / {yrs} = {n(dep)} a year, {n(dep / 12)} a month.",
     "The years are the years you plan to use it, not how long it could last; goods bought to be sold are stock, not depreciated.",
     "-", ["BDCDEP", "ECODEP"], "-",
     "BDC: cost of a physical asset spread over its useful years. eCampusOntario: straight line is (cost - residual value) / useful life, life set by planned use.")

card(1, "bank book and bank statement (reconciliation)", "Your book and the bank's",
     "Your own bank entries and the bank's statement often differ on the same day, because you and the bank write things at different times. Matching the two and explaining each difference is called reconciliation.",
     f"Your book says {n(150000)}; a cheque of {n(20000)} you gave has not been cashed yet; the statement shows {n(150000 + 20000)}: {n(150000)} + {n(20000)} = {n(170000)}, so nothing is missing.",
     "A difference that no timing explains, such as a bank charge or a mistake, needs checking with the bank.",
     "-", ["NIOS"], "-",
     "Chapter explains a reconciliation statement and lists causes: cheques issued not yet presented, deposits not yet collected, bank charges, dishonoured cheques, errors.")

card(1, "supporting papers for an entry", "Keep the paper behind the entry",
     "An entry is stronger with a paper behind it: a bill, a receipt, a bank slip. Keep the papers together by date, so any question about an amount can be answered from the paper.",
     f"The book says {n(45000)} paid to a supplier on 12 March; the bank slip dated 12 March for {n(45000)} settles any later question.",
     "How long papers must be kept depends on the law of your place.",
     "-", ["CRA"], "-",
     "Page says to keep originals such as invoices, receipts, bank slips and statements to support what is written, and for a number of years.")

sales_, cogs_, exp_ = 500000, 400000, 60000
assert sales_ - cogs_ - exp_ == 40000
card(1, "sales (revenue) and profit", "Sales are not profit",
     "Sales (revenue) is all the money earned from selling, counted before any cost is taken off. Profit is what is left after the cost of the goods and the shop's expenses.",
     f"Sales {n(sales_)}, goods cost {n(cogs_)}, expenses {n(exp_)}: profit is {n(sales_ - cogs_ - exp_)}, not {n(sales_)}.",
     "Sales on credit are in sales before they are in the drawer.",
     "F07;F13", ["BDCREV", "BDCG"], "-",
     "BDC: revenue is total earned from sales before expenses, and differs from cash because customers often pay later; glossary defines net profit.")

card(1, "profit report and balance sheet", "Profit report and balance sheet",
     "A profit report (income statement) shows sales, costs and profit over a period. A balance sheet shows on one day what the shop owns, what it owes and what is left for the owner.",
     f"January: sales {n(500000)} less costs {n(460000)} is a profit of {n(500000 - 460000)}. On 31 January: owned {n(owns)}, owed {n(owes)}, left for the owner {n(equity)}.",
     "The app's reports are guidance for the owner, not audited accounts.",
     "-", ["BDCG"], "-",
     "Glossary: income statement shows profit or loss over a period; balance sheet is a snapshot of what is owned, owed and the owners' equity.")

# ---------------------------------------------------------------------------------------------------------------- module 2
rev, cost_u, qty = 3500, 3000, 100
gp = (rev - cost_u) * qty
assert gp == 50000
card(2, "gross profit", "Gross profit",
     "Gross profit is the sales money less what the goods themselves cost. Rent, wages and other running costs are not taken off yet.",
     f"{qty} bags sold at {n(rev)} bring {n(rev * qty)}; they cost {n(cost_u)} each, {n(cost_u * qty)}: gross profit {n(gp)}.",
     "If the cost of any item sold is unknown, the app shows a dash instead of a wrong profit.",
     "F10", ["BDCG"], "-",
     "Glossary: gross profit is revenue minus the direct costs of the product; overhead, taxes and interest are not yet included.")

np_ = gp - 12000 - 15000 - 3000
assert np_ == 20000
card(2, "net profit", "Net profit",
     "Net profit is what is left after every cost: the goods, rent, wages, electricity and other expenses. It is the shop's real gain for the period.",
     f"Gross profit {n(gp)} - rent {n(12000)} - wages {n(15000)} - electricity {n(3000)} = {n(np_)}.",
     "Net profit is not the cash in the drawer, and the owner's drawings are not taken off in it.",
     "F11", ["BDCG"], "-",
     "Glossary: net profit is total income minus all expenses, also called the bottom line.")

bought, price_b, sold_b = 200, 3000, 150
assert bought * price_b == 600000 and sold_b * price_b == 450000 and (bought - sold_b) * price_b == 150000
card(2, "cost of goods sold", "Cost of goods sold",
     "Cost of goods sold is what you paid for the goods you actually sold, not for everything you bought. Goods still on the shelf are stock, not yet a cost.",
     f"You bought {bought} bags at {n(price_b)} ({n(bought * price_b)}) and sold {sold_b}: cost of goods sold is {n(sold_b * price_b)}; the other {bought - sold_b} bags ({n((bought - sold_b) * price_b)}) stay as stock.",
     "Carriage and other costs of bringing goods in belong in the cost of each unit.",
     "F56;F57", ["BDCG"], "-",
     "Glossary: cost of goods sold is the direct cost of making or delivering what was sold, such as materials and labour.")

lc = 100 * 3000 + 5000
assert lc == 305000 and lc / 100 == 3050
card(2, "landed cost (carriage in)", "Cost with carriage",
     "The cost of a good is not only the supplier's price: carriage and other charges you pay to bring it to your shop belong to its cost. Add them, then divide by the units to get the true cost of one.",
     f"{100} bags at {n(3000)} are {n(300000)}; carriage {n(5000)} makes {n(lc)}, so each bag costs {n(lc / 100)}.",
     "When the supplier delivers at his own cost, there is nothing to add.",
     "F56", ["UNIZIN"], "-",
     "Page says shipping cost the buyer pays to receive goods is part of the inventory cost until sold; paid by buyer or seller by shipping terms.")

fixed = 25000 + 32000 + 3000
assert fixed == 60000
card(2, "fixed cost", "Fixed cost",
     "A fixed cost stays the same however much you sell in the month: rent, a worker's salary, internet. You pay it even in a month with no sales.",
     f"Rent {n(25000)} + two workers {n(32000)} + internet {n(3000)} = {n(fixed)} a month.",
     "Over a long time fixed costs change, for example a second shop brings a new rent.",
     "F69", ["MO", "BDCG"], "-",
     "Missouri: fixed costs stay the same whatever the volume (rent, insurance, full-time pay). BDC: steady overhead such as rent.")

vc = 740 + 20 + 40
assert vc == 800 and 150 * vc == 120000
card(2, "variable cost", "Variable cost",
     "A variable cost rises and falls with what you sell: the goods themselves, packing, delivery of each order. It is counted per unit sold.",
     f"One bag: buying {n(740)} + packing {n(20)} + delivery {n(40)} = {n(vc)} a bag; 150 bags cost {n(150 * vc)}.",
     "Some costs are part fixed and part variable, like electricity; put them with the group they follow most.",
     "F68", ["MO"], "-",
     "Missouri: variable costs rise and fall with volume (materials, packaging, shipping, part-time wages).")

price_k = 1000
be_sales = fixed / (1 - vc / price_k)
assert round(be_sales) == 300000 and round(be_sales / price_k) == 300
card(2, "break-even sales (amount)", "Break-even in rupees",
     "Break-even sales is the amount of sales that just covers all costs: fixed costs / (1 - variable cost per unit / price). Below it the shop loses, above it the shop earns.",
     f"Fixed costs {n(fixed)}, price {n(price_k)}, variable cost {n(vc)}: {n(fixed)} / (1 - {vc}/{price_k}) = {n(be_sales)} in sales, which is {n(be_sales / price_k)} units.",
     "A lower price raises the break-even sales; if the price does not pass the variable cost, there is none.",
     "F69", ["MO"], "-",
     "Missouri: break-even revenue = fixed costs / (1 - variable cost per unit / price); lowering the price raises the revenue needed.")

lp, td = 20000, 0.10
net_p = lp * (1 - td)
assert net_p == 18000 and 5 * net_p == 90000
card(2, "trade discount (from the supplier)", "Supplier's trade discount",
     "A trade discount is a cut the supplier makes from his list price for a shop that buys to resell. The price you pay is the list price less the discount.",
     f"A carton lists at {n(lp)} with a trade discount of 10 percent: you pay {n(net_p)}; 5 cartons cost {n(5 * net_p)}.",
     "Record the cost at the net price you pay, not at the list price, or your profit will look too low.",
     "F56", ["ECOTD"], "-",
     "Page: a trade discount is a deduction from list price to supply-chain buyers; net price is list price times (1 - discount rate).")

bill = 100000
assert bill * 0.98 == 98000
card(2, "cash discount for early payment", "Discount for paying early",
     "Some suppliers allow a discount if the bill is paid within a few days instead of the full period. The term 2/10, n/30 means 2 percent off if paid in 10 days, otherwise all is due in 30 days.",
     f"A bill of {n(bill)} on 2/10, n/30: paid on day 8 it is {n(bill * 0.98)}; paid on day 30 it is {n(bill)}.",
     "Whether a price may differ with the time of payment is for a qualified Hanafi scholar; this card only explains the term.",
     "-", ["ECOCD", "ECO12"], "SCHOLAR",
     "Both pages define a cash discount as a reduction for paying within a set period, with 2/10, n/30 style terms and the discount period.")

cst, wm = 700, 0.20
sp_m = cst / (1 - wm)
sp_k = cst * (1 + wm)
assert round(sp_m) == 875 and round(sp_k) == 840
assert abs((sp_k - cst) / sp_k - 0.1667) < 0.0001
card(2, "selling price from a wanted margin", "Price from cost and margin",
     "To keep a wanted margin on the selling price, divide the cost by (1 - margin). Adding the same percent to the cost gives a smaller margin.",
     f"Cost {cst}, wanted margin 20 percent: {cst} / 0.8 = {n(sp_m)}. Adding 20 percent to the cost gives {n(sp_k)}, whose margin is only 16.7 percent.",
     "Check the margin again after rounding the price, and after any discount.",
     "F66;F67", ["ECO13"], "-",
     "Page defines markup on cost and on selling price; its worked example solves price from cost and a margin on price (S = C + rate x S).")

gross_s, disc_s, ret_s = 500000, 8000, 12000
assert gross_s - disc_s - ret_s == 480000
card(2, "net sales (after discounts and returns)", "Net sales",
     "Net sales is what is left of the sales after the discounts you gave and the goods that came back. Use net sales, not the first total, to judge the month.",
     f"Sales {n(gross_s)}, discounts {n(disc_s)}, returns {n(ret_s)}: net sales are {n(gross_s - disc_s - ret_s)}.",
     "Credit sales are in net sales even before the customer pays.",
     "F109", ["BDCREV"], "-",
     "Page defines gross revenue (price times units) and net revenue after discounts, allowances and returns.")

l1, l2, l3 = 412.40, 388.40, 446.80
tot = l1 + l2 + l3
assert round(tot, 2) == 1247.60 and round(tot) == 1248 and round(l1) + round(l2) + round(l3) == 1247
card(2, "rounding a bill's total", "Round the total, not each line",
     "When a cash bill is rounded, round only the final total, not each line. Rounding every line can give a different total from rounding the sum.",
     f"Lines 412.40, 388.40 and 446.80 add to 1,247.60, which rounds to 1,248; rounding each line first gives 412 + 388 + 447 = 1,247.",
     "A payment by bank or card is taken at the exact amount and is not rounded.",
     "F52;F45", ["CRAPENNY"], "-",
     "Page: only cash payments are rounded, the final amount not individual items; electronic payments are not rounded (rule written for cents).")

# ---------------------------------------------------------------------------------------------------------------- module 3
ca = 50000 + 300000 + 100000
cl = 250000
assert ca == 450000 and ca - cl == 200000
card(3, "working capital", "Working capital",
     "Working capital is the cash, stock and dues to get, less what the shop must pay soon. It is the money that keeps the shop running day to day.",
     f"Cash {n(50000)} + stock {n(300000)} + dues {n(100000)} = {n(ca)}; bills due within the year {n(cl)}: working capital {n(ca - cl)}.",
     "Much of it may be stock that sells slowly, so a positive figure is not cash in hand.",
     "-", ["BDCWC", "BDCG"], "-",
     "BDC: working capital is current assets minus current liabilities; glossary names inventory and receivables as current assets.")

quick = 50000 + 100000
assert quick == 150000 and cl - quick == 100000
card(3, "liquidity (quick money)", "Quick money",
     "Liquidity is how fast the shop can find cash for what is due. Cash and dues to get are quick; stock is slower because it must first be sold.",
     f"Quick money is cash {n(50000)} + dues {n(100000)} = {n(quick)}; bills due soon are {n(cl)}: short by {n(cl - quick)}, even though working capital is {n(ca - cl)}.",
     "Dues that are late are not really quick money.",
     "F49", ["BDCG"], "-",
     "Glossary: liquidity is the ability to raise cash for current debts; quick assets are cash and receivables, leaving out inventory.")

cin, cout = 520000, 480000
assert cin - cout == 40000
card(3, "cash flow", "Cash flow",
     "Cash flow is the money that comes into the shop and goes out of it over a period. It is positive when more comes in than goes out.",
     f"In a month {n(cin)} came in and {n(cout)} went out (stock, bills, drawings): cash flow is +{n(cin - cout)}.",
     "Profit and cash flow differ: stock bought and drawings move cash, and credit sales are not cash yet.",
     "F19", ["BDCG"], "-",
     "Glossary: cash flow is the net movement of cash in and out, positive when more comes in than goes out.")

start, coll = 80000, 150000
pay = 25000 + 120000 + 32000
endc = start + coll - pay
assert pay == 177000 and endc == 53000
card(3, "cash flow plan", "A plan of money in and out",
     "A cash flow plan lists the money you expect to receive and the payments you must make, with their dates. Kept up to date, it shows a gap before it happens.",
     f"Start {n(start)} + expected collections {n(coll)} - rent {n(25000)}, supplier {n(120000)}, salaries {n(32000)} = {n(endc)} at the end.",
     "Collections are guesses: plan with the dues you are sure of.",
     "F49;F62", ["BGCASH"], "-",
     "Page: a cash flow statement records money in and out so bills can be met on time; update regularly; include payments and due dates.")

cred, due_ = 300000, 200000
acp = due_ / cred * 30
assert acp == 20
card(3, "average collection period", "Days customers take to pay",
     "The average collection period is how many days, on average, customers take to pay you. The longer it is, the more of your money is stuck with customers.",
     f"Credit sales of {n(cred)} in 30 days and {n(due_)} still unpaid: {n(due_)} / {n(cred)} x 30 = {acp:.0f} days.",
     "A very busy month can distort it: use a longer span.",
     "-", ["BDCG"], "-",
     "Glossary: the average number of days a company takes to be paid by customers (the shop's formula here is the app's own).")

purch, owed_p = 240000, 160000
apd = owed_p / purch * 30
assert apd == 20
card(3, "average days payable", "Days you take to pay suppliers",
     "Average days payable is how many days, on average, the shop takes to pay its suppliers. Shorter than your customers' days means your own money funds the gap.",
     f"Credit purchases of {n(purch)} in 30 days and {n(owed_p)} still owed: {n(owed_p)} / {n(purch)} x 30 = {apd:.0f} days.",
     "Paying later than agreed can harm trust and the supplier's credit.",
     "-", ["BDCG"], "-",
     "Glossary: the average number of days a company takes to pay its suppliers (the shop's formula here is the app's own).")

d0 = datetime.date(2027, 3, 1)
due_d = d0 + datetime.timedelta(days=30)
assert due_d == datetime.date(2027, 3, 31)
card(3, "supplier payment terms (net 30)", "Supplier terms: net 30",
     "Net 30 means the whole bill is due 30 days after the invoice date. Other terms count from the end of the month or from the day the goods arrive.",
     f"A bill of {n(90000)} dated 1 March on net 30 is due on 31 March.",
     "Always read which day the count starts from.",
     "-", ["ECO12", "ECOCD"], "-",
     "Pages: payment terms give days until the balance is due; the count may start from invoice date, end of month (EOM) or goods receipt (ROG).")

need = 400000 + 6 * 60000 - 150000
assert 400000 + 6 * 60000 == 760000 and need == 610000
card(3, "seasonal cash planning", "Plan the cash for the season",
     "Many shops buy stock before a season and are paid after it. Work out the cash for the gap: the stock bought, your running costs, and when the money will come back.",
     f"Season stock {n(400000)} bought in October, six months of running costs at {n(60000)}, money back mostly from April: {n(760000)} is needed; with {n(150000)} in hand, {n(need)} is still to be found.",
     "Some dues come earlier than April: plan with the ones you are sure of.",
     "F49;F64", ["BGCASH", "OSU"], "-",
     "business.gov.au: update the statement to spot seasonal trends and prepare for busy and quiet periods. OSU: plan seasonal stock builds from past sales.")

card(3, "setting money aside", "Put known bills aside",
     "Put a fixed amount aside each month for bills you know are coming, such as a licence renewal or an annual fee. Keep it apart from the money used for daily buying.",
     f"A yearly licence of {n(60000)}: put {n(60000 / 12)} aside every month, so the {n(60000)} is ready.",
     "Money set aside is not spare profit: do not spend it on stock.",
     "-", ["BGCASH"], "-",
     "Page advises a separate bank account and setting money aside regularly to pay what is owed on time.")

card(3, "capital spending and running costs", "Lasting things and used-up things",
     "Money spent on something that lasts, like a freezer or racks, is capital spending: it stays with the shop and its cost is spread over its years. Money spent on things used up, like electricity or packing, is a running cost of the month.",
     f"A freezer for {n(90000)} is capital spending; electricity of {n(8000)} is a running cost: January's costs hold {n(8000)}, not {n(90000)}.",
     "A small tool that lasts only a few months is usually just a running cost.",
     "-", ["BDCG"], "-",
     "Glossary: fixed assets are long-term physical assets such as equipment; operating expenses are the costs of running the business (rent, utilities).")

# ---------------------------------------------------------------------------------------------------------------- module 4
cogs_y, avg_stock = 2400000, 600000
turns = cogs_y / avg_stock
assert turns == 4 and round(365 / turns) == 91
card(4, "stock turnover", "Stock turnover",
     "Stock turnover is how many times in a year the shop sells and replaces its stock: cost of goods sold / average stock. A higher number means the money in stock comes back faster.",
     f"Cost of goods sold in a year {n(cogs_y)}, average stock {n(avg_stock)}: {turns:.0f} turns, one about every {round(365 / turns)} days.",
     "Compare only like with like: slow goods such as bulk fertiliser turn far fewer times a year than fast ones.",
     "-", ["OSU", "BDCG"], "-",
     "OSU: turnover is cost of goods sold / average inventory, with different normal ranges by product. BDC: how often stock is sold and replaced.")

usage, lead_d, cushion = 10, 5, 20
rop = usage * lead_d
assert rop == 50 and (rop + cushion) == 70 and cushion * 3000 == 60000
card(4, "safety stock (the cushion)", "The cushion: empty shelf or tied-up money",
     "A cushion of extra stock protects you from a late delivery or a busy week, but every unit of cushion is money kept on the shelf. A bigger cushion means fewer empty shelves and more money tied up.",
     f"Sales {usage} a day and delivery in {lead_d} days: order at {rop}. With a cushion of {cushion} you order at {rop + cushion}, and about {n(cushion * 3000)} more is kept in stock at a cost of {n(3000)} a unit.",
     "A product that sells at a steady pace and arrives on time needs a smaller cushion than an uneven one.",
     "F34;F60", ["NCSU"], "-",
     "Page: safety stock covers uncertainty in demand or lead time; a higher service level lowers stockout risk and raises average inventory.")

assert 300 / 15 == 20
card(4, "counting a few items often", "Count a few items often",
     "Instead of counting the whole shop once a year, count a few items every week on a rotation, and count fast or costly items more often. Look into any difference at once.",
     f"300 items, 15 counted every week: every item is counted once in {int(300 / 15)} weeks.",
     "Do a full count at least once a year as well.",
     "F31", ["WHO", "OSU"], "-",
     "WHO: full physical count at least yearly, routine spot counts for high-risk items. OSU: periodic counts and counting a part of stock on a rotating schedule.")

exp_u = 500 + 300 - 650
assert exp_u == 150 and (exp_u - 140) * 200 == 2000
card(4, "shrinkage (stock lost between book and shelf)", "Stock missing between book and shelf",
     "Shrinkage is stock that is in the book but not on the shelf: damage, theft, spoilage or mistakes in writing. Count, compare with the book and look for the cause.",
     f"Opening {500} + bought {300} - sold {650} = {exp_u} expected; counted {140}: {exp_u - 140} units missing at a cost of {200} each is {n((exp_u - 140) * 200)} lost.",
     "Check unwritten sales and unwritten deliveries first: the gap may be a missing entry, not a loss.",
     "F31;F32", ["OSU", "BGSTOCK"], "-",
     "OSU: shrinkage comes from damage, theft, obsolescence and record errors. business.gov.au: counting stock can reveal theft or gaps.")

a1 = 10 * 3000
a2 = 10 * 3300
fifo_c = a1
avg_c = (a1 + a2) / 20 * 10
rev_s = 10 * 3600
assert fifo_c == 30000 and avg_c == 31500 and rev_s - fifo_c == 6000 and rev_s - avg_c == 4500
card(4, "FIFO cost and average cost", "Oldest cost first or average cost",
     "FIFO costs a sale at the oldest purchase first; average cost mixes all purchases into one cost per unit. When purchase prices change, the two rules show different profit for the same sales.",
     f"10 bags bought at {n(3000)}, then 10 at {n(3300)}; 10 sold at {n(3600)} ({n(rev_s)}). FIFO cost {n(fifo_c)}, profit {n(rev_s - fifo_c)}; average cost {n(avg_c)} (3,150 a bag), profit {n(rev_s - avg_c)}.",
     "Pick one rule and keep it: changing the rule between months makes the months not comparable.",
     "F56;F57", ["UREGCOST", "COLO"], "-",
     "Regina: FIFO leaves newest costs in stock, average divides total cost by units; FIFO gives lower cost and higher profit when costs rise. Colorado: apply the method consistently.")

card(4, "ABC grouping of items", "Which items must never run out",
     "Sort items by how much they sell. A items are fast sellers that must never run out, B items are watched, and C items are slow and can be cut back.",
     f"Urea sells {600} bags a month (A), one seed variety {100} (B), a spare part {4} (C): never let the urea run out first.",
     "Seasonal goods change group with the season.",
     "F50", ["OSU"], "-",
     "OSU: items sorted by sales share and turnover; A are high-turnover staples kept in stock, B monitored, C reduced or dropped.")

cc_stock, cc_pct = 500000, 0.12
assert cc_stock * cc_pct == 60000 and cc_stock * cc_pct / 12 == 5000
card(4, "carrying cost of stock", "Holding stock costs money",
     "Holding stock costs money even when nothing sells: storage, insurance, losses and the money held up in it. A tenth to a third of the stock's value a year is a common range.",
     f"Stock of {n(cc_stock)} at 12 percent a year costs {n(cc_stock * cc_pct)} a year, {n(cc_stock * cc_pct / 12)} a month.",
     "Your own figure depends on the shop; it is higher for goods that spoil or go out of date.",
     "F32", ["OSU"], "-",
     "OSU: holding inventory costs roughly 10 to 30 percent of its value a year (storage, insurance, taxes, money tied up).")

hist = (120 + 150 + 130) / 3
assert round(hist) == 133
card(4, "seasonal stock", "Stock for the season",
     "For seasonal goods, look at what past seasons sold, decide how much to hold and the last day to order. Running out near the very end of the season is better than carrying goods over.",
     f"The last three seasons sold 120, 150 and 130: about {round(hist)} on average; hold about 135 and stop reordering at the cutoff day.",
     "Goods that spoil or expire cannot be carried to next season.",
     "F64", ["OSU"], "-",
     "OSU: find seasonal items from past sales, plan the build and cutoff dates; running out of seasonal items before the season ends is acceptable.")

left = 40 - 30
assert left == 10
card(4, "near-expiry and expired stock", "Goods near their expiry day",
     "Sell goods near their expiry date first. Goods past expiry must be taken off the shelf, kept apart and written down, never sold.",
     f"40 packets expire in 30 days and about 1 sells a day: about {left} will be left, so lower the price or ask the supplier now.",
     "The supplier's terms decide whether he takes expired goods back.",
     "F54;F59", ["WHO"], "-",
     "WHO: expired or rejected items are separated and disposed of with approvals recorded; expiry is limited by selling the earliest-expiry batch first.")

# ---------------------------------------------------------------------------------------------------------------- module 5
card(5, "bad debt", "Bad debt",
     "A bad debt is money owed to you that you have decided you will not get, after sensible tries to collect it. A debt that is only slow or doubtful is not yet bad.",
     f"A customer owes {n(12000)}, has left the area and answers none of many reminders over several months: the shop treats the {n(12000)} as a bad debt.",
     "How a bad debt is treated for tax is the tax office's rule, not this app's.",
     "F88", ["ATOBD"], "TAX",
     "Page: a debt is bad when genuinely so, not merely doubtful, after reasonable commercial attempts; reminders and contact attempts are evidence.")

card(5, "writing off a debt", "Writing off a debt",
     "To write off a debt is to take it out of what you expect to get and to record that decision, with the date and the reason. It is your record; it does not say the customer owes nothing.",
     f"After the reminders, on 30 June you write off {n(12000)} with the note 'customer left, no reply': to-get falls by {n(12000)} and the month's profit by the same. If he later pays {n(3000)}, record it as a receipt.",
     "Whether a written-off debt can be claimed for tax follows the tax office's rules.",
     "F02", ["ATOBD"], "TAX",
     "Page: writing off means deciding and recording it in writing, e.g. removing the debt from the account; it must not be waived or forgiven.")

card(5, "advance from a customer", "Advance from a customer",
     "An advance is money a customer pays before you give the goods. Until you deliver, it is not yet a sale: the shop owes him the goods or his money back.",
     f"A customer pays {n(20000)} on Monday for 10 bags at {n(2000)}, delivery Friday: until Friday the shop owes him {n(20000)} of goods; on delivery it becomes a sale of {n(10 * 2000)}.",
     "If the goods cannot be supplied, the advance must go back to him.",
     "F120", ["UREGREV"], "-",
     "Page: a customer's deposit before delivery is unearned revenue, a liability, moved to revenue when the goods are delivered.")

assert 30000 - 10000 == 20000
card(5, "part payment", "Part payment",
     "A customer may pay only part of what he owes: the rest stays due, and the book must show what was paid and what is left. This app counts a payment against the oldest due first.",
     f"He owes {n(30000)} and pays {n(10000)}: {n(30000 - 10000)} is left.",
     "If he says the payment is for one particular bill, write that beside the entry.",
     "F04", ["ECO12"], "-",
     "Page: a payment, full or partial, within the discount period is credited to the invoice; the invoice shows terms and amounts.")

card(5, "credit terms in writing", "Credit terms in writing",
     "Before the first credit sale, agree the terms and write them down: the limit, the number of days and how he will pay. For a new customer, ask for a few references and call them.",
     f"A new customer wants {n(25000)} of goods on credit: limit {n(20000)}, pay in 30 days; the {n(25000 - 20000)} above the limit is paid in cash.",
     "For a well-known regular customer, a short written note may be enough.",
     "F04", ["WA"], "-",
     "Page: have terms in writing and signed, a credit application with referees that you contact, tell the customer the limit and do not let him exceed it.")

card(5, "post-dated cheque", "Post-dated cheque",
     "A post-dated cheque carries a later date than the day you receive it. The Negotiable Instruments Act does not make a cheque invalid only because it is post-dated.",
     f"A cheque of {n(50000)} dated 15 February arrives on 1 February: record it as waiting with its date, and count the money as received only when it clears.",
     "A cheque kept too long before it is presented can cause trouble: present it in good time.",
     "F58;F72;F70", ["NIACT"], "-",
     "Act s.21C: a post-dated cheque is not invalid by that fact unless the dating has an illegal purpose; s.84 treats late presentment.")

card(5, "bounced (dishonoured) cheque", "Bounced cheque",
     "A cheque is dishonoured, or bounced, when the bank does not pay it. The bank must give a clear reason, and the money is still owed to you.",
     f"A customer's cheque of {n(50000)} comes back unpaid: the {n(50000)} is due again on his account, and you note the bank's reason.",
     "To hold the giver liable the law expects a timely notice of dishonour; for legal steps ask a lawyer.",
     "F71", ["NIACT", "SBPCHQ"], "-",
     "Act s.92-94: dishonour is non-payment on demand, with notice to those to be held liable. SBP circular: banks must state a specific reason on returned cheques.")

card(5, "extra on a late due (riba)", "A due does not grow by itself",
     "In this app a customer's due stays the same amount however many days pass, and the app adds no charge for lateness. Anything extra charged because of delay is the question of riba, which is for a qualified Hanafi scholar.",
     f"A customer owes {n(10000)} for goods taken in June: in September the book still says {n(10000)}.",
     SCHOLAR_LINE,
     "F04", ["SBPGLOSS"], "SCHOLAR",
     "SBP glossary: riba is an increase over the principal of a loan without counter-value; riba al-nasiah is interest on delayed payment.")

card(5, "pledge (rahn)", "Security kept against a due",
     "A pledge (rahn) is a thing of value the customer leaves with you as security, so the due can be recovered from it. Write down what it is, its value and the due it covers.",
     f"A customer owes {n(10000)} and leaves a pump set worth {n(15000)}: write 'pump set, {n(15000)}, for the {n(10000)} due', and give it back when he pays.",
     "What may be done with a pledge, such as using or selling it, is for a qualified Hanafi scholar.",
     "F04", ["SBPGLOSS"], "SCHOLAR",
     "SBP glossary: rahn is pledging tangible property as security so the creditor can recover a debt from it.")

card(5, "guarantor (kafalah)", "Guarantor",
     "A guarantor stands surety: he promises to pay if the customer does not, so he too becomes liable to you. If you accept one, write his name, phone and the amount he stands for beside the account.",
     f"A new customer asks for {n(40000)} on credit and his uncle stands surety for {n(40000)}: the debt stays the customer's, and the uncle's name and phone are written beside it.",
     "Many shops give credit with no guarantor, using a limit instead; the details of a guarantee are for a qualified Hanafi scholar.",
     "F04", ["SBPGLOSS"], "SCHOLAR",
     "SBP glossary: kafalah is a third party guaranteeing a debtor's payment, adding a liability toward the creditor.")

card(5, "credit sale at a price agreed at the sale", "Credit sale, price agreed at the sale",
     "In a credit sale the seller and buyer agree the price at the time of sale, and payment comes later, in one amount or in instalments. The agreed price is the amount to be paid.",
     f"Goods agreed at {n(8000)}, paid {n(4000)} in March and {n(4000)} in April: the total is {n(4000 + 4000)} whatever the days.",
     "Whether the credit price may be above the cash price is for a qualified Hanafi scholar.",
     "F73;F75", ["SBPGLOSS"], "SCHOLAR",
     "SBP glossary: bai muajjal is a credit sale where the seller adds an agreed profit to cost and the buyer pays later, in a lump sum or instalments.")

# ---------------------------------------------------------------------------------------------------------------- module 6 (all TAX; words only)
card(6, "NTN", "NTN",
     "NTN is the National Tax Number that identifies a person to the FBR for income tax. For an individual the CNIC number serves as the NTN; a company or association gets its own number.",
     f"A wholesaler asks for the NTN before giving a credit bill of {n(60000)}: Ahmad, an individual, gives his CNIC number, which the FBR page names as his NTN.",
     TAX_LINE,
     "-", ["FBRNTN"], "TAX",
     "Page: NTN is issued on e-enrolment with the Iris portal; for individuals the CNIC serves as NTN, companies and AOPs get a number.")

card(6, "STRN (sales tax registration number)", "STRN",
     "STRN is the sales tax registration number given to a business that registers for sales tax. Only a registered business may charge sales tax, and an NTN does not take the place of an STRN.",
     f"A registered distributor's bill of {n(80000)} shows his STRN; a shop with no sales tax registration has none to show.",
     TAX_LINE,
     "-", ["FBRREG", "FBRCIRC"], "TAX",
     "Registration page: registering gives a Sales Tax Registration Number. Circular 3 of 2019: only STRN holders charge sales tax; NTN is no substitute.")

card(6, "who must register for sales tax", "Which shops must register",
     "Not every shop has to register for sales tax. The FBR lists importers, wholesalers, dealers and distributors, certain retailers and some service providers.",
     f"A shop that also sells wholesale to other shops, a wholesaler-cum-retailer, is on the FBR's list of retailers to register.",
     TAX_LINE,
     "-", ["FBRWHO"], "TAX",
     "Page lists who must register (importers, wholesalers/dealers/distributors, certain retailers including wholesaler-cum-retailers, some services).")

card(6, "tax invoice", "Tax invoice",
     "A tax invoice is the numbered invoice a sales-tax-registered seller issues at the time of the sale. It shows his name, address and registration number, the buyer's details, the goods, the value without tax, the tax and the total.",
     f"Invoice no. 0412 for goods of {n(40000)} before tax shows that value, the tax on its own line, and the total with tax.",
     TAX_LINE,
     "F43;F44;F51", ["STA"], "TAX",
     "Act s.23: a registered person issues a serially numbered tax invoice at the time of supply, with the listed particulars and value with and without tax.")

card(6, "credit note and debit note", "Credit note and debit note",
     "If goods come back, a sale is cancelled or the value changes after a tax invoice was issued, the registered seller corrects it with a credit note (or a debit note). He then adjusts the tax in his return.",
     f"Goods of {n(20000)} come back from an invoice of {n(50000)}: a credit note for {n(20000)} (and its tax) corrects the invoice.",
     TAX_LINE,
     "F46;F110", ["STA"], "TAX",
     "Act s.9: after cancellation, return or a change in value of a supply, a debit or credit note may be issued and output tax adjusted in the return.")

card(6, "keeping tax records", "Keeping tax records",
     "A sales-tax-registered person must keep his sales and purchase records, invoices, bank statements, stock records and cash book at his business place, in English or Urdu. They are kept for six years after the tax period.",
     f"Invoices of the tax period ending 31 March 2026 are kept until 31 March {2026 + 6}, or longer if a case is still open.",
     TAX_LINE,
     "F119", ["STA"], "TAX",
     "Act s.22 lists the records and where kept; s.24 says six years after the end of the tax period, longer while proceedings are pending.")

card(6, "sales tax return and tax period", "Monthly sales tax return",
     "A sales-tax-registered person files a return for each tax period, normally one month. It is due on the 15th of the following month unless the Board sets another day.",
     "For the tax period of May, the return is due on 15 June, unless the FBR names another date.",
     TAX_LINE,
     "-", ["STA"], "TAX",
     "Act s.2 defines tax period as a month unless notified and the due date as the 15th of the following month; s.26 requires every registered person to file.")

card(6, "Tier-1 retailer and the FBR-linked till", "Tier-1 retailer",
     "The FBR calls some larger retailers Tier-1, such as units of a chain, shops in a mall or plaza, shops with high electricity bills, wholesaler-cum-retailers and large shops. They must link their till (POS) to the FBR so each invoice carries an FBR invoice number.",
     f"A wholesaler-cum-retailer's counter bill of {n(8500)} carries an FBR invoice number.",
     TAX_LINE,
     "F44;F51", ["FBRPOS"], "TAX",
     "FAQ: Tier-1 retailers (chain units, mall shops, high electricity bill, wholesaler-cum-retailers, 1,000 sq ft or more) integrate; invoices show an FBR number.")

card(6, "Active Taxpayer List (filer)", "Active Taxpayer List",
     "The Active Taxpayer List names the taxpayers the FBR counts as active, based on returns filed. A buyer or supplier may ask whether you are on it.",
     "A supplier asks if you are on the list before giving you credit: check your status on the FBR site and keep your returns on time.",
     TAX_LINE,
     "-", ["FBRATL", "FBRATL2"], "TAX",
     "Pages: for sales tax the list holds registered persons not blacklisted and without missed returns; the list is built from returns filed, extensions kept.")

card(6, "no sales tax on a bill without registration", "No sales tax if not registered",
     "Only a sales-tax-registered business may charge sales tax. A bill from a business with no registration number should show no sales tax, and a customer may ask for a bill that carries one.",
     f"A bill of {n(3500)} from an unregistered shop shows only the price; a registered shop's bill shows its STRN.",
     TAX_LINE,
     "-", ["FBRCIRC"], "TAX",
     "Circular 3 of 2019: unregistered businesses may not add sales tax; an invoice without a valid STRN should show none; customers can ask for one with an STRN.")

# ---------------------------------------------------------------------------------------------------------------- module 7 (the Zakat page; every card SCHOLAR)
card(7, "goods for sale on the Zakat page", "Goods for sale on the Zakat page",
     "On the Zakat page you type the value of the goods you hold for sale. In the Hanafi answer read for this card, Zakat is due on goods bought for resale, but how it applies to your shop is for a qualified Hanafi scholar.",
     f"You hold goods for sale worth {n(340000)} today: that is the figure typed in the stock line.",
     SCHOLAR_LINE,
     "F36", ["ZLEIC"], "SCHOLAR",
     "Fatwa says Zakat is obligatory on merchandise bought for resale, and that goods in production and raw materials are included.")

card(7, "value of goods for Zakat", "Which price for the goods",
     "The Hanafi answers read for this card value the goods at what they could be sold for now, on the day Zakat is worked out, not at the price you paid. Which price to use, retail or wholesale, is for a qualified Hanafi scholar.",
     f"Goods bought for {n(300000)} that sell for {n(340000)} in the market today: the value to enter is {n(340000)}.",
     SCHOLAR_LINE,
     "F36", ["ZBHAM", "ZLEIC"], "SCHOLAR",
     "Both fatwas: Zakat on merchandise is on market value at the time it is due, not the cost price; one prefers the normal wholesale price.")

card(7, "shop fittings and tools on the Zakat page", "Shelves and tools are not goods for sale",
     "In the fatwa read for this card, shelves, scales, machines, the shop building and a vehicle used in the business are not counted for Zakat. Goods bought for resale are counted.",
     f"Shelves {n(80000)} and a scale {n(5000)} are not entered; goods for sale {n(340000)} are entered.",
     "A thing bought to be resold is counted even if it looks like equipment; whether yours is one is for a qualified Hanafi scholar.",
     "F36", ["ZLEIC"], "SCHOLAR",
     "Fatwa: furniture, machinery, buildings and business cars for use are not zakatable; items bought for resale are.")

zw = 100000 + 400000
assert zw - 150000 == 350000
card(7, "debts the shop owes on the Zakat page", "What the shop owes on the Zakat page",
     "The Zakat page takes off what the shop owes others. In the fatwa read for this card a loan used to buy goods that are zakatable is subtracted, but a loan used for machinery or a building is not.",
     f"Cash {n(100000)} + goods {n(400000)} = {n(zw)}; owed to a supplier for goods {n(150000)}: {n(zw - 150000)} is the figure to compare with the nisab.",
     "The page takes off what the shop owes as one figure; which debts count is for a qualified Hanafi scholar.",
     "F89;F90", ["ZLOAN"], "SCHOLAR",
     "Fatwa: debts owed are subtracted from zakatable assets; a loan for zakatable goods is subtracted, a loan for machinery or buildings is not.")

card(7, "the Zakat year", "The Zakat year",
     "In the fatwa read for this card, Zakat is due when the nisab is held at the start and at the end of one lunar year, and a dip in between does not cancel it. The Zakat page reads only today's figures.",
     f"Take the nisab as {n(650000)}: wealth {n(800000)} at the start, {n(600000)} mid-year and {n(900000)} at the end: it is held at both ends.",
     "The page does not follow the year: when your year ends and what is counted are for a qualified Hanafi scholar.",
     "F90", ["ZYEAR"], "SCHOLAR",
     "Fatwa: nisab must be held at the beginning and end of the lunar year; a mid-year dip does not cancel it (footnote).")

# ---------------------------------------------------------------------------------------------------------------- module 8
card(8, "invoice and receipt", "Invoice and receipt",
     "An invoice asks for payment: it says what the customer owes. A receipt is the proof that he paid, and for what.",
     f"Goods of {n(15000)} are given on credit: an invoice for {n(15000)} now; when he pays {n(15000)} next week, a receipt for {n(15000)}.",
     "A counter sale paid on the spot: one bill serves as both.",
     "F43;F51", ["BGRCPT", "BGINV"], "-",
     "Pages: an invoice asks for payment, a receipt records what was bought and paid; a retail invoice often doubles as the receipt.")

q_ = 50 * 3200 + 4000
assert 50 * 3200 == 160000 and q_ == 164000
card(8, "quotation", "Quotation",
     "A quote is a written price offer saying what is included, the terms and the day it expires. If the customer accepts it, it becomes an agreement.",
     f"A quote: 50 bags at {n(3200)} = {n(50 * 3200)} plus delivery {n(4000)}, valid to the 20th. Accepted, he owes {n(q_)} at that price.",
     "After the expiry day the price may change.",
     "F120", ["BGQUOTE"], "-",
     "Page: a clear, complete statement of price and terms that becomes a binding contract on acceptance, with an expiry date and itemised costs.")

short = 6 * 2000
assert 100 * 2000 == 200000 and 94 * 2000 == 188000 and short == 12000
card(8, "checking a delivery", "Check goods when they arrive",
     "When a delivery arrives, count and check it against the order and the supplier's bill, and write down any shortage or damage before you accept or pay. Tell the supplier the difference straight away.",
     f"Ordered 100 cartons at {n(2000)} ({n(200000)}): 96 arrive, 2 damaged, so 94 are accepted ({n(94 * 2000)}); the bill for 100 is {n(short)} too high.",
     "Supplier terms decide what he takes back or credits.",
     "F79;F80;F81", ["WHO"], "-",
     "WHO: on arrival staff verify quantity, quality and documents, record discrepancies and issue a goods received note.")

card(8, "faulty goods and change of mind", "Faulty goods and change of mind",
     "When goods are faulty, a fair shop repairs, replaces or refunds. When a customer only changed his mind, a refund is due only if the shop's own policy says so, so keep your policy clear and follow it.",
     f"A pump of {n(4000)} leaks: replace it or refund {n(4000)}. An unopened {n(4000)} item returned only because he changed his mind: follow your own policy.",
     "This is general guidance. Local law and your supplier's terms decide your case.",
     "F109;F113", ["ACCC"], "-",
     "Page: a business must remedy faulty goods; change of mind earns no statutory remedy, but a shop must follow its own change-of-mind policy.")

pts_sp = 20000
pts = pts_sp / 100 * 2
reward = pts * 1
gp_sale = pts_sp * 0.15
assert pts == 400 and gp_sale == 3000 and round(reward / gp_sale, 3) == 0.133
card(8, "loyalty points cost", "Loyalty points are a promised discount",
     "Points are a discount you promise now and give later, so when they are used they come out of your margin. Choose a reward you can pay from the profit of the sales.",
     f"2 points per 100 spent, each point worth 1 rupee: a customer spending {n(pts_sp)} earns {n(pts)} points. On goods with 15 percent margin ({n(gp_sale)} profit) the reward takes about 13 percent of that profit.",
     "Points a customer never uses cost nothing; a card or receipt he loses loses his points.",
     "F47;F101", ["PSULOY", "UMDLOY"], "-",
     "Pages: rewards are discounts or coupons tied to spending; a program has costs to check; lost cards or receipts lose accumulated value.")

card(8, "product code and barcode (GTIN)", "Product code and barcode",
     "A barcode carries a product number (GTIN) that is unique to one product. Give each size and pack its own number, so a scan finds the right item and price.",
     f"A 1-litre and a 5-litre bottle of the same oil have two different numbers; scanning the 5-litre bottle charges its own price of {n(2400)}, not the litre's.",
     "Loose goods and the shop's own packs have no GS1 number: give them your own code.",
     "F55", ["GS1"], "-",
     "Page: a GTIN is the number under a barcode, unique and global, so one number identifies one product (also called UPC or EAN).")

card(8, "cost-plus sale (murabaha)", "Cost-plus sale",
     "In a cost-plus sale (murabaha) the seller tells the buyer his cost and the profit he adds, and the price is the cost plus that profit. It is the app's markup on cost, told openly.",
     f"Cost {n(1000)}, told to the buyer, plus an agreed profit of {n(100)}: the price is {n(1100)}, a markup of {100 / 1000 * 100:.0f} percent.",
     "What may be counted in the cost and how the sale is made are for a qualified Hanafi scholar.",
     "F67", ["SBPGLOSS"], "SCHOLAR",
     "SBP glossary: murabaha is a sale where the seller discloses his cost and an agreed profit.")


# ---------------------------------------------------------------------------------------------------------------- build
def build():
    counters = {}
    rows = []
    start = {1: 105, 2: 207, 3: 304, 4: 405, 5: 505, 6: 604, 7: 704, 8: 804}
    for c in CARDS:
        m = c["module"]
        counters[m] = counters.get(m, start[m] - 1) + 1
        cid = f"K{counters[m]}"
        names = [S[k][0] for k in c["srcs"]]
        urls = [S[k][1] for k in c["srcs"]]
        tiers = [str(S[k][2]) for k in c["srcs"]]
        rows.append(dict(id=cid, module=str(m), concept=c["concept"], title=c["title"], definition=c["definition"],
                         example=c["example"], exception=c["exception"], formula_id=c["formula"], source=" | ".join(names),
                         source_url=" | ".join(urls), source_tier=" | ".join(tiers), date_read=DAY, reviewed_by="pending",
                         status="DRAFT", review_date="-", flag=c["flag"], supports=c["supports"]))
    return rows


def write(rows):
    lines = ["\t".join(COLUMNS)]
    for r in rows:
        lines.append("\t".join(r[c] for c in COLUMNS))
    OUT_TSV.write_text("\n".join(lines) + "\n", encoding="utf-8")

    by = {}
    for r in rows:
        by[r["module"]] = by.get(r["module"], 0) + 1
    urls = {u for r in rows for u in r["source_url"].split(" | ")}
    md = ["# Knowledge card candidates K5 (Marhala 5), 16 Dec 2026", "",
          f"{len(rows)} new draft cards for the 8 modules (the 30 existing cards K101..K803 are untouched, so the set would grow from 30 to {30 + len(rows)}). "
          "Nothing here is in `atoms.tsv` or `strings.xml`: the cards enter the app only after a training run. "
          f"{len(urls)} different source pages were opened with WebFetch on 16 Dec 2026 and each card's line below says what the page backs "
          "(a few answers came from the tool's stored copy of the page; the Sales Tax Act was read in its first 200,000 characters, which hold every section used). "
          "The wording is the app's own; no source text is copied. Every example figure is computed and asserted in "
          "`scripts/k5_build_candidates.py`; the fields pass `scripts/check_knowledge_candidates.py` (with `--self-test`, 18 planted faults).",
          "", "Per module: " + ", ".join(f"module {m}: {by[m]}" for m in sorted(by)) + ".", "",
          "The TSV has the columns of `atoms.tsv`, but `title`, `definition`, `example`, `exception` hold the words (the string keys are made "
          "when a card goes in). `flag`: SCHOLAR (riba, Zakat, a Shariah ruling), TAX (tax words, never a rate), `-` none. "
          "Tiers: 1 law or regulator, 2 government or public body, 3 university, 4 professional or fatwa site.", "",
          "| id | title | source | tier | what the source page supports | flag |", "|---|---|---|---|---|---|"]
    for r in rows:
        md.append(f"| {r['id']} | {r['title']} | {r['source']} | {r['source_tier'].replace(' | ', '/')} | {r['supports']} | {r['flag']} |")
    sch = [r for r in rows if r["flag"] == "SCHOLAR"]
    tax = [r for r in rows if r["flag"] == "TAX"]
    md += ["", "## Cards needing the owner's or a scholar's look", "",
           "### Scholar (a qualified Hanafi scholar answers the Shariah part; the card's own line says so)", ""]
    for r in sch:
        md.append(f"- {r['id']} {r['title']}")
    md += ["", "### Tax words (words only, never a rate; each card tells the reader to verify with the FBR)", ""]
    for r in tax:
        md.append(f"- {r['id']} {r['title']}")
    md += ["",
           "### Owner decisions and honest limits",
           "",
           "1. The flag value TAX is new. `check_knowledge_atoms.py` knows only `-` and lowercase `scholar` (FLAGS), so before any card goes into "
           "`atoms.tsv` the checker must learn TAX (and the card's own tax line key), or these cards use `-` and carry the line in the exception.",
           "2. Foreign sources for general business ideas. Pakistani sources exist only for the tax words (FBR, Sales Tax Act, circular), cheques "
           "(Negotiable Instruments Act, SBP circular) and Islamic terms (SBP glossary). For gross profit, cash flow, stock, credit and similar ideas I "
           "found no Pakistani public page that explains them: SMEDA's public guides are five unrelated ones, SECP and SBP have none on these. The "
           "cards use BDC (Canada), business.gov.au and ATO (Australia), universities and extension services, WHO. Same standing as the 30 existing cards.",
           "3. Card parts that are the app's own, not the source's: K308/K309 days formulas (source defines the idea only), K313 and K406 (idea only), "
           "K808 (source says rewards are discounts and cost something; the margin arithmetic is the app's), K213 break-even in rupees (the source gives the formula).",
           "4. K512 says this app adds no charge to a due however long it is late. I found no such code in the shared and app Kotlin (only the Qarz-e-Hasna "
           "comment in Entities.kt that says none may be applied to it). The owner should confirm this promise before the card goes in.",
           "5. K215 (discount for paying early) and K515 (credit sale price) are flagged SCHOLAR because the existing K803 was: a price that differs with the time of payment.",
           "6. K611 (Tier-1 retailer): the FBR FAQ page shows no date and these criteria changed more than once; check against the FBR's current notice before release.",
           "7. K505 and K506 use an Australian tax page for the principle (genuinely bad, not merely doubtful; recorded in writing). Pakistan's tax treatment was not checked, so both carry TAX and say it is the tax office's rule.",
           "8. K411 (carrying cost) uses a 10 to 30 percent range from a farm-supply extension paper and the words 'money held up in stock'; it says nothing of interest or the cost of borrowing.",
           "9. K707 (debts on the Zakat page): the app subtracts everything the shop owes, the fatwa subtracts only loans used for zakatable goods; the card says so and sends the question to the scholar. This is a gap in the Zakat page worth the owner's thought.",
           "10. Tier 4 only: the Zakat cards K704-K708 (fatwa sites) and none other; all are SCHOLAR. K107 mixes AccountingCoach (tier 4) with BDC (tier 2).",
           "",
           "### Dropped, and why",
           "",
           "- Dispute on a due: the Business Victoria page only points to outside dispute bodies; no support for a card.",
           "- Credit until harvest (season credit): the World Bank input-finance paper names supplier credit and the harvest lag only in passing, without how repayment works.",
           "- Operating profit / operating expenses as a separate card: overlaps gross profit, net profit and fixed cost.",
           "- Quote against estimate: the page does not discuss estimates, so only the quote card was kept.",
           "- Invoice against bill, receipt: the first search hits were commercial blogs (tier 5); the government pages of business.gov.au were used instead.",
           "- Loyalty points: the first hits were Shopify blog pages (tier 5); two extension pages were used instead.",
           "- Price endings (.99 and the like), volume rebate or scheme slab, opening balance, withholding agent's certificate: no usable tier 1-3 page found, or the page did not say it (the FBR withholding page does not mention a certificate).",
           "- Drawer count over or short as its own card: the app's day close and the existing cards already cover it.",
           ""]
    OUT_MD.write_text("\n".join(md) + "\n", encoding="utf-8")


if __name__ == "__main__":
    rows = build()
    write(rows)
    print(len(rows), "cards written")
