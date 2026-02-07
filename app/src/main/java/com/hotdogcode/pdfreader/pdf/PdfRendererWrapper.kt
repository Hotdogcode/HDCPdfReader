package com.hotdogcode.pdfreader.pdf

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.Closeable

/**
 * Wraps Android PdfRenderer with LRU page cache and background rendering.
 * Caller must call [close] when done to release file descriptor and cache.
 */
class PdfRendererWrapper private constructor(
    private val uri: Uri,
    private val openPfd: (() -> ParcelFileDescriptor)?
) : Closeable {

    private var renderer: PdfRenderer? = null
    private var pfd: ParcelFileDescriptor? = null
    private val cache = PdfPageCache(maxSize = 20)

    @Volatile
    private var pageCount: Int = -1

    companion object {
        /** Use when PFD was already opened (e.g. in document-picker callback). */
        fun fromPfd(uri: Uri, preOpenedPfd: ParcelFileDescriptor): PdfRendererWrapper {
            return PdfRendererWrapper(uri, null).apply { pfd = preOpenedPfd }
        }

        /** Use when caller will provide PFD via lambda (e.g. from Activity context). */
        fun fromOpener(uri: Uri, openPfd: (Uri) -> ParcelFileDescriptor): PdfRendererWrapper {
            return PdfRendererWrapper(uri, { openPfd(uri) })
        }
    }

    suspend fun open(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val fd = pfd ?: openPfd!!.invoke()
            pfd = fd
            renderer = PdfRenderer(fd)
            pageCount = renderer!!.pageCount
        }
    }

    fun getPageCount(): Int = pageCount.coerceAtLeast(0)

    suspend fun renderPage(
        pageIndex: Int,
        width: Int,
        height: Int,
        forThumbnail: Boolean = false
    ): Result<Bitmap?> = withContext(Dispatchers.IO) {
        val r = renderer ?: return@withContext Result.failure(IllegalStateException("PDF not open"))
        if (pageIndex < 0 || pageIndex >= pageCount) {
            return@withContext Result.failure(IndexOutOfBoundsException("page $pageIndex"))
        }
        val cacheKey = cache.key(pageIndex, width, height)
        cache.get(cacheKey)?.let { return@withContext Result.success(it) }
        runCatching {
            r.openPage(pageIndex).use { page ->
                val w = if (forThumbnail) minOf(width, 256) else width
                val h = if (forThumbnail) minOf(height, 256) else height
                val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(android.graphics.Color.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                if (!forThumbnail) cache.put(cache.key(pageIndex, w, h), bitmap)
                bitmap
            }
        }
    }

    /** Get bitmap from cache only (no render). Used for fast scroll. */
    fun getCachedPage(pageIndex: Int, width: Int, height: Int): Bitmap? {
        return cache.get(cache.key(pageIndex, width, height))
    }

    override fun close() {
        cache.clear()
        renderer?.close()
        renderer = null
        pfd?.close()
        pfd = null
        pageCount = -1
    }
}
