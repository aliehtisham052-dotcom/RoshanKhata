package com.innovation313.roshankhata.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.innovation313.roshankhata.data.Access
import com.innovation313.roshankhata.data.AdjustReason
import com.innovation313.roshankhata.data.AuditAction
import com.innovation313.roshankhata.data.AuditChain
import com.innovation313.roshankhata.data.AuditLog
import com.innovation313.roshankhata.data.KhataDao
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.dotted
import com.innovation313.roshankhata.words.LocalWords
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.WP
import com.innovation313.roshankhata.words.Words
import com.innovation313.roshankhata.words.plural
import com.innovation313.roshankhata.words.word
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The audit log as the phone shows it (POS Phase 5): newest first, read-only,
 * with whether its seal ([AuditChain], schema 36) still holds.
 */
@Composable
fun AuditScreen(dao: KhataDao, modifier: Modifier = Modifier) {
    val c = LocalRoshanColors.current
    // Loading and "could not be read" apart from "nothing yet" (RK-128): an empty log on a till is an alarm.
    var again by remember { mutableStateOf(0) }
    // 500 rows a time (H5-05b): the page said nothing of the older ones it left out.
    var limit by rememberSaveable { mutableStateOf(AUDIT_PAGE) }
    val read by remember(again, limit) { dao.observeAudit(limit).asRead() }.collectAsState(Read.Loading)
    val rows = (read as? Read.Ready)?.value.orEmpty()
    val staff by remember { dao.observeStaff() }.collectAsState(emptyList())
    var seal by remember { mutableStateOf<AuditChain.Result?>(null) }
    // The check itself failed (23 Dec 2026, BC-3205): it said nothing, which reads as "all is well".
    var sealUnread by remember { mutableStateOf(false) }
    // L35: re-checked when the newest row changes (the window holds [limit], so its size never moves once full), not per count.
    LaunchedEffect(rows.firstOrNull()?.id) { seal = withContext(Dispatchers.IO) { runCatching { AuditChain.verifyAll { after, n -> dao.auditSliceAfter(after, n) } }.also { sealUnread = it.isFailure }.getOrNull() } }
    // Who a row concerns and which way a cash row went, looked up now (8 Nov 2026): the log keeps neither.
    val names by produceState(AuditNames.None, rows) { value = withContext(Dispatchers.IO) { AuditNames.load(dao, rows) } }
    if (read !is Read.Ready) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { ReadBox(read, onRetry = { again++ }) {} }
        return
    }
    if (rows.isEmpty()) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(word(W.audit_empty), color = c.textMuted) }
        return
    }
    LazyColumn(modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp)) {
        seal?.let { s ->
            item(key = "seal") {
                Text(
                    if (s.intact) plural(WP.audit_seal_ok_rows, s.sealed, s.sealed) else word(W.audit_seal_broken, s.brokenAt ?: 0L),
                    Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    color = if (s.intact) c.iOwe else c.owedToMe, fontSize = 13.sp, fontWeight = FontWeight.SemiBold
                )
            }
        }
        if (sealUnread) item(key = "seal-unread") {
            Text(word(W.audit_seal_not_checked), Modifier.fillMaxWidth().padding(bottom = 8.dp), color = c.owedToMe, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        items(rows, key = { it.id }) { a ->
            Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(auditActionWord(a, names), Modifier.weight(1f), color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(Format.dateTime(a.timestamp), color = c.textMuted, fontSize = 12.sp)
                }
                Text(
                    listOfNotNull(word(W.audit_by, a.user?.let { if (it == Access.OWNER) word(W.access_owner) else Format.name(it) } ?: word(W.access_owner)), auditDetail(a, staff, names)).dotted(),
                    color = c.inkSoft, fontSize = 13.sp
                )
            }
            HorizontalDivider(color = c.line)
        }
        if (rows.size >= limit) item(key = "more") {
            Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                // How many there are in all, where the seal's check has read the whole log to its end.
                seal?.takeIf { it.intact }?.let { it.sealed + it.beforeSeal }?.takeIf { it > rows.size }?.let { all ->
                    Text(word(W.showing_some, rows.size, all), color = c.textMuted, fontSize = 12.sp)
                }
                TextButton(onClick = { limit += AUDIT_PAGE }) { Text(word(W.show_more), color = c.brandGreenText) }
            }
        }
    }
}

/** How many rows of Who did what are read at a time. */
private const val AUDIT_PAGE = 500

