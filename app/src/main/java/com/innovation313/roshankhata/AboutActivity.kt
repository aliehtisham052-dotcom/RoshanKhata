package com.innovation313.roshankhata

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.platform.ComposeView
import androidx.core.graphics.drawable.toBitmap
import com.innovation313.roshankhata.screens.AboutScreen
import com.innovation313.roshankhata.screens.LicencesScreen
import com.innovation313.roshankhata.screens.RoshanTheme
import com.innovation313.roshankhata.words.ProvideWords
import android.widget.Toast
import com.google.android.material.appbar.MaterialToolbar
import com.innovation313.roshankhata.data.ProblemReport

/**
 * About: what this is, where the data lives, and who is answerable for it.
 *
 * The privacy line sits above the fold rather than behind a link, because it
 * is the question a shopkeeper asks before trusting a ledger to a phone. The
 * full policy is a tap away for anyone who wants the long version — and Play
 * requires it to be reachable, which a link inside the app satisfies.
 */
class AboutActivity : BaseActivity() {

    private var showLicences: (Boolean) -> Unit = {}
    private var licencesOpen: () -> Boolean = { false }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_LICENCES, licencesOpen())
    }

    private fun bigBook(seed: Boolean) {
        val toast = android.widget.Toast.makeText(this, if (seed) "Seeding…" else "Removing…", android.widget.Toast.LENGTH_SHORT)
        toast.show()
        lifecycleScope.launch {
            val started = android.os.SystemClock.elapsedRealtime()
            // A book that syncs is refused (BigBookSeed), a full disk fails: said, never a crash.
            val n = try {
                Result.success(kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    if (seed) com.innovation313.roshankhata.data.BigBook.seed(this@AboutActivity)
                    else { com.innovation313.roshankhata.data.BigBook.clear(this@AboutActivity); 0 }
                })
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                Result.failure(e)
            }
            val secs = (android.os.SystemClock.elapsedRealtime() - started) / 1000
            android.widget.Toast.makeText(
                this@AboutActivity,
                n.fold(
                    { if (seed) "Seeded $it customers in ${secs}s" else "Seeded book removed in ${secs}s" },
                    { "Not done: " + (it.message ?: it.javaClass.simpleName) }
                ),
                android.widget.Toast.LENGTH_LONG
            ).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_about)

        // Edge-to-edge, the mechanism proven on the Home screen.
        com.innovation313.roshankhata.ui.ScreenInsets.on(this)

        // The licences page stands in About's place: the arrow and Back return to About first (23 Dec 2026).
        val toolbar = findViewById<MaterialToolbar>(R.id.toolbar)
        val licences = androidx.compose.runtime.mutableStateOf(savedInstanceState?.getBoolean(STATE_LICENCES) == true)
        val back = object : androidx.activity.OnBackPressedCallback(false) {
            override fun handleOnBackPressed() = showLicences(false)
        }
        showLicences = { on ->
            licences.value = on
            back.isEnabled = on
            toolbar.setTitle(if (on) R.string.licences_title else R.string.about_us)
        }
        onBackPressedDispatcher.addCallback(this, back)
        toolbar.setNavigationOnClickListener { if (licences.value) showLicences(false) else finish() }
        licencesOpen = { licences.value }
        showLicences(licences.value)

        // The page is the shared Compose screen; the toolbar and the insets stay
        // the phone's, as on every other screen.
        val icon = androidx.core.content.ContextCompat.getDrawable(this, R.mipmap.ic_launcher)!!
            .toBitmap(216, 216).asImageBitmap()
        val dark = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        // A debug build's door to the big book (P0, 7 Oct): seven taps on the
        // version line write ten thousand seeded customers, so the app can be
        // felt at that size on a real phone; seven more take them out. A Play
        // build has no such door — the taps do nothing there.
        var taps = 0
        val versionTap: (() -> Unit)? = if (!BuildConfig.DEV_TOOLS) null else {
            {
                taps++
                if (taps >= 7) {
                    taps = 0
                    // The phone test pack first (2 Dec 2026): its screen is only in the dev and debug APKs (app/src/devtools),
                    // so it is opened by name and the Play build, where this door does not exist, never refers to it.
                    val tools = arrayOf(
                        getString(R.string.phone_pack_title),
                        "Seed big book (${com.innovation313.roshankhata.data.BigBook.CUSTOMERS} customers x ${com.innovation313.roshankhata.data.BigBook.ENTRIES_EACH} entries)",
                        "Remove the seeded big book"
                    )
                    com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                        .setTitle("Debug tools")
                        .setItems(tools) { _, which ->
                            when (which) {
                                0 -> openPhonePack()
                                1 -> bigBook(seed = true)
                                else -> bigBook(seed = false)
                            }
                        }
                        .setNeutralButton(R.string.cancel, null)
                        .show()
                }
            }
        }
        val words = com.innovation313.roshankhata.data.AndroidWords(this)
        findViewById<ComposeView>(R.id.aboutCompose).setContent {
            RoshanTheme(dark = dark, phone = true) {
                ProvideWords(words) {
                    if (licences.value) LicencesScreen(computer = false)
                    else AboutScreen(
                        icon = BitmapPainter(icon),
                        versionName = BuildConfig.VERSION_NAME,
                        supportEmail = ProblemReport.SUPPORT_EMAIL,
                        onPrivacyPolicy = { openPrivacyPolicy() },
                        onVersionTap = versionTap,
                        onLicences = { showLicences(true) }
                    )
                }
            }
        }
    }

    /** The phone test pack (dev and debug APKs only; docs/phone-pack-02dec2026.md). A build without it says so. */
    private fun openPhonePack() {
        try {
            startActivity(Intent().setClassName(this, PHONE_PACK))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, "The phone test is not in this build", Toast.LENGTH_LONG).show()
        }
    }

    private fun openPrivacyPolicy() {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_POLICY_URL)))
        } catch (e: ActivityNotFoundException) {
            // No browser. Rare, but a button that silently does nothing is
            // worse than one that says why.
            Toast.makeText(this, getString(R.string.no_browser, PRIVACY_POLICY_URL), Toast.LENGTH_LONG).show()
        }
    }

    companion object {
        private const val STATE_LICENCES = "licences"

        /** The pack's screen, by name: the class exists only in the dev and debug APKs (app/src/devtools). */
        private const val PHONE_PACK = "com.innovation313.roshankhata.devtools.PhoneBudgetActivity"

        /**
         * Published from the repo's docs/ folder via GitHub Pages. Play requires
         * a policy at a stable, publicly reachable address; this is that address.
         */
        private const val PRIVACY_POLICY_URL =
            "https://aliehtisham052-dotcom.github.io/RoshanKhata/privacy-policy.html"
    }
}
