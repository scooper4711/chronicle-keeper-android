package io.github.scooper4711.chroniclekeeper.record.card

/**
 * A page drawn in gray on white, one byte a pixel (0 black, 255 white), with its rows from the top down as an Android
 * bitmap has them. The Swift's picture has its rows from the bottom up, as a PDF page's coordinates go.
 */
class GrayPicture(val width: Int, val height: Int, private val bytes: ByteArray) {
    init {
        require(width >= 0 && height >= 0 && bytes.size == width * height) {
            "GrayPicture: $width x $height pixels need ${width.toLong() * height} bytes, not ${bytes.size}"
        }
    }

    /**
     * The smallest rectangle, in pixels, that holds every pixel darker than `threshold`; null when there is none.
     * The bytes are unsigned: a Kotlin `Byte` is read as 0 to 255.
     */
    fun inkBounds(darkerThan: Int): CardRectangle? {
        var minX = width
        var minY = height
        var maxX = -1
        var maxY = -1
        for (row in 0 until height) {
            for (column in 0 until width) {
                if ((bytes[row * width + column].toInt() and BYTE_MASK) >= darkerThan) continue
                minX = minOf(minX, column)
                maxX = maxOf(maxX, column)
                minY = minOf(minY, row)
                maxY = maxOf(maxY, row)
            }
        }
        if (maxX < minX || maxY < minY) return null
        return CardRectangle(minX.toDouble(), minY.toDouble(), (maxX - minX + 1).toDouble(),
            (maxY - minY + 1).toDouble())
    }

    private companion object {
        const val BYTE_MASK = 0xFF
    }
}
