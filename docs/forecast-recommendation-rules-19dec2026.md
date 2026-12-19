# Forecast and recommendation rules, 19 Dec 2026 (master plan v2, track E)

Every name, amount and sentence in this file is invented. Deterministic Kotlin only: no model, no sense change, no bank change.

## 1. Rules that never change

- A figure comes only from the typed engine function the app's own screen already uses. The assistant never re-ranks, never adds,
  never makes up a date or a quantity.
- A forecast is an estimate and says so in the SAME line: "Andaza" (ur-Latn), "Estimate" (en), "اندازہ" (ur), "अंदाज़ा" (hi),
  "اندازو" (sd), "تقدير" (ar), "تخمین" (fa), "আনুমানিক" (bn), "Perkiraan" (in). A test reads all nine strings files.
- When the engine has no answer (NONE), the card says so in one plain sentence and shows no date or figure.
- Roles: the same gate as the screen behind it. All three new answers are REPORTS (owner, manager); a cashier gets the owner-only line
  and is never offered them as chips or as the one offer.
- Nothing opens by itself. The order draft opens only by the card's own button, unsaved; the owner checks and saves it on the Orders
  screen (whose own STOCK_ADJUST check still applies).
- "Haan" takes only the ONE pending offer (track A's mechanism): low shelf -> what to order -> the order draft.

## 2. Rule table

| Question kind (examples) | Reading | Engine function (screen) | Wording template (ur-Latn) | Refused / NONE |
|---|---|---|---|---|
| When does one man pay: "Adnan kab dega?", "When will Adnan pay?" (reading existed) | `WhenPays([id])` | `PaymentRadar.read` -> `nextFrom`, `nextTo` (Radar page) | "Andaza: 12 Jan – 16 Jan ke darmiyan (pakki tareekh nahi)" + the Radar's own reasons line | No window: "Tareekh ka andaza nahi: is ki adaigi ki history kam hai, ya koi pakka tareeqa nahi." No date. Supplier: "Radar sirf customers ke liye". Cashier: owner-only |
| Whom to remind today: "Aaj kis se paisa maangun?", "kis ko reminder bhejun", "who should I remind today?" | `Remind` (new) | `Automations.collect` = `FollowUpRank.order` + `remindToday` (Follow-up page, morning notice) | "N customers to remind today" + "Follow-up ki tarteeb se: …" + first 3 rows (name, balance, "usually pays now"), each a tap; opens Follow-up | "Aaj kisi ko yaad dilane ki zaroorat nahi." Cashier: owner-only |
| What to order: "Kya mangwana chahiye?", "what should I order?" | `Reorder()` (new) | `Automations.reorder` (Orders' "order the low stock" button) | Title "Kya mangwana hai (andaza)"; note "Andaza agle 30 din ka: …"; rows: product, quantity, last supplier. Offer: "Kya order ka draft dikhaun?" | "Abhi kuch mangwane ki zaroorat nahi: …". Cashier: owner-only |
| The order draft ("haan" after the list) | `Reorder(draft = true)` (new) | `Automations.firstOrder(reorder(...))` | "Order ka draft · supplier"; "Ye draft abhi save nahi hua. …"; button "Draft kholein" (`OpenWith.LowOrder`) | as above |
| Low shelf: "stock kam kya hai" (reading existed) | `Status(LOW_STOCK)` | `Valuation.low` | unchanged card; the one offer is now "what to order" | unchanged |
| How the month went: "Is mahine kaisa raha?", "how was last month?" | `Figure(PROFIT_MONTH)` / `Period(PROFIT, LAST_MONTH)` (readings existed) | the existing profit card | the existing card, a fact (no prediction beyond it) | unchanged |

Not done here (kept for later, see BC-1483): the cover days of a product, the next 30 days' money and "who usually pays now" are
forecasts already on cards; they will be labelled the same way in one batch with their goldens.

## 3. Routing (HudhudAhead)

A frame over the WHOLE sentence, after the readers (like `HudhudExists`), only for a data kind. Each class has a closed vocabulary:
a sentence with any word outside it (a name, a product, a figure, a measure such as sale or kharcha, a past tense such as bheja or
mangwaya, a negation such as nahi, mat, na) keeps the readers' reading. A reading that names a man or a product is never turned.
"First" with a money form ("pehle kis se paise maangun", "who do I ask for money first") stays whom to CHASE first (dues by age); only
a reminder said with "first" is Follow-up's. Scripts: Roman Urdu, Urdu, Hindi, English (other five: BC-1484).

## 4. Proof that nothing else moved

- Scan of 367,403 data cells (golden rows, bank, owner lists, review sets, exams, experiments, docs, app test resources) and 51,617
  string literals of every test source: no golden row matches; the matches are the class sentences themselves.
- Bank rows that match ("kya mangwana hai", "what should I order": 8 rows of bank.tsv and their source lists) are the bank's `low_stock`; `Hudhud.labelOf(Reorder())`
  is `low_stock`, so the sense's measures do not move. The sense and the bank are untouched.
- 14 held rows of the owner lists and review sets are the class sentences; each now reads as the new answer. Owner lists: "Remind"
  added to the right answers of L066, P059, P094 (owner_set) and K0601, K0604, K0619 (owner_1000); none removed. Review sets: the held
  reading of 5 OK rows changed to Remind/Reorder, and one MISS row ("who do I need to ask for money today", read as Cashbook) promoted.
  HudhudRemindTest: five sentences moved from "not paid" to Follow-up's list. No held count went down.
