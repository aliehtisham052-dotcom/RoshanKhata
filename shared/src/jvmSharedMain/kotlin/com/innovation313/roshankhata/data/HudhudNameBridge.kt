package com.innovation313.roshankhata.data

import java.text.Normalizer

/**
 * An Arabic-script word (Urdu, Sindhi, Persian, Arabic) against a name written in Latin letters: are they one name?
 * (15 Nov 2026. Whoever holds the phone is told about the person the words name — never about another.)
 *
 * These scripts leave the short vowels unwritten and spell a long one with a letter that is also a consonant, so the two
 * spellings are never letter for letter the same: "بشیر" is Bashir, "عمران" Imran, "مصطفی" Mustafa, "شازیہ" Shazia, "نوید"
 * Naveed. Folding both to one alphabet ([NameSearch.fold]) loses what is needed to tell them apart — a final "ہ" kept as an
 * "h", a "ی" folded to "i" where Latin writes "ai", a "و" that is a "v", an "h" the fold takes for silent — so this reads
 * the letters themselves. The rules, each held by a test of its own:
 *  - the consonants are the same one for one: "ش" is "sh", "خ" "kh", "ث" "s" or "th", "ق" "q" or "k"; "ح" and "ہ" are an
 *    "h" that stays ("Rahim" is "رحیم", "Sohail" "سہیل");
 *  - a short vowel in the Latin spelling has no letter, so any vowel may stand between two consonants ("Umar", "عمر");
 *  - a long vowel that is written ("ا" "ع" "ء", "و" "ی") needs a vowel in the Latin spelling where it is written, and
 *    "ی" one of its own sort (i or e), "و" too (u or o), an "ا" inside a word an "a": "بشیر" is Bashir and neither Bushra nor
 *    Bashar, "بشار" is Bashar and not Bashir (the silent "ا" of the article in "عبداللہ" says nothing). At the end of a word
 *    "ی" may stand for an "a" (Mustafa, Musa, Bushra, Yahya);
 *  - "و" and "ی" are the consonants w, v and y where the Latin spelling has one ("Anwar", "Naveed", "Maryam", "Ilyas"), and
 *    only that at the start of a word: "وسیم" begins with a "w", so "Asim" ("اسیم") is not it;
 *  - a name that begins with a vowel is written with "ا", "آ" or "ع" ("Ahmad" is "احمد"): "حمد" is Hamad, not Ahmad;
 *  - a final "ہ" is an "h" ("Sarah") or a vowel ending, nothing written ("Shazia", "Fatima", "Aamna" — so "آمنہ" is never
 *    Aman: a name that ends on a consonant has no silent letter to say it);
 *  - doubled letters are one ("Abdullah", "Hussain", "Muhammad");
 *  - fewer than three letters is a word, not a name, and any letter that is not known fails the whole word.
 * Not met, on purpose: the Arabic article and "Abdul" and "Abdur" written as one word with the name that follows them, and
 * abbreviations ("Mohd").
 * One more, asked apart ([meetsYouGlide], 25 Nov 2026, BC-350): a Latin spelling that begins with a "u" said "you" (Urea,
 * Uniform, Unilever) is written "یو" in these scripts, a "ی" glide before the "و" ("یوریا", "يوريا"); the plain rules read
 * that "ی" as a "y" the Latin spelling does not have, so a product saved in Latin letters was never met by its Urdu,
 * Sindhi, Persian or Arabic spelling.
 * Pure functions on strings, so a test holds each rule one at a time.
 */
internal object HudhudNameBridge {

    /** Fewest letters (doubled ones counted once) a word needs to be a name: "ام" is a word, "امر" may be a name. */
    const val MIN_LETTERS = 3

    /** Most letters either spelling may have: a longer one is not a name's word, and the search stays small. */
    private const val MAX_ARABIC = 24
    private const val MAX_LATIN = 40

    // The letters the matcher gives a part of its own (everything else is a consonant in [OPTIONS]).
    private const val WAW = 'و'    // و: w or v, or a long u or o
    private const val YEH = 'ی'    // ی: y, or a long i or e (and, at the end of a word, an a)
    private const val HEH = 'ہ'    // ہ: an h; at the end of a word often nothing at all
    private const val ALEF = 'ا'   // ا (hamza seats and alif madda are made this one)
    private const val AIN = 'ع'    // ع
    private const val HAMZA = 'ء'  // ء

    private const val LATIN_VOWELS = "aeiou"

