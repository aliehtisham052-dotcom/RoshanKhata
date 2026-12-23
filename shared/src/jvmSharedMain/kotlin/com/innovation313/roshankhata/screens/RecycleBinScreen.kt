package com.innovation313.roshankhata.screens

import androidx.compose.foundation.background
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.innovation313.roshankhata.data.LedgerEntry
import com.innovation313.roshankhata.data.Party
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.wideDot
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.word

/**
 * The Recycle Bin (KMP Phase 6h): customers deleted with their entries, and
 * entries deleted on their own (an entry swept in with its customer comes
 * back with the customer and is not listed here — the phone's rule, which
 * is the DAO's query). Each has Restore. A deleted account and its entries stay until the owner deletes it
 * forever (D54, 3 Dec 2026); entries deleted on their own are kept 30 days, as the note says (RecycleBinRule).
 */
@Composable
fun RecycleBinScreen(
    parties: List<Party>,
    entries: List<LedgerEntry>,
    partyName: (Long) -> String,
    onRestoreParty: (Party) -> Unit,
    onRestoreEntry: (LedgerEntry) -> Unit,
    modifier: Modifier = Modifier,
    /** Deletes one for good (the caller confirms); null: no such button. */
    onPurgeParty: ((Party) -> Unit)? = null,
    onPurgeEntry: ((LedgerEntry) -> Unit)? = null,
    /** Empties the whole bin (the caller confirms); null: no such button. */
    onEmpty: (() -> Unit)? = null
) {
    val c = LocalRoshanColors.current
    Column(modifier.fillMaxSize().background(c.pageBg)) {
        Row(Modifier.fillMaxWidth().padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(word(W.bin_retention_note_keep), Modifier.weight(1f).padding(16.dp), color = c.textMuted, fontSize = 13.sp)
            if (onEmpty != null && (parties.isNotEmpty() || entries.isNotEmpty())) {
                TextButton(onClick = onEmpty) { Text(word(W.empty_bin), color = c.owedToMe, fontWeight = FontWeight.Bold) }
            }
        }
        if (parties.isEmpty() && entries.isEmpty()) {
            Text(word(W.bin_empty), Modifier.padding(16.dp), color = c.ink, fontSize = 15.sp)
            return@Column
        }
        LazyColumn(Modifier.fillMaxSize()) {
            items(parties, key = { "p" + it.id }) { p ->
                BinRow(
                    title = Format.name(p.name),
                    detail = word(W.bin_party_note),
                    stamp = p.deletedAt?.let { Format.dateTime(it) },
                    onRestore = { onRestoreParty(p) },
                    onPurge = onPurgeParty?.let { purge -> { purge(p) } }
                )
            }
            items(entries, key = { "e" + it.id }) { e ->
                BinRow(
                    title = Format.name(partyName(e.partyId)) wideDot Format.money(e.amount),
                    detail = word(if (e.isGiven) W.you_gave else W.you_got) wideDot e.entryNumber,
                    stamp = e.deletedAt?.let { Format.dateTime(it) },
                    onRestore = { onRestoreEntry(e) },
                    onPurge = onPurgeEntry?.let { purge -> { purge(e) } }
                )
            }
        }
    }
}

@Composable
private fun BinRow(title: String, detail: String, stamp: String?, onRestore: () -> Unit, onPurge: (() -> Unit)? = null) {
    val c = LocalRoshanColors.current
    Row(
        Modifier.fillMaxWidth().background(c.surface).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // At large text the two buttons go under the name (lesson 58), as the phone's own bin row has them.
        val under = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.3f
        val buttons: @Composable () -> Unit = {
            if (onPurge != null) TextButton(onClick = onPurge) { Text(word(W.delete_forever), color = c.owedToMe) }
            TextButton(onClick = onRestore) { Text(word(W.restore), color = c.brandGreenText, fontWeight = FontWeight.Bold) }
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(detail, color = c.textMuted, fontSize = 13.sp)
            stamp?.let { Text(it, color = c.textMuted, fontSize = 12.sp) }
            if (under) Row(verticalAlignment = Alignment.CenterVertically) { buttons() }
        }
        if (!under) buttons()
    }
    HorizontalDivider(color = c.line)
}
