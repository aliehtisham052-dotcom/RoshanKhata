# Knowledge source replacements: summary (Track D2, 19 Dec 2026)

Data: `docs/knowledge-source-replacements.tsv` (71 rows, one per card). PROPOSALS ONLY: no card, code, string or test was changed. Scope: every card whose worst source in `docs/knowledge-licence-register.tsv` is NEEDS_PERMISSION (57 cards) or SKIP_REPLACE (14 cards). That is 65 cards in `shared/hudhud/knowledge/atoms.tsv` and 6 candidate-only cards (K215, K704 to K708).

Method and limits. Every licence below was read from the publisher's own page with the web tool on 2026-12-19; most tool answers were the tool's stored copies dated 11 to 19 Dec (shown in the notes of the TSV where it matters). The shell had no network, so nothing was downloaded. Pages the tool could not fetch (OCC terms and booklet, business.qld.gov.au copyright page, food.gov.uk copyright page, ATO online-services copyright page) are marked UNKNOWN or UNVERIFIED, never guessed. IRS Publications 334, 538 and 583 are long: the tool read the first part only, so "average cost" (p538) and the "Advance payments" and "Sales returns" bodies (p334) are UNKNOWN. No source text is copied; facts are compared by short paraphrase. Not legal advice; the owner decides.

## Counts per action (71 cards)

| Action | Cards | Meaning |
|---|---|---|
| REPLACE_SOURCE | 35 | Same idea, swap the citation to an open page (20 HIGH, 11 MEDIUM, 4 LOW confidence) |
| REWRITE_FROM_SOURCE | 24 | New page supports only part of the card; reword to what the page states (7 MEDIUM, 17 LOW) |
| DROP | 10 | No open page found that supports the claim (see list below) |
| ASK_PUBLISHER | 2 | K104 (OCC), K809 (GS1): no open alternative found, ask or verify |

Does the new page state the same fact: YES 26, PARTLY 31, NO 10, UNKNOWN 4.

Cohorts asked for:

- BDC-sourced, 22 cards (K101 K102 K103 K105 K106 K107 K109 K112 K113 K207 K208 K209 K211 K217 K304 K305 K306 K308 K309 K313 K403 K405): 20 REPLACE_SOURCE, 2 REWRITE_FROM_SOURCE (K103, K107). Fact match: 17 YES, 4 PARTLY, 1 UNKNOWN (K217). BDC can be removed from the app entirely without a permission request if the owner accepts these. The workhorse is one page, business.gov.au "Key financial terms" (CC BY 3.0 AU), used on 14 cards.
- NC-SA book cards (eCampusOntario x3, Regina, Penn State; SKIP_REPLACE, 14 cards): 5 REPLACE_SOURCE, 9 REWRITE_FROM_SOURCE. The pure arithmetic cards (margin, markup, selling price from margin, discounts) have no government or CC BY page that states the formula the card gives; the only CC BY pages found (Curtis Brown Jr., Bob Danielson) cover markup and cost-plus pricing partly. These rows are LOW confidence: the formula is plain arithmetic that the app may keep as its own worked example, but a person must decide how the source line reads.
- University extension and similar pages with no licence (NEEDS_PERMISSION): 5 are DROP (K406, K407, K410, K502, K808), the rest are re-sourced to government or CC BY pages, mostly Business Queensland (see risks).
- Fatwa pages (K701 to K708): 2 re-sourced to a Pakistani Act (K701, K702), 1 rewritten from it (K704), 5 DROP (K703, K705, K706, K707, K708). All need a scholar anyway.

## Sources proposed, and how safe each is

| Source | Licence read | Cards | Risk |
|---|---|---|---|
| business.gov.au (Key terms, cash flow, inventory, debt, pricing pages) | Creative Commons Attribution 3.0 Australia, from business.gov.au/legal-notices/copyright; the individual pages show only a Commonwealth of Australia copyright line, so keep that copyright URL in the credits | 25 rows | LOW |
| Touro Corporate Finance (Bigel) 9.3, 9.20, 10.3 | CC BY 4.0, read on each page | 10 | LOW |
| GOV.UK pages (HMRC BIM33135, self-employed records, late payments) | Open Government Licence v3.0, stated on each page | 3 | LOW |
| IRS Publications 334, 538, 583 | No licence: IRS says federal-employee content is not copyrighted; credit requested, not required; third-party material excluded | 8 rows | LOW (US tax content, general ideas only) |
| ATO depreciating assets page | No named licence; ATO copyright page allows copying and adapting, no implied endorsement | K109, K313 | MEDIUM |
| Business Queensland (break-even, stock control, credit risk, chasing debtors) | The central Queensland Government copyright page says CC BY 4.0, but business.qld.gov.au's own copyright page could not be fetched and the pages show only a State of Queensland footer | K213 K403 K405 K408 K411 K501 K508 K509 (and the DROP K406) | MEDIUM: verify before relying |
| Food Standards Agency stock-control pack | OGL v3.0 is stated on the GOV.UK pack page; the PDF itself shows no licence | K404 K413 K806 | MEDIUM (food only) |
| ACCC rounding page | The page shows no licence line; Track D read CC BY 4.0 on another ACCC page | K218 | MEDIUM |
| Curtis Brown Jr. (CC BY 4.0), Bob Danielson/Lumen (CC BY) | as stated | K201 K202 K203 K206 K216 | LOW licence risk, LOW fit |
| KP Zakat and Ushr Act 2011, Agricultural Pesticides Rules 1973 | None named (law text); KP text is OCR-garbled | K701 K702 K704, K802 K806 | UNKNOWN reuse terms; same treatment as the Acts already in the register |

