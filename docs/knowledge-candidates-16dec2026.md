# Knowledge card candidates K5 (Marhala 5), 16 Dec 2026

73 new draft cards for the 8 modules (the 30 existing cards K101..K803 are untouched, so the set would grow from 30 to 103). Nothing here is in `atoms.tsv` or `strings.xml`: the cards enter the app only after a training run. 48 different source pages were opened with WebFetch on 16 Dec 2026 and each card's line below says what the page backs (a few answers came from the tool's stored copy of the page; the Sales Tax Act was read in its first 200,000 characters, which hold every section used). The wording is the app's own; no source text is copied. Every example figure is computed and asserted in `scripts/k5_build_candidates.py`; the fields pass `scripts/check_knowledge_candidates.py` (with `--self-test`, 18 planted faults).

Per module: module 1: 9, module 2: 12, module 3: 10, module 4: 9, module 5: 11, module 6: 10, module 7: 5, module 8: 7.

The TSV has the columns of `atoms.tsv`, but `title`, `definition`, `example`, `exception` hold the words (the string keys are made when a card goes in). `flag`: SCHOLAR (riba, Zakat, a Shariah ruling), TAX (tax words, never a rate), `-` none. Tiers: 1 law or regulator, 2 government or public body, 3 university, 4 professional or fatwa site.

