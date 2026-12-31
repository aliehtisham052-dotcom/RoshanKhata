package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.innovation313.roshankhata.data.HudhudMoments
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.Words
import com.innovation313.roshankhata.words.word
import java.net.URI
import java.net.URLEncoder

/**
 * Help on the computer (KMP Phase 7v; Marhala 4, part 10 — the page frame): the keyboard's shortcuts, Ctrl+F
 * among them; the phone's questions whose answers hold true here word for word (percent sums, the Recycle Bin);
 * Report a problem as the one full window ([onReport]: the kind, the owner's words, everything sent shown first,
 * mail or copy — the page's own second, weaker form is gone); the support address written out for a computer
 * with no mail program; and the app's version. Answers written for the phone (Drive backup, lock, More menu) are
 * left off rather than shown wrong.
 */
@Composable
fun HelpPane(words: Words, onReport: () -> Unit = {}) {
    val c = LocalRoshanColors.current
    var open by remember { mutableStateOf<Int?>(null) }
    // Only answers that are true word for word on the computer: the others
    // name phone screens, Google Drive or the phone itself.
    val faqs = listOf(
        W.faq_q_percent to W.faq_a_percent,
        W.faq_q_delete to W.faq_a_delete_pc
    )
    FluentPage(word(W.help_support), null) {
        // Hudhud sits at the page's start side, waiting for a question; he says nothing here.
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            HudhudGuest(HudhudMoments.Place.HELP)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                // The keyboard shortcuts, named with the app's own words for what they do.
                Column(Modifier.widthIn(max = 760.dp).fillMaxWidth().card().padding(14.dp)) {
                    listOf(
                        "F1" to word(W.nav_khata), "F2" to word(W.you_gave), "F3" to word(W.you_got),
                        "Ctrl + K" to word(W.palette_title), "Ctrl + F" to word(W.search_parties), "Ctrl + N" to word(W.add_party), "Ctrl + P" to word(W.statement_pdf)
                    ).forEach { (k, what) ->
                        Row(Modifier.padding(vertical = 3.dp)) {
                            Text(Format.ltr(k), Modifier.widthIn(min = 90.dp).padding(end = 12.dp), color = Look.accent, fontWeight = FontWeight.Bold)
                            Text(what, color = c.ink)
                        }
                    }
                    // The counter's own keys (CounterSalePane): there F2 is the search, not "I gave".
                    Text(word(W.pos_title), Modifier.padding(top = 10.dp, bottom = 2.dp), color = c.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    COUNTER_KEYS.forEach { (k, what) ->
                        Row(Modifier.padding(vertical = 3.dp)) {
                            Text(Format.ltr(k), Modifier.widthIn(min = 90.dp).padding(end = 12.dp), color = Look.accent, fontWeight = FontWeight.Bold)
                            Text(word(what), color = c.ink)
                        }
                    }
                }
                Text(word(W.help_questions), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                faqs.forEachIndexed { i, (q, a) ->
                    val said = word(if (open == i) W.state_open else W.state_closed)
                    Column(
                        Modifier.widthIn(max = 760.dp).fillMaxWidth().card()
                            // The question is the name, open or closed its state (R6b-60: "Closed" was read in place of the question).
                            .semantics { stateDescription = said }
                            .press(Look.card) { open = if (open == i) null else i }.padding(14.dp)
                    ) {
                        Text(word(q), color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        if (open == i) Text(word(a), Modifier.padding(top = 6.dp), color = c.inkSoft, fontSize = 14.sp)
                    }
                }
                // Report a problem (the phone's ReportProblemActivity): the kind, the owner's own words, the app's and
                // Windows' versions, how many entries the book has and the crash record (the window shows them) — never a customer's name, number or balance. One window for it.
                Column(Modifier.widthIn(max = 760.dp).fillMaxWidth().card().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(word(W.report_problem), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text(word(W.report_problem_sub), color = c.textMuted, fontSize = 13.sp)
                    FluentButton(word(W.report_problem), onReport, kind = ButtonKind.ACCENT)
                }
                Column(Modifier.widthIn(max = 760.dp).fillMaxWidth().card().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    var noMail by remember { mutableStateOf(false) } // said, not a button that does nothing (R6b-59)
                    Text(word(W.help_still_stuck), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text(word(W.help_contact_blurb), color = c.textMuted, fontSize = 13.sp)
                    // The address itself, for a computer with no mail program to open.
                    Text(Format.ltr(SUPPORT_EMAIL), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    FluentButton(word(W.help_email_us), {
                        val subject = URLEncoder.encode(words.text(W.help_email_subject), "UTF-8").replace("+", "%20")
                        noMail = runCatching { java.awt.Desktop.getDesktop().mail(URI("mailto:$SUPPORT_EMAIL?subject=$subject")) }.isFailure
                    }, kind = ButtonKind.STANDARD)
                    if (noMail) StatusText(word(W.report_no_mail_pc), bad = true)
                }
                Text(word(W.about_version, System.getProperty("jpackage.app-version") ?: "dev"), color = c.textMuted, fontSize = 12.sp)
            }
        }
    }
}

/** The counter's keys, in the words of the buttons they press (CounterSalePane's own list). */
private val COUNTER_KEYS = listOf(
    "F2" to W.pos_search_hint, "F4" to W.pos_col_qty, "F6" to W.pos_discount, "F8" to W.pos_choose_customer,
    "F9" to W.pos_pay_full_cash, "F12" to W.pos_post, "Ctrl + H" to W.pos_hold, "Ctrl + Shift + P" to W.receipt_reprint
)

/** The app's support address (the owner's rule: support mail goes here). */
private const val SUPPORT_EMAIL = "innovation313.support@gmail.com"
