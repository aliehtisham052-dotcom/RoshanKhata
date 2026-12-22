package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.innovation313.roshankhata.data.ShopCountry
import com.innovation313.roshankhata.data.ZoneWatch
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.word
import java.util.TimeZone

/**
 * The computer's side of [ZoneWatch] (H3-11, the owner's yes 22 Dec 2026; the phone's ZoneNote): the zone this computer
 * last used the book in, in app.properties, and Home's note while the present one would show days a day off. A computer
 * sold with another country's zone is told on its first day, by the shop's country.
 */
object ZoneDesk {
    private const val KEY = "zone_seen"
    private var prefs: AppPrefs? = null

    fun attach(p: AppPrefs) { prefs = p }

    /** What to tell now, or null; the present zone is kept when there is nothing to tell. */
    fun look(now: Long = System.currentTimeMillis(), tz: TimeZone = TimeZone.getDefault()): ZoneWatch.Change? {
        val p = prefs ?: return null
        val check = ZoneWatch.check(p.prop(KEY), ShopCountry.current, now, tz)
        check.keep?.let { p.setProp(KEY, it) }
        return check.change
    }

    /** "This is right": the present zone is the book's from now on. */
    fun accept(tz: TimeZone = TimeZone.getDefault()) { prefs?.setProp(KEY, tz.id) }
}

/** Home's note, one card over the figures; a click says it in full. Drawn only while there is something to tell. */
@Composable
fun ZoneNote(dayTick: Int) {
    // Windows' own zone, read as Home opens and when the day turns; Java keeps the zone it started with until the app restarts.
    var change by remember { mutableStateOf<ZoneWatch.Change?>(null) }
    LaunchedEffect(dayTick) { change = runCatching { ZoneDesk.look() }.getOrNull() }
    val c = change ?: return
    var asking by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clip(Look.card).background(Look.warnTint).border(1.dp, Look.goldEdge, Look.card)
            .press(Look.card) { asking = true }.padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Glyph("ic_calendar", Look.warn, 18)
        // Whole words over as many lines as it needs: the only thing in the row that may shrink.
        Text(word(W.zone_note, Format.ltr(c.expected), Format.ltr(c.now)), Modifier.weight(1f), color = Look.warn, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
    if (asking) AskDialog(
        title = word(W.zone_title),
        text = word(W.zone_body, Format.ltr(c.expected), Format.ltr(c.now)),
        confirm = word(W.zone_ok),
        onConfirm = { ZoneDesk.accept(); asking = false; change = null },
        onDismiss = { asking = false },
        height = 360
    )
}