/**
 * A row's detail in the app's words (23 Oct 2026, the review: an Urdu owner
 * read "damage -3.00", "staff:12" and an English merge summary). What is
 * stored stays as it was, so old rows read the same way; only the codes the
 * app itself writes are turned into words, and anything else shows as saved.
 */
@Composable
fun auditDetail(a: AuditLog, staff: List<com.innovation313.roshankhata.data.Staff>, names: AuditNames = AuditNames.None): String? {
    // A khata link's customer (new rows carry no detail; older ones "Send khata link · <name>").
    if (isKhataLinkRow(a)) return names.party[a.refId] ?: a.detail?.substringAfter(" \u00b7 ", "")?.takeIf { it.isNotBlank() }
    val detail = a.detail?.takeIf { it.isNotBlank() }
        // A staff row from before what changed was written: whose it is, at least.
        ?: return if (a.refTable == "staff") names.staffById[a.refId]?.let { Format.name(it) } else null
    return when (a.action) {
        // "Entry added · <customer> · Rs 800": the amount was stored as "800.00", the customer is looked up (8 Nov 2026).
        AuditAction.ENTRY_ADDED -> listOfNotNull(names.entryParty[a.refId], AuditNames.amount(detail)?.let { Format.moneyLtr(it) } ?: detail).dotted()
        // "Counted as: Opening balance · <customer>" (schema 45): the kind it became, in words; the stored detail is "NORMAL>OPENING".
        AuditAction.ENTRY_KIND_CHANGED -> com.innovation313.roshankhata.data.EntryKind.changedTo(detail)?.let { to ->
            listOfNotNull(
                word(W.entry_kind_line, word(when (com.innovation313.roshankhata.data.EntryKind.shown(to)) {
                    com.innovation313.roshankhata.data.EntryKind.OPENING -> W.pdf_stmt_opening
                    com.innovation313.roshankhata.data.EntryKind.MONEY -> W.supplier_got_money
                    else -> W.entry_kind_normal
                })),
                names.entryParty[a.refId]
            ).dotted()
        } ?: detail
        // "Supplier · No, it was a payment": what he became, and the owner's answer when he gave one (BC-2904); stored "supplier:payment".
        AuditAction.PARTY_TYPE_CHANGED -> {
            val became = when (detail.substringBefore(':')) { "customer" -> W.customer; "supplier" -> W.supplier; else -> null }
            if (became == null) detail else listOfNotNull(word(became), when (com.innovation313.roshankhata.data.TypeAnswer.of(detail)) {
                com.innovation313.roshankhata.data.TypeAnswer.SALE -> word(W.party_type_was_sale)
                com.innovation313.roshankhata.data.TypeAnswer.PAYMENT -> word(W.party_type_was_payment)
                com.innovation313.roshankhata.data.TypeAnswer.KEEP -> null
            }).dotted()
        }
        // "J-000012 · Ready": the state in the reader's words (stored "J-000012 ready").
        AuditAction.JOB_STATE -> detail.substringAfterLast(' ').takeIf { it in com.innovation313.roshankhata.data.JobCard.STATES }
            ?.let { listOf(detail.substringBeforeLast(' '), word(jobStateWord(it))).dotted() } ?: detail
        AuditAction.CASH_ADDED, AuditAction.CASH_EDITED, AuditAction.CASH_DELETED ->
            AuditNames.amount(detail)?.let { Format.moneyLtr(it) } ?: detail
        // "Hamid · Rs 5,000 · <who allowed it>": an advance or pay, and one taken back (23 Dec 2026: "5,000.00", with no sign and nobody).
        AuditAction.STAFF_PAID, AuditAction.STAFF_PAY_DELETED -> {
            val sum = detail.substringBefore(" \u00b7 ")
            listOfNotNull(names.paidStaff[a.refId], AuditNames.amount(sum)?.let { Format.moneyLtr(it) } ?: sum,
                detail.substringAfter(" \u00b7 ", "").takeIf { it.isNotBlank() }?.let { whoWord(it) }).dotted()
        }
        // "Hamid · Rs 25,000 → Rs 45,000 · Cashier → Manager · PIN changed" (StaffTrail).
        AuditAction.STAFF_ADDED, AuditAction.STAFF_EDITED, AuditAction.STAFF_REMOVED ->
            com.innovation313.roshankhata.data.StaffTrail.read(detail)?.let { staffChange(it, names.staffById[a.refId]) } ?: detail
        // "Cheque cleared · <customer> · Rs 5,000" (17 Nov 2026): the amount stored as "5,000.00", the party looked up.
        AuditAction.CHEQUE_CLEARED, AuditAction.CHEQUE_BOUNCED, AuditAction.CHEQUE_CANCELLED, AuditAction.CHEQUE_REOPENED,
        AuditAction.CHEQUE_EDITED ->
            listOfNotNull(names.chequeParty[a.refId], AuditNames.amount(detail)?.let { Format.moneyLtr(it) } ?: detail).dotted()
        // The amount, then whose PIN allowed it, when a cashier asked ("5,000.00 · Hamid").
        AuditAction.CHEQUE_UNCLEARED -> {
            val sum = detail.substringBefore(" \u00b7 ")
            listOfNotNull(names.chequeParty[a.refId], AuditNames.amount(sum)?.let { Format.moneyLtr(it) } ?: sum,
                detail.substringAfter(" \u00b7 ", "").takeIf { it.isNotBlank() }).dotted()
        }
        // A product spreadsheet: "3 added, 2 updated" in the reader's words (stored as "3 2"); a customers' file keeps its count.
        AuditAction.IMPORT -> if (a.refTable == com.innovation313.roshankhata.data.ProductImportNote.TABLE)
            com.innovation313.roshankhata.data.ProductImportNote.parse(detail)?.let { (added, updated) -> word(W.products_imported, added, updated) } ?: detail
            else detail
        // "4,555,225.00 (4,554,000.00 / 555.00)": the figure COUNTED, and the count it replaced when the day was closed again.
        AuditAction.DAY_CLOSED, AuditAction.DAY_COUNT_CORRECTED -> {
            val m = Regex("^(-?[0-9,.]+)(?: \\((-?[0-9,.]+) / (-?[0-9,.]+)\\))?\$").find(detail.trim())
            val now = m?.groupValues?.get(1)?.let { AuditNames.amount(it) }
            val was = m?.groupValues?.get(2)?.takeIf { it.isNotEmpty() }?.let { AuditNames.amount(it) }
            when {
                now == null -> detail
                was == null -> word(W.audit_day_counted, Format.moneyLtr(now))
                else -> word(W.audit_day_counted_was, Format.moneyLtr(now), Format.moneyLtr(was))
            }
        }
        // What of the entry was changed, where the computer wrote a code for it (RK-248).
        AuditAction.ENTRY_EDITED -> auditCodeWord(detail)?.let { word(it) } ?: detail
        AuditAction.STOCK_ADJUSTED -> {
            // "<reason> <signed quantity>", written by KhataDao.adjustStock.
            val reason = detail.substringBefore(' ')
            val figure = detail.substringAfter(' ', "").toDoubleOrNull()
            val known = reason in AdjustReason.ALL || reason == AdjustReason.TRANSFER
            if (!known) detail
            else listOfNotNull(
                word(adjustReasonName(reason)),
                figure?.let { (if (it > 0) "+" else "") + com.innovation313.roshankhata.ui.Calc.trim(it) }
            ).joinToString(" ")
        }
        AuditAction.PIN_WAIT -> when {
            // The account whose PIN was guessed (Access.account): the owner, a staff row, or none named.
            detail == Access.OWNER -> word(W.access_owner)
            detail.startsWith("staff:") ->
                // By the row's uid, as Access.account writes it since 23 Oct 2026; an older row has his id. Read as a number
                // only, every guessed staff PIN had lost its name (23 Dec 2026, BC-3204).
                detail.removePrefix("staff:").let { who ->
                    names.staffByUid[who] ?: who.toLongOrNull()?.let { id -> names.staffById[id] ?: staff.firstOrNull { it.id == id }?.name }
                }?.let { Format.name(it) }
            detail == "any" -> null
            else -> detail
        }
        AuditAction.BOOK_MERGED -> {
            // "entries 3 · cash 2 · sales 1 · other 0 · parties 1 · products 0 · renumbered 1" (BookMerge.detail).
            val n = Regex("([a-z]+) (\\d+)").findAll(detail).associate { it.groupValues[1] to it.groupValues[2].toInt() }
            val rows = listOf("entries", "cash", "sales", "other").sumOf { n[it] ?: 0 }
            if (n.isEmpty()) detail else word(W.merge_done, rows, n["renumbered"] ?: 0)
        }
        // The promised day as a date (PromiseLog keeps its millis).
        // The customer kept; the row's own detail is ids for the seal's proof (PartyMerges), nothing to read.
        AuditAction.PARTY_MERGED -> names.party[a.refId]
        AuditAction.PROMISE_SET -> detail.toLongOrNull()?.let { Format.dateOnly(it) } ?: detail
        else -> detail
    }
}

