package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.words.W
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/**
 * 2 Jan 2027: every meaning the understanding model was taught, answered over a made-up book. The figures are held to the screens' own sums, the
 * money's side to hand-worked balances, and who may see to the gates. Invented names only.
 */
class MeantAnswerTest : AnswerFigureBase() {

    private class Ids(val aslam: Long, val rashid: Long, val bilal: Long, val madina: Long, val kisan: Long, val urea: Long, val zinc: Long, val dap: Long, val imran: Long)

    private fun lines(name: String) = javaClass.getResource("/$name")!!.readText().lines().filter { it.isNotBlank() && !it.startsWith("#") }

    private val pairs by lazy { lines("meant-pairs.txt").map { l -> l.split(' ').let { Meaning("book", it[0], it[1], it[2], it[3], it[4] == "yes") } } }

    /** Aslam owes 7,000 (5,000 + 4,000 less 2,000), Rashid 3,000, Bilal nothing; the shop owes Madina 9,000 and Kisan 1,000. */
    private suspend fun seed(dao: KhataDao): Ids {
        suspend fun man(name: String, village: String?, customer: Boolean = true, phone: String? = null) = dao.insertParty(party(name, phone, customer).copy(village = village))
        val aslam = man("Aslam", "Chak 12", phone = "0300 1111111"); val rashid = man("Rashid", "Kot"); val bilal = man("Bilal", "Kot")
        val madina = man("Madina Traders", null, false); val kisan = man("Kisan Depot", null, false)
        suspend fun goods(name: String, company: String, sale: Double?) = dao.insertProduct(product(name, "bag", level = 5.0).copy(company = company, category = "Fertilizer", salePrice = sale))
        val urea = goods("Urea", "FFC", 500.0); val zinc = goods("Zinc", "FMC", null); val dap = goods("DAP", "Engro", 900.0)
        suspend fun bill(who: Long, total: Double, at: Long, item: Long, name: String, q: Double, rate: Double, due: Long?, expires: Long? = null) = dao.insertSupplierBill(
            LedgerEntry(partyId = who, amount = total, isGiven = false, entryNumber = "", timestamp = at),
            SupplierBill(partyId = who, totalAmount = total, billDate = at, dueDate = due, createdAt = at), listOf(BillItem(billId = 0, productName = name, quantity = q, unit = "bag", rate = rate, productId = item, batchNumber = "B1", expiryDate = expires)))
        bill(madina, 12_000.0, now - 50 * day, urea, "Urea", 30.0, 400.0, now - 2 * day, dayStart + 20 * day)
        bill(kisan, 1_000.0, now - 40 * day, zinc, "Zinc", 10.0, 100.0, now + 5 * day, dayStart - 3 * day)
        entry(dao, madina, 3_000.0, true, now - day)
        entry(dao, aslam, 5_000.0, true, now - 45 * day, listOf(line(urea, "Urea", 10.0, "bag", 500.0)))
        entry(dao, aslam, 4_000.0, true, now - hour, listOf(line(urea, "Urea", 8.0, "bag", 500.0)))
        entry(dao, rashid, 3_000.0, true, now - 20 * day, listOf(line(urea, "Urea", 6.0, "bag", 500.0)))
        entry(dao, aslam, 2_000.0, false, now - 2 * hour)
        entry(dao, bilal, 700.0, true, now - 3 * hour); entry(dao, bilal, 700.0, false, now - 2 * hour)
        walkIn(dao, now - hour, listOf(soldLine(urea, "Urea", 1.0, "bag", 550.0, costRate = 400.0)), 550.0)
        dao.insertCashEntry(CashEntry(amount = 900.0, isIncome = false, category = "Rent", timestamp = now - hour))
        dao.insertCashEntry(CashEntry(amount = 100.0, isIncome = false, category = "Tea", timestamp = now - hour))
        dao.insertCheque(Cheque(partyId = aslam, amount = 1_500.0, isReceived = true, dueDate = dayStart + day, photoPath = "a.jpg"))
        dao.insertCheque(Cheque(partyId = rashid, amount = 800.0, isReceived = true, dueDate = dayStart - 5 * day, status = ChequeStatus.BOUNCED))
        dao.insertCheque(Cheque(partyId = madina, amount = 2_500.0, isReceived = false, dueDate = dayStart + 2 * day))
        dao.insertPlan(PaymentPlan(partyId = rashid, totalAmount = 3_000.0, installmentAmount = 1_000.0, nextDueDate = dayStart - 4 * day))
        dao.updateParty(dao.getParty(aslam)!!.copy(harvestPromise = dayStart + 3 * day))
        val imran = dao.insertStaff(Staff(name = "Imran", monthlySalary = 15_000.0)); dao.insertStaff(Staff(name = "Kashif", monthlySalary = 12_000.0))
        dao.saveAttendanceRow(StaffAttendance(staffId = imran, day = dayStart, status = Payroll.ABSENT))
        dao.insertStaffPayment(StaffPayment(staffId = imran, amount = 2_000.0, kind = Payroll.ADVANCE, timestamp = now - hour))
        dao.saveOrder(PurchaseOrder(partyId = madina, timestamp = now - 3 * day, status = OrderStatus.SENT), listOf(PurchaseOrderItem(orderId = 0, productId = dap, itemName = "DAP", quantity = 5.0, unit = "bag")))
        return Ids(aslam, rashid, bilal, madina, kisan, urea, zinc, dap, imran)
    }

