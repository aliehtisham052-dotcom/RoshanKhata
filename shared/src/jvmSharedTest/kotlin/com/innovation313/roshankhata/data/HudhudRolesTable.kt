package com.innovation313.roshankhata.data

/**
 * The roles matrix of the assistant's answers (plan B7, 24 Nov 2026): for every kind of question ([Hudhud.Ask]) and every
 * role, who may be told what. This file is only DATA, with no reference to Access, Room or the answer classes, so the
 * plain-Kotlin harness can compile it; three tests read it:
 *
 *  - [HudhudRolesTableTest] (runs in the harness) holds the table to the source: every kind of question and every facet
 *    has a row, and the answer code asks the gate the row says it asks;
 *  - HudhudRolesMatrixTest (desktopTest, over a real book) asks every kind as every role and holds the cards to the table;
 *  - HudhudRolesAnswersTest (phone, Robolectric) and HudhudRolesDeskTest (the computer's panel) do the same over their own
 *    environment.
 *
 * All names, numbers and amounts here are invented (lesson 80). A marker is a text no real answer holds by chance.
 */
object HudhudRolesTable {

    /** Who is asking. [HELPER] is a read-only copy of the book (ViewerMode, a secrets = false export). */
    enum class Role { OWNER, MANAGER, CASHIER, LOCKED, HELPER, DESK_CASHIER }

    /**
     * What a card needs before it tells a fact: the gate's own name ([AnswerGate]). [BACKUP] is AnswerGate.backup(), Access's
     * BACKUP permission (owner only, D18; BC-1322, 16 Dec 2026): held by the same roles as [SETTINGS], kept apart so the table names the
     * gate the card really asks. [HUDHUD] is AnswerGate.hudhud(): Hudhud's own settings, the owner or a manager (held as [REPORTS]).
     */
    enum class Gate { OPEN, REPORTS, STAFF, SETTINGS, BACKUP, HUDHUD }

    /**
     * How a kind of question is held:
     *  - [OPEN]   nothing private; anyone who may open the sheet is told;
     *  - [GATED]  the whole card needs its [Gate];
     *  - [FACETS] the gate depends on the facet; see the facet tables below;
     *  - [WRAP]   it only carries other questions and says what they say;
     *  - [FORM]   it offers a form to fill in; a read-only copy refuses it.
     */
    enum class Held { OPEN, GATED, FACETS, WRAP, FORM }

    data class Row(val held: Held, val gate: Gate = Gate.OPEN, val why: String = "")

