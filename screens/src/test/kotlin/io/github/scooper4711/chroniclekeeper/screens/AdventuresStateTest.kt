package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.demo.DemoAccount
import io.github.scooper4711.chroniclekeeper.record.demo.DemoChronicles
import io.github.scooper4711.chroniclekeeper.record.demo.DemoWealth
import io.github.scooper4711.chroniclekeeper.record.models.Track
import io.github.scooper4711.chroniclekeeper.record.models.TrackSource
import io.github.scooper4711.chroniclekeeper.record.progress.DuplicateText
import io.github.scooper4711.chroniclekeeper.record.progress.SessionOverride
import io.github.scooper4711.chroniclekeeper.record.progress.SessionProgress
import io.github.scooper4711.chroniclekeeper.record.progress.UnreportedText
import io.github.scooper4711.chroniclekeeper.record.progress.XPSource
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.roster.SessionDate
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The adventures table's rows, from the demo account's characters and sessions made from them. */
class AdventuresStateTest {
    private val formats = DayFormats.standard(Locale.US, ZoneOffset.UTC)
    private val roster = DemoAccount.snapshot().let { CharacterRoster(it.characters, it.sessions, DemoWealth.settings) }
    private val valeria = record("123456-2001")
    private val pip = record("123456-2002")

    private fun record(id: String): CharacterRecord = roster.characters.first { it.id == id }

    private fun rows(record: CharacterRecord, sort: AdventureSort = AdventureSort.Date) =
        AdventuresState.of(record).rows(sort)

    /** The row of `progress` as if the record had it, for a case the demo has no session for. */
    private fun rowOf(record: CharacterRecord, progress: SessionProgress) = AdventureRowState.of(progress, record)

    @Test
    fun theTitleCountsTheSessionsAndTheUnreportedOnes() {
        assertEquals("Adventures (7)", AdventuresState.of(valeria).title)
        assertEquals("Adventures (4 \u00B7 1 not reported)", AdventuresState.of(pip).title)
    }

    @Test
    fun aReportedSessionShowsItsTitleItsCaptionAndItsProgress() {
        val row = rows(valeria).last()
        assertEquals("#6-02: The Lantern Fair (1\u20134)", row.title)
        assertTrue(row.isReported)
        assertEquals("Scenario", row.kind)
        assertEquals("Scenario \u00B7 4 XP \u00B7 4 Rep", row.caption)
        assertEquals("", row.captionHelp)
        assertEquals("4", row.reputation)
        assertEquals(XpCellState("4", null, ""), row.xp)
        assertEquals(ProgressCellState("0/12", "0 of 12 XP into the level", 0.0), row.progress)
        assertEquals(emptyList(), row.badges)
        assertNull(row.status(formats))
    }

    @Test
    fun theProgressBarFillsInProportionToWhatCounted() {
        val row = rows(valeria)[2]
        assertEquals("10/12", row.progress.text)
        assertEquals("10 of 12 XP into the level", row.progress.label)
        assertEquals(10.0 / 12.0, row.progress.fraction)
    }

    @Test
    fun theProgressBarNeverPassesFull() {
        val over = valeria.sessions.last().copy(creditProgress = 30.0)
        assertEquals(1.0, rowOf(valeria, over).progress.fraction)
    }

    /** The demo's held Chronicle waits for level 7: not lost, not counted yet, and it moved the character nowhere. */
    @Test
    fun aHeldChronicleShowsAnAsteriskAndWhy() {
        val row = rows(valeria).first()
        assertEquals("7*", row.level.text)
        assertEquals(
            "The character was level 1 when this was played, below the adventure's level range. The Guide to " +
                "Organized Play holds a Chronicle like this until the character reaches level 7. It applies then.",
            row.level.help
        )
        assertEquals("Waits for level 7, played at level 1", row.level.label)
        assertEquals("(not counted yet)", row.xp.lostNote)
        assertEquals("Scenario \u00B7 4 XP (not counted yet) \u00B7 4 Rep", row.caption)
        assertEquals("", row.xp.help)
        assertEquals(ProgressCellState("\u2013", "Not applied yet", 0.0, isApplied = false), row.progress)
    }

    @Test
    fun aSessionInRangeShowsItsLevelPlainly() {
        val level = rows(valeria).last().level
        assertEquals(LevelCellState("1", "", "Level 1 when played"), level)
    }

