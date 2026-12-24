package com.innovation313.roshankhata.data

import kotlinx.coroutines.launch
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.annotation.WorkerThread
import java.io.File
import com.innovation313.roshankhata.ui.ImageFiles

/**
 * The owner's own details: business name, and the payment QR they hand to
 * customers.
 *
 * The QR is stored as a plain image in the app's private files directory.
 * Roshan Khata does not read, decode, or interpret it — it is simply a picture
 * the owner attaches to statements. We deliberately do not try to parse the
 * account number out of it: getting that wrong would mean money going to the
 * wrong place, and there is nothing we could do with it that the customer's
 * own wallet app does not already do better by scanning.
 */
object BusinessProfile {

    private const val PREFS = "roshan_khata_prefs"
    private const val KEY_BUSINESS_NAME = "business_name"
    private const val KEY_BUSINESS_NAME_URDU = "business_name_urdu"
    private const val KEY_BUSINESS_ADDRESS = "business_address"
    private const val KEY_BUSINESS_PHONE = "business_phone"
    private const val KEY_BUSINESS_EMAIL = "business_email"
    private const val KEY_BANK_NAME = "bank_name"
    private const val KEY_BANK_TITLE = "bank_account_title"
    private const val KEY_BANK_IBAN = "bank_iban"
    private const val KEY_BANK_JAZZCASH = "bank_jazzcash"
    private const val KEY_TERMS = "terms_and_conditions"
    private const val KEY_STRN = "strn_ntn"
    private const val KEY_CURRENCY = "currency"
    private const val KEY_TRADE = "trade"
    private const val KEY_TOOLS = "shop_tools_known"
    private const val KEY_TRADE_OTHER_NAME = "trade_other_name"
    private const val KEY_TRADE_OTHER_ITEMS = "trade_other_items"
    private const val KEY_QR_SAVED = "payment_qr_saved"
    private const val KEY_SIGNATURE_SAVED = "signature_saved"
    private const val KEY_STAMP_SAVED = "stamp_saved"
    private const val KEY_LOGO_SAVED = "logo_saved"
    private const val KEY_LOGO_DESIGN = "logo_design"
    private const val KEY_PHOTO_ON_STATEMENT = "photo_on_statement"
    private const val KEY_PAYMENT_ON_REMINDER = "payment_on_reminder"
    private const val QR_FILE = "payment_qr.png"
    private const val SIGNATURE_FILE = "signature.png"
    private const val STAMP_FILE = "stamp.png"
    private const val LOGO_FILE = "logo.png"

    /** Long edge of the stored QR. Big enough to scan, small enough to attach. */
    private const val MAX_EDGE = 1000

    private fun prefsOf(context: Context, businessId: Long): android.content.SharedPreferences =
        // Business 1 keeps reading the keys it has always written, in the
        // file it has always written them to — an update to this version
        // changes nothing for an existing shop. Only a second business gets
        // a file of its own. (The legacy file is shared with app-wide
        // things — App Lock, Drive — which is exactly why other businesses
        // must NOT write their identity into it.)
        if (businessId == 1L) (context.applicationContext ?: context).getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        else (context.applicationContext ?: context).getSharedPreferences("business_profile_b$businessId", Context.MODE_PRIVATE)

    private fun prefs(context: Context) =
        prefsOf(context, Businesses.active(context).id)

    /**
     * A named business's name, whether or not it is the open one.
     *
     * This exists so the switcher list and a registry rename can address a
     * business by id, instead of going through the active-business
     * resolution above — writing "rename shop B" through active-resolved
     * prefs while shop A is open would rename shop A. Explicit id, no trap.
     */
    fun nameOf(context: Context, businessId: Long): String? =
        prefsOf(context, businessId).getString(KEY_BUSINESS_NAME, null)?.takeIf { it.isNotBlank() }

    fun setNameOf(context: Context, businessId: Long, name: String) {
        prefsOf(context, businessId).edit()
            .putString(KEY_BUSINESS_NAME, name.trim())
            .apply()
    }

    /**
     * A named shop's profile as [ShopSettings], open or not, for the Drive backup of a shop being
     * left (23 Oct 2026, the review, R21): every getter reads [businessId]'s own file, exactly as the
     * open shop's getters below read theirs, so a closed shop's backup can never carry the open
     * shop's name, bank or terms. Read-only: a restore always goes through the open shop's
     * [AndroidShopSettings], and a setter here throws rather than write a closed shop in silence.
     */
    fun settingsOf(context: Context, businessId: Long): ShopSettings =
        ProfileOf(prefsOf(context, businessId)) { PhoneHabits.of(context, businessId) }

