package com.innovation313.roshankhata.ui

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.innovation313.roshankhata.R
import java.io.File

/**
 * Hands a finished PDF to the owner the way a document should be handed over:
 * SHOW it first, share second. Every PDF the app makes used to jump straight
 * to the system share sheet, so the owner never saw the document before it
 * left their hands — they were choosing where to send a page they had not
 * read. This puts a small step in front: a viewer opens on the PDF, and
 * sharing is one deliberate tap after that, not the only option.
 *
 * Read-only by nature: this neither creates nor changes any record. It is
 * given a file that already exists and only opens or forwards it, so nothing
 * here can touch the ledger.
 *
 * The file lives in a cache folder already exposed through the app's
 * FileProvider (statements/, invoices/, …), so both the viewer and the share
 * sheet can read it by content:// URI without any storage permission.
 */
object PdfShare {

    /**
     * Show [file] to the owner. A dialog offers to OPEN it in whatever PDF
     * viewer the phone has, or to SHARE it (WhatsApp, email, Drive, …). Open is
     * the primary action, so the natural path is see-then-send.
     *
     * @param titleRes the dialog title (e.g. "Report ready").
     */
    fun present(
        context: Context,
        file: File,
        titleRes: Int = R.string.pdf_ready_title,
        /**
         * What the sheet is missing that the owner can add (PdfExport.gapsOf), said under the
         * dialog's words; with it, [fixLabel] takes Close's place and runs [fix] (back and a tap
         * outside still close). Null keeps the dialog as it always was.
         */
        note: String? = null,
        fixLabel: Int = 0,
        fix: (() -> Unit)? = null,
        /** Called when the owner taps Share and the chooser opens (the send log: "shared", never "delivered"). */
        onShared: (() -> Unit)? = null,
        /**
         * The customer this paper is for and what it is, for the send log: kept both when Share is tapped here and when it is
         * tapped on the preview that Open shows (5 Dec 2026: that Share button was not logged). 0 / null: not a customer's paper.
         */
        sentParty: Long = 0L,
        sentKind: com.innovation313.roshankhata.data.SentKind? = null
    ) {
        val uri = FileProvider.getUriForFile(
            context, "${context.packageName}.fileprovider", file
        )

        val body = context.getString(R.string.pdf_ready_body)
        // The seal this paper was just printed with, kept for the moment the owner opens it.
        val seal = com.innovation313.roshankhata.data.SealMark.take()
        val builder = MaterialAlertDialogBuilder(context)
            .setTitle(titleRes)
            .setMessage(if (note != null) body + "\n\n" + note else body)
            // Primary: open the document so it can be read before anything else.
            .setPositiveButton(R.string.pdf_open) { _, _ ->
                // Inside the app since 10 Nov 2026 (the owner: another app's own share button made Open and Share
                // look alike); the phone's PDF app is one tap away there.
                com.innovation313.roshankhata.PdfPreviewActivity.open(
                    context, file, seal = seal, sentParty = sentParty, sentKind = sentKind
                )
            }
            // Secondary: send it on, once they have chosen to.
            .setNeutralButton(R.string.share) { _, _ ->
                share(context, uri, file.name)
                runCatching { onShared?.invoke() }
                if (sentParty > 0L && sentKind != null) com.innovation313.roshankhata.data.SendLog.record(context, sentParty, sentKind)
            }
        if (note != null && fix != null && fixLabel != 0) builder.setNegativeButton(fixLabel) { _, _ -> fix() }
        else builder.setNegativeButton(R.string.close, null)
        builder.show()
    }

