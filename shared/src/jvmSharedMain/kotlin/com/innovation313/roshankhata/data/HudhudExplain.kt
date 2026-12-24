package com.innovation313.roshankhata.data

/**
 * Three small readers beside the engine (23 Dec 2026), each from a sentence heard wrong on a real phone:
 *
 *  - "explain it more", "in simple words", "give an example" said of the last answer ([asked], BC-2680): it was read on its own, so "in
 *    business terms" was the shop's own card. The turn belongs to the last answer; with none he asks what to explain.
 *  - the shop's own card is opened only by a sentence that asks for it ([shopSaid], BC-2681): "business", "karobar", "dukaan" inside another
 *    request are a subject, never a request for the shop's phone, e-mail and address.
 *  - the phone lost, stolen or broken and what becomes of the book ([lostPhone], BC-2682): how to back up or bring it back, never "nobody can
 *    see your data", which the word "safe" had made of it.
 *
 * All three are strict: words of their own lists only, no book is read, nothing is written.
 */
object HudhudExplain {

    private fun words(s: String): List<String> = VoiceQuestion.normalise(s).split(' ').filter { it.isNotEmpty() }
    private fun set(text: String): Set<String> = text.split(' ', '\n').filter { it.isNotBlank() }.flatMap { words(it) }.toSet()

    // ------------------------------------------------------------------------------------------ explain the last answer

    /** A word that asks for an explanation by itself. */
    private val CORE: Set<String> by lazy { set("""
        samjhao samjhao samjha samjhana samjhaen samjhain samjhaiye samjhaye samjhado wazahat wazahath misaal misal mithal masalan tafseel tafsil tafseelan
        explain explained explanation elaborate elaboration simplify clarify example examples detail details detailed simpler
        سمجھاؤ سمجھائیں سمجھائیے سمجھا سمجھانا وضاحت مثال تفصیل تفصیلاً تفصیلی
        समझाओ समझाइए समझाइये समझाएं समझा समझाना मिसाल उदाहरण विस्तार तफ़सील तफसील
        سمجهايو سمجهاءِ سمجهاء وضاحت مثال تفصيل
        اشرح اشرحي اشرحها اشرحه وضح وضّح مثال مثالا مثالًا بالتفصيل تفصيل التفصيل شرح الشرح فصل
        توضیح مثال جزئیات تفصیل
        বোঝান বুঝিয়ে বোঝাও উদাহরণ বিস্তারিত ব্যাখ্যা
        jelaskan jelasin penjelasan contoh contohnya rinci detail detailnya rincian sederhanakan
    """) }

    /** What may stand beside it: more, simply, in words of trade, please, and the little words. */
    private val BESIDE: Set<String> by lazy { set("""
        thora thori thoda thodi zara aur or mazeed mazid zyada ek koi kuch achi achay ache tarah tareeqe se mein main me ke ki ka ko kar do dein den de dijiye karo karen karein
        batao bataen batain bataein bataiye bata dena please plz mehrbani meherbani farma ye yeh is isko isay ise isi us usko isse iska iski iss mujhe mujhay hamein asaan aasan asan saada sada saadi
        lafzon lafz alfaaz alfaz zaban zabaan andaaz andaz tariqe tareeqa karobari karobar karobaar business dukan dukaan dukandar dukandari tijarat hisab khol kholkar baat phir dobara dubara
        samajh nahi nahin nai aaya aayi aya ayi na bhai ji jee yaar janab sir hudhud haan acha accha theek to tou bhi hi wali wala wale urdu roman ab
        can could you would will it that this them more a an the bit little further in into for of to by with me us my our please kindly again simple simply easy easier plain words word terms term language way
        give show say tell put make some what do does mean means didn t don understand did i not get so and also like layman s full as now ok okay hey yes about shop trade shopkeeper owner
        ذرا دے کر تھوڑا تھوڑی اور مزید زیادہ ایک کوئی کچھ اچھی طرح طریقے سے میں کے کی کا کو کر دو دیں دیجیے کرو کریں بتاؤ بتائیں بتائیے بتا یہ اس اسے اسکو مجھے ہمیں آسان سادہ لفظوں الفاظ زبان انداز
        کاروباری کاروبار دکان دکاندار کھول بات پھر دوبارہ سمجھ نہیں آیا آئی بھائی جی مہربانی براہ کرم تو بھی ہی
        ज़रा जरा थोड़ा थोड़ी और ज़्यादा ज्यादा एक कोई कुछ अच्छी तरह तरीके से में के की का को कर देकर दे दो दें दीजिए करो करें बताओ बताइए बता यह ये इसे इस इसको मुझे हमें आसान सरल सीधे शब्दों भाषा लफ़्ज़ों
        कारोबारी कारोबार बिज़नेस बिजनेस दुकान खोल बात फिर दोबारा समझ नहीं आया आई भाई जी कृपया प्लीज़ प्लीज तो भी ही
        وڌيڪ ٿورو ٿوري سان ۾ جي جو کي ڪري ڏيو ڏي هڪ مون هي هن آسان لفظن ٻوليءَ ٻيهر مهرباني ٻڌايو ڪاروباري
        أكثر لي هذا هذه ذلك من فضلك رجاء رجاءً مزيد المزيد بكلمات بسيطة بسيط ببساطة بلغة لغة الأعمال التجارة أعطني اعطني مع على مرة أخرى ممكن هل يمكنك أن قليلا قليلًا بشكل أبسط
        بیشتر بده بدهید بدین لطفا لطفاً کمی یک یه با این را رو برایم برام ساده زبان کلمات به دوباره کن کنید می‌شود میشه تر ساده‌تر کسب کار بزن بزنید
        আরও আরো একটু একটা সহজ সহজে ভাষায় করে বলুন বলো দিন দাও এটা এটি আমাকে দয়া ব্যবসার ব্যবসায়িক আবার কথায় ভাবে করুন করো বুঝিনি
        lebih lanjut lagi tolong dong dengan bahasa kata sederhana mudah yang secara saya itu ini beri berikan kasih satu sebuah bisa anda kamu bisnis usaha mohon coba
    """) }