    private class ProfileOf(private val p: android.content.SharedPreferences, private val beside: () -> ShopHabits) : ShopSettings {
        override fun habits() = beside()
        override fun setHabits(habits: ShopHabits) { readOnly() }
        private fun text(key: String): String? = p.getString(key, null)?.takeIf { it.isNotBlank() }
        private fun readOnly(): Nothing = throw UnsupportedOperationException("a closed shop's profile is read only")

        override fun businessName() = text(KEY_BUSINESS_NAME)
        override fun setBusinessName(value: String?) { readOnly() }
        override fun businessNameUrdu() = text(KEY_BUSINESS_NAME_URDU)
        override fun setBusinessNameUrdu(value: String?) { readOnly() }
        override fun businessAddress() = text(KEY_BUSINESS_ADDRESS)
        override fun setBusinessAddress(value: String?) { readOnly() }
        override fun businessPhone() = text(KEY_BUSINESS_PHONE)
        override fun setBusinessPhone(value: String?) { readOnly() }
        override fun businessEmail() = text(KEY_BUSINESS_EMAIL)
        override fun setBusinessEmail(value: String?) { readOnly() }
        override fun bankName() = text(KEY_BANK_NAME)
        override fun setBankName(value: String?) { readOnly() }
        override fun bankAccountTitle() = text(KEY_BANK_TITLE)
        override fun setBankAccountTitle(value: String?) { readOnly() }
        override fun bankIban() = text(KEY_BANK_IBAN)
        override fun setBankIban(value: String?) { readOnly() }
        override fun bankJazzCash() = text(KEY_BANK_JAZZCASH)
        override fun setBankJazzCash(value: String?) { readOnly() }
        override fun termsAndConditions() = text(KEY_TERMS)
        override fun setTermsAndConditions(value: String?) { readOnly() }
        override fun strn() = text(KEY_STRN)
        override fun setStrn(value: String?) { readOnly() }
        override fun currency(): String = Currency.clean(p.getString(KEY_CURRENCY, null))
        override fun setCurrency(value: String?) { readOnly() }
        override fun calendar(): ShopCalendar.Kind = ShopCalendar.Kind.of(p.getString(KEY_CALENDAR, null))
        override fun setCalendar(kind: ShopCalendar.Kind) { readOnly() }
        override fun country(): ShopCountry = ShopCountry.of(p.getString(KEY_COUNTRY, null))
        override fun setCountry(country: ShopCountry) { readOnly() }
        override fun tradeKey() = text(KEY_TRADE)
        override fun setTradeKey(key: String) { readOnly() }
        override fun otherTradeName() = text(KEY_TRADE_OTHER_NAME)
        override fun otherTradeItems() = text(KEY_TRADE_OTHER_ITEMS)
        override fun setOtherTrade(name: String?, items: String?) { readOnly() }
        override fun photoOnStatement() = p.getBoolean(KEY_PHOTO_ON_STATEMENT, false)
        override fun setPhotoOnStatement(enabled: Boolean) { readOnly() }
        override fun sealChoice() = SealChoice.parse(p.getString(ShopSettings.Keys.SEAL_CHOICE, null))
        override fun setSealChoice(choice: SealChoice) { readOnly() }
        override fun paymentOnReminder() = p.getBoolean(KEY_PAYMENT_ON_REMINDER, true)
        override fun setPaymentOnReminder(enabled: Boolean) { readOnly() }
        override fun refreshDisplay() = Unit
    }

    /**
     * Where this business's identity images live. Business 1: the legacy
     * flat files. Any other: its own biz_b<id>/ folder, so two shops'
     * stamps, QRs, and signatures can never overwrite each other.
     */
    private fun imageFile(context: Context, name: String): File {
        val id = Businesses.active(context).id
        return if (id == 1L) File(context.filesDir, name)
        else File(File(context.filesDir, "biz_b$id").apply { mkdirs() }, name)
    }

    // ---------- Business name ----------

    fun businessName(context: Context): String? =
        prefs(context).getString(KEY_BUSINESS_NAME, null)?.takeIf { it.isNotBlank() }

    fun setBusinessName(context: Context, name: String?) {
        prefs(context).edit()
            .putString(KEY_BUSINESS_NAME, name?.trim().orEmpty())
            .apply()
    }

    /**
     * The shop's name in Urdu script, e.g. بھٹی ٹریڈرز (11 Oct). Optional:
     * an Urdu poster shows it in Nastaliq; with it blank the poster prints
     * [businessName] as typed.
     */
    fun businessNameUrdu(context: Context): String? =
        prefs(context).getString(KEY_BUSINESS_NAME_URDU, null)?.takeIf { it.isNotBlank() }