    // What an open stretch of written long vowels needs from the Latin spelling at that place.
    private const val OPEN = 1  // at least one vowel
    private const val IE = 2    // an i or an e (a "ی" was written); at the end of a word an a will do too
    private const val UO = 4    // a u or an o (a "و" was written)
    private const val AA = 8    // an a (an "ا" inside a word was written): "بشار" is Bashar, not Bashir

    /** The masks above are at most 15: sixteen states a letter and a place can be reached in. */
    private const val STATES = 16

    private const val ABD = "عبد"             // عبد
    private const val ALLAH_END = "الہ"       // الہ: the end of "اللہ" once its doubled lam is one

    private val W_OPTIONS = arrayOf("w", "v")
    private val Y_OPTIONS = arrayOf("y")
    private val H_OPTIONS = arrayOf("h")

    /** The Latin letters each consonant of the scripts may be spelt with, the likeliest first. */
    private val OPTIONS: Map<Char, Array<String>> = HashMap<Char, Array<String>>().apply {
        fun add(letters: String, vararg latin: String) {
            for (c in letters) put(c, arrayOf(*latin))
        }
        add("ب", "b")                                  // ب
        add("پ", "p")                                  // پ
        add("تٹط", "t")                      // ت ٹ ط
        add("ث", "s", "th")                            // ث
        add("ج", "j")                                  // ج
        add("چ", "ch")                                 // چ
        add("ح", "h")                                  // ح
        add("خ", "kh", "k")                            // خ
        add("دڈ", "d")                            // د ڈ
        add("ذ", "z", "dh")                            // ذ
        add("رڑ", "r")                            // ر ڑ
        add("ز", "z")                                  // ز
        add("ژ", "zh", "z", "j")                       // ژ
        add("سص", "s")                            // س ص
        add("ش", "sh")                                 // ش
        add("ض", "z", "d")                             // ض
        add("ظ", "z")                                  // ظ
        add("غ", "gh", "g")                            // غ
        add("ف", "f")                                  // ف
        add("ق", "q", "k")                             // ق
        add("ک", "k", "c")                             // ک
        add("گ", "g")                                  // گ
        add("ل", "l")                                  // ل
        add("م", "m")                                  // م
        add("ن", "n")                                  // ن
        // Sindhi's own letters.
        add("ٻ", "b")                                  // ٻ
        add("ڀ", "bh", "b")                            // ڀ
        add("ٽ", "t")                                  // ٽ
        add("ٿ", "th", "t")                            // ٿ
        add("ڊڏ", "d")                            // ڊ ڏ
        add("ڌڍ", "dh", "d")                      // ڌ ڍ
        add("ڙ", "r")                                  // ڙ
        add("ڳ", "g")                                  // ڳ
        add("ڱ", "ng", "n")                            // ڱ
        add("ڄ", "j")                                  // ڄ
        add("ڃ", "ny", "n")                            // ڃ
        add("ڇ", "chh", "ch")                          // ڇ
        add("ڦ", "ph", "f")                            // ڦ
    }

    /** Whether [arabic] (as heard) and [latin] (as saved) are one name. */
    fun meets(arabic: String, latin: String): Boolean = meetsLetters(arabicLetters(arabic), latinLetters(latin))

    /** [meets] on words already put through [arabicLetters] and [latinLetters] (the search does that once per word). */
    fun meetsLetters(a: String, l: String): Boolean {
        if (a.length < MIN_LETTERS || a.length > MAX_ARABIC || l.length < 2 || l.length > MAX_LATIN) return false
        if (a.all { it == WAW || it == YEH || isLongVowel(it) }) return false
        // Most names fail on the first letter: ask that before any room is made for the rest.
        val first = a[0]
        if (isLongVowel(first)) {
            if (!isVowel(l[0])) return false
        } else {
            val opts = consonantOptions(first) ?: return false
            if (opts.none { l.startsWith(it) }) return false
        }
        return Matcher(a, l).run()
    }

    /**
     * A two-letter Arabic-script name against a three-letter Latin one (8 Dec 2026, BC-777): "گل" is Gul, "حق" Haq. [MIN_LETTERS]
     * keeps two-letter words out of [meetsLetters] (most are words, not names), so this is asked apart and only so narrowly: both
     * letters consonants of their own (no و, ی, ہ or long vowel), the Latin spelling exactly consonant, one vowel, consonant. The
     * caller keeps the language's own words away (a word the bank taught is never a name).
     */
    fun meetsTwoLetters(a: String, l: String): Boolean {
        if (a.length != 2 || l.length != 3 || !isVowel(l[1]) || isVowel(l[0]) || isVowel(l[2])) return false
        val first = OPTIONS[a[0]] ?: return false
        val last = OPTIONS[a[1]] ?: return false
        return first.any { it.length == 1 && it[0] == l[0] } && last.any { it.length == 1 && it[0] == l[2] }
    }

