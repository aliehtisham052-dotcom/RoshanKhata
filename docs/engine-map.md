# Chatbot engine map (Hudhud)

Generated from commit 028bb1e80b594344e8ed027a859464d136b4084a; line numbers drift, grep the name.

Purpose: stop agents reading the 8,000-line engine files whole. Find the function here, then `grep -n "fun NAME" FILE` and read ~40 lines around it. Check with `python3 scripts/gen_engine_map_check.py`.

All files are under `shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/`. Hudhud.kt is one `object Hudhud` (about 10,500 lines); VoiceEntry.kt, VoiceQuestion.kt, AnswerFacts.kt and AnswerBook.kt are 2,000-2,600 lines each. BC-nnn is the bug-class id in a function's KDoc; grep `BC-nnn` for its tests and history. Rows with a BC list include every BC id found in that KDoc (first 6 shown). "no KDoc" means read the body.

## Pipeline: the order a sentence goes through

1. Screen or talk. `HudhudDialogue.read` (HudhudDialogue.kt) gets the recogniser guesses. `turn` answers talk-only turns first (yes/no/cancel, which-man or one-sum-or-two answers via `firmAnswer` BC-951, "the other Ali" via `corrected`, a name given to "whose?", a day alone via `slotAlone` BC-952, "aur Bashir ka?" via `andAnother`). Otherwise it computes `before` (the carried question) and calls `Hudhud.understand`. Screens go through `HudhudAliasRead.read`, which calls `HudhudDialogue.read` plain first, and a second time with the aliases only when a confirmed alias is said.
2. `Hudhud.understand` (guesses overload: first guess Hudhud knows; one-sentence overload) calls `gated`.
3. `gated` = `gatedPlain` first; only if the shop has confirmed aliases does `HudhudAlias.resolve` get one chance to say WHO was meant (never changes drafted money, never over a book name, never in a non-name kind).
4. `gatedPlain` (the gate): `tooLong` length guard (BC-915, ANR); `VoiceEntry.withoutApology`; `HudhudKind.decide` makes ONE kind decision (BC-936). A gate error or mixed kind returns `HudhudKind.askKind`. A non-data kind (meaning, business knowledge, talk, off-book, capability, about-self) is read with an EMPTY book and passed through `HudhudKind.admit`. A data kind runs the full chain below, innermost first, then `admit`:
   `understandInternal` -> `unlendAsker` (-> `askerKept`, `strangerDoer`) -> `noMixedDraft` -> `notMovedAsSaid` -> `askedFirst` (`personFirst` BC-930, `amountFirst` BC-931).
