package com.innovation313.roshankhata

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A figure's sign stands inside its left-to-right seal (22 Dec 2026, RK-120): joined on outside it ("−" + Format.moneyLtr), an
 * Urdu line drew the minus on the far side of the sum, where a loss reads as a profit.
 */
class SignInsideSealTest {
    /** A sign in quotes (or an empty "no sign") joined straight onto a sealed sum. */
    private val outside = Regex("\"(?:[+\\-−]|\\\\u2212)? ?\"\\s*\\)?\\s*\\+\\s*(?:[\\w.]+\\.)?Format\\.moneyLtr\\(")

    @Test fun `the guard knows the fault`() {
        assertTrue(outside.containsMatchIn("(if (x) \"+\" else \"\") + Format.moneyLtr(v)"))
        assertTrue(outside.containsMatchIn("(if (x) \"+\" else \"\\u2212\") + Format.moneyLtr(v)"))
        assertTrue(!outside.containsMatchIn("Format.ltr(sign + Format.money(v))"))
    }

    @Test fun `no sign is joined onto a sealed sum on the phone`() {
        val found = PhoneSource.everyKotlin().filter { outside.containsMatchIn(it.readText()) }.map { it.name }
        assertTrue("signs outside the seal: $found", found.isEmpty())
    }
}
