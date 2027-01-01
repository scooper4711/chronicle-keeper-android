package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.demo.DemoAccount
import io.github.scooper4711.chroniclekeeper.record.demo.DemoWealth
import io.github.scooper4711.chroniclekeeper.record.progress.DuplicateText
import io.github.scooper4711.chroniclekeeper.record.progress.SessionProgress
import io.github.scooper4711.chroniclekeeper.record.progress.UnreportedText
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A session's page (`SessionDetailState`) and the three things the pane can show for a session's number. */
class SessionDetailStateTest {
    private val roster = DemoAccount.snapshot().let { CharacterRoster(it.characters, it.sessions, DemoWealth.settings) }
    private val valeria = record("123456-2001")
    private val pip = record("123456-2002")

    private fun record(id: String): CharacterRecord = roster.characters.first { it.id == id }

    private fun detailOf(record: CharacterRecord, progress: SessionProgress): SessionDetailState {
        val page = SessionPageState.of(roster, record.id, progress.id)
        return assertIs<SessionPageState.Details>(page).session
    }

    private fun SessionDetailState.kinds(): List<SessionFactKind> = facts.map { it.kind }

    private fun SessionDetailState.fact(kind: SessionFactKind): SessionFactState = facts.first { it.kind == kind }

    @Test
    fun aReportedSessionHasItsTitleItsGameMasterAndItsFacts() {
        val progress = valeria.sessions.last()
        val detail = detailOf(valeria, progress)
        assertEquals("#6-02: The Lantern Fair", detail.title)
        assertNull(detail.unreportedBanner)
        assertNull(detail.duplicate)
        assertEquals("#6-02: The Lantern Fair (1\u20134)", detail.header.title)
        assertEquals("To: ${valeria.name}", detail.header.recipient)
        val gameMaster = assertNotNull(detail.header.gameMaster)
        assertEquals(BrowserText.initials(progress.session.gameMaster), gameMaster.initials)
        assertEquals(SessionDetails.GAME_MASTER, gameMaster.credit)
        assertEquals(
            listOf(
                SessionFactKind.Adventure, SessionFactKind.ChronicleNumber, SessionFactKind.Level,
                SessionFactKind.Track, SessionFactKind.PlayedAs, SessionFactKind.Xp, SessionFactKind.Progress,
                SessionFactKind.Reputation, SessionFactKind.Points,
                SessionFactKind.Event
            ),
            detail.kinds()
        )
        assertEquals(
            listOf("Adventure", "Chronicle Number", "Level", "Track", "Played As", "XP"),
            detail.kinds().take(6).map { it.label }
        )
    }

    @Test
    fun paizosDescriptionShowsOnlyForAProductPaizoComLinks() {
        val progress = valeria.sessions.last()
        assertEquals(progress.session.adventure.summary, detailOf(valeria, progress).summary)
        assertTrue(detailOf(valeria, progress).summary.isNotEmpty())
        val adventure = progress.session.adventure.copy(productID = "")
        val unlinked = progress.copy(session = progress.session.copy(adventure = adventure))
        assertEquals("", SessionDetails.of(unlinked, valeria).summary)
    }

    @Test
    fun theFactsReuseTheRowsTextsAndHaveTheirOwnLines() {
        val progress = valeria.sessions.first()
        val detail = detailOf(valeria, progress)
        assertEquals(detail.row.level.help, detail.fact(SessionFactKind.Level).note)
        assertEquals(SessionExplanation.heldChronicle(progress), detail.fact(SessionFactKind.Level).note)
        assertEquals(FactValue.TrackChoice(detail.row.track), detail.fact(SessionFactKind.Track).value)
        assertEquals(detail.row.track.help, detail.fact(SessionFactKind.Track).note)
        assertEquals(SessionExplanation.xp(progress), detail.fact(SessionFactKind.Xp).note)
        // The demo's first session still waits for level 7, so it has moved the character nowhere yet.
        assertEquals(FactValue.Line("Not applied yet"), detail.fact(SessionFactKind.Progress).value)
        val applied = valeria.sessions.last()
        val gauge = assertIs<FactValue.Gauge>(detailOf(valeria, applied).fact(SessionFactKind.Progress).value)
        assertEquals(SessionFactText.progress(applied, valeria.level.xpPerLevel), gauge.text)
        assertEquals(detailOf(valeria, applied).row.progress.fraction, gauge.fraction)
    }

