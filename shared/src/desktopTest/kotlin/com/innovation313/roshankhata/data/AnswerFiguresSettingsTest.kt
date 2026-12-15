// Plan item 5B, batch B7, domains M (the shop's settings as Hudhud tells them) and N (the backup's state and the book seal's newest day): F104 the shop
// profile card by role, F105 the backup state as the bell judges it, F106 the book seal note. The WITHHELD columns (book_settings key and value, the
// receipt header, the logo design, the seal's signed tokens) are in no card for any role: the sweep below writes invented markers into them and reads
// every card back. NOT RUN where it was written (Room needs Gradle): CI's :shared:desktopTest is its first run; a failure names the card, so read
// AnswerFacts.shop and AnswerBook.backup / sealNote first.
package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.words.W
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/**
 * The shop is "Sunrise Traders", an invented profile with every field filled: address, phone 0300 0000009, email, tax number, bank (name, title, IBAN,
 * wallet), terms, an Other shop's item words, and the four settings of how the papers behave. Backup states are held by an env that overrides the three
 * clock readings: last copy, the other phone's, the failed one's.
 */
class AnswerFiguresSettingsTest : AnswerFigureBase() {

    private val email = "sunrise.trader@example.test"
    private val tax = "STRN-0000-777"
    private val iban = "PK00TEST0000000000000777"
    private val wallet = "0300 0000008"
    private val phone = "0300 0000009"
    private val terms = "Goods once sold are taken back within seven days with the bill."

    private val profile = object : AnswerProfile {
        override fun businessName() = "Sunrise Traders"
        override fun businessNameUrdu() = "سن رائز ٹریڈرز"
        override fun businessAddress() = "12 Mill Road, Testville"
        override fun businessPhone() = phone
        override fun businessEmail() = email
        override fun strn() = tax
        override fun taxLabel() = "STRN"
        override fun termsAndConditions() = terms
        override fun currency() = Currency.DEFAULT
        override fun country() = ShopCountry.FIJI
        override fun calendar() = ShopCalendar.Kind.GREGORIAN
        override fun trade() = "GENERAL"
        override fun bankName() = "Test Bank Ltd"
        override fun bankAccountTitle() = "Sunrise Traders"
        override fun bankIban() = iban
        override fun bankJazzCash() = wallet
        override fun otherTradeName() = "Kites"
        override fun otherTradeItems() = "kite, string, reel"
        override fun photoOnStatement() = true
        override fun sealChoice() = SealChoice.OWN
        override fun paymentOnReminder() = false
        override fun askShareAfterEntry() = true
    }

    /** The roles env with the shop above and, where a test says, the three backup readings. */
    private class ShopEnv(
        val base: AnswerEnv, override val profile: AnswerProfile,
        private val last: Long? = null, private val other: Long? = null, private val failed: Long? = null
    ) : AnswerEnv by base {
        override fun lastBackupAt(): Long = last ?: base.lastBackupAt()
        override fun otherPhoneAt(): Long = other ?: base.otherPhoneAt()
        override fun backupFailedAt(): Long = failed ?: base.backupFailedAt()
    }

    private fun shopEnv(last: Long? = null, other: Long? = null, failed: Long? = null): AnswerEnv =
        ShopEnv(HudhudRolesEnv(now, viewer = false), profile, last, other, failed)

    private suspend fun askWith(dao: KhataDao, env: AnswerEnv, a: Hudhud.Ask): AnswerCard = AnswerBook.answer(env, dao, a, dao.partiesWithBalanceOnce())

    private fun plain(text: String?): String = text.orEmpty().filter { Character.getType(it) != Character.FORMAT.toInt() }

    /** Everything a card carries, as one text with the invisible format marks dropped. */
    private fun everything(card: AnswerCard): String = plain(
        (listOfNotNull(card.label, card.figure) + card.lines + card.rows.flatMap { listOf(it.name, it.figure, it.sub) } + card.secrets).joinToString(" | ")
    )

    private fun asManager() = Access.signIn(Staff(id = 61, name = "Guest manager", monthlySalary = 1.0, role = Role.MANAGER))
    private fun asCashier() = Access.signIn(Staff(id = 62, name = "Guest cashier", monthlySalary = 1.0, role = Role.CASHIER))

    // ---------- M: the shop card ----------

