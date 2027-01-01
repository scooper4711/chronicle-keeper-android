package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.adventures.LevelTable
import io.github.scooper4711.chroniclekeeper.record.models.AdventureReference
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.CharacterSummary
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSessionFields
import io.github.scooper4711.chroniclekeeper.record.models.SessionPoints
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import java.io.File
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * What version 0.5.0 worked out and said for made-up sessions, with known levels and without, with each mark of a
 * pregen and each choice of "Applies". `reckoning-0.5.0.txt` was written by that version's own code; a line that
 * differs is a change a player sees (#152). Two lines a case: the reckoning, and the session's page. One change is
 * meant: a 1st-level character's player may hold a level 3 pregen's Chronicle from an adventure for levels 1 to 4.
 */
class ReckoningOf050Test {
    private data class Case(
        val campaign: Campaign,
        val summary: String,
        val startingLevel: Int,
        val isGameMaster: Boolean,
        val pregen: Int?,
        val timing: String?
    )

    @Test
    fun everySessionCountsAndReadsAsIn050() {
        val actual = cases().flatMap { listOf(reckoning(it), page(it)) }
        File("build/reckoning-now.txt").writeText(actual.joinToString("\n", postfix = "\n"))
        val expected = checkNotNull(javaClass.getResource("/reckoning-0.5.0.txt")).readText().trimEnd().lines()
        assertEquals(expected.size, actual.size)
        // Pathfinder without a choice made, or with one that means "now", and Starfinder without one.
        val changed = expected.zip(actual).filter { (line, now) -> line != now }
        for ((line, now) in changed) assertEquals(line, now.replace(NEW_CHOICE, ""))
        assertEquals(4, changed.size)
        assertTrue(changed.all { (_, now) -> "(1\u20134)" in now && "PlayedAs A level 3 pregen" in now })
    }

    private fun cases(): List<Case> {
        val marks = listOf(false to null, false to 3, false to 6, true to null)
        fun of(campaign: Campaign, timings: List<String?>) = SUMMARIES.flatMap { summary ->
            listOf(1, 3).flatMap { start ->
                marks.flatMap { (isGameMaster, pregen) ->
                    timings.map { Case(campaign, summary, start, isGameMaster, pregen, it) }
                }
            }
        }
        return of(Campaign.Pathfinder2, listOf(null, "atOnce", "held", "whenPlayed")) +
            of(Campaign.Pathfinder1, listOf(null)) + of(Campaign.Starfinder2, listOf(null, "held"))
    }

    /** The case's session, and after it six in range, so that a held one can apply. */
    private fun record(case: Case): CharacterRecord {
        val played = session(case, 1, case.summary, if (case.isGameMaster) 1.0 else 0.0)
        val later = (2..7).map { session(case, it, "A Scenario designed for 1st- through 8th-level characters", 0.0) }
        val key = played.keyWithinCharacter
        val settings = CharacterSettings(
            startingLevel = case.startingLevel,
            wealth = CharacterWealth(
                creditTimings = case.timing?.let { mapOf(key to it) }.orEmpty(),
                pregenLevels = case.pregen?.let { mapOf(key to it) }.orEmpty()
            )
        )
        val hero = CharacterSummary(NUMBER, case.campaign, "Sample Hero", emptyList(), emptyList())
        // 0.5.0 had no table: what a description says is all there is here.
        val sessions = (listOf(played) + later).reversed()
        return CharacterRoster(listOf(hero), sessions, mapOf(NUMBER to settings), LevelTable.empty).characters.single()
    }

    private fun session(case: Case, day: Int, summary: String, gmCredits: Double): PlayedSession =
        PlayedSession(
            PlayedSessionFields(
                date = Instant.ofEpochSecond(FIRST_DAY + day * SECONDS_A_DAY),
                adventure = AdventureReference("product $day", "#6-0$day: Scenario $day", summary),
                points = SessionPoints(achievementPoints = 4.0, gmCredits = gmCredits, campaign = case.campaign),
                eventCode = "1234",
                sessionNumber = day,
                playerNumber = NUMBER,
                characterName = "Sample Hero",
                reputation = 4.0,
                isGameMaster = gmCredits > 0
            )
        )

    private fun reckoning(case: Case): String {
        val record = record(case)
        val now = record.sessions.last()
        val name = "${case.campaign.shortName} '${case.summary.removePrefix(DESIGNED)}' from ${case.startingLevel}" +
            (if (case.isGameMaster) " GM" else "") + " pregen ${case.pregen} timing ${case.timing}"
        return "$name: level ${record.level.level} xp ${record.level.xp}, xp ${now.xp} lost ${now.xpLost}, " +
            "played ${now.levelWhenPlayed} credited ${now.creditLevel}+${now.creditProgress} " +
            "order ${now.applyOrder}, " +
            "pregen ${now.pregenLevel} ${now.isPregenCredit} ${now.creditTiming} held ${now.heldLevel} " +
            "${now.wasHeld} waits ${now.waitsForLevel}, below ${now.isOutOfLevelRange} ${now.countsBelowLevel} " +
            "gold ${now.goldLevel}, others ${record.sessions.dropLast(1).map { it.levelWhenPlayed }}"
    }

    private fun page(case: Case): String {
        val record = record(case)
        val page = SessionDetails.of(record.sessions.last(), record)
        val facts = page.facts.filter { it.kind in KINDS }.mapNotNull { fact ->
            val value = text(fact.value) ?: return@mapNotNull null
            listOf("${fact.kind} $value", fact.note).filter(String::isNotEmpty)
        }
        return "  ${page.header.title} | " + facts.joinToString(" | ") { it.joinToString(" ~ ") }
    }

    private fun text(value: FactValue): String? = when (value) {
        is FactValue.Line -> value.text
        is FactValue.Gauge -> value.text
        is FactValue.PlayedAsChoice ->
            with(value.playedAs) { "$label ${choices.map { it.text to it.isChecked }}" }
        is FactValue.CreditTimingChoice ->
            with(value.timing) { "$label ${choices.map { it.text to it.isChecked }}" }
        is FactValue.TrackChoice, is FactValue.NumberField, is FactValue.Rewards -> null
    }

    private companion object {
        const val NEW_CHOICE =
            " | Applies Now, at level 1 [(Now, at Level 1, true), (Hold Until Level 3, false)]"
        const val NUMBER = "123456-2001"
        const val FIRST_DAY = 1_780_000_000L
        const val SECONDS_A_DAY = 86_400L
        const val DESIGNED = "A Scenario designed for "

        /** The facts an adventure's levels have a say in. */
        val KINDS = setOf(
            SessionFactKind.Adventure, SessionFactKind.Level, SessionFactKind.PlayedAs, SessionFactKind.Applies,
            SessionFactKind.Xp, SessionFactKind.Progress
        )

        val SUMMARIES = listOf(
            "", "${DESIGNED}1st- through 4th-level characters", "${DESIGNED}levels 3\u20136", "${DESIGNED}level 5"
        )
    }
}