    /**
     * Whether [heard] only asks for an explanation, an example, the detail or simpler words of what was said before: a word of [CORE] and
     * nothing beside it but [BESIDE]. "Kamran ka balance tafseel se" and "margin samjhao" hold a word of their own and are questions.
     */
    fun asked(heard: String): Boolean {
        val w = words(heard)
        if (w.isEmpty() || w.size > 14) return false
        // "Dukan ka hisab tafseel se batao" (R8a-16): the shop's account is asked, not the last answer again.
        if (w.any { it in SHOP_SAID } && w.any { it in ACCOUNT_SAID }) return false
        val core = w.any { it in CORE } || SIMPLER.any { run -> has(w, run) }
        return core && w.all { it in CORE || it in BESIDE }
    }

    private val SHOP_SAID: Set<String> by lazy { set("dukan dukaan karobar karobaar business دکان کاروبار दुकान कारोबार") }
    private val ACCOUNT_SAID: Set<String> by lazy { set("hisab hisaab khata khaata account حساب کھاتہ हिसाब खाता") }

    /** "In simple words", "in business language", "asaan lafzon mein": a manner that asks the same, with no word of explaining. */
    private val SIMPLER: List<List<String>> by lazy { listOf(
        "simple words", "simpler words", "easy words", "plain words", "business language", "business terms", "business words", "simple language", "plain language", "layman terms",
        "layman s terms", "asaan lafzon", "asan lafzon", "aasan lafzon", "asaan alfaaz", "asaan zaban", "asan zaban", "aasan zaban", "karobari zaban", "karobari andaaz", "karobar ki zaban", "business ki zaban",
        "business zaban", "آسان الفاظ", "آسان لفظوں", "آسان زبان", "کاروباری زبان", "کاروباری انداز", "आसान शब्दों", "आसान भाषा", "सरल भाषा", "सरल शब्दों", "कारोबारी भाषा", "बिज़नेस की भाषा",
        "آسان لفظن", "بكلمات بسيطة", "بشكل أبسط", "به زبان ساده", "সহজ ভাষায়", "bahasa sederhana", "bahasa bisnis"
    ).map { words(it) } }

    private fun has(w: List<String>, run: List<String>): Boolean = run.isNotEmpty() && (0..w.size - run.size).any { i -> run.indices.all { w[i + it] == run[it] } }

