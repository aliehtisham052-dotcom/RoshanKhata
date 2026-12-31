package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The owner said "Aslam ka khata batao" on 31 Dec 2026; the phone wrote "خطہ" and he was told of instalments (BC-3952). The classes around it: what
 * the ear makes of "khata", a man the book does not hold (BC-3953), and an account asked for in small words only (BC-3954).
 */
class HudhudMisheardKhataTest {
    init { HudhudSense.use(HudhudModelTest.shippedModel()) }
    private val others = listOf("Ali Raza", "Bashir Ahmad", "Naeem Khan").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }
    private val with = others + Hudhud.Name(9, "Aslam")
    private val topics = HudhudRealPages.topics(listOf("values-b+ur+Latn", "values", "values-ur"))
    private fun read(s: String, names: List<Hudhud.Name>, language: String? = null) = Hudhud.understand(s, names, topics, language)

    private val heard = listOf(
        "اسلم کا خطہ بتاؤ", "اسلم کا خطا بتاؤ", "اسلم کا خاطہ بتاؤ", "اسلم کا کاتا بتاؤ", "اسلم کا خط دکھاؤ", "aslam ka khatta batao", "aslam ka khat batao",
        "असलम का खता बताओ", "असलम का कथा बताओ", "اسلم کا بقیہ بتاؤ", "aslam ka baqia batao", "السلام علیکم اسلم کا خطہ بتاؤ"
    )

    @Test fun `whatever the ear makes of khata, the man's account opens`() {
        for (l in listOf(null, "ur", "ur-Latn")) for (s in heard) assertEquals("$l: $s", Hudhud.Ask.Parties(listOf(9L)), read(s, with, l))
    }

    @Test fun `a man the book does not hold is not found, never another page`() {
        for (s in heard + listOf("آمنہ کا کھاتہ بتاؤ", "زبیر کا بقیہ بتاؤ", "zubair ka hisab batao")) {
            val a = read(s, others)
            assertTrue("$s -> $a", a is Hudhud.Ask.NeedName && a.heard != null)
        }
    }

    @Test fun `what is nobody's stays what it is`() {
        for (s in listOf("آج کا حساب بتاؤ", "دکان کا حساب بتاؤ", "ملازم کا حساب بتاؤ", "گلے کا حساب بتاؤ", "اللہ کا حساب بتاؤ", "munafa ka hisab batao", "kharche ka hisab batao", "Qistoon ka hisaab dikhao", "bahar ka khata"))
            assertTrue("$s -> ${read(s, others)}", read(s, others) !is Hudhud.Ask.NeedName)
    }

    @Test fun `Arabic's plan is still a plan in Arabic`() {
        for (l in listOf(null, "ar")) assertEquals(Hudhud.Ask.Status(Hudhud.StatusOf.PLANS), Hudhud.understand("خطة الأقساط", others, HudhudRealPages.topics(listOf("values-ar")), l, listOf(Hudhud.Name(100, "Urea"))))
    }

    @Test fun `everybody's account is no say it again, and again is again`() {
        for (s in listOf("سب کا حساب بتاؤ", "کل کا حساب بتاؤ", "sab ka khata batao", "total hisab batao")) assertTrue(s, read(s, others) !is Hudhud.Ask.Voice)
        for (s in listOf("بتاؤ", "دوبارہ بتاؤ", "phir se batao", "batao")) assertEquals(s, Hudhud.Ask.Voice(Hudhud.VoiceChange.AGAIN), read(s, others))
    }

    @Test fun `only the word after ka, with nothing but the asking behind it, is put right`() {
        fun same(s: String, named: Set<String> = emptySet()) = assertEquals(s, HudhudHeard.book(s) { it in named })
        same("aslam ka khat likh do"); same("khatta aam ka rate batao"); same("mujh se khata ho gayi"); same("aslam ka khata batao")
        same("bazar ka khatta batao", setOf("khatta"))
        assertEquals("aslam ke khate dikhao", HudhudHeard.book("aslam ke khatte dikhao") { false })
    }
}