    /**
     * A customer statement's [present]: when the Business Profile lacks what the sheet would print
     * (the way to pay, the shop's phone or address — PdfExport.gapsOf), the dialog says so and
     * "Add details" opens the profile at the first missing part (2 Nov 2026, the owner's review).
     */
    fun presentStatement(
        context: Context,
        file: File,
        isCustomer: Boolean,
        closingBalance: Double,
        titleRes: Int = R.string.statement_ready_title,
        /**
         * Makes the statement again, called after the owner saved what it lacked (8 Nov 2026: the owner had to find
         * the statement and make it again by hand); the new one shows its own ready dialog, without those gaps.
         */
        remake: (() -> Unit)? = null,
        onShared: (() -> Unit)? = null,
        /** The customer whose statement this is: the send log marks it when Share is tapped (here or on the preview). */
        sentParty: Long = 0L
    ) {
        val gaps = com.innovation313.roshankhata.data.PdfExport.gapsOf(context, isCustomer, closingBalance)
        val activity = context as? android.app.Activity
        present(context, file, titleRes, gaps?.note, R.string.pdf_stmt_gap_fix, fix = {
            if (gaps != null && activity != null && remake != null) {
                // A small form with only the missing boxes, then the statement again.
                StatementDetails.show(activity, gaps, remake)
            } else {
                val focus = if (gaps?.payMissing == true) com.innovation313.roshankhata.BusinessSettingsActivity.FOCUS_PAYMENT
                else com.innovation313.roshankhata.BusinessSettingsActivity.FOCUS_PHONE
                context.startActivity(
                    Intent(context, com.innovation313.roshankhata.BusinessSettingsActivity::class.java)
                        .putExtra(com.innovation313.roshankhata.BusinessSettingsActivity.EXTRA_FOCUS, focus)
                )
            }
        }, onShared = onShared, sentParty = sentParty, sentKind = com.innovation313.roshankhata.data.SentKind.STATEMENT.takeIf { sentParty > 0L })
    }

    /**
     * Straight to the share sheet, no preview dialog.
     *
     * For the one place where preview-first is already satisfied: the ledger
     * report SCREEN, where the owner is looking at the exact rows the PDF
     * will hold before they tap Share. Putting the present() dialog after
     * that would be asking them to confirm what is already on their screen.
     * Everything built sight-unseen keeps going through [present].
     */
    fun shareDirect(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(
            context, "${context.packageName}.fileprovider", file
        )
        share(context, uri, file.name)
    }

    /**
     * Open [file] straight in the phone's PDF viewer — no dialog in between.
     *
     * [present] already offers Open, but it offers Share alongside it, and a
     * screen that has its own Share button would then show Share twice and
     * make the owner choose a path to a path. A Preview BUTTON should do one
     * thing, so this is that one thing: Preview, Download and Share sit side
     * by side, each doing exactly what it says.
     *
     * If the phone has no PDF viewer the owner is told so plainly. Falling
     * back to the share sheet here would be wrong — they asked to read the
     * document, not to send it somewhere.
     */
    /**
     * Shows the PDF inside the app (10 Nov 2026): it went to another app, whose own share button made Preview
     * and Share look like one thing. That app is still one tap away there ([openElsewhere]).
     */
    fun open(
        context: Context, file: File, title: String? = null,
        /**
         * The customer this paper is for and what it is (J2, 7 Dec 2026: invoice, debit and credit note PDFs were never logged): the
         * preview's Share button marks it in the send log. 0 / null: not a customer's paper (a whole-book report), nothing logged.
         */
        sentParty: Long = 0L,
        sentKind: com.innovation313.roshankhata.data.SentKind? = null
    ) {
        com.innovation313.roshankhata.PdfPreviewActivity.open(
            context, file, title, com.innovation313.roshankhata.data.SealMark.take(), sentParty = sentParty, sentKind = sentKind
        )
    }

    /** The phone's own PDF app, for printing or zooming there. */
    fun openElsewhere(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(
            context, "${context.packageName}.fileprovider", file
        )
        val view = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        // Caught on the actual failure rather than checked with
        // resolveActivity(), for the reason spelled out in present(): under
        // Android 11 package visibility that check returns null even when a
        // viewer exists, and acting on that wrong null is what once made
        // Open behave as Share.
        try {
            context.startActivity(view)
        } catch (e: android.content.ActivityNotFoundException) {
            android.widget.Toast.makeText(
                context, R.string.pdf_no_viewer, android.widget.Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun share(context: Context, uri: android.net.Uri, name: String) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(send, context.getString(R.string.share))
        )
    }
}