    /**
     * What an explanation is of: the last answer again ([told], its card says what the figure rests on), the entries behind a balance; asks
     * what when there is none. Never an entry's form, a choice, a setting or a change: those are not opened again by "explain".
     */
    fun of(told: Hudhud.Ask?): Hudhud.Ask {
        val a = (told as? Hudhud.Ask.Guessed)?.ask ?: told
        return when {
            a is Hudhud.Ask.Parties && a.ids.size == 1 -> Hudhud.Ask.Person(a.ids, Hudhud.Facet.ENTRIES)
            a == null || a == Hudhud.Ask.Unknown || a is Hudhud.Ask.DidYouMean || a is Hudhud.Ask.Chat || a is Hudhud.Ask.Voice || a is Hudhud.Ask.Look ||
                a is Hudhud.Ask.CallMe || a is Hudhud.Ask.Act || a is Hudhud.Ask.Shop || !HudhudDialogue.safe(a) -> WHAT
            else -> a
        }
    }

    val WHAT: Hudhud.Ask = Hudhud.Ask.About(Hudhud.AboutTopic.EXPLAIN_WHAT)

    // ------------------------------------------------------------------------------------------ the shop's own card

    /** "Pata" is an address beside the shop ("meri dukan ka pata"), and "know" elsewhere. */
    private val PATA: Set<String> by lazy { set("pata pataa پتہ پتا पता") }
    private val PROFILE: Set<String> by lazy { set("profile profil پروفائل پروفایل پروفائيل प्रोफ़ाइल प्रोफाइल প্রোফাইল الملف") }

    /** With a shop's word: the words of a sentence that asks for the shop's own card and nothing else. */
    private val CARD_BESIDE: Set<String> by lazy { set("""
        meri mera mere hamari hamara hamare apni apna apne ki ka ke ko kya kia hai he hain hy batao bataen batain bata dikhao dikha dekhao dekhna dekhni do dein den sab sari saari poori puri pura poora
        malumat maloomat info information detail details tafseel tafsilat bare baray mein main me kuch zara bhai ji please mujhe janab kaun kon konsi kaunsi si sa scene سین सीन
        badlo badalni badalna badal change update edit بدلو بدلنی بدلنا बदलो बदलनी बदलना
        my our the of about show tell me us is are what which please all full see view give s a i your and
        میری میرا میرے ہماری ہمارا اپنی اپنا کی کا کے کو کیا ہے ہیں بتاؤ بتائیں بتائیے بتا دکھاؤ دکھائیں دکھا دو دیں سب ساری پوری معلومات تفصیل تفصیلات بارے میں کچھ ذرا مجھے کون سی
        मेरी मेरा मेरे हमारी अपनी की का के को क्या है हैं बताओ बताइए बता दिखाओ दिखा दो दें सब सारी पूरी जानकारी विवरण बारे में कुछ ज़रा जरा मुझे कौन सी
        منهنجي منهنجو جي جو جا کي ڇا آهي ٻڌايو ڏيکاريو معلومات بابت تفصيل
        ما هي هو معلومات بيانات تفاصيل عن أرني اعرض كل لي أخبرني
        چیست اطلاعات مشخصات درباره نشان بده بگو همه من را رو به
        আমার আমাদের কি কী তথ্য বিস্তারিত সম্পর্কে বলুন বলো দেখাও দেখান সব
        apa informasi data detail tentang tampilkan lihat beri tahu saya kami semua info
    """) }

    /**
     * Whether [heard] really asks for the shop's [facet]: its phone, address, e-mail or bank by that very word and "my"/"the shop"; the
     * whole card ([Hudhud.ShopFacet.ALL]) by the word profile, or by a sentence of nothing but the shop and "show me". The private facts
     * are never told of a guess. The shop's name, tax number, currency, country and trade are no private fact and stay with the readers.
     */
    fun shopSaid(heard: String, facet: Hudhud.ShopFacet): Boolean {
        val w = words(heard)
        fun on(vararg c: HudhudMind.C) = w.any { x -> HudhudMind.meaningOf(x).any { it in c } }
        val shop = on(HudhudMind.C.SHOP, HudhudMind.C.ME, HudhudMind.C.OWN)
        return when (facet) {
            // Arabic says "the shop's number" with the word that is an amount in Urdu: with an Arabic shop beside it, it is the number.
            Hudhud.ShopFacet.PHONE -> shop && on(HudhudMind.C.PHONE) || w.any { it in ARABIC_NUMBER } && w.any { it in ARABIC_SHOP }
            Hudhud.ShopFacet.ADDRESS -> on(HudhudMind.C.ADDRESS) || shop && w.any { it in PATA }
            Hudhud.ShopFacet.EMAIL -> on(HudhudMind.C.EMAIL)
            Hudhud.ShopFacet.BANK -> on(HudhudMind.C.BANK)
            Hudhud.ShopFacet.ALL -> w.any { it in PROFILE } ||
                on(HudhudMind.C.SHOP) && w.all { x -> x in CARD_BESIDE || HudhudMind.meaningOf(x).any { it == HudhudMind.C.SHOP || it == HudhudMind.C.ME || it == HudhudMind.C.OWN } }
            else -> true
        }
    }