/** Who allowed it: the owner in the reader's words, or a manager by name. */
@Composable
private fun whoWord(who: String): String = if (who == Access.OWNER) word(W.access_owner) else Format.name(who)

@Composable
private fun staffChange(c: com.innovation313.roshankhata.data.StaffTrail.Change, name: String?): String {
    @Composable fun role(r: String?) = word(when (r) {
        com.innovation313.roshankhata.data.Role.MANAGER -> W.staff_role_manager
        com.innovation313.roshankhata.data.Role.CASHIER -> W.staff_role_cashier
        else -> W.staff_role_none
    })
    return listOfNotNull(
        // A changed name is said whole ("Old > New"), and stands for whose row it is.
        (c.name?.replaceFirst(">", " > ") ?: name)?.let { Format.name(it) },
        c.salary?.let { (was, now) -> listOfNotNull(was?.let { Format.moneyLtr(it) }, Format.moneyLtr(now)).joinToString(" > ") },
        c.role?.let { (was, now) -> if (was == null) role(now) else role(was) + " > " + role(now) },
        c.commission?.let { (was, now) -> word(W.staff_commission) + ": " + Format.ltr(was.ifEmpty { "0" } + " > " + now.ifEmpty { "0" }) },
        if (c.pin) word(W.audit_pin_changed) else null,
        if (c.phone) word(W.audit_phone_changed) else null,
        c.by?.let { whoWord(it) }
    ).dotted()
}

