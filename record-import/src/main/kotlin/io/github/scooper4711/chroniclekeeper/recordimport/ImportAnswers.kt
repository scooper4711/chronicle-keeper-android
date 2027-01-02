package io.github.scooper4711.chroniclekeeper.recordimport

import io.github.scooper4711.chroniclekeeper.recordfiles.FileAnswers
import kotlinx.serialization.Serializable

/**
 * What the player answered to a preview's questions, by file and line. It can be saved: the system may end the app
 * while the player looks something up in the spreadsheet. An answer that no longer fits is asked again.
 */
@Serializable
data class ImportAnswers(
    /** By `ImportFile.id`. */
    val files: Map<String, ImportFileAnswers> = emptyMap(),
    /**
     * The counted Chronicle numbers the player said are right: by character, each number with its session's key.
     * When a number has come to mean another session since, it is asked again.
     */
    val numbers: Map<String, Map<Int, String>> = emptyMap()
)

@Serializable
data class ImportFileAnswers(
    /** For a file whose headings don't say what it is. */
    val kind: FileKind? = null,
    val reading: FileAnswers = FileAnswers(),
    /** The character's number for a text in the Character column that fits none or several. */
    val characters: Map<String, String> = emptyMap(),
    /** By the spreadsheet's row number. */
    val lines: Map<Int, LineAnswer> = emptyMap()
)

@Serializable
data class LineAnswer(
    val isLeftOut: Boolean = false,
    /** It's another one, not the one the app has or another line names: a second play, or a second purchase. */
    val isAnother: Boolean = false,
    /** The number of the adventure a session's line means. */
    val adventure: String? = null,
    /** The key of the character's session that a session's line means. */
    val session: String? = null,
    /** The price of one, in copper. */
    val price: Long? = null,
    /** The key of the session it was bought after; empty for the starting gold. */
    val boughtAfter: String? = null,
    val soldAfter: String? = null
)
