package com.innovation313.roshankhata.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.dotted
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.Words

/** A customer or supplier. */
@Entity(
    tableName = "parties",
    // (isDeleted, name): the Khata list reads every live party in name
    // order; with this the walk is the index, not a scan and a sort (P2, 7 Oct).
    indices = [Index(value = ["qrToken"], unique = true), Index(value = ["isDeleted", "name"]), Index("uid")]
)
data class Party(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phone: String? = null,

    /**
     * How a village customer is actually told apart from the next one.
     *
     * Three men named Ali Raza buy from the same shop; what separates them is
     * whose son they are and which village they come from. A ledger that
     * holds only the name leaves the owner to write "Ali Raza 2" and hope
     * they remember which is which. Both nullable: a town customer with a
     * phone number needs neither, and neither is ever required to save.
     */
    val fatherName: String? = null,
    val village: String? = null,

    /** true = customer, false = supplier */
    val isCustomer: Boolean = true,
    /** Local file path to the party's photo, if set. Never leaves the device. */
    val photoPath: String? = null,
    /**
     * The most the owner is willing to let this party owe.
     *
     * Null means no limit is set — and that is the honest default. A limit
     * invented on the owner's behalf would be a number they never agreed to,
     * warning them against their own business decisions.
     */
    val creditLimit: Double? = null,

    /**
     * The customer's QR identity — what their card carries.
     *
     * A random token and not the row id, because a printed card outlives the
     * database that issued it: a restore or an import that renumbered the ids
     * would kill every card already in a customer's pocket. The token never
     * changes for as long as the customer exists.
     *
     * It is also all the card carries. No name, no phone, no balance — a lost
     * card tells its finder nothing, because the token only means something
     * inside this app on the owner's phone.
     */
    val qrToken: String? = QrTag.newToken(),

    val createdAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val deletedAt: Long? = null,

    /**
     * "Never offer to WhatsApp this customer an entry" (v23). For the ones
     * a message after every entry would only annoy — family, a daily regular.
     * Reminders are untouched; this only silences the after-entry offer.
     */
    val noEntryShare: Boolean = false,

    /**
     * "Fasal bech kar dunga" (v28): the day the customer said he would pay —
     * the end of the harvest he named. Until then Follow-up does not push
     * him up as late; on and after it, he comes first. Cleared when his
     * balance is settled from his own screen. Null = no such promise.
     */
    val harvestPromise: Long? = null,
    /** This row's identity across devices and backups (schema 38, live sync). */
    val uid: String? = Uid.next(),

    /**
     * The owner's private note on this person (schema 43, 4 Nov 2026): "pays on the 10th", "only cash". Never
     * printed on a statement, a reminder or the customer's card; the page shows only that there is one. See
     * [PartyNote]. Null on every party written before, and wherever nothing was written.
     */
    val note: String? = null,

    /** Which price list this customer buys at ([PriceTier], schema 47): null = the ordinary one, as every customer before. */
    val priceTier: String? = null
)

/**
 * How confident the owner is of collecting a receivable.
 * This matters for Zakat: scholars treat a debt you're sure of differently
 * from one you may never see again.
 */
object Recovery {
    /** Confident of collection — commonly treated as Zakat-liable each year. */
    const val CERTAIN = 0
    /** Doubtful — many scholars hold Zakat is due only once it is actually received. */
    const val DOUBTFUL = 1
}

/**
 * How a payment reached the shop.
 *
 * Stored as these keys, never as the translated label: a ledger restored on a
 * phone set to Urdu must still know that "cheque" means cheque, and a key that
 * changed with the language would make a backup unreadable by the app that
 * wrote it.
 *
 * [label] falls back to showing an unrecognised key as it was stored rather
 * than blanking it or calling it cash. A value this version does not know is
 * still something the owner recorded.
 */
object PaymentMethod {
    const val CASH = "cash"
    const val BANK = "bank"
    const val CHEQUE = "cheque"
    const val ONLINE = "online"
    /** A mobile wallet (JazzCash, Easypaisa, bKash, UPI, GoPay… — the profile's wallet field names the country's), 29 Oct 2026. */
    const val WALLET = "wallet"

    val ALL = listOf(CASH, BANK, CHEQUE, ONLINE, WALLET)

