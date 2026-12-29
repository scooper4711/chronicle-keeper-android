package io.github.scooper4711.chroniclekeeper.device.image

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SheetPhotoSizingTest {
    @Test
    fun aTwelveMegapixelPhotoIsDecodedInFullAndThenCutDown() {
        assertEquals(1, SheetPhotoSizing.sampleSize(4000))
        assertEquals(3072, (4000 * SheetPhotoSizing.scale(4000)).toInt())
    }

    @Test
    fun aHugePhotoIsNeverDecodedInFull() {
        assertEquals(1, SheetPhotoSizing.sampleSize(4608))
        assertEquals(2, SheetPhotoSizing.sampleSize(4609))
        assertEquals(2, SheetPhotoSizing.sampleSize(8160))
        assertEquals(4, SheetPhotoSizing.sampleSize(16320))
    }

    @Test
    fun noPhotoLosesMoreThanAQuarterOfTheSideThatIsKept() {
        for (side in 3072..20000) {
            val decoded = side / SheetPhotoSizing.sampleSize(side)
            assertTrue(decoded in 2304..4608, "$side is decoded at $decoded")
        }
    }

    @Test
    fun aSmallPhotoStaysAsItIs() {
        assertEquals(1, SheetPhotoSizing.sampleSize(1100))
        assertEquals(1f, SheetPhotoSizing.scale(1100))
        assertEquals(1f, SheetPhotoSizing.scale(3072))
    }
}
