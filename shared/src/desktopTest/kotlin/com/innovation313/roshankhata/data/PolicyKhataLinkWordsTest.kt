package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * RK-040 (22 Dec 2026): what the policy's two pages say of the customer khata link is what CustomerLink does. The page is
 * sealed on the device with a key that is only in the link; the policy said we could read it.
 */
class PolicyKhataLinkWordsTest {

    @Test
    fun `the page is sealed and the key is in the link, and both pages say so`() {
        val code = PolicyText.source("CustomerLink.kt")
        assertTrue("CustomerLink no longer seals the page: the policy must be rewritten", code.contains("AES/GCM/NoPadding"))
        val en = PolicyText.section("privacy-policy.html", 23)
        assertTrue(en.contains("locked on your device"))
        assertTrue(en.contains("The key is only in the link"))
        assertTrue(en.contains("keeps bytes it cannot read"))
        assertTrue("whoever holds the link reads the page", en.contains("Anyone who has the link can open the page"))
        assertTrue("what the server does see", en.contains("internet address, time and size of each request"))
        val ur = PolicyText.section("privacy-policy-ur.html", 23)
        assertTrue(ur.contains("چابی صرف لنک میں ہوتی ہے"))
        assertTrue(ur.contains("لنک جس کے پاس ہو وہ صفحہ کھول سکتا ہے"))
        assertTrue(ur.contains("انٹرنیٹ ایڈریس، وقت اور سائز"))
    }

    @Test
    fun `the top of the page no longer calls it the one thing we can read`() {
        for (page in PolicyText.PAGES) assertFalse(page, PolicyText.all(page).contains(Regex("The one exception|not locked so that we cannot|ایک استثنا")))
    }

    @Test
    fun `no entries are sent while the policy says none are`() {
        assertTrue(PolicyText.section("privacy-policy.html", 23).contains("no other part of your book (entries, goods, notes, phone numbers) is sent"))
        // CustomerLink can also send the last three entries (Mode.LAST3). No screen offers it; the day one does, section 23 changes first.
        val offered = PolicyText.kotlin("app/src/main/java", "desktop/src/main/kotlin")
            .filter { it.readText().contains(Regex("""\bMode\.LAST3\b""")) }.map { it.name }.toList()
        assertEquals("a screen offers the last three entries, and the policy says no entries go", emptyList<String>(), offered)
    }

    @Test
    fun `the heir's wait is said to rest on the relay`() {
        assertTrue(PolicyText.section("privacy-policy.html", 22).contains("the relay's clock"))
        assertTrue(PolicyText.section("privacy-policy-ur.html", 22).contains("ریلے کی گھڑی"))
    }
}
