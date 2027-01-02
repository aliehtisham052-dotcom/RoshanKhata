package com.innovation313.roshankhata.data

/**
 * What a sentence means, as the understanding model reads it (2 Jan 2027): fields, never a figure and never an entry. The words of each
 * field are the model's own ([DOORS] and the rest, in its order), so a change of the model file that moves them is caught by its header.
 *
 * [door] BOOK is a question over the book, answered by [BookEngine]; DO is an entry to write (the app's own form, never saved here);
 * HELP, TERM, TALK and OUTSIDE are a page, a business idea, talk, or something outside the app, told by [card].
 */
data class Meaning(
    val door: String, val about: String = "none", val want: String = "none", val pick: String = "none",
    val side: String = "none", val not: Boolean = false, val `when`: String = "none",
    /** Which page, idea or kind of talk ("faq_backup", "K105", "t_salaam", "r_photo"); null for the book and for an entry. */
    val card: String? = null
) {
    /** One reading with the share of certainty it carries among all the readings (0..1). */
    data class Read(val meaning: Meaning, val p: Float)

    /**
     * What the model makes of one sentence inside a talk: [reads] the likeliest first (at most six, never two with the same answer),
     * [act] what the sentence does to the talk before it ("new", "yes", "no", "no_but", "change", "more", "pick", "again", "stop"),
     * [tone] "calm", "angry", "sad", "happy" or "hurry", and [vector] the sentence's own place, kept for a shop's sayings.
     */
    class Reading(val reads: List<Read>, val act: String, val tone: String, val vector: FloatArray)

    companion object {
        val DOORS = "book help do term talk outside".split(" ")
        val ABOUTS = "none balance payment sale purchase stock expiry price expense cash profit cheque instalment return staff order scheme customer promise".split(" ")
        val WANTS = "none amount quantity count date who which list rate yesno compare reason".split(" ")
        val PICKS = "none most least first last".split(" ")
        val SIDES = "none in out".split(" ")
        val WHENS = "none today yesterday this_week last_week this_month last_month this_year last_year season other".split(" ")
    }
}

/** The names the shop itself has written: [MeaningReader] puts a plain known word in a name's place, so the name cannot mislead the reading. */
class ShopNames(val people: List<String>, val goods: List<String>, val companies: List<String>, val villages: List<String>, val staff: List<String>)
