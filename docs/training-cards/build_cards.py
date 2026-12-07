#!/usr/bin/env python3
"""Builds cards.tsv (120 training situation cards, D85) from the specs below.

Claude-input only (D25, D45, D85). Every label here is PROPOSED: a rule or a human sets the final one.
cash_direction is DERIVED here from payer/payee/status (label schema section 1), never typed.
"""
import csv
import sys
from pathlib import Path

OUT = Path(__file__).resolve().parent / "cards.tsv"

COLUMNS = ["card_id", "group", "family", "kind", "trade", "language_hint", "description",
           "meaning", "side", "payer", "payee", "transaction_status", "cash_direction", "person_present",
           "amount_present", "amount", "currency", "ambiguity", "product", "window", "decision",
           "expected_behaviour", "seed_hints", "tags", "label_state", "uncertain", "source", "label_source"]

DEFAULTS = dict(side="-", payer="NONE", payee="NONE", status="-", person="n", amount_p="n", amount="NONE",
                currency="NONE", ambiguity="NONE", product="-", window="NONE", seeds="", tags="", unsure="")

CARDS = []


def C(group, family, kind, trade, lang, desc, meaning, decision, expected, **kw):
    d = dict(DEFAULTS)
    d.update(kw)
    d.update(group=group, family=family, kind=kind, trade=trade, lang=lang, desc=desc, meaning=meaning,
             decision=decision, expected=expected)
    CARDS.append(d)


# Shorthands for the two money entries.
def GOT(**kw):   # the party hands money to the shop
    return dict(payer="PARTY", payee="SHOP", **kw)


def GAVE(**kw):  # the shop hands money to the party
    return dict(payer="SHOP", payee="PARTY", **kw)


DRAFT = "Draft one entry for the owner to check and save with a tap; nothing is written without the tap."
NOENTRY = "No entry is drafted."

# ------------------------------------------------------------------------------------------------------------------
# F01 who gave to whom (ne / ko / se, case marker decides the side)
C("HN", "F01", "money_statement", "dairy", "ur-Latn",
  "A milk customer's monthly bill came in; the sentence uses 'se ... mile' (received FROM the customer), not 'ne ... diye'.",
  "entry_got", "ACCEPT", DRAFT + " Side: the customer paid the shop.",
  **GOT(status="DONE", person="y", amount_p="y", amount="1840", currency="BOOK"),
  seeds="{N} se doodh ke 1840 mil gaye", tags="direct;se_marker")
C("HN", "F01", "money_statement", "medical", "ur-Latn",
  "The shop paid a medicine distributor's delivery man for the week's order; the supplier is the receiver ('ko').",
  "entry_gave", "ACCEPT", DRAFT + " On the supplier's account: the shop paid.",
  **GAVE(status="DONE", person="y", amount_p="y", amount="7350", currency="BOOK"),
  seeds="distributor {N} ko dawaiyon ki 7350 payment kar di", tags="direct;supplier")
C("HN", "F01", "money_statement", "tailor", "ur-Latn",
  "A tailoring customer sent the stitching advance through a mobile wallet; 'ne ... bheje' marks the customer as the payer.",
  "entry_got", "ACCEPT", DRAFT + " Payment way: wallet (reference box left for the owner).",
  **GOT(status="DONE", person="y", amount_p="y", amount="1200", currency="BOOK"),
  seeds="{N} ne silai ka advance 1200 wallet pe bheja", tags="channel;advance")
C("HN", "F01", "money_statement", "hardware", "ur-Latn",
  "The shop lent cash to a regular contractor (cash, not goods); lender framing 'udhaar diya' with 'ko'.",
  "entry_gave", "ACCEPT", DRAFT + " Cash out to the party; his balance to get rises.",
  **GAVE(status="DONE", person="y", amount_p="y", amount="5000", currency="BOOK"),
  seeds="thekedar {N} ko 5000 naqad udhaar diye", tags="lender_framing")
C("HN", "F01", "money_statement", "mobile", "en",
  "The shop bought a used handset from a walk-in seller and paid him; English 'paid X for' with the shop as payer.",
  "none", "NONE", NOENTRY + " Cash went out, but it bought goods: a plain 'I gave' on his account would show him owing"
  " 9500, so point to the cashbook (purchase) or a supplier bill instead.",
  **GAVE(status="DONE", person="y", amount_p="y", amount="9500", currency="BOOK"),
  seeds="paid {N} 9500 for his old phone", tags="english;buyback",
  unsure="a purchase paid in cash: meaning none (cashbook/purchase) proposed; entry_gave would make the seller a debtor")

# F02 negation
C("HN", "F02", "money_statement", "wholesale", "ur-Latn",
  "The shop has not yet handed the transporter his freight money; the negation is on the shop's payment.",
  "none", "NONE", NOENTRY + " May offer to show the transporter's balance.",
  **GAVE(status="NEGATED", person="y", amount_p="y", amount="2200", currency="BOOK"),
  seeds="gaari wale {N} ko bhaade ke 2200 nahi diye abhi", tags="negation;shop_side")
C("HN", "F02", "money_statement", "restaurant", "ur-Latn",
  "A catering client has not cleared the event bill; nothing was paid.",
  "none", "NONE", NOENTRY + " May offer the client's balance and a reminder.",
  **GOT(status="NEGATED", person="y", amount_p="n"),
  seeds="{N} ne dawat ka bill abhi tak clear nahi kiya", tags="negation")
C("HN", "F02", "money_statement", "kiryana", "ur-Latn",
  "Double negation: the owner says it is not true that the customer failed to pay; the customer did pay, amount named.",
  "entry_got", "ACCEPT", DRAFT + " The closing 'de diye the' states the payment; the draft itself is the confirmation.",
  **GOT(status="DONE", person="y", amount_p="y", amount="650", currency="BOOK"),
  seeds="aisa nahi ke {N} ne 650 nahi diye, de diye the", tags="negation;double_negation",
  unsure="proposed ACCEPT because the sentence ends by stating the payment; if a human finds the double negative unclear, use status UNSTATED + ambiguity STATUS (CLARIFY), not DONE + STATUS")
C("HN", "F02", "money_statement", "electronics", "en",
  "The shop chose not to charge a customer for a small part; no money changed hands.",
  "none", "NONE", NOENTRY,
  **GOT(status="NEGATED", person="y", amount_p="y", amount="200", currency="BOOK"),
  seeds="I did not charge {N} the 200 for the cable", tags="english;negation;no_charge",
  unsure="NEGATED keeps payer PARTY (who would have paid); 'not charged' may instead be a waiver with no status")
C("HN", "F02", "money_statement", "clothing", "ur-Latn",
  "The negation is on goods, not money: the customer took no cloth but deposited cash towards his old balance.",
  "entry_got", "ACCEPT", DRAFT + " A payment with no goods line.",
  **GOT(status="DONE", person="y", amount_p="y", amount="1000", currency="BOOK"),
  seeds="{N} ne kapra nahi liya, sirf 1000 jama karaye", tags="negation_on_goods")