    /**
     * The string key of [key]'s label (payment_method_*), or null for a key
     * this version does not know. One table for every picker, receipt and
     * report on both platforms (29 Oct 2026: seven copies of this `when`
     * each had to learn WALLET).
     */
    fun wordKey(key: String): String? = when (key) {
        CASH -> W.payment_method_cash
        BANK -> W.payment_method_bank
        CHEQUE -> W.payment_method_cheque
        ONLINE -> W.payment_method_online
        WALLET -> W.payment_method_wallet
        else -> null
    }

    /** [key]'s label in the app's language; an unrecognised key as it was stored (see the class note). */
    fun label(words: Words, key: String): String =
        wordKey(key)?.let { words.text(it) } ?: key

    /**
     * How a payment came, for a receipt or a statement row: the method's label,
     * then "Ref: <id>" when a reference was written down ("Bank transfer · Ref: TID 778…"),
     * the id sealed left-to-right so it is not reordered inside an Urdu line.
     * Null when neither was recorded — an unrecorded method is not cash.
     */
    fun said(words: Words, method: String?, ref: String?): String? {
        val m = method?.takeIf { it.isNotBlank() }?.let { label(words, it) }
        val r = ref?.trim()?.takeIf { it.isNotEmpty() }?.let {
            words.text(W.payment_scan_reference, Format.ltr(it))
        }
        return listOfNotNull(m, r).dotted().ifEmpty { null }
    }

    // labelOf(context, key), the phone's call shape, is in the app (PaymentMethodLabels.kt) over [label].
}

