package com.captureanimals.app

import org.junit.Assert.assertEquals
import org.junit.Test

class SampleSizeTest {
    @Test
    fun keepsTheLongerSideAtLeastMaxSide() {
        assertEquals(4, Online.sampleSize(1280, 960, 256))   // 320 px, still >= 256
        assertEquals(1, Online.sampleSize(800, 600, 800))
        assertEquals(1, Online.sampleSize(200, 150, 256))    // already small
        assertEquals(2, Online.sampleSize(2000, 1500, 800))  // 1000 px
        assertEquals(1, Online.sampleSize(0, 0, 256))        // bounds unknown
    }
}
