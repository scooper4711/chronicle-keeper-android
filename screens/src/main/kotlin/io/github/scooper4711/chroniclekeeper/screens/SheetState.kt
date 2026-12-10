package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.parsing.PageText
import io.github.scooper4711.chroniclekeeper.record.storage.CharacterSheetFile
import io.github.scooper4711.chroniclekeeper.record.storage.CharacterSheetSite
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * The character's sheet (R3.3, #82): a link or a file, whichever was given last (`CharacterSheetRow`). Empty, it
 * takes a pasted link or a chosen file; a link shows its site, a file its name, kind and the day it was added.
 */
sealed interface SheetState {
    /** What the header's button says (`CharacterSheet.headerTitle`); null where there is nothing to open or share. */
    val headerTitle: String?
        get() = null

    /** Nothing opens yet, or the link isn't one the app can read: `link` is what the field shows. */
    data class Empty(val link: String) : SheetState

    /**
     * A link the row shows by its site. `canOpen` is false for one that isn't a web link: a `file:` or `content:`
     * address the user pasted must not be opened (see `SheetLinks`).
     */
    data class Link(val address: String, val site: String, val canOpen: Boolean) : SheetState {
        override val headerTitle: String?
            get() = if (canOpen) OPEN_TITLE else null
    }

    /** A file kept in the chronicle library. */
    data class Stored(val file: CharacterSheetFile) : SheetState {
        override val headerTitle: String
            get() = if (file.kind == CharacterSheetFile.Kind.FoundryExport) SHARE_TITLE else OPEN_TITLE
    }

    companion object {
        const val OPEN_TITLE = "Open Character Sheet"
        const val SHARE_TITLE = "Share Character Sheet"

        /**
         * The sheet of a character: its file, or else its link. `address` is `CharacterSettings.characterSheetURL`
         * (null for a link of a scheme the app doesn't read) and `typed` the link as it was typed.
         */
        fun of(address: String?, typed: String, file: CharacterSheetFile?): SheetState = when {
            file != null -> Stored(file)
            address != null -> Link(address, CharacterSheetSite.name(address), SheetLinks.canOpen(address))
            else -> Empty(typed)
        }
    }
}

/** Which links the row opens in a browser. */
object SheetLinks {
    /** What the row says in place of Open for a link that isn't a web link. */
    const val CANT_OPEN = "This link can't be opened: only web links (http or https) are."

    /** Whether the link is a web address: `http` or `https`, in any case, and nothing else. */
    fun canOpen(link: String): Boolean {
        val scheme = PageText.trimmedOfSpaces(link).substringBefore(':', missingDelimiterValue = "")
        return scheme.equals("http", ignoreCase = true) || scheme.equals("https", ignoreCase = true)
    }
}

/** The words for a character's sheet file (`CharacterSheetText`). */
object CharacterSheetText {
    /** What a PDF is shared as, and what a Foundry export is. */
    fun mimeType(kind: CharacterSheetFile.Kind): String =
        if (kind == CharacterSheetFile.Kind.Pdf) "application/pdf" else "application/json"

    /**
     * "Foundry export · added Dec 7, 2026". The day is in `day`'s style: the abbreviated date of the user's locale
     * and time zone unless a test or the app gives another.
     */
    fun caption(file: CharacterSheetFile, day: DateTimeFormatter = abbreviatedDay()): String {
        val added = file.addedAt ?: return file.kind.displayName
        return "${file.kind.displayName} \u00B7 added ${day.format(added)}"
    }

    /** What a replacement or a removal removes. The Swift adds "and from iCloud Drive", which Android has none of. */
    fun replacedFile(file: CharacterSheetFile, day: DateTimeFormatter = abbreviatedDay()): String =
        "${file.name} (${caption(file, day)}) will be removed from the app."

    private fun abbreviatedDay(): DateTimeFormatter =
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.getDefault())
            .withZone(ZoneId.systemDefault())
}
