package com.innovation313.roshankhata.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.security.SecureRandom

/**
 * Who is at the counter, and what they may do (POS Phase 5; the owner's PIN,
 * counter mode and the wait after wrong PINs since 21 Oct 2026, the critical
 * review).
 *
 * Two kinds of device:
 *
 *  - The owner's own phone or computer (counter mode off, the default): the
 *    owner is at it, and nothing is withheld. A staff member may sign in here
 *    so their name goes on what they do — for names only: signing out is the
 *    owner again, as the device is the owner's (22 Oct 2026, the review: this
 *    said it took the owner's PIN, and it never did).
 *  - A counter that staff use ([counterMode] on, a setting of this device
 *    alone): it opens [locked] — nobody is anybody until they sign in with
 *    their own PIN — and only the owner's PIN turns counter mode off again.
 *
 * A signed-in manager may do what the owner can at the counter but not the
 * owner's own things (settings, restoring a backup, staff); a cashier rings
 * up, takes money and holds tickets, and for anything that undoes, marks down
 * or rewrites the book — a void, a return, a discount past
 * [CASHIER_DISCOUNT_CAP], a price, an edit or delete, an export, a report — a
 * manager or the owner types their PIN over the cashier's shoulder
 * ([override]), and the audit log says who did.
 *
 * The owner's PIN lives in the book ([BookSettings.OWNER_PIN_HASH], a salted
 * PBKDF2 hash — never the PIN), so it travels with every copy of the book;
 * counter mode and the count of wrong PINs belong to the device ([store]),
 * and so does a copy of the owner's last right PIN's hash, which a book on a
 * counter without an owner PIN of its own takes ([rememberOwner], [ownerPin]).
 * Five wrong PINs in a row wait 30 seconds, and every five more wait twice as
 * long, up to 15 minutes — kept on the device, so closing the app does not
 * clear it, and never longer than 15 minutes whatever the clock said.
 *
 * On a counter, an owner's or a manager's session ends after
 * [ELEVATED_IDLE_MS] with nothing done ([touch], [expireIfIdle]); a cashier's
 * stays, as the till is theirs all day.
 *
 * The signed-in user is kept in memory only: a restart is a sign-out, as a
 * till's is. Every sale, return and void carries the name of whoever was
 * signed in ([userName]).
 */
object Access {

    enum class Permission {
        VOID, RETURN, DISCOUNT_ANY, PRICE_EDIT, EXPORT, STOCK_ADJUST, SETTINGS, BACKUP, STAFF, CREDIT_OVER,
        /** Changing or removing what is already written: entries, parties, cashbook rows, cheques, bills, the bin. */
        EDIT_BOOK,
        /** The shop's figures: sales report, profit, insights, cash flow, zakat, the khata report. */
        REPORTS,
        /** Hudhud's own settings on this device: his voice, pace and sounds, what he calls the owner, matters of faith (22 Dec 2026). */
        HUDHUD
    }

    /** Of the subtotal: what a cashier may give off a ticket without asking. */
    const val CASHIER_DISCOUNT_CAP = 0.05

    /** The owner's name in an audit row. */
    const val OWNER = "owner"

    /** What a manager may not do even at the counter: the owner's own things. */
    private val OWNER_ONLY = setOf(Permission.SETTINGS, Permission.BACKUP, Permission.STAFF)

    /**
     * This device's own keeping (the phone's preferences, the computer's
     * app.properties): counter mode and the wrong-PIN count. Set once at
     * start; null in tests, where everything lives in memory.
     */
    interface DeviceStore {
        fun get(key: String): String?
        fun put(key: String, value: String?)
    }

    @Volatile
    var store: DeviceStore? = null
        set(value) {
            field = value
            counterMode = value?.get(KEY_COUNTER) == "1"
            current = null
            ownerIn = false
        }

    /**
     * A second keeper of the wrong-PIN counts and waits, for a device whose settings are a file anyone at the till can edit
     * (23 Dec 2026, BC-3213): two lines taken out of the computer's app.properties cleared the wait, and the owner's PIN
     * could be guessed without end. The larger of the two counts holds. Null on the phone, whose own settings only the app
     * can reach.
     */
    @Volatile var guard: DeviceStore? = null

    /** The signed-in staff member, or null. */
    var current: Staff? by mutableStateOf(null)
        private set

    /** The owner signed in with their PIN (on a counter, or after a staff member). */
    var ownerIn: Boolean by mutableStateOf(false)
        private set

