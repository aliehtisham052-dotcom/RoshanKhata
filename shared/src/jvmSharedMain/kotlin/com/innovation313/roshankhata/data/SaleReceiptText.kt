package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.ui.Calc
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.Words

/**
 * A ticket as plain text — what the phone shares on WhatsApp after a sale,
 * and what any screen can show as the receipt without a printer.
 */
object SaleReceiptText {
    fun build(words: Words, shop: String, s: SaleWithLines, balanceAfter: Double?, points: Loyalty.OnReceipt? = null): String {
        val sale = s.sale
        val b = StringBuilder()
        b.append(shop).append('\n')
        b.append(Format.dateTime(sale.timestamp)).append("  ").append(sale.saleNumber).append('\n')
        b.append(sale.customerName?.let { Format.name(it) } ?: words.text(W.pos_walk_in)).append("\n\n")
        // One line sold from two batches is written as two rows (FEFO); the customer reads it once (m73).
        val lines = ArrayList<SaleItem>()
        for (it in s.items) {
            val last = lines.lastOrNull()
            if (last != null && last.productId == it.productId && last.itemName == it.itemName && last.unit == it.unit && last.rate == it.rate && last.warrantyTill == it.warrantyTill)
                lines[lines.size - 1] = last.copy(quantity = last.quantity + it.quantity, discount = last.discount + it.discount,
                    serials = Serials.kept(listOfNotNull(last.serials, it.serials).joinToString("\n")))
            else lines.add(it)
        }
        for (i in lines) {
            b.append(i.itemName).append('\n')
            b.append("  ").append(Calc.trim(i.quantity)).append(com.innovation313.roshankhata.data.UnitWords.label(i.unit).let { u -> if (u.isEmpty()) "" else " $u" }).append(" × ").append(Format.ltr(Format.money(i.rate)))
            if (i.discount > 0.0) b.append("  −").append(Format.ltr(Format.money(i.discount)))
            b.append("  =  ").append(Format.ltr(Format.money(i.lineTotal))).append('\n')
            for (l in SerialWords.lines(words, i)) b.append("  ").append(l).append('\n')
        }
        b.append('\n')
        // The discount line is the discount alone: points spent are a discount in the ticket's sum, and the loyalty
        // line below says them, so the receipt no longer counts them twice (8 Nov 2026 review, m72).
        val shownDiscount = (sale.discountAmount - (points?.usedValue ?: 0.0)).coerceAtLeast(0.0)
        if (shownDiscount > Money.halfCoin || sale.discountAmount > 0.0 || sale.taxAmount > 0.0 || sale.roundOff != 0.0) {
            b.append(words.text(W.pos_subtotal)).append(": ").append(Format.ltr(Format.money(sale.subtotal))).append('\n')
            if (shownDiscount > Money.halfCoin) b.append(words.text(W.pos_discount)).append(": −").append(Format.ltr(Format.money(shownDiscount))).append('\n')
            if (sale.taxAmount > 0.0) b.append(words.text(W.pos_tax_total)).append(": ").append(Format.ltr(Format.money(sale.taxAmount))).append('\n')
            // A round-off down keeps its minus (3 Nov 2026 audit, L05): "Rs 0.40" read as forty paisa added.
            if (sale.roundOff != 0.0) b.append(words.text(W.pos_round_off)).append(": ").append(Format.ltr(Format.signedIfNegative(sale.roundOff))).append('\n')
        }
        b.append(words.text(W.pos_grand_total)).append(": ").append(Format.ltr(Format.money(sale.grandTotal))).append('\n')
        // Tax that was inside the prices (schema 36): said, not added.
        val inside = s.items.filter { it.taxIncluded == true }.sumOf { it.taxAmount ?: 0.0 }
        if (inside > Money.halfCoin) b.append(words.text(W.pos_tax_included)).append(": ").append(Format.ltr(Format.money(inside))).append('\n')
        for (p in s.payments) {
            val m = PaymentMethod.label(words, p.method)
            b.append(m).append(": ").append(Format.money(p.amount)).append(p.reference?.let { "  $it" } ?: "").append('\n')
        }
        if (sale.creditAmount > Money.halfCoin) b.append(words.text(W.pos_to_account)).append(": ").append(Format.ltr(Format.money(sale.creditAmount))).append('\n')
        // The balance in the customer's words, its side said (3 Nov 2026 audit, L05): a bare figure lost which way it ran.
        balanceAfter?.let { b.append(words.text(W.net_balance)).append(": ").append(sale.customerName?.let { n -> ReceiptBalance.named(words, it, shop, n) } ?: ReceiptBalance.text(words, it)).append('\n') } // L85: named, as the entry receipt says it
        // Loyalty (21 Oct 2026): what was spent, what was earned, what the customer holds now.
        points?.let { pt ->
            if (pt.used > 0.0) b.append(words.text(W.loyalty_used, Calc.trim(pt.used), Format.ltr(Format.money(pt.usedValue)))).append('\n')
            b.append(words.text(W.loyalty_earned, Calc.trim(pt.earned), Calc.trim(pt.balance))).append('\n')
        }
        b.append('\n').append(words.text(W.app_name))
        return b.toString()
    }
}
