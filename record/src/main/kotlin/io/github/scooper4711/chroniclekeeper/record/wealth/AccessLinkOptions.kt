package io.github.scooper4711.chroniclekeeper.record.wealth

import io.github.scooper4711.chroniclekeeper.record.parsing.PageText
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import java.time.Instant

/** One boon or Chronicle Sheet a purchase can be linked to. */
data class AccessLinkOption(
    val link: AccessLink,
    /** The boon's name, or the adventure's title with its levels. */
    val title: String,
    /**
     * When a Chronicle Sheet's session was played, which tells two sessions of one adventure apart; null for a boon
     * and for a session without a date.
     */
    val day: Instant?,
    /** The purchases linked to it already. */
    val uses: List<AccessLinkUse>
) {
    val id: String
        get() = link.key

    /** Whether choosing it takes it from another purchase: a boon covers one purchase, a Chronicle Sheet any number. */
    val isTaken: Boolean
        get() = link.kind == AccessLink.Kind.Boon && uses.isNotEmpty()

    /** What to ask before a boon is taken from the purchase it covers now. */
    fun moveQuestion(to: Purchase): String =
        "$title is linked to ${uses.summary}. A boon covers one purchase. Move it to ${to.name}?"
}

/** One character's boons or Chronicle Sheets. */
data class AccessLinkGroup(
    val characterNumber: String,
    val characterName: String,
    val options: List<AccessLinkOption>
) {
    val id: String
        get() = characterNumber
}

/**
 * What a purchase can be linked to (R5.10): the boons, or the Chronicle Sheets, of the characters in the buyer's
 * campaign, the buyer's own first and the others by name. A boon may be claimed by one character and used by
 * another, so the others' are offered too; another campaign's never are.
 */
class AccessLinkOptions(roster: CharacterRoster, buyer: CharacterRecord, kind: AccessLink.Kind) {
    /** Each character that has any, the buyer first. */
    val groups: List<AccessLinkGroup>

    init {
        val index = AccessLinkIndex(roster.characters)
        // Swift's tuple comparison of Strings is by Unicode scalar, Kotlin's by UTF-16 unit: the same for BMP text.
        val others = roster.characters(buyer.campaign).filter { it.id != buyer.id }
            .sortedWith(compareBy({ it.name }, { it.id }))
        groups = (listOf(buyer) + others).map { character ->
            val options = when (kind) {
                AccessLink.Kind.Boon -> boons(character, roster, index)
                AccessLink.Kind.Chronicle -> chronicles(character, index)
                else -> emptyList()
            }
            AccessLinkGroup(character.id, character.name, options)
        }.filter { it.options.isNotEmpty() }
    }

    /**
     * The groups narrowed to what the text names: a character's name keeps all of theirs, otherwise only the titles
     * that hold it. Empty text keeps everything. The match ignores case by character (`ignoreCase`), where the Swift's
     * `localizedCaseInsensitiveContains` also follows the device's locale.
     */
    fun groups(matching: String): List<AccessLinkGroup> {
        val wanted = PageText.trimmedOfSpaces(matching)
        if (wanted.isEmpty()) return groups
        return groups.mapNotNull { group ->
            if (group.characterName.contains(wanted, ignoreCase = true)) return@mapNotNull group
            val options = group.options.filter { it.title.contains(wanted, ignoreCase = true) }
            if (options.isEmpty()) null else AccessLinkGroup(group.characterNumber, group.characterName, options)
        }
    }

    private fun boons(
        character: CharacterRecord,
        roster: CharacterRoster,
        index: AccessLinkIndex
    ): List<AccessLinkOption> = roster.boons(character.id).map { boon ->
        val link = AccessLink(boon)
        AccessLinkOption(link, boon.name, null, index.uses(link))
    }

    /** Newest first, as the adventures table lists them, without duplicate credits, which give no access (R5.12). */
    private fun chronicles(character: CharacterRecord, index: AccessLinkIndex): List<AccessLinkOption> =
        character.sessions.filter { it.counts }.map { progress ->
            val link = AccessLink(progress.session, character)
            AccessLinkOption(link, progress.session.adventure.titleWithLevels, progress.date.day, index.uses(link))
        }
}
