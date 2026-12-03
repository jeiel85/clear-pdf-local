package com.jeiel85.clearpdflocal.domain.usecase

import kotlin.math.sqrt

/**
 * Bounds the bitmap used to rasterize a PDF page. Pages are rendered at [preferredScale] (2x for
 * crisp text), but an oversized page (posters, CAD sheets, malformed MediaBox) at 2x would need
 * hundreds of MB of ARGB memory and crash with OutOfMemoryError, so the scale is reduced until
 * the bitmap fits in [maxPixels].
 */
object PdfRenderSizing {

    /** ~32 MB of ARGB_8888 — an A4 page at 2x is ~2 M pixels, far below this. */
    const val DEFAULT_MAX_PIXELS = 8_000_000L

    data class Size(val width: Int, val height: Int)

    fun renderSize(
        pageWidth: Int,
        pageHeight: Int,
        preferredScale: Float = 2.0f,
        maxPixels: Long = DEFAULT_MAX_PIXELS
    ): Size {
        require(pageWidth > 0 && pageHeight > 0) { "Invalid page size ${pageWidth}x$pageHeight" }
        val pixelsAtPreferred = pageWidth.toDouble() * pageHeight * preferredScale * preferredScale
        val scale = if (pixelsAtPreferred <= maxPixels) {
            preferredScale.toDouble()
        } else {
            sqrt(maxPixels.toDouble() / (pageWidth.toDouble() * pageHeight))
        }
        val w = (pageWidth * scale).toInt().coerceAtLeast(1)
        val h = (pageHeight * scale).toInt().coerceAtLeast(1)
        return Size(w, h)
    }
}
