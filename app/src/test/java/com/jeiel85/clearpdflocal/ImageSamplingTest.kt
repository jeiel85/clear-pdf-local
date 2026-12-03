package com.jeiel85.clearpdflocal

import com.jeiel85.clearpdflocal.domain.imaging.ImageSampling
import org.junit.Assert.assertEquals
import org.junit.Test

class ImageSamplingTest {

    @Test
    fun `small images are not downsampled`() {
        assertEquals(1, ImageSampling.sampleSizeFor(2000, 1500, 3000))
    }

    @Test
    fun `large photos are downsampled by powers of two under the cap`() {
        // 48 MP (8000 x 6000) → sample 4 → 2000 x 1500.
        assertEquals(4, ImageSampling.sampleSizeFor(8000, 6000, 3000))
        assertEquals(2, ImageSampling.sampleSizeFor(4000, 3000, 3000))
    }
}
