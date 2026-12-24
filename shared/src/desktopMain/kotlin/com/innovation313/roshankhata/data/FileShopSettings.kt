package com.innovation313.roshankhata.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.io.File
import java.util.Properties

/**
 * The computer's [ShopSettings]: one properties file per shop, the same
 * keys the phone uses, the same rules (blank reads as unset, values are
 * trimmed). Written straight away on every change, like the phone's apply().
 */
class FileShopSettings(private val file: File) : ShopSettings {

    /** The settings file, or the .bak beside it when that one is empty or cannot be read (22 Dec 2026, D-12). */
    private val props = Properties().also { all ->
        FileReplace.readOrBak(file) { f ->
            val read = Properties()
            f.reader(Charsets.UTF_8).use { read.load(it) }
            all.clear()
            all.putAll(read)
            true
        }
    }

    private fun text(key: String): String? = props.getProperty(key)?.takeIf { it.isNotBlank() }

    @Synchronized
    private fun put(vararg pairs: Pair<String, String>) {
        for ((k, v) in pairs) props.setProperty(k, v)
        file.parentFile?.mkdirs()
        val tmp = File(file.path + ".tmp")
        tmp.writer(Charsets.UTF_8).use { props.store(it, "Roshan Khata shop settings") }
        // Swapped in one step (21 Oct 2026): Windows will not rename over a file, and the old way deleted
        // the settings first — a power cut in between lost them all (App Lock, counter mode, the backup folder).
        replaceAtomically(tmp, file)
    }

    private fun putText(key: String, value: String?) = put(key to value?.trim().orEmpty())

    override fun businessName() = text(ShopSettings.Keys.BUSINESS_NAME)
    override fun setBusinessName(value: String?) = putText(ShopSettings.Keys.BUSINESS_NAME, value)
    override fun businessNameUrdu() = text(ShopSettings.Keys.BUSINESS_NAME_URDU)
    override fun setBusinessNameUrdu(value: String?) = putText(ShopSettings.Keys.BUSINESS_NAME_URDU, value)
    override fun businessAddress() = text(ShopSettings.Keys.BUSINESS_ADDRESS)
    override fun setBusinessAddress(value: String?) = putText(ShopSettings.Keys.BUSINESS_ADDRESS, value)
    override fun businessPhone() = text(ShopSettings.Keys.BUSINESS_PHONE)
    override fun setBusinessPhone(value: String?) = putText(ShopSettings.Keys.BUSINESS_PHONE, value)
    override fun businessEmail() = text(ShopSettings.Keys.BUSINESS_EMAIL)
    override fun setBusinessEmail(value: String?) = putText(ShopSettings.Keys.BUSINESS_EMAIL, value)
    override fun bankName() = text(ShopSettings.Keys.BANK_NAME)
    override fun setBankName(value: String?) = putText(ShopSettings.Keys.BANK_NAME, value)
    override fun bankAccountTitle() = text(ShopSettings.Keys.BANK_TITLE)
    override fun setBankAccountTitle(value: String?) = putText(ShopSettings.Keys.BANK_TITLE, value)
    override fun bankIban() = text(ShopSettings.Keys.BANK_IBAN)
    override fun setBankIban(value: String?) = putText(ShopSettings.Keys.BANK_IBAN, value)
    override fun bankJazzCash() = text(ShopSettings.Keys.BANK_JAZZCASH)
    override fun setBankJazzCash(value: String?) = putText(ShopSettings.Keys.BANK_JAZZCASH, value)
    override fun termsAndConditions() = text(ShopSettings.Keys.TERMS)
    override fun setTermsAndConditions(value: String?) = putText(ShopSettings.Keys.TERMS, value)
    override fun strn() = text(ShopSettings.Keys.STRN)
    override fun setStrn(value: String?) = putText(ShopSettings.Keys.STRN, value)

    override fun currency(): String = Currency.clean(props.getProperty(ShopSettings.Keys.CURRENCY))
    override fun setCurrency(value: String?) = put(ShopSettings.Keys.CURRENCY to Currency.clean(value))
    override fun calendar(): ShopCalendar.Kind = ShopCalendar.Kind.of(props.getProperty(ShopSettings.Keys.CALENDAR))
    override fun setCalendar(kind: ShopCalendar.Kind) = put(ShopSettings.Keys.CALENDAR to kind.key)
    override fun country(): ShopCountry = ShopCountry.of(props.getProperty(ShopSettings.Keys.COUNTRY))
    override fun setCountry(country: ShopCountry) = put(ShopSettings.Keys.COUNTRY to country.code)

