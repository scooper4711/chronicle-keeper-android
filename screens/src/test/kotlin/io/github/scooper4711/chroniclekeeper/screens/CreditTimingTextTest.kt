package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.demo.DemoAccount
import io.github.scooper4711.chroniclekeeper.record.demo.DemoWealth
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.progress.SessionCaption
import io.github.scooper4711.chroniclekeeper.record.progress.SessionOverride
import io.github.scooper4711.chroniclekeeper.record.progress.SessionProgress
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.store.storeTest
import io.github.scooper4711.chroniclekeeper.record.wealth.CreditTiming
import io.github.scooper4711.chroniclekeeper.record.wealth.setCreditTiming
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.TestScope
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * What a credit given at 1st level below the range says (R2.13, the Swift's `SessionExplanation` at chronicle-keeper
 * a5e170e), and the choice kept from the "Applies" menu. A held credit must never read as "never reached"
 * (chronicle-keeper#217). Built from the demo's Morrow.
 */
class CreditTimingTextTest {
    @TempDir
    lateinit var base: File

    private fun morrow(settings: CharacterSettings): List<SessionProgress> {
        val account = DemoAccount.snapshot()
        val roster = CharacterRoster(account.characters, account.sessions, mapOf(MORROW to settings))
        return roster.characters.first { it.id == MORROW }.sessions
    }

    private val demoSettings = DemoWealth.settings.getValue(MORROW)

    private fun List<SessionProgress>.of(key: String) = first { it.session.keyWithinCharacter == key }

    /** Her GM credit, held instead of applied at once. */
    private val heldCredit = demoSettings.copy(wealth = demoSettings.wealth.setCreditTiming(CreditTiming.Held, CREDIT))

    @Test
    fun gmCreditAppliedAtOnceSaysTheGuideTreatsItAsAPregen() {
        val credit = morrow(demoSettings).of(CREDIT)
        assertEquals(
            "GM credit given to a 1st-level character, below the adventure's level range. The Guide to Organized " +
                "Play treats it as a pregen of the adventure's lowest level, which a 1st-level character can apply " +
                "at once, with gold as if at 1st level.",
            SessionExplanation.heldChronicle(credit)
        )
        assertEquals(1, credit.goldLevel)
    }

    @Test
    fun aHeldChronicleThatAppliedSaysWhenItApplied() {
        val held = morrow(demoSettings).of(WAITING)
        assertEquals(
            "The character was level 1 when this was played, below the adventure's level range. The Guide to " +
                "Organized Play held its Chronicle until the character reached level 2, and it applied then.",
            SessionExplanation.heldChronicle(held)
        )
    }

    /** chronicle-keeper#217: a held credit that hasn't applied yet waits; it is not lost. */
    @Test
    fun aHeldGmCreditStillWaitingIsNotNeverReached() {
        val credit = morrow(heldCredit).of(CREDIT)
        assertEquals(3, credit.waitsForLevel)
        assertEquals(
            "The character was level 1 when this was played, below the adventure's level range. The Guide to " +
                "Organized Play holds a Chronicle like this until the character reaches level 3. It applies then.",
            SessionExplanation.heldChronicle(credit)
        )
        assertEquals("(not counted yet)", SessionCaption.note(credit))
        assertEquals("Waits for level 3, played at level 1", SessionFactText.level(credit))
        val texts = listOf(SessionExplanation.heldChronicle(credit), SessionCaption.note(credit))
        assertFalse(texts.any { it.contains("never", ignoreCase = true) })
    }

    @Test
    fun aHeldGmCreditThatAppliedSaysSoAndHasThatLevelsGold() {
        val first = morrow(heldCredit).of(FIRST).session
        val settings = heldCredit.withOverride(SessionOverride(xp = 24.0), first)
        val credit = morrow(settings).of(CREDIT)
        assertTrue(credit.wasHeld && credit.waitsForLevel == null)
        assertEquals(
            "The character was level 1 when this was played, below the adventure's level range. The Guide to " +
                "Organized Play held its Chronicle until the character reached level 3, and it applied then.",
            SessionExplanation.heldChronicle(credit)
        )
        assertEquals(3, credit.goldLevel)
    }

    @Test
    fun choosingATimingIsKeptAndChangesTheCredit() = storeTest { lane ->
        val screens = demo(lane)
        val page = screens.browser.characterPage
        val credit = morrow(demoSettings).of(CREDIT)
        page.openSession(credit.id)
        testScheduler.advanceUntilIdle()
        assertEquals("Now, at level 1", screens.applies().label)
        page.setCreditTiming(MORROW, credit.id, CreditTiming.Held)
        testScheduler.advanceUntilIdle()
        assertEquals("Held until level 3", screens.applies().label)
        assertEquals(FactValue.Line("Waits for level 3, played at level 1"), screens.fact(SessionFactKind.Level))
        page.setCreditTiming(MORROW, credit.id, CreditTiming.AtOnce)
        testScheduler.advanceUntilIdle()
        assertEquals("Now, at level 1", screens.applies().label)
        page.setCreditTiming(MORROW, "gone", CreditTiming.Held)
        testScheduler.advanceUntilIdle()
        assertEquals("Now, at level 1", screens.applies().label)
    }

    /** Her own session, held at 1st level and applied since: "When Played" lets it count there, and says so. */
    @Test
    fun lettingAHeldSessionCountWhenPlayedIsKeptAndSaid() = storeTest { lane ->
        val screens = demo(lane)
        val page = screens.browser.characterPage
        val held = morrow(demoSettings).of(WAITING)
        page.openSession(held.id)
        testScheduler.advanceUntilIdle()
        assertEquals("Held until level 2", screens.applies().label)
        page.setCreditTiming(MORROW, held.id, CreditTiming.WhenPlayed)
        testScheduler.advanceUntilIdle()
        assertEquals("When played", screens.applies().label)
        assertEquals(FactValue.Line("Level 1 when played"), screens.fact(SessionFactKind.Level))
        val note = screens.details().facts.first { it.kind == SessionFactKind.Level }.note
        assertEquals("Counted at level 1, below this adventure's levels (2\u20135).", note)
        assertTrue(screens.details().row.caption.contains("(counted at level 1)"))
        page.setCreditTiming(MORROW, held.id, CreditTiming.Held)
        testScheduler.advanceUntilIdle()
        assertEquals("Held until level 2", screens.applies().label)
    }

    private fun TestScope.demo(lane: CoroutineScope): ScreenFixture {
        val screens = ScreenFixture(lane, base)
        screens.app.startDemo()
        testScheduler.advanceUntilIdle()
        screens.browser.select(MORROW)
        testScheduler.advanceUntilIdle()
        return screens
    }

    private fun ScreenFixture.details(): SessionDetailState =
        assertIs<SessionPageState.Details>(assertNotNull(browser.characterPage.sessionPage.value)).session

    private fun ScreenFixture.applies(): CreditTimingState = details().facts
        .first { it.kind == SessionFactKind.Applies }.value.let { assertIs<FactValue.CreditTimingChoice>(it).timing }

    private fun ScreenFixture.fact(kind: SessionFactKind): FactValue = details().facts.first { it.kind == kind }.value

    private companion object {
        const val MORROW = "123456-2003"
        const val CREDIT = "90013#13"
        const val WAITING = "90014#14"
        const val FIRST = "90015#15"
    }
}
