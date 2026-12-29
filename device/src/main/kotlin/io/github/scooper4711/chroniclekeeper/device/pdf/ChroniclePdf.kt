package io.github.scooper4711.chroniclekeeper.device.pdf

import io.github.scooper4711.chroniclekeeper.device.image.UprightPicture
import java.io.ByteArrayOutputStream
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Makes the one-page PDF of a photographed paper chronicle sheet (the Swift's `ChroniclePDF`, for one page). It is
 * written by hand: Android's `PdfDocument` would store the picture's pixels without the JPEG's compression, in a file
 * many times as large. Here the JPEG goes in as it is, as an image stream with the `DCTDecode` filter.
 */
object ChroniclePdf {
    /** The longer side of the page, in points: a letter-size sheet's 11 inches. The picture keeps its own shape. */
    private const val LONGER_SIDE = 792

    fun of(picture: UprightPicture): ByteArray {
        val scale = LONGER_SIDE.toDouble() / max(picture.width, picture.height)
        val width = (picture.width * scale).roundToInt()
        val height = (picture.height * scale).roundToInt()
        val drawing = "q $width 0 0 $height 0 0 cm /Im0 Do Q".toByteArray(Charsets.US_ASCII)
        return PdfFile().apply {
            add("<< /Type /Catalog /Pages 2 0 R >>")
            add("<< /Type /Pages /Kids [3 0 R] /Count 1 >>")
            add(
                "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 $width $height] " +
                    "/Resources << /XObject << /Im0 5 0 R >> >> /Contents 4 0 R >>"
            )
            addStream("", drawing)
            addStream(
                "/Type /XObject /Subtype /Image /Width ${picture.width} /Height ${picture.height} " +
                    "/ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /DCTDecode ",
                picture.jpeg
            )
        }.finished()
    }

    /** The file as it is written: objects numbered from 1, then the table a reader finds them by. */
    private class PdfFile {
        private val out = ByteArrayOutputStream()
        private val offsets = mutableListOf<Int>()

        init {
            write("%PDF-1.4\n")
        }

        fun add(body: String) {
            begin()
            write("$body\nendobj\n")
        }

        fun addStream(entries: String, data: ByteArray) {
            begin()
            write("<< $entries/Length ${data.size} >>\nstream\n")
            out.write(data, 0, data.size)
            write("\nendstream\nendobj\n")
        }

        /** The whole file. The first object is the catalog. */
        fun finished(): ByteArray {
            val tableAt = out.size()
            write("xref\n0 ${offsets.size + 1}\n0000000000 65535 f \n")
            for (offset in offsets) write(String.format(Locale.ROOT, "%010d 00000 n \n", offset))
            write("trailer\n<< /Size ${offsets.size + 1} /Root 1 0 R >>\nstartxref\n$tableAt\n%%EOF\n")
            return out.toByteArray()
        }

        private fun begin() {
            offsets += out.size()
            write("${offsets.size} 0 obj\n")
        }

        private fun write(text: String) {
            val bytes = text.toByteArray(Charsets.US_ASCII)
            out.write(bytes, 0, bytes.size)
        }
    }
}
