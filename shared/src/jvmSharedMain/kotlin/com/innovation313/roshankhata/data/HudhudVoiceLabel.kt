package com.innovation313.roshankhata.data

/**
 * What tells one of the phone's voices from another in Hudhud's voice settings (22 Dec 2026, MIC-13, BC-2452): they were only "Voice 1" to
 * "Voice 6", so the owner had to play each to remember which was which. The phone's engine says two things worth telling, the country
 * the voice speaks as ("ur-PK", "ur-IN") and its grade; a man's or a woman's voice it does not say, so nothing is claimed of that.
 *
 * Only what differs among the voices on show is told: a word every chip carries tells none apart and only makes them longer.
 */
object HudhudVoiceLabel {

    /** The engine's grade in the owner's terms; a normal voice has no word of its own. */
    enum class Grade { HIGH, NORMAL, LOW }

    /** [country] (its two letters) and [grade], each null where it tells nothing. */
    data class Told(val country: String?, val grade: Grade?)

    /** Android's Voice.QUALITY_HIGH and QUALITY_LOW (400, 200; 300 is normal, 500 very high). */
    private const val HIGH_FROM = 400
    private const val LOW_TO = 200

    fun grade(quality: Int): Grade = when {
        quality >= HIGH_FROM -> Grade.HIGH
        quality <= LOW_TO -> Grade.LOW
        else -> Grade.NORMAL
    }

    /** For each voice on show, in order: its country's letters and the engine's quality in, what its chip says besides its number out. */
    fun of(voices: List<Pair<String, Int>>): List<Told> {
        val countries = voices.map { it.first.trim().uppercase(java.util.Locale.ROOT) }
        val grades = voices.map { grade(it.second) }
        val byCountry = countries.distinct().size > 1
        val byGrade = grades.distinct().size > 1
        return voices.indices.map { i ->
            Told(
                countries[i].takeIf { byCountry && it.isNotEmpty() },
                grades[i].takeIf { byGrade && it != Grade.NORMAL }
            )
        }
    }
}
