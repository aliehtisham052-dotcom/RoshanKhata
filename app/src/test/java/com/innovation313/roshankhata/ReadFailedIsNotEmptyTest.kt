package com.innovation313.roshankhata

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-195: a read that failed is said as that, with Try again; never "no seal yet" or a bare heading. */
class ReadFailedIsNotEmptyTest {

    @Test fun `the seals are empty only once they were read`() {
        val src = BatchSource.code("SealsActivity.kt")
        assertFalse("a failure is not an empty list", src.contains("getOrDefault(emptyList())"))
        assertTrue(src.contains("if (rows == null) adapter.failed() else adapter.submit(rows)"))
        assertTrue(src.contains("if (state == State.LOADED && seals.isEmpty()) View.VISIBLE"))
        assertTrue(src.contains("State.FAILED) ReadFailed.show(it) { load() }"))
    }

    @Test fun `Heir Access says it and offers the read again`() {
        val render = BatchSource.body(BatchSource.code("WarisActivity.kt"), "render")
        assertTrue(render.contains("if (read == null) { ReadFailed.show(failed) { render() }"))
        assertTrue("shown only once read", BatchSource.view("activity_waris", "tvWarisLinksEmpty").getAttribute("android:visibility") == "gone")
    }

}
