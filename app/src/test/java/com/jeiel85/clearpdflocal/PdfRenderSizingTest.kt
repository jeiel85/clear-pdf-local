package com.jeiel85.clearpdflocal

import com.jeiel85.clearpdflocal.domain.usecase.PdfRenderSizing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfRenderSizingTest {

    @Test
    fun `normal pages render at the preferred 2x scale`() {
        val size = PdfRenderSizing.renderSize(595, 842) // A4 in points
        assertEquals(1190, size.width)
        assertEquals(1684, size.height)
    }

    @Test
    fun `oversized pages are scaled down to the pixel budget`() {
        // A 200 x 200 inch poster (14400 pt) at 2x would be ~830 M pixels (~3.3 GB ARGB).
        val size = PdfRenderSizing.renderSize(14_400, 14_400)
        val pixels = size.width.toLong() * size.height
        assertTrue("pixels=$pixels", pixels <= PdfRenderSizing.DEFAULT_MAX_PIXELS)
        assertTrue(size.width > 1000)
    }

    @Test
    fun `aspect ratio is kept when scaling down`() {
        val size = PdfRenderSizing.renderSize(20_000, 5_000)
        assertEquals(4.0, size.width.toDouble() / size.height, 0.01)
    }

    @Test
    fun `degenerate thin pages still get at least one pixel`() {
        val size = PdfRenderSizing.renderSize(1_000_000, 1)
        assertTrue(size.width >= 1 && size.height >= 1)
    }
}
