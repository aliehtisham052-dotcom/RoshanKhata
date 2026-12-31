package com.innovation313.roshankhata.data

/**
 * What the sentence means against what it was taken for (31 Dec 2026, BC-3930 to BC-3943): the last look over a whole question that names nobody
 * and nothing of the book. The readers and the learnt sense go by the strongest word ("kaun sa mahina sab se achha" had "kaun" and "sab se", so
 * it was the customer who owes most); a frame here goes by the roles of all the words: who did what to whom, which thing is pointed at, whether
 * the day is gone or to come. A frame speaks only when its own roles are filled and (for a figure) every other word is a known little one.
 * It never makes a name, a sum or an entry: it turns to a list, a page, a question back, or to "not understood".
 */
internal object HudhudMeant {

    private fun words(s: String): List<String> = VoiceQuestion.normalise(s).split(' ').filter { it.isNotEmpty() }
    private fun set(text: String): Set<String> = text.split(' ', '\n').filter { it.isNotBlank() }.flatMap { words(it) }.toSet()
    private fun unwrap(a: Hudhud.Ask): Hudhud.Ask = when (a) { is Hudhud.Ask.Guessed -> unwrap(a.ask); is Hudhud.Ask.Now -> unwrap(a.ask); else -> a }

    /** One sentence's words, its days and what the readers made of it. */
    private class Said(val text: String, val w: List<String>, val read: Hudhud.Ask, val before: Hudhud.Ask?) {
        val spans: Set<String> by lazy { VoiceQuestion.spanWordsIn(VoiceQuestion.normalise(text)) }
        val window: VoiceQuestion.Window? by lazy { VoiceQuestion.windowOf(text) }
        val denied: Boolean by lazy { w.any { it in NOT } }
        fun on(s: Set<String>): Boolean = w.any { it in s }
        /** A word of [a] with one of [b] right behind it. */
        fun pair(a: Set<String>, b: Set<String>): Boolean = w.zipWithNext().any { (x, y) -> x in a && y in b }
        /** Every word is of [sets], a day's or a little one. */
        fun only(vararg sets: Set<String>): Boolean = w.indices.all { i ->
            val x = w[i]
            // "Is mahine": the "this" of the days, never a thing pointed at.
            x in LITTLE || x in spans || x in THIS && w.getOrNull(i + 1) in spans || sets.any { x in it }
        }
    }

    /** The reading [said] should have, or null when [read] stands. [page]: whether the app has that help page. */
    fun of(said: String, read: Hudhud.Ask, before: Hudhud.Ask?, page: (String) -> Boolean): Hudhud.Ask? {
        val a = unwrap(read)
        // Somebody or something of the book was met, or an entry is being written: not for this look.
        if (a is Hudhud.Ask.Entry || a is Hudhud.Ask.Entries || HudhudDialogue.peopleOf(a).orEmpty().isNotEmpty() || HudhudDialogue.goodsOf(a).orEmpty().isNotEmpty()) return null
        val w = words(said)
        if (w.size !in 2..12 || w.any { x -> x.any { it.isDigit() } }) return null
        val s = Said(said, w, a, before)
        val meant = pointed(s) ?: moneyMoved(s) ?: creditTaken(s) ?: aboutDebt(s) ?: bestDays(s) ?: toCome(s) ?: closing(s) ?: reminder(s) ?: oldGoods(s) ?: goodsAsked(s) ?: goBack(s) ?: staff(s) ?: shops(s) ?:
            spentLess(s) ?: business(s) ?: settled(s) ?: guarded(s) ?: talk(s)
        return meant?.takeIf { it != a && (it !is Hudhud.Ask.Help || page(it.key)) }
    }

    private fun help(key: String) = Hudhud.Ask.Help(key)

    // ------------------------------------------------------------------------------------------ "this thing", with no thing named (BC-3930)

    /** "Is cheez par kitna faida hai", "yahi cheez kaun leta hai": a product pointed at and not named is asked for, never the shop's own figure or somebody's debt. */
    private fun pointed(s: Said): Hudhud.Ask? {
        // "Is ki kharid qeemat kya thi": what was bought at a price is a thing, nobody's name.
        if (s.before == null && s.on(BOUGHT) && s.on(PRICE) && s.w.first() in THIS && s.w.getOrNull(1) in OF && s.only(THIS, BOUGHT, PRICE, WHAT, COUNT)) return Hudhud.Ask.NeedGoods(Hudhud.GoodsFacet.COST)
        if (!s.pair(THIS, THING) || s.read is Hudhud.Ask.NeedGoods || s.on(HOW) || s.on(DATE_END)) return null
        // The product the talk is on answers "this".
        if (s.before?.let { HudhudDialogue.goodsOf(unwrap(it)) }.orEmpty().isNotEmpty()) return null
        if (!s.only(THIS, THING, WHO, WHOSE, PEOPLE, MONEY, OWED, GOT, GAVE, LEFT, PRICE, BOUGHT, PROFIT, SALE, COUNT, ONLY, SA, HAPPENS, NOT, TO_TAKE)) return null
        val facet = when {
            s.on(BOUGHT) && s.on(PRICE) -> Hudhud.GoodsFacet.COST
            s.on(PEOPLE) || (s.on(WHO) || s.on(WHOSE)) -> Hudhud.GoodsFacet.BUYERS
            s.on(PROFIT) -> Hudhud.GoodsFacet.OVERVIEW
            s.on(PRICE) -> Hudhud.GoodsFacet.PRICE
            s.on(SALE) -> Hudhud.GoodsFacet.SOLD
            s.on(LEFT) || s.on(COUNT) -> Hudhud.GoodsFacet.STOCK
            else -> return null
        }
        return Hudhud.Ask.NeedGoods(facet)
    }

    // ------------------------------------------------------------------------------------------ who paid, whom we paid (BC-3931)

    /**
     * Which way the money went is told by the little word behind "kis": "kis NE udhaar utara" and "kis SE paise mile" are money that came in,
     * "kis KO raqam bheji" is money that went out. The owing words in them had made them the list of who owes.
     */
    private fun moneyMoved(s: Said): Hudhud.Ask? {
        if (s.denied || s.read is Hudhud.Ask.Collected || s.read is Hudhud.Ask.Activity || s.on(FUTURE) || s.on(SUPPLIER)) return null
        val money = s.on(MONEY) || s.on(OWED)
        val w = s.w
        fun whose(mark: Set<String>): Boolean = w.indices.any { i -> (w[i] in WHOSE || w[i] in PEOPLE && w.take(i).any { it in WHOSE || it in COUNT }) && w.getOrNull(i + 1) in mark }
        val by = whose(NE) || s.on(WHO_NE)
        val from = whose(SE)
        val to = whose(KO) || s.on(WHO_KO)
        val me = s.on(ME_NE)
        val repaid = s.on(REPAID) || s.pair(BACK, DID) || s.pair(CLEARED, DID)
        if (!s.only(WHOSE, WHO_NE, WHO_KO, PEOPLE, MONEY, OWED, REPAID, BACK, CLEARED, DID, SENT, GOT, ME_NE, NE, SE, KO, COUNT, WHAT, SHUT, OUT, GONE, TOTAL, WITHOUT, THING, TOOK)) return null
        return when {
            by && !to && !from && money && repaid -> Hudhud.Ask.Collected(s.window)
            from && !by && !to && money && s.on(GOT) -> Hudhud.Ask.Collected(s.window)
            to && !by && !from && (repaid || money && s.on(SENT)) -> Hudhud.Ask.Activity(s.window)
            // "Kis ne bina paise ke maal liya": goods that went on credit.
            by && !to && !from && s.pair(WITHOUT, MONEY) && s.on(THING) && s.on(TOOK) -> Hudhud.Ask.Activity(s.window)
            // "Aaj maine kya kya chukaya": what I paid off.
            me && !by && !to && !from && repaid -> Hudhud.Ask.Activity(s.window)
            s.window != null && s.on(MONEY) && s.pair(CLEARED, SHUT) && !by && !from -> Hudhud.Ask.Activity(s.window)
            s.window != null && s.on(MONEY) && s.on(OUT) && s.on(GONE) && !by && !from -> Hudhud.Ask.Cashbook(s.window)
            else -> null
        }
    }

