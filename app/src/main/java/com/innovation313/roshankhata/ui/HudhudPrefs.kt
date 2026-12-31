package com.innovation313.roshankhata.ui

import android.content.Context
import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.data.CustomerFaith
import com.innovation313.roshankhata.data.DayMath
import com.innovation313.roshankhata.data.FaithMode
import com.innovation313.roshankhata.data.HudhudMoments
import com.innovation313.roshankhata.data.HudhudPace
import com.innovation313.roshankhata.data.HudhudPronounce
import com.innovation313.roshankhata.data.ShopCountry

/**
 * What the owner chose for Hudhud on this phone (13 Nov 2026), in the sheet's own preferences ("hudhud"): how he
 * speaks, which of the phone's voices, what he calls the owner, and whether the owner said no to the microphone.
 * Kept on the phone only — never in the book, a backup or live sync: a name and a voice are this phone's matter.
 */
object HudhudPrefs {

    private const val PREFS = "hudhud"
    private const val KEY_STYLE = "voice_style"
    private const val KEY_VOICE_NAME = "voice_name_"
    private const val KEY_CALL_ME = "call_me"
    private const val KEY_MIC_DENIED = "mic_denied"
    private const val KEY_HELLO_DAY = "hello_day"
    private const val KEY_NAME_WAY = "name_way_"
    private const val KEY_PACE = "voice_pace"
    private const val KEY_PRIVACY_TOLD = "privacy_told"
    private const val KEY_CHIRPS = "bird_calls"
    private const val KEY_PRON_WAY = "pron_way_"
    private const val KEY_LESS = "guest_less"
    private const val KEY_GUEST_DAY = "guest_day_"
    private const val KEY_FAITH = "faith_mode"
    private const val KEY_FAITH_OFFER = "faith_offer_told"
    /** One "slower" or "faster" (14 Nov 2026): a tenth of his pace, kept between 0.6 and 1.5 of the style's own ([HudhudPace]). */
    const val PACE_STEP = HudhudPace.STEP

    /** The longest name he is given to say. */
    const val CALL_ME_MAX = 30

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** What he calls the owner, as typed ("Ali bhai"); null when nothing was given. */
    fun callMe(context: Context): String? =
        prefs(context).getString(KEY_CALL_ME, null)?.trim()?.takeIf { it.isNotEmpty() }

    fun setCallMe(context: Context, name: String?) {
        val kept = HudhudSettingsRules.name(name, CALL_ME_MAX)
        prefs(context).edit().apply { if (kept == null) remove(KEY_CALL_ME) else putString(KEY_CALL_ME, kept) }.apply()
    }

    /** The voice he came with (23 Dec 2026): style, pace, voices, ways of saying a word and bird calls forgotten; nothing else is touched. */
    fun resetVoice(context: Context) {
        val p = prefs(context)
        val his = p.all.keys.filter { HudhudSettingsRules.isVoice(it) }
        p.edit().apply { his.forEach { remove(it) } }.apply()
    }

    /** The phone's voice chosen for [language] (the voice's own name), or null for the best one there is. */
    fun voiceName(context: Context, language: String): String? =
        prefs(context).getString(KEY_VOICE_NAME + language, null)

    fun setVoiceName(context: Context, language: String, name: String?) {
        prefs(context).edit().apply {
            if (name == null) remove(KEY_VOICE_NAME + language) else putString(KEY_VOICE_NAME + language, name)
        }.apply()
    }

    fun style(context: Context): HudhudStyle =
        prefs(context).getString(KEY_STYLE, null)?.let { s -> HudhudStyle.values().firstOrNull { it.name == s } }
            ?: HudhudStyle.PROFESSIONAL

    fun setStyle(context: Context, style: HudhudStyle) {
        prefs(context).edit().putString(KEY_STYLE, style.name).apply()
    }

    /**
     * How he says his own name in [language]'s voice (13 Nov 2026, the owner: "apna naam bhi sahi tarah nahi bolta"):
     * which of [com.innovation313.roshankhata.data.HudhudSay.nameWays] the owner chose; null for the first.
     */
    fun nameWay(context: Context, language: String): Int? =
        prefs(context).getInt(KEY_NAME_WAY + language, -1).takeIf { it >= 0 }

    fun setNameWay(context: Context, language: String, way: Int) {
        prefs(context).edit().putInt(KEY_NAME_WAY + language, way).apply()
    }

    /**
     * Which of [HudhudPronounce.ways] the owner kept for [word] in [language] (14 Nov 2026, the owner: "Alhamdulillah ki
     * pronunciation sahi nahi"): chosen by ear in the voice settings, as his name's way is; the first until then.
     */
    fun wayOf(context: Context, word: HudhudPronounce.Word, language: String): Int =
        prefs(context).getInt(KEY_PRON_WAY + word.name + "_" + language, 0).coerceAtLeast(0)

    fun setWayOf(context: Context, word: HudhudPronounce.Word, language: String, way: Int) {
        prefs(context).edit().putInt(KEY_PRON_WAY + word.name + "_" + language, way).apply()
    }

