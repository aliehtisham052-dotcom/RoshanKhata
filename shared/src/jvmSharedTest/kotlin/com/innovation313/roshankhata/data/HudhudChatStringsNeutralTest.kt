package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The same small talk in all nine languages holds the same amount of faith (22 Dec 2026, BC-1592): "how are you" was plain in English and
 * began with "Alhamdulillah" in five languages. The warm wording is kept in keys of its own (…_warm), said only in [FaithMode.FULL].
 */
class HudhudChatStringsNeutralTest {

    private val res = listOf("../app/src/main/res", "app/src/main/res").map(::File).first { it.isDirectory }
    private val locales = listOf("values", "values-ur", "values-b+ur+Latn", "values-sd", "values-ar", "values-fa", "values-hi", "values-bn", "values-in")

    private fun strings(locale: String): Map<String, String> =
        Regex("<string name=\"([a-z_0-9]+)\"[^>]*>(.*?)</string>", RegexOption.DOT_MATCHES_ALL).findAll(File(res, "$locale/strings.xml").readText())
            .associate { it.groupValues[1] to it.groupValues[2] }

    private val faithWords = listOf(
        "alhamdulillah", "allah", "khuda", "inshallah", "mashallah", "bismillah", "subhan",
        "الحمد", "الله", "اللہ", "خدا", "بسم", "अल्लाह", "अल्हम्दु", "खुदा", "আল্লাহ", "আলহামদু", "খোদা"
    )

    @Test fun `small talk and the first cards hold no word of faith`() {
        val plain = Regex("hudhud_(chat_.*|hello.*|intro.*|greet_(clear|morning|afternoon|evening|named)|can_.*|mic_.*|vm_.*)")
        for (l in locales) {
            val checked = strings(l).filterKeys { plain.matches(it) && !it.contains("_warm") }
            assertTrue("$l: ${checked.size}", checked.size > 30)
            for ((k, v) in checked) for (w in faithWords) assertFalse("$l $k: $v", v.lowercase().contains(w))
        }
    }

    @Test fun `the attributed answers never speak as we, and each says whose belief it tells`() {
        val we = mapOf("values" to " we say", "values-ur" to "ہم کہتے", "values-b+ur+Latn" to "hum kehte", "values-sd" to "اسين چئون", "values-ar" to "فنقول",
            "values-fa" to "پس می‌گوییم", "values-hi" to "हम कहते", "values-bn" to "আমরা বলি", "values-in" to "kita ucapkan")
        val islam = listOf("Islam", "اسلام", "الإسلام", "इस्लाम", "ইসলাম")
        val told = listOf("tawheed_1", "tawheed_2", "hamd_1", "hamd_2", "risalat_1", "risalat_2")
        for (l in locales) {
            val s = strings(l)
            for (k in told) {
                val v = s.getValue("hudhud_faith_told_$k")
                assertFalse("$l $k", v.contains(we.getValue(l)))
                if (k.endsWith("_1")) assertTrue("$l $k: $v", islam.any { v.contains(it) })
                // The same verses are named as in the owner's own wording: the frame changed, not what is told.
                val at = Regex("\\d+:\\d+")
                assertEquals("$l $k", at.findAll(s.getValue("hudhud_faith_$k")).map { it.value }.toList(), at.findAll(v).map { it.value }.toList())
            }
        }
    }

    /** BC-1596: beside a name the right-to-left greeting ends without a mark (a "!" there stands in front of a Latin name). */
    @Test fun `a named greeting has no stray mark in the right-to-left languages`() {
        for (l in listOf("values-ur", "values-sd", "values-ar", "values-fa")) {
            val v = strings(l).getValue("hudhud_greet_named")
            assertTrue("$l: $v", v.endsWith("%2\$s"))
        }
    }

    /** LAY-04: the status is one short word everywhere, so it is never cut at the largest text. */
    @Test fun `every status word is short`() {
        for (l in locales) for (k in listOf("hudhud_listening", "hudhud_speaking", "hudhud_vm_ready", "hudhud_vm_heard", "hudhud_vm_thinking", "hudhud_vm_voice")) {
            val v = strings(l).getValue(k)
            assertTrue("$l $k: $v", v.codePointCount(0, v.length) <= 22)
        }
    }
}
