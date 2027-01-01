package io.github.scooper4711.chroniclekeeper.device.pdf

/** PDFs written by hand, for what Android's own `PdfDocument` can't make. */
object HandMadePdf {
    /** One empty page whose media box goes from 0 0 to `corner`, which needn't make sense: "612 792", "0 0". */
    fun pageOfSize(corner: String): ByteArray = of(
        listOf(
            "<< /Type /Catalog /Pages 2 0 R >>",
            "<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 $corner] /Resources << >> >>"
        )
    )

    /** The objects as a PDF file, with the cross reference table the offsets of each object give. */
    fun of(objects: List<String>): ByteArray {
        val file = StringBuilder("%PDF-1.4\n")
        val offsets = objects.mapIndexed { index, body ->
            file.length.also { file.append("${index + 1} 0 obj\n$body\nendobj\n") }
        }
        val tableAt = file.length
        file.append("xref\n0 ${objects.size + 1}\n0000000000 65535 f \n")
        for (offset in offsets) file.append("%010d 00000 n \n".format(offset))
        file.append("trailer\n<< /Size ${objects.size + 1} /Root 1 0 R >>\nstartxref\n$tableAt\n%%EOF\n")
        return file.toString().toByteArray(Charsets.US_ASCII)
    }
}
