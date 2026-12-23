package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.get

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.widget.EditText
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import com.google.android.material.checkbox.MaterialCheckBox
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.Zakat
import com.innovation313.roshankhata.data.ZakatInputs
import com.innovation313.roshankhata.ui.Calc
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.ZakatBox
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Zakat reference calculator.
 *
 * This screen is a reference aid, never a ruling. The disclaimer is shown
 * at the top of the screen — not buried below the result — because the number
 * this produces could otherwise be mistaken for a fatwa.
 */
class ZakatActivity : BaseActivity() {

    private lateinit var etSilverPrice: EditText
    private lateinit var etCashStock: EditText
    private lateinit var cbIncludeDoubtful: MaterialCheckBox

    private lateinit var tvNisabValue: TextView
    private lateinit var tvCertain: TextView
    private lateinit var tvQarzeHasna: TextView
    private lateinit var tvDoubtful: TextView
    private lateinit var tvPayables: TextView
    private lateinit var tvWealth: TextView
    private lateinit var tvZakatDue: TextView
    private lateinit var tvNisabStatus: TextView
    private lateinit var toggleNisab: com.google.android.material.button.MaterialButtonToggleGroup
    private lateinit var tvNisabStandardNote: TextView
    private lateinit var toggleUnit: com.google.android.material.button.MaterialButtonToggleGroup
    private lateinit var tvPriceWarning: TextView
    private var useGold = false

    /**
     * Tola by default. It is the only unit a sarafa bazaar quotes, so it is
     * the only unit the owner will have a number for without doing arithmetic
     * first — and doing that arithmetic in his head is how 66 was entered for
     * silver.
     */
    /** Tola where metal is quoted so (PK, IN, BD), else grams (21 Oct 2026). */
    private var perTola = com.innovation313.roshankhata.data.ShopCountry.current.tola

    private val dao by lazy { KhataDatabase.get(this).khataDao() }