    private val ARABIC_NUMBER: Set<String> by lazy { words("رقم الرقم").toSet() }
    private val ARABIC_SHOP: Set<String> by lazy { words("متجر المتجر متجري متجرنا محلي المحل محلنا").toSet() }

    /** [read] with no private card of the shop in it that [heard] did not ask for ([shopSaid]); none is left as words he could not place. */
    fun guarded(heard: String, read: Hudhud.Ask): Hudhud.Ask = when (read) {
        is Hudhud.Ask.Shop -> if (shopSaid(heard, read.facet)) read else Hudhud.Ask.Unknown
        is Hudhud.Ask.Guessed -> guarded(heard, read.ask).let { if (it == read.ask) read else it }
        is Hudhud.Ask.DidYouMean -> if (read.unsure != null || read.options.firstOrNull() !is Hudhud.Ask.Shop) read else {
            // The shop's own number stays a tap; it is not the answer told first when the sentence did not say whose.
            val first = read.options.first() as Hudhud.Ask.Shop
            if (shopSaid(heard, first.facet) || read.options.size < 2) read else read.copy(options = read.options.drop(1) + first)
        }
        else -> read
    }

    // ------------------------------------------------------------------------------------------ the phone lost

    private val DEVICE: Set<String> by lazy { set("""phone phones mobile mobil cell cellphone handset device fone فون موبائل موبايل ہینڈسیٹ फोन फ़ोन मोबाइल फोन
        هاتف هاتفي جوال جوالي موبايلي الهاتف گوشی گوشیم موبایل ফোন ফোনটা মোবাইল hp ponsel handphone telepon""") }
    private val LOST: Set<String> by lazy { set("""gum ghum gumm kho khojaye khoya khogaya chori chhin chin toot tut toota kharab jal pani gir band khatam lost lose loses losing stolen steal steals theft robbed snatched missing
        broke broken breaks break damaged damage dies died dead burnt drowned گم کھو چوری چھن ٹوٹ خراب جل گر बंद खो गुम चोरी छिन टूट खराब ख़राब जल गिर چوري ٽٽي ڀڄي وڃائجي
        ضاع سرق سُرق فقدت انكسر تعطل تلف ضياع گم دزدیده شکست خراب بشکند হারিয়ে হারালে চুরি ভেঙে নষ্ট hilang dicuri rusak pecah kecurian""") }
    private val CHANGED: Set<String> by lazy { set("badal badla badli badlun change changed changing switch switched replace replaced بدل بدلا बदल बदला बदली ganti غيرت عوض বদল") }
    private val BOOK: Set<String> by lazy { set("""data deta khata khaata khate khatay khaate hisab hisaab record records ledger book books entries entry customers app backup roshan
        ڈیٹا کھاتہ کھاتا کھاتے حساب ریکارڈ ایپ डेटा डाटा खाता खाते हिसाब रिकॉर्ड ऐप ڊيٽا کاتو کاتا کاتي بيانات بياناتي دفتر دفتري الدفتر حسابات حساباتي داده داده‌ها دفترم حساب حسابم حساب‌ها
        ডেটা খাতা হিসাব তথ্য হিসাবের catatan buku pembukuan""") }
    private val BACK: Set<String> by lazy { set("""wapas wapis vapas laun launga lao laoon laana lana recover restore back return mil milega milay retrieve واپس لاؤں بحال वापस लाऊं लाऊँ واپس أستعيد استعادة استرجاع برگردانم بازیابی ফেরত
        ফিরে kembali memulihkan pulihkan mengembalikan""") }
    private val SEEN: Set<String> by lazy { set("dekh dekhta dekhe see sees read share send دیکھ देख ديکھ يرى رؤية ببیند দেখতে melihat lihat kisi someone anyone koi کوئی कोई") }
    /** "How will my data be saved": said of the data itself, with no word of losing. */
    private val SAVED: Set<String> by lazy { set("bachega bachegi bachaun bachao bachaoon bachana بچے بچاؤں بچائیں बचेगा बचाऊं बचाऊँ") }

