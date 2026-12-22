package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What a CSV from another ledger app may become: name, phone, balance; nothing guessed. */
class CsvImportTest {

    @Test
    fun `the app's own customer export reads back exactly`() {
        val csv = "﻿\"نام\",\"فون نمبر\",\"کل بیلنس\"\r\n\"Zahid, \"\"Pasrur\"\"\",\"\",\"-150.50\"\r\n\"علی\",\"0300 1234567\",\"2000\"\r\n"
        assertEquals(
            listOf(CsvImport.Row("Zahid, \"Pasrur\"", null, -150.5), CsvImport.Row("علی", "0300 1234567", 2000.0)),
            CsvImport.parse(csv)
        )
    }

    @Test
    fun `the app's own export reads back in all nine languages, its type column too`() {
        // 25 Oct 2026: the Arabic phone header "رقم الهاتف" holds "رقم", the Urdu word for an amount, and was
        // taken for the balance column. The export's fourth column says who is a supplier (H2-06, 22 Dec 2026).
        val heads = listOf(
            listOf("Name", "Phone number", "Net balance", "Customer / Supplier"),
            listOf("نام", "فون نمبر", "کل بیلنس", "گاہک / سپلائر"),
            listOf("Naam", "Phone number", "Kul balance", "Gahak / Supplier"),
            listOf("نالو", "فون نمبر", "خالص بيلنس", "گراهڪ / سپلائر"),
            listOf("الاسم", "رقم الهاتف", "الرصيد الصافي", "عميل / مورّد"),
            listOf("نام", "شمارهٔ تلفن", "مانده خالص", "مشتری / تأمین‌کننده"),
            listOf("नाम", "फ़ोन नंबर", "कुल बैलेंस", "ग्राहक / सप्लायर"),
            listOf("নাম", "ফোন নম্বর", "নিট ব্যালেন্স", "গ্রাহক / সরবরাহকারী"),
            listOf("Nama", "Nomor telepon", "Saldo bersih", "Pelanggan / Pemasok")
        )
        for (h in heads) {
            val sb = StringBuilder("\uFEFF")
            CsvCell.appendRow(sb, h)
            CsvCell.appendRow(sb, listOf("Ali", "0300 1234567", "2000", h[3].substringBefore(" /")))
            CsvCell.appendRow(sb, listOf("Seeds Co.", "", "-150.5", h[3].substringAfter("/ ")))
            assertEquals(
                h[1],
                listOf(CsvImport.Row("Ali", "0300 1234567", 2000.0, isCustomer = true), CsvImport.Row("Seeds Co.", null, -150.5, isCustomer = false)),
                CsvImport.parse(sb.toString())
            )
        }
    }

    @Test
    fun `semicolons, rupee signs and thousands separators`() {
        val csv = "Customer Name;Mobile;Due Amount\nBilal;03001112223;Rs 1,200.50\nAkram;;(500)\n"
        assertEquals(
            listOf(CsvImport.Row("Bilal", "03001112223", 1200.5), CsvImport.Row("Akram", null, -500.0)),
            CsvImport.parse(csv)
        )
    }

    @Test
    fun `no header row - the phone and the balance are found by what they hold`() {
        val csv = "Bilal,0300-1112223,700\nAkram,0321 4445556,-50\n"
        val rows = CsvImport.parse(csv)
        assertEquals(listOf("Bilal", "Akram"), rows.map { it.name })
        assertEquals(listOf("0300-1112223", "0321 4445556"), rows.map { it.phone })
        assertEquals(listOf(700.0, -50.0), rows.map { it.balance })
    }

    @Test
    fun `columns in another order, tab separated, Urdu digits`() {
        val csv = "Balance\tName\tPhone\n۱۲۰۰\tنواز\t\n"
        assertEquals(listOf(CsvImport.Row("نواز", null, 1200.0)), CsvImport.parse(csv))
    }

