package com.innovation313.roshankhata.data

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Three faults of shape seen on 25 Dec 2026, held by reading the sources: a phone number reordered in an Urdu box
 * (BC-3901), a line's amount against its name box (BC-3902), and "Rs" parted from its number on the return form (BC-2981).
 */
class UrduFormShapeSourceTest {
    private val root: File? = generateSequence(File(".").absoluteFile) { it.parentFile }.firstOrNull { File(it, "app/src/main").isDirectory }

    private fun source(path: String): String {
        assumeTrue("the app's sources are not beside this module", root != null)
        return File(root, path).readText().replace("\r\n", "\n")
    }

    private val screens = "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/screens"

    @Test fun phoneBoxesReadLeftToRight() {
        val job = source("$screens/JobsScreen.kt")
        val box = job.substring(job.indexOf("OutlinedTextField(draft.phone"), job.indexOf("word(W.job_due)"))
        assertTrue(box.contains("TextDirection.Ltr"))
        val settings = source("app/src/main/res/layout/activity_business_settings.xml")
        val at = settings.indexOf("@+id/etBusinessPhone")
        assertTrue(settings.substring(at, settings.indexOf("/>", at)).contains("android:textDirection=\"ltr\""))
        val staff = source("app/src/main/java/com/innovation313/roshankhata/StaffActivity.kt")
        val phone = staff.indexOf("val phone = field(R.string.staff_phone")
        assertTrue(staff.substring(phone, staff.indexOf("val salary", phone)).contains("TEXT_DIRECTION_LTR"))
    }

    @Test fun aJobLinesAmountStandsApart() {
        val job = source("$screens/JobsScreen.kt")
        val row = job.substring(0, job.indexOf("if (line.productId == null) OutlinedTextField"))
        assertTrue(row.substring(row.lastIndexOf("Row(")).contains("spacedBy("))
    }

    @Test fun theReturnFormsMoneyNeverParts() {
        assertTrue(!source("$screens/ReturnForm.kt").contains("dot Format.money("))
        assertTrue(source("$screens/ShiftScreen.kt").contains("Format.moneyLtr(s.openingFloat)"))
        assertTrue(source("app/src/main/java/com/innovation313/roshankhata/ui/BinAdapter.kt").contains("Format.moneyLtr(item.amount)"))
        assertTrue(source("desktop/src/main/kotlin/com/innovation313/roshankhata/desktop/RecordsPanes.kt").contains("Format.moneyLtr(monthMoney)"))
    }
}
