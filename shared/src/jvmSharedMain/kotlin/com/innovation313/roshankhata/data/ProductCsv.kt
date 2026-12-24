package com.innovation313.roshankhata.data

/**
 * The products list as a spreadsheet (POS Phase 2, 21 Oct 2026): out to
 * Excel to fix five hundred prices at once, and back in. The columns are
 * fixed. Since 21 Oct 2026 (the nine-language review) each is named in the
 * app's language with its English name beside it - "नाम (name)" - so the
 * owner reads his own words and a file written on a Hindi phone still comes
 * back the same on an English laptop. Import also knows the column names a
 * shop types itself in any of the nine languages.
 *
 * Importing never deletes: a row whose name matches a product (by
 * [ProductName.key]) updates the fields the row fills in and leaves blank
 * cells alone; a new name becomes a new product. The owner sees the counts
 * before anything is written ([Plan]).
 */
object ProductCsv {

    val HEADERS = listOf("name", "category", "company", "unit", "sale price", "credit price", "cost price", "barcode", "low stock", "type",
        // The trades' tools (schema 47), after the ten older versions know: they read those and pass over these.
        "wholesale price", "dealer price", "warranty months", "service")

    /** The column names in the app's language, each with its English name beside it. */
    fun headers(words: com.innovation313.roshankhata.words.Words): List<String> {
        val own = listOf(
            com.innovation313.roshankhata.words.W.csv_col_name, com.innovation313.roshankhata.words.W.csv_col_category,
            com.innovation313.roshankhata.words.W.csv_col_company, com.innovation313.roshankhata.words.W.csv_col_unit,
            com.innovation313.roshankhata.words.W.csv_col_sale, com.innovation313.roshankhata.words.W.csv_col_credit,
            com.innovation313.roshankhata.words.W.csv_col_cost, com.innovation313.roshankhata.words.W.csv_col_barcode,
            com.innovation313.roshankhata.words.W.csv_col_low, com.innovation313.roshankhata.words.W.csv_col_type,
            com.innovation313.roshankhata.words.W.price_wholesale, com.innovation313.roshankhata.words.W.price_dealer,
            com.innovation313.roshankhata.words.W.warranty_months, com.innovation313.roshankhata.words.W.tool_services
        ).map { words.text(it) }
        return HEADERS.zip(own) { english, local ->
            if (local.isBlank() || local.trim().equals(english, ignoreCase = true)) english else "$local ($english)"
        }
    }

    fun text(products: List<Product>, headers: List<String> = HEADERS): String {
        require(headers.size == HEADERS.size)
        val sb = StringBuilder()
        sb.append('﻿')
        row(sb, headers)
        NameOrder.sortedBy(products) { it.name }.forEach { p ->
            row(
                sb,
                listOf(
                    p.name, p.category.orEmpty(), p.company.orEmpty(), p.defaultUnit.orEmpty(),
                    p.salePrice?.let(LedgerCsv::plain).orEmpty(), p.creditPrice?.let(LedgerCsv::plain).orEmpty(),
                    p.costPrice?.let(LedgerCsv::plain).orEmpty(), p.barcode?.let(::asText).orEmpty(),
                    p.lowStockLevel?.let(com.innovation313.roshankhata.ui.Format::plain).orEmpty(), p.productType.orEmpty(),
                    p.wholesalePrice?.let(LedgerCsv::plain).orEmpty(), p.dealerPrice?.let(LedgerCsv::plain).orEmpty(),
                    p.warrantyMonths?.toString().orEmpty(), if (p.isService) "yes" else ""
                )
            )
        }
        return sb.toString()
    }

    // Quoted, and a name or note Excel would run as a formula made text (CsvCell, R153); asText's
    // ="<digits>" barcode passes as it is.
    private fun row(sb: StringBuilder, cells: List<String>) = CsvCell.appendRow(sb, cells)

