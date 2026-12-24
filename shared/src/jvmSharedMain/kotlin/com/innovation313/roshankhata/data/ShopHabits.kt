package com.innovation313.roshankhata.data

import org.json.JSONObject

/**
 * What a phone remembers beside the book, carried in the owner's own backup since 22 Dec 2026 (RK-030, the owner's yes):
 * who was reminded and when, and the choices made on the invoice, card, poster and price-list screens. Until then a new
 * phone started with none of it. Never in a copy that leaves the owner's hands (secrets = false), and no file or
 * picture path: a place on one phone means nothing on another.
 *
 * [files]: preference file (one of [FILES], or of [PC_FILES] on the computer) to key to value; a value is its type's letter and its text ("b:true").
 * A shop's own key in a file every shop shares ends in the shop's number, here written [SHOP], so a book restored as
 * another shop finds its own.
 */
data class ShopHabits(val files: Map<String, Map<String, String>> = emptyMap()) {

    fun toJson(): JSONObject = JSONObject().apply {
        files.filterValues { it.isNotEmpty() }.forEach { (name, keys) -> put(name, JSONObject(keys)) }
    }

    companion object {
        const val LADDER = "reminder_ladder"
        const val REMINDED = "reminder_log"
        const val SENT = "send_log"
        /** Emptied by a restore before these are written: they are of the book that was replaced. */
        val HISTORY = listOf(LADDER, REMINDED, SENT)
        /** Kept per shop by file name. */
        val OWN_FILES = HISTORY + listOf("invoice_feature_settings", "biz_card")
        /** One file for every shop, the shop's number at the end of its keys ([BusinessKeys]). */
        val SHARED_FILES = listOf("poster", "rate_list")
        val FILES = OWN_FILES + SHARED_FILES
        /**
         * The computer's own card, poster and invoice choices (23 Dec 2026), under names of their own: its forms are not the
         * phone's, and a phone passes over them, so neither device's choices come back over the other's.
         */
        const val PC_CARD = "pc_card"
        const val PC_POSTER = "pc_poster"
        const val PC_INVOICE = "pc_invoice"
        val PC_FILES = listOf(PC_CARD, PC_POSTER, PC_INVOICE)
        const val SHOP = "#"
        /**
         * [copy]'s history laid over [here]'s: for each customer the later reminder stays, so a book pulled again from the
         * other device never takes back what was sent since. (A restore of ANOTHER book empties [here] first on the phone.)
         * The send list is one key holding many marks ([SENT]): the marks of both are kept (23 Dec 2026, R5a-16; the copy's were dropped).
         */
        fun laid(here: Map<String, String>, copy: Map<String, String>): Map<String, String> = here + copy.mapNotNull { (k, v) ->
            val ours = marks(here[k]); val theirs = marks(v)
            if (ours.isEmpty() || theirs.isEmpty()) null
            else k to "s:" + HudhudSendLog.encode((ours + theirs).distinct().sortedBy { it.at }.takeLast(HudhudSendLog.MAX_MARKS))
        } + copy.filter { (k, v) ->
            fun at(text: String?): Long = when (val x = text?.let(::decode)) {
                is String -> ReminderLadder.decode(x)?.lastAt ?: 0L
                is Long -> x
                else -> -1L
            }
            here[k] == null || at(v) > at(here[k])
        }

        private fun marks(text: String?): List<SentMark> = (text?.let(::decode) as? String)?.let(HudhudSendLog::decode).orEmpty()

        private const val MAX_TEXT = 200_000

        fun of(o: JSONObject?): ShopHabits? = o?.let {
            ShopHabits((FILES + PC_FILES).mapNotNull { name ->
                val keys = it.optJSONObject(name) ?: return@mapNotNull null
                name to keys.keys().asSequence().toList().mapNotNull { k ->
                    (keys.opt(k) as? String)?.takeIf { v -> v.length <= MAX_TEXT && decode(v) != null }?.let { v -> k to v }
                }.toMap()
            }.toMap())
        }

        /** Null for a kind of value that is not carried, or a place on this phone. */
        fun encode(v: Any?): String? = when (v) {
            is Boolean -> "b:$v"
            is Int -> "i:$v"
            is Long -> "l:$v"
            is String -> if (v.startsWith("/") || "content://" in v || "file:" in v || "/data/" in v) null else "s:$v"
            else -> null
        }

        fun decode(text: String): Any? {
            val v = text.drop(2)
            return when (text.take(2)) {
                "b:" -> v.toBooleanStrictOrNull()
                "i:" -> v.toIntOrNull()
                "l:" -> v.toLongOrNull()
                "s:" -> v
                else -> null
            }
        }

        /** [key] of a shared file as the copy names it: null when it is another shop's. */
        fun carried(key: String, shop: Long): String? = when {
            key.endsWith("_$shop") -> key.removeSuffix("$shop") + SHOP
            Regex("_\\d+$").containsMatchIn(key) -> null
            else -> key
        }

        fun back(key: String, shop: Long): String = if (key.endsWith("_$SHOP")) key.removeSuffix(SHOP) + shop else key
    }
}
