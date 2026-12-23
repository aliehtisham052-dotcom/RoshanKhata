package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.DesktopDatabase
import com.innovation313.roshankhata.data.Party
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-078 and RK-053: the party form writes only what it changed, and a changed type goes through changePartyType. */
class PartyTypeDeskTest {

    @Test
    fun `a new number leaves the limit another device wrote meanwhile`() {
        val dir = Files.createTempDirectory("rk-party").toFile()
        val db = DesktopDatabase.open(dir.resolve("khata.db"))
        try {
            runBlocking {
                val dao = db.khataDao()
                val id = dao.insertPartyAudited(Party(name = "Kamran", phone = "03001234567", isCustomer = false))
                val opened = dao.getParty(id)!!
                dao.updateParty(opened.copy(creditLimit = 50_000.0))
                assertTrue(dao.editParty(opened, opened.copy(phone = "03007654321", isCustomer = true)))
                val now = dao.getParty(id)!!
                assertEquals("03007654321", now.phone)
                assertEquals(50_000.0, now.creditLimit!!, 0.001)
                assertTrue(now.isCustomer)
            }
        } finally { db.close(); dir.deleteRecursively() }
    }

    @Test
    fun `the window never writes a whole party row back`() {
        val main = DeskSource.of("Main.kt")
        assertTrue("dao.editParty(existing, p, answer = answer)" in main)
        assertFalse("dao.updateParty(" in main)
    }
}
