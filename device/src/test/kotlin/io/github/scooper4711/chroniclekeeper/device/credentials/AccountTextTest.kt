package io.github.scooper4711.chroniclekeeper.device.credentials

import io.github.scooper4711.chroniclekeeper.record.networking.Credentials
import java.nio.ByteBuffer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The plain text inside the seal: two strings, each a length and its UTF-8. Only a well-formed one reads. */
class AccountTextTest {
    @Test
    fun anAccountReadsBackAsItWasWritten() {
        val bytes = AccountText.encode(SAMPLE_ACCOUNT)
        assertEquals(4 + SAMPLE_EMAIL.length + 4 + SAMPLE_PASSWORD.length, bytes.size)
        assertEquals(SAMPLE_EMAIL.length, ByteBuffer.wrap(bytes).getInt())
        assertEquals(SAMPLE_ACCOUNT, AccountText.decode(bytes))
    }

    @Test
    fun onlyWellFormedTextReads() {
        val cases = mapOf(
            "nothing" to ByteArray(0),
            "a cut-off length" to byteArrayOf(0, 0, 1),
            "a negative length" to parts(-1),
            "a length past the end" to parts(5, "abc".toByteArray()),
            "no password" to parts(3, "abc".toByteArray()),
            "a byte after the password" to parts(1, "a".toByteArray()) + parts(1, "b".toByteArray()) + 0,
            "not UTF-8" to parts(2, byteArrayOf(0xc3.toByte(), 0x28)) + parts(0),
            "an email of bad UTF-8 then a good password" to parts(1, byteArrayOf(0xff.toByte())) + parts(0)
        )
        for ((case, bytes) in cases) {
            assertNull(AccountText.decode(bytes), case)
        }
        assertEquals(Credentials("a", ""), AccountText.decode(parts(1, "a".toByteArray()) + parts(0)))
    }

    private fun parts(length: Int, bytes: ByteArray = ByteArray(0)): ByteArray =
        ByteBuffer.allocate(4 + bytes.size).putInt(length).put(bytes).array()
}
