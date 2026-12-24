package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogWindow
import androidx.compose.ui.window.rememberDialogState
import com.innovation313.roshankhata.data.Access
import com.innovation313.roshankhata.data.AuditAction
import com.innovation313.roshankhata.data.AuditChain
import com.innovation313.roshankhata.data.AuditLog
import com.innovation313.roshankhata.data.KhataDao
import com.innovation313.roshankhata.data.PinHash
import com.innovation313.roshankhata.data.Role
import com.innovation313.roshankhata.data.Staff
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.screens.auditActionWord
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.dotted
import com.innovation313.roshankhata.words.LocalWords
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.plural
import com.innovation313.roshankhata.words.WP
import com.innovation313.roshankhata.words.word
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Who is at the counter (POS Phase 5; the owner's PIN, counter mode and the
 * wait after wrong PINs since 21 Oct 2026 — the critical review).
 *
 * Every PIN typed here goes through [Access.tryPin]: five wrong in a row and
 * the computer waits (30 s, then twice as long each time), and the log says
 * so. The owner's PIN is the book's ([Access.ownerPin]); a forgotten one is
 * replaced with the recovery code shown when it was set.
 */

/** A PIN box: digits only, hidden, Enter to go. */
@Composable
private fun PinBox(value: String, onChange: (String) -> Unit, label: String, problem: String?, focus: androidx.compose.ui.focus.FocusRequester? = null, onEnter: () -> Unit) {
    FluentField(
        value, { typed -> onChange(typed.filter { it in '0'..'9' }.take(8)) },
        Modifier.fillMaxWidth(), label = label, error = problem, focusRequester = focus, password = true,
        // Enter goes (Marhala 4): the action is named Done, so the keyboard's Enter runs it on Windows too.
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = androidx.compose.ui.text.input.ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onEnter() })
    )
}

/**
 * The cursor in a PIN box as it appears, and again whenever [who] changes (another name chosen, the next step): the form
 * opened with the cursor nowhere and a typed PIN went nowhere (RK-231). [shown]: the box is on screen.
 */
@Composable
private fun rememberPinFocus(shown: Boolean, who: Any?): androidx.compose.ui.focus.FocusRequester {
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(shown, who) {
        if (shown) { kotlinx.coroutines.delay(60); runCatching { focus.requestFocus() } }
    }
    return focus
}

/** The words for a PIN that was refused: wrong, or the wait still running. */
private fun pinProblem(words: com.innovation313.roshankhata.words.Words, result: Boolean?, account: String = Access.ANY): String? = when (result) {
    null -> Access.waitSeconds(account = account).let { words.plural(WP.n_wait_seconds, it, it) }
    false -> words.text(W.access_wrong_pin)
    true -> null
}

/**
 * [pin] checked away from the window's thread (PBKDF2 takes a moment), the
 * wait after wrong PINs in force; a miss that starts a wait is logged. The
 * owner's PIN typed right is kept by this computer for a shop on this
 * counter that has none ([Access.rememberOwner]).
 */
private suspend fun checkPin(dao: KhataDao, pin: String, account: String, matches: (String) -> Boolean): Boolean? =
    withContext(Dispatchers.Default) {
        var waited = false
        // Each account its own count (21 Oct 2026): another's right PIN no longer clears this one's misses.
        val r = Access.tryPin(pin, onWait = { waited = true }, account = account, check = matches)
        if (waited) withContext(Dispatchers.IO) { dao.log(AuditAction.PIN_WAIT, Access.userName, detail = account) }
        if (r == true && account == Access.OWNER) {
            withContext(Dispatchers.IO) { runCatching { Access.rememberOwner(dao) } }
            // An owner's PIN set before it had to be six digits: the window asks for a longer one (Main).
            Access.ownerPinTyped(pin)
        }
        r
    }

/**
 * The sign-in form, as a dialog ([SignInDialog]) or as the whole window of a
 * locked counter ([CounterGate]). The owner's row takes the owner's PIN once
 * the book has one; on the owner's own computer, a book with none lets the
 * owner straight back in.
 */