    // ------------------------------------------------------------------------------------------ who took on credit, and who never did (BC-3932)

    /** Who never took credit, or buys for cash, is no list of who owes: that list is the opposite of what is asked, so he says he does not know. */
    private fun creditTaken(s: Said): Hudhud.Ask? {
        if (!owes(s.read) || !(s.on(WHO_NE) || s.on(WHO) || s.on(WHOSE) || s.on(PEOPLE))) return null
        return when {
            s.on(OWED) && s.on(TOOK) && s.denied && s.on(YET) -> Hudhud.Ask.Unknown
            s.on(OWED) && s.on(TOOK) && s.on(FIRST) && s.on(TIME_OF) -> Hudhud.Ask.Unknown
            s.on(CASH_WORD) && s.on(TAKERS) && !s.on(OWED) && s.on(PEOPLE) -> Hudhud.Ask.Unknown
            s.on(OWED) && s.on(TOOK) && s.on(MUCH) && !s.denied && s.window == null && s.only(OWED, TOOK, MUCH, WHOSE, NE, WHO_NE, WHO, PEOPLE, LIFTED) -> Hudhud.Ask.Figure(VoiceQuestion.Kind.WHO_OWES_MOST)
            else -> null
        }
    }

    /** What a debt's own words ask besides who owes: who promised, who pays well, whose date is past, when a supplier's account was cleared, a thing to be written. */
    private fun aboutDebt(s: Said): Hudhud.Ask? {
        val byWhom = s.on(WHO_NE) || s.pair(WHOSE, NE)
        return when {
            owes(s.read) && byWhom && s.on(SAID) && s.on(TO_GIVE) && !s.denied && s.only(WHOSE, NE, WHO_NE, SAID, TO_GIVE, MONEY, TOMORROW) -> Hudhud.Ask.NeedName(Hudhud.Facet.PROMISE)
            owes(s.read) && s.on(QUALITY) && s.on(MONEY) && s.pair(TO_GIVE, WALA) && s.only(QUALITY, MONEY, TO_GIVE, WALA, WHO, MUCH, PEOPLE) ->
                Hudhud.Ask.Rank(VoiceQuestion.Rank(VoiceQuestion.RankBy.QUICKEST_PAYER))
            // A payment's date or a batch's: which of the two is asked, never guessed.
            (s.read is Hudhud.Ask.About || s.read is Hudhud.Ask.Clock) && s.on(WHOSE) && s.on(DATE) && s.on(DATE_END) && s.only(WHOSE, DATE, DATE_END) ->
                Hudhud.Ask.DidYouMean(listOf(Hudhud.Ask.Figure(VoiceQuestion.Kind.NOT_PAID), Hudhud.Ask.Figure(VoiceQuestion.Kind.EXPIRING)))
            s.on(SUPPLIER) && s.on(ACCOUNT) && s.on(SETTLED) && s.on(WHEN) && s.only(SUPPLIER, ACCOUNT, SETTLED, WHEN, WITH, HAPPENS) -> Hudhud.Ask.NeedName(Hudhud.Facet.LAST_PAYMENT)
            s.on(OLD) && s.on(OLD_BOOKS) && s.on(SHOW) && s.window == null && s.only(OLD, OLD_BOOKS, SHOW) && s.read is Hudhud.Ask.Status -> help("screen_aging")
            // "Naya udhaar likho" with no name and no sum: where it is written, never what is owed.
            (owes(s.read) || s.read is Hudhud.Ask.Help && !s.on(HOW)) && s.on(TO_WRITE) && s.only(TO_WRITE, OWED, MONEY, RECOVERY, NEW, HOW) -> help("screen_khata")
            s.on(TRUST) && (s.on(PEOPLE) || s.on(WHOSE)) && s.only(TRUST, PEOPLE, WHOSE, WHO, CAN, DOING, SHOULD, TODO) -> help("intro_radar")
            s.before == null && s.read is Hudhud.Ask.Figure && s.w.first() in THIS && s.w.getOrNull(1) in OF && s.on(TOTAL) && s.only(THIS, TOTAL, WHAT, COUNT) -> Hudhud.Ask.NeedName()
            else -> null
        }
    }

    private fun owes(a: Hudhud.Ask): Boolean = a is Hudhud.Ask.Figure && (a.kind == VoiceQuestion.Kind.TO_GET || a.kind == VoiceQuestion.Kind.WHO_OWES_MOST || a.kind == VoiceQuestion.Kind.NOT_PAID)

    // ------------------------------------------------------------------------------------------ which month or day was the best (BC-3933)

    /** "Kaun sa mahina sab se achha raha": a stretch of days is asked for, never a customer. The pages that show days side by side are opened. */
    private fun bestDays(s: Said): Hudhud.Ask? {
        val w = s.w
        val at = w.indices.firstOrNull { i -> w[i] in UNIT && (w.getOrNull(i - 1) in WHICH || w.getOrNull(i - 1) in SA && w.getOrNull(i - 2) in WHICH) } ?: return null
        // "Kaun sa mahina chal raha hai": today's date itself.
        if (s.pair(GOES, DOING) && s.only(UNIT, WHICH, SA, GOES, DOING)) return Hudhud.Ask.Clock
        if (s.on(OWED) || s.on(SUPPLIER) || !(s.on(QUALITY) || s.on(MUCH) || s.on(LESS))) return null
        val sumToCome = s.on(TO_GIVE) || s.on(TO_TAKE)
        if (sumToCome) return help("screen_cashflow").takeIf { w[at] in DATE && s.only(UNIT, WHICH, SA, MUCH, LESS, TO_GIVE, TO_TAKE, MONEY) }
        if (!s.only(UNIT, WHICH, SA, QUALITY, MUCH, LESS, SALE, SHOP, WORK, PROFIT, HAPPENS, CUSTOMER_CAME)) return null
        return help(if (s.on(SALE) || s.on(CUSTOMER_CAME)) "screen_sales_report" else "screen_insights").takeIf { s.read !is Hudhud.Ask.Help }
    }

    // ------------------------------------------------------------------------------------------ money still to come or to go (BC-3934)

    /** "Kal kitne dene hain": tomorrow's money, by "aane/dene hain" with no past in it, never the whole of what is owed. */
    private fun toCome(s: Said): Hudhud.Ask? {
        if (s.on(WHOSE) || s.on(WHO) || s.on(WHO_NE) || s.on(WHO_KO) || s.on(PAST)) return null
        val w = s.w
        val day = s.on(TOMORROW)
        val due = (s.on(TO_GIVE) || s.on(TO_TAKE)) && s.on(IS)
        if (day && due && s.on(COUNT) && s.only(TOMORROW, TO_GIVE, TO_TAKE, IS, COUNT, MONEY, FROM_DAY)) return help("screen_cashflow")
        // "Aane wali qistein aur cheque", "aane wale bill".
        val coming = w.indices.any { i -> w[i] in COMING && w.getOrNull(i + 1) in WALA }
        if (coming && w.count { it in DUE_THING } >= 2 && s.only(COMING, WALA, DUE_THING, SHOW)) return help("screen_cashflow")
        if (s.on(AHEAD) && s.on(ACCOUNT) && s.only(AHEAD, ACCOUNT, PICTURE, SHOW)) return help("screen_cashflow")
        return null
    }

