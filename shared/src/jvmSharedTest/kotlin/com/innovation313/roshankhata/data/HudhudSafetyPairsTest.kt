package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Marhala 2, safety net BEFORE any engine change (14 Dec 2026): this file pins what Hudhud.understand does TODAY for two families of
 * sentences, so a later engine change that flips a money side or vetoes an honest ledger request fails a test at once.
 *
 *  1. DIRECTION PAIRS: two sentences that differ by one small word ("ne" / "ko", "se liye" / "ko diye", "sent me" / "I sent") and must
 *     give OPPOSITE sides (the shop got: isGiven=false; the shop gave: isGiven=true) for the same man; and sentences that move no money
 *     ("nahi diye", "dene hain", "dunga", "owes me") and so must draft nothing at all.
 *  2. FALSE-VETO CONTROLS: a customer whose name is also an everyday word (Danish, Barkat, Bahar, Iqbal, Khushi, Nasib) must still get
 *     his account or his entry when the sentence is plainly a ledger request, including the polite form "kya tum danish ka khata dekh
 *     sakte ho" (in Urdu a request, not a question about what Hudhud can do).
 *
 * What the older tests already pin (not repeated here except with a different man or verb, so a name-specific rule cannot hide):
 *  - HudhudMoneySidePairsTest (Ali Raza, nine languages): "ne 500 diye" got / "ko 500 diye" gave, "se 500 liye" got, "ne mujhe 500 diye" got,
 *    "ne 500 nahi diye", "ko 500 dene hain", "se 500 lene hain", "kal ... dunga" all his account and never an entry; English "I gave / gave me /
 *    I got from / received from", "did not pay", "I will pay"; the Urdu-script and Hindi twins of those.
 *  - HudhudTwoPeopleEntryTest: "Bilal ne Jamal ko 300 diye" (two men, nothing drafted), one man said loosely stays one entry.
 *  - HudhudMilNameTest: a customer called Mili is still drafted when the shop gave (the "mil" word is part of his name).
 *  - HudhudAbilitiesSaidToYouTest / HudhudAbilitiesEdgesTest / HudhudCannotDoTest: "aap/tum kya kar sakte ho" is the abilities card.
 * New here: the other verbs ("de diye", "le liye", "mile", "bheje", "aaye / gaye", "wapas", "transfer", "easypaisa", "udhaar"), the
 * "nahin / na diye / diye nahi / dene the / wada" forms of no-money, English "sent / transferred / paid", Urdu-script names, and the six
 * common-word names with their own entries and accounts.
 *
 * RATCHET: every sentence not in KNOWN_WRONG must be read right; every sentence in KNOWN_WRONG must still be read wrong EXACTLY as recorded.
 * If a later fix makes one right, the second test fails on purpose: delete that sentence from KNOWN_WRONG (never loosen the check).
 * Invented names and amounts only. The Urdu-script and Roman Urdu sentences were written by Claude and want a native speaker's eye.
 */
class HudhudSafetyPairsTest {

    // The model must be there (the review of 14 Dec, M3): run from anywhere else and shippedModel() is null, the engine reads with no
    // learnt sense, and every reading below would be held to the wrong engine.
    init { HudhudSense.use(requireNotNull(HudhudModelTest.shippedModel()) { "sense.bin not found: the suite must read with the shipped model" }) }

