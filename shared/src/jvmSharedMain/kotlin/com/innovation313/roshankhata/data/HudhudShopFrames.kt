package com.innovation313.roshankhata.data

import java.util.Calendar

/**
 * Whole-sentence frames for the shop's everyday questions (23 Dec 2026, BC-2684 to BC-2690), read AFTER the readers: a frame speaks only when
 * every word of the sentence is one of its own, and only turns a reading that answers another measure, other days or another question than the
 * words say. Everything else keeps the readers' answer. No name is read here except those the readers already found; nothing opens an entry.
 */
internal object HudhudShopFrames {

    private fun words(s: String): List<String> = VoiceQuestion.normalise(s).split(' ').filter { it.isNotEmpty() }
    private fun set(text: String): Set<String> = text.split(' ', '\n').filter { it.isNotBlank() }.flatMap { words(it) }.toSet()

    private enum class M { SALES, PROFIT, SPENT, CAME_IN }

    private val MEASURE: Map<M, Set<String>> by lazy { mapOf(
        M.SALES to set("sale sales sel bikri bika biki bike becha bechi farokht sold sell sell سیل فروخت بکا بکری بکی सेल बिक्री बिका बिकी"),
        M.PROFIT to set("munafa munafay munafe profit faida fayda bachat منافع فائدہ منافعے मुनाफा मुनाफे फायदा प्रॉफिट"),
        M.SPENT to set("kharcha kharch kharche kharchay kharchon expense expenses spend spent spending خرچہ خرچ خرچے खर्चा खर्च खर्चे"),
        M.CAME_IN to set("wasooli wasuli wusooli recovery collection collections collect collected وصولی ریکوری वसूली रिकवरी")
    ) }

    /** The little words that may stand beside a measure and its days. */
    private val LITTLE: Set<String> by lazy { set("""
        ki ka ke ko kitni kitna kitne kya kia hui hua hue huay thi tha the hai hain he aur or zara bhai yaar ji sahab janab batao bataen batain bataiye bata do dein dikhao total kul mein main me par dukan
        meri mera hamari humari maal saman rupay ka ho chuki chuka raha rahi and how much did i we what was were is my our the on in for of so far tell me show please made make have about number total s
        کی کا کے کو کتنی کتنا کتنے کیا ہوئی ہوا ہوئے تھی تھا تھے ہے ہیں اور ذرا بھائی جی بتاؤ بتائیں بتا دو دیں دکھاؤ میں پر دکان میری میرا ہماری مال ٹوٹل کل رہی رہا
        की का के को कितनी कितना कितने क्या हुई हुआ हुए थी था थे है हैं और ज़रा जरा भाई जी बताओ बताइए बता दो दें दिखाओ में पर दुकान मेरी मेरा हमारी माल टोटल कुल रही रहा
    """) }

    private val AND: Set<String> by lazy { set("aur or and اور और") }

    /** The weekdays by their own word: a day said with no "last" before it is the last one gone, never the month's figure (BC-2685). */
    private val WEEKDAY: Map<String, Int> by lazy {
        val out = HashMap<String, Int>()
        fun day(d: Int, text: String) = set(text).forEach { out[it] = d }
        day(Calendar.MONDAY, "peer pir somwar somvar monday پیر سوموار सोमवार पीर")
        day(Calendar.TUESDAY, "mangal mangalwar tuesday منگل मंगल मंगलवार")
        day(Calendar.WEDNESDAY, "budh budhwar wednesday بدھ बुध बुधवार")
        day(Calendar.THURSDAY, "jumerat jumeraat jumayrat thursday جمعرات गुरुवार जुमेरात")
        day(Calendar.FRIDAY, "jumma juma jume jumme jumay jummay friday جمعہ جمعے शुक्रवार जुमा जुम्मा")
        day(Calendar.SATURDAY, "sanichar saturday سنیچر शनिवार")
        day(Calendar.SUNDAY, "itwar itvar sunday اتوار इतवार रविवार")
        out
    }

    /** "Kal" with a past question is yesterday; "کل" is "total" too, so before the measure or beside other days it is that ([days]). */
    private val KAL: Set<String> by lazy { set("kal kl kull کل कल") }
    private val YESTERDAY_ONLY: Set<String> by lazy { set("kal kl कल") }

    private sealed class Days { data class Over(val w: VoiceQuestion.Window) : Days(); data class On(val d: VoiceQuestion.Dated) : Days() }

    private fun unwrap(a: Hudhud.Ask): Hudhud.Ask = when (a) { is Hudhud.Ask.Guessed -> unwrap(a.ask); is Hudhud.Ask.Now -> unwrap(a.ask); else -> a }

