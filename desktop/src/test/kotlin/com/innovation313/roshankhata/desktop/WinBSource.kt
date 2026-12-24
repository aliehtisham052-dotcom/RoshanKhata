package com.innovation313.roshankhata.desktop

import java.io.File

/** A page's own source, for the rules no test can press a button for. Gradle runs in the module's folder; a run from the root finds it too. */
internal fun paneSource(name: String): String {
    val rel = "src/main/kotlin/com/innovation313/roshankhata/desktop/$name"
    return listOf(File(rel), File("desktop/$rel")).first { it.isFile }.readText().replace("\r\n", "\n")
}

/** A phone screen's own source (package folders before the name), for a rule both must keep. */
internal fun phoneSource(name: String): String {
    val rel = "app/src/main/java/com/innovation313/roshankhata/$name"
    return listOf(File("../$rel"), File(rel)).first { it.isFile }.readText().replace("\r\n", "\n")
}

/** The money pages (22 Dec 2026, the audit's Windows money batch). */
internal val MONEY_PANES = listOf(
    "BillEdit.kt", "BillForm.kt", "CashEditDialog.kt", "CashFlowPane.kt", "CashbookPane.kt", "ChequesPane.kt", "CounterExtras.kt",
    "CounterSalePane.kt", "CounterSettings.kt", "Documents.kt", "InventoryPane.kt", "InvoiceForm.kt", "LabelSheet.kt", "OrdersPane.kt",
    "ProductEdit.kt", "RateListPane.kt", "RecordsPanes.kt", "SchemesPane.kt", "SeasonsPane.kt", "StockPane.kt", "ThermalReceipt.kt"
)

/** The text from [start] up to [end] after it; fails where either is gone, so a moved rule is not a passed one. */
internal fun String.between(start: String, end: String): String {
    val a = indexOf(start); check(a >= 0) { "not found: $start" }
    val b = indexOf(end, a + start.length); check(b > a) { "not found after it: $end" }
    return substring(a, b)
}