    @Test
    fun `rows without a name are left out, an unreadable balance is zero`() {
        val csv = "Name,Phone,Balance\n,0300,500\nKashif,,n/a\n"
        // Zero, and said to be unread (3 Nov 2026 audit): the preview counts such rows before anything is written.
        assertEquals(listOf(CsvImport.Row("Kashif", null, 0.0, unreadable = true)), CsvImport.parse(csv))
    }

    @Test
    fun `amounts`() {
        assertEquals(1200.0, CsvImport.amount("1,200")!!, 0.0)
        assertEquals(-75.25, CsvImport.amount("-75.25")!!, 0.0)
        assertEquals(-300.0, CsvImport.amount("300-")!!, 0.0)
        // The rupee's closing "/-" is not a minus.
        assertEquals(1200.0, CsvImport.amount("Rs. 1,200/-")!!, 0.0)
        assertEquals(-1200.0, CsvImport.amount("(Rs 1,200/-)")!!, 0.0)
        assertNull(CsvImport.amount("Ali"))
        assertNull(CsvImport.amount(""))
    }

    @Test
    fun `someone already in the book is recognised`() {
        val book = listOf(PartyWithBalance(1, "Bilal  Ahmed", "0300 1112223", true, null, 0.0))
        assertTrue(CsvImport.alreadyIn(CsvImport.Row("bilal ahmed", "+92 300 1112223", 5.0), book))
        assertTrue(CsvImport.alreadyIn(CsvImport.Row("Bilal Ahmed", null, 5.0), book))
        assertEquals(false, CsvImport.alreadyIn(CsvImport.Row("Bilal Ahmed", "0333 9998887", 5.0), book))
    }

    @Test
    fun `the decimal mark is read from the figure - Indonesian sheets 23 Oct`() {
        // A mark used twice groups; with both marks the last one is the decimal.
        assertEquals(1500000.0, CsvImport.amount("1.500.000", groupDots = false)!!, 0.0)
        assertEquals(1250.5, CsvImport.amount("1.250,50", groupDots = false)!!, 0.0)
        assertEquals(1200.5, CsvImport.amount("Rs 1,200.50", groupDots = false)!!, 0.0)
        assertEquals(150000.0, CsvImport.amount("1,50,000", groupDots = false)!!, 0.0)
        // A lone comma: before three digits it groups, before one or two it is the decimal.
        assertEquals(1200.0, CsvImport.amount("1,200/-", groupDots = false)!!, 0.0)
        assertEquals(12.5, CsvImport.amount("12,5", groupDots = false)!!, 0.0)
        // A lone dot before three digits groups only where dots group (or the cell says Rp).
        assertEquals(15000.0, CsvImport.amount("15.000", groupDots = true)!!, 0.0)
        assertEquals(15000.0, CsvImport.amount("Rp 15.000", groupDots = false)!!, 0.0)
        assertEquals(1.125, CsvImport.amount("1.125", groupDots = false)!!, 0.0)
        assertEquals(-500.0, CsvImport.amount("(500)", groupDots = true)!!, 0.0)
    }

    @Test
    fun `a semicolon sheet groups with dots`() {
        assertTrue(CsvImport.dotGroups("Nama;Harga\nBeras;15.000\n"))
        val rows = ProductCsv.parse("Nama;Harga\nBeras;15.000\nGula;12,5\n")
        assertEquals(listOf(15000.0, 12.5), rows.map { it.salePrice })
    }

