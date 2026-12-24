package io.github.scooper4711.chroniclekeeper.record.storage

import io.github.scooper4711.tabletopkit.files.StorageError
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/**
 * Why a saved file was refused: it was written by a newer version of the app, or it can't be read. The reason is a
 * fixed text, never the text of the exception behind it, which can hold what the file says.
 */
class SavedFileError(val isFromNewerVersion: Boolean, val reason: String) : Exception(reason)

/**
 * The shape of every saved JSON file: `{"format": 1, "content": { ... }}`, where the content is the saved type as
 * `SavedFormat.json` writes it. The number says which version of the app's file layout wrote it, so that a build can
 * tell a file from a newer build, which it must not touch, from a damaged one.
 *
 * A file is pretty-printed by `SavedFormat.json` and ends in a newline.
 */
object SavedFileFormat {
    /** The format this build writes and the newest it reads. */
    const val CURRENT = 1

    private const val FORMAT = "format"
    private const val CONTENT = "content"

    fun <T> encode(serializer: KSerializer<T>, value: T): String {
        val file = buildJsonObject {
            put(FORMAT, CURRENT)
            put(CONTENT, SavedFormat.json.encodeToJsonElement(serializer, value))
        }
        return SavedFormat.json.encodeToString(JsonElement.serializer(), file) + "\n"
    }

    /**
     * Reads a file's bytes. Text that isn't UTF-8 or JSON, anything but an object with exactly the keys `format` and
     * `content`, a `format` that isn't a whole number from 1, and content `SavedFormat.json` refuses are all "can't
     * be read"; a `format` higher than `CURRENT` is "from a newer version".
     *
     * The format is read before anything else is asked of the file: a newer version may keep other keys beside
     * these two, or other content, and its file is still "from a newer version", never "can't be read".
     */
    fun <T> decode(serializer: KSerializer<T>, bytes: ByteArray): T {
        val file = parse(text(bytes))
        if (formatOf(file) > CURRENT) throw SavedFileError(true, "it was saved by a newer version of the app")
        if (file.keys != setOf(FORMAT, CONTENT)) throw notASavedFile()
        return try {
            SavedFormat.json.decodeFromJsonElement(serializer, file.getValue(CONTENT))
        } catch (error: IllegalArgumentException) {
            throw unreadable(error)
        }
    }

    private fun text(bytes: ByteArray): String {
        val decoder = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
        return try {
            decoder.decode(ByteBuffer.wrap(bytes)).toString()
        } catch (error: CharacterCodingException) {
            throw unreadable(error)
        }
    }

    private fun parse(text: String): JsonObject {
        val element = try {
            SavedFormat.json.parseToJsonElement(text)
        } catch (error: IllegalArgumentException) {
            throw unreadable(error)
        }
        return element as? JsonObject ?: throw notASavedFile()
    }

    private fun formatOf(file: JsonObject): Long {
        val format = (file[FORMAT] ?: throw notASavedFile()) as? JsonPrimitive
        val number = if (format == null || format.isString) null else format.longOrNull
        if (number == null || number < 1) throw SavedFileError(false, "its format number isn't a whole number from 1")
        return number
    }

    private fun notASavedFile() = SavedFileError(false, "it isn't a saved file of this app")

    /** The library's own subclasses of `SerializationException` come and go, so they are all named as their parent. */
    private fun unreadable(error: Exception): SavedFileError {
        val kind = if (error is SerializationException) SerializationException::class.java else error.javaClass
        return SavedFileError(false, StorageError.describe("it can't be read", kind))
    }
}