    // ------------------------------------------------------------------------------------------ closing the day (BC-3935)

    /** "Closing kaise karun", "dukan band karte waqt kya dekhun": how the day is closed is the cashbook's page; a day gone by is its cashbook. */
    private fun closing(s: Said): Hudhud.Ask? {
        val shut = s.on(CLOSING) || s.on(DAY_OR_SHOP) && s.pair(CLOSE, DOING)
        if (shut && (s.on(HOW) || s.on(WHAT)) && s.on(TODO) && s.only(CLOSING, DAY_OR_SHOP, CLOSE, DOING, HOW, WHAT, TODO, AT_TIME, FIRST, ACCOUNT)) return help("intro_cashbook")
        if (s.on(CLOSING) && s.window != null && s.window != VoiceQuestion.Window.TODAY && s.on(COUNT) && s.only(CLOSING, COUNT, PAST)) return Hudhud.Ask.Cashbook(s.window)
        // "Paise kam lag rahe hain, check karo": money short is the drawer's count.
        if (s.on(TILL_MONEY) && (s.on(LESS) || s.on(MUCH)) && s.on(SEEMS) && s.only(TILL_MONEY, LESS, MUCH, SEEMS, CHECK)) return Hudhud.Ask.Drawer
        return null
    }

    // ------------------------------------------------------------------------------------------ a reminder of what (BC-3936)

    /** "Cheque ki yaad dahani lagao", "qist badalni hai": the thing to be reminded of has its own page; the follow-up list is of customers who owe. */
    private fun reminder(s: Said): Hudhud.Ask? {
        if (s.on(WHOSE) || s.on(WHO) || s.on(WHO_KO)) return null
        val asked = (s.on(REMINDER) || s.pair(YAAD, DAHANI)) && s.on(SET_IT)
        if (asked && s.only(REMINDER, YAAD, DAHANI, SET_IT, CHEQUE, QIST, BACKUP, FOR)) return when {
            s.on(CHEQUE) && !s.on(QIST) && !s.on(BACKUP) -> help("intro_cheques")
            s.on(QIST) && !s.on(CHEQUE) && !s.on(BACKUP) -> help("intro_plans")
            s.on(BACKUP) && !s.on(QIST) && !s.on(CHEQUE) -> help("faq_backup")
            else -> null
        }
        if (s.on(QIST) && s.on(CHANGE) && s.only(QIST, CHANGE, DOING, ACCOUNT, DATE, HOW)) return help("intro_plans")
        return null
    }

    // ------------------------------------------------------------------------------------------ goods going old (BC-3937)

    /** "Kaun se batch ki date aa gayi", "pehle kaun sa maal nikalna hai": goods to be sold before their date, never what is short on the shelf. */
    private fun oldGoods(s: Said): Hudhud.Ask? {
        val expiring = Hudhud.Ask.Figure(VoiceQuestion.Kind.EXPIRING)
        if (s.on(EXPIRY) && s.on(ALERT) && s.only(EXPIRY, ALERT, HOW, SET_IT, FOR)) return help("intro_expiry")
        if (s.on(EXPIRY) && s.on(LOSS) && !s.on(HOW) && s.only(EXPIRY, LOSS, THING, COUNT, HAPPENS)) return expiring
        if (s.denied || s.on(HOW) || s.on(OWED) || s.on(PRICE) || s.pair(THIS, THING)) return null
        if (!s.on(THING)) return null
        if (s.on(DATE) && s.on(DATE_END) && s.only(DATE, DATE_END, THING, WHICH, WHOSE, SA, WALA)) return expiring
        val which = s.on(WHICH)
        if (which && (s.on(FIRST) || s.on(SOON)) && s.on(SELL_OFF) && s.only(FIRST, SOON, SELL_OFF, THING, WHICH, SA, SHOULD)) return expiring
        if (s.on(OLD) && (which || s.on(SHOW)) && s.only(OLD, THING, WHICH, SA, SHOW, LEFT)) return expiring
        return null
    }

    /** Goods bought, dear or cheap, priced or counted, and the papers of a sale: each has its own list or page. */
    private fun goodsAsked(s: Said): Hudhud.Ask? = when {
        s.window != null && s.on(BOUGHT_IT) && s.on(THING) && s.on(COUNT) && s.only(BOUGHT_IT, THING, COUNT, HAPPENS) -> Hudhud.Ask.Deliveries(s.window)
        s.on(DEAR) && s.on(THING) && s.on(WHICH) && s.only(DEAR, THING, WHICH, SA, MUCH) -> help("screen_rates")
        s.on(BOUGHT) && s.on(SALE) && s.on(APART) && s.only(BOUGHT, SALE, APART, PRICE, COUNT, WHAT) && s.read is Hudhud.Ask.Figure ->
            if (s.window == null) Hudhud.Ask.Figure(VoiceQuestion.Kind.PROFIT_MONTH) else Hudhud.Ask.Period(Hudhud.Measure.PROFIT, s.window!!)
        s.on(THING) && s.on(PRICE) && s.on(HOW) && s.on(SET_IT) && s.only(THING, PRICE, HOW, SET_IT, BOUGHT, SALE) -> help("screen_products")
        s.on(STOCK) && s.on(APART) && s.on(HOW) && s.on(PUT_RIGHT) && s.only(STOCK, TALLIED, APART, HOW, PUT_RIGHT, TODO, DOING) -> help("screen_products")
        s.on(CAME_BACK) && s.on(HOW) && s.on(TO_WRITE) && s.only(CAME_BACK, HOW, TO_WRITE, THING) -> help("intro_counter")
        s.on(BILL) && s.on(HOW) && s.on(LOOK) && s.only(BILL, HOW, LOOK, OLD, AGAIN) -> help("intro_documents")
        s.before == null && s.pair(THIS, PEOPLE) && s.on(BILL) && s.only(THIS, PEOPLE, BILL, SHOW) -> help("intro_documents")
        s.on(BILL) && s.on(WHEN) && s.on(TO_GIVE) && s.only(BILL, WHEN, TO_GIVE, UTILITY) -> Hudhud.Ask.Status(Hudhud.StatusOf.BILLS)
        s.on(OFFER) && s.on(PICTURE_OF) && s.on(MAKE) && s.only(OFFER, PICTURE_OF, MAKE, NEW, SHOULD) -> help("screen_posters")
        else -> null
    }

    // ------------------------------------------------------------------------------------------ the book as it was (BC-3938)

    /** "Kal ka hisaab wapas chahiye", "data kho gaya": the book itself is wanted back, never the goods that came back at the counter. */
    private fun goBack(s: Said): Hudhud.Ask? {
        if (s.on(WHOSE) || s.on(WHO) || s.on(WHO_NE) || s.on(WHO_KO)) return null
        if (s.on(SNAPSHOT) && s.read !is Hudhud.Ask.Help && s.only(SNAPSHOT, WHAT, HAPPENS, MEANS, SHOW, WHERE)) return help("faq_snapshot")
        if (s.on(BACK) && s.on(OLD_STATE) && s.only(BACK, OLD, FIRST, WALA, OLD_STATE, GO, WANT, BOOK, ON)) return help("faq_snapshot")
        val yesterday = s.window == VoiceQuestion.Window.YESTERDAY || s.window == VoiceQuestion.Window.LAST_WEEK
        if (yesterday && s.on(BOOK) && s.on(BACK) && s.on(WANT) && s.only(BOOK, BACK, WANT, WALA)) return help("faq_snapshot")
        if (s.on(BOOK) && s.on(LOST) && s.on(GONE) && s.only(BOOK, LOST, GONE, BACK, WANT, HOW, MY)) return help("faq_restore")
        return null
    }

