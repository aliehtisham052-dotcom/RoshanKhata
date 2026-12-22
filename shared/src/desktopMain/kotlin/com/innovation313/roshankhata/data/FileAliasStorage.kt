package com.innovation313.roshankhata.data

import java.io.File

/**
 * The computer's [AliasStorage] (plan section 15.5, 14 Dec 2026): one small text file per shop, beside its settings file, in
 * [AliasBook.encode]'s form. Written whole, forced to the disk and swapped in one step ([FileReplace.withoutBak]), so a power
 * cut leaves the old list or the new one, never half of either; no .bak, so a word the owner removed is
 * not kept in one. Nothing here leaves the computer.
 */
class FileAliasStorage(private val file: File) : AliasStorage {

    override fun read(): String = if (file.isFile) file.readText(Charsets.UTF_8) else ""

    override fun write(text: String) {
        file.parentFile?.mkdirs()
        val tmp = File(file.path + ".tmp")
        tmp.writeText(text, Charsets.UTF_8)
        FileReplace.withoutBak(tmp, file)
    }
}