    /** This device is a counter that staff use: it opens locked. */
    var counterMode: Boolean by mutableStateOf(false)
        private set

    /** The owner is at the device: signed in with the PIN, or on the owner's own device with nobody else signed in. */
    val isOwner: Boolean get() = current == null && (ownerIn || !counterMode)

    /** A counter with nobody signed in: everything waits for a sign-in. */
    val locked: Boolean get() = counterMode && current == null && !ownerIn

    val role: String? get() = current?.role

    /** The name written on what is done now: the staff member's, or null for the owner (as every entry before). */
    val userName: String? get() = current?.name

    /**
     * Told after every sign-in, sign-out and change of counter mode, on the thread that made it (22 Dec 2026, RK-084,
     * contract C9): the phone's AccessUi drops a PIN's allowance not used yet and closes what the last person had open.
     * One listener, set once at the start; null on the computer and in tests that do not need it. It
     * may be called with a write of the book under way ([requireAllowed]), so it only posts what it has to do.
     */
    @Volatile var onSession: (() -> Unit)? = null

    private fun sessionMoved() { runCatching { onSession?.invoke() } }

    fun signIn(staff: Staff) { current = staff; ownerIn = false; lastTouch = monotonicNow(); sessionMoved() }
    fun signInOwner() { current = null; ownerIn = true; lastTouch = monotonicNow(); sessionMoved() }

    /**
     * The staff row [id] was written, or is gone ([row] null): by a screen here or by live sync (22 Dec 2026, H4-19,
     * contract C16). [current] is a copy taken at sign-in, so a cashier removed or a manager made a cashier kept the old
     * rights until the app closed. When it is the person signed in: gone, taken off the list, or given another role or
     * PIN = signed out; anything else (a phone number, the pay) = the copy is refreshed.
     */
    fun staffChanged(id: Long, row: Staff?) {
        val now = current ?: return
        if (now.id != id) return
        if (row == null || !row.isActive || row.role != now.role || row.pinHash != now.pinHash || row.pinSalt != now.pinSalt) signOut()
        else current = row
    }

    /**
     * How long an owner's or a manager's session on a counter lasts with
     * nothing done (22 Oct 2026, the review: one sign-in to change a price
     * left the cashier with owner rights — staff, restore, export — all day).
     */
    const val ELEVATED_IDLE_MS = 5 * 60_000L

    /**
     * The platform's own clock for [monotonicNow], when Java's is not good enough: the phone's elapsedRealtime, set by
     * AccessUi.install. Null = Java's. The idle count starts again from it.
     */
    @Volatile var clock: (() -> Long)? = null
        set(value) { field = value; lastTouch = monotonicNow() }

    /**
     * Milliseconds that only go forward, whatever the wall clock is set to (22 Dec 2026, H3-16, contract C16): for how long
     * a session was idle, never for a date. A clock put back two hours kept the owner's session open for two hours more.
     */
    fun monotonicNow(): Long = clock?.invoke() ?: (System.nanoTime() / 1_000_000)

    @Volatile private var lastTouch: Long = monotonicNow()

    /** Something was done at the device (a key, a click, a tap). A session idle too long ends first. [now] is [monotonicNow]'s. */
    fun touch(now: Long = monotonicNow()) {
        expireIfIdle(now)
        lastTouch = now
    }

    /** Ends an owner's or a manager's session on a counter idle for [ELEVATED_IDLE_MS]; true when it did. [now] is [monotonicNow]'s. */
    fun expireIfIdle(now: Long = monotonicNow()): Boolean {
        if (!counterMode) return false
        val elevated = ownerIn || current?.role == Role.MANAGER
        if (!elevated || now - lastTouch < ELEVATED_IDLE_MS) return false
        signOut()
        return true
    }

    /** Back to the start: on the owner's device that is the owner; on a counter, locked. */
    fun signOut() { current = null; ownerIn = false; sessionMoved() }

    /** True for what only the owner may allow: a manager's PIN does not open it. */
    fun ownerOnly(p: Permission): Boolean = p in OWNER_ONLY

    fun can(p: Permission): Boolean = when {
        isOwner -> true
        current?.role == Role.MANAGER && current?.isActive == true -> p !in OWNER_ONLY
        else -> false
    }

