package com.innovation313.roshankhata.data

/**
 * Reads a sentence with the shop's own names covered (2 Jan 2027). The model knows the goods and people of its lessons; a name it never met
 * can pull a question over to another subject ("monthly tuition" read as a page of help). So where the sentence holds a name this shop has
 * written, a plain word of the same kind from the lessons stands in its place while it is read. The name itself goes back to the caller.
 *
 * Make a new one when the shop's names change; the [model] stays the same one.
 */
class MeaningReader(private val model: MeaningModel, names: ShopNames) {

    enum class Kind { PERSON, STAFF, COMPANY, GOODS, VILLAGE }

    /** A name of the shop's found in the sentence: [name] as the shop wrote it, [said] as the sentence has it, [at] its place there. */
    data class Found(val kind: Kind, val name: String, val said: String, val at: IntRange)

    /** A reading, the shop's names found in the words said now, and the sentence as the model was given it ([readAs]). */
    class Named(val reading: Meaning.Reading, val found: List<Found>, val readAs: String)

    private val cover = NameCover(names, model.known, model.asked)

    /** [role]: "customer", "supplier", "staff", or nothing when the talk is about nobody in particular. */
    fun read(text: String, previous: String = "", offered: String = "", role: String = ""): Meaning.Reading =
        readNamed(text, previous, offered, role).reading

    fun readNamed(text: String, previous: String = "", offered: String = "", role: String = ""): Named {
        val same = NameCover.Standing() // one name has one cover through the whole talk
        val now = cover.over(text, same)
        val reading = model.read(now.text, cover.over(previous, same).text, cover.over(offered, same).text, role)
        return Named(reading, now.found, now.text)
    }
}

/**
 * Finds a shop's names in a sentence and puts taught words in their place. Whole words only, the longest name first; letters as
 * [VoiceQuestion.normalise] folds them (case, Urdu and Arabic spellings, marks). A word may carry what its language joins to it: Arabic's
 * article and small words in front, Bengali's endings behind, an English "s".
 *
 * A name that is itself a word of the model's lessons ("Rate", "Milk": [known]), or is made only of their commonest ("Cash sale": [asked]),
 * is left alone: the model knows it, and the sentence nearly always means the word. Goods of such a name are covered only where the sentence says it is a thing with a price or a stock
 * ("rate ka stock", "price of cash").
 */
internal class NameCover(names: ShopNames, known: List<String>, asked: List<String>) {

    class Covered(val text: String, val found: List<MeaningReader.Found>)

    /** Which taught word stands for which name, so two people stay two people and one stays one. */
    class Standing { internal val given = HashMap<String, Int>(); internal val used = HashMap<MeaningReader.Kind, Int>() }

    private class Name(val kind: MeaningReader.Kind, val written: String, val words: List<String>, val common: Boolean)
    private class Word(val from: Int, val to: Int, val plain: String)

    /** By the first word, the longest name first; among equals the order of [MeaningReader.Kind]. */
    private val byFirst: Map<String, List<Name>>

    init {
        val knownWords = known.mapTo(HashSet(known.size * 2)) { VoiceQuestion.normalise(it) }
        val askedWords = asked.mapTo(HashSet(asked.size * 2)) { VoiceQuestion.normalise(it) }
        val all = HashMap<String, MutableList<Name>>()
        fun add(kind: MeaningReader.Kind, list: List<String>) {
            for (n in list) {
                val w = words(n).map { it.plain }
                // "5" or "A" as a name would be found in every sentence; "20-20-20" is a fertiliser.
                if (w.isEmpty() || w.size < 3 && w.sumOf { x -> x.count { it.isLetter() } } < 2) continue
                val own = all.getOrPut(w[0]) { ArrayList(1) }
                if (own.none { it.words == w }) own.add(Name(kind, n.trim(), w, if (w.size == 1) w[0] in knownWords else askedWords.containsAll(w)))
            }
        }
        add(MeaningReader.Kind.PERSON, names.people)
        add(MeaningReader.Kind.STAFF, names.staff)
        add(MeaningReader.Kind.COMPANY, names.companies)
        add(MeaningReader.Kind.GOODS, names.goods)
        add(MeaningReader.Kind.VILLAGE, names.villages)
        for (l in all.values) l.sortByDescending { it.words.size }
        byFirst = all
    }