    /** The reading [said] should have, or null when [read] stands. [before]: the talk's question, for "aur munafa?" after today's sale. */
    fun of(said: String, read: Hudhud.Ask, before: Hudhud.Ask?, names: List<Hudhud.Name> = emptyList()): Hudhud.Ask? {
        val w = words(said)
        if (w.isEmpty() || w.size > 14) return null
        val a = unwrap(read)
        val met = HudhudDialogue.peopleOf(a).orEmpty()
        if (met.isNotEmpty() && a !is Hudhud.Ask.Entry && w.any { it in PRIVATE_LIFE } && w.none { x -> x.any { it.isDigit() } }) {
            // "Umar ka balance" (BC-2657): the word is his own name, not his age.
            // Met in every script (BC-2971): "عمر" of a customer saved "Zaid Umar" is his name too.
            val his = names.filter { it.id in met }
            if (w.indices.any { w[it] in PRIVATE_LIFE && (!Hudhud.wholeWordOf(w[it], his) || w.getOrNull(it - 1) in OWNS) }) return Hudhud.Ask.Unknown
        }
        if (a is Hudhud.Ask.Entry || a is Hudhud.Ask.Entries || HudhudDialogue.peopleOf(a) != null && a !is Hudhud.Ask.Person && a !is Hudhud.Ask.Parties) return null
        // "Why", "up or down": strict readers of whole sentences that no name can stand in; a crowded contact list had shut them out.
        if (measureOf(a) != null) (HudhudWhyAsk.read(said, isName = { false }, calling = { false }) ?: HudhudAdviceAsk.read(said, isName = { false }, calling = { false }))
            ?.takeIf { it is Hudhud.Ask.Why || it is Hudhud.Ask.Trend }?.let { return it }
        return measureOver(said, w, a, before) ?: least(w, a, before) ?: happened(said, w) ?: supplierMost(w, a) ?: quickest(w, a) ?: remind(w) ?: order(w) ?: ways(said, w) ?:
            entriesOf(w, a, before) ?: cost(w, a) ?: stockOf(w, a, before) ?: noMeasure(w, a) ?: otherFact(w, a)
    }

    // ------------------------------------------------------------------------------------------ one measure and its days (BC-2684, BC-2685)

    private fun measureOver(said: String, w: List<String>, read: Hudhud.Ask, before: Hudhud.Ask?): Hudhud.Ask? {
        if (read is Hudhud.Ask.Compare || read is Hudhud.Ask.Both || read is Hudhud.Ask.Why || read is Hudhud.Ask.Trend || read is Hudhud.Ask.Counter || read is Hudhud.Ask.Knowledge ||
            read is Hudhud.Ask.DidYouMean || HudhudDialogue.peopleOf(read) != null || HudhudDialogue.goodsOf(read) != null) return null
        // Money that came and money that went are two sides: "aaj kitne paise gaye" was the money that came in.
        val came = w.any { it in MONEY } && w.any { it in CAME }
        val went = w.any { it in MONEY } && w.any { it in WENT }
        val said1 = MEASURE.entries.filter { (_, l) -> w.any { it in l } }
        // "Aur kal?" is the last figure over that day ("اور کل؟" was the cashbook).
        val on = w.first() in AND && w.size in 2..4 && said1.isEmpty() && w.any { it in KAL } && w.all { it in AND || it in KAL || it in LITTLE }
        val m = when {
            said1.isNotEmpty() -> said1.singleOrNull()?.key
            came != went -> if (came) M.CAME_IN else M.SPENT
            on -> before?.let { measureOf(unwrap(it)) }
            else -> null
        } ?: return null
        // "Aaj kya kya bika" (BC-3944): which goods went, never how much money.
        if (m == M.SALES && w.zipWithNext().any { (x, y) -> x in WHAT && y in WHAT }) return null
        val money = said1.isEmpty() && came != went
        val spans = VoiceQuestion.spanWordsIn(VoiceQuestion.normalise(said))
        val dated = VoiceQuestion.datedOf(said)
        val weekday = w.firstNotNullOfOrNull { WEEKDAY[it] }
        if (w.any { x -> x !in MEASURE.getValue(m) && x !in LITTLE && x !in spans && x !in KAL && WEEKDAY[x] == null && !(money && (x in MONEY || x in CAME || x in WENT)) && !(dated != null && (x.any { it.isDigit() } || x in DATE_SAID || VoiceQuestion.datedOf("1 $x")?.month != null)) }) return null
        val days = when {
            dated != null -> Days.On(dated)
            weekday != null -> if (VoiceQuestion.windowOf(said) != null) return null else Days.On(VoiceQuestion.Dated(weekday = weekday))
            on -> Days.Over(VoiceQuestion.Window.YESTERDAY)
            else -> yesterday(w, m, spans)?.let { Days.Over(it) } ?: VoiceQuestion.windowOf(said)?.let { Days.Over(it) } ?: carried(w, before) ?: return null
        }
        val right = when (days) {
            is Days.Over -> when (m) {
                M.SALES -> Hudhud.Ask.Period(Hudhud.Measure.SALES, days.w)
                M.PROFIT -> Hudhud.Ask.Period(Hudhud.Measure.PROFIT, days.w)
                M.SPENT -> Hudhud.Ask.Cashbook(days.w)
                M.CAME_IN -> Hudhud.Ask.Collected(days.w)
            }
            is Days.On -> when (m) {
                M.SALES -> Hudhud.Ask.OnDays(Hudhud.DatedOf.SALES, days.d)
                M.PROFIT -> Hudhud.Ask.OnDays(Hudhud.DatedOf.PROFIT, days.d)
                M.CAME_IN -> Hudhud.Ask.OnDays(Hudhud.DatedOf.COLLECTED, days.d)
                // The cashbook is not read by a named day: he says so and offers the days he can give, never another day's figure.
                M.SPENT -> Hudhud.Ask.SpanLimit(listOf(VoiceQuestion.Window.TODAY, VoiceQuestion.Window.YESTERDAY, VoiceQuestion.Window.THIS_WEEK).map { Hudhud.Ask.Cashbook(it) }, false)
            }
        }
        // Only a reading of ANOTHER figure or other days is turned: the readers' own form of the same answer stays.
        return right.takeIf { !same(read, right) && !spentOrSpan(read, m, days) }
    }