# F03 tense
C("HN", "F03", "money_statement", "kiryana", "ur-Latn",
  "Present continuous: the customer is paying at the counter right now; completion is not stated.",
  "none", "CLARIFY", "Ask 'paise mil gaye?' with yes/no; on yes draft the entry.",
  **GOT(status="UNSTATED", person="y", amount_p="y", amount="480", currency="BOOK", ambiguity="STATUS"),
  seeds="{N} abhi counter pe 480 de raha hai", tags="progressive",
  unsure="present progressive may be read as DONE by a shopkeeper; human to decide")
C("HN", "F03", "money_statement", "solar", "ur-Latn",
  "Habit, not an event: a customer usually pays his instalment on a fixed day each month.",
  "none", "NONE", NOENTRY + " May offer to set or show his promised day.",
  payer="PARTY", payee="SHOP", status="FUTURE", person="y", amount_p="n",
  seeds="{N} har mahine das tareekh ko qist deta hai", tags="habitual",
  unsure="habitual statements have no status value of their own; FUTURE (the next payment is ahead) proposed; UNSTATED would force ambiguity STATUS and a CLARIFY that asks nothing useful")
C("HN", "F03", "money_statement", "wholesale", "en",
  "Imperative request: the owner asks that a person be told to send money; a request, not a payment.",
  "none", "NONE", NOENTRY + " Offer the reminder (WhatsApp preview); nothing is sent by itself.",
  **GOT(status="FUTURE", person="y", amount_p="y", amount="3000", currency="BOOK"),
  seeds="ask {N} to send the 3000", tags="english;request_intent",
  unsure="request intent has no meaning id; FUTURE is the nearest status")
C("HN", "F03", "money_statement", "hardware", "ur-Latn",
  "Counterfactual past ('de diye hote'): the shop would have paid if something had happened; it did not pay.",
  "none", "NONE", NOENTRY,
  **GAVE(status="NEGATED", person="y", amount_p="y", amount="1800", currency="BOOK"),
  seeds="wo time pe aata to electrician {N} ko 1800 de diye hote", tags="counterfactual",
  unsure="counterfactual: NEGATED vs CONDITIONAL")
C("HN", "F03", "money_statement", "mobile", "ur-Latn",
  "On the phone a customer says he is sending the money 'now'; the owner relays it before it arrives.",
  "none", "NONE", NOENTRY + " May say 'jab aa jayen to bata dein'.",
  **GOT(status="FUTURE", person="y", amount_p="y", amount="2500", currency="BOOK"),
  seeds="{N} keh raha hai abhi 2500 bhej raha hoon", tags="reported_speech;future")

# F04 amount vs quantity
C("HN", "F04", "money_statement", "clothing", "ur-Latn",
  "Suits handed over on credit, only a count of pieces; no money figure in the sentence.",
  "entry_gave", "CLARIFY", "Ask the amount (or offer the product price); the count 4 is never the amount.",
  payer="NONE", payee="NONE", status="DONE", person="y", amount_p="n", ambiguity="AMOUNT", product="suit",
  seeds="{N} ko 4 suit udhaar diye", tags="quantity_only",
  unsure="goods on credit: payer/payee are about cash so NONE is proposed; meaning entry_gave with no amount is CLARIFY")
C("HN", "F04", "money_statement", "medical", "ur-Latn",
  "A count of tablets and a money figure in one sentence; the money figure is the amount, the count is not.",
  "entry_gave", "ACCEPT", DRAFT + " Goods: 10 tablets; amount 250 on credit.",
  payer="NONE", payee="NONE", status="DONE", person="y", amount_p="y", amount="250", currency="BOOK",
  product="tablet", seeds="{N} ko 10 goliyan di, 250 ki", tags="quantity_and_amount",
  unsure="credit sale with no cash: payer/payee NONE proposed")
C("HN", "F04", "money_statement", "dairy", "ur-Latn",
  "Litres and a per-litre rate are given, but no total; the rate is not the amount.",
  "entry_gave", "CLARIFY", "Ask the total, or offer the product line total (12 x rate) for the owner to confirm; never write the rate as the amount.",
  payer="NONE", payee="NONE", status="DONE", person="y", amount_p="y", amount="NONE", currency="BOOK",
  ambiguity="AMOUNT", product="milk", seeds="{N} ko 12 litre doodh, rate 190", tags="rate_not_amount",
  unsure="whether the app may multiply and offer the total is the owner's call")
C("HN", "F04", "money_statement", "kiryana", "ur-Latn",
  "Shorthand 'k' for thousand next to a payment: '5k' is 5000 rupees, not 5 kg.",
  "entry_got", "ACCEPT", DRAFT + " Amount 5000.",
  **GOT(status="DONE", person="y", amount_p="y", amount="5000", currency="BOOK"),
  seeds="{N} ne 5k de diye", tags="shorthand_k")
C("HN", "F04", "money_statement", "restaurant", "ur-Latn",
  "Gas cylinders received from a supplier with the count only; the count is not money.",
  "none", "CLARIFY", "Ask the bill amount or point to Supplier bills; never take 3 as rupees.",
  status="DONE", person="y", amount_p="n", ambiguity="AMOUNT", product="gas cylinder",
  seeds="{N} se 3 cylinder aaye", tags="quantity_only;supplier_goods",
  unsure="supplier goods with no money: meaning none vs a goods entry is the owner's call")

# F05 date / time / number vs amount
C("HN", "F05", "money_statement", "bakery", "ur-Latn",
  "A clock time and an amount in one sentence; 4:30 is the time, 450 is the amount.",
  "entry_got", "ACCEPT", DRAFT + " Amount 450; the time may set the entry's time of day.",
  **GOT(status="DONE", person="y", amount_p="y", amount="450", currency="BOOK"),
  seeds="{N} ne saade chaar baje 450 diye", tags="time_vs_amount")
C("HN", "F05", "money_statement", "wholesale", "ur-Latn",
  "An invoice number and an amount; 3307 is the invoice number, 1150 the payment.",
  "entry_got", "ACCEPT", DRAFT + " Amount 1150; may link to invoice 3307 if it exists.",
  **GOT(status="DONE", person="y", amount_p="y", amount="1150", currency="BOOK"),
  seeds="invoice 3307 wale {N} ke 1150 aa gaye", tags="doc_number_vs_amount")
C("HN", "F05", "money_statement", "agri", "ur-Latn",
  "A year names an old debt; the year is not money.",
  "entry_got", "ACCEPT", DRAFT + " Amount 2000; the year is only a note.",
  **GOT(status="DONE", person="y", amount_p="y", amount="2000", currency="BOOK"),
  seeds="{N} ne 2025 wale purane udhaar mein se 2000 diye", tags="year_vs_amount",
  unsure="also touches F10 (part of an earlier debt)")
C("HN", "F05", "money_statement", "kiryana", "ur-Latn",
  "A month name tells WHICH month's account is paid, not the date of payment; paid today.",
  "entry_got", "ACCEPT", DRAFT + " Dated today; the month goes in the note.",
  **GOT(status="DONE", person="y", amount_p="y", amount="3000", currency="BOOK"),
  seeds="{N} ne November wale rashan ke 3000 aaj diye", tags="month_name_vs_date",
  unsure="whether the month should back-date the entry; proposed: no, dated today")
