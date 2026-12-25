package com.innovation313.roshankhata.data

/**
 * One plain word that names what is asked (24 Dec 2026, BC-3881; the held-out classes BC-1116 to BC-1131). The learnt sense was taught few
 * sentences outside Urdu, so "biaya bulan ini berapa" was the profit, "مخارج" the sale, "faktur pembelian" the shop's own invoices and "متى نتوقع السداد
 * من ..." the last payment. Where a sentence holds the word of exactly one matter and the reading is of another, the matter said is answered, over the same
 * days and of the same man. It never opens a name the reading did not have, and a sentence with the words of two matters is left as it was read.
 */
object HudhudMeantWord {
    private fun set(s: String): Set<String> = s.split(' ', '\n').filter { it.isNotBlank() }.map { VoiceQuestion.normalise(it) }.toSet()

    private enum class M { EXPENSE, PROFIT, SALE }
    private val EXPENSE by lazy { set("مخارج هزینه هزینه‌ها biaya pengeluaran ongkos مصاريف المصاريف مصروفات المصروفات نفقات kharcha kharche kharchay خرچہ خرچے اخراجات खर्च खर्चा खर्चे expense expenses খরচ خرچ") }
    private val PROFIT by lazy { set("untung untungnya keuntungan laba labanya ربح أرباح الربح ربحنا سود munafa nafa منافع نفع मुनाफा मुनाफ़ा profit লাভ মুনাফা نفعو") }
    private val SALE by lazy { set("penjualan jual terjual laku omset مبيعات المبيعات بعنا فروش فروختیم sale sales bikri biki فروخت بکری बिक्री विक्री विक्रय বিক্রি وڪرو") }

    /** What is LEFT once the expenses are out ("kharcha nikal kar kitna bacha") names the expense and asks the profit. */
    private val LEFT by lazy { set("bacha bachi bache bachay bachta bachti bachat nikal nikaal kaat hata after minus net left saving deducting بچا بچی بچت بچتا بچتی نکال کاٹ बचा बची बचत बचता निकाल काट " +
        "sisa bersih setelah dikurangi صافي الصافي بعد يتبقى باقي خالص پس کسر مانده بچيو بچت ڪڍي বাকি বাদ পর থাকে") }

    private val CUSTOMERS by lazy { set("customer customers client clients gahak gahakon grahak گاہک گاہکوں ग्राहक ग्राहकों العملاء الزبائن زبائن عملاء مشتری مشتری‌ها مشتریان pelanggan ক্রেতা গ্রাহক گراهڪ گراهڪن") }
    private val SETTLED by lazy { set("settle settled repay repaid chukaya chukaye chukayi chukai چکایا چکائے चुकाया चुकाए चुकता سدد سددوا سددها سداد دفع دفعوا membayar bayar melunasi پرداخت دادند") }
    private val COLLECTING by lazy { set("penagihan tertagih ditagih التحصيل تحصيل وصولی wasooli वसूली") }

    private val HOW_MANY by lazy { set("how many much number count kitna kitni kitne کتنا کتنی کتنے कितना कितनी कितने كم عدد چند چقدر berapa jumlah কত কয় কয়টা ڪيترا ڪيتريون ڪيترو") }
    private val RECEIPTS by lazy { set("receipt receipts parchi parchiyan raseed raseeden rasid rasiden رسید رسیدیں رسیدوں پرچی پرچیاں रसीद रसीदें पर्ची पर्चियां पर्चियाँ إيصال إيصالات وصل وصولات struk nota রসিদ") }
    private val CUT by lazy { set("cut issued made kati kaati katin katein kaatin bani banin baneen کٹی کٹیں کاٹی کاٹیں بنی بنیں कटी कटीं काटी काटीं बनी बनीं صدر أصدرنا صدرت بيع البيع صادر فروش penjualan keluar") }

    private val INVOICES by lazy { set("bill bills invoice invoices فواتير فاتورة الفواتير فاکتور فاکتورها فاکتورهای faktur بل बिल বিল") }
    private val PURCHASE by lazy { set("purchase purchases pembelian الشراء شراء المشتريات مشتريات خرید kharidari khareedari خریداری खरीद खरीदारी ক্রয়") }

