package com.innovation313.roshankhata

import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-188: the "receive on this phone" window (BackupActivity) scrolls, so its steps are not cut under the code. */
class ReceiveDialogScrollsTest {

    @Test fun `the code and its steps stand in a scroll`() {
        assertTrue(BatchSource.body(BatchSource.code("BackupActivity.kt"), "showReceive").contains("ScrollView("))
    }

}