| id | title | source | tier | what the source page supports | flag |
|---|---|---|---|---|---|
| K105 | What the shop owns and owes | Business Development Bank of Canada (BDC), Financial glossary for entrepreneurs | 2 | Page defines an asset as whatever the business owns (receivables included) and liabilities as its debts and obligations. | - |
| K106 | What is left for the owner | Business Development Bank of Canada (BDC), Financial glossary for entrepreneurs | 2 | Page calls equity the business's net worth (owns minus owes) and retained earnings the profit kept in the business. | - |
| K107 | Capital and drawings | AccountingCoach, What is meant by owner's draws | Business Development Bank of Canada (BDC), Financial glossary for entrepreneurs | 4/2 | AccountingCoach: a sole owner's draws are not an expense and reduce owner's equity. BDC: a sole proprietor answers personally for all liabilities. | - |
| K108 | Written when sold or when paid | business.gov.au (Australian Government), Choose between cash and accrual accounting | 2 | Page contrasts recording income and expenses when paid (cash) with when they occur (accrual), with a sale invoiced before payment as the example. | - |
| K109 | Depreciation | Business Development Bank of Canada (BDC), Glossary: depreciation | eCampusOntario, Intermediate Financial Accounting, 10.2 Depreciation calculations | 2/3 | BDC: cost of a physical asset spread over its useful years. eCampusOntario: straight line is (cost - residual value) / useful life, life set by planned use. | - |
| K110 | Your book and the bank's | National Institute of Open Schooling (India), Accountancy, chapter 8 Bank Reconciliation Statement | 3 | Chapter explains a reconciliation statement and lists causes: cheques issued not yet presented, deposits not yet collected, bank charges, dishonoured cheques, errors. | - |
| K111 | Keep the paper behind the entry | Canada Revenue Agency, Business records | 2 | Page says to keep originals such as invoices, receipts, bank slips and statements to support what is written, and for a number of years. | - |
| K112 | Sales are not profit | Business Development Bank of Canada (BDC), Glossary: revenue | Business Development Bank of Canada (BDC), Financial glossary for entrepreneurs | 2/2 | BDC: revenue is total earned from sales before expenses, and differs from cash because customers often pay later; glossary defines net profit. | - |
| K113 | Profit report and balance sheet | Business Development Bank of Canada (BDC), Financial glossary for entrepreneurs | 2 | Glossary: income statement shows profit or loss over a period; balance sheet is a snapshot of what is owned, owed and the owners' equity. | - |
| K207 | Gross profit | Business Development Bank of Canada (BDC), Financial glossary for entrepreneurs | 2 | Glossary: gross profit is revenue minus the direct costs of the product; overhead, taxes and interest are not yet included. | - |
| K208 | Net profit | Business Development Bank of Canada (BDC), Financial glossary for entrepreneurs | 2 | Glossary: net profit is total income minus all expenses, also called the bottom line. | - |
| K209 | Cost of goods sold | Business Development Bank of Canada (BDC), Financial glossary for entrepreneurs | 2 | Glossary: cost of goods sold is the direct cost of making or delivering what was sold, such as materials and labour. | - |
| K210 | Cost with carriage | Penn State open textbook (Accounting 211), 2.5 Shipping terms | 3 | Page says shipping cost the buyer pays to receive goods is part of the inventory cost until sold; paid by buyer or seller by shipping terms. | - |
| K211 | Fixed cost | University of Missouri Extension, Break-even Pricing, Revenue and Units (G648) | Business Development Bank of Canada (BDC), Financial glossary for entrepreneurs | 3/2 | Missouri: fixed costs stay the same whatever the volume (rent, insurance, full-time pay). BDC: steady overhead such as rent. | - |
| K212 | Variable cost | University of Missouri Extension, Break-even Pricing, Revenue and Units (G648) | 3 | Missouri: variable costs rise and fall with volume (materials, packaging, shipping, part-time wages). | - |
| K213 | Break-even in rupees | University of Missouri Extension, Break-even Pricing, Revenue and Units (G648) | 3 | Missouri: break-even revenue = fixed costs / (1 - variable cost per unit / price); lowering the price raises the revenue needed. | - |
| K214 | Supplier's trade discount | eCampusOntario, Finance Math, 7.1 Trade discounts | 3 | Page: a trade discount is a deduction from list price to supply-chain buyers; net price is list price times (1 - discount rate). | - |
| K215 | Discount for paying early | eCampusOntario, Finance Math, 7.2 Cash discounts | eCampusOntario, Business and Financial Math, 1.2 Invoices, terms of payment and cash discounts | 3/3 | Both pages define a cash discount as a reduction for paying within a set period, with 2/10, n/30 style terms and the discount period. | SCHOLAR |
| K216 | Price from cost and margin | eCampusOntario, Business and Financial Math, 1.3 Markup | 3 | Page defines markup on cost and on selling price; its worked example solves price from cost and a margin on price (S = C + rate x S). | - |
| K217 | Net sales | Business Development Bank of Canada (BDC), Glossary: revenue | 2 | Page defines gross revenue (price times units) and net revenue after discounts, allowances and returns. | - |
| K218 | Round the total, not each line | Canada Revenue Agency, GI-131 Phasing out of the penny (rounding of cash totals) | 2 | Page: only cash payments are rounded, the final amount not individual items; electronic payments are not rounded (rule written for cents). | - |
| K304 | Working capital | Business Development Bank of Canada (BDC), Glossary: working capital | Business Development Bank of Canada (BDC), Financial glossary for entrepreneurs | 2/2 | BDC: working capital is current assets minus current liabilities; glossary names inventory and receivables as current assets. | - |
| K305 | Quick money | Business Development Bank of Canada (BDC), Financial glossary for entrepreneurs | 2 | Glossary: liquidity is the ability to raise cash for current debts; quick assets are cash and receivables, leaving out inventory. | - |
| K306 | Cash flow | Business Development Bank of Canada (BDC), Financial glossary for entrepreneurs | 2 | Glossary: cash flow is the net movement of cash in and out, positive when more comes in than goes out. | - |
| K307 | A plan of money in and out | business.gov.au (Australian Government), Plan your cash flow | 2 | Page: a cash flow statement records money in and out so bills can be met on time; update regularly; include payments and due dates. | - |
| K308 | Days customers take to pay | Business Development Bank of Canada (BDC), Financial glossary for entrepreneurs | 2 | Glossary: the average number of days a company takes to be paid by customers (the shop's formula here is the app's own). | - |
| K309 | Days you take to pay suppliers | Business Development Bank of Canada (BDC), Financial glossary for entrepreneurs | 2 | Glossary: the average number of days a company takes to pay its suppliers (the shop's formula here is the app's own). | - |
| K310 | Supplier terms: net 30 | eCampusOntario, Business and Financial Math, 1.2 Invoices, terms of payment and cash discounts | eCampusOntario, Finance Math, 7.2 Cash discounts | 3/3 | Pages: payment terms give days until the balance is due; the count may start from invoice date, end of month (EOM) or goods receipt (ROG). | - |
| K311 | Plan the cash for the season | business.gov.au (Australian Government), Plan your cash flow | Oklahoma State University Extension, Inventory Control for Farm Supply Cooperatives | 2/3 | business.gov.au: update the statement to spot seasonal trends and prepare for busy and quiet periods. OSU: plan seasonal stock builds from past sales. | - |
| K312 | Put known bills aside | business.gov.au (Australian Government), Plan your cash flow | 2 | Page advises a separate bank account and setting money aside regularly to pay what is owed on time. | - |
| K313 | Lasting things and used-up things | Business Development Bank of Canada (BDC), Financial glossary for entrepreneurs | 2 | Glossary: fixed assets are long-term physical assets such as equipment; operating expenses are the costs of running the business (rent, utilities). | - |
| K405 | Stock turnover | Oklahoma State University Extension, Inventory Control for Farm Supply Cooperatives | Business Development Bank of Canada (BDC), Financial glossary for entrepreneurs | 3/2 | OSU: turnover is cost of goods sold / average inventory, with different normal ranges by product. BDC: how often stock is sold and replaced. | - |
| K406 | The cushion: empty shelf or tied-up money | NC State University, Supply Chain Resource Cooperative, Safety stock | 3 | Page: safety stock covers uncertainty in demand or lead time; a higher service level lowers stockout risk and raises average inventory. | - |
| K407 | Count a few items often | World Health Organization, e-Manual, warehousing and inventory management policy | Oklahoma State University Extension, Inventory Control for Farm Supply Cooperatives | 2/3 | WHO: full physical count at least yearly, routine spot counts for high-risk items. OSU: periodic counts and counting a part of stock on a rotating schedule. | - |
| K408 | Stock missing between book and shelf | Oklahoma State University Extension, Inventory Control for Farm Supply Cooperatives | business.gov.au (Australian Government), Prepare for a stocktake | 3/2 | OSU: shrinkage comes from damage, theft, obsolescence and record errors. business.gov.au: counting stock can reveal theft or gaps. | - |
| K409 | Oldest cost first or average cost | University of Regina open textbook, Introduction to Financial Accounting, inventory cost flow (FIFO and weighted average) | University of Colorado Controller, Valuing inventory | 3/3 | Regina: FIFO leaves newest costs in stock, average divides total cost by units; FIFO gives lower cost and higher profit when costs rise. Colorado: apply the method consistently. | - |
| K410 | Which items must never run out | Oklahoma State University Extension, Inventory Control for Farm Supply Cooperatives | 3 | OSU: items sorted by sales share and turnover; A are high-turnover staples kept in stock, B monitored, C reduced or dropped. | - |
| K411 | Holding stock costs money | Oklahoma State University Extension, Inventory Control for Farm Supply Cooperatives | 3 | OSU: holding inventory costs roughly 10 to 30 percent of its value a year (storage, insurance, taxes, money tied up). | - |
| K412 | Stock for the season | Oklahoma State University Extension, Inventory Control for Farm Supply Cooperatives | 3 | OSU: find seasonal items from past sales, plan the build and cutoff dates; running out of seasonal items before the season ends is acceptable. | - |
| K413 | Goods near their expiry day | World Health Organization, e-Manual, warehousing and inventory management policy | 2 | WHO: expired or rejected items are separated and disposed of with approvals recorded; expiry is limited by selling the earliest-expiry batch first. | - |
| K505 | Bad debt | Australian Taxation Office, Deductions for unrecoverable income (bad debts) | 2 | Page: a debt is bad when genuinely so, not merely doubtful, after reasonable commercial attempts; reminders and contact attempts are evidence. | TAX |
| K506 | Writing off a debt | Australian Taxation Office, Deductions for unrecoverable income (bad debts) | 2 | Page: writing off means deciding and recording it in writing, e.g. removing the debt from the account; it must not be waived or forgiven. | TAX |
| K507 | Advance from a customer | University of Regina open textbook, Introduction to Financial Accounting, revenue recognition and accruals | 3 | Page: a customer's deposit before delivery is unearned revenue, a liability, moved to revenue when the goods are delivered. | - |
| K508 | Part payment | eCampusOntario, Business and Financial Math, 1.2 Invoices, terms of payment and cash discounts | 3 | Page: a payment, full or partial, within the discount period is credited to the invoice; the invoice shows terms and amounts. | - |
| K509 | Credit terms in writing | Small Business Development Corporation, Western Australia, Providing credit to customers | 2 | Page: have terms in writing and signed, a credit application with referees that you contact, tell the customer the limit and do not let him exceed it. | - |
| K510 | Post-dated cheque | Negotiable Instruments Act 1881 (text on the State Bank of Pakistan site) | 1 | Act s.21C: a post-dated cheque is not invalid by that fact unless the dating has an illegal purpose; s.84 treats late presentment. | - |
| K511 | Bounced cheque | Negotiable Instruments Act 1881 (text on the State Bank of Pakistan site) | State Bank of Pakistan, BPD Circular Letter No. 22 of 2005 (reasons for returning cheques) | 1/1 | Act s.92-94: dishonour is non-payment on demand, with notice to those to be held liable. SBP circular: banks must state a specific reason on returned cheques. | - |
| K512 | A due does not grow by itself | State Bank of Pakistan, Glossary on Islamic Banking | 1 | SBP glossary: riba is an increase over the principal of a loan without counter-value; riba al-nasiah is interest on delayed payment. | SCHOLAR |
| K513 | Security kept against a due | State Bank of Pakistan, Glossary on Islamic Banking | 1 | SBP glossary: rahn is pledging tangible property as security so the creditor can recover a debt from it. | SCHOLAR |
| K514 | Guarantor | State Bank of Pakistan, Glossary on Islamic Banking | 1 | SBP glossary: kafalah is a third party guaranteeing a debtor's payment, adding a liability toward the creditor. | SCHOLAR |
| K515 | Credit sale, price agreed at the sale | State Bank of Pakistan, Glossary on Islamic Banking | 1 | SBP glossary: bai muajjal is a credit sale where the seller adds an agreed profit to cost and the buyer pays later, in a lump sum or instalments. | SCHOLAR |
| K604 | NTN | Federal Board of Revenue (FBR), Apply for NTN | 2 | Page: NTN is issued on e-enrolment with the Iris portal; for individuals the CNIC serves as NTN, companies and AOPs get a number. | TAX |
| K605 | STRN | Federal Board of Revenue (FBR), Register for Sales Tax (registration number) | Federal Board of Revenue (FBR), Sales Tax Circular No. 03 of 2019 (STRN on invoices) | 2/1 | Registration page: registering gives a Sales Tax Registration Number. Circular 3 of 2019: only STRN holders charge sales tax; NTN is no substitute. | TAX |
| K606 | Which shops must register | Federal Board of Revenue (FBR), Register for Sales Tax (persons to be registered) | 2 | Page lists who must register (importers, wholesalers/dealers/distributors, certain retailers including wholesaler-cum-retailers, some services). | TAX |
| K607 | Tax invoice | Sales Tax Act 1990 (updated to 30 Jun 2026), FBR | 1 | Act s.23: a registered person issues a serially numbered tax invoice at the time of supply, with the listed particulars and value with and without tax. | TAX |
| K608 | Credit note and debit note | Sales Tax Act 1990 (updated to 30 Jun 2026), FBR | 1 | Act s.9: after cancellation, return or a change in value of a supply, a debit or credit note may be issued and output tax adjusted in the return. | TAX |
| K609 | Keeping tax records | Sales Tax Act 1990 (updated to 30 Jun 2026), FBR | 1 | Act s.22 lists the records and where kept; s.24 says six years after the end of the tax period, longer while proceedings are pending. | TAX |
| K610 | Monthly sales tax return | Sales Tax Act 1990 (updated to 30 Jun 2026), FBR | 1 | Act s.2 defines tax period as a month unless notified and the due date as the 15th of the following month; s.26 requires every registered person to file. | TAX |
| K611 | Tier-1 retailer | Federal Board of Revenue (FBR), POS Integration, Frequently Asked Questions | 2 | FAQ: Tier-1 retailers (chain units, mall shops, high electricity bill, wholesaler-cum-retailers, 1,000 sq ft or more) integrate; invoices show an FBR number. | TAX |
| K612 | Active Taxpayer List | Federal Board of Revenue (FBR), Active Taxpayer List (sales tax) | Federal Board of Revenue (FBR), Clarification: taxpayer status (Active Taxpayers List 2025) | 2/2 | Pages: for sales tax the list holds registered persons not blacklisted and without missed returns; the list is built from returns filed, extensions kept. | TAX |
| K613 | No sales tax if not registered | Federal Board of Revenue (FBR), Sales Tax Circular No. 03 of 2019 (STRN on invoices) | 1 | Circular 3 of 2019: unregistered businesses may not add sales tax; an invoice without a valid STRN should show none; customers can ask for one with an STRN. | TAX |
| K704 | Goods for sale on the Zakat page | Darul Iftaa (Leicester), Zakat on business wealth and stock (IslamQA, daruliftaa 8561) | 4 | Fatwa says Zakat is obligatory on merchandise bought for resale, and that goods in production and raw materials are included. | SCHOLAR |
| K705 | Which price for the goods | Darul Ifta Birmingham, Ruling on calculating Zakat on merchandise: cost price or market value | Darul Iftaa (Leicester), Zakat on business wealth and stock (IslamQA, daruliftaa 8561) | 4/4 | Both fatwas: Zakat on merchandise is on market value at the time it is due, not the cost price; one prefers the normal wholesale price. | SCHOLAR |
| K706 | Shelves and tools are not goods for sale | Darul Iftaa (Leicester), Zakat on business wealth and stock (IslamQA, daruliftaa 8561) | 4 | Fatwa: furniture, machinery, buildings and business cars for use are not zakatable; items bought for resale are. | SCHOLAR |
| K707 | What the shop owes on the Zakat page | Darul Iftaa (Leicester), Zakat and the subtraction of loans (IslamQA, daruliftaa 8382) | 4 | Fatwa: debts owed are subtracted from zakatable assets; a loan for zakatable goods is subtracted, a loan for machinery or buildings is not. | SCHOLAR |
| K708 | The Zakat year | Darul Ifta Birmingham, Zakat: nisab at the end of the year (IslamQA 245009) | 4 | Fatwa: nisab must be held at the beginning and end of the lunar year; a mid-year dip does not cancel it (footnote). | SCHOLAR |
| K804 | Invoice and receipt | business.gov.au (Australian Government), Receipts and proof of purchase | business.gov.au (Australian Government), How to invoice | 2/2 | Pages: an invoice asks for payment, a receipt records what was bought and paid; a retail invoice often doubles as the receipt. | - |
| K805 | Quotation | business.gov.au (Australian Government), Prepare quotes | 2 | Page: a clear, complete statement of price and terms that becomes a binding contract on acceptance, with an expiry date and itemised costs. | - |
| K806 | Check goods when they arrive | World Health Organization, e-Manual, warehousing and inventory management policy | 2 | WHO: on arrival staff verify quantity, quality and documents, record discrepancies and issue a goods received note. | - |
| K807 | Faulty goods and change of mind | Australian Competition and Consumer Commission, Repair, replace, refund, cancel | 2 | Page: a business must remedy faulty goods; change of mind earns no statutory remedy, but a shop must follow its own change-of-mind policy. | - |
| K808 | Loyalty points are a promised discount | Penn State Extension, Using loyalty programs to attract consumers to value-added businesses | University of Maryland Extension, Retain more customers using loyalty programs | 3/3 | Pages: rewards are discounts or coupons tied to spending; a program has costs to check; lost cards or receipts lose accumulated value. | - |
| K809 | Product code and barcode | GS1, What is a GS1 GTIN | 1 | Page: a GTIN is the number under a barcode, unique and global, so one number identifies one product (also called UPC or EAN). | - |
| K810 | Cost-plus sale | State Bank of Pakistan, Glossary on Islamic Banking | 1 | SBP glossary: murabaha is a sale where the seller discloses his cost and an agreed profit. | SCHOLAR |

