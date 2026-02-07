package com.hotdogcode.pdfreader.pdf

import android.graphics.Bitmap
import android.util.LruCache

/**
 * LRU cache for rendered PDF page bitmaps to limit memory and avoid re-rendering.
 */
class PdfPageCache(maxSize: Int = 20) {

    private val cache = object : LruCache<String, Bitmap>(maxSize * 2_000_000) {
        override fun sizeOf(key: String, value: Bitmap): Int {
            return value.byteCount
        }
    }

    fun key(pageIndex: Int, width: Int, height: Int): String =
        "${pageIndex}_${width}_$height"

    fun get(key: String): Bitmap? = cache.get(key)

    fun put(key: String, bitmap: Bitmap) {
        cache.put(key, bitmap)
    }

    fun clear() {
        cache.evictAll()
    }
}
