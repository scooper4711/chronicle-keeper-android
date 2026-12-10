package io.github.scooper4711.chroniclekeeper.record.storage

import io.github.scooper4711.chroniclekeeper.record.models.LevelRange
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer

/** The format number every saved JSON file has at its top. */
class SavedFileFormatTest {
    private val levels = LevelRange(lowest = 3, highest = 7)

    private fun read(text: String): LevelRange = SavedFileFormat.decode(LevelRange.serializer(), text.toByteArray())

    private fun refusal(text: String): SavedFileError =
        assertFailsWith<SavedFileError>(text) { read(text) }

    private val content = """{"lowest": 3, "highest": 7}"""

    @Test
    fun aFileIsItsFormatNumberAndItsContentEndingInANewline() {
        val text = SavedFileFormat.encode(LevelRange.serializer(), levels)
        assertEquals(
            "{\n    \"format\": 1,\n    \"content\": {\n        \"lowest\": 3,\n        \"highest\": 7\n    }\n}\n",
            text
        )
    }

    @Test
    fun aFileReadsAsWhatWasWritten() {
        val text = SavedFileFormat.encode(LevelRange.serializer(), levels)
        assertEquals(levels, read(text))
        assertEquals(text, SavedFileFormat.encode(LevelRange.serializer(), read(text)))
    }

    @Test
    fun contentThatIsNotAnObjectIsSavedToo() {
        val text = SavedFileFormat.encode(ListSerializer(String.serializer()), listOf("a", "b"))
        assertEquals(listOf("a", "b"), SavedFileFormat.decode(ListSerializer(String.serializer()), text.toByteArray()))
    }

    @Test
    fun aHigherFormatIsRefusedAsFromANewerVersionWhateverItsContentIs() {
        for (content in listOf(content, "[1, 2]", "\"text\"", """{"lowest": 3, "newest": 1}""")) {
            val error = refusal("""{"format": 2, "content": $content}""")
            assertTrue(error.isFromNewerVersion, content)
        }
        assertTrue(refusal("""{"content": $content, "format": 99999999999}""").isFromNewerVersion)
    }

    @Test
    fun aHigherFormatIsFromANewerVersionWhateverKeysItKeepsBesideIt() {
        val newer = listOf(
            """{"format": 2, "content": $content, "checked": "sample"}""",
            """{"format": 2}""",
            """{"format": 3, "pages": [$content]}"""
        )
        for (file in newer) assertTrue(refusal(file).isFromNewerVersion, file)
    }

    @Test
    fun aFileThatIsNotTheShapeOfASavedFileCantBeRead() {
        val wrong = listOf(
            "", "nonsense", "[]", "\"text\"", "null", "{}",
            """{"format": 1}""", """{"content": $content}""",
            """{"format": 1, "content": $content, "extra": true}""",
            """{"format": "1", "content": $content}""", """{"format": 1.5, "content": $content}""",
            """{"format": true, "content": $content}""", """{"format": null, "content": $content}""",
            """{"format": 0, "content": $content}""", """{"format": -1, "content": $content}""",
            """{"format": 100000000000000000000, "content": $content}""",
            """{"format": 1, "content": null}""", """{"format": 1, "content": [3, 7]}""",
            """{"format": 1, "content": {"lowest": 3}}""",
            """{"format": 1, "content": {"lowest": 3, "highest": 7, "newest": 1}}"""
        )
        for (text in wrong) assertFalse(refusal(text).isFromNewerVersion, text)
    }

    @Test
    fun aFileThatIsNotUtf8CantBeRead() {
        val text = """{"format": 1, "content": {"lowest": 3, "highest": 7}}"""
        val bytes = text.toByteArray() + byteArrayOf(0xC3.toByte())
        val error = assertFailsWith<SavedFileError> { SavedFileFormat.decode(LevelRange.serializer(), bytes) }
        assertFalse(error.isFromNewerVersion)
    }

    @Test
    fun aRefusalNamesTheKindOfFailureAndNeverWhatTheFileSays() {
        val secret = "sample-secret-text"
        val error = refusal("""{"format": 1, "content": {"lowest": "$secret", "highest": 7}}""")
        assertEquals("it can't be read (SerializationException)", error.reason)
        assertFalse(error.message.orEmpty().contains(secret))
        assertEquals("it was saved by a newer version of the app", refusal("""{"format": 2, "content": 1}""").reason)
        assertFalse(refusal("""{"format": 1, "content": 1, "$secret": 2}""").reason.contains(secret))
    }
}
