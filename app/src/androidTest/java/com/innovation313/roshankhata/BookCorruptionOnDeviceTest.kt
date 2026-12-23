package com.innovation313.roshankhata

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.test.core.app.ApplicationProvider
import com.innovation313.roshankhata.data.BookRecovery
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * A book SQLite calls corrupt is kept, not deleted (8 Nov 2026 review, C3). Android's default callback deletes
 * the file; [BookRecovery.SafeFactory] moves it to "<book>.corrupt-<time>" and holds automatic Drive backups.
 */
class BookCorruptionOnDeviceTest {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val file = File(context.cacheDir, "corruption-probe.db")

    @After fun clean() {
        BookRecovery.forget(context, file.name)
        file.parentFile?.listFiles { f -> f.name.startsWith(file.name) }?.forEach { it.delete() }
    }

    @Test
    fun a_corrupt_book_is_kept_aside_and_automatic_backup_is_held() {
        file.writeBytes(ByteArray(8192) { 0x41 }) // not a database: SQLite answers "file is not a database"
        var moved = false
        val helper = BookRecovery.SafeFactory(context, onMovedAside = { moved = true }).create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(file.absolutePath)
                .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: SupportSQLiteDatabase) {}
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        )
        // BC-1574: Android opens the name again inside this call and makes an empty book; it is never handed out.
        val given = try { helper.writableDatabase } catch (_: Exception) { null }
        assertTrue("no empty book in the damaged one's place", given == null)
        val kept = file.parentFile!!.listFiles { f -> f.name.startsWith(file.name + ".corrupt-") }.orEmpty()
        assertTrue("the damaged file is kept", kept.isNotEmpty())
        assertTrue("the framework did not delete it", kept.first().length() == 8192L)
        assertTrue("the open book was let go", moved)
        // Since B-04 (22 Dec 2026) the hold is that book's own, by its file name: the probe is a book of its own here, and the
        // open shop's backup is not held for it.
        assertTrue("automatic Drive backup of that book waits", BookRecovery.holdsBackup(context, file.name))
        BookRecovery.forget(context, file.name)
        assertFalse("and its marks are gone once the book is forgotten", BookRecovery.holdsBackup(context, file.name))
    }
}
