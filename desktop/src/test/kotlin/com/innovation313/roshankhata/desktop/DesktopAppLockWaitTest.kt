package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.Access
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** RK-038: the App Lock's wait follows the counter PIN's rule, so no clock locks the owner out for years or ends the wait. The PIN is invented. */
class DesktopAppLockWaitTest {

    private lateinit var dir: File
    private lateinit var prefs: AppPrefs
    private val waitKey = "access_pin_wait_until:$APP_LOCK_ACCOUNT"

    @Before
    fun open() {
        Access.resetForTest()
        dir = Files.createTempDirectory("rk-lockwait").toFile()
        prefs = AppPrefs(File(dir, "app.properties"))
        prefs.setPin("482615")
        Access.store = prefs.accessStore
    }

    @After
    fun close() { Access.resetForTest(); dir.deleteRecursively() }

    @Test
    fun `five misses wait, and nothing is compared meanwhile`() = runBlocking {
        repeat(5) { assertEquals(false, tryAppLock(prefs, "000000")) }
        assertNull("the right PIN is not even looked at", tryAppLock(prefs, "482615"))
        assertTrue(Access.waitSeconds(account = APP_LOCK_ACCOUNT) in 1..30)
        assertEquals("the counter's own PINs do not wait for it", 0L, Access.waitMillis(account = Access.OWNER))
    }

    @Test
    fun `a wait set while the clock ran three years fast is never past fifteen minutes`() {
        val ahead = System.currentTimeMillis() + 3L * 365 * 24 * 60 * 60 * 1000
        repeat(5) { Access.tryPin("000000", now = ahead, account = APP_LOCK_ACCOUNT) { false } }
        assertTrue(Access.waitMillis(account = APP_LOCK_ACCOUNT) in 1..15 * 60_000L)
    }

    @Test
    fun `winding the clock forward does not end the wait`() = runBlocking {
        repeat(5) { tryAppLock(prefs, "000000") }
        // What a clock an hour on would see: the stored moment already past.
        prefs.accessStore.put(waitKey, "1")
        assertTrue(Access.waitMillis(account = APP_LOCK_ACCOUNT) > 0)
    }

    @Test
    fun `the right PIN clears the count`() = runBlocking {
        repeat(4) { tryAppLock(prefs, "000000") }
        assertEquals(true, tryAppLock(prefs, "482615"))
        assertEquals(false, tryAppLock(prefs, "000000"))
        assertEquals("one miss, not the fifth", 0L, Access.waitMillis(account = APP_LOCK_ACCOUNT))
    }
}
