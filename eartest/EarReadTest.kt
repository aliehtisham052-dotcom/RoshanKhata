package com.innovation313.roshankhata.data

import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * What the assistant's own reader makes of the HEARD text (wp29, 23 Dec 2026). Not part of the app's tests: the ear-test workflow copies it
 * into shared/src/desktopTest. EAR_DIR holds heard/<model>.<sound>.tsv; sentences.tsv holds invented sentences only.
 * "same" = the same answer as for the true text; "wrong form" = an entry form would open with a wrong sum, side or man.
 */
class EarReadTest {
    private fun Hudhud.Ask.bare(): Hudhud.Ask = when (this) {
        is Hudhud.Ask.Guessed -> ask.bare()
        is Hudhud.Ask.Now -> ask.bare()
        is Hudhud.Ask.Entry -> copy(nameWords = emptyList(), goods = null)
        else -> this
    }

    @Test
    fun read() {
        val dir = System.getenv("EAR_DIR"); assumeTrue(dir != null)
        val rows = File(System.getenv("EAR_SENTENCES")!!).readLines().drop(1).map { it.split('\t') }
        HudhudSense.use(requireNotNull(HudhudModelTest.shippedModel()))
        val topics = HudhudRealPages.forApp("ur")
        val goods = listOf("Urea", "DAP", "Wanda", "Gandum Beej").mapIndexed { i, s -> Hudhud.Name(i + 1L, s) }
        val roman = rows.map { it[3] }.filter { it.isNotEmpty() }.distinct()
        val urdu = rows.map { it[2] }.filter { it.isNotEmpty() }.distinct()
        for ((book, list) in listOf("roman" to roman, "urdu" to urdu)) {
            val names = list.mapIndexed { i, s -> Hudhud.Name(i + 1L, s) }
            fun ask(t: String) = Hudhud.understand(t, names, topics, "ur", goods).bare()
            val truth = rows.associate { it[0] to ask(it[8]) }
            for (f in File(dir, "heard").listFiles()!!.filter { it.name.endsWith(".tsv") && !it.name.startsWith("fleurs") }.sorted()) {
                val heard = f.readLines().filter { !it.startsWith("#") && '\t' in it }.associate { it.substringBefore('\t') to it.substringAfter('\t') }
                var same = 0; var forms = 0; var wrong = 0
                for (r in rows) {
                    val got = ask(heard[r[0]] ?: continue)
                    if (got == truth[r[0]]) same++
                    if (got is Hudhud.Ask.Entry) {
                        forms++
                        val sum = r[4].toDoubleOrNull(); val gave = r[6] == "gave"; val id = list.indexOf(if (book == "urdu") r[2] else r[3]) + 1L
                        if (sum == null || (got.priced && got.amount != sum) || got.isGiven != gave || (got.ids.isNotEmpty() && id !in got.ids)) wrong++
                    }
                }
                println("EAR book=$book ${f.nameWithoutExtension}: same as true text $same/${heard.size}, entry forms $forms, wrong forms $wrong")
            }
        }
    }
}