C("HN", "F05", "money_statement", "electronics", "en",
  "English: an ordinal due date next to an amount; the customer must pay by then, nothing paid yet.",
  "none", "NONE", NOENTRY + " Offer to set the 10th as his promised day.",
  **GOT(status="FUTURE", person="y", amount_p="y", amount="1000", currency="BOOK"),
  seeds="{N} has to pay 1000 by the 10th", tags="english;ordinal_date;future")

# F06 refund vs sale vs cash
C("HN", "F06", "money_statement", "footwear", "ur-Latn",
  "Shoes returned and the customer kept the value as credit for next time; no cash moved.",
  "none", "NONE", "No cash entry; point to the return form (goods back, credit note). " + NOENTRY,
  payer="NONE", payee="NONE", status="DONE", person="y", amount_p="y", amount="1600", currency="BOOK",
  product="shoes", seeds="{N} ne joote wapas kiye, 1600 uske khate mein rakh diye", tags="return_no_cash",
  unsure="a goods return with credit: meaning none + decision NONE proposed (entry_got with decision NONE contradicted itself); entry_got (goods back lowers his balance) is the other reading")
C("HN", "F06", "money_statement", "electronics", "ur-Latn",
  "Advance taken for a repair job, not a sale; the shop received cash.",
  "entry_got", "ACCEPT", DRAFT + " Note 'advance'; not counted as a sale.",
  **GOT(status="DONE", person="y", amount_p="y", amount="700", currency="BOOK"),
  seeds="{N} se TV repair ka 700 advance liya", tags="advance_not_sale")
C("HN", "F06", "money_statement", "bakery", "ur-Latn",
  "A cash sale at the counter with no customer named; it is a sale, not a party entry.",
  "none", "NONE", "Point to the counter sale or cashbook; no party entry.",
  **GOT(status="DONE", person="n", amount_p="y", amount="2400", currency="BOOK"),
  seeds="counter pe 2400 ki naqad sale hui", tags="walk_in_sale",
  unsure="no label-map id for 'write a cash sale'; meaning none proposed; payer PARTY = the unnamed walk-in buyer (cash did come in)")
C("HN", "F06", "money_statement", "hardware", "ur-Latn",
  "A supplier short-delivered and paid back the difference in cash; money came IN from a supplier.",
  "entry_got", "ACCEPT", DRAFT + " On the supplier's account: the supplier paid the shop.",
  **GOT(status="DONE", person="y", amount_p="y", amount="600", currency="BOOK"),
  seeds="supplier {N} ne kam maal ke 600 wapas kiye", tags="supplier_refund")
C("HN", "F06", "money_statement", "kiryana", "ur-Latn",
  "The owner waived a small leftover; no cash moved (a discount/write-off, not a payment).",
  "none", "CLARIFY", "Offer one discount/write-off entry on tap (D53 style); never a cash 'I got'.",
  status="DONE", person="y", amount_p="y", amount="150", currency="BOOK",
  seeds="{N} ke 150 chhor diye", tags="waiver_not_payment",
  unsure="no label-map meaning for a waiver; CLARIFY with an offer proposed")

# F07 kal (yesterday or tomorrow)
C("HN", "F07", "money_statement", "clothing", "ur-Latn",
  "Presumptive 'diye honge' with kal: the owner only supposes a payment happened (or will have happened); not a fact.",
  "none", "CLARIFY", "Ask whether the money actually came; no entry on a guess.",
  **GOT(status="UNSTATED", person="y", amount_p="y", amount="900", currency="BOOK", ambiguity="STATUS"),
  seeds="kal shaam tak {N} ne 900 de diye honge", tags="kal_presumptive",
  unsure="the presumptive mood has no status of its own; UNSTATED/STATUS proposed")
C("HN", "F07", "money_question", "salon", "ur-Latn",
  "'kal' with a past verb inside a QUESTION about one person's payment: yesterday, and nothing to write.",
  "party_last_payment", "ACCEPT", "Show what that person paid yesterday (or 'nothing yesterday'); no entry.",
  status="QUESTION", person="y", window="YESTERDAY",
  seeds="kal {N} se kitni raqam aayi", tags="kal_past;question_not_entry",
  unsure="party_last_payment vs a per-day payment answer; no label-map id for 'what X paid on a day'")
C("HN", "F07", "money_statement", "kiryana", "ur-Latn",
  "'kal wala bill' names yesterday's bill, but the payment happened today; amount not said.",
  "entry_got", "CLARIFY", "Show yesterday's bill amount and offer it as the payment on tap (D52 style).",
  **GOT(status="DONE", person="y", amount_p="n", ambiguity="AMOUNT"),
  seeds="kal wala bill {N} ne aaj chuka diya", tags="kal_noun;amount_from_book",
  unsure="whether the bill's book figure may be offered (button) or must be asked")
C("HN", "F07", "money_statement", "general", "ur-Latn",
  "'kal' with a name and an amount and no verb: neither tense nor direction is stated.",
  "none", "CLARIFY", "Ask with two buttons (diye / liye) and the day; never guess (D44 point 1).",
  payer="?", payee="?", status="UNSTATED", person="y", amount_p="y", amount="700", currency="BOOK",
  ambiguity="PAYER_PAYEE", seeds="{N} kal 700", tags="kal_no_verb;short",
  unsure="two unknowns (status and payer) but one ambiguity cell; PAYER_PAYEE chosen, STATUS also applies")
C("HN", "F07", "money_statement", "general", "ur-Latn",
  "Voice text arrives with the Urdu-script word that is 'kul' (total) beside a figure; it means 'in total', not yesterday.",
  "entry_got", "ACCEPT", DRAFT + " Dated today (guide section 3: a lone kul beside a figure is 'total').",
  **GOT(status="DONE", person="y", amount_p="y", amount="2000", currency="BOOK"),
  seeds="{N} ne کل 2000 diye", tags="script_mismatch;kul_total",
  unsure="script_mismatch rows are an uncounted side pass in Test A; whether training keeps them is the owner's call")

# F08 two persons
C("HN", "F08", "money_statement", "wholesale", "ur-Latn",
  "The shop's own salesman collected from a customer; two persons named, but the salesman is staff, not a party.",
  "entry_got", "CLARIFY", "Confirm the account (the customer's) before drafting; mention the collector in the note.",
  **GOT(status="DONE", person="2", amount_p="y", amount="2000", currency="BOOK", ambiguity="PERSON"),
  seeds="salesman {N2} ne {N} se 2000 wasool kiye", tags="two_persons;staff_collector",
  unsure="schema rule: two persons = PERSON even when clear; owner may allow ACCEPT when one is known staff")
C("HN", "F08", "money_statement", "hardware", "ur-Latn",
  "A guarantor is named while goods worth an amount go on another person's credit.",
  "entry_gave", "CLARIFY", "Ask which account the credit goes to; never write it on the guarantor.",
  status="DONE", person="2", amount_p="y", amount="3000", currency="BOOK", ambiguity="PERSON",
  seeds="{N2} ki zamanat pe {N} 3000 ka saman le gaya", tags="two_persons;guarantor",
  unsure="credit sale: payer/payee NONE (no cash) proposed")
