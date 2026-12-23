package com.innovation313.roshankhata.desktop

import androidx.compose.ui.focus.focusRequester
import com.innovation313.roshankhata.data.PinHash

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.unit.sp
import com.innovation313.roshankhata.data.Access
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.WP
import com.innovation313.roshankhata.words.word
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * App Lock on the computer (20 Oct). The phone keeps no PIN of its own — it
 * asks Android's screen lock — but a desktop JVM cannot reach Windows Hello,
 * so here the owner sets a PIN. Only a salted PBKDF2 hash of it is kept (in
 * app.properties), never the PIN. It hides the ledger from other eyes at the
 * counter; it does not encrypt the book file, and the settings say so.
 */
// PinHash moved to the shared module (data/PinHash.kt, POS Phase 5): staff PINs use it too.

/** A PIN box: digits only, hidden as typed, Enter to go. */
@Composable
private fun PinField(value: String, label: String, focus: androidx.compose.ui.focus.FocusRequester? = null, onChange: (String) -> Unit, onEnter: () -> Unit) {
    Outlined(
        value = value,
        onValueChange = { typed -> onChange(typed.filter { it in '0'..'9' }.take(8)) },
        label = { Text(label) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        modifier = Modifier.width(textWide(280, 1.5f).dp).then(if (focus != null) Modifier.focusRequester(focus) else Modifier).onPreviewKeyEvent { e ->
            if (e.type == KeyEventType.KeyDown && (e.key == Key.Enter || e.key == Key.NumPadEnter)) { onEnter(); true } else false
        }
    )
}

/** App Lock's own count of wrong PINs among [Access]'s accounts: the counter's PINs neither add to it nor clear it. */
internal const val APP_LOCK_ACCOUNT = "app_lock"

/**
 * [pin] tried on the App Lock by the counter PIN's own rule ([Access.tryPin]): every fifth miss waits, each wait twice the
 * last, never past 15 minutes, on the monotonic clock too. The lock had its own copy of that rule without the last two, so
 * a clock that ran years fast locked the owner out for years and one wound forward ended the wait (22 Dec 2026, RK-038).
 * Null while a wait runs: nothing was compared. The 120,000 rounds run off the window's thread.
 */
internal suspend fun tryAppLock(prefs: AppPrefs, pin: String): Boolean? = withContext(Dispatchers.Default) {
    Access.tryPin(pin, account = APP_LOCK_ACCOUNT) { prefs.pinMatches(it) }
}

/** Seconds left of the App Lock's wait, counted down on screen; 0 when a PIN may be tried. [tick] moves after a try. */
@Composable
private fun appLockWait(tick: Int): Int {
    var left by remember { mutableIntStateOf(Access.waitSeconds(account = APP_LOCK_ACCOUNT)) }
    LaunchedEffect(tick) {
        do {
            left = Access.waitSeconds(account = APP_LOCK_ACCOUNT)
            if (left > 0) delay(500)
        } while (left > 0)
    }
    return left
}

/**
 * The gate before the book (the phone's LockActivity): nothing of the ledger
 * is composed until the PIN is right. Five wrong tries in a row wait 30
 * seconds, then each further five wait longer ([tryAppLock]).
 */
@Composable
fun LockScreen(prefs: AppPrefs, onUnlocked: () -> Unit) {
    val c = LocalRoshanColors.current
    var pin by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    // Wrong PINs are counted in app.properties, not in memory (21 Oct 2026): closing the app does not clear them.
    var tries by remember { mutableIntStateOf(0) }
    val left = appLockWait(tries)
    val waiting = left > 0
    val scope = rememberSaveScope()
    val checking = rememberSaving()
    val focus = rememberFocusFirstEmpty(false)
    fun tryPin() {
        if (waiting || pin.isEmpty()) return
        val typed = pin
        checking.run(scope) {
            val right = tryAppLock(prefs, typed)
            tries++
            if (right == true) onUnlocked() else { wrong = right == false; pin = "" }
        }
    }
    Box(Modifier.fillMaxSize().background(c.pageBg), contentAlignment = Alignment.Center) {
        Column(Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Image(painterResource("roshan_khata_icon.png"), contentDescription = null, modifier = Modifier.size(84.dp))
            Text(word(W.lock_title), color = c.ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(word(W.lock_subtitle), color = c.textMuted, fontSize = 14.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(4.dp))
            PinField(pin, word(W.lock_pin_label), focus[0], { pin = it; wrong = false }, ::tryPin)
            when {
                // Not announced each second: the wrong PIN was.
                waiting -> Text(com.innovation313.roshankhata.words.plural(WP.n_wait_seconds, left, left), color = c.owedToMe, fontSize = 13.sp)
                wrong -> StatusText(word(W.lock_pin_wrong), bad = true)
            }
            FillButton(word(W.lock_unlock), Look.accent, enabled = !waiting && !checking.busy && pin.isNotEmpty()) { tryPin() }
            Text(word(W.lock_tagline), Modifier.padding(top = 16.dp), color = c.textMuted, fontSize = 12.sp)
        }
    }
}

/**
 * More → App Lock: turn it on with a new PIN typed twice, or off with the
 * current one. Says plainly what the lock does and does not do.
 */
@Composable
fun AppLockSettings(prefs: AppPrefs, onDone: () -> Unit) {
    val c = LocalRoshanColors.current
    val on = prefs.hasPin()
    var first by remember { mutableStateOf("") }
    var second by remember { mutableStateOf("") }
    var problem by remember { mutableStateOf<String?>(null) }
    val wrongPin = word(W.lock_pin_wrong)
    val mismatch = word(W.lock_pin_mismatch)
    // 6 to 8 digits, the owner PIN's rule (the owner, 25 Oct 2026); an older shorter one still opens.
    val tooShort = word(W.lock_pin_new_long)
    // Turning the lock off is a door too: it counts its misses and waits with the lock itself (RK-038).
    var tries by remember { mutableIntStateOf(0) }
    val left = appLockWait(tries)
    val waiting = on && left > 0
    val scope = rememberSaveScope()
    val checking = rememberSaving()
    val focus = rememberFocusFirstEmpty(false)
    fun go() {
        val typed = first
        if (on) {
            if (waiting || typed.isEmpty()) return
            checking.run(scope) {
                val right = tryAppLock(prefs, typed)
                tries++
                if (right == true) { prefs.clearPin(); onDone() } else { problem = if (right == false) wrongPin else null; first = "" }
            }
        } else when {
            !PinHash.validOwner(typed) -> problem = tooShort
            typed != second -> { problem = mismatch; second = "" }
            else -> checking.run(scope) { withContext(Dispatchers.Default) { prefs.setPin(typed) }; onDone() }
        }
    }
    // Scrolls when large text needs more than the card's height: its buttons fell below the edge (D06).
    Column(Modifier.fillMaxSize().background(c.surface).verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(word(if (on) W.app_lock_enabled else W.app_lock_disabled), color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Text(word(W.app_lock_pc_explain), color = c.textMuted, fontSize = 13.sp)
        if (on) {
            PinField(first, word(W.lock_pin_label), focus[0], { first = it; problem = null }, ::go)
        } else {
            PinField(first, word(W.lock_pin_new_long), focus[0], { first = it; problem = null }, ::go)
            PinField(second, word(W.lock_pin_again), null, { second = it; problem = null }, ::go)
        }
        if (waiting) Text(com.innovation313.roshankhata.words.plural(WP.n_wait_seconds, left, left), color = c.owedToMe, fontSize = 13.sp)
        else problem?.let { StatusText(it, bad = true) }
        androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
            CancelButton(onDone, kind = ButtonKind.STANDARD)
            FillButton(word(if (on) W.app_lock_turn_off else W.app_lock_turn_on), if (on) c.gaveFill else Look.accent, enabled = !waiting && !checking.busy) { go() }
        }
    }
}
