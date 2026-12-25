package com.innovation313.roshankhata

import com.innovation313.roshankhata.ui.dotted
import com.innovation313.roshankhata.ui.letIn
import com.innovation313.roshankhata.data.get
import com.innovation313.roshankhata.data.set

import com.innovation313.roshankhata.ui.ChoiceSheet
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.innovation313.roshankhata.data.BusinessProfile
import com.innovation313.roshankhata.data.Currency
import com.innovation313.roshankhata.data.Trade
import com.innovation313.roshankhata.data.ProfileChecks
import com.innovation313.roshankhata.data.AppScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.innovation313.roshankhata.ui.wideDot

/**
 * Business Profile: everything the shop prints on its invoices, statements
 * and reports — name, address, STRN, bank and wallet rows, payment QR, stamp,
 * signature, terms.
 *
 * Redesigned 30 Sep 2026 (owner-approved mockup): labelled Material fields
 * whose label stays visible after typing, a live preview of the invoice
 * header, Add/Change buttons that say what they will do, a pinned Save with
 * an "unsaved changes" line, and a question before leaving with unsaved
 * edits. IBAN and wallet numbers are checked as typed; a warning never
 * blocks Save, because an account number that is not an IBAN is legitimate.
 *
 * The QR is picked through the system photo picker, which needs no storage
 * permission — the user grants access to exactly the one image they choose,
 * and nothing else.
 */
class BusinessSettingsActivity : BaseActivity() {

    private lateinit var etBusinessName: EditText
    private lateinit var etBusinessNameUrdu: EditText
    private lateinit var etBusinessAddress: EditText
    private lateinit var etBusinessPhone: EditText
    private lateinit var etBusinessEmail: EditText
    private lateinit var ivQrPreview: ImageView
    private lateinit var tvNoQr: View
    private lateinit var btnRemoveQr: MaterialButton

    private lateinit var ivSignaturePreview: ImageView
    private lateinit var tvNoSignature: View
    private lateinit var btnRemoveSignature: MaterialButton

    private lateinit var ivStampPreview: ImageView
    private lateinit var tvNoStamp: View
    private lateinit var btnRemoveStamp: MaterialButton

    // The small "how this prints" card at the top of the screen. It mirrors
    // the same three things a statement actually shows — name, stamp, QR —
    // so a mistake is caught here, not on a document a customer already has.
    private lateinit var tvPreviewBusinessName: TextView
    private lateinit var tvPreviewInitials: TextView
    private lateinit var tvPreviewDetails: TextView
    private lateinit var ivPreviewStampThumb: ImageView
    private lateinit var tvPreviewStampPlaceholder: View
    private lateinit var ivPreviewQrThumb: ImageView
    private lateinit var tvPreviewQrPlaceholder: View

    private lateinit var etBankName: EditText
    private lateinit var etBankTitle: EditText
    private lateinit var etBankIban: EditText
    private lateinit var etBankJazzCash: EditText
    private lateinit var etInvoiceTerms: EditText
    private lateinit var etStrn: EditText
    private lateinit var btnCurrency: MaterialButton
    private lateinit var btnCountry: MaterialButton
    private lateinit var btnTrade: MaterialButton

    /** Foldable sections; the flags feed their folded one-line summaries. */
    private val sections = com.innovation313.roshankhata.ui.ProfileSections(this)
    /** The IBAN and wallet number already pointed at on Save, so the second Save goes through. */
    private var doubtSaid: String? = null
    private var hasQr = false
    /** The code just cropped, not yet said to be his: the one on the papers stays until he says so ([askQr]). */
    private var qrWaiting: Uri? = null
    /** The preview's seal, worked out off the main thread once the typing rests (23 Dec 2026, R5a-12). */
    private val sealDraw = com.innovation313.roshankhata.ui.LatestRender(lifecycleScope, Dispatchers.IO)
    private var hasStamp = false
    private var hasSignature = false

    /**
     * A Pakistani shop gets the Pakistani IBAN/mobile checks; any other, a general shape check. Decided by the
     * shop's country (31 Oct 2026, lesson 29): it was the currency, so a shop of another country still on "Rs"
     * was told its own IBAN and mobile number were wrong.
     */
    private val pakistaniRules: Boolean get() = BusinessProfile.country(this) == com.innovation313.roshankhata.data.ShopCountry.PAKISTAN
    private lateinit var tvUnsaved: TextView
    private lateinit var btnPickQr: MaterialButton
    private lateinit var btnPickStamp: MaterialButton
    private lateinit var btnPickSignature: MaterialButton
    private lateinit var btnPickLogo: MaterialButton
    private lateinit var btnRemoveLogo: MaterialButton
    private lateinit var ivLogoPreview: ImageView
    private lateinit var ivNoLogo: View
    private lateinit var ivPreviewLogo: ImageView

    /** The text fields as they were loaded, to tell whether anything changed. */
    private var saved: List<String> = emptyList()
    private val fields: List<EditText> get() = listOf(
        etBusinessName, etBusinessNameUrdu, etBusinessAddress, etBusinessPhone, etBusinessEmail, etStrn,
        etBankName, etBankTitle, etBankIban, etBankJazzCash, etInvoiceTerms
    )
    /** [fields]' names for Who did what, in the same order. */
    private val logNames = with(com.innovation313.roshankhata.data.ShopDetailsLog) { listOf(NAME, NAME_URDU, ADDRESS, PHONE, EMAIL, TAX, BANK, TITLE, IBAN, WALLET, TERMS) }
    private fun current(): List<String> = fields.map { it.text.toString().trim() }
    private val isDirty: Boolean get() = current() != saved