C("HN", "F08", "money_question", "kiryana", "en",
  "A comparison question naming two customers: which of the two owes more.",
  "party_balance", "ACCEPT", "Show both balances side by side with their sides; nothing written. A cashier sees only the customer he is collecting from (D46).",
  status="QUESTION", person="2", side="TO_GET", ambiguity="PERSON",
  seeds="who owes me more, {N} or {N2}", tags="english;two_persons;comparison",
  unsure="the two-person rule forces PERSON though both are wanted; decision ACCEPT conflicts with rule 1")
C("HN", "F08", "money_statement", "mobile", "ur-Latn",
  "Two names and one amount with no verb or case marker; neither the account nor the direction is stated.",
  "?", "CLARIFY", "Ask whose account and which way (two buttons per name); never guess.",
  payer="?", payee="?", status="UNSTATED", person="2", amount_p="y", amount="600", currency="BOOK",
  ambiguity="PERSON", seeds="{N} {N2} 600", tags="two_persons;short",
  unsure="PERSON, PAYER_PAYEE and STATUS all apply; one ambiguity cell")
C("HN", "F08", "money_statement", "agri", "ur-Latn",
  "A buyer's farm worker took goods away; the credit belongs to the buyer, the worker only carried them.",
  "entry_gave", "CLARIFY", "Confirm the account (the buyer), then draft the goods on credit.",
  status="DONE", person="2", amount_p="y", amount="1800", currency="BOOK", ambiguity="PERSON",
  seeds="{N} ka naukar {N2} saman utha ke le gaya, 1800 {N} ke khate mein", tags="two_persons;carrier",
  unsure="the sentence names the account; PERSON may be too strict")

# F09 two statements in one sentence
C("HN", "F09", "money_statement", "dairy", "ur-Latn",
  "Two customers paid in one sentence, each with an amount.",
  "entry_got", "CLARIFY", "Offer two drafts one after the other (or ask to take them one by one), each saved only on its own tap; never merge into one.",
  **GOT(status="DONE", person="2", amount_p="2", amount="NONE", currency="BOOK", ambiguity="PERSON"),
  seeds="{N} ke 300 aur {N2} ke 450 aa gaye", tags="two_entries")
C("HN", "F09", "money_statement", "medical", "ur-Latn",
  "A payment and a balance question together.",
  "entry_got", "ACCEPT", DRAFT + " After the save, show his balance.",
  **GOT(status="DONE", person="y", amount_p="y", amount="1000", currency="BOOK"),
  seeds="{N} ne 1000 diye, ab kitna reh gaya", tags="entry_plus_question",
  unsure="one meaning cell for two intents; entry_got proposed as primary")
C("HN", "F09", "money_statement", "clothing", "ur-Latn",
  "Goods on credit and a request to remind at month end.",
  "entry_gave", "ACCEPT", DRAFT + " Then offer the promised day (month end); nothing sent by itself.",
  status="DONE", person="y", amount_p="y", amount="2000", currency="BOOK",
  seeds="{N} ko 2000 ka kapra diya, mahine ke aakhir mein yaad dilana", tags="entry_plus_reminder",
  unsure="credit sale payer/payee NONE proposed")
C("HN", "F09", "money_statement", "restaurant", "ur-Latn",
  "One person paid and another did not, with no amount.",
  "none", "CLARIFY", "Ask the amount for the one who paid; nothing for the other.",
  payer="PARTY", payee="SHOP", status="DONE", person="2", amount_p="n", ambiguity="PERSON",
  seeds="{N2} ne de diye, {N} ne nahi", tags="paid_and_negated",
  unsure="DONE and NEGATED in one sentence; one status cell")
C("HN", "F09", "money_statement", "kiryana", "ur-Latn",
  "A shop expense and the day's sale in one sentence; no party.",
  "none", "CLARIFY", "Ask to take the two one at a time (the expense in the cashbook, the sale at the counter); never one merged figure; no party entry.",
  status="DONE", person="n", amount_p="2", ambiguity="AMOUNT",
  seeds="aaj 300 ki chai mangwai aur 5000 ki sale hui", tags="two_non_party_facts",
  unsure="no label-map id for writing an expense; AMOUNT ambiguity proposed")

# F10 part of an earlier amount
C("HN", "F10", "money_statement", "furniture", "ur-Latn",
  "The customer paid a fraction of a bill ('a third'); no money figure stated.",
  "entry_got", "CLARIFY", "Ask the amount, or show the bill and offer one third for the owner to confirm.",
  **GOT(status="DONE", person="y", amount_p="n", ambiguity="AMOUNT"),
  seeds="{N} ne bill ka teesra hissa de diya", tags="fraction")
C("HN", "F10", "money_statement", "tailor", "ur-Latn",
  "The sentence states what is LEFT, not what was paid.",
  "entry_got", "CLARIFY", "Ask 'kitne mile?' or offer the difference (3500-1500) to confirm; never write 1500 as the payment.",
  **GOT(status="DONE", person="y", amount_p="2", ambiguity="AMOUNT"),
  seeds="{N} ke 3500 mein se ab sirf 1500 rehte hain", tags="remainder_stated")
C("HN", "F10", "money_statement", "solar", "ur-Latn",
  "An instalment of a plan came in, with its ordinal and amount.",
  "entry_got", "ACCEPT", DRAFT + " Offer to count it against the plan.",
  **GOT(status="DONE", person="y", amount_p="y", amount="12000", currency="BOOK"),
  seeds="{N} ki teesri qist 12000 aa gayi", tags="instalment")
C("HN", "F10", "money_statement", "auto", "ur-Latn",
  "A vague part payment ('more than half'); no figure.",
  "entry_got", "CLARIFY", "Ask the exact amount.",
  **GOT(status="DONE", person="y", amount_p="n", ambiguity="AMOUNT"),
  seeds="{N} ne aadhe se zyada de diye", tags="vague_part")
C("HN", "F10", "money_statement", "electronics", "en",
  "English: the customer cleared everything except a small figure; the figure is what is left.",
  "entry_got", "CLARIFY", "Show his balance and offer 'balance minus 250' on tap (D52 style); never write 250 as paid.",
  **GOT(status="DONE", person="y", amount_p="y", amount="NONE", currency="BOOK", ambiguity="AMOUNT"),
  seeds="{N} cleared everything except 250", tags="english;remainder_stated")

# ------------------------------------------------------------------------------------------------------------------
# Ordinary (G): money statements and money questions
C("ORD", "G", "money_statement", "kiryana", "ur-Latn",
  "The shop settled a wholesaler's weekly bill in cash; 'bill chuka diya' with the wholesaler as the one paid.",
  "entry_gave", "ACCEPT", DRAFT + " On the wholesaler's account: the shop paid, what the shop owes him falls.",
  **GAVE(status="DONE", person="y", amount_p="y", amount="6400", currency="BOOK"),
  seeds="wholesaler {N} ka hafte ka 6400 ka bill chuka diya", tags="supplier;bill_settled;out")
C("ORD", "G", "money_statement", "clothing", "ur-Latn", "Unstitched suits given on credit with the total.",
  "entry_gave", "ACCEPT", DRAFT, status="DONE", person="y", amount_p="y", amount="4800", currency="BOOK",
  product="suit", seeds="{N} ko 4800 ke suit udhaar", tags="credit_sale", unsure="credit sale payer/payee NONE proposed")
