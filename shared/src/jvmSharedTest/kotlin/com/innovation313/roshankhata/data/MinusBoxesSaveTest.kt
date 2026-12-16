package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.ui.Calc
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * BC-1442, BC-1443 (16 Dec 2026, final review): a figure typed below nought stops the Save that reads it, with amount_no_minus, on the
 * phone and the computer: the phone's payment plan instalment, the phone's new supplier bill total (kept as typed), the computer's
 * received order lines and supplier-bill item lines. Invented figures only.
 */
class MinusBoxesSaveTest {

    @Test fun `the one check sees a minus in any box, and nothing else`() {
        assertTrue(Calc.anyBelowZero("12", "-50"))
        assertTrue(Calc.anyBelowZero(listOf("2", "-2", "")))
        assertTrue(Calc.anyBelowZero("−5,000"))
        assertFalse(Calc.anyBelowZero("7926-35554", "-500+800", "", null))
        assertFalse(Calc.anyBelowZero(listOf<String?>(null, "450", "12.5")))
    }

    private fun src(path: String) = File(HudhudRealPages.root, path).readText()

    @Test fun `each Save that reads a magnitude asks the check first`() {
        val plans = src("app/src/main/java/com/innovation313/roshankhata/PlansActivity.kt")
        assertTrue("phone plan instalment (BC-1442)", Regex("typedBelowZero\\(etInstallment\\.text\\.toString\\(\\)\\)\\)\\s*\\{\\s*Toast\\.makeText\\(this@PlansActivity, R\\.string\\.amount_no_minus")
            .containsMatchIn(plans))
        val bills = src("app/src/main/java/com/innovation313/roshankhata/BillsActivity.kt")
        assertTrue("phone bill total says why (BC-1443)", "Calc.anyBelowZero(totalText)) R.string.amount_no_minus" in bills)
        assertTrue("phone bill total comes back as typed (BC-1443)", "restore?.totalText?.takeIf { it.isNotBlank() }?.let { etTotal.setText(it) }" in bills)
        assertTrue("both form paths pass the typed total", Regex("totalText = etTotal\\.text\\.toString\\(\\)").findAll(bills).count() >= 2)
        val orders = src("desktop/src/main/kotlin/com/innovation313/roshankhata/desktop/OrdersPane.kt")
        assertTrue("computer received order (BC-1443)", "if (Calc.anyBelowZero(got.flatMap { listOf(it.qty, it.rate) })) { problem = noMinus; return@FluentButton }" in orders)
        val billForm = src("desktop/src/main/kotlin/com/innovation313/roshankhata/desktop/BillForm.kt")
        assertTrue("computer bill item line (BC-1443)", "Calc.anyBelowZero(qty, rate) -> problem = noMinus" in billForm)
    }
}