    @Test
    fun `any currency's sign or code and a ledger's Dr or Cr are read, never taken as nothing`() {
        // 3 Nov 2026 audit, M40: each of these came in as a 0 balance.
        assertEquals(1200.5, CsvImport.amount("$1,200.50", groupDots = false)!!, 0.0)
        assertEquals(1200.0, CsvImport.amount("1,200 AED", groupDots = false)!!, 0.0)
        assertEquals(1200.0, CsvImport.amount("SAR 1,200", groupDots = false)!!, 0.0)
        assertEquals(1200.0, CsvImport.amount("۱٬۲۰۰ ریال", groupDots = false)!!, 0.0)
        assertEquals(1200.0, CsvImport.amount("Tk 1,200", groupDots = false)!!, 0.0)
        assertEquals(1200.5, CsvImport.amount("€1.200,50", groupDots = false)!!, 0.0)
        assertEquals(2500.0, CsvImport.amount("KSh 2,500", groupDots = false)!!, 0.0)
        assertEquals(1250.0, CsvImport.amount("1,250 Dr", groupDots = false)!!, 0.0)
        assertEquals(-1250.0, CsvImport.amount("1,250 Cr", groupDots = false)!!, 0.0)
        assertEquals(500.0, CsvImport.amount("ر.س 500", groupDots = false)!!, 0.0)
    }

    @Test
    fun `a balance cell too big for any shop is unreadable, never infinity`() {
        assertEquals(null, CsvImport.amount("1" + "0".repeat(400), groupDots = false))
        assertEquals(null, CsvImport.amount("5000000000000", groupDots = false))
        assertEquals(1000.0, CsvImport.amount("1000", groupDots = false)!!, 0.0)
    }

    @Test
    fun `a file is read as UTF-16, UTF-8 or Windows-1252 by its bytes`() {
        val text = "Name,Balance\nCaf\u00e9,500\n"
        assertEquals(text, CsvImport.decode(text.toByteArray(Charsets.UTF_8)))
        assertEquals(text, CsvImport.decode(byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + text.toByteArray(Charsets.UTF_16LE)))
        assertEquals(text, CsvImport.decode(text.toByteArray(java.nio.charset.Charset.forName("windows-1252"))))
    }

    /** One rule for what comes in, the phone's import and the computer's (17 Nov 2026, L009). Made-up names and numbers. */
    @Test
    fun `rows already in the book or twice in the file come in once, and the sign is the owner's choice`() {
        val book = listOf(PartyWithBalance(1, "Test Customer A", "0300 1234567", true, null, 500.0))
        val rows = listOf(
            CsvImport.Row("test customer  a", "+92 300 1234567", 200.0),   // in the book: same name, same number
            CsvImport.Row("Test Customer B", null, -75.5),
            CsvImport.Row("TEST CUSTOMER B", null, 10.0),                // twice in the file
            CsvImport.Row("Test Customer A", "0300 0000001", 40.0),      // same name, another number: a new person
            CsvImport.Row("Test Customer C", "0300 7654321", 0.0, unreadable = true)
        )
        val inc = CsvImport.incoming(rows, book)
        // Another person of that name, with no number to tell the two by, comes in with a number after his name (H2-07).
        assertEquals(listOf("Test Customer B", "TEST CUSTOMER B (2)", "Test Customer A", "Test Customer C"), inc.fresh.map { it.name })
        assertEquals(listOf(1, 0, 1), listOf(inc.skipped, inc.twice.size, inc.sameName))
        assertEquals(listOf(-75.5, 10.0, 40.0, 0.0), CsvImport.signed(inc.fresh, positiveOwesMe = true).map { it.balance })
        assertEquals(listOf(75.5, -10.0), CsvImport.signed(inc.fresh, positiveOwesMe = false).map { it.balance }.take(2))
        assertTrue(CsvImport.signed(inc.fresh, positiveOwesMe = false).last().unreadable)
    }

    // ---- 22 Dec 2026, HP-1: every file and figure below is made up ----

    private fun balances(csv: String) = CsvImport.parse(csv).associate { it.name to it.balance }

