package io.github.scooper4711.chroniclekeeper.device.card

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import io.github.scooper4711.chroniclekeeper.record.card.CardRectangle
import io.github.scooper4711.chroniclekeeper.record.card.GrayPicture
import java.io.ByteArrayOutputStream
import kotlin.math.ceil
import kotlin.math.roundToInt

/** What `CardTrimmer` draws: the page in gray, to look for ink in, and the card's region on a new PDF page. */
internal object CardDrawing {
    /** Pixels a side of the card's picture: the Swift's `CardPicture` size, so the card stays sharp drawn large. */
    const val PICTURE_WIDTH = 1400

    /**
     * `page` drawn in gray on white, `scale` pixels to the point, with its rows from the top down as a bitmap has them
     * (the Swift's rows go from the bottom up, so it turns its picture over; here nothing is turned).
     */
    fun grayPicture(page: PdfRenderer.Page, scale: Double): GrayPicture {
        val width = ceil(page.width * scale).toInt()
        val height = ceil(page.height * scale).toInt()
        val bitmap = whiteBitmap(width, height)
        try {
            // The renderer fits the page to the whole bitmap, which is the page at exactly `scale`.
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
            val pixels = IntArray(width * height)
            bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
            return GrayPicture(width, height, ByteArray(pixels.size) { luminance(pixels[it]) })
        } finally {
            bitmap.recycle()
        }
    }

    /** The one-page PDF, `card`'s size in points, with `card`'s region of the first page drawn on it. */
    fun pdfOf(renderer: PdfRenderer, card: CardRectangle): ByteArray {
        val picture = cardPicture(renderer, card)
        val document = PdfDocument()
        try {
            val pageWidth = maxOf(1, card.width.roundToInt())
            val pageHeight = maxOf(1, card.height.roundToInt())
            val page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create())
            val smooth = Paint().apply { isFilterBitmap = true }
            page.canvas.drawBitmap(picture, null, Rect(0, 0, pageWidth, pageHeight), smooth)
            document.finishPage(page)
            return ByteArrayOutputStream().also { document.writeTo(it) }.toByteArray()
        } finally {
            picture.recycle()
            document.close()
        }
    }

    /**
     * The card's region of the first page, `PICTURE_WIDTH` pixels wide. The matrix moves the region's top left corner
     * to the bitmap's and scales it to the bitmap's width; the renderer applies it to the page drawn at a pixel to the
     * point, from the page's own top left corner.
     */
    private fun cardPicture(renderer: PdfRenderer, card: CardRectangle): Bitmap {
        val scale = PICTURE_WIDTH / card.width.toFloat()
        val height = maxOf(1, (card.height * scale).roundToInt())
        val bitmap = whiteBitmap(PICTURE_WIDTH, height)
        val matrix = Matrix().apply {
            postTranslate(-card.x.toFloat(), -card.y.toFloat())
            postScale(scale, scale)
        }
        try {
            renderer.openPage(0).use { it.render(bitmap, null, matrix, PdfRenderer.Page.RENDER_MODE_FOR_PRINT) }
            return bitmap
        } catch (error: Exception) {
            bitmap.recycle()
            throw error
        }
    }

    /** The renderer draws on transparency, so the page needs its white first. */
    private fun whiteBitmap(width: Int, height: Int): Bitmap =
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { it.eraseColor(Color.WHITE) }

    private fun luminance(pixel: Int): Byte {
        val weighted = Color.red(pixel) * RED + Color.green(pixel) * GREEN + Color.blue(pixel) * BLUE
        return (weighted / WEIGHTS).toByte()
    }

    private const val RED = 299
    private const val GREEN = 587
    private const val BLUE = 114
    private const val WEIGHTS = 1000
}
