package com.innovation313.roshankhata.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** B-04 (22 Dec 2026): a damaged closed shop holds its own automatic backup, not the open shop's. */
@RunWith(AndroidJUnit4::class)
class BookRecoveryPerShopTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val prefs get() = context.getSharedPreferences("book_recovery", Context.MODE_PRIVATE)
    private val closed = "roshan_khata_b2.db"

    @After fun clear() { prefs.edit().clear().commit() }

    @Test fun `a damaged closed shop does not hold the open one`() {
        val file = context.getDatabasePath(closed).apply { parentFile!!.mkdirs(); writeText("not a book") }
        assertNotNull(BookRecovery.keepAside(context, file.path))
        assertFalse("moved, not copied", file.exists())
        assertTrue(BookRecovery.waits(context, closed))
        assertTrue("that shop's own backup waits", BookRecovery.holdsBackup(context, closed))
        assertFalse("the open shop's goes on", BookRecovery.holdsBackup(context))
        assertNull("and it has no notice of it", BookRecovery.notice(context))
    }

    @Test fun `a hold an older version wrote for the whole phone is about the shop whose book waits`() {
        val here = Businesses.activeDbFile(context)
        prefs.edit().clear().putBoolean("hold_auto_backup", true).putBoolean("pending:shop_nine.db", true).commit()
        assertFalse(BookRecovery.holdsBackup(context, here))
        assertTrue(BookRecovery.holdsBackup(context, "shop_nine.db"))
        prefs.edit().clear().putBoolean("hold_auto_backup", true).putBoolean("notice", true).commit()
        assertTrue("its notice is still to be read", BookRecovery.holdsBackup(context, here))
        BookRecovery.acknowledge(context)
        assertFalse(BookRecovery.holdsBackup(context, here))
        assertNull(BookRecovery.notice(context))
    }
}
