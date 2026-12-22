package com.innovation313.roshankhata.ui

import android.app.Activity
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.innovation313.roshankhata.data.Access
import com.innovation313.roshankhata.data.BalancePrivacy
import com.innovation313.roshankhata.data.KhataDao
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.get
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The shop's totals on a counter (H4-13, the owner's yes 22 Dec 2026): a cashier sees dots on Home, in the khata's two
 * boxes and in the cashbook. The rule is [BalancePrivacy.figuresOpen]; this asks the PIN for one look.
 */
object FiguresGate {

    /** The eye: the owner's own switch; a cashier's look, after a PIN, until he leaves the screen or taps it shut. */
    fun eye(activity: ComponentActivity, paint: () -> Unit) {
        when {
            Access.can(Access.Permission.REPORTS) -> { BalancePrivacy.toggle(activity); paint() }
            BalancePrivacy.figuresOpen() -> { BalancePrivacy.takeBack(); paint() }
            // The book is opened off the main thread: Home may still be waiting for it (the C2 follow-up, 2 Dec 2026).
            else -> activity.lifecycleScope.launch {
                val dao = withContext(Dispatchers.IO) { KhataDatabase.get(activity).khataDao() }
                look(activity, dao, paint)
            }
        }
    }

    /** [then] now where the totals may be read, else after a manager's or the owner's PIN. */
    fun look(activity: Activity, dao: KhataDao, then: () -> Unit) {
        if (BalancePrivacy.figuresOpen()) { then(); return }
        AccessUi.allowed(activity, dao, Access.Permission.REPORTS, AccessUi.what(activity, Access.Permission.REPORTS)) {
            BalancePrivacy.lend()
            then()
        }
    }
}