    fun setBusinessNameUrdu(context: Context, name: String?) {
        prefs(context).edit()
            .putString(KEY_BUSINESS_NAME_URDU, name?.trim().orEmpty())
            .apply()
    }

    /** The name a picture in [urduScript] (Urdu, Arabic letters) should print. */
    fun nameFor(context: Context, urduScript: Boolean): String? =
        (if (urduScript) businessNameUrdu(context) else null) ?: businessName(context)

    /**
     * The letterhead line under a shop's name — address, or address and
     * phone, however the owner writes it. Free text, one field: an invoice
     * asks for a header to print, not a structured address this app has any
     * reason to parse or validate.
     */
    fun businessAddress(context: Context): String? =
        prefs(context).getString(KEY_BUSINESS_ADDRESS, null)?.takeIf { it.isNotBlank() }

    fun setBusinessAddress(context: Context, address: String?) {
        prefs(context).edit()
            .putString(KEY_BUSINESS_ADDRESS, address?.trim().orEmpty())
            .apply()
    }

    /**
     * The shop's phone, printed on invoices so a customer can call. Its own
     * field (added 30 Sep 2026) rather than typed into the address, so the
     * invoice can place it on its own line. Free text: a landline is as
     * valid here as a mobile.
     */
    fun businessPhone(context: Context): String? =
        prefs(context).getString(KEY_BUSINESS_PHONE, null)?.takeIf { it.isNotBlank() }

    fun setBusinessPhone(context: Context, phone: String?) {
        prefs(context).edit()
            .putString(KEY_BUSINESS_PHONE, phone?.trim().orEmpty())
            .apply()
    }

    /**
     * The shop's email (12 Oct): on its posters, and the card's email when the
     * card has none of its own. One place, as for the phone.
     */
    fun businessEmail(context: Context): String? =
        prefs(context).getString(KEY_BUSINESS_EMAIL, null)?.takeIf { it.isNotBlank() }

    fun setBusinessEmail(context: Context, email: String?) {
        prefs(context).edit()
            .putString(KEY_BUSINESS_EMAIL, email?.trim().orEmpty())
            .apply()
    }

    // ---------- Bank / JazzCash details for an invoice's payment-info box ----------

    /**
     * Four free fields, all optional, all independent — an invoice template
     * that shows a payment box prints whichever of these are actually set
     * and simply omits a row for anything blank, rather than requiring all
     * four before showing any.
     */
    fun bankName(context: Context): String? =
        prefs(context).getString(KEY_BANK_NAME, null)?.takeIf { it.isNotBlank() }

    fun setBankName(context: Context, value: String?) {
        prefs(context).edit().putString(KEY_BANK_NAME, value?.trim().orEmpty()).apply()
    }

    fun bankAccountTitle(context: Context): String? =
        prefs(context).getString(KEY_BANK_TITLE, null)?.takeIf { it.isNotBlank() }

    fun setBankAccountTitle(context: Context, value: String?) {
        prefs(context).edit().putString(KEY_BANK_TITLE, value?.trim().orEmpty()).apply()
    }

    fun bankIban(context: Context): String? =
        prefs(context).getString(KEY_BANK_IBAN, null)?.takeIf { it.isNotBlank() }

    fun setBankIban(context: Context, value: String?) {
        prefs(context).edit().putString(KEY_BANK_IBAN, value?.trim().orEmpty()).apply()
    }

    fun bankJazzCash(context: Context): String? =
        prefs(context).getString(KEY_BANK_JAZZCASH, null)?.takeIf { it.isNotBlank() }

    fun setBankJazzCash(context: Context, value: String?) {
        prefs(context).edit().putString(KEY_BANK_JAZZCASH, value?.trim().orEmpty()).apply()
    }

    // ---------- Terms & Conditions ----------

    /**
     * Set once here, printed on every invoice automatically — the same
     * reasoning as the letterhead: the owner should not have to retype
     * their own standing terms on each document. Separate from a per-invoice
     * note, which stays specific to that one bill.
     */
    fun termsAndConditions(context: Context): String? =
        prefs(context).getString(KEY_TERMS, null)?.takeIf { it.isNotBlank() }

    fun setTermsAndConditions(context: Context, value: String?) {
        prefs(context).edit().putString(KEY_TERMS, value?.trim().orEmpty()).apply()
    }

    // ---------- Sales Tax Registration Number ----------

    /**
     * Left blank for a shop that isn't registered for sales tax — printing
     * one without being registered is what FBR's own guidance specifically
     * warns against, so this is optional and shows nothing on the invoice
     * unless the owner actually has one to put here.
     */
    fun strn(context: Context): String? =
        prefs(context).getString(KEY_STRN, null)?.takeIf { it.isNotBlank() }

