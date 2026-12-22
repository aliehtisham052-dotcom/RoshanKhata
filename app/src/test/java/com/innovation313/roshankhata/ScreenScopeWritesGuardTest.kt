package com.innovation313.roshankhata

import org.junit.Assert.assertTrue
import org.junit.Test

/** Writes that leaving or turning the screen must not cut off run on the app's scope, and a refusal is said (22 Dec 2026, D-03, D-09, D-18). */
class ScreenScopeWritesGuardTest {
    @Test fun `returns, voids and the counter settings are written on AppScope`() {
        val counter = PhoneSources.kt("CounterSaleActivity.kt")
        for ((fn, write) in listOf("startReturn" to "postReturn(", "askVoid" to "voidSale(", "askVoidReturn" to "voidReturn(", "counterSettings" to "setSetting(")) {
            val body = PhoneSources.body(counter, fn)
            val at = body.indexOf(write)
            assertTrue("$fn writes with $write", at > 0)
            val scope = maxOf(body.lastIndexOf("AppScope.async", at), body.lastIndexOf("AppScope.launch", at))
            assertTrue("$fn: $write is not on AppScope", scope > body.lastIndexOf("lifecycleScope.launch", at))
            assertTrue("$fn: a refusal is caught", body.substring(scope, at).contains("runCatching"))
        }
    }

    @Test fun `a posted return lets its kept form go in the same job`() {
        val post = PhoneSources.body(PhoneSources.kt("CounterSaleActivity.kt"), "startReturn")
        val job = post.substring(post.indexOf("AppScope.async"), post.indexOf("work.await()"))
        assertTrue(job.contains("if (r.isSuccess)") && job.contains("returnKeep.write(null)"))
    }

    @Test fun `a ticket is let go before the sale is written`() {
        val complete = PhoneSources.body(PhoneSources.kt("CounterSaleActivity.kt"), "complete")
        assertTrue(complete.indexOf("forgetTicket()") in 1 until complete.indexOf("Counter.post(book, ticket)"))
    }
}
