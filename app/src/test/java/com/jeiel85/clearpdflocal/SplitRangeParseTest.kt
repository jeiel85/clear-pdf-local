package com.jeiel85.clearpdflocal

import com.jeiel85.clearpdflocal.domain.usecase.SplitPdfUseCase
import org.junit.Assert.assertEquals
import org.junit.Test

class SplitRangeParseTest {

    @Test
    fun `parses mixed ranges and single pages in order without duplicates`() {
        assertEquals(listOf(1, 2, 3, 5, 8, 9, 10), SplitPdfUseCase.parseRangeString("1-3, 5, 8-10, 2", 20))
    }

    @Test
    fun `reversed ranges are accepted`() {
        assertEquals(listOf(3, 4, 5), SplitPdfUseCase.parseRangeString("5-3", 10))
    }

    @Test
    fun `pages outside the document are dropped`() {
        assertEquals(listOf(4, 5), SplitPdfUseCase.parseRangeString("0, 4-7, 99", 5))
    }

    @Test(timeout = 2_000)
    fun `huge ranges are clamped instead of expanded`() {
        // Previously expanded to 2 billion boxed Integers before the page filter → OOM / hang.
        assertEquals((1..3).toList(), SplitPdfUseCase.parseRangeString("1-2000000000", 3))
        assertEquals(listOf(1), SplitPdfUseCase.parseRangeString("1-2147483647", Int.MAX_VALUE, limit = 1))
    }

    @Test
    fun `garbage input yields nothing`() {
        assertEquals(emptyList<Int>(), SplitPdfUseCase.parseRangeString("abc, -, 1-x", 10))
        assertEquals(emptyList<Int>(), SplitPdfUseCase.parseRangeString("1-3", 0))
    }
}