/** A single ledger entry against a party. */
@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = Party::class,
            parentColumns = ["id"],
            childColumns = ["partyId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    // (partyId, isDeleted, timestamp, …): a customer's live lines in order (P2, 7 Oct), and since schema 42
    // (3 Nov 2026, the speed work) the columns every per-party sum and habit reads — isGiven, amount,
    // pairedEntryId, isQarzeHasna — so a balance is read off the index alone; the 7 Oct index of the first
    // three found a party's lines and then fetched each from the table ([Schema42]).
    // The single partyId index stays: Room expects every declared index to
    // exist, and dropping it would be a migration of its own for no gain.
    // isDeleted+timestamp and entryNumber: schema 41 (30 Oct 2026, the speed review — every whole-book date window read the whole table).
    indices = [
        Index("partyId"), Index("productId"), Index("billItemId"),
        Index(value = ["partyId", "isDeleted", "timestamp", "isGiven", "amount", "pairedEntryId", "isQarzeHasna"]),
        Index("uid"), Index(value = ["isDeleted", "timestamp"]), Index("entryNumber")
    ]
)
data class LedgerEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val partyId: Long,
    /** Always positive. Direction is carried by [isGiven]. */
    val amount: Double,
    /**
     * true  = "I Gave"  (money/goods went out; party owes me)
     * false = "I Got"   (money/goods came in; reduces what party owes)
     */
    val isGiven: Boolean,
    val note: String? = null,
    /** Human-facing reference number, e.g. "RK-000123". */
    val entryNumber: String,
    val timestamp: Long = System.currentTimeMillis(),

    /**
     * Qarz-e-Hasna: a benevolent, interest-free loan.
     * Flagged so it is never mixed into trade receivables, and so no
     * interest or late-fee logic can ever be applied to it.
     */
    val isQarzeHasna: Boolean = false,

    /** One of [Recovery.CERTAIN] or [Recovery.DOUBTFUL]. */
    val recovery: Int = Recovery.CERTAIN,

    /**
     * What actually moved, alongside the money — e.g. 5 bags of urea,
     * 2 litres of pesticide. An agri-dealer's ledger is not only rupees;
     * the goods matter as much as the amount. Optional: a plain cash
     * entry leaves these null.
     */
    val itemName: String? = null,
    val quantity: Double? = null,
    /** Free text so it fits any trade: bag, litre, kg, maund, packet, piece. */
    val unit: String? = null,

    /**
     * A photograph of the bill or slip this entry came from, kept on this
     * phone under the app's own files.
     *
     * Deliberately left out of statements and shares, the same way a
     * customer's photo is: a bill often carries another buyer's name or a
     * rate the owner would rather not forward with it.
     */
    val billPhotoPath: String? = null,

    /**
     * The product this sale was of, once it is known.
     *
     * Nullable, and null on every entry written before products existed. The
     * free-text [itemName] above is untouched and remains what the owner
     * typed; this is the anchor that lets the same goods be counted, traced to
     * a batch, and found again next season. No foreign key on purpose — see
     * the note on [Product].
     */
    val productId: Long? = null,

    /**
     * The supplier bill line this sale came out of, where the owner knows it.
     *
     * Carries the batch number with it, so a bad batch can be traced to the
     * customers who received it. Nullable: most sales will not be tagged, and
     * for those the fallback is which customers bought the product while that
     * batch was in stock.
     */
    val billItemId: Long? = null,

    /**
     * Who wrote this entry, once a shop has more than one pair of hands.
     *
     * Null on every entry so far, and nothing sets it yet — deliberately. A
     * column costs a migration whenever it arrives; arriving now means the
     * entries written between today and the day staff logins exist already
     * have somewhere for the answer to go, instead of a stretch of ledger
     * that can never be attributed. Free text rather than a foreign key: a
     * name written on an entry should outlive the person leaving the shop.
     */
    val createdBy: String? = null,

    /**
     * How the money came in — cash, bank transfer, cheque, online.
     *
     * Only ever set on an "I Got" entry: money going OUT of the shop as goods
     * on udhar was not paid by any method, and a method recorded against it
     * would be a lie on the statement.
     *
     * Free text holding one of [PaymentMethod]'s keys rather than an Int, so
     * a backup taken today still reads correctly if the list ever grows, and
     * so an unknown value from a newer release degrades to "shown as typed"
     * instead of pointing at the wrong method. Null on every entry written
     * before this column existed, and on every entry where the owner did not
     * say — which is not the same as cash, and is never displayed as cash.
     */
    val paymentMethod: String? = null,

    /**
     * The reference of the payment [paymentMethod] names, when the owner wrote
     * it down (schema 39, 28 Oct 2026): a Raast or bank transfer's transaction
     * id, a JazzCash or Easypaisa TID, a cheque's number, the last digits of a
     * slip. Only meaningful beside a method other than cash — cash has no
     * reference — and only ever on an "I Got" entry, as the method is. Free
     * text, never parsed: it is what the customer's bank or wallet printed,
     * kept so a dispute can be answered. Null on every entry written before
     * the column existed and on every one where nothing was recorded.
     */
    val paymentRef: String? = null,

    /**
     * Which of the product's two prices this entry's goods went at — one of
     * [RateType]. Fixed when the entry is saved and never recalculated: the
     * price is agreed at the time of the sale, and a later change to the
     * product's rate must not reach back into what was already agreed.
     * Null on every entry written before this column existed, and on any
     * entry that carried no priced goods — unknown, never assumed.
     */
    val rateType: String? = null,

    /**
     * The other half of a cash sale: the "I got" entry recorded when the
     * money for this "I gave" arrived on the spot (or the reverse). Kept so
     * that deleting one half can offer to delete the other — a cash sale with
     * only one side left in the book is a balance that is simply wrong.
     * No foreign key: the pairing is a convenience, and an entry must stay
     * deletable on its own if the owner chooses.
     */
    val pairedEntryId: Long? = null,

    val isDeleted: Boolean = false,
    val deletedAt: Long? = null,

    /**
     * The crop season this credit belongs to, as SeasonBook keys it
     * ("R2026" = Rabi 2026-27, "K2026" = Kharif 2026), when the owner set it
     * himself (v24). Null = read from the date, which is right for nearly
     * every entry; the owner changes it only for the odd one out.
     */
    val season: String? = null,

    /**
     * The counter sale this entry was posted by (POS Phase 1, v32): the
     * "I gave" for the ticket, or an "I got" for one of its payments. Null
     * on every entry written by hand. No foreign key — a voided sale bins
     * its entries, it never erases them — and it is how a void finds exactly
     * the rows it must reverse.
     */
    val saleId: Long? = null,

    /**
     * What this entry is beyond its direction (schema 45, 16 Nov 2026): [EntryKind.NORMAL], or [EntryKind.OPENING] —
     * a balance owed from before the book (another app's file, or the owner's own mark). An opening balance counts in
     * every balance and statement and never in a sales figure. Changed only by [KhataDao.setEntryKind] (EDIT_BOOK,
     * written in Who did what); an edit of the entry keeps it. Every entry written before the column is NORMAL.
     */
    @ColumnInfo(defaultValue = "NORMAL") val entryKind: String = EntryKind.NORMAL,

    /**
     * This row's identity across copies of the book (schema 36): a random id
     * given once, kept by every backup and restore, the same on the phone and
     * the computer for a row that came from one copy. What a restore compares
     * to say what would be lost, and what a merge matches rows by. Null only
     * for a moment on a row restored from an old file; restoreAll fills it.
     */
    val uid: String? = Uid.next()
)