    // ------------------------------------------------------------------------------------------ the shop's own people (BC-3939)

    /** "Mulazim ne kitni sale ki" is what he sold, "mulazim ko hata do" his own page: never the shop's whole sale, its debts or how an entry is deleted. */
    private fun staff(s: Said): Hudhud.Ask? {
        if (!s.on(WORKER) || s.read is Hudhud.Ask.Status || s.read is Hudhud.Ask.Record) return null
        val by = s.pair(WORKER, NE)
        return when {
            by && s.on(SALE) && s.on(COUNT) && s.only(WORKER, NE, SALE, COUNT, DID) -> Hudhud.Ask.Counter(Hudhud.CounterFacet.BY_CASHIER, s.window)
            by && (s.on(WROTE) || s.on(DID)) && s.on(WHAT) && s.only(WORKER, NE, WROTE, DID, WHAT) -> help("intro_staff")
            s.pair(WORKER, KO) && s.on(REMOVE) && s.only(WORKER, KO, REMOVE, HOW, DID) -> help("intro_staff")
            s.pair(WORKER, SE) && s.on(MONEY) && s.on(BACK) && s.only(WORKER, SE, MONEY, BACK, TAKE, COUNT) -> Hudhud.Ask.Status(Hudhud.StatusOf.STAFF)
            s.on(WHICH) && s.on(WORK) && s.only(WORKER, WHICH, SA, WORK, MUCH, LESS, QUALITY, DOING) -> Hudhud.Ask.Status(Hudhud.StatusOf.STAFF)
            else -> null
        }
    }

    // ------------------------------------------------------------------------------------------ one shop of several (BC-3940)

    /** "Kaun si dukan mein nuqsan hai": the shops beside each other, which each keep a book of their own; never the stock or the goods sold most. */
    private fun shops(s: Said): Hudhud.Ask? {
        val w = s.w
        if (w.any { it in OWED && it !in ACCOUNT } || w.indices.any { w[it] in SHOP && w.getOrNull(it + 1) in SE }) return null
        val which = w.indices.any { i -> w[i] in SHOP && (w.getOrNull(i - 1) in WHICH || w.getOrNull(i - 1) in SA && w.getOrNull(i - 2) in WHICH) }
        if (which && (s.on(MUCH) || s.on(LESS) || s.on(QUALITY)) && s.only(SHOP, WHICH, SA, MUCH, LESS, QUALITY, SALE, PROFIT, LOSS, GOES, HAPPENS)) return help("faq_business")
        if (which && (s.on(PROFIT) || s.on(LOSS)) && s.only(SHOP, WHICH, SA, PROFIT, LOSS, HAPPENS)) return help("faq_business")
        if (s.pair(OTHER, SHOP) && s.on(ACCOUNT) && s.only(ANY, OTHER, SHOP, ACCOUNT, HOW, LOOK, SHOW, WHERE)) return help("faq_business")
        return null
    }

    // ------------------------------------------------------------------------------------------ where the spending goes, how the business is (BC-3941)

    /** "Kharcha kahan kam ho sakta hai", "kharche mein sab se zyada kya hai": the spending by kind, which is what he can show for it. */
    private fun spentLess(s: Said): Hudhud.Ask? {
        if (!s.on(SPENT) || s.on(PEOPLE) || s.on(WHO)) return null
        val less = s.on(WHERE) && s.on(LESS) && s.only(SPENT, WHERE, LESS, CAN, DOING, MY, SHOP, TODO)
        val most = s.on(MUCH) && s.on(WHAT) && s.only(SPENT, MUCH, WHAT, THING, ON)
        // "Is mahine kharcha kam hai ya zyada": what was spent, never what is short on the shelf.
        val moreOrLess = s.on(MUCH) && s.on(LESS) && s.on(OR) && s.only(SPENT, MUCH, LESS, OR, HAPPENS)
        if (!less && !most && !moreOrLess) return null
        return Hudhud.Ask.Cashbook(s.window ?: VoiceQuestion.Window.THIS_MONTH, spent = true)
    }

