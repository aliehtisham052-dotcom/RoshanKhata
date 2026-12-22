package com.innovation313.roshankhata.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** BC-2203 on the phone: a restore lets go of the open shop's half-typed forms, and of no other shop's. */
class DraftsAfterRestoreTest {
    private val keys = listOf("counter_ticket_owner", "counter_ticket_12", "order_draft", "counter_ticket_owner_b3", "count_draft_b3", "order_draft_b13")

    @Test
    fun `each shop's own`() {
        assertEquals(listOf("counter_ticket_owner", "counter_ticket_12", "order_draft"), PrefsDraftKeep.ownKeys(keys, 1L))
        assertEquals(listOf("counter_ticket_owner_b3", "count_draft_b3"), PrefsDraftKeep.ownKeys(keys, 3L))
        assertEquals(listOf("order_draft_b13"), PrefsDraftKeep.ownKeys(keys, 13L))
    }
}
