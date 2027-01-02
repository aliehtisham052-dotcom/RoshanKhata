package com.innovation313.roshankhata.ui

import android.graphics.Bitmap
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat.AccessibilityActionCompat
import androidx.lifecycle.lifecycleScope
import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.data.BalancePrivacy
import com.innovation313.roshankhata.data.BillPhoto
import com.innovation313.roshankhata.data.BookRecords
import com.innovation313.roshankhata.data.Hudhud
import com.innovation313.roshankhata.data.HudhudBook
import com.innovation313.roshankhata.data.WordIds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Two things on Hudhud's card (2 Jan 2027, from the owner's pictures):
 *  - the choices of a question he is not sure of, as rows to tap. The one tapped is asked as its chip would be, and its answer opens in
 *    that row: the sheet's own answer (hudAnswer) gets the row as its head and a lit edge, and the other rows stay under it, quieter;
 *  - the pictures the book keeps: a customer's face beside his name, or a row for each bill, cheque or receipt, each shown large by the
 *    app's own viewer ([KeptPhoto]). They are read small, off the main thread, and let go with the card.
 *
 * Any other card is left exactly as it was: with no choice and no picture every part here is gone and hudAnswer has no frame.
 */
internal class HudhudCards(private val host: ComponentActivity, sheet: View, private val on: On) {

    /** What a tap does; the sheet's own ways. */
    interface On {
        fun pick(words: String, ask: Hudhud.Ask)
        /** "None of these": the next step. */
        fun none(words: String)
        /** The opened choice closed again. */
        fun fold()
        fun khata(a: HudhudBook.Answer, who: Long?)
    }

    /** The card with the choices, the question it answered, and the choice whose answer is open. */
    class Choosing(val card: HudhudBook.Answer, val ask: Hudhud.Ask?, val opened: Hudhud.Ask? = null)

    private val answer: LinearLayout = sheet.findViewById(R.id.hudAnswer)
    private val opened: LinearLayout = sheet.findViewById(R.id.hudOpened)
    private val options: LinearLayout = sheet.findViewById(R.id.hudOptions)
    private val pictures: LinearLayout = sheet.findViewById(R.id.hudPictures)
    private val inflater = LayoutInflater.from(host)

    /** The small copies on show, and the ones still being read. */
    private val held = ArrayList<Pair<ImageView, Bitmap>>()
    private val reads = ArrayList<Job>()

    private fun px(dp: Int): Int = (dp * host.resources.displayMetrics.density).toInt()

    /** The rows and pictures of [a]; nothing of the card before stays. */
    fun draw(a: HudhudBook.Answer, choosing: Choosing?) {
        letGo()
        for (v in listOf(opened, options, pictures)) { v.removeAllViews(); v.visibility = View.GONE }
        val open = choosing?.opened
        answer.background = if (open == null) null else ContextCompat.getDrawable(host, R.drawable.bg_hudhud_option_open)
        val pad = if (open == null) 0 else px(12)
        answer.setPadding(pad, pad, pad, pad)
        if (choosing != null) drawOptions(choosing)
        if (a.pictures.isNotEmpty()) {
            pictures.visibility = View.VISIBLE
            val hidden = BalancePrivacy.isHidden(host)
            val face = HudhudCardLook.person(a.pictures)
            if (face != null) drawPerson(a, face, hidden) else drawRows(a, hidden)
        }
    }

    /** The pictures of this card are let go; nothing still being read is drawn after it. */
    fun letGo() {
        reads.forEach { it.cancel() }
        reads.clear()
        for ((view, bitmap) in held) { view.setImageDrawable(null); bitmap.recycle() }
        held.clear()
    }

    // ------------------------------------------------------------------------------------------------- the choices

