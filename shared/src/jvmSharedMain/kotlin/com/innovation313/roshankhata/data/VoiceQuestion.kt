package com.innovation313.roshankhata.data

import java.text.Normalizer
import java.util.Locale

/**
 * Eight fixed questions the owner can ask by voice, recognised from words in
 * all nine of the app's languages — and in the script the phone's recogniser
 * actually writes, which for spoken Urdu is often Urdu letters and sometimes
 * Hindi ones.
 *
 * Deliberately not a chat model: the app's promise is that the ledger stays on
 * the phone, and a fixed list can be tested. Every answer only READS; and the
 * screen always says what it understood, so a misheard question shows as the
 * wrong question, never as a wrong figure for the right one.
 */
object VoiceQuestion {

    enum class Kind { PROFIT_MONTH, EXPIRING, NOT_PAID, WHO_OWES_MOST, WHO_OWES_LEAST, SALES_TODAY, SALES_MONTH, TO_GIVE, TO_GET }

    /**
     * The span of days a figure is asked for (12 Nov 2026, Hudhud): "kal ki sale", "pichle mahine ka munafa". The eight
     * questions keep their own day and month; a window said with them asks for that span instead ([windowOf]).
     *
     * The last four (15 Nov 2026) are the long spans: the six months up to today, the calendar year so far, the year
     * before it and the whole book. Only a sum can be read over a span that long — the rows of a year would be a
     * query the phone answers 2 MB at a time (lesson 70) — so a question that lists rows is offered the short spans
     * instead ([Hudhud.keepWithinReach]).
     */
    enum class Window {
        TODAY, YESTERDAY, THIS_WEEK, LAST_WEEK, THIS_MONTH, LAST_MONTH, LAST_6_MONTHS, THIS_YEAR, LAST_YEAR, ALL_TIME;

        /** A span of months or more. */
        val isLong: Boolean get() = this == LAST_6_MONTHS || this == THIS_YEAR || this == LAST_YEAR || this == ALL_TIME
    }

    private val PROFIT = listOf("munafa", "munafah", "profit", "laba", "untung", "منافع", "نفعو", "ربح", "ربحت", "ربحنا", "أرباح", "ارباح",
        "سود", "मुनाफ़ा", "मुनाफा", "लाभ", "লাভ", "মুনাফা",
        // 12 Nov 2026 (Hudhud): "is mahine kitna faida hua", as most owners say it.
        "faida", "fayda", "faaida", "فائدہ", "फायदा",
        // 16 Dec 2026 (BC-1354): Sindhi's "فائدو" (and its plural and oblique), as "faida".
        "فائدو", "فائدا", "فائدي",
        // 16 Nov 2026 (audit T32): the oblique of munafa, as "is mahine ke munafe ka farq" says it.
        "munafe", "munafay", "munafey", "मुनाफे")
    private val EXPIRING = listOf("expire", "expiry", "mudat", "kedaluwarsa", "kadaluarsa", "ایکسپائر", "میعاد", "مدت",
        "انقضا", "انتهاء", "صلاحيت", "एक्सपायर", "मियाद", "মেয়াদ", "এক্সপায়ার",
        // 12 Nov 2026 (Hudhud): the app's own chip words, so a chip typed as it reads is understood.
        "expiring", "expired", "ختم ٿيندڙ",
        // 19 Dec 2026 (BC-1122): the date running out said as the date and "finish" together, in each script.
        "tareekh khatam", "tarikh khatam", "tareekh khatm", "date khatam", "تاریخ ختم", "तारीख खत्म", "तारीख समाप्त", "তারিখ শেষ",
        "تاریخ تمام", "تاریخش تمام", "تاریخش تموم", "تاریخ تموم", "تاریخ مصرف", "تاريخ الانتهاء", "تاريخ الصلاحية", "tanggal habis")
    private val NOT_PAID = listOf("nahi diya", "nahin diya", "paisa nahi", "not paid", "hasn't paid", "havent paid", "belum bayar",
        // 13 Nov 2026 (Hudhud Brain v2): "kaun nahi de raha", the present and the plural.
        "nahi diye", "nahin diye", "nahi de raha", "nahi de rahe", "nahi de rahi", "nahi deta", "nahi dete",
        "belum membayar", "نہیں دیا", "نہیں دیے", "نہیں دئیے", "ادا نہیں", "نه ڏنو", "نه ڏنا", "لم يدفع", "لم يدفعوا", "لم يسدد", "لم يسددوا", "پرداخت نکرده",
        "नहीं दिया", "नहीं दिए", "দেয়নি", "দেননি", "পরিশোধ করেনি",
        // 16 Nov 2026 (audit T10, wrong side): "paise na dene wale kaun hain" are the ones who do not pay, not the shop's debt.
        "na dene wale", "na dene wala", "na dene waale", "nahi dene wale", "nahi dene wala", "نہ دینے والے", "न देने वाले")
    private val MOST = listOf("sab se zyada", "sabse zyada", "sab se ziada", "most", "highest", "biggest", "terbanyak", "paling",
        "terbesar",
        "سب سے زیادہ", "سڀ کان وڌيڪ", "الأكثر", "أكثر", "اكثر", "بیشترین", "सबसे ज़्यादा", "सबसे ज्यादा",
        "সবচেয়ে বেশি",
        // 24 Nov 2026 (BC-256): Arabic "biggest" and "highest" ("من يدين لي بأكبر مبلغ": the one who owes me the biggest sum; "بأكبر" is "with
        // biggest": the joined "ب" is taken by isWord).
        "أكبر", "اكبر", "الأكبر", "أعلى", "اعلى", "الأعلى")
    // The other end of "most" (14 Nov 2026, the owner's check log: "jisne mere sabse kam paise dene hain" was answered with
    // the shop's total to give). Two spellings of Sindhi's "less" (ھ and ه) and Persian's with and without the half-space.
    private val LEAST = listOf("sab se kam", "sabse kam", "least", "lowest", "smallest", "fewest", "terkecil", "terendah",
        "paling sedikit", "paling kecil", "minimum", "sab se chhota", "sabse chhota", "sab se chota", "sabse chota",
        "سب سے چھوٹا", "सबसे छोटा", "सबसे छोटी", "সবচেয়ে ছোট", "সবচেয়ে কম", "سڀ کان ننڍو", "الأصغر", "أصغر", "أدنى", "الاقل", "کوچک‌ترین", "کوچکترین",
        "کمتر",
        "سب سے کم", "سڀ کان گھٽ", "سڀ کان گهٽ", "الأقل", "أقل", "اقل", "کمترین", "کم‌ترین", "सबसे कम", "সবচেয়ে কম")
    /**
     * What a debt is called when the question asks for the smallest (15 Nov 2026): the balance, the debtor, Indonesian's "-nya".
     * Only beside a [LEAST] word, never alone: "balance" by itself is no debt question.
     */
    private val LEAST_DEBT = listOf("balance", "balances", "debtor", "debtors", "bakaya", "baqaya", "hisaab", "hisab", "khata", "khate", "utangnya",
        "hutangnya", "piutangnya", "بدهکار", "بدهی", "حساب", "کھاتہ", "کھاتے", "खाता", "हिसाब", "হিসাব", "رصيد", "رصيده")
    private val DEBT = listOf("baqaya", "bakaya", "udhar", "udhaar", "qarz", "owe", "owes", "due", "utang", "piutang",
        "بقایا", "ادھار", "قرض", "اڌار", "دين", "ديون", "طلب", "बकाया", "उधार", "क़र्ज़", "कर्ज", "বাকি", "ধার", "পাওনা",
        // 12 Nov 2026 (Hudhud): "Ali ka kitna baqi hai"; "dues", once the words count only whole.
        "baqi", "baaqi", "baki", "baaki", "باقی", "बाकी", "dues",
        // 15 Nov 2026 (review O): Farsi's "they are in debt" (the plural of بدهکار, which alone is the shop's own debt).
        "بدهکارند")
    private val SALES = listOf("bikri", "bechi", "becha", "bechay", "farokht", "sale", "sales", "sold", "penjualan", "jualan",
        "terjual", "بکری", "فروخت", "بیچا", "بیچی", "وڪرو", "وڪري", "مبيعات", "بيع", "فروش", "बिक्री", "बेचा", "बेची",
        "বিক্রি", "বিক্রয়", "সেল",
        // 12 Nov 2026 (Hudhud): "aaj kitna bika", "how much did I sell".
        "sell", "selling", "bika", "biki", "bikay", "بکا", "بکی", "बिका", "बिकी",
        // 13 Nov 2026 (Hudhud's chips): Sindhi's "got sold", Arabic's "what was sold".
        "وڪاميو", "وڪاميا", "مباع",
        // 15 Nov 2026 (review O): Arabic "I sold", "we sold" — which the name search had folded into a customer called Butt.
        "بعت", "بعنا",
        // 25 Nov 2026 (H4): Farsi "I sold", "we sold".
        "فروختم", "فروختیم",
        // The English word as Urdu and Hindi write it ("آج کی ٹوٹل سیلز" was what the shop is owed).
        "سیل", "سیلز", "सेल", "सेल्स")
    private val TODAY = listOf("aaj", "today", "hari ini", "آج", "اڄ", "اليوم", "امروز", "आज", "আজ",
        // 15 Nov 2026 (review O): "aaj" as it is typed fast ("aj ki sel", "aj ka munafa").
        "aj", "ajj",
        // 25 Nov 2026 (H4): "since the morning (until now)" is the day so far.
        "از صبح", "subah se", "since morning", "since the morning")

    // The windows' words (12 Nov 2026). Urdu writes "kal" (yesterday) and "kul" (total) alike, so in its own script
    // yesterday is only "کل کی/کا/کے" or "گزشتہ روز"; Hindi, Sindhi and the rest have a word of their own. Indonesian
    // "kemarin" is yesterday alone and "last" beside "bulan" or "minggu".
    private val YESTERDAY = listOf("kal", "yesterday", "guzishta roz", "pichle din", "کل کی", "کل کا", "کل کے", "گزشتہ روز",
        "گذشتہ روز", "कल", "গতকাল", "ڪالهه", "أمس", "امس", "البارحة", "دیروز", "kemarin")
    private val WEEK = listOf("hafta", "hafte", "haftay", "week", "ہفتہ", "ہفتے", "हफ्ता", "हफ्ते", "सप्ताह", "هفتو", "هفتي",
        "أسبوع", "اسبوع", "هفته", "সপ্তাহ", "minggu", "pekan")
    private val MONTH = listOf("mahina", "mahine", "mahinay", "maheena", "maheene", "maheenay", "mahiney", "maheeney", "month", "مہینہ", "مہینے", "ماہ",
        "महीना", "महीने", "माह", "مهينو", "مهيني", "مهينا", "شهر", "ماه", "মাস", "bulan")
    private val LAST = listOf("pichle", "pichhle", "pichlay", "pichhlay", "pichla", "pichhla", "guzishta", "guzashta",
        "last", "previous", "پچھلے", "پچھلا", "پچھلی", "گزشتہ", "گذشتہ", "पिछले", "पिछला", "पिछली", "गत", "গত", "আগের",
        "پوئين", "گذريل", "الماضي", "الماضية", "السابق", "الفائت", "گذشته", "قبل", "پیش", "lalu", "kemarin", "sebelumnya",
        "terakhir")

    // The long spans' words (15 Nov 2026). "Saal" is a year in Urdu, Hindi, Sindhi and Persian alike. Arabic's "عام" is also
    // "general" (lesson 92: one spelling, two words in two languages), so it is only ever said inside a phrase. A year is
    // the calendar year, January to December, as the shop's books are kept.
    private val YEAR = listOf("saal", "baras", "year", "tahun", "سال", "سنہ", "سنة", "سنوات", "سنين", "साल", "वर्ष", "বছর")
    private val THIS_YEAR = listOf("امسال", "هذا العام", "العام الحالي")
    private val LAST_YEAR = listOf("parsaal", "paarsaal", "پارسال", "العام الماضي", "العام الفائت", "العام السابق")
    // Half a year is the six months up to today, said another way.
    private val HALF_YEAR = listOf("half year", "aadha saal", "aadhe saal", "adha saal", "nisf saal", "نصف سال", "آدھا سال",
        "آدھے سال", "आधा साल", "आधे साल", "نصف سنة", "نصف عام", "نیم سال", "نیمسال", "ششماهه", "setengah tahun",
        "অর্ধ বছর", "অর্ধেক বছর", "اڌ سال")
    // Parts of the day (15 Nov 2026, the everyday review): "subah se ab tak kitna bika", "shaam tak ki sale", "how much did we sell this
    // morning". The book keeps the day, not the hour, so each is TODAY's figure — told as exact only when it runs up to now ("since
    // morning"), otherwise as a guess ([partOfDay]). "Sham" is left out: it is a man's name too. "Raat" beside "kal" stays yesterday's.
    private val PARTS = listOf("subah", "subha", "savere", "sawere", "shaam", "dopahar", "dupahar", "dophar", "raat", "morning", "afternoon",
        "evening", "noon", "tonight", "صبح", "شام", "دوپہر", "رات", "सुबह", "सवेरे", "शाम", "दोपहर", "रात", "সকাল", "সকালে", "বিকাল", "বিকেল",
        "সন্ধ্যা", "দুপুর", "রাত", "الصباح", "صباح", "صباحا", "المساء", "مساء", "الظهر", "العصر", "الليلة", "منجهند", "pagi", "siang", "sore", "malam")
    /** "Since", "from", "up to now": a part of the day that runs to the present. */
    private val SINCE = listOf("se", "since", "from", "dari", "sejak", "منذ", "از", "سے", "से", "থেকে", "کان", "ab tak", "so far", "till now",
        "اب تک", "अब तक", "এখন পর্যন্ত", "حتى الآن", "تا حالا", "تا الان", "sampai sekarang", "تائين", "هينئر")

    /**
     * A part of the day named in [heard], or null (15 Nov 2026). [Part.toNow] says it runs up to the present ("subah se ab tak",
     * "since morning"): that is today's figure exactly. Otherwise ("this morning", "shaam tak") today's figure is a superset: the
     * book has no hour, and Hudhud tells it as a guess.
     */
    class Part(val toNow: Boolean)

    private val UP_TO_NOW = listOf("ab tak", "so far", "till now", "until now", "اب تک", "अब तक", "এখন পর্যন্ত", "حتى الآن", "تا حالا", "تا الان",
        "sampai sekarang", "هينئر تائين")
    /** "Until" a time of day (not the present): "shaam tak", "till noon". */
    private val UNTIL = listOf("tak", "تک", "तक", "until", "till", "حتى", "تا", "sampai", "تائين")

    /** A greeting names a part of the day without asking about it ("good morning", "صباح الخير", "selamat pagi"). */
    private val DAY_GREETINGS = listOf("good morning", "good afternoon", "good evening", "good night", "subah bakhair", "suprabhat",
        "shubh prabhat", "shubh sandhya", "صباح الخير", "مساء الخير", "صبح بخیر", "عصر بخیر", "شب بخیر", "صبح بخير", "شام بخیر", "सुप्रभात", "शुभ संध्या",
        "শুভ সকাল", "শুভ সন্ধ্যা", "selamat pagi", "selamat siang", "selamat sore", "selamat malam", "صبح بخير", "ڀلي صبح")

    private fun withoutGreeting(t: String): String = DAY_GREETINGS.fold(" $t ") { acc, g -> acc.replace(" ${normalise(g)} ", " ") }.trim()

    fun partOfDay(heard: String): Part? {
        val t = withoutGreeting(normalise(heard))
        if (!saysAny(t, PARTS)) return null
        if (saysAny(t, YESTERDAY) || saysAny(t, WEEK) || saysAny(t, MONTH) || saysAny(t, YEAR)) return null
        // "Since the morning" (a since-word) or "until now" runs to the present; "until the evening" does not.
        val toNow = saysAny(t, UP_TO_NOW) || (saysAny(t, SINCE) && !saysAny(t, UNTIL))
        return Part(toNow)
    }

    // An event or a festival as a span (15 Nov 2026): the book keeps days, not the Ramzan, so it is none of the spans he tells. Said
    // only with the word that frames a span ("Ramzan mein", "Eid se pehle", "since Eid"): "Ramzan" is a man's name too.
    private val EVENTS = listOf("ramzan", "ramadan", "ramazan", "رمضان", "रमज़ान", "रमजान", "রমজান", "eid", "عید", "عيد", "ईद", "ঈদ", "muharram",
        "محرم", "diwali", "دیوالی", "दिवाली", "holi", "christmas", "کرسمس", "baisakhi", "شب برات", "shab e barat", "ramadhan", "lebaran", "idul fitri")
    private val EVENT_FRAME = listOf("mein", "me", "ke dauran", "ke baad", "se pehle", "se pahle", "se baad", "ke din", "during", "before", "after",
        "since", "میں", "کے دوران", "کے بعد", "سے پہلے", "में", "के दौरान", "के बाद", "से पहले", "আগে", "পরে", "خلال", "قبل", "بعد", "في",
        "قبل از", "بعد از", "در", "sebelum", "setelah", "sesudah", "saat", "selama", "ڪري", "کان اڳ", "کان پوءِ")
    private val WEEKDAYS = listOf("jumma", "jumme", "jume", "jummah", "juma", "friday", "somwar", "itwar", "monday", "sunday", "جمعہ", "جمعے", "इतवार",
        "جمعه", "الجمعة")

    // A festival framed as a span by the words beside it (17 Nov 2026, L004: "Eid se ab tak ki sale" was the whole book, "Eid par kitni
    // sale hui" and "Christmas ki sale" this month's figure). Side by side only, so "Eid Muhammad se ab tak kitna mila" stays a man
    // called Eid; "Ramzan" and "Muharram" are left to the frames above ("Ramzan se ab tak kitna mila" asks a man called Ramzan).
    private val EID = listOf("eid", "عید", "ईद", "ঈদ")
    private val FESTIVALS = listOf("christmas", "کرسمس", "क्रिसमस", "diwali", "دیوالی", "दिवाली", "दीवाली", "holi", "होली", "lebaran",
        "idul fitri", "idul adha", "chand raat", "chaand raat", "چاند رات", "bakra eid", "bakri eid", "bakrid", "बकरीद", "eid ul fitr",
        "eid ul adha", "eid ul azha", "عید الفطر", "عید الاضحی", "عید الاضحیٰ")
    private val SPAN_AFTER = listOf("se ab tak", "se abhi tak", "se aaj tak", "se lekar", "tak", "par", "pe", "ke mauqe par", "ke moqe par",
        "ke mauke par", "سے اب تک", "سے ابھی تک", "سے آج تک", "تک", "پر", "کے موقع پر", "से अब तक", "से अभी तक", "से आज तक", "तक", "पर",
        "पे", "के मौके पर", "থেকে")
    private val FESTIVAL_AFTER = SPAN_AFTER + listOf("ki", "ka", "کی", "کا", "की", "का")
    private val SPAN_BEFORE = listOf("on", "since", "till", "until", "from", "منذ", "از", "sejak", "sampai", "hingga")

    /** Whether [t] (normalised) holds a festival with a span's word right beside it ([EID], [FESTIVALS]). */
    internal fun framedEvent(t: String): Boolean {
        val toks = t.split(' ')
        val before = SPAN_BEFORE.map { normalise(it) }.toSet()
        fun runAt(i: Int, phrase: List<String>) = i + phrase.size <= toks.size && phrase.indices.all { toks[i + it] == phrase[it] }
        fun framed(events: List<String>, after: List<String>): Boolean {
            val afters = after.map { normalise(it).split(' ') }
            for (e in events) {
                val ev = normalise(e).split(' ')
                for (i in 0..toks.size - ev.size) {
                    if (!runAt(i, ev)) continue
                    if (i > 0 && toks[i - 1] in before) return true
                    if (afters.any { runAt(i + ev.size, it) }) return true
                }
            }
            return false
        }
        return framed(EID, SPAN_AFTER) || framed(FESTIVALS, FESTIVAL_AFTER)
    }

    private fun isEventSpan(t: String): Boolean {
        if (framedEvent(t)) return true
        if (saysAny(t, EVENTS) && saysAny(t, EVENT_FRAME)) return true
        // "Pichle jumme se ab tak": since a weekday, which is none of the spans.
        return saysAny(t, WEEKDAYS) && saysAny(t, LAST) && saysAny(t, SINCE)
    }

    // The whole book. The first group means it wherever it stands: "aaj tak" is "until today", and the TODAY word inside it
    // does not make the question today's. The second group means it only when no other span is said, because "aaj ab tak"
    // is today so far and "is saal ab tak" this year so far. "So far" and "to date" are left out on purpose: said alone
    // they are as often today as the whole book.
    private val EVER = listOf("aaj tak", "ajj tak", "shuru se", "shuruat se", "pehle din se", "start se", "since the beginning",
        "since the start", "from the beginning", "from the start", "since day one", "all time", "of all time", "ever since",
        "آج تک", "شروع سے", "شروعات سے", "پہلے دن سے", "ابتدا سے", "आज तक", "शुरू से", "शुरुआत से", "पहले दिन से",
        "আজ পর্যন্ত", "শুরু থেকে", "প্রথম দিন থেকে", "حتى اليوم", "منذ البداية", "منذ البدء", "من البداية", "منذ اليوم الأول",
        "تا امروز", "از ابتدا", "از آغاز", "از شروع", "از روز اول", "از اول تا حالا", "اڄ تائين", "شروع کان", "شروعات کان", "شروعات سے", "پهرين ڏينهن کان",
        "sampai hari ini", "hingga hari ini", "sejak awal", "dari awal", "sejak hari pertama")
    private val EVER_SO_FAR = listOf("ab tak", "abtak", "abhi tak", "till now", "until now", "up to now", "so far", "to date",
        "till date", "up till now", "اب تک", "ابھی تک",
        "अब तक", "अभी तक", "এখন পর্যন্ত", "حتى الآن", "تا الان", "تا کنون", "تا حالا", "هينئر تائين", "sampai sekarang",
        "hingga sekarang", "selama ini")

    // A count of days, weeks, months or years ("6 mahine", "pichle 3 din", "last 2 weeks") is a span of its own that no window
    // is, except six months. These are the words that name a unit when a count stands before them, with the plurals and the
    // oblique forms the windows' own lists leave out. Said alone ("is mahine") they count nothing, and they are not in [ALL],
    // so no customer loses a word of his name to them.
    // "roz" and "रोज़" (BC-829): "2 roz pehle" is two days ago, as Urdu's "روز" already was; a count is needed before it.
    private val UNIT_DAY = listOf("din", "dino", "dinon", "days", "day", "hari", "دن", "دنوں", "روز", "roz", "रोज़", "दिन", "दिनों", "দিন",
        "يوم", "ايام", "أيام", "يوما", "ڏينهن")
    private val UNIT_WEEK = WEEK + listOf("hafton", "ہفتوں", "हफ्तों", "أسابيع", "اسابيع", "هفتن")
    private val UNIT_MONTH = MONTH + listOf("mahinon", "mahino", "مہینوں", "महीनों", "أشهر", "اشهر", "شهور", "مهينن")
    private val UNIT_YEAR = YEAR + listOf("salon", "saalon", "سالوں", "برسوں", "सालों", "वर्षों", "سالن")
    /** Arabic's dual says the count in the unit itself: "two months", "two weeks", "two days", "two years". */
    private val DUALS: Map<String, SpanUnit> by lazy {
        mapOf(
            "شهرين" to SpanUnit.MONTH, "شهران" to SpanUnit.MONTH, "أسبوعين" to SpanUnit.WEEK, "أسبوعان" to SpanUnit.WEEK,
            "يومين" to SpanUnit.DAY, "يومان" to SpanUnit.DAY, "سنتين" to SpanUnit.YEAR, "سنتان" to SpanUnit.YEAR,
            "عامين" to SpanUnit.YEAR, "عامان" to SpanUnit.YEAR
        ).mapKeys { normalise(it.key) }
    }
    // The count words beyond the ones voice entry already reads ([VoiceEntry.countWord]): a figure written as a word is a count
    // here whatever it is, and six is six in every language below. Written out for 1 to 12 and 30 only: a count said any other
    // way as a word is left to its digits, and a shop that says "26 months" in words is not read as six.
    private val COUNT_WORDS: Map<String, Double> by lazy {
        val table = listOf(
            1.0 to listOf("hek", "هڪ", "এক", "एक", "satu"),
            2.0 to listOf("দুই", "দু", "ٻه", "dua"),
            3.0 to listOf("ٽي", "ثلاثة", "ثلاث", "तीन", "তিন", "tiga"),
            4.0 to listOf("أربعة", "أربع", "empat", "चार", "চার"),
            5.0 to listOf("पांच", "পাঁচ", "خمسة", "خمس", "lima"),
            6.0 to listOf("chhe", "chhay", "chhai", "chhey", "chhah", "cheh", "six", "شش", "ستة", "ست", "ڇهه", "ڇه", "छह", "छः",
                "छे", "ছয়", "enam"),
            7.0 to listOf("सात", "সাত", "سبعة", "سبع", "هفت", "tujuh"),
            8.0 to listOf("आठ", "আট", "ثمانية", "ثمان", "هشت", "اٺ", "delapan"),
            9.0 to listOf("नौ", "নয়", "تسعة", "تسع", "sembilan"),
            10.0 to listOf("दस", "দশ", "عشرة", "عشر", "ڏهه", "sepuluh"),
            11.0 to listOf("gyarah", "گیارہ", "ग्यारह", "এগারো", "یازده", "sebelas"),
            12.0 to listOf("barah", "بارہ", "बारह", "বারো", "دوازده"),
            30.0 to listOf("tees", "تیس", "तीस", "ত্রিশ", "ثلاثون", "ثلاثين")
        )
        val out = HashMap<String, Double>()
        for ((n, words) in table) for (w in words) out[normalise(w)] = n
        out
    }
    // Which way a count is said. "6 mahine pehle" is six months AGO and "pehle 6 mahine" the FIRST six: neither is the six
    // months up to today.
    private val AGO_AFTER: Set<String> by lazy {
        listOf("pehle", "pehlay", "pahle", "ago", "lalu", "پہلے", "पहले", "আগে", "پیش", "اڳ").map { normalise(it) }.toSet()
    }
    private val AGO_BEFORE: Set<String> by lazy { listOf("قبل", "منذ").map { normalise(it) }.toSet() }
    private val FIRST_BEFORE: Set<String> by lazy {
        listOf("pehle", "pehlay", "pahle", "first", "پہلے", "पहले", "প্রথম", "اول", "الاول").map { normalise(it) }.toSet()
    }
    private val FIRST_AFTER: Set<String> by lazy { listOf("pertama", "اول", "الاولی").map { normalise(it) }.toSet() }
    // A span ahead is no span of the book's. "Agle 30 din" (the cash flow) is read before a figure is asked for.
    private val NEXT = listOf("agle", "aglay", "agli", "next", "اگلے", "اگلی", "آئندہ", "अगले", "अगली", "আগামী", "القادمة",
        "القادم", "آینده", "depan", "mendatang")
    // The financial year starts on 1 July in Pakistan and on 1 April in India: a year of ours is January to December, so a
    // question about the other kind is said not to be one we have (never answered with the calendar year's figure).
    private val FISCAL = listOf("fiscal", "financial year", "maali saal", "mali saal", "مالی سال", "مالي سال", "سال مالی",
        "वित्तीय वर्ष", "वित्त वर्ष", "السنة المالية", "العام المالي", "tahun fiskal", "tahun anggaran", "অর্থবছর", "অর্থ বছর")
    // The day before yesterday ("parson" is also the day after tomorrow): a day no window is.
    private val DAY_BEFORE = listOf("parson", "parsoon", "parso", "پرسوں", "परसों", "day before yesterday", "پریروز",
        "اول امس", "পরশু")
    private val TO_GIVE = listOf("dena", "dene", "to give", "i owe", "to pay", "utang saya", "دینا", "دینے", "ڏيڻا", "ڏيڻو",
        "علي دفع", "پرداختنی", "بدهکار", "देना", "देने", "দেনা", "দিতে",
        // 12 Nov 2026 (Hudhud), from the app's own chips: Farsi's debt is what the shop owes ("جمع بدهی"), Arabic's
        // "what is on me", Indonesian's "what must be paid".
        "بدهی", "ما عليّ", "harus dibayar",
        // 15 Nov 2026 (review O, everyday asks): the accountant's word, and "to pay off" said as "ada karna".
        "payable", "payables", "ada karna", "ادا کرنا", "अदा करना",
        // 16 Nov 2026 (audit T11, the held-out set read these the opposite way): Farsi "the money I must give", Hindi's
        // accountant's word for payables.
        "باید بدم", "باید بدهم", "باید بپردازم", "باید بدیم", "باید بدهیم", "باید بپردازیم", "देनदारी",
        // 17 Nov 2026 (the lead's retrain check): the feminine of "dena" ("kis ki raqam deni hai" is whom the shop pays).
        "deni", "دینی", "देनी",
        // 25 Nov 2026 (BC-336, Marhala 1, from Agent B's out-of-fold measure): Arabic's "we / I pay, settle, owe" — "كم باقي ندفع" was the shop's
        // to GET by the bare "باقي", and the sense read "كم باقي علينا ندفع" as to get at 0.9966; only "علينا" held it. Native read.
        "ندفع", "ندفعه", "ندفعها", "ندفعهم", "نسدد", "نسدده", "نسددها", "أدفع", "أدفعه", "أسدد", "أسدده", "ندين",
        // 14 Dec 2026 (BC-941, seed instability): "chukana" is the shop paying off what it owes ("Mujhe kitna chukana hai", "main ne aage kitna
        // chukana hai"); no list held it, so a single learnt shuffle decided the side. Urdu and Hindi script with it.
        "chukana", "chukane", "chukani", "چکانا", "چکانے", "چکانی", "चुकाना", "चुकाने", "चुकानी")
    private val TO_GET = listOf("lena", "lene", "to get",
        // Marhala 1 (25 Nov 2026, BC-322): the feminine of "lena", as "deni" is of "dena" ("Ali se 500 leni hai": he owes the shop).
        "leni", "لینی", "लेनी", "receive", "collect", "piutang", "tagih", "لینا", "لینے", "وٺڻا",
        // 25 Nov 2026 (BC-240, seed safety): Farsi "I must get" ("چقدر باید بگیرم" was a customer's balance under one shuffle).
        "باید بگیرم", "باید بگیریم", "بگیرم",
        "وٺڻو", "لي عند", "طلبکار", "دریافت", "लेना", "लेने", "পাওনা", "পেতে",
        // 12 Nov 2026 (Hudhud), from the app's own chips: Arabic "what is mine", Indonesian "what must be received".
        "ما لي", "harus diterima",
        // 15 Nov 2026 (review O, everyday asks): the accountant's word; "to collect" said as "wusool karna"; Bengali's "I will get";
        // Arabic's "on the customers". Money still to come ("paise kitne aane hain") is HudhudEveryday's: it needs its guards.
        "receivable", "receivables", "wusool karna", "wasool karna", "wasool karne", "wusool karne", "وصول کرنا", "वसूल करना",
        "পাব", "পাবো", "على الزبائن", "على العملاء",
        // 23 Nov 2026 (BC-240): Arabic "what I must receive" ("ما يجب أن أستلمه من العملاء"); only the app's shuffle of the sense read it.
        "أستلمه", "أستلم", "استلمه",
        // 16 Nov 2026 (audit T11): Hindi's receivables; Indonesian "to be billed" (tagih alone was there, not its forms).
        "लेनदारी", "ditagih", "menagih")

    // Made once, before anything below first spells a word.
    // Arabic-script vowel marks, madda and hamza above or below (taken off their letter by [normalise]'s NFD), the
    // tatweel that stretches a word, and the accents Latin letters may carry.
    private val MARKS = Regex("[\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640\\u0300-\\u036F]")
    // Hindi's and Bengali's full stops "।" and "॥" are marks too (9 Dec 2026, BC-891): a sentence ending "... देगा।" kept the mark on its
    // last word, so its future ("-गा") and its "not" were never read, and a promise opened an entry. Arabic's semicolon with them.
    private val PUNCT = Regex("[\\p{Punct}،؟۔!?\u0964\u0965\u061B]")
    private val SPACES = Regex("[\\s\u00A0]+") // a figure pasted from the app carries a no-break space

    /** Each list word as it is spelt for matching, worked out once rather than at every question. */
    private val spelt = java.util.concurrent.ConcurrentHashMap<String, String>()

    /**
     * Lower case, one spelling for letters Urdu, Persian and Arabic write differently. Arabic-script vowel marks go
     * (a recogniser or keyboard may write them, a list never does), the joiners Persian writes inside words are a
     * space, and Bengali's ya, rra and rha are one way however a keyboard writes them (12 Nov 2026, Hudhud: his own
     * spelling until then, now the one both use).
     *
     * Every way a letter can be written is one letter (13 Nov 2026, the owner's screenshot: the phone heard "آپ کا
     * نام" and wrote "اپ کا نام", without the madda, and Hudhud knew only "آپ"). The text is first taken apart into
     * letters and their marks (NFD), and the marks go: آ أ إ are ا, ؤ is و, ئ is ی, ۂ ۀ are ہ, ۓ is ے, क़ is क, é is e —
     * the same for the lists and for whatever a recogniser or a keyboard writes, so no word has to be listed twice.
     */
    internal fun normalise(s: String): String = Normalizer.normalize(s, Normalizer.Form.NFD)
        .replace(MARKS, "").replace('\u200C', ' ').replace('\u200D', ' ')
        .replace("\u09DF", "\u09AF\u09BC").replace("\u09DC", "\u09A1\u09BC").replace("\u09DD", "\u09A2\u09BC")
        .lowercase(Locale.ROOT)
        .replace('ي', 'ی').replace('ى', 'ی').replace('ك', 'ک').replace('ه', 'ہ').replace('ة', 'ہ').replace('\u06D5', 'ہ')
        .replace("\u093C", "") // Devanagari nukta: ज़ and ज are one word to a listener
        .replace('\u0901', '\u0902') // Devanagari chandrabindu and anusvara: हूँ and हूं are one word
        .replace(PUNCT, " ")
        .replace(SPACES, " ").trim()

