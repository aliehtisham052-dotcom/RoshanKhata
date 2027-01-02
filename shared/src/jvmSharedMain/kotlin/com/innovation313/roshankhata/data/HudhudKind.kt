package com.innovation313.roshankhata.data

/**
 * The STOP-ONLY kind gate (Marhala 3, 14 Dec 2026; docs/turnframe-state-contract.md section 1, docs/frontdoor-kind-spec.md). The
 * owner's measured complaint (BC-936): "danish ka matlab kya hai" opened Danish's account, "cash flow kya hota hai" read the drawer —
 * the name readers and the figure readers ran before anything had decided what KIND of sentence it was.
 *
 * Here one [KindDecision] is made per turn, ONCE, on the sentence the owner said ([Hudhud.understand], after the length guard and the
 * apology), before any reader opens a name. Hard rules only (no kind model ships yet):
 *  - a sentence of a non-data kind — MEANING ("X ka matlab kya hai", "X kise kehte hain", "what does X mean"), BUSINESS_KNOWLEDGE
 *    ("karobar mein barkat kaise hoti hai"), TALK ("khushi hui baat kar ke", "ye sab nasib ki baat hai"), OFF_BOOK ("iqbal ka shair
 *    sunao"), CAPABILITY ("tum kya kar sakte ho", "kya tum bill bana sakte ho") or ABOUT_SELF ("tumhara naam kya hai") — is read with
 *    an EMPTY book (the [grant]: no customer, product or staff is handed to any reader) and its reading is then [admit]ted against the
 *    kind's capabilities: a reading that would still read the ledger (the drawer, a figure) is replaced by the kind's fallback;
 *  - a sentence with a hard proof of data (a book name linked by ka/ki/ke/ko/se to a ledger word: "danish ka khata"; a book name and
 *    a figure: "barkat ko 500 diye"; a polite request whose task names one: "kya tum danish ka khata dekh sakte ho") is a data kind;
 *  - both at once is ABSTAIN ([Reason.A_MIXED]): asked back ("hisaab dekhna hai, mashwara chahiye, ya baat?"), each reading a tap;
 *  - anything else runs today's verified path unchanged ([Reason.P_EXISTING_PATH]).
 *
 * Stop-only (contract 1.8): the gate never changes a data reading, never makes an id, amount, side, span, SQL or write. Its only
 * outputs of its own are a template, the abilities list, "not understood" and a question back. It fails closed: an exception in the
 * decision is ABSTAIN ([Reason.A_GATE_ERROR]), never the ungated reading.
 */
object HudhudKind {

    /** The owner's nine kinds and the three of the contract (MEANING, BUSINESS_KNOWLEDGE, CAPABILITY). */
    enum class Kind { LOOKUP, PARTY_DETAIL, ADVICE, ENTRY, APP_HELP, ABOUT_SELF, TALK, OFF_BOOK, MEANING, BUSINESS_KNOWLEDGE, CAPABILITY, ABSTAIN }

    /** What a reading may use (contract 1.1). */
    enum class Cap {
        NAME_SEARCH, PRODUCT_SEARCH, LEDGER_READ, AMOUNT_READ, DRAFT, KNOWLEDGE_CARD, HELP_PAGE, CAPABILITY_TABLE, TEMPLATE,
        CALCULATOR, CLARIFY
    }

    /** Why the decision is what it is (contract 1.4). R_: a hard rule; P_: no rule fired; A_: an abstain. */
    enum class Reason {
        P_EXISTING_PATH, R_POLITE_REQUEST, R_DATA_PROOF_FACET, R_DATA_PROOF_ENTRY, R_MEANING_FRAME, R_KNOWLEDGE_FRAME,
        R_CAPABILITY_FRAME, R_TALK_ONLY, R_SMALL_TALK, R_DOING, R_COURTESY, R_OFF_BOOK_FRAME, R_ABOUT_SELF_FRAME, A_MIXED, A_GATE_ERROR, A_CAP_VIOLATION, A_TOO_LONG
    }

    /** The kinds whose readings may open a name, read the ledger or draft (contract 1.2, `DATA_KINDS`). */
    val DATA_KINDS: Set<Kind> = setOf(Kind.LOOKUP, Kind.PARTY_DETAIL, Kind.ADVICE, Kind.ENTRY)

    /** The kinds the gate blocks names and ledger reads for (owner's O1, 14 Dec 2026). */
    val BLOCKED_KINDS: Set<Kind> = setOf(
        Kind.MEANING, Kind.BUSINESS_KNOWLEDGE, Kind.CAPABILITY, Kind.TALK, Kind.ABOUT_SELF, Kind.OFF_BOOK, Kind.APP_HELP
    )

    /** The kinds whose blocked turn may offer the masked account as one chip (O2; contract 1.5 note a). */
    val OFFER_KINDS: Set<Kind> = setOf(Kind.MEANING, Kind.BUSINESS_KNOWLEDGE, Kind.TALK)

    /** The rules' version, carried in every decision. */
    const val MODEL_VERSION = "rules-1"

