package com.innovation313.roshankhata

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-201: a message is about the action that failed. */
class WrongMessageGuardTest {

    @Test fun `no browser is not "no email app"`() {
        val open = BatchSource.body(BatchSource.code("AboutActivity.kt"), "openPrivacyPolicy")
        assertTrue(open.contains("R.string.no_browser, PRIVACY_POLICY_URL"))
        assertFalse(open.contains("report_no_email"))
    }

    @Test fun `the payment form does not ask for a name`() {
        val pay = BatchSource.body(BatchSource.code("StaffActivity.kt"), "handOver")
        assertFalse(pay.contains("R.string.staff_invalid"))
        assertTrue(pay.contains("R.string.enter_valid_amount"))
    }

    @Test fun `the heir's page offers no tap that is not there`() {
        assertFalse(BatchSource.code("WarisActivity.kt").contains("waris_heir_copy_banner"))
    }

}