    /**
     * True when one of [words] is said (12 Nov 2026, Hudhud): a single word as a whole word, or with the small pieces
     * its language joins to a word — Arabic's article and "and/with/for" in front ("الربح", "والمبيعات"), Bengali's
     * endings behind ("আজকের", "বিক্রির"), an English plural — and a phrase as a run of whole words. The letters were
     * looked for anywhere before: "Saleem ka baqaya" asked for the sales, "Ali Wholesale" too, "Kalabagh" the profit.
     */
    internal fun saysAny(text: String, words: List<String>): Boolean {
        val said = text.split(' ')
        // Hindi's "most" written as two words (BC-778, 8 Dec 2026): "सब से कम उधार किस का है" is "सबसे कम …", which every reader's list
        // holds; the recogniser and keyboards write both. Joined here, where the readers look words up, never in [normalise]: the learnt
        // sense reads normalise's text, so its readings do not move.
        val joined = if (" $text ".contains(SAB_SE)) " $text ".replace(SAB_SE, " $SABSE ").trim() else null
        val saidJoined = joined?.split(' ')
        return words.any { w ->
            val k = spelt.getOrPut(w) { normalise(w) }
            if (k.contains(' ')) " $text ".contains(" $k ") || (joined != null && " $joined ".contains(" $k "))
            else said.any { s -> isWord(s, k) } || (saidJoined != null && saidJoined.any { s -> isWord(s, k) })
        }
    }

    /** Hindi "सब से" between spaces (as [normalise] writes it), and the one word every list holds ([saysAny], BC-778). */
    private const val SAB_SE = " \u0938\u092C \u0938\u0947 "
    private const val SABSE = "\u0938\u092C\u0938\u0947"

    /** [s] is the word [k], or [k] with its language's small joined pieces. */
    private fun isWord(s: String, k: String): Boolean {
        if (s == k) return true
        if (s.length <= k.length) return false
        val first = k[0]
        return when {
            first in '\u0600'..'\u06FF' -> ARABIC_FRONT.any { s == it + k }
            first in '\u0980'..'\u09FF' -> BENGALI_ENDS.any { s == k + it }
            // Four letters or more: "hi" is no word for "his".
            first in 'a'..'z' -> k.length >= 4 && (s == k + "s" || s == k + "es")
            else -> false
        }
    }

    /** "the", "and the", "with the", "for the", "and", "with", "for", "so": written joined to the word after them. */
    private val ARABIC_FRONT = listOf("ال", "وال", "بال", "فال", "لل", "و", "ب", "ل", "ف")

    /** Bengali's case endings and the "the" endings, written joined to a word: আজ-কের, বিক্রি-র, লাভ-ের. */
    private val BENGALI_ENDS = listOf("ের", "র", "এ", "ে", "কে", "কের", "টা", "টি", "ও").map { normalise(it) }

    /**
     * The words of [text] (normalised) that are the eight questions' own (12 Nov 2026): a list word said whole or with
     * its joined pieces, or a word of a list phrase said whole. Hudhud looks for a customer's name only among the
     * rest, so "baqaya" or "aaj" never passes for a name — while علی, a word of the Arabic phrase "ما عليّ", is still
     * Ali whenever that phrase is not said.
     */
    internal fun keywordsIn(text: String): Set<String> = wordsOf(text, ALL)

    /**
     * The words of [text] (normalised) that are the span's own (15 Nov 2026): today, yesterday, the week, the month, the
     * year, "last", this year, last year, half a year, "since the beginning", "so far", the units a count stands before
     * ("din", "mahinon"), "ago", "first", a span ahead, a fiscal year — a word said whole, or a word of a phrase said
     * whole. Such a word may also mean something else by itself (the "since" of "since the beginning" asks since when,
     * the "اب" of "اب تک" is Arabic's "father"): in a sentence that only carries a question on over another span these
     * words are the span's, not a question of their own ([Hudhud]'s follow-ups and its bare spans).
     */
    internal fun spanWordsIn(text: String): Set<String> = wordsOf(text, SPAN_WORDS)

    private fun wordsOf(text: String, lists: List<String>): Set<String> {
        val said = text.split(' ').filter { it.isNotEmpty() }
        val out = HashSet<String>()
        for (w in lists) {
            val k = spelt.getOrPut(w) { normalise(w) }
            if (k.contains(' ')) {
                if (" $text ".contains(" $k ")) out += k.split(' ')
            } else {
                said.filterTo(out) { s -> isWord(s, k) }
            }
        }
        return out
    }

    private val ALL: List<String> by lazy {
        listOf(PROFIT, EXPIRING, NOT_PAID, MOST, LEAST, DEBT, SALES, TODAY, TO_GIVE, TO_GET, YESTERDAY, WEEK, MONTH, LAST,
            YEAR, THIS_YEAR, LAST_YEAR, HALF_YEAR, EVER, EVER_SO_FAR).flatten()
    }

    private val SPAN_WORDS: List<String> by lazy {
        listOf(TODAY, YESTERDAY, WEEK, MONTH, LAST, YEAR, THIS_YEAR, LAST_YEAR, HALF_YEAR, EVER, EVER_SO_FAR, UNIT_DAY, UNIT_WEEK,
            UNIT_MONTH, UNIT_YEAR, NEXT, FISCAL, DAY_BEFORE, AGO_AFTER.toList(), AGO_BEFORE.toList(), FIRST_BEFORE.toList(),
            FIRST_AFTER.toList()).flatten()
    }

    /**
     * The span of days [heard] names, or null when it names none (12 Nov 2026): last month and last week (a "last"
     * word beside the month's or the week's), this week, today, yesterday, this month. A sentence naming none keeps
     * the figure's own span, and the card's heading says which span its figure is for.
     *
     * 15 Nov 2026, four long spans: the six months up to today, this year, last year and the whole book — and a sentence
     * that names a span none of these is ("last 3 days", "pichle 2 hafte", "6 months ago", "parson", a fiscal year) is
     * [unsupportedSpan], never quietly read as another span (it used to be this month's figure, or last month's).
     */
    fun windowOf(heard: String): Window? = spans(heard).window

    /**
     * True when [heard] names a span no [Window] is (15 Nov 2026): a count of days, weeks, months or years other than the
     * six months up to today, "ago", "the first 6 months", a span ahead, the day before yesterday, a fiscal year. The
     * figure asked for is then not answered for some other span: Hudhud says which spans he tells ([Hudhud.limitSpan]).
     * A sentence that says the whole book ("aaj tak", "since the beginning") is never one of these.
     */
    fun unsupportedSpan(heard: String): Boolean = spans(heard).unsupported

    /**
     * How many spans [heard] names (25 Nov 2026, plan H5, the advisor's comparisons): each word of a week, a month or a year, each
     * time it is said, and today, yesterday, this year and last year once each. "Pichle hafte se zyada bika" names one span (the
     * one it is compared against); "is hafte pichle hafte se zyada bika" names two, a comparison of two spans the sentence states
     * itself. Indonesian "kemarin" beside a unit is that unit's "last" ("minggu kemarin"), not yesterday as well.
     */
    internal fun spansNamed(heard: String): Int {
        val t = normalise(heard)
        if (t.isEmpty()) return 0
        val said = t.split(' ')
        var n = said.count { s -> UNIT_SPANS.any { k -> isWord(s, k) } }
        if (saysAny(t, TODAY)) n++
        if (saysAny(t, YESTERDAY) && !(n > 0 && said.contains("kemarin"))) n++
        if (saysAny(t, THIS_YEAR) || saysAny(t, LAST_YEAR)) n++
        return n
    }

    /** The words of a week, a month and a year, each one word (normalised), for [spansNamed]. */
    private val UNIT_SPANS: List<String> by lazy { (WEEK + MONTH + YEAR).map { normalise(it) }.filter { ' ' !in it } }

    /**
     * The counts that belong to a span in [heard] ("3" of "pichle 3 mahine", "6" of "last 6 months") — figures that are not
     * an amount of money. A sentence's number that is only one of these is no amount: "Bashir ne pichle 3 mahine kitna diya"
     * asks what Bashir paid, it does not say that 3 rupees moved.
     */
    fun spanFigures(heard: String): Set<Double> =
        countedSpans(heard).map { it.n }.filter { !it.isNaN() }.toSet()

    /**
     * True when the "last" of [heard] is the span's own: "last month", "last week", "last year", "last 6 months", "pichle 3
     * mahine" — and not a last payment or a last entry ("when did he last pay"). The two read alike in English.
     */
    fun lastIsSpan(heard: String): Boolean {
        val t = normalise(heard)
        if (!saysAny(t, LAST)) return false
        return windowOf(heard) in LAST_WINDOWS || countedSpans(heard).isNotEmpty()
    }

    /** The spans whose "last" is the span's own ("last week", "pichle saal", "the last 6 months"). */
    internal val LAST_WINDOWS = setOf(Window.LAST_MONTH, Window.LAST_WEEK, Window.LAST_YEAR, Window.LAST_6_MONTHS)

    // ------------------------------------------------------------------------------------ a day or a month named outright

    /**
     * A day or a month named outright (16 Nov 2026, audit T31 / H-02, H-09): "15 tareekh ki sale", "12 November ki sale",
     * "November ki sale", "parson ki sale", "pichle jumme ki sale". None of them is a [Window]: they were answered as this
     * month's figure, or offered the spans he tells. Only what was said is set; [Hudhud.span] turns it into days against the
     * clock, and a day that has not yet come is never answered with a figure.
     *
     * [day] 1..31 with or without [month] 1..12; [year] only as said; [daysBack] 2 for the day before yesterday; [monthsBack]
     * and [yearsBack] when "this/last month" or "this/last year" stands beside a day or a month; [weekday] (Calendar's
     * SUNDAY..SATURDAY) for the last such day before today.
     */
    data class Dated(
        val day: Int? = null, val month: Int? = null, val year: Int? = null, val daysBack: Int? = null,
        val monthsBack: Int? = null, val yearsBack: Int? = null, val weekday: Int? = null
    )

    /**
     * The months' names: Unicode CLDR, as JDK 21 gives them (java.time.Month.getDisplayName, FULL and FULL_STANDALONE, for en,
     * ur, hi, ar, fa, bn, id and sd; read 16 Nov 2026), Hindi's second spelling with the half म (सितम्बर, नवम्बर, दिसम्बर) and
     * अक्टूबर beside CLDR's अक्तूबर. The second list of each month is only a month beside a day, a year, a word for "month" or
     * a word of "of" ([AMBIG_NEXT]): English "may" (a modal, and Roman Urdu's "mein"), the short forms ("jan" is also "jaan"),
     * Arabic and Farsi مارس (also "he practised"), Farsi مه (also "fog") and اوت, Sindhi جون (also Sindhi's "of"), Bengali মে.
     */
    private val MONTH_WORDS: List<Pair<List<String>, List<String>>> = listOf(
        listOf("january", "جنوری", "जनवरी", "يناير", "ژانویه", "জানুয়ারী", "januari", "جنوري") to listOf("jan"),
        listOf("february", "فروری", "फ़रवरी", "فبراير", "فوریه", "ফেব্রুয়ারী", "februari", "فيبروري") to listOf("feb"),
        listOf("march", "مارچ", "मार्च", "মার্চ", "maret") to listOf("مارس", "mar"),
        listOf("april", "اپریل", "अप्रैल", "أبريل", "آوریل", "এপ্রিল", "اپريل") to listOf("apr"),
        listOf("مئی", "मई", "مايو", "mei", "مئي") to listOf("may", "مه", "মে"),
        listOf("june", "जून", "يونيو", "ژوئن", "জুন", "juni") to listOf("jun", "جون"),
        listOf("july", "جولائی", "जुलाई", "يوليو", "ژوئیه", "জুলাই", "juli", "جولاءِ") to listOf("jul"),
        listOf("august", "اگست", "अगस्त", "أغسطس", "আগস্ট", "agustus", "آگسٽ") to listOf("aug", "اوت"),
        listOf("september", "ستمبر", "सितंबर", "सितम्बर", "سبتمبر", "سپتامبر", "সেপ্টেম্বর", "سيپٽمبر") to listOf("sep", "sept"),
        listOf("october", "اکتوبر", "अक्तूबर", "अक्टूबर", "أكتوبر", "اکتبر", "অক্টোবর", "oktober", "آڪٽوبر") to listOf("oct"),
        listOf("november", "نومبر", "नवंबर", "नवम्बर", "نوفمبر", "نوامبر", "নভেম্বর") to listOf("nov"),
        listOf("december", "دسمبر", "दिसंबर", "दिसम्बर", "ديسمبر", "دسامبر", "ডিসেম্বর", "desember", "ڊسمبر") to listOf("dec")
    )

    /** A word for "of" after a month ("may ki sale", "May's sales"): it makes a doubtful month name a month. */
    private val AMBIG_NEXT: Set<String> by lazy {
        listOf("ki", "ka", "ke", "کی", "کا", "کے", "की", "का", "के", "s").map { normalise(it) }.toSet()
    }

    /** The word for a date beside its day ("15 tareekh", "tanggal 15", "15 date ko"). */
    private val DATE_WORDS = listOf("tareekh", "tarikh", "tareek", "tarik", "tarekh", "date", "تاریخ", "तारीख", "তারিখ", "tanggal")

    /** The future of the verb: "parson" is then the day after tomorrow, never a day of the book. */
    private val FUTURE_WORDS = listOf("will", "tomorrow", "گا", "گی", "گے", "گیں", "akan", "besok", "lusa", "سوف", "خواهد",
        "হবে", "দেবে", "পাবে", "আসবে",
        // Marhala 1 (25 Nov 2026, BC-323): the shop's own "I will" in the languages whose future the list did not hold — "Kal Ali ko 500
        // dunga" opened "I gave 500" dated yesterday. English "I'll"/"we'll" (the apostrophe is a space by then); Bengali's first person
        // ("দেব", "নেব"); Arabic's "I/we will pay, give" (سأ…/سن…, the hamza goes in normalise) and "tomorrow"; Farsi's "I/we will" and
        // "tomorrow"; Sindhi's "tomorrow"; Indonesian's "later". Each needs a native read (sd, bn, ar, fa).
        "i ll", "we ll", "দেব", "দেবো", "দিব", "দিবো", "নেব", "নেবো", "পাঠাব", "পাঠাবো", "আগামীকাল",
        "سأدفع", "سأعطي", "سأسدد", "سأرسل", "سندفع", "سنعطي", "سنسدد", "سيدفع", "سيعطي", "غدا", "غداً", "بكرة",
        "خواهم", "خواهیم", "فردا", "سڀاڻي", "nanti")
    // "-unga" / "-ungi" (Marhala 1, BC-323): the first person of the Roman Urdu future ("dunga", "doongi", "lunga", "bhejunga"), which the
    // third person's "-ega" did not reach. Sindhi's first person ("ڏيندس", "ڏينداسين": I / we will give) by its ending too.
    private val FUTURE_ENDS = listOf("ega", "egi", "enge", "oga", "ogi", "onge", "unga", "ungi", "oonga", "oongi", "गा", "गी", "गे", "ندس", "نداسين").map { normalise(it) }

    /** The weekdays a "last" may stand before ([WEEKDAYS]' own words). */
    private val WEEKDAY_OF: Map<String, Int> by lazy {
        val out = HashMap<String, Int>()
        for (w in listOf("jumma", "jumme", "jume", "jummah", "juma", "friday", "جمعہ", "جمعے", "جمعه", "الجمعة")) out[normalise(w)] = java.util.Calendar.FRIDAY
        for (w in listOf("somwar", "monday")) out[normalise(w)] = java.util.Calendar.MONDAY
        for (w in listOf("itwar", "sunday", "इतवार")) out[normalise(w)] = java.util.Calendar.SUNDAY
        out
    }

    private val ORDINAL = Regex("(\\d{1,2})(st|nd|rd|th)")

    /** "12/11", "12-11", "12/11/2026", "12/11/26": a day and a month, and maybe a year, written with figures ([dateFound]). */
    private val SLASH_DATE = Regex("(\\d{1,2})[/-](\\d{1,2})(?:[/-](\\d{4}|\\d{2}))?")

    /** What a date found in a sentence is, and which of its words (by their place in the sentence's raw words) are figures of it. */
    private class DateFound(val dated: Dated, val figures: Set<Int>)

    /**
     * The day or the month [heard] names outright ([Dated]), or null. A word the book knows as a name ([isName]) is never a
     * month ("June Traders"). A date said beside a span it cannot stand with ("aaj 15 tareekh") is not read.
     */
    fun datedOf(heard: String, isName: (String) -> Boolean = { false }): Dated? = dateFound(heard, isName)?.dated

    /**
     * [heard] without the figures of the date it names (16 Nov 2026): "Ali Raza ko 12 November ko 500 diye" — the amount is 500,
     * never 12. The sentence is otherwise kept as it was said.
     */
    fun withoutDate(heard: String, isName: (String) -> Boolean = { false }): String {
        val found = dateFound(heard, isName) ?: return heard
        if (found.figures.isEmpty()) return heard
        val raw = heard.trim().split(SPACES)
        return raw.filterIndexed { i, _ -> i !in found.figures }.joinToString(" ")
    }

    private val ID_HINT = setOf("penjualan", "laba", "untung", "keuntungan", "bulan", "berapa", "pada", "tahun", "tanggal", "omzet", "pengeluaran", "di", "untuk", "dari", "akhir", "awal", "total")

    private fun dateFound(heard: String, isName: (String) -> Boolean): DateFound? {
        val raw = heard.trim().split(SPACES).filter { it.isNotEmpty() }
        // "4-5 hazaar" is somewhere between two sums, never the fourth of May (R8c-01).
        if (raw.isEmpty() || SumWords.range(heard) != null) return null
        // Each raw word's normalised words, each remembering the raw word it came from.
        val word = ArrayList<String>()
        val from = ArrayList<Int>()
        for ((i, r) in raw.withIndex()) for (p in normalise(Digits.toLatin(r)).split(' ')) if (p.isNotEmpty()) { word += p; from += i }
        if (word.isEmpty()) return null
        val t = word.joinToString(" ")
        val window = windowOf(heard)
        fun dayAt(j: Int): Int? {
            val s = word.getOrNull(j) ?: return null
            val digits = ORDINAL.matchEntire(s)?.groupValues?.get(1) ?: s.takeIf { it.length <= 2 && it.all { c -> c in '0'..'9' } } ?: return null
            return digits.toInt().takeIf { it in 1..31 }
        }
        fun yearAt(j: Int): Int? {
            val s = word.getOrNull(j) ?: return null
            return s.takeIf { it.length == 4 && it.all { c -> c in '0'..'9' } }?.toInt()?.takeIf { it in 2000..2099 }
        }
        fun monthAt(j: Int): Pair<Int, Boolean>? {
            val s = word[j]
            if (isName(s)) return null
            for ((m, lists) in MONTH_WORDS.withIndex()) {
                if (lists.first.any { isWord(s, spelt.getOrPut(it) { normalise(it) }) }) return (m + 1) to true
                if (lists.second.any { isWord(s, spelt.getOrPut(it) { normalise(it) }) }) return (m + 1) to false
            }
            return null
        }
        fun monthWord(j: Int) = word.getOrNull(j)?.let { saysAny(it, MONTH) } == true
        // ---- a day written with figures and a slash or a dash: "12/11", "12-11", "12/11/2026" (16 Nov 2026). Day first, the way
        // the app's countries write a date; only "11/25", whose second figure can be no month, is read month first. A dot is never a
        // date's mark ("2.5" is two and a half), and only one or two figures each side ("0300-1234567" is a phone number).
        for ((i, r) in raw.withIndex()) {
            val m = SLASH_DATE.matchEntire(Digits.toLatin(r).trimEnd(',', '.', '?', '!', '،', '؟', '۔')) ?: continue
            val a = m.groupValues[1].toInt()
            val b = m.groupValues[2].toInt()
            val (day, month) = when {
                a in 1..31 && b in 1..12 -> a to b
                a in 1..12 && b in 13..31 -> b to a
                else -> continue
            }
            val y = m.groupValues[3]
            val year = when (y.length) {
                0 -> null
                2 -> 2000 + y.toInt()
                else -> y.toInt().takeIf { it in 2000..2099 } ?: continue
            }
            val yearsBack = when {
                year != null -> null
                window == Window.THIS_YEAR -> 0
                window == Window.LAST_YEAR -> 1
                else -> null
            }
            return DateFound(Dated(day = day, month = month, year = year, yearsBack = yearsBack), setOf(i))
        }
        // ---- a month, with its day and year beside it
        for (j in word.indices) {
            // Roman Urdu types "mein" as "mei" ("is mahine mei kitni sale"), Indonesian's May (R8b-01): sure only among Indonesian words.
            val (m, sure) = monthAt(j)?.let { (m, s) -> m to (s && (word[j] != "mei" || word.any { it in ID_HINT })) } ?: continue
            if (word[j] == "mei" && !sure && dayAt(j - 1) == null && yearAt(j + 1) == null) continue
            val dayBefore = dayAt(j - 1)
            val dayAfter = if (dayBefore == null) dayAt(j + 1) else null
            val day = dayBefore ?: dayAfter
            val yearIdx = when {
                yearAt(j + 1) != null -> j + 1
                dayAfter != null && yearAt(j + 2) != null -> j + 2
                else -> -1
            }
            val year = if (yearIdx >= 0) yearAt(yearIdx) else null
            if (!sure && day == null && year == null && !monthWord(j - 1) && !monthWord(j + 1) && word.getOrNull(j + 1) !in AMBIG_NEXT) continue
            val yearsBack = when {
                year != null -> null
                window == null || window == Window.THIS_MONTH -> null
                window == Window.THIS_YEAR -> 0
                window == Window.LAST_YEAR -> 1
                else -> return null
            }
            val figures = HashSet<Int>()
            if (dayBefore != null) figures += from[j - 1]
            if (dayAfter != null) figures += from[j + 1]
            if (yearIdx >= 0) figures += from[yearIdx]
            return DateFound(Dated(day = day, month = m, year = year, yearsBack = yearsBack), figures)
        }
        // ---- a day of the month alone: "15 tareekh", "tanggal 15", "the 15th"
        for (j in word.indices) {
            val ordinal = ORDINAL.matches(word[j]) && (word.getOrNull(j - 1) == "the" || word.getOrNull(j - 1) == "on")
            val dateWord = saysAny(word.getOrNull(j + 1) ?: "", DATE_WORDS) || saysAny(word.getOrNull(j - 1) ?: "", DATE_WORDS)
            val day = dayAt(j) ?: continue
            if (!ordinal && !dateWord) continue
            val monthsBack = when (window) {
                null -> null
                Window.THIS_MONTH -> 0
                Window.LAST_MONTH -> 1
                else -> return null
            }
            return DateFound(Dated(day = day, monthsBack = monthsBack), setOf(from[j]))
        }
        if (window != null) return null
        val future = saysAny(t, FUTURE_WORDS) || word.any { w -> w.length >= 3 && FUTURE_ENDS.any { e -> w.endsWith(e) && w != e } }
        // ---- the day before yesterday ("parson" is the day after tomorrow too: never with the future of a verb)
        if (saysAny(t, DAY_BEFORE)) return if (future) null else DateFound(Dated(daysBack = 2), emptySet())
        // ---- the last Friday, Monday or Sunday: a "last" straight before the day, and no "since" (that is a span to now)
        for (j in 1 until word.size) {
            val day = WEEKDAY_OF[word[j]] ?: continue
            if (isName(word[j]) || !saysAny(word[j - 1], LAST) || saysAny(t, SINCE) || future) continue
            return DateFound(Dated(weekday = day), emptySet())
        }
        return null
    }

    /**
     * The day an entry said as a fact names (16 Nov 2026): "Ali ko kal 500 diye" is yesterday's, "parson Bashir se 300 liye" the
     * day before, "12/11 ko …" and "12 November ko …" that day, "pichle jumme" the last Friday. Today, a month without its day, and
     * a sentence in the future of the verb ("kal dega" is a promise, and "kal" is tomorrow there) name no day: the form opens on
     * now, as before. Read by the very date reader the questions use ([datedOf]); the app turns it into a moment that is never in
     * the future ([Hudhud.entryTime]).
     */
    fun entryDay(heard: String, isName: (String) -> Boolean = { false }): Dated? {
        if (saysFuture(heard)) return null
        dateFound(heard, isName)?.dated?.let { d -> return if (d.day == null && d.daysBack == null && d.weekday == null) null else d }
        // "3 din pehle", "do hafte pehle", "3 days ago", "۳ دن پہلے", "3 दिन पहले" (BC-829): that many days back, as "kal" is one. Months and
        // years ago name no one day: the form opens on now (the count is still no amount, VoiceEntry.withoutTimeCounts).
        daysAgo(heard)?.let { return Dated(daysBack = it) }
        return if (windowOf(heard) == Window.YESTERDAY) Dated(daysBack = 1) else null
    }

    /** The days back one "N din / N hafte … pehle" of [heard] says ([countedSpans] with its "ago"), up to a year; null for none or several. */
    internal fun daysAgo(heard: String): Int? {
        val ago = countedSpans(heard).filter { it.ago && !it.n.isNaN() }
        val one = ago.singleOrNull() ?: return null
        val days = when (one.unit) {
            SpanUnit.DAY -> one.n
            SpanUnit.WEEK -> one.n * 7
            else -> return null
        }
        return days.toInt().takeIf { days == Math.floor(days) && it in 1..366 }
    }

    /**
     * Whether the verb of [heard] is in the future ("dega", "denge", "will pay", "देगा", "দেবে", "سوف"): the date reader's own words
     * ([FUTURE_WORDS], [FUTURE_ENDS]). Such a sentence is a promise, never an entry of money that moved.
     */
    fun saysFuture(heard: String): Boolean {
        val t = normalise(Digits.toLatin(heard))
        val said = t.split(' ')
        return saysAny(t, FUTURE_WORDS) || said.indices.any { i -> said[i].length >= 3 && FUTURE_ENDS.any { e -> said[i].endsWith(e) && said[i] != e } && !namesSomebody(said, i) }
    }

    /** "Omega Traders ko", "दुर्गा को", "योगी ने" (R8b-10): a word with a case word after it, or after the word it stands with, is a name, no verb. */
    private fun namesSomebody(w: List<String>, i: Int): Boolean = w.getOrNull(i + 1).let { it in NAME_MARKS || it != null && it !in PRONOUNS && w.getOrNull(i + 2) in NAME_MARKS && i == 0 }
    private val NAME_MARKS by lazy { listOf("ko", "ne", "se", "ka", "ki", "ke", "کو", "نے", "سے", "کا", "کی", "کے", "को", "ने", "से", "का", "की", "के").map { normalise(it) }.toSet() }
    private val PRONOUNS by lazy { listOf("us", "is", "un", "in", "mujh", "hum", "jo", "to", "phir", "aur", "اس", "ان", "مجھ", "ہم", "उस", "इस", "उन", "मुझ", "हम").map { normalise(it) }.toSet() }

    /**
     * The Khata microphone's "money still to come" (16 Dec 2026, BC-934), read per clause as Hudhud reads it (BC-898): [saysFuture], unless
     * every clause that carries a figure moves money now and says no future of its own — "Owais ne 700 diye, baqi kal dega" is the 700 paid
     * today (the rest is his promise), where the whole sentence's "dega" refused it as a promise. "Owais kal 700 dega" and "700 dega, baqi
     * diye" stay later money.
     */
    fun laterMoneyOnly(heard: String): Boolean {
        if (!saysFuture(heard)) return false
        val withFigure = moneyClauses(heard).filter { c -> c.any { it.isDigit() } }
        return withFigure.isEmpty() || withFigure.any { c -> saysFuture(c) || !movesMoney(c) }
    }

    /**
     * Money that has NOT moved, though the sentence carries an amount (Marhala 1, 25 Nov 2026): never an entry of money that came
     * or went, whoever reads it.
     *
     * - A giving or taking that is denied (BC-321): "Ali ne 500 nahi diye", "Ali Raza did not pay 500", "Ali Raza 500 نداد",
     *   "Ali Raza tidak bayar 500" — each opened "I got 500" (and the Farsi "I gave 500"): a payment that never came written as one.
     * - A sum still owed, one way or the other (BC-322): "Ali se 500 lene hain" (he owes the shop), "Ali ko 500 dene hain" (the shop
     *   owes him), "I owe Ali 500", "Ali owes me 500", "از Ali 500 طلب دارم", "Ali Raza কে 500 দিতে হবে". They opened "I got 500" or
     *   "I gave 500" — a balance turned into a movement, and for "lene hain" on the side that LOWERS what he owes.
     *
     * The words of a balance are the side lists' own ([TO_GIVE], [TO_GET]) with the few that state a debt with its person; the denial
     * is a word of "not" in the nine languages or a verb that carries it (Farsi's "ن…", Bengali's "…নি").
     */
    /**
     * A payment said only as a condition (9 Dec 2026, BC-892; the label schema's CONDITIONAL): "agar Bilal 400 de to likh dena", "अगर बिलाल
     * 400 दे तो लिख देना।", "اگر بلال 400 دے", "if Bilal pays 400", "যদি বিলাল 400 দেয়", "jika Bilal bayar 400". Money that has not moved:
     * never an entry, whoever reads it. Not "if possible" and its kind (a polite way to give an order: [IF_POLITE_PHRASES]).
     */
    fun saysCondition(heard: String): Boolean {
        val t = normalise(Digits.toLatin(heard))
        if (t.isEmpty() || saysAny(t, IF_POLITE_PHRASES)) return false
        val said = t.split(' ')
        return said.any { it in IF_SET } || saysAny(t, IF_PHRASES)
    }

    /**
     * Whether every clause of [heard] that carries a figure is a promise, a condition, a guess or money that has not moved (10 Dec 2026,
     * BC-898; the review's M1 and L3): the guards read the WHOLE sentence, so a done payment beside a promise ("कामरान ने 500 दिए, बाकी कल
     * देगा।", "Kamran ne 500 diye, baqi kal dega"), a time clause ("… jaise hi maal aaya") or a hedge ("… if I remember correctly") was no
     * entry at all. Now a sentence is cut into clauses ([moneyClauses]: at a comma or a full stop, a joining word, "baqi", a condition
     * word) and only the clauses that carry a figure are read: a done payment there still drafts, a future, condition, guess ("must have
     * paid", "shayad", "शायद"), denial or debt there is no entry. A sentence with no digits is read whole, as before.
     */
    fun promiseOnly(heard: String): Boolean {
        if (notReceivedOfTheMoney(heard)) return true
        // Two doers whose figure's clause cannot be told, and his words reported with the shop's "maine" (the fifth review): over the
        // whole sentence, commas included.
        if (reportedSpeech(heard)) return true
        val clauses = moneyClauses(heard)
        val withFigure = clauses.filter { c -> c.any { it.isDigit() } }
        if (withFigure.isEmpty()) return notAMove(heard)
        // (A request whose figure clause is answered by a later clause — "Kamran ko 500 chahiye the, maine diye" — was drafted for a
        // while on 14 Dec; the third review found "maine mana kar diya", "taal diya", "phone kaat diya" drafted as money given. A figure
        // only asked for is no entry; the owner types the rare fulfilled one.)
        if (withFigure.all { notAMove(it) }) return true
        // A paper sent in one clause and its bare figure in the next (the third review, C-D): "Kamran ko bill bheja, 500 ka", "I sent
        // Kamran an invoice, 500", "message bheja, 500 baqi hain". Not when the figure's own clause sends or moves money.
        if (clauses.any { c -> c.none { it.isDigit() } && paperSent(c) } &&
            withFigure.all { c -> !movesMoney(c) && normalise(Digits.toLatin(c)).split(' ').none { it in SEND_WORDS } }) return true
        // A figure whose own clause has no verb of money moving, beside a clause that promises, denies, guesses or puts a condition
        // (10 Dec 2026, BC-929, the round-5c review): "Zubair ka 1000 hai, wo nahi dega", "Noman has 1500 due, will pay tomorrow",
        // "Waqas ke 700, abhi nahi diye", "ज़ुबैर का 1000 है, वो नहीं देगा", "زبیر کا 1000 ہے، وہ نہیں دے گا". The figure is a balance and
        // the other clause says it has not moved: no entry (the per-clause reading drafted it on a side no word said). A figure with its
        // own verb still drafts ("500 diye, baqi kal dega").
        val saysNoMove = clauses.any { c -> c.none { it.isDigit() } && notAMove(c) }
        return saysNoMove && withFigure.all { notAMove(it) || !movesMoney(it) }
    }

    /**
     * Whether [clause] carries a verb of money moving ([VoiceEntry.directionWords]: diye, liye, mile, paid, gave, दिए, دیے, দিয়েছে…, and
     * jama, wasool). "Gaya"/"gayi"/"gaye" (and गया, گیا, গেল) is movement only after "le", "de", "aa", "mil" ("le gaya", "de gaya",
     * "aa gaye", "mil gaye"), never after "reh", "rah", "ho", "chadh", "bach", "nikal", "kat", "ban", "baqi" (10 Dec 2026, round 5d,
     * BC-929): "Tahir ka 1000 reh gaya" is a balance left, "ho gaya" a balance become, "chadh gaya" a debt grown — none is money that moved.
     */
    internal fun movesMoney(clause: String): Boolean {
        val w = normalise(Digits.toLatin(clause)).split(' ')
        return w.indices.any { i -> (w[i] in MOVE_VERBS && !forNotTook(w, i)) || (w[i] in GONE_AUX && i > 0 && w[i - 1] in MOVE_BEFORE_GONE) }
    }

    /**
     * Whether the "liye" at [i] is "for", not "took" (the seventh review, P-3, BC-993): after "ke" ("khad ke liye", "Aslam ke liye", "2
     * din ke liye"), "is", "us", "kis", "apne", "mere", "uske" — "Kamran ne khad ke liye 500 mange" was drafted as money he took. After
     * a verb's stem "ke" joins two verbs and "liye" is the taking ("500 mang ke liye", "le ke liye"): that stays a move.
     */
    internal fun forNotTook(w: List<String>, i: Int): Boolean {
        if (i <= 0 || normalise(w[i]) !in FOR_LIYE) return false
        val before = normalise(w[i - 1])
        if (before in FOR_BEFORE_OWN) return true
        if (before !in FOR_KE) return false
        return w.getOrNull(i - 2)?.let { normalise(it) in STEM_BEFORE_KE } != true
    }

    private val FOR_LIYE: Set<String> by lazy { listOf("liye", "liay", "lye", "liey", "lie", "لیے", "لئے", "लिए", "लिये").map { normalise(it) }.toSet() }
    private val FOR_KE: Set<String> by lazy { listOf("ke", "kay", "k", "kai", "کے", "के").map { normalise(it) }.toSet() }
    private val FOR_BEFORE_OWN: Set<String> by lazy {
        listOf("is", "us", "isi", "usi", "kis", "jis", "apne", "mere", "tere", "hamare", "humare", "tumhare", "aapke", "uske", "iske", "unke",
            "inke", "kiske", "jiske", "sabke", "اس", "اسی", "کس", "جس", "اپنے", "میرے", "ہمارے", "इस", "उस", "इसी", "किस", "जिस", "अपने", "मेरे",
            "हमारे", "उसके", "इसके", "उनके").map { normalise(it) }.toSet()
    }
    private val STEM_BEFORE_KE: Set<String> by lazy {
        listOf("mang", "maang", "le", "de", "kar", "ja", "aa", "bol", "keh", "gin", "rakh", "utha", "pakar", "pakad", "cheen", "chheen", "nikal",
            "kaat", "maar", "lar", "lad", "bhej", "مانگ", "لے", "دے", "کر", "मांग", "माँग", "ले", "दे", "कर").map { normalise(it) }.toSet()
    }

