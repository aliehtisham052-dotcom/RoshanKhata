package com.innovation313.roshankhata.data

/**
 * The words that name the 60 K5 knowledge cards (16 Dec 2026, D15-22) in the strict reader of [HudhudKnowledge]: for each card, the
 * phrases a shopkeeper says for it in the app's nine languages, and the token each becomes. Each phrase is a whole name (two words
 * or more where one word would be a word of the book or of a sentence), so a sentence that merely holds one of the words is not read.
 * [PAIR] holds the cards whose name is itself a pair ("invoice aur receipt"): "... mein farq" asks the card, as for a margin and a
 * markup. A card that is not ACTIVE answers nothing ([HudhudKnowledge.atom]), whatever the words here say.
 */
internal object HudhudKnowledgeCardWords {
    val ATOM_OF: Map<String, String> = mapOf(
        "qqk105" to "K105",
        "qqk106" to "K106",
        "qqk107" to "K107",
        "qqk108" to "K108",
        "qqk109" to "K109",
        "qqk110" to "K110",
        "qqk111" to "K111",
        "qqk112" to "K112",
        "qqk113" to "K113",
        "qqk207" to "K207",
        "qqk208" to "K208",
        "qqk209" to "K209",
        "qqk210" to "K210",
        "qqk211" to "K211",
        "qqk212" to "K212",
        "qqk213" to "K213",
        "qqk214" to "K214",
        "qqk216" to "K216",
        "qqk217" to "K217",
        "qqk218" to "K218",
        "qqk304" to "K304",
        "qqk305" to "K305",
        "qqk306" to "K306",
        "qqk307" to "K307",
        "qqk308" to "K308",
        "qqk309" to "K309",
        "qqk310" to "K310",
        "qqk311" to "K311",
        "qqk312" to "K312",
        "qqk313" to "K313",
        "qqk405" to "K405",
        "qqk406" to "K406",
        "qqk407" to "K407",
        "qqk408" to "K408",
        "qqk409" to "K409",
        "qqk410" to "K410",
        "qqk411" to "K411",
        "qqk412" to "K412",
        "qqk413" to "K413",
        "qqk507" to "K507",
        "qqk508" to "K508",
        "qqk509" to "K509",
        "qqk510" to "K510",
        "qqk511" to "K511",
        "qqk604" to "K604",
        "qqk605" to "K605",
        "qqk606" to "K606",
        "qqk607" to "K607",
        "qqk608" to "K608",
        "qqk609" to "K609",
        "qqk610" to "K610",
        "qqk611" to "K611",
        "qqk612" to "K612",
        "qqk613" to "K613",
        "qqk804" to "K804",
        "qqk805" to "K805",
        "qqk806" to "K806",
        "qqk807" to "K807",
        "qqk808" to "K808",
        "qqk809" to "K809"
    )

    val PAIR: Set<String> = setOf("qqk105", "qqk107", "qqk108", "qqk112", "qqk113", "qqk409", "qqk608", "qqk804")

