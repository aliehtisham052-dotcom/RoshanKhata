package com.innovation313.roshankhata.ui

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.widget.Toast
import androidx.lifecycle.LifecycleCoroutineScope
import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.data.EscPos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * A receipt made of text — a counter ticket, the day report — drawn as a
 * picture the roll's width and sent to the paired Bluetooth ESC/POS printer
 * the way the entry receipt is (ReceiptPrinter). The printer choice is the
 * entry screen's: the paired devices, the last one used ticked. (POS Phase 8.)
 *
 * The printer's own settings live on this phone (21 Oct 2026, the counter's
 * settings): an 80 mm roll (576 dots) instead of 58 mm (384), the shop's logo
 * at the top — dithered, so a coloured logo prints as dots — and the cash
 * drawer wired to the printer opened before a cash sale's ticket.
 */
object TextReceipt {

    data class Settings(
        val wide: Boolean = false, val logo: Boolean = false, val drawer: Boolean = false,
        /** The drawer on the socket's other line, and a longer push: the computer's two settings (BC-3264, EscPos.pulse). */
        val otherPin: Boolean = false, val longPulse: Boolean = false
    ) {
        val width: Int get() = if (wide) EscPos.WIDTH_80MM else EscPos.WIDTH_58MM
    }

    private fun prefs(context: Context) = (context.applicationContext ?: context).getSharedPreferences("printer", Activity.MODE_PRIVATE)

    fun settings(context: Context): Settings = prefs(context).let {
        Settings(it.getBoolean(KEY_WIDE, false), it.getBoolean(KEY_LOGO, false), it.getBoolean(KEY_DRAWER, false), it.getBoolean(KEY_PIN, false), it.getBoolean(KEY_PULSE, false))
    }

    fun setSettings(context: Context, s: Settings) {
        prefs(context).edit().putBoolean(KEY_WIDE, s.wide).putBoolean(KEY_LOGO, s.logo).putBoolean(KEY_DRAWER, s.drawer)
            .putBoolean(KEY_PIN, s.otherPin).putBoolean(KEY_PULSE, s.longPulse).apply()
    }

    private const val KEY_WIDE = "width_80mm"
    private const val KEY_LOGO = "logo"
    private const val KEY_DRAWER = "drawer"
    private const val KEY_PIN = "drawer_other_pin"
    private const val KEY_PULSE = "drawer_long_pulse"

    /** The logo's box at the top of the roll: at most this tall, and 60% of the roll across. */
    private const val LOGO_HEIGHT = 120