    /** F104: the owner is told every field of the profile as the screen holds it; the phone and the tax number are written, not said. */
    @Test
    fun theOwnerIsToldEveryFieldOfTheShop() = blocking {
        val dao = book("shop-owner")
        val e = shopEnv()
        suspend fun card(f: Hudhud.ShopFacet) = runBlockingCard(dao, e, f)
        assertEquals("Sunrise Traders", card(Hudhud.ShopFacet.NAME).figure)
        assertEquals("12 Mill Road, Testville", card(Hudhud.ShopFacet.ADDRESS).figure)
        val p = card(Hudhud.ShopFacet.PHONE)
        assertEquals(phone, plain(p.figure))
        assertEquals("a phone number is on the card, never said aloud", listOf(phone), p.secrets)
        assertEquals(email, plain(card(Hudhud.ShopFacet.EMAIL).figure))
        assertEquals(tax, plain(card(Hudhud.ShopFacet.TAX).figure))
        val bank = card(Hudhud.ShopFacet.BANK)
        val bankText = everything(bank)
        assertTrue("name, title, IBAN and wallet: $bankText", listOf("Test Bank Ltd", "Sunrise Traders", iban, wallet).all { bankText.contains(it) })
        assertEquals("the IBAN and the wallet are secrets of the card", setOf(iban, wallet), bank.secrets.toSet())
        assertEquals(Currency.DEFAULT, card(Hudhud.ShopFacet.CURRENCY).figure)
        assertEquals("Fiji", card(Hudhud.ShopFacet.COUNTRY).figure)
        val all = everything(card(Hudhud.ShopFacet.ALL))
        assertTrue("the whole card holds each private line for the owner: $all",
            listOf(email, tax, "Fiji", terms, "kite, string, reel", "Sunrise Traders", "12 Mill Road, Testville", phone).all { all.contains(it) })
        assertFalse("the bank's number is on its own card, not on the whole one", all.contains(iban))
    }

    private suspend fun runBlockingCard(dao: KhataDao, env: AnswerEnv, facet: Hudhud.ShopFacet) = askWith(dao, env, Hudhud.Ask.Shop(facet))

    /** F104: a manager and a cashier are told what their own screens show and refused the private part with no figure and no secret. */
    @Test
    fun aManagerAndACashierAreToldOnlyWhatTheirScreensShow() = blocking {
        val dao = book("shop-roles")
        val e = shopEnv()
        val privateFacets = listOf(Hudhud.ShopFacet.EMAIL, Hudhud.ShopFacet.TAX, Hudhud.ShopFacet.BANK, Hudhud.ShopFacet.COUNTRY)
        val privateTexts = listOf(email, tax, iban, wallet, "Test Bank Ltd", "Fiji", terms, "kite, string, reel")
        for (who in listOf("manager", "cashier")) {
            if (who == "manager") asManager() else asCashier()
            for (f in privateFacets) {
                val card = runBlockingCard(dao, e, f)
                assertNull("$who: no figure for $f", card.figure)
                assertTrue("$who: no secret for $f", card.secrets.isEmpty())
                assertEquals("$who: told it is the owner's", listOf(e.getString(W.hudhud_owner_only_exact)), card.lines)
            }
            for (f in listOf(Hudhud.ShopFacet.NAME, Hudhud.ShopFacet.ADDRESS, Hudhud.ShopFacet.PHONE, Hudhud.ShopFacet.CURRENCY, Hudhud.ShopFacet.TRADE)) {
                assertTrue("$who: the part his receipts carry is told: $f", runBlockingCard(dao, e, f).figure != null)
            }
            val all = runBlockingCard(dao, e, Hudhud.ShopFacet.ALL)
            val text = everything(all)
            for (secret in privateTexts) assertFalse("$who: ALL carries [$secret]", text.contains(secret))
            assertTrue("$who: the shop's own phone is on its papers", text.contains(phone))
            assertTrue("$who: the Urdu name is on posters anyone prints", text.contains("سن رائز ٹریڈرز"))
            assertTrue("$who: no private number among the secrets", all.secrets.none { it.contains(email) || it.contains(tax) || it.contains(iban) })
        }
    }

    /** The withheld columns are in no card: invented markers written into book_settings and the seal's tokens are read back in no card, for any role. */
    @Test
    fun noWithheldValueIsInAnyCardForAnyRole() = blocking {
        val dao = book("withheld")
        dao.setSetting("owner_pin_hash", "PINHASH-MARKER-3XV")
        dao.setSetting("access_key", "ACCESSKEY-MARKER-8PL")
        dao.insertSeal(BookSeal(sealedAt = now - day, fromId = 1, toId = 3, leafCount = 3, digest = "DIGEST-A", tokens = "TOKEN-MARKER-7TT"))
        val e = shopEnv(last = now - 2 * day)
        val markers = listOf("PINHASH-MARKER-3XV", "ACCESSKEY-MARKER-8PL", "TOKEN-MARKER-7TT")
        val asks = Hudhud.ShopFacet.values().map { Hudhud.Ask.Shop(it) } +
            listOf(Hudhud.Ask.BackupStatus, Hudhud.Ask.Status(Hudhud.StatusOf.BOOK), Hudhud.Ask.Today)
        for (who in listOf("owner", "manager", "cashier")) {
            Access.signOut()
            if (who == "manager") asManager() else if (who == "cashier") asCashier()
            for (a in asks) {
                val text = everything(askWith(dao, e, a))
                for (m in markers) assertFalse("$who / $a carries $m", text.contains(m))
            }
        }
    }