    private fun m(text: String) = text.split(' ').let { Meaning("book", it[0], it[1], it[2], it[3], it[4] == "yes", it.getOrElse(5) { "none" }) }

    private suspend fun told(dao: KhataDao, text: String, s: MeantSlots = MeantSlots()) = ask(dao, Hudhud.Ask.Meant(m(text), s))

    private fun AnswerCard.text() = (listOfNotNull(label, figure) + lines + rows.map { listOfNotNull(it.name, it.figure, it.sub).joinToString(" | ") } + optionLabels.values).joinToString("\n")

    @Test
    fun everyMeaningAnswersWhoeverAndWhateverIsNamed() = blocking {
        val dao = book("every")
        val x = seed(dao)
        val slots = linkedMapOf(
            "bare" to MeantSlots(), "customer" to MeantSlots(listOf(x.aslam)), "supplier" to MeantSlots(listOf(x.madina)), "goods" to MeantSlots(goods = listOf(x.urea)),
            "two" to MeantSlots(listOf(x.aslam, x.rashid)), "two goods" to MeantSlots(goods = listOf(x.urea, x.zinc)), "worker" to MeantSlots(staff = listOf(x.imran)),
            "village" to MeantSlots(village = "Kot", by = BookEngine.By.VILLAGE), "month" to MeantSlots(by = BookEngine.By.MONTH), "day" to MeantSlots(by = BookEngine.By.DAY),
            "over" to MeantSlots(over = 1_000.0), "company" to MeantSlots(company = "FFC", by = BookEngine.By.COMPANY), "one of" to MeantSlots(listOf(x.aslam, x.rashid), oneOf = true),
            "days" to MeantSlots(from = now - 30 * day, to = now + day), "sum" to MeantSlots(amount = 4_000.0))
        assertTrue(pairs.size > 500)
        val bad = ArrayList<String>()
        for (p in pairs) for ((name, s) in slots) for (w in if (name == "bare") listOf("none", "today", "this_week", "season", "other") else listOf("none")) {
            val q = Hudhud.Ask.Meant(p.copy(`when` = w), s)
            val card = try { ask(dao, q) } catch (e: Exception) { bad += "$p $name $w: $e at ${e.stackTrace.firstOrNull { "Meant" in it.fileName.orEmpty() || "Book" in it.fileName.orEmpty() }}"; continue }
            System.getProperty("meant.dump")?.let { if (w == "none") java.io.File(it).appendText("## ${p.about} ${p.want} ${p.pick} ${p.side} ${p.not} [$name]\n${card.text()}\n") }
            if (card.ask != q) bad += "$p $name $w: not its own question"
            if (card.figure == null && card.lines.all { it.isBlank() } && card.rows.isEmpty() && card.options.isEmpty() && card.openWith == null) bad += "$p $name $w: an empty card"
            if (card.text().contains("null") || card.rows.any { it.name.isBlank() && it.figure.isBlank() }) bad += "$p $name $w: ${card.text()}"
            if (w == "other" && s.from == null && p.want != "reason" && card.options.isEmpty()) bad += "$p $name: a time not understood was answered as if it were\n${card.text()}"
        }
        assertEquals("${bad.size} bad", "", bad.take(20).joinToString("\n"))
    }

