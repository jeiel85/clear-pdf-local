package com.jeiel85.clearpdflocal.domain.usecase

import android.content.Context
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.jeiel85.clearpdflocal.data.manager.OutputFiles
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object SplitPdfUseCase {
    suspend fun execute(
        context: Context,
        pdfUri: Uri,
        rangeString: String,
        outputFile: File
    ): Result<File> = withContext(Dispatchers.IO) {
        val pdfDocument = PdfDocument()
        try {
            if (parseRangeString(rangeString, Int.MAX_VALUE, limit = 1).isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("No valid pages specified in range."))
            }

            PdfPageCopier.withRenderer(context, pdfUri, "split_temp") { renderer ->
                val totalPages = renderer.pageCount
                val targetPages = parseRangeString(rangeString, totalPages)
                if (targetPages.isEmpty()) {
                    throw IllegalArgumentException("All requested pages are out of file range. Max page is $totalPages.")
                }
                targetPages.forEachIndexed { i, page ->
                    PdfPageCopier.copyPage(renderer, page - 1, pdfDocument, i + 1)
                }
            }

            OutputFiles.writeAtomically(outputFile) { out -> pdfDocument.writeTo(out) }
            Result.success(outputFile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        } catch (e: OutOfMemoryError) {
            Result.failure(IllegalStateException("Not enough memory to split this PDF.", e))
        } finally {
            pdfDocument.close()
        }
    }

    /**
     * Parses a page ranges string such as "1-3, 5, 8-10" into the distinct page numbers it names,
     * in order of appearance, keeping only pages in `1..maxPage`.
     *
     * Ranges are clamped to `1..maxPage` before they are expanded, so input like "1-2000000000"
     * cannot allocate billions of entries. [limit] stops early once that many pages were found.
     */
    fun parseRangeString(rangeStr: String, maxPage: Int, limit: Int = Int.MAX_VALUE): List<Int> {
        val pages = LinkedHashSet<Int>()
        if (maxPage < 1) return emptyList()
        for (part in rangeStr.split(",")) {
            if (pages.size >= limit) break
            val trimmed = part.trim()
            if (trimmed.isEmpty()) continue
            if (trimmed.contains("-")) {
                val rangeParts = trimmed.split("-")
                if (rangeParts.size < 2) continue
                val start = rangeParts[0].trim().toIntOrNull() ?: continue
                val end = rangeParts[1].trim().toIntOrNull() ?: continue
                val lo = minOf(start, end).coerceAtLeast(1)
                val hi = maxOf(start, end).coerceAtMost(maxPage)
                var p = lo
                while (p <= hi && pages.size < limit) {
                    pages.add(p)
                    if (p == Int.MAX_VALUE) break
                    p++
                }
            } else {
                val page = trimmed.toIntOrNull() ?: continue
                if (page in 1..maxPage) pages.add(page)
            }
        }
        return pages.toList()
    }
}