    /** Whether [clause] says "ke liye" (for somebody or something: [forNotTook] after "ke"); with no verb of money it moved nothing ("Kamran ke liye 500 rakhe hain"). */
    internal fun saysFor(clause: String): Boolean {
        val w = normalise(Digits.toLatin(clause)).split(' ')
        return w.indices.any { i -> forNotTook(w, i) }
    }

    /** Whether [clause] holds a word of asking for money at all ([requestOnly]'s words), whatever else it says (the seventh review, H7-1). */
    internal fun saysRequest(clause: String): Boolean {
        val t = normalise(Digits.toLatin(clause))
        return t.isNotEmpty() && (t.split(' ').any { it in REQUEST_SET } || saysAny(t, REQUEST_PHRASES))
    }

    /** Whether [clause] says a balance left, become or grown ("reh gaya", "ho gaya", "chadh gaya", "रह गया", "رہ گیا", round 5d). */
    internal fun balanceCompound(clause: String): Boolean {
        val w = normalise(Digits.toLatin(clause)).split(' ')
        return w.indices.any { i -> w[i] in GONE_AUX && i > 0 && w[i - 1] in BALANCE_BEFORE_GONE }
    }

    private val MOVE_VERBS: Set<String> by lazy {
        val aux = setOf("de", "le", "dee", "back") + listOf("दे", "ले", "دے", "لے").map { normalise(it) }
        (VoiceEntry.directionWords() + listOf("jama", "wasool", "wusool", "deposited", "received", "جمع", "जमा", "জমা", "দিল", "দিলো",
            "দিলেন", "দিয়েছেন"))
            .flatMap { normalise(it).split(' ') }.filter { it.isNotEmpty() && it !in aux }.toSet()
    }

    /**
     * The side a clause's "de gaya" / "le gaya" says (round 5d): he came and GAVE ("de gaya", "दे गया", "دے گیا", "দিয়ে গেল": the shop got,
     * false) or TOOK ("le gaya", "ले गया", "لے گیا", "নিয়ে গেল": the shop gave, true); null when the clause has neither.
     */
    internal fun goneSide(clause: String): Boolean? {
        val w = normalise(Digits.toLatin(clause)).split(' ')
        for (i in 1 until w.size) if (w[i] in GONE_AUX) {
            if (w[i - 1] in GAVE_BEFORE_GONE) return false
            if (w[i - 1] in TOOK_BEFORE_GONE) return true
        }
        return null
    }

    private val GAVE_BEFORE_GONE: Set<String> by lazy { listOf("de", "dy", "dey", "दे", "دے", "দিয়ে").map { normalise(it) }.toSet() }
    private val TOOK_BEFORE_GONE: Set<String> by lazy { listOf("le", "ly", "lay", "ले", "لے", "নিয়ে").map { normalise(it) }.toSet() }

    /**
     * The side an ENTRY's "gaya" compound says (11 Dec 2026, BC-932, BC-933; the independent review of cc88bd9): VoiceEntry's side words
     * know "diye" and "liye" but no "le gaya", so the learnt sense's label picked the side and picked it by the name and the script:
     * "Asad 300 le gaya", "ذیشان 1000 لے گیا", "জিশান ১০০০ টাকা নিয়ে গেল", "Asad 300 lekar gaya" drafted the shop GETTING (he took it: the
     * shop gave), and "Asad ke 900 aa gaye, baqi parson" the shop GIVING (his 900 came: the shop got). Here, as [goneSide], with a joined
     * or split "kar"/"ke" ("lekar", "le kar", "लेकर", "لے کر", "dekar") and "chala" between ("lekar chala gaya"):
     *  - took ("le gaya", "ले गया", "لے گیا", "নিয়ে গেল", "lekar gaya"): true (the shop gave);
     *  - gave ("de gaya", "दे गया", "دے گیا", "দিয়ে গেল", "dekar gaya"): false (the shop got);
     *  - came ("aa gaye", "आ गए", "آ گئے", "এসে গেছে"): false (the money came to the shop).
     * Null — no side, so the entry is held ([Hudhud]'s safeDraft) — when no such compound is said, two say different sides, the shop
     * itself is the doer ("main … le gaya", "मैं", "میں", "আমি") or a man is marked as the one handed it ("Asad ko 900 aa gaye", "को", "کو",
     * Bengali "…কে"): whose hands the money went to, no word says.
     */
    internal fun compoundSide(clause: String): Boolean? {
        val w = normalise(Digits.toLatin(clause)).split(' ')
        var side: Boolean? = null
        for (i in w.indices) if (w[i] in GONE_AUX) {
            var k = i - 1
            while (k >= 0 && w[k] in GONE_BETWEEN) k--
            val before = w.getOrNull(k) ?: continue
            val s = when (before) {
                in GAVE_BEFORE_GONE, in GAVE_JOINED -> false
                in TOOK_BEFORE_GONE, in TOOK_JOINED -> true
                in CAME_BEFORE_GONE -> false
                else -> continue
            }
            if (side != null && side != s) return null
            side = s
        }
        if (side == null) return null
        if (w.any { it in SHOP_DOER || it in HANDED_TO } || w.any { it.length > 2 && it.endsWith("কে") && it != BN_FROM }) return null
        return side
    }

    /** Whether [clause] says a took, gave or came "gaya" compound at all ([compoundSide]'s words, whatever side it comes to). */
    internal fun saysCompound(clause: String): Boolean {
        val w = normalise(Digits.toLatin(clause)).split(' ')
        return w.indices.any { i -> w[i] in GONE_AUX && run {
            var k = i - 1
            while (k >= 0 && w[k] in GONE_BETWEEN) k--
            w.getOrNull(k)?.let { it in GAVE_BEFORE_GONE || it in GAVE_JOINED || it in TOOK_BEFORE_GONE || it in TOOK_JOINED || it in CAME_BEFORE_GONE } == true
        } }
    }

    /** Between the verb and "gaya": "kar", "ke", "chala" ("le kar gaya", "le ke gaya", "lekar chala gaya", "لے کر چلا گیا"). */
    private val GONE_BETWEEN: Set<String> by lazy {
        listOf("kar", "ke", "kay", "chala", "chali", "chale", "कर", "के", "चला", "चली", "चले", "کر", "کے", "چلا", "چلی", "چلے").map { normalise(it) }.toSet()
    }
    private val TOOK_JOINED: Set<String> by lazy { listOf("lekar", "leke", "laikar", "लेकर", "लेके", "لیکر", "لےکر").map { normalise(it) }.toSet() }
    private val GAVE_JOINED: Set<String> by lazy { listOf("dekar", "deke", "देकर", "देके", "دیکر", "دےکر").map { normalise(it) }.toSet() }
    private val CAME_BEFORE_GONE: Set<String> by lazy { listOf("aa", "a", "आ", "آ", "এসে").map { normalise(it) }.toSet() }
    private val SHOP_DOER: Set<String> by lazy {
        listOf("main", "mai", "mein", "maine", "hum", "ham", "humne", "hamne", "i", "we", "मैं", "मै", "मैंने", "हम", "हमने", "میں", "ہم",
            "آمی", "আমি", "আমরা").map { normalise(it) }.toSet()
    }
    private val HANDED_TO: Set<String> by lazy { listOf("ko", "को", "کو").map { normalise(it) }.toSet() }
    private val BN_FROM: String by lazy { normalise("থেকে") }

    /** "Gaya" and its forms ([movesMoney], [balanceCompound]). */
    private val GONE_AUX: Set<String> by lazy {
        listOf("gaya", "gayi", "gai", "gaye", "gae", "gya", "gyi", "gye", "गया", "गई", "गयी", "गए", "गये", "گیا", "گئی", "گئے", "گیے",
            "গেল", "গেলো", "গেছে", "গিয়েছে").map { normalise(it) }.toSet()
    }

    /** Before "gaya": money taken, given, come or got ([movesMoney]). */
    private val MOVE_BEFORE_GONE: Set<String> by lazy {
        listOf("le", "de", "aa", "a", "mil", "ly", "dy", "dey", "lay", "ले", "दे", "आ", "मिल", "لے", "دے", "آ", "مل", "নিয়ে", "দিয়ে", "এসে").map { normalise(it) }.toSet()
    }

    /** Before "gaya": a balance left, become, grown, saved, gone out or cut ([balanceCompound]). */
    private val BALANCE_BEFORE_GONE: Set<String> by lazy {
        listOf("reh", "rah", "re", "ho", "hogaya", "chadh", "chad", "charh", "chadd", "bach", "bache", "nikal", "kat", "ban", "baqi", "baki",
            "ruk", "रह", "हो", "चढ़", "चढ", "बच", "निकल", "कट", "बन", "रुक", "رہ", "ہو", "چڑھ", "چڑہ", "بچ", "نکل", "کٹ", "بن", "رک",
            "থেকে", "হয়ে", "রয়ে", "বেঁচে", "উঠে").map { normalise(it) }.toSet()
    }

    /**
     * Whether a figure of [text] is said as a DIFFERENCE or as money held back, not as money that moved (14 Dec 2026, BC-1001): "Kamran
     * ne 500 kam diye" (he paid 500 LESS), "500 zyada / extra diye" (500 over), "500 se kam diye", "500 rok liye" (withheld), "500 kaat
     * liye", "500 kaat ke diye" (deducted), "500 daba liye", "500 katoti ki"; Urdu "500 کم دیے", "500 روک لیے", Hindi "500 कम दिए", "500
     * काटे"; English "paid 500 less / short / extra", "deducted 500", "withheld 500", "kept back 500". Read from the figure itself — its
     * next word (after a word of currency or a unit of goods, never across a comma) or, in English, the verb straight before it — never a
     * word anywhere: "kam se kam 500 diye" (at least 500), "500 diye, 200 kam hain" (a balance short, no move) are not this. "Kam" and
     * "zyada" count only with a verb of money after them ("500 kam diye", not "200 kam the"); the held-back words always.
     */
    internal fun differenceSaid(text: String): Boolean {
        val raw = Digits.toLatin(text).trim().split(SPACES).filter { it.isNotEmpty() }
        fun n(k: Int) = normalise(raw[k])
        fun cut(k: Int) = raw[k].trimEnd().lastOrNull()?.let { it == ',' || it == '،' || it == ';' || it == '۔' || it == '।' || it == '.' } == true
        for (i in raw.indices) {
            val figure = raw[i].any { it.isDigit() } || n(i) in FIGURE_SCALES
            if (!figure) continue
            // English: the verb before the figure holds it back ("deducted 500", "kept back 500", "withheld Rs 500").
            var b = i - 1
            while (b >= 0 && n(b) in DIFF_CURRENCY && !cut(b)) b--
            if (b >= 0 && !cut(b) && (n(b) in HELD_BEFORE || (b > 0 && "${n(b - 1)} ${n(b)}" in HELD_BEFORE))) return true
            var k = i
            while (!cut(k) && k + 1 < raw.size && n(k + 1) in DIFF_CURRENCY) k++
            if (cut(k) || k + 1 >= raw.size) continue
            var d = k + 1
            // "500 se kam / zyada" (less or more than 500).
            if (n(d) in THAN_SE && d + 1 < raw.size && !cut(d)) d++
            val w = n(d)
            if (w in HELD_AFTER) return true
            if (w in DIFF_ENGLISH) return true
            if (w in DIFF_AFTER && !cut(d)) {
                // Up to the clause's end: a verb of money must follow ("500 kam diye", "500 zyada de gaya").
                val rest = ArrayList<String>()
                var r = d + 1
                while (r < raw.size) { rest += raw[r]; if (cut(r)) break; r++ }
                val tail = rest.joinToString(" ")
                if (movesMoney(tail) || saysCompound(tail)) return true
            }
        }
        return false
    }

    /** Ends of a figure said in words ("paanch sau", "do hazar", "दो हज़ार", "پانچ سو"), as [differenceSaid] reads a figure. */
    private val FIGURE_SCALES: Set<String> by lazy {
        listOf("sau", "so", "hazar", "hazaar", "hajar", "hazr", "lakh", "lac", "hundred", "thousand", "سو", "ہزار", "لاکھ", "सौ", "हज़ार", "हजार",
            "लाख").map { normalise(it) }.toSet() - setOf("so")
    }
    /** Between a figure and the word that says what it is: currency, a unit of goods ([differenceSaid]). */
    private val DIFF_CURRENCY: Set<String> by lazy {
        listOf("rs", "rupay", "rupaye", "rupee", "rupees", "rupe", "rupya", "rupiya", "pkr", "روپے", "روپیہ", "रुपये", "रुपए", "रूपये", "रुपया",
            "bori", "boriyan", "bag", "bags", "kg", "kilo", "maund", "mann", "botal", "bottle", "packet", "carton", "dabba", "بوری", "बोरी")
            .map { normalise(it) }.toSet()
    }
    private val THAN_SE: Set<String> by lazy { listOf("se", "say", "سے", "से").map { normalise(it) }.toSet() }
    /** Less or more than said ("500 kam diye", "500 zyada diye"): a difference only with a verb of money after it. */
    private val DIFF_AFTER: Set<String> by lazy {
        listOf("kam", "kum", "zyada", "ziada", "zyaada", "ziyada", "zayada", "jyada", "jiada", "zeyada", "extra", "ekstra", "adhik", "کم", "زیادہ",
            "زائد", "اضافی", "कम", "ज्यादा", "ज़्यादा", "अधिक", "एक्स्ट्रा").map { normalise(it) }.toSet()
    }
    /** English: a difference whatever follows ("paid 500 less / short / extra"). */
    private val DIFF_ENGLISH: Set<String> by lazy { listOf("less", "short", "extra", "excess", "over", "overpaid", "underpaid").map { normalise(it) }.toSet() }
    /** Money held back or deducted, after its figure ("500 rok liye", "500 kaat ke diye", "500 daba liye", "500 katoti ki"). */
    private val HELD_AFTER: Set<String> by lazy {
        listOf("rok", "rook", "roke", "rokay", "roka", "roki", "rokey", "roky", "rokh", "kaat", "kaate", "kaata", "kaati", "kaatay", "kaatke",
            "kaatkar", "kat", "katt", "kaatt", "kate", "katay", "katwa", "katwaye", "katwae", "katwaaye", "katoti", "kataoti", "katauti", "cut",
            "deduct", "daba", "dabaa", "dabaye", "dabaya", "dabae", "dabai",
            "روک", "روکے", "روکا", "روکی", "کاٹ", "کاٹے", "کاٹا", "کاٹی", "کٹوا", "کٹوائے", "کٹوتی", "دبا", "دبائے", "دبایا",
            "रोक", "रोके", "रोका", "रोकी", "काट", "काटे", "काटा", "काटी", "काटकर", "कटवा", "कटवाए", "कटौती", "दबा", "दबाए", "दबाया")
            .map { normalise(it) }.toSet()
    }
    /** English verbs that hold back the figure after them ("deducted 500", "kept back 500", "withheld 500"). */
    private val HELD_BEFORE: Set<String> by lazy {
        listOf("deducted", "deduct", "deducts", "withheld", "withhold", "withholds", "kept back", "held back", "keeps back", "cut", "underpaid",
            "overpaid", "short paid", "shortpaid").map { normalise(it) }.toSet()
    }

    /**
     * The side an "aaya" compound says (14 Dec 2026, BC-1002): "de aaya" / "دے آیا" / "दे आया" (went and GAVE: the shop gave, true), "le
     * aaya" / "لے آیا" / "ले आया" (went and fetched: the shop got, false), with "kar"/"ke" between and the joined forms ("dekar aaya").
     * Said without a doer the subject is the speaker (the shop): "Kamran ke ghar 500 de aaya" is the shop paying at his house. Null when
     * no such compound is said or two say different sides. Who the subject is when a man stands bare before it is [Hudhud]'s to read.
     */
    internal fun aayaSide(clause: String): Boolean? {
        val w = normalise(Digits.toLatin(clause)).split(' ')
        var side: Boolean? = null
        for (i in w.indices) if (w[i] in AAYA) {
            var k = i - 1
            while (k >= 0 && w[k] in GONE_BETWEEN) k--
            val before = w.getOrNull(k) ?: continue
            val s = when (before) {
                in AAYA_GAVE -> true
                in AAYA_GOT -> false
                else -> continue
            }
            if (side != null && side != s) return null
            side = s
        }
        return side
    }

    /**
     * Whether word [i] of [w] is the "aaya" of a GIVING compound (16 Dec 2026, BC-1420): "दे आया", "de aya", "de ke aaye", "دے کر آئے" — the
     * helping verb of going to give, never money that came. "आया", "aya", "aaye", "आए", "آئے" are also words of getting ([VoiceEntry]'s
     * GOT list), so "जावेद को 650 दे आया" and "Javed ko 650 de aya" read "I got 650" (then held, as the compound says "gave"), while "de
     * aaya" (a spelling not in that list) read right. The fetching compound's "aaya" ("le aaye") stays a word of getting: it says the same.
     */
    internal fun gaveAayaAt(w: List<String>, i: Int): Boolean {
        // BC-1431 (16 Dec 2026): only the singular "aaya"/"aayi" is the shop's own act. The plural or respectful "aaye" ("Kamran ko 500 de
        // aaye") may be "they went and gave", so it stays a word of getting, the sides disagree, and nothing is drafted (BC-1002).
        if (normalise(w[i]) !in AAYA_ONE) return false
        var k = i - 1
        while (k >= 0 && normalise(w[k]) in GONE_BETWEEN) k--
        return k >= 0 && normalise(w[k]) in AAYA_GAVE
    }

    private val AAYA_ONE: Set<String> by lazy {
        listOf("aaya", "aya", "ayaa", "aaiya", "aayi", "ayi", "aai", "آیا", "آئی", "आया", "आई", "आयी").map { normalise(it) }.toSet()
    }

    /** Whether [clause] says an "aaya" compound of giving or fetching at all ([aayaSide]'s words, even two that disagree). */
    internal fun saysAaya(clause: String): Boolean {
        val w = normalise(Digits.toLatin(clause)).split(' ')
        return w.indices.any { i -> w[i] in AAYA && run {
            var k = i - 1
            while (k >= 0 && w[k] in GONE_BETWEEN) k--
            w.getOrNull(k)?.let { it in AAYA_GAVE || it in AAYA_GOT } == true
        } }
    }

    private val AAYA: Set<String> by lazy {
        listOf("aaya", "aya", "aaye", "aye", "aayi", "ayi", "aai", "aae", "aaya", "ayaa", "aaiya", "آیا", "آئے", "آئی", "آیے", "आया", "आए", "आये",
            "आई", "आयी").map { normalise(it) }.toSet()
    }
    private val AAYA_GAVE: Set<String> by lazy {
        // Depositing and sending with one's own hands (BC-2972): "jama karwa aaya", "bhej aaya", "chuka aaya", "ada kar aaya".
        listOf("jama", "karwa", "karva", "karwaa", "bhej", "chuka", "ada", "bhar", "جمع", "کروا", "بھیج", "چکا", "ادا", "بھر", "जमा", "करवा", "भेज", "चुका", "अदा", "भर",
            "de", "dy", "dey", "dee", "dekar", "deke", "dekr", "chhor", "chhod", "chod", "thama", "pakra", "pakda", "pohncha", "pahuncha",
            "pohnchaa", "دے", "دیکر", "دےکر", "دیکے", "چھوڑ", "تھما", "پکڑا", "پہنچا", "दे", "देकर", "देके", "छोड़", "छोड", "थमा", "पकड़ा", "पकडा",
            "पहुंचा", "पहुँचा").map { normalise(it) }.toSet()
    }
    private val AAYA_GOT: Set<String> by lazy {
        listOf("le", "ly", "lay", "lekar", "leke", "lekr", "wasool", "wusool", "vasool", "لے", "لیکر", "لےکر", "لیکے", "وصول", "ले", "लेकर", "लेके",
            "वसूल").map { normalise(it) }.toSet()
    }

    /**
     * A payment still to come in the forms the future's words do not hold (15 Dec 2026, BC-1133): Farsi's present, which also says
     * "will pay" ("Kamran 500 پرداخت می‌کند", "می‌پردازد", "می‌دهند"), Bengali's "will pay / may pay" with "করবে" or "পারে" ("Kamran 500
     * পেমেন্ট করবে", "পরিশোধ করবে"), Sindhi's "is to give" ("ڏيڻ وارو"). They drafted "I got 500": money that has not moved. Their past
     * ("پرداخت کرد", "পেমেন্ট করেছে", "ڏنا") is not here and still drafts. [Hudhud]'s WILL_PAY reads the same words as "when will he pay".
     */
    internal val PAYS_AHEAD: List<String> = listOf(
        "می‌دهد", "میدهد", "میده", "می‌دهند", "میدهند", "می‌پردازد", "میپردازد", "می‌پردازند", "میپردازند", "پرداخت می‌کند", "پرداخت میکند",
        "پرداخت می‌کنند", "پرداخت میکنند", "پرداخت خواهند", "پرداخت خواهد", "انتظار پرداخت",
        "পেমেন্ট করবে", "পেমেন্ট করবেন", "পেমেন্ট করতে পারে", "পেমেন্ট দিতে পারে", "পরিশোধ করবে", "পরিশোধ করবেন", "পরিশোধ করতে পারে", "শোধ করবে",
        "ڏيڻ وارو", "ڏيڻ وارا", "ڏيڻ واري"
    )

    /**
     * The shop's own "I / we pay" in the same tenses (BC-1133, BC-323's rule: the shop's "I will pay" is never an entry): "من به Kamran
     * 500 پرداخت می‌کنم" drafted "I got 500", the wrong side as well as money not moved. Not in [PAYS_AHEAD]: it is no "when will HE pay".
     */
    internal val SHOP_PAYS_AHEAD: List<String> = listOf(
        "پرداخت می‌کنم", "پرداخت میکنم", "پرداخت می‌کنیم", "پرداخت میکنیم", "می‌پردازم", "میپردازم", "می‌پردازیم", "میپردازیم", "می‌دهم", "میدهم",
        "می‌دهیم", "میدهیم", "পেমেন্ট করব", "পেমেন্ট করবো", "পরিশোধ করব", "পরিশোধ করবো"
    )

    /** A payment still to come, said in a [PAYS_AHEAD] or [SHOP_PAYS_AHEAD] form (BC-1133): never an entry. */
    fun paysAhead(heard: String): Boolean = normalise(Digits.toLatin(heard)).let { saysAny(it, PAYS_AHEAD) || saysAny(it, SHOP_PAYS_AHEAD) }

    /**
     * Giving or taking as a habit (15 Dec 2026, BC-1136): "Kamran 500 deta hai", "Kamran roz 500 deta hai", "कामरान 500 देता है",
     * "کامران 500 دیتا ہے", "Kamran usually pays 500", "Kamran 500 diya karta tha" opened "I gave" or "I got" 500 — money that has not
     * moved. The past and the done still draft: "Kamran ne 500 diye", "500 de diye", "Kamran paid 500".
     * Not Indonesian's tenseless "bayar": the reviewed set holds "Ali Raza bayar lima ratus" as the entry it is (review_d, judged OK),
     * so "Kamran bayar 500" stays his payment; "Kamran 500 bayar" was only on the wrong side ([VoiceEntry]'s nameDoes).
     */
    fun paysAsHabit(heard: String): Boolean = saysAny(normalise(Digits.toLatin(heard)), HABIT_MOVES)

    /**
     * The way a habit clause moves money, said of its doer (15 Dec 2026, BC-1137): true when he GIVES as a habit ("Kamran har mahine
     * deta hai", "देता है", "دیتا ہے", "pays", "diya karta tha"), false when he TAKES ("leta hai", "لیتا", "takes"), null for neither or both.
     */
    fun habitGives(clause: String): Boolean? {
        val t = normalise(Digits.toLatin(clause))
        val takes = saysAny(t, HABIT_TAKES)
        val gives = saysAny(t, HABIT_MOVES.filter { it !in HABIT_TAKES })
        return if (gives == takes) null else gives
    }
    private val HABIT_TAKES = listOf("leta", "leti", "lete", "letay", "لیتا", "لیتی", "لیتے", "लेता", "लेती", "लेते", "takes", "liya karta",
        "liya karti", "liya karte", "لیا کرتا", "لیا کرتے", "लिया करता", "लिया करते")

    /** The present habit of giving, paying or taking, in each script ([paysAsHabit]). */
    private val HABIT_MOVES = listOf(
        "deta", "deti", "dete", "detay", "dety", "leta", "leti", "lete", "letay", "chukata", "chukati", "chukate", "lautata", "lautati",
        "lautate", "ada karta", "ada karti", "ada karte", "pay karta", "pay karti", "pay karte", "payment karta", "payment karti",
        "payment karte", "دیتا", "دیتی", "دیتے", "لیتا", "لیتی", "لیتے", "چکاتا", "چکاتی", "چکاتے", "ادا کرتا", "ادا کرتی", "ادا کرتے",
        "देता", "देती", "देते", "लेता", "लेती", "लेते", "चुकाता", "चुकाती", "चुकाते", "अदा करता", "अदा करती", "अदा करते",
        "pays", "gives", "takes", "usually pay", "always pay", "usually give", "always give",
        // The habit in the past ("used to give"): "Kamran 500 diya karta tha" drafted "I gave 500".
        "diya karta", "diya karti", "diya karte", "liya karta", "liya karti", "liya karte", "دیا کرتا", "دیا کرتی", "دیا کرتے", "لیا کرتا",
        "لیا کرتے", "दिया करता", "दिया करती", "दिया करते", "लिया करता", "लिया करते", "used to pay", "used to give"
    )

    /** A promise, a condition, a guess or money that has not moved, read in one clause ([promiseOnly]). */
    internal fun notAMove(clause: String): Boolean =
        saysCondition(clause) || saysFuture(clause) || paysAhead(clause) || paysAsHabit(clause) || moneyNotMoved(clause) || saysGuess(clause) || requestOnly(clause) ||
            sentADocument(clause) || debtNoteUnclear(clause) || reportedSpeech(clause) || (saysFor(clause) && !movesMoney(clause)) ||
            mayCome(clause) || maybeBefore(clause) || asksMessage(clause)

    /**
     * A message to be written ("Kamran ko message likho ke us par 1200 baqaya hai", "اكتب رسالة لتذكير كامران بأن عليه 1200", "Tuliskan pesan
     * untuk Kamran …"; 31 Dec 2026, BC-3946): the figure is what the message says, no money moved, yet "I gave 1200" was drafted. A clause that
     * says a move as well ("500 diye, message bhejo" said in one breath) is read as before.
     */
    internal fun asksMessage(clause: String): Boolean {
        val w = normalise(clause).split(' ').filter { it.isNotEmpty() }
        if (w.none { it in MESSAGE_WORDS }) return false
        // "Write a short polite message …", "Tuliskan pesan …": the sentence is the order itself, whatever the message is to say.
        if (w[0] in WRITE_WORDS && w.take(6).any { it in MESSAGE_WORDS }) return true
        return w.any { it in WRITE_WORDS } && !movesMoney(clause)
    }

    private val MESSAGE_WORDS: Set<String> by lazy {
        listOf("message", "msg", "sms", "messege", "paigham", "paighaam", "pegham", "reminder", "پیغام", "میسج", "संदेश", "सन्देश", "मैसेज", "پيغام", "ميسيج",
            "پیام", "رسالة", "رساله", "মেসেজ", "বার্তা", "pesan").map { normalise(it) }.toSet()
    }
    private val WRITE_WORDS: Set<String> by lazy {
        listOf("write", "draft", "compose", "send", "likho", "likh", "likhein", "likhen", "likhdo", "bhejo", "bhej", "لکھ", "لکھو", "لکھیں", "بھیجو", "بھیج",
            "लिख", "लिखो", "लिखें", "भेजो", "भेज", "لکو", "لکي", "لکي ڏيو", "موڪل", "موڪليو", "بنویس", "بنویسید", "بفرست", "اكتب", "اكتبي", "أرسل", "ارسل",
            "লিখে", "লেখো", "লিখুন", "পাঠাও", "পাঠিয়ে", "tulis", "tuliskan", "buatkan", "kirim", "kirimkan").map { normalise(it) }.toSet()
    }

    /**
     * A payment that MAY come, said with the bare subjunctive (15 Dec 2026, BC-1184): "کامران کل 500 دے", "कामरान कल 500 दे", "ho sakta
     * hai Kamran kal 500 de", "ممکن ہے کامران کل 500 دے", "کامران کل 500 دیں", "Kamran parson 500 de" — no "ga" ([saysFuture]) and no
     * "shayad" ([saysGuess]), so the learnt sense's entry label stood and drafted "I got 500". The clause ends on the bare verb of
     * giving, taking or sending ("de", "dein", "le", "lein", "bheje", "ada kare"; [MAY_VERBS]) and says a day ahead ("kal", "parson",
     * "agle", [DAY_AHEAD]) or a word of maybe ([MAYBE_PHRASES]): never an entry. A done payment has its own verb after the "de" ("Kamran
     * ne kal 500 de diye", "de gaya"), so the clause does not end on it. An order to the owner with the man marked ("Kamran ko kal 500
     * de", "Kamran se kal 500 le") is read as before.
     */
    internal fun mayCome(clause: String): Boolean {
        val t = normalise(Digits.toLatin(clause))
        val w = t.split(' ').filter { it.isNotEmpty() }
        val n = w.size
        if (n < 2) return false
        val ends = w[n - 1] in MAY_VERBS || (w[n - 1] in MAY_KARE && w[n - 2] in MAY_BEFORE_KARE)
        if (!ends || w.any { it in MAY_MARKED }) return false
        return w.any { it in DAY_AHEAD } || saysAny(t, MAYBE_PHRASES)
    }

    /**
     * A word of maybe said before the figure (15 Dec 2026, BC-1184, as "shayad" is read by [saysGuess]): "ho sakta hai Kamran ne kal
     * 500 diye", "ممکن ہے کامران نے 500 دیے", "हो सकता है कामरान ने 500 दिए" — a guess, never an entry. After the figure ("500 diye, ho
     * sakta hai …") it is its own clause, and the figure's clause drafts as before.
     */
    internal fun maybeBefore(clause: String): Boolean {
        val t = normalise(Digits.toLatin(clause))
        val figure = t.split(' ').indexOfFirst { x -> x.any { it.isDigit() } }
        if (figure < 0) return false
        val before = t.split(' ').take(figure).joinToString(" ")
        return before.isNotEmpty() && saysAny(before, MAYBE_PHRASES)
    }

    private val MAY_VERBS: Set<String> by lazy {
        listOf("de", "dey", "dy", "dein", "dain", "dain", "le", "ley", "lein", "lain", "bheje", "bhejay", "bhejey", "bhejen", "bhejein",
            "دے", "دیں", "لے", "لیں", "بھیجے", "بھیجیں", "दे", "दें", "ले", "लें", "भेजे", "भेजें").map { normalise(it) }.toSet()
    }
    private val MAY_KARE: Set<String> by lazy {
        listOf("kare", "karay", "karey", "karen", "karein", "کرے", "کریں", "करे", "करें").map { normalise(it) }.toSet()
    }
    private val MAY_BEFORE_KARE: Set<String> by lazy {
        listOf("ada", "payment", "jama", "wapas", "wapis", "ادا", "پیمنٹ", "جمع", "واپس", "अदा", "पेमेंट", "जमा", "वापस").map { normalise(it) }.toSet()
    }
    /** The man marked as the one given to or taken from: an order to the owner ("Kamran ko kal 500 de"), read as before. */
    private val MAY_MARKED: Set<String> by lazy {
        listOf("ko", "se", "کو", "سے", "को", "से", "ne", "نے", "ने").map { normalise(it) }.toSet()
    }
    private val DAY_AHEAD: Set<String> by lazy {
        listOf("kal", "kl", "parson", "parso", "parsoon", "parsun", "parsun", "agle", "aglay", "agli", "agla", "tomorrow", "کل", "پرسوں",
            "پرسو", "اگلے", "اگلی", "اگلا", "कल", "परसों", "परसो", "अगले", "अगली", "अगला").map { normalise(it) }.toSet()
    }
    private val MAYBE_PHRASES = listOf("ho sakta hai", "ho sakta he", "ho sakta h", "hosakta hai", "ho sakti hai", "ho sakte hain",
        "mumkin hai", "mumkin he", "ممکن ہے", "ہو سکتا ہے", "ہوسکتا ہے", "ہو سکتی ہے", "ہو سکتے ہیں", "हो सकता है", "हो सकती है",
        "हो सकते हैं", "मुमकिन है", "संभव है", "sambhav hai")

    /**
     * A man's words reported, with the shop's "maine" straight after his "kaha / bola / bataya" (the fourth review): "Kamran ne kaha
     * maine 500 de diye" is he says he paid, or the owner says he told him the shop paid — the words cannot tell. No entry; "Kamran ne
     * bola paise do, maine 500 de diye" (asked, then the shop gave) is not this shape.
     */
    internal fun reportedSpeech(clause: String): Boolean {
        val w = normalise(Digits.toLatin(clause)).split(' ')
        return w.indices.any { i ->
            w[i] in SPEECH_WORDS && i > 0 && ((0 until i).any { w[it] in NE_MARKS } || w[i] in SPEECH_NO_NE) && run {
                var k = i + 1
                while (k < w.size && w[k] in SPEECH_LINKS) k++
                k < w.size && (w[k] in SHOP_SELF_DOERS || (w[k] in SHOP_SELF_PRONOUNS && w.getOrNull(k + 1) in NE_MARKS))
            }
        }
    }

    private val SPEECH_WORDS: Set<String> by lazy {
        listOf("kaha", "kahaa", "bola", "bataya", "batlaya", "kehta", "keh", "kahta", "bolta", "کہا", "کہتا", "بولا", "بتایا", "कहा", "कहता", "बोला",
            "बताया").map { normalise(it) }.toSet()
    }
    private val SPEECH_LINKS: Set<String> by lazy {
        listOf("ke", "ki", "tha", "thi", "hai", "raha", "rha", "hain", "کہ", "تھا", "ہے", "कि", "था", "है").map { normalise(it) }.toSet()
    }
    /** "Kamran kehta hai maine 500 diye", "Kamran bola maine …": said without "ne". */
    private val SPEECH_NO_NE: Set<String> by lazy { listOf("kehta", "keh", "kahta", "bola", "bolta", "کہتا", "بولا", "कहता", "बोला").map { normalise(it) }.toSet() }
    private val NE_MARKS: Set<String> by lazy { listOf("ne", "nay", "ney", "ny", "nei", "nee", "نے", "ने").map { normalise(it) }.toSet() }
    private val SHOP_SELF_DOERS: Set<String> by lazy {
        listOf("maine", "mainne", "mene", "humne", "hamne", "مینے", "ہمنے", "मैंने", "मैने", "हमने", "maene", "mainay", "meine", "meny", "mainey",
            "mne", "mainy", "menay", "meney", "mayne", "mny", "hmne", "humny", "hamny", "humnay", "hamnay", "मेने").map { normalise(it) }.toSet()
    }
    private val SHOP_SELF_PRONOUNS: Set<String> by lazy { listOf("main", "mein", "hum", "ham", "میں", "ہم", "मैं", "हम").map { normalise(it) }.toSet() }

