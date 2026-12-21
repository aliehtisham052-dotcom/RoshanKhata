package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.ui.Calc
import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * 21 Dec 2026 review, L2 (BC-1575): the phone's count correction took a minus figure (a signed box, no check) and both
 * platforms wrote it through saveDayClose, whose DAY_CLOSED audit row made the corrector "closed by". The phone's
 * screen cannot be compiled here: its lines are held by reading them (a scan, not a run); the DAO's behaviour is
 * DayCountCorrectionTest's (desktopTest, CI only).
 */
class DayCountCorrectionSourceTest {
    private val root: File? = generateSequence(File(".").absoluteFile) { it.parentFile }.firstOrNull { File(it, "app/src/main").isDirectory }

    private fun text(path: String): String {
        assumeTrue("the app's sources are not beside this module", root != null)
        return File(root, path).readText().replace("\r\n", "\n")
    }

    @Test fun theCloseFormsMinusRuleCatchesTheCorrectionsFigure() {
        assertTrue(Calc.typedBelowZero("-500"))
        assertFalse(Calc.typedBelowZero("500"))
    }

    @Test fun thePhoneRefusesAMinusCountWithTheCloseFormsWords() {
        val s = text("app/src/main/java/com/innovation313/roshankhata/CashbookActivity.kt")
        val fn = s.substring(s.indexOf("private fun correctCount("), s.indexOf("\n    }\n", s.indexOf("private fun correctCount(")))
        val minus = fn.indexOf("Calc.typedBelowZero(etCount.text.toString())")
        assertTrue("checked before the figure is read", minus in 0 until fn.indexOf("Digits.parse(etCount.text)"))
        assertTrue(fn.indexOf("R.string.amount_no_minus") > minus)
        assertTrue("a parsed minus is refused too", fn.contains("figure == null || figure < 0.0"))
        assertTrue(fn.contains("dao.correctDayClose(c.id,"))
        assertFalse("never through saveDayClose again", fn.contains("saveDayClose("))
    }

    @Test fun theComputerCorrectsThroughTheSameDaoCall() {
        val s = text("desktop/src/main/kotlin/com/innovation313/roshankhata/desktop/CashbookPane.kt")
        val fn = s.substring(s.indexOf("fun CorrectCountDialog("))
        val dialog = fn.substring(0, fn.indexOf("\n}\n"))
        assertTrue(dialog.contains("dao.correctDayClose(close.id,"))
        assertFalse(dialog.contains("saveDayClose("))
    }

    @Test fun closedByReadsOnlyTheClose() {
        val dao = text("shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/KhataDao.kt")
        assertTrue(dao.contains("SELECT user FROM audit_log WHERE action = 'day_closed' AND refTable = 'day_close' AND refId = :id"))
        val fix = dao.substring(dao.indexOf("suspend fun correctDayClose("), dao.indexOf("suspend fun dayCloseById("))
        assertTrue(fix.contains("log(AuditAction.DAY_COUNT_CORRECTED"))
        assertFalse(fix.contains("AuditAction.DAY_CLOSED"))
        assertTrue(fix.contains("require(counted.isFinite() && counted >= 0.0)"))
    }
}