    @Test
    fun everyCardAnswers() = blocking {
        val dao = book("cards")
        val x = seed(dao)
        for (id in lines("meant-cards.txt")) for (s in listOf(MeantSlots(), MeantSlots(listOf(x.aslam), listOf(x.urea)))) {
            val door = when { id.startsWith("K") -> "term"; id.startsWith("t_") -> "talk"; id.startsWith("o_") -> "outside"; else -> "help" }
            val q = Hudhud.Ask.Meant(Meaning(if (id.startsWith("r_")) "book" .let { "help" } else door, card = id), s)
            val card = ask(dao, q)
            assertTrue("$id says nothing", card.figure != null || card.lines.isNotEmpty() || card.rows.isNotEmpty() || card.pictures.isNotEmpty())
            // A tax idea of another country is told nowhere but there ([AnswerKnowledge]); the rest are all known.
            if (AnswerKnowledge.chipLabel(env(), Hudhud.Ask.Knowledge(KnowKind.GENERAL_GUIDANCE, atom = id)) == null && id.startsWith("K")) continue
            assertFalse("$id was not understood: ${card.text()}", card.lines.any { it == env().getString(W.hudhud_unknown) })
        }
        val photo = ask(dao, Hudhud.Ask.Meant(Meaning("help", card = "r_cheque_photo"), MeantSlots(listOf(x.aslam))))
        assertEquals(listOf("a.jpg"), photo.pictures.map { it.path })
    }

    @Test
    fun theSideOfTheMoneyIsNeverTurned() = blocking {
        val dao = book("side")
        val x = seed(dao)
        assertEquals(10_000.0, num(told(dao, "balance amount none in no").figure), 0.0)
        assertEquals(10_000.0, num(told(dao, "balance amount none out no").figure), 0.0)
        assertEquals(listOf("Aslam", "Rashid"), told(dao, "balance list none in no").rows.map { it.name })
        assertEquals(listOf("Madina Traders", "Kisan Depot"), told(dao, "balance who none out no").rows.map { it.name })
        assertEquals("Kisan Depot", told(dao, "balance who least out no").rows.single().name)
        assertEquals("Aslam", told(dao, "balance who most in no").rows.first().name)
        // Asked the wrong way round of a man, his account tells the side it really stands on.
        val his = told(dao, "balance amount none out no", MeantSlots(listOf(x.aslam)))
        assertEquals(7_000.0, num(his.figure), 0.0)
        assertTrue(his.text(), AnswerBook.side(env(), 7_000.0) in his.text())
        // What came and what went, of the same days.
        assertEquals(3_250.0, num(told(dao, "payment amount none in no today").figure), 0.0)
        assertEquals(3_000.0, num(told(dao, "payment amount none out no yesterday").figure), 0.0)
        assertEquals("Madina Traders", told(dao, "payment who none out no yesterday").rows.single().name)
        assertEquals("a bounced cheque is no money", 1_500.0, num(told(dao, "cheque amount none in no").figure), 0.0)
        assertEquals(1_500.0, num(told(dao, "cheque amount most in no").rows.single().figure), 0.0)
        assertEquals(2_500.0, num(told(dao, "cheque amount none out no").figure), 0.0)
        assertEquals(listOf("Rashid"), told(dao, "payment who none in yes").rows.map { it.name })
        assertEquals(listOf("Kisan Depot"), told(dao, "payment who none out yes", MeantSlots(from = now - 2 * day)).rows.map { it.name })
        // Goods on credit from a supplier are never told as money he paid.
        assertEquals(env().getString(W.meant_none), told(dao, "payment amount none in no", MeantSlots(listOf(x.madina))).lines.first())
        assertEquals("Aslam", told(dao, "promise who none in no").rows.first { it.name == "Aslam" }.name)
        assertEquals(listOf("Madina Traders"), told(dao, "promise who none out yes").rows.map { it.name })
        assertEquals(listOf("Rashid"), told(dao, "instalment who none in yes").rows.map { it.name })
    }