    @Test
    fun anUnreportedSessionHasItsBadgeItsCaptionAndNoReputation() {
        val row = rows(pip).first()
        assertFalse(row.isReported)
        assertEquals(listOf(RowBadge.Unreported), row.badges)
        assertEquals("Unreported", row.badges.single().text)
        assertEquals(UnreportedText.BADGE_HELP, row.badges.single().help)
        assertEquals("\u2014", row.reputation)
        val status = row.status(formats).orEmpty()
        assertTrue(status.startsWith("Not reported yet \u00B7 added "), status)
        assertEquals("From the Chronicle Sheet", row.xp.help)
    }

    @Test
    fun anUnreportedCaptionUsesTheDayFormatItIsGiven() {
        val row = rows(pip).first()
        val added = DemoChronicles.unreportedReading.addedAt
        val reversed = DayFormats(formats.abbreviated, "d MMM")
        assertEquals(UnreportedText.caption(added, "d MMM"), row.status(reversed))
        assertEquals(UnreportedText.caption(added, "MMM d"), row.status(formats))
        assertNotEquals(row.status(reversed), row.status(formats))
    }

    @Test
    fun anUnreportedSessionWithoutADayJustSaysItIsNotReported() {
        val bare = pip.copy(settings = pip.settings.copy(wealth = pip.settings.wealth.copy(sheetReadings = emptyMap())))
        assertEquals("Not reported yet", rowOf(bare, pip.sessions.first()).status(formats))
    }

    @Test
    fun aRepeatHasItsBadgeAndSaysItNeedsAReplay() {
        val row = rows(pip)[1]
        assertEquals(listOf(RowBadge.Repeat), row.badges)
        assertEquals(DuplicateText.BADGE, row.badges.single().text)
        assertEquals(DuplicateText.BADGE_HELP, row.badges.single().help)
        assertEquals("(not counted)", row.xp.lostNote)
        val status = row.status(formats).orEmpty()
        // The demo's repeat is a GM credit, which the status names first.
        assertTrue(status.startsWith("GM credit \u00B7 Already played "), status)
        assertTrue(status.endsWith(" \u00B7 needs a Replay"), status)
    }

    @Test
    fun aReplayHasItsBadgeAndCountsAsPlayed() {
        val replayed = pip.sessions[1].copy(isReplayed = true, xpLost = 0.0)
        val row = rowOf(pip, replayed)
        assertEquals(listOf(RowBadge.Replay), row.badges)
        assertEquals(DuplicateText.REPLAY_BADGE_HELP, row.badges.single().help)
        assertTrue(row.status(formats).orEmpty().startsWith("GM credit \u00B7 Replay of "))
        assertNull(row.xp.lostNote)
    }

    @Test
    fun anUnreportedRepeatShowsBothBadgesInOrder() {
        val both = pip.sessions.first().copy(duplicate = pip.sessions[1].duplicate)
        val row = rowOf(pip, both)
        assertEquals(listOf(RowBadge.Unreported, RowBadge.Repeat), row.badges)
        val status = row.status(formats).orEmpty()
        assertTrue(status.startsWith("Not reported yet") && status.contains(" \u00B7 Already played "), status)
    }

    @Test
    fun aGameMasterSessionSaysGmCredit() {
        val gm = valeria.sessions.last().let { it.copy(session = it.session.copy(isGameMaster = true)) }
        assertEquals("GM credit", rowOf(valeria, gm).status(formats))
    }

    @Test
    fun aDateParizoGaveIsPlainText() {
        val row = rows(valeria).last()
        assertEquals("Jan 22, 2026", row.dayText(formats))
        assertEquals("Jan 22, 2026", row.dateLabel(formats))
        assertNull(row.dateExplanation)
    }

    @Test
    fun anInferredDateIsMarkedAndExplainedWithTheEventsName() {
        val inferred = valeria.sessions.last().copy(date = SessionDate(Instant.parse("2026-02-01T10:00:00Z"), true))
        val row = rowOf(valeria, inferred)
        assertEquals("Feb 1, 2026", row.dayText(formats))
        assertEquals("Feb 1, 2026, estimated", row.dateLabel(formats))
        assertEquals(
            "paizo.com has no date for this session, so it's shown on the last day of Demo Game Day, " +
                "when a convention's Chronicles apply.",
            row.dateExplanation
        )
    }

    @Test
    fun theExplanationNamesItsEventWhenTheSessionHasNoEventName() {
        assertEquals(
            "paizo.com has no date for this session, so it's shown on the last day of its event, " +
                "when a convention's Chronicles apply.",
            SessionDateText.explanation("")
        )
    }

    @Test
    fun aSessionWithNoDateShowsADash() {
        val undated = valeria.sessions.last().copy(date = SessionDate(null))
        val row = rowOf(valeria, undated)
        assertEquals("\u2014", row.dayText(formats))
        assertEquals("\u2014", row.dateLabel(formats))
        assertNull(row.dateExplanation)
    }