    private val GOODS by lazy { set("goods barang barangnya البضاعة بضاعة البضائع بضائع کالا کالایی جنس maal مال माल মাল") }
    private val ARRIVED by lazy { set("delivered arrived dikirim terkirim tiba masuk datang وصلت وصل وصلنا رسید رسیده آمد") }
    private val RETURNED by lazy { set("retur dikembalikan kembali returned مرتجع مرتجعات برگشتی waapis wapas واپس वापस") }

    private val WHEN by lazy { set("when kab کب कब متى کی kapan কবে ڪڏهن") }
    private val EXPECT by lazy { set("expect expected umeed امید उम्मीद نتوقع أتوقع متوقع المتوقع سيدفع سيسدد يدفع akan diharapkan می‌دهد خواهد") }

    /** What is still to come is in the word itself: "we are waiting for". */
    private val AWAITED by lazy { set("ننتظر أنتظر انتظر menunggu منتظر") }

    private val WHICH by lazy { set("which what kaun kon konsi kis کون کس कौन किस mana أي") }
    private val ENTRY by lazy { set("entry entries انٹری انٹریاں एंट्री एंट्रियाँ entri قيد القيود") }
    private val DONE_TO by lazy { set("gaya gayi gaye hua hui hue گیا گئی گئے ہوا ہوئی गया गई गए हुआ हुई was were got diubah تم") }
    private val HOW by lazy { set("how kaise kese kesay کیسے कैसे bagaimana كيف") }

    private val SECRET by lazy { set("private secret confidential safe raaz khufia mehfooz mahfooz راز خفیہ محفوظ गुप्त सुरक्षित राज़ سرية سري آمنة محمية محرمانه امن rahasia aman গোপন নিরাপদ") }
    private val INFO by lazy { set("information info data details maloomat malumat معلومات اطلاعات ڊيٽا ڈیٹا जानकारी डेटा بيانات بياناتي informasi তথ্য") }
    private val MINE by lazy { set("my our mera meri mere hamara hamari میرا میری میرے ہماری ہمارا मेरी मेरा मेरे हमारी متجري محلي دكاني بياناتي معلوماتي من ما saya kami toko আমার") }

    private val CALL_ME by lazy { set("تناديني تسميني") }
    private val CALL by lazy { set("panggil memanggil bulate bulatay بلاتے बुलाते صدا میگی می‌گی میگویی call") }
    private val ME by lazy { set("me aku saya mujhe مجھے मुझे منو مرا من") }
    private val WHAT by lazy { set("what apa siapa kya kis kaise کیا کس کیسے क्या किस कैसे چی چه ماذا بماذا") }

    private val CAN_GIVE by lazy { set("سگهجي سگهون سگهان سگهو ڏيان ڏيون ڏيو") }
    private val CREDIT by lazy { set("اڌار") }

    private val TODAY_AR by lazy { set("النهارده النهاردة") }
    private val WHAT_AR by lazy { set("ايه إيه كام") }

    private fun unwrap(a: Hudhud.Ask): Hudhud.Ask = when (a) { is Hudhud.Ask.Guessed -> unwrap(a.ask); is Hudhud.Ask.Now -> unwrap(a.ask); else -> a }

    private fun matterOf(a: Hudhud.Ask): M? = when (a) {
        is Hudhud.Ask.Period -> if (a.measure == Hudhud.Measure.SALES) M.SALE else if (a.measure == Hudhud.Measure.PROFIT) M.PROFIT else null
        is Hudhud.Ask.Figure -> when (a.kind) { VoiceQuestion.Kind.SALES_TODAY, VoiceQuestion.Kind.SALES_MONTH -> M.SALE; VoiceQuestion.Kind.PROFIT_MONTH -> M.PROFIT; else -> null }
        is Hudhud.Ask.Cashbook -> M.EXPENSE
        else -> null
    }