    /** Read the wrong way round or not, the other way stands under it with its own name and figure (BC-3965). */
    @Test
    fun aSumOfOneWayShowsTheOtherWayUnderIt() = blocking {
        val dao = book("ways")
        val x = seed(dao)
        for ((q, s, other) in listOf(
            Triple("balance amount none in no", MeantSlots(), 10_000.0), Triple("balance amount none out no", MeantSlots(), 10_000.0),
            Triple("payment amount none out no", MeantSlots(listOf(x.aslam)), 2_000.0), Triple("payment amount none in no", MeantSlots(listOf(x.madina)), 3_000.0))) {
            val card = told(dao, q, s)
            val turned = told(dao, if (" in " in q) q.replace(" in ", " out ") else q.replace(" out ", " in "), s)
            assertTrue("$q: ${card.text()}", card.lines.any { AnswerBook.money(other) in it && turned.label.orEmpty().substringBefore("?") in it })
        }
        // One man's account says its side itself, and a list is no sum.
        assertFalse(told(dao, "balance amount none in no", MeantSlots(listOf(x.aslam))).lines.any { "9,000" in it })
    }

    @Test
    fun theFiguresAreTheScreensOwn() = blocking {
        val dao = book("screens")
        seed(dao)
        for (w in listOf("today", "yesterday", "this_week", "last_week", "this_month", "last_month", "this_year")) {
            val (from, to) = MonthWindow.done(MeantRoute.windowOf(w)!!, now)
            fun figure(c: AnswerCard) = c.figure?.let { num(it) } ?: 0.0
            assertEquals("sale $w", dao.salesTotalBetween(from, to), figure(told(dao, "sale amount none in no $w")), 0.001)
            assertEquals("paid $w", dao.customerReceivedBetween(from, to), figure(told(dao, "payment amount none in no $w")), 0.001)
            assertEquals("spent $w", dao.cashbookExpensesBetween(from - 1, to - 1), figure(told(dao, "expense amount none out no $w")), 0.001)
            assertEquals("bought $w", dao.purchaseBillTotals(from, to - 1).sumOf { it.total }, figure(told(dao, "purchase amount none out no $w")), 0.001)
        }
        // No time said of the whole shop: this month's, and the heading says so.
        val sale = told(dao, "sale amount none in no")
        assertTrue(sale.label, env().getString(W.range_this_month) in sale.label.orEmpty())
        val (f, t) = MonthWindow.thisMonth(now)
        assertEquals(dao.salesTotalBetween(f, t), num(sale.figure), 0.001)
    }

    @Test
    fun whatIsNotThereAndWhatIsNotKeptIsSaidPlainly() = blocking {
        val dao = book("nots")
        val x = seed(dao)
        val c = env()
        assertEquals(listOf("Zinc"), told(dao, "sale which none in yes this_month").rows.map { it.name })
        assertEquals(setOf("DAP"), told(dao, "stock which none none yes").rows.map { it.name }.toSet())
        assertEquals(listOf("Zinc"), told(dao, "price which none in yes").rows.map { it.name })
        assertEquals("Bilal, Rashid", told(dao, "customer who none none yes").rows.joinToString { it.name })
        assertTrue(told(dao, "instalment amount none out no").lines.first() == c.getString(W.meant_not_kept))
        // A payment says no goods, the drawer no man: said so, with what does not depend on it.
        assertEquals(c.getString(W.meant_beside), told(dao, "payment who none in no", MeantSlots(goods = listOf(x.urea))).lines.first())
        assertEquals("2", told(dao, "stock count none none no").figure)
        val why = told(dao, "balance reason none in no", MeantSlots(listOf(x.aslam)))
        assertEquals(c.getString(W.meant_reason), why.lines.first()); assertNotNull(why.figure)
        assertEquals(c.getString(W.meant_none), told(dao, "return list none none no").lines.single())
        assertEquals("Imran", told(dao, "staff who none none yes", MeantSlots()).lines.first().substringAfterLast(": ").filter { it.isLetter() })
        assertEquals("Kashif", told(dao, "staff who least none yes").rows.single().name)
        val never = told(dao, "sale date last in yes", MeantSlots(listOf(x.rashid)))
        assertTrue(never.text(), "Rashid" in never.label.orEmpty())
    }

