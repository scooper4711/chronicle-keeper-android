package io.github.scooper4711.chroniclekeeper.device.card

import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import java.io.ByteArrayOutputStream

/** Letter pages like paizo.com's, made for the trimmer's tests: a card's worth of ink, the rest white. */
object CardPdfs {
    const val PAGE_WIDTH = 612
    const val PAGE_HEIGHT = 792

    /** The Swift test's ink, 252 x 135 points, in points from the page's top left corner. */
    val sampleInk = RectF(63f, 17f, 63f + 252f, 17f + 135f)

    /** A Letter page with `ink` filled gray (0.3, as the Swift test fills it), or none for a blank page. */
    fun letterPageWithCard(ink: RectF?): ByteArray {
        val document = PdfDocument()
        try {
            val page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create())
            if (ink != null) page.canvas.drawRect(ink, Paint().apply { color = Color.rgb(77, 77, 77) })
            document.finishPage(page)
            return ByteArrayOutputStream().also { document.writeTo(it) }.toByteArray()
        } finally {
            document.close()
        }
    }

    /** A PDF with a page tree and no page in it, written by hand: `PdfDocument` writes none without a page. */
    fun noPages(): ByteArray = pdfOf(
        listOf("<< /Type /Catalog /Pages 2 0 R >>", "<< /Type /Pages /Kids [] /Count 0 >>")
    ).toByteArray(Charsets.US_ASCII)

    /**
     * A one-page PDF written by hand whose media box starts at (100, 200) instead of (0, 0), which `PdfDocument`
     * can't make. The page fills a gray rectangle of `ink`, given in points from the box's top left corner.
     */
    fun pageWhoseBoxDoesNotStartAtZero(ink: RectF): ByteArray {
        val (left, bottom) = 100 to 200
        // PDF coordinates go bottom up from the page's own origin, which the box moves to (100, 200).
        val x = left + ink.left
        val y = bottom + (PAGE_HEIGHT - ink.bottom)
        val content = "0.3 g ${x.toInt()} ${y.toInt()} ${ink.width().toInt()} ${ink.height().toInt()} re f"
        val box = "[$left $bottom ${left + PAGE_WIDTH} ${bottom + PAGE_HEIGHT}]"
        val objects = listOf(
            "<< /Type /Catalog /Pages 2 0 R >>",
            "<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
            "<< /Type /Page /Parent 2 0 R /MediaBox $box /Contents 4 0 R /Resources << >> >>",
            "<< /Length ${content.length} >>\nstream\n$content\nendstream"
        )
        return pdfOf(objects).toByteArray(Charsets.US_ASCII)
    }

    /** The objects as a PDF file, with the cross reference table the offsets of each object give. */
    private fun pdfOf(objects: List<String>): String {
        val file = StringBuilder("%PDF-1.4\n")
        val offsets = objects.mapIndexed { index, body ->
            file.length.also { file.append("${index + 1} 0 obj\n$body\nendobj\n") }
        }
        val tableAt = file.length
        file.append("xref\n0 ${objects.size + 1}\n0000000000 65535 f \n")
        for (offset in offsets) file.append("%010d 00000 n \n".format(offset))
        file.append("trailer\n<< /Size ${objects.size + 1} /Root 1 0 R >>\nstartxref\n$tableAt\n%%EOF\n")
        return file.toString()
    }
}