    /**
     * A Hindi or Bengali word in Latin letters as it is written, for [meetsLetters] against an Arabic-script spelling (8 Dec 2026,
     * BC-777: "मुनीर" never met "منیر", "हुसैन" never "حسین"): every vowel the script writes as its vowel ("ै" an "ai" and "ौ" an
     * "au", so a "ی" or "و" finds its own sort), "व" a "v", "ह" an "h" that stays, a nukta letter its own sound, and the inherent
     * vowel not written — as Urdu writes no short vowel. Not [NameSearch.fold], which drops an "h" after a consonant and makes
     * "v" a "b". A letter it does not know is left out.
     */
    fun indicLatin(raw: String): String {
        val text = Normalizer.normalize(raw, Normalizer.Form.NFC)
        val sb = StringBuilder(text.length + 4)
        for ((i, c) in text.withIndex()) {
            val nukta = i + 1 < text.length && (text[i + 1] == '\u093C' || text[i + 1] == '\u09BC')
            val s = (if (nukta) INDIC_NUKTA[c] else null) ?: INDIC[c] ?: continue
            sb.append(s)
        }
        return sb.toString()
    }

    /**
     * [indicLatin] with a "ज" or "জ" written with no nukta read as "z" (15 Dec 2026, BC-1182), or null when the word writes none. A
     * sentence loses Hindi's nukta before the name search ([VoiceQuestion.normalise]: "ज़" and "ज" are one word to a listener), so
     * "मुमताज़ का बैलेंस" reached the bridge as "मुमताज" ("mumtaj") and never met "ممتاز"; Bengali has no letter for z and writes it
     * "জ" ("আজিজ" is Aziz). Asked beside [indicLatin], never instead of it: a bare "ज" is j or z, as it is against a Latin spelling
     * (BC-946); a "ज़" written with its nukta stays the z alone.
     */
    fun indicLatinZ(raw: String): String? {
        val text = Normalizer.normalize(raw, Normalizer.Form.NFC)
        var any = false
        val sb = StringBuilder(text.length + 4)
        for ((i, c) in text.withIndex()) {
            val nukta = i + 1 < text.length && (text[i + 1] == '\u093C' || text[i + 1] == '\u09BC')
            if (!nukta && (c == '\u091C' || c == '\u099C')) { sb.append('z'); any = true; continue }
            val s = (if (nukta) INDIC_NUKTA[c] else null) ?: INDIC[c] ?: continue
            sb.append(s)
        }
        return if (any) sb.toString() else null
    }

    private val INDIC: Map<Char, String> = HashMap<Char, String>().apply {
        fun add(letters: String, vararg latin: String) {
            for ((i, c) in letters.withIndex()) put(c, latin[i])
        }
        // Hindi: vowels, vowel signs, then consonants.
        add("अआइईउऊएऐओऔ", "a", "a", "i", "i", "u", "u", "e", "ai", "o", "au")
        add("ािीुूेैोौंँ", "a", "i", "i", "u", "u", "e", "ai", "o", "au", "n", "n")
        add("कखगघङचछजझञ", "k", "kh", "g", "gh", "n", "ch", "chh", "j", "jh", "n")
        add("टठडढणतथदधन", "t", "th", "d", "dh", "n", "t", "th", "d", "dh", "n")
        add("पफबभमयरलवशषसह", "p", "f", "b", "bh", "m", "y", "r", "l", "v", "sh", "sh", "s", "h")
        // The open vowels of English words ("लॉन" lawn, "बैट"), BC-2984.
        add("\u0911\u090D\u0949\u0945", "o", "e", "o", "e")
        // Bengali.
        add("অআইঈউঊএঐওঔ", "a", "a", "i", "i", "u", "u", "e", "ai", "o", "au")
        add("ািীুূেৈোৌংঁ", "a", "i", "i", "u", "u", "e", "ai", "o", "au", "n", "n")
        add("কখগঘঙচছজঝঞ", "k", "kh", "g", "gh", "n", "ch", "chh", "j", "jh", "n")
        add("টঠডঢণতথদধন", "t", "th", "d", "dh", "n", "t", "th", "d", "dh", "n")
        add("পফবভমযরলশষসহ", "p", "f", "b", "bh", "m", "j", "r", "l", "sh", "sh", "s", "h")
        put('ৎ', "t")
    }