    @Test
    fun debitAndCreditColumnsKeepTheirSides() {
        val read = CsvImport.read("Name,Phone,Debit,Credit\nKamran,03001234567,1500,\nHina,03007654321,,700\nBilal,,900,200\n")
        assertEquals(mapOf("Kamran" to 1500.0, "Hina" to -700.0, "Bilal" to 700.0), read.rows.associate { it.name to it.balance })
        assertEquals("Debit" to "Credit", read.sides)
        assertNull(read.balanceFrom)
        assertEquals(mapOf("Kamran" to 1300.0), balances("Name,You Gave,You Got\nKamran,1500,200\n"))
        assertEquals(mapOf("Kamran" to 1500.0, "Hina" to -700.0), balances("Name,You'll Get,You'll Give\nKamran,1500,\nHina,,700\n"))
        assertEquals(mapOf("کامران" to 1500.0, "حنا" to -700.0), balances("نام,بنام,جمع\nکامران,1500,\nحنا,,700\n"))
        // A figure on neither side that cannot be read is still said.
        assertTrue(CsvImport.parse("Name,Debit,Credit\nKamran,abc,\n").single().unreadable)
    }

    @Test
    fun aTypeColumnGivesTheSide() {
        assertEquals(mapOf("Kamran" to 1500.0, "Hina" to -700.0), balances("Name,Balance,Type\nKamran,1500,Debit\nHina,700,Credit\n"))
        assertEquals(mapOf("Kamran" to 1500.0, "Hina" to -700.0), balances("Name,Balance,Dr/Cr\nKamran,1500,Dr.\nHina,700,Cr.\n"))
    }

    @Test
    fun creditInWordsIsMinus() {
        assertEquals(-700.0, CsvImport.amount("700 Credit", groupDots = false)!!, 0.0)
        assertEquals(700.0, CsvImport.amount("700 Debit", groupDots = false)!!, 0.0)
        assertEquals(-700.0, CsvImport.amount("700 جمع", groupDots = false)!!, 0.0)
        assertEquals(700.0, CsvImport.amount("700 بنام", groupDots = false)!!, 0.0)
    }

    @Test
    fun balanceBeatsTotalAmount() {
        val read = CsvImport.read("Name,Phone,Total Amount,Paid Amount,Balance\nHina,,50000,45000,5000\n")
        assertEquals(5000.0, read.rows.single().balance, 0.0)
        assertEquals("Balance", read.balanceFrom)
        assertEquals(5000.0, CsvImport.parse("Name,Credit Amount,Debit Amount,Balance\nHina,45000,50000,5000\n").single().balance, 0.0)
        assertEquals(1500.0, CsvImport.parse("Name,Limit Amount,Balance\nHina,50000,1500\n").single().balance, 0.0)
        assertEquals(1500.0, CsvImport.parse("Name,Credit Limit,Balance\nHina,50000,1500\n").single().balance, 0.0)
    }

    @Test
    fun aDueDateIsNeverABalance() {
        for (date in listOf("12 May 2026", "31.12.2026", "2026-12-31", "31/12/2026")) {
            val r = CsvImport.parse("Name,Phone,Due Date,Balance\nKamran,03001234567,$date,1500\n").single()
            assertEquals(date, 1500.0, r.balance, 0.0)
            assertEquals(false, r.unreadable)
        }
    }

    @Test
    fun closingBalanceWinsOverOpening() {
        assertEquals(1500.0, CsvImport.parse("Name,Opening Balance,Closing Balance\nKamran,100,1500\n").single().balance, 0.0)
        assertEquals(1500.0, CsvImport.parse("Name,Opening Balance,Balance\nKamran,100,1500\n").single().balance, 0.0)
        assertEquals(100.0, CsvImport.parse("Name,Opening Balance\nKamran,100\n").single().balance, 0.0)
    }

    @Test
    fun twoFigureColumnsNobodyNamedAreRefused() {
        val named = CsvImport.read("Name,Total Amount,Paid Amount\nHina,50000,45000\nBilal,900,100\n")
        assertEquals(CsvImport.Why.UNCLEAR_COLUMNS, named.why)
        assertEquals(listOf("Total Amount", "Paid Amount"), named.figureColumns)
        assertTrue(named.rows.isEmpty())
        assertEquals(listOf("2", "3"), CsvImport.read("Hina,50000,45000\nBilal,900,100\n").figureColumns)
        // The row's own number is not money.
        assertEquals(mapOf("Hina" to 500.0, "Bilal" to 900.0), balances("1,Hina,500\n2,Bilal,900\n"))
        assertEquals(mapOf("Hina" to 500.0, "Bilal" to 900.0), balances("Sr,Name,Balance\n1,Hina,500\n2,Bilal,900\n"))
    }

