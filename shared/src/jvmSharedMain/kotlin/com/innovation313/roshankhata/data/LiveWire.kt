package com.innovation313.roshankhata.data

import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.IOException
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.SecureRandom
import java.util.zip.Deflater
import java.util.zip.Inflater
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Live sync over the shop's own WiFi (Marhala 1, 22 Oct 2026): the phone and
 * the computer talk directly; nothing goes to the internet.
 *
 * Two kinds of frame, each: four letters, the sealed bytes' length, the
 * sealed bytes.
 *
 *  - "RKA2", pairing, once: the phone, having scanned the computer's code
 *    ("rklive:1?…", its addresses, its port and a secret made for that code),
 *    sends this book's sync identity and its whole book as [SealedChunks]
 *    under the code's secret: the identity first, opened before anything
 *    more is read, then the book a record at a time onto the disk (23 Oct
 *    2026: "RKA1" sealed it as one frame, gathered whole in memory before the
 *    secret was checked — a stranger's four bytes could make a device hold
 *    256 MB). The computer answers one byte, [OK] or [BAD], and shows the
 *    owner its usual restore confirmation: nothing is replaced without the
 *    owner's yes. "RKA1" is refused unread: update both devices.
 *  - "RKT2", a book given (23 Oct 2026): the other way round, for a computer,
 *    which has no camera to scan a phone's code. The computer shows a "give"
 *    code (`t=give`: its addresses, its port, a one-time secret); the phone
 *    that scans it asks with one small record sealed under the code's
 *    secret ([SealedChunks], opened before anything more is read), and is
 *    answered [OK] and the same offer a phone sender sends ([takeGift],
 *    [Gift]), then says [OK] or [BAD] itself once it has read the book. A
 *    stranger without the secret is answered [BAD] after at most a few
 *    hundred bytes, and nothing is prepared or written for it.
 *  - "RKL1", a round, every few seconds after: a request sealed with the
 *    book's own key (AES-256-GCM, deflated first; since 22 Oct 2026 with a
 *    key derived for that road, [Road]), answered by a reply sealed the same
 *    way for its own road, or a length of 0 when the computer does not hold
 *    this book's key (not confirmed yet, or another book).
 *
 * A stranger on the shop's network can neither read nor write a book: a
 * frame that does not open is answered and forgotten.
 */
object LiveWire {

    const val PREFIX = "rklive:1?"
    /** The computer's port, the same every time so the phone finds it again ("313"). */
    const val PORT = 47313
    /** A pairing's whole book, at most. */
    const val MAX_BYTES = 256 * 1024 * 1024
    /**
     * A round, at most (22 Oct 2026, the review: a round's length was read
     * and its bytes gathered up to 256 MB before anything was opened, so one
     * stranger's four bytes could make a phone run out of memory). A round
     * carries at most [LiveSync.PAGE] rows; a few MB is already generous.
     */
    const val MAX_ROUND_BYTES = 16 * 1024 * 1024
    /** How long a connection may take to say what it is, before anything is read of it. */
    private const val HELLO_MS = 5_000
    /** Connections the computer serves at once; more are let go at once. */
    private const val AT_ONCE = 4
    const val OK: Int = 1
    const val BAD: Int = 2
    /** A pairing refused because the two run different versions; the refuser's own schema follows (four bytes). An older app reads "refused". */
    const val OTHER_VERSION: Int = 5

    /** A round's refusal when the other device does not speak this version's wire (24 Nov 2026): both must be updated. */
    const val WIRE_OTHER = "protocol wire"
    /** The sender's sealed envelope carries a NEWER wire version's mark ([newerWire]): this device is the one to update (BC-272). */
    const val WIRE_NEWER = "protocol wire newer"
    /** The reverse, said by the computer to a newer phone whose request it cannot open: the computer is the older one. */
    const val WIRE_OLDER = "protocol wire older"

    /** Pairing since 23 Oct 2026 ([SealedChunks]); "RKA1", one sealed frame, is refused without being read. */
    private val PAIR = "RKA2".toByteArray(Charsets.US_ASCII)
    private val LIVE = "RKL1".toByteArray(Charsets.US_ASCII)
    /** A book given by the device that shows the code ([takeGift]); the two records' labels keep ask and offer apart. */
    private val GIVE = "RKT2".toByteArray(Charsets.US_ASCII)
    private val GIVE_ASK = "RKT2|ask".toByteArray(Charsets.US_ASCII)
    private val GIVE_OFFER = "RKT2|offer".toByteArray(Charsets.US_ASCII)
    /** A give request's one record, at most: who asks, nothing more. */
    private const val ASK_MAX = 1024
    private const val NONCE = 12
    private const val TAG_BITS = 128

    /**
     * What a live QR says: where to send the book, the code's secret, the receiving device's name, and whether
     * it is a phone (23 Oct 2026: a phone may take a book too; it serves no WiFi rounds after, so the two meet
     * through the relay, and the sender learns the phone's yes from there).
     */
    data class Invite(
        val hosts: List<String>, val port: Int, val secret: String, val computer: String = "", val phone: Boolean = false,
        /**
         * A "give" code (23 Oct 2026): the device showing it gives its book to the one that scans it ([takeGift]),
         * instead of taking that device's. Shown by the computer, which cannot scan a phone's code.
         */
        val give: Boolean = false
    )