    private fun drawOptions(c: Choosing) {
        fun words(o: Hudhud.Ask): String? = c.card.optionLabels[o] ?: HudhudBook.chipLabel(host, o)
        options.visibility = View.VISIBLE
        val open = c.opened
        if (open == null) {
            options.addView(head(options, c.card.label ?: host.getString(R.string.hudhud_card_pick),
                HudhudCardLook.hint(c.card.lines, host.getString(R.string.hudhud_card_pick_hint))))
        } else {
            opened.visibility = View.VISIBLE
            val row = option(opened, open, words(open).orEmpty())
            row.setPaddingRelative(0, 0, 0, px(4))
            row.findViewById<ImageView>(R.id.ivHudOptionArrow).apply { setImageResource(R.drawable.ic_chevron_down); rotation = 180f }
            says(row, R.string.hudhud_card_close)
            row.setOnClickListener { on.fold() }
            opened.addView(row)
            opened.addView(View(host).apply { setBackgroundColor(ContextCompat.getColor(host, R.color.page_line)) },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, px(1)).apply { bottomMargin = px(8) })
        }
        for (o in HudhudCardLook.rest(c.card.options, open)) {
            val label = words(o) ?: continue
            val row = option(options, o, label)
            row.background = ContextCompat.getDrawable(host, R.drawable.bg_hudhud_option)
            row.clipToOutline = true
            if (open != null) {
                row.minimumHeight = px(48)
                row.findViewById<TextView>(R.id.tvHudOption).setTextColor(ContextCompat.getColor(host, R.color.ink_soft))
                row.findViewById<View>(R.id.hudOptionTile).alpha = QUIET
            }
            row.setOnClickListener { on.pick(label, o) }
            under(options, row)
        }
        if (open != null) return
        val none = host.getString(R.string.hudhud_card_none)
        under(options, TextView(host).apply {
            text = none
            textSize = 15f
            gravity = Gravity.CENTER
            minHeight = px(48)
            setTextColor(ContextCompat.getColor(host, R.color.text_muted))
            setBackgroundResource(TypedValue().also { host.theme.resolveAttribute(android.R.attr.selectableItemBackground, it, true) }.resourceId)
            isFocusable = true
            setOnClickListener { on.none(none) }
        })
    }

    private fun option(to: ViewGroup, ask: Hudhud.Ask, words: String): View {
        val row = inflater.inflate(R.layout.item_hudhud_option, to, false)
        row.findViewById<TextView>(R.id.tvHudOption).text = words
        row.findViewById<ImageView>(R.id.ivHudOption).setImageResource(when (HudhudCardLook.glyph(ask)) {
            HudhudCardLook.Glyph.GET -> R.drawable.ic_hudhud_opt_get
            HudhudCardLook.Glyph.TIME -> R.drawable.ic_hudhud_opt_time
            HudhudCardLook.Glyph.GOODS -> R.drawable.ic_hudhud_opt_goods
            HudhudCardLook.Glyph.ASK -> R.drawable.ic_hudhud_opt_ask
        })
        return row
    }

    // ------------------------------------------------------------------------------------------------- the pictures

    private fun say(key: String): String = host.getString(WordIds.string(key))

    private fun drawPerson(a: HudhudBook.Answer, p: BookRecords.Picture, hidden: Boolean) {
        val box = inflater.inflate(R.layout.item_hudhud_person, pictures, false)
        val name = p.who?.takeIf { it.isNotBlank() }?.let(Format::isolate) ?: a.label ?: host.getString(R.string.party_photo)
        box.findViewById<TextView>(R.id.tvHudPersonName).text = name
        val lines = listOfNotNull(a.label.takeUnless { HudhudCardLook.sameName(it, name) }) + a.lines
        fun shy(text: String) = if (hidden) HudhudCardLook.hide(text) else text
        put(box.findViewById(R.id.tvHudPersonLines), lines.joinToString("\n", transform = ::shy))
        put(box.findViewById(R.id.tvHudPersonFigure), a.figure?.let { if (hidden && a.money) HudhudCardLook.MASK else shy(it) })
        paint(box.findViewById(R.id.tvHudPersonFigure), a.owed, hidden)
        val note = box.findViewById<TextView>(R.id.tvHudPersonNote)
        val enlarge = box.findViewById<View>(R.id.btnHudEnlarge)
        val frame = box.findViewById<View>(R.id.hudPersonFrame)
        frame.clipToOutline = true
        val title = HudhudCardLook.large(p, this::say)
        for (v in listOf(enlarge, frame)) v.setOnClickListener { large(p, title) }
        frame.contentDescription = host.getString(R.string.view_photo)
        val none = box.findViewById<ImageView>(R.id.ivHudPersonNone)
        if (hidden) hide(none, note)
        else read(p.path, px(112), box.findViewById(R.id.ivHudPerson), none) {
            note.setText(R.string.photo_missing)
            note.visibility = View.VISIBLE
            enlarge.visibility = View.GONE
            frame.setOnClickListener(null)
            frame.isClickable = false
            frame.contentDescription = null
        }
        val khata = box.findViewById<TextView>(R.id.btnHudPersonKhata)
        a.openLabel?.let { khata.setText(it) }
        if (a.openParty == null && p.whoId == null) khata.visibility = View.GONE
        khata.setOnClickListener { on.khata(a, p.whoId) }
        val config = host.resources.configuration
        if (config.fontScale >= TextFit.STACK_SCALE || config.screenWidthDp < NARROW_DP) {
            stack(box.findViewById(R.id.hudPersonLine))
            stack(box.findViewById(R.id.hudPersonButtons))
        }
        TextFit.relax(box)
        pictures.addView(box)
    }

    private fun drawRows(a: HudhudBook.Answer, hidden: Boolean) {
        pictures.addView(head(pictures, a.label, host.getString(R.string.hudhud_card_newest)))
        more(a.pictures, 0, hidden)
    }

    /** The next pictures from [from] on, and "More" while there are others: a book of hundreds is never read whole for one card. */
    private fun more(all: List<BookRecords.Picture>, from: Int, hidden: Boolean) {
        for (p in all.drop(from).take(HudhudCardLook.AT_ONCE)) picture(p, all, hidden)
        val next = from + HudhudCardLook.AT_ONCE
        if (next >= all.size) return
        under(pictures, TextView(host).apply {
            setText(R.string.more_options)
            textSize = 15f
            gravity = Gravity.CENTER
            minHeight = px(48)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(ContextCompat.getColor(host, R.color.brand_green_text))
            isFocusable = true
            setOnClickListener { pictures.removeView(this); more(all, next, hidden) }
        })
    }

    private fun picture(p: BookRecords.Picture, all: List<BookRecords.Picture>, hidden: Boolean) {
        val row = inflater.inflate(R.layout.item_hudhud_picture, pictures, false)
        row.clipToOutline = true
        put(row.findViewById(R.id.tvHudPictureTitle), HudhudCardLook.title(p, this::say))
        put(row.findViewById(R.id.tvHudPictureSub), HudhudCardLook.sub(p, all))
        put(row.findViewById(R.id.tvHudPictureAmount), p.amount?.let { if (hidden) HudhudCardLook.MASK else HudhudBook.money(it) })
        paint(row.findViewById(R.id.tvHudPictureAmount), p.owed, hidden)
        row.findViewById<View>(R.id.hudPictureFrame).clipToOutline = true
        val title = HudhudCardLook.large(p, this::say)
        row.setOnClickListener { large(p, title) }
        says(row, R.string.view_photo)
        val none = row.findViewById<ImageView>(R.id.ivHudPictureNone)
        val note = row.findViewById<TextView>(R.id.tvHudPictureNote)
        if (hidden) hide(none, note)
        else read(p.path, px(60), row.findViewById(R.id.ivHudPicture), none) {
            note.setText(R.string.photo_missing)
            note.visibility = View.VISIBLE
            row.setOnClickListener(null)
            row.isClickable = false
            row.findViewById<View>(R.id.ivHudPictureArrow).visibility = View.GONE
        }
        TextFit.relax(row)
        under(pictures, row)
    }

    /** With Home's balance hidden no picture is read: the closed eye, and why. A tap is the owner's own asking, and shows that one. */
    private fun hide(glyph: ImageView, note: TextView) {
        glyph.setImageResource(R.drawable.ic_eye_closed)
        note.setText(R.string.hudhud_card_hidden)
        note.visibility = View.VISIBLE
    }

    private fun read(path: String, edge: Int, into: ImageView, none: View, missing: () -> Unit) {
        reads += host.lifecycleScope.launch {
            val bitmap = withContext(Dispatchers.IO) { BillPhoto.small(path, edge) }
            if (bitmap == null) { missing(); return@launch }
            into.setImageBitmap(bitmap)
            none.visibility = View.GONE
            held += into to bitmap
        }
    }

    private fun large(p: BookRecords.Picture, title: String) {
        (host as? AppCompatActivity)?.let { KeptPhoto.show(it, p.path, title) }
    }

    // ------------------------------------------------------------------------------------------------- small things

    private fun head(to: ViewGroup, words: String?, hint: String): View = inflater.inflate(R.layout.item_hudhud_head, to, false).also {
        val title = it.findViewById<TextView>(R.id.tvHudHead)
        put(title, words)
        ViewCompat.setAccessibilityHeading(title, true)
        put(it.findViewById(R.id.tvHudHeadHint), hint)
    }

    /** What a tap does, for a screen reader: the row's own words are read by themselves. */
    private fun says(row: View, action: Int) =
        ViewCompat.replaceAccessibilityAction(row, AccessibilityActionCompat.ACTION_CLICK, host.getString(action), null)

    /** Money owed in the khata's own two colours; a hidden figure keeps the card's, so its colour says nothing either. */
    private fun paint(figure: TextView, owed: Boolean?, hidden: Boolean) {
        if (owed == null || hidden) return
        figure.setTextColor(ContextCompat.getColor(host, if (owed) R.color.bal_owed_to_me else R.color.bal_i_owe))
    }

    private fun put(to: TextView, words: String?) {
        to.visibility = if (words.isNullOrBlank()) View.GONE else View.VISIBLE
        to.text = words
    }

    private fun under(to: LinearLayout, v: View) =
        to.addView(v, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = px(8) })

    /** What stands side by side goes one under the other, each from the reading start. */
    private fun stack(line: LinearLayout) {
        line.orientation = LinearLayout.VERTICAL
        line.gravity = Gravity.START
        for (i in 0 until line.childCount) {
            val child = line.getChildAt(i)
            child.layoutParams = (child.layoutParams as LinearLayout.LayoutParams).apply {
                if (weight > 0f) { width = ViewGroup.LayoutParams.MATCH_PARENT; height = ViewGroup.LayoutParams.WRAP_CONTENT; weight = 0f }
                marginStart = 0
                if (i > 0) topMargin = px(8)
            }
        }
    }

    private companion object {
        /** The tile of a choice not taken. */
        const val QUIET = 0.75f
        /** Under this width a face and the words beside it have too little each. */
        const val NARROW_DP = 340
    }
}