    /**
     * The data layer's own gate (23 Oct 2026, the review: the role checks
     * lived only in the screens, so one screen that forgot its gate let a
     * cashier void, refund or change stock with no PIN). [p] goes through when
     * the signed-in user may, or when [allowedBy] names who gave their PIN for
     * it (the `by` the screen's PIN prompt hands back); otherwise
     * [CounterRefused] with [CounterRefused.Why.NOT_ALLOWED], and nothing is written.
     */
    fun requireAllowed(p: Permission, allowedBy: String?) {
        // A counter's session idle too long ends before its rights are used (23 Dec 2026, BC-3202): the owner's form left open
        // on the counter was the cashier's to save.
        expireIfIdle()
        if (!can(p) && allowedBy.isNullOrBlank()) throw CounterRefused(CounterRefused.Why.NOT_ALLOWED, "not allowed: $p")
    }

    /** " · <who allowed it>" for an audit row's detail, or nothing when the user's own right was enough. */
    fun allowedNote(allowedBy: String?): String = allowedBy?.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()

    /**
     * Counter mode on or off for this device. The screens ask for the owner's
     * PIN first (and refuse to turn it on while the book has none). Turning it
     * on locks the counter at once (22 Oct 2026, the review: it left the owner
     * signed in, and the device was handed over with the owner's rights);
     * turning it off makes this the owner's device again.
     */
    fun switchCounterMode(on: Boolean) {
        store?.put(KEY_COUNTER, if (on) "1" else null)
        counterMode = on
        current = null
        ownerIn = false
        sessionMoved()
    }

    /**
     * Where this device's id comes from when its settings are a file anyone
     * at the till can edit — the computer's app.properties (22 Oct 2026, the
     * review: a device id copied out of a daily copy's owner_devices into it
     * made a counter the owner's computer, no PIN asked). The computer sets
     * it to its Windows machine id (as a hash); null on the phone, whose own
     * settings only the app can read. Asked once, on a worker thread.
     */
    @Volatile
    var machineId: (() -> String?)? = null
        set(value) { field = value; machineIdKept = null }

    @Volatile private var machineIdKept: String? = null

    /**
     * This device's own id: the machine's on a computer that has one
     * ([machineId]), else made once and kept in the device's settings; "" in
     * tests without either.
     */
    fun deviceId(): String {
        machineIdKept?.let { return it }
        machineId?.let { source ->
            runCatching { source() }.getOrNull()?.takeIf { it.isNotBlank() }?.let { machineIdKept = it; return it }
        }
        val s = store ?: return ""
        s.get(KEY_DEVICE)?.takeIf { it.isNotBlank() }?.let { return it }
        val id = Uid.next()
        s.put(KEY_DEVICE, id)
        return id
    }

    private suspend fun ownerDevices(dao: KhataDao): Set<String> =
        dao.settingValue(BookSettings.OWNER_DEVICES).orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    /**
     * The switch written into the book too ([BookSettings.COUNTER_USED],
     * [BookSettings.OWNER_DEVICES]): on, this device stops being one of the
     * owner's; off, it becomes one. Called with [switchCounterMode] after the
     * owner's PIN.
     */
    suspend fun recordCounterMode(dao: KhataDao, on: Boolean) {
        val me = deviceId()
        if (me.isEmpty()) return
        if (on) dao.setSetting(BookSettings.COUNTER_USED, "1")
        val owners = ownerDevices(dao)
        val next = if (on) owners - me else owners + me
        if (next != owners) dao.setSetting(BookSettings.OWNER_DEVICES, next.sorted().joinToString(",").ifEmpty { null })
    }

    /**
     * The book's word on this device (the computer calls it when a book
     * opens): a book that has had a counter makes this device a counter
     * unless the owner has made it theirs — whatever the device's own
     * settings file says. A counter this device already is, is told to the
     * book. Returns true when this turned counter mode on.
     */
    suspend fun applyBook(dao: KhataDao): Boolean {
        val me = deviceId()
        if (me.isEmpty()) return false
        val used = BookSettings.isOn(dao.settingValue(BookSettings.COUNTER_USED))
        if (!used) {
            if (counterMode) recordCounterMode(dao, true)
            return false
        }
        if (counterMode || me in ownerDevices(dao)) return false
        store?.put(KEY_COUNTER, "1")
        counterMode = true
        current = null
        ownerIn = false
        sessionMoved()
        return true
    }

    /**
     * Whether this discount needs a manager's PIN from whoever is signed in.
     * [gross] is the goods before any discount (21 Oct 2026): measured on
     * what was left after the lines' own discounts, a 100% line discount left
     * nothing to measure on and went through with no PIN.
     */
    fun discountNeedsOverride(discount: Double, gross: Double): Boolean =
        !can(Permission.DISCOUNT_ANY) && discount > Money.halfCoin && discount > gross.coerceAtLeast(0.0) * CASHIER_DISCOUNT_CAP + Money.halfCoin