    /**
     * One turn's decision (contract 1.1). [kind] is null only for [Reason.P_EXISTING_PATH]: no rule decided, today's verified path
     * runs with every capability (no kind model ships; the contract's FC2 — ABSTAIN when the model is missing and no rule fired —
     * would block the whole verified path and waits for the model). [maskedNames]: words of the sentence that are a book name or a
     * product, kept from the readers on a blocked kind (the offer chip's count, O2).
     */
    data class KindDecision(
        val kind: Kind?,
        val confidence: Double,
        val margin: Double,
        val clauseCount: Int,
        val clauseKinds: List<Kind?>,
        val allowedCapabilities: Set<Cap>,
        val reasonCode: Reason,
        val modelVersion: String,
        val maskedNames: Int
    ) {
        /** Names, products and the ledger may be used: a data kind, or today's path. */
        val data: Boolean get() = kind == null || kind in DATA_KINDS
        /** Only a question back (contract: ABSTAIN is only ever CLARIFY). */
        val abstains: Boolean get() = kind == Kind.ABSTAIN
        /** A data kind proved by a hard rule (not today's path): the only thing that may override an abstain in the n-best loop. */
        val hardData: Boolean get() = kind != null && kind in DATA_KINDS && reasonCode.name.startsWith("R_")
    }

    /** The table of contract 1.5: what each kind may use. Never computed any other way. */
    fun allowed(kind: Kind): Set<Cap> = when (kind) {
        Kind.LOOKUP, Kind.PARTY_DETAIL, Kind.ADVICE -> setOf(Cap.NAME_SEARCH, Cap.PRODUCT_SEARCH, Cap.LEDGER_READ, Cap.CLARIFY)
        Kind.ENTRY -> setOf(Cap.NAME_SEARCH, Cap.PRODUCT_SEARCH, Cap.AMOUNT_READ, Cap.DRAFT, Cap.CLARIFY)
        Kind.APP_HELP -> setOf(Cap.HELP_PAGE, Cap.CLARIFY)
        Kind.CAPABILITY -> setOf(Cap.CAPABILITY_TABLE, Cap.HELP_PAGE)
        // MEANING also takes an app page that explains the word ("Snapshot kya hota hai"): a page holds no book data, so this adds
        // nothing the owner's O1 forbids (a deliberate widening of the contract's row, 14 Dec 2026).
        Kind.MEANING -> setOf(Cap.KNOWLEDGE_CARD, Cap.HELP_PAGE, Cap.CLARIFY)
        Kind.BUSINESS_KNOWLEDGE -> setOf(Cap.KNOWLEDGE_CARD, Cap.CLARIFY)
        Kind.ABOUT_SELF -> setOf(Cap.TEMPLATE)
        Kind.TALK -> setOf(Cap.TEMPLATE)
        Kind.OFF_BOOK -> setOf(Cap.TEMPLATE, Cap.CALCULATOR)
        Kind.ABSTAIN -> setOf(Cap.CLARIFY)
    }

    /** Every capability: today's path, and a data kind proved by a rule (stop-only: a data reading passes as it is, contract 1.8). */
    private val ALL_CAPS: Set<Cap> = Cap.values().toSet()

    private fun decision(kind: Kind?, reason: Reason, masked: Int = 0): KindDecision = KindDecision(
        kind = kind, confidence = 1.0, margin = 1.0, clauseCount = 1, clauseKinds = listOf(kind),
        allowedCapabilities = if (kind == null || kind in DATA_KINDS) ALL_CAPS else allowed(kind),
        reasonCode = reason, modelVersion = MODEL_VERSION, maskedNames = masked
    )

    /** The decision for a sentence past the length guard (FC8): it is read no further, as before. */
    fun tooLong(): KindDecision = decision(null, Reason.A_TOO_LONG)

    /** Talk and nothing else ([HudhudCourtesy]): no name is masked and none is offered. */
    fun courtesy(read: Hudhud.Ask? = null): KindDecision =
        when {
            read == Hudhud.Ask.Abilities -> decision(Kind.CAPABILITY, Reason.R_CAPABILITY_FRAME)
            (read as? Hudhud.Ask.Chat)?.talk == Hudhud.Talk.WHO_ARE_YOU -> decision(Kind.ABOUT_SELF, Reason.R_ABOUT_SELF_FRAME)
            else -> decision(Kind.TALK, Reason.R_COURTESY)
        }

    /** The decision when deciding failed (FC1): ABSTAIN, nothing read. */
    fun failed(): KindDecision = decision(Kind.ABSTAIN, Reason.A_GATE_ERROR)

    /**
     * The kind of [said] (after the apology is set aside) in a book of [names], [goods] and [staff]. Never throws: a failure is
     * [failed] (FC1, fail closed).
     */
    fun decide(said: String, names: List<Hudhud.Name>, goods: List<Hudhud.Name>, staff: List<Hudhud.Name>): KindDecision =
        try { decideOrThrow(said, names, goods, staff) } catch (e: Exception) { failed() }

    /** Tests only: a decision that throws inside, to prove the gate fails closed (FC1). */
    @Volatile internal var throwForTest: Boolean = false

