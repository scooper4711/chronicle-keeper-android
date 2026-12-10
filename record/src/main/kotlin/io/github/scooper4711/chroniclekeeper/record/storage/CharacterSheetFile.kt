package io.github.scooper4711.chroniclekeeper.record.storage

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.attribute.BasicFileAttributes
import java.time.Instant
import java.util.Locale

/**
 * A character sheet kept as a file (R3.3, #82): a PDF, or a Foundry VTT export in JSON. A file is a snapshot of the
 * character, so it shows when it was added. Chronicle Keeper is the record: it never takes its data from the file.
 */
data class CharacterSheetFile(
    /** Where it is. */
    val file: File,
    val kind: Kind,
    /** When it was added; null when the file doesn't say. */
    val addedAt: Instant?
) {
    enum class Kind(val displayName: String) {
        Pdf("PDF"),
        FoundryExport("Foundry export");

        companion object {
            /** What a file of this name is, by its extension; null for any other file. */
            fun of(fileName: String): Kind? = when (extensionOf(fileName).lowercase(Locale.ROOT)) {
                "pdf" -> Pdf
                "json" -> FoundryExport
                else -> null
            }

            /** Foundation's `pathExtension`: after the last dot of the last component, none for ".name" or "name.". */
            private fun extensionOf(fileName: String): String {
                val component = fileName.trimEnd('/').substringAfterLast('/')
                val dot = component.lastIndexOf('.')
                return if (dot <= 0) "" else component.substring(dot + 1)
            }
        }
    }

    val name: String get() = file.name

    companion object {
        /**
         * The file added last; of those added at the same moment (or with no date, which counts as the distant past)
         * the one whose name comes first. Swift's `max` by (added, then the other's name).
         */
        internal fun lastAdded(files: List<CharacterSheetFile>): CharacterSheetFile? {
            val byAddition = Comparator<CharacterSheetFile> { a, b ->
                val byTime = (a.addedAt ?: Instant.MIN).compareTo(b.addedAt ?: Instant.MIN)
                if (byTime != 0) byTime else b.name.compareTo(a.name)
            }
            return files.maxWithOrNull(byAddition)
        }
    }
}

/**
 * A character sheet link's site, as the row names it: "Pathbuilder", "Demiplane", or the site's own address. The link
 * is text, as everywhere in this port (`java.net.URI` refuses a link with a space in it).
 */
object CharacterSheetSite {
    fun name(link: String): String {
        val host = hostOf(link).lowercase(Locale.ROOT).replace("www.", "")
        return when {
            "pathbuilder" in host -> "Pathbuilder"
            "demiplane" in host -> "Demiplane"
            "forge-vtt" in host || "foundry" in host -> "Foundry"
            host.isEmpty() -> link.substringBefore('?').substringBefore('#').trimEnd('/').substringAfterLast('/')
            else -> host
        }
    }

    /** What follows "scheme://" up to the next "/", "?" or "#", without any user name before an "@" or port. */
    private fun hostOf(link: String): String {
        if ("://" !in link) return ""
        val authority = link.substringAfter("://").takeWhile { it != '/' && it != '?' && it != '#' }
        return authority.substringAfterLast('@').substringBefore(':')
    }
}

/**
 * Each character's sheet file, in a folder of its own beside the character's chronicle sheets:
 * "123456-2001/Character Sheet/<its name>". The file itself is the record, so an older version of the app, which saves
 * the character's settings without knowing of it, can't erase it.
 */
fun ChronicleLibrary.characterSheetFolder(characterNumber: String): File =
    File(File(folder, DocumentFileName.of(characterNumber)), CHARACTER_SHEET_FOLDER)

/**
 * The character's sheet file; null when it has none. Of several, as when two files were each added, the one added
 * last; of those added at the same moment, the one whose name comes first.
 */
fun ChronicleLibrary.characterSheet(characterNumber: String): CharacterSheetFile? {
    val sheetFolder = characterSheetFolder(characterNumber)
    val files = ChronicleLibrary.contents(sheetFolder).mapNotNull { item ->
        val kind = CharacterSheetFile.Kind.of(item.name) ?: return@mapNotNull null
        CharacterSheetFile(File(sheetFolder, item.name), kind, creationOf(item))
    }
    return CharacterSheetFile.lastAdded(files)
}

/**
 * Keeps a file as the character's sheet, in place of the one it had. Throws for a file that is neither a PDF nor a
 * JSON export.
 */
fun ChronicleLibrary.saveCharacterSheet(data: ByteArray, name: String, characterNumber: String): CharacterSheetFile {
    val operation = "Keeping the character sheet $name"
    val kind = CharacterSheetFile.Kind.of(name)
        ?: throw RepositoryError(operation, "it is neither a PDF nor a Foundry export (JSON)")
    val sheetFolder = characterSheetFolder(characterNumber)
    val file = File(sheetFolder, sheetFileName(name))
    try {
        AtomicFile.write(file, data)
    } catch (error: IOException) {
        throw RepositoryError(operation, StorageError.describe("the file can't be written", error))
    }
    for (item in ChronicleLibrary.contents(sheetFolder).filter { it.name != file.name }) item.delete()
    return CharacterSheetFile(file, kind, clock.instant())
}

/** Removes the character's sheet file, if it has one. */
fun ChronicleLibrary.removeCharacterSheet(characterNumber: String) {
    val sheetFolder = characterSheetFolder(characterNumber)
    if (!sheetFolder.exists()) return
    if (!sheetFolder.deleteRecursively()) {
        throw RepositoryError("Removing the character sheet", "the folder can't be removed")
    }
}

private const val CHARACTER_SHEET_FOLDER = "Character Sheet"

/**
 * The name a sheet is kept under. A name too long for a file is cut in its stem, so the extension stays: without it
 * the file would not be found as a sheet again. The Swift cuts the whole name.
 */
private fun sheetFileName(name: String): String {
    val cleaned = DocumentFileName.of(name)
    if (CharacterSheetFile.Kind.of(cleaned) != null) return cleaned
    val extension = "." + name.substringAfterLast('.')
    val room = DocumentFileName.LONGEST - extension.length
    return cleaned.substring(0, cleaned.offsetByCodePoints(0, room)) + extension
}

private fun creationOf(file: File): Instant? =
    try {
        Files.readAttributes(file.toPath(), BasicFileAttributes::class.java).creationTime().toInstant()
    } catch (error: IOException) {
        null
    }
