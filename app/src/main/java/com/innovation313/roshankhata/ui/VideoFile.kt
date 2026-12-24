package com.innovation313.roshankhata.ui

import android.graphics.Bitmap
import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.Closeable
import java.io.File
import java.io.IOException

/**
 * Pictures into a silent H.264 MP4 with the phone's own encoder and muxer: what [PosterVideo] and [CardVideo] each did for
 * themselves. Blocking, off the main thread only (BC-3266). A file that is not whole is an error, never a video handed on
 * (BC-3267): [finish] ends only when the encoder has given its last picture and the file's index is written; anything else
 * throws, and [close] lets go of the encoder whatever happened, also when the file could not even be opened.
 */
internal class VideoFile(private val width: Int, private val height: Int, private val fps: Int, bitrate: Int, private val out: File) : Closeable {
    private var codec: MediaCodec? = null
    private var muxer: MediaMuxer? = null
    private var track = -1
    private var muxing = false
    private val info = MediaCodec.BufferInfo()
    private val pixels = IntArray(width * height)

    init {
        require(width % 2 == 0 && height % 2 == 0)
        try {
            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
                setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }
            out.delete()
            muxer = MediaMuxer(out.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC).also {
                it.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                it.start()
            }
        } catch (e: Exception) {
            close()
            throw e
        }
    }

    /** Picture [n], shown at its own time however long it took to draw. */
    fun add(picture: Bitmap, n: Int) {
        val codec = codec ?: error("closed")
        picture.getPixels(pixels, 0, width, 0, 0, width, height)
        val index = room(codec)
        toYuv(pixels, codec.getInputImage(index) ?: error("The encoder gave no input image"))
        codec.queueInputBuffer(index, 0, width * height * 3 / 2, n * 1_000_000L / fps, 0)
        drain(codec, false)
    }

    /** The end after [frames] pictures: the last of them out of the encoder, the file closed. Throws when it is not whole. */
    fun finish(frames: Int) {
        val codec = codec ?: error("closed")
        codec.queueInputBuffer(room(codec), 0, 0, frames * 1_000_000L / fps, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
        if (!drain(codec, true)) throw IOException("The encoder did not finish the video")
        if (!muxing) throw IOException("The encoder gave no picture")
        muxing = false
        muxer?.stop()
        if (out.length() <= 0L) throw IOException("The video file is empty")
    }

    override fun close() {
        codec?.let { runCatching { it.stop() }; runCatching { it.release() } }
        codec = null
        muxer?.let { if (muxing) runCatching { it.stop() }; runCatching { it.release() } }
        muxer = null
        muxing = false
    }

    private fun room(codec: MediaCodec): Int {
        var index = codec.dequeueInputBuffer(10_000L)
        while (index < 0) {
            drain(codec, false)
            index = codec.dequeueInputBuffer(10_000L)
        }
        return index
    }

    /** What the encoder has ready, into the file. At the end it is waited for, but not forever (5 s); true: its last one came. */
    private fun drain(codec: MediaCodec, endOfStream: Boolean): Boolean {
        val file = muxer ?: return false
        var waits = 0
        while (true) {
            val i = codec.dequeueOutputBuffer(info, if (endOfStream) 10_000L else 0L)
            when {
                i == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!endOfStream || ++waits > 500) return false
                i == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    track = file.addTrack(codec.outputFormat)
                    file.start()
                    muxing = true
                }
                i >= 0 -> {
                    val buf = codec.getOutputBuffer(i)
                    if (buf != null && info.size > 0 && muxing && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                        buf.position(info.offset)
                        buf.limit(info.offset + info.size)
                        file.writeSampleData(track, buf, info)
                    }
                    codec.releaseOutputBuffer(i, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return true
                }
                else -> if (!endOfStream) return false
            }
        }
    }

    /**
     * ARGB pixels into the encoder's YUV 4:2:0 image (BT.601, studio range),
     * whatever its plane layout: planar or semi-planar, any row and pixel stride.
     */
    private fun toYuv(argb: IntArray, image: Image) {
        val w = image.width.coerceAtMost(width)
        val h = image.height.coerceAtMost(height)
        val y = image.planes[0]
        val u = image.planes[1]
        val v = image.planes[2]
        val yBuf = y.buffer
        val uBuf = u.buffer
        val vBuf = v.buffer
        val yRow = ByteArray(w)
        for (row in 0 until h) {
            val base = row * width
            for (x in 0 until w) {
                val p = argb[base + x]
                val r = (p shr 16) and 0xFF; val g = (p shr 8) and 0xFF; val b = p and 0xFF
                yRow[x] = (((66 * r + 129 * g + 25 * b + 128) shr 8) + 16).toByte()
            }
            if (y.pixelStride == 1) {
                yBuf.position(row * y.rowStride)
                yBuf.put(yRow, 0, w)
            } else {
                for (x in 0 until w) yBuf.put(row * y.rowStride + x * y.pixelStride, yRow[x])
            }
        }
        for (row in 0 until h / 2) {
            for (x in 0 until w / 2) {
                // The average of the 2 x 2 block.
                var r = 0; var g = 0; var b = 0
                for (dy in 0..1) for (dx in 0..1) {
                    val p = argb[(row * 2 + dy) * width + x * 2 + dx]
                    r += (p shr 16) and 0xFF; g += (p shr 8) and 0xFF; b += p and 0xFF
                }
                r /= 4; g /= 4; b /= 4
                val cb = (((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128).toByte()
                val cr = (((112 * r - 94 * g - 18 * b + 128) shr 8) + 128).toByte()
                uBuf.put(row * u.rowStride + x * u.pixelStride, cb)
                vBuf.put(row * v.rowStride + x * v.pixelStride, cr)
            }
        }
    }
}
