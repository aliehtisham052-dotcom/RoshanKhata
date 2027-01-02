package com.innovation313.roshankhata

import com.innovation313.roshankhata.ui.letIn
import com.innovation313.roshankhata.data.string
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.innovation313.roshankhata.ui.CardVideo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.innovation313.roshankhata.data.Branding
import com.innovation313.roshankhata.data.CardLanguage
import com.innovation313.roshankhata.data.CardOwn
import com.innovation313.roshankhata.data.Businesses
import com.innovation313.roshankhata.data.BusinessProfile
import com.innovation313.roshankhata.ui.CardPreviewView
import com.innovation313.roshankhata.ui.CardTemplates
import java.io.File
import java.util.Locale

/**
 * The Dukan Card: a visiting card for the shop, drawn entirely on the phone
 * and shared as an image. The competitor offers decorated template cards; ours
 * stay in the brand's own colours. A card is made in any of the app's nine
 * languages (21 Oct 2026); Urdu, Sindhi, Arabic and Farsi cards are drawn in
 * the design's mirror, so they read right to left.
 *
 * Nothing here touches the network. The card is rendered to a bitmap, cached,
 * and handed to the share sheet via FileProvider, the same road the receipt
 * image already travels.
 */
class BusinessCardActivity : BaseActivity() {

    private lateinit var preview: CardPreviewView
    private lateinit var etBizName: EditText
    private lateinit var etType: EditText
    private lateinit var etOwner: EditText
    private lateinit var etPhone: EditText
    private lateinit var etAddress: EditText
    private lateinit var etWhatsapp: EditText
    private lateinit var etEmail: EditText
    private lateinit var etWeb: EditText
    private lateinit var etTagline: EditText
    private lateinit var etQrMessage: EditText
    private lateinit var markSwitch: com.google.android.material.switchmaterial.SwitchMaterial
    private lateinit var logoSwitch: com.google.android.material.switchmaterial.SwitchMaterial
    private lateinit var logoHint: android.widget.TextView

    /** The shop's logo from its Profile; null when it has none. Reloaded on return. */
    private var logo: Bitmap? = null
    private lateinit var tplButtons: List<Button>

    private var template = TPL_DEFAULT

    /** The moving-card clip being made, if any. */
    private var videoJob: Job? = null
    private lateinit var btnMoving: Button

