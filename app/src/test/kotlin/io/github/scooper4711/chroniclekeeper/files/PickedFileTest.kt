package io.github.scooper4711.chroniclekeeper.files

import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

/** Reading what the user picked, with a cap. */
class PickedFileTest {
    private fun read(bytes: ByteArray, limit: Int) = PickedFile.readCapped(ByteArrayInputStream(bytes), limit)

    @Test
    fun aDocumentUnderTheLimitIsReadWhole() {
        val data = ByteArray(20_000) { it.toByte() }
        assertContentEquals(data, assertIs<PickedBytes.Bytes>(read(data, 20_000)).data)
    }

    @Test
    fun anEmptyDocumentIsEmptyBytes() {
        assertEquals(0, assertIs<PickedBytes.Bytes>(read(ByteArray(0), 10)).data.size)
    }

    @Test
    fun aDocumentOverTheLimitIsTooLarge() {
        assertEquals(PickedBytes.TooLarge, read(ByteArray(20_001), 20_000))
        assertEquals(PickedBytes.TooLarge, read(ByteArray(9), 8))
    }

    @Test
    fun aFailedReadPassesTheErrorToTheCaller() {
        val broken = object : InputStream() {
            override fun read(): Int = throw IOException("The disk is full")
        }
        assertFailsWith<IOException> { PickedFile.readCapped(broken) }
    }
}