    private fun decideOrThrow(said: String, names: List<Hudhud.Name>, goods: List<Hudhud.Name>, staff: List<Hudhud.Name>): KindDecision {
        if (throwForTest) throw IllegalStateException("gate test")
        val all = words(said)
        if (all.isEmpty()) return decision(null, Reason.P_EXISTING_PATH)
        val ws = all.filter { it !in FILLERS }.ifEmpty { all }
        // The book is looked at only when a frame needs it (ANR: most sentences meet no frame and cost nothing here).
        fun isBook(w: String) = Hudhud.bookWord(w, names) || Hudhud.bookWord(w, staff) || Hudhud.bookWord(w, goods)
        val digit = figureSaid(said, ws)
        val frame = nonDataFrame(ws, digit)
        if (frame != null) {
            // The strict small talk (22 Dec 2026): every word of it is the talk's own, so no name is masked and none is offered.
            if (frame.second in SMALL_TALK) return decision(frame.first, frame.second)
            val bookAt = ws.indices.filter { !Hudhud.auxRah(ws, it) && isBook(ws[it]) }
            // A non-data frame and a proof of data in one sentence: asked back, never one of them guessed (contract 1.4, FC5).
            if (dataProof(ws, bookAt, digit) != null) return decision(Kind.ABSTAIN, Reason.A_MIXED, bookAt.size)
            return decision(frame.first, frame.second, bookAt.size)
        }
        // A polite request: "kya tum danish ka khata dekh sakte ho" opens Danish (the head "kya" is the yes/no particle); a task to
        // make or write with no book entity or figure ("kya tum bill bana sakte ho") is the question of what he can do.
        polite(ws, digit, ::isBook)?.let { return decision(it.first, it.second) }
        return decision(null, Reason.P_EXISTING_PATH)
    }

    /**
     * Whether a hard rule proves [said] a question of the book (a book name linked to a ledger word, or a book name and a figure):
     * the only thing that lets a later guess of the recogniser replace a first guess that was blocked or asked back (contract 1.2
     * item 3). Looked at only then: it reads the book.
     */
    fun provesData(said: String, names: List<Hudhud.Name>, goods: List<Hudhud.Name>, staff: List<Hudhud.Name>): Boolean = try {
        val ws = words(VoiceEntry.withoutApology(said)).filter { it !in FILLERS }
        val bookAt = ws.indices.filter { !Hudhud.auxRah(ws, it) &&
            (Hudhud.bookWord(ws[it], names) || Hudhud.bookWord(ws[it], staff) || Hudhud.bookWord(ws[it], goods)) }
        val digit = figureSaid(said, ws)
        nonDataFrame(ws, digit) == null && dataProof(ws, bookAt, digit) != null
    } catch (e: Exception) {
        false
    }

    /**
     * Whether [said] says a figure (BC-944, 14 Dec 2026): digits, or a sum the amount reader ([VoiceEntry.parse], the one the entry is
     * drafted with) reads in number words — "paanch sau", "ek hazar". An entry said in words with a feeling or a "sunao" after it
     * ("Rafiq ne paanch sau diye khushi hui") was small talk, as only digits counted. A sum in words counts from a hundred up, with a
     * number word and its scale said together ("paanch sau", "sawa sau", "do lakh"): "ek baat", "bata do", "do din" are grammar as
     * often as a sum (the reader reads them as 1, 2), and a bare scale is an idiom as often as a thousand ("hazaar shukriya", "hazaar
     * baatein"). A question about money gives the reader no amount, so it is no figure here either. The reader runs only when two
     * number words stand together (ANR: most sentences have none).
     */
    private fun figureSaid(said: String, ws: List<String>): Boolean {
        if (ws.any { w -> w.any { it.isDigit() } }) return true
        if (ws.zipWithNext().none { (a, b) -> VoiceEntry.isNumberWord(a) && VoiceEntry.isNumberWord(b) }) return false
        return (VoiceEntry.parse(said, emptyList()).amount ?: 0.0) >= 100.0
    }

    /** A hard proof that the sentence asks the book (contract 1.4, `R_DATA_PROOF_*`), or null. */
    private fun dataProof(ws: List<String>, bookAt: List<Int>, digit: Boolean): Pair<Kind, Reason>? {
        if (bookAt.isEmpty()) return null
        if (digit) return Kind.ENTRY to Reason.R_DATA_PROOF_ENTRY
        for (i in bookAt) {
            if (ws.getOrNull(i + 1) !in LINKS) continue
            if ((i + 2..minOf(i + 3, ws.size - 1)).any { ws[it] in LEDGER }) return Kind.PARTY_DETAIL to Reason.R_DATA_PROOF_FACET
        }
        return null
    }

    /** The rules of [HudhudSmallTalk]: their answer is always his own line, whatever the readers made of the words. */
    private val SMALL_TALK: Set<Reason> = setOf(Reason.R_SMALL_TALK, Reason.R_DOING)

    /** The first non-data frame the sentence is, with its rule; null when none is. */
    private fun nonDataFrame(ws: List<String>, digit: Boolean): Pair<Kind, Reason>? {
        meaning(ws)?.let { return Kind.MEANING to Reason.R_MEANING_FRAME }
        if (digit) return null
        val ledger = ws.any { it in LEDGER || it in FIGURES }
        if (!ledger && capabilityObject(ws)) return Kind.CAPABILITY to Reason.R_CAPABILITY_FRAME
        // Small talk with nothing else in it (22 Dec 2026, BC-1587, BC-1588): read before the span's rule, since "aaj bohat thak gaya" holds one.
        if (!ledger) when (HudhudSmallTalk.read(ws)) {
            Hudhud.Talk.DOING -> return Kind.TALK to Reason.R_DOING
            Hudhud.Talk.CHAT -> return Kind.TALK to Reason.R_SMALL_TALK
            else -> Unit
        }
        // A span of days ("how was business today") asks the book's figure of it.
        if (ledger || ws.size > 10 || ws.any { it in SPANS }) return null
        if (ws.any { it in BUSINESS } && howToDo(ws)) return Kind.BUSINESS_KNOWLEDGE to Reason.R_KNOWLEDGE_FRAME
        if (FEELINGS.any { has(ws, it) } && ws.none { it in DATA_ASK }) return Kind.TALK to Reason.R_TALK_ONLY
        if (ws.size <= 6 && IDIOM_TAILS.any { ends(ws, it) } && ws.none { it in DATA_ASK }) return Kind.TALK to Reason.R_TALK_ONLY
        if (ws.any { it in POEM } && ws.any { it in RECITE } && ws.none { it in DATA_ASK }) return Kind.OFF_BOOK to Reason.R_OFF_BOOK_FRAME
        if (ABOUT_SELF.any { has(ws, it) } && ws.none { it in DATA_ASK }) return Kind.ABOUT_SELF to Reason.R_ABOUT_SELF_FRAME
        return null
    }