    /** "Kal" as yesterday where the readers took "کل" for "total" or did not know "kl": no other days in the sentence, and never right before the measure. */
    private fun yesterday(w: List<String>, m: M, spans: Set<String>): VoiceQuestion.Window? {
        val at = w.indexOfFirst { it in KAL }
        if (at < 0 || spans.any { it !in KAL && it !in LITTLE }) return null
        if (w[at] in YESTERDAY_ONLY) return VoiceQuestion.Window.YESTERDAY
        val next = w.getOrNull(at + 1) ?: return null
        val past = w.any { it in PAST }
        return if (next !in MEASURE.getValue(m) && past && (at == 0 || w[at - 1] in AND)) VoiceQuestion.Window.YESTERDAY else null
    }

    private val WENT: Set<String> by lazy { set("gaye gaya gaey nikle nikla گئے گیا نکلے गए गया निकले went") }
    private val PAST: Set<String> by lazy { set("آئے आए ہوئی ہوا ہوئے تھی تھا تھے बिका हुई हुआ हुए थी था थे بکا بکی") }

    private fun carried(w: List<String>, before: Hudhud.Ask?): Days? {
        if (before == null || w.first() !in AND || w.size > 4) return null
        val b = unwrap(before)
        if (b is Hudhud.Ask.OnDays) return Days.On(b.days)
        if (measureOf(b) == null) return null
        return daysOf(b)?.let { Days.Over(it) }
    }

    /** The days of a figure; today's sale and the month's sale and profit are figures of their own with no window in them. */
    private fun daysOf(a: Hudhud.Ask): VoiceQuestion.Window? = when ((a as? Hudhud.Ask.Figure)?.kind) {
        VoiceQuestion.Kind.SALES_TODAY -> VoiceQuestion.Window.TODAY
        VoiceQuestion.Kind.SALES_MONTH, VoiceQuestion.Kind.PROFIT_MONTH -> VoiceQuestion.Window.THIS_MONTH
        else -> Hudhud.spanOf(a)
    }

    private fun measureOf(a: Hudhud.Ask): M? = when (a) {
        is Hudhud.Ask.Figure -> when (a.kind) {
            VoiceQuestion.Kind.SALES_TODAY, VoiceQuestion.Kind.SALES_MONTH -> M.SALES
            VoiceQuestion.Kind.PROFIT_MONTH -> M.PROFIT
            else -> null
        }
        is Hudhud.Ask.Period -> if (a.measure == Hudhud.Measure.SALES) M.SALES else M.PROFIT
        is Hudhud.Ask.Cashbook -> M.SPENT
        is Hudhud.Ask.Collected -> M.CAME_IN
        is Hudhud.Ask.OnDays -> when (a.of) {
            Hudhud.DatedOf.SALES -> M.SALES
            Hudhud.DatedOf.PROFIT -> M.PROFIT
            Hudhud.DatedOf.COLLECTED -> M.CAME_IN
            else -> null
        }
        else -> null
    }

    private fun same(read: Hudhud.Ask, right: Hudhud.Ask): Boolean {
        if (read is Hudhud.Ask.OnDays || right is Hudhud.Ask.OnDays) return read == right
        return measureOf(read) == measureOf(right) && daysOf(read) == daysOf(right)
    }

    /** A reading that already says it cannot give these days, or gives the split of the same expenses. */
    private fun spentOrSpan(read: Hudhud.Ask, m: M, days: Days): Boolean = read is Hudhud.Ask.SpanLimit ||
        m == M.SPENT && read is Hudhud.Ask.Cashbook && days is Days.Over && (read.window == days.w)

    /** A sale or a profit told for a sentence that says neither, only "business" or "shop" ("is this good for business"): not asked (BC-2681). */
    private fun noMeasure(w: List<String>, read: Hudhud.Ask): Hudhud.Ask? {
        val m = measureOf(read) ?: return null
        if (m != M.SALES && m != M.PROFIT || w.none { it in SHOP }) return null
        return if (w.all { it in SHOP || it in GOOD_FOR }) Hudhud.Ask.Unknown else null
    }