    /**
     * An Indonesian note of a debt whose side the words do not give (the fourth review, H1): "catat pembayaran utang 75000 untuk Naeem
     * Khan" (a payment of a debt, by whom?), "catat utang toko …" (the shop's own debt), "… untuk dibayar ke …", "… sudah lunas", an
     * instalment. No entry; the owner types it.
     */
    internal fun debtNoteUnclear(clause: String): Boolean {
        val w = normalise(clause).split(' ')
        // Only the shop said as the payer ("catat saya bayar utang …") keeps a side; any other word before "bayar" (a name the book may
        // hold, "gue", "toko", "mau", "janji", "minta", "sudah") is a side the words do not give (the sixth review, C6-7).
        // And only when nothing stands before that "saya" that turns it round (the seventh review, P-8, BC-998): "Kamran minta / suruh /
        // bilang saya bayar" (he asks, tells, says), "jangan saya bayar" (do not), "kalau saya bayar" (if), "ke saya bayar" (to me).
        val b = w.indexOf("bayar")
        if (b > 0 && w[b - 1] in setOf("saya", "aku", "kami", "kita") && w.getOrNull(b - 2) !in BEFORE_SAYA_UNCLEAR &&
            w.none { it in setOf("belum", "jangan", "kalau", "jika", "besok", "nanti", "akan", "mau") }) return false
        return w.any { it in setOf("catat", "catatkan", "mencatat", "tulis", "tuliskan") } && w.any { it in setOf("utang", "hutang") } &&
            w.any { it in setOf("bayar", "pembayaran", "pelunasan", "lunas", "dilunasi", "cicilan", "angsuran", "gue", "toko", "dibayar") }
    }

    private val BEFORE_SAYA_UNCLEAR = setOf("minta", "meminta", "suruh", "menyuruh", "disuruh", "bilang", "kata", "jangan", "kalau", "jika", "mau",
        "belum", "ke", "kepada", "sama", "dari", "supaya", "agar", "biar", "harus", "tolong")

    /**
     * Money said NOT to have arrived (14 Dec 2026, the independent review of BC-938, H1): "Kamran sent 500 but I did not receive it",
     * "he says he transferred 500, not received", "500 bheje par nahi mile". Read over the whole sentence by [promiseOnly]: the claim of
     * a sending is no entry while the shop says it never came.
     */
    /**
     * Money the shop says never arrived ([promiseOnly]; the third review, C-D): "Kamran paid 500 but I have not received it", "Kamran
     * sent 500 but I did not receive it", "500 bheje par nahi mile". Not when the thing not received is named right before it and is
     * not the money ("maal nahi mila", "receipt not received", "baqi nahi mile", "wapas nahi mile"): the payment said stands.
     */
    internal fun notReceivedOfTheMoney(heard: String): Boolean {
        if (!saysNotReceived(heard)) return false
        val t = normalise(Digits.toLatin(heard))
        val w = t.split(' ')
        val phrases = NOT_RECEIVED_PHRASES.map { normalise(it) }.filter { it.isNotEmpty() }
        for (i in w.indices) {
            val p = phrases.firstOrNull { ph -> ph.split(' ').let { q -> w.subList(i, minOf(w.size, i + q.size)) == q } } ?: continue
            // Back over fillers ("abhi tak", "usko", "paise") to the thing named; a figure right before it is the money itself.
            var k = i - 1
            while (k >= 0 && w[k] in OBJECT_FILLERS && w[k] !in OBJECT_JOINS) k--
            if (k >= 0 && w[k] in NOT_RECEIVED_OBJECT) return false
            // English names it after the verb: "did not receive the goods", "has not received his receipt" (the fourth review, M1).
            var j = i + p.split(' ').size
            while (j < w.size && j < i + p.split(' ').size + 3 && w[j] in OBJECT_FILLERS) j++
            // ("the goods money", "his balance payment", "the receipt and the money": the money itself, the fifth review H-1.)
            if (j < w.size && w[j] in NOT_RECEIVED_OBJECT && (j + 1 until minOf(w.size, j + 5)).none { w[it] in MONEY_AFTER_OBJECT }) return false
            return true
        }
        return false
    }

    private val NOT_RECEIVED_OBJECT: Set<String> by lazy {
        listOf("maal", "mal", "saman", "samaan", "goods", "stock", "receipt", "raseed", "rasid", "baqi", "baaki", "baki", "wapas", "wapis",
            "delivery", "parcel", "bori", "boriyan", "rest", "remaining", "balance", "change", "bill", "receipts", "مال", "سامان", "رسید", "باقی", "واپس", "माल", "सामान", "रसीद", "बाकी", "बाक़ी", "वापस")
            .map { normalise(it) }.toSet()
    }

    private val OBJECT_JOINS = setOf("lekin", "magar", "but", "and", "aur", "par")
    private val MONEY_AFTER_OBJECT: Set<String> by lazy {
        listOf("money", "payment", "amount", "paise", "paisay", "raqam", "rupees", "rs", "ke", "ka", "پیسے", "رقم", "पैसे", "रकम").map { normalise(it) }.toSet()
    }

    private val OBJECT_FILLERS = setOf("abhi", "tak", "bhi", "to", "yet", "still", "usko", "usay", "use", "unko", "mujhe", "paise", "paisay",
        "the", "his", "her", "my", "any", "lekin", "magar", "but", "and", "aur")

    /** A paper is what was sent, with no figure in its clause ("bill bheja", "sent the invoice"); [promiseOnly]'s paper across clauses. */
    private fun paperSent(clause: String): Boolean {
        val w = normalise(Digits.toLatin(clause)).split(' ')
        return w.any { it in SEND_WORDS } && w.indices.any { j ->
            w[j] in DOCUMENT_WORDS && w.getOrNull(j + 1) !in FOR_A_PAPER_AFTER && (maxOf(0, j - 3) until j).none { k -> w[k] in FOR_A_PAPER_BEFORE }
        }
    }

    fun saysNotReceived(heard: String): Boolean {
        val t = normalise(Digits.toLatin(heard))
        return t.isNotEmpty() && saysAny(t, NOT_RECEIVED_PHRASES)
    }

    private val NOT_RECEIVED_PHRASES = listOf("did not receive", "didn t receive", "didnt receive", "not received", "have not received",
        "haven t received", "never received", "not yet received", "did not get it", "didn t get it", "not reached", "has not reached",
        "nahi mile", "nahi mila", "nahi mili", "nahin mile", "nahin mila", "nahi pohanche", "nahi pohancha", "nahi pahunche",
        "abhi tak nahi aaye", "نہیں ملے", "نہیں ملا", "नहीं मिले", "नहीं मिला")

    /**
     * A paper sent, not money (the review of BC-938, H2): "I sent Kamran an invoice of 500", "invoice sent to Kamran 500", "Kamran ko
     * 12000 ki quotation sent ki", "statement bheja". With a verb of sending and a word for a document in the same clause, the figure is
     * the paper's, so no entry is drafted.
     */
    internal fun sentADocument(clause: String): Boolean {
        val w = normalise(Digits.toLatin(clause)).split(' ')
        // Only with the figure in the same clause (the paper's figure), and only when the paper is what was sent, not what money was
        // sent FOR (the second review, H-2): "bill ke 500 bheje", "500 bheje bill ke", "500 for the bill" are money.
        if (w.none { t -> t.any { it.isDigit() } } || w.none { it in SEND_WORDS }) return false
        return w.indices.any { j ->
            w[j] in DOCUMENT_WORDS && w.getOrNull(j + 1) !in FOR_A_PAPER_AFTER &&
                (maxOf(0, j - 3) until j).none { k -> w[k] in FOR_A_PAPER_BEFORE }
        }
    }

    /** "bill ke 500", "bill ka", "invoice wale": the figure is paid against the paper. */
    private val FOR_A_PAPER_AFTER: Set<String> by lazy {
        listOf("ke", "ka", "wale", "walay", "wali", "کے", "کا", "والے", "के", "का", "वाले").map { normalise(it) }.toSet()
    }

    /** "for the bill", "against invoice", "for his bill". */
    private val FOR_A_PAPER_BEFORE: Set<String> by lazy { setOf("for", "against", "towards", "untuk") }

    private val SEND_WORDS: Set<String> by lazy {
        listOf("sent", "send", "sends", "sending", "transferred", "bheja", "bheji", "bheje", "bhej", "bhejo", "share", "shared", "بھیجا",
            "بھیجی", "بھیجے", "भेजा", "भेजी", "भेजे").map { normalise(it) }.toSet()
    }

    private val DOCUMENT_WORDS: Set<String> by lazy {
        listOf("invoice", "invoices", "bill", "bills", "quotation", "quote", "statement", "message", "msg", "sms", "reminder", "receipt",
            "whatsapp", "pdf", "challan", "parchi", "ledger", "report", "انوائس", "بل", "رسید", "میسج", "इनवॉइस", "बिल", "रसीद",
            "मैसेज").map { normalise(it) }.toSet()
    }

    /**
     * Money asked for, not handed over (14 Dec 2026, BC-939): "Tahir ne 500 manga", "Tahir ne 500 maange", "طاہر نے 500 مانگے",
     * "ताहिर ने 500 माँगे", "Tahir asked for 500". A request word with no verb of money moving in the same clause is no entry; "500
     * mang ke liye" (asked and took) still drafts, because "liye" moves the money ([movesMoney]).
     */
    internal fun requestOnly(clause: String): Boolean {
        val t = normalise(Digits.toLatin(clause))
        if (t.isEmpty()) return false
        val asks = t.split(' ').any { it in REQUEST_SET } || saysAny(t, REQUEST_PHRASES)
        // Asked and refused (the third review, C-B): "Kamran ne 500 mange maine mana kar diya", "maine taal diya": the "diya" of a
        // refusal moves no money.
        if (asks && saysAny(t, REFUSALS)) return true
        if (movesMoney(clause)) return false
        return asks
    }

    private val REFUSALS = listOf("mana kar", "mana kiya", "mana kardiya", "inkar", "inkaar", "taal diya", "taal di", "tal diya", "taal gaya",
        "refused", "declined", "said no", "nahi diye", "nahi diya", "nahin diye", "nahi de", "gave him nothing", "gave nothing", "kuch nahi",
        "phone kaat", "bhaga diya", "jawab de diya", "time diya", "time de diya", "منع کر", "انکار", "ٹال دیا", "नहीं दिए", "मना कर", "इनकार",
        "टाल दिया")

    private val REQUEST_SET: Set<String> by lazy {
        listOf("manga", "maanga", "mangay", "mange", "maange", "mangi", "maangi", "mangey", "maangay", "requested",
            "chahiye", "chahie", "chahye", "chaiye", "chahiyen", "چاہیے", "چاہئے", "चाहिए", "चाहिये",
            "mangta", "maangta", "mangti", "maangti", "mangte", "maangte", "mangne", "maangne", "mutalba", "talab", "demand", "demanded",
            "demands", "wants", "needs", "مانگتا", "مانگتی", "مانگتے", "مطالبہ", "मांगता", "माँगता", "मांगती", "माँगती", "मांगते",
            "مانگا", "مانگے", "مانگی", "مانگیں", "माँगा", "मांगा", "माँगे", "मांगे", "माँगी", "मांगी",
            "চাইল", "চেয়েছে", "চাইলো", "minta", "meminta").map { normalise(it) }.toSet()
    }

    private val REQUEST_PHRASES = listOf("asked for", "asking for", "asks for", "mang raha", "mang rahi", "mang rahe", "maang raha",
        "mang rha", "mang rhi", "mang rhe", "asked me for", "asked us for",
        "maang rahe", "mang ke gaya", "مانگ رہا", "मांग रहा", "माँग रहा")

    /**
     * A guess said about money, not a fact ([promiseOnly], BC-898, the review's L3): "Kamran must have paid 500 yesterday", "shayad 500
     * diye", "शायद 500 दिए", "شاید 500 دیے", "হয়তো 500 দিয়েছে", "probably paid", "lagta hai 500 diye". Never an entry.
     */
    fun saysGuess(heard: String): Boolean {
        val t = normalise(Digits.toLatin(heard))
        return t.isNotEmpty() && (t.split(' ').any { it in GUESS_SET } || saysAny(t, GUESS_PHRASES))
    }

    private val GUESS_SET: Set<String> by lazy {
        listOf("shayad", "shaayad", "shaid", "probably", "maybe", "perhaps", "شاید", "شايد", "शायद", "হয়তো", "সম্ভবত", "mungkin",
            "ربما").map { normalise(it) }.toSet()
    }

    private val GUESS_PHRASES = listOf("must have", "might have", "may have", "could have", "should have", "lagta hai", "lagta he",
        "لگتا ہے", "लगता है")

    /**
     * The clauses of [heard] for [promiseOnly]: cut after a comma, a semicolon or a full stop of any script, and before a joining word,
     * "baqi"/"balance", or a condition or time word, so each figure is read with its own verb.
     */
    internal fun moneyClauses(heard: String): List<String> {
        val latin = Digits.toLatin(heard)
        val out = ArrayList<String>()
        val cur = StringBuilder()
        val said = latin.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        for ((i, raw) in said.withIndex()) {
            val w = normalise(raw)
            if (cur.isNotEmpty() && cur.any { it.isDigit() } && w in LATER_START && normalise(said[i - 1]) in MOVE_VERBS && cur.none { it == '?' }) {
                // "500 udhaar diya kal wapas karega" (BC-3735, R8d-26): what was given is done; what he will do with it is another clause, though no
                // comma was said. Only a start of time or return, with a verb still to come and no "not" after it.
                val rest = said.drop(i).joinToString(" ")
                if (saysFuture(rest) && !NotWords.said(rest)) { out += cur.toString(); cur.clear() }
            }
            if (cur.isNotEmpty() && (w in CLAUSE_JOINS || w in IF_SET || w in IF_START || w in BALANCE_START)) {
                out += cur.toString(); cur.clear()
            }
            if (cur.isNotEmpty()) cur.append(' ')
            cur.append(raw)
            if (raw.last() in CLAUSE_END_MARKS) { out += cur.toString(); cur.clear() }
        }
        if (cur.isNotEmpty()) out += cur.toString()
        return out
    }

    /** The words a promise after a finished giving starts with ([moneyClauses]). */
    private val LATER_START: Set<String> by lazy {
        listOf("kal", "parson", "wapas", "wapis", "agle", "agli", "jald", "jaldi", "baad", "wo", "woh", "کل", "پرسوں", "واپس", "اگلے", "جلد", "جلدی", "وہ", "कल", "परसों", "वापस", "अगले", "जल्दी", "वह", "वो").map { normalise(it) }.toSet()
    }

    private val CLAUSE_END_MARKS = setOf(',', '\u060C', ';', '\u061B', '\u06D4', '\u0964', '\u0965', '.', '!', '?', '\u061F')

    private val CLAUSE_JOINS: Set<String> by lazy {
        listOf("aur", "and", "phir", "then", "lekin", "magar", "but", "اور", "پھر", "لیکن", "مگر", "और", "फिर", "लेकिन", "मगर", "আর",
            "তারপর", "কিন্তু", "এবং", "tapi", "lalu").map { normalise(it) }.toSet()
    }

    /** Words a time or condition clause starts with, beyond "if": "jab", "jaise", "when", "as soon as" ([moneyClauses]). */
    private val IF_START: Set<String> by lazy {
        listOf("jab", "jaise", "when", "as", "جب", "جیسے", "जब", "जैसे", "যখন").map { normalise(it) }.toSet()
    }

    /** "Baqi", "balance", "remaining": what is left is its own clause ([moneyClauses]). */
    private val BALANCE_START: Set<String> by lazy {
        listOf("baqi", "baki", "baaki", "bakaya", "baqaya", "balance", "remaining", "باقی", "بقایا", "बाकी", "बकाया", "বাকি")
            .map { normalise(it) }.toSet()
    }

    /** "If" in the nine languages ([saysCondition]); Arabic's "لو" is also "please" and stays out. */
    private val IF_SET: Set<String> by lazy {
        listOf("if", "agar", "agr", "اگر", "اگہ", "اگه", "अगर", "यदि", "যদি", "জদি", "جيڪڏهن", "جيكڏهن", "إذا", "اذا",
            "jika", "jikalau", "kalau", "apabila", "unless").map { normalise(it) }.toSet()
    }

    /** Conditions said in more than one word ([saysCondition]). */
    private val IF_PHRASES = listOf("in case", "as soon as", "jaise hi", "जैसे ही", "جیسے ہی", "jab bhi", "जब भी", "جب بھی")

    /** "If possible", "if you can": a polite order, never a condition on money ([saysCondition]). */
    private val IF_POLITE_PHRASES = listOf("if possible", "if you can", "if you could", "agar ho sake", "agar mumkin ho", "اگر ہو سکے",
        "اگر ممکن ہو", "अगर हो सके", "अगर मुमकिन हो", "अगर संभव हो")

    fun moneyNotMoved(heard: String): Boolean {
        val t = normalise(Digits.toLatin(heard))
        return t.isNotEmpty() && (moveDenied(t) || stillOwed(t))
    }

    /**
     * The shop itself will pay or give (Marhala 1, BC-323): "I will pay Ali tomorrow", "main kal Ali ko dunga", "میں دوں گا",
     * "मैं दूँगा", Sindhi "ڏيندس", Bengali "দেব", Arabic "سأدفع", Farsi "می‌دهم" / "خواهم داد", Indonesian "saya akan bayar". The shop's
     * own payment still to make, never the day a customer pays it (the Radar's question). Sindhi, Bengali, Farsi, Arabic: native read.
     */
    fun shopWillPay(heard: String): Boolean {
        val t = normalise(Digits.toLatin(heard))
        val said = t.split(' ')
        // "He keeps saying 'I'll pay next week' — when will he pay?": a customer's own words quoted beside his third person are his promise.
        if (t.isEmpty() || saysAny(t, HE_WILL_GIVE)) return false
        return saysAny(t, SHOP_WILL_PAY) || said.any { it in SHOP_WILL_WORDS } ||
            said.any { w -> SHOP_WILL_ENDS.any { e -> w.endsWith(e) && w.length > e.length } }
    }

    private val SHOP_WILL_PAY = listOf(
        "i will pay", "i will give", "i ll pay", "i ll give", "we will pay", "we will give", "we ll pay", "we ll give", "i shall pay",
        "will i pay", "will i give", "will we pay", "will we give", "shall i pay", "should i pay",
        "dunga", "dungi", "doonga", "doongi", "dun ga", "doon ga", "dun gi", "doon gi", "chukaunga", "chukaungi", "bhejunga", "bhejungi",
        "دوں گا", "دوں گی", "دونگا", "دونگی", "दूंगा", "दूंगी", "दूँगा", "दूँगी", "दे दूंगा",
        "سأدفع", "سأعطي", "سأسدد", "سندفع", "سنعطي", "سنسدد",
        "میدهم", "می دهم", "می‌دهم", "خواهم داد", "خواهم پرداخت", "میپردازم", "می پردازم", "می‌پردازم",
        "saya akan bayar", "saya akan membayar", "saya akan kasih", "akan saya bayar", "kami akan bayar"
    )

    /**
     * Bengali's "I will give", matched as the whole word: [saysAny] lets a Bengali word carry its endings, and "দেবে" (he will give,
     * "কবে দেবে?") is "দেব" with one — the customer's promise, not the shop's.
     */
    private val SHOP_WILL_WORDS = setOf("দেব", "দেবো", "দিব", "দিবো").map { normalise(it) }.toSet()

    /** The customer's "he / she will give" ([shopWillPay] gives way to it). */
    private val HE_WILL_GIVE = listOf("dega", "degi", "de ga", "de gi", "देगा", "देगी", "دے گا", "دیگا", "دے گی", "دیگی", "will he pay",
        "will she pay", "will he give", "he will pay", "she will pay", "ڏيندو", "দেবে", "سيدفع", "سيعطي", "میدهد", "می دهد", "می‌دهد")

    /** Sindhi's "I / we will give, pay, send" by its ending (ڏيندس, ڏينداسين, موڪليندس). */
    private val SHOP_WILL_ENDS = listOf("يندس", "ينداسين").map { normalise(it) }

    /** A giving or taking denied ([moneyNotMoved], BC-321). */
    internal fun moveDenied(t: String): Boolean = saysAny(t, NOT_PAID) || saysAny(t, NOT_MOVED) || NotWords.movedNot(t)

    /** A sum still owed, either way ([moneyNotMoved], BC-322). */
    internal fun stillOwed(t: String): Boolean =
        saysAny(t, TO_GIVE) || saysAny(t, TO_GET) || saysAny(t, OWED_STILL) || saysAny(t, OWES_ME)

    /**
     * "Not", as it stands beside a verb of giving or taking, and the verbs that carry it (Farsi, Bengali). Not "nai" (Roman Urdu's "new")
     * nor "tak" (Indonesian's "not", Roman Urdu's "until": "aaj tak 500 diye" moved money). Sindhi, Bengali, Farsi, Arabic: native read.
     */
    private val NOT_MOVED = listOf(
        "nahi", "nahin", "nhi", "na diye", "na diya", "na di", "na liye", "na liya", "na li", "never", "not", "didn t", "didnt",
        "hasn t", "hasnt", "haven t", "havent", "doesn t", "won t",
        "نہیں", "نہ", "نه", "ڪونه", "नहीं", "नही", "ना", "না", "tidak", "belum", "gak", "nggak", "لم", "لا",
        "نداد", "ندادم", "ندادند", "ندادیم", "نداده", "نگرفت", "نگرفتم", "نگرفتند", "نگرفته", "نپرداخت", "نپرداختم", "نپرداختند", "نپرداخته",
        "দেয়নি", "দেননি", "দিইনি", "দিনি", "নেয়নি", "নেননি", "নিইনি", "পাইনি", "পায়নি", "করেনি"
    )

    /** A debt said with its person, beyond the side lists' words (BC-322). Sindhi, Bengali, Farsi and Arabic need a native read. */
    private val OWED_STILL = listOf(
        "owes", "owe", "owed", "have to pay", "have to give", "have to get", "have to receive", "has to pay", "has to give",
        // Must and should (9 Dec 2026, BC-892): "Bilal must pay 400" opened "I gave 400". Still owed, as "has to pay" was.
        "must pay", "must give", "must return", "should pay", "should give", "needs to pay", "need to pay", "needs to give",
        "dene chahiye", "dena chahiye", "deni chahiye", "dene chahiyen", "lene chahiye", "dena padega", "dene padenge", "deni padegi",
        "देने चाहिए", "देना चाहिए", "देनी चाहिए", "लेने चाहिए", "देना पड़ेगा", "देने पड़ेंगे", "देनी पड़ेगी", "देना होगा", "देने होंगे",
        "دینے چاہئیں", "دینا چاہیے", "دینے چاہیے", "دینا پڑے گا", "دینے پڑیں گے", "دینا ہوگا",
        "chukana", "chukane", "chukani",
        "بدهکارم", "بدهکاریم", "بدهکاره", "طلب دارم", "طلب داریم", "طلبکارم", "طلبکاریم",
        "harus bayar", "harus membayar", "harus terima", "harus menerima", "berutang", "berhutang",
        "দিতে হবে", "নিতে হবে", "পেতে হবে"
    )

    /** Whether [w] (normalised) is a weekday a "last" may stand before ("jumme" of "pichle jumme"). */
    internal fun isWeekdayWord(w: String): Boolean = w in WEEKDAY_OF

    private class Spans(val window: Window?, val unsupported: Boolean)

    /**
     * "Kal" is yesterday and tomorrow alike in Urdu and Hindi (and the Urdu script's "کل کی/کا/کے" with it): in a sentence whose verb is
     * in the future ([saysFuture]: "Kal Ali ko 500 dunga", "kal dega", "कल दूँगा") it is tomorrow, a day ahead the book has no span for —
     * never yesterday's span (26 Nov 2026, BC-354: the promise was answered "as it stands now", a note for a span he cannot give). A word
     * that is yesterday alone ("yesterday", "guzishta roz", "أمس", "دیروز", "গতকাল", "kemarin") keeps the span whatever the verb says.
     */
    private fun kalIsTomorrow(t: String, heard: String): Boolean = !saysAny(t, YESTERDAY_ONLY) && saysFuture(heard)

    /** The words of [YESTERDAY] that are never tomorrow: all but "kal" and its Urdu-script and Hindi spellings. */
    private val YESTERDAY_ONLY by lazy {
        val either = listOf("kal", "کل کی", "کل کا", "کل کے", "कल").map { normalise(it) }.toSet()
        YESTERDAY.filter { normalise(it) !in either }
    }

    private val NO_SPAN = Spans(null, false)
    private val NOT_OURS = Spans(null, true)

    private fun spans(heard: String): Spans {
        val t = normalise(heard)
        if (t.isEmpty()) return NO_SPAN
        // A festival framed as a span first: "Eid se aaj tak" holds "aaj tak" and is still no span he tells (17 Nov 2026).
        if (framedEvent(t)) return NOT_OURS
        // The whole book first: "aaj tak" holds the word "aaj" and is not today.
        if (saysAny(t, EVER)) return Spans(Window.ALL_TIME, false)
        if (isEventSpan(t)) return NOT_OURS
        val counted = countedSpans(heard)
        val half = saysAny(t, HALF_YEAR)
        if (counted.isNotEmpty() || half) {
            // Six months, said alone, is the six months up to today. Any other count, "ago", "the first 6 months", a span ahead,
            // a fiscal year, or six months with another span beside it ("is saal ke pichle 6 mahine") is none we tell.
            val six = if (counted.isEmpty()) half else counted.size == 1 && counted[0].sixMonths
            val alone = !saysAny(t, THIS_YEAR) && !saysAny(t, LAST_YEAR) && !saysAny(t, WEEK) && !saysAny(t, TODAY) &&
                !saysAny(t, YESTERDAY) && !saysAny(t, NEXT) && !saysAny(t, FISCAL) && (half || !saysAny(t, YEAR))
            return if (six && alone) Spans(Window.LAST_6_MONTHS, false) else NOT_OURS
        }
        // A span ahead ("agle mahine ki bikri", "next week") is no span of the book at all.
        val ahead = saysAny(t, NEXT) && (saysAny(t, MONTH) || saysAny(t, WEEK) || saysAny(t, YEAR))
        if (saysAny(t, FISCAL) || saysAny(t, DAY_BEFORE) || ahead) return NOT_OURS
        val year = saysAny(t, YEAR)
        val last = saysAny(t, LAST) && lastIsUnits(t)
        val window = when {
            saysAny(t, LAST_YEAR) || (last && year) -> Window.LAST_YEAR
            year || saysAny(t, THIS_YEAR) -> Window.THIS_YEAR
            last && saysAny(t, MONTH) -> Window.LAST_MONTH
            last && saysAny(t, WEEK) -> Window.LAST_WEEK
            saysAny(t, WEEK) -> Window.THIS_WEEK
            saysAny(t, TODAY) -> Window.TODAY
            saysAny(t, YESTERDAY) && !kalIsTomorrow(t, heard) -> Window.YESTERDAY
            saysAny(t, MONTH) -> Window.THIS_MONTH
            saysAny(withoutGreeting(t), PARTS) -> Window.TODAY
            // "Ab tak" is only the whole book when no other span is said: "aaj ab tak" is today so far.
            saysAny(t, EVER_SO_FAR) -> Window.ALL_TIME
            else -> null
        }
        return if (window == null) NO_SPAN else Spans(window, false)
    }

    /**
     * Whether a "last" of [t] is the month's, the week's or the year's own (R8b-03): beside it, or with one little word between. "Kamran ki last
     * payment is mahine" and "how much did he last pay this month" ask this month; "is" or "this" straight before the unit settles it.
     */
    private fun lastIsUnits(t: String): Boolean {
        val w = t.split(' ')
        val units = w.indices.filter { i -> saysAny(w[i], MONTH) || saysAny(w[i], WEEK) || saysAny(w[i], YEAR) }
        if (units.isEmpty()) return true
        if (units.all { w.getOrNull(it - 1) in THIS_ONE }) return false
        return units.any { u -> w.getOrNull(u - 1) !in THIS_ONE && (u - 2..u + 2).any { k -> k != u && k in w.indices && saysAny(w[k], LAST) } }
    }
    private val THIS_ONE by lazy { listOf("is", "iss", "isi", "this", "اس", "اسی", "इस", "इसी", "এই", "هن", "این", "هذا", "ini").map { normalise(it) }.toSet() }

    /**
     * "The last ten days", "pichle 2 hafte" (2 Jan 2027, [MeantSaid]): how many days and how many months back to now; null for any other count
     * ("10 days ago", "the first 6 months", a span ahead, two counts).
     */
    internal fun lastCount(heard: String): Pair<Int, Int>? {
        val c = countedSpans(heard).singleOrNull() ?: return null
        val t = normalise(heard)
        if (c.ago || c.first || c.n.isNaN() || c.n < 1 || c.n > 400 || c.n % 1.0 != 0.0 || saysAny(t, NEXT) || !saysAny(t, LAST)) return null
        val n = c.n.toInt()
        return when (c.unit) { SpanUnit.DAY -> n to 0; SpanUnit.WEEK -> 7 * n to 0; SpanUnit.MONTH -> 0 to n; SpanUnit.YEAR -> 0 to 12 * n }
    }

    private enum class SpanUnit { DAY, WEEK, MONTH, YEAR }

    /** [n] of a [unit]: "pichle 6 mahine" is 6 of MONTH. NaN is a figure written in several words ("twenty six"). */
    private class Counted(val n: Double, val unit: SpanUnit, val ago: Boolean, val first: Boolean) {
        val sixMonths: Boolean get() = n == 6.0 && unit == SpanUnit.MONTH && !ago && !first
    }

    private val DIGIT_THEN_LETTER = Regex("(\\d)(\\p{L})")

    private fun unitOf(token: String): SpanUnit? = when {
        saysAny(token, UNIT_DAY) -> SpanUnit.DAY
        saysAny(token, UNIT_WEEK) -> SpanUnit.WEEK
        saysAny(token, UNIT_MONTH) -> SpanUnit.MONTH
        saysAny(token, UNIT_YEAR) -> SpanUnit.YEAR
        else -> null
    }

    /**
     * Every count of days, weeks, months or years the sentence says: a figure (in any script's digits, or one of the number
     * words of the nine languages) straight before the unit's word, or Arabic's dual in the unit itself. The figure is
     * taken as it is written: a count made of several words is NaN, so "twenty six months" is never six.
     */
    private fun countedSpans(heard: String): List<Counted> {
        val spaced = DIGIT_THEN_LETTER.replace(Digits.toLatin(heard), "\$1 \$2")
        val raw = PUNCT.replace(spaced, " ").split(SPACES).filter { it.isNotEmpty() }
        if (raw.isEmpty()) return emptyList()
        val said = raw.map { normalise(it) }
        fun numberAt(j: Int): Double? {
            if (j < 0) return null
            val s = said[j]
            if (s.isNotEmpty() && s.all { it in '0'..'9' }) return s.toDoubleOrNull()
            return COUNT_WORDS[s] ?: VoiceEntry.countWord(raw[j])
        }
        val out = ArrayList<Counted>(1)
        for (i in said.indices) {
            val dual = DUALS[said[i]]
            val unit = dual ?: unitOf(said[i]) ?: continue
            val n = if (dual != null) 2.0 else (numberAt(i - 1) ?: continue)
            // Where the figure stands: the word before the unit, or the unit itself when it is Arabic's dual.
            val figureAt = if (dual != null) i else i - 1
            val compound = dual == null && numberAt(i - 2) != null
            val before = said.getOrNull(figureAt - 1)
            val after = said.getOrNull(i + 1)
            val ago = (after != null && after in AGO_AFTER) || (before != null && before in AGO_BEFORE)
            val first = (before != null && before in FIRST_BEFORE) || (after != null && after in FIRST_AFTER)
            out.add(Counted(if (compound) Double.NaN else n, unit, ago, first))
        }
        return out
    }