    /** One row for every [Hudhud.Ask] subtype, by its simple name. */
    val ASK: Map<String, Row> = mapOf(
        "Figure" to Row(Held.GATED, Gate.REPORTS, "every sum; a cashier is told only his own sales today"),
        "Parties" to Row(Held.OPEN, why = "a customer's balance: the Khata list is every signed-in user's; a supplier's (the shop's payable) only with REPORTS (BC-828, as BC-814)"),
        "BackupStatus" to Row(Held.GATED, Gate.BACKUP, "the Backup screen is the owner's: since D18 (batch F1) the card is told to the owner alone, a manager and a cashier get the owner-only refusal (AnswerGate.backup; BC-1322)"),
        "Drawer" to Row(Held.GATED, Gate.REPORTS, "the cash expected would say how much could go missing unseen"),
        "Help" to Row(Held.OPEN, why = "a how-to page; its last line names who may open the screen"),
        "Salaam" to Row(Held.OPEN), "Hello" to Row(Held.OPEN), "Chat" to Row(Held.OPEN), "Unknown" to Row(Held.OPEN),
        "OffTopic" to Row(Held.OPEN, why = "a sum typed by the owner is worked out, never read from the book"),
        "Abilities" to Row(Held.OPEN, why = "the list is cut to what this person may ask (reports, viewer)"),
        "Period" to Row(Held.GATED, Gate.REPORTS),
        "Moved" to Row(Held.OPEN, why = "what one named customer paid or took: his own Khata page (finding F2)"),
        "Entry" to Row(Held.FORM, why = "the card says what was understood; the phone's read-only copy cannot write"),
        "Entries" to Row(Held.FORM),
        "WhenPays" to Row(Held.GATED, Gate.REPORTS, "the Payment Radar is behind REPORTS"),
        "Today" to Row(Held.FACETS, why = "the day's counts for all, the figures with REPORTS; the bell's cash-flow gap only with REPORTS (BC-828)"),
        "Person" to Row(Held.FACETS, why = "see PERSON"),
        "Goods" to Row(Held.FACETS, why = "see GOODS"),
        "Shop" to Row(Held.FACETS, why = "see SHOP"),
        "About" to Row(Held.OPEN, why = "the app, its maker, its history; no book data"),
        "Clock" to Row(Held.OPEN),
        "Count" to Row(Held.FACETS, why = "see COUNT"),
        "Status" to Row(Held.FACETS, why = "see STATUS"),
        "Record" to Row(Held.FACETS, why = "see RECORD"),
        "Deliveries" to Row(Held.OPEN, why = "the bills that came: the Supplier bills screen is every signed-in user's (CI, 24 Nov 2026)"),
        "Activity" to Row(Held.GATED, Gate.REPORTS, "who did what and for how much"),
        "Collected" to Row(Held.GATED, Gate.REPORTS),
        "NeedName" to Row(Held.FACETS, why = "the private note's list says a read-only copy holds none"),
        "Cashbook" to Row(Held.GATED, Gate.REPORTS),
        "Returns" to Row(Held.GATED, Gate.REPORTS),
        "Counter" to Row(Held.FACETS, why = "see COUNTER: every facet is REPORTS"),
        "Act" to Row(Held.OPEN), "Voice" to Row(Held.OPEN), "Look" to Row(Held.OPEN), "LookDone" to Row(Held.OPEN),
        "CallMe" to Row(Held.GATED, Gate.HUDHUD, "what he calls the OWNER, kept on this device: his settings' own gate, so no cashier's \"mera naam ... hai\" (BC-2601)"),
        "TopGoods" to Row(Held.GATED, Gate.REPORTS),
        "Qarz" to Row(Held.GATED, Gate.REPORTS),
        "Automations" to Row(Held.OPEN, why = "which notices are on and when; no figure (finding F3)"),
        "NeedGoods" to Row(Held.OPEN, why = "product names only; the facet's own answer is gated when it is asked"),
        "Paper" to Row(Held.FACETS, why = "see PAPER"),
        "OnDays" to Row(Held.FACETS, why = "see DATED"),
        "Both" to Row(Held.WRAP), "Compare" to Row(Held.GATED, Gate.REPORTS), "SpanLimit" to Row(Held.WRAP),
        "Now" to Row(Held.WRAP), "Guessed" to Row(Held.WRAP), "DidYouMean" to Row(Held.WRAP),
        "Why" to Row(Held.GATED, Gate.REPORTS, "facts about a figure, never a cause the book cannot show"),
        "Trend" to Row(Held.GATED, Gate.REPORTS, "the sales of a span against the span before it: the same figures as Why"),
        "Advise" to Row(Held.GATED, Gate.REPORTS, "whom to chase first (dues by age, the Radar) and the next 30 days (Cash flow): money owed and due"),
        "Took" to Row(Held.OPEN, why = "what one named customer took: his own Khata page, as Moved"),
        "Rank" to Row(Held.GATED, Gate.REPORTS, "D57/D59 rankings: each customer's sale value, credit and pace are shop figures (D46)"),
        "Tally" to Row(Held.FACETS, why = "D61: how many customers owe or are settled is REPORTS (D46); companies and pesticides open as the Products page"),
        "Cheque" to Row(Held.GATED, Gate.REPORTS, "D63: a cheque's date, amount and how long it is good are the Cheques page's figures (D46)"),
        "Limit" to Row(Held.GATED, Gate.REPORTS, "D58: a customer's limit, room, pace and promises are shop figures; a cashier sees only his balance (D46)"),
        "Cheapest" to Row(Held.GATED, Gate.REPORTS, "D60: suppliers' rates are the Purchase rates page's (REPORTS)"),
        "NoHistory" to Row(Held.OPEN),
        "Remove" to Row(Held.OPEN, why = "BC-805: an account to delete is told where the app's own delete is; no figure, the man's name as the Khata list shows it; the how-to only with EDIT_BOOK (BC-821)"),
        "Notebook" to Row(Held.GATED, Gate.SETTINGS, "BC-807: the owner's notebook (D75) is the Notebook screen's, owner only (SETTINGS)"),
        "Remind" to Row(Held.GATED, Gate.REPORTS, "track E: whom to remind today is Follow-up's list of who owes and is due, with each one's balance"),
        "Reorder" to Row(Held.GATED, Gate.REPORTS, "track E: what to order, quantities worked from the sales (as SOLD, COVER) and the supplier's name (as SUPPLIERS); the draft likewise"),
        "Exists" to Row(Held.OPEN, why = "track A: whether an account of a name exists, no figure; a supplier (the shop's payable) is confirmed only with REPORTS, a cashier is told no CUSTOMER of that name was found (balanceShown, BC-828)"),
        "Meant" to Row(Held.FACETS, why = "the understanding model's reading: an existing question's own gate, every plan and list REPORTS, the staff and who changed what STAFF, refused in MeantAnswer.lay before the book is read (MeantAnswerTest asks every meaning as a cashier)"),
        "Knowledge" to Row(Held.OPEN, why = "a meaning or a formula from its source, a sum of the sentence's own figures, or a refusal: no book figure (Marhala 9)")
    )

