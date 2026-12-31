package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.innovation313.roshankhata.data.HudhudMoments
import com.innovation313.roshankhata.data.LedgerAlerts
import com.innovation313.roshankhata.data.Money
import com.innovation313.roshankhata.data.PartyWithBalance
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.word
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * What this computer keeps of Hudhud's visits (31 Dec 2026): "show him less", and the day he last came to a place he comes to once
 * a day, in app.properties. When he comes is [HudhudMoments]' rule, the phone's own. Before a file is attached (a test) he never comes.
 */
object DeskGuests {
    private const val KEY_LESS = "hudhud_less"
    private const val KEY_CAME = "hudhud_came_"
    private var prefs: AppPrefs? = null

    /** The owner asked to see less of him. Compose reads it, so the switch repaints at once. */
    var less by mutableStateOf(false)
        private set

    fun attach(p: AppPrefs?) {
        prefs = p
        less = p?.prop(KEY_LESS) == "true"
    }

    fun showLess(value: Boolean) {
        prefs?.setProp(KEY_LESS, value.toString())
        less = value
    }

    private fun today(): Long {
        val now = System.currentTimeMillis()
        return HudhudMoments.day(now, java.util.TimeZone.getDefault())
    }

    private fun key(place: HudhudMoments.Place) = KEY_CAME + place.name.lowercase()

    /** Whether he comes to [place] now. The computer has no switch that takes him out of the app, so he is wanted wherever there is a file. */
    fun comes(place: HudhudMoments.Place): Boolean {
        val p = prefs ?: return false
        return HudhudMoments.comes(place, on = true, less = less, today = today(), last = p.prop(key(place))?.toLongOrNull() ?: 0L)
    }

    /** He has come to [place]: a daily one is not come to again today. A file that cannot be written costs a second visit, no more. */
    fun came(place: HudhudMoments.Place) {
        if (place.daily) runCatching { prefs?.setProp(key(place), today().toString()) }
    }
}

/**
 * Hudhud where he comes by himself: him, and at most one short written [line] beside him, in a room of their own at the start side, never over
 * what is on the page. He leaves after [HudhudMoments.GUEST_MS] unless the place keeps him, at once on a click on him, and with the
 * page. [keepRoom]: his room stays when he leaves, so words beside him do not move under the reader's eyes.
 */
@Composable
fun HudhudGuest(place: HudhudMoments.Place, modifier: Modifier = Modifier, line: String? = null, size: Int = GUEST_DP, keepRoom: Boolean = false) {
    val comes = remember(place) { DeskGuests.comes(place) }
    var gone by remember(place) { mutableStateOf(false) }
    if (!comes) return
    LaunchedEffect(place) {
        withContext(Dispatchers.IO) { DeskGuests.came(place) }
        if (!place.stays) {
            delay(HudhudMoments.GUEST_MS)
            gone = true
        }
    }
    if (gone) {
        if (keepRoom) Spacer(modifier.size(size.dp))
        return
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        HudhudFigureView(place.act, size, serial = 1, onTap = { gone = true })
        if (line != null) Text(
            line, Modifier.weight(1f, fill = false).background(Look.layer, Look.card).border(1.dp, Look.strokeCard, Look.card).padding(horizontal = 14.dp, vertical = 9.dp),
            color = LocalRoshanColors.current.ink, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis
        )
    }
}

/** His side on a page, in dp. */
const val GUEST_DP = 96

/** His side over a row of the Khata list, which is narrow. */
private const val GUIDE_DP = 72

/** How long the row he shows is lit. */
private const val GUIDE_LIT_MS = 1_600L

/**
 * Home with his strip at its foot, so nothing on the page moves when he comes or goes: the greeting at the day's first opening; at a
 * later one, once a day, the word that a cheque or goods near their date need a look.
 */
@Composable
fun HomeWithGuest(alerts: List<LedgerAlerts.Alert>, page: @Composable () -> Unit) {
    val morning = remember { DeskGuests.comes(HudhudMoments.Place.MORNING) }
    val due = alerts.any { it.kind == LedgerAlerts.Kind.CHEQUE || it.kind == LedgerAlerts.Kind.EXPIRING }
    Column(Modifier.fillMaxSize().background(Look.layerAlt)) {
        Box(Modifier.weight(1f).fillMaxWidth()) { page() }
        val foot = Modifier.padding(horizontal = 24.dp, vertical = 6.dp)
        if (morning) HudhudGuest(HudhudMoments.Place.MORNING, foot, word(W.hud_desk_morning))
        else if (due) HudhudGuest(HudhudMoments.Place.DUE, foot, word(W.hud_desk_due))
    }
}

/** What the window tells him of: the customer an answer of his opened, and a payment just written. */
class DeskVisits {
    /** The customer whose row he shows in the Khata list; null: none. */
    var guide by mutableStateOf<Long?>(null)

    /** Who has just paid, and the balance before it in whole paisa; null: nobody just now. */
    var paid by mutableStateOf<Pair<Long, Long>?>(null)

    /** The payment just written brought [p]'s account to nought. An undo, a delete or a restore is no payment and never sets [paid]. */
    fun cleared(p: PartyWithBalance): Boolean = p.isCustomer &&
        paid?.let { (id, before) -> id == p.id && HudhudMoments.cleared(before, Money.minor(p.balance), undone = false) } == true

    /** Lets both go in time: another customer or page opened, or the visit's own time over. */
    @Composable
    fun Watch(selected: Long?, onKhata: Boolean) {
        LaunchedEffect(selected, onKhata) {
            if (!onKhata || guide != selected) guide = null
            if (!onKhata || paid?.first != selected) paid = null
        }
        LaunchedEffect(paid) {
            if (paid != null) {
                delay(HudhudMoments.GUEST_MS + PAID_SEEN_MS)
                paid = null
            }
        }
    }

    /** Brings the row he is to show into sight; a row the search or a filter hides is not shown, and he does not come. */
    @Composable
    fun Reach(shown: List<PartyWithBalance>, list: LazyListState) {
        LaunchedEffect(guide, shown.isEmpty()) {
            val id = guide
            if (id == null || shown.isEmpty()) return@LaunchedEffect
            val at = shown.indexOfFirst { it.id == id }
            if (at < 0) guide = null else list.scrollToItem((at - 1).coerceAtLeast(0))
        }
    }

    private companion object {
        /** Time for the book's list to be read again after the payment, beside his own. */
        const val PAID_SEEN_MS = 2_000L
    }
}

/** A row of the Khata list: as it is, or, when it is the one he shows, lit for a moment with him standing over its start edge. */
@Composable
fun GuidedRow(guided: Boolean, row: @Composable () -> Unit) {
    if (!guided) row()
    else Column(Modifier.fillMaxWidth()) {
        var lit by remember { mutableStateOf(true) }
        LaunchedEffect(Unit) {
            delay(GUIDE_LIT_MS)
            lit = false
        }
        HudhudGuest(HudhudMoments.Place.GUIDE, size = GUIDE_DP)
        Box(Modifier.fillMaxWidth().border(3.dp, eased(if (lit) Look.warn else Color.Transparent), Look.card)) { row() }
    }
}

/** "Show him less", in his own panel where his other choices are. */
@Composable
fun LessOfHim(onChange: (Boolean) -> Unit) {
    val less = DeskGuests.less
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FluentPill(word(W.hud_desk_less), less) { onChange(!less) }
        Text(word(W.hud_desk_less_note), color = LocalRoshanColors.current.textMuted, fontSize = 12.sp)
    }
}
