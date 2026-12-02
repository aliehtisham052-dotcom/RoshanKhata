package com.innovation313.roshankhata.ui.poster3d

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * The cmgen cubemap of the posters' studio light read from its KTX1 bytes: everything but the upload to the GPU
 * (the ANR audit of 2 Dec 2026, M2). The file is read and parsed off the main thread; only [Ktx.upload] needs the
 * engine. Plain Kotlin, so a JVM test reads the real asset with it.
 *
 * Layout (KTX 1.1): 12-byte identifier, thirteen uint32 header fields, the key/value block, then per mip level a
 * uint32 image size followed by the six faces, each that many bytes (a 4-byte pixel never needs padding).
 */
internal class KtxCube(
    /** The side of the largest level, in pixels. */
    val size: Int,
    /** Per mip level, largest first: the six faces one after another, [Level.faceBytes] each. */
    val levels: List<Level>
) {
    class Level(val faceBytes: Int, val data: ByteBuffer)

    companion object {
        const val GL_R11F_G11F_B10F = 0x8C3A

        fun read(bytes: ByteArray): KtxCube {
            val b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            b.position(12)
            val endian = b.int
            require(endian == 0x04030201) { "KTX: big-endian files are not supported" }
            b.int; b.int; b.int                       // glType, glTypeSize, glFormat
            val internal = b.int
            b.int                                      // glBaseInternalFormat
            val width = b.int
            val height = b.int
            b.int; b.int                               // depth, array elements
            val faces = b.int
            val count = maxOf(1, b.int)
            val kv = b.int
            require(internal == GL_R11F_G11F_B10F && faces == 6 && width == height) { "KTX: not a cmgen cubemap" }
            b.position(b.position() + kv)
            val levels = ArrayList<Level>(count)
            for (level in 0 until count) {
                val size = b.int
                val chunk = ByteArray(size * 6)
                b.get(chunk)
                val data = ByteBuffer.allocateDirect(size * 6).order(ByteOrder.nativeOrder())
                data.put(chunk).rewind()
                levels += Level(size, data)
            }
            return KtxCube(width, levels)
        }
    }
}