    private val INDIC_NUKTA: Map<Char, String> = mapOf(
        'क' to "q", 'ख' to "kh", 'ग' to "gh", 'ज' to "z", 'ड' to "r", 'ढ' to "rh", 'फ' to "f",
        'ড' to "r", 'ঢ' to "rh", 'য' to "y"
    )

    /**
     * Whether [a] (letters of an Arabic-script word) is [l] (a Latin spelling's letters) said with the "you" glide that these
     * scripts write before a first "u" (25 Nov 2026, BC-350): "یوریا" is Urea, "یونیفارم" Uniform. Only a word that begins
     * "یو", only against a Latin spelling that begins "u" or "eu" (Euro), and only with three letters or more after the
     * glide: "یوں" (thus) and "یوم" (day) are never "Un" or "Uma". A word spelt so writes its vowels: after the "یو" it has
     * another long vowel ("یوریا", "یونیفارم", "یورو"); Arabic's verbs that begin "يو" write none ("يوجد", there is; "يولد",
     * "يوصل"), so they are never a product (BC-350). The rest is read by the very rules of [meetsLetters], from the "و" on.
     */
    fun meetsYouGlide(a: String, l: String): Boolean {
        if (a.length < 2 || a[0] != YEH || a[1] != WAW || a.length - 1 < MIN_LETTERS || a.length > MAX_ARABIC) return false
        if (l.length < 2 || l.length > MAX_LATIN || !(l[0] == 'u' || l.startsWith("eu"))) return false
        val rest = a.substring(2)
        if (rest.none { it == WAW || it == YEH || isLongVowel(it) }) return false
        if (a.substring(1).all { it == WAW || it == YEH || isLongVowel(it) }) return false
        return Matcher(a, l).run(1)
    }