    fun setStrn(context: Context, value: String?) {
        prefs(context).edit().putString(KEY_STRN, value?.trim().orEmpty()).apply()
    }

    /** The shop's name, then its address, phone and tax number when filled: what a receipt heads itself with (L126). */
    fun receiptHeader(context: Context): String = listOfNotNull(
        businessName(context)?.takeIf { it.isNotBlank() } ?: context.getString(com.innovation313.roshankhata.R.string.app_name),
        businessAddress(context)?.takeIf { it.isNotBlank() },
        businessPhone(context)?.takeIf { it.isNotBlank() },
        strn(context)?.takeIf { it.isNotBlank() }?.let { "${taxLabel(context)}: $it" }
    ).joinToString("\n")

    /** The label printed before the tax number, by the shop's country ([taxName]). */
    fun taxLabel(context: Context): String = taxName(country(context), context.getString(com.innovation313.roshankhata.R.string.tax_number_label))

    /**
     * What the shop's country calls its tax registration (21 Oct 2026):
     * STRN in Pakistan, GSTIN in India, NPWP in Indonesia; a country the
     * table does not know reads its language's "Tax No.".
     */
    fun taxName(country: ShopCountry, generic: String): String = when (country) {
        ShopCountry.PAKISTAN -> "STRN"
        ShopCountry.OTHER -> generic
        else -> country.taxLabelFor(generic)
    }

    /**
     * The register and inspector reports' tax line. A rupee shop keeps the
     * report's own "NTN/STRN: …" wording ([pakistanRes]); any other currency
     * prints its language's tax-number label instead of Pakistan's two.
     */
    fun taxLine(context: Context, number: String, pakistanRes: Int): String {
        val country = country(context)
        return if (country == ShopCountry.PAKISTAN) context.getString(pakistanRes, number)
        else taxName(country, context.getString(com.innovation313.roshankhata.R.string.tax_number_label)) + ": " + number
    }

    // ---------- Currency sign (4 Oct 2026) ----------

    /** The sign this shop's figures wear. Never blank: unset = [Currency.DEFAULT]. */
    fun currency(context: Context): String =
        Currency.clean(prefs(context).getString(KEY_CURRENCY, null))

    fun setCurrency(context: Context, value: String?) {
        prefs(context).edit().putString(KEY_CURRENCY, Currency.clean(value)).apply()
    }

    /** A named shop's sign, open or not (the delete confirmation shows a closed shop's balance). */
    fun currencyOf(context: Context, businessId: Long): String =
        Currency.clean(prefsOf(context, businessId).getString(KEY_CURRENCY, null))

    /**
     * A new shop starts where the open one is (23 Oct 2026, the review): its country, currency sign
     * and calendar are carried over, so a second shop in Dhaka is not silently Pakistan (+92, Rs,
     * STRN, Rabi/Kharif). Only what the source has is copied; the owner changes any of it in the
     * new shop's Profile. Never over a choice the new shop already has.
     */
    fun copyRegion(context: Context, fromId: Long, toId: Long) {
        if (fromId == toId) return
        val from = prefsOf(context, fromId)
        val to = prefsOf(context, toId)
        val edit = to.edit()
        for (k in listOf(KEY_COUNTRY, KEY_CURRENCY, KEY_CALENDAR)) {
            val v = from.getString(k, null) ?: continue
            if (!to.contains(k)) edit.putString(k, v)
        }
        edit.apply()   // result unread; the in-memory copy is current at once, no fsync on the main thread
    }

    // ---------- Country (21 Oct 2026): see ShopCountry ----------

    private const val KEY_COUNTRY = "country"

    /** The shop's country; Pakistan for a book from before the setting existed. */
    fun country(context: Context): ShopCountry =
        ShopCountry.of(prefs(context).getString(KEY_COUNTRY, null))

    /** Whether the owner (or a restore) ever chose one: a new shop is asked. */
    fun hasCountry(context: Context): Boolean = prefs(context).contains(KEY_COUNTRY)

    fun setCountry(context: Context, country: ShopCountry) {
        prefs(context).edit().putString(KEY_COUNTRY, country.code).apply()
        ShopCountry.current = country
    }

    // ---------- Calendar (5 Oct 2026): display only, see ShopCalendar ----------

    private const val KEY_CALENDAR = "calendar"

    fun calendar(context: Context): ShopCalendar.Kind =
        ShopCalendar.Kind.of(prefs(context).getString(KEY_CALENDAR, null))

    fun setCalendar(context: Context, kind: ShopCalendar.Kind) {
        prefs(context).edit().putString(KEY_CALENDAR, kind.key).apply()
    }