    /** One row as read: every field optional but the name. */
    data class Row(
        val name: String,
        val category: String? = null,
        val company: String? = null,
        val unit: String? = null,
        val salePrice: Double? = null,
        val creditPrice: Double? = null,
        val costPrice: Double? = null,
        val barcode: String? = null,
        val lowStock: Double? = null,
        val type: String? = null,
        /** A nought takes the price or the warranty off, as an empty box on the form does. */
        val wholesalePrice: Double? = null,
        val dealerPrice: Double? = null,
        val warrantyMonths: Int? = null,
        val service: Boolean? = null
    )

    /**
     * What a file holds and where it was read (H2-13, 22 Dec 2026): [nameFrom] and [priceFrom], the headings of the
     * name's and the sale price's columns (null without a heading row), and how many figures were [unreadable], a price
     * below zero among them; [why] when the file is no list at all or no column of it is a name.
     */
    data class Read(
        val rows: List<Row>,
        val nameFrom: String? = null,
        val priceFrom: String? = null,
        val unreadable: Int = 0,
        val why: CsvImport.Why? = null
    )

    /** A picked file read whole: its kind first ([CsvImport.kindOf]), then its rows. */
    fun read(bytes: ByteArray): Read = CsvImport.kindOf(bytes)?.let { Read(emptyList(), why = it) } ?: read(CsvImport.decode(bytes))

    /** The rows alone; [read] also says where they were read, and why there are none. */
    fun parse(text: String): List<Row> = read(text).rows

    /**
     * Reads a file this wrote, or any sheet whose header names its columns in
     * English (name / product / item, price / rate, barcode / code, cost,
     * unit, company / brand, category). A file with no header is read as
     * name, price, barcode. Rows without a name are dropped.
     */
    fun read(text: String): Read {
        val table = CsvImport.cells(text.removePrefix("\uFEFF")).filter { r -> r.any { it.isNotBlank() } }
        if (table.isEmpty()) return Read(emptyList())
        val dots = CsvImport.dotGroups(text)
        fun heads(r: List<String>) = r.map { it.trim().lowercase() }
        fun kinds(h: String) = HEADER_WORDS.keys.filter { it !in TOOLS && fits(it, h) }
        // A heading may hold a digit ("Price 1"); a row with a figure under no known word is a product's.
        fun isHead(r: List<String>, atLeast: Int) = heads(r).let { h ->
            h.none { kinds(it).isEmpty() && CsvImport.amount(it, dots) != null } && h.flatMap(::kinds).distinct().size >= atLeast &&
                h.count { CsvImport.amount(it, dots) != null } * 2 <= h.size
        }
        val headAt = table.take(10).indexOfFirst { isHead(it, 2) }.takeIf { it >= 0 } ?: 0.takeIf { isHead(table[0], 1) }
        val shown = headAt?.let { at -> table[at].map { it.trim() } }.orEmpty()
        val first = heads(shown)
        fun tierHead(h: String) = fits("wholesale", h) || fits("dealer", h)
        val found = HEADER_WORDS.keys.associateWith { key ->
            if (headAt == null) DEFAULT_COLS[key]
            // "Item Name" over "Item": a heading with a word for "name" is the name's before any other.
            else first.indices.filter { fits(key, first[it]) }.let { at ->
                when (key) {
                    "name" -> at.firstOrNull { i -> NAME_ITSELF.any { it in first[i] } } ?: at.firstOrNull()
                    // "Wholesale price" before "Sale price": the shop's own price is the one that is no other list's.
                    "sale" -> at.firstOrNull { !tierHead(first[it]) } ?: at.firstOrNull()
                    else -> at.firstOrNull()
                }
            }
        }
        // A sheet whose only price is a wholesale one gives the sale price, as it always did.
        val cols = found.mapValues { (key, at) -> at?.takeUnless { key in TOOLS && at == found["sale"] } }
        if (cols["name"] == null) return Read(emptyList(), why = CsvImport.Why.UNCLEAR_COLUMNS)
        fun cell(r: List<String>, key: String): String? = cols[key]?.let { r.getOrNull(it)?.trim()?.ifEmpty { null } }
        var unread = 0
        fun figure(r: List<String>, key: String): Double? {
            val c = cell(r, key) ?: return null
            return CsvImport.amount(c, dots)?.takeIf { it >= 0.0 } ?: null.also { unread++ }
        }
        val rows = table.drop(headAt?.plus(1) ?: 0).mapNotNull { r ->
            val name = cell(r, "name") ?: return@mapNotNull null
            Row(
                name = name, category = cell(r, "category"), company = cell(r, "company"), unit = cell(r, "unit"),
                salePrice = figure(r, "sale"), creditPrice = figure(r, "credit"), costPrice = figure(r, "cost"),
                barcode = cell(r, "barcode")?.let(::barcodeOf), lowStock = figure(r, "low"), type = cell(r, "type"),
                wholesalePrice = figure(r, "wholesale"), dealerPrice = figure(r, "dealer"),
                warrantyMonths = // Bare months only: "1 year" read as a figure was one month.
                    cell(r, "warranty")?.let { w -> Digits.toLatin(w).removeSuffix(".0").toIntOrNull()?.takeIf { it in 0..600 } ?: null.also { unread++ } },
                service = cell(r, "service")?.lowercase()?.let { if (it in YES) true else if (it in NO) false else null.also { unread++ } }
            )
        }
        return Read(rows, cols["name"]?.let(shown::getOrNull), cols["sale"]?.let(shown::getOrNull), unread)
    }

