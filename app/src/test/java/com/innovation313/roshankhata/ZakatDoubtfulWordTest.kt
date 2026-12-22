package com.innovation313.roshankhata

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-180: "(excluded)" or "(counted)" follows the tick. Words only; the ruling is not touched. */
class ZakatDoubtfulWordTest {

    @Test fun `the words are chosen by the tick each time the sum is worked out`() {
        val src = BatchSource.code("ZakatActivity.kt")
        val sum = BatchSource.body(src, "recalculate")
        assertTrue(sum.contains("if (cbIncludeDoubtful.isChecked) R.string.doubtful_receivables_counted else R.string.doubtful_receivables"))
        assertFalse("not once, when the ledger loads", BatchSource.body(src, "observeLedger").contains("doubtful_receivables"))
    }

}
