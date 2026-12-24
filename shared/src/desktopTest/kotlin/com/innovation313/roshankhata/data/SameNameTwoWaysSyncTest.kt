package com.innovation313.roshankhata.data

import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** One device renames a product to the very name the other gives a new one, before either hears of the other. */
class SameNameTwoWaysSyncTest {
    private lateinit var dir: File
    private lateinit var phone: KhataDatabase
    private lateinit var pc: KhataDatabase

    @Before fun open() {
        dir = Files.createTempDirectory("rk-same").toFile()
        phone = DesktopDatabase.open(dir.resolve("phone.db")); pc = DesktopDatabase.open(dir.resolve("pc.db"))
        runBlocking {
            val a = LiveSync.enable(phone.syncSql(), "install-phone", "Phone")
            val b = LiveSync.enable(pc.syncSql(), "install-pc", "PC", adopt = a.book to a.key)
            LiveSync.putPeer(pc.syncSql(), a.device, name = "Phone", sent = 0, recv = 0)
            LiveSync.putPeer(phone.syncSql(), b.device, name = "PC", sent = 0, recv = 0)
        }
    }

    @After fun close() { phone.close(); pc.close(); dir.deleteRecursively() }

    private suspend fun send(from: SyncSql, to: SyncSql) {
        val me = LiveSync.identity(from)!!.device; val it = LiveSync.identity(to)!!.device
        val p = LiveSync.export(from, LiveSync.state(to).peers.first { p -> p.device == me }.recv)
        val r = LiveSync.applyFrom(to, p, theirAck = LiveSync.state(from).peers.first { p -> p.device == it }.recv)
        assertTrue("$r", r is LiveSync.Applied.Done)
    }

    private suspend fun rounds(n: Int = 4) = repeat(n) { send(phone.syncSql(), pc.syncSql()); send(pc.syncSql(), phone.syncSql()) }

    private suspend fun product(db: KhataDatabase, name: String) = db.khataDao().insertProduct(
        Product(name = name, nameKey = ProductName.key(name), normalisedName = ProductName.normalised(name)))

    private suspend fun names(db: KhataDatabase) = db.khataDao().allProductsForBackup().map { it.name to it.uid }.sortedBy { it.second }

    private fun story(first: SyncSql, second: SyncSql, renamer: KhataDatabase, maker: KhataDatabase) = runBlocking {
        product(renamer, "Old Soap"); rounds()
        val d = renamer.khataDao()
        val old = d.allProductsForBackup().single()
        d.updateProduct(old.copy(name = "New Soap", nameKey = "new soap", normalisedName = "newsoap"))
        val made = product(maker, "New Soap")
        maker.khataDao().insertEntryWithItems(
            LedgerEntry(partyId = maker.khataDao().insertParty(Party(name = "Bilal")), amount = 100.0, isGiven = true, entryNumber = "RK-000001"),
            listOf(EntryItem(entryId = 0, itemName = "New Soap", quantity = 1.0, rate = 100.0, productId = made)))
        send(first, second); rounds()
        assertEquals("one name, one product", listOf("New Soap"), names(renamer).map { it.first })
        assertEquals(0, LiveSync.state(phone.syncSql()).held + LiveSync.state(pc.syncSql()).held)
        assertTrue("he is shown what was not kept", LiveSync.state(phone.syncSql()).conflicts + LiveSync.state(pc.syncSql()).conflicts > 0)
        assertEquals("the two books are one", LiveSync.fingerprint(phone.syncSql()), LiveSync.fingerprint(pc.syncSql()))
        for (db in listOf(phone, pc)) {
            val line = db.khataDao().allEntryItemsForBackup().single()
            assertTrue("the sold line still has its product", db.khataDao().allProductsForBackup().any { it.id == line.productId })
        }
    }