    fun classify(heard: String): Kind? {
        val t = normalise(heard)
        if (t.isEmpty()) return null
        return when {
            // BC-1341 (16 Dec 2026, engine batch E): the benefit word of a thing ("is report ka kya faida hai") is no profit ([benefitOf]).
            saysAny(t, PROFIT) && benefitOf(heard) == null -> Kind.PROFIT_MONTH
            saysAny(t, EXPIRING) -> Kind.EXPIRING
            // The shop owner's own late payment said of himself (4 Dec 2026, BC-661): "maine der se paise diye" is no figure — never
            // who pays the shop late, never what anybody owes.
            ownLatePay(t) -> null
            // A count of people or products (4 Dec 2026, D61, BC-668): "kitne udhaar wale customer hain" asks how many, never rupees.
            tallyOf(heard) != null -> null
            // Not paid TO somebody (16 Nov 2026, audit T10): "kis ko aaj tak nahi diya", "kis supplier ko nahi diya" are whom
            // the shop has not paid — its payables, never who has not paid the shop.
            saysAny(t, NOT_PAID) -> if (unpaidByTheShop(t)) Kind.TO_GIVE else Kind.NOT_PAID
            // Those who pay late (2 Dec 2026, BC-624): "der se paise dene wale", "customers late to pay", "jo late dete hain" — the
            // customers who owe the shop and are slow (D49: not paid), never the shop's to give by the word "dene" or "pay".
            latePayers(t) -> Kind.NOT_PAID
            // Those who are to give the shop ("mera udhaar dene walon ke naam", "aaj paise dene wale", "mujhe dene walon ki ginti"): the
            // doers of "dene", never the shop's own to give (BC-734). "Na dene walon" is the not-paid. A supplier or "X ko dene wale" is not.
            giversNamed(t) -> if (saysAny(t, listOf("na dene", "nahi dene", "nahin dene", "ना देने", "نہ دینے"))) Kind.NOT_PAID else Kind.TO_GET
            // Whose debt it is, by the grammar (2 Dec 2026, BC-620..BC-622): "X ke zimme" (X owes), "mere zimme" (I owe), "mera
            // udhaar" (my own debt), "maine qarz liya" (I borrowed) / "maine qarz diya" (I lent). Before any keyword of a side or a
            // party: "mere suppliers ke zimme kitne paise hain" is what the suppliers owe the shop, whatever the word "supplier".
            grammarOwes(t) == Owes.OTHERS -> when {
                saysAny(t, LEAST) -> Kind.WHO_OWES_LEAST
                saysAny(t, MOST) -> Kind.WHO_OWES_MOST
                else -> Kind.TO_GET
            }
            grammarOwes(t) == Owes.SHOP -> Kind.TO_GIVE
            // BC-1344 (16 Dec 2026): the largest dues and which customer holds them ("sab se bara bakaya kis gahak ka hai", "which customer
            // carries the largest dues") is who owes the most — never the to-get total and never the biggest buyer ([duesMostAsked]).
            duesMostAsked(heard) -> Kind.WHO_OWES_MOST
            // The smallest first (15 Nov 2026): Indonesian's "paling sedikit" holds the word "paling" of "most", and the balance, the debtor
            // and "-nya" are the debt's own words beside a least.
            saysAny(t, LEAST) && (owedToUs(t) || saysAny(t, LEAST_DEBT)) && !owedByTheShop(t) -> Kind.WHO_OWES_LEAST
            // "Sab se zyada kis ko dena hai" is whom the shop owes most: the shop's payables, not who owes it most.
            saysAny(t, MOST) && saysAny(t, TO_GIVE) && !owedToTheShop(t) -> Kind.TO_GIVE
            // "Kisi ne sabse zyada paise dene hain" says "dene" and somebody else gives: who owes the shop most (14 Nov 2026).
            saysAny(t, MOST) && owedToUs(t) && !supplierOwed(t) -> Kind.WHO_OWES_MOST
            // "Whose money is with me" (16 Nov 2026, audit T10): the shop's own debt said without a word of giving.
            saysAny(t, MY_DEBT) && !owedToTheShop(t) && !saysAny(t, TO_GET) -> Kind.TO_GIVE
            // BC-1342 (16 Dec 2026): a sales DOCUMENT with no word of an amount is the documents, never the sales figure ([salesDocumentOf]).
            saysAny(t, SALES) && salesDocumentOf(heard) == null ->
                if (saysAny(t, TODAY) || windowOf(heard) == Window.TODAY) Kind.SALES_TODAY else Kind.SALES_MONTH
            // Which way the money is owed, by who gives (14 Nov 2026, the owner's sentences): "kis kis ne mera paisa dena
            // hai" says "dena" but somebody else gives — the shop's to get; "mera qarz", "supplier ka baqaya" are what the
            // shop owes — its to give.
            // Said by its whole shape (17 Nov 2026): somebody will give "to me" ("log mujhe kitna denge"), the shop's own payment still
            // to make ("kul adaigi kitni baqi hai"). Before the words of giving, which "denge" and "adaigi" are not.
            owedToMe(t) -> Kind.TO_GET
            // 14 Dec 2026 (BC-941): "mujhe kitne paise milne hain" (money still to come to the shop), "maine ... ka paisa dabaya hua hai".
            getsMoney(t) -> Kind.TO_GET
            // "udhaar chukane wale kaun hain" (the third review, M-C): those who pay back are the shop's debtors.
            saysAny(t, CHUKANE_WALE) -> Kind.TO_GET
            shopHolds(t) -> Kind.TO_GIVE
            payDue(t) -> Kind.TO_GIVE
            saysAny(t, TO_GIVE) -> if (owedToTheShop(t)) Kind.TO_GET else Kind.TO_GIVE
            // BC-1343 (16 Dec 2026): what is "left" is money only with a word of money or debt or a person ([leftNotMoney]).
            (saysAny(t, TO_GET) || saysAny(t, DEBT)) && leftNotMoney(heard) == null -> if (owedByTheShop(t)) Kind.TO_GIVE else Kind.TO_GET
            else -> null
        }
    }

    // ------------------------------------------------------------------------------------------------ engine batch E, 16 Dec 2026

    /** What a benefit word is said of ([benefitOf]): the app, the assistant, or another thing. */
    enum class BenefitOf { APP, ASSISTANT, THING }

    /**
     * BC-1341 (16 Dec 2026, engine batch E, D15-20): the benefit / use word ("faida", "fayda", "فائدہ", "फायदा") said OF something that
     * is not the shop's own money: "is app ka kya faida hai" (the app), "tumhara kya faida hai" (the assistant), "is report ka kya faida
     * hai", "backup lene ka faida kya hai", "yeh khaad ka kya fayda hai" (a thing). The rules read every one as the month's profit, and
     * only a sense at 0.99 or more hid it. Null — the profit, as before — when the shop's money is asked: a word of how much ("kitna"),
     * the past of making it ("hua", "mila"), a span ("is mahine"), a figure, or the owner of the benefit is the shop, the owner himself
     * or a span ("dukaan ka faida", "mera faida", "is mahine ka faida"); and when another profit word is said ("munafa", "profit").
     * A sentence with no owner of the benefit at all ("faida batao") is the profit, as before.
     */
    fun benefitOf(heard: String): BenefitOf? {
        val t = normalise(heard)
        if (!saysAny(t, BENEFIT) || saysAny(t, PROFIT.filter { it !in BENEFIT })) return null
        if (saysAny(t, BENEFIT_MONEY_FRAME) || windowOf(heard) != null || unsupportedSpan(heard) || spanWordsIn(t).isNotEmpty() ||
            t.any { it.isDigit() }) return null
        val said = t.split(' ')
        val at = said.indexOfFirst { w -> BENEFIT_KEYS.any { k -> w == k } }
        if (at < 0) return null
        // "the faida of this app": the owner after an English "of".
        if (said.getOrNull(at + 1) == "of") return ownerKind(said.drop(at + 2).filter { it !in OF_SKIP })
        // Persian: "فایده این گزارش" (the benefit of this report), the owner after the benefit and its "this".
        if (said.getOrNull(at + 1) in FA_THIS) return ownerKind(said.drop(at + 2))
        var j = at - 1
        while (j >= 0 && said[j] in BENEFIT_SKIP) j--
        val before = said.getOrNull(j) ?: return null
        if (before in YOUR_OWN) return BenefitOf.ASSISTANT
        if (before in THIS_OWN) return BenefitOf.THING
        // Persian: "این برنامه چه فایده‌ای دارد" (what benefit does this program have): the owner straight before, the verb "has" after.
        if (said.drop(at + 1).any { it in FA_HAS }) return ownerKind(said.subList(0, j + 1).reversed())
        if (before !in GENITIVE) return null
        return ownerKind(said.subList(0, j).reversed())
    }

    /** The owner of a benefit, its nearest word first: the shop, the owner or a span (null: the profit), the app, the assistant, a thing. */
    private fun ownerKind(nearestFirst: List<String>): BenefitOf? {
        val near = nearestFirst.firstOrNull() ?: return null
        if (near in SHOP_OWNERS || spanWordsIn(near).isNotEmpty()) return null
        // "Roshan Khata app ka", "is application ka": the app said within the owner's last two words.
        // Sindhi's "اپ" is the app (and reads as "آپ", you), but "بيڪ اپ" is the backup, a feature (BC-1354).
        if (near in APP_WORDS && nearestFirst.getOrNull(1) in BACK_WORDS) return BenefitOf.THING
        val app = nearestFirst.take(2).indices.any { i -> nearestFirst[i] in APP_WORDS && nearestFirst.getOrNull(i + 1) !in BACK_WORDS }
        if (app || (near in KHATA_WORD && nearestFirst.getOrNull(1) in ROSHAN_WORD)) return BenefitOf.APP
        if (near in YOU_OWNERS) return BenefitOf.ASSISTANT
        return BenefitOf.THING
    }

    private val BENEFIT = listOf("faida", "fayda", "faaida", "faidah", "faydah", "faaidah", "faide", "fayde", "faaide", "faiday", "faidey",
        "fayday", "فائدہ", "فائدے", "फायदा", "फायदे", "فائدو", "فائدا", "فائدي")
    private val BENEFIT_KEYS: Set<String> by lazy { BENEFIT.map { normalise(it) }.toSet() }

    /** Whether [w] (a word as Hudhud splits it) is a benefit word (BC-1341). */
    internal fun isBenefitWord(w: String): Boolean = normalise(w) in BENEFIT_KEYS

    /**
     * BC-1354 (16 Dec 2026, engine batch G, D15-20): the benefit of a screen or a feature of the app is that screen's help page — "cashbook ka
     * kya faida hai", "is report ka kya faida hai", "backup rakhne ka faida kya hai", "ڪيش بڪ جو ڪهڙو فائدو آهي". The page's key, or null
     * when the benefit is not a THING's ([benefitOf]) or no word of a feature is said ("yeh khaad ka kya fayda hai": no page, no figure).
     * The first feature word of the table found in the sentence decides; the owner confirms the answers (D15-20).
     */
    fun benefitPageOf(heard: String): String? {
        if (benefitOf(heard) != BenefitOf.THING) return null
        val t = normalise(heard)
        return FEATURE_PAGES.firstOrNull { (words, _) -> saysAny(t, words) }?.second
    }

    private val FEATURE_PAGES: List<Pair<List<String>, String>> = listOf(
        listOf("cashbook", "cash book", "کیش بک", "کیشبک", "कैशबुक", "कैश बुक", "ڪيش بڪ", "ڪيشبڪ") to "intro_cashbook",
        listOf("backup", "back up", "بیک اپ", "بیکاپ", "बैकअप", "बैक अप", "بيڪ اپ", "بيڪاپ") to "intro_backup",
        listOf("report", "reports", "riport", "رپورٹ", "رپورٹس", "रिपोर्ट", "ريپورٽ", "رپورٽ") to "screen_sales_report",
        listOf("counter", "pos", "کاؤنٹر", "काउंटर", "ڪائونٽر") to "intro_counter",
        listOf("invoice", "invoices", "انوائس", "इनवॉइस", "انوائيس") to "intro_documents",
        listOf("cheque", "cheques", "check book", "چیک", "चेक", "چيڪ") to "intro_cheques",
        listOf("qist", "aqsaat", "installment", "installments", "قسط", "اقساط", "किस्त", "قسطون") to "intro_plans",
        listOf("follow up", "followup", "reminder", "reminders", "یاد دہانی", "फॉलो अप", "रिमाइंडर") to "intro_followup",
        listOf("calculator", "کیلکولیٹر", "कैलकुलेटर", "ڪيلڪيوليٽر") to "screen_calc",
        listOf("zakat", "zakaat", "زکوۃ", "زکوٰۃ", "ज़कात", "जकात", "زڪوات") to "screen_zakat",
        listOf("poster", "posters", "پوسٹر", "पोस्टर", "پوسٽر") to "screen_posters",
        listOf("insights", "insight") to "screen_insights",
        listOf("cash flow", "cashflow", "کیش فلو", "कैश फ्लो") to "screen_cashflow",
        listOf("expiry", "ایکسپائری", "एक्सपायरी") to "intro_expiry",
        listOf("staff", "عملہ", "اسٹاف", "स्टाफ", "اسٽاف") to "intro_staff",
        listOf("app lock", "lock", "لاک", "लॉक") to "faq_lock",
        listOf("recycle bin", "bin", "ری سائیکل") to "screen_bin",
        listOf("duplicate", "duplicates", "merge", "ڈپلیکیٹ", "مرج", "डुप्लीकेट", "मर्ज", "ڊپليڪيٽ") to "screen_duplicates",
        listOf("radar", "ریڈار", "रडार", "ريڊار") to "intro_radar",
        listOf("rate list", "rates list", "ریٹ لسٹ", "रेट लिस्ट") to "screen_rates",
        listOf("qr", "qr code", "کیو آر") to "intro_customer_qr",
    )

    /** The shop's money asked beside a benefit word: how much, made or got, a total (BC-1341). */
    private val BENEFIT_MONEY_FRAME = listOf("kitna", "kitni", "kitne", "kitnay", "ktna", "how much", "کتنا", "کتنی", "کتنے", "कितना", "कितनी",
        "कितने", "hua", "hui", "hue", "huwa", "hoa", "howa", "huya", "ہوا", "ہوئی", "ہوئے", "हुआ", "हुई", "हुए", "mila", "mili", "mile", "ملا",
        "ملی", "ملے", "मिला", "मिली", "मिले", "kamaya", "kamai", "کمایا", "कमाया", "total", "kul", "ٹوٹل", "کل", "टोटल", "कुल",
        // More or less, and which: "kis cheez par faida zyada hai" ranks the goods by profit.
        "zyada", "ziada", "zyaada", "jyada", "kam", "more", "most", "less", "least", "kis", "kaunsi", "konsi", "kaunsa", "which", "زیادہ", "کم",
        "کس", "कौनसी", "ज्यादा", "कम", "किस", "बेशी",
        // Sindhi (BC-1354): how much, made or got, more, which.
        "ڪيترو", "ڪيترا", "ڪيتري", "ٿيو", "مليو", "ڪمايو", "وڌيڪ", "گهٽ", "ڪهڙي", "ڪهڙين")

    /** Little words between the owner and the benefit word ("is app ka KYA faida hai"). */
    private val BENEFIT_SKIP: Set<String> by lazy { listOf("kya", "kia", "kiya", "koi", "asal", "asli",
        "کیا", "کوئی", "اصل", "क्या", "कोई", "असल", "असली", "چه", "چی", "ڪهڙو", "ڪهڙا", "ڪو", "ڪا").map { normalise(it) }.toSet() }
    private val OF_SKIP: Set<String> by lazy { setOf("the", "this", "that", "a", "an", "your", "my") }
    private val FA_THIS: Set<String> by lazy { listOf("این", "آن", "اين").map { normalise(it) }.toSet() }
    private val FA_HAS: Set<String> by lazy { listOf("دارد", "داره", "دارند").map { normalise(it) }.toSet() }
    private val GENITIVE: Set<String> by lazy { listOf("ka", "ki", "ke", "kay", "se", "say", "par", "pe", "per", "کا", "کی", "کے", "سے",
        "پر", "پہ", "का", "की", "के", "से", "पर", "पे", "جو", "جي", "جا").map { normalise(it) }.toSet() }
    /** "Your" — the assistant's own ("tumhara kya faida hai"). */
    private val YOUR_OWN: Set<String> by lazy { listOf("tumhara", "tumhari", "tumhare", "tera", "teri", "tere", "aapka", "aapki", "aapke",
        "apka", "apki", "your", "تمہارا", "تمہاری", "تمہارے", "تیرا", "تیری", "آپکا", "آپکی", "तुम्हारा", "तुम्हारी", "तुम्हारे", "तेरा",
        "तेरी", "आपका", "आपकी", "आपके").map { normalise(it) }.toSet() }
    /** "Its", "of this": a thing just named ("iska kya faida hai"). */
    private val THIS_OWN: Set<String> by lazy { listOf("iska", "iski", "iske", "uska", "uski", "uske", "isska", "esska", "jiska",
        "اسکا", "اسکی", "اسکے", "اُسکا", "इसका", "इसकी", "इसके", "उसका", "उसकी", "उसके", "जिसका").map { normalise(it) }.toSet() }
    /** The shop, the owner himself, his trade or goods: their benefit is the shop's profit ("dukaan ka faida", "mera faida"). */
    private val SHOP_OWNERS: Set<String> by lazy { listOf("mera", "meri", "mere", "hamara", "hamari", "hamare", "apna", "apni", "apne",
        "dukaan", "dukan", "dokan", "shop", "store", "business", "karobar", "kaarobar", "karobaar", "biznes", "sale", "sales", "bikri",
        "maal", "mal", "saude", "sauda", "kaam", "dhanda", "dhandha",
        "میرا", "میری", "میرے", "ہمارا", "ہماری", "ہمارے", "اپنا", "اپنی", "اپنے", "دکان", "دوکان", "کاروبار", "بزنس", "سیل", "مال", "سودے", "دھندا",
        "मेरा", "मेरी", "मेरे", "हमारा", "हमारी", "हमारे", "अपना", "अपनी", "अपने", "दुकान", "कारोबार", "बिजनेस", "बिज़नेस", "सेल", "माल",
        "धंधा", "धंधे", "منهنجو", "منهنجي", "منهنجا", "اسان", "اسانجو", "دڪان", "ڪاروبار", "وڪرو").map { normalise(it) }.toSet() }
    private val APP_WORDS: Set<String> by lazy { listOf("app", "apps", "application", "aplikasi", "apk", "software", "roshankhata", "ایپ",
        "ایپلیکیشن", "اپلیکیشن", "ऐप", "एप", "ऐप्प", "एप्प", "एप्लिकेशन", "ऐप्लिकेशन", "एप्लीकेशन", "অ্যাপ", "برنامه", "اپلیکیشن", "اپ", "نرم‌افزار", "تطبيق").map { normalise(it) }.toSet() }
    private val BACK_WORDS: Set<String> by lazy { listOf("back", "بيڪ", "بیک", "بک", "बैक").map { normalise(it) }.toSet() }
    private val KHATA_WORD: Set<String> by lazy { listOf("khata", "khaata", "کھاتہ", "کھاتا", "खाता").map { normalise(it) }.toSet() }
    private val ROSHAN_WORD: Set<String> by lazy { listOf("roshan", "روشن", "रोशन").map { normalise(it) }.toSet() }
    /** The assistant named as the owner: "aap ka", "tum se", "Hudhud ka". */
    private val YOU_OWNERS: Set<String> by lazy { listOf("aap", "ap", "tum", "tu", "hudhud", "hudhad", "you", "آپ", "تم", "تو", "ہدہد",
        "आप", "तुम", "तू", "हुदहुद").map { normalise(it) }.toSet() }

    /** What a sales document asks ([salesDocumentOf]): invoices made, or receipts (the counter's tickets). */
    enum class SalesDocument { INVOICES, RECEIPTS }

    /**
     * BC-1342 (16 Dec 2026, engine batch E): a document noun with a word of sales ("faktur penjualan", "sales invoices", "فواتير المبيعات",
     * "sale bill", "nota penjualan") asks for the documents — how many were made — not the sales figure, unless a word of an amount is
     * said ("nilai faktur penjualan", "total of the sales invoices", "مبلغ فواتير المبيعات", "kitne paise"), which keeps the sales amount.
     * The rules read the sales total on firm ground, and only a sense at 0.99 or more turned it (heardout-type rows lost under 10 of 11
     * re-learnings in window 3).
     */
    fun salesDocumentOf(heard: String): SalesDocument? {
        val t = normalise(heard)
        if (!saysAny(t, SALES) || saysAny(t, DOC_AMOUNT)) return null
        return when {
            saysAny(t, DOC_INVOICES) -> SalesDocument.INVOICES
            saysAny(t, DOC_RECEIPTS) -> SalesDocument.RECEIPTS
            else -> null
        }
    }

    /**
     * BC-1352: a sales document with a word of its amount — "total of sales invoices this week", "sales invoices ka total", "nilai faktur
     * penjualan minggu ini": the documents' money, the sales figure. Never "how many" (a count) and never a supplier's or a purchase's bill.
     */
    fun salesDocumentMoney(heard: String): Boolean {
        val t = normalise(heard)
        return saysAny(t, SALES) && saysAny(t, DOC_AMOUNT) && (saysAny(t, DOC_INVOICES) || saysAny(t, DOC_RECEIPTS)) && !saysAny(t, DOC_COUNTED)
    }

    private val DOC_COUNTED = listOf("how many", "number of", "berapa banyak", "كم عدد", "কয়টি", "কতগুলো", "purchase", "purchases", "supplier",
        "suppliers", "khareed", "kharid", "pembelian")

    private val DOC_INVOICES = listOf("invoice", "invoices", "faktur", "fatura", "factor", "bill", "bills", "challan", "chalan", "فاتورة",
        "فواتير", "فاتوره", "فاکتور", "فاکتورها", "فاکتورهای", "فاکتوری", "انوائس", "انوائسز", "بل", "بلز", "چالان", "बिल", "बिलों", "इनवॉइस", "इनवॉयस", "चालान",
        "বিল", "ইনভয়েস", "চালান")
    private val DOC_RECEIPTS = listOf("nota", "struk", "kwitansi", "receipt", "receipts", "rasid", "raseed", "raseedein", "رسید", "رسیدیں",
        "إيصال", "ايصال", "إيصالات", "ايصالات", "رسيد", "رسیدها", "रसीद", "रसीदें", "রসিদ")
    /** Words of an amount beside a sales document: the money of the documents, the sales figure. */
    private val DOC_AMOUNT = listOf("nilai", "jumlah uang", "total", "totalnya", "amount", "value", "worth", "how much", "kitna", "kitne paise",
        "kitni raqam", "paise", "paisa", "raqam", "rupay", "rupees", "rupaye", "kul", "مبلغ", "مجموع", "إجمالي", "اجمالي", "قيمة", "قیمت", "مبلغ کل",
        "جمع", "رقم", "پیسے", "کتنا", "ٹوٹل", "کل", "روپے", "रकम", "पैसे", "कितना", "कुल", "टोटल", "रुपये", "টাকা", "মোট", "পরিমাণ")

    /**
     * BC-1344 (16 Dec 2026, engine batch E): a superlative, a noun of dues and which / who — "sab se bara bakaya kis gahak ka hai",
     * "gahakon mein se kis ka udhaar sab se bhaari hai", "which customer carries the largest dues", "who has the biggest outstanding
     * balance", "সবচেয়ে বড় বাকি কোন গ্রাহকের": who owes the shop the most. The rules read the to-get total (by the dues word) or the
     * biggest buyer (by "sab se bara" and the customer), and only a sense at 0.99 or more hid it. Never with a supplier, the shop's own
     * debt, a word of giving by the shop or a least.
     */
    fun duesMostAsked(heard: String): Boolean {
        val t = normalise(heard)
        if (!saysAny(t, DUES_NOUNS) || !(saysAny(t, MOST) || saysAny(t, DUES_SUPER)) || !saysAny(t, DUES_WHO)) return false
        if (saysAny(t, LEAST) || saysAny(t, SUPPLIER_SIDE) || saysAny(t, MY_DEBT) || saysAny(t, DUES_NOT_CUSTOMER)) return false
        // A verb of taking ("sab se zyada udhaar kis ne liya"): who TOOK the most credit, the ranking's own (MOST_CREDIT), not the balance.
        if (t.split(' ').any { it in TOOK } || saysAny(t, BUYS)) return false
        if (saysAny(t, TO_GIVE) && !owedToTheShop(t)) return false
        return grammarOwes(t) != Owes.SHOP
    }

    private val DUES_NOUNS = listOf("baqaya", "bakaya", "baqaaya", "udhaar", "udhar", "udhaar", "qarz", "karz", "dues", "debt", "debts",
        "outstanding", "owed", "owes", "owing", "utang", "utangnya", "piutang", "piutangnya", "tunggakan", "بقایا", "بقایہ", "ادھار", "قرض",
        "बकाया", "उधार", "कर्ज", "क़र्ज़", "বাকি", "পাওনা", "ধার", "دين", "ديون", "مديونية", "بدهی", "بدهکاری", "اڌار", "بقايا",
        // BC-1349 E8 (19 Dec 2026): Farsi "debtor" ("بزرگترین بدهکار کیست": who is the biggest debtor).
        "بدهکار")
    private val DUES_SUPER = listOf("largest", "heaviest", "greatest", "maximum", "highest", "biggest", "bara", "bada", "bari", "badi", "baray",
        "bhaari", "bhari", "bhaary", "زیادہ", "بڑا", "بڑی", "بڑے", "بھاری", "बड़ा", "बड़ी", "बड़े", "भारी", "সবচেয়ে বড়", "বড়", "أكبر", "اكبر",
        "أعلى", "بزرگترین", "بیشترین", "paling besar", "terbesar", "paling banyak", "وڏو", "وڏي")
    private val DUES_WHO = listOf("kis", "kiska", "kiski", "kiske", "kaun", "kon", "konsa", "kaunsa", "which", "who", "whose", "کس", "کون",
        "کسکا", "किस", "किसका", "कौन", "কোন", "কার", "কে", "أي", "اي", "من", "siapa", "mana", "کدام", "چه کسی", "ڪنهن", "ڪير", "کیست")
    /** Dues that are not a customer's to the shop: a bank's, a loan taken, the staff's. */
    private val DUES_NOT_CUSTOMER = listOf("bank", "loan", "staff", "salary", "tankhwah", "mulazim", "بینک", "تنخواہ", "ملازم", "बैंक",
        "तनख्वाह", "कर्मचारी", "بنک", "وام", "pinjaman", "gaji", "karyawan")

    /**
     * A word of money, of debt, of a money side or of a money figure said as itself (engine batch E, BC-1348): "paise", "udhaar", "baqaya",
     * "dene", "lene", "sale", "munafa", "not paid", "balance", "payment". A money figure of the sense over a help page, or for a list of
     * people, needs one.
     */
    fun moneyWordSaid(heard: String): Boolean {
        val t = normalise(heard)
        return saysAny(t, PROFIT) || saysAny(t, NOT_PAID) || saysAny(t, DEBT) || saysAny(t, SALES) || saysAny(t, TO_GIVE) || saysAny(t, TO_GET) ||
            saysAny(t, MONEY_WORDS) || saysAny(t, LEFT_MONEY) || saysAny(t, DUES_NOUNS) || saysAny(t, PAYING_WORDS)
    }

    /**
     * BC-1351 (16 Dec 2026, engine batch G): everyday words of paying and of money in Sindhi and Indonesian, which the lists above (grown
     * from Urdu, Hindi, English and Arabic rows) missed — "ڪهڙا گراهڪ دير سان ڏين ٿا" (which customers pay late), "pelanggan mana yang
     * telat bayar". Only [moneyWordSaid] reads them. Sindhi's helper "ڏيو" / "ڏئي" / "ڏي" ("ٻڌائي ڏيو": tell me) is not here, nor any
     * word "ڏينهن" (day) could be taken for: the list is matched by whole words.
     */
    private val PAYING_WORDS = listOf("ڏيڻ", "ڏين", "ڏنا", "ڏنو", "ڏنيون", "ڏيڻا", "ڏيڻو", "ڏيڻي", "ڏيندا", "ڏيندو", "ڏيندي", "ڏيندڙ", "ادا", "ادائگي",
        "ادائيگي", "پئسا", "پيسا", "پئسو", "رقم", "اوڌر", "اڌار", "قرض", "بقايا", "وصولي",
        "bayar", "membayar", "dibayar", "telat bayar", "terlambat bayar", "pembayaran", "melunasi", "dilunasi", "lunas", "uang", "duit",
        "cicilan", "angsuran", "tagihan", "utang", "hutang", "piutang", "setoran")

    /** Which party group's list is asked ([partyListOf]). */
    enum class PartyList { CUSTOMERS, SUPPLIERS }

    /**
     * BC-1348 (16 Dec 2026, engine batch E): a request for the LIST of a party group with no word of money — "show the customers list",
     * "gahakon ki list dikhao", "تمام گاہکوں کی فہرست دکھاؤ", "daftar pelanggan" — is the people list, never a money figure (the shipped
     * sense put NOT_PAID or TO_GET there over a help page). With a word of money or debt ("jinhon ne paise nahi diye un ki list") it is
     * not this.
     */
    fun partyListOf(heard: String): PartyList? {
        val t = normalise(heard)
        if (!saysAny(t, LIST_WORDS) || moneyWordSaid(heard) || saysAny(t, LIST_QUALIFIER)) return null
        val customers = saysAny(t, CUSTOMER_GROUP)
        val suppliers = saysAny(t, SUPPLIER_GROUP)
        return when {
            customers && !suppliers -> PartyList.CUSTOMERS
            suppliers && !customers -> PartyList.SUPPLIERS
            else -> null
        }
    }

    /** A relative clause or a "not": the list of SOME of them ("jo gahak ab nahi aate un ki list" is the lapsed customers' page). */
    private val LIST_QUALIFIER = listOf("jo", "jin", "jinhon", "jinho", "jis", "jinke", "jinki", "jinka", "who", "whom", "which", "that", "nahi",
        "nahin", "not", "جو", "جن", "جنہوں", "جس", "نہیں", "जो", "जिन", "जिन्होंने", "जिस", "नहीं", "যারা", "যে", "না", "الذين", "التي", "الذي", "لا", "لم",
        "که", "yang", "tidak", "belum", "جيڪي", "جن", "نه")
    private val LIST_WORDS = listOf("list", "lists", "listing", "fehrist", "fehrast", "farhist", "فہرست", "لسٹ", "लिस्ट", "सूची", "फेहरिस्त",
        "তালিকা", "লিস্ট", "قائمة", "قائمه", "لیست", "فهرست", "daftar", "senarai", "لسٽ", "فهرست")
    private val CUSTOMER_GROUP = listOf("customers", "customer", "gahak", "gahakon", "gaahak", "grahak", "grahakon", "clients", "client",
        "buyers", "گاہک", "گاہکوں", "گراہک", "ग्राहक", "ग्राहकों", "গ্রাহক", "গ্রাহকদের", "কাস্টমার", "কাস্টমারদের", "الزبائن", "زبائن",
        "العملاء", "عملاء", "مشتریان", "مشتری", "pelanggan", "گراهڪ", "گراهڪن", "کسٹمر", "کسٹمرز", "कस्टमर")
    private val SUPPLIER_GROUP = listOf("suppliers", "supplier", "dealers", "dealer", "vendors", "vendor", "سپلائر", "سپلائرز", "ڈیلر",
        "सप्लायर", "डीलर", "সাপ্লায়ার", "সরবরাহকারী", "الموردين", "موردين", "مورد", "تامین کنندگان", "تامین کننده", "pemasok", "سپلائر")

    /** What is "left" when it is not money ([leftNotMoney]): work still to do, or goods still in stock. */
    enum class LeftOf { WORK, GOODS }

    /**
     * BC-1343 (16 Dec 2026, engine batch E): "baqi / bacha / left / remaining" is money still due only with a word of money or debt or a
     * person; said of work ("kitne kaam baqi hain", "what tasks are left") or of goods and their units ("كم كرتون شاي باقي", "kitni
     * boriyan baqi hain") it is that work or that stock. Null: the money, as before (a bare "kitna baqi hai" still asks it).
     */
    fun leftNotMoney(heard: String): LeftOf? {
        val t = normalise(heard)
        if (!saysAny(t, LEFT_WORDS)) return null
        if (saysAny(t, DEBT.filter { it !in LEFT_WORDS }) || saysAny(t, TO_GET) || saysAny(t, TO_GIVE) || saysAny(t, LEFT_MONEY) ||
            saysAny(t, LEFT_PERSON) || otherDoer(t)) return null
        return when {
            saysAny(t, LEFT_WORK) -> LeftOf.WORK
            saysAny(t, LEFT_GOODS) -> LeftOf.GOODS
            else -> null
        }
    }

    private val LEFT_WORDS = listOf("baqi", "baaqi", "baki", "baaki", "باقی", "बाकी", "बाक़ी", "bacha", "bachi", "bache", "bachay", "بچا",
        "بچی", "بچے", "बचा", "बची", "बचे", "left", "remaining", "remain", "remains", "sisa", "tersisa", "متبقي", "تبقى", "متبقیہ", "مانده",
        "باقیمانده", "রয়ে গেছে")
    private val LEFT_MONEY = listOf("paisa", "paise", "pese", "paisay", "raqam", "rakam", "rupay", "rupaye", "rupees", "rs", "money", "cash",
        "amount", "balance", "payment", "adaigi", "hisaab", "hisab", "khata", "پیسہ", "پیسے", "رقم", "روپے", "کیش", "بیلنس", "حساب", "کھاتہ",
        "ادائیگی", "पैसा", "पैसे", "रकम", "रुपये", "कैश", "बैलेंस", "हिसाब", "खाता", "টাকা", "পয়সা", "مبلغ", "دين", "uang",
        "duit", "pul", "پول", "پیسا", "ٽڪا", "پئسا", "پيسا", "فلوس")
    private val LEFT_PERSON = listOf("customer", "customers", "gahak", "gahakon", "grahak", "supplier", "suppliers", "kis", "kis ka", "kis ki",
        "kaun", "who", "whose", "گاہک", "گاہکوں", "سپلائر", "کس", "کون", "ग्राहक", "सप्लायर", "किस", "कौन", "زبون", "عميل", "عملاء", "مورد",
        "pelanggan", "siapa", "مشتری")
    private val LEFT_WORK = listOf("kaam", "kam kaaj", "task", "tasks", "work", "job", "jobs", "chores", "todo", "to do", "کام", "काम",
        "কাজ", "عمل", "مهام", "مهمة", "کار", "kerja", "pekerjaan", "tugas")
    private val LEFT_GOODS = listOf("maal", "stock", "stok", "goods", "items", "item", "bori", "boriyan", "bag", "bags", "bori", "carton",
        "cartons", "packet", "packets", "kilo", "kg", "unit", "units", "piece", "pieces", "dabba", "dabbay", "tin", "bottle", "bottles",
        "اسٹاک", "سٹاک", "بوری", "بوریاں", "کارٹن", "پیکٹ", "کلو", "ڈبے", "बोरी", "बोरियां", "माल", "स्टॉक", "पैकेट", "किलो",
        "كرتون", "كراتين", "كيس", "أكياس", "اكياس", "شوال", "علبة", "علب", "قطعة", "مخزون", "بضاعة", "kardus", "karung", "barang", "stok",
        "بسته", "کارتن", "کیسه", "جنس", "মাল", "বস্তা", "প্যাকেট", "স্টক")

    /**
     * Somebody else is the one who gives: "kis ne dena hai", "logon ne dene hain", "who owes me", and a name before "ne"
     * ("Zaid ne dene hain": Zaid gives, the shop gets).
     */
    private fun owedToTheShop(t: String): Boolean = saysAny(t, OTHERS_GIVE) || otherDoer(t) || owedToMe(t)

    /**
     * Somebody will give the money to the shop (17 Nov 2026): "to me" beside a giving verb in the future — "log mujhe kitna denge",
     * "लोग मुझे कुल कितना देंगे", "how much will people pay me", "berapa yang akan dibayar orang ke saya", "مردم چقدر به من می‌دهند".
     * The future is needed: "mujhe kitna dena hai" is what the shop has to give.
     */
    internal fun owedToMe(t: String): Boolean =
        (saysAny(t, TO_ME) && saysAny(t, WILL_GIVE)) || saysAny(t, OWED_TO_ME) ||
            (saysAny(t, listOf("pay me", "pay us", "give me money")) && saysAny(t, listOf("will")))
            || othersHoldMine(t)
            || (saysAny(t, MY_SHARE) && !saysAny(t, MY_DEBT) && !saysAny(t, TO_GIVE))

