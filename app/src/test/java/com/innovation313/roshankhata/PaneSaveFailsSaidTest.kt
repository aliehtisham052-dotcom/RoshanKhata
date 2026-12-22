package com.innovation313.roshankhata

import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-051, RK-052: every write of the staff screen runs on AppScope, which says "not saved"; on the screen's scope a full phone closed the app and Back cancelled the write. */
class PaneSaveFailsSaidTest {

    private val src = BatchSource.code("StaffActivity.kt")
    private val writes = Regex("""\bdao\.(insert|update|delete|clear|mark|save|edit)\w*\(""")

    @Test fun `each write stands inside an AppScope launch or the form's own Save`() {
        val found = writes.findAll(src).toList()
        assertTrue("the writes are still found: ${found.size}", found.size >= 6)
        for (m in found) {
            val before = src.substring(0, m.range.first)
            val app = maxOf(before.lastIndexOf("AppScope.launch {"), before.lastIndexOf("FormGuard.Pending({"))
            val screen = before.lastIndexOf("lifecycleScope.launch {")
            assertTrue("${m.value} is on the screen's scope", app > screen)
        }
    }

}
