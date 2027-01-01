package io.github.scooper4711.chroniclekeeper.files

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What reading a picked document gave. */
sealed interface PickedBytes {
    class Bytes(val data: ByteArray) : PickedBytes

    /** The document couldn't be opened or read. */
    data object Unreadable : PickedBytes

    /** The document is larger than the app reads into memory (`PickedFile.LIMIT`). */
    data object TooLarge : PickedBytes
}

/**
 * A document the user picked (the photo picker, the document picker, the clipboard), read whole into memory. The
 * Swift reads the file with a coordinated read (`PickedFile.data`), which an iCloud file needs and a content address
 * doesn't. Every read here is off the main thread, and stops at `LIMIT`: no portrait or character sheet is near it,
 * and a picked video or archive mustn't fill the app's memory.
 */
object PickedFile {
    /** The most the app reads of one document, in bytes. */
    const val LIMIT = 32 * 1024 * 1024

    private const val CHUNK = 8 * 1024

    /** Reads `uri` off the main thread. A lost permission, a missing file and a failed read are `Unreadable`. */
    suspend fun read(resolver: ContentResolver, uri: Uri, limit: Int = LIMIT): PickedBytes =
        withContext(Dispatchers.IO) {
            try {
                resolver.openInputStream(uri)?.use { readCapped(it, limit) } ?: PickedBytes.Unreadable
            } catch (_: IOException) {
                PickedBytes.Unreadable
            } catch (_: SecurityException) {
                PickedBytes.Unreadable
            } catch (_: IllegalArgumentException) {
                // A content address the provider no longer knows.
                PickedBytes.Unreadable
            }
        }

    /** The whole stream, or `TooLarge` as soon as it holds more than `limit` bytes. */
    fun readCapped(input: InputStream, limit: Int = LIMIT): PickedBytes {
        val out = ByteArrayOutputStream()
        val chunk = ByteArray(CHUNK)
        while (true) {
            val count = input.read(chunk)
            if (count < 0) return PickedBytes.Bytes(out.toByteArray())
            if (out.size() + count > limit) return PickedBytes.TooLarge
            out.write(chunk, 0, count)
        }
    }

    /** The document's own name ("Hero.pdf"), or the last part of its address when the provider doesn't say. */
    suspend fun nameOf(resolver: ContentResolver, uri: Uri): String = withContext(Dispatchers.IO) {
        val shown = try {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        } catch (_: SecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
        shown ?: uri.lastPathSegment.orEmpty()
    }
}