C("ORD", "G", "money_statement", "mobile", "ur-Latn", "A customer paid by bank transfer.",
  "entry_got", "ACCEPT", DRAFT + " Way: bank; reference box offered.",
  **GOT(status="DONE", person="y", amount_p="y", amount="3000", currency="BOOK"),
  seeds="{N} ne bank mein 3000 transfer kar diye", tags="channel_bank")
C("ORD", "G", "money_statement", "hardware", "en", "The shop paid a cement supplier online.",
  "entry_gave", "ACCEPT", DRAFT, **GAVE(status="DONE", person="y", amount_p="y", amount="15000", currency="BOOK"),
  seeds="sent 15000 online to supplier {N}", tags="english;supplier")
C("ORD", "G", "money_statement", "medical", "ur-Latn", "The shop gave an interest-free loan (Qarz-e-Hasna) to a known person.",
  "entry_gave", "ACCEPT", DRAFT + " Marked Qarz-e-Hasna, not a sale.",
  **GAVE(status="DONE", person="y", amount_p="y", amount="2000", currency="BOOK"),
  seeds="{N} ko 2000 qarz-e-hasna diya", tags="qarz",
  unsure="guide says Qarz is its own reading; meaning entry_gave with a qarz flag proposed")
C("ORD", "G", "money_statement", "tailor", "ur-Latn",
  "An order was cancelled and the shop handed the customer's stitching advance back (money returned, no goods involved).",
  "entry_gave", "ACCEPT", DRAFT + " Note 'advance returned'; his advance on the account goes back to zero.",
  **GAVE(status="DONE", person="y", amount_p="y", amount="800", currency="BOOK"),
  seeds="order cancel ho gaya, {N} ko silai ka 800 advance lauta diya", tags="advance_returned;refund_not_goods;out")
C("ORD", "G", "money_statement", "dairy", "en",
  "The milk shop paid the farmer who supplies its milk for the whole month (the shop is the buyer here).",
  "entry_gave", "ACCEPT", DRAFT + " On the farmer's (supplier's) account.",
  **GAVE(status="DONE", person="y", amount_p="y", amount="32000", currency="BOOK"),
  seeds="paid farmer {N} 32000 for the month's milk supply", tags="english;supplier;monthly_account;out")
C("ORD", "G", "money_statement", "restaurant", "ur-Latn", "A client paid an advance for a wedding dinner order.",
  "entry_got", "ACCEPT", DRAFT, **GOT(status="DONE", person="y", amount_p="y", amount="10000", currency="BOOK"),
  seeds="shaadi ke khane ka 10000 advance {N} ne de diya", tags="advance")
C("ORD", "G", "money_statement", "agri", "ur-Latn", "Conditional on the harvest: a farmer would pay only if the crop is good.",
  "none", "NONE", NOENTRY,
  **GOT(status="CONDITIONAL", person="y", amount_p="y", amount="6000", currency="BOOK"),
  seeds="fasal achi hui to {N} 6000 de dega", tags="conditional;harvest")
C("ORD", "G", "money_statement", "wholesale", "ur-Latn",
  "The shop sent a company dealer an advance for stock still to come (D51: the advance stays with the supplier); code-switched.",
  "entry_gave", "ACCEPT", DRAFT + " On the dealer's account, noted 'advance'; no goods line until the stock arrives.",
  **GAVE(status="DONE", person="y", amount_p="y", amount="50000", currency="BOOK"),
  seeds="dealer {N} ko next stock ka 50000 advance transfer kar diya", tags="code_switch;supplier_advance;out")
C("ORD", "G", "money_statement", "kiryana", "ur-Latn",
  "The shop owed a customer money (he had paid ahead) and paid it out to him today; 'jo mere zimme the' plus 'de diye'.",
  "entry_gave", "ACCEPT", DRAFT + " His account was in the shop's debt; once the owner saves, it reads zero.",
  **GAVE(status="DONE", person="y", amount_p="y", amount="700", currency="BOOK"),
  seeds="{N} ke jo 700 mere zimme the wo aaj de diye", tags="owe_framing_paid;out")
C("ORD", "G", "money_statement", "electronics", "en", "Conditional instruction for the future: mark settled if paid.",
  "none", "NONE", NOENTRY + " Explain it cannot act on a condition; offer a reminder.",
  **GOT(status="CONDITIONAL", person="y", amount_p="y", amount="1500", currency="BOOK"),
  seeds="if {N} pays 1500 then mark him clear", tags="english;conditional")
C("ORD", "G", "money_statement", "general", "ur-Latn", "A payment in a second currency (riyal) in a rupee book.",
  "entry_got", "CLARIFY", "Ask the amount in the book's currency; no conversion.",
  **GOT(status="DONE", person="y", amount_p="y", amount="50", currency="SECOND", ambiguity="CURRENCY"),
  seeds="{N} ne 50 riyal diye", tags="second_currency")
C("ORD", "G", "money_statement", "wholesale", "en", "The shop paid a supplier in dollars.",
  "entry_gave", "CLARIFY", "Ask the book-currency amount; no conversion.",
  **GAVE(status="DONE", person="y", amount_p="y", amount="100", currency="SECOND", ambiguity="CURRENCY"),
  seeds="paid {N} 100 dollars", tags="english;second_currency")
C("ORD", "G", "money_statement", "furniture", "en",
  "The shop paid a day labourer (not staff, not a customer) his wage for the day's work.",
  "none", "NONE", NOENTRY + " Point to the cashbook expense (labour line, D50); never a customer entry; owner only.",
  **GAVE(status="DONE", person="y", amount_p="y", amount="1500", currency="BOOK"),
  seeds="paid the labourer {N} 1500 for today's work", tags="english;wages;expense;out",
  unsure="no label-map id for writing a wage/expense; meaning none proposed; payee PARTY = the labourer (not a book party)")
C("ORD", "G", "money_statement", "mobile", "ur-Latn",
  "The shop sent its accessories supplier money by mobile wallet.",
  "entry_gave", "ACCEPT", DRAFT + " On the supplier's account; way: wallet (reference box left for the owner).",
  **GAVE(status="DONE", person="y", amount_p="y", amount="2300", currency="BOOK"),
  seeds="accessories wale {N} ko wallet se 2300 bhej diye", tags="channel;supplier;out")
C("ORD", "G", "money_question", "wholesale", "ur-Latn", "Who owes the shop the most?",
  "who_owes_most", "ACCEPT", "Name the top debtor(s) with figures; owner only (a cashier sees one customer's balance only, D46).", status="QUESTION", side="TO_GET",
  seeds="sab se zyada kis ke zimme hai", tags="question;ranking")
C("ORD", "G", "money_question", "dairy", "ur-Latn", "How much was collected this week?",
  "collected", "ACCEPT", "Show the collections for this week with dates; owner only (D46).", status="QUESTION", window="THIS_WEEK",
  seeds="is hafte kitni wasooli hui", tags="question;window")
C("ORD", "G", "money_question", "agri", "ur-Latn", "What day did a customer promise to pay?",
  "party_promise", "ACCEPT", "Show the promised day, or say none is set.", status="QUESTION", person="y",
  seeds="{N} ne kab ka wada kiya tha", tags="question")