    private fun business(s: Said): Hudhud.Ask? {
        // "Dukan chal rahi hai ya nahi", "dukan ki sehat kaisi hai".
        if (s.on(SHOP) && s.on(HEALTH) && s.on(WHAT_LIKE) && s.only(SHOP, HEALTH, WHAT_LIKE, MY)) return help("screen_insights")
        if (s.on(SHOP) && s.pair(GOES, DOING) && s.on(OR) && s.on(NOT) && s.only(SHOP, GOES, DOING, OR, NOT, MY, PUT_RIGHT, QUALITY)) return help("screen_insights")
        val over = s.window ?: return null
        // "Aaj ka karobar kitna hua", "is hafte dhandha kaisa raha": the days' sale.
        if ((s.on(TRADE) || s.on(WORK) && s.on(COUNT)) && (s.on(COUNT) || s.on(WHAT_LIKE)) && (s.on(HAPPENS) || s.on(DOING)) && s.only(TRADE, WORK, COUNT, WHAT_LIKE, HAPPENS, DOING, MY))
            return Hudhud.Ask.Period(Hudhud.Measure.SALES, over).takeIf { s.read !is Hudhud.Ask.Period && s.read != Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_TODAY) }
        // "Aaj ka lena dena": what moved that day, both ways, never what is owed.
        if (s.pair(TO_TAKE_BARE, TO_GIVE_BARE) && s.only(TO_TAKE_BARE, TO_GIVE_BARE, SHOW)) return Hudhud.Ask.Activity(over)
        // "Is mahine ka trend kya hai": up or down, never the clock.
        if (s.on(TREND) && s.only(TREND, WHAT, SALE, WHAT_LIKE, SHOW)) return Hudhud.Ask.Trend(over).takeIf { s.read !is Hudhud.Ask.Trend }
        // "Aaj kaun si cheez zyada gayi".
        if (s.on(WHICH) && s.on(THING) && s.on(MUCH) && s.on(GONE) && s.only(WHICH, SA, THING, MUCH, GONE)) return Hudhud.Ask.TopGoods(over)
        return null
    }

    /** "Kis ka hisaab bilkul saaf hai", "kis cheez ki demand zyada hai", "wasooli barh rahi hai ya kam". */
    private fun settled(s: Said): Hudhud.Ask? = when {
        (s.on(WHOSE) || s.on(WHO)) && s.on(ACCOUNT) && s.on(SETTLED) && s.window == null && !s.on(PAST) && !s.denied && s.only(WHOSE, WHO, ACCOUNT, SETTLED, PEOPLE, QUITE) ->
            Hudhud.Ask.Tally(VoiceQuestion.Tally(VoiceQuestion.TallyOf.CUSTOMERS_ZERO))
        s.on(DEMAND) && s.on(THING) && s.on(MUCH) && (s.on(WHOSE) || s.on(WHICH)) && s.only(DEMAND, THING, MUCH, WHOSE, WHICH, SA) -> Hudhud.Ask.TopGoods(s.window)
        s.on(RECOVERY) && s.on(GROWS) && s.on(OR) && s.on(LESS) && s.only(RECOVERY, GROWS, OR, LESS, DOING, FALLS) -> Hudhud.Ask.Collected(s.window ?: VoiceQuestion.Window.THIS_MONTH)
        s.on(QIST) && s.on(WHO_NE) && s.denied && s.on(GAVE) && s.only(QIST, WHO_NE, NOT, GAVE) || s.on(QIST) && s.pair(WHOSE, NE) && s.denied && s.on(GAVE) && s.only(QIST, WHOSE, NE, NOT, GAVE) ->
            Hudhud.Ask.Status(Hudhud.StatusOf.PLANS)
        else -> null
    }

    // ------------------------------------------------------------------------------------------ the lock and the data (BC-3942)

    private fun guarded(s: Said): Hudhud.Ask? = when {
        s.on(LOCK) && (s.on(REMOVE) || s.on(CLOSE)) && s.only(LOCK, REMOVE, CLOSE, DID, APP, HOW, DOING) -> help("faq_lock")
        s.on(APP) && s.on(SAFE) && s.on(HOW) && s.only(APP, SAFE, HOW, DOING, TODO, MY, KEEP) -> help("faq_lock")
        s.on(BOOK) && s.on(SAFE) && s.on(HOW) && s.only(BOOK, SAFE, HOW, DOING, TODO, MY, KEEP) -> help("faq_backup")
        s.on(INTERNET) && s.on(WITHOUT) && s.on(GOES) && s.only(INTERNET, WITHOUT, GOES, APP, BOOK, WHAT) && s.read !is Hudhud.Ask.About -> help("faq_data")
        s.on(SAME) && s.on(NAME) && s.on(TWICE) && s.only(SAME, NAME, TWICE, PEOPLE, HAPPENS, DATE_END) -> help("screen_duplicates")
        s.on(ALIKE) && s.on(NAME) && s.on(PEOPLE) && s.on(HOW) && s.only(ALIKE, SAME, NAME, PEOPLE, HOW, WALA, TODO, DOING, TWO) -> help("screen_duplicates")
        s.on(ENTRY) && s.on(TWICE) && s.on(GONE) && s.only(ENTRY, TWICE, GONE, WRITTEN, DOING) -> help("faq_delete")
        s.on(MISTAKE) && s.on(GONE) && s.only(MISTAKE, GONE, ANY, ENTRY) && s.read is Hudhud.Ask.Chat -> help("faq_delete")
        s.window == null && s.on(ACCOUNT) && s.on(CLOSE) && s.on(DOING) && s.w.none { it in OLD } && s.only(ACCOUNT, CLOSE, DOING) && s.read is Hudhud.Ask.Drawer -> help("faq_delete")
        s.on(ACCOUNT) && s.on(AGAIN) && s.on(OPEN) && s.only(ACCOUNT, AGAIN, OPEN) && s.read !is Hudhud.Ask.Help -> help("screen_bin")
        else -> null
    }

    // ------------------------------------------------------------------------------------------ talk that asks nothing yet (BC-3943)

    /** "Mujhe kuch aur poochna hai", "mujhe ye nahi chahiye": he says he is listening, never his owner's name; and "who are you" is no answer about goods or staff. */
    private fun talk(s: Said): Hudhud.Ask? {
        val strange = s.read is Hudhud.Ask.About || s.read is Hudhud.Ask.Unknown || s.read is Hudhud.Ask.Clock
        if (strange && s.on(TO_ASK) && (s.on(ANY) || s.on(OTHER)) && s.only(TO_ASK, ANY, OTHER, ME, TALK_THING)) return Hudhud.Ask.Chat(Hudhud.Talk.ADDRESS)
        if ((strange || s.read is Hudhud.Ask.Help) && s.on(WANT) && s.denied && s.on(THIS) && s.only(WANT, NOT, THIS, ME, PAST)) return Hudhud.Ask.Chat(Hudhud.Talk.ADDRESS)
        if (s.on(EASY) && !s.on(WHOSE) && s.only(EASY, LESS, DOING, SAY, WORDS_IN)) return Hudhud.Ask.Voice(Hudhud.VoiceChange.AGAIN)
        val whoAreYou = s.read is Hudhud.Ask.Chat && s.read.talk == Hudhud.Talk.WHO_ARE_YOU
        if (whoAreYou && (s.on(THING) || s.on(WORKER)) && !s.on(YOU)) return Hudhud.Ask.Unknown
        // "Is ko WhatsApp par bhejo": something is to be sent; the time of day is no answer to it.
        if (s.read is Hudhud.Ask.Clock && s.on(SEND)) return Hudhud.Ask.Unknown
        return null
    }

    // ------------------------------------------------------------------------------------------ the words

    private val LITTLE: Set<String> by lazy { set("""
        ka ki ke ko se ne me mein main par pe hai hain he h ho hon hu hun hoon tha thi the aur or zara bhai yaar ji sahab janab batao bataen batain bataiye bata do dein de mujhe hamein humein mera meri mere hamara hamari hamare apna apni to bhi sab kul poora puri pura ab abhi tak dukan
        کا کی کے کو سے نے میں پر ہے ہیں ہو ہوں تھا تھی تھے اور ذرا بھائی جی بتاؤ بتائیں بتا دو دیں مجھے ہمیں میرا میری میرے ہمارا ہماری اپنا تو بھی سب کل پورا اب ابھی تک دکان
        का की के को से ने में पर है हैं हो हूं था थी थे और ज़रा भाई जी बताओ बताइए बता दो दें मुझे हमें मेरा मेरी मेरे हमारा अपना तो भी सब कुल पूरा अब अभी तक दुकान""") }
    private val NOT: Set<String> by lazy { set("nahi nahin nhi nai na mat not نہیں نہ مت नहीं नही ना मत") }
    private val THIS: Set<String> by lazy { set("is iss us ye yeh yahi yehi isi usi اس یہ یہی اسی इस ये यह यही इसी उस") }
    private val THING: Set<String> by lazy { set("cheez chiz cheezen cheezein cheezon item items maal mal saman samaan product products dawai dawa dawaiyan khad khaad beej spray batch چیز چیزیں آئٹم مال سامان پروڈکٹ دوائی دوا کھاد بیج سپرے اسپرے بیچ चीज चीज़ चीजें आइटम माल सामान दवाई दवा खाद बीज स्प्रे बैच") }
    private val WHO: Set<String> by lazy { set("kaun kon کون कौन") }
    private val WHOSE: Set<String> by lazy { set("kis kin kiska kiski kiske کس کن کسکا किस किन किसका किसकी किसके") }
    private val WHO_NE: Set<String> by lazy { set("kisne kinne kinhone kinhon کسنے کنہوں किसने किन्होंने") }
    private val WHO_KO: Set<String> by lazy { set("kisko kinko kisay kise کسکو کسے किसको किनको किसे") }
    private val NE: Set<String> by lazy { set("ne نے ने") }
    private val SE: Set<String> by lazy { set("se say سے से") }
    private val KO: Set<String> by lazy { set("ko کو को") }
    private val ME_NE: Set<String> by lazy { set("maine mainay humne hamne میں نے ہم نے मैंने हमने") - setOf("نے", "میں") }
    private val PEOPLE: Set<String> by lazy { set("customer customers gahak gahakon grahak log logon banda bande party گاہک گاہکوں لوگ لوگوں بندے کسٹمر ग्राहक ग्राहकों लोग लोगों कस्टमर") }
    private val SUPPLIER: Set<String> by lazy { set("supplier suppliers company dealer سپلائر کمپنی ڈیلر सप्लायर कंपनी डीलर") }
    private val MONEY: Set<String> by lazy { set("paise paisay paisa paison raqam rupay rupaye payment payments cash rakam پیسے پیسہ پیسوں رقم روپے پیمنٹ کیش पैसे पैसा पैसों रकम रुपये रुपए पेमेंट कैश") }
    private val OWED: Set<String> by lazy { set("udhaar udhar udhaari qarz qarza karz karza baqaya baqi hisaab hisab ادھار قرض قرضہ بقایا باقی حساب उधार उधारी कर्ज कर्जा क़र्ज़ बकाया बाकी हिसाब") }
    private val REPAID: Set<String> by lazy { set("utara utaara utaari utari utaray utaare chukaya chukaaya chukaye chukayi chuka lautaya lautaye lautayi lauta اتارا اتاری اتارے چکایا چکائے چکائی چکا لوٹایا لوٹائے لوٹا उतारा उतारे चुकाया चुकाए चुकाई चुका लौटाया लौटाए लौटा") }
    private val BACK: Set<String> by lazy { set("wapas wapis vapas waapas واپس वापस") }
    private val CLEARED: Set<String> by lazy { set("ada adaa ادا अदा") }
    private val DID: Set<String> by lazy { set("kiya kia kiye ki kar kardiya kari di diya diye dia gaya gaye کیا کیے کی کر دیا دیے دی گیا گئے किया किए की कर दिया दिए दी गया गए") }
    private val SHUT: Set<String> by lazy { set("shuda شدہ शुदा") }
    private val SENT: Set<String> by lazy { set("bheji bheja bheje bhejay bhijwaye bhijwayi بھیجی بھیجا بھیجے भेजी भेजा भेजे") }
    private val GOT: Set<String> by lazy { set("mile mila mili milay aaye aaya aayi aye liye liya li wasool ملے ملا ملی آئے آیا آئی لیے لیا وصول मिले मिला मिली आए आया आई लिए लिया वसूल") }
    private val OUT: Set<String> by lazy { set("bahar baahar باہر बाहर") }
    private val GONE: Set<String> by lazy { set("jaane jane gaya gaye gayi nikla nikle nikli jata wala wale wali جانے گیا گئے گئی نکلا نکلے نکلی والا والے جاتا जाने गया गए गई निकला निकले निकली वाला वाले") }
    private val TOTAL: Set<String> by lazy { set("total kul ٹوٹل टोटल") }
    private val COUNT: Set<String> by lazy { set("kitna kitni kitne quantity miqdar کتنا کتنی کتنے مقدار कितना कितनी कितने") }
    private val WHAT: Set<String> by lazy { set("kya kia kiya کیا क्या") }
    private val HOW: Set<String> by lazy { set("kaise kese kaisay how کیسے कैसे") }
    private val WHAT_LIKE: Set<String> by lazy { set("kaisa kaisi kesa kesi کیسا کیسی कैसा कैसी") }
    private val WHERE: Set<String> by lazy { set("kahan kahaan kidhar کہاں کدھر कहां कहाँ किधर") }
    private val TOOK: Set<String> by lazy { set("liya liye li le leta lete لیا لیے لی لے لیتے लिया लिए ली ले लेते") }
    private val YET: Set<String> by lazy { set("kabhi aaj tak کبھی تک कभी तक") }
    private val FIRST: Set<String> by lazy { set("pehli pehle pehla pahle pahli پہلی پہلے پہلا पहली पहले पहला") }
    private val TIME_OF: Set<String> by lazy { set("dafa dafaa baar bar martaba دفعہ بار مرتبہ दफा बार") }
    private val CASH_WORD: Set<String> by lazy { set("naqad naqd cash نقد کیش नकद कैश") }
    private val TAKERS: Set<String> by lazy { set("lene lenay khareedne kharidne lete لینے خریدنے لیتے लेने खरीदने लेते") }
    private val LIFTED: Set<String> by lazy { set("utha uthaya chadha charha اٹھا اٹھایا چڑھا उठा उठाया चढ़ा") }
    private val MUCH: Set<String> by lazy { set("zyada ziyada zada bohat bahut bohot sabse sab bara bari sara زیادہ بہت سب بڑا ज्यादा ज़्यादा बहुत सबसे सब बड़ा") }
    private val LESS: Set<String> by lazy { set("kam km thora ghat کم تھوڑا कम थोड़ा") }
    private val UNIT: Set<String> by lazy { set("mahina mahine maheena mahinay din dinon hafta hafte saal season tareekh tarikh date مہینہ مہینے دن ہفتہ ہفتے سال تاریخ महीना महीने दिन हफ्ता हफ्ते साल तारीख") }
    private val DATE: Set<String> by lazy { set("tareekh tarikh date miyaad meyaad تاریخ ڈیٹ میعاد तारीख डेट मियाद") }
    private val WHICH: Set<String> by lazy { set("kaun kon kaunsa kaunsi kaunse konsa konsi konse kis کون کونسا کونسی کونسے کس कौन कौनसा कौनसी कौनसे किस") }
    private val SA: Set<String> by lazy { set("sa si se سا سی سے सा सी से") }
    private val QUALITY: Set<String> by lazy { set("acha achha achi achhi achhe ache behtar behtareen bura buri kamzor sust tez rush اچھا اچھی بہتر بہترین برا کمزور سست رش अच्छा अच्छी बेहतर बुरा कमजोर कमज़ोर रश") }
    private val HAPPENS: Set<String> by lazy { set("hua hui hue huwa hota hoti hote raha rahi rahe ہوا ہوئی ہوئے ہوتا ہوتی رہا رہی हुआ हुई हुए होता होती रहा रही") }
    private val CUSTOMER_CAME: Set<String> by lazy { set("customer customers gahak rush aate aata aaye گاہک رش آتے ग्राहक रश आते") }
    private val SALE: Set<String> by lazy { set("sale sales bikri bika biki bike bikta bikti becha bechi farokht سیل فروخت بکری بکا بکی بیچا بیچی सेल बिक्री बिका बिकी बेचा बेची") }
    private val PROFIT: Set<String> by lazy { set("munafa munafe faida fayda profit kamai bachat margin منافع فائدہ کمائی بچت मुनाफा फायदा कमाई बचत") }
    private val LOSS: Set<String> by lazy { set("nuqsan nuksan nuqsaan loss ghata نقصان گھاٹا नुकसान घाटा") }
    private val PRICE: Set<String> by lazy { set("rate qeemat keemat price daam bhao ریٹ قیمت دام بھاؤ रेट कीमत दाम भाव") }
    private val BOUGHT: Set<String> by lazy { set("kharid khareed khareedi kharidi khareedne خرید خریدی खरीद खरीदी") }
    private val LEFT: Set<String> by lazy { set("stock stok bacha bachi bache pada para padi pari baqi اسٹاک سٹاک بچا بچی بچے پڑا پڑی باقی स्टॉक बचा बची बचे पड़ा पड़ी बाकी") }
    private val GAVE: Set<String> by lazy { set("diya diye di dia deta dete دیا دیے دی دیتے दिया दिए दी देते") }
    private val ONLY: Set<String> by lazy { set("sirf bas leta lete leti li liya le صرف لیتا لیتے لی لیا सिर्फ लेता लेते ली लिया") }
    private val SHOP: Set<String> by lazy { set("dukan dukaan dukaanon dukanon karobar shop branch دکان دکانوں کاروبار दुकान दुकानों कारोबार") }
    private val TRADE: Set<String> by lazy { set("karobar dhandha dhanda business کاروبار دھندا دھندہ कारोबार धंधा बिजनेस") }
    private val WORK: Set<String> by lazy { set("kaam kam کام काम") - setOf("kam") }
    private val PAST: Set<String> by lazy { set("tha thi the thay hua hui diya diye mile mila aaye aaya gaye تھا تھی تھے ہوا دیا دیے ملے آئے گئے था थी थे हुआ दिया दिए मिले आए गए") }
    private val TOMORROW: Set<String> by lazy { set("kal parson کل پرسوں कल परसों") }
    private val TO_GIVE: Set<String> by lazy { set("dene dena deni jana jaane دینے دینا دینی देने देना देनी") }
    private val TO_TAKE: Set<String> by lazy { set("aane aana aani lene lena milne milna آنے آنا لینے لینا ملنے आने आना लेने लेना मिलने") }
    private val TO_GIVE_BARE: Set<String> by lazy { set("dena den دینا دین देना देन") }
    private val TO_TAKE_BARE: Set<String> by lazy { set("lena len لینا لین लेना लेन") }
    private val IS: Set<String> by lazy { set("hai hain ہے ہیں है हैं") }
    private val FROM_DAY: Set<String> by lazy { set("total ٹوٹل") }
    private val COMING: Set<String> by lazy { set("aane آنے आने") }
    private val WALA: Set<String> by lazy { set("wala wale wali والا والے والی वाला वाले वाली") }
    private val QIST: Set<String> by lazy { set("qist qistein qisten qiston kist kisten kistein kiston installment installments قسط قسطیں قسطوں किस्त किस्तें किश्त किस्तों") }
    private val CHEQUE: Set<String> by lazy { set("cheque cheques check چیک چیکس चेक") }
    private val DUE_THING: Set<String> by lazy { QIST + CHEQUE + set("bill bills kharche adaigi adaigiyan بل خرچے ادائیگی बिल खर्चे") }
    private val AHEAD: Set<String> by lazy { set("aage aagay آگے आगे") }
    private val ACCOUNT: Set<String> by lazy { set("hisaab hisab khata khaata حساب کھاتہ हिसाब खाता") }
    private val PICTURE: Set<String> by lazy { set("tasveer andaza andaaza تصویر اندازہ तस्वीर अंदाज़ा अंदाजा") }
    private val SHOW: Set<String> by lazy { set("dikhao dikha list record دکھاؤ لسٹ ریکارڈ दिखाओ लिस्ट") }
    private val CLOSING: Set<String> by lazy { set("closing کلوزنگ क्लोजिंग") }
    private val DAY_OR_SHOP: Set<String> by lazy { set("din dukan dukaan galla cash دن دکان گلہ کیش दिन दुकान गल्ला कैश") }
    private val CLOSE: Set<String> by lazy { set("band close بند बंद") }
    private val DOING: Set<String> by lazy { set("karni karein karte karta karti karne karna kar karun karoon karo raha rahi rahe ho کرتے کرنے کرنا کر کروں کرو رہا رہی رہے ہو करते करने करना कर करूं करो रहा रही रहे हो") }
    private val TODO: Set<String> by lazy { set("karni karun karoon karna karen karein dekhun dekhoon dekhna karte کروں کرنا کریں دیکھوں دیکھنا کرتے करूं करना करें देखूं देखना करते") }
    private val AT_TIME: Set<String> by lazy { set("waqt time raat shaam sham وقت رات شام वक्त समय रात शाम") }
    private val TILL_MONEY: Set<String> by lazy { set("paise paisay cash galla gallay پیسے کیش گلہ گلے पैसे कैश गल्ला गल्ले") }
    private val SEEMS: Set<String> by lazy { set("lag lagta lagte nikal rahe raha rahay لگ نکل رہے رہا लग निकल रहे रहा") }
    private val CHECK: Set<String> by lazy { set("check karo karen dekho چیک کرو دیکھو चेक करो देखो") }
    private val REMINDER: Set<String> by lazy { set("reminder reminders یاددہانی ریمائنڈر रिमाइंडर") }
    private val YAAD: Set<String> by lazy { set("yaad yad یاد याद") }
    private val DAHANI: Set<String> by lazy { set("dahani dehani dihani دہانی दहानी") }
    private val SET_IT: Set<String> by lazy { set("lagao laga lagana lagani lagaun lagaoon lagado set karo rakho chahiye bhejo لگاؤ لگا لگانا لگانی لگاؤں کرو چاہیے بھیجو लगाओ लगा लगाना लगानी लगाऊं करो चाहिए भेजो") }
    private val BACKUP: Set<String> by lazy { set("backup back-up بیک اپ بیکاپ बैकअप") }
    private val FOR: Set<String> by lazy { set("liye liay waste لیے لئے लिए") }
    private val CHANGE: Set<String> by lazy { set("badalni badalna badlo badal badlun badlani tabdeel بدلنی بدلنا بدلو تبدیل बदलनी बदलना बदलो") }
    private val EXPIRY: Set<String> by lazy { set("expiry expire expiri ایکسپائری ایکسپائر एक्सपायरी एक्सपायर") }
    private val ALERT: Set<String> by lazy { set("alert alerts ittila warning reminder khabar الرٹ اطلاع अलर्ट सूचना") }
    private val DATE_END: Set<String> by lazy { set("nikalne nikal nikli guzar guzarne guzri khatam aa aane gayi gaya expiry expire نکلنے نکل گزر گزرنے ختم آ گئی गई निकलने निकल गुजर गुज़र खत्म आ गयी") }
    private val SOON: Set<String> by lazy { set("jaldi foran جلدی فوراً जल्दी फौरन") }
    private val SELL_OFF: Set<String> by lazy { set("bechni nikalni nikaalni nikalna nikaalna nikalun nikaalun bechna bechun bechoon بیچنا بیچوں نکالنا نکالوں बेचना बेचूं निकालना निकालूं") }
    private val SHOULD: Set<String> by lazy { set("chahiye chahye چاہیے चाहिए") }
    private val OLD: Set<String> by lazy { set("pichli pichla purana purani purane puraane پرانا پرانی پرانے पुराना पुरानी पुराने") }
    private val SNAPSHOT: Set<String> by lazy { set("snapshot snapshots اسنیپ شاٹ سنیپ شاٹ स्नैपशॉट") }
    private val MEANS: Set<String> by lazy { set("matlab cheez مطلب چیز मतलब चीज") }
    private val OLD_STATE: Set<String> by lazy { set("halat haalat surat حالت हालत") }
    private val GO: Set<String> by lazy { set("jana jaana jaun jao le lana laana lao جانا جاؤں لانا لاؤ जाना जाऊं लाना लाओ") }
    private val WANT: Set<String> by lazy { set("chahiye chahye la laa lao lana laana do kar karo karna چاہیے لا لاؤ لانا کرو کرنا चाहिए ला लाओ लाना करो करना") }
    private val BOOK: Set<String> by lazy { set("data hisaab hisab khata khaata khate entries entriyan record account ڈیٹا حساب کھاتہ کھاتے انٹریاں ریکارڈ डेटा हिसाब खाता खाते एंट्रियां रिकॉर्ड") }
    private val ON: Set<String> by lazy { set("par pe پر पर") }
    private val LOST: Set<String> by lazy { set("kho gum ur urr mit gayab ghayab delete کھو گم اڑ مٹ غائب खो गुम उड़ मिट गायब") }
    private val MY: Set<String> by lazy { set("mera meri mere apna apni میرا میری اپنا मेरा मेरी अपना") }
    private val WORKER: Set<String> by lazy { set("mulazim mulazimon mulazimeen staff naukar worker workers employee karigar munshi ملازم ملازمین ملازموں اسٹاف نوکر मुलाजिम मुलाज़िम स्टाफ नौकर कर्मचारी") }
    private val WROTE: Set<String> by lazy { set("likha likhi likhe entry entries لکھا لکھی لکھے लिखा लिखी लिखे") }
    private val REMOVE: Set<String> by lazy { set("hata hatao hatana hatado nikal nikalo nikaalna nikalna khatam delete ہٹا ہٹاؤ ہٹانا نکالو نکال نکالنا ختم हटा हटाओ हटाना निकालो निकाल खत्म") }
    private val TAKE: Set<String> by lazy { set("lene lena lane لینے لینا लेने लेना") }
    private val GOES: Set<String> by lazy { set("chal chalti chalta chalegi chalega chalti chale چل چلتی چلتا چلے گی چلے گا चल चलती चलता चलेगी चलेगा") }
    private val OTHER: Set<String> by lazy { set("aur doosri dusri doosra alag اور دوسری دوسرا और दूसरी दूसरा") }
    private val ANY: Set<String> by lazy { set("kisi koi kuch ek کسی کوئی کچھ ایک किसी कोई कुछ एक") }
    private val LOOK: Set<String> by lazy { set("dekhun dekhoon dekhna dekhen دیکھوں دیکھنا देखूं देखना") }
    private val SPENT: Set<String> by lazy { set("kharcha kharch kharche kharchay kharchon expense expenses خرچہ خرچ خرچے खर्चा खर्च खर्चे") }
    private val CAN: Set<String> by lazy { set("sakta sakte sakti سکتا سکتے سکتی सकता सकते सकती") }
    private val HEALTH: Set<String> by lazy { set("sehat sehhat haalat halat صحت حالت सेहत हालत") }
    private val OR: Set<String> by lazy { set("ya یا या") }
    private val TREND: Set<String> by lazy { set("trend rujhan ٹرینڈ رجحان ट्रेंड रुझान") }
    private val SETTLED: Set<String> by lazy { set("saaf saf zero barabar clear صاف صفر زیرو برابر साफ जीरो ज़ीरो बराबर") }
    private val QUITE: Set<String> by lazy { set("bilkul poora بالکل बिल्कुल") }
    private val DEMAND: Set<String> by lazy { set("demand maang ڈیمانڈ مانگ डिमांड मांग") }
    private val RECOVERY: Set<String> by lazy { set("wasooli wasuli recovery وصولی ریکوری वसूली रिकवरी") }
    private val GROWS: Set<String> by lazy { set("barh badh barhi بڑھ बढ़") }
    private val FALLS: Set<String> by lazy { set("ghat gir گھٹ گر घट गिर") }
    private val FUTURE: Set<String> by lazy { set("ga gi ge milenge aayenge dunga denge hoga گا گی گے गा गी गे होगा") }
    private val LOCK: Set<String> by lazy { set("lock pin password fingerprint لاک پن پاسورڈ लॉक पिन पासवर्ड") }
    private val APP: Set<String> by lazy { set("app application ایپ ऐप एप") }
    private val SAFE: Set<String> by lazy { set("safe save mehfooz mahfooz secure محفوظ सेफ सुरक्षित महफूज") }
    private val KEEP: Set<String> by lazy { set("rakhun rakhoon rakhna rakhen رکھوں رکھنا रखूं रखना") }
    private val INTERNET: Set<String> by lazy { set("internet net wifi data انٹرنیٹ نیٹ इंटरनेट नेट") }
    private val WITHOUT: Set<String> by lazy { set("bina baghair bagair بغیر بنا बिना बगैर") }
    private val SAME: Set<String> by lazy { set("ek hi same ایک ہی एक ही") }
    private val NAME: Set<String> by lazy { set("naam name نام नाम") }
    private val TWICE: Set<String> by lazy { set("do dafa baar bar martaba دو دفعہ بار दो दफा बार") - set("do دو दो") }
    private val TO_ASK: Set<String> by lazy { set("poochna puchna poochni puchni poochhna پوچھنا پوچھنی पूछना पूछनी") }
    private val TALK_THING: Set<String> by lazy { set("sawal baat سوال بات सवाल बात") }
    private val ME: Set<String> by lazy { set("mujhe mujhay hamein humein مجھے ہمیں मुझे हमें") }
    private val YOU: Set<String> by lazy { set("tum aap ap tu tera tumhara hudhud تم آپ تو ہدہد तुम आप तू") }
    private val OF: Set<String> by lazy { set("ka ki ke کا کی کے का की के") }
    private val SAID: Set<String> by lazy { set("kaha kahaa bola wada waada کہا بولا وعدہ कहा बोला वादा") }
    private val WHEN: Set<String> by lazy { set("kab کب कब") }
    private val WITH: Set<String> by lazy { set("saath sath ساتھ साथ") }
    private val OLD_BOOKS: Set<String> by lazy { set("khate khaate khatay baqaye baqaya کھاتے بقائے खाते बकाये") }
    private val TO_WRITE: Set<String> by lazy { set("likhte likho likhna likhni likhun likhoon likhne darj لکھو لکھنا لکھنی لکھوں درج लिखो लिखना लिखनी लिखूं दर्ज") }
    private val NEW: Set<String> by lazy { set("naya nayi naye نیا نئی نئے नया नई नए") }
    private val TRUST: Set<String> by lazy { set("bharosa bharosaa aitbaar aitebar yaqeen بھروسہ اعتبار یقین भरोसा यकीन") }
    private val BOUGHT_IT: Set<String> by lazy { set("kharida khareeda kharidaa mangwaya mangaya خریدا منگوایا खरीदा मंगवाया") }
    private val DEAR: Set<String> by lazy { set("mehnga mehngi mahnga mehngay sasta sasti saste مہنگا مہنگی سستا سستی महंगा महंगी सस्ता सस्ती") }
    private val APART: Set<String> by lazy { set("farq faraq difference فرق फर्क फ़र्क") }
    private val STOCK: Set<String> by lazy { set("stock stok اسٹاک سٹاک स्टॉक") }
    private val TALLIED: Set<String> by lazy { set("ginti gin ginne baad گنتی بعد गिनती बाद") }
    private val PUT_RIGHT: Set<String> by lazy { set("theek thik sahi durust ٹھیک صحیح درست ठीक सही") }
    private val CAME_BACK: Set<String> by lazy { set("wapsi return واپسی ریٹرن वापसी रिटर्न") }
    private val BILL: Set<String> by lazy { set("bill bills invoice invoices raseed بل انوائس رسید बिल रसीद") }
    private val UTILITY: Set<String> by lazy { set("bijli gas pani internet phone kiraya بجلی گیس پانی کرایہ बिजली गैस पानी किराया") }
    private val OFFER: Set<String> by lazy { set("offer scheme sale discount آفر اسکیم ऑफर स्कीम") }
    private val PICTURE_OF: Set<String> by lazy { set("tasveer photo picture poster تصویر پوسٹر तस्वीर पोस्टर") }
    private val MAKE: Set<String> by lazy { set("banao bana banana banani banaun بناؤ بنا بنانا بنانی बनाओ बना बनाना बनानी") }
    private val AGAIN: Set<String> by lazy { set("dobara dubara phir دوبارہ پھر दोबारा फिर") }
    private val OPEN: Set<String> by lazy { set("kholna kholo khol khulwana کھولنا کھولو खोलना खोलो") }
    private val ALIKE: Set<String> by lazy { set("jaise jaisa jese same جیسے जैसे") }
    private val TWO: Set<String> by lazy { set("do dono دو دونوں दो दोनों") }
    private val ENTRY: Set<String> by lazy { set("entry entries انٹری एंट्री") }
    private val WRITTEN: Set<String> by lazy { set("likh likhi ho لکھ ہو लिख हो") }
    private val MISTAKE: Set<String> by lazy { set("ghalti galti ghalati غلطی गलती") }
    private val EASY: Set<String> by lazy { set("aasan asaan asan آسان आसान") }
    private val SAY: Set<String> by lazy { set("batao samjhao samjha karke kar ke بتاؤ سمجھاؤ کرکے बताओ समझाओ करके") }
    private val WORDS_IN: Set<String> by lazy { set("alfaaz alfaz lafzon zaban tareeqe الفاظ لفظوں زبان शब्दों भाषा") }
    private val SEND: Set<String> by lazy { set("bhejo bhej bhejna send share بھیجو بھیج शेयर भेजो भेज") }
}
