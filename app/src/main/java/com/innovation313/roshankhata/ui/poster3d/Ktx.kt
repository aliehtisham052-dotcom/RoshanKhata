package com.innovation313.roshankhata.ui.poster3d

import com.google.android.filament.Engine
import com.google.android.filament.Texture

/**
 * Just enough of KTX1 to load the cubemap cmgen writes: R11F_G11F_B10F,
 * six faces, a few mip levels. Filament's own KTX loader lives in its
 * utils library, which would bring a second native library and a Kotlin
 * runtime newer than this app's for one file; forty lines replace it.
 *
 * The bytes are read and parsed by [KtxCube] (off the main thread since the ANR audit's M2, 2 Dec 2026); only the
 * upload here touches the engine, on the engine's thread (see [Studio]).
 */
object Ktx {

    fun cubemap(engine: Engine, bytes: ByteArray): Texture = upload(engine, KtxCube.read(bytes))

    internal fun upload(engine: Engine, cube: KtxCube): Texture {
        val tex = Texture.Builder()
            .width(cube.size).height(cube.size).levels(cube.levels.size)
            .sampler(Texture.Sampler.SAMPLER_CUBEMAP)
            .format(Texture.InternalFormat.R11F_G11F_B10F)
            .build(engine)
        cube.levels.forEachIndexed { level, l ->
            val offsets = IntArray(6) { it * l.faceBytes }
            tex.setImage(engine, level,
                Texture.PixelBufferDescriptor(l.data, Texture.Format.RGB, Texture.Type.UINT_10F_11F_11F_REV), offsets)
        }
        return tex
    }
}