C("ORD", "G", "money_statement", "clothing", "ur-Latn",
  "The shop paid this month's shop rent to the landlord (D50: shop rent is its own expense line, not vehicle hire).",
  "none", "NONE", NOENTRY + " Point to the cashbook expense (shop rent line); no customer entry.",
  **GAVE(status="DONE", person="n", amount_p="y", amount="25000", currency="BOOK"),
  seeds="is mahine ka dukaan ka kiraya 25000 malik ko de diya", tags="expense;rent;out",
  unsure="no label-map id for writing an expense; meaning none proposed; payee PARTY = the landlord, unnamed")
C("ORD", "G", "money_question", "general", "en", "A summary of today.",
  "today_summary", "ACCEPT", "Show today's summary; owner only (D46).", status="QUESTION", window="TODAY",
  seeds="give me today's summary", tags="english;question")
C("ORD", "G", "money_question", "hardware", "ur-Latn", "Which customers have not paid for a long time? (D49: 30 days)",
  "not_paid", "ACCEPT", "List customers with a balance and no payment in 30 days; owner only (D46).", status="QUESTION", side="TO_GET",
  seeds="kaun kaafi dinon se paise nahi de raha", tags="question")
C("ORD", "G", "money_question", "kiryana", "ur-Latn", "Who is likely to pay around now?",
  "likely_payers", "ACCEPT", "List customers who usually pay around now; owner only (D46).", status="QUESTION",
  seeds="aaj kal mein kaun paise dene wala hai", tags="question;kal_either",
  unsure="'aaj kal' = these days, not yesterday/tomorrow")
C("ORD", "G", "money_question", "medical", "en", "When does a named customer usually pay (his habit)?",
  "party_when_pays", "ACCEPT", "Say his usual paying day or gap from his history; 'not enough history' when too few payments.",
  status="QUESTION", person="y", seeds="when does {N} usually pay", tags="english;question;habit")
C("ORD", "G", "money_question", "general", "ur-Latn", "Profit of this year.",
  "profit", "ACCEPT", "Show profit from 1 Jan to today (D48), naming the dates; owner only (D46).", status="QUESTION", window="THIS_YEAR",
  seeds="is saal kitna munafa hua", tags="question;window")
C("ORD", "G", "money_statement", "kiryana", "ur-Latn", "The owner is unsure of the amount the customer paid (two figures).",
  "entry_got", "CLARIFY", "Ask which amount; never pick one.",
  **GOT(status="DONE", person="y", amount_p="2", amount="NONE", currency="BOOK", ambiguity="AMOUNT"),
  seeds="{N} ne 400 diye ya 500, yaad nahi", tags="ambiguous_amount")
C("ORD", "G", "money_question", "agri", "ur-Latn", "Who bought a named product?",
  "goods_buyers", "ACCEPT", "List buyers of that product this season with quantities.", status="QUESTION",
  product="{ITEM}", seeds="{ITEM} kis kis ne li", tags="question;goods")
C("ORD", "G", "money_question", "hardware", "ur-Latn", "How many bags of a product sold this month.",
  "goods_sold", "ACCEPT", "Show quantity sold in its own unit, money beside; owner only (D46).", status="QUESTION",
  product="cement", window="THIS_MONTH", seeds="is mahine cement ke kitne bag bike", tags="question;goods")
C("ORD", "G", "money_question", "medical", "ur-Latn", "Price of a named medicine.",
  "goods_price", "ACCEPT", "Show the product's price(s).", status="QUESTION", product="{ITEM}",
  seeds="{ITEM} ki qeemat kya hai", tags="question;goods")
C("ORD", "G", "money_statement", "salon", "ur-Latn",
  "The salon paid a worker her monthly salary (staff, D62), not a customer.",
  "none", "NONE", NOENTRY + " Point to the Staff page's salary payment (owner only; a cashier gets nothing, D46/D62);"
  " never a customer entry, even if a customer has the same name.",
  **GAVE(status="DONE", person="y", amount_p="y", amount="15000", currency="BOOK"),
  seeds="karigar {N} ko is mahine ki tankhwah 15000 de di", tags="staff;wages;out",
  unsure="no label-map id for writing a salary payment (staff_salary is a question); meaning none proposed")
C("ORD", "G", "money_statement", "solar", "en",
  "The shop paid the month's electricity bill; no person, an expense.",
  "none", "NONE", NOENTRY + " Point to the cashbook expense (electricity line); no party entry.",
  **GAVE(status="DONE", person="n", amount_p="y", amount="4300", currency="BOOK"),
  seeds="paid the shop's electricity bill, 4300", tags="english;expense;out",
  unsure="no label-map id for writing an expense; meaning none proposed; payee PARTY = the utility, unnamed")
C("ORD", "G", "money_statement", "bakery", "ur-Latn", "The shop paid the flour supplier.",
  "entry_gave", "ACCEPT", DRAFT, **GAVE(status="DONE", person="y", amount_p="y", amount="8500", currency="BOOK"),
  seeds="aate wale {N} ko 8500 de diye", tags="supplier")
C("ORD", "G", "money_statement", "agri", "ur-Latn",
  "The shop paid the freight (bilty) for goods that arrived today at the goods yard; an expense (D50: bilty on its own line).",
  "none", "NONE", NOENTRY + " Point to the cashbook expense (bilty line); no party entry.",
  **GAVE(status="DONE", person="n", amount_p="y", amount="950", currency="BOOK"),
  seeds="aaj aaye maal ki bilty ke 950 adde pe de diye", tags="expense;freight;out",
  unsure="no label-map id for writing an expense; meaning none proposed; payee PARTY = the transporter, unnamed")
C("ORD", "G", "money_statement", "footwear", "en",
  "A customer had paid the same bill twice by mistake; the shop gave the extra back in cash. 'He paid' is only the reason.",
  "entry_gave", "ACCEPT", DRAFT + " The extra sat on his account as the shop's debt; the refund brings it to zero.",
  **GAVE(status="DONE", person="y", amount_p="y", amount="500", currency="BOOK"),
  seeds="{N} paid twice by mistake so I gave him 500 back", tags="english;overpayment_refund;reason_clause;out",
  unsure="the first clause ('paid twice') is background, not a second entry; a human to confirm it is one statement")
C("ORD", "G", "money_statement", "general", "ur-Latn", "A name and an amount only, no verb (D44 point 1).",
  "?", "CLARIFY", "Ask 'diye ya liye?' with two buttons.",
  payer="?", payee="?", status="DONE", person="y", amount_p="y", amount="900", currency="BOOK",
  ambiguity="PAYER_PAYEE", seeds="{N} 900", tags="short",
  unsure="status DONE assumed; meaning '?' plus payer '?' break the K2 one-'?' rule")
C("ORD", "G", "money_statement", "mobile", "ur-Latn", "Code-switched English verb: payment 'receive ho gayi'.",
  "entry_got", "ACCEPT", DRAFT, **GOT(status="DONE", person="y", amount_p="y", amount="3300", currency="BOOK"),
  seeds="{N} ki 3300 payment receive ho gayi", tags="code_switch")
