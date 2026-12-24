package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.Counter
import com.innovation313.roshankhata.data.CounterDraft
import com.innovation313.roshankhata.data.KhataDao
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/*
 * The counter's writes, apart from its page (23 Dec 2026, R6a-01 to 03): the page may be left in the middle of one, and what
 * follows a write must never decide whether it happened.
 */

/**
 * [write], then [onWritten] at once, then [read]. Only [write] decides: a read that fails after it (an antivirus holds the
 * file a moment) gives null, never a failure. One block held all three, so a sale in the book was called "not saved", stayed
 * on the till and was sold a second time by the next F12 (BC-3300).
 */
internal suspend fun <T> writtenThenRead(write: suspend () -> Long, onWritten: suspend () -> Unit, read: suspend (Long) -> T): Result<T?> {
    val id = try { write() } catch (e: CancellationException) { throw e } catch (e: Throwable) { return Result.failure(e) }
    onWritten()
    return Result.success(try { read(id) } catch (e: CancellationException) { throw e } catch (e: Throwable) { DeskKit.note("After a sale", e); null })
}

/**
 * The open ticket parked: the book takes it and the till lets it go, both or neither (BC-3301). Run it where a page that is
 * left cannot cut it short; between the two the same bill was held AND on the till. [posting] marks the bill on the disk as
 * being written, so a power cut in this moment does not offer it twice (R6a-06).
 */
internal suspend fun parkTicket(dao: KhataDao, draft: CounterDraft, ticket: Counter.Ticket, posting: () -> Unit): Result<Unit> = try {
    withContext(Dispatchers.IO) { posting(); Counter.hold(dao, ticket) }
    withContext(Dispatchers.Main) { draft.clearAfter(ticket) }
    Result.success(Unit)
} catch (e: CancellationException) {
    throw e
} catch (e: Throwable) {
    Result.failure(e)
}