## Cards needing the owner's or a scholar's look

### Scholar (a qualified Hanafi scholar answers the Shariah part; the card's own line says so)

- K215 Discount for paying early
- K512 A due does not grow by itself
- K513 Security kept against a due
- K514 Guarantor
- K515 Credit sale, price agreed at the sale
- K704 Goods for sale on the Zakat page
- K705 Which price for the goods
- K706 Shelves and tools are not goods for sale
- K707 What the shop owes on the Zakat page
- K708 The Zakat year
- K810 Cost-plus sale

### Tax words (words only, never a rate; each card tells the reader to verify with the FBR)

- K505 Bad debt
- K506 Writing off a debt
- K604 NTN
- K605 STRN
- K606 Which shops must register
- K607 Tax invoice
- K608 Credit note and debit note
- K609 Keeping tax records
- K610 Monthly sales tax return
- K611 Tier-1 retailer
- K612 Active Taxpayer List
- K613 No sales tax if not registered

### Owner decisions and honest limits

1. The flag value TAX is new. `check_knowledge_atoms.py` knows only `-` and lowercase `scholar` (FLAGS), so before any card goes into `atoms.tsv` the checker must learn TAX (and the card's own tax line key), or these cards use `-` and carry the line in the exception.
2. Foreign sources for general business ideas. Pakistani sources exist only for the tax words (FBR, Sales Tax Act, circular), cheques (Negotiable Instruments Act, SBP circular) and Islamic terms (SBP glossary). For gross profit, cash flow, stock, credit and similar ideas I found no Pakistani public page that explains them: SMEDA's public guides are five unrelated ones, SECP and SBP have none on these. The cards use BDC (Canada), business.gov.au and ATO (Australia), universities and extension services, WHO. Same standing as the 30 existing cards.
3. Card parts that are the app's own, not the source's: K308/K309 days formulas (source defines the idea only), K313 and K406 (idea only), K808 (source says rewards are discounts and cost something; the margin arithmetic is the app's), K213 break-even in rupees (the source gives the formula).
4. K512 says this app adds no charge to a due however long it is late. I found no such code in the shared and app Kotlin (only the Qarz-e-Hasna comment in Entities.kt that says none may be applied to it). The owner should confirm this promise before the card goes in.
5. K215 (discount for paying early) and K515 (credit sale price) are flagged SCHOLAR because the existing K803 was: a price that differs with the time of payment.
6. K611 (Tier-1 retailer): the FBR FAQ page shows no date and these criteria changed more than once; check against the FBR's current notice before release.
7. K505 and K506 use an Australian tax page for the principle (genuinely bad, not merely doubtful; recorded in writing). Pakistan's tax treatment was not checked, so both carry TAX and say it is the tax office's rule.
8. K411 (carrying cost) uses a 10 to 30 percent range from a farm-supply extension paper and the words 'money held up in stock'; it says nothing of interest or the cost of borrowing.
9. K707 (debts on the Zakat page): the app subtracts everything the shop owes, the fatwa subtracts only loans used for zakatable goods; the card says so and sends the question to the scholar. This is a gap in the Zakat page worth the owner's thought.
10. Tier 4 only: the Zakat cards K704-K708 (fatwa sites) and none other; all are SCHOLAR. K107 mixes AccountingCoach (tier 4) with BDC (tier 2).

### Dropped, and why

- Dispute on a due: the Business Victoria page only points to outside dispute bodies; no support for a card.
- Credit until harvest (season credit): the World Bank input-finance paper names supplier credit and the harvest lag only in passing, without how repayment works.
- Operating profit / operating expenses as a separate card: overlaps gross profit, net profit and fixed cost.
- Quote against estimate: the page does not discuss estimates, so only the quote card was kept.
- Invoice against bill, receipt: the first search hits were commercial blogs (tier 5); the government pages of business.gov.au were used instead.
- Loyalty points: the first hits were Shopify blog pages (tier 5); two extension pages were used instead.
- Price endings (.99 and the like), volume rebate or scheme slab, opening balance, withholding agent's certificate: no usable tier 1-3 page found, or the page did not say it (the FBR withholding page does not mention a certificate).
- Drawer count over or short as its own card: the app's day close and the existing cards already cover it.

