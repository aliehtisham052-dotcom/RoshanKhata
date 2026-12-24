package com.innovation313.roshankhata

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The ANR images round of 2 Dec 2026 (BC-615..BC-619). A SOURCE check, as AnrLows2OffMainTest (a Robolectric main
 * looper is the test thread, so "which thread ran it" cannot tell a hop from none):
 *  - BC-615: the shop's own stamp is decoded off the main thread before the seal strikes on a PDF just opened
 *    (StampMoment), and the profile's pictures are removed off it (BusinessSettingsActivity);
 *  - BC-616: a profile picture (QR, signature, stamp, logo) replaces the old file only once it is whole
 *    (ImageFiles.replacePng: a file of its own, synced, renamed over), and is marked saved only then;
 *  - BC-617: the profile's and the logo maker's saves run on AppScope, so they finish if the screen goes, and say
 *    "saved" only after them;
 *  - BC-618: a bill photo's delete is handed to AppScope from the ~20 screen places that called it on main; the purges
 *    (already on IO) delete in place;
 *  - BC-619: a bill photo whose compress gave up, or whose write failed half way, is removed, not kept on an entry.
 * scripts/check_main_thread.py's images_off_main holds the whole tree to the same rule (every compress/decode and
 * every call to a keeper's @WorkerThread function off the main thread).
 */
class AnrImagesOffMainTest {
    private val root: File = listOf("src/main/java", "app/src/main/java").map(::File).first { it.isDirectory }.absoluteFile
    private val pkg = File(root, "com/innovation313/roshankhata")
    private fun read(path: String) = File(pkg, path).readText()

    private fun body(source: String, name: String): String {
        val start = Regex("""(private |internal |)(suspend )?fun (<[^>]*> )?$name\(""").find(source)?.range?.first ?: -1
        assertTrue("no function $name", start >= 0)
        val open = source.indexOf('{', source.indexOf(')', start))
        return source.substring(start, close(source, open) + 1)
    }

    private fun close(source: String, open: Int): Int {
        var depth = 0
        for (i in open until source.length) {
            when (source[i]) {
                '{' -> depth++
                '}' -> { depth--; if (depth == 0) return i }
            }
        }
        error("unclosed brace at $open")
    }

    private fun blocks(source: String, opener: Regex): List<IntRange> =
        opener.findAll(source).map { m -> val open = m.range.last; open..close(source, open) }.toList()

    private val offMain = Regex(
        """withContext\((kotlinx\.coroutines\.)?Dispatchers\.(IO|Default)\)\s*\{|AppScope\.(launch|async)(\(Dispatchers\.IO\))?\s*\{|FormGuard\.Pending\(\s*\{"""
    )

    private fun isOffMain(source: String, index: Int) = blocks(source, offMain).any { index in it }

    private fun workerMarked(source: String, fn: String) =
        Regex("""@WorkerThread\s+(private |internal )?fun $fn\(""").containsMatchIn(source)

    // ---------------------------------------------------------------- BC-616

