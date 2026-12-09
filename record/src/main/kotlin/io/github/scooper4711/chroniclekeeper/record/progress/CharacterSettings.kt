package io.github.scooper4711.chroniclekeeper.record.progress

import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.models.Track
import io.github.scooper4711.chroniclekeeper.record.storage.SortedMapSerializer
import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import java.util.Locale
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/** What the user has told the app about a character; kept apart from what the site says. */
@Serializable
data class CharacterSettings(
    /** The track for sessions whose track can't be inferred. */
    val defaultTrack: Track = Track.Normal,
    /** The level the character began play at (1, 3, 5 or 7 in second edition campaigns); it can't change later. */
    val startingLevel: Int = 1,
    /**
     * Corrections keyed by `PlayedSession.keyWithinCharacter` and by `PlayedSession.id`, as the Apple app's saved
     * form has them; read and write them with `overrideFor` and `withOverride`. Saved in key order.
     */
    @Serializable(with = SortedMapSerializer::class)
    val overrides: Map<String, SessionOverride> = emptyMap(),
    val notes: String = "",
    /** The portrait's file name in the Portraits folder, or empty when the character has none. */
    val portraitFileName: String = "",
    /** A link to the character's sheet (Pathbuilder, Demiplane, Foundry, a PDF…), or empty. */
    val characterSheetLink: String = "",
    /**
     * The gold and purchases ledger (R5). Not part of the settings file on purpose, as in the Swift: it is saved in
     * the ledger's own file (design.md, "The ledger's storage").
     */
    @Transient
    val wealth: CharacterWealth = CharacterWealth()
) {
    /**
     * The character sheet link, trimmed, when it is a web or file address the app can open; otherwise null. The
     * scheme is read by hand: `java.net.URI` refuses a link with a space in it, which the Apple app opens.
     */
    val characterSheetURL: String?
        get() {
            val link = characterSheetLink.trim(::isBlankCharacter)
            val scheme = schemePattern.find(link)?.groupValues?.get(1)?.lowercase(Locale.ROOT)
            return if (scheme in openableSchemes) link else null
        }

    /**
     * The user's correction to a session. It is saved under both the session's key and its ID (which has the
     * character's name in it): the Apple app's saved form has both, and the port follows its logic. When the two
     * differ, the ID's wins. After those come corrections filed under the key plus a character name, in a fixed
     * order so the same one wins every time.
     */
    fun overrideFor(session: PlayedSession): SessionOverride? =
        overrides[session.id] ?: overrides[session.keyWithinCharacter] ?: olderOverride(session)

    /** These settings with the user's correction to a session saved under its key and its ID; null removes both. */
    fun withOverride(override: SessionOverride?, session: PlayedSession): CharacterSettings {
        val keys = listOf(session.keyWithinCharacter, session.id)
        val changed = if (override == null) overrides - keys.toSet() else overrides + keys.map { it to override }
        return copy(overrides = changed)
    }

    private fun olderOverride(session: PlayedSession): SessionOverride? {
        val prefix = session.keyWithinCharacter + "#"
        // Swift's min() compares Unicode scalars and Kotlin's compares UTF-16 units: the same for these keys.
        return overrides.keys.filter { it.startsWith(prefix) }.minOrNull()?.let { overrides[it] }
    }
}

private val openableSchemes = setOf("http", "https", "file")

/** A link's scheme: a letter, then letters, digits, "+", "-" or ".", up to the first colon. */
private val schemePattern = Regex("^([A-Za-z][A-Za-z0-9+.-]*):")

/** What Swift's `CharacterSet.whitespaces` holds: tab and the space separators, but no line break. */
private fun isBlankCharacter(character: Char): Boolean =
    character == '\t' || Character.getType(character) == Character.SPACE_SEPARATOR.toInt()
