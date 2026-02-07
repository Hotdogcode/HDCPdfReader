package com.hotdogcode.pdfreader.pdf

import android.app.Activity
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream

/**
 * Prints the PDF at [documentUri] using the system print dialog.
 * Supports content:// and asset:// URIs.
 */
object PdfPrintHelper {

    fun print(activity: Activity, documentUri: String) {
        val printManager = activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            ?: return
        val jobName = "PDF - ${Uri.parse(documentUri).lastPathSegment ?: "document"}"
        val adapter = PdfUriPrintAdapter(activity, documentUri)
        printManager.print(jobName, adapter, null)
    }

    private class PdfUriPrintAdapter(
        private val context: Context,
        private val documentUri: String
    ) : PrintDocumentAdapter() {

        override fun onLayout(
            oldAttributes: PrintAttributes?,
            newAttributes: PrintAttributes,
            cancellationSignal: CancellationSignal?,
            callback: LayoutResultCallback,
            metadata: Bundle?
        ) {
            if (cancellationSignal?.isCanceled == true) {
                callback.onLayoutCancelled()
                return
            }
            val info = PrintDocumentInfo.Builder("document.pdf")
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                .build()
            callback.onLayoutFinished(info, true)
        }

        override fun onWrite(
            pages: Array<out PageRange>,
            destination: ParcelFileDescriptor,
            cancellationSignal: CancellationSignal?,
            callback: WriteResultCallback
        ) {
            Thread {
                try {
                    val uri = Uri.parse(documentUri)
                    val input: InputStream = when (uri.scheme) {
                        "content" -> context.contentResolver.openInputStream(uri)
                            ?: throw IllegalArgumentException("Cannot open content URI")
                        "asset" -> {
                            val path = uri.path?.trimStart('/')?.takeIf { it.isNotBlank() } ?: "sample.pdf"
                            context.assets.open(path)
                        }
                        else -> throw IllegalArgumentException("Unsupported URI scheme: ${uri.scheme}")
                    }
                    input.use { ins ->
                        FileOutputStream(destination.fileDescriptor).use { os ->
                            val buffer = ByteArray(8192)
                            var len: Int
                            while (ins.read(buffer).also { len = it } >= 0) {
                                if (cancellationSignal?.isCanceled == true) {
                                    callback.onWriteCancelled()
                                    return@Thread
                                }
                                os.write(buffer, 0, len)
                            }
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message ?: "Unknown error")
                }
            }.start()
        }
    }
}
