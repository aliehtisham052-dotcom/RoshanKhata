package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.HudhudPaperOwner.Owner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * BC-877: an invoice keeps only a name, so with two customers of one name its owner is told by the phone printed on it, and any
 * doubt is UNKNOWN (never shown as the chosen man's). Invented numbers only.
 */
class HudhudPaperOwnerTest {

    private val a = "0300 0000005"
    private val b = "0300 0000006"

    @Test fun `the same number in another shape is the same phone`() {
        assertEquals(HudhudPaperOwner.phoneKey("03000000005"), HudhudPaperOwner.phoneKey(a))
        assertEquals("3000000005", HudhudPaperOwner.phoneKey("+92 300 0000005"))
        assertEquals(HudhudPaperOwner.phoneKey(a), HudhudPaperOwner.phoneKey("+92 300 0000005"))
        assertEquals(HudhudPaperOwner.phoneKey(a), HudhudPaperOwner.phoneKey("0300-0000005"))
    }

    @Test fun `a phone too short or missing tells nobody apart`() {
        assertNull(HudhudPaperOwner.phoneKey(null))
        assertNull(HudhudPaperOwner.phoneKey(""))
        assertNull(HudhudPaperOwner.phoneKey("12345"))
        assertEquals(Owner.UNKNOWN, HudhudPaperOwner.ownerOf(null, a, listOf(b)))
        assertEquals(Owner.UNKNOWN, HudhudPaperOwner.ownerOf("  ", a, listOf(b)))
    }

    @Test fun `his number is his, the other man's number is the other's`() {
        assertEquals(Owner.MINE, HudhudPaperOwner.ownerOf(a, a, listOf(b)))
        assertEquals(Owner.MINE, HudhudPaperOwner.ownerOf("+92 300 0000005", a, listOf(b)))
        assertEquals(Owner.OTHER, HudhudPaperOwner.ownerOf(b, a, listOf(b)))
    }

    @Test fun `any doubt is unknown, never his`() {
        // Both men keep the same number: the paper cannot be told.
        assertEquals(Owner.UNKNOWN, HudhudPaperOwner.ownerOf(a, a, listOf(a)))
        // He keeps no number: even a number nobody else has is not proof it is his.
        assertEquals(Owner.UNKNOWN, HudhudPaperOwner.ownerOf("0300 0000009", null, listOf(b)))
        // A third number, neither man's.
        assertEquals(Owner.UNKNOWN, HudhudPaperOwner.ownerOf("0300 0000009", a, listOf(b)))
    }

    @Test fun `names compare trimmed and in one case`() {
        assertEquals(HudhudPaperOwner.nameKey("Twin Ali Raza"), HudhudPaperOwner.nameKey("  twin ali raza "))
    }

    @Test fun `a paper is provably not his only when both phones are whole and differ`() {
        assertEquals(true, HudhudPaperOwner.provablyNotHis("0300-1112223", "0321 4445556"))
        assertEquals(false, HudhudPaperOwner.provablyNotHis("+92 300 1112223", "03001112223"))
        assertEquals(false, HudhudPaperOwner.provablyNotHis(null, "03001112223"))
        assertEquals(false, HudhudPaperOwner.provablyNotHis("03001112223", null))
        assertEquals(false, HudhudPaperOwner.provablyNotHis("123", "03001112223"))
        assertEquals(false, HudhudPaperOwner.provablyNotHis("", ""))
    }
}