/** The word (a W name) for a code the computer's entry page writes as the detail of an edit; null for anything else. */
fun auditCodeWord(detail: String): String? = when (detail) {
    "signature" -> W.sig_label
    "season" -> W.tile_seasons
    else -> null
}

private fun adjustReasonName(reason: String): String = when (reason) {
    AdjustReason.COUNT -> W.adjust_reason_count
    AdjustReason.DAMAGE -> W.adjust_reason_damage
    AdjustReason.EXPIRED -> W.adjust_reason_expired
    AdjustReason.THEFT -> W.adjust_reason_theft
    AdjustReason.TRANSFER -> W.adjust_reason_transfer
    else -> W.adjust_reason_other
}

/** A khata link's audit row, new (its own actions) or old (an EXPORT on "parties" whose detail starts with the menu's words). */
private fun isKhataLinkRow(a: AuditLog): Boolean =
    a.action == AuditAction.KHATA_LINK_SENT || a.action == AuditAction.KHATA_LINK_STOPPED ||
        (a.action == AuditAction.EXPORT && a.refTable == "parties")

@Composable
fun auditActionWord(a: AuditLog, names: AuditNames = AuditNames.None): String = auditActionName(LocalWords.current, a, names)

/** The action in the app's words, for a caller that is not a composable (Hudhud's list of what was done). */
fun auditActionName(words: Words, a: AuditLog, names: AuditNames = AuditNames.None): String = when (a.action) {
    AuditAction.SALE_POSTED -> words.text(W.audit_sale_posted)
    AuditAction.SALE_VOIDED -> words.text(W.audit_sale_voided)
    AuditAction.SALE_HELD -> words.text(W.audit_sale_held)
    AuditAction.RETURN_POSTED -> words.text(W.audit_return_posted)
    AuditAction.RETURN_VOIDED -> words.text(W.audit_return_voided)
    AuditAction.DISCOUNT_OVERRIDE -> words.text(W.audit_discount_override)
    AuditAction.MANAGER_OVERRIDE -> words.text(W.audit_manager_override)
    AuditAction.PRICE_CHANGED -> words.text(W.audit_price_changed)
    AuditAction.SIGN_IN -> words.text(W.audit_sign_in)
    AuditAction.RESTORE -> words.text(W.audit_restore)
    AuditAction.IMPORT_UNDONE -> words.text(W.import_undone_title)
    AuditAction.EXPORT -> {
        // Older khata-link rows were written as an export of a customer's page; the menu's words in the detail tell which.
        val d = a.detail.orEmpty()
        when {
            a.refTable != "parties" -> words.text(W.audit_export)
            d.startsWith(words.text(W.clink_menu)) || d.startsWith("Send khata link") -> words.text(W.audit_khata_link_sent)
            d.startsWith(words.text(W.clink_stop)) || d.startsWith("Stop link") -> words.text(W.audit_khata_link_stopped)
            else -> words.text(W.audit_export)
        }
    }
    AuditAction.KHATA_LINK_SENT -> words.text(W.audit_khata_link_sent)
    AuditAction.KHATA_LINK_STOPPED -> words.text(W.audit_khata_link_stopped)
    AuditAction.STOCK_COUNT -> words.text(W.audit_stock_count)
    AuditAction.STOCK_ADJUSTED -> words.text(W.audit_stock_adjusted)
    AuditAction.ORDER_RECEIVED -> words.text(W.audit_order_received)
    AuditAction.OWNER_PIN_SET -> words.text(W.audit_owner_pin_set)
    AuditAction.OWNER_PIN_ADOPTED -> words.text(W.audit_owner_pin_adopted)
    AuditAction.COUNTER_ON -> words.text(W.audit_counter_on)
    AuditAction.COUNTER_OFF -> words.text(W.audit_counter_off)
    AuditAction.PIN_WAIT -> words.text(W.audit_pin_wait)
    AuditAction.SIGN_OUT -> words.text(W.audit_sign_out)
    AuditAction.SHIFT_OPENED -> words.text(W.audit_shift_opened)
    AuditAction.SHIFT_CLOSED -> words.text(W.audit_shift_closed)
    AuditAction.TRANSFER_OUT -> words.text(W.audit_transfer_out)
    AuditAction.TRANSFER_IN -> words.text(W.audit_transfer_in)
    AuditAction.BOOK_MERGED -> words.text(W.audit_book_merged)
    AuditAction.ENTRY_EDITED -> words.text(W.audit_entry_edited)
    AuditAction.ENTRY_DELETED -> words.text(W.audit_entry_deleted)
    AuditAction.ENTRY_ADDED -> words.text(W.audit_entry_added)
    AuditAction.ENTRY_KIND_CHANGED -> words.text(W.audit_entry_kind_changed)
    // Money in / Money out by the row's direction when it can still be read, else the neutral words.
    AuditAction.CASH_ADDED -> when (names.cashIncome[a.refId]) {
        true -> words.text(W.audit_cash_in_added)
        false -> words.text(W.audit_cash_out_added)
        null -> words.text(W.audit_cash_added)
    }
    AuditAction.CASH_EDITED -> words.text(W.audit_cash_edited)
    AuditAction.CASH_DELETED -> when (names.cashIncome[a.refId]) {
        true -> words.text(W.audit_cash_in_deleted)
        false -> words.text(W.audit_cash_out_deleted)
        null -> words.text(W.audit_cash_deleted)
    }
    AuditAction.PARTY_DELETED -> words.text(W.audit_party_deleted)
    AuditAction.PARTY_MERGED -> words.text(W.audit_party_merged)
    AuditAction.PARTY_ADDED -> words.text(W.audit_party_added)
    AuditAction.PRODUCT_ADDED -> words.text(W.audit_product_added)
    AuditAction.PRODUCT_EDITED -> words.text(W.audit_product_edited)
    AuditAction.BILL_ADDED -> words.text(W.audit_bill_added)
    AuditAction.PLAN_NEXT_DUE -> words.text(W.audit_plan_next_due)
    AuditAction.PLAN_ADDED -> words.text(W.audit_plan_added)
    AuditAction.PARTY_TYPE_CHANGED -> words.text(W.audit_party_type)
    AuditAction.CHEQUE_DELETED -> words.text(W.audit_cheque_deleted)
    AuditAction.CHEQUE_EDITED -> words.text(W.audit_cheque_edited)
    AuditAction.CHEQUE_CLEARED -> words.text(W.audit_cheque_cleared)
    AuditAction.CHEQUE_BOUNCED -> words.text(W.audit_cheque_bounced)
    AuditAction.CHEQUE_CANCELLED -> words.text(W.audit_cheque_cancelled)
    AuditAction.CHEQUE_REOPENED -> words.text(W.audit_cheque_reopened)
    AuditAction.CHEQUE_UNCLEARED -> words.text(W.audit_cheque_uncleared)
    AuditAction.BIN_RESTORED -> words.text(W.audit_bin_restored)
    AuditAction.BIN_PURGED -> words.text(W.audit_bin_purged)
    AuditAction.BIN_EMPTIED -> words.text(W.audit_bin_emptied)
    AuditAction.DAY_CLOSED -> words.text(W.audit_day_closed)
    AuditAction.DAY_COUNT_CORRECTED -> words.text(W.audit_day_count_corrected)
    AuditAction.IMPORT -> words.text(W.audit_import)
    AuditAction.BILL_DELETED -> words.text(W.audit_bill_deleted)
    AuditAction.BILL_EDITED -> words.text(W.audit_bill_edited)
    AuditAction.BILL_LINE_REMOVED -> words.text(W.audit_bill_line_removed)
    AuditAction.DOC_CONVERTED -> words.text(W.audit_doc_converted)
    AuditAction.DOC_ACCEPTED -> words.text(W.audit_doc_accepted)
    AuditAction.DOC_CANCELLED -> words.text(W.audit_doc_cancelled)
    AuditAction.DOC_DELETED -> words.text(W.audit_doc_deleted)
    AuditAction.PROMISE_SET -> words.text(W.audit_promise_set)
    // The book seal's switch (7 Nov 2026, the seal's review M9: audited, never synced).
    com.innovation313.roshankhata.data.BookSeals.AUDIT_ON -> words.text(W.audit_seal_on)
    com.innovation313.roshankhata.data.BookSeals.AUDIT_OFF -> words.text(W.audit_seal_off)
    // The backup password (17 Nov 2026, BackupPassword): set, changed, removed — never the password itself.
    com.innovation313.roshankhata.data.BackupPassword.AUDIT_SET -> words.text(W.audit_backup_pw_set)
    com.innovation313.roshankhata.data.BackupPassword.AUDIT_CHANGED -> words.text(W.audit_backup_pw_changed)
    com.innovation313.roshankhata.data.BackupPassword.AUDIT_REMOVED -> words.text(W.audit_backup_pw_removed)
    // Whether backup files that leave the device are locked (D14, 25 Nov 2026).
    com.innovation313.roshankhata.data.BackupPassword.AUDIT_FILES_PROTECTED -> words.text(W.audit_backup_files_protected)
    com.innovation313.roshankhata.data.BackupPassword.AUDIT_FILES_OPEN -> words.text(W.audit_backup_files_open)
    AuditAction.GOODS_LINKED -> words.text(W.audit_goods_linked)
    // Staff, a signature and the shop's details (H4-20, 22 Dec 2026).
    AuditAction.STAFF_ADDED -> words.text(W.audit_staff_added)
    AuditAction.STAFF_EDITED -> words.text(W.audit_staff_edited)
    AuditAction.STAFF_REMOVED -> words.text(W.audit_staff_removed)
    AuditAction.STAFF_PAID -> words.text(W.audit_staff_paid)
    AuditAction.SIGNATURE_REPLACED -> words.text(W.audit_signature_replaced)
    AuditAction.SHOP_DETAILS -> words.text(W.audit_shop_details)
    // The owner's decision of 22 Dec 2026, and nine actions whose words existed but were never asked for (BC-2201).
    AuditAction.ORDER_SAVED -> words.text(W.audit_order_saved)
    AuditAction.ORDER_SENT -> words.text(W.audit_order_sent)
    AuditAction.ORDER_CLOSED -> words.text(W.audit_order_closed)
    AuditAction.HELD_DROPPED -> words.text(W.audit_held_dropped)
    AuditAction.JOB_SAVED -> words.text(W.audit_job_saved)
    AuditAction.JOB_STATE -> words.text(W.audit_job_state)
    AuditAction.JOB_DELETED -> words.text(W.audit_job_deleted)
    AuditAction.BARCODES_GIVEN -> words.text(W.audit_barcodes_given)
    AuditAction.DOC_DESIGN -> words.text(W.audit_doc_design)
    AuditAction.SCHEME_CLAIMED -> words.text(W.audit_scheme_claimed)
    AuditAction.SCHEME_UNCLAIMED -> words.text(W.audit_scheme_unclaimed)
    AuditAction.PLAN_CLOSED -> words.text(W.audit_plan_closed)
    AuditAction.PLAN_REOPENED -> words.text(W.audit_plan_reopened)
    AuditAction.PLAN_DELETED -> words.text(W.audit_plan_deleted)
    AuditAction.CHEQUE_ADDED -> words.text(W.audit_cheque_added)
    AuditAction.PARTY_EDITED -> words.text(W.audit_party_edited)
    AuditAction.CREDIT_LIMIT -> words.text(W.audit_credit_limit)
    AuditAction.STAFF_PAY_DELETED -> words.text(W.audit_staff_pay_deleted)
    AuditAction.DOC_ADDED -> words.text(W.audit_doc_added)
    AuditAction.DOC_EDITED -> words.text(W.audit_doc_edited)
    else -> a.action
}

