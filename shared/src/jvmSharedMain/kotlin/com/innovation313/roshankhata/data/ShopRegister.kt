package com.innovation313.roshankhata.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * How the phone's list of shops is written and read back (23 Dec 2026, R5a-18). One row that cannot be read used to answer "one
 * shop" for the whole list, and the next shop added or renamed wrote that answer over it: the other books lay on the disk with no
 * way to them. Now only the unreadable row is left out, and [Read.damaged] tells the writer to keep the old text aside first.
 */
object ShopRegister {

    class Row(val id: Long, val name: String?, val file: String)

    /** [damaged]: something in the text was not read, so it must not be written over without a copy. */
    class Read(val rows: List<Row>, val damaged: Boolean)

    fun read(raw: String?, firstFile: String): Read {
        val first = Row(1L, null, firstFile)
        if (raw == null) return Read(listOf(first), damaged = false)
        val arr = try { JSONArray(raw) } catch (e: Exception) { return Read(listOf(first), damaged = true) }
        val rows = ArrayList<Row>(arr.length())
        var damaged = false
        for (i in 0 until arr.length()) {
            val row = try {
                val o = arr.getJSONObject(i)
                Row(o.getLong("id"), o.optString("name").takeIf { it.isNotBlank() }, o.getString("file"))
            } catch (e: Exception) { null }
            // The same number or book twice is one shop: two rows on one file would mix two shops.
            if (row == null || row.file.isBlank() || rows.any { it.id == row.id || it.file == row.file }) damaged = true else rows += row
        }
        // The first shop's book is on every phone and never leaves the list.
        if (rows.none { it.file == firstFile }) { damaged = true; rows.removeAll { it.id == 1L }; rows.add(0, first) }
        return Read(rows, damaged)
    }

    fun write(rows: List<Row>): String =
        JSONArray().also { arr -> rows.forEach { arr.put(JSONObject().put("id", it.id).put("name", it.name ?: "").put("file", it.file)) } }.toString()

    /** The highest shop number among [files]' names: a book off the list still keeps its number, so no new shop opens it. */
    fun highestIn(files: Collection<String>): Long =
        files.mapNotNull { BOOK.matchEntire(it)?.groupValues?.get(1)?.toLongOrNull() }.maxOrNull() ?: 0L

    private val BOOK = Regex("""roshan_khata_b([0-9]+)\.db""")
}