    @Test fun `a profile picture replaces the old file only once it is whole`() {
        val files = read("ui/ImageFiles.kt")
        assertTrue(workerMarked(files, "replacePng"))
        assertTrue(workerMarked(files, "replace"))
        assertTrue("a PNG is the one replace step, lossless", files.contains(
            "fun replacePng(bitmap: Bitmap, file: File): Boolean = replace(bitmap, file, Bitmap.CompressFormat.PNG, 100)"))
        val replace = body(files, "replace")
        // A file of its own beside the target (same folder, so the rename is one step), synced, then renamed over.
        assertTrue(replace.contains("File.createTempFile(\".\${file.name}.\", \".tmp\", dir)"))
        val compress = replace.indexOf("bitmap.compress(format, quality, out)")
        val sync = replace.indexOf("out.fd.sync()")
        val rename = replace.indexOf("tmp.renameTo(file)")
        assertTrue("compress, then sync, then rename", compress in 0 until sync && sync < rename)
        assertTrue("the sync only when the compress said whole", replace.contains(".also { if (it) out.fd.sync() }"))
        assertTrue("renamed only when whole", replace.contains("val done = whole && tmp.renameTo(file)"))
        assertTrue("the new file goes on any failure", replace.contains("finally {") && replace.contains("fresh?.let { runCatching { it.delete() } }"))
        assertTrue("kept, and the folder synced, only when done",
            replace.contains("if (done) {\n                fresh = null\n                syncFolder(dir)\n            }"))
        // BC-625: the folder's sync after the rename, through Os (Java cannot open a folder on Android), best effort.
        val folder = body(files, "syncFolder")
        val open = folder.indexOf("android.system.Os.open(dir.path, android.system.OsConstants.O_RDONLY, 0)")
        val fsync = folder.indexOf("android.system.Os.fsync(fd)")
        val shut = folder.indexOf("android.system.Os.close(fd)")
        assertTrue("open, fsync, close", open in 0 until fsync && fsync < shut)
        assertTrue("closed whatever the sync did", folder.contains("} finally {\n                android.system.Os.close(fd)"))
        assertTrue("a refused sync is not a failed save", folder.contains("} catch (e: Exception) {"))
        assertFalse("no Java channel on a folder", folder.contains("FileChannel") || folder.contains("FileInputStream"))
        assertFalse("never opens the target itself", replace.contains("FileOutputStream(file)"))

        val profile = read("data/BusinessProfile.kt")
        assertFalse("no picture is written straight over its file", profile.contains("FileOutputStream("))
        for ((save, file, flag) in listOf(
            Triple("saveQr", "qrFile", "KEY_QR_SAVED"), Triple("saveSignature", "signatureFile", "KEY_SIGNATURE_SAVED"),
            Triple("saveStamp", "stampFile", "KEY_STAMP_SAVED"), Triple("saveLogo", "logoFile", "KEY_LOGO_SAVED")
        )) {
            val b = body(profile, save)
            val write = b.indexOf("val whole = ImageFiles.replacePng(scaled, $file(context))")
            val guard = b.indexOf("if (!whole) return false")
            val mark = b.indexOf("putBoolean($flag, true)")
            assertTrue("$save writes through replacePng", write > 0)
            assertTrue("$save says not saved before it marks the picture present", guard in (write + 1) until mark)
        }
    }

    // ---------------------------------------------------------------- BC-615, BC-617

    @Test fun `the profile's picture functions are for worker threads`() {
        val profile = read("data/BusinessProfile.kt")
        for (kind in listOf("Qr", "Signature", "Stamp", "Logo")) {
            for (verb in listOf("load", "save", "remove")) {
                assertTrue("$verb$kind is marked @WorkerThread", workerMarked(profile, "$verb$kind"))
            }
        }
        assertTrue(workerMarked(profile, "headerLogo"))
        assertTrue(workerMarked(read("LogoMakerActivity.kt"), "apply"))
    }

    @Test fun `the profile screen saves and removes on AppScope and speaks after`() {
        val screen = read("BusinessSettingsActivity.kt")
        for ((fn, call, said) in listOf(
            Triple("saveLogo", "saveLogo", "Toast.makeText"), Triple("saveSignature", "saveSignature", "Toast.makeText"),
            Triple("saveStamp", "saveStamp", "Toast.makeText")
        )) {
            val b = body(screen, fn)
            val async = b.indexOf("AppScope.async { BusinessProfile.$call(app, uri).also { forgetCrop(app, uri) } }.await()")
            assertTrue("$fn writes on AppScope (finishes if the screen goes)", async > 0)
            assertTrue("$fn speaks only after the write", b.indexOf(said) > async)
            assertFalse("$fn no longer on the screen's IO", b.contains("withContext(Dispatchers.IO)"))
        }
        // The payment code is kept only after "Yes, it is mine" (BC-3365), on AppScope like the others.
        val qr = body(screen, "keepQr")
        assertTrue(qr.indexOf("AppScope.async {") in 0 until qr.indexOf("BusinessProfile.saveQr(app, uri)") && qr.indexOf("}.await()") < qr.indexOf("Toast.makeText"))
        // Every remove and the rename of a made logo: inside AppScope work, never on the click's thread.
        val calls = Regex("""BusinessProfile\.(remove(Qr|Signature|Stamp|Logo)|save(Qr|Signature|Stamp|Logo)|load(Qr|Signature|Stamp|Logo))\(|LogoRename\.apply\(""")
        val found = calls.findAll(screen).toList()
        assertTrue("the screen's picture calls are found", found.size >= 13)
        for (m in found) {
            assertTrue("${m.value} at ${m.range.first} runs off the main thread", isOffMain(screen, m.range.first))
        }
        assertEquals("removes on AppScope", 4, Regex("""AppScope\.async \{\s*BusinessProfile\.remove(Qr|Signature|Stamp|Logo)\(app\)""").findAll(screen).count())
        assertTrue(screen.contains("AppScope.async { LogoRename.apply(screen, newName) }.await()"))
        // The crop's cache copy is removed only when it is the crop's own (cache folder, crop_ name).
        val forget = body(screen, "forgetCrop")
        assertTrue(forget.contains("file.parentFile?.absolutePath == app.cacheDir.absolutePath && file.name.startsWith(\"crop_\")"))
    }

