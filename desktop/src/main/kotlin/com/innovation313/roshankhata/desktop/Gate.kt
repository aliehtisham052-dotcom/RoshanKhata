package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.innovation313.roshankhata.data.Access
import com.innovation313.roshankhata.data.KhataDao
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.word

/**
 * The computer's way to ask for a manager's or the owner's PIN (21 Oct 2026,
 * the critical review): any click handler calls [need] — or [edit] for a
 * change to what is already written — and what it guards runs at once when
 * the signed-in user may, or after the PIN when not. [GateHost] shows the
 * PIN window; with no book open nothing is allowed that is not already.
 */
object Gates {
    internal var ask: ((Access.Permission, (String?) -> Unit) -> Unit)? = null

    /** As [ask], also told when the PIN window is closed with no PIN given ([await]). */
    internal var askOr: ((Access.Permission, refused: () -> Unit, (String?) -> Unit) -> Unit)? = null

    fun need(p: Access.Permission, then: () -> Unit) = needBy(p) { then() }

    /**
     * As [need], handing [then] who gave their PIN (null when the signed-in user's own right was
     * enough): the DAO's gated writes take it as `allowedBy` (23 Oct 2026, the review).
     */
    fun needBy(p: Access.Permission, then: (String?) -> Unit) {
        if (Access.can(p)) then(null) else ask?.invoke(p, then)
    }

    /**
     * As [need] for work already in a coroutine: true once allowed, false when the PIN window is closed without one (or no
     * book is open), so a latch held round it is let go and nothing waits for an answer that is not coming.
     */
    suspend fun await(p: Access.Permission): Boolean {
        if (Access.can(p)) return true
        val hook = askOr ?: return false
        return kotlinx.coroutines.suspendCancellableCoroutine { waiting ->
            var told = false
            fun answer(yes: Boolean) { if (!told) { told = true; if (waiting.isActive) waiting.resumeWith(Result.success(yes)) } }
            hook(p, { answer(false) }) { answer(true) }
        }
    }

    /** A change to what is already written: an edit, a delete, the bin. */
    fun edit(then: () -> Unit) = need(Access.Permission.EDIT_BOOK, then)
}

/**
 * One of this computer's switches (notices, Payment Radar): on a counter a cashier turns none of them (H4-25, the owner's
 * yes 22 Dec 2026). [content] once the settings are allowed; [onClose] when the PIN window is closed without one.
 */
@Composable
fun SwitchesGate(onClose: () -> Unit, content: @Composable () -> Unit) {
    var allowed by remember { mutableStateOf(Access.can(Access.Permission.SETTINGS)) }
    if (allowed) { content(); return }
    androidx.compose.runtime.LaunchedEffect(Unit) { if (Gates.await(Access.Permission.SETTINGS)) { allowed = true } else { onClose() } }
}

private class PinAsk(val p: Access.Permission, val refused: () -> Unit, val then: (String?) -> Unit)

/** Hosts [Gates] for [content]: the PIN window for whatever was asked. */
@Composable
fun GateHost(dao: KhataDao, content: @Composable () -> Unit) {
    var pending by remember { mutableStateOf<PinAsk?>(null) }
    DisposableEffect(dao) {
        // A newer question takes the window: the one it replaces is answered "no".
        val asked = { p: Access.Permission, refused: () -> Unit, then: (String?) -> Unit -> pending?.refused?.invoke(); pending = PinAsk(p, refused, then) }
        Gates.askOr = asked
        Gates.ask = { p, then -> asked(p, {}, then) }
        onDispose { Gates.ask = null; Gates.askOr = null; pending?.refused?.invoke() }
    }
    content()
    pending?.let { ask ->
        var allowed by remember(ask) { mutableStateOf(false) }
        OverrideDialog(dao, whatWord(ask.p), ownerOnly = Access.ownerOnly(ask.p), onClose = {
            pending = null
            // The PIN window closes itself just before it says yes: "no" is said only if that yes does not follow.
            java.awt.EventQueue.invokeLater { if (!allowed) ask.refused() }
        }) { by -> allowed = true; ask.then(by) }
    }
}

/**
 * What a permission is, in words, for the PIN window — each its own (Marhala 4, part 9 — the audit: the stock
 * actions, voids, returns, discounts, prices and credit limits all read "Changing or deleting what is already
 * written"); the counter's own words where the phone's counter uses them.
 */
@Composable
fun whatWord(p: Access.Permission): String = word(
    when (p) {
        Access.Permission.BACKUP -> W.access_need_backup
        Access.Permission.SETTINGS -> W.access_need_settings
        Access.Permission.STAFF -> W.access_need_staff
        Access.Permission.REPORTS -> W.access_need_reports
        Access.Permission.EXPORT -> W.audit_export
        Access.Permission.STOCK_ADJUST -> W.stock_adjust
        Access.Permission.VOID -> W.pos_void
        Access.Permission.RETURN -> W.pos_return
        Access.Permission.DISCOUNT_ANY -> W.pos_discount
        Access.Permission.PRICE_EDIT -> W.audit_price_changed
        Access.Permission.CREDIT_OVER -> W.limit_warning_title
        Access.Permission.EDIT_BOOK -> W.access_need_edit
        Access.Permission.HUDHUD -> W.hudhud_voice_title
    }
)

/** What a page needs before a cashier may open it alone; null for the pages anyone signed in may use. */
fun Section.need(): Access.Permission? = when (this) {
    Section.STAFF -> Access.Permission.STAFF
    Section.SHOP -> Access.Permission.SETTINGS
    Section.DAILY -> Access.Permission.BACKUP
    Section.DUPLICATES -> Access.Permission.EDIT_BOOK
    // The register too (25 Oct 2026, the audit): every sale and purchase with its money, as the Khata Report.
    Section.SALES, Section.INSIGHTS, Section.CASHFLOW, Section.ZAKAT, Section.REPORT, Section.REGISTER,
    Section.BUY_RATES, Section.AUDIT, Section.AGING -> Access.Permission.REPORTS
    else -> null
}

/** Who gave their PIN for the page on screen, or null when the signed-in user's own right was enough: the DAO's gated writes take it. */
val LocalAllowedBy = androidx.compose.runtime.staticCompositionLocalOf<String?> { null }

/**
 * In place of a page the signed-in user may not open alone: what it needs,
 * and the button that asks a manager or the owner.
 */
@Composable
fun LockedPage(p: Access.Permission, onAllowed: (by: String?) -> Unit) {
    Box(Modifier.fillMaxSize()) {
        // An owner-only page says the owner, not "a manager or the owner" (Marhala 4, part 9, the audit).
        EmptyState("ic_tile_settings", word(if (Access.ownerOnly(p)) W.access_page_owner_only else W.access_page_locked), whatWord(p)) {
            FluentButton(word(if (Access.ownerOnly(p)) W.access_owner_needed_title else W.access_override_title), { Gates.needBy(p, onAllowed) }, kind = ButtonKind.ACCENT)
        }
    }
}
