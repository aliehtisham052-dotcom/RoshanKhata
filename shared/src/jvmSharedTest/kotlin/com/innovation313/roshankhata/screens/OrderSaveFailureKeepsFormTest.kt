package com.innovation313.roshankhata.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-085: a failed order or goods-arrived keeps its form, says "not saved", and never shows an exception's English. */
class OrderSaveFailureKeepsFormTest {
    private val code = SharedScreenSource.all.getValue("OrdersScreen.kt")
    private val write = SharedScreenSource.between(code, "fun write(", "var startedLow")

    @Test
    fun theFormClosesOnlyOnSuccess() {
        val success = SharedScreenSource.between(write, "r.onSuccess", ".onFailure")
        assertTrue(success.contains("editing = null") && success.contains("receiving = null"))
        val failure = write.substring(write.indexOf(".onFailure"))
        assertTrue(failure.contains("W.save_failed_not_saved"))
        assertFalse(failure.contains("editing = null") || failure.contains("receiving = null"))
        assertTrue("a screen that is gone is told by the app", failure.contains("AppFailures.report"))
    }

    @Test
    fun bothFormsSayIt() = assertEquals(2, Regex("""failed\?\.let \{ Text\(it""").findAll(code).count())

    @Test
    fun noScreenShowsAnExceptionsWords() =
        SharedScreenSource.all.forEach { (name, text) -> assertFalse(name, Regex("""\b(it|e)\.message""").containsMatchIn(text)) }
}
