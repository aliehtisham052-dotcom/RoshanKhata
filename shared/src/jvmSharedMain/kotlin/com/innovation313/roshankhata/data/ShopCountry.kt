package com.innovation313.roshankhata.data

import java.util.Calendar
import java.util.Locale

/**
 * The shop's country (21 Oct 2026, the nine-language review).
 *
 * The app had a language and no country, so it took every shop for a
 * Pakistani one: WhatsApp links got +92, invoices "Rs", registers
 * "NTN/STRN", posters "Pakistan Zindabad". Microsoft's globalization
 * guideline says it plainly: never infer the region from the language. So
 * the country is its own setting, kept with the shop's profile (and so in
 * every backup), and everything that differs by country reads this one
 * table instead of guessing.
 *
 * What a country decides: the calling code, the currency and its decimals,
 * what the tax number is called, which day the week starts and which is the
 * weekly off, the calendar most shops there date by, the clock, the wallet
 * services a hint may name, the crop seasons, and whether Pakistan's own
 * occasions apply. Nothing here changes a stored figure.
 *
 * @property code ISO 3166-1 alpha-2, the key kept in the profile.
 * @property dialing The calling code, digits only.
 * @property currencySign What [Currency] prints; one of [Currency.CHOICES].
 * @property currencyDecimals How many decimals the currency's smallest unit has.
 * @property taxIdName What the shop's tax registration is called on a sheet; blank = the language's "Tax No.".
 * @property weekStart [Calendar.MONDAY] and friends.
 * @property weeklyOff The usual closed day, for the hours poster.
 * @property calendar The calendar most shops there date by.
 * @property clock24 Whether the clock is written 15:30 rather than 3:30 PM.
 * @property wallets Mobile-wallet services, for hints only.
 * @property seasons Whether Rabi/Kharif crop seasons apply (the agri trade's).
 * @property pakistan Whether Pakistan's own content (the 14 August poster) applies.
 */