    /**
     * My money held by others (23 Nov 2026, BC-240): "logon ke paas mere kitne paise hain", "mera kitna paisa logon ke paas phansa hua
     * hai", "لوگوں کے پاس میرے کتنے پیسے ہیں" — what the shop is owed, said by who holds it. Until then only Hudhud's learnt sense
     * placed it, and another shuffle of the same bank read two such sentences as what the shop owes. The money must be "mine" and the
     * holder somebody else; "mere paas logon ke paise" (theirs with me) is the shop's own debt ([MY_DEBT]) and is never this.
     */
    private fun othersHoldMine(t: String): Boolean =
        (saysAny(t, OTHERS_HOLD) || saysAny(t, DETAINED) || stuckBn(t)) && saysAny(t, MINE) && (saysAny(t, MONEY_WORDS) || saysAny(t, BN_MONEY)) && !saysAny(t, MY_DEBT)

    /** Bengali "lying / stuck out there": "বাজারে আমার কত টাকা পড়ে আছে" (14 Dec 2026, BC-941; the bank held "আটকে আছে" but not this). */
    private fun stuckBn(t: String): Boolean = saysAny(t, listOf("পড়ে আছে", "পরে আছে", "পড়ে রয়েছে", "আটকে আছে")) &&
        // Not money lying WITH the shop or in its own till (the third review, M-E): "আমার কাছে লোকের কত টাকা পড়ে আছে", "আমার ক্যাশে".
        !saysAny(t, listOf("আমার কাছে", "আমাদের কাছে")) &&
        // Whole words only (the fourth review, M3): "দোকানের" (the shop's) is not "দোকানে" (in the shop).
        t.split(' ').none { it in BN_TILL }

    private val BN_TILL: Set<String> by lazy { listOf("ক্যাশে", "দোকানে", "ড্রয়ারে", "ড্রয়ারে").map { normalise(it) }.toSet() }
    private val BN_MONEY = listOf("টাকা", "পয়সা")

    /**
     * "Mere hisse ka kitna baqi hai": what is left of my share is money owed to the shop (25 Nov 2026, H4: a retrained sense put it on the
     * other side). The side is what the sentence says (Marhala 1, 25 Nov 2026, BC-320): with a word of giving ("mere hisse ka kitna dena
     * baqi hai", "how much of my share do I still have to pay") it is the shop's to give — the share read it as to get, whatever the
     * sentence said ([owedToMe]). Sindhi, Bengali, Arabic, Farsi and Indonesian said the same bare share with the sense alone, and two
     * of them the other way; their words need a native read.
     */
    private val MY_SHARE = listOf("mere hisse", "mera hissa", "my share", "میرے حصے", "میرا حصہ", "मेरे हिस्से", "मेरा हिस्सा",
        "منهنجي حصي", "منهنجو حصو", "আমার ভাগের", "আমার ভাগ", "আমার অংশের", "আমার অংশ", "حصتي", "نصيبي", "سهم من", "سهمم",
        "bagian saya", "bagianku", "jatah saya")

    private val OTHERS_HOLD = listOf(
        "logon ke paas", "logo ke paas", "logon ke pas", "logon par", "logo par", "logon pe", "logo pe", "logon ki taraf",
        "customers ke paas", "customer ke paas", "gahakon ke paas", "grahakon ke paas", "bazaar mein", "bazar mein", "baazar mein",
        "market mein", "market me",
        "لوگوں کے پاس", "لوگوں پر", "لوگوں کی طرف", "گاہکوں کے پاس", "بازار میں", "مارکیٹ میں",
        "लोगों के पास", "लोगों पर", "लोगों की तरफ", "ग्राहकों के पास", "बाजार में", "बाज़ार में", "मार्केट में",
        // 25 Nov 2026: "my money is stuck outside" — the holder is "outside", somebody else.
        "bahar phansa", "bahar phansi", "bahar laga", "bahar lagi", "باہر پھنسا", "باہر پھنسی", "باہر لگا", "باہر لگی", "बाहर फंसा", "बाहर फंसी", "बाहर लगा", "बाहर लगी"
    )
    private val MINE = listOf("mera", "mere", "meri", "میرا", "میرے", "میری", "मेरा", "मेरे", "मेरी", "আমার", "আমাদের")
    private val MONEY_WORDS = listOf("paisa", "paise", "pese", "paisay", "raqam", "rakam", "پیسہ", "پیسے", "رقم", "पैसा", "पैसे", "रकम", "रक़म")

    private val TO_ME = listOf("mujhe", "mujhay", "mjhe", "mujhko", "hamein", "hamen", "humein", "humen", "hume", "مجھے", "ہمیں", "আমাকে", "আমাদের", "मुझे",
        "हमें", "मुझको", "مون کي", "اسان کي", "ke saya", "kepada saya", "ke kami", "kepada kami", "به من", "به ما")
    private val WILL_GIVE = listOf("denge", "dega", "degi", "dengay", "dein ge", "dain ge", "de ga", "de gi", "dein gi", "دیں گے", "دینگے",
        "دے گا", "دیگا", "دے گی", "دیگی", "देंगे", "देगा", "देगी", "দেবে", "দেবেন", "দিবে", "ڏيندا", "ڏيندو", "ڏيندي", "akan dibayar", "akan membayar",
        "akan bayar", "akan diberikan", "می‌دهند", "میدهند", "می دهند", "می‌دهد", "میدهد", "می دهد")
    private val OWED_TO_ME = listOf("আমাকে দেবে", "আমাকে দেবেন", "আমাকে দিবে", "আমাকে কত দেবে", "سيدفع لي", "سيدفعون لي", "يدفعون لي",
        "سيعطونني", "يعطونني")

    /**
     * The shop's own payment still to make (17 Nov 2026): a word of paying out ("adaigi", the shop's paying) beside a word of what is
     * left ("baqi", Sindhi "رهيل"), with nobody asked about — "kul adaigi kitni baqi hai", "ڪل ادائيگي ڪيتري رهيل آهي". "Kis ki
     * adaigi baqi hai" asks who has not paid, and is not here.
     */
    internal fun payDue(t: String): Boolean =
        saysAny(t, ADAIGI) && saysAny(t, STILL_LEFT) && !saysAny(t, WHOSE) && !saysAny(t, OTHERS_GIVE) && !otherDoer(t)

    private val ADAIGI = listOf("adaigi", "adaygi", "adaigiyan", "ادائیگی", "ادائیگیاں", "ادائيگي", "ادائيگيون", "अदायगी")
    private val STILL_LEFT = listOf("baqi", "baaqi", "baki", "bakaya", "reh gayi", "rehti", "باقی", "بقایا", "رهيل", "بچيل", "बाकी", "बकाया")
    private val WHOSE = listOf("kis", "kis ki", "kaun", "kon", "کس", "کون", "ڪنهن", "ڪير", "किस", "कौन", "who", "whose")

    /**
     * The side is stated by the sentence's whole shape ([owedToMe], [payDue]). [classify] reads the side from it and [sideSaid] holds it
     * against the sense's side readings (lesson 148); Hudhud also reads such a how-much as the total, not the everyday "who owes most".
     */
    fun sideStated(heard: String): Boolean {
        val t = normalise(heard)
        return t.isNotEmpty() && (owedToMe(t) || payDue(t))
    }

    /** Money is the shop's to get: its debtors' words, "lena", or somebody else who has to give. */
    private fun owedToUs(t: String): Boolean =
        saysAny(t, DEBT) || saysAny(t, TO_GET) || (saysAny(t, TO_GIVE) && owedToTheShop(t)) || owedToMe(t) || saysAny(t, OWES_ME)

    /**
     * Arabic "who owes me" (24 Nov 2026, BC-256): "من يدين لي", "مدين لي", "يدينون لي" — the debtors' side said with the debt's verb, which
     * [DEBT]'s noun ("دين", "ديون") does not match as a whole word. Beside a [MOST] word it is who owes the shop most.
     */
    /** The sentence says "who owes me" with Arabic's verb of debt ([OWES_ME]); Hudhud keeps a reading made from it against the sense. */
    fun owesMeSaid(heard: String): Boolean = saysAny(normalise(heard), OWES_ME)

    private val OWES_ME = listOf("يدين لي", "يدينون لي", "مدين لي", "مدينون لي", "مدينين لي", "مديون لي", "يديننا", "يدينوننا")

    /**
     * A supplier's side with nobody else giving and nothing to take: what is owed there is the shop's to pay — unless the grammar says
     * who owes (BC-620): a supplier's balance runs either way (an advance paid for goods that cost less leaves the supplier owing the
     * shop), so "suppliers ke zimme" is the suppliers' debt and the word "supplier" never turns it.
     */
    private val GIVER_NOUNS = listOf("dene wale", "dene walon", "dene walay", "dene walo", "देने वाले", "देने वालों", "دینے والے",
        "دینے والوں")
    private val GIVER_NOT = listOf("ko dene wal", "se dene wal", "को देने", "کو دینے")

    /** "Dene wale / walon": the people who give (the shop's customers), said with no supplier and no "to whom". */
    private fun giversNamed(t: String): Boolean = saysAny(t, GIVER_NOUNS) && !saysAny(t, GIVER_NOT) && !saysAny(t, SUPPLIER_SIDE)

    private fun supplierOwed(t: String): Boolean =
        saysAny(t, SUPPLIER_SIDE) && !saysAny(t, OTHERS_GIVE) && !saysAny(t, TO_GET) && !otherDoer(t) && saidOwes(t) != Owes.OTHERS

    /**
     * Somebody who pays late, said by a payer's form beside a word of lateness: "der se dene wale", "late dene wala", "jo late dete
     * hain", "customers late to pay", "late payers", "देर से देने वाले", "دیر سے دینے والے". Never the shop paying late ("I pay late",
     * "maine der se diye", "mujhe late dene hain").
     */
    internal fun latePayers(t: String): Boolean =
        saysAny(t, LATE) && saysAny(t, LATE_PAYER) && !saysAny(t, SHOP_AS_PAYER) && !ownLatePay(t)

    private val LATE_PAYER = listOf("dene wale", "dene wala", "dene wali", "dene waale", "dene walon", "dene walay", "dete hain", "dete hai",
        "dete", "deta", "deti", "pay", "pays", "payer", "payers", "paying", "to pay", "دینے والے", "دینے والا", "دیتے", "دیتا", "देने वाले",
        "देने वाला", "देते", "देता",
        // BC-1402 (16 Dec 2026, batch H): Sindhi and Indonesian payers ("ڪهڙا گراهڪ دير سان ڏين ٿا", "pelanggan mana yang telat bayar").
        "ڏين", "ڏيندا", "ڏيندو", "ڏيندڙ", "ڏيڻ وارا", "ڏيڻ وارو", "bayar", "membayar", "pembayar")
    private val SHOP_AS_PAYER = listOf("i", "we", "maine", "mainey", "humne", "hamne", "main ne", "hum ne", "mujhe", "hamein", "humein",
        "میں نے", "ہم نے", "مجھے", "ہمیں", "मैंने", "हमने", "मुझे", "हमें", "مون", "اسان", "مون کي", "اسان کي", "saya", "aku", "kami", "kita")

    /** Who owes, as the grammar of the sentence says it ([grammarOwes]). */
    internal enum class Owes { SHOP, OTHERS }

    /**
     * Who owes, read from the grammar and not from a keyword list (2 Dec 2026, BC-620..BC-622), or null when the grammar does not say:
     *
     * - "X ke zimme" (X owes; [zimmeOwes]): "customers ke zimme", "mere suppliers ke zimme", "Ali Raza ke zimme", "kis ke zimme", Urdu
     *   "کے ذمے", Hindi "के ज़िम्मे", Punjabi "de zimme" — OTHERS. "mere zimme", "hamare zimme", "میرے ذمے", "मेरे ज़िम्मे" — SHOP.
     * - The shop's own debt said as "mera (zaati) udhaar" ([myUdhaar]) — SHOP; never "mere paise udhaar hain" (my money out on credit).
     * - The shop as the doer of a loan or credit ([loanBy]): "maine kitna qarz liya" (borrowed) — SHOP; "maine kitna qarz diya" (lent) —
     *   OTHERS.
     */
    internal fun grammarOwes(t: String): Owes? = if (countsPeople(t)) null else saidOwes(t)

    /**
     * [grammarOwes] before the count of people is set aside: "kitne suppliers ke zimme paise hain" asks a count, and its side is still the
     * suppliers' debt — never the shop's payables by the word "supplier" ([supplierOwed], [payableSaid]).
     */
    private fun saidOwes(t: String): Owes? = zimmeOwes(t) ?: heldBy(t) ?: loanBy(t) ?: if (myUdhaar(t)) Owes.SHOP else null

    /**
     * Money with a party ("customers ke paas kitne paise hain", "suppliers ke paas kitni raqam hai", "customers par kitne paise hain"): the
     * party holds the shop's money, so the party owes (OTHERS). Only a party word as the holder ("dukaan ke paas" is near the shop; "mere
     * paas" is the shop's own cash), only with a word of money ("customers ke paas kitna maal hai" is goods), and never against a
     * word of giving or getting.
     */
    private fun heldBy(t: String): Owes? {
        if (saysAny(t, TO_GIVE) || saysAny(t, TO_GET)) return null
        val w = t.split(' ')
        if (w.none { it in SUM_WORDS || it in UDHAAR } && !saysAny(t, DEBT)) return null
        for (i in 1 until w.size) {
            val owner = when {
                w[i] in HOLD_AFTER_LINK && w[i - 1] in ZIMME_LINK -> w.getOrNull(i - 2)
                w[i] in HOLD_ON -> if (w[i - 1] in ZIMME_LINK) w.getOrNull(i - 2) else w[i - 1]
                else -> null
            } ?: continue
            if (owner in PARTY_OWNERS) return Owes.OTHERS
        }
        return null
    }

    private val HOLD_AFTER_LINK: Set<String> by lazy { listOf("paas", "pas", "paass", "پاس", "पास").map { normalise(it) }.toSet() }
    private val HOLD_ON: Set<String> by lazy {
        listOf("par", "pe", "per", "upar", "oopar", "uper", "پر", "پہ", "اوپر", "पर", "पे", "ऊपर").map { normalise(it) }.toSet()
    }
    /** The parties that can hold the shop's money: customers, people, suppliers, companies, "who". */
    private val PARTY_OWNERS: Set<String> by lazy {
        listOf("customer", "customers", "costumer", "costumers", "gahak", "gahakon", "grahak", "grahakon", "log", "logon", "logo", "supplier",
            "suppliers", "supplieron", "company", "companiyon", "kampani", "distributor", "distributors", "wholesaler", "kis", "kin",
            "کسٹمر", "کسٹمرز", "گاہک", "گاہکوں", "لوگوں", "سپلائر", "سپلائرز", "کمپنی", "کمپنیوں", "کس", "کن",
            "कस्टमर", "कस्टमर्स", "ग्राहक", "ग्राहकों", "लोगों", "सप्लायर", "सप्लायर्स", "कंपनी", "किस", "किन").map { normalise(it) }.toSet()
    }

    /**
     * A count of people asked and no sum (BC-622): "kitne customers ke zimme paise hain" asks how many, "customers ke zimme kitne paise
     * hain" how much. "Kitne" straight before a word of people, and no "kitne paise", "kitni raqam", "kitna" or "how much" anywhere.
     */
    internal fun countsPeople(t: String): Boolean {
        val w = t.split(' ')
        val people = (0 until w.size - 1).any { i -> w[i] in HOW_MANY_WORDS && w[i + 1] in PEOPLE }
        if (!people) return false
        val sum = (0 until w.size - 1).any { i -> w[i] in HOW_MANY_WORDS && w[i + 1] in SUM_WORDS } ||
            w.any { it in HOW_MUCH_WORDS } || " $t ".contains(" how much ")
        return !sum
    }

    private val HOW_MANY_WORDS: Set<String> by lazy {
        listOf("kitne", "kitney", "kitnay", "kitni", "kitnee", "kinne", "کتنے", "کتنی", "کنے", "कितने", "कितनी", "many").map { normalise(it) }.toSet()
    }
    /** "How much" said in one word: a sum, never a count of people. */
    private val HOW_MUCH_WORDS: Set<String> by lazy { listOf("kitna", "kitnaa", "کتنا", "कितना").map { normalise(it) }.toSet() }
    private val SUM_WORDS: Set<String> by lazy {
        listOf("paise", "pese", "paisay", "paisa", "rupay", "rupaye", "rupees", "raqam", "rakam", "money", "پیسے", "پیسہ", "روپے", "رقم",
            "पैसे", "पैसा", "रुपये", "रकम").map { normalise(it) }.toSet()
    }
    private val PEOPLE: Set<String> by lazy {
        listOf("customer", "customers", "costumer", "costumers", "gahak", "gahakon", "grahak", "grahakon", "log", "logon", "logo", "bande",
            "banday", "afraad", "supplier", "suppliers", "party", "parties", "accounts", "khate", "کسٹمر", "کسٹمرز", "گاہک", "گاہکوں", "لوگ",
            "لوگوں", "بندے", "سپلائر", "سپلائرز", "کھاتے", "कस्टमर", "कस्टमर्स", "ग्राहक", "ग्राहकों", "लोग", "लोगों", "सप्लायर", "सप्लायर्स",
            "people", "customers").map { normalise(it) }.toSet()
    }

    /**
     * The owner of a "zimme" (an obligation): the word right before it when that is "my/our" ("mere zimme"), else the word before its
     * link ("ke", "de", "کے", "के"). A pronoun ("us ke zimme", "aap ke zimme") says nobody the book can be read for: null, the rest of
     * the sentence decides. The first "zimme" said is the one read.
     */
    internal fun zimmeOwes(t: String): Owes? {
        val w = t.split(' ')
        for (i in w.indices) {
            if (w[i] !in ZIMME) continue
            val prev = w.getOrNull(i - 1) ?: return null
            if (prev in ZIMME_MINE) return Owes.SHOP
            if (prev !in ZIMME_LINK) return null
            val owner = w.getOrNull(i - 2) ?: return null
            return when (owner) {
                in ZIMME_MINE -> Owes.SHOP
                in ZIMME_UNSAID -> null
                else -> Owes.OTHERS
            }
        }
        return null
    }

    /** "Zimme" (an obligation) as it is said, typed and garbled: Roman Urdu, Urdu, Hindi (the nukta goes in [normalise]), Punjabi. */
    private val ZIMME: Set<String> by lazy {
        listOf("zimme", "zimmay", "zimmey", "zimmai", "zimmeh", "zimma", "zimmah", "zime", "zimay", "zimey", "zima", "jimme", "jimmay",
            "jimmey", "jimma", "jime", "ذمے", "ذمہ", "ذمّے", "ذمّہ", "زمے", "जिम्मे", "जिम्मा", "जिमे", "ज़िम्मे", "ज़िम्मा", "ज़िमे")
            .map { normalise(it) }.toSet()
    }

    /** The links between an owner and his "zimme": "ke", "de" (Punjabi), and their scripts. */
    private val ZIMME_LINK: Set<String> by lazy { listOf("ke", "kay", "kai", "k", "de", "dey", "کے", "دے", "के", "दे").map { normalise(it) }.toSet() }

    /** "My", "our", "own" before a "zimme": the shop owes. Punjabi "saade" is "our". */
    private val ZIMME_MINE: Set<String> by lazy {
        listOf("mere", "meray", "mairay", "mery", "mere", "hamare", "humare", "hamaray", "humaray", "hmare", "sade", "saade", "saday",
            "saaday", "apne", "apnay", "میرے", "ہمارے", "ساڈے", "اپنے", "मेरे", "हमारे", "अपने").map { normalise(it) }.toSet()
    }

    /** Pronouns before a "zimme" that name nobody the sentence states ("us ke zimme", "aap ke zimme"). */
    private val ZIMME_UNSAID: Set<String> by lazy {
        listOf("us", "uss", "is", "iss", "un", "unn", "in", "inn", "aap", "ap", "tum", "tumhare", "tere", "اس", "ان", "آپ", "تم", "تمہارے",
            "تیرے", "उस", "इस", "उन", "इन", "आप", "तुम", "तुम्हारे", "तेरे").map { normalise(it) }.toSet()
    }

    /**
     * The shop's own credit taken, said as "mera udhaar" (BC-621: "mera zaati udhaar kitna hai" is what the owner owes). Not when the
     * credit is the shop's money out ("mera udhaar par diya maal", "mera udhaar logon par", "mera udhaar wapas kab milega"): any word of
     * "on credit" after it, a holder, somebody else who gives, or money coming back.
     */
    private fun myUdhaar(t: String): Boolean {
        val w = t.split(' ')
        val at = (0 until w.size - 1).firstOrNull { i ->
            w[i] in MY_SINGULAR && (w[i + 1] in UDHAAR || (w[i + 1] in ZAATI && w.getOrNull(i + 2) in UDHAAR))
        } ?: return false
        val after = w.drop(at + 2)
        if (after.any { it in UDHAAR_ON }) return false
        return !saysAny(t, OTHERS_HOLD) && !saysAny(t, OTHERS_GIVE) && !otherDoer(t) && !saysAny(t, COMING_IN) && !saysAny(t, BACK) &&
            !saysAny(t, TO_GET) && !saysAny(t, SIDE_PARTIES)
    }

    private val MY_SINGULAR: Set<String> by lazy {
        listOf("mera", "meraa", "hamara", "humara", "sada", "saada", "میرا", "ہمارا", "ساڈا", "मेरा", "हमारा").map { normalise(it) }.toSet()
    }
    private val ZAATI: Set<String> by lazy {
        listOf("zaati", "zati", "zaatee", "zaati", "apna", "niji", "ذاتی", "اپنا", "निजी", "जाती", "ज़ाती", "अपना").map { normalise(it) }.toSet()
    }
    private val UDHAAR: Set<String> by lazy {
        listOf("udhaar", "udhar", "udhari", "udhaari", "uddhar", "qarz", "qarza", "karz", "karza", "ادھار", "ادہار", "قرض", "قرضہ", "उधार", "उधारी",
            "क़र्ज़", "कर्ज", "कर्जा").map { normalise(it) }.toSet()
    }
    /** "On credit", "given", "went", "with" (a holder): the credit is the shop's money out, not its debt. */
    private val UDHAAR_ON: Set<String> by lazy {
        listOf("par", "pe", "per", "pay", "mein", "me", "main", "diya", "diye", "di", "dia", "gaya", "gaye", "gya", "paas", "pas", "پر", "پہ",
            "میں", "دیا", "دیے", "گیا", "پاس", "पर", "पे", "में", "दिया", "दिए", "गया", "पास").map { normalise(it) }.toSet()
    }
    private val BACK = listOf("wapas", "wapis", "vapas", "واپس", "वापस")
    /** A customer, a person or a holder said beside "mera udhaar": the credit is out with them. */
    private val SIDE_PARTIES = listOf("customer", "customers", "gahak", "gahakon", "grahak", "logon", "logo", "kis", "kin", "گاہک", "گاہکوں",
        "لوگوں", "کس", "ग्राहक", "लोगों", "किस")

    /**
     * The shop as the doer of a loan or credit: "maine kitna qarz liya hai", "humne kitna udhaar liya" (the shop borrowed: SHOP owes);
     * "maine kitna qarz diya" (the shop lent: OTHERS owe). Only with the shop's own "maine/humne" and nobody else before a "ne".
     */
    private fun loanBy(t: String): Owes? {
        if (!saysAny(t, LOAN) && !saysAny(t, listOf("udhaar", "udhar", "ادھار", "उधार"))) return null
        if (saysAny(t, LOAN_GOOD) || !saysAny(t, SHOP_DID) || otherDoer(t)) return null
        val w = t.split(' ')
        val took = w.any { it in TOOK }
        val gave = w.any { it in GAVE }
        return when {
            took && !gave -> Owes.SHOP
            gave && !took -> Owes.OTHERS
            else -> null
        }
    }

    private val SHOP_DID = listOf("maine", "mainey", "mainne", "main ne", "mai ne", "mein ne", "humne", "hamne", "hum ne", "ham ne",
        "میں نے", "ہم نے", "میںنے", "मैंने", "मैं ने", "मैने", "हमने", "हम ने")
    private val TOOK: Set<String> by lazy {
        listOf("liya", "liye", "lia", "liyaa", "lie", "li", "لیا", "لیے", "لئے", "لی", "लिया", "लिए", "लिये", "ली").map { normalise(it) }.toSet()
    }
    private val GAVE: Set<String> by lazy {
        listOf("diya", "diye", "dia", "diyaa", "die", "di", "دیا", "دیے", "دئیے", "دئے", "دی", "दिया", "दिए", "दिये", "दी").map { normalise(it) }.toSet()
    }

    /** "Not paid" said of whom the shop pays: a supplier, or "kis ko" with no other doer and no word of credit given. */
    private fun unpaidByTheShop(t: String): Boolean =
        supplierOwed(t) || (saysAny(t, TO_WHOM) && !otherDoer(t) && !saysAny(t, OTHERS_GIVE) && !saysAny(t, DEBT))

    /** "To whom", the one who receives (Urdu, Roman Urdu, Hindi). */
    private val TO_WHOM = listOf("kis ko", "kisko", "kis kis ko", "kin ko", "kinko", "کس کو", "کس کس کو", "किस को", "किसको", "किन को")

    /**
     * The sentence says the money is the shop's to pay (16 Nov 2026, audit T10): a supplier owed, the shop's own debt, or
     * "not paid" to whom. Hudhud keeps such a reading on the payable side whatever the sense learnt (his `decide`).
     */
    fun payableSaid(heard: String): Boolean {
        val t = normalise(heard)
        if (t.isEmpty() || saidOwes(t) == Owes.OTHERS) return false
        return supplierOwed(t) || grammarOwes(t) == Owes.SHOP || (saysAny(t, MY_DEBT) && !owedToTheShop(t)) || shopHolds(t) ||
            (saysAny(t, NOT_PAID) && unpaidByTheShop(t))
    }

    /** Words of paying, owing and money that make a supplier sentence a question of the shop's payables and not of its suppliers. */
    private val PAY_CUES = listOf("payable", "payables", "payment", "پول", "bayar", "dibayar", "membayar", "utang", "paisa", "paise", "pese", "raqam", "پیسے", "پیسہ", "رقم",
        "پے ایبل", "بدهم", "بدهیم", "بدهکارم", "بدهکار", "بدهی", "টাকা", "পয়সা", "बकाया", "पैसे", "पैसा", "ادا", "ادائیگی", "أدفع", "ادفع", "أسدد", "اسدد", "دفع", "سدد", "دینا", "دینے", "دیں", "ڏيڻا", "ڏيڻو")

    /** Money coming FROM a supplier or a company ("company se scheme ka paisa kab aayega") is the shop's to get, never its payable. */
    private val COMING_IN = listOf("aayega", "aaega", "ayega", "aayegi", "aaye", "aane", "milega", "milegi", "mile", "ملے گا", "ملے گی", "ملے", "آئے گا", "آئے گی", "آئے", "آنے",
        "आएगा", "आएगी", "मिलेगा", "मिलेगी", "receive", "get back", "refund", "ڏيندا", "ملندا")

    /**
     * A supplier's money asked outright (25 Nov 2026, BC-240): [payableSaid] with a word of paying, owing or money beside it. "Kitne suppliers hain" says
     * a supplier and nothing of money and stays a count; "چقدر باید به تامین کننده ها بدهم", "pemasok mana yang belum saya bayar", Bengali
     * "কোন সাপ্লায়ারকে টাকা দেওয়া হয়নি" and "سپلائر پے ایبل کتنا ہے" are the shop's payables whichever shuffle the sense was learnt with.
     */
    fun payableAsked(heard: String): Boolean {
        val t = normalise(heard)
        return payableSaid(heard) && saysAny(t, PAY_CUES) && !saysAny(t, COMING_IN)
    }

    /** The doer's mark in Urdu, Hindi and Roman Urdu ("ne"), normalised. */
    private val NE_WORDS = setOf("ne", "نے", "ने")

    /** The shop's own "I" and "we" before that mark ("main ne", "hum ne"), normalised: these give, the shop is the doer. */
    private val SHOP_DOERS = setOf("main", "mai", "mein", "me", "mujh", "hum", "ham", "میں", "ہم", "मैं", "मै", "हम")

    /**
     * BC-1260 (15 Dec 2026): the sentence says nothing of a money side — no word of giving or getting ([sideSaid]), nothing payable
     * ([payableSaid]), no word of debt, credit, loan, balance, pending, late or unpaid, no customer's or supplier's side, nobody else
     * holding or giving, no share. "Naqad ka total batao" (the total of cash) is such a sentence: a side the learnt sense alone gives it
     * is no side the owner said ([Hudhud]'s `decide`). Narrow on purpose: any word of the debt family keeps the sense's side, which it
     * reads right on some 250 balance rows (the census of 14 Dec 2026).
     */
    fun sideFree(heard: String): Boolean {
        val t = normalise(heard)
        if (t.isEmpty() || sideSaid(heard) || payableSaid(heard) || moveDenied(t)) return false
        return listOf(DEBT, LEAST_DEBT, SIDE_CUES, LOAN, OWES_ME, PENDING, LATE, SUPPLIER_SIDE, OTHERS_HOLD, OTHERS_GIVE, MY_SHARE, DETAINED,
            WILL_GIVE, OWED_TO_ME, TO_ME).none { saysAny(t, it) }
    }

    /**
     * The sentence says outright which side owes (16 Nov 2026, audit T11): a word of giving or getting, the shop's own debt, or
     * somebody else who gives. A bare word of debt ("ديون", "baqaya") does not: its side is the default, and Hudhud's sense may
     * still turn it ("كم علي من ديون" is the shop's debt).
     */
    fun sideSaid(heard: String): Boolean {
        val t = normalise(heard)
        return saysAny(t, TO_GIVE) || saysAny(t, TO_GET) || saysAny(t, MY_DEBT) || owedToTheShop(t) || payDue(t) || grammarOwes(t) != null ||
            getsMoney(t) || shopHolds(t)
    }

    /**
     * Money still to COME to the shop, said with "milna" (14 Dec 2026, BC-941; found by the seed probe: one learnt shuffle read "Mujhe
     * kitne paise milne hain" as what the shop owes): "mujhe kitne paise milne hain", "mujhe Kamran se 500 milne hain", Urdu and Hindi
     * script too. "Milna" is also "to meet", so it needs a word of money (or a figure) and no word of meeting or hope ("Kamran se milne ki
     * umeed", "milne ja raha hoon"); and "X ko 500 milne chahiye" (X is to receive: the shop gives) is never read here — a "ko" with no "to me".
     */
    internal fun getsMoney(t: String): Boolean =
        saysAny(t, MILNA) && (saysAny(t, MONEY_THING) || saysAny(t, MONEY_WORDS) || t.split(' ').any { w -> w.isNotEmpty() && w.all { it.isDigit() } }) &&
            !saysAny(t, MEETING) && (saysAny(t, TO_ME) || !saysAny(t, KO_WORDS)) &&
            // "maal milne par 500 dene hain" (the third review, H-A): a time clause, and the shop gives.
            // (Only the time-clause shape; a bare "dene" beside "milne" is not enough — the fourth review, H2: "jinhone dene hain unse
            // kitna paisa milna hai" is the shop's to get.)
            !saysAny(t, MILNE_WHEN) && !giveAskedFirst(t)

    /**
     * The question's own giving comes first (the fifth review, H-2): "mujhe kitna dena hai jab paise milne lagen", "kitne paise dene
     * hain aur kitne milne hain". Not a giving of others ("jinhone / jo … dene hain"), "lena dena", or a giving stopped ("dena band", "dena nahi").
     */
    private fun giveAskedFirst(t: String): Boolean {
        val w = t.split(' ')
        val m = w.indexOfFirst { it in MILNA_WORDS }
        if (m < 0) return false
        return (0 until m).any { k ->
            w[k] in GIVE_WORDS && w.getOrNull(k - 1) != "lena" && w.getOrNull(k + 1) !in setOf("band", "nahi", "nahin", "par", "pe", "ke", "se", "wale", "walon", "ka") &&
                (maxOf(0, k - 3) until k).none { w[it] in setOf("jo", "jinhone", "jin", "jinho", "jinko", "jis") }
        }
    }
    private val MILNA_WORDS = setOf("milna", "milne", "milni", "ملنا", "ملنے", "ملنی", "मिलना", "मिलने", "मिलनी")
    private val GIVE_WORDS = setOf("dene", "dena", "deni", "دینے", "دینا", "دینی", "देने", "देना", "देनी")

    private val CHUKANE_WALE = listOf("chukane wale", "chukane walay", "chukane waale", "chukane walon", "chukane waalon", "chukane wali",
        "چکانے والے", "چکانے والوں", "चुकाने वाले", "चुकाने वालों")

    private val MILNE_WHEN = listOf("milne par", "milne pe", "milne ke baad", "milne se pehle", "milne se pahle", "ملنے پر", "ملنے کے بعد",
        "ملنے سے پہلے", "मिलने पर", "मिलने के बाद", "मिलने से पहले")

    private val MILNA = listOf("milna", "milne", "milni", "ملنا", "ملنے", "ملنی", "मिलना", "मिलने", "मिलनी")
    private val MEETING = listOf("umeed", "ummeed", "umid", "ja raha", "ja rahi", "ja rha", "ja rhi", "jaana", "jana", "jaunga", "jaungi",
        "mulaqat", "mulaqaat", "ملاقات", "امید", "اميد", "उम्मीद", "मुलाकात", "meet", "meeting")
    private val KO_WORDS = listOf("ko", "کو", "को")

    /**
     * The money is held by the shop: "maine Bashir Ahmad ka paisa dabaya hua hai" ([DETAINED] with the shop as the doer, and no "mera"). Its
     * mirror, "logon ne mera paisa dabaya hua hai", is [othersHoldMine].
     */
    internal fun shopHolds(t: String): Boolean =
        (saysAny(t, DETAINED.filter { it != "dabaya hai" && it != "دبایا ہے" && it != "दबाया है" }) || moneyBeforeHeld(t)) && saysAny(t, SHOP_HOLDERS) &&
            (saysAny(t, MONEY_WORDS) || saysAny(t, MONEY_THING)) && !saysAny(t, MINE) && !otherNeBeforeHeld(t)

    /** "maine logon ka kitna paisa dabaya hai" (the fourth review, M2): a bare "dabaya hai" only with the money said before it. */
    private fun moneyBeforeHeld(t: String): Boolean {
        val w = t.split(' ')
        val d = (0 until w.size - 1).firstOrNull { k -> w[k] in setOf("dabaya", "دبایا", "दबाया") && w[k + 1] in setOf("hai", "ہے", "है") } ?: return false
        val before = w.subList(0, d).joinToString(" ")
        return saysAny(before, MONEY_WORDS) || saysAny(before, MONEY_THING)
    }

    /** "maine dekha logon ne … dabaya hua hai" (the third review, M-D): another doer with "ne" after the shop's word holds it. */
    private fun otherNeBeforeHeld(t: String): Boolean {
        val w = t.split(' ')
        val s = w.indexOfFirst { it in setOf("maine", "mene", "humne", "hamne") || it == "ne" && w.getOrNull(w.indexOf(it) - 1) in setOf("main", "mein", "hum", "ham") }
        return s >= 0 && (s + 1 until w.size).any { k -> w[k] in setOf("ne", "نے", "ने") && w.getOrNull(k - 1) !in setOf("main", "mein", "hum", "ham") }
    }