    /** Facet tables: "Enum.ENTRY" to the gate its card asks. An entry not listed is a failure of the table test. */
    private fun facets(prefix: String, gate: Gate, vararg names: String) = names.associate { "$prefix.$it" to gate }

    /**
     * A customer's facts: his Khata page is open to every signed-in user; the note is held by "a read-only copy holds none". A
     * supplier's balance line is left out of every facet without REPORTS ([SUPPLIER_BALANCE], BC-828).
     */
    val PERSON: Map<String, Gate> =
        facets("Facet", Gate.OPEN, "PHONE", "DETAILS", "LAST_PAYMENT", "LAST_ENTRY", "SINCE", "LIMIT", "PROMISE", "ENTRIES", "NOTE")

    /**
     * A product's facts. COST, SUPPLIERS, SOLD and COVER are the owner's and a manager's (REPORTS); a last delivery's rate and
     * an overview's rate lines are REPORTS inside an otherwise open card (listed [GOODS_PARTLY]).
     */
    val GOODS: Map<String, Gate> =
        facets("GoodsFacet", Gate.OPEN, "OVERVIEW", "PRICE", "STOCK", "LAST_IN", "BUYERS", "LABEL", "BARCODE", "PACK", "TAX", "SHELF",
            "ADDED", "BATCHES", "SCHEME") +
            facets("GoodsFacet", Gate.REPORTS, "COST", "SUPPLIERS", "SOLD", "COVER")

    /** Open cards that hold a REPORTS-only line (a rate), checked in the source by [HudhudRolesTableTest]. */
    val GOODS_PARTLY: Set<String> = setOf("GoodsFacet.OVERVIEW", "GoodsFacet.LAST_IN")

    /** The shop's profile: the name, address, phone, currency and trade are printed on what a cashier hands out. */
    val SHOP: Map<String, Gate> =
        facets("ShopFacet", Gate.OPEN, "NAME", "ADDRESS", "PHONE", "CURRENCY", "TRADE") +
            facets("ShopFacet", Gate.SETTINGS, "EMAIL", "TAX", "BANK", "COUNTRY") +
            ("ShopFacet.ALL" to Gate.OPEN)

