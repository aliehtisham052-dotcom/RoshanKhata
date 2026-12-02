package com.innovation313.roshankhata.ui.poster3d

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * The studio light's file is read and parsed off the main thread since the ANR audit's M2 (2 Dec 2026); only the
 * upload stays with the engine. The parse ([KtxCube]) is read against the real asset and an independent count.
 */
class KtxCubeTest {
    private val file: File = listOf("src/main/assets", "app/src/main/assets").map(::File).first { it.isDirectory }
        .resolve("poster3d/studio_ibl.ktx")
    private val bytes = file.readBytes()

    private fun u32(at: Int) = ByteBuffer.wrap(bytes, at, 4).order(ByteOrder.LITTLE_ENDIAN).int

    @Test fun theRealLightReadsWhole() {
        val cube = KtxCube.read(bytes)
        // The header by hand: width at 36, levels at 56, key/value length at 60, data from 64 + kv.
        assertEquals(u32(36), cube.size)
        assertEquals(maxOf(1, u32(56)), cube.levels.size)
        var at = 64 + u32(60)
        cube.levels.forEachIndexed { level, l ->
            val side = maxOf(1, cube.size shr level)
            assertEquals("level $level: a face is side x side 4-byte pixels", side * side * 4, l.faceBytes)
            assertEquals(u32(at), l.faceBytes)
            assertTrue(l.data.isDirect)
            assertEquals(6 * l.faceBytes, l.data.remaining())
            val first = ByteArray(minOf(64, l.faceBytes))
            l.data.duplicate().get(first)
            assertArrayEquals("level $level starts where the file has it", bytes.copyOfRange(at + 4, at + 4 + first.size), first)
            val lastFace = ByteArray(minOf(16, l.faceBytes))
            l.data.duplicate().apply { position(5 * l.faceBytes) }.get(lastFace)
            assertArrayEquals(bytes.copyOfRange(at + 4 + 5 * l.faceBytes, at + 4 + 5 * l.faceBytes + lastFace.size), lastFace)
            at += 4 + 6 * l.faceBytes
        }
        assertEquals("every byte of the file is a level's", bytes.size, at)
    }

    @Test(expected = IllegalArgumentException::class)
    fun aFileThatIsNotACmgenCubeIsRefused() {
        val copy = bytes.copyOf()
        ByteBuffer.wrap(copy).order(ByteOrder.LITTLE_ENDIAN).putInt(52, 1)   // one face, not six
        KtxCube.read(copy)
    }

    @Test(expected = IllegalArgumentException::class)
    fun aBigEndianFileIsRefused() {
        val copy = bytes.copyOf()
        ByteBuffer.wrap(copy).order(ByteOrder.BIG_ENDIAN).putInt(12, 0x04030201)
        KtxCube.read(copy)
    }
}
