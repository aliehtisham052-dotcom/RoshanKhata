package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** BC-3019 (a copy just made is never the one let go) and BC-3020 (no word of our workshop in his language). */
class SyncWordsAndCopiesTest {
    @Test fun `with the clock years behind the new copy stays and the oldest others go`() {
        val times = mapOf("a" to 100L, "b" to 200L, "c" to 300L, "d" to 400L, "e" to 500L, "new" to 1L)
        assertEquals(listOf("a"), DeviceClock.beyond(times.keys.toList(), "new", 5) { times.getValue(it) })
        assertEquals(emptyList<String>(), DeviceClock.beyond(listOf("new"), "new", 5) { 0L })
    }

    @Test fun `nobody is told of a relay, in any language`() {
        val res = generateSequence(File(".").absoluteFile) { it.parentFile }.map { File(it, "app/src/main/res") }.first { it.isDirectory }
        val word = Regex("\\brelays?\\b|\\brelai\\b|ریلے|رله|ريلي|रिले(?![\u0900-\u0963])|রিলে(?![\u0980-\u09BD])|مُرحِّل|المرحّل|الترحيل|رلي(?![\u0621-\u06ff])", RegexOption.IGNORE_CASE)
        val dirs = res.listFiles { f -> f.name.startsWith("values") && File(f, "strings.xml").isFile }!!
        assertEquals(9, dirs.size)
        for (d in dirs) for (m in Regex("""<string name="([^"]+)"[^>]*>([^<]*)<""").findAll(File(d, "strings.xml").readText()))
            assertTrue("${d.name} ${m.groupValues[1]}: ${m.groupValues[2]}", !word.containsMatchIn(m.groupValues[2]))
    }
}
