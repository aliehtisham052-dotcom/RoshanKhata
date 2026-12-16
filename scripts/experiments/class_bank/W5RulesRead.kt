package com.innovation313.roshankhata.data

import java.io.File
import java.security.MessageDigest

/**
 * W5 pool QC, step 7 (docs/w5-scale-up-spec-16dec2026.md section 6): every row of a pool file read by the RULES ALONE (no sense),
 * with the ground [Hudhud.decide] would give that reading. A program for scripts/experiments/class_bank/w5_rules_read.sh; it
 * reads ONLY the file it is given (never HudhudBaseline.pass, which reads the measured sets) and writes
 * `# sha256 <hash of the input>` then `<line><TAB><label or (none)><TAB><NONE|WEAK|MEDIUM|FIRM>` per row, line = the input's
 * line number counted over its non-empty, non-# lines (the numbering w5_qc.py's pool-checked.tsv and the cycle's gate use).
 *
 * Names and goods fill {NAME} / {ITEM} as the held-out set's reader fills them (HudhudBaseline.heldFilled, copied: it is private).
 * [ground] copies Hudhud.groundOf (private): when that function changes, this copy is changed with it.
 */
object W5RulesRead {
    private val names = listOf(
        Hudhud.Name(1, "Ali Raza"), Hudhud.Name(2, "علی رضا"), Hudhud.Name(3, "علي رضا"), Hudhud.Name(4, "अली रज़ा"),
        Hudhud.Name(5, "আলী রাজা"), Hudhud.Name(6, "Bashir Ahmad"), Hudhud.Name(7, "Tariq Butt"), Hudhud.Name(8, "Naeem Khan"),
        Hudhud.Name(9, "Saleem Bhai")
    )
    private val goods = listOf(
        Hudhud.Name(101, "Urea"), Hudhud.Name(102, "یوریا"), Hudhud.Name(103, "يوريا"), Hudhud.Name(104, "यूरिया"),
        Hudhud.Name(105, "ইউরিয়া"), Hudhud.Name(106, "DAP"), Hudhud.Name(107, "Sugar")
    )
    private val topics = listOf(
        Hudhud.Topic("faq_backup", "Backup بیک اپ بیک‌اپ बैकअप ব্যাকআপ نسخة احتياطية پشتیبان cadangan", "Take a backup of the book"),
        Hudhud.Topic("faq_invoice", "Invoice انوائس اِنوائس इनवॉइस বিল ইনভয়েস فاتورة فاکتور faktur bill", "Make an invoice"),
        Hudhud.Topic("faq_customer", "Customer گاہک گراهڪ ग्राहक গ্রাহক عميل مشتری pelanggan", "Add a customer")
    )

    private fun filled(lang: String, text: String): String {
        val (name, item) = when (lang) {
            "ur", "sd", "fa" -> "علی رضا" to "یوریا"
            "ar" -> "علي رضا" to "يوريا"
            "hi" -> "अली रज़ा" to "यूरिया"
            "bn" -> "আলী রাজা" to "ইউরিয়া"
            else -> "Ali Raza" to "Urea"
        }
        return text.replace("{NAME}", name).replace("{ITEM}", item)
    }

    private fun label(a: Hudhud.Ask): String? = when (a) {
        is Hudhud.Ask.Guessed -> label(a.ask)
        is Hudhud.Ask.NeedName -> "needs_name"
        else -> Hudhud.labelOf(a)
    }

    private fun ground(a: Hudhud.Ask): String = when (a) {
        Hudhud.Ask.Unknown, is Hudhud.Ask.DidYouMean, is Hudhud.Ask.SpanLimit, is Hudhud.Ask.NeedName, is Hudhud.Ask.Guessed,
        is Hudhud.Ask.Now -> "NONE"
        Hudhud.Ask.Hello -> "WEAK"
        is Hudhud.Ask.Parties -> if (a.ids.size > 1) "WEAK" else "MEDIUM"
        is Hudhud.Ask.Shop, is Hudhud.Ask.Help -> "MEDIUM"
        else -> "FIRM"
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val input = File(args[0])
        val hash = MessageDigest.getInstance("SHA-256").digest(input.readBytes()).joinToString("") { "%02x".format(it) }
        HudhudSense.use(null)
        var n = 0
        File(args[1]).printWriter().use { w ->
            w.println("# sha256 $hash")
            for (raw in input.readLines(Charsets.UTF_8)) {
                if (raw.isBlank() || raw.trimStart().startsWith("#")) continue
                n++
                val cols = raw.split('\t')
                if (cols.size < 3) continue
                val lang = if (cols[0] == "in") "id" else cols[0].trim()
                val a = Hudhud.understand(filled(lang, cols[2].trim()), names, topics, lang, goods)
                w.println("$n\t${label(a) ?: "(none)"}\t${ground(a)}")
            }
        }
    }
}
