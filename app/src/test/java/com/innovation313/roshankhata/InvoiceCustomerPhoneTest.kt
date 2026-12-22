package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.InvoiceFormRules
import com.innovation313.roshankhata.data.PartyPick
import com.innovation313.roshankhata.data.PartyWithBalance
import org.junit.Assert.assertEquals
import org.junit.Test

/** RK-162, H6-04 (22 Dec 2026): Hina's bill was addressed to Kamran's WhatsApp, because the box kept the last pick's phone. */
class InvoiceCustomerPhoneTest {

    private fun party(id: Long, name: String, phone: String?) =
        PartyWithBalance(id = id, name = name, phone = phone, isCustomer = true, photoPath = null, balance = 0.0)

    private val kamran = party(1, "Kamran", "0300 1234567")
    private val otherKamran = party(2, "Kamran", "0300 7654321")
    private val hina = party(3, "Hina", null)
    private val all = listOf(kamran, otherKamran, hina)

    private fun pick(p: PartyWithBalance, inBox: String, byHand: Boolean = false) =
        InvoiceFormRules.phoneAfterPick(inBox, byHand, PartyPick.resolve(all, p.name, p.id))

    @Test fun `a customer with no phone empties what the last pick filled in`() =
        assertEquals("", pick(hina, inBox = "0300 1234567"))

    @Test fun `of two men with one name the one picked gives his own number`() {
        assertEquals("0300 1234567", pick(kamran, inBox = ""))
        assertEquals("0300 7654321", pick(otherKamran, inBox = "0300 1234567"))
    }

    @Test fun `a number typed by hand stays`() =
        assertEquals("0300 0000001", pick(hina, inBox = "0300 0000001", byHand = true))

    @Test fun `a hand-emptied box is filled again`() =
        assertEquals("0300 1234567", pick(kamran, inBox = " ", byHand = true))
}