    /** "Kaise" (how to), or English "how" only as "how to / how do / how can / how should": "how was business" asks a figure. */
    private fun howToDo(ws: List<String>): Boolean = ws.indices.any { i ->
        val w = ws[i]
        w in HOW && (w != "how" || ws.getOrNull(i + 1) in EN_HOW_TO)
    }

    /**
     * "X ka matlab (kya) (hai|hota hai) (batao)", "X ka kya matlab hai", "X kya hota hai", "X kise kehte hain", "what does X mean",
     * "meaning of X", in Roman Urdu, Urdu, Hindi and English: the subject X (1-3 words) with no figure and no span of days. Returns
     * the subject. "Danish ka matlab tha ke kal dega" (a promise) is no frame: words other than the frame's follow "matlab".
     */
    private fun meaning(ws: List<String>): List<String>? {
        fun subject(s: List<String>): List<String>? = s.takeIf { x ->
            x.size in 1..3 && x.none { w -> w.any { it.isDigit() } } && x.none { it in SPANS } && x.none { it in QWORD } &&
                x.last() !in LINKS
        }
        // (a) "... ka (kya) matlab (kya) (hai|hota hai) (batao)".
        val m = ws.indexOfFirst { it in MEAN }
        if (m > 0 && ws.drop(m + 1).all { it in QWORD || it in BE || it in TELL }) {
            var j = m - 1
            if (ws[j] in QWORD) j--
            if (j >= 1 && ws[j] in LINKS_OF) subject(ws.subList(0, j))?.let { return it }
        }
        // (b) "X kya hota hai", "X kise kehte hain".
        for (t in DEFINE_TAILS) {
            if (ends(ws, t)) subject(ws.subList(0, ws.size - t.size))?.let { return it }
            // "... batao" after the tail.
            if (ws.size > t.size && ws.last() in TELL && ends(ws.dropLast(1), t)) subject(ws.subList(0, ws.size - t.size - 1))?.let { return it }
        }
        // (c) English.
        if (ws.size >= 4 && ws[0] == "what" && ws[1] == "does" && ws.last() in setOf("mean", "means")) subject(ws.subList(2, ws.size - 1))?.let { return it }
        for (h in EN_HEADS) if (ws.size > h.size && ws.subList(0, h.size) == h) subject(ws.drop(h.size))?.let { return it }
        return null
    }

    /**
     * "Tum kya kar sakte ho", "aap kya kya bata sakte hain", "Malik kya kar sakte ho" (F10): "kya" straight before the verb and a
     * second-person "can" is the object of the question — what can you do — whatever name is in the sentence. A head "kya" before
     * the addressee ("kya tum ...") is the yes/no particle instead ([polite]). A third person ("Kuchi Khan kya kar sakta hai",
     * BC-879) is never this.
     */
    private fun capabilityObject(ws: List<String>): Boolean {
        if (EN_CAN.any { has(ws, it) }) return true
        val k = modalAt(ws) ?: return false
        if (k < 2) return false
        val obj = ws[k - 2]
        if (obj !in QWORD && obj !in SOME) return false
        // The head "kya" with the addressee straight after it is the particle ("kya tum kar sakte ho").
        if (k - 2 == 0 && ws.getOrNull(1) in ADDRESSEE) return false
        return true
    }

    /**
     * A polite request (contract 1.7): the head "kya" (or "can you", "could you"), the addressee, the task, the verb and a
     * second-person "can". The task with a book name or product, a figure, or a ledger or figure word is that request (a data kind,
     * today's path reads it as it always did); with none of them it is the question of what he can do.
     */
    private fun polite(ws: List<String>, digit: Boolean, isBook: (String) -> Boolean): Pair<Kind, Reason>? {
        val head = when {
            ws.size >= 2 && ws[0] in QWORD && ws[1] in ADDRESSEE -> 2
            ws.size >= 2 && ws[0] in setOf("can", "could", "would") && ws[1] == "you" -> 2
            else -> return null
        }
        val k = modalAt(ws) ?: return null
        if (k - 1 < head) return null
        // The modal must close the sentence (a "please" or "?" may follow).
        if (ws.drop(k).any { it !in MODAL_WORDS && it !in FILLERS }) return null
        val task = ws.subList(head, k - 1)
        val named = task.any(isBook)
        return when {
            named && digit -> Kind.ENTRY to Reason.R_POLITE_REQUEST
            named -> Kind.PARTY_DETAIL to Reason.R_POLITE_REQUEST
            // A task to make or write ("bill bana", "udhaar likh", "invoice bhej") with nobody named: what he can do.
            !digit && task.isNotEmpty() && ws[k - 1] in MAKE_VERBS -> Kind.CAPABILITY to Reason.R_CAPABILITY_FRAME
            digit || task.any { it in LEDGER || it in FIGURES } || VoiceQuestion.classify(task.joinToString(" ")) != null ->
                Kind.LOOKUP to Reason.R_POLITE_REQUEST
            // Anything else asked politely ("kya tum dance kar sakte ho": one of his acts) is read as it always was.
            else -> null
        }
    }