    private class Hit(val name: Name, val from: Int, val to: Int, val before: String, val after: String)

    fun over(text: String, same: Standing = Standing()): Covered {
        if (byFirst.isEmpty() || text.isBlank()) return Covered(text, emptyList())
        val w = words(text)
        val hits = ArrayList<Hit>()
        var i = 0
        while (i < w.size) {
            val h = at(w, i)
            if (h == null) i++ else { hits.add(h); i = h.to }
        }
        if (hits.isEmpty()) return Covered(text, emptyList())

        val letters = StringBuilder()
        for (k in w.indices) if (hits.none { k >= it.from && k < it.to }) letters.append(w[k].plain)
        val script = script(letters) ?: script(w.joinToString("") { it.plain }) ?: 0
        val out = StringBuilder()
        val found = ArrayList<MeaningReader.Found>()
        var done = 0
        for (h in hits) {
            val from = w[h.from].from
            val to = w[h.to - 1].to
            val taught = TAUGHT.getValue(h.name.kind)[script]
            val turn = same.given.getOrPut(h.name.words.joinToString(" ")) { val n = same.used[h.name.kind] ?: 0; same.used[h.name.kind] = n + 1; n }
            out.append(text, done, from).append(h.before).append(taught[turn % taught.size]).append(h.after)
            found.add(MeaningReader.Found(h.name.kind, h.name.written, text.substring(from, to), from until to))
            done = to
        }
        return Covered(out.append(text, done, text.length).toString(), found)
    }

    /** The longest name that starts at the word [i]. */
    private fun at(w: List<Word>, i: Int): Hit? {
        var best: Hit? = null
        for ((first, before) in fronts(w[i].plain)) {
            // A name of one word may also carry an ending, so its key is the word without it.
            for ((key, after) in ends(first)) for (n in byFirst[key].orEmpty()) {
                val size = n.words.size
                if (i + size > w.size || best != null && best.to - best.from >= size) continue
                if (size > 1 && after.isNotEmpty()) continue
                if ((1 until size - 1).any { w[i + it].plain != n.words[it] }) continue
                val tail = if (size == 1) after else ends(w[i + size - 1].plain).firstOrNull { it.first == n.words[size - 1] }?.second ?: continue
                if (n.common && !(n.kind == MeaningReader.Kind.GOODS && asThing(w, i, i + size))) continue
                best = Hit(n, i, i + size, before, tail)
            }
        }
        return best
    }

    /** "X ka rate", "price of X", "سعر X": the sentence itself says X is a thing. */
    private fun asThing(w: List<Word>, from: Int, to: Int): Boolean {
        fun word(k: Int) = w.getOrNull(k)?.plain
        if (word(to) in OF && word(to + 1) in PRICED) return true
        if (word(from - 1) == "of" && word(from - 2) in PRICED) return true
        return word(from - 1) in PRICED_FIRST
    }