    private val SHOP: Set<String> by lazy { set("business karobar karobaar dukan dukaan shop کاروبار دکان कारोबार बिज़नेस दुकान usaha bisnis toko") }
    private val GOOD_FOR: Set<String> by lazy { set("is this that it good bad for my the a kya ye yeh ke liye acha achha theek hai mere mera meri useful helpful does do help how mean like mine what کیا یہ کے لیے اچھا ہے क्या यह के लिए अच्छा है") }

    // ------------------------------------------------------------------------------------------ the other frames (BC-2686)

    /** "Aur sab se kam?" after who owes most, and the other way. */
    private fun least(w: List<String>, read: Hudhud.Ask, before: Hudhud.Ask?): Hudhud.Ask? {
        val b = before?.let { unwrap(it) } as? Hudhud.Ask.Figure ?: return null
        if (b.kind != VoiceQuestion.Kind.WHO_OWES_MOST && b.kind != VoiceQuestion.Kind.WHO_OWES_LEAST || w.first() !in AND && w.size > 4) return null
        if (!w.all { it in SUPER || it in LESS || it in MORE || it in LITTLE }) return null
        val right = if (w.any { it in LESS }) VoiceQuestion.Kind.WHO_OWES_LEAST else if (w.any { it in MORE }) VoiceQuestion.Kind.WHO_OWES_MOST else return null
        return Hudhud.Ask.Figure(right).takeIf { it != read }
    }
    private val SUPER: Set<String> by lazy { set("sab se sabse kis ka ki most the who least سب سے کس کا सबसे सब से किसका किस") }
    private val LESS: Set<String> by lazy { set("kam least lowest کم कम") }
    private val MORE: Set<String> by lazy { set("zyada most highest زیادہ ज्यादा ज़्यादा") }

    /** "Kal kya kya hua tha": the day's doings, never its sale. */
    private fun happened(said: String, w: List<String>): Hudhud.Ask? {
        val spans = VoiceQuestion.spanWordsIn(VoiceQuestion.normalise(said))
        val window = VoiceQuestion.windowOf(said) ?: return null
        val twice = w.zipWithNext().any { (a, b) -> a == b && a in WHAT }
        if (!twice || w.none { it in HAPPENED } || !w.all { it in WHAT || it in HAPPENED || it in spans || it in DOINGS }) return null
        return Hudhud.Ask.Activity(window)
    }
    private val WHAT: Set<String> by lazy { set("kya کیا क्या") }
    private val HAPPENED: Set<String> by lazy { set("hua huwa hoa ہوا हुआ") }
    private val DOINGS: Set<String> by lazy { set("tha thi hai dukan par mein pe batao aur bhai تھا ہے دکان پر میں بتاؤ था है दुकान पर में बताओ") }

    /** Whom the shop buys the most from: never the biggest customer, nor the goods that came in. */
    private fun supplierMost(w: List<String>, read: Hudhud.Ask): Hudhud.Ask? {
        if (w.none { it in SUPPLIER } || w.none { it in TOP } || !w.all { it in SUPPLIER || it in TOP || it in BUYING }) return null
        if (read is Hudhud.Ask.Rank && read.q.by == VoiceQuestion.RankBy.TOP_SUPPLIER) return null
        return Hudhud.Ask.Rank(VoiceQuestion.Rank(VoiceQuestion.RankBy.TOP_SUPPLIER))
    }
    private val SUPPLIER: Set<String> by lazy { set("supplier suppliers سپلائر सप्लायर") }
    private val TOP: Set<String> by lazy { set("zyada bara bada biggest most largest top زیادہ بڑا ज्यादा ज़्यादा बड़ा") }
    private val BUYING: Set<String> by lazy { set("""sab se sabse maal saman kis kaun sa konsa kon hai hain mera hamara ham hum lete leta lena khareedte kharidte khareeda liya se the who is my do we i buy from which of
        سب سے مال کس کون سا ہے میرا ہم لیتے خریدتے सब सबसे से माल किस कौन सा है मेरा हम लेते खरीदते""") }

    /** Who pays quickly: the ranking, not who is likely to pay now. */
    private fun quickest(w: List<String>, read: Hudhud.Ask): Hudhud.Ask? {
        if (w.none { it in QUICK } || w.none { it in WHO } || w.none { it in PAYS } || !w.all { it in QUICK || it in WHO || it in PAYS || it in PAYER }) return null
        if (read is Hudhud.Ask.Rank && read.q.by == VoiceQuestion.RankBy.QUICKEST_PAYER) return null
        return Hudhud.Ask.Rank(VoiceQuestion.Rank(VoiceQuestion.RankBy.QUICKEST_PAYER))
    }
    private val QUICK: Set<String> by lazy { set("jaldi jald foran fastest quickest quickly fast جلدی فوراً जल्दी") }
    private val WHO: Set<String> by lazy { set("kaun kon who which کون कौन") }
    private val PAYS: Set<String> by lazy { set("deta dete deti pays pay payer دیتا دیتے देता देते") }
    private val PAYER: Set<String> by lazy { set("sab se sabse paise paisay paisa payment gahak customer customers log banda hai hain sa kar karta karte the سب سے پیسے گاہک ہے ہیں सबसे सब से पैसे ग्राहक है हैं") }