    /** Money kept back, "dabaya hua" (BC-941); only with the "hua/hai" that makes it a state ("maine dabaya" alone may be a lid pressed down). */
    private val DETAINED = listOf("dabaya hua", "dabaya hoa", "dabaya hwa", "dabaya hui", "dabaye hue", "dabaya hai", "dabayi hui", "dabai hui",
        "dabaya hua hai", "دبایا ہوا", "دبایا ہے", "دبائی ہوئی", "دبائے ہوئے", "दबाया हुआ", "दबाया है")
    private val SHOP_HOLDERS = listOf("maine", "mene", "main ne", "mein ne", "humne", "hamne", "hum ne", "ham ne", "میں نے", "ہم نے", "मैंने", "हमने")

    /**
     * Which way the money runs is not said (D15, Marhala 1, 25 Nov 2026; BC-318, BC-319): Hudhud asks "lene hain ya dene?" first.
     *
     * - A bare loan (BC-318): "Kitna qarz baqi hai", "qarz kitna hai", "کتنا قرض باقی ہے", "कितना क़र्ज़ बाकी है", "how much loan is
     *   left". A loan runs both ways in a shop (the owner's own lists: "Mera qarz kitna hai" is his to give, "Aaj kis ne mera qarz wapas
     *   kiya" money he lent) — unlike "udhaar", "baqaya", Arabic "ديون" or Indonesian "utang", the shop's credit, whose default the
     *   reviewers held as the shop's to get. Qarz-e-Hasna is its own question, and a debtor ("qarzdar") says his side.
     * - Whose money or payment is pending or late (BC-319): "Kis ki payment late ho gayi", "Kis ka maal ka paisa baqi hai", "whose
     *   payment is pending" — "kis ki payment" is the supplier's as often as the customer's ("supplier ki payment" is paid TO him).
     *   "Kaun si payment late hai" (which payment) and "kis ka paisa phansa hua hai" (stuck: the shop's money held outside) say no
     *   party or say the side, and keep their reading.
     *
     * Never when the sentence says the side: a word of giving or getting ([sideSaid]), the shop's payables ([payableSaid]), the shop's
     * credit, a customer or a supplier, a collection, money stuck, most or least, a payment denied, or "my share".
     */
    fun sideUnsure(heard: String): Boolean {
        val t = normalise(heard)
        if (t.isEmpty() || sideSaid(heard) || payableSaid(heard) || saysAny(t, OWES_ME) || saysAny(t, SIDE_CUES) || saysAny(t, SUPPLIER_SIDE)) return false
        if (saysAny(t, MOST) || saysAny(t, LEAST) || moveDenied(t) || saysAny(t, MY_SHARE) || saysAny(t, OTHERS_HOLD)) return false
        val loan = saysAny(t, LOAN) && !saysAny(t, LOAN_GOOD)
        val whosePending = saysAny(t, WHOSE_MONEY) && saysAny(t, MONEY_THING) && (saysAny(t, PENDING) || saysAny(t, LATE))
        return loan || whosePending
    }

    /** "Late" in the nine languages: a side asked of lateness offers who has not paid, not the total ([Hudhud]'s side ask). */
    fun saysLate(heard: String): Boolean = saysAny(normalise(heard), LATE)

    /**
     * Whose payment is late, delayed or has not come, said of nobody by name and of no side of the shop's own (BC-1128; the owner's word of 24 Dec 2026,
     * over his D15 for this one class): those he is to get from. Left as they were: the shop's own delay ("hum ne kis ki payment late ki", "meri payment"),
     * a supplier, whom he pays ("kis ko"), a bill, a cheque, an instalment or a salary, a count, and who is latest of all.
     */
    fun whosePaymentLate(heard: String): Boolean {
        val t = normalise(Digits.toLatin(heard))
        if (t.isEmpty() || t.any { it.isDigit() }) return false
        val w = t.split(' ')
        fun on(s: Set<String>) = w.any { it in s }
        if (!saysAny(t, WHOSE_LATE) || !on(LATE_MONEY)) return false
        if (saysAny(t, SUPPLIER_SIDE) || saysAny(t, MOST) || saysAny(t, LEAST) || on(LATE_NOT) || saysAny(t, LATE_OWN) || payableSaid(heard)) return false
        val late = w.indices.any { w[it] in LATE_SAID && !(w[it] == LET && w.getOrNull(it + 1) in LET_ME) }
        return late || on(NOT_COME) || NotWords.said(t) && on(COME)
    }

    /** Whose money a question of lateness is about, when the sentence brings the shop's own side into it ([lateSide]). */
    enum class LateSide { SHOP_OWES, OWED_TO_SHOP, UNCLEAR }

    /**
     * The shop's OWN side of a question of late or pending payments (BC-3801, the owner, 24 Dec 2026): "meri payment kis ko late
     * hai", "main ne kis kis ko dena hai jo late hai", "hamari taraf se kis ki payment late hai", a supplier's payment: what HE
     * owes, never those who owe him. "Mera" alone does not say the side ("meri payment kis ne roki" is money coming to him), so
     * who gives is read first: "kis ne", "kis se", "kis ki taraf", a word of taking are those who owe him; "meri payment kis ki
     * late hai" says neither and is asked back. Null: not such a question; BC-1128 ([whosePaymentLate]) stands as it was.
     */
    fun lateSide(heard: String): LateSide? {
        val t = normalise(Digits.toLatin(heard))
        if (t.isEmpty() || t.any { it.isDigit() }) return null
        val w = t.split(' ')
        fun on(s: Set<String>) = w.any { it in s }
        val late = w.indices.any { w[it] in LATE_SAID && !(w[it] == LET && w.getOrNull(it + 1) in LET_ME) } || saysAny(t, PENDING)
        // A count, a paper, a salary and who is latest of all are their own questions; "kis ko reminder bhejun" is something to do.
        if (!late || on(LATE_NOT) || saysAny(t, MOST) || saysAny(t, LEAST) || saysAny(t, OWN_ACTION)) return null
        val asksWho = saysAny(t, WHOSE_LATE) || saysAny(t, LATE_TO_WHOM) || saysAny(t, FROM_WHOM)
        val outward = saysAny(t, FROM_OUR_SIDE) || saysAny(t, OWN_OWING)
        val supplier = saysAny(t, SUPPLIER_SIDE) && !saysAny(t, COMING_IN)
        if (!asksWho && !outward) return null
        if (saysAny(t, THEY_GIVE)) return LateSide.OWED_TO_SHOP
        if (outward || supplier) return LateSide.SHOP_OWES
        val mine = saysAny(t, OWN_MINE)
        if (saysAny(t, LATE_TO_WHOM) && (mine || saysAny(t, OWN_GIVING))) return LateSide.SHOP_OWES
        if (saysAny(t, OWN_DOER) && saysAny(t, OWN_GIVING)) return LateSide.SHOP_OWES
        return if (mine && on(LATE_MONEY)) LateSide.UNCLEAR else null
    }

    private val LATE_TO_WHOM = listOf("kis ko", "kisko", "kis kis ko", "kinko", "kin ko", "kin logon ko", "to whom", "whom", "کس کو", "کس کس کو", "کسے", "کن کو", "किस को", "किसको", "किस किस को", "किसे", "किन को", "किनको")
    private val FROM_WHOM = listOf("kis se", "kisse", "kis kis se", "kin se", "کس سے", "کس کس سے", "किस से", "किससे", "किस किस से")
    private val FROM_OUR_SIDE = listOf("hamari taraf se", "humari taraf se", "meri taraf se", "apni taraf se", "hamari side se", "meri side se", "hamari janib se", "meri janib se",
        "from our side", "on our side", "from my side", "on my side", "from our end", "from my end",
        "ہماری طرف سے", "میری طرف سے", "اپنی طرف سے", "ہماری جانب سے", "میری جانب سے", "हमारी तरफ से", "मेरी तरफ से", "अपनी तरफ से", "हमारी ओर से", "मेरी ओर से")
    private val OWN_OWING = listOf("do i owe", "do we owe", "i owe", "we owe", "am i late", "are we late", "i am late", "we are late", "have i delayed", "have we delayed",
        "i have delayed", "we have delayed", "i delayed", "we delayed", "have i not paid", "have we not paid", "do i have to pay", "do we have to pay", "i have to pay", "we have to pay",
        "i need to pay", "we need to pay", "hum ne kis ki payment late ki", "main ne kis ki payment late ki", "ham ne kis ki payment late ki")
    /** Somebody gives, or the shop takes: then the money is coming to the shop. */
    private val THEY_GIVE = listOf("kis ne", "kisne", "kin ne", "kin logon ne", "kis se", "kisse", "kin se", "kis ki taraf", "kis ke paas", "kis par", "kis pe", "kis kis ne", "kis kis se",
        "lena", "lene", "leni", "lain", "wasool", "wasooli", "wusool", "milni", "milna", "aani", "aana", "aayi", "aaya", "owes me", "owes us", "owe me", "owe us", "pay me", "pay us",
        "کس نے", "کس سے", "کس کی طرف", "کس کے پاس", "کس پر", "کن سے", "لینا", "لینے", "لینی", "وصول", "ملنی", "آنی", "आनी", "किस ने", "किसने", "किस से", "किससे", "किस की तरफ", "किस के पास", "किस पर", "लेना", "लेने", "लेनी", "वसूल", "मिलनी")
    /** "Mine": never "me" or "mujhe", which is only who is to be told ("mujhe batao kis ki payment late hai"). */
    private val OWN_MINE = listOf("meri", "mera", "mere", "hamari", "hamara", "hamare", "humari", "humara", "apni", "apna", "my", "our",
        "میری", "میرا", "میرے", "ہماری", "ہمارا", "ہمارے", "اپنی", "اپنا", "मेरी", "मेरा", "मेरे", "हमारी", "हमारा", "हमारे", "अपनी", "अपना")
    private val OWN_DOER = listOf("main ne", "mai ne", "maine", "hum ne", "humne", "ham ne", "hamne", "mujhe", "hamein", "humein", "hum", "ham", "i", "we",
        "میں نے", "ہم نے", "مجھے", "ہمیں", "ہم", "मैंने", "मैं ने", "हम ने", "हमने", "मुझे", "हमें", "हम")
    private val OWN_GIVING = listOf("dena", "dene", "deni", "denay", "karni", "karna", "chukana", "chukani", "chukane", "ada karna", "ada karni", "pay", "paying", "owe",
        "دینا", "دینے", "دینی", "کرنی", "کرنا", "چکانا", "چکانی", "देना", "देने", "देनी", "करनी", "करना", "चुकाना", "चुकानी")
    /** A thing to be done about a late payment, not who it is with. */
    private val OWN_ACTION = listOf("reminder", "reminders", "remind", "yaad", "call", "phone", "message", "msg", "sms", "whatsapp", "bhejun", "bhejna", "bhejni", "bhejen", "bataun", "request", "send",
        "یاد", "ریمائنڈر", "فون", "کال", "میسج", "پیغام", "बताऊं", "याद", "रिमाइंडर", "फ़ोन", "फोन", "कॉल", "मैसेज", "संदेश")

    private fun lateSet(s: String): Set<String> = s.split(' ', '\n').filter { it.isNotBlank() }.map { normalise(it) }.toSet()
    private val WHOSE_LATE = listOf("kis ki", "kis ka", "kis ke", "kiski", "kiska", "kiske", "kin ki", "kin ka", "kinki", "kinka", "kin logon ki", "kin logon ka", "kin logo ki", "kis kis ki", "kis kis ka",
        "kis kis ne", "kis ne", "kisne", "kaun", "kon", "kis customer", "kis gahak", "kin customers", "kin gahakon", "whose", "who", "which customer", "which customers",
        "کس کی", "کس کا", "کس کے", "کن کی", "کن کا", "کن لوگوں کی", "کس نے", "کون", "کس گاہک", "کن گاہکوں", "किसकी", "किसका", "किसके", "किस की", "किस का", "किनकी", "किन की", "किसने", "किस ने", "कौन", "किस ग्राहक", "किन ग्राहकों",
        "من", "مين", "أي زبون", "أي عميل", "چه کسی", "چه کسانی", "کی", "کدام مشتری", "ڪنهن جي", "ڪنهن جو", "ڪنهن", "ڪير", "ڪهڙي گراهڪ", "কার", "কে", "কারা", "কাদের", "কোন গ্রাহকের",
        "siapa", "pelanggan mana", "punya siapa").map { normalise(it) }
    private val LATE_MONEY: Set<String> by lazy { lateSet("payment payments paymant paymants pement pemant peyment paymnt payement pay pays paying adaigi adayigi adaygi adaegi raqam raqm rakam paise paisa paisay money " +
        "پیمنٹ پیمنٹس پےمنٹ ادائیگی ادائیگیاں رقم پیسے پیسہ پیسا पेमेंट पेमैंट पेमन्ट भुगतान अदायगी पैसा पैसे रकम الدفع دفع دفعة دفعته الدفعة دفعات السداد سداد المبلغ فلوس فلوسه پرداخت پول پرداختی " +
        "پيمينٽ پئمينٽ ادائگي پئسا پئسو رقم পেমেন্ট পেমেন্টের টাকা পরিশোধ pembayaran pembayarannya bayar bayarnya membayar uang uangnya") }
    private val LET = normalise("let")
    private val LET_ME: Set<String> by lazy { lateSet("me us him her them know") }
    private val LATE_SAID: Set<String> by lazy { lateSet("late lait layt leyt leit let der dair deir deri deyr delay delayed delays delaying overdue takheer taakheer takhir taakhir لیٹ دیر دیری تاخیر ليٽ دير ديري लेट देर देरी विलंब विलम्ब " +
        "تأخر تأخرت تأخروا تتأخر يتأخر متأخر متأخرة المتأخرة المتأخر المتأخرين متأخرين تأخير تأخرات عقب معوق معوقه লেট দেরি দেরিতে দেরী বিলম্ব terlambat telat menunggak nunggak lambat") }
    /** "Has not come": the coming a "not" denies, and the languages that write it in one word. */
    private val COME: Set<String> by lazy { lateSet("aayi aaya aaye aai aya ayi aye mili mila mile pahunchi pohanchi pahuncha come came arrived received آئی آیا آئے ملی ملا ملے پہنچی आई आया आए मिली मिला मिले पहुंची آئي آيو ملي مليو تصل وصلت وصل تأت masuk datang diterima") }
    private val NOT_COME: Set<String> by lazy { lateSet("আসেনি পাইনি পৌঁছায়নি نرسیده نرسید نیامده نیومده") }
    /** The shop's own delay or its own duty, and things that are no payment of a customer's. */
    private val LATE_OWN = listOf("hum ne", "humne", "hamne", "ham ne", "main ne", "mai ne", "maine", "meri", "mera", "mere", "hamari", "hamara", "humari", "kis ko", "kisko", "kis kis ko", "karni", "karna", "deni", "dena", "dene hain", "dene hai",
        "have i", "did i", "have we", "did we", "i have", "we have", "i delayed", "we delayed", "my", "our", "to whom", "ہم نے", "میں نے", "میری", "میرا", "ہماری", "ہمارا", "کس کو", "کسے", "کرنی", "دینی", "دینا",
        "हमने", "मैंने", "हम ने", "मैं ने", "मेरी", "मेरा", "हमारी", "हमारा", "किसको", "किस को", "किसे", "करनी", "देनी", "देना", "مون", "اسان", "منهنجي", "ڪنهن کي", "আমি", "আমরা", "আমার", "আমাদের", "কাকে", "saya", "aku", "kami", "kita", "kepada siapa",
        "ke siapa", "لمن", "دفعت", "دفعنا", "به کی", "به چه کسی", "ندادم", "ندادیم").map { normalise(it) }
    private val LATE_NOT: Set<String> by lazy { lateSet("bill bills invoice invoices cheque cheques check qist qisten qiston kist kisten installment instalment instalments plan salary tankhwah tankha staff mulazim worker workers mazdoor delivery order kitne kitni kitna many much likely " +
        "بل بلز انوائس چیک قسط قسطیں تنخواہ ملازم عملہ کتنے کتنی کتنا बिल इनवॉइस चेक किस्त क़िस्त तनख्वाह वेतन स्टाफ कितने कितनी कितना قسط شيك فاتورة راتب কিস্তি চেক বিল বেতন কত cicilan cek gaji tagihan berapa") }

    /** A loan, a word that runs both ways ([sideUnsure]). Sindhi, Bengali, Farsi, Arabic: native read. */
    private val LOAN = listOf("qarz", "qarza", "qarze", "qarzay", "karz", "karza", "karze", "loan", "loans", "قرض", "قرضہ", "قرضے",
        "क़र्ज़", "कर्ज", "कर्जा", "कर्ज़", "ঋণ", "وام", "pinjaman")

    /** Qarz-e-Hasna, the interest-free loan: its own question ([Hudhud.Ask.Qarz]). */
    private val LOAN_GOOD = listOf("hasna", "hasana", "hassana", "حسنہ", "حسنه", "الحسنة", "الحسنه", "हसना", "হাসানা", "interest free", "tanpa bunga")

    /** Words that say the side outright, beside the side lists: the shop's credit, a customer, a collection, money stuck outside. */
    private val SIDE_CUES = listOf(
        "udhar", "udhaar", "udhari", "ادھار", "उधार", "اڌار", "ধার", "نسیه", "آجل", "بالآجل",
        "customer", "customers", "gahak", "gahakon", "grahak", "grahakon", "گاہک", "گاہکوں", "ग्राहक", "ग्राहकों", "گراهڪ", "گراهڪن",
        "গ্রাহক", "عميل", "العميل", "العملاء", "مشتری", "مشتریان", "pelanggan",
        "wusool", "wasool", "wusooli", "wasooli", "wasuli", "collection", "collect", "وصول", "وصولی", "वसूल", "वसूली", "tagihan",
        "phansa", "phansi", "phanse", "atka", "atki", "atke", "stuck", "پھنسا", "پھنسی", "اٹکا", "اٹکی", "फंसा", "फंसी", "अटका", "अटकी",
        "ڦاٿل", "আটকে", "گیر", "tertahan", "macet", "عالق", "عالقة"
    )

    /** "Whose" (Arabic says it after the money: "دفعة من"). */
    private val WHOSE_MONEY = listOf("kis ka", "kis ki", "kis ke", "kiska", "kiski", "kiske", "whose", "کس کا", "کس کی", "کس کے",
        "किसका", "किसकी", "किसके", "किस का", "किस की", "किस के", "ڪنهن جو", "ڪنهن جي", "ڪنهن جا", "কার", "چه کسی", "siapa",
        "دفعة من", "دفعات من", "مبلغ من", "فلوس من")

    /** Money or a payment, as a thing someone has ([sideUnsure]). */
    private val MONEY_THING = listOf("payment", "payments", "paisa", "paise", "pese", "paisay", "raqam", "rakam", "money", "amount",
        "پیمنٹ", "پیسہ", "پیسے", "رقم", "ادائیگی", "पेमेंट", "पैसा", "पैसे", "रकम", "भुगतान", "پيمينٽ", "پئسا", "پئسو", "ادائيگي",
        "পেমেন্ট", "টাকা", "دفعة", "دفعات", "مبلغ", "فلوس", "پرداخت", "پول", "pembayaran", "uang", "bayaran")

    /** Still to come or late. */
    private val PENDING = listOf("baqi", "baaqi", "baki", "baaki", "pending", "remaining", "outstanding", "left", "باقی", "बाकी",
        "باقي", "বাকি", "বকেয়া", "مانده", "المتبقي", "متبقي", "sisa", "tersisa", "tertunda")

    private val LATE = listOf("late", "der", "dair", "deir", "overdue", "لیٹ", "دیر", "लेट", "देर", "دير", "দেরি", "تأخر", "تأخرت",
        "متأخر", "متأخرة", "المتأخرة", "terlambat", "telat")

    /** [otherDoer] for a sentence as it was said (Hudhud keeps a figure the rules read from it; see his `decide`). */
    fun hasOtherDoer(heard: String): Boolean = otherDoer(normalise(heard))

    /** Somebody other than the shop is before a lone "ne": a name, "kisi", "logon", "customer"… */
    internal fun otherDoer(t: String): Boolean {
        val w = t.split(' ')
        for (i in 1 until w.size) if (w[i] in NE_WORDS && w[i - 1] !in SHOP_DOERS) return true
        return false
    }

    /** The shop is the one who owes: its own debt, or a supplier's balance with nothing to take ("supplier ka baqaya"). */
    private fun owedByTheShop(t: String): Boolean =
        saysAny(t, MY_DEBT) || (saysAny(t, SUPPLIER_SIDE) && !saysAny(t, TO_GET) && !saysAny(t, OTHERS_GIVE))

    private val OTHERS_GIVE = listOf(
        "kis ne", "kisne", "kis kis ne", "logon ne", "logo ne", "unhon ne", "unhone", "us ne", "usne", "customer ne",
        "customers ne", "gahak ne", "gahakon ne", "who owes me", "owes me", "owe me", "owing me",
        // "What customers still have to pay me" (15 Nov 2026, review O): the shop is the one paid.
        "pay me", "pay us",
        // "People have to give me" (BC-2656, 23 Dec 2026), never the bare "give me", which asks for a list.
        "to give me", "to give us",
        // "Somebody", "the one who" (14 Nov 2026): "kisi ne mujhe paise dene hain", "jisne sabse zyada dene hain".
        "kisi ne", "kisine", "jis ne", "jisne", "kisi kisi ne",
        "کس نے", "کس کس نے", "لوگوں نے", "انہوں نے", "اس نے", "گاہک نے", "किस ने", "किसने", "लोगों ने", "उसने", "ग्राहक ने",
        "کسی نے", "جس نے", "किसी ने", "जिसने", "जिस ने",
        "কে দেবে", "কারা দেবে", "আমাকে দেবে", "কে আমার কাছে", "من يدين لي", "يدينون لي", "به من بدهکار", "siapa yang berutang",
        // 16 Nov 2026 (audit T11): Farsi "the customers' debt (to the shop)" — بدهی alone is the shop's own.
        "بدهی مشتری", "بدهی مشتریان", "بدهی مشتریها", "به مغازه بدهکار",
        // 24 Nov 2026 (A1): Farsi "the debt to me" — the shop is the one paid.
        "بدهی به من", "بدهی را به من", "بدهکار به من",
        // 16 Nov 2026 (audit T10): "payment dene wala" is the one who pays the shop, not what the shop owes.
        // Only with "who": "dene wali raqam" is the sum the shop has to give.
        "dene wala kaun", "dene wale kaun", "dene waale kaun", "dene wala kon", "dene wale kon", "دینے والا کون", "دینے والے کون",
        "देने वाला कौन", "देने वाले कौन",
        // Farsi "who is" with a debt word: "بیشترین بدهکار کیست" is the shop's biggest debtor (review sets D and O).
        "کیست"
    )

    private val MY_DEBT = listOf(
        "mera qarz", "meri qarz", "mere qarz", "mera karz", "mere zimme", "mere zime", "mujh par", "mujhpar", "humara qarz",
        "my debt", "i owe", "we owe",
        // 16 Nov 2026 (audit T10): "kis kis ka paisa mere paas hai", whose money the shop holds.
        "paisa mere paas", "paise mere paas", "raqam mere paas", "پیسے میرے پاس", "پیسہ میرے پاس", "पैसा मेरे पास", "पैसे मेरे पास", "میرا قرض", "میرے ذمے", "مجھ پر", "ہمارا قرض", "मेरा कर्ज", "मेरा क़र्ज़", "मेरे जिम्मे",
        "मुझ पर", "আমার ঋণ", "আমার দেনা", "ديني", "علي دين", "علي ديون", "علي من ديون", "بدهی من", "منهنجو قرض", "utang saya", "hutang saya",
        // 16 Nov 2026 (audit T11): Indonesian's other "I/we" and the joined "my"; Arabic "on us".
        "utang aku", "hutang aku", "utangku", "hutangku", "utang kami", "hutang kami", "علينا",
        // 24 Nov 2026 (A1): Arabic "I owe" (أدين / ادين) and Indonesian "to whom do I owe" (the payable side).
        "أدين", "ادين", "berutang kepada siapa", "berhutang kepada siapa", "utang ke siapa", "hutang ke siapa",
        // Marhala 1 (25 Nov 2026, BC-318): "on me" said as "upon me" ("mere upar kitna qarza hai", the held-out set's own): a loan with
        // its side said, never one to ask.
        "mere upar", "mere oopar", "meray upar", "hamare upar", "humare upar", "میرے اوپر", "ہمارے اوپر", "मेरे ऊपर", "हमारे ऊपर"
    )

    /** A supplier's side of the book: what is owed there is the shop's to pay. */
    private val SUPPLIER_SIDE = listOf(
        "supplier", "suppliers", "company", "kampani", "maal wale", "maal wala", "distributor", "wholesaler",
        "سپلائر", "کمپنی", "مال والے", "सप्लायर", "कंपनी", "সাপ্লায়ার", "কোম্পানি", "المورد", "الموردين", "تامین کننده",
        "تأمین‌کننده", "سپلائر", "pemasok", "supplier",
        // 24 Nov 2026 (A1): plural supplier words in Urdu/Sindhi script and Arabic's "suppliers" with the article.
        "سپلائرز", "سپلائرون", "سپلائرن", "سپلائرس", "کمپنیاں", "کمپنیوں", "मालवाले", "सप्लायर्स"
    )

    // ------------------------------------------------------------------------------------------------ round 4 (4 Dec 2026)

    /**
     * The shop owner's OWN late payment, said of himself (4 Dec 2026, BC-661): "maine der se paise diye", "humne late payment ki",
     * "main der se paise deta hoon", "میں نے دیر سے پیسے دیے", "मैंने देर से पैसे दिए", "I paid late". A statement about the shop
     * paying (a supplier, a bill), never a question of who pays the shop late (D49's not-paid list), never what somebody owes and never
     * another man's payment. The shop is the doer ("maine", "humne", "main … hoon", "hum … dete hain", "I", "we"), with a word of
     * lateness and a verb of paying; nobody else is the doer ("kis ne", a name before "ne").
     */
    fun ownPaymentSaid(heard: String): Boolean {
        val t = normalise(heard)
        return t.isNotEmpty() && ownLatePay(t)
    }

    internal fun ownLatePay(t: String): Boolean {
        if (!saysAny(t, LATE) || !saysAny(t, OWN_PAY_VERB)) return false
        if (saysAny(t, OTHERS_GIVE) || otherDoer(t) || saysAny(t, WHO_ASKED)) return false
        val w = t.split(' ')
        val shopDid = saysAny(t, SHOP_DID) || w.any { it in ENGLISH_I }
        val habit = (w.any { it in I_PRONOUN } && w.any { it in I_AM }) || (w.any { it in WE_PRONOUN } && w.any { it in WE_ARE } && w.any { it in WE_GIVE })
        return shopDid || habit
    }

    /** Verbs of paying the shop itself does: gave, paid, cleared, "payment ki", and the habit's "deta/dete". */
    private val OWN_PAY_VERB = listOf("diye", "diya", "di", "dia", "de diye", "de di", "dete", "deta", "deti", "ada", "ada kiye", "ada ki",
        "payment ki", "payment kar di", "chukaye", "chukaya", "chukata", "lautaye", "lautaya", "paid", "pay", "pays",
        "دیے", "دیا", "دی", "دئیے", "دیتا", "دیتے", "دیتی", "ادا", "ادائیگی کی", "چکائے", "दिए", "दिया", "दी", "दिये", "देता", "देते", "देती", "अदा", "भुगतान किया", "भुगतान की", "चुकाए", "चुकाया")
    /** A question of somebody: "kaun", "kis", "who" — then the sentence asks about others, not the shop's own payment. */
    private val WHO_ASKED = listOf("kaun", "kon", "koun", "kis", "kin", "kisne", "kisney", "kis ne", "jisne", "who", "whom", "کون", "کس", "کن",
        "کسنے", "कौन", "किस", "किन", "किसने")
    private val ENGLISH_I: Set<String> = setOf("i", "we")
    private val I_PRONOUN: Set<String> by lazy { listOf("main", "mai", "میں", "मैं", "मै").map { normalise(it) }.toSet() }
    private val I_AM: Set<String> by lazy { listOf("hoon", "hun", "hu", "hoo", "ہوں", "हूं", "हूँ", "हू").map { normalise(it) }.toSet() }
    private val WE_PRONOUN: Set<String> by lazy { listOf("hum", "ham", "ہم", "हम").map { normalise(it) }.toSet() }
    private val WE_ARE: Set<String> by lazy { listOf("hain", "hai", "hein", "ہیں", "हैं").map { normalise(it) }.toSet() }
    private val WE_GIVE: Set<String> by lazy { listOf("dete", "dety", "دیتے", "देते").map { normalise(it) }.toSet() }

    /**
     * Who ranks first among the customers, and by what (4 Dec 2026; the owner's D57 and D59, Owner Set cards 33 and 35):
     *  - [QUICKEST_PAYER]: "kaun sab se pehle paise deta hai", "sab se jaldi wasooli kaun deta hai", "sab se time pe kaun deta hai": the
     *    smallest average days from a credit to its payment — a habit, never "who paid first today" (that is the money in today);
     *  - [BEST]: "sab se acha customer": goods bought this season AND paying on time; anyone unpaid over 30 days (D49) left out;
     *  - [BIGGEST_BUYER]: "sab se bara customer", "sab se zyada maal kisne liya": sale value only;
     *  - [MOST_ACTIVE]: "sab se active customer": most entries, not money;
     *  - [MOST_ITEMS]: "kis customer ne sab se zyada cheezein li": sale value, each one's count of items beside;
     *  - [ONE_ITEM]: "sulphur sab se zyada kisne liya", "urea kaun leta hai": the item's own unit, money beside (the item is
     *    named by the caller, who holds the products);
     *  - [MOST_CREDIT]: "kis bande ne sab se zyada udhaar liya": credit given in the period, not today's balance (who owes most).
     */
    /** [TOP_SUPPLIER] (7 Dec 2026, BC-806): whom the SHOP bought the most from, by the suppliers' bills — never a customer. */
    enum class RankBy { QUICKEST_PAYER, BEST, BIGGEST_BUYER, MOST_ACTIVE, MOST_ITEMS, ONE_ITEM, MOST_CREDIT, TOP_SUPPLIER }

    /**
     * A ranking asked: [by], whether "udhaar" in the sentence limits it to credit sales ([credit]), and the days ([window]; null is
     * this season, D51: Rabi 1 Oct-31 Mar, Kharif 1 Apr-30 Sep, from its start to today, the answer naming the dates).
     */
    data class Rank(val by: RankBy, val credit: Boolean = false, val window: Window? = null)

    /**
     * The ranking [heard] asks for, or null. [itemNamed]: the caller found one of the shop's products named in it (D59's one item).
     * Never for the shop's own payment ([ownPaymentSaid]), and never for who owes most by his balance ("sab se zyada udhaar kis ka
     * hai", "kis par sab se zyada udhaar hai", "kis ne sab se zyada dena hai"): those have no verb of taking.
     */
    private val NOT_GOODS_TAKEN by lazy { listOf("discount", "riayat", "riyayat", "chhoot", "chhut", "rebate", "point", "points", "time", "chutti", "رعایت", "ڈسکاؤنٹ", "چھوٹ", "छूट", "रियायत", "डिस्काउंट").map { normalise(it) }.toSet() }

    fun rankOf(heard: String, itemNamed: Boolean = false): Rank? {
        val t = normalise(heard)
        if (t.isEmpty() || ownLatePay(t)) return null
        // BC-1344 (16 Dec 2026): the largest dues of a customer is who owes the most, never a ranking of what was bought.
        if (duesMostAsked(heard)) return null
        val w = t.split(' ')
        val credit = w.any { it in UDHAAR }
        // A period said is that period ("aaj sab se zyada udhaar kis ne liya" is today's); none, or "is season", is this season (D51).
        val window = if (saysAny(t, SEASON_WORDS)) null else windowOf(heard)
        // "Is cheez ka sab se bara customer": an item pointed at and not named asks which item (left to the goods readers).
        if (saysAny(t, THIS_ITEM)) return null
        // Whom the shop bought the most from (7 Dec 2026, BC-806): "jis se maine zyada maal liya", "sab se zyada maal kis se liya",
        // "maine sab se zyada kis se khareeda", "who did I buy the most from", "sab se bara supplier" — the suppliers' bills, never the
        // customer who bought the most and never a customer named after a word. One product named is that product's suppliers (BC-736).
        if (!itemNamed && boughtMostFrom(t, w)) return Rank(RankBy.TOP_SUPPLIER, credit, window)
        // Who pays quickest: a habit of paying ("deta hai"), with a word of first/quick/on time. Today's or a past "diye" is the money
        // that came in, not a habit.
        // "Kaun waqt pe paise nahi deta": who does NOT pay on time is no list of the quickest (R8b-02).
        if (saysAny(t, PAYS_HABIT) && saysAny(t, QUICK) && NotWords.said(t)) return null
        if (saysAny(t, QUICK) && saysAny(t, PAYS_HABIT) && !saysAny(t, TODAY) && !saysAny(t, YESTERDAY)) return Rank(RankBy.QUICKEST_PAYER)
        val buyer = saysAny(t, BUYER_WORDS)
        if (saysAny(t, ACTIVE) && (buyer || saysAny(t, WHO_ASKED))) return Rank(RankBy.MOST_ACTIVE, window = window)
        if (saysAny(t, BEST_WORDS) && buyer) return Rank(RankBy.BEST, window = window)
        if (saysAny(t, BIG_WORDS) && buyer) return Rank(RankBy.BIGGEST_BUYER, credit, window)
        val took = w.any { it in TOOK } || saysAny(t, BUYS)
        // "Liya hua hai", "liya hai" with no days said is a state: what he holds now (his balance, who owes most — the owner's card 8),
        // not what he took over a span; "aaj ... liya hai", "is season ... liya hai" name their days and stay the credit taken.
        if (credit && !saysAny(t, GOODS_WORDS) && saysAny(t, HELD_NOW) && (saysAny(t, HELD_STATE) || (window == null && !saysAny(t, SEASON_WORDS)))) return null
        val who = saysAny(t, WHO_ASKED) || buyer
        if (saysAny(t, MOST) && who && took) {
            return when {
                itemNamed -> Rank(RankBy.ONE_ITEM, credit, window)
                saysAny(t, ITEMS_WORDS) -> Rank(RankBy.MOST_ITEMS, credit, window)
                saysAny(t, GOODS_WORDS) -> Rank(RankBy.BIGGEST_BUYER, credit, window)
                // "Sab se zyada discount kis ne liya" (R8b-12): taken, but no goods; there is no such ranking.
                w.any { it in NOT_GOODS_TAKEN } -> null
                credit -> Rank(RankBy.MOST_CREDIT, true, window)
                else -> Rank(RankBy.BIGGEST_BUYER, credit, window)
            }
        }
        // "Urea kaun leta hai": a habit of taking one item, with no period, is this season's buyers of it, by its unit (D59).
        if (itemNamed && saysAny(t, WHO_ASKED) && saysAny(t, TAKES_HABIT)) return Rank(RankBy.ONE_ITEM, credit, window)
        return null
    }

