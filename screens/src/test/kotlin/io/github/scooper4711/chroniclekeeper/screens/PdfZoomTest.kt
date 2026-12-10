package io.github.scooper4711.chroniclekeeper.screens

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PdfZoomTest {
    private val width = 400f
    private val height = 800f

    @Test
    fun theStartIsLifeSize() {
        assertEquals(1f, PdfZoom().scale)
        assertFalse(PdfZoom().isZoomed)
    }

    @Test
    fun aPinchZoomsAboutTheMiddle() {
        val zoom = PdfZoom().zoomed(2f, width, height)
        assertEquals(2f, zoom.scale)
        assertEquals(-200f, zoom.offsetX)
        assertEquals(-400f, zoom.offsetY)
        assertTrue(zoom.isZoomed)
    }

    @Test
    fun theZoomStopsAtFourTimes() {
        assertEquals(4f, PdfZoom().zoomed(10f, width, height).scale)
        assertEquals(4f, PdfZoom().zoomed(3f, width, height).zoomed(3f, width, height).scale)
    }

    @Test
    fun pinchingBelowLifeSizeReturnsToIt() {
        assertEquals(PdfZoom.RESET, PdfZoom().zoomed(2f, width, height).zoomed(0.25f, width, height))
        assertEquals(PdfZoom.RESET, PdfZoom().zoomed(0.5f, width, height))
    }

    @Test
    fun aDragMovesTheZoomedPageSideways() {
        val zoom = PdfZoom().zoomed(2f, width, height).panned(150f, width)
        assertEquals(-50f, zoom.offsetX)
    }

    @Test
    fun aDragNeverLeavesAGapAtAnEdge() {
        val zoom = PdfZoom().zoomed(2f, width, height)
        assertEquals(0f, zoom.panned(900f, width).offsetX)
        assertEquals(-400f, zoom.panned(-900f, width).offsetX)
    }

    @Test
    fun aDragDoesNothingAtLifeSize() {
        assertEquals(PdfZoom.RESET, PdfZoom().panned(100f, width))
    }

    @Test
    fun aPinchKeepsTheOffsetsInside() {
        val zoom = PdfZoom().zoomed(4f, width, height).panned(-1000f, width).zoomed(0.5f, width, height)
        assertEquals(2f, zoom.scale)
        assertTrue(zoom.offsetX >= -width && zoom.offsetX <= 0f)
        assertTrue(zoom.offsetY >= -height && zoom.offsetY <= 0f)
    }

    @Test
    fun theListScrollsAgainstTheDragInItsOwnPixels() {
        assertEquals(-30f, PdfZoom().scrollFor(30f))
        assertEquals(-15f, PdfZoom().zoomed(2f, width, height).scrollFor(30f))
    }
}
