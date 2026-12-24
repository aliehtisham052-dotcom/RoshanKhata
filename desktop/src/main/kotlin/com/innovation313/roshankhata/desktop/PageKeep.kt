package com.innovation313.roshankhata.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry

/**
 * What stood open on the page when App Lock or the counter's sign-in took it away (23 Dec 2026, R6a-17, BC-3310): a 14-line
 * supplier bill, an invoice, a day's count went without a word; only the entry form ([EntryKeep]) and the counter's bill were
 * kept. Nothing of the page is drawn or run behind the lock, as before: what the forms hold (every `rememberSaveable` of the
 * page) is laid by here, in memory only, under the person who typed it, and put back when that same person is in again.
 * Somebody else gets a page of his own and never sees it. One per open business; a restored book drops it ([forget]).
 */
internal class PageKeep {
    private val laidBy = HashMap<String, Map<String, List<Any?>>>()
    private val typing = HashSet<String>()

    /**
     * The page as [person] comes in to it ([CounterJournal.signedIn]: "" is the owner), and laid by under whoever was in as it
     * went ([leftBy]). A sign-in that changes with the page in sight changes nothing on it, as before.
     */
    @Composable
    fun Page(person: String, leftBy: () -> String, content: @Composable () -> Unit) {
        val registry = remember { SaveableStateRegistry(take(person)) { true } }
        CompositionLocalProvider(LocalSaveableStateRegistry provides registry, content = content)
        DisposableEffect(registry) { onDispose { layBy(leftBy(), registry.performSave()) } }
    }

    fun take(person: String): Map<String, List<Any?>>? { typing -= person; return laidBy.remove(person) }

    fun layBy(person: String, held: Map<String, List<Any?>>) { laidBy[person] = held }

    /** Said as the lock comes down, while the forms still answer: [person] has typing on the page. */
    fun typed(person: String, any: Boolean) { if (any) typing += person else typing -= person }

    /** Whether anybody's typing waits behind the lock: closing asks about it. */
    val anyTyped: Boolean get() = typing.isNotEmpty()

    /** The book under the forms was replaced: their customers and rows are numbers of the book that is gone. */
    fun forget() { laidBy.clear(); typing.clear() }
}
