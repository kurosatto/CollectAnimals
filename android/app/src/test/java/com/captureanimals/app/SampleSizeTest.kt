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

    @Test
    fun asksTheServerForASmallerAlbumPhoto() {
        assertEquals("/media/a.jpg?w=256", Online.thumbPath("/media/a.jpg", 256))
        assertEquals("/media/a.jpg", Online.thumbPath("/media/a.jpg", 1600))   // the viewer: full photo
        assertEquals("/sprites/x.png", Online.thumbPath("/sprites/x.png", 256)) // not an album photo
    }
}
