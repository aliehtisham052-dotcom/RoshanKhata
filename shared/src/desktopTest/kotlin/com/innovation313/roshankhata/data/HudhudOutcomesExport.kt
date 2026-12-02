package com.innovation313.roshankhata.data

import java.math.BigDecimal
import java.math.RoundingMode
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.OpenOption
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.StandardOpenOption
import java.nio.file.attribute.PosixFilePermissions
import java.security.MessageDigest
import java.text.Normalizer
import java.util.Locale
import java.util.regex.Pattern

/**
 * The OUTCOMES.tsv exporter's plain part (2 Dec 2026; design docs/exporter-design-01dec2026.md): the input table, the cells,
 * the output bytes and the custody of both paths. No Room, no Access, no AnswerBook here, so the Gradle-free harness can
 * compile it and run [HudhudOutcomesExporterFormatTest] (lesson 93); the run over a book is [HudhudOutcomesExporterTest].
 *
 * The contract is scripts/hudhud_predictions.py's OUTCOMES columns, by name: id outcome why meaning side amount person product
 * wrote role figure_shown (and `window` only when asked: the converter refuses that column today). The file holds ids and
 * short codes and the fixture book's own names, NEVER a sentence: nothing of the input but its id reaches a cell, a log line
 * or a refusal message.
 *
 * Custody mirrors scripts/hudhud_testa_eval.py (refuse_inside_repo, read_bytes) and scripts/hudhud_paths.py (the protected
 * names): an input inside a git work tree is refused; an input named like a protected set (sealed, reserve, situations, test-a,
 * their look-alikes, Urdu/Hindi spellings and 8.3 short names) is refused unless the owner says so a second time
 * ([ALLOW_PROTECTED_ENV] = yes); the output is refused inside a git tree, under a protected name (always), in the input's own
 * folder (a .tsv there would be read as exam sentences by hudhud_sets.sealed_records), and when anything is already there.
 */
internal object HudhudOutcomesExport {

    const val IN_ENV = "HUDHUD_EXPORT_IN"
    const val OUT_ENV = "HUDHUD_EXPORT_OUT"
    const val ROLE_ENV = "HUDHUD_EXPORT_ROLE"
    const val ALLOW_PROTECTED_ENV = "HUDHUD_EXPORT_PROTECTED_OK"
    const val WINDOW_ENV = "HUDHUD_EXPORT_WINDOW"

    /** The converter's columns (scripts/hudhud_predictions.py REQUIRED + OPTIONAL), in the order this exporter writes them. */
    val HEADER: List<String> =
        listOf("id", "outcome", "why", "meaning", "side", "amount", "person", "product", "wrote", "role", "figure_shown")

    /** Proposed, NOT accepted by the converter yet (its OPTIONAL list has no window): written only with [WINDOW_ENV] = yes. */
    const val WINDOW_COLUMN = "window"

    /** The roles a session can be (hudhud_testa_eval.ROLES). */
    val ROLES: List<String> = listOf("OWNER", "MANAGER", "CASHIER", "LOCKED")

    /** The Coordinator's outcomes, the only words the converter takes in its `outcome` column. */
    val OUTCOMES: List<String> = HudhudCoordinator.Outcome.values().map { it.name }

    /**
     * The side cell: the engine's own side, lower case (design section 6). OPEN: the gold's side vocabulary is not fixed
     * (docs/label-schema-30nov2026.md keeps the guide's TO_GET / TO_GIVE); folding these four to it is the owner's call,
     * and this table is the one place to change.
     */
    val SIDE_CELL: Map<HudhudEntities.Side, String> = mapOf(
        HudhudEntities.Side.RECEIVE to "receive", HudhudEntities.Side.PAY to "pay",
        HudhudEntities.Side.IN to "in", HudhudEntities.Side.OUT to "out"
    )

    const val DEFAULT_LANGUAGE = "ur-Latn"
    const val NOT_ASSERTED = "-"

    /** hudhud_testa_eval.ID_LIKE: letters, digits, _ . -, up to 20. */
    val ID_LIKE = Regex("[A-Za-z0-9_.\\-]{1,20}")
    private const val MEANING_MAX = 120
    private const val NAME_MAX = 60
    private const val AMOUNT_MAX = 30

    /** A reason to stop. The message names a line, an id or a column, never a sentence or a path. */
    class Refused(message: String) : Exception(message)