    /**
     * His bird calls. Off unless the owner switches them on (25 Dec 2026, BC-3905, his recording: "har dafa baat karne se pehle seeti").
     * A new key, so a phone that had them on by the cartoon style, or from before, is quiet too.
     */
    fun chirps(context: Context): Boolean = prefs(context).getBoolean(KEY_CHIRPS, false)

    fun setChirps(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean(KEY_CHIRPS, on).apply()
    }

    /** The owner asked to see less of him on the other screens ([HudhudGuest], 31 Dec 2026); off until he does. */
    fun less(context: Context): Boolean = prefs(context).getBoolean(KEY_LESS, false)

    fun setLess(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean(KEY_LESS, on).apply()
    }

    /** The day he last came to [place], one he comes to once a day; 0 before the first. */
    fun guestDay(context: Context, place: HudhudMoments.Place): Long = prefs(context).getLong(KEY_GUEST_DAY + place.name, 0L)

    fun setGuestDay(context: Context, place: HudhudMoments.Place, day: Long) {
        prefs(context).edit().putLong(KEY_GUEST_DAY + place.name, day).apply()
    }

    /** Whether he has yet told the owner, once, that the book stays on this phone (14 Nov 2026). */
    fun privacyDue(context: Context): Boolean = !prefs(context).getBoolean(KEY_PRIVACY_TOLD, false)

    fun privacyTold(context: Context) {
        prefs(context).edit().putBoolean(KEY_PRIVACY_TOLD, true).apply()
    }

    /**
     * How much of the faith's content he shows on this phone (22 Dec 2026, [FaithMode]): [FaithMode.QUIET] until the owner himself
     * chooses otherwise in the voice settings or on the one quiet offer. Here and nowhere else: never in the book, a backup or sync.
     */
    fun faithMode(context: Context): FaithMode = FaithMode.of(prefs(context).getString(KEY_FAITH, null))

    fun setFaithMode(context: Context, mode: FaithMode) {
        prefs(context).edit().putString(KEY_FAITH, mode.name).apply()
    }

    /** Whether a message to a customer may use the words of faith, and whether the faith's own posters are offered ([CustomerFaith]). */
    fun customerFaithWords(context: Context): Boolean = CustomerFaith.words(ShopCountry.current, faithMode(context))
    fun faithPosters(context: Context): Boolean = CustomerFaith.posters(ShopCountry.current, faithMode(context))

    /** Whether the one line that the Personal tab can be shown is still to be said (once on this phone, after a matter of faith was asked). */
    fun faithOfferDue(context: Context): Boolean = !prefs(context).getBoolean(KEY_FAITH_OFFER, false)

    fun faithOfferTold(context: Context) {
        prefs(context).edit().putBoolean(KEY_FAITH_OFFER, true).apply()
    }

    /**
     * How much faster or slower than his style he speaks, asked of him ("ahista bolo") or set on the voice settings'
     * slider: 1 is the style's own pace. Always on one of the slider's steps ([HudhudPace.snap]), so the slider never
     * gets a pace it refuses.
     */
    fun pace(context: Context): Float = HudhudPace.snap(prefs(context).getFloat(KEY_PACE, 1f))

    fun setPace(context: Context, pace: Float) {
        prefs(context).edit().putFloat(KEY_PACE, HudhudPace.snap(pace)).apply()
    }

    /** The owner said no to the microphone: a card with "Allow" stands in its place, and he is not asked again by himself. */
    fun micDenied(context: Context): Boolean = prefs(context).getBoolean(KEY_MIC_DENIED, false)

    fun setMicDenied(context: Context, denied: Boolean) {
        prefs(context).edit().putBoolean(KEY_MIC_DENIED, denied).apply()
    }

    /** His greeting is said aloud once a day, the first time his sheet opens. */
    fun helloDue(context: Context, now: Long = System.currentTimeMillis()): Boolean =
        prefs(context).getLong(KEY_HELLO_DAY, Long.MIN_VALUE) != DayMath.dayNumber(now)

    fun helloSaid(context: Context, now: Long = System.currentTimeMillis()) {
        prefs(context).edit().putLong(KEY_HELLO_DAY, DayMath.dayNumber(now)).apply()
    }
}

/**
 * How Hudhud speaks (13 Nov 2026, the owner: "Naram, Josh wala, Sanjeeda", and later the same day "professional
 * sound"): the phone's own voice at a pace and a pitch. Professional is the phone's voice as it is, and the one he
 * starts with; gentle a little slower; lively a little quicker and brighter; serious slower and deeper; cartoon quick
 * and high, with his bird calls (14 Nov 2026, the owner: "cartoonish, interacting awaaz"). Kept by name (an enum's name
 * survives the shrinker).
 */
enum class HudhudStyle(val rate: Float, val pitch: Float, val label: Int) {
    PROFESSIONAL(1.0f, 1.0f, R.string.hudhud_style_professional),
    GENTLE(0.95f, 1.0f, R.string.hudhud_style_gentle),
    LIVELY(1.08f, 1.15f, R.string.hudhud_style_lively),
    SERIOUS(0.9f, 0.86f, R.string.hudhud_style_serious),
    CARTOON(1.1f, 1.5f, R.string.hudhud_style_cartoon)
}