    /** The reader has no door to the receipt header, the logo design, a PIN or a hash: the profile it reads from has no such member. */
    @Test
    fun theProfileTheCardsReadHasNoWithheldMember() {
        val members = AnswerProfile::class.java.methods.map { it.name.lowercase(Locale.ROOT) }
        for (word in listOf("receiptheader", "logo", "pin", "hash", "salt", "secret", "password", "token")) {
            assertTrue("a member of AnswerProfile names [$word]: ${members.filter { it.contains(word) }}", members.none { it.contains(word) })
        }
    }

    // ---------- N: the backup's state and the seal's note ----------

    private val linesText = { card: AnswerCard -> plain(card.lines.joinToString(" | ")) }

    /** F105: no copy yet is said so, with the bell's sub line, as care. */
    @Test
    fun noBackupYetIsSaidAsCare() = blocking {
        val dao = book("backup-never")
        val e = shopEnv(last = 0L)
        val card = askWith(dao, e, Hudhud.Ask.BackupStatus)
        assertEquals(AnswerCard.Mood.CARE, card.mood)
        assertEquals(listOf(e.getString(W.na_backup_never), e.getString(W.na_backup_sub)), card.lines)
        assertEquals(ScreenId.BACKUP, card.open)
    }

    /** F105: under seven whole days the card says the day of the last copy; at seven whole days and over it says how many days, as care. */
    @Test
    fun aCopyIsGoodUnderSevenWholeDaysAndOldFromSeven() = blocking {
        val dao = book("backup-age")
        val week = 7 * day
        val good = shopEnv(last = now - 3 * day)
        val g = askWith(dao, good, Hudhud.Ask.BackupStatus)
        assertEquals(AnswerCard.Mood.GOOD, g.mood)
        assertEquals(listOf(good.getString(W.business_last_backup, Format.dateOnly(now - 3 * day))), g.lines)
        val edge = askWith(dao, shopEnv(last = now - week + 1), Hudhud.Ask.BackupStatus)
        assertEquals("one millisecond short of seven days", AnswerCard.Mood.GOOD, edge.mood)
        val seven = shopEnv(last = now - week)
        val s = askWith(dao, seven, Hudhud.Ask.BackupStatus)
        assertEquals("exactly seven days", AnswerCard.Mood.CARE, s.mood)
        assertEquals(seven.getString(W.na_backup, "7"), s.lines.first())
        val nine = shopEnv(last = now - 9 * day - hour)
        assertEquals("nine whole days and an hour", nine.getString(W.na_backup, "9"), askWith(dao, nine, Hudhud.Ask.BackupStatus).lines.first())
    }

    /** F105: a failed copy counts only when it is later than the last good one; another phone's copy is judged first and the same way. */
    @Test
    fun aFailedOrAnotherPhonesCopyCountsOnlyWhenLaterThanTheLastGoodOne() = blocking {
        val dao = book("backup-order")
        val last = now - 2 * day
        val failedTitle = shopEnv().getString(W.notif_backup_failed_title)
        val otherTitle = shopEnv().getString(W.notif_backup_other_phone_title)
        suspend fun first(e: AnswerEnv) = askWith(dao, e, Hudhud.Ask.BackupStatus).lines.first()
        assertEquals("failed a millisecond after the good one", failedTitle, first(shopEnv(last = last, failed = last + 1)))
        assertEquals("failed at the same moment is not later", AnswerCard.Mood.GOOD, askWith(dao, shopEnv(last = last, failed = last), Hudhud.Ask.BackupStatus).mood)
        assertEquals("failed before the good one", AnswerCard.Mood.GOOD, askWith(dao, shopEnv(last = last, failed = last - 1), Hudhud.Ask.BackupStatus).mood)
        assertEquals("another phone's is judged first", otherTitle, first(shopEnv(last = last, other = last + 1, failed = last + 2)))
        assertEquals("another phone's at the same moment is not later", AnswerCard.Mood.GOOD, askWith(dao, shopEnv(last = last, other = last), Hudhud.Ask.BackupStatus).mood)
        assertEquals("a failed copy of a book that never had one", failedTitle, first(shopEnv(last = 0L, failed = now - hour)))
    }