    @Test
    fun customerIdIsNotTheName() {
        assertEquals("Kamran", CsvImport.parse("Customer ID,Customer Name,Balance\nC001,Kamran,500\n").single().name)
        assertEquals("Kamran", CsvImport.parse("Customer Code,Customer,Balance\nC001,Kamran,500\n").single().name)
    }

    @Test
    fun contactNameIsTheName() {
        assertEquals(listOf(CsvImport.Row("Kamran", "03001234567", 0.0)), CsvImport.parse("Contact Name,Mobile\nKamran,03001234567\n"))
    }

    @Test
    fun aTotalRowIsNotACustomer() {
        val read = CsvImport.read("Name,Phone,Balance\nKamran,,1500\nHina,,700\nTotal,,2200\n")
        assertEquals(listOf("Kamran", "Hina"), read.rows.map { it.name })
        assertEquals(1, read.totalsLeftOut)
        assertEquals(1, CsvImport.read("نام,بیلنس\nکامران,1500\nکل:,1500\n").totalsLeftOut)
        // A customer of that name, with a phone or in the middle of the list, stays.
        assertEquals(0, CsvImport.read("Name,Phone,Balance\nTotal,03001234567,50\n").totalsLeftOut)
        assertEquals(0, CsvImport.read("Name,Phone,Balance\nKamran,,1500\nTotal,,50\nHina,,700\n").totalsLeftOut)
    }

    @Test
    fun aHeaderWithADigitIsAHeader() {
        assertEquals(listOf(CsvImport.Row("Kamran", "03001234567", 1500.0)), CsvImport.parse("Name,Phone 1,Balance 2026\nKamran,03001234567,1500\n"))
    }

    @Test
    fun titleLinesAreSkipped() {
        val want = listOf(CsvImport.Row("Kamran", null, 1500.0))
        assertEquals(want, CsvImport.parse("Generated on Monday\nName,Phone,Balance\nKamran,,1500\n"))
        assertEquals(want, CsvImport.parse("sep=;\nName;Phone;Balance\nKamran;;1500\n"))
        // The heading printed again on the next page is no customer either.
        assertEquals(want + CsvImport.Row("Hina", null, 700.0), CsvImport.parse("Name,Phone,Balance\nKamran,,1500\nName,Phone,Balance\nHina,,700\n"))
    }

    @Test
    fun phonesInExcelsTextFormComeBackAsWritten() {
        val sb = StringBuilder("\uFEFF")
        CsvCell.appendRow(sb, listOf("Name", "Phone number", "Net balance"))
        CsvCell.appendRow(sb, listOf("Kamran", "=\"03001234567\"", "1500"))
        CsvCell.appendRow(sb, listOf("Hina", "=\"+923007654321\"", "700"))
        assertEquals(listOf("03001234567", "+923007654321"), CsvImport.parse(sb.toString()).map { it.phone })
        // A number a spreadsheet already turned into 3.0E+09 has lost its digits: no phone, not a wrong one.
        assertNull(CsvImport.parse("Name,Phone,Balance\nKamran,3.00123E+09,5\n").single().phone)
    }

