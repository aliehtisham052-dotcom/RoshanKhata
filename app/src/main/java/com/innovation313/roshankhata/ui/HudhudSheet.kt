package com.innovation313.roshankhata.ui

import android.Manifest
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Rect
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.speech.RecognizerIntent
import android.view.Gravity
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.TouchDelegate
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.accessibility.AccessibilityManager
import android.view.animation.LinearInterpolator
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnNextLayout
import androidx.core.widget.NestedScrollView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.withResumed
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.innovation313.roshankhata.BaseActivity
import com.innovation313.roshankhata.PartyDetailActivity
import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.data.Access
import com.innovation313.roshankhata.data.AnswerCard
import com.innovation313.roshankhata.data.AnswerGate
import com.innovation313.roshankhata.data.BalancePrivacy
import com.innovation313.roshankhata.data.Digits
import com.innovation313.roshankhata.data.Hudhud
import com.innovation313.roshankhata.data.HudhudActChoice
import com.innovation313.roshankhata.data.HudhudActing
import com.innovation313.roshankhata.data.HudhudBook
import com.innovation313.roshankhata.data.HudhudChirp
import com.innovation313.roshankhata.data.HudhudFlight
import com.innovation313.roshankhata.data.HudhudFigure
import com.innovation313.roshankhata.data.HudhudGait
import com.innovation313.roshankhata.data.HudhudGate
import com.innovation313.roshankhata.data.HudhudListen
import com.innovation313.roshankhata.data.HudhudLook
import com.innovation313.roshankhata.data.HudhudReply
import com.innovation313.roshankhata.data.HudhudVoiceMode
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.MeantAnswer
import com.innovation313.roshankhata.data.MeantBook
import com.innovation313.roshankhata.data.MeantModel
import com.innovation313.roshankhata.data.MeantPlaces
import com.innovation313.roshankhata.data.MeantRead
import com.innovation313.roshankhata.data.MeantSession
import com.innovation313.roshankhata.data.MeantStore
import com.innovation313.roshankhata.data.PartyWithBalance
import com.innovation313.roshankhata.data.VoiceLanguage
import com.innovation313.roshankhata.data.VoiceQuestion
import com.innovation313.roshankhata.data.get
import com.innovation313.roshankhata.data.quantity
import com.innovation313.roshankhata.data.staffNames
import java.lang.ref.WeakReference
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Hudhud's sheet (12 Nov 2026): the shop's assistant, opened from his bar on Home (and from Insights' microphone,
 * the one other place a question was asked by voice: one way in, NN/g). He stands at the top and acts what he
 * is doing — listening, thinking, speaking, glad, or concerned — beside his name; under him, what he understood, then
 * his answer on a card with the one screen it comes from; the questions he knows as chips; a box and a microphone.
 *
 * Rules kept here:
 *  - Every answer only READS ([HudhudBook]); a figure behind REPORTS is not shown to a cashier.
 *  - What was understood is always shown with the answer ([Hudhud], VoiceQuestion's rule).
 *  - With his voice on (the speaker at the top) he says every answer aloud, however it was asked (13 Nov 2026, the
 *    owner: "jab upar on hai to neeche bhi awaaz aani chahiye"), the whole card and not only its first line
 *    ([HudhudBook.speech]), and "Hear again" says it once more; off, he only writes it. A guess or a choice is written,
 *    not said ("jo doubtful hai us par chup rahe"). He speaks only through the phone's own offline voice
 *    ([HudhudVoice]: the app's language, else the nearest the phone has, in that language's own words), and only once
 *    the screen is his again: an answer ready the moment the voice-search box closed was said into its closing and
 *    lost ([sayWhenHere]). No amount is said aloud while Home's balance is hidden (a customer may be standing at the
 *    counter), nor a phone or account number.
 *  - He has one place, and what he does there follows the look decided in [Ui.refresh] alone ([HudhudPuppetView], wp33); with an answer
 *    he does what belongs to it ([HudhudActChoice]: never joy over a debt, a loss or a refusal). A tap on him is answered by a small hop
 *    and the finger's own light tap; he flies, dances or jumps in his place when he is asked to.
 *  - The sheet has one height from opening to closing ([HudhudSheetSize]); only the answer scrolls.
 *  - It belongs to the person who opened it: a lock, a sign-in or a session that ran out closes it.
 *  - With the phone's animations off he stands still, looking what he means.
 *  - He listens himself ([HudhudEars], 13 Nov 2026: no voice-search box) once the microphone is allowed — on the
 *    phone itself when it has the language; without the permission, the phone's voice-search box as before
 *    (RecognizerIntent, as voice entry). Nothing is recorded or kept; the words come back as text.
 */
object HudhudSheet {

    private var shown: WeakReference<BottomSheetDialog>? = null

    /** Whether his sheet is open now (HudhudOnDeviceTest asks). */
    fun isOpen(): Boolean = shown?.get()?.isShowing == true

    /**
     * The sheet that is open now, or null. For HudhudOnDeviceTest: a sheet opened again after a rebuild of the screen
     * ([HudhudLookDoor]) is opened by the app, not by the test, so the test cannot hold it from `open`'s answer.
     */
    internal fun current(): BottomSheetDialog? = shown?.get()?.takeIf { it.isShowing }

    /**
     * Opens the sheet, or brings back the one already open. [ask] is answered at once (the proofs, a chip from
     * elsewhere), [listen] starts the microphone, [typing] puts the cursor in the box, [today] answers with today's
     * summary (the morning greeting on Home); [speak] false keeps him silent for this sheet (the screen proofs).
     * [intro]: opened from his face — he introduces himself aloud each time (13 Nov 2026, the owner).
     * [reopen]: a change to the text size or the theme rebuilt the screen and took his sheet with it; this one opens on
     * the new screen with the card of that change and its Undo ([HudhudLookDoor], 14 Nov 2026).
     */
    fun open(
        activity: Activity,
        ask: String? = null,
        listen: Boolean = false,
        typing: Boolean = false,
        speak: Boolean = true,
        today: Boolean = false,
        intro: Boolean = false,
        reopen: HudhudLookDoor.Reopen? = null
    ): BottomSheetDialog? {
        if (activity.isFinishing || activity.isDestroyed) return null
        val host = activity as? ComponentActivity ?: return null
        shown?.get()?.let { if (it.isShowing) return it }
        // The page's colour with a rounded top is the sheet frame's own (its theme), so it also runs under the
        // navigation bar; the layout inflates in the sheet's theme, as Material inflates its frame.
        val sheet = BottomSheetDialog(activity, R.style.ThemeOverlay_RoshanKhata_HudhudSheet)
        val view = LayoutInflater.from(sheet.context).inflate(R.layout.sheet_hudhud, null)
        val ui = Ui(host, sheet, view, speak)
        TextFit.relax(view)
        // At large text the check's question stands over its two buttons, never a letter wide beside them (BC-2744).
        TextFit.stackLineWhenLarge(view.findViewById(R.id.tvHudCheck))
        sheet.setContentView(view)
        sheet.behavior.skipCollapsed = true
        sheet.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        DialogLife.bind(activity, sheet, onDismiss = { ui.close() })
        sheet.show()
        oneHeight(sheet, activity)
        KeyboardFollow.dialog(sheet)
        shown = WeakReference(sheet)
        ui.start(ask, listen, typing, today, intro, reopen)
        return sheet
    }

