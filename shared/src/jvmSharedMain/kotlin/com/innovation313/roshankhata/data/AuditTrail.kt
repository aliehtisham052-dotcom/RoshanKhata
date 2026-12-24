package com.innovation313.roshankhata.data

/**
 * One audit row for a change to what is already written (21 Oct 2026, the
 * critical review): an entry edited or deleted, a cashbook row, a customer
 * deleted, a day closed — with the signed-in name, so the log answers "who".
 * Never fails the change it records (a viewer's book refuses every write,
 * and a log that cannot be written must not undo the owner's work).
 */
suspend fun KhataDao.audit(action: String, refTable: String? = null, refId: Long? = null, detail: String? = null) {
    runCatching { log(action, Access.userName, refTable, refId, detail) }
}

/** "1,250.00" with no currency sign: the log is read in any language. */
fun auditAmount(v: Double): String = String.format(java.util.Locale.ENGLISH, "%,.2f", v)

/**
 * The tables the bin's audit rows name (BIN_RESTORED / BIN_PURGED), and the one word each platform passes to
 * [KhataDao.restoreFromBin] and [KhataDao.purgeFromBin] (17 Nov 2026, BC-222). The strings are the tables' own names,
 * as the rows written before this already say them.
 */
object BinTable {
    const val PARTIES = "parties"
    const val ENTRIES = "transactions"
    const val CASH = "cashbook"
    const val CHEQUES = "cheques"
    const val BILLS = "supplier_bills"
    const val DOCUMENTS = "invoices"
    const val SCHEMES = "schemes"
}

/**
 * A product spreadsheet brought in, as its IMPORT row says it (17 Nov 2026, BC-224): refTable "products", detail
 * "<added> <updated>" in plain digits, so Who did what words it in the reader's language ([parse]). Rows written by the
 * computer before this name no table and carry the sentence in the language of the day; they are shown as written.
 */
object ProductImportNote {
    const val TABLE = "products"

    fun detail(added: Int, updated: Int): String = "$added $updated"

    /** (added, updated), or null for any other text. */
    fun parse(detail: String?): Pair<Int, Int>? {
        val parts = detail?.trim()?.split(' ') ?: return null
        if (parts.size != 2) return null
        val added = parts[0].toIntOrNull()?.takeIf { it >= 0 } ?: return null
        val updated = parts[1].toIntOrNull()?.takeIf { it >= 0 } ?: return null
        return added to updated
    }
}

/**
 * What a staff row's audit says was changed (23 Dec 2026, BC-3204): "worker edited" was all it said of a salary raised
 * from 25,000 to 45,000 and of a cashier made a manager. Kept as codes, so the log is worded in the reader's language:
 * "salary=25,000.00>45,000.00|role=CASHIER>MANAGER|pin|phone", a new name last ("name=Old>New"), and who gave the PIN as
 * the first ("by=owner"). The PIN itself and the phone number are never written.
 */
object StaffTrail {
    class Change(val by: String?, val salary: Pair<Double?, Double>?, val role: Pair<String?, String?>?, val pin: Boolean, val phone: Boolean, val name: String?,
        /** What he earns on his sales, before and after ([Commission], schema 47): "" for none. */
        val commission: Pair<String, String>? = null)

    fun edited(before: Staff, after: Staff, allowedBy: String? = null): String? = listOfNotNull(
        by(allowedBy),
        if (before.monthlySalary != after.monthlySalary) "salary=${auditAmount(before.monthlySalary)}>${auditAmount(after.monthlySalary)}" else null,
        if (before.role != after.role) "role=${before.role.orEmpty()}>${after.role.orEmpty()}" else null,
        if (before.pinHash != after.pinHash) "pin" else null,
        if (before.phone != after.phone) "phone" else null,
        if (before.commissionPercent != after.commissionPercent) "commission=${percent(before.commissionPercent)}>${percent(after.commissionPercent)}" else null,
        if (before.name != after.name) "name=${before.name}>${after.name}" else null
    ).joinToString("|").ifEmpty { null }

    /** A new worker: the salary he starts on, and his counter login when he has one. */
    fun added(staff: Staff, allowedBy: String? = null): String = listOfNotNull(
        by(allowedBy), "salary=>${auditAmount(staff.monthlySalary)}", staff.role?.let { "role=>$it" },
        staff.commissionPercent?.let { "commission=>${percent(it)}" }
    ).joinToString("|")

    private fun percent(p: Double?): String = p?.let { Digits.toLatin(com.innovation313.roshankhata.ui.Calc.trim(it)) }.orEmpty()

    private fun by(who: String?) = who?.takeIf { it.isNotBlank() }?.let { "by=" + it.replace('|', ' ') }

    /** [edited]'s and [added]'s text read back; null for any other. */
    fun read(detail: String): Change? {
        val nameAt = if (detail.startsWith("name=")) 0 else detail.indexOf("|name=").let { if (it < 0) -1 else it + 1 }
        val codes = (if (nameAt < 0) detail else detail.substring(0, nameAt)).split('|').filter { it.isNotEmpty() }
        if (codes.any { it != "pin" && it != "phone" && it.substringBefore('=', "") !in setOf("by", "salary", "role", "commission") }) return null
        fun pair(key: String) = codes.firstOrNull { it.startsWith("$key=") }?.substringAfter('=')
        fun figure(t: String) = t.replace(",", "").toDoubleOrNull()
        return Change(
            by = pair("by"),
            salary = pair("salary")?.let { t -> figure(t.substringAfter('>'))?.let { figure(t.substringBefore('>')) to it } },
            role = pair("role")?.let { t -> t.substringBefore('>').ifEmpty { null } to t.substringAfter('>').ifEmpty { null } },
            pin = "pin" in codes, phone = "phone" in codes,
            name = if (nameAt < 0) null else detail.substring(nameAt + 5),
            commission = pair("commission")?.let { it.substringBefore('>') to it.substringAfter('>') }
        )
    }
}