    /**
     * The letters of an Arabic-script word as the matcher reads them: the marks (vowel signs, shadda, the superscript alef,
     * tatweel, joiners), digits and anything that is not a letter gone; every form of a letter made the one Urdu form
     * (ي ى ئ ے → ی, ك → ک, ه ة ۃ ھ → ہ, أ إ آ ٱ → ا, ؤ → و, ں → ن); a doubled letter one.
     */
    fun arabicLetters(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            val c = canonical(ch) ?: continue
            if (sb.isEmpty() || sb[sb.length - 1] != c) sb.append(c)
        }
        return sb.toString()
    }

    /**
     * [arabicLetters] with a letter written twice kept twice (15 Dec 2026, BC-1135), or null when the word writes none: "ممتاز" is
     * "Mum-taz", two "م" with a short vowel between them that the script leaves unwritten, and read once ("متاز") it never met
     * "Mumtaz". A doubling the script marks with a shadda is one written letter and is not kept. Asked beside [arabicLetters], never
     * instead of it: "اللہ" is still the one "l" of "Abdullah".
     */
    fun arabicLettersTwice(raw: String): String? {
        val sb = StringBuilder(raw.length)
        var twice = false
        for (ch in raw) {
            val c = canonical(ch) ?: continue
            if (sb.isNotEmpty() && sb[sb.length - 1] == c) twice = true
            sb.append(c)
        }
        return if (twice) sb.toString() else null
    }

    /** The letters of a Latin spelling as the matcher reads them: a to z only (accents dropped), lower case, a doubled letter one. */
    fun latinLetters(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in Normalizer.normalize(raw, Normalizer.Form.NFD)) {
            val c = ch.lowercaseChar()
            if (c in 'a'..'z' && (sb.isEmpty() || sb[sb.length - 1] != c)) sb.append(c)
        }
        return sb.toString()
    }

    private fun canonical(ch: Char): Char? = when {
        !ch.isLetter() -> null              // vowel signs and marks (U+064B-065F, U+0670), joiners, digits, punctuation
        ch == 'ـ' -> null              // tatweel
        ch == 'أ' || ch == 'إ' || ch == 'ٱ' || ch == 'آ' -> ALEF   // أ إ ٱ آ
        ch == 'ؤ' -> WAW                                                           // ؤ
        ch == 'ي' || ch == 'ى' || ch == 'ې' || ch == 'ۍ' || ch == 'ێ' ||
            ch == 'ئ' || ch == 'ے' || ch == 'ۓ' -> YEH                   // ي ى ې ۍ ێ ئ ے ۓ
        ch == 'ك' || ch == 'ڪ' -> 'ک'                                    // ك ڪ → ک
        ch == 'ه' || ch == 'ۀ' || ch == 'ة' || ch == 'ە' || ch == 'ۃ' || ch == 'ھ' -> HEH // ه ۀ ة ە ۃ ھ
        ch == 'ں' || ch == 'ڻ' -> 'ن'                                    // ں ڻ → ن
        else -> ch
    }

    private fun isLongVowel(c: Char) = c == ALEF || c == AIN || c == HAMZA

    private fun isVowel(c: Char) = c in LATIN_VOWELS

    /** The Latin spellings of a letter that is a consonant here (و, ی and ہ as well), none for a long vowel or an unknown letter. */
    private fun consonantOptions(c: Char): Array<String>? = when (c) {
        WAW -> W_OPTIONS
        YEH -> Y_OPTIONS
        HEH -> H_OPTIONS
        else -> OPTIONS[c]
    }

    private class Matcher(private val a: String, private val l: String) {
        private val memo = ByteArray((a.length + 1) * (l.length + 1) * STATES)

        /** Whether the "ا" at [i] is the silent alif of the article: "Abd" + "al-" ("عبداللہ", "عبدالکریم"), or "-ullah" ("اسداللہ"). */
        private fun articleAlif(i: Int): Boolean =
            (i == 3 && a.startsWith(ABD)) || (i == a.length - 3 && a.endsWith(ALLAH_END))

        /** From letter [from] of [a] (1 after the "you" glide of [meetsYouGlide]) against the whole of [l]. */
        fun run(from: Int = 0): Boolean = go(from, 0, 0)

        /** [a] from letter [i] against [l] from letter [j]; [mask] is what the long vowels written just before ask of the Latin vowels. */
        private fun go(i: Int, j: Int, mask: Int): Boolean {
            if (i == a.length) {
                val k = vowelsAt(j)
                return j + k == l.length && gapOk(j, k, mask, true)
            }
            val key = (i * (l.length + 1) + j) * STATES + mask
            when (memo[key].toInt()) {
                1 -> return true
                2 -> return false
            }
            val c = a[i]
            var r = false
            if (isLongVowel(c)) {
                // An alif that does not begin the word says an "a" (the first letter of a name is any vowel: "Ahmad", "Umar").
                val asksA = c == ALEF && i > 0 && !articleAlif(i)
                r = go(i + 1, j, mask or OPEN or (if (asksA) AA else 0))
            } else {
                // Not the first letter: a "و" or a "ی" may be the long vowel (tried first) or, below, the consonant.
                if (i > 0 && c == WAW) r = go(i + 1, j, mask or OPEN or UO)
                if (!r && i > 0 && c == YEH) r = go(i + 1, j, mask or OPEN or IE)
                val opts = consonantOptions(c)
                if (!r && opts != null) r = consonant(i, j, mask, opts)
                // A "ہ" at the end of a word may say nothing, and then the name ends in a vowel ("آمنہ" is Aamna, never Aman).
                if (!r && c == HEH && i == a.length - 1 && vowelsAt(j) > 0) r = go(i + 1, j, mask)
            }
            memo[key] = if (r) 1 else 2
            return r
        }

        /** The consonant [opts] of letter [i] at [j]: only vowels may lie before it, as many as the written long vowels ask. */
        private fun consonant(i: Int, j: Int, mask: Int, opts: Array<String>): Boolean {
            val k = vowelsAt(j)
            // Nothing is written for a vowel the word starts with: "حمد" is not "Ahmad".
            if (i == 0 && k > 0) return false
            if (!gapOk(j, k, mask, false)) return false
            val p = j + k
            for (o in opts) {
                if (l.startsWith(o, p) && go(i + 1, p + o.length, 0)) return true
            }
            return false
        }

        private fun vowelsAt(j: Int): Int {
            var k = 0
            while (j + k < l.length && isVowel(l[j + k])) k++
            return k
        }

        /** Whether the [k] Latin vowels from [j] answer what the long vowels written before them ask. */
        private fun gapOk(j: Int, k: Int, mask: Int, atEnd: Boolean): Boolean {
            if (mask and OPEN != 0 && k == 0) return false
            if (mask and IE != 0 && !has(j, k, "ie") && !(atEnd && has(j, k, "a"))) return false
            if (mask and UO != 0 && !has(j, k, "uo")) return false
            if (mask and AA != 0 && !has(j, k, "a")) return false
            return true
        }

        private fun has(j: Int, k: Int, set: String): Boolean {
            for (x in j until j + k) if (l[x] in set) return true
            return false
        }
    }
}