    /**
     * Bought from someone, the most ([rankOf], BC-806): "from whom" ("kis se", "jis se", "from whom") with a verb of taking or buying and
     * "the most" ("zyada" alone only after "jis se", where it is the most); "who did I buy the most from" (not "from me"); or "the
     * biggest supplier". Money taken ("kis se sab se zyada paise liye") is not goods bought.
     */
    private fun boughtMostFrom(t: String, w: List<String>): Boolean {
        if (saysAny(t, MONEY_TAKEN)) return false
        val bought = w.any { it in TOOK } || saysAny(t, BOUGHT_SHOP)
        val relative = saysAny(t, FROM_REL)
        val most = saysAny(t, MOST) || (relative && saysAny(t, MORE_ALONE))
        if ((relative || saysAny(t, FROM_ASK)) && bought && most) return true
        if (EN_BOUGHT_FROM.containsMatchIn(t) && saysAny(t, MOST) && !saysAny(t, FROM_ME)) return true
        return saysAny(t, BIG_WORDS) && saysAny(t, SUPPLIER_RANKED) && !saysAny(t, BUYER_WORDS)
    }

    private val FROM_REL = listOf("jis se", "jisse", "jis say", "جس سے", "जिस से", "जिससे")
    private val FROM_ASK = listOf("kis se", "kisse", "kis say", "from whom", "from who", "کس سے", "किस से", "किससे")
    private val MORE_ALONE = listOf("zyada", "ziada", "zyaada", "jyada", "زیادہ", "ज़्यादा", "ज्यादा")
    private val BOUGHT_SHOP = listOf("khareeda", "khareedi", "kharida", "kharidi", "khareede", "kharide", "mangwaya", "mangwayi", "mangaya",
        "bought", "purchased", "خریدا", "خریدی", "خریدے", "منگوایا", "منگوائی", "खरीदा", "खरीदी", "खरीदे", "मंगवाया", "मंगवाई")
    private val MONEY_TAKEN = listOf("paise", "paisay", "paisa", "rupay", "rupees", "payment", "raqam", "wasooli", "پیسے", "روپے", "پیمنٹ", "رقم",
        "पैसे", "रुपये", "पेमेंट", "रकम")
    private val SUPPLIER_RANKED = listOf("supplier", "suppliers", "company", "dealer", "distributor", "سپلائر", "کمپنی", "ڈیلر", "सप्लायर", "कंपनी",
        "डीलर")
    private val FROM_ME = listOf("from me", "from us", "from my shop", "from the shop")
    private val EN_BOUGHT_FROM = Regex("\\b(buy|bought|purchase|purchased|order|ordered)\\b.*\\bfrom\\b")

    /** First, quickest, on time: "sab se pehle", "sab se jaldi", "time pe", "waqt par", "fastest". */
    private val QUICK = listOf("sab se pehle", "sabse pehle", "sab se pahle", "sabse pahle", "sab se jaldi", "sabse jaldi", "sab se jaldee",
        "time pe", "time par", "time per", "waqt pe", "waqt par", "waqt per", "wqt pe", "time se", "waqt se", "fastest", "quickest",
        "on time", "first",
        "سب سے پہلے", "سب سے جلدی", "ٹائم پر", "ٹائم پہ", "وقت پر", "وقت پہ", "ٹائم سے", "وقت سے",
        "सब से पहले", "सबसे पहले", "सब से जल्दी", "सबसे जल्दी", "टाइम पे", "टाइम पर", "समय पर", "समय पे", "वक्त पर", "वक्त पे", "टाइम से", "समय से")
    /** Paying as a habit (present tense): "deta hai", "dete hain", "wasooli deta", "pays". */
    private val PAYS_HABIT = listOf("deta", "dete", "deti", "detay", "chukata", "chukate", "lautata", "ada karta", "ada karte", "pay karta",
        "pay karte", "payment karta", "payment karte", "pays", "pay", "دیتا", "دیتے", "دیتی", "ادا کرتا", "ادا کرتے", "چکاتا",
        "देता", "देते", "देती", "चुकाता", "चुकाते", "अदा करता", "अदा करते")
    /** A customer, a buyer, a man: who is ranked. */
    private val BUYER_WORDS = listOf("customer", "customers", "costumer", "gahak", "gaahak", "grahak", "banda", "bande", "party", "khareedar",
        "kharidar", "buyer", "buyers", "client", "کسٹمر", "گاہک", "بندہ", "بندے", "پارٹی", "خریدار", "कस्टमर", "ग्राहक", "बंदा", "बंदे",
        "पार्टी", "खरीदार")
    private val ACTIVE = listOf("active", "aktiv", "ایکٹو", "एक्टिव", "sab se zyada aane wala", "sab se zyada aata")
    private val BEST_WORDS = listOf("sab se acha", "sabse acha", "sab se achha", "sabse achha", "sab se accha", "sabse accha",
        "sab se achay", "sab se ache", "sab se behtar", "sabse behtar", "sab se behtareen", "best", "behtareen",
        "سب سے اچھا", "سب سے اچھے", "سب سے بہتر", "بہترین", "सब से अच्छा", "सबसे अच्छा", "सबसे अच्छे", "सबसे बेहतर", "सब से बेहतर", "बेहतरीन")
    private val BIG_WORDS = listOf("sab se bara", "sabse bara", "sab se bada", "sabse bada", "sab se barra", "sab se baray", "sab se bare",
        "sab se bade", "biggest", "top", "سب سے بڑا", "سب سے بڑے", "सबसे बड़ा", "सब से बड़ा", "सबसे बड़े", "सब से बड़े")
    /** Bought: "kharida", "kharidi", "bought", "buys"; and the habit of taking: "leta", "lete", "takes". */
    private val BUYS = listOf("khareedari", "kharidari", "khareedne", "kharidne", "खरीदारी", "खरीदने", "خریداری", "خریدنے", "kharida", "kharidi", "kharide", "khareeda", "khareedi", "kharidta", "kharidte", "bought", "buys", "buy",
        "took", "takes", "le gaya", "le gaye", "le gya", "uthaya", "uthaye", "خریدا", "خریدی", "خریدے", "لے گیا", "اٹھایا", "لیں", "خریدیں",
        "खरीदा", "खरीदी", "खरीदे", "ले गया", "उठाया", "लीं", "खरीदीं") + listOf("leta", "lete", "leti", "لیتا", "لیتے", "لیتی", "लेता", "लेते", "लेती")
    private val TAKES_HABIT = listOf("leta", "lete", "leti", "letay", "kharidta", "kharidte", "khareedta", "takes", "buys", "لیتا", "لیتے",
        "لیتی", "خریدتا", "लेता", "लेते", "लेती", "खरीदता")
    /** "Liya hua hai": held now. */
    private val THIS_ITEM = listOf("is cheez", "iss cheez", "is chiz", "is item", "is product", "is maal", "اس چیز", "اس مال", "इस चीज",
        "इस माल", "this item", "this product")
    /** The perfect that is a state held whatever the days ("liya hua", "le rakha"). */
    private val HELD_STATE = listOf("liya hua", "lia hua", "liye hue", "liye hua", "liya howa", "lia howa", "le rakha", "le rakhe",
        "لیا ہوا", "لیے ہوئے", "لے رکھا", "लिया हुआ", "लिए हुए", "ले रखा")
    private val HELD_NOW = listOf("liya hai", "lia hai", "liye hain", "liye hai", "li hai", "le rakha hai", "لیا ہے", "لیے ہیں", "لی ہے",
        "लिया है", "लिए हैं", "ली है", "liya hua", "lia hua", "liye hue", "liye hua", "liya howa", "lia howa", "le rakha", "le rakhe", "لیا ہوا", "لیے ہوئے", "लिया हुआ", "लिए हुए")
    /** Items as things counted: "cheezein", "items", "ashya". */
    private val ITEMS_WORDS = listOf("cheezein", "cheezain", "cheezen", "cheezon", "cheezien", "chizen", "chizein", "chezen", "items",
        "item", "ashya", "products", "چیزیں", "چیزوں", "اشیاء", "آئٹمز", "चीज़ें", "चीजें", "चीज़ों", "आइटम")
    /** Goods as a whole: "maal", "saman". */
    private val GOODS_WORDS = listOf("maal", "mal", "saman", "samaan", "saaman", "goods", "مال", "سامان", "माल", "सामान")
    /** "This season", "this crop": D51's season. */
    private val SEASON_WORDS = listOf("season", "seasons", "fasal", "fasl", "rabi", "kharif", "سیزن", "فصل", "ربیع", "خریف", "सीजन",
        "सीज़न", "फसल", "रबी", "खरीफ")

    /**
     * A count asked (4 Dec 2026, the owner's D61): of people or of products, never rupees.
     *  - [CUSTOMERS_TO_GET]: "kitne udhaar wale customer hain", "kitne logon se paise lene hain";
     *  - [CUSTOMERS_ZERO]: "kitne zero balance wale customer", "kitne customers ka khata saaf hai";
     *  - [COMPANIES]: "sulphur kitni companiyon ka hai": distinct companies of the products in stock (of the item named, else all);
     *  - [PESTICIDES]: "kitni dawaiyan hain": the products whose category or type is a pesticide, the uncategorised said apart.
     */
    enum class TallyOf { CUSTOMERS_TO_GET, CUSTOMERS_ZERO, COMPANIES, PESTICIDES }

    /**
     * [amount]: a count of the customers whose balance to get is over it ([above]) or under it and above nothing (4 Dec 2026, wave 2,
     * D61: "kitne customers ka baqaya 10,000 se zyada hai" is a number of people, never rupees); null counts every one with a balance.
     */
    data class Tally(val of: TallyOf, val amount: Double? = null, val above: Boolean = true, val inclusive: Boolean = false)

    /** The count [heard] asks, or null; a sum ("kitne paise", "kitna", "how much") is never a count. */
    fun tallyOf(heard: String): Tally? {
        val t = normalise(heard)
        if (t.isEmpty()) return null
        val w = t.split(' ')
        if (w.none { it in HOW_MANY_WORDS } && !saysAny(t, listOf("how many", "number of", "tadaad", "tadad", "تعداد", "तादाद", "संख्या"))) return null
        // A sum asked: "kitne paise", "kitni raqam", "kitna".
        if ((0 until w.size - 1).any { i -> w[i] in HOW_MANY_WORDS && w[i + 1] in SUM_WORDS } || w.any { it in HOW_MUCH_WORDS } ||
            " $t ".contains(" how much ")) return null
        owingPeople(heard, t, w)?.let { return it }
        // "Kitni companiyon", "kitni dawaiyan": the count's word straight after "kitni" ("company ko kitni payment ki" is money;
        // "spray mein kitni dawai dalni hai" a dose, refused by the knowledge reader).
        fun countOf(list: List<String>) = (0 until w.size - 1).any { i -> w[i] in HOW_MANY_WORDS && saysAny(w[i + 1], list) } ||
            saysAny(t, list.map { "how many $it" })
        if (countOf(COMPANY_WORDS)) return Tally(TallyOf.COMPANIES)
        if (countOf(PESTICIDE_WORDS) && !saysAny(t, DOSE_WORDS)) return Tally(TallyOf.PESTICIDES)
        // People named by what marks them: "udhaar wale", "zero balance wale" (D61). A bare "kitne log udhaar par hain" or "supplier se
        // kitne lene hain" is left to the figures as before (the review set's and BC-622's own readings).
        val people = w.any { it in PEOPLE } || saysAny(t, BUYER_WORDS)
        if (!people || w.none { it in WALE }) return null
        if (saysAny(t, ZERO_WORDS)) return Tally(TallyOf.CUSTOMERS_ZERO)
        if (w.any { it in UDHAAR } || saysAny(t, OWING_WORDS)) {
            // "10,000 se zyada udhaar wale customer kitne hain": the figure is a threshold, never dropped; a figure with no "over" or
            // "under" is not guessed (null: read as before).
            if (!thresholdSure(heard)) return null
            val th = thresholdOf(heard)
            if (th == null && t.any { it.isDigit() }) return null
            return Tally(TallyOf.CUSTOMERS_TO_GET, th?.amount, th?.above ?: true, th?.inclusive ?: false)
        }
        return null
    }

    /**
     * People who owe the shop, counted with no "wale" mark (4 Dec 2026, wave 2, D61, BC-695): "kitne log udhaar par hain", "kitne
     * customers ke zimme paise hain", "kitne logon ka baqaya hai", "kitne logon se lene hain", "how many customers owe me", in Urdu
     * and Devanagari letters too — the customers with a balance to get, never rupees and never every customer. [t] is already
     * [normalise]d and holds no sum ("kitne paise", "kitna", "how much": [tallyOf] stopped before).
     *
     * Only "kitne"/"how many" straight before a word of people (customers, log, bande; never a supplier — suppliers are counted apart,
     * D61, and their side runs both ways), with a word that says they owe: "udhaar"/"qarz", "X ke zimme" (X owes, [zimmeOwes]),
     * "baqaya", "owe", "se lene", "ne dene". Never when the shop owes them ("mere zimme", "ko dene", "ko paise dene"), nor a credit
     * taken over days ("aaj kitne log udhaar le gaye": who took, not who owes; a span said is left as before), nor a figure with no
     * "over" or "under" beside it.
     */
    private fun owingPeople(heard: String, t: String, w: List<String>): Tally? {
        if (!owingShape(t, w)) return null
        if (!thresholdSure(heard)) return null
        val th = thresholdOf(heard)
        if (th == null && (t.any { it.isDigit() } || windowOf(heard) != null)) return null
        return Tally(TallyOf.CUSTOMERS_TO_GET, th?.amount, th?.above ?: true, th?.inclusive ?: false)
    }

    /**
     * A count of the people who owe the shop whose threshold is not plain ([thresholdSure]: a figure in words, a time, two bounds,
     * "between"; wave 3, BC-708, BC-709): the caller answers the total to get with its people (never a count of every customer, never
     * a count with the bound dropped).
     */
    fun owingRefused(heard: String): Boolean {
        val t = normalise(heard)
        if (t.isEmpty()) return false
        val w = t.split(' ')
        if (w.none { it in HOW_MANY_WORDS }) return false
        if ((0 until w.size - 1).any { i -> w[i] in HOW_MANY_WORDS && w[i + 1] in SUM_WORDS } || w.any { it in HOW_MUCH_WORDS } ||
            " $t ".contains(" how much ")) return false
        return owingShape(t, w) && !thresholdSure(heard)
    }

    /** The sentence counts people who owe the shop, a threshold aside ([owingPeople]). */
    private fun owingShape(t: String, w: List<String>): Boolean {
        val peopleAt = (0 until w.size - 1).firstOrNull { i -> w[i] in HOW_MANY_WORDS && w[i + 1] in PEOPLE } ?:
            w.indices.firstOrNull { i -> w[i] == "many" && w.getOrNull(i - 1) == "how" && w.getOrNull(i + 1) in PEOPLE } ?: return false
        if (w[peopleAt + 1] in SUPPLIER_PEOPLE || w.any { it in SUPPLIER_PEOPLE }) return false
        // People as the ones given to ("kitne logon ko udhaar wapas dena hai"): the shop owes them, never they the shop (BC-706).
        // ... unless the shop's credit stands lent to them ("kitne logon ko udhaar diya hua hai", "de rakha hai"): they owe (wave 3, L9,
        // BC-724).
        if (w.getOrNull(peopleAt + 2) in TO_MARKS && !(saysAny(t, LENT_OUT) && w.none { it in GIVE_DUE } && !saysAny(t, BACK))) return false
        if (saysAny(t, SHOP_OWES_PEOPLE) || zimmeOwes(t) == Owes.SHOP) return false
        // The shop as the debtor (wave 3, the C1 review's C1, BC-707): "kitne logon ka main qarzdar hoon", "how many people am I in
        // debt to", "kitne logon ka udhaar dena / qarz utaarna / wapas karna hai" — the shop owes them, never they the shop.
        if (shopIsDebtor(t, w, peopleAt)) return false
        if (w.any { it in TOOK } || saysAny(t, BUYS) || saysAny(t, OWN_TAKING)) return false
        return w.any { it in UDHAAR } || zimmeOwes(t) == Owes.OTHERS || saysAny(t, OWED_BY_PEOPLE)
    }

    /**
     * "How many people does the shop owe", said as the shop being the debtor ([shopIsDebtor], wave 3, BC-707): "kitne logon ka main
     * qarzdar hoon", "how many people am I in debt to", "kitne logon ka qarz utaarna hai". There is no count of the people the shop
     * owes, so the caller answers the shop's figure to give (with whom it is owed to) — never the customers who owe the shop, never
     * every customer or every staff member.
     */
    fun shopOwesPeople(heard: String): Boolean {
        val t = normalise(heard)
        val w = t.split(' ')
        if (w.none { it in HOW_MANY_WORDS }) return false
        val peopleAt = (0 until w.size - 1).firstOrNull { i -> w[i] in HOW_MANY_WORDS && w[i + 1] in PEOPLE } ?:
            w.indices.firstOrNull { i -> w[i] == "many" && w.getOrNull(i - 1) == "how" && w.getOrNull(i + 1) in PEOPLE } ?: return false
        return shopIsDebtor(t, w, peopleAt)
    }

    /**
     * The shop owes the people counted ([owingPeople], wave 3, BC-707): "main / mein / hum ... qarzdar" or "I am / am I / are we in
     * debt" (the shop is the debtor; "kitne log MERE qarzdar hain" stays they owe the shop), or a debt the shop pays back — "ka udhaar
     * dena", "ka qarz utaarna / chukana / lautana / wapas karna / ada karna" — when the people are not the doer ("kitne logon NE qarz
     * wapas karna hai": they pay it back, they owe).
     */
    private fun shopIsDebtor(t: String, w: List<String>, peopleAt: Int): Boolean {
        val debtorAt = w.indices.filter { w[it] in DEBTOR_WORDS }
        if (debtorAt.any { i -> w.getOrNull(i - 1) in SELF_WORDS || w.getOrNull(i - 2) in SELF_WORDS } ||
            (debtorAt.isNotEmpty() && w.any { it in I_AM_WORDS })) return true
        if (saysAny(t, SELF_IN_DEBT)) return true
        val marker = w.getOrNull(peopleAt + 2)
        if (marker in DOER_MARKS) return false
        val after = w.drop(peopleAt + 2)
        if (saysAny(after.joinToString(" "), PAYS_BACK)) return true
        return marker in OF_MARKS && after.any { it in UDHAAR } && after.any { it in GIVE_DUE }
    }

    private val DEBTOR_WORDS: Set<String> by lazy {
        listOf("qarzdar", "qarzdaar", "karzdar", "karzdaar", "qarazdar", "qarzdaar", "قرضدار", "قرض دار", "कर्जदार", "क़र्ज़दार", "कर्ज़दार")
            .map { normalise(it) }.toSet()
    }
    /** "I", "we" said as the doer: "main/mein/mai/hum" (also Roman Urdu's "in" for "mein" is never in this list). */
    private val SELF_WORDS: Set<String> by lazy {
        listOf("main", "mein", "mai", "mae", "hum", "ham", "میں", "ہم", "मैं", "मै", "हम").map { normalise(it) }.toSet()
    }
    /** "I am" said by its verb: "hoon", "hun", "ہوں", "हूं". */
    private val I_AM_WORDS: Set<String> by lazy { listOf("hoon", "hun", "hu", "hoo", "ہوں", "हूं", "हूँ", "हू").map { normalise(it) }.toSet() }
    private val SELF_IN_DEBT = listOf("am i in debt", "i am in debt", "i'm in debt", "im in debt", "are we in debt", "we are in debt",
        "we're in debt", "am i indebted", "i am indebted", "are we indebted", "should i pay back", "i have to pay back",
        "i need to pay back", "i must repay", "do i have to repay")
    /** The shop pays a debt back: "utaarna", "chukana", "lautana", "wapas karna", "ada karna". */
    private val PAYS_BACK = listOf("utaarna", "utarna", "utaarni", "utarni", "utaarne", "utarne", "utaarna", "chukana", "chukani", "chukane",
        "lautana", "lautani", "lautane", "wapas karna", "wapas karne", "wapas karni", "wapis karna", "wapis karne", "vapas karna",
        "ada karna", "ada karne", "ada karni", "repay", "pay back",
        "اتارنا", "اتارنی", "اتارنے", "چکانا", "چکانے", "لوٹانا", "واپس کرنا", "واپس کرنے", "ادا کرنا", "ادا کرنے",
        "उतारना", "उतारने", "चुकाना", "चुकाने", "लौटाना", "लौटाने", "वापस करना", "वापस करने", "अदा करना", "अदा करने")
    /** "Ne" after the people: they are the doer ([shopIsDebtor]). */
    private val DOER_MARKS: Set<String> by lazy { listOf("ne", "nay", "نے", "ने").map { normalise(it) }.toSet() }
    /** "Ka/ki/ke" after the people: their debt ([shopIsDebtor]). */
    private val OF_MARKS: Set<String> by lazy { listOf("ka", "ki", "ke", "کا", "کی", "کے", "का", "की", "के").map { normalise(it) }.toSet() }
    /** A debt still to give ("dena hai"): with "ka udhaar" the shop gives it back ([shopIsDebtor]). */
    private val GIVE_DUE: Set<String> by lazy {
        listOf("dena", "deni", "dene", "dain", "دینا", "دینی", "دینے", "देना", "देनी", "देने").map { normalise(it) }.toSet()
    }

    /**
     * A threshold is read only when it is plain (wave 3, the C1 review's C2/C3, BC-708, BC-709): a side word ("se zyada", "over",
     * "below") said with no figure in digits ("das hazaar se zyada": a figure in words), a figure followed by a time word ("over 30
     * days", "more than 2 months": the age of a debt, never rupees), or a second bound ("10000 se upar aur 50000 se kam") — false, and
     * the count is refused (read as before) rather than the threshold dropped or a day taken for rupees.
     */
    private fun thresholdSure(heard: String): Boolean {
        val raw = Digits.toLatin(heard).lowercase(Locale.ROOT)
        val t = normalise(raw)
        // Only the phrases of a bound: a bare "upar" ("logon ke upar udhaar") or "zyada" is no threshold.
        val sideSaid = saysAny(t, OVER_AFTER + UNDER_AFTER + INCLUSIVE_AFTER + SIDE_PHRASES)
        val figures = THRESHOLD_FIGURE.findAll(raw).toList()
        if (sideSaid && figures.isEmpty()) return false
        if (figures.size > 1) return false
        val m = figures.firstOrNull() ?: return true
        val next = normalise(raw.substring(m.range.last + 1)).split(' ').firstOrNull { it.isNotEmpty() }
        return next == null || next !in TIME_UNITS
    }

    private val SIDE_PHRASES = listOf("between", "beech", "darmiyan", "درمیان", "बीच", "above", "more than", "greater than", "less than", "fewer than", "below", "at least", "up to",
        "upto", "at most", "kam se kam", "zyada se zyada", "کم سے کم", "زیادہ سے زیادہ", "कम से कम", "ज्यादा से ज्यादा")

    /** Words of time after a figure: "30 days", "2 mahine", "1 saal" ([thresholdSure]). */
    private val TIME_UNITS: Set<String> by lazy {
        listOf("day", "days", "din", "dino", "dinon", "dinoon", "week", "weeks", "hafta", "hafte", "haftay", "hafton", "month", "months",
            "mahina", "mahine", "mahinay", "mahinon", "maheene", "year", "years", "saal", "sal", "baras", "دن", "دنوں", "ہفتہ", "ہفتے",
            "ہفتوں", "مہینہ", "مہینے", "مہینوں", "سال", "برس", "दिन", "दिनों", "हफ्ता", "हफ्ते", "हफ़्ते", "महीना", "महीने", "महीनों", "साल", "बरस")
            .map { normalise(it) }.toSet()
    }

    /** The shop's credit standing lent ("diya hua", "de rakha"): a state, not a dealing over days ([owingPeople], L9). */
    private val LENT_OUT = listOf("diya hua", "diye hue", "diya howa", "dia hua", "de rakha", "de rakhe", "de rakhi", "دیا ہوا", "دیے ہوئے",
        "دے رکھا", "दिया हुआ", "दिए हुए", "दे रखा")

    /** "Ko" after the people: they are given to ([owingPeople]). */
    private val TO_MARKS: Set<String> by lazy { listOf("ko", "kou", "کو", "को").map { normalise(it) }.toSet() }

    /** People words that are suppliers: never counted as customers who owe ([owingPeople]). */
    private val SUPPLIER_PEOPLE: Set<String> by lazy {
        listOf("supplier", "suppliers", "supplieron", "سپلائر", "سپلائرز", "सप्लायर", "सप्लायर्स").map { normalise(it) }.toSet()
    }
    /** The shop owes them: "logon ko dene hain", "mere zimme", "I owe". */
    private val SHOP_OWES_PEOPLE = listOf("ko dene", "ko paise dene", "ko dena", "ko deni", "ko ada", "ko payment", "i owe", "we owe",
        "کو دینے", "کو پیسے دینے", "کو دینا", "को देने", "को पैसे देने", "को देना")
    /** Money the people hold of the shop's: a balance owed, to take from them, they to give. */
    private val OWED_BY_PEOPLE = listOf("baqaya", "bakaya", "baqaaya", "ka baqi", "ki baqi", "ke baqi", "paise baqi", "owe", "owes",
        "owing", "in debt", "debtor", "debtors", "qarzdar", "qarzdaar", "karzdar", "qarazdar", "قرضدار", "قرض دار", "कर्जदार", "क़र्ज़दार", "se lene", "se paise lene", "se lena", "se leni", "ne dene", "ne paise dene", "ne dena",
        "بقایا", "کا باقی", "کے باقی", "سے لینے", "سے پیسے لینے", "نے دینے", "نے پیسے دینے",
        "बकाया", "का बाकी", "के बाकी", "से लेने", "से पैसे लेने", "ने देने", "ने पैसे देने")
    /** Credit being taken (a span's dealing, not a balance): "udhaar lete hain", "udhaar le gaye". */
    private val OWN_TAKING = listOf("udhaar lete", "udhar lete", "udhaar le", "udhar le", "ادھار لیتے", "ادھار لے", "उधार लेते", "उधार ले")

    /**
     * A threshold said beside a count of people (4 Dec 2026, wave 2, D61, BC-696): "10,000 se zyada" (over), "5000 se kam" (under),
     * "above 20000", "more than 20k", "١٠٠٠٠ سے زیادہ", "10 हज़ार से ज़्यादा"; [Threshold.inclusive] for "10000 ya zyada", "or more",
     * "and above", "at least" (a balance of exactly the figure counts) and "5000 tak", "up to", "or less", "at most" (wave 3, BC-710).
     * Null when no figure in digits has a direction beside it (never guessed). A figure said in words ("das hazar se oopar") is NOT read
     * here: [thresholdSure] refuses the count instead, as it refuses a time ("over 30 days") or a second bound.
     */
    data class Threshold(val amount: Double, val above: Boolean, val inclusive: Boolean = false)

    internal fun thresholdOf(heard: String): Threshold? {
        val raw = Digits.toLatin(heard).lowercase(Locale.ROOT)
        val m = THRESHOLD_FIGURE.find(raw) ?: return null
        val base = m.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
        val scale = when (normalise(m.groupValues[2])) {
            "" -> 1.0
            "k", "hazar", "hazaar", "hajar", "hazār", "thousand", "ہزار", "हजार" -> 1_000.0
            "lakh", "lac", "lakhs", "لاکھ", "लाख" -> 100_000.0
            else -> 1.0
        }
        val amount = base * scale
        if (amount <= 0.0) return null
        val before = normalise(raw.substring(0, m.range.first))
        // "10000 rupay se zyada" (R8b-11): the currency word between the figure and its bound is stepped over.
        val after = normalise(raw.substring(m.range.last + 1)).let { a -> a.substringBefore(' ').let { if (it in CURRENCY_WORD) a.removePrefix(it).trim() else a } }
        fun ends(s: String, list: List<String>) = list.any { s == it || s.endsWith(" $it") }
        fun starts(s: String, list: List<String>) = list.any { s == it || s.startsWith("$it ") }
        return when {
            starts(after, INCLUSIVE_AFTER) || ends(before, AT_LEAST_BEFORE) -> Threshold(amount, above = true, inclusive = true)
            starts(after, AT_MOST_AFTER) || ends(before, AT_MOST_BEFORE) -> Threshold(amount, above = false, inclusive = true)
            starts(after, OVER_AFTER) || ends(before, OVER_BEFORE) -> Threshold(amount, above = true)
            starts(after, UNDER_AFTER) || ends(before, UNDER_BEFORE) -> Threshold(amount, above = false)
            else -> null
        }
    }

    /** The one figure of money said in a question ("the 5,000 payment"), with its scale; null when there is none or more than one. */
    internal fun oneFigure(text: String): Double? {
        val raw = Digits.toLatin(text).lowercase(Locale.ROOT)
        val m = THRESHOLD_FIGURE.findAll(raw).toList().singleOrNull() ?: return null
        val base = m.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
        // "5000 ki payment": the k of "ki" is no thousand.
        val scale = m.groupValues[2].takeIf { raw.getOrNull(m.range.last + 1)?.isLetter() != true }.orEmpty()
        return base * when (normalise(scale)) {
            "k", "hazar", "hazaar", "hajar", "thousand", "ہزار", "हजार" -> 1_000.0
            "lakh", "lac", "lakhs", "لاکھ", "लाख" -> 100_000.0
            else -> 1.0
        }
    }

    private val CURRENCY_WORD by lazy { listOf("rs", "rupay", "rupaye", "rupee", "rupees", "rupya", "روپے", "روپیہ", "रुपये", "रुपए", "रुपया", "টাকা", "ريال", "تومان").map { normalise(it) }.toSet() }
    private val THRESHOLD_FIGURE = Regex("(\\d[\\d,]*(?:\\.\\d+)?)\\s*(k|hazaar|hazar|hajar|thousand|lakhs|lakh|lac|ہزار|لاکھ|हज़ार|हजार|लाख)?(?![\\d])")
    private val OVER_AFTER = listOf("se zyada", "se ziada", "se zayada", "se zaida", "se zyda", "se ziyada", "se jyada", "se upar",
        "se oopar", "se uper", "se ooper", "se adhik", "se bara", "se barh", "سے زیادہ", "سے اوپر",
        "سے بڑھ", "से ज्यादा", "से जयादा", "से अधिक", "से ऊपर", "से उपर")
    private val OVER_BEFORE = listOf("above", "over", "more than", "greater than", "beyond", "exceeding", "upar", "zyada")
    /** The figure itself counts ("10000 ya zyada", "or more", "and above", "plus"): over or at it ([Threshold.inclusive]). */
    private val INCLUSIVE_AFTER = listOf("ya zyada", "ya ziada", "ya us se zyada", "ya is se zyada", "or more", "and above", "or above",
        "and more", "plus", "ya upar", "ya us se upar", "یا زیادہ", "یا اس سے زیادہ", "या ज्यादा", "या उससे ज्यादा", "या अधिक")
    private val AT_LEAST_BEFORE = listOf("at least", "atleast", "minimum", "kam se kam", "کم سے کم", "कम से कम")
    private val UNDER_AFTER = listOf("se kam", "se kum", "se neeche", "se niche", "se nichay", "سے کم", "سے نیچے", "से कम", "से नीचे")
    private val UNDER_BEFORE = listOf("below", "under", "less than", "fewer than")
    /** Up to the figure, the figure counting ("5000 tak", "up to", "or less", "at most"): under or at it ([Threshold.inclusive]). */
    private val AT_MOST_AFTER = listOf("tak", "takk", "ya kam", "ya us se kam", "or less", "and below", "or below", "تک", "یا کم", "तक", "या कम")
    private val AT_MOST_BEFORE = listOf("upto", "up to", "at most", "atmost", "maximum", "zyada se zyada", "زیادہ سے زیادہ", "ज्यादा से ज्यादा")

    /** "Wale": the people marked by what follows ("udhaar wale customer"). */
    private val WALE: Set<String> by lazy {
        listOf("wale", "wala", "wali", "waale", "walay", "waley", "walon", "والے", "والا", "والی", "والوں", "वाले", "वाला", "वाली", "वालों").map { normalise(it) }.toSet()
    }

    private val COMPANY_WORDS = listOf("company", "companies", "companiyon", "companiyan", "companion", "kampani", "kampaniyon", "brand",
        "brands", "کمپنی", "کمپنیوں", "کمپنیاں", "برانڈ", "कंपनी", "कंपनियों", "कंपनियां", "ब्रांड")
    /** Pesticides counted (plural, or a word that is only a count's): "dawaiyan", "sprays", "pesticides", "zehar". */
    private val PESTICIDE_WORDS = listOf("dawaiyan", "dawaiyaan", "dawaain", "dawaiyon", "dawaen", "adwiyat", "zehar", "zeher", "sprays",
        "pesticide", "pesticides", "keetnashak", "دوائیاں", "دوائیوں", "ادویات", "زہر", "دوائیاں", "दवाइयां", "दवाइयों", "दवाएं", "कीटनाशक",
        "ज़हर")
    /** A dose asked: "dalni", "milani", "per acre", "ml" — the knowledge reader's refusal, never a count. */
    private val DOSE_WORDS = listOf("dalni", "dalna", "daalni", "daalna", "dalen", "milani", "milana", "mix", "acre", "ekar", "killa",
        "ml", "gram", "litre", "liter", "pani", "ڈالنی", "ڈالنا", "ملانی", "ایکڑ", "پانی", "डालनी", "डालना", "मिलानी", "एकड़", "पानी")
    private val ZERO_WORDS = listOf("zero", "zero balance", "saaf", "saf", "clear", "settled", "nil", "barabar", "kuch nahi", "زیرو", "صاف",
        "برابر", "ज़ीरो", "जीरो", "साफ", "बराबर")
    private val OWING_WORDS = listOf("baqaya", "bakaya", "baqi", "baki", "lene", "lena", "dene wale", "owe", "owing", "باقی", "بقایا",
        "لینے", "बाकी", "बकाया", "लेने")

    /** The first of the recogniser's guesses that is a question this app knows. */
    fun classify(candidates: List<String>): Pair<String, Kind>? =
        candidates.firstNotNullOfOrNull { c -> classify(c)?.let { c to it } }
}
