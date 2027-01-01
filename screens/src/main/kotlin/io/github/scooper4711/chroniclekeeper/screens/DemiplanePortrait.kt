package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.demiplane.DemiplaneSheet
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.store.AccountSession
import io.github.scooper4711.chroniclekeeper.record.store.PortraitEditor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update

/** Reads the portrait a Demiplane sheet shows, as a PNG of the size the app keeps; null when it is no picture. */
fun interface DemiplanePictures {
    suspend fun png(sheet: DemiplaneSheet): ByteArray?
}

/** The character `characterId` has a Demiplane sheet to take the portrait from; `isReading` while that goes on. */
data class DemiplaneOffer(val characterId: String, val isReading: Boolean)

/**
 * Taking the selected character's portrait from their Demiplane sheet (`PortraitEditor.usePortrait`). Demiplane is
 * asked only when the user chooses it, never for a link by itself.
 *
 * The demo offers it for no link: the demo account contacts no one.
 */
class DemiplanePortrait internal constructor(
    private val session: SessionLane,
    selection: Flow<String?>,
    private val portraits: PortraitPlaces
) {
    private val mutableOffer = MutableStateFlow<DemiplaneOffer?>(null)

    /** What the selected character's page offers; null without a Demiplane sheet, and in the demo. */
    val offer: StateFlow<DemiplaneOffer?> = mutableOffer.asStateFlow()

    /** The characters whose portrait is being read: one at a time for each. */
    private val reading = MutableStateFlow(emptySet<String>())

    init {
        session.show(mutableOffer) { made ->
            made.store.followLatest { store ->
                combine(store.roster, selection, made.mode, reading) { roster, selected, mode, busy ->
                    selected?.takeIf { sheetOf(it, roster, mode) != null }?.let { DemiplaneOffer(it, it in busy) }
                }
            }
        }
    }

    /** Makes the portrait on the character's Demiplane sheet theirs, or says in the status bar why it can't. */
    fun use(id: String) = session.act { made ->
        val store = made.store.value
        val sheet = sheetOf(id, store.roster.value, made.mode.value) ?: return@act
        if (id in reading.value) return@act
        reading.update { it + id }
        try {
            val png = portraits.demiplane.png(sheet) ?: throw PageFailure.NotAnImage.error(id)
            // While Demiplane answered, the user may have signed out, or given the character another link: the picture
            // then belongs to no one here.
            val sheetNow = sheetOf(id, store.roster.value, made.mode.value)
            if (made.store.value === store && sheetNow?.address == sheet.address) {
                PortraitEditor(id, store, portraits.own).save(png)
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            store.reportFailure(error)
        } finally {
            reading.update { it - id }
        }
    }

    private fun sheetOf(id: String, roster: CharacterRoster, mode: AccountSession.Mode): DemiplaneSheet? {
        if (mode == AccountSession.Mode.Demo) return null
        return roster.characters.firstOrNull { it.id == id }?.let { DemiplaneSheet.of(it.settings.characterSheetLink) }
    }
}