    /** Where a second-person "can" starts ("sakte" of "sakte ho"; "sakte" of "sakte hain" only with "aap"/"tum" said), or null. */
    private fun modalAt(ws: List<String>): Int? {
        for (k in ws.indices) {
            val w = ws[k]
            if (w in MODAL_ONE) return k
            if (w !in MODAL_STEM) continue
            val next = ws.getOrNull(k + 1)
            if (next in SECOND_BE) return k
            if (next in PLURAL_BE && ws.any { it in ADDRESSEE }) return k
        }
        return null
    }

    // ------------------------------------------------------------------------------------------------ admission (contract 1.3)

    /** What [ask] needs to be answered (contract 1.3's table), every node of it. */
    fun needs(ask: Hudhud.Ask): Set<Cap> {
        val out = HashSet<Cap>()
        needsInto(ask, out)
        return out
    }

    private fun needsInto(a: Hudhud.Ask, out: MutableSet<Cap>) {
        fun named(ids: List<Long>) { if (ids.isNotEmpty()) out += Cap.NAME_SEARCH; out += Cap.LEDGER_READ }
        fun goods(ids: List<Long>) { if (ids.isNotEmpty()) out += Cap.PRODUCT_SEARCH; out += Cap.LEDGER_READ }
        when (a) {
            is Hudhud.Ask.Parties -> named(a.ids.ifEmpty { listOf(0L) })
            is Hudhud.Ask.Moved -> named(a.ids)
            is Hudhud.Ask.WhenPays -> named(a.ids)
            is Hudhud.Ask.Person -> named(a.ids.ifEmpty { listOf(0L) })
            is Hudhud.Ask.Took -> { named(a.ids); goods(a.goods) }
            is Hudhud.Ask.OnDays -> named(a.ids)
            is Hudhud.Ask.Counter -> named(a.ids)
            is Hudhud.Ask.Cheque -> named(a.ids)
            is Hudhud.Ask.Limit -> named(a.ids.ifEmpty { listOf(0L) })
            is Hudhud.Ask.Paper -> named(a.ids)
            is Hudhud.Ask.Remove -> named(a.ids.ifEmpty { listOf(0L) })
            is Hudhud.Ask.Notebook -> named(a.ids)
            // Whether an account of a name exists (track A): a name search of the book, read only.
            is Hudhud.Ask.Exists -> named(a.ids.ifEmpty { listOf(0L) })
            is Hudhud.Ask.Advise -> named(a.ids)
            is Hudhud.Ask.Record -> named(a.ids)
            is Hudhud.Ask.Goods -> goods(a.ids.ifEmpty { listOf(0L) })
            is Hudhud.Ask.Rank -> goods(a.goods)
            is Hudhud.Ask.Tally -> goods(a.goods)
            is Hudhud.Ask.Cheapest -> goods(a.goods)
            is Hudhud.Ask.Figure, Hudhud.Ask.BackupStatus, Hudhud.Ask.Drawer, is Hudhud.Ask.Period, Hudhud.Ask.Today,
            is Hudhud.Ask.Count, is Hudhud.Ask.Status, is Hudhud.Ask.Deliveries, is Hudhud.Ask.Activity, is Hudhud.Ask.Collected,
            is Hudhud.Ask.Cashbook, is Hudhud.Ask.Returns, is Hudhud.Ask.TopGoods, Hudhud.Ask.Qarz, Hudhud.Ask.Automations,
            is Hudhud.Ask.Why, is Hudhud.Ask.Trend -> out += Cap.LEDGER_READ
            // Track E (19 Dec 2026): Follow-up's list of whom to remind, the Orders screen's low-stock lines: reads of the book.
            Hudhud.Ask.Remind, is Hudhud.Ask.Reorder -> out += Cap.LEDGER_READ
            // The model's reading: only one over the book (or a record of it) reads the book.
            is Hudhud.Ask.Meant -> if (a.meaning.door == "book" || a.meaning.door == "do" || a.meaning.card?.startsWith("r_") == true) { named(a.slots.people); goods(a.slots.goods) }
            // "Whose?" and "which item?" list the latest customers or the products with their figures: a read of the book.
            is Hudhud.Ask.NeedName -> { out += Cap.CLARIFY; out += Cap.LEDGER_READ }
            is Hudhud.Ask.NeedGoods -> { out += Cap.CLARIFY; out += Cap.PRODUCT_SEARCH; out += Cap.LEDGER_READ }
            is Hudhud.Ask.Entry -> { out += Cap.AMOUNT_READ; out += Cap.DRAFT; if (a.ids.isNotEmpty()) out += Cap.NAME_SEARCH }
            is Hudhud.Ask.Entries -> a.entries.forEach { needsInto(it, out) }
            is Hudhud.Ask.CallMe -> out += Cap.DRAFT
            is Hudhud.Ask.Knowledge -> out += if (a.kind == KnowKind.NEEDS_CLARIFICATION) Cap.CLARIFY else Cap.KNOWLEDGE_CARD
            is Hudhud.Ask.Help -> out += Cap.HELP_PAGE
            Hudhud.Ask.Abilities -> out += Cap.CAPABILITY_TABLE
            is Hudhud.Ask.OffTopic -> out += if (a.why == Hudhud.OffTopicWhy.SUM) Cap.CALCULATOR else Cap.TEMPLATE
            is Hudhud.Ask.Chat, Hudhud.Ask.Salaam, Hudhud.Ask.Hello, is Hudhud.Ask.About, is Hudhud.Ask.Shop, Hudhud.Ask.NoHistory,
            Hudhud.Ask.Clock, is Hudhud.Ask.Act, is Hudhud.Ask.Voice, is Hudhud.Ask.Look, is Hudhud.Ask.LookDone -> out += Cap.TEMPLATE
            Hudhud.Ask.Unknown -> Unit
            is Hudhud.Ask.SpanLimit -> { out += Cap.CLARIFY; a.options.forEach { needsInto(it, out) } }
            is Hudhud.Ask.DidYouMean -> when (a.unsure) {
                // The kind asked back: its options are offers only a tap opens (a new turn), never an answer.
                Hudhud.Unsure.KIND -> out += Cap.CLARIFY
                // The side, the man (BC-930) or the sum (BC-931) asked: a question, and what each tap would then need.
                Hudhud.Unsure.MEANT, Hudhud.Unsure.MEANT_NEXT -> out += Cap.CLARIFY
                Hudhud.Unsure.SIDE, Hudhud.Unsure.PERSON, Hudhud.Unsure.AMOUNT -> { out += Cap.CLARIFY; a.options.forEach { needsInto(it, out) } }
                null -> a.options.forEach { needsInto(it, out) }
            }
            is Hudhud.Ask.Guessed -> needsInto(a.ask, out)
            is Hudhud.Ask.Now -> needsInto(a.ask, out)
            is Hudhud.Ask.Both -> { needsInto(a.first, out); needsInto(a.second, out) }
            is Hudhud.Ask.Compare -> { needsInto(a.first, out); needsInto(a.second, out) }
        }
    }

