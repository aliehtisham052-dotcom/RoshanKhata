package com.innovation313.roshankhata.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Animatable
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.data.AppScope
import com.innovation313.roshankhata.data.BusinessProfile
import com.innovation313.roshankhata.data.HudhudMoments
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * "Aslam ka hisaab saaf ✓" (2 Oct) — the moment a customer's balance comes
 * down to zero from what he owed, by a payment.
 *
 * Who sees it: the SHOP. The customer is reached only through the card the
 * owner may choose to send (WhatsApp or any app), which carries no amount.
 * Celebrations wear thin, so the full dialog is shown the first five times;
 * after that a quiet bar with the same card button. With phone animations
 * off, the tick is shown finished.
 */
object SettledCelebration {

    private const val FULL_TIMES = 5

    /** [nought]: the balance is exactly nothing now, not paid past it; Hudhud is glad beside the tick (HudhudMoments.cleared). */
    fun show(activity: Activity, partyName: String, nought: Boolean = false) {
        val title = activity.getString(R.string.settled_title, Format.isolate(partyName))
        Motion.confirm(activity.findViewById(android.R.id.content))

        if (!Motion.firstTimes(activity, "settled", FULL_TIMES)) {
            Snackbar.make(activity.findViewById(android.R.id.content), title, 6000)
                .setAction(R.string.settled_send_card) { shareCard(activity, partyName) }
                .show()
            return
        }

        val view = LayoutInflater.from(activity).inflate(R.layout.view_settled, null)
        fill(activity, view, partyName)
        val iv = view.findViewById<ImageView>(R.id.ivSettledCheck)
        if (Motion.enabled(activity)) {
            iv.setImageResource(R.drawable.avd_settled_check)
            (iv.drawable as? Animatable)?.start()
        }
        MaterialAlertDialogBuilder(activity)
            .setView(view)
            .setNegativeButton(R.string.ok, null)
            .setPositiveButton(R.string.settled_send_card) { _, _ -> shareCard(activity, partyName) }
            .show()
        if (nought) {
            // At the end of the tick's own line, where nothing is written; the card that is sent has no bird.
            val side = (HudhudGuest.SMALL_DP * activity.resources.displayMetrics.density).toInt()
            HudhudGuest.stand(
                activity, view.findViewById(R.id.settledTop), HudhudMoments.Place.CLEARED,
                FrameLayout.LayoutParams(side, side, Gravity.END or Gravity.CENTER_VERTICAL)
            )
        }
    }

    private fun fill(context: Context, view: View, partyName: String) {
        view.findViewById<TextView>(R.id.tvSettledTitle).text = context.getString(R.string.settled_title, Format.isolate(partyName))
        view.findViewById<TextView>(R.id.tvSettledSub).text =
            context.getString(R.string.settled_sub, Format.dateOnly(System.currentTimeMillis()))
        val shop = BusinessProfile.businessName(context)?.takeIf { it.isNotBlank() }
        view.findViewById<TextView>(R.id.tvSettledShop).apply {
            text = shop.orEmpty()
            visibility = if (shop == null) View.GONE else View.VISIBLE
        }
    }

    /**
     * The card as a light-theme PNG, whatever the phone's theme, offered to the share sheet. The card is laid out and
     * drawn here, on the main thread (a View can be drawn nowhere else); its PNG is compressed and written off it
     * (2 Dec 2026, the ANR audit's L4), and the chooser opens when the file is whole, if the screen is still there.
     */
    private fun shareCard(activity: Activity, partyName: String) {
        val (bitmap, file) = try {
            val light = activity.createConfigurationContext(
                Configuration(activity.resources.configuration).apply {
                    uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or Configuration.UI_MODE_NIGHT_NO
                }
            )
            val themed = android.view.ContextThemeWrapper(light, R.style.Theme_RoshanKhata)
            val card = LayoutInflater.from(themed).inflate(R.layout.view_settled, null)
            fill(themed, card, partyName)
            val width = (360 * light.resources.displayMetrics.density).toInt()
            card.measure(
                View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            )
            card.layout(0, 0, card.measuredWidth, card.measuredHeight)
            val drawn = Bitmap.createBitmap(card.measuredWidth, card.measuredHeight, Bitmap.Config.ARGB_8888)
            card.draw(Canvas(drawn))
            drawn to File(File(activity.cacheDir, "receipts"), "settled_card.png")
        } catch (e: Exception) {
            Toast.makeText(activity, R.string.share_failed, Toast.LENGTH_SHORT).show()
            return
        }
        val scope = (activity as? LifecycleOwner)?.lifecycleScope ?: AppScope
        scope.launch {
            val written = withContext(Dispatchers.IO) { ImageFiles.writePng(bitmap, file) }
            if (activity.isFinishing || activity.isDestroyed) return@launch
            try {
                if (!written) throw IOException("not written")
                val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.fileprovider", file)
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                activity.startActivity(Intent.createChooser(share, activity.getString(R.string.share)))
            } catch (e: Exception) {
                Toast.makeText(activity, R.string.share_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }
}
