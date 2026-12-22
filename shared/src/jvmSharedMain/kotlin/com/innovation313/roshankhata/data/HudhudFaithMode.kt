package com.innovation313.roshankhata.data

/**
 * How much of the faith's content Hudhud shows on this device (22 Dec 2026, BC-1589; the owner: it is introduced gradually and never
 * imposed). A matter of faith asked for by its own words is answered in every mode; what changes is what is shown to somebody who
 * did not ask, and whose words the answer speaks in.
 *
 * Kept on the device alone: the phone's own "hudhud" preferences (HudhudPrefs) and the computer's app.properties (AppPrefs), never in the
 * book's settings, a backup or live sync — what somebody believes is nobody else's to read (FaithPrefsNotInBackupTest). Per
 * device, not per shop. Never set by the shop's country, its language or anything else he can see: only by the owner's own tap.
 */
enum class FaithMode {
    /** Every new install: no Personal tab, the time of day's greeting (Pakistan keeps its salaam), plain small talk, answers in attributed words. */
    QUIET,
    /** The Personal tab is shown; the answers stay in attributed words ("In Islam, …"). */
    REVEALED,
    /** Everything the owner first built: the salaam everywhere, the warm small talk, the devotional wording and the credit line. */
    FULL;

    /** The Personal tab (the phone) and the Personal pill (the computer) are shown. */
    val showsPersonal: Boolean get() = this != QUIET
    /** He speaks as a believer: the owner's own wording of 14 Nov 2026. */
    val devotional: Boolean get() = this == FULL

    companion object {
        /** The mode a stored key names; [QUIET] when none was ever chosen or the key is not known. */
        fun of(key: String?): FaithMode = entries.firstOrNull { it.name == key } ?: QUIET
    }
}

/** How he greets first (22 Dec 2026, BC-1590): the salaam, or the time of day's own greeting. A salaam said to him is always returned. */
enum class GreetingStyle {
    TIME_OF_DAY, SALAAM;

    companion object {
        /** Pakistan keeps "Assalam-o-Alaikum" (the owner's rule, 12 Nov 2026); elsewhere it is said only when the owner chose [FaithMode.FULL]. */
        fun of(country: ShopCountry, mode: FaithMode): GreetingStyle =
            if (country == ShopCountry.PAKISTAN || mode == FaithMode.FULL) SALAAM else TIME_OF_DAY
    }
}

/**
 * What the shop's customers see, by the same choice (22 Dec 2026, BC-2450; the owner: "posters and customer messages follow the faith
 * choice"). Pakistan keeps what it had in every mode, as [GreetingStyle] does. Elsewhere a message made by the app opens without the
 * salaam and says no "InshaAllah" until the owner chose [FaithMode.FULL], and the posters of Eid, Ramazan and Jumma are offered once
 * he let such matters be shown ([FaithMode.showsPersonal]). The words he typed himself are never touched. Screens ask through
 * HudhudPrefs (the phone) and DeskFaith (the computer), so none of them learns the choice itself.
 */
object CustomerFaith {
    /** A message to a customer may use the words of faith. */
    fun words(country: ShopCountry, mode: FaithMode): Boolean = GreetingStyle.of(country, mode) == GreetingStyle.SALAAM

    /** The posters of the faith's own days are offered. */
    fun posters(country: ShopCountry, mode: FaithMode): Boolean = country == ShopCountry.PAKISTAN || mode.showsPersonal
}
