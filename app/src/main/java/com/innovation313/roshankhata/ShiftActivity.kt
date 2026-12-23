package com.innovation313.roshankhata

import android.os.Bundle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.platform.ComposeView
import com.google.android.material.appbar.MaterialToolbar
import com.innovation313.roshankhata.data.AndroidWords
import com.innovation313.roshankhata.data.BalancePrivacy
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.get
import com.innovation313.roshankhata.screens.RoshanTheme
import com.innovation313.roshankhata.screens.ShiftScreen
import com.innovation313.roshankhata.ui.AccessUi
import com.innovation313.roshankhata.ui.FiguresGate
import com.innovation313.roshankhata.words.ProvideWords

/**
 * Shifts at the counter (21 Oct 2026): the shared [ShiftScreen] — open the
 * shift with the float, close it with the cash counted, the hours on the
 * clock. Opened from the counter's menu; whoever is signed in sees their own,
 * the owner and a manager everyone's. A cashier's figures are dots until a PIN shows them for one look ([FiguresGate], as
 * the shop's totals, H4-13), which ends as the screen is left or the counter locks.
 */
class ShiftActivity : BaseActivity() {
    private var lent by mutableStateOf(false)
    private var removeLock: (() -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_shift)
        com.innovation313.roshankhata.ui.ScreenInsets.on(this)
        findViewById<MaterialToolbar>(R.id.toolbar).setNavigationOnClickListener { finish() }
        val dark = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        val words = AndroidWords(this)
        val dao = KhataDatabase.get(this).khataDao()
        findViewById<ComposeView>(R.id.shiftCompose).setContent {
            RoshanTheme(dark = dark, phone = true) { ProvideWords(words) { ShiftScreen(dao, Modifier.fillMaxSize(), lent = lent, onLook = { FiguresGate.look(this, dao) { lent = true } }) } }
        }
        removeLock = AccessUi.onLock { shut() }
    }

    private fun shut() { BalancePrivacy.takeBack(); lent = false }

    override fun onPause() {
        shut()
        super.onPause()
    }

    override fun onDestroy() {
        removeLock?.invoke(); removeLock = null
        super.onDestroy()
    }
}