    /** Counts: the staff head count is the owner's; the others tell money only with REPORTS. */
    val COUNT: Map<String, Gate> =
        facets("Thing", Gate.OPEN, "CUSTOMERS", "SUPPLIERS", "PRODUCTS", "CALCULATIONS", "APP_OPENS") +
            facets("Thing", Gate.STAFF, "STAFF") +
            facets("Thing", Gate.OPEN, "ENTRIES", "INVOICES", "BILLS", "TICKETS")

    /** The counts whose card also holds an amount behind REPORTS. */
    val COUNT_PARTLY: Set<String> = setOf("Thing.ENTRIES", "Thing.INVOICES", "Thing.BILLS", "Thing.TICKETS")

    /** "Which are still open": the cheques, plans, bills, the book as a whole and the salaries. */
    val STATUS: Map<String, Gate> =
        facets("StatusOf", Gate.REPORTS, "CHEQUES", "PLANS", "BOOK", "INVOICES") +
            facets("StatusOf", Gate.OPEN, "BILLS") +
            facets("StatusOf", Gate.STAFF, "STAFF") +
            facets("StatusOf", Gate.OPEN, "LOW_STOCK")

    val RECORD: Map<String, Gate> =
        facets("RecordFacet", Gate.STAFF, "STAFF_PAY", "STAFF_PAID", "ATTENDANCE", "STAFF_PERSON") +
            facets("RecordFacet", Gate.REPORTS, "PLAN", "PLAN_CLOSED", "CHEQUE")

    val COUNTER: Map<String, Gate> = facets(
        "CounterFacet", Gate.REPORTS, "BIGGEST", "LAST_TICKET", "BY_CASHIER", "DISCOUNTS", "TAX", "ON_ACCOUNT", "PAY_WAYS", "VOIDED",
        "RETURN_REASONS", "RETURN_WAYS", "RETURN_GOODS", "SHIFTS", "SHIFT_SHORT", "DAY_COUNT", "LOYALTY", "WRITTEN_OFF",
        "STOCK_CHANGES", "LAST_COUNT"
    )

    val PAPER: Map<String, Gate> = facets("PaperOf", Gate.REPORTS, "ORDER", "INVOICE", "SCHEMES") +
        facets("PaperOf", Gate.OPEN, "BILL")

    /** Every span-and-measure ask is a figure. */
    val MEASURE: Map<String, Gate> = facets("Measure", Gate.REPORTS, "SALES", "PROFIT")
    val WHY: Map<String, Gate> = facets("WhyOf", Gate.REPORTS, "SALES", "PROFIT", "EXPENSES", "COLLECTED", "DUES")
    // A named customer's paid or took on a day is his own Khata page, as Moved (CI, 24 Nov 2026).
    val DATED: Map<String, Gate> = facets("DatedOf", Gate.REPORTS, "SALES", "PROFIT", "COLLECTED", "ACTIVITY") +
        facets("DatedOf", Gate.OPEN, "PAID", "TOOK")

    /**
     * D46 (the owner, 2 Dec 2026: "a cashier sees only the asked customer's balance"; BC-815): the cards that list SEVERAL people,
     * by file, function and (inside a facet dispatcher) the branch. Each shows a man's balance, his last payment or his limit on
     * its rows only with REPORTS (the owner, a manager, a helper's own copy); a cashier's row names the man only. One man asked by
     * name is his own card, not a list, and keeps his balance ([Hudhud.Ask.Parties] of one id).
     */
    data class Listing(val file: String, val fn: String, val branch: String? = null, val what: String)