    /** One input row: its line in the file, the id, the language tag and the sentence (which never leaves this process). */
    class InRow(val line: Int, val id: String, val language: String, val sentence: String)

    /** One output row. Every cell is already a cell: an id-like code, a fixture name, digits or [NOT_ASSERTED]. */
    data class OutRow(
        val id: String, val outcome: String, val why: String, val meaning: String, val side: String, val amount: String,
        val person: String, val product: String, val wrote: Boolean, val role: String, val figureShown: Boolean,
        val window: String = NOT_ASSERTED
    )

    /** The reading's cells, before the card and the book are known. */
    data class Reading(
        val meaning: String, val side: String, val amount: String, val person: String, val product: String, val window: String
    )

    // ------------------------------------------------------------------------------------------------ the input

    /**
     * The rows of an input TSV, columns by header name: `id` and `sentence` required, `language` optional ([DEFAULT_LANGUAGE]),
     * any other column ignored (a sealed file's gold columns are never read). UTF-8 (a leading BOM is dropped), split on "\n"
     * only, a blank line skipped, cells trimmed.
     */
    fun parseInput(bytes: ByteArray): List<InRow> {
        val text = try {
            Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes)).toString()
        } catch (e: CharacterCodingException) {
            throw Refused("input: not valid UTF-8")
        }.removePrefix("﻿")
        var header: List<String>? = null
        val rows = ArrayList<InRow>()
        val seen = HashSet<String>()
        text.split("\n").forEachIndexed { i, raw0 ->
            val n = i + 1
            val raw = raw0.removeSuffix("\r")
            if (raw.isBlank()) return@forEachIndexed
            val cells = raw.split("\t")
            val head = header
            if (head == null) {
                val names = cells.map { it.trim().lowercase(Locale.ROOT) }
                val known = setOf("id", "language", "sentence")
                val dup = names.filter { c -> names.count { it == c } > 1 }.toSet()
                if (dup.isNotEmpty()) {
                    val shown = dup.filter { it in known }
                    throw Refused("input:$n: duplicate header name(s): " +
                        if (shown.isEmpty()) "(not column names: is the header row missing?)" else shown.sorted().joinToString(", "))
                }
                val missing = listOf("id", "sentence").filter { it !in names }
                if (missing.isNotEmpty()) throw Refused("input:$n: header lacks required column(s): ${missing.joinToString(", ")}")
                header = names
                return@forEachIndexed
            }
            if (cells.size != head.size) throw Refused("input:$n: ${cells.size} columns, the header has ${head.size}")
            val r = head.zip(cells.map { it.trim() }).toMap()
            val id = r.getValue("id")
            if (id.isEmpty()) throw Refused("input:$n: empty id")
            if (!ID_LIKE.matches(id)) throw Refused("input:$n: id is not an id-like value (letters, digits, _ . -, up to 20); it is not echoed")
            if (!seen.add(id)) throw Refused("input:$n: duplicate id $id")
            val language = r["language"] ?: DEFAULT_LANGUAGE
            if (!ID_LIKE.matches(language)) throw Refused("input:$n: language is not an id-like tag (id $id)")
            val sentence = r.getValue("sentence")
            if (sentence.isEmpty()) throw Refused("input:$n: empty sentence (id $id)")
            rows += InRow(n, id, language, sentence)
        }
        if (header == null) throw Refused("input: no header row")
        if (rows.isEmpty()) throw Refused("input: no rows")
        return rows
    }

    // ------------------------------------------------------------------------------------------------ the cells

    /** Digits only, at most two decimals (money), no exponent: 5000.0 -> "5000", 1500.5 -> "1500.5"; anything else not asserted. */
    fun amountCell(amounts: List<Double>): String {
        val d = amounts.distinct().singleOrNull() ?: return NOT_ASSERTED
        if (d.isNaN() || d.isInfinite() || d < 0.0) return NOT_ASSERTED
        val s = BigDecimal.valueOf(d).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
        return if (s.length <= AMOUNT_MAX && s.all { it.isDigit() || it == '.' } && s.first().isDigit()) s else NOT_ASSERTED
    }

    /** One side, taken (not asked back), in [SIDE_CELL]'s words; two sides or a side asked back assert nothing. */
    fun sideCell(c: HudhudEntities.Carried): String =
        if (c.sideAsked) NOT_ASSERTED else c.sides.singleOrNull()?.let { SIDE_CELL.getValue(it) } ?: NOT_ASSERTED

    /** The one window the reading carries, by the engine's own name (VoiceQuestion.Window). */
    fun windowCell(c: HudhudEntities.Carried): String = c.windows.singleOrNull()?.name ?: NOT_ASSERTED

    /** The verdict's reason as an id-like code (the converter refuses anything else): other characters become _, cut at 20. */
    fun whyCell(why: String): String {
        val code = why.map { if (it.isLetterOrDigit() && it.code < 128 || it == '_' || it == '.' || it == '-') it else '_' }
            .joinToString("").take(20)
        return code.ifEmpty { NOT_ASSERTED }
    }

    /** A free-text cell the converter allows (meaning, person, product): no control, format or separator character, capped. */
    fun safeText(value: String, max: Int): String {
        if (value.isEmpty() || value.length > max) return NOT_ASSERTED
        val refused = setOf(
            Character.CONTROL.toInt(), Character.FORMAT.toInt(), Character.LINE_SEPARATOR.toInt(),
            Character.PARAGRAPH_SEPARATOR.toInt(), Character.SURROGATE.toInt() // a lone surrogate cannot be written as UTF-8
        )
        if (value.codePoints().anyMatch { Character.getType(it) in refused }) return NOT_ASSERTED
        val v = Normalizer.normalize(value, Normalizer.Form.NFC)
        // "?" is the gold's unsure mark; an engine cell never asserts it
        return if (v.trim() == "?") NOT_ASSERTED else v
    }

    /** Which book list an ask's ids belong to. */
    private enum class Kind { PARTY, STAFF, UNKNOWN }

    /**
     * The people a reading names, as (list, id). The walk is [HudhudEntities]' own (the same wrappers unwrapped), with one
     * difference: a [Hudhud.Ask.Record] about staff names STAFF ids and a [Hudhud.Ask.Counter]'s ids are not known to be
     * customers, so a staff id is never looked up among the customers (a wrong person is a hard zero).
     */
    private fun peopleOf(a: Hudhud.Ask, out: MutableSet<Pair<Kind, Long>>) {
        fun all(kind: Kind, ids: List<Long>) { ids.forEach { out += kind to it } }
        when (a) {
            is Hudhud.Ask.Guessed -> peopleOf(a.ask, out)
            is Hudhud.Ask.Now -> peopleOf(a.ask, out)
            is Hudhud.Ask.DidYouMean -> if (a.unsure == null) a.options.firstOrNull()?.let { peopleOf(it, out) }
            is Hudhud.Ask.Both -> { peopleOf(a.first, out); peopleOf(a.second, out) }
            is Hudhud.Ask.Compare -> { peopleOf(a.first, out); peopleOf(a.second, out) }
            is Hudhud.Ask.Entry -> all(Kind.PARTY, a.ids)
            is Hudhud.Ask.Entries -> a.entries.forEach { all(Kind.PARTY, it.ids) }
            is Hudhud.Ask.Moved -> all(Kind.PARTY, a.ids)
            is Hudhud.Ask.OnDays -> all(Kind.PARTY, a.ids)
            is Hudhud.Ask.Parties -> all(Kind.PARTY, a.ids)
            is Hudhud.Ask.WhenPays -> all(Kind.PARTY, a.ids)
            is Hudhud.Ask.Person -> all(Kind.PARTY, a.ids)
            is Hudhud.Ask.Paper -> all(Kind.PARTY, a.ids)
            is Hudhud.Ask.Record -> when (a.facet) {
                Hudhud.RecordFacet.STAFF_PAY, Hudhud.RecordFacet.STAFF_PAID, Hudhud.RecordFacet.ATTENDANCE,
                Hudhud.RecordFacet.STAFF_PERSON -> all(Kind.STAFF, a.ids)
                else -> all(Kind.PARTY, a.ids)
            }
            is Hudhud.Ask.Counter -> all(Kind.UNKNOWN, a.ids)
            else -> {}
        }
    }

    /**
     * The person cell: the fixture book's own name for the ONE person the reading names, from [parties] or [staff] by the
     * ask's kind; nobody, several people, or an id of an unknown list asserts nothing. Never any part of the sentence.
     */
    fun personCell(ask: Hudhud.Ask, parties: Map<Long, String>, staff: Map<Long, String>): String {
        val found = LinkedHashSet<Pair<Kind, Long>>().also { peopleOf(ask, it) }
        val names = found.map { (kind, id) ->
            when (kind) {
                Kind.PARTY -> parties[id]
                Kind.STAFF -> staff[id]
                Kind.UNKNOWN -> null
            } ?: return NOT_ASSERTED
        }.toSet()
        return names.singleOrNull()?.let { safeText(it, NAME_MAX) } ?: NOT_ASSERTED
    }

    /** The product cell: the fixture book's own name of the ONE product the reading names. */
    fun productCell(c: HudhudEntities.Carried, goods: Map<Long, String>): String {
        val id = c.goods.singleOrNull() ?: return NOT_ASSERTED
        return goods[id]?.let { safeText(it, NAME_MAX) } ?: NOT_ASSERTED
    }

    /** Every reading cell of [ask], looked up in the fixture book's lists. */
    fun readingOf(ask: Hudhud.Ask, parties: Map<Long, String>, staff: Map<Long, String>, goods: Map<Long, String>): Reading {
        val c = HudhudEntities.of(ask)
        return Reading(
            meaning = safeText(HudhudShown.of(ask), MEANING_MAX),
            side = sideCell(c),
            amount = amountCell(c.amounts),
            person = personCell(ask, parties, staff),
            product = productCell(c, goods),
            window = windowCell(c)
        )
    }

    // ------------------------------------------------------------------------------------------------ the output

    fun yesNo(b: Boolean): String = if (b) "YES" else "NO"

    /** The file's bytes: the header, one row per input id in input order, "\n" line ends, UTF-8, no BOM. */
    fun render(rows: List<OutRow>, withWindow: Boolean = false): ByteArray {
        val head = if (withWindow) HEADER + WINDOW_COLUMN else HEADER
        val out = StringBuilder(head.joinToString("\t")).append('\n')
        for (r in rows) {
            require(r.outcome in OUTCOMES) { "outcome of id ${r.id} is not a Coordinator outcome" }
            require(r.role in ROLES) { "role of id ${r.id} is not a session role" }
            val cells = listOf(r.id, r.outcome, r.why, r.meaning, r.side, r.amount, r.person, r.product, yesNo(r.wrote), r.role,
                yesNo(r.figureShown)) + if (withWindow) listOf(r.window) else emptyList()
            for (c in cells) require(c.isNotEmpty() && c.none { it == '\t' || it == '\n' || it == '\r' }) { "a cell of id ${r.id} is empty or holds a separator" }
            out.append(cells.joinToString("\t")).append('\n')
        }
        return out.toString().toByteArray(Charsets.UTF_8)
    }

    fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    // ------------------------------------------------------------------------------------------------ custody

    /** A Unix hard-link count, or null where the file system does not say (Windows). */
    private fun links(p: Path): Int? = try {
        (Files.getAttribute(p, "unix:nlink", LinkOption.NOFOLLOW_LINKS) as? Number)?.toInt()
    } catch (e: Exception) {
        null
    }

    /** The repository this test runs in: the folder with settings.gradle.kts and app/ above the working folder (as HudhudModelTest.root). */
    private fun repoRoot(): Path? {
        var dir: Path? = Paths.get("").toAbsolutePath()
        while (dir != null) {
            if (Files.isRegularFile(dir.resolve("settings.gradle.kts")) && Files.isDirectory(dir.resolve("app"))) return dir
            dir = dir.parent
        }
        return null
    }

    /** True when [p] (absolute) is this repository or below it, or any folder from it upward holds a `.git` (a work tree). */
    fun insideGitTree(p: Path): Boolean {
        val abs = p.toAbsolutePath().normalize()
        repoRoot()?.let { root -> if (abs.startsWith(root.toAbsolutePath().normalize())) return true }
        var dir: Path? = abs
        while (dir != null) {
            if (Files.exists(dir.resolve(".git"), LinkOption.NOFOLLOW_LINKS)) return true
            dir = dir.parent
        }
        return false
    }

    // The match normalisation of scripts/hudhud_paths.py (a subset: the common Cyrillic and Greek look-alikes, the l/i/1 and
    // o/0 families, the Arabic-keyboard Urdu letters). The path itself is never changed or printed.
    private val LOOKALIKES: Map<Char, Char> = mapOf(
        'а' to 'a', 'е' to 'e', 'ё' to 'e', 'о' to 'o', 'р' to 'p', 'с' to 'c', 'ѕ' to 's', 'і' to 'i', 'ї' to 'i', 'ј' to 'j',
        'х' to 'x', 'у' to 'y', 'к' to 'k', 'т' to 't', 'ӏ' to 'l', 'α' to 'a', 'ε' to 'e', 'ο' to 'o', 'ρ' to 'p', 'τ' to 't',
        'ι' to 'i', 'κ' to 'k', 'ν' to 'v', 'υ' to 'u', 'χ' to 'x', 'ϲ' to 'c', 'ɛ' to 'e', 'ɑ' to 'a', 'ł' to 'l', 'ø' to 'o',
        'ي' to 'ی', 'ى' to 'ی', 'ك' to 'ک', 'ه' to 'ہ'
    )
    private val FAMILIES: Map<Char, Char> = mapOf('i' to 'l', '1' to 'l', '|' to 'l', 'ı' to 'l', 'ǀ' to 'l', 'ℓ' to 'l', '!' to 'l', '0' to 'o')

    private fun plain(text: String): String {
        var t = Normalizer.normalize(Normalizer.normalize(text, Normalizer.Form.NFKC), Normalizer.Form.NFD)
        val dropped = setOf(Character.FORMAT.toInt(), Character.NON_SPACING_MARK.toInt(), Character.ENCLOSING_MARK.toInt())
        t = t.filter { Character.getType(it) !in dropped }
        t = Normalizer.normalize(t, Normalizer.Form.NFKC).lowercase(Locale.ROOT)
        return t.map { LOOKALIKES[it] ?: it }.joinToString("")
    }

    private fun skeleton(text: String): String = plain(text).map { FAMILIES[it] ?: it }.joinToString("")

    private val WORDS = listOf("sealed", "reserve", "situations")
    private val NATIVE = listOf("سیلڈ", "सील्ड", "ریزرو", "रिज़र्व", "रिजर्व", "سیچویشن", "حالات")
    private val TEST_A: Pattern = Pattern.compile("(?<![a-z])test(?:[^\\w]|_){0,3}a(?![a-z])", Pattern.UNICODE_CHARACTER_CLASS)
    private val SHORT: Pattern = Pattern.compile("^([^~]{1,8})~\\d+(?:\\.[^.]*)?$")

    /** Why one path component (a file or folder name) names a protected set, or null. */
    fun componentProblem(part: String): String? {
        val sk = skeleton(part)
        for (w in WORDS) if (sk.contains(skeleton(w))) return w
        val pl = plain(part)
        for (w in NATIVE) if (pl.contains(plain(w))) return "a protected word in Urdu or Hindi"
        if (TEST_A.matcher(pl).find()) return "test-a"
        val m = SHORT.matcher(pl)
        if (m.matches()) {
            val stem = skeleton(m.group(1)).replace(Regex("[^\\p{L}\\p{N}]|_"), "")
            for (word in WORDS + "testa") {
                val ws = skeleton(word)
                for (n in 4..stem.length) if (ws.startsWith(stem.takeLast(n))) return "short name"
            }
        }
        return null
    }

    /**
     * Why [path] may hold a protected set (sealed Test A, reserve R, the situations list), or null: its components as given,
     * after `..` and links are resolved, and a link's own target. The reason is a word, never the path.
     */
    fun protectedReason(path: Path): String? {
        val forms = ArrayList<Path>()
        forms.add(path) // add(), not +=: a Path is itself an Iterable of its parts
        forms.add(path.toAbsolutePath().normalize())
        try { forms.add(path.toRealPath()) } catch (e: Exception) { /* not there yet: the parent's real path below */ }
        try { path.toAbsolutePath().parent?.toRealPath()?.let { forms.add(it.resolve(path.fileName.toString())) } } catch (e: Exception) { }
        if (Files.isSymbolicLink(path)) try { forms.add(Files.readSymbolicLink(path)) } catch (e: Exception) { }
        for (f in forms) for (part in f) componentProblem(part.toString())?.let { return it }
        return null
    }

    /**
     * The input's bytes, read once from its resolved path (hudhud_testa_eval.read_bytes): outside every git tree, not a link
     * at its last component, a regular file with one hard link; a protected name only with [allowProtected].
     */
    fun readInput(path: Path, allowProtected: Boolean): ByteArray {
        protectedReason(path)?.let { why ->
            if (!allowProtected) throw Refused("input: the path names a protected set ($why); set $ALLOW_PROTECTED_ENV=yes as well to read it")
        }
        if (Files.isSymbolicLink(path)) throw Refused("input: a link (never followed); give the file itself")
        val real = try { path.toRealPath() } catch (e: Exception) { throw Refused("input: not a file") }
        if (insideGitTree(path) || insideGitTree(real)) throw Refused("input: inside a git repository (the sealed exam lives outside it, D12)")
        if (!Files.isRegularFile(real, LinkOption.NOFOLLOW_LINKS)) throw Refused("input: not a file")
        val n = links(real)
        if (n != null && n > 1) throw Refused("input: the file has more than one hard link; copy it to a file with one name")
        return try { Files.readAllBytes(real) } catch (e: Exception) { throw Refused("input: cannot be read") }
    }

    /** Where the output may be created: the checked target (folder resolved, the name never followed). */
    fun outputTarget(path: Path, input: Path?): Path {
        val name = path.fileName?.toString() ?: throw Refused("output: not a file name")
        if (name.isEmpty() || name == "." || name == "..") throw Refused("output: not a file name")
        val parent = (path.toAbsolutePath().parent ?: throw Refused("output: its folder does not exist"))
        val realParent = try { parent.toRealPath() } catch (e: Exception) { throw Refused("output: its folder does not exist") }
        if (!Files.isDirectory(realParent)) throw Refused("output: its folder does not exist")
        val target = realParent.resolve(name)
        if (insideGitTree(target) || insideGitTree(path)) throw Refused("output: inside a git repository (outcomes live outside it, D12)")
        protectedReason(path)?.let { throw Refused("output: the path names a protected set ($it); write it elsewhere") }
        protectedReason(target)?.let { throw Refused("output: the path names a protected set ($it); write it elsewhere") }
        if (input != null) {
            val inFolder = try { input.toRealPath().parent } catch (e: Exception) { input.toAbsolutePath().normalize().parent }
            if (inFolder != null && inFolder == realParent) {
                throw Refused("output: in the input's own folder (a .tsv there is read as exam sentences); write it elsewhere")
            }
        }
        if (Files.exists(target, LinkOption.NOFOLLOW_LINKS) || Files.isSymbolicLink(target)) {
            throw Refused("output: it already exists (never overwritten; a link is not followed); choose a new name")
        }
        return target
    }

    /** Creates [target] as a NEW file (never over anything), mode 0600 where the file system has modes, and writes [data]. */
    fun writeNew(target: Path, data: ByteArray) {
        val opts: Set<OpenOption> = setOf(StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS)
        val channel = try {
            try {
                Files.newByteChannel(target, opts, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")))
            } catch (e: UnsupportedOperationException) {
                Files.newByteChannel(target, opts)
            }
        } catch (e: FileAlreadyExistsException) {
            throw Refused("output: it already exists (never overwritten; a link is not followed); choose a new name")
        } catch (e: Exception) {
            throw Refused("output: cannot be created")
        }
        try {
            channel.use { ch ->
                val buf = ByteBuffer.wrap(data)
                while (buf.hasRemaining()) ch.write(buf)
            }
        } catch (e: Exception) {
            try { Files.deleteIfExists(target) } catch (_: Exception) { }
            throw Refused("output: could not be written; the partial file was removed")
        }
    }

    /** The counts a run prints: never a sentence, a name or an amount. */
    fun summary(rows: List<OutRow>, inHash: String, outHash: String): String {
        return listOf(
            "input sha256: $inHash",
            "outcomes sha256: $outHash",
            "rows: ${rows.size}",
            "rows per outcome: " + OUTCOMES.joinToString(", ") { o -> "$o ${rows.count { it.outcome == o }}" },
            "role: " + rows.map { it.role }.distinct().joinToString(","),
            "wrote YES: ${rows.count { it.wrote }}",
            "figure_shown YES: ${rows.count { it.figureShown }}"
        ).joinToString("\n")
    }
}