    @Test
    fun sameNameTwiceIsSaidWithItsMoney() {
        // The owner, 22 Dec 2026: the second Ali comes in as "Ali (2)", with his money, instead of being left out.
        val file = "Name,Phone,Balance\nAli,,1500\nAli,,700\nAli,03001234567,40\nAli (2),,5\nHina,03007654321,9\nHina,0300 7654321,8\n"
        val rows = CsvImport.parse(file)
        val inc = CsvImport.incoming(rows, emptyList())
        assertEquals(listOf("Ali" to 1500.0, "Ali (3)" to 700.0, "Ali (4)" to 40.0, "Ali (2)" to 5.0, "Hina" to 9.0), inc.fresh.map { it.name to it.balance })
        assertEquals(listOf(0, 2), listOf(inc.skipped, inc.sameName))
        // One name and one number is one person: the second row is left out and said.
        assertEquals(listOf(8.0), inc.twice.map { it.balance })
        // The same file again brings nobody in.
        val book = inc.fresh.mapIndexed { i, r -> PartyWithBalance(i + 1L, r.name, r.phone, true, null, r.balance) }
        assertEquals(emptyList<CsvImport.Row>(), CsvImport.incoming(rows, book).fresh)
        // A book that has one Ali already gets the second alone.
        assertEquals(listOf("Ali (3)", "Ali (4)", "Ali (2)", "Hina"), CsvImport.incoming(rows, book.take(1)).fresh.map { it.name })
    }

    @Test
    fun aCustomerAndASupplierOfOneNameAreTwo() {
        val rows = CsvImport.parse("Name,Balance\nKamran,500\n")
        assertTrue(CsvImport.asksKind(rows))
        val supplier = PartyWithBalance(1, "Kamran", null, false, null, 0.0)
        assertEquals(1, CsvImport.incoming(CsvImport.asKind(rows, customers = true), listOf(supplier)).fresh.size)
        assertEquals(1, CsvImport.incoming(CsvImport.asKind(rows, customers = false), listOf(supplier)).skipped)
        // What the file says itself is not asked, nor changed by the answer.
        val said = listOf(CsvImport.Row("Kamran", null, 1.0, isCustomer = true), CsvImport.Row("Kamran", null, 2.0, isCustomer = false))
        assertTrue(!CsvImport.asksKind(said))
        assertEquals(said, CsvImport.asKind(said, customers = false))
        assertEquals(listOf("Kamran", "Kamran"), CsvImport.incoming(said, emptyList()).fresh.map { it.name })
    }

    @Test
    fun someoneInTheBinIsSaidAndNotDoubled() {
        val bin = listOf(Party(name = "Bilal Test", phone = "0300 1234567", isDeleted = true))
        val rows = listOf(CsvImport.Row("bilal test", "03001234567", 90.0), CsvImport.Row("Bilal Test", "03007654321", 10.0))
        val inc = CsvImport.incoming(rows, emptyList(), bin)
        assertEquals(listOf(90.0), inc.inBin.map { it.balance })
        assertEquals(listOf(10.0), inc.fresh.map { it.balance })
        assertEquals(0, inc.skipped)
    }

    @Test
    fun aQuoteInsideAWordIsALetter() {
        assertEquals(
            listOf(CsvImport.Row("Kamran \"KK", "03001234567", 1500.0), CsvImport.Row("Hina", null, 700.0)),
            CsvImport.parse("Name,Phone,Balance\nKamran \"KK,03001234567,1500\nHina,,700\n")
        )
        // One that opens a cell and is never closed swallowed the rest of the file.
        assertEquals(listOf(1500.0, 700.0), CsvImport.parse("Name,Phone,Balance\n\"Kamran,,1500\nHina,,700\n").map { it.balance })
        assertEquals("Kamran\nand Sons", CsvImport.cells("\"Kamran\nand Sons\",5\n")[0][0])
    }

    @Test
    fun anExcelFileIsNamedAsSuch() {
        val xlsx = byteArrayOf(0x50, 0x4B, 3, 4) + ByteArray(300) { (it * 7).toByte() }
        assertEquals(CsvImport.Why.EXCEL, CsvImport.read(xlsx).why)
        assertEquals(CsvImport.Why.EXCEL, ProductCsv.read(xlsx).why)
        assertEquals(CsvImport.Why.NOT_A_LIST, CsvImport.read("%PDF-1.7 and more".toByteArray()).why)
        assertEquals(CsvImport.Why.NOT_A_LIST, CsvImport.read(ByteArray(400) { (it % 9).toByte() }).why)
        val plain = CsvImport.read("Name,Balance\nKamran,5\n".toByteArray())
        assertNull(plain.why)
        assertEquals(1, plain.rows.size)
        assertTrue(CsvImport.read(ByteArray(0)).rows.isEmpty())
    }