    override fun tradeKey() = text(ShopSettings.Keys.TRADE)
    override fun setTradeKey(key: String) = put(ShopSettings.Keys.TRADE to key)
    override fun otherTradeName() = text(ShopSettings.Keys.TRADE_OTHER_NAME)
    override fun otherTradeItems() = text(ShopSettings.Keys.TRADE_OTHER_ITEMS)
    override fun setOtherTrade(name: String?, items: String?) = put(
        ShopSettings.Keys.TRADE_OTHER_NAME to name?.trim().orEmpty(),
        ShopSettings.Keys.TRADE_OTHER_ITEMS to items?.trim().orEmpty()
    )

    override fun photoOnStatement() = props.getProperty(ShopSettings.Keys.PHOTO_ON_STATEMENT) == "true"
    override fun setPhotoOnStatement(enabled: Boolean) = put(ShopSettings.Keys.PHOTO_ON_STATEMENT to enabled.toString())
    override fun sealChoice() = SealChoice.parse(props.getProperty(ShopSettings.Keys.SEAL_CHOICE))
    override fun setSealChoice(choice: SealChoice) = put(ShopSettings.Keys.SEAL_CHOICE to choice.name)
    // On unless switched off, as the phone's default reads.
    override fun paymentOnReminder() = props.getProperty(ShopSettings.Keys.PAYMENT_ON_REMINDER) != "false"
    override fun setPaymentOnReminder(enabled: Boolean) = put(ShopSettings.Keys.PAYMENT_ON_REMINDER to enabled.toString())

    /**
     * A new shop starts where the open one is (the phone's BusinessProfile.copyRegion, 23 Oct 2026; Marhala 4,
     * part 8 — the audit: a new business on the computer started as Pakistan): its country, currency sign and
     * calendar, so a second shop in Dhaka is not silently +92, Rs, STRN and Rabi/Kharif. Only what [from] has,
     * never over a choice this shop already made; the owner changes any of it in the new shop's Profile.
     */
    fun copyRegionFrom(from: FileShopSettings) {
        if (from === this) return
        // Present is chosen, even blank: "Other" is stored as an empty country code (the phone's rule, contains()).
        val pairs = listOf(ShopSettings.Keys.COUNTRY, ShopSettings.Keys.CURRENCY, ShopSettings.Keys.CALENDAR).mapNotNull { k ->
            val v = from.props.getProperty(k) ?: return@mapNotNull null
            if (!props.containsKey(k)) k to v else null
        }
        if (pairs.isNotEmpty()) put(*pairs.toTypedArray())
    }

    /** This shop's number, from its file's name ("shop_b3.properties"); Business 1's has none. */
    private val shop: Long = Regex("_b(\\d+)\\.").find(file.name)?.groupValues?.get(1)?.toLongOrNull() ?: 1L

    private fun beside(name: String) = File(file.absoluteFile.parentFile, name)

    /** The computer's reminder steps (ReminderStore's): the one habit both devices keep. */
    private val reminders: File get() = beside("reminders_b$shop.properties")

    /**
     * The reminder steps, and this computer's own card, poster and invoice choices under their own names
     * ([ShopHabits.PC_FILES], 23 Dec 2026). The phone's choices are not carried through the computer, or an old one would
     * come back over a newer one.
     */
    override fun habits(): ShopHabits = ShopHabits(
        mapOf(
            ShopHabits.LADDER to ladder(),
            ShopHabits.PC_CARD to choices(beside("card_b$shop.properties")),
            ShopHabits.PC_POSTER to choices(beside("poster_b$shop.properties")),
            ShopHabits.PC_INVOICE to read(beside(DeskChoices.APP_FILE)).let { app ->
                DeskChoices.INVOICE_KEYS.mapNotNull { k -> app.getProperty(BusinessKeys.keyOf(k, shop))?.let { k to "s:$it" } }.toMap()
            }
        ).filterValues { it.isNotEmpty() }
    )

    /** [f], or the version before it where a power cut spoiled it (R6b-36): read as empty, the copy's older steps took its place. */
    private fun read(f: File): Properties {
        var p = Properties()
        FileReplace.readOrBak(f) { from -> p = Properties(); from.reader(Charsets.UTF_8).use { p.load(it) }; true }
        return p
    }

    private fun ladder(): Map<String, String> =
        read(reminders).let { p -> p.stringPropertyNames().filter { it.toLongOrNull() != null }.associateWith { "s:" + p.getProperty(it) } }

