package io.github.scooper4711.chroniclekeeper

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterSort
import io.github.scooper4711.chroniclekeeper.screens.CharacterListChoices
import io.github.scooper4711.chroniclekeeper.screens.ListChoices
import io.github.scooper4711.chroniclekeeper.ui.PreferenceChoiceStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/** The list's choices in the app's preferences: kept for the next launch, and a value of another type is missing. */
@RunWith(AndroidJUnit4::class)
class PreferenceChoiceStoreTest {
    private val app = AppLaunch.app

    @After
    fun forgetTheChoices() {
        app.getSharedPreferences("character-list", 0).edit().clear().commit()
    }

    @Test
    fun choicesAreReadBackByTheNextStore() {
        val choices = CharacterListChoices(PreferenceChoiceStore(app))
        choices.sortBy(CharacterSort.LastPlayed)
        choices.setShown(Campaign.Pathfinder1, isShown = false)
        choices.setHighest(4)
        val next = CharacterListChoices(PreferenceChoiceStore(app)).choices.value
        assertEquals(CharacterSort.LastPlayed, next.sort)
        assertEquals(setOf("PFS1"), next.hiddenGames)
        assertEquals(4, next.ends.highest)
    }

    @Test
    fun aValueOfAnotherTypeIsMissing() {
        app.getSharedPreferences("character-list", 0).edit()
            .putInt(CharacterListChoices.SORT, 3)
            .putString(CharacterListChoices.LOWEST, "five")
            .commit()
        val store = PreferenceChoiceStore(app)
        assertNull(store.text(CharacterListChoices.SORT))
        assertNull(store.number(CharacterListChoices.LOWEST))
        assertEquals(ListChoices(), CharacterListChoices(store).choices.value)
    }
}
