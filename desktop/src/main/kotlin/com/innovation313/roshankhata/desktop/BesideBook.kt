package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.KhataDao
import com.innovation313.roshankhata.data.ReattachMap
import java.io.File
import kotlin.coroutines.cancellation.CancellationException

/**
 * What this computer files beside the book by its rows' numbers: the signatures (by entry) and the reminder steps (by
 * customer). A restored book gives those numbers to other rows, so whose each one is, is read before it ([read]) and set
 * right after it ([steps]). One rule for both ways back: a chosen file, and a daily copy, which had neither step until
 * 23 Dec 2026: another customer's signature could show on a receipt, and a customer read as reminded who never was.
 */
internal class BesideBook private constructor(
    private val dao: KhataDao, private val home: File, private val businessId: Long,
    private val signed: Map<Long, String>?, private val people: ReattachMap.Rows?
) {
    /** To be run once the restore is committed, before the profile: it lays the copy's own reminder steps ([com.innovation313.roshankhata.data.ShopHabits]). */
    fun steps(): List<RestoreAfterCommit.Step> = listOfNotNull(
        signed?.let { s -> RestoreAfterCommit.Step("restore signatures") { EntrySignatures.after(dao, home, businessId, s) } },
        people?.let { p ->
            RestoreAfterCommit.Step("restore reminder steps") {
                // Another shop's book altogether: its numbers are other people. The same book put back keeps them (the phone's rule).
                if (!ReattachMap.sameBook(p, peopleOf(dao))) ReminderStore.forget(home, businessId)
            }
        }
    )

    companion object {
        /** Neither reading can stop the restore: one that fails is noted, and its step is left out. */
        suspend fun read(dao: KhataDao, home: File, businessId: Long) = BesideBook(
            dao, home, businessId,
            orNote("restore signatures (before)") { EntrySignatures.before(dao, home, businessId) },
            orNote("restore reminder steps (before)") { peopleOf(dao) }
        )

        /** For a test: what was read, given. */
        internal fun of(dao: KhataDao, home: File, businessId: Long, signed: Map<Long, String>?, people: ReattachMap.Rows?) =
            BesideBook(dao, home, businessId, signed, people)

        internal suspend fun peopleOf(dao: KhataDao) = ReattachMap.Rows(
            emptyMap(),
            dao.allPartiesForBackup().associate { it.id to ReattachMap.Who(it.uid.orEmpty(), ReattachMap.partyKey(it.name, it.phone)) }
        )

        private suspend fun <T : Any> orNote(step: String, read: suspend () -> T): T? = try {
            read()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            RestoreAfterCommit.noteToLog(step, e); null
        }
    }
}