    // ---------- Trade / shoba (4 Oct 2026) ----------

    /** The stored trade name, or null when never chosen (= [Trade.DEFAULT]). */
    fun trade(context: Context): String? =
        prefs(context).getString(KEY_TRADE, null)?.takeIf { it.isNotBlank() }

    /**
     * The trades' tools as the book last said them ([ShopTools], schema 47), so Home draws its tiles without waiting for the book;
     * a shop that was never asked goes by its trade. [refreshTools] asks the book again and says whether they changed.
     */
    fun tools(context: Context): Set<ShopTool> {
        val said = prefs(context).getString(KEY_TOOLS, null) ?: return ShopTool.entries.filterTo(HashSet()) { it.suits(trade(context)) }
        return said.split(',').mapNotNullTo(HashSet()) { k -> ShopTool.entries.firstOrNull { it.key == k } }
    }

    suspend fun refreshTools(context: Context, dao: KhataDao): Boolean {
        val id = Businesses.active(context).id
        val before = tools(context)
        val now = ShopTools.of(dao, trade(context))
        prefsOf(context, id).edit().putString(KEY_TOOLS, now.joinToString(",") { it.key }).apply()
        return now != before
    }

    fun setTrade(context: Context, trade: Trade) {
        setTradeOf(context, Businesses.active(context).id, trade)
    }

    /**
     * A business's trade by id - for a book being created, before it is open.
     * Choosing [Trade.OTHER] keeps the owner's words the picker left in
     * [OtherTrade.pending] (11 Oct); any other trade leaves them stored, so
     * switching back to Other later brings them back.
     */
    fun setTradeOf(context: Context, businessId: Long, trade: Trade) {
        val edit = prefsOf(context, businessId).edit().putString(KEY_TRADE, trade.name)
        if (trade == Trade.OTHER) {
            OtherTrade.pending?.let { words ->
                edit.putString(KEY_TRADE_OTHER_NAME, words.name?.trim().orEmpty())
                edit.putString(KEY_TRADE_OTHER_ITEMS, words.items.joinToString(", "))
            }
            OtherTrade.pending = null
        }
        edit.apply()
    }

    /** The owner's own name for an Other shop, or null. */
    fun otherTradeName(context: Context): String? =
        prefs(context).getString(KEY_TRADE_OTHER_NAME, null)?.takeIf { it.isNotBlank() }

    /** The owner's own three goods for an Other shop, comma-separated, or null. */
    fun otherTradeItems(context: Context): String? =
        prefs(context).getString(KEY_TRADE_OTHER_ITEMS, null)?.takeIf { it.isNotBlank() }

    /** Restore's way in: the words as a backup holds them. */
    fun setOtherTrade(context: Context, name: String?, items: String?) {
        prefs(context).edit()
            .putString(KEY_TRADE_OTHER_NAME, name?.trim().orEmpty())
            .putString(KEY_TRADE_OTHER_ITEMS, items?.trim().orEmpty())
            .apply()
    }

    // ---------- Payment QR ----------

    fun qrFile(context: Context): File =
        imageFile(context, QR_FILE)

    fun hasQr(context: Context): Boolean =
        prefs(context).getBoolean(KEY_QR_SAVED, false) && qrFile(context).exists()

    @WorkerThread
    fun loadQr(context: Context): Bitmap? {
        if (!hasQr(context)) return null
        return try {
            BitmapFactory.decodeFile(qrFile(context).absolutePath)
        } catch (e: Throwable) {   // here and below an OutOfMemoryError too: said as "not saved", the app stays open (R5a-24)
            null
        }
    }

    /**
     * Copies the chosen image into our own storage, downscaled.
     *
     * @return true if it was saved. A QR that fails to save must not be
     *         silently marked as present — the owner would then send
     *         statements believing a payment code was attached when none was.
     */
    /** [source] as [saveQr] would keep it, for the owner to look at before it replaces the code that is there; null when it cannot be read. */
    @WorkerThread
    fun readQr(context: Context, source: Uri): Bitmap? =
        runCatching { PhotoDecode.read(context, source, MAX_EDGE, keepShortEdge = false)?.let { downscale(it) } }.getOrNull()

