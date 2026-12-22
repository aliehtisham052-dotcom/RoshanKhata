package com.innovation313.roshankhata.ui

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.innovation313.roshankhata.DayBookActivity
import com.innovation313.roshankhata.LapsedActivity
import com.innovation313.roshankhata.RegisterReportActivity
import com.innovation313.roshankhata.data.Access
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** RK-033 (22 Dec 2026): a cashier cannot open the register, the lapsed customers or the day book alone; the owner can. */
@RunWith(AndroidJUnit4::class)
class RegisterReportGateTest {

    @After fun close() = PinDesk.close()

    @Test fun `the three screens need what the signed-in cashier does not have`() {
        PinDesk.open()
        for (screen in listOf(RegisterReportActivity::class.java, LapsedActivity::class.java, DayBookActivity::class.java)) {
            val p = AccessUi.needs(screen)
            assertEquals(screen.simpleName, Access.Permission.REPORTS, p)
            assertFalse(screen.simpleName, Access.can(p!!))
        }
        Access.signInOwner()
        assertTrue(Access.can(Access.Permission.REPORTS))
    }
}