    /** The help page for a phone lost, stolen, broken or changed and the book on it: "faq_backup", or "faq_restore" to bring it back; else null. */
    fun lostPhone(heard: String): String? {
        val w = words(heard)
        if (w.size < 3 || w.any { x -> x.any { it.isDigit() } }) return null
        val book = w.any { it in BOOK }
        val phone = w.any { it in DEVICE }
        val lost = w.any { it in LOST }
        if (!book || w.any { it in SEEN } && !lost) return null
        // "Can the thief see my data" (R8a-17): who can open the book on a lost phone is the lock's page, not the backup's.
        if (phone && lost && w.any { it in SEEN && it !in ANYONE } && w.none { it in BACK }) return "faq_lock"
        if (phone && (lost || w.any { it in CHANGED })) return if (w.any { it in BACK } || !lost) "faq_restore" else "faq_backup"
        return if (w.any { it in SAVED } && w.any { it in DATA }) "faq_backup" else null
    }

    private val ANYONE: Set<String> by lazy { set("kisi someone anyone koi کوئی कोई") }
    private val DATA: Set<String> by lazy { set("data deta ڈیٹا डेटा डाटा") }

    // ------------------------------------------------------------------------------------------ a product said letter by letter

    private val URDU_LETTERS: Map<String, Char> by lazy { mapOf("اے" to 'a', "بی" to 'b', "سی" to 'c', "ڈی" to 'd', "ای" to 'e', "ایف" to 'f', "جی" to 'g', "ایچ" to 'h', "آئی" to 'i', "جے" to 'j',
        "کے" to 'k', "ایل" to 'l', "ایم" to 'm', "این" to 'n', "او" to 'o', "پی" to 'p', "کیو" to 'q', "آر" to 'r', "ایس" to 's', "ٹی" to 't', "یو" to 'u', "وی" to 'v', "ایکس" to 'x', "وائی" to 'y', "زیڈ" to 'z') }
    private val HINDI_LETTERS: Map<String, Char> by lazy { mapOf("ए" to 'a', "बी" to 'b', "सी" to 'c', "डी" to 'd', "ई" to 'e', "एफ" to 'f', "जी" to 'g', "एच" to 'h', "आई" to 'i', "जे" to 'j', "के" to 'k',
        "एल" to 'l', "एम" to 'm', "एन" to 'n', "ओ" to 'o', "पी" to 'p', "आर" to 'r', "एस" to 's', "टी" to 't', "यू" to 'u', "वी" to 'v', "एक्स" to 'x') }

    /**
     * A product saved by its initials and heard by the names of the letters ("ڈی اے پی", "डीएपी" for DAP; BC-2692): the letters are put
     * together when they spell a word of a product of the book ([isProduct]), and nothing else is touched ("جی" and "کے" are words too).
     */
    fun spelledLetters(heard: String, isProduct: (String) -> Boolean): String {
        if (heard.none { it in '\u0600'..'\u06FF' || it in '\u0900'..'\u097F' }) return heard
        val w = heard.split(' ')
        val out = ArrayList<String>()
        var i = 0
        while (i < w.size) {
            var took = 0
            for (n in minOf(5, w.size - i) downTo 2) {
                val run = (i until i + n).map { URDU_LETTERS[w[it].trim('؟', '?', '،', ',', '۔')] ?: HINDI_LETTERS[w[it].trim('?', '।', ',')] }
                if (run.all { it != null } && isProduct(run.joinToString(""))) { out += run.joinToString("").uppercase(); took = n; break }
            }
            if (took == 0) { out += joined(w[i], isProduct) ?: w[i]; took = 1 }
            i += took
        }
        return out.joinToString(" ")
    }

    /** The letters written as one word ("डीएपी", "ڈیاےپی"). */
    private fun joined(word: String, isProduct: (String) -> Boolean): String? {
        val x = word.trim('؟', '?', '،', ',', '۔', '।')
        if (x.length < 3) return null
        val map = if (x[0] in '\u0900'..'\u097F') HINDI_LETTERS else if (x[0] in '\u0600'..'\u06FF') URDU_LETTERS else return null
        val b = StringBuilder()
        var at = 0
        while (at < x.length) {
            val hit = map.keys.filter { x.startsWith(it, at) }.maxByOrNull { it.length } ?: return null
            b.append(map.getValue(hit)); at += hit.length
        }
        return b.toString().takeIf { it.length >= 2 && isProduct(it) }?.uppercase()
    }
}
