package io.github.scooper4711.chroniclekeeper.device.pdf

import android.graphics.Canvas
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import io.github.scooper4711.chroniclekeeper.record.models.Boon
import java.io.ByteArrayOutputStream

/**
 * The demo account's one-page PDFs: the Swift's `DemoBoons.pdf(title:text:)` and `DemoBoons.page`, drawn with
 * Android's `PdfDocument` in place of CoreGraphics and CoreText. A letter-sized page, the text in an 18-point sans
 * serif inside an inch of margin, cut off at the bottom margin as the Swift's text frame cuts it, except that the
 * last line (the demo note) is always kept: a text too tall for the page loses its own lines above the note instead.
 */
object DemoPdf {
    /** A US letter page in points, as the Swift's media box. */
    private const val PAGE_WIDTH = 612
    private const val PAGE_HEIGHT = 792
    private const val MARGIN = 72f
    private const val FONT_SIZE = 18f

    /** A demo boon's page (`DemoBoons.Source`). */
    fun boon(boon: Boon): ByteArray = page(DemoPdfText.boon(boon.name, boon.summary))

    /** A one-page PDF of `text`, wrapped at the margins. */
    fun page(text: String): ByteArray {
        val document = PdfDocument()
        try {
            val page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create())
            draw(text, page)
            document.finishPage(page)
            return ByteArrayOutputStream().also(document::writeTo).toByteArray()
        } finally {
            document.close()
        }
    }

    private fun draw(text: String, page: PdfDocument.Page) {
        val canvas = page.canvas
        val available = PAGE_HEIGHT - 2 * MARGIN
        canvas.save()
        canvas.translate(MARGIN, MARGIN)
        val whole = layout(text)
        if (whole.height <= available) {
            canvas.clipRect(0f, 0f, whole.width.toFloat(), available)
            whole.draw(canvas)
        } else {
            drawWithNote(text, available, canvas)
        }
        canvas.restore()
    }

    /** The text is too tall: the note stays at the bottom margin and the text above it is cut off instead. */
    private fun drawWithNote(text: String, available: Float, canvas: Canvas) {
        val note = layout(DemoPdfText.note(text))
        val noteTop = DemoPdfText.noteTop(note.height.toFloat(), available)
        canvas.save()
        canvas.clipRect(0f, 0f, note.width.toFloat(), noteTop)
        layout(DemoPdfText.aboveNote(text)).draw(canvas)
        canvas.restore()
        canvas.translate(0f, noteTop)
        note.draw(canvas)
    }

    private fun layout(text: String): StaticLayout {
        val paint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
            textSize = FONT_SIZE
            typeface = Typeface.SANS_SERIF
        }
        val width = (PAGE_WIDTH - 2 * MARGIN).toInt()
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .build()
    }
}
