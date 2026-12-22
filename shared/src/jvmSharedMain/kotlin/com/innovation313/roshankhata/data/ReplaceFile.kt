package com.innovation313.roshankhata.data

import java.io.File
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * [tmp] moved onto [target], taking the place of a file that is already there.
 *
 * File.renameTo does this on Android (Linux) but fails on Windows when [target] exists, which left the old picture or
 * PDF unchanged with no error (CI, 22 Dec 2026: "not renamed: sig_7.png"). The move is atomic where the disk allows it;
 * where it does not, it still replaces. Throws [IOException] when it cannot; [tmp] is then left for the caller to delete.
 */
internal fun replaceFile(tmp: File, target: File) {
    try {
        Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    } catch (_: AtomicMoveNotSupportedException) {
        Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
    }
}