    /**
     * The one admission door (contract 1.3): [ask] as it is when [kd] allows everything it needs; else the kind's fallback, never
     * the reading. Idempotent. "Not understood" ([Hudhud.Ask.Unknown]) on a blocked kind is its fallback too.
     */
    fun admit(kd: KindDecision, ask: Hudhud.Ask, salaamSaid: Boolean = false): Hudhud.Ask {
        if (kd.kind == null) return ask
        if (kd.abstains) return if (ask is Hudhud.Ask.DidYouMean && ask.unsure == Hudhud.Unsure.KIND) ask else askKind(emptyList())
        if (ask == Hudhud.Ask.Unknown && !kd.data) return fallback(kd)
        // A poem or a joke asked ("iqbal ka shair sunao"): the empty book's reading is a guess of small talk ("how are you") at best;
        // only the plain "off the book" answer or the calculator stands.
        if (kd.reasonCode == Reason.R_OFF_BOOK_FRAME && ask !is Hudhud.Ask.OffTopic) return fallback(kd)
        if (kd.reasonCode in SMALL_TALK) return fallback(kd).let { own ->
            // A salaam said with it is still returned.
            val salaam = salaamSaid || ask == Hudhud.Ask.Salaam || (ask as? Hudhud.Ask.Chat)?.salaam == true
            if (own is Hudhud.Ask.Chat) own.copy(salaam = salaam) else own
        }
        val need = needs(ask)
        val allowed = kd.allowedCapabilities +
            // O3: "mera naam ... hai" offers a name to keep (a DRAFT the owner saves) under ABOUT_SELF only.
            (if (kd.kind == Kind.ABOUT_SELF && ask is Hudhud.Ask.CallMe) setOf(Cap.DRAFT) else emptySet())
        return if (allowed.containsAll(need)) ask else fallback(kd)
    }

    /** What a kind says when its reading was blocked (contract 1.5's fallback column). */
    fun fallback(kd: KindDecision): Hudhud.Ask = when (kd.kind) {
        // No ACTIVE card for the word: said plainly that he does not know it (REFUSE); never an account or a figure.
        Kind.MEANING, Kind.BUSINESS_KNOWLEDGE, Kind.APP_HELP -> Hudhud.Ask.Unknown
        Kind.CAPABILITY -> Hudhud.Ask.Abilities
        Kind.TALK -> Hudhud.Ask.Chat(when (kd.reasonCode) {
            Reason.R_DOING -> Hudhud.Talk.DOING
            Reason.R_SMALL_TALK -> Hudhud.Talk.CHAT
            else -> Hudhud.Talk.ADDRESS
        })
        Kind.ABOUT_SELF, Kind.OFF_BOOK -> Hudhud.Ask.OffTopic(Hudhud.OffTopicWhy.GENERAL)
        // A data kind whose reading needed what it may not use (FC7, A_CAP_VIOLATION), or ABSTAIN: asked back.
        else -> askKind(emptyList())
    }

    /**
     * ABSTAIN's question back (O8, frontdoor spec section 4): "Hisaab dekhna hai, mashwara chahiye, ya baat kar rahe hain?" with
     * [offers] (a tap each: an account, the reading the words could be) and what he can do. Nothing is answered.
     */
    fun askKind(offers: List<Hudhud.Ask>): Hudhud.Ask.DidYouMean =
        Hudhud.Ask.DidYouMean((offers + Hudhud.Ask.Abilities).distinct().take(3), Hudhud.Unsure.KIND)

