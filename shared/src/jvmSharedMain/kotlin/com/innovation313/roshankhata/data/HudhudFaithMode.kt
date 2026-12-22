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
