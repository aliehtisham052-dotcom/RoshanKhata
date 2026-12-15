package com.innovation313.roshankhata.data

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * D18 (the owner's decision of 13 Dec 2026, decisions D15-17; built 15 Dec 2026, batch F1): the backup's state is the owner's, as the Backup screen
 * is (Access.OWNER_ONLY holds BACKUP). The backup card (F105) and the book card's last-backup line are told to the owner only; a manager and a
 * cashier get the owner-only refusal used for the Staff screen and the profile's private part, and no chip offers them the question. Held on
 * the TEXT of the code (plain Kotlin); the real-database test is AnswerFiguresSettingsTest.theBackupIsToldToTheOwnerAlone (CI only).
 */
class BackupOwnerOnlyRuleTest {

    private fun file(rel: String): String {
        val f = generateSequence(File(".").absoluteFile) { it.parentFile }.map { File(it, rel) }.first { it.isFile }
        return f.readText().replace("\r\n", "\n")
    }

    private val data = "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data"

    @Test fun `the gate is the Backup screen's own permission`() {
        val gate = file("$data/AnswerGate.kt")
        assertTrue(gate.contains("fun backup() = Access.can(Access.Permission.BACKUP)"))
        val access = file("$data/Access.kt")
        assertTrue("BACKUP is the owner's alone", Regex("""OWNER_ONLY = setOf\([^)]*Permission\.BACKUP""").containsMatchIn(access))
    }

    @Test fun `the backup card asks it first and refuses with the owner-only words`() {
        val book = file("$data/AnswerBook.kt")
        val backup = book.substringAfter("private fun backup(context: AnswerEnv): AnswerCard {").substringBefore("\n    }\n")
        val head = backup.lines().take(4).joinToString("\n")
        assertTrue("asked before any reading of a copy's time: $head", head.contains("if (!AnswerGate.backup()) return AnswerFacts.ownerExact(context, label)"))
        val chips = book.substringAfter("fun usualChips(c: AnswerEnv)").substringBefore("fun next(")
        assertTrue(chips.contains("if (AnswerGate.backup()) add(Hudhud.Ask.BackupStatus)"))
        val day = book.substringAfter("suspend fun suggested(c: AnswerEnv, dao: KhataDao)").substringBefore("// ------")
        assertTrue(day.contains("AnswerAlert.Kind.BACKUP_OTHER_PHONE -> if (AnswerGate.backup()) Hudhud.Ask.BackupStatus else null"))
        val owner = book.substringAfter("private fun needsOwner(a: Hudhud.Ask): Boolean").substringBefore("\n    }\n")
        assertTrue("the chips after a card leave it to the owner", owner.contains("Hudhud.Ask.BackupStatus -> true"))
    }

    @Test fun `the book card's last-backup line is the owner's`() {
        val facts = file("$data/AnswerFacts.kt")
        val book = facts.substringAfter("private suspend fun book(c: AnswerEnv, dao: KhataDao, parties: List<PartyWithBalance>): AnswerCard {")
            .substringBefore("\n    }\n")
        assertTrue(book.contains("val backup = if (AnswerGate.backup()) c.lastBackupAt().takeIf { it > 0L } else null"))
        assertTrue(book.contains("if (AnswerGate.backup()) line(c, W.hudhud_l_last_backup"))
    }
}