    @Test fun `the logo maker keeps its logo on AppScope with a file of its own`() {
        val maker = read("LogoMakerActivity.kt")
        val save = body(maker, "save")
        val async = save.indexOf("val ok = AppScope.async {")
        assertTrue(async > 0)
        assertTrue("saved is said after the write", save.indexOf("R.string.bp_logo_saved") > save.indexOf("}.await()"))
        assertFalse(save.contains("withContext(Dispatchers.IO)"))
        assertTrue(save.contains("File.createTempFile(\"logo\", \".png\""))
        assertTrue("the drawn file goes whatever happens", save.contains("} finally {\n                        file.delete()"))
        val rename = body(maker, "apply")
        assertTrue(rename.contains("File.createTempFile(\"logo\", \".png\""))
        assertFalse("no shared fixed name", maker.contains("\"logo.png\")"))
    }

    @Test fun `the shop's own stamp is read off the main thread before the seal strikes`() {
        val moment = read("ui/StampMoment.kt")
        val play = body(moment, "play")
        val loads = Regex("""BusinessProfile\.loadStamp\(""").findAll(moment).toList()
        assertEquals("one read of the stamp", 1, loads.size)
        assertTrue("the read is on IO", isOffMain(moment, loads[0].range.first))
        assertTrue("the read is play's own", play.contains("BusinessProfile.loadStamp(app)"))
        val read = play.indexOf("loadStamp(app)")
        val gone = play.indexOf("if (activity.isFinishing || activity.isDestroyed) return@launch")
        val strike = play.indexOf("strike(activity, mark, page, own)")
        assertTrue("checked the screen is there, then strikes", read in 0 until gone && gone < strike)
        assertTrue("a seal that is not the shop's own strikes at once", play.contains("if (!mark.own) {\n            strike(activity, mark, page, null)"))
        val picture = body(moment, "sealPicture")
        assertFalse("the picture is drawn from what was read, not read again", picture.contains("loadStamp"))
        assertFalse("the moment itself reads nothing", body(moment, "strike").contains("BusinessProfile."))
    }

    // ---------------------------------------------------------------- BC-618, BC-619

    @Test fun `a bill photo is deleted on AppScope and written whole or not kept`() {
        val bill = read("data/BillPhoto.kt")
        val delete = body(bill, "delete")
        assertTrue(delete.contains("AppScope.launch { deleteNow(path) }"))
        assertFalse("the screens' delete does no disk work itself", delete.contains("canonicalFile") || delete.contains(".delete()"))
        assertTrue(workerMarked(bill, "deleteNow"))
        assertTrue(body(bill, "deleteNow").contains("if (dir.name != DIR || dir.parentFile?.name != \"files\") return"))
        // The purges already run on IO and finish before they return: they delete in place.
        assertTrue(body(bill, "purgingOrphans").contains("(gone - elsewhere).forEach { deleteNow(it) }"))
        assertTrue(body(bill, "forgetShop").contains("(paths - kept).forEach { deleteNow(it) }"))
        for (fn in listOf("save", "saveInto", "load")) assertTrue("$fn is marked @WorkerThread", workerMarked(bill, fn))
        val write = body(bill, "saveInto")
        assertTrue("the compress's answer is read", write.contains("val whole = FileOutputStream(file).use { out ->"))
        assertTrue(write.contains("return if (whole) file.absolutePath else null"))
        assertTrue("the file is named before it is written", write.indexOf("started(file)") < write.indexOf("FileOutputStream(file)"))
        val save = body(bill, "save")
        assertTrue("a failed save removes what it wrote", save.contains("if (path == null) written?.let { runCatching { it.delete() } }"))
        // Every screen still reads and writes bill photos inside IO (the four that load, the four that save).
        for (file in listOf("EntryDetailActivity.kt", "BillsActivity.kt", "ui/KeptPhoto.kt", "CashbookActivity.kt",
                "PartyDetailActivity.kt", "ChequesActivity.kt", "ui/BillScanFlow.kt")) {
            val src = read(file)
            Regex("""BillPhoto\.(load|save)\(""").findAll(src).forEach { m ->
                assertTrue("$file: ${m.value} off the main thread", isOffMain(src, m.range.first))
            }
        }
    }