    /** Whom to remind or to ring for money. */
    private fun remind(w: List<String>): Hudhud.Ask? {
        val who = w.any { it in WHOM }
        val call = w.any { it in RING } && w.any { it in FOR_MONEY }
        if (!who || !(call || w.any { it in REMIND }) || !w.all { it in WHOM || it in RING || it in FOR_MONEY || it in REMIND || it in REMIND_LITTLE }) return null
        return Hudhud.Ask.Remind
    }
    private val FROM: Set<String> by lazy { set("se from سے से") }
    private val WHOM: Set<String> by lazy { set("kis kin kisko kinko who whom کس کن किस किसको") }
    private val RING: Set<String> by lazy { set("phone call fon فون کال फोन कॉल") }
    private val FOR_MONEY: Set<String> by lazy { set("paison paise paisay paisa money payment پیسوں پیسے पैसों पैसे") }
    private val REMIND: Set<String> by lazy { set("dahani dehani dahaani reminder remind yaad یاد دہانی یاددہانی याद") }
    private val REMIND_LITTLE: Set<String> by lazy { set("""aaj ko ke liye karna karni karani karana karun karoon hai hain mujhe main mein dilani dilana dilaun bhejna bhejni bhejun should i do need to have for today my a the
        آج کو کے لیے کرنا کرنی کرانی ہے مجھے دلانی دلاؤں بھیجنا आज को के लिए करना करनी करानी है मुझे दिलानी भेजना""") }

    /** "Company se kya order karun": what to order, never the orders already written. */
    private fun order(w: List<String>): Hudhud.Ask? =
        if (w.any { it in WHAT } && w.any { it in ORDER } && w.any { it in SHALL } && w.all { it in WHAT || it in ORDER || it in SHALL || it in ORDER_LITTLE }) Hudhud.Ask.Reorder() else null
    private val ORDER: Set<String> by lazy { set("order orders mangwaun mangwana mangana mangaun آرڈر منگواؤں منگوانا ऑर्डर मंगवाऊं मंगवाना") }
    private val SHALL: Set<String> by lazy { set("karun karoon karna doon dun dena chahiye mangwaun mangwana mangana mangaun کروں کرنا دوں چاہیے منگواؤں منگوانا करूं करना दूं चाहिए मंगवाऊं मंगवाना") }
    private val ORDER_LITTLE: Set<String> by lazy { set("company supplier se ko is hafte aaj mujhe hai maal konsa kaun sa کمپنی سپلائر سے کو آج مجھے ہے مال कंपनी से को आज मुझे है माल") }

    /** "Aaj kitna card se aaya aur kitna cash": the ways of paying of the day's bills. */
    private fun ways(said: String, w: List<String>): Hudhud.Ask? {
        if (w.none { it in CARD } || w.none { it in CASH } || w.any { x -> x.any { it.isDigit() } }) return null
        val spans = VoiceQuestion.spanWordsIn(VoiceQuestion.normalise(said))
        if (!w.all { it in CARD || it in CASH || it in spans || it in LITTLE || it in WAY_LITTLE }) return null
        // No day said is no "today": what came in is told whole, as it is read elsewhere (BC-2657).
        return Hudhud.Ask.Counter(Hudhud.CounterFacet.PAY_WAYS, VoiceQuestion.windowOf(said) ?: return null)
    }
    private val CARD: Set<String> by lazy { set("card online bank کارڈ آن لائن بینک कार्ड ऑनलाइन बैंक") }
    private val CASH: Set<String> by lazy { set("cash naqad naqd کیش نقد कैश नकद") }
    private val WAY_LITTLE: Set<String> by lazy { set("se aaya aaye aayi aya sale sales came by سے آیا آئے से आया आए") }

    /** A man's entries asked by the word itself: the list, never his details or his balance ([read] says who, or the talk). */
    private fun entriesOf(w: List<String>, read: Hudhud.Ask, before: Hudhud.Ask?): Hudhud.Ask? {
        if (w.none { it in ENTRIES } || w.any { it in NOT_LIST }) return null
        val ids = when (read) {
            is Hudhud.Ask.Parties -> read.ids
            is Hudhud.Ask.Person -> if (read.facet == Hudhud.Facet.DETAILS) read.ids else return null
            else -> return null
        }
        return if (ids.size == 1) Hudhud.Ask.Person(ids, Hudhud.Facet.ENTRIES) else null
    }
    private val ENTRIES: Set<String> by lazy { set("entries entriyan entriyaan entryan history انٹریاں انٹریز ہسٹری एंट्री एंट्रियां एंट्रियाँ हिस्ट्री") }
    private val NOT_LIST: Set<String> by lazy { set("kitni kitne how many last aakhri akhri latest کتنی آخری कितनी आखिरी naya nayi add karo likho") }

