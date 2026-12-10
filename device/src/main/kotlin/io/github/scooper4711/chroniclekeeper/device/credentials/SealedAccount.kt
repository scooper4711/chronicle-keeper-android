package io.github.scooper4711.chroniclekeeper.device.credentials

import io.github.scooper4711.chroniclekeeper.record.networking.Credentials
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec

/**
 * The sealed file's layout, version 1:
 *
 * - byte 0: the layout's version, 1;
 * - byte 1: the IV's length, 12;
 * - bytes 2 to 13: the IV, made by the cipher for this save;
 * - the rest: the account (see `AccountText`) sealed with AES-256-GCM, followed by its 16-byte tag.
 *
 * The associated data is `PURPOSE` followed by bytes 0 and 1, so a file sealed for something else, or with another
 * layout, doesn't open even under the same key. The IV is covered by the tag through GCM itself.
 *
 * A version byte and a length byte cost two bytes and let a later layout (another cipher, another IV size) be told
 * from this one without guessing; a file of a version this one doesn't know is unreadable, not an error.
 */
internal object SealedAccount {
    const val VERSION: Byte = 1
    const val IV_LENGTH = 12
    const val TAG_BITS = 128

    /** Far more than any account needs; a larger file isn't one of ours and isn't read into memory. */
    const val LARGEST_FILE = 64 * 1024L

    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val HEADER_LENGTH = 2
    private const val TAG_LENGTH = TAG_BITS / Byte.SIZE_BITS

    /** The first part of the associated data; the header follows it. */
    val PURPOSE = "io.github.scooper4711.chroniclekeeper: paizo.com account\u0000".toByteArray(Charsets.US_ASCII)

    /** The file's bytes for `credentials`. Throws whatever the cipher or the key's source throws. */
    fun seal(credentials: Credentials, source: CredentialKey): ByteArray {
        val plain = AccountText.encode(credentials)
        try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            // No IV of ours: a Keystore key refuses one, and the cipher makes a fresh random one for each save.
            cipher.init(Cipher.ENCRYPT_MODE, source.key())
            val iv = checkNotNull(cipher.iv) { "Sealing the account gave no IV" }
            check(iv.size == IV_LENGTH) { "Sealing the account gave an IV of another length" }
            val header = byteArrayOf(VERSION, IV_LENGTH.toByte())
            cipher.updateAAD(associatedData(header))
            return header + iv + cipher.doFinal(plain)
        } finally {
            plain.fill(0)
        }
    }

    /**
     * The account in `bytes`, or null when they are not a file of this layout. A file of this layout that doesn't
     * open (a changed byte, another key) throws the cipher's exception; the store turns that into null too. The key
     * is asked for only once the layout is right.
     */
    fun open(bytes: ByteArray, source: CredentialKey): Credentials? {
        if (bytes.size < HEADER_LENGTH + IV_LENGTH + TAG_LENGTH) return null
        if (bytes[0] != VERSION || bytes[1].toInt() != IV_LENGTH) return null
        val iv = bytes.copyOfRange(HEADER_LENGTH, HEADER_LENGTH + IV_LENGTH)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, source.key(), GCMParameterSpec(TAG_BITS, iv))
        cipher.updateAAD(associatedData(bytes.copyOfRange(0, HEADER_LENGTH)))
        val start = HEADER_LENGTH + IV_LENGTH
        val plain = cipher.doFinal(bytes, start, bytes.size - start)
        try {
            return AccountText.decode(plain)
        } finally {
            plain.fill(0)
        }
    }

    private fun associatedData(header: ByteArray): ByteArray = PURPOSE + header
}
