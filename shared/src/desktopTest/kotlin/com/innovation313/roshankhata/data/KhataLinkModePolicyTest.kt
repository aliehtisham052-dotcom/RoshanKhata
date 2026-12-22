package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The customer's page may carry three entries ([CustomerLink.Mode.LAST3]), but no screen offers it, and both the policy
 * (section 23) and the app tell the owner that no entries go (H5-10, 22 Dec 2026). A screen that offers it must come in
 * the commit that changes those words; until then nothing outside [CustomerLink] may name the mode or write the setting.
 */
class KhataLinkModePolicyTest {

    private val root: File = listOf(File(".."), File(".")).first { File(it, "docs/privacy-policy.html").isFile }

    private fun policySaysNoEntries(): Boolean =
        File(root, "docs/privacy-policy.html").readText().replace(Regex("\\s+"), " ")
            .contains("no other part of your book (entries, goods, notes, phone numbers) is sent")

    @Test
    fun `no screen can send entries to a customer's page while the policy says none go`() {
        val sources = listOf("app/src/main", "shared/src/jvmSharedMain", "shared/src/androidMain", "shared/src/desktopMain", "desktop/src/main")
            .flatMap { File(root, it).walkTopDown().filter { f -> f.extension == "kt" }.toList() }
        assertTrue("the sources were found", sources.size > 300)
        val naming = sources.filter { it.name != "CustomerLink.kt" }.filter { f ->
            f.readLines().map(String::trim).filterNot { it.startsWith("*") || it.startsWith("//") || it.startsWith("/*") }
                .any { "LAST3" in it || Regex("""setSetting\(\s*CustomerLink\.MODE""").containsMatchIn(it) }
        }.map { it.name }
        if (policySaysNoEntries()) assertEquals("these can send a customer's entries, and the policy says none go", emptyList<String>(), naming)
    }

    @Test
    fun `a book that names no mode, or one this build does not know, sends the balance only`() {
        assertEquals(CustomerLink.Mode.BALANCE, CustomerLink.Mode.of(null))
        assertEquals(CustomerLink.Mode.BALANCE, CustomerLink.Mode.of("everything"))
    }
}