    @WorkerThread
    fun saveQr(context: Context, source: Uri): Boolean {
        return try {
            // Sampled on the way in — the same guard the photo paths carry.
            // This is NOT a quality filter on the code: sampling never drops
            // below MAX_EDGE, downscale() then lands exactly where it always
            // did, and the file is still written PNG at full quality. What it
            // removes is the fifty-megapixel decode a phone-camera shot of a
            // QR used to force, which is a crash on a mid-range phone.
            val original = PhotoDecode.read(context, source, MAX_EDGE, keepShortEdge = false)
                ?: return false

            // No auto-crop here any more: ImageCropActivity now does the
            // cropping, with the person confirming or dragging the
            // suggested rectangle before this function is ever called — see
            // that class's doc for why an automatic guess was not reliable
            // enough to trust on its own. What arrives here is already the
            // final crop; only the size/format work below still belongs to
            // this function.
            val scaled = downscale(original)

            // PNG, not JPEG: JPEG artefacts around the sharp black/white
            // edges of a QR can stop a scanner reading it at all.
            // Whole or not at all (2 Dec 2026): the new picture replaces the old one only once it is written and
            // synced; a failed write leaves the old one and says not saved, never half a picture marked present.
            val whole = ImageFiles.replacePng(scaled, qrFile(context))

            // Up to three distinct bitmaps here (crop and scale can each be a
            // no-op) — recycle whichever ones actually got allocated, each
            // exactly once.
            if (scaled !== original) original.recycle()
            if (!whole) return false

            prefs(context).edit().putBoolean(KEY_QR_SAVED, true).apply()
            true
        } catch (e: Throwable) {
            false
        }
    }

    @WorkerThread
    fun removeQr(context: Context) {
        qrFile(context).delete()
        prefs(context).edit().putBoolean(KEY_QR_SAVED, false).apply()
    }

    // ---------- Signature ----------

    /**
     * The owner's signature, printed under a statement.
     *
     * A khata sent to a customer is a claim about money, and a signature is
     * what a shopkeeper has always put at the bottom of one. Held the same way
     * as the payment QR: the owner's own file, in the app's own storage,
     * never uploaded.
     */
    fun signatureFile(context: Context): File =
        imageFile(context, SIGNATURE_FILE)

    fun hasSignature(context: Context): Boolean =
        prefs(context).getBoolean(KEY_SIGNATURE_SAVED, false) && signatureFile(context).exists()

    @WorkerThread
    fun loadSignature(context: Context): Bitmap? {
        if (!hasSignature(context)) return null
        return try {
            BitmapFactory.decodeFile(signatureFile(context).absolutePath)
        } catch (e: Throwable) {
            null
        }
    }

    /**
     * @return true if it was saved. A signature that failed to save must not
     *         be marked present — the owner would send statements believing
     *         they were signed when they were not.
     */
    @WorkerThread
    fun saveSignature(context: Context, source: Uri): Boolean {
        return try {
            // Sampled read, same as the QR above and for the same reason.
            // Output unchanged: never sampled below MAX_EDGE, then downscale()
            // as before, still PNG at full quality.
            val original = PhotoDecode.read(context, source, MAX_EDGE, keepShortEdge = false)
                ?: return false

            // No auto-crop here any more — see the QR save above for why.
            val scaled = downscale(original)

            // PNG so a signature photographed on white paper keeps its
            // edges, and so a transparent one stays transparent.
            // Whole or not at all (2 Dec 2026): the new picture replaces the old one only once it is written and
            // synced; a failed write leaves the old one and says not saved, never half a picture marked present.
            val whole = ImageFiles.replacePng(scaled, signatureFile(context))
            if (scaled !== original) original.recycle()
            if (!whole) return false

            prefs(context).edit().putBoolean(KEY_SIGNATURE_SAVED, true).apply()
            true
        } catch (e: Throwable) {
            false
        }
    }

    @WorkerThread
    fun removeSignature(context: Context) {
        signatureFile(context).delete()
        prefs(context).edit().putBoolean(KEY_SIGNATURE_SAVED, false).apply()
    }

    // ---------- Stamp ----------

    /**
     * The shop's muhar (stamp), printed on an invoice.
     *
     * Held exactly like the signature — the owner's own file, own storage,
     * never uploaded, same [PhotoDecode] read and PNG write. What differs is
     * how it is USED: an invoice's letterhead falls back automatically
     * between the stamp image and the plain text header ([businessName] +
     * [businessAddress]) — stamp shown if one exists, text header otherwise —
     * so the owner is never asked to decide this per invoice.
     */
    fun stampFile(context: Context): File =
        imageFile(context, STAMP_FILE)

    fun hasStamp(context: Context): Boolean =
        prefs(context).getBoolean(KEY_STAMP_SAVED, false) && stampFile(context).exists()

    @WorkerThread
    fun loadStamp(context: Context): Bitmap? {
        if (!hasStamp(context)) return null
        return try {
            BitmapFactory.decodeFile(stampFile(context).absolutePath)
        } catch (e: Throwable) {
            null
        }
    }