5. `understandInternal` -> `understandOne`: clean (`withoutPoliteFrame`, `withoutCorrectedName`, `salaamHeadRead`), early readers (`ownerOfAsked`, `companyOwners`, `abilitiesAsked`, `namedScreen`, `namedMode`, `mistakeReported`), then `readsInOrder`, then `paidByNamed`, `futureNotPast`, `daysAhead`, `safeDraft` (last gate before any entry, BC-909..914), `makerOnlyBySaying`.
6. `readsInOrder`: `conceptNamed`/`framedConcept` (name that is also a concept), `writeAsked` (writes Hudhud never makes, BC-800..805), `threeSpans`, `shapeAsked`, `ranksOrCounts`, `waveTwo`, staff pay, `readAll` (-> `understandRead`) with `byWholeName`/`sideAsked`, then `opensAWrite`+`ordersTheMachine` block (BC-240), `refusesWrite`/`remindsOnly`, `roundFour` (BC-646..653), `strangerAsked` (BC-868).
7. `understandRead`: `byRules` (word-by-word rules over `HudhudMind`; `byFeature`, `book`, `aboutHim`, `followUp` are its readers) -> `sideShaped` -> `HudhudSense.rank` -> `decide` (keeps rules on firm ground, else the sense, wrapped as `Ask.Guessed`) -> post-passes `byWay`, `withCover`, `withCheque`, `withDate`, `limitSpan`, `partOfDay`, `goodsShape`.
8. Back in `HudhudDialogue.read`: `pointedBack` (BC-953) puts a pronoun's man in. After the answer the screen calls `HudhudDialogue.after` (BC-1034) to update the talk.
   **Who answers, the rules or the understanding model (2 Jan 2027).** Both screens come in by `MeantRead.read` (MeantRead.kt): it runs `HudhudAliasRead.read` first, then `MeantSession.decide`. `MeantRead.keeps` is what the rules answer alone (entries, drafts and deletions, a name to be called by, voice and look, the notebook, sums, matters of faith, knowledge limits, a side/man/sum left open, a name the book lacks) and no model is asked; so is every sentence where `MeantModel` has no model in memory or it failed. Else the model (`MeantModel` -> `MeaningReader`, which covers the shop's own names) gives readings with their shares and the sentence's act in the talk; `MeantSaid` finds the names, sums and days in the words with the rules' own readers; `MeantTalk.step` applies "no", "the second one", "and last month?"; `MeantChoice.of` says sure (.85) or 2 to 3 rows. `settle`: the same question as a firm reading of the rules -> their card; different -> the model from .90, else both offered; the money's side different -> always both offered; no side read by the rules -> the model alone only from .95 (`MeantRead.alone`), and a sum of one way shows the other under it (`MeantAnswer.otherWay`). Rows are `Ask.DidYouMean` with `Unsure.MEANT` / `MEANT_NEXT` (after a "no"), drawn by `MeantAnswer.choice`; a chosen meaning is `Ask.Meant`, answered by `MeantAnswer` through `MeantRoute`. A tap on a row teaches `MeantStore` (owner only, this device only), "none of these" brings the rest once (`MeantSession.none`). Loading: `MeantPhone` (not under 2.5 GB reported memory, released when Android asks, slow after 5 readings over 900 ms on average -> asked only where the rules are unsure) and `DeskMeant`.
9. Answer. `AnswerBook.answer` -> `Hudhud.keepWithinReach` (span door) -> `answerOf` (one branch per Ask: `figure`, `period`, `moved`, `entry`, `person` -> `AnswerFacts.*`, `named`, `drawer`...). Entries never save: `entry` only shows a card; `AnswerBook.entrySide`/`whichMan`/`oneOrMore` ask back. `chipsFor` builds the chips (reads `Hudhud.kindOf`). `balanceShown`, `needsOwner`, `needsReports` are the privacy gates; `masked` filters spoken secrets.
10. Khata screen microphone (separate path): `VoiceEntry.parse` fills the form only where `KhataMicDraft.agreed` finds Hudhud.understand reads exactly ONE agreeing entry (BC-927, BC-1003).

Where to add a guard: money-draft guards live in Hudhud.kt (`safeDraft`, `noMixedDraft`, `notMovedAsSaid`, `strangerDoer`) with their word tables in VoiceEntry.kt/VoiceQuestion.kt (`bothDoers`, `otherDid`, `differenceSaid`, `aayaSide`, `requestOnly`, `saysGuess`). A new non-data frame belongs in HudhudKind.`nonDataFrame`. A new question reader goes in `readsInOrder` (before the sense) or `byRules`/`byFeature`.

## Files

### Hudhud.kt (10473 lines)

The engine's front door: object Hudhud holds the Ask types, the rule readers (byRules/byFeature), the sense merge (decide), the entry guards, and the name search. One 10k-line object; read by function, never whole.

| name | line | decides | BC |
|---|---|---|---|
| `Ask` | 30 | The sealed class of everything a sentence can ask (Figure, Moved, Entry, Entries, Person, Goods, DidYouMean, Guessed, Chat...). |  |
| `Remove` | 393 | The shop's advisor: AdviseOf.CHASE whom to chase first, the oldest dues by Dues by age's rule withthe Radar's late payers | BC-805 |
| `Notebook` | 401 | The owner's notebook searched by a word or a name | BC-807 |
| `Unsure` | 433 | What a sentence left uncertain, asked before anything is answered:SIDE which way the money runs, the shop's to get or its... | BC-930, BC-931 |
| `Name` | 570 | A book name: id, name, optional phone (customer, supplier, product or staff). | BC-746 |
| `Topic` | 591 | A help page: key, title, text. |  |
| `understand` | 621, 667 | Public entry: the recogniser guesses to one Ask (first overload takes guesses, second one sentence); calls gated. | BC-943 |
| `firmQuestion` | 656 | A question back that is a firm reading awaiting a tap | BC-930, BC-931, BC-943 |
| `gated` | 679 | Entry with the shop aliases: gatedPlain first, then at most one alias via HudhudAlias.resolve. Returns (Ask, KindDecision). |  |
| `wholeWordOf` | 692 | Whether w (as norm writes it) is a whole word of one of names, by the name search's own rule (wholeNameWord). |  |
| `ordinaryWordOf` | 695 | Whether w (as norm writes it) is a word of the language the bank taught, not somebody's name (ordinaryWord). |  |
| `gatedPlain` | 706 | THE gate: length guard, the quiet edge words set aside (HudhudQuiet.core), then gatedCore; an account asked "in detail" made its details (detailed). | BC-1201, BC-1204, BC-1205, BC-1206 |
| `detailed` | 723 | Parties read where an "in detail" phrase was set aside behind it: that account's Person(DETAILS), as it read before. | BC-1206 |
| `gatedCore` | 726 | HudhudKind.decide, then understandInternal wrapped in unlendAsker/noMixedDraft/notMovedAsSaid/askedFirst and HudhudKind.admit. |  |
| `kindOf` | 733 | The kind decision for a sentence as gated makes it (for chips and certainty, which read the raw sentence again). |  |
| `offerOf` | 743 | The one offer a blocked turn may carry |  |
| `bookWord` | 752 | Whether a said word (normalised) is one of names by the name search's own rule (knownName) |  |
| `askedFirst` | 760 | Before any entry is drafted: asks which man (BC-930) or one sum vs two (BC-931) through personFirst/amountFirst. | BC-930, BC-931 |
| `personFirst` | 770 | two customers fit the one word said ("Saleem ko 500 diye" with a Saleem Raza and a Saleem Butt;"Ali ne 500 diye" | BC-930 |
| `amountFirst` | 797 | "Rafiq ko 500,600 diye" read 500600 a list of two sums looks like a grouped figure. | BC-931 |
| `splitFigure` | 829 | a with the first entry whose amount is one of asRead split into one entry per sum of parts, the same man, side and day | BC-931 |
| `understandInternal` | 848 | Reading with no kind decided: plain-word-name masking, then understandOne. |  |
| `understandOne` | 866 | Clean the sentence, run the early owner/ability/screen/mode readers, then readsInOrder, paidByNamed, futureNotPast, daysAhead, safeDraft, makerOnlyBySaying. |  |
| `readsInOrder` | 906 | The ordered readers: concept names, writeAsked, threeSpans, shapeAsked, ranksOrCounts, waveTwo, staff pay, readAll, then roundFour and strangerAsked. |  |
| `companyOwners` | 983 | "company ke malik", "company owners", "who owns the company", | BC-871 |
| `ownerOfAsked` | 1040 | Whose the app is, or who owns the shop. | BC-874 |
| `askedOfHim` | 1080 | Whether "kya kar sakta hai" asks of the man named, not of Hudhud | BC-875, BC-879 |
| `namedScreen` | 1119 | A man of the book's page: his name (a title beside it may be said), "ka/ki", a page word and at most a"show"/"openDar ki... | BC-881 |
| `mistakeReported` | 1144 | A mistake in what was written, reported | BC-735, BC-904 |
| `futureNotPast` | 1194 | A payment still to come said with "parson" | BC-905 |
| `daysAhead` | 1216 | What is to come in or go out over the days ahead said in more words | BC-905 |
| `tooLong` | 1236 | The length guard (MOST_WORDS / MOST_FIGURES): past it nothing is read or drafted (ANR guard). | BC-915 |
| `safeDraft` | 1263 | The last gate before any entry is drafted: withholds a draft when digits, men or sides disagree (see BC list). | BC-909, BC-914 |
| `plainUnmarked` | 1450 | Whether a set of men is found only from a plain word said with no "ko/ne" after it (safeDraft) | BC-910 |
| `plainWordMarked` | 1465 | Whether a plain word that is a single-word book name is said with "ko"/"ne" after it. | BC-910 |
| `changeAsked` | 1497, 3351 | A request to delete, cancel, move or change an entry | BC-735 |
| `kinDoes` | 1544 | Whether a man's kin is the one said | BC-925 |
| `correctedBetween` | 1586 | Whether a correction word stands between two figures of money | BC-920 |
| `namedMode` | 1657 | A man of the book's mode: his name, "ka" or "ki", amode word and at most "kya hai". | BC-870, BC-882, BC-887 |
| `paidByNamed` | 1688 | What a man of the book gave, asked | BC-884, BC-886 |
| `ownerPlainlyAsked` | 1730 | Whether the words plainly ask who owns the app or the shop | BC-878 |
| `abilitiesAsked` | 1787 | What he can, or cannot, do | BC-872 |
| `makerOnlyBySaying` | 1802 | The app's maker only when the sentence says the app, him, or its making | BC-871 |
| `strangerAsked` | 1823 | A name the book does not hold, said where a name stands. | BC-868 |
| `nameLike` | 1894 | Whether a word no reader knows is a person's name and not an ordinary word the readers lack | BC-868 |
| `roundFour` | 1945 | The front door's round-4 checks, run last in understand, each only on areading that would write or would answer money | BC-646, BC-647, BC-648, BC-649, BC-650, BC-651 +1 |
| `rememberOrder` | 2021 | "Yaad karo Nadeem chacha" | BC-653 |
| `askedAbout` | 2049 | What a question about money that moved is answered with, never a form | BC-647 |
| `twoPeopleTwoFigures` | 2075 | Two of the book's people and two figures, read as one entry | BC-650 |
| `namedSets` | 2094 | The men of the book a sentence names, each by the words said together | BC-893, BC-896 |
| `mentionedOnly` | 2132 | Whether the name ending at last is only mentioned | BC-901 |
| `twoPeopleOneEntry` | 2194 | Two men of the book in one entry | BC-896 |
| `manyFigures` | 2225 | An entry sentence with two or more figures of money | BC-895, BC-897, BC-899 |
| `marks` | 2417 | English "to" marks a side only before a man or a pronoun ("to Kamran", "to him") | BC-908 |
| `sideMarkedForTest` | 2435 | sideMarked for the tests that hold its "to", "me" and "gaya" rules. | BC-908 |
| `writeWithoutSide` | 2610 | An order to write an amount in a man's khata with no side said | BC-651 |
| `countAsked` | 2658 | A count asked where a money figure was read | BC-646 |
| `sideAsked` | 2864 | a sentence that asks for money owed without saying which way it runs a bare loan("Kitna qarz baqi hai", "how much loan... | BC-318, BC-319 |
| `ranksOrCounts` | 2891 | Two shapes whose words say what is asked whoever reads them, answered by rule before the readers and the sense:- an... | BC-356, BC-357, BC-661, BC-669 |
| `waveTwo` | 2926 | Wave 2, read before the sense, after ranksOrCounts | BC-697, BC-705 |
| `sentAsked` | 2956 | What was sent, asked in the past | BC-728 |
| `settingAsked` | 2967 | A setting he wants changed, or asked about changing | BC-729 |
| `teachAsked` | 2997 | A sentence that teaches Hudhud a word or a manner | BC-732 |
| `writeAsked` | 3016 | A write Hudhud never makes, said as a statement or an order. | BC-800, BC-801, BC-802, BC-803, BC-805 |
| `notebookAsked` | 3046 | The owner's notebook asked to be read or searched | BC-807 |
| `removeAsked` | 3080 | Delete, remove, "hata do", "mita do" with a man named | BC-805 |
| `supplierOwedAsked` | 3101 | "Dealer ka kitna baqi hai", "supplier ka udhaar kitna hai" | BC-802 |
| `rateAsked` | 3108 | A price changed by an order | BC-803 |
| `stockAsked` | 3116 | Stock in, a count or correction, a low-stock reminder. | BC-800 |
| `unitQuantity` | 3146 | A figure followed by a unit of goods ("20 bori", "50 bags", "20 tin ghee"), or one word of both ("20bori") | BC-822 |
| `expenseAsked` | 3149 | A shop expense or a salary said with an amount and nobody of the book. | BC-801 |
| `expenseQuestion` | 3162 | An expense asked after: the cashbook over the days said, this month when none is. | BC-801 |
| `toSuppliers` | 3179 | An entry whose only "name" is a supplier noun ("supplier ko 5000 diye") | BC-802 |
| `threeSpans` | 3196 | Two or three spans in a list with one figure:each span answered, never only the first or the last. | BC-804 |
| `goodsFacetOf` | 3362 | The buyers of a product, said as "from whom I bought it" ("jis se maine zyada Urea liya"), are its suppliers. | BC-736 |
| `hearAsked` | 3400 | A complaint about what he was just told, or a sentence he says was not heard whole. | BC-730 |
| `stockTotalAsked` | 3414 | The whole shelf asked, not one product and not what is low | BC-737 |
| `staffPayStatement` | 3465 | A staff member's pay said with an amount | BC-704 |
| `staffPayOtherHalf` | 3492 | A staff member's pay and another customer's entry in one sentence | BC-719 |
| `pointsBack` | 3571 | The sentence points at the one the turn before named | BC-716 |
| `shopGivesRoom` | 3612 | Room is what the SHOP can still give him | BC-713 |
| `byWholeName` | 3779 | A name of the book made of the words of a question | BC-036 |
| `senseNameSlot` | 3823 | Whether the sense is shown w as a name of list (its "qqname"/"qqitem" slot). | BC-036 |
| `unmasked` | 3984 | a with the name the owner said in place of a stand-in where a reading carries the words (Ask.Entry's name words), also... | BC-776 |
| `onKeepsName` | 4051 | Whether "par/pe" after the run i until end keeps word a name | BC-867 |
| `superlativeBefore` | 4060 | Whether a superlative (SUPERLATIVE_BEFORE) is said straight before word i of flat. | BC-757, BC-779 |
| `holdsConcept` | 4096 | Whether w is a word of name, by the search's fold or across scripts. | BC-865 |
| `conceptNamed` | 4112 | A name of the book that is also a concept word | BC-757 |
| `framedConcept` | 4176 | A listed name word (NAME_CONCEPTS) said straight after a superlative | BC-779 |
| `conceptNamedIds` | 4197 | The customers a listed name word (NAME_CONCEPTS) of heard names by the book alone, for the Khata screen's own microphone | BC-776 |
| `half` | 4342 | Each half through the same D61 count reader as a whole sentence (ranksOrCounts) first | BC-721 |
| `understandRead` | 4535 | Rules (byRules) then the learnt sense (HudhudSense.rank + decide), then the span/date/cheque/cover/way post-passes. |  |
| `sideShaped` | 4561 | A money side said by the sentence's whole shape (VoiceQuestion.sideStated | BC-240 |
| `withDate` | 4580 | A day or a month named outright |  |
| `goodsShape` | 4621 | A named product asked in a shape the facet words miss ("Urea kitne ki hai") |  |
| `partOfDay` | 4631 | A part of the day ("this morning", "shaam tak ki sale") is answered with the day's figure, because the book keeps no hour |  |
| `withCheque` | 4645 | "Kis ka cheque bounce hua" |  |
| `withCover` | 4891 | "Urea kitne din chalegi?" |  |
| `spanOf` | 4983 | The span the ask names, when it names one (the app words a choice of spans by them). |  |
| `limitSpan` | 5036 | A span he cannot give is never turned into one he can. |  |
| `keepWithinReach` | 5081 | The one door every Ask passes before the book is read: a span he cannot give is never read as another. |  |
| `byWay` | 5090 | Money that came in is never the answer to money that went out.The shop paying somebody is the day's dealings (Ask.Activity |  |
| `bySense` | 5120 | The sense-only reading of a sentence (tests: how far it reaches alone). |  |
| `facetSaid` | 5148 | Whether the sentence says the fact the sense's personal label would answer | BC-907 |
| `mindOf` | 5177 | What each word of said means, as the rules read a sentence (byRules and rulesOwnFacet read it alike) |  |
| `groundOf` | 5233 | (no KDoc; see body) |  |
| `courtesyAndName` | 5352 | A greeting or a thank-you (COURTESY_TOKENS, the greeting's words) with only callings and words that name somebody of who... | BC-589 |
| `decide` | 5387 | Merges the rules reading with the sense guesses: keeps rules on firm ground, lets the sense speak otherwise; wraps as Ask.Guessed. |  |
| `saysMoney` | 5663 | A word of paying or of money said as itself (never by its sound |  |
| `suggest` | 5688 | The "did you mean" taps for a heard sentence. |  |
| `labelOf` | 5766 | The sense bank label of an Ask (null when it has none). |  |
| `askFor` | 5886 | Turns a sense-bank meaning into an Ask using the span, name and product the sentence itself says. |  |
| `byRules` | 6018 | The word-by-word rule reader over HudhudMind: names, facets, spans, figures, pages (large; see byFeature, book, aboutHim). |  |
| `callMeName` | 6269 | The name the owner asks to be called by ("mujhe X kaho"). |  |
| `byFeature` | 6582 | The book's features named by their own word.The pages Hudhud has no figure for open through their help page, which says... |  |
| `aboutHim` | 7058 | About Hudhud himself, the app, the owner and the day \u2014 asked in any order, with any little words |  |
| `facetOf` | 7206 | What is asked about a named customer or supplier beside his balance |  |
| `book` | 7277 | The rest of the book, when nobody and no product is named |  |
| `guess` | 7380 | A word that alone could be his name, the owner's or the shop's |  |
| `followUp` | 7392 | A question that carries on from the last answer ("uska number?", "aur Bashir ka?"). |  |
| `knownName` | 7598 | Whether a word is a name of the book (search fold, across scripts). |  |
| `wholeNameWord` | 7627 | Whether w is a whole word of one of names (by its fold, or across scripts), not only the start of one. | BC-475 |
| `whoIsNamed` | 7681 | Whoever (or whichever product) the words name. | BC-473, BC-475 |
| `greetsByName` | 7703 | A greeting to a man by a name the book holds whole that is also a calling word only in another language | BC-473, BC-590 |
| `asksOfSomebody` | 7738 | Whether the sentence asks something of a person | BC-473 |
| `SentenceKind` | 7757 | What one sentence is, read once and asked by whoIsNamed for the customers, the goods and the staff:whether it asks... | BC-476 |
| `smallTalk` | 7767 | Whether the sentence is small talk | BC-475 |
| `asksNoData` | 7780 | Whether the sentence asks no data | BC-476 |
| `mayName` | 7805 | Whether w may name one of names here | BC-475 |
| `closest` | 7883 | Likely questions offered as taps when words could not be placed. |  |
| `span` | 7932, 7969 | A Window or Dated to (from, to) epoch millis. |  |
| `entryTime` | 8031 | The moment an entry said with a day is written at |  |
| `marksOwnMan` | 8060 | Two entries said in one sentence, joined by "and" in any of the nine languages (AND_WORDS) | BC-649 |
| `noMixedDraft` | 8074 | Both the shop and another man said as doers (VoiceEntry.bothDoers): never drafted as one entry; accounts open instead. |  |
| `acknowledgedOnly` | 8113 | Whether said is one doer's money and then a second doer who only acknowledges it | BC-999 |
| `notMovedAsSaid` | 8142 | A figure that is not money moved the way the verb says (difference, held back, sent a paper): safe miss, no draft. | BC-1001, BC-1002 |
| `undrafted` | 8176 | The reading with any money draft withheld (what noMixedDraft returns). |  |
| `strangerDoer` | 8196 | Money whose doer the words do not let this reader trust (ne/doer marks, staff, third man): safe miss, no draft. | BC-992, BC-994 |
| `unlendAsker` | 8307 | The asker is never the man of money that went to somebody else (the fifth review, H-4) |  |
| `askerKept` | 8309 | (no KDoc; see body) |  |
| `pointer` | 8318 | A third man as the doer of the clause that moved the money | BC-991 |
| `twoEntries` | 8349 | (no KDoc; see body) |  |
| `entryCuts` | 8435 | Where a sentence may be cut into two entries (twoEntries), as (end of the first half, start of the second), in the order... |  |
| `lastMarkIsNe` | 8487 | Whether the last case mark of carried is "ne" in its script. | BC-908 |
| `goodsSaid` | 8521 | Sindhi's "to me": "Ali Raza 500 " is Ali giving the shop 500 money IN but the verb (gave) alone read it as the shop giving. | BC-808, BC-822 |
| `unpricedGoods` | 8529 | An entry of goods said with a count and no price | BC-808 |
| `partiesOf` | 8545 | The customer an entry names | BC-754 |
| `plainIndic` | 8552 | A word of the talk itself names somebody only as a whole word of a name | BC-594, BC-894, BC-903 |
| `loneBut` | 8566 | Whether every "but" of w is the English joining word | BC-996 |
| `resolveNames` | 8591 | The names the said words name |  |
| `searched` | 8594 | (no KDoc; see body) |  |
| `exactOverNear` | 8620 | A word written in Urdu, Hindi or Bengali script names a man of the book by its letters, never by the fold's sound alone. | BC-937 |
| `exactNames` | 8677 | The names (by index of book) a said word (forms | BC-945, BC-946 |
| `lostH` | 8712 | Whether a Hindi or Bengali word with a written / after a consonant met a Latin spelling only as the fold reads it, the... | BC-945, BC-946 |
| `qualified` | 8738 | The words beside a first name as what tells same-name customers apart.The search (searched) scores names by how near they... | BC-746 |
| `nearBest` | 8795 | Every name the said words recognise (not merely come near) and that scores close to the best all of them, however many | BC-754 |
| `acrossScriptsOf` | 8829 | A name saved in one script and said in another. | BC-754 |
| `withoutArticle` | 8872 | An Arabic-script word with the article joined to it, without it | BC-355 |
| `partsOf` | 8887 | The words of a name as the search reads them, each with its script ("Ali Raza" is "ali" and "raza"). | BC-353 |
| `nameWords` | 8892 | words of one of the book's names, made once per spelling | BC-353 |
| `Prepared` | 8920 | A list of the book's names as the readers ask it, made once | BC-353 |
| `partsAcross` | 8935 | The parts a word written in script may bridge to | BC-777 |
| `spelledLonger` | 8944 | A part that is the word with only vowels after it, by fold | BC-476 |
| `arabicMeets` | 9112 | An Arabic-script word against a Latin one, on their letters (HudhudNameBridge), with the "you" glide read too. | BC-350 |
| `indicMeetsArabic` | 9119 | A Hindi or Bengali word against an Arabic-script one, both read as written | BC-777 |
| `spokenSpellings` | 9128 | The spellings a Latin word is said as, besides itself | BC-652 |
| `plainWordNamed` | 9160 | A plain Hindi word (INDIC_PLAIN_WORDS) that is also exactly one book name, said with or after it | BC-894, BC-903 |
| `plainNameIds` | 9185 | The single-word book names a plain word w is (plainWordNamed), or null when w is no plain word | BC-910 |
| `indicMeets` | 9263 | bare is a Hindi or Bengali word as the search folds it every vowel written but the inherent "a" and latin a nameas the... | BC-945, BC-946 |
| `indicMeetsLatin` | 9278 | A Hindi or Bengali word against a Latin one, as the search folds both (indicMeets). | BC-351 |
| `indicGlides` | 9297 | bare and the ways it may be read with the "y" glides Hindi and Bengali write and a Latin spelling does not | BC-351 |
| `greeting` | 9344 | Time-of-day greeting for a country and hour. |  |
| `norm` | 9357 | Hudhud spelling of a sentence (VoiceQuestion.normalise). |  |
| `drawerAsked` | 9488 | The drawer asked in more words. | BC-906 |
| `talk` | 9633 | Small talk, or "what can you tell me". |  |
| `withoutCorrectedName` | 9864 | "Ali Raza nahi, Bashir Ahmad ka khata dikhao" | BC-731 |
| `withoutPoliteFrame` | 9891 | A polite frame around a plain request | BC-733 |
| `namedIn` | 10013 | The customers or suppliers the question names | BC-754 |
| `heldByLittleWord` | 10043 | A name the book holds with a little word in it, said whole | BC-872, BC-883 |

### VoiceEntry.kt (2172 lines)

Parses a spoken entry (who, how much, which way) and holds the money-moved word rules: figures, sides, doers, cheque, waived, goods counts. All reads only; nothing is saved.

| name | line | decides | BC |
|---|---|---|---|
| `VoiceEntry` | 18 | Reads a spoken sentence and works out what entry it describes.* "Bilal ko paanch hazaar diye" has to become a party, an... |  |
| `Parsed` | 21 | What a sentence turned out to mean. |  |
| `parse` | 299 | Reads a sentence against the shop customer names into party, amount and side (any field may be missing). |  |
| `asksAboutMoney` | 333 | Whether spoken ASKS about money instead of saying it moved | BC-647 |
| `correctedOrSecondDoer` | 369 | Whether two figures stand with a correction between them or a man's pronoun doing after the first. | BC-924 |
| `saysWaived` | 390 | Whether spoken waives, writes off or discounts money | BC-928 |
| `groupsJoined` | 435 | s with a figure's grouping commas taken out where the figure groups as money (wellGrouped | BC-931 |
| `listLike` | 461 | The figures of s that may be one grouped sum or a list of sums | BC-923, BC-931 |
| `withoutApology` | 481 | Strips an apology frame ("pardon me, ...") so its "me" is no side. |  |
| `heGot` | 520 | "X ko 500 mile" with no "se", "mujhe" or "wapas" | BC-924 |
| `saysCheque` | 550 | Whether spoken says the money was a cheque | BC-648 |
| `withoutOtherNumbers` | 603 | The figures of text that are no amount of money, blanked out before an amount is looked for:* - a phone number | BC-324, BC-325, BC-808, BC-822, BC-824, BC-825 +1 |
| `GoodsReading` | 767 | What a sentence's goods words are, read once for every reader | BC-808, BC-822 |
| `goodsReading` | 770, 775 | goodsReading of the words of text as said (split on spaces, the end's stops off). |  |
| `spokenKey` | 877 | A word as every reader looks it up (VoiceQuestion.normalise) | BC-827 |
| `withoutGoodsCounts` | 883 | text with every count and price of each one blanked | BC-808 |
| `withoutTimeCounts` | 902 | text with every count of a time blanked | BC-829 |
| `nameWords` | 1006, 1014 | Grammar, figures and verbs everything a name is not. |  |
| `withoutTalk` | 1041 | The words of text that may name somebody | BC-595 |
| `Figure` | 1439 | The amount, whether spoken as digits or as words.* Digits win when present | BC-897 |
| `figuresSaid` | 1451 | Every digit figure of money, in order (the amount reader keeps only the first). | BC-895 |
| `creditNotedFor` | 1727 | Indonesian "catat utang 75000 untuk Naeem Khan" | BC-941 |
| `backSide` | 1752 | Money given BACK: "back" says only that money returned, never to whom "wapis", , werewords of the shop getting, so "... | BC-893 |
| `withoutInvisible` | 1786 | Whether spoken says money or goods went BACK (BACK_WORDS) | BC-896, BC-916 |
| `wellGrouped` | 1801 | Whether a run of digits and commas groups as money is written | BC-923 |
| `otherDid` | 1888 | Whether the doer before the "ne" at ne is somebody other than the shop.The shop is "main ne", "hum ne" in every typed... | BC-992, BC-994 |
| `shopPeopleDid` | 1906 | Whether the doer before the "ne" at ne is one of the shop's own people | BC-994 |
| `maybeNe` | 1934 | A doer's mark that may be another word | BC-992 |
| `maybeNeSaid` | 1943 | maybeNe of a sentence as it was said. |  |
| `bothDoers` | 2067 | The shop and another man both said as doers: the trigger for Hudhud.noMixedDraft. | BC-940, BC-942, BC-947, BC-948, BC-949 |
| `bareShop` | 2088 | The shop said as a doer with no "ne" | BC-995 |
| `talkWords` | 2168 | The single talk words the voice entry sets aside before looking for a name, for areader that wants the same list (Hudhud... | BC-595 |

### VoiceQuestion.kt (2598 lines)

The fixed voice questions and their word tables: spans (Window/Dated), sides and who-owes grammar, rankings, counts, thresholds, money-not-moved filters. Pure word logic in nine languages.

| name | line | decides | BC |
|---|---|---|---|
| `VoiceQuestion` | 17 | Eight fixed questions the owner can ask by voice, recognised from words inall nine of the app's languages and in the... |  |
| `Kind` | 19 | (no KDoc; see body) |  |
| `Window` | 30 | The span of days a figure is asked for |  |
| `normalise` | 346 | Lower case and one spelling for Urdu/Arabic/Persian letters; vowel marks dropped. Every reader goes through this. |  |
| `saysAny` | 362 | Whether any of a word list is said (whole word, or with small joined pieces). |  |
| `windowOf` | 452 | The span of days heard names, or null when it names none |  |
| `Dated` | 515 | A day or a month named outright |  |
| `datedOf` | 585 | The day or the month heard names outright (Dated), or null. |  |
| `saysCondition` | 761 | Money that has NOT moved, though the sentence carries an amount | BC-321, BC-322, BC-892 |
| `promiseOnly` | 776 | Whether every clause of heard that carries a figure is a promise, a condition, a guess or money that has not moved | BC-898 |
| `movesMoney` | 807 | Whether clause carries a verb of money moving (VoiceEntry.directionWords | BC-929 |
| `forNotTook` | 817 | Whether the "liye" at i is "for", not "took" | BC-993 |
| `compoundSide` | 891 | The side an ENTRY's "gaya" compound says | BC-932, BC-933 |
| `differenceSaid` | 963 | Whether a figure of text is said as a DIFFERENCE or as money held back, not as money that moved | BC-1001 |
| `aayaSide` | 1035 | The side an "aaya" compound says | BC-1002 |
| `notReceivedOfTheMoney` | 1145 | Money said NOT to have arrived | BC-938 |
| `sentADocument` | 1203 | A paper sent, not money: "I sent Kamran an invoice of 500", "invoice sent to Kamran 500", "Kamran ko12000 ki quotation... | BC-938 |
| `requestOnly` | 1238 | Money asked for, not handed over | BC-939 |
| `saysGuess` | 1271 | A guess said about money, not a fact | BC-898 |
| `shopWillPay` | 1347 | The shop itself will pay or give | BC-323 |
| `moveDenied` | 1380 | A giving or taking denied. | BC-321 |
| `stillOwed` | 1383 | A sum still owed, either way. | BC-322 |
| `kalIsTomorrow` | 1423 | "Kal" is yesterday and tomorrow alike in Urdu and Hindi (and the Urdu script's " / / " with it) | BC-354 |
| `othersHoldMine` | 1604 | My money held by others: "logon ke paas mere kitne paise hain", "mera kitna paisa logon ke paas phansa huahai", what the... | BC-240 |
| `stuckBn` | 1608 | Bengali "lying / stuck out there" | BC-941 |
| `sideStated` | 1664 | The side is stated by the sentence's whole shape (owedToMe, payDue). |  |
| `owesMeSaid` | 1678 | Arabic "who owes me": , the debtors' side said with the debt's verb, whichDEBT's noun does not match as a whole word. | BC-256 |
| `grammarOwes` | 1723 | Who owes, read from the grammar and not from a keyword list, or null when the grammar does not say:* - "X ke zimme" (X owes | BC-620, BC-622 |
| `countsPeople` | 1768 | A count of people asked and no sum | BC-622 |
| `myUdhaar` | 1842 | The shop's own credit taken, said as "mera udhaar". | BC-621 |
| `payableAsked` | 1930 | A supplier's money asked outright | BC-240 |
| `getsMoney` | 1958 | Money still to COME to the shop, said with "milna" | BC-941 |
| `sideUnsure` | 2036 | Which way the money runs is not said | BC-318, BC-319 |
| `ownPaymentSaid` | 2151 | The shop owner's OWN late payment, said of himself | BC-661 |
| `RankBy` | 2192 | Who ranks first among the customers, and by what | BC-806 |
| `Rank` | 2198 | A ranking asked: by, whether "udhaar" in the sentence limits it to credit sales (credit), and the days. |  |
| `boughtMostFrom` | 2249 | Bought from someone, the most | BC-806 |
| `Tally` | 2327 | amount: a count of the customers whose balance to get is over it (above) or under it and above nothing |  |
| `owingPeople` | 2373 | People who owe the shop, counted with no "wale" mark | BC-695 |
| `owingRefused` | 2386 | A count of the people who owe the shop whose threshold is not plain | BC-708, BC-709 |
| `shopOwesPeople` | 2419 | "How many people does the shop owe", said as the shop being the debtor | BC-707 |
| `shopIsDebtor` | 2434 | The shop owes the people counted | BC-707 |
| `thresholdSure` | 2480 | A threshold is read only when it is plain | BC-708, BC-709 |
| `Threshold` | 2533 | A threshold said beside a count of people | BC-696, BC-710 |

### HudhudDialogue.kt (889 lines)

The talk: what a conversation is about and the turns only meaningful inside one (yes/no, which man, the other Ali, and Bashir?, a day said alone). Holds State; wraps Hudhud.understand.

| name | line | decides | BC |
|---|---|---|---|
| `HudhudDialogue` | 21 | What a talk with Hudhud is about, and the turns that only make sense inside one.* Before this the phone's sheet and the... |  |
| `State` | 33 | The talk: book and who it belongs to, when it last moved, what it is about (about | BC-1034 |
| `current` | 59 | The talk as it stands now for this book and person; a new one when either changed or it went stale. |  |
| `after` | 73 | The talk after an answer (detours for faith/story keep the shop talk). | BC-1034 |
| `carries` | 94 | Whether a question is what the next one carries on from |  |
| `detour` | 105 | A detour: a meaning, business knowledge, what he can do, a help page,small talk, about himself or the app, a question off... |  |
| `read` | 130, 243 | Entry the screens call: a turn of the talk (yes, no, correction, slot) is answered here; else Hudhud.understand with the talk carry-on. |  |
| `before` | 151 | What a sentence read on its own carries on from, one rule for read and for the screens' alias reading... | BC-953 |
| `pointedBack` | 171 | "he", "him", "his" for the one man the talk is about read as his name would. | BC-953 |
| `shopWide` | 194 | A complete question of the whole shop | BC-1031 |
| `writes` | 202 | Whether a reading opens a form to save, anywhere in it (an entry, a choice of entries). |  |
| `withMan` | 216 | heard with name in the place of the third person that stands for him ("uskoKamran ko", "us neKamran ne", "hisKamran's"),... |  |
| `turn` | 250 | A sentence that belongs to the talk, or null to read on its own (pending answers, corrections, slots, "aur X?"). |  |
| `andAnother` | 288 | "And <name>?" (or the name alone) after a question asked of one man his number, when he pays, what he paid over some... |  |
| `firmAnswer` | 316 | the answer to a firm question he asked back which man of a shared first name, one sum or two, which way an entry's money ran. | BC-930, BC-931, BC-951 |
| `slotAlone` | 379 | a day or a month said alone in a talk "nahi, November" (the contract's E1), "aur 15 tareekhki?", "November ki?" is the... | BC-952 |
| `yes` | 417 | "Haan" to the question he asked |  |
| `no` | 425 | "Nahi" to a choice of meanings |  |
| `safe` | 430 | A reading "haan" may take |  |
| `corrected` | 454 | A correction of the question just answered (last) |  |
| `answered` | 503 | A name or a product given in answer to the question he asked back |  |
| `retarget` | 534 | The question just answered asked of ids instead (a correction) | BC-1032, BC-1036 |
| `against` | 544 | option of a which-man question, or the way asked of its man when the case word said runs the other way. | BC-1032 |
| `sided` | 552 | A read-only question of money moved, its way set by the case word said | BC-1033 |
| `peopleOf` | 615 | The people a question is about (Hudhud's own list of asks that name somebody). |  |
| `goodsOf` | 628 | (no KDoc; see body) |  |

### HudhudKind.kt (515 lines)

The STOP-ONLY kind gate (Marhala 3, BC-936): one KindDecision per turn before any reader opens a name; non-data kinds read with an EMPTY book and are admitted against capabilities.

| name | line | decides | BC |
|---|---|---|---|
| `HudhudKind` | 24 | The STOP-ONLY kind gate. Theowner's measured complaint | BC-936 |
| `Kind` | 27 | The owner's nine kinds and the three of the contract (MEANING, BUSINESS_KNOWLEDGE, CAPABILITY). |  |
| `Cap` | 30 | What a reading may use (contract 1.1). |  |
| `Reason` | 36 | Why the decision is what it is (contract 1.4). |  |
| `KindDecision` | 61 | One turn's decision (contract 1.1). |  |
| `allowed` | 81 | The table of contract 1.5 |  |
| `tooLong` | 106 | The decision for a sentence past the length guard (FC8) |  |
| `failed` | 109 | The decision when deciding failed (FC1) |  |
| `decide` | 115 | The kind of a sentence given the book; never throws (a failure is ABSTAIN, fail closed). |  |
| `provesData` | 147 | Whether a hard rule proves said a question of the book (a book name linked to a ledger word, or a book name and a... |  |
| `figureSaid` | 165 | BC-944: a figure said (digits, or a sum the entry amount reader reads in words). | BC-944 |
| `dataProof` | 172 | A hard proof that the sentence asks the book (contract 1.4, 'R_DATA_PROOF_*'), or null. |  |
| `nonDataFrame` | 183 | The first non-data frame the sentence is, with its rule |  |
| `howToDo` | 199 | "Kaise" (how to), or English "how" only as "how to / how do / how can / how should" |  |
| `meaning` | 209 | "X ka matlab (kya) (hai/hota hai) (batao)", "X ka kya matlab hai", "X kya hota hai", "X kise kehte hain", "what does X... |  |
| `capabilityObject` | 239 | "Tum kya kar sakte ho", "aap kya kya bata sakte hain", "Malik kya kar sakte ho" (F10) | BC-879 |
| `polite` | 255 | A polite request (contract 1.7) |  |
| `needs` | 295 | What ask needs to be answered (contract 1.3's table), every node of it. |  |
| `admit` | 359 | The one admission door: the reading when the kind allows what it needs, else the kind fallback; idempotent. |  |
| `fallback` | 374 | What a kind says when its reading was blocked (contract 1.5's fallback column). |  |
| `askKind` | 388 | ABSTAIN's question back (O8, frontdoor spec section 4) |  |

### HudhudAlias.kt (814 lines)

Per-shop confirmed word aliases (plan 15.5): AliasBook (pure list rules), AliasStore (storage), HudhudAlias (engine use), HudhudAliasWords and HudhudAliasRead (screen cards and reading).

| name | line | decides | BC |
|---|---|---|---|
| `AliasBook` | 37 | The rules of the per-shop alias list (plan section 15.5), pure Kotlin like HudhudNotebook so the phone, the computer and... |  |
| `add` | 101 | list with said standing for row targetId of kind, or list unchanged and why not. |  |
| `reconfirm` | 134, 338 | Alias id confirmed again by the owner (M1-04's question answered yes) |  |
| `stateOf` | 160 | Whether an alias may be used now against the open book (renamed row, six months unused). |  |
| `usable` | 170, 298 | The aliases the engine may be given at now (Hudhud.understand's 'aliases') |  |
| `sweep` | 181 | list with every alias that is due marked unconfirmed, so that a clock set back, or the row's old name coming back,... |  |
| `decode` | 204 | The aliases of text. A malformed line, a repeated id, repeated words, or words the rules would refuse today (blank, too... |  |
| `read` | 277, 699 | Screens read a sentence with the confirmed aliases via HudhudDialogue.read; returns heard, ask, taken alias. |  |
| `AliasStore` | 287 | One shop's alias list over its storage (the pattern of the phone's NotebookStore) |  |
| `confirm` | 323 | The owner said yes to "said = this row" |  |
| `HudhudAlias` | 418 | How the engine uses a confirmed alias (plan section 15.5). |  |
| `used` | 432 | The alias heard is resolved by, and how (for the screen |  |
| `said` | 442 | Whether one of aliases is said in heard as an exact run of whole words (the cheap look before any second reading). |  |
| `matchOf` | 449 | The one alias said in a sentence as an exact run of whole words, or null. |  |
| `resolve` | 471 | One alias, said exactly, may say WHO was meant after the plain reading; never in a non-name kind, over a book name, or changing drafted money. |  |
| `offerAfterTap` | 614 | The offer after a "which man?" tap (plan section 15.5, item 4) |  |
| `HudhudAliasWords` | 650 | The words of the alias cards (plan section 15.5, item 4), one place for the phone and the computer. |  |
| `HudhudAliasRead` | 690 | How the assistant screens (the phone's sheet, the computer's panel) read a sentence with the shop's confirmed words | BC-930 |
| `askAgain` | 738 | M1-04's question for heard |  |
| `cardAfter` | 764 | The row's question after an answer, or null. |  |
| `yes` | 786 | The owner tapped yes on card |  |
| `no` | 809 | The owner tapped no on card. |  |

### HudhudAliasGate.kt (73 lines)

The golden gate: before an alias is kept, ~200 invented sentences are read WITH it; any reading change refuses it as Harmful.

| name | line | decides | BC |
|---|---|---|---|
| `HudhudAliasGate` | 12 | The golden gate (plan section 15.5, item 3) |  |
| `Verdict` | 15 | safe: no row changed. checked |  |
| `check` | 23 | Whether said (as AliasBook.normalise writes it) may stand for a row of kind. |  |
| `quick` | 55 | check in its quick mode, kept to full's precondition:the first call of a run of the app reads the whole set with no alias... |  |
| `selfCheck` | 64 | The golden set read with no alias |  |

### HudhudQuiet.kt (222 lines)

| name | line | what | classes |
|---|---|---|---|
| `HudhudQuiet` | 22 | The quiet words at a sentence's edges (thanks, hurry, laughs, friend's callings of signals.tsv; an "in detail" behind), set aside before the kind gate and every reader; never a book name's word, never when nothing of a question or only one non-greeting word is left. | BC-1201, BC-1204, BC-1205, BC-1206 |
| `core` | 32 | The sentence to read, whether an "in detail" was set aside, whether a thanks was. | BC-1204 |

### HudhudMicDraft.kt (59 lines)

Object KhataMicDraft: what the Khata screen's microphone may fill in; offered only when Hudhud.understand reads ONE entry agreeing with VoiceEntry.parse. Anything else opens the form empty.

| name | line | decides | BC |
|---|---|---|---|
| `KhataMicDraft` | 14 | What the Khata screen's microphone may fill in | BC-927 |
| `Draft` | 17 | What may be filled in: amount null means the form opens with the amount empty |  |
| `agreed` | 27 | The microphone's amount (null or 0 | BC-1003 |

### AnswerBook.kt (2013 lines)

Turns an Ask into a card read from the open book by the same rule as the screen it names. Also chips, speech, and the which-man / one-or-two-sums questions.

| name | line | decides | BC |
|---|---|---|---|
| `AnswerBook` | 23 | Hudhud's answers: what each Hudhud.Ask comes to, read from the open shop's book by the very rulethe screen it names reads... |  |
| `failed` | 169 | What he says when the book could not be read |  |
| `answer` | 171 | The one door: keepWithinReach, then answerOf (dispatch over every Ask) and sets ask on the card. |  |
| `answerOf` | 178 | Big when over Ask: calls figure/period/moved/entry/person/... for each kind. |  |
| `unsure` | 459 | which way the money runs was not said ("Kitna qarz baqi hai", "Kis ki payment lateho gayi"), so he asks one question... |  |
| `askKind` | 483 | The kind gate's question back |  |
| `entrySide` | 501 | a name and an amount with no way said ("Ali Raza 500") is asked which way first "500 diye ya liye?" with the man it names... | BC-588 |
| `whichMan` | 526 | an entry whose words fit two or more men of the book ("Saleem ko 500 diye" with a Saleem Raza anda Saleem Butt) asks... | BC-815, BC-876, BC-930 |
| `oneOrMore` | 557 | a figure written with a thousands comma that may be two sums ("Rafiq ko 500,600 diye") is askedfirst "ek raqam (Rs... | BC-931 |
| `figure` | 839 | (no KDoc; see body) |  |
| `period` | 933 | A sale or a profit over a span of days |  |
| `moved` | 1005 | What one customer paid (got) or took over a span ("Ali ne kal kitna diya") |  |
| `entry` | 1060 | An entry said as a fact: nothing is written; the card says who, how much, which way, ready to check and save. |  |
| `entries` | 1128 | What opens the customer's entry form filled in |  |
| `entryLine` | 1157 | The card's last line for one entry | BC-825 |
| `whenPays` | 1175 | "Ali kab dega?" by the Payment Radar, by its own rules |  |
| `today` | 1259 | What needs the owner today, under the morning's greeting |  |
| `saleSum` | 1356 | A sale over from, to) by [KhataDao.salesTotalBetween or, when the span holds no sale at all(KhataDao.salesCountBetween,... | BC-374 |
| `named` | 1376 | (no KDoc; see body) |  |
| `balanceShown` | 1403 | Whether one asked man's balance may be told | BC-814, BC-828 |
| `drawer` | 1461 | What should be in the drawer now, by Close the day's own rule, and since when it is counted. |  |
| `chipsFor` | 1655 | The chips under an answer, on every platform. |  |
| `person` | 1723 | (no KDoc; see body) |  |
| `needsOwner` | 1844 | A question whose answer only the owner may see |  |
| `needsReports` | 1855 | A question whose answer is a figure only the owner or a manager may see. |  |
| `suggested` | 1876 | The day's own questions, first among his chips when the sheet opens |  |
| `speechOf` | 1920 | speech over a card's parts, so a platform that keeps its own card (the phone's sheet makes a few cards of its own)says it... |  |
| `masked` | 1933 | Every part said aloud passes the secret filter, a row's NAME too. | BC-283 |

### AnswerFacts.kt (2317 lines)

Wider knowledge answers (13 Nov 2026): a person's number/last payment/limit, goods price/stock/suppliers, shop profile, counts, ranks, cheques, plans, bills, activity, papers. Each fact gated like the screen that shows it.

| name | line | decides | BC |
|---|---|---|---|
| `AnswerFacts` | 29 | Hudhud's wider knowledge: a customer's number, last payment and limit |  |
| `ownerOnly` | 39 | A figure behind the REPORTS right |  |
| `ownerExact` | 43 | A fact that only the owner may see (Staff, Business Profile's private part) |  |
| `person` | 97 | A named customer's or supplier's fact. |  |
| `severalGoods` | 296 | One name that is several products.Stock and price are answered for every one of them, a row each with its company, and... | BC-408 |
| `goods` | 337 | A product's facts: price and stock for everyone at the counter |  |
| `shop` | 617 | The shop's profile as Business Profile holds it |  |
| `about` | 695 | parties are the book's customers, by which the send log's ids are named |  |
| `history` | 817 | When the app began, when it was published and when Hudhud was added only the days the project's own records hold(AppHistory) |  |
| `remove` | 870 | An account asked to be deleted | BC-805, BC-821 |
| `notebook` | 891 | The owner's notebook searched | BC-807 |
| `clock` | 925 | Today's date in the calendar everyone uses, the Islamic date worked out by the Umm al-Qura calendar (said to beworked out |  |
| `count` | 964 | How many of something: the people and goods the book holds now |  |
| `countedAs` | 1076 | counted with its heading already said in words | BC-727 |
| `rank` | 1125 | Who ranks first among the customers.Shop figures behind REPORTS. |  |
| `topSuppliers` | 1209 | Whom the shop bought the most from | BC-806 |
| `tally` | 1228 | A count of people or products never rupees. |  |
| `leaves` | 1293 | each person's days away over a span (this month when none was said), as Staff marks them absent (pay cut), paid leave... | BC-698 |
| `staffMonth` | 1336 | D62 "pichle mahine ki tankhwah" with nobody named | BC-700 |
| `cheque` | 1366 | a cheque asked about, never marked. | BC-701 |
| `limit` | 1413 | a customer's limit weighed his balance, his limit and the room left, his pace and promises (the Payment Radar'sown... | BC-702 |
| `cheapest` | 1489 | the cheapest supplier. With an item | BC-703 |
| `status` | 1533 | (no KDoc; see body) |  |
| `cheques` | 1546 | Cheques not yet cleared, bounced or cancelled |  |
| `plans` | 1626 | Open payment plans: how many, how many are due today or late, and the soonest few. |  |
| `bills` | 1644 | Supplier bills not paid in full, what is owed to suppliers (Home's sum over them), and the next due. |  |
| `lowStock` | 1663 | Goods at or under the level the owner set |  |
| `salaries` | 1707 | This month's salaries still to pay, by Staff's own month rule (Payroll.month). |  |
| `activity` | 1755 | What happened in the book over a span (today when none was said) and who did it the owner's check and balance:entries... |  |
| `collected` | 1809 | Money that came in over a span (today when none was said), by the Insights rule |  |
| `needName` | 1847 | A question about somebody that names nobody ("uska number", "limit kitni hai"), told rather than asked back |  |
| `cashbook` | 1927 | What the cashbook took in and paid out over a span (today when none was said) |  |
| `returns` | 1959 | Goods that came back at the counter over a span (today when none was said) |  |
| `topGoods` | 1988 | What sold most over window |  |
| `needGoods` | 2049 | A product's fact asked with no product named:he tells which products he can answer for the month's best sellers first,... |  |
| `paper` | 2084 | The papers by what they hold |  |

### HudhudMind.kt (635 lines)

Second reading: what each word MEANS (concept set C), by word, joined pieces and by sound across scripts; Read holds the per-word meanings.

| name | line | decides | BC |
|---|---|---|---|
| `HudhudMind` | 27 | Hudhud's second reading of a sentence |  |
| `C` | 30 | What a word can mean to Hudhud. |  |
| `skeleton` | 394 | A word's consonants as they are heard, in Latin letters, whatever script wrote it |  |
| `bySkeleton` | 430 | What a word written in any script means by its sound (SKELETONS) |  |
| `Read` | 510 | What a sentence's words mean. |  |
| `meaningOf` | 527 | The concepts a word means by itself or with its language's joined pieces |  |
| `isHardWord` | 552 | A word that is surely a concept, whatever the book's names |  |
| `isSoftWord` | 555 | A concept word that is also a common name part ("Malik", "Store"). |  |
| `read` | 561 | Reads said (already normalised and split). |  |
| `unknown` | 608 | By sound across scripts: a word still unknown , , or a Roman word spelt by ear ("kalkuletar") meets the lexicon's Latin... |  |

### HudhudKnowledge.kt (767 lines)

Business knowledge lane B (margin, markup, break-even, own-book figures); limits first, then atoms from the shipped table.

| name | line | decides | BC |
|---|---|---|---|
| `HudhudKnowledge` | 104 | (no KDoc; see body) |  |
| `atom` | 107 | The atom of id, from the table the app ships (HudhudKnowledgeAtoms.ALL). |  |
| `limitOf` | 118 | Which of the plan's limits heard meets, or null. |  |
| `pairOf` | 625 | Two words that together name one atom, and what else the sentence must say. |  |
| `read` | 661 | The knowledge heard asks, or null |  |
| `definition` | 692 | An atom's meaning, its formula or the difference between two |  |
| `worked` | 728 | A worked margin, markup or profit |  |

### HudhudLook.kt (607 lines)

Look settings by word: text size and theme requests, plans, undo.

| name | line | decides | BC |
|---|---|---|---|
| `HudhudLook` | 33 | How the app looks, changed at the owner's word |  |
| `plan` | 101 | What request does with the setting at current. |  |
| `read` | 467 | What heard asks of the text size or the theme, or null nothing is guessed. |  |
| `sizeRequest` | 556 | The text size a sentence asks, read's part for the text. |  |
| `themeRequest` | 588 | The theme a sentence asks, read's part for the theme. |  |

### HudhudAdviceAsk.kt (747 lines)

The advisor's five question readers (sale trend, whom to chase, next 30 days, more credit, concentration, magic joke).

| name | line | decides | BC |
|---|---|---|---|
| `HudhudAdviceAsk` | 20 | The three questions of Hudhud the business advisor |  |
| `read` | 425 | What heard asks of the shop's advisor, or null |  |
| `trend` | 438 | "Is my sale going up or down", "kya sale barh rahi hai", "sales trend this week" |  |
| `chase` | 498 | "Whom should I chase first", "pehle kis se wasooli karun", "who should I ask for money first" |  |
| `nextDays` | 516 | "What will come in the next 30 days", "agle 30 din mein kitna aayega", "money expected next month" |  |
| `moreCredit` | 602 | "Aslam ko aur udhaar doon?", "should I give Ali more credit?", |  |
| `concentration` | 674 | "Kul udhaar ka kitna hissa aik party ke paas hai", "how concentrated is my credit", "what share of my credit is with... |  |
| `magic` | 734 | A joke aimed at the dues: "jadoo kar ke udhaar wapas la do", "use your magic to bring my credit back". |  |

### HudhudCounter.kt (554 lines)

Counter books asked in words (sales, returns, shifts, loyalty, day close, stock adjustments) and their tallies.

| name | line | decides | BC |
|---|---|---|---|
| `HudhudCounter` | 17 | The counter's own books, asked for in words.* What a shopkeeper asks of the till "aaj ka sab se bada bill", "kis cashier... |  |
| `read` | 29 | The question joined (the sentence, in Hudhud's spelling) asks of the till, or null when it asks none of them.* said are... |  |
| `saleOne` | 102 | A sale said in the singular one counter bill. |  |
| `tallyReasons` | 461 | Free-text reasons tallied alike however they were typed ("Damaged", "damaged ", "DAMAGED") |  |
| `tallyGoods` | 481 | Lines (name, unit, quantity, worth) gathered by name and unit, never across units five bags and five kilos are notten of... |  |
| `tallyPoints` | 505 | Loyalty rows (customer, signed points) grouped by customer |  |
| `tallyLost` | 524 | (no KDoc; see body) |  |
