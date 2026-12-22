package com.innovation313.roshankhata.data

import java.io.File
import java.lang.reflect.Proxy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** A transfer whose window is closed midway puts the goods back (W2-02, 22 Dec 2026): the other shop gained 20 and this one still
 * showed them, because the step back was itself cancelled. */
class StockTransferCancelTest {

    @Test
    fun `cancelled between the two books, the first is put right`() = moneyBook { a, _ ->
        moneyBook { b, _ ->
            val dap = a.product("DAP")
            var sending: Job? = null
            // The other book has the goods; then the dialog closes, and the sending book's write is cancelled with it.
            val gone = Proxy.newProxyInstance(KhataDao::class.java.classLoader, arrayOf(KhataDao::class.java)) { _, m, _ ->
                check(m.name == "transferStock") { m.name }
                sending!!.cancel()
                throw CancellationException("the dialog was closed")
            } as KhataDao
            val line = StockTransfer.Line(a.productById(dap)!!, 20.0)
            val job = CoroutineScope(Dispatchers.Default).launch {
                sending = coroutineContext[Job]
                StockTransfer.send(gone, b, listOf(line), "A", "B")
            }
            job.join()
            assertEquals("in and out again", listOf(20.0, -20.0), b.allAdjustmentsForBackup().map { it.quantity })
        }
    }

    @Test
    fun `the step back is not to be cancelled`() {
        val src = File("src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/StockTransfer.kt").readText()
        assertTrue(Regex("""catch \(e: Exception\) \{[^}]*withContext\(kotlinx\.coroutines\.NonCancellable\)""").containsMatchIn(src))
    }
}
