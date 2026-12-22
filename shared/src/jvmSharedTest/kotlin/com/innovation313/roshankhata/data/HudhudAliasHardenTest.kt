package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-1061..BC-1063 (14 Dec 2026, the independent review of plan section 15.5, findings C1-C3). A shop word the owner confirmed
 * passed the golden gate whenever none of its sentences happened to say it, and then REPLACED a complete reading: "usko" put a
 * customer into "usko 500 diye", "bank" (three scripts) turned "bank mein kitna hai" into his balance, "kul udhaar" the shop's
 * total into his, "peer" (Monday) another man's question into his. Held here, in three layers and for the restore and the offer:
 * a word speaks only where the plain reading asked whose; words of the language, of pointing, paying, time, number and measure
 * are never kept; the gate reads the word alone in an empty book; a restored list is asked again; an offer holds only what a man
 * is called. Invented names and amounts only.
 */
class HudhudAliasHardenTest {

    init { HudhudSense.use(requireNotNull(HudhudModelTest.shippedModel()) { "the shipped model (app/src/main/assets/hudhud/sense.bin) is needed" }) }

    private val book = "Danish,Tahir,Kamran,Saleem Raza,Saleem Butt,Rashid Ahmad,Rashid Mehmood,Faisal,Iqbal".split(",")
        .mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }
    private val goods = "Urea,DAP,Sugar".split(",").mapIndexed { i, n -> Hudhud.Name(100L + i, n) }
    private val kamran = book.first { it.name == "Kamran" }

    private fun direct(said: String, target: Hudhud.Name = kamran) =
        Alias(1L, AliasKind.PARTY, target.id, AliasBook.normalise(said), said, target.name, 0L, 0L, 0L, true)

    private fun plain(s: String): Ask = Hudhud.understand(s, book, emptyList(), null, goods, null, emptyList())
    private fun read(s: String, a: Alias): Ask = Hudhud.understand(s, book, emptyList(), null, goods, null, emptyList(), listOf(a))
    private fun add(said: String, target: Hudhud.Name = kamran) =
        AliasBook.add(emptyList(), AliasKind.PARTY, target.id, said, 1_000L, book, goods).second

    /** Layer 1: the word made an alias with no gate at all (a list from a file, an older build) still replaces no complete reading. */
    @Test fun `a confirmed word never replaces a reading that already answers`() {
        val rows = listOf(
            "bank" to "bank mein kitna hai", "bank" to "bank wala hisab", "बैंक" to "बैंक में कितना है", "بینک" to "بینک میں کتنا ہے",
            "isko" to "isko kitna dena hai", "kul udhaar" to "kul udhaar kitna hai", "saara" to "saara udhaar", "sab ka" to "sab ka udhaar",
            "sab ka" to "sab ka balance", "purana" to "purana udhaar kitna hai", "purana" to "purana gahak kitna deta hai",
            "qarz" to "qarz kitna hai", "nuqsan" to "nuqsan kitna hua", "cash mein" to "cash mein kitna hai", "kal ka" to "kal ka hisab",
            "nahi diye" to "kis ne nahi diye", "khad" to "khad ka stock", "khad" to "khad wala stock", "gandum" to "gandum ka stock",
            "cheeni" to "cheeni ka rate", "poora" to "poora hisab", "kiraya" to "dukaan wala kiraya", "darjan" to "ek darjan ande",
            "tola" to "ek tola sona", "peer" to "peer ko Tahir ne kitna diya", "discount" to "Tahir ko discount 50 diya",
            "pauna" to "Tahir ko pauna hazar diya"
        )
        for ((word, sentence) in rows) assertEquals("'$word' in \"$sentence\"", plain(sentence), read(sentence, direct(word)))
    }

    /** Layer 1 + 2 at use: a pointing word, a way of paying, an expense — never a man, even in a draft that has nobody. */
    @Test fun `a pointing or paying word kept by an older list names nobody in a draft`() {
        val rows = listOf(
            "usko" to "usko 500 diye", "اسکو" to "اسکو 500 دیے", "woh" to "woh kab dega", "easypaisa" to "easypaisa se 500 aaye",
            "jazzcash" to "jazzcash se 500 aaye", "dehari" to "dehari 800 di"
        )
        for ((word, sentence) in rows) {
            assertTrue(word, AliasBook.plainWords(AliasBook.normalise(word)))
            assertEquals("'$word' in \"$sentence\"", plain(sentence), read(sentence, direct(word)))
        }
    }

    /** What an alias is for stays: a name nobody holds, where the reading asked whose. Who only, the money as said. */
    @Test fun `a shop word still names its man where the reading asked whose`() {
        val pappu = direct("Pappu")
        val gave = read("Pappu ko 500 diye", pappu) as Ask.Entry
        assertEquals(listOf(kamran.id), gave.ids); assertEquals(500.0, gave.amount, 0.0); assertTrue(gave.isGiven)
        val got = read("Pappu ne 300 diye", pappu) as Ask.Entry
        assertEquals(listOf(kamran.id), got.ids); assertEquals(300.0, got.amount, 0.0); assertFalse(got.isGiven)
        assertEquals(Ask.Parties(listOf(kamran.id)), read("Pappu ka balance", pappu))
        assertEquals(listOf(kamran.id), (read("Pappu bhai ko 500 diye", pappu) as Ask.Entry).ids)
        // A word the language does not know beside it is more of a name: somebody else may be meant.
        assertEquals(plain("kala seth ka balance"), read("kala seth ka balance", direct("seth")))
        assertEquals(Ask.Parties(listOf(kamran.id)), read("kala seth ka balance", direct("kala seth")))
        // A name the reader did not know, straight before "ka": the whole book was shown; the confirmed word names its man there.
        assertEquals(Ask.Parties(listOf(kamran.id)), read("Pappu ka khata dikhao", pappu))
        // A nameless draft still asks whose, whatever else its name words hold: the man, and the money exactly as said.
        val fee = read("doctor ki fees 500 di", direct("doctor")) as Ask.Entry
        assertEquals(listOf(kamran.id), fee.ids); assertEquals(500.0, fee.amount, 0.0); assertTrue(fee.isGiven)
    }

    /** Layer 2: refused when kept, whatever the golden rows say — Roman Urdu, Urdu and Hindi script, English. */
    @Test fun `words of the language, of pointing, paying, time, number and measure are never kept`() {
        val never = listOf(
            "usko", "isko", "woh", "اسکو", "उसको", "वो", "he", "his",
            "bank", "بینک", "बैंक", "cash", "easypaisa", "jazzcash", "raast", "transfer", "naqad", "qarz", "nuqsan", "discount",
            "kal", "parson", "parso", "peer", "juma", "itwar", "nov", "november", "mahina", "pichle mahine", "kal ka", "کل", "कल",
            "hazar", "dedh", "adha", "sau", "lakh", "kilo", "man", "tola", "darjan", "ek hazar", "do bori", "pauna",
            "kul udhaar", "sab ka", "saara", "poora", "cash mein", "bank se", "ko diye", "nahi diye", "kitna diya", "ka balance", "aaj ki sale",
            "dehari", "kiraya", "bhai", "sahab"
        )
        for (w in never) {
            val r = add(w)
            assertTrue("'$w' was kept: $r", r is AliasBook.Result.OrdinaryWord || r is AliasBook.Result.Harmful)
        }
        // The row's own name word is his to be called by, whatever else it means.
        val ramzan = Hudhud.Name(50L, "Ramzan Ali")
        assertFalse(AliasBook.plainWords("ramzan", ramzan)); assertTrue(AliasBook.plainWords("ramzan"))
    }

    /** Layer 3: the gate reads the word alone, in an empty book, in the frames a name is said in. */
    @Test fun `the gate refuses a word that means something with nobody in the book`() {
        for (w in listOf("qarz", "nuqsan", "kul udhaar", "cash mein", "kal ka", "nahi diye", "nahi saleem", "nukkar wali dukan")) {
            assertTrue("'$w' read as a free name", HudhudAliasGate.means(AliasBook.normalise(w), AliasKind.PARTY) != null)
        }
        // "master ji ka balance", "ustad ka balance": Hudhud addressed, no meaning of the ledger; the shop's Master ji is kept as today.
        for (w in listOf("pappu", "guddu", "lala", "haji sahab", "shah ji", "mota bhai", "kala seth", "master ji", "ustad", "dost")) {
            assertNull("'$w' frame", HudhudAliasGate.means(AliasBook.normalise(w), AliasKind.PARTY))
        }
        for (w in listOf("pappu", "guddu", "lala", "haji sahab", "kala seth")) assertTrue("'$w'", add(w) is AliasBook.Result.Added)
    }

    private class Memory(var text: String = "") : AliasStorage {
        override fun read(): String = text
        override fun write(text: String) { this.text = text }
    }

    /** BC-1062 (C2): a file is text anybody can edit; what it brings names nobody until the owner is asked and says yes. */
    @Test fun `a restored list is asked again and held to today's rules`() {
        val planted = listOf(direct("Pappu").copy(id = 1L), direct("bank").copy(id = 2L), direct("usko").copy(id = 3L))
        val store = AliasStore(Memory())
        assertTrue(store.restoreFrom(AliasBook.encode(planted)))
        assertEquals(3, store.all().size); assertTrue(store.all().none { it.confirmed })
        assertTrue(store.usable(1_000L, book, goods).isEmpty())
        assertEquals(plain("bank mein kitna hai"), Hudhud.understand("bank mein kitna hai", book, emptyList(), null, goods, null, emptyList(), store.usable(1_000L, book, goods)))
        assertEquals(3, store.due(1_000L, book, goods).count { it.second == AliasBook.State.UNCONFIRMED })
        // Yes to a real shop word brings it back; yes to a planted word of the language does not.
        assertTrue(store.reconfirm(1L, 2_000L, book, goods) is AliasBook.Result.Reconfirmed)
        assertEquals(AliasBook.Result.OrdinaryWord, store.reconfirm(2L, 2_000L, book, goods))
        assertEquals(AliasBook.Result.OrdinaryWord, store.reconfirm(3L, 2_000L, book, goods))
        assertEquals(listOf("pappu"), store.usable(3_000L, book, goods).map { it.said })
        // The book replaced by a copy that carried no list: every kept word is asked again.
        assertTrue(store.unconfirmAll()); assertTrue(store.usable(3_000L, book, goods).isEmpty()); assertEquals(3, store.all().size)
    }

    /** BC-1063 (C3): the offer holds what a man is called, not the words said around his name. */
    @Test fun `the offer after a tap drops the no, the verb and the book`() {
        val raza = book.first { it.name == "Saleem Raza" }
        for (s in listOf("nahi, Saleem ne 300 diye", "Saleem ke khate mein 700 diye likho", "Saleem ko 500 diye")) {
            val offer = HudhudAlias.offerAfterTap(plain(s), raza.id, book, goods, emptyList(), emptyList())
            assertEquals(s, HudhudAlias.Offer("saleem", AliasKind.PARTY, raza.id, "Saleem Raza"), offer)
        }
        for (w in listOf("nahi saleem", "saleem khate likho")) {
            val r = add(w, raza)
            assertTrue("'$w' was kept: $r", r !is AliasBook.Result.Added && r !is AliasBook.Result.Reconfirmed)
        }
    }

    /** BC-1063 (C3): a word of another row's name would name that row. His own name's word is his. */
    @Test fun `a word of another row's name is never kept for this one`() {
        for (w in listOf("tahir bhai", "rashid", "ahmad", "chhota saleem", "urea wala")) assertEquals("'$w'", AliasBook.Result.BookName, add(w))
        assertTrue(add("saleem", book.first { it.name == "Saleem Raza" }) is AliasBook.Result.Added)
        assertTrue(add("raza", book.first { it.name == "Saleem Raza" }) is AliasBook.Result.Added)
        assertTrue(AliasBook.namesAnother("tahir bhai", kamran, book)); assertFalse(AliasBook.namesAnother("pappu", kamran, book))
    }

    /** BC-1062: the phone's restore lines, held as source text (Android code is not compiled in the shared harness). */
    @Test fun `the phone asks the kept words again when a copy replaced the book and carried no list`() {
        var dir: java.io.File? = java.io.File("").absoluteFile
        while (dir != null && !(java.io.File(dir, "settings.gradle.kts").isFile && java.io.File(dir, "app").isDirectory)) dir = dir.parentFile
        val root = requireNotNull(dir) { "the repository root" }
        val backup = java.io.File(root, "app/src/main/java/com/innovation313/roshankhata/data/Backup.kt").readText()
        assertTrue("val askAliasesAgain = aliases == null && !ViewerMode.isOn(context)" in backup)
        assertTrue("if (askAliasesAgain) AliasPrefs.unconfirmAll(context)" in backup)
        val prefs = java.io.File(root, "app/src/main/java/com/innovation313/roshankhata/data/AliasPrefs.kt").readText()
        assertTrue("fun unconfirmAll(context: Context): Boolean = store(context).unconfirmAll()" in prefs)
    }

    /** BC-1062: the computer keeps its own list (a copy's is not read there), so every restore of the book asks each word again. */
    @Test fun `the computer asks the kept words again after every restore of the book`() {
        var dir: java.io.File? = java.io.File("").absoluteFile
        while (dir != null && !(java.io.File(dir, "settings.gradle.kts").isFile && java.io.File(dir, "desktop").isDirectory)) dir = dir.parentFile
        val desk = java.io.File(requireNotNull(dir) { "the repository root" }, "desktop/src/main/kotlin/com/innovation313/roshankhata/desktop")
        val main = java.io.File(desk, "Main.kt").readText()
        // The one restore of a file or a phone's book: right after the ledger, for the open business's list.
        assertTrue(Regex("""BackupCodec\.restoreLedger\(db\.khataDao\(\), data, keepAccess\)\s*\n(\s*(//|CounterJournal\.bookReplaced\()[^\n]*\n)*\s*aliases\?\.unconfirmAll\(\)""").containsMatchIn(main))
        assertEquals("every call of restore() passes the business's list", 0,
            Regex("""restore\(data, db, settings, keepAccess(?: = false)?\)""").findAll(main).count())
        assertEquals(2, Regex("""restore\(data, db, settings, keepAccess[^)]*DeskAliases\.store\(businesses, active\)\)""").findAll(main).count())
        // A book rebuilt from a copy, and a day's copy gone back to.
        assertTrue("if (o.recoveredFrom != null) DeskAliases.store(businesses, active).unconfirmAll()" in main)
        assertTrue("aliases = DeskAliases.store(businesses, activeBusiness))" in main)
        val daily = java.io.File(desk, "DailyCopies.kt").readText()
        assertTrue("RestoreAfterCommit.Step(\"restore ask words again\") { aliases?.unconfirmAll() }" in daily)
    }
}
