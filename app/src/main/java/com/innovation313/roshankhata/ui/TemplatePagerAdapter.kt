package com.innovation313.roshankhata.ui

import android.graphics.Bitmap
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageView
import androidx.recyclerview.widget.RecyclerView
import com.innovation313.roshankhata.R

/**
 * One slide per invoice template, swiped through rather than picked from a
 * vertical list — each slide is that template's own live-rendered preview,
 * so choosing a design and seeing what it looks like are the same motion.
 *
 * Every slide exists from the start (22 Dec 2026): the pager used to be empty
 * until all ten pictures were drawn, so nothing could be chosen or read from
 * it before that. A slide with no picture yet is blank; one that is not beside
 * the page showing has its small picture, stretched, until its own is drawn.
 *
 * Bitmaps are supplied already rendered (see
 * InvoiceEditorActivity.renderAllPreviews) — this adapter only displays
 * them; it does not know how a template is drawn or what invoice they
 * belong to.
 */
class TemplatePagerAdapter(private val count: Int) : RecyclerView.Adapter<TemplatePagerAdapter.SlideHolder>() {

    private val pages = arrayOfNulls<Bitmap>(count)
    private val smalls = arrayOfNulls<Bitmap>(count)

    /** Each design's name, what TalkBack reads for its page. Set before the pager is given this adapter. */
    var names: List<String> = emptyList()

    /** One slide's full picture, or null to let it go. */
    fun setPage(index: Int, picture: Bitmap?) {
        if (pages[index] === picture) return
        pages[index] = picture
        notifyItemChanged(index)
    }

    /** One slide's small picture, shown while it has no full one. */
    fun setSmall(index: Int, picture: Bitmap?) {
        smalls[index] = picture
        if (pages[index] == null) notifyItemChanged(index)
    }

    class SlideHolder(view: android.view.View) : RecyclerView.ViewHolder(view) {
        val image: ImageView = view.findViewById(R.id.ivTemplateSlide)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SlideHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_template_slide, parent, false)
        return SlideHolder(view)
    }

    override fun onBindViewHolder(holder: SlideHolder, position: Int) {
        holder.image.setImageBitmap(pages[position] ?: smalls[position])
        holder.image.contentDescription = names.getOrNull(position)
    }

    override fun getItemCount(): Int = count
}
