package com.jeiel85.clearpdflocal.domain.usecase

import android.content.Context
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.jeiel85.clearpdflocal.data.manager.OutputFiles
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object MergePdfUseCase {
    suspend fun execute(
        context: Context,
        pdfUris: List<Uri>,
        outputFile: File
    ): Result<File> = withContext(Dispatchers.IO) {
        val pdfDocument = PdfDocument()
        try {
            var pageIndex = 1
            pdfUris.forEach { uri ->
                // Any unreadable input fails the merge: silently dropping it would produce a
                // "successful" merge that is missing a document.
                PdfPageCopier.withRenderer(context, uri, "merge_temp") { renderer ->
                    for (i in 0 until renderer.pageCount) {
                        PdfPageCopier.copyPage(renderer, i, pdfDocument, pageIndex++)
                    }
                }
            }
            if (pageIndex == 1) {
                return@withContext Result.failure(IllegalStateException("The selected PDFs have no pages."))
            }

            OutputFiles.writeAtomically(outputFile) { out -> pdfDocument.writeTo(out) }
            Result.success(outputFile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        } catch (e: OutOfMemoryError) {
            Result.failure(IllegalStateException("Not enough memory to merge these PDFs.", e))
        } finally {
            pdfDocument.close()
        }
    }
}
