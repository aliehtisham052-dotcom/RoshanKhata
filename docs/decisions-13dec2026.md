# Decisions and findings, 13 Dec 2026 (Marhala 1 start)

Master plan: "Hudhud: mukammal execution plan" (Claude Doc, 13 Dec 2026), which builds on the Master Document of 12 Dec 2026.
IDs here are `M1-nn`, so they cannot collide with the D-numbers (D88 to D91 exist outside this branch; see M1-08).
Only invented names appear in this file.

## Owner decisions (13 Dec 2026, about 23:05, in chat, tapped yes)

| ID | Decision |
|---|---|
| M1-01 | Marhala 1 starts. No push, APK, MSI or tag without a separate yes. |
| M1-02 | Product boundary: Hudhud is an **Offline Business Copilot**. It covers business and app tasks, multi-turn talk, verified figures and suggested next steps. It is not an open-domain assistant. No cloud assistant; a local SLM is V2 only and optional. |
| M1-03 | Learning signals on the phone are **counts only**: component, guessed kind, confidence bucket, correction flag, clarification count, outcome, error category. No text, names, amounts or numbers. Kept 30 days, with a hard count cap, and the user can clear them at any time. Sharing an example needs a separate opt-in with preview and redaction. |
| M1-04 | A learnt shop word (alias) that goes unused for **6 months** asks for confirmation again before it is used. |

## Findings (measured 13 Dec 2026 on kmp-desktop-16, local head 2609195)

| ID | Finding |
|---|---|
| M1-05 | Catalog vs schema: `shared/hudhud/catalog/catalog.tsv` has 31 `table` rows, and the Room `@Entity` tableNames number 31. The two sets are identical (none missing on either side). The Master Document's "30 tables" was a counting slip. The catalog is right. **Closed.** |
| M1-06 | The current Anthropic Usage Policy (https://www.anthropic.com/legal/aup, effective Dec 8, 2026), under "Do Not Abuse Our Platform", still lists: use outputs to train an AI model ("model scraping" or "model distillation") without prior authorization from Anthropic. The wording matches the row checked on 12 Nov 2026 in `docs/ai-terms-check-30nov2026.md`; only the effective date is new. No new support question is raised (owner's standing instruction); D25 and `docs/evidence-anthropic-fin-chat-02dec2026.md` stand as recorded. |

## Open faults: severity and disposition (Marhala 0 item #41)

| Bug | Severity | Why | Disposition (proposed; owner decides where marked) |
|---|---|---|---|
| BC-931 ("Rafiq ko 500,600 diye" read as 500600) | **High**: wrong amount is a hard zero; Save is the only backstop | A list of two sums looks like a grouped figure | The owner decided on 12 Dec that this **asks**. Build a hold: a comma-grouped figure in an entry sentence asks "ek raqam ya do?". Move it to Marhala 2 or 3 (with the safety-net tests) instead of 6. |
| BC-877 (last invoice of one "Twin Ali Raza" may be the other man's) | **High**: wrong person shown | Invoices keep a name snapshot, not a party link | Short term (Marhala 2 or 3): when the invoice name fits more than one customer, show no last-invoice card, only "is naam ke do customer hain". Long term (5B, domain K): a nullable party link on new invoices (Room migration). **Owner decision:** schema change yes or no. |
| BC-930 ("Saleem ko 500 diye" with two Saleems drafts one entry offering both) | **High**: wrong-person draft risk | The draft path keeps every matching id | The owner decided on 12 Dec: both men shown and the owner taps to choose. Changes three existing test classes (HudhudTwoPeopleEntryTest and others) on purpose. Marhala 6, or earlier with BC-931. |
| BC-934 (safe misses: "Mila Bibi ko 700 diye", "or" as joiner, kin rule, promise tail on the mic) | **Low to medium**: nothing wrong is drafted; the owner types by hand | Deliberate over-holding | Marhala 6, one sub-case at a time, each with its own test. |

## Still open

- M1-08: The texts of D88 to D91 (training-data rule) are not on this branch (the highest D here is D87). Asked the owner for them.
- Marhala 0 gate: the E5 pilot accuracy result and the support-decision evidence file.
- Owner decisions still pending (plan section 12): H2 pass rule; human-only baseline before AI sentences; model gain threshold (+5 or +3); decision 15 (fix as found in development, weekly batches after release); 5B batch order; kinds 24 to 27 in the exam; SMEDA; repo private; sealed-test custodian; beta languages; training threshold; BC-877 schema change.
