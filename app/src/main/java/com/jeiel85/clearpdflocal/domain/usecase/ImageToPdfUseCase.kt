package com.jeiel85.clearpdflocal.domain.usecase

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.jeiel85.clearpdflocal.data.manager.OutputFiles
import com.jeiel85.clearpdflocal.domain.imaging.ImageSampling
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

object ImageToPdfUseCase {

    /**
     * Longest edge the image is decoded at. A full-resolution 48 MP photo would need ~190 MB as
     * ARGB and crash with OutOfMemoryError; 3000 px keeps documents sharp. The PDF page keeps the
     * original pixel dimensions, so page size is unchanged.
     */
    private const val MAX_DIM = 3000

    suspend fun execute(
        context: Context,
        imageUris: List<Uri>,
        outputFile: File
    ): Result<File> = withContext(Dispatchers.IO) {
        val pdfDocument = PdfDocument()
        try {
            if (imageUris.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("No images selected."))
            }
            imageUris.forEachIndexed { index, uri ->
                // An unreadable image fails the whole job instead of silently producing a PDF
                // that is missing pages.
                val (srcW, srcH) = readBounds(context, uri)
                    ?: throw IOException("Image ${index + 1} could not be read.")
                val bitmap = decodeSampled(context, uri, ImageSampling.sampleSizeFor(srcW, srcH, MAX_DIM))
                    ?: throw IOException("Image ${index + 1} could not be decoded.")
                try {
                    val pageInfo = PdfDocument.PageInfo.Builder(srcW, srcH, index + 1).create()
                    val page = pdfDocument.startPage(pageInfo)
                    page.canvas.drawBitmap(bitmap, null, Rect(0, 0, srcW, srcH), null)
                    pdfDocument.finishPage(page)
                } finally {
                    bitmap.recycle()
                }
            }

            OutputFiles.writeAtomically(outputFile) { out -> pdfDocument.writeTo(out) }
            Result.success(outputFile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        } catch (e: OutOfMemoryError) {
            Result.failure(IllegalStateException("Not enough memory to convert these images.", e))
        } finally {
            pdfDocument.close()
        }
    }

    private fun readBounds(context: Context, uri: Uri): Pair<Int, Int>? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        // decodeStream returns null in bounds-only mode, so check the stream, not the result.
        val stream = context.contentResolver.openInputStream(uri) ?: return null
        stream.use { BitmapFactory.decodeStream(it, null, opts) }
        return if (opts.outWidth > 0 && opts.outHeight > 0) opts.outWidth to opts.outHeight else null
    }

    private fun decodeSampled(context: Context, uri: Uri, sample: Int): Bitmap? {
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    }
}