    /** What a product COST the shop, by the word: never its sale price, nor who bought it. */
    private fun cost(w: List<String>, read: Hudhud.Ask): Hudhud.Ask? {
        if (read !is Hudhud.Ask.Goods || read.facet != Hudhud.GoodsFacet.PRICE && read.facet != Hudhud.GoodsFacet.BUYERS) return null
        val j = " " + w.joinToString(" ") + " "
        if (COST.none { " $it " in j } || w.any { it in WHO || it in SOLD_AT || it in OF_WHOM }) return null
        return Hudhud.Ask.Goods(read.ids, Hudhud.GoodsFacet.COST)
    }
    private val OF_WHOM: Set<String> by lazy { set("kis کس किस ڪنهن ڪير کسی কে siapa") }
    private val COST: List<String> by lazy { listOf("cost price", "purchase price", "purchase rate", "buying price", "cost", "lagat", "khareed", "kharid", "khareed ka rate", "parti hai", "parta hai",
        "خرید", "لاگت", "پرتی ہے", "खरीद", "लागत", "पड़ती है").map { words(it).joinToString(" ") } }
    private val SOLD_AT: Set<String> by lazy { set("sale selling bechne bikri فروخت बिक्री") }

    /** "Kitni pari hai" of the product just told. */
    private fun stockOf(w: List<String>, read: Hudhud.Ask, before: Hudhud.Ask?): Hudhud.Ask? {
        val g = before?.let { unwrap(it) } as? Hudhud.Ask.Goods ?: return null
        // "Kis se li thi" of the product just told: whom it came from.
        if (read !is Hudhud.Ask.Goods && g.ids.isNotEmpty() && w.any { it in WHOM } && w.any { it in FROM } && w.any { it in TOOK } && w.all { it in WHOM || it in FROM || it in TOOK || it in LITTLE })
            return Hudhud.Ask.Goods(g.ids, Hudhud.GoodsFacet.SUPPLIERS)
        if (read is Hudhud.Ask.Goods || g.ids.isEmpty() || w.none { it in LEFT } || !w.all { it in LEFT || it in LEFT_LITTLE }) return null
        return Hudhud.Ask.Goods(g.ids, Hudhud.GoodsFacet.STOCK)
    }
    private val MANY: Set<String> by lazy { set("kitni kitna kitne how many much کتنی کتنا کتنے कितनी कितना कितने") }
    private val LEFT: Set<String> by lazy { set("pari para parri bachi bacha bache baqi left stock stok پڑی بچی بچا باقی اسٹاک پڑا पड़ी बची बचा बाकी स्टॉक") }
    private val LEFT_LITTLE: Set<String> by lazy { set("kitni kitna kitne hai hain aur bori boriyan is ki ka ye yeh abhi how much many is are of it کتنی کتنا ہے ہیں اور بوری اس کی ابھی कितनी कितना है हैं और बोरी इस की अभी") }

    // ------------------------------------------------------------------------------------------ a figure or a fact told for another question (BC-2690)