/**
 * What an audit row's ids stand for, read when the log is shown and never stored (8 Nov 2026, the owner's test: "Entry
 * added 800.00" named nobody and a cashbook row did not say in or out). [party]: a customer by id; [entryParty]: the
 * customer of a khata entry; [cashIncome]: which way a cashbook row went. A row whose target is gone simply has none.
 */
class AuditNames(
    val party: Map<Long?, String>,
    val entryParty: Map<Long?, String>,
    val cashIncome: Map<Long?, Boolean>,
    /** The customer or supplier of a cheque the row names (a cheque settled by hand, 17 Nov 2026). */
    val chequeParty: Map<Long?, String> = emptyMap(),
    /** The staff by the row's id and by its uid (whose PIN was guessed), and the one an advance or pay was handed to. */
    val staffById: Map<Long?, String> = emptyMap(),
    val staffByUid: Map<String, String> = emptyMap(),
    val paidStaff: Map<Long?, String> = emptyMap()
) {
    companion object {
        val None = AuditNames(emptyMap(), emptyMap(), emptyMap())

        private val CHEQUE_SETTLED = setOf(AuditAction.CHEQUE_CLEARED, AuditAction.CHEQUE_BOUNCED, AuditAction.CHEQUE_CANCELLED, AuditAction.CHEQUE_REOPENED,
            AuditAction.CHEQUE_EDITED, AuditAction.CHEQUE_UNCLEARED)

        /** "1,250.00" (what [com.innovation313.roshankhata.data.auditAmount] writes) as a number. */
        fun amount(text: String): Double? = text.trim().replace(",", "").toDoubleOrNull()

        suspend fun load(dao: KhataDao, rows: List<AuditLog>): AuditNames {
            val party = HashMap<Long?, String>()
            val entryParty = HashMap<Long?, String>()
            val cash = HashMap<Long?, Boolean>()
            val cheque = HashMap<Long?, String>()
            val paid = HashMap<Long?, String>()
            val staff = if (rows.none { it.refTable == "staff" || it.refTable == "staff_payments" || it.action == AuditAction.PIN_WAIT }) emptyList()
                else runCatching { dao.staffNamesOnce() }.getOrDefault(emptyList())
            val byId = staff.associate { (it.id as Long?) to it.name }
            for (a in rows) {
                val id = a.refId ?: continue
                runCatching {
                    when {
                        a.refTable == "parties" && (a.action == AuditAction.EXPORT || a.action == AuditAction.KHATA_LINK_SENT || a.action == AuditAction.KHATA_LINK_STOPPED || a.action == AuditAction.PARTY_MERGED) ->
                            if (id !in party) dao.getPartyName(id)?.let { party[id] = it }
                        a.refTable == "transactions" && (a.action == AuditAction.ENTRY_ADDED || a.action == AuditAction.ENTRY_KIND_CHANGED) ->
                            if (id !in entryParty) dao.getEntry(id)?.let { e -> dao.getPartyName(e.partyId)?.let { entryParty[id] = it } }
                        a.refTable == "cashbook" && (a.action == AuditAction.CASH_ADDED || a.action == AuditAction.CASH_EDITED || a.action == AuditAction.CASH_DELETED) ->
                            if (id !in cash) dao.cashIsIncome(id)?.let { cash[id] = it }
                        a.refTable == "staff_payments" ->
                            if (id !in paid) dao.staffPaymentById(id)?.let { p -> byId[p.staffId]?.let { paid[id] = it } }
                        a.refTable == "cheques" && a.action in CHEQUE_SETTLED ->
                            if (id !in cheque) dao.getCheque(id)?.let { q -> dao.getPartyName(q.partyId)?.let { cheque[id] = it } }
                    }
                }
            }
            return AuditNames(party, entryParty, cash, cheque, byId, staff.mapNotNull { s -> s.uid?.let { it to s.name } }.toMap(), paid)
        }
    }
}
