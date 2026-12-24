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

    @Test fun `pay and removal go through the audited calls`() {
        assertTrue(src.contains("dao.insertStaffPaymentAudited(") && !src.contains("dao.insertStaffPayment("))
        assertTrue(BatchSource.body(src, "askRemove").contains("dao.editStaff(person, person.copy(isActive = false), allowedBy = by)"))
    }

    @Test fun `a new name during an open shift is refused in words and the form stays`() {
        val edit = BatchSource.body(src, "editStaff")
        assertTrue(edit.contains("catch (e: StaffRenameRefused)"))
        val said = edit.substringAfter("} else if (openShift").substringBefore("} else if (gone)")
        assertTrue(said.contains("R.string.staff_rename_open_shift") && said.contains("saving = false") && !said.contains("dismiss"))
    }
}
