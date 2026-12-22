package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * H5-04 (22 Dec 2026): what Play services must fetch when the app is installed (the manifest's DEPENDENCIES words) is every
 * ML Kit client the code uses that has such a word. The barcode scanner had none, so its first scan needed the internet.
 */
class BarcodeReadyOfflineTest {

    /** The client's class, and its word; null = Google gives it none (the document scanner fetches itself at first use). */
    private val words = mapOf("TextRecognition" to "ocr", "GmsBarcodeScanning" to "barcode_ui", "GmsDocumentScanning" to null)

    private val root = generateSequence(File(".").absoluteFile) { it.parentFile }.first { File(it, "app/src/main/AndroidManifest.xml").isFile }

    @Test fun `every ML Kit client in the code is asked for at install`() {
        val used = File(root, "app/src/main/java").walkTopDown().filter { it.extension == "kt" }
            .flatMap { Regex("""com\.google\.mlkit\.vision\.[\w.]*?\.([A-Z]\w+)\b""").findAll(it.readText()).map { m -> m.groupValues[1] } }
            .filter { it.endsWith("Recognition") || it.endsWith("Scanning") || it.endsWith("Detection") || it.endsWith("Labeling") }.toSet()
        assertTrue("no ML Kit client was found: $used", "GmsBarcodeScanning" in used)
        assertEquals("a client nobody decided about", emptySet<String>(), used - words.keys)
        val asked = Regex("""mlkit\.vision\.DEPENDENCIES"\s+android:value="([^"]*)"""")
            .find(File(root, "app/src/main/AndroidManifest.xml").readText())!!.groupValues[1].split(',').map { it.trim() }.toSet()
        assertEquals(used.mapNotNull { words[it] }.toSet(), asked)
    }
}
