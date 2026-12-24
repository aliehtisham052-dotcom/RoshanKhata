package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.string

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.util.LruCache
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.innovation313.roshankhata.data.Digits
import com.innovation313.roshankhata.ui.PdfShare
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * A PDF the app made, shown inside the app (10 Nov 2026, the owner's photo of the Khata Report): Preview handed
 * the file to another app, whose own share button made Preview and Share look like one thing. Here the pages
 * are drawn with Android's own PdfRenderer, the same file Share sends; Share is the one action at the foot, and
 * "open in another app" stays behind the more button for whoever wants to print there. A double tap or two fingers on a
 * page open it alone, to be enlarged and moved (RK-172, 23 Dec 2026).
 *
 * Only files in this app's cache come here (the screen is not exported), and the renderer is read one page at a
 * time on a background thread: it allows one open page at once.
 */
class PdfPreviewActivity : BaseActivity() {

    companion object {
        const val EXTRA_PATH = "path"
        private const val ZOOM_WIDTH = 1800
        const val EXTRA_TITLE = "title"
        const val EXTRA_SEAL_MIDDLE = "seal_middle"
        const val EXTRA_SEAL_BELOW = "seal_below"
        const val EXTRA_SEAL_TOP = "seal_top"
        const val EXTRA_SEAL_OWN = "seal_own"
        const val EXTRA_SEAL_PLACE = "seal_place"
        const val EXTRA_SENT_PARTY = "sent_party"
        const val EXTRA_SENT_KIND = "sent_kind"

        /**
         * [seal]: the seal this paper was just printed with — its words, whose stamp, and where on the last page — to
         * play it landing there (none: no stamp). All of it travels: the words alone once lost the shop's name.
         */
        fun open(
            context: Context, file: File, title: String? = null, seal: com.innovation313.roshankhata.data.SealMark.Mark? = null,
            sentParty: Long = 0L, sentKind: com.innovation313.roshankhata.data.SentKind? = null
        ) {
            context.startActivity(
                Intent(context, PdfPreviewActivity::class.java)
                    .putExtra(EXTRA_PATH, file.absolutePath)
                    .putExtra(EXTRA_TITLE, title)
                    .apply {
                        if (sentParty > 0L && sentKind != null) {
                            putExtra(EXTRA_SENT_PARTY, sentParty)
                            putExtra(EXTRA_SENT_KIND, sentKind.name)
                        }
                    }
                    .apply {
                        if (seal != null && seal.placed) {
                            putExtra(EXTRA_SEAL_MIDDLE, seal.middle)
                            putExtra(EXTRA_SEAL_BELOW, seal.below)
                            putExtra(EXTRA_SEAL_TOP, seal.top)
                            putExtra(EXTRA_SEAL_OWN, seal.own)
                            putExtra(EXTRA_SEAL_PLACE, floatArrayOf(seal.x, seal.y, seal.size, seal.aspect))
                        }
                    }
                    .apply { if (context !is android.app.Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            )
        }

        /** The seal [open] put in [intent], or null. */
        fun sealOf(intent: Intent): com.innovation313.roshankhata.data.SealMark.Mark? {
            val middle = intent.getStringExtra(EXTRA_SEAL_MIDDLE) ?: return null
            val below = intent.getStringExtra(EXTRA_SEAL_BELOW) ?: return null
            val place = intent.getFloatArrayExtra(EXTRA_SEAL_PLACE)?.takeIf { it.size == 4 } ?: return null
            return com.innovation313.roshankhata.data.SealMark.Mark(
                middle, below, 0L, intent.getBooleanExtra(EXTRA_SEAL_OWN, false),
                intent.getStringExtra(EXTRA_SEAL_TOP) ?: "ROSHAN KHATA", place[0], place[1], place[2], place[3]
            ).takeIf { it.placed }
        }
    }

    private var pfd: ParcelFileDescriptor? = null
    private val opening = Any()
    private var gone = false
    private var renderer: PdfRenderer? = null
    private val renderLock = Mutex()
    private lateinit var file: File
    private lateinit var tvPage: TextView
    private var pageCount = 0
    private lateinit var rv: RecyclerView

    /** The seal still to be pressed onto the last page once it is drawn on screen; null once played or never. */
    private var pendingSeal: com.innovation313.roshankhata.data.SealMark.Mark? = null

    /** Rendered pages, as much as an eighth of the app's memory allows. */
    private val cache = object : LruCache<Int, Bitmap>((Runtime.getRuntime().maxMemory() / 8 / 1024).toInt()) {
        override fun sizeOf(key: Int, value: Bitmap) = value.byteCount / 1024
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_pdf_preview)
        com.innovation313.roshankhata.ui.ScreenInsets.on(this)

        val path = intent.getStringExtra(EXTRA_PATH)
        if (path == null) {
            finish()
            return
        }
        findViewById<TextView>(R.id.tvPreviewTitle).text =
            intent.getStringExtra(EXTRA_TITLE)?.takeIf { it.isNotBlank() } ?: getString(R.string.pdf_preview)
        tvPage = findViewById(R.id.tvPreviewPage)

        findViewById<View>(R.id.btnPreviewBack).setOnClickListener { finish() }

        rv = findViewById(R.id.rvPages)
        val lm = LinearLayoutManager(this)
        rv.layoutManager = lm
        rv.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) = showPage(lm)
        })
        rv.addOnItemTouchListener(ZoomAsk())

        lifecycleScope.launch {
            // Only a file of this app's own cache: the path came from inside the app, but it is checked all the same —
            // on IO (3 Dec 2026, BC-631: `isFile` and the two canonical paths are disk reads; the StrictMode watch found
            // them in onCreate). A path that fails the check closes the screen as before, before anything of the file
            // is opened; Share and "open in another app" are given the file only once it passed.
            val checked = withContext(Dispatchers.IO) { ownCacheFile(path) }
            if (checked == null) {
                // Android cleared the cache while the app was away (R7b-25): said, not a screen that only shuts.
                android.widget.Toast.makeText(this@PdfPreviewActivity, R.string.pdf_gone_make_again, android.widget.Toast.LENGTH_LONG).show()
                finish()
                return@launch
            }
            file = checked
            findViewById<View>(R.id.btnPreviewShare).setOnClickListener {
                PdfShare.shareDirect(this@PdfPreviewActivity, file)
                // The send log: this paper was shared (never "delivered"); only a customer's paper carries its id.
                val party = intent.getLongExtra(EXTRA_SENT_PARTY, 0L)
                val kind = runCatching { com.innovation313.roshankhata.data.SentKind.valueOf(intent.getStringExtra(EXTRA_SENT_KIND).orEmpty()) }.getOrNull()
                if (party > 0L && kind != null) com.innovation313.roshankhata.data.SendLog.record(this@PdfPreviewActivity, party, kind)
            }
            findViewById<View>(R.id.btnPreviewMore).setOnClickListener { anchor ->
                android.widget.PopupMenu(this@PdfPreviewActivity, anchor).apply {
                    menu.add(0, 1, 0, R.string.pdf_open_other)
                    setOnMenuItemClickListener { PdfShare.openElsewhere(this@PdfPreviewActivity, file); true }
                }.show()
            }
            val opened = withContext(Dispatchers.IO) {
                runCatching {
                    val d = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                    val r = try { PdfRenderer(d) } catch (e: Throwable) { runCatching { d.close() }; throw e }
                    val pages = r.pageCount
                    // The screen left while the file was being opened found nothing to close, and both stayed open (R7b-27).
                    val kept = synchronized(opening) { if (!gone) { pfd = d; renderer = r }; !gone }
                    if (!kept) { runCatching { r.close() }; runCatching { d.close() } }
                    if (kept) pages else 0
                }.getOrNull()
            }
            if (opened == null || opened == 0) {
                // A file that cannot be read says that, not that the phone has no PDF app (22 Dec 2026).
                findViewById<TextView>(R.id.tvPreviewStatus).apply {
                    setText(R.string.invoice_pdf_failed)
                    visibility = View.VISIBLE
                }
                return@launch
            }
            pageCount = opened
            rv.adapter = PagesAdapter()
            showPage(lm)
            // The seal pressed onto the paper just made, once (not again on a rotation), on the last page where it is
            // printed: that page is brought up with the seal in the middle of the screen, and the stamp lands once the
            // page itself is drawn (onBindViewHolder calls [stampWhenShown]).
            val seal = if (savedInstanceState == null) sealOf(intent) else null
            if (seal != null) {
                pendingSeal = seal
                rv.post {
                    val last = pageCount - 1
                    val pageH = rv.width * seal.aspect
                    lm.scrollToPositionWithOffset(last, (rv.height / 2f - seal.y * pageH).toInt())
                    rv.post { stampWhenShown(last) }
                }
            }
        }
    }

    /** [path] as a file of this app's own cache, or null (not a file, or outside the cache). Disk reads: on IO. */
    @androidx.annotation.WorkerThread
    private fun ownCacheFile(path: String): File? {
        val f = File(path)
        return f.takeIf { it.isFile && it.canonicalPath.startsWith(cacheDir.canonicalPath) }
    }

    /** Plays the waiting seal once [position], the last page, shows its drawing. */
    private fun stampWhenShown(position: Int) {
        val seal = pendingSeal ?: return
        if (position != pageCount - 1 || isFinishing || isDestroyed) return
        val holder = rv.findViewHolderForAdapterPosition(position) as? PagesAdapter.VH ?: return
        if (holder.image.drawable == null) return
        pendingSeal = null
        com.innovation313.roshankhata.ui.StampMoment.play(this, seal, holder.image)
    }

    private fun showPage(lm: LinearLayoutManager) {
        if (pageCount <= 1) { tvPage.visibility = View.GONE; return }
        val at = (lm.findFirstVisibleItemPosition().coerceAtLeast(0)) + 1
        tvPage.visibility = View.VISIBLE
        tvPage.text = Digits.string(resources, R.string.pdf_stmt_page, at, pageCount)
    }

    /** A double tap or a second finger on a page: that page alone, larger. The list keeps every other touch. */
    private inner class ZoomAsk : RecyclerView.SimpleOnItemTouchListener() {
        private val taps = android.view.GestureDetector(this@PdfPreviewActivity, object : android.view.GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: android.view.MotionEvent): Boolean { ask(e); return true }
        })

        override fun onInterceptTouchEvent(rv: RecyclerView, e: android.view.MotionEvent): Boolean {
            taps.onTouchEvent(e)
            if (e.actionMasked == android.view.MotionEvent.ACTION_POINTER_DOWN) ask(e)
            return false
        }

        private fun ask(e: android.view.MotionEvent) {
            val page = rv.findChildViewUnder(e.x, e.y) ?: return
            zoomPage(rv.getChildAdapterPosition(page))
        }
    }

    private var zooming = false

    private fun zoomPage(position: Int) {
        if (position < 0 || zooming) return
        zooming = true
        lifecycleScope.launch {
            // Twice as fine as the list's own, so the small print is sharp when enlarged; not kept, one page is about 20 MB.
            val bmp = page(position, (rv.width * 2).coerceIn(1, ZOOM_WIDTH), keep = false)
            if (bmp == null || isFinishing || isDestroyed) { zooming = false; return@launch }
            val dialog = android.app.Dialog(this@PdfPreviewActivity, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
            dialog.setContentView(R.layout.dialog_photo_viewer)
            dialog.findViewById<ImageView>(R.id.ivFullPhoto).apply {
                contentDescription = Digits.string(resources, R.string.pdf_stmt_page, position + 1, pageCount)
                setImageBitmap(bmp)
            }
            dialog.findViewById<View>(R.id.btnClosePhotoViewer).setOnClickListener { dialog.dismiss() }
            // The dialog's one dismiss listener is DialogLife's.
            com.innovation313.roshankhata.ui.DialogLife.bind(this@PdfPreviewActivity, dialog, onDismiss = { zooming = false })
            dialog.show()
        }
    }

    /** One page drawn to [width] pixels, from the cache or the renderer. */
    private suspend fun page(index: Int, width: Int, keep: Boolean = true): Bitmap? {
        cache.get(index)?.let { if (it.width == width) return it }
        return withContext(Dispatchers.IO) {
            renderLock.withLock {
                val r = renderer ?: return@withLock null
                runCatching {
                    r.openPage(index).use { p ->
                        val h = (width.toFloat() * p.height / p.width).toInt().coerceAtLeast(1)
                        val bmp = Bitmap.createBitmap(width, h, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp
                    }
                }.getOrNull()?.also { if (keep) cache.put(index, it) }
            }
        }
    }

    private inner class PagesAdapter : RecyclerView.Adapter<PagesAdapter.VH>() {
        inner class VH(val image: ImageView) : RecyclerView.ViewHolder(image)

        override fun getItemCount() = pageCount

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val d = resources.displayMetrics.density
            val iv = ImageView(parent.context).apply {
                layoutParams = RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    .apply { bottomMargin = (12 * d).toInt() }
                adjustViewBounds = true
                scaleType = ImageView.ScaleType.FIT_CENTER
                setBackgroundColor(Color.WHITE)
                elevation = 2 * d
            }
            return VH(iv)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val width = (holder.image.parent as? View)?.let { it.width - it.paddingStart - it.paddingEnd }
                ?.takeIf { it > 0 } ?: resources.displayMetrics.widthPixels
            holder.image.tag = position
            holder.image.contentDescription = Digits.string(resources, R.string.pdf_stmt_page, position + 1, pageCount)
            val ready = cache.get(position)?.takeIf { it.width == width }
            if (ready != null) {
                holder.image.setImageBitmap(ready)
                if (pendingSeal != null) holder.image.post { stampWhenShown(position) }
                return
            }
            // A sheet of A4's shape while the page is drawn, so the list does not jump.
            holder.image.setImageDrawable(null)
            // (the paper's own shape when the seal said it: the page the seal lands on stands where it will be drawn).
            holder.image.minimumHeight = (width * (pendingSeal?.aspect ?: 1.414f)).toInt()
            lifecycleScope.launch {
                val bmp = page(position, width)
                if (holder.image.tag == position && bmp != null) {
                    holder.image.minimumHeight = 0
                    holder.image.setImageBitmap(bmp)
                    if (pendingSeal != null) holder.image.post { stampWhenShown(position) }
                } else if (holder.image.tag == position && !gone) {
                    // A page there was no memory for (R7b-26): words on it, never a blank sheet that reads as an empty page.
                    holder.image.setImageDrawable(PageWords(getString(R.string.pdf_page_not_shown), resources.displayMetrics.scaledDensity))
                    holder.image.contentDescription = getString(R.string.pdf_page_not_shown)
                }
            }
        }
    }

    /** [words] in the middle of an empty sheet. */
    private class PageWords(private val words: String, scale: Float) : android.graphics.drawable.Drawable() {
        private val ink = android.text.TextPaint(android.text.TextPaint.ANTI_ALIAS_FLAG).apply { color = 0xFF5F5E5A.toInt(); textSize = 16f * scale }
        override fun draw(canvas: android.graphics.Canvas) {
            val w = (bounds.width() * 0.8f).toInt().coerceAtLeast(1)
            val l = android.text.StaticLayout.Builder.obtain(words, 0, words.length, ink, w).setAlignment(android.text.Layout.Alignment.ALIGN_CENTER).build()
            canvas.save()
            canvas.translate(bounds.left + (bounds.width() - w) / 2f, bounds.top + (bounds.height() - l.height) / 2f)
            l.draw(canvas)
            canvas.restore()
        }
        override fun setAlpha(alpha: Int) { ink.alpha = alpha }
        override fun setColorFilter(filter: android.graphics.ColorFilter?) { ink.colorFilter = filter }
        @Deprecated("Deprecated in Java") override fun getOpacity(): Int = android.graphics.PixelFormat.TRANSLUCENT
    }

    override fun onDestroy() {
        super.onDestroy()
        // The renderer and its file closed on the same lock the pages use, so a page being drawn finishes first.
        val (r, d) = synchronized(opening) {
            gone = true
            (renderer to pfd).also { renderer = null; pfd = null }
        }
        com.innovation313.roshankhata.data.AppScope.launch {
            renderLock.withLock {
                runCatching { r?.close() }
                runCatching { d?.close() }
            }
        }
        cache.evictAll()
    }
}