    /**
     * @return true if it was saved. A stamp that failed to save must not be
     *         marked present — an invoice would fall back to it believing a
     *         real image was there.
     */
    @WorkerThread
    fun saveStamp(context: Context, source: Uri): Boolean {
        return try {
            val original = PhotoDecode.read(context, source, MAX_EDGE, keepShortEdge = false)
                ?: return false

            // No auto-crop here any more — see the QR save above for why.
            val scaled = downscale(original)

            // PNG, so a stamp scanned or photographed on white paper
            // keeps sharp edges, and one already cut out stays transparent.
            // Whole or not at all (2 Dec 2026): the new picture replaces the old one only once it is written and
            // synced; a failed write leaves the old one and says not saved, never half a picture marked present.
            val whole = ImageFiles.replacePng(scaled, stampFile(context))
            if (scaled !== original) original.recycle()
            if (!whole) return false

            prefs(context).edit().putBoolean(KEY_STAMP_SAVED, true).apply()
            true
        } catch (e: Throwable) {
            false
        }
    }

    @WorkerThread
    fun removeStamp(context: Context) {
        stampFile(context).delete()
        prefs(context).edit().putBoolean(KEY_STAMP_SAVED, false).apply()
    }

    // ---------- Shop logo ----------

    /**
     * The shop's own logo (added 30 Sep 2026), printed in the letterhead tile
     * of an invoice and the masthead of the stock register. Optional: with
     * none, both print the shop's initials (never the app's mark since 10 Nov
     * 2026: it is on the strip at the foot). Stored exactly like the stamp — the owner's
     * file, own storage, never uploaded, PNG so a cut-out logo stays
     * transparent.
     */
    fun logoFile(context: Context): File =
        imageFile(context, LOGO_FILE)

    fun hasLogo(context: Context): Boolean =
        prefs(context).getBoolean(KEY_LOGO_SAVED, false) && logoFile(context).exists()

    /**
     * The logo for the header tile, decoded once and kept while the file is the
     * same (21 Oct 2026, the critical review: it was decoded from disk on the
     * main thread every time a screen came back). Never recycled by its user.
     */
    @Volatile private var headerLogo: Triple<String, String, Bitmap>? = null

    /**
     * The logo for screen headers, kept in memory while the file stays the same. "The same" is its path, its time AND
     * its size (10 Nov 2026, the owner's UBL story: many phones keep a file's time to the whole second, so a logo
     * saved twice in one second showed the old picture). [saveLogo] and [removeLogo] also drop it outright.
     *
     * Disk work (a stat for the cache's key, a decode on a miss): for worker threads only. Screens paint the logo
     * through ShopSheet.paintLogo, which loads it off the main thread (2 Dec 2026, the ANR audit's L3).
     */
    @WorkerThread
    fun headerLogo(context: Context): Bitmap? {
        if (!hasLogo(context)) return null
        val f = logoFile(context)
        val stamp = "${f.lastModified()}:${f.length()}"
        val cached = headerLogo
        if (cached != null && cached.first == f.absolutePath && cached.second == stamp) return cached.third
        val bmp = loadLogo(context) ?: return null
        headerLogo = Triple(f.absolutePath, stamp, bmp)
        return bmp
    }

    @WorkerThread
    fun loadLogo(context: Context): Bitmap? {
        if (!hasLogo(context)) return null
        return try {
            BitmapFactory.decodeFile(logoFile(context).absolutePath)
        } catch (e: Throwable) {
            null
        }
    }

    /** @return true if it was saved; a logo that failed to save is never marked present. */
    @WorkerThread
    fun saveLogo(context: Context, source: Uri): Boolean {
        return try {
            val original = PhotoDecode.read(context, source, MAX_EDGE, keepShortEdge = false)
                ?: return false
            val scaled = downscale(original)
            // Whole or not at all (2 Dec 2026): the new picture replaces the old one only once it is written and
            // synced; a failed write leaves the old one and says not saved, never half a picture marked present.
            val whole = ImageFiles.replacePng(scaled, logoFile(context))
            if (scaled !== original) original.recycle()
            if (!whole) return false
            // A new picture is no longer the made design; the logo maker sets it again after this returns.
            prefs(context).edit().putBoolean(KEY_LOGO_SAVED, true).remove(KEY_LOGO_DESIGN).apply()
            headerLogo = null
            true
        } catch (e: Throwable) {
            false
        }
    }

    @WorkerThread
    fun removeLogo(context: Context) {
        logoFile(context).delete()
        prefs(context).edit().putBoolean(KEY_LOGO_SAVED, false).remove(KEY_LOGO_DESIGN).apply()
        headerLogo = null
    }