    // ---- The owner's PIN (in the book) ----

    /** The owner's PIN as the book keeps it: a hash and its salt. */
    data class OwnerPin(val hash: String, val salt: String) {
        fun matches(pin: String): Boolean = runCatching { PinHash.matches(pin, salt, hash) }.getOrDefault(false)
    }

    /**
     * The book's owner PIN, or null when none has been set. On a counter, a
     * book without one first takes the one this device keeps
     * ([rememberOwner]), so a counter is never locked against its owner;
     * elsewhere a book without one stays without.
     */
    suspend fun ownerPin(dao: KhataDao): OwnerPin? {
        bookOwnerPin(dao)?.let { return it }
        if (!counterMode) return null
        val s = store ?: return null
        val kept = OWNER_KEYS.map { (_, k) -> s.get(k) }
        if (kept.any { it.isNullOrEmpty() }) return null
        // A book that cannot be written (a helper's read-only copy) stays as it is.
        runCatching { dao.adoptOwnerPin(kept[0]!!, kept[1]!!, kept[2]!!, kept[3]!!) }
        return bookOwnerPin(dao)
    }

    private suspend fun bookOwnerPin(dao: KhataDao): OwnerPin? {
        val hash = dao.settingValue(BookSettings.OWNER_PIN_HASH) ?: return null
        val salt = dao.settingValue(BookSettings.OWNER_PIN_SALT) ?: return null
        return OwnerPin(hash, salt)
    }

    // The owner's PIN this device keeps (22 Oct 2026, the review). A counter
    // is a device the owner made one with the owner's PIN; a book opened on it
    // without an owner PIN of its own — a shop added on the counter, a phone's
    // book paired in, a shop never set up for it — left the owner no way back
    // in: the counter opened locked, its owner row asked for a PIN the book
    // did not have, and the device stayed so after every restart. So each time
    // the owner's PIN is typed right on a device (or set on it), the device
    // keeps the book's four owner keys — hashes and salts, never a PIN — and on
    // a counter a book without them takes them, with an audit row.
    private val OWNER_KEYS = listOf(
        BookSettings.OWNER_PIN_HASH to KEY_OWNER_HASH,
        BookSettings.OWNER_PIN_SALT to KEY_OWNER_SALT,
        BookSettings.OWNER_RECOVERY_HASH to KEY_OWNER_RECOVERY_HASH,
        BookSettings.OWNER_RECOVERY_SALT to KEY_OWNER_RECOVERY_SALT
    )

    /**
     * The owner's PIN was just typed right on this device, or set on it: the
     * device keeps this book's owner keys for a book on this counter that has
     * none ([ownerPin]). Nothing is kept from a book without all four.
     */
    suspend fun rememberOwner(dao: KhataDao) {
        val s = store ?: return
        val values = OWNER_KEYS.map { (book, _) -> dao.settingValue(book) }
        if (values.any { it.isNullOrEmpty() }) return
        OWNER_KEYS.forEachIndexed { i, (_, device) -> s.put(device, values[i]) }
    }

    /** True when this device keeps an owner's PIN ([rememberOwner]). */
    fun remembersOwner(): Boolean = store?.let { s -> OWNER_KEYS.all { (_, k) -> !s.get(k).isNullOrEmpty() } } == true

    /**
     * Sets (or replaces) the owner's PIN, and returns a new recovery code —
     * shown to the owner once, kept only as its hash — that can set a new PIN
     * if this one is forgotten. The screens ask for the old PIN, or the
     * recovery code, before replacing one. One audit row.
     */
    suspend fun setOwnerPin(dao: KhataDao, pin: String): String = checkNotNull(writeOwnerPin(dao, pin, first = false))

    /** [setOwnerPin] for a book believed to have none; null, and nothing written, when it has one after all: that one is asked for. */
    suspend fun setFirstOwnerPin(dao: KhataDao, pin: String): String? = writeOwnerPin(dao, pin, first = true)

    private suspend fun writeOwnerPin(dao: KhataDao, pin: String, first: Boolean): String? {
        require(PinHash.validOwner(pin)) { "the owner's PIN is 6 to 8 digits" }
        val salt = PinHash.salt()
        val code = RecoveryCode.next()
        val codeSalt = PinHash.salt()
        if (!dao.saveOwnerPin(PinHash.hash(pin, salt), salt, PinHash.hash(RecoveryCode.normal(code), codeSalt), codeSalt, userName, first)) return null
        rememberOwner(dao)
        ownerPinShort = false
        return code
    }