    /** F106: the owner is told the newest seal's day and how many entries it sealed; a manager and a cashier get the backup's own line and nothing of the seal. */
    @Test
    fun theSealsNewestDayIsToldToTheOwnerAlone() = blocking {
        val dao = book("seal-note")
        dao.insertSeal(BookSeal(sealedAt = now - 5 * day, fromId = 1, toId = 4, leafCount = 4, digest = "DIGEST-OLD", tokens = "TOKEN-MARKER-OLD"))
        dao.insertSeal(BookSeal(sealedAt = now - 2 * day, fromId = 1, toId = 9, leafCount = 9, digest = "DIGEST-NEW", tokens = "TOKEN-MARKER-NEW"))
        val e = shopEnv(last = now - day)
        val owner = askWith(dao, e, Hudhud.Ask.BackupStatus)
        assertEquals("the backup's line, then the seal's", 2, owner.lines.size)
        val seal = plain(owner.lines.last())
        assertTrue("starts with the title: $seal", seal.startsWith(e.getString(W.muhar_title) + ":"))
        assertEquals("the newest seal's 9 entries, not the older 4", 9.0, nums(seal).last(), 0.0)
        for (t in listOf("TOKEN-MARKER-OLD", "TOKEN-MARKER-NEW", "DIGEST-OLD", "DIGEST-NEW")) assertFalse("owner card carries $t", everything(owner).contains(t))
        for (who in listOf("manager", "cashier")) {
            if (who == "manager") asManager() else asCashier()
            val card = askWith(dao, e, Hudhud.Ask.BackupStatus)
            assertEquals("$who: the owner-only refusal and nothing else (D18)", listOf(e.getString(W.hudhud_owner_only_exact)), card.lines)
            assertFalse("$who: no seal line", linesText(card).contains(e.getString(W.muhar_title)))
        }
        Access.signOut()
        assertEquals("a book never sealed adds nothing", 1, askWith(book("seal-none"), e, Hudhud.Ask.BackupStatus).lines.size)
    }

    /**
     * D18 (decided 13 Dec 2026, built 15 Dec 2026, batch F1): the backup card and the book card's last-backup line are the owner's, as the Backup screen
     * is (Access.OWNER_ONLY holds BACKUP). Before, a cashier and a manager were told the backup's day. Now the owner is told it; a manager and a cashier
     * get the owner-only refusal with no day, the book card without its last-backup line, and no chip that would ask for it.
     */
    @Test
    fun theBackupIsToldToTheOwnerAlone() = blocking {
        val dao = book("backup-owner")
        val last = now - 3 * day
        val e = shopEnv(last = last)
        val copyDay = Format.dateOnly(last)
        val backupLabel = e.getString(W.hudhud_l_last_backup)
        val owner = askWith(dao, e, Hudhud.Ask.BackupStatus)
        assertEquals("the owner: the last copy's day", listOf(e.getString(W.business_last_backup, copyDay)), owner.lines)
        val ownerBook = askWith(dao, e, Hudhud.Ask.Status(Hudhud.StatusOf.BOOK))
        assertTrue("the owner's book card has the last-backup line", ownerBook.lines.any { plain(it).startsWith("$backupLabel:") })
        assertTrue(AnswerBook.usualChips(e).contains(Hudhud.Ask.BackupStatus))
        assertTrue(AnswerBook.next(e, Hudhud.Ask.Status(Hudhud.StatusOf.BOOK)).contains(Hudhud.Ask.BackupStatus))
        for (who in listOf("manager", "cashier")) {
            Access.signOut()
            if (who == "manager") asManager() else asCashier()
            val card = askWith(dao, e, Hudhud.Ask.BackupStatus)
            assertEquals("$who: the owner-only refusal", listOf(e.getString(W.hudhud_owner_only_exact)), card.lines)
            assertNull("$who: no figure", card.figure)
            assertFalse("$who: no day of a copy", everything(card).contains(copyDay))
            for (state in listOf(shopEnv(last = 0L), shopEnv(last = last, failed = last + 1), shopEnv(last = last, other = last + 1), shopEnv(last = now - 9 * day))) {
                assertEquals("$who: every backup state is refused alike", listOf(e.getString(W.hudhud_owner_only_exact)), askWith(dao, state, Hudhud.Ask.BackupStatus).lines)
            }
            val bookCard = askWith(dao, e, Hudhud.Ask.Status(Hudhud.StatusOf.BOOK))
            assertFalse("$who: the book card has no last-backup line: ${bookCard.lines}", bookCard.lines.any { plain(it).startsWith("$backupLabel:") })
            assertFalse("$who: no day of a copy on the book card", everything(bookCard).contains(copyDay))
            assertFalse("$who: no backup chip", AnswerBook.usualChips(e).contains(Hudhud.Ask.BackupStatus))
            assertFalse("$who: no backup chip after the book card", AnswerBook.next(e, Hudhud.Ask.Status(Hudhud.StatusOf.BOOK)).contains(Hudhud.Ask.BackupStatus))
        }
        Access.signOut()
    }
}
