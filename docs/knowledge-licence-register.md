# Knowledge licence register: summary (Track D, 19 Dec 2026)

Data: `docs/knowledge-licence-register.tsv` (65 distinct source URLs, one row each; sidecar, no card, code or test changed). Cards covered: 103 = 90 in `shared/hudhud/knowledge/atoms.tsv` (89 ACTIVE, 1 DRAFT) plus 13 candidate-only cards in `docs/knowledge-candidates-16dec2026.tsv` (none of them in the app yet). Not legal advice; the owner decides. Licences were read from the publisher's own page through the web tool on 2026-12-19 (some answers came from the tool's stored copy of the page, dated 15-18 Dec or undated); anything not read is marked UNKNOWN. Licence text is paraphrased, not copied.

How to read the verdicts: MUST_KEEP = cleared as found (open licence with attribution, or a law/regulator fact with the source cited); NEEDS_PERMISSION = all rights reserved, commercial use barred or licence UNKNOWN, so write to the publisher or re-source; SKIP_REPLACE = licence is non-commercial or unaltered-only, replace the source with a CC BY / OGL / public-domain one. Assumption: NC (non-commercial) is treated as NOT met, because the app is distributed under a business brand; the owner can overrule.

## Counts

| Verdict | Source URLs | Cards (worst source decides) |
|---|---|---|
| MUST_KEEP | 25 | 32 |
| NEEDS_PERMISSION | 28 | 57 |
| SKIP_REPLACE | 12 | 14 |
| Total | 65 | 103 |

Of the 90 cards already in `atoms.tsv`: 25 MUST_KEEP, 52 NEEDS_PERMISSION, 13 SKIP_REPLACE. No card cites OpenStax, SMEDA, Wikipedia, World Bank or ILO (checked by grep; `atoms.tsv` header also bars OpenStax).

How cards use sources: the `atoms.tsv` header says every card is the app's own wording with no source text copied, and the candidates note says the same. I did not re-read each card against its page, so "fact or idea only, own wording" is recorded as the stated practice, not re-verified. Facts and ideas are free; only the wording is protected, so the risk is mainly the citation and any close paraphrase.

## Top 5 risks

1. BDC (Business Development Bank of Canada) is the source on 22 cards (22 in the app). Its terms say any public or commercial use of its content needs prior written authorisation. Best fix: re-source to business.gov.au (CC BY 3.0 AU), Touro (CC BY 4.0) or ATO; fallback: write to BDC.
2. Non-commercial share-alike books (eCampusOntario x3, University of Regina, Penn State Accounting 211; all CC BY-NC-SA 4.0) back 13 cards (12 in the app). If the app is ever monetised, the NC term applies. The 14 Dec review already noted eCampusOntario as an owner note.
3. University extension and similar pages with no licence found (Missouri, Oklahoma State, UMD, Penn State Extension, Nebraska, NC State, Colorado, WA Auditor) back 20 cards (20 in the app). No reuse terms were on the pages read, so default copyright applies. Oklahoma State alone backs 7 cards and its page could not be re-opened today.
4. Fatwa pages (IslamQA aggregator and four Darul Ifta sites; all rights reserved) back 8 cards; the Shariah part of those cards also needs a Hanafi scholar. Never copy fatwa wording; the scholar can supply or approve the source.
5. WHO e-Manual (5 cards) has no licence on its page and WHO's policy says commercial use needs permission; the OCC booklet cited on K104 is shown by its own PDF as Version 2.0, October 2020, while the card says v3.0 (Sep 2026): a citation to correct.

Also open: verification gaps (GS1 terms, SBP disclaimer, IslamQA terms, the Oklahoma State PDF and the Sales Tax Act PDF could not be read or re-opened; marked NOT_VERIFIED or PARTIAL in the TSV).

## Cards whose Shariah part needs a qualified Hanafi scholar (flag column; not ruled on here)

- In `atoms.tsv` (flag=scholar, 5): K504, K701, K702, K703, K803.
- Candidates not yet in the app (flag=SCHOLAR, 11): K215, K512, K513, K514, K515, K704, K705, K706, K707, K708, K810.

## Cards still without a person's review

- All 89 ACTIVE cards carry only "claude-review (sources checked)" (30 dated 14 Dec 2026, 59 dated 16 Dec 2026); an AI review is never a person's review, so no card has had a person's review yet.
- K611 is DRAFT with reviewed_by = pending.
- All 13 candidate-only cards (K215, K505, K506, K512-K515, K704-K708, K810) are DRAFT with reviewed_by = pending.
- Total without a person's review: 103 of 103.

## Owner actions in short

1. Decide whether the app counts as commercial (drives all NC rows).
2. Re-source BDC cards (biggest dependency) and NC-SA cards to CC BY / OGL pages, or send permission requests.
3. Add an attribution block to the app credits for the MUST_KEEP open-licence sources: Touro (CC BY 4.0), business.gov.au (CC BY 3.0 AU, credit Commonwealth of Australia 2020), ACCC (CC BY 4.0), GOV.UK/CMA (OGL v3.0), SBA, ATO.
4. Correct the OCC edition on K104.
5. Hand the scholar-flag cards to a Hanafi scholar.