    fun inviteText(i: Invite): String =
        PREFIX + "h=" + i.hosts.joinToString(",") + "&p=" + i.port + "&k=" + i.secret + "&n=" + URLEncoder.encode(i.computer, "UTF-8") +
            (if (i.phone) "&t=phone" else "") + (if (i.give) "&t=give" else "")

    fun parseInvite(text: String?): Invite? {
        val t = text?.trim() ?: return null
        if (!t.startsWith(PREFIX)) return null
        // Same shape as the one-off code, under its own prefix: one parser, one set of checks.
        val p = WifiSync.parsePairing(WifiSync.PREFIX + t.removePrefix(PREFIX)) ?: return null
        val parts = t.removePrefix(PREFIX).split('&')
        val phone = parts.any { it == "t=phone" }
        val give = parts.any { it == "t=give" }
        // A code cannot both take a book and give one: such a code was not made by this app.
        if (phone && give) return null
        return Invite(p.hosts, p.port, p.secret, p.computer, phone, give)
    }

    // ------------------------------------------------------------ sealing

    /**
     * Which way a sealed message goes (22 Oct 2026, the live-sync review).
     * Every road seals with its own key, derived from the book's key by HKDF
     * (RFC 5869, SHA-256), and names itself in the authenticated data: a
     * phone's request played back to it as the computer's reply, or a relay
     * parcel pushed down the WiFi, does not open. The book's key itself is
     * never used as a cipher key; the relay pass and the seek tag are HMACs
     * of it with their own labels, which keeps them apart the same way.
     */
    enum class Road(val label: String) {
        /** The phone's request, over the shop's WiFi. */
        REQUEST("wifi-request"),
        /** The computer's answer to it. */
        REPLY("wifi-reply"),
        /** A parcel left at a relay for the book's other devices. */
        RELAY("relay")
    }

    private const val SEAL_V = "RKL2"
    private val HKDF_SALT = "rk-live-keys-v2".toByteArray(Charsets.US_ASCII)
    private val subkeys = ConcurrentHashMap<String, SecretKeySpec>()

    private fun bookKeyBytes(hex: String): ByteArray {
        require(hex.length == 64) { "a book key is 32 bytes" }
        return ByteArray(32) { i -> hex.substring(i * 2, i * 2 + 2).toInt(16).toByte() }
    }

