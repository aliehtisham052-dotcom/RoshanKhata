package com.innovation313.roshankhata

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-3200 (23 Dec 2026): Android's dialog draws a message or a list, never both, so the names of who may allow it never
 * showed. No builder in the app may set both; words over a list are the list's header (AccessUi.pickWho) or ChoiceSheet's.
 */
class MessageOrListTest {

    private val list = Regex("""\.(?:setItems|setSingleChoiceItems|setMultiChoiceItems|setAdapter|setCursor)\(""")

    /** What is chained on the builder begun at [from], the insides of every bracket left out. */
    private fun chain(src: String, from: Int): String {
        val out = StringBuilder()
        var i = from; var deep = 0
        while (i < src.length) {
            val c = src[i]
            if (c == '(' || c == '{') { if (deep == 0) out.append(c); deep++ }
            else if (c == ')' || c == '}') { deep--; if (deep < 0) break }
            else if (deep == 0) {
                if (c == '\n' && !src.substring(i).trimStart().startsWith(".")) break
                out.append(c)
            }
            i++
        }
        return out.toString()
    }

    private fun both(src: String): List<String> =
        Regex("""AlertDialog(?:Builder|\.Builder)\(""").findAll(src).map { chain(src, it.range.first) }
            .filter { it.contains(".setMessage(") && list.containsMatchIn(it) }.toList()

    @Test fun `no dialog sets a message and a list`() {
        val bad = PhoneSource.everyKotlin().flatMap { f ->
            // Comments out first: a line of words between two calls is not the chain's end.
            both(f.readText().replace("\r\n", "\n").replace(Regex("(?m)^\\s*//.*\\n"), "")).map { f.name + ": " + it.take(120) }
        }
        assertEquals(emptyList<String>(), bad)
    }

    @Test fun `the check sees the fault it is for`() {
        assertEquals(1, both("MaterialAlertDialogBuilder(a)\n  .setTitle(x)\n  .setMessage(f(y) + z)\n  .setItems(n) { _, i -> go(i) }\n  .show()\n").size)
        assertEquals(0, both("MaterialAlertDialogBuilder(a)\n  .setItems(n) { _, i -> B(a).setMessage(q).show() }\n  .show()\n").size)
    }

    @Test fun `who may allow it is a list with the words above it`() {
        val pick = PhoneSource.body(PhoneSource.kotlin("ui/AccessUi.kt"), "pickWho")
        assertTrue(pick.contains("addHeaderView(words, null, false)") && pick.contains("at - list.headerViewsCount") && !pick.contains(".setMessage("))
    }
}
