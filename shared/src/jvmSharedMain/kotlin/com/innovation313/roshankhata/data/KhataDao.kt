package com.innovation313.roshankhata.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Dao
interface KhataDao {

    // ---------- Parties ----------

    @Insert
    suspend fun insertParty(party: Party): Long

    /**
     * A customer or supplier added from a screen, with its row in Who did what in one transaction (17 Nov 2026, the
     * owner's yes: anyone at the counter may add one, without a PIN, and the log says who did). Restores, merges and
     * imports keep [insertParty]: they write their own row.
     */
    @Transaction
    suspend fun insertPartyAudited(party: Party): Long {
        val id = insertParty(party)
        log(AuditAction.PARTY_ADDED, Access.userName, "parties", id, null)
        return id
    }

    @Update
    suspend fun updateParty(party: Party)

    /**
     * A party's details as a form changed them (22 Dec 2026, RK-053, RK-078, RK-036). [before] is the row the form opened
     * with, [after] what it says at Save: only the fields that differ are written, onto the row as it stands now, so a limit
     * or a number that arrived from the other device while the form was open stays. A changed customer / supplier choice goes
     * through [changePartyType], which keeps closed days' cash right. What changed is written in Who did what: the details
     * (PARTY_EDITED) and the credit limit (CREDIT_LIMIT, its new figure). False: the party is gone or in the bin, and
     * nothing is written.
     */
    @Transaction
    suspend fun editParty(before: Party, after: Party, user: String? = Access.userName, answer: TypeAnswer = TypeAnswer.KEEP): Boolean {
        val stored = getParty(before.id)?.takeIf { !it.isDeleted } ?: return false
        if (before.isCustomer != after.isCustomer) changePartyType(stored.id, after.isCustomer, user, answer)
        val now = getParty(stored.id) ?: return false
        val details = now.copy(
            name = changed(before.name, after.name, now.name),
            phone = changed(before.phone, after.phone, now.phone),
            fatherName = changed(before.fatherName, after.fatherName, now.fatherName),
            village = changed(before.village, after.village, now.village),
            photoPath = changed(before.photoPath, after.photoPath, now.photoPath),
            qrToken = changed(before.qrToken, after.qrToken, now.qrToken),
            noEntryShare = changed(before.noEntryShare, after.noEntryShare, now.noEntryShare),
            harvestPromise = changed(before.harvestPromise, after.harvestPromise, now.harvestPromise),
            note = changed(before.note, after.note, now.note),
            priceTier = changed(before.priceTier, after.priceTier, now.priceTier)
        )
        val row = details.copy(creditLimit = changed(before.creditLimit, after.creditLimit, now.creditLimit)?.let { Money.round(it) })
        if (row != now) updateParty(row)
        if (details != now) log(AuditAction.PARTY_EDITED, user, "parties", now.id, null)
        if (row.creditLimit != now.creditLimit) log(AuditAction.CREDIT_LIMIT, user, "parties", now.id, row.creditLimit?.let { auditAmount(it) })
        return true
    }

    @Query("SELECT * FROM parties WHERE id = :id")
    suspend fun getParty(id: Long): Party?

    /**
     * The customer a scanned card belongs to.
     *
     * Deleted customers are excluded on purpose: their card may still be in a
     * pocket, and a scan of it should say "not found" rather than open a
     * ledger the owner chose to remove. Restore the customer from the bin and
     * the same card works again — the token survives deletion.
     *
     * A record merged into another is not deleted: its card opens the record he was merged into ([CardFollow], BC-2934).
     */
    suspend fun partyByQrToken(token: String): Party? = partyByOwnQrToken(token) ?: CardFollow.find(this, token)

    @Query("SELECT * FROM parties WHERE qrToken = :token AND isDeleted = 0 LIMIT 1")
    suspend fun partyByOwnQrToken(token: String): Party?

    /** The record a card was printed for, the bin's too ([CardFollow]). */
    @Query("SELECT * FROM parties WHERE qrToken = :token LIMIT 1")
    suspend fun partyByQrTokenAny(token: String): Party?

    /** The record of this uid, the bin's too ([CardFollow]). */
    @Query("SELECT * FROM parties WHERE uid = :uid LIMIT 1")
    suspend fun partyByUidAny(uid: String): Party?

    /**
     * An existing customer of this name, if there is one.
     *
     * Case- and space-insensitive, because "Bilal", "bilal" and " Bilal " are
     * one person to the shopkeeper who typed them. Deleted parties are ignored
     * — a name freed by deleting someone should be usable again.
     */
    @Query(
        "SELECT * FROM parties " +
            "WHERE isDeleted = 0 " +
            "AND LOWER(TRIM(name)) = LOWER(TRIM(:name)) " +
            "LIMIT 1"
    )
    suspend fun findPartyByName(name: String): Party?

    /** An existing supplier of this name: a bill's new supplier is never put on a customer's account (the owner, 22 Dec 2026). */
    @Query("SELECT * FROM parties WHERE isDeleted = 0 AND isCustomer = 0 AND LOWER(TRIM(name)) = LOWER(TRIM(:name)) LIMIT 1")
    suspend fun findSupplierByName(name: String): Party?

    /**
     * An existing customer on this number, if there is one.
     *
     * A phone number identifies a person more reliably than a name does — the
     * same man may be entered as "Bilal" one week and "Bilal Bhai" the next,
     * but the number he answers on does not change. Matching on it catches
     * the duplicate a name check would let through.
     *
     * Spaces and dashes are stripped before comparing, so 0300-1234567 and
     * 03001234567 are one number.
     */
    @Query(
        "SELECT * FROM parties " +
            "WHERE isDeleted = 0 " +
            "AND phone IS NOT NULL " +
            "AND REPLACE(REPLACE(REPLACE(phone, ' ', ''), '-', ''), '+', '') = " +
            "REPLACE(REPLACE(REPLACE(:phone, ' ', ''), '-', ''), '+', '') " +
            "LIMIT 1"
    )
    suspend fun findPartyByPhone(phone: String): Party?

    /**
     * Balance convention:
     *   "I Gave"  (isGiven = 1) => party owes me more  => +amount
     *   "I Got"   (isGiven = 0) => party owes me less  => -amount
     * Deleted entries are excluded from the balance.
     */
    @Query(
        """
        SELECT p.id, p.name, p.phone, p.isCustomer, p.photoPath,
               COALESCE(SUM(CASE WHEN t.isGiven = 1 THEN t.amount ELSE -t.amount END), 0) AS balance,
               COALESCE(MAX(t.timestamp), 0) AS lastActivity,
               p.creditLimit AS creditLimit, p.priceTier AS priceTier
        FROM parties p
        LEFT JOIN transactions t
               ON t.partyId = p.id AND t.isDeleted = 0
        WHERE p.isDeleted = 0
        GROUP BY p.id
        ORDER BY p.name COLLATE NOCASE ASC
        """
    )
    fun observePartiesWithBalance(): Flow<List<PartyWithBalance>>

    /**
     * [partyIds]' live lines, reduced to what [PaymentHabit] and the Payment Radar read (whose, when, how much,
     * which way), by party and time — a slice of customers at a time ([LedgerLines], 3 Nov 2026, the speed work).
     * Deleted (recycle-bin) lines are left out, the same as the balance, so the habit and the balance agree.
     *
     * Until 3 Nov 2026 this was one query for every owing customer at once (P3 of the scaling work, 7 Oct, which
     * had already left out those who owe nothing) and another for every customer. On a wholesaler's book that is
     * 275,000 rows in one answer, and Android hands an answer to the app 2 MB at a time, running the query again
     * from its first row for every 2 MB: 10.8 seconds on CI's emulator for Home's late count, Follow-up and every
     * save while Home was open. A slice's lines fit one such window; the covering index of schema 42 reads them.
     * Up to [LedgerLines.SLICE] ids: SQLite before 3.32 (Android 10 and older) takes at most 999 values.
     */
    @Query(
        "SELECT t.partyId, t.timestamp, t.amount, t.isGiven, t.id, t.pairedEntryId, t.isQarzeHasna, " +
            "CASE WHEN t.entryKind = 'OPENING' THEN 1 ELSE 0 END AS isOpening, " +
            "CASE WHEN t.id IN (SELECT b.ledgerEntryId FROM supplier_bills b WHERE b.ledgerEntryId IS NOT NULL) THEN 1 ELSE 0 END AS isBill FROM transactions t " +
            "WHERE t.isDeleted = 0 AND t.partyId IN (:partyIds) ORDER BY t.partyId, t.timestamp"
    )
    suspend fun ledgerPointsOf(partyIds: List<Long>): List<LedgerPoint>

    /** The khata rows of one party's supplier bills ([LedgerPoint.isBill]), for a page that already holds his entries. */
    @Query("SELECT b.ledgerEntryId FROM supplier_bills b WHERE b.partyId = :partyId AND b.ledgerEntryId IS NOT NULL")
    suspend fun billEntryIdsOf(partyId: Long): List<Long>

    /** Every live customer's id (the Payment Radar's whole-shop pace reads their lines a slice at a time). */
    @Query("SELECT id FROM parties WHERE isDeleted = 0 AND isCustomer = 1 ORDER BY id")
    suspend fun liveCustomerIds(): List<Long>

    /**
     * The live customers and suppliers the owner has written a private note on ([PartyNote]): their ids only, so a list
     * ("kis kis ka note hai", Hudhud, 14 Nov 2026) never reads a long note it does not show. Reads only.
     */
    @Query("SELECT id FROM parties WHERE isDeleted = 0 AND note IS NOT NULL AND TRIM(note) <> '' ORDER BY id")
    suspend fun partyIdsWithNote(): List<Long>

    /**
     * Fasal ka Hisaab: the live lines of live CUSTOMERS (suppliers are not
     * crop credit) from [since] on - the Seasons screen reads its window
     * only (9 Oct), with [observeSeasonCarriedIn] for what came before.
     * [since] is [SeasonBook.readFrom]'s: the window's first day, or earlier when a credit was tagged to a shown season.
     */
    @Query(
        "SELECT t.partyId AS partyId, t.timestamp AS timestamp, t.amount AS amount, " +
            "t.isGiven AS isGiven, t.season AS seasonKey, t.id AS id, t.pairedEntryId AS pairedEntryId, " +
            "CASE WHEN t.isQarzeHasna = 1 OR t.entryKind IN ('OPENING', 'SUPPLIER') THEN 0 ELSE 1 END AS seasonal FROM transactions t " +
            "JOIN parties p ON p.id = t.partyId " +
            "WHERE t.isDeleted = 0 AND p.isDeleted = 0 AND p.isCustomer = 1 AND t.timestamp >= :since"
    )
    fun observeSeasonLinesSince(since: Long): Flow<List<SeasonBook.Line>>

    /** Each customer's balance on [since]: what the window carries in from before it. */
    @Query(
        "SELECT t.partyId AS partyId, " +
            "SUM(CASE WHEN t.isGiven = 1 THEN t.amount ELSE -t.amount END) AS net FROM transactions t " +
            "JOIN parties p ON p.id = t.partyId " +
            "WHERE t.isDeleted = 0 AND p.isDeleted = 0 AND p.isCustomer = 1 AND t.amount > 0 " +
            "AND t.timestamp < :since GROUP BY t.partyId"
    )
    fun observeSeasonCarriedIn(since: Long): Flow<List<SeasonBook.Carried>>

    /**
     * Each season a customer's credit was TAGGED to, with the first day such a credit was written (25 Nov 2026, E1): the
     * Seasons screen starts its reading early enough to take in a credit written before its window but tagged to a
     * season it shows ([SeasonBook.readFrom]).
     */
    @Query(
        "SELECT t.season AS season, MIN(t.timestamp) AS firstAt FROM transactions t " +
            "JOIN parties p ON p.id = t.partyId " +
            "WHERE t.isDeleted = 0 AND p.isDeleted = 0 AND p.isCustomer = 1 AND t.isGiven = 1 " +
            "AND t.season IS NOT NULL AND t.timestamp < :before GROUP BY t.season"
    )
    suspend fun seasonTagStarts(before: Long): List<SeasonBook.TagStart>

    @Query(
        "SELECT t.partyId AS partyId, t.timestamp AS timestamp, t.amount AS amount, " +
            "t.isGiven AS isGiven, t.season AS seasonKey, t.id AS id, t.pairedEntryId AS pairedEntryId, " +
            "CASE WHEN t.isQarzeHasna = 1 OR t.entryKind IN ('OPENING', 'SUPPLIER') THEN 0 ELSE 1 END AS seasonal FROM transactions t " +
            "WHERE t.isDeleted = 0 AND t.partyId = :partyId"
    )
    suspend fun seasonLinesOf(partyId: Long): List<SeasonBook.Line>

    @Query("UPDATE transactions SET season = :season WHERE id = :id")
    suspend fun setEntrySeason(id: Long, season: String?)

    /** [setEntrySeason] as the entry's page writes it, with its row in Who did what (BC-2503: the computer wrote one, the phone none). */
    @Transaction
    suspend fun setEntrySeasonAudited(id: Long, season: String?) {
        setEntrySeason(id, season)
        log(AuditAction.ENTRY_EDITED, Access.userName, "transactions", id, "season")
    }

    @Query("UPDATE transactions SET entryKind = :kind WHERE id = :id")
    suspend fun writeEntryKind(id: Long, kind: String)

    /**
     * An entry marked an opening balance, or back to an ordinary one (schema 45, 16 Nov 2026, D-02). EDIT_BOOK: a
     * cashier needs a manager's or the owner's PIN ([allowedBy]); written in Who did what with the two kinds
     * ([EntryKind.auditDetail]). Only an entry [EntryKind.refusal] allows becomes OPENING (no goods, no loan, nothing
     * another record wrote, not half of a paid-now sale, not in the bin); back to NORMAL is always allowed. Money a
     * supplier handed back ([EntryKind.MONEY], 17 Nov 2026, T43) is neither made nor unmade here — the entry form's
     * Goods / Money decides it — so a change to or from it is refused ([EntryKind.Refusal.MONEY]). Returns the refusal,
     * or null when written (or already of that kind: nothing is written then).
     */
    @Transaction
    suspend fun setEntryKind(id: Long, kind: String, user: String? = Access.userName, allowedBy: String? = null): EntryKind.Refusal? {
        Access.requireAllowed(Access.Permission.EDIT_BOOK, allowedBy)
        val to = EntryKind.shown(kind)
        val e = getEntry(id) ?: return EntryKind.Refusal.BINNED
        val from = EntryKind.of(e.entryKind)
        if (EntryKind.shown(from) == to) return null
        if (EntryKind.shown(from) == EntryKind.MONEY || to == EntryKind.MONEY) return EntryKind.Refusal.MONEY
        if (to == EntryKind.OPENING) {
            EntryKind.refusal(e, itemsOfEntry(id).isNotEmpty(), entryOwner(id))?.let { return it }
        }
        writeEntryKind(id, to)
        log(AuditAction.ENTRY_KIND_CHANGED, user, "transactions", id, EntryKind.auditDetail(from, to) + Access.allowedNote(allowedBy))
        return null
    }

    // ---------- Ledger entries ----------

    @Insert
    suspend fun insertEntry(entry: LedgerEntry): Long

    @Query("SELECT * FROM transactions WHERE partyId = :partyId AND isDeleted = 0 ORDER BY timestamp DESC")
    fun observeEntries(partyId: Long): Flow<List<LedgerEntry>>

    @Query("SELECT COUNT(*) FROM transactions")
    suspend fun totalEntryCount(): Int

    /**
     * The timestamp of the most recent transaction, or 0 if there are none.
     * Used only by automatic backup to tell whether anything has changed since
     * the last upload — paired with the entry count as a cheap fingerprint.
     */
    @Query("SELECT COALESCE(MAX(timestamp), 0) FROM transactions")
    suspend fun lastEntryActivity(): Long

    // ---------- Recycle Bin: soft delete ----------

    /** Party goes to the bin. Its entries go with it, so a restore brings back the whole ledger intact. */
    @Query("UPDATE parties SET isDeleted = 1, deletedAt = :now WHERE id = :id")
    suspend fun softDeleteParty(id: Long, now: Long = System.currentTimeMillis())

    @Query("UPDATE transactions SET isDeleted = 1, deletedAt = :now WHERE partyId = :partyId AND isDeleted = 0")
    suspend fun softDeleteEntriesOfParty(partyId: Long, now: Long = System.currentTimeMillis())

    /**
     * Move a picked set of customers to the bin, with their entries.
     *
     * @Transaction, so a crash or a failure partway leaves the ledger exactly
     * as it was — never some customers gone and their entries still counting,
     * or the other way round. All of them go under one timestamp, so a restore
     * can tell exactly which deletion a row belonged to and put the whole set
     * back together rather than a scattering of parts.
     */
    @Transaction
    suspend fun softDeleteParties(ids: List<Long>, now: Long = System.currentTimeMillis()): List<Long> {
        val kept = ArrayList<Long>()
        for (id in ids) {
            // A customer with posted counter tickets or returns stays (22 Oct 2026, the review): binning him
            // binned the tickets' khata rows, so their goods came back on the shelf while the tickets stayed
            // sold in every report, and the 30-day purge then erased the rows. The tickets are voided first.
            if (postedTicketsOf(id) > 0) { kept += id; continue }
            softDeleteEntriesOfParty(id, now)
            softDeleteParty(id, now)
            // Who sent a customer to the bin (21 Oct 2026, the critical review).
            log(AuditAction.PARTY_DELETED, Access.userName, "parties", id)
        }
        return kept
    }

    /** Posted (not voided) counter tickets and returns of [partyId]. */
    @Query(
        """
        SELECT (SELECT COUNT(*) FROM sales WHERE partyId = :partyId AND status = 'done' AND isDeleted = 0)
             + (SELECT COUNT(*) FROM sale_returns WHERE partyId = :partyId AND status = 'done' AND isDeleted = 0)
        """
    )
    suspend fun postedTicketsOf(partyId: Long): Int

    /**
     * The entries the owner picked, to the bin — all but those a bill, a
     * plan, a cheque, a counter sale or a return wrote (22 Oct 2026, the
     * review: the select-and-delete binned a ticket's own rows, and the
     * purge then erased them while the ticket stayed sold). Those are left
     * and counted; each one binned leaves an audit row. Returns how many
     * were left.
     */
    @Transaction
    suspend fun softDeleteOwnEntries(ids: List<Long>, now: Long = System.currentTimeMillis()): Int {
        var left = 0
        for (id in ids) {
            if (entryOwner(id) != null) { left++; continue }
            softDeleteEntry(id, now)
            log(AuditAction.ENTRY_DELETED, Access.userName, "transactions", id)
        }
        return left
    }

    @Query("UPDATE transactions SET isDeleted = 1, deletedAt = :now WHERE id = :id")
    suspend fun softDeleteEntry(id: Long, now: Long = System.currentTimeMillis())

    // ---------- Recycle Bin: restore ----------

    @Query("UPDATE parties SET isDeleted = 0, deletedAt = NULL WHERE id = :id")
    suspend fun restoreParty(id: Long)

    /** Restores only entries that were binned together with the party (same deletedAt window). */
    /*
     * A row a voided ticket or return took back never comes back on its own
     * (22 Oct 2026, the review): the bin offered it, and restoring the "I
     * gave" of a voided sale charged the customer again and took its goods
     * off the shelf a second time, while the ticket still read as void.
     */
    @Query(
        """
        UPDATE transactions SET isDeleted = 0, deletedAt = NULL WHERE partyId = :partyId AND deletedAt = :deletedAt
        AND NOT EXISTS (SELECT 1 FROM sales s WHERE s.status = 'void' AND s.ledgerEntryId = transactions.id)
        AND NOT EXISTS (SELECT 1 FROM sale_payments sp JOIN sales s2 ON s2.id = sp.saleId WHERE s2.status = 'void' AND sp.ledgerEntryId = transactions.id)
        AND NOT EXISTS (SELECT 1 FROM sale_returns r WHERE r.status = 'void' AND (r.ledgerEntryId = transactions.id OR r.refundEntryId = transactions.id))
        """
    )
    suspend fun restoreEntriesOfParty(partyId: Long, deletedAt: Long)

    /**
     * A party back from the bin with the entries binned with him, in ONE transaction (3 Nov 2026 audit, M11). As two
     * writes, a kill between them left him live with his entries still binned "on their own" — and the bin's
     * 30-day purge then erased them for good. [deletedAt] null: a party binned before the time was kept.
     */
    @Transaction
    suspend fun restorePartyWithEntries(partyId: Long, deletedAt: Long?) {
        restoreParty(partyId)
        CardFollow.restored(this, getParty(partyId))
        if (deletedAt != null) restoreEntriesOfParty(partyId, deletedAt)
    }

    @Query(
        """
        UPDATE transactions SET isDeleted = 0, deletedAt = NULL WHERE id = :id
        AND NOT EXISTS (SELECT 1 FROM sales s WHERE s.status = 'void' AND s.ledgerEntryId = transactions.id)
        AND NOT EXISTS (SELECT 1 FROM sale_payments sp JOIN sales s2 ON s2.id = sp.saleId WHERE s2.status = 'void' AND sp.ledgerEntryId = transactions.id)
        AND NOT EXISTS (SELECT 1 FROM sale_returns r WHERE r.status = 'void' AND (r.ledgerEntryId = transactions.id OR r.refundEntryId = transactions.id))
        AND NOT EXISTS (SELECT 1 FROM supplier_bills b WHERE b.isDeleted = 1 AND (b.ledgerEntryId = transactions.id OR b.ledgerEntryId = transactions.pairedEntryId))
        AND NOT (transactions.paymentMethod = 'cheque' AND EXISTS (SELECT 1 FROM audit_log a WHERE a.timestamp = transactions.deletedAt AND a.action = 'cheque_uncleared'))
        """
    )
    suspend fun restoreEntry(id: Long)

    /**
     * One entry back from the bin, with the other half of its cash sale when that half is in the bin too (3 Nov 2026
     * audit, M13): brought back alone, a sale returned without the cash that paid it — the customer owed what he had
     * paid — or a payment without its sale. One transaction; a half a void holds back stays where [restoreEntry]
     * keeps it. Returns the other half's id when it came back with it.
     */
    @Transaction
    suspend fun restoreEntryWithPair(id: Long): Long? {
        restoreEntry(id)
        val entry = getEntry(id)?.takeIf { !it.isDeleted } ?: return null
        val pair = entry.pairedEntryId?.let { getEntry(it) } ?: return null
        if (!pair.isDeleted || pair.partyId != entry.partyId || pair.pairedEntryId != entry.id) return null
        restoreEntry(pair.id)
        return pair.id.takeIf { getEntry(it)?.isDeleted == false }
    }

    /**
     * A delete taken back within its few seconds: exactly the rows it binned ([ids]), each with a BIN_RESTORED row, in one
     * transaction (R2a-17, BC-3112). A half of a pair binned earlier, on its own, stays where it was. Returns how many came back.
     */
    @Transaction
    suspend fun undoEntryDelete(ids: List<Long>, user: String? = Access.userName): Int {
        var back = 0
        for (id in ids) {
            if (getEntry(id)?.isDeleted != true) continue
            restoreEntry(id)
            if (getEntry(id)?.isDeleted != false) continue
            log(AuditAction.BIN_RESTORED, user, BinTable.ENTRIES, id)
            back++
        }
        return back
    }

    /** The other half [restoreEntryWithPair] would bring back with [id], for the bin's question: binned, same party. */
    @Transaction
    suspend fun binnedPairOf(id: Long): LedgerEntry? {
        val entry = getEntry(id) ?: return null
        val pair = entry.pairedEntryId?.let { getEntry(it) } ?: return null
        return pair.takeIf { it.isDeleted && it.partyId == entry.partyId && it.pairedEntryId == entry.id }
    }

    // ---------- Recycle Bin: listing ----------

    @Query("SELECT * FROM parties WHERE isDeleted = 1 ORDER BY deletedAt DESC")
    fun observeDeletedParties(): Flow<List<Party>>

    /**
     * Entries shown in the bin are only those deleted *on their own*.
     * Entries that were swept in alongside a deleted party are hidden here —
     * they reappear automatically when the party is restored. A deleted bill's
     * own "I owe them" stays out too (3 Nov 2026 audit, L07): restored alone it
     * brought the debt back with no bill behind it, and a bill has no restore.
     * So does the payment of a cheque whose clearing was taken back (R2a-04, BC-3103): brought back, and the cheque then
     * cleared for real, the same money stood twice. [takeBackClearing] writes its row in Who did what at the very moment it
     * bins the payment, and that moment is how both queries know it.
     */
    @Query(
        """
        SELECT t.* FROM transactions t
        JOIN parties p ON p.id = t.partyId
        WHERE t.isDeleted = 1 AND p.isDeleted = 0
        AND NOT EXISTS (SELECT 1 FROM sales s WHERE s.status = 'void' AND s.ledgerEntryId = t.id)
        AND NOT EXISTS (SELECT 1 FROM sale_payments sp JOIN sales s2 ON s2.id = sp.saleId WHERE s2.status = 'void' AND sp.ledgerEntryId = t.id)
        AND NOT EXISTS (SELECT 1 FROM sale_returns r WHERE r.status = 'void' AND (r.ledgerEntryId = t.id OR r.refundEntryId = t.id))
        AND NOT EXISTS (SELECT 1 FROM supplier_bills b WHERE b.isDeleted = 1 AND (b.ledgerEntryId = t.id OR b.ledgerEntryId = t.pairedEntryId))
        AND NOT (t.paymentMethod = 'cheque' AND EXISTS (SELECT 1 FROM audit_log a WHERE a.timestamp = t.deletedAt AND a.action = 'cheque_uncleared'))
        ORDER BY t.deletedAt DESC
        """
    )
    fun observeDeletedEntries(): Flow<List<LedgerEntry>>

    @Query("SELECT name FROM parties WHERE id = :id")
    suspend fun getPartyName(id: Long): String?

    /**
     * A party's name only while he is not in the Recycle Bin (BC-1270, 15 Dec 2026, batch F2): the figures that name a customer by his id
     * (the points cards) never name one the owner has binned, as every other customer figure asks his bin flag (BC-981). [getPartyName]
     * stays for the records that must name him whatever (the Audit screen).
     */
    @Query("SELECT name FROM parties WHERE id = :id AND isDeleted = 0")
    suspend fun livePartyName(id: Long): String?

    /**
     * What a binned party is worth, and how much of it there is.
     *
     * The bin lists a deleted customer by name alone, so the owner is asked to
     * restore or destroy a book without being told whether it holds nothing or
     * twenty thousand rupees. This answers that before the choice is made.
     *
     * isDeleted = 0 alone would be wrong: deleting a party sweeps its entries down with it, so that would report every binned customer as worth
     * zero. Every entry would be wrong too (BC-1273, 15 Dec 2026, batch F1): an entry deleted on its own BEFORE he was binned stays in the bin
     * when he is restored ([restoreEntriesOfParty] brings back only the entries with his deletedAt, and never a row a voided ticket or return
     * took back). Invented: 5,000.50 given, 1,000.00 got and a 250.00 given deleted earlier showed 4,250.50 and 3 entries, and the restored
     * account held 4,000.50 and 2. The figure is the one the owner restores or destroys on, so it reads exactly the entries a restore leaves on
     * his page: the live ones, and the ones of his deletedAt that the restore's own three guards let back (word for word: BinnedPartyWorthRuleTest).
     * Read by the phone's RecycleBinActivity and the computer's bin (Main.kt), the list and the delete-forever question alike.
     */
    @Query(
        """
        SELECT COALESCE(SUM(CASE WHEN transactions.isGiven = 1 THEN transactions.amount ELSE -transactions.amount END), 0)
        FROM transactions JOIN parties p ON p.id = transactions.partyId
        WHERE transactions.partyId = :partyId AND (transactions.isDeleted = 0 OR (transactions.deletedAt = p.deletedAt
        AND NOT EXISTS (SELECT 1 FROM sales s WHERE s.status = 'void' AND s.ledgerEntryId = transactions.id)
        AND NOT EXISTS (SELECT 1 FROM sale_payments sp JOIN sales s2 ON s2.id = sp.saleId WHERE s2.status = 'void' AND sp.ledgerEntryId = transactions.id)
        AND NOT EXISTS (SELECT 1 FROM sale_returns r WHERE r.status = 'void' AND (r.ledgerEntryId = transactions.id OR r.refundEntryId = transactions.id))))
        """
    )
    suspend fun binnedPartyBalance(partyId: Long): Double

    /**
     * [binnedPartyBalance] and [binnedPartyEntryCount] for every binned account in one read (BC-2504): the bin's list asked both for each
     * account, two reads a row. The same rows, word for word (BinnedPartyWorthRuleTest). An account with no entry is not returned.
     */
    @Query(
        """
        SELECT transactions.partyId AS partyId,
               SUM(CASE WHEN transactions.isGiven = 1 THEN transactions.amount ELSE -transactions.amount END) AS balance, COUNT(*) AS entryCount
        FROM parties p JOIN transactions ON p.id = transactions.partyId
        WHERE p.isDeleted = 1 AND (transactions.isDeleted = 0 OR (transactions.deletedAt = p.deletedAt
        AND NOT EXISTS (SELECT 1 FROM sales s WHERE s.status = 'void' AND s.ledgerEntryId = transactions.id)
        AND NOT EXISTS (SELECT 1 FROM sale_payments sp JOIN sales s2 ON s2.id = sp.saleId WHERE s2.status = 'void' AND sp.ledgerEntryId = transactions.id)
        AND NOT EXISTS (SELECT 1 FROM sale_returns r WHERE r.status = 'void' AND (r.ledgerEntryId = transactions.id OR r.refundEntryId = transactions.id))))
        GROUP BY transactions.partyId
        """
    )
    suspend fun binnedPartyFigures(): List<BinnedPartyFigures>

    /** How many entries [binnedPartyBalance] adds: the ones a restore puts back on his page (BC-1273). */
    @Query(
        """
        SELECT COUNT(*)
        FROM transactions JOIN parties p ON p.id = transactions.partyId
        WHERE transactions.partyId = :partyId AND (transactions.isDeleted = 0 OR (transactions.deletedAt = p.deletedAt
        AND NOT EXISTS (SELECT 1 FROM sales s WHERE s.status = 'void' AND s.ledgerEntryId = transactions.id)
        AND NOT EXISTS (SELECT 1 FROM sale_payments sp JOIN sales s2 ON s2.id = sp.saleId WHERE s2.status = 'void' AND sp.ledgerEntryId = transactions.id)
        AND NOT EXISTS (SELECT 1 FROM sale_returns r WHERE r.status = 'void' AND (r.ledgerEntryId = transactions.id OR r.refundEntryId = transactions.id))))
        """
    )
    suspend fun binnedPartyEntryCount(partyId: Long): Int

    // ---------- Recycle Bin: permanent purge ----------

    /*
     * Only entries binned on their own — their customer still in the book —
     * are purged here (22 Oct 2026, the review). A customer's entries swept
     * into the bin with him go when he goes (the cascade on partyId), never
     * before: a customer the purge keeps (his bills, cheques, plans or
     * counter tickets) lost every entry and kept his name, and came back
     * from the bin with nothing owed.
     */
    @Query(
        """
        DELETE FROM transactions WHERE isDeleted = 1 AND deletedAt < :cutoff AND partyId IN (SELECT id FROM parties WHERE isDeleted = 0)
        AND NOT EXISTS (SELECT 1 FROM sales s WHERE s.status = 'void' AND s.ledgerEntryId = transactions.id)
        AND NOT EXISTS (SELECT 1 FROM sale_payments sp JOIN sales s2 ON s2.id = sp.saleId WHERE s2.status = 'void' AND sp.ledgerEntryId = transactions.id)
        AND NOT EXISTS (SELECT 1 FROM sale_returns r WHERE r.status = 'void' AND (r.ledgerEntryId = transactions.id OR r.refundEntryId = transactions.id))
        AND NOT EXISTS (SELECT 1 FROM supplier_bills b WHERE b.isDeleted = 1 AND (b.ledgerEntryId = transactions.id OR b.ledgerEntryId = transactions.pairedEntryId))
        """
    )
    suspend fun purgeOldEntryRows(cutoff: Long)

    /*
     * The bin's 30-day purge. A voided ticket's or return's khata rows are
     * not the bin's to erase (23 Oct 2026, the review: "delete nothing,
     * reverse it" — emptying the bin wiped the khata side of every void), and
     * the highest RK- number is noted first, so an entry purged from the top
     * never gives its number out again ([keepEntryNumberHigh]).
     */
    @Transaction
    suspend fun purgeOldEntries(cutoff: Long) {
        keepEntryNumberHigh()
        purgeOldEntryRows(cutoff)
        clearDanglingPairs()
    }

    /**
     * A cash sale and its "I got" point at each other (pairedEntryId, not a foreign key). When one half is purged
     * for good — "only this one" was deleted and the bin emptied — the other must stop pointing at it (3 Nov 2026
     * audit, C1): a pointer into nothing made every backup of the book refuse to restore. Clears every such
     * pointer, so a book that already has one is mended by its next purge.
     */
    @Query("UPDATE transactions SET pairedEntryId = NULL WHERE pairedEntryId IS NOT NULL AND pairedEntryId NOT IN (SELECT id FROM transactions)")
    suspend fun clearDanglingPairs()

    /*
     * A party is never purged while it still has cheques, payment plans or
     * supplier bills (21 Oct 2026): those tables are deleted along with the
     * party (ON DELETE CASCADE), and binning a party bins only its entries, so
     * purging a supplier deleted his bills — and the stock they brought in —
     * with no word. Such a party stays in the bin until those are dealt with.
     */
    @Query(
        """
        DELETE FROM parties WHERE isDeleted = 1 AND deletedAt < :cutoff
        AND NOT EXISTS (SELECT 1 FROM cheques c WHERE c.partyId = parties.id)
        AND NOT EXISTS (SELECT 1 FROM payment_plans pp WHERE pp.partyId = parties.id)
        AND NOT EXISTS (SELECT 1 FROM supplier_bills sb WHERE sb.partyId = parties.id)
        AND NOT EXISTS (SELECT 1 FROM sales s WHERE s.partyId = parties.id)
        AND NOT EXISTS (SELECT 1 FROM sale_returns sr WHERE sr.partyId = parties.id)
        AND NOT EXISTS (SELECT 1 FROM purchase_orders po WHERE po.partyId = parties.id)
        """
    )
    suspend fun purgeOldPartyRows(cutoff: Long)

    /**
     * Loyalty points of a party no longer in the book (22 Dec 2026, B-07): points have no foreign key, so a customer
     * deleted for good left his behind, nobody's, and a backup of the book was refused for them. Run with every purge of
     * a party, in its transaction.
     */
    @Query("DELETE FROM loyalty WHERE partyId NOT IN (SELECT id FROM parties)")
    suspend fun purgeLostLoyalty()

    /** Binned parties older than [cutoff] that nothing holds, for good, and their points with them. */
    @Transaction
    suspend fun purgeOldParties(cutoff: Long) {
        purgeOldPartyRows(cutoff)
        purgeLostLoyalty()
    }

    /** Every entry binned on its own but a void's; a binned customer's go with him ([purgeOldEntries]). */
    @Query(
        """
        DELETE FROM transactions WHERE isDeleted = 1 AND partyId IN (SELECT id FROM parties WHERE isDeleted = 0)
        AND NOT EXISTS (SELECT 1 FROM sales s WHERE s.status = 'void' AND s.ledgerEntryId = transactions.id)
        AND NOT EXISTS (SELECT 1 FROM sale_payments sp JOIN sales s2 ON s2.id = sp.saleId WHERE s2.status = 'void' AND sp.ledgerEntryId = transactions.id)
        AND NOT EXISTS (SELECT 1 FROM sale_returns r WHERE r.status = 'void' AND (r.ledgerEntryId = transactions.id OR r.refundEntryId = transactions.id))
        AND NOT EXISTS (SELECT 1 FROM supplier_bills b WHERE b.isDeleted = 1 AND (b.ledgerEntryId = transactions.id OR b.ledgerEntryId = transactions.pairedEntryId))
        """
    )
    suspend fun purgeAllEntryRows()

    /** Empty bin: as [purgeOldEntries], every date. */
    @Transaction
    suspend fun purgeAllEntries() {
        keepEntryNumberHigh()
        purgeAllEntryRows()
        clearDanglingPairs()
    }

    /** Customers in the bin: after emptying it, the ones kept by their bills, cheques, plans or counter tickets. */
    @Query("SELECT COUNT(*) FROM parties WHERE isDeleted = 1")
    suspend fun binnedPartyCount(): Int

    @Query(
        """
        DELETE FROM parties WHERE isDeleted = 1
        AND NOT EXISTS (SELECT 1 FROM cheques c WHERE c.partyId = parties.id)
        AND NOT EXISTS (SELECT 1 FROM payment_plans pp WHERE pp.partyId = parties.id)
        AND NOT EXISTS (SELECT 1 FROM supplier_bills sb WHERE sb.partyId = parties.id)
        AND NOT EXISTS (SELECT 1 FROM sales s WHERE s.partyId = parties.id)
        AND NOT EXISTS (SELECT 1 FROM sale_returns sr WHERE sr.partyId = parties.id)
        AND NOT EXISTS (SELECT 1 FROM purchase_orders po WHERE po.partyId = parties.id)
        """
    )
    suspend fun purgeAllPartyRows()

    /** Empty bin: as [purgeOldParties], every date. */
    @Transaction
    suspend fun purgeAllParties() {
        purgeAllPartyRows()
        purgeLostLoyalty()
    }

    /**
     * Permanently remove ONE binned row, for the per-item Delete in the
     * Recycle Bin.
     *
     * Both are guarded with `isDeleted = 1` deliberately: this is a
     * hard delete with no undo, and the guard means a live row can never be
     * destroyed by it even if a stale id somehow reached here. A party
     * takes its transactions with it automatically — the transactions table
     * declares onDelete = CASCADE on partyId — so no orphaned entries are
     * left behind, and no second call is needed.
     *
     * Returns how many went: 0 when the customer is kept (his bills,
     * cheques, plans or counter tickets), so the screen says so rather
     * than "deleted forever" (22 Oct 2026, the review).
     */
    @Query(
        """
        DELETE FROM parties WHERE id = :id AND isDeleted = 1
        AND NOT EXISTS (SELECT 1 FROM cheques c WHERE c.partyId = parties.id)
        AND NOT EXISTS (SELECT 1 FROM payment_plans pp WHERE pp.partyId = parties.id)
        AND NOT EXISTS (SELECT 1 FROM supplier_bills sb WHERE sb.partyId = parties.id)
        AND NOT EXISTS (SELECT 1 FROM sales s WHERE s.partyId = parties.id)
        AND NOT EXISTS (SELECT 1 FROM sale_returns sr WHERE sr.partyId = parties.id)
        AND NOT EXISTS (SELECT 1 FROM purchase_orders po WHERE po.partyId = parties.id)
        """
    )
    suspend fun purgePartyRow(id: Long): Int

    /** [purgePartyRow] and, when he went, his points with him. */
    @Transaction
    suspend fun purgeParty(id: Long): Int {
        val gone = purgePartyRow(id)
        if (gone > 0) purgeLostLoyalty()
        return gone
    }

    @Query("DELETE FROM transactions WHERE id = :id AND isDeleted = 1")
    suspend fun purgeEntryRow(id: Long)

    /** One binned entry deleted for good from the bin; its number, if the highest, is not given out again. */
    @Transaction
    suspend fun purgeEntry(id: Long) {
        keepEntryNumberHigh()
        purgeEntryRow(id)
        clearDanglingPairs()
    }

    // ---------- Recycle Bin: cashbook, cheques, supplier bills, documents, schemes (8 Nov 2026) ----------
    //
    // These five were binned (isDeleted) by their own screens and then nowhere to be seen: no way back, and nothing
    // that ever sent them off. The bin lists them now, each restored by undoing exactly what its delete did.

    /**
     * Cashbook lines the owner deleted. A line a voided ticket or return took back is not offered (restoring it would
     * count the money a second time while its ticket reads void), nor one a ticket wrote.
     */
    @Query(
        """
        SELECT c.* FROM cashbook c WHERE c.isDeleted = 1 AND c.saleId IS NULL
        AND NOT EXISTS (SELECT 1 FROM sale_payments sp JOIN sales s ON s.id = sp.saleId WHERE sp.cashEntryId = c.id AND s.status = 'void')
        AND NOT EXISTS (SELECT 1 FROM sale_returns r WHERE r.refundCashId = c.id AND r.status = 'void')
        ORDER BY c.deletedAt DESC
        """
    )
    fun observeDeletedCash(): Flow<List<CashEntry>>

    /** One cashbook line back from the bin, by the same rules as the listing; rows changed. */
    @Query(
        """
        UPDATE cashbook SET isDeleted = 0, deletedAt = NULL WHERE id = :id AND isDeleted = 1 AND saleId IS NULL
        AND NOT EXISTS (SELECT 1 FROM sale_payments sp JOIN sales s ON s.id = sp.saleId WHERE sp.cashEntryId = cashbook.id AND s.status = 'void')
        AND NOT EXISTS (SELECT 1 FROM sale_returns r WHERE r.refundCashId = cashbook.id AND r.status = 'void')
        """
    )
    suspend fun restoreCashRow(id: Long): Int

    /** One binned cashbook line deleted for good (its picture goes with it, by the bin's photo rule). */
    @Query("DELETE FROM cashbook WHERE id = :id AND isDeleted = 1 AND saleId IS NULL")
    suspend fun purgeCashRow(id: Long): Int

    /** Cheques of customers and suppliers still in the book (a binned party's come back with him, never shown apart). */
    @Query(
        """
        SELECT c.* FROM cheques c JOIN parties p ON p.id = c.partyId
        WHERE c.isDeleted = 1 AND p.isDeleted = 0 ORDER BY c.deletedAt DESC
        """
    )
    fun observeDeletedCheques(): Flow<List<Cheque>>

    /**
     * A cheque back from the bin with the status it had. A cheque that was cleared posted its payment to the khata:
     * it returns only while that payment still stands, else the cheque would read cleared with no money behind it.
     * False (nothing changed) when it is gone, not binned, or in that state.
     */
    @Transaction
    suspend fun restoreCheque(id: Long): Boolean {
        val cheque = getCheque(id)?.takeIf { it.isDeleted } ?: return false
        if (cheque.status == ChequeStatus.CLEARED) {
            val payment = cheque.ledgerEntryId?.let { getEntry(it) }
            if (payment == null || payment.isDeleted) return false
        }
        updateCheque(cheque.copy(isDeleted = false, deletedAt = null))
        return true
    }

    @Query("DELETE FROM cheques WHERE id = :id AND isDeleted = 1")
    suspend fun purgeChequeRow(id: Long): Int

    /** Supplier bills of suppliers still in the book, newest binned first. */
    @Query(
        """
        SELECT b.* FROM supplier_bills b JOIN parties p ON p.id = b.partyId
        WHERE b.isDeleted = 1 AND p.isDeleted = 0 ORDER BY b.deletedAt DESC
        """
    )
    fun observeDeletedBills(): Flow<List<SupplierBill>>

    @Query("UPDATE supplier_bills SET isDeleted = 0, deletedAt = NULL WHERE id = :id AND isDeleted = 1")
    suspend fun restoreBillRow(id: Long): Int

    /**
     * A supplier bill back from the bin, undoing [deleteSupplierBill]: the bill, then its own "I owe them" entry and
     * the payment binned with it (a bank or wallet bill), so the supplier's balance and the stock it brought in
     * return together. A credit bill whose entry is gone for good is not restored (a bill without its debt would
     * silently lower what the shop owes). False when nothing changed.
     */
    @Transaction
    suspend fun restoreSupplierBill(id: Long): Boolean {
        val bill = getBill(id)?.takeIf { it.isDeleted } ?: return false
        val entryId = bill.ledgerEntryId
        if (entryId != null && getEntry(entryId) == null) return false
        if (restoreBillRow(id) != 1) return false
        if (entryId != null) {
            val entry = getEntry(entryId)
            val pair = entry?.pairedEntryId?.let { getEntry(it) }?.takeIf { it.isDeleted && it.pairedEntryId == entryId }
            // The bill is live again, so restoreEntry's "its bill is binned" guard no longer holds it back.
            restoreEntry(entryId)
            if (pair != null && getEntry(entryId)?.isDeleted == false) restoreEntry(pair.id)
        }
        return true
    }

    /**
     * A binned bill deleted for good, with the debt entry and payment [deleteSupplierBill] binned beside it (still
     * binned: a live one is never touched). Its goods lines go with it (cascade), and the sales made from its batches
     * stop naming them ([clearLostPointers], B-01). The RK- number is not given out again.
     */
    @Transaction
    suspend fun purgeSupplierBill(id: Long) {
        purgeBillWithEntries(id)
        clearLostPointers()
    }

    /** [purgeSupplierBill] without the clearing after it, for a sweep of many bills that clears once at its end. */
    @Transaction
    suspend fun purgeBillWithEntries(id: Long) {
        val bill = getBill(id)?.takeIf { it.isDeleted } ?: return
        val entryId = bill.ledgerEntryId
        val entry = entryId?.let { getEntry(it) }
        val pairId = entry?.pairedEntryId?.takeIf { pid -> getEntry(pid)?.pairedEntryId == entryId }
        keepEntryNumberHigh()
        purgeBillRow(id)
        if (entryId != null) purgeEntryRow(entryId)
        if (pairId != null) purgeEntryRow(pairId)
        clearDanglingPairs()
    }

    @Query("DELETE FROM supplier_bills WHERE id = :id AND isDeleted = 1")
    suspend fun purgeBillRow(id: Long): Int

    // The batch numbers that lead nowhere, one table each: [PointerMend.SQL]'s own words (a test holds the two equal).
    @Query("UPDATE transactions SET billItemId = NULL WHERE billItemId IS NOT NULL AND billItemId NOT IN (SELECT id FROM bill_items)")
    suspend fun clearLostEntryBatches(): Int

    @Query("UPDATE entry_items SET billItemId = NULL WHERE billItemId IS NOT NULL AND billItemId NOT IN (SELECT id FROM bill_items)")
    suspend fun clearLostLineBatches(): Int

    @Query("UPDATE sale_items SET billItemId = NULL WHERE billItemId IS NOT NULL AND billItemId NOT IN (SELECT id FROM bill_items)")
    suspend fun clearLostSaleBatches(): Int

    @Query("UPDATE sale_return_items SET billItemId = NULL WHERE billItemId IS NOT NULL AND billItemId NOT IN (SELECT id FROM bill_items)")
    suspend fun clearLostReturnBatches(): Int

    @Query("UPDATE stock_adjustments SET billItemId = NULL WHERE billItemId IS NOT NULL AND billItemId NOT IN (SELECT id FROM bill_items)")
    suspend fun clearLostAdjustmentBatches(): Int

    /**
     * Every batch number that leads to a bill line no longer in the book, cleared (B-01, H6-01, 22 Dec 2026, [PointerMend]).
     * The rows, their goods and their money stay as they are. Returns how many were cleared; 0 on a sound book.
     */
    @Transaction
    suspend fun clearLostPointers(): Int =
        clearLostEntryBatches() + clearLostLineBatches() + clearLostSaleBatches() + clearLostReturnBatches() + clearLostAdjustmentBatches()

    /** Binned bills ([cutoff] on or before their binning day, or every one) whose supplier is still in the book. */
    @Query(
        """
        SELECT b.id FROM supplier_bills b JOIN parties p ON p.id = b.partyId
        WHERE b.isDeleted = 1 AND p.isDeleted = 0 AND (:everything = 1 OR b.deletedAt < :cutoff)
        """
    )
    suspend fun binnedBillIds(cutoff: Long, everything: Boolean): List<Long>

    /** Documents (quotations, orders, challans, invoices) the owner deleted. */
    @Query("SELECT * FROM invoices WHERE isDeleted = 1 ORDER BY deletedAt DESC")
    fun observeDeletedInvoices(): Flow<List<Invoice>>

    @Query("UPDATE invoices SET isDeleted = 0, deletedAt = NULL WHERE id = :id AND isDeleted = 1")
    suspend fun restoreInvoiceRow(id: Long): Int

    /**
     * A document back from the bin with the status it had (a delete is allowed only from OPEN or ACCEPTED and changes
     * none). If it was made from another document, that one goes back to CONVERTED, as it was before
     * [deleteDocument] reopened it, unless it has moved on meanwhile (anything but OPEN is left as it is).
     */
    @Transaction
    suspend fun restoreDocument(id: Long): Boolean {
        val doc = getInvoice(id)?.takeIf { it.isDeleted } ?: return false
        if (restoreInvoiceRow(id) != 1) return false
        doc.sourceDocId?.let { src ->
            val source = getInvoice(src)
            if (source != null && !source.isDeleted && source.status == DocStatus.OPEN) setDocStatus(src, DocStatus.CONVERTED, DocStatus.OPEN)
        }
        return true
    }

    @Query("DELETE FROM invoices WHERE id = :id AND isDeleted = 1")
    suspend fun purgeInvoiceRow(id: Long): Int

    /** Documents made from [id] and tickets that point at it stop pointing at a document that is gone. */
    @Query("UPDATE invoices SET sourceDocId = NULL WHERE sourceDocId = :id")
    suspend fun clearDocSource(id: Long)

    @Query("UPDATE sales SET invoiceId = NULL WHERE invoiceId = :id")
    suspend fun clearSaleInvoice(id: Long)

    /** A binned document deleted for good (its lines cascade); false when it is not binned. */
    @Transaction
    suspend fun purgeDocument(id: Long): Boolean {
        getInvoice(id)?.takeIf { it.isDeleted } ?: return false
        clearDocSource(id)
        clearSaleInvoice(id)
        return purgeInvoiceRow(id) == 1
    }

    @Query("SELECT id FROM invoices WHERE isDeleted = 1 AND (:everything = 1 OR deletedAt < :cutoff)")
    suspend fun binnedDocIds(cutoff: Long, everything: Boolean): List<Long>

    /** Schemes the owner deleted. A scheme keeps no deletion day (no column), so these are listed undated and never age out. */
    @Query("SELECT * FROM schemes WHERE isDeleted = 1 ORDER BY id DESC")
    fun observeDeletedSchemes(): Flow<List<Scheme>>

    @Query("UPDATE schemes SET isDeleted = 0 WHERE id = :id AND isDeleted = 1")
    suspend fun restoreScheme(id: Long): Int

    @Query("DELETE FROM schemes WHERE id = :id AND isDeleted = 1")
    suspend fun purgeScheme(id: Long): Int

    // The sweeps below run on the bin's screen only: the 30-day one (cutoff) and Empty bin (everything).

    @Query(
        """
        DELETE FROM cashbook WHERE isDeleted = 1 AND saleId IS NULL AND (:everything = 1 OR deletedAt < :cutoff)
        AND NOT EXISTS (SELECT 1 FROM sale_payments sp JOIN sales s ON s.id = sp.saleId WHERE sp.cashEntryId = cashbook.id AND s.status = 'void')
        AND NOT EXISTS (SELECT 1 FROM sale_returns r WHERE r.refundCashId = cashbook.id AND r.status = 'void')
        """
    )
    suspend fun purgeBinnedCash(cutoff: Long, everything: Boolean)

    @Query(
        """
        DELETE FROM cheques WHERE isDeleted = 1 AND partyId IN (SELECT id FROM parties WHERE isDeleted = 0)
        AND (:everything = 1 OR deletedAt < :cutoff)
        """
    )
    suspend fun purgeBinnedCheques(cutoff: Long, everything: Boolean)

    @Query("DELETE FROM schemes WHERE isDeleted = 1")
    suspend fun purgeBinnedSchemes()

    /**
     * Cashbook lines, cheques, bills and documents binned before [cutoff] go for good; with [everything] (Empty bin),
     * every one of them and the schemes too. Run before the entries' and customers' sweeps: a bill takes the entries
     * it owned with it. Callers wrap this in `BillPhoto.purgingOrphans` so a bill's, cash line's or cheque's picture goes
     * with its last row.
     */
    @Transaction
    suspend fun purgeBinKinds(cutoff: Long, everything: Boolean) {
        purgeBinnedCash(cutoff, everything)
        purgeBinnedCheques(cutoff, everything)
        val bills = binnedBillIds(cutoff, everything)
        for (id in bills) purgeBillWithEntries(id)
        if (bills.isNotEmpty()) clearLostPointers()
        for (id in binnedDocIds(cutoff, everything)) purgeDocument(id)
        if (everything) purgeBinnedSchemes()
    }

    // ---------- Recycle Bin: what a person does there, written down in the same transaction ----------
    //
    // One rule for both platforms (17 Nov 2026, BC-222): the phone wrote BIN_RESTORED / BIN_PURGED / BIN_EMPTIED
    // from its screen, the computer's Cashbook-and-more tab did too, and the computer's Khata tab (customers and
    // entries) and its Empty bin wrote nothing. The bin's own 30-day sweep ([purgeBinKinds], [purgeOldEntries],
    // [purgeOldParties]) is the app's, not a person's, and stays unwritten. [table] is the row's table as the audit
    // row names it: parties, transactions, cashbook, cheques, supplier_bills, invoices, schemes.

    /**
     * One binned row back, by the undo of its own kind (a customer with the entries binned with him, an entry with
     * the binned other half of its cash sale). True, and a BIN_RESTORED row with [user], only when it really came
     * back; false (nothing written) when it was gone, not binned, or held back by its kind's rule.
     */
    @Transaction
    suspend fun restoreFromBin(table: String, id: Long, deletedAt: Long? = null, user: String? = Access.userName): Boolean {
        val done = when (table) {
            BinTable.PARTIES -> {
                if (getParty(id)?.isDeleted != true) false
                else { restorePartyWithEntries(id, deletedAt); getParty(id)?.isDeleted == false }
            }
            BinTable.ENTRIES -> {
                if (getEntry(id)?.isDeleted != true) false
                else { restoreEntryWithPair(id); getEntry(id)?.isDeleted == false }
            }
            BinTable.CASH -> restoreCashRow(id) == 1
            BinTable.CHEQUES -> restoreCheque(id)
            BinTable.BILLS -> restoreSupplierBill(id)
            BinTable.DOCUMENTS -> restoreDocument(id)
            BinTable.SCHEMES -> restoreScheme(id) == 1
            else -> false
        }
        if (done) log(AuditAction.BIN_RESTORED, user, table, id)
        return done
    }

    /**
     * One binned row deleted for good. True, and a BIN_PURGED row with [user], only when it went: a customer the bin
     * keeps (his bills, cheques, plans or counter tickets) is false, and so is a row already gone. A customer's and an
     * entry's RK- numbers are not given out again.
     */
    @Transaction
    suspend fun purgeFromBin(table: String, id: Long, user: String? = Access.userName): Boolean {
        val gone = when (table) {
            BinTable.PARTIES -> { keepEntryNumberHigh(); purgeParty(id) > 0 }
            BinTable.ENTRIES -> {
                val binned = getEntry(id)?.isDeleted == true
                purgeEntry(id)
                binned && getEntry(id) == null
            }
            BinTable.CASH -> purgeCashRow(id) == 1
            BinTable.CHEQUES -> purgeChequeRow(id) == 1
            BinTable.BILLS -> {
                val binned = getBill(id)?.isDeleted == true
                purgeSupplierBill(id)
                binned && getBill(id) == null
            }
            BinTable.DOCUMENTS -> purgeDocument(id)
            BinTable.SCHEMES -> purgeScheme(id) == 1
            else -> false
        }
        if (gone) log(AuditAction.BIN_PURGED, user, table, id)
        return gone
    }

    /**
     * Empty bin, the same on both platforms: the cashbook lines, cheques, bills, documents and schemes first (a bill
     * takes the entries it owned), then the entries binned on their own, then the customers (a binned customer's
     * entries go with him). One BIN_EMPTIED row with [user]. Returns how many customers the bin keeps.
     */
    @Transaction
    suspend fun emptyBin(user: String? = Access.userName): Int {
        purgeBinKinds(0L, true)
        purgeAllEntries()
        purgeAllParties()
        log(AuditAction.BIN_EMPTIED, user)
        return binnedPartyCount()
    }

    // ---------- Totals ----------

    /**
     * One-shot version of the totals above, for the business-delete
     * confirmation dialog: it opens a scratch connection to a business
     * that is NOT the active one (see [Businesses.summaryOf]), asks this
     * single question, and closes again — a Flow that stays open has no
     * one left to collect it once that connection closes.
     */
    @Query(
        """
        SELECT
            (SELECT COUNT(*) FROM parties WHERE isDeleted = 0) AS partyCount,
            COALESCE((
                SELECT SUM(CASE WHEN t.isGiven = 1 THEN t.amount ELSE -t.amount END)
                FROM transactions t
                JOIN parties p ON p.id = t.partyId
                WHERE t.isDeleted = 0 AND p.isDeleted = 0
            ), 0) AS netBalance
        """
    )
    suspend fun deleteSummary(): BusinessDeleteSummary

    // ---------- Zakat inputs ----------

    /**
     * Every customer's ledger, split the three ways Zakat cares about.
     *
     * Per customer, deliberately. Summed across the whole book first, a total
     * cannot tell money owed TO the shop from money the shop OWES: five
     * hundred from one customer against three hundred owed to another came
     * back as two hundred receivable and nothing payable, which is not what
     * the book says and not how Zakat treats them. The splitting is arithmetic
     * and belongs where it can be tested, so this hands back the rows and
     * Zakat.fromParties does the rest.
     */
    @Query(
        """
        SELECT t.partyId AS partyId,
               COALESCE(SUM(CASE WHEN t.isQarzeHasna = 0 AND t.recovery = 0
                    THEN (CASE WHEN t.isGiven = 1 THEN t.amount ELSE -t.amount END)
                    ELSE 0 END), 0) AS certain,
               COALESCE(SUM(CASE WHEN t.isQarzeHasna = 0 AND t.recovery = 1
                    THEN (CASE WHEN t.isGiven = 1 THEN t.amount ELSE -t.amount END)
                    ELSE 0 END), 0) AS doubtful,
               COALESCE(SUM(CASE WHEN t.isQarzeHasna = 1
                    THEN (CASE WHEN t.isGiven = 1 THEN t.amount ELSE -t.amount END)
                    ELSE 0 END), 0) AS qarz
        FROM transactions t
        JOIN parties p ON p.id = t.partyId
        WHERE t.isDeleted = 0 AND p.isDeleted = 0
        GROUP BY t.partyId
        """
    )
    fun observeZakatBalancesByParty(): Flow<List<PartyZakatBalance>>

    // ---------- Contact import ----------

    /**
     * An entry already written today for the same customer, the same amount and
     * the same direction — the shape of a double-tap.
     *
     * Within [halfCoin] rather than `=`, for the same reason every other zero
     * test in the app uses half the smallest coin: two Doubles that came from the same
     * typed figure are equal, but two that came from a calculation may not be,
     * and a guard that misses is worse than none.
     *
     * Newest first: if the owner is about to write a third, the one worth
     * showing him is the one he wrote minutes ago, not this morning's.
     */
    @Query(
        "SELECT * FROM transactions WHERE partyId = :partyId AND isDeleted = 0 " +
            "AND isGiven = :isGiven AND ABS(amount - :amount) < :halfCoin " +
            "AND timestamp BETWEEN :dayStart AND :dayEnd " +
            "ORDER BY timestamp DESC LIMIT 1"
    )
    suspend fun sameDayTwin(
        partyId: Long,
        amount: Double,
        isGiven: Boolean,
        dayStart: Long,
        dayEnd: Long,
        halfCoin: Double = Money.halfCoin
    ): LedgerEntry?

    /**
     * The newest live entry already carrying this payment reference, and whose it is (7 Nov 2026, the payment
     * voice's review, P3): a notice for a payment already in the book says so instead of opening a second form.
     * Trimmed and without case, as the owner may have typed it; from [since] on, so the walk is the newest stretch
     * of the (isDeleted, timestamp) index, never the whole book.
     */
    @Query(
        "SELECT t.timestamp AS timestamp, p.name AS partyName, t.amount AS amount FROM transactions t " +
            "LEFT JOIN parties p ON p.id = t.partyId " +
            "WHERE t.isDeleted = 0 AND t.timestamp >= :since AND t.paymentRef IS NOT NULL " +
            "AND LOWER(TRIM(t.paymentRef)) = LOWER(TRIM(:ref)) " +
            "ORDER BY t.timestamp DESC LIMIT 1"
    )
    suspend fun entryWithPaymentRef(ref: String, since: Long): PaymentRefUse?

    /** The same in the cashbook, which names nobody: with its amount (23 Dec 2026, BC-3210), for another amount is another payment. */
    @Query(
        "SELECT timestamp AS timestamp, NULL AS partyName, amount AS amount FROM cashbook WHERE isDeleted = 0 AND timestamp >= :since AND paymentRef IS NOT NULL " +
            "AND LOWER(TRIM(paymentRef)) = LOWER(TRIM(:ref)) ORDER BY timestamp DESC LIMIT 1"
    )
    suspend fun cashWithPaymentRef(ref: String, since: Long): PaymentRefUse?

    /** Phone numbers already on the books, so a contact is never added twice. */
    @Query("SELECT phone FROM parties WHERE isDeleted = 0 AND phone IS NOT NULL")
    suspend fun existingPhones(): List<String>

    /**
     * Phone numbers of parties sitting in the Recycle Bin.
     *
     * Kept apart from [existingPhones] rather than folded into it: these are
     * neither absent nor present. Importing one would create a second, empty
     * party beside the binned original, and restoring the bin later would
     * leave the same person on the books twice. The import screen shows them
     * as binned instead, so the owner restores rather than duplicates.
     */
    @Query("SELECT phone FROM parties WHERE isDeleted = 1 AND phone IS NOT NULL")
    suspend fun binnedPhones(): List<String>

    @Insert
    suspend fun insertParties(parties: List<Party>): List<Long>

    // ---------- Cheques ----------

    @Insert
    suspend fun insertCheque(cheque: Cheque): Long

    /** A cheque typed in, with its CHEQUE_ADDED row (22 Dec 2026, RK-036): a new cheque left no name in Who did what. */
    @Transaction
    suspend fun insertChequeAudited(cheque: Cheque): Long {
        requireBookAmount(cheque.amount)
        val amount = Money.round(cheque.amount)
        val id = insertCheque(cheque.copy(amount = amount))
        log(AuditAction.CHEQUE_ADDED, Access.userName, "cheques", id, auditAmount(amount))
        return id
    }

    @Update
    suspend fun updateCheque(cheque: Cheque)

    @Query("SELECT * FROM cheques WHERE id = :id")
    suspend fun getCheque(id: Long): Cheque?

    /**
     * All live cheques, soonest due first — because the one about to mature
     * is the one that needs attention today.
     */
    @Query(
        """
        SELECT c.id, c.partyId, p.name AS partyName, p.phone AS partyPhone,
               c.amount, c.isReceived, c.chequeNumber, c.bankName,
               c.dueDate, c.status, c.note, c.photoPath
        FROM cheques c
        JOIN parties p ON p.id = c.partyId
        WHERE c.isDeleted = 0 AND p.isDeleted = 0
        ORDER BY
            CASE WHEN c.status = 0 THEN 0 ELSE 1 END,
            c.dueDate ASC
        """
    )
    fun observeCheques(): Flow<List<ChequeWithParty>>

    /**
     * Every entry across every customer within one date window, oldest
     * first — the source data for the whole-ledger PDF report. A cross-party
     * counterpart to [entriesInRange]-shaped per-party queries elsewhere in
     * this file, which none of them cover: every other entry query here is
     * scoped to one partyId.
     */
    @Query(
        """
        SELECT t.id, t.partyId, p.name AS partyName, t.amount, t.isGiven,
               t.note, t.entryNumber, t.timestamp, p.isCustomer, t.paymentMethod, t.entryKind
        FROM transactions t
        JOIN parties p ON p.id = t.partyId
        WHERE t.isDeleted = 0 AND p.isDeleted = 0
          AND t.timestamp BETWEEN :from AND :to
        ORDER BY t.timestamp ASC
        """
    )
    suspend fun entriesInRange(from: Long, to: Long): List<EntryWithParty>

    /**
     * The same window as [entriesInRange], newest first, at most [limit] rows (17 Nov 2026, L026): the phone's Khata
     * Report reads a page that grows as the owner scrolls ([ListWindow]); "All" read every entry of the book at once.
     */
    @Query(
        """
        SELECT t.id, t.partyId, p.name AS partyName, t.amount, t.isGiven,
               t.note, t.entryNumber, t.timestamp, p.isCustomer, t.paymentMethod, t.entryKind
        FROM transactions t
        JOIN parties p ON p.id = t.partyId
        WHERE t.isDeleted = 0 AND p.isDeleted = 0
          AND t.timestamp BETWEEN :from AND :to
        ORDER BY t.timestamp DESC, t.id DESC
        LIMIT :limit
        """
    )
    suspend fun entriesInRangeNewest(from: Long, to: Long, limit: Int): List<EntryWithParty>

    /** [entriesInRange]'s window summed by the book: entries, parties, gave and got (17 Nov 2026, L026). */
    @Query(
        """
        SELECT COUNT(*) AS entryCount,
               COUNT(DISTINCT t.partyId) AS partyCount,
               COALESCE(SUM(CASE WHEN t.isGiven = 1 THEN t.amount ELSE 0 END), 0) AS gaveTotal,
               COALESCE(SUM(CASE WHEN t.isGiven = 0 THEN t.amount ELSE 0 END), 0) AS gotTotal
        FROM transactions t
        JOIN parties p ON p.id = t.partyId
        WHERE t.isDeleted = 0 AND p.isDeleted = 0
          AND t.timestamp BETWEEN :from AND :to
        """
    )
    suspend fun entriesInRangeTotals(from: Long, to: Long): RangeTotals

    /** Who [entriesInRange]'s window holds, customers and suppliers told apart (22 Dec 2026, RK-133). */
    @Query(
        """
        SELECT COUNT(DISTINCT CASE WHEN p.isCustomer = 1 THEN t.partyId END) AS customers,
               COUNT(DISTINCT CASE WHEN p.isCustomer = 0 THEN t.partyId END) AS suppliers
        FROM transactions t
        JOIN parties p ON p.id = t.partyId
        WHERE t.isDeleted = 0 AND p.isDeleted = 0
          AND t.timestamp BETWEEN :from AND :to
        """
    )
    suspend fun peopleInReport(from: Long, to: Long): PeopleCount

    // ---------- The day book (3 Nov 2026): one day's money, row by row (DayBook) ----------

    /** A day's khata entries, `from <= t < to`, with their party and how the money moved. */
    @Query(
        """
        SELECT t.id, p.name AS partyName, p.isCustomer, t.amount, t.isGiven, t.note, t.entryNumber, t.timestamp,
               t.paymentMethod, t.isQarzeHasna, t.entryKind
        FROM transactions t
        JOIN parties p ON p.id = t.partyId
        WHERE t.isDeleted = 0 AND p.isDeleted = 0
          AND t.timestamp >= :from AND t.timestamp < :to
        ORDER BY t.timestamp ASC, t.id ASC
        """
    )
    suspend fun dayBookEntries(from: Long, to: Long): List<DayBookEntry>

    /** A day's cashbook rows, `from <= t < to`, oldest first. */
    @Query("SELECT * FROM cashbook WHERE isDeleted = 0 AND timestamp >= :from AND timestamp < :to ORDER BY timestamp ASC, id ASC")
    suspend fun cashbookRowsBetween(from: Long, to: Long): List<CashEntry>

    /**
     * Bills paid in cash on delivery with no khata entry of their own (the drawer's rule, [billsAndStaffCashBetween]). A binned
     * supplier's are not (BC-1141, 15 Dec 2026: binning him never bins his bills; the drawer reads the same clause).
     */
    @Query(
        """
        SELECT b.id, b.billNumber, b.totalAmount, b.createdAt, p.name AS partyName
        FROM supplier_bills b
        JOIN parties p ON p.id = b.partyId
        WHERE b.isDeleted = 0 AND b.isPaidInFull = 1 AND b.ledgerEntryId IS NULL
          AND (b.partyId IS NULL OR b.partyId NOT IN (SELECT id FROM parties WHERE isDeleted = 1))
          AND b.createdAt >= :from AND b.createdAt < :to
        ORDER BY b.createdAt ASC
        """
    )
    suspend fun cashBillsBetween(from: Long, to: Long): List<DayBookBill>

    /** Staff paid in a day (advances and salaries), with the person's name. */
    @Query(
        """
        SELECT sp.id, s.name AS staffName, sp.amount, sp.kind, sp.timestamp, sp.note
        FROM staff_payments sp
        JOIN staff s ON s.id = sp.staffId
        WHERE sp.isDeleted = 0 AND sp.timestamp >= :from AND sp.timestamp < :to
        ORDER BY sp.timestamp ASC
        """
    )
    suspend fun staffPaymentsBetween(from: Long, to: Long): List<DayBookStaffPay>

    /**
     * Each regular customer's buying (3 Nov 2026, [Lapsed]): the days he bought on (a khata "I gave", not
     * Qarz-e-Hasna; each day once), the first and the last, and how much. Read off the per-party index. The days are
     * the shop's own ([zoneOffset], 22 Dec 2026, H3-12): in UTC a visit before 5 in the morning fell on the day before.
     */
    @Query(
        """
        SELECT t.partyId AS partyId, p.name AS name, p.phone AS phone,
               COUNT(DISTINCT (t.timestamp + :zoneOffset) / 86400000) AS days,
               MIN(t.timestamp) AS firstAt, MAX(t.timestamp) AS lastAt, SUM(t.amount) AS total
        FROM transactions t
        JOIN parties p ON p.id = t.partyId
        WHERE t.isDeleted = 0 AND t.isGiven = 1 AND t.isQarzeHasna = 0 AND t.entryKind IN ('NORMAL', 'SOLD') AND p.isDeleted = 0 AND p.isCustomer = 1
        GROUP BY t.partyId
        HAVING COUNT(DISTINCT (t.timestamp + :zoneOffset) / 86400000) >= 3
        """
    )
    suspend fun buyingHabits(zoneOffset: Long = java.util.TimeZone.getDefault().getOffset(System.currentTimeMillis()).toLong()): List<BuyingHabit>

    /**
     * The book's last [limit] entries, newest first, with their party's name — the computer's Home
     * "Recent dealings" (25 Oct 2026, the owner's mockup): never bare on a quiet morning.
     */
    @Query(
        """
        SELECT t.id, t.partyId, p.name AS partyName, t.amount, t.isGiven,
               t.note, t.entryNumber, t.timestamp, p.isCustomer, t.paymentMethod, t.entryKind
        FROM transactions t
        JOIN parties p ON p.id = t.partyId
        WHERE t.isDeleted = 0 AND p.isDeleted = 0
        ORDER BY t.timestamp DESC, t.id DESC
        LIMIT :limit
        """
    )
    suspend fun recentEntries(limit: Int): List<EntryWithParty>

    /** Pending cheques already at or past their date — these are the urgent ones. */
    @Query(
        """
        SELECT COUNT(*) FROM cheques c
        JOIN parties p ON p.id = c.partyId
        WHERE c.isDeleted = 0 AND p.isDeleted = 0
          AND c.status = 0
          AND c.dueDate <= :now
        """
    )
    fun observeDueChequeCount(now: Long): Flow<Int>

    /**
     * [observeDueChequeCount] told apart (22 Dec 2026, RK-132): the ones received, to be banked, and the shop's own, which
     * will be cashed from its account.
     */
    @Query(
        """
        SELECT COALESCE(SUM(CASE WHEN c.isReceived = 1 THEN 1 ELSE 0 END), 0) AS received,
               COALESCE(SUM(CASE WHEN c.isReceived = 1 THEN 0 ELSE 1 END), 0) AS issued
        FROM cheques c
        JOIN parties p ON p.id = c.partyId
        WHERE c.isDeleted = 0 AND p.isDeleted = 0
          AND c.status = 0
          AND c.dueDate <= :now
        """
    )
    fun observeDueCheques(now: Long): Flow<DueCheques>

    @Query("UPDATE cheques SET isDeleted = 1, deletedAt = :now WHERE id = :id")
    suspend fun softDeleteCheque(id: Long, now: Long = System.currentTimeMillis())

    /** The delete and its Who did what row in one (23 Dec 2026, BC-3156): the cheque never goes without a name. */
    @Transaction
    suspend fun deleteChequeAudited(id: Long, user: String? = Access.userName) {
        softDeleteCheque(id)
        log(AuditAction.CHEQUE_DELETED, user, "cheques", id)
    }

    /**
     * A pending cheque becomes money: the payment posted to the party's
     * ledger (numbered RK-, as every entry) and the cheque marked cleared
     * with that entry's id, in ONE transaction — a crash between the two can
     * never leave a payment without its cheque cleared, or the reverse.
     * A cheque received is an "I got" (it lowers what they owe); one issued
     * is an "I gave". Returns the new entry's id, or null when the cheque is
     * gone or no longer pending (a second click posts nothing).
     *
     * Who cleared it is written in Who did what in the same transaction, and the
     * payment carries the name ([user], the signed-in one) as a hand entry does
     * (17 Nov 2026, BC-220: a cleared cheque posted money with no trace of who).
     */
    @Transaction
    suspend fun clearCheque(chequeId: Long, note: String, now: Long = System.currentTimeMillis(), user: String? = Access.userName): Long? {
        val cheque = getCheque(chequeId) ?: return null
        if (cheque.isDeleted || cheque.status != ChequeStatus.PENDING) return null
        val entryId = insertEntryNumbered(
            LedgerEntry(
                partyId = cheque.partyId,
                amount = cheque.amount,
                isGiven = !cheque.isReceived,
                note = note,
                entryNumber = "",
                timestamp = now,
                // Marked as a cheque, so it is never counted as cash in the drawer (21 Oct 2026).
                paymentMethod = PaymentMethod.CHEQUE,
                // The cheque's own number is the payment's reference, as the entry form writes one (8 Nov review m40).
                paymentRef = PaymentRef.clean(PaymentMethod.CHEQUE, cheque.chequeNumber),
                createdBy = user,
                // A cheque the shop wrote is a payment. On a customer's khata its "I gave" read as a sale: a supplier's cheque,
                // cleared after he was made a customer (BC-2931).
                entryKind = if (!cheque.isReceived && getParty(cheque.partyId)?.isCustomer == true) EntryKind.SUPPLIER else EntryKind.NORMAL
            )
        )
        updateCheque(cheque.copy(status = ChequeStatus.CLEARED, settledAt = now, ledgerEntryId = entryId))
        log(AuditAction.CHEQUE_CLEARED, user, "cheques", chequeId, auditAmount(cheque.amount))
        return entryId
    }

    /**
     * A cheque marked by hand (25 Oct 2026, the audit): bounced or cancelled
     * only while it is still pending, and back to pending ([status] null) only
     * from bounced or cancelled when it never posted a payment. The screens
     * wrote the status over whatever the row held: with live sync, a dialog
     * opened before the other device cleared the cheque marked it bounced, its
     * payment stayed, and back to pending + cleared posted it a second time.
     * Clearing is [clearCheque] alone. One transaction; false = nothing changed.
     * A change made is written in Who did what with [user] in the same transaction
     * (17 Nov 2026, BC-220); a refused one writes nothing.
     */
    @Transaction
    suspend fun settleCheque(chequeId: Long, status: Int?, now: Long = System.currentTimeMillis(), user: String? = Access.userName): Boolean {
        val cheque = getCheque(chequeId) ?: return false
        if (cheque.isDeleted) return false
        if (status == null) {
            val reopenable = (cheque.status == ChequeStatus.BOUNCED || cheque.status == ChequeStatus.CANCELLED) && cheque.ledgerEntryId == null
            if (!reopenable) return false
            updateCheque(cheque.copy(status = ChequeStatus.PENDING, settledAt = null))
            log(AuditAction.CHEQUE_REOPENED, user, "cheques", chequeId, auditAmount(cheque.amount))
            return true
        }
        if (status != ChequeStatus.BOUNCED && status != ChequeStatus.CANCELLED) return false
        if (cheque.status != ChequeStatus.PENDING) return false
        updateCheque(cheque.copy(status = status, settledAt = now))
        log(if (status == ChequeStatus.BOUNCED) AuditAction.CHEQUE_BOUNCED else AuditAction.CHEQUE_CANCELLED, user, "cheques", chequeId, auditAmount(cheque.amount))
        return true
    }

    /**
     * A clearing taken back (B-10, 23 Dec 2026): the cheque was marked cleared by mistake (back to pending), or the bank returned it after
     * ([bounced]). The payment the clearing wrote goes to the Recycle Bin and the cheque points at none, so the balance is what it was before.
     * EDIT_BOOK (a cashier with a manager's [allowedBy], named in the CHEQUE_UNCLEARED row), one transaction. False when the cheque is gone
     * or no longer cleared: nothing was written. The payment is binned before the cheque is written, so another device reads them in that
     * order; what the two devices do when they say different things is [LiveSync]'s and [BookMerge]'s, by the payment being in the bin.
     */
    @Transaction
    suspend fun takeBackClearing(
        chequeId: Long, bounced: Boolean, now: Long = System.currentTimeMillis(), user: String? = Access.userName, allowedBy: String? = null
    ): Boolean {
        Access.requireAllowed(Access.Permission.EDIT_BOOK, allowedBy)
        val cheque = getCheque(chequeId) ?: return false
        if (cheque.isDeleted || cheque.status != ChequeStatus.CLEARED) return false
        cheque.ledgerEntryId?.let { getEntry(it) }?.takeIf { !it.isDeleted }?.let { softDeleteEntry(it.id, now) }
        updateCheque(cheque.copy(status = if (bounced) ChequeStatus.BOUNCED else ChequeStatus.PENDING, settledAt = if (bounced) now else null, ledgerEntryId = null))
        // At the payment's own moment in the bin: [restoreEntry] and [observeDeletedEntries] know it by that (BC-3103).
        insertAudit(AuditLog(timestamp = now, user = user, action = AuditAction.CHEQUE_UNCLEARED, refTable = "cheques", refId = chequeId,
            detail = auditAmount(cheque.amount) + Access.allowedNote(allowedBy)))
        return true
    }

    // ---------- Cashbook ----------

    @Insert
    suspend fun insertCashEntry(entry: CashEntry): Long

    /**
     * Money in or out typed into the cashbook, with its CASH_ADDED row in one transaction (3 Nov 2026 audit, M12):
     * the computer wrote the row after the insert and the phone wrote none, so who-did-what missed every cashbook
     * entry typed on the phone.
     */
    @Transaction
    suspend fun insertCashEntryAudited(entry: CashEntry): Long {
        requireBookAmount(entry.amount)
        // Who wrote it (schema 46, L108): the name signed in, null for the owner — what a shift's drawer reads.
        val amount = Money.round(entry.amount)
        val id = insertCashEntry(entry.copy(amount = amount, createdBy = entry.createdBy ?: Access.userName))
        log(AuditAction.CASH_ADDED, Access.userName, "cashbook", id, auditAmount(amount))
        return id
    }

    @Query("SELECT * FROM cashbook WHERE isDeleted = 0 ORDER BY timestamp DESC")
    fun observeCashEntries(): Flow<List<CashEntry>>

    /**
     * The newest [limit] lines (23 Oct 2026, the review): the screens read a
     * window that grows as the owner scrolls ([ListWindow]), not every line
     * ever written; the in/out figures stay the whole table's sums.
     */
    @Query("SELECT * FROM cashbook WHERE isDeleted = 0 ORDER BY timestamp DESC, id DESC LIMIT :limit")
    fun observeCashPage(limit: Int): Flow<List<CashEntry>>

    @Query("SELECT COUNT(*) FROM cashbook WHERE isDeleted = 0")
    fun observeCashCount(): Flow<Int>

    @Query("SELECT COALESCE(SUM(amount), 0) FROM cashbook WHERE isDeleted = 0 AND isIncome = 1")
    fun observeCashIncome(): Flow<Double>

    @Query("SELECT COALESCE(SUM(amount), 0) FROM cashbook WHERE isDeleted = 0 AND isIncome = 0")
    fun observeCashExpense(): Flow<Double>

    /** Categories the owner has already used, so they need not retype them. */
    @Query("SELECT DISTINCT category FROM cashbook WHERE isDeleted = 0 ORDER BY category COLLATE NOCASE ASC")
    suspend fun cashCategories(): List<String>

    @Query("UPDATE cashbook SET isDeleted = 1, deletedAt = :now WHERE id = :id")
    suspend fun softDeleteCashEntry(id: Long, now: Long = System.currentTimeMillis())

    // ---------- Backup / restore ----------
    //
    // Backup reads EVERYTHING, including soft-deleted rows: the Recycle Bin is
    // part of the user's data, and a restore that silently emptied it would be
    // destroying something they still had a right to get back.

    @Query("SELECT * FROM parties")
    suspend fun allPartiesForBackup(): List<Party>

    @Query("SELECT * FROM transactions")
    suspend fun allEntriesForBackup(): List<LedgerEntry>

    /**
     * The three tables that grow with the shop, a page at a time for the
     * streaming backup (P6, 7 Oct 2026): keyset pages (id > last, by id) so
     * page five costs the same as page one. Everything, soft-deleted rows
     * included, exactly as the whole-table reads above.
     */
    @Query("SELECT * FROM parties WHERE id > :after ORDER BY id LIMIT :limit")
    suspend fun partiesPageForBackup(after: Long, limit: Int): List<Party>

    @Query("SELECT * FROM transactions WHERE id > :after ORDER BY id LIMIT :limit")
    suspend fun entriesPageForBackup(after: Long, limit: Int): List<LedgerEntry>

    @Query("SELECT * FROM entry_items WHERE id > :after ORDER BY id LIMIT :limit")
    suspend fun entryItemsPageForBackup(after: Long, limit: Int): List<EntryItem>

    /**
     * How many rows a backup writes a page at a time (3 Nov 2026, Back up now's real progress): every row of
     * the eight streamed tables, the bin's too, as the *PageForBackup reads give them. Read inside the same
     * read as the pages (BackupCodec.exportTo), so the count and the rows are of one moment.
     */
    @Query(
        "SELECT (SELECT COUNT(*) FROM parties) + (SELECT COUNT(*) FROM transactions) + " +
            "(SELECT COUNT(*) FROM entry_items) + (SELECT COUNT(*) FROM cashbook) + (SELECT COUNT(*) FROM sales) + " +
            "(SELECT COUNT(*) FROM sale_items) + (SELECT COUNT(*) FROM sale_payments) + (SELECT COUNT(*) FROM audit_log)"
    )
    suspend fun backupStreamedRows(): Long

    @Query("SELECT * FROM cheques")
    suspend fun allChequesForBackup(): List<Cheque>

    @Query("SELECT * FROM cashbook")
    suspend fun allCashForBackup(): List<CashEntry>

    @Query("SELECT * FROM payment_plans")
    suspend fun allPlansForBackup(): List<PaymentPlan>

    @Query("SELECT * FROM installments")
    suspend fun allInstallmentsForBackup(): List<Installment>

    // Restore wipes and rewrites. Guarded behind an explicit warning in the UI,
    // because it replaces the current books entirely.

    @Query("DELETE FROM transactions")
    suspend fun wipeEntries()

    @Query("DELETE FROM entry_items")
    suspend fun wipeEntryItems()

    @Query("SELECT * FROM entry_items")
    suspend fun allEntryItemsForBackup(): List<EntryItem>

    @Insert
    suspend fun restoreEntryItems(items: List<EntryItem>)

    @Query("DELETE FROM cheques")
    suspend fun wipeCheques()

    @Query("DELETE FROM cashbook")
    suspend fun wipeCash()

    @Query("DELETE FROM installments")
    suspend fun wipeInstallments()

    @Query("DELETE FROM payment_plans")
    suspend fun wipePlans()

    @Query("DELETE FROM parties")
    suspend fun wipeParties()

    @Insert
    suspend fun restoreParties(items: List<Party>)

    @Insert
    suspend fun restoreEntries(items: List<LedgerEntry>)

    /** The seeded big book's lines (see [BigBookSeed]): every line of a customer whose name carries the mark. */
    @Query("DELETE FROM transactions WHERE partyId IN (SELECT id FROM parties WHERE name LIKE :namePattern)")
    suspend fun purgeSeededEntries(namePattern: String)

    /** The seeded big book's customers. */
    @Query("DELETE FROM parties WHERE name LIKE :namePattern")
    suspend fun purgeSeededParties(namePattern: String)

    /** One seeded customer's id, for the perf test to open; 0 when none is seeded. */
    @Query("SELECT COALESCE(MIN(id), 0) FROM parties WHERE name LIKE :namePattern")
    suspend fun seededPartyId(namePattern: String): Long

    @Transaction
    suspend fun purgeSeeded(namePattern: String) {
        purgeSeededEntries(namePattern)
        purgeSeededParties(namePattern)
    }

    @Insert
    suspend fun restoreCheques(items: List<Cheque>)

    @Insert
    suspend fun restoreCash(items: List<CashEntry>)

    @Insert
    suspend fun restorePlans(items: List<PaymentPlan>)

    @Insert
    suspend fun restoreInstallments(items: List<Installment>)

    // ---------- Payment plans ----------

    @Insert
    suspend fun insertPlan(plan: PaymentPlan): Long

    /** A new plan from a screen, written in Who did what with who made it (17 Nov 2026, the owner's yes). */
    @Transaction
    suspend fun insertPlanAudited(plan: PaymentPlan): Long {
        requireBookAmount(plan.totalAmount)
        // A plan is money owed TO the shop (22 Dec 2026, RK-002). One for somebody the shop owes wrote each instalment as
        // money received, so paying a supplier 10,000 made the shop owe him 10,000 more. Nothing owed yet is allowed: a plan
        // may be agreed before the sale is written.
        if (Money.isNegative(liveBalance(plan.partyId))) throw PlanRefused(PlanRefused.Why.YOU_OWE)
        val id = insertPlan(plan.copy(totalAmount = Money.round(plan.totalAmount), installmentAmount = plan.installmentAmount?.let { Money.round(it) }))
        log(AuditAction.PLAN_ADDED, Access.userName, "payment_plans", id, null)
        return id
    }

    @Update
    suspend fun updatePlan(plan: PaymentPlan)

    @Query("SELECT * FROM payment_plans WHERE id = :id")
    suspend fun getPlan(id: Long): PaymentPlan?

    /**
     * Plans with what has actually been paid against them.
     * Open plans first, then by soonest due — a closed plan needs no attention.
     */
    @Query(
        """
        SELECT pl.id, pl.partyId, p.name AS partyName,
               pl.totalAmount, pl.installmentAmount,
               COALESCE((
                   SELECT SUM(i.amount) FROM installments i
                   WHERE i.planId = pl.id AND i.isDeleted = 0
               ), 0) AS paidSoFar,
               pl.nextDueDate, pl.note, pl.isClosed
        FROM payment_plans pl
        JOIN parties p ON p.id = pl.partyId
        WHERE pl.isDeleted = 0 AND p.isDeleted = 0
        ORDER BY pl.isClosed ASC,
                 CASE WHEN pl.nextDueDate IS NULL THEN 1 ELSE 0 END,
                 pl.nextDueDate ASC
        """
    )
    fun observePlans(): Flow<List<PlanProgress>>

    @Query("UPDATE payment_plans SET isDeleted = 1, deletedAt = :now WHERE id = :id")
    suspend fun softDeletePlan(id: Long, now: Long = System.currentTimeMillis())

    /** What has come in on a plan: its live instalments, added up. */
    @Query("SELECT COALESCE(SUM(amount), 0) FROM installments WHERE planId = :planId AND isDeleted = 0")
    suspend fun paidOnPlan(planId: Long): Double

    /** A plan marked complete, with who did it (22 Dec 2026, RK-036). False: it is gone, deleted or closed already. */
    @Transaction
    suspend fun closePlanAudited(id: Long, user: String? = Access.userName, now: Long = System.currentTimeMillis()): Boolean {
        val plan = getPlan(id)?.takeIf { !it.isDeleted && !it.isClosed } ?: return false
        updatePlan(plan.copy(isClosed = true, closedAt = now))
        log(AuditAction.PLAN_CLOSED, user, "payment_plans", id, null)
        return true
    }

    /** A closed plan opened again (22 Dec 2026, RK-129: "Mark complete" pressed by mistake had no way back). False: it is gone, deleted or open. */
    @Transaction
    suspend fun reopenPlanAudited(id: Long, user: String? = Access.userName): Boolean {
        val plan = getPlan(id)?.takeIf { !it.isDeleted && it.isClosed } ?: return false
        updatePlan(plan.copy(isClosed = false, closedAt = null))
        log(AuditAction.PLAN_REOPENED, user, "payment_plans", id, null)
        return true
    }

    /** A plan deleted, with who did it (22 Dec 2026, RK-036); its payments stay in the khata. False: it is gone already. */
    @Transaction
    suspend fun deletePlanAudited(id: Long, user: String? = Access.userName, now: Long = System.currentTimeMillis()): Boolean {
        getPlan(id)?.takeIf { !it.isDeleted } ?: return false
        softDeletePlan(id, now)
        log(AuditAction.PLAN_DELETED, user, "payment_plans", id, null)
        return true
    }

    // ---------- Instalments ----------

    @Insert
    suspend fun insertInstallment(item: Installment): Long

    /**
     * [block] as ONE transaction (21 Oct 2026, the critical review): a backup
     * reads some thirty tables one after another, and a sale posted between
     * two of those reads left a copy whose lines named an entry it did not
     * hold — a copy that then refused to restore. Every read inside sees the
     * same book; a write from elsewhere waits the moment it takes.
     */
    @Transaction
    suspend fun readAsOne(block: suspend () -> Unit) {
        block()
    }

    /**
     * What a khata entry belongs to, when another record wrote it (21 Oct 2026,
     * the critical review): "bill", "plan", "cheque", "sale" or "return"; null
     * for an entry of its own. Such an entry is changed from its owner — editing
     * or deleting it from the khata left the bill, plan, cheque or ticket
     * saying something else. A plan holds its instalments only while it is
     * live (3 Nov 2026 audit, M09): a wrong instalment could never be
     * corrected, since no screen edits one and a deleted plan kept them locked.
     * A bill paid as it came has two rows, what it owes and its payment, and both are the bill's (R2a-28, BC-3102): the
     * payment could be deleted alone, and the shop then "owed" a bill marked paid.
     */
    @Query(
        """
        SELECT CASE
          WHEN EXISTS (SELECT 1 FROM supplier_bills WHERE ledgerEntryId = :entryId AND isDeleted = 0)
            OR EXISTS (SELECT 1 FROM supplier_bills sb JOIN transactions b ON b.id = sb.ledgerEntryId
                       WHERE b.pairedEntryId = :entryId AND sb.isDeleted = 0) THEN 'bill'
          WHEN EXISTS (SELECT 1 FROM installments i JOIN payment_plans pp ON pp.id = i.planId
                       WHERE i.ledgerEntryId = :entryId AND i.isDeleted = 0 AND pp.isDeleted = 0) THEN 'plan'
          WHEN EXISTS (SELECT 1 FROM cheques WHERE ledgerEntryId = :entryId AND isDeleted = 0) THEN 'cheque'
          WHEN EXISTS (SELECT 1 FROM sales WHERE ledgerEntryId = :entryId AND isDeleted = 0 AND status = 'done')
            OR EXISTS (SELECT 1 FROM sale_payments sp JOIN sales s ON s.id = sp.saleId WHERE sp.ledgerEntryId = :entryId AND s.isDeleted = 0 AND s.status = 'done') THEN 'sale'
          WHEN EXISTS (SELECT 1 FROM sale_returns WHERE (ledgerEntryId = :entryId OR refundEntryId = :entryId) AND isDeleted = 0 AND status = 'done') THEN 'return'
          ELSE NULL END
        """
    )
    suspend fun entryOwner(entryId: Long): String?

    /**
     * The record that wrote a cashbook line ("sale" or "return"), or null
     * when it is the owner's own (22 Oct 2026, the review: a counter
     * ticket's cash line could be deleted from the cashbook, and the drawer
     * then expected that much less while the ticket still read as paid).
     */
    @Query(
        """
        SELECT CASE
          WHEN EXISTS (SELECT 1 FROM sale_returns r WHERE r.refundCashId = :id AND r.isDeleted = 0 AND r.status = 'done') THEN 'return'
          WHEN EXISTS (SELECT 1 FROM sale_payments sp JOIN sales s ON s.id = sp.saleId WHERE sp.cashEntryId = :id AND s.isDeleted = 0 AND s.status = 'done') THEN 'sale'
          WHEN EXISTS (SELECT 1 FROM cashbook c WHERE c.id = :id AND c.saleId IS NOT NULL) THEN 'sale'
          ELSE NULL END
        """
    )
    suspend fun cashOwner(id: Long): String?

    /** A cashbook line the owner wrote, to the bin with its audit row; false (nothing done) for one a ticket or a return wrote. */
    @Transaction
    suspend fun softDeleteOwnCashEntry(id: Long, amount: String? = null, now: Long = System.currentTimeMillis()): Boolean {
        if (cashOwner(id) != null) return false
        softDeleteCashEntry(id, now)
        log(AuditAction.CASH_DELETED, Access.userName, "cashbook", id, amount)
        return true
    }

    @Query("SELECT * FROM cashbook WHERE id = :id")
    suspend fun cashEntryById(id: Long): CashEntry?

    /** A cashbook line's own fields, only while it is in the book (17 Nov 2026, L023): called by [editCashEntryAudited]. */
    @Query(
        """
        UPDATE cashbook SET amount = :amount, category = :category, note = :note, timestamp = :timestamp,
               paymentMethod = :paymentMethod, paymentRef = :paymentRef
        WHERE id = :id AND isDeleted = 0
        """
    )
    suspend fun setCashEntryFields(
        id: Long, amount: Double, category: String, note: String?, timestamp: Long, paymentMethod: String?, paymentRef: String?
    ): Int

    /**
     * A cashbook line the owner wrote, corrected (17 Nov 2026, audit L023: neither platform could change one, not even its
     * day): amount, category, note, day and time, how it was paid and its reference. Never which way it went (a wrong
     * way is a delete and a new line), never its picture (the row's own menu), never a line a counter ticket or a return
     * wrote ([cashOwner]: changed from there, as the delete refuses). Whoever may change the book (EDIT_BOOK, a
     * cashier with a manager's [allowedBy]) — checked here, not only on the screen — and the change is written in Who
     * did what (CASH_EDITED) in the same transaction. Returns null when written, else why not.
     */
    @Transaction
    suspend fun editCashEntryAudited(edited: CashEntry, allowedBy: String? = null): CashEdit? {
        Access.requireAllowed(Access.Permission.EDIT_BOOK, allowedBy)
        requireBookAmount(edited.amount)
        val stored = cashEntryById(edited.id)
        if (stored == null || stored.isDeleted) return CashEdit.GONE
        if (cashOwner(stored.id) != null) return CashEdit.LINKED
        setCashEntryFields(stored.id, Money.round(edited.amount), edited.category, edited.note, edited.timestamp, edited.paymentMethod, edited.paymentRef)
        log(AuditAction.CASH_EDITED, Access.userName, "cashbook", stored.id, auditAmount(edited.amount))
        return null
    }

    /**
     * A pending cheque corrected (17 Nov 2026, audit L023): the party, amount, way, number, bank, the day written on it
     * and the note — only while it is pending and in the book, decided here (lesson 52), never by the screen alone: a
     * stale form could otherwise move the day of a cheque the other device had already cleared. Status, settledAt, its
     * khata entry, createdAt, uid and picture stay as stored. EDIT_BOOK (a cashier with a manager's [allowedBy]) and a
     * CHEQUE_EDITED row in Who did what, in one transaction. False when nothing was written.
     */
    @Transaction
    suspend fun editPendingCheque(edited: Cheque, allowedBy: String? = null): Boolean {
        Access.requireAllowed(Access.Permission.EDIT_BOOK, allowedBy)
        requireBookAmount(edited.amount)
        val stored = getCheque(edited.id) ?: return false
        if (stored.isDeleted || stored.status != ChequeStatus.PENDING) return false
        updateCheque(
            stored.copy(
                partyId = edited.partyId,
                amount = Money.round(edited.amount),
                isReceived = edited.isReceived,
                chequeNumber = edited.chequeNumber,
                bankName = edited.bankName,
                dueDate = edited.dueDate,
                note = edited.note
            )
        )
        log(AuditAction.CHEQUE_EDITED, Access.userName, "cheques", stored.id, auditAmount(edited.amount))
        return true
    }

    /** A plan's next payment day changed by the owner, or cleared with null (21 Oct 2026). */
    @Query("UPDATE payment_plans SET nextDueDate = :due WHERE id = :id")
    suspend fun setPlanNextDue(id: Long, due: Long?)

    /** The plan's next day changed from a screen, written in Who did what (17 Nov 2026, the owner: no PIN, a line). */
    @Transaction
    suspend fun setPlanNextDueAudited(id: Long, due: Long?) {
        setPlanNextDue(id, due)
        log(AuditAction.PLAN_NEXT_DUE, Access.userName, "payment_plans", id, due?.toString())
    }

    /**
     * An instalment received: the khata "I got", the plan's line and, when it is paid up, the plan closed, in one
     * transaction. The entry carries who took it and is written in Who did what as ENTRY_ADDED, as a hand entry is
     * (17 Nov 2026, BC-221: on both platforms a plan payment put money in the khata with no trace of who).
     */
    @Transaction
    suspend fun recordPlanPayment(
        planId: Long,
        partyId: Long,
        amount: Double,
        paidBefore: Double,
        entryNote: String,
        note: String?,
        now: Long = System.currentTimeMillis(),
        /** How the instalment came: Cash unless the owner says otherwise, as every "I got" (21 Oct 2026). */
        method: String? = PaymentMethod.CASH,
        user: String? = Access.userName,
        /** The transfer's or cheque's own number, as an entry keeps one (22 Dec 2026, RK-015). */
        reference: String? = null
    ): Long {
        requireBookAmount(amount)
        // Closed or deleted on the other device while the form was open: the money would hang on a plan no screen shows (R2a-47, BC-3105).
        if (getPlan(planId)?.let { it.isDeleted || it.isClosed } != false) throw PlanRefused(PlanRefused.Why.GONE)
        // A supplier the shop owes: see [insertPlanAudited]. An older plan like that is not touched, only not added to.
        if (getParty(partyId)?.isCustomer == false && Money.isNegative(liveBalance(partyId))) throw PlanRefused(PlanRefused.Why.YOU_OWE)
        val paid = Money.round(amount)
        val entryId = insertEntryNumbered(
            LedgerEntry(partyId = partyId, amount = paid, isGiven = false, note = entryNote, entryNumber = "", timestamp = now,
                paymentMethod = method, paymentRef = PaymentRef.clean(method, reference), createdBy = user,
                // An instalment is money. A man made a supplier since he took the plan: his "I got" with no mark is goods, and
                // the cash was in no drawer (BC-2932).
                entryKind = if (getParty(partyId)?.isCustomer == false) EntryKind.MONEY else EntryKind.NORMAL)
        )
        log(AuditAction.ENTRY_ADDED, user, "transactions", entryId, auditAmount(paid))
        insertInstallment(Installment(planId = planId, amount = paid, ledgerEntryId = entryId, paidAt = now, note = note))
        getPlan(planId)?.let { plan ->
            // What is paid is read here, this instalment in it (22 Dec 2026, RK-059), not taken from the screen ([paidBefore],
            // kept for its callers and not read): an instalment that came from the other device left a paid-up plan open.
            // The half-paisa line (3 Nov 2026 audit): 1,250.10 + 2,500.20 is 3750.2999…, and a 3,750.30 plan stayed open.
            if (!Money.isPositive(plan.totalAmount - paidOnPlan(planId)) && !plan.isClosed) updatePlan(plan.copy(isClosed = true, closedAt = now))
        }
        return entryId
    }

    /**
     * Customers brought in from another app (CsvImport): one party each and,
     * when the balance is not zero, one opening entry carrying it. All or
     * nothing: a file that fails half way leaves the book as it was.
     * Returns how many parties were added. Each balance is written as an
     * [EntryKind.OPENING] entry (schema 45, D-02): owed, in the balance and on
     * the statement, but no sale on the day of the import.
     * A file that says who is a supplier brings him back as one (22 Dec 2026, H2-06); one that does not say brings customers.
     * Every party of one import bears its moment ([Party.createdAt]), kept in [BookSettings.LAST_IMPORT] for [undoImport].
     */
    @Transaction
    suspend fun importOpeningBalances(rows: List<CsvImport.Row>, note: String, now: Long = System.currentTimeMillis(), user: String? = Access.userName): Int {
        rows.forEach { r ->
            val id = insertParty(Party(name = r.name, phone = r.phone, isCustomer = r.isCustomer ?: true, createdAt = now))
            if (Money.isNotZero(r.balance)) {
                // Who brought them in, on each entry and in the log (22 Oct 2026, the review: they read as the owner's).
                insertEntryNumbered(
                    LedgerEntry(partyId = id, amount = kotlin.math.abs(r.balance), isGiven = r.balance > 0, note = note, entryNumber = "",
                        timestamp = now, createdBy = user, entryKind = EntryKind.OPENING)
                )
            }
        }
        if (rows.isNotEmpty()) putSetting(BookSetting(BookSettings.LAST_IMPORT, now.toString()))
        log(AuditAction.IMPORT, user, "parties", detail = rows.size.toString())
        return rows.size
    }

    @Query("SELECT * FROM parties WHERE createdAt = :at AND isDeleted = 0 ORDER BY id")
    suspend fun partiesOfImport(at: Long): List<Party>

    /** Rows of [partyId] other than the opening balance an import wrote: his own dealings since. */
    @Query(
        """
        SELECT (SELECT COUNT(*) FROM transactions WHERE partyId = :partyId AND NOT (entryKind = 'OPENING' AND timestamp = :at))
             + (SELECT COUNT(*) FROM cheques WHERE partyId = :partyId) + (SELECT COUNT(*) FROM payment_plans WHERE partyId = :partyId)
             + (SELECT COUNT(*) FROM supplier_bills WHERE partyId = :partyId) + (SELECT COUNT(*) FROM sales WHERE partyId = :partyId)
             + (SELECT COUNT(*) FROM sale_returns WHERE partyId = :partyId) + (SELECT COUNT(*) FROM purchase_orders WHERE partyId = :partyId)
             + (SELECT COUNT(*) FROM schemes WHERE partyId = :partyId)
        """
    )
    suspend fun dealingsSinceImport(partyId: Long, at: Long): Int

    /** The last import's people still in the book: what "Undo import" offers to take back; 0 when there is nothing to undo. */
    suspend fun lastImportCount(): Int =
        settingValue(BookSettings.LAST_IMPORT)?.toLongOrNull()?.let { partiesOfImport(it).size } ?: 0

    /**
     * The last import taken back (the owner, 22 Dec 2026, H2-22): the people it brought in go to the Recycle Bin with their
     * opening balances. Nobody with a dealing written since is touched. Nothing is erased, and the file can be brought in
     * again at once ([partiesHoldingImport]). One transaction, one row in Who did what. Returns (taken back, left).
     * EDIT_BOOK (a cashier with a manager's [allowedBy], named in that row), checked here and not only on the screen.
     */
    @Transaction
    suspend fun undoImport(now: Long = System.currentTimeMillis(), user: String? = Access.userName, allowedBy: String? = null): Pair<Int, Int> {
        Access.requireAllowed(Access.Permission.EDIT_BOOK, allowedBy)
        val at = settingValue(BookSettings.LAST_IMPORT)?.toLongOrNull() ?: return 0 to 0
        val people = partiesOfImport(at)
        val (left, back) = people.partition { dealingsSinceImport(it.id, at) > 0 }
        for (p in back) {
            softDeleteEntriesOfParty(p.id, now)
            softDeleteParty(p.id, now)
        }
        dropSetting(BookSettings.LAST_IMPORT)
        if (back.isEmpty()) return 0 to left.size
        val undone = settingValue(BookSettings.UNDONE_IMPORTS).orEmpty().split(',').filter { it.isNotBlank() } + at.toString()
        putSetting(BookSetting(BookSettings.UNDONE_IMPORTS, undone.takeLast(50).joinToString(",")))
        log(AuditAction.IMPORT_UNDONE, user, "parties", detail = back.size.toString() + Access.allowedNote(allowedBy))
        return back.size to left.size
    }

    /**
     * The Recycle Bin's people as an import must see them ([CsvImport.incoming]): without those an undone import left there,
     * or the same file, corrected, would bring nobody in.
     */
    suspend fun partiesHoldingImport(): List<Party> {
        val undone = settingValue(BookSettings.UNDONE_IMPORTS).orEmpty().split(',').mapNotNull { it.toLongOrNull() }.toSet()
        return binnedParties().filter { it.createdAt !in undone }
    }

    @Query("SELECT * FROM parties WHERE isDeleted = 1")
    suspend fun binnedParties(): List<Party>

    /**
     * A bill's own details corrected (the phone's Edit Bill): number, total,
     * dates, note. The supplier and cash/credit are not changed here. A credit
     * bill's ledger entry follows the new total and note in the same
     * transaction — two answers to "what do I owe them?" is never left behind.
     */
    @Transaction
    suspend fun editSupplierBill(bill: SupplierBill, entryNote: String?) {
        @Suppress("NAME_SHADOWING")
        val bill = bill.copy(totalAmount = Money.round(bill.totalAmount))
        updateBill(bill)
        bill.ledgerEntryId?.let { id ->
            // The bill's day moves its khata entry too (3 Nov 2026 audit, L09): the supplier's statement, Aging and the
            // month's report kept the old day.
            getEntry(id)?.let { e ->
                updateEntry(e.copy(amount = bill.totalAmount, note = entryNote, timestamp = onBillDay(e.timestamp, bill.billDate)))
                // A bill paid by bank or wallet (insertSupplierBill's paidBy): its payment follows the total, or the
                // supplier's khata would say the shop owes or is owed the difference.
                e.pairedEntryId?.let { getEntry(it) }?.takeIf { !it.isDeleted && it.pairedEntryId == e.id }?.let { pay ->
                    updateEntry(pay.copy(amount = bill.totalAmount, timestamp = onBillDay(e.timestamp, bill.billDate) + 1))
                }
            }
        }
        // Who changed a bill, and to what (22 Oct 2026, the review: bills changed with nothing written down).
        log(AuditAction.BILL_EDITED, Access.userName, "supplier_bills", bill.id, "%.2f".format(Digits.FIGURES, bill.totalAmount))
    }

    /**
     * [editSupplierBill] from a form: [before] is the bill it opened with, [after] what it says at Save. Only what the form
     * changed is written, onto the bill as it stands now ([EditMerge], 23 Dec 2026, R6a-45, BC-3303): a copy written whole
     * brought a bill deleted on the other device back to life and cut its khata entry. [noteFor] makes the khata entry's note
     * from the bill's number and note as they then stand. Throws [EditRefused], with nothing written.
     */
    @Transaction
    suspend fun editBill(before: SupplierBill, after: SupplierBill, noteFor: (String?, String?) -> String?) {
        val now = getBill(before.id)?.takeIf { !it.isDeleted } ?: throw EditRefused(EditRefused.Why.GONE)
        val bill = EditMerge.bill(before, after, now)
        editSupplierBill(bill, noteFor(bill.billNumber, bill.note))
    }

    /**
     * One bill line added or corrected. The name on the line decides its
     * product (created when new, the phone's birth rule), so a line renamed
     * from Urea to DAP never keeps counting against Urea. Returns the line id.
     */
    @Transaction
    suspend fun saveBillLine(billId: Long, item: BillItem): Long {
        val product = findOrCreateProduct(name = item.productName, defaultUnit = item.unit)
        val line = item.copy(billId = billId, productId = product.id)
        val id = if (item.id == 0L) insertBillItem(line) else { updateBillItem(line); item.id }
        log(AuditAction.BILL_EDITED, Access.userName, "supplier_bills", billId, "${item.productName} ${"%.2f".format(Digits.FIGURES, item.quantity)}")
        return id
    }

    // ---------- Supplier bills ----------

    @Insert
    suspend fun insertBill(bill: SupplierBill): Long

    @Update
    suspend fun updateBill(bill: SupplierBill)

    @Query("SELECT * FROM supplier_bills WHERE id = :id")
    suspend fun getBill(id: Long): SupplierBill?

    @Query(
        """
        SELECT b.id, b.partyId, p.name AS partyName, b.billNumber,
               b.totalAmount, b.billDate, b.dueDate, b.isPaidInFull,
               b.ledgerEntryId,
               (SELECT pt.paymentMethod FROM transactions pt JOIN transactions bt ON bt.id = b.ledgerEntryId
                 WHERE pt.id = bt.pairedEntryId AND pt.pairedEntryId = bt.id AND pt.isDeleted = 0) AS paidBy,
               (SELECT COUNT(*) FROM bill_items i
                WHERE i.billId = b.id AND i.isDeleted = 0) AS itemCount,
               b.note,
               COALESCE((SELECT SUM(CASE WHEN t.isGiven = 1 THEN t.amount ELSE -t.amount END)
                         FROM transactions t
                         WHERE t.partyId = b.partyId AND t.isDeleted = 0), 0) AS supplierBalance
        FROM supplier_bills b
        JOIN parties p ON p.id = b.partyId
        WHERE b.isDeleted = 0 AND p.isDeleted = 0
        ORDER BY b.billDate DESC
        """
    )
    fun observeBills(): Flow<List<BillSummary>>

    @Query("UPDATE supplier_bills SET isDeleted = 1, deletedAt = :now WHERE id = :id")
    suspend fun softDeleteBill(id: Long, now: Long = System.currentTimeMillis())

    /**
     * A supplier bill deleted as the phone's BillsActivity deletes it, in ONE
     * transaction: a credit bill's own "I owe them" entry goes to the Recycle
     * Bin with it (a debt with no bill behind it reads as a phantom amount
     * owed), then the bill. A cash bill has no entry; only the bill goes.
     */
    @Transaction
    suspend fun deleteSupplierBill(id: Long, now: Long = System.currentTimeMillis()) {
        val bill = getBill(id)
        bill?.ledgerEntryId?.let { entryId ->
            // A bill paid by bank or wallet goes with its payment (insertSupplierBill's paidBy): left, the payment
            // alone would read as money the supplier owes back.
            getEntry(entryId)?.pairedEntryId?.let { getEntry(it) }?.takeIf { it.pairedEntryId == entryId && !it.isDeleted }
                ?.let { softDeleteEntry(it.id, now) }
            softDeleteEntry(entryId, now)
        }
        softDeleteBill(id, now)
        log(AuditAction.BILL_DELETED, Access.userName, "supplier_bills", id, bill?.let { "%.2f".format(Digits.FIGURES, it.totalAmount) })
    }

    /**
     * A bill saved as paid in cash that was really taken on credit (4 Nov 2026, the owner's phone: three bills ticked
     * "paid in cash" by mistake took Rs 20,000 off the drawer). The owner's own correction, never done for him: the
     * bill's debt goes into the supplier's khata on the bill's day ([insertSupplierBill]'s credit entry), the bill is
     * no longer paid, so the drawer stops counting it. One transaction, written in Who did what. False when the bill is
     * gone, binned, or not a cash bill. [entryNote] is the khata line's note, as a new credit bill's.
     */
    @Transaction
    suspend fun billCashToCredit(id: Long, entryNote: String?): Boolean {
        val bill = getBill(id) ?: return false
        if (bill.isDeleted || !bill.isPaidInFull || bill.ledgerEntryId != null) return false
        val entryId = insertEntryNumbered(
            LedgerEntry(
                partyId = bill.partyId, amount = bill.totalAmount, isGiven = false, note = entryNote, entryNumber = "",
                timestamp = onBillDay(bill.createdAt, bill.billDate)
            )
        )
        updateBill(bill.copy(isPaidInFull = false, ledgerEntryId = entryId))
        log(AuditAction.BILL_EDITED, Access.userName, "supplier_bills", id, "credit %.2f".format(Digits.FIGURES, bill.totalAmount))
        return true
    }

    // ---------- Bill items (batch + expiry) ----------

    @Insert
    suspend fun insertBillItem(item: BillItem): Long

    @Query("SELECT * FROM bill_items WHERE billId = :billId AND isDeleted = 0 ORDER BY id ASC")
    fun observeBillItems(billId: Long): Flow<List<BillItem>>

    @Query("SELECT * FROM bill_items WHERE billId = :billId AND isDeleted = 0 ORDER BY id ASC")
    suspend fun billItems(billId: Long): List<BillItem>

    @Update
    suspend fun updateBillItem(item: BillItem)

    /**
     * Soft delete, matching every other row in this app. The batch record is
     * kept, not erased — a deleted line may still be the answer to "which
     * batch did this customer's sale come from", asked long after the owner
     * decided the line itself was a mistake.
     */
    @Query("UPDATE bill_items SET isDeleted = 1 WHERE id = :id")
    suspend fun softDeleteBillItem(id: Long)

    /** A line taken off a supplier's bill, with its row in Who did what (BC-2503): refId the bill, detail the goods. False when it was gone. */
    @Transaction
    suspend fun removeBillItemAudited(id: Long): Boolean {
        val line = getBillItem(id)?.takeIf { !it.isDeleted } ?: return false
        softDeleteBillItem(id)
        log(AuditAction.BILL_LINE_REMOVED, Access.userName, "supplier_bills", line.billId, line.productName)
        return true
    }

    @Query("SELECT * FROM bill_items WHERE id = :id")
    suspend fun getBillItem(id: Long): BillItem?

    // ---------- Invoices ----------

    // Backup reads EVERY row, soft-deleted included — the same rule the rest of
    // the app's backup follows: the Recycle Bin is the owner's data too, and a
    // backup that quietly dropped it would throw away something recoverable.
    @Query("SELECT * FROM invoices")
    suspend fun allInvoicesForBackup(): List<Invoice>

    @Query("SELECT * FROM invoice_items")
    suspend fun allInvoiceItemsForBackup(): List<InvoiceItem>

    // Restore wipes and rewrites. invoice_items has an onDelete=CASCADE foreign
    // key on invoiceId, so the WIPE must take items first (or the cascade fires
    // mid-wipe) and the RESTORE must take invoices first (or an item is inserted
    // pointing at a parent that is not there yet). restoreAll() sequences both.
    @Query("DELETE FROM invoice_items")
    suspend fun wipeInvoiceItems()

    @Query("DELETE FROM invoices")
    suspend fun wipeInvoices()

    @Insert
    suspend fun restoreInvoices(items: List<Invoice>)

    @Insert
    suspend fun restoreInvoiceItems(items: List<InvoiceItem>)

    @Insert
    suspend fun insertInvoice(invoice: Invoice): Long

    @Query("SELECT COUNT(*) FROM invoices")
    suspend fun totalInvoiceCount(): Int

    @Insert
    suspend fun insertInvoiceItem(item: InvoiceItem): Long

    /**
     * The ONLY way an invoice should be created. If the invoice already
     * carries a number (the owner typed their own, or is re-using their
     * existing paper series), that number is kept exactly as given — no
     * uniqueness is enforced here, the same way Vyapar does not stop an
     * owner typing a duplicate by hand; the printed number is theirs to
     * manage. Only a genuinely blank number is auto-assigned, and that read
     * of the count happens inside this same @Transaction for the same
     * reason as [insertEntryNumbered]: reading it outside could let two
     * invoices saved close together both become INV-000123. Every item is
     * written in the same transaction, so a crash or a cancelled screen can
     * never leave an invoice on record with none of its lines, or half of
     * them.
     */
    @Transaction
    suspend fun saveInvoiceWithItems(invoice: Invoice, items: List<InvoiceItem>): Long {
        if (!DocKind.isSaved(invoice.kind)) throw DocRefused(DocRefused.Why.BAD_KIND, "not a saved document kind: ${invoice.kind}")
        val numbered = if (invoice.invoiceNumber.isBlank()) {
            invoice.copy(invoiceNumber = nextDocNumber(invoice.kind))
        } else {
            invoice
        }
        val invoiceId = insertInvoice(numbered)
        for (item in items) {
            insertInvoiceItem(item.copy(id = 0, invoiceId = invoiceId))
        }
        // Who made it (22 Dec 2026, RK-036); a step from another document is DOC_CONVERTED, written there.
        log(AuditAction.DOC_ADDED, Access.userName, "invoices", invoiceId, numbered.invoiceNumber)
        return invoiceId
    }

    /**
     * The next number in [kind]'s series, read inside the caller's transaction
     * (schema 40): the higher of the kind's own count and its own highest
     * number, plus one. For the invoice this is the rule every INV- book has
     * run on since 21 Oct 2026 (the count, else the highest INV- number — with
     * one invoice deleted or merged in, the count alone gave a number already
     * on another invoice): before 40 every row was an invoice, so the kind's
     * count IS the table's count those books numbered from, and no existing
     * series skips or repeats a number. Counting by kind only keeps a hundred
     * quotations from pushing the next invoice to INV-000106.
     */
    suspend fun nextDocNumber(kind: String): String =
        InvoiceNumber.next(kind, maxOf(docCount(kind), highestDocNumber(kind, DocKind.prefix(kind))))

    /** How many documents of [kind] the book holds, the bin included (a number is never given twice). */
    @Query("SELECT COUNT(*) FROM invoices WHERE kind = :kind")
    suspend fun docCount(kind: String): Int

    /**
     * The largest number in [kind]'s series: the digits after [prefix], cast
     * as [highestInvoiceNumber] casts them — SQLite stops at the device's
     * letter ([NumberMark]), so SO-000013-B counts as 13.
     */
    @Query(
        "SELECT COALESCE(MAX(CAST(SUBSTR(invoiceNumber, LENGTH(:prefix) + 1) AS INTEGER)), 0) FROM invoices " +
            "WHERE kind = :kind AND invoiceNumber LIKE :prefix || '%'"
    )
    suspend fun highestDocNumber(kind: String, prefix: String): Int

    /**
     * The document stepped on (schema 40, 29 Oct 2026): a quotation into a
     * sales order, a sales order into a challan, a challan or a proforma into
     * the invoice — or any earlier step straight to the invoice
     * ([DocKind.canConvert]). The source's row is copied whole (a new id and
     * uid, [toKind], [DocStatus.OPEN], today's date, the due date carried,
     * [sourceDocId] pointing back) with its live lines as new rows, and the
     * source is marked [DocStatus.CONVERTED]: it is never edited again, what
     * changes is written on the new one. A received amount is a payment
     * against a bill, so it is carried only onto an invoice. One transaction,
     * one audit row with the signed-in name; the new document's id comes back.
     *
     * Refused ([DocRefused]) when the source is binned or missing, is not
     * live (converted or cancelled already), or [toKind] is not a legal step.
     */
    @Transaction
    suspend fun convertDocument(sourceId: Long, toKind: String, now: Long = System.currentTimeMillis(), by: String? = Access.userName): Long {
        val source = getInvoice(sourceId)?.takeIf { !it.isDeleted }
            ?: throw DocRefused(DocRefused.Why.NOT_FOUND, "no live document $sourceId")
        if (!DocStatus.isLive(source.status)) throw DocRefused(DocRefused.Why.NOT_LIVE, "${source.invoiceNumber} is ${source.status}")
        if (!DocKind.isSaved(toKind)) throw DocRefused(DocRefused.Why.BAD_KIND, "not a saved document kind: $toKind")
        if (!DocKind.canConvert(source.kind, toKind)) throw DocRefused(DocRefused.Why.BAD_STEP, "${source.kind} does not convert to $toKind")
        val made = insertInvoice(
            source.copy(
                id = 0, uid = Uid.next(), kind = toKind, status = DocStatus.OPEN, sourceDocId = source.id,
                invoiceNumber = nextDocNumber(toKind), invoiceDate = now, createdAt = now,
                receivedAmount = if (toKind == DocKind.INVOICE) receivedUpChain(source) else null,
                isDeleted = false, deletedAt = null
            )
        )
        for (line in invoiceItems(source.id)) insertInvoiceItem(line.copy(id = 0, uid = Uid.next(), invoiceId = made))
        setDocStatus(source.id, DocStatus.CONVERTED, source.status)
        val number = getInvoice(made)?.invoiceNumber.orEmpty()
        insertAudit(AuditLog(user = by, action = AuditAction.DOC_CONVERTED, refTable = "invoices", refId = made, detail = "${source.invoiceNumber} → $number"))
        return made
    }

    /**
     * What was received against this deal by the time it becomes an invoice: the source's own amount, else the
     * nearest earlier step's (30 Oct 2026, the review: an advance written on a sales order was dropped by the
     * challan — which carries none, it prints no money — so SO → DC → INV lost it while SO → INV kept it).
     */
    suspend fun receivedUpChain(source: Invoice): Double? {
        var doc: Invoice? = source
        repeat(5) {
            val d = doc ?: return null
            d.receivedAmount?.let { return it }
            doc = d.sourceDocId?.let { getInvoice(it) }
        }
        return null
    }

    /** The customer agreed to the document (a quotation, usually): OPEN → ACCEPTED, from OPEN only (lesson 52). */
    @Transaction
    suspend fun acceptDocument(id: Long, by: String? = Access.userName) {
        val doc = getInvoice(id)?.takeIf { !it.isDeleted } ?: throw DocRefused(DocRefused.Why.NOT_FOUND, "no live document $id")
        if (doc.status != DocStatus.OPEN) throw DocRefused(DocRefused.Why.NOT_OPEN, "${doc.invoiceNumber} is ${doc.status}")
        if (setDocStatus(id, DocStatus.ACCEPTED, DocStatus.OPEN) != 1) throw DocRefused(DocRefused.Why.NOT_OPEN, "${doc.invoiceNumber} changed under us")
        insertAudit(AuditLog(user = by, action = AuditAction.DOC_ACCEPTED, refTable = "invoices", refId = id, detail = doc.invoiceNumber))
    }

    /**
     * The document dropped: OPEN or ACCEPTED → CANCELLED. It stays on record
     * under its number (delete nothing, reverse it) and is never edited again.
     * A converted document cannot be cancelled — the step it became is the
     * live one; cancel that.
     */
    @Transaction
    suspend fun cancelDocument(id: Long, by: String? = Access.userName) {
        val doc = getInvoice(id)?.takeIf { !it.isDeleted } ?: throw DocRefused(DocRefused.Why.NOT_FOUND, "no live document $id")
        if (!DocStatus.isLive(doc.status)) throw DocRefused(DocRefused.Why.NOT_LIVE, "${doc.invoiceNumber} is ${doc.status}")
        if (setDocStatus(id, DocStatus.CANCELLED, doc.status) != 1) throw DocRefused(DocRefused.Why.NOT_LIVE, "${doc.invoiceNumber} changed under us")
        insertAudit(AuditLog(user = by, action = AuditAction.DOC_CANCELLED, refTable = "invoices", refId = id, detail = doc.invoiceNumber))
    }

    /** The one status write: only from [from], so a stale screen cannot overwrite a step another device took. Rows changed. */
    @Query("UPDATE invoices SET status = :to WHERE id = :id AND status = :from AND isDeleted = 0")
    suspend fun setDocStatus(id: Long, to: String, from: String): Int

    @Query("SELECT * FROM invoices WHERE id = :id")
    suspend fun getInvoice(id: Long): Invoice?

    /** The design the shop used on its newest document, for credit and debit notes that have no row of their own (m79). */
    @Query("SELECT templateId FROM invoices WHERE isDeleted = 0 ORDER BY id DESC LIMIT 1")
    suspend fun newestDocumentTemplate(): Int?

    /**
     * The live invoice already made from this khata sale, if any (v22). A cancelled one is not it (30 Oct 2026,
     * the review: it was returned, opened "locked", and a corrected invoice could never be made from the sale).
     */
    @Query("SELECT id FROM invoices WHERE sourceEntryId = :entryId AND isDeleted = 0 AND status <> 'CANCELLED' ORDER BY id DESC LIMIT 1")
    suspend fun invoiceForEntry(entryId: Long): Long?

    @Update
    suspend fun updateInvoice(invoice: Invoice)

    /** Only the design changes (L39, 8 Nov 2026): the row is not written back from a stale copy, so a status another device moved stays. */
    @Query("UPDATE invoices SET templateId = :templateId WHERE id = :id AND isDeleted = 0 AND status NOT IN ('CONVERTED', 'CANCELLED')")
    suspend fun setInvoiceTemplate(id: Long, templateId: Int): Int

    /** A document's design changed (22 Dec 2026, the owner's decision): EDIT_BOOK's right or a PIN, and a row. False: gone, settled or already so. */
    @Transaction
    suspend fun setInvoiceTemplateAudited(id: Long, templateId: Int, allowedBy: String? = null): Boolean {
        Access.requireAllowed(Access.Permission.EDIT_BOOK, allowedBy)
        val doc = getInvoice(id)?.takeIf { it.templateId != templateId } ?: return false
        if (setInvoiceTemplate(id, templateId) == 0) return false
        log(AuditAction.DOC_DESIGN, Access.userName, "invoices", id, doc.invoiceNumber + Access.allowedNote(allowedBy))
        return true
    }

    /**
     * Editing a saved invoice replaces its whole item list rather than
     * trying to match old rows to new ones — far simpler and safer than a
     * diff, and there is no ledger balance here for a stray extra row to
     * throw off (see the class doc on [Invoice]). The old rows are soft-
     * deleted, not hard-deleted, matching every other soft-delete in this
     * app; a crash between the two loops leaves either the full old set or
     * the full new set findable, never a partial mix, since both loops run
     * inside this one @Transaction.
     */
    @Transaction
    suspend fun updateInvoiceWithItems(invoice: Invoice, items: List<InvoiceItem>) {
        // Immutable once converted or cancelled (schema 40): the document a customer holds, or the one that
        // was stepped on, says what it said. Kind and status are not the editor's to change either — a
        // conversion is convertDocument, a status change acceptDocument/cancelDocument (lesson 52). The row's
        // uid and createdAt stay the saved row's too: the phone's editor builds the edit as a fresh Invoice,
        // whose default uid would have renamed the row for every other device (lesson 35).
        // A document binned meanwhile (another device, a stale editor) stays binned: the save is refused rather
        // than bringing it back with the editor's default isDeleted = false (30 Oct 2026, the review).
        val saved = getInvoice(invoice.id)?.takeIf { !it.isDeleted } ?: throw DocRefused(DocRefused.Why.NOT_FOUND, "no document ${invoice.id}")
        if (!DocStatus.isLive(saved.status)) throw DocRefused(DocRefused.Why.NOT_LIVE, "${saved.invoiceNumber} is ${saved.status}")
        updateInvoice(invoice.copy(kind = saved.kind, status = saved.status, sourceDocId = saved.sourceDocId, uid = saved.uid, createdAt = saved.createdAt, isDeleted = false, deletedAt = null))
        softDeleteInvoiceItems(invoice.id)
        // The whole line set is written anew, each line with a NEW uid (LiveSync rule 7). The computer's form
        // passes the lines it loaded, uids and all: inserted as they came, every edit left the binned line and
        // its live successor under one uid — a peer's change could land on the binned one and the two books'
        // fingerprints never agreed again (30 Oct 2026, the review).
        for (item in items) {
            insertInvoiceItem(item.copy(id = 0, invoiceId = invoice.id, uid = Uid.next()))
        }
        log(AuditAction.DOC_EDITED, Access.userName, "invoices", invoice.id, saved.invoiceNumber)
    }

    @Query("UPDATE invoice_items SET isDeleted = 1 WHERE invoiceId = :invoiceId")
    suspend fun softDeleteInvoiceItems(invoiceId: Long)

    @Query("SELECT * FROM invoice_items WHERE invoiceId = :invoiceId AND isDeleted = 0 ORDER BY id ASC")
    suspend fun invoiceItems(invoiceId: Long): List<InvoiceItem>

    // ---- The documents' lists (BC-1310, 15 Dec 2026, batch F2). A document's total is worked by ONE rule, InvoiceMath.totals over its live
    // lines, the editor's and the PDF's own arithmetic: the four lists below read each document with its lines (InvoiceWithLines) and make
    // the row from them (InvoiceWithLines.summary). Before, each list worked the total in SQL by a second copy of the rule that never rounded,
    // so 84.25 with 18% tax was 99.41 on the list and 99.42 on paper. The lines include binned ones (a relation cannot be filtered);
    // summary() keeps the live ones, as invoiceItems does.

    /** Every live document, newest first, each with its lines: the last-invoice card's read. */
    @Transaction
    @Query("SELECT * FROM invoices WHERE isDeleted = 0 ORDER BY invoiceDate DESC, id DESC")
    fun observeInvoicesWithLines(): Flow<List<InvoiceWithLines>>

    /** [observeInvoicesWithLines] as list rows, each total by [InvoiceMath] (BC-1310). */
    fun observeInvoices(): Flow<List<InvoiceSummary>> = observeInvoicesWithLines().map { rows -> rows.map { it.summary() } }

    /**
     * The newest [limit] documents for the list screens (23 Oct 2026, the review): the window grows as the owner scrolls ([ListWindow]),
     * each with its lines; the rows are [observeInvoices]'s, so PerfReviewTest holds the two equal.
     */
    @Transaction
    @Query("SELECT * FROM invoices WHERE isDeleted = 0 ORDER BY invoiceDate DESC, id DESC LIMIT :limit")
    fun observeInvoicePageWithLines(limit: Int): Flow<List<InvoiceWithLines>>

    /** [observeInvoicePageWithLines] as list rows (BC-1310: the total by [InvoiceMath]). */
    fun observeInvoicePage(limit: Int): Flow<List<InvoiceSummary>> = observeInvoicePageWithLines(limit).map { rows -> rows.map { it.summary() } }

    /**
     * [observeInvoicePage] for one [kind] of document (schema 40, the Documents page's kind pills), or every kind when [kind] is null — the
     * same rows and the same total, so the two lists never disagree.
     */
    @Transaction
    @Query(
        "SELECT * FROM invoices WHERE isDeleted = 0 AND (:kind IS NULL OR kind = :kind) " +
            "ORDER BY invoiceDate DESC, id DESC LIMIT :limit"
    )
    fun observeDocPageWithLines(kind: String?, limit: Int): Flow<List<InvoiceWithLines>>

    /** [observeDocPageWithLines] as list rows (BC-1310: the total by [InvoiceMath]). Both platforms' Documents lists read this. */
    fun observeDocPage(kind: String?, limit: Int): Flow<List<InvoiceSummary>> =
        observeDocPageWithLines(kind, limit).map { rows -> rows.map { it.summary() } }

    /**
     * How many live documents of [kind] the book has (every kind when null) — the Documents page's "All · N" and the assistant's
     * "all N invoices". A cancelled document is counted nowhere a count is shown (BC-1311, 15 Dec 2026, batch F2): it was never a sale.
     * The list itself still shows it, marked cancelled.
     */
    @Query("SELECT COUNT(*) FROM invoices WHERE isDeleted = 0 AND status <> 'CANCELLED' AND (:kind IS NULL OR kind = :kind)")
    fun observeDocCount(kind: String?): Flow<Int>

    /** Every document dated on or after [from], each with its lines — this month's figure on Windows. */
    @Transaction
    @Query("SELECT * FROM invoices WHERE isDeleted = 0 AND invoiceDate >= :from ORDER BY invoiceDate DESC, id DESC")
    fun observeInvoicesFromWithLines(from: Long): Flow<List<InvoiceWithLines>>

    /** [observeInvoicesFromWithLines] as list rows (BC-1310: the total by [InvoiceMath]); this month's money keeps [InvoiceSummary.isInvoiceMade] only. */
    fun observeInvoicesFrom(from: Long): Flow<List<InvoiceSummary>> =
        observeInvoicesFromWithLines(from).map { rows -> rows.map { it.summary() } }

    @Query("SELECT COUNT(*) FROM invoices WHERE isDeleted = 0")
    fun observeInvoiceCount(): Flow<Int>

    /**
     * Bins a document only while it is live (OPEN or ACCEPTED), in the DAO (lesson 52; 30 Oct 2026, the review: a
     * stale menu could bin a CONVERTED quotation and leave its sales order pointing into the bin). Rows changed.
     * Screens call [deleteDocument], which also reopens the source and writes who did it.
     */
    @Query("UPDATE invoices SET isDeleted = 1, deletedAt = :now WHERE id = :id AND isDeleted = 0 AND status IN ('OPEN', 'ACCEPTED')")
    suspend fun softDeleteInvoice(id: Long, now: Long = System.currentTimeMillis()): Int

    /** Live documents made from [sourceId] (a cancelled step still stands for the conversion). */
    @Query("SELECT COUNT(*) FROM invoices WHERE sourceDocId = :sourceId AND isDeleted = 0")
    suspend fun docsMadeFrom(sourceId: Long): Int

    /** The document made from [sourceId] and not binned, the newest if ever more than one: a chain's next real step (DocChain). */
    @Query("SELECT * FROM invoices WHERE sourceDocId = :sourceId AND isDeleted = 0 ORDER BY id DESC LIMIT 1")
    suspend fun newestMadeFrom(sourceId: Long): Invoice?

    /**
     * The owner's Delete on a document: binned only while live; the document it was made from goes back to OPEN
     * when nothing else made from it is left (a quotation whose sales order was deleted can be stepped on again,
     * instead of staying CONVERTED for good with nothing after it); one audit row. False when refused.
     */
    @Transaction
    suspend fun deleteDocument(id: Long, now: Long = System.currentTimeMillis(), by: String? = Access.userName): Boolean {
        val doc = getInvoice(id)?.takeIf { !it.isDeleted } ?: return false
        if (softDeleteInvoice(id, now) != 1) return false
        doc.sourceDocId?.let { src -> if (docsMadeFrom(src) == 0) setDocStatus(src, DocStatus.OPEN, DocStatus.CONVERTED) }
        insertAudit(AuditLog(user = by, action = AuditAction.DOC_DELETED, refTable = "invoices", refId = id, detail = doc.invoiceNumber))
        return true
    }

    /**
     * Who bought from this exact batch (bill_items row), biggest buyer first
     * (2 Oct) — for a recall, a fake batch or a crop complaint. Only live
     * sales tagged to the batch; [untaggedSalesOfProduct] says how many were
     * not, so the list is never mistaken for complete.
     */
    @Query(
        """
        SELECT p.id AS partyId, p.name AS partyName, p.phone AS phone,
               SUM(ei.quantity) AS quantity, MAX(ei.unit) AS unit, MAX(t.timestamp) AS lastAt
        FROM entry_items ei
        JOIN transactions t ON t.id = ei.entryId
        JOIN parties p ON p.id = t.partyId
        WHERE ei.billItemId = :billItemId AND t.isGiven = 1 AND t.isDeleted = 0
          AND ((p.isCustomer = 1 AND t.entryKind != 'SUPPLIER') OR t.entryKind = 'SOLD')
        GROUP BY p.id
        ORDER BY quantity DESC
        """
    )
    suspend fun buyersOfBatch(billItemId: Long): List<BatchBuyer>

    @Query(
        """
        SELECT COUNT(*) FROM entry_items ei
        JOIN transactions t ON t.id = ei.entryId
        JOIN parties p ON p.id = t.partyId
        WHERE ei.productId = :productId AND ei.billItemId IS NULL
          AND t.isGiven = 1 AND t.isDeleted = 0 AND ((p.isCustomer = 1 AND t.entryKind != 'SUPPLIER') OR t.entryKind = 'SOLD')
        """
    )
    suspend fun untaggedSalesOfProduct(productId: Long): Int

    // ---------- Company schemes (v27) ----------

    @Query("SELECT * FROM schemes WHERE isDeleted = 0 ORDER BY endDate DESC, id DESC")
    fun observeSchemes(): Flow<List<Scheme>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSchemeRow(s: Scheme): Long

    @Query("SELECT * FROM schemes WHERE id = :id")
    suspend fun schemeById(id: Long): Scheme?

    /**
     * A scheme saved, new or edited. An edit keeps the row's own uid (22 Oct
     * 2026, the review): the forms built the scheme afresh, and REPLACE gave
     * the edited row a new identity, so a book kept live on two devices got
     * a second copy of the scheme on the other one with every edit. The claim is
     * the row's own too, and one deleted meanwhile stays deleted (24 Dec 2026,
     * R6b-27, BC-3430): a form left open here put back "not received" over the
     * Rs 25,000 marked on the other device. Throws [EditRefused].
     */
    @Transaction
    suspend fun saveScheme(s: Scheme): Long {
        val now = if (s.id != 0L) schemeById(s.id) else null
        if (now?.isDeleted == true) throw EditRefused(EditRefused.Why.GONE)
        return saveSchemeRow(if (now != null) s.copy(uid = now.uid, claimedAmount = now.claimedAmount, claimedAt = now.claimedAt) else s)
    }

    @Query("UPDATE schemes SET isDeleted = 1 WHERE id = :id")
    suspend fun deleteScheme(id: Long)

    @Query("UPDATE schemes SET claimedAmount = :amount, claimedAt = :at WHERE id = :id")
    suspend fun setSchemeClaim(id: Long, amount: Double?, at: Long?)

    /** A scheme's claim marked received ([amount]) or unmarked (null), with who did it; both apps' pages ask for the PIN first. */
    @Transaction
    suspend fun setSchemeClaimAudited(id: Long, name: String, amount: Double?, at: Long? = System.currentTimeMillis(), allowedBy: String? = null) {
        setSchemeClaim(id, amount, if (amount == null) null else at)
        log(if (amount == null) AuditAction.SCHEME_UNCLAIMED else AuditAction.SCHEME_CLAIMED, Access.userName, "schemes", id,
            listOfNotNull(name.takeIf { it.isNotBlank() }, amount?.let { auditAmount(it) }).joinToString(" \u00b7 ") + Access.allowedNote(allowedBy))
    }

    /**
     * What was bought towards a scheme: from live supplier bills dated within
     * the scheme, from its supplier and/or of its company's products. By
     * value it is quantity × rate (a line with no rate adds nothing — see
     * [schemeUnpricedLines]); by quantity, the units of [unit] (or all).
     */
    @Query(
        """
        SELECT COALESCE(SUM(CASE WHEN :byValue = 1 THEN COALESCE(i.quantity * i.rate, 0) ELSE i.quantity END), 0)
        FROM bill_items i
        JOIN supplier_bills b ON b.id = i.billId
        LEFT JOIN products pr ON pr.id = i.productId
        WHERE i.isDeleted = 0 AND b.isDeleted = 0
          AND b.billDate >= :from AND b.billDate <= :to
          AND (:partyId IS NULL OR b.partyId = :partyId)
          AND (:company IS NULL OR LOWER(TRIM(pr.company)) = LOWER(TRIM(:company)))
          AND (:byValue = 1 OR :unit IS NULL OR LOWER(TRIM(i.unit)) = LOWER(TRIM(:unit)))
        """
    )
    suspend fun schemePurchased(byValue: Boolean, from: Long, to: Long, partyId: Long?, company: String?, unit: String?): Double

    @Query(
        """
        SELECT COUNT(*) FROM bill_items i
        JOIN supplier_bills b ON b.id = i.billId
        LEFT JOIN products pr ON pr.id = i.productId
        WHERE i.isDeleted = 0 AND b.isDeleted = 0 AND i.rate IS NULL
          AND b.billDate >= :from AND b.billDate <= :to
          AND (:partyId IS NULL OR b.partyId = :partyId)
          AND (:company IS NULL OR LOWER(TRIM(pr.company)) = LOWER(TRIM(:company)))
        """
    )
    suspend fun schemeUnpricedLines(from: Long, to: Long, partyId: Long?, company: String?): Int

    @Query("SELECT * FROM parties WHERE isDeleted = 0 AND isCustomer = 0 ORDER BY name")
    suspend fun suppliersOnce(): List<Party>

    @Query("SELECT * FROM schemes ORDER BY id")
    suspend fun allSchemesForBackup(): List<Scheme>

    @Query("DELETE FROM schemes")
    suspend fun wipeSchemes()

    @Insert
    suspend fun restoreSchemes(items: List<Scheme>)

    // ---------- Staff (v29) ----------

    @Query("SELECT * FROM staff WHERE isActive = 1 ORDER BY name")
    fun observeStaff(): Flow<List<Staff>>

    @Insert
    suspend fun insertStaff(staff: Staff): Long

    @Update
    suspend fun updateStaff(staff: Staff)

    @Query("SELECT * FROM staff WHERE id = :id")
    suspend fun staffById(id: Long): Staff?

    /**
     * A new staff member, unless the name is taken (null then, nothing written): the name asked and the row written in one
     * transaction (22 Dec 2026, RK-004: two clicks on Save both found the name free). With its STAFF_ADDED row.
     *
     * The staff and their pay are the owner's (Access.Permission.STAFF), and every write of them asks here too (23 Dec 2026,
     * BC-3203), as voids, returns and edits have since 23 Oct: [allowedBy] names who gave their PIN for the screen.
     * [insertStaff], [insertStaffPayment] and [updateStaff] are for a book being joined or restored, never a screen's.
     */
    @Transaction
    suspend fun saveStaffIfNameFree(staff: Staff, allowedBy: String? = null): Long? {
        Access.requireAllowed(Access.Permission.STAFF, allowedBy)
        if (staffNameTaken(staff.name)) return null
        val id = insertStaff(staff.copy(monthlySalary = Money.round(staff.monthlySalary)))
        log(AuditAction.STAFF_ADDED, Access.userName, "staff", id, StaffTrail.added(staff, allowedBy))
        return id
    }

    /**
     * A staff member's details as a form changed them: only the fields that differ between [before] (the row it opened with)
     * and [after] are written onto the row as it stands ([editParty]'s rule, RK-053). Taking somebody off the list is
     * [Staff.isActive] false. False: the row is gone. [StaffRenameRefused]: he has a shift open under the old name (H4-16),
     * which nobody could close afterwards. A person signed in now is told of the change ([Access.staffChanged], H4-19).
     */
    suspend fun editStaff(before: Staff, after: Staff, user: String? = Access.userName, allowedBy: String? = null): Boolean {
        Access.requireAllowed(Access.Permission.STAFF, allowedBy)
        val row = writeStaffEdit(before, after, user, allowedBy) ?: return false
        Access.staffChanged(row.id, row)
        return true
    }

    /** [editStaff]'s write, in one transaction with its row in Who did what; the row as it now stands, null when it is gone. */
    @Transaction
    suspend fun writeStaffEdit(before: Staff, after: Staff, user: String?, allowedBy: String? = null): Staff? {
        Access.requireAllowed(Access.Permission.STAFF, allowedBy)
        val now = staffById(before.id) ?: return null
        val row = now.copy(
            name = changed(before.name, after.name, now.name),
            phone = changed(before.phone, after.phone, now.phone),
            monthlySalary = Money.round(changed(before.monthlySalary, after.monthlySalary, now.monthlySalary)),
            isActive = changed(before.isActive, after.isActive, now.isActive),
            role = changed(before.role, after.role, now.role),
            pinHash = changed(before.pinHash, after.pinHash, now.pinHash),
            pinSalt = changed(before.pinSalt, after.pinSalt, now.pinSalt),
            commissionPercent = changed(before.commissionPercent, after.commissionPercent, now.commissionPercent)
        )
        if (row == now) return now
        if (row.name != now.name && openShiftOf(now.name) != null) throw StaffRenameRefused()
        updateStaff(row)
        log(if (now.isActive && !row.isActive) AuditAction.STAFF_REMOVED else AuditAction.STAFF_EDITED, user, "staff", row.id, StaffTrail.edited(now, row, allowedBy))
        return row
    }

    /** The marks as they are stored, a day more on each side: one made in another zone stands on another millisecond. */
    @Query("SELECT * FROM staff_attendance WHERE day >= :from - 86400000 AND day < :to + 86400000") // 24 h on purpose
    fun attendanceRowsBetween(from: Long, to: Long): Flow<List<StaffAttendance>>

    /** The marks of the days in [from, to), one a person a day, on this device's own days ([PlainDay], H3-11). */
    fun observeAttendanceBetween(from: Long, to: Long): Flow<List<StaffAttendance>> =
        attendanceRowsBetween(from, to).map { rows -> PlainDay.marks(rows).filter { it.day in from until to } }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveAttendanceRow(mark: StaffAttendance)

    @Query("SELECT * FROM staff_attendance WHERE staffId = :staffId AND (day + 43200000) / 86400000 = (:day + 43200000) / 86400000 ORDER BY uid DESC LIMIT 1") // 24 h on purpose
    suspend fun attendanceOn(staffId: Long, day: Long): StaffAttendance?

    /** A day marked; marking the same day again changes that row, keeping its id and uid (as [saveScheme]). */
    @Transaction
    suspend fun markAttendance(mark: StaffAttendance, allowedBy: String? = null) {
        Access.requireAllowed(Access.Permission.STAFF, allowedBy)
        val here = attendanceOn(mark.staffId, mark.day)
        // The same day marked in another zone too: one row is left (H3-11).
        if (here != null) clearOtherMarks(mark.staffId, mark.day, here.id)
        saveAttendanceRow(if (here != null) mark.copy(id = here.id, uid = here.uid) else mark)
    }

    @Query("DELETE FROM staff_attendance WHERE staffId = :staffId AND (day + 43200000) / 86400000 = (:day + 43200000) / 86400000 AND id != :keep") // 24 h on purpose
    suspend fun clearOtherMarks(staffId: Long, day: Long, keep: Long)

    @Query("DELETE FROM staff_attendance WHERE staffId = :staffId AND (day + 43200000) / 86400000 = (:day + 43200000) / 86400000") // 24 h on purpose
    suspend fun clearAttendanceRows(staffId: Long, day: Long)

    /** A day back to "present": its mark taken off. */
    @Transaction
    suspend fun clearAttendance(staffId: Long, day: Long, allowedBy: String? = null) {
        Access.requireAllowed(Access.Permission.STAFF, allowedBy)
        clearAttendanceRows(staffId, day)
    }

    @Query("SELECT * FROM staff_payments WHERE isDeleted = 0 AND timestamp >= :from AND timestamp < :to ORDER BY timestamp")
    fun observeStaffPaymentsBetween(from: Long, to: Long): Flow<List<StaffPayment>>

    @Insert
    suspend fun insertStaffPayment(payment: StaffPayment): Long

    /** An advance or salary paid from a screen, with its STAFF_PAID row (22 Dec 2026, H4-20). */
    @Transaction
    suspend fun insertStaffPaymentAudited(payment: StaffPayment, allowedBy: String? = null): Long {
        Access.requireAllowed(Access.Permission.STAFF, allowedBy)
        requireBookAmount(payment.amount)
        val amount = Money.round(payment.amount)
        val id = insertStaffPayment(payment.copy(amount = amount))
        log(AuditAction.STAFF_PAID, Access.userName, "staff_payments", id, auditAmount(amount) + Access.allowedNote(allowedBy))
        return id
    }

    /** One person's payments in [from, to), newest first, for the sheet that lists and corrects them (22 Dec 2026, RK-183). */
    @Query("SELECT * FROM staff_payments WHERE isDeleted = 0 AND staffId = :staffId AND timestamp >= :from AND timestamp < :to ORDER BY timestamp DESC, id DESC")
    fun staffPaymentsBetween(staffId: Long, from: Long, to: Long): Flow<List<StaffPayment>>

    @Query("SELECT * FROM staff_payments WHERE id = :id")
    suspend fun staffPaymentById(id: Long): StaffPayment?

    @Query("UPDATE staff_payments SET isDeleted = 1 WHERE id = :id AND isDeleted = 0")
    suspend fun softDeleteStaffPayment(id: Long): Int

    /** A payment written by mistake taken off (22 Dec 2026, RK-183), with who did it and how much. False: it is gone already. */
    @Transaction
    suspend fun deleteStaffPaymentAudited(id: Long, allowedBy: String? = null): Boolean {
        Access.requireAllowed(Access.Permission.STAFF, allowedBy)
        val payment = staffPaymentById(id) ?: return false
        if (softDeleteStaffPayment(id) != 1) return false
        log(AuditAction.STAFF_PAY_DELETED, Access.userName, "staff_payments", id, auditAmount(payment.amount) + Access.allowedNote(allowedBy))
        return true
    }

    @Query("SELECT * FROM staff ORDER BY id")
    suspend fun allStaffForBackup(): List<Staff>

    /**
     * The staff list as the assistant shows it (16 Nov 2026, audit T25): name, role, phone, salary, the day added and
     * whether still on the list — never the PIN's hash or salt, which [allStaffForBackup] carries for the backup only.
     * Read only; removed staff included (their names stay on old payments). Columns are named as [StaffCard]'s fields.
     */
    @Query("SELECT id, name, phone, monthlySalary, isActive, createdAt, role FROM staff ORDER BY id")
    suspend fun staffCardsOnce(): List<StaffCard>

    /** Everyone who is or was on the list, by name only: whose row or PIN an audit row speaks of (23 Dec 2026, BC-3204). */
    @Query("SELECT id, uid, name FROM staff")
    suspend fun staffNamesOnce(): List<StaffName>

    /** One staff member's name with the two ids a row may know him by. */
    data class StaffName(val id: Long, val uid: String?, val name: String)

    /** One staff row without its PIN keys, for [staffCardsOnce]. */
    data class StaffCard(
        val id: Long,
        val name: String,
        val phone: String?,
        val monthlySalary: Double,
        val isActive: Boolean,
        val createdAt: Long,
        val role: String?
    )

    /**
     * Another staff member, removed ones included, already has [name] (case
     * and edge spaces aside; 23 Oct 2026, the review): shifts, cashier rows
     * and audit rows are kept by name, so two of one name would share a drawer.
     */
    @Query("SELECT EXISTS(SELECT 1 FROM staff WHERE LOWER(TRIM(name)) = LOWER(TRIM(:name)) AND id != :exceptId)")
    suspend fun staffNameTaken(name: String, exceptId: Long = 0): Boolean

    @Query("SELECT * FROM staff_attendance ORDER BY id")
    suspend fun allAttendanceForBackup(): List<StaffAttendance>

    @Query("SELECT * FROM staff_payments ORDER BY id")
    suspend fun allStaffPaymentsForBackup(): List<StaffPayment>

    @Query("DELETE FROM staff")
    suspend fun wipeStaff()

    @Query("DELETE FROM staff_attendance")
    suspend fun wipeAttendance()

    @Query("DELETE FROM staff_payments")
    suspend fun wipeStaffPayments()

    @Insert
    suspend fun restoreStaff(items: List<Staff>)

    @Insert
    suspend fun restoreAttendance(items: List<StaffAttendance>)

    @Insert
    suspend fun restoreStaffPayments(items: List<StaffPayment>)

    // ---------- Galla milan (v26) ----------

    /**
     * The newest count made by [now] (3 Nov 2026 audit, L10): a close stamped in the future — the clock ahead, or a
     * synced computer's wrong clock — made `from > now`, and the drawer stood still at that count for days.
     */
    @Query("SELECT * FROM day_close WHERE closedAt <= :now ORDER BY day DESC, closedAt DESC LIMIT 1")
    suspend fun lastDayClose(now: Long = System.currentTimeMillis()): DayClose?

    @Query("SELECT * FROM day_close WHERE day = :day LIMIT 1")
    suspend fun dayCloseFor(day: Long): DayClose?

    /** Who wrote the newest audit row of a day close (null: the owner, or no row); read for the count's sheet (8 Nov 2026). */
    @Query("SELECT user FROM audit_log WHERE action = 'day_closed' AND refTable = 'day_close' AND refId = :id ORDER BY id DESC LIMIT 1")
    suspend fun dayCloseUser(id: Long): String?

    /** Whether a cashbook row (binned or not) was money in; null when no such row. Who did what names the direction from it. */
    @Query("SELECT isIncome FROM cashbook WHERE id = :id LIMIT 1")
    suspend fun cashIsIncome(id: Long): Boolean?

    @Query("SELECT * FROM day_close ORDER BY day DESC LIMIT 1")
    fun observeLastDayClose(): Flow<DayClose?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveDayCloseRow(close: DayClose)

    /**
     * A day closed; closing the same day again changes that row, keeping its
     * id and uid (as [saveScheme]). Its audit row is written here, in the same
     * transaction, and a second close of a day says what the first one counted
     * (22 Oct 2026, the review: the first close's figures were gone with
     * nothing but its count left anywhere).
     */
    @Transaction
    suspend fun saveDayClose(close: DayClose, user: String? = Access.userName) {
        var here = dayCloseFor(close.day)
        // A close already filed under this day that belongs to another working day (23 Oct 2026, the review:
        // before the small hours counted to the day before, Friday's 00:20 close sat under Saturday) is moved
        // to its own day when that day is free, so this close never overwrites a different stretch's count.
        // Only a close made in the small hours OF the very day it is filed under is such a one: a close saved
        // later for an earlier day (an owner closing yesterday this afternoon, a test's fixed day) stays put.
        if (here != null) {
            val own = DayCloseMath.businessDayOf(here.closedAt)
            if (own == here.day - 1 && DayCloseMath.dayOf(here.closedAt) == here.day && dayCloseFor(own) == null) {
                saveDayCloseRow(here.copy(day = own))
                here = null
            }
        }
        saveDayCloseRow(if (here != null) close.copy(id = here.id, uid = here.uid) else close)
        val said = auditAmount(close.counted) + (here?.let { " (" + auditAmount(it.counted) + " / " + auditAmount(it.difference) + ")" } ?: "")
        // A first close of the day has no row id until it is written: read it back, so the audit row points at it (8 Nov review m41).
        log(AuditAction.DAY_CLOSED, user, "day_close", here?.id ?: dayCloseFor(close.day)?.id, said)
    }

    /**
     * A closed day's count corrected (21 Dec 2026 review, L2, BC-1575): the same row keeps its id, uid, day, time and
     * figures of the books; only the count and the note change. Its audit row is DAY_COUNT_CORRECTED, in this
     * transaction, so the count sheet's "closed by" ([dayCloseUser], which reads DAY_CLOSED only) still names who
     * closed the day; who corrected it is in Who did what. A count below nought is refused here too, as the close form
     * refuses it (the screens' check is a courtesy, this one the guarantee). False: no such close, nothing written.
     */
    @Transaction
    suspend fun correctDayClose(id: Long, counted: Double, note: String?, user: String? = Access.userName): Boolean {
        require(counted.isFinite() && counted >= 0.0) { "a count below nought" }
        val old = dayCloseById(id) ?: return false
        saveDayCloseRow(old.copy(counted = counted, note = note))
        log(AuditAction.DAY_COUNT_CORRECTED, user, "day_close", id,
            auditAmount(counted) + " (" + auditAmount(old.counted) + " / " + auditAmount(old.difference) + ")")
        return true
    }

    @Query("SELECT * FROM day_close WHERE id = :id LIMIT 1")
    suspend fun dayCloseById(id: Long): DayClose?

    @Query("SELECT COALESCE(SUM(amount), 0) FROM cashbook WHERE isDeleted = 0 AND isIncome = :income AND timestamp > :from AND timestamp <= :to")
    suspend fun cashbookTotalBetween(income: Boolean, from: Long, to: Long): Double

    /**
     * Cashbook money that moved in CASH, for the drawer count (v32): rows
     * with no method (every row written before v32, and any the owner did
     * not mark) count as cash, as they always have; a row marked bank, online
     * or cheque (a walk-in's transfer at the counter) is not in the drawer.
     */
    @Query("SELECT COALESCE(SUM(amount), 0) FROM cashbook WHERE isDeleted = 0 AND isIncome = :income AND (paymentMethod IS NULL OR paymentMethod = 'cash') AND timestamp > :from AND timestamp <= :to")
    suspend fun cashbookCashBetween(income: Boolean, from: Long, to: Long): Double

    /**
     * Khata money that moved in CASH (only entries marked Cash; unmarked ones are not guessed) — [KhataMoney.countsInDrawer]
     * in SQL. A supplier's "I got" is goods taken on credit, never cash received (8 Nov 2026 review, C2: both forms used to
     * pre-tick Cash for it): money IN counts a customer's entries, so old rows marked Cash by that default read right with
     * no change to the rows themselves — plus a supplier's "I got" the owner called Money on the form (17 Nov 2026, T43:
     * [EntryKind.MONEY], which no row written before carries), so cash a supplier handed back is in the drawer.
     */
    @Query("SELECT COALESCE(SUM(amount), 0) FROM transactions WHERE isDeleted = 0 AND partyId NOT IN (SELECT id FROM parties WHERE isDeleted = 1) AND isGiven = :given AND paymentMethod = 'cash' " +
        "AND (:given = 1 OR entryKind IN ('MONEY', 'PAID') OR partyId IN (SELECT id FROM parties WHERE isCustomer = 1)) AND timestamp > :from AND timestamp <= :to")
    suspend fun khataCashBetween(given: Boolean, from: Long, to: Long): Double

    /**
     * A supplier's "I got" rows that still carry Cash from the form's old default (before 8 Nov 2026, the C2 cause):
     * goods or an opening, not MONEY or PAID, and not the paired cash of a cash sale (that one is real cash). Read for
     * [changePartyType].
     */
    @Query("SELECT * FROM transactions WHERE partyId = :partyId AND isGiven = 0 AND paymentMethod = 'cash' " +
        "AND entryKind NOT IN ('MONEY', 'PAID') AND pairedEntryId IS NULL ORDER BY id")
    suspend fun staleSupplierCashRows(partyId: Long): List<LedgerEntry>

    /**
     * What a customer paid: the rows [customerReceivedBetween] counts, his "I got" with no goods and no bill. Read for
     * [changePartyType] when he is made a supplier (BC-1578, BC-2900). [LiveSync] and [BookMerge] ask the same of a row that lands on
     * an account made a supplier on the other device.
     */
    @Query("SELECT * FROM transactions WHERE partyId = :partyId AND isGiven = 0 AND entryKind = 'NORMAL' " +
        "AND NOT EXISTS (SELECT 1 FROM entry_items i WHERE i.entryId = transactions.id) " +
        "AND NOT EXISTS (SELECT 1 FROM supplier_bills b WHERE b.ledgerEntryId = transactions.id) ORDER BY id")
    suspend fun customerMoneyRows(partyId: Long): List<LedgerEntry>

    @Query("UPDATE transactions SET paymentMethod = NULL WHERE id = :id")
    suspend fun clearEntryMethod(id: Long)

    /**
     * What was sold to a customer, and the goods he brought back, marked [EntryKind.SOLD] as he is made a supplier (BC-2624):
     * every row of his the sale figures count now, in the bin too. Not a loan, an opening balance or a return's refund, and
     * not goods bought from him on a bill, nor such a bill's payment (BC-3101). [LiveSync] and [BookMerge] ask the same of a row that lands on his account later.
     */
    @Query("UPDATE transactions SET entryKind = 'SOLD' WHERE partyId = :partyId AND entryKind = 'NORMAL' AND isQarzeHasna = 0 " +
        "AND id NOT IN (SELECT refundEntryId FROM sale_returns WHERE refundEntryId IS NOT NULL) " +
        "AND ((isGiven = 1 AND (pairedEntryId IS NULL OR pairedEntryId NOT IN (SELECT ledgerEntryId FROM supplier_bills WHERE ledgerEntryId IS NOT NULL))) " +
        "OR (isGiven = 0 AND EXISTS (SELECT 1 FROM entry_items i WHERE i.entryId = transactions.id) " +
        "AND NOT EXISTS (SELECT 1 FROM supplier_bills b WHERE b.ledgerEntryId = transactions.id)))")
    suspend fun keepSoldRows(partyId: Long): Int

    /**
     * What was given to him and could be a sale or a payment, by the owner's word only: his "I gave" rows with no mark yet. Not a
     * loan, an opening balance or a return's refund; not a counter ticket or a cash sale with its cash, which are sales; not a
     * bill, a cheque or an instalment, which say what they are. In the bin too ([givenBeforeTypeChange] counts the live ones).
     */
    @Query("UPDATE transactions SET entryKind = :kind WHERE partyId = :partyId AND isGiven = 1 AND entryKind = 'NORMAL' AND isQarzeHasna = 0 " +
        "AND saleId IS NULL AND pairedEntryId IS NULL " +
        "AND id NOT IN (SELECT ledgerEntryId FROM sales WHERE ledgerEntryId IS NOT NULL) " +
        "AND id NOT IN (SELECT refundEntryId FROM sale_returns WHERE refundEntryId IS NOT NULL) " +
        "AND id NOT IN (SELECT ledgerEntryId FROM supplier_bills WHERE ledgerEntryId IS NOT NULL) " +
        "AND id NOT IN (SELECT ledgerEntryId FROM cheques WHERE ledgerEntryId IS NOT NULL) " +
        "AND id NOT IN (SELECT ledgerEntryId FROM installments WHERE ledgerEntryId IS NOT NULL)")
    suspend fun markGivenBefore(partyId: Long, kind: String): Int

    /** The live rows [markGivenBefore] would mark, counted and summed: what the one question at a type change says (BC-2904). */
    @Query("SELECT COUNT(*) AS count, COALESCE(SUM(amount), 0) AS total FROM transactions WHERE partyId = :partyId AND isDeleted = 0 AND isGiven = 1 AND entryKind = 'NORMAL' AND isQarzeHasna = 0 " +
        "AND saleId IS NULL AND pairedEntryId IS NULL " +
        "AND id NOT IN (SELECT ledgerEntryId FROM sales WHERE ledgerEntryId IS NOT NULL) " +
        "AND id NOT IN (SELECT refundEntryId FROM sale_returns WHERE refundEntryId IS NOT NULL) " +
        "AND id NOT IN (SELECT ledgerEntryId FROM supplier_bills WHERE ledgerEntryId IS NOT NULL) " +
        "AND id NOT IN (SELECT ledgerEntryId FROM cheques WHERE ledgerEntryId IS NOT NULL) " +
        "AND id NOT IN (SELECT ledgerEntryId FROM installments WHERE ledgerEntryId IS NOT NULL)")
    suspend fun givenBeforeTypeChange(partyId: Long): GivenBefore

    /** Money he handed back while a supplier ([EntryKind.MONEY]), live: said in the question, as a yes counts it as received (BC-2904). */
    @Query("SELECT COALESCE(SUM(amount), 0) FROM transactions WHERE partyId = :partyId AND isDeleted = 0 AND isGiven = 0 AND entryKind = 'MONEY'")
    suspend fun moneyBackBefore(partyId: Long): Double

    @Query("UPDATE transactions SET entryKind = 'PAID' WHERE partyId = :partyId AND isGiven = 0 AND entryKind = 'MONEY'")
    suspend fun countMoneyBack(partyId: Long): Int

    /**
     * Goods got from a man whose "sales" the owner says were none: bought from him, not a sale taken back. Not the counter's own
     * returns, which came back from its tickets.
     */
    @Query("UPDATE transactions SET entryKind = 'SUPPLIER' WHERE partyId = :partyId AND isGiven = 0 AND entryKind = 'NORMAL' AND isQarzeHasna = 0 " +
        "AND EXISTS (SELECT 1 FROM entry_items i WHERE i.entryId = transactions.id) " +
        "AND id NOT IN (SELECT ledgerEntryId FROM sale_returns WHERE ledgerEntryId IS NOT NULL)")
    suspend fun keepBoughtRows(partyId: Long): Int

    /**
     * Everything written on his account while he was a supplier, marked [EntryKind.SUPPLIER] as he is made a customer (BC-2904), in
     * the bin too: payments to him, goods sent back to him and goods he gave stay out of sales, sales taken back and money
     * received; so does the payment of a bill paid as it came, which is half of a pair with the bill. Not what is a customer's
     * by its own record: a counter ticket and its money, a cash sale with its cash, a return. [LiveSync] and [BookMerge] ask the same of a row that lands on his account later.
     */
    @Query("UPDATE transactions SET entryKind = 'SUPPLIER' WHERE partyId = :partyId AND entryKind = 'NORMAL' " +
        "AND saleId IS NULL AND (pairedEntryId IS NULL OR pairedEntryId IN (SELECT ledgerEntryId FROM supplier_bills WHERE ledgerEntryId IS NOT NULL)) " +
        "AND id NOT IN (SELECT ledgerEntryId FROM sales WHERE ledgerEntryId IS NOT NULL) " +
        "AND id NOT IN (SELECT ledgerEntryId FROM sale_payments WHERE ledgerEntryId IS NOT NULL) " +
        "AND id NOT IN (SELECT refundEntryId FROM sale_returns WHERE refundEntryId IS NOT NULL) " +
        "AND id NOT IN (SELECT ledgerEntryId FROM sale_returns WHERE ledgerEntryId IS NOT NULL)")
    suspend fun keepSupplierRows(partyId: Long): Int

    /** What the last change of his type wrote in Who did what ("supplier", "customer:sale"), or null: [TypeAnswer.of] reads it. */
    @Query("SELECT detail FROM audit_log WHERE action = 'party_type_changed' AND refTable = 'parties' AND refId = :partyId ORDER BY id DESC LIMIT 1")
    suspend fun lastTypeChange(partyId: Long): String?

    /**
     * A party made a customer or a supplier (21 Dec 2026 review, L1, BC-1577), with its PARTY_TYPE_CHANGED row, in one
     * transaction. The drawer ([khataCashBetween]) counts an "I got" as cash for a customer, or for a supplier only when
     * it is MONEY; a supplier's old goods "I got" rows stored as Cash by the old default would, once he is a customer,
     * have counted as cash in on days already closed. So when a supplier becomes a customer, those rows
     * ([staleSupplierCashRows]) lose the method, each with an ENTRY_EDITED row (its amount). Binned rows too, so a
     * restore from the bin cannot bring the stale Cash back.
     *
     * The other way (BC-1578, the owner, 22 Dec 2026): what a customer paid stays money received once he is a supplier. His
     * payments ([customerMoneyRows]) are marked [EntryKind.PAID], which the drawer and money received count whatever he is
     * (BC-2900), each with an ENTRY_KIND_CHANGED row; left as they were, they fell out of the cash-in of days already closed.
     * Made a customer again they keep the mark, and are counted once.
     *
     * And what was sold to him stays sold (BC-2624, the owner, 23 Dec 2026): [keepSoldRows]. The type change's own row in Who did
     * what stands for these marks; no amount, date or balance moves. And a supplier made a customer: what was written while
     * he was one stays a supplier's ([keepSupplierRows], BC-2904), so no old payment to him turns into a sale.
     *
     * [answer] is the owner's word on what was given to him before ([givenBeforeTypeChange], asked once by both platforms):
     * a sale ([TypeAnswer.SALE]: those rows are sales, and money he handed back is money received), or a payment
     * ([TypeAnswer.PAYMENT]: they are no sales, and goods got from him are no sale taken back). With no answer nothing in the
     * figures of the past moves.
     *
     * Nothing else of the money changes. Returns how many rows were changed, or null when the party is gone or already of
     * that type (nothing written).
     */
    @Transaction
    suspend fun changePartyType(partyId: Long, toCustomer: Boolean, user: String? = Access.userName, answer: TypeAnswer = TypeAnswer.KEEP): Int? {
        val party = getParty(partyId) ?: return null
        if (party.isCustomer == toCustomer) return null
        updateParty(party.copy(isCustomer = toCustomer))
        log(AuditAction.PARTY_TYPE_CHANGED, user, "parties", partyId, (if (toCustomer) "customer" else "supplier") + answer.said)
        if (!toCustomer) {
            if (answer == TypeAnswer.PAYMENT) { markGivenBefore(partyId, EntryKind.SUPPLIER); keepBoughtRows(partyId) }
            keepSoldRows(partyId)
            val paid = customerMoneyRows(partyId)
            for (e in paid) {
                writeEntryKind(e.id, EntryKind.PAID)
                log(AuditAction.ENTRY_KIND_CHANGED, user, "transactions", e.id, EntryKind.auditDetail(EntryKind.NORMAL, EntryKind.PAID))
            }
            return paid.size
        }
        val stale = staleSupplierCashRows(partyId)
        for (e in stale) {
            clearEntryMethod(e.id)
            log(AuditAction.ENTRY_EDITED, user, "transactions", e.id, auditAmount(e.amount))
        }
        if (answer == TypeAnswer.SALE) { markGivenBefore(partyId, EntryKind.SOLD); countMoneyBack(partyId) }
        keepSupplierRows(partyId)
        return stale.size
    }

    /**
     * Cash that left the drawer with no cashbook or khata row of its own (3 Nov 2026 audit, M03): supplier bills
     * paid in cash on the spot (a cash bill writes no khata entry) and staff advances and salary. Left out, every
     * day the shop paid from the drawer read as a shortage at Close the day. By when each was written. A binned supplier's
     * cash bill is not counted, as the day book's bills paid ([cashBillsBetween]) and his binned khata payments are not (BC-1141).
     */
    @Query(
        "SELECT COALESCE((SELECT SUM(b.totalAmount) FROM supplier_bills b WHERE b.isDeleted = 0 AND b.isPaidInFull = 1 AND b.ledgerEntryId IS NULL " +
            "AND (b.partyId IS NULL OR b.partyId NOT IN (SELECT id FROM parties WHERE isDeleted = 1)) " +
            "AND b.createdAt > :from AND b.createdAt <= :to), 0) + " +
        "COALESCE((SELECT SUM(amount) FROM staff_payments WHERE isDeleted = 0 AND timestamp > :from AND timestamp <= :to), 0)"
    )
    suspend fun billsAndStaffCashBetween(from: Long, to: Long): Double

    /** Staff advances and salary paid in (from, to]: a cost of the month for profit (3 Nov 2026 audit, M03). */
    @Query("SELECT COALESCE(SUM(amount), 0) FROM staff_payments WHERE isDeleted = 0 AND timestamp > :from AND timestamp <= :to")
    suspend fun staffPaidBetween(from: Long, to: Long): Double

    @Query("SELECT * FROM day_close ORDER BY day")
    suspend fun allDayClosesForBackup(): List<DayClose>

    @Query("DELETE FROM day_close")
    suspend fun wipeDayCloses()

    @Insert
    suspend fun restoreDayCloses(items: List<DayClose>)

    @Query("UPDATE entry_items SET crop = :crop, pest = :pest, dose = :dose WHERE id = :id")
    suspend fun setLineAdvice(id: Long, crop: String?, pest: String?, dose: String?)

    /** A goods line's advice with its entry's ENTRY_EDITED row, in one transaction (21 Dec 2026 review, L3, BC-1576). */
    @Transaction
    suspend fun setLineAdviceAudited(id: Long, entryId: Long?, crop: String?, pest: String?, dose: String?, user: String? = Access.userName) {
        setLineAdvice(id, crop, pest, dose)
        log(AuditAction.ENTRY_EDITED, user, "transactions", entryId, "advice")
    }

    /**
     * Every live batch in the shop, of every product, as its bill wrote it: what came, not what is left
     * (Marhala 3, 25 Oct 2026). What is left of each is the one rule's ([Fefo.register], [Fefo.allLots]):
     * the register, Expiry, the bell and the counter all read it, so no query here subtracts anything
     * ([InspectorBatch.soldFromBatch] is 0). Until then this query took off the tagged khata and walk-in
     * sales in the same unit only, so a batch written off, returned or sold in packs still showed its stock.
     *
     * The product columns come from a LEFT JOIN, so a bill line that was never
     * linked to a product row still appears — with its own typed
     * [InspectorBatch.productName] and empty compliance columns. Dropping
     * those lines would understate the stock on a compliance document, which
     * is the one place understating it is dangerous.
     *
     * Ordered by product, then soonest expiry: the order it gets read aloud
     * from, product by product, with the oldest stock of each first.
     */
    @Query(
        """
        SELECT i.id AS itemId, i.productId AS productId,
               COALESCE(pr.name, i.productName) AS productName,
               pr.company AS company, pr.productType AS productType,
               pr.technicalName AS technicalName,
               pr.registrationNumber AS registrationNumber,
               pr.formulation AS formulation,
               i.batchNumber AS batchNumber, i.expiryDate AS expiryDate,
               i.quantity AS quantity, i.unit AS unit, i.rate AS rate,
               0.0 AS soldFromBatch,
               p.name AS partyName, b.billNumber AS billNumber, b.billDate AS billDate
        FROM bill_items i
        JOIN supplier_bills b ON b.id = i.billId
        JOIN parties p ON p.id = b.partyId
        LEFT JOIN products pr ON pr.id = i.productId
        WHERE i.isDeleted = 0 AND b.isDeleted = 0
        ORDER BY productName COLLATE NOCASE ASC,
                 CASE WHEN i.expiryDate IS NULL THEN 1 ELSE 0 END ASC,
                 i.expiryDate ASC
        """
    )
    suspend fun batchRowsOnce(): List<InspectorBatch>

    /**
     * The sales register for a period — every "I Gave" ledger entry that
     * carried goods, between two dates.
     *
     * The WHERE clause is the whole definition of "a sale" and must not drift
     * from [SaleRegisterRow]'s own words: given (isGiven = 1), not a benevolent
     * loan (isQarzeHasna = 0), to a customer (22 Dec 2026, H5-02: goods sent back
     * to a supplier are no sale), and actually carrying goods — a quantity was
     * written OR a product was linked. A bare cash "I Gave" is money leaving,
     * not a sale, and counting it would inflate a signed compliance total.
     *
     * Product columns come from a LEFT JOIN, so a sale typed as free text before
     * products existed still appears, under its typed [itemName] with empty
     * compliance columns. The batch, where the sale was tagged to one, rides
     * along from the bill line it came out of.
     *
     * Bounds are inclusive on both ends; the caller passes start-of-day and
     * end-of-day so a report titled with two dates contains both of them whole.
     *
     * One row per goods LINE (from v20). The amount column is the entry's own
     * amount when the entry has a single line — exactly what it printed
     * before lines existed — and the line's quantity × rate when it has
     * several, so no entry's money is printed twice.
     */
    @Query(
        """
        SELECT t.timestamp AS date, t.entryNumber AS refNumber,
               p.name AS partyName,
               COALESCE(pr.name, ei.itemName) AS itemName,
               bi.batchNumber AS batchNumber,
               ei.quantity AS quantity, ei.unit AS unit,
               CASE WHEN (SELECT COUNT(*) FROM entry_items c WHERE c.entryId = t.id) = 1
                    THEN t.amount
                    ELSE COALESCE(ROUND(ei.quantity * ei.rate, :scale), 0)
               END AS amount,
               pr.company AS company, pr.registrationNumber AS registrationNumber
        FROM entry_items ei
        JOIN transactions t ON t.id = ei.entryId
        JOIN parties p ON p.id = t.partyId
        LEFT JOIN products pr ON pr.id = ei.productId
        LEFT JOIN bill_items bi ON bi.id = ei.billItemId
        WHERE t.isDeleted = 0 AND p.isDeleted = 0 AND ((p.isCustomer = 1 AND t.entryKind = 'NORMAL') OR t.entryKind = 'SOLD') AND t.isGiven = 1 AND t.isQarzeHasna = 0
          AND (ei.quantity IS NOT NULL OR ei.productId IS NOT NULL)
          AND t.timestamp >= :from AND t.timestamp <= :to
        ORDER BY t.timestamp ASC, t.id ASC, ei.lineNo ASC, ei.id ASC
        """
    )
    suspend fun salesRegister(from: Long, to: Long, scale: Int): List<SaleRegisterRow>

    /**
     * The purchase register for a period — every supplier-bill line, item by
     * item, between two dates.
     *
     * One row per bill line, not per bill: the register is read batch by batch,
     * and the bill header (number, date, supplier) rides along on each of its
     * lines so nothing has to be married back together on screen. Deleted bills
     * and deleted lines are both excluded.
     *
     * Dated by the bill's own [SupplierBill.billDate], the date the goods came
     * in, not the day the row was typed — a dealer entering last week's bill
     * today expects it under last week. A binned supplier's bills are not
     * listed, as the Bills screen and the sales register leave a binned
     * party out (BC-1141, 15 Dec 2026).
     */
    @Query(
        """
        SELECT b.billDate AS date, b.billNumber AS billNumber, b.id AS billId,
               p.name AS supplierName,
               COALESCE(pr.name, i.productName) AS itemName,
               i.batchNumber AS batchNumber, i.expiryDate AS expiryDate,
               i.quantity AS quantity, i.unit AS unit, i.rate AS rate,
               pr.company AS company, pr.registrationNumber AS registrationNumber
        FROM bill_items i
        JOIN supplier_bills b ON b.id = i.billId
        JOIN parties p ON p.id = b.partyId
        LEFT JOIN products pr ON pr.id = i.productId
        WHERE i.isDeleted = 0 AND b.isDeleted = 0
          AND (b.partyId IS NULL OR b.partyId NOT IN (SELECT id FROM parties WHERE isDeleted = 1))
          AND b.billDate >= :from AND b.billDate <= :to
        ORDER BY b.billDate ASC, b.id ASC, i.id ASC
        """
    )
    suspend fun purchaseRegister(from: Long, to: Long): List<PurchaseRegisterRow>

    /** The same bills as [purchaseRegister], one row a bill with its own total; a bill with no lines too. */
    @Query(
        """
        SELECT b.billDate AS date, b.billNumber AS billNumber, b.id AS billId, p.name AS supplierName, b.totalAmount AS total
        FROM supplier_bills b JOIN parties p ON p.id = b.partyId
        WHERE b.isDeleted = 0 AND (b.partyId IS NULL OR b.partyId NOT IN (SELECT id FROM parties WHERE isDeleted = 1))
          AND b.billDate >= :from AND b.billDate <= :to
        ORDER BY b.billDate ASC, b.id ASC
        """
    )
    suspend fun purchaseBillTotals(from: Long, to: Long): List<PurchaseBillTotal>

    /** Goods sent back to a supplier (his "I gave" with goods), one row an entry at the entry's own amount. */
    @Query(
        """
        SELECT t.timestamp AS date, t.entryNumber AS billNumber, t.id AS billId, p.name AS supplierName, t.amount AS total
        FROM transactions t JOIN parties p ON p.id = t.partyId
        WHERE t.isDeleted = 0 AND p.isDeleted = 0 AND ((p.isCustomer = 0 AND t.entryKind = 'NORMAL') OR t.entryKind = 'SUPPLIER') AND t.isGiven = 1 AND t.isQarzeHasna = 0
          AND EXISTS (SELECT 1 FROM entry_items ei WHERE ei.entryId = t.id AND (ei.quantity IS NOT NULL OR ei.productId IS NOT NULL))
          AND t.timestamp >= :from AND t.timestamp <= :to
        ORDER BY t.timestamp ASC, t.id ASC
        """
    )
    suspend fun sentBackTotals(from: Long, to: Long): List<PurchaseBillTotal>

    /**
     * The purchase register's rows (22 Dec 2026, H5-02), as [registerSales] is the sales register's: every bill line, after
     * each bill the difference between its total and its lines ([difference]; [noItems] for a bill written with no lines, which
     * was missing altogether), and goods sent back to a supplier taken off ([sentBack]). Its total is then what the bills came
     * to less what went back. The added rows carry their money as one unit's rate; a row sent back is minus one and has the
     * entry's number, and its billId is the entry's with a minus, so it never opens a bill.
     */
    suspend fun registerPurchases(from: Long, to: Long, difference: String, noItems: String, sentBack: String): List<PurchaseRegisterRow> {
        val lines = purchaseRegister(from, to).groupBy { it.billId }
        fun money(b: PurchaseBillTotal, item: String, quantity: Double, rate: Double, id: Long = b.billId) = PurchaseRegisterRow(
            date = b.date, billNumber = b.billNumber, billId = id, supplierName = b.supplierName, itemName = item, batchNumber = null,
            expiryDate = null, quantity = quantity, unit = null, rate = rate, company = null, registrationNumber = null
        )
        val bought = purchaseBillTotals(from, to).flatMap { b ->
            val own = lines[b.billId].orEmpty()
            val gap = LineMath.round(b.total - own.sumOf { LineMath.lineTotal(it.quantity, it.rate) ?: 0.0 })
            if (Money.isZero(gap)) own else own + money(b, if (own.isEmpty()) noItems else difference, 1.0, gap)
        }
        return (bought + sentBackTotals(from, to).map { money(it, sentBack, -1.0, it.total, -it.billId) }).sortedBy { it.date }
    }

    @Query(
        """
        SELECT i.id AS itemId, i.productName AS productName, i.batchNumber AS batchNumber, i.expiryDate AS expiryDate,
               b.billDate AS billDate, i.quantity AS quantity, i.unit AS unit, p.name AS partyName, b.billNumber AS billNumber
        FROM bill_items i
        JOIN supplier_bills b ON b.id = i.billId
        JOIN parties p ON p.id = b.partyId
        WHERE i.isDeleted = 0 AND b.isDeleted = 0
          AND i.batchNumber LIKE '%' || :pattern || '%' ESCAPE '!'
        ORDER BY b.billDate DESC, i.id DESC
        """
    )
    suspend fun traceBatchRows(pattern: String): List<TraceRow>

    /**
     * A batch number back to its bill (the quantity is the one BOUGHT, never what is left), with what the trace promises (22 Dec 2026, RK-151): the day it was bought, and no expiry said as none.
     * The search is what was typed, in any digits (H5-15): "_" and "%" are letters of a batch number here, not signs.
     */
    suspend fun traceBatch(query: String): List<TraceRow> =
        traceBatchRows(Digits.toLatin(query.trim()).replace("!", "!!").replace("%", "!%").replace("_", "!_"))

    // Backup coverage — a restore that dropped bills would lose the batch
    // records the dealer may legally need.

    @Query("SELECT * FROM supplier_bills")
    suspend fun allBillsForBackup(): List<SupplierBill>

    @Query("SELECT * FROM bill_items")
    suspend fun allBillItemsForBackup(): List<BillItem>

    @Query("DELETE FROM bill_items")
    suspend fun wipeBillItems()

    @Query("DELETE FROM supplier_bills")
    suspend fun wipeBills()

    @Insert
    suspend fun restoreBills(items: List<SupplierBill>)

    @Insert
    suspend fun restoreBillItems(items: List<BillItem>)

    // ---------- Products ----------
    //
    // The master list goods are tied to. Everything here is soft-delete aware
    // in the same way the rest of the app is: a product is never removed, so
    // an entry pointing at it can never be left pointing at nothing.

    @Query("SELECT * FROM products WHERE isDeleted = 0 ORDER BY name COLLATE NOCASE")
    fun observeProducts(): Flow<List<Product>>

    /**
     * The same list as [observeProducts], taken once.
     *
     * A report is a snapshot by definition — it is built, written to a file and
     * handed over, and a Flow that kept firing afterwards would have nothing
     * left to update. Every other report in this app reads through a ...Once()
     * query for exactly that reason; this is the products one.
     */
    @Query("SELECT * FROM products WHERE isDeleted = 0 ORDER BY name COLLATE NOCASE")
    suspend fun productsOnce(): List<Product>

    @Query("SELECT * FROM products WHERE id = :id")
    suspend fun productById(id: Long): Product?

    /** Exact identity. Deleted rows included on purpose — see [findOrCreateProduct]. */
    @Query("SELECT * FROM products WHERE nameKey = :key LIMIT 1")
    suspend fun productByKey(key: String): Product?

    /**
     * The product a name typed on a form IS: on the list now (R2a-12, BC-3109). A removed one is none, so "Add to products" is
     * offered, which brings it back ([findOrCreateProduct]); tied to a removed row, goods sold never showed in Stock.
     */
    suspend fun liveProductByName(name: String): Product? = productByKey(ProductName.key(name))?.takeIf { !it.isDeleted }

    @Insert
    suspend fun insertProduct(product: Product): Long

    @Update
    suspend fun updateProduct(product: Product)

    /**
     * A product's details as a form changed them: only the fields that differ between [before] (the row it opened with) and
     * [after], onto the row as it stands ([editParty]'s rule, 22 Dec 2026, RK-053: an open form brought back an old price
     * over one that had arrived). The name's search keys follow the name. False: the product is gone or removed.
     * EDIT_BOOK's right or a PIN ([allowedBy], the owner's yes 22 Dec 2026), and one row naming the product and who allowed it.
     */
    @Transaction
    suspend fun editProduct(before: Product, after: Product, user: String? = Access.userName, allowedBy: String? = null,
                            /** Its changed prices in words, "" for none: PRICE_CHANGED's row, in this transaction (R6a-51). */
                            prices: String = ""): Boolean {
        Access.requireAllowed(Access.Permission.EDIT_BOOK, allowedBy)
        val now = productById(before.id)?.takeIf { !it.isDeleted } ?: return false
        val name = changed(before.name, after.name, now.name)
        val row = now.copy(
            name = name,
            nameKey = if (name == now.name) now.nameKey else ProductName.key(name),
            normalisedName = if (name == now.name) now.normalisedName else ProductName.normalised(name),
            category = changed(before.category, after.category, now.category),
            defaultUnit = changed(before.defaultUnit, after.defaultUnit, now.defaultUnit),
            company = changed(before.company, after.company, now.company),
            productType = changed(before.productType, after.productType, now.productType),
            formulation = changed(before.formulation, after.formulation, now.formulation),
            registrationNumber = changed(before.registrationNumber, after.registrationNumber, now.registrationNumber),
            technicalName = changed(before.technicalName, after.technicalName, now.technicalName),
            salePrice = changed(before.salePrice, after.salePrice, now.salePrice),
            creditPrice = changed(before.creditPrice, after.creditPrice, now.creditPrice),
            note = changed(before.note, after.note, now.note),
            barcode = changed(before.barcode, after.barcode, now.barcode),
            costPrice = changed(before.costPrice, after.costPrice, now.costPrice),
            lowStockLevel = changed(before.lowStockLevel, after.lowStockLevel, now.lowStockLevel),
            packUnit = changed(before.packUnit, after.packUnit, now.packUnit),
            packSize = changed(before.packSize, after.packSize, now.packSize),
            packPrice = changed(before.packPrice, after.packPrice, now.packPrice),
            taxRate = changed(before.taxRate, after.taxRate, now.taxRate),
            parentId = changed(before.parentId, after.parentId, now.parentId),
            variant = changed(before.variant, after.variant, now.variant),
            otherNames = changed(before.otherNames, after.otherNames, now.otherNames),
            isService = changed(before.isService, after.isService, now.isService),
            wholesalePrice = changed(before.wholesalePrice, after.wholesalePrice, now.wholesalePrice),
            dealerPrice = changed(before.dealerPrice, after.dealerPrice, now.dealerPrice),
            warrantyMonths = changed(before.warrantyMonths, after.warrantyMonths, now.warrantyMonths)
        )
        if (row != now) {
            updateProduct(row)
            log(AuditAction.PRODUCT_EDITED, user, "products", now.id, row.name + Access.allowedNote(allowedBy))
        }
        if (prices.isNotEmpty()) log(AuditAction.PRICE_CHANGED, user, "products", now.id, row.name + ": " + prices + Access.allowedNote(allowedBy))
        return true
    }

    @Query("UPDATE products SET isDeleted = 0, deletedAt = NULL WHERE id = :id")
    suspend fun restoreProduct(id: Long)

    /**
     * The one way a product should ever be created from a typed name.
     *
     * Written as a transaction rather than left to each caller, because the
     * unique index on nameKey turns a race into a crash: two screens saving
     * "Urea" at the same moment would have one of them throw. Here the lookup
     * and the insert cannot be separated.
     *
     * A name that matches a DELETED product brings that product back rather
     * than inserting a second one. Inserting would fail on the unique index,
     * and even if it did not, the owner asking for "Urea" after having removed
     * "Urea" means the one they had, with its history still attached.
     */
    @Transaction
    suspend fun findOrCreateProduct(
        name: String,
        category: String? = null,
        defaultUnit: String? = null
    ): Product {
        val key = ProductName.key(name)
        val existing = productByKey(key) ?: ProductName.oldKey(name)?.let { productByKey(it) }
        if (existing != null) {
            if (existing.isDeleted) {
                restoreProduct(existing.id)
                return existing.copy(isDeleted = false, deletedAt = null)
            }
            return existing
        }
        val fresh = Product(
            name = name.trim(),
            nameKey = key,
            normalisedName = ProductName.normalised(name),
            category = category,
            defaultUnit = defaultUnit
        )
        val id = insertProduct(fresh)
        // A product made by naming it on an entry or a bill is written in Who did what (17 Nov 2026, the owner's yes:
        // anyone at the counter may add one, and the log says who did).
        log(AuditAction.PRODUCT_ADDED, Access.userName, "products", id, fresh.name)
        return fresh.copy(id = id)
    }

    /**
     * A product the owner made himself, from the Products screen's Add (30 Oct 2026: the
     * phone could make one only by naming it on a bill or an entry, so the counter, which
     * sells only products, found nothing in a new book).
     *
     * One transaction, as [findOrCreateProduct] is: the name and the barcode are checked and
     * the row written with nothing between them. A live product of the same name or barcode is
     * refused and named; a DELETED one of the same name comes back with what was typed,
     * keeping its id, uid and first day, so the goods it was tied to are tied to it still and
     * the other device meets the same row (lesson 35).
     */
    @Transaction
    suspend fun addProduct(product: Product, allowedBy: String? = null): ProductAdd {
        val key = ProductName.key(product.name)
        val existing = productByKey(key) ?: ProductName.oldKey(product.name)?.let { productByKey(it) }
        if (existing != null && !existing.isDeleted) return ProductAdd.NameTaken(existing.name)
        val code = product.barcode?.trim()?.takeIf { it.isNotEmpty() }
        if (code != null) productByBarcode(code)?.let { if (it.id != existing?.id) return ProductAdd.BarcodeTaken(it.name) }
        val row = product.copy(
            name = product.name.trim(),
            nameKey = key,
            normalisedName = ProductName.normalised(product.name),
            barcode = code,
            isDeleted = false,
            deletedAt = null
        )
        if (existing != null) {
            updateProduct(row.copy(id = existing.id, uid = existing.uid, createdAt = existing.createdAt,
                category = row.category ?: existing.category, note = row.note ?: existing.note))
            log(AuditAction.PRODUCT_ADDED, Access.userName, "products", existing.id, row.name + Access.allowedNote(allowedBy))
            return ProductAdd.Added(existing.id)
        }
        val id = insertProduct(row.copy(id = 0))
        log(AuditAction.PRODUCT_ADDED, Access.userName, "products", id, row.name + Access.allowedNote(allowedBy))
        return ProductAdd.Added(id)
    }

    // Backup coverage for products. A restore that dropped this table would
    // leave every productId on every entry pointing at nothing — the ledger
    // would survive and the goods would quietly stop being goods.

    @Query("SELECT * FROM products")
    suspend fun allProductsForBackup(): List<Product>

    @Query("DELETE FROM products")
    suspend fun wipeProducts()

    @Insert
    suspend fun restoreProducts(items: List<Product>)

    // ---------- Stock, batches, and season targeting ----------
    //
    // The two sides are summed in SEPARATE queries and married in Stock.combine.
    // One query joining purchases and sales to the same product would multiply
    // the rows — three bills and four sales give twelve rows, and every total
    // counted several times over. That mistake produces a believable number,
    // which is the worst kind.

    /**
     * Everyone who bought a product inside a window of time.
     *
     * This is both the fallback for an untagged batch and the whole of season
     * targeting. A season does not need a table of its own: "who bought urea
     * last October" is the same question as "who should be told the urea is
     * in", and asking the book directly means no configuration to fill in, get
     * wrong, or forget to update next year.
     *
     * p.isCustomer = 1 on purpose — found from the user's own test data,
     * where a party carrying a supplier bill also picked up a manually
     * entered sale and showed up in their own promotion list. Promoting to a
     * supplier is not merely unwanted; it can read as odd or even
     * embarrassing to the person receiving it, so this is filtered at the
     * query, not left to the picker to work around.
     */
    @Query(
        "SELECT p.id, p.name, p.phone, p.isCustomer, p.photoPath, " +
        "0.0 AS balance, MAX(t.timestamp) AS lastActivity, p.creditLimit, p.priceTier " +
        "FROM entry_items ei JOIN transactions t ON t.id = ei.entryId " +
        "JOIN parties p ON p.id = t.partyId " +
        "WHERE ei.productId = :productId AND t.isGiven = 1 AND t.entryKind != 'SUPPLIER' " +
        "AND p.isCustomer = 1 AND t.timestamp >= :from AND t.timestamp < :to " +
        "AND t.isDeleted = 0 AND p.isDeleted = 0 " +
        "GROUP BY p.id ORDER BY MAX(t.timestamp) DESC"
    )
    suspend fun customersWhoBought(productId: Long, from: Long, to: Long): List<PartyWithBalance>

    // ---------- Tying existing free text to products ----------
    //
    // Every row written before products existed carries a name and no link.
    // These three do the tying, and they are written so that the worst thing
    // they can do is nothing.

    @Query(
        "SELECT DISTINCT itemName FROM entry_items " +
        "WHERE productId IS NULL AND itemName IS NOT NULL AND TRIM(itemName) != ''"
    )
    suspend fun unlinkedEntryNames(): List<String>

    @Query(
        "SELECT DISTINCT productName FROM bill_items " +
        "WHERE productId IS NULL AND TRIM(productName) != ''"
    )
    suspend fun unlinkedBillItemNames(): List<String>

    /** Fills the blank only. An entry already tied to a product is never re-tied. */
    @Query(
        "UPDATE entry_items SET productId = :productId " +
        "WHERE productId IS NULL AND itemName = :name"
    )
    suspend fun linkEntriesNamed(name: String, productId: Long): Int

    @Query(
        "UPDATE bill_items SET productId = :productId " +
        "WHERE productId IS NULL AND productName = :name"
    )
    suspend fun linkBillItemsNamed(name: String, productId: Long): Int

    /**
     * Tie every unlinked name in the book to a product, creating the products
     * the names imply.
     *
     * WHAT THIS CANNOT DO, BY CONSTRUCTION:
     *
     *  - It cannot lose a name. itemName and productName are never written to,
     *    only read. Whatever the owner typed stays exactly as they typed it,
     *    and remains what they are shown.
     *  - It cannot overwrite a link. Both updates carry `productId IS NULL`,
     *    so a product the owner has already chosen by hand is never replaced
     *    by one guessed from text.
     *  - It cannot half-finish. One @Transaction: either every name is tied or
     *    the book is exactly as it was.
     *  - It cannot do damage twice. Run it again and there are no unlinked
     *    names left, so it links nothing and returns zero.
     *
     * Names are tied by exact text, not by the folded key. Folding is for
     * suggesting; a backfill that quietly merged two names the owner keeps
     * apart would be deciding something about their stock without asking.
     * findOrCreateProduct still collapses case and stray spacing, because
     * "Urea" and "urea " are not two decisions.
     */
    @Transaction
    suspend fun linkGoodsToProducts(allowedBy: String? = null): Int {
        // The last write of the gate check's waiting list (25 Nov 2026, the owner's D8): a sweep over every entry and
        // bill line of the book is EDIT_BOOK -- a cashier needs a manager's or the owner's PIN ([allowedBy]), checked
        // here and not only on the screen -- and leaves one Who did what row (GOODS_LINKED, detail the number of lines
        // tied) in the same transaction. A sweep that ties nothing changes nothing and writes nothing.
        Access.requireAllowed(Access.Permission.EDIT_BOOK, allowedBy)
        var linked = 0
        for (name in unlinkedEntryNames()) {
            val product = findOrCreateProduct(name)
            linked += linkEntriesNamed(name, product.id)
        }
        for (name in unlinkedBillItemNames()) {
            val product = findOrCreateProduct(name)
            linked += linkBillItemsNamed(name, product.id)
        }
        if (linked > 0) log(AuditAction.GOODS_LINKED, Access.userName, "entry_items", null, linked.toString() + Access.allowedNote(allowedBy))
        return linked
    }

    // ---------- One-shot reads, for the printed report ----------
    //
    // A report is a snapshot, not a live view, so these return a value rather
    // than a Flow. Using the observing queries here would mean subscribing to
    // updates for a document that is written once and never changes again.

    @Query(
        """
        SELECT p.id, p.name, p.phone, p.isCustomer, p.photoPath,
               COALESCE(SUM(CASE WHEN t.isGiven = 1 THEN t.amount ELSE -t.amount END), 0) AS balance,
               COALESCE(MAX(t.timestamp), 0) AS lastActivity,
               p.creditLimit AS creditLimit, p.priceTier AS priceTier
        FROM parties p
        LEFT JOIN transactions t
               ON t.partyId = p.id AND t.isDeleted = 0
        WHERE p.isDeleted = 0
        GROUP BY p.id
        ORDER BY p.name COLLATE NOCASE ASC
        """
    )
    suspend fun partiesWithBalanceOnce(): List<PartyWithBalance>

    @Query("SELECT COALESCE(SUM(amount), 0) FROM cashbook WHERE isDeleted = 0 AND isIncome = 1")
    suspend fun cashIncomeOnce(): Double

    @Query("SELECT COALESCE(SUM(amount), 0) FROM cashbook WHERE isDeleted = 0 AND isIncome = 0")
    suspend fun cashExpenseOnce(): Double

    /**
     * The pending cheques a figure counts: Hudhud's cheques card, the bell, the 9:00 cheque notice, the daily notice and the
     * cash-flow page. A customer in the recycle bin keeps his cheques as live rows (binning him bins his khata entries only),
     * so his are left out here as the Cheques screen and the Home chip leave them out (14 Dec 2026, BC-1051: Imran 1,500.50
     * and Bilal 2,500.25 pending, Bilal binned, read 2 cheques 4,000.75 here against 1 cheque 1,500.50 on the screen). The
     * clause is the NULL-safe one (BC-1042): a row with no partyId is never dropped by the bin rule.
     */
    @Query(
        """
        SELECT * FROM cheques
        WHERE isDeleted = 0 AND status = ${ChequeStatus.PENDING}
          AND (partyId IS NULL OR partyId NOT IN (SELECT id FROM parties WHERE isDeleted = 1))
        ORDER BY dueDate ASC
        """
    )
    suspend fun pendingChequesOnce(): List<Cheque>

    /**
     * The live invoices (kind INVOICE, not cancelled) that say something about payment: an amount received written on
     * them, or a due day. Read only, for Hudhud's "which invoices still have money due" (16 Nov 2026): the screen shows a
     * balance only where an amount received is written, so a cash sale with neither is never called unpaid.
     */
    @Query(
        """
        SELECT * FROM invoices
        WHERE isDeleted = 0 AND kind = 'INVOICE' AND status <> 'CANCELLED'
          AND (receivedAmount IS NOT NULL OR dueDate IS NOT NULL)
        ORDER BY CASE WHEN dueDate IS NULL THEN 1 ELSE 0 END, dueDate ASC, id DESC
        """
    )
    suspend fun invoicesWithPaymentOnce(): List<Invoice>

    @Query(
        """
        SELECT pl.id, pl.partyId, p.name AS partyName,
               pl.totalAmount, pl.installmentAmount,
               COALESCE((
                   SELECT SUM(i.amount) FROM installments i
                   WHERE i.planId = pl.id AND i.isDeleted = 0
               ), 0) AS paidSoFar,
               pl.nextDueDate, pl.note, pl.isClosed
        FROM payment_plans pl
        JOIN parties p ON p.id = pl.partyId
        WHERE pl.isDeleted = 0 AND p.isDeleted = 0 AND pl.isClosed = 0
        ORDER BY pl.nextDueDate ASC
        """
    )
    suspend fun openPlansOnce(): List<PlanProgress>

    /**
     * The date this party has actually AGREED to pay on — the earliest
     * nextDueDate across their open plans — or null if nothing was agreed.
     *
     * The reminder uses it to say "by the date you promised" instead of a
     * vague "whenever suits you". Null is the normal case, not an error: most
     * customers have no plan, and a reminder must never invent a date the
     * party never gave.
     */
    @Query(
        """
        SELECT MIN(nextDueDate) FROM payment_plans
        WHERE partyId = :partyId
          AND isClosed = 0 AND isDeleted = 0
          AND nextDueDate IS NOT NULL
        """
    )
    suspend fun promisedDateForParty(partyId: Long): Long?

    /**
     * The date to quote in a reminder: a plan's next due date, else the
     * customer's harvest promise (v28) — never a date the customer never gave.
     */
    suspend fun reminderDateForParty(partyId: Long): Long? =
        promisedDateForParty(partyId) ?: getParty(partyId)?.harvestPromise

    /**
     * The sale a reminder chases (29 Oct 2026): the party's newest live "I gave"
     * entry number, quoted under the reminder so his payment can name it. Null
     * when he has none (an opening balance written as "I gave" carries a number
     * too; a book from before numbering may hold a blank, which is passed over).
     */
    @Query(
        """
        SELECT entryNumber FROM transactions
        WHERE partyId = :partyId AND isDeleted = 0 AND isGiven = 1 AND entryNumber <> ''
        ORDER BY timestamp DESC, id DESC LIMIT 1
        """
    )
    suspend fun newestGaveNumber(partyId: Long): String?

    @Query("UPDATE parties SET harvestPromise = :at WHERE id = :partyId")
    suspend fun setHarvestPromise(partyId: Long, at: Long?)

    /**
     * The promised day on the party's row and, for a changed one, its row in the promise history ([PromiseLog]), both or
     * neither (23 Dec 2026, BC-3211: the second failing in silence left the Payment Radar counting the promise before it).
     */
    @Transaction
    suspend fun writePromiseDay(partyId: Long, at: Long?) {
        val before = getParty(partyId)?.harvestPromise
        setHarvestPromise(partyId, at)
        if (at != before) log(AuditAction.PROMISE_SET, Access.userName, "parties", partyId, (at ?: 0L).toString())
    }

    /** Every party's earliest open promised date — the Follow-up list's "promise due". */
    @Query(
        """
        SELECT partyId, MIN(due) AS due FROM (
            SELECT partyId, nextDueDate AS due FROM payment_plans
            WHERE isClosed = 0 AND isDeleted = 0 AND nextDueDate IS NOT NULL
            UNION ALL
            SELECT id AS partyId, harvestPromise AS due FROM parties
            WHERE isDeleted = 0 AND harvestPromise IS NOT NULL
        )
        GROUP BY partyId
        """
    )
    fun observePromises(): Flow<List<PartyPromise>>

    /**
     * The batches dated on or before [cutoff], as their bills wrote them (what came). What is left of each,
     * and which still hold anything, is [Fefo.expiring]'s (Marhala 3: the bell counted every dated batch here,
     * sold out or written off).
     */
    @Query(
        """
        SELECT i.id AS itemId, i.productName, i.batchNumber, i.expiryDate,
               i.quantity, i.unit, p.name AS partyName, b.billNumber
        FROM bill_items i
        JOIN supplier_bills b ON b.id = i.billId
        JOIN parties p ON p.id = b.partyId
        WHERE i.isDeleted = 0 AND b.isDeleted = 0
          AND i.expiryDate IS NOT NULL
          AND i.expiryDate <= :cutoff
        ORDER BY i.expiryDate ASC
        """
    )
    suspend fun expiringBatchesOnce(cutoff: Long): List<ExpiringBatch>

    /**
     * Wipe everything and load a backup, as ONE transaction.
     *
     * This is the single most dangerous operation in the app: it deletes the
     * entire ledger and rebuilds it. If it runs as a series of separate steps
     * and any one of them fails partway — a foreign-key timing, a constraint, a
     * bad row — the owner is left with a ledger half-erased and half-restored,
     * having LOST data in the act of trying to recover it. That is the worst
     * possible outcome for a backup feature.
     *
     * Inside @Transaction it is all-or-nothing. Either the whole restore
     * succeeds, or it rolls back and the existing ledger is left exactly as it
     * was. A failed restore should cost nothing.
     *
     * Order matters even within the transaction: children are cleared before
     * parents, and parents are inserted before children, so a foreign key never
     * points at a row that is not there yet.
     */
    @Transaction
    suspend fun restoreAll(
        parties: List<Party>,
        entries: List<LedgerEntry>,
        cheques: List<Cheque>,
        cash: List<CashEntry>,
        plans: List<PaymentPlan>,
        installments: List<Installment>,
        bills: List<SupplierBill>,
        billItems: List<BillItem>,
        products: List<Product> = emptyList(),
        // Default empty so any older caller/test that does not pass invoices
        // still compiles and simply restores none — invoices are additive to
        // this signature, not a new requirement on every call site.
        invoices: List<Invoice> = emptyList(),
        invoiceItems: List<InvoiceItem> = emptyList(),
        // Also additive: the owner's "not a duplicate" decisions.
        dismissedDuplicates: List<DismissedDuplicate> = emptyList(),
        // Goods lines (v20). Additive and default empty, like the rest.
        entryItems: List<EntryItem> = emptyList(),
        // Galla milan counts (v26). Additive.
        dayCloses: List<DayClose> = emptyList(),
        // Company schemes (v27). Additive.
        schemes: List<Scheme> = emptyList(),
        // Staff (v29). Additive.
        staff: List<Staff> = emptyList(),
        attendance: List<StaffAttendance> = emptyList(),
        staffPayments: List<StaffPayment> = emptyList(),
        // The counter (v32). Additive.
        sales: List<Sale> = emptyList(),
        saleItems: List<SaleItem> = emptyList(),
        salePayments: List<SalePayment> = emptyList(),
        audit: List<AuditLog> = emptyList(),
        // Returns (v33). Additive.
        returns: List<SaleReturn> = emptyList(),
        returnItems: List<SaleReturnItem> = emptyList(),
        // Stock adjustments and purchase orders (v35). Additive.
        adjustments: List<StockAdjustment> = emptyList(),
        orders: List<PurchaseOrder> = emptyList(),
        orderItems: List<PurchaseOrderItem> = emptyList(),
        // Book settings, loyalty and shifts (v36). Additive.
        settings: List<BookSetting> = emptyList(),
        loyalty: List<LoyaltyEntry> = emptyList(),
        shifts: List<Shift> = emptyList(),
        // The book's seals (schema 44, Kitab ki Muhar). Additive.
        bookSeals: List<BookSeal> = emptyList(),
        /**
         * Keep this book's owner PIN, recovery code and counter keys where the
         * copy has none (22 Oct 2026, the review: a copy made before the owner
         * had a PIN, restored on a counter, wiped the PIN and left nobody able
         * to sign in as the owner). False for a live pairing, which must be
         * the other device's book exactly.
         */
        keepAccess: Boolean = true
    ) = restoreAllFrom(
        parties = parties, cheques = cheques, plans = plans, installments = installments, bills = bills, billItems = billItems,
        products = products, invoices = invoices, invoiceItems = invoiceItems, dismissedDuplicates = dismissedDuplicates,
        dayCloses = dayCloses, schemes = schemes, staff = staff, attendance = attendance, staffPayments = staffPayments,
        returns = returns, returnItems = returnItems, adjustments = adjustments, orders = orders, orderItems = orderItems,
        settings = settings, loyalty = loyalty, shifts = shifts,
        big = BigRows.of(entries, entryItems, cash, sales, saleItems, salePayments, audit, bookSeals),
        keepAccess = keepAccess
    )

    /**
     * [restoreAll]'s body (17 Nov 2026, the audit's L001), with the eight tables that grow with the shop — entries,
     * goods lines, cashbook, tickets, their lines and payments, the audit log, the seals — taken through [big] a page at
     * a time, at the very places in the order the lists were: a copy read whole hands each list as one page
     * ([BigRows.of]), a big copy reads each from its file again ([BackupCodec.restoreLedger]). One transaction: a page
     * that cannot be read, or a file that changed since it was checked, undoes everything written before it.
     */
    @Transaction
    suspend fun restoreAllFrom(
        parties: List<Party>,
        cheques: List<Cheque>,
        plans: List<PaymentPlan>,
        installments: List<Installment>,
        bills: List<SupplierBill>,
        billItems: List<BillItem>,
        products: List<Product>,
        invoices: List<Invoice>,
        invoiceItems: List<InvoiceItem>,
        dismissedDuplicates: List<DismissedDuplicate>,
        dayCloses: List<DayClose>,
        schemes: List<Scheme>,
        staff: List<Staff>,
        attendance: List<StaffAttendance>,
        staffPayments: List<StaffPayment>,
        returns: List<SaleReturn>,
        returnItems: List<SaleReturnItem>,
        adjustments: List<StockAdjustment>,
        orders: List<PurchaseOrder>,
        orderItems: List<PurchaseOrderItem>,
        settings: List<BookSetting>,
        loyalty: List<LoyaltyEntry>,
        shifts: List<Shift>,
        big: BigRows,
        keepAccess: Boolean
    ) {
        val access = if (!keepAccess) emptyList() else BookSettings.ACCESS_KEYS.mapNotNull { k -> settingValue(k)?.let { BookSetting(k, it) } }
        wipeSettings()
        wipeLoyalty()
        wipeShifts()
        wipeOrderItems()
        wipeOrders()
        wipeAdjustments()
        wipeReturnItems()
        wipeReturns()
        // Sale rows before the sale (cascade), the sale before its entries' saleId means anything.
        wipeSalePayments()
        wipeSaleItems()
        wipeSales()
        wipeAudit()
        // Children before parents on the way out. invoice_items cascades off
        // invoices, so items are wiped first; wiping invoices first would fire
        // the cascade and delete the items mid-step for no gain.
        wipeInvoiceItems()
        wipeInvoices()
        wipeBillItems()
        wipeBills()
        wipeInstallments()
        wipePlans()
        // Lines before their entries — the cascade would take them anyway,
        // but children-first is this method's rule and it keeps the step
        // explicit rather than a side effect.
        wipeEntryItems()
        wipeEntries()
        wipeCheques()
        wipeCash()
        wipeParties()
        wipeProducts()
        wipeDismissedDuplicates()
        wipeDayCloses()
        wipeSchemes()
        wipeStaff()
        wipeAttendance()
        wipeStaffPayments()
        wipeSeals()

        restoreProducts(products)
        restoreParties(parties)
        big.entries { restoreEntries(it) }
        // Parents before children: a line's foreign key needs its entry.
        big.entryItems { restoreEntryItems(it) }
        restoreCheques(cheques)
        big.cash { restoreCash(it) }
        restorePlans(plans)
        restoreInstallments(installments)
        restoreBills(bills)
        restoreBillItems(billItems)
        // Parents before children on the way back in — an invoice_item's FK
        // needs its invoice to already exist.
        restoreInvoices(invoices)
        restoreInvoiceItems(invoiceItems)
        // No foreign key — order does not matter for these.
        restoreDismissedDuplicates(dismissedDuplicates)
        restoreDayCloses(dayCloses)
        restoreSchemes(schemes)
        restoreStaff(staff)
        restoreAttendance(attendance)
        restoreStaffPayments(staffPayments)
        big.sales { restoreSales(it) }
        big.saleItems { restoreSaleItems(it) }
        big.salePayments { restoreSalePayments(it) }
        big.audit { restoreAudit(it) }
        restoreReturns(returns)
        restoreReturnItems(returnItems)
        restoreAdjustments(adjustments)
        restoreOrders(orders)
        restoreOrderItems(orderItems)
        // Waris ki Chaabi's keys by their own rule (7 Nov 2026, the security review W3/W5): a vault this book keeps
        // stays as it is, removed heirs are both lists together, a pairing takes none of the other device's.
        restoreSettings(settings.filterNot { Waris.isSecret(it.key) } + Waris.restored(access, settings, pairing = !keepAccess))
        if (access.isNotEmpty()) {
            val copyHasPin = settings.any { it.key == BookSettings.OWNER_PIN_HASH && it.value != null }
            val keep = access.filter { k ->
                when {
                    Waris.isSecret(k.key) -> false
                    k.key in BookSettings.OWNER_PIN_KEYS -> !copyHasPin
                    else -> settings.none { it.key == k.key }
                }
            }
            if (keep.isNotEmpty()) restoreSettings(keep)
        }
        restoreLoyalty(loyalty)
        restoreShifts(shifts)
        big.seals { restoreSeals(it) }
    }


    // ---------- Sale Insights (all read-only, all on-device) ----------
    //
    // "A sale" here means an entry where goods/money went OUT to a CUSTOMER
    // (isGiven = 1 on a party with isCustomer = 1) — that is the shop selling
    // something. Money coming back in is a payment, not a new sale, so it is
    // excluded from these totals. All queries skip deleted rows.
    //
    // p.isCustomer = 1 is required on every sale figure. On a SUPPLIER's
    // account "I gave" is the shop PAYING a bill (or returning goods) — money
    // going out, the opposite of a sale. Without the filter, paying a supplier
    // 50,000 raised this month's "sales" by 50,000 and the 12-month chart
    // with it. The same rule the season and recall lists already follow.

    // Not a sale (21 Oct 2026, the critical review): a Qarz-e-Hasna loan, and the cash handed back
    // for a return (sale_returns.refundEntryId). Nor an opening balance (schema 45, 16 Nov 2026, D-02):
    // t.entryKind = 'NORMAL' on every sale figure — money owed from before the book was not sold on the
    // day it was brought in. Balances, statements and dues by age read every kind. And the counter's walk-in tickets ARE sales, though
    // they never touch a customer's khata: they are added from the sales table.
    //
    // Nor lost when he is made a supplier (BC-2624, the owner, 23 Dec 2026): what was sold to him while he was a customer carries
    // EntryKind.SOLD from the type change on and is a sale whatever he is now; what he is given after it is not. So every sale
    // figure asks (a customer's NORMAL row, or a SOLD one), and a row is one or the other, never both.
    //
    // Nor a customer in the recycle bin (BC-981, 14 Dec 2026): every money figure read across the book asks the party's own
    // flag (p.isDeleted = 0, or partyId NOT IN the binned parties where nothing joins them), as the balances, the day book and
    // the whole-ledger report always did. Binning a customer bins his entries here, but live sync is row by row: an entry
    // written for him on the other device before the bin arrived stays live, and the sales, the money in and the drawer
    // counted it while the day book and Home did not. On a book where the bin did cascade the clause changes nothing.
    // Stock is not a money figure: its sums keep a binned party's goods (M45, the owner's rule).

    /** Total value of sales between two timestamps: khata sales and the counter's walk-in tickets. */
    @Query("SELECT (SELECT COALESCE(SUM(t.amount), 0) FROM transactions t " +
           "JOIN parties p ON p.id = t.partyId " +
           "WHERE t.isGiven = 1 AND t.isDeleted = 0 AND p.isDeleted = 0 AND ((p.isCustomer = 1 AND t.entryKind = 'NORMAL') OR t.entryKind = 'SOLD') AND t.isQarzeHasna = 0 " +
           "AND t.id NOT IN (SELECT refundEntryId FROM sale_returns WHERE refundEntryId IS NOT NULL) " +
           "AND t.timestamp >= :from AND t.timestamp < :to) + " +
           "(SELECT COALESCE(SUM(grandTotal), 0) FROM sales WHERE isDeleted = 0 AND status = 'done' AND partyId IS NULL " +
           "AND timestamp >= :from AND timestamp < :to)")
    suspend fun salesTotalBetween(from: Long, to: Long): Double

    /**
     * The part of [salesTotalBetween] that [registerSales] leaves out (BC-2508, 23 Dec 2026): an "I gave" to a customer written as an amount
     * only, with no goods line, or one line of a name with neither a quantity nor a product. The page of sales counts it, the register of goods
     * does not, and both now say so with this one figure. The conditions are [salesTotalBetween]'s, word for word, over the same [from, to);
     * an entry with two lines or more is in the register whole (its own difference row, [salesAdjustments]). So register + this = total.
     */
    @Query("SELECT COUNT(*) AS count, COALESCE(SUM(t.amount), 0) AS total FROM transactions t " +
           "JOIN parties p ON p.id = t.partyId " +
           "WHERE t.isGiven = 1 AND t.isDeleted = 0 AND p.isDeleted = 0 AND ((p.isCustomer = 1 AND t.entryKind = 'NORMAL') OR t.entryKind = 'SOLD') AND t.isQarzeHasna = 0 " +
           "AND t.id NOT IN (SELECT refundEntryId FROM sale_returns WHERE refundEntryId IS NOT NULL) " +
           "AND NOT EXISTS (SELECT 1 FROM entry_items g WHERE g.entryId = t.id AND (g.quantity IS NOT NULL OR g.productId IS NOT NULL)) " +
           "AND (SELECT COUNT(*) FROM entry_items c WHERE c.entryId = t.id) < 2 " +
           "AND t.timestamp >= :from AND t.timestamp < :to")
    suspend fun amountOnlySalesBetween(from: Long, to: Long): AmountOnlySales

    /** How many sales (entry count, and walk-in tickets) between two timestamps. */
    @Query("SELECT (SELECT COUNT(*) FROM transactions t " +
           "JOIN parties p ON p.id = t.partyId " +
           "WHERE t.isGiven = 1 AND t.isDeleted = 0 AND p.isDeleted = 0 AND ((p.isCustomer = 1 AND t.entryKind = 'NORMAL') OR t.entryKind = 'SOLD') AND t.isQarzeHasna = 0 " +
           "AND t.id NOT IN (SELECT refundEntryId FROM sale_returns WHERE refundEntryId IS NOT NULL) " +
           "AND t.timestamp >= :from AND t.timestamp < :to) + " +
           "(SELECT COUNT(*) FROM sales WHERE isDeleted = 0 AND status = 'done' AND partyId IS NULL " +
           "AND timestamp >= :from AND timestamp < :to)")
    suspend fun salesCountBetween(from: Long, to: Long): Int

    /**
     * The moment of the book's first sale, by the very rows [salesTotalBetween] adds up (a customer's sale, a walk-in's
     * ticket), or null while there is none (15 Nov 2026, Hudhud's "poori kitab ki bikri": the sales report opens on the
     * days the sum was over, and "the whole book" has no first day of its own). Read only, off the date indexes.
     */
    @Query("SELECT MIN(firstAt) FROM (" +
           "SELECT MIN(t.timestamp) AS firstAt FROM transactions t " +
           "JOIN parties p ON p.id = t.partyId " +
           "WHERE t.isGiven = 1 AND t.isDeleted = 0 AND p.isDeleted = 0 AND ((p.isCustomer = 1 AND t.entryKind = 'NORMAL') OR t.entryKind = 'SOLD') AND t.isQarzeHasna = 0 " +
           "AND t.id NOT IN (SELECT refundEntryId FROM sale_returns WHERE refundEntryId IS NOT NULL) " +
           "UNION ALL " +
           "SELECT MIN(timestamp) AS firstAt FROM sales WHERE isDeleted = 0 AND status = 'done' AND partyId IS NULL)")
    suspend fun firstSaleAt(): Long?

    /**
     * Top products by quantity sold in a period. Only entries that actually
     * named a product and gave a quantity count — a bare cash sale has no
     * product to rank. The counter's walk-in tickets count too (25 Oct 2026,
     * the audit: a shop selling at the counter saw its best sellers missing);
     * a customer's ticket is already his khata entry's goods, counted once.
     * A product is one row under its present name, whatever it was called when each line was written (22 Dec 2026, H5-15b:
     * a rename split it in two); goods of no product go by their written name, big or small letters alike. Units stay apart,
     * and a loan is no sale.
     */
    @Query("SELECT MIN(name) AS name, SUM(qty) AS qty, unit, SUM(lines) AS lines FROM (" +
           "SELECT COALESCE(pr.name, ei.itemName) AS name, ei.quantity AS qty, ei.unit AS unit, 1 AS lines " +
           "FROM entry_items ei JOIN transactions t ON t.id = ei.entryId " +
           "JOIN parties p ON p.id = t.partyId LEFT JOIN products pr ON pr.id = ei.productId " +
           "WHERE t.isGiven = 1 AND t.isDeleted = 0 AND p.isDeleted = 0 AND ((p.isCustomer = 1 AND t.entryKind = 'NORMAL') OR t.entryKind = 'SOLD') AND t.isQarzeHasna = 0 " +
           "AND t.timestamp >= :from AND t.timestamp < :to " +
           "AND ei.itemName IS NOT NULL AND ei.itemName != '' AND ei.quantity IS NOT NULL " +
           "UNION ALL " +
           "SELECT COALESCE(pr.name, i.itemName) AS name, i.quantity AS qty, i.unit AS unit, 1 AS lines " +
           "FROM sale_items i JOIN sales s ON s.id = i.saleId LEFT JOIN products pr ON pr.id = i.productId " +
           "WHERE s.isDeleted = 0 AND s.status = 'done' AND i.isDeleted = 0 AND s.partyId IS NULL " +
           "AND s.timestamp >= :from AND s.timestamp < :to " +
           "AND i.itemName IS NOT NULL AND i.itemName != '' AND i.quantity IS NOT NULL" +
           ") GROUP BY LOWER(TRIM(name)), unit ORDER BY qty DESC LIMIT :limit")
    suspend fun topProductsBetween(from: Long, to: Long, limit: Int): List<ProductStat>

    // ---------- Profit (read-only; the arithmetic lives in [Profit]) ----------
    //
    // Two halves read apart and married in Kotlin, as [Stock] does: one joined
    // query over sales and bills would multiply rows and count a product on
    // three bills three times. Both filters repeat the sale rule above
    // (customer party, not deleted); the sale side also keeps isGiven = 0 lines
    // with a quantity, because those are goods coming back, and a return
    // reverses the profit the sale made.

    /** Every priced supplier-bill line dated before [to] — the costs on hand by then. */
    @Query("SELECT bi.id AS id, bi.productId AS productId, bi.quantity AS quantity, bi.unit AS unit, " +
           "bi.rate AS rate, b.billDate AS billDate " +
           "FROM bill_items bi JOIN supplier_bills b ON b.id = bi.billId " +
           "WHERE bi.isDeleted = 0 AND b.isDeleted = 0 AND bi.rate IS NOT NULL " +
           "AND b.billDate < :to")
    suspend fun profitPurchaseLinesBefore(to: Long): List<Profit.PurchaseLine>

    // ---------- Cash flow (6 Oct; read-only, arithmetic in [CashFlow]) ----------

    /** Credit bills, live suppliers only. What is still owed comes from the ledger (see CashFlow). */
    @Query("SELECT b.partyId AS partyId, p.name AS partyName, b.totalAmount AS totalAmount, b.billDate AS billDate, " +
           "b.dueDate AS dueDate, b.isPaidInFull AS isPaidInFull, b.id AS id " +
           "FROM supplier_bills b JOIN parties p ON p.id = b.partyId " +
           "WHERE b.isDeleted = 0 AND p.isDeleted = 0 AND b.isPaidInFull = 0")
    suspend fun cashFlowBillsOnce(): List<CashFlow.Bill>

    /** Parties who named a harvest to pay after (agri shops). */
    @Query("SELECT id AS partyId, name AS name, harvestPromise AS at, 0.0 AS balance FROM parties " +
           "WHERE isDeleted = 0 AND harvestPromise IS NOT NULL")
    suspend fun cashFlowHarvestsOnce(): List<CashFlow.Harvest>

    /** Every priced supplier-bill line, with its supplier, for SupplierRates (read-only). */
    @Query("SELECT bi.productId AS productId, COALESCE(pr.name, bi.productName) AS productName, bi.unit AS unit, " +
           "bi.rate AS rate, b.billDate AS billDate, b.id AS billId, b.partyId AS supplierId, p.name AS supplierName " +
           "FROM bill_items bi JOIN supplier_bills b ON b.id = bi.billId JOIN parties p ON p.id = b.partyId " +
           "LEFT JOIN products pr ON pr.id = bi.productId " +
           "WHERE bi.isDeleted = 0 AND b.isDeleted = 0 AND p.isDeleted = 0 AND bi.rate IS NOT NULL AND bi.rate > 0")
    suspend fun supplierRateLinesOnce(): List<SupplierRates.Line>

    /**
     * Top customers by total purchases in a period. The rows are [salesTotalBetween]'s own (BC-265): a customer in the bin is
     * never left out here while his sales stay in the total. Both ask the party's own flag, as every money figure does
     * (BC-981, 14 Dec 2026): an entry live sync wrote for him after he was binned leaves both together.
     */
    @Query("SELECT p.name AS name, SUM(t.amount) AS total " +
           "FROM transactions t JOIN parties p ON p.id = t.partyId " +
           "WHERE t.isGiven = 1 AND t.isDeleted = 0 AND p.isDeleted = 0 AND ((p.isCustomer = 1 AND t.entryKind = 'NORMAL') OR t.entryKind = 'SOLD') AND t.isQarzeHasna = 0 " +
           "AND t.id NOT IN (SELECT refundEntryId FROM sale_returns WHERE refundEntryId IS NOT NULL) " +
           "AND t.timestamp >= :from AND t.timestamp < :to " +
           "GROUP BY t.partyId ORDER BY total DESC LIMIT :limit")
    suspend fun topCustomersBetween(from: Long, to: Long, limit: Int): List<CustomerStat>

    /**
     * Hudhud's customer rankings (4 Dec 2026, D57/D59, [HudhudRanks]): every live customer's sale in [from, to) by
     * [salesTotalBetween]'s own rule (an "I gave" that is not a loan, an opening balance or a return's refund), one row per goods
     * line (none: one row with no goods), with what was paid against it at once ([HudhudRanks.SaleLine.paidNow]: the live "I got"
     * lines paired with it either way, a cash sale's own payment). Reads only.
     */
    @Query(
        """
        SELECT t.id AS entryId, t.partyId AS partyId, t.timestamp AS timestamp, t.amount AS amount,
               COALESCE((SELECT SUM(x.amount) FROM transactions x WHERE x.isDeleted = 0 AND x.isGiven = 0
                         AND (x.id = t.pairedEntryId OR x.pairedEntryId = t.id)), 0) AS paidNow,
               ei.productId AS productId, ei.itemName AS itemName, ei.quantity AS quantity, ei.unit AS unit, ei.rate AS rate,
               ei.isBonus AS isBonus
        FROM transactions t JOIN parties p ON p.id = t.partyId
        LEFT JOIN entry_items ei ON ei.entryId = t.id
        WHERE t.isGiven = 1 AND t.isDeleted = 0 AND p.isDeleted = 0 AND ((p.isCustomer = 1 AND t.entryKind = 'NORMAL') OR t.entryKind = 'SOLD') AND t.isQarzeHasna = 0
          AND t.id NOT IN (SELECT refundEntryId FROM sale_returns WHERE refundEntryId IS NOT NULL)
          AND t.timestamp >= :from AND t.timestamp < :to
        ORDER BY t.partyId, t.timestamp, t.id
        """
    )
    suspend fun customerSaleLinesBetween(from: Long, to: Long): List<HudhudRanks.SaleLine>


    // ---------- Today's summary (a day's activity at a glance) ----------

    /** Total GIVEN (goods/money out to parties) in a time range. */
    @Query("SELECT COALESCE(SUM(amount), 0) FROM transactions " +
           "WHERE isGiven = 1 AND isDeleted = 0 AND partyId NOT IN (SELECT id FROM parties WHERE isDeleted = 1) AND timestamp >= :from AND timestamp < :to")
    suspend fun givenBetween(from: Long, to: Long): Double

    /** Total RECEIVED (payments in) in a time range. */
    @Query("SELECT COALESCE(SUM(amount), 0) FROM transactions " +
           "WHERE isGiven = 0 AND isDeleted = 0 AND partyId NOT IN (SELECT id FROM parties WHERE isDeleted = 1) AND timestamp >= :from AND timestamp < :to")
    suspend fun receivedBetween(from: Long, to: Long): Double

    /**
     * Money that came IN from customers in [from, to) (3 Nov 2026 audit, M15): their "I got" entries that are money
     * (a goods return carries its goods as lines and is not), and the counter's walk-in payments (cashbook, Sale).
     * [receivedBetween] counted every "I got", a supplier's credit bill too: 40,000 of goods on credit read as
     * "Received 40,000" in the closing summary, while walk-in takings were missing. Nor an opening balance (schema 45): a
     * customer's advance brought in from another app's file came in before the book, not on the day of the import. Nor goods
     * bought from a customer on a bill (22 Dec 2026, RK-019): the bill's own khata row carries no lines, so it read as money.
     * What he paid while he was a customer is marked [EntryKind.PAID] when he is made a supplier and stays here (BC-2900);
     * a supplier's own money back ([EntryKind.MONEY]) never was money from a customer, whatever he is now (BC-2904).
     */
    @Query(
        "SELECT COALESCE((SELECT SUM(t.amount) FROM transactions t JOIN parties p ON p.id = t.partyId " +
            "WHERE t.isGiven = 0 AND t.isDeleted = 0 AND p.isDeleted = 0 AND ((p.isCustomer = 1 AND t.entryKind = 'NORMAL') OR t.entryKind = 'PAID') " +
            "AND NOT EXISTS (SELECT 1 FROM entry_items i WHERE i.entryId = t.id) " +
            "AND NOT EXISTS (SELECT 1 FROM supplier_bills b WHERE b.ledgerEntryId = t.id) " +
            "AND t.timestamp >= :from AND t.timestamp < :to), 0) + " +
        "COALESCE((SELECT SUM(amount) FROM cashbook WHERE isIncome = 1 AND isDeleted = 0 AND category = 'Sale' " +
            "AND timestamp >= :from AND timestamp < :to), 0)"
    )
    suspend fun customerReceivedBetween(from: Long, to: Long): Double

    /**
     * The entries of one party that are money, either way (R8b-05, 24 Dec 2026): by [customerReceivedBetween]'s own rule no goods line, no bill's row and
     * no opening balance. A goods return was told as his last payment.
     */
    @Query("SELECT t.id FROM transactions t WHERE t.partyId = :partyId AND t.isDeleted = 0 AND t.entryKind != 'OPENING' " +
        "AND NOT EXISTS (SELECT 1 FROM entry_items i WHERE i.entryId = t.id) " +
        "AND NOT EXISTS (SELECT 1 FROM supplier_bills b WHERE b.ledgerEntryId = t.id)")
    suspend fun moneyEntryIds(partyId: Long): List<Long>

    /**
     * Money the khata says went OUT in [from, to) (R8b-08, 24 Dec 2026): a supplier paid, a loan lent, and an "I gave" whose way of paying is written.
     * Never goods (a line, a bill's row), never an opening balance.
     */
    @Query("SELECT COALESCE(SUM(t.amount), 0) FROM transactions t JOIN parties p ON p.id = t.partyId WHERE t.isGiven = 1 AND t.isDeleted = 0 AND p.isDeleted = 0 " +
        "AND t.entryKind NOT IN ('OPENING', 'SOLD') AND (t.isQarzeHasna = 1 OR t.entryKind = 'SUPPLIER' OR p.isCustomer = 0 OR (t.paymentMethod IS NOT NULL AND t.paymentMethod != '')) " +
        "AND NOT EXISTS (SELECT 1 FROM entry_items i WHERE i.entryId = t.id) " +
        "AND NOT EXISTS (SELECT 1 FROM supplier_bills b WHERE b.ledgerEntryId = t.id) " +
        "AND t.timestamp >= :from AND t.timestamp < :to")
    suspend fun khataMoneyGivenBetween(from: Long, to: Long): Double

    /** How many ledger entries in a time range. */
    @Query("SELECT COUNT(*) FROM transactions " +
           "WHERE isDeleted = 0 AND partyId NOT IN (SELECT id FROM parties WHERE isDeleted = 1) AND timestamp >= :from AND timestamp < :to")
    suspend fun entryCountBetween(from: Long, to: Long): Int


    // ---------- Single entry detail (view / edit) ----------

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getEntry(id: Long): LedgerEntry?

    /**
     * The ONLY way a numbered ledger entry should be created.
     *
     * The receipt number is the highest existing number + 1, and for that to
     * be trustworthy it must be read and the row written as one indivisible step. Read
     * outside the transaction — as every call site used to do — two saves
     * landing close together could both read the same count and both become
     * RK-000123, and a duplicate receipt number on a business record is the
     * kind of flaw an auditor reads as intent. SQLite runs one write
     * transaction at a time, so inside @Transaction the pair is safe.
     */
    @Transaction
    suspend fun insertEntryNumbered(entry: LedgerEntry): Long {
        requireBookAmount(entry.amount)
        // The next number is one past the HIGHEST number already in the book,
        // not one past the row count. A count shrinks when an entry is deleted
        // for good (emptying the Recycle Bin, the 30-day purge), and count+1
        // then hands out a number that is still printed on another entry:
        // ten entries, #3 purged, count = 9, next = RK-000010 — which exists.
        // The count is still consulted so a book whose entries were never
        // numbered in the RK- form keeps moving forward, never backward.
        // And past the highest ever purged (23 Oct 2026, the review: the bin emptied of the newest entries
        // gave their RK- numbers out again — numbers already printed or sent on a receipt).
        val next = maxOf(totalEntryCount(), highestEntryNumber(), settingValue(BookSettings.ENTRY_NUMBER_HIGH)?.toIntOrNull() ?: 0)
        // To the shop's coin, once, here (22 Dec 2026, RK-012): 1000/3 typed in a box was saved with its hidden fractions, and a
        // khata paid in full stayed 0.01 open. A restore, a merge and a sync write their rows as they are.
        return insertEntry(entry.copy(amount = Money.round(entry.amount), entryNumber = EntryNumber.next(next), createdBy = EntryWriter.of(entry.createdBy, entry.saleId, Access.userName)))
    }

    /**
     * The largest RK- number in the book, binned entries included (they may
     * yet come back, number and all). 0 when there is none. Numbers are
     * always written with Latin digits (Digits.FIGURES), so the cast is exact.
     */
    @Query(
        "SELECT COALESCE(MAX(CAST(SUBSTR(entryNumber, 4) AS INTEGER)), 0) " +
        "FROM transactions WHERE entryNumber LIKE 'RK-%'"
    )
    suspend fun highestEntryNumber(): Int

    /** The highest RK- number noted in the book's settings before anything is purged ([insertEntryNumbered] counts past it). */
    @Transaction
    suspend fun keepEntryNumberHigh() {
        val high = highestEntryNumber()
        val kept = settingValue(BookSettings.ENTRY_NUMBER_HIGH)?.toIntOrNull() ?: 0
        if (high > kept) setSetting(BookSettings.ENTRY_NUMBER_HIGH, high.toString())
    }

    // ---------- Goods lines (entry_items, v20) ----------
    //
    // The ONLY way lines are written. An entry and its lines are saved in one
    // transaction: either both exist or neither does, so a crash between the
    // two can never leave an entry that shows money for goods it lost, or
    // lines hanging off an entry that was never written. Each line's entryId
    // and lineNo are set HERE, from the id the insert actually returned —
    // never trusted from the caller — so a line cannot land on the wrong entry.

    @Insert
    suspend fun insertEntryItems(items: List<EntryItem>)

    @Query("DELETE FROM entry_items WHERE entryId = :entryId")
    suspend fun deleteItemsOfEntry(entryId: Long)

    @Query("SELECT * FROM entry_items WHERE entryId = :entryId ORDER BY lineNo ASC, id ASC")
    suspend fun itemsOfEntry(entryId: Long): List<EntryItem>

    /** The "I got" entries in [from, to) that carry goods (a return, never money), in one read (R8b-20, 24 Dec 2026). */
    @Query("SELECT DISTINCT i.entryId FROM entry_items i JOIN transactions t ON t.id = i.entryId WHERE t.isGiven = 0 AND t.timestamp >= :from AND t.timestamp < :to")
    suspend fun gotEntriesWithGoodsBetween(from: Long, to: Long): List<Long>

    /**
     * What goods on an entry say of the rest of it, whichever page saves it (22 Dec 2026, RK-008; the forms' own rules, held
     * by the write): goods are never a Qarz-e-Hasna, a loan of money, and goods that came back, or went back to a supplier,
     * were not paid by any way ([KhataMoney.carriesMethod]). The entry page added goods to a cash payment, and the drawer
     * still counted the cash. A customer's sale keeps what its form wrote.
     */
    suspend fun goodsRules(entry: LedgerEntry, hasGoods: Boolean): LedgerEntry {
        if (!hasGoods) return entry
        val customer = getParty(entry.partyId)?.isCustomer != false
        val sale = entry.isGiven && customer
        val pays = sale || KhataMoney.carriesMethod(entry.isGiven, customer, hasGoods = true, supplierMoney = false)
        return entry.copy(
            isQarzeHasna = false,
            paymentMethod = if (pays) entry.paymentMethod else null,
            paymentRef = if (pays) entry.paymentRef else null
        )
    }

    /** A new numbered entry with its goods lines, as one all-or-nothing write. */
    @Transaction
    suspend fun insertEntryWithItems(entry: LedgerEntry, items: List<EntryItem>): Long {
        val id = insertEntryNumbered(goodsRules(entry, items.isNotEmpty()))
        if (items.isNotEmpty()) {
            insertEntryItems(items.mapIndexed { i, item -> item.copy(id = 0, entryId = id, lineNo = i) })
        }
        return id
    }

    /**
     * An edited entry and its complete new set of lines. The old lines are
     * replaced wholesale inside the same transaction, so an edit can never
     * leave a mixture of old and new lines behind.
     */
    @Transaction
    suspend fun updateEntryWithItems(entry: LedgerEntry, items: List<EntryItem>) {
        requireBookAmount(entry.amount)
        // 8 Nov 2026 review (L70): a screen opened before the entry was binned (here or by the other device) wrote
        // the whole row back, isDeleted = false included, and brought the entry back. A binned row stays binned.
        val stored = getEntry(entry.id)
        if (stored != null && stored.isDeleted && !entry.isDeleted) return
        // The entry's kind (schema 45) is changed only by setEntryKind, gated and written in Who did what: an edit keeps
        // the stored OPENING, whatever the screen's copy of the row says (a form that builds a new LedgerEntry would read
        // NORMAL). Goods given are a sale, so an opening balance that gains goods lines is an ordinary entry again.
        // Money a supplier handed back (MONEY, 17 Nov 2026, T43) is the one kind the entry form itself says: its
        // Goods / Money choice — so the edited row's own kind decides between MONEY and NORMAL (every editor passes a
        // copy of the stored row or the form's choice), and only on a supplier's "I got" with no goods.
        val said = EntryKind.shown(entry.entryKind)
        val kind = EntryKind.of(stored?.entryKind ?: entry.entryKind).let { was ->
            when {
                // Written while he was a supplier, or said to be no sale (BC-2904): it stays so, unless the form says Money.
                was == EntryKind.SUPPLIER && (entry.isGiven || items.isNotEmpty() || said != EntryKind.MONEY) -> EntryKind.SUPPLIER
                // Sold to him while he was a customer (BC-2624): an amount or a rate put right does not unsell it.
                was == EntryKind.SOLD && (entry.isGiven || items.isNotEmpty()) -> EntryKind.SOLD
                items.isNotEmpty() -> EntryKind.NORMAL
                was == EntryKind.OPENING -> EntryKind.OPENING
                // What he paid as a customer (BC-2900), or handed back as a supplier: only a supplier's form can say it was goods.
                !entry.isGiven && EntryKind.shown(was) == EntryKind.MONEY && (said == EntryKind.MONEY || getParty(entry.partyId)?.isCustomer == true) -> was
                !entry.isGiven && said == EntryKind.MONEY -> EntryKind.MONEY
                else -> EntryKind.NORMAL
            }
        }
        // Who wrote it stays who wrote it (17 Nov 2026, L108): a form that builds a new LedgerEntry would read null, and a
        // cashier's shift drawer counts the entries by their writer ([ShiftMath.byHand]).
        updateEntry(goodsRules(entry, items.isNotEmpty()).copy(amount = Money.round(entry.amount), entryKind = kind, createdBy = if (stored != null) stored.createdBy else entry.createdBy))
        deleteItemsOfEntry(entry.id)
        if (items.isNotEmpty()) {
            insertEntryItems(items.mapIndexed { i, item -> item.copy(id = 0, entryId = entry.id, lineNo = i) })
        }
    }

    /**
     * For the sales register: one row per several-item sale whose written
     * amount differs from its items' total (a discount, a round-off). The
     * register prints each item at quantity × rate; this row carries the
     * difference, so the register's total equals what the ledger holds.
     * itemName is left for the caller to fill in the owner's language.
     * Bonus lines (no rate) count as 0, as they are charged.
     */
    @Query(
        """
        SELECT t.timestamp AS date, t.entryNumber AS refNumber, p.name AS partyName,
               NULL AS itemName, NULL AS batchNumber, NULL AS quantity, NULL AS unit,
               ROUND(t.amount - SUM(COALESCE(ROUND(ei.quantity * ei.rate, :scale), 0)), :scale) AS amount,
               NULL AS company, NULL AS registrationNumber
        FROM entry_items ei
        JOIN transactions t ON t.id = ei.entryId
        JOIN parties p ON p.id = t.partyId
        WHERE t.isDeleted = 0 AND p.isDeleted = 0 AND ((p.isCustomer = 1 AND t.entryKind = 'NORMAL') OR t.entryKind = 'SOLD') AND t.isGiven = 1 AND t.isQarzeHasna = 0
          AND t.timestamp >= :from AND t.timestamp <= :to
        GROUP BY t.id
        HAVING COUNT(*) > 1
           AND ABS(t.amount - SUM(COALESCE(ROUND(ei.quantity * ei.rate, :scale), 0))) >= :halfCoin
        ORDER BY t.timestamp ASC, t.id ASC
        """
    )
    suspend fun salesAdjustments(from: Long, to: Long, scale: Int, halfCoin: Double = Money.halfCoin): List<SaleRegisterRow>

    /**
     * A walk-in counter ticket's lines, for the sales register (22 Oct 2026,
     * the review: the register read only the khata, so a day of forty walk-in
     * pesticide tickets printed three for an inspection). Each line with its
     * batch, at its own money; [walkIn] names a ticket that carries no name.
     */
    @Query(
        """
        SELECT s.timestamp AS date, s.saleNumber AS refNumber,
               COALESCE(NULLIF(TRIM(s.customerName), ''), :walkIn) AS partyName,
               COALESCE(pr.name, si.itemName) AS itemName, bi.batchNumber AS batchNumber,
               si.quantity AS quantity, si.unit AS unit, ROUND(si.quantity * si.rate - si.discount, :scale) AS amount,
               pr.company AS company, pr.registrationNumber AS registrationNumber
        FROM sale_items si
        JOIN sales s ON s.id = si.saleId
        LEFT JOIN products pr ON pr.id = si.productId
        LEFT JOIN bill_items bi ON bi.id = si.billItemId
        WHERE s.isDeleted = 0 AND s.status = 'done' AND s.ledgerEntryId IS NULL AND si.isDeleted = 0
          AND s.timestamp >= :from AND s.timestamp <= :to
        ORDER BY s.timestamp ASC, s.id ASC, si.lineNo ASC
        """
    )
    suspend fun walkInSalesRegister(from: Long, to: Long, walkIn: String, scale: Int): List<SaleRegisterRow>

    /** A walk-in ticket whose money differs from its lines (its discount, tax, round-off): one row with the difference. */
    @Query(
        """
        SELECT s.timestamp AS date, s.saleNumber AS refNumber,
               COALESCE(NULLIF(TRIM(s.customerName), ''), :walkIn) AS partyName,
               NULL AS itemName, NULL AS batchNumber, NULL AS quantity, NULL AS unit,
               ROUND(s.grandTotal - SUM(ROUND(si.quantity * si.rate - si.discount, :scale)), :scale) AS amount,
               NULL AS company, NULL AS registrationNumber
        FROM sale_items si JOIN sales s ON s.id = si.saleId
        WHERE s.isDeleted = 0 AND s.status = 'done' AND s.ledgerEntryId IS NULL AND si.isDeleted = 0
          AND s.timestamp >= :from AND s.timestamp <= :to
        GROUP BY s.id
        HAVING ABS(s.grandTotal - SUM(ROUND(si.quantity * si.rate - si.discount, :scale))) >= :halfCoin
        ORDER BY s.timestamp ASC, s.id ASC
        """
    )
    suspend fun walkInSalesAdjustments(from: Long, to: Long, walkIn: String, scale: Int, halfCoin: Double = Money.halfCoin): List<SaleRegisterRow>

    /**
     * The sales register's rows: the khata's sales and the walk-in tickets,
     * each followed by its difference row ([adjustment] names it), in time order.
     * The one call the phone's register and the computer's both make.
     */
    suspend fun registerSales(from: Long, to: Long, adjustment: String, walkIn: String): List<SaleRegisterRow> =
        (salesRegister(from, to, LineMath.scale()) + salesAdjustments(from, to, LineMath.scale()).map { it.copy(itemName = adjustment) } +
            walkInSalesRegister(from, to, walkIn, LineMath.scale()) + walkInSalesAdjustments(from, to, walkIn, LineMath.scale()).map { it.copy(itemName = adjustment) })
            .sortedWith(compareBy({ it.date }, { it.refNumber }))

    /**
     * The rate this customer was last charged for this product, and the unit
     * it was per — for a return, which goes back at the price it went out at.
     * Only real sales count: a free (bonus) line has no price, and a line
     * with no recorded rate says nothing.
     */
    @Query(
        "SELECT ei.rate AS rate, ei.unit AS unit FROM entry_items ei " +
        "JOIN transactions t ON t.id = ei.entryId " +
        "WHERE t.partyId = :partyId AND ei.productId = :productId AND t.isGiven = 1 " +
        "AND t.isDeleted = 0 AND ei.isBonus = 0 AND ei.rate IS NOT NULL " +
        "AND (:rateType IS NULL OR t.rateType = :rateType) AND t.timestamp < :before " +
        "ORDER BY t.timestamp DESC, t.id DESC, ei.lineNo DESC LIMIT 1"
    )
    suspend fun lastSaleRate(
        partyId: Long,
        productId: Long,
        /**
         * Only sales at this rate type (udhar or naqd) — a sale's hint must
         * compare like with like. Null: any type (a return goes back at
         * whatever it went out at).
         */
        rateType: String? = null,
        /** Only sales before this moment: the rate of the days asked, never of a later sale (R8c-18). */
        before: Long = Long.MAX_VALUE
    ): LastRate?

    /**
     * This customer's most recent sale that carried items, with them — for
     * "Last time's items". Binned entries never count.
     */
    @Transaction
    @Query(
        "SELECT * FROM transactions WHERE partyId = :partyId AND isGiven = 1 AND isDeleted = 0 " +
        "AND id IN (SELECT entryId FROM entry_items) " +
        "ORDER BY timestamp DESC, id DESC LIMIT 1"
    )
    suspend fun lastSaleWithItems(partyId: Long): EntryWithItems?

    /**
     * How much of a product this party still holds on the book, in one unit:
     * everything given minus everything returned. A return larger than this
     * is not refused — the goods may predate the app — but the owner is told.
     */
    @Query(
        "SELECT COALESCE(SUM(CASE WHEN t.isGiven = 1 THEN ei.quantity ELSE -ei.quantity END), 0) " +
        "FROM entry_items ei JOIN transactions t ON t.id = ei.entryId " +
        "WHERE t.partyId = :partyId AND ei.productId = :productId AND t.isDeleted = 0 " +
        "AND ei.quantity IS NOT NULL AND t.id != :excludeEntryId " +
        "AND (ei.unit = :unit OR (ei.unit IS NULL AND :unit IS NULL))"
    )
    suspend fun netGoodsWithParty(
        partyId: Long,
        productId: Long,
        unit: String?,
        /** The entry being edited: its own current lines are not "held". */
        excludeEntryId: Long = 0L
    ): Double

    @Query("UPDATE transactions SET pairedEntryId = :other WHERE id = :id")
    suspend fun setPairedEntry(id: Long, other: Long?)

    /**
     * Undo for "money received now" (3 Oct 2026): the cash "I got" written a
     * moment ago goes for good — not into the Recycle Bin, where restoring it
     * would bring back half a pair — and the sale stands alone again, on udhar.
     * One transaction: never the "I got" gone with the sale still pointing at it.
     */
    @Transaction
    suspend fun undoCashForSale(saleId: Long, gotId: Long) {
        softDeleteEntry(gotId)
        // Not through the bin's purge: the "I got" was written a moment ago and never kept, as before.
        purgeEntryRow(gotId)
        setPairedEntry(saleId, null)
    }

    /**
     * A cash sale's money arrived on the spot: an "I got", in cash, for the
     * same amount and moment (one millisecond later, so it lists after the
     * sale), each entry pointing at the other. Written only when the owner
     * says yes; nothing if the sale is gone, binned, not a sale, or already
     * paired. One transaction: never one half without the other.
     */
    @Transaction
    suspend fun recordCashForSale(saleId: Long): Long? {
        val sale = getEntry(saleId) ?: return null
        if (!sale.isGiven || sale.isDeleted || sale.pairedEntryId != null) return null
        val gotId = insertEntryNumbered(
            LedgerEntry(
                partyId = sale.partyId,
                amount = sale.amount,
                isGiven = false,
                entryNumber = "",
                timestamp = sale.timestamp + 1,
                paymentMethod = PaymentMethod.CASH,
                pairedEntryId = saleId
            )
        )
        setPairedEntry(saleId, gotId)
        return gotId
    }

    /**
     * One khata entry to the bin with its ENTRY_DELETED row and, when [pairId] is given, the other half of its cash
     * sale with its own — in ONE transaction (3 Nov 2026 audit, M13). Two to four separate writes left half a pair
     * binned when cut, and the receipt screen ran them on a scope a rotation cancelled. [amount] goes in the log.
     */
    @Transaction
    suspend fun deleteEntryAudited(id: Long, amount: Double?, pairId: Long? = null) {
        softDeleteEntry(id)
        log(AuditAction.ENTRY_DELETED, Access.userName, "transactions", id, amount?.let { auditAmount(it) })
        if (pairId != null) {
            softDeleteEntry(pairId)
            log(AuditAction.ENTRY_DELETED, Access.userName, "transactions", pairId, null)
        }
    }

    /**
     * The live other half of [entry]'s cash sale while its amount still matched [oldAmount]: the half an edit of
     * [entry]'s amount asks about (3 Nov 2026 audit, M13). Null when there is none, or the two already differed.
     */
    @Transaction
    suspend fun pairToFollow(entry: LedgerEntry, oldAmount: Double): LedgerEntry? {
        val pair = entry.pairedEntryId?.let { getEntry(it) } ?: return null
        return pair.takeIf {
            !it.isDeleted && it.partyId == entry.partyId && it.pairedEntryId == entry.id && Money.isZero(it.amount - oldAmount)
        }
    }

    /**
     * The other half of a cash sale takes the edited half's new [amount] (3 Nov 2026 audit, M13: a sale of 600 edited
     * to 800 kept its "I got" of 600, and the customer owed 200 he may have paid). Asked first on both platforms — part
     * may really have been paid now. One transaction with its audit row; nothing when the half is gone, binned or no
     * longer paired with [withId].
     */
    @Transaction
    suspend fun setPairAmount(pairId: Long, withId: Long, amount: Double): Boolean {
        requireBookAmount(amount)
        // To the coin, as every khata write (R2a-07, BC-3104): 1000/3 left the sale at 333.33 and its cash at 333.3333333.
        @Suppress("NAME_SHADOWING")
        val amount = Money.round(amount)
        val pair = getEntry(pairId) ?: return false
        if (pair.isDeleted || pair.pairedEntryId != withId) return false
        updateEntry(pair.copy(amount = amount))
        log(AuditAction.ENTRY_EDITED, Access.userName, "transactions", pairId, auditAmount(amount))
        return true
    }

    /**
     * A sale written with its money taken on the spot: the sale, its goods lines and the paired cash "I got" in ONE
     * transaction (3 Nov 2026 audit, M10). Written as two, an app killed between them left a credit sale with no
     * payment, and a second step that failed showed "not saved" over a sale already written — saved again, it
     * doubled. Returns the sale's id and the "I got"'s (null only if the pairing was refused).
     */
    @Transaction
    suspend fun insertEntryWithItemsPaidNow(entry: LedgerEntry, items: List<EntryItem>): Pair<Long, Long?> {
        val saleId = insertEntryWithItems(entry, items)
        return saleId to recordCashForSale(saleId)
    }

    /**
     * A khata entry written from a form (21 Dec 2026 review, L3, BC-1576): the entry, its goods lines, the paired cash
     * "I got" when [paidNow] (a cash-rate sale only), and its ENTRY_ADDED row in ONE transaction, as [clearCheque] and
     * [recordPlanPayment] do. Written as a second call, an app killed between them left the entry with no row in Who
     * did what. Returns the entry's id and the "I got"'s (null when none).
     */
    @Transaction
    suspend fun insertEntryWithItemsAudited(entry: LedgerEntry, items: List<EntryItem>, paidNow: Boolean,
                                            user: String? = Access.userName): Pair<Long, Long?> {
        val (id, gotId) = if (paidNow && entry.isGiven && entry.rateType == RateType.CASH) insertEntryWithItemsPaidNow(entry, items)
            else insertEntryWithItems(entry, items) to null
        log(AuditAction.ENTRY_ADDED, user, "transactions", id, auditAmount(entry.amount))
        return id to gotId
    }

    /**
     * An edited entry and its lines with its ENTRY_EDITED row in ONE transaction (21 Dec 2026 review, L3, BC-1576).
     * A binned entry is not brought back ([updateEntryWithItems]) and gets no row either: false.
     */
    @Transaction
    suspend fun updateEntryWithItemsAudited(entry: LedgerEntry, items: List<EntryItem>, user: String? = Access.userName): Boolean {
        val stored = getEntry(entry.id)
        if (stored != null && stored.isDeleted && !entry.isDeleted) return false
        updateEntryWithItems(entry, items)
        log(AuditAction.ENTRY_EDITED, user, "transactions", entry.id, auditAmount(entry.amount))
        return true
    }

    /**
     * [updateEntryWithItemsAudited] from a form: [before] and [beforeItems] are what it opened with, [after] and [afterItems]
     * what it says at Save. Only what the form changed is written, onto the entry as it stands now ([EditMerge], 23 Dec 2026,
     * R6a-12 and R6a-13, BC-3302): a note added here put back the amount the other device had corrected, and a correction of
     * an entry in the bin was thrown away as if saved. Returns the entry as written; throws [EditRefused], with nothing written.
     */
    @Transaction
    suspend fun editEntryAudited(before: LedgerEntry, beforeItems: List<EntryItem>, after: LedgerEntry, afterItems: List<EntryItem>,
                                 user: String? = Access.userName): LedgerEntry {
        val now = getEntry(before.id)?.takeIf { !it.isDeleted } ?: throw EditRefused(EditRefused.Why.GONE)
        val goods = EditMerge.items(beforeItems, afterItems, itemsOfEntry(before.id))
        updateEntryWithItemsAudited(EditMerge.entry(before, after, now), goods, user)
        return getEntry(before.id) ?: now
    }

    /** [undoCashForSale] with its ENTRY_DELETED row for the "I got" in the same transaction (21 Dec 2026 review, L3, BC-1576). */
    @Transaction
    suspend fun undoCashForSaleAudited(saleId: Long, gotId: Long, amount: Double, user: String? = Access.userName) {
        undoCashForSale(saleId, gotId)
        log(AuditAction.ENTRY_DELETED, user, "transactions", gotId, auditAmount(amount))
    }

    /**
     * One party's entries with their lines, newest first — the khata screen. Two of one moment (bills dated back to the same
     * day) go by when they were written, so the balance beside them and the printed one agree (22 Dec 2026, RK-013); the
     * oldest is the LAST row of the list, never a search by time.
     */
    @Transaction
    @Query("SELECT * FROM transactions WHERE partyId = :partyId AND isDeleted = 0 ORDER BY timestamp DESC, id DESC")
    fun observeEntriesWithItems(partyId: Long): Flow<List<EntryWithItems>>

    /**
     * The newest [limit] of them, once — the customer screen's first paint
     * (P4 of the scaling work, 7 Oct 2026). A customer with years of lines
     * used to wait for every one of them, and every one's goods, before a
     * single row showed; this hands the screen enough to draw while the
     * full ledger follows behind it. Reads the (partyId, isDeleted,
     * timestamp) index straight down from the top.
     */
    @Transaction
    @Query("SELECT * FROM transactions WHERE partyId = :partyId AND isDeleted = 0 ORDER BY timestamp DESC, id DESC LIMIT :limit")
    suspend fun latestEntriesWithItems(partyId: Long, limit: Int): List<EntryWithItems>

    /** One customer's promised days as written ([PromiseLog], [promiseDay]): the Radar's promises kept and broken. */
    @Query("SELECT * FROM audit_log WHERE action = 'promise_set' AND refTable = 'parties' AND refId = :partyId ORDER BY timestamp")
    suspend fun promiseLog(partyId: Long): List<AuditLog>

    /** One live party's live balance, the list's own SUM, for the first paint above. */
    @Query("SELECT COALESCE(SUM(CASE WHEN isGiven = 1 THEN amount ELSE -amount END), 0) FROM transactions WHERE partyId = :partyId AND isDeleted = 0")
    suspend fun liveBalance(partyId: Long): Double

    /**
     * A party's balance through one entry, in the ledger's own order: by time,
     * then in the order the rows were written — the running balance the
     * customer's page shows beside that line.
     */
    @Query(
        """
        SELECT COALESCE(SUM(CASE WHEN isGiven = 1 THEN amount ELSE -amount END), 0) FROM transactions
        WHERE partyId = :partyId AND isDeleted = 0
          AND (timestamp < :timestamp OR (timestamp = :timestamp AND id <= :entryId))
        """
    )
    suspend fun balanceThrough(partyId: Long, timestamp: Long, entryId: Long): Double

    /**
     * What a receipt's "Balance after" says (25 Oct 2026, the audit): the
     * party's balance right after [entry]. The phone's receipt printed the
     * entry's own amount there, and the computer's today's balance, so an old
     * receipt or a part payment told the customer a wrong figure. A sale paid
     * there and then counts its payment too (the paired "I got" written right
     * after it), so a cash sale's receipt does not say he still owes what he
     * has just paid.
     */
    @Transaction
    suspend fun balanceAfterEntry(entry: LedgerEntry): Double {
        val laterPair = entry.pairedEntryId?.let { getEntry(it) }?.takeIf {
            !it.isDeleted && it.partyId == entry.partyId &&
                (it.timestamp > entry.timestamp || (it.timestamp == entry.timestamp && it.id > entry.id))
        }
        val last = laterPair ?: entry
        return balanceThrough(entry.partyId, last.timestamp, last.id)
    }

    /** A form left open while its account was deleted or joined to another writes nothing on the account in the bin (R6b-18, BC-3429). */
    suspend fun requireLiveParty(partyId: Long) {
        if (getParty(partyId)?.isDeleted == true) throw EditRefused(EditRefused.Why.GONE)
    }

    /**
     * A new supplier bill, as ONE all-or-nothing write.
     *
     * A credit bill is three things: the debt (a ledger entry, [entry]; null
     * for a bill paid in cash, which owes nothing), the paperwork (the bill
     * row), and the batch records (its items, each tied to a product). They
     * used to be written one after another; a phone dying or the process
     * being killed between them could leave the debt in the supplier's khata
     * with no bill behind it, or a bill with half its items — a state no
     * screen can explain. Inside @Transaction either all of it is saved or
     * none of it is. Numbering (insertEntryNumbered) and product creation
     * (findOrCreateProduct) are the same calls as before, now nested in this
     * one transaction. Returns the products the items were tied to, in order.
     */
    @Transaction
    suspend fun insertSupplierBill(
        entry: LedgerEntry?,
        bill: SupplierBill,
        items: List<BillItem>,
        /**
         * Paid at once by bank, wallet, cheque or online (4 Nov 2026): [entry] (what the bill owes) is written with
         * its payment, an "I gave" by this method for the same amount, each pointing at the other as a cash sale and
         * its payment do. The supplier's khata shows both and nets to nothing, and the drawer counts neither (only
         * "cash" moves it). Null: a credit bill (an [entry] alone) or a cash bill (no [entry]).
         */
        paidBy: String? = null
    ): List<Product> {
        requireLiveParty(bill.partyId)
        // On the bill's own day (3 Nov 2026 audit, L09): a bill dated 1 Oct typed on 2 Nov was in October's register
        // and November's supplier statement.
        val ledgerId = entry?.let { insertEntryNumbered(it.copy(timestamp = onBillDay(it.timestamp, bill.billDate))) }
        if (ledgerId != null && paidBy != null) {
            val owed = getEntry(ledgerId)!!
            val payId = insertEntryNumbered(
                LedgerEntry(
                    partyId = owed.partyId, amount = owed.amount, isGiven = true, note = owed.note, entryNumber = "",
                    timestamp = owed.timestamp + 1, paymentMethod = paidBy, pairedEntryId = ledgerId,
                    // Bought from a man who is a customer: his "I gave" with no mark is a sale, and the shop's own payment
                    // stood in the day's sales (R2a-27, BC-3101), as a cheque's did (BC-2931, [clearCheque]).
                    entryKind = if (getParty(owed.partyId)?.isCustomer == true) EntryKind.SUPPLIER else EntryKind.NORMAL
                )
            )
            setPairedEntry(ledgerId, payId)
        }
        val billId = insertBill(bill.copy(ledgerEntryId = ledgerId, totalAmount = Money.round(bill.totalAmount)))
        // Every supplier bill, from the form, a received order or the computer, is written in Who did what (17 Nov 2026).
        log(AuditAction.BILL_ADDED, Access.userName, "supplier_bills", billId, bill.billNumber)
        return items.map { item ->
            // The product the line already names comes first (23 Oct 2026, the review: a purchase order's line
            // for a product renamed since was received into a new product under the old name).
            val product = item.productId?.let { productById(it) }?.takeIf { !it.isDeleted }
                ?: findOrCreateProduct(name = item.productName, defaultUnit = item.unit)
            insertBillItem(item.copy(billId = billId, productId = product.id))
            product
        }
    }

    @Update
    suspend fun updateEntry(entry: LedgerEntry)

    // ---------- Bill-photo path re-map (image restore only) ----------
    //
    // billPhotoPath is an ABSOLUTE path, right for the phone that wrote it and
    // wrong for any other — after restoring onto a new phone the directory
    // prefix differs even though the file name is the same. These two let the
    // image restore rewrite each path to point at the file where it now lives,
    // by file NAME, without disturbing anything else on the row. Every entry
    // that has a bill photo is read (deleted included — the Recycle Bin's
    // photos matter too), and each path is set individually.

    @Query("SELECT id, billPhotoPath FROM transactions WHERE billPhotoPath IS NOT NULL AND billPhotoPath != ''")
    suspend fun entriesWithBillPhoto(): List<EntryBillPhoto>

    @Query("UPDATE transactions SET billPhotoPath = :path WHERE id = :id")
    suspend fun setBillPhotoPath(id: Long, path: String)

    /** Cash bills that kept their photo (v21) — the image backup's second allow-list. */
    @Query("SELECT id, photoPath FROM supplier_bills WHERE photoPath IS NOT NULL AND photoPath != ''")
    suspend fun supplierBillsWithPhoto(): List<SupplierBillPhoto>

    @Query("UPDATE supplier_bills SET photoPath = :path WHERE id = :id")
    suspend fun setSupplierBillPhotoPath(id: Long, path: String)

    /** Customers' and suppliers' faces, binned ones included: what the computer's bin compares before and after a purge. */
    @Query("SELECT photoPath FROM parties WHERE photoPath IS NOT NULL AND photoPath != ''")
    suspend fun partyPhotoPaths(): List<String>

    /**
     * Cashbook rows and cheques that kept a picture (schema 43, 4 Nov 2026), binned ones included: the image backup's
     * allow-list, the restore's re-point and the bin's "no row points at it any more" read them as they read bills'.
     */
    @Query("SELECT id, photoPath FROM cashbook WHERE photoPath IS NOT NULL AND photoPath != ''")
    suspend fun cashWithPhoto(): List<RowPhoto>

    @Query("SELECT id, photoPath FROM cheques WHERE photoPath IS NOT NULL AND photoPath != ''")
    suspend fun chequesWithPhoto(): List<RowPhoto>

    /**
     * A cashbook row's or a cheque's picture set, changed or taken away (null). Only the path: a picture is no money,
     * and the sync never carries it ([SyncSchema]: local), so the row's other device hears nothing of it.
     */
    @Query("UPDATE cashbook SET photoPath = :path WHERE id = :id")
    suspend fun setCashPhotoPath(id: Long, path: String?)

    @Query("UPDATE cheques SET photoPath = :path WHERE id = :id")
    suspend fun setChequePhotoPath(id: Long, path: String?)

    /**
     * A customer's face or card QR token, and nothing else of the row. Both were `updateParty(copy(...))` of a row
     * read earlier, which wrote back every other field as it was then: a name, phone or limit changed meanwhile (on
     * this screen's other dialog, or by live sync) was lost. A picture or a token is no money and no one's word, so
     * neither asks a gate (check_dao_gates.py EXEMPT, the owner's decision of 17 Nov 2026).
     */
    @Query("UPDATE parties SET photoPath = :path WHERE id = :id")
    suspend fun setPartyPhotoPath(id: Long, path: String?)

    @Query("UPDATE parties SET qrToken = :token WHERE id = :id")
    suspend fun setPartyQrToken(id: Long, token: String)

    // ---------- Duplicate-customer merge ----------

    @Query("UPDATE transactions SET partyId = :survivorId WHERE partyId = :loserId")
    suspend fun reassignEntriesToParty(loserId: Long, survivorId: Long)

    @Query("UPDATE supplier_bills SET partyId = :survivorId WHERE partyId = :loserId")
    suspend fun reassignBillsToParty(loserId: Long, survivorId: Long)

    @Query("UPDATE cheques SET partyId = :survivorId WHERE partyId = :loserId")
    suspend fun reassignChequesToParty(loserId: Long, survivorId: Long)

    @Query("UPDATE payment_plans SET partyId = :survivorId WHERE partyId = :loserId")
    suspend fun reassignPlansToParty(loserId: Long, survivorId: Long)

    @Query("UPDATE sales SET partyId = :survivorId WHERE partyId = :loserId")
    suspend fun reassignSalesToParty(loserId: Long, survivorId: Long)

    @Query("UPDATE sale_returns SET partyId = :survivorId WHERE partyId = :loserId")
    suspend fun reassignReturnsToParty(loserId: Long, survivorId: Long)

    @Query("UPDATE loyalty SET partyId = :survivorId WHERE partyId = :loserId")
    suspend fun reassignLoyaltyToParty(loserId: Long, survivorId: Long)

    @Query("UPDATE purchase_orders SET partyId = :survivorId WHERE partyId = :loserId")
    suspend fun reassignOrdersToParty(loserId: Long, survivorId: Long)

    @Query("UPDATE schemes SET partyId = :survivorId WHERE partyId = :loserId")
    suspend fun reassignSchemesToParty(loserId: Long, survivorId: Long)

    /**
     * A customer entered twice, folded into one.
     *
     * Every entry, bill, cheque, and payment plan that pointed at [loserId]
     * now points at [survivorId] instead. The balance needs no arithmetic of
     * its own to stay right — it is only ever a sum over these rows, and the
     * sum does not change because of which party id they carry.
     *
     * [loserId] then goes to the recycle bin exactly like any other deleted
     * customer, but WITHOUT taking its entries with it — they already belong
     * to [survivorId] by the time this line runs. Using [softDeleteParty]
     * here rather than [softDeleteParties] is deliberate: the latter also
     * bins a party's own entries, which would be wrong the moment after this
     * function has just moved them out from under it.
     *
     * One @Transaction, so a crash partway can never leave some of a
     * customer's book moved to the survivor and the rest still scattered
     * under the old id.
     */
    @Transaction
    suspend fun mergeParty(loserId: Long, survivorId: Long, now: Long = System.currentTimeMillis()): Boolean {
        // A customer and a supplier are never made one (the owner, 22 Dec 2026, H7-03): what "I got" means in the drawer
        // hangs on which of the two he is, so a merge moved cash on days already closed (H4-07, BC-1578).
        val loser = getParty(loserId) ?: return false
        val survivor = getParty(survivorId) ?: return false
        if (loser.isCustomer != survivor.isCustomer) return false
        // The owner's note on the merged-away record joins the kept one's (schema 43): nothing he wrote about either
        // goes into the bin unseen.
        val loserNote = getParty(loserId)?.note
        if (!loserNote.isNullOrBlank()) getParty(survivorId)?.let { kept ->
            val joined = PartyNote.join(kept.note, loserNote)
            if (joined != kept.note) updateParty(kept.copy(note = joined))
        }
        reassignEntriesToParty(loserId, survivorId)
        reassignBillsToParty(loserId, survivorId)
        reassignChequesToParty(loserId, survivorId)
        reassignPlansToParty(loserId, survivorId)
        // The counter's own rows follow too (22 Oct 2026, the review): tickets, returns, points, orders and
        // schemes stayed on the binned duplicate, so a return went to a customer in the bin and the points
        // were gone from the one kept.
        reassignSalesToParty(loserId, survivorId)
        reassignReturnsToParty(loserId, survivorId)
        reassignLoyaltyToParty(loserId, survivorId)
        reassignOrdersToParty(loserId, survivorId)
        reassignSchemesToParty(loserId, survivorId)
        // The page the customer was sent goes on showing his account (24 Dec 2026, BC-3488).
        CustomerLink.followMerge(this, loser.uid, survivor.uid)
        // The card printed for him opens it too (BC-2934).
        CardFollow.merged(this, loser, survivor)
        softDeleteParty(loserId, now)
        return true
    }

    /**
     * A whole suspected-duplicate group folded into one survivor at once.
     *
     * One @Transaction across every loser in the group, for the same reason
     * [softDeleteParties] batches its parties under one: a group of three or
     * four found together should merge together, not leave the owner with
     * two folded in and a third stuck half-done by a crash between them.
     * One of the other kind (customer, supplier) stays as he is; returns how many were folded in.
     */
    @Transaction
    suspend fun mergeParties(loserIds: List<Long>, survivorId: Long, now: Long = System.currentTimeMillis()): Int {
        // Each one's lasting id is read first: an old seal's proof needs it after he is purged ([PartyMerges], H1-05).
        val merged = loserIds.map { it to getParty(it)?.uid }.filter { mergeParty(it.first, survivorId, now) }
        if (merged.isEmpty()) return 0
        // Who merged whom, in the same transaction (3 Nov 2026 audit, L14): the customers merged away, by id and uid.
        log(AuditAction.PARTY_MERGED, Access.userName, "parties", survivorId, PartyMerges.detail(merged))
        return merged.size
    }

    /**
     * Records that the owner looked at a suspected-duplicate group and
     * confirmed it is not one. REPLACE, not IGNORE: if the same key is ever
     * dismissed twice — it should not normally reach the screen a second
     * time once dismissed, but a crash or an old cached list could still
     * show it — this keeps the newer timestamp rather than failing on the
     * primary key.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun dismissDuplicate(dismissed: DismissedDuplicate)

    /**
     * Every group key the owner has already ruled out, for
     * [com.innovation313.roshankhata.ui.DuplicateDetector.find] to skip.
     */
    @Query("SELECT partyIdsKey FROM dismissed_duplicates")
    suspend fun getDismissedDuplicateKeys(): List<String>

    // Backup: the owner's "not a duplicate" decisions are their work too — a
    // phone move that lost them would resurface every dismissed suggestion. No
    // foreign key, no parent, so this is a plain wipe-and-restore.
    @Query("SELECT * FROM dismissed_duplicates")
    suspend fun allDismissedDuplicatesForBackup(): List<DismissedDuplicate>

    @Query("DELETE FROM dismissed_duplicates")
    suspend fun wipeDismissedDuplicates()

    @Insert
    suspend fun restoreDismissedDuplicates(items: List<DismissedDuplicate>)

    // ---------- Counter sales (POS Phase 1, v32) ----------
    //
    // A sale is posted in ONE transaction: its document, its lines, its
    // payments, and every khata or cashbook row they become. Either the whole
    // ticket stands or none of it does — a receipt handed over must never
    // describe money the book does not hold, nor the other way round.

    @Insert
    suspend fun insertSale(sale: Sale): Long

    @Insert
    suspend fun insertSaleItems(items: List<SaleItem>)

    @Insert
    suspend fun insertSalePayment(payment: SalePayment): Long

    @Update
    suspend fun updateSale(sale: Sale)

    @Insert
    suspend fun insertAuditRow(row: AuditLog): Long

    /** The seal of the newest row in the log (null for an empty log, or one whose newest row predates the seal). */
    @Query("SELECT hash FROM audit_log ORDER BY id DESC LIMIT 1")
    suspend fun lastAuditHash(): String?

    /**
     * One row in the log, sealed onto the row before it ([AuditChain],
     * schema 36). Every audit write goes through here, so the chain has no
     * gap a screen could open by writing around it.
     */
    @Transaction
    suspend fun insertAudit(row: AuditLog): Long {
        val fresh = row.copy(id = 0)
        return insertAuditRow(fresh.copy(hash = AuditChain.hashOf(lastAuditHash(), fresh)))
    }

    @Query("SELECT * FROM sales WHERE id = :id")
    suspend fun getSale(id: Long): Sale?

    @Query("SELECT * FROM sale_items WHERE saleId = :saleId AND isDeleted = 0 ORDER BY lineNo ASC, id ASC")
    suspend fun saleItems(saleId: Long): List<SaleItem>

    @Query("SELECT * FROM sale_payments WHERE saleId = :saleId ORDER BY id ASC")
    suspend fun salePayments(saleId: Long): List<SalePayment>

    /** The whole ticket, for a receipt or a void. */
    @Transaction
    suspend fun saleWithLines(id: Long): SaleWithLines? {
        val sale = getSale(id) ?: return null
        return SaleWithLines(sale, saleItems(id), salePayments(id))
    }

    /**
     * The largest S- number ever handed out, binned and voided tickets
     * included: a number once printed is never printed again. Numbers are
     * written with Latin digits, so the cast is exact.
     */
    @Query("SELECT COALESCE(MAX(CAST(SUBSTR(saleNumber, 3) AS INTEGER)), 0) FROM sales WHERE saleNumber LIKE 'S-%'")
    suspend fun highestSaleNumber(): Int

    @Query(
        """
        SELECT s.id, s.saleNumber, s.customerName, s.timestamp, s.grandTotal, s.paidTotal, s.status,
               (SELECT COUNT(*) FROM sale_items i WHERE i.saleId = s.id AND i.isDeleted = 0) AS itemCount
        FROM sales s WHERE s.isDeleted = 0 AND s.status != 'held'
        ORDER BY s.timestamp DESC, s.id DESC
        """
    )
    fun observeSales(): Flow<List<SaleSummary>>

    /**
     * The newest [limit] tickets (23 Oct 2026, the review: the Windows counter
     * read every ticket ever made, a COUNT per row, to show eight). The lines
     * are counted only for the tickets shown.
     */
    @Query(
        """
        SELECT s.id, s.saleNumber, s.customerName, s.timestamp, s.grandTotal, s.paidTotal, s.status,
               (SELECT COUNT(*) FROM sale_items i WHERE i.saleId = s.id AND i.isDeleted = 0) AS itemCount
        FROM (
          SELECT * FROM sales WHERE isDeleted = 0 AND status != 'held'
          ORDER BY timestamp DESC, id DESC LIMIT :limit
        ) s
        ORDER BY s.timestamp DESC, s.id DESC
        """
    )
    fun observeRecentSales(limit: Int): Flow<List<SaleSummary>>

    /**
     * Every ticket of a span, done and voided, newest first: the counter's ticket LIST (a binned customer's ticket stays
     * findable, to open, reprint or void). A figure reads [countedSalesBetween] (BC-1041).
     */
    @Query(
        """
        SELECT s.id, s.saleNumber, s.customerName, s.timestamp, s.grandTotal, s.paidTotal, s.status,
               (SELECT COUNT(*) FROM sale_items i WHERE i.saleId = s.id AND i.isDeleted = 0) AS itemCount
        FROM sales s WHERE s.isDeleted = 0 AND s.status != 'held' AND s.timestamp >= :from AND s.timestamp < :to
        ORDER BY s.timestamp DESC, s.id DESC
        """
    )
    suspend fun salesBetween(from: Long, to: Long): List<SaleSummary>

    /**
     * The tickets a span's figures count (the Z report, Hudhud's tickets): [salesBetween] less a customer in the recycle
     * bin (BC-1041, 14 Dec 2026). BC-981 took his live khata rows out of the sales total, while the Z report took its
     * ticket count, payments and on-account from here and its sales from [salesTotalBetween]: one report, two figures.
     * A walk-in's ticket (no customer) always counts.
     */
    @Query(
        """
        SELECT s.id, s.saleNumber, s.customerName, s.timestamp, s.grandTotal, s.paidTotal, s.status,
               (SELECT COUNT(*) FROM sale_items i WHERE i.saleId = s.id AND i.isDeleted = 0) AS itemCount
        FROM sales s WHERE s.isDeleted = 0 AND s.status != 'held' AND s.timestamp >= :from AND s.timestamp < :to
          AND (s.partyId IS NULL OR s.partyId NOT IN (SELECT id FROM parties WHERE isDeleted = 1))
        ORDER BY s.timestamp DESC, s.id DESC
        """
    )
    suspend fun countedSalesBetween(from: Long, to: Long): List<SaleSummary>

    // ---- Hudhud's reads of the counter's books (15 Nov 2026, the catalog's counter group). Read only, a short span at a time
    // (lesson 70): every list is cut at its own limit and the sums are one aggregate each.

    /** The biggest finished tickets of a span (what the counter rang up), newest first among equals. */
    @Query(
        """
        SELECT s.id, s.saleNumber, s.customerName, s.timestamp, s.grandTotal, s.paidTotal, s.status,
               (SELECT COUNT(*) FROM sale_items i WHERE i.saleId = s.id AND i.isDeleted = 0) AS itemCount
        FROM sales s WHERE s.isDeleted = 0 AND s.status = 'done' AND s.timestamp >= :from AND s.timestamp < :to
          AND (s.partyId IS NULL OR s.partyId NOT IN (SELECT id FROM parties WHERE isDeleted = 1))
        ORDER BY s.grandTotal DESC, s.id DESC LIMIT :limit
        """
    )
    suspend fun biggestSalesBetween(from: Long, to: Long, limit: Int): List<SaleSummary>

    /** The newest finished ticket (null in a book with none). */
    @Query("SELECT id FROM sales WHERE isDeleted = 0 AND status = 'done' ORDER BY timestamp DESC, id DESC LIMIT 1")
    suspend fun newestSaleId(): Long?

    /** What each cashier rang up over a span: the tickets and their total (a null name is the owner). */
    @Query(
        "SELECT createdBy AS cashier, COUNT(*) AS tickets, COALESCE(SUM(grandTotal), 0) AS total FROM sales " +
        "WHERE isDeleted = 0 AND status = 'done' AND timestamp >= :from AND timestamp < :to " +
        "AND (partyId IS NULL OR partyId NOT IN (SELECT id FROM parties WHERE isDeleted = 1)) GROUP BY createdBy ORDER BY total DESC"
    )
    suspend fun salesByCashierBetween(from: Long, to: Long): List<CashierTotal>

    /** Tickets voided over a span (by the day they were voided), who rang each up and, from the audit row, who voided it. */
    @Query(
        """
        SELECT s.id AS id, s.saleNumber AS docNumber, s.customerName AS customerName, s.grandTotal AS amount,
               COALESCE(s.voidedAt, s.timestamp) AS whenAt, s.voidReason AS reason, s.createdBy AS rungBy,
               (SELECT a.user FROM audit_log a WHERE a.action = 'sale_voided' AND a.refTable = 'sales' AND a.refId = s.id
                ORDER BY a.id DESC LIMIT 1) AS voidedBy,
               0 AS isReturn
        FROM sales s WHERE s.isDeleted = 0 AND s.status = 'void' AND (s.partyId IS NULL OR s.partyId NOT IN (SELECT id FROM parties WHERE isDeleted = 1))
          AND COALESCE(s.voidedAt, s.timestamp) >= :from AND COALESCE(s.voidedAt, s.timestamp) < :to
        ORDER BY whenAt DESC, s.id DESC LIMIT :limit
        """
    )
    suspend fun voidedSalesBetween(from: Long, to: Long, limit: Int): List<VoidedDoc>

    /** Returns voided over a span, in the same shape. */
    @Query(
        """
        SELECT r.id AS id, r.returnNumber AS docNumber, r.customerName AS customerName, r.total AS amount,
               COALESCE(r.voidedAt, r.timestamp) AS whenAt, r.voidReason AS reason, r.createdBy AS rungBy,
               (SELECT a.user FROM audit_log a WHERE a.action = 'return_voided' AND a.refTable = 'sale_returns' AND a.refId = r.id
                ORDER BY a.id DESC LIMIT 1) AS voidedBy,
               1 AS isReturn
        FROM sale_returns r WHERE r.isDeleted = 0 AND r.status = 'void' AND (r.partyId IS NULL OR r.partyId NOT IN (SELECT id FROM parties WHERE isDeleted = 1))
          AND COALESCE(r.voidedAt, r.timestamp) >= :from AND COALESCE(r.voidedAt, r.timestamp) < :to
        ORDER BY whenAt DESC, r.id DESC LIMIT :limit
        """
    )
    suspend fun voidedReturnsBetween(from: Long, to: Long, limit: Int): List<VoidedDoc>

    /**
     * How many tickets were voided over a span and what they came to, counted in SQL with no row limit (BC-1313, 15 Dec 2026, batch F2): the
     * voided card read the newest 200 and counted those, so a long span was told short. The same rows as [voidedSalesBetween].
     */
    @Query(
        "SELECT COUNT(*) AS n, COALESCE(SUM(s.grandTotal), 0) AS worth FROM sales s WHERE s.isDeleted = 0 AND s.status = 'void' " +
            "AND (s.partyId IS NULL OR s.partyId NOT IN (SELECT id FROM parties WHERE isDeleted = 1)) " +
            "AND COALESCE(s.voidedAt, s.timestamp) >= :from AND COALESCE(s.voidedAt, s.timestamp) < :to"
    )
    suspend fun voidedSalesCount(from: Long, to: Long): DocCount

    /** [voidedSalesCount] for returns: the same rows as [voidedReturnsBetween], counted with no row limit (BC-1313). */
    @Query(
        "SELECT COUNT(*) AS n, COALESCE(SUM(r.total), 0) AS worth FROM sale_returns r WHERE r.isDeleted = 0 AND r.status = 'void' " +
            "AND (r.partyId IS NULL OR r.partyId NOT IN (SELECT id FROM parties WHERE isDeleted = 1)) " +
            "AND COALESCE(r.voidedAt, r.timestamp) >= :from AND COALESCE(r.voidedAt, r.timestamp) < :to"
    )
    suspend fun voidedReturnsCount(from: Long, to: Long): DocCount

    /** Finished returns over a span with the reason, the way the refund was made and who took it. */
    @Query(
        """
        SELECT r.id AS id, r.returnNumber AS docNumber, r.customerName AS customerName, r.timestamp AS whenAt, r.total AS amount,
               r.refundMethod AS refundMethod, r.refundAmount AS refundAmount, r.reason AS reason, r.note AS note, r.createdBy AS rungBy
        FROM sale_returns r WHERE r.isDeleted = 0 AND r.status = 'done' AND r.timestamp >= :from AND r.timestamp < :to
          AND (r.partyId IS NULL OR r.partyId NOT IN (SELECT id FROM parties WHERE isDeleted = 1))
        ORDER BY r.timestamp DESC, r.id DESC LIMIT :limit
        """
    )
    suspend fun returnsWhyBetween(from: Long, to: Long, limit: Int): List<ReturnWhy>

    /**
     * The finished returns of a span counted by the reason as it was typed, with no row limit (BC-1313, 15 Dec 2026, batch F2): the reasons card
     * read the newest 500 returns and counted those, and said nothing of the rest. The same rows as [returnsWhyBetween]; the spellings are joined
     * by [ReturnTallies.reasons].
     */
    @Query(
        """
        SELECT r.reason AS reason, COUNT(*) AS n, COALESCE(SUM(r.total), 0) AS worth, MAX(r.timestamp) AS newestAt, MAX(r.id) AS newestId
        FROM sale_returns r WHERE r.isDeleted = 0 AND r.status = 'done' AND r.timestamp >= :from AND r.timestamp < :to
          AND (r.partyId IS NULL OR r.partyId NOT IN (SELECT id FROM parties WHERE isDeleted = 1))
        GROUP BY r.reason
        """
    )
    suspend fun returnReasonsBetween(from: Long, to: Long): List<ReasonCount>

    /** The finished returns of a span counted by the way the money went back, with no row limit (BC-1313): the ways card. */
    @Query(
        """
        SELECT r.refundMethod AS refundMethod, COUNT(*) AS n, COALESCE(SUM(r.total), 0) AS worth, COALESCE(SUM(r.refundAmount), 0) AS refunded
        FROM sale_returns r WHERE r.isDeleted = 0 AND r.status = 'done' AND r.timestamp >= :from AND r.timestamp < :to
          AND (r.partyId IS NULL OR r.partyId NOT IN (SELECT id FROM parties WHERE isDeleted = 1))
        GROUP BY r.refundMethod
        """
    )
    suspend fun returnWaysBetween(from: Long, to: Long): List<WayCount>

    /**
     * The lines of the finished returns of a span: what came back, each with its return and that return's own total (BC-1312, 15 Dec 2026, batch
     * F2: the goods card prices the lines so that a return's lines add to its total, [ReturnTallies.goods]). Newest return first, its lines in
     * their order, so a read cut at [limit] (the card then says the span is too long) cuts between returns.
     */
    @Query(
        """
        SELECT i.returnId AS returnId, i.id AS lineId, i.lineNo AS lineNo, i.itemName AS itemName, i.quantity AS quantity, i.unit AS unit,
               i.rate AS rate, r.total AS returnTotal
        FROM sale_return_items i JOIN sale_returns r ON r.id = i.returnId
        WHERE i.isDeleted = 0 AND r.isDeleted = 0 AND r.status = 'done' AND r.timestamp >= :from AND r.timestamp < :to
          AND (r.partyId IS NULL OR r.partyId NOT IN (SELECT id FROM parties WHERE isDeleted = 1))
        ORDER BY r.timestamp DESC, r.id DESC, i.lineNo, i.id
        LIMIT :limit
        """
    )
    suspend fun returnedGoodsBetween(from: Long, to: Long, limit: Int): List<ReturnGoodsLine>

    /** The stock's own corrections over a span, newest first (a count, damage, expiry, theft, other, a transfer). */
    @Query("SELECT * FROM stock_adjustments WHERE isDeleted = 0 AND timestamp >= :from AND timestamp < :to ORDER BY timestamp DESC, id DESC LIMIT :limit")
    suspend fun adjustmentsBetween(from: Long, to: Long, limit: Int): List<StockAdjustment>

    /**
     * Loyalty points written over a span, one signed figure a row, and whether a RETURN wrote it (BC-1271, 15 Dec 2026, batch F1): a return's rows
     * bear its own number as their note and its ticket's id ([postReturn]), so a return of the same ticket with that number marks them. Without the
     * mark, the points a return took back read as points spent, and the points it gave back as points earned. No schema change.
     *
     * Batch F2 (15 Dec 2026): whether a VOID wrote it (BC-1321): voiding a ticket whose points were already spent writes a positive row with no
     * ticket id and the voided ticket's number as its note, so the customer's balance does not go below nought ([voidSale]); it was told as points
     * earned. And a customer in the Recycle Bin is in no row (BC-1270): his rows (only from live sync or a merge) were in the figure and he was named.
     */
    @Query(
        "SELECT partyId AS partyId, points AS points, " +
            "EXISTS (SELECT 1 FROM sale_returns r WHERE r.saleId = loyalty.saleId AND r.returnNumber = loyalty.note) AS byReturn, " +
            "(loyalty.saleId IS NULL AND loyalty.points > 0 AND EXISTS (SELECT 1 FROM sales s WHERE s.saleNumber = loyalty.note " +
            "AND s.status = 'void' AND s.partyId = loyalty.partyId)) AS byVoid " +
            "FROM loyalty WHERE isDeleted = 0 AND timestamp >= :from AND timestamp < :to " +
            "AND partyId NOT IN (SELECT id FROM parties WHERE isDeleted = 1) LIMIT :limit"
    )
    suspend fun pointMovesBetween(from: Long, to: Long, limit: Int): List<PointMove>

    /**
     * One customer's loyalty rows over a span, every one of them (BC-1320, 15 Dec 2026, batch F2): the one-customer card read at most 5,000 rows of
     * the whole shop in no order and then kept his, so in a big book his earned and spent could be short or nought. Told by kind as
     * [pointMovesBetween] tells them.
     */
    @Query(
        "SELECT partyId AS partyId, points AS points, " +
            "EXISTS (SELECT 1 FROM sale_returns r WHERE r.saleId = loyalty.saleId AND r.returnNumber = loyalty.note) AS byReturn, " +
            "(loyalty.saleId IS NULL AND loyalty.points > 0 AND EXISTS (SELECT 1 FROM sales s WHERE s.saleNumber = loyalty.note " +
            "AND s.status = 'void' AND s.partyId = loyalty.partyId)) AS byVoid " +
            "FROM loyalty WHERE isDeleted = 0 AND partyId = :partyId AND timestamp >= :from AND timestamp < :to"
    )
    suspend fun pointMovesOfPartyBetween(partyId: Long, from: Long, to: Long): List<PointMove>

    /** The round-off the finished tickets of a span carried (down is negative), as the day report's tickets add up. */
    @Query("SELECT COALESCE(SUM(roundOff), 0) FROM sales WHERE isDeleted = 0 AND status = 'done' AND timestamp >= :from AND timestamp < :to " +
           "AND (partyId IS NULL OR partyId NOT IN (SELECT id FROM parties WHERE isDeleted = 1))")
    suspend fun roundOffBetween(from: Long, to: Long): Double

    /** The rows of the newest stock count: every difference the count wrote, all with its one moment. */
    @Query(
        """
        SELECT * FROM stock_adjustments WHERE isDeleted = 0 AND reason = 'count'
          AND timestamp = (SELECT MAX(timestamp) FROM stock_adjustments WHERE isDeleted = 0 AND reason = 'count')
        ORDER BY id LIMIT 500
        """
    )
    suspend fun lastCountRows(): List<StockAdjustment>

    /** The days closed over a span of day numbers, newest first. */
    @Query("SELECT * FROM day_close WHERE day >= :fromDay AND day < :toDay ORDER BY day DESC LIMIT :limit")
    suspend fun dayClosesBetween(fromDay: Long, toDay: Long, limit: Int): List<DayClose>

    /** The tickets parked at the counter, oldest first. */
    @Query(
        """
        SELECT s.id, s.saleNumber, s.customerName, s.timestamp, s.grandTotal, s.paidTotal, s.status,
               (SELECT COUNT(*) FROM sale_items i WHERE i.saleId = s.id AND i.isDeleted = 0) AS itemCount
        FROM sales s WHERE s.isDeleted = 0 AND s.status = 'held' AND s.jobState IS NULL ORDER BY s.timestamp ASC
        """
    )
    fun observeHeldSales(): Flow<List<SaleSummary>>

    @Query("SELECT COUNT(*) FROM sales WHERE isDeleted = 0 AND status = 'held' AND jobState IS NULL")
    fun observeHeldCount(): Flow<Int>

    @Query(
        """
        SELECT s.id, s.saleNumber, s.customerName, s.timestamp, s.grandTotal, s.paidTotal, s.status,
               (SELECT COUNT(*) FROM sale_items i WHERE i.saleId = s.id AND i.isDeleted = 0) AS itemCount
        FROM sales s WHERE s.isDeleted = 0 AND s.status = 'held' AND s.jobState IS NULL ORDER BY s.timestamp ASC
        """
    )
    suspend fun heldSalesOnce(): List<SaleSummary>

    /** Today's posted tickets: how many and what they came to, for the counter's head (a binned customer's not: BC-1041). */
    @Query("SELECT COUNT(*) FROM sales WHERE isDeleted = 0 AND status = 'done' AND timestamp >= :from AND timestamp < :to " +
           "AND (partyId IS NULL OR partyId NOT IN (SELECT id FROM parties WHERE isDeleted = 1))")
    suspend fun doneSaleCount(from: Long, to: Long): Int

    /** A live product by the code on its pack; null when none carries it. */
    @Query("SELECT * FROM products WHERE barcode = :code AND isDeleted = 0 LIMIT 1")
    suspend fun productByBarcode(code: String): Product?

    /**
     * The last rate the shop paid for this product, off its newest supplier
     * bill line — the cost a sale's profit is measured against when the
     * product carries no cost price of its own.
     */
    @Query(
        "SELECT bi.rate FROM bill_items bi JOIN supplier_bills b ON b.id = bi.billId " +
        "WHERE bi.productId = :productId AND bi.isDeleted = 0 AND b.isDeleted = 0 AND bi.rate IS NOT NULL " +
        "ORDER BY b.billDate DESC, bi.id DESC LIMIT 1"
    )
    suspend fun lastPurchaseRate(productId: Long): Double?

    /**
     * Ring a ticket up. [sale]'s figures are RECOMPUTED here from the lines
     * (the screen's totals are shown, never trusted), the checks in
     * [SaleMath.check] run again, and then, in this one transaction:
     *
     *  - the sale, its lines and its payments are written, numbered S-;
     *  - a customer's sale becomes a khata "I gave" of the grand total with
     *    the goods as its lines (so the ledger, the statement, the stock and
     *    the season book all see it as they see any sale), and each payment
     *    an "I got" paired to it, carrying its method;
     *  - a walk-in's payments become cashbook income, each with its method;
     *  - one audit row.
     *
     * Returns the sale's id. Throws [IllegalArgumentException] on a ticket
     * that fails its checks — nothing is written, and the screen shows the
     * problem it should already have caught.
     */
    @Transaction
    suspend fun postSale(
        sale: Sale,
        items: List<SaleItem>,
        payments: List<SalePayment>,
        roundToWhole: Boolean = false,
        /**
         * Per line of [items], the batches it comes from ([Fefo]; null = as
         * it is). The totals are worked out on the lines as rung up, then
         * each line is written once per batch, its money split to the paisa.
         */
        batches: List<List<Fefo.Take>?>? = null,
        /**
         * Loyalty points the customer spends on this ticket (21 Oct 2026):
         * their worth is already inside [Sale.discountAmount]. Checked here
         * against the customer's points and the book's rule.
         */
        pointsUsed: Double = 0.0,
        /**
         * The held ticket this sale was rung up from: taken off the hook in
         * the same transaction (22 Oct 2026, the review: a crash between the
         * two left it on the list, to be rung up a second time).
         */
        heldId: Long? = null,
        /**
         * Audit rows the screen asked for (a manager's discount, a changed
         * price): written here, against this sale, inside its transaction
         * (22 Oct 2026, the review: written before, they named no sale and
         * stayed when the ticket was then refused).
         */
        notes: List<AuditLog> = emptyList(),
        /** The numbers the book says were sold before that the owner said yes to ([Serials.AlreadySold]): the shop bought them back. */
        soldAgain: Set<String> = emptySet()
    ): Long {
        // The pieces' numbers in their one spelling, as many as the pieces at most, and none twice on the ticket (schema 47).
        val lines = items.filter { !it.isDeleted }.map { if (it.serials == null) it else it.copy(serials = Serials.kept(it.serials)) }
        if (Serials.twice(items.filter { !it.isDeleted }.map { it.serials }) != null) throw SaleMath.Refused(SaleMath.Problem.SERIAL_TWICE)
        for (l in lines) if (Serials.of(l.serials).size > l.quantity * Units.factor(l.productId?.let { productById(it) }.takeIf { l.serials != null }, l.unit) + 1e-9)
            throw SaleMath.Refused(SaleMath.Problem.SERIALS_OVER)
        Serials.standing(this, lines.flatMapTo(HashSet()) { Serials.of(it.serials) } - soldAgain)?.let { throw Serials.AlreadySold(it) }
        val totals = SaleMath.totals(lines, sale.discountAmount, sale.taxPercent, roundToWhole)
        val hasParty = sale.partyId != null
        // Not to a customer in the recycle bin (22 Oct 2026, the review): his rows would count nowhere.
        if (hasParty && getParty(sale.partyId!!)?.isDeleted != false)
            throw CounterRefused(CounterRefused.Why.CUSTOMER_BINNED, "sale refused: the customer is in the recycle bin")
        // The held ticket it came off must still be on the hook (23 Oct 2026, the review): two counters (or the
        // phone and the computer) that both resumed one parked ticket each rang it up — charged twice, stock out twice.
        // And never twice from one held ticket (17 Nov 2026, the audit's L002): the sale carries the held ticket's name
        // ([Sale.heldUid], the first of its line), so a sale another device made from it is seen here even when that
        // device's drop has not arrived yet; one both devices made before either heard of the other is a conflict for the
        // owner once they meet ([LiveSync]'s counter checks).
        val heldFrom: String? = heldId?.let { h -> heldStillOpen(h, "sale refused") }
        SaleMath.check(lines, payments, totals.grandTotal, hasParty)?.let {
            throw SaleMath.Refused(it)
        }
        val paid = SaleMath.paid(payments)
        val number = SaleNumber.next(highestSaleNumber())
        val gotIds = ArrayList<Long?>()
        val cashIds = ArrayList<Long?>()

        // Reserve the id first: the khata and cashbook rows point back at it.
        val saleId = insertSale(
            sale.copy(
                id = 0, saleNumber = number, status = SaleStatus.DONE,
                subtotal = totals.subtotal, discountAmount = totals.discount,
                taxAmount = totals.tax, roundOff = totals.roundOff,
                grandTotal = totals.grandTotal, paidTotal = paid,
                ledgerEntryId = null, voidReason = null, voidedAt = null,
                isDeleted = false, deletedAt = null, heldUid = heldFrom,
                // His percent as it stands today, whatever the screen held; the card's own fields stay on the card (schema 47).
                commissionPercent = sale.soldBy?.let { Commission.kept(staffById(it)?.commissionPercent) },
                jobState = null, jobItem = null, jobFault = null, jobPhone = null, jobDue = null, jobAdvanceId = null
            )
        )
        // Each line keeps its own tax (schema 36), worked out once, as the totals were;
        // then each is written once per batch it comes from (FEFO), its money split exactly.
        val lineTax = SaleMath.lineTaxes(lines, totals.discount, sale.taxPercent)
        val written = lines.flatMapIndexed { i, l ->
            val tax = lineTax[i].takeIf { it > 0.0 }
            val takes = batches?.getOrNull(i)
            if (takes == null) listOf(l.copy(taxAmount = tax)) else Serials.spread(l, Fefo.split(l, takes, tax), l.productId?.let { productById(it) }.takeIf { l.serials != null })
        }
        insertSaleItems(written.mapIndexed { i, l -> l.copy(id = 0, saleId = saleId, lineNo = i, isDeleted = false) })

        if (hasParty) {
            val partyId = sale.partyId!!
            val ledgerId = insertEntryWithItems(
                LedgerEntry(
                    partyId = partyId, amount = totals.grandTotal, isGiven = true,
                    // The ticket's number leads the note, as a return's does, so the statement and the receipt agree
                    // (8 Nov review L115: S-000123 on the receipt, RK-000456 on the statement).
                    note = listOfNotNull(number, sale.note?.takeIf { it.isNotBlank() }).joinToString(" · "), entryNumber = "",
                    timestamp = sale.timestamp, createdBy = sale.createdBy, saleId = saleId
                ),
                written.map { l ->
                    EntryItem(
                        entryId = 0, itemName = l.itemName, quantity = l.quantity, unit = l.unit,
                        rate = l.rate, productId = l.productId, billItemId = l.billItemId
                    )
                }
            )
            payments.forEachIndexed { i, p ->
                gotIds += insertEntryNumbered(
                    LedgerEntry(
                        partyId = partyId, amount = LineMath.round(p.amount), isGiven = false,
                        note = p.reference?.takeIf { it.isNotBlank() }, entryNumber = "",
                        // The reference is also the payment's own field, so the payment voice's duplicate check
                        // and the statement find it (8 Nov review M42).
                        paymentRef = p.reference?.trim()?.takeIf { it.isNotEmpty() },
                        timestamp = sale.timestamp + 1 + i, paymentMethod = p.method,
                        pairedEntryId = ledgerId, createdBy = sale.createdBy, saleId = saleId
                    )
                )
                cashIds += null
            }
            gotIds.firstOrNull { it != null }?.let { setPairedEntry(ledgerId, it) }
            updateSale(getSale(saleId)!!.copy(ledgerEntryId = ledgerId))
        } else {
            payments.forEachIndexed { i, p ->
                cashIds += insertCashEntry(
                    CashEntry(
                        amount = LineMath.round(p.amount), isIncome = true, category = CashCategory.SALE,
                        note = p.reference?.takeIf { it.isNotBlank() } ?: number,
                        paymentRef = p.reference?.trim()?.takeIf { it.isNotEmpty() },
                        timestamp = sale.timestamp + i, paymentMethod = p.method, saleId = saleId,
                        createdBy = sale.createdBy
                    )
                )
                gotIds += null
            }
        }
        payments.forEachIndexed { i, p ->
            insertSalePayment(
                p.copy(id = 0, saleId = saleId, amount = LineMath.round(p.amount),
                    ledgerEntryId = gotIds[i], cashEntryId = cashIds[i])
            )
        }
        // Loyalty (21 Oct 2026): the points spent (already in the discount) and the points earned.
        if (hasParty) {
            val partyId = sale.partyId!!
            val rule = Loyalty.rule(this)
            if (pointsUsed > 0.0) {
                require(rule != null) { "sale refused: loyalty is off" }
                require(pointsUsed <= loyaltyBalance(partyId) + Money.halfCoin) { "sale refused: not enough points" }
                require(rule.value(pointsUsed) <= totals.discount + Money.halfCoin) { "sale refused: the points are not in the discount" }
                insertLoyalty(LoyaltyEntry(partyId = partyId, saleId = saleId, points = -LineMath.round(pointsUsed), timestamp = sale.timestamp, note = number))
            }
            rule?.earned(totals.grandTotal)?.takeIf { it > 0.0 }?.let {
                insertLoyalty(LoyaltyEntry(partyId = partyId, saleId = saleId, points = it, timestamp = sale.timestamp + 1, note = number))
            }
        } else require(pointsUsed <= 0.0) { "sale refused: points need a customer" }
        insertAudit(
            AuditLog(
                user = sale.createdBy ?: Access.userName, action = AuditAction.SALE_POSTED, refTable = "sales", refId = saleId,
                detail = "$number ${"%.2f".format(Digits.FIGURES, totals.grandTotal)}"
            )
        )
        for (n in notes) insertAudit(n.copy(id = 0, refTable = "sales", refId = saleId, detail = listOfNotNull(number, n.detail).joinToString(" ")))
        heldId?.let { dropHeldSale(it) }
        return saleId
    }

    /**
     * A posted ticket taken back. The sale is marked void with the reason
     * (required), and every row it posted — the khata "I gave", each "I
     * got", each cashbook line — goes to the bin, where the owner can still
     * see it. Stock follows: a binned entry's lines are not counted, and a
     * void sale's lines are not either. Nothing is erased. False if the sale
     * is not a posted one.
     */
    @Transaction
    suspend fun voidSale(saleId: Long, reason: String, user: String? = Access.userName, allowedBy: String? = null): Boolean {
        Access.requireAllowed(Access.Permission.VOID, allowedBy)
        val sale = getSale(saleId) ?: return false
        if (sale.status != SaleStatus.DONE || sale.isDeleted) return false
        if (voidRefusal(saleId) != null) return false
        require(reason.isNotBlank()) { "a void needs its reason" }
        val now = System.currentTimeMillis()
        sale.ledgerEntryId?.let { softDeleteEntry(it, now) }
        for (p in salePayments(saleId)) {
            p.ledgerEntryId?.let { softDeleteEntry(it, now) }
            p.cashEntryId?.let { softDeleteCashEntry(it, now) }
        }
        updateSale(sale.copy(status = SaleStatus.VOID, voidReason = reason.trim(), voidedAt = now))
        // The ticket's A4 invoice goes with it, cancelled — kept on record under its number (30 Oct 2026, the
        // review: a voided ticket left its INV- open, editable, sendable, and counted in the month's figure).
        // A void is never undone, so neither is this; from the state it is in only (lesson 52).
        sale.invoiceId?.let { invId ->
            getInvoice(invId)?.takeIf { !it.isDeleted && DocStatus.isLive(it.status) }?.let { doc ->
                if (setDocStatus(invId, DocStatus.CANCELLED, doc.status) == 1) {
                    insertAudit(AuditLog(user = user, action = AuditAction.DOC_CANCELLED, refTable = "invoices", refId = invId, detail = "${doc.invoiceNumber} · ${sale.saleNumber}"))
                }
            }
        }
        // The points it earned and spent go with it (21 Oct 2026) — never below nothing (22 Oct 2026, the review:
        // points earned here and already spent on another ticket left the customer at minus that much).
        val before = sale.partyId?.let { loyaltyBalance(it) }
        val net = loyaltyOfSale(saleId).sumOf { it.points }
        dropLoyaltyOfSale(saleId)
        if (sale.partyId != null && before != null) {
            val after = LineMath.round(before - net)
            if (after < 0.0) insertLoyalty(LoyaltyEntry(partyId = sale.partyId, points = -after, timestamp = now, note = sale.saleNumber))
        }
        insertAudit(
            AuditLog(
                user = user, action = AuditAction.SALE_VOIDED, refTable = "sales", refId = saleId,
                detail = "${sale.saleNumber} ${reason.trim()}" + Access.allowedNote(allowedBy)
            )
        )
        return true
    }

    /**
     * Why [saleId] may not be voided, or null when it may (21 Oct 2026). A
     * ticket with goods already back would give them back twice (the void
     * bins the sale's own rows, the return's stay); a ticket from a day that
     * has been closed would change that day's counted figures and leave
     * today's drawer short — a return, dated today, is the way for both.
     */
    suspend fun voidRefusal(saleId: Long): SaleMath.VoidRefusal? {
        val sale = getSale(saleId) ?: return SaleMath.VoidRefusal.NOT_DONE
        if (sale.status != SaleStatus.DONE || sale.isDeleted) return SaleMath.VoidRefusal.NOT_DONE
        if (liveReturnsOfSale(saleId) > 0) return SaleMath.VoidRefusal.HAS_RETURNS
        if (dayClosesSince(sale.timestamp) > 0) return SaleMath.VoidRefusal.DAY_CLOSED
        // Its shift is counted and closed (23 Oct 2026, the review): the void would take the cash out of
        // today's drawer while neither shift's figure moved. A return, dated now, counts in the drawer that pays.
        if (closedShiftsCovering(sale.createdBy, sale.timestamp) > 0) return SaleMath.VoidRefusal.SHIFT_CLOSED
        return null
    }

    /** Closed shifts of [user] (null = the owner) that were open at [at]. */
    @Query("SELECT COUNT(*) FROM shifts WHERE closedAt IS NOT NULL AND openedAt <= :at AND closedAt > :at AND ((:user IS NULL AND user IS NULL) OR user = :user)")
    suspend fun closedShiftsCovering(user: String?, at: Long): Int

    @Query("SELECT COUNT(*) FROM sale_returns WHERE saleId = :saleId AND isDeleted = 0 AND status = 'done'")
    suspend fun liveReturnsOfSale(saleId: Long): Int

    @Query("SELECT COUNT(*) FROM day_close WHERE closedAt >= :at")
    suspend fun dayClosesSince(at: Long): Int

    /**
     * Park a ticket: the lines are kept, nothing is posted, no number is
     * taken (a held ticket's number is given when it is rung up, so the S-
     * series stays in the order sales were made). Returns the held row's id.
     * [dropId] is the held ticket this one was resumed from: it comes off the
     * hook in the same transaction (23 Oct 2026, the review: dropped after the
     * insert, a failure between left two held tickets with the same goods).
     */
    @Transaction
    suspend fun holdSale(sale: Sale, items: List<SaleItem>, dropId: Long? = null): Long {
        // A job card opened at the counter and parked again is the card itself with its lines as they now stand (schema 47):
        // as a new held ticket it left the job list, and the card kept lines the counter had changed.
        dropId?.let { getSale(it) }?.takeIf { it.jobState != null && !it.isDeleted }?.let { card ->
            // The card keeps the day it was taken in, so its warranties are counted from there, as many months as were given (BC-3840).
            val day = DayNumber.of(sale.timestamp); val taken = DayNumber.of(card.timestamp)
            return saveJob(card.copy(discountAmount = sale.discountAmount, taxPercent = sale.taxPercent, soldBy = sale.soldBy ?: card.soldBy,
                partyId = sale.partyId ?: card.partyId, customerName = sale.customerName ?: card.customerName),
                items.map { i -> i.copy(warrantyTill = i.warrantyTill?.let { DayNumber.monthsTo(day, it) }?.let { DayNumber.plusMonths(taken, it) }) })
        }
        // Parked again from a held ticket (17 Nov 2026, L002): it keeps that ticket's name, so a sale of either is a sale
        // of both; refused when that ticket was rung up, here or on another device (a dropped one may be parked again).
        val heldFrom: String? = dropId?.let { d ->
            getSale(d)?.takeIf { it.status == SaleStatus.HELD }?.let { old ->
                val root = old.heldUid ?: old.uid
                if (root != null && doneSaleFromHeld(root) != null)
                    throw CounterRefused(CounterRefused.Why.HELD_GONE, "hold refused: the held ticket was already rung up")
                root
            }
        }
        val lines = items.filter { !it.isDeleted && it.itemName.isNotBlank() }
        val totals = SaleMath.totals(lines, sale.discountAmount, sale.taxPercent)
        val id = insertSale(
            sale.copy(
                id = 0, saleNumber = "", status = SaleStatus.HELD,
                subtotal = totals.subtotal, discountAmount = totals.discount, taxAmount = totals.tax,
                roundOff = 0.0, grandTotal = totals.grandTotal, paidTotal = 0.0,
                ledgerEntryId = null, isDeleted = false, deletedAt = null, heldUid = heldFrom
            )
        )
        insertSaleItems(lines.mapIndexed { i, l -> l.copy(id = 0, saleId = id, lineNo = i, isDeleted = false) })
        insertAudit(AuditLog(user = sale.createdBy, action = AuditAction.SALE_HELD, refTable = "sales", refId = id))
        if (dropId != null && dropId != id) dropHeldSale(dropId)
        return id
    }

    /**
     * The held ticket [heldId] as a sale may still be rung up from it: on the hook here, and not rung up on any device
     * this book has heard from. Returns its name ([Sale.heldUid] of its line, else its own uid); throws
     * [CounterRefused.Why.HELD_GONE] otherwise. Read inside the caller's transaction.
     */
    suspend fun heldStillOpen(heldId: Long, refused: String): String? {
        val held = getSale(heldId)
        if (held == null || held.status != SaleStatus.HELD || held.isDeleted)
            throw CounterRefused(CounterRefused.Why.HELD_GONE, "$refused: the held ticket was already rung up or dropped")
        val root = held.heldUid ?: held.uid
        if (root != null && doneSaleFromHeld(root) != null)
            throw CounterRefused(CounterRefused.Why.HELD_GONE, "$refused: the held ticket was already rung up on another device")
        return root
    }

    /** A done, live sale rung up from the held ticket named [heldUid] (schema 46), if any. */
    @Query("SELECT id FROM sales WHERE heldUid = :heldUid AND status = 'done' AND isDeleted = 0 LIMIT 1")
    suspend fun doneSaleFromHeld(heldUid: String): Long?

    // ---------- Every trade's needs (schema 47) ----------

    /** The job cards, every open one before the finished ones, so none waiting is past the [limit] (BC-3846); what each came to is read beside it, never kept on it ([JobCard]). */
    @Query(
        """
        SELECT s.id AS id, s.saleNumber AS number, s.partyId AS partyId, s.customerName AS customer, s.jobPhone AS phone, s.jobItem AS item,
               s.jobFault AS fault, s.jobState AS state, s.jobDue AS due, s.timestamp AS takenAt, s.grandTotal AS total,
               COALESCE((SELECT t.amount FROM transactions t WHERE t.id = s.jobAdvanceId AND t.isDeleted = 0), 0) AS advance,
               b.id AS saleId, b.saleNumber AS saleNumber
        FROM sales s LEFT JOIN sales b ON b.id = (SELECT MIN(d.id) FROM sales d WHERE d.heldUid = s.uid AND d.status = 'done' AND d.isDeleted = 0)
        WHERE s.status = 'held' AND s.isDeleted = 0 AND s.jobState IS NOT NULL
        ORDER BY (b.id IS NOT NULL OR s.jobState = 'closed'), s.timestamp DESC, s.id DESC LIMIT :limit
        """
    )
    fun observeJobs(limit: Int = 500): Flow<List<JobRow>>

    @Query("SELECT COALESCE(MAX(CAST(SUBSTR(saleNumber, 3) AS INTEGER)), 0) FROM sales WHERE saleNumber LIKE 'J-%'")
    suspend fun highestJobNumber(): Int

    /** The advance taken for a job as the khata has it now: 0 once its entry is in the bin. */
    @Query("SELECT COALESCE((SELECT t.amount FROM transactions t JOIN sales s ON s.jobAdvanceId = t.id WHERE s.id = :jobId AND t.isDeleted = 0), 0)")
    suspend fun jobAdvance(jobId: Long): Double

    @Update
    suspend fun updateSaleItems(items: List<SaleItem>)

    /**
     * A job card written, new ([Sale.id] 0) or corrected, with its lines set beside the ones saved ([JobCard.match]). [advance] is money taken
     * now, by [method]: a khata "I got" of the customer, once on a card; a card whose advance stands keeps its customer. A name typed with
     * an advance becomes a customer (the one on that phone number, if there is one). Returns the card's id.
     *
     * [opened]: the card as the form opened with it. Only what the form changed is written, onto the card as it stands ([editParty]'s rule):
     * a part, a step or a day the other device wrote while the form was open stays (BC-3845). Null: the card becomes what is given.
     */
    @Transaction
    suspend fun saveJob(given: Sale, lineItems: List<SaleItem>, advance: Double = 0.0, method: String = PaymentMethod.CASH, now: Long = System.currentTimeMillis(),
                        opened: SaleWithLines? = null): Long {
        val was = if (given.id == 0L) null else openJob(given.id)
        val job = if (was == null || opened == null) given else JobCard.over(opened.sale, given, was)
        val items = if (was == null || opened == null) lineItems else JobCard.over(opened.items, lineItems, saleItems(was.id))
        val item = job.jobItem?.trim()?.takeIf { it.isNotEmpty() } ?: throw JobCard.Refused(JobCard.Problem.NO_ITEM)
        val lines = items.filter { !it.isDeleted && it.itemName.isNotBlank() }.map { it.copy(itemName = it.itemName.trim(), serials = Serials.kept(it.serials)) }
        if (lines.any { !it.quantity.isFinite() || it.quantity <= 0.0 || !it.rate.isFinite() || it.rate < 0.0 }) throw JobCard.Refused(JobCard.Problem.BAD_LINE)
        if (!advance.isFinite() || advance < 0.0 || method !in PaymentMethod.ALL) throw JobCard.Refused(JobCard.Problem.BAD_ADVANCE)
        val phone = job.jobPhone?.trim()?.takeIf { it.isNotEmpty() }
        val paidBefore = was?.let { jobAdvance(it.id) } ?: 0.0
        // One advance on a card: more money for the same work is an ordinary payment on the customer's account.
        if (Money.isPositive(advance) && Money.isPositive(paidBefore)) throw JobCard.Refused(JobCard.Problem.BAD_ADVANCE)
        var partyId = if (was != null && Money.isPositive(paidBefore)) was.partyId else job.partyId
        var name = job.customerName?.trim()?.takeIf { it.isNotEmpty() }
        if (partyId == null && name == null) throw JobCard.Refused(JobCard.Problem.NO_CUSTOMER)
        if (partyId == null && Money.isPositive(advance)) {
            val known = if (phone != null) findPartyByPhone(phone) else findPartyByName(name!!)
            partyId = known?.takeIf { it.isCustomer }?.id ?: insertPartyAudited(Party(name = name!!, phone = phone))
        }
        partyId?.let { id ->
            // Said in words: "not saved" alone left the shop pressing Save on a card whose customer is in the bin (BC-3847).
            val him = getParty(id)?.takeIf { !it.isDeleted } ?: throw CounterRefused(CounterRefused.Why.CUSTOMER_BINNED, "job refused: the customer is in the recycle bin")
            name = him.name
        }
        val totals = SaleMath.totals(lines, job.discountAmount, job.taxPercent)
        val advanceId = if (!Money.isPositive(advance)) was?.jobAdvanceId else insertEntryNumbered(
            LedgerEntry(partyId = partyId!!, amount = LineMath.round(advance), isGiven = false, entryNumber = "", note = item,
                timestamp = now, paymentMethod = method, createdBy = Access.userName)
        )
        val row = (was ?: job).copy(
            partyId = partyId, customerName = name, note = job.note?.trim()?.takeIf { it.isNotEmpty() },
            subtotal = totals.subtotal, discountAmount = totals.discount, taxPercent = job.taxPercent, taxAmount = totals.tax, roundOff = 0.0,
            grandTotal = totals.grandTotal, paidTotal = 0.0, soldBy = job.soldBy, commissionPercent = null,
            jobState = job.jobState?.takeIf { it in JobCard.STATES } ?: JobCard.RECEIVED, jobItem = item,
            jobFault = job.jobFault?.trim()?.takeIf { it.isNotEmpty() }, jobPhone = phone, jobDue = job.jobDue, jobAdvanceId = advanceId
        )
        val id = if (was != null) { updateSale(row); was.id } else insertSale(
            row.copy(id = 0, saleNumber = JobCard.number(highestJobNumber()), status = SaleStatus.HELD, timestamp = now, createdBy = Access.userName,
                ledgerEntryId = null, invoiceId = null, voidReason = null, voidedAt = null, isDeleted = false, deletedAt = null, heldUid = null)
        )
        val (changed, added, gone) = JobCard.match(saleItems(id), lines)
        updateSaleItems(changed + gone.map { it.copy(isDeleted = true) })
        insertSaleItems(added.map { it.copy(saleId = id, uid = Uid.next()) })
        log(AuditAction.JOB_SAVED, Access.userName, "sales", id, getSale(id)!!.saleNumber + " " + item + (if (Money.isPositive(advance)) " " + auditAmount(advance) else ""))
        if (was != null && was.jobState != row.jobState) log(AuditAction.JOB_STATE, Access.userName, "sales", id, was.saleNumber + " " + row.jobState)
        return id
    }

    /** The card [id] while it may still be changed; refused when it is gone, no card, or its bill stands. */
    suspend fun openJob(id: Long): Sale {
        val s = getSale(id)?.takeIf { !it.isDeleted && it.status == SaleStatus.HELD && it.jobState != null } ?: throw JobCard.Refused(JobCard.Problem.GONE)
        if (s.uid != null && doneSaleFromHeld(s.uid) != null) throw JobCard.Refused(JobCard.Problem.BILLED)
        return s
    }

    /** A card taken off the list: VOID's right or a PIN. Its advance stays on the customer's account, as money taken. */
    @Transaction
    suspend fun deleteJob(id: Long, allowedBy: String? = null, now: Long = System.currentTimeMillis()) {
        Access.requireAllowed(Access.Permission.VOID, allowedBy)
        val s = openJob(id)
        updateSale(s.copy(isDeleted = true, deletedAt = now))
        log(AuditAction.JOB_DELETED, Access.userName, "sales", id, s.saleNumber + " " + s.jobItem.orEmpty() + Access.allowedNote(allowedBy))
    }

    /** The lines of done tickets that hold [part] of a piece's number, newest first ([Serials.find] reads them exactly). */
    @Query(
        """
        SELECT i.id AS saleItemId, s.id AS saleId, s.saleNumber AS saleNumber, s.timestamp AS timestamp, s.partyId AS partyId, s.customerName AS customer,
               (SELECT p.phone FROM parties p WHERE p.id = s.partyId) AS phone, i.itemName AS itemName, i.rate AS rate, i.serials AS serials, i.warrantyTill AS warrantyTill
        FROM sale_items i JOIN sales s ON s.id = i.saleId
        WHERE i.serials IS NOT NULL AND i.serials LIKE '%' || :part || '%' AND i.isDeleted = 0 AND s.isDeleted = 0 AND s.status = 'done'
        ORDER BY s.timestamp DESC, i.id DESC LIMIT :limit
        """
    )
    suspend fun soldSerialLines(part: String, limit: Int = 200): List<SerialLine>

    @Query(
        """
        SELECT i.saleItemId AS saleItemId, r.returnNumber AS returnNumber, r.timestamp AS timestamp, i.serials AS serials
        FROM sale_return_items i JOIN sale_returns r ON r.id = i.returnId
        WHERE i.serials IS NOT NULL AND i.serials LIKE '%' || :part || '%' AND i.isDeleted = 0 AND r.isDeleted = 0 AND r.status = 'done'
        ORDER BY r.timestamp DESC
        """
    )
    suspend fun returnedSerialLines(part: String): List<SerialBack>

    /** The numbers of one sold line already back on posted returns. */
    @Query(
        "SELECT i.serials FROM sale_return_items i JOIN sale_returns r ON r.id = i.returnId " +
            "WHERE i.saleItemId = :saleItemId AND i.serials IS NOT NULL AND i.isDeleted = 0 AND r.isDeleted = 0 AND r.status = 'done'"
    )
    suspend fun serialsBackOf(saleItemId: Long): List<String>

    /** How much of one sold line is back on posted returns. */
    @Query(
        "SELECT COALESCE(SUM(i.quantity), 0) FROM sale_return_items i JOIN sale_returns r ON r.id = i.returnId " +
            "WHERE i.saleItemId = :saleItemId AND i.isDeleted = 0 AND r.isDeleted = 0 AND r.status = 'done'"
    )
    suspend fun returnedOfLine(saleItemId: Long): Double

    /** The done tickets of [from, to) a worker earns on ([Commission]); a customer in the bin counts nowhere, as in [countedSalesBetween]. */
    @Query(
        """
        SELECT s.soldBy AS staffId, s.commissionPercent AS percent, s.subtotal AS subtotal, s.discountAmount AS discount, s.grandTotal AS grandTotal
        FROM sales s WHERE s.soldBy IS NOT NULL AND s.commissionPercent > 0 AND s.status = 'done' AND s.isDeleted = 0
          AND s.timestamp >= :from AND s.timestamp < :to
          AND (s.partyId IS NULL OR s.partyId NOT IN (SELECT id FROM parties WHERE isDeleted = 1))
        """
    )
    suspend fun commissionTickets(from: Long, to: Long): List<Commission.Ticket>

    /** What came back in [from, to) off tickets a worker earned on, whenever they were sold, each with what had come back before it. */
    @Query(
        """
        SELECT s.soldBy AS staffId, s.commissionPercent AS percent, s.subtotal AS subtotal, s.discountAmount AS discount, s.grandTotal AS grandTotal, r.total AS back,
               COALESCE((SELECT SUM(e.total) FROM sale_returns e WHERE e.saleId = s.id AND e.status = 'done' AND e.isDeleted = 0
                         AND (e.timestamp < r.timestamp OR (e.timestamp = r.timestamp AND e.id < r.id))), 0) AS earlier
        FROM sale_returns r JOIN sales s ON s.id = r.saleId
        WHERE s.soldBy IS NOT NULL AND s.commissionPercent > 0 AND s.status = 'done' AND s.isDeleted = 0 AND r.status = 'done' AND r.isDeleted = 0
          AND r.timestamp >= :from AND r.timestamp < :to
          AND (s.partyId IS NULL OR s.partyId NOT IN (SELECT id FROM parties WHERE isDeleted = 1))
        """
    )
    suspend fun commissionBacks(from: Long, to: Long): List<Commission.Back>

    /** Again whenever a ticket or a return is written: the pay page's commission follows the counter. */
    @Query("SELECT (SELECT COUNT(*) FROM sales) + (SELECT COUNT(*) FROM sale_returns)")
    fun observeCommissionSources(): Flow<Long>

    /** Who may be chosen as the seller of a ticket: the names of those who work here, nothing of their pay. */
    @Query("SELECT id, uid, name FROM staff WHERE isActive = 1 ORDER BY name COLLATE NOCASE")
    suspend fun sellersOnce(): List<StaffName>

    /** Which of the trades' tools this book already uses ([ShopTools]). */
    @Query(
        """
        SELECT EXISTS(SELECT 1 FROM products WHERE isDeleted = 0 AND isService = 1) AS services,
               EXISTS(SELECT 1 FROM sales WHERE isDeleted = 0 AND jobState IS NOT NULL) AS jobs,
               EXISTS(SELECT 1 FROM sale_items WHERE serials IS NOT NULL) AS serials,
               EXISTS(SELECT 1 FROM parties WHERE isDeleted = 0 AND priceTier IS NOT NULL) OR
                 EXISTS(SELECT 1 FROM products WHERE isDeleted = 0 AND (wholesalePrice IS NOT NULL OR dealerPrice IS NOT NULL)) AS tiers,
               EXISTS(SELECT 1 FROM products WHERE isDeleted = 0 AND parentId IS NOT NULL) AS variants,
               EXISTS(SELECT 1 FROM staff WHERE isActive = 1 AND commissionPercent > 0) AS commission
        """
    )
    suspend fun toolsUsed(): ToolsUsed

    /** Again whenever what [toolsUsed] and the owner's switches are read from may have changed; the figure itself says nothing. */
    @Query("SELECT (SELECT COUNT(*) FROM book_settings) + (SELECT COUNT(*) FROM products) + (SELECT COUNT(*) FROM staff) + (SELECT COUNT(*) FROM parties)")
    fun observeToolSources(): Flow<Long>

    /**
     * An item's sizes and colours written at once ([VariantMaker]); one whose name the book has already is passed over and named.
     * EDIT_BOOK's right or a PIN. Returns how many were made, and the names left out.
     */
    @Transaction
    suspend fun addVariants(parentId: Long, labels: List<String>, allowedBy: String? = null): Pair<Int, List<String>> {
        Access.requireAllowed(Access.Permission.EDIT_BOOK, allowedBy)
        val parent = productById(parentId)?.takeIf { !it.isDeleted } ?: return 0 to emptyList()
        // A size of a size hangs under the main item, as the lists group them.
        val main = parent.parentId?.let { productById(it) }?.takeIf { !it.isDeleted } ?: parent
        var made = 0
        val left = ArrayList<String>()
        for (p in VariantMaker.of(main, labels.take(VariantMaker.MAX))) when (val r = addProduct(p, allowedBy)) {
            is ProductAdd.Added -> made++
            is ProductAdd.NameTaken -> left += r.name
            is ProductAdd.BarcodeTaken -> left += p.name
        }
        return made to left
    }

    /**
     * A held ticket taken off the hook (rung up, or dropped): it leaves the list for good. A job card stays where it is: the
     * ticket made from it is what says it is billed, and a void opens it again ([JobCard], schema 47).
     */
    @Query("UPDATE sales SET isDeleted = 1, deletedAt = :now WHERE id = :id AND status = 'held' AND jobState IS NULL")
    suspend fun dropHeldSale(id: Long, now: Long = System.currentTimeMillis())

    /**
     * A held bill removed by hand (22 Dec 2026, the owner's decision): VOID's right or a PIN, and a row with whose bill it
     * was and its total. [dropHeldSale] stays for the counter's own swap (a ticket rung up or parked again). False: gone already.
     */
    @Transaction
    suspend fun dropHeldSaleAudited(id: Long, allowedBy: String? = null): Boolean {
        Access.requireAllowed(Access.Permission.VOID, allowedBy)
        val s = getSale(id)?.takeIf { !it.isDeleted && it.status == SaleStatus.HELD && it.jobState == null } ?: return false
        dropHeldSale(id)
        log(AuditAction.HELD_DROPPED, Access.userName, "sales", id, listOfNotNull(s.customerName?.takeIf { it.isNotBlank() }, auditAmount(s.grandTotal)).joinToString(" \u00b7 ") + Access.allowedNote(allowedBy))
        return true
    }

    /**
     * A spreadsheet of products brought in (POS Phase 2): new names become
     * products, known names are updated field by field, a barcode another
     * product already carries is left off the row. One transaction. Returns
     * (added, updated).
     */
    @Transaction
    suspend fun importProducts(plan: ProductCsv.Plan, user: String? = Access.userName): Pair<Int, Int> {
        var added = 0; var updated = 0
        for (r in plan.toAdd) {
            val p = ProductCsv.newProduct(r)
            val code = p.barcode?.takeIf { productByBarcode(it) == null }
            val old = productByKey(p.nameKey)
            if (old != null) {
                // Named in the file and in the bin (22 Dec 2026, H2-16): it comes back with what the file says, as naming it on
                // a bill brings it back; left out, the file said "added" of a product nobody could find.
                if (old.isDeleted) {
                    updateProduct(ProductCsv.apply(old.copy(isDeleted = false, deletedAt = null), r).let { it.copy(barcode = code ?: old.barcode?.takeIf { b -> productByBarcode(b) == null }) })
                    added++
                }
                continue
            }
            insertProduct(p.copy(barcode = code)); added++
        }
        for ((seen, r) in plan.toUpdate) {
            // As it is now, not as the preview read it: a price the other device put right meanwhile went back (R6a-41, BC-3302).
            val have = productById(seen.id)?.takeIf { !it.isDeleted } ?: continue
            val p = ProductCsv.apply(have, r)
            val owner = p.barcode?.let { productByBarcode(it) }
            val code = if (owner != null && owner.id != have.id) have.barcode else p.barcode
            updateProduct(p.copy(barcode = code)); updated++
        }
        // Written down as the import it was, on both platforms (17 Nov 2026, BC-224: only the computer wrote it, from
        // its screen, in its own language). The detail is language-free: "<added> <updated>" ([ProductImportNote]).
        log(AuditAction.IMPORT, user, ProductImportNote.TABLE, detail = ProductImportNote.detail(added, updated))
        return added to updated
    }

    /**
     * The shop's own EAN-13 for products without a code (POS Phase 2,
     * labels): built from each product's uid ([Barcodes.internalEan13]), the
     * next one when another product already carries it, written once, never
     * to a product that already has one. Returns the
     * products as they now stand.
     */
    @Transaction
    suspend fun assignInternalBarcodes(ids: List<Long>): List<Product> {
        val out = ArrayList<Product>()
        for (id in ids) {
            val p = productById(id) ?: continue
            if (!p.barcode.isNullOrBlank()) { out += p; continue }
            val identity = p.uid?.takeIf { it.isNotBlank() } ?: "row $id"
            val code = generateSequence(0) { it + 1 }.map { Barcodes.internalEan13(identity, it) }.first { productByBarcode(it) == null }
            val coded = p.copy(barcode = code)
            updateProduct(coded)
            out += coded
        }
        return out
    }

    /** [assignInternalBarcodes] by hand (22 Dec 2026, the owner's decision): EDIT_BOOK's right or a PIN, and one row with how many got a code. */
    @Transaction
    suspend fun assignInternalBarcodesAudited(ids: List<Long>, allowedBy: String? = null): List<Product> {
        Access.requireAllowed(Access.Permission.EDIT_BOOK, allowedBy)
        val bare = ids.distinct().filter { id -> productById(id)?.barcode.isNullOrBlank() }.toSet()
        val out = assignInternalBarcodes(ids)
        val given = out.filter { it.id in bare && !it.barcode.isNullOrBlank() }.distinctBy { it.id }.size
        if (given > 0) log(AuditAction.BARCODES_GIVEN, Access.userName, "products", null, given.toString() + Access.allowedNote(allowedBy))
        return out
    }

    // Backup: a sale and its rows, and the audit trail, are the owner's record.
    @Query("SELECT * FROM sales ORDER BY id")
    suspend fun allSalesForBackup(): List<Sale>

    @Query("SELECT * FROM audit_log ORDER BY id")
    suspend fun allAuditForBackup(): List<AuditLog>

    // A page at a time for the backup (22 Oct 2026, the review): the counter's tables grow with every
    // ticket, and were built whole in memory on export and on restore.
    @Query("SELECT * FROM sales WHERE id > :after ORDER BY id LIMIT :limit")
    suspend fun salesPageForBackup(after: Long, limit: Int): List<Sale>

    @Query("SELECT * FROM sale_items WHERE id > :after ORDER BY id LIMIT :limit")
    suspend fun saleItemsPageForBackup(after: Long, limit: Int): List<SaleItem>

    @Query("SELECT * FROM sale_payments WHERE id > :after ORDER BY id LIMIT :limit")
    suspend fun salePaymentsPageForBackup(after: Long, limit: Int): List<SalePayment>

    @Query("SELECT * FROM audit_log WHERE id > :after ORDER BY id LIMIT :limit")
    suspend fun auditPageForBackup(after: Long, limit: Int): List<AuditLog>

    @Query("SELECT * FROM cashbook WHERE id > :after ORDER BY id LIMIT :limit")
    suspend fun cashPageForBackup(after: Long, limit: Int): List<CashEntry>

    /** The newest [limit] rows, every column (the hash too): tests and tools. No card reads it (BC-1272: a capped read, then a span, undercounts). */
    @Query("SELECT * FROM audit_log ORDER BY timestamp DESC, id DESC LIMIT :limit")
    suspend fun latestAudit(limit: Int): List<AuditLog>

    /**
     * How many rows of each action the log holds over [from, to), counted in SQL (BC-1272, 15 Dec 2026, batch F1): the activity card read the
     * newest 5,000 rows and then kept the span's, so a busy counter's older edits and deletes went uncounted. A handful of rows, one per action.
     */
    @Query("SELECT action, COUNT(*) AS n FROM audit_log WHERE timestamp >= :from AND timestamp < :to GROUP BY action")
    suspend fun auditActionCountsBetween(from: Long, to: Long): List<AuditActionCount>

    /** Who wrote rows over [from, to), the latest writer first (BC-1272): the activity card's "By" line, from the whole span. */
    @Query(
        "SELECT user FROM audit_log WHERE timestamp >= :from AND timestamp < :to AND user IS NOT NULL AND TRIM(user) != '' " +
            "GROUP BY user ORDER BY MAX(timestamp) DESC, MAX(id) DESC"
    )
    suspend fun auditUsersBetween(from: Long, to: Long): List<String>

    /**
     * The newest [limit] rows of [from, to) whose action is not one of [quiet], every column the card shows and NO seal (BC-1274, 15 Dec 2026,
     * batch F1: the card never shows a row's hash, so it is not read into memory; the chain is AuditChain's, over [auditSliceAfter]).
     */
    @Query(
        "SELECT id, timestamp, user, action, refTable, refId, detail, NULL AS hash FROM audit_log " +
            "WHERE timestamp >= :from AND timestamp < :to AND action NOT IN (:quiet) ORDER BY timestamp DESC, id DESC LIMIT :limit"
    )
    suspend fun auditLinesBetween(from: Long, to: Long, quiet: List<String>, limit: Int): List<AuditLog>

    @Query("SELECT * FROM audit_log ORDER BY timestamp DESC, id DESC LIMIT :limit")
    fun observeAudit(limit: Int): Flow<List<AuditLog>>

    /** Staff who can sign in: a role and a PIN set. */
    @Query("SELECT * FROM staff WHERE isActive = 1 AND role IS NOT NULL AND pinHash IS NOT NULL ORDER BY name")
    suspend fun loginStaffOnce(): List<Staff>

    /** One row in the log, from anywhere a shopkeeper would want to answer for later. */
    suspend fun log(action: String, user: String?, refTable: String? = null, refId: Long? = null, detail: String? = null): Long =
        insertAudit(AuditLog(user = user, action = action, refTable = refTable, refId = refId, detail = detail))

    @Query("DELETE FROM sale_payments")
    suspend fun wipeSalePayments()

    @Query("DELETE FROM sale_items")
    suspend fun wipeSaleItems()

    @Query("DELETE FROM sales")
    suspend fun wipeSales()

    @Query("DELETE FROM audit_log")
    suspend fun wipeAudit()

    @Insert
    suspend fun restoreSales(items: List<Sale>)

    @Insert
    suspend fun restoreSaleItems(items: List<SaleItem>)

    @Insert
    suspend fun restoreSalePayments(items: List<SalePayment>)

    @Insert
    suspend fun restoreAudit(items: List<AuditLog>)

    // ---------- Returns (POS Phase 3, v33) ----------

    @Insert
    suspend fun insertReturn(ret: SaleReturn): Long

    @Insert
    suspend fun insertReturnItems(items: List<SaleReturnItem>)

    @Update
    suspend fun updateReturn(ret: SaleReturn)

    @Query("SELECT * FROM sale_returns WHERE id = :id")
    suspend fun getReturn(id: Long): SaleReturn?

    @Query("SELECT * FROM sale_return_items WHERE returnId = :id AND isDeleted = 0 ORDER BY lineNo ASC, id ASC")
    suspend fun returnItems(id: Long): List<SaleReturnItem>

    @Query("SELECT COALESCE(MAX(CAST(SUBSTR(returnNumber, 3) AS INTEGER)), 0) FROM sale_returns WHERE returnNumber LIKE 'R-%'")
    suspend fun highestReturnNumber(): Int

    /** How much of each of a sale's lines has already come back (posted returns only). */
    @Query(
        "SELECT ri.saleItemId AS saleItemId, SUM(ri.quantity) AS qty FROM sale_return_items ri " +
        "JOIN sale_returns r ON r.id = ri.returnId " +
        "WHERE r.saleId = :saleId AND r.status = 'done' AND r.isDeleted = 0 AND ri.isDeleted = 0 AND ri.saleItemId IS NOT NULL " +
        "GROUP BY ri.saleItemId"
    )
    suspend fun returnedOfSale(saleId: Long): List<ReturnedQty>

    /** What the ticket's posted returns credited so far, for [ReturnMath.totalFor]. */
    @Query("SELECT COALESCE(SUM(total), 0) FROM sale_returns WHERE saleId = :saleId AND status = 'done' AND isDeleted = 0")
    suspend fun returnedTotalOfSale(saleId: Long): Double

    @Query(
        """
        SELECT r.id, r.returnNumber, s.saleNumber AS saleNumber, r.customerName, r.timestamp, r.total, r.refundMethod, r.refundAmount, r.status
        FROM sale_returns r LEFT JOIN sales s ON s.id = r.saleId
        WHERE r.isDeleted = 0 ORDER BY r.timestamp DESC, r.id DESC
        """
    )
    fun observeReturns(): Flow<List<ReturnSummary>>

    /** The newest [limit] returns, as [observeReturns] orders them. */
    @Query(
        """
        SELECT r.id, r.returnNumber, s.saleNumber AS saleNumber, r.customerName, r.timestamp, r.total, r.refundMethod, r.refundAmount, r.status
        FROM sale_returns r LEFT JOIN sales s ON s.id = r.saleId
        WHERE r.isDeleted = 0 ORDER BY r.timestamp DESC, r.id DESC LIMIT :limit
        """
    )
    fun observeRecentReturns(limit: Int): Flow<List<ReturnSummary>>

    /** A ticket's posted returns, newest first — the ones a credit note can be printed for ([NoteDocument.creditNote]). */
    @Query(
        """
        SELECT r.id, r.returnNumber, s.saleNumber AS saleNumber, r.customerName, r.timestamp, r.total, r.refundMethod, r.refundAmount, r.status
        FROM sale_returns r LEFT JOIN sales s ON s.id = r.saleId
        WHERE r.saleId = :saleId AND r.isDeleted = 0 AND r.status = 'done' ORDER BY r.timestamp DESC, r.id DESC
        """
    )
    suspend fun returnsOfSale(saleId: Long): List<ReturnSummary>

    /** Every return of a span, done and voided: the counter's LIST. A figure reads [countedReturnsBetween] (BC-1041). */
    @Query(
        """
        SELECT r.id, r.returnNumber, s.saleNumber AS saleNumber, r.customerName, r.timestamp, r.total, r.refundMethod, r.refundAmount, r.status
        FROM sale_returns r LEFT JOIN sales s ON s.id = r.saleId
        WHERE r.isDeleted = 0 AND r.timestamp >= :from AND r.timestamp < :to ORDER BY r.timestamp DESC, r.id DESC
        """
    )
    suspend fun returnsBetween(from: Long, to: Long): List<ReturnSummary>

    /** The returns a span's figures count (the Z report, the sales report, Hudhud): [returnsBetween] less a binned customer's (BC-1041). */
    @Query(
        """
        SELECT r.id, r.returnNumber, s.saleNumber AS saleNumber, r.customerName, r.timestamp, r.total, r.refundMethod, r.refundAmount, r.status
        FROM sale_returns r LEFT JOIN sales s ON s.id = r.saleId
        WHERE r.isDeleted = 0 AND r.timestamp >= :from AND r.timestamp < :to
          AND (r.partyId IS NULL OR r.partyId NOT IN (SELECT id FROM parties WHERE isDeleted = 1))
        ORDER BY r.timestamp DESC, r.id DESC
        """
    )
    suspend fun countedReturnsBetween(from: Long, to: Long): List<ReturnSummary>

    /** The return already written under [uid], if any ([postReturn]). */
    @Query("SELECT id FROM sale_returns WHERE uid = :uid LIMIT 1")
    suspend fun returnIdByUid(uid: String): Long?

    /**
     * Goods back over the counter. [ret]'s total is recomputed from the
     * lines; the checks in [ReturnMath.check] run again (a line may not come
     * back more times than it was sold); then, in this one transaction:
     *
     *  - the return and its lines are written, numbered R-;
     *  - a customer's return becomes a khata "I got" of the total with the
     *    goods as its lines (the stock and the statement see it as goods
     *    back), and money handed back an "I gave" in that method; what is
     *    not handed back stays as credit on the account;
     *  - a walk-in's refund is cashbook money out with its method;
     *  - one audit row.
     *
     * Throws IllegalArgumentException on a return that fails its checks. Safe to repeat with the same [SaleReturn.uid]:
     * the return already written answers with its id, and nothing is written.
     */
    @Transaction
    suspend fun postReturn(ret: SaleReturn, items: List<SaleReturnItem>, allowedBy: String? = null): Long {
        Access.requireAllowed(Access.Permission.RETURN, allowedBy)
        // The form's own identity, asked inside the transaction (22 Dec 2026, RK-046): a phone turned while the return posted
        // brought the form back, and a second tap refunded it twice. The same return is not written again; its id is given.
        ret.uid?.let { returnIdByUid(it) }?.let { return it }
        val given = items.filter { !it.isDeleted }
        // Only against a ticket still posted, read inside this transaction (22 Oct 2026, the review: a ticket
        // voided meanwhile — on the other device, or another window — was refunded a second time).
        val ticket = ret.saleId?.let { sid ->
            val sale = getSale(sid)
            if (sale == null || sale.status != SaleStatus.DONE || sale.isDeleted)
                throw CounterRefused(CounterRefused.Why.NOT_POSTED, "return refused: the ticket is not a posted one")
            sale
        }
        // Against a ticket, the ticket decides (23 Oct 2026, the review: the rates, the customer and the lines
        // were the caller's word): the same customer as the sale, only the sale's own lines, each at what was
        // paid for it ([ReturnMath.paidRate]) in the unit, product and batch it was sold in.
        val soldItems = ticket?.let { saleItems(it.id) }.orEmpty()
        val lines = if (ticket == null) given else {
            if (ret.partyId != ticket.partyId)
                throw CounterRefused(CounterRefused.Why.NOT_THIS_TICKET, "return refused: not the ticket's customer")
            val byId = soldItems.associateBy { it.id }
            given.map { l ->
                val sold = l.saleItemId?.let { byId[it] }
                    ?: throw CounterRefused(CounterRefused.Why.NOT_THIS_TICKET, "return refused: a line that is not the ticket's")
                l.copy(rate = ReturnMath.paidRate(ticket, sold), unit = sold.unit, productId = sold.productId,
                    billItemId = sold.billItemId, itemName = sold.itemName, serials = Serials.back(this, sold, l))
            }
        }
        val hasParty = ret.partyId != null
        if (hasParty && getParty(ret.partyId!!)?.isDeleted != false)
            throw CounterRefused(CounterRefused.Why.CUSTOMER_BINNED, "return refused: the customer is in the recycle bin")
        val refund = LineMath.round(ret.refundAmount)
        val soldLeft: Map<Long, Double> = ticket?.let { sale ->
            val back = returnedOfSale(sale.id).associate { it.saleItemId to it.qty }
            soldItems.associate { it.id to ReturnedLines.soldLeft(it.quantity, back[it.id] ?: 0.0) }
        } ?: emptyMap()
        // The last of a ticket back credits exactly what is left of it (3 Nov 2026 audit, M07; the form's own rule).
        val total = ReturnMath.totalFor(lines, ticket, soldLeft, ticket?.let { returnedTotalOfSale(it.id) } ?: 0.0)
        ReturnMath.check(lines, ret.refundMethod, refund, total, hasParty, ret.reason, soldLeft)?.let {
            throw ReturnMath.Refused(it)
        }
        val number = ReturnNumber.next(highestReturnNumber())
        val id = insertReturn(
            ret.copy(
                id = 0, returnNumber = number, total = total, refundAmount = refund, status = SaleStatus.DONE,
                reason = ret.reason.trim(), ledgerEntryId = null, refundEntryId = null, refundCashId = null,
                voidReason = null, voidedAt = null, isDeleted = false, deletedAt = null
            )
        )
        insertReturnItems(lines.mapIndexed { i, l -> l.copy(id = 0, returnId = id, lineNo = i, isDeleted = false) })
        var ledgerId: Long? = null
        var refundEntryId: Long? = null
        var refundCashId: Long? = null
        if (hasParty) {
            val partyId = ret.partyId!!
            ledgerId = insertEntryWithItems(
                LedgerEntry(
                    partyId = partyId, amount = total, isGiven = false, note = "$number · " + ret.reason.trim(),
                    entryNumber = "", timestamp = ret.timestamp, createdBy = ret.createdBy, saleId = ret.saleId
                ),
                lines.map { l ->
                    EntryItem(entryId = 0, itemName = l.itemName, quantity = l.quantity, unit = l.unit, rate = l.rate, productId = l.productId, billItemId = l.billItemId)
                }
            )
            if (Money.isPositive(refund) && ret.refundMethod != SaleReturn.ACCOUNT) {
                refundEntryId = insertEntryNumbered(
                    LedgerEntry(
                        partyId = partyId, amount = refund, isGiven = true, note = number, entryNumber = "",
                        timestamp = ret.timestamp + 1, paymentMethod = ret.refundMethod, pairedEntryId = ledgerId,
                        createdBy = ret.createdBy, saleId = ret.saleId
                    )
                )
            }
        } else if (Money.isPositive(refund)) {
            refundCashId = insertCashEntry(
                CashEntry(
                    amount = refund, isIncome = false, category = CashCategory.RETURN, note = number,
                    timestamp = ret.timestamp, paymentMethod = ret.refundMethod, saleId = ret.saleId,
                    createdBy = ret.createdBy
                )
            )
        }
        updateReturn(getReturn(id)!!.copy(ledgerEntryId = ledgerId, refundEntryId = refundEntryId, refundCashId = refundCashId))
        // Loyalty (21 Oct 2026): the returned part's share of what the ticket earned is taken back —
        // never below nothing — and its share of the points spent on it comes back to the customer
        // (until then a ticket paid partly in points refunded only the cash, and the points were lost).
        ret.partyId?.let { partyId ->
            val sale = ret.saleId?.let { getSale(it) }
            if (sale != null && sale.grandTotal > 0.0) {
                val own = loyaltyOfSale(sale.id).filter { it.note == sale.saleNumber }
                val part = (total / sale.grandTotal).coerceIn(0.0, 1.0)
                val earned = LineMath.round(own.filter { it.points > 0.0 }.sumOf { it.points } * part)
                val spent = LineMath.round(-own.filter { it.points < 0.0 }.sumOf { it.points } * part)
                val back = LineMath.round(minOf(earned, loyaltyBalance(partyId) + spent))
                if (back > 0.0) insertLoyalty(LoyaltyEntry(partyId = partyId, saleId = ret.saleId, points = -back, timestamp = ret.timestamp, note = number))
                if (spent > 0.0) insertLoyalty(LoyaltyEntry(partyId = partyId, saleId = ret.saleId, points = spent, timestamp = ret.timestamp + 1, note = number))
            }
        }
        insertAudit(AuditLog(user = ret.createdBy, action = AuditAction.RETURN_POSTED, refTable = "sale_returns", refId = id,
            detail = "$number ${"%.2f".format(Digits.FIGURES, total)}" + Access.allowedNote(allowedBy)))
        return id
    }

    /**
     * Why a return may not be voided, or null when it may: it is not a posted
     * one, or its day has been closed (22 Oct 2026, the review — as a sale's
     * void: the closed day's refund would vanish and today's drawer be over).
     */
    suspend fun returnVoidRefusal(id: Long): SaleMath.VoidRefusal? {
        val r = getReturn(id) ?: return SaleMath.VoidRefusal.NOT_DONE
        if (r.status != SaleStatus.DONE || r.isDeleted) return SaleMath.VoidRefusal.NOT_DONE
        if (dayClosesSince(r.timestamp) > 0) return SaleMath.VoidRefusal.DAY_CLOSED
        // Its shift is counted and closed (8 Nov 2026, L109): as a sale's void, the cash handed back was in that drawer.
        if (closedShiftsCovering(r.createdBy, r.timestamp) > 0) return SaleMath.VoidRefusal.SHIFT_CLOSED
        return null
    }

    /** A posted return taken back: its rows binned, its number kept. False unless it is a posted one whose day is open. */
    @Transaction
    suspend fun voidReturn(id: Long, reason: String, user: String? = Access.userName, allowedBy: String? = null): Boolean {
        Access.requireAllowed(Access.Permission.VOID, allowedBy)
        val r = getReturn(id) ?: return false
        if (returnVoidRefusal(id) != null) return false
        require(reason.isNotBlank()) { "a void needs its reason" }
        val now = System.currentTimeMillis()
        r.ledgerEntryId?.let { softDeleteEntry(it, now) }
        r.refundEntryId?.let { softDeleteEntry(it, now) }
        r.refundCashId?.let { softDeleteCashEntry(it, now) }
        updateReturn(r.copy(status = SaleStatus.VOID, voidReason = reason.trim(), voidedAt = now))
        // The points the return took back are given back.
        r.partyId?.let { dropLoyaltyNoted(it, r.returnNumber) }
        insertAudit(AuditLog(user = user, action = AuditAction.RETURN_VOIDED, refTable = "sale_returns", refId = id, detail = "${r.returnNumber} ${reason.trim()}" + Access.allowedNote(allowedBy)))
        return true
    }

    @Query("SELECT * FROM sale_returns ORDER BY id")
    suspend fun allReturnsForBackup(): List<SaleReturn>

    @Query("SELECT * FROM sale_return_items ORDER BY id")
    suspend fun allReturnItemsForBackup(): List<SaleReturnItem>

    @Query("DELETE FROM sale_return_items")
    suspend fun wipeReturnItems()

    @Query("DELETE FROM sale_returns")
    suspend fun wipeReturns()

    @Insert
    suspend fun restoreReturns(items: List<SaleReturn>)

    @Insert
    suspend fun restoreReturnItems(items: List<SaleReturnItem>)

    // ---------- Stock adjustments and purchase orders (POS Phase 6, v35) ----------

    @Insert
    suspend fun insertAdjustment(a: StockAdjustment): Long

    @Query("SELECT * FROM stock_adjustments WHERE isDeleted = 0 ORDER BY timestamp DESC, id DESC LIMIT :limit")
    fun observeAdjustments(limit: Int): Flow<List<StockAdjustment>>

    /**
     * A stock count written down (POS Phase 6): for every product counted,
     * the difference between the shelf as the book had it and as it was
     * found becomes one adjustment (reason count, book and counted figures
     * kept on the row). Products whose count matches the book get no row.
     * One transaction, one audit row. Returns how many rows were written.
     */
    @Transaction
    suspend fun recordCount(counts: Map<Long, Double>, note: String?, user: String? = Access.userName, allowedBy: String? = null,
                            /** What the book had moved when each shelf was counted ([StockCount.moved]); one not in it is counted as of now. */
                            movedThen: Map<Long, Double> = emptyMap()): Int {
        Access.requireAllowed(Access.Permission.STOCK_ADJUST, allowedBy)
        val stock = Stock.of(this).associateBy { it.productId }
        val countedBefore = if (movedThen.isEmpty()) emptyMap() else StockCount.counts(this)
        var n = 0
        val now = System.currentTimeMillis()
        for ((productId, counted) in counts) {
            val s = stock[productId] ?: continue
            // Where the book cannot say what it holds (units that do not convert) nothing is written: a count
            // there was taken against 0, and the shelf went that far wrong once a pack was set (22 Oct 2026).
            val bookNow = s.onHand ?: continue
            // The book at the moment the shelf was counted, not at Save (BC-3422): two bags sold in between came back as stock.
            val book = movedThen[productId]?.takeIf { it.isFinite() }?.let { Units.roundQty(it + (countedBefore[productId] ?: 0.0)) } ?: bookNow
            if (!counted.isFinite() || counted < 0.0) continue
            // A quantity, rounded as a quantity (Units.roundQty, B11): money's decimals took 10.4 against 10 as no
            // difference in a shop whose coin has no decimals.
            val diff = StockCount.difference(book, counted) ?: continue
            insertAdjustment(StockAdjustment(productId = productId, timestamp = now, quantity = diff, unit = s.unit,
                reason = AdjustReason.COUNT, note = note, bookQty = book, countedQty = counted, createdBy = user))
            n++
        }
        insertAudit(AuditLog(user = user, action = AuditAction.STOCK_COUNT, detail = n.toString() + Access.allowedNote(allowedBy)))
        return n
    }

    /**
     * One correction with its reason (damage, expired, theft…), logged. With
     * [billItemId] it is that batch's (an expired lot written off), in the
     * batch's own [unit]; otherwise the product's, in its own unit.
     */
    @Transaction
    suspend fun adjustStock(productId: Long, quantity: Double, reason: String, note: String?, user: String? = Access.userName,
                            billItemId: Long? = null, unit: String? = null, allowedBy: String? = null): Long {
        Access.requireAllowed(Access.Permission.STOCK_ADJUST, allowedBy)
        require(reason in AdjustReason.ALL) { "unknown reason" }
        require(quantity != 0.0 && !quantity.isNaN()) { "nothing to adjust" }
        val u = unit ?: productById(productId)?.defaultUnit
        @Suppress("NAME_SHADOWING")
        val quantity = StockAdjust.signed(reason, quantity)
        val id = insertAdjustment(StockAdjustment(productId = productId, quantity = quantity, unit = u, reason = reason, note = note, createdBy = user, billItemId = billItemId))
        insertAudit(AuditLog(user = user, action = AuditAction.STOCK_ADJUSTED, refTable = "stock_adjustments", refId = id,
            detail = "$reason ${"%.2f".format(Digits.FIGURES, quantity)}" + Access.allowedNote(allowedBy)))
        return id
    }

    /**
     * One side of a transfer between the owner's shops ([StockTransfer]):
     * each line a stock row with the reason "transfer" and the transfer's
     * number in its note, signed — out of this book when [out], into it
     * otherwise — and one audit row naming the other shop.
     */
    @Transaction
    suspend fun transferStock(number: String, lines: List<Pair<Long, Double>>, otherShop: String, out: Boolean, user: String? = Access.userName, now: Long = System.currentTimeMillis(),
                              allowedBy: String? = null) {
        Access.requireAllowed(Access.Permission.STOCK_ADJUST, allowedBy)
        require(lines.isNotEmpty() && lines.all { it.second > 0.0 && !it.second.isNaN() }) { "nothing to transfer" }
        for ((productId, qty) in lines) {
            val p = productById(productId) ?: throw IllegalArgumentException("no such product")
            insertAdjustment(StockAdjustment(productId = productId, quantity = if (out) -qty else qty, unit = p.defaultUnit, reason = AdjustReason.TRANSFER,
                note = "$number · $otherShop", createdBy = user, timestamp = now))
        }
        insertAudit(AuditLog(user = user, action = if (out) AuditAction.TRANSFER_OUT else AuditAction.TRANSFER_IN, refTable = "stock_adjustments",
            detail = "$number $otherShop ${lines.size}" + Access.allowedNote(allowedBy)))
    }

    /** A transfer's stock rows in this book, by its number: its own, and those that took it back ("<number> ✕"). */
    @Query("SELECT * FROM stock_adjustments WHERE reason = 'transfer' AND isDeleted = 0 AND note LIKE :number || ' %' ORDER BY id")
    suspend fun transferRows(number: String): List<StockAdjustment>

    /** When this book last wrote something in Who did what; null for an empty log. */
    @Query("SELECT MAX(timestamp) FROM audit_log")
    suspend fun lastAuditAt(): Long?

    /**
     * Transfer [number] taken back here by rows of its own (nothing erased): only its half in THIS book was written, the
     * power having gone before the other's ([StockTransfer.settle]). False when it is not here, or was taken back already.
     */
    @Transaction
    suspend fun takeBackTransfer(number: String, now: Long = System.currentTimeMillis()): Boolean {
        val rows = transferRows(number)
        if (rows.isEmpty() || rows.any { it.note.orEmpty().startsWith("$number ✕") }) return false
        for (r in rows) insertAdjustment(StockAdjustment(productId = r.productId, quantity = -r.quantity, unit = r.unit, reason = AdjustReason.TRANSFER,
            note = "$number ✕" + r.note.orEmpty().removePrefix(number), createdBy = r.createdBy, timestamp = now))
        insertAudit(AuditLog(user = rows[0].createdBy, action = if (rows[0].quantity > 0) AuditAction.TRANSFER_OUT else AuditAction.TRANSFER_IN,
            refTable = "stock_adjustments", detail = "$number ✕ ${rows[0].note.orEmpty().substringAfter(" · ", "")} ${rows.size}"))
        return true
    }

    /**
     * The products a transfer brings, found in this book — the same barcode,
     * else the same name — or added (prices and packs carried, no stock of
     * their own). Their ids here, in the same order.
     */
    @Transaction
    suspend fun productsForTransfer(incoming: List<Product>): List<Long> = incoming.map { p ->
        // A name that matches a removed product brings it back, as findOrCreateProduct does.
        // A label the shop printed itself is made from the product's number in ITS book, so the same code is another product in
        // the other shop (22 Dec 2026, H4-02: DAP sent, Urea raised). Such a code is neither matched nor carried.
        val code = p.barcode?.takeIf { !StockTransfer.isOwnLabel(it) }
        code?.let { productByBarcode(it) }?.id
            ?: productByKey(p.nameKey)?.let { found -> if (found.isDeleted) restoreProduct(found.id); found.id }
            // Its own identity in this book (23 Oct 2026, the review): the sending book's uid, kept, gave a
            // renamed product's second transfer a second row with the same uid, and live sync took the one for the other.
            ?: insertProduct(p.copy(id = 0, uid = Uid.next(), barcode = code?.takeIf { productByBarcode(it) == null }, parentId = null, isDeleted = false, deletedAt = null))
    }

    @Insert
    suspend fun insertOrder(o: PurchaseOrder): Long

    @Insert
    suspend fun insertOrderItems(items: List<PurchaseOrderItem>)

    @Update
    suspend fun updateOrder(o: PurchaseOrder)

    @Query("SELECT * FROM purchase_orders WHERE id = :id")
    suspend fun getOrder(id: Long): PurchaseOrder?

    @Query("SELECT * FROM purchase_order_items WHERE orderId = :id AND isDeleted = 0 ORDER BY lineNo ASC, id ASC")
    suspend fun orderItems(id: Long): List<PurchaseOrderItem>

    @Query("UPDATE purchase_order_items SET isDeleted = 1 WHERE orderId = :id")
    suspend fun softDeleteOrderItems(id: Long)

    @Transaction
    suspend fun orderWithLines(id: Long): PurchaseOrderWithLines? {
        val o = getOrder(id) ?: return null
        return PurchaseOrderWithLines(o, orderItems(id))
    }

    @Query("SELECT COALESCE(MAX(CAST(SUBSTR(orderNumber, 4) AS INTEGER)), 0) FROM purchase_orders WHERE orderNumber LIKE 'PO-%'")
    suspend fun highestOrderNumber(): Int

    @Query(
        """
        SELECT o.id, o.orderNumber, o.partyId, p.name AS partyName, o.timestamp, o.status,
               (SELECT COUNT(*) FROM purchase_order_items i WHERE i.orderId = o.id AND i.isDeleted = 0) AS itemCount
        FROM purchase_orders o JOIN parties p ON p.id = o.partyId
        WHERE o.isDeleted = 0 ORDER BY o.timestamp DESC, o.id DESC
        """
    )
    fun observeOrders(): Flow<List<OrderSummary>>

    /** A new order, numbered PO-, or a draft's lines replaced. Returns the id. */
    @Transaction
    suspend fun saveOrder(order: PurchaseOrder, items: List<PurchaseOrderItem>): Long {
        val lines = items.filter { !it.isDeleted && it.itemName.isNotBlank() && it.quantity > 0.0 }
        require(lines.isNotEmpty()) { "an order needs lines" }
        val id = if (order.id == 0L) {
            insertOrder(order.copy(orderNumber = OrderNumber.next(highestOrderNumber()), status = OrderStatus.DRAFT, billId = null, isDeleted = false))
        } else {
            val have = getOrder(order.id) ?: throw IllegalArgumentException("no such order")
            require(have.status == OrderStatus.DRAFT) { "only a draft is edited" }
            updateOrder(have.copy(partyId = order.partyId, note = order.note))
            softDeleteOrderItems(order.id)
            order.id
        }
        insertOrderItems(lines.mapIndexed { i, l -> l.copy(id = 0, orderId = id, lineNo = i, isDeleted = false) })
        return id
    }

    @Query("UPDATE purchase_orders SET status = :status WHERE id = :id")
    suspend fun setOrderStatus(id: Long, status: String)

    /**
     * [saveOrder] with who did it (22 Dec 2026, the owner's decision). The screens ask for the PIN (STOCK_ADJUST) when the
     * form opens; [allowedBy] is who gave it, where the screen knows (the phone's gate writes its own MANAGER_OVERRIDE row).
     */
    @Transaction
    suspend fun saveOrderAudited(order: PurchaseOrder, items: List<PurchaseOrderItem>, allowedBy: String? = null): Long {
        requireLiveParty(order.partyId)
        val id = saveOrder(order, items)
        log(AuditAction.ORDER_SAVED, Access.userName, "purchase_orders", id, getOrder(id)?.orderNumber.orEmpty() + Access.allowedNote(allowedBy))
        return id
    }

    /** An order marked sent or closed, with who did it. False, and nothing written: it is gone, already so, received or closed. */
    @Transaction
    suspend fun setOrderStatusAudited(id: Long, status: String, allowedBy: String? = null): Boolean {
        require(status == OrderStatus.SENT || status == OrderStatus.CLOSED) { "receiving has its own write" }
        val o = getOrder(id)?.takeIf { !it.isDeleted && it.status != status } ?: return false
        if (o.status != OrderStatus.DRAFT && o.status != OrderStatus.SENT) return false
        setOrderStatus(id, status)
        log(if (status == OrderStatus.SENT) AuditAction.ORDER_SENT else AuditAction.ORDER_CLOSED, Access.userName, "purchase_orders", id, o.orderNumber + Access.allowedNote(allowedBy))
        return true
    }

    /**
     * The goods arrived: the order becomes a supplier bill with the lines
     * as received ([received]: per order line, the quantity and rate that
     * came, batch and expiry where known), through [insertSupplierBill] —
     * the same write a bill typed by hand makes — and the order is marked
     * received with the bill's id. One transaction. Returns the bill's id.
     */
    @Transaction
    suspend fun receiveOrder(orderId: Long, bill: SupplierBill, received: List<BillItem>, entry: LedgerEntry?,
                             /** Whose PIN let a cashier receive it, for Who did what (R6b-22). */ allowedBy: String? = null): Long {
        val o = getOrder(orderId) ?: throw IllegalArgumentException("no such order")
        require(o.status == OrderStatus.DRAFT || o.status == OrderStatus.SENT) { "already received" }
        insertSupplierBill(entry, bill.copy(partyId = o.partyId), received)
        val billId = latestBillId()
        updateOrder(o.copy(status = OrderStatus.RECEIVED, billId = billId))
        insertAudit(AuditLog(user = Access.userName, action = AuditAction.ORDER_RECEIVED, refTable = "purchase_orders", refId = orderId, detail = o.orderNumber + Access.allowedNote(allowedBy)))
        return billId
    }

    @Query("SELECT MAX(id) FROM supplier_bills")
    suspend fun latestBillId(): Long

    @Query("SELECT * FROM stock_adjustments ORDER BY id")
    suspend fun allAdjustmentsForBackup(): List<StockAdjustment>

    @Query("SELECT * FROM purchase_orders ORDER BY id")
    suspend fun allOrdersForBackup(): List<PurchaseOrder>

    @Query("SELECT * FROM purchase_order_items ORDER BY id")
    suspend fun allOrderItemsForBackup(): List<PurchaseOrderItem>

    @Query("DELETE FROM stock_adjustments")
    suspend fun wipeAdjustments()

    @Query("DELETE FROM purchase_order_items")
    suspend fun wipeOrderItems()

    @Query("DELETE FROM purchase_orders")
    suspend fun wipeOrders()

    @Insert
    suspend fun restoreAdjustments(items: List<StockAdjustment>)

    @Insert
    suspend fun restoreOrders(items: List<PurchaseOrder>)

    @Insert
    suspend fun restoreOrderItems(items: List<PurchaseOrderItem>)

    // ---------- The sales report (POS Phase 7) ----------

    /**
     * Every line of every posted ticket in [from, to), with its ticket's facts and the product's category. A product goes by
     * its present name, as the best sellers do ([topProductsBetween]; BC-2500): the ticket itself keeps the name it was sold under.
     */
    @Query(
        """
        SELECT s.id AS saleId, s.timestamp AS timestamp, s.customerName AS customerName, s.createdBy AS createdBy,
               s.taxPercent AS taxPercent, i.productId AS productId, COALESCE(p.name, i.itemName) AS itemName, p.category AS category,
               i.quantity AS quantity, i.unit AS unit, i.rate AS rate, i.discount AS discount, i.costRate AS costRate,
               i.taxRate AS taxRate, i.taxAmount AS taxAmount, i.taxIncluded AS taxIncluded,
               s.subtotal AS saleSubtotal, s.discountAmount AS saleDiscount, NULL AS spread, s.roundOff AS saleRoundOff, NULL AS roundShare
        FROM sale_items i JOIN sales s ON s.id = i.saleId LEFT JOIN products p ON p.id = i.productId
        WHERE s.isDeleted = 0 AND s.status = 'done' AND i.isDeleted = 0 AND s.timestamp >= :from AND s.timestamp < :to
          AND (s.partyId IS NULL OR s.partyId NOT IN (SELECT id FROM parties WHERE isDeleted = 1))
        ORDER BY s.timestamp ASC, i.lineNo ASC
        """
    )
    suspend fun soldLinesBetween(from: Long, to: Long): List<SoldLine>

    /**
     * The khata's own sales in [from, to) (Marhala 3, 25 Oct 2026, the audit: the sales report counted the
     * counter alone, so a shop that sells on its khata read "No sales"): each "I gave" to a customer that
     * Sale Insights counts — not a Qarz-e-Hasna loan, not a return's refund — and that no posted ticket
     * stands for (that ticket's own lines count it: [soldLinesBetween]'s rule, done and not binned), one row
     * per goods line, or one row with no goods.
     */
    @Query(
        """
        SELECT t.id AS entryId, t.timestamp AS timestamp, t.amount AS amount, p.name AS partyName, t.createdBy AS createdBy,
               CASE WHEN ei.itemName IS NULL THEN NULL ELSE COALESCE(pr.name, ei.itemName) END AS itemName, ei.quantity AS quantity, ei.unit AS unit, ei.rate AS rate,
               ei.isBonus AS isBonus, ei.productId AS productId, pr.category AS category
        FROM transactions t JOIN parties p ON p.id = t.partyId
        LEFT JOIN entry_items ei ON ei.entryId = t.id
        LEFT JOIN products pr ON pr.id = ei.productId
        WHERE t.isGiven = 1 AND t.isDeleted = 0 AND p.isDeleted = 0 AND ((p.isCustomer = 1 AND t.entryKind = 'NORMAL') OR t.entryKind = 'SOLD') AND t.isQarzeHasna = 0
          AND t.id NOT IN (SELECT refundEntryId FROM sale_returns WHERE refundEntryId IS NOT NULL)
          AND t.id NOT IN (SELECT ledgerEntryId FROM sales WHERE ledgerEntryId IS NOT NULL AND isDeleted = 0 AND status = 'done')
          AND t.timestamp >= :from AND t.timestamp < :to
        ORDER BY t.timestamp ASC, t.id ASC, ei.lineNo ASC
        """
    )
    suspend fun khataSaleRowsBetween(from: Long, to: Long): List<KhataSaleRow>

    /**
     * Goods a customer brought back on his khata in [from, to) (22 Dec 2026, A-02): his "I got" entries that carry goods,
     * one row per goods line, in [khataSaleRowsBetween]'s shape. Not a counter return's entries ([returnedLinesBetween]
     * reads those), not a payment (no goods), not a loan's repayment.
     */
    @Query(
        """
        SELECT t.id AS entryId, t.timestamp AS timestamp, t.amount AS amount, p.name AS partyName, t.createdBy AS createdBy,
               CASE WHEN ei.itemName IS NULL THEN NULL ELSE COALESCE(pr.name, ei.itemName) END AS itemName, ei.quantity AS quantity, ei.unit AS unit, ei.rate AS rate,
               ei.isBonus AS isBonus, ei.productId AS productId, pr.category AS category
        FROM transactions t JOIN parties p ON p.id = t.partyId
        JOIN entry_items ei ON ei.entryId = t.id
        LEFT JOIN products pr ON pr.id = ei.productId
        WHERE t.isGiven = 0 AND t.isDeleted = 0 AND p.isDeleted = 0 AND ((p.isCustomer = 1 AND t.entryKind = 'NORMAL') OR t.entryKind = 'SOLD') AND t.isQarzeHasna = 0
          AND t.id NOT IN (SELECT ledgerEntryId FROM sale_returns WHERE ledgerEntryId IS NOT NULL)
          AND t.id NOT IN (SELECT refundEntryId FROM sale_returns WHERE refundEntryId IS NOT NULL)
          AND t.timestamp >= :from AND t.timestamp < :to
        ORDER BY t.timestamp ASC, t.id ASC, ei.lineNo ASC
        """
    )
    suspend fun khataReturnRowsBetween(from: Long, to: Long): List<KhataSaleRow>

    /**
     * Each line returned in [from, to) with the sold line it came back from ([ReturnedLine]; 22 Oct 2026, the review), and how much
     * of that line came back before it, in any window ([ReturnedLine.backBefore], D3, BC-293), so the parts of a line add up to it.
     */
    @Query(
        """
        SELECT ri.quantity AS quantity, si.quantity AS soldQuantity, si.rate AS rate, si.discount AS discount, si.costRate AS costRate,
               si.taxAmount AS taxAmount, si.taxIncluded AS taxIncluded, s.subtotal AS saleSubtotal, s.discountAmount AS saleDiscount,
               si.id AS saleItemId, s.id AS saleId, si.productId AS productId, NULL AS spread, s.roundOff AS saleRoundOff, NULL AS roundShare,
               (SELECT COALESCE(SUM(ri2.quantity), 0) FROM sale_return_items ri2 JOIN sale_returns r2 ON r2.id = ri2.returnId
                 WHERE ri2.saleItemId = ri.saleItemId AND ri2.isDeleted = 0 AND r2.isDeleted = 0 AND r2.status = 'done'
                   AND (r2.timestamp < r.timestamp OR (r2.timestamp = r.timestamp AND ri2.id < ri.id))) AS backBefore
        FROM sale_return_items ri JOIN sale_returns r ON r.id = ri.returnId JOIN sale_items si ON si.id = ri.saleItemId
             JOIN sales s ON s.id = si.saleId
        WHERE r.isDeleted = 0 AND r.status = 'done' AND ri.isDeleted = 0 AND r.timestamp >= :from AND r.timestamp < :to
          AND (r.partyId IS NULL OR r.partyId NOT IN (SELECT id FROM parties WHERE isDeleted = 1))
        """
    )
    suspend fun returnedLinesBetween(from: Long, to: Long): List<ReturnedLine>

    /** [soldLinesBetween] for walk-in tickets only (no customer, so no khata entry): Insights' profit (23 Oct 2026). */
    @Query(
        """
        SELECT s.id AS saleId, s.timestamp AS timestamp, s.customerName AS customerName, s.createdBy AS createdBy,
               s.taxPercent AS taxPercent, i.productId AS productId, COALESCE(p.name, i.itemName) AS itemName, p.category AS category,
               i.quantity AS quantity, i.unit AS unit, i.rate AS rate, i.discount AS discount, i.costRate AS costRate,
               i.taxRate AS taxRate, i.taxAmount AS taxAmount, i.taxIncluded AS taxIncluded,
               s.subtotal AS saleSubtotal, s.discountAmount AS saleDiscount, NULL AS spread, s.roundOff AS saleRoundOff, NULL AS roundShare
        FROM sale_items i JOIN sales s ON s.id = i.saleId LEFT JOIN products p ON p.id = i.productId
        WHERE s.isDeleted = 0 AND s.status = 'done' AND i.isDeleted = 0 AND s.partyId IS NULL
          AND s.timestamp >= :from AND s.timestamp < :to
        ORDER BY s.timestamp ASC, i.lineNo ASC
        """
    )
    suspend fun walkInSoldLinesBetween(from: Long, to: Long): List<SoldLine>

    /** [returnedLinesBetween] for walk-in returns only (no customer): a customer's comes back through his khata. */
    @Query(
        """
        SELECT ri.quantity AS quantity, si.quantity AS soldQuantity, si.rate AS rate, si.discount AS discount, si.costRate AS costRate,
               si.taxAmount AS taxAmount, si.taxIncluded AS taxIncluded, s.subtotal AS saleSubtotal, s.discountAmount AS saleDiscount,
               si.id AS saleItemId, s.id AS saleId, si.productId AS productId, NULL AS spread, s.roundOff AS saleRoundOff, NULL AS roundShare,
               (SELECT COALESCE(SUM(ri2.quantity), 0) FROM sale_return_items ri2 JOIN sale_returns r2 ON r2.id = ri2.returnId
                 WHERE ri2.saleItemId = ri.saleItemId AND ri2.isDeleted = 0 AND r2.isDeleted = 0 AND r2.status = 'done'
                   AND (r2.timestamp < r.timestamp OR (r2.timestamp = r.timestamp AND ri2.id < ri.id))) AS backBefore
        FROM sale_return_items ri JOIN sale_returns r ON r.id = ri.returnId JOIN sale_items si ON si.id = ri.saleItemId
             JOIN sales s ON s.id = si.saleId
        WHERE r.isDeleted = 0 AND r.status = 'done' AND ri.isDeleted = 0 AND r.partyId IS NULL
          AND r.timestamp >= :from AND r.timestamp < :to
        """
    )
    suspend fun walkInReturnedLinesBetween(from: Long, to: Long): List<ReturnedLine>

    /**
     * Every live line of one ticket, in the order [soldLinesBetween] reads them (BC-262): what [ReturnedLines.spread]
     * cuts the ticket's discount over, so a returned line reverses what its sold line was counted at.
     */
    @Query("SELECT id AS saleItemId, quantity AS quantity, rate AS rate, discount AS discount, taxAmount AS taxAmount, taxIncluded AS taxIncluded " +
           "FROM sale_items WHERE saleId = :saleId AND isDeleted = 0 ORDER BY lineNo ASC")
    suspend fun ticketLinesOf(saleId: Long): List<ReturnedLines.TicketLine>

    /** Cashbook money out that is an expense — not a walk-in's refund (category Return), which is a return. */
    @Query("SELECT COALESCE(SUM(amount), 0) FROM cashbook WHERE isDeleted = 0 AND isIncome = 0 AND NOT (category = 'Return' AND saleId IS NOT NULL) AND timestamp > :from AND timestamp <= :to")
    suspend fun cashbookExpensesBetween(from: Long, to: Long): Double

    // ---------- What moved, for Hudhud's "why" (16 Nov 2026, audit T8; read only) ----------
    //
    // Each is the very rule of a figure the screens already show, split by its parts — never a second formula: the sum of the
    // rows is that figure. HudhudWhy (app) sets two spans side by side and lists the parts that moved most.

    /** [cashbookExpensesBetween] by category: the same rows, (from, to], summed per category. */
    @Query("SELECT category AS name, COALESCE(SUM(amount), 0) AS total FROM cashbook WHERE isDeleted = 0 AND isIncome = 0 " +
        "AND NOT (category = 'Return' AND saleId IS NOT NULL) AND timestamp > :from AND timestamp <= :to GROUP BY category")
    suspend fun cashbookExpensesByCategoryBetween(from: Long, to: Long): List<CustomerStat>

    /**
     * The khata half of [customerReceivedBetween] per customer: the same rows (a customer's "I got" that is money, not goods, not an
     * opening balance) in [from, to). The walk-in half is the rest of that figure (the counter's Sale income).
     */
    @Query("SELECT p.name AS name, COALESCE(SUM(t.amount), 0) AS total FROM transactions t JOIN parties p ON p.id = t.partyId " +
        "WHERE t.isGiven = 0 AND t.isDeleted = 0 AND p.isDeleted = 0 AND ((p.isCustomer = 1 AND t.entryKind = 'NORMAL') OR t.entryKind = 'PAID') " +
        "AND NOT EXISTS (SELECT 1 FROM entry_items i WHERE i.entryId = t.id) " +
        "AND NOT EXISTS (SELECT 1 FROM supplier_bills b WHERE b.ledgerEntryId = t.id) " +
        "AND t.timestamp >= :from AND t.timestamp < :to GROUP BY t.partyId")
    suspend fun customerReceivedByPartyBetween(from: Long, to: Long): List<CustomerStat>

    /**
     * How much each live customer's balance moved in [from, to): what he took ("I gave") less what came from him ("I got"), every
     * kind of entry, as his balance reads them. Only customers whose balance moved are returned; the sum is the change in what the
     * customers owe over those days.
     */
    @Query("SELECT p.name AS name, COALESCE(SUM(CASE WHEN t.isGiven = 1 THEN t.amount ELSE -t.amount END), 0) AS total " +
        "FROM transactions t JOIN parties p ON p.id = t.partyId " +
        "WHERE t.isDeleted = 0 AND p.isDeleted = 0 AND p.isCustomer = 1 AND t.timestamp >= :from AND t.timestamp < :to " +
        "GROUP BY t.partyId")
    suspend fun customerBalanceMovesBetween(from: Long, to: Long): List<CustomerStat>

    /** Products that left the shop since [since], over the counter or on the khata. */
    @Query(
        """
        SELECT DISTINCT productId FROM (
            SELECT i.productId AS productId FROM sale_items i JOIN sales s ON s.id = i.saleId
            WHERE s.isDeleted = 0 AND s.status = 'done' AND i.isDeleted = 0 AND i.productId IS NOT NULL AND s.timestamp >= :since
            UNION
            SELECT ei.productId AS productId FROM entry_items ei JOIN transactions t ON t.id = ei.entryId
            JOIN parties pt ON pt.id = t.partyId
            WHERE t.isDeleted = 0 AND t.isGiven = 1 AND pt.isDeleted = 0 AND ((pt.isCustomer = 1 AND t.entryKind != 'SUPPLIER') OR t.entryKind = 'SOLD') AND ei.productId IS NOT NULL AND t.timestamp >= :since
        )
        """
    )
    suspend fun productsSoldSince(since: Long): List<Long>

    // ---------- Book settings, loyalty and shifts (schema 36) ----------

    @Query("SELECT value FROM book_settings WHERE `key` = :key")
    suspend fun settingValue(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putSetting(setting: BookSetting)

    @Query("DELETE FROM book_settings WHERE `key` = :key")
    suspend fun dropSetting(key: String)

    /** A setting written, or removed when [value] is null. */
    @Transaction
    suspend fun setSetting(key: String, value: String?) {
        // What a point was worth until now, kept for the receipts of those days (24 Dec 2026, BC-3069).
        if (key == BookSettings.LOYALTY_POINT_VALUE) Loyalty.keepWorth(settingValue(BookSettings.LOYALTY_POINT_VALUE_WAS), settingValue(key), value, System.currentTimeMillis())
            ?.let { putSetting(BookSetting(BookSettings.LOYALTY_POINT_VALUE_WAS, it)) }
        if (value == null) dropSetting(key) else putSetting(BookSetting(key, value))
    }

    /** One form's settings, all or none (R6b-51): a failure half way kept some while "not saved" was said of all. */
    @Transaction
    suspend fun setSettings(values: Map<String, String?>) { values.forEach { (k, v) -> setSetting(k, v) } }

    @Query("SELECT * FROM book_settings ORDER BY `key`")
    suspend fun allSettingsForBackup(): List<BookSetting>

    @Query("DELETE FROM book_settings")
    suspend fun wipeSettings()

    @Insert
    suspend fun restoreSettings(items: List<BookSetting>)

    @Insert
    suspend fun insertLoyalty(row: LoyaltyEntry): Long

    /** A customer's points: the sum of every live row, as every balance here is. */
    @Query("SELECT COALESCE(SUM(points), 0) FROM loyalty WHERE partyId = :partyId AND isDeleted = 0")
    suspend fun loyaltyBalance(partyId: Long): Double

    /** A voided sale's points, earned and spent, taken back. */
    @Query("UPDATE loyalty SET isDeleted = 1 WHERE saleId = :saleId")
    suspend fun dropLoyaltyOfSale(saleId: Long)

    /** A return's points rows, by the return's number: a voided return undoes both what it took back and what it gave. */
    @Query("UPDATE loyalty SET isDeleted = 1 WHERE partyId = :partyId AND note = :note")
    suspend fun dropLoyaltyNoted(partyId: Long, note: String)

    /** The points a ticket wrote (spent and earned), for its receipt. */
    @Query("SELECT * FROM loyalty WHERE saleId = :saleId AND isDeleted = 0 ORDER BY id")
    suspend fun loyaltyOfSale(saleId: Long): List<LoyaltyEntry>

    /**
     * A ticket's OWN points rows: what it earned and spent, without what a later return of it took back or gave back (BC-1271, 15 Dec 2026, batch
     * F1: a reprinted receipt read a return's claw-back as points used on the ticket, and its points used as a discount). The return's rows are
     * told by the same rule as [pointMovesBetween].
     */
    @Query(
        "SELECT * FROM loyalty WHERE saleId = :saleId AND isDeleted = 0 " +
            "AND NOT EXISTS (SELECT 1 FROM sale_returns r WHERE r.saleId = loyalty.saleId AND r.returnNumber = loyalty.note) ORDER BY id"
    )
    suspend fun ownLoyaltyOfSale(saleId: Long): List<LoyaltyEntry>

    /** The points a ticket spent, even after a void binned the rows (what "Void and correct" must not count twice). */
    @Query("SELECT COALESCE(-SUM(points), 0) FROM loyalty WHERE saleId = :saleId AND note = :saleNumber AND points < 0")
    suspend fun pointsSpentOn(saleId: Long, saleNumber: String): Double

    @Query("SELECT * FROM loyalty ORDER BY id")
    suspend fun allLoyaltyForBackup(): List<LoyaltyEntry>

    @Query("DELETE FROM loyalty")
    suspend fun wipeLoyalty()

    @Insert
    suspend fun restoreLoyalty(items: List<LoyaltyEntry>)

    @Insert
    suspend fun insertShift(shift: Shift): Long

    @Update
    suspend fun updateShift(shift: Shift)

    @Query("SELECT * FROM shifts WHERE id = :id")
    suspend fun getShift(id: Long): Shift?

    /** The shift [user] has open (null = the owner's), if any. */
    @Query("SELECT * FROM shifts WHERE closedAt IS NULL AND ((:user IS NULL AND user IS NULL) OR user = :user) ORDER BY openedAt DESC LIMIT 1")
    suspend fun openShiftOf(user: String?): Shift?

    @Query("SELECT * FROM shifts WHERE closedAt IS NULL ORDER BY openedAt DESC")
    fun observeOpenShifts(): Flow<List<Shift>>

    @Query("SELECT * FROM shifts WHERE openedAt >= :from AND openedAt < :to ORDER BY openedAt DESC, id DESC")
    suspend fun shiftsBetween(from: Long, to: Long): List<Shift>

    @Query("SELECT * FROM shifts ORDER BY openedAt DESC, id DESC LIMIT :limit")
    fun observeShifts(limit: Int): Flow<List<Shift>>

    @Query("SELECT * FROM shifts ORDER BY id")
    suspend fun allShiftsForBackup(): List<Shift>

    @Query("DELETE FROM shifts")
    suspend fun wipeShifts()

    @Insert
    suspend fun restoreShifts(items: List<Shift>)

    /**
     * The owner's PIN and recovery code, as hashes with their salts, in one
     * transaction with its audit row ([Access.setOwnerPin] makes them). [first]: only while the book has none (23 Dec
     * 2026, BC-3206: a PIN that live sync brought while "set the owner's PIN" stood open was written over with nobody asked
     * for it); false = there is one now, and nothing was written.
     */
    @Transaction
    suspend fun saveOwnerPin(pinHash: String, pinSalt: String, codeHash: String, codeSalt: String, user: String?, first: Boolean = false): Boolean {
        if (first && settingValue(BookSettings.OWNER_PIN_HASH) != null) return false
        putSetting(BookSetting(BookSettings.OWNER_PIN_HASH, pinHash))
        putSetting(BookSetting(BookSettings.OWNER_PIN_SALT, pinSalt))
        putSetting(BookSetting(BookSettings.OWNER_RECOVERY_HASH, codeHash))
        putSetting(BookSetting(BookSettings.OWNER_RECOVERY_SALT, codeSalt))
        insertAudit(AuditLog(user = user ?: Access.OWNER, action = AuditAction.OWNER_PIN_SET))
        return true
    }

    /**
     * A book on a counter with no owner PIN takes the one the counter keeps
     * ([Access.ownerPin], 22 Oct 2026, the review): written only while the
     * book still has none, with its audit row. True when it was written.
     */
    @Transaction
    suspend fun adoptOwnerPin(pinHash: String, pinSalt: String, codeHash: String, codeSalt: String): Boolean {
        if (settingValue(BookSettings.OWNER_PIN_HASH) != null) return false
        putSetting(BookSetting(BookSettings.OWNER_PIN_HASH, pinHash))
        putSetting(BookSetting(BookSettings.OWNER_PIN_SALT, pinSalt))
        putSetting(BookSetting(BookSettings.OWNER_RECOVERY_HASH, codeHash))
        putSetting(BookSetting(BookSettings.OWNER_RECOVERY_SALT, codeSalt))
        insertAudit(AuditLog(user = Access.OWNER, action = AuditAction.OWNER_PIN_ADOPTED))
        return true
    }

    // ---------- Stock per unit, batches and costs (schema 36) ----------
    //
    // A binned party's goods still left (or came back to) the shelf: these sums do not ask whether the party is
    // in the bin, as the batch moves never did (8 Nov 2026, M45, the owner's decision).
    // One row per product AND unit as
    // written, so Stock.combine can turn a product's pack into its own unit and
    // see a unit it cannot convert, instead of SQL adding bags to kilos.

    @Query(
        "SELECT i.productId AS productId, SUM(i.quantity) AS qty, i.unit AS unit " +
        "FROM bill_items i JOIN supplier_bills b ON b.id = i.billId " +
        "WHERE i.productId IS NOT NULL AND i.isDeleted = 0 AND b.isDeleted = 0 " +
        "GROUP BY i.productId, i.unit"
    )
    suspend fun boughtPerProductUnit(): List<Stock.ProductQty>

    // The goods lines first, in the order they lie in the file, each line's entry then found by its id (3 Nov 2026,
    // the speed work): left to choose, SQLite walked all 300,000 entries of the big book by date and looked each one
    // up among the goods lines, though two in three have none — 168 ms against 86 on a copy of the schema. CROSS
    // JOIN keeps that order; the "+" before ei.productId keeps SQLite from reading the lines by product instead,
    // which sends every entry lookup somewhere else on the disk. The sums and rows are the same.
    @Query(
        "SELECT ei.productId AS productId, SUM(ei.quantity) AS qty, ei.unit AS unit " +
        "FROM entry_items ei CROSS JOIN transactions t ON t.id = ei.entryId " +
        "JOIN parties p ON p.id = t.partyId " +
        "WHERE +ei.productId IS NOT NULL AND ei.quantity IS NOT NULL AND t.isGiven = 1 " +
        "AND t.isDeleted = 0 " +
        "GROUP BY +ei.productId, ei.unit"
    )
    suspend fun soldPerProductUnit(): List<Stock.ProductQty>

    @Query(
        "SELECT ei.productId AS productId, SUM(ei.quantity) AS qty, ei.unit AS unit " +
        "FROM entry_items ei CROSS JOIN transactions t ON t.id = ei.entryId " +
        "JOIN parties p ON p.id = t.partyId " +
        "WHERE +ei.productId IS NOT NULL AND ei.quantity IS NOT NULL AND t.isGiven = 0 " +
        "AND t.isDeleted = 0 " +
        "GROUP BY +ei.productId, ei.unit"
    )
    suspend fun returnedPerProductUnit(): List<Stock.ProductQty>

    @Query(
        "SELECT i.productId AS productId, SUM(i.quantity) AS qty, i.unit AS unit " +
        "FROM sale_items i JOIN sales s ON s.id = i.saleId " +
        "WHERE i.productId IS NOT NULL AND i.isDeleted = 0 AND s.isDeleted = 0 AND s.status = 'done' " +
        "AND s.ledgerEntryId IS NULL GROUP BY i.productId, i.unit"
    )
    suspend fun walkInSoldPerProductUnit(): List<Stock.ProductQty>

    @Query(
        "SELECT i.productId AS productId, SUM(i.quantity) AS qty, i.unit AS unit " +
        "FROM sale_return_items i JOIN sale_returns r ON r.id = i.returnId " +
        "WHERE i.productId IS NOT NULL AND i.isDeleted = 0 AND r.isDeleted = 0 AND r.status = 'done' " +
        "AND r.ledgerEntryId IS NULL GROUP BY i.productId, i.unit"
    )
    suspend fun walkInReturnedPerProductUnit(): List<Stock.ProductQty>

    @Query("SELECT productId AS productId, SUM(quantity) AS qty, unit AS unit FROM stock_adjustments WHERE isDeleted = 0 GROUP BY productId, unit")
    suspend fun adjustedPerProductUnit(): List<Stock.ProductQty>

    /** The part of [adjustedPerProductUnit] that stock counts wrote ([AdjustReason.COUNT]). */
    @Query("SELECT productId AS productId, SUM(quantity) AS qty, unit AS unit FROM stock_adjustments WHERE isDeleted = 0 AND reason = 'count' GROUP BY productId, unit")
    suspend fun countedPerProductUnit(): List<Stock.ProductQty>

    /** A product's live batches (supplier bill lines), for [Fefo]: what came, in what unit, expiring when. */
    @Query(
        "SELECT i.id AS id, i.batchNumber AS batchNumber, i.expiryDate AS expiryDate, i.quantity AS quantity, i.unit AS unit, " +
        "0.0 AS soldFromBatch FROM bill_items i JOIN supplier_bills b ON b.id = i.billId " +
        "WHERE i.productId = :productId AND i.isDeleted = 0 AND b.isDeleted = 0"
    )
    suspend fun batchesOfProduct(productId: Long): List<BatchOption>

    /**
     * Everything that moved against one of a product's batches, per batch and
     * unit, signed as the shelf sees it: + went out (a khata sale, a walk-in's
     * ticket), − came back (a khata return, a walk-in's return) or was written
     * off (an adjustment of that batch, stored signed the other way round).
     */
    @Query(
        """
        SELECT ei.billItemId AS billItemId, SUM(CASE WHEN t.isGiven = 1 THEN ei.quantity ELSE -ei.quantity END) AS qty, ei.unit AS unit
        FROM entry_items ei JOIN transactions t ON t.id = ei.entryId JOIN bill_items b ON b.id = ei.billItemId
        WHERE b.productId = :productId AND t.isDeleted = 0 AND ei.quantity IS NOT NULL
        GROUP BY ei.billItemId, ei.unit
        UNION ALL
        SELECT si.billItemId AS billItemId, SUM(si.quantity) AS qty, si.unit AS unit
        FROM sale_items si JOIN sales s ON s.id = si.saleId JOIN bill_items b ON b.id = si.billItemId
        WHERE b.productId = :productId AND si.isDeleted = 0 AND s.isDeleted = 0 AND s.status = 'done' AND s.ledgerEntryId IS NULL
        GROUP BY si.billItemId, si.unit
        UNION ALL
        SELECT ri.billItemId AS billItemId, -SUM(ri.quantity) AS qty, ri.unit AS unit
        FROM sale_return_items ri JOIN sale_returns r ON r.id = ri.returnId JOIN bill_items b ON b.id = ri.billItemId
        WHERE b.productId = :productId AND ri.isDeleted = 0 AND r.isDeleted = 0 AND r.status = 'done' AND r.ledgerEntryId IS NULL
        GROUP BY ri.billItemId, ri.unit
        UNION ALL
        SELECT a.billItemId AS billItemId, -SUM(a.quantity) AS qty, a.unit AS unit
        FROM stock_adjustments a
        WHERE a.productId = :productId AND a.billItemId IS NOT NULL AND a.isDeleted = 0
        GROUP BY a.billItemId, a.unit
        """
    )
    suspend fun batchMovesOfProduct(productId: Long): List<Fefo.Move>

    /**
     * [batchMovesOfProduct] for every batch of the book at once (Marhala 3, 25 Oct 2026): the one rule's
     * movements read in one query for a page that shows many products' batches (the register, Expiry, the
     * bell), never once per product. The same four parts with the same signs, keyed by the batch alone.
     */
    @Query(
        """
        SELECT ei.billItemId AS billItemId, SUM(CASE WHEN t.isGiven = 1 THEN ei.quantity ELSE -ei.quantity END) AS qty, ei.unit AS unit
        FROM entry_items ei JOIN transactions t ON t.id = ei.entryId
        WHERE ei.billItemId IS NOT NULL AND t.isDeleted = 0 AND ei.quantity IS NOT NULL
        GROUP BY ei.billItemId, ei.unit
        UNION ALL
        SELECT si.billItemId AS billItemId, SUM(si.quantity) AS qty, si.unit AS unit
        FROM sale_items si JOIN sales s ON s.id = si.saleId
        WHERE si.billItemId IS NOT NULL AND si.isDeleted = 0 AND s.isDeleted = 0 AND s.status = 'done' AND s.ledgerEntryId IS NULL
        GROUP BY si.billItemId, si.unit
        UNION ALL
        SELECT ri.billItemId AS billItemId, -SUM(ri.quantity) AS qty, ri.unit AS unit
        FROM sale_return_items ri JOIN sale_returns r ON r.id = ri.returnId
        WHERE ri.billItemId IS NOT NULL AND ri.isDeleted = 0 AND r.isDeleted = 0 AND r.status = 'done' AND r.ledgerEntryId IS NULL
        GROUP BY ri.billItemId, ri.unit
        UNION ALL
        SELECT a.billItemId AS billItemId, -SUM(a.quantity) AS qty, a.unit AS unit
        FROM stock_adjustments a
        WHERE a.billItemId IS NOT NULL AND a.isDeleted = 0
        GROUP BY a.billItemId, a.unit
        """
    )
    suspend fun allBatchMoves(): List<Fefo.Move>

    /**
     * Changes whenever a bill, a sale, a return, a count or a product changes (Marhala 3): what is left of a
     * batch is worked out in code ([Fefo]), so a page that shows it reads it again on each of these. The
     * figure itself means nothing; Room runs this again whenever one of its tables is written.
     */
    @Query(
        "SELECT (SELECT COUNT(*) FROM bill_items) + (SELECT COUNT(*) FROM supplier_bills) + (SELECT COUNT(*) FROM entry_items) + " +
            "(SELECT COUNT(*) FROM transactions) + (SELECT COUNT(*) FROM sale_items) + (SELECT COUNT(*) FROM sales) + " +
            "(SELECT COUNT(*) FROM sale_return_items) + (SELECT COUNT(*) FROM sale_returns) + " +
            "(SELECT COUNT(*) FROM stock_adjustments) + (SELECT COUNT(*) FROM products)"
    )
    fun observeBatchMoves(): Flow<Long>

    /**
     * Changes whenever a table the bell reads is written (17 Nov 2026, audit L027): the computer's bell
     * ([LedgerAlerts.compute]) is worked out again on this, not on every page the owner opens. Like
     * [observeBatchMoves], the figure means nothing; Room runs it again whenever one of its tables is written.
     * A table LedgerAlerts starts to read goes in here (BellSourcesTest names them).
     */
    @Query(
        "SELECT (SELECT COUNT(*) FROM parties) + (SELECT COUNT(*) FROM transactions) + (SELECT COUNT(*) FROM entry_items) + " +
            "(SELECT COUNT(*) FROM cheques) + (SELECT COUNT(*) FROM payment_plans) + (SELECT COUNT(*) FROM installments) + " +
            "(SELECT COUNT(*) FROM supplier_bills) + (SELECT COUNT(*) FROM bill_items) + (SELECT COUNT(*) FROM products) + " +
            "(SELECT COUNT(*) FROM stock_adjustments) + (SELECT COUNT(*) FROM sales) + (SELECT COUNT(*) FROM sale_items) + " +
            "(SELECT COUNT(*) FROM sale_returns) + (SELECT COUNT(*) FROM sale_return_items) + (SELECT COUNT(*) FROM day_close) + " +
            "(SELECT COUNT(*) FROM cashbook) + (SELECT COUNT(*) FROM purchase_orders) + (SELECT COUNT(*) FROM purchase_order_items)"
    )
    fun observeBellSources(): Flow<Long>

    /** Every rate a product was bought at, newest first, with its unit ([Cost.lastInOwnUnit]). */
    @Query(
        "SELECT i.quantity AS qty, i.unit AS unit, i.rate AS rate FROM bill_items i JOIN supplier_bills b ON b.id = i.billId " +
        "WHERE i.productId = :productId AND i.isDeleted = 0 AND b.isDeleted = 0 AND i.rate IS NOT NULL ORDER BY b.billDate DESC, i.id DESC"
    )
    suspend fun purchaseRatesNewestFirst(productId: Long): List<Cost.Purchase>

    /** Every purchase of a product with a rate (supplier bill lines), for its average cost. */
    @Query(
        "SELECT i.quantity AS qty, i.unit AS unit, i.rate AS rate FROM bill_items i JOIN supplier_bills b ON b.id = i.billId " +
        "WHERE i.productId = :productId AND i.isDeleted = 0 AND b.isDeleted = 0 AND i.rate IS NOT NULL AND i.quantity > 0"
    )
    suspend fun purchasesOfProduct(productId: Long): List<Cost.Purchase>

    /**
     * Every priced purchase of a product with the day of its bill, newest first (BC-261): what a sale's cost is read from
     * ([Cost.forSale] keeps those on or before the sale). The same lines as [purchasesOfProduct] and
     * [purchaseRatesNewestFirst], dated.
     */
    @Query(
        "SELECT i.quantity AS qty, i.unit AS unit, i.rate AS rate, b.billDate AS boughtAt FROM bill_items i JOIN supplier_bills b ON b.id = i.billId " +
        "WHERE i.productId = :productId AND i.isDeleted = 0 AND b.isDeleted = 0 AND i.rate IS NOT NULL ORDER BY b.billDate DESC, i.id DESC"
    )
    suspend fun datedPurchasesOfProduct(productId: Long): List<Cost.Dated>

    /** Every product's priced bill lines at once, newest first: the stock's value asked two questions a product (BC-3158). */
    @Query(
        "SELECT i.productId AS productId, i.quantity AS qty, i.unit AS unit, i.rate AS rate FROM bill_items i JOIN supplier_bills b ON b.id = i.billId " +
        "WHERE i.productId IS NOT NULL AND i.isDeleted = 0 AND b.isDeleted = 0 AND i.rate IS NOT NULL ORDER BY b.billDate DESC, i.id DESC"
    )
    suspend fun allPurchaseRates(): List<Cost.OfProduct>

    // ---------- A copy merged in (BookMerge, 21 Oct 2026) ----------

    @Query("SELECT id, uid FROM transactions") suspend fun entryUids(): List<IdUid>
    @Query("SELECT id, uid FROM cashbook") suspend fun cashUids(): List<IdUid>
    @Query("SELECT id, uid FROM cheques") suspend fun chequeUids(): List<IdUid>
    /** Entries in the bin, for a merge: a payment this book already took back is not brought in again by an older copy. */
    @Query("SELECT uid FROM transactions WHERE isDeleted = 1 AND uid IS NOT NULL") suspend fun binnedEntryUids(): List<String>
    /** When each cheque was last made pending again after a bounce or a cancel, as Who did what has it ([BookMerge]). */
    @Query("SELECT refId AS id, MAX(timestamp) AS at FROM audit_log WHERE action = 'cheque_reopened' AND refTable = 'cheques' AND refId IS NOT NULL GROUP BY refId")
    suspend fun chequesReopened(): List<IdAt>
    @Query("SELECT id, uid FROM supplier_bills") suspend fun billUids(): List<IdUid>
    @Query("SELECT id, uid FROM invoices") suspend fun invoiceUids(): List<IdUid>
    @Query("SELECT id, uid FROM sales") suspend fun saleUids(): List<IdUid>
    @Query("SELECT id, uid FROM sale_returns") suspend fun returnUids(): List<IdUid>
    @Query("SELECT id, uid FROM stock_adjustments") suspend fun adjustmentUids(): List<IdUid>
    @Query("SELECT id, uid FROM purchase_orders") suspend fun orderUids(): List<IdUid>
    @Query("SELECT id, uid FROM staff_payments") suspend fun staffPaymentUids(): List<IdUid>
    @Query("SELECT id, uid FROM loyalty") suspend fun loyaltyUids(): List<IdUid>
    @Query("SELECT id, uid FROM shifts") suspend fun shiftUids(): List<IdUid>

    @Insert
    suspend fun insertSaleItem(item: SaleItem): Long

    @Query("SELECT COUNT(*) FROM transactions WHERE entryNumber = :n") suspend fun entryNumberUsed(n: String): Int
    @Query("SELECT COUNT(*) FROM sales WHERE saleNumber = :n") suspend fun saleNumberUsed(n: String): Int
    @Query("SELECT COUNT(*) FROM sale_returns WHERE returnNumber = :n") suspend fun returnNumberUsed(n: String): Int
    @Query("SELECT COUNT(*) FROM purchase_orders WHERE orderNumber = :n") suspend fun orderNumberUsed(n: String): Int
    @Query("SELECT COUNT(*) FROM invoices WHERE invoiceNumber = :n") suspend fun invoiceNumberUsed(n: String): Int

    /** The largest INV- number in the book, whatever kind the row says (an old book's series; [highestDocNumber] is the rule since 40). */
    @Query("SELECT COALESCE(MAX(CAST(SUBSTR(invoiceNumber, 5) AS INTEGER)), 0) FROM invoices WHERE invoiceNumber LIKE 'INV-%'")
    suspend fun highestInvoiceNumber(): Int

    /**
     * Another copy of this book merged in: only what this book does not have
     * yet, in one transaction ([BookMerge]). Throws when the copy is too old
     * to carry row ids, is another shop's, or shares nothing with this book.
     */
    @Transaction
    suspend fun mergeBook(there: BackupCodec.ParsedBackup, shopHere: String?, user: String? = Access.userName): BookMerge.Plan {
        val done = BookMerge.apply(this, there, shopHere)
        // The merge's own row in who-did-what (and what marks this a write for the viewer's DAO).
        if (!done.none) insertAudit(AuditLog(user = user ?: Access.OWNER, action = AuditAction.BOOK_MERGED, detail = BookMerge.detail(done)))
        return done
    }

    /**
     * [partyIds]' live khata entries as [Aging] needs them, each party's newest first — a slice of parties at a time
     * ([LedgerLines.agingMoves]; until 3 Nov 2026 every entry of the book in one answer, 7.3 s on CI's emulator).
     */
    @Query(
        "SELECT partyId, amount, isGiven, timestamp, id, pairedEntryId FROM transactions WHERE isDeleted = 0 AND partyId IN (:partyIds) " +
            "ORDER BY partyId DESC, timestamp DESC, id DESC"
    )
    suspend fun agingMovesOf(partyIds: List<Long>): List<AgingMove>

    /**
     * Cash taken on [user]'s counter sales (null = the owner's) in [from, to): a shift's drawer ([ShiftMath]).
     * [mark] ("-B", see [NumberMark]) keeps it to one device's tickets while the book syncs (23 Oct 2026, the
     * review: the owner's phone sales were added to the drawer of his shift on the computer); "" = every device.
     * A ticket with no letter (written while the book did not sync) counts on any device.
     */
    @Query(
        "SELECT COALESCE(SUM(p.amount), 0) FROM sale_payments p JOIN sales s ON s.id = p.saleId " +
        "WHERE s.isDeleted = 0 AND s.status = 'done' AND p.method = 'cash' AND s.timestamp >= :from AND s.timestamp < :to " +
        "AND (s.partyId IS NULL OR s.partyId NOT IN (SELECT id FROM parties WHERE isDeleted = 1)) " +
        "AND ((:user IS NULL AND s.createdBy IS NULL) OR s.createdBy = :user) " +
        "AND (:mark = '' OR s.saleNumber LIKE '%' || :mark OR s.saleNumber NOT LIKE '%-%-%')"
    )
    suspend fun cashTakenBy(user: String?, from: Long, to: Long, mark: String = ""): Double

    /** Cash handed back on [user]'s counter returns in [from, to); [mark] as in [cashTakenBy]. */
    @Query(
        "SELECT COALESCE(SUM(refundAmount), 0) FROM sale_returns WHERE isDeleted = 0 AND status = 'done' AND refundMethod = 'cash' " +
        "AND timestamp >= :from AND timestamp < :to AND ((:user IS NULL AND createdBy IS NULL) OR createdBy = :user) " +
        "AND (partyId IS NULL OR partyId NOT IN (SELECT id FROM parties WHERE isDeleted = 1)) " +
        "AND (:mark = '' OR returnNumber LIKE '%' || :mark OR returnNumber NOT LIKE '%-%-%')"
    )
    suspend fun cashRefundedBy(user: String?, from: Long, to: Long, mark: String = ""): Double

    /**
     * Khata cash [user] moved by hand in [from, to) (17 Nov 2026, the audit's L108): entries he wrote, marked Cash, by
     * the drawer's own rule ([khataCashBetween]: money IN only from a customer, or a supplier's MONEY) — [given] true for
     * cash paid out. Never the counter's rows: a ticket's payments carry its saleId, and a return's rows (a return need
     * not have a ticket) are named by the return itself; both are in [cashTakenBy] and [cashRefundedBy] already. A row
     * with no writer is nobody's: [ShiftMath.byHand] never asks for one.
     */
    @Query(
        "SELECT COALESCE(SUM(t.amount), 0) FROM transactions t WHERE t.isDeleted = 0 AND t.partyId NOT IN (SELECT id FROM parties WHERE isDeleted = 1) AND t.isGiven = :given AND t.paymentMethod = 'cash' " +
        "AND (:given = 1 OR t.entryKind IN ('MONEY', 'PAID') OR t.partyId IN (SELECT id FROM parties WHERE isCustomer = 1)) " +
        "AND t.createdBy = :user AND t.saleId IS NULL " +
        "AND NOT EXISTS (SELECT 1 FROM sale_returns r WHERE r.refundEntryId = t.id OR r.ledgerEntryId = t.id) " +
        "AND t.timestamp >= :from AND t.timestamp < :to"
    )
    suspend fun khataCashBy(user: String, given: Boolean, from: Long, to: Long): Double

    /**
     * Cashbook cash [user] moved by hand in [from, to) (L108): rows he wrote, by the drawer's own rule
     * ([cashbookCashBetween]: no method, or Cash) — [income] false for money out. Never the counter's rows (a walk-in's
     * payment carries its saleId, a walk-in refund is named by its return).
     */
    @Query(
        "SELECT COALESCE(SUM(c.amount), 0) FROM cashbook c WHERE c.isDeleted = 0 AND c.isIncome = :income " +
        "AND (c.paymentMethod IS NULL OR c.paymentMethod = 'cash') AND c.createdBy = :user AND c.saleId IS NULL " +
        "AND NOT EXISTS (SELECT 1 FROM sale_returns r WHERE r.refundCashId = c.id) " +
        "AND c.timestamp >= :from AND c.timestamp < :to"
    )
    suspend fun cashbookCashBy(user: String, income: Boolean, from: Long, to: Long): Double

    /**
     * What [user] rang up on the counter in [from, to): the done tickets they wrote, by their grand totals, and how many
     * (17 Nov 2026, the owner's T5: a signed-in cashier asking Hudhud "my sale today" is told his own, never the shop's).
     * Read only; every device's tickets of that name count (the shift's own drawer is [cashTakenBy]).
     */
    @Query(
        "SELECT COALESCE(SUM(grandTotal), 0) FROM sales WHERE isDeleted = 0 AND status = 'done' " +
        "AND timestamp >= :from AND timestamp < :to AND createdBy = :user AND (partyId IS NULL OR partyId NOT IN (SELECT id FROM parties WHERE isDeleted = 1))"
    )
    suspend fun salesTotalByUser(user: String, from: Long, to: Long): Double

    /** How many done tickets [user] rang up in [from, to) ([salesTotalByUser]'s count). */
    @Query(
        "SELECT COUNT(*) FROM sales WHERE isDeleted = 0 AND status = 'done' " +
        "AND timestamp >= :from AND timestamp < :to AND createdBy = :user AND (partyId IS NULL OR partyId NOT IN (SELECT id FROM parties WHERE isDeleted = 1))"
    )
    suspend fun salesCountByUser(user: String, from: Long, to: Long): Int

    /** A shift opened at the counter, with its audit row; refused when this person already has one open. */
    @Transaction
    suspend fun openShift(shift: Shift): Long {
        if (openShiftOf(shift.user) != null) throw ShiftRefused(ShiftRefused.Why.ALREADY_OPEN, "a shift is already open")
        val id = insertShift(shift.copy(id = 0, closedAt = null, counted = null, expected = null))
        insertAudit(AuditLog(user = shift.user ?: Access.OWNER, action = AuditAction.SHIFT_OPENED, refTable = "shifts", refId = id,
            detail = "%.2f".format(Digits.FIGURES, shift.openingFloat)))
        return id
    }

    /**
     * A shift closed with the cash counted: what the drawer should hold is
     * worked out now ([ShiftMath.expected]) and kept beside the count; a
     * difference needs its [note]. One audit row with the difference.
     */
    @Transaction
    suspend fun closeShift(id: Long, counted: Double, note: String?, now: Long = System.currentTimeMillis()): Shift {
        val shift = getShift(id) ?: throw IllegalArgumentException("no such shift")
        require(shift.isOpen) { "already closed" }
        val expected = ShiftMath.expected(this, shift, now)
        if (ShiftMath.needsReason(expected, counted, note)) throw ShiftRefused(ShiftRefused.Why.REASON_NEEDED, "a difference needs its reason")
        val closed = shift.copy(closedAt = now, counted = LineMath.round(counted), expected = expected, note = note?.trim()?.ifBlank { null })
        updateShift(closed)
        // The name is the one who closed it (22 Dec 2026, H4-14): a manager closing a cashier's shift was written as the cashier.
        // Whose shift it was follows the figure when it is somebody else's.
        val by = Access.userName ?: Access.OWNER
        val whose = shift.user ?: Access.OWNER
        insertAudit(AuditLog(user = by, action = AuditAction.SHIFT_CLOSED, refTable = "shifts", refId = id,
            detail = "%.2f".format(Digits.FIGURES, closed.difference ?: 0.0) + if (whose != by) " $whose" else ""))
        return closed
    }

    /** A sale's invoice ([SaleInvoice]) saved and remembered on the sale, in one transaction. */
    @Transaction
    suspend fun linkSaleInvoice(saleId: Long, invoice: Invoice, items: List<InvoiceItem>): Long {
        val id = saveInvoiceWithItems(invoice, items)
        getSale(saleId)?.let { updateSale(it.copy(invoiceId = id)) }
        return id
    }

    /** Every row of the log in the order it was written, for [AuditChain.verify]. */
    @Query("SELECT * FROM audit_log ORDER BY id")
    suspend fun auditInOrder(): List<AuditLog>

    /** The log a slice at a time, in the order written, for [AuditChain.verifyAll] (L23: not the whole log in memory). */
    @Query("SELECT * FROM audit_log WHERE id > :afterId ORDER BY id LIMIT :limit")
    suspend fun auditSliceAfter(afterId: Long, limit: Int): List<AuditLog>

    // ---------- The book's seal (schema 44, Kitab ki Muhar — BookSeals) ----------
    //
    // A seal's leaves can be 160 KB (BookSeals.MAX_LEAVES): only the proof, its chain and the backup read them, and
    // those a few rows at a time; everything else reads a SealHead (7 Nov 2026, the security review's M5).

    /** The newest khata entry's id (binned and all); 0 for an empty book. */
    @Query("SELECT COALESCE(MAX(id), 0) FROM transactions")
    suspend fun maxEntryId(): Long

    /** One entry as an e1 seal hashed it (seals made before 7 Nov 2026): its own columns and its party's uid. */
    @Query(
        "SELECT t.id, t.uid, t.entryNumber, t.amount, t.isGiven, t.timestamp, t.note, t.itemName, t.quantity, t.unit, " +
            "t.paymentRef, p.uid AS partyUid FROM transactions t LEFT JOIN parties p ON p.id = t.partyId WHERE t.id = :id"
    )
    suspend fun sealLineOf(id: Long): SealLine?

    /** Entries with ids in (after, upTo], in id order, at most [limit], as an e2 leaf reads them (SealMath.leafTextV2). */
    @Query(
        "SELECT t.id, t.uid, t.entryNumber, t.amount, t.isGiven, t.timestamp, t.note, t.paymentMethod, t.paymentRef, " +
            "t.isQarzeHasna, t.isDeleted, p.uid AS partyUid FROM transactions t LEFT JOIN parties p ON p.id = t.partyId " +
            "WHERE t.id > :after AND t.id <= :upTo ORDER BY t.id LIMIT :limit"
    )
    suspend fun sealEntriesPage(after: Long, upTo: Long, limit: Int): List<SealEntry>

    /** One entry as an e2 leaf reads it. */
    @Query(
        "SELECT t.id, t.uid, t.entryNumber, t.amount, t.isGiven, t.timestamp, t.note, t.paymentMethod, t.paymentRef, " +
            "t.isQarzeHasna, t.isDeleted, p.uid AS partyUid FROM transactions t LEFT JOIN parties p ON p.id = t.partyId " +
            "WHERE t.id = :id"
    )
    suspend fun sealEntryOf(id: Long): SealEntry?

    /** Every merge of customers as Who did what holds it, for a proof whose customer was merged since ([PartyMerges]). */
    @Query("SELECT * FROM audit_log WHERE action = 'party_merged' AND refTable = 'parties' ORDER BY id")
    suspend fun partyMergeRows(): List<AuditLog>

    /**
     * Customers in the bin that hold no entry any more, by uid: what a merge leaves behind, also on a device that only
     * heard of it (Who did what never travels), for [BookSeals.proofOf]. Nothing else moves a customer's entries away.
     */
    @Query(
        "SELECT p.uid FROM parties p WHERE p.isDeleted = 1 AND p.uid IS NOT NULL AND p.uid <> '' " +
            "AND NOT EXISTS (SELECT 1 FROM transactions t WHERE t.partyId = p.id) ORDER BY p.deletedAt DESC"
    )
    suspend fun emptiedPartyUids(): List<String>

    /** The goods lines of the entries with ids in (after, upTo], by entry and line, with their batch's uid. */
    @Query(
        "SELECT ei.entryId, ei.lineNo, ei.itemName, ei.quantity, ei.unit, ei.rate, ei.isBonus, bi.uid AS batchUid " +
            "FROM entry_items ei LEFT JOIN bill_items bi ON bi.id = ei.billItemId " +
            "WHERE ei.entryId > :after AND ei.entryId <= :upTo ORDER BY ei.entryId, ei.lineNo, ei.id"
    )
    suspend fun sealGoodsBetween(after: Long, upTo: Long): List<SealGoods>

    /** One entry's goods lines as an e2 leaf reads them. */
    @Query(
        "SELECT ei.entryId, ei.lineNo, ei.itemName, ei.quantity, ei.unit, ei.rate, ei.isBonus, bi.uid AS batchUid " +
            "FROM entry_items ei LEFT JOIN bill_items bi ON bi.id = ei.billItemId WHERE ei.entryId = :entryId " +
            "ORDER BY ei.lineNo, ei.id"
    )
    suspend fun sealGoodsOf(entryId: Long): List<SealGoods>

    @Insert
    suspend fun insertSeal(seal: BookSeal): Long

    /**
     * [block]'s reads and its seal's write in one transaction (BookSeals.sealIfDue, the review's M6): a seal is made
     * from one moment of the book, never half from a book a restore replaced under it.
     */
    @Transaction
    suspend fun sealAsOne(block: suspend () -> BookSeal?): BookSeal? = block()

    /** The newest seal, leaves and all. */
    @Query("SELECT * FROM book_seals ORDER BY id DESC LIMIT 1")
    suspend fun latestSeal(): BookSeal?

    /** The newest seal without its leaves, its digests and signed tokens included: what sealing chains the next seal on. */
    @Query("SELECT id, sealedAt, fromId, toId, leafCount, auditHead, prevDigest, digest, tokens FROM book_seals ORDER BY id DESC LIMIT 1")
    suspend fun latestSealHeadWithTokens(): SealHead?

    /**
     * The newest seal's day and how many entries it sealed, and nothing else: what the backup card's seal line shows (BC-1274, 15 Dec 2026,
     * batch F1: the card read the whole head, the signed tokens too, into memory though it never shows them).
     */
    @Query("SELECT sealedAt, leafCount FROM book_seals ORDER BY id DESC LIMIT 1")
    suspend fun latestSealHead(): SealStamp?

    /** The newest seal's toId, or null for a book never sealed: what the cover check of a receipt needs (BC-1274). */
    @Query("SELECT toId FROM book_seals ORDER BY id DESC LIMIT 1")
    suspend fun latestSealToId(): Long?

    /** The first seal's toId: entries at or below it predate sealing (SealCover). Null for a book with no seal. */
    @Query("SELECT toId FROM book_seals ORDER BY id LIMIT 1")
    suspend fun firstSealTo(): Long?

    /** The seal whose range (fromId, toId] holds entry [entryId], without its leaves (the receipt's badge). */
    @Query("SELECT id, sealedAt, fromId, toId, leafCount, auditHead, prevDigest, digest, tokens FROM book_seals WHERE fromId < :entryId AND toId >= :entryId ORDER BY id DESC LIMIT 1")
    suspend fun sealHeadCovering(entryId: Long): SealHead?

    /** Whether the book has any seal (the entry screen's Seal proof). */
    @Query("SELECT EXISTS(SELECT 1 FROM book_seals)")
    suspend fun hasSeals(): Boolean

    @Query("SELECT * FROM book_seals WHERE id = :id")
    suspend fun sealById(id: Long): BookSeal?

    @Query("SELECT id, sealedAt, fromId, toId, leafCount, auditHead, prevDigest, digest, tokens FROM book_seals WHERE id = :id")
    suspend fun sealHeadById(id: Long): SealHead?

    /** Seals made at or after [since], oldest first, without their leaves: the ones whose witnesses are still asked. */
    @Query("SELECT id, sealedAt, fromId, toId, leafCount, auditHead, prevDigest, digest, tokens FROM book_seals WHERE sealedAt >= :since ORDER BY id")
    suspend fun sealHeadsSince(since: Long): List<SealHead>

    /** Seal [id]'s answers, only while the row still holds [digest]; how many rows it wrote (0 or 1). */
    @Query("UPDATE book_seals SET tokens = :tokens WHERE id = :id AND digest = :digest")
    suspend fun setSealTokens(id: Long, digest: String, tokens: String?): Int

    /**
     * One witness's answer added to seal [id] — read, joined to the others and written in one transaction, so two
     * witnesses answering at once both stay — and only while that row still holds [digest]: a restore under a running
     * witness may have put back another seal with the same id (the review's M6). False when it is not that seal now.
     */
    @Transaction
    suspend fun addSealStamp(id: Long, digest: String, witness: String, stamp: BookSeals.Stamp): Boolean {
        val here = sealHeadById(id) ?: return false
        if (here.digest != digest) return false
        return setSealTokens(id, digest, BookSeals.tokensJson(BookSeals.stamps(here.tokens) + (witness to stamp))) > 0
    }

    /** The seal whose range (fromId, toId] holds entry [entryId], with its leaves (the proof). */
    @Query("SELECT * FROM book_seals WHERE fromId < :entryId AND toId >= :entryId ORDER BY id DESC LIMIT 1")
    suspend fun sealCovering(entryId: Long): BookSeal?

    /** The first seal that reaches entry [entryId] (the first seal's toId too): an entry one reaches but none covers predates sealing. */
    @Query("SELECT id FROM book_seals WHERE toId >= :entryId ORDER BY id LIMIT 1")
    suspend fun sealReachingId(entryId: Long): Long?

    /** The seals before seal [id], newest first, with their leaves, at most [limit]: the chain the proof follows back. */
    @Query("SELECT * FROM book_seals WHERE id < :id ORDER BY id DESC LIMIT :limit")
    suspend fun sealsBefore(id: Long, limit: Int): List<BookSeal>

    /** The seals screen: newest first, at most [limit], without their leaves. */
    @Query("SELECT id, sealedAt, fromId, toId, leafCount, auditHead, prevDigest, digest, tokens FROM book_seals ORDER BY id DESC LIMIT :limit")
    suspend fun sealsNewestFirst(limit: Int): List<SealHead>

    /** The backup: seals with ids past [after], with their leaves, at most [limit] (a few: each can be 160 KB). */
    @Query("SELECT * FROM book_seals WHERE id > :after ORDER BY id LIMIT :limit")
    suspend fun sealsPageForBackup(after: Long, limit: Int): List<BookSeal>

    /** Every seal at once, leaves and all: tests and comparisons only — the backup reads them a page at a time. */
    @Query("SELECT * FROM book_seals ORDER BY id")
    suspend fun allSealsForBackup(): List<BookSeal>

    @Query("DELETE FROM book_seals")
    suspend fun wipeSeals()

    @Insert
    suspend fun restoreSeals(items: List<BookSeal>)

    /**
     * The seal's switch ([BookSeals.SWITCH], each device's own) turned on or off, and the change written in the audit
     * log by [user], in one transaction (the review's M9). False when it already stood so: nothing written.
     */
    @Transaction
    suspend fun setSealSwitch(on: Boolean, user: String?): Boolean {
        if (BookSettings.isOn(settingValue(BookSeals.SWITCH)) == on) return false
        setSetting(BookSeals.SWITCH, if (on) "1" else null)
        log(if (on) BookSeals.AUDIT_ON else BookSeals.AUDIT_OFF, user, "book_settings")
        return true
    }

    // ---------- The book's records, shown and not added up (2 Jan 2027, BookRecords) ----------

    /** Every picture a live record keeps, with whose it is and the day it was written for. */
    @Query(
        """
        SELECT 'PERSON' AS kind, p.id AS id, p.photoPath AS path, p.id AS whoId, p.name AS who, NULL AS at, NULL AS amount, NULL AS number, NULL AS owed
        FROM parties p WHERE p.photoPath IS NOT NULL AND p.isDeleted = 0
        UNION ALL
        SELECT 'ENTRY', t.id, t.billPhotoPath, t.partyId, p.name, t.timestamp, t.amount, t.entryNumber, t.isGiven
        FROM transactions t JOIN parties p ON p.id = t.partyId WHERE t.billPhotoPath IS NOT NULL AND t.isDeleted = 0 AND p.isDeleted = 0
        UNION ALL
        SELECT 'CHEQUE', c.id, c.photoPath, c.partyId, p.name, c.dueDate, c.amount, NULL, c.isReceived
        FROM cheques c JOIN parties p ON p.id = c.partyId WHERE c.photoPath IS NOT NULL AND c.isDeleted = 0 AND p.isDeleted = 0
        UNION ALL
        SELECT 'CASH', c.id, c.photoPath, NULL, NULL, c.timestamp, c.amount, NULL, NULL FROM cashbook c WHERE c.photoPath IS NOT NULL AND c.isDeleted = 0
        UNION ALL
        SELECT 'BILL', b.id, b.photoPath, b.partyId, p.name, b.billDate, b.totalAmount, NULL, 0
        FROM supplier_bills b JOIN parties p ON p.id = b.partyId WHERE b.photoPath IS NOT NULL AND b.isDeleted = 0 AND p.isDeleted = 0
        """
    )
    suspend fun recordPictures(): List<BookRecords.Picture>

    /** The lines of done tickets sold with a warranty, less those wholly back on posted returns. */
    @Query(
        """
        SELECT i.id AS saleItemId, s.id AS saleId, s.saleNumber AS saleNumber, s.timestamp AS soldAt, s.partyId AS whoId,
               COALESCE((SELECT p.name FROM parties p WHERE p.id = s.partyId), s.customerName) AS who,
               i.itemName AS item, i.serials AS serials, i.warrantyTill AS till
        FROM sale_items i JOIN sales s ON s.id = i.saleId
        WHERE i.warrantyTill IS NOT NULL AND i.isDeleted = 0 AND s.isDeleted = 0 AND s.status = 'done'
          AND i.quantity > COALESCE((SELECT SUM(x.quantity) FROM sale_return_items x JOIN sale_returns r ON r.id = x.returnId
                                     WHERE x.saleItemId = i.id AND x.isDeleted = 0 AND r.isDeleted = 0 AND r.status = 'done'), 0) + 0.000001
        """
    )
    suspend fun recordWarranties(): List<BookRecords.Warranty>

    /** What was done to one record, the newest first, with no row's seal ([auditLinesBetween]). */
    @Query(
        "SELECT id, timestamp, user, action, refTable, refId, detail, NULL AS hash FROM audit_log " +
            "WHERE refTable = :table AND refId = :id ORDER BY timestamp DESC, id DESC"
    )
    suspend fun recordHistory(table: String, id: Long): List<AuditLog>

    // ---------- The book engine (1 Jan 2027, BookFacts) ----------

    /** Every live party with his village and what stands between him and the shop ([partiesWithBalanceOnce]'s own sum). */
    @Query(
        """
        SELECT p.id AS id, p.name AS name, p.village AS village, p.isCustomer AS isCustomer,
               COALESCE(SUM(CASE WHEN t.isGiven = 1 THEN t.amount ELSE -t.amount END), 0) AS balance
        FROM parties p LEFT JOIN transactions t ON t.partyId = p.id AND t.isDeleted = 0
        WHERE p.isDeleted = 0 GROUP BY p.id ORDER BY p.id
        """
    )
    suspend fun factParties(): List<BookFacts.Person>

    /** The rows [customerReceivedBetween] sums, one a row: customers' "I got" that is money, and the walk-in takings. */
    @Query(
        """
        SELECT t.id AS record, 0 AS walkIn, t.timestamp AS at, t.amount AS amount, t.partyId AS whoId, p.name AS who, p.village AS village
        FROM transactions t JOIN parties p ON p.id = t.partyId
        WHERE t.isGiven = 0 AND t.isDeleted = 0 AND p.isDeleted = 0 AND ((p.isCustomer = 1 AND t.entryKind = 'NORMAL') OR t.entryKind = 'PAID')
          AND NOT EXISTS (SELECT 1 FROM entry_items i WHERE i.entryId = t.id)
          AND NOT EXISTS (SELECT 1 FROM supplier_bills b WHERE b.ledgerEntryId = t.id)
        UNION ALL
        SELECT c.id, 1, c.timestamp, c.amount, NULL, NULL, NULL FROM cashbook c WHERE c.isIncome = 1 AND c.isDeleted = 0 AND c.category = 'Sale'
        """
    )
    suspend fun factPayments(): List<BookFacts.Paid>

    /** The sales [salesTotalBetween] sums, one row a goods line (one with no goods where none was written): khata sales and walk-in tickets. */
    @Query(
        """
        SELECT t.id AS record, 0 AS walkIn, t.timestamp AS at, t.amount AS total, t.partyId AS whoId, p.name AS who, p.isCustomer AS isCustomer,
               p.village AS village, ei.productId AS itemId, COALESCE(pr.name, ei.itemName) AS item, pr.company AS company, pr.category AS category,
               ei.quantity AS quantity, ei.unit AS unit, ei.rate AS rate, 0.0 AS off
        FROM transactions t JOIN parties p ON p.id = t.partyId
        LEFT JOIN entry_items ei ON ei.entryId = t.id LEFT JOIN products pr ON pr.id = ei.productId
        WHERE t.isGiven = 1 AND t.isDeleted = 0 AND p.isDeleted = 0 AND ((p.isCustomer = 1 AND t.entryKind = 'NORMAL') OR t.entryKind = 'SOLD') AND t.isQarzeHasna = 0
          AND t.id NOT IN (SELECT refundEntryId FROM sale_returns WHERE refundEntryId IS NOT NULL)
        UNION ALL
        SELECT s.id, 1, s.timestamp, s.grandTotal, NULL, NULLIF(TRIM(s.customerName), ''), 1, NULL, i.productId, COALESCE(pr.name, i.itemName),
               pr.company, pr.category, i.quantity, i.unit, i.rate, i.discount
        FROM sales s LEFT JOIN sale_items i ON i.saleId = s.id AND i.isDeleted = 0 LEFT JOIN products pr ON pr.id = i.productId
        WHERE s.isDeleted = 0 AND s.status = 'done' AND s.partyId IS NULL
        """
    )
    suspend fun factSaleLines(): List<BookFacts.GoodsLine>

    /** The bills [purchaseBillTotals] sums, one row a goods line (one with no goods where none was written). */
    @Query(
        """
        SELECT b.id AS record, 0 AS walkIn, b.billDate AS at, b.totalAmount AS total, b.partyId AS whoId, p.name AS who, p.isCustomer AS isCustomer,
               p.village AS village, i.productId AS itemId, COALESCE(pr.name, i.productName) AS item, pr.company AS company, pr.category AS category,
               i.quantity AS quantity, i.unit AS unit, i.rate AS rate, 0.0 AS off
        FROM supplier_bills b JOIN parties p ON p.id = b.partyId
        LEFT JOIN bill_items i ON i.billId = b.id AND i.isDeleted = 0 LEFT JOIN products pr ON pr.id = i.productId
        WHERE b.isDeleted = 0 AND p.isDeleted = 0
        """
    )
    suspend fun factBillLines(): List<BookFacts.GoodsLine>

    /** Goods customers brought back, one row a goods line: on the khata ([khataReturnRowsBetween]'s rows) and at the counter ([countedReturnsBetween]'s done ones). */
    @Query(
        """
        SELECT t.id AS record, 0 AS walkIn, t.timestamp AS at, t.amount AS total, t.partyId AS whoId, p.name AS who, p.isCustomer AS isCustomer,
               p.village AS village, ei.productId AS itemId, COALESCE(pr.name, ei.itemName) AS item, pr.company AS company, pr.category AS category,
               ei.quantity AS quantity, ei.unit AS unit, ei.rate AS rate, 0.0 AS off
        FROM transactions t JOIN parties p ON p.id = t.partyId JOIN entry_items ei ON ei.entryId = t.id LEFT JOIN products pr ON pr.id = ei.productId
        WHERE t.isGiven = 0 AND t.isDeleted = 0 AND p.isDeleted = 0 AND ((p.isCustomer = 1 AND t.entryKind = 'NORMAL') OR t.entryKind = 'SOLD') AND t.isQarzeHasna = 0
          AND t.id NOT IN (SELECT ledgerEntryId FROM sale_returns WHERE ledgerEntryId IS NOT NULL)
          AND t.id NOT IN (SELECT refundEntryId FROM sale_returns WHERE refundEntryId IS NOT NULL)
        UNION ALL
        SELECT r.id, 1, r.timestamp, r.total, r.partyId, COALESCE(p.name, NULLIF(TRIM(r.customerName), '')), 1, p.village, ri.productId, COALESCE(pr.name, ri.itemName),
               pr.company, pr.category, ri.quantity, ri.unit, ri.rate, 0.0
        FROM sale_returns r LEFT JOIN parties p ON p.id = r.partyId
        LEFT JOIN sale_return_items ri ON ri.returnId = r.id AND ri.isDeleted = 0 LEFT JOIN products pr ON pr.id = ri.productId
        WHERE r.isDeleted = 0 AND r.status = 'done' AND (r.partyId IS NULL OR p.isDeleted = 0)
        """
    )
    suspend fun factReturnLines(): List<BookFacts.GoodsLine>
}

/**
 * An amount the book may hold (16 Nov 2026, audit T42 / D-06): the forms refuse a minus, an empty box and a figure past the
 * calculator's range, but any path that skips a form (a voice entry, a scripted import, a future assistant) reached the
 * table unchecked. A minus is never an amount here (the side is [LedgerEntry.isGiven] / [CashEntry.isIncome]); NaN and
 * infinity are no amount at all; a figure past [com.innovation313.roshankhata.ui.Calc.MAX_ABS] cannot be exact to the
 * paisa. Zero stays allowed: goods given at no price, a free ticket. Thrown inside the transaction, so nothing is written.
 */
private fun requireBookAmount(amount: Double) {
    // A hair below zero is arithmetic noise from a computed remainder, not a minus anyone typed.
    require(amount.isFinite() && amount > -1e-6 && amount <= com.innovation313.roshankhata.ui.Calc.MAX_ABS) {
        "not an amount the book may hold: $amount"
    }
}

/** A bill's entry time: its own when the bill is dated that same day, else the bill's day (3 Nov 2026 audit, L09). */
private fun onBillDay(entryTime: Long, billDate: Long): Long =
    if (DayMath.dayNumber(entryTime) == DayMath.dayNumber(billDate)) entryTime else billDate

/** A form's field: [after] when the form changed it from [before], else what the row holds [now] ([KhataDao.editParty]). */
private fun <T> changed(before: T, after: T, now: T): T = if (before == after) now else after