    @Test fun `renamed on the phone, made on the computer`() = story(phone.syncSql(), pc.syncSql(), phone, pc)
    @Test fun `renamed on the computer, made on the phone`() = story(phone.syncSql(), pc.syncSql(), pc, phone)
    @Test fun `renamed on the phone, made on the computer, the computer speaks first`() = story(pc.syncSql(), phone.syncSql(), phone, pc)
    @Test fun `renamed on the computer, made on the phone, the computer speaks first`() = story(pc.syncSql(), phone.syncSql(), pc, phone)

    private suspend fun rename(db: KhataDatabase, id: Long, name: String) {
        val p = db.khataDao().allProductsForBackup().single { it.id == id }
        db.khataDao().updateProduct(p.copy(name = name, nameKey = ProductName.key(name), normalisedName = ProductName.normalised(name)))
    }

    private suspend fun same() {
        assertEquals("the two books are one", LiveSync.fingerprint(phone.syncSql()), LiveSync.fingerprint(pc.syncSql()))
        assertEquals(0, LiveSync.state(phone.syncSql()).held + LiveSync.state(pc.syncSql()).held)
    }

    @Test fun `two products given one name, one on each device, both parcels on the road at once`() = runBlocking {
        repeat(6) { n ->
            product(phone, "A$n"); product(phone, "B$n"); rounds()
            rename(phone, phone.khataDao().allProductsForBackup().single { it.name == "A$n" }.id, "C$n")
            rename(pc, pc.khataDao().allProductsForBackup().single { it.name == "B$n" }.id, "C$n")
            val a = LiveSync.identity(phone.syncSql())!!.device; val b = LiveSync.identity(pc.syncSql())!!.device
            val toPc = LiveSync.export(phone.syncSql(), LiveSync.state(pc.syncSql()).peers.first { it.device == a }.recv)
            val toPhone = LiveSync.export(pc.syncSql(), LiveSync.state(phone.syncSql()).peers.first { it.device == b }.recv)
            LiveSync.applyFrom(pc.syncSql(), toPc, theirAck = null); LiveSync.applyFrom(phone.syncSql(), toPhone, theirAck = null)
            rounds(); same()
            assertEquals((0..n).map { "C$it" }, names(pc).map { it.first }.sorted())
        }
        // Nothing is left to say: a quiet book stays quiet.
        val before = LiveSync.lastSeq(phone.syncSql()) to LiveSync.lastSeq(pc.syncSql())
        rounds(); assertEquals(before, LiveSync.lastSeq(phone.syncSql()) to LiveSync.lastSeq(pc.syncSql()))
    }

    @Test fun `two products given one name, one on each device`() = repeat(6) { again() }

    private fun again() = runBlocking {
        close(); open()
        val a = product(phone, "Soap A"); product(phone, "Soap B"); rounds()
        rename(phone, a, "Soap C")
        rename(pc, pc.khataDao().allProductsForBackup().single { it.name == "Soap B" }.id, "Soap C")
        rounds(); same()
        assertEquals(listOf("Soap C"), names(pc).map { it.first })
    }

    @Test fun `two names swapped stay two products`() = runBlocking {
        val a = product(phone, "Red"); val b = product(phone, "Blue"); rounds()
        rename(phone, a, "For a moment"); rename(phone, b, "Red"); rename(phone, a, "Blue")
        rounds(); same()
        assertEquals(setOf("Blue", "Red"), names(pc).map { it.first }.toSet())
        assertEquals(names(phone), names(pc))
        assertEquals("no key is left stepped aside", setOf("blue", "red"), pc.khataDao().allProductsForBackup().map { it.nameKey }.toSet())
    }

    @Test fun `a new product of one name made on both is one, as before`() = runBlocking {
        product(phone, "Tea"); product(pc, "Tea"); rounds(); same()
        assertEquals(1, names(pc).size)
        rename(pc, pc.khataDao().allProductsForBackup().single().id, "Green tea"); rounds(); same()
        assertEquals(listOf("Green tea"), names(phone).map { it.first })
    }
}
