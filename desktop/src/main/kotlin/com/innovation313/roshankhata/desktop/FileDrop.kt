package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.awtTransferable
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable
import java.io.File

/**
 * A file dropped on the window (22 Dec 2026): a list opens the import's own preview, a backup the restore's own question, as
 * if chosen with their buttons; nothing is imported or restored by the drop itself. What the file is, is read from its
 * first bytes: a backup sent through WhatsApp ends in .txt, and a picture renamed .csv is not a list.
 */
internal object FileDrop {
    enum class Kind { LIST, BACKUP, UNKNOWN }

    /** [name] with the file's first bytes ([head]). */
    fun kindOf(name: String, head: ByteArray): Kind {
        val ext = name.substringAfterLast('.', "").lowercase()
        // "RKX1" / "RKX2" ([com.innovation313.roshankhata.data.BackupSeal]): a locked backup.
        if (head.size >= 4 && head[0] == 'R'.code.toByte() && head[1] == 'K'.code.toByte() && head[2] == 'X'.code.toByte() && head[3] in '1'.code.toByte()..'2'.code.toByte()) return Kind.BACKUP
        // A list may be UTF-16, so its bytes are not judged here: the import says what it cannot read. An Excel file goes there too, to be told how to save it.
        if (ext == "csv" || ext == "xlsx" || ext == "xls") return Kind.LIST
        // A plain backup is one JSON object, after a mark an editor may have put first.
        val text = String(head, Charsets.UTF_8).removePrefix("\uFEFF").trimStart()
        return if (text.startsWith("{") && '\u0000' !in text) Kind.BACKUP else Kind.UNKNOWN
    }

    fun kindOf(file: File): Kind =
        if (!file.isFile) Kind.UNKNOWN
        else runCatching { file.inputStream().use { kindOf(file.name, it.readNBytes(64)) } }.getOrDefault(Kind.UNKNOWN)

    /** The files of a drop; empty when it carried none (a word dragged from a browser). */
    fun files(t: Transferable): List<File> =
        if (!t.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) emptyList()
        else runCatching { (t.getTransferData(DataFlavor.javaFileListFlavor) as? List<*>).orEmpty().filterIsInstance<File>() }.getOrDefault(emptyList())
}

/** The page takes files dropped from Explorer while [open] says so (no question or form is on screen). */
@OptIn(ExperimentalFoundationApi::class, ExperimentalComposeUiApi::class)
@Composable
internal fun Modifier.takesFiles(open: () -> Boolean, onFiles: (List<File>) -> Unit): Modifier {
    val may by rememberUpdatedState(open)
    val take by rememberUpdatedState(onFiles)
    val target = remember {
        object : DragAndDropTarget {
            override fun onDrop(event: DragAndDropEvent): Boolean {
                if (!may()) return false
                val files = FileDrop.files(event.awtTransferable)
                if (files.isEmpty()) return false
                take(files)
                return true
            }
        }
    }
    return dragAndDropTarget(shouldStartDragAndDrop = { e -> e.awtTransferable.isDataFlavorSupported(DataFlavor.javaFileListFlavor) }, target = target)
}
