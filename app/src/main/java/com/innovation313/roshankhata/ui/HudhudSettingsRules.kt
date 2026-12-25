package com.innovation313.roshankhata.ui

/**
 * What Hudhud's settings page decides, without Android, so a plain test holds it (23 Dec 2026, HudhudSettingsRulesTest): what is
 * said of how he listens for every state of the phone, which of the phone's voices are shown, and the name he keeps for the owner.
 */
object HudhudSettingsRules {

    /** What the phone can hear on its own. */
    enum class Ears {
        /** No speech service on the phone at all. */
        NO_SERVICE,
        /** The app may not use the microphone. */
        NO_MIC,
        /** The language is on the phone. */
        READY,
        /** The phone can download the language. */
        NEEDS_PACK,
        /** The phone does not have the language and cannot get it. */
        NONE_HERE,
        /** A phone that hears by itself but cannot say beforehand which languages (Android 12). */
        CANNOT_SAY
    }

    /** The one sentence told; each is a string of the app's. */
    enum class Line { NO_SERVICE, ALLOW, ALLOW_BOX, READY, PACK_STARTED, LOCAL_PACK, LOCAL_NONE, ASK_ONCE, LOCAL_TRY, ONLINE_PACK, ONLINE }

    /** The button under it. */
    enum class Button { NONE, ALLOW, DOWNLOAD }

    /** [google]: his listening goes to Google's online recogniser on this phone now, so the page says so where the choice is made. */
    data class Listening(val line: Line, val button: Button, val google: Boolean = false)

    /**
     * How he listens. [mode] is the owner's choice: until a yes he stays on this phone ([ListenChoice.phoneOnly]), so the voice-search
     * box and the internet are never named then. [packAsked]: the download was started from this page and is not in yet.
     */
    fun listening(ears: Ears, mode: ListenChoice.Mode, packAsked: Boolean = false): Listening {
        val phoneOnly = ListenChoice.phoneOnly(mode)
        return when (ears) {
            Ears.NO_SERVICE -> Listening(Line.NO_SERVICE, Button.NONE)
            Ears.NO_MIC -> Listening(if (phoneOnly) Line.ALLOW else Line.ALLOW_BOX, Button.ALLOW)
            Ears.READY -> Listening(Line.READY, Button.NONE)
            Ears.NEEDS_PACK -> when {
                packAsked -> Listening(Line.PACK_STARTED, Button.NONE, google = !phoneOnly)
                phoneOnly -> Listening(Line.LOCAL_PACK, Button.DOWNLOAD)
                else -> Listening(Line.ONLINE_PACK, Button.DOWNLOAD, google = true)
            }
            Ears.CANNOT_SAY -> Listening(if (phoneOnly) Line.LOCAL_TRY else Line.ONLINE, Button.NONE, google = !phoneOnly)
            Ears.NONE_HERE -> when (mode) {
                ListenChoice.Mode.PHONE -> Listening(Line.LOCAL_NONE, Button.NONE)
                // Nothing chosen yet: the microphone still works, by asking once (D10).
                ListenChoice.Mode.UNDECIDED -> Listening(Line.ASK_ONCE, Button.NONE)
                ListenChoice.Mode.ONLINE -> Listening(Line.ONLINE, Button.NONE, google = true)
            }
        }
    }

    /**
     * The voices shown: the first [max], and always the [chosen] one. He speaks in it wherever it stands in the phone's list, so a page
     * without it would tick another voice than the one heard.
     */
    fun <T> shown(all: List<T>, max: Int, chosen: (T) -> Boolean): List<T> {
        val first = all.take(max)
        if (first.any(chosen)) return first
        val his = all.firstOrNull(chosen) ?: return first
        return first.dropLast(1) + his
    }

    /** The keys of his voice in the phone's "hudhud" preferences, whole and by their beginning (one for each language). */
    private val VOICE_KEYS = setOf("voice_style", "voice_pace", "bird_calls")
    private val VOICE_KEYS_PER_LANGUAGE = listOf("voice_name_", "name_way_", "pron_way_")

    /** Whether "bring back the original voice settings" forgets [key]. Everything else he was told or asked stays as it is. */
    fun isVoice(key: String): Boolean = key in VOICE_KEYS || VOICE_KEYS_PER_LANGUAGE.any { key.startsWith(it) }

    /** The name he calls the owner by: one line, single spaces, at most [max] letters and never half of one; null when nothing is left. */
    fun name(typed: String?, max: Int): String? {
        val clean = typed?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
        if (clean.isEmpty()) return null
        val cut = if (clean.length > max) clean.take(max) else clean
        return (if (cut.last().isHighSurrogate()) cut.dropLast(1) else cut).trim().takeIf { it.isNotEmpty() }
    }
}