    @Test
    fun sortedByDateTheNewestComesFirstAndByLevelTheOrderCreditWasBanked() {
        val state = AdventuresState.of(valeria)
        val byDate = state.rows(AdventureSort.Date).map { it.title }
        val byLevel = state.rows(AdventureSort.Level).map { it.title }
        assertEquals("#6-20: The Severed Stars (7\u201310)", byDate.first())
        assertEquals("#6-02: The Lantern Fair (1\u20134)", byLevel.first())
        assertEquals(byDate.reversed().toSet(), byLevel.toSet())
        // The Bounty was banked before the held Chronicle of the Glass Sea, though it was played after it.
        assertTrue(byLevel.indexOf("Pathfinder Bounty #21: The Clockwork Hound (1)") <
            byLevel.indexOf("#6-09: Tides of the Glass Sea (3\u20136)"))
        assertEquals(listOf("Date", "Level"), AdventureSort.entries.map { it.displayName })
    }

    @Test
    fun aCharacterWithoutSessionsHasTheEmptyNote() {
        val none = record("123456-2003")
        val state = AdventuresState.of(none.copy(sessions = emptyList()))
        assertEquals("No sessions on paizo.com yet.", state.emptyNote)
        assertEquals(emptyList(), state.rows(AdventureSort.Date))
        assertNull(AdventuresState.of(valeria).emptyNote)
    }

    @Test
    fun theTrackMenuOffersWorkItOutAndEachTrackWithNoneCheckedForNoOverride() {
        val menu = rows(valeria).last().track
        assertEquals(listOf("Work It Out", "Normal", "Slow"), menu.choices.map { it.text })
        assertEquals(listOf(null, Track.Normal, Track.Slow), menu.choices.map { it.track })
        assertEquals(listOf(true, false, false), menu.choices.map { it.isChecked })
        assertEquals("Normal", menu.label)
    }

    @Test
    fun theTrackMenuChecksTheOverrideAndMarksItsButton() {
        val session = valeria.sessions.last()
        val settings = valeria.settings.withOverride(SessionOverride(track = Track.Slow), session.session)
        val overridden = valeria.copy(settings = settings)
        val progress = session.copy(track = Track.Slow, trackSource = TrackSource.Override)
        val menu = rowOf(overridden, progress).track
        assertEquals(listOf(false, false, true), menu.choices.map { it.isChecked })
        assertEquals("Slow \u2022", menu.label)
        assertEquals("You set this track.", menu.help)
    }

    @Test
    fun eachTrackSourceHasItsOwnExplanation() {
        val said = TrackSource.entries.associateWith { TrackExplanation.of(it) }
        assertEquals(
            mapOf(
                TrackSource.Override to "You set this track.",
                TrackSource.Chronicle to "From the XP on the Chronicle Sheet.",
                TrackSource.Inferred to "Worked out from the reputation the session gave.",
                TrackSource.CampaignRule to "The campaign had no slow track when this was played.",
                TrackSource.CharacterDefault to
                    "The character's default track: the session doesn't show which track it was."
            ),
            said
        )
    }

    @Test
    fun theXpExplanationSaysWhereAnEstimateOrAChronicleCameFromAndNothingForTheRules() {
        val plain = valeria.sessions.last()
        assertEquals("", SessionExplanation.xp(plain.copy(xpSource = XPSource.Rules)))
        assertEquals("", SessionExplanation.xp(plain.copy(xpSource = XPSource.Override)))
        assertEquals(
            "Estimated from the Achievement Points", SessionExplanation.xp(plain.copy(xpSource = XPSource.Estimated))
        )
        assertEquals("From the Chronicle Sheet", SessionExplanation.xp(plain.copy(xpSource = XPSource.Chronicle)))
    }

    @Test
    fun aStarfinderSessionHasNoReputationInItsCaption() {
        val starfinder = record("123456-701")
        assertEquals("Scenario \u00B7 4 XP", rows(starfinder).first().caption)
    }

    @Test
    fun theColumnsComeWhereTheTitleKeepsItsRoomBesideTheNumber() {
        assertTrue(AdventuresState.isWide(AdventuresState.WIDE_FROM))
        assertFalse(AdventuresState.isWide(AdventuresState.WIDE_FROM - 1))
        assertEquals(648, AdventuresState.WIDE_FROM)
    }

    @Test
    fun theDefaultFormatsWriteAnAbbreviatedDay() {
        assertEquals("Jan 22, 2026", SessionDateText.day(SessionDate(Instant.parse("2026-01-22T12:00:00Z")), formats))
    }
}