    // ------------------------------------------------------------------------------------------------ words

    private fun words(s: String): List<String> = Hudhud.norm(s).split(' ').filter { it.isNotEmpty() }

    private fun set(vararg w: String): Set<String> = w.map { Hudhud.norm(it) }.filter { it.isNotEmpty() }.toSet()

    private fun phrases(vararg p: String): List<List<String>> = p.map { words(it) }.filter { it.isNotEmpty() }

    private fun has(ws: List<String>, p: List<String>): Boolean =
        p.size <= ws.size && (0..ws.size - p.size).any { i -> p.indices.all { ws[i + it] == p[it] } }

    private fun ends(ws: List<String>, p: List<String>): Boolean = p.size <= ws.size && ws.subList(ws.size - p.size, ws.size) == p

    /** Words that only call him or soften: taken off before the frames are read. */
    private val FILLERS = set(
        "hudhud", "bhai", "bhaijaan", "yaar", "yar", "ji", "jee", "zara", "please", "plz", "pls", "sir", "janab", "jaan",
        "ہدہد", "بھائی", "یار", "جی", "ذرا", "जी", "भाई", "हुदहुद", "यार", "ज़रा"
    )

    private val LINKS = set("ka", "ki", "ke", "ko", "se", "of", "کا", "کی", "کے", "کو", "سے", "का", "की", "के", "को", "से")
    private val LINKS_OF = set("ka", "ki", "ke", "کا", "کی", "کے", "का", "की", "के", "का")

    /** Words of the book's ledger: beside a name, the sentence asks his account. */
    private val LEDGER = set(
        "khata", "khaata", "khate", "khaate", "khatay", "hisaab", "hisab", "hesab", "balance", "belance", "number", "nambar",
        "numbar", "phone", "mobile", "bill", "bills", "rate", "stock", "stok", "payment", "udhaar", "udhar", "adhaar", "baqaya",
        "baqaaya", "baqi", "baaqi", "raqam", "paise", "paisay", "paisa", "entry", "entries", "record", "limit", "address",
        "account", "lena", "dena", "lene", "dene", "cheque", "invoice", "statement", "ledger", "qarz", "qarza",
        "کھاتہ", "کھاتے", "کھاتا", "حساب", "بیلنس", "نمبر", "فون", "بل", "ریٹ", "اسٹاک", "سٹاک", "ادھار", "بقایا", "باقی", "رقم",
        "پیسے", "انٹری", "لینا", "دینا", "لینے", "دینے", "چیک", "قرض",
        "खाता", "खाते", "हिसाब", "बैलेंस", "नंबर", "फोन", "बिल", "रेट", "स्टॉक", "उधार", "बकाया", "बाकी", "रकम", "पैसे", "एंट्री",
        "लेना", "देना", "लेने", "देने", "चेक", "कर्ज"
    )

    /** The shop's figures, by word: a sentence of these asks the book. */
    private val FIGURES = set(
        "sale", "sales", "bikri", "profit", "munafa", "nafa", "kharcha", "kharche", "expense", "expenses", "kamai", "cash",
        "drawer", "galla", "report", "backup",
        "سیل", "بکری", "منافع", "نفع", "خرچہ", "خرچے", "کمائی", "کیش", "گلہ", "رپورٹ",
        "सेल", "बिक्री", "मुनाफा", "खर्चा", "कमाई", "कैश", "गल्ला", "रिपोर्ट"
    )

    /** Words that ask the book for a number or a time ("kitna", "kab"): never small talk. */
    private val DATA_ASK = set(
        "kitna", "kitni", "kitne", "kab", "kahan", "konsa", "kaunsa", "how", "much", "many", "when",
        "کتنا", "کتنی", "کتنے", "کب", "कितना", "कितनी", "कितने", "कब"
    ) + LEDGER + FIGURES

    private val QWORD = set("kya", "kia", "کیا", "क्या", "what")
    private val SOME = set("kuch", "kuchh", "کچھ", "कुछ")
    private val BE = set(
        "hai", "he", "hy", "hain", "hen", "hota", "hoti", "hote", "hoga", "is", "ہے", "ہیں", "ہوتا", "ہوتی", "ہوتے", "है", "हैं", "होता",
        "होती", "होते"
    )
    private val TELL = set(
        "batao", "btao", "bataen", "batayen", "bataein", "bataiye", "bataye", "bata", "do", "dein", "den", "samjhao", "samjhaiye",
        "samjha", "mujhe", "tell", "me", "بتاؤ", "بتائیں", "بتائیے", "بتا", "دیں", "سمجھاؤ", "مجھے", "बताओ", "बताइए", "बताएं", "बता",
        "समझाओ", "मुझे"
    )
    private val MEAN = set(
        "matlab", "matlb", "mutlab", "maani", "maane", "meaning", "مطلب", "معنی", "معانی", "مفہوم", "मतलब", "अर्थ", "माने", "মানে"
    )
    private val DEFINE_TAILS = phrases(
        "kya hota hai", "kya hoti hai", "kya hote hain", "kya hota he", "kya hoti he", "kia hota hai", "kise kehte hain",
        "kisay kehte hain", "kis ko kehte hain", "kisko kehte hain", "kise kahte hain", "kise kehte hai",
        "کیا ہوتا ہے", "کیا ہوتی ہے", "کیا ہوتے ہیں", "کسے کہتے ہیں", "کس کو کہتے ہیں", "क्या होता है", "क्या होती है", "क्या होते हैं",
        "किसे कहते हैं", "किस को कहते हैं"
    )
    private val EN_HEADS = phrases("what is the meaning of", "what is meant by", "meaning of", "define")
    private val SPANS = set(
        "aaj", "kal", "parson", "mahina", "mahine", "hafta", "hafte", "saal", "today", "yesterday", "month", "week", "year",
        "آج", "کل", "پرسوں", "مہینے", "ہفتے", "سال", "आज", "कल", "परसों", "महीने", "हफ्ते", "साल"
    )

