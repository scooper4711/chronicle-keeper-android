package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.demo.DemoAccount
import io.github.scooper4711.chroniclekeeper.record.demo.DemoBoons
import io.github.scooper4711.chroniclekeeper.record.demo.DemoWealth
import io.github.scooper4711.chroniclekeeper.record.models.Boon
import io.github.scooper4711.chroniclekeeper.record.models.BoonFields
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.wealth.AccessLinkIndex
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

/** The boons section (`BoonsSection`, `BoonRow`): what each boon says and the state of its PDF. */
class BoonsStateTest {
    private val roster = DemoAccount.snapshot().let {
        CharacterRoster(it.characters, it.sessions, DemoWealth.settings).attaching(it.boons)
    }
    private val links = AccessLinkIndex(roster.characters)
    private val valeria = roster.boons("123456-2001")
    private val wayfinder = valeria.first { it.name == "Wayfinder" }
    private val mentor = valeria.first { it.name.startsWith("Skillful Mentor") }

    private fun stateOf(boons: List<Boon>, inputs: BoonInputs = BoonInputs()) = BoonsState.of(boons, inputs, links)

    private fun boon(fields: BoonFields) = Boon(fields.copy(characterName = "Sample Hero", name = "Sample Boon"))

    @Test
    fun theTitleCountsTheBoonsAndEachRowCarriesItsNameAndSummary() {
        val state = stateOf(valeria)
        assertEquals("Boons (2)", state.title)
        assertEquals(listOf(wayfinder.id, mentor.id), state.rows.map { it.id })
        assertEquals(listOf("Wayfinder", mentor.name), state.rows.map { it.name })
        assertEquals(wayfinder.summary, state.rows.first().summary)
        assertNull(state.emptyNote)
    }

    @Test
    fun aCharacterWithoutBoonsHasTheNoteAndNoLibraryNote() {
        val state = stateOf(emptyList(), BoonInputs(hasLibrary = true))
        assertEquals("Boons (0)", state.title)
        assertEquals("No boons on paizo.com for this character.", state.emptyNote)
        assertNull(state.libraryNote)
        assertEquals(BoonsState.None.title, state.title)
    }

    @Test
    fun theLibraryNoteShowsOnlyWhereTheAppKeepsPdfsAndThereAreBoons() {
        assertNull(stateOf(valeria, BoonInputs(hasLibrary = false)).libraryNote)
        assertEquals(
            "The PDFs are kept on this device only.",
            stateOf(valeria, BoonInputs(hasLibrary = true)).libraryNote
        )
    }

    @Test
    fun aSavedFileWinsOverEveryOtherState() {
        val file = File("wayfinder.pdf")
        val inputs = BoonInputs(
            files = mapOf(wayfinder.id to file), unavailable = setOf(wayfinder.id), isDownloading = true
        )
        assertEquals(BoonStatus.Saved(file), stateOf(listOf(wayfinder), inputs).rows.single().status)
    }

    @Test
    fun aBoonPaizoComWouldNotHandOverIsUnavailableEvenWhileOthersDownload() {
        val inputs = BoonInputs(unavailable = setOf(wayfinder.id), isDownloading = true)
        val statuses = stateOf(valeria, inputs).rows.map { it.status }
        assertEquals(listOf(BoonStatus.Unavailable, BoonStatus.Downloading), statuses)
    }

    @Test
    fun withNoFileAndNoDownloadABoonIsNotDownloaded() {
        assertEquals(BoonStatus.NotDownloaded, stateOf(listOf(wayfinder)).rows.single().status)
        assertEquals(
            BoonStatus.Downloading,
            stateOf(listOf(wayfinder), BoonInputs(isDownloading = true)).rows.single().status
        )
        val saved = stateOf(valeria, BoonInputs(files = mapOf(mentor.id to File("m.pdf"))))
        assertIs<BoonStatus.Saved>(saved.rows[1].status)
    }

    @Test
    fun aConsumableSaysHowManyUsesAreLeftOrNothingMoreThanThat() {
        val counted = boon(BoonFields(isConsumable = true, remainingUses = 2))
        val uncounted = boon(BoonFields(isConsumable = true))
        assertEquals("Consumable \u00B7 2 left", stateOf(listOf(counted)).rows.single().usesNote)
        assertEquals("Consumable", stateOf(listOf(uncounted)).rows.single().usesNote)
    }

    @Test
    fun aBoonThatIsNotConsumableShowsNoQuantityAsItCountsTheWholeAccount() {
        assertNull(stateOf(listOf(boon(BoonFields(quantity = 4)))).rows.single().usesNote)
        assertNull(stateOf(listOf(boon(BoonFields(quantity = 1)))).rows.single().usesNote)
    }

    @Test
    fun aBoonShowsThePurchasesLinkedToItOfAnyCharacter() {
        val beacon = DemoBoons.boons.first { it.name == "Drift Beacon" }
        assertEquals("Used for Holo-Skin Drone (Zix-7)", stateOf(listOf(beacon)).rows.single().usedFor)
        assertNull(stateOf(listOf(wayfinder)).rows.single().usedFor)
    }

    @Test
    fun aBoonsPdfThatCannotBeHandedOnIsReportedAsTheBoonsOwn() {
        assertEquals(
            "Sharing the boon's PDF failed: the file can't be handed on",
            PageFailure.BoonNotHandedOn.error().message
        )
    }
}