    // ---------------------------------------------------------------- BC-625, BC-626, BC-627

    @Test fun `a customer's photo and an entry's signature are replaced whole or not at all`() {
        val photo = read("data/PartyPhoto.kt")
        assertFalse("no photo is written straight over its file", photo.contains("FileOutputStream("))
        val save = body(photo, "save")
        val write = save.indexOf("val whole = ImageFiles.replace(scaled, target, Bitmap.CompressFormat.JPEG, 85)")
        val guard = save.indexOf("if (!whole) return null")
        val cached = save.indexOf("cache.put(partyId, scaled)")
        assertTrue("the photo goes through the replace step", write > 0)
        assertTrue("not whole: no path and no cache entry", guard in (write + 1) until cached)
        for (fn in listOf("load", "save", "remove", "transferOnMerge")) {
            assertTrue("PartyPhoto.$fn is marked @WorkerThread", workerMarked(photo, fn))
        }

        val sig = read("data/EntrySignature.kt")
        assertFalse("no half-way copy over the old signature", sig.contains("copyTo(") || sig.contains("FileOutputStream("))
        assertTrue("whole or a throw the callers' runCatching hears", body(sig, "save").contains(
            "if (!ImageFiles.replacePng(bitmap, file(context, entryId))) throw IOException(\"signature not written\")"))
        for (fn in listOf("load", "save", "delete", "signedAt")) {
            assertTrue("EntrySignature.$fn is marked @WorkerThread", workerMarked(sig, fn))
        }

        // The new file beside a photo is never put into a copy of the book.
        val backup = read("data/BackupImages.kt")
        assertTrue(backup.contains("?.filter { it.isFile && !it.name.endsWith(\".tmp\") }\n            ?.forEach { out += \"\$PARTY_DIR/"))
        assertTrue(backup.contains("?.filter { it.isFile && it.name.endsWith(\".png\") }\n            ?.forEach { out += \"\${EntrySignature.DIR}/"))
    }

    @Test fun `every screen reads and writes customer photos and signatures off the main thread`() {
        val calls = Regex("""(PartyPhoto\.(load|save|remove|transferOnMerge)|EntrySignature\.(load|save|delete|signedAt))\(""")
        var seen = 0
        for (file in listOf("PartyDetailActivity.kt", "EntryDetailActivity.kt", "ReportActivity.kt",
                "DuplicateCustomersActivity.kt", "ui/PartyAdapter.kt")) {
            val src = read(file)
            calls.findAll(src).forEach { m ->
                seen++
                assertTrue("$file: ${m.value} at ${m.range.first} off the main thread", isOffMain(src, m.range.first))
            }
        }
        assertTrue("the calls are found", seen >= 16)
        val party = read("PartyDetailActivity.kt")
        val remove = party.indexOf("AppScope.async { PartyPhoto.remove(app, partyId) }.await()")
        assertTrue("the photo's removal on AppScope", remove > 0)
        assertTrue("redrawn and said after it", party.indexOf("refreshAvatar()", remove) in remove until party.indexOf("R.string.photo_removed", remove))
        val adapter = read("ui/PartyAdapter.kt")
        assertEquals("one load, inside IO", 1, Regex("""PartyPhoto\.load\(""").findAll(adapter).count())
    }
}
