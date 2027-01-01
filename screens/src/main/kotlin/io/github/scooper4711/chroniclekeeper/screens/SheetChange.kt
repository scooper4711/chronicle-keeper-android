package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.storage.PortraitError
import io.github.scooper4711.chroniclekeeper.record.storage.RepositoryError
import io.github.scooper4711.tabletopkit.files.StorageError

/**
 * What the user asked to do to a character's sheet file, while they are asked whether it replaces or removes the one
 * kept (`CharacterSheetChange`). The Swift also has a link that was dropped on the row; Android has no drops.
 */
sealed interface SheetChange {
    val title: String
    val button: String

    /** Keeps a file the user chose in place of the one kept: its name and bytes, read already. */
    class Attach(val name: String, val data: ByteArray) : SheetChange {
        override val title: String
            get() = REPLACE_TITLE
        override val button: String
            get() = REPLACE_BUTTON
    }

    data object Remove : SheetChange {
        override val title: String
            get() = REMOVE_TITLE
        override val button: String
            get() = REMOVE_BUTTON
    }

    companion object {
        const val REPLACE_TITLE = "Replace the Character Sheet?"
        const val REPLACE_BUTTON = "Replace"
        const val REMOVE_TITLE = "Remove the Character Sheet?"
        const val REMOVE_BUTTON = "Remove"
    }
}

/** A change to a character's sheet that waits for the user's yes. */
data class PendingSheetChange(val characterId: String, val change: SheetChange)

/** What goes wrong with what the user picked or opens, which the status bar says as it says any failed change. */
enum class PageFailure(private val operation: String, private val failure: String) {
    /** The portrait's bytes can't be read from the picked document. */
    PictureUnreadable("Reading the portrait", "the picture couldn't be opened"),

    /** The portrait's bytes are no image (`PortraitStore.save` in the Swift); the name is the character's number. */
    NotAnImage("Saving the portrait for", "the file isn't an image"),

    /** The picked sheet couldn't be read (`PickedFileError`, minus the iCloud advice). */
    SheetUnreadable("Reading the character sheet", "the file couldn't be opened"),

    /** The picture of a paper sheet couldn't be read, or made into a PDF. */
    PictureNotKept("Keeping the chronicle sheet", "the picture couldn't be made into a PDF"),

    /** No camera app answered the request for a picture of a paper sheet. */
    NoCamera("Taking the picture of the chronicle sheet", "no camera app answered"),

    /** The file picked for a session's chronicle sheet isn't a PDF. */
    NotAPdf("Keeping the chronicle sheet", "the file isn't a PDF"),

    /** The picked file is larger than the app reads into memory. */
    TooLarge("Reading the file", "it is too large to keep"),

    /** The file picked for a sheet is neither a PDF nor a Foundry export. */
    NotASheet("Keeping the character sheet", "it is neither a PDF nor a Foundry export (JSON)"),

    /** No app on the device opens web links. */
    NoBrowser("Opening the character sheet", "no app on this device opens web links"),

    /** The sheet file can't be handed to another app: no app takes it, or it is outside the shared folders. */
    NotHandedOn("Sharing the character sheet", "the file can't be handed on"),

    /** A session's chronicle sheet can't be handed to another app. */
    ChronicleNotHandedOn("Sharing the chronicle sheet", "the file can't be handed on"),

    /** A boon's PDF can't be shared or printed: no app takes it, or the print system refuses it. */
    BoonNotHandedOn("Sharing the boon's PDF", "the file can't be handed on");

    /** The error for the file called `name`, worded as the Swift's: "<operation> <name> failed: <failure>". */
    fun error(name: String = ""): StorageError {
        val operation = "$operation $name".trimEnd()
        return when (this) {
            PictureUnreadable, NotAnImage -> PortraitError(operation, failure)
            SheetUnreadable, TooLarge, NotASheet, NotAPdf, NoBrowser, NotHandedOn, ChronicleNotHandedOn,
            BoonNotHandedOn, PictureNotKept, NoCamera ->
                RepositoryError(operation, failure)
        }
    }
}