    /** True when [code] is the book's recovery code (spaces, dashes and case do not matter). */
    suspend fun recoveryMatches(dao: KhataDao, code: String): Boolean {
        val hash = dao.settingValue(BookSettings.OWNER_RECOVERY_HASH) ?: return false
        val salt = dao.settingValue(BookSettings.OWNER_RECOVERY_SALT) ?: return false
        return runCatching { PinHash.matches(RecoveryCode.normal(code), salt, hash) }.getOrDefault(false)
    }

    /**
     * A manager's or the owner's PIN typed to allow one thing. [ownerPin]
     * checks the owner's PIN (the book's, [OwnerPin.matches]); null when the
     * book has none, and then the owner's row is not offered. Returns who
     * allowed it, for the audit row, or null.
     */
    fun override(candidates: List<Staff>, staffId: Long?, pin: String, ownerPin: ((String) -> Boolean)?): String? {
        if (staffId == null) return if (ownerPin != null && ownerPin(pin)) OWNER else null
        val s = candidates.firstOrNull { it.id == staffId && it.role == Role.MANAGER && it.isActive } ?: return null
        val hash = s.pinHash ?: return null
        val salt = s.pinSalt ?: return null
        return if (PinHash.matches(pin, salt, hash)) s.name else null
    }

    /**
     * The owner's PIN just typed right is shorter than an owner's PIN may now
     * be (one set before 22 Oct 2026): the screens ask the owner to change it.
     */
    var ownerPinShort: Boolean by mutableStateOf(false)

    /** Called with a PIN the owner just typed right. */
    fun ownerPinTyped(pin: String) { ownerPinShort = pin.length < PinHash.OWNER_MIN }

    /** True when [pin] is this staff member's. */
    fun pinMatches(s: Staff, pin: String): Boolean {
        val hash = s.pinHash ?: return false
        val salt = s.pinSalt ?: return false
        return PinHash.matches(pin, salt, hash)
    }

    // ---- Wrong PINs ----

    /** Wrong PINs in a row before a wait. */
    const val MISSES_PER_WAIT = 5
    private const val FIRST_WAIT_MS = 30_000L
    private const val LONGEST_WAIT_MS = 15 * 60_000L

    /**
     * Whose PIN is being tried (21 Oct 2026, the critical review): each
     * account keeps its own count and its own wait. With one count for all,
     * a cashier's own right PIN cleared the misses made guessing the owner's,
     * so the owner's PIN could be guessed without end, four at a time.
     */
    // By the row's uid, not its id (23 Oct 2026, the review): ids start at 1 in every shop's book, and the
    // counts are the device's, so staff 2 of one shop shared a count and a wait with staff 2 of another.
    // A row from before uids (none since schema 38) keeps its id. Old counts are simply forgotten.
    fun account(staff: Staff?): String = staff?.let { "staff:" + (it.uid?.takeIf { u -> u.isNotBlank() } ?: it.id.toString()) } ?: OWNER

    /** The account of a PIN typed where it is not known whose it is (the old single count). */
    const val ANY = "any"

    private val memMisses = java.util.concurrent.ConcurrentHashMap<String, Int>()
    private val memWaitUntil = java.util.concurrent.ConcurrentHashMap<String, Long>()

    private fun key(base: String, account: String) = if (account == ANY) base else "$base:$account"
    /** What the settings, their second keeper and this run's own memory say, each null when it says nothing. */
    private fun kept(base: String, account: String): List<Long> =
        listOfNotNull(store, guard).mapNotNull { k -> runCatching { k.get(key(base, account)) }.getOrNull()?.toLongOrNull() }
    private fun keep(base: String, account: String, value: String?) {
        store?.put(key(base, account), value)
        guard?.let { g -> runCatching { g.put(key(base, account), value) } }
    }
    private fun misses(account: String): Int = kept(KEY_MISSES, account).maxOrNull()?.toInt() ?: memMisses[account] ?: 0
    private fun waitUntil(account: String): Long = kept(KEY_WAIT_UNTIL, account).maxOrNull() ?: memWaitUntil[account] ?: 0L

