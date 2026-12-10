package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.models.Track
import io.github.scooper4711.chroniclekeeper.record.progress.UnreportedText
import io.github.scooper4711.chroniclekeeper.record.rewards.ClaimableReward
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.rules.CampaignRules
import io.github.scooper4711.chroniclekeeper.record.storage.CharacterSheetFile
import io.github.scooper4711.chroniclekeeper.record.wealth.hasLedger

/**
 * What a character's page shows (`CharacterDetailView`): the header, the reputation, the settings form and the
 * character sheet's row, the adventures table, the ledger and the boons, of the record the store has now.
 */
data class CharacterPageState(
    val id: String,
    val name: String,
    /** What the portrait shows when the character has no picture. */
    val initials: String,
    /** The picture's file in the portrait store; empty for none. */
    val portraitFileName: String,
    /** "Pathfinder Society (2nd Edition) · 123456-2001". */
    val subtitle: String,
    /** "Lv 3 · 4/12 XP". */
    val levelText: String,
    /** The way to the next level, from 0 to 1. */
    val progress: Double,
    /** The level the bar leads to: "Progress to level 4". */
    val nextLevel: Int,
    /** What the clock line says of the sessions paizo.com doesn't list yet; null when there are none. */
    val unreported: String?,
    /** The reputation grid; null for a campaign without factions (Starfinder Society, 2nd edition). */
    val reputation: ReputationState?,
    /** Whether the campaign has a ledger, which decides the page's columns. */
    val hasLedger: Boolean,
    val settings: SettingsFormState,
    val sheet: SheetState,
    /** The adventures table: every session, with the track and XP it counted on. */
    val adventures: AdventuresState,
    /** The boons section: each boon with the state of its PDF. */
    val boons: BoonsState,
    /** The free rewards the character may claim; a faction's tile sparkles for the ones its reputation earned. */
    val claimable: List<ClaimableReward> = emptyList(),
    /** The gold and purchases section; `LedgerState.None` where the campaign has no ledger. */
    val ledger: LedgerState = LedgerState.None
) {
    /** The portrait has a picture, which "Remove Portrait" would remove and the face says it changes. */
    val hasPortrait: Boolean
        get() = portraitFileName.isNotEmpty()

    /** The page's bands in this width (see `PageColumns`). */
    fun blocks(isWide: Boolean): List<PageBlock> = PageColumns.of(reputation != null, hasLedger, isWide)

    companion object {
        /** The page of `record`, with what else the store knows of the character (`parts`). */
        fun of(
            record: CharacterRecord,
            parts: PageParts
        ): CharacterPageState {
            val rules = CampaignRules(record.campaign)
            return CharacterPageState(
                id = record.id,
                name = record.name,
                initials = BrowserText.initials(record.name),
                portraitFileName = record.settings.portraitFileName,
                subtitle = "${record.campaign.displayName} \u00B7 ${record.id}",
                levelText = BrowserText.levelLine(record.level),
                progress = record.level.fractionIntoLevel,
                nextLevel = record.level.level + 1,
                unreported = UnreportedText.totalsNote(record.unreportedCount).ifEmpty { null },
                reputation = if (rules.hasFactions) ReputationState.of(record.summary, rules) else null,
                hasLedger = rules.hasLedger,
                settings = SettingsFormState.of(record, rules),
                sheet = SheetState.of(
                    record.settings.characterSheetURL, record.settings.characterSheetLink, parts.sheetFile
                ),
                adventures = AdventuresState.of(record, parts.claimable),
                boons = parts.boons,
                claimable = parts.claimable,
                ledger = parts.ledger
            )
        }
    }
}

/** The settings form (`CharacterSettingsForm`): what the user tells the app about a character. */
data class SettingsFormState(
    /** The levels a new character may begin at; the picker shows only when there is a choice. */
    val startingLevels: List<Int>,
    val startingLevel: Int,
    val defaultTrack: Track,
    val notes: String
) {
    /** The picker shows only where the campaign allows more than one starting level. */
    val showsStartingLevel: Boolean
        get() = startingLevels.size > 1

    companion object {
        /** The tracks the default may be, in the picker's order (`Track.allCases`). */
        val tracks: List<Track> = Track.entries

        fun of(record: CharacterRecord, rules: CampaignRules) = SettingsFormState(
            startingLevels = rules.startingLevels,
            startingLevel = record.settings.startingLevel,
            defaultTrack = record.settings.defaultTrack,
            notes = record.settings.notes
        )
    }
}

/** What the store knows of a character besides its record: the parts of its page that come from elsewhere. */
data class PageParts(
    val sheetFile: CharacterSheetFile?,
    val boons: BoonsState,
    val claimable: List<ClaimableReward> = emptyList(),
    val ledger: LedgerState = LedgerState.None
)