@Composable
private fun SignInFrame(
    dao: KhataDao, gate: Boolean, onDone: () -> Unit, onClose: () -> Unit,
    /** True while a new recovery code is on screen: the window around it does not close (RK-229). */
    onCode: (Boolean) -> Unit = {}
) {
    val c = LocalRoshanColors.current
    val words = LocalWords.current
    val scope = rememberSaveScope()
    var staff by remember { mutableStateOf<List<Staff>>(emptyList()) }
    var owner by remember { mutableStateOf<Access.OwnerPin?>(null) }
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) { staff = dao.loginStaffOnce(); owner = Access.ownerPin(dao) }
    }
    var chosen by remember { mutableStateOf<Staff?>(null) }
    var pin by remember { mutableStateOf("") }
    var problem by remember { mutableStateOf<String?>(null) }
    var recovering by remember { mutableStateOf(false) }
    // Let go however the check ends (RK-004): a failed write left the form greyed for good.
    val saving = rememberSaving()
    if (recovering) {
        OwnerPinFrame(dao, OwnerPinStart.RECOVER, onClose = { recovering = false }, onCode = onCode) {
            recovering = false
            Access.signInOwner()
            onDone()
        }
        return
    }
    val needsPin = chosen != null || owner != null
    val focus = rememberPinFocus(needsPin, chosen?.id)
    fun go() {
        if (saving.busy) return
        val s = chosen
        val o = owner
        if (s == null && o == null) {
            // A counter's book takes the owner PIN the counter keeps (Access.ownerPin); only a counter
            // the owner's PIN was never typed on since this version can still be without one.
            if (Access.counterMode) { problem = words.text(W.access_owner_pin_needed); return }
            Access.signOut(); onDone(); return
        }
        saving.run(scope) {
            val r = checkPin(dao, pin, Access.account(s)) { typed -> if (s == null) o!!.matches(typed) else Access.pinMatches(s, typed) }
            problem = pinProblem(words, r, Access.account(s))
            if (r == true) {
                if (s == null) Access.signInOwner() else Access.signIn(s)
                withContext(Dispatchers.IO) { dao.log(AuditAction.SIGN_IN, s?.name ?: Access.OWNER) }
                onDone()
            } else pin = ""
        }
    }
    DialogFrame(
        word(W.access_who), subtitle = if (gate) word(W.access_counter_locked) else null, onClose = onClose,
        footerStart = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!gate && (Access.current != null || Access.ownerIn)) FluentButton(word(W.access_sign_out), {
                    // Who, read before he is signed out; and written on the app's own scope, for this window closes with it
                    // (23 Dec 2026, BC-3204: a cashier's sign-out was logged as the owner's, or not at all).
                    val who = Access.userName ?: Access.OWNER
                    com.innovation313.roshankhata.data.AppScope.launch(Dispatchers.IO) { dao.log(AuditAction.SIGN_OUT, who) }
                    Access.signOut(); onDone()
                }, kind = ButtonKind.SUBTLE)
                if (chosen == null && owner != null) FluentButton(word(W.access_forgot_pin), { recovering = true }, kind = ButtonKind.SUBTLE)
            }
        },
        footer = {
            FluentButton(word(if (gate) W.access_close_app else W.cancel), onClose, kind = ButtonKind.STANDARD)
            FluentButton(word(W.access_sign_in), ::go, kind = ButtonKind.ACCENT, enabled = !saving.busy && (!needsPin || pin.isNotEmpty()))
        }
    ) {
        Row(Modifier.fillMaxWidth().press(selected = chosen == null) { chosen = null; pin = ""; problem = null }.padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Avatar(word(W.access_owner), 32, 0)
            Text(word(W.access_owner), Modifier.weight(1f), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            if (chosen == null) Tag(word(W.access_sign_in), Look.accent, Look.accentTint)
        }
        Rule()
        staff.forEachIndexed { i, s ->
            Row(Modifier.fillMaxWidth().press(selected = chosen?.id == s.id) { chosen = s; pin = ""; problem = null }.padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Avatar(s.name, 32, i + 1)
                Column(Modifier.weight(1f)) {
                    Text(Format.name(s.name), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(roleWord(s.role), color = c.textMuted, fontSize = 12.sp)
                }
                if (chosen?.id == s.id) Tag(word(W.access_sign_in), Look.accent, Look.accentTint)
            }
            Rule()
        }
        if (needsPin) PinBox(pin, { pin = it; problem = null }, word(W.staff_pin), problem, focus, ::go)
        else problem?.let { StatusText(it, bad = true) }
    }
}

/** Who is at the counter: the owner, or a staff member with a role and a PIN. Each sign-in is one audit row. */
@Composable
fun SignInDialog(dao: KhataDao, onClose: () -> Unit) {
    val title = word(W.access_who)
    var codeShown by remember { mutableStateOf(false) }
    val close = { if (!codeShown) onClose() }
    AppDialog(onCloseRequest = close, onPreviewKeyEvent = escCloses(close), title = title, state = rememberDialogState(width = fitW(460.dp), height = fitH(520.dp))) {
        SignInFrame(dao, gate = false, onDone = onClose, onClose = onClose, onCode = { codeShown = it })
    }
}

/**
 * A counter computer with nobody signed in (Access.locked): this is the whole
 * window until someone signs in. [onClose] closes the app.
 */
@Composable
fun CounterGate(dao: KhataDao, shop: String?, onClose: () -> Unit) {
    val c = LocalRoshanColors.current
    Box(Modifier.fillMaxSize().background(Look.base), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(shop ?: word(W.app_name), color = c.ink, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
            Box(Modifier.size(width = 460.dp, height = 540.dp).card()) {
                SignInFrame(dao, gate = true, onDone = {}, onClose = onClose)
            }
        }
    }
}

/**
 * A manager's or the owner's PIN over a cashier's shoulder, for one thing.
 * [ownerOnly]: only the owner may allow it (settings, backups, staff).
 * [allowed] gets who allowed it (the audit row says so).
 */
@Composable
fun OverrideDialog(dao: KhataDao, what: String, ownerOnly: Boolean = false, onClose: () -> Unit, allowed: (by: String) -> Unit) {
    val c = LocalRoshanColors.current
    val words = LocalWords.current
    val scope = rememberSaveScope()
    var managers by remember { mutableStateOf<List<Staff>>(emptyList()) }
    var owner by remember { mutableStateOf<Access.OwnerPin?>(null) }
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            managers = if (ownerOnly) emptyList() else dao.loginStaffOnce().filter { it.role == Role.MANAGER }
            owner = Access.ownerPin(dao)
        }
        loaded = true
    }
    // Who is typing: null = the owner.
    var chosen by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(loaded) { if (loaded && owner == null) chosen = managers.firstOrNull()?.id }
    var pin by remember { mutableStateOf("") }
    var problem by remember { mutableStateOf<String?>(null) }
    // Let go however the check ends (RK-004): a failed write left the form greyed for good.
    val saving = rememberSaving()
    val nobody = loaded && owner == null && managers.isEmpty()
    val focus = rememberPinFocus(loaded && !nobody, chosen)
    fun go() {
        if (saving.busy || pin.isEmpty() || nobody) return
        val o = owner
        // The same account as the phone's and the sign-in's (Access.account: by the row's uid, 23 Oct 2026).
        val account = chosen?.let { id -> managers.firstOrNull { it.id == id }?.let { Access.account(it) } ?: "staff:$id" } ?: Access.OWNER
        saving.run(scope) {
            val r = checkPin(dao, pin, account) { typed -> Access.override(managers, chosen, typed, o?.let { p -> { t: String -> p.matches(t) } }) != null }
            problem = pinProblem(words, r, account)
            if (r == true) {
                val by = if (chosen == null) Access.OWNER else managers.first { it.id == chosen }.name
                withContext(Dispatchers.IO) { dao.log(AuditAction.MANAGER_OVERRIDE, by, detail = what) }
                onClose(); allowed(by)
            } else pin = ""
        }
    }
    val title = word(if (ownerOnly) W.access_owner_needed_title else W.access_override_title)
    AppDialog(onCloseRequest = onClose, onPreviewKeyEvent = escCloses(onClose), title = title, state = rememberDialogState(width = fitW(460.dp), height = fitH(420.dp))) {
        DialogFrame(title, subtitle = what, onClose = onClose, footer = {
            CancelButton(onClose, kind = ButtonKind.STANDARD)
            FluentButton(word(W.access_sign_in), ::go, kind = ButtonKind.ACCENT, enabled = !saving.busy && !nobody && pin.isNotEmpty())
        }) {
            if (nobody) {
                Text(word(W.access_denied), color = c.owedToMe, fontSize = 14.sp)
                Text(word(W.access_owner_pin_needed), color = c.inkSoft, fontSize = 13.sp)
                return@DialogFrame
            }
            Text(word(if (ownerOnly) W.access_owner_needed_help else W.access_override_help), color = c.inkSoft, fontSize = 13.sp)
            // Scrolls where the owner and the managers do not fit in one row.
            PillRow(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                if (owner != null) FluentPill(word(W.access_owner), chosen == null) { chosen = null; pin = ""; problem = null }
                managers.forEach { m -> FluentPill(Format.name(m.name), chosen == m.id) { chosen = m.id; pin = ""; problem = null } }
            }
            PinBox(pin, { pin = it; problem = null }, word(W.staff_pin), problem, focus, ::go)
        }
    }
}