    /**
     * One height from opening to closing (BC-1608): the frame fills what it may, up to [HudhudSheetSize.height]; the keyboard takes from it
     * and gives it back. The phone's own navigation bar takes the sheet's colour, so no dark band stands under it.
     */
    private fun oneHeight(sheet: BottomSheetDialog, activity: Activity) {
        val metrics = activity.resources.displayMetrics
        sheet.behavior.maxHeight =
            (HudhudSheetSize.height(activity.resources.configuration.screenHeightDp.toFloat()) * metrics.density).toInt()
        sheet.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)?.let { frame ->
            frame.layoutParams = frame.layoutParams.apply { height = ViewGroup.LayoutParams.MATCH_PARENT }
        }
        val window = sheet.window ?: return
        val night = activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        @Suppress("DEPRECATION")
        window.navigationBarColor = ContextCompat.getColor(sheet.context, R.color.hudhud_page_foot)
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightNavigationBars = !night
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
    }

    private class Ui(
        val host: ComponentActivity,
        val sheet: BottomSheetDialog,
        val view: View,
        val speakAllowed: Boolean
    ) {
        val ctx: Context = host
        /**
         * The book, first opened off the main thread (RV1 4.9, 19 Dec 2026, ANR watch): every read below runs on Dispatchers.IO, so the
         * database is never opened by the sheet's own open() on the main thread — during a daily-copy restore that open could wait.
         */
        val dao by lazy { KhataDatabase.get(host).khataDao() }
        val voice = HudhudVoice(host)
        val stage: View = view.findViewById(R.id.hudStage)
        /** The light he stands in and the shadow at his feet (BC-2954). */
        val ground: HudhudGround = view.findViewById<HudhudGround>(R.id.hudGround).also { it.stage = stage }
        val feet: HudhudFootShadow = view.findViewById<HudhudFootShadow>(R.id.hudShadow).also { it.stage = stage }
        /** While he listens and looks: the owner's words large on the page, what he does under them, and the bars of the voice in the box. */
        val live: View = view.findViewById(R.id.hudLive)
        val tvLive: TextView = view.findViewById(R.id.tvHudLive)
        val tvLooks: HudhudLooking = view.findViewById(R.id.tvHudLooks)
        val wave: HudhudWave = view.findViewById(R.id.hudWave)
        /** Hudhud himself: what he is doing is told him in [refresh], what he does with an answer in [show] ([HudhudActChoice]). */
        val puppet: HudhudPuppetView = view.findViewById(R.id.hudPuppet)
        val tvName: TextView = view.findViewById(R.id.tvHudName)
        val tvState: TextView = view.findViewById(R.id.tvHudState)
        /** The one voice indicator: the halo around the round button (listening, thinking, speaking; nothing when idle). */
        val voiceRing: HudhudVoiceRing = view.findViewById(R.id.hudVoiceRing)
        val btnVoice: ImageButton = view.findViewById(R.id.btnHudVoice)
        val scroll: NestedScrollView = view.findViewById(R.id.hudScroll)
        val tvHeard: TextView = view.findViewById(R.id.tvHudHeard)
        val tvTook: TextView = view.findViewById(R.id.tvHudTook)
        /** The reply plan's lead line over the card and tail line under it (HudhudReply, 15 Dec 2026): never inside the card. */
        val tvLead: TextView = view.findViewById(R.id.tvHudLead)
        val tvTail: TextView = view.findViewById(R.id.tvHudTail)
        val tvLabel: TextView = view.findViewById(R.id.tvHudLabel)
        val tvFigure: TextView = view.findViewById(R.id.tvHudFigure)
        val tvLines: TextView = view.findViewById(R.id.tvHudLines)
        private val tvDetails: TextView = view.findViewById(R.id.tvHudDetails)
        /** The choices as rows, and the pictures the book keeps (2 Jan 2027). */
        private val cards = HudhudCards(host, view, object : HudhudCards.On {
            override fun pick(words: String, ask: Hudhud.Ask) { rowTapped = ask; chip(words, ask) }
            override fun none(words: String) = noneOfThese(words)
            override fun fold() = foldChoice()
            override fun khata(a: HudhudBook.Answer, who: Long?) { if (a.openParty != null) go(a) else if (who != null) openParty(who) }
        })
        /** The choices on show as rows, and which of them is open; null: none. */
        private var choosing: HudhudCards.Choosing? = null
        /** The row just tapped, for the answer it starts; [inRow]: that answer is being worked out. */
        private var rowTapped: Hudhud.Ask? = null
        private var inRow = false
        val rows: LinearLayout = view.findViewById(R.id.hudRows)
        val tvNote: TextView = view.findViewById(R.id.tvHudNote)
        val buttons: View = view.findViewById(R.id.hudButtons)
        val btnOpen: View = view.findViewById(R.id.btnHudOpen)
        val btnReplay: View = view.findViewById(R.id.btnHudReplay)
        val checkRow: View = view.findViewById(R.id.hudCheckRow)
        val tvCheck: TextView = view.findViewById(R.id.tvHudCheck)
        val btnRight: View = view.findViewById(R.id.btnHudRight)
        val btnWrong: View = view.findViewById(R.id.btnHudWrong)
        /** "'X' taken as NAME" under an answer a shop's word named the man in (plan 15.5, P155-1). */
        val tvAlias: TextView = view.findViewById(R.id.tvHudAlias)
        /** The shop's-words question under an answer: the offer after a which-man tap, or "is 'X' still NAME?" (M1-04). */
        val aliasRow: View = view.findViewById(R.id.hudAliasRow)
        val tvAliasAsk: TextView = view.findViewById(R.id.tvHudAliasAsk)
        val aliasButtons: View = view.findViewById(R.id.hudAliasButtons)
        val btnAliasYes: View = view.findViewById(R.id.btnHudAliasYes)
        val btnAliasNo: View = view.findViewById(R.id.btnHudAliasNo)
        val chips: ViewGroup = view.findViewById(R.id.hudChips)
        /** Every question on offer now, in order: the first of them stand as chips, the rest behind "More" ([drawChips]). */
        var offered: List<Pair<String, Hudhud.Ask>> = emptyList()
        val etAsk: EditText = view.findViewById(R.id.etHudAsk)
        val btnMic: ImageButton = view.findViewById(R.id.btnHudMic)
        val btnSettings: ImageButton = view.findViewById(R.id.btnHudSettings)
        val sky: FrameLayout = view.findViewById(R.id.hudSky)
        /** Beside him: the three buttons, and his name with the word of what he does. */
        val moreAt: View = view.findViewById(R.id.hudMoreAt)
        /** The answer's frame (BC-2710: it cuts, the sheet does not) and the column that scrolls in it. */
        val answerFrame: View = view.findViewById(R.id.hudAnswerFrame)
        val column: LinearLayout = view.findViewById(R.id.hudColumn)
        val card: View = view.findViewById(R.id.cardHud)
        /** The tabs and the chips together, over the box or under the card ([fit]); the answers of a question he waits on ([showChoices]). */
        val more: View = view.findViewById(R.id.hudMore)
        val choices: ViewGroup = view.findViewById(R.id.hudChoices)
        /** The two tabs over the chips, there only while his own questions are open: the shop's, and the Personal one (his story, matters of faith). */
        val hudTabs: View = view.findViewById(R.id.hudTabs)
        val tabAsk: TextView = view.findViewById(R.id.tabHudAsk)
        val tabPersonal: TextView = view.findViewById(R.id.tabHudPersonal)
        /** Verses under his words (Tawheed, hamd, risalat): shown, never said. */
        val verses: LinearLayout = view.findViewById(R.id.hudVerses)
        val tvVerseNote: TextView = view.findViewById(R.id.tvHudVerseNote)
        // The application's context, not the screen's (2 Dec 2026, BC-606): a screen's own context checks the shared_prefs
        // folder on the disk the first time it asks for a file, on the main thread; the file and values are the same.
        val prefs = host.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

        /** A thing that did not work (nothing heard, the microphone refused or busy). */
        var trouble = false
        private var troubled = false
        /** The card he opened with: while it is on show, the chips are the day's own and his usual ones. */
        var helloCard: HudhudBook.Answer? = null
        var last: HudhudBook.Answer? = null
        /** The sheet closes because another screen opens. */
        private var leaves = false
        var job: Job? = null
        var listenLauncher: ActivityResultLauncher<Intent>? = null
        var speakJob: Job? = null
        var voiceJob: Job? = null
        /** The Stop chip in front of the chips while a long answer is spoken ([showStopChip]); null when none is shown. */
        var stopChip: View? = null
        private var chipsWait = false
        /** The places in [offered] of the chips on show. */
        private var onShow: List<Int> = emptyList()
        /**
         * A conversation (14 Nov 2026, the owner: "baar baar tap nahi, guftagu ho"): the microphone, tapped once with his
         * voice on, goes on listening by itself after each spoken answer, until the owner says enough, is silent, types,
         * stops it, or leaves; the talk before is carried ([before]), so "uska number?" keeps its sense.
         */
        var conversing = false
        var turns = 0
        var listenAgain: Runnable? = null

        /**
         * The microphone's flow (7 Dec 2026, docs/hudhud-mic-flow.md): the conversation listens again only after his spoken
         * answer ended by itself ([HudhudListen.reopen]). [HudhudVoice.stop] also tells its listener "done", so every stop
         * the sheet makes goes through [hush], which marks it ([hushing]) — a stop is never taken for the end of his speech.
         * [talking]: his voice is saying an answer now. [reopenedFor]: the answer that already opened the microphone (once).
         */
        var hushing = false
        var talking = false
        /** His voice is really heard now (from the engine's own start), not only being got ready. */
        var sounding = false
        /** The recogniser has said the owner stopped speaking; the words are still being made out. */
        var heardEnd = false
        /** The words heard so far this turn, shown in the box's own place; null when none. */
        var partial: String? = null
        /** His voice's end never came ([HudhudListen.speechLongest]). */
        var speechOver: Runnable? = null
        /** Takes this sheet off [AccessUi]'s list when it closes. */
        var removeLock: (() -> Unit)? = null
        /** The phone's voice-search box is up (the microphone in use, outside his own ears). */
        var boxUp = false
        /** The look on the screen, held steady ([HudhudVoiceMode.Shown]); [refresh] tells it the facts. */
        val look = HudhudVoiceMode.Shown()
        /** Asks the look again when it told us to wait ([refresh]). */
        val lookAgain = Runnable { refresh() }
        /** The phone's audio focus while the conversation lasts or he speaks ([HudhudVoiceMode.holdsFocus]). */
        val focus = HudhudFocus(host) { gone -> soundTaken(gone) }
        /** "Speaking", with a stop, in the phone's own shade while he is really heard ([SpeakingSign]). */
        val sign = SpeakingSign(host) { stopSpeaking() }
        /** Left while he speaks, he may finish for a while; then he stops ([inBackground]). */
        val awayTooLong = Runnable { stopSpeaking() }
        /**
         * The screen under the sheet going to the background (review, 8 Dec 2026): the conversation ends, the microphone is let go
         * (what was said so far is still answered), the audio focus is given back — the owner's music must not stay paused while
         * he is in another app. Coming back to the front asks the look again.
         */
        val lifeWatch = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> inBackground()
                Lifecycle.Event.ON_RESUME -> { view.removeCallbacks(awayTooLong); refresh() }
                else -> Unit
            }
        }
        var reopenedFor: HudhudBook.Answer? = null
        /** The last question came through the microphone; the choice card he says "Kaunsa?" over, once ([HudhudListen.asksWhichAloud]). */
        private var byVoice = false
        private var whichFor: HudhudBook.Answer? = null
        /** Which [say] marked him [talking] last (BC-792): only that one unmarks him on its way out. */
        var sayTurn = 0

        /** His voice stops (a new question, a tap, a change): never counted as his answer having been said to its end. */
        fun hush() {
            hushing = true
            try {
                voice.stop()
            } finally {
                hushing = false
                talking = false
                sounding = false
                sign.quiet()
            }
        }

        /** Stop, from the chip, the shade or a headset: he is quiet at once, nothing listens after him, and the card stays. */
        fun stopSpeaking() {
            if (closed || !(talking || voiceJob?.isActive == true)) return
            endConversation()
            silence()
            hideStopChip()
            last?.let { settle(it.mood) }
        }

        /**
         * Everything that could still make him speak is stopped (7 Dec 2026, review of 85cd8d2, BC-792): the wait for the screen
         * ([speakJob]), the wait for the phone's voice and the card in its language ([voiceJob] — cancelling only [speakJob] let a
         * plan that came back late speak into the microphone just opened, and its end then closed the conversation), and the
         * voice itself ([hush]). Every place that opens the microphone or takes the turn from his voice calls this one.
         */
        fun silence() {
            speakJob?.cancel()
            voiceJob?.cancel()
            hush()
        }

        /** What the round button does now: the microphone, a stop while he listens, send once something is typed. */
        var action = Action.MIC
        /** How much of the sheet stands around the answer now ([HudhudSheetSize.level]), and the check row's height once it has stood. */
        var level = HudhudSheetSize.Level.FULL
        /** How big he stands now ([HudhudSheetSize.bird]); [greets]: with his greeting, the first screen. */
        var birdNow = 0
        private var skyNow = 0f
        private var greets = false
        /** The plain page behind the sheet; the ground on it is where his feet are. */
        private val scene = HudhudSceneDrawable(
            (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES,
            CORNER_DP * ctx.resources.displayMetrics.density, ctx.resources.displayMetrics.density
        )
        private var banded = false
        var checkHigh = 0
        var keyboardWatch: ViewTreeObserver.OnGlobalLayoutListener? = null
        var closed = false

        /** His own ears: the words as they come, the voice's loudness on the microphone, and why nothing was heard. */
        val ears = HudhudEars(host, object : HudhudEars.Callbacks {
            override fun onListening() {
                if (closed) return
                refresh()
            }

            override fun onPartial(words: String) {
                if (closed) return
                partial = words
                showLive()
                showHint()
            }

            override fun onSpeechEnd(ended: Boolean) {
                if (closed || heardEnd == ended) return
                heardEnd = ended
                refresh()
            }

            override fun onLevel(level: Float) {
                if (closed) return
                // The voice shows in the halo (HudhudVoiceRing: still with animations off); the button itself no longer
                // swells with it — its scale is the press's alone (animator/hudhud_mic_press).
                voiceRing.setLevel(level)
                puppet.hear(level)
                ground.hear(level)
            }

            override fun onHeard(guesses: List<String>) {
                if (closed) return
                // The words stay on the page while the microphone gives way to the looking ([showLive]).
                liveWords = guesses.first()
                micAtRest()
                question(guesses, spoken = true)
            }

            override fun onTrouble(trouble: HudhudEars.Trouble) {
                if (closed) return
                micAtRest()
                // Silence, at ANY turn (4 Dec 2026, the owner's video: "I didn't catch that" said aloud again and again while
                // he was still thinking): never said aloud, the microphone stays closed, one calm line on the card — he
                // taps the microphone when he wants to talk ([HudhudListen.afterSilence]). It used to be quiet only after
                // an answer; the first silence was spoken as a fault.
                if (trouble == HudhudEars.Trouble.NOTHING_HEARD) {
                    val quiet = HudhudListen.afterSilence(turns)
                    endConversation(END_SILENCE)
                    refresh()
                    tvHeard.visibility = View.GONE
                    if (quiet.writtenLine) note(R.string.hudhud_conversation_wait)
                    return
                }
                endConversation(END_FAULT)
                heardNothing(trouble)
            }
        })

        // The three reads below are NOT caught (24 Nov 2026, BC-256): a read that failed used to give an empty list, and he answered
        // "I could not find this" against a book that looked empty. Now the failure comes out of `await()` inside [answer]'s own
        // catch, which shows the failure card ([HudhudBook.failed]: "I could not read your book right now"); and [rereadBook] reads
        // them again, so one failed read does not spoil every later question of the sheet.

        /**
         * The book's customers and suppliers: names to match, balances to answer with. Read again for every question ([answer]; BC-1613, 22 Dec
         * 2026: read once for the sheet, a payment taken meanwhile on another device left the old balance in the next answer). The card
         * and what his voice says of it ([say]) use the same reading.
         */
        var parties: Deferred<List<PartyWithBalance>> = readParties()

        private fun readParties(): Deferred<List<PartyWithBalance>> = host.lifecycleScope.async(Dispatchers.IO) { dao.partiesWithBalanceOnce() }

        val topics: List<Hudhud.Topic> by lazy { HudhudBook.topics(host) }

        /** The shop's products by name, read once for the sheet: "Urea ka rate" is the product's (13 Nov 2026). */
        var goods: Deferred<List<Hudhud.Name>> = readGoods()

        private fun readGoods(): Deferred<List<Hudhud.Name>> = host.lifecycleScope.async(Dispatchers.IO) {
            dao.productsOnce().flatMap { p -> listOf(Hudhud.Name(p.id, p.name)) + com.innovation313.roshankhata.data.ProductFind.otherNamesOf(p.otherNames).map { Hudhud.Name(p.id, it) } }
        }

        /**
         * The staff's names, for the owner alone (STAFF, through the gate): "Imran ki tankhwah", "Kashif aaj absent hai" name a
         * staff member, who is not in the customers' list. Another person's sheet reads none, so a staff question is the staff's
         * dues as before. Names and ids only: nothing of what the book keeps about them (15 Nov 2026).
         */
        var staffNames: Deferred<List<Hudhud.Name>> = readStaffNames()

        private fun readStaffNames(): Deferred<List<Hudhud.Name>> = host.lifecycleScope.async(Dispatchers.IO) {
            // Not allowed to see staff is an empty list by the gate's rule; a read that FAILED is no such thing and goes up.
            if (HudhudGate.staff()) Hudhud.staffNames(dao.staffCardsOnce()) else emptyList()
        }

        /**
         * The open shop's own words (plan 15.5, wired 14 Dec 2026): read, used and changed only off the main thread (its prefs, its
         * lock, and the golden set's seconds on a yes). A store is one shop's (22 Dec 2026, BC-1614), so each use asks for the open shop's.
         */
        val aliasStore: com.innovation313.roshankhata.data.AliasStore get() = com.innovation313.roshankhata.data.AliasPrefs.store(host.applicationContext)
        val aliasWords: com.innovation313.roshankhata.words.Words by lazy { com.innovation313.roshankhata.data.AndroidWords(host) }
        /** The talk as the understanding model's side keeps it, and what the owner's taps taught it in the open shop (2 Jan 2027, MeantRead). */
        private val meant = MeantSession()
        private var meantShop: Pair<Long, MeantStore>? = null

        /** The open shop's own store, made again when another shop is open. Read and written off the main thread. */
        private fun meantStore(): MeantStore {
            val shop = bookNow()
            return meantShop?.takeIf { it.first == shop }?.second
                ?: com.innovation313.roshankhata.data.MeantPrefs.store(host.applicationContext).also { meantShop = shop to it }
        }

        /** The companies, villages and kinds of goods the book has, for the names in a sentence. Without them only the names of people and goods are known. */
        private val places: Deferred<MeantPlaces> = host.lifecycleScope.async(Dispatchers.IO) { runCatching { MeantAnswer.places(dao) }.getOrDefault(MeantPlaces()) }

        /** A which-man row just tapped: the question and the man, picked up by the answer that tap starts ([answer]). */
        var tappedMan: Pair<Hudhud.Ask, Long>? = null
        /** The question on show in the alias row, or null. */
        var aliasCard: com.innovation313.roshankhata.data.HudhudAliasRead.Card? = null

        /** After a failed answer: the three reads again, so the next question meets the book as it is, not the failure. */
        private fun rereadBook() {
            parties.cancel(); goods.cancel(); staffNames.cancel()
            parties = readParties(); goods = readGoods(); staffNames = readStaffNames()
        }

        /**
         * The talk (Marhala 7, 26 Nov 2026; shared with the computer's panel): what the last question was about, so "uska number?" or
         * "aur kal?" carry on from it, the question he asked back ("whose?", a choice) and the last answer, for "nahi, doosra Ali".
         * Ended by another business, another person signed in, ten quiet minutes, a greeting or a goodbye.
         */
        var talk = com.innovation313.roshankhata.data.HudhudDialogue.State()

        /** The talk as it stands for a question asked now: never another book's or another person's. */
        private fun talkNow(): com.innovation313.roshankhata.data.HudhudDialogue.State =
            com.innovation313.roshankhata.data.HudhudDialogue.current(talk, bookNow(), whoNow(), System.currentTimeMillis())

        /** The open book and who is asking, with what he may see: what a kept answer or a talk belongs to. */
        private fun bookNow(): Long = com.innovation313.roshankhata.data.Businesses.active(ctx).id
        private fun whoNow(): String = com.innovation313.roshankhata.data.HudhudDialogue.who(
            com.innovation313.roshankhata.data.Access.account(com.innovation313.roshankhata.data.Access.current),
            HudhudGate.reports(), HudhudGate.staff()
        )

        /** The day's own questions (what the bell has), first among the chips until something is asked. */
        var starters: List<Hudhud.Ask> = emptyList()

        /**
         * The Personal tab (14 Nov 2026, the owner: "personal tab ho, highlight na ho"): his own story and the questions
         * of faith keep a quiet tab of their own, so the shop's sheet stays the shop's. It follows the answer on show — a
         * matter of faith opens it, any other question brings the shop's tab back — and either can be chosen by hand.
         * Since 22 Dec 2026 it stands only where the owner chose it ([FaithMode.showsPersonal]).
         */
        var personal = false

        private val mayPersonal: Boolean get() = HudhudPrefs.faithMode(ctx).showsPersonal

        /** What followed the card on show (the Ask tab's chips), kept for the tab to return to. */
        var nextChips: List<Hudhud.Ask> = emptyList()

        /** What the card on show was asked as: the Personal tab does not offer it again under itself. */
        var shownAsk: Hudhud.Ask? = null

        var voiceOn: Boolean
            get() = prefs.getBoolean(KEY_VOICE, true)
            set(value) { prefs.edit().putBoolean(KEY_VOICE, value).apply() }

        fun start(ask: String?, listenNow: Boolean, typing: Boolean, today: Boolean, intro: Boolean, reopen: HudhudLookDoor.Reopen?) {
            host.lifecycle.addObserver(lifeWatch)
            // The understanding model starts loading on a thread of its own; a question asked before it is in memory is the rules' alone.
            com.innovation313.roshankhata.data.MeantPhone.prepare(ctx)
            // One person's answers never stay open for the next (BC-1612): the counter locking, a sign-in or a sign-out closes the sheet.
            removeLock = AccessUi.onLock { if (!closed) sheet.dismiss() }
            puppet.beak = { now -> voice.mouth.at(now) }
            puppet.onRise = { px -> feet.lift(px) }
            showVoiceSwitch()
            btnVoice.setOnClickListener {
                if (stopsAtTop()) { stopSpeaking(); return@setOnClickListener }
                voiceOn = !voiceOn
                showVoiceSwitch()
                if (!voiceOn) {
                    silence()
                    // Turned off before he began: he does not stay turned to speak.
                    last?.let { settle(it.mood) }
                }
                last?.let { showButtons(it) }
            }
            view.findViewById<View>(R.id.btnHudClose).setOnClickListener { sheet.dismiss() }
            stage.setOnClickListener { tapped() }
            stage.setOnLongClickListener { held(); true }
            walksWhenStroked()
            // The whole box around the round button takes the finger, with the button's own press.
            view.findViewById<View>(R.id.hudMicBox).let { box ->
                box.addOnLayoutChangeListener { _, l, t, r, b, _, _, _, _ -> box.touchDelegate = TouchDelegate(Rect(0, 0, r - l, b - t), btnMic) }
            }
            btnSettings.setOnClickListener { openSettings() }
            btnReplay.setOnClickListener { last?.let { say(it) } }
            // One round button, three jobs: the microphone, a stop while he listens, send once something is typed.
            btnMic.setOnClickListener { if (action == Action.SEND) sendTyped() else listen() }
            // His sky and the chips give way when the answer has too little room (the keyboard, large text, a small phone).
            val watch = ViewTreeObserver.OnGlobalLayoutListener { if (!closed) fit() }
            keyboardWatch = watch
            view.background = scene
            ground.him = puppet
            // At a very large text his name needs the room that only keeps it in the middle.
            if (ctx.resources.configuration.fontScale >= HudhudSheetSize.LARGE) view.findViewById<View>(R.id.hudEven).visibility = View.GONE
            ground.page = scene
            ground.onLight = { l -> wave.at(l.time, l.volume); if (liveOn && l.loops) tvLooks.at(l.time) }
            puppet.onPose = { ground.shade(); if (arriving && greets) view.post(arriveNow) }
            val stood = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> standsOnGround() }
            sky.addOnLayoutChangeListener(stood)
            stage.addOnLayoutChangeListener(stood)
            view.viewTreeObserver.addOnGlobalLayoutListener(watch)
            etAsk.addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: android.text.Editable?) {
                    if (closed) return
                    // Typing takes the turn: a conversation ends and a microphone that is open is closed.
                    if (!s.isNullOrEmpty()) {
                        endConversation()
                        if (ears.listening) {
                            ears.cancel(HudhudEars.CANCEL_TYPED)
                            micAtRest()
                            refresh()
                            tvHeard.visibility = View.GONE
                        }
                    }
                    syncAction()
                    if (s.isNullOrEmpty()) return
                }
            })
            // Three lines on the screen, and still "send" on the keyboard: only the drawing is multi-line (R8c-25; it was one line that slid sideways).
            etAsk.setRawInputType(android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)
            etAsk.setOnEditorActionListener { _, action, event ->
                val enter = event != null && event.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN
                if (action == EditorInfo.IME_ACTION_SEND || enter) { sendTyped(); true } else false
            }
            tabAsk.setOnClickListener { selectTab(toPersonal = false) }
            tabPersonal.setOnClickListener { selectTab(toPersonal = true) }
            styleTabs()
            showChips(emptyList())
            // The day's own questions first (what the bell has now), once they are read.
            host.lifecycleScope.launch {
                val day = try { withContext(Dispatchers.IO) { HudhudBook.suggested(ctx, dao) } } catch (e: CancellationException) { throw e } catch (e: Exception) { emptyList() }
                if (!closed && day.isNotEmpty()) {
                    starters = day
                    if (last === helloCard) showChips(emptyList())
                }
            }
            // His voice wakes with the sheet when it is on, so the first answer is not kept waiting for it.
            if (speakAllowed && voiceOn) voice.warmUp()
            // And his understanding: the first question must not wait while it is read.
            if (ask == null) host.lifecycleScope.launch(Dispatchers.Default) { com.innovation313.roshankhata.data.HudhudSense.warmUp() }
            // He greets aloud once a day, the first time he is opened just to talk (not for a question already asked).
            val greet = speakAllowed && voiceOn && ask == null && !listenNow && !today && reopen == null && HudhudPrefs.helloDue(ctx)
            if (greet) HudhudPrefs.helloSaid(ctx)
            // Opened just to talk, the first time since the app was: he comes flying, as in his film. Every other time he is there at once.
            if (!arrived && ask == null && !listenNow && !typing && !today && reopen == null && Motion.enabled(ctx)) {
                arrived = true
                arriving = true
                unseen(true)
                view.postDelayed(arriveNow, ARRIVE_BY_MS)
            }
            if (intro && ask == null && !listenNow && !today && reopen == null) {
                // Tapped on his face: who he is and to ask, aloud every time his voice is on; the greeting the day's first.
                val card = HudhudBook.intro(ctx, greet)
                helloCard = card
                show(card, speak = speakAllowed && voiceOn)
            } else {
                val card = HudhudBook.hello(ctx)
                helloCard = card
                show(card, speak = greet)
            }
            when {
                // The screen was rebuilt by a change to the look: the card of that change, with its Undo.
                // The question that made the change came in on the sheet the rebuild took; how is not carried over.
                reopen != null -> chip(reopen.heard, Hudhud.Ask.LookDone(reopen.made), input = null)
                // Words handed to the sheet (the proofs, a question from elsewhere) are logged as typed.
                ask != null -> question(listOf(ask), spoken = false)
                today -> chip(ctx.getString(R.string.hudhud_chip_today), Hudhud.Ask.Today)
                listenNow -> listen()
                typing -> etAsk.postDelayed({
                    if (!closed) {
                        etAsk.requestFocus()
                        (ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)
                            ?.showSoftInput(etAsk, InputMethodManager.SHOW_IMPLICIT)
                    }
                }, KEYBOARD_AFTER_MS)
            }
        }

        fun close() {
            closed = true
            view.removeCallbacks(tapsDone)
            view.removeCallbacks(arriveNow)
            view.removeCallbacks(liveSoon)
            flight?.end()
            walk?.finish()
            HudhudListen.micLog.note(SystemClock.uptimeMillis(), HudhudListen.MicNote.SHEET_CLOSED)
            endConversation()
            view.removeCallbacks(lookAgain)
            removeLock?.invoke()
            removeLock = null
            speechOver?.let { view.removeCallbacks(it) }
            lastReal.forget()
            cards.letGo()
            host.lifecycle.removeObserver(lifeWatch)
            view.removeCallbacks(awayTooLong)
            sign.quiet()
            focus.release()
            keyboardWatch?.let { w -> view.viewTreeObserver.takeIf { it.isAlive }?.removeOnGlobalLayoutListener(w) }
            keyboardWatch = null
            stopJob(LOST_SHEET_CLOSED)
            speakJob?.cancel()
            voiceJob?.cancel()
            parties.cancel()
            voice.shutdown()
            ears.destroy()
            listenLauncher?.unregister()
            listenLauncher = null
            if (shown?.get() === sheet) shown = null
            // Closed over the Khata list after an answer about one customer: he shows whose row it is (31 Dec 2026, HudhudGuest.guide).
            val about = last?.openParty
            if (!leaves && about != null) (host as? com.innovation313.roshankhata.KhataActivity)?.guideToParty(about)
        }

        // ------------------------------------------------------------------------------------- asking

        private fun sendTyped() {
            val text = etAsk.text?.toString()?.trim().orEmpty()
            if (text.isEmpty()) return
            etAsk.setText("")
            endConversation()
            (ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)
                ?.hideSoftInputFromWindow(etAsk.windowToken, 0)
            question(listOf(text), spoken = false)
        }

        /**
         * The microphone (13 Nov 2026): a second tap while he listens ends it and he makes out what was said. He
         * listens himself when the microphone is allowed; the first time, he says why he needs it and Android asks;
         * after a no, the phone's voice-search box as before — but never a box that cannot work without internet.
         */
        private fun listen() {
            if (sessionOver()) return
            // The mic report counts from the owner's own tap (in memory only: [HudhudListen.micLog]).
            HudhudListen.micLog.tap(SystemClock.uptimeMillis())
            // A tap means what he SAW (8 Dec 2026, [HudhudVoiceMode.tap]): listening → that is all; thinking or speaking → he
            // wants to talk now (barge-in); idle → a conversation starts.
            // An answer being worked out keeps its question whatever the look still shows (review, 8 Dec 2026: a tap within the
            // look's settle time after a typed question read as START and cancelled it).
            val how = HudhudVoiceMode.tap(look.shown, ears.listening || boxUp, working = job?.isActive == true)
            HudhudListen.micLog.note(SystemClock.uptimeMillis(), HudhudListen.MicNote.TAP_AS, how.ordinal)
            when (how) {
                HudhudVoiceMode.Tap.FINISH -> { finishByTap(); return }
                // The microphone is already open (the look was a moment old): it stays open; the look catches up at once.
                HudhudVoiceMode.Tap.KEEP -> { refresh(byTap = true); return }
                HudhudVoiceMode.Tap.START, HudhudVoiceMode.Tap.BARGE_IN -> Unit
            }
            // A tap while he speaks: his voice stops first, and the microphone waits for its last sound to die away. [talking] is
            // already true while the voice is being got ready ([say]), so a tap in that wait counts as cutting his speech too.
            val cutSpeech = talking
            silence()
            if (speakAllowed && voiceOn) voice.warmUp()
            // The microphone tapped with his voice on starts a conversation: he answers aloud and listens again by himself.
            // Only through his own ears: the phone's voice-search box (no permission, or no internet) is a single question.
            conversing = speakAllowed && voiceOn && HudhudEars.canHear(ctx) && HudhudEars.micGranted(ctx)
            turns = 0
            reopenedFor = null
            whichFor = null
            when {
                !HudhudEars.canHear(ctx) -> boxOrLocal()
                HudhudEars.micGranted(ctx) -> hearMyself(afterSpeech = cutSpeech)
                HudhudPrefs.micDenied(ctx) ->
                    boxIfAllowed()
                else -> askForMic()
            }
        }

        /**
         * A tap while the look says "listening" is "that is all": the conversation ends with it. What was said so far is made
         * out and answered; stopped before the microphone opened, nothing was said and nothing is answered; and if his voice
         * had already begun (the look a moment behind), it stops too.
         */
        private fun finishByTap() {
            endConversation(END_OWNER)
            when {
                ears.open -> ears.stop()
                ears.listening -> {
                    ears.cancel(HudhudEars.CANCEL_OWNER_STOP)
                    micAtRest()
                    tvHeard.visibility = View.GONE
                }
                talking || speakJob?.isActive == true || voiceJob?.isActive == true -> {
                    silence()
                    last?.let { settle(it.mood) }
                }
            }
            refresh(byTap = true)
        }

        /** He says why he needs the microphone, then Android asks; a yes and he listens, a no and the box opens. */
        private fun askForMic() {
            showCard(lines = listOf(ctx.getString(R.string.hudhud_mic_why)))
            // The one asker (PermissionAsk, 16 Nov 2026); a question that cannot even open is no refusal.
            PermissionAsk.ask(host, Manifest.permission.RECORD_AUDIO, onUnavailable = { boxOrLocal() }) { granted ->
                if (closed) return@ask
                if (granted) {
                    HudhudPrefs.setMicDenied(ctx, false)
                    conversing = speakAllowed && voiceOn
                    turns = 0
                    reopenedFor = null
                    hearMyself()
                } else {
                    // Refused just now: the card says what he needs it for, with the way to allow it. The next tap on the microphone is the
                    // owner's own ask, and opens the phone's voice search as before ([boxIfAllowed]).
                    HudhudPrefs.setMicDenied(ctx, true)
                    heardNothing(HudhudEars.Trouble.MIC)
                }
            }
        }

        /**
         * The microphone is refused, so the phone's voice-search box is the way — and that box is the online recogniser:
         * used after the owner's yes (D10, [ListenChoice]); nothing chosen yet and internet — asked once, in the ears' words
         * ([ListenAsk]); a "no", or no internet — said as before. Typing is never blocked.
         */
        private fun boxIfAllowed() {
            when (ListenChoice.box(false, ListenChoiceStore.mode(ctx), HudhudEars.networkUp(ctx), HudhudEars.canHear(ctx))) {
                ListenChoice.Box.ONLINE -> googleBox()
                ListenChoice.Box.ASK -> {
                    val asked = ListenAsk.show(
                        host,
                        onYes = {
                            ListenChoiceStore.set(ctx, ListenChoice.answered(yesOnline = true))
                            if (!closed) googleBox()
                        },
                        onNo = {
                            ListenChoiceStore.set(ctx, ListenChoice.answered(yesOnline = false))
                            if (!closed) heardNothing(HudhudEars.Trouble.NOT_OFFLINE_HERE)
                        },
                        onCancel = { if (!closed) heardNothing(HudhudEars.Trouble.NOT_OFFLINE_HERE) }
                    )
                    if (asked == null) heardNothing(HudhudEars.Trouble.NOT_OFFLINE_HERE)
                }
                else -> heardNothing(HudhudEars.Trouble.OFFLINE)
            }
        }

        /**
         * He listens himself: his listening pose, the words as they come, the microphone a stop button. ONE listening (one
         * recogniser session, [HudhudEars.start]); [again]: the conversation listening again after his answer was said;
         * [afterSpeech]: his voice was stopped by this very tap, so the microphone waits [HudhudListen.AFTER_SPEECH_MS] and
         * does not take his last syllable for the owner's first word.
         */
        private fun hearMyself(again: Boolean = false, afterSpeech: Boolean = false) {
            stopJob(LOST_TAP)
            // Never a microphone open while an answer could still be said into it (BC-792): every way to it passes here.
            if (talking || speakJob?.isActive == true || voiceJob?.isActive == true) silence()
            // A new turn: nothing is shown as heard until something is (MIC-1), and the last turn's note is over.
            partial = null
            heardEnd = false
            trouble = false
            tvHeard.visibility = View.GONE
            note(null)
            refresh()
            // His little "I am listening" call first when bird calls are on (the speaker switch is the master of every
            // sound he makes): the microphone opens when it has ended, so it does not hear him. Only on the owner's own tap
            // (8 Dec 2026, [HudhudVoiceMode.readyCall]): a conversation listening again after his answer plays no sound —
            // the halo says it ("beeps" was part of the owner's complaint).
            // TalkBack says the button's new name first: the microphone waits for it, or it would hear TalkBack.
            val reader = if (touchReader()) READER_WAIT_MS else 0L
            val spoken = if (afterSpeech) HudhudListen.AFTER_SPEECH_MS else 0L
            val lead = if (HudhudVoiceMode.readyCall(again, voiceOn)) HudhudChirpPlayer.play(ctx, HudhudChirp.Kind.READY) { sounds -> called(sounds, spoken + reader) } else 0
            val wait = maxOf(if (lead > 0) lead + READY_GAP_MS else 0L, spoken) + reader
            ears.start(Locale.getDefault().toLanguageTag(), wait, again)
            // What the ears say now, never "listening" by assumption (BC-794): a start that failed at once has already put the
            // microphone at rest (onTrouble), and a Stop drawn after it stood over nothing. The owner's own tap shows at once.
            refresh(byTap = !again)
        }

        /** The microphone looks like itself again. */
        private fun micAtRest() {
            voiceRing.setLevel(0f)
            partial = null
            heardEnd = false
            puppet.hear(0f)
            refresh()
        }

        /** His "I am listening" sounds: his beak opens with it. Or the phone would not play it: the microphone does not wait for what nobody hears, only [least] for what else it must. */
        private fun called(sounds: Boolean, least: Long) {
            if (closed) return
            if (sounds) {
                voice.mouth.call(HudhudChirp.samples(HudhudChirp.Kind.READY), HudhudChirp.SAMPLE_RATE, SystemClock.uptimeMillis())
                puppet.speaks()
            } else ears.hurry(least)
        }

        /** A screen reader that speaks what is touched (TalkBack) is on. */
        private fun touchReader(): Boolean =
            (ctx.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager)?.isTouchExplorationEnabled == true

        /**
         * The microphone is let go before he speaks or a settings sheet opens over him (MIC-3, 22 Dec 2026: "Hear again" while he listened
         * was heard by his own microphone, and settings opened over a microphone still on). The conversation ends with it.
         */
        private fun takeTurnFromMic() {
            if (!ears.listening) return
            endConversation(END_OWNER)
            ears.cancel(HudhudEars.CANCEL_OWNER_STOP)
            micAtRest()
        }

        /** His settings, over this sheet; what was chosen there (the Personal tab) shows here when they close. */
        private fun openSettings() {
            takeTurnFromMic()
            // A cashier is told whose PIN it takes (22 Dec 2026); More asks for it. No PIN is asked over his own card, as for the notices.
            if (!HudhudGate.hudhud()) { show(settingsRefused(), speak = false); return }
            HudhudVoiceSheet.show(host, onClosed = { about ->
                if (!closed) {
                    if (about) personal = true
                    if (!mayPersonal) personal = false
                    styleTabs()
                    showChips(nextChips)
                }
            })
        }

        /**
         * Another app took the sound (a call, music started by hand): he stops and does not listen again by himself (BC-1599). [gone]: for
         * good; a short loss counts only while he speaks, since the phone's own recogniser takes the sound for each listening.
         */
        private fun soundTaken(gone: Boolean) {
            if (closed || (!gone && !talking)) return
            HudhudListen.micLog.note(SystemClock.uptimeMillis(), HudhudListen.MicNote.SOUND_TAKEN)
            endConversation(END_FAULT)
            silence()
            if (ears.listening) {
                ears.cancel(HudhudEars.CANCEL_SOUND)
                micAtRest()
            }
            hideStopChip()
            last?.let { settle(it.mood) }
        }

        /**
         * Why nothing was heard, on the card (and aloud, short, with his voice on): one card for each thing the owner can do about it, by
         * the one table ([HudhudListen.troubleCard], BC-1601: a refused microphone was told as "no internet", and any other fault opened
         * the phone's voice search unasked). He looks concerned while it stands.
         */
        private fun heardNothing(why: HudhudEars.Trouble) {
            tvHeard.visibility = View.GONE
            when (HudhudListen.troubleCard(why.shared, HudhudEars.phoneOnly(ctx), HudhudEars.networkUp(ctx), HudhudEars.micGranted(ctx))) {
                // Not reached from his own ears (onTrouble writes silence quietly); kept as a written card, never said.
                HudhudListen.TroubleCard.NOTHING -> { showCard(lines = listOf(ctx.getString(R.string.hudhud_heard_nothing))); return }
                HudhudListen.TroubleCard.ALLOW -> troubleCard(R.string.hudhud_mic_refused, R.string.hudhud_mic_allow) { allowMic() }
                HudhudListen.TroubleCard.BUSY -> troubleCard(R.string.hudhud_mic_busy, R.string.hudhud_mic_again) { listen() }
                HudhudListen.TroubleCard.FAULT -> troubleCard(R.string.hudhud_mic_fault, R.string.hudhud_mic_again) { listen() }
                HudhudListen.TroubleCard.SERVICE -> troubleCard(R.string.hudhud_mic_service, R.string.hudhud_mic_box) { googleBox() }
                HudhudListen.TroubleCard.OFFLINE -> troubleCard(R.string.hudhud_offline)
                HudhudListen.TroubleCard.OFFLINE_NONE -> troubleCard(R.string.hudhud_offline_none)
                HudhudListen.TroubleCard.PACK ->
                    troubleCard(R.string.hudhud_offline, R.string.hudhud_pack_download, R.string.hudhud_offline_pack) { downloadPack() }
                HudhudListen.TroubleCard.LOCAL_PACK ->
                    troubleCard(R.string.hudhud_listen_local_pack, R.string.hudhud_pack_download) { downloadPack() }
                HudhudListen.TroubleCard.LOCAL_NONE -> troubleCard(R.string.hudhud_listen_local_none)
            }
            trouble = true
            refresh()
        }

        /** A card that says what did not work ([words], [more] written under it), with its one button when there is something to do. */
        private fun troubleCard(words: Int, button: Int? = null, more: Int? = null, act: (() -> Unit)? = null) {
            show(
                HudhudBook.Answer(
                    HudhudBook.Mood.CALM, lines = listOfNotNull(ctx.getString(words), more?.let { ctx.getString(it) }),
                    openLabel = button, spoken = { it.getString(words) }, doIt = act
                ),
                speak = true
            )
        }

        /** Allow on the refused card: Android's own question while it still asks, else the app's page in the phone's settings. */
        private fun allowMic() {
            if (HudhudEars.micGranted(ctx)) {
                HudhudPrefs.setMicDenied(ctx, false)
                listen()
                return
            }
            if (androidx.core.app.ActivityCompat.shouldShowRequestPermissionRationale(host, Manifest.permission.RECORD_AUDIO)) {
                askForMic()
                return
            }
            // Android no longer asks after two refusals: only its settings page can allow it.
            try {
                host.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", host.packageName, null)))
            } catch (e: ActivityNotFoundException) {
                note(R.string.hudhud_mic_refused)
            }
        }

        /** The phone downloads its own pack for the language; he says so, and to tap the microphone once it is done. */
        private fun downloadPack() {
            val asked = ears.downloadPack(Locale.getDefault().toLanguageTag())
            showCard(lines = listOf(ctx.getString(if (asked) R.string.hudhud_pack_started else R.string.hudhud_offline_none)))
        }

        /** A plain card of words, no button, nothing said. */
        private fun showCard(lines: List<String>) {
            show(HudhudBook.Answer(HudhudBook.Mood.CALM, lines = lines), speak = false)
        }

        /**
         * The phone's voice-search box, unless the owner asked to listen on this phone only (audit T14): that box is the
         * phone's online recogniser, so with the switch on he says why he cannot hear instead.
         */
        private fun boxOrLocal() {
            if (HudhudEars.phoneOnly(ctx)) heardNothing(HudhudEars.Trouble.NOT_OFFLINE_HERE) else googleBox()
        }

        /** The phone's voice-search box (RecognizerIntent), as voice entry asks it: without the microphone permission. */
        private fun googleBox() {
            if (HudhudEars.phoneOnly(ctx)) { heardNothing(HudhudEars.Trouble.NOT_OFFLINE_HERE); return }
            val launcher = listenLauncher ?: host.activityResultRegistry.register(
                "hudhud-" + System.nanoTime(), ActivityResultContracts.StartActivityForResult()
            ) { result ->
                boxUp = false
                if (closed) return@register
                val heard = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                    ?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
                if (heard.isEmpty()) {
                    refresh()
                } else {
                    question(heard, spoken = true)
                }
            }.also { listenLauncher = it }
            // The recogniser in the app's language, as voice entry and Insights asked it.
            val tag = VoiceLanguage.preferred(Locale.getDefault().toLanguageTag()).firstOrNull()
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                tag?.let { putExtra(RecognizerIntent.EXTRA_LANGUAGE, it) }
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                putExtra(RecognizerIntent.EXTRA_PROMPT, ctx.getString(R.string.vq_prompt))
                // Without internet the box uses the phone's own pack for the language, when it has one.
                if (!HudhudEars.online(ctx)) putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            }
            try {
                boxUp = true
                refresh()
                launcher.launch(intent)
            } catch (e: ActivityNotFoundException) {
                boxUp = false
                refresh()
                show(HudhudBook.Answer(HudhudBook.Mood.CALM, lines = listOf(ctx.getString(R.string.vq_no_recognizer))), speak = false)
            }
        }

        /**
         * A question in words: the first of the recogniser's guesses Hudhud knows is the one answered. [spoken]: asked
         * by voice ("Heard:"), else typed ("You asked:"); either way he says the answer when his voice is on.
         */
        private fun question(candidates: List<String>, spoken: Boolean) {
            // The recogniser's language, so a Persian or Indonesian amount is read its own way (voice entry's rule).
            val language = Locale.getDefault().toLanguageTag()
            val input = if (spoken) CheckLog.Input.VOICE else CheckLog.Input.TYPED
            val state = talkNow()
            // Run by [answer] on Dispatchers.Default: the shop's words are read from the disk there, never on the main thread.
            answer(candidates.first(), spoken, input) { known, where, names, products, staff ->
                val aliases = aliasStore.usable(System.currentTimeMillis(), names, products)
                // The rules read it first, and then the two decide who answers ([MeantRead]); without the model it is the rules alone.
                val customers = known.associate { it.id to it.isCustomer }
                meant.learnt = meantStore()::of
                MeantRead.read(MeantRead.Said(candidates, topics, language, state, aliases, System.currentTimeMillis()),
                    MeantBook(names, products, staff, where, customers::get), meant, MeantModel)
            }
        }

        /**
         * A chip: its question is known already, and its own words are what was asked. [input]: how the check log files it
         * — a chip, unless the card stands for a question asked otherwise (a change to the look made in place keeps how
         * that question came in; null when it is not known).
         */
        private fun chip(words: String, ask: Hudhud.Ask, input: CheckLog.Input? = CheckLog.Input.CHIP) {
            endConversation()
            answer(words, spoken = false, input = input) { _, _, _, _, _ ->
                // A row of the model's card tapped teaches what such a sentence means here: the owner's tap alone.
                meant.tapped(ask, words)?.let { (place, row) -> if (mayTeachWords()) meantStore().learn(place, row, System.currentTimeMillis()) }
                com.innovation313.roshankhata.data.HudhudAliasRead.Result(words, ask)
            }
        }

        /**
         * "Heard" for what the recogniser made of the owner's voice (he can see a word it got wrong); "You asked" else.
         * The words are isolated in the sentence, as every name or typed word dropped into one is (Format.isolate): a
         * question that begins with a figure ("500 Ali ko diye") keeps the figure in front in an Urdu line.
         */
        private fun asked(words: String, spoken: Boolean): String =
            ctx.getString(if (spoken) R.string.vq_heard else R.string.hudhud_you_asked, Format.isolate(if (spoken) com.innovation313.roshankhata.data.HudhudSay.heardName(words) else words))

        /** His question over the card, the words alone; a screen reader is told that they were asked, or heard. */
        private fun heard(words: String, spoken: Boolean) {
            tvHeard.text = Format.isolate(if (spoken) com.innovation313.roshankhata.data.HudhudSay.heardName(words) else words)
            tvHeard.contentDescription = asked(words, spoken)
        }

        /** [input]: how the question came in, for the check log ([offerCheck]); null when it is not known. */
        private fun answer(
            heardFirst: String, spoken: Boolean, input: CheckLog.Input?,
            understand: (List<PartyWithBalance>, MeantPlaces, List<Hudhud.Name>, List<Hudhud.Name>, List<Hudhud.Name>) -> com.innovation313.roshankhata.data.HudhudAliasRead.Result
        ) {
            // A session that ran out while the sheet stood open answers nothing: the gate is up and the sheet goes (BC-1615).
            if (sessionOver()) return
            // A which-man row's tap is this answer's own; any other answer has none (a stale one is never carried to it).
            val tap = tappedMan
            // The talk as it stands for this turn, before the answer moves it: what the reply plan reads (the same question again,
            // a miss before), as question() reads the sentence in it.
            val here = talkNow()
            // Mood words are read from what he said or typed; a chip or a row tapped says none.
            val moodWords = if (input == CheckLog.Input.VOICE || input == CheckLog.Input.TYPED) heardFirst else ""
            val typed = input == CheckLog.Input.TYPED
            tappedMan = null
            // A choice tapped in its row (2 Jan 2027): the question asked stays over the card, and the answer opens in that row.
            val row = rowTapped.takeIf { choosing != null }
            rowTapped = null
            inRow = row != null
            byVoice = input == CheckLog.Input.VOICE
            stopJob(LOST_NEW_QUESTION)
            if (ears.listening) {
                ears.cancel(HudhudEars.CANCEL_NEW_QUESTION)
                micAtRest()
            }
            // The last answer's voice, still being got ready, is not said over the new question (BC-792).
            silence()
            trouble = false
            puppet.think(HudhudActing.Thought.ANY)
            // The book as it is now, for this question (its card and what is said of it).
            parties.cancel()
            parties = readParties()
            // The mic report's turn outcome (numbers only): a question was taken (1 spoken, 0 typed or a chip)…
            HudhudListen.micLog.note(SystemClock.uptimeMillis(), HudhudListen.MicNote.QUESTION, if (spoken) 1 else 0)
            var cardShown = false
            liveWords = heardFirst
            refresh()
            tvHeard.visibility = View.VISIBLE
            if (row == null) heard(heardFirst, spoken)
            // A new question is read from its top: the last answer may have been scrolled to its end.
            scroll.scrollTo(0, 0)
            val task = host.lifecycleScope.launch {
                val result = try {
                    val known = parties.await()
                    val names = known.map { Hudhud.Name(it.id, it.name, it.phone) }
                    val products = goods.await()
                    val staff = staffNames.await()
                    val where = places.await()
                    val read = withContext(Dispatchers.Default) { understand(known, where, names, products, staff) }
                    val heard = read.heard
                    val ask = read.ask
                    // What it is about is known: he looks it up in that thing's own way; the answer never waits for him.
                    puppet.think(HudhudActChoice.thought(ask))
                    // A shop's word that named the man, or put him first in a which-man question: marked used (at most one write a
                    // day, AliasBook.touch) on the app's own scope, off the main thread; a lost mark only brings M1-04's question sooner.
                    (read.taken ?: read.first)?.let { used ->
                        val now = System.currentTimeMillis()
                        com.innovation313.roshankhata.data.AppScope.launch(Dispatchers.IO) { aliasStore.touch(used.id, now) }
                    }
                    // "Phir se batao", "samajh nahi aya": the last answer again, as it was (14 Nov 2026) — unless it was a miss: then the
                    // reply plan's guide (BC-1170, HudhudReply.GUIDE), the computer's panel by the same rule.
                    val again = (ask as? Hudhud.Ask.Voice)?.change == Hudhud.VoiceChange.AGAIN
                    val kept = if (again) lastReal.of(bookNow(), whoNow()) else null
                    val book = if (kept != null) null else proof?.invoke(ask) ?: withContext(Dispatchers.IO) {
                        // "Forget what you learnt": said to be done only once it is; for anyone else the page about it.
                        if (MeantRead.forgets(ask) && mayTeachWords() && meantStore().forget()) HudhudBook.forgotten(ctx)
                        else HudhudBook.answerCard(ctx, dao, ask, known)
                    }
                    book?.let { shown -> withContext(Dispatchers.Default) { meant.shown(shown) } }
                    val before = nextChips
                    val reply = withContext(Dispatchers.Default) {
                        replyFor(if (moodWords.isEmpty()) "" else heard, typed, ask, book, here, before, names, products)
                    }
                    val answer = when {
                        reply.frame.replaces -> HudhudBook.card(reply.shown.card)
                        kept != null -> kept
                        else -> HudhudBook.card(requireNotNull(book))
                    }
                    val next = withContext(Dispatchers.Default) {
                        HudhudReply.chips(reply.frame, chipsFor(heard, ask, answer, names, products, reply.frame.otherWay, here), answer.options)
                    }
                    // The shop's-words question under it (the offer after a which-man tap, or M1-04's question for a word due): the
                    // owner's alone (SETTINGS, as the notebook), never on a helper's read-only copy; read from the disk on IO.
                    val card = withContext(Dispatchers.IO) {
                        if (!mayTeachWords()) null
                        else runCatching {
                            com.innovation313.roshankhata.data.HudhudAliasRead.cardAfter(tap, heard, names, products, staff, aliasStore, System.currentTimeMillis())
                        }.getOrNull()
                    }
                    Answered(heard, ask, answer, next, read.taken, card, reply)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    rereadBook()
                    Answered(heardFirst, null, HudhudBook.failed(ctx), emptyList())
                }
                if (closed) return@launch
                if (row == null) heard(result.heard, spoken)
                // …and its answer card is shown: its kind and how many it matched, never the words (8 Dec 2026, the owner: "no
                // result follows" — one copy of the report now shows whether a turn reached its card).
                cardShown = true
                HudhudListen.micLog.note(SystemClock.uptimeMillis(), HudhudListen.MicNote.ANSWER, HudhudVoiceMode.askKind(result.ask).ordinal)
                HudhudListen.micLog.note(SystemClock.uptimeMillis(), HudhudListen.MicNote.ANSWER_COUNT, HudhudVoiceMode.matched(result.ask))
                // A change to the look (text size, theme) rebuilds this screen and takes this sheet with it: it is made
                // through the door, and the new screen's sheet shows the card and its Undo (14 Nov 2026).
                result.answer.look?.let { made ->
                    applyLook(made, result.heard, input)
                    return@launch
                }
                // "Bas", "chup", "khuda hafiz": the talk is over — he answers and does not listen again.
                val stops = (result.ask as? Hudhud.Ask.Voice)?.change.let {
                    it == Hudhud.VoiceChange.QUIET || it == Hudhud.VoiceChange.OFF
                } || (result.ask as? Hudhud.Ask.Chat)?.talk == Hudhud.Talk.BYE
                if (stops) endConversation()
                // Words he could not place are said once; the microphone does not open again by itself after them.
                lastNotUnderstood = result.ask == Hudhud.Ask.Unknown
                val given = withFaithOffer(result.answer)
                show(given, speak = true, reply = result.reply, asked = result.ask, inChoice = row)
                tvAlias.textOrGone(result.taken?.let { com.innovation313.roshankhata.data.HudhudAliasWords.takenAs(aliasWords, it, Format::isolate) })
                showAliasCard(result.aliasCard)
                offerCheck(result.heard, result.ask, given, input)
                // What the talk is about now, so "uska number?" or "aur kal?" carry on: a guess counts as what it was
                // taken for; a list of names offered ("whose?") keeps the one before. A matter of faith or his own story
                // is a detour: the shop's talk goes on from where it was, not from it.
                val taken = (result.ask as? Hudhud.Ask.Guessed)?.ask ?: result.ask
                // The rule is shared with the computer's panel (HudhudDialogue.after, 26 Nov 2026).
                result.ask?.let {
                    val r = result.reply
                    talk = if (r == null) com.innovation313.roshankhata.data.HudhudDialogue.after(talkNow(), it, result.answer.reverent, System.currentTimeMillis())
                    else HudhudReply.after(talkNow(), it, result.answer.reverent, System.currentTimeMillis(), r.sig, r.frame, result.answer.figure)
                }
                // The tab follows the answer: Personal for a matter of faith or his story, the shop's for the rest.
                shownAsk = taken
                nextChips = result.next
                personal = result.answer.reverent && mayPersonal
                styleTabs()
                showChips(result.next)
            }
            job = task
            // "Thinking" is the job's own life: when it is over (answered, failed or cancelled) the look is asked again; one that
            // ended before its card was shown is written in the report with who stopped it.
            // A slow answer (a big book) is never cancelled (review, 8 Dec 2026): after ANSWER_WAIT_MS a short written note says he is
            // still looking; the real answer clears it when it comes (show() writes the note line). Only a real failure of the read
            // shows the failure card (the job's own catch). One final card, never none, never two.
            val late = Runnable {
                if (closed || job !== task || cardShown || !task.isActive) return@Runnable
                HudhudListen.micLog.note(SystemClock.uptimeMillis(), HudhudListen.MicNote.ANSWER_SLOW, (HudhudVoiceMode.ANSWER_WAIT_MS / 1000).toInt())
                note(R.string.hudhud_thinking)
            }
            view.postDelayed(late, HudhudVoiceMode.ANSWER_WAIT_MS)
            task.invokeOnCompletion {
                view.post { view.removeCallbacks(late) }
                if (!cardShown) HudhudListen.micLog.note(SystemClock.uptimeMillis(), HudhudListen.MicNote.ANSWER_LOST, stoppedBy?.takeIf { it.first === task }?.second ?: if (closed) LOST_SHEET_CLOSED else LOST_OTHER)
                // Stopped before its card came: the page is the last card's again.
                view.post { if (!closed && job === task) { liveWords = null; refresh() } }
            }
            refresh()
        }

        /** The session of whoever signed in ran out (or the counter is locked): the gate is shown and this sheet closes. */
        private fun sessionOver(): Boolean {
            if ((host as? BaseActivity)?.idleNow() != true) return false
            leaves = true
            sheet.dismiss()
            return true
        }

        /**
         * Once, after the first answer on a matter of faith or his own story, the quiet offer of a tab for such questions (22 Dec 2026,
         * [FaithMode]): the card's note and its button. Never where the owner has already chosen, and never said aloud.
         */
        private fun withFaithOffer(a: HudhudBook.Answer): HudhudBook.Answer {
            // The offer changes one of his settings, so it is not made to a cashier (22 Dec 2026).
            if (!a.reverent || mayPersonal || !HudhudGate.hudhud() || !HudhudPrefs.faithOfferDue(ctx)) return a
            if (a.open != null || a.openParty != null || a.doIt != null) return a
            HudhudPrefs.faithOfferTold(ctx)
            offerFor = a.copy(openLabel = R.string.hudhud_faith_offer_yes, doIt = {
                HudhudPrefs.setFaithMode(ctx, com.innovation313.roshankhata.data.FaithMode.REVEALED)
                note(null)
                btnOpen.visibility = View.GONE
                personal = true
                styleTabs()
                showChips(nextChips)
            })
            return offerFor!!
        }

        /** The answer that carries the offer above, or null. */
        private var offerFor: HudhudBook.Answer? = null

        /**
         * The owner's check of a test build (14 Nov 2026, [HudhudCheck]): with it on, the answer is written down on this
         * phone and he marks it right or wrong under the card; off, the row is never shown and nothing is written.
         */
        private fun offerCheck(heard: String, ask: Hudhud.Ask?, answer: HudhudBook.Answer, input: CheckLog.Input?) {
            checkRow.visibility = View.GONE
            // Matters of faith and his own story are not written into the check log: personal things stay personal.
            if (answer.reverent) return
            val language = ctx.resources.configuration.locales[0].toLanguageTag()
            host.lifecycleScope.launch {
                // The switch is read on IO with the write (2 Dec 2026, BC-604): its first read loads the file from the disk,
                // which on the main thread was a wait behind every answer. Off: no row, nothing shown, as before.
                val row = withContext(Dispatchers.IO) {
                    if (!HudhudCheck.isOn(ctx)) return@withContext null
                    // The owner's alone (22 Dec 2026, BC-1609): what is asked at the counter is not a cashier's to file or read.
                    if (!HudhudCheck.mayUse(ctx)) return@withContext null
                    runCatching { HudhudCheck.record(ctx, heard, HudhudCheck.describe(ask), HudhudCheck.heading(answer), language, input) }
                        .getOrNull()
                } ?: return@launch
                if (closed) return@launch
                // A greeting or an act he was asked for is written down, but not asked about (25 Dec 2026, BC-3908).
                if (answer.greets || answer.act != null) return@launch
                tvCheck.setText(R.string.hudhud_check_ask)
                btnRight.isEnabled = true
                btnWrong.isEnabled = true
                btnRight.setOnClickListener { markCheck(row, right = true) }
                btnWrong.setOnClickListener { markCheck(row, right = false) }
                checkRow.visibility = View.VISIBLE
            }
        }

        private fun markCheck(row: Int, right: Boolean) {
            btnRight.isEnabled = false
            btnWrong.isEnabled = false
            // Said marked only once the row is written; a write that failed leaves the two buttons (R8c-22).
            // On the app's own scope (2 Dec 2026, BC-605): the screen's scope is cancelled when the sheet's screen goes, and
            // a mark tapped just before Back was lost with it — the card had already said "marked".
            val app = ctx.applicationContext
            com.innovation313.roshankhata.data.AppScope.launch(Dispatchers.IO) {
                val done = runCatching { HudhudCheck.mark(app, row, right) }.isSuccess
                withContext(Dispatchers.Main) {
                    if (closed) return@withContext
                    if (done) tvCheck.setText(if (right) R.string.hudhud_check_marked_right else R.string.hudhud_check_marked_wrong)
                    else { btnRight.isEnabled = true; btnWrong.isEnabled = true }
                }
            }
        }

        /**
         * A question answered: what was heard, what it was taken for, the answer, and the chips that follow it; [taken], the shop's
         * word that named the man; [aliasCard], the shop's-words question to show under it.
         */
        private class Answered(
            val heard: String, val ask: Hudhud.Ask?, val answer: HudhudBook.Answer, val next: List<Hudhud.Ask>,
            val taken: com.innovation313.roshankhata.data.Alias? = null,
            val aliasCard: com.innovation313.roshankhata.data.HudhudAliasRead.Card? = null,
            /** How the answer is given (the reply plan); null: as always (a failed read). */
            val reply: Reply? = null
        )

        /** The reply plan of one answer: what it read, its frame, and what the sheet draws (HudhudReply, shared with the computer). */
        private class Reply(val sig: HudhudReply.Signals, val frame: HudhudReply.Frame, val shown: HudhudReply.Shown)

        /**
         * The reply plan for [ask] answered with [card] (null: "say it again", answered with the last card) in the talk [here] — the
         * computer's panel calls the same shared functions. [said]: the words to read the mood of ("" for a chip). Runs on
         * Dispatchers.Default: the owner's name for himself is read from the preferences.
         */
        @androidx.annotation.WorkerThread
        private fun replyFor(
            said: String, typed: Boolean, ask: Hudhud.Ask, card: com.innovation313.roshankhata.data.AnswerCard?,
            here: com.innovation313.roshankhata.data.HudhudDialogue.State, before: List<Hudhud.Ask>,
            /** The book's names, for the restate line's RESOLVED name (track A): customers and suppliers, and the products. */
            names: List<Hudhud.Name>, products: List<Hudhud.Name>
        ): Reply {
            val env = com.innovation313.roshankhata.data.HudhudPhoneEnv(ctx)
            // One shared turn with the computer's panel (HudhudTurn.plan, RV1 6.1): the outcome with its certainty, the signals and the
            // act, what was understood, the one offer, the frame and the words around the card. "Say it again" (card null) only decides
            // whether that was a miss. The manual route's chips (S7) are the screen's own (S18's context chips).
            val p = com.innovation313.roshankhata.data.HudhudTurn.plan(
                com.innovation313.roshankhata.data.AnswerBook.turnEnv(env), said, typed, ask, card, here, before, names, products,
                Locale.getDefault().toLanguageTag(), com.innovation313.roshankhata.data.AnswerBook.manualChips(env, context()), HudhudBook.say(ctx)
            )
            return Reply(p.sig, p.frame, p.shown)
        }

        /**
         * What the app knows around this question (S18, HudhudContext): Insights or Home, the hour, and the bell's own questions read when
         * the sheet opened ([starters]). Ids and enums only.
         */
        private fun context(): com.innovation313.roshankhata.data.HudhudContext =
            com.innovation313.roshankhata.data.HudhudContext(
                screen = if (host is com.innovation313.roshankhata.InsightsActivity) com.innovation313.roshankhata.data.HudhudContext.Screen.INSIGHTS
                    else com.innovation313.roshankhata.data.HudhudContext.Screen.HOME,
                hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY),
                alerts = starters
            )

        /** Whether the shop's words may be taught or confirmed here: the owner (SETTINGS, owner-only), never a helper's read-only copy. */
        @androidx.annotation.WorkerThread
        private fun mayTeachWords(): Boolean =
            !Access.locked && AnswerGate.settings() && !com.innovation313.roshankhata.data.ViewerMode.isOn(ctx)

        /** The alias row for [card], or hidden when none. */
        private fun showAliasCard(card: com.innovation313.roshankhata.data.HudhudAliasRead.Card?) {
            aliasCard = card
            if (card == null) {
                aliasRow.visibility = View.GONE
                return
            }
            tvAliasAsk.text = com.innovation313.roshankhata.data.HudhudAliasRead.text(aliasWords, card, Format::isolate)
            btnAliasYes.isEnabled = true
            btnAliasNo.isEnabled = true
            aliasButtons.visibility = View.VISIBLE
            btnAliasYes.setOnClickListener { aliasYes(card) }
            btnAliasNo.setOnClickListener { aliasNo(card) }
            aliasRow.visibility = View.VISIBLE
        }

        /**
         * Yes on the alias row. The offer's golden set takes seconds (P155-3): it runs on the app's own scope on Dispatchers.Default,
         * so Back or a new question never cuts a save in half, and the main thread only waits for the answer by suspending. The quick
         * gate (only the rows that say the word, after one full self-check per run) is the phone's until a phone measurement.
         */
        private fun aliasYes(card: com.innovation313.roshankhata.data.HudhudAliasRead.Card) {
            if (aliasCard !== card) return
            btnAliasYes.isEnabled = false
            btnAliasNo.isEnabled = false
            // The owner's session may have ended while the row stood open (Access.expireIfIdle): nothing is written then.
            if (Access.locked || !AnswerGate.settings()) {
                showAliasCard(null)
                return
            }
            val store = aliasStore
            val work = com.innovation313.roshankhata.data.AppScope.async(Dispatchers.Default) {
                com.innovation313.roshankhata.data.HudhudAliasRead.yes(
                    store, card, System.currentTimeMillis(), com.innovation313.roshankhata.data.HudhudAliasGate::quick
                )
            }
            host.lifecycleScope.launch {
                val r = work.await()
                if (closed || aliasCard !== card) return@launch
                tvAliasAsk.text = com.innovation313.roshankhata.data.HudhudAliasRead.yesText(aliasWords, card, r, Format::isolate)
                aliasButtons.visibility = View.GONE
            }
        }

        /** No on the alias row: an offer keeps nothing; "is 'X' still NAME?" answered no deletes the word (off the main thread). */
        private fun aliasNo(card: com.innovation313.roshankhata.data.HudhudAliasRead.Card) {
            if (aliasCard !== card) return
            showAliasCard(null)
            if (card is com.innovation313.roshankhata.data.HudhudAliasRead.Card.Again && !Access.locked) {
                val store = aliasStore
                com.innovation313.roshankhata.data.AppScope.launch(Dispatchers.IO) { com.innovation313.roshankhata.data.HudhudAliasRead.no(store, card) }
            }
        }

        /**
         * The chips under an answer (13 Nov 2026, the owner: "kehne wala jo keyword de raha hai, us hisaab se suggestion
         * de"): for a guess, the other meanings its words could have, then what follows the guess; for words he could
         * not place, the nearest meanings he knows; else what follows the answer.
         */
        private fun chipsFor(
            heard: String, ask: Hudhud.Ask?, answer: HudhudBook.Answer, names: List<Hudhud.Name>, products: List<Hudhud.Name>,
            /** The same question asked a third time (the reply plan's "anything else?"): the other readings of its words. */
            otherWay: Boolean = false,
            /** The talk as it stood for this turn (S18's repeat penalty). */
            here: com.innovation313.roshankhata.data.HudhudDialogue.State? = null
        ): List<Hudhud.Ask> {
            // One rule with the computer's panel (AnswerBook.chipsFor, shared since 16 Nov 2026): role-filtered and, with the app's
            // context, re-ranked and cut to three (S4, S18).
            return com.innovation313.roshankhata.data.AnswerBook.chipsFor(
                com.innovation313.roshankhata.data.HudhudPhoneEnv(ctx), heard, ask, answer.options, answer.tookAs != null || otherWay,
                names, products, topics, Locale.getDefault().toLanguageTag(), context(), here
            )
        }

        // ------------------------------------------------------------------------------------- the card

        /** The last spoken question was words he could not place ([HudhudListen.listensAgain]). */
        private var lastNotUnderstood = false

        /** The last answer that was an answer (not a change to his voice, nor the reply plan's guide): what "phir se batao" shows again. */
        private val lastReal = com.innovation313.roshankhata.data.HudhudKept<HudhudBook.Answer>()

        /** The reply plan of the card on show ([last]): its lead and tail are drawn, and [say] says what it chose. */
        private var shownFrame: HudhudReply.Frame = HudhudReply.PLAIN

        /**
         * A change to how he speaks, asked of him (14 Nov 2026, the owner's list: "ahista bolo", "chup ho jao", "awaaz
         * band karo"): made at once, kept on this phone; a new pace is heard in the very line that says it.
         */
        private fun change(c: Hudhud.VoiceChange) {
            when (c) {
                Hudhud.VoiceChange.SLOWER -> HudhudPrefs.setPace(ctx, HudhudPrefs.pace(ctx) - HudhudPrefs.PACE_STEP)
                Hudhud.VoiceChange.FASTER -> HudhudPrefs.setPace(ctx, HudhudPrefs.pace(ctx) + HudhudPrefs.PACE_STEP)
                Hudhud.VoiceChange.QUIET -> silence()
                Hudhud.VoiceChange.OFF -> { voiceOn = false; showVoiceSwitch(); silence() }
                Hudhud.VoiceChange.ON -> { voiceOn = true; showVoiceSwitch(); if (speakAllowed) voice.warmUp() }
                Hudhud.VoiceChange.AGAIN, Hudhud.VoiceChange.VOLUME -> {}
            }
        }

        /**
         * A change to the text size or the theme, made through [HudhudLookDoor] (the one place that writes a setting).
         * The sheet stops speaking and listening first: the screen under it is about to be rebuilt, and the sheet that
         * opens on the new one says the card. [inPlace] is the card on this very sheet, for a change that rebuilds nothing.
         */
        private fun applyLook(made: HudhudLook.Made, heard: String, input: CheckLog.Input?) {
            endConversation()
            silence()
            HudhudLookDoor.apply(host, made, heard, speakAllowed) { if (!closed) chip(heard, Hudhud.Ask.LookDone(made), input) }
        }

        /**
         * A pace asked for by voice is the settings' own slider: a cashier is told whose PIN opens them, and nothing changes. Quiet, off and
         * on again ask no PIN, on purpose (BC-2602): whoever stands at the counter must be able to stop his voice at once.
         */
        private fun paceRefused(c: Hudhud.VoiceChange?): Boolean =
            (c == Hudhud.VoiceChange.SLOWER || c == Hudhud.VoiceChange.FASTER) && !HudhudGate.hudhud()

        /** VOLUME changes nothing here and marks the card as about his voice, so "say it again" keeps the answer before it. */
        private fun settingsRefused() = HudhudBook.Answer(HudhudBook.Mood.CALM, label = ctx.getString(R.string.hudhud_settings),
            lines = listOf(ctx.getString(R.string.hudhud_limit_manager)), voice = Hudhud.VoiceChange.VOLUME)

        /** "None of these": the next step is his own "I did not understand", asked as any chip is, so the owner says it in other words. */
        private fun noneOfThese(words: String) {
            endConversation()
            // Under the model's rows the rest of what it could have been comes first, once ([MeantSession.none]).
            val card = choosing?.ask ?: shownAsk
            answer(words, spoken = false, input = CheckLog.Input.CHIP) { _, _, _, _, _ -> com.innovation313.roshankhata.data.HudhudAliasRead.Result(words, meant.none(card)) }
        }

        /** The opened choice is closed: the same choices again, none of them open. */
        private fun foldChoice() {
            val c = choosing ?: return
            if (job?.isActive == true) return
            stopSpeaking()
            shownAsk = (c.ask as? Hudhud.Ask.Guessed)?.ask ?: c.ask
            show(c.card, speak = false, asked = c.ask)
            showChips(c.card.options)
        }

        /** [inChoice]: the choice this answer opens in ([HudhudCards]); null for any other answer. */
        private fun show(a: HudhudBook.Answer, speak: Boolean, reply: Reply? = null, asked: Hudhud.Ask? = null, inChoice: Hudhud.Ask? = null) {
            if (paceRefused(a.voice)) { show(settingsRefused(), speak); return }
            // The guide (BC-1170) is no answer to show again: "phir se" after it is still the guide, never the guide as an answer.
            // Only an answer: the greeting or "the microphone is busy" is not what "phir se batao" asks for (R8c-21), as on the computer.
            if (reply != null && a.voice == null && !reply.frame.replaces) lastReal.keep(a, bookNow(), whoNow())
            shownFrame = reply?.frame ?: HudhudReply.PLAIN
            // The day's greeting is a line said to him, over the card's own words, never its heading (BC-1596).
            tvLead.textOrGone(if (a.greets) a.label else reply?.shown?.lead)
            tvTail.textOrGone(reply?.shown?.tail)
            // A check row belongs to the answer it was offered under; any other card shows none (offerCheck brings it back).
            checkRow.visibility = View.GONE
            // So do the shop's-words line and question ([answer] brings them back for its own card).
            tvAlias.visibility = View.GONE
            showAliasCard(null)
            last = a
            inRow = false
            choosing = when {
                a.optionCard -> HudhudCards.Choosing(a, asked)
                inChoice != null -> choosing?.let { HudhudCards.Choosing(it.card, it.ask, inChoice) }
                else -> null
            }
            liveWords = null
            showLive()
            // Every new card is read from its top, not only an asked one (BC-2740: a card of the sheet's own opened where the last was left).
            scroll.scrollTo(0, 0)
            trouble = false
            // A screen reader does not read the card out while he says it.
            view.findViewById<View>(R.id.cardHud).accessibilityLiveRegion =
                if (speak && canSay(a) && touchReader()) View.ACCESSIBILITY_LIVE_REGION_NONE else View.ACCESSIBILITY_LIVE_REGION_POLITE
            tvTook.textOrGone(a.tookAs)
            tvLabel.textOrGone(a.label.takeUnless { a.greets })
            tvFigure.textOrGone(a.figure)
            // The short part first; "Details" opens the rest in place (BC-1560).
            val short = HudhudBook.shortOf(a, asked ?: a.ask)
            tvLines.textOrGone(short.lines.joinToString("\n").takeIf { it.isNotBlank() })
            tvDetails.visibility = if (short.folded > 0) View.VISIBLE else View.GONE
            tvDetails.contentDescription = Digits.quantity(ctx.resources, R.plurals.hudhud_details_more, short.folded, short.folded)
            tvDetails.setOnClickListener {
                tvDetails.visibility = View.GONE
                tvLines.textOrGone(a.lines.joinToString("\n"))
            }
            styleGreeting(a === helloCard && ctx.resources.configuration.fontScale <= HELLO_SCALE)
            choices.removeAllViews()
            choices.visibility = View.GONE
            more.visibility = if (choosing == null) View.VISIBLE else View.GONE
            rows.removeAllViews()
            rows.visibility = if (a.rows.isEmpty()) View.GONE else View.VISIBLE
            val inflater = LayoutInflater.from(ctx)
            for (r in a.rows) {
                val row = inflater.inflate(R.layout.item_hudhud_row, rows, false)
                row.findViewById<TextView>(R.id.tvHudRowName).text = r.name
                row.findViewById<TextView>(R.id.tvHudRowFigure).text = r.figure
                row.findViewById<TextView>(R.id.tvHudRowSub).textOrGone(r.sub)
                row.setOnClickListener {
                    val screen = r.open
                    val amount = r.amount
                    val rowAsk = r.ask
                    when {
                        rowAsk != null -> {
                            // A man tapped in a which-man question (BC-930): the answer it starts may offer to remember the word.
                            val asked = shownAsk
                            tappedMan = if (asked is Hudhud.Ask.DidYouMean && asked.unsure == Hudhud.Unsure.PERSON && r.partyId in asked.men) asked to r.partyId else null
                            chip(r.name, rowAsk)
                        }
                        screen != null -> {
                            leaves = true
                            sheet.dismiss()
                            host.startActivity(Intent(host, screen))
                        }
                        r.partyId > 0 -> openParty(r.partyId, if (amount != null) HudhudBook.entryForm(amount, r.isGiven, r.time, r.note) else null)
                    }
                }
                TextFit.relax(row)
                rows.addView(row)
                TextFit.stackWhenLarge(row.findViewById(R.id.hudRowNameColumn), row.findViewById(R.id.tvHudRowFigure))
            }
            // Verses (Tawheed, hamd, the Prophet's risalat): the Arabic as quotations under his words, never said.
            verses.removeAllViews()
            verses.visibility = if (a.verses.isEmpty()) View.GONE else View.VISIBLE
            for (v in a.verses) {
                val item = inflater.inflate(R.layout.item_hudhud_verse, verses, false)
                item.findViewById<TextView>(R.id.tvVerseArabic).text = v.arabic
                item.findViewById<TextView>(R.id.tvVerseRef).text = if (v.ref.isBlank()) v.surah else v.surah dot v.ref
                verses.addView(item)
            }
            tvVerseNote.textOrGone(a.verseNote)
            showButtons(a)
            drawCards(a)
            note(if (offerFor === a) R.string.hudhud_faith_offer else null)
            a.voice?.let { change(it) }
            // What he does with it, from what was asked and what the card says; one of his acts when it was asked for ("urr ke dikhao").
            val acted = HudhudActChoice.of(a.act?.let { Hudhud.Ask.Act(it) } ?: asked, HudhudActChoice.Card(moodOf(a.mood), a.figure, a.rows.size, a.choice, a.reverent, a.greets,
                points = a.optionCard || a.pictures.isNotEmpty()))
            standsStill()
            if (acted == HudhudActing.Act.FLY) fly() else puppet.play(acted)
            // A choice of names asked by voice: "Kaunsa?" aloud and one listening (MIC-8 (b)); a second choice in a row is only written.
            val which = speak && asked != null && HudhudListen.asksWhichAloud(
                a.choice, byVoice, conversing, guessed = asked is Hudhud.Ask.Guessed, askedBefore = whichFor != null, reader = touchReader()
            )
            byVoice = false
            if (which) whichFor = a else if (!a.choice) whichFor = null
            if (which || speak && canSay(a)) {
                // The words follow once the screen is his ([sayWhenHere]).
                sayWhenHere(a)
                refresh()
            } else {
                settle(a.mood)
            }
        }

        /**
         * The choices and the pictures of [a] ([HudhudCards]). What they draw themselves is not written twice: the heading of both, a customer's
         * lines and figure beside his face, and the button to his khata. With Home's balance hidden a card of pictures shows no amount.
         */
        private fun drawCards(a: HudhudBook.Answer) {
            cards.draw(a, choosing)
            if (a.optionCard) {
                for (v in listOf<View>(tvLabel, tvLines, tvDetails, buttons)) v.visibility = View.GONE
            }
            if (a.pictures.isEmpty()) return
            tvLabel.visibility = View.GONE
            if (HudhudCardLook.person(a.pictures) != null) {
                for (v in listOf<View>(tvFigure, tvLines, tvDetails, btnOpen)) v.visibility = View.GONE
                buttons.visibility = btnReplay.visibility
            } else if (BalancePrivacy.isHidden(ctx)) {
                if (a.money && a.figure != null) tvFigure.text = HudhudCardLook.MASK
                tvLines.text = HudhudCardLook.hide(a.lines.joinToString("\n"))
                tvDetails.visibility = View.GONE
            }
        }

        /**
         * Says [a] once the screen is his again (13 Nov 2026, the owner's report: with his voice on, an answer to a
         * spoken question was not said until "Hear again"). The voice-search box hands its words back before this
         * screen is resumed and while the box still holds the microphone; a quick answer (a choice of names) was said
         * into that and lost, a slow one (a sum) came late enough to be heard. So: resumed, the sheet's window
         * focused (at most a short wait), a breath, and then the answer — if it is still the one on the card. An answer
         * whose screen came back only much later (the owner left the app meanwhile) stays on the card unsaid.
         */
        private fun sayWhenHere(a: HudhudBook.Answer) {
            speakJob?.cancel()
            val ready = SystemClock.uptimeMillis()
            speakJob = host.lifecycleScope.launch {
                host.lifecycle.withResumed { }
                withTimeoutOrNull(FOCUS_WAIT_MS) { windowFocus() }
                delay(SETTLE_MS)
                if (closed || last !== a) return@launch
                if (SystemClock.uptimeMillis() - ready > STALE_MS) settle(a.mood) else say(a)
            }
        }

        /** Returns once the sheet's window has the focus (the voice-search box has gone from in front of it). */
        private suspend fun windowFocus() {
            val decor = sheet.window?.decorView ?: return
            if (decor.hasWindowFocus()) return
            suspendCancellableCoroutine<Unit> { wait ->
                val watch = object : ViewTreeObserver.OnWindowFocusChangeListener {
                    override fun onWindowFocusChanged(hasFocus: Boolean) {
                        if (!hasFocus) return
                        decor.post { decor.viewTreeObserver.removeOnWindowFocusChangeListener(this) }
                        if (wait.isActive) wait.resume(Unit)
                    }
                }
                decor.viewTreeObserver.addOnWindowFocusChangeListener(watch)
                wait.invokeOnCancellation { decor.post { decor.viewTreeObserver.removeOnWindowFocusChangeListener(watch) } }
            }
        }

        private fun showButtons(a: HudhudBook.Answer) {
            val undo = a.lookUndo
            val canOpen = a.open != null || a.openParty != null || a.doIt != null || a.voiceSettings || a.automations || undo != null
            btnOpen.visibility = if (canOpen) View.VISIBLE else View.GONE
            (btnOpen as? TextView)?.setText(if (undo != null) R.string.undo else (a.openLabel ?: R.string.vq_open))
            btnOpen.setOnClickListener {
                when {
                    // The change just made, taken back: made through the same door, told as taken back on the new screen.
                    undo != null -> applyLook(undo, ctx.getString(R.string.undo), CheckLog.Input.CHIP)
                    a.voiceSettings -> openSettings()
                    a.automations -> AutomationsDialog.show(host)
                    a.doIt != null -> a.doIt.invoke()
                    else -> go(a)
                }
            }
            btnReplay.visibility = if (canSay(a)) View.VISIBLE else View.GONE
            buttons.visibility = if (canOpen || canSay(a)) View.VISIBLE else View.GONE
        }

        /** He says an answer when his voice is on and it is no guess or choice ([HudhudBook.Answer.quiet]). */
        private fun canSay(a: HudhudBook.Answer): Boolean = speakAllowed && voiceOn && !a.quiet

        /** Whether the voice says the app's own words (else the card is asked again in the voice's language). */
        private fun sameWords(plan: HudhudVoice.Plan): Boolean {
            val app = ctx.resources.configuration.locales[0]
            val said = plan.words.resources.configuration.locales[0]
            return app.language == said.language && app.script == said.script
        }

        /**
         * Says [a] in full ([HudhudBook.speech]) with the phone's voice for the app's language, or not at all; the card is asked again in
         * the Urdu words for Roman Urdu, which an Urdu voice reads. What he leaves out he says once on the card.
         */
        private fun say(a: HudhudBook.Answer) {
            if (!canSay(a) && whichFor !== a) return
            takeTurnFromMic()
            // What he was saying ends first (Hear again while he speaks), then he speaks from the moment the answer is
            // his to say, not only once the engine starts: no stale "Listening…" while the phone's voice wakes up.
            voiceJob?.cancel()
            hush()
            // He is speaking from here (BC-792), not only once the engine starts: a tap on the microphone while the voice is got
            // ready is a tap that cuts his speech ([listen]), and the conversation does not count him as quiet. Every way out of
            // this job before [speakNow] puts it back; a cancel comes with [silence], whose [hush] puts it back.
            talking = true
            // Only this say() may put it back: an older job that was cancelled but ran on past its plan never unmarks a newer one.
            val turn = ++sayTurn
            fun notSaying() { if (sayTurn == turn) { talking = false; refresh() } }
            refresh()
            // What the reply plan chose to say of the card on show (all of it for any other card).
            val frame = if (last === a) shownFrame else HudhudReply.PLAIN
            voiceJob = host.lifecycleScope.launch {
                // The phone's voice may never come back with a plan: after a while the answer stays written, and he says so (BC-1598).
                var answered = false
                val plan = withTimeoutOrNull(HudhudListen.VOICE_WAIT_MS) { voice.plan().also { answered = true } }
                if (closed || last !== a) { notSaying(); return@launch }
                if (!answered) {
                    HudhudListen.micLog.note(SystemClock.uptimeMillis(), HudhudListen.MicNote.VOICE_LOST, 0)
                    notSaying()
                    note(R.string.hudhud_voice_failed)
                    settle(a.mood)
                    return@launch
                }
                if (plan == null) {
                    notSaying()
                    note(R.string.hudhud_no_voice)
                    settle(a.mood)
                    return@launch
                }
                // A choice of names: the question alone, never a name or a figure of its rows.
                if (whichFor === a) {
                    speakNow(a, plan.words.getString(R.string.hudhud_which_one), plan)
                    return@launch
                }
                val ask = a.ask
                // The guide (BC-1170, the plan's lead only): nothing of a card is said, so none is asked again in the voice's language.
                val leadOnly = frame.speak == HudhudReply.Speak.LEAD_ONLY
                val card = if (leadOnly || sameWords(plan) || ask == null || a.spoken != null) a else try {
                    withContext(Dispatchers.IO) { HudhudBook.answer(plan.words, dao, ask, parties.await()) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
                if (closed || last !== a) { notSaying(); return@launch }
                val hidden = BalancePrivacy.isHidden(ctx)
                // Only what the plan says of the card (BRIEF: the figure; CALM: the first line); the secrets filter is the speech's own.
                val said = card?.let { HudhudBook.speech(plan.words, HudhudBook.spokenPart(it, frame), hidden) }
                when {
                    said == null && a.money && hidden && !leadOnly -> note(R.string.hudhud_quiet)
                    said?.leftOutMoney == true -> note(R.string.hudhud_quiet)
                }
                // The plan's lead and tail around it, in the voice's words; with nothing of the card to say, nothing is said (the
                // guide says its lead alone).
                // What was understood and the offer (track A), in the voice's own words, around what is said of the card.
                val extras = ask?.let { q -> com.innovation313.roshankhata.data.AnswerBook.extras(com.innovation313.roshankhata.data.HudhudPhoneEnv(plan.words), q, frame) }
                val speech = HudhudReply.speech(frame, said?.text, extras, HudhudBook.say(plan.words))?.let { HudhudBook.Speech(it, said?.leftOutMoney == true) }
                if (speech == null) {
                    notSaying()
                    settle(a.mood)
                    return@launch
                }
                speakNow(a, speech.text, plan)
            }
        }

        private fun speakNow(a: HudhudBook.Answer, text: String, plan: HudhudVoice.Plan) {
            // A bright trill before good news, the hoopoe's own call before the rest (only when bird calls are on) — and
            // none before a matter of faith or his own story, which he tells in his plain voice (14 Nov 2026).
            val call = when {
                a.reverent -> null
                a.mood == HudhudBook.Mood.GOOD -> HudhudChirp.Kind.GLAD
                else -> HudhudChirp.Kind.HOOP
            }
            // A Stop chip while it is spoken (17 Nov 2026, audit L036; since 22 Dec for every spoken answer, not only a long one).
            showStopChip()
            talking = true
            refresh()
            // A voice whose end never comes: past the longest it can take it is over, and the sheet is his again.
            speechOver?.let { view.removeCallbacks(it) }
            val over = Runnable {
                speechOver = null
                if (closed || !talking || last !== a) return@Runnable
                HudhudListen.micLog.note(SystemClock.uptimeMillis(), HudhudListen.MicNote.VOICE_LOST, 1)
                hush()
                hideStopChip()
                settle(a.mood)
            }
            speechOver = over
            val longest = HudhudListen.speechLongest(text.length, HudhudPrefs.style(ctx).rate * HudhudPrefs.pace(ctx))
            view.postDelayed(over, longest)
            fun ended() {
                talking = false
                sounding = false
                if (speechOver === over) { view.removeCallbacks(over); speechOver = null }
                view.removeCallbacks(awayTooLong)
                sign.quiet()
            }
            voice.speak(text, plan, chirp = call, listener = object : HudhudVoice.Listener {
                override fun onStart() {
                    if (closed) return
                    HudhudListen.micLog.note(SystemClock.uptimeMillis(), HudhudListen.MicNote.SPEAK_START)
                    sounding = true
                    // The kind of answer alone goes to the shade, never a word of it.
                    sign.speaking(if (a.money || a.rows.isNotEmpty()) SpeakingFlow.Kind.KHATA else SpeakingFlow.Kind.OTHER, longest)
                    refresh()
                }

                override fun onDone() {
                    // Said to its end only when no stop of the sheet's made this "done" ([hush]) and it is still the answer.
                    val toEnd = !hushing && last === a
                    ended()
                    HudhudListen.micLog.note(
                        SystemClock.uptimeMillis(), if (toEnd) HudhudListen.MicNote.SPEAK_END else HudhudListen.MicNote.SPEAK_STOPPED
                    )
                    if (closed) return
                    hideStopChip()
                    settle(a.mood, spokenToEnd = if (toEnd) a else null)
                }

                // A call or another app cut him short: not the end of his answer, so nothing listens after it.
                override fun onInterrupted() {
                    ended()
                    HudhudListen.micLog.note(SystemClock.uptimeMillis(), HudhudListen.MicNote.SPEAK_STOPPED, 2)
                    if (closed) return
                    hideStopChip()
                    settle(a.mood)
                }

                override fun onFailed() {
                    ended()
                    HudhudListen.micLog.note(SystemClock.uptimeMillis(), HudhudListen.MicNote.SPEAK_STOPPED, 1)
                    if (closed) return
                    hideStopChip()
                    note(R.string.hudhud_voice_failed)
                    settle(a.mood)
                }
            })
        }

        /**
         * Stop, in front of the chips while a long answer is spoken (17 Nov 2026, audit L036: his story ran to its end with no way to
         * stop it but the speaker switch or a word). A tap ends the speaking and the conversation's listening after it; the card stays.
         */
        private fun showStopChip() {
            stopChip = chipView(ctx.getString(R.string.followup_queue_stop)) { stopSpeaking() }
            drawChips()
        }

        private fun hideStopChip() {
            if (stopChip == null) return
            stopChip = null
            drawChips()
        }

        private var taps = 0
        private var flight: HudhudFlightView? = null
        private var walk: ValueAnimator? = null

        /** A finger drawn across him: he walks that way in little hops, stops, and walks back (26 Dec 2026, the owner). */
        @SuppressLint("ClickableViewAccessibility")
        private fun walksWhenStroked() {
            val slop = ViewConfiguration.get(ctx).scaledTouchSlop
            var downX = 0f
            stage.setOnTouchListener { v, e ->
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> downX = e.rawX
                    MotionEvent.ACTION_MOVE -> if (abs(e.rawX - downX) > slop) v.cancelLongPress()
                    MotionEvent.ACTION_UP -> if (abs(e.rawX - downX) > slop * 2) {
                        val cancel = MotionEvent.obtain(e).apply { action = MotionEvent.ACTION_CANCEL }
                        v.onTouchEvent(cancel)
                        cancel.recycle()
                        stroll(e.rawX - downX)
                        return@setOnTouchListener true
                    }
                }
                false
            }
        }

        private fun stroll(drag: Float) {
            if (crossing || coming) return
            walk?.finish()
            flight?.end()
            if (closed || reverent() || look.shown != HudhudVoiceMode.Phase.IDLE || !Motion.enabled(ctx)) return
            val stood = stage.translationX
            val parent = stage.parent as? View ?: return
            // his own units: the side of his square is 512 of them
            val unit = minOf(stage.width, stage.height) / HudhudFigure.SIDE.toFloat()
            if (unit <= 0f) return
            val far = HudhudGait.MOST * unit
            val toRight = minOf(far, parent.width - stage.right - stood).coerceAtLeast(0f)
            val toLeft = minOf(far, stage.left + stood).coerceAtLeast(0f)
            // no room that way: he goes the other
            val reach = if (drag > 0f && toRight > far / 3f || toLeft <= far / 3f) toRight else -toLeft
            if (abs(reach) <= 0f) return
            val units = reach / unit
            val way = puppet.way(units) ?: return
            val heading = if (units < 0f) -1 else 1
            val whole = HudhudGait.whole(way)
            walk = ValueAnimator.ofFloat(0f, whole).apply {
                duration = whole.toLong()
                interpolator = LinearInterpolator()
                addUpdateListener { a ->
                    val ms = a.animatedValue as Float
                    val at = HudhudGait.there(way, ms, heading)
                    // until his walking pictures are read he stays where he is
                    if (puppet.walks(way, ms)) {
                        puppet.walking = at
                        perch(stood + at.x * unit)
                        aloft(0f, at.heading)
                    }
                }
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        puppet.walking = null
                        perch(stood)
                        aloft(0f, facing())
                    }
                })
                start()
            }
        }

        // ---- he comes flying (31 Dec 2026, his film)

        /** He is still to come, not on the page yet; [coming]: he is in the air. */
        private var arriving = false
        private var coming = false
        private val arriveNow = Runnable { arrive() }

        /** The page without him and his greeting, until he is here. */
        private fun unseen(yes: Boolean) {
            stage.alpha = if (yes) 0f else 1f
            feet.visibility = if (yes) View.INVISIBLE else stage.visibility
            ground.away = yes
            column.alpha = if (yes) 0f else 1f
        }

        /** From over the page's left edge down to his place, then his greeting; where he has no room, or is asked already, he simply stands there. */
        private fun arrive() {
            if (!arriving) return
            arriving = false
            view.removeCallbacks(arriveNow)
            unseen(false)
            val ready = greets && puppet.drawn && stage.height > 0 && (look.shown == HudhudVoiceMode.Phase.IDLE || look.shown == HudhudVoiceMode.Phase.SPEAKING)
            if (closed || !ready || !Motion.enabled(ctx)) return
            val from = -(view.width + stage.width) / 2f
            val high = stage.height * ARRIVE_HIGH
            coming = true
            puppet.play(HudhudActing.Act.ARRIVE)
            column.alpha = 0f
            airborne({ t -> column.alpha = ((t - 0.7f) / 0.3f).coerceIn(0f, 1f); HudhudFlight.arrive(t, from, high) }) {
                coming = false
                column.alpha = 1f
                if (closed) return@airborne
                puppet.play(HudhudActing.Act.SALAAM)
                refresh()
                view.requestLayout()
            }
        }

        /**
         * Carries him along [path] for as long as he flies: where he is and what his wings and legs do follow one time, his own ([HudhudActing.flight]).
         * Ended before he has landed (the microphone, a question) he comes down where he was going. [landed]: he stands.
         */
        private fun airborne(path: (Float) -> HudhudFlight.Step, landed: () -> Unit) {
            var over = false
            fun put(s: HudhudFlight.Step) { perch(s.x); aloft(s.lift, s.heading, s.scale, s.face) }
            fun down() {
                if (over) return
                over = true
                val end = path(1f)
                val x = stage.translationX; val lift = -stage.translationY; val size = stage.scaleY
                if (closed || lift < 1f && abs(x - end.x) < 1f || !Motion.enabled(ctx)) { put(end); landed(); return }
                view.post {
                    if (closed) { put(end); landed(); return@post }
                    walk = ValueAnimator.ofFloat(0f, 1f).apply {
                        duration = DOWN_MS
                        interpolator = MotionKit.STANDARD
                        addUpdateListener { a ->
                            val u = a.animatedValue as Float
                            perch(x + (end.x - x) * u)
                            aloft(lift * (1f - u), HudhudFlight.faces(end.x), size + (1f - size) * u)
                        }
                        addListener(object : AnimatorListenerAdapter() { override fun onAnimationEnd(animation: Animator) { put(end); landed() } })
                        start()
                    }
                }
            }
            put(path(0f))
            walk = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = AIR_MOST_MS
                interpolator = LinearInterpolator()
                addUpdateListener { a ->
                    if (over) return@addUpdateListener
                    val t = puppet.flight
                    if (t < 0f || a.animatedFraction >= 1f) { down(); view.post { cancel() } } else put(path(t))
                }
                addListener(object : AnimatorListenerAdapter() { override fun onAnimationEnd(animation: Animator) { down() } })
                start()
            }
        }

        /** A matter of faith is on the page, or its tab is open (31 Dec 2026, the owner, BC-3955): he stands by it with respect; no flight, no dance, no walk. */
        private fun reverent(): Boolean = personal && mayPersonal || last?.reverent == true

        /** What he was at in the air or on his way ends as soon as such a page comes. */
        private fun standsStill() {
            if (!reverent()) return
            view.removeCallbacks(tapsDone)
            taps = 0
            val stunt = (flight?.left() ?: 0L) > 0L || crossing
            flight?.end()
            walk?.finish()
            if (stunt) puppet.play(HudhudActing.Act.PLAIN)
        }

        /** The whole of him [px] over his ground, looking to [heading]: his shadow stays on it. */
        private fun aloft(px: Float, heading: Int, scale: Float = 1f, face: Float = heading.toFloat()) {
            stage.pivotX = stage.width / 2f
            stage.pivotY = stage.height * HudhudFeet.GROUND / HudhudFeet.DRAWING
            stage.translationY = -px
            stage.scaleX = face * scale
            stage.scaleY = scale
            ground.aloft(px, heading)
            feet.aloft(px, stage.height.toFloat())
        }

        private val tapsDone = Runnable { taps = 0 }

        /**
         * Taps on Hudhud (25 and 28 Dec 2026, the owner: a different act for each): one, he flies to the other side of the page and sits there; two, there and back;
         * three, over there and then his dance. He leaves at the first of them (1 Jan 2027, the owner: he waited to see whether another came), and what the others
         * ask follows when he has landed. While he speaks or listens one tap is "that is all", as the round button's stop (26 Dec 2026, the owner: a tap did
         * nothing until he had finished); while he thinks he goes on.
         */
        private fun tapped() {
            Motion.confirm(stage)
            val busy = look.shown
            val stops = talking || busy == HudhudVoiceMode.Phase.LISTENING || busy == HudhudVoiceMode.Phase.SPEAKING
            if (!stops && coming) return
            view.removeCallbacks(tapsDone)
            if (stops) {
                flight?.end()
                walk?.finish()
                taps = 0
                finishByTap()
                return
            }
            taps++
            view.postDelayed(tapsDone, TAPS_MS)
            // In the air he flies to his end; a tap that is not one of a quick few is no second flight.
            if (crossing) { if (taps in 2..3) asked = taps; return }
            flight?.end()
            walk?.finish()
            if (closed || busy != HudhudVoiceMode.Phase.IDLE) return
            if (reverent()) puppet.play(HudhudActing.Act.NOD) else cross()
        }

        /** How many quick taps his flight in hand was asked with. */
        private var asked = 1

        /** A finger held on him: he listens, as if the microphone was pressed (28 Dec 2026, the owner). */
        private fun held() {
            view.removeCallbacks(tapsDone)
            taps = 0
            if (closed || look.shown != HudhudVoiceMode.Phase.IDLE) return
            flight?.end()
            walk?.finish()
            Motion.confirm(stage)
            listen()
        }

        /** The side of the page he sits on: -1 left, 1 right, 0 its middle, where he begins. [crossing]: he is on his way over. */
        private var perched = 0
        private var crossing = false

        /** Under the words, never over them: from where he is to the other side of the page, and there he stays; the next tap brings him over again. */
        private fun cross() {
            flight?.end()
            walk?.finish()
            if (closed || reverent() || look.shown != HudhudVoiceMode.Phase.IDLE || !puppet.drawn || !Motion.enabled(ctx)) return
            val parent = stage.parent as? View ?: return
            growing?.finish()
            val from = stage.translationX
            val right = perched <= 0
            val to = HudhudFlight.perch(right, (parent.width - stage.width) / 2f, stage.width.toFloat())
            val high = HudhudFlight.over(stage.height.toFloat())
            crossing = true
            asked = 1
            puppet.play(HudhudActing.Act.CROSS)
            airborne({ t -> HudhudFlight.cross(t, from, to, high) }) {
                crossing = false
                perched = if (right) 1 else -1
                if (closed) return@airborne
                view.requestLayout()
                val more = asked
                asked = 1
                if (more == 2) cross() else if (more == 3 && !reverent()) puppet.play(HudhudActing.Act.DANCE)
            }
        }

        /** Which way he looks where he stands: over the page. */
        private fun facing(): Int = HudhudFlight.faces(stage.translationX)

        /**
         * Ended now, where it was going. Android's own end() on one that is over already plays its last frame once more: a tap threw him from his
         * side to the middle, where he had stood when he last grew, and he flew half the page (1 Jan 2027, the owner's recording, BC-3956).
         */
        private fun ValueAnimator.finish() { if (isStarted) end() }

        /** He and his shadow, [x] px from the middle; the light stays in the page's own middle. */
        private fun perch(x: Float) {
            stage.translationX = x
            feet.translationX = x
            ground.translationX = x
        }

        private fun fly() {
            flight?.end()
            walk?.finish()
            if (reverent()) return
            puppet.play(HudhudActing.Act.FLY)
            val window = sheet.window?.decorView as? android.view.ViewGroup ?: return
            flight = HudhudFlightView.start(window, puppet) { gone ->
                feet.visibility = if (gone) View.INVISIBLE else View.VISIBLE
                ground.away = gone
            }
        }

        private fun moodOf(m: HudhudBook.Mood): AnswerCard.Mood = when (m) {
            HudhudBook.Mood.GOOD -> AnswerCard.Mood.GOOD
            HudhudBook.Mood.CARE -> AnswerCard.Mood.CARE
            HudhudBook.Mood.CALM -> AnswerCard.Mood.CALM
        }

        /**
         * Where he rests after an answer: glad of good news a moment, concerned while there is something to see to.
         * [spokenToEnd]: the answer his voice has just said to its end — the one moment the conversation may listen again
         * ([listenSoon]). Every other rest (an answer not said aloud, a stop, a failure, the voice turned off) ends the
         * conversation: the microphone never opens by itself without his answer having been heard to its end (7 Dec 2026).
         */
        private fun settle(mood: HudhudBook.Mood, spokenToEnd: HudhudBook.Answer? = null) {
            if (spokenToEnd != null && conversing) {
                // The conversation listens again in a breath: he turns to listen at once (no glad pose flicked in between),
                // and the look stays "listening" through the breath ([HudhudVoiceMode.phase]'s rearming).
                listenSoon(spokenToEnd)
                if (listenAgain != null) {
                    refresh()
                    return
                }
            }
            if (spokenToEnd == null && conversing) {
                HudhudListen.micLog.note(SystemClock.uptimeMillis(), HudhudListen.MicNote.REOPEN_REFUSED, HudhudListen.Reopen.NOT_SPOKEN.ordinal)
                endConversation(END_NOT_REOPENED)
                // A card he does not say (a choice, a guess) ended the talk: one written line says how to go on, never on his greeting.
                if (last?.quiet == true && last !== helloCard && tvNote.visibility != View.VISIBLE) note(R.string.hudhud_conversation_wait)
            }
            refresh()
        }

        private fun go(a: HudhudBook.Answer) {
            val party = a.openParty
            val screen = a.open
            val intent = when {
                party != null -> Intent(host, PartyDetailActivity::class.java).putExtra(PartyDetailActivity.EXTRA_PARTY_ID, party)
                // Asked from the very screen the answer comes from (Insights' microphone): the sheet closes onto it,
                // unless the answer opens it on days of its own.
                screen != null && screen == host.javaClass && a.openExtras == null -> null
                screen != null -> Intent(host, screen)
                else -> return
            }
            a.openExtras?.let { intent?.putExtras(it) }
            leaves = true
            sheet.dismiss()
            intent?.let { host.startActivity(it) }
        }

        /** His page; [extras] the entry form filled in, when he was offered for an entry. */
        private fun openParty(id: Long, extras: android.os.Bundle? = null) {
            leaves = true
            sheet.dismiss()
            val intent = Intent(host, PartyDetailActivity::class.java).putExtra(PartyDetailActivity.EXTRA_PARTY_ID, id)
            extras?.let { intent.putExtras(it) }
            host.startActivity(intent)
        }

        // ------------------------------------------------------------------------------------- chips

        /** The questions he always knows, as chips: one rule with the computer's panel (AnswerBook.usualChips). */
        private fun usualChips(): List<Hudhud.Ask> =
            com.innovation313.roshankhata.data.AnswerBook.usualChips(com.innovation313.roshankhata.data.HudhudPhoneEnv(ctx))

        /**
         * The chips under the card (13 Nov 2026): [first] — what follows from the answer, the choices it offers, or the
         * nearest questions to words he could not place — then the day's own (while his first card is up) and his
         * usual ones; each once, each with its own words.
         */
        private fun showChips(first: List<Hudhud.Ask>) {
            showChoices(first)
            val list = LinkedHashMap<Hudhud.Ask, String>()
            if (personal && mayPersonal) {
                // The Personal tab: his story and the matters of faith, none of them offered under its own card.
                val onShow = if (last?.reverent == true) shownAsk else null
                for (a in HudhudBook.personalChips()) {
                    if (a == onShow) continue
                    HudhudBook.chipLabel(ctx, a)?.let { list[a] = it }
                }
            } else {
                nextChips = first
                val opening = last === helloCard
                for (a in first + (if (opening) starters else emptyList()) + usualChips()) {
                    if (a in list) continue
                    // The same question over another span says its span (the card's own words for its chips).
                    (last?.optionLabels?.get(a) ?: HudhudBook.chipLabel(ctx, a))?.let { list[a] = it }
                }
            }
            offered = list.map { (ask, words) -> words to ask }
            drawChips()
        }

        /**
         * The chips in two lines at most (23 Dec 2026, BC-2951; one row of up to fifteen ran off the edge with no sign of it): four while
         * he only greets, three under an answer, fewer where the words are long ([ChipRows]); every other question is in the list "More" opens.
         */
        private fun drawChips() {
            val room = chips.width - chips.paddingLeft - chips.paddingRight
            if (room <= 0) {
                // Not laid out yet: drawn once it is.
                if (!chipsWait) { chipsWait = true; chips.doOnNextLayout { chips.post { chipsWait = false; if (!closed) drawChips() } } }
                return
            }
            val gap = (8 * ctx.resources.displayMetrics.density).toInt()
            fun wide(v: View): Int {
                v.measure(View.MeasureSpec.makeMeasureSpec(room, View.MeasureSpec.AT_MOST), View.MeasureSpec.UNSPECIFIED)
                return v.measuredWidth
            }
            if (greets) { drawFirstChips(room, gap); return }
            val max = if (last == null || last === helloCard) ChipRows.OPENING else ChipRows.ANSWER
            val views = offered.take(ChipRows.CONSIDERED).map { (words, ask) -> chipView(words) { chip(words, ask) } }
            // The rest is what is not on show, whatever its place.
            val more = chipView(ctx.getString(R.string.more_options), muted = true) { moreQuestions() }
            onShow = ChipRows.pick(views.map(::wide), wide(more), gap, room, max, stopChip?.let(::wide) ?: 0)
            chips.removeAllViews()
            val row = listOfNotNull(stopChip) + onShow.map { views[it] } + (if (onShow.size < offered.size) listOf(more) else emptyList())
            for (v in row) chips.addView(v, ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }

        /** The first screen's four buttons, two by two: today's sale, who owes most, today's summary, more. */
        private fun drawFirstChips(room: Int, gap: Int) {
            val wanted = listOf(
                Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_TODAY), Hudhud.Ask.Figure(VoiceQuestion.Kind.WHO_OWES_MOST), Hudhud.Ask.Today
            )
            val first = wanted.map { ask -> offered.indexOfFirst { it.second == ask } }.filter { it >= 0 }
            onShow = (first + offered.indices.filter { it !in first }).take(wanted.size)
            chips.removeAllViews()
            // While he speaks "Stop" stands in the place of "More": a button of its own made a third line, and the page moved with it (BC-3947).
            val views = onShow.map { val (words, ask) = offered[it]; chipView(words) { chip(words, ask) } } +
                (stopChip ?: chipView(ctx.getString(R.string.more_options), muted = true) { moreQuestions() })
            for (v in views) chips.addView(v, ViewGroup.LayoutParams((room - gap) / 2, ViewGroup.LayoutParams.WRAP_CONTENT))
        }

        /** The questions not on a chip, as the app's one list ([ChoiceSheet]); one picked is asked as its chip would be. */
        private fun moreQuestions() {
            val rest = offered.filterIndexed { i, _ -> i !in onShow }
            ChoiceSheet.show(host, ctx.getString(R.string.hudhud_ask), rest.map { ChoiceSheet.Option(it.first, icon = R.drawable.ic_menu_help) }) { i ->
                if (!closed) rest[i].let { (words, ask) -> chip(words, ask) }
            }
        }

        private fun chipView(words: String, muted: Boolean = false, tap: () -> Unit) = TextView(ctx).apply {
            val density = ctx.resources.displayMetrics.density
            text = words
            textSize = 14f
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            gravity = Gravity.CENTER
            minHeight = (48 * density).toInt()
            setPaddingRelative((14 * density).toInt(), (6 * density).toInt(), (14 * density).toInt(), (6 * density).toInt())
            setTextColor(ContextCompat.getColor(ctx, if (muted) R.color.text_muted else R.color.brand_green_text))
            background = ContextCompat.getDrawable(ctx, if (muted) R.drawable.bg_hudhud_leave else R.drawable.bg_hudhud_chip)
            isClickable = true
            isFocusable = true
            setOnClickListener { tap() }
        }

        /**
         * While he waits for a choice ("diye ya liye?", "which Ali?") only its answers are offered, straight under the question, and a way
         * out; the general chips come back with the next answer (23 Dec 2026, the owner's rule: a tap on the wrong row is easy, and money
         * may hang on it). Cancel is the word he already takes for "leave it": the question is forgotten.
         */
        private fun showChoices(first: List<Hudhud.Ask>) {
            choices.removeAllViews()
            val a = last
            // Choices drawn as rows in the card are not offered a second time under it.
            val waits = a != null && !a.optionCard && com.innovation313.roshankhata.data.AnswerBook.waitsForChoice(shownAsk, a.options, a.choice)
            if (a != null && waits) {
                for (o in first.distinct()) if (o in a.options) {
                    val words = a.optionLabels[o] ?: HudhudBook.chipLabel(ctx, o) ?: continue
                    addChoice(words) { chip(words, o) }
                }
                val leave = ctx.getString(R.string.cancel)
                addChoice(leave, muted = true) { chip(leave, Hudhud.Ask.Chat(Hudhud.Talk.ADDRESS)) }
            }
            choices.visibility = if (waits) View.VISIBLE else View.GONE
            more.visibility = if (waits || choosing != null) View.GONE else View.VISIBLE
        }

        private fun addChoice(words: String, muted: Boolean = false, at: Int = -1, tap: () -> Unit) {
            val density = ctx.resources.displayMetrics.density
            choices.addView(TextView(ctx).apply {
                text = words
                textSize = 14f
                maxLines = 2
                gravity = Gravity.CENTER
                minHeight = (48 * density).toInt()
                setPaddingRelative((14 * density).toInt(), (6 * density).toInt(), (14 * density).toInt(), (6 * density).toInt())
                setTextColor(ContextCompat.getColor(ctx, if (muted) R.color.text_muted else R.color.brand_green_text))
                // The way out is quieter than the answers: a line around it, no fill.
                background = ContextCompat.getDrawable(ctx, if (muted) R.drawable.bg_hudhud_leave else R.drawable.bg_hudhud_chip)
                isClickable = true
                isFocusable = true
                setOnClickListener { tap() }
            }, at, ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }

        /** A tab chosen by hand: the chips under the card are that tab's; the card itself is left as it is. */
        private fun selectTab(toPersonal: Boolean) {
            if (personal == toPersonal) return
            personal = toPersonal
            standsStill()
            styleTabs()
            showChips(nextChips)
        }

        /** The open tab in the app's green with a line under it, the other in the muted ink (lesson 60: marks are night-aware). */
        private fun styleTabs() {
            // Never on the page by themselves (31 Dec 2026, the owner): only while his own questions are open, asked for in his settings.
            hudTabs.visibility = if (mayPersonal && personal) View.VISIBLE else View.GONE
            for ((tab, open) in listOf(tabAsk to !personal, tabPersonal to personal)) {
                tab.isSelected = open
                tab.setTextColor(ContextCompat.getColor(ctx, if (open) R.color.brand_green_text else R.color.text_muted))
                tab.setTypeface(null, if (open) Typeface.BOLD else Typeface.NORMAL)
                tab.background = if (open) ContextCompat.getDrawable(ctx, R.drawable.bg_hudhud_tab_on) else null
            }
        }

        // ------------------------------------------------------------------------------------- Hudhud himself

        /** The box's own hint: while he listens, the last of what he heard, or an example before the first word. */
        private fun showHint() {
            val said = partial
            etAsk.hint = when {
                look.shown != HudhudVoiceMode.Phase.LISTENING -> ctx.getString(R.string.hudhud_ask)
                // His words stand on the page, and the bars of his voice here.
                liveOn -> ""
                said != null -> if (said.length > HEARD_TAIL) "\u2026" + said.takeLast(HEARD_TAIL).trimStart() else said
                ears.open -> ctx.getString(R.string.hudhud_vm_example)
                else -> ctx.getString(R.string.hudhud_ask)
            }
        }

        /** The words on the page ([showLive]), and the question being looked up; null: an answer is there, or nothing was asked. */
        private var liveOn = false
        private var liveWords: String? = null
        /** The chips stood there when the page became his alone: they come back with the card. */
        private var chipsAway = false
        private val liveSoon = Runnable { if (!closed) showLive(late = true) }

        /**
         * The page while he listens and looks (31 Dec 2026, his film): the card and the chips leave it, the owner's words stand large in
         * the middle over him, and "Looking…" under them. Where he has asked something ("Which Saleem?") the card stays: the answer is read
         * from it. A question that was typed or tapped is usually answered before the eye has moved, so its card gives way only after
         * [LIVE_AFTER_MS] ([late]).
         */
        private fun showLive(late: Boolean = false) {
            val waits = choices.visibility == View.VISIBLE || choosing?.let { it.opened == null || inRow } == true
            val hears = look.shown == HudhudVoiceMode.Phase.LISTENING && ears.listening && !waits
            val looks = liveWords != null && (liveOn || look.shown == HudhudVoiceMode.Phase.THINKING) && !waits && !hears
            val on = hears || looks && (liveOn || late)
            view.removeCallbacks(liveSoon)
            if (looks && !on) view.postDelayed(liveSoon, LIVE_AFTER_MS)
            if (on) {
                val words = if (looks) liveWords.orEmpty() else partial.orEmpty()
                val tail = liveTail(words)
                if (tvLive.text.toString() != tail) tvLive.text = tail
                tvLooks.visibility = if (looks) View.VISIBLE else View.INVISIBLE
            }
            wave.visibility = if (on && hears) View.VISIBLE else View.GONE
            if (on == liveOn) return
            liveOn = on
            live.visibility = if (on) View.VISIBLE else View.GONE
            column.visibility = if (on) View.INVISIBLE else View.VISIBLE
            if (on && more.visibility == View.VISIBLE) { chipsAway = true; more.visibility = View.INVISIBLE }
            if (!on && chipsAway) { chipsAway = false; if (more.visibility == View.INVISIBLE) more.visibility = View.VISIBLE }
            val comes = if (on) live else column
            comes.animate().cancel()
            comes.alpha = 1f
            if (Motion.enabled(ctx)) { comes.alpha = 0f; comes.animate().alpha(1f).setDuration(LIVE_FADE_MS).setInterpolator(MotionKit.STANDARD).start() }
        }

        /** The last of [words] that stand whole in the page's three lines: the size of the letters and of the page is the same from the first word on. */
        private fun liveTail(words: String): String {
            val short = if (words.length > LIVE_TAIL) words.takeLast(LIVE_TAIL).substringAfter(' ') else words
            val room = (tvLive.width - tvLive.paddingLeft - tvLive.paddingRight) * LIVE_LINES
            var tail = short
            if (room > 0f) while (tail.contains(' ') && tvLive.paint.measureText(tail) > room) tail = tail.substringAfter(' ')
            return if (tail.length < words.length) "\u2026" + tail else tail
        }

        private fun note(words: Int?) {
            tvNote.textOrGone(words?.let { ctx.getString(it) })
        }

        /** While he speaks and the Stop chip is not in its row (large text, the keyboard), the speaker button is the stop. */
        private fun stopsAtTop(): Boolean = talking && (!level.chips || more.visibility == View.GONE)

        private fun showVoiceSwitch() {
            if (stopsAtTop()) {
                btnVoice.setImageResource(R.drawable.ic_stop_listening)
                btnVoice.contentDescription = ctx.getString(R.string.followup_queue_stop)
                return
            }
            val on = voiceOn
            btnVoice.setImageResource(if (on) R.drawable.ic_volume_on else R.drawable.ic_volume_off)
            btnVoice.contentDescription = ctx.getString(if (on) R.string.hudhud_voice_on else R.string.hudhud_voice_off)
        }

        // --------------------------------------------------------------------------------------- the conversation

        /**
         * The talk is over (or was never begun): no more listening by himself. [why] goes to the mic report when a conversation
         * really ends (END_OWNER, END_SILENCE, END_FAULT, END_TURNS, END_NOT_REOPENED); the look is asked again.
         */
        fun endConversation(why: Int = END_OWNER) {
            val was = conversing
            conversing = false
            listenAgain?.let { view.removeCallbacks(it) }
            listenAgain = null
            if (was) HudhudListen.micLog.note(SystemClock.uptimeMillis(), HudhudListen.MicNote.CONVERSATION_END, why)
            if (!closed) refresh()
        }

        /**
         * After his spoken answer [a] has ended by itself he listens again (14 Nov 2026, the conversation), by the one rule
         * [HudhudListen.reopen] (7 Dec 2026): once per answer, never after silence, a fault or words he could not place,
         * never with the sheet closed or the app in the background, never while he speaks or something is worked out or
         * typed; at most [HudhudListen.MAX_TURNS] answers. It waits a breath ([HudhudListen.LISTEN_AGAIN_MS]) and never less
         * than [HudhudListen.MIN_GAP_MS] after the last session closed ([HudhudListen.reopenDelay]), and asks the rule again
         * when the wait is over. A refusal ends the conversation and is noted in the mic report with its reason.
         */
        private fun listenSoon(a: HudhudBook.Answer) {
            listenAgain?.let { view.removeCallbacks(it) }
            listenAgain = null
            // In the air: he lands first, then listens again.
            val air = flight?.left() ?: 0L
            if (air > 0L) {
                view.postDelayed({
                    if (closed || !conversing || last !== a || talking || ears.listening || job?.isActive == true) return@postDelayed
                    listenSoon(a)
                    refresh()
                }, air)
                return
            }
            if (!mayListenAgain(a)) return
            val again = Runnable {
                listenAgain = null
                if (!mayListenAgain(a)) return@Runnable
                reopenedFor = a
                turns++
                hearMyself(again = true)
            }
            listenAgain = again
            view.postDelayed(again, HudhudListen.reopenDelay(SystemClock.uptimeMillis(), ears.lastClosedAt))
        }

        /** [HudhudListen.reopen] with the sheet's facts now; a refusal is noted and ends the conversation. */
        private fun mayListenAgain(a: HudhudBook.Answer): Boolean {
            val why = HudhudListen.reopen(
                conversing = conversing, turns = turns, maxTurns = HudhudListen.MAX_TURNS, notUnderstood = lastNotUnderstood,
                spokeToEnd = last === a, alreadyForAnswer = reopenedFor === a, lastEnd = ears.lastEnd, sheetOpen = !closed,
                foreground = host.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED), speaking = talking,
                busy = ears.listening || job?.isActive == true || !etAsk.text.isNullOrEmpty()
            )
            if (why == HudhudListen.Reopen.YES) return true
            HudhudListen.micLog.note(SystemClock.uptimeMillis(), HudhudListen.MicNote.REOPEN_REFUSED, why.ordinal)
            val atLimit = why == HudhudListen.Reopen.MAX_TURNS
            endConversation(if (atLimit) END_TURNS else END_NOT_REOPENED)
            // The turn limit is said on the card, never a microphone that just stops (8 Dec 2026).
            if (atLimit && !closed) note(R.string.hudhud_conversation_wait)
            return false
        }

        /**
         * The round button shows what it does now: send once something is typed, a stop while the LOOK says listening
         * ([HudhudVoiceMode.showsStop]: the tap then stops), else the microphone (a tap then starts, or cuts in while he thinks
         * or speaks). It follows the steady look, so a session restarted underneath never flips it.
         */
        private fun syncAction() {
            val next = when {
                HudhudVoiceMode.showsStop(look.shown) -> Action.STOP
                !etAsk.text.isNullOrBlank() -> Action.SEND
                else -> Action.MIC
            }
            if (next == action) return
            action = next
            val icon = when (next) {
                Action.STOP -> R.drawable.ic_stop_listening
                Action.SEND -> R.drawable.ic_hudhud_send
                Action.MIC -> R.drawable.ic_mic
            }
            val label = when (next) {
                Action.STOP -> R.string.hudhud_stop_listening
                Action.SEND -> R.string.hudhud_send
                Action.MIC -> R.string.vq_ask
            }
            val swap = {
                btnMic.setImageResource(icon)
                btnMic.contentDescription = ctx.getString(label)
            }
            // The gold ring of "listening" (drawable/bg_hudhud_mic's activated state).
            btnMic.isActivated = next == Action.STOP
            iconFade?.cancel()
            if (!Motion.enabled(ctx) || !btnMic.isLaidOut) {
                swap()
                btnMic.imageAlpha = 255
                return
            }
            // The picture dims and changes (70 ms out, 110 ms in; never empty: the button lost its picture for a moment); the button's size is left to the press (animator/hudhud_mic_press),
            // which a scaling pop here used to fight.
            iconFade = ValueAnimator.ofInt(255, ICON_DIM, 255).apply {
                duration = 180
                var swapped = false
                addUpdateListener {
                    btnMic.imageAlpha = it.animatedValue as Int
                    if (!swapped && it.animatedFraction >= 70f / 180f) { swapped = true; swap() }
                }
                addListener(object : android.animation.AnimatorListenerAdapter() {
                    override fun onAnimationCancel(animation: android.animation.Animator) {
                        if (!swapped) { swapped = true; swap() }
                        btnMic.imageAlpha = 255
                    }
                })
                start()
            }
        }

        /** The round button's picture changing ([syncAction]). */
        private var iconFade: ValueAnimator? = null

        /** The answer job last stopped on purpose and by whom (LOST_*), for the report's ANSWER_LOST line. */
        private var stoppedBy: Pair<Job, Int>? = null

        /** Stops the answer job in hand, noting who ([why]): its completion then writes ANSWER_LOST with that reason. */
        private fun stopJob(why: Int) {
            job?.let { j ->
                stoppedBy = j to why
                j.cancel()
            }
        }

        /**
         * The one place the look is decided (8 Dec 2026, [HudhudVoiceMode]): the facts now — the conversation, the microphone
         * (his ears or the voice-search box), a question being answered, his voice (said, or being got ready), the breath before
         * he listens again — give the look wanted; [HudhudVoiceMode.Shown] holds it steady (the owner's tap, and the end of a
         * conversation, show at once); the halo, the status word, his pose and the round button follow what is shown, and the
         * audio focus is held while anything shows. Called at every change; cheap.
         */
        private fun refresh(byTap: Boolean = false) {
            if (closed) return
            val resumed = host.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            val want = HudhudVoiceMode.phase(
                conversing = conversing, micBusy = ears.listening || boxUp, working = job?.isActive == true,
                speaking = HudhudVoiceMode.speakingNow(talking, voiceJob?.isActive == true, speakJob?.isActive == true, resumed),
                rearming = listenAgain != null
            )
            val before = look.shown
            val now = SystemClock.uptimeMillis()
            val wait = look.offer(want, now, HudhudVoiceMode.showAtOnce(byTap, want, conversing))
            view.removeCallbacks(lookAgain)
            if (wait > 0L) view.postDelayed(lookAgain, wait)
            val shown = look.shown
            if (shown != before) HudhudListen.micLog.note(now, HudhudListen.MicNote.SHOWN, shown.ordinal)
            voiceRing.show(shown, armed = ears.open || boxUp)
            ground.show(shown)
            showLive()
            // The one short word of what he does (HudhudVoiceMode.status): "listening" only while the microphone really hears, "speaking" only
            // once he is heard. What a tap will do is the round button's own picture and name.
            val status = when (HudhudVoiceMode.status(shown, armed = ears.open || boxUp, heardEnd = heardEnd, sounding = sounding)) {
                HudhudVoiceMode.Status.NONE -> ""
                HudhudVoiceMode.Status.READY -> ctx.getString(R.string.hudhud_vm_ready)
                HudhudVoiceMode.Status.LISTENING -> ctx.getString(R.string.hudhud_listening)
                HudhudVoiceMode.Status.HEARD -> ctx.getString(R.string.hudhud_vm_heard)
                HudhudVoiceMode.Status.THINKING -> ctx.getString(R.string.hudhud_vm_thinking)
                HudhudVoiceMode.Status.VOICE_COMING -> ctx.getString(R.string.hudhud_vm_voice)
                HudhudVoiceMode.Status.SPEAKING -> ctx.getString(R.string.hudhud_speaking)
            }
            if (tvState.text.toString() != status) {
                tvState.text = status
                // He is heard: the word says so plainly, with small bars of sound beside it.
                tvState.setTypeface(null, if (sounding) Typeface.BOLD else Typeface.NORMAL)
                tvState.setCompoundDrawablesRelativeWithIntrinsicBounds(if (sounding) R.drawable.ic_hudhud_speaking else 0, 0, 0, 0)
                ViewCompat.setStateDescription(stage, status.ifEmpty { null })
                nameTurns()
            }
            showVoiceSwitch()
            showHint()
            // What he does follows the same look and nothing else (BC-1594); typing leaves him as he is. A microphone or a question ends an act at once.
            // Flying in he finishes his flight first; it asks again when he has landed.
            if (!coming) puppet.doing(HudhudActing.doingOf(shown))
            // No stunts once he begins to listen or think. Only as it begins: the look still says "thinking" for a moment after the answer is
            // there, and a flight asked for by voice ended before it was seen (26 Dec 2026, BC-3912).
            if (shown != before && (shown == HudhudVoiceMode.Phase.LISTENING || shown == HudhudVoiceMode.Phase.THINKING)) { flight?.end(); walk?.finish() }
            if (sounding) puppet.speaks()
            if (trouble && !troubled) puppet.play(HudhudActing.Act.SORRY)
            troubled = trouble
            syncAction()
            // While he works an answer out a tap changes nothing (HudhudVoiceMode.tap's KEEP): the button says so by resting dimmed.
            btnMic.alpha = if (shown == HudhudVoiceMode.Phase.THINKING) THINKING_ALPHA else 1f
            focus.hold(HudhudVoiceMode.holdsFocus(shown, conversing, resumed, sounding))
        }

        /** His name at rest, the word of what he does while he does something: one place for the two, and neither is ever gone, so nothing moves. */
        private fun nameTurns() {
            val busy = !tvState.text.isNullOrEmpty()
            tvName.visibility = if (busy) View.INVISIBLE else View.VISIBLE
            tvState.visibility = if (busy) View.VISIBLE else View.INVISIBLE
        }

        /** The screen went to the background ([lifeWatch]): see there. */
        private fun inBackground() {
            if (closed) return
            endConversation(END_NOT_REOPENED)
            // Left while he speaks (23 Dec 2026, BC-2741: the sound was given back while he talked on, so the owner's music played over
            // him): he stops, unless he is really heard, the sound is his and the shade shows him with its stop; then he may finish,
            // for a while and no longer.
            if (sounding && focus.granted) {
                sign.standing { up -> if (!up && !host.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) stopSpeaking() }
                view.postDelayed(awayTooLong, SpeakingSign.AWAY_MS)
            } else {
                stopSpeaking()
            }
            when {
                // What he said so far is still answered (words on the screen always get their card); nothing more is heard.
                ears.open -> ears.stop()
                ears.listening -> {
                    ears.cancel(HudhudEars.CANCEL_BACKGROUND)
                    micAtRest()
                }
            }
            if (!sounding) focus.release()
            refresh()
        }

        // ---------------------------------------------------------------------------------------------- the room

        /** Whether the keyboard is up: the insets say so on Android 11+, a window much shorter than the screen before. */
        private fun keyboardUp(): Boolean {
            val insets = ViewCompat.getRootWindowInsets(view)
            if (insets != null && insets.isVisible(WindowInsetsCompat.Type.ime())) return true
            return view.rootView.height < ctx.resources.displayMetrics.heightPixels * SHORT_WINDOW
        }

        /**
         * What stands around the answer, for the room there is ([HudhudSheetSize.level]): his full sky until there is an answer, a lower one
         * with it; where the room is short (the keyboard, a small phone, large text) the chips go under the card, inside the scroll, and in
         * a very short window his sky goes. Asked after each layout; it changes something only when the level does.
         */
        private fun fit() {
            // In the air he is not measured again; the page asks once more when he has landed.
            if (coming || crossing || (liveOn && live.height == 0)) return
            if (view.height == 0 || view.isLayoutRequested) return
            // While the owner speaks nothing on the page changes its size: his words have their three lines from the first of them on (BC-3948).
            if (liveOn && banded && birdNow > 0 && live.height <= answerFrame.height) return
            val density = ctx.resources.displayMetrics.density
            val group = view as? ViewGroup ?: return
            fun high(v: View): Int {
                val margins = v.layoutParams as ViewGroup.MarginLayoutParams
                return margins.topMargin + margins.bottomMargin + v.height
            }
            // The check row comes and goes with every answer: once it has stood its room is kept, so his sky does not jump each turn.
            if (checkRow.visibility == View.VISIBLE) checkHigh = high(checkRow)
            var fixed = view.paddingTop + view.paddingBottom + checkHigh
            for (i in 0 until group.childCount) {
                val child = group.getChildAt(i)
                if (child === answerFrame || child === more || child === checkRow || child === choices || child.visibility == View.GONE) continue
                fixed += if (child === sky) high(child) - child.height else high(child)
            }
            val scale = ctx.resources.configuration.fontScale
            val answer = !liveOn && last != null && last !== helloCard && last?.act == null
            // A question he waits on is seen whole with its answers, wherever they stand now.
            val waits = choices.visibility == View.VISIBLE
            // Rows to choose from are seen whole too: he gives way, never they.
            val whole = if (waits) (card.bottom + high(choices)) / density else if (choosing != null && !liveOn) card.bottom / density else 0f
            val sheetHigh = view.height / density
            // The first screen is asked for with its own two lines of buttons, never with what stands there now (BC-3947).
            val rowsHigh = (high(more) - chips.height + 2 * (chips.getChildAt(0)?.height ?: (CHIP_DP * density).toInt())) / density
            val greeting = column.height - (if (more.parent === column && more.visibility != View.GONE) high(more) else 0)
            val first = if (liveOn) greets else last != null && last === helloCard && !waits && more.visibility != View.GONE &&
                HudhudSheetSize.first(sheetHigh, fixed / density, rowsHigh, greeting / density, keyboardUp(), view.width / density, FIRST_LEAST_DP)
            val chipsHigh = if (more.visibility == View.GONE) 0f else if (first) rowsHigh else high(more) / density
            val next = if (first && !liveOn) HudhudSheetSize.Level.FULL else HudhudSheetSize.level(
                sheetHigh, fixed / density, chipsHigh, keyboardUp(), level, answer, scale, whole
            )
            val fits = whole <= HudhudSheetSize.room(sheetHigh, fixed / density, chipsHigh, next)
            if (waits) {
                // Too high even with the sky gone: the answers leave the scroll and stand under it, always in sight. Two or three men of
                // the card's rows are named there too, with what tells them apart.
                val named = last?.takeIf { it.choice }?.rows.orEmpty()
                if (!fits && choices.childCount == 1 && named.size in 2..3) named.forEachIndexed { i, r ->
                    addChoice(listOf(r.name, r.figure).filter { it.isNotBlank() }.dotted(), at = i) { rows.getChildAt(i)?.performClick() }
                }
                stand(choices, column.takeIf { fits } ?: group, after = if (fits) card else answerFrame)
            }
            val room = HudhudSheetSize.room(sheetHigh, fixed / density, chipsHigh, next) - (if (waits && !fits) high(choices) / density else 0f)
            val tight = room < HudhudSheetSize.CHECK_ROOM_DP
            stand(checkRow, if (tight) column else group, after = if (choices.parent === (if (tight) column else group)) choices else if (tight) card else answerFrame)
            // The card and the chips under it stand whole first, he has the rest. A row that is GONE keeps the height it had: it is not counted.
            val under = if (!liveOn && more.parent === column && more.visibility != View.GONE) high(more) else 0
            val place = HudhudSheetSize.place(
                sheetHigh, fixed / density, chipsHigh, next, card = (if (liveOn) live.height else column.height - under) / density,
                under = under / density, keyboard = keyboardUp(), width = view.width / density
            )
            val bird = if (liveOn) minOf(place.bird, LIVE_BIRD_DP) else place.bird
            if (next == level && bird == birdNow && first == greets && banded && kotlin.math.abs(place.sky - skyNow) < 1f) return
            val redraw = first != greets
            val was = birdNow
            banded = true
            level = next
            birdNow = bird
            skyNow = place.sky
            greets = first
            fun px(dp: Number) = (dp.toFloat() * density).toInt()
            tvState.setLines(HudhudSheetSize.stateLines(scale))
            nameTurns()
            walk?.finish()
            sky.layoutParams = sky.layoutParams.apply { height = px(place.sky) }
            val here = if (bird > 0) View.VISIBLE else View.GONE
            for (v in listOf(stage, ground, feet)) v.visibility = here
            if (bird > 0) {
                stage.layoutParams = (stage.layoutParams as ViewGroup.MarginLayoutParams).apply {
                    width = px(bird)
                    height = px(bird)
                    bottomMargin = px(HudhudSheetSize.ground(bird))
                }
                grows(was, bird)
            }
            stand(more, if (next.chips) group else column, after = if (next.chips) moreAt else column.getChildAt(column.childCount - 1))
            if (redraw) chips.post { if (!closed) drawChips() }
            view.requestLayout()
            refresh()
        }

        private var growing: ValueAnimator? = null

        /** From the size he was to the one he is, on his feet and on his side of the page, so he never jumps from one to the other. */
        private fun grows(was: Int, now: Int) {
            growing?.cancel()
            val side = now * ctx.resources.displayMetrics.density
            val from = stage.translationX
            val to = if (perched == 0) 0f else HudhudFlight.perch(perched > 0, (sky.width - side) / 2f, side)
            stage.pivotX = side / 2f
            stage.pivotY = side * HudhudFeet.GROUND / HudhudFeet.DRAWING
            fun at(u: Float) {
                val size = 1f + (was / now.toFloat() - 1f) * (1f - u)
                stage.scaleX = size * HudhudFlight.faces(to)
                stage.scaleY = size
                perch(from + (to - from) * u)
            }
            if (was <= 0 || was == now && from == to || arriving || coming || !Motion.enabled(ctx)) { stage.scaleX = HudhudFlight.faces(to).toFloat(); stage.scaleY = 1f; perch(to); return }
            at(0f)
            growing = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = GROW_MS
                interpolator = MotionKit.STANDARD
                addUpdateListener { at(it.animatedValue as Float) }
                start()
            }
        }

        /** The ground on the page is under his feet, wherever he has been put. */
        private fun standsOnGround() {
            scene.ground = if (birdNow <= 0 || stage.height == 0) -1f
            else sky.top + stage.top + stage.height * HudhudFeet.GROUND / HudhudFeet.DRAWING
        }

        /** The greeting is said, not a card: his words in the middle over him, the first of them large. Any other card is a card again. */
        private fun styleGreeting(on: Boolean) {
            card.background = if (on) null else ContextCompat.getDrawable(ctx, R.drawable.bg_hudhud_card)
            card.elevation = if (on) 0f else CARD_LIFT_DP * ctx.resources.displayMetrics.density
            val align = if (on) View.TEXT_ALIGNMENT_CENTER else View.TEXT_ALIGNMENT_VIEW_START
            for (v in listOf(tvLead, tvLabel, tvLines)) if (v.textAlignment != align) {
                v.textAlignment = align
                // A line that keeps its size keeps the layout it had, in the middle or not (BC-3921): the words are laid out again.
                val words = v.text
                v.text = null
                v.text = words
            }
            val title = if (tvLead.visibility == View.VISIBLE) tvLead else tvLabel
            for (v in listOf(tvLead, tvLabel)) {
                val large = on && v === title && v.text.length <= TITLE_LETTERS
                v.textSize = if (large) LIVE_SP else if (v === tvLead) LEAD_SP else LABEL_SP
                v.setTypeface(null, if (large || v === tvLabel) Typeface.BOLD else Typeface.NORMAL)
                v.setTextColor(ContextCompat.getColor(ctx, if (large) R.color.brand_green_text else if (v === tvLead) R.color.ink else R.color.gold_accent))
            }
        }

        /** [part] stands in [to] (the sheet, or the column that scrolls), just under [after]. */
        private fun stand(part: View, to: ViewGroup, after: View) {
            if (part.parent === to) return
            (part.parent as? ViewGroup)?.removeView(part)
            to.addView(part, to.indexOfChild(after) + 1)
        }

        private fun TextView.textOrGone(words: CharSequence?) {
            if (words.isNullOrBlank()) {
                visibility = View.GONE
            } else {
                text = words
                visibility = View.VISIBLE
            }
        }
    }

    private const val PREFS = "hudhud"
    private const val KEY_VOICE = "voice"
    /** A flight is over by then whatever his pieces do; its time is his own ([HudhudActing.flight]). */
    private const val AIR_MOST_MS = 12_000L
    /** Asked in the air, he comes down so fast. */
    private const val DOWN_MS = 260L
    /** The sheet's rounded top, as its theme has it (ShapeAppearance.RoshanKhata.HudhudSheet). */
    private const val CORNER_DP = 24f
    /** So big at least he is the first screen's own, with its four buttons and his flight across. */
    private const val FIRST_LEAST_DP = 150
    private const val GROW_MS = 380L
    /** The least height of a chip. */
    private const val CHIP_DP = 48
    /** While the owner speaks he comes no nearer than this. */
    private const val LIVE_BIRD_DP = 240
    private const val CARD_LIFT_DP = 3f
    /** He has come flying once since the app was opened; how high he comes from, of his size; and when he is there without it if he is late. */
    @androidx.annotation.VisibleForTesting internal var arrived = false
    /** The screen proofs' own card for a question, made up (null: the book answers, as always in the app). */
    @androidx.annotation.VisibleForTesting internal var proof: ((Hudhud.Ask) -> AnswerCard?)? = null
    private const val ARRIVE_HIGH = 1.1f
    private const val ARRIVE_BY_MS = 1_200L
    /** The owner's words on the page: their size, the most of them, and how long an answer may take before its card gives way to them. */
    private const val LIVE_SP = 28f
    private const val LIVE_TAIL = 110
    /** So many full lines of words fit the three there are, broken where they may be. */
    private const val LIVE_LINES = 2.5f
    private const val LIVE_AFTER_MS = 450L
    private const val LIVE_FADE_MS = 180L
    /** The greeting: up to this text size, its first words large when they are this short; else as on any card. */
    private const val HELLO_SCALE = 1.3f
    private const val TITLE_LETTERS = 34
    private const val LEAD_SP = 16f
    private const val LABEL_SP = 14f
    private const val KEYBOARD_AFTER_MS = 250L
    /** How long a finger may rest between two taps on Hudhud that count together. */
    private const val TAPS_MS = 320L
    /** The round button's three jobs. */
    private enum class Action { MIC, SEND, STOP }
    /** A breath after his "I am listening" call before the microphone opens. */
    private const val READY_GAP_MS = 60L
    /** A window shorter than this share of the screen has the keyboard in it. */
    private const val SHORT_WINDOW = 0.62f
    /** The longest wait for the sheet's window to have the focus back before he speaks anyway. */
    private const val FOCUS_WAIT_MS = 1500L
    /** A breath between the microphone closing and his answer. */
    private const val SETTLE_MS = 150L
    /** An answer not said within this long (the app was left meanwhile) is not said out of nowhere later. */
    private const val STALE_MS = 10_000L
    /** Who stopped an answer before its card (HudhudListen.MicNote.ANSWER_LOST's code). */
    private const val LOST_NEW_QUESTION = 0
    private const val LOST_TAP = 1
    private const val LOST_SHEET_CLOSED = 2
    private const val LOST_OTHER = 3
    /** The round button resting while an answer is worked out (a tap then keeps the question). */
    private const val THINKING_ALPHA = 0.8f
    /** Why a conversation ended, for the mic report (HudhudListen.MicNote.CONVERSATION_END's code). */
    private const val END_OWNER = 0
    private const val END_SILENCE = 1
    private const val END_FAULT = 2
    private const val END_TURNS = 3
    private const val END_NOT_REOPENED = 4
    /** The round button's picture at its faintest while it changes. */
    private const val ICON_DIM = 90
    /** As much of what he hears as the box's one line holds. */
    private const val HEARD_TAIL = 24
    /** TalkBack's own words for the button, before the microphone opens. */
    private const val READER_WAIT_MS = 1_000L
}
