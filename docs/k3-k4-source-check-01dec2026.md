# K3 / K4 source licence check (1 Dec 2026)

Docs only. Nothing downloaded, no data copied, no existing file changed. Product names are not used: "the app" and "the
classifier" only. Search queries used the phrase "an on-device sentence classifier for short shop-ledger commands" or no
product words at all.
Scope: rows K3 and K4 of `docs/archive/training-data-plan-p1-30nov2026.md` section 2, plus other open sets that might fit short spoken
commands in Urdu, Roman Urdu, Hindi and English.
Tags: **[V: URL]** = read on that page today (1 Dec 2026). **[A]** = assumption, recollection or reading of the law, not
verified on a page. This is a licence check by a non-lawyer; it is not legal advice.
Quotes are kept under 15 words; no dataset text is reproduced.

## 1. Facts first

| # | Fact | Tag |
|---|---|---|
| 1 | Qwen3-4B and Qwen3-0.6B model cards both show the licence field `apache-2.0` | [V: https://huggingface.co/Qwen/Qwen3-4B] [V: https://huggingface.co/Qwen/Qwen3-0.6B] |
| 2 | The licence file in the Qwen3-4B repo is the standard Apache License 2.0 text, notice "Copyright 2024 Alibaba Cloud"; no extra naming or output-use terms found in it | [V: https://huggingface.co/Qwen/Qwen3-4B/blob/main/LICENSE] |
| 3 | Qwen's own launch blog says the dense models (0.6B and 4B among them) are open-weighted "under Apache 2.0 license"; 119 languages and dialects | [V: https://qwenlm.github.io/blog/qwen3/] |
| 4 | Hinglish TOP repo: Apache-2.0 (README and LICENSE.md present); LICENSE.md is the standard Apache 2.0 text; 10K human + ~170K generated utterances | [V: https://github.com/google-research-datasets/Hinglish-TOP-Dataset] [V: https://github.com/google-research-datasets/Hinglish-TOP-Dataset/blob/main/LICENSE.md] |
| 5 | Hinglish TOP text is ROMANISED HINDI (Latin script), queries sampled from TOPv2; 8 domains: navigation, weather, reminder, alarm, music, timer, event, messaging; the 170K were produced by an mT5 model and rule-filtered | [V: https://ar5iv.labs.arxiv.org/html/2211.07514] |
| 6 | The Hugging Face mirror of Hinglish TOP names no licence of its own (links to the GitHub LICENSE.md); 10,896 rows in the mirror | [V: https://huggingface.co/datasets/WillHeld/hinglish_top/blob/main/README.md] |
| 7 | TOPv2 (the English source of Hinglish TOP): the paper and Meta's blog page state NO licence; the Hugging Face copy's card has only a placeholder. I could not read the licence of the original release page (fb.me link blocked) | [V: https://arxiv.org/pdf/2010.03546] [V: https://ai.meta.com/blog/democratizing-conversational-ai-systems-through-new-data-sets-and-research/] [V: https://huggingface.co/datasets/WillHeld/top_v2] |
| 8 | MASSIVE card: CC BY 4.0; 52 locales (card summary) incl. ur-PK; 60 intents, 18 scenarios, 55 slot types; built by crowd localisation of English SLURP; card does not mention Roman Urdu or the Urdu script | [V: https://huggingface.co/datasets/AmazonScience/massive/blob/main/README.md] |
| 9 | MASSIVE card is internally inconsistent (19,521 utterances per language in the table, but split counts add to 16,521; "51" vs "52" languages) | [V: same URL] |
| 10 | SLURP (MASSIVE's source): text annotations CC BY 4.0; AUDIO is CC BY-NC 4.0 (we would use text only) | [V: https://github.com/pswietojanski/slurp] |
| 11 | Dakshina: CC BY-SA 4.0; 12 languages incl. Urdu (`ur`) and Sindhi (`sd`); native-script Wikipedia text; romanisation lexicons (about 25,000 training word types per language, Sindhi 15,000) with attestation counts; about 10,000 romanised strings per language (Urdu fewer); repository archived (read-only) 19 Apr 2026 | [V: https://github.com/google-research-datasets/dakshina] |
| 12 | UCI Roman Urdu Data Set: CC BY 4.0; about 20,000 records; comments with a sentiment label; creator Zareen Sharf | [V: https://archive.ics.uci.edu/dataset/458/roman+urdu+data+set] |
| 13 | The Hugging Face mirror of that set lists the licence as "unknown" (20,229 rows) | [V: https://huggingface.co/datasets/community-datasets/roman_urdu] |
| 14 | Today's Qwen3 pages do not mention any ban on using model outputs to train other models; the Apache 2.0 text has no output clause | [V: pages in rows 1-3] [V: https://www.apache.org/licenses/LICENSE-2.0.txt]; "no clause" is a reading of the text [A] |

## 2. Per-source answers (the five questions)

### (1) Qwen3-4B (and Qwen3-0.6B)

- Licence: Apache 2.0 for both [V rows 1-3].
- May other models be trained on its outputs? Nothing on the cards, the licence file or the launch blog restricts it [V rows 1-3].
  Apache 2.0 covers the Work and Derivative Works; it does not claim the outputs [A]. The old "do not improve other
  LLMs with the outputs" style of clause is NOT in this licence text [V: row 2]. Practical: allowed. Keep one dated screenshot
  or saved copy of the licence page in the rights register (RS-37) because the card can be edited later.
- Naming or attribution duty: none for TEXT the model writes (training sentences). Apache section 4 (give recipients a copy of the
  licence; mark changed files as changed; keep copyright, patent, trademark and attribution notices; carry the content of a NOTICE
  file if the Work has one) applies when you "reproduce and distribute" the Work or Derivative Works [V:
  https://www.apache.org/licenses/LICENSE-2.0.txt, section 4]. As long as the weights stay on the owner's PC and the app ships
  only a small classifier trained on the generated text, the app distributes neither [A]. **That changes if Qwen3-0.6B (or any
  other Qwen weights, fine-tuned or not) becomes the shipped student:** the app then distributes the Work or a Derivative Work, and
  section 4 is MANDATORY, not a courtesy: the Apache licence text in the app (About screen and the bundle), the "modified"
  statement for the fine-tuned weights, and the NOTICE content if the Qwen3 repo has a NOTICE file (not checked today: [A], read the
  repo's file list before release); rights-register row RS-37 must say so. Which model the student is has not been decided in the
  documents read [A]. Section 6:
  no right to use Qwen/Alibaba trade names beyond describing the origin of the Work [V: same URL], so never write "powered by Qwen"
  as marketing. The Qwen3-4B card only asks for a courtesy citation ("feel free to give us a cite") [V: row 1], which is optional.
- Fit: Qwen3 claims 119 languages [V: row 3]. Nothing read today says how well it writes ROMAN Urdu; test on 20 sentences
  first (the plan's own K3 speed note is also still [A]).
- Verdict: **USE** as a generator (K3). Qwen3-0.6B: **USE** as a helper or student-base candidate under the same terms; it is not named in the plan's K3 row. A student built on Qwen3-0.6B ships a Derivative Work: the attribution duties above become mandatory.

### (2) Hinglish TOP

- Licence of the repo: Apache 2.0, standard text [V rows 4, 6]. The plan's row is correct about that.
- Two things the plan row does not say, and they matter:
  (a) it is ROMANISED HINDI, not Roman Urdu, and its domains are navigation, weather, reminder, alarm, music, timer, event,
  messaging [V row 5] - none is ledger or money;
  (b) it is derived from TOPv2, whose licence I could NOT find on any page I could read [V row 7]. Apache on the derivative does
  not cure an unknown or more restrictive licence upstream [A]. (My recollection that TOPv2 is share-alike is NOT verified: [A].)
  (c) 170K of its 180K rows are output of an mT5 model [V row 5]: machine text with a second layer of provenance.
- Verdict: **LEXICON ONLY** (word-level code-switch patterns, e.g. which English nouns appear inside Hindi grammar; no sentence copied
  into training rows, no sentence in the out-of-scope bucket) until the TOPv2 licence is read. If the owner wants even that gone: DO NOT USE costs little.

### (3) MASSIVE (Amazon)

- Licence: CC BY 4.0 [V row 8]; underlying SLURP text CC BY 4.0, SLURP audio NC (not used) [V row 10].
- Languages: 52 locales per the card; ur-PK is in it [V row 8]. The plan's list (hi-IN, bn-BD, ar-SA, fa-IR, id-ID, en-US) was not re-read today; only ur-PK was confirmed [A for the rest].
- Roman Urdu: the card does not mention it and says nothing about script, so assume NONE; if ur-PK turns out to be Arabic-script only it is
  useful as a script-mismatch out-of-scope set, not as Roman Urdu [A].
- Content: home-assistant style commands (alarm, music, weather and so on; 60 intents / 18 scenarios) [V row 8]. So it can give
  out-of-scope negatives ("this is not a ledger command"), never ledger positives.
- Verdict: **USE** for out-of-scope / OTHER rows only (K4 as planned), text only, with attribution (section 4). Do not mix its
  audio. Row count per language is unreliable on the card (row 9); count after download, not from the card.

### (4) Dakshina (Google): ShareAlike

- Licence: CC BY-SA 4.0 [V row 11]. Urdu and Sindhi are included; data is Wikipedia-sourced native text plus attested Latin spellings [V row 11].
- What ShareAlike binds: section 3(b) applies "to anyone who Shares Adapted Material they produce", and the licence must be CC with the same elements, or a BY-SA-compatible licence [V: https://creativecommons.org/licenses/by-sa/4.0/legalcode.en].
  Attribution duties attach when you "Share the Licensed Material (including in modified form)" [V: https://creativecommons.org/licenses/by/4.0/legalcode.en].
- Lexicon-only use (read, derive spelling-variant rules or counts in-house, ship neither the lexicon nor its rows): nothing is Shared,
  so neither the SA condition nor the attribution duty is triggered [A, reading of the legal code above]. If the derived variant table is
  ever shipped inside the app or published, treat that TABLE as Adapted Material: it would have to go out under CC BY-SA 4.0 with credit. Keep the table out of the app bundle and out of any public repo.
- Model trained WITH Dakshina rows (romanised strings used as training sentences): this is the grey zone. Creative Commons' own page says that if
  models or outputs based on SA content are shared publicly, SA "would require AI developers to use the same CC license", but it does not say whether a model is an adaptation
  [V: https://creativecommons.org/using-cc-licensed-works-for-ai-training-2/]. An academic study (IViR, Amsterdam) concludes the final model is "unlikely to constitute adapted material"
  under copyright, while a curated dataset made from SA material may trigger SA, and a contract route (EU text-and-data-mining opt-out) could still bind
  [V: https://ivir.nl/publicaties/download/Share-Alike-and-ML.pdf, first 100,000 characters read only]. No court has settled it [A].
  Risk for the owner: if a court or a licensor later called the shipped classifier Adapted Material, the whole classifier would have to be BY-SA. The owner cannot accept that risk to
  a proprietary app for 10% of one pool [A].
- Verdict: **LEXICON ONLY** (in-house, never shipped, never in training rows). The plan's row already says "spelling variants only"; the 30 Nov 2026 delegated decision 3 ("not used for now (ShareAlike); revisit after a licence read", `docs/archive/training-data-plan-p1-30nov2026.md` line 216, section "Decisions taken by Claude under the owner's delegation") stays in force for rows; D36d (`docs/decisions-01dec2026.md`) repeats it: lexicon only, in-house, never shipped, never a training row. Dakshina is archived but still readable [V row 11].

### (5) Other open sets searched

| Source | Licence | Size | Roman Urdu? | Verdict and reason | Tag |
|---|---|---|---|---|---|
| UCI Roman Urdu Data Set (Sharf) | CC BY 4.0 | about 20,000 comments with sentiment labels | YES (Roman Urdu) | **LEXICON ONLY**: spelling-variant counts only, no comment text in training rows (sentiment text is not ledger speech). Use the UCI original, not the HF mirror whose licence says "unknown" | [V rows 12, 13] |
| Aya Dataset (Cohere Labs) | Apache 2.0 ("any purpose, academic or commercial") | 204,114 human-written prompt-completion pairs; Urdu `urd` present, count not stated | not mentioned | **DO NOT USE**: licence is clean but content is long instruction/answer pairs, not short commands; no Roman Urdu. Fine to reconsider only for Urdu-script general vocabulary | [V: https://huggingface.co/datasets/CohereLabs/aya_dataset] |
| xP3 (BigScience) | Apache-2.0 label | about 78.9M samples, 46 languages; Urdu about 856K | not mentioned | **DO NOT USE**: built from dozens of source datasets whose own licences the card does not state or pass through; prompted NLP tasks, not commands | [V: https://huggingface.co/datasets/bigscience/xP3] |
| Multi3NLU++ (banking + hotels, translated) | CC BY 4.0 | 3,080 utterances, manually translated into 4 languages | no; languages are Spanish, Marathi, Turkish, Amharic (plus the English original); NO Urdu, NO Hindi | **USE (optional, low value)** for ENGLISH out-of-scope / banking-talk negatives only; nothing for ur or hi. English part assumed from "extending the English-only NLU++" [A] | [V: https://arxiv.org/pdf/2212.10455] |
| Roman-Urdu-Parl (Alam and Hussain 2022), HF split copy | `apache-2.0` on the third-party split card only | 6.37M rows in the original | YES (Roman Urdu transliterations of Urdu sentences) | **DO NOT USE**: the card names no source of the 1.1M Urdu sentences nor who made the transliterations, so the upstream rights are unknown; formal text, not commands | [V: https://huggingface.co/datasets/Mavkif/Roman-Urdu-Parl-split/blob/main/README.md?code=true] |
| Urdu ATIS translation and Humkinar web queries (Shams et al.) | none stated; not located for download | 5,836 queries (16 classes) and 8,519 queries | no | **DO NOT USE**: no licence statement, no download link in the paper | [V: https://arxiv.org/pdf/2505.07857] |
| mwz/UrduAssistant (HF) | MIT | 10K-100K dialogue rows, exact count not given | no | **DO NOT USE**: creation method not stated, so rights and AI-origin unknown; Urdu script | [V: https://huggingface.co/datasets/mwz/UrduAssistant/blob/main/README.md] |
| ERUPD, RUWV-NSR, Roman Urdu navigation queries | no licence / AI-made | - | yes | already **DO NOT USE** in the plan; unchanged (not re-read today) | [A: carried from the plan] |

No open, rights-clean data set with short ledger-style or even short command sentences in ROMAN URDU turned up. Roman Urdu
commands for the pilot must still come from K1 (the owner's own frames), K2, K3 and K7. That matches the plan's own conclusion.

## 3. Verdict table

| Source | Licence | Verdict |
|---|---|---|
| Qwen3-4B / Qwen3-0.6B | Apache 2.0 | USE (generator: outputs free to train on, no attribution duty for the generated text; if Qwen weights ship as the student, Apache section 4 licence copy, modified-notice and any NOTICE are mandatory) |
| Hinglish TOP | Apache 2.0 repo; upstream TOPv2 licence not found | LEXICON ONLY (until TOPv2 is read) |
| MASSIVE | CC BY 4.0 (text) | USE (out-of-scope rows only; attribute) |
| Dakshina | CC BY-SA 4.0 | LEXICON ONLY (in-house, never shipped) |
| UCI Roman Urdu | CC BY 4.0 | LEXICON ONLY (counts) |
| Multi3NLU++ | CC BY 4.0 | USE, optional (English out-of-scope only) |
| Aya dataset | Apache 2.0 | DO NOT USE (no fit) |
| xP3 | Apache-2.0 label, mixed sources | DO NOT USE |
| Roman-Urdu-Parl | unclear upstream | DO NOT USE |
| Urdu ATIS / Humkinar, mwz/UrduAssistant | none / unknown origin | DO NOT USE |

## 4. Attribution in the app

### Does a model trained on CC BY / CC BY-SA / Apache data need attribution in the app?

Short answer: **by the letter, usually no; as a cheap safeguard, yes: one notices entry on the About screen, nothing on the store listing.**

- CC BY 4.0: the duties (credit, licence link, "modified" note) fall on someone who Shares the Licensed Material "including in modified form"
  [V: https://creativecommons.org/licenses/by/4.0/legalcode.en]. A classifier whose weights are numbers is not the dataset; but
  Creative Commons' own AI page says attribution for AI training "could be a simple link to the source of the dataset" [V: https://creativecommons.org/using-cc-licensed-works-for-ai-training-2/]. So the safe way is a link, not a banner.
  The duty becomes MANDATORY if the app (or the weights file) contains copied or lightly edited sentences from a CC BY source, for example a
  nearest-neighbour example list inside the shipped file [A: check what `sense.bin`-style files hold before release].
- CC BY-SA 4.0 (Dakshina): see section 2(4). If the source is lexicon-only and nothing derived is shipped, no duty and no SA effect [A]. If anything derived
  from it ships, both attribution AND the same licence on that derived part apply [V: BY-SA legal code above].
- Apache 2.0 (Qwen3, and Hinglish TOP / Aya if ever used): the duties (licence copy, NOTICE content) apply when you distribute the Work or Derivative Works
  [V: https://www.apache.org/licenses/LICENSE-2.0.txt]. Training text written by Qwen3 does not distribute Qwen3. If the Qwen3 weights themselves, or a fine-tune of them (a Qwen3-0.6B
  student), were ever bundled in the app, they are a Work or Derivative Work: the Apache licence text, the statement that the files
  were changed and any NOTICE content would have to ship with them [A on the facts, V on the clause].
- Store listing (Play): no source I read requires it; nothing on the store page is needed [A]. Do not put model or dataset names in the listing, because naming a
  dataset can also hint at the app's inner design the owner wants kept private.
- Privacy and secrecy note: the About line may name the data sources but must not name the app's assistant by its internal name, per the owner's rule.

### Exact lines for each USE source (put under About > Open-source and data notices; English; ASCII)

Use only the lines for sources whose material actually reached the shipped file or the shipped classifier's training set.

1. MASSIVE (and SLURP) - needed if any MASSIVE-derived sentence was used for out-of-scope training:
   `Some out-of-scope training examples were adapted from the MASSIVE dataset (FitzGerald et al., 2022, Amazon) and the SLURP corpus (Bastianelli et al., 2020), licensed under CC BY 4.0 (https://creativecommons.org/licenses/by/4.0/). The sentences were changed (filtered, re-labelled). Source: https://huggingface.co/datasets/AmazonScience/massive`
   The two citations are the ones the card asks for [V row 8]. Keep the "changed" statement because CC BY 3(a) requires a note when material was modified [V: legal code above].
2. Multi3NLU++ (only if used):
   `Some English out-of-scope examples come from the MULTI3NLU++ dataset (Moghe et al., 2023), licensed under CC BY 4.0 (https://creativecommons.org/licenses/by/4.0/). Changed: filtered and re-labelled. Source: https://arxiv.org/abs/2212.10455`
   The authors' names are NOT confirmed on the page I read: check them on the paper's first page before release [A].
3. Qwen3-4B / Qwen3-0.6B (courtesy, not legally required for generated text):
   `Some training sentences were drafted with the Qwen3 open-weight language model (Alibaba Cloud / Qwen team, Apache License 2.0, https://www.apache.org/licenses/LICENSE-2.0). Qwen is a trademark of its owner; this app is not endorsed by it.`
   The trademark sentence follows section 6 [V: Apache text above]. This line is a courtesy ONLY while no Qwen weights or Qwen-derived
   weights are shipped; then the owner may drop it. If Qwen3-0.6B (or any fine-tune of it) is the shipped student, do NOT drop it: add the
   full Apache 2.0 text, a "changed" statement for the fine-tuned weights and the NOTICE content (if the repo has a NOTICE file) next to it.
4. Lexicon-only sources (UCI Roman Urdu CC BY 4.0; Dakshina CC BY-SA 4.0; Hinglish TOP): no line needed while nothing derived is shipped [A].
   If a spelling-variant table derived from UCI is shipped, add:
   `Spelling-variant statistics derived from the Roman Urdu Data Set (Sharf, 2017), UCI Machine Learning Repository, CC BY 4.0. https://doi.org/10.24432/C58325`
   (citation as given on the UCI page [V row 12]). Do NOT ship anything derived from Dakshina without taking the BY-SA decision to the owner first.

## 5. What changes in the P1 plan

1. **Hinglish TOP downgraded to LEXICON ONLY (K4 row).** The plan row says "Apache 2.0 ... standard terms"; true for the repo, but it is Romanised HINDI, domains are
   navigation/alarm/music type, 94% of it is mT5-made, and the upstream TOPv2 licence is unproven. Drop "out-of-scope rows" from its use; rights row RS-40 should record "upstream TOPv2 licence unread".
2. **MASSIVE kept, narrower.** Out-of-scope rows only, text only (audio is NC); the plan's locale list beyond ur-PK is unverified; the card's row counts conflict, so measure counts after download. RS-06 attribution must name SLURP too.
3. **Dakshina stays out of training rows**; lexicon-only and never shipped. The plan's wording "ShareAlike effect" is now answered: no effect if lexicon-only and unshipped; unresolved legal grey zone if rows train the shipped model [V/A split in section 2(4)].
4. **UCI Roman Urdu**: cite the UCI original (CC BY 4.0), not the Hugging Face mirror (licence "unknown").
5. **K3 Qwen3**: no new restriction found; licence is unchanged from the plan. Add a Roman-Urdu quality test (20 sentences) before relying on 25% of the pool; the K3 row's "100+ languages" is 119 on Qwen's blog.
6. **Net effect on pool size:** K4's 10% cap is now MASSIVE out-of-scope plus optional English Multi3NLU++ only; no open data adds Roman Urdu money sentences. The ur-Latn target (6,000) still depends on K1, K2, K3, K5, K7.
7. Release checklist item: confirm the shipped file contains no verbatim dataset sentences; if it does, the attribution line in section 4 is mandatory, not optional.
8. Release checklist item: say which model the shipped student is. If it is Qwen3-0.6B or any Qwen-derived weights, Apache section 4 (licence text,
   "changed" statement, NOTICE content) is mandatory in the app and RS-37 must record it; if it is a classifier trained only on generated text, it is not.

## 6. Could not verify (open)

- TOPv2's own licence (Hinglish TOP's upstream): the original download page is blocked to my fetcher, other pages state none. Needs the owner's browser or a later read.
- The GitHub copy of the Qwen3 LICENSE (fetch failed); the Hugging Face copy of the licence file was read instead.
- Whether Qwen3-4B writes usable Roman Urdu: no source read; needs the 20-sentence test.
- MASSIVE: script used for ur-PK, per-language row counts, and the locales hi-IN, bn-BD, ar-SA, fa-IR, id-ID, en-US (card is inconsistent and was read in a summary).
- Dakshina: exact Urdu romanised-string count (the page says "fewer" than 10,000).
- Aya: the number of Urdu rows. Roman-Urdu-Parl: the source and maker of its data.
- The Creative Commons FAQ section on AI (page truncated) and the second half of the IViR report; the CC AI page and the first 100,000 characters were used instead.
- Multi3NLU++ authors' names and whether English rows ship in the release (inferred).
- No legal advice: SA reach to a trained model is a contested point; a lawyer or Creative Commons contact is needed if Dakshina rows are ever wanted.
