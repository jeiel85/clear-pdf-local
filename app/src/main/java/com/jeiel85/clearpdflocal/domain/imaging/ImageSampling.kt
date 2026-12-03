package com.jeiel85.clearpdflocal.domain.imaging

/** Pure power-of-two downsampling math shared by the bitmap decoders (JVM-testable). */
object ImageSampling {

    /** Smallest power-of-two `inSampleSize` that brings the longest side to <= [maxDim]. */
    fun sampleSizeFor(width: Int, height: Int, maxDim: Int): Int {
        require(maxDim > 0) { "maxDim must be positive" }
        val longest = maxOf(width, height)
        var sample = 1
        while (longest / sample > maxDim) sample *= 2
        return sample
    }
}