    /** The card's own language, independent of the app's (12 Oct; nine languages 21 Oct). */
    private var cardLang = CardLanguage.ENGLISH
    private lateinit var langButtons: List<Button>
    private lateinit var waSame: com.google.android.material.switchmaterial.SwitchMaterial
    /** Set while a language's fields are being filled in, so they are not saved or drawn one by one. */
    private var loading = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_business_card)
        CardTemplates.init(this)

        // Edge-to-edge, the mechanism proven on the Home screen.
        com.innovation313.roshankhata.ui.ScreenInsets.on(this)

        preview = findViewById(R.id.ivCardPreview)
        etBizName = findViewById(R.id.etBizName)
        etType = findViewById(R.id.etType)
        etOwner = findViewById(R.id.etOwner)
        etPhone = findViewById(R.id.etPhone)
        etAddress = findViewById(R.id.etAddress)
        etWhatsapp = findViewById(R.id.etWhatsapp)
        etEmail = findViewById(R.id.etEmail)
        etWeb = findViewById(R.id.etWeb)
        etTagline = findViewById(R.id.etTagline)
        etQrMessage = findViewById(R.id.etQrMessage)

        markSwitch = findViewById(R.id.switchCardWatermark)
        logoSwitch = findViewById(R.id.switchCardLogo)
        logoHint = findViewById(R.id.tvCardLogoHint)

        buildTemplateRow()

        // Prefill from what the app already knows, then whatever was last typed
        // here. The business name is shared with statements via BusinessProfile.
        // Read here, on the main thread, on purpose (3 Dec 2026, BC-633): these values ARE the first frame — the
        // card's language, the boxes, the switches and the design — and a form drawn blank and then filled would
        // jump and would fire its watchers. The disk work is the first open of this file in the process (one stat
        // of shared_prefs, then its load; the StrictMode watch: 1 case). The way to take it off the main thread
        // without changing the first frame is to open this file in RoshanKhataApp's warmPrefs (outside this change).
        val prefs = applicationContext.getSharedPreferences(PREFS + Businesses.suffix(this), MODE_PRIVATE)
        cardLang = CardLanguage.of(prefs.getString(KEY_LANG, null)) ?: defaultLanguage()
        loading = true
        // A card that has no number of its own takes the profile's (L127, CardOwn).
        fill(etPhone, following(prefs, KEY_PHONE, BusinessProfile.businessPhone(this)))
        etWhatsapp.putWhole(prefs.getString(KEY_WHATSAPP, ""))
        // WhatsApp on the call number (13 Oct): on when it was saved so, or
        // when the two boxes already held the same number.
        waSame = findViewById(R.id.switchWhatsappSame)
        waSame.isChecked = prefs.getBoolean(KEY_WA_SAME,
            etWhatsapp.text.isNotBlank() && etWhatsapp.text.toString().filter { it.isDigit() } == etPhone.text.toString().filter { it.isDigit() })
        etWhatsapp.visibility = if (waSame.isChecked) android.view.View.GONE else android.view.View.VISIBLE
        waSame.setOnCheckedChangeListener { _, on ->
            etWhatsapp.visibility = if (on) android.view.View.GONE else android.view.View.VISIBLE
            render()
        }
        // The card's own email, else the shop's (Profile, 12 Oct).
        fill(etEmail, following(prefs, KEY_EMAIL, BusinessProfile.businessEmail(this)))
        etWeb.putWhole(prefs.getString(KEY_WEB, ""))
        fillLanguageFields()
        loading = false
        buildLanguageRow()
        // A design that was removed (ids 0-7) resolves to the first card, and the
        // picker highlights that card rather than nothing.
        template = CardTemplates.byId(prefs.getInt(KEY_TEMPLATE, TPL_DEFAULT)).id
        // On unless the owner has said otherwise. Not offered while the app's
        // mark is off on cards (Branding); the saved choice is kept for later.
        markSwitch.visibility = if (Branding.ON_POSTERS_AND_CARDS) android.view.View.VISIBLE else android.view.View.GONE
        markSwitch.isChecked = prefs.getBoolean(KEY_MARK, true)
        markSwitch.setOnCheckedChangeListener { _, on ->
            applicationContext.getSharedPreferences(PREFS + Businesses.suffix(this), MODE_PRIVATE)
                .edit().putBoolean(KEY_MARK, on).apply()
            render()
        }

        // On unless the owner has said otherwise; only offered when a logo exists.
        logoSwitch.isChecked = prefs.getBoolean(KEY_LOGO, true)
        logoSwitch.setOnCheckedChangeListener { _, on ->
            applicationContext.getSharedPreferences(PREFS + Businesses.suffix(this), MODE_PRIVATE)
                .edit().putBoolean(KEY_LOGO, on).apply()
            render()
        }
        // No logo yet: point to where one is added (Profile), rather than a dead switch.
        logoHint.setOnClickListener {
            startActivity(Intent(this, BusinessSettingsActivity::class.java))
        }

        val watcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) { if (!loading) render() }
        }
        listOf(etBizName, etType, etOwner, etPhone, etAddress, etWhatsapp, etEmail, etWeb, etTagline, etQrMessage)
            .forEach { it.addTextChangedListener(watcher) }

        findViewById<Button>(R.id.btnShareCard).apply {
            backgroundTintList = ColorStateList.valueOf(BRAND_GREEN)
            setTextColor(Color.WHITE)
            setOnClickListener { shareCard() }
        }

        btnMoving = findViewById(R.id.btnShareMoving)
        btnMoving.setOnClickListener { shareMoving() }

        refreshTemplateButtons()
        loadLogo()
        render()
        updateMovingButton()
    }

    override fun onResume() {
        super.onResume()
        // The owner may have just added or changed the logo in Profile.
        if (::preview.isInitialized) {
            readProfileAgain()
            loadLogo()
            render()
        }
    }

    /** What each box that follows the Profile was filled with: a box that still holds it was not touched. */
    private val filled = HashMap<EditText, String>()

    private fun fill(box: EditText, value: String) { box.putWhole(value); filled[box] = value }

    /** The card's own value under [key], else the Profile's. */
    private fun following(prefs: android.content.SharedPreferences, key: String, profile: String?): String =
        CardOwn.shown(prefs.getString(key, null), profile, blankFollows = true)

    /** Back from Business Profile: a box nobody touched takes the name, number, email or address as it is now (R7b-01). */
    private fun readProfileAgain() {
        val prefs = applicationContext.getSharedPreferences(PREFS + Businesses.suffix(this), MODE_PRIVATE)
        loading = true
        for ((box, now) in listOf(
            etBizName to storedName(),
            etPhone to following(prefs, KEY_PHONE, BusinessProfile.businessPhone(this)),
            etEmail to following(prefs, KEY_EMAIL, BusinessProfile.businessEmail(this)),
            etAddress to following(prefs, k(KEY_ADDRESS), BusinessProfile.businessAddress(this))
        )) CardOwn.refilled(box.text.toString(), filled[box].orEmpty(), now)?.let { fill(box, it) }
        loading = false
        lockName()
    }

    /** The shop's own two names belong to its Profile: without that permission the box is read, not typed in (R7b-02). */
    private fun lockName() {
        val shops = cardLang == CardLanguage.ENGLISH || cardLang == CardLanguage.URDU
        val locked = shops && etBizName.text.isNotBlank() &&
            !com.innovation313.roshankhata.data.Access.can(com.innovation313.roshankhata.data.Access.Permission.SETTINGS)
        etBizName.isFocusable = !locked
        etBizName.isFocusableInTouchMode = !locked
        etBizName.isCursorVisible = !locked
        if (locked) etBizName.setOnClickListener { Toast.makeText(this, R.string.access_page_owner_only, Toast.LENGTH_SHORT).show() }
        else etBizName.setOnClickListener(null)
    }

    // ---------- Language ----------

    /** The app's language when cards speak it, else English. */
    private fun defaultLanguage(): CardLanguage =
        CardLanguage.forApp(Locale.forLanguageTag(com.innovation313.roshankhata.ui.LocaleRefresh.tag(this)))

    /** A context speaking the card's language: its default lines and the app's mark. */
    private fun cardContext(): Context {
        val config = Configuration(resources.configuration)
        config.setLocale(cardLang.locale)
        return createConfigurationContext(config)
    }

    /** The key a language-own field is kept under: English and Urdu keep the keys they always had. */
    private fun k(key: String) = cardLang.key(key)

    /** One pill per language, each in its own script, in a row that scrolls. */
    private fun buildLanguageRow() {
        val row = findViewById<android.widget.LinearLayout>(R.id.cardLangRow)
        row.removeAllViews()
        langButtons = CardLanguage.entries.map { lang ->
            Button(this).apply {
                text = lang.native
                isAllCaps = false
                textSize = 14f
                minWidth = 0
                minimumWidth = 0
                setPadding(dp(16), 0, dp(16), 0)
                layoutParams = android.widget.LinearLayout.LayoutParams(
                    android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, dp(48)
                ).apply { marginEnd = dp(8) }
                contentDescription = lang.native
                setOnClickListener {
                    if (lang == cardLang) return@setOnClickListener
                    save()
                    cardLang = lang
                    this@BusinessCardActivity.applicationContext.getSharedPreferences(PREFS + Businesses.suffix(this@BusinessCardActivity), MODE_PRIVATE)
                        .edit().putString(KEY_LANG, lang.code).apply()
                    loading = true
                    fillLanguageFields()
                    loading = false
                    refreshLanguageButtons()
                    render()
                }
                row.addView(this)
                com.innovation313.roshankhata.ui.TextFit.relax(this)
            }
        }
        refreshLanguageButtons()
    }

    /** A choice in green when it is the chosen one, on the page's own card colour when not, and said so to TalkBack. */
    private fun paintChoice(btn: Button, selected: Boolean) {
        btn.backgroundTintList = ColorStateList.valueOf(getColor(if (selected) R.color.button_green else R.color.surface))
        btn.setTextColor(getColor(if (selected) R.color.accent_ink else R.color.ink))
        btn.isSelected = selected
    }

    /** A saved value longer than its box now lets the owner type is shown whole, not cut (and then saved cut). */
    private fun EditText.putWhole(value: String?) { letIn(value); setText(value) }

    private fun refreshLanguageButtons() {
        langButtons.forEachIndexed { index, btn ->
            val selected = CardLanguage.entries[index] == cardLang
            paintChoice(btn, selected)
        }
    }

    /**
     * The shop's name on this language's card. English and Urdu are the
     * Profile's own two names (statements use them too); the other languages
     * keep theirs with the card, a Latin-letter one starting from the English.
     */
    private fun storedName(): String = when (cardLang) {
        CardLanguage.ENGLISH -> BusinessProfile.businessName(this).orEmpty()
        CardLanguage.URDU -> BusinessProfile.businessNameUrdu(this).orEmpty()
        else -> applicationContext.getSharedPreferences(PREFS + Businesses.suffix(this), MODE_PRIVATE).getString(k(KEY_NAME), null)
            ?: if (cardLang.latin) BusinessProfile.businessName(this).orEmpty() else ""
    }

    /** The fields each language keeps for itself, and the way they are typed. */
    private fun fillLanguageFields() {
        val prefs = applicationContext.getSharedPreferences(PREFS + Businesses.suffix(this), MODE_PRIVATE)
        fill(etBizName, storedName())
        lockName()
        etType.putWhole(prefs.getString(k(KEY_TYPE), ""))
        etOwner.putWhole(prefs.getString(k(KEY_OWNER), ""))
        fill(etAddress, following(prefs, k(KEY_ADDRESS), BusinessProfile.businessAddress(this)))
        etTagline.putWhole(prefs.getString(k(KEY_TAGLINE), ""))
        // Pre-filled until the owner changes it; an emptied box stays empty.
        etQrMessage.putWhole(com.innovation313.roshankhata.data.CardQrMessage.shown(prefs.getString(k(KEY_QR_MESSAGE), null), cardContext().getString(
            if (com.innovation313.roshankhata.ui.HudhudPrefs.customerFaithWords(this)) R.string.biz_card_qr_message_default else R.string.biz_card_qr_message_plain)))
        applyCardLanguage()
    }

    /**
     * The form speaks the card's language (13 Oct; every language 21 Oct). A
     * card is filled in wholly in its own language: labels, examples and, for
     * Urdu, Sindhi, Arabic and Farsi, typing right to left, with no English
     * hint sitting inside an Urdu box. Its whole section is laid out
     * right to left, not only its text, so each box keeps one fixed side for
     * its text and nothing moves while the owner types. Numbers, email and
     * website stay left to right on both cards.
     */
    private fun applyCardLanguage() {
        val cc = cardContext()
        val rtl = cardLang.rtl
        fun label(id: Int, res: Int) { findViewById<TextView>(id).text = cc.getString(res) }
        label(R.id.tvCardOwnTitle, R.string.biz_card_sec_own)
        findViewById<TextView>(R.id.tvCardOwnTag).text = cardLang.tag
        label(R.id.tvCardOwnSub, R.string.biz_card_sec_own_sub)
        label(R.id.tvCardSharedTitle, R.string.biz_card_sec_shared)
        label(R.id.lblCardName, R.string.biz_card_l_name)
        label(R.id.lblCardType, R.string.biz_card_l_type)
        label(R.id.lblCardOwner, R.string.biz_card_l_owner)
        label(R.id.lblCardAddress, R.string.biz_card_l_address)
        label(R.id.lblCardTagline, R.string.biz_card_l_tagline)
        label(R.id.lblCardPhone, R.string.biz_card_l_call)
        label(R.id.lblCardWhatsapp, R.string.biz_card_l_whatsapp)
        label(R.id.lblCardEmail, R.string.biz_card_l_email)
        label(R.id.lblCardWeb, R.string.biz_card_l_web)
        label(R.id.lblCardQr, R.string.biz_card_l_qr)
        waSame.text = cc.getString(R.string.biz_card_l_wa_same)
        etBizName.hint = cc.getString(R.string.biz_card_ex_name)
        etType.hint = cc.getString(R.string.biz_card_ex_type)
        etOwner.hint = cc.getString(R.string.biz_card_ex_owner)
        etAddress.hint = cc.getString(R.string.biz_card_ex_address)
        etTagline.hint = cc.getString(R.string.biz_card_ex_tagline)
        etPhone.hint = cc.getString(R.string.biz_card_ex_phone)
        etWhatsapp.hint = cc.getString(R.string.biz_card_ex_phone)
        etEmail.hint = cc.getString(R.string.biz_card_ex_email)
        etWeb.hint = cc.getString(R.string.biz_card_ex_web)
        etQrMessage.hint = cc.getString(R.string.biz_card_ex_qr)
        val layoutDir = if (rtl) android.view.View.LAYOUT_DIRECTION_RTL else android.view.View.LAYOUT_DIRECTION_LTR
        findViewById<android.view.View>(R.id.cardOwnSection).layoutDirection = layoutDir
        findViewById<android.view.View>(R.id.cardSharedSection).layoutDirection = layoutDir
        val textDir = if (rtl) android.view.View.TEXT_DIRECTION_RTL else android.view.View.TEXT_DIRECTION_LTR
        listOf(etBizName, etType, etOwner, etAddress, etTagline, etQrMessage).forEach {
            it.layoutDirection = layoutDir
            it.textDirection = textDir
        }
    }

    /** Read the Profile logo, and show the switch or the "add one" hint accordingly. */
    private fun loadLogo() {
        // The decode runs off the main thread (24 Nov 2026, ANR audit BC-246); the screen is drawn
        // without the logo until it arrives, then once more. A newer call replaces an older one, and
        // a screen that is gone cancels it (lifecycleScope), so no view is touched afterwards.
        logoJob?.cancel()
        logoJob = lifecycleScope.launch {
            val loaded = withContext(Dispatchers.IO) { BusinessProfile.loadLogo(this@BusinessCardActivity) }
            logo = loaded
            val has = loaded != null
            logoSwitch.visibility = if (has) android.view.View.VISIBLE else android.view.View.GONE
            logoHint.visibility = if (has) android.view.View.GONE else android.view.View.VISIBLE
            // A read-only phone cannot open Profile, so it is not offered the way there.
            com.innovation313.roshankhata.data.ViewerMode.hide(this@BusinessCardActivity, logoHint)
            render()
        }
    }

    /** The logo read now in progress, if any: a share waits for it so the card is not drawn without it. */
    private var logoJob: Job? = null

    /**
     * One chip per design, in a row that scrolls. Built from the template list
     * rather than the layout, so a thirteenth design is a line in
     * CardTemplates and nothing here.
     */
    private fun buildTemplateRow() {
        val row = findViewById<android.widget.LinearLayout>(R.id.templateRow)
        row.removeAllViews()
        tplButtons = CardTemplates.all.map { tpl ->
            Button(this).apply {
                text = getString(tpl.labelRes)
                isAllCaps = false
                textSize = 13f
                minWidth = 0
                minimumWidth = 0
                setPadding(dp(18), 0, dp(18), 0)
                layoutParams = android.widget.LinearLayout.LayoutParams(
                    android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, dp(48)
                ).apply { marginEnd = dp(8) }
                setOnClickListener {
                    template = tpl.id
                    refreshTemplateButtons()
                    render()
                    updateMovingButton()
                }
                row.addView(this)
            }
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    /** Selected template shows in brand green; the rest stay quiet. */
    private fun refreshTemplateButtons() {
        tplButtons.forEachIndexed { index, btn ->
            val selected = CardTemplates.all[index].id == template
            paintChoice(btn, selected)
        }
    }

    // ---------- Drawing ----------

    private fun cardData() = CardTemplates.CardData(
        name = etBizName.text.toString().trim()
            .ifEmpty { cardContext().getString(R.string.biz_card_name_hint) },
        type = etType.text.toString().trim(),
        owner = etOwner.text.toString().trim(),
        phone = etPhone.text.toString().trim(),
        address = etAddress.text.toString().trim(),
        // Empty when the owner has switched the mark off — CardTemplates
        // draws nothing for an empty footer, so no template needs to know
        // about the setting.
        footer = if (markSwitch.isChecked && Branding.ON_POSTERS_AND_CARDS) cardContext().getString(R.string.made_with_app) else "",
        whatsapp = if (waSame.isChecked) etPhone.text.toString().trim() else etWhatsapp.text.toString().trim(),
        email = etEmail.text.toString().trim(),
        web = etWeb.text.toString().trim(),
        tagline = etTagline.text.toString().trim(),
        qrMessage = etQrMessage.text.toString().trim(),
        logo = if (logoSwitch.isChecked) logo else null,
        rtl = cardLang.rtl,
        nastaliq = cardLang.nastaliq
    )

    /** The still card that is shared: every moving part at rest. */
    private fun drawCard(tpl: CardTemplates.Template, data: CardTemplates.CardData): Bitmap {
        val bmp = Bitmap.createBitmap(CardTemplates.W, CardTemplates.H, Bitmap.Config.ARGB_8888)
        tpl.draw(Canvas(bmp), data, CardTemplates.W, CardTemplates.H, -1f)
        return bmp
    }

    private var movesJob: kotlinx.coroutines.Job? = null
    private var renderJob: kotlinx.coroutines.Job? = null

    private fun render() {
        val tpl = CardTemplates.byId(template)
        val data = cardData()
        renderJob?.cancel()
        renderJob = lifecycleScope.launch {
            // How tightly this card must be laid out is searched for with up to nineteen drawings of it: off the screen's
            // thread (BC-3273), and the preview then finds the answer kept.
            val left = withContext(Dispatchers.Default) { tpl.leftOut(data) }
            preview.show(tpl, data)
            findViewById<TextView>(R.id.tvCardLeftOut).visibility = if (left > 0) android.view.View.VISIBLE else android.view.View.GONE
        }
    }

    // ---------- Share ----------

    private fun shareCard() {
        if (etBizName.text.toString().isBlank()) {
            Toast.makeText(this, R.string.biz_card_enter_name, Toast.LENGTH_SHORT).show()
            return
        }
        if (sharingCard) return
        save()
        sharingCard = true
        // The views are read here, on the main thread; the 1200x700 draw, the PNG compress and the file
        // write run off it (24 Nov 2026, ANR audit BC-246). A screen that is gone cancels the scope.
        lifecycleScope.launch {
            try {
                logoJob?.join()
                val tpl = CardTemplates.byId(template)
                val data = cardData()
                val file = withContext(Dispatchers.IO) {
                    com.innovation313.roshankhata.ui.ShareFiles.fresh(this@BusinessCardActivity, "cards", "dukan-card.png")
                        .also { com.innovation313.roshankhata.ui.ShareFiles.png(drawCard(tpl, data), it) }
                }
                val uri = FileProvider.getUriForFile(this@BusinessCardActivity, "$packageName.fileprovider", file)
                startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }, getString(R.string.biz_card_share)))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Toast.makeText(this@BusinessCardActivity, R.string.share_failed, Toast.LENGTH_SHORT).show()
            } finally {
                sharingCard = false
            }
        }
    }

    /** True while the still card is being made for sharing: a second tap does nothing. */
    private var sharingCard = false

    // ---------- Moving card ----------

    /** Offered only for a design that really moves; a still card has nothing to record. */
    private fun updateMovingButton() {
        // Two whole drawings of the card: off the screen's thread, the newest design's answer kept (BC-3273).
        val tpl = CardTemplates.byId(template)
        val data = cardData()
        movesJob?.cancel()
        movesJob = lifecycleScope.launch {
            val moves = withContext(Dispatchers.Default) { CardVideo.moves(tpl, data) }
            btnMoving.visibility = if (moves) android.view.View.VISIBLE else android.view.View.GONE
        }
    }

    /** The card's own motion as a 4-second silent looping MP4, sent to WhatsApp (else the share sheet). */
    private fun shareMoving() {
        if (etBizName.text.toString().isBlank()) {
            Toast.makeText(this, R.string.biz_card_enter_name, Toast.LENGTH_SHORT).show()
            return
        }
        if (videoJob?.isActive == true) return
        save()
        val tpl = CardTemplates.byId(template)
        val data = cardData()
        val text = TextView(this).apply {
            setTextColor(getColor(R.color.ink)); textSize = 15f
            this.text = com.innovation313.roshankhata.data.Digits.string(resources, R.string.poster_making_video, 0)
        }
        val bar = com.google.android.material.progressindicator.LinearProgressIndicator(this).apply {
            max = 100; isIndeterminate = false
        }
        val pad = dp(20)
        val box = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad / 2)
            addView(text)
            addView(bar, android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = pad / 2 })
        }
        com.innovation313.roshankhata.ui.TextFit.relax(box)
        val dialog = MaterialAlertDialogBuilder(this)
            .setView(box)
            .setCancelable(false)
            .setNegativeButton(R.string.cancel) { _, _ -> videoJob?.cancel() }
            .show()
        val out = com.innovation313.roshankhata.ui.ShareFiles.fresh(this, "cards", "dukan-card.mp4")
        videoJob = lifecycleScope.launch {
            var made = false
            try {
                CardVideo.make(tpl, data, out) { p ->
                    bar.setProgressCompat(p, true)
                    text.text = com.innovation313.roshankhata.data.Digits.string(resources, R.string.poster_making_video, p)
                }
                made = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("CardVideo", "The moving card could not be made", e)
            } finally {
                dialog.dismiss()
                videoJob = null
            }
            if (made && out.length() > 0) sendMoving(out)
            else Toast.makeText(this@BusinessCardActivity, R.string.biz_card_moving_failed, Toast.LENGTH_LONG).show()
        }
    }

    private fun sendMoving(file: File) {
        try {
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "video/mp4"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            // WhatsApp or WhatsApp Business by trying (not resolveActivity: Android 11+ sees only <queries>).
            for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) {
                try {
                    startActivity(Intent(send).setPackage(pkg))
                    return
                } catch (_: android.content.ActivityNotFoundException) {
                    // not this one
                }
            }
            Toast.makeText(this, R.string.poster_whatsapp_missing, Toast.LENGTH_LONG).show()
            startActivity(Intent.createChooser(send, getString(R.string.biz_card_share)))
        } catch (e: Exception) {
            Toast.makeText(this, R.string.share_failed, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onDestroy() {
        videoJob?.cancel()
        super.onDestroy()
    }

    private fun save() {
        val prefs = applicationContext.getSharedPreferences(PREFS + Businesses.suffix(this), MODE_PRIVATE)
        // The shop's own two names live in Business Profile: never written blank, and only by someone
        // allowed to change them (25 Oct 2026, the audit: a box left empty was saved on leaving the
        // screen, and the shop's name was erased).
        val typed = etBizName.text.toString().trim()
        val mayRename = com.innovation313.roshankhata.data.Access.can(com.innovation313.roshankhata.data.Access.Permission.SETTINGS)
        // And only a name the owner changed here (BC-3252: an untouched box wrote the old name over a new one).
        fun renamed(now: String?) = if (mayRename) CardOwn.rename(typed, filled[etBizName].orEmpty(), now) else null
        val edit = prefs.edit()
        fun keep(key: String, box: EditText, profile: String?) {
            val own = CardOwn.toKeep(box.text.toString(), profile)
            if (own == null) edit.remove(key) else edit.putString(key, own)
        }
        when (cardLang) {
            CardLanguage.ENGLISH -> renamed(BusinessProfile.businessName(this))?.let { BusinessProfile.setBusinessName(this, it); filled[etBizName] = it }
            CardLanguage.URDU -> renamed(BusinessProfile.businessNameUrdu(this))?.let { BusinessProfile.setBusinessNameUrdu(this, it); filled[etBizName] = it }
            // An emptied box never erases the name the card had in this language (the computer's rule too).
            else -> if (typed.isNotEmpty()) keep(k(KEY_NAME), etBizName, if (cardLang.latin) BusinessProfile.businessName(this) else "")
        }
        // The number, email and address are kept only where they differ from the Profile's (BC-3251, CardOwn).
        keep(KEY_PHONE, etPhone, BusinessProfile.businessPhone(this))
        keep(KEY_EMAIL, etEmail, BusinessProfile.businessEmail(this))
        keep(k(KEY_ADDRESS), etAddress, BusinessProfile.businessAddress(this))
        edit
            .putString(k(KEY_TYPE), etType.text.toString().trim())
            .putString(k(KEY_OWNER), etOwner.text.toString().trim())
            .putString(KEY_WHATSAPP, etWhatsapp.text.toString().trim())
            .putBoolean(KEY_WA_SAME, waSame.isChecked)
            .putString(KEY_WEB, etWeb.text.toString().trim())
            .putString(k(KEY_TAGLINE), etTagline.text.toString().trim())
            .putString(k(KEY_QR_MESSAGE), etQrMessage.text.toString().trim())
            .putInt(KEY_TEMPLATE, template)
            .apply()
    }

    override fun onPause() {
        super.onPause()
        save()
    }

    companion object {

        /**
         * The design a card starts on, if none was ever chosen.
         *
         * The first one in the picker, not the plainest. A shop opening this
         * screen for the first time should find the strongest design already
         * selected, not have to hunt for it past eleven others.
         */
        /** Editorial. An id saved from a removed design also lands here. */
        private const val TPL_DEFAULT = 101

        private const val PREFS = "biz_card"
        private const val KEY_NAME = "name"
        private const val KEY_TYPE = "type"
        private const val KEY_OWNER = "owner"
        private const val KEY_PHONE = "phone"
        private const val KEY_ADDRESS = "address"
        private const val KEY_WHATSAPP = "whatsapp"
        private const val KEY_WA_SAME = "whatsapp_same"
        private const val KEY_EMAIL = "email"
        private const val KEY_WEB = "web"
        private const val KEY_TAGLINE = "tagline"
        private const val KEY_QR_MESSAGE = "qr_message"
        private const val KEY_TEMPLATE = "template"
        private const val KEY_MARK = "show_mark"
        private const val KEY_LOGO = "show_logo"
        private const val KEY_LANG = "card_lang"

        private val BRAND_GREEN = Color.parseColor("#1B5E3A")
    }
}
