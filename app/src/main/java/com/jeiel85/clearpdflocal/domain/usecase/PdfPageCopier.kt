package com.jeiel85.clearpdflocal.domain.usecase

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.jeiel85.clearpdflocal.data.manager.FileAccessManager
import java.io.IOException

/** Shared rasterize-and-copy logic for merge/split, with every resource released on all paths. */
internal object PdfPageCopier {

    /**
     * Copies [uri] to a private seekable temp file, opens it with [PdfRenderer] and hands the
     * renderer to [block]. Fails (instead of silently skipping) when the source cannot be read;
     * encrypted or corrupt PDFs surface as the renderer's exception.
     */
    fun <T> withRenderer(context: Context, uri: Uri, tempPrefix: String, block: (PdfRenderer) -> T): T {
        val tempName = "${tempPrefix}_${System.nanoTime()}.pdf"
        val tempFile = FileAccessManager.copyToInternalCache(context, uri, tempName)
            ?: throw IOException("Could not read ${FileAccessManager.getFileName(context, uri)}")
        try {
            if (tempFile.length() <= 0) {
                throw IOException("${FileAccessManager.getFileName(context, uri)} is empty")
            }
            ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                val renderer = try {
                    PdfRenderer(pfd)
                } catch (e: SecurityException) {
                    throw IOException("${FileAccessManager.getFileName(context, uri)} is password-protected", e)
                }
                return renderer.use(block)
            }
        } finally {
            tempFile.delete()
        }
    }

    /** Rasterizes page [index] of [renderer] and appends it to [dest] as page [destPageNumber]. */
    fun copyPage(renderer: PdfRenderer, index: Int, dest: PdfDocument, destPageNumber: Int) {
        renderer.openPage(index).use { srcPage ->
            val size = PdfRenderSizing.renderSize(srcPage.width, srcPage.height)
            val bitmap = Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
            try {
                bitmap.eraseColor(Color.WHITE) // PDF backgrounds are transparent by default
                srcPage.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                val pageInfo = PdfDocument.PageInfo.Builder(srcPage.width, srcPage.height, destPageNumber).create()
                val destPage = dest.startPage(pageInfo)
                destPage.canvas.drawBitmap(bitmap, null, Rect(0, 0, srcPage.width, srcPage.height), null)
                dest.finishPage(destPage)
            } finally {
                bitmap.recycle()
            }
        }
    }
}
