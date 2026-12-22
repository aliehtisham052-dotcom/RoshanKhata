package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Files as other books, spreadsheets and people really write them, each with the exact rows it must give (H2, 22 Dec 2026).
 * A row is "name|phone|balance" ("?" when the figure could not be read); a refused file is its reason. All made up. A new
 * kind of bad file goes here first, watched to fail, before the reader is changed.
 */
class ImportCorpusTest {

    private class Case(val what: String, val file: String, vararg val want: String)

    private val cases = listOf(
        Case("a plain list", "Name,Phone,Balance\nKamran,03001234567,1500\nHina,,-700\n", "Kamran|03001234567|1500", "Hina||-700"),
        Case("Windows line ends and a mark", "\uFEFFName,Balance\r\nKamran,1500\r\n", "Kamran||1500"),
        Case("tabs", "Name\tPhone\tBalance\nKamran\t03001234567\t1500\n", "Kamran|03001234567|1500"),
        Case("semicolons and dots that group", "Nama;Nomor telepon;Saldo\nBudi;;1.250.000\n", "Budi||1250000"),
        Case("blank rows between", "Name,Balance\n\n,,\nKamran,1500\n\n", "Kamran||1500"),
        Case("a comma in a quoted name", "Name,Balance\n\"Kamran, Test Bazaar\",1500\n", "Kamran, Test Bazaar||1500"),
        Case("brackets, trailing minus, rupee dash", "Name,Balance\nA Test,(500)\nB Test,300-\nC Test,\"Rs 1,200/-\"\n", "A Test||-500", "B Test||-300", "C Test||1200"),
        Case("Dr and Cr in the cell", "Party,Closing\nA Test,\"1,250 Dr\"\nB Test,700 Cr\n", "A Test||1250", "B Test||-700"),
        Case("debit and credit columns", "Date,Name,Debit,Credit\n1/12/2026,A Test,1500,\n2/12/2026,B Test,,700\n", "A Test||1500", "B Test||-700"),
        Case("a balance beside its debit and credit", "Name,Debit,Credit,Balance\nA Test,2000,500,1500\n", "A Test||1500"),
        Case("Urdu heads for the two sides", "نام,فون,بنام,جمع\nکامران,03001234567,900,\n", "کامران|03001234567|900"),
        Case("a side in its own column", "Name,Amount,Dr/Cr\nA Test,900,Dr\nB Test,400,Cr\n", "A Test||900", "B Test||-400"),
        Case("a due date before the balance", "Name,Due Date,Balance\nA Test,12 May 2026,900\n", "A Test||900"),
        Case("a credit limit before the balance", "Name,Credit Limit,Outstanding\nA Test,50000,900\n", "A Test||900"),
        Case("opening and closing", "Name,Opening Balance,Closing Balance\nA Test,1,900\n", "A Test||900"),
        Case("a code before the name", "Customer ID,Customer Name,Mobile,Balance\nC001,A Test,03001234567,900\n", "A Test|03001234567|900"),
        Case("the father's name first", "Father Name,Name,Balance\nB Test,A Test,900\n", "A Test||900"),
        Case("a title and a total", "Test Shop,,\nName,Phone,Balance\nA Test,,900\nB Test,,100\nTotal,,1000\n", "A Test||900", "B Test||100"),
        Case("a formula kept as text", "Name,Balance\n'=cmd,900\n", "=cmd||900"),
        Case("a figure that is none", "Name,Balance\nA Test,call him\n", "A Test||?"),
        Case("no heading", "A Test,03001234567,900\nB Test,0300 7654321,100\n", "A Test|03001234567|900", "B Test|0300 7654321|100"),
        Case("only a heading", "Name,Phone,Balance\n"),
        Case("nothing", ""),
        Case("two sums and no balance", "Name,Total Amount,Paid Amount\nA Test,900,100\nB Test,500,400\n", "UNCLEAR_COLUMNS"),
        Case("Arabic digits", "الاسم,رقم الهاتف,الرصيد\nكامل,٠٣٠٠١٢٣٤٥٦٧,١٥٠٠\n", "كامل|03001234567|1500"),
        Case("Hindi heads and digits", "नाम,मोबाइल,बकाया\nटेस्ट,,१५००\n", "टेस्ट||1500")
    )

    @Test
    fun everyFileGivesExactlyItsRows() {
        for (c in cases) {
            val read = CsvImport.read(c.file.toByteArray())
            val got = read.why?.let { listOf(it.name) } ?: read.rows.map { r ->
                "${r.name}|${r.phone.orEmpty()}|" + if (r.unreadable) "?" else java.math.BigDecimal(r.balance).stripTrailingZeros().toPlainString()
            }
            assertEquals(c.what, c.want.toList(), got)
        }
    }

    @Test
    fun theSameFileAgainBringsNobodyIn() {
        for (c in cases) {
            val rows = CsvImport.read(c.file.toByteArray()).rows
            val book = CsvImport.incoming(rows, emptyList()).fresh.mapIndexed { i, r -> PartyWithBalance(i + 1L, r.name, r.phone, true, null, r.balance) }
            assertEquals(c.what, 0, CsvImport.incoming(rows, book).fresh.size)
        }
    }
}