    private fun fits(key: String, head: String): Boolean =
        head.isNotEmpty() && HEADER_WORDS.getValue(key).any { it in head } && EXCLUDE[key].orEmpty().none { it in head } &&
            !(key == "name" && NOT_NAME.containsMatchIn(head))

    private val NAME_ITSELF = listOf("name", "naam", "nama", "نام", "نالو", "اسم", "नाम", "নাম")
    /** "Item Code", "Product ID", "Item Category": about the product, not what it is called (H2-13). */
    private val NOT_NAME = Regex("\\b(id|code|no|number|sku|ean|barcode|category|type|group|price|rate|cost|unit|qty|quantity|kode)\\b")

    /**
     * What a column may be called, in English and in each of the app's other
     * eight languages (21 Oct 2026): the words a shop types at the top of its
     * own sheet, and the names [headers] writes. Matched as parts of a cell.
     */
    private val HEADER_WORDS = linkedMapOf(
        "name" to listOf("name", "product", "item", "naam", "نام", "نالو", "اسم", "नाम", "নাম", "nama"),
        "category" to listOf("category", "کیٹیگری", "زمرہ", "ڪيٽيگري", "فئة", "تصنيف", "دسته", "श्रेणी", "বিভাগ", "kategori"),
        "company" to listOf("company", "brand", "manufacturer", "کمپنی", "ڪمپني", "شركة", "شرکت", "कंपनी", "কোম্পানি", "merek", "perusahaan"),
        "unit" to listOf("unit", "یونٹ", "اکائی", "يونٽ", "وحدة", "واحد", "इकाई", "यूनिट", "একক", "satuan"),
        "sale" to listOf("sale price", "price", "rate", "mrp", "qeemat", "قیمت", "قيمت", "ریٹ", "سعر", "मूल्य", "कीमत", "दाम", "रेट", "মূল্য", "দাম", "harga"),
        "credit" to listOf("credit price", "udhar", "credit", "ادھار", "اڌار", "آجل", "نسیه", "उधार", "বাকি", "kredit"),
        "cost" to listOf("cost", "purchase", "laagat", "لاگت", "خرید", "لاڳت", "تكلفة", "شراء", "هزینه", "लागत", "खरीद", "কেনা", "খরচ", "modal", "beli"),
        "barcode" to listOf("barcode", "code", "ean", "sku", "بارکوڈ", "بارڪوڊ", "باركود", "بارکد", "बारकोड", "বারকোড", "kode"),
        "low" to listOf("low stock", "min", "reorder", "کم اسٹاک", "گهٽ", "الحد الأدنى", "حداقل", "न्यूनतम", "সর্বনিম্ন"),
        "type" to listOf("type", "qisam", "قسم", "نوع", "النوع", "प्रकार", "ধরন", "jenis", "tipe"),
        "wholesale" to listOf("wholesale", "ہول سیل", "تھوک", "هول سيل", "थोक", "الجملة", "عمده", "পাইকারি", "grosir"),
        "dealer" to listOf("dealer price", "dealer rate", "ڈیلر ریٹ", "ڈیلر قیمت", "ڊيلر اگهه", "डीलर रेट"),
        "warranty" to listOf("warranty", "وارنٹی", "وارنٽي", "वारंटी", "ওয়ারেন্টি", "garansi", "الضمان", "گارانتی"),
        "service" to listOf("(service)", "is service")
    )
    /** The columns of schema 47: never what tells a heading from a product's row. */
    private val TOOLS = setOf("wholesale", "dealer", "warranty", "service")
    private val YES = setOf("yes", "y", "1", "true", "haan", "han", "ہاں", "ها", "हाँ", "हां", "نعم", "بله", "হ্যাঁ", "ya")
    private val NO = setOf("no", "n", "0", "false", "nahi", "نہیں", "نه", "नहीं", "لا", "خیر", "না", "tidak")
    private val EXCLUDE = mapOf(
        // A price column that is the credit or the purchase price, in any of the languages.
        "sale" to listOf("cost", "credit", "purchase", "udhar", "laagat", "ادھار", "اڌار", "آجل", "نسیه", "لاگت", "خرید", "لاڳت",
            "تكلفة", "شراء", "उधार", "लागत", "खरीद", "বাকি", "কেনা", "খরচ", "kredit", "modal", "beli"),
        "name" to listOf("company", "brand", "کمپنی", "ڪمپني", "شركة", "شرکت", "कंपनी", "কোম্পানি", "merek", "perusahaan"),
        "unit" to listOf("price", "قیمت", "قيمت", "سعر", "मूल्य", "মূল্য", "harga")
    )
    /**
     * A barcode written so Excel keeps it as text (21 Oct 2026, the critical
     * review): a bare 13-digit code opened in Excel became 8.96E+12, and saved
     * back it WAS 8.96E+12. ="8964000000123" shows as the code and stays one. So does a short one that begins with 0,
     * whose zeros a spreadsheet drops (H2-18, 22 Dec 2026).
     */
    fun asText(code: String): String = if (code.isNotEmpty() && code.all(Char::isDigit) && (code.length > 11 || code[0] == '0')) "=\"$code\"" else code

