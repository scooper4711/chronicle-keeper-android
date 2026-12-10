package io.github.scooper4711.chroniclekeeper.device.image

import io.github.scooper4711.chroniclekeeper.device.image.PortraitSizing.Size
import kotlin.test.Test
import kotlin.test.assertEquals

class PortraitSizingTest {
    @Test
    fun aSmallPictureIsDecodedWhole() {
        assertEquals(1, PortraitSizing.sampleSize(Size(300, 200)))
        assertEquals(1, PortraitSizing.sampleSize(Size(1023, 700)))
    }

    @Test
    fun aLargePhotoIsDecodedAtTheLargestDivisorThatKeepsTheMaximum() {
        assertEquals(2, PortraitSizing.sampleSize(Size(1024, 768)))
        assertEquals(4, PortraitSizing.sampleSize(Size(4000, 3000)))
        assertEquals(8, PortraitSizing.sampleSize(Size(3000, 4096)))
    }

    @Test
    fun theLongestSideIsCutAndTheProportionKept() {
        assertEquals(Size(512, 384), PortraitSizing.fit(Size(1024, 768)))
        assertEquals(Size(384, 512), PortraitSizing.fit(Size(750, 1000)))
        assertEquals(Size(512, 1), PortraitSizing.fit(Size(5000, 2)))
    }

    @Test
    fun aSmallerPictureIsNotEnlarged() {
        assertEquals(Size(300, 200), PortraitSizing.fit(Size(300, 200)))
        assertEquals(Size(512, 512), PortraitSizing.fit(Size(512, 512)))
    }
}