    private val BUSINESS = set(
        "karobar", "kaarobar", "karobaar", "kaarobaar", "karubar", "business", "biznes", "tijarat", "tijaarat", "dhanda", "dhandha",
        "کاروبار", "تجارت", "دھندا", "कारोबार", "व्यापार", "धंधा", "बिजनेस", "ব্যবসা"
    )
    private val EN_HOW_TO = set("to", "do", "does", "can", "should", "could")
    private val HOW = set("kaise", "kese", "kaisay", "kesay", "kaisy", "how", "کیسے", "कैसे", "কিভাবে", "কীভাবে")

    /** Feelings said in small talk ("khushi hui", "acha laga", "baat kar ke"). */
    private val FEELINGS = phrases(
        "khushi hui", "khushi huyi", "khushi hoi", "khooshi hui", "acha laga", "achha laga", "accha laga", "acha lga", "bura laga",
        "maza aya", "maza aaya", "mazaa aaya", "maza agaya", "baat kar ke", "baat karke", "baat kar k", "baat kar kay",
        "خوشی ہوئی", "اچھا لگا", "مزہ آیا", "بات کر کے", "खुशी हुई", "अच्छा लगा", "मजा आया", "बात करके", "बात कर के"
    )

    /** "... ki baat hai": an idiom ("ye sab nasib ki baat hai"), no question of the book. */
    private val IDIOM_TAILS = phrases("ki baat hai", "ki baat he", "ki bat hai", "کی بات ہے", "की बात है")

    private val POEM = set(
        "shair", "shaair", "shaer", "sher", "shayari", "shairi", "shaairi", "nazm", "ghazal", "poem", "poetry", "latifa", "lateefa",
        "joke", "jokes", "gaana", "gana", "song", "geet", "شعر", "شاعری", "نظم", "غزل", "لطیفہ", "گانا", "शेर", "शायरी", "कविता",
        "चुटकुला", "गाना", "ग़ज़ल"
    )
    private val RECITE = set(
        "sunao", "sunaen", "sunayen", "sunaiye", "sunaao", "sunado", "sunaye", "sunain", "sunaein", "suna", "recite", "sing",
        "gao", "gaao", "سناؤ", "سنائیں", "سنائیے", "سنا", "सुनाओ", "सुनाइए", "सुना", "गाओ"
    )

    /** The assistant himself asked about ("tumhara naam", "tumhe kisne banaya", "who are you"). */
    private val ABOUT_SELF = phrases(
        "tumhara naam", "tumhara name", "tumhari umar", "tumhari umr", "aapka naam", "aap ka naam", "apka naam", "ap ka naam",
        "aapki umar", "aap ki umar", "your name", "your age", "tumhe kisne banaya", "tumhe kis ne banaya", "tumhen kisne banaya",
        "tumhein kisne banaya", "aapko kisne banaya", "aap ko kis ne banaya", "aap ko kisne banaya", "who made you", "who created you",
        "tum kaun ho", "tum kon ho", "aap kaun hain", "aap kon hain", "aap kaun ho", "who are you",
        "آپ کا نام", "تمہارا نام", "آپ کون ہیں", "تم کون ہو", "آپ کو کس نے بنایا", "تمہیں کس نے بنایا",
        "आपका नाम", "तुम्हारा नाम", "तुम कौन हो", "आप कौन हैं", "तुम्हें किसने बनाया"
    )

    private val ADDRESSEE = set("tum", "aap", "ap", "tu", "you", "آپ", "تم", "तुम", "आप", "तू")
    private val MODAL_STEM = set("sakte", "saktay", "sakti", "sakty", "سکتے", "سکتی", "सकते", "सकती")
    private val MODAL_ONE = set("sakoge", "sakogi", "sakogay", "سکوگے", "सकोगे")
    private val SECOND_BE = set("ho", "hou", "ہو", "हो")
    private val PLURAL_BE = set("hain", "hen", "hein", "ہیں", "हैं")
    private val MODAL_WORDS = MODAL_STEM + MODAL_ONE + SECOND_BE + PLURAL_BE + set("kya", "?")
    /** Verbs of making or writing: a polite task with one of them and nobody named asks what he can do. */
    private val MAKE_VERBS = set(
        "bana", "banaa", "likh", "bhej", "bhejna", "add", "mita", "delete", "save", "print", "share", "badal", "change",
        "بنا", "لکھ", "بھیج", "مٹا", "بدل", "बना", "लिख", "भेज", "मिटा", "बदल"
    )
    private val EN_CAN = phrases("what can you do", "what can you tell", "what all can you do", "what else can you do")
}