    /**
     * How the shop's logo was made in the app, so Change opens that logo to edit instead of a new one (10 Nov 2026,
     * the owner). Null when the logo is a picture from the phone, or none. Kept per business, never in a backup: the
     * picture itself is what travels.
     */
    fun logoDesign(context: Context): String? =
        prefs(context).getString(KEY_LOGO_DESIGN, null)?.takeIf { hasLogo(context) }

    /** Set by the logo maker after its picture was saved; a picture from the phone clears it ([saveLogo]). */
    fun setLogoDesign(context: Context, design: String?) {
        prefs(context).edit().apply { if (design == null) remove(KEY_LOGO_DESIGN) else putString(KEY_LOGO_DESIGN, design) }.apply()
    }

    // ---------- Customer photo on statements ----------

    /**
     * Whether a customer's photo is printed on their statement.
     *
     * Off unless the owner turns it on, and deliberately so. A statement gets
     * forwarded — to a partner, a family member, whoever is chasing the
     * money — and the customer agreed to the shopkeeper holding their photo,
     * not to it travelling on with the document. Including it makes the
     * statement harder to dispute, which is why the option exists; the
     * default is off because the choice should be made, not inherited.
     */
    fun photoOnStatement(context: Context): Boolean =
        prefs(context).getBoolean(KEY_PHOTO_ON_STATEMENT, false)

    /** The one seal on this shop's papers; see [SealChoice]. Per business, on this phone. */
    fun sealChoice(context: Context): SealChoice =
        SealChoice.parse(prefs(context).getString(ShopSettings.Keys.SEAL_CHOICE, null))

    fun setSealChoice(context: Context, choice: SealChoice) {
        prefs(context).edit().putString(ShopSettings.Keys.SEAL_CHOICE, choice.name).apply()
    }

    fun setPhotoOnStatement(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_PHOTO_ON_STATEMENT, enabled).apply()
    }

    /**
     * After saving an entry, offer to WhatsApp it to the customer (2 Oct).
     * On by default: it is only an offer the owner can ignore, and the
     * confirmation is what stops "I never took that much" later.
     */
    fun askShareAfterEntry(context: Context): Boolean =
        prefs(context).getBoolean("ask_share_after_entry", true)

    fun setAskShareAfterEntry(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("ask_share_after_entry", enabled).apply()
    }

    /** Put the JazzCash / bank details under a payment reminder (2 Oct). */
    fun paymentOnReminder(context: Context): Boolean =
        prefs(context).getBoolean(KEY_PAYMENT_ON_REMINDER, true)

    fun setPaymentOnReminder(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_PAYMENT_ON_REMINDER, enabled).apply()
    }

    /**
     * Set the three image "saved" flags to match what is ACTUALLY on disk right
     * now — used only by an image restore, once the QR/signature/stamp files
     * have (or have not) been written back.
     *
     * The flag and the file are two facts that must never disagree: hasQr()
     * already requires BOTH the flag true AND the file present, so setting a
     * flag true with no file behind it would make the app believe in an image
     * it cannot draw (a broken QR on a statement). This is why the text backup
     * deliberately never carried these flags — they only become true again in
     * the same step that puts the files back, and each is set from the file's
     * own existence, not trusted from anywhere.
     */
    fun setImageFlagsFromDisk(context: Context) {
        prefs(context).edit()
            .putBoolean(KEY_QR_SAVED, qrFile(context).exists())
            .putBoolean(KEY_SIGNATURE_SAVED, signatureFile(context).exists())
            .putBoolean(KEY_STAMP_SAVED, stampFile(context).exists())
            .putBoolean(KEY_LOGO_SAVED, logoFile(context).exists())
            .apply()
    }

    /**
     * The names of the details just changed ([ShopDetailsLog]), for Who did what: from the profile as from the statement's form
     * (23 Dec 2026, R5a-08). Off the main thread; the details themselves are saved whether or not the line could be written.
     */
    fun logChanged(context: Context, what: String) {
        if (what.isBlank()) return
        val app = context.applicationContext ?: context
        val who = Access.userName
        AppScope.launch { runCatching { KhataDatabase.get(app).khataDao().log(AuditAction.SHOP_DETAILS, who, detail = what) } }
    }

    private fun downscale(src: Bitmap): Bitmap {
        val longEdge = maxOf(src.width, src.height)
        if (longEdge <= MAX_EDGE) return src

        val ratio = MAX_EDGE.toFloat() / longEdge
        return Bitmap.createScaledBitmap(
            src,
            (src.width * ratio).toInt(),
            (src.height * ratio).toInt(),
            true
        )
    }
}