/** Where the owner's PIN form starts. */
enum class OwnerPinStart {
    /** The book has none yet: a new one, twice. */
    NEW,
    /** Change: the current PIN first. */
    CHANGE,
    /** Forgotten: the recovery code first. */
    RECOVER
}

/**
 * The owner's PIN: typed twice, kept as a hash in the book, and a new
 * recovery code shown once at the end. [onSet] after the code was seen.
 */
@Composable
private fun OwnerPinFrame(
    dao: KhataDao, start: OwnerPinStart, onClose: () -> Unit,
    /** True from the moment the code is on screen: it is shown once, so only "I have written it down" closes it (RK-229). */
    onCode: (Boolean) -> Unit = {},
    onSet: () -> Unit
) {
    val c = LocalRoshanColors.current
    val words = LocalWords.current
    val scope = rememberSaveScope()
    // 0 = prove (current PIN or recovery code), 1 = new PIN, 2 = the recovery code to write down.
    var step by remember { mutableStateOf(if (start == OwnerPinStart.NEW) 1 else 0) }
    var recover by remember { mutableStateOf(start == OwnerPinStart.RECOVER) }
    var proof by remember { mutableStateOf("") }
    // The current PIN (or the recovery code) was given here.
    var proved by remember { mutableStateOf(false) }
    var first by remember { mutableStateOf("") }
    var second by remember { mutableStateOf("") }
    var problem by remember { mutableStateOf<String?>(null) }
    var code by remember { mutableStateOf("") }
    // Let go however the check ends (RK-004): a failed write left the form greyed for good.
    val saving = rememberSaving()
    fun prove() {
        if (saving.busy || proof.isBlank()) return
        saving.run(scope) {
            val r: Boolean? = if (recover) {
                if (Access.waitMillis(account = Access.OWNER) > 0L) null
                else {
                    val right = withContext(Dispatchers.Default) { Access.recoveryMatches(dao, proof) }
                    if (Access.pinTried(right, account = Access.OWNER)) withContext(Dispatchers.IO) { dao.log(AuditAction.PIN_WAIT, Access.userName, detail = Access.OWNER) }
                    right
                }
            } else {
                val o = withContext(Dispatchers.IO) { Access.ownerPin(dao) }
                if (o == null) true else checkPin(dao, proof, Access.OWNER) { o.matches(it) }
            }
            problem = when (r) {
                null -> Access.waitSeconds(account = Access.OWNER).let { words.plural(WP.n_wait_seconds, it, it) }
                false -> words.text(if (recover) W.access_recovery_wrong else W.access_wrong_pin)
                true -> null
            }
            if (r == true) { proved = true; step = 1; proof = "" } else proof = ""
        }
    }
    fun save() {
        if (saving.busy) return
        when {
            !PinHash.validOwner(first) -> { problem = words.text(W.access_owner_pin_invalid); return }
            first != second -> { problem = words.text(W.lock_pin_mismatch); second = ""; return }
        }
        saving.run(scope) {
            // A PIN that came meanwhile (live sync, another window) is not written over: it is asked for (BC-3206).
            val made = withContext(Dispatchers.IO) { if (start == OwnerPinStart.NEW && !proved) Access.setFirstOwnerPin(dao, first) else Access.setOwnerPin(dao, first) }
            if (made == null) { step = 0; first = ""; second = ""; problem = null; return@run }
            code = made
            problem = null; onCode(true); step = 2
        }
    }
    if (step == 2) { RecoveryCodeFrame(code) { onCode(false); onSet() }; return }
    val focus = rememberPinFocus(true, step to recover)
    DialogFrame(
        word(W.access_owner_pin), onClose = onClose,
        footerStart = { if (step == 0 && !recover) FluentButton(word(W.access_forgot_pin), { recover = true; proof = ""; problem = null }, kind = ButtonKind.SUBTLE) },
        footer = {
            when (step) {
                0 -> { CancelButton(onClose, kind = ButtonKind.STANDARD); FluentButton(word(W.ok), ::prove, kind = ButtonKind.ACCENT, enabled = !saving.busy && proof.isNotBlank()) }
                else -> { CancelButton(onClose, kind = ButtonKind.STANDARD); FluentButton(word(W.save), ::save, kind = ButtonKind.ACCENT, enabled = !saving.busy && first.isNotEmpty() && second.isNotEmpty()) }
            }
        }
    ) {
        when (step) {
            0 -> if (recover) {
                Text(word(W.access_recovery_ask), color = c.inkSoft, fontSize = 13.sp)
                FluentField(proof, { proof = it.uppercase().take(12); problem = null }, Modifier.fillMaxWidth(), label = word(W.access_recovery_code), error = problem, focusRequester = focus,
                    keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { prove() }))
            } else {
                PinBox(proof, { proof = it; problem = null }, word(W.access_owner_pin_current), problem, focus, ::prove)
            }
            else -> {
                Text(word(W.access_owner_pin_help), color = c.inkSoft, fontSize = 13.sp)
                PinBox(first, { first = it; problem = null }, word(W.lock_pin_new_long), null, focus) {}
                PinBox(second, { second = it; problem = null }, word(W.lock_pin_again), problem, null, ::save)
            }
        }
    }
}

