package com.innovation313.roshankhata.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** BC-1574: files planted at the open book's name after it was moved aside as damaged. */
@RunWith(AndroidJUnit4::class)
class BookRecoveryStrayFileTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val name get() = Businesses.activeDbFile(context)
    private val live: File get() = context.getDatabasePath(name).apply { parentFile!!.mkdirs() }

    @After fun clear() {
        context.getSharedPreferences("book_recovery", Context.MODE_PRIVATE).edit().clear().commit()
        live.parentFile!!.listFiles { f -> f.name.startsWith(name) }?.forEach { it.delete() }
    }

    private fun damaged() { live.writeText("not a book"); assertNotNull(BookRecovery.keepAside(context, live.path)) }

    private fun plant(people: Int) = SQLiteDatabase.openOrCreateDatabase(live, null).use { db ->
        db.execSQL("CREATE TABLE parties (id INTEGER PRIMARY KEY, name TEXT)")
        repeat(people) { db.execSQL("INSERT INTO parties (name) VALUES ('Person $it')") }
    }

    private fun strays() = live.parentFile!!.listFiles { f -> f.name.startsWith("$name.stray-") && !f.name.endsWith("-journal") }!!

    @Test fun `an empty file at the name is not the book, he is told and nothing is deleted`() {
        damaged(); live.writeBytes(ByteArray(0))
        BookRecovery.recoverIfNeeded(context, name)
        assertEquals("set aside, not deleted", 1, strays().size)
        assertFalse(live.exists())
        assertNotNull("he is told", BookRecovery.notice(context))
        assertTrue("and his backup waits until he read it", BookRecovery.holdsBackup(context))
        BookRecovery.acknowledge(context)
        assertFalse(BookRecovery.holdsBackup(context))
    }

    @Test fun `the empty book Android makes by itself is not the book`() {
        damaged(); plant(0)
        BookRecovery.recoverIfNeeded(context, name)
        assertEquals(1, strays().size)
        assertNotNull(BookRecovery.notice(context))
    }

    @Test fun `a book with his people in it stays where it is, and he is told`() {
        damaged(); plant(3)
        BookRecovery.recoverIfNeeded(context, name)
        assertEquals(0, strays().size)
        assertEquals(3L, Snapshots.ledgerRows(live))
        assertNotNull(BookRecovery.notice(context))
        assertFalse(BookRecovery.waits(context, name))
    }

    @Test fun `a phone that died before the move left the damaged book in place, with no false word`() {
        damaged()
        live.parentFile!!.listFiles { f -> f.name.contains(".corrupt-") }!!.first().renameTo(live)
        BookRecovery.recoverIfNeeded(context, name)
        assertTrue("left for SQLite to judge again", live.isFile)
        assertNull(BookRecovery.notice(context))
        assertFalse(BookRecovery.holdsBackup(context))
    }
}
