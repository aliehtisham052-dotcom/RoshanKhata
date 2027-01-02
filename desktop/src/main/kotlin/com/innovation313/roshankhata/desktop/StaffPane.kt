package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.innovation313.roshankhata.data.DateWords
import com.innovation313.roshankhata.data.KhataDao
import com.innovation313.roshankhata.data.Payroll
import com.innovation313.roshankhata.data.Staff
import com.innovation313.roshankhata.data.StaffAttendance
import com.innovation313.roshankhata.data.StaffPayment
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.ui.Calc
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.dot
import com.innovation313.roshankhata.ui.dotted
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.word
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.Calendar

/** What this flow reads as a [LoadState]: a failed read is said, and never looks like "no staff" or a month with no marks. */
internal fun <T> Flow<T>.loads(where: String): Flow<LoadState<T>> =
    map<T, LoadState<T>> { LoadState.Ready(it) }.catch { DeskKit.note(where, it); emit(LoadState.Failed) }

/** Next goes on only to a month that has begun: a day that has not come is not marked (22 Dec 2026, the audit). */
internal fun mayStepOn(monthEnd: Long, now: Long): Boolean = monthEnd <= now

/** The last day of the open month that may be marked: today, or the month's own last day once it is over. */
internal fun lastMarkable(monthEnd: Long, now: Long): Long = minOf(now, monthEnd - 1)

/**
 * The moment written for money handed over on [day]: now for today, else the middle of that day. Midnight would file it
 * in the day before, which the drawer's working day runs into (DayCloseMath.businessDayOf).
 */
internal fun paidMoment(day: Long, now: Long): Long =
    if (Payroll.dayOf(day) == Payroll.dayOf(now)) now
    else Calendar.getInstance().apply { timeInMillis = Payroll.dayOf(day); set(Calendar.HOUR_OF_DAY, 12) }.timeInMillis

/**
 * Staff & salary on the computer (KMP Phase 7l; Marhala 4, part 9 — the page frame), the phone's StaffActivity:
 * a month at a time, each person's absent / half / leave days, what they earned (shared Payroll.month), advances
 * and salary paid, and what is still to pay. Mark a day (within the open month: a day picked outside it was
 * written where this page never shows it), hand over an advance or salary, add, edit, remove (kept in the
 * backup, as on the phone). The month's arrows point the reader's way; the counter-mode help is said once, in its
 * own window; the dialogs are the app's.
 */
