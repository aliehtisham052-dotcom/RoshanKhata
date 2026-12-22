package com.innovation313.roshankhata.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File

/**
 * RK-029 (22 Dec 2026): Room's schema of the version this app writes is in the repository, and so is the one that shipped
 * first (31). Whether a build changed one of them is asked of git by scripts/check_schema_frozen.py, after the tests.
 */
@RunWith(AndroidJUnit4::class)
class SchemaFilesTest {

    private val folder: File = generateSequence(File(".").absoluteFile) { it.parentFile }
        .map { File(it, "app/schemas/com.innovation313.roshankhata.data.KhataDatabase") }.first { it.isDirectory }

    @Test fun theCurrentVersionIsCheckedIn() {
        assertTrue("$KHATA_DB_VERSION.json", File(folder, "$KHATA_DB_VERSION.json").isFile)
        assertTrue("31.json, the version on Play", File(folder, "31.json").isFile)
    }

    @Test fun everyFileIsTheVersionItsNameSays() {
        val seen = HashSet<String>()
        for (f in folder.listFiles()!!.filter { it.extension == "json" }) {
            val db = JSONObject(f.readText()).getJSONObject("database")
            assertEquals(f.name, f.nameWithoutExtension.toInt(), db.getInt("version"))
            assertTrue("${f.name} has another version's identity", seen.add(db.getString("identityHash")))
        }
    }
}