    /** A barcode read back: Excel's ="..." undone; a code Excel already turned into 8.96E+12 is lost, so nothing. */
    fun barcodeOf(cell: String): String? {
        val t = cell.trim().removePrefix("=").trim('"').trim()
        if (t.isEmpty()) return null
        if (Regex("^\\d+(\\.\\d+)?[eE][+-]?\\d+$").matches(t)) return null
        return t
    }

    private val DEFAULT_COLS = mapOf("name" to 0, "sale" to 1, "barcode" to 2)

    /** What an import would do, for the owner to confirm; [repeats]: rows left out because their name was already in the file. */
    data class Plan(val toAdd: List<Row>, val toUpdate: List<Pair<Product, Row>>, val barcodeClashes: Int, val repeats: Int = 0)

    fun plan(rows: List<Row>, existing: List<Product>): Plan {
        val byKey = existing.filter { !it.isDeleted }.associateBy { it.nameKey }
        val codes = existing.filter { !it.isDeleted && it.barcode != null }.associateBy { it.barcode!! }
        val add = ArrayList<Row>(); val update = ArrayList<Pair<Product, Row>>(); var clashes = 0; var repeats = 0
        val seen = HashSet<String>()
        val fileCodes = HashSet<String>()
        for (r in rows) {
            val key = ProductName.key(r.name)
            if (!seen.add(key)) { repeats++; continue }
            val have = byKey[key]
            // A code another product has, in the book or higher in this file (H2-17), is not taken twice.
            r.barcode?.let { b -> val owner = codes[b]; if ((owner != null && owner.nameKey != key) || !fileCodes.add(b)) clashes++ }
            if (have == null) add += r else update += have to r
        }
        return Plan(add, update, clashes, repeats)
    }