    @Test
    fun theNotesOnPaizoComShowOnlyWhenThereAreSome() {
        val progress = valeria.sessions.last()
        assertFalse(SessionFactKind.Notes in detailOf(valeria, progress).kinds())
        val noted = progress.copy(session = progress.session.copy(notes = "A made-up note"))
        val character = valeria.copy(sessions = valeria.sessions.map { if (it.id == progress.id) noted else it })
        val detail = SessionDetails.of(noted, character)
        assertEquals(FactValue.Line("A made-up note"), detail.fact(SessionFactKind.Notes).value)
        assertEquals("Notes on paizo.com", SessionFactKind.Notes.label)
    }

    @Test
    fun aSessionWithNoReputationLeavesTheFactOut() {
        val progress = pip.sessions.first { it.isReported }
        assertTrue(SessionFactKind.Reputation in SessionDetails.of(progress, pip).kinds())
        val none = progress.copy(session = progress.session.copy(reputation = null))
        assertFalse(SessionFactKind.Reputation in SessionDetails.of(none, pip).kinds())
    }

    @Test
    fun anUnreportedSessionHasItsBannerAndNoGameMasterPointsOrEvent() {
        val progress = pip.sessions.first { !it.isReported }
        val detail = detailOf(pip, progress)
        assertEquals(UnreportedText.BANNER, detail.unreportedBanner)
        assertNull(detail.header.gameMaster)
        assertFalse(SessionFactKind.Points in detail.kinds())
        assertFalse(SessionFactKind.Event in detail.kinds())
    }

    @Test
    fun aRepeatHasItsBannerAndTheButtonThatMatchesWhetherAReplayCoversIt() {
        val progress = pip.sessions.first { it.duplicate != null }
        val duplicate = assertNotNull(detailOf(pip, progress).duplicate)
        assertFalse(duplicate.isReplayed)
        assertEquals(DuplicateText.explanation(assertNotNull(progress.duplicate), isReplayed = false), duplicate.text)
        assertEquals(DuplicateText.USE_REPLAY, duplicate.actionText)
        assertEquals(DuplicateText.REMOVE_REPLAY, duplicate.copy(isReplayed = true).actionText)
    }

    @Test
    fun aGameMasterSessionSaysSoAndOneWithoutANameSaysNoneIsListed() {
        val credit = pip.sessions.first { it.session.isGameMaster && it.isReported }
        assertEquals(SessionDetails.GAME_MASTER_CREDIT, detailOf(pip, credit).header.gameMaster?.credit)
        val anonymous = credit.copy(session = credit.session.copy(gameMaster = ""))
        val header = SessionDetails.of(anonymous, pip).header.gameMaster
        assertEquals(GameMasterState("?", SessionDetails.NO_GAME_MASTER, SessionDetails.GAME_MASTER_CREDIT), header)
    }

    @Test
    fun aKeyThatIsNoSessionIsNotFoundAndAnUnreportedSheetThatIsGoneClosesThePage() {
        assertEquals(SessionPageState.NotFound, SessionPageState.of(roster, valeria.id, "no such session"))
        assertEquals(SessionPageState.NotFound, SessionPageState.of(roster, "123456-2999", valeria.sessions[0].id))
        assertEquals(SessionPageState.Closed, SessionPageState.of(roster, valeria.id, "unreported/gone"))
        assertEquals("Session Not Found", SessionPageState.NotFound.TITLE)
        val description = "paizo.com no longer lists this session for this character."
        assertEquals(description, SessionPageState.NotFound.DESCRIPTION)
        val unreported = pip.sessions.first { !it.isReported }
        assertTrue(SessionPageState.of(roster, pip.id, unreported.id) is SessionPageState.Details)
    }
}