    /** What [w] (the words of [said]) asks by its own word, when [read] is of another matter; null when it stands. */
    fun of(said: String, w: List<String>, read: Hudhud.Ask): Hudhud.Ask? {
        if (w.size !in 2..12 || w.any { x -> x.any { it.isDigit() } }) return null
        val a = unwrap(read)
        fun on(s: Set<String>) = w.any { it in s }
        val days = VoiceQuestion.windowOf(said)
        val people = HudhudDialogue.peopleOf(a).orEmpty()
        val lost = a == Hudhud.Ask.Unknown || a == Hudhud.Ask.Abilities || a is Hudhud.Ask.Shop || a is Hudhud.Ask.Chat && a.talk == Hudhud.Talk.WHO_ARE_YOU

        if (w.size == 2 && w[0] in TODAY_AR && w[1] in WHAT_AR) return Hudhud.Ask.Clock.takeIf { a != it }
        if (lost && (on(CALL_ME) || on(CALL) && on(ME) && on(WHAT))) return Hudhud.Ask.About(Hudhud.AboutTopic.OWNER_NAME)
        if (lost && on(SECRET) && on(INFO) && on(MINE)) return Hudhud.Ask.About(Hudhud.AboutTopic.PRIVACY)
        // "Kal kis entry ko edit kiya gaya" (BC-1124): which one was changed on a day, not how one is changed.
        if (a == Hudhud.Ask.About(Hudhud.AboutTopic.ENTRY_CHANGE) && days != null && on(WHICH) && on(ENTRY) && on(DONE_TO) && !on(HOW)) return Hudhud.Ask.Activity(days)
        if (people.isNotEmpty()) return when {
            a is Hudhud.Ask.Person && a.facet == Hudhud.Facet.LAST_PAYMENT && (on(WHEN) && on(EXPECT) || on(AWAITED)) -> Hudhud.Ask.WhenPays(people)
            a is Hudhud.Ask.Parties && on(CAN_GIVE) && on(CREDIT) && on(HOW_MANY) -> Hudhud.Ask.Limit(Hudhud.LimitAsk.ROOM, people)
            else -> null
        }
        if (a is Hudhud.Ask.Count && (a.thing == Hudhud.Thing.INVOICES || a.thing == Hudhud.Thing.TICKETS) && on(INVOICES) && on(PURCHASE)) return Hudhud.Ask.Count(Hudhud.Thing.BILLS, days)
        val matter = matterOf(a)
        if (on(RECEIPTS) && on(CUT) && on(HOW_MANY) && (matter == M.SALE || a is Hudhud.Ask.Goods)) return Hudhud.Ask.Count(Hudhud.Thing.TICKETS, days)
        if (on(GOODS) && on(ARRIVED) && !on(RETURNED) && (a is Hudhud.Ask.Returns || a is Hudhud.Ask.Today)) return Hudhud.Ask.Deliveries(days)
        val named = listOfNotNull(M.EXPENSE.takeIf { on(EXPENSE) }, M.PROFIT.takeIf { on(PROFIT) }, M.SALE.takeIf { on(SALE) })
        if (named.isEmpty() && days != null && (on(COLLECTING) || on(CUSTOMERS) && on(SETTLED)) &&
            (matter != null || a == Hudhud.Ask.Figure(VoiceQuestion.Kind.TO_GET) || a is Hudhud.Ask.Count && a.thing == Hudhud.Thing.CUSTOMERS)) return Hudhud.Ask.Collected(days)
        val one = named.singleOrNull() ?: return null
        if (matter == null || matter == one || a is Hudhud.Ask.Cashbook) return null
        // The days a reading told by itself ("sales today") when the sentence's own are not read.
        val over = days ?: when (a) {
            is Hudhud.Ask.Period -> a.window
            Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_TODAY) -> VoiceQuestion.Window.TODAY
            else -> VoiceQuestion.Window.THIS_MONTH
        }
        return when (one) {
            M.EXPENSE -> if (on(LEFT)) null else Hudhud.Ask.Cashbook(over)
            M.PROFIT -> Hudhud.Ask.Period(Hudhud.Measure.PROFIT, over)
            M.SALE -> Hudhud.Ask.Period(Hudhud.Measure.SALES, over)
        }
    }
}