    /** HKDF-SHA256: extract with [HKDF_SALT], expand one 32-byte block with [info]. */
    fun hkdf(ikm: ByteArray, info: ByteArray, salt: ByteArray = HKDF_SALT): ByteArray {
        val extract = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(salt, "HmacSHA256")) }
        val prk = extract.doFinal(ikm)
        val expand = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(prk, "HmacSHA256")) }
        expand.update(info)
        expand.update(1.toByte())
        return expand.doFinal()
    }

    /** The road's own AES key for this book, derived once and kept (a few books, three roads). */
    private fun keyOf(hex: String, road: Road): SecretKeySpec =
        subkeys.getOrPut("$road:$hex") { SecretKeySpec(hkdf(bookKeyBytes(hex), "$SEAL_V:${road.label}".toByteArray(Charsets.US_ASCII)), "AES") }

    private fun aad(road: Road): ByteArray = "$SEAL_V|${road.label}".toByteArray(Charsets.US_ASCII)

    private fun deflate(b: ByteArray): ByteArray {
        val d = Deflater(Deflater.BEST_SPEED)
        d.setInput(b); d.finish()
        val out = ByteArrayOutputStream(maxOf(64, b.size / 3))
        val buf = ByteArray(1 shl 14)
        while (!d.finished()) { val n = d.deflate(buf); out.write(buf, 0, n) }
        d.end()
        return out.toByteArray()
    }

    private fun inflate(b: ByteArray, limit: Int = 4 * MAX_ROUND_BYTES): ByteArray {
        val i = Inflater()
        i.setInput(b)
        val out = ByteArrayOutputStream(b.size * 3)
        val buf = ByteArray(1 shl 14)
        while (!i.finished()) {
            val n = i.inflate(buf)
            if (n == 0 && (i.needsInput() || i.needsDictionary())) break
            out.write(buf, 0, n)
            if (out.size() > limit) { i.end(); throw IOException("too big") }
        }
        i.end()
        return out.toByteArray()
    }

    /** [plain] deflated and sealed with the book's key for [road]. */
    fun seal(keyHex: String, plain: ByteArray, road: Road): ByteArray {
        val nonce = ByteArray(NONCE).also { SecureRandom().nextBytes(it) }
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, keyOf(keyHex, road), GCMParameterSpec(TAG_BITS, nonce))
        c.updateAAD(aad(road))
        return nonce + c.doFinal(deflate(plain))
    }

    /** This build's wire version: "RKL2" ([SEAL_V]). The envelope's own format has no version byte; a newer one may carry [MARK]. */
    const val WIRE_VERSION = 2
    /** The plaintext mark a future wire version may put in front of its envelope: "RKW" and one version byte (BC-272). */
    private val MARK = "RKW".toByteArray(Charsets.US_ASCII)

    /**
     * The wire version a sealed envelope says it is, when it is NEWER than [WIRE_VERSION] (the mark "RKW" and a version byte
     * above this build's); null otherwise. Asked only AFTER [open] failed: today's envelope starts with a random nonce, so
     * a mark can never take an envelope that opens, and a wrong key or a damaged envelope with no mark stays "not mine".
     * Nothing emits the mark yet: this build can only RECEIVE the word, so that a newer build may one day set it and an
     * older one then says "update this device" instead of "wrong key".
     */
    fun newerWire(sealed: ByteArray): Int? {
        if (sealed.size < MARK.size + 1) return null
        for (i in MARK.indices) if (sealed[i] != MARK[i]) return null
        val v = sealed[MARK.size].toInt() and 0xFF
        return if (v > WIRE_VERSION) v else null
    }

    /** What [sealed] says, or null when it was not sealed with this book's key for [road], or was changed on the way. */
    fun open(keyHex: String, sealed: ByteArray, road: Road): ByteArray? {
        if (sealed.size < NONCE + TAG_BITS / 8) return null
        return runCatching {
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.DECRYPT_MODE, keyOf(keyHex, road), GCMParameterSpec(TAG_BITS, sealed, 0, NONCE))
            c.updateAAD(aad(road))
            inflate(c.doFinal(sealed, NONCE, sealed.size - NONCE))
        }.getOrNull()
    }

    // ------------------------------------------------------------ pairing

    /** This book's sync identity and its whole book, from the phone. [seq] is the phone's log line the book was taken at. */
    class Offer(
        val book: String, val key: String, val device: String, val name: String, val seq: Long, val backup: ByteArray,
        /** The letter the joining device takes in document numbers ([NumberMark]); null from an older phone. */
        val mark: String? = null,
        /** This pairing's own id: every round names it, so only the computer that said yes to it answers. */
        val pair: String? = null,
        /** On the computer: the code the phone shows for this pairing ([pairCode]), set as the offer is read. */
        val code: String? = null,
        /** The sender's other devices, as far as the copy holds of each ([LiveCrew.offerPeers]); null from an older phone. */
        val peers: JSONObject? = null,
        /**
         * Every letter the sender knows is taken in the book's numbers, its own and the one it gives here included
         * ([LiveSync.knownMarks], 23 Oct 2026): the joiner never hands one of them to a device it pairs in turn.
         */
        val marks: List<String>? = null,
        /** On the receiving side: the book as it arrived, on the disk ([serve]); [backup] is then empty. */
        val file: java.io.File? = null,
        /**
         * The database schema the sender runs, as its offer says (24 Nov 2026); null from a build that did not say. Two
         * devices on another schema cannot sync ([LiveSync.skewOf]), so such a pairing is refused at the door, before a book is
         * replaced for a sync that could never run.
         */
        val schema: Int? = null
    ) {
        fun withCode(c: String?) = Offer(book, key, device, name, seq, backup, mark, pair, c, peers, marks, file, schema)
        fun withFile(f: java.io.File?) = Offer(book, key, device, name, seq, backup, mark, pair, code, peers, marks, f, schema)
        /** False for an offer that says it comes from another schema than this build's. */
        val sameSchema: Boolean get() = schema == null || schema == KHATA_DB_VERSION
    }

    /**
     * Four digits both screens show for one pairing (22 Oct 2026, the review:
     * a pairing had no code to compare, so a book sent by whoever else had
     * photographed the computer's QR looked like the owner's own). Made from
     * the code's secret and the pairing's id, which only the phone that sent
     * it and this computer hold.
     */
    fun pairCode(secret: String, pair: String): String {
        val d = java.security.MessageDigest.getInstance("SHA-256").digest(("rk-pair-code:" + secret + ":" + pair).toByteArray(Charsets.UTF_8))
        val n = (((d[0].toInt() and 0xff) shl 16) or ((d[1].toInt() and 0xff) shl 8) or (d[2].toInt() and 0xff)) % 10000
        return n.toString().padStart(4, '0')
    }

    fun encodeOffer(o: Offer): ByteArray = offerHead(o) + o.backup

    /** What comes before the book in an offer: its identity as one line of JSON, and the line's end. */
    fun offerHead(o: Offer): ByteArray {
        val head = JSONObject().apply {
            put("book", o.book); put("key", o.key); put("dev", o.device); put("name", o.name); put("seq", o.seq)
            put("schema", KHATA_DB_VERSION)
            if (o.mark != null) put("mark", o.mark)
            if (o.pair != null) put("pair", o.pair)
            if (o.peers != null && o.peers.length() > 0) put("peers", o.peers)
            if (!o.marks.isNullOrEmpty()) put("marks", org.json.JSONArray(o.marks))
        }.toString().toByteArray(Charsets.UTF_8)
        return head + byteArrayOf('\n'.code.toByte())
    }

    fun decodeOffer(bytes: ByteArray): Offer? = runCatching {
        val nl = bytes.indexOf('\n'.code.toByte())
        require(nl > 0)
        decodeHead(bytes.copyOfRange(0, nl))!!.let { h ->
            Offer(h.book, h.key, h.device, h.name, h.seq, bytes.copyOfRange(nl + 1, bytes.size), h.mark, h.pair, null, h.peers, h.marks, null, h.schema)
        }
    }.getOrNull()

    /** An offer's identity ([offerHead]) without its book, or null when it is not one. */
    fun decodeHead(bytes: ByteArray): Offer? = runCatching {
        val o = JSONObject(String(bytes, Charsets.UTF_8).trim())
        val key = o.getString("key")
        require(key.length == 64 && key.all { it in '0'..'9' || it in 'a'..'f' })
        val marks = o.optJSONArray("marks")?.let { a -> (0 until minOf(a.length(), 256)).map { a.optString(it) }.filter { LiveSync.validMark(it) } }
        Offer(
            o.getString("book"), key, o.getString("dev"), o.optString("name"), o.getLong("seq"), ByteArray(0),
            o.optString("mark").takeIf { LiveSync.validMark(it) },
            o.optString("pair").takeIf { it.length in 8..64 && it.all { c -> c in '0'..'9' || c in 'a'..'f' } },
            null,
            o.optJSONObject("peers"),
            marks,
            null,
            if (o.has("schema")) o.optInt("schema", -1) else null
        )
    }.getOrNull()

    /** How a pairing went from the phone's side. */
    sealed interface Sent {
        /** [code]: the pairing's code, for the owner to see on both screens ([pairCode]); null without a pair id. */
        data class Taken(val host: String, val code: String? = null) : Sent
        object Refused : Sent
        /** The other device runs another version of the app: [why] is its own number ("schema 48"), as [LiveWhy.skewText] reads it. */
        data class OtherVersion(val why: String) : Sent
        object Unreachable : Sent
    }

    /**
     * Phone side: the offer with the book read from [backup] as it goes out
     * ([SealedChunks]), never held whole (22 Oct 2026, the review); the
     * computer reads it as "RKA2" ([PAIR]). [offer]'s own backup bytes are
     * not sent. Blocking.
     */
    fun sendOfferFile(invite: Invite, offer: Offer, backup: java.io.File, connectMs: Int = 3000, readMs: Int = 120_000): Sent {
        val head = offerHead(offer)
        for (host in invite.hosts) {
            val socket = LanRoad.socket(host)
            try { socket.connect(InetSocketAddress(host, invite.port), connectMs) } catch (e: IOException) { runCatching { socket.close() }; continue }
            socket.use { s ->
                s.soTimeout = readMs
                val out = DataOutputStream(s.getOutputStream().buffered(1 shl 16))
                val input = s.getInputStream()
                // The refuser speaks before the book is through, and reads no more of it: its word is looked for as the book
                // goes out. A book over 64 KB was written on into a closed connection, and the owner read "backup failed"
                // instead of "refused" (24 Dec 2026, BC-3490).
                try {
                    out.write(PAIR)
                    backup.inputStream().buffered(1 shl 16).use { body ->
                        SealedChunks.write(out, WifiSync.chunkKey(invite.secret), PAIR, head, Until(body) { input.available() > 0 }) { }
                    }
                } catch (e: Answered) {
                } catch (e: IOException) {
                    // Closed on this side of the answer: what it said may still be there to read.
                }
                val answer = try { input.read() } catch (e: IOException) { -1 }
                return when (answer) {
                    OK -> Sent.Taken(host, offer.pair?.let { pairCode(invite.secret, it) })
                    OTHER_VERSION -> Sent.OtherVersion(try { "schema " + DataInputStream(input).readInt() } catch (e: IOException) { WIRE_OTHER })
                    BAD -> Sent.Refused
                    // The connection broke with nothing said.
                    else -> Sent.Unreachable
                }
            }
        }
        return Sent.Unreachable
    }

    /** [answered] says the other side has spoken: the rest of the body is not sent. */
    private class Answered : IOException("answered")
    private class Until(from: java.io.InputStream, private val answered: () -> Boolean) : java.io.FilterInputStream(from) {
        override fun read(b: ByteArray, off: Int, len: Int): Int { if (answered()) throw Answered(); return super.read(b, off, len) }
    }

    // ------------------------------------------------------------ a book given

    /** A give code's request, opened with its [secret]: the asking device's [name] and the address it came from. */
    class Ask(val secret: String, val name: String, val host: String)

    /**
     * What the device showing the give code hands over for one [Ask]: the offer's identity (as a phone sender's,
     * [offerHead]) and the book on the disk. [done] is told whether the joiner said it kept the book; it is told
     * exactly once, whatever happened on the way (the connection failed: false), and owns [file] from then on.
     */
    class Gift(val offer: Offer, val file: java.io.File, val done: (Boolean) -> Unit)

    /** How taking a given book went, on the joiner's side. */
    sealed interface Given {
        /** The book, on the disk ([Offer.file]), with the pairing's code ([Offer.code]); [host] answered. */
        data class Got(val offer: Offer, val host: String) : Given
        /** The device answered but gave nothing (another code, a code already used, the book could not be made). */
        object Refused : Given
        /** The device runs another version of the app: [why] is its number, as [LiveWhy.skewText] reads it. */
        data class OtherVersion(val why: String) : Given
        object Unreachable : Given
    }

    /**
     * Joiner side of a give code: asks the device at [invite] for its book, which is written to [file] a record at
     * a time ([SealedChunks]) — never held whole. [accept] is shown the offer (its book in [file]) and says whether
     * it was read and kept here; the device is told so. Anything but [Given.Got] leaves nothing in [file]. Blocking.
     */
    fun takeGift(
        invite: Invite, name: String, file: java.io.File, accept: (Offer) -> Boolean,
        connectMs: Int = 3000, readMs: Int = 120_000
    ): Given {
        val key = WifiSync.chunkKey(invite.secret)
        val ask = JSONObject().put("want", "book").put("name", name.take(60)).toString().toByteArray(Charsets.UTF_8)
        for (host in invite.hosts) {
            val socket = LanRoad.socket(host)
            try { socket.connect(InetSocketAddress(host, invite.port), connectMs) } catch (e: IOException) { runCatching { socket.close() }; continue }
            var kept = false
            try {
                socket.use { s ->
                    s.soTimeout = readMs
                    val out = DataOutputStream(s.getOutputStream().buffered())
                    out.write(GIVE)
                    SealedChunks.write(out, key, GIVE_ASK, ask, null)
                    val input = DataInputStream(s.getInputStream().buffered(1 shl 16))
                    if (input.read() != OK) return Given.Refused
                    val r = SealedChunks.Reader(input, key, GIVE_OFFER)
                    // The offer's identity first, then the book onto the disk; a pairing without its id cannot be answered.
                    val head = r.next(SealedChunks.MAX_HEAD)?.let { b -> decodeHead(b) }
                    val pair = head?.pair
                    if (head == null || pair == null || r.done) return Given.Refused
                    // A device on another schema cannot sync with this one: its book is not taken (the giver is told BAD).
                    if (!head.sameSchema) { out.write(BAD); out.flush(); return Given.OtherVersion("schema ${head.schema}") }
                    if (!r.readTo(file, MAX_BYTES.toLong())) return Given.Refused
                    val offer = head.withFile(file).withCode(pairCode(invite.secret, pair))
                    kept = try { accept(offer) } catch (e: Exception) { false }
                    out.write(if (kept) OK else BAD); out.flush()
                    return if (kept) Given.Got(offer, host) else Given.Refused
                }
            } catch (e: IOException) {
                return Given.Refused
            } finally {
                if (!kept) file.delete()
            }
        }
        return Given.Unreachable
    }

    // ------------------------------------------------------------- rounds

    /** How a round went from the phone's side. */
    sealed interface Answer {
        data class Got(val reply: JSONObject, val host: String) : Answer
        /** The computer answered but does not hold this book (not confirmed yet, or another book). */
        object NotHere : Answer
        object Unreachable : Answer
    }

    /** Phone side: [request] to the computer, first of [hosts] that answers; its reply. Blocking. */
    fun round(hosts: List<String>, port: Int, keyHex: String, request: JSONObject, connectMs: Int = 1500, readMs: Int = 60_000): Answer {
        val sealed = seal(keyHex, request.toString().toByteArray(Charsets.UTF_8), Road.REQUEST)
        for (host in hosts) {
            val socket = LanRoad.socket(host)
            try { socket.connect(InetSocketAddress(host, port), connectMs) } catch (e: IOException) { runCatching { socket.close() }; continue }
            socket.use { s ->
                s.soTimeout = readMs
                val out = DataOutputStream(s.getOutputStream().buffered())
                out.write(LIVE); out.writeInt(sealed.size); out.write(sealed); out.flush()
                val input = DataInputStream(s.getInputStream().buffered())
                // The first byte of a length is 0 or 1 (a round is at most 16 MiB); the computer's one-byte [BAD] is what a
                // wire it does not speak is answered with (an unknown frame name): said, not read as "not keeping this book".
                val first = try { input.read() } catch (e: IOException) { return Answer.NotHere }
                if (first == BAD) return Answer.Got(JSONObject().put("refused", WIRE_OTHER), host)
                if (first < 0) return Answer.NotHere
                val n = try {
                    val rest = ByteArray(3)
                    input.readFully(rest)
                    (first shl 24) or ((rest[0].toInt() and 0xFF) shl 16) or ((rest[1].toInt() and 0xFF) shl 8) or (rest[2].toInt() and 0xFF)
                } catch (e: IOException) { return Answer.NotHere }
                if (n <= 0 || n > MAX_ROUND_BYTES) return Answer.NotHere
                val bytes = try { readUpTo(input, n) } catch (e: IOException) { return Answer.NotHere }
                val plain = open(keyHex, bytes, Road.REPLY)
                    ?: return if (newerWire(bytes) != null) Answer.Got(JSONObject().put("refused", WIRE_NEWER), host) else Answer.NotHere
                return runCatching { Answer.Got(JSONObject(String(plain, Charsets.UTF_8)), host) }.getOrElse { Answer.NotHere }
            }
        }
        return Answer.Unreachable
    }

    /**
     * Computer side: answers on [server] until [stop]. A pairing frame is
     * opened with [pairSecret] (null when no code is on the screen) and given
     * to [onOffer], which says whether it was taken. A round is opened with
     * [bookKey] (null while this computer does not sync a book) and answered
     * with [onRound]'s reply. Blocking; run it on its own thread.
     *
     * Each connection is served on its own short-lived thread, a few at once
     * (22 Oct 2026, the review: one connection that said nothing held the
     * only thread for a minute, and with it every phone's sync); a
     * connection must say what it is within a few seconds, and a pairing is
     * only read while a code is on the screen.
     *
     * A pairing's book is written to a file in [spool] (the system's temporary
     * folder when null) as it arrives, after its identity opened with the
     * code's secret ([SealedChunks]); [onOffer] gets it as [Offer.file] and
     * owns the file when it says yes — otherwise the file is deleted here.
     */
    fun serve(
        server: ServerSocket,
        stop: () -> Boolean,
        pairSecret: () -> String?,
        onOffer: (Offer) -> Boolean,
        bookKey: () -> String?,
        spool: java.io.File? = null,
        /** The give code's secret on the screen ([takeGift]); null while none is shown. */
        giveSecret: () -> String? = { null },
        /** The book for one give request that opened with [giveSecret]; null to refuse it. */
        onGive: (Ask) -> Gift? = { null },
        onRound: (JSONObject) -> JSONObject?
    ) {
        server.soTimeout = 1000
        val busy = java.util.concurrent.atomic.AtomicInteger(0)
        while (!stop()) {
            val s = try { server.accept() } catch (e: SocketTimeoutException) { continue } catch (e: IOException) { return }
            if (busy.incrementAndGet() > AT_ONCE) { busy.decrementAndGet(); runCatching { s.close() }; continue }
            val worker = Thread({
                try { serveOne(s, pairSecret, onOffer, bookKey, spool, giveSecret, onGive, onRound) } finally { busy.decrementAndGet() }
            }, "live-conn")
            worker.isDaemon = true
            worker.start()
        }
    }

    private fun serveOne(
        socket: Socket,
        pairSecret: () -> String?,
        onOffer: (Offer) -> Boolean,
        bookKey: () -> String?,
        spool: java.io.File?,
        giveSecret: () -> String?,
        onGive: (Ask) -> Gift?,
        onRound: (JSONObject) -> JSONObject?
    ) = socket.use {
        try {
            it.soTimeout = HELLO_MS
            val input = DataInputStream(it.getInputStream().buffered(1 shl 16))
            val out = DataOutputStream(it.getOutputStream().buffered())
            val magic = ByteArray(4)
            input.readFully(magic)
            when {
                magic.contentEquals(PAIR) -> {
                    val secret = pairSecret()
                    if (secret == null) { refuse(it, out); return@use }
                    // The identity first, at most a small record, opened with the code's secret: a stranger gets no further.
                    val r = SealedChunks.Reader(input, WifiSync.chunkKey(secret), PAIR)
                    val head = r.next(SealedChunks.MAX_HEAD)?.let { b -> decodeHead(b) }
                    if (head == null) { refuse(it, out); return@use }
                    // A phone on another schema cannot sync with this book however it is paired (LiveSync.skewOf): refused
                    // here, before its book is read or the owner is asked to replace anything.
                    if (!head.sameSchema) { refuse(it, out, version = true); return@use }
                    // The sender holds the code's secret: its book is read now, a record at a time, onto the disk.
                    it.soTimeout = 60_000
                    val f = java.io.File.createTempFile("rk-pair-", ".part", spool?.apply { mkdirs() })
                    var taken = false
                    try {
                        if (r.readTo(f, MAX_BYTES.toLong())) {
                            val offer = head.withFile(f).withCode(head.pair?.let { p -> pairCode(secret, p) })
                            taken = try { onOffer(offer) } catch (e: Exception) { LiveTrouble.note("pairing offer", e); false }
                        }
                    } finally {
                        if (!taken) f.delete()
                    }
                    out.write(if (taken) OK else BAD); out.flush()
                }
                magic.contentEquals(GIVE) -> {
                    val secret = giveSecret()
                    if (secret == null) { refuse(it, out); return@use }
                    val key = WifiSync.chunkKey(secret)
                    // One small record, opened with the code's secret, before anything is made: a stranger gets BAD.
                    val r = SealedChunks.Reader(input, key, GIVE_ASK)
                    val ask = r.next(ASK_MAX)?.takeIf { r.done }
                        ?.let { b -> runCatching { JSONObject(String(b, Charsets.UTF_8)) }.getOrNull() }
                        ?.takeIf { o -> o.optString("want") == "book" }
                    if (ask == null) { refuse(it, out); return@use }
                    val asker = Ask(secret, ask.optString("name").take(60), it.inetAddress?.hostAddress.orEmpty())
                    val gift = try { onGive(asker) } catch (e: Exception) { LiveTrouble.note("giving the book", e); null }
                    if (gift == null) { refuse(it, out); return@use }
                    var kept = false
                    try {
                        it.soTimeout = 120_000
                        out.write(OK)
                        gift.file.inputStream().buffered(1 shl 16).use { body -> SealedChunks.write(out, key, GIVE_OFFER, offerHead(gift.offer), body) }
                        // The joiner's word once it has read the book: kept, or not.
                        kept = input.read() == OK
                    } finally {
                        try { gift.done(kept) } catch (e: Exception) { LiveTrouble.note("giving the book", e) }
                    }
                }
                magic.contentEquals(LIVE) -> {
                    val n = input.readInt()
                    // L6 (8 Nov 2026): the length is judged before the book's key is unsealed or read, so a
                    // junk packet costs a number compare, not a database read.
                    if (n <= 0 || n > MAX_ROUND_BYTES) { out.writeInt(0); out.flush(); return@use }
                    val key = bookKey()
                    if (key == null) { out.writeInt(0); out.flush(); return@use }
                    it.soTimeout = 60_000
                    // L53: one deadline for the whole body, so four connections dripping a byte a second
                    // cannot hold the live port for ever.
                    val sealed = readUpTo(input, n, System.currentTimeMillis() + ROUND_BODY_MS)
                    val request = open(key, sealed, Road.REQUEST)?.let { b -> runCatching { JSONObject(String(b, Charsets.UTF_8)) }.getOrNull() }
                    // A request from a newer wire cannot be opened: say, in this wire's own words, that this computer is the older one.
                    val tooNew = request == null && newerWire(sealed) != null
                    // A round the book could not answer (a database error) is written down, not only dropped (23 Oct 2026).
                    val reply = if (tooNew) JSONObject().put("refused", WIRE_OLDER) else request?.let { r ->
                        try { onRound(r) } catch (e: Exception) { LiveTrouble.note("wifi round", e); null }
                    }
                    if (reply == null) out.writeInt(0)
                    else { val b = seal(key, reply.toString().toByteArray(Charsets.UTF_8), Road.REPLY); out.writeInt(b.size); out.write(b) }
                    out.flush()
                }
                // "RKA1" (a phone of before 23 Oct 2026) and anything else: refused, nothing more read.
                else -> { refuse(it, out); return@use }
            }
            // The phone closes first, so the wait that follows a closed connection (TIME_WAIT, four
            // minutes on Windows) is the phone's, not the computer's: a restarted computer then finds
            // its port free (22 Oct 2026). A phone that never closes is let go after three seconds.
            it.soTimeout = 3000
            try { while (it.getInputStream().read() >= 0) { /* nothing more is expected */ } } catch (e: IOException) {}
        } catch (e: IOException) {
            // A connection that stalled or closed: the network's ordinary trouble, not written down.
        } catch (e: Exception) {
            LiveTrouble.note("wifi connection", e)
            Unit
        }
    }

    /**
     * [BAD], then a moment for the other side to read it and close first: a little of what it still sends is read
     * and dropped (closing with bytes unread resets the connection, and the answer could be lost with it).
     */
    private fun refuse(s: Socket, out: DataOutputStream, version: Boolean = false) {
        if (version) { out.write(OTHER_VERSION); out.writeInt(KHATA_DB_VERSION) } else out.write(BAD)
        out.flush()
        try {
            s.soTimeout = 1000
            val input = s.getInputStream()
            val buf = ByteArray(4096)
            // A phone from before writes its whole book without looking: enough of it is read for the word to reach it.
            var left = 4 * 1024 * 1024
            val until = System.currentTimeMillis() + 3000
            while (left > 0 && System.currentTimeMillis() < until) {
                val n = input.read(buf, 0, minOf(buf.size, left))
                if (n < 0) break
                left -= n
            }
        } catch (e: IOException) {}
    }

    // ------------------------------------------------- finding the computer again

    private val SEEK = "RKS2".toByteArray(Charsets.US_ASCII)
    private val HERE = "RKH2".toByteArray(Charsets.US_ASCII)
    private const val NONCE_SEEK = 16
    private const val TAG = 16

    /**
     * The computer's answer to a phone's call: proof it holds the book's key,
     * made over the phone's fresh nonce and the port it serves rounds on
     * (22 Oct 2026, the review: the call used to carry a fixed tag made from
     * the key, which anyone on the WiFi could copy and answer with, sending
     * the phone's rounds to a stranger; and the port was never said, so a
     * computer on another port was never found again).
     */
    fun hereTag(keyHex: String, nonce: ByteArray, port: Int): ByteArray {
        val key = ByteArray(32) { i -> keyHex.substring(i * 2, i * 2 + 2).toInt(16).toByte() }
        val mac = javax.crypto.Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(key, "HmacSHA256")) }
        mac.update("rk-here2".toByteArray(Charsets.US_ASCII))
        mac.update(nonce)
        mac.update(byteArrayOf((port shr 8).toByte(), port.toByte()))
        return mac.doFinal().copyOf(TAG)
    }

    /** Every address a call to the whole WiFi can go to: the general one and each network's own. */
    fun broadcastTargets(): List<java.net.InetAddress> {
        val out = ArrayList<java.net.InetAddress>()
        runCatching {
            java.net.NetworkInterface.getNetworkInterfaces().toList()
                .filter { it.isUp && !it.isLoopback }
                .flatMap { it.interfaceAddresses }
                .mapNotNull { it.broadcast }
                .forEach { out += it }
        }
        runCatching { out += java.net.InetAddress.getByName("255.255.255.255") }
        return out.distinct()
    }

    /** Where the phone found its computer: its address and the port it serves rounds on. */
    data class Found(val host: String, val port: Int)

    /** Phone side: the computer of this book on this WiFi, or null when none answered. Blocking. */
    fun seek(keyHex: String, port: Int = PORT, targets: List<java.net.InetAddress> = broadcastTargets(), waitMs: Int = 1500): Found? {
        val nonce = ByteArray(NONCE_SEEK).also { SecureRandom().nextBytes(it) }
        val call = SEEK + nonce
        return runCatching {
            LanRoad.datagram().use { s ->
                s.broadcast = true
                for (t in targets) runCatching { s.send(java.net.DatagramPacket(call, call.size, t, port)) }
                val until = System.currentTimeMillis() + waitMs
                val buf = ByteArray(64)
                var found: Found? = null
                while (found == null) {
                    val left = (until - System.currentTimeMillis()).toInt()
                    if (left <= 0) break
                    s.soTimeout = left
                    val p = java.net.DatagramPacket(buf, buf.size)
                    try { s.receive(p) } catch (e: SocketTimeoutException) { break }
                    if (p.length != HERE.size + 2 + TAG || !buf.copyOfRange(0, HERE.size).contentEquals(HERE)) continue
                    val served = ((buf[HERE.size].toInt() and 0xFF) shl 8) or (buf[HERE.size + 1].toInt() and 0xFF)
                    val proof = buf.copyOfRange(HERE.size + 2, HERE.size + 2 + TAG)
                    if (served in 1..65535 && java.security.MessageDigest.isEqual(proof, hereTag(keyHex, nonce, served))) {
                        found = Found(p.address.hostAddress, served)
                    }
                }
                found
            }
        }.getOrNull()
    }

    /**
     * Computer side: answers phones' calls with proof of this book's key
     * ([bookKey]) and the port rounds are served on ([servedPort]), until
     * [stop]. Blocking.
     */
    fun answerSeeks(socket: java.net.DatagramSocket, stop: () -> Boolean, bookKey: () -> String?, servedPort: () -> Int = { PORT }) {
        socket.soTimeout = 1000
        val buf = ByteArray(64)
        while (!stop()) {
            val p = java.net.DatagramPacket(buf, buf.size)
            try { socket.receive(p) } catch (e: SocketTimeoutException) { continue } catch (e: IOException) { return }
            if (p.length != SEEK.size + NONCE_SEEK || !buf.copyOfRange(0, SEEK.size).contentEquals(SEEK)) continue
            // Only a caller on a local network gets an answer: an address from the internet learns nothing about this
            // computer (8 Nov review m30).
            if (!isLocalCaller(p.address)) continue
            val key = bookKey() ?: continue
            val nonce = buf.copyOfRange(SEEK.size, SEEK.size + NONCE_SEEK)
            val port = servedPort()
            val reply = HERE + byteArrayOf((port shr 8).toByte(), port.toByte()) + hereTag(key, nonce, port)
            runCatching { socket.send(java.net.DatagramPacket(reply, reply.size, p.socketAddress)) }
        }
    }

    /** A private, link-local or loopback address (IPv6 unique-local fc00::/7 too). */
    internal fun isLocalCaller(a: java.net.InetAddress?): Boolean {
        if (a == null) return false
        if (a.isSiteLocalAddress || a.isLinkLocalAddress || a.isLoopbackAddress) return true
        val raw = a.address
        return raw.size == 16 && (raw[0].toInt() and 0xFE) == 0xFC
    }

    /** [n] bytes read as they arrive, never reserved up front (a stranger could announce the largest size). */
    internal const val ROUND_BODY_MS = 90_000L

    private fun readUpTo(input: DataInputStream, n: Int, deadline: Long = Long.MAX_VALUE): ByteArray {
        val out = ByteArrayOutputStream(minOf(n, 1 shl 16))
        val chunk = ByteArray(1 shl 16)
        var left = n
        while (left > 0) {
            if (System.currentTimeMillis() > deadline) throw java.net.SocketTimeoutException("round body too slow")
            val got = input.read(chunk, 0, minOf(chunk.size, left))
            if (got < 0) throw EOFException()
            out.write(chunk, 0, got)
            left -= got
        }
        return out.toByteArray()
    }
}