    val LISTS: List<Listing> = listOf(
        Listing("AnswerBook.kt", "entry", what = "the picker of an entry whose words name nobody surely (customers and suppliers)"),
        Listing("AnswerBook.kt", "pick", what = "\"which one do you mean?\" when a name is said that several share"),
        Listing("AnswerBook.kt", "whichMan", what = "which man an entry is for, when its words fit several (BC-930), asked before any draft"),
        Listing("AnswerBook.kt", "today", what = "whom to remind today, under the greeting"),
        Listing("AnswerFacts.kt", "needName", what = "a fact asked with nobody named: the customers dealt with last"),
        Listing("AnswerFacts.kt", "goods", "Hudhud.GoodsFacet.BUYERS ->", "a product's buyers")
    )

    /**
     * One asked man's balance (BC-828, D46): told to everyone for a customer, only with REPORTS for a supplier — the cards that tell one
     * man's balance, each through `AnswerBook.balanceShown`, by file and function. Since BC-864 also every other sum of a supplier's
     * (his last payment and entry, his entries' totals, his limit, his opening, what moved in a span).
     */
    val SUPPLIER_BALANCE: List<Pair<String, String>> =
        listOf("AnswerBook.kt" to "named", "AnswerFacts.kt" to "person", "AnswerBook.kt" to "movedOver")

    /** Enum class simple name to its table, for the coverage test. */
    val TABLES: Map<String, Map<String, Gate>> = mapOf(
        "Facet" to PERSON, "GoodsFacet" to GOODS, "ShopFacet" to SHOP, "Thing" to COUNT, "StatusOf" to STATUS,
        "RecordFacet" to RECORD, "CounterFacet" to COUNTER, "PaperOf" to PAPER, "Measure" to MEASURE, "WhyOf" to WHY,
        "DatedOf" to DATED
    )

    /**
     * What each role holds of the gates. The helper's phone (a read-only copy) is the owner of its copy: counter mode is off
     * there, so REPORTS and SETTINGS are open and the staff's answers ask viewer() and refuse him; what it lacks is in the book (no private note, no cost price, no PIN
     * hash) and in [viewer], which refuses the forms.
     */
    fun may(role: Role, gate: Gate): Boolean = when (gate) {
        Gate.OPEN -> true
        Gate.REPORTS, Gate.HUDHUD -> role == Role.OWNER || role == Role.MANAGER || role == Role.HELPER
        // BC-1610 (22 Dec 2026): never the staff's pay, though Access calls him the owner of his copy.
        Gate.STAFF -> role == Role.OWNER
        Gate.SETTINGS, Gate.BACKUP -> role == Role.OWNER || role == Role.HELPER
    }

    /** True for the role whose book is a read-only copy: it refuses [Held.FORM] cards. */
    fun viewer(role: Role): Boolean = role == Role.HELPER

    // ------------------------------------------------------------------------------------------------ the markers

    /**
     * Distinct invented values, each with the gate its data class sits behind and the words the matrix looks for in a card.
     * [digits] is what must not appear (commas, spaces and signs taken out of the card's text first).
     */
    data class Marker(val name: String, val gate: Gate, val text: String, val note: String)

    /** Money markers are amounts whose digits no other figure of the seed book shares. */
    val MARKERS: List<Marker> = listOf(
        Marker("cost price", Gate.REPORTS, "7731", "a product's own cost price"),
        Marker("salary", Gate.STAFF, "48617", "a staff member's monthly pay"),
        Marker("tax number", Gate.SETTINGS, "RLTAX-5520", "the shop's tax number"),
        Marker("bank account", Gate.SETTINGS, "RLBANK-0419", "the shop's account or IBAN"),
        Marker("email", Gate.SETTINGS, "roles.shop.5520@example.invalid", "the shop's email"),
        Marker("country", Gate.SETTINGS, "Fiji", "the shop's country name (the roles profile sets Fiji, a country no other card names)"),
        Marker("private note", Gate.OPEN, "RLNOTE-3306", "a customer's private note: told by design, never to a read-only copy"),
        Marker("sales total", Gate.REPORTS, "61357", "the day's walk-in sale: a total the shop made, never a cashier's own")
    )
}