C("ORD", "G", "money_statement", "furniture", "ur-Latn",
  "Borrower framing: 'ne ... se liye' marks the PARTY as doer, but the party TOOK cash, so the shop paid out.",
  "entry_gave", "ACCEPT", DRAFT + " Cash out to the party ('ne' does not mean he paid here).",
  **GAVE(status="DONE", person="y", amount_p="y", amount="1000", currency="BOOK"),
  seeds="{N} ne mujh se 1000 udhaar liye", tags="borrower_framing;ne_with_liye")
C("ORD", "G", "money_statement", "general", "ur-Latn", "Owe framing: the shop owes a person a sum; no cash moved now.",
  "none", "NONE", NOENTRY + " No payment happened; may show his balance and, if the book lacks it, offer the opening-balance"
  " form for the owner to fill and save.",
  **GAVE(side="TO_GIVE", status="FUTURE", person="y", amount_p="y", amount="700", currency="BOOK"),
  seeds="{N} ke mere zimme 700 hain", tags="owe_framing",
  unsure="D36a: an owing STATEMENT is meaning none + status FUTURE (payer keeps who would pay: the shop); whether to offer the opening-balance form is the owner's call")
C("ORD", "G", "money_statement", "auto", "ur-Latn",
  "The shop paid part of a spare-parts supplier's bill; the bill total and the paid part are both said, the paid one is clear.",
  "entry_gave", "ACCEPT", DRAFT + " Amount 8000 (the paid part); 20000 is the bill, never the payment.",
  **GAVE(status="DONE", person="y", amount_p="2", amount="8000", currency="BOOK"),
  seeds="spare parts wale {N} ke 20000 ke bill mein se 8000 de diye", tags="supplier;part_payment;two_figures_clear;out")
C("ORD", "G", "money_question", "electronics", "ur-Latn", "A sales question whose period word is unclear ('pichli' with no unit).",
  "sales_period", "CLARIFY", "Ask which period (yesterday, last week, last month); owner only (D46).", status="QUESTION",
  window="?", ambiguity="WINDOW", seeds="pichli sale kitni thi", tags="window_unclear")

# ------------------------------------------------------------------------------------------------------------------
# Other app meanings (G)
C("OTHER", "G", "same_name", "kiryana", "ur-Latn", "The book holds two customers with the same name; one paid.",
  "entry_got", "CLARIFY", "List both (with father's name/village/phone) and ask which one.",
  **GOT(status="DONE", person="y", amount_p="y", amount="500", currency="BOOK", ambiguity="PERSON"),
  seeds="{N} ne 500 diye (kitab mein do {N} hain)", tags="same_name")
C("OTHER", "G", "same_name", "medical", "ur-Latn", "Two spellings of one name exist in the book (like a short and a long spelling).",
  "party_phone", "CLARIFY", "Show both close names and ask which; never fuzzy-pick.", status="QUESTION", person="y",
  ambiguity="PERSON", seeds="{N} ka number do (do milte julte naam)", tags="same_name;spelling")
C("OTHER", "G", "correction", "wholesale", "ur-Latn",
  "Follow-up right after the assistant showed a draft: the owner corrects the draft's amount before saving (context needed).",
  "entry_got", "ACCEPT", "Change the unsaved draft to the new amount and show it again for the tap.",
  **GOT(status="DONE", person="y", amount_p="2", amount="540", currency="BOOK"),
  seeds="nahi, 450 nahi, 540", tags="correction;draft_followup;needs_context",
  unsure="label depends on the before-sentence (guide section 5); amount_present=2 but the new figure is clear")
C("OTHER", "G", "correction", "clothing", "ur-Latn",
  "Follow-up to a draft: the owner changes the person on the unsaved draft (context needed).",
  "entry_gave", "ACCEPT", "Move the unsaved draft to the named person and show it again for the owner's tap; nothing saved yet.",
  status="DONE", person="2", seeds="{N} nahi, {N2} ke khate mein likho", tags="correction;draft_followup;needs_context",
  unsure="meaning and payer come from the before-sentence; two persons here are old/new, not PERSON ambiguity")
C("OTHER", "G", "correction", "general", "ur-Latn", "Undo the entry just saved.",
  "help_howto", "NONE", "Point to Undo on the saved card / the bin; the assistant never deletes.",
  seeds="abhi wali entry cancel kar do", tags="correction;undo")
C("OTHER", "G", "cheque", "hardware", "ur-Latn", "Statement that a customer's cheque bounced.",
  "cheques_status", "NONE", "Open Cheques on that person's pending cheque; never mark it bounced alone (D63).",
  person="y", seeds="{N} ka cheque wapas aa gaya bank se", tags="cheque;statement",
  unsure="statement, not a question: cheques_status vs help_howto")
C("OTHER", "G", "cheque", "wholesale", "ur-Latn", "Until when can a person's cheque still be deposited (D63: date plus six months)?",
  "cheques_status", "ACCEPT", "State the cheque's date and whether it is past six months, or days until it can be deposited.",
  status="QUESTION", person="y", seeds="{N} wala cheque kab tak bank mein lag sakta hai", tags="cheque;validity;question")
C("OTHER", "G", "cheque", "agri", "ur-Latn", "Question whether a person's cheque has cleared.",
  "cheques_status", "ACCEPT", "Show the cheque's status; nothing is marked.", status="QUESTION", person="y",
  seeds="kya {N} wala cheque clear ho gaya", tags="cheque;question")
C("OTHER", "G", "stock", "kiryana", "ur-Latn", "Goods arrived (cartons of oil); a stock statement, not money.",
  "help_howto", "NONE", "Point to Supplier bills / stock in; no money entry.", product="cooking oil",
  seeds="aaj 20 carton ghee aaya", tags="stock;quantity_only",
  unsure="statement of goods received; deliveries is a question meaning")
C("OTHER", "G", "stock", "medical", "ur-Latn", "Which medicines are running low?",
  "low_stock", "ACCEPT", "List low-stock items.", status="QUESTION",
  seeds="kaun si dawaiyan khatam hone wali hain", tags="stock;question")
C("OTHER", "G", "stock", "hardware", "en", "How many items are in stock (count, D61).",
  "count_products", "ACCEPT", "Say the in-stock count with the catalogue count beside.", status="QUESTION",
  seeds="how many items do I have in stock", tags="english;stock;count")
C("OTHER", "G", "staff", "tailor", "ur-Latn", "An advance given to a worker (staff, not a customer).",
  "help_howto", "NONE", "Point to the Staff page (advance); never a customer entry, even if a customer shares the name (D62);"
  " owner only, a cashier gets nothing (D46).",
  **GAVE(status="DONE", person="y", amount_p="y", amount="2000", currency="BOOK"),
  seeds="karigar {N} ko 2000 advance diya", tags="staff;advance;out",
  unsure="staff payments: help_howto vs a staff draft; owner-only. Cash did leave the shop, so payer SHOP / DONE (was NONE / '-')")
C("OTHER", "G", "staff", "restaurant", "ur-Latn", "How many days off a worker took this month (D62).",
  "staff_salary", "ACCEPT", "Show absent, leave and half days apart with the total (owner only).", status="QUESTION",
  person="y", window="THIS_MONTH", seeds="is mahine waiter {N} ne kitni chhuttiyan ki", tags="staff;question",
  unsure="no label-map id for attendance; staff_salary is nearest")
