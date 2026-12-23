package com.innovation313.roshankhata.lab

import android.content.Context
import com.innovation313.roshankhata.data.HudhudLabList
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * "Maine kya poocha": what the owner asked in Khata Lab, how each reader took it, and his own mark. One small file in this app's private
 * folder and nowhere else; it leaves the phone only when he presses Copy and pastes it himself. ONLY in the lab build.
 */
object LabLog {

    private fun file(c: Context) = File(File(c.applicationContext.filesDir, "lab").apply { mkdirs() }, "asked.tsv")

    fun rows(c: Context): List<String> = synchronized(this) { runCatching { file(c).readLines().filter { it.isNotBlank() } }.getOrDefault(emptyList()) }

    private fun write(c: Context, rows: List<String>) {
        val f = file(c)
        val part = File(f.path + ".part")
        part.writeText(rows.joinToString("\n"))
        if (!part.renameTo(f)) { f.delete(); part.renameTo(f) }
    }

    fun add(c: Context, t: LabReader.Turn): Int = synchronized(this) {
        val (rows, id) = HudhudLabList.added(rows(c), SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date()), t.heard, t.today, t.by, t.model, t.seconds, t.why.name)
        write(c, rows)
        id
    }

    fun mark(c: Context, id: Int, right: Boolean) = synchronized(this) { write(c, HudhudLabList.marked(rows(c), id, right)) }
    fun clear(c: Context) = synchronized(this) { file(c).delete() }
}
