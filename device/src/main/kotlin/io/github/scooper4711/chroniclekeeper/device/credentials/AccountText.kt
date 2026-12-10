package io.github.scooper4711.chroniclekeeper.device.credentials

import io.github.scooper4711.chroniclekeeper.record.networking.Credentials
import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.CharacterCodingException

/**
 * The account as the bytes that get sealed: the email address, then the password, each as a four-byte big-endian
 * length followed by that many bytes of UTF-8. Lengths, not a separator, so a password may hold any character.
 *
 * The UTF-8 is strict both ways: a string that isn't valid text (a lone surrogate) is refused rather than saved as
 * a different password, and bytes that aren't valid UTF-8 don't read.
 */
internal object AccountText {
    private const val LENGTH_BYTES = 4

    /** The bytes of `credentials`. The caller fills them with zeros once sealed. */
    fun encode(credentials: Credentials): ByteArray {
        val email = utf8(credentials.email)
        try {
            val password = utf8(credentials.password)
            try {
                val buffer = ByteBuffer.allocate(LENGTH_BYTES * 2 + email.size + password.size)
                buffer.putInt(email.size).put(email).putInt(password.size).put(password)
                return buffer.array()
            } finally {
                password.fill(0)
            }
        } finally {
            email.fill(0)
        }
    }

    /** The account in `bytes`, or null unless they are exactly two such strings of valid UTF-8. */
    fun decode(bytes: ByteArray): Credentials? {
        val buffer = ByteBuffer.wrap(bytes)
        val email = text(buffer) ?: return null
        val password = text(buffer) ?: return null
        return if (buffer.hasRemaining()) null else Credentials(email, password)
    }

    private fun utf8(text: String): ByteArray {
        // A new encoder reports bad input instead of replacing it.
        val encoded = Charsets.UTF_8.newEncoder().encode(CharBuffer.wrap(text))
        val bytes = ByteArray(encoded.remaining())
        encoded.get(bytes)
        if (encoded.hasArray()) encoded.array().fill(0)
        return bytes
    }

    private fun text(buffer: ByteBuffer): String? {
        if (buffer.remaining() < LENGTH_BYTES) return null
        val length = buffer.getInt()
        if (length < 0 || length > buffer.remaining()) return null
        val part = ByteBuffer.wrap(buffer.array(), buffer.position(), length)
        buffer.position(buffer.position() + length)
        return try {
            // A new decoder reports bad input instead of replacing it.
            Charsets.UTF_8.newDecoder().decode(part).toString()
        } catch (ignored: CharacterCodingException) {
            null
        }
    }
}
