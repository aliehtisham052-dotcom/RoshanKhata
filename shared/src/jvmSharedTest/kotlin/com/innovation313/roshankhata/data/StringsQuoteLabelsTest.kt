package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-304: where the English sentence quotes a button, every language quotes that button's own words. Hudhud's spoken phrases are not buttons. */
class StringsQuoteLabelsTest {

    // A «quote» may hold another one (Farsi's own button is «علامت «برگشتی»»); the unseen direction mark is no part of a label.
    private val quoted = Regex("«\\s*((?:[^«»]|«[^«»]*»)+?)\\s*»|(?:“|”|\\\\u201C|\\\\\")\\s*(.+?)\\s*(?:”|“|»|\\\\u201D|\\\\\")")
    private fun seen(s: String) = s.replace("\\u200F", "").replace("\u200F", "").replace("…", "").trim()
    private fun quotes(s: String) = quoted.findAll(s).map { m -> seen(m.groupValues.drop(1).first { it.isNotEmpty() }) }.toList()
    private val skip = Regex("hudhud_(faith|story|chat|greet|hello|intro|chip|tab|voice|mic|can_voice|vm_example).*")

    @Test
    fun `a quoted button is the button`() {
        val en = StringsFiles.all("values")
        val labels = HashMap<String, MutableList<String>>()
        for ((k, v) in en) if (v.length < 60 && '%' !in v && '[' !in k) labels.getOrPut(v.replace("…", "").trim().lowercase()) { ArrayList() }.add(k)
        var checked = 0
        val wrong = ArrayList<String>()
        for ((key, text) in en) {
            if (skip.matches(key)) continue
            val source = quotes(text)
            if (source.isEmpty()) continue
            for (f in StringsFiles.folders - "values") {
                val mine = quotes(StringsFiles.all(f)[key] ?: continue)
                if (mine.size != source.size) continue
                for ((a, b) in source.zip(mine)) {
                    val keys = labels[a.lowercase()] ?: continue
                    checked++
                    if (keys.none { StringsFiles.all(f)[it]?.let(::seen) == b }) wrong += "$f $key: $b"
                }
            }
        }
        assertEquals(emptyList<String>(), wrong)
        assertTrue("only $checked quotes were read", checked > 100)
    }
}