    companion object {
        /** The runs of letters, marks and figures, each folded to one spelling. */
        private fun words(s: String): List<Word> {
            val out = ArrayList<Word>()
            var i = 0
            while (i < s.length) {
                if (!inWord(s[i])) { i++; continue }
                var j = i + 1
                while (j < s.length && inWord(s[j])) j++
                val p = VoiceQuestion.normalise(s.substring(i, j))
                if (p.isNotEmpty()) out.add(Word(i, j, p))
                i = j
            }
            return out
        }

        private fun inWord(c: Char) = c.isLetterOrDigit() || when (Character.getType(c).toByte()) {
            Character.NON_SPACING_MARK, Character.COMBINING_SPACING_MARK, Character.ENCLOSING_MARK, Character.SURROGATE -> true
            else -> false
        }

        private val FRONTS = listOf("وبال", "وال", "بال", "فال", "كال", "لل", "ال", "و", "ب", "ل").map { VoiceQuestion.normalise(it) }
        private val ENDS = listOf("গুলো", "গুলি", "ের", "টার", "টা", "টি", "তে", "কে", "র").map { VoiceQuestion.normalise(it) }

        /** The word itself, then without each small Arabic word in front of it; what is left must still be three letters. */
        private fun fronts(w: String): List<Pair<String, String>> {
            if (w[0] !in '\u0600'..'\u06FF') return listOf(w to "")
            return listOf(w to "") + FRONTS.filter { w.startsWith(it) && w.length - it.length >= 3 }.map { w.substring(it.length) to it }
        }

        private fun ends(w: String): List<Pair<String, String>> = when {
            w[0] in '\u0980'..'\u09FF' -> listOf(w to "") + ENDS.filter { w.endsWith(it) && w.length - it.length >= 2 }.map { w.dropLast(it.length) to it }
            w.length > 4 && w.endsWith("s") && w[0] in 'a'..'z' -> listOf(w to "", w.dropLast(1) to "s")
            else -> listOf(w to "")
        }

        /** 0 Latin, 1 Arabic, 2 Devanagari, 3 Bengali: the one with the most letters; null when there is none. */
        private fun script(s: CharSequence): Int? {
            val n = IntArray(4)
            for (c in s) if (c.isLetter()) when (c) {
                in '\u0600'..'\u077F' -> n[1]++
                in '\u0900'..'\u097F' -> n[2]++
                in '\u0980'..'\u09FF' -> n[3]++
                else -> n[0]++
            }
            return (0..3).maxByOrNull { n[it] }?.takeIf { n[it] > 0 }
        }

        private fun said(s: String) = s.split(' ').mapTo(HashSet()) { VoiceQuestion.normalise(it) }
        private val OF = said("ka ki ke کا کی کے جو جي जا का की के")
        private val PRICED = said("rate price prices stock expiry qeemat keemat bhao ریٹ قیمت اسٹاک سٹاک بھاؤ ایکسپائری اگھ रेट कीमत दाम भाव स्टॉक एक्सपायरी")
        private val PRICED_FIRST = said("harga stok سعر مخزون نرخ")

        /**
         * Words of the model's own lessons, by script as [script] numbers them. Which of them hardly matters: eight taught goods read 26 to 30
         * of 73 questions right, eight taught people 27 to 31 of 49 (2 Jan 2027); that the word is a taught one is what counts (an untaught
         * "monthly tuition" 18 of 130 as it is, 53 covered).
         */
        private val TAUGHT = mapOf(
            MeaningReader.Kind.GOODS to listOf(listOf("urea", "DAP", "zinc"), listOf("یوریا", "چینی", "زنک"), listOf("यूरिया", "चीनी", "जिंक"), listOf("ইউরিয়া", "চিনি", "জিংক")),
            MeaningReader.Kind.PERSON to listOf(listOf("Akbar", "Saleem", "Nadeem"), listOf("اکبر", "سلیم", "ندیم"), listOf("अकबर", "सलीम", "नदीम"), listOf("আকবর", "সেলিম", "নাদিম")),
            MeaningReader.Kind.STAFF to listOf(listOf("Kashif", "Tariq"), listOf("کاشف", "طارق"), listOf("साजिद", "रफीक"), listOf("রফিক", "সুমন")),
            MeaningReader.Kind.COMPANY to listOf(listOf("Engro", "Bayer"), listOf("اینگرو", "بائر"), listOf("टाटा", "बायर"), listOf("স্কয়ার", "বায়ার")),
            MeaningReader.Kind.VILLAGE to listOf(listOf("Kot Ali", "Nizampur"), listOf("کوٹ علی", "نظام پور"), listOf("रामपुर", "सदर"), listOf("রামপুর", "সদর")))
    }
}