    private fun otherFact(w: List<String>, read: Hudhud.Ask): Hudhud.Ask? {
        fun on(s: Set<String>) = w.any { it in s }
        return when {
            // "Lena dena batao": both sides are asked, never one of them.
            on(LENA) && on(DENA) && w.all { it in LENA || it in DENA || it in LITTLE } && read is Hudhud.Ask.Figure -> Hudhud.Ask.Status(Hudhud.StatusOf.BOOK)
            // An invoice is asked by its own word: the unpaid ones, or a man's own.
            on(INVOICE) && read == Hudhud.Ask.Figure(VoiceQuestion.Kind.NOT_PAID) -> Hudhud.Ask.Status(Hudhud.StatusOf.INVOICES)
            on(INVOICE) && read is Hudhud.Ask.Person && read.facet == Hudhud.Facet.LAST_ENTRY -> Hudhud.Ask.Paper(Hudhud.PaperOf.INVOICE, read.ids)
            // "Aakhri dafa kya liya tha": what he last took, never his last payment.
            read is Hudhud.Ask.Person && read.facet == Hudhud.Facet.LAST_PAYMENT && on(TOOK) && !on(MONEY) && !on(GAVE) && !on(FROM_HIM) -> Hudhud.Ask.Person(read.ids, Hudhud.Facet.LAST_ENTRY)
            // The bills made at the shop are the counter's, not the suppliers'.
            read is Hudhud.Ask.Count && read.thing == Hudhud.Thing.BILLS && on(MADE) && !on(SUPPLIER) -> Hudhud.Ask.Count(Hudhud.Thing.TICKETS, read.window)
            on(ZERO) && on(PEOPLE) && w.all { it in ZERO || it in PEOPLE || it in LITTLE || it in WHOM || it in ZERO_LITTLE } -> Hudhud.Ask.Tally(VoiceQuestion.Tally(VoiceQuestion.TallyOf.CUSTOMERS_ZERO))
            // How the business goes: where the book stands.
            on(SHOP) && on(HOW_GOES) && on(GOES) && w.all { it in SHOP || it in HOW_GOES || it in GOES || it in LITTLE } && (read == Hudhud.Ask.Unknown || read is Hudhud.Ask.Chat || read is Hudhud.Ask.Shop) ->
                Hudhud.Ask.Status(Hudhud.StatusOf.BOOK)
            // How to make the sales GROW is no question of how much they are.
            measureOf(read) != null && on(HOW) && on(GROW) -> Hudhud.Ask.Unknown
            // A price to come, a market's rate, a man's own life: the book holds none of them, and nothing near it is told instead.
            read is Hudhud.Ask.Goods && on(DEARER) && on(FUTURE) -> Hudhud.Ask.Unknown
            (read is Hudhud.Ask.Today || read is Hudhud.Ask.Activity) && on(RATE) -> Hudhud.Ask.Unknown
            // "Urea ki kitni bori pari hain" of the product's whole card: its stock.
            read is Hudhud.Ask.Goods && read.facet == Hudhud.GoodsFacet.OVERVIEW && on(LEFT) && on(MANY) -> Hudhud.Ask.Goods(read.ids, Hudhud.GoodsFacet.STOCK)
            // A salary said as paid is not the list of what was paid.
            read is Hudhud.Ask.Record && read.facet == Hudhud.RecordFacet.STAFF_PAID && w.any { x -> x.any { it.isDigit() } } && on(GAVE) && !on(ASKS) -> Hudhud.Ask.About(Hudhud.AboutTopic.STAFF_PAY_ENTRY)
            else -> null
        }
    }
    private val LENA: Set<String> by lazy { set("lena lene لینا لینے लेना लेने") }
    private val DENA: Set<String> by lazy { set("dena dene دینا دینے देना देने") }
    private val INVOICE: Set<String> by lazy { set("invoice invoices انوائس इनवॉइस इन्वॉइस") }
    private val TOOK: Set<String> by lazy { set("liya li liye khareeda kharida khareedi kharidi le لیا لی خریدا लिया ली खरीदा") }
    /** "From him": the direction turns round (R8a-11). */
    private val FROM_HIM by lazy { listOf("se", "from", "سے", "से").map { VoiceQuestion.normalise(it) }.toSet() }
    /** The words of a date itself. */
    private val DATE_SAID by lazy { listOf("tareekh", "tarikh", "date", "month", "mahina", "mahine", "saal", "year", "تاریخ", "مہینے", "سال", "तारीख", "महीने", "साल").map { VoiceQuestion.normalise(it) }.toSet() }
    private val GAVE: Set<String> by lazy { set("di diya diye dia de deposit jama paid دی دیا دیے جمع दी दिया दिए जमा") }
    private val MONEY: Set<String> by lazy { set("paise paisay paisa payment adaigi raqam rupay money cash پیسے پیسہ ادائیگی رقم पैसे पैसा भुगतान रकम") }
    private val MADE: Set<String> by lazy { set("bane banay bana banaye banae kaate kate made بنے بنائے कटे बने बनाए") }
    private val ZERO: Set<String> by lazy { set("zero صفر ज़ीरो जीरो शून्य") }
    private val PEOPLE: Set<String> by lazy { set("customer customers gahak gahakon log logon گاہک گاہکوں لوگوں ग्राहक ग्राहकों लोगों") }
    private val ZERO_LITTLE: Set<String> by lazy { set("hisab hisaab balance khata khate jin which whose have has a حساب بیلنس کھاتہ हिसाब बैलेंस खाता") }
    private val HOW_GOES: Set<String> by lazy { set("kaisa kesa kaisi how کیسا کیسی कैसा कैसी") }
    private val GOES: Set<String> by lazy { set("chal chalta doing going running raha چل चल") }
    private val HOW: Set<String> by lazy { set("kaise kese how کیسے कैसे") }
    private val GROW: Set<String> by lazy { set("barhaun barhaoon barhayen barhaye barhana badhaun badhana barhegi barhega increase grow improve boost raise بڑھاؤں بڑھائیں بڑھانا بڑھے बढ़ाऊं बढ़ाऊँ बढ़ाएं बढ़ाना बढ़ेगी") }
    private val DEARER: Set<String> by lazy { set("mehngi mehnga sasti sasta mahngi مہنگی مہنگا سستی سستا महंगी सस्ती महंगा सस्ता dearer cheaper rise fall") }
    private val FUTURE: Set<String> by lazy { set("hogi hoga hojayegi jayegi jayega will ہوگی ہوگا جائے होगी होगा जाएगी") }
    private val RATE: Set<String> by lazy { set("rate bhao price qeemat ریٹ بھاؤ قیمت रेट भाव कीमत") }
    private val PRIVATE_LIFE: Set<String> by lazy { set("shadi umar umr birthday saalgirah salgirah biwi bachay married age wife شادی عمر سالگرہ शादी उम्र जन्मदिन") }
    /** "Zaid ki umar": a thing owned is no part of a name. */
    private val OWNS: Set<String> by lazy { set("ki ka ke uski uska unki unka meri mera کی کا کے اسکی انکی की का के उसकी उनकी") }
    private val ASKS: Set<String> by lazy { set("kitna kitni kitne kab kya how when کتنی کتنا کب कितनी कितना कब") }