    @Test
    fun marksAndDigits() {
        val r = CsvImport.parse("Name,Phone,Balance\nKamran,\u200E۰۳۰۰۱۲۳۴۵۶۷,\u202A-1500\u202C\n").single()
        assertEquals(CsvImport.Row("Kamran", "03001234567", -1500.0), r)
        val text = "Name,Balance\nHina,500\n"
        assertEquals(text, CsvImport.decode(text.toByteArray(Charsets.UTF_16LE)))
        assertEquals(text, CsvImport.decode(text.toByteArray(Charsets.UTF_16BE)))
        // An old Mac's line ends, and a file of names alone keeps its first name.
        assertEquals(mapOf("Kamran" to 1500.0), balances("Name,Balance\rKamran,1500\r"))
        assertEquals(listOf("Kamran", "Hina"), CsvImport.parse("Kamran\nHina\n").map { it.name })
    }

    /** The old rule, one row against every row: the answers must stay the same. */
    private fun oldRule(rows: List<CsvImport.Row>, existing: List<PartyWithBalance>): Pair<List<CsvImport.Row>, Int> {
        val seen = existing.toMutableList()
        fun already(row: CsvImport.Row): Boolean {
            val digits = row.phone?.filter(Char::isDigit)?.takeLast(10)
            return seen.any { p ->
                p.name.trim().lowercase().replace(Regex("\\s+"), " ") == row.name.lowercase().replace(Regex("\\s+"), " ") &&
                    (digits.isNullOrEmpty() || p.phone.isNullOrBlank() || p.phone!!.filter(Char::isDigit).takeLast(10) == digits)
            }
        }
        val fresh = rows.filter { r -> !already(r).also { if (!it) seen += PartyWithBalance(0, r.name, r.phone, true, null, 0.0) } }
        return fresh to rows.size - fresh.size
    }

    @Test
    fun theFastRuleAnswersAsTheOldOneDid() {
        val dice = java.util.Random(7)
        val names = listOf("Ali", "ali ", "Ali  Khan", "ali khan", "Hina", "HINA")
        val phones = listOf(null, "", "n/a", "03001234567", "+92 300 1234567", "03007654321")
        repeat(300) {
            val rows = List(8) { CsvImport.Row(names[dice.nextInt(6)].trim(), phones[dice.nextInt(6)], it + 1.0) }
            val book = List(4) { PartyWithBalance(it + 1L, names[dice.nextInt(6)], phones[dice.nextInt(6)], true, null, 0.0) }
            val now = CsvImport.incoming(rows, book)
            // Every row is somewhere, once, and nobody comes in twice under one name and number.
            assertEquals(rows.size, now.fresh.size + now.skipped + now.twice.size)
            assertEquals(now.fresh.size, now.fresh.map { it.name.lowercase().replace(Regex("\\s+"), " ") to it.phone?.filter(Char::isDigit)?.takeLast(10) }.toSet().size)
            now.fresh.filter { "(" !in it.name }.forEach { assertTrue("$it", it in oldRule(rows, book).first || rows.any { r -> r == it }) }
        }
    }

    @Test(timeout = 20_000)
    fun eightThousandRowsAreQuick() {
        // The old rule compared 64 million pairs, cleaning both names each time: most of a minute.
        val rows = List(8_000) { CsvImport.Row("Test Person $it", null, 1.0) }
        val book = List(8_000) { PartyWithBalance(it + 1L, "Test Person ${it + 4_000}", null, true, null, 0.0) }
        assertEquals(4_000, CsvImport.incoming(rows, book).fresh.size)
    }
}
