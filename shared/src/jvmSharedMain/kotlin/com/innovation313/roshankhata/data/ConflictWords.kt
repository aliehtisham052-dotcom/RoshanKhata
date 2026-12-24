package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.Words

/**
 * A field of a row that two devices changed at once, said in the owner's words (Marhala 4, part 10 — the audit:
 * the phone and the computer both showed the book's own column names and stored values, "timestamp
 * 1761212345678", "isGiven 1"). Fields the owner knows by a name get it; a moment reads as a date and time,
 * money as money (a minus kept), which way an entry ran as I gave / I got; anything else stays as it was saved.
 */
object ConflictWords {
    internal val TIMES = setOf(
        "timestamp", "billDate", "invoiceDate", "dueDate", "expiryDate", "createdAt", "updatedAt", "nextDueDate", "harvestPromise", "date"
    )
    internal val MONEY = setOf(
        "amount", "totalAmount", "grandTotal", "subtotal", "paidTotal", "receivedAmount", "discountAmount", "rate", "salePrice",
        "creditPrice", "costPrice", "packPrice", "monthlySalary", "creditLimit", "installmentAmount", "paidSoFar", "openingBalance",
        "wholesalePrice", "dealerPrice"
    )
    /** Fields that keep a plain date ([DayNumber], schema 47). */
    private val DAYS = setOf("jobDue", "warrantyTill")

    /** Where a field stands in the list the owner reads: what is wrong, then the money, then the rest (22 Dec 2026, P5-27). */
    internal fun first(field: String): Int = when (field) { PROBLEM -> 0; in MONEY -> 1; else -> 2 }

    private const val PROBLEM = "problem"

    /**
     * A synced table as the owner knows it, in the app's own words (22 Dec 2026, P5-26 and W4-09): "sale_payments" stood as
     * the heading of a card. Every table of [SyncSchema] is here (ConflictTableWordsTest); any other is a plain "Entry".
     */
    fun table(words: Words, name: String): String = words.text(
        when (name) {
            "parties" -> W.change_party_type
            "transactions", "entry_items" -> W.nav_khata
            "cashbook", "day_close" -> W.cashbook
            "cheques" -> W.cheques
            "payment_plans", "installments" -> W.payment_plans
            "invoices", "invoice_items" -> W.invoices
            "supplier_bills", "bill_items" -> W.supplier_bills
            "sales", "sale_items", "sale_payments", "sale_returns", "sale_return_items" -> W.pos_title
            "products" -> W.tile_products
            "stock_adjustments" -> W.inventory_title
            "purchase_orders", "purchase_order_items" -> W.po_title
            "staff", "staff_payments" -> W.staff_title
            "staff_attendance" -> W.staff_attendance
            "schemes" -> W.schemes_title
            "loyalty" -> W.loyalty_section
            "shifts" -> W.shift_title
            "book_settings" -> W.more_settings
            else -> W.conflict_entry
        }
    )

    /** The field's name as the owner reads it. */
    fun field(words: Words, field: String): String = when (field) {
        "amount", "totalAmount", "grandTotal" -> words.text(W.amount)
        "note", PROBLEM -> words.text(W.note_label)
        "timestamp", "billDate", "invoiceDate", "date" -> words.text(W.date_label)
        "name", "itemName", "customerName", "partyName" -> words.text(W.name)
        "phone" -> words.text(W.bp_phone)
        "quantity" -> words.text(W.qty_hint)
        "rate" -> words.text(W.rate_hint)
        "isGiven" -> words.text(W.i_gave) + " / " + words.text(W.i_got)
        // R9a-01 (24 Dec 2026): every money and time this file formats has its name too (BC-3700).
        "salePrice" -> words.text(W.csv_col_sale)
        "creditPrice" -> words.text(W.csv_col_credit)
        "costPrice" -> words.text(W.csv_col_cost)
        "packPrice" -> words.text(W.product_pack_price)
        "monthlySalary" -> words.text(W.staff_salary)
        "creditLimit" -> words.text(W.credit_limit)
        "installmentAmount" -> words.text(W.plan_installment_hint)
        "subtotal" -> words.text(W.pos_subtotal)
        "discountAmount" -> words.text(W.pos_discount)
        "paidTotal", "paidSoFar" -> words.text(W.bill_state_paid)
        "receivedAmount" -> words.text(W.pdf_label_received)
        "openingBalance" -> words.text(W.pdf_stmt_opening)
        "dueDate", "nextDueDate" -> words.text(W.pdf_label_due_date)
        "expiryDate" -> words.text(W.expiry_date)
        "harvestPromise" -> words.text(W.harvest_promise_menu)
        "createdAt", "updatedAt" -> words.text(W.date_label)
        // The trades' tools (schema 47).
        "wholesalePrice" -> words.text(W.price_wholesale)
        "dealerPrice" -> words.text(W.price_dealer)
        "priceTier" -> words.text(W.party_price_list)
        "isService" -> words.text(W.tool_services)
        "warrantyMonths", "warrantyTill" -> words.text(W.warranty_months)
        "commissionPercent" -> words.text(W.staff_commission)
        "serials" -> words.text(W.serial_label)
        "jobItem" -> words.text(W.job_item)
        "jobFault" -> words.text(W.job_fault)
        "jobDue" -> words.text(W.job_due)
        "jobState" -> words.text(W.tool_jobs)
        "jobPhone" -> words.text(W.bp_phone)
        "category" -> words.text(W.csv_col_category)
        "unit", "defaultUnit" -> words.text(W.csv_col_unit)
        else -> field
    }

    /** The value as the owner reads it; null stays null (the screen shows a dash). */
    fun value(words: Words, field: String, raw: String?): String? {
        if (raw == null) return null
        return when (field) {
            in TIMES -> raw.toLongOrNull()?.takeIf { it > 0 }?.let { Format.dateTime(it) } ?: raw
            in DAYS -> raw.toIntOrNull()?.let { DayNumber.millis(it) }?.let { Format.dateOnly(it) } ?: raw
            "priceTier" -> words.text(com.innovation313.roshankhata.screens.tierWord(raw))
            "jobState" -> words.text(com.innovation313.roshankhata.screens.jobStateWord(raw))
            in MONEY -> raw.toDoubleOrNull()?.let { Format.signedIfNegative(it) } ?: raw
            // Written by LiveSync beside a row that needs the owner's eye; its other notes stay as they are.
            PROBLEM -> when (raw) {
                LiveSync.PROBLEM_TWICE -> words.text(W.conflict_stands_twice)
                LiveSync.PROBLEM_ONE_KEPT -> words.text(W.conflict_one_payment_kept)
                LiveSync.PROBLEM_BOUNCED -> words.text(W.conflict_cheque_bounced)
                LiveSync.PROBLEM_KEPT -> words.text(W.conflict_kept_in_bin)
                LiveSync.PROBLEM_SERIAL -> words.text(W.conflict_serial_twice)
                // They stood here in English in every language (BC-3850).
                LiveSync.PROBLEM_HELD_TWICE -> words.text(W.conflict_held_twice)
                LiveSync.PROBLEM_VOID_RETURN -> words.text(W.conflict_void_return)
                LiveSync.PROBLEM_OVER_RETURN -> words.text(W.conflict_over_return)
                else -> raw
            }
            "isGiven" -> when (raw) {
                "1", "true" -> words.text(W.i_gave)
                "0", "false" -> words.text(W.i_got)
                else -> raw
            }
            else -> raw
        }
    }
}
