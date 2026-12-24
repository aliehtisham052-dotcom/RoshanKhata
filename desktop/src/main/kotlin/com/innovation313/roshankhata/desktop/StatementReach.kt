package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.ShopSettings
import com.innovation313.roshankhata.ui.dotted

/**
 * How the customer holding a statement reaches the shop and pays it (BC-3265): its address and phone in the head, the bank
 * and wallet in "How to pay" beside the sum. The phone's statement always said them (PdfExport); the computer's did not.
 */
class StatementReach(address: String?, phone: String?, bank: String?, accountTitle: String?, iban: String?, wallet: String?) {
    private fun String?.said() = this?.trim()?.takeIf { it.isNotEmpty() }
    val address = address.said()
    val phone = phone.said()
    /** The bank and whose account it is, on one line. */
    val bankWho = listOfNotNull(bank.said(), accountTitle.said()).dotted("  \u00b7  ").takeIf { it.isNotEmpty() }
    val iban = iban.said()
    val wallet = wallet.said()
    val canPay: Boolean get() = bankWho != null || this.iban != null || this.wallet != null

    companion object {
        fun of(s: ShopSettings) = StatementReach(s.businessAddress(), s.businessPhone(), s.bankName(), s.bankAccountTitle(), s.bankIban(), s.bankJazzCash())
    }
}