    val VOCAB: Map<String, List<String>> = mapOf(
        "qqk105" to listOf(
            "assets and liabilities", "asset and liability", "assets liabilities", "assets aur liabilities", "asset aur liability", "اثاثے اور واجبات", "اثاثہ اور ذمہ داری", "संपत्ति और देनदारी", "एसेट और लायबिलिटी", "اثاثا ۽ ذميواريون", "الأصول والخصوم", "الاصول والالتزامات", "دارایی و بدهی", "সম্পদ ও দায়", "aset dan kewajiban", "aset dan liabilitas"
        ),
        "qqk106" to listOf(
            "owner's equity", "owners equity", "equity of the owner", "net worth of the shop", "owner ki equity", "owner equity", "maalik ka hissa", "مالک کا حصہ", "مالک کی ایکویٹی", "मालिक की इक्विटी", "मालिक का हिस्सा", "مالڪ جو حصو", "حقوق الملكية", "حقوق المالك", "حقوق صاحبان سرمایه", "سهم مالک", "মালিকের ইকুইটি", "মালিকের অংশ", "ekuitas pemilik", "modal pemilik"
        ),
        "qqk107" to listOf(
            "capital and drawings", "owner's drawings", "owners drawings", "drawings", "capital aur drawings", "owner ki drawings", "کیپٹل اور ڈرائنگز", "مالک کی ڈرائنگز", "कैपिटल और ड्रॉइंग्स", "मालिक की ड्रॉइंग्स", "ڪيپيٽل ۽ ڊرائنگز", "رأس المال والمسحوبات", "المسحوبات الشخصية", "سرمایه و برداشت", "برداشت مالک", "মূলধন ও উত্তোলন", "modal dan prive", "prive"
        ),
        "qqk108" to listOf(
            "cash basis and accrual basis", "cash basis", "accrual basis", "accrual accounting", "cash accounting", "cash basis aur accrual basis", "کیش بنیاد اور ایکروئل بنیاد", "ایکروئل اکاؤنٹنگ", "कैश बेसिस और एक्रुअल बेसिस", "एक्रुअल अकाउंटिंग", "ڪيش بيسس ۽ ايڪروئل بيسس", "الأساس النقدي وأساس الاستحقاق", "أساس الاستحقاق", "الأساس النقدي", "مبنای نقدی و مبنای تعهدی", "مبنای تعهدی", "مبنای نقدی", "ক্যাশ বেসিস ও অ্যাক্রুয়াল বেসিস", "অ্যাক্রুয়াল বেসিস", "basis kas dan basis akrual", "basis akrual", "basis kas"
        ),
        "qqk109" to listOf(
            "depreciation", "deprication", "ghisai", "ghisaee", "ڈیپریسی ایشن", "فرسودگی", "گھساوٹ", "डेप्रिसिएशन", "मूल्यह्रास", "घिसावट", "ڊيپريسيئيشن", "گهسجڻ", "الإهلاك", "الاهلاك", "الاستهلاك", "استهلاک", "অবচয়", "ডেপ্রিসিয়েশন", "penyusutan", "depresiasi"
        ),
        "qqk110" to listOf(
            "bank reconciliation", "reconcile bank", "bank book and bank statement", "reconciliation", "bank reconcile", "bank statement ka milan", "بینک ریکنسلی ایشن", "ریکنسلی ایشن", "بینک اسٹیٹمنٹ کا ملان", "बैंक रीकंसिलिएशन", "रीकंसिलिएशन", "بئنڪ ريڪنسليئيشن", "تسوية البنك", "التسوية البنكية", "تطبیق بانکی", "مغایرت‌گیری بانکی", "ব্যাংক রিকনসিলিয়েশন", "rekonsiliasi bank"
        ),
        "qqk111" to listOf(
            "supporting papers", "supporting documents", "paper behind the entry", "keep receipts and bills", "entry ka kaghaz", "bill sambhal kar rakhna", "سپورٹنگ ڈاکومنٹس", "اندراج کا کاغذ", "بل سنبھال کر رکھنا", "सपोर्टिंग डॉक्यूमेंट", "एंट्री का कागज़", "سپورٽنگ ڊاڪيومينٽس", "المستندات الداعمة", "مستندات القيد", "مدارک پشتیبان", "سند ثبت", "সহায়ক কাগজ", "এন্ট্রির কাগজ", "dokumen pendukung", "bukti catatan"
        ),
        "qqk112" to listOf(
            "revenue and profit", "sales revenue", "revenue", "revenue aur profit", "ریونیو اور منافع", "ریونیو", "रेवेन्यू और मुनाफा", "रेवेन्यू", "ريونيو ۽ نفعو", "ريونيو", "الإيرادات والربح", "الايرادات", "الإيرادات", "درآمد فروش", "درآمد و سود", "রাজস্ব ও লাভ", "রেভিনিউ", "pendapatan dan laba", "pendapatan penjualan"
        ),
        "qqk113" to listOf(
            "profit report and balance sheet", "balance sheet", "income statement", "profit and loss statement", "profit report", "profit report aur balance sheet", "profit and loss", "بیلنس شیٹ", "انکم اسٹیٹمنٹ", "منافع کی رپورٹ", "बैलेंस शीट", "इनकम स्टेटमेंट", "मुनाफे की रिपोर्ट", "بيلنس شيٽ", "انڪم اسٽيٽمينٽ", "الميزانية العمومية", "قائمة الدخل", "ترازنامه", "صورت سود و زیان", "ব্যালেন্স শিট", "আয় বিবরণী", "neraca", "laporan laba rugi"
        ),
        "qqk207" to listOf(
            "gross profit", "total munafa", "گراس پرافٹ", "مجموعی منافع", "ग्रॉस प्रॉफिट", "सकल मुनाफा", "گراس پرافٽ", "إجمالي الربح", "مجمل الربح", "سود ناخالص", "গ্রস প্রফিট", "মোট লাভ", "laba kotor"
        ),
        "qqk208" to listOf(
            "net profit", "khalis munafa", "نیٹ پرافٹ", "خالص منافع", "नेट प्रॉफिट", "शुद्ध मुनाफा", "نيٽ پرافٽ", "خالص نفعو", "صافي الربح", "سود خالص", "নিট প্রফিট", "নিট লাভ", "laba bersih"
        ),
        "qqk209" to listOf(
            "cost of goods sold", "cogs", "cost of sales", "bike hue maal ki cost", "کاسٹ آف گڈز سولڈ", "بکے ہوئے مال کی لاگت", "कॉस्ट ऑफ़ गुड्स सोल्ड", "बिके माल की लागत", "ڪاسٽ آف گڊز سولڊ", "وڪامجي ويل مال جي لاڳت", "تكلفة البضاعة المباعة", "بهای تمام‌شده کالای فروخته‌شده", "بهای کالای فروخته‌شده", "বিক্রীত পণ্যের খরচ", "harga pokok penjualan", "harga pokok barang terjual"
        ),
        "qqk210" to listOf(
            "landed cost", "carriage in", "cost with carriage", "freight in", "kiraye ke saath cost", "bhaare ke saath cost", "لینڈڈ کاسٹ", "کرائے سمیت لاگت", "کیریج ان", "लैंडेड कॉस्ट", "भाड़े सहित लागत", "لينڊيڊ ڪاسٽ", "ڀاڙي سميت لاڳت", "التكلفة شاملة الشحن", "تكلفة الشحن الواردة", "بهای تمام‌شده با کرایه حمل", "بهای تمام‌شده با حمل", "ভাড়াসহ খরচ", "ল্যান্ডেড কস্ট", "biaya mendarat", "harga pokok dengan ongkos kirim"
        ),
        "qqk211" to listOf(
            "fixed cost", "fixed costs", "fixed expenses", "fixed kharcha", "fixed kharche", "فکسڈ کاسٹ", "مقررہ خرچہ", "مقررہ خرچے", "फिक्स्ड कॉस्ट", "स्थायी खर्च", "فڪسڊ ڪاسٽ", "مقرر خرچ", "التكلفة الثابتة", "التكاليف الثابتة", "هزینه ثابت", "هزینه‌های ثابت", "স্থায়ী খরচ", "ফিক্সড কস্ট", "biaya tetap"
        ),
        "qqk212" to listOf(
            "variable cost", "variable costs", "variable expenses", "variable kharcha", "variable kharche", "ویری ایبل کاسٹ", "متغیر لاگت", "متغیر خرچہ", "वेरिएबल कॉस्ट", "परिवर्ती लागत", "ويريبل ڪاسٽ", "متغير لاڳت", "التكلفة المتغيرة", "التكاليف المتغيرة", "هزینه متغیر", "هزینه‌های متغیر", "পরিবর্তনশীল খরচ", "ভ্যারিয়েবল কস্ট", "biaya variabel"
        ),
        "qqk213" to listOf(
            "break even sales", "break even amount", "break even in rupees", "breakeven sales", "break even rupaye mein", "بریک ایون سیلز", "بریک ایون رقم", "ब्रेक ईवन सेल्स", "ब्रेक ईवन रकम", "بريڪ ايون سيلز", "بريڪ ايون رقم", "مبيعات التعادل", "مبلغ التعادل", "فروش سر به سر", "مبلغ سر به سر", "ব্রেক ইভেন বিক্রি", "ব্রেক ইভেন অঙ্ক", "penjualan impas", "jumlah titik impas"
        ),
        "qqk214" to listOf(
            "trade discount", "supplier discount", "supplier's discount", "supplier ka discount", "ٹریڈ ڈسکاؤنٹ", "سپلائر کا ڈسکاؤنٹ", "ट्रेड डिस्काउंट", "सप्लायर का डिस्काउंट", "ٽريڊ ڊسڪائونٽ", "سپلائر جو ڊسڪائونٽ", "خصم تجاري", "خصم المورد", "تخفیف تجاری", "تخفیف تأمین‌کننده", "ট্রেড ডিসকাউন্ট", "সরবরাহকারীর ডিসকাউন্ট", "diskon dagang", "diskon pemasok"
        ),
        "qqk216" to listOf(
            "selling price from margin", "price from cost and margin", "wanted margin", "price from margin", "margin se sale price", "cost aur margin se qeemat", "margin se qeemat", "مارجن سے قیمت فروخت", "لاگت اور مارجن سے قیمت", "मार्जिन से बिक्री मूल्य", "लागत और मार्जिन से दाम", "مارجن مان وڪري جي قيمت", "سعر البيع من الهامش", "قیمت فروش از حاشیه سود", "মার্জিন থেকে বিক্রয়মূল্য", "harga jual dari margin"
        ),
        "qqk217" to listOf(
            "net sales", "نیٹ سیلز", "خالص فروخت", "नेट सेल्स", "शुद्ध बिक्री", "نيٽ سيلز", "خالص وڪرو", "صافي المبيعات", "فروش خالص", "নিট বিক্রি", "নিট সেলস", "penjualan bersih"
        ),
        "qqk218" to listOf(
            "rounding a bill", "round the total", "bill rounding", "rounding the total", "rounding the bill", "bill round off", "total round off", "bill ka total round", "بل راؤنڈ آف", "بل کا ٹوٹل راؤنڈ", "बिल राउंड ऑफ़", "बिल का टोटल राउंड", "بل راؤنڊ آف", "تقريب الفاتورة", "تقريب مجموع الفاتورة", "گرد کردن صورتحساب", "বিল রাউন্ড অফ", "pembulatan tagihan"
        ),
        "qqk304" to listOf(
            "working capital", "chalta capital", "ورکنگ کیپٹل", "वर्किंग कैपिटल", "ورڪنگ ڪيپيٽل", "رأس المال العامل", "سرمایه در گردش", "ওয়ার্কিং ক্যাপিটাল", "চলতি মূলধন", "modal kerja"
        ),
        "qqk305" to listOf(
            "liquidity", "quick money", "fori paisa", "لیکوئیڈیٹی", "فوری پیسہ", "लिक्विडिटी", "फ़ौरी पैसा", "ليڪوئيڊيٽي", "السيولة السريعة", "النقد السريع", "نقدشوندگی", "লিকুইডিটি", "দ্রুত টাকা", "likuiditas"
        ),
        "qqk306" to listOf(
            "cash flow", "cashflow", "naqdi ka bahao", "کیش فلو", "نقدی کا بہاؤ", "कैश फ्लो", "नकदी प्रवाह", "ڪيش فلو", "التدفق النقدي", "جریان نقدی", "جریان وجه نقد", "ক্যাশ ফ্লো", "নগদ প্রবাহ", "arus kas"
        ),
        "qqk307" to listOf(
            "cash flow plan", "cash flow forecast", "cash plan", "cash flow planning", "کیش فلو پلان", "کیش پلان", "कैश फ्लो प्लान", "कैश प्लान", "ڪيش فلو پلان", "خطة التدفق النقدي", "توقع التدفق النقدي", "برنامه جریان نقدی", "پیش‌بینی جریان نقدی", "ক্যাশ ফ্লো প্ল্যান", "নগদ প্রবাহের পরিকল্পনা", "rencana arus kas", "proyeksi arus kas"
        ),
        "qqk308" to listOf(
            "average collection period", "collection period", "days sales outstanding", "dso", "wusooli ke din", "ایوریج کلیکشن پیریڈ", "کلیکشن پیریڈ", "وصولی کے دن", "औसत वसूली अवधि", "कलेक्शन पीरियड", "वसूली के दिन", "ڪليڪشن پيريڊ", "وصولي جا ڏينهن", "متوسط فترة التحصيل", "فترة التحصيل", "دوره وصول مطالبات", "میانگین دوره وصول", "গড় আদায়ের সময়", "কালেকশন পিরিয়ড", "periode penagihan rata rata", "periode penagihan"
        ),
        "qqk309" to listOf(
            "average days payable", "days payable", "days payable outstanding", "dpo", "supplier ko ada karne ke din", "ایوریج ڈیز پے ایبل", "ڈیز پے ایبل", "سپلائر کو ادائیگی کے دن", "एवरेज डेज़ पेएबल", "डेज़ पेएबल", "सप्लायर को चुकाने के दिन", "ڊيز پي ايبل", "سپلائر کي ادائيگي جا ڏينهن", "متوسط فترة السداد", "أيام السداد للموردين", "دوره پرداخت بدهی", "میانگین دوره پرداخت", "গড় পরিশোধের দিন", "ডেজ পেয়েবল", "rata rata hari pembayaran utang", "hari pembayaran utang"
        ),
        "qqk310" to listOf(
            "supplier payment terms", "payment terms", "net thirty", "supplier ki payment terms", "پیمنٹ ٹرمز", "سپلائر کی پیمنٹ ٹرمز", "पेमेंट टर्म्स", "सप्लायर की पेमेंट टर्म्स", "پيمينٽ ٽرمز", "شروط الدفع", "شروط الدفع للمورد", "شرایط پرداخت", "شرایط پرداخت تأمین‌کننده", "পেমেন্ট টার্মস", "পেমেন্টের শর্ত", "syarat pembayaran", "syarat pembayaran pemasok"
        ),
        "qqk311" to listOf(
            "seasonal cash planning", "seasonal cash", "cash for the season", "season ka cash plan", "موسمی کیش پلاننگ", "موسم کا کیش پلان", "सीज़नल कैश प्लानिंग", "सीज़न का कैश प्लान", "موسمي ڪيش پلاننگ", "تخطيط النقد الموسمي", "برنامه‌ریزی نقدی فصلی", "মৌসুমি নগদ পরিকল্পনা", "perencanaan kas musiman"
        ),
        "qqk312" to listOf(
            "setting money aside", "money set aside", "put money aside", "setting aside money", "paise alag rakhna", "paise side par rakhna", "پیسے الگ رکھنا", "رقم الگ رکھنا", "पैसे अलग रखना", "रकम अलग रखना", "پئسا الڳ رکڻ", "تخصيص مبلغ جانبا", "ادخار المال للفواتير", "کنار گذاشتن پول", "টাকা আলাদা করে রাখা", "menyisihkan uang"
        ),
        "qqk313" to listOf(
            "capital spending", "capital expenditure", "capex", "running costs", "running cost", "capital kharcha", "chalte kharche", "کیپٹل اخراجات", "کیپٹل خرچہ", "چلتے خرچے", "कैपिटल खर्च", "कैपिटल स्पेंडिंग", "चलते खर्चे", "ڪيپيٽل خرچ", "هلندڙ خرچ", "الإنفاق الرأسمالي", "المصاريف الجارية", "هزینه سرمایه‌ای", "هزینه‌های جاری", "মূলধনী খরচ", "চলতি খরচ", "belanja modal", "biaya operasional"
        ),
        "qqk405" to listOf(
            "stock turnover", "inventory turnover", "اسٹاک ٹرن اوور", "سٹاک ٹرن اوور", "स्टॉक टर्नओवर", "اسٽاڪ ٽرن اوور", "معدل دوران المخزون", "دوران المخزون", "گردش موجودی", "স্টক টার্নওভার", "perputaran stok", "perputaran persediaan"
        ),
        "qqk406" to listOf(
            "safety stock", "buffer stock", "cushion stock", "سیفٹی اسٹاک", "بفر اسٹاک", "सेफ्टी स्टॉक", "बफ़र स्टॉक", "سيفٽي اسٽاڪ", "مخزون الأمان", "مخزون احتياطي", "موجودی احتیاطی", "موجودی اطمینان", "সেফটি স্টক", "বাফার স্টক", "stok pengaman", "stok penyangga"
        ),
        "qqk407" to listOf(
            "cycle counting", "cycle count", "count a few items often", "rotating stock count", "thoda thoda stock ginna", "سائیکل کاؤنٹنگ", "تھوڑا تھوڑا اسٹاک گننا", "साइकिल काउंटिंग", "थोड़ा थोड़ा स्टॉक गिनना", "سائيڪل ڪائونٽنگ", "الجرد الدوري", "الجرد الدوري المتناوب", "شمارش چرخشی", "شمارش دوره‌ای موجودی", "সাইকেল কাউন্টিং", "penghitungan siklus"
        ),
        "qqk408" to listOf(
            "shrinkage", "stock shrinkage", "inventory shrinkage", "شرنکیج", "اسٹاک شرنکیج", "श्रिंकेज", "स्टॉक श्रिंकेज", "شرنڪيج", "نقص المخزون", "الفاقد في المخزون", "کسری موجودی", "শ্রিঙ্কেজ", "স্টক শ্রিঙ্কেজ", "penyusutan stok", "selisih stok"
        ),
        "qqk409" to listOf(
            "fifo and average cost", "average cost", "average cost method", "fifo cost and average cost", "fifo aur average cost", "فیفو اور ایوریج کاسٹ", "ایوریج کاسٹ", "फीफो और एवरेज कॉस्ट", "एवरेज कॉस्ट", "ايوريج ڪاسٽ", "التكلفة المتوسطة", "طريقة التكلفة المتوسطة", "بهای میانگین", "روش بهای میانگین", "গড় খরচ", "এভারেজ কস্ট", "biaya rata rata", "metode biaya rata rata"
        ),
        "qqk410" to listOf(
            "abc analysis", "abc grouping", "abc classification", "abc inventory", "اے بی سی تجزیہ", "اے بی سی گروپنگ", "एबीसी विश्लेषण", "एबीसी ग्रुपिंग", "اي بي سي تجزيو", "تحليل أ ب ج", "تحليل ايه بي سي", "تحلیل ای بی سی", "دسته‌بندی ای بی سی", "এবিসি বিশ্লেষণ", "এবিসি গ্রুপিং", "analisis abc", "pengelompokan abc"
        ),
        "qqk411" to listOf(
            "carrying cost", "holding cost", "cost of holding stock", "stock holding cost", "stock rakhne ki cost", "کیرنگ کاسٹ", "ہولڈنگ کاسٹ", "اسٹاک رکھنے کی لاگت", "कैरिंग कॉस्ट", "होल्डिंग कॉस्ट", "स्टॉक रखने की लागत", "ڪيرنگ ڪاسٽ", "اسٽاڪ رکڻ جي لاڳت", "تكلفة الاحتفاظ بالمخزون", "تكلفة التخزين", "هزینه نگهداری موجودی", "ক্যারিং কস্ট", "স্টক রাখার খরচ", "biaya penyimpanan stok", "biaya penyimpanan"
        ),
        "qqk412" to listOf(
            "seasonal stock", "season stock", "stock for the season", "season ka stock", "سیزنل اسٹاک", "سیزن کا اسٹاک", "सीज़नल स्टॉक", "सीज़न का स्टॉक", "سيزنل اسٽاڪ", "سيزن جو اسٽاڪ", "المخزون الموسمي", "موجودی فصلی", "মৌসুমি স্টক", "stok musiman"
        ),
        "qqk413" to listOf(
            "near expiry", "near expiry stock", "expired stock", "expiring stock", "near expiry goods", "expiry ke qareeb maal", "expired maal", "نیئر ایکسپائری", "ایکسپائری کے قریب مال", "ایکسپائر شدہ مال", "नियर एक्सपायरी", "एक्सपायरी के क़रीब माल", "نيئر ايڪسپائري", "ايڪسپائري جي ويجهو مال", "بضاعة قريبة الانتهاء", "بضاعة منتهية الصلاحية", "کالای نزدیک به انقضا", "کالای منقضی", "মেয়াদ শেষের কাছাকাছি মাল", "মেয়াদোত্তীর্ণ মাল", "barang mendekati kedaluwarsa", "barang kedaluwarsa"
        ),
        "qqk507" to listOf(
            "advance from a customer", "customer advance", "advance payment", "advance from customer", "customer ka advance", "gahak ka advance", "گاہک کا ایڈوانس", "ایڈوانس ادائیگی", "ग्राहक का एडवांस", "एडवांस पेमेंट", "گراهڪ جو ايڊوانس", "ايڊوانس ادائيگي", "دفعة مقدمة من الزبون", "عربون الزبون", "پیش‌پرداخت مشتری", "پیش‌پرداخت", "গ্রাহকের অগ্রিম", "অগ্রিম পেমেন্ট", "uang muka pelanggan", "uang muka"
        ),
        "qqk508" to listOf(
            "part payment", "partial payment", "paying part of a due", "adhi adaigi", "aadhi adaigi", "پارٹ پیمنٹ", "جزوی ادائیگی", "آدھی ادائیگی", "पार्ट पेमेंट", "आंशिक भुगतान", "پارٽ پيمينٽ", "جزوي ادائيگي", "دفعة جزئية", "سداد جزئي", "پرداخت جزئی", "আংশিক পরিশোধ", "পার্ট পেমেন্ট", "pembayaran sebagian", "cicilan sebagian"
        ),
        "qqk509" to listOf(
            "credit terms in writing", "written credit terms", "credit terms", "terms of credit", "udhaar ki shartein", "credit ki shartein", "likhit credit terms", "ادھار کی شرائط", "ادھار کی شرطیں", "کریڈٹ ٹرمز", "उधार की शर्तें", "क्रेडिट टर्म्स", "اڌار جون شرطون", "ڪريڊٽ ٽرمز", "شروط الائتمان", "شروط البيع بالأجل", "شرایط اعتبار", "شرایط فروش نسیه", "বাকির শর্ত", "ক্রেডিট টার্মস", "syarat kredit", "syarat penjualan kredit"
        ),
        "qqk510" to listOf(
            "post dated cheque", "postdated cheque", "post dated check", "pdc", "agli tareekh ka cheque", "پوسٹ ڈیٹڈ چیک", "آگے کی تاریخ کا چیک", "پی ڈی سی", "पोस्ट डेटेड चेक", "आगे की तारीख़ का चेक", "پوسٽ ڊيٽيڊ چيڪ", "اڳتي جي تاريخ جو چيڪ", "شيك مؤجل", "شيك بتاريخ لاحقة", "چک پس‌تاریخ", "چک مدت‌دار", "পোস্ট ডেটেড চেক", "পরের তারিখের চেক", "cek mundur", "cek bertanggal mundur"
        ),
        "qqk511" to listOf(
            "bounced cheque", "dishonoured cheque", "dishonored cheque", "cheque bounce", "bounced check", "cheque wapas", "باؤنس چیک", "چیک باؤنس", "چیک ڈس آنر", "ڈس آنر چیک", "बाउंस चेक", "चेक बाउंस", "باؤنس چيڪ", "چيڪ باؤنس", "شيك مرتجع", "شيك مرفوض", "چک برگشتی", "چک برگشت‌خورده", "বাউন্স চেক", "চেক বাউন্স", "cek kosong", "cek ditolak"
        ),
        "qqk604" to listOf(
            "ntn", "national tax number", "این ٹی این", "نیشنل ٹیکس نمبر", "एनटीएन", "नेशनल टैक्स नंबर", "اين ٽي اين", "نيشنل ٽيڪس نمبر", "الرقم الضريبي الوطني", "شماره ملی مالیاتی", "এনটিএন", "ন্যাশনাল ট্যাক্স নম্বর", "nomor pajak nasional"
        ),
        "qqk605" to listOf(
            "strn", "sales tax registration number", "ایس ٹی آر این", "سیلز ٹیکس رجسٹریشن نمبر", "एसटीआरएन", "सेल्स टैक्स रजिस्ट्रेशन नंबर", "ايس ٽي آر اين", "سيلز ٽيڪس رجسٽريشن نمبر", "رقم تسجيل ضريبة المبيعات", "شماره ثبت مالیات بر فروش", "এসটিআরএন", "সেলস ট্যাক্স নিবন্ধন নম্বর", "nomor pendaftaran pajak penjualan"
        ),
        "qqk606" to listOf(
            "sales tax registration", "who must register for sales tax", "register for sales tax", "sales tax register", "sales tax ke liye register", "سیلز ٹیکس رجسٹریشن", "سیلز ٹیکس کے لیے رجسٹر", "सेल्स टैक्स रजिस्ट्रेशन", "सेल्स टैक्स के लिए रजिस्टर", "سيلز ٽيڪس رجسٽريشن", "التسجيل في ضريبة المبيعات", "ثبت‌نام مالیات بر فروش", "সেলস ট্যাক্স নিবন্ধন", "pendaftaran pajak penjualan"
        ),
        "qqk607" to listOf(
            "tax invoice", "ٹیکس انوائس", "टैक्स इनवॉइस", "ٽيڪس انوائس", "فاتورة ضريبية", "صورتحساب مالیاتی", "فاکتور مالیاتی", "ট্যাক্স ইনভয়েস", "faktur pajak"
        ),
        "qqk608" to listOf(
            "credit note and debit note", "credit note", "debit note", "credit note aur debit note", "کریڈٹ نوٹ", "ڈیبٹ نوٹ", "क्रेडिट नोट", "डेबिट नोट", "ڪريڊٽ نوٽ", "ڊيبٽ نوٽ", "إشعار دائن", "إشعار مدين", "یادداشت بستانکار", "یادداشت بدهکار", "ক্রেডিট নোট", "ডেবিট নোট", "nota kredit", "nota debit"
        ),
        "qqk609" to listOf(
            "keeping tax records", "tax records", "tax record keeping", "tax ka record", "tax record rakhna", "ٹیکس ریکارڈ", "ٹیکس کا ریکارڈ", "टैक्स रिकॉर्ड", "टैक्स का रिकॉर्ड", "ٽيڪس رڪارڊ", "حفظ السجلات الضريبية", "السجلات الضريبية", "نگهداری سوابق مالیاتی", "سوابق مالیاتی", "ট্যাক্স রেকর্ড", "arsip pajak", "catatan pajak"
        ),
        "qqk610" to listOf(
            "sales tax return", "tax return", "tax period", "monthly sales tax return", "سیلز ٹیکس ریٹرن", "ٹیکس ریٹرن", "ٹیکس مدت", "सेल्स टैक्स रिटर्न", "टैक्स रिटर्न", "टैक्स अवधि", "سيلز ٽيڪس ريٽرن", "ٽيڪس ريٽرن", "إقرار ضريبة المبيعات", "الإقرار الضريبي", "اظهارنامه مالیات بر فروش", "اظهارنامه مالیاتی", "সেলস ট্যাক্স রিটার্ন", "ট্যাক্স রিটার্ন", "laporan pajak penjualan", "masa pajak"
        ),
        "qqk611" to listOf(
            "tier one retailer", "fbr linked till", "fbr pos", "fbr invoice number", "fbr se linked till", "ٹیر ون ریٹیلر", "ایف بی آر پی او ایس", "टियर वन रिटेलर", "एफ़बीआर पीओएस", "ٽيئر ون ريٽيلر", "تاجر تجزئة من الفئة الأولى", "خرده‌فروش رده یک", "টিয়ার ওয়ান খুচরা বিক্রেতা", "pengecer tingkat satu"
        ),
        "qqk612" to listOf(
            "active taxpayer list", "atl", "filer list", "tax filer", "filer", "ایکٹو ٹیکس پیئر لسٹ", "اے ٹی ایل", "فائلر لسٹ", "فائلر", "एक्टिव टैक्सपेयर लिस्ट", "एटीएल", "फ़ाइलर लिस्ट", "फ़ाइलर", "ايڪٽو ٽيڪس پيئر لسٽ", "قائمة دافعي الضرائب النشطين", "فهرست مالیات‌دهندگان فعال", "সক্রিয় করদাতা তালিকা", "ফাইলার", "daftar wajib pajak aktif"
        ),
        "qqk613" to listOf(
            "sales tax without registration", "unregistered sales tax", "sales tax on unregistered bill", "bina registration sales tax", "unregistered dukaan ka sales tax", "بغیر رجسٹریشن سیلز ٹیکس", "غیر رجسٹرڈ سیلز ٹیکس", "बिना रजिस्ट्रेशन सेल्स टैक्स", "अनरजिस्टर्ड सेल्स टैक्स", "بغير رجسٽريشن سيلز ٽيڪس", "ضريبة المبيعات بدون تسجيل", "مالیات بر فروش بدون ثبت‌نام", "নিবন্ধন ছাড়া সেলস ট্যাক্স", "pajak penjualan tanpa pendaftaran"
        ),
        "qqk804" to listOf(
            "invoice and receipt", "invoice vs receipt", "invoice receipt", "invoice aur receipt", "invoice aur rasid", "انوائس اور رسید", "انوائس اور ریسیٹ", "इनवॉइस और रसीद", "इनवॉइस और रिसीट", "انوائس ۽ رسيد", "الفاتورة والإيصال", "الفاتورة والايصال", "صورتحساب و رسید", "فاکتور و رسید", "ইনভয়েস ও রসিদ", "faktur dan kuitansi"
        ),
        "qqk805" to listOf(
            "quotation", "quote", "price quote", "written quote", "کوٹیشن", "قیمت کا کوٹ", "कोटेशन", "भाव का कोट", "ڪوٽيشن", "عرض سعر", "عرض الأسعار", "پیش‌فاکتور", "استعلام قیمت", "কোটেশন", "দামের প্রস্তাব", "penawaran harga", "surat penawaran"
        ),
        "qqk806" to listOf(
            "checking a delivery", "check a delivery", "delivery check", "goods receiving check", "delivery check karna", "ڈیلیوری چیک", "ڈیلیوری کی جانچ", "डिलीवरी चेक", "डिलीवरी की जाँच", "ڊليوري چيڪ", "فحص التسليم", "فحص الشحنة", "بررسی تحویل کالا", "بررسی محموله", "ডেলিভারি যাচাই", "pemeriksaan pengiriman"
        ),
        "qqk807" to listOf(
            "faulty goods", "defective goods", "change of mind", "return policy", "refund policy", "kharab maal ki wapsi", "خراب مال کی واپسی", "ریٹرن پالیسی", "ریفنڈ پالیسی", "ख़राब माल की वापसी", "रिटर्न पॉलिसी", "रिफ़ंड पॉलिसी", "ريٽرن پاليسي", "خراب مال جي واپسي", "بضاعة معيبة", "سياسة الإرجاع", "کالای معیوب", "سیاست مرجوعی", "ত্রুটিপূর্ণ মাল", "রিটার্ন পলিসি", "barang cacat", "kebijakan pengembalian"
        ),
        "qqk808" to listOf(
            "loyalty points", "loyalty point", "reward points", "points cost", "لائلٹی پوائنٹس", "ریوارڈ پوائنٹس", "लॉयल्टी पॉइंट्स", "रिवॉर्ड पॉइंट्स", "لائلٽي پوائنٽس", "ريوارڊ پوائنٽس", "نقاط الولاء", "نقاط المكافآت", "امتیاز وفاداری", "امتیازهای پاداش", "লয়্যালটি পয়েন্ট", "রিওয়ার্ড পয়েন্ট", "poin loyalitas", "poin hadiah"
        ),
        "qqk809" to listOf(
            "barcode", "bar code", "gtin", "product code", "بار کوڈ", "بارکوڈ", "پروڈکٹ کوڈ", "बारकोड", "बार कोड", "प्रोडक्ट कोड", "بار ڪوڊ", "بارڪوڊ", "پراڊڪٽ ڪوڊ", "الباركود", "باركود", "رمز المنتج", "بارکد", "کد کالا", "বারকোড", "পণ্য কোড", "kode produk"
        )
    )
}
