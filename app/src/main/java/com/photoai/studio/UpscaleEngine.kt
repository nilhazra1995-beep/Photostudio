package com.photoai.studio

import android.graphics.Bitmap

object UpscaleEngine {
    const val MAX_SIDE = 6000

    fun safeScale(src: Bitmap, wanted: Int): Int {
        var s = wanted
        while (s > 1 && maxOf(src.width, src.height) * s > MAX_SIDE) s--
        return s
    }

    fun upscale(src: Bitmap, scale: Int): Bitmap {
        val s = safeScale(src, scale)
        if (s <= 1) return src
        return Bitmap.createScaledBitmap(src, src.width * s, src.height * s, true)
    }
}