/**
 * One ledger entry with its customer's name attached — for the whole-ledger
 * report, which crosses every party at once rather than living inside one
 * party's own screen the way [LedgerEntry] normally does.
 */
data class EntryWithParty(
    val id: Long,
    val partyId: Long,
    val partyName: String,
    val amount: Double,
    val isGiven: Boolean,
    val note: String?,
    val entryNumber: String,
    val timestamp: Long,
    /** For the accountant's file ([LedgerCsv], H2-21): whose account, how it was paid, and whether it is an opening balance. */
    val isCustomer: Boolean = true,
    val paymentMethod: String? = null,
    val entryKind: String = EntryKind.NORMAL
)

/**
 * The Khata Report's figures over a whole window (17 Nov 2026, L026): the screen shows the entries a page at a time,
 * so its counts and totals come from the book, never from the rows it holds.
 */
data class RangeTotals(
    val entryCount: Int,
    val partyCount: Int,
    val gaveTotal: Double,
    val gotTotal: Double
)

/** Party plus its computed outstanding balance, for list display. */
data class PartyWithBalance(
    val id: Long,
    val name: String,
    val phone: String?,
    val isCustomer: Boolean,
    val photoPath: String?,
    /**
     * Positive  => party owes me (I should receive)
     * Negative  => I owe party (I should pay)
     */
    val balance: Double,
    /** Timestamp of the most recent entry, or 0 if the ledger is empty. */
    val lastActivity: Long = 0,
    val creditLimit: Double? = null,
    /** The price list he buys at ([PriceTier], schema 47). */
    val priceTier: String? = null
) {
    /** Dealt with and square: someone with no entry yet has settled nothing (BC-2767); the count and the filter alike. */
    val isSettled: Boolean get() = Money.isZero(balance) && lastActivity > 0L
}

/**
 * A business's headline numbers — for the delete-confirmation dialog, which
 * must show what is about to be lost before asking the owner to type the
 * shop's name. Read once, from a scratch connection to that business's own
 * file; see [Businesses.summaryOf].
 */
data class BusinessDeleteSummary(
    /** Customers and suppliers together, as the balance holds both. */
    val partyCount: Int,
    val netBalance: Double
)

/** What a binned account comes back with ([KhataDao.binnedPartyFigures]). */
data class BinnedPartyFigures(val partyId: Long, val balance: Double, val entryCount: Int)

/**
 * An entry's id and its bill-photo path — just enough for the image restore to
 * re-point each path at where the file now lives, without loading whole rows.
 */
data class EntryBillPhoto(
    val id: Long,
    val billPhotoPath: String?
)

/** Receivables split by recovery confidence, for the Zakat screen. */
data class ZakatInputs(
    val certainReceivables: Double,
    val doubtfulReceivables: Double,
    val qarzeHasnaGiven: Double,
    val payables: Double
)

/**
 * One customer's ledger, split the three ways Zakat cares about.
 *
 * Kept per customer rather than summed across the book, because a total
 * cannot tell the difference between money owed to you and money you owe.
 * Five hundred from one customer and three hundred owed to another is not
 * two hundred receivable and nothing payable — it is both, and Zakat treats
 * them as two different things.
 *
 * Each figure is positive when the customer owes the shop and negative when
 * the shop owes the customer, the same sign convention as everywhere else.
 */
data class PartyZakatBalance(
    val partyId: Long,
    val certain: Double,
    val doubtful: Double,
    val qarz: Double
)

/** One row of the "top products" insight. */
data class ProductStat(
    val name: String,
    val qty: Double,
    val unit: String?,
    val lines: Int
)

/** One row of the "top customers" insight. */
data class CustomerStat(
    val name: String,
    val total: Double
)