    private fun choices(f: File): Map<String, String> =
        read(f).let { p -> p.stringPropertyNames().mapNotNull { k -> ShopHabits.encode(p.getProperty(k))?.let { k to it } }.toMap() }

    /**
     * The copy's reminder steps with this computer's own, the later of each customer kept ([ShopHabits.laid]); and the
     * computer's own choices, when the copy was made on a computer, over the ones here.
     */
    override fun setHabits(habits: ShopHabits) {
        // Each file is tried; then one that could not be written is told to the restore, which says so (R6b-36).
        val failures = ArrayList<Throwable>()
        fun write(f: File, values: Map<String, String>, title: String, over: Boolean = true) {
            runCatching { lay(f, values, title, over) }.onFailure { failures += it }
        }
        val steps = habits.files[ShopHabits.LADDER].orEmpty()
        if (steps.isNotEmpty() || reminders.exists()) {
            write(reminders, ShopHabits.laid(ladder(), steps), "Roshan Khata: reminders opened on this computer", over = false)
        }
        val card = habits.files[ShopHabits.PC_CARD].orEmpty()
        val poster = habits.files[ShopHabits.PC_POSTER].orEmpty()
        val invoice = DeskChoices.INVOICE_KEYS.mapNotNull { k ->
            (habits.files[ShopHabits.PC_INVOICE]?.get(k)?.let(ShopHabits::decode) as? String)
                ?.takeIf { it.toBooleanStrictOrNull() != null }?.let { BusinessKeys.keyOf(k, shop) to it }
        }.toMap()
        if (card.isNotEmpty()) write(beside("card_b$shop.properties"), card, "Roshan Khata card")
        if (poster.isNotEmpty()) write(beside("poster_b$shop.properties"), poster, "Roshan Khata poster")
        if (invoice.isNotEmpty()) runCatching { DeskChoices.writeApp(beside(DeskChoices.APP_FILE), invoice) }.onFailure { failures += it }
        if (card.isNotEmpty() || poster.isNotEmpty() || invoice.isNotEmpty()) DeskChoices.restored.update { it + 1 }
        failures.firstOrNull()?.let { throw it }
    }

    /** [values] into [f] in one step, over what it has ([over]) or in its place; a failed write leaves the old file. */
    private fun lay(f: File, values: Map<String, String>, title: String, over: Boolean) {
        val p = if (over) read(f) else Properties()
        values.forEach { (k, v) -> (ShopHabits.decode(v) as? String)?.let { p.setProperty(k, it) } }
        val tmp = File(f.path + ".tmp")
        tmp.writer(Charsets.UTF_8).use { p.store(it, title) }
        replaceAtomically(tmp, f)
    }

    /** The computer prints from ShopCalendar.current and Currency.symbol: set them from the file. */
    override fun refreshDisplay() {
        ShopCalendar.current = calendar()
        Currency.symbol = currency()
        ShopCountry.current = country()
    }
}

/** [tmp] in [target]'s place, forced to the disk first, the old one kept as .bak ([FileReplace]). */
internal fun replaceAtomically(tmp: java.io.File, target: java.io.File) = FileReplace.atomically(tmp, target)

/** What [FileShopSettings.habits] needs to know of the computer's other settings files (23 Dec 2026). */
object DeskChoices {
    /** One file for every shop on the computer; a shop's own keys end as [BusinessKeys.keyOf] writes them. */
    const val APP_FILE = "app.properties"
    /** Which optional invoice fields the shop uses (AppPrefs.invoiceFields). */
    val INVOICE_KEYS = listOf(
        "invoice_discount", "invoice_tax", "invoice_extra_charge", "invoice_received", "invoice_note", "invoice_due_date"
    )

    /**
     * Writes keys into [APP_FILE]. The window keeps that file in memory and would write its own copy back over the change, so
     * the app puts its own way here (AppPrefsLive); with no window the file itself is changed.
     */
    @Volatile
    var writeApp: (File, Map<String, String>) -> Unit = { file, values ->
        val p = Properties()
        FileReplace.readOrBak(file) { f -> p.clear(); f.reader(Charsets.UTF_8).use { p.load(it) }; true }
        p.putAll(values)
        val tmp = File(file.path + ".tmp")
        tmp.writer(Charsets.UTF_8).use { p.store(it, "Roshan Khata") }
        FileReplace.atomically(tmp, file)
    }

    /** Counts the restores that brought choices back: an open card, poster or invoice form reads them again. */
    val restored = MutableStateFlow(0)
}
