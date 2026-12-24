package com.innovation313.roshankhata.ui

import android.content.DialogInterface
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ListView
import androidx.appcompat.app.AlertDialog
import androidx.test.core.app.ApplicationProvider
import com.innovation313.roshankhata.data.Access
import com.innovation313.roshankhata.data.BookSettings
import com.innovation313.roshankhata.data.KhataDao
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.Role
import com.innovation313.roshankhata.data.Staff
import com.innovation313.roshankhata.data.get
import kotlinx.coroutines.runBlocking
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowDialog

/** A counter phone with a cashier signed in and an owner's PIN set, and hands to answer the PIN sheet with (made-up people). */
internal object PinDesk {

    const val PIN = "482915"

    val dao: KhataDao get() = KhataDatabase.get(ApplicationProvider.getApplicationContext()).khataDao()

    fun cashier() = Staff(id = 7, name = "Hina", monthlySalary = 0.0, role = Role.CASHIER)

    fun open() {
        AccessUi.install(ApplicationProvider.getApplicationContext())
        Access.switchCounterMode(true)
        runBlocking { Access.setOwnerPin(dao, PIN) }
        Access.signIn(cashier())
    }

    fun close() {
        Access.switchCounterMode(false)
        Access.signOut()
        forgetPin()
    }

    /** The app's one open book outlives a test, so a PIN set in it does too: OwnerPinOnceTest found one and asked nothing. */
    fun forgetPin() = runBlocking { BookSettings.OWNER_PIN_KEYS.forEach { dao.dropSetting(it) } }

    /** Lets the background and main threads run until [what], at most five seconds. */
    fun settle(what: () -> Boolean = { false }, millis: Int = 5000) {
        repeat(millis / 10) {
            shadowOf(Looper.getMainLooper()).idle()
            if (what()) return
            Thread.sleep(10)
        }
    }

    fun dialogs(): Int = ShadowDialog.getShownDialogs().size

    private fun latest() = ShadowDialog.getLatestDialog() as AlertDialog

    /** The sheet that lists who may allow it, opened after [before] dialogs: the owner's row, then [pin]. */
    fun ownerTypes(before: Int, pin: String = PIN) {
        settle({ dialogs() > before })
        // The list as it is drawn (23 Dec 2026, BC-3200): asked for by listView, it was there to a test and on no screen.
        val list = find<ListView>(latest().window!!.decorView)!!
        val first = list.headerViewsCount
        list.performItemClick(null, first, list.adapter.getItemId(first))
        settle({ dialogs() > before + 1 })
        val ask = latest()
        find<EditText>(ask.window!!.decorView)!!.setText(pin)
        ask.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
    }

    /** The sheet closed with Cancel. */
    fun nobodyAllows(before: Int) {
        settle({ dialogs() > before })
        latest().getButton(DialogInterface.BUTTON_NEGATIVE).performClick()
        settle(millis = 200)
    }

    private inline fun <reified V : View> find(root: View): V? {
        val left = ArrayDeque(listOf(root))
        while (left.isNotEmpty()) {
            val v = left.removeFirst()
            if (v is V) return v
            if (v is ViewGroup) for (i in 0 until v.childCount) left.add(v.getChildAt(i))
        }
        return null
    }
}