enum class ShopCountry(
    val code: String,
    val dialing: String,
    val currencySign: String,
    val currencyDecimals: Int,
    val taxIdName: String,
    val weekStart: Int,
    val weeklyOff: Int,
    val calendar: ShopCalendar.Kind,
    val clock24: Boolean,
    val wallets: String,
    val seasons: Boolean = false,
    val pakistan: Boolean = false
) {
    PAKISTAN("PK", "92", "Rs", 2, "NTN / STRN", Calendar.MONDAY, Calendar.SUNDAY, ShopCalendar.Kind.GREGORIAN, false, "JazzCash, EasyPaisa", seasons = true, pakistan = true),
    INDIA("IN", "91", "₹", 2, "GSTIN", Calendar.MONDAY, Calendar.SUNDAY, ShopCalendar.Kind.GREGORIAN, false, "UPI, PhonePe, Paytm", seasons = true),
    BANGLADESH("BD", "880", "৳", 2, "BIN", Calendar.SUNDAY, Calendar.FRIDAY, ShopCalendar.Kind.GREGORIAN, false, "bKash, Nagad, Rocket"),
    SAUDI_ARABIA("SA", "966", "SAR", 2, "VAT No.", Calendar.SUNDAY, Calendar.FRIDAY, ShopCalendar.Kind.HIJRI, false, "STC Pay, mada"),
    UAE("AE", "971", "AED", 2, "TRN", Calendar.MONDAY, Calendar.SUNDAY, ShopCalendar.Kind.GREGORIAN, false, "e& money, Payit"),
    QATAR("QA", "974", "QAR", 2, "TIN", Calendar.SUNDAY, Calendar.FRIDAY, ShopCalendar.Kind.GREGORIAN, false, "Ooredoo Money"),
    OMAN("OM", "968", "OMR", 3, "VATIN", Calendar.SUNDAY, Calendar.FRIDAY, ShopCalendar.Kind.GREGORIAN, false, "Thawani"),
    KUWAIT("KW", "965", "KWD", 3, "Tax No.", Calendar.SUNDAY, Calendar.FRIDAY, ShopCalendar.Kind.GREGORIAN, false, "KNET"),
    BAHRAIN("BH", "973", "BHD", 3, "VAT No.", Calendar.SUNDAY, Calendar.FRIDAY, ShopCalendar.Kind.GREGORIAN, false, "BenefitPay"),
    EGYPT("EG", "20", "EGP", 2, "Tax ID", Calendar.SATURDAY, Calendar.FRIDAY, ShopCalendar.Kind.GREGORIAN, false, "Vodafone Cash, InstaPay"),
    IRAN("IR", "98", "IRR", 0, "Economic Code", Calendar.SATURDAY, Calendar.FRIDAY, ShopCalendar.Kind.JALALI, true, "Shetab card"),
    AFGHANISTAN("AF", "93", "AFN", 2, "TIN", Calendar.SATURDAY, Calendar.FRIDAY, ShopCalendar.Kind.JALALI, false, "HesabPay, M-Paisa"),
    INDONESIA("ID", "62", "Rp", 0, "NPWP", Calendar.MONDAY, Calendar.SUNDAY, ShopCalendar.Kind.GREGORIAN, true, "GoPay, OVO, DANA, QRIS"),
    MALAYSIA("MY", "60", "RM", 2, "SST No.", Calendar.MONDAY, Calendar.SUNDAY, ShopCalendar.Kind.GREGORIAN, false, "Touch 'n Go, DuitNow"),
    UNITED_KINGDOM("GB", "44", "£", 2, "VAT No.", Calendar.MONDAY, Calendar.SUNDAY, ShopCalendar.Kind.GREGORIAN, true, "PayPal"),
    UNITED_STATES("US", "1", "$", 2, "EIN", Calendar.SUNDAY, Calendar.SUNDAY, ShopCalendar.Kind.GREGORIAN, false, "Zelle, Venmo, Cash App"),
    CANADA("CA", "1", "CA$", 2, "GST/HST No.", Calendar.SUNDAY, Calendar.SUNDAY, ShopCalendar.Kind.GREGORIAN, false, "Interac e-Transfer"),
    AUSTRALIA("AU", "61", "A$", 2, "ABN", Calendar.MONDAY, Calendar.SUNDAY, ShopCalendar.Kind.GREGORIAN, false, "PayID"),
    NIGERIA("NG", "234", "₦", 2, "TIN", Calendar.MONDAY, Calendar.SUNDAY, ShopCalendar.Kind.GREGORIAN, false, "OPay, PalmPay"),
    KENYA("KE", "254", "KSh", 2, "KRA PIN", Calendar.MONDAY, Calendar.SUNDAY, ShopCalendar.Kind.GREGORIAN, false, "M-Pesa"),
    SOUTH_AFRICA("ZA", "27", "R", 2, "VAT No.", Calendar.MONDAY, Calendar.SUNDAY, ShopCalendar.Kind.GREGORIAN, false, "SnapScan"),
    TURKEY("TR", "90", "₺", 2, "VKN", Calendar.MONDAY, Calendar.SUNDAY, ShopCalendar.Kind.GREGORIAN, true, "Papara"),
    // 31 Oct 2026, the countries of the nine languages that were missing: an Iraqi or Moroccan shop was
    // taken for a Saudi one (SAR, +966, Hijri). The week and weekly off are from Wikipedia's "Workweek and
    // weekend"; a blank tax name prints the language's own "Tax No.". IQD, LBP, SYP and YER print no
    // decimals (their sub-units are not used at a counter), as IRR.
    IRAQ("IQ", "964", "IQD", 0, "", Calendar.SUNDAY, Calendar.FRIDAY, ShopCalendar.Kind.GREGORIAN, false, "ZainCash"),
    JORDAN("JO", "962", "JOD", 3, "", Calendar.SUNDAY, Calendar.FRIDAY, ShopCalendar.Kind.GREGORIAN, false, "CliQ"),
    LEBANON("LB", "961", "LBP", 0, "", Calendar.MONDAY, Calendar.SUNDAY, ShopCalendar.Kind.GREGORIAN, false, ""),
    SYRIA("SY", "963", "SYP", 0, "", Calendar.SUNDAY, Calendar.FRIDAY, ShopCalendar.Kind.GREGORIAN, false, ""),
    PALESTINE("PS", "970", "₪", 2, "", Calendar.SATURDAY, Calendar.FRIDAY, ShopCalendar.Kind.GREGORIAN, false, ""),
    YEMEN("YE", "967", "YER", 0, "", Calendar.SUNDAY, Calendar.FRIDAY, ShopCalendar.Kind.GREGORIAN, false, ""),
    MOROCCO("MA", "212", "MAD", 2, "ICE", Calendar.MONDAY, Calendar.SUNDAY, ShopCalendar.Kind.GREGORIAN, true, ""),
    ALGERIA("DZ", "213", "DZD", 2, "NIF", Calendar.SUNDAY, Calendar.FRIDAY, ShopCalendar.Kind.GREGORIAN, true, ""),
    TUNISIA("TN", "216", "TND", 3, "", Calendar.MONDAY, Calendar.SUNDAY, ShopCalendar.Kind.GREGORIAN, true, ""),
    LIBYA("LY", "218", "LYD", 3, "", Calendar.SUNDAY, Calendar.FRIDAY, ShopCalendar.Kind.GREGORIAN, false, ""),
    SUDAN("SD", "249", "SDG", 2, "", Calendar.SUNDAY, Calendar.FRIDAY, ShopCalendar.Kind.GREGORIAN, false, ""),
    MAURITANIA("MR", "222", "MRU", 2, "", Calendar.MONDAY, Calendar.SUNDAY, ShopCalendar.Kind.GREGORIAN, false, ""),
    NEPAL("NP", "977", "NPR", 2, "PAN", Calendar.SUNDAY, Calendar.SATURDAY, ShopCalendar.Kind.GREGORIAN, false, "eSewa, Khalti"),
    FIJI("FJ", "679", "FJ$", 2, "", Calendar.MONDAY, Calendar.SUNDAY, ShopCalendar.Kind.GREGORIAN, false, "M-PAiSA"),
    TAJIKISTAN("TJ", "992", "TJS", 2, "", Calendar.MONDAY, Calendar.SUNDAY, ShopCalendar.Kind.GREGORIAN, true, ""),
    /** Anywhere else: no calling code assumed, so a number is used as typed. */
    OTHER("", "", "Rs", 2, "Tax ID", Calendar.MONDAY, Calendar.SUNDAY, ShopCalendar.Kind.GREGORIAN, false, "");

    /**
     * Whether the country is a member state of the Organisation of Islamic Cooperation (Wikipedia, "Member states of the
     * OIC", checked 12 Nov 2026): where a poster's opening
     * hours offer the Friday-prayer break by default (13 Nov 2026: a shop in India or Fiji was given a "Friday prayers
     * 1:00 – 2:30" row it had to find and switch off; there the owner who wants it switches it on). Hudhud's salaam read this list
     * until 22 Dec 2026; it is [GreetingStyle]'s now (BC-1590: a person's faith is not his shop's country).
     */
    val oic: Boolean get() = this in OIC_MEMBERS

    /** Gold and silver are quoted by the tola in Pakistan, India, Bangladesh, Afghanistan and Nepal; by the gram elsewhere. */
    val tola: Boolean get() = this == PAKISTAN || this == INDIA || this == BANGLADESH || this == AFGHANISTAN || this == NEPAL

    /** The country's own name, in the app's language, from the JDK's locale data. */
    fun displayName(locale: Locale): String =
        if (code.isEmpty()) "" else Locale("", code).getDisplayCountry(locale).ifBlank { code }

    companion object {
        /** The app's countries that are members of the OIC. */
        private val OIC_MEMBERS = setOf(
            PAKISTAN, BANGLADESH, SAUDI_ARABIA, UAE, QATAR, OMAN, KUWAIT, BAHRAIN, EGYPT, IRAN, AFGHANISTAN, INDONESIA,
            MALAYSIA, TURKEY, NIGERIA, IRAQ, JORDAN, LEBANON, SYRIA, PALESTINE, YEMEN, MOROCCO, ALGERIA, TUNISIA, LIBYA,
            SUDAN, MAURITANIA, TAJIKISTAN
        )

        /** The shop's country now, read with the profile ([refresh] on the phone, FileShopSettings on Windows). */
        @Volatile
        var current: ShopCountry = PAKISTAN

        /** The country a stored key names; Pakistan for a book from before the setting existed. */
        fun of(key: String?): ShopCountry = entries.firstOrNull { it.code == key?.uppercase(Locale.ROOT) } ?: PAKISTAN

        /**
         * The country a new shop starts in. The device's own region when it is
         * one we know (a phone bought in Dhaka says BD); else the first country
         * that prints the shop's chosen currency; else what the language
         * suggests (Hindi → India, Bengali → Bangladesh, Farsi → Iran,
         * Indonesian → Indonesia, Arabic → Saudi Arabia); else Pakistan.
         */
        fun guess(deviceRegion: String?, currency: String?, language: String?): ShopCountry {
            deviceRegion?.uppercase(Locale.ROOT)?.let { r -> entries.firstOrNull { it.code == r }?.let { return it } }
            if (currency != null && currency != Currency.DEFAULT) {
                entries.firstOrNull { it.currencySign == currency }?.let { return it }
            }
            return when (language?.lowercase(Locale.ROOT)?.substringBefore('-')) {
                "hi" -> INDIA
                "bn" -> BANGLADESH
                "fa" -> IRAN
                "id", "in" -> INDONESIA
                "ar" -> SAUDI_ARABIA
                "ne" -> NEPAL
                "tg" -> TAJIKISTAN
                else -> PAKISTAN
            }
        }

        /** The choices a picker offers: the shop's region first, then the rest by name in [locale]. */
        fun choices(locale: Locale): List<ShopCountry> {
            val named = entries.filter { it != OTHER }
            val first = listOf(PAKISTAN, INDIA, BANGLADESH, SAUDI_ARABIA, UAE, IRAN, AFGHANISTAN, INDONESIA)
            return first + named.filter { it !in first }.sortedBy { it.displayName(locale) } + OTHER
        }
    }
}

/**
 * What a sheet calls the shop's tax registration, in [language] (3 Nov 2026 audit, M44). A country's name for it is
 * kept when it is an acronym read as it is (NTN, GSTIN, NPWP, TRN…); a descriptive English phrase ("VAT No.",
 * "Economic Code", "Tax ID") is printed in the sheet's own language instead — an Arabic invoice read "VAT No." and a
 * Farsi one "Economic Code" — as [generic], the language's "Tax No.". Blank: [generic] too.
 */
fun ShopCountry.taxLabelFor(generic: String, language: String = java.util.Locale.getDefault().language): String {
    val name = taxIdName
    if (name.isEmpty()) return generic
    val descriptive = name.any { it == ' ' } && name != "NTN / STRN" && name != "KRA PIN" && name != "GST/HST No."
    return if (descriptive && language != "en") generic else name
}
