package io.github.scooper4711.chroniclekeeper.record.rewards

import io.github.scooper4711.chroniclekeeper.record.catalog.AdventureTitle
import io.github.scooper4711.chroniclekeeper.record.parsing.AdventureClassifier
import io.github.scooper4711.chroniclekeeper.record.parsing.PageText
import io.github.scooper4711.chroniclekeeper.record.parsing.PageText.SPACE
import io.github.scooper4711.chroniclekeeper.record.progress.SessionProgress
import java.util.Locale

/** What a character must have done for a free reward, as far as the app can check it against the account. */
sealed interface RewardRequirement {
    /** Played one of the adventures, or every one of them when `needsAll`. */
    data class Played(val adventures: List<RewardAdventure>, val needsAll: Boolean) : RewardRequirement

    /** That much reputation with the faction, or with any faction when `faction` is empty. */
    data class Reputation(val points: Int, val faction: String) : RewardRequirement

    /** Played that many sessions. */
    data class Sessions(val count: Int) : RewardRequirement

    /** A condition the account doesn't show, or a wording the app doesn't know. Never signaled. */
    data object Unknown : RewardRequirement
}

/**
 * An adventure a reward's condition names: by its code where the text has one ("6-03", "Quest 2"), and by the
 * spellings of its title to try against a session that has no code.
 */
data class RewardAdventure(val code: String = "", val titles: List<String>) {
    /** The titles' `AdventureTitle.nameKey`s, worked out once. */
    internal val nameKeys: List<String> = titles.map(AdventureTitle::nameKey).filter { it.isNotEmpty() }

    /**
     * Whether a played adventure is this one: the same code when both have one, as `AdventureEntry` compares
     * them, and otherwise the same name.
     */
    internal fun matches(played: PlayedAdventure): Boolean {
        if (code.isNotEmpty() && played.code.isNotEmpty()) return code == played.code
        return nameKeys.any { key -> played.nameKeys.any { AdventureTitle.isSameKey(key, it) } }
    }
}

/** What a session's adventure is known by, worked out once per character: comparing is most of the work. */
internal data class PlayedAdventure(
    val sessionID: String,
    val title: String,
    val code: String,
    /**
     * Of the whole title and of its core, so that an Adventure Path volume's own name, "The Seventh Arch", is
     * found in "Pathfinder Adventure Path #187: The Seventh Arch (Gatewalkers 1 of 3)".
     */
    val nameKeys: List<String>
) {
    companion object {
        fun of(progress: SessionProgress): PlayedAdventure {
            val adventure = progress.session.adventure
            val title = AdventureTitle.withoutEvent(adventure.title)
            val keys = listOf(title, core(title)).map(AdventureTitle::nameKey).filter { it.isNotEmpty() }
            // The two keys are one when the title has no colon or parenthesis to cut at.
            val distinct = if (keys.firstOrNull() == keys.lastOrNull()) keys.take(1) else keys
            return PlayedAdventure(progress.id, title, AdventureClassifier.code(adventure).orEmpty(), distinct)
        }

        /** The title without what leads up to its first colon and without a parenthesis at its end. */
        fun core(title: String): String {
            val bare = title.replace(trailingParenthesisPattern, "")
            val colon = bare.indexOf(": ")
            return if (colon < 0) bare else bare.substring(colon + 2)
        }

        private val trailingParenthesisPattern = Regex("$SPACE*\\([^)]*\\)$SPACE*$")
    }
}

/**
 * The spelling of a reward's name that the lists and "Boons you have purchased" are compared by: the site writes
 * one adventure's boons "#1-01: ... Boon A" with an en dash and "#1-01: ... Boon B" with a hyphen.
 */
internal object RewardName {
    fun plain(text: String): String =
        text.replace(dashPattern, "-").replace(apostrophePattern, "'").replace(quotePattern, "\"")

    /** For telling whether two names are one reward's. */
    fun key(name: String): String =
        spacesPattern.split(plain(name).lowercase(Locale.ROOT)).filter { it.isNotEmpty() }.joinToString(" ")

    /**
     * The key an adventure's lettered boons share: "Boon A", "Boon B" and "Boon C" are alternatives, of which the
     * Chronicle Sheet says which one was earned. A reward that isn't lettered has its own.
     */
    fun choiceKey(name: String): String = key(withoutLetter(name))

    fun withoutLetter(name: String): String = plain(name).replace(letterPattern, "")

    /** "Boon A" of a lettered boon's name, or an empty string. */
    fun letter(name: String): String =
        letterPattern.find(plain(name))?.let { PageText.trimmedOfSpaces(it.value) }.orEmpty()

    private val dashPattern = Regex("[\\u2013\\u2014]")
    private val apostrophePattern = Regex("[\\u2019\\u2018]")
    private val quotePattern = Regex("[\\u201C\\u201D]")
    private val spacesPattern = Regex("$SPACE+")
    private val letterPattern = Regex("$SPACE+Boon [A-Z]$SPACE*$")
}