    /** The product a row updates: filled cells replace, blank cells leave the old value. */
    fun apply(p: Product, r: Row): Product = p.copy(
        category = r.category ?: p.category, company = r.company ?: p.company,
        defaultUnit = r.unit?.let { UnitWords.canonical(it) } ?: p.defaultUnit,
        salePrice = r.salePrice ?: p.salePrice, creditPrice = r.creditPrice ?: p.creditPrice,
        costPrice = r.costPrice ?: p.costPrice, barcode = r.barcode ?: p.barcode,
        lowStockLevel = r.lowStock ?: p.lowStockLevel, productType = r.type ?: p.productType,
        wholesalePrice = if (r.wholesalePrice != null) r.wholesalePrice.takeIf { it > 0.0 } else p.wholesalePrice,
        dealerPrice = if (r.dealerPrice != null) r.dealerPrice.takeIf { it > 0.0 } else p.dealerPrice,
        warrantyMonths = if (r.warrantyMonths != null) r.warrantyMonths.takeIf { it > 0 } else p.warrantyMonths,
        isService = r.service ?: p.isService
    )

    fun newProduct(r: Row): Product = Product(
        name = r.name.trim(), nameKey = ProductName.key(r.name), normalisedName = ProductName.normalised(r.name),
        category = r.category, company = r.company, defaultUnit = r.unit?.let { UnitWords.canonical(it) },
        salePrice = r.salePrice, creditPrice = r.creditPrice, costPrice = r.costPrice, barcode = r.barcode,
        lowStockLevel = r.lowStock, productType = r.type, wholesalePrice = r.wholesalePrice?.takeIf { it > 0.0 }, dealerPrice = r.dealerPrice?.takeIf { it > 0.0 },
        warrantyMonths = r.warrantyMonths?.takeIf { it > 0 }, isService = r.service == true
    )
}

/**
 * Barcodes the shop prints itself (POS Phase 2): an EAN-13 in the
 * store-internal range (first digit 2, as supermarkets label their own
 * goods), built from the product's identity across devices (its uid), with the
 * standard check digit so any scanner accepts it.
 */
object Barcodes {
    /**
     * The shop's own code for the product [identity], the [step]th choice (23 Dec 2026, H7-10): it was built from the row's
     * number, which every device counts for itself, so two computers of one shop printed one code on two products. The same
     * product gets the same code on every device. The code begins "20": a scale's labels begin "21" or what the owner set
     * ([ScaleCode]), and must not be met by chance. Codes given before stay as they are.
     */
    fun internalEan13(identity: String, step: Int = 0): String {
        val hash = java.security.MessageDigest.getInstance("SHA-256").digest("$identity#$step".toByteArray(Charsets.UTF_8))
        val number = java.math.BigInteger(1, hash).mod(java.math.BigInteger.TEN.pow(10)).toString().padStart(10, '0')
        val body = "20$number"
        return body + checkDigit(body)
    }

    /** The EAN/UPC check digit of a 12-digit (or 7-digit) body. */
    fun checkDigit(body: String): Int {
        var sum = 0
        body.reversed().forEachIndexed { i, ch -> sum += (ch - '0') * if (i % 2 == 0) 3 else 1 }
        return (10 - sum % 10) % 10
    }

    /** True for a 13- or 8-digit code whose check digit holds. */
    fun isValidEan(code: String): Boolean =
        (code.length == 13 || code.length == 8) && code.all { it.isDigit() } &&
            checkDigit(code.dropLast(1)) == code.last() - '0'
}