    fun picture(raw: String, widthPx: Int = EscPos.WIDTH_58MM, logo: Bitmap? = null): Bitmap {
        // The language's own digits when the owner chose them for printed sheets (21 Oct 2026).
        val text = com.innovation313.roshankhata.data.Digits.forPrint(raw)
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK; textSize = if (widthPx > EscPos.WIDTH_58MM) 26f else 22f; typeface = Typeface.MONOSPACE
        }
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, widthPx - 16)
            // One direction for the whole slip (8 Nov 2026, L113): each line took its own first letter's, so an
            // Urdu receipt had a Latin item name at the left and its Urdu total at the right, ragged both ways.
            .setTextDirection(
                if (android.text.TextUtils.getLayoutDirectionFromLocale(java.util.Locale.getDefault()) == android.view.View.LAYOUT_DIRECTION_RTL)
                    android.text.TextDirectionHeuristics.RTL else android.text.TextDirectionHeuristics.LTR
            )
            .setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(0f, 1.1f).build()
        val mark = logo?.let { printable(it, (widthPx * 0.6).toInt(), LOGO_HEIGHT) }
        val top = mark?.let { it.height + 12 } ?: 0
        val bmp = Bitmap.createBitmap(widthPx, layout.height + 32 + top, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)
        mark?.let { canvas.drawBitmap(it, ((widthPx - it.width) / 2).toFloat(), 12f, null); it.recycle() }
        canvas.translate(8f, 16f + top)
        layout.draw(canvas)
        return bmp
    }

    /** The logo scaled into [maxW] x [maxH] (never enlarged), then dithered to black and white dots. */
    private fun printable(logo: Bitmap, maxW: Int, maxH: Int): Bitmap {
        val scale = minOf(1f, maxW.toFloat() / logo.width, maxH.toFloat() / logo.height)
        val w = (logo.width * scale).toInt().coerceAtLeast(1)
        val h = (logo.height * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(logo, w, h, true)
        val px = IntArray(w * h)
        scaled.getPixels(px, 0, w, 0, 0, w, h)
        if (scaled !== logo) scaled.recycle()
        return Bitmap.createBitmap(EscPos.dither(px, w, h), w, h, Bitmap.Config.ARGB_8888)
    }

    /**
     * The paired printers to choose from, then the text sent as a picture —
     * with the drawer's pulse first when the sale took [cash] and the drawer
     * setting is on. [direct] (a counter ticket, 23 Oct 2026, the review):
     * straight to the printer used last while it is still paired, without the
     * list; the list comes up when it is gone. [choosePrinter] changes it.
     */
    fun print(activity: Activity, scope: LifecycleCoroutineScope, text: String, cash: Boolean = false, direct: Boolean = false) =
        printOrChoose(activity, scope, text, cash, direct)

    /**
     * Opens the cash drawer through the printer used last, with no receipt (8 Nov 2026, L112: the drawer
     * opened only when the receipt was printed, so a cash sale saved without Print left it shut — Windows
     * opens it either way). Silent: it asks for nothing, and says nothing when there is no printer, no
     * Bluetooth permission or the drawer switch is off.
     */
    fun kickDrawer(activity: Activity, scope: LifecycleCoroutineScope) {
        val settings = settings(activity)
        if (!settings.drawer) return
        if (!PermissionAsk.granted(activity, android.Manifest.permission.BLUETOOTH_CONNECT)) return
        val adapter = ReceiptPrinter.adapter(activity) ?: return
        if (!adapter.isEnabled) return
        val address = prefs(activity).getString("address", null) ?: return
        val device = ReceiptPrinter.paired(activity).firstOrNull { it.address == address } ?: return
        scope.launch(Dispatchers.IO) { try { ReceiptPrinter.send(device, EscPos.pulse(settings.otherPin, settings.longPulse)) } catch (e: Exception) { } }
    }

    /** The tickets being sent now, by their words. */
    private val onTheWay: MutableSet<String> = java.util.Collections.synchronizedSet(HashSet())

    /** The paired printers to choose from, the choice kept for the next receipt; nothing is printed (the counter's settings). */
    fun choosePrinter(activity: Activity, scope: LifecycleCoroutineScope) = printOrChoose(activity, scope, null, false, false)

    private fun printOrChoose(activity: Activity, scope: LifecycleCoroutineScope, text: String?, cash: Boolean, direct: Boolean) {
        // Android 12 and later ask the owner before any paired printer may be listed (21 Oct 2026:
        // the counter and the cashbook went straight to the list, and the app closed on a
        // SecurityException; only an entry's receipt asked). Asked here once, then the print goes on.
        if (!PermissionAsk.granted(activity, android.Manifest.permission.BLUETOOTH_CONNECT)) {
            val host = activity as? androidx.activity.ComponentActivity
            if (host == null) { Toast.makeText(activity, R.string.print_permission, Toast.LENGTH_LONG).show(); return }
            PermissionAsk.ask(host, android.Manifest.permission.BLUETOOTH_CONNECT) { granted ->
                if (granted) printOrChoose(activity, scope, text, cash, direct)
                else Toast.makeText(activity, R.string.print_permission, Toast.LENGTH_LONG).show()
            }
            return
        }
        val adapter = ReceiptPrinter.adapter(activity)
        if (adapter == null) { Toast.makeText(activity, R.string.print_no_bluetooth, Toast.LENGTH_LONG).show(); return }
        if (!adapter.isEnabled) { Toast.makeText(activity, R.string.print_bluetooth_off, Toast.LENGTH_LONG).show(); return }
        val devices = ReceiptPrinter.paired(activity)
        if (devices.isEmpty()) {
            com.google.android.material.dialog.MaterialAlertDialogBuilder(activity).setMessage(R.string.print_no_printer).setPositiveButton(R.string.ok, null).show()
            return
        }
        val prefs = prefs(activity)
        val settings = settings(activity)
        val last = devices.indexOfFirst { it.address == prefs.getString("address", null) }
        val send = send@{ which: Int ->
            prefs.edit().putString("address", devices[which].address).apply()
            val words = text ?: return@send
            Toast.makeText(activity, R.string.print_sending, Toast.LENGTH_SHORT).show()
            // The same ticket still on its way: a second tap prints no second one (BC-3263).
            if (!onTheWay.add(words)) return@send
            val appContext = activity.applicationContext
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    // The logo's read and the picture too (R7b-08): what they threw closed the app.
                    var logo: Bitmap? = null
                    var bmp: Bitmap? = null
                    try {
                        logo = if (settings.logo) com.innovation313.roshankhata.data.BusinessProfile.loadLogo(appContext) else null
                        val slip = picture(words, settings.width, logo).also { bmp = it }
                        val paper = ReceiptPrinter.bytes(slip, settings.width)
                        ReceiptPrinter.send(devices[which], if (cash && settings.drawer) EscPos.pulse(settings.otherPin, settings.longPulse) + paper else paper)
                        true
                    } catch (e: Exception) { false } finally { bmp?.recycle(); logo?.recycle() }
                }
                Toast.makeText(activity, if (ok) R.string.print_done else R.string.print_failed, Toast.LENGTH_LONG).show()
                // Also when the screen went first and nothing of the job ran.
            }.invokeOnCompletion { onTheWay.remove(words) }
            Unit
        }
        if (direct && last >= 0) { send(last); return }
        val choices = devices.map { ChoiceSheet.Option(ReceiptPrinter.label(it), icon = R.drawable.ic_print, iconTint = R.color.tile_calc_fg, tile = R.color.tile_calc_bg) }
        ChoiceSheet.show(activity, activity.getString(R.string.print_choose), choices, last) { which -> send(which) }
    }
}
