package com.innovation313.roshankhata

import android.app.Activity
import android.content.Intent
import android.os.Looper
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.innovation313.roshankhata.data.BusinessProfile
import com.innovation313.roshankhata.data.JobDraft
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.ShopTool
import com.innovation313.roshankhata.data.ShopTools
import com.innovation313.roshankhata.data.get
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/** Schema 47 on the phone: the job page opens, and "Make the bill" brings the card's lines and its advance to the counter. Invented names. */
@RunWith(AndroidJUnit4::class)
class JobsOnPhoneTest {
    private val app = ApplicationProvider.getApplicationContext<android.app.Application>()

    /** The main thread's work and the background reads it waits for. */
    private fun settle(done: () -> Boolean = { false }) {
        repeat(60) { shadowOf(Looper.getMainLooper()).idle(); if (done()) return; Thread.sleep(50) }
    }

    @Test
    fun `the job page opens over a book with a card`() {
        runBlocking { JobDraft().apply { item = "Ceiling fan"; name = "Waqas" }.save(KhataDatabase.get(app).khataDao()) }
        ActivityScenario.launch<JobsActivity>(Intent(app, JobsActivity::class.java)).use { s ->
            settle()
            s.onActivity { a -> assertFalse((a as Activity).isFinishing) }
        }
    }

    @Test
    fun `the counter opens with the job's lines and asks only for what the advance leaves`() {
        val id = runBlocking {
            JobDraft().apply { item = "Samsung A15"; name = "Bilal"; advance = "500"; ticket.addFree("Labour").rate = "900" }.save(KhataDatabase.get(app).khataDao())
        }
        ActivityScenario.launch<CounterSaleActivity>(Intent(app, CounterSaleActivity::class.java).putExtra(JobsActivity.EXTRA_JOB, id)).use { s ->
            var draft: com.innovation313.roshankhata.data.CounterDraft? = null
            s.onActivity { a -> draft = ViewModelProvider(a)[CounterSaleActivity.TicketHolder::class.java].draft }
            settle { draft!!.lines.isNotEmpty() }
            assertEquals(listOf("Labour"), draft!!.lines.map { it.name })
            assertEquals(id, draft!!.heldId)
            assertEquals(400.0, draft!!.toCollect, 0.0)
        }
    }

    @Test
    fun `Home knows the tools without the book, and learns the owner's switch`() = runBlocking {
        val dao = KhataDatabase.get(app).khataDao()
        ShopTools.set(dao, ShopTool.COMMISSION, true)
        BusinessProfile.refreshTools(app, dao)
        assertTrue(ShopTool.COMMISSION in BusinessProfile.tools(app))
        ShopTools.set(dao, ShopTool.COMMISSION, false)
        assertTrue("a change is told", BusinessProfile.refreshTools(app, dao))
        assertFalse(ShopTool.COMMISSION in BusinessProfile.tools(app))
    }
}