@Composable
fun StaffPane(dao: KhataDao, shopName: String? = null) {
    val c = LocalRoshanColors.current
    val scope = rememberSaveScope()
    val words = com.innovation313.roshankhata.words.LocalWords.current
    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    // Whose PIN opened this page for a cashier; the writes below carry it (BC-3203).
    val by = LocalAllowedBy.current
    var again by remember { mutableStateOf(0) }
    var monthAt by remember { mutableStateOf(System.currentTimeMillis()) }
    val (from, to, days) = Payroll.monthRange(monthAt)
    val staffLoad by key(again) { remember { dao.observeStaff().loads("Staff") }.collectAsState(LoadState.Reading) }
    // Keyed by the month, so a month's title never stands over the marks and pay of the one before it.
    val marksLoad by key(from, again) { remember { dao.observeAttendanceBetween(from, to).loads("Attendance") }.collectAsState(LoadState.Reading) }
    val paysLoad by key(from, again) { remember { dao.observeStaffPaymentsBetween(from, to).loads("Staff payments") }.collectAsState(LoadState.Reading) }
    val marks = (marksLoad as? LoadState.Ready)?.value
    val pays = (paysLoad as? LoadState.Ready)?.value
    // What each earned on his counter tickets this month (schema 47); read again whenever a ticket or a return is written.
    var sold by remember(from) { mutableStateOf<Map<Long, Double>>(emptyMap()) }
    LaunchedEffect(from) {
        loadOrFail("Commission") { dao.observeCommissionSources().collect { sold = withContext(Dispatchers.IO) { com.innovation313.roshankhata.data.Commission.between(dao, from, to) } } }
    }
    var editing by rememberSaveable { mutableStateOf<Staff?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var marking by remember { mutableStateOf<Staff?>(null) }
    var handing by rememberSaveable { mutableStateOf<Pair<Staff, Int>?>(null) }
    var removing by remember { mutableStateOf<Staff?>(null) }
    var payments by remember { mutableStateOf<Staff?>(null) }
    // The owner's own controls (21 Oct 2026): the book's owner PIN and this computer's counter mode.
    var ownerPinOpen by remember { mutableStateOf(false) }
    var counterOpen by remember { mutableStateOf(false) }
    var hasOwnerPin by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(ownerPinOpen, counterOpen) {
        hasOwnerPin = withContext(Dispatchers.IO) { com.innovation313.roshankhata.data.Access.ownerPin(dao) != null }
    }
    if (ownerPinOpen) OwnerPinDialog(dao, hasOwnerPin == true) { ownerPinOpen = false }
    if (counterOpen) CounterModeDialog(dao, !com.innovation313.roshankhata.data.Access.counterMode) { counterOpen = false }

    fun shift(by: Int) {
        monthAt = Calendar.getInstance().apply { timeInMillis = from; add(Calendar.MONTH, by) }.timeInMillis
    }

    FluentPage(word(W.staff_title), word(W.staff_subtitle), scroll = false, actions = {
        FluentButton(word(W.staff_add), { adding = true }, kind = ButtonKind.ACCENT, icon = "ic_add_plain")
    }) {
        // The counter's two locks in a row of their own (Marhala 4 — the proof: in Urdu the head held three buttons
        // and the third, Add staff, was cut off at the window's edge).
        Row(
            Modifier.fillMaxWidth().card().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Glyph("ic_shield_check", Look.accent, 18)
            Text(word(W.access_who), Modifier.weight(1f), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            FluentButton(word(if (hasOwnerPin == true) W.access_owner_pin_change else W.access_owner_pin_set), { ownerPinOpen = true }, kind = ButtonKind.STANDARD)
            FluentButton(
                word(if (com.innovation313.roshankhata.data.Access.counterMode) W.access_counter_on_label else W.access_counter_off_label),
                { counterOpen = true }, kind = ButtonKind.STANDARD
            )
        }
        Row(Modifier.fillMaxWidth().card().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            MonthStep(word(W.staff_prev_month), back = true) { shift(-1) }
            Text(DateWords.format("MMMM yyyy", from), Modifier.weight(1f), color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            MonthStep(word(W.staff_next_month), back = false, enabled = mayStepOn(to, System.currentTimeMillis())) { shift(1) }
        }
        val staff = (staffLoad as? LoadState.Ready)?.value
        val unread = listOf(staffLoad, marksLoad, paysLoad).firstOrNull { it is LoadState.Failed } ?: LoadState.Reading
        if (staff == null || marks == null || pays == null) LoadBox(unread, { again++ }) { }
        else if (staff.isEmpty()) {
            EmptyState("ic_people", word(W.staff_none), null, Modifier.weight(1f)) {
                FluentButton(word(W.staff_add), { adding = true }, kind = ButtonKind.ACCENT, icon = "ic_add_plain")
            }
        } else {
            ListBox(modifier = Modifier.fillMaxWidth().weight(1f), spacing = 10) {
                items(staff, key = { it.id }) { person ->
                    val mine = marks.filter { it.staffId == person.id }
                    val m = Payroll.month(person.monthlySalary, days, mine.map { it.status }, pays.filter { it.staffId == person.id }, sold[person.id] ?: 0.0)
                    Row(Modifier.fillMaxWidth().card().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Avatar(person.name, 40, id = person.id)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(Format.name(person.name), Modifier.weight(1f, fill = false), color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                if (person.role != null) Tag(roleWord(person.role), Look.accent, Look.accentTint)
                            }
                            Text(word(W.staff_salary_line, Format.moneyLtr(person.monthlySalary)), color = c.inkSoft, fontSize = 13.sp)
                            Text(word(W.staff_counts, m.absent.toString(), m.half.toString(), m.leave.toString()), color = c.inkSoft, fontSize = 13.sp)
                            if (m.commission != 0.0) Text(word(W.staff_commission_line, Format.moneyLtr(m.commission)), color = c.inkSoft, fontSize = 13.sp)
                            Text(word(W.staff_money, Format.moneyLtr(m.earned), Format.moneyLtr(m.advances), Format.moneyLtr(m.paid)), color = c.inkSoft, fontSize = 13.sp)
                            Text(
                                when {
                                    m.due > com.innovation313.roshankhata.data.Money.halfCoin -> word(W.staff_due, Format.moneyLtr(m.due))
                                    m.due < -com.innovation313.roshankhata.data.Money.halfCoin -> word(W.staff_overpaid, Format.moneyLtr(-m.due))
                                    else -> word(W.staff_settled)
                                },
                                // The khata's own rule (RK-182, the owner's yes 22 Dec 2026): money the shop owes is green, money to get back is red.
                                color = when { m.due > com.innovation313.roshankhata.data.Money.halfCoin -> c.iOwe; m.due < -com.innovation313.roshankhata.data.Money.halfCoin -> c.owedToMe; else -> c.ink },
                                fontSize = 15.sp, fontWeight = FontWeight.Bold
                            )
                            PillRow(Modifier.fillMaxWidth()) {
                                FluentButton(word(W.staff_attendance), { marking = person }, kind = ButtonKind.STANDARD, icon = "ic_calendar")
                                FluentButton(word(W.staff_advance), { handing = person to Payroll.ADVANCE }, kind = ButtonKind.STANDARD)
                                FluentButton(word(W.staff_pay), { handing = person to Payroll.SALARY }, kind = ButtonKind.STANDARD)
                                FluentButton(word(W.staff_payments_month), { payments = person }, kind = ButtonKind.SUBTLE)
                                // The phone's slip on a sheet: the preview prints it or keeps it as a PDF (R4-14). The page's own
                                // gate stands before it, and like the phone's message it writes no row.
                                FluentButton(word(W.staff_slip_open), {
                                    StatementPrint.show(paySlipSheet(words, rtl, shopName, person, m, from), words.text(W.staff_slip_open))
                                }, kind = ButtonKind.SUBTLE, icon = "ic_pdf_doc")
                                FluentButton(word(W.staff_edit), { editing = person }, kind = ButtonKind.SUBTLE, icon = "ic_edit")
                                FluentButton(word(W.staff_remove), { removing = person }, kind = ButtonKind.DANGER)
                            }
                        }
                    }
                }
            }
        }
    }

    if (adding || editing != null) {
        val person = editing
        var name by rememberSaveable(person) { mutableStateOf(person?.name.orEmpty()) }
        var phone by rememberSaveable(person) { mutableStateOf(person?.phone.orEmpty()) }
        var salary by rememberSaveable(person) { mutableStateOf(person?.monthlySalary?.let { Calc.trim(it) }.orEmpty()) }
        // A percent of what he sells at the counter (schema 47): where the owner switched it on, or he already has one.
        var percent by rememberSaveable(person) { mutableStateOf(person?.commissionPercent?.let { Calc.trim(it) }.orEmpty()) }
        var badPercent by remember(person) { mutableStateOf(false) }
        val paysCommission = person?.commissionPercent != null || com.innovation313.roshankhata.data.ShopTool.COMMISSION in LocalTrade.current.tools
        // One error under each box, gone once that box is typed in (it said "a name and an amount" for either, and stayed).
        var noName by remember(person) { mutableStateOf(false) }
        var badSalary by remember(person) { mutableStateOf(false) }
        val saving = rememberSaving()
        // Counter login (POS Phase 5): a role and a PIN; only the owner sets them.
        var role by rememberSaveable(person) { mutableStateOf(person?.role) }
        var pin by remember(person) { mutableStateOf("") }
        var badPin by remember(person) { mutableStateOf(false) }
        // Two staff of one name would share a shift and a drawer (23 Oct 2026, the review).
        var nameTaken by remember(person) { mutableStateOf(false) }
        // His open shift is under the old name; renamed, no one could close it (the DAO refuses).
        var shiftOpen by remember(person) { mutableStateOf(false) }
        val mayEditLogin = com.innovation313.roshankhata.data.Access.can(com.innovation313.roshankhata.data.Access.Permission.STAFF)
        val close = { adding = false; editing = null }
        val title = word(if (person == null) W.staff_add else W.staff_edit)
        fun save() {
            val n = name.trim()
            val s = Calc.evalMoney(salary)
            noName = n.isEmpty()
            badSalary = s == null
            val typedPercent = percent.trim().takeIf { it.isNotEmpty() }?.let { Calc.evalPercent(it) ?: -1.0 }
            badPercent = typedPercent != null && (typedPercent < 0.0 || typedPercent > com.innovation313.roshankhata.data.Commission.MAX_PERCENT)
            if (noName || s == null || badPercent) return
            val share = com.innovation313.roshankhata.data.Commission.kept(typedPercent)
            val p = phone.trim().ifEmpty { null }
            // A role needs a PIN the first time; a blank PIN later keeps the old one.
            // A staff login without an owner PIN would let anyone sign in as the owner: set it first.
            if (mayEditLogin && role != null && hasOwnerPin != true) { ownerPinOpen = true; return }
            val needsPin = mayEditLogin && role != null && (person?.pinHash == null || pin.isNotEmpty())
            if (needsPin && !com.innovation313.roshankhata.data.PinHash.valid(pin)) { badPin = true; return }
            val login: (Staff) -> Staff = { st ->
                if (!mayEditLogin) st
                else if (role == null) st.copy(role = null, pinHash = null, pinSalt = null)
                else if (pin.isNotEmpty()) { val salt = com.innovation313.roshankhata.data.PinHash.salt(); st.copy(role = role, pinSalt = salt, pinHash = com.innovation313.roshankhata.data.PinHash.hash(pin, salt)) }
                else st.copy(role = role)
            }
            // The second click of a double click does nothing (two workers of one name, two salaries); a new name is checked
            // and written in one transaction, an edit writes only what this form changed.
            saving.run(scope) {
                val taken = try { withContext(Dispatchers.IO) {
                    if (person == null) dao.saveStaffIfNameFree(login(Staff(name = n, phone = p, monthlySalary = s, commissionPercent = share)), by) == null
                    else dao.staffNameTaken(n, person.id) || run {
                        check(dao.editStaff(person, login(person.copy(name = n, phone = p, monthlySalary = s, commissionPercent = share)), allowedBy = by)) { "This worker is no longer in the book" }
                        false
                    }
                } } catch (e: com.innovation313.roshankhata.data.StaffRenameRefused) {
                    shiftOpen = true
                    return@run
                }
                if (taken) nameTaken = true else close()
            }
        }
        AppDialog(onCloseRequest = close, dirty = {
            name != person?.name.orEmpty() || phone != person?.phone.orEmpty() || salary != person?.monthlySalary?.let { Calc.trim(it) }.orEmpty() ||
                pin.isNotEmpty() || role != person?.role || percent != person?.commissionPercent?.let { Calc.trim(it) }.orEmpty()
        }, title = title,
            state = androidx.compose.ui.window.rememberDialogState(width = fitW(520.dp), height = fitH((if (mayEditLogin) 620.dp else 420.dp) + (if (paysCommission) 110.dp else 0.dp)))) {
            DialogFrame(title, onClose = close, footer = {
                CancelButton(close, kind = ButtonKind.STANDARD)
                FluentButton(word(W.save), { save() }, kind = ButtonKind.ACCENT, icon = "ic_check_plain", enabled = !saving.busy)
            }) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val focus = rememberFocusFirstEmpty(name.isNotBlank(), phone.isNotBlank())
                    FluentField(name, { name = it; nameTaken = false; noName = false; shiftOpen = false }, Modifier.fillMaxWidth(), label = word(W.staff_name), focusRequester = focus[0])
                    if (noName) StatusText(word(W.enter_name), bad = true)
                    if (nameTaken) StatusText(word(W.staff_name_taken), bad = true)
                    if (shiftOpen) StatusText(word(W.staff_rename_open_shift, person?.name.orEmpty()), bad = true)
                    FluentField(phone, { phone = it }, Modifier.fillMaxWidth(), label = word(W.staff_phone), ltr = true, focusRequester = focus[1])
                    Outlined(salary, { salary = it; badSalary = false }, label = { Text(word(W.staff_salary)) }, singleLine = true, modifier = Modifier.fillMaxWidth(), calc = com.innovation313.roshankhata.screens.CalcKind.MONEY)
                    if (badSalary) StatusText(word(if (Calc.typedBelowZero(salary)) W.amount_no_minus else W.invalid_amount), bad = true)
                    if (paysCommission) {
                        Outlined(percent, { percent = it; badPercent = false }, label = { Text(word(W.staff_commission)) }, singleLine = true, modifier = Modifier.fillMaxWidth(), calc = com.innovation313.roshankhata.screens.CalcKind.PERCENT)
                        if (badPercent) StatusText(word(W.enter_valid_amount), bad = true)
                        Text(word(W.staff_commission_help), color = c.textMuted, fontSize = 12.sp)
                    }
                    if (mayEditLogin) {
                        Text(word(W.staff_role), color = c.inkSoft, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        PillRow(Modifier.fillMaxWidth()) {
                            FluentPill(word(W.staff_role_none), role == null) { role = null }
                            FluentPill(word(W.staff_role_manager), role == com.innovation313.roshankhata.data.Role.MANAGER) { role = com.innovation313.roshankhata.data.Role.MANAGER }
                            FluentPill(word(W.staff_role_cashier), role == com.innovation313.roshankhata.data.Role.CASHIER) { role = com.innovation313.roshankhata.data.Role.CASHIER }
                        }
                        if (role != null) {
                            FluentField(pin, { pin = it.filter { ch -> ch.isDigit() }.take(8); badPin = false }, Modifier.fillMaxWidth(), label = word(W.staff_pin), password = true, ltr = true)
                            if (person?.pinHash != null) Text(word(W.staff_pin_keep), color = c.textMuted, fontSize = 12.sp)
                            if (badPin) StatusText(word(W.staff_pin_invalid), bad = true)
                        }
                    }
                }
            }
        }
    }

    handing?.let { (person, kind) ->
        var amount by rememberSaveable(person, kind) { mutableStateOf("") }
        var note by rememberSaveable(person, kind) { mutableStateOf("") }
        var bad by remember(person, kind) { mutableStateOf(false) }
        val saving = rememberSaving()
        // The day it was handed over, today unless he picks another, and the month that counts it said under it: with another
        // month open on the page, November's pay was filed in December without a word (22 Dec 2026, the audit).
        val opened = remember(person, kind) { System.currentTimeMillis() }
        var paidOn by remember(person, kind) { mutableStateOf(opened) }
        var picking by remember(person, kind) { mutableStateOf(false) }
        val close = { handing = null }
        val title = word(if (kind == Payroll.ADVANCE) W.staff_advance else W.staff_pay)
        AppDialog(onCloseRequest = close, dirty = { amount.isNotEmpty() || note.isNotEmpty() || paidOn != opened }, title = title,
            state = androidx.compose.ui.window.rememberDialogState(width = fitW(460.dp), height = fitH(480.dp))) {
            DialogFrame(title, subtitle = Format.name(person.name), onClose = close, footer = {
                CancelButton(close, kind = ButtonKind.STANDARD)
                FluentButton(word(W.save), {
                    val v = Calc.evalMoney(amount)
                    if (v == null) bad = true
                    // Closed once the payment is in the book; a write that fails keeps the form, saying so (17 Nov 2026, L003).
                    else saving.run(scope) {
                        val at = paidMoment(paidOn, System.currentTimeMillis())
                        withContext(Dispatchers.IO) {
                            dao.insertStaffPaymentAudited(StaffPayment(staffId = person.id, amount = v, kind = kind, timestamp = at, note = note.trim().ifEmpty { null }), by)
                        }
                        close()
                    }
                }, kind = ButtonKind.ACCENT, icon = "ic_check_plain", enabled = !saving.busy)
            }) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Outlined(amount, { amount = it; bad = false }, label = { Text(word(W.staff_amount)) }, singleLine = true, modifier = Modifier.fillMaxWidth(), calc = com.innovation313.roshankhata.screens.CalcKind.MONEY)
                    if (bad) StatusText(word(if (Calc.typedBelowZero(amount)) W.amount_no_minus else W.invalid_amount), bad = true)
                    DateBox(word(W.pay_date), Format.dateOnly(paidOn), "", { picking = true }, Modifier.fillMaxWidth())
                    Text(word(W.pay_counts_in, DateWords.format("MMMM yyyy", paidOn)), color = c.inkSoft, fontSize = 13.sp)
                    FluentField(note, { note = it }, Modifier.fillMaxWidth(), label = word(W.staff_note))
                }
            }
        }
        if (picking) DayPicker(paidOn, onPick = { paidOn = it; picking = false }, onDismiss = { picking = false }, latest = System.currentTimeMillis())
    }

    marking?.let { person ->
        // Today, or the 1st when another month is open — then the day can be changed, within that month.
        val today = Payroll.dayOf(System.currentTimeMillis())
        var day by remember(person, from) { mutableStateOf(if (today in from until to) today else from) }
        var picking by remember(person) { mutableStateOf(false) }
        val current = marks.orEmpty().firstOrNull { it.staffId == person.id && it.day == day }?.status ?: Payroll.PRESENT
        val close = { marking = null }
        val saving = rememberSaving()
        val title = word(W.staff_day_for, Format.isolate(person.name) dot DateWords.format("d MMM", day))
        AppDialog(onCloseRequest = close, onPreviewKeyEvent = escCloses(close), title = title,
            state = androidx.compose.ui.window.rememberDialogState(width = fitW(440.dp), height = fitH(420.dp))) {
            DialogFrame(title, onClose = close, footer = {
                FluentButton(word(W.staff_change_date), { picking = true }, kind = ButtonKind.STANDARD, icon = "ic_calendar")
                CancelButton(close, kind = ButtonKind.STANDARD)
            }) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        Payroll.PRESENT to W.staff_present, Payroll.ABSENT to W.staff_absent,
                        Payroll.HALF to W.staff_half, Payroll.LEAVE to W.staff_leave
                    ).forEach { (status, label) ->
                        val on = status == current
                        // A day with no row is a day present: the owner marks only the exceptions.
                        Text(
                            word(label),
                            Modifier.fillMaxWidth().clip(Look.ctl)
                                .background(if (on) Look.pickedFill else Look.subtle, Look.ctl)
                                .then(if (on) Modifier.border(1.dp, Look.actionEdge, Look.ctl) else Modifier)
                                .press(Look.ctl, enabled = !saving.busy, role = Role.RadioButton, selected = on) {
                                    // Closed once the day is marked; one that could not be written stays open under "not saved".
                                    saving.run(scope) {
                                        withContext(Dispatchers.IO) {
                                            if (status == Payroll.PRESENT) dao.clearAttendance(person.id, day, by)
                                            else dao.markAttendance(StaffAttendance(staffId = person.id, day = day, status = status), by)
                                        }
                                        close()
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            color = if (on) Look.onPicked else c.ink, fontSize = 15.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
        }
        if (picking) {
            DayPicker(day, onPick = { picked -> day = picked; picking = false }, onDismiss = { picking = false }, latest = lastMarkable(to, System.currentTimeMillis()), earliest = from)
        }
    }

    payments?.let { person -> StaffPaymentsDialog(dao, person, DateWords.format("MMMM yyyy", from), pays?.filter { it.staffId == person.id }) { payments = null } }

    removing?.let { person ->
        val saving = rememberSaving()
        AskDialog(word(W.staff_remove), word(W.staff_remove_confirm, Format.isolate(person.name)), word(W.staff_remove),
            onConfirm = {
                // Only the "on the list" mark is written: the row read when the page opened no longer undoes a newer salary.
                saving.run(scope) {
                    withContext(Dispatchers.IO) { dao.editStaff(person, person.copy(isActive = false), allowedBy = by) }
                    removing = null
                }
            }, onDismiss = { removing = null }, danger = true)
    }
}

/** A worker's salary slip as a sheet: the very lines the phone sends ([com.innovation313.roshankhata.data.PaySlip]). */
internal fun paySlipSheet(
    words: com.innovation313.roshankhata.words.Words, rtl: Boolean, shopName: String?, person: Staff, m: Payroll.Month, from: Long
): TablePrint = TablePrint(
    rtl, shopName?.takeIf { it.isNotBlank() } ?: words.text(W.app_name), com.innovation313.roshankhata.data.PaySlip.title(words, person, from), emptyList(),
    com.innovation313.roshankhata.data.PaySlip.lines(words, person, m).map { listOf(it) }, made = madeLine(words)
) { p, of -> words.text(W.pdf_stmt_page, p, of) }

/**
 * One worker's advances and pay of the open month, each with Delete (22 Dec 2026, the audit): Rs 50,000 typed for Rs 5,000
 * could be neither seen nor taken back. [mine] is null while the month is read.
 */
@Composable
private fun StaffPaymentsDialog(dao: KhataDao, person: Staff, month: String, mine: List<StaffPayment>?, onClose: () -> Unit) {
    val c = LocalRoshanColors.current
    val scope = rememberSaveScope()
    val saving = rememberSaving()
    val by = LocalAllowedBy.current
    var deleting by remember { mutableStateOf<StaffPayment?>(null) }
    val title = word(W.staff_payments_month)
    AppDialog(onCloseRequest = onClose, title = title, state = androidx.compose.ui.window.rememberDialogState(width = fitW(560.dp), height = fitH(520.dp))) {
        DialogFrame(title, subtitle = Format.isolate(person.name) dot month, onClose = onClose, footer = {
            FluentButton(word(W.close), onClose, kind = ButtonKind.STANDARD)
        }) {
            if (mine == null) LoadBox(LoadState.Reading, {}) { }
            else if (mine.isEmpty()) Text(word(W.no_entries_in_range), color = c.textMuted, fontSize = 14.sp)
            else mine.sortedByDescending { it.timestamp }.forEach { pay ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(Format.money(pay.amount), color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            listOfNotNull(word(if (pay.kind == Payroll.ADVANCE) W.staff_advance else W.staff_pay), Format.dateOnly(pay.timestamp), pay.note?.takeIf { it.isNotBlank() })
                                .dotted(),
                            color = c.textMuted, fontSize = 12.sp
                        )
                    }
                    FluentButton(word(W.delete), { deleting = pay }, kind = ButtonKind.DANGER)
                }
                Rule()
            }
        }
    }
    deleting?.let { pay ->
        AskDialog(title, word(W.staff_payment_delete_ask, Format.moneyLtr(pay.amount)), word(W.delete), subtitle = Format.name(person.name),
            onConfirm = {
                saving.run(scope) {
                    withContext(Dispatchers.IO) { dao.deleteStaffPaymentAudited(pay.id, by) }
                    deleting = null
                }
            }, onDismiss = { deleting = null }, danger = true)
    }
}

/** The month's step back or on, its arrow pointing the reader's way (a chevron that turns in a right-to-left language). */
@Composable
private fun MonthStep(label: String, back: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    val ink = if (enabled) Look.accent else LocalRoshanColors.current.textMuted
    Row(
        Modifier.clip(Look.ctl).press(Look.ctl, enabled = enabled, onClick = onClick).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (back) Box(Modifier.scale(-1f, 1f)) { Glyph("ic_chevron_right", ink, 16) }
        Text(label, color = ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        if (!back) Glyph("ic_chevron_right", ink, 16)
    }
}