    @Test
    fun aCashierIsToldNoFigureOfTheShop() = blocking {
        val dao = book("cashier")
        val x = seed(dao)
        Access.switchCounterMode(true)
        Access.signIn(Staff(id = 9, name = "Hamid", monthlySalary = 1.0, role = Role.CASHIER))
        val own = AnswerBook.answer(env(), dao, Hudhud.Ask.Parties(listOf(x.aslam)), dao.partiesWithBalanceOnce())
        assertEquals("a named customer, as his own screens", own.figure, told(dao, "balance amount none in no", MeantSlots(listOf(x.aslam))).figure)
        // None of the shop's sums: what it is owed and owes, its sale, its takings, its bills.
        val secret = listOf("10,000", "9,000", "12,000", "15,000", "4,550", "2,500", "1,500")
        for (p in pairs) for (s in listOf(MeantSlots(), MeantSlots(listOf(x.madina)), MeantSlots(goods = listOf(x.urea)))) {
            val card = ask(dao, Hudhud.Ask.Meant(p, s))
            val text = card.text()
            assertTrue("$p $s\n$text", secret.none { it in text })
        }
        for (id in listOf("r_photo", "r_commission", "r_history")) assertTrue(id, ask(dao, Hudhud.Ask.Meant(Meaning("help", card = id), MeantSlots(listOf(x.aslam)))).let { it.pictures.isEmpty() && it.rows.isEmpty() })
    }

    @Test
    fun anEntryOnlyOpensItsForm() = blocking {
        val dao = book("write")
        val x = seed(dao)
        val before = dao.partiesWithBalanceOnce()
        for ((side, given) in listOf("out" to true, "in" to false)) {
            val card = ask(dao, Hudhud.Ask.Meant(Meaning("do", side = side), MeantSlots(listOf(x.aslam), amount = 500.0)))
            assertEquals(OpenWith.EntryForm(500.0, given), card.openWith)
            assertEquals(x.aslam, card.openParty)
        }
        assertEquals(2, ask(dao, Hudhud.Ask.Meant(Meaning("do"), MeantSlots(listOf(x.aslam), amount = 500.0))).options.size)
        assertEquals(before, dao.partiesWithBalanceOnce())
    }

    @Test
    fun everyMeaningIsSaidBackInNineLanguages() = blocking {
        val dao = book("words")
        val x = seed(dao)
        val parties = dao.partiesWithBalanceOnce()
        for (tag in listOf("en", "ur", "ur-Latn", "hi", "sd", "ar", "fa", "bn", "id")) {
            val c = HudhudRolesEnv(now, viewer = false, locale = Locale.forLanguageTag(tag))
            for (p in pairs) for (s in listOf(MeantSlots(), MeantSlots(listOf(x.aslam), listOf(x.urea)), MeantSlots(staff = listOf(x.imran), over = 500.0))) {
                val q = Hudhud.Ask.Meant(p, s)
                val line = MeantWords.line(c, q, MeantAnswer.names(c, dao, q, parties))
                assertTrue("$tag $p $s: $line", !line.isNullOrBlank() && "%" !in line && "null" !in line)
                if (s.people.isNotEmpty()) assertTrue("$tag $p names the man: $line", "Aslam" in line!!)
            }
        }
        assertEquals("a name that is not known is never dropped", null, MeantWords.line(env(), Hudhud.Ask.Meant(pairs.first(), MeantSlots(listOf(x.aslam))), MeantWords.Names.NONE))
        val latin = HudhudRolesEnv(now, viewer = false, locale = Locale.forLanguageTag("ur-Latn"))
        fun said(t: String, s: MeantSlots) = MeantWords.line(latin, Hudhud.Ask.Meant(m(t), s), MeantWords.Names({ "Aslam" }, { "Urea" }, { null }))!!.filter { Character.getType(it) != Character.FORMAT.toInt() }
        assertEquals("Aslam se kitna lena hai?", said("balance amount none in no", MeantSlots(listOf(x.aslam))))
        assertEquals("Aslam ko kitna dena hai?", said("balance amount none out no", MeantSlots(listOf(x.aslam))))
        assertEquals("Urea kitna bika? · Is mahine", said("sale quantity none in no this_month", MeantSlots(goods = listOf(x.urea))))
    }

