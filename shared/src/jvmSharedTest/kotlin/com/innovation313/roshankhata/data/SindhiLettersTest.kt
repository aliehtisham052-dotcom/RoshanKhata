package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-295 (X2b-20): Sindhi writes gh and jh with its own letters, so search and spelling meet. */
class SindhiLettersTest {
    @Test
    fun `no Urdu letters stand in Sindhi words`() {
        val wrong = Regex("گھ|جھ|پلے")
        assertEquals(emptyList<String>(), StringsFiles.all("values-sd").filterKeys { !Regex("hudhud_(faith|story|chat|greet|chip).*").matches(it) }
            .filterValues { wrong.containsMatchIn(it) }.keys.toList())
        assertTrue(StringsFiles.text("values-sd", "delete_item").contains(StringsFiles.text("values-sd", "delete")))
    }
}