    /** Latest ledger figures, refreshed reactively. */
    private var inputs = ZakatInputs(0.0, 0.0, 0.0, 0.0)
    private var ledgerRead = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_zakat)

        // Edge-to-edge, the mechanism proven on the Home screen.
        com.innovation313.roshankhata.ui.ScreenInsets.on(this)

        etSilverPrice = findViewById(R.id.etSilverPrice)
        toggleNisab = findViewById(R.id.toggleNisab)
        tvNisabStandardNote = findViewById(R.id.tvNisabStandardNote)

        // Default to silver (lower nisab). Selecting gold swaps the standard and
        // the field hint; the note under the result explains what each means.
        toggleNisab.check(R.id.btnSilver)
        tvNisabStandardNote.setText(R.string.nisab_silver_note)
        toggleNisab.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            useGold = checkedId == R.id.btnGold
            showPriceWords()
            tvNisabStandardNote.setText(
                if (useGold) R.string.nisab_gold_note else R.string.nisab_silver_note
            )
            recalculate()
        }

        toggleUnit = findViewById(R.id.toggleUnit)
        tvPriceWarning = findViewById(R.id.tvPriceWarning)
        toggleUnit.check(if (perTola) R.id.btnPerTola else R.id.btnPerGram)
        toggleUnit.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            perTola = checkedId == R.id.btnPerTola
            showPriceWords()
            recalculate()
        }
        showPriceWords()

        etCashStock = findViewById(R.id.etCashStock)
        cbIncludeDoubtful = findViewById(R.id.cbIncludeDoubtful)

        tvNisabValue = findViewById(R.id.tvNisabValue)
        tvCertain = findViewById(R.id.tvCertain)
        tvQarzeHasna = findViewById(R.id.tvQarzeHasna)
        tvDoubtful = findViewById(R.id.tvDoubtful)
        tvPayables = findViewById(R.id.tvPayables)
        tvWealth = findViewById(R.id.tvWealth)
        tvZakatDue = findViewById(R.id.tvZakatDue)
        tvNisabStatus = findViewById(R.id.tvNisabStatus)

        val watcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) = recalculate()
        }
        etSilverPrice.addTextChangedListener(watcher)
        etCashStock.addTextChangedListener(watcher)

        // The app's own calculator pad (21 Oct), pinned under the page while
        // the price or the cash-and-stock box has the focus, typing into that
        // one. The boxes are still read with evalPad, as before.
        com.innovation313.roshankhata.ui.CalcPad.bindAll(
            root = findViewById(R.id.zakatScroll),
            pad = findViewById(R.id.zakatKeypad),
            fields = listOf(etSilverPrice, etCashStock),
            results = mapOf(
                etSilverPrice to findViewById<TextView>(R.id.tvPriceResult),
                etCashStock to findViewById<TextView>(R.id.tvCashStockResult)
            )
        )
        cbIncludeDoubtful.setOnCheckedChangeListener { _, _ -> recalculate() }

        observeLedger()
    }

    /**
     * The price box names the metal and the unit the two toggles chose (25 Oct
     * 2026, the audit): it said "per gram" under "Per tola" — the default in
     * Pakistan — and a gram's price read as a tola's puts the nisab 11.66
     * times too low. The silver standard's own words show only while silver
     * is the standard chosen.
     */
    private fun showPriceWords() {
        etSilverPrice.setHint(
            when {
                useGold && perTola -> R.string.gold_price_hint_tola
                useGold -> R.string.gold_price_hint
                perTola -> R.string.silver_price_hint_tola
                else -> R.string.silver_price_hint
            }
        )
        // The same words stay above the box once a price is in it (RK-117).
        findViewById<TextView>(R.id.tvPriceLabel).text = etSilverPrice.hint
        findViewById<TextView>(R.id.tvNisabHelp).visibility =
            if (useGold) android.view.View.GONE else android.view.View.VISIBLE
    }

    private fun observeLedger() {
        lifecycleScope.launch {
            dao.observeZakatBalancesByParty().collectLatest { rows ->

                // Per customer, so money owed to the shop and money the shop
                // owes stay two different things all the way to the screen.
                inputs = Zakat.fromParties(rows)
                ledgerRead = true

                tvCertain.text =
                    getString(R.string.certain_receivables, Format.moneyLtr(inputs.certainReceivables))
                tvQarzeHasna.text =
                    getString(R.string.qarze_hasna_given, Format.moneyLtr(inputs.qarzeHasnaGiven))
                tvPayables.text =
                    getString(R.string.you_owe_others, Format.moneyLtr(inputs.payables))

                recalculate()
            }
        }
    }

    private fun recalculate() {
        // evalPad, not toDoubleOrNull. Every other amount field in the app
        // totals a sum typed into it — "2500+1200" or "300*40" — and this one
        // silently read the whole thing as zero, so a shopkeeper adding up
        // their stock in the box got no answer and no reason why.
        // Since 22 Dec 2026 (RK-181) a box that cannot be read, or holds a figure below nought, is said and gives no
        // figure: it used to count as nought, and the page answered "no Zakat" from a mistyped sum.
        val priceBox = ZakatBox.of(etSilverPrice.text.toString())
        val cashBox = ZakatBox.of(etCashStock.text.toString())
        sayUnder(R.id.tvPriceUnread, priceBox)
        sayUnder(R.id.tvCashStockUnread, cashBox)
        val price = (priceBox as? ZakatBox.Figure)?.value ?: 0.0
        val cashStock = (cashBox as? ZakatBox.Figure)?.value

        // "(excluded)" or "(counted)", as the box under it is ticked (RK-180). Words only.
        if (ledgerRead) tvDoubtful.text = getString(
            if (cbIncludeDoubtful.isChecked) R.string.doubtful_receivables_counted else R.string.doubtful_receivables,
            Format.moneyLtr(inputs.doubtfulReceivables)
        )

        val nisab = Zakat.nisab(price, gold = useGold, perTola = perTola)

        // The working, not just the answer. The owner asked to be able to
        // trust this figure himself, and a number he has to take on faith is
        // not one he can check. Spelled out, "52.5 tola of silver x your rate"
        // also shows him which unit he is being asked for.
        tvNisabValue.text = if (nisab > 0) {
            getString(
                R.string.nisab_working,
                Calc.trim(Zakat.nisabWeight(useGold, perTola)) + " " +
                    getString(if (perTola) R.string.unit_tola else R.string.unit_gram),
                getString(if (useGold) R.string.metal_gold else R.string.metal_silver),
                Format.moneyLtr(price),
                Format.moneyLtr(nisab)
            )
        } else {
            getString(R.string.nisab_enter_price)
        }

        // A rate out by an order of magnitude is almost always the other unit.
        // Said once, quietly, and never in the way of the answer.
        tvPriceWarning.visibility =
            if (Zakat.priceLooksOff(price, gold = useGold, perTola = perTola)) {
                tvPriceWarning.text = getString(R.string.price_looks_off)
                android.view.View.VISIBLE
            } else {
                android.view.View.GONE
            }

        // Never a nought for a figure that was not worked out: a dash, and under it what is missing.
        val dash = "\u2014"
        if (cashStock == null) {
            tvWealth.text = dash
            tvZakatDue.text = dash
            tvNisabStatus.text = whyUnread(cashBox)
            return
        }
        val wealth = Zakat.zakatableWealth(
            inputs = inputs,
            cashAndStock = cashStock,
            includeDoubtful = cbIncludeDoubtful.isChecked
        )
        tvWealth.text = Format.money(wealth)

        if (nisab <= 0.0) {
            tvZakatDue.text = dash
            tvNisabStatus.text = if (priceBox is ZakatBox.Figure) getString(R.string.nisab_needed_first) else whyUnread(priceBox)
            return
        }
        tvZakatDue.text = Format.money(Zakat.zakatDue(wealth, nisab))
        tvNisabStatus.setText(if (Zakat.meetsNisab(wealth, nisab)) R.string.above_nisab else R.string.below_nisab)
    }

    /** Why [box] gives no figure. */
    private fun whyUnread(box: ZakatBox): String = when (box) {
        ZakatBox.BelowZero -> getString(R.string.amount_no_minus)
        ZakatBox.TooBig -> getString(R.string.calc_too_big, Format.signedIfNegative(Calc.MAX_ABS))
        else -> getString(R.string.zakat_box_unreadable)
    }

    /** The red line under a box. A minus already has the pad's own line there, and a sum still being typed is no mistake. */
    private fun sayUnder(line: Int, box: ZakatBox) {
        val said = box == ZakatBox.Unreadable || box == ZakatBox.TooBig
        findViewById<TextView>(line).apply {
            if (said) text = whyUnread(box)
            visibility = if (said) android.view.View.VISIBLE else android.view.View.GONE
        }
    }
}