    @Test
    fun theRowsOfAChoiceSayBothSidesAndNothingIsAnswered() = blocking {
        val dao = book("choice"); val x = seed(dao)
        val out = Hudhud.Ask.Meant(m("balance amount none out no"))
        val rules = Hudhud.Ask.Figure(VoiceQuestion.Kind.TO_GET)
        val card = ask(dao, Hudhud.Ask.DidYouMean(listOf(out, rules), Hudhud.Unsure.MEANT))
        assertTrue(card.optionCard)
        assertEquals(listOf(out, rules), card.options)
        assertEquals(2, card.optionLabels.values.distinct().size)
        assertEquals(null, card.figure)
        // The same question said twice is no choice: answered.
        val one = ask(dao, Hudhud.Ask.DidYouMean(listOf(Hudhud.Ask.Meant(m("balance amount none in no")), rules), Hudhud.Unsure.MEANT))
        assertFalse(one.optionCard)
        assertNotNull(one.figure)
        // After a "no" one row is still only offered, and none left asks for other words.
        assertTrue(ask(dao, Hudhud.Ask.DidYouMean(listOf(out), Hudhud.Unsure.MEANT_NEXT)).optionCard)
        assertEquals(1, ask(dao, Hudhud.Ask.DidYouMean(emptyList(), Hudhud.Unsure.MEANT_NEXT)).lines.size)
        // A reading of the rules about one man says whom.
        val man = ask(dao, Hudhud.Ask.DidYouMean(listOf(out, Hudhud.Ask.Person(listOf(x.aslam), Hudhud.Facet.PHONE)), Hudhud.Unsure.MEANT))
        assertTrue(man.optionLabels.values.last().contains("Aslam"))
    }

    @Test
    fun oneMansPictureCarriesHisPlaceAndHowHisAccountStands() = blocking {
        val dao = book("face"); val x = seed(dao)
        for (id in listOf(x.aslam, x.madina)) dao.updateParty(dao.getParty(id)!!.copy(photoPath = "p$id.jpg"))
        val ask = { id: Long -> Hudhud.Ask.Meant(Meaning("outside", card = "r_photo"), MeantSlots(listOf(id))) }
        val his = ask(dao, ask(x.aslam))
        assertEquals(1, his.pictures.size)
        assertEquals(AnswerBook.money(7_000.0), his.figure)
        assertTrue(his.money)
        assertEquals(true, his.owed)
        assertTrue(his.lines.first().contains("Chak 12"))
        ask(dao, ask(x.madina)).let { assertEquals(AnswerBook.money(9_000.0), it.figure); assertEquals(false, it.owed) }
        // A cheque's picture row: to come to the shop.
        val cheque = ask(dao, Hudhud.Ask.Meant(Meaning("outside", card = "r_cheque_photo"))).pictures.single()
        assertEquals(true, cheque.owed)
    }

    @Test
    fun theFirstAndTheLastOfAGroupGoByTheirDay() = blocking {
        val dao = book("firstlast"); val x = seed(dao)
        suspend fun who(pick: BookEngine.Pick) =
            (BookFacts.answer(dao, BookEngine.Plan(BookEngine.About.PURCHASE, by = BookEngine.By.WHO, pick = pick), now) as BookEngine.Answer.Rows).lines.single().id
        assertEquals(x.madina, who(BookEngine.Pick.FIRST))
        assertEquals(x.kisan, who(BookEngine.Pick.LAST))
    }
}