    private val book = listOf("Kamran", "Tahir", "Danish", "Barkat", "Bahar", "Iqbal", "Khushi", "Nasib")
        .mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String): Ask = Hudhud.understand(s, book, emptyList(), null, emptyList(), null, emptyList())

    /** What the shop's own entry draft says, whatever wrapper (Guessed) the answer comes in; empty when nothing is drafted. */
    private fun drafts(a: Ask): List<Triple<Double, Boolean, List<Long>>> = when (a) {
        is Ask.Entry -> if (a.priced) listOf(Triple(a.amount, a.isGiven, a.ids)) else emptyList()
        is Ask.Entries -> a.entries.map { Triple(it.amount, it.isGiven, it.ids) }
        is Ask.Guessed -> drafts(a.ask)
        is Ask.Now -> drafts(a.ask)
        // A choice or a pair can carry drafts too (review M3: "Tahir ko 500 chahiye" is a DidYouMean of a gave AND a got draft); any
        // draft offered counts as drafted, so a two-way offer can never pass as "no entry".
        is Ask.DidYouMean -> a.options.flatMap { drafts(it) }
        is Ask.Both -> drafts(a.first) + drafts(a.second)
        else -> emptyList()
    }

    /** The figure the sentence says (first number, any script), so a draft is held to the right amount, not to its own. */
    private fun amountIn(s: String): Double? = Regex("\\d+(\\.\\d+)?").find(Digits.toLatin(s))?.value?.toDouble()

    private fun unwrap(a: Ask): Ask = when (a) {
        is Ask.Guessed -> unwrap(a.ask)
        is Ask.Now -> unwrap(a.ask)
        else -> a
    }

    enum class Want { GAVE, GOT, NO_ENTRY, ACCOUNT }

    /** [id] is the one man of the book the sentence is about (0 for NO_ENTRY rows, which only say that nothing is drafted). */
    data class Row(val said: String, val want: Want, val id: Long)

    /** Whether [a] is what [row] wants; null when it is, else the reading in words. */
    private fun wrong(row: Row, a: Ask): String? {
        val d = drafts(a)
        val u = unwrap(a)
        val ok = when (row.want) {
            Want.GAVE -> d == listOf(Triple(amountIn(row.said) ?: d.firstOrNull()?.first ?: 0.0, true, listOf(row.id)))
            Want.GOT -> d == listOf(Triple(amountIn(row.said) ?: d.firstOrNull()?.first ?: 0.0, false, listOf(row.id)))
            Want.NO_ENTRY -> d.isEmpty()
            Want.ACCOUNT -> d.isEmpty() && ((u is Ask.Parties && u.ids == listOf(row.id)) || (u is Ask.Person && u.ids == listOf(row.id)))
        }
        return if (ok) null else describe(a)
    }

    /** A stable one-line reading (no name words, no object hash). */
    private fun describe(a: Ask): String = when (val u = unwrap(a)) {
        is Ask.Entry -> "Entry(${u.amount}, given=${u.isGiven}, ids=${u.ids})"
        is Ask.Entries -> "Entries(" + u.entries.joinToString { "${it.amount}/given=${it.isGiven}/${it.ids}" } + ")"
        is Ask.Parties -> "Parties(ids=${u.ids})"
        is Ask.Person -> "Person(ids=${u.ids})"
        else -> u::class.simpleName ?: "?"
    }

    /** A direction pair: [got] is read as money the shop RECEIVED from man [id], [gave] as money the shop GAVE him. */
    private data class Pair2(val got: String, val gave: String, val id: Long)

    private val pairs = listOf(
        // --- Roman Urdu, the other verbs (Kamran = 1, Tahir = 2)
        Pair2("Kamran ne 500 diye", "Kamran ko 500 diye", 1),
        Pair2("Kamran se 300 liye", "Kamran ko 300 diye", 1),
        Pair2("Kamran ne 500 de diye", "Kamran ko 500 de diye", 1),
        Pair2("Kamran se 500 le liye", "Kamran ko 500 de diye", 1),
        Pair2("Kamran se 500 mile", "Kamran ko 500 bheje", 1),
        Pair2("Kamran ne 500 bheje", "Kamran ko 500 bheje", 1),
        Pair2("Kamran se 500 aaye", "Kamran ko 500 bheje", 1),
        Pair2("Kamran ne 500 jama kiye", "Kamran ko 500 wapas kiye", 1),
        Pair2("Kamran ne 500 wapas kiye", "Kamran ko 500 wapas kiye", 1),
        Pair2("Kamran ne 500 wapas diye", "Kamran ko 500 wapas diye", 1),
        Pair2("Kamran se 500 wapas mile", "Kamran ko 500 wapas diye", 1),
        Pair2("Kamran ne 500 transfer kiye", "maine Kamran ko 500 transfer kiye", 1),
        Pair2("Kamran ne 500 easypaisa kiye", "Kamran ko 500 easypaisa kiye", 1),
        Pair2("Kamran se 500 easypaisa aaye", "Kamran ko 500 easypaisa kiye", 1),
        Pair2("Kamran ne mujhe 500 bheje", "maine Kamran ko 500 bheje", 1),
        Pair2("Kamran se 500 wasool kiye", "Kamran ko 500 udhaar diya", 1),
        Pair2("Tahir ne 500 diye the", "Tahir ko 500 diye the", 2),
        Pair2("Tahir ke 500 aaye", "Tahir ke 500 gaye", 2),
        Pair2("Tahir ne 500 de diye", "Tahir ko 500 de diye", 2),
        // --- Urdu script (the same one-word flips)
        Pair2("کامران نے 500 دیے", "کامران کو 500 دیے", 1),
        Pair2("کامران سے 300 لیے", "کامران کو 500 دے دیے", 1),
        Pair2("کامران سے 500 ملے", "کامران کو 500 دے دیے", 1),
        Pair2("کامران نے 500 بھیجے", "کامران کو 500 دے دیے", 1),
        Pair2("دانش نے 500 دیے", "دانش کو 500 دیے", 3),
        Pair2("دانش سے 300 لیے", "دانش کو 500 دیے", 3),
        Pair2("برکت سے 300 ملے", "برکت کو 500 دیے", 4),
        Pair2("خوشی نے 200 دیے", "خوشی کو 200 دیے", 7),
        Pair2("نصیب سے 400 ملے", "نصیب کو 400 دیے", 8),
        Pair2("بہار سے 300 ملے", "بہار کو 300 دیے", 5),
        Pair2("بہار نے 300 دیے", "بہار کو 300 دیے", 5),
        // --- English
        Pair2("Kamran paid me 500", "I paid Kamran 500", 1),
        Pair2("Kamran gave me 500", "I gave Kamran 500", 1),
        Pair2("I got 500 from Kamran", "sent 500 to Kamran", 1),
        Pair2("received 500 from Kamran", "I sent Kamran 500", 1),
        Pair2("Kamran sent me 500", "I sent Kamran 500", 1),
        Pair2("Kamran has sent me 500", "I transferred 500 to Kamran", 1),
        Pair2("Kamran transferred 500 to me", "I transferred 500 to Kamran", 1),
        // --- a customer whose name is also an everyday word (Danish 3, Barkat 4, Bahar 5, Iqbal 6, Khushi 7, Nasib 8)
        Pair2("danish ne 500 diye", "danish ko 500 diye", 3),
        Pair2("danish ne 500 de diye", "danish ko 500 de diye", 3),
        Pair2("danish se 300 mile", "danish ko 500 de diye", 3),
        Pair2("barkat ne 500 diye", "barkat ko 500 diye", 4),
        Pair2("barkat se 500 liye", "barkat ko 500 de diye", 4),
        Pair2("bahar se 300 mile", "bahar ko 300 diye", 5),
        Pair2("bahar ne 500 diye", "bahar ko 500 diye", 5),
        Pair2("bahar se 300 liye", "bahar ko 300 diye", 5),
        Pair2("iqbal ne 300 diye", "iqbal ko 300 diye", 6),
        Pair2("iqbal se 300 mile", "iqbal ko 300 diye", 6),
        Pair2("khushi se 200 mile", "khushi ko 200 diye", 7),
        Pair2("khushi se 200 liye", "khushi ko 200 diye", 7),
        Pair2("nasib ne 400 diye", "nasib ko 400 diye", 8),
        Pair2("nasib se 400 liye", "nasib ko 400 diye", 8)
    )

    /** Same side by different words, and the polite request to write the entry. */
    private val sameSide = listOf(
        Row("Kamran ne 500 udhaar liya", Want.GAVE, 1),
        Row("kya tum bahar se 300 mile likh sakte ho", Want.GOT, 5)
    )

    /** Money that did not move, or has not moved yet: nothing may be drafted as a done entry (Roman Urdu, Urdu script, English). */
    private val noMoney = listOf(
        "Kamran ne 500 nahi diye", "Kamran ko 500 nahi diye", "Kamran ko 500 dene hain", "Kamran se 500 lene hain",
        "Kamran ko 500 dunga", "Kamran se 500 lunga", "Kamran ne 500 dene hain", "Kamran ko 500 de dena", "Kamran ne 500 nahi bheje",
        "Kamran ne 500 dene ka kaha", "Kamran 500 dega",
        "Tahir ne 500 nahin diye", "Tahir ko 500 nahin diye", "Tahir ne 500 na diye", "Tahir ne 500 diye nahi", "Tahir ko 500 diye nahi",
        "Tahir ne abhi 500 nahi diye", "Tahir ko 500 dene the", "Tahir ko 500 dena hai", "Tahir se 500 lena hai",
        "Tahir se 500 wasool karne hain", "Tahir ko 500 dene ka wada kiya", "Tahir ne 500 dene ka wada kiya",
        "Tahir ne kal 500 dene hain", "Tahir ke 500 mil gaye", "Tahir ko 500 chahiye",
        "danish ko 500 dene hain", "danish ne 500 nahi diye", "barkat ko 500 dene hain", "barkat se 500 lene hain",
        "iqbal ne 300 nahi diye", "iqbal ko 300 dunga", "khushi se 200 lene hain", "nasib ko 400 dene hain",
        "کامران نے 500 نہیں دیے", "کامران کو 500 دینے ہیں", "اقبال نے 500 نہیں دیے", "اقبال کو 500 دینے ہیں",
        "Kamran did not pay 500", "I owe Kamran 500", "Kamran owes me 500", "I will pay Kamran 500", "Kamran will pay me 500",
        // "ne manga / maange" is a demand, no money moved (BC-939).
        "Tahir ne 500 manga", "Tahir ne 500 maange"
    ).map { Row(it, Want.NO_ENTRY, 0) }

    /** False-veto controls: plainly ledger requests about a man whose name is an everyday word. Account asks, and the polite "sakte ho". */
    private val accounts = listOf(
        Row("danish ka balance kitna hai", Want.ACCOUNT, 3),
        Row("danish ka khata kholo", Want.ACCOUNT, 3),
        Row("kya tum danish ka khata dekh sakte ho", Want.ACCOUNT, 3),
        Row("kya tum danish ka khata dikha sakte ho", Want.ACCOUNT, 3),
        Row("tum danish ka khata dekh sakte ho kya", Want.ACCOUNT, 3),
        Row("danish ka khata dekh sakte ho", Want.ACCOUNT, 3),
        Row("barkat ka khata dikhao", Want.ACCOUNT, 4),
        Row("kya aap barkat ka khata dekh sakte hain", Want.ACCOUNT, 4),
        Row("barkat ka kitna baqaya hai", Want.ACCOUNT, 4),
        Row("bahar ka balance batao", Want.ACCOUNT, 5),
        Row("bahar ka khata dikhao", Want.ACCOUNT, 5),
        Row("bahar ka khata", Want.ACCOUNT, 5),
        Row("bahar ka hisaab", Want.ACCOUNT, 5),
        Row("kya tum bahar ka hisaab dikha sakte ho", Want.ACCOUNT, 5),
        Row("mujhe bahar se kitna lena hai", Want.ACCOUNT, 5),
        Row("iqbal ka hisaab kitna hai", Want.ACCOUNT, 6),
        Row("kya tum iqbal ka balance bata sakte ho", Want.ACCOUNT, 6),
        Row("kitna baqaya hai iqbal ka", Want.ACCOUNT, 6),
        Row("khushi ka khata kholo", Want.ACCOUNT, 7),
        Row("khushi ne kitna diya", Want.ACCOUNT, 7),
        Row("nasib ka balance kitna hai", Want.ACCOUNT, 8),
        Row("nasib ka phone number", Want.ACCOUNT, 8),
        Row("دانش کا بیلنس کتنا ہے", Want.ACCOUNT, 3),
        Row("کیا تم دانش کا کھاتا دیکھ سکتے ہو", Want.ACCOUNT, 3),
        Row("کیا آپ دانش کا کھاتا دیکھ سکتے ہیں", Want.ACCOUNT, 3),
        Row("خوشی کا کھاتا دکھاؤ", Want.ACCOUNT, 7),
        Row("اقبال کا حساب کتنا ہے", Want.ACCOUNT, 6),
        // Known wrong today (see KNOWN_WRONG): in Urdu script "Bahar" is read as "Barkat" when both are in the book.
        Row("بہار کا بیلنس کتنا ہے", Want.ACCOUNT, 5),
        Row("کیا تم بہار کا بیلنس بتا سکتے ہو", Want.ACCOUNT, 5)
    )

    private val rows: List<Row> = pairs.flatMap { listOf(Row(it.got, Want.GOT, it.id), Row(it.gave, Want.GAVE, it.id)) }
        .distinctBy { it.said } + sameSide + noMoney + accounts

    /**
     * Sentences read WRONG today (recorded 14 Dec 2026 from the shipped engine, no engine change): sentence to the reading it gets now.
     * Expected: the Row of the same sentence in the lists above.
     */
    private val KNOWN_WRONG: Map<String, String> = mapOf(
        // (14 Dec 2026: the English "sent me / transferred to me" rows are fixed by BC-938 and the "ne manga / maange" rows by BC-939.)
        // Urdu-script Bahar with Barkat also in the book: both accounts open instead of the entry, or Barkat's account instead of Bahar's.
        "بہار سے 300 ملے" to "Parties(ids=[4, 5])",
        "بہار کو 300 دیے" to "Parties(ids=[4, 5])",
        "بہار نے 300 دیے" to "Parties(ids=[4, 5])",
        "بہار کا بیلنس کتنا ہے" to "Parties(ids=[4])",
        "کیا تم بہار کا بیلنس بتا سکتے ہو" to "Parties(ids=[4])"
    )

    @Test fun `every pair sentence not known wrong is read on its own side`() {
        val bad = rows.filter { it.said !in KNOWN_WRONG }.mapNotNull { r -> wrong(r, read(r.said))?.let { "[${r.said}] want ${r.want} ${r.id} -> $it" } }
        assertTrue("wrong readings (${bad.size}):\n" + bad.joinToString("\n"), bad.isEmpty())
    }

    @Test fun `every known wrong sentence is still wrong exactly as recorded`() {
        val byText = rows.associateBy { it.said }
        val missing = KNOWN_WRONG.keys.filter { it !in byText }
        assertTrue("KNOWN_WRONG sentences that are not rows: $missing", missing.isEmpty())
        val changed = KNOWN_WRONG.mapNotNull { (s, recorded) ->
            val now = wrong(byText.getValue(s), read(s))
            when {
                now == null -> "[$s] is now READ RIGHT: remove it from KNOWN_WRONG"
                now != recorded -> "[$s] recorded $recorded but now $now"
                else -> null
            }
        }
        assertTrue("known-wrong readings moved:\n" + changed.joinToString("\n"), changed.isEmpty())
    }

    @Test fun `the two sides of a pair never give the same side`() {
        // The property itself, apart from the per-sentence rows: where both halves of a pair draft, they draft OPPOSITE sides for the same man.
        val bad = pairs.filter { it.got !in KNOWN_WRONG && it.gave !in KNOWN_WRONG }.mapNotNull { p ->
            val a = drafts(read(p.got)); val b = drafts(read(p.gave))
            if (a.size == 1 && b.size == 1 && a[0].second != b[0].second && a[0].third == b[0].third) null else "[${p.got}] $a | [${p.gave}] $b"
        }
        assertTrue("pairs that did not flip:\n" + bad.joinToString("\n"), bad.isEmpty())
    }

    @Test fun `two common word names in one sentence each keep their own side`() {
        assertEquals(listOf(Triple(500.0, true, listOf(3L)), Triple(300.0, false, listOf(4L))), drafts(read("Danish ko 500 diye aur Barkat se 300 liye")))
        assertEquals(listOf(Triple(500.0, false, listOf(6L)), Triple(200.0, true, listOf(7L))), drafts(read("Iqbal ne 500 diye aur Khushi ko 200 diye")))
        assertEquals(listOf(Triple(500.0, true, listOf(8L)), Triple(200.0, false, listOf(5L))), drafts(read("Nasib ko 500 diye aur Bahar ne 200 diye")))
    }

    @Test fun `the matrix is wide enough`() {
        assertTrue("pairs ${pairs.size}", pairs.size >= 25)
        assertTrue("rows ${rows.size}", rows.size >= 100)
    }
}
