package com.innovation313.roshankhata.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * H5-03 (22 Dec 2026): how long the policy says a deleted thing is kept is what [RecycleBinRule] does. Since D54 a deleted
 * customer is never swept, and the policy still said thirty days for everything.
 */
class PolicyRetentionWordsTest {

    private val english = PolicyText.section("privacy-policy.html", 27)
    private val urdu = PolicyText.section("privacy-policy-ur.html", 27)

    @Test
    fun `single things go after the rule's own days`() {
        assertTrue(RecycleBinRule.sweepMay(RecycleBinRule.Held.ALONE, deletedAt = 1L, cutoff = 2L))
        val days = RecycleBinRule.RETENTION_DAYS
        assertTrue(english.contains("A single entry, bill, cheque, cashbook row or document waits in the Recycle Bin for $days days"))
        assertTrue(urdu.contains("$days دن ری سائیکل بن میں رہتی ہے"))
    }

    @Test
    fun `a deleted customer or supplier stays until Delete forever`() {
        for (held in RecycleBinRule.Held.entries - RecycleBinRule.Held.ALONE) {
            assertFalse("$held is swept now: section 27 of both pages must say so", RecycleBinRule.sweepMay(held, deletedAt = 1L, cutoff = 2L))
        }
        assertTrue(english.contains("A deleted customer or supplier, with everything in their account, stays in the Recycle Bin until you choose Delete forever"))
        assertTrue(urdu.contains("حذف کیا گیا گاہک یا سپلائر، اپنے کھاتے کی ہر چیز سمیت، تب تک ری سائیکل بن میں رہتا ہے"))
    }
}
