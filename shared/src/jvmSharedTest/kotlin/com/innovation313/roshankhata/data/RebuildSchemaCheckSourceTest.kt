package com.innovation313.roshankhata.data

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * 21 Dec 2026 review, L5 (BC-1582): rebuilding a book moved aside as damaged took the newest whole daily copy without
 * the schema check the owner's restore makes (Snapshots.canOpen of its user_version), so a copy a newer build wrote
 * could be put in place and Room could not open it. A SOURCE check: the files and Room are the phone's.
 */
class RebuildSchemaCheckSourceTest {
    @Test fun theRebuildSkipsACopyThisBuildCannotOpen() {
        val root = generateSequence(File(".").absoluteFile) { it.parentFile }.firstOrNull { File(it, "app/src/main").isDirectory }
        assumeTrue("the app's sources are not beside this module", root != null)
        val s = File(root, "app/src/main/java/com/innovation313/roshankhata/data/Snapshots.kt").readText().replace("\r\n", "\n")
        val at = s.indexOf("fun rebuildMissingBook(")
        val fn = s.substring(at, s.indexOf("\n    }\n", at))
        val check = fn.indexOf("if (!canOpen(userVersionOf(snap.file))) continue")
        assertTrue("checked for every copy, before it is folded", check in 0 until fn.indexOf("foldedCopy(snap.file, tmp)"))
        // The owner's restore keeps the same check (one rule for both ways a copy is put in place).
        assertTrue(s.contains("if (!canOpen(userVersionOf(snapshot.file))) return RestoreResult.Failed"))
    }
}
