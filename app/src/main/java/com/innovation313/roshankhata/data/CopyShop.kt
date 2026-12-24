package com.innovation313.roshankhata.data

import android.content.Context
import org.json.JSONObject
import java.io.File

/**
 * What the phone keeps outside the book's file, beside a kept copy of it (24 Dec 2026, R3a-20). A restore writes the copy's
 * shop name, IBAN, terms, notes and Hudhud's words over this shop's, and going back through Daily copies put back the
 * database alone: invoices then asked for payment into the other shop's account. "<copy>.db.shop" holds them as they were
 * when the copy was made; the computer's copies carry them inside. A copy from before has none, and nothing is touched.
 */
internal object CopyShop {
    private const val SIDE = ".shop"

    fun fileOf(copy: File) = File(copy.path + SIDE)

    /** Written beside [copy]. Never throws: a copy without it is still a copy of the book. */
    fun keep(context: Context, copy: File) {
        runCatching {
            val o = JSONObject()
                .put("profile", BackupCodec.profileToJson(AndroidShopSettings(context)))
                .put("notes", NotebookStore.backupText(context) ?: JSONObject.NULL)
                .put("words", AliasPrefs.backupText(context) ?: JSONObject.NULL)
            val tmp = File(copy.path + SIDE + ".tmp")
            tmp.writeText(o.toString())
            SnapshotSwap.syncFile(tmp)
            if (!tmp.renameTo(fileOf(copy))) tmp.delete()
        }.onFailure { CrashLog.record(context, it) }
    }

    /**
     * The book is [copy]'s now. One kept before a restore ([undo]) brings everything back as it was, blanks too. A day's copy
     * brings the shop's details only when the name here is another shop's: going back a day in the same shop keeps the phone
     * number typed since. Every word of Hudhud's is asked again unless the copy brought its own.
     */
    fun putBack(context: Context, copy: File, undo: Boolean) {
        val side = runCatching { fileOf(copy).takeIf { it.isFile }?.let { JSONObject(it.readText()) } }.getOrNull()
        val profile = runCatching { side?.optJSONObject("profile")?.let { BackupCodec.profileOf(it.toString()) } }.getOrNull()
        val whole = side != null && (undo || BackupShrink.otherShop(profile?.businessName, BusinessProfile.businessName(context)))
        val words = if (whole && side?.isNull("words") == false) side.optString("words") else null
        runCatching { if (words == null || !AliasPrefs.restoreFrom(context, words)) AliasPrefs.unconfirmAll(context) }
            .onFailure { CrashLog.record(context, it) }
        if (!whole || side == null) return
        if (!side.isNull("notes")) NotebookStore.restoreFrom(context, side.optString("notes"))
        runCatching { profile?.let { BackupCodec.restoreProfile(AndroidShopSettings(context), it, exact = true) } }
            .onFailure { CrashLog.record(context, it) }
    }

    /** The side files in [dir] whose copy is gone. */
    fun sweep(dir: File) {
        dir.listFiles { f -> f.name.endsWith(".db$SIDE") && !File(f.path.removeSuffix(SIDE)).isFile }?.forEach { it.delete() }
    }
}