/**
 * The new recovery code, shown this once (RK-229): no ✕, and the windows around it do not close on Esc while it is up. It
 * can be copied; the one button that closes says the owner has it written down.
 */
@Composable
private fun RecoveryCodeFrame(code: String, onWritten: () -> Unit) {
    val c = LocalRoshanColors.current
    // This frame has a title and no ✕ of its own, so the dialog draws neither.
    OwnDialogHead()
    // null: not pressed yet; else whether the clipboard took it.
    var copied by remember { mutableStateOf<Boolean?>(null) }
    Column(Modifier.fillMaxSize().background(Look.layer)) {
        Text(word(W.access_recovery_title), Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 18.dp, bottom = 4.dp),
            color = c.ink, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        ScrollBox(Modifier.weight(1f).fillMaxWidth(), padding = androidx.compose.foundation.layout.PaddingValues(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 20.dp), spacing = 14) {
            Text(word(W.access_recovery_help), color = c.inkSoft, fontSize = 13.sp)
            androidx.compose.foundation.text.selection.SelectionContainer {
                Text(code, Modifier.fillMaxWidth(), color = c.ink, fontSize = 30.sp, fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace, textAlign = TextAlign.Center)
            }
            copied?.let { StatusText(word(if (it) W.copied else W.copy_failed_clip), bad = !it) }
        }
        Rule()
        Row(Modifier.fillMaxWidth().background(Look.layerAlt).padding(horizontal = 24.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            FluentButton(word(W.copy_details), { copied = copyText(code) }, kind = ButtonKind.STANDARD)
            FluentButton(word(W.access_recovery_written), onWritten, kind = ButtonKind.ACCENT)
        }
    }
}

/** The owner's PIN, from the Staff page: set it, or change it after the current one (or the recovery code). */
@Composable
fun OwnerPinDialog(dao: KhataDao, hasPin: Boolean, onClose: () -> Unit) {
    val title = word(W.access_owner_pin)
    var codeShown by remember { mutableStateOf(false) }
    val close = { if (!codeShown) onClose() }
    AppDialog(onCloseRequest = close, onPreviewKeyEvent = escCloses(close), title = title, state = rememberDialogState(width = fitW(480.dp), height = fitH(460.dp))) {
        OwnerPinFrame(dao, if (hasPin) OwnerPinStart.CHANGE else OwnerPinStart.NEW, onClose = onClose, onCode = { codeShown = it }, onSet = onClose)
    }
}

/**
 * Counter mode on this computer, from the Staff page. On needs the book's
 * owner PIN (set here first if there is none); off needs it too. One audit
 * row either way.
 */
@Composable
fun CounterModeDialog(dao: KhataDao, turnOn: Boolean, onClose: () -> Unit) {
    val c = LocalRoshanColors.current
    val words = LocalWords.current
    val scope = rememberSaveScope()
    var owner by remember { mutableStateOf<Access.OwnerPin?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var reloadTick by remember { mutableStateOf(0) }
    LaunchedEffect(reloadTick) { owner = withContext(Dispatchers.IO) { Access.ownerPin(dao) }; loaded = true }
    var settingPin by remember { mutableStateOf(false) }
    var pin by remember { mutableStateOf("") }
    var problem by remember { mutableStateOf<String?>(null) }
    // Let go however the check ends (RK-004): a failed write left the form greyed for good.
    val saving = rememberSaving()
    val title = word(W.access_counter_mode)
    var codeShown by remember { mutableStateOf(false) }
    val close = { if (!codeShown) onClose() }
    val focus = rememberPinFocus(loaded && owner != null && !settingPin, null)
    AppDialog(onCloseRequest = close, onPreviewKeyEvent = escCloses(close), title = title, state = rememberDialogState(width = fitW(480.dp), height = fitH(460.dp))) {
        if (settingPin) {
            // Read again however the form is left: with a PIN set, "Set owner PIN" must not be offered a second time.
            OwnerPinFrame(dao, OwnerPinStart.NEW, onClose = { settingPin = false; reloadTick++ }, onCode = { codeShown = it }) { settingPin = false; reloadTick++ }
            return@AppDialog
        }
        fun go() {
            val o = owner ?: return
            if (saving.busy || pin.isEmpty()) return
            saving.run(scope) {
                val r = checkPin(dao, pin, Access.OWNER) { o.matches(it) }
                problem = pinProblem(words, r, Access.OWNER)
                if (r == true) {
                    Access.switchCounterMode(turnOn)
                    // Written into the book as well: the settings file alone no longer decides (21 Oct 2026).
                    withContext(Dispatchers.IO) { runCatching { Access.recordCounterMode(dao, turnOn) } }
                    withContext(Dispatchers.IO) { dao.log(if (turnOn) AuditAction.COUNTER_ON else AuditAction.COUNTER_OFF, Access.OWNER) }
                    onClose()
                } else pin = ""
            }
        }
        DialogFrame(title, onClose = onClose, footer = {
            CancelButton(onClose, kind = ButtonKind.STANDARD)
            if (loaded && owner == null) FluentButton(word(W.access_owner_pin_set), { settingPin = true }, kind = ButtonKind.ACCENT)
            else FluentButton(word(if (turnOn) W.access_counter_turn_on else W.access_counter_turn_off), ::go, kind = ButtonKind.ACCENT, enabled = !saving.busy && pin.isNotEmpty())
        }) {
            Text(word(if (turnOn) W.access_counter_mode_help else W.access_counter_off_help), color = c.inkSoft, fontSize = 13.sp)
            if (loaded && owner == null) Text(word(W.access_owner_pin_needed), color = c.owedToMe, fontSize = 13.sp)
            else PinBox(pin, { pin = it; problem = null }, word(W.access_owner_pin), problem, focus, ::go)
        }
    }
}

@Composable
fun roleWord(role: String?): String = word(
    when (role) {
        Role.MANAGER -> W.staff_role_manager
        Role.CASHIER -> W.staff_role_cashier
        else -> W.staff_role_none
    }
)

/**
 * The audit log (POS Phase 5; Marhala 4, part 9 — the phone's rows): who did what, newest first, each with who
 * did it and what it was in the app's words (the shared [auditDetail]: a stock correction's reason, a guessed
 * PIN's account by name, a merge in figures — the computer showed "staff:12" and "damage -3.00"), and whether
 * the log is whole, said plainly on its own card. Read-only.
 */
@Composable
fun AuditPane(dao: KhataDao) {
    val c = LocalRoshanColors.current
    // The newest 500, and 500 more each time the owner asks (H5-05b): the older ones could not be reached at all.
    var limit by remember { mutableStateOf(AUDIT_PAGE) }
    // Reading and "could not be read" apart from "nothing yet" (23 Dec 2026, BC-3205), as the phone's page: an empty log is an alarm.
    var again by remember { mutableStateOf(0) }
    val load by remember(again, limit) { dao.observeAudit(limit).loads("Who did what") }.collectAsState(LoadState.Reading)
    val rows = (load as? LoadState.Ready)?.value.orEmpty()
    val staff by remember { dao.observeStaff() }.collectAsState(emptyList())
    var seal by remember { mutableStateOf<AuditChain.Result?>(null) }
    // L35: re-checked when the newest row changes (the window holds 500, so its size never moves once full), not per count.
    var sealUnread by remember { mutableStateOf(false) }
    LaunchedEffect(rows.firstOrNull()?.id) {
        val r = withContext(Dispatchers.IO) { runCatching { AuditChain.verifyAll { after, n -> dao.auditSliceAfter(after, n) } } }
        sealUnread = r.isFailure
        seal = r.getOrNull()
    }
    // The customer and the direction a row stands for, read now (8 Nov 2026), as the phone's list does.
    val names by androidx.compose.runtime.produceState(com.innovation313.roshankhata.screens.AuditNames.None, rows) {
        value = withContext(Dispatchers.IO) { com.innovation313.roshankhata.screens.AuditNames.load(dao, rows) }
    }
    FluentPage(word(W.audit_title), word(W.audit_subtitle), scroll = false) {
        seal?.let { s ->
            Text(
                if (s.intact) plural(WP.audit_seal_ok_rows, s.sealed, s.sealed) else word(W.audit_seal_broken, s.brokenAt ?: 0L),
                Modifier.fillMaxWidth().background(if (s.intact) Look.accentTint else Look.getTint, Look.card).padding(horizontal = 16.dp, vertical = 10.dp),
                color = if (s.intact) Look.accent else c.owedToMe, fontSize = 13.sp, fontWeight = FontWeight.SemiBold
            )
        }
        if (sealUnread) StatusText(word(W.audit_seal_not_checked), bad = true)
        if (load !is LoadState.Ready) LoadBox(load, { again++ }) { }
        else if (rows.isEmpty()) EmptyState("ic_tile_insights", word(W.audit_empty), null, Modifier.weight(1f))
        else ListCard(Modifier.weight(1f)) {
            ListBox(modifier = Modifier.fillMaxWidth()) {
                items(rows, key = { it.id }) { a ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(com.innovation313.roshankhata.screens.auditActionWord(a, names), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val who = a.user?.let { if (it == Access.OWNER) word(W.access_owner) else Format.name(it) } ?: word(W.access_owner)
                            Text(listOfNotNull(word(W.audit_by, who), com.innovation313.roshankhata.screens.auditDetail(a, staff, names)).dotted(),
                                color = c.inkSoft, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        Text(Format.dateTime(a.timestamp), color = c.textMuted, fontSize = 12.sp, maxLines = 1, softWrap = false)
                    }
                    Rule()
                }
                if (rows.size >= limit) item(key = "more") {
                    Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                        FluentButton(word(W.show_more), { limit += AUDIT_PAGE }, kind = ButtonKind.STANDARD)
                    }
                }
            }
        }
    }
}

/** How many rows of Who did what are read at a time. */
internal const val AUDIT_PAGE = 500

/** An audit row's action in words: the shared screen's own list, so both devices name it alike. */
@Composable
fun auditWord(a: AuditLog): String = auditActionWord(a)