    /**
     * Milliseconds still to wait before another PIN of [account] may be tried;
     * 0 when one may. Never more than the longest wait (22 Oct 2026, the
     * review: a wait set while the clock read years ahead lasted until then,
     * and blocked the recovery code too).
     */
    fun waitMillis(now: Long = System.currentTimeMillis(), account: String = ANY): Long {
        val wall = (maxOf(waitUntil(account), waitUntil(ANY)) - now).coerceIn(0L, LONGEST_WAIT_MS)
        // L51 (8 Nov 2026): a wait is also kept on the monotonic clock while the app runs, so winding
        // the system clock forward cannot end it. Only when the caller asked with the real clock.
        if (Math.abs(now - System.currentTimeMillis()) > 5_000L) return wall
        return maxOf(wall, monoLeft(account), monoLeft(ANY))
    }

    private val monoUntil = java.util.concurrent.ConcurrentHashMap<String, Long>()
    internal fun monoLeftForTest(): Long = monoLeft(ANY)
    private fun monoLeft(account: String): Long {
        val until = monoUntil[account] ?: return 0L
        return ((until - System.nanoTime()) / 1_000_000L).coerceIn(0L, LONGEST_WAIT_MS)
    }

    /** The same, in whole seconds rounded up, for the screen. */
    fun waitSeconds(now: Long = System.currentTimeMillis(), account: String = ANY): Int = ((waitMillis(now, account) + 999) / 1000).toInt()

    /**
     * A PIN was tried. A right one clears the count; a wrong one adds to it,
     * and every [MISSES_PER_WAIT]th starts a wait: 30 s, then 1 min, 2, 4 …
     * up to 15 minutes. Returns true when this miss started a wait (the
     * caller writes the audit row).
     */
    @Synchronized
    fun pinTried(right: Boolean, now: Long = System.currentTimeMillis(), account: String = ANY): Boolean {
        if (right) {
            // Only this account's count is cleared: another's right PIN says nothing about this one.
            memMisses.remove(account); memWaitUntil.remove(account); monoUntil.remove(account)
            keep(KEY_MISSES, account, null); keep(KEY_WAIT_UNTIL, account, null)
            return false
        }
        val n = misses(account) + 1
        memMisses[account] = n
        keep(KEY_MISSES, account, n.toString())
        if (n % MISSES_PER_WAIT != 0) return false
        val doublings = (n / MISSES_PER_WAIT - 1).coerceAtMost(10)
        val wait = (FIRST_WAIT_MS shl doublings).coerceAtMost(LONGEST_WAIT_MS)
        memWaitUntil[account] = now + wait
        monoUntil[account] = System.nanoTime() + wait * 1_000_000L
        keep(KEY_WAIT_UNTIL, account, (now + wait).toString())
        return true
    }

    /**
     * Checks [pin] with the wait in force: null while waiting (nothing is
     * compared), else whether [check] accepted it — counted either way.
     * [onWait] is told when this miss started a wait, for the audit row.
     */
    fun tryPin(pin: String, now: Long = System.currentTimeMillis(), onWait: () -> Unit = {}, account: String = ANY, check: (String) -> Boolean): Boolean? {
        if (waitMillis(now, account) > 0L) return null
        val right = check(pin)
        if (pinTried(right, now, account)) onWait()
        return right
    }

    /** For tests: forget the device and every count. */
    fun resetForTest() {
        store = null
        guard = null
        machineId = null
        memMisses.clear(); memWaitUntil.clear(); monoUntil.clear()
        counterMode = false
        current = null; ownerIn = false
        ownerPinShort = false
    }

    private const val KEY_COUNTER = "access_counter_mode"
    private const val KEY_DEVICE = "access_device_id"
    private const val KEY_MISSES = "access_pin_misses"
    private const val KEY_WAIT_UNTIL = "access_pin_wait_until"
    private const val KEY_OWNER_HASH = "access_owner_hash"
    private const val KEY_OWNER_SALT = "access_owner_salt"
    private const val KEY_OWNER_RECOVERY_HASH = "access_owner_recovery_hash"
    private const val KEY_OWNER_RECOVERY_SALT = "access_owner_recovery_salt"
}

/**
 * The owner's recovery code: eight letters and figures, none that look alike
 * (no 0/O, 1/I/L), shown as two groups of four. Typed back with or without
 * the dash, in either case.
 */
object RecoveryCode {
    private const val ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"

    fun next(random: SecureRandom = SecureRandom()): String {
        val s = (1..8).map { ALPHABET[random.nextInt(ALPHABET.length)] }.joinToString("")
        return s.substring(0, 4) + "-" + s.substring(4)
    }

    /** Upper case, letters and figures only: what the hash is taken of. */
    fun normal(code: String): String = code.uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }
}