Traps found while checking (do not use): business.govt.nz is CC BY-NC 4.0 (non-commercial). BCcampus Business Mathematics is CC BY-NC 4.0. LibreTexts Business Math (Olivier) is CC BY-NC-SA 4.0. The pressbooks.pub "Supply Chain Management - An Integrated Approach" (Shah) is all rights reserved. OpenStax was NOT used or proposed (the atoms.tsv header bars it; its Accounting book was not re-checked here). The HMRC BIM33115 and BIM33135 pages do not name FIFO or average cost.

## Attribution block to add if these replacements are accepted (owner to approve wording)

- business.gov.au: credit Commonwealth of Australia (copyright notice, year 2020), business.gov.au, Creative Commons Attribution 3.0 Australia; logos and third-party content excluded; state that the app reworded the ideas.
- Touro: Kenneth S. Bigel, Corporate Finance, Touro University, CC BY 4.0.
- GOV.UK: "Contains public sector information licensed under the Open Government Licence v3.0."
- State of Queensland (Business Queensland), CC BY 4.0, only after the site's own copyright page is read.
- IRS and ATO: a plain source credit line; no endorsement claim.

## Cards needing a Shariah check (flag only, not ruled on)

SHARIAH (9): K215, K701, K702, K703, K704, K705, K706, K707, K708. A qualified Hanafi scholar must approve every one; the Act text I found is a state deduction law, not a ruling for a shop owner's own Zakat.

## Cards needing a Pakistani-law check (flag only, not ruled on)

PK_LAW (10): K111 (record keeping duty: Sales Tax Act 1990 and Income Tax Ordinance 2001), K218 (cash rounding of a bill), K404 and K413 (expiry and stock rotation, only food guidance found), K802 and K806 (Agricultural Pesticides Rules 1973: expiry date on labels, dealers not to accept unlabelled stock), K701, K702, K704, K707 (Zakat Act is Khyber Pakhtunkhwa's; the owner's province is Punjab, whose 2018 Act text was not opened).

## Cards that cannot be saved (DROP): 10

K406 safety stock, K407 counting a few items often (business.gov.au says the opposite: do not stocktake too often), K410 ABC grouping, K502 ageing of dues, K808 loyalty points cost (ACCC page does not say it), K703 doubtful debts, K705, K706, K707, K708 (Zakat details with no open source; the last four are candidates and not in the app). Each could return only if a person supplies an approved source (for the Zakat ones, the scholar). Option for the four stock and dues cards: ask the publisher or write the card as the app's own help text with no external source, if the source rule allows it.

## ASK_PUBLISHER: 2

- K104 credit concentration: OCC Comptroller's Handbook booklet. The OCC pages could not be fetched; US federal agency material is normally not copyrighted but that was not read from OCC. The register also shows the PDF is Version 2.0 (Oct 2020) while the card says v3.0 (Sep 2026): correct the card citation.
- K809 GTIN: GS1 support page, no licence line found; ask GS1 (or GS1 Pakistan) or re-source.

## Follow-up checks before any card is changed

1. Read the business.qld.gov.au copyright page (or ask Business Queensland) before using the 9 rows that depend on it.
2. Read the rest of IRS Pub 538 (average cost, K409) and the "Advance payments" and "Sales returns and allowances" bodies of Pub 334 (K507, K217).
3. Open the Punjab Zakat and Ushr Act 2018 from the Punjab laws site and check the 612.36 g and 87.48 g figures (the KP text showed 612.32 in OCR).
4. Person review is still needed on every rewritten card; an AI review is not a person's review.
5. No card was edited; applying any row needs a separate task and a run of scripts/check_knowledge_atoms.py.

## Permission request to BDC (ready to send; fill the placeholders)

Subject: Request for written permission to cite and reference BDC glossary content

Dear BDC team,

I am writing on behalf of Innovation 313, which publishes a small-business bookkeeping app for shopkeepers. The app has short help cards that explain basic business words (for example receivables, payables, working capital and inventory). We would like to cite BDC as a source on those cards, and to use the ideas in our own words.

We understand that your terms of use ask for prior written authorisation for public or commercial use of your content. We are therefore asking for your written permission to:

1. Name BDC and link to the pages listed below as the source of the ideas on our help cards.
2. Use facts and definitions from those pages, expressed in our own words (we do not copy your text).
3. Do so in an app that is distributed to the public, including on a commercial basis.

Pages we refer to:

- https://www.bdc.ca/en/articles-tools/entrepreneur-toolkit/templates-business-guides/glossary/accounts-receivable
- https://www.bdc.ca/en/articles-tools/entrepreneur-toolkit/templates-business-guides/glossary/accounts-payable
- https://bdc.ca/en/i-am/newcomer-entrepreneur/glossary
- https://www.bdc.ca/en/articles-tools/entrepreneur-toolkit/templates-business-guides/glossary/depreciation
- https://bdc.ca/en/articles-tools/entrepreneur-toolkit/templates-business-guides/glossary/revenue
- https://www.bdc.ca/en/articles-tools/entrepreneur-toolkit/templates-business-guides/glossary/working-capital
- https://bdc.ca/en/articles-tools/operations/inventory-management/inventory-management-cost-reduction

If permission is given, please tell us the credit line you would like us to show, and any conditions. If you cannot give permission, we will remove BDC as a source. Please reply to [SUPPORT EMAIL ADDRESS].

Thank you for your time.

Kind regards,
[SENDER NAME], Innovation 313
[DATE]