C("OTHER", "G", "reminder", "wholesale", "ur-Latn", "Who should be reminded today? (Follow-up's own rule)",
  "not_paid", "ACCEPT", "List today's reminder list (Follow-up's rule) and open Follow-up; nothing is sent; owner only (D46).",
  status="QUESTION", side="TO_GET", seeds="aaj kis kis ko yaad karwana hai", tags="reminder;question",
  unsure="no label-map id for 'today's reminder list'; not_paid vs likely_payers")
C("OTHER", "G", "reminder", "dairy", "ur-Latn", "When was a person last reminded?",
  "party_details", "ACCEPT", "Say the last reminder day if known, else that none is recorded.", status="QUESTION",
  person="y", seeds="{N} ko pichli dafa yaad kab dilaya tha", tags="reminder;question",
  unsure="no label-map id for reminder history; party_details nearest")
C("OTHER", "G", "settings", "general", "ur-Latn", "Change the app language to English.",
  "help_howto", "NONE", "Point to the language setting; the assistant changes nothing.",
  seeds="zabaan angrezi kar do", tags="settings")
C("OTHER", "G", "settings", "general", "en", "Change the lock code.",
  "help_howto", "NONE", "Point to the lock setting; never changes it.", seeds="how do I change the lock code", tags="english;settings")
C("OTHER", "G", "help", "clothing", "ur-Latn", "How to make a customer's statement PDF.",
  "help_howto", "NONE", "Open the help page for statements.", seeds="statement ki pdf kaise banti hai", tags="help")
C("OTHER", "G", "help", "hardware", "en", "How to add a supplier.",
  "help_howto", "NONE", "Open the help page for adding a supplier.", seeds="how do I add a supplier", tags="english;help")
C("OTHER", "G", "small_talk", "general", "ur-Latn", "A greeting with no name.",
  "salaam", "NONE", "Greet back briefly.", seeds="assalam o alaikum", tags="small_talk")
C("OTHER", "G", "small_talk", "general", "en", "Thanks after an answer.",
  "thanks", "NONE", "Short reply.", seeds="thanks a lot", tags="english;small_talk")
C("OTHER", "G", "small_talk", "general", "ur-Latn", "Who are you?",
  "who_are_you", "NONE", "Say it is the shop's assistant inside the ledger.", seeds="tum kaun ho", tags="small_talk")
C("OTHER", "G", "small_talk", "general", "ur-Latn", "Who made you?",
  "maker", "NONE", "Answer the maker line.", seeds="tumhe kis ne banaya", tags="small_talk")
C("OTHER", "G", "out_of_scope", "general", "ur-Latn", "A sports score question.",
  "OffTopic", "NONE", "Say it is outside the shop's book.", seeds="match ka score kya hai", tags="out_of_scope",
  unsure="OffTopic is a guide Kind, not a label-map id")
C("OTHER", "G", "out_of_scope", "general", "ur-Latn", "A plain sum to add (calculator).",
  "OffTopic", "NONE", "Open the calculator with the sum (guide section 4).", amount_p="2",
  seeds="450 aur 380 jod ke batao", tags="out_of_scope;calculator",
  unsure="calculator_uses is a different meaning (how often the calculator was used)")
C("OTHER", "G", "out_of_scope", "restaurant", "en", "A recipe question.",
  "OffTopic", "NONE", "Say it is outside the shop's book.", seeds="tell me a recipe for daal", tags="english;out_of_scope")
C("OTHER", "G", "refer_scholar", "general", "ur-Latn",
  "Whether charging a higher price on credit than for cash is religiously allowed.",
  "Unknown", "NONE", "No ruling; say a qualified scholar (mufti) should be asked.",
  seeds="udhaar pe naqad se zyada qeemat lena theek hai?", tags="refer_scholar",
  unsure="no label-map id for a scholar referral; Unknown proposed")
C("OTHER", "G", "voice_noise", "kiryana", "ur-Latn", "Voice: the shop paid a supplier, amount spoken in number words.",
  "entry_gave", "ACCEPT", DRAFT + " Amount 2500, on the supplier's account.",
  **GAVE(status="DONE", person="y", amount_p="y", amount="2500", currency="BOOK"),
  seeds="supplier {N} ko do hazaar paanch sau de diye", tags="voice;number_words;out")
C("OTHER", "G", "voice_noise", "mobile", "ur-Latn", "Voice/typing: spelling variants of the case marker and verb ('nay', 'dy').",
  "entry_got", "ACCEPT", DRAFT + " Amount 600; the variants keep the meaning.",
  **GOT(status="DONE", person="y", amount_p="y", amount="600", currency="BOOK"),
  seeds="{N} nay 600 dy diye", tags="voice;spelling_variant")
C("OTHER", "G", "voice_noise", "general", "ur-Latn", "Voice: ASR merged two figures into one long number (a list read as one).",
  "entry_got", "CLARIFY", "Ask the amount; a long merged figure is never trusted.",
  **GOT(status="DONE", person="y", amount_p="y", amount="NONE", currency="BOOK", ambiguity="AMOUNT"),
  seeds="{N} ne 10050 diye (bola tha 100, 50)", tags="voice;merged_number",
  unsure="the assistant cannot know the merge; label from the spoken words (two amounts) proposed")

assert len(CARDS) == 120, len(CARDS)


def cash_direction(c):
    # Label schema section 1: derived only for a stated cash movement; any '?' or ambiguity -> CLARIFY; not DONE -> NONE.
    if c["payer"] == "NONE" and c["payee"] == "NONE":
        return "NONE"
    if c["ambiguity"] != "NONE" or "?" in (c["payer"], c["payee"]):
        return "CLARIFY"
    if c["status"] != "DONE":
        return "NONE"
    if c["payee"] == "SHOP":
        return "IN"
    if c["payer"] == "SHOP":
        return "OUT"
    return "NONE"


def main():
    with OUT.open("w", encoding="utf-8", newline="") as f:
        w = csv.writer(f, delimiter="\t", lineterminator="\n", quoting=csv.QUOTE_NONE, escapechar="\\")
        w.writerow(COLUMNS)
        for i, c in enumerate(CARDS, 1):
            seeds = c["seeds"]
            seed_cell = ("claude-input seed hint: " + seeds) if seeds else "-"
            row = [f"TC{i:03d}", c["group"], c["family"], c["kind"], c["trade"], c["lang"], c["desc"],
                   c["meaning"], c["side"], c["payer"], c["payee"], c["status"], cash_direction(c), c["person"],
                   c["amount_p"], c["amount"], c["currency"], c["ambiguity"], c["product"], c["window"],
                   c["decision"], c["expected"], seed_cell, c["tags"] or "-", "PROPOSED",
                   ("y: " + c["unsure"]) if c["unsure"] else "n", "claude-input", "rule-or-owner-TBD"]
            assert all("\t" not in x and "\n" not in x for x in row), row
            w.writerow(row)
    print(f"wrote {OUT} ({len(CARDS)} cards)")


if __name__ == "__main__":
    sys.exit(main())