    /** Asks before a back press throws typed changes away; only armed while something is unsaved. */
    private val leaveGuard = object : androidx.activity.OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            MaterialAlertDialogBuilder(this@BusinessSettingsActivity)
                .setTitle(R.string.bp_leave_title)
                .setMessage(R.string.bp_leave_msg)
                .setNegativeButton(R.string.bp_leave_keep, null)
                .setPositiveButton(R.string.bp_leave_discard) { _, _ ->
                    isEnabled = false
                    finish()
                }
                .show()
        }
    }

    private val pickImage = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) launchCrop(uri, "qr", cropQrResult)
    }

    /**
     * A launcher of its own rather than one shared with a flag: two images are
     * being chosen on this screen, and a payment code saved as a signature —
     * or the reverse — is not a mistake worth risking to save a few lines.
     */
    private val pickSignature = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) launchCrop(uri, "ink", cropSignatureResult)
    }

    private val pickLogo = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) launchCrop(uri, "ink", cropLogoResult)
    }

    /** Back from Make a logo with one saved: the logo row and the preview show it. */
    private val makeLogo = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result -> if (result.resultCode == RESULT_OK) refreshLogo() }

    private val pickStamp = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) launchCrop(uri, "ink", cropStampResult)
    }

    // Each picker above hands its picked photo to ImageCropActivity first —
    // an auto-detected rectangle to confirm or drag into place, rather than
    // an automatic crop trusted outright. One result launcher per field, for
    // the same reason as the three pickers above: saving the wrong crop into
    // the wrong field is not a risk worth a shared callback.
    private val cropQrResult = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result -> handleCropResult(result) { uri -> askQr(uri) } }

    private val cropSignatureResult = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result -> handleCropResult(result) { uri -> saveSignature(uri) } }

    private val cropLogoResult = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result -> handleCropResult(result) { uri -> saveLogo(uri) } }

    private val cropStampResult = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result -> handleCropResult(result) { uri -> saveStamp(uri) } }

    private fun launchCrop(
        sourceUri: Uri,
        mode: String,
        launcher: androidx.activity.result.ActivityResultLauncher<Intent>
    ) {
        launcher.launch(
            Intent(this, ImageCropActivity::class.java)
                .putExtra(ImageCropActivity.EXTRA_SOURCE_URI, sourceUri.toString())
                .putExtra(ImageCropActivity.EXTRA_MODE, mode)
        )
    }

    private fun handleCropResult(
        result: androidx.activity.result.ActivityResult,
        onCropped: (Uri) -> Unit
    ) {
        if (result.resultCode != RESULT_OK) return
        val path = result.data?.getStringExtra(ImageCropActivity.EXTRA_RESULT_PATH) ?: return
        onCropped(Uri.fromFile(java.io.File(path)))
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        sections.save(outState)
        qrWaiting?.let { outState.putString("qr_waiting", it.toString()) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_business_settings)

        // Edge-to-edge, the mechanism proven on the Home screen.
        com.innovation313.roshankhata.ui.ScreenInsets.on(this)
        keepStatusBarClear()

        etBusinessName =findViewById(R.id.etBusinessName)
        etBusinessNameUrdu = findViewById(R.id.etBusinessNameUrdu)
        etBusinessAddress = findViewById(R.id.etBusinessAddress)
        etBusinessPhone = findViewById(R.id.etBusinessPhone)
        etBusinessEmail = findViewById(R.id.etBusinessEmail)
        ivQrPreview = findViewById(R.id.ivQrPreview)
        tvNoQr = findViewById(R.id.tvNoQr)
        btnRemoveQr = findViewById(R.id.btnRemoveQr)
        ivSignaturePreview = findViewById(R.id.ivSignaturePreview)
        tvNoSignature = findViewById(R.id.tvNoSignature)
        btnRemoveSignature = findViewById(R.id.btnRemoveSignature)
        ivStampPreview = findViewById(R.id.ivStampPreview)
        tvNoStamp = findViewById(R.id.tvNoStamp)
        btnRemoveStamp = findViewById(R.id.btnRemoveStamp)
        etBankName = findViewById(R.id.etBankName)
        etBankTitle = findViewById(R.id.etBankTitle)
        etBankIban = findViewById(R.id.etBankIban)
        etBankJazzCash = findViewById(R.id.etBankJazzCash)
        // The wallet hint names the shop's country's services (21 Oct 2026): bKash in Dhaka, not JazzCash.
        // The services are said under the box, not in its one-line label, where they were cut (30 Oct 2026).
        renderWalletHelp()
        etInvoiceTerms = findViewById(R.id.etInvoiceTerms)
        etStrn = findViewById(R.id.etStrn)
        btnCurrency = findViewById(R.id.btnCurrency)
        btnCountry = findViewById(R.id.btnCountry)
        btnCountry.setOnClickListener { chooseCountry() }
        renderCountry()
        btnTrade = findViewById(R.id.btnTrade)
        tvUnsaved = findViewById(R.id.tvUnsaved)
        btnPickQr = findViewById(R.id.btnPickQr)
        btnPickStamp = findViewById(R.id.btnPickStamp)
        btnPickSignature = findViewById(R.id.btnPickSignature)
        btnPickLogo = findViewById(R.id.btnPickLogo)
        btnRemoveLogo = findViewById(R.id.btnRemoveLogo)
        ivLogoPreview = findViewById(R.id.ivLogoPreview)
        ivNoLogo = findViewById(R.id.ivNoLogo)
        ivPreviewLogo = findViewById(R.id.ivPreviewLogo)
        tvPreviewInitials = findViewById(R.id.tvPreviewInitials)
        tvPreviewDetails = findViewById(R.id.tvPreviewDetails)

        tvPreviewBusinessName = findViewById(R.id.tvPreviewBusinessName)
        // Larger text has a second line for the shop's name: "Al-Noor Tra…" is not what the invoice prints.
        if (resources.configuration.fontScale >= com.innovation313.roshankhata.ui.TextFit.STACK_SCALE) tvPreviewBusinessName.maxLines = 2
        ivPreviewStampThumb = findViewById(R.id.ivPreviewStampThumb)
        tvPreviewStampPlaceholder = findViewById(R.id.tvPreviewStampPlaceholder)
        ivPreviewQrThumb = findViewById(R.id.ivPreviewQrThumb)
        tvPreviewQrPlaceholder = findViewById(R.id.tvPreviewQrPlaceholder)

        BusinessProfile.businessName(this).orEmpty().let { etBusinessName.letIn(it); etBusinessName.setText(it) }
        BusinessProfile.businessNameUrdu(this).orEmpty().let { etBusinessNameUrdu.letIn(it); etBusinessNameUrdu.setText(it) }
        BusinessProfile.businessAddress(this).orEmpty().let { etBusinessAddress.letIn(it); etBusinessAddress.setText(it) }
        BusinessProfile.businessPhone(this).orEmpty().let { etBusinessPhone.letIn(it); etBusinessPhone.setText(it) }
        BusinessProfile.businessEmail(this).orEmpty().let { etBusinessEmail.letIn(it); etBusinessEmail.setText(it) }
        BusinessProfile.bankName(this).orEmpty().let { etBankName.letIn(it); etBankName.setText(it) }
        BusinessProfile.bankAccountTitle(this).orEmpty().let { etBankTitle.letIn(it); etBankTitle.setText(it) }
        BusinessProfile.bankIban(this).orEmpty().let { etBankIban.letIn(it); etBankIban.setText(it) }
        BusinessProfile.bankJazzCash(this).orEmpty().let { etBankJazzCash.letIn(it); etBankJazzCash.setText(it) }
        BusinessProfile.termsAndConditions(this).orEmpty().let { etInvoiceTerms.letIn(it); etInvoiceTerms.setText(it) }
        BusinessProfile.strn(this).orEmpty().let { etStrn.letIn(it); etStrn.setText(it) }
        renderCurrency()
        btnCurrency.setOnClickListener { chooseCurrency() }
        renderCalendar()
        findViewById<View>(R.id.btnCalendar).setOnClickListener { chooseCalendar() }
        renderTrade()
        btnTrade.setOnClickListener { chooseTrade() }
        findViewById<View>(R.id.btnShopTools).setOnClickListener { chooseTools() }

        btnPickQr.setOnClickListener {
            pickImage.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }

        btnRemoveQr.setOnClickListener { confirmRemoveQr() }

        btnPickSignature.setOnClickListener {
            pickSignature.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }
        btnRemoveSignature.setOnClickListener {
            // The remove button is a small icon now; one tap on it by accident
            // must not throw the signature away, so it asks first, as the QR does.
            confirmRemove(R.string.remove_signature) {
                // Off the main thread on AppScope (the file's delete finishes if the screen goes); the row is redrawn
                // from the disk after it, so it never shows "removed" before it is.
                val app = applicationContext
                lifecycleScope.launch {
                    AppScope.async { BusinessProfile.removeSignature(app) }.await()
                    refreshSignature()
                }
            }
        }

        // Make one or choose one (10 Nov 2026, the owner: most shops have no logo to choose). A logo made here
        // before is offered to be edited: the maker opens on it, not on a new one.
        btnPickLogo.setOnClickListener {
            val sheet = com.innovation313.roshankhata.ui.ChoiceSheet
            val made = BusinessProfile.logoDesign(this) != null
            sheet.show(
                this, getString(R.string.bp_logo),
                listOf(
                    com.innovation313.roshankhata.ui.ChoiceSheet.Option(
                        getString(if (made) R.string.logo_edit else R.string.logo_make),
                        getString(if (made) R.string.logo_edit_sub else R.string.logo_make_sub),
                        icon = R.drawable.ic_trade_general, iconTint = R.color.gold_on_dark, tile = R.color.brand_green
                    ),
                    sheet.photo(getString(R.string.photo_from_gallery))
                )
            ) { which ->
                if (which == 0) makeLogo.launch(Intent(this, LogoMakerActivity::class.java))
                else pickLogo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        }
        btnRemoveLogo.setOnClickListener {
            confirmRemove(R.string.bp_remove_logo) {
                // Off the main thread on AppScope (the file's delete finishes if the screen goes); the row is redrawn
                // from the disk after it, so it never shows "removed" before it is.
                val app = applicationContext
                lifecycleScope.launch {
                    AppScope.async { BusinessProfile.removeLogo(app) }.await()
                    refreshLogo()
                }
            }
        }

        btnPickStamp.setOnClickListener {
            pickStamp.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }
        btnRemoveStamp.setOnClickListener {
            confirmRemove(R.string.remove_stamp) {
                // Off the main thread on AppScope (the file's delete finishes if the screen goes); the row is redrawn
                // from the disk after it, so it never shows "removed" before it is.
                val app = applicationContext
                lifecycleScope.launch {
                    AppScope.async { BusinessProfile.removeStamp(app) }.await()
                    refreshStamp()
                }
            }
        }

        findViewById<MaterialButton>(R.id.btnSaveProfile).setOnClickListener {
            // A number that looks wrong is pointed at once, its folded part opened; Save again keeps it as it is
            // (22 Dec 2026: the warning sat in a folded part and the page closed over it).
            val doubtful = when {
                ProfileChecks.ibanLooksWrong(etBankIban.text.toString(), pakistaniRules) -> etBankIban to R.string.bp_iban_bad
                ProfileChecks.mobileLooksWrong(etBankJazzCash.text.toString(), pakistaniRules) -> etBankJazzCash to R.string.bp_mobile_bad
                else -> null
            }
            val seen = etBankIban.text.toString() + "|" + etBankJazzCash.text.toString()
            if (doubtful != null && doubtSaid != seen) {
                doubtSaid = seen
                sections.reveal(doubtful.first)
                doubtful.first.requestFocus()
                Toast.makeText(this, doubtful.second, Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            BusinessProfile.logChanged(this, com.innovation313.roshankhata.data.ShopDetailsLog.changed(logNames.zip(saved).toMap(), logNames.zip(current()).toMap()))
            BusinessProfile.setBusinessName(
                this,
                etBusinessName.text.toString().trim().ifEmpty { null }
            )
            BusinessProfile.setBusinessNameUrdu(this, etBusinessNameUrdu.text.toString().trim().ifEmpty { null })
            BusinessProfile.setBusinessAddress(
                this,
                etBusinessAddress.text.toString().trim().ifEmpty { null }
            )
            BusinessProfile.setBusinessPhone(this, etBusinessPhone.text.toString().trim().ifEmpty { null })
            BusinessProfile.setBusinessEmail(this, etBusinessEmail.text.toString().trim().ifEmpty { null })
            BusinessProfile.setBankName(this, etBankName.text.toString().trim().ifEmpty { null })
            BusinessProfile.setBankAccountTitle(this, etBankTitle.text.toString().trim().ifEmpty { null })
            BusinessProfile.setBankIban(this, etBankIban.text.toString().trim().ifEmpty { null })
            BusinessProfile.setBankJazzCash(this, etBankJazzCash.text.toString().trim().ifEmpty { null })
            BusinessProfile.setTermsAndConditions(this, etInvoiceTerms.text.toString().trim().ifEmpty { null })
            BusinessProfile.setStrn(this, etStrn.text.toString().trim().ifEmpty { null })
            leaveGuard.isEnabled = false
            // A logo made while the shop had no name takes the name now, in its own design (11 Nov 2026).
            val newName = etBusinessName.text.toString().trim()
            if (newName.isNotEmpty() && LogoRename.needed(this)) {
                val screen = this@BusinessSettingsActivity
                lifecycleScope.launch {
                    // On AppScope: the logo's redraw and its file replace finish even if the screen goes meanwhile. The
                    // screen's own context draws it (its language's words, as before); it is held only while it draws.
                    AppScope.async { LogoRename.apply(screen, newName) }.await()
                    Toast.makeText(this@BusinessSettingsActivity, R.string.profile_saved, Toast.LENGTH_SHORT).show()
                    finish()
                }
            } else {
                Toast.makeText(this, R.string.profile_saved, Toast.LENGTH_SHORT).show()
                finish()
            }
        }

        val swPhoto = findViewById<com.google.android.material.switchmaterial.SwitchMaterial>(
            R.id.swPhotoOnStatement
        )
        swPhoto.isChecked = BusinessProfile.photoOnStatement(this)
        swPhoto.setOnCheckedChangeListener { _, on ->
            BusinessProfile.setPhotoOnStatement(this, on)
        }
        findViewById<com.google.android.material.switchmaterial.SwitchMaterial>(R.id.swAskShare).apply {
            isChecked = BusinessProfile.askShareAfterEntry(this@BusinessSettingsActivity)
            setOnCheckedChangeListener { _, on -> BusinessProfile.setAskShareAfterEntry(this@BusinessSettingsActivity, on) }
        }
        findViewById<com.google.android.material.switchmaterial.SwitchMaterial>(R.id.swPayOnReminder).apply {
            isChecked = BusinessProfile.paymentOnReminder(this@BusinessSettingsActivity)
            setOnCheckedChangeListener { _, on -> BusinessProfile.setPaymentOnReminder(this@BusinessSettingsActivity, on) }
        }
        // Own digits on printed sheets, offered only where the language has digits of its own (21 Oct 2026).
        findViewById<android.view.View>(R.id.rowNativeDigits).visibility =
            if (com.innovation313.roshankhata.data.Digits.hasOwnDigits()) android.view.View.VISIBLE else android.view.View.GONE
        findViewById<com.google.android.material.switchmaterial.SwitchMaterial>(R.id.swNativeDigits).apply {
            isChecked = com.innovation313.roshankhata.data.Digits.nativeOnPrint
            setOnCheckedChangeListener { _, on -> com.innovation313.roshankhata.data.PrintDigits.set(this@BusinessSettingsActivity, on) }
        }

        // The preview tracks every keystroke, so it always matches the
        // fields below it — a mistake is caught here, not on a document a
        // customer already has.
        saved = current()
        onBackPressedDispatcher.addCallback(this, leaveGuard)
        val watcher = object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) {
                refreshPreviewText()
                sections.refreshAll()
                val dirty = isDirty
                tvUnsaved.visibility = if (dirty) View.VISIBLE else View.GONE
                leaveGuard.isEnabled = dirty
            }
        }
        fields.forEach { it.addTextChangedListener(watcher) }
        refreshPreviewText()

        // IBAN and wallet number: checked when the owner leaves the box, and
        // cleared as soon as it is corrected. A warning, never a block.
        val tilIban = findViewById<com.google.android.material.textfield.TextInputLayout>(R.id.tilBankIban)
        val tilWallet = findViewById<com.google.android.material.textfield.TextInputLayout>(R.id.tilBankJazzCash)
        // Asked again when another country is chosen (R5a-09): its rules, and its word for the tax number, are others.
        fun checkIban() {
            tilIban.error = if (ProfileChecks.ibanLooksWrong(etBankIban.text.toString(), pakistaniRules)) getString(R.string.bp_iban_bad) else null
        }
        fun checkWallet() {
            tilWallet.error = if (ProfileChecks.mobileLooksWrong(etBankJazzCash.text.toString(), pakistaniRules)) getString(R.string.bp_mobile_bad) else null
        }
        etBankIban.setOnFocusChangeListener { _, has -> if (!has) checkIban() }
        etBankJazzCash.setOnFocusChangeListener { _, has -> if (!has) checkWallet() }
        etBankIban.addTextChangedListener(afterChange { if (tilIban.error != null) checkIban() })
        etBankJazzCash.addTextChangedListener(afterChange { if (tilWallet.error != null) checkWallet() })
        checkIban()
        checkWallet()
        countryChanged = { refreshPreviewText(); checkIban(); checkWallet() }

        // A turned phone, or a call that closed the app, asks again; nothing has gone out meanwhile.
        savedInstanceState?.getString("qr_waiting")?.let { askQr(Uri.parse(it)) } ?: refreshQr()
        refreshSignature()
        refreshStamp()
        refreshLogo()

        sections.restore(savedInstanceState)
        // Foldable sections (13 Oct): the shop's own details open, the rest
        // folded to one line each that says what they hold.
        sections.add(R.id.secIdentity, R.id.bodyIdentity, R.string.bp_section_identity,
            R.drawable.ic_storefront, startOpen = true) {
            listOf(
                etBusinessName.text.toString().trim(),
                etBusinessPhone.text.toString().trim(),
                Trade.current(this).label(this),
            ).filter { it.isNotEmpty() }.dotted()
        }
        sections.add(R.id.secPaid, R.id.bodyPaid, R.string.bp_section_paid,
            R.drawable.ic_qr_scan, startOpen = false) {
            listOf(
                etBankName.text.toString().trim(),
                getString(if (hasQr) R.string.bp_qr else R.string.no_qr_yet),
            ).filter { it.isNotEmpty() }.dotted()
        }
        sections.add(R.id.secSeals, R.id.bodySeals, R.string.bp_section_seals,
            R.drawable.ic_seal_stamp, startOpen = false) {
            // The papers' seal first (10 Nov 2026: a stamp picture is no longer needed for one), then the signature.
            val seal = when (BusinessProfile.sealChoice(this).printed(hasStamp)) {
                com.innovation313.roshankhata.data.SealChoice.APP -> getString(R.string.seal_choice_app)
                com.innovation313.roshankhata.data.SealChoice.OWN -> getString(R.string.seal_choice_own)
                com.innovation313.roshankhata.data.SealChoice.NONE -> getString(R.string.seal_choice_none)
            }
            listOfNotNull(seal, if (hasSignature) getString(R.string.signature) else null).dotted()
        }
        sections.add(R.id.secDocs, R.id.bodyDocs, R.string.bp_section_docs,
            R.drawable.ic_pdf_doc, startOpen = false) {
            etInvoiceTerms.text.toString().trim().lineSequence().firstOrNull().orEmpty()
        }

        // Opened from one row of the shop sheet (11 Oct): bring that part of
        // the profile into view rather than leaving the owner at the top of
        // a long screen to find it again.
        intent.getStringExtra(EXTRA_FOCUS)?.let { focus ->
            // From a row of the shop sheet (8 Nov 2026, the owner's phone test): the chosen part itself lands just
            // below the status band, flashes, and the cursor goes to its first empty box.
            if (intent.getBooleanExtra(EXTRA_LAND, false) && landOnPart(focus)) return@let
            val targetId = when (focus) {
                FOCUS_NAME -> R.id.etBusinessName
                FOCUS_PHONE -> R.id.etBusinessPhone
                FOCUS_STAMP -> R.id.ivStampPreview
                FOCUS_PAYMENT -> R.id.etBankName
                FOCUS_TRADE -> R.id.btnTrade
                else -> 0
            }
            val scroll = findViewById<android.widget.ScrollView>(R.id.scroll)
            val target = if (targetId != 0) findViewById<View>(targetId) else null
            target?.let { sections.reveal(it) }
            if (scroll != null && target != null) scroll.post {
                var y = 0
                var v: View? = target
                while (v != null && v !== scroll) {
                    y += v.top
                    v = v.parent as? View
                }
                val margin = (24 * resources.displayMetrics.density).toInt()
                scroll.smoothScrollTo(0, (y - margin).coerceAtLeast(0))
            }
        }

    }

    /**
     * The shop sheet's rows land on a part of the profile. A part is a whole card (Name and logo: Identity; Stamp and
     * signature; Payment QR and bank) or, for Shop type and Currency and calendar, that choice's own row inside the
     * Identity card, a card of its own being far longer than the screen. The part is opened, scrolled so its top sits
     * a margin below the status band (the band is above the scroll, so what lands at the top of the scroll is
     * what the owner sees first), flashed once, and the cursor goes to the first empty text box in it with the keyboard
     * after the scroll; none empty: no cursor and no keyboard (he reads first). Returns false for an unknown part.
     */
    private fun landOnPart(focus: String): Boolean {
        val scroll = findViewById<android.widget.ScrollView>(R.id.scroll) ?: return false
        val part: View
        val body: View
        val hasBoxes: Boolean
        when (focus) {
            FOCUS_NAME -> { part = findViewById(R.id.cardIdentity); body = findViewById(R.id.bodyIdentity); hasBoxes = true }
            FOCUS_STAMP -> { part = findViewById(R.id.cardSeals); body = findViewById(R.id.bodySeals); hasBoxes = true }
            FOCUS_PAYMENT -> { part = findViewById(R.id.cardPaid); body = findViewById(R.id.bodyPaid); hasBoxes = true }
            FOCUS_TRADE -> { part = findViewById<View>(R.id.btnTrade).parent as View; body = findViewById(R.id.bodyIdentity); hasBoxes = false }
            FOCUS_MONEY -> { part = findViewById<View>(R.id.btnCurrency).parent as View; body = findViewById(R.id.bodyIdentity); hasBoxes = false }
            else -> return false
        }
        sections.reveal(body)
        // The folded section's body is shown now; its own header sits inside the card, so the card is what lands.
        fun land(retry: Boolean) {
            if (isFinishing || isDestroyed) return
            if (part.height == 0 && retry) { scroll.postDelayed({ land(false) }, 60); return }
            var y = 0
            var v: View? = part
            while (v != null && v !== scroll) {
                y += v.top
                v = v.parent as? View
            }
            val margin = (12 * resources.displayMetrics.density).toInt()
            scroll.smoothScrollTo(0, (y - margin).coerceAtLeast(0))
            flashPart(part)
            if (hasBoxes) focusFirstEmpty(part)
        }
        scroll.post { land(true) }
        return true
    }

    /** A soft green wash over [part] that rises and fades once (not with the phone's animations off). */
    private fun flashPart(part: View) {
        if (!com.innovation313.roshankhata.ui.Motion.enabled(this)) return
        val wash = android.graphics.drawable.GradientDrawable().apply {
            cornerRadius = 14 * resources.displayMetrics.density
            setColor(androidx.core.content.ContextCompat.getColor(this@BusinessSettingsActivity, R.color.brand_green_text))
            alpha = 0
        }
        part.foreground = wash
        android.animation.ValueAnimator.ofInt(0, 70, 0).apply {
            duration = 1000
            addUpdateListener { wash.alpha = it.animatedValue as Int }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) { part.foreground = null }
            })
            start()
        }
    }

    /**
     * The cursor in the first text box of [part] that holds nothing; the keyboard follows once the scroll has
     * settled. Nothing empty: nothing happens, so the owner can read the card first.
     */
    private fun focusFirstEmpty(part: View) {
        val boxes = ArrayList<EditText>()
        fun walk(v: View) {
            if (v is EditText) {
                if (v.isShown && v.isEnabled && v.isFocusableInTouchMode) boxes.add(v)
            } else if (v is android.view.ViewGroup) {
                for (i in 0 until v.childCount) walk(v.getChildAt(i))
            }
        }
        walk(part)
        val first = boxes.firstOrNull { it.text.isNullOrBlank() } ?: return
        first.requestFocus()
        first.postDelayed({
            if (isFinishing || isDestroyed || !first.hasFocus()) return@postDelayed
            (getSystemService(INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager)?.showSoftInput(first, 0)
        }, 450)
    }

    /**
     * The header here is the first thing INSIDE the scroll, so ScreenInsets' padding for the status bar
     * scrolled away with it: opened at a box lower down (Add details on a statement, 8 Nov 2026, the owner's
     * photo), the page ran under the clock and the notification icons. The bar's height is now a band of the
     * header's own gradient above the scroll, and the header keeps its plain padding, so at the top of the page
     * nothing looks different and scrolled content never reaches the status bar.
     */
    private fun keepStatusBarClear() {
        val content = findViewById<android.view.ViewGroup>(android.R.id.content)?.getChildAt(0) as? android.widget.LinearLayout ?: return
        val header = findViewById<View>(R.id.header) ?: return
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(header, null)
        header.setPaddingRelative(
            header.paddingStart, (16 * resources.displayMetrics.density).toInt(),
            header.paddingEnd, header.paddingBottom
        )
        val band = View(this).apply {
            background = androidx.core.content.ContextCompat.getDrawable(this@BusinessSettingsActivity, R.drawable.bg_header_gradient)
        }
        content.addView(band, 0, android.widget.LinearLayout.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, 0))
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(band) { v, insets ->
            val bars = insets.getInsets(
                androidx.core.view.WindowInsetsCompat.Type.systemBars() or
                    androidx.core.view.WindowInsetsCompat.Type.displayCutout()
            )
            val lp = v.layoutParams
            if (lp.height != bars.top) {
                lp.height = bars.top
                v.layoutParams = lp
            }
            insets
        }
        androidx.core.view.ViewCompat.requestApplyInsets(content)
    }

    private fun afterChange(block: () -> Unit) = object : android.text.TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        override fun afterTextChanged(s: android.text.Editable?) = block()
    }

    /**
     * The preview's name, the initials in its logo square, and one detail
     * line — address and STRN — exactly as the invoice header prints them.
     */
    private fun refreshPreviewText() {
        val name = etBusinessName.text.toString().trim()
        // A shop with no name yet is asked for one, muted - never shown as "Roshan Khata": the invoice prints no
        // seller name then (M75), and the app's name read as the shop's (10 Nov 2026, the owner's photo).
        tvPreviewBusinessName.text = name.ifEmpty { getString(R.string.shop_add_name) }
        tvPreviewBusinessName.setTextColor(
            androidx.core.content.ContextCompat.getColor(this, if (name.isEmpty()) R.color.text_muted else R.color.brand_green_text)
        )
        // The header's own rule (InvoiceTemplateKit): "Al-Noor Traders" is AN on the paper, and was AT here.
        tvPreviewInitials.text = if (name.any { it.isLetter() }) com.innovation313.roshankhata.ui.Format.initials(name) else "R"
        // The seal in the preview carries the name as it is being typed, not only once saved (11 Nov 2026, the
        // owner's photo: "Noor Traders" in the box, ROSHAN KHATA on the seal until Save).
        if (::ivPreviewStampThumb.isInitialized && sealPreviewName != name) {
            sealPreviewName = name
            // Only the app's seal carries the name; the shop's own stamp was read from the disk again at each letter.
            if (BusinessProfile.sealChoice(this).printed(hasStamp) == com.innovation313.roshankhata.data.SealChoice.APP) showSealInPreview(pause = 250L)
        }
        val details = listOfNotNull(
            etBusinessAddress.text.toString().trim().ifEmpty { null },
            // Its groups stay on one line, in order (at 150% the number broke after 0300).
            etBusinessPhone.text.toString().trim().ifEmpty { null }?.let { com.innovation313.roshankhata.ui.Format.ltr(it.replace(' ', '\u00A0')) },
            etStrn.text.toString().trim().ifEmpty { null }?.let { "${BusinessProfile.taxLabel(this)} $it" }
        ).dotted()
        tvPreviewDetails.text = details
        tvPreviewDetails.visibility = if (details.isEmpty()) View.GONE else View.VISIBLE
    }

    /** The crop's own copy in the cache (ImageCropActivity's crop_*.png), once the picture was kept from it. */
    @androidx.annotation.WorkerThread
    private fun forgetCrop(app: android.content.Context, uri: Uri) {
        val file = uri.path?.let { java.io.File(it) } ?: return
        if (file.parentFile?.absolutePath == app.cacheDir.absolutePath && file.name.startsWith("crop_")) {
            runCatching { file.delete() }
        }
    }

    private fun confirmRemove(title: Int, onYes: () -> Unit) {
        MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setMessage(R.string.profile_remove_ask)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(title) { _, _ -> onYes() }
            .show()
    }

    private fun saveLogo(uri: Uri) {
        val app = applicationContext
        lifecycleScope.launch {
            // On AppScope (2 Dec 2026, the ANR images round): the decode, the PNG and the file's replace finish even if
            // the owner leaves this screen meanwhile; only the words below wait for the screen.
            val ok = AppScope.async { BusinessProfile.saveLogo(app, uri).also { forgetCrop(app, uri) } }.await()
            Toast.makeText(
                this@BusinessSettingsActivity,
                if (ok) R.string.bp_logo_saved else R.string.bp_logo_save_failed,
                Toast.LENGTH_SHORT
            ).show()
            refreshLogo()
        }
    }

    /** The logo row and the preview's square: the logo when there is one, the initials when not. */
    private fun refreshLogo() {
        lifecycleScope.launch {
            val logo = withContext(Dispatchers.IO) {
                BusinessProfile.loadLogo(this@BusinessSettingsActivity)
            }
            if (logo == null) {
                ivLogoPreview.visibility = View.GONE
                ivNoLogo.visibility = View.VISIBLE
                btnRemoveLogo.visibility = View.GONE
                pictureState(btnPickLogo, ivLogoPreview, false)
                ivPreviewLogo.visibility = View.GONE
                tvPreviewInitials.visibility = View.VISIBLE
                (ivPreviewLogo.parent as? View)?.setBackgroundResource(R.drawable.bg_business_logo_solid)
            } else {
                ivLogoPreview.setImageBitmap(logo)
                ivLogoPreview.visibility = View.VISIBLE
                ivNoLogo.visibility = View.GONE
                btnRemoveLogo.visibility = View.VISIBLE
                pictureState(btnPickLogo, ivLogoPreview, true)
                ivPreviewLogo.setImageBitmap(logo)
                ivPreviewLogo.visibility = View.VISIBLE
                tvPreviewInitials.visibility = View.GONE
                // The logo whole on white, as the invoice prints it (10 Nov 2026, the owner's photo: on the green tile
                // a coloured logo was pressed into the green).
                (ivPreviewLogo.parent as? View)?.setBackgroundResource(R.drawable.bg_logo_tile)
            }
        }
    }

    private fun saveSignature(uri: Uri) {
        val app = applicationContext
        lifecycleScope.launch {
            // On AppScope (2 Dec 2026, the ANR images round): the decode, the PNG and the file's replace finish even if
            // the owner leaves this screen meanwhile; only the words below wait for the screen.
            val ok = AppScope.async { BusinessProfile.saveSignature(app, uri).also { forgetCrop(app, uri) } }.await()
            Toast.makeText(
                this@BusinessSettingsActivity,
                if (ok) R.string.signature_saved else R.string.signature_save_failed,
                Toast.LENGTH_SHORT
            ).show()
            refreshSignature()
        }
    }

    private fun refreshSignature() {
        lifecycleScope.launch {
            val signature = withContext(Dispatchers.IO) {
                BusinessProfile.loadSignature(this@BusinessSettingsActivity)
            }
            if (signature == null) {
                ivSignaturePreview.visibility = android.view.View.GONE
                tvNoSignature.visibility = android.view.View.VISIBLE
                btnRemoveSignature.visibility = android.view.View.GONE
                pictureState(btnPickSignature, ivSignaturePreview, false)
                hasSignature = false
            } else {
                ivSignaturePreview.setImageBitmap(signature)
                ivSignaturePreview.visibility = android.view.View.VISIBLE
                tvNoSignature.visibility = android.view.View.GONE
                btnRemoveSignature.visibility = android.view.View.VISIBLE
                pictureState(btnPickSignature, ivSignaturePreview, true)
                hasSignature = true
            }
            sections.refreshAll()
        }
    }

    private fun saveStamp(uri: Uri) {
        val app = applicationContext
        lifecycleScope.launch {
            // On AppScope (2 Dec 2026, the ANR images round): the decode, the PNG and the file's replace finish even if
            // the owner leaves this screen meanwhile; only the words below wait for the screen.
            val ok = AppScope.async { BusinessProfile.saveStamp(app, uri).also { forgetCrop(app, uri) } }.await()
            Toast.makeText(
                this@BusinessSettingsActivity,
                if (ok) R.string.stamp_saved else R.string.stamp_save_failed,
                Toast.LENGTH_SHORT
            ).show()
            refreshStamp()
        }
    }

    /**
     * The papers' one seal (10 Nov 2026, the owner): Roshan Khata's by default, the shop's own stamp when chosen and
     * kept, or none. Saved the moment it is chosen; "my own stamp" waits for a stamp picture.
     */
    private fun showSealChoice() {
        val group = findViewById<android.widget.RadioGroup>(R.id.rgSealChoice) ?: return
        val own = findViewById<android.widget.RadioButton>(R.id.rbSealOwn)
        own.isEnabled = hasStamp
        findViewById<View>(R.id.tvSealOwnNeeds).visibility = if (hasStamp) View.GONE else View.VISIBLE
        val shown = when (BusinessProfile.sealChoice(this).printed(hasStamp)) {
            com.innovation313.roshankhata.data.SealChoice.APP -> R.id.rbSealApp
            com.innovation313.roshankhata.data.SealChoice.OWN -> R.id.rbSealOwn
            com.innovation313.roshankhata.data.SealChoice.NONE -> R.id.rbSealNone
        }
        group.setOnCheckedChangeListener(null)
        group.check(shown)
        showSealInPreview()
        group.setOnCheckedChangeListener { _, id ->
            val choice = when (id) {
                R.id.rbSealOwn -> com.innovation313.roshankhata.data.SealChoice.OWN
                R.id.rbSealNone -> com.innovation313.roshankhata.data.SealChoice.NONE
                else -> com.innovation313.roshankhata.data.SealChoice.APP
            }
            if (com.innovation313.roshankhata.data.ViewerMode.isOn(this)) { showSealChoice(); return@setOnCheckedChangeListener }
            BusinessProfile.setSealChoice(this, choice)
            showSealInPreview()
            sections.refreshAll()
        }
        group.isEnabled = !com.innovation313.roshankhata.data.ViewerMode.isOn(this)
    }

    /** The name the preview's seal was last drawn with. */
    private var sealPreviewName: String? = null

    /**
     * The header preview shows the seal the papers will carry (10 Nov 2026): the Roshan Khata seal with today's date,
     * the shop's own stamp when that is chosen, or the empty slot when none.
     */
    private fun showSealInPreview(pause: Long = 0L) {
        sealDraw.cancel()
        when (BusinessProfile.sealChoice(this).printed(hasStamp)) {
            com.innovation313.roshankhata.data.SealChoice.NONE -> {
                ivPreviewStampThumb.visibility = View.GONE
                tvPreviewStampPlaceholder.visibility = View.VISIBLE
            }
            com.innovation313.roshankhata.data.SealChoice.OWN -> {
                lifecycleScope.launch {
                    val stamp = withContext(Dispatchers.IO) { BusinessProfile.loadStamp(this@BusinessSettingsActivity) }
                    ivPreviewStampThumb.setImageBitmap(stamp)
                    ivPreviewStampThumb.visibility = if (stamp != null) View.VISIBLE else View.GONE
                    tvPreviewStampPlaceholder.visibility = if (stamp != null) View.GONE else View.VISIBLE
                }
            }
            com.innovation313.roshankhata.data.SealChoice.APP -> {
                val side = (96 * resources.displayMetrics.density).toInt()
                val typed = if (::etBusinessName.isInitialized) etBusinessName.text?.toString() else null
                sealDraw.show(pause, compute = {
                    val bmp = android.graphics.Bitmap.createBitmap(side, side, android.graphics.Bitmap.Config.ARGB_8888)
                    com.innovation313.roshankhata.data.InvoiceTemplateKit.drawRecordSeal(
                        android.graphics.Canvas(bmp), side / 2f, side / 2f, side * 0.92f,
                        com.innovation313.roshankhata.ui.Format.dateOnly(System.currentTimeMillis()).uppercase(), "INVOICE",
                        top = com.innovation313.roshankhata.data.InvoiceTemplateKit.sealNameOf(typed)
                    )
                    // A picture on this screen, not a paper: nothing to play when a PDF opens next.
                    com.innovation313.roshankhata.data.SealMark.clear()
                    bmp
                }) { bmp ->
                    ivPreviewStampThumb.setImageBitmap(bmp)
                    ivPreviewStampThumb.visibility = View.VISIBLE
                    tvPreviewStampPlaceholder.visibility = View.GONE
                }
            }
        }
    }

    /**
     * A picture row's one look (11 Nov 2026, the owner: a wide outlined Add beside a small dashed box looked
     * unfinished): Add with a plus while empty, Change with the pencil once set; the thumb dashed while empty and a
     * plain white tile once it holds a picture.
     */
    private fun pictureState(button: com.google.android.material.button.MaterialButton, thumb: View, has: Boolean) {
        button.setText(if (has) R.string.bp_change else R.string.bp_add)
        button.setIconResource(if (has) R.drawable.ic_edit else R.drawable.ic_add_plain)
        (thumb.parent as? View)?.setBackgroundResource(if (has) R.drawable.bg_logo_tile else R.drawable.bg_preview_thumb_slot)
    }

    private fun refreshStamp() {
        lifecycleScope.launch {
            val stamp = withContext(Dispatchers.IO) {
                BusinessProfile.loadStamp(this@BusinessSettingsActivity)
            }
            if (stamp == null) {
                ivStampPreview.visibility = View.GONE
                tvNoStamp.visibility = View.VISIBLE
                btnRemoveStamp.visibility = View.GONE
                pictureState(btnPickStamp, ivStampPreview, false)
                ivPreviewStampThumb.visibility = View.GONE
                tvPreviewStampPlaceholder.visibility = View.VISIBLE
            } else {
                ivStampPreview.setImageBitmap(stamp)
                ivStampPreview.visibility = View.VISIBLE
                tvNoStamp.visibility = View.GONE
                btnRemoveStamp.visibility = View.VISIBLE
                pictureState(btnPickStamp, ivStampPreview, true)
                ivPreviewStampThumb.setImageBitmap(stamp)
                ivPreviewStampThumb.visibility = View.VISIBLE
                tvPreviewStampPlaceholder.visibility = View.GONE
            }
            hasStamp = stamp != null
            showSealChoice()
            sections.refreshAll()
        }
    }

    /**
     * "Is this the right code?" is asked on the picture just cropped, before it replaces anything (23 Dec 2026, R5a-07). It was asked after:
     * a phone turned at the question never asked again, and every statement carried the wrong code; "Remove" left the shop with none,
     * though the old one had been right. A wrong code here sends real money to the wrong account.
     */
    private fun askQr(uri: Uri) {
        val app = applicationContext
        qrWaiting = uri
        lifecycleScope.launch {
            val picture = withContext(Dispatchers.IO) { BusinessProfile.readQr(app, uri) }
            if (picture == null) {
                qrWaiting = null
                refreshQr()
                Toast.makeText(this@BusinessSettingsActivity, R.string.qr_save_failed, Toast.LENGTH_LONG).show()
                return@launch
            }
            showQr(picture)
            val dialog = MaterialAlertDialogBuilder(this@BusinessSettingsActivity)
                .setTitle(R.string.qr_confirm_title)
                .setMessage(R.string.qr_confirm_message)
                // Not his: the code that was there stays.
                .setNegativeButton(R.string.cancel) { _, _ ->
                    qrWaiting = null
                    AppScope.launch { forgetCrop(app, uri) }
                    refreshQr()
                }
                .setPositiveButton(R.string.qr_confirm_yes) { _, _ -> keepQr(uri) }
                .setCancelable(false)
                .create()
            com.innovation313.roshankhata.ui.DialogLife.bind(this@BusinessSettingsActivity, dialog)
            dialog.show()
        }
    }

    private fun keepQr(uri: Uri) {
        val app = applicationContext
        qrWaiting = null
        lifecycleScope.launch {
            // On AppScope (2 Dec 2026, the ANR images round): the decode, the PNG and the file's replace finish even if
            // the owner leaves this screen meanwhile; only the words below wait for the screen.
            val ok = AppScope.async {
                BusinessProfile.saveQr(app, uri).also {
                    forgetCrop(app, uri)
                    if (it) BusinessProfile.logChanged(app, com.innovation313.roshankhata.data.ShopDetailsLog.QR)
                }
            }.await()
            refreshQr()
            Toast.makeText(this@BusinessSettingsActivity, if (ok) R.string.qr_saved else R.string.qr_save_failed, if (ok) Toast.LENGTH_SHORT else Toast.LENGTH_LONG).show()
        }
    }

    private fun confirmRemoveQr() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.remove_qr)
            .setMessage(R.string.profile_remove_ask)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.remove_qr) { _, _ ->
                val app = applicationContext
                lifecycleScope.launch {
                    AppScope.async {
                        BusinessProfile.removeQr(app)
                        BusinessProfile.logChanged(app, com.innovation313.roshankhata.data.ShopDetailsLog.QR)
                    }.await()
                    refreshQr()
                    Toast.makeText(this@BusinessSettingsActivity, R.string.qr_removed, Toast.LENGTH_SHORT).show()
                }
            }
            .show()
    }

    private fun refreshQr() {
        lifecycleScope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                BusinessProfile.loadQr(this@BusinessSettingsActivity)
            }
            // A code waiting for his word is on the screen: the kept one is not drawn over it.
            if (qrWaiting == null) showQr(bitmap)
        }
    }

    private fun showQr(bitmap: android.graphics.Bitmap?) {
        if (bitmap != null) {
            ivQrPreview.setImageBitmap(bitmap)
            ivQrPreview.visibility = View.VISIBLE
            tvNoQr.visibility = View.GONE
            btnRemoveQr.visibility = View.VISIBLE
            pictureState(btnPickQr, ivQrPreview, true)
            hasQr = true
            ivPreviewQrThumb.setImageBitmap(bitmap)
            ivPreviewQrThumb.visibility = View.VISIBLE
            tvPreviewQrPlaceholder.visibility = View.GONE
        } else {
            ivQrPreview.visibility = View.GONE
            tvNoQr.visibility = View.VISIBLE
            btnRemoveQr.visibility = View.GONE
            pictureState(btnPickQr, ivQrPreview, false)
            hasQr = false
            ivPreviewQrThumb.visibility = View.GONE
            tvPreviewQrPlaceholder.visibility = View.VISIBLE
        }
        sections.refreshAll()
    }

    // ---------- Trade / shoba (4 Oct 2026) ----------

    private fun renderTrade() {
        btnTrade.text = Trade.current(this).label(this)
        sections.refreshAll()
    }

    /** Saved the moment it is chosen, like the currency: a setting, not a text field. */
    private fun chooseTrade() {
        com.innovation313.roshankhata.ui.TradePicker.show(this, Trade.current(this), required = false) {
            BusinessProfile.setTrade(this, it)
            renderTrade()
        }
    }

    /** The switches of the trades' tools (schema 47), each written as it is pressed: the owner's to change. */
    private fun chooseTools() {
        val dao = com.innovation313.roshankhata.data.KhataDatabase.get(this).khataDao()
        com.innovation313.roshankhata.ui.AccessUi.allowed(this, dao, com.innovation313.roshankhata.data.Access.Permission.SETTINGS, getString(R.string.tools_title)) {
            val dark = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
            val words = com.innovation313.roshankhata.data.AndroidWords(this)
            val trade = BusinessProfile.trade(this)
            val view = androidx.compose.ui.platform.ComposeView(this)
            com.google.android.material.dialog.MaterialAlertDialogBuilder(this).setTitle(R.string.tools_title).setView(view).setPositiveButton(R.string.close, null).show()
                .also { com.innovation313.roshankhata.ui.FormFocus.allowKeyboard(it) }
            view.setContent {
                com.innovation313.roshankhata.screens.RoshanTheme(dark = dark, phone = true) {
                    com.innovation313.roshankhata.words.ProvideWords(words) { com.innovation313.roshankhata.screens.ShopToolSwitches(dao, trade) }
                }
            }
        }
    }

    // ---------- Currency sign (4 Oct 2026) ----------

    private fun calendarLabel(kind: com.innovation313.roshankhata.data.ShopCalendar.Kind): String = getString(when (kind) {
        com.innovation313.roshankhata.data.ShopCalendar.Kind.GREGORIAN -> R.string.calendar_gregorian
        com.innovation313.roshankhata.data.ShopCalendar.Kind.HIJRI -> R.string.calendar_hijri
        com.innovation313.roshankhata.data.ShopCalendar.Kind.JALALI -> R.string.calendar_jalali
    })

    private fun renderCalendar() {
        findViewById<com.google.android.material.button.MaterialButton>(R.id.btnCalendar).text =
            calendarLabel(BusinessProfile.calendar(this))
    }

    private fun chooseCalendar() {
        val kinds = com.innovation313.roshankhata.data.ShopCalendar.Kind.values()
        val current = BusinessProfile.calendar(this)
        val choices = kinds.map {
            ChoiceSheet.Option(calendarLabel(it), icon = R.drawable.ic_calendar,
                iconTint = R.color.tile_insights_fg, tile = R.color.tile_insights_bg)
        }
        ChoiceSheet.show(this, getString(R.string.bp_calendar), choices, kinds.indexOf(current)) { which ->
            com.innovation313.roshankhata.data.ShopCalendar.set(this, kinds[which])
            if (kinds[which] != current) BusinessProfile.logChanged(this, com.innovation313.roshankhata.data.ShopDetailsLog.CALENDAR)
            renderCalendar()
        }
    }

    private var countryChanged: () -> Unit = {}

    private fun renderCountry() {
        val c = BusinessProfile.country(this)
        // The flag as the setup and the country page show it (5 Nov 2026).
        btnCountry.text = com.innovation313.roshankhata.ui.DeviceRegion.flag(c) + "  " +
            com.innovation313.roshankhata.ui.CountryPicker.name(this, c)
    }

    /**
     * The shop's country (21 Oct 2026). Saved the moment it is chosen, like
     * the currency. Choosing a country also offers its currency and calendar
     * when the shop still has the defaults, so a Saudi shop is not left on
     * rupees; a sign the owner chose himself is kept.
     */
    private fun chooseCountry() {
        val current = BusinessProfile.country(this)
        // The setup's own country page (5 Nov 2026): flags, codes, search, the phone's country first.
        com.innovation313.roshankhata.ui.CountryPicker.show(this, current, title = getString(R.string.bp_country)) { chosen ->
            if (isFinishing || isDestroyed) return@show
            BusinessProfile.setCountry(this, chosen)
            if (chosen != current) BusinessProfile.logChanged(this, com.innovation313.roshankhata.data.ShopDetailsLog.COUNTRY)
            renderCountry()
            renderWalletHelp()
            countryChanged()
            offerCountrySettings(chosen)
        }
    }

    /**
     * A new country's currency and calendar (10 Nov 2026, the owner: Saudi Arabia chosen, and the sheet still said
     * BDT and Solar Hijri). They changed by themselves only from the app's defaults, so a second change of country
     * left the first one's behind. Now, when either differs from the chosen country's, the owner is asked once,
     * both named; keeping them is one tap, since a shop may truly take another currency. Figures are not
     * converted either way.
     */
    private fun offerCountrySettings(chosen: com.innovation313.roshankhata.data.ShopCountry) {
        if (chosen == com.innovation313.roshankhata.data.ShopCountry.OTHER) return
        val cal = com.innovation313.roshankhata.data.ShopCalendar
        val nowSign = BusinessProfile.currency(this)
        val nowCal = BusinessProfile.calendar(this)
        if (nowSign == chosen.currencySign && nowCal == chosen.calendar) return
        val theirs = Currency.label(chosen.currencySign) wideDot calendarLabel(chosen.calendar)
        val mine = Currency.label(nowSign) wideDot calendarLabel(nowCal)
        val sheet = com.innovation313.roshankhata.ui.ChoiceSheet
        sheet.show(
            this,
            title = getString(R.string.country_follow_title, com.innovation313.roshankhata.ui.CountryPicker.name(this, chosen)),
            message = getString(R.string.country_follow_body),
            options = listOf(sheet.done(theirs), sheet.stop(getString(R.string.country_follow_keep, mine)))
        ) { which ->
            if (which != 0 || isFinishing || isDestroyed) return@show
            Currency.set(this, chosen.currencySign)
            cal.set(this, chosen.calendar)
            BusinessProfile.logChanged(this, com.innovation313.roshankhata.data.ShopDetailsLog.run { changed(mapOf(CURRENCY to nowSign, CALENDAR to nowCal.name), mapOf(CURRENCY to chosen.currencySign, CALENDAR to chosen.calendar.name)) })
            renderCurrency()
            renderCalendar()
        }
    }

    /** The wallet services of the shop's country under the wallet box (none named for a country with none listed). */
    private fun renderWalletHelp() {
        findViewById<com.google.android.material.textfield.TextInputLayout>(R.id.tilBankJazzCash).helperText =
            BusinessProfile.country(this).wallets.takeIf { it.isNotBlank() }
    }

    private fun renderCurrency() {
        btnCurrency.text = Currency.label(BusinessProfile.currency(this))
    }

    /**
     * Saved the moment it is chosen (like the statement-photo switch), not
     * with the text fields: a sign is a setting, and the owner should see
     * the whole app change at once. Figures are not converted — see [Currency].
     */
    private fun chooseCurrency() {
        val current = BusinessProfile.currency(this)
        // The sign itself sits in the tile (10 Oct), the code beside it; the
        // last card types any other sign.
        val choices = Currency.CHOICES.map { (sign, code) ->
            ChoiceSheet.Option(code, glyph = sign, glyphSp = if (sign.length > 2) 11f else 15f,
                iconTint = R.color.backup_ink, tile = R.color.tile_bills_bg)
        } + ChoiceSheet.Option(getString(R.string.currency_custom), icon = R.drawable.ic_hash,
            iconTint = R.color.tile_settings_fg, tile = R.color.tile_settings_bg)
        val checked = Currency.CHOICES.indexOfFirst { it.first == current }
        ChoiceSheet.show(this, getString(R.string.bp_currency), choices, checked) { which ->
            if (which < Currency.CHOICES.size) {
                setCurrency(current, Currency.CHOICES[which].first)
            } else {
                typeCurrency(current)
            }
        }
    }

    private fun setCurrency(before: String, sign: String) {
        Currency.set(this, sign)
        if (BusinessProfile.currency(this) != before) BusinessProfile.logChanged(this, com.innovation313.roshankhata.data.ShopDetailsLog.CURRENCY)
        renderCurrency()
    }

    private fun typeCurrency(current: String) {
        val input = com.innovation313.roshankhata.ui.FormBox.style(EditText(this)).apply {
            setText(current)
            hint = getString(R.string.currency_custom_hint)
            filters = arrayOf(android.text.InputFilter.LengthFilter(Currency.MAX_LENGTH))
            setSingleLine()
            setSelection(text.length)
        }
        val pad = (20 * resources.displayMetrics.density).toInt()
        val box = android.widget.FrameLayout(this).apply {
            setPadding(pad, pad / 2, pad, 0)
            addView(input)
        }
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.currency_custom)
            .setView(box)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.ok, null)
            .show().also { com.innovation313.roshankhata.ui.KeyboardFollow.dialog(it) }
        com.innovation313.roshankhata.ui.FormGuard.onSave(dialog) {
            val sign = input.text.toString()
            // An empty box is no sign (23 Dec 2026, R5a-11): it made a Dubai shop's AED "Rs" on every paper, without a word.
            if (sign.isBlank()) { input.error = getString(R.string.currency_custom_hint); return@onSave false }
            setCurrency(current, sign)
            true
        }
    }

    companion object {
        /** Which part of the profile to bring into view: one of the FOCUS_ values. */
        const val EXTRA_FOCUS = "focus"
        const val FOCUS_NAME = "name"
        /** The phone field (the poster screen sends the owner here when it is empty). */
        const val FOCUS_PHONE = "phone"
        const val FOCUS_STAMP = "stamp"
        const val FOCUS_PAYMENT = "payment"
        const val FOCUS_TRADE = "trade"
        /** The currency and calendar choices (the shop sheet's "Currency and calendar" row). */
        const val FOCUS_MONEY = "money"
        /**
         * With EXTRA_FOCUS, from the shop sheet: land on the chosen part with a margin, flash it and put the cursor in its
         * first empty box. Without it (a missing box sent for: Add details, the poster) the older scroll to that box stays.
         */
        const val EXTRA_LAND = "land_on_part"
    }
}