    // ------------------------------------------------------------------------------------------ a page asked for by its name

    /** "Counter kholo", "reports kahan hain", "balance kaise chupaun": the page itself, where the readers told a figure or another page. */
    fun page(said: String, read: Hudhud.Ask): Hudhud.Ask? {
        val w = words(said)
        if (w.size !in 2..12) return null
        fun on(s: Set<String>) = w.any { it in s }
        if (w.size <= 7 && on(HOW) && on(HIDE) && on(BALANCE)) return Hudhud.Ask.Help("faq_hide").takeIf { it != read }
        if (w.size <= 7 && on(SHOP) && on(SECOND) && (on(HOW) || on(ADD))) return Hudhud.Ask.Help("faq_business").takeIf { it != read }
        // "Kaun se gahak kai dinon se nahi aaye", "kaun sa gahak aana band ho gaya" (H-05): the list itself; "how do I see" keeps the page.
        if (!on(HOW) && on(WHICH) && on(PEOPLE) && (read == Hudhud.Ask.Help("screen_lapsed") ||
            on(NOT_COME) && on(CAME) && on(LONG) && w.all { it in WHICH || it in PEOPLE || it in NOT_COME || it in CAME || it in LONG || it in LAPSED_LITTLE })) return Hudhud.Ask.Advise(Hudhud.AdviseOf.LAPSED)
        if (w.size > 7 || !on(OPENS) || !w.all { x -> x in OPENS || x in PAGE_LITTLE || PAGES.any { x in it.first } }) return null
        val p = PAGES.filter { (l, _) -> on(l) }.singleOrNull()?.second ?: return null
        return p.takeIf { it != read && read !is Hudhud.Ask.Help }
    }
    private val WHICH: Set<String> by lazy { set("kaun kon konsa konse kis kin which who کون کونسا کس کن कौन कौनसा किन") }
    private val NOT_COME: Set<String> by lazy { set("nahi nahin nai not haven hasn no نہیں नहीं") }
    private val CAME: Set<String> by lazy { set("aaye aaya aate aata aayi ayay come came visited آئے آیا آتے آتا आए आया आते आता") }
    private val LONG: Set<String> by lazy { set("kai kaafi kafi bohat bohot dinon din mahine mahinon arse arsay hafton long while days weeks months lately recently کئی کافی بہت دنوں مہینوں عرصے कई काफी बहुत दिनों महीनों अरसे") }
    private val LAPSED_LITTLE: Set<String> by lazy { set("se sa si hain hai the a in for t have has dukan par ab tak purane sab mere سے ہیں ہے سا دکان پر اب میرے से हैं है सा दुकान पर अब मेरे") }
    private val PAGES: List<Pair<Set<String>, Hudhud.Ask>> by lazy { listOf(
        set("counter کاؤنٹر काउंटर") to Hudhud.Ask.Help("intro_counter"),
        set("report reports رپورٹ رپورٹس रिपोर्ट") to Hudhud.Ask.Help("screen_sales_report"),
        set("setting settings سیٹنگ سیٹنگز सेटिंग सेटिंग्स") to Hudhud.Ask.About(Hudhud.AboutTopic.SETTING_ANY)
    ) }
    private val OPENS: Set<String> by lazy { set("kholo khol kholna kahan kidhar open where کھولو کھولیں کہاں کدھر खोलो खोलना कहां कहाँ") }
    private val PAGE_LITTLE: Set<String> by lazy { set("wala wali page screen safha hai hain ka ki ko do dein is are the my mera meri والا پیج صفحہ ہے ہیں کا کی کو دو है हैं का की को दो पेज") }
    private val HIDE: Set<String> by lazy { set("chupaun chupana chupao chhupaun chhupana chhupao hide چھپاؤں چھپانا چھپائیں छुपाऊं छुपाना छिपाऊं") }
    private val BALANCE: Set<String> by lazy { set("balance hisab hisaab raqam paise بیلنس حساب رقم बैलेंस हिसाब") }
    private val SECOND: Set<String> by lazy { set("doosri dusri dosri doosra second another nayi دوسری نئی दूसरी नई") }
    private val ADD: Set<String> by lazy { set("add banaun banana kholni karun شامل بناؤں जोड़ूं बनाऊं") }
}
